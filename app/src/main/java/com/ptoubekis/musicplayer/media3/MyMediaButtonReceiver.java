package com.ptoubekis.musicplayer.media3;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.ParcelFileDescriptor;

import androidx.annotation.NonNull;
import androidx.annotation.OptIn;
import androidx.annotation.VisibleForTesting;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.session.MediaButtonReceiver;

import com.ptoubekis.musicplayer.data.QueueInfo;
import com.ptoubekis.musicplayer.repositories.QueueRepository;

import org.json.JSONException;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Restarts the media session service from a media button, only when the saved queue has a song that
 * can be opened near the current one. A service started in the foreground must start playback or
 * the system will crash it.
 * <p>
 * Radio stations never count as songs that can be opened, so a queue whose checked songs are all
 * radio stations doesn't start from a media button. A stream can fail within milliseconds (no
 * network, or a dead station), before Media3 moves the service to the foreground, and when every
 * song fails the service pauses without ever calling startForeground. Whether a stream will play
 * can't be known here without connecting to it.
 */
@OptIn(markerClass = UnstableApi.class)
public class MyMediaButtonReceiver extends MediaButtonReceiver {

    // Maximum number of songs whose file is opened, as this runs on the main thread
    @VisibleForTesting
    static final int MAX_SONGS_TO_CHECK = 5;

    @Override
    protected boolean shouldStartForegroundService(@NonNull Context context, @NonNull Intent intent) {
        QueueInfo queueInfo;
        try {
            // Without a MediaStore repository, the saved songs are returned without a query
            queueInfo = new QueueRepository(context).readQueueFromFile(null);
        } catch (IOException | JSONException e) {
            return false; // No saved queue, so there's nothing to play
        }
        for (int index : getIndicesToCheck(queueInfo.getSize(), queueInfo.getCurrentSong(),
                MAX_SONGS_TO_CHECK)) {
            if (canOpen(context, queueInfo.getSongAt(index).getUri())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Returns the indices of the songs to check, in order: the current song first (or the first
     * song if the current index is not valid), then the following songs, wrapping from the last
     * song to the first like the player does when a song fails. The service skips the songs that
     * fail, so one song that can be opened near the current one is enough.
     *
     * @param size         the number of songs in the queue
     * @param currentIndex the index of the current song
     * @param maxCount     the maximum number of indices returned
     */
    @VisibleForTesting
    static List<Integer> getIndicesToCheck(int size, int currentIndex, int maxCount) {
        int start = (0 <= currentIndex && currentIndex < size) ? currentIndex : 0;
        int count = Math.min(size, maxCount);
        List<Integer> indices = new ArrayList<>(Math.max(count, 0));
        for (int i = 0; i < count; i++) {
            indices.add((start + i) % size);
        }
        return indices;
    }

    private static boolean canOpen(Context context, Uri uri) {
        if (uri == null || isNetworkScheme(uri.getScheme())) {
            return false; // See the class Javadoc for radio stations
        }
        try (ParcelFileDescriptor fd = context.getContentResolver().openFileDescriptor(uri, "r")) {
            return fd != null;
        } catch (IOException | SecurityException e) {
            return false; // The file was deleted or the read permission was revoked
        }
    }

    /**
     * Returns whether a URI scheme is that of a network stream, such as a radio station.
     */
    @VisibleForTesting
    static boolean isNetworkScheme(String scheme) {
        return "http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme);
    }
}
