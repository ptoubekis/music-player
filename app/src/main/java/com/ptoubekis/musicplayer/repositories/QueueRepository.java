package com.ptoubekis.musicplayer.repositories;

import android.content.Context;
import android.net.Uri;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.core.util.AtomicFile;

import com.ptoubekis.musicplayer.data.QueueInfo;
import com.ptoubekis.musicplayer.data.RepeatMode;
import com.ptoubekis.musicplayer.data.Song;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

public class QueueRepository {

    private static final String QUEUE_FILENAME = "queue.json";
    private static final String TAG = "QueueRepository";

    private final Context context;

    public QueueRepository(Context context) {
        this.context = context.getApplicationContext();
    }

    public void writeQueueToFile(List<Song> playlist, int currentSong, int currentPosition,
                                 RepeatMode repeatMode, boolean shuffleModeEnabled)
            throws IOException, JSONException {
        JSONObject o = new JSONObject();
        o.put("currentSong", currentSong);
        o.put("currentPosition", currentPosition);
        o.put("repeatMode", repeatMode.toString());
        o.put("shuffleMode", shuffleModeEnabled);
        JSONArray array = new JSONArray();
        for (Song song : playlist) {
            array.put(getSongJsonObject(song));
        }
        o.put("playlist", array);
        byte[] bytes = o.toString().getBytes(StandardCharsets.UTF_8);
        // Written to a temporary file that replaces the saved queue only when the write succeeds
        AtomicFile file = getQueueFile();
        FileOutputStream out = file.startWrite();
        try {
            out.write(bytes);
            file.finishWrite(out);
        } catch (IOException e) {
            file.failWrite(out);
            throw e;
        }
    }

    private AtomicFile getQueueFile() {
        return new AtomicFile(new File(context.getFilesDir(), QUEUE_FILENAME));
    }

    private static JSONObject getSongJsonObject(Song song) throws JSONException {
        JSONObject jsonSong = new JSONObject();
        jsonSong.put("fullName", song.getFullName());
        jsonSong.put("title", song.getTitle());
        jsonSong.put("artist", song.getArtist());
        Uri uri = song.getUri();
        if (uri != null) {
            jsonSong.put("uri", uri.toString());
        }
        long mediaId = song.getMediaId();
        if (mediaId > 0) {
            jsonSong.put("mediaId", mediaId);
        }
        long albumId = song.getAlbumId();
        if (albumId > 0) {
            jsonSong.put("albumId", albumId);
        }
        int duration = song.getDuration();
        if (duration >= 0) {
            jsonSong.put("duration", duration);
        }
        return jsonSong;
    }

    /**
     * Reads the saved queue.
     *
     * @param mediaStoreRepository used to replace each saved song with the matching song in the
     *                             library, which has up-to-date information. Only the songs of
     *                             the queue are queried. If null, the saved songs are returned.
     */
    public QueueInfo readQueueFromFile(@Nullable MediaStoreRepository mediaStoreRepository)
            throws IOException, JSONException {
        QueueInfo.Builder queueInfoBuilder = new QueueInfo.Builder();
        byte[] bytes = getQueueFile().readFully();
        JSONObject o = new JSONObject(new String(bytes, StandardCharsets.UTF_8));
        queueInfoBuilder.setCurrentSong(o.optInt("currentSong", 0));
        queueInfoBuilder.setCurrentPosition(o.optInt("currentPosition", 0));
        try {
            queueInfoBuilder.setRepeatMode(RepeatMode.valueOf(o.optString("repeatMode", RepeatMode.REPEAT_NONE.toString())));
        } catch (IllegalArgumentException e) {
            Log.d(TAG, "Could not read repeat mode");
        }
        queueInfoBuilder.setShuffleModeEnabled(o.optBoolean("shuffleMode"));
        JSONArray array = o.getJSONArray("playlist");
        List<Song> savedSongs = new ArrayList<>(array.length());
        for (int i = 0; i < array.length(); i++) {
            JSONObject songObj = array.getJSONObject(i);
            String name = null;
            if (songObj.has("fullName")) {
                name = songObj.getString("fullName");
            }
            String title = null;
            if (songObj.has("title")) {
                title = songObj.getString("title");
            }
            String artist = null;
            if (songObj.has("artist")) {
                artist = songObj.getString("artist");
            }
            Uri uri = null;
            if (songObj.has("uri")) {
                String uriStr = songObj.getString("uri");
                uri = Uri.parse(uriStr);
            }
            long mediaId = songObj.optLong("mediaId", 0);
            long albumId = songObj.optLong("albumId", Song.ALBUM_ID_UNKNOWN);
            int duration = songObj.optInt("duration", Song.DURATION_UNKNOWN);
            savedSongs.add(new Song(-1, name, duration, mediaId, uri, title, artist, albumId));
        }
        Map<Long, Song> librarySongs = Collections.emptyMap();
        if (mediaStoreRepository != null) {
            List<Long> mediaIds = new ArrayList<>(savedSongs.size());
            for (Song song : savedSongs) {
                mediaIds.add(song.getMediaId());
            }
            librarySongs = mediaStoreRepository.querySongsByMediaIds(mediaIds);
        }
        for (Song song : savedSongs) {
            Song librarySong = song.getMediaId() > 0 ? librarySongs.get(song.getMediaId()) : null;
            queueInfoBuilder.addSong(librarySong != null ? librarySong : song);
        }
        return queueInfoBuilder.build();
    }

}
