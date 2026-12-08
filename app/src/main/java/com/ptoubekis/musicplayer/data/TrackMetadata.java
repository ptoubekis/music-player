package com.ptoubekis.musicplayer.data;

import androidx.annotation.Nullable;

/**
 * The metadata of a library track, as stored by the media store. Text values are null and
 * numeric values are {@link #UNKNOWN} when the media store does not provide them.
 */
public final class TrackMetadata {

    public static final int UNKNOWN = -1;

    private final long mediaId;
    @Nullable
    private final String title;
    @Nullable
    private final String artist;
    @Nullable
    private final String album;
    private final long albumId;
    private final int trackNumber;
    private final int discNumber;
    private final int year;
    private final int duration;
    @Nullable
    private final String fileName;
    @Nullable
    private final String folder;
    private final long size;
    @Nullable
    private final String mimeType;
    private final long dateAdded;

    private TrackMetadata(Builder builder) {
        this.mediaId = builder.mediaId;
        this.title = builder.title;
        this.artist = builder.artist;
        this.album = builder.album;
        this.albumId = builder.albumId;
        this.trackNumber = builder.trackNumber;
        this.discNumber = builder.discNumber;
        this.year = builder.year;
        this.duration = builder.duration;
        this.fileName = builder.fileName;
        this.folder = builder.folder;
        this.size = builder.size;
        this.mimeType = builder.mimeType;
        this.dateAdded = builder.dateAdded;
    }

    public long getMediaId() {
        return mediaId;
    }

    @Nullable
    public String getTitle() {
        return title;
    }

    @Nullable
    public String getArtist() {
        return artist;
    }

    @Nullable
    public String getAlbum() {
        return album;
    }

    /**
     * @return the media store id of the track's album, or {@link Song#ALBUM_ID_UNKNOWN}
     */
    public long getAlbumId() {
        return albumId;
    }

    /**
     * @return the number of the track in its disc, or {@link #UNKNOWN}
     */
    public int getTrackNumber() {
        return trackNumber;
    }

    /**
     * @return the number of the disc that contains the track, or {@link #UNKNOWN}
     */
    public int getDiscNumber() {
        return discNumber;
    }

    /**
     * @return the year the track was recorded, or {@link #UNKNOWN}
     */
    public int getYear() {
        return year;
    }

    /**
     * @return the duration in milliseconds, or {@link #UNKNOWN}
     */
    public int getDuration() {
        return duration;
    }

    /**
     * @return the name of the track's file, including its extension
     */
    @Nullable
    public String getFileName() {
        return fileName;
    }

    /**
     * @return the path of the folder that contains the track's file, relative to its storage
     * volume
     */
    @Nullable
    public String getFolder() {
        return folder;
    }

    /**
     * @return the size of the track's file in bytes, or {@link #UNKNOWN}
     */
    public long getSize() {
        return size;
    }

    @Nullable
    public String getMimeType() {
        return mimeType;
    }

    /**
     * @return the time the track was added to the media store, in milliseconds since the epoch,
     * or {@link #UNKNOWN}
     */
    public long getDateAdded() {
        return dateAdded;
    }

    public static final class Builder {
        private final long mediaId;
        private String title;
        private String artist;
        private String album;
        private long albumId = Song.ALBUM_ID_UNKNOWN;
        private int trackNumber = UNKNOWN;
        private int discNumber = UNKNOWN;
        private int year = UNKNOWN;
        private int duration = UNKNOWN;
        private String fileName;
        private String folder;
        private long size = UNKNOWN;
        private String mimeType;
        private long dateAdded = UNKNOWN;

        public Builder(long mediaId) {
            this.mediaId = mediaId;
        }

        public Builder setTitle(@Nullable String title) {
            this.title = title;
            return this;
        }

        public Builder setArtist(@Nullable String artist) {
            this.artist = artist;
            return this;
        }

        public Builder setAlbum(@Nullable String album) {
            this.album = album;
            return this;
        }

        public Builder setAlbumId(long albumId) {
            this.albumId = albumId;
            return this;
        }

        public Builder setTrackNumber(int trackNumber) {
            this.trackNumber = trackNumber;
            return this;
        }

        public Builder setDiscNumber(int discNumber) {
            this.discNumber = discNumber;
            return this;
        }

        public Builder setYear(int year) {
            this.year = year;
            return this;
        }

        public Builder setDuration(int duration) {
            this.duration = duration;
            return this;
        }

        public Builder setFileName(@Nullable String fileName) {
            this.fileName = fileName;
            return this;
        }

        public Builder setFolder(@Nullable String folder) {
            this.folder = folder;
            return this;
        }

        public Builder setSize(long size) {
            this.size = size;
            return this;
        }

        public Builder setMimeType(@Nullable String mimeType) {
            this.mimeType = mimeType;
            return this;
        }

        public Builder setDateAdded(long dateAdded) {
            this.dateAdded = dateAdded;
            return this;
        }

        public TrackMetadata build() {
            return new TrackMetadata(this);
        }
    }
}
