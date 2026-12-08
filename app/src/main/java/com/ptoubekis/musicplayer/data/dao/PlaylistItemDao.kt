package com.ptoubekis.musicplayer.data.dao

import androidx.lifecycle.LiveData
import androidx.room3.Dao
import androidx.room3.Delete
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Update
import androidx.room3.Upsert
import com.ptoubekis.musicplayer.data.entities.PlaylistItem
import kotlinx.coroutines.flow.Flow

@Dao
interface PlaylistItemDao {

    @Update
    suspend fun update(playlistItem: PlaylistItem): Int

    @Update
    suspend fun update(playlistItems: List<PlaylistItem>): Int

    @Insert
    suspend fun insert(playlistItem: PlaylistItem)

    @Upsert
    suspend fun upsert(playlistItem: PlaylistItem)

    @Delete
    suspend fun delete(playlistItem: PlaylistItem)

    @Delete
    suspend fun delete(playlistItems: List<PlaylistItem>): Int

    @Query("DELETE FROM playlist_items WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>): Int

    @Query("DELETE FROM playlist_items WHERE playlist_id = (:playlistId)")
    suspend fun deleteByPlaylistId(playlistId: Long): Int

    @Query("DELETE FROM playlist_items WHERE playlist_id IN (:playlistIds)")
    suspend fun deleteByPlaylistIds(playlistIds: List<Long>): Int

    @Query("DELETE FROM playlist_items")
    suspend fun deleteAll(): Int

    @Query("SELECT * FROM playlist_items WHERE id = :id")
    suspend fun getById(id: Long): PlaylistItem?

    @Query("SELECT * FROM playlist_items")
    suspend fun getAll(): List<PlaylistItem>

    @Query("SELECT * FROM playlist_items WHERE playlist_id = :playlistId ORDER BY position ASC")
    suspend fun getItemsOfPlaylist(playlistId: Long): List<PlaylistItem>

    @Query("SELECT * FROM playlist_items WHERE playlist_id = :playlistId ORDER BY position ASC")
    fun getItemsOfPlaylistObservable(playlistId: Long): LiveData<List<PlaylistItem>>

    @Query("SELECT COUNT(*) FROM playlist_items WHERE playlist_id = :playlistId")
    suspend fun countItemsOfPlaylist(playlistId: Long): Int

    @Query("SELECT * FROM playlist_items")
    fun observeAll(): Flow<List<PlaylistItem>>

    @Query("SELECT * FROM playlist_items WHERE id IN (:ids)")
    fun observePlaylistItems(ids: List<Long>): Flow<List<PlaylistItem>>
}