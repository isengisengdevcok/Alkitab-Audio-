package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface BibleDao {
    @Query(
        "SELECT * FROM bible_verses WHERE translation = :translation AND bookAbbr = :bookAbbr AND chapter = :chapter ORDER BY sortOrder ASC"
    )
    fun observeChapterVerses(
        translation: String,
        bookAbbr: String,
        chapter: Int
    ): Flow<List<BibleVerseEntity>>

    @Query(
        "SELECT * FROM bible_verses WHERE translation = :translation AND bookAbbr = :bookAbbr AND chapter = :chapter ORDER BY sortOrder ASC"
    )
    suspend fun getChapterVerses(
        translation: String,
        bookAbbr: String,
        chapter: Int
    ): List<BibleVerseEntity>

    @Query(
        "SELECT * FROM bible_verses WHERE translation = :translation AND type = 'content' AND content LIKE '%' || :query || '%' ORDER BY id ASC LIMIT 60"
    )
    suspend fun searchVersesOffline(translation: String, query: String): List<BibleVerseEntity>

    @Query(
        "SELECT COUNT(*) FROM bible_verses WHERE translation = :translation AND type = 'content' AND LENGTH(content) BETWEEN 40 AND 220"
    )
    suspend fun countDevotionalVerses(translation: String): Int

    @Query(
        "SELECT * FROM bible_verses WHERE translation = :translation AND type = 'content' AND LENGTH(content) BETWEEN 40 AND 220 ORDER BY id ASC LIMIT 1 OFFSET :offset"
    )
    suspend fun getDevotionalVerseAt(translation: String, offset: Int): BibleVerseEntity?

    @Query(
        "SELECT COUNT(*) FROM bible_verses WHERE translation = :translation AND type = 'content'"
    )
    suspend fun countAllContentVerses(translation: String): Int

    @Query(
        "SELECT * FROM bible_verses WHERE translation = :translation AND type = 'content' ORDER BY id ASC LIMIT 1 OFFSET :offset"
    )
    suspend fun getContentVerseAt(translation: String, offset: Int): BibleVerseEntity?

    @Query(
        "DELETE FROM bible_verses WHERE translation = :translation AND bookAbbr = :bookAbbr AND chapter = :chapter"
    )
    suspend fun deleteChapterVerses(translation: String, bookAbbr: String, chapter: Int)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVerses(verses: List<BibleVerseEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSyncedChapter(chapter: SyncedChapterEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSyncedChapters(chapters: List<SyncedChapterEntity>)

    @Transaction
    suspend fun replaceChapter(chapter: SyncedChapterEntity, verses: List<BibleVerseEntity>) {
        deleteChapterVerses(chapter.translation, chapter.bookAbbr, chapter.chapter)
        insertVerses(verses)
        insertSyncedChapter(chapter)
    }

    @Transaction
    suspend fun insertSeedBatch(chapters: List<SyncedChapterEntity>, verses: List<BibleVerseEntity>) {
        if (chapters.isNotEmpty()) insertSyncedChapters(chapters)
        if (verses.isNotEmpty()) insertVerses(verses)
    }

    @Query("SELECT EXISTS(SELECT 1 FROM synced_chapters WHERE id = :chapterId)")
    suspend fun isChapterSynced(chapterId: String): Boolean

    @Query("SELECT COUNT(*) FROM synced_chapters WHERE translation = :translation")
    suspend fun countSyncedChapters(translation: String): Int

    @Query("SELECT id FROM synced_chapters WHERE translation = :translation")
    suspend fun getSyncedChapterIds(translation: String): List<String>

    @Query("SELECT * FROM synced_chapters WHERE translation = :translation ORDER BY syncedAt DESC")
    fun observeSyncedChapters(translation: String): Flow<List<SyncedChapterEntity>>

    @Query("SELECT * FROM synced_chapters ORDER BY syncedAt DESC")
    fun observeAllSyncedChapters(): Flow<List<SyncedChapterEntity>>

    @Query("SELECT COUNT(*) FROM synced_chapters WHERE translation = :translation")
    fun observeSyncedChapterCount(translation: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM synced_chapters WHERE translation = :translation AND bookAbbr = :bookAbbr")
    suspend fun countSyncedChaptersForBook(translation: String, bookAbbr: String): Int

    @Query("DELETE FROM synced_chapters WHERE id = :chapterId")
    suspend fun deleteSyncedChapterMeta(chapterId: String)

    @Transaction
    suspend fun deleteChapter(translation: String, bookAbbr: String, chapter: Int) {
        deleteChapterVerses(translation, bookAbbr, chapter)
        deleteSyncedChapterMeta("$translation:$bookAbbr:$chapter")
    }

    @Query("DELETE FROM bible_verses")
    suspend fun clearAllVerses()

    @Query("DELETE FROM synced_chapters")
    suspend fun clearAllSyncedChapters()
}

@Dao
interface GeneratedAudioDao {
    @Query("SELECT * FROM generated_audio ORDER BY createdAt DESC")
    fun observeAllAudio(): Flow<List<GeneratedAudioEntity>>

    @Query(
        "SELECT * FROM generated_audio WHERE translation = :translation AND bookAbbr = :bookAbbr AND chapter = :chapter ORDER BY createdAt DESC"
    )
    fun observeAudioForChapter(
        translation: String,
        bookAbbr: String,
        chapter: Int
    ): Flow<List<GeneratedAudioEntity>>

    @Query(
        "SELECT * FROM generated_audio WHERE translation = :translation AND bookAbbr = :bookAbbr AND chapter = :chapter ORDER BY createdAt DESC LIMIT 1"
    )
    suspend fun getLatestAudioForChapter(
        translation: String,
        bookAbbr: String,
        chapter: Int
    ): GeneratedAudioEntity?

    @Query("SELECT * FROM generated_audio WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): GeneratedAudioEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAudio(audio: GeneratedAudioEntity)

    @Query("DELETE FROM generated_audio WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("SELECT COALESCE(SUM(fileSizeBytes), 0) FROM generated_audio")
    fun observeTotalAudioBytes(): Flow<Long>
}

@Dao
interface ChatDao {
    @Query("SELECT * FROM chat_messages ORDER BY timestamp ASC")
    fun observeMessages(): Flow<List<ChatMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessageEntity)

    @Query("DELETE FROM chat_messages")
    suspend fun clearHistory()
}

@Dao
interface SyncCheckpointDao {
    @Query("SELECT * FROM sync_checkpoints ORDER BY updatedAt DESC")
    fun observeCheckpoints(): Flow<List<SyncCheckpointEntity>>

    @Query("SELECT * FROM sync_checkpoints WHERE status IN ('IN_PROGRESS', 'PAUSED', 'ERROR') ORDER BY updatedAt DESC LIMIT 1")
    fun observeActiveCheckpoint(): Flow<SyncCheckpointEntity?>

    @Query("SELECT * FROM sync_checkpoints WHERE jobId = :jobId LIMIT 1")
    suspend fun getCheckpoint(jobId: String): SyncCheckpointEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCheckpoint(checkpoint: SyncCheckpointEntity)

    @Query("DELETE FROM sync_checkpoints WHERE jobId = :jobId")
    suspend fun deleteCheckpoint(jobId: String)
}
