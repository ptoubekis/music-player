package com.ptoubekis.musicplayer.data

/**
 * An artist of the library's tracks.
 *
 * @property name the artist's name, or null for the tracks with no artist
 * @property trackCount the number of the artist's tracks in the library
 * @property albumArtAlbumId the id of one of the artist's albums, used to show its album art
 */
data class Artist(val name: String?, val trackCount: Int, val albumArtAlbumId: Long) {

    companion object {

        /**
         * Groups the songs of [albums] by their artist. The artists are sorted by name, ignoring
         * case, with the tracks that have no artist grouped last. Each artist's album art comes
         * from the first of [albums] that contains one of the artist's tracks.
         */
        @JvmStatic
        fun groupArtists(albums: List<Album>): List<Artist> {
            val trackCounts = LinkedHashMap<String?, Int>()
            val albumIds = HashMap<String?, Long>()
            for (album in albums) {
                for (song in album.songList) {
                    val name = artistKey(song)
                    trackCounts[name] = (trackCounts[name] ?: 0) + 1
                    if (name !in albumIds) {
                        val albumId = song.albumId
                        albumIds[name] =
                            if (albumId == Song.ALBUM_ID_UNKNOWN) album.id else albumId
                    }
                }
            }
            return trackCounts
                .map { (name, count) -> Artist(name, count, albumIds.getValue(name)) }
                .sortedWith(compareBy(nullsLast(String.CASE_INSENSITIVE_ORDER)) { it.name })
        }

        /**
         * Returns the songs of the artist named [name] (null for the tracks with no artist), in
         * the order of [albums] and of their songs.
         */
        @JvmStatic
        fun songsOf(albums: List<Album>, name: String?): List<Song> =
            albums.flatMap { album -> album.songList.filter { artistKey(it) == name } }

        /**
         * Returns the albums of [albums] that contain at least one track of the artist named
         * [name] (null for the tracks with no artist), in their order.
         */
        @JvmStatic
        fun albumsOf(albums: List<Album>, name: String?): List<Album> =
            albums.filter { album -> album.songList.any { artistKey(it) == name } }

        /** The name of the artist under which [song] is grouped, or null if it has none. */
        private fun artistKey(song: Song): String? = song.artist?.trim()?.takeIf { it.isNotEmpty() }
    }
}
