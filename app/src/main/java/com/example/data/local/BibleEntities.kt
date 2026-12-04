package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "bible_verses",
    indices = [
        Index(value = ["translation", "bookAbbr", "chapter"]),
        Index(value = ["translation", "bookAbbr", "chapter", "sortOrder"], unique = true)
    ]
)
data class BibleVerseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val translation: String,
    val bookAbbr: String,
    val bookName: String,
    val chapter: Int,
    val sortOrder: Int,
    val verseNumber: Int,
    val type: String, // "title" or "content" matching sonnylazuardi/alkitab-api
    val content: String,
    val sourceUrl: String,
    val syncedAt: Long
)

@Entity(tableName = "synced_chapters")
data class SyncedChapterEntity(
    @PrimaryKey val id: String, // "$translation:$bookAbbr:$chapter"
    val translation: String,
    val bookAbbr: String,
    val bookName: String,
    val chapter: Int,
    val verseCount: Int,
    val sourceName: String,
    val sourceUrl: String,
    val syncedAt: Long
)

@Entity(tableName = "generated_audio")
data class GeneratedAudioEntity(
    @PrimaryKey val id: String, // "$translation:$bookAbbr:$chapter:$narratorId"
    val translation: String,
    val bookAbbr: String,
    val bookName: String,
    val chapter: Int,
    val narratorId: String,
    val narratorName: String,
    val narrationStyle: String,
    val musicMood: String,
    val filePath: String,
    val fileSizeBytes: Long,
    val durationMs: Long,
    val verseTimestampsJson: String, // JSON array of {verse, startMs, endMs}
    val aiDirectionNotes: String,
    val aiMode: String,
    val createdAt: Long
)

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val role: String, // "user" or "model"
    val content: String,
    val contextReference: String,
    val category: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "sync_checkpoints")
data class SyncCheckpointEntity(
    @PrimaryKey val jobId: String, // "book:tb:Mzm" or "full:tb" or "testament:tb:NEW"
    val scopeLabel: String,
    val translation: String,
    val scopeType: String, // "BOOK", "OLD_TESTAMENT", "NEW_TESTAMENT", "FULL_BIBLE"
    val targetBookAbbr: String?,
    val lastCompletedBookIndex: Int,
    val lastCompletedChapter: Int,
    val totalChapters: Int,
    val completedChapters: Int,
    val status: String, // "IN_PROGRESS", "PAUSED", "COMPLETED", "ERROR"
    val updatedAt: Long
)

data class VerseTimestamp(
    val verseNumber: Int,
    val startMs: Long,
    val endMs: Long
)
