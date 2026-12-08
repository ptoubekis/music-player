package com.ptoubekis.musicplayer.data;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.List;
import java.util.concurrent.TimeUnit;

public class DataConverters {

    public static Song getSongFromPlaylistItem(@NonNull PlaylistItem item) {
        int duration = item.getDurationMillis();
        long albumId = item.getAlbumId();
        return new Song(
                -1,
                item.getTitle(),
                duration == PlaylistItem.DURATION_UNKNOWN ? Song.DURATION_UNKNOWN : duration,
                item.getMediaId(),
                null,
                item.getTitle(),
                item.getArtist(),
                albumId == PlaylistItem.ALBUM_ID_UNKNOWN ? Song.ALBUM_ID_UNKNOWN : albumId
        );
    }

    /**
     * Returns the song with the media id of the item or, if there is none, the first song with
     * its title and artist. Returns null if no song matches.
     */
    @Nullable
    public static Song findSongFromPlaylistItem(List<Song> songs, PlaylistItem item) {
        for (Song song : songs) {
            if (matchesMediaId(song, item)) {
                return song;
            }
        }
        for (Song song : songs) {
            if (matchesTitleAndArtist(song, item)) {
                return song;
            }
        }
        return null;
    }

    /**
     * Same as {@link #findSongFromPlaylistItem}, searching the songs of all the albums.
     */
    @Nullable
    public static Song findSongFromPlaylistItemInAlbumList(List<Album> albums, PlaylistItem item) {
        for (Album album : albums) {
            for (Song song : album.getSongList()) {
                if (matchesMediaId(song, item)) {
                    return song;
                }
            }
        }
        for (Album album : albums) {
            for (Song song : album.getSongList()) {
                if (matchesTitleAndArtist(song, item)) {
                    return song;
                }
            }
        }
        return null;
    }

    private static boolean sameString(@Nullable String a, @Nullable String b) {
        boolean isAEmpty = (a == null || a.isEmpty());
        boolean isBEmpty = (b == null || b.isEmpty());
        if (isAEmpty && isBEmpty) {
            return true;
        }
        return a != null && a.equals(b);
    }

    private static boolean matchesMediaId(@NonNull Song song, @NonNull PlaylistItem item) {
        // Ids that are not positive are unknown, so they never match
        return item.getMediaId() > 0 && song.getMediaId() == item.getMediaId();
    }

    private static boolean matchesTitleAndArtist(@NonNull Song song, @NonNull PlaylistItem item) {
        return sameString(item.getArtist(), song.getArtist())
                && item.getTitle() != null
                && (item.getTitle().equals(song.getFullName()) || item.getTitle().equals(song.getTitle()));
    }

    public static PlaylistItem fillPlaylistItemFromSong(PlaylistItem item, Song s) {
        int duration = s.getDuration();
        if (duration < 0) {
            duration = PlaylistItem.DURATION_UNKNOWN;
        }
        return new PlaylistItem.Builder()
                .setId(item.getId())
                .setTitle(s.getTitle())
                .setArtist(s.getArtist())
                .setAlbumId(s.getAlbumId())
                .setDuration(duration)
                .setUri(s.getUri())
                .setMediaId(s.getMediaId())
                .setNotes(item.getNotes())
                .setCreationTime(item.getCreationTime())
                .setLastModifiedTime(item.getLastModifiedTime())
                .setType(item.getType())
                .setPlaylistId(item.getPlaylistId())
                .build();
    }

    public static PlaylistItem getPlaylistItemFrom(QueueItem queueItem) {
        long now = TimeUnit.MILLISECONDS.toSeconds(System.currentTimeMillis());
        long duration = queueItem.getDuration();
        PlaylistItem.Builder builder = new PlaylistItem.Builder();
        builder.setTitle(queueItem.getTitle())
                .setArtist(queueItem.getArtist())
                .setMediaId(queueItem.getMediaId())
                .setCreationTime(now)
                .setLastModifiedTime(now)
                .setType(PlaylistItem.TYPE_LOCAL);
        if (duration >= 0) {
            builder.setDuration((int) duration);
        }
        return builder.build();
    }
}
