package com.ptoubekis.musicplayer.data.entities

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.PrimaryKey

@Entity(tableName = "playlist_items")
data class PlaylistItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val artist: String?,
    val url: String?,
    @ColumnInfo(name = "media_id") val mediaId: Long?,
    val duration: Int?,
    @ColumnInfo(name = "album_id") val albumId: Long?,
    val notes: String?,
    @ColumnInfo(name = "creation_time") val creationTime: Long?,
    @ColumnInfo(name = "last_modified_time") val lastModifiedTime: Long?,
    val type: Int,
    @ColumnInfo(name = "playlist_id") val playlistId: Long,
    val position: Int,
)
