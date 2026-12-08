package com.ptoubekis.musicplayer.repositories

import android.content.Context
import android.database.SQLException
import androidx.lifecycle.LiveData
import androidx.lifecycle.map
import androidx.room3.withWriteTransaction
import com.ptoubekis.musicplayer.data.AppDatabase
import com.ptoubekis.musicplayer.data.AppDatabase.Companion.getDatabase
import com.ptoubekis.musicplayer.data.PlaylistInfo
import com.ptoubekis.musicplayer.data.PlaylistItem
import com.ptoubekis.musicplayer.data.PlaylistItemsMove
import com.ptoubekis.musicplayer.data.dao.PlaylistDao
import com.ptoubekis.musicplayer.data.dao.PlaylistItemDao
import com.ptoubekis.musicplayer.data.entities.Playlist
import com.ptoubekis.musicplayer.data.entities.PlaylistWithTrackCount
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

class PlaylistRepository(context: Context) {
    private val database: AppDatabase = getDatabase(context)
    private val playlistDao: PlaylistDao = database.playlistDao()
    private val playlistItemDao: PlaylistItemDao = database.playlistItemDao()

    @Throws(IOException::class)
    suspend fun findById(id: Long): PlaylistInfo? {
        try {
            val playlist = playlistDao.findById(id)
            return if (playlist != null) getPlaylistInfo(playlist) else null
        } catch (e: SQLException) {
            throw IOException(e)
        }
    }

    @Throws(IOException::class)
    suspend fun findByName(name: String): PlaylistInfo? {
        try {
            val playlist = playlistDao.findByName(name)
            return if (playlist != null) getPlaylistInfo(playlist) else null
        } catch (e: SQLException) {
            throw IOException(e)
        }
    }

    @Throws(IOException::class)
    suspend fun getPlaylists(): List<PlaylistInfo> {
        try {
            val playlists: List<Playlist> = playlistDao.getAll()
            return playlists.map { playlist -> getPlaylistInfo(playlist) }
        } catch (e: SQLException) {
            throw IOException(e)
        }
    }

    @Throws(IOException::class)
    suspend fun getPlaylistsWithTrackCount(): List<PlaylistInfo> {
        try {
            val playlists: List<PlaylistWithTrackCount> = playlistDao.getAllWithTrackCount()
            return playlists.map { playlist -> getPlaylistInfo(playlist) }
        } catch (e: SQLException) {
            throw IOException(e)
        }
    }

    /**
     * Returns the playlist with the given [id], which is `null` while it does not exist.
     */
    fun getPlaylistObservable(id: Long): LiveData<PlaylistInfo?> {
        return playlistDao.findByIdObservable(id).map { playlist ->
            if (playlist != null) getPlaylistInfo(playlist) else null
        }
    }

    /**
     * Returns the playlist, with track count, with the given [id], which is `null` while it does
     * not exist.
     */
    fun getPlaylistWithTrackCountObservable(id: Long): LiveData<PlaylistInfo?> {
        return playlistDao.findByIdWithTrackCountObservable(id).map { playlist ->
            if (playlist != null) getPlaylistInfo(playlist) else null
        }
    }

    fun getPlaylistsObservable(): LiveData<List<PlaylistInfo>> {
        val playlists = playlistDao.getAllObservable()
        return playlists.map { it.map { playlist -> getPlaylistInfo(playlist) } }
    }

    fun getPlaylistsWithTrackCountObservable(): LiveData<List<PlaylistInfo>> {
        val playlists = playlistDao.getAllWithTrackCountObservable()
        return playlists.map { it.map { playlist -> getPlaylistInfo(playlist) } }
    }

    @Throws(IOException::class)
    suspend fun existsPlaylist(name: String): Boolean {
        try {
            return playlistDao.findByName(name) != null
        } catch (e: SQLException) {
            throw IOException(e)
        }
    }

    @Throws(IOException::class)
    suspend fun createPlaylist(name: String, creationTime: Long): PlaylistInfo {
        try {
            val playlistInfo = PlaylistInfo(name, creationTime)
            val playlist = getPlaylistEntity(playlistInfo)
            val playlistId = playlistDao.insert(playlist)
            val createdPlaylist = PlaylistInfo.Builder(playlistInfo)
                .setId(playlistId)
                .build()
            return createdPlaylist
        } catch (e: SQLException) {
            throw IOException(e)
        }
    }

    @Throws(IOException::class)
    suspend fun addPlaylist(playlistInfo: PlaylistInfo, items: List<PlaylistItem>): PlaylistInfo {
        try {
            return database.withWriteTransaction {
                val playlist = getPlaylistEntity(playlistInfo)
                val playlistId = playlistDao.insert(playlist)
                for ((index, item) in items.withIndex()) {
                    playlistItemDao.insert(
                        getPlaylistItemEntity(item, playlistId, index, false)
                    )
                }
                val createdPlaylist = PlaylistInfo.Builder(playlistInfo)
                    .setId(playlistId)
                    .setTrackCount(items.size)
                    .build()
                createdPlaylist
            }
        } catch (e: SQLException) {
            throw IOException(e)
        }
    }

    @Throws(IOException::class)
    suspend fun deletePlaylist(id: Long): Boolean {
        try {
            return database.withWriteTransaction {
                val playlist = playlistDao.findById(id)
                if (playlist == null) {
                    false
                } else {
                    playlistItemDao.deleteByPlaylistId(id)
                    playlistDao.delete(playlist)
                    true
                }
            }
        } catch (e: SQLException) {
            throw IOException(e)
        }
    }

    @Throws(IOException::class)
    suspend fun deletePlaylists(ids: List<Long>): Int {
        try {
            return database.withWriteTransaction {
                val countDeleted = playlistDao.deleteByIds(ids)
                playlistItemDao.deleteByPlaylistIds(ids)
                countDeleted
            }
        } catch (e: SQLException) {
            throw IOException(e)
        }
    }

    @Throws(IOException::class)
    suspend fun updatePlaylistItems(playlistId: Long, items: List<PlaylistItem>): UpdateResult {
        try {
            return database.withWriteTransaction {
                val playlist = playlistDao.findById(playlistId)
                if (playlist != null) {
                    // Delete unused items
                    val oldItems = playlistItemDao.getItemsOfPlaylist(playlist.id)
                    val itemsToDelete =
                        oldItems.filter { items.find { item -> item.id == it.id } == null }
                    val countDeleted = playlistItemDao.delete(itemsToDelete)
                    // Insert or update new items
                    for ((index, item) in items.withIndex()) {
                        val itemEntity = getPlaylistItemEntity(item, playlist.id, index, true)
                        playlistItemDao.upsert(itemEntity)
                    }
                    UpdateResult(true, countDeleted)
                } else {
                    UpdateResult(false)
                }
            }
        } catch (e: SQLException) {
            throw IOException(e)
        }
    }

    class UpdateResult(val success: Boolean, val countDeleted: Int = 0)

    @Throws(IOException::class)
    suspend fun renamePlaylist(id: Long, newName: String): Boolean {
        try {
            return database.withWriteTransaction {
                val playlist = playlistDao.findById(id)
                if (playlist == null) {
                    false
                } else {
                    val playlistEntity = Playlist(
                        id = playlist.id,
                        name = newName,
                        creationTime = playlist.creationTime,
                    )
                    playlistDao.update(playlistEntity)
                    true
                }
            }
        } catch (e: SQLException) {
            throw IOException(e)
        }
    }

    @Throws(IOException::class)
    suspend fun getAllPlaylistItems(): MutableList<PlaylistItem> {
        try {
            return playlistItemDao.getAll()
                .map { item -> getPlaylistItem(item) }
                .toMutableList()
        } catch (e: SQLException) {
            throw IOException(e)
        }
    }

    @Throws(IOException::class)
    suspend fun getItemsOfPlaylist(playlistId: Long): MutableList<PlaylistItem> {
        try {
            return playlistItemDao.getItemsOfPlaylist(playlistId)
                .map { item -> getPlaylistItem(item) }
                .toMutableList()
        } catch (e: SQLException) {
            throw IOException(e)
        }
    }

    fun getItemsOfPlaylistObservable(playlistId: Long): LiveData<List<PlaylistItem>> {
        return playlistItemDao.getItemsOfPlaylistObservable(playlistId)
            .map { it.map { item -> getPlaylistItem(item) } }
    }

    @Throws(IOException::class)
    suspend fun addItemToPlaylist(playlistId: Long, item: PlaylistItem): Boolean {
        try {
            return database.withWriteTransaction {
                if (playlistDao.findById(playlistId) == null) {
                    return@withWriteTransaction false
                }
                val itemsCount = playlistItemDao.countItemsOfPlaylist(playlistId)
                val itemEntity = getPlaylistItemEntity(item, playlistId, itemsCount, false)
                playlistItemDao.insert(itemEntity)
                true
            }
        } catch (e: SQLException) {
            throw IOException(e)
        }
    }

    /**
     * Moves items to the end of the playlist with the given [targetPlaylistId].
     *
     * @return the number of the moved items, or `null` if the target playlist does not exist
     * @throws IllegalArgumentException if [targetPlaylistId] is the playlist that contains the
     * items
     */
    @Throws(IOException::class)
    suspend fun moveItems(move: PlaylistItemsMove, targetPlaylistId: Long): Int? {
        // The positions of the moved items would be computed before their removal from the
        // playlist, leaving a gap and later duplicate positions
        require(targetPlaylistId != move.playlistId) {
            "Cannot move items to the playlist that contains them"
        }
        try {
            return database.withWriteTransaction {
                if (playlistDao.findById(targetPlaylistId) == null) {
                    null
                } else {
                    moveItemsToExisting(move, targetPlaylistId)
                }
            }
        } catch (e: SQLException) {
            throw IOException(e)
        }
    }

    /**
     * Creates a playlist and moves items to it.
     *
     * @return the number of the moved items
     */
    @Throws(IOException::class)
    suspend fun moveItemsToNewPlaylist(move: PlaylistItemsMove, playlistInfo: PlaylistInfo): Int {
        try {
            return database.withWriteTransaction {
                val playlistId = playlistDao.insert(getPlaylistEntity(playlistInfo))
                moveItemsToExisting(move, playlistId)
            }
        } catch (e: SQLException) {
            throw IOException(e)
        }
    }

    /** To be called in a write transaction. */
    private suspend fun moveItemsToExisting(move: PlaylistItemsMove, targetPlaylistId: Long): Int {
        val positions = move.order.withIndex().associate { (index, id) -> id to index }
        val idsToMove = move.itemIds.toSet()
        val (movedItems, remainingItems) = playlistItemDao.getItemsOfPlaylist(move.playlistId)
            .sortedBy { positions[it.id] ?: Int.MAX_VALUE }
            .partition { it.id in idsToMove }
        val targetCount = playlistItemDao.countItemsOfPlaylist(targetPlaylistId)
        playlistItemDao.update(
            remainingItems.mapIndexed { index, item -> item.copy(position = index) }
        )
        playlistItemDao.update(
            movedItems.mapIndexed { index, item ->
                item.copy(playlistId = targetPlaylistId, position = targetCount + index)
            }
        )
        return movedItems.size
    }

    @Throws(IOException::class)
    suspend fun editPlaylistItem(item: PlaylistItem): Boolean {
        try {
            return database.withWriteTransaction {
                val oldItemEntity =
                    playlistItemDao.getById(item.id) ?: return@withWriteTransaction false
                val itemEntity =
                    getPlaylistItemEntity(
                        item,
                        oldItemEntity.playlistId,
                        oldItemEntity.position,
                        true
                    )
                val editedCount = playlistItemDao.update(itemEntity)
                editedCount > 0
            }
        } catch (e: SQLException) {
            throw IOException(e)
        }
    }

    /**
     * Observes all playlist items, emitting them again after every change to them.
     *
     * The flow fails with an [IOException] in case of a database error.
     */
    fun observeAllPlaylistItems(): Flow<List<PlaylistItem>> {
        return playlistItemDao.observeAll()
            .map { it.map { item -> getPlaylistItem(item) } }
            .catch { e -> throw if (e is SQLException) IOException(e) else e }
    }

    fun observePlaylistItems(ids: List<Long>): Flow<List<PlaylistItem>> {
        return playlistItemDao.observePlaylistItems(ids)
            .map { it.map { item -> getPlaylistItem(item) } }
    }

    companion object {
        private fun getPlaylistEntity(playlistInfo: PlaylistInfo): Playlist {
            return Playlist(
                id = playlistInfo.id,
                name = playlistInfo.name,
                creationTime = playlistInfo.creationTime
            )
        }

        private fun getPlaylistInfo(playlist: Playlist): PlaylistInfo {
            val playlist = playlist
            return PlaylistInfo(
                playlist.id,
                playlist.name,
                playlist.creationTime,
                PlaylistInfo.UNKNOWN
            )
        }

        private fun getPlaylistInfo(playlistWithTrackCount: PlaylistWithTrackCount): PlaylistInfo {
            val playlist = playlistWithTrackCount.playlist
            return PlaylistInfo(
                playlist.id,
                playlist.name,
                playlist.creationTime,
                playlistWithTrackCount.trackCount
            )
        }

        /**
         * The returned entity is placed in [playlistId], ignoring [PlaylistItem.getPlaylistId],
         * because the caller decides which playlist the item is stored in.
         */
        private fun getPlaylistItemEntity(
            item: PlaylistItem,
            playlistId: Long,
            position: Int,
            keepId: Boolean
        ): com.ptoubekis.musicplayer.data.entities.PlaylistItem {
            val mediaId = item.mediaId
            val duration = item.durationMillis
            val albumId = item.albumId
            val creationTime = item.creationTime
            val lastModifiedTime = item.lastModifiedTime
            return com.ptoubekis.musicplayer.data.entities.PlaylistItem(
                id = if (keepId) item.id else 0,
                title = item.title,
                artist = item.artist,
                url = item.url,
                mediaId = if (mediaId == PlaylistItem.MEDIA_ID_UNKNOWN) null else mediaId,
                duration = if (duration == PlaylistItem.DURATION_UNKNOWN) null else duration,
                albumId = if (albumId == PlaylistItem.ALBUM_ID_UNKNOWN) null else albumId,
                notes = item.notes,
                creationTime = if (creationTime == -1L) null else creationTime,
                lastModifiedTime = if (lastModifiedTime == -1L) null else lastModifiedTime,
                type = item.type,
                playlistId = playlistId,
                position = position
            )
        }

        private fun getPlaylistItem(item: com.ptoubekis.musicplayer.data.entities.PlaylistItem): PlaylistItem {
            return PlaylistItem.Builder()
                .setId(item.id)
                .setTitle(item.title)
                .setArtist(item.artist)
                .setUrl(item.url)
                .setMediaId(item.mediaId ?: PlaylistItem.MEDIA_ID_UNKNOWN)
                .setDuration(item.duration ?: PlaylistItem.DURATION_UNKNOWN)
                .setAlbumId(item.albumId ?: PlaylistItem.ALBUM_ID_UNKNOWN)
                .setNotes(item.notes)
                .setCreationTime(item.creationTime ?: -1L)
                .setLastModifiedTime(item.lastModifiedTime ?: -1L)
                .setType(item.type)
                .setPlaylistId(item.playlistId)
                .build()
        }
    }
}
