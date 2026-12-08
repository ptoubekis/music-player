package com.ptoubekis.musicplayer.data.entities

import androidx.room3.ColumnInfo
import androidx.room3.Embedded

data class PlaylistWithTrackCount(
    @Embedded val playlist: Playlist,
    @ColumnInfo(name = "track_count") val trackCount: Int
)
