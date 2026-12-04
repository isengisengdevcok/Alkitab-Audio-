package com.example.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.AppDatabase
import com.example.data.local.AppPreferences
import com.example.data.local.GeneratedAudioEntity
import com.example.data.repository.BibleRepository
import com.example.domain.BibleBook
import com.example.domain.BibleCatalog
import com.example.domain.CinematicMood
import com.example.viewmodel.AudioBatchProgressState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.File

private const val TAG = "BookAudioDownloadSvc"
private const val CHANNEL_ID = "gendev_book_download_channel"
private const val NOTIF_ID = 4207

/**
 * Shared coordinator exposing live progress of background per-book audio downloads
 * across UI screens, ViewModels, and the Android Foreground Service.
 */
object BookDownloadCoordinator {
    private val _progress = MutableStateFlow(AudioBatchProgressState())
    val progress: StateFlow<AudioBatchProgressState> = _progress.asStateFlow()

    internal fun update(transform: (AudioBatchProgressState) -> AudioBatchProgressState) {
        _progress.value = transform(_progress.value)
    }

    internal fun set(state: AudioBatchProgressState) {
        _progress.value = state
    }

    fun startBookDownload(
        context: Context,
        book: BibleBook,
        tempo: Float,
        pitch: Float,
        pauseMs: Long
    ) {
        val pairs = (1..book.chapters).map { book.abbr to it }
        startBatchDownload(
            context = context,
            title = "Audio Kitab ${book.name} (${book.chapters} Pasal)",
            chapters = pairs,
            moodOverrideId = null,
            tempo = tempo,
            pitch = pitch,
            pauseMs = pauseMs
        )
    }

    fun startBatchDownload(
        context: Context,
        title: String,
        chapters: List<Pair<String, Int>>,
        moodOverrideId: String?,
        tempo: Float,
        pitch: Float,
        pauseMs: Long
    ) {
        val intent = Intent(context, BookAudioDownloadService::class.java).apply {
            action = BookAudioDownloadService.ACTION_START
            putExtra(BookAudioDownloadService.EXTRA_TITLE, title)
            putStringArrayListExtra(
                BookAudioDownloadService.EXTRA_CHAPTER_KEYS,
                ArrayList(chapters.map { "${it.first}:${it.second}" })
            )
            putExtra(BookAudioDownloadService.EXTRA_MOOD_OVERRIDE, moodOverrideId ?: "")
            putExtra(BookAudioDownloadService.EXTRA_TEMPO, tempo)
            putExtra(BookAudioDownloadService.EXTRA_PITCH, pitch)
            putExtra(BookAudioDownloadService.EXTRA_PAUSE_MS, pauseMs)
        }
        ContextCompat.startForegroundService(context, intent)
    }

    fun cancelDownload(context: Context) {
        val intent = Intent(context, BookAudioDownloadService::class.java).apply {
            action = BookAudioDownloadService.ACTION_CANCEL
        }
        runCatching { context.startService(intent) }
    }
}

/**
 * Dedicated Foreground Service (`foregroundServiceType="dataSync"`) for fast, resilient,
 * background per-book offline audio downloads:
 * - Keeps running reliably even when the screen turns off or user switches apps
 * - Prefetches all missing chapters' Bible text in parallel (4 concurrent workers)
 * - Uses offline-first Indonesian TTS voice + 60s timeout & auto-retry per verse
 * - Persists every completed chapter immediately to SQLite + `filesDir/audio_chapters`
 *   so resuming skips completed chapters and zero progress is lost
 */
class BookAudioDownloadService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var activeJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private lateinit var narrationEngine: IndonesianNarrationEngine

    override fun onCreate() {
        super.onCreate()
        narrationEngine = IndonesianNarrationEngine(applicationContext)
        createNotificationChannel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CANCEL -> {
                activeJob?.cancel()
                activeJob = null
                BookDownloadCoordinator.update {
                    it.copy(
                        isRunning = false,
                        completedMessage = "Unduhan dijeda. Pasal yang sudah selesai tersimpan aman offline."
                    )
                }
                releaseWakeLock()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }

            ACTION_START -> {
                val title = intent.getStringExtra(EXTRA_TITLE) ?: "Unduhan Audio Kitab"
                val rawKeys = intent.getStringArrayListExtra(EXTRA_CHAPTER_KEYS).orEmpty()
                val moodOverrideId = intent.getStringExtra(EXTRA_MOOD_OVERRIDE).orEmpty()
                val tempo = intent.getFloatExtra(EXTRA_TEMPO, 0.95f)
                val pitch = intent.getFloatExtra(EXTRA_PITCH, 0.92f)
                val pauseMs = intent.getLongExtra(EXTRA_PAUSE_MS, 850L)

                val chapters = rawKeys.mapNotNull { key ->
                    val parts = key.split(":")
                    if (parts.size != 2) return@mapNotNull null
                    val ch = parts[1].toIntOrNull() ?: return@mapNotNull null
                    val book = BibleCatalog.findByAbbr(parts[0])
                    if (ch in 1..book.chapters) book to ch else null
                }

                if (chapters.isEmpty()) {
                    stopSelf()
                    return START_NOT_STICKY
                }

                val initialNotif = buildNotification(
                    title = title,
                    subtitle = "Menyiapkan unduhan latar belakang (${chapters.size} pasal)...",
                    progress = 0,
                    max = chapters.size
                )
                startForegroundCompat(initialNotif)
                acquireWakeLock()

                activeJob?.cancel()
                activeJob = serviceScope.launch {
                    runBatchDownload(
                        title = title,
                        chapters = chapters,
                        moodOverride = moodOverrideId.takeIf { it.isNotBlank() }?.let { CinematicMood.fromId(it) },
                        tempo = tempo,
                        pitch = pitch,
                        pauseMs = pauseMs
                    )
                }
            }
        }
        return START_NOT_STICKY
    }

    private suspend fun runBatchDownload(
        title: String,
        chapters: List<Pair<BibleBook, Int>>,
        moodOverride: CinematicMood?,
        tempo: Float,
        pitch: Float,
        pauseMs: Long
    ) {
        val db = AppDatabase.getInstance(applicationContext)
        val audioDao = db.generatedAudioDao()
        val repository = BibleRepository(db.bibleDao(), db.syncCheckpointDao())
        val settings = AppPreferences(applicationContext).settingsFlow.first()

        val total = chapters.size
        var completed = 0
        var skipped = 0
        var failedChapters = 0

        BookDownloadCoordinator.set(
            AudioBatchProgressState(
                isRunning = true,
                title = title,
                totalChapters = total,
                completedChapters = 0,
                phaseLabel = "Mengunduh teks pasal secara paralel (cepat)..."
            )
        )

        try {
            // STEP 1: Fast Parallel Prefetch of missing Bible chapter texts (4 concurrent connections)
            val chaptersNeedingAudio = mutableListOf<Pair<BibleBook, Int>>()
            for ((book, ch) in chapters) {
                val audioId = "${settings.translation}:${book.abbr}:$ch:${settings.narrator.id}"
                val existing = audioDao.getById(audioId)
                if (existing != null && File(existing.filePath).exists() && File(existing.filePath).length() > 44L) {
                    skipped++
                    completed++
                } else {
                    chaptersNeedingAudio.add(book to ch)
                }
            }

            if (chaptersNeedingAudio.isNotEmpty()) {
                updateProgressAndNotification(
                    title = title,
                    phase = "Mempercepat unduhan teks ${chaptersNeedingAudio.size} pasal secara paralel...",
                    completed = completed,
                    skipped = skipped,
                    total = total,
                    currentBook = chaptersNeedingAudio.first().first.name,
                    currentChapter = chaptersNeedingAudio.first().second
                )

                val textSemaphore = Semaphore(4)
                val prefetchJobs = chaptersNeedingAudio.map { (book, ch) ->
                    serviceScope.async {
                        textSemaphore.withPermit {
                            val local = repository.getChapterVerses(settings.translation, book.abbr, ch)
                            if (local.isEmpty()) {
                                repository.syncSingleChapter(
                                    translation = settings.translation,
                                    book = book,
                                    chapter = ch,
                                    customGraphQlUrl = settings.alkitabGraphQlUrl,
                                    forceRefresh = false
                                )
                            }
                        }
                    }
                }
                prefetchJobs.awaitAll()
            }

            // STEP 2: Synthesize offline audio chapter-by-chapter with resilient per-chapter retry
            for ((book, ch) in chaptersNeedingAudio) {
                val audioId = "${settings.translation}:${book.abbr}:$ch:${settings.narrator.id}"
                updateProgressAndNotification(
                    title = title,
                    phase = "Menyiapkan ${book.name} Pasal $ch...",
                    completed = completed,
                    skipped = skipped,
                    total = total,
                    currentBook = book.name,
                    currentChapter = ch
                )

                var verses = repository.getChapterVerses(settings.translation, book.abbr, ch)
                if (verses.isEmpty()) {
                    verses = repository.syncSingleChapter(
                        translation = settings.translation,
                        book = book,
                        chapter = ch,
                        customGraphQlUrl = settings.alkitabGraphQlUrl,
                        forceRefresh = false
                    ).getOrDefault(emptyList())
                }

                if (verses.isEmpty()) {
                    failedChapters++
                    Log.w(TAG, "Skipping ${book.name} $ch after text fetch retries failed.")
                    continue
                }

                val chosenMood = moodOverride ?: book.defaultMood
                val networkReady = isNetworkConnected()
                var chapterResult: Result<MergedChapterAudio>? = null
                for (chapterAttempt in 1..2) {
                    chapterResult = narrationEngine.generateChapterAudio(
                        translation = settings.translation,
                        bookAbbr = book.abbr,
                        chapter = ch,
                        verses = verses,
                        narrator = settings.narrator,
                        style = settings.narrationStyle,
                        tempo = tempo,
                        pitch = pitch,
                        interVersePauseMs = pauseMs,
                        aiMode = settings.aiMode,
                        isOnline = networkReady,
                        mood = chosenMood,
                        onProgress = { p ->
                            BookDownloadCoordinator.update {
                                it.copy(
                                    currentBookName = book.name,
                                    currentChapter = ch,
                                    phaseLabel = "${book.name} $ch — ${p.phaseLabel}"
                                )
                            }
                        }
                    )
                    if (chapterResult.isSuccess) break
                }

                val finalRes = chapterResult
                if (finalRes != null && finalRes.isSuccess) {
                    val merged = finalRes.getOrThrow()
                    audioDao.upsertAudio(
                        GeneratedAudioEntity(
                            id = audioId,
                            translation = settings.translation,
                            bookAbbr = book.abbr,
                            bookName = book.name,
                            chapter = ch,
                            narratorId = settings.narrator.id,
                            narratorName = settings.narrator.displayName,
                            narrationStyle = settings.narrationStyle.label,
                            musicMood = chosenMood.id,
                            filePath = merged.outputFile.absolutePath,
                            fileSizeBytes = merged.fileSizeBytes,
                            durationMs = merged.totalDurationMs,
                            verseTimestampsJson = WavAudioMerger.timestampsToJson(merged.timestamps),
                            aiDirectionNotes = "${merged.engineLabel} • Unduh kitab: $title",
                            aiMode = settings.aiMode.id,
                            createdAt = System.currentTimeMillis()
                        )
                    )
                    completed++
                    updateProgressAndNotification(
                        title = title,
                        phase = "Tersimpan: ${book.name} Pasal $ch ($completed/$total)",
                        completed = completed,
                        skipped = skipped,
                        total = total,
                        currentBook = book.name,
                        currentChapter = ch
                    )
                } else {
                    failedChapters++
                    Log.w(TAG, "Chapter ${book.name} $ch synthesis failed: ${finalRes?.exceptionOrNull()?.localizedMessage}")
                }
            }

            val summary = if (failedChapters == 0) {
                "Selesai! $title ($completed/$total pasal siap diputar offline)."
            } else {
                "Selesai sebagian: $completed/$total pasal tersimpan offline ($failedChapters pasal gagal—ketuk kitab lagi untuk melanjutkan)."
            }

            BookDownloadCoordinator.set(
                AudioBatchProgressState(
                    isRunning = false,
                    title = title,
                    completedChapters = completed,
                    skippedExisting = skipped,
                    totalChapters = total,
                    phaseLabel = summary,
                    errorMessage = if (failedChapters > 0 && completed == 0) "Koneksi atau mesin TTS sedang sibuk. Coba lagi." else null,
                    completedMessage = if (completed > 0) summary else null
                )
            )
            postCompletionNotification(title, summary)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Background book download failed", e)
            BookDownloadCoordinator.update {
                it.copy(
                    isRunning = false,
                    errorMessage = "Unduhan berhenti pada $completed/$total pasal: ${e.localizedMessage ?: "gangguan jaringan/TTS"}. Ketuk lagi untuk melanjutkan tanpa mengulang."
                )
            }
        } finally {
            releaseWakeLock()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun isNetworkConnected(): Boolean {
        return runCatching {
            val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val active = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(active) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }.getOrDefault(false)
    }

    private fun updateProgressAndNotification(
        title: String,
        phase: String,
        completed: Int,
        skipped: Int,
        total: Int,
        currentBook: String,
        currentChapter: Int
    ) {
        BookDownloadCoordinator.update {
            it.copy(
                isRunning = true,
                title = title,
                currentBookName = currentBook,
                currentChapter = currentChapter,
                completedChapters = completed,
                skippedExisting = skipped,
                totalChapters = total,
                phaseLabel = phase,
                errorMessage = null
            )
        }
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIF_ID, buildNotification(title, phase, completed, total))
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    private fun buildNotification(
        title: String,
        subtitle: String,
        progress: Int,
        max: Int
    ): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val cancelIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, BookAudioDownloadService::class.java).apply { action = ACTION_CANCEL },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setContentIntent(openAppIntent)
            .setProgress(max.coerceAtLeast(1), progress.coerceIn(0, max.coerceAtLeast(1)), max <= 0)
            .addAction(android.R.drawable.ic_media_pause, "Jeda", cancelIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun postCompletionNotification(title: String, summary: String) {
        val openAppIntent = PendingIntent.getActivity(
            this,
            2,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val doneNotif = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("$title — Selesai")
            .setContentText(summary)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIF_ID + 1, doneNotif)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Unduhan Audio Alkitab Offline",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Menampilkan progres unduhan audio Alkitab per kitab di latar belakang"
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    private fun acquireWakeLock() {
        runCatching {
            if (wakeLock == null) {
                val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
                wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "GendevAudioBible::BookDownloadWakeLock")
            }
            if (wakeLock?.isHeld == false) {
                wakeLock?.acquire(90 * 60 * 1000L) // Max 90 min safeguard
            }
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        }
    }

    override fun onDestroy() {
        activeJob?.cancel()
        releaseWakeLock()
        narrationEngine.release()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.example.action.START_BOOK_DOWNLOAD"
        const val ACTION_CANCEL = "com.example.action.CANCEL_BOOK_DOWNLOAD"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_CHAPTER_KEYS = "extra_chapter_keys"
        const val EXTRA_MOOD_OVERRIDE = "extra_mood_override"
        const val EXTRA_TEMPO = "extra_tempo"
        const val EXTRA_PITCH = "extra_pitch"
        const val EXTRA_PAUSE_MS = "extra_pause_ms"
    }
}
