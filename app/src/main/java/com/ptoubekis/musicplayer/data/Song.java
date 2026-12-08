package com.ptoubekis.musicplayer.data;

import android.net.Uri;
import android.os.Build;
import android.os.Parcel;
import android.os.Parcelable;

import java.io.Serializable;

import androidx.annotation.NonNull;

public class Song implements Serializable, Comparable<Song>, Parcelable {

    private final int diskTrackNumber;
    private final String fullName;
    private final int duration; // in milliseconds
    private final long mediaId;
    private final Uri uri;
    private final String title;
    private final String artist;
    private final long albumId;
    public static final int DURATION_UNKNOWN = -1;
    public static final int MEDIA_ID_UNKNOWN = 0;
    public static final long ALBUM_ID_UNKNOWN = 0;

    public Song(int diskTrackNumber, String fullName, int duration, long mediaId, Uri uri,
                String title, String artist, long albumId) {
        this.diskTrackNumber = diskTrackNumber;
        this.fullName = fullName;
        this.duration = duration;
        this.mediaId = mediaId;
        this.uri = uri;
        this.title = title;
        this.artist = artist;
        this.albumId = albumId;
    }

    protected Song(Parcel in) {
        diskTrackNumber = in.readInt();
        fullName = in.readString();
        duration = in.readInt();
        mediaId = in.readLong();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            uri = in.readParcelable(Uri.class.getClassLoader(), Uri.class);
        } else {
            //noinspection deprecation
            uri = in.readParcelable(Uri.class.getClassLoader());
        }
        title = in.readString();
        artist = in.readString();
        albumId = in.readLong();
    }

    /**
     * Returns the track number of this song on the album, if any. This number encodes both the
     * track number and the disc number. For multi-disc sets, this number will be 1xxx for tracks on
     * the first disc, 2xxx for tracks on the second disc, etc.
     *
     * @return the combined disk and track number of this song on the album
     */
    public int getDiskTrackNumber() {
        return diskTrackNumber;
    }

    public String getFullName() {
        return fullName;
    }

    public String getTitle() {
        return title;
    }

    public String getArtist() {
        return artist;
    }

    /**
     * Returns the media id of the track. If the media id is unknown, it returns MEDIA_ID_UNKNOWN.
     *
     * @return the media id of the track
     */
    public long getMediaId() {
        return mediaId;
    }

    public Uri getUri() {
        return uri;
    }

    /**
     * Returns the album id of the track. If the album id is unknown, it returns ALBUM_ID_UNKNOWN.
     *
     * @return the album id of the track
     */
    public long getAlbumId() {
        return albumId;
    }

    public static final Creator<Song> CREATOR = new Creator<>() {
        @Override
        public Song createFromParcel(Parcel in) {
            return new Song(in);
        }

        @Override
        public Song[] newArray(int size) {
            return new Song[size];
        }
    };

    /**
     * Returns the duration of the song in milliseconds. Returns a non-negative value if the
     * duration is known, otherwise returns {@link DURATION_UNKNOWN}.
     *
     * @return the duration of the song in milliseconds
     */
    public int getDuration() {
        return this.duration;
    }

    /**
     * Returns a String representation of time in the form m:ss or an empty String if millis < 0
     *
     * @param millis time in milliseconds
     * @return a String representation of the given time
     */
    public static String millisToString(int millis) {
        if (millis < 0) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        int seconds = millis / 1000;
        sb.append(seconds / 60).append(':');
        seconds %= 60;
        if (seconds < 10) {
            sb.append('0');
        }
        sb.append(seconds);
        return sb.toString();
    }

    @Override
    public int compareTo(Song s) {
        if (albumId != s.albumId) {
            return Long.compare(albumId, s.albumId);
        }
        if (diskTrackNumber != s.diskTrackNumber) {
            return Integer.compare(diskTrackNumber, s.diskTrackNumber);
        }
        if (title == null) {
            if (s.title == null) {
                return 0;
            }
            return -1;
        }
        if (s.title == null) {
            return 1;
        }
        return title.compareToIgnoreCase(s.title);
    }

    @Override
    public int describeContents() {
        return 0;
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeInt(diskTrackNumber);
        dest.writeString(fullName);
        dest.writeInt(duration);
        dest.writeLong(mediaId);
        dest.writeParcelable(uri, flags);
        dest.writeString(title);
        dest.writeString(artist);
        dest.writeLong(albumId);
    }

    @NonNull
    @Override
    public String toString() {
        if (title == null) return "???";
        if (artist == null) return title;
        return title + " - " + artist;
    }
}
