package com.ptoubekis.musicplayer.data;

import java.util.Objects;

public class PlaylistInfo {

    private final long id;
    private final String name;
    private final long creationTime;
    private final int trackCount;
    public static final long TIME_UNKNOWN = Long.MIN_VALUE;
    public static final int UNKNOWN = -1;

    public PlaylistInfo(long id, String name, long creationTime, int trackCount) {
        if (id < 0) throw new IllegalArgumentException("id should be non-negative");
        if (trackCount < 0 && trackCount != UNKNOWN) {
            throw new IllegalArgumentException("trackCount should be non-negative or UNKNOWN");
        }
        this.id = id;
        this.name = name;
        this.creationTime = creationTime;
        this.trackCount = trackCount;
    }

    public PlaylistInfo(long id, String name, long creationTime) {
        this(id, name, creationTime, UNKNOWN);
    }

    public PlaylistInfo(String name, long creationTime) {
        this(0, name, creationTime);
    }

    /**
     * @return the id of the playlist in the database, or 0 if it has not been stored in the
     * database yet
     */
    public long getId() {
        return this.id;
    }

    public String getName() {
        return this.name;
    }

    public long getCreationTime() {
        return this.creationTime;
    }

    /**
     * Returns the number of tracks the playlist has or {@code UNKNOWN} if the number is not known.
     *
     * @return the number of tracks of {@code UNKNOWN}
     */
    public int getTrackCount() {
        return this.trackCount;
    }

    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) return false;
        PlaylistInfo that = (PlaylistInfo) o;
        return id == that.id
                && creationTime == that.creationTime
                && trackCount == that.trackCount
                && Objects.equals(name, that.name);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, name, creationTime, trackCount);
    }

    public static class Builder {
        private long id;
        private String name;
        private long creationTime = TIME_UNKNOWN;
        private int trackCount = UNKNOWN;

        public Builder() {
        }

        public Builder(PlaylistInfo playlistInfo) {
            this.id = playlistInfo.id;
            this.name = playlistInfo.name;
            this.creationTime = playlistInfo.creationTime;
            this.trackCount = playlistInfo.trackCount;
        }

        public Builder setId(long id) {
            if (id < 0) {
                throw new IllegalArgumentException("id cannot be negative");
            }
            this.id = id;
            return this;
        }

        public Builder setName(String name) {
            this.name = name;
            return this;
        }

        public Builder setCreationTime(long creationTime) {
            this.creationTime = creationTime;
            return this;
        }

        public Builder setTrackCount(int trackCount) {
            if (trackCount >= 0 || trackCount == UNKNOWN) {
                this.trackCount = trackCount;
            } else {
                throw new IllegalArgumentException("trackCount must be non-negative or UNKNOWN");
            }
            return this;
        }

        public PlaylistInfo build() {
            return new PlaylistInfo(id, name, creationTime, trackCount);
        }
    }
}
