package com.example.audio

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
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
import com.example.data.local.GeneratedAudioEntity
import com.example.data.local.VerseTimestamp
import com.example.domain.CinematicMood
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

/**
 * Coordinates dual-track cinematic playback:
 * 1. Primary Narration Track -> Media3 `MediaController` connected to `BiblePlaybackService`
 *    (full background, lock-screen, notification, Bluetooth/headset support).
 * 2. Background Cinematic Score Track -> Dedicated seamless-looping `ExoPlayer` with:
 *    - Serialized `prepareMusicJob` (prevents parallel file-write races)
 *    - PlaybackException auto-recovery & cache invalidation
 *    - Independent volume sliders, real-time auto-ducking & smooth fades
 */
class CinematicAudioController(
    private val context: Context,
    private val musicSynthesizer: CinematicMusicSynthesizer,
    private val onChapterEnded: (bookAbbr: String, chapter: Int) -> Unit,
    private val onSavePosition: (bookAbbr: String, chapter: Int, verse: Int, positionMs: Long) -> Unit,
    private val onSleepTimerCompleted: (closeApp: Boolean) -> Unit = {}
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaController: MediaController? = null
    private var musicPlayer: ExoPlayer? = null
    private var tickerJob: Job? = null
    private var fadeJob: Job? = null
    private var prepareMusicJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var sleepTimerDeadlineElapsedMs: Long = 0L
    private var currentMusicGain = 0f
    private var loadedMood: CinematicMood? = null
    private var preparingMood: CinematicMood? = null
    private var pendingMusicAutoStart = false
    private var pendingChapterLoad: PendingChapterLoad? = null

    private val _state = MutableStateFlow(AudioPlayerState())
    val state: StateFlow<AudioPlayerState> = _state.asStateFlow()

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
            _state.value = _state.value.copy(
                statusMessage = "Musik latar sedang disiapkan ulang otomatis..."
            )
            val currentMood = _state.value.mood
            if (currentMood != CinematicMood.NONE && !_state.value.musicMuted && _state.value.isPlaying) {
                prepareMusicTrack(currentMood, startImmediately = true)
            }
        }
    }

    private val narrationListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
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

            // handleAudioFocus = false so narration MediaSession owns audio focus exclusively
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

    fun loadAndPlayChapter(
        audio: GeneratedAudioEntity,
        mood: CinematicMood,
        startVerse: Int = 1,
        autoPlay: Boolean = true
    ) {
        val file = File(audio.filePath)
        if (!file.exists()) {
            _state.value = _state.value.copy(
                statusMessage = "Berkas audio offline tidak ditemukan. Silakan buat ulang di AI Audio Studio."
            )
            return
        }

        val timestamps = WavAudioMerger.timestampsFromJson(audio.verseTimestampsJson)
        val initialPosMs = timestamps.firstOrNull { it.verseNumber == startVerse }?.startMs ?: 0L

        _state.value = _state.value.copy(
            isLoaded = true,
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

    fun togglePlayPause() {
        val controller = mediaController ?: return
        if (!_state.value.isLoaded) return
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
        mediaController?.pause()
    }

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceIn(0L, _state.value.durationMs.coerceAtLeast(1L))
        mediaController?.seekTo(clamped)
        updateActiveVerseForPosition(clamped)
    }

    fun seekToVerse(verseNumber: Int) {
        val ts = _state.value.timestamps.firstOrNull { it.verseNumber == verseNumber } ?: return
        seekTo(ts.startMs)
    }

    fun nextVerse() {
        val list = _state.value.timestamps
        if (list.isEmpty()) return
        val current = _state.value.activeVerseNumber
        val next = list.firstOrNull { it.verseNumber > current }
        if (next != null) {
            seekTo(next.startMs)
        }
    }

    fun previousVerse() {
        val list = _state.value.timestamps
        if (list.isEmpty()) return
        val current = _state.value.activeVerseNumber
        val prev = list.lastOrNull { it.verseNumber < current } ?: list.first()
        seekTo(prev.startMs)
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
        val s = speed.coerceIn(0.6f, 1.8f)
        _state.value = _state.value.copy(playbackSpeed = s)
        mediaController?.playbackParameters = PlaybackParameters(s)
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

                // Smooth 5-second cinematic fade-out of narration + music before stopping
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

        // Stop playback & foreground service notification cleanly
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
            sleepTimerMode = SleepTimerMode.OFF,
            sleepTimerRemainingMs = 0L,
            statusMessage = "Timer tidur selesai. Pemutaran latar belakang dihentikan."
        )

        onSleepTimerCompleted(shouldCloseApp)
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

        if (loadedMood == mood && musicPlayer?.mediaItemCount ?: 0 > 0) {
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
                // Smooth transition out of previous mood
                if (musicPlayer?.isPlaying == true) {
                    fadeJob?.cancel()
                    rampMusicVolume(0f, durationMs = 350L)
                    musicPlayer?.pause()
                }

                val wavResult = withContext(Dispatchers.Default) {
                    runCatching { musicSynthesizer.getOrCreateScoreFile(mood) }
                }

                if (!isActive || _state.value.mood != mood) return@launch

                val wavFile = wavResult.getOrNull()
                if (wavFile != null && wavFile.exists() && wavFile.length() > 44L) {
                    musicPlayer?.apply {
                        stop()
                        setMediaItem(MediaItem.fromUri(Uri.fromFile(wavFile)))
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
                    wavResult.exceptionOrNull()?.let { err ->
                        Log.e(TAG, "Failed to render background music for $mood", err)
                        _state.value = _state.value.copy(
                            statusMessage = "Musik latar gagal disiapkan: ${err.localizedMessage ?: "kesalahan berkas"}"
                        )
                    }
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
            rampMusicVolume(computeTargetMusicGain(), durationMs = 1200L)
        }
    }

    private fun fadeOutAndPauseMusic() {
        pendingMusicAutoStart = false
        val mp = musicPlayer ?: return
        fadeJob?.cancel()
        fadeJob = scope.launch {
            rampMusicVolume(0f, durationMs = 750L)
            mp.pause()
        }
    }

    private fun updateMusicGainSmooth() {
        val s = _state.value
        if (s.musicMuted || s.mood == CinematicMood.NONE || !s.isPlaying) return
        fadeJob?.cancel()
        fadeJob = scope.launch {
            rampMusicVolume(computeTargetMusicGain(), durationMs = 450L)
        }
    }

    private fun computeTargetMusicGain(): Float {
        val s = _state.value
        if (s.musicMuted || s.mood == CinematicMood.NONE) return 0f
        val duckFactor = if (s.autoDucking && s.isMusicDuckingActive) 0.30f else 0.90f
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
        tickerJob?.cancel()
        tickerJob = scope.launch {
            var saveCounter = 0
            while (isActive) {
                val controller = mediaController
                val s = _state.value
                if (controller != null && s.isLoaded) {
                    val pos = controller.currentPosition.coerceAtLeast(0L)
                    val dur = controller.duration.takeIf { it > 0L } ?: s.durationMs

                    // Repeat single verse loop handling
                    if (s.isPlaying && s.repeatMode == RepeatMode.VERSE) {
                        val activeTs = s.timestamps.firstOrNull { it.verseNumber == s.activeVerseNumber }
                        if (activeTs != null && pos >= activeTs.endMs) {
                            controller.seekTo(activeTs.startMs)
                            delay(150L)
                            continue
                        }
                    }

                    updateActiveVerseForPosition(pos, dur)

                    // Automatic audio ducking: detect if narrator is actively inside speech window vs inter-verse pause
                    val isSpeakingNow = s.isPlaying && s.timestamps.any { pos in it.startMs..it.endMs }
                    if (isSpeakingNow != _state.value.isMusicDuckingActive) {
                        _state.value = _state.value.copy(isMusicDuckingActive = isSpeakingNow)
                        updateMusicGainSmooth()
                    }

                    saveCounter++
                    if (s.isPlaying && saveCounter >= 20) { // ~every 3 seconds
                        saveCounter = 0
                        onSavePosition(s.bookAbbr, s.chapter, _state.value.activeVerseNumber, pos)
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

    fun release() {
        sleepTimerJob?.cancel()
        prepareMusicJob?.cancel()
        tickerJob?.cancel()
        fadeJob?.cancel()
        mediaController?.removeListener(narrationListener)
        mediaController?.release()
        mediaController = null
        musicPlayer?.removeListener(musicPlayerListener)
        musicPlayer?.release()
        musicPlayer = null
    }
}
