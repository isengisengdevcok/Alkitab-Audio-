package com.example.data.repository

import com.example.data.local.BibleDao
import com.example.data.local.BibleVerseEntity
import com.example.data.local.SyncCheckpointDao
import com.example.data.local.SyncCheckpointEntity
import com.example.data.local.SyncedChapterEntity
import com.example.data.remote.AlkitabApiClient
import com.example.domain.BibleBook
import com.example.domain.BibleCatalog
import com.example.domain.Testament
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class SyncProgressState(
    val isRunning: Boolean = false,
    val scopeLabel: String = "",
    val currentBookName: String = "",
    val currentChapter: Int = 0,
    val completedChapters: Int = 0,
    val skippedAlreadyDownloaded: Int = 0,
    val totalChapters: Int = 0,
    val errorMessage: String? = null,
    val completedMessage: String? = null
) {
    val progressFraction: Float
        get() = if (totalChapters > 0) (completedChapters.toFloat() / totalChapters).coerceIn(0f, 1f) else 0f
}

class BibleRepository(
    private val bibleDao: BibleDao,
    private val checkpointDao: SyncCheckpointDao,
    private val apiClient: AlkitabApiClient = AlkitabApiClient()
) {
    private val syncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var activeSyncJob: Job? = null

    private val _syncProgress = MutableStateFlow(SyncProgressState())
    val syncProgress: StateFlow<SyncProgressState> = _syncProgress.asStateFlow()

    fun observeChapterVerses(translation: String, bookAbbr: String, chapter: Int): Flow<List<BibleVerseEntity>> =
        bibleDao.observeChapterVerses(translation, bookAbbr, chapter)

    suspend fun getChapterVerses(translation: String, bookAbbr: String, chapter: Int): List<BibleVerseEntity> =
        bibleDao.getChapterVerses(translation, bookAbbr, chapter)

    fun observeSyncedChapters(translation: String): Flow<List<SyncedChapterEntity>> =
        bibleDao.observeSyncedChapters(translation)

    fun observeAllSyncedChapters(): Flow<List<SyncedChapterEntity>> =
        bibleDao.observeAllSyncedChapters()

    fun observeSyncedCount(translation: String): Flow<Int> =
        bibleDao.observeSyncedChapterCount(translation)

    fun observeActiveCheckpoint(): Flow<SyncCheckpointEntity?> =
        checkpointDao.observeActiveCheckpoint()

    suspend fun searchOffline(translation: String, query: String): List<BibleVerseEntity> =
        bibleDao.searchVersesOffline(translation, query)

    suspend fun getDailyOrRandomVerse(
        translation: String,
        randomize: Boolean = false,
        daySeed: Long = defaultCalendarDaySeed()
    ): BibleVerseEntity? {
        val curatedCount = bibleDao.countDevotionalVerses(translation)
        if (curatedCount > 0) {
            val offset = computeVerseOffset(curatedCount, daySeed, randomize)
            return bibleDao.getDevotionalVerseAt(translation, offset)
        }
        val allCount = bibleDao.countAllContentVerses(translation)
        if (allCount > 0) {
            val offset = computeVerseOffset(allCount, daySeed, randomize)
            return bibleDao.getContentVerseAt(translation, offset)
        }
        // Fall back to embedded 'tb' if selected secondary translation isn't cached yet
        if (!translation.equals("tb", ignoreCase = true)) {
            val tbCurated = bibleDao.countDevotionalVerses("tb")
            if (tbCurated > 0) {
                return bibleDao.getDevotionalVerseAt("tb", computeVerseOffset(tbCurated, daySeed, randomize))
            }
        }
        return null
    }

    companion object {
        fun defaultCalendarDaySeed(): Long {
            val cal = java.util.Calendar.getInstance()
            val year = cal.get(java.util.Calendar.YEAR).toLong()
            val day = cal.get(java.util.Calendar.DAY_OF_YEAR).toLong()
            return year * 400L + day
        }

        fun computeVerseOffset(totalCount: Int, daySeed: Long, randomize: Boolean): Int {
            if (totalCount <= 1) return 0
            if (randomize) {
                return kotlin.random.Random.nextInt(totalCount)
            }
            // Deterministic multiplicative hash across calendar days so daily verse spans whole Bible
            val mixed = ((daySeed * 2654435761L) xor (daySeed ushr 16)) and 0x7FFFFFFFL
            return (mixed % totalCount.toLong()).toInt().coerceIn(0, totalCount - 1)
        }
    }

    suspend fun isChapterSynced(translation: String, bookAbbr: String, chapter: Int): Boolean =
        bibleDao.isChapterSynced("$translation:$bookAbbr:$chapter")

    suspend fun syncSingleChapter(
        translation: String,
        book: BibleBook,
        chapter: Int,
        customGraphQlUrl: String,
        forceRefresh: Boolean = false
    ): Result<List<BibleVerseEntity>> {
        val chapterId = "$translation:${book.abbr}:$chapter"
        if (!forceRefresh && bibleDao.isChapterSynced(chapterId)) {
            val cached = bibleDao.getChapterVerses(translation, book.abbr, chapter)
            if (cached.isNotEmpty()) return Result.success(cached)
        }

        val fetchedResult = apiClient.fetchChapter(
            translation = translation,
            book = book,
            chapter = chapter,
            customGraphQlUrl = customGraphQlUrl
        )

        return fetchedResult.map { fetched ->
            val now = System.currentTimeMillis()
            val entities = fetched.verses.mapIndexed { idx, v ->
                BibleVerseEntity(
                    translation = translation,
                    bookAbbr = book.abbr,
                    bookName = book.name,
                    chapter = chapter,
                    sortOrder = idx,
                    verseNumber = v.verse,
                    type = v.type,
                    content = v.content,
                    sourceUrl = fetched.sourceUrl,
                    syncedAt = now
                )
            }
            val verseCount = entities.count { it.type == "content" }
            val meta = SyncedChapterEntity(
                id = chapterId,
                translation = translation,
                bookAbbr = book.abbr,
                bookName = book.name,
                chapter = chapter,
                verseCount = verseCount,
                sourceName = fetched.sourceName,
                sourceUrl = fetched.sourceUrl,
                syncedAt = now
            )
            bibleDao.replaceChapter(meta, entities)
            entities
        }
    }

    fun startBookSync(translation: String, book: BibleBook, customGraphQlUrl: String) {
        val jobId = "book:$translation:${book.abbr}"
        startBatchSync(
            jobId = jobId,
            scopeType = "BOOK",
            scopeLabel = "Kitab ${book.name} (${translation.uppercase()})",
            translation = translation,
            targetBookAbbr = book.abbr,
            books = listOf(book),
            customGraphQlUrl = customGraphQlUrl
        )
    }

    fun startTestamentSync(translation: String, testament: Testament, customGraphQlUrl: String) {
        val books = BibleCatalog.books.filter { it.testament == testament }
        val scopeType = if (testament == Testament.NEW) "NEW_TESTAMENT" else "OLD_TESTAMENT"
        val jobId = "testament:$translation:$scopeType"
        startBatchSync(
            jobId = jobId,
            scopeType = scopeType,
            scopeLabel = "${testament.labelId} (${translation.uppercase()})",
            translation = translation,
            targetBookAbbr = null,
            books = books,
            customGraphQlUrl = customGraphQlUrl
        )
    }

    fun startFullBibleSync(translation: String, customGraphQlUrl: String) {
        val jobId = "full:$translation"
        startBatchSync(
            jobId = jobId,
            scopeType = "FULL_BIBLE",
            scopeLabel = "Seluruh Alkitab (${translation.uppercase()})",
            translation = translation,
            targetBookAbbr = null,
            books = BibleCatalog.books,
            customGraphQlUrl = customGraphQlUrl
        )
    }

    fun resumeCheckpoint(checkpoint: SyncCheckpointEntity, customGraphQlUrl: String) {
        val books = when (checkpoint.scopeType) {
            "BOOK" -> listOf(BibleCatalog.findByAbbr(checkpoint.targetBookAbbr ?: "Kej"))
            "NEW_TESTAMENT" -> BibleCatalog.books.filter { it.testament == Testament.NEW }
            "OLD_TESTAMENT" -> BibleCatalog.books.filter { it.testament == Testament.OLD }
            else -> BibleCatalog.books
        }
        startBatchSync(
            jobId = checkpoint.jobId,
            scopeType = checkpoint.scopeType,
            scopeLabel = checkpoint.scopeLabel,
            translation = checkpoint.translation,
            targetBookAbbr = checkpoint.targetBookAbbr,
            books = books,
            customGraphQlUrl = customGraphQlUrl
        )
    }

    fun pauseOrCancelSync() {
        activeSyncJob?.cancel()
        activeSyncJob = null
        _syncProgress.value = _syncProgress.value.copy(
            isRunning = false,
            completedMessage = "Sinkronisasi dijeda. Anda dapat melanjutkan kapan saja tanpa mengunduh ulang."
        )
    }

    private fun startBatchSync(
        jobId: String,
        scopeType: String,
        scopeLabel: String,
        translation: String,
        targetBookAbbr: String?,
        books: List<BibleBook>,
        customGraphQlUrl: String
    ) {
        activeSyncJob?.cancel()
        val total = books.sumOf { it.chapters }

        activeSyncJob = syncScope.launch {
            var completed = 0
            var skipped = 0
            _syncProgress.value = SyncProgressState(
                isRunning = true,
                scopeLabel = scopeLabel,
                totalChapters = total,
                completedChapters = 0
            )

            try {
                for (book in books) {
                    for (ch in 1..book.chapters) {
                        val chapterId = "$translation:${book.abbr}:$ch"
                        _syncProgress.value = _syncProgress.value.copy(
                            currentBookName = book.name,
                            currentChapter = ch,
                            completedChapters = completed,
                            skippedAlreadyDownloaded = skipped
                        )

                        if (bibleDao.isChapterSynced(chapterId)) {
                            skipped++
                            completed++
                            continue
                        }

                        val res = syncSingleChapter(
                            translation = translation,
                            book = book,
                            chapter = ch,
                            customGraphQlUrl = customGraphQlUrl,
                            forceRefresh = false
                        )

                        if (res.isFailure) {
                            val errMsg = res.exceptionOrNull()?.localizedMessage
                                ?: "Koneksi terputus saat mengunduh ${book.name} $ch."
                            checkpointDao.upsertCheckpoint(
                                SyncCheckpointEntity(
                                    jobId = jobId,
                                    scopeLabel = scopeLabel,
                                    translation = translation,
                                    scopeType = scopeType,
                                    targetBookAbbr = targetBookAbbr,
                                    lastCompletedBookIndex = book.index,
                                    lastCompletedChapter = (ch - 1).coerceAtLeast(0),
                                    totalChapters = total,
                                    completedChapters = completed,
                                    status = "ERROR",
                                    updatedAt = System.currentTimeMillis()
                                )
                            )
                            _syncProgress.value = _syncProgress.value.copy(
                                isRunning = false,
                                completedChapters = completed,
                                skippedAlreadyDownloaded = skipped,
                                errorMessage = "$errMsg — Progres tersimpan dan dapat dilanjutkan."
                            )
                            return@launch
                        }

                        completed++
                        checkpointDao.upsertCheckpoint(
                            SyncCheckpointEntity(
                                jobId = jobId,
                                scopeLabel = scopeLabel,
                                translation = translation,
                                scopeType = scopeType,
                                targetBookAbbr = targetBookAbbr,
                                lastCompletedBookIndex = book.index,
                                lastCompletedChapter = ch,
                                totalChapters = total,
                                completedChapters = completed,
                                status = "IN_PROGRESS",
                                updatedAt = System.currentTimeMillis()
                            )
                        )
                        // Polite pacing so we respect upstream alkitab-api / SABDA servers
                        delay(180L)
                    }
                }

                checkpointDao.deleteCheckpoint(jobId)
                _syncProgress.value = _syncProgress.value.copy(
                    isRunning = false,
                    completedChapters = completed,
                    skippedAlreadyDownloaded = skipped,
                    errorMessage = null,
                    completedMessage = "Selesai menyinkronkan $scopeLabel ($completed pasal siap offline)."
                )
            } catch (e: CancellationException) {
                checkpointDao.upsertCheckpoint(
                    SyncCheckpointEntity(
                        jobId = jobId,
                        scopeLabel = scopeLabel,
                        translation = translation,
                        scopeType = scopeType,
                        targetBookAbbr = targetBookAbbr,
                        lastCompletedBookIndex = books.first().index,
                        lastCompletedChapter = completed,
                        totalChapters = total,
                        completedChapters = completed,
                        status = "PAUSED",
                        updatedAt = System.currentTimeMillis()
                    )
                )
                throw e
            }
        }
    }

    suspend fun deleteSyncedChapter(translation: String, bookAbbr: String, chapter: Int) {
        bibleDao.deleteChapter(translation, bookAbbr, chapter)
    }

    suspend fun clearAllSyncedText() {
        bibleDao.clearAllVerses()
        bibleDao.clearAllSyncedChapters()
    }
}
