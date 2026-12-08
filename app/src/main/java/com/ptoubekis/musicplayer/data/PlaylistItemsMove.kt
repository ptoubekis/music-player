package com.ptoubekis.musicplayer.data

import java.io.Serializable

/**
 * The items to move out of a playlist.
 *
 * @property playlistId the playlist that contains the items
 * @property order the ids of all the items of the playlist, in the order to save them with. The
 * moved items keep their relative order too.
 * @property itemIds the ids of the items to move
 */
data class PlaylistItemsMove(
    val playlistId: Long,
    val order: List<Long>,
    val itemIds: List<Long>,
) : Serializable {
    companion object {
        private const val serialVersionUID = 1L
    }
}
