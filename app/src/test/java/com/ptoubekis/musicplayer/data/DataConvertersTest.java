package com.ptoubekis.musicplayer.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

public class DataConvertersTest {

    @Test
    public void builder_playlistIdDefaultsToNone() {
        PlaylistItem item = new PlaylistItem.Builder().build();
        assertEquals(PlaylistItem.PLAYLIST_ID_NONE, item.getPlaylistId());
    }

    @Test
    public void fillPlaylistItemFromSong_keepsPlaylistFields() {
        PlaylistItem item = new PlaylistItem.Builder()
                .setId(12)
                .setTitle("Old title")
                .setArtist("Artist")
                .setNotes("notes")
                .setCreationTime(100)
                .setLastModifiedTime(200)
                .setType(PlaylistItem.TYPE_LOCAL)
                .setPlaylistId(7)
                .build();
        Song song = new Song(1, "Artist - Title", 1000, 55, null, "Title", "Artist", 3);

        PlaylistItem filled = DataConverters.fillPlaylistItemFromSong(item, song);

        assertEquals(7, filled.getPlaylistId());
        assertEquals(12, filled.getId());
        assertEquals("notes", filled.getNotes());
        assertEquals(100, filled.getCreationTime());
        assertEquals(200, filled.getLastModifiedTime());
        assertEquals(PlaylistItem.TYPE_LOCAL, filled.getType());
        assertEquals("Title", filled.getTitle());
        assertEquals(55, filled.getMediaId());
    }

    private static Song song(long mediaId, String title, String artist) {
        return new Song(1, title, 1000, mediaId, null, title, artist, 3);
    }

    private static PlaylistItem item(long mediaId, String title, String artist) {
        return new PlaylistItem.Builder()
                .setMediaId(mediaId)
                .setTitle(title)
                .setArtist(artist)
                .build();
    }

    @Test
    public void findSongFromPlaylistItem_prefersMediaIdOverEarlierTitleMatch() {
        Song studio = song(10, "Song X", "A");
        Song live = song(42, "Song X", "A");

        Song found = DataConverters.findSongFromPlaylistItem(
                Arrays.asList(studio, live), item(42, "Song X", "A"));

        assertSame(live, found);
    }

    @Test
    public void findSongFromPlaylistItem_fallsBackToTitleAndArtist() {
        Song other = song(10, "Other", "A");
        Song match = song(11, "Song X", "A");

        Song found = DataConverters.findSongFromPlaylistItem(
                Arrays.asList(other, match), item(99, "Song X", "A"));

        assertSame(match, found);
    }

    @Test
    public void findSongFromPlaylistItem_unknownIdsDoNotMatch() {
        Song unknown = song(Song.MEDIA_ID_UNKNOWN, "Other", "B");

        Song found = DataConverters.findSongFromPlaylistItem(
                Arrays.asList(unknown), item(Song.MEDIA_ID_UNKNOWN, "Song X", "A"));

        assertNull(found);
    }

    @Test
    public void findSongFromPlaylistItemInAlbumList_prefersMediaIdInLaterAlbum() {
        Album studioAlbum = new Album(1, "A", "Studio");
        Song studio = song(10, "Song X", "A");
        studioAlbum.addSong(studio);
        Album liveAlbum = new Album(2, "A", "Live");
        Song live = song(42, "Song X", "A");
        liveAlbum.addSong(live);
        List<Album> albums = Arrays.asList(studioAlbum, liveAlbum);

        Song found = DataConverters.findSongFromPlaylistItemInAlbumList(albums, item(42, "Song X", "A"));

        assertSame(live, found);
    }
}
