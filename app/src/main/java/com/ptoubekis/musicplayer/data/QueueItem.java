package com.ptoubekis.musicplayer.data;

import android.net.Uri;

import java.util.Objects;

public class QueueItem {

    private final String title;
    private final String artist;
    private final int duration;
    private final long mediaId;
    private final Uri albumArtUri;
    private final boolean active;
    private final boolean error;
    public static final int DURATION_UNKNOWN = -1;
    public static final long MEDIA_ID_UNKNOWN = 0;

    public QueueItem(String title, String artist, int duration, long mediaId, Uri albumArtUri, boolean active) {
        this(title, artist, duration, mediaId, albumArtUri, active, false);
    }

    public QueueItem(String title, String artist, int duration, long mediaId, Uri albumArtUri,
                     boolean active, boolean error) {
        this.title = title;
        this.artist = artist;
        this.duration = duration;
        this.mediaId = mediaId;
        this.albumArtUri = albumArtUri;
        this.active = active;
        this.error = error;
    }

    public String getTitle() {
        return title;
    }

    public String getArtist() {
        return artist;
    }

    public int getDuration() {
        return duration;
    }

    public long getMediaId() {
        return mediaId;
    }

    public Uri getAlbumArtUri() {
        return albumArtUri;
    }

    public boolean isActive() {
        return active;
    }

    /** Whether the item failed to play. */
    public boolean hasError() {
        return error;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        QueueItem queueItem = (QueueItem) o;
        return Objects.equals(title, queueItem.title)
                && Objects.equals(artist, queueItem.artist)
                && duration == queueItem.duration
                && mediaId == queueItem.mediaId
                && Objects.equals(albumArtUri, queueItem.albumArtUri)
                && active == queueItem.active
                && error == queueItem.error;
    }

    @Override
    public int hashCode() {
        return Objects.hash(title, artist, duration, mediaId, albumArtUri, active, error);
    }
}
