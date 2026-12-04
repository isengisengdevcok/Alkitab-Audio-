package com.example.audio

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.StatFs
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.example.data.local.BibleVerseEntity
import com.example.domain.AiOperationMode
import com.example.domain.CinematicMood
import com.example.domain.NarrationStyle
import com.example.domain.NarratorProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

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
 * Local Indonesian Bible Speech Synthesizer powered by Android `TextToSpeech` (`id-ID`):
 * - Selects the highest-quality local offline Indonesian voice for Daniel (male) or Ruth (female)
 * - Uses `IndonesianPronunciationHelper` for natural sacred word pronouncing ("Allah", "Tuhan")
 *   and expressive clause/pause pacing without ever altering verbatim SQLite text
 * - Passes synthesized segments through `WavAudioMerger`'s broadcast vocal-clarity DSP mastering
 */
class IndonesianNarrationEngine(private val context: Context) {

    private val mutex = Mutex()
    private val synthesisMutex = Mutex()
    private var tts: TextToSpeech? = null
    private var isInitialized = false
    private val pendingUtterances = ConcurrentHashMap<String, CancellableContinuation<Result<Unit>>>()

    private val audioChaptersDir: File by lazy {
        File(context.filesDir, "audio_chapters").apply { mkdirs() }
    }

    private val tempSegmentsDir: File by lazy {
        File(context.cacheDir, "tts_segments").apply { mkdirs() }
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
                                        if (c.isActive) {
                                            c.resume(Result.failure(IllegalStateException("TTS gagal menyintesis segmen audio.")))
                                        }
                                    }
                                }
                            }

                            override fun onError(utteranceId: String?, errorCode: Int) {
                                utteranceId?.let { id ->
                                    pendingUtterances.remove(id)?.let { c ->
                                        if (c.isActive) {
                                            c.resume(Result.failure(IllegalStateException("TTS error kode $errorCode")))
                                        }
                                    }
                                }
                            }
                        })
                        val idLocale = Locale.Builder().setLanguage("id").setRegion("ID").build()
                        val langRes = engine?.setLanguage(idLocale)
                        if (langRes == TextToSpeech.LANG_MISSING_DATA || langRes == TextToSpeech.LANG_NOT_SUPPORTED) {
                            engine?.setLanguage(Locale.forLanguageTag("id"))
                        }
                        runCatching {
                            engine?.setAudioAttributes(
                                android.media.AudioAttributes.Builder()
                                    .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH)
                                    .build()
                            )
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
            // Always prefer high-quality local offline voices (zero network latency & resilient offline)
            compareBy<Voice> { it.isNetworkConnectionRequired }
                .thenByDescending { it.quality }
                .thenBy { it.latency }
        )

        val chosenVoice: Voice? = if (idVoices.isNotEmpty()) {
            val offlinePool = idVoices.filter { !it.isNetworkConnectionRequired }
            val pool = offlinePool.ifEmpty { idVoices }
            val hints = if (narrator.isMale) {
                listOf("male", "dfz", "idc", "idd-x-dfz", "ard", "pria")
            } else {
                listOf("female", "dfe", "idd", "idd-x-dfe", "wanita")
            }
            pool.firstOrNull { v ->
                val lower = v.name.lowercase()
                hints.any { hint -> lower.contains(hint) }
            } ?: if (narrator.isMale && pool.size > 1) pool.last() else pool.first()
        } else {
            null
        }

        if (chosenVoice != null) {
            engine.voice = chosenVoice
        } else {
            engine.setLanguage(idLocale)
        }

        val finalPitch = (customPitch + style.pitchOffset).coerceIn(0.70f, 1.40f)
        val finalRate = (customTempo * style.rateFactor).coerceIn(0.65f, 1.50f)
        engine.setPitch(finalPitch)
        engine.setSpeechRate(finalRate)

        val friendlyName = chosenVoice?.name
            ?.let { raw ->
                when {
                    raw.contains("dfz", ignoreCase = true) -> "Google id-ID Pria Lokal"
                    raw.contains("dfe", ignoreCase = true) -> "Google id-ID Wanita Lokal"
                    raw.contains("idc", ignoreCase = true) -> "Google id-ID Suara C"
                    raw.contains("idd", ignoreCase = true) -> "Google id-ID Suara D"
                    else -> raw
                }
            }
            ?: "TTS Lokal Indonesia"
        return "$friendlyName • Vokal Jernih"
    }

    suspend fun speakVerseAndAwait(
        text: String,
        narrator: NarratorProfile,
        style: NarrationStyle,
        tempo: Float,
        pitch: Float,
        volume: Float
    ): Result<Unit> {
        val ready = ensureInitialized()
        val engine = tts
        if (!ready || engine == null) {
            return Result.failure(
                IllegalStateException("Mesin suara bahasa Indonesia (TTS) tidak tersedia di perangkat ini.")
            )
        }
        val spokenText = IndonesianPronunciationHelper.prepareSpokenScripture(text)
        if (spokenText.isBlank()) return Result.success(Unit)

        return withTimeout(90_000L) {
            withContext(Dispatchers.Main) {
                suspendCancellableCoroutine { cont ->
                    val utteranceId = "live_${UUID.randomUUID()}"
                    pendingUtterances[utteranceId] = cont
                    cont.invokeOnCancellation {
                        pendingUtterances.remove(utteranceId)
                        runCatching { engine.stop() }
                    }

                    runCatching {
                        configureVoice(engine, narrator, style, tempo, pitch)
                        val params = Bundle().apply {
                            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume.coerceIn(0.05f, 1.0f))
                        }
                        val status = engine.speak(spokenText, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
                        if (status != TextToSpeech.SUCCESS) {
                            pendingUtterances.remove(utteranceId)
                            if (cont.isActive) {
                                cont.resume(
                                    Result.failure(
                                        IllegalStateException("TTS gagal memutar suara (status=$status).")
                                    )
                                )
                            }
                        }
                    }.onFailure { err ->
                        pendingUtterances.remove(utteranceId)
                        if (cont.isActive) {
                            cont.resume(Result.failure(err))
                        }
                    }
                }
            }
        }
    }

    fun stopSpeaking() {
        val activeKeys = pendingUtterances.keys.toList()
        for (key in activeKeys) {
            pendingUtterances.remove(key)?.let { cont ->
                if (cont.isActive) cont.cancel()
            }
        }
        runCatching { tts?.stop() }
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
                val voiceLabel = configureVoice(engine, narrator, style, tempo, pitch)
                val params = Bundle().apply {
                    putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume.coerceIn(0.1f, 1.0f))
                }
                engine.stop()
                val uttId = "preview_${UUID.randomUUID()}"
                engine.speak(spokenText, TextToSpeech.QUEUE_FLUSH, params, uttId)
                voiceLabel
            }
        }
    }

    fun stopPreview() {
        stopSpeaking()
    }

    /**
     * Synthesizes every verse verbatim from SQLite using the local Indonesian `TextToSpeech`
     * engine, enhances vocal articulation and clarity via `WavAudioMerger`'s DSP chain, and merges
     * all verses into a single continuous chapter WAV file with millisecond timestamps.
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
        aiMode: AiOperationMode = AiOperationMode.LOCAL_AI,
        isOnline: Boolean = false,
        mood: CinematicMood = CinematicMood.WORSHIP,
        directorNote: String? = null,
        onProgress: (ChapterSynthesisProgress) -> Unit
    ): Result<MergedChapterAudio> = synthesisMutex.withLock {
        val contentVerses = verses.filter { it.type == "content" && it.content.isNotBlank() }
        if (contentVerses.isEmpty()) {
            return@withLock Result.failure(IllegalStateException("Tidak ada ayat tersinkronisasi untuk pasal ini."))
        }

        val ready = ensureInitialized()
        val engine = tts
        if (!ready || engine == null) {
            return@withLock Result.failure(
                IllegalStateException("Mesin TTS Bahasa Indonesia tidak ditemukan di perangkat ini.")
            )
        }

        val voiceLabel = withContext(Dispatchers.Main) {
            configureVoice(engine, narrator, style, tempo, pitch)
        }

        withContext(Dispatchers.IO) {
            val sessionDir = File(tempSegmentsDir, "job_${System.currentTimeMillis()}").apply { mkdirs() }
            try {
                val total = contentVerses.size
                val segments = mutableListOf<VerseAudioSegment>()

                for ((index, verse) in contentVerses.withIndex()) {
                    onProgress(
                        ChapterSynthesisProgress(
                            currentVerse = index + 1,
                            totalVerses = total,
                            phaseLabel = "Narator TTS Indonesia: ayat ${verse.verseNumber} dari $total..."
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
                    val pauseMs = perVersePauseOverrides[verse.verseNumber] ?: interVersePauseMs
                    segments.add(
                        VerseAudioSegment(
                            verseNumber = verse.verseNumber,
                            wavFile = segFile,
                            pauseAfterMs = pauseMs
                        )
                    )
                }

                onProgress(
                    ChapterSynthesisProgress(
                        currentVerse = total,
                        totalVerses = total,
                        phaseLabel = "Mastering kejernihan vokal & menulis timestamp ayat..."
                    )
                )

                val safeFileName = "${translation}_${bookAbbr}_${chapter}_${narrator.id}.wav"
                val finalOutput = File(audioChaptersDir, safeFileName)
                val merged = WavAudioMerger.mergeSegments(
                    segments = segments,
                    outputFile = finalOutput,
                    engineLabel = "TTS Lokal Indonesia ($voiceLabel)"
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
            if (tts == null && !ensureInitialized()) {
                return Result.failure(IllegalStateException("Mesin TTS tidak siap."))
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
                delay(400L * attempt)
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
            !ready -> "Mesin TTS Android tidak ditemukan di perangkat ini."
            idSupported && offlineIdVoice ->
                "Siap 100% Offline: ${idVoices.size} paket suara Bahasa Indonesia terpasang lokal dengan mastering vokal jernih & musik pengiring sinematik."
            idSupported ->
                "Bahasa Indonesia tersedia di mesin TTS perangkat dengan mastering vokal jernih dan pelafalan terstruktur."
            else ->
                "Paket suara Bahasa Indonesia (id-ID) belum terpasang. Silakan unduh suara Indonesia di Setelan TTS Android agar narasi lebih jernih."
        }

        return LocalTtsDiagnostics(
            engineReady = ready,
            indonesianSupported = idSupported,
            indonesianVoiceCount = idVoices.size,
            offlineIndonesianVoiceAvailable = offlineIdVoice,
            selectedVoiceName = idVoices.firstOrNull()?.name ?: "TTS Sistem Indonesia",
            totalRamMb = totalRamMb,
            availableStorageMb = availStorageMb,
            androidSdkInt = Build.VERSION.SDK_INT,
            localNeuralModelCompatible = neuralCompat,
            statusSummary = summary
        )
    }

    fun release() {
        runCatching { tts?.stop() }
        runCatching { tts?.shutdown() }
        tts = null
        isInitialized = false
    }
}
