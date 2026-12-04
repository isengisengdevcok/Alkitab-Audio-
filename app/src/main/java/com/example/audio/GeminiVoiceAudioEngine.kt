package com.example.audio

import android.util.Log
import com.example.domain.CinematicMood
import com.example.domain.NarrationStyle
import com.example.domain.NarratorProfile
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.SpeechMetadata
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import java.io.File
import java.util.concurrent.ConcurrentHashMap

private const val TAG = "GeminiVoiceAudio"

internal const val PRIMARY_TTS_MODEL = "gemini-3.8-flash-tts"
internal const val FALLBACK_TTS_MODEL = "gemini-3.8-flash-lite-tts"
private const val PRIMARY_TTS_TIMEOUT_MS = 22_000L
private const val FALLBACK_TTS_TIMEOUT_MS = 28_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
    "timeout",
    "timed out"
)

/**
 * Synthesizes expressive, film-like human narration via Firebase AI Logic (`Firebase.ai`)
 * using `gemini-3.8-flash-tts` with automatic transient failover to `gemini-3.8-flash-lite-tts`.
 *
 * Designed strictly for App Check–secured client execution (no API keys in client code),
 * with out-of-band `SpeechMetadata` directions so verbatim Scripture is never altered or
 * accidentally read alongside director prompts.
 */
@OptIn(PublicPreviewAPI::class)
class GeminiVoiceAudioEngine {

    private val modelCache = ConcurrentHashMap<String, GenerativeModel>()

    fun resolveVoiceName(narrator: NarratorProfile): String = when (narrator) {
        NarratorProfile.MALE_DANIEL -> "Charon"
        NarratorProfile.FEMALE_RUTH -> "Aoede"
    }

    private fun getOrCreateTtsModel(modelName: String, voiceName: String): GenerativeModel {
        val key = "$modelName:$voiceName"
        return modelCache.getOrPut(key) {
            // Do NOT set temperature/topK/topP/thinkingConfig on Gemini TTS models
            Firebase.ai.generativeModel(
                modelName = modelName,
                generationConfig = generationConfig {
                    responseModalities = listOf(ResponseModality.AUDIO)
                    speechConfig = SpeechConfig(
                        voice = Voice(voiceName = voiceName),
                        languageCode = "id-ID"
                    )
                }
            )
        }
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        val msg = e.message.orEmpty().lowercase()
        if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) {
            return false
        }
        if (e is ServerException) {
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
    }

    /**
     * Synthesizes a single Scripture verse or preview phrase into a clean 16-bit PCM WAV file.
     * Returns the human-readable voice & model label on success.
     */
    suspend fun synthesizeToWav(
        verbatimText: String,
        outputFile: File,
        narrator: NarratorProfile,
        style: NarrationStyle,
        mood: CinematicMood,
        tempo: Float = 1.0f,
        directorNote: String? = null
    ): Result<String> {
        val spokenText = IndonesianPronunciationHelper.prepareSpokenScripture(verbatimText)
        if (spokenText.isBlank()) {
            return Result.failure(IllegalArgumentException("Teks ayat kosong untuk disintesis."))
        }

        val voiceName = resolveVoiceName(narrator)
        val directionStyle = IndonesianPronunciationHelper.buildCinematicSpeechStyle(
            narrator = narrator,
            style = style,
            mood = mood,
            tempo = tempo,
            extraDirectorNote = directorNote
        )

        val prompt = content {
            text(
                spokenText,
                SpeechMetadata(
                    speaker = narrator.displayName,
                    style = directionStyle
                )
            )
        }

        val primaryModel = getOrCreateTtsModel(PRIMARY_TTS_MODEL, voiceName)
        val fallbackModel = getOrCreateTtsModel(FALLBACK_TTS_MODEL, voiceName)

        var usedModel = PRIMARY_TTS_MODEL
        val response = try {
            withTimeout(PRIMARY_TTS_TIMEOUT_MS) {
                primaryModel.generateContent(prompt)
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary TTS ($PRIMARY_TTS_MODEL) timed out; falling back to $FALLBACK_TTS_MODEL", e)
            usedModel = FALLBACK_TTS_MODEL
            runCatching {
                withTimeout(FALLBACK_TTS_TIMEOUT_MS) { fallbackModel.generateContent(prompt) }
            }.getOrElse { fbErr ->
                if (fbErr is CancellationException && fbErr !is TimeoutCancellationException) throw fbErr
                return Result.failure(fbErr)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) {
                Log.w(TAG, "Non-transient Gemini TTS error: ${e.message}")
                return Result.failure(e)
            }
            Log.w(TAG, "Transient Gemini TTS error on $PRIMARY_TTS_MODEL; retrying $FALLBACK_TTS_MODEL", e)
            usedModel = FALLBACK_TTS_MODEL
            try {
                withTimeout(FALLBACK_TTS_TIMEOUT_MS) {
                    fallbackModel.generateContent(prompt)
                }
            } catch (fbErr: CancellationException) {
                if (fbErr !is TimeoutCancellationException) throw fbErr
                return Result.failure(fbErr)
            } catch (fbErr: Exception) {
                return Result.failure(fbErr)
            }
        }

        val audioPart = response.inlineDataParts.firstOrNull {
            it.mimeType.startsWith("audio/", ignoreCase = true) && it.inlineData.isNotEmpty()
        } ?: response.inlineDataParts.firstOrNull { it.inlineData.isNotEmpty() }

        if (audioPart == null || audioPart.inlineData.isEmpty()) {
            return Result.failure(
                IllegalStateException("Gemini AI TTS tidak mengembalikan data audio untuk segmen ini.")
            )
        }

        return runCatching {
            WavAudioMerger.writeAudioPartToWav(
                audioBytes = audioPart.inlineData,
                mimeType = audioPart.mimeType,
                outputFile = outputFile
            )
            if (!outputFile.exists() || outputFile.length() <= 44L) {
                error("Berkas WAV hasil Gemini TTS tidak valid.")
            }
            "Gemini AI ($voiceName • $usedModel)"
        }
    }
}
