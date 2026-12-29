package com.example.sociomusic.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [TrackEntity::class, FavoriteEntity::class, HistoryEntity::class,
        PlaylistEntity::class, PlaylistTrackEntity::class, ListenEventEntity::class],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): MusicDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "sociomusic.db").fallbackToDestructiveMigration().build()
    }
}
