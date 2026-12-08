package com.ptoubekis.musicplayer.repositories;

import android.Manifest;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.Context;
import android.database.Cursor;
import android.database.SQLException;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import androidx.core.content.PermissionChecker;

import com.ptoubekis.musicplayer.data.Album;
import com.ptoubekis.musicplayer.data.Song;
import com.ptoubekis.musicplayer.data.TrackMetadata;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

public class MediaStoreRepository {

    private final Context context;
    private static final String TAG = "MediaStoreRepository";

    private static final Uri SONGS_URI = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;
    private static final String SONG_SELECTION = MediaStore.Audio.Media.IS_MUSIC + "!= 0";
    private static final String[] SONG_PROJECTION = {
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.TRACK,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.ARTIST
    };
    // Maximum number of media ids in one query, below SQLite's limit of 999 query arguments
    private static final int MAX_IDS_PER_QUERY = 500;

    public MediaStoreRepository(Context context) {
        this.context = context;
    }

    public ArrayList<Album> queryAlbumsAndSongsFromSystem() {
        ArrayList<Album> albumList = new ArrayList<>();
        int permission = PermissionChecker.checkSelfPermission(context, getRequiredPermission());
        if (permission != PermissionChecker.PERMISSION_GRANTED) {
            Log.d(TAG, "Permission to read storage is not available");
            return albumList;
        }
        // Read
        ContentResolver cr = context.getContentResolver();
        // Read albums
        String[] projectionAlbum = {
                MediaStore.Audio.Albums._ID,
                MediaStore.Audio.Albums.ARTIST,
                MediaStore.Audio.Albums.ALBUM
        };
        try (Cursor albumCursor = cr.query(getAlbumsUri(), projectionAlbum, null, null, null)) {
            if (albumCursor != null) {
                while (albumCursor.moveToNext()) {
                    long id = albumCursor.getLong(albumCursor.getColumnIndexOrThrow(MediaStore.Audio.Albums._ID));
                    String name = albumCursor.getString(albumCursor.getColumnIndexOrThrow(MediaStore.Audio.Albums.ALBUM));
                    String artist = albumCursor.getString(albumCursor.getColumnIndexOrThrow(MediaStore.Audio.Albums.ARTIST));
                    if (artist != null && artist.equals("<unknown>")) {
                        artist = null;
                    }
                    albumList.add(new Album(id, artist, name));
                }
            }
        } catch (IllegalArgumentException | SecurityException | IllegalStateException
                | UnsupportedOperationException | SQLException e) {
            Log.w(TAG, "Failed to read albums", e);
            return albumList;
        }
        // Read songs
        String sortOrder = MediaStore.Audio.Media.TITLE + " ASC";
        try (Cursor cur = cr.query(SONGS_URI, SONG_PROJECTION, SONG_SELECTION, null, sortOrder)) {
            if (cur != null) {
                while (cur.moveToNext()) {
                    Song song = readSong(cur);
                    Album album = findAlbum(albumList, song.getAlbumId());
                    if (album != null) {
                        album.addSong(song);
                    } else {
                        Log.w(TAG, "Did not find album with id " + song.getAlbumId()
                                + " for song \"" + song.getTitle() + "\".");
                    }
                }
            }
        } catch (IllegalArgumentException | SecurityException | IllegalStateException
                | UnsupportedOperationException | SQLException e) {
            Log.w(TAG, "Failed to read songs", e);
        }
        return albumList;
    }

    /**
     * Converts a MediaStore duration to a song duration. MediaStore has no duration (null, read as
     * 0) for some files, such as files without tags, so 0 and negative values mean unknown.
     */
    @VisibleForTesting
    static int toSongDuration(long mediaStoreDuration) {
        return mediaStoreDuration > 0 ? (int) mediaStoreDuration : Song.DURATION_UNKNOWN;
    }

    /**
     * Reads the song at the cursor's current row. The cursor must have the columns of
     * {@link #SONG_PROJECTION}.
     */
    private static Song readSong(Cursor cur) {
        long id = cur.getLong(cur.getColumnIndexOrThrow(MediaStore.Audio.Media._ID));
        String displayName = getString(cur, MediaStore.Audio.Media.DISPLAY_NAME);
        String fullName = displayName;
        if (displayName != null) {
            int index = displayName.lastIndexOf('.');
            if (index != -1) {
                fullName = displayName.substring(0, index);
            }
        }
        int trackColumnIndex = cur.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK);
        int track = cur.isNull(trackColumnIndex) ? 0 : cur.getInt(trackColumnIndex);
        String title = cur.getString(cur.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE));
        String artist = cur.getString(cur.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST));
        long albumId = cur.getLong(cur.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID));
        int durationColumnIndex = cur.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION);
        int duration = toSongDuration(cur.isNull(durationColumnIndex)
                ? 0 : cur.getLong(durationColumnIndex));
        Uri songUri = ContentUris.withAppendedId(SONGS_URI, id);
        if (artist != null && artist.equals("<unknown>")) {
            artist = null;
        }
        return new Song(track, fullName, duration, id, songUri, title, artist, albumId);
    }

    public ArrayList<Song> querySongsFromSystem() {
        ArrayList<Song> songList = new ArrayList<>();
        int permission = PermissionChecker.checkSelfPermission(context, getRequiredPermission());
        if (permission != PermissionChecker.PERMISSION_GRANTED) {
            Log.d(TAG, "Permission to read storage is not available");
            return songList;
        }
        // Read songs
        ContentResolver cr = context.getContentResolver();
        try (Cursor cur = cr.query(SONGS_URI, SONG_PROJECTION, SONG_SELECTION, null, null)) {
            if (cur != null) {
                while (cur.moveToNext()) {
                    songList.add(readSong(cur));
                }
            }
        } catch (IllegalArgumentException | SecurityException | IllegalStateException
                | UnsupportedOperationException | SQLException e) {
            Log.w(TAG, "Failed to read songs", e);
        }
        return songList;
    }

    /**
     * Returns the library songs with the given media ids, by media id. Ids that are not positive
     * or that match no song are skipped. Returns an empty map if the permission to read the
     * library is not granted.
     */
    public Map<Long, Song> querySongsByMediaIds(Collection<Long> mediaIds) {
        Map<Long, Song> songs = new HashMap<>();
        List<String> ids = new ArrayList<>();
        for (Long mediaId : new LinkedHashSet<>(mediaIds)) {
            if (mediaId != null && mediaId > 0) {
                ids.add(String.valueOf(mediaId));
            }
        }
        if (ids.isEmpty()) {
            return songs;
        }
        int permission = PermissionChecker.checkSelfPermission(context, getRequiredPermission());
        if (permission != PermissionChecker.PERMISSION_GRANTED) {
            Log.d(TAG, "Permission to read storage is not available");
            return songs;
        }
        ContentResolver cr = context.getContentResolver();
        for (int start = 0; start < ids.size(); start += MAX_IDS_PER_QUERY) {
            List<String> batch = ids.subList(start, Math.min(start + MAX_IDS_PER_QUERY, ids.size()));
            String selection = SONG_SELECTION + " AND " + MediaStore.Audio.Media._ID + " IN ("
                    + String.join(",", Collections.nCopies(batch.size(), "?")) + ")";
            try (Cursor cur = cr.query(SONGS_URI, SONG_PROJECTION, selection,
                    batch.toArray(new String[0]), null)) {
                if (cur != null) {
                    while (cur.moveToNext()) {
                        Song song = readSong(cur);
                        songs.put(song.getMediaId(), song);
                    }
                }
            } catch (IllegalArgumentException | SecurityException | IllegalStateException
                    | UnsupportedOperationException | SQLException e) {
                Log.w(TAG, "Failed to read songs", e);
                break;
            }
        }
        return songs;
    }

    /**
     * Returns the metadata of the library track with the given media id, or null if it was not
     * found or the permission to read the library is not granted.
     */
    @Nullable
    public TrackMetadata querySongFromSystem(long mediaId) {
        int permission = PermissionChecker.checkSelfPermission(context, getRequiredPermission());
        if (permission != PermissionChecker.PERMISSION_GRANTED) {
            Log.d(TAG, "Permission to read storage is not available");
            return null;
        }
        ContentResolver cr = context.getContentResolver();
        Uri songsUri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;
        // The relative path is only available since Q; before that, the folder is taken from the
        // file's absolute path
        boolean hasRelativePath = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q;
        String folderColumn = hasRelativePath
                ? MediaStore.Audio.Media.RELATIVE_PATH : MediaStore.Audio.Media.DATA;
        String[] projection = {
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.ALBUM,
                MediaStore.Audio.Media.ALBUM_ID,
                MediaStore.Audio.Media.TRACK,
                MediaStore.Audio.Media.YEAR,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.DISPLAY_NAME,
                MediaStore.Audio.Media.SIZE,
                MediaStore.Audio.Media.MIME_TYPE,
                MediaStore.Audio.Media.DATE_ADDED,
                folderColumn
        };
        String selection = MediaStore.Audio.Media._ID + " = ?";
        String[] selectionArgs = {String.valueOf(mediaId)};
        try (Cursor cur = cr.query(songsUri, projection, selection, selectionArgs, null)) {
            if (cur == null || !cur.moveToFirst()) {
                return null;
            }
            TrackMetadata.Builder builder = new TrackMetadata.Builder(mediaId)
                    .setTitle(getString(cur, MediaStore.Audio.Media.TITLE))
                    .setAlbum(getString(cur, MediaStore.Audio.Media.ALBUM))
                    .setFileName(getString(cur, MediaStore.Audio.Media.DISPLAY_NAME))
                    .setMimeType(getString(cur, MediaStore.Audio.Media.MIME_TYPE));
            String artist = getString(cur, MediaStore.Audio.Media.ARTIST);
            if (artist != null && !artist.equals("<unknown>")) {
                builder.setArtist(artist);
            }
            long albumId = getLong(cur, MediaStore.Audio.Media.ALBUM_ID);
            if (albumId > 0) {
                builder.setAlbumId(albumId);
            }
            // The track column holds the disc number in its thousands
            long track = getLong(cur, MediaStore.Audio.Media.TRACK);
            if (track > 0) {
                int trackNumber = (int) (track % 1000);
                int discNumber = (int) (track / 1000);
                if (trackNumber > 0) {
                    builder.setTrackNumber(trackNumber);
                }
                if (discNumber > 0) {
                    builder.setDiscNumber(discNumber);
                }
            }
            long year = getLong(cur, MediaStore.Audio.Media.YEAR);
            if (year > 0) {
                builder.setYear((int) year);
            }
            long duration = getLong(cur, MediaStore.Audio.Media.DURATION);
            if (duration > 0) {
                builder.setDuration((int) duration);
            }
            long size = getLong(cur, MediaStore.Audio.Media.SIZE);
            if (size > 0) {
                builder.setSize(size);
            }
            long dateAdded = getLong(cur, MediaStore.Audio.Media.DATE_ADDED);
            if (dateAdded > 0) {
                // Stored in seconds
                builder.setDateAdded(dateAdded * 1000L);
            }
            String folder = getString(cur, folderColumn);
            if (folder != null && !hasRelativePath) {
                int index = folder.lastIndexOf('/');
                folder = index > 0 ? folder.substring(0, index + 1) : null;
            }
            builder.setFolder(folder);
            return builder.build();
        } catch (IllegalArgumentException | SecurityException | IllegalStateException
                | UnsupportedOperationException | SQLException e) {
            Log.w(TAG, "Failed to read the metadata of track " + mediaId, e);
            return null;
        }
    }

    @Nullable
    private static String getString(Cursor cursor, String column) {
        int index = cursor.getColumnIndexOrThrow(column);
        return cursor.isNull(index) ? null : cursor.getString(index);
    }

    /**
     * @return the value of the column, or 0 if it is null
     */
    private static long getLong(Cursor cursor, String column) {
        int index = cursor.getColumnIndexOrThrow(column);
        return cursor.isNull(index) ? 0 : cursor.getLong(index);
    }

    public static Uri getAlbumsUri() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return MediaStore.Audio.Albums.getContentUri(MediaStore.VOLUME_EXTERNAL);
        } else {
            return MediaStore.Audio.Albums.EXTERNAL_CONTENT_URI;
        }
    }

    public static boolean hasPermissionToReadAlbums(Context context) {
        int permission = PermissionChecker.checkSelfPermission(context, getRequiredPermission());
        return permission == PermissionChecker.PERMISSION_GRANTED;
    }

    public static String getRequiredPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return Manifest.permission.READ_MEDIA_AUDIO;
        } else {
            return Manifest.permission.READ_EXTERNAL_STORAGE;
        }
    }

    private static Album findAlbum(List<Album> albumList, long id) {
        for (Album album : albumList) {
            if (album.getId() == id) {
                return album;
            }
        }
        return null;
    }
}
