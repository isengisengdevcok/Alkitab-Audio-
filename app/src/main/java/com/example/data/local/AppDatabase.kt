package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        BibleVerseEntity::class,
        SyncedChapterEntity::class,
        GeneratedAudioEntity::class,
        ChatMessageEntity::class,
        SyncCheckpointEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun bibleDao(): BibleDao
    abstract fun generatedAudioDao(): GeneratedAudioDao
    abstract fun chatDao(): ChatDao
    abstract fun syncCheckpointDao(): SyncCheckpointDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "gendev_audio_bible.db"
                )
                    // Never drop tables on upgrade so downloaded offline audio & Bible text persist across APK updates.
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
