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
import com.example.domain.NarrationStyle
import com.example.domain.NarratorProfile
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.Dispatchers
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
 * Indonesian speech synthesis & local offline TTS engine.
 *
 * Strictly preserves verbatim Scripture text from Room SQLite without AI rewording.
 * Supports:
 * - Instant voice preview for narrator/style/tempo/pitch tuning
 * - Ordered per-verse WAV synthesis + concatenation into persistent offline chapter audio
 * - Real hardware & local Indonesian TTS diagnostics (RAM, storage, offline voices)
 */
class IndonesianNarrationEngine(private val context: Context) {

    private val mutex = Mutex()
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
        return chosenVoice?.name ?: "Default Indonesian TTS"
    }

    suspend fun previewVoice(
        sampleText: String,
        narrator: NarratorProfile,
        style: NarrationStyle,
        tempo: Float,
        pitch: Float,
        volume: Float
    ): Result<String> {
        val ready = ensureInitialized()
        val engine = tts
        if (!ready || engine == null) {
            return Result.failure(
                IllegalStateException("Mesin suara bahasa Indonesia (TTS) tidak tersedia di perangkat ini.")
            )
        }
        return withContext(Dispatchers.Main) {
            runCatching {
                val voiceName = configureVoice(engine, narrator, style, tempo, pitch)
                val params = Bundle().apply {
                    putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume.coerceIn(0.1f, 1.0f))
                }
                engine.stop()
                val uttId = "preview_${UUID.randomUUID()}"
                engine.speak(sampleText, TextToSpeech.QUEUE_FLUSH, params, uttId)
                voiceName
            }
        }
    }

    fun stopPreview() {
        tts?.stop()
    }

    /**
     * Synthesizes every verse verbatim from SQLite into individual WAV files and merges them
     * into one persistent chapter WAV file with millisecond verse timestamps.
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
        onProgress: (ChapterSynthesisProgress) -> Unit
    ): Result<MergedChapterAudio> {
        val contentVerses = verses.filter { it.type == "content" && it.content.isNotBlank() }
        if (contentVerses.isEmpty()) {
            return Result.failure(IllegalStateException("Tidak ada ayat tersinkronisasi untuk pasal ini."))
        }

        val ready = ensureInitialized()
        val engine = tts
        if (!ready || engine == null) {
            return Result.failure(
                IllegalStateException("Mesin sintesis suara bahasa Indonesia tidak tersedia pada perangkat ini.")
            )
        }

        return withContext(Dispatchers.IO) {
            val sessionDir = File(tempSegmentsDir, "job_${System.currentTimeMillis()}").apply { mkdirs() }
            try {
                withContext(Dispatchers.Main) {
                    configureVoice(engine, narrator, style, tempo, pitch)
                }

                val segments = mutableListOf<VerseAudioSegment>()
                val total = contentVerses.size

                for ((index, verse) in contentVerses.withIndex()) {
                    onProgress(
                        ChapterSynthesisProgress(
                            currentVerse = index + 1,
                            totalVerses = total,
                            phaseLabel = "Menyintesis ayat ${verse.verseNumber} dari $total..."
                        )
                    )

                    val segFile = File(sessionDir, "v_${verse.verseNumber}_$index.wav")
                    // Verbatim scripture text only — zero AI alteration
                    val verbatimText = verse.content.trim()
                    val synthResult = synthesizeVerseWithRetry(
                        text = verbatimText,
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
                        phaseLabel = "Menggabungkan segmen & menulis metadata timestamp..."
                    )
                )

                val safeFileName = "${translation}_${bookAbbr}_${chapter}_${narrator.id}.wav"
                val finalOutput = File(audioChaptersDir, safeFileName)
                val merged = WavAudioMerger.mergeSegments(segments, finalOutput)
                Result.success(merged)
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
            // On timeout or transient TTS stall, re-initialize TTS engine before retrying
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
            !ready -> "Mesin TTS Android tidak ditemukan di perangkat ini."
            idSupported && offlineIdVoice ->
                "Siap Offline: ${idVoices.size} profil suara bahasa Indonesia terpasang lokal. Model neural eksternal (Piper/ONNX) bersifat opsional."
            idSupported ->
                "Bahasa Indonesia tersedia via mesin TTS sistem (beberapa suara mungkin memerlukan unduhan paket suara Google Speech Services)."
            else ->
                "Paket suara Bahasa Indonesia (id-ID) belum terpasang di pengaturan Text-to-Speech Android. Silakan unduh paket suara id-ID di Pengaturan Perangkat."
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
        tts?.stop()
        tts?.shutdown()
        tts = null
        isInitialized = false
    }
}
