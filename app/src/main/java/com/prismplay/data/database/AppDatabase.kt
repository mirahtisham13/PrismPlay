package com.prismplay.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [WatchHistoryEntity::class, CachedVideoMetadata::class], version = 7, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun watchHistoryDao(): WatchHistoryDao
    abstract fun videoMetadataDao(): VideoMetadataDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS playlists (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, createdAt INTEGER NOT NULL, smartType TEXT)")
                db.execSQL("CREATE TABLE IF NOT EXISTS playlist_items (playlistId INTEGER NOT NULL, mediaUri TEXT NOT NULL, position INTEGER NOT NULL, PRIMARY KEY(playlistId, mediaUri))")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_playlist_items_playlistId ON playlist_items(playlistId)")
                db.execSQL("CREATE TABLE IF NOT EXISTS music_play_history (mediaUri TEXT NOT NULL PRIMARY KEY, playCount INTEGER NOT NULL, lastPlayedAt INTEGER NOT NULL)")
                db.execSQL("INSERT INTO playlists (name, createdAt, smartType) VALUES ('Favorites', ${System.currentTimeMillis()}, 'favorites')")
            }
        }

        // Music playback and playlists were removed: drop their tables.
        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS music_play_history")
                db.execSQL("DROP TABLE IF EXISTS playlist_items")
                db.execSQL("DROP TABLE IF EXISTS playlists")
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "app_database"
                )
                .addMigrations(MIGRATION_5_6, MIGRATION_6_7)
                .fallbackToDestructiveMigration()
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
