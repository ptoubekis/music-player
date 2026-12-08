package com.ptoubekis.musicplayer.data;

import android.net.Uri;
import android.os.Build;
import android.os.Parcel;
import android.os.Parcelable;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.concurrent.TimeUnit;

public class PlaylistItem implements Parcelable {

    private final long id;
    private final String title;
    private final String artist;
    private final String url;
    private final Uri uri;
    private final long mediaId;
    private final int durationMillis;
    private final long albumId;
    private final String notes;
    private final long creationTime;
    private final long lastModifiedTime;
    private final int type;
    private final long playlistId;
    public static final long MEDIA_ID_UNKNOWN = 0;
    public static final int DURATION_UNKNOWN = -1;
    public static final long ALBUM_ID_UNKNOWN = 0;
    public static final int TYPE_LOCAL = 1;
    public static final int TYPE_EXTERNAL = 2;
    public static final long PLAYLIST_ID_NONE = 0;

    private PlaylistItem(long id,
                         String title,
                         String artist,
                         String url,
                         Uri uri,
                         long mediaId,
                         int durationMillis,
                         long albumId,
                         String notes,
                         long creationTime,
                         long lastModifiedTime,
                         int type,
                         long playlistId) {
        this.id = id;
        this.title = title;
        this.artist = artist;
        this.url = url;
        this.uri = uri;
        this.mediaId = mediaId;
        this.durationMillis = durationMillis;
        this.albumId = albumId;
        this.notes = notes;
        this.creationTime = creationTime;
        this.lastModifiedTime = lastModifiedTime;
        this.type = type;
        this.playlistId = playlistId;
    }

    protected PlaylistItem(Parcel in) {
        id = in.readLong();
        title = in.readString();
        artist = in.readString();
        url = in.readString();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            uri = in.readParcelable(Uri.class.getClassLoader(), Uri.class);
        } else {
            //noinspection deprecation
            uri = in.readParcelable(Uri.class.getClassLoader());
        }
        mediaId = in.readLong();
        durationMillis = in.readInt();
        albumId = in.readLong();
        notes = in.readString();
        creationTime = in.readLong();
        lastModifiedTime = in.readLong();
        type = in.readInt();
        playlistId = in.readLong();
    }

    public static final Creator<PlaylistItem> CREATOR = new Creator<>() {
        @Override
        public PlaylistItem createFromParcel(Parcel in) {
            return new PlaylistItem(in);
        }

        @Override
        public PlaylistItem[] newArray(int size) {
            return new PlaylistItem[size];
        }
    };

    public long getId() {
        return this.id;
    }

    public String getTitle() {
        return title == null ? "" : title;
    }

    @Nullable
    public String getArtist() {
        return artist;
    }

    @Nullable
    public String getUrl() {
        return url;
    }

    public boolean hasUrl() {
        return url != null && !url.isEmpty();
    }

    @Nullable
    public Uri getUri() {
        return uri;
    }

    public boolean hasUri() {
        return uri != null;
    }

    public long getMediaId() {
        return mediaId;
    }

    /**
     * @return the duration of the media item in milliseconds or {@code DURATION_UNKNOWN} if the
     * duration is not saved
     */
    public int getDurationMillis() {
        return durationMillis;
    }

    /**
     * @return the album id or {@code ALBUM_ID_UNKNOWN} if unknown
     */
    public long getAlbumId() {
        return albumId;
    }

    public String getNotes() {
        return notes;
    }

    /**
     * @return the creation time's timestamp (in seconds) or -1 if unknown
     */
    public long getCreationTime() {
        return creationTime;
    }

    /**
     * @return last modified timestamp (in seconds) or -1 if unknown
     */
    public long getLastModifiedTime() {
        return lastModifiedTime;
    }

    public int getType() {
        return type;
    }

    /**
     * @return the id of the playlist that contains this item or {@code PLAYLIST_ID_NONE} if the
     * item is not stored in a playlist
     */
    public long getPlaylistId() {
        return playlistId;
    }

    @Override
    public int describeContents() {
        return 0;
    }

    @Override
    public void writeToParcel(@NonNull Parcel parcel, int i) {
        parcel.writeLong(id);
        parcel.writeString(title);
        parcel.writeString(artist);
        parcel.writeString(url);
        parcel.writeParcelable(uri, i);
        parcel.writeLong(mediaId);
        parcel.writeInt(durationMillis);
        parcel.writeLong(albumId);
        parcel.writeString(notes);
        parcel.writeLong(creationTime);
        parcel.writeLong(lastModifiedTime);
        parcel.writeInt(type);
        parcel.writeLong(playlistId);
    }

    public static class Builder {

        private long id;
        private String title;
        private String artist;
        private String url;
        private Uri uri;
        private long mediaId;
        private int durationMillis;
        private long albumId;
        private String notes;
        private long creationTime;
        private long lastModifiedTime;
        private int type;
        private long playlistId;

        public Builder() {
            this.id = 0;
            this.mediaId = MEDIA_ID_UNKNOWN;
            this.durationMillis = DURATION_UNKNOWN;
            this.albumId = ALBUM_ID_UNKNOWN;
            this.creationTime = -1;
            this.lastModifiedTime = -1;
            this.type = TYPE_LOCAL;
            this.playlistId = PLAYLIST_ID_NONE;
        }

        public Builder setId(long id) {
            this.id = id;
            return this;
        }

        public Builder setTitle(String title) {
            this.title = title;
            return this;
        }

        public Builder setArtist(String artist) {
            this.artist = artist;
            return this;
        }

        public Builder setUrl(String url) {
            this.url = url;
            return this;
        }

        public Builder setUri(Uri uri) {
            this.uri = uri;
            return this;
        }

        public Builder setMediaId(long mediaId) {
            if (mediaId <= 0) {
                this.mediaId = MEDIA_ID_UNKNOWN;
            } else {
                this.mediaId = mediaId;
            }
            return this;
        }

        /**
         * Sets the duration of the playlist item.
         *
         * @param durationMillis the duration in milliseconds
         * @return the builder to allow chaining
         * @throws IllegalArgumentException if the duration is negative and not
         *                                  {@link #DURATION_UNKNOWN}
         */
        public Builder setDuration(int durationMillis) throws IllegalArgumentException {
            if (durationMillis < 0 && durationMillis != DURATION_UNKNOWN) {
                throw new IllegalArgumentException("Illegal value for duration");
            }
            this.durationMillis = durationMillis;
            return this;
        }

        public Builder setAlbumId(long albumId) {
            if (albumId <= 0) {
                this.albumId = ALBUM_ID_UNKNOWN;
            } else {
                this.albumId = albumId;
            }
            return this;
        }

        public Builder setType(int type) throws IllegalArgumentException {
            if (type != TYPE_LOCAL && type != TYPE_EXTERNAL) {
                throw new IllegalArgumentException("Illegal value for type");
            }
            this.type = type;
            return this;
        }

        public Builder setPlaylistId(long playlistId) {
            this.playlistId = playlistId;
            return this;
        }

        public Builder setNotes(String notes) {
            this.notes = notes;
            return this;
        }

        public Builder setCreationTime(long creationTime) {
            this.creationTime = creationTime;
            return this;
        }

        public Builder setLastModifiedTime(long lastModifiedTime) {
            this.lastModifiedTime = lastModifiedTime;
            return this;
        }

        public Builder setCreationTimeToNow() {
            return this.setCreationTime(TimeUnit.MILLISECONDS.toSeconds(System.currentTimeMillis()));
        }

        public Builder setLastModifiedTimeToNow() {
            return this.setLastModifiedTime(TimeUnit.MILLISECONDS.toSeconds(System.currentTimeMillis()));
        }

        public PlaylistItem build() {
            return new PlaylistItem(id, title, artist, url, uri, mediaId, durationMillis, albumId, notes,
                    creationTime, lastModifiedTime, type, playlistId);
        }
    }
}
