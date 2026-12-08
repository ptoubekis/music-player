package com.ptoubekis.musicplayer.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ArtistTest {

    private fun song(artist: String?, albumId: Long) =
        Song(1, "file", 1000, 1, null, "title", artist, albumId)

    private fun album(id: Long, vararg songs: Song) =
        Album(id, "album artist", "album $id").apply { songs.forEach { addSong(it) } }

    @Test
    fun groupArtists_countsTracksPerArtistAndSortsByName() {
        val albums = listOf(
            album(1, song("beta", 1), song("Alpha", 1)),
            album(2, song("alpha", 2), song("Beta", 2), song("Beta", 2)),
        )

        val artists = Artist.groupArtists(albums)

        assertEquals(
            listOf(
                Artist("Alpha", 1, 1),
                Artist("alpha", 1, 2),
                Artist("beta", 1, 1),
                Artist("Beta", 2, 2),
            ),
            artists
        )
    }

    @Test
    fun groupArtists_mergesBlankAndNullArtistsLastAndTrimsNames() {
        val albums = listOf(
            album(1, song(null, 1), song("  ", 1), song(" Zed ", 1)),
            album(2, song("Zed", 2)),
        )

        val artists = Artist.groupArtists(albums)

        assertEquals(listOf(Artist("Zed", 2, 1), Artist(null, 2, 1)), artists)
    }

    @Test
    fun groupArtists_usesAlbumIdWhenSongAlbumIdIsUnknown() {
        val albums = listOf(album(7, song("A", Song.ALBUM_ID_UNKNOWN)))

        assertEquals(listOf(Artist("A", 1, 7)), Artist.groupArtists(albums))
    }

    @Test
    fun groupArtists_emptyLibrary() {
        assertEquals(emptyList<Artist>(), Artist.groupArtists(emptyList()))
    }

    @Test
    fun songsOf_returnsArtistSongsInAlbumOrder() {
        val a1 = song("A", 1)
        val b1 = song("B", 1)
        val a2 = song(" A ", 2)
        val albums = listOf(album(2, a2), album(1, a1, b1))

        assertEquals(listOf(a2, a1), Artist.songsOf(albums, "A"))
        assertEquals(listOf(b1), Artist.songsOf(albums, "B"))
        assertEquals(emptyList<Song>(), Artist.songsOf(albums, "C"))
    }

    @Test
    fun songsOf_unknownArtistMatchesNullAndBlankArtists() {
        val none = song(null, 1)
        val blank = song(" ", 1)
        val albums = listOf(album(1, none, song("A", 1), blank))

        assertEquals(listOf(none, blank), Artist.songsOf(albums, null))
    }

    @Test
    fun albumsOf_returnsAlbumsWithArtistTracksInOrder() {
        val album1 = album(1, song("A", 1), song("B", 1))
        val album2 = album(2, song("B", 2))
        val album3 = album(3, song(null, 3), song("A", 3))
        val albums = listOf(album3, album2, album1)

        assertEquals(listOf(album3, album1), Artist.albumsOf(albums, "A"))
        assertEquals(listOf(album2, album1), Artist.albumsOf(albums, "B"))
        assertEquals(listOf(album3), Artist.albumsOf(albums, null))
    }
}
