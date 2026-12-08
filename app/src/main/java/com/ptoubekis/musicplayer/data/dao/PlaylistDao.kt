package com.ptoubekis.musicplayer.data.dao

import androidx.lifecycle.LiveData
import androidx.room3.Dao
import androidx.room3.Delete
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Update
import com.ptoubekis.musicplayer.data.entities.Playlist
import com.ptoubekis.musicplayer.data.entities.PlaylistWithTrackCount

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM playlists")
    suspend fun getAll(): List<Playlist>

    @Query("SELECT * FROM playlists")
    fun getAllObservable(): LiveData<List<Playlist>>

    @Update
    suspend fun update(playlist: Playlist)

    @Delete
    suspend fun delete(playlist: Playlist)

    @Query("DELETE FROM playlists WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>): Int

    @Query("DELETE FROM playlists")
    suspend fun deleteAll(): Int

    @Insert
    suspend fun insert(playlist: Playlist): Long

    @Query("SELECT * FROM playlists WHERE id = :id")
    suspend fun findById(id: Long): Playlist?

    @Query("SELECT * FROM playlists WHERE id = :id")
    fun findByIdObservable(id: Long): LiveData<Playlist?>

    @Query("SELECT * FROM playlists WHERE name = :name")
    suspend fun findByName(name: String): Playlist?

    @Query("$SELECT_WITH_TRACK_COUNT GROUP BY playlists.id")
    suspend fun getAllWithTrackCount(): List<PlaylistWithTrackCount>

    @Query("$SELECT_WITH_TRACK_COUNT GROUP BY playlists.id")
    fun getAllWithTrackCountObservable(): LiveData<List<PlaylistWithTrackCount>>

    @Query("$SELECT_WITH_TRACK_COUNT WHERE playlists.id = :id GROUP BY playlists.id")
    suspend fun findByIdWithTrackCount(id: Long): PlaylistWithTrackCount?

    @Query("$SELECT_WITH_TRACK_COUNT WHERE playlists.id = :id GROUP BY playlists.id")
    fun findByIdWithTrackCountObservable(id: Long): LiveData<PlaylistWithTrackCount?>

    companion object {
        private const val SELECT_WITH_TRACK_COUNT =
            "SELECT playlists.*, COUNT(playlist_items.id) AS track_count FROM playlists " +
                    "LEFT JOIN playlist_items ON playlist_items.playlist_id = playlists.id"
    }
}
