package com.ptoubekis.musicplayer.data;

import android.net.Uri;

import androidx.annotation.Nullable;

import java.util.Objects;

public class MediaMetadata {

    public String title;
    public String artist;
    public int duration;
    public Uri albumArtUri;

    public static final int DURATION_UNKNOWN = -1;

    // Lets a StateFlow skip publishing metadata that hasn't changed
    @Override
    public boolean equals(@Nullable Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof MediaMetadata)) {
            return false;
        }
        MediaMetadata other = (MediaMetadata) o;
        return duration == other.duration
                && Objects.equals(title, other.title)
                && Objects.equals(artist, other.artist)
                && Objects.equals(albumArtUri, other.albumArtUri);
    }

    @Override
    public int hashCode() {
        return Objects.hash(title, artist, duration, albumArtUri);
    }
}
