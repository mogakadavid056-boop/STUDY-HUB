package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.academic.MediaDatabaseMigrations

@Database(
    entities = [MediaResource::class, MediaProgress::class],
    version = 2,
    exportSchema = true
)
abstract class MediaDatabase : RoomDatabase() {

    abstract fun mediaDao(): MediaDao

    companion object {
        @Volatile
        private var INSTANCE: MediaDatabase? = null

        fun getDatabase(context: Context): MediaDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    MediaDatabase::class.java,
                    "media_database"
                )
                    .addMigrations(MediaDatabaseMigrations.MIGRATION_1_2)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
