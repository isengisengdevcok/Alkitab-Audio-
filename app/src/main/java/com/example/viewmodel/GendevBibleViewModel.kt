package com.example.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.GeminiBibleService
import com.example.ai.NarrationDirectionSheet
import com.example.audio.AudioPlayerState
import com.example.audio.BookDownloadCoordinator
import com.example.audio.ChapterSynthesisProgress
import com.example.audio.CinematicAudioController
import com.example.audio.CinematicMusicSynthesizer
import com.example.audio.IndonesianNarrationEngine
import com.example.audio.LocalTtsDiagnostics
import com.example.audio.WavAudioMerger
import com.example.data.NetworkMonitor
import com.example.data.local.AppDatabase
import com.example.data.local.AppPreferences
import com.example.data.local.BibleVerseEntity
import com.example.data.local.BundledBibleSeedLoader
import com.example.data.local.ChatMessageEntity
import com.example.data.local.GeneratedAudioEntity
import com.example.data.local.SyncCheckpointEntity
import com.example.data.local.SyncedChapterEntity
import com.example.data.local.UserSettings
import com.example.data.repository.BibleRepository
import com.example.data.repository.SyncProgressState
import com.example.domain.AiOperationMode
import com.example.domain.AppThemeMode
import com.example.domain.BibleBook
import com.example.domain.BibleCatalog
import com.example.domain.CinematicMood
import com.example.domain.NarrationStyle
import com.example.domain.NarratorProfile
import com.example.domain.RepeatMode
import com.example.domain.Testament
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private const val TAG = "GendevBibleVM"

data class AudioBatchProgressState(
    val isRunning: Boolean = false,
    val title: String = "",
    val currentBookName: String = "",
    val currentChapter: Int = 0,
    val completedChapters: Int = 0,
    val skippedExisting: Int = 0,
    val totalChapters: Int = 0,
    val phaseLabel: String = "",
    val errorMessage: String? = null,
    val completedMessage: String? = null
) {
    val fraction: Float
        get() = if (totalChapters > 0) (completedChapters.toFloat() / totalChapters).coerceIn(0f, 1f) else 0f
}

sealed interface ChapterLoadState {
    data object Loading : ChapterLoadState
    data class Ready(val verses: List<BibleVerseEntity>, val isFromCache: Boolean) : ChapterLoadState
    data class Error(val message: String) : ChapterLoadState
}

sealed interface StudioGenerationState {
    data object Idle : StudioGenerationState
    data class DirectingWithAi(val message: String) : StudioGenerationState
    data class Synthesizing(val progress: ChapterSynthesisProgress) : StudioGenerationState
    data class Success(val audio: GeneratedAudioEntity, val direction: NarrationDirectionSheet?) : StudioGenerationState
    data class Error(val message: String) : StudioGenerationState
}

sealed interface AssistantUiState {
    data object Idle : AssistantUiState
    data object Loading : AssistantUiState
    data class Streaming(val partialText: String) : AssistantUiState
    data class Error(val message: String) : AssistantUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
class GendevBibleViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getInstance(application)
    private val preferences = AppPreferences(application)
    private val bibleRepository = BibleRepository(
        bibleDao = database.bibleDao(),
        checkpointDao = database.syncCheckpointDao()
    )
    private val audioDao = database.generatedAudioDao()
    private val chatDao = database.chatDao()
    private val musicSynthesizer = CinematicMusicSynthesizer(application)
    private val narrationEngine = IndonesianNarrationEngine(application)
    private val geminiService = GeminiBibleService()
    private val networkMonitor = NetworkMonitor(application)

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline

    val settings: StateFlow<UserSettings> = preferences.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = UserSettings()
    )

    val syncProgress: StateFlow<SyncProgressState> = bibleRepository.syncProgress

    val activeCheckpoint: StateFlow<SyncCheckpointEntity?> = bibleRepository.observeActiveCheckpoint()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), null)

    val syncedChapters: StateFlow<List<SyncedChapterEntity>> = bibleRepository.observeAllSyncedChapters()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val generatedAudioList: StateFlow<List<GeneratedAudioEntity>> = audioDao.observeAllAudio()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val totalAudioBytes: StateFlow<Long> = audioDao.observeTotalAudioBytes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), 0L)

    val chatMessages: StateFlow<List<ChatMessageEntity>> = chatDao.observeMessages()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    // Active Bible Reader selection
    private val _selectedBook = MutableStateFlow(BibleCatalog.findByAbbr("Mzm"))
    val selectedBook: StateFlow<BibleBook> = _selectedBook.asStateFlow()

    private val _selectedChapter = MutableStateFlow(23)
    val selectedChapter: StateFlow<Int> = _selectedChapter.asStateFlow()

    private val _chapterLoadState = MutableStateFlow<ChapterLoadState>(ChapterLoadState.Loading)
    val chapterLoadState: StateFlow<ChapterLoadState> = _chapterLoadState.asStateFlow()

    // Reactive verses for currently selected chapter
    val currentChapterVerses: StateFlow<List<BibleVerseEntity>> = combine(
        settings,
        _selectedBook,
        _selectedChapter
    ) { userSettings, book, chapter ->
        Triple(userSettings.translation, book.abbr, chapter)
    }.flatMapLatest { (translation, bookAbbr, chapter) ->
        bibleRepository.observeChapterVerses(translation, bookAbbr, chapter)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    // Reactive verses for currently playing chapter in Audio Player
    private val _playerChapterVerses = MutableStateFlow<List<BibleVerseEntity>>(emptyList())
    val playerChapterVerses: StateFlow<List<BibleVerseEntity>> = _playerChapterVerses.asStateFlow()

    // Studio controls state
    private val _studioBook = MutableStateFlow(BibleCatalog.findByAbbr("Mzm"))
    val studioBook: StateFlow<BibleBook> = _studioBook.asStateFlow()

    private val _studioChapter = MutableStateFlow(23)
    val studioChapter: StateFlow<Int> = _studioChapter.asStateFlow()

    private val _studioTempo = MutableStateFlow(0.95f)
    val studioTempo: StateFlow<Float> = _studioTempo.asStateFlow()

    private val _studioPitch = MutableStateFlow(0.92f)
    val studioPitch: StateFlow<Float> = _studioPitch.asStateFlow()

    private val _studioPauseMs = MutableStateFlow(850L)
    val studioPauseMs: StateFlow<Long> = _studioPauseMs.asStateFlow()

    private val _studioMood = MutableStateFlow(CinematicMood.WORSHIP)
    val studioMood: StateFlow<CinematicMood> = _studioMood.asStateFlow()

    private val _studioState = MutableStateFlow<StudioGenerationState>(StudioGenerationState.Idle)
    val studioState: StateFlow<StudioGenerationState> = _studioState.asStateFlow()

    private val _lastDirectionSheet = MutableStateFlow<NarrationDirectionSheet?>(null)
    val lastDirectionSheet: StateFlow<NarrationDirectionSheet?> = _lastDirectionSheet.asStateFlow()

    private val _localDiagnostics = MutableStateFlow<LocalTtsDiagnostics?>(null)
    val localDiagnostics: StateFlow<LocalTtsDiagnostics?> = _localDiagnostics.asStateFlow()

    private val _assistantState = MutableStateFlow<AssistantUiState>(AssistantUiState.Idle)
    val assistantState: StateFlow<AssistantUiState> = _assistantState.asStateFlow()

    private val _offlineSearchResults = MutableStateFlow<List<BibleVerseEntity>>(emptyList())
    val offlineSearchResults: StateFlow<List<BibleVerseEntity>> = _offlineSearchResults.asStateFlow()

    private val _dailyVerse = MutableStateFlow<BibleVerseEntity?>(null)
    val dailyVerse: StateFlow<BibleVerseEntity?> = _dailyVerse.asStateFlow()

    val audioBatchProgress: StateFlow<AudioBatchProgressState> = BookDownloadCoordinator.progress

    private var smartPrefetchJob: Job? = null
    private var seedImportJob: Job? = null

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _sleepTimerExitEvent = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val sleepTimerExitEvent: SharedFlow<Unit> = _sleepTimerExitEvent.asSharedFlow()

    private val audioController = CinematicAudioController(
        context = application.applicationContext,
        musicSynthesizer = musicSynthesizer,
        narrationEngine = narrationEngine,
        onChapterEnded = { bookAbbr, chapter ->
            handleAutoAdvance(bookAbbr, chapter)
        },
        onSavePosition = { bookAbbr, chapter, verse, positionMs ->
            viewModelScope.launch {
                preferences.saveLastPosition(bookAbbr, chapter, verse, positionMs)
            }
        },
        onSleepTimerCompleted = { closeApp ->
            postNotice(
                if (closeApp) "Timer tidur selesai. Audio dihentikan dan aplikasi ditutup."
                else "Timer tidur selesai. Pemutaran latar belakang dihentikan."
            )
            if (closeApp) {
                _sleepTimerExitEvent.tryEmit(Unit)
            }
        }
    )

    val playerState: StateFlow<AudioPlayerState> = audioController.state

    init {
        viewModelScope.launch {
            val saved = preferences.settingsFlow.first()
            val book = BibleCatalog.findByAbbr(saved.lastBookAbbr)
            _selectedBook.value = book
            _selectedChapter.value = saved.lastChapter.coerceIn(1, book.chapters)
            _studioBook.value = book
            _studioChapter.value = saved.lastChapter.coerceIn(1, book.chapters)
            _studioPitch.value = saved.narrator.defaultPitch
            _studioTempo.value = saved.narrator.defaultRate
            _studioPauseMs.value = saved.interVersePauseMs
            _studioMood.value = saved.selectedMood

            audioController.setNarratorVolume(saved.narratorVolume)
            audioController.setMusicVolume(saved.musicVolume)
            audioController.setMusicMuted(saved.musicMuted)
            audioController.setAutoDucking(saved.autoDucking)
            audioController.setPlaybackSpeed(saved.playbackSpeed)
            audioController.setRepeatMode(saved.repeatMode)
            audioController.setAutoAdvanceChapter(saved.autoAdvanceChapter)

            reconcileOfflineAudioStorage()
            seedImportJob = viewModelScope.launch {
                val imported = BundledBibleSeedLoader.importIfPresent(application.applicationContext, database.bibleDao())
                if (imported > 0) {
                    postNotice("Seluruh 66 Kitab Alkitab ($imported pasal) otomatis siap dibaca offline!")
                }
            }
            seedImportJob?.join()
            refreshDailyVerse(randomize = false)
            loadChapter(book, _selectedChapter.value, forceRefresh = false)
            refreshLocalTtsDiagnostics()
        }
    }

    fun shuffleDailyVerse() {
        viewModelScope.launch {
            refreshDailyVerse(randomize = true)
        }
    }

    private suspend fun refreshDailyVerse(randomize: Boolean) {
        val picked = withContext(Dispatchers.IO) {
            bibleRepository.getDailyOrRandomVerse(
                translation = settings.value.translation,
                randomize = randomize
            )
        }
        if (picked != null) {
            _dailyVerse.value = picked
        }
    }

    /**
     * Safeguard across APK updates / backup restores:
     * Scans `filesDir/audio_chapters` for any downloaded chapter `.wav` files whose Room index
     * entry is missing, re-indexing them automatically so downloaded audio is never lost.
     */
    private fun reconcileOfflineAudioStorage() {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val audioDir = File(getApplication<Application>().filesDir, "audio_chapters")
                val files = audioDir.listFiles { f -> f.isFile && f.extension.equals("wav", ignoreCase = true) }
                    ?: return@launch
                for (file in files) {
                    if (file.length() <= 44L) continue
                    val parsed = parseChapterAudioFileName(file.name) ?: continue
                    val audioId = "${parsed.translation}:${parsed.bookAbbr}:${parsed.chapter}:${parsed.narratorId}"
                    val existing = audioDao.getById(audioId)
                    if (existing == null || existing.filePath != file.absolutePath) {
                        val book = BibleCatalog.findByAbbr(parsed.bookAbbr)
                        val narrator = NarratorProfile.fromId(parsed.narratorId)
                        // Estimate PCM 22050Hz 16-bit mono duration if re-indexed after restore
                        val estDurationMs = (((file.length() - 44L).coerceAtLeast(0L) * 1000L) / 44_100L)
                            .coerceAtLeast(1_000L)
                        audioDao.upsertAudio(
                            GeneratedAudioEntity(
                                id = audioId,
                                translation = parsed.translation,
                                bookAbbr = book.abbr,
                                bookName = book.name,
                                chapter = parsed.chapter,
                                narratorId = narrator.id,
                                narratorName = narrator.displayName,
                                narrationStyle = existing?.narrationStyle ?: NarrationStyle.CINEMATIC.label,
                                musicMood = existing?.musicMood ?: book.defaultMood.id,
                                filePath = file.absolutePath,
                                fileSizeBytes = file.length(),
                                durationMs = existing?.durationMs ?: estDurationMs,
                                verseTimestampsJson = existing?.verseTimestampsJson ?: "[]",
                                aiDirectionNotes = existing?.aiDirectionNotes
                                    ?: "Dipulihkan otomatis dari penyimpanan lokal setelah pembaruan APK.",
                                aiMode = existing?.aiMode ?: AiOperationMode.LOCAL_AI.id,
                                createdAt = existing?.createdAt ?: file.lastModified()
                            )
                        )
                    }
                }
            }.onFailure { e ->
                Log.w(TAG, "Offline audio reconciliation skipped: ${e.localizedMessage}")
            }
        }
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun notifyUser(msg: String) {
        postNotice(msg)
    }

    private fun postNotice(msg: String) {
        _snackbarMessage.value = msg
    }

    // ==================== BIBLE READER & SYNC ====================

    fun selectChapter(book: BibleBook, chapter: Int, forceRefresh: Boolean = false) {
        val validChapter = chapter.coerceIn(1, book.chapters)
        _selectedBook.value = book
        _selectedChapter.value = validChapter
        _studioBook.value = book
        _studioChapter.value = validChapter
        _studioMood.value = book.defaultMood
        loadChapter(book, validChapter, forceRefresh)
    }

    fun loadChapter(book: BibleBook, chapter: Int, forceRefresh: Boolean = false) {
        viewModelScope.launch {
            _chapterLoadState.value = ChapterLoadState.Loading
            seedImportJob?.join()
            val s = settings.value
            val cached = bibleRepository.getChapterVerses(s.translation, book.abbr, chapter)
            if (cached.isNotEmpty() && !forceRefresh) {
                _chapterLoadState.value = ChapterLoadState.Ready(cached, isFromCache = true)
                return@launch
            }

            val result = bibleRepository.syncSingleChapter(
                translation = s.translation,
                book = book,
                chapter = chapter,
                customGraphQlUrl = s.alkitabGraphQlUrl,
                forceRefresh = forceRefresh
            )
            result.fold(
                onSuccess = { verses ->
                    _chapterLoadState.value = ChapterLoadState.Ready(verses, isFromCache = false)
                },
                onFailure = { err ->
                    if (cached.isNotEmpty()) {
                        _chapterLoadState.value = ChapterLoadState.Ready(cached, isFromCache = true)
                        postNotice("Menampilkan teks offline. Gagal menyegarkan: ${err.localizedMessage}")
                    } else {
                        _chapterLoadState.value = ChapterLoadState.Error(
                            err.localizedMessage
                                ?: "Gagal mengambil ${book.name} pasal $chapter. Periksa koneksi internet Anda atau unduh untuk mode offline."
                        )
                    }
                }
            )
        }
    }

    fun downloadCurrentBook() {
        val s = settings.value
        bibleRepository.startBookSync(s.translation, _selectedBook.value, s.alkitabGraphQlUrl)
        postNotice("Mengunduh kitab ${_selectedBook.value.name} ke database SQLite lokal...")
    }

    fun downloadBook(book: BibleBook) {
        val s = settings.value
        bibleRepository.startBookSync(s.translation, book, s.alkitabGraphQlUrl)
        postNotice("Sinkronisasi kitab ${book.name} dimulai...")
    }

    fun downloadTestament(testament: Testament) {
        val s = settings.value
        bibleRepository.startTestamentSync(s.translation, testament, s.alkitabGraphQlUrl)
        postNotice("Sinkronisasi ${testament.labelId} dimulai...")
    }

    fun downloadFullBible() {
        val s = settings.value
        bibleRepository.startFullBibleSync(s.translation, s.alkitabGraphQlUrl)
        postNotice("Sinkronisasi seluruh Alkitab (${BibleCatalog.totalChapters} pasal) dimulai...")
    }

    fun resumeActiveSync() {
        val cp = activeCheckpoint.value ?: return
        bibleRepository.resumeCheckpoint(cp, settings.value.alkitabGraphQlUrl)
        postNotice("Melanjutkan sinkronisasi ${cp.scopeLabel}...")
    }

    fun pauseSync() {
        bibleRepository.pauseOrCancelSync()
    }

    fun searchOfflineVerses(query: String) {
        viewModelScope.launch {
            if (query.trim().length < 2) {
                _offlineSearchResults.value = emptyList()
                return@launch
            }
            _offlineSearchResults.value = bibleRepository.searchOffline(settings.value.translation, query.trim())
        }
    }

    fun deleteSyncedChapter(chapter: SyncedChapterEntity) {
        viewModelScope.launch {
            bibleRepository.deleteSyncedChapter(chapter.translation, chapter.bookAbbr, chapter.chapter)
            postNotice("Teks ${chapter.bookName} ${chapter.chapter} dihapus dari cache offline.")
        }
    }

    // ==================== AI AUDIO STUDIO ====================

    fun selectStudioChapter(book: BibleBook, chapter: Int) {
        _studioBook.value = book
        _studioChapter.value = chapter.coerceIn(1, book.chapters)
        _studioMood.value = book.defaultMood
        _lastDirectionSheet.value = null
    }

    fun setStudioTempo(tempo: Float) {
        _studioTempo.value = tempo.coerceIn(0.65f, 1.35f)
        syncLiveVoiceSettings()
    }

    fun setStudioPitch(pitch: Float) {
        _studioPitch.value = pitch.coerceIn(0.70f, 1.30f)
        syncLiveVoiceSettings()
    }

    fun setStudioPauseMs(pauseMs: Long) {
        _studioPauseMs.value = pauseMs.coerceIn(300L, 2000L)
        viewModelScope.launch { preferences.updateInterVersePause(_studioPauseMs.value) }
        syncLiveVoiceSettings()
    }

    fun setStudioMood(mood: CinematicMood) {
        _studioMood.value = mood
        viewModelScope.launch { preferences.updateSelectedMood(mood) }
        if (playerState.value.isLoaded) {
            audioController.setMood(if (settings.value.musicMuted) CinematicMood.NONE else mood)
        }
    }

    fun selectNarrator(profile: NarratorProfile) {
        _studioPitch.value = profile.defaultPitch
        _studioTempo.value = profile.defaultRate
        viewModelScope.launch {
            preferences.updateNarrator(profile)
            syncLiveVoiceSettings(narratorOverride = profile)
        }
    }

    fun selectNarrationStyle(style: NarrationStyle) {
        _studioPauseMs.value = style.defaultPauseMs
        viewModelScope.launch {
            preferences.updateNarrationStyle(style)
            syncLiveVoiceSettings(styleOverride = style)
        }
    }

    private fun syncLiveVoiceSettings(
        narratorOverride: NarratorProfile? = null,
        styleOverride: NarrationStyle? = null
    ) {
        val s = settings.value
        audioController.updateLiveVoiceConfig(
            narrator = narratorOverride ?: s.narrator,
            style = styleOverride ?: s.narrationStyle,
            tempo = _studioTempo.value,
            pitch = _studioPitch.value,
            interVersePauseMs = _studioPauseMs.value
        )
    }

    fun previewNarratorVoice() {
        viewModelScope.launch {
            val s = settings.value
            val verses = bibleRepository.getChapterVerses(s.translation, _studioBook.value.abbr, _studioChapter.value)
            val sampleText = verses.firstOrNull { it.type == "content" }?.content
                ?: "Tuhan adalah gembalaku, takkan kekurangan aku; Allah menuntunku di jalan yang benar."
            val res = narrationEngine.previewVoice(
                sampleText = sampleText,
                narrator = s.narrator,
                style = s.narrationStyle,
                mood = _studioMood.value,
                tempo = _studioTempo.value,
                pitch = _studioPitch.value,
                volume = s.narratorVolume,
                aiMode = s.aiMode,
                isOnline = isOnline.value
            )
            res.fold(
                onSuccess = { voiceName ->
                    postNotice("Memutar pratinjau ${s.narrator.displayName} • $voiceName")
                },
                onFailure = { err ->
                    postNotice(err.localizedMessage ?: "Gagal memutar pratinjau suara.")
                }
            )
        }
    }

    fun stopVoicePreview() {
        narrationEngine.stopPreview()
    }

    fun requestAiNarrationDirection() {
        viewModelScope.launch {
            val s = settings.value
            if (!isOnline.value) {
                _studioState.value = StudioGenerationState.Error(
                    "Mode Google AI memerlukan koneksi internet. Gunakan Mode AI Lokal untuk sintesis offline."
                )
                return@launch
            }

            val book = _studioBook.value
            val chapter = _studioChapter.value
            val verses = ensureVersesForAudio(s.translation, book, chapter, s.alkitabGraphQlUrl)
            if (verses.isEmpty()) {
                _studioState.value = StudioGenerationState.Error(
                    "Gagal mengambil teks ${book.name} $chapter dari Alkitab API. Periksa koneksi internet."
                )
                return@launch
            }

            _studioState.value = StudioGenerationState.DirectingWithAi(
                "Gemini AI sedang menganalisis suasana, tempo, jeda, dan pelafalan nama Alkitab untuk ${book.name} $chapter..."
            )
            try {
                val direction = geminiService.generateNarrationDirection(
                    bookName = book.name,
                    chapter = chapter,
                    translation = s.translation,
                    verses = verses
                )
                _lastDirectionSheet.value = direction
                _studioMood.value = direction.recommendedMood
                _studioTempo.value = direction.recommendedTempo
                _studioPauseMs.value = direction.recommendedPauseMs
                preferences.updateNarrationStyle(direction.recommendedStyle)
                _studioState.value = StudioGenerationState.Idle
                postNotice("Arahan sinematik Gemini diterapkan: ${direction.recommendedStyle.label} + musik ${direction.recommendedMood.title}")
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Direction timed out", e)
                _studioState.value = StudioGenerationState.Error("Permintaan arahan Gemini habis waktu. Silakan coba lagi.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Direction failed", e)
                _studioState.value = StudioGenerationState.Error(
                    e.localizedMessage ?: "Layanan Google AI tidak tersedia saat ini."
                )
            }
        }
    }

    fun generateChapterAudio(
        book: BibleBook = _studioBook.value,
        chapter: Int = _studioChapter.value,
        autoPlayAfter: Boolean = false
    ) {
        viewModelScope.launch {
            val s = settings.value
            val verses = ensureVersesForAudio(s.translation, book, chapter, s.alkitabGraphQlUrl)
            if (verses.isEmpty()) {
                _studioState.value = StudioGenerationState.Error(
                    "Teks ${book.name} pasal $chapter belum tersedia offline dan tidak dapat diunduh saat ini."
                )
                return@launch
            }

            var direction: NarrationDirectionSheet? = _lastDirectionSheet.value
            // In Google AI mode when online and no direction sheet yet, fetch Gemini direction automatically
            if (s.aiMode == AiOperationMode.GOOGLE_AI && isOnline.value && direction == null) {
                _studioState.value = StudioGenerationState.DirectingWithAi(
                    "Menyusun arahan ekspresi narasi Gemini AI untuk ${book.name} $chapter..."
                )
                runCatching {
                    geminiService.generateNarrationDirection(
                        bookName = book.name,
                        chapter = chapter,
                        translation = s.translation,
                        verses = verses
                    )
                }.onSuccess { dir ->
                    direction = dir
                    _lastDirectionSheet.value = dir
                    _studioMood.value = dir.recommendedMood
                }.onFailure { err ->
                    Log.w(TAG, "Gemini direction skipped due to error: ${err.localizedMessage}")
                }
            }

            val chosenStyle = direction?.recommendedStyle ?: s.narrationStyle
            val chosenMood = _studioMood.value
            val chosenPause = direction?.recommendedPauseMs ?: _studioPauseMs.value
            val chosenTempo = _studioTempo.value

            val synthResult = narrationEngine.generateChapterAudio(
                translation = s.translation,
                bookAbbr = book.abbr,
                chapter = chapter,
                verses = verses,
                narrator = s.narrator,
                style = chosenStyle,
                tempo = chosenTempo,
                pitch = _studioPitch.value,
                interVersePauseMs = chosenPause,
                aiMode = s.aiMode,
                isOnline = isOnline.value,
                mood = chosenMood,
                directorNote = direction?.emotionalArc,
                onProgress = { progress ->
                    _studioState.value = StudioGenerationState.Synthesizing(progress)
                }
            )

            synthResult.fold(
                onSuccess = { merged ->
                    val audioId = "${s.translation}:${book.abbr}:$chapter:${s.narrator.id}"
                    val notes = buildString {
                        append(merged.engineLabel)
                        direction?.emotionalArc?.takeIf { it.isNotBlank() }?.let { arc ->
                            append(" • ").append(arc)
                        }
                    }
                    val entity = GeneratedAudioEntity(
                        id = audioId,
                        translation = s.translation,
                        bookAbbr = book.abbr,
                        bookName = book.name,
                        chapter = chapter,
                        narratorId = s.narrator.id,
                        narratorName = s.narrator.displayName,
                        narrationStyle = chosenStyle.label,
                        musicMood = chosenMood.id,
                        filePath = merged.outputFile.absolutePath,
                        fileSizeBytes = merged.fileSizeBytes,
                        durationMs = merged.totalDurationMs,
                        verseTimestampsJson = WavAudioMerger.timestampsToJson(merged.timestamps),
                        aiDirectionNotes = notes,
                        aiMode = s.aiMode.id,
                        createdAt = System.currentTimeMillis()
                    )
                    audioDao.upsertAudio(entity)
                    preferences.saveChapterMood(book.abbr, chapter, chosenMood)
                    _studioState.value = StudioGenerationState.Success(entity, direction)
                    postNotice("Audio ${book.name} $chapter tersimpan (${merged.engineLabel} • ${formatFileSize(entity.fileSizeBytes)}).")

                    if (autoPlayAfter) {
                        playGeneratedAudio(entity)
                    }
                },
                onFailure = { err ->
                    _studioState.value = StudioGenerationState.Error(
                        err.localizedMessage ?: "Gagal menghasilkan audio narasi."
                    )
                }
            )
        }
    }

    private suspend fun ensureVersesForAudio(
        translation: String,
        book: BibleBook,
        chapter: Int,
        graphQlUrl: String
    ): List<BibleVerseEntity> {
        val local = bibleRepository.getChapterVerses(translation, book.abbr, chapter)
        if (local.isNotEmpty()) return local
        return bibleRepository.syncSingleChapter(
            translation = translation,
            book = book,
            chapter = chapter,
            customGraphQlUrl = graphQlUrl,
            forceRefresh = false
        ).getOrDefault(emptyList())
    }

    fun refreshLocalTtsDiagnostics() {
        viewModelScope.launch {
            _localDiagnostics.value = narrationEngine.inspectLocalDiagnostics()
        }
    }

    // ==================== INSTANT OFFLINE TTS & MUSIC PLAYER ====================

    fun playChapterNow(
        book: BibleBook,
        chapter: Int,
        startVerse: Int = 1,
        moodOverride: CinematicMood? = null
    ) {
        viewModelScope.launch {
            val validChapter = chapter.coerceIn(1, book.chapters)
            val s = settings.value
            seedImportJob?.join()

            val verses = ensureVersesForAudio(s.translation, book, validChapter, s.alkitabGraphQlUrl)
            if (verses.isEmpty()) {
                postNotice("Teks ${book.name} pasal $validChapter belum tersedia.")
                return@launch
            }

            _playerChapterVerses.value = verses
            val chosenMood = when {
                s.musicMuted -> CinematicMood.NONE
                moodOverride != null -> moodOverride
                _studioBook.value.abbr == book.abbr && _studioChapter.value == validChapter -> _studioMood.value
                else -> book.defaultMood
            }

            audioController.playLiveChapter(
                book = book,
                chapter = validChapter,
                translation = s.translation,
                verses = verses,
                narrator = s.narrator,
                style = s.narrationStyle,
                tempo = _studioTempo.value,
                pitch = _studioPitch.value,
                interVersePauseMs = _studioPauseMs.value,
                mood = chosenMood,
                startVerse = startVerse,
                autoPlay = true
            )
            preferences.saveLastPosition(book.abbr, validChapter, startVerse, 0L)
        }
    }

    fun playOrGenerateChapter(book: BibleBook, chapter: Int, startVerse: Int = 1) {
        playChapterNow(book = book, chapter = chapter, startVerse = startVerse)
    }

    fun playGeneratedAudio(audio: GeneratedAudioEntity, startVerse: Int = 1) {
        val book = BibleCatalog.findByAbbr(audio.bookAbbr)
        playChapterNow(
            book = book,
            chapter = audio.chapter,
            startVerse = startVerse,
            moodOverride = CinematicMood.fromId(audio.musicMood)
        )
    }

    private fun triggerSmartNextChapterPrefetch(currentBookAbbr: String, currentChapter: Int) {
        val nextPair = BibleCatalog.nextChapter(currentBookAbbr, currentChapter) ?: return
        if (audioBatchProgress.value.isRunning) return
        smartPrefetchJob?.cancel()
        smartPrefetchJob = viewModelScope.launch(Dispatchers.IO) {
            val s = settings.value
            val (nextBook, nextCh) = nextPair
            val existing = audioDao.getLatestAudioForChapter(s.translation, nextBook.abbr, nextCh)
            if (existing != null && File(existing.filePath).exists()) return@launch
            val verses = ensureVersesForAudio(s.translation, nextBook, nextCh, s.alkitabGraphQlUrl)
            if (verses.isEmpty()) return@launch
            val synth = narrationEngine.generateChapterAudio(
                translation = s.translation,
                bookAbbr = nextBook.abbr,
                chapter = nextCh,
                verses = verses,
                narrator = s.narrator,
                style = s.narrationStyle,
                tempo = s.narrator.defaultRate,
                pitch = s.narrator.defaultPitch,
                interVersePauseMs = s.interVersePauseMs,
                aiMode = s.aiMode,
                isOnline = isOnline.value,
                mood = nextBook.defaultMood,
                onProgress = {}
            )
            synth.onSuccess { merged ->
                val audioId = "${s.translation}:${nextBook.abbr}:$nextCh:${s.narrator.id}"
                audioDao.upsertAudio(
                    GeneratedAudioEntity(
                        id = audioId,
                        translation = s.translation,
                        bookAbbr = nextBook.abbr,
                        bookName = nextBook.name,
                        chapter = nextCh,
                        narratorId = s.narrator.id,
                        narratorName = s.narrator.displayName,
                        narrationStyle = s.narrationStyle.label,
                        musicMood = nextBook.defaultMood.id,
                        filePath = merged.outputFile.absolutePath,
                        fileSizeBytes = merged.fileSizeBytes,
                        durationMs = merged.totalDurationMs,
                        verseTimestampsJson = WavAudioMerger.timestampsToJson(merged.timestamps),
                        aiDirectionNotes = "${merged.engineLabel} • Disiapkan otomatis oleh Smart Offline Prefetch.",
                        aiMode = s.aiMode.id,
                        createdAt = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    /**
     * Launches the Foreground `BookAudioDownloadService` (`dataSync`) to download all chapters of a chosen Book
     * (e.g. Kejadian 1..50, Matius 1..28) rapidly in the background even when screen is off,
     * automatically skipping chapters already saved offline and fetching any missing text in parallel.
     */
    fun startBookAudioBatchDownload(book: BibleBook) {
        smartPrefetchJob?.cancel()
        BookDownloadCoordinator.startBookDownload(
            context = getApplication<Application>().applicationContext,
            book = book,
            tempo = _studioTempo.value,
            pitch = _studioPitch.value,
            pauseMs = _studioPauseMs.value
        )
        postNotice("Mengunduh Audio Kitab ${book.name} (${book.chapters} pasal) di latar belakang...")
    }

    /**
     * Uses Gemini AI (Firebase AI Logic) to curate a thematic 3-4 chapter offline pack
     * and launches the background Foreground Service to build all offline audio files.
     */
    fun startAiCuratedOfflinePack(topic: String) {
        viewModelScope.launch {
            if (!isOnline.value) {
                BookDownloadCoordinator.set(
                    AudioBatchProgressState(
                        isRunning = false,
                        errorMessage = "Kurasi paket cerdas Gemini AI memerlukan koneksi internet."
                    )
                )
                return@launch
            }
            BookDownloadCoordinator.set(
                AudioBatchProgressState(
                    isRunning = true,
                    title = "Kurasi AI: $topic",
                    phaseLabel = "Gemini AI sedang memilih pasal terbaik untuk paket offline \"$topic\"..."
                )
            )
            try {
                val plan = geminiService.recommendOfflineAudioPack(topic)
                val resolved = plan.chapters.mapNotNull { (abbr, ch) ->
                    val book = BibleCatalog.findByName(abbr) ?: return@mapNotNull null
                    if (ch in 1..book.chapters) book.abbr to ch else null
                }.distinct()

                if (resolved.isEmpty()) {
                    BookDownloadCoordinator.set(
                        AudioBatchProgressState(
                            isRunning = false,
                            errorMessage = "Gemini tidak menemukan pasal valid untuk topik tersebut."
                        )
                    )
                    return@launch
                }

                postNotice("${plan.title}: mulai mengunduh di latar belakang...")
                BookDownloadCoordinator.startBatchDownload(
                    context = getApplication<Application>().applicationContext,
                    title = plan.title,
                    chapters = resolved,
                    moodOverrideId = plan.mood.id,
                    tempo = _studioTempo.value,
                    pitch = _studioPitch.value,
                    pauseMs = _studioPauseMs.value
                )
            } catch (e: TimeoutCancellationException) {
                BookDownloadCoordinator.set(
                    AudioBatchProgressState(
                        isRunning = false,
                        errorMessage = "Kurasi AI habis waktu. Silakan coba lagi."
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                BookDownloadCoordinator.set(
                    AudioBatchProgressState(
                        isRunning = false,
                        errorMessage = e.localizedMessage ?: "Gagal meminta rekomendasi paket audio Gemini AI."
                    )
                )
            }
        }
    }

    fun cancelAudioBatchDownload() {
        BookDownloadCoordinator.cancelDownload(getApplication<Application>().applicationContext)
    }

    fun updateSmartOfflinePrefetch(enabled: Boolean) {
        viewModelScope.launch {
            preferences.updateSmartOfflinePrefetch(enabled)
            postNotice(
                if (enabled) "Smart Prefetch aktif: pasal berikutnya otomatis disiapkan offline saat diputar."
                else "Smart Prefetch dimatikan."
            )
        }
    }

    fun resumeLastListening() {
        val current = playerState.value
        if (current.isLoaded && !current.isPlaying) {
            audioController.togglePlayPause()
            return
        }
        val s = settings.value
        val book = BibleCatalog.findByAbbr(s.lastBookAbbr)
        playChapterNow(book = book, chapter = s.lastChapter, startVerse = s.lastVerse)
    }

    private fun handleAutoAdvance(bookAbbr: String, chapter: Int) {
        val next = BibleCatalog.nextChapter(bookAbbr, chapter) ?: return
        playChapterNow(book = next.first, chapter = next.second, startVerse = 1)
    }

    fun togglePlayPause() = audioController.togglePlayPause()
    fun seekTo(positionMs: Long) = audioController.seekTo(positionMs)
    fun seekToVerse(verseNumber: Int) = audioController.seekToVerse(verseNumber)
    fun nextVerse() = audioController.nextVerse()
    fun previousVerse() = audioController.previousVerse()

    fun setNarratorVolume(volume: Float) {
        audioController.setNarratorVolume(volume)
        viewModelScope.launch { preferences.updateNarratorVolume(volume) }
    }

    fun setMusicVolume(volume: Float) {
        audioController.setMusicVolume(volume)
        viewModelScope.launch { preferences.updateMusicVolume(volume) }
    }

    fun setMusicMuted(muted: Boolean) {
        audioController.setMusicMuted(muted)
        viewModelScope.launch { preferences.updateMusicMuted(muted) }
    }

    fun setAutoDucking(enabled: Boolean) {
        audioController.setAutoDucking(enabled)
        viewModelScope.launch { preferences.updateAutoDucking(enabled) }
    }

    fun setPlayerMood(mood: CinematicMood) {
        audioController.setMood(mood)
        val s = playerState.value
        viewModelScope.launch {
            preferences.updateSelectedMood(mood)
            if (s.isLoaded) {
                preferences.saveChapterMood(s.bookAbbr, s.chapter, mood)
            }
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        audioController.setPlaybackSpeed(speed)
        viewModelScope.launch { preferences.updatePlaybackSpeed(speed) }
    }

    fun cycleRepeatMode() {
        val next = when (playerState.value.repeatMode) {
            RepeatMode.OFF -> RepeatMode.VERSE
            RepeatMode.VERSE -> RepeatMode.CHAPTER
            RepeatMode.CHAPTER -> RepeatMode.OFF
        }
        audioController.setRepeatMode(next)
        viewModelScope.launch { preferences.updateRepeatMode(next) }
    }

    fun setAutoAdvanceChapter(enabled: Boolean) {
        audioController.setAutoAdvanceChapter(enabled)
        viewModelScope.launch { preferences.updateAutoAdvance(enabled) }
    }

    fun setSleepTimerMinutes(minutes: Int) {
        audioController.setSleepTimerMinutes(minutes)
        if (minutes > 0) {
            postNotice("Timer tidur diatur $minutes menit (audio meredup halus sebelum mati).")
        } else {
            postNotice("Timer tidur dimatikan.")
        }
    }

    fun setSleepTimerEndOfChapter() {
        audioController.setSleepTimerEndOfChapter()
        postNotice("Timer tidur aktif: berhenti otomatis di akhir pasal ini.")
    }

    fun extendSleepTimer(extraMinutes: Int = 5) {
        audioController.extendSleepTimerMinutes(extraMinutes)
        postNotice("Timer tidur ditambah +$extraMinutes menit.")
    }

    fun cancelSleepTimer() {
        audioController.cancelSleepTimer()
        postNotice("Timer tidur dibatalkan.")
    }

    fun setSleepTimerCloseAppOnEnd(enabled: Boolean) {
        audioController.setSleepTimerCloseAppOnEnd(enabled)
    }

    fun deleteGeneratedAudio(audio: GeneratedAudioEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            if (playerState.value.audioId == audio.id) {
                withContext(Dispatchers.Main) { audioController.pause() }
            }
            runCatching { File(audio.filePath).delete() }
            audioDao.deleteById(audio.id)
            postNotice("Audio ${audio.bookName} ${audio.chapter} dihapus dari penyimpanan perangkat.")
        }
    }

    // ==================== AI BIBLE ASSISTANT ====================

    fun sendAssistantPrompt(prompt: String, category: String = "Tanya Jawab") {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty()) return

        viewModelScope.launch {
            if (!isOnline.value) {
                _assistantState.value = AssistantUiState.Error(
                    "Tidak ada koneksi internet. AI Bible Assistant memerlukan koneksi online, namun Anda tetap dapat membaca & memutar Alkitab offline."
                )
                return@launch
            }

            val book = _selectedBook.value
            val chapter = _selectedChapter.value
            val refLabel = "${book.name} $chapter (${settings.value.translation.uppercase()})"
            val existingHistory = chatMessages.value

            chatDao.insertMessage(
                ChatMessageEntity(
                    role = "user",
                    content = cleanPrompt,
                    contextReference = refLabel,
                    category = category
                )
            )

            _assistantState.value = AssistantUiState.Loading
            try {
                val verses = bibleRepository.getChapterVerses(
                    settings.value.translation,
                    book.abbr,
                    chapter
                )
                val fullReply = geminiService.streamAssistantResponse(
                    userMessage = cleanPrompt,
                    historyEntities = existingHistory,
                    chapterReference = refLabel,
                    chapterVerses = verses,
                    onStreamingText = { partial ->
                        _assistantState.value = AssistantUiState.Streaming(partial)
                    }
                )
                chatDao.insertMessage(
                    ChatMessageEntity(
                        role = "model",
                        content = fullReply,
                        contextReference = refLabel,
                        category = category
                    )
                )
                _assistantState.value = AssistantUiState.Idle
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Assistant timed out", e)
                _assistantState.value = AssistantUiState.Error(
                    "Permintaan AI habis waktu. Silakan coba kirim ulang pertanyaan Anda."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Assistant error", e)
                _assistantState.value = AssistantUiState.Error(
                    e.localizedMessage ?: "Gagal menghubungi Gemini AI melalui Firebase AI Logic."
                )
            }
        }
    }

    fun clearAssistantHistory() {
        viewModelScope.launch {
            chatDao.clearHistory()
            _assistantState.value = AssistantUiState.Idle
            postNotice("Riwayat percakapan AI Bible Assistant dibersihkan.")
        }
    }

    // ==================== SETTINGS ====================

    fun updateTranslation(code: String) {
        viewModelScope.launch {
            preferences.updateTranslation(code)
            refreshDailyVerse(randomize = false)
            loadChapter(_selectedBook.value, _selectedChapter.value, forceRefresh = false)
            postNotice("Terjemahan diubah ke ${BibleCatalog.getTranslation(code).name}")
        }
    }

    fun updateAlkitabGraphQlUrl(url: String) {
        viewModelScope.launch {
            preferences.updateAlkitabGraphQlUrl(url)
            postNotice(
                if (url.isBlank()) "Menggunakan parser langsung Alkitab Mobile SABDA (spesifikasi alkitab-api)."
                else "Endpoint GraphQL alkitab-api diperbarui."
            )
        }
    }

    fun updateAiMode(mode: AiOperationMode) {
        viewModelScope.launch {
            preferences.updateAiMode(mode)
            if (mode == AiOperationMode.LOCAL_AI) refreshLocalTtsDiagnostics()
        }
    }

    fun updateThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { preferences.updateThemeMode(mode) }
    }

    fun updateReaderFontSize(sizeSp: Float) {
        viewModelScope.launch { preferences.updateReaderFontSize(sizeSp) }
    }

    fun clearMusicCache() {
        viewModelScope.launch(Dispatchers.IO) {
            val dir = File(getApplication<Application>().filesDir, "music_scores")
            dir.listFiles()?.forEach { it.delete() }
            postNotice("Cache skor musik latar dibersihkan (akan dibuat ulang otomatis saat diputar).")
        }
    }

    fun clearAllSyncedTextCache() {
        viewModelScope.launch {
            bibleRepository.clearAllSyncedText()
            postNotice("Seluruh cache teks Alkitab lokal dibersihkan.")
        }
    }

    override fun onCleared() {
        audioController.release()
        narrationEngine.release()
        networkMonitor.unregister()
        super.onCleared()
    }

    data class ParsedAudioFile(
        val translation: String,
        val bookAbbr: String,
        val chapter: Int,
        val narratorId: String
    )

    companion object {
        fun parseChapterAudioFileName(fileName: String): ParsedAudioFile? {
            if (!fileName.endsWith(".wav", ignoreCase = true)) return null
            val base = fileName.dropLast(4)
            // Expected format: <translation>_<bookAbbr>_<chapter>_<narratorId>
            val parts = base.split("_")
            if (parts.size < 4) return null
            val translation = parts[0]
            val bookAbbr = parts[1]
            val chapter = parts[2].toIntOrNull() ?: return null
            val narratorId = parts.drop(3).joinToString("_")
            if (translation.isBlank() || bookAbbr.isBlank() || chapter <= 0 || narratorId.isBlank()) return null
            return ParsedAudioFile(translation, bookAbbr, chapter, narratorId)
        }

        fun formatFileSize(bytes: Long): String {
            return when {
                bytes >= 1_048_576L -> String.format("%.2f MB", bytes / 1_048_576.0)
                bytes >= 1024L -> String.format("%.1f KB", bytes / 1024.0)
                else -> "$bytes B"
            }
        }

        fun formatDuration(ms: Long): String {
            val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
            val minutes = totalSeconds / 60L
            val seconds = totalSeconds % 60L
            return String.format("%02d:%02d", minutes, seconds)
        }
    }
}
