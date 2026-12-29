package com.example.sociomusic.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [TrackEntity::class, FavoriteEntity::class, HistoryEntity::class,
        PlaylistEntity::class, PlaylistTrackEntity::class, ListenEventEntity::class, DownloadedTrackEntity::class],
    version = 4,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): MusicDao

    companion object {
        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS downloaded_tracks (trackId TEXT NOT NULL, downloadedAt INTEGER NOT NULL, streamUrl TEXT NOT NULL, PRIMARY KEY(trackId))")
            }
        }
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "sociomusic.db")
                .addMigrations(MIGRATION_3_4).fallbackToDestructiveMigration().build()
    }
}
