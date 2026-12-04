package com.example.audio

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes as AndroidAudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.data.local.BibleVerseEntity
import com.example.data.local.GeneratedAudioEntity
import com.example.data.local.VerseTimestamp
import com.example.domain.BibleBook
import com.example.domain.CinematicMood
import com.example.domain.NarrationStyle
import com.example.domain.NarratorProfile
import com.example.domain.RepeatMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private const val TAG = "CinematicAudioCtrl"
private const val SLEEP_FADE_WINDOW_MS = 5_000L

enum class SleepTimerMode {
    OFF,
    COUNTDOWN,
    END_OF_CHAPTER
}

data class AudioPlayerState(
    val isLoaded: Boolean = false,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isLiveTts: Boolean = false,
    val audioId: String = "",
    val translation: String = "tb",
    val bookAbbr: String = "Mzm",
    val bookName: String = "Mazmur",
    val chapter: Int = 23,
    val narratorName: String = "Daniel — Narator Pria",
    val activeVerseNumber: Int = 1,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val timestamps: List<VerseTimestamp> = emptyList(),
    val mood: CinematicMood = CinematicMood.WORSHIP,
    val narratorVolume: Float = 1.0f,
    val musicVolume: Float = 0.42f,
    val musicMuted: Boolean = false,
    val autoDucking: Boolean = true,
    val isMusicDuckingActive: Boolean = false,
    val playbackSpeed: Float = 1.0f,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val autoAdvanceChapter: Boolean = true,
    val sleepTimerMode: SleepTimerMode = SleepTimerMode.OFF,
    val sleepTimerRemainingMs: Long = 0L,
    val sleepTimerCloseAppOnEnd: Boolean = true,
    val statusMessage: String? = null
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f

    val isSleepTimerActive: Boolean
        get() = sleepTimerMode != SleepTimerMode.OFF
}

private data class PendingChapterLoad(
    val mediaItem: MediaItem,
    val initialPosMs: Long,
    val autoPlay: Boolean
)

private data class LiveTtsSession(
    val book: BibleBook,
    val chapter: Int,
    val translation: String,
    val contentVerses: List<BibleVerseEntity>,
    var narrator: NarratorProfile,
    var style: NarrationStyle,
    var tempo: Float,
    var pitch: Float,
    var interVersePauseMs: Long
)

/**
 * Pure Kotlin helper that computes realistic verse start/end millisecond estimates
 * for live real-time TextToSpeech playback so seek bars, verse chips, and timers
 * respond smoothly without pre-rendering WAV files.
 */
object AudioTimelineEstimator {
    fun estimateChapterTimestamps(
        verses: List<BibleVerseEntity>,
        tempo: Float,
        style: NarrationStyle,
        interVersePauseMs: Long
    ): Pair<List<VerseTimestamp>, Long> {
        val contentVerses = verses.filter { it.type == "content" && it.content.isNotBlank() }
        if (contentVerses.isEmpty()) return emptyList<VerseTimestamp>() to 0L

        val effectiveRate = (tempo * style.rateFactor).coerceIn(0.6f, 1.5f)
        val out = ArrayList<VerseTimestamp>(contentVerses.size)
        var cursorMs = 0L
        for ((index, verse) in contentVerses.withIndex()) {
            val charCount = verse.content.length.coerceAtLeast(12)
            val estSpeechMs = ((charCount * 68f) / effectiveRate).toLong().coerceIn(1_200L, 45_000L)
            val startMs = cursorMs
            val endMs = startMs + estSpeechMs
            out.add(VerseTimestamp(verseNumber = verse.verseNumber, startMs = startMs, endMs = endMs))
            cursorMs = endMs + if (index < contentVerses.lastIndex) interVersePauseMs.coerceIn(200L, 2_500L) else 0L
        }
        return out to cursorMs.coerceAtLeast(1_000L)
    }
}

/**
 * Coordinates 100% offline dual-track cinematic playback:
 * 1. Instant Real-Time Narration Track -> Offline Indonesian `TextToSpeech` verse-by-verse
 *    (zero downloading, <100ms startup, live tempo/pitch/narrator switching, WakeLock + AudioFocus).
 * 2. Embedded Cinematic Background Music Track -> APK-bundled seamless-looping `.ogg` scores
 *    (`asset:///music/score_<mood>.ogg`) played via dedicated `ExoPlayer` with real-time
 *    auto-ducking during spoken verses & natural orchestral bloom during pauses.
 */
class CinematicAudioController(
    private val context: Context,
    private val musicSynthesizer: CinematicMusicSynthesizer,
    private val narrationEngine: IndonesianNarrationEngine,
    private val onChapterEnded: (bookAbbr: String, chapter: Int) -> Unit,
    private val onSavePosition: (bookAbbr: String, chapter: Int, verse: Int, positionMs: Long) -> Unit,
    private val onSleepTimerCompleted: (closeApp: Boolean) -> Unit = {}
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaController: MediaController? = null
    private var musicPlayer: ExoPlayer? = null
    private var tickerJob: Job? = null
    private var liveTtsJob: Job? = null
    private var fadeJob: Job? = null
    private var prepareMusicJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var sleepTimerDeadlineElapsedMs: Long = 0L
    private var currentMusicGain = 0f
    private var loadedMood: CinematicMood? = null
    private var preparingMood: CinematicMood? = null
    private var pendingMusicAutoStart = false
    private var pendingChapterLoad: PendingChapterLoad? = null
    private var liveSession: LiveTtsSession? = null

    private var wakeLock: PowerManager.WakeLock? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var activeVerseStartElapsedMs: Long = 0L
    private var activeVerseDurationEstMs: Long = 3_000L

    private val _state = MutableStateFlow(AudioPlayerState())
    val state: StateFlow<AudioPlayerState> = _state.asStateFlow()

    private val audioFocusListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                if (_state.value.isPlaying) {
                    pause()
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                musicPlayer?.volume = (currentMusicGain * 0.35f).coerceIn(0f, 1f)
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                updateMusicGainSmooth()
            }
        }
    }

    private val musicPlayerListener = object : Player.Listener {
        override fun onPlayerError(error: PlaybackException) {
            Log.e(TAG, "Background music playback error: ${error.errorCodeName}", error)
            val failingMood = loadedMood ?: _state.value.mood
            loadedMood = null
            preparingMood = null
            pendingMusicAutoStart = false
            currentMusicGain = 0f
            fadeJob?.cancel()
            musicSynthesizer.invalidateScoreFile(failingMood)
            runCatching {
                musicPlayer?.stop()
                musicPlayer?.clearMediaItems()
            }
            val currentMood = _state.value.mood
            if (currentMood != CinematicMood.NONE && !_state.value.musicMuted && _state.value.isPlaying) {
                prepareMusicTrack(currentMood, startImmediately = true)
            }
        }
    }

    private val narrationListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (_state.value.isLiveTts) return
            _state.value = _state.value.copy(isPlaying = isPlaying)
            if (isPlaying) {
                startOrResumeMusicWithFadeIn()
            } else {
                fadeOutAndPauseMusic()
                val s = _state.value
                if (s.isLoaded) {
                    onSavePosition(s.bookAbbr, s.chapter, s.activeVerseNumber, s.positionMs)
                }
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (_state.value.isLiveTts) return
            _state.value = _state.value.copy(isBuffering = playbackState == Player.STATE_BUFFERING)
            if (playbackState == Player.STATE_ENDED) {
                val s = _state.value
                if (s.sleepTimerMode == SleepTimerMode.END_OF_CHAPTER) {
                    completeSleepTimerNow()
                    return
                }
                when (s.repeatMode) {
                    RepeatMode.CHAPTER -> {
                        mediaController?.seekTo(0L)
                        mediaController?.play()
                    }
                    RepeatMode.OFF, RepeatMode.VERSE -> {
                        fadeOutAndPauseMusic()
                        if (s.autoAdvanceChapter) {
                            onChapterEnded(s.bookAbbr, s.chapter)
                        }
                    }
                }
            }
        }
    }

    init {
        connectMediaSession()
        initMusicPlayer()
    }

    private fun connectMediaSession() {
        val sessionToken = SessionToken(context, ComponentName(context, BiblePlaybackService::class.java))
        val future = MediaController.Builder(context, sessionToken).buildAsync()
        future.addListener(
            {
                runCatching {
                    val controller = future.get()
                    mediaController = controller
                    controller.addListener(narrationListener)
                    applyNarrationSettings(controller)
                    startPositionTicker()
                    pendingChapterLoad?.let { pending ->
                        pendingChapterLoad = null
                        applyChapterToController(controller, pending)
                    }
                }.onFailure { e ->
                    Log.e(TAG, "Failed to bind MediaController to BiblePlaybackService", e)
                }
            },
            context.mainExecutor
        )
    }

    private fun initMusicPlayer() {
        runCatching {
            val musicAttrs = AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build()

            // handleAudioFocus = false so narration owns audio focus exclusively
            musicPlayer = ExoPlayer.Builder(context)
                .setAudioAttributes(musicAttrs, false)
                .setWakeMode(C.WAKE_MODE_LOCAL)
                .build().apply {
                    repeatMode = Player.REPEAT_MODE_ONE
                    volume = 0f
                    addListener(musicPlayerListener)
                }
        }.onFailure { e ->
            Log.e(TAG, "Failed to initialize background music ExoPlayer", e)
        }
    }

    private fun applyNarrationSettings(controller: MediaController) {
        val s = _state.value
        controller.volume = s.narratorVolume.coerceIn(0f, 1f)
        controller.playbackParameters = PlaybackParameters(s.playbackSpeed.coerceIn(0.6f, 1.8f))
    }

    private fun applyChapterToController(controller: MediaController, payload: PendingChapterLoad) {
        applyNarrationSettings(controller)
        controller.setMediaItem(payload.mediaItem)
        controller.prepare()
        if (payload.initialPosMs > 0L) {
            controller.seekTo(payload.initialPosMs)
        }
        if (payload.autoPlay) {
            controller.play()
        }
    }

    // ==================== INSTANT REAL-TIME OFFLINE TTS PLAYBACK ====================

    fun playLiveChapter(
        book: BibleBook,
        chapter: Int,
        translation: String,
        verses: List<BibleVerseEntity>,
        narrator: NarratorProfile,
        style: NarrationStyle,
        tempo: Float,
        pitch: Float,
        interVersePauseMs: Long,
        mood: CinematicMood,
        startVerse: Int = 1,
        autoPlay: Boolean = true
    ) {
        val contentVerses = verses.filter { it.type == "content" && it.content.isNotBlank() }
        if (contentVerses.isEmpty()) {
            _state.value = _state.value.copy(
                statusMessage = "Teks ${book.name} Pasal $chapter tidak ditemukan di SQLite lokal."
            )
            return
        }

        // Stop any previous playback cleanly
        liveTtsJob?.cancel()
        liveTtsJob = null
        narrationEngine.stopSpeaking()
        runCatching {
            mediaController?.pause()
            mediaController?.stop()
        }

        val effectiveTempo = (tempo * _state.value.playbackSpeed).coerceIn(0.65f, 1.45f)
        val (timestamps, totalEstMs) = AudioTimelineEstimator.estimateChapterTimestamps(
            verses = contentVerses,
            tempo = effectiveTempo,
            style = style,
            interVersePauseMs = interVersePauseMs
        )
        val clampedStartVerse = contentVerses.firstOrNull { it.verseNumber >= startVerse }?.verseNumber
            ?: contentVerses.first().verseNumber
        val initialPosMs = timestamps.firstOrNull { it.verseNumber == clampedStartVerse }?.startMs ?: 0L

        liveSession = LiveTtsSession(
            book = book,
            chapter = chapter,
            translation = translation,
            contentVerses = contentVerses,
            narrator = narrator,
            style = style,
            tempo = tempo,
            pitch = pitch,
            interVersePauseMs = interVersePauseMs
        )

        _state.value = _state.value.copy(
            isLoaded = true,
            isPlaying = autoPlay,
            isBuffering = false,
            isLiveTts = true,
            audioId = "live:$translation:${book.abbr}:$chapter:${narrator.id}",
            translation = translation,
            bookAbbr = book.abbr,
            bookName = book.name,
            chapter = chapter,
            narratorName = narrator.displayName,
            activeVerseNumber = clampedStartVerse,
            positionMs = initialPosMs,
            durationMs = totalEstMs,
            timestamps = timestamps,
            mood = mood,
            statusMessage = null
        )

        prepareMusicTrack(mood, startImmediately = autoPlay)
        startPositionTicker()

        if (autoPlay) {
            startLiveTtsLoop(fromVerseNumber = clampedStartVerse)
        }
    }

    fun updateLiveVoiceConfig(
        narrator: NarratorProfile,
        style: NarrationStyle,
        tempo: Float,
        pitch: Float,
        interVersePauseMs: Long
    ) {
        val session = liveSession ?: return
        val wasPlaying = _state.value.isPlaying && _state.value.isLiveTts
        val currentVerse = _state.value.activeVerseNumber
        session.narrator = narrator
        session.style = style
        session.tempo = tempo
        session.pitch = pitch
        session.interVersePauseMs = interVersePauseMs

        val effectiveTempo = (tempo * _state.value.playbackSpeed).coerceIn(0.65f, 1.45f)
        val (timestamps, totalEstMs) = AudioTimelineEstimator.estimateChapterTimestamps(
            verses = session.contentVerses,
            tempo = effectiveTempo,
            style = style,
            interVersePauseMs = interVersePauseMs
        )
        val currentPos = timestamps.firstOrNull { it.verseNumber == currentVerse }?.startMs ?: _state.value.positionMs

        _state.value = _state.value.copy(
            narratorName = narrator.displayName,
            timestamps = timestamps,
            durationMs = totalEstMs,
            positionMs = currentPos
        )

        if (wasPlaying) {
            startLiveTtsLoop(fromVerseNumber = currentVerse)
        }
    }

    private fun startLiveTtsLoop(fromVerseNumber: Int) {
        val session = liveSession ?: return
        liveTtsJob?.cancel()
        narrationEngine.stopSpeaking()

        _state.value = _state.value.copy(isPlaying = true, statusMessage = null)
        startOrResumeMusicWithFadeIn()

        liveTtsJob = scope.launch {
            acquireAudioFocus()
            acquireWakeLock()
            try {
                var idx = session.contentVerses.indexOfFirst { it.verseNumber >= fromVerseNumber }
                    .let { if (it >= 0) it else 0 }

                while (isActive && idx < session.contentVerses.size) {
                    val verse = session.contentVerses[idx]
                    val ts = _state.value.timestamps.firstOrNull { it.verseNumber == verse.verseNumber }
                    activeVerseStartElapsedMs = SystemClock.elapsedRealtime()
                    activeVerseDurationEstMs = ((ts?.endMs ?: 3_000L) - (ts?.startMs ?: 0L)).coerceAtLeast(1_200L)

                    _state.value = _state.value.copy(
                        activeVerseNumber = verse.verseNumber,
                        positionMs = ts?.startMs ?: _state.value.positionMs,
                        isMusicDuckingActive = true
                    )
                    updateMusicGainSmooth()

                    val effectiveTempo = (session.tempo * _state.value.playbackSpeed).coerceIn(0.65f, 1.45f)
                    val speakResult = narrationEngine.speakVerseAndAwait(
                        text = verse.content,
                        narrator = session.narrator,
                        style = session.style,
                        tempo = effectiveTempo,
                        pitch = session.pitch,
                        volume = _state.value.narratorVolume
                    )

                    if (!isActive) break

                    if (speakResult.isFailure) {
                        val err = speakResult.exceptionOrNull()
                        if (err is CancellationException) throw err
                        _state.value = _state.value.copy(
                            isPlaying = false,
                            isMusicDuckingActive = false,
                            statusMessage = err?.localizedMessage
                                ?: "Mesin suara TTS tidak siap di perangkat ini."
                        )
                        fadeOutAndPauseMusic()
                        break
                    }

                    // Natural breath pause where background orchestra gently swells
                    _state.value = _state.value.copy(
                        positionMs = ts?.endMs ?: _state.value.positionMs,
                        isMusicDuckingActive = false
                    )
                    updateMusicGainSmooth()

                    val scaledPause = (session.interVersePauseMs / _state.value.playbackSpeed.coerceIn(0.65f, 1.5f))
                        .toLong().coerceIn(220L, 2_500L)
                    delay(scaledPause)

                    when (_state.value.repeatMode) {
                        RepeatMode.VERSE -> {
                            // Stay on current idx to repeat the verse cleanly
                        }
                        RepeatMode.CHAPTER, RepeatMode.OFF -> {
                            idx++
                        }
                    }

                    if (idx >= session.contentVerses.size) {
                        val s = _state.value
                        if (s.sleepTimerMode == SleepTimerMode.END_OF_CHAPTER) {
                            completeSleepTimerNow()
                            break
                        } else if (s.repeatMode == RepeatMode.CHAPTER) {
                            idx = 0
                        } else {
                            _state.value = _state.value.copy(
                                isPlaying = false,
                                isMusicDuckingActive = false,
                                positionMs = s.durationMs
                            )
                            fadeOutAndPauseMusic()
                            if (s.autoAdvanceChapter) {
                                onChapterEnded(s.bookAbbr, s.chapter)
                            }
                            break
                        }
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } finally {
                _state.value = _state.value.copy(isMusicDuckingActive = false)
                releaseWakeLock()
                abandonAudioFocus()
            }
        }
    }

    // ==================== LEGACY FILE PLAYBACK (IF EVER INVOKED) ====================

    fun loadAndPlayChapter(
        audio: GeneratedAudioEntity,
        mood: CinematicMood,
        startVerse: Int = 1,
        autoPlay: Boolean = true
    ) {
        val file = File(audio.filePath)
        if (!file.exists()) {
            _state.value = _state.value.copy(
                statusMessage = "Berkas audio tidak ditemukan."
            )
            return
        }

        liveTtsJob?.cancel()
        liveTtsJob = null
        liveSession = null
        narrationEngine.stopSpeaking()

        val timestamps = WavAudioMerger.timestampsFromJson(audio.verseTimestampsJson)
        val initialPosMs = timestamps.firstOrNull { it.verseNumber == startVerse }?.startMs ?: 0L

        _state.value = _state.value.copy(
            isLoaded = true,
            isLiveTts = false,
            audioId = audio.id,
            translation = audio.translation,
            bookAbbr = audio.bookAbbr,
            bookName = audio.bookName,
            chapter = audio.chapter,
            narratorName = audio.narratorName,
            activeVerseNumber = startVerse,
            positionMs = initialPosMs,
            durationMs = audio.durationMs,
            timestamps = timestamps,
            mood = mood,
            statusMessage = null
        )

        val mediaItem = MediaItem.Builder()
            .setUri(Uri.fromFile(file))
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle("${audio.bookName} Pasal ${audio.chapter}")
                    .setArtist("${audio.narratorName} • ${audio.translation.uppercase()}")
                    .setAlbumTitle("Gendev Audio Bible — Cinematic Edition")
                    .build()
            )
            .build()

        val payload = PendingChapterLoad(mediaItem, initialPosMs, autoPlay)
        val controller = mediaController
        if (controller != null) {
            pendingChapterLoad = null
            applyChapterToController(controller, payload)
        } else {
            pendingChapterLoad = payload
        }

        prepareMusicTrack(mood, startImmediately = autoPlay)
    }

    // ==================== PLAYBACK CONTROLS ====================

    fun togglePlayPause() {
        val s = _state.value
        if (!s.isLoaded) return

        if (s.isLiveTts && liveSession != null) {
            if (s.isPlaying) {
                pause()
            } else {
                startLiveTtsLoop(fromVerseNumber = s.activeVerseNumber)
            }
            return
        }

        val controller = mediaController ?: return
        if (controller.isPlaying) {
            controller.pause()
        } else {
            if (controller.playbackState == Player.STATE_ENDED) {
                controller.seekTo(0L)
            }
            controller.play()
        }
    }

    fun pause() {
        val s = _state.value
        if (s.isLiveTts) {
            liveTtsJob?.cancel()
            liveTtsJob = null
            narrationEngine.stopSpeaking()
            _state.value = _state.value.copy(
                isPlaying = false,
                isMusicDuckingActive = false
            )
            fadeOutAndPauseMusic()
            if (s.isLoaded) {
                onSavePosition(s.bookAbbr, s.chapter, s.activeVerseNumber, s.positionMs)
            }
            return
        }
        mediaController?.pause()
    }

    fun seekTo(positionMs: Long) {
        val s = _state.value
        val clamped = positionMs.coerceIn(0L, s.durationMs.coerceAtLeast(1L))
        if (s.isLiveTts && liveSession != null) {
            val targetVerse = s.timestamps.lastOrNull { clamped >= it.startMs }?.verseNumber
                ?: s.timestamps.firstOrNull()?.verseNumber
                ?: 1
            seekToVerse(targetVerse)
            return
        }
        mediaController?.seekTo(clamped)
        updateActiveVerseForPosition(clamped)
    }

    fun seekToVerse(verseNumber: Int) {
        val s = _state.value
        val ts = s.timestamps.firstOrNull { it.verseNumber == verseNumber }
        if (s.isLiveTts && liveSession != null) {
            val targetPos = ts?.startMs ?: 0L
            _state.value = s.copy(
                activeVerseNumber = verseNumber,
                positionMs = targetPos
            )
            if (s.isPlaying) {
                startLiveTtsLoop(fromVerseNumber = verseNumber)
            }
            return
        }
        if (ts != null) {
            seekTo(ts.startMs)
        }
    }

    fun nextVerse() {
        val list = _state.value.timestamps
        if (list.isEmpty()) return
        val current = _state.value.activeVerseNumber
        val next = list.firstOrNull { it.verseNumber > current }
        if (next != null) {
            seekToVerse(next.verseNumber)
        }
    }

    fun previousVerse() {
        val list = _state.value.timestamps
        if (list.isEmpty()) return
        val current = _state.value.activeVerseNumber
        val prev = list.lastOrNull { it.verseNumber < current } ?: list.first()
        seekToVerse(prev.verseNumber)
    }

    fun setNarratorVolume(volume: Float) {
        val v = volume.coerceIn(0f, 1f)
        _state.value = _state.value.copy(narratorVolume = v)
        mediaController?.volume = v
    }

    fun setMusicVolume(volume: Float) {
        val v = volume.coerceIn(0f, 1f)
        _state.value = _state.value.copy(musicVolume = v)
        updateMusicGainSmooth()
    }

    fun setMusicMuted(muted: Boolean) {
        _state.value = _state.value.copy(musicMuted = muted)
        if (muted) {
            pendingMusicAutoStart = false
            fadeOutAndPauseMusic()
        } else if (_state.value.isPlaying) {
            startOrResumeMusicWithFadeIn()
        }
    }

    fun setAutoDucking(enabled: Boolean) {
        _state.value = _state.value.copy(autoDucking = enabled)
        updateMusicGainSmooth()
    }

    fun setMood(mood: CinematicMood) {
        _state.value = _state.value.copy(mood = mood)
        prepareMusicTrack(mood, startImmediately = _state.value.isPlaying)
    }

    fun setPlaybackSpeed(speed: Float) {
        val s = speed.coerceIn(0.65f, 1.50f)
        _state.value = _state.value.copy(playbackSpeed = s)
        mediaController?.playbackParameters = PlaybackParameters(s)

        val session = liveSession
        if (_state.value.isLiveTts && session != null) {
            val effectiveTempo = (session.tempo * s).coerceIn(0.65f, 1.45f)
            val (timestamps, totalEstMs) = AudioTimelineEstimator.estimateChapterTimestamps(
                verses = session.contentVerses,
                tempo = effectiveTempo,
                style = session.style,
                interVersePauseMs = session.interVersePauseMs
            )
            val curVerse = _state.value.activeVerseNumber
            val curPos = timestamps.firstOrNull { it.verseNumber == curVerse }?.startMs ?: _state.value.positionMs
            _state.value = _state.value.copy(
                timestamps = timestamps,
                durationMs = totalEstMs,
                positionMs = curPos
            )
            if (_state.value.isPlaying) {
                startLiveTtsLoop(fromVerseNumber = curVerse)
            }
        }
    }

    fun setRepeatMode(mode: RepeatMode) {
        _state.value = _state.value.copy(repeatMode = mode)
    }

    fun setAutoAdvanceChapter(enabled: Boolean) {
        _state.value = _state.value.copy(autoAdvanceChapter = enabled)
    }

    // ==================== BACKGROUND SLEEP TIMER ====================

    fun setSleepTimerMinutes(minutes: Int) {
        if (minutes <= 0) {
            cancelSleepTimer()
            return
        }
        val durationMs = minutes * 60_000L
        sleepTimerDeadlineElapsedMs = SystemClock.elapsedRealtime() + durationMs
        _state.value = _state.value.copy(
            sleepTimerMode = SleepTimerMode.COUNTDOWN,
            sleepTimerRemainingMs = durationMs
        )
        startSleepTimerCountdownLoop()
    }

    fun setSleepTimerEndOfChapter() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        sleepTimerDeadlineElapsedMs = 0L
        restoreNarratorVolumeIfNeeded()
        _state.value = _state.value.copy(
            sleepTimerMode = SleepTimerMode.END_OF_CHAPTER,
            sleepTimerRemainingMs = 0L
        )
    }

    fun extendSleepTimerMinutes(extraMinutes: Int = 5) {
        val extraMs = extraMinutes.coerceAtLeast(1) * 60_000L
        val now = SystemClock.elapsedRealtime()
        if (_state.value.sleepTimerMode == SleepTimerMode.COUNTDOWN && sleepTimerDeadlineElapsedMs > now) {
            sleepTimerDeadlineElapsedMs += extraMs
            val remaining = (sleepTimerDeadlineElapsedMs - now).coerceAtLeast(0L)
            restoreNarratorVolumeIfNeeded()
            _state.value = _state.value.copy(sleepTimerRemainingMs = remaining)
        } else {
            setSleepTimerMinutes(extraMinutes)
        }
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        sleepTimerDeadlineElapsedMs = 0L
        restoreNarratorVolumeIfNeeded()
        _state.value = _state.value.copy(
            sleepTimerMode = SleepTimerMode.OFF,
            sleepTimerRemainingMs = 0L
        )
        updateMusicGainSmooth()
    }

    fun setSleepTimerCloseAppOnEnd(enabled: Boolean) {
        _state.value = _state.value.copy(sleepTimerCloseAppOnEnd = enabled)
    }

    private fun restoreNarratorVolumeIfNeeded() {
        mediaController?.volume = _state.value.narratorVolume.coerceIn(0f, 1f)
    }

    private fun startSleepTimerCountdownLoop() {
        sleepTimerJob?.cancel()
        sleepTimerJob = scope.launch {
            while (isActive && _state.value.sleepTimerMode == SleepTimerMode.COUNTDOWN) {
                val remaining = (sleepTimerDeadlineElapsedMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                _state.value = _state.value.copy(sleepTimerRemainingMs = remaining)

                // Smooth 5-second cinematic fade-out of music & narration before stopping
                if (remaining in 1L..SLEEP_FADE_WINDOW_MS) {
                    val fadeScale = (remaining.toFloat() / SLEEP_FADE_WINDOW_MS).coerceIn(0f, 1f)
                    mediaController?.volume = (_state.value.narratorVolume * fadeScale).coerceIn(0f, 1f)
                    val fadedMusic = (computeTargetMusicGain() * fadeScale).coerceIn(0f, 1f)
                    currentMusicGain = fadedMusic
                    musicPlayer?.volume = fadedMusic
                }

                if (remaining <= 0L) {
                    completeSleepTimerNow()
                    break
                }
                delay(500L)
            }
        }
    }

    private fun completeSleepTimerNow() {
        val current = _state.value
        val shouldCloseApp = current.sleepTimerCloseAppOnEnd

        sleepTimerJob?.cancel()
        sleepTimerJob = null
        sleepTimerDeadlineElapsedMs = 0L

        if (current.isLoaded) {
            onSavePosition(current.bookAbbr, current.chapter, current.activeVerseNumber, current.positionMs)
        }

        // Stop live TTS + file playback + music cleanly
        liveTtsJob?.cancel()
        liveTtsJob = null
        narrationEngine.stopSpeaking()
        releaseWakeLock()
        abandonAudioFocus()

        fadeJob?.cancel()
        pendingMusicAutoStart = false
        musicPlayer?.apply {
            volume = 0f
            pause()
        }
        currentMusicGain = 0f

        mediaController?.apply {
            pause()
            stop()
            volume = current.narratorVolume.coerceIn(0f, 1f)
        }

        runCatching {
            context.stopService(Intent(context, BiblePlaybackService::class.java))
        }

        _state.value = _state.value.copy(
            isPlaying = false,
            isMusicDuckingActive = false,
            sleepTimerMode = SleepTimerMode.OFF,
            sleepTimerRemainingMs = 0L,
            statusMessage = "Timer tidur selesai. Pemutaran audio dihentikan."
        )

        onSleepTimerCompleted(shouldCloseApp)
    }

    // ==================== EMBEDDED BACKGROUND MUSIC LOADER ====================

    private fun hasEmbeddedMusicAsset(mood: CinematicMood): Boolean {
        if (mood == CinematicMood.NONE) return false
        return runCatching {
            context.assets.open("music/score_${mood.id}.ogg").use { true }
        }.getOrDefault(false)
    }

    private fun prepareMusicTrack(mood: CinematicMood, startImmediately: Boolean) {
        if (mood == CinematicMood.NONE) {
            prepareMusicJob?.cancel()
            preparingMood = null
            pendingMusicAutoStart = false
            loadedMood = mood
            fadeOutAndPauseMusic()
            return
        }

        if (loadedMood == mood && (musicPlayer?.mediaItemCount ?: 0) > 0) {
            if (startImmediately && !_state.value.musicMuted) {
                startOrResumeMusicWithFadeIn()
            }
            return
        }

        if (preparingMood == mood && prepareMusicJob?.isActive == true) {
            if (startImmediately) pendingMusicAutoStart = true
            return
        }

        prepareMusicJob?.cancel()
        preparingMood = mood
        pendingMusicAutoStart = startImmediately

        prepareMusicJob = scope.launch {
            try {
                if (musicPlayer?.isPlaying == true) {
                    fadeJob?.cancel()
                    rampMusicVolume(0f, durationMs = 280L)
                    musicPlayer?.pause()
                }

                // Prefer pre-rendered embedded `.ogg` inside APK assets (instant, <20ms, zero storage writes)
                val mediaUri: Uri? = if (hasEmbeddedMusicAsset(mood)) {
                    Uri.parse("asset:///music/score_${mood.id}.ogg")
                } else {
                    val wavFile = withContext(Dispatchers.Default) {
                        runCatching { musicSynthesizer.getOrCreateScoreFile(mood) }.getOrNull()
                    }
                    if (wavFile != null && wavFile.exists() && wavFile.length() > 44L) {
                        Uri.fromFile(wavFile)
                    } else null
                }

                if (!isActive || _state.value.mood != mood) return@launch

                if (mediaUri != null) {
                    musicPlayer?.apply {
                        stop()
                        setMediaItem(MediaItem.fromUri(mediaUri))
                        prepare()
                    }
                    loadedMood = mood
                    preparingMood = null
                    val shouldStart = (pendingMusicAutoStart || _state.value.isPlaying) &&
                        !_state.value.musicMuted
                    if (shouldStart) {
                        startOrResumeMusicWithFadeIn()
                    }
                } else {
                    loadedMood = null
                    preparingMood = null
                    _state.value = _state.value.copy(
                        statusMessage = "Musik latar tidak tersedia untuk tema ${mood.title}."
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                Log.e(TAG, "Unexpected error in prepareMusicTrack", t)
                loadedMood = null
                preparingMood = null
            }
        }
    }

    private fun startOrResumeMusicWithFadeIn() {
        val s = _state.value
        if (s.musicMuted || s.mood == CinematicMood.NONE) return
        val mp = musicPlayer ?: return

        if (loadedMood != s.mood || mp.mediaItemCount == 0) {
            if (preparingMood == s.mood && prepareMusicJob?.isActive == true) {
                pendingMusicAutoStart = true
            } else {
                prepareMusicTrack(s.mood, startImmediately = true)
            }
            return
        }

        if (mp.playbackState == Player.STATE_IDLE) {
            mp.prepare()
        }
        if (!mp.isPlaying) {
            mp.volume = 0f
            currentMusicGain = 0f
            mp.play()
        }
        fadeJob?.cancel()
        fadeJob = scope.launch {
            rampMusicVolume(computeTargetMusicGain(), durationMs = 900L)
        }
    }

    private fun fadeOutAndPauseMusic() {
        pendingMusicAutoStart = false
        val mp = musicPlayer ?: return
        fadeJob?.cancel()
        fadeJob = scope.launch {
            rampMusicVolume(0f, durationMs = 600L)
            mp.pause()
        }
    }

    private fun updateMusicGainSmooth() {
        val s = _state.value
        if (s.musicMuted || s.mood == CinematicMood.NONE || !s.isPlaying) return
        fadeJob?.cancel()
        fadeJob = scope.launch {
            rampMusicVolume(computeTargetMusicGain(), durationMs = 400L)
        }
    }

    private fun computeTargetMusicGain(): Float {
        val s = _state.value
        if (s.musicMuted || s.mood == CinematicMood.NONE) return 0f
        val duckFactor = if (s.autoDucking && s.isMusicDuckingActive) 0.28f else 0.90f
        return (s.musicVolume * duckFactor).coerceIn(0f, 1f)
    }

    private suspend fun rampMusicVolume(target: Float, durationMs: Long) {
        val mp = musicPlayer ?: return
        val start = currentMusicGain
        val steps = (durationMs / 40L).toInt().coerceAtLeast(1)
        for (i in 1..steps) {
            val frac = i.toFloat() / steps
            val vol = start + (target - start) * frac
            currentMusicGain = vol
            mp.volume = vol.coerceIn(0f, 1f)
            delay(40L)
        }
        currentMusicGain = target
        mp.volume = target.coerceIn(0f, 1f)
    }

    private fun startPositionTicker() {
        if (tickerJob?.isActive == true) return
        tickerJob = scope.launch {
            var saveCounter = 0
            while (isActive) {
                val s = _state.value
                if (s.isLoaded && s.isPlaying) {
                    if (s.isLiveTts) {
                        val activeTs = s.timestamps.firstOrNull { it.verseNumber == s.activeVerseNumber }
                        if (activeTs != null) {
                            val elapsedInVerse = (SystemClock.elapsedRealtime() - activeVerseStartElapsedMs)
                                .coerceIn(0L, activeVerseDurationEstMs)
                            val estPos = (activeTs.startMs + elapsedInVerse).coerceAtMost(activeTs.endMs)
                            if (estPos != s.positionMs) {
                                _state.value = _state.value.copy(positionMs = estPos)
                            }
                        }
                        saveCounter++
                        if (saveCounter >= 20) {
                            saveCounter = 0
                            onSavePosition(s.bookAbbr, s.chapter, s.activeVerseNumber, _state.value.positionMs)
                        }
                    } else {
                        val controller = mediaController
                        if (controller != null) {
                            val pos = controller.currentPosition.coerceAtLeast(0L)
                            val dur = controller.duration.takeIf { it > 0L } ?: s.durationMs

                            if (s.repeatMode == RepeatMode.VERSE) {
                                val activeTs = s.timestamps.firstOrNull { it.verseNumber == s.activeVerseNumber }
                                if (activeTs != null && pos >= activeTs.endMs) {
                                    controller.seekTo(activeTs.startMs)
                                    delay(150L)
                                    continue
                                }
                            }

                            updateActiveVerseForPosition(pos, dur)

                            val isSpeakingNow = s.timestamps.any { pos in it.startMs..it.endMs }
                            if (isSpeakingNow != _state.value.isMusicDuckingActive) {
                                _state.value = _state.value.copy(isMusicDuckingActive = isSpeakingNow)
                                updateMusicGainSmooth()
                            }

                            saveCounter++
                            if (saveCounter >= 20) {
                                saveCounter = 0
                                onSavePosition(s.bookAbbr, s.chapter, _state.value.activeVerseNumber, pos)
                            }
                        }
                    }
                }
                delay(150L)
            }
        }
    }

    private fun updateActiveVerseForPosition(posMs: Long, durationOverride: Long? = null) {
        val s = _state.value
        val activeTs = s.timestamps.lastOrNull { posMs >= it.startMs }
            ?: s.timestamps.firstOrNull()
        val verseNum = activeTs?.verseNumber ?: s.activeVerseNumber
        _state.value = s.copy(
            positionMs = posMs,
            durationMs = durationOverride ?: s.durationMs,
            activeVerseNumber = verseNum
        )
    }

    private fun acquireAudioFocus() {
        runCatching {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(
                        AndroidAudioAttributes.Builder()
                            .setUsage(AndroidAudioAttributes.USAGE_MEDIA)
                            .setContentType(AndroidAudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .setAcceptsDelayedFocusGain(true)
                    .setOnAudioFocusChangeListener(audioFocusListener)
                    .build()
                audioFocusRequest = req
                am.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(
                    audioFocusListener,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN
                )
            }
        }
    }

    private fun abandonAudioFocus() {
        runCatching {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let { am.abandonAudioFocusRequest(it) }
                audioFocusRequest = null
            } else {
                @Suppress("DEPRECATION")
                am.abandonAudioFocus(audioFocusListener)
            }
        }
    }

    private fun acquireWakeLock() {
        runCatching {
            if (wakeLock == null) {
                val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
                wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "GendevAudioBible::LiveTtsWakeLock")
            }
            if (wakeLock?.isHeld == false) {
                wakeLock?.acquire(90 * 60 * 1000L)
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

    fun release() {
        sleepTimerJob?.cancel()
        liveTtsJob?.cancel()
        prepareMusicJob?.cancel()
        tickerJob?.cancel()
        fadeJob?.cancel()
        narrationEngine.stopSpeaking()
        releaseWakeLock()
        abandonAudioFocus()
        mediaController?.removeListener(narrationListener)
        mediaController?.release()
        mediaController = null
        musicPlayer?.removeListener(musicPlayerListener)
        musicPlayer?.release()
        musicPlayer = null
    }
}
