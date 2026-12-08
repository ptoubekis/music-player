package com.ptoubekis.musicplayer.data

import android.content.Context
import androidx.room3.DaoReturnTypeConverters
import androidx.room3.Database
import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.room3.livedata.LiveDataDaoReturnTypeConverter
import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.execSQL
import com.ptoubekis.musicplayer.data.dao.PlaylistDao
import com.ptoubekis.musicplayer.data.dao.PlaylistItemDao
import com.ptoubekis.musicplayer.data.entities.Playlist
import com.ptoubekis.musicplayer.data.entities.PlaylistItem

val MIGRATION_1_2 = object : Migration(1, 2) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE playlist_items ADD COLUMN media_id INTEGER")
    }
}

@Database(
    entities = [Playlist::class, PlaylistItem::class],
    version = 2,
    /*autoMigrations = [
        AutoMigration(from = 1, to = 2)
    ]*/
)
@DaoReturnTypeConverters(LiveDataDaoReturnTypeConverter::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun playlistDao(): PlaylistDao
    abstract fun playlistItemDao(): PlaylistItemDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance =
                    Room.databaseBuilder<AppDatabase>(
                        context.applicationContext,
                        "database"
                    )
                        .setDriver(AndroidSQLiteDriver())
                        .addMigrations(MIGRATION_1_2)
                        .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
