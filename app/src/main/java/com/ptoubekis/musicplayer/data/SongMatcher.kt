package com.ptoubekis.musicplayer.data

/**
 * Finds the songs of [albums] that match playlist items, with the same result as
 * [DataConverters.findSongFromPlaylistItemInAlbumList], in constant time per item instead of a
 * scan of every song.
 *
 * Built for one album list, which must not change afterwards. The index is built on first use, in
 * the album order, so that the first matching song wins as in a scan. It can be used on any
 * thread.
 */
class SongMatcher(val albums: List<Album>) {

    private data class ArtistAndTitle(val artist: String, val title: String)

    private class Index(albums: List<Album>) {
        val byMediaId = HashMap<Long, Song>()
        val byArtistAndTitle = HashMap<ArtistAndTitle, Song>()

        init {
            for (album in albums) {
                for (song in album.songList) {
                    // Ids that are not positive are unknown, so they never match
                    if (song.mediaId > 0) {
                        byMediaId.putIfAbsent(song.mediaId, song)
                    }
                    // A null artist matches an empty one, see DataConverters.sameString
                    val artist = song.artist.orEmpty()
                    song.fullName?.let { byArtistAndTitle.putIfAbsent(ArtistAndTitle(artist, it), song) }
                    song.title?.let { byArtistAndTitle.putIfAbsent(ArtistAndTitle(artist, it), song) }
                }
            }
        }
    }

    // Synchronized, so that concurrent first uses build it once
    private val index by lazy { Index(albums) }

    /**
     * Returns the first song with the media id of [item], or else the first song with its artist
     * and, as its full name or its title, the title of [item], or `null` if none matches.
     */
    fun find(item: PlaylistItem): Song? {
        if (item.mediaId > 0) {
            index.byMediaId[item.mediaId]?.let { return it }
        }
        val title = item.title ?: return null
        return index.byArtistAndTitle[ArtistAndTitle(item.artist.orEmpty(), title)]
    }

    /**
     * Returns a copy of [items] where each local item that matches a song takes the song's
     * information.
     */
    fun fillSongInfo(items: List<PlaylistItem>): List<PlaylistItem> {
        return items.map { item ->
            if (item.type != PlaylistItem.TYPE_LOCAL) return@map item
            val song = find(item) ?: return@map item
            DataConverters.fillPlaylistItemFromSong(item, song)
        }
    }

    /**
     * Returns the songs that match the local [items], in the order of the items. Items that are
     * not local or that match no song are skipped.
     */
    fun resolveSongs(items: List<PlaylistItem>): List<Song> {
        return items.filter { it.type == PlaylistItem.TYPE_LOCAL }.mapNotNull { find(it) }
    }
}
