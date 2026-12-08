package com.ptoubekis.musicplayer.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import kotlin.random.Random

class SongMatcherTest {

    private fun song(mediaId: Long, title: String?, artist: String?, fullName: String? = title) =
        Song(1, fullName, 1000, mediaId, null, title, artist, 0L)

    private fun album(id: Long, vararg songs: Song): Album {
        val album = Album(id, "Album artist", "Album $id")
        songs.forEach { album.addSong(it) }
        return album
    }

    private fun item(
        mediaId: Long,
        title: String?,
        artist: String?,
        type: Int = PlaylistItem.TYPE_LOCAL
    ): PlaylistItem = PlaylistItem.Builder()
        .setId(1L)
        .setMediaId(mediaId)
        .setTitle(title)
        .setArtist(artist)
        .setType(type)
        .build()

    @Test
    fun find_prefersMediaIdOverTitleInEarlierAlbum() {
        val byTitle = song(1, "Song", "A")
        val byMediaId = song(42, "Other", "B")
        val matcher = SongMatcher(listOf(album(1, byTitle), album(2, byMediaId)))

        assertSame(byMediaId, matcher.find(item(42, "Song", "A")))
    }

    @Test
    fun find_unknownMediaId_matchesByTitleAndArtist() {
        val song = song(5, "Song", "A")
        val matcher = SongMatcher(listOf(album(1, song)))

        assertSame(song, matcher.find(item(99, "Song", "A")))
        assertSame(song, matcher.find(item(PlaylistItem.MEDIA_ID_UNKNOWN, "Song", "A")))
    }

    @Test
    fun find_duplicateTitles_firstAlbumWins() {
        val first = song(1, "Song", "A")
        val second = song(2, "Song", "A")
        val matcher = SongMatcher(listOf(album(1, first), album(2, second)))

        assertSame(first, matcher.find(item(0, "Song", "A")))
        // Another album order, e.g. after an album is promoted, gives the other song
        assertSame(second, SongMatcher(listOf(album(2, second), album(1, first)))
            .find(item(0, "Song", "A")))
    }

    @Test
    fun find_matchesFullNameOrTitle() {
        val song = song(1, "Song", "A", fullName = "01 - Song")
        val matcher = SongMatcher(listOf(album(1, song)))

        assertSame(song, matcher.find(item(0, "01 - Song", "A")))
        assertSame(song, matcher.find(item(0, "Song", "A")))
    }

    @Test
    fun find_nullAndEmptyArtistsMatchEachOther() {
        val noArtist = song(1, "Song", null)
        val matcher = SongMatcher(listOf(album(1, noArtist)))

        assertSame(noArtist, matcher.find(item(0, "Song", "")))
        assertSame(noArtist, matcher.find(item(0, "Song", null)))
        assertNull(matcher.find(item(0, "Song", "A")))
    }

    @Test
    fun find_noMatch() {
        val matcher = SongMatcher(listOf(album(1, song(1, "Song", "A"))))

        assertNull(matcher.find(item(0, null, "A")))
        assertNull(matcher.find(item(0, "song", "A")))
        assertNull(matcher.find(item(0, "Song", "B")))
        assertNull(SongMatcher(emptyList()).find(item(1, "Song", "A")))
    }

    @Test
    fun fillSongInfo_fillsOnlyMatchingLocalItems() {
        val song = song(1, "Library title", "Library artist")
        val matcher = SongMatcher(listOf(album(1, song)))
        val local = item(1, "Old", "Old")
        val external = item(1, "Old", "Old", PlaylistItem.TYPE_EXTERNAL)
        val unmatched = item(2, "Old", "Old")

        val filled = matcher.fillSongInfo(listOf(local, external, unmatched))

        assertEquals("Library title", filled[0].title)
        assertSame(external, filled[1])
        assertSame(unmatched, filled[2])
    }

    @Test
    fun resolveSongs_skipsExternalAndUnmatchedItems() {
        val a = song(1, "A", "X")
        val b = song(2, "B", "X")
        val matcher = SongMatcher(listOf(album(1, a, b)))

        val songs = matcher.resolveSongs(listOf(
            item(2, null, null),
            item(1, null, null, PlaylistItem.TYPE_EXTERNAL),
            item(3, "None", "X"),
            item(0, "A", "X"),
        ))

        assertEquals(listOf(b, a), songs)
    }

    /** The matcher gives the same song as the scan it replaces, on libraries with duplicates. */
    @Test
    fun find_agreesWithLinearScan() {
        val random = Random(1234)
        val titles = listOf("A", "B", "C", "", null)
        val artists = listOf("X", "Y", "", null)
        repeat(200) {
            val albums = (1L..random.nextLong(1, 6)).map { albumId ->
                val songs = (0 until random.nextInt(0, 6)).map {
                    song(
                        mediaId = random.nextLong(-1, 8),
                        title = titles.random(random),
                        artist = artists.random(random),
                        fullName = titles.random(random)
                    )
                }
                album(albumId, *songs.toTypedArray())
            }
            val matcher = SongMatcher(albums)
            repeat(20) {
                val item = item(
                    random.nextLong(-1, 10), titles.random(random), artists.random(random)
                )
                assertSame(
                    DataConverters.findSongFromPlaylistItemInAlbumList(albums, item),
                    matcher.find(item)
                )
            }
        }
    }
}
