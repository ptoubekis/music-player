package com.ptoubekis.musicplayer.repositories;

import android.content.Context;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.DocumentsContract;
import android.util.JsonReader;
import android.util.JsonToken;
import android.util.JsonWriter;
import android.util.Log;

import com.ptoubekis.musicplayer.data.PlaylistInfo;
import com.ptoubekis.musicplayer.data.PlaylistItem;
import com.ptoubekis.musicplayer.data.PlaylistWrapper;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.FileDescriptor;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class PlaylistImportExportRepository {

    private static final String TAG = "PlaylistImportExportRepository";

    private final Context context;

    public PlaylistImportExportRepository(Context context) {
        this.context = context;
    }

    /**
     * Exports the provided playlists to a file.
     *
     * @param playlists the playlists to export
     * @param itemsMap  a {@code Map} containing the items for each playlist
     * @param uri       the {@code Uri} of the file to be written
     * @throws IOException in case of an I/O error
     */
    public void exportPlaylists(List<PlaylistInfo> playlists,
                                Map<Long, List<PlaylistItem>> itemsMap,
                                Uri uri
    ) throws IOException {
        try (ParcelFileDescriptor pfd = context.getContentResolver().openFileDescriptor(uri, "rwt")) {
            if (pfd == null) {
                throw new IOException("Failed to open file descriptor for uri: " + uri);
            }
            FileDescriptor fd = pfd.getFileDescriptor();
            try (JsonWriter jsonWriter = new JsonWriter(new BufferedWriter(new FileWriter(fd)))) {
                jsonWriter.beginArray();
                for (PlaylistInfo playlist : playlists) {
                    jsonWriter.beginObject();
                    jsonWriter.name("name");
                    jsonWriter.value(playlist.getName());
                    jsonWriter.name("creationTime");
                    jsonWriter.value(playlist.getCreationTime());
                    jsonWriter.name("songs");
                    jsonWriter.beginArray();
                    List<PlaylistItem> items = itemsMap.get(playlist.getId());
                    if (items != null) {
                        for (PlaylistItem item : items) {
                            writePlaylistItem(item, jsonWriter);
                        }
                    }
                    jsonWriter.endArray();
                    jsonWriter.endObject();
                }
                jsonWriter.endArray();
            } catch (IOException e) {
                Log.w(TAG, e);
                throw e;
            }
        } catch (SecurityException | IllegalArgumentException | IllegalStateException
                 | UnsupportedOperationException e) {
            // The content resolver reports some failures, such as a revoked permission or a
            // provider that doesn't support the mode, with unchecked exceptions
            throw new IOException("Failed to export to uri: " + uri, e);
        }
    }

    /**
     * Deletes a document created by the file picker. Best effort, as not every provider supports it.
     */
    public void deleteFile(Uri uri) {
        try {
            DocumentsContract.deleteDocument(context.getContentResolver(), uri);
        } catch (Exception e) {
            Log.w(TAG, "Failed to delete " + uri, e);
        }
    }

    /**
     * Reads playlists from a {@code Uri}. Does not save any of them.
     *
     * @param uri the {@code Uri} of the file to read from
     * @return a {@link PlaylistWrapper} containing the playlists that were read
     * @throws IOException in case of an I/O error or malformed file
     */
    public PlaylistWrapper importPlaylists(Uri uri) throws IOException {
        try (InputStream inputStream = context.getContentResolver().openInputStream(uri)) {
            if (inputStream == null) {
                throw new IOException("Failed to open input stream for uri: " + uri);
            }
            PlaylistWrapper playlists = new PlaylistWrapper();
            try (JsonReader jsonReader = new JsonReader(new BufferedReader(new InputStreamReader(inputStream)))) {
                jsonReader.beginArray();
                while (jsonReader.hasNext()) {
                    String playlistName = null;
                    long creationTime = PlaylistInfo.TIME_UNKNOWN;
                    List<PlaylistItem> playlistItems = null;
                    jsonReader.beginObject();
                    while (jsonReader.hasNext()) {
                        String name = jsonReader.nextName();
                        switch (name) {
                            case "name":
                                playlistName = jsonReader.nextString();
                                break;
                            case "creationTime":
                                creationTime = jsonReader.nextLong();
                                break;
                            case "songs":
                                playlistItems = readPlaylistItems(jsonReader);
                                break;
                            default:
                                jsonReader.skipValue();
                                break;
                        }
                    }
                    jsonReader.endObject();
                    if (playlistName != null && playlistItems != null) {
                        PlaylistInfo playlistInfo = new PlaylistInfo(0, playlistName, creationTime);
                        playlists.add(playlistInfo, playlistItems);
                    }
                }
                jsonReader.endArray();
            } catch (IllegalStateException | IllegalArgumentException e) {
                throw new IOException("Malformatted JSON", e);
            }
            return playlists;
        } catch (SecurityException | IllegalArgumentException | IllegalStateException
                 | UnsupportedOperationException e) {
            throw new IOException("Failed to import from uri: " + uri, e);
        }
    }

    private static boolean exists(String s) {
        return s != null && !s.isBlank();
    }

    private static void writePlaylistItem(PlaylistItem item, JsonWriter jsonWriter) throws IOException {
        jsonWriter.beginObject();
        String title = item.getTitle();
        if (exists(title)) {
            jsonWriter.name("title");
            jsonWriter.value(title);
        }
        String artist = item.getArtist();
        if (exists(artist)) {
            jsonWriter.name("artist");
            jsonWriter.value(artist);
        }
        String url = item.getUrl();
        if (exists(url)) {
            jsonWriter.name("url");
            jsonWriter.value(url);
        }
        int duration = item.getDurationMillis();
        if (duration != PlaylistItem.DURATION_UNKNOWN) {
            jsonWriter.name("duration");
            jsonWriter.value(duration);
        }
        String notes = item.getNotes();
        if (exists(notes)) {
            jsonWriter.name("notes");
            jsonWriter.value(notes);
        }
        long creationTime = item.getCreationTime();
        if (creationTime != -1) {
            jsonWriter.name("creationTime");
            jsonWriter.value(creationTime);
        }
        long lastModifiedTime = item.getLastModifiedTime();
        if (lastModifiedTime != -1) {
            jsonWriter.name("lastModifiedTime");
            jsonWriter.value(lastModifiedTime);
        }
        jsonWriter.name("type");
        jsonWriter.value(item.getType());
        jsonWriter.endObject();
    }

    private static PlaylistItem readPlaylistItem(JsonReader jsonReader) throws IOException {
        PlaylistItem.Builder builder = new PlaylistItem.Builder();
        try {
            jsonReader.beginObject();
            while (jsonReader.hasNext()) {
                switch (jsonReader.nextName()) {
                    case "title":
                        if (jsonReader.peek() == JsonToken.NULL) {
                            jsonReader.nextNull();
                        } else {
                            builder.setTitle(jsonReader.nextString());
                        }
                        break;
                    case "artist":
                        if (jsonReader.peek() == JsonToken.NULL) {
                            jsonReader.nextNull();
                        } else {
                            builder.setArtist(jsonReader.nextString());
                        }
                        break;
                    case "url":
                        if (jsonReader.peek() == JsonToken.NULL) {
                            jsonReader.nextNull();
                        } else {
                            builder.setUrl(jsonReader.nextString());
                        }
                        break;
                    case "duration":
                        if (jsonReader.peek() == JsonToken.NULL) {
                            jsonReader.nextNull();
                        } else {
                            int duration = jsonReader.nextInt();
                            if (duration >= 0 || duration == PlaylistItem.DURATION_UNKNOWN) {
                                builder.setDuration(duration);
                            }
                        }
                        break;
                    case "notes":
                        if (jsonReader.peek() == JsonToken.NULL) {
                            jsonReader.nextNull();
                        } else {
                            builder.setNotes(jsonReader.nextString());
                        }
                        break;
                    case "creationTime":
                        if (jsonReader.peek() == JsonToken.NULL) {
                            jsonReader.nextNull();
                        } else {
                            builder.setCreationTime(jsonReader.nextLong());
                        }
                        break;
                    case "lastModifiedTime":
                        if (jsonReader.peek() == JsonToken.NULL) {
                            jsonReader.nextNull();
                        } else {
                            builder.setLastModifiedTime(jsonReader.nextLong());
                        }
                        break;
                    case "type":
                        if (jsonReader.peek() == JsonToken.NULL) {
                            jsonReader.nextNull();
                        } else {
                            builder.setType(jsonReader.nextInt());
                        }
                        break;
                    default:
                        jsonReader.skipValue();
                        break;
                }
            }
            jsonReader.endObject();
        } catch (IllegalStateException | IllegalArgumentException e) {
            throw new IOException("Malformatted JSON", e);
        }
        return builder.build();
    }

    private static List<PlaylistItem> readPlaylistItems(JsonReader jsonReader) throws IOException {
        jsonReader.beginArray();
        List<PlaylistItem> items = new ArrayList<>();
        while (jsonReader.hasNext()) {
            items.add(readPlaylistItem(jsonReader));
        }
        jsonReader.endArray();
        return items;
    }
}
