package com.example.audio

import android.app.ActivityManager
import android.content.Context
import android.media.MediaPlayer
import android.os.Build
import android.os.Bundle
import android.os.StatFs
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import com.example.data.local.BibleVerseEntity
import com.example.domain.AiOperationMode
import com.example.domain.CinematicMood
import com.example.domain.NarrationStyle
import com.example.domain.NarratorProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.resume

private const val TAG = "IndonesianNarration"

data class LocalTtsDiagnostics(
    val engineReady: Boolean,
    val indonesianSupported: Boolean,
    val indonesianVoiceCount: Int,
    val offlineIndonesianVoiceAvailable: Boolean,
    val selectedVoiceName: String,
    val totalRamMb: Long,
    val availableStorageMb: Long,
    val androidSdkInt: Int,
    val localNeuralModelCompatible: Boolean,
    val statusSummary: String
)

data class ChapterSynthesisProgress(
    val currentVerse: Int,
    val totalVerses: Int,
    val phaseLabel: String
) {
    val fraction: Float
        get() = if (totalVerses > 0) (currentVerse.toFloat() / totalVerses).coerceIn(0f, 1f) else 0f
}

/**
 * Dual-Engine Indonesian Bible Speech Synthesizer:
 * 1. **Primary (when online & `AiOperationMode.GOOGLE_AI`)**: Expressive human-like film
 *    storyteller voice via Firebase AI Logic (`gemini-3.8-flash-tts` -> `gemini-3.8-flash-lite-tts`
 *    failover) with out-of-band Indonesian articulation & clear "Allah" pronunciation rules.
 * 2. **Automatic Seamless Offline Fallback**: On-device Android Indonesian `TextToSpeech`
 *    whenever offline, in `AiOperationMode.LOCAL_AI`, or if cloud TTS hits rate-limit/timeout.
 *
 * Strictly preserves verbatim Scripture text from Room SQLite without AI alteration.
 */
class IndonesianNarrationEngine(private val context: Context) {

    private val mutex = Mutex()
    private val geminiVoiceEngine = GeminiVoiceAudioEngine()
    private var tts: TextToSpeech? = null
    private var isInitialized = false
    private var previewPlayer: MediaPlayer? = null
    private val pendingUtterances = ConcurrentHashMap<String, CancellableContinuation<Result<Unit>>>()

    private val audioChaptersDir: File by lazy {
        File(context.filesDir, "audio_chapters").apply { mkdirs() }
    }

    private val tempSegmentsDir: File by lazy {
        File(context.cacheDir, "tts_segments").apply { mkdirs() }
    }

    private val voicePreviewDir: File by lazy {
        File(context.cacheDir, "voice_previews").apply { mkdirs() }
    }

    suspend fun ensureInitialized(): Boolean = mutex.withLock {
        if (isInitialized && tts != null) return true
        withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { cont ->
                var engine: TextToSpeech? = null
                engine = TextToSpeech(context.applicationContext) { status ->
                    if (status == TextToSpeech.SUCCESS && engine != null) {
                        engine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                            override fun onStart(utteranceId: String?) = Unit
                            override fun onDone(utteranceId: String?) {
                                utteranceId?.let { id ->
                                    pendingUtterances.remove(id)?.let { c ->
                                        if (c.isActive) c.resume(Result.success(Unit))
                                    }
                                }
                            }

                            @Deprecated("Deprecated in Android API")
                            override fun onError(utteranceId: String?) {
                                utteranceId?.let { id ->
                                    pendingUtterances.remove(id)?.let { c ->
                                        if (c.isActive) c.resume(Result.failure(IllegalStateException("TTS gagal menyintesis segmen audio.")))
                                    }
                                }
                            }

                            override fun onError(utteranceId: String?, errorCode: Int) {
                                utteranceId?.let { id ->
                                    pendingUtterances.remove(id)?.let { c ->
                                        if (c.isActive) c.resume(Result.failure(IllegalStateException("TTS error kode $errorCode")))
                                    }
                                }
                            }
                        })
                        val idLocale = Locale.Builder().setLanguage("id").setRegion("ID").build()
                        val langRes = engine?.setLanguage(idLocale)
                        if (langRes == TextToSpeech.LANG_MISSING_DATA || langRes == TextToSpeech.LANG_NOT_SUPPORTED) {
                            engine?.setLanguage(Locale.forLanguageTag("id"))
                        }
                        tts = engine
                        isInitialized = true
                        if (cont.isActive) cont.resume(true)
                    } else {
                        isInitialized = false
                        if (cont.isActive) cont.resume(false)
                    }
                }
            }
        }
    }

    private fun configureVoice(
        engine: TextToSpeech,
        narrator: NarratorProfile,
        style: NarrationStyle,
        customTempo: Float,
        customPitch: Float
    ): String {
        val idLocale = Locale.Builder().setLanguage("id").setRegion("ID").build()
        val idVoices = engine.voices.orEmpty().filter {
            it.locale.language.equals("id", ignoreCase = true) ||
                it.locale.language.equals("in", ignoreCase = true)
        }.sortedWith(
            // Strongly prefer local offline voices (!isNetworkConnectionRequired) for speed & zero network timeout
            compareBy<Voice> { it.isNetworkConnectionRequired }
                .thenByDescending { it.quality }
        )

        val chosenVoice: Voice? = if (idVoices.isNotEmpty()) {
            val genderHint = if (narrator.isMale) listOf("male", "id-id-x-dfz", "id-id-x-idc", "ard", "pria")
            else listOf("female", "id-id-x-dfe", "id-id-x-idd", "wanita")
            val offlineIdVoices = idVoices.filter { !it.isNetworkConnectionRequired }
            val preferredPool = offlineIdVoices.ifEmpty { idVoices }
            preferredPool.firstOrNull { v ->
                genderHint.any { hint -> v.name.lowercase().contains(hint) }
            } ?: if (narrator.isMale && preferredPool.size > 1) preferredPool.last() else preferredPool.first()
        } else {
            null
        }

        if (chosenVoice != null) {
            engine.voice = chosenVoice
        } else {
            engine.setLanguage(idLocale)
        }

        val finalPitch = (customPitch + style.pitchOffset).coerceIn(0.65f, 1.45f)
        val finalRate = (customTempo * style.rateFactor).coerceIn(0.55f, 1.60f)
        engine.setPitch(finalPitch)
        engine.setSpeechRate(finalRate)
        return chosenVoice?.name ?: "TTS Lokal Indonesia"
    }

    suspend fun previewVoice(
        sampleText: String,
        narrator: NarratorProfile,
        style: NarrationStyle,
        mood: CinematicMood = CinematicMood.WORSHIP,
        tempo: Float,
        pitch: Float,
        volume: Float,
        aiMode: AiOperationMode = AiOperationMode.GOOGLE_AI,
        isOnline: Boolean = false
    ): Result<String> {
        stopPreview()

        if (aiMode == AiOperationMode.GOOGLE_AI && isOnline) {
            val previewKey = "${narrator.id}_${style.id}_${mood.id}_${sampleText.hashCode()}".replace('-', 'n')
            val previewFile = File(voicePreviewDir, "preview_$previewKey.wav")
            val cachedOrSynthesized: Result<String> = withContext(Dispatchers.IO) {
                if (previewFile.exists() && previewFile.length() > 44L) {
                    Result.success("Gemini AI (${geminiVoiceEngine.resolveVoiceName(narrator)} • cache)")
                } else {
                    geminiVoiceEngine.synthesizeToWav(
                        verbatimText = sampleText,
                        outputFile = previewFile,
                        narrator = narrator,
                        style = style,
                        mood = mood,
                        tempo = tempo
                    )
                }
            }

            if (cachedOrSynthesized.isSuccess && previewFile.exists() && previewFile.length() > 44L) {
                val playResult = playPreviewWavFile(previewFile, volume)
                if (playResult.isSuccess) {
                    return cachedOrSynthesized
                }
            } else {
                Log.w(
                    TAG,
                    "Gemini voice preview fell back to offline TTS: ${cachedOrSynthesized.exceptionOrNull()?.message}"
                )
            }
        }

        // Offline / Local TTS fallback preview
        val ready = ensureInitialized()
        val engine = tts
        if (!ready || engine == null) {
            return Result.failure(
                IllegalStateException("Mesin suara bahasa Indonesia (TTS) tidak tersedia di perangkat ini.")
            )
        }
        val spokenText = IndonesianPronunciationHelper.prepareSpokenScripture(sampleText)
        return withContext(Dispatchers.Main) {
            runCatching {
                val voiceName = configureVoice(engine, narrator, style, tempo, pitch)
                val params = Bundle().apply {
                    putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume.coerceIn(0.1f, 1.0f))
                }
                engine.stop()
                val uttId = "preview_${UUID.randomUUID()}"
                engine.speak(spokenText, TextToSpeech.QUEUE_FLUSH, params, uttId)
                "$voiceName (Cadangan Offline)"
            }
        }
    }

    private suspend fun playPreviewWavFile(file: File, volume: Float): Result<Unit> =
        withContext(Dispatchers.Main) {
            runCatching {
                stopPreviewPlayerOnly()
                val v = volume.coerceIn(0.1f, 1.0f)
                val mp = MediaPlayer().apply {
                    setDataSource(file.absolutePath)
                    setVolume(v, v)
                    setOnCompletionListener { player ->
                        runCatching { player.release() }
                        if (previewPlayer === player) previewPlayer = null
                    }
                    setOnErrorListener { player, _, _ ->
                        runCatching { player.release() }
                        if (previewPlayer === player) previewPlayer = null
                        true
                    }
                    prepare()
                    start()
                }
                previewPlayer = mp
            }
        }

    private fun stopPreviewPlayerOnly() {
        previewPlayer?.let { mp ->
            runCatching {
                if (mp.isPlaying) mp.stop()
                mp.release()
            }
        }
        previewPlayer = null
    }

    fun stopPreview() {
        stopPreviewPlayerOnly()
        runCatching { tts?.stop() }
    }

    /**
     * Synthesizes every verse verbatim from SQLite into individual WAV files and merges them
     * into one persistent chapter WAV file with millisecond verse timestamps.
     *
     * Uses Gemini AI Film Voice (`gemini-3.8-flash-tts`) when `aiMode == GOOGLE_AI` and online,
     * with automatic per-verse or full-chapter fallback to local offline Android TTS so audio
     * synthesis succeeds even under weak signal or quota spikes.
     */
    suspend fun generateChapterAudio(
        translation: String,
        bookAbbr: String,
        chapter: Int,
        verses: List<BibleVerseEntity>,
        narrator: NarratorProfile,
        style: NarrationStyle,
        tempo: Float,
        pitch: Float,
        interVersePauseMs: Long,
        perVersePauseOverrides: Map<Int, Long> = emptyMap(),
        aiMode: AiOperationMode = AiOperationMode.GOOGLE_AI,
        isOnline: Boolean = false,
        mood: CinematicMood = CinematicMood.WORSHIP,
        directorNote: String? = null,
        onProgress: (ChapterSynthesisProgress) -> Unit
    ): Result<MergedChapterAudio> {
        val contentVerses = verses.filter { it.type == "content" && it.content.isNotBlank() }
        if (contentVerses.isEmpty()) {
            return Result.failure(IllegalStateException("Tidak ada ayat tersinkronisasi untuk pasal ini."))
        }

        val preferGeminiVoice = aiMode == AiOperationMode.GOOGLE_AI && isOnline

        // Pre-warm local TTS only immediately if we aren't using Gemini, OR lazily when a fallback is needed
        var localTtsPrepared = false
        suspend fun ensureLocalFallbackPrepared(): Boolean {
            if (localTtsPrepared && tts != null) return true
            val ready = ensureInitialized()
            val engine = tts
            if (ready && engine != null) {
                withContext(Dispatchers.Main) {
                    configureVoice(engine, narrator, style, tempo, pitch)
                }
                localTtsPrepared = true
                return true
            }
            return false
        }

        if (!preferGeminiVoice) {
            if (!ensureLocalFallbackPrepared()) {
                return Result.failure(
                    IllegalStateException("Mesin sintesis suara bahasa Indonesia tidak tersedia pada perangkat ini.")
                )
            }
        }

        return withContext(Dispatchers.IO) {
            val sessionDir = File(tempSegmentsDir, "job_${System.currentTimeMillis()}").apply { mkdirs() }
            try {
                val total = contentVerses.size
                val completedCounter = AtomicInteger(0)
                val geminiCount = AtomicInteger(0)
                val offlineCount = AtomicInteger(0)

                val segmentsArray = arrayOfNulls<VerseAudioSegment>(total)

                if (preferGeminiVoice) {
                    onProgress(
                        ChapterSynthesisProgress(
                            currentVerse = 0,
                            totalVerses = total,
                            phaseLabel = "Menghubungkan Suara Film Gemini AI (${geminiVoiceEngine.resolveVoiceName(narrator)})..."
                        )
                    )

                    // Bounded concurrency (3 parallel verse synthesis calls) keeps chapters fast without overloading
                    val semaphore = Semaphore(3)
                    val ttsFallbackMutex = Mutex()
                    coroutineScope {
                        contentVerses.mapIndexed { index, verse ->
                            async {
                                semaphore.withPermit {
                                    val segFile = File(sessionDir, "v_${verse.verseNumber}_$index.wav")
                                    val verbatimText = verse.content.trim()

                                    val geminiRes = geminiVoiceEngine.synthesizeToWav(
                                        verbatimText = verbatimText,
                                        outputFile = segFile,
                                        narrator = narrator,
                                        style = style,
                                        mood = mood,
                                        tempo = tempo,
                                        directorNote = directorNote
                                    )

                                    if (geminiRes.isSuccess && segFile.exists() && segFile.length() > 44L) {
                                        geminiCount.incrementAndGet()
                                    } else {
                                        Log.w(
                                            TAG,
                                            "Gemini TTS fallback to offline TTS at verse ${verse.verseNumber}: ${geminiRes.exceptionOrNull()?.message}"
                                        )
                                        // Local Android TTS synthesizeToFile calls must run cleanly serialized
                                        val offlineOk = ttsFallbackMutex.withLock {
                                            if (!ensureLocalFallbackPrepared()) {
                                                Result.failure(
                                                    geminiRes.exceptionOrNull()
                                                        ?: IllegalStateException("Suara AI Gemini & TTS offline tidak tersedia.")
                                                )
                                            } else {
                                                synthesizeVerseWithRetry(
                                                    text = IndonesianPronunciationHelper.prepareSpokenScripture(verbatimText),
                                                    outputFile = segFile,
                                                    narrator = narrator,
                                                    style = style,
                                                    tempo = tempo,
                                                    pitch = pitch
                                                )
                                            }
                                        }
                                        if (offlineOk.isFailure) {
                                            throw (offlineOk.exceptionOrNull()
                                                ?: IllegalStateException("Gagal menyintesis ayat ${verse.verseNumber}."))
                                        }
                                        offlineCount.incrementAndGet()
                                    }

                                    val pauseMs = perVersePauseOverrides[verse.verseNumber] ?: interVersePauseMs
                                    segmentsArray[index] = VerseAudioSegment(
                                        verseNumber = verse.verseNumber,
                                        wavFile = segFile,
                                        pauseAfterMs = pauseMs
                                    )
                                    val done = completedCounter.incrementAndGet()
                                    onProgress(
                                        ChapterSynthesisProgress(
                                            currentVerse = done,
                                            totalVerses = total,
                                            phaseLabel = "Suara AI Gemini: ayat $done dari $total..."
                                        )
                                    )
                                }
                            }
                        }.awaitAll()
                    }
                } else {
                    for ((index, verse) in contentVerses.withIndex()) {
                        onProgress(
                            ChapterSynthesisProgress(
                                currentVerse = index + 1,
                                totalVerses = total,
                                phaseLabel = "TTS Offline Indonesia: ayat ${verse.verseNumber} dari $total..."
                            )
                        )
                        val segFile = File(sessionDir, "v_${verse.verseNumber}_$index.wav")
                        val spokenText = IndonesianPronunciationHelper.prepareSpokenScripture(verse.content)
                        val synthResult = synthesizeVerseWithRetry(
                            text = spokenText,
                            outputFile = segFile,
                            narrator = narrator,
                            style = style,
                            tempo = tempo,
                            pitch = pitch
                        )
                        if (synthResult.isFailure) {
                            return@withContext Result.failure(
                                synthResult.exceptionOrNull()
                                    ?: IllegalStateException("Gagal menyintesis ayat ${verse.verseNumber}.")
                            )
                        }
                        offlineCount.incrementAndGet()
                        val pauseMs = perVersePauseOverrides[verse.verseNumber] ?: interVersePauseMs
                        segmentsArray[index] = VerseAudioSegment(
                            verseNumber = verse.verseNumber,
                            wavFile = segFile,
                            pauseAfterMs = pauseMs
                        )
                    }
                }

                onProgress(
                    ChapterSynthesisProgress(
                        currentVerse = total,
                        totalVerses = total,
                        phaseLabel = "Mastering kejernihan audio & menulis timestamp ayat..."
                    )
                )

                val orderedSegments = segmentsArray.filterNotNull()
                val engineSummary = when {
                    geminiCount.get() == total ->
                        "Suara Film Gemini AI ($PRIMARY_TTS_MODEL • ${geminiVoiceEngine.resolveVoiceName(narrator)})"
                    geminiCount.get() > 0 ->
                        "Hybrid Gemini AI (${geminiCount.get()}/$total) + Cadangan TTS Offline (${offlineCount.get()})"
                    else ->
                        "TTS Lokal Indonesia (Offline)"
                }

                val safeFileName = "${translation}_${bookAbbr}_${chapter}_${narrator.id}.wav"
                val finalOutput = File(audioChaptersDir, safeFileName)
                val merged = WavAudioMerger.mergeSegments(
                    segments = orderedSegments,
                    outputFile = finalOutput,
                    engineLabel = engineSummary
                )
                Result.success(merged)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            } finally {
                sessionDir.deleteRecursively()
            }
        }
    }

    private suspend fun synthesizeVerseWithRetry(
        text: String,
        outputFile: File,
        narrator: NarratorProfile,
        style: NarrationStyle,
        tempo: Float,
        pitch: Float,
        maxAttempts: Int = 3
    ): Result<Unit> {
        var lastError: Throwable? = null
        for (attempt in 1..maxAttempts) {
            val activeEngine = tts
            if (activeEngine == null) {
                if (!ensureInitialized()) {
                    return Result.failure(IllegalStateException("Mesin TTS tidak siap."))
                }
            }
            val currentEngine = tts ?: return Result.failure(IllegalStateException("Mesin TTS tidak tersedia."))
            val result = runCatching {
                synthesizeVerseToFile(currentEngine, text, outputFile).getOrThrow()
            }
            if (result.isSuccess && outputFile.exists() && outputFile.length() > 44L) {
                return Result.success(Unit)
            }
            lastError = result.exceptionOrNull()
            if (attempt < maxAttempts) {
                runCatching { outputFile.delete() }
                if (attempt >= 2) {
                    resetTtsEngine()
                    if (ensureInitialized()) {
                        tts?.let { reloaded ->
                            withContext(Dispatchers.Main) {
                                configureVoice(reloaded, narrator, style, tempo, pitch)
                            }
                        }
                    }
                }
                kotlinx.coroutines.delay(500L * attempt)
            }
        }
        return Result.failure(
            lastError ?: IllegalStateException("Sintesis ayat habis waktu setelah $maxAttempts percobaan.")
        )
    }

    private suspend fun resetTtsEngine() = mutex.withLock {
        pendingUtterances.values.forEach { cont ->
            if (cont.isActive) cont.cancel()
        }
        pendingUtterances.clear()
        runCatching { tts?.stop() }
        runCatching { tts?.shutdown() }
        tts = null
        isInitialized = false
    }

    private suspend fun synthesizeVerseToFile(
        engine: TextToSpeech,
        text: String,
        outputFile: File
    ): Result<Unit> = withTimeout(60_000L) {
        suspendCancellableCoroutine { cont ->
            val utteranceId = "seg_${UUID.randomUUID()}"
            pendingUtterances[utteranceId] = cont
            cont.invokeOnCancellation { pendingUtterances.remove(utteranceId) }

            val params = Bundle()
            val status = engine.synthesizeToFile(text, params, outputFile, utteranceId)
            if (status != TextToSpeech.SUCCESS) {
                pendingUtterances.remove(utteranceId)
                if (cont.isActive) {
                    cont.resume(
                        Result.failure(
                            IllegalStateException("TTS gagal menjadwalkan sintesis berkas (status=$status).")
                        )
                    )
                }
            }
        }
    }

    suspend fun inspectLocalDiagnostics(): LocalTtsDiagnostics {
        val ready = ensureInitialized()
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)
        val totalRamMb = memInfo.totalMem / (1024L * 1024L)

        val statFs = StatFs(context.filesDir.absolutePath)
        val availStorageMb = statFs.availableBytes / (1024L * 1024L)

        val engine = tts
        val idVoices = engine?.voices.orEmpty().filter {
            it.locale.language.equals("id", ignoreCase = true) ||
                it.locale.language.equals("in", ignoreCase = true)
        }
        val offlineIdVoice = idVoices.any { !it.isNetworkConnectionRequired }
        val langCheck = engine?.isLanguageAvailable(Locale.Builder().setLanguage("id").setRegion("ID").build())
        val idSupported = langCheck == TextToSpeech.LANG_AVAILABLE ||
            langCheck == TextToSpeech.LANG_COUNTRY_AVAILABLE ||
            langCheck == TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE

        val neuralCompat = totalRamMb >= 3072L && availStorageMb >= 512L && Build.VERSION.SDK_INT >= 26
        val summary = when {
            !ready -> "Mesin TTS Android tidak ditemukan di perangkat ini (cadangan offline tidak aktif)."
            idSupported && offlineIdVoice ->
                "Cadangan Offline Siap: ${idVoices.size} suara bahasa Indonesia terpasang lokal. Saat online dalam Mode Google AI, narasi menggunakan Gemini AI Voice ($PRIMARY_TTS_MODEL)."
            idSupported ->
                "Bahasa Indonesia tersedia via TTS sistem sebagai cadangan offline. Saat online, Mode Google AI menggunakan Gemini AI Voice ($PRIMARY_TTS_MODEL)."
            else ->
                "Paket suara Bahasa Indonesia (id-ID) lokal belum terpasang di perangkat. Mode Google AI tetap memakai Gemini AI Voice saat online."
        }

        return LocalTtsDiagnostics(
            engineReady = ready,
            indonesianSupported = idSupported,
            indonesianVoiceCount = idVoices.size,
            offlineIndonesianVoiceAvailable = offlineIdVoice,
            selectedVoiceName = idVoices.firstOrNull()?.name ?: "Sistem Default",
            totalRamMb = totalRamMb,
            availableStorageMb = availStorageMb,
            androidSdkInt = Build.VERSION.SDK_INT,
            localNeuralModelCompatible = neuralCompat,
            statusSummary = summary
        )
    }

    fun release() {
        stopPreviewPlayerOnly()
        runCatching { tts?.stop() }
        runCatching { tts?.shutdown() }
        tts = null
        isInitialized = false
    }
}
