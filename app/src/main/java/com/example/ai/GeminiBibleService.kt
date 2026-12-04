package com.example.ai

import android.util.Log
import com.example.data.local.BibleVerseEntity
import com.example.data.local.ChatMessageEntity
import com.example.domain.CinematicMood
import com.example.domain.NarrationStyle
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "GeminiBibleService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class NarrationDirectionSheet(
    val recommendedStyle: NarrationStyle,
    val recommendedMood: CinematicMood,
    val recommendedTempo: Float,
    val recommendedPauseMs: Long,
    val emotionalArc: String,
    val pronunciationNotes: List<String>,
    val audioRiskWarnings: List<String>
)

/**
 * Gemini AI service backed exclusively by Firebase AI Logic (`Firebase.ai`) and App Check.
 * Uses `gemini-4-hydrogen` (`ThinkingLevel.LOW`) with split-timeout failover to
 * `gemini-3.5-flash-lite` (`ThinkingLevel.MINIMAL`).
 *
 * Strictly enforces separation between official Bible text and AI summaries/interpretations.
 */
class GeminiBibleService {

    private val assistantSystemInstruction = content {
        text(
            """
            Anda adalah Asisten Studi Alkitab & Sutradara Audio Sinematik berbahasa Indonesia untuk aplikasi Gendev Audio Bible.
            ATURAN WAJIB INTEGRITAS ALKITAB:
            1. Jangan pernah menciptakan, mengubah, atau memalsukan teks Alkitab.
            2. Selalu pisahkan secara jelas dengan label eksplisit:
               - **Referensi Teks Alkitab** (hanya jika mengutip ayat yang diberikan atau merujuk kitab/pasal/ayat)
               - **Konteks & Rangkuman** (latar sejarah, struktur sastra, tema pasal)
               - **Refleksi / Interpretasi AI** (selalu jelaskan bahwa ini adalah bantuan pemahaman AI, bukan teks Alkitab resmi)
            3. Ketika diminta saran gaya narasi, sarankan gaya (Sinematik Film, Khidmat & Doa, Kisah Hangat, Dramatis & Agung, atau Lembut & Tenang), tempo, jeda, dan salah satu kategori musik latar (Creation, Worship, Miracle, Passion, Victory, Peace).
            4. Ketika diminta memeriksa pengucapan nama Alkitab atau potensi kesalahan audio, berikan panduan pelafalan suku kata bahasa Indonesia yang jelas.
            5. Jawab dalam bahasa Indonesia yang hangat, akurat, terstruktur, dan ringkas.
            """.trimIndent()
        )
    }

    private fun createAssistantModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = assistantSystemInstruction,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
                temperature = 0.55f
                maxOutputTokens = 2048
            }
        )

    private val primaryAssistantModel by lazy {
        createAssistantModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackAssistantModel by lazy {
        createAssistantModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    private val directionSchema = Schema.obj(
        properties = mapOf(
            "recommendedStyle" to Schema.enumeration(
                values = listOf("CINEMATIC", "REVERENT", "WARM_STORY", "DRAMATIC", "GENTLE"),
                description = "Recommended narration style ID"
            ),
            "recommendedMood" to Schema.enumeration(
                values = listOf("creation", "worship", "miracle", "passion", "victory", "peace"),
                description = "Recommended cinematic background music category"
            ),
            "recommendedTempo" to Schema.double(
                description = "Recommended speech tempo multiplier between 0.80 and 1.15"
            ),
            "recommendedPauseMs" to Schema.integer(
                description = "Recommended pause duration between verses in milliseconds (550 to 1500)"
            ),
            "emotionalArc" to Schema.string(
                description = "Concise Indonesian narration direction note describing tone and pacing without altering Scripture text"
            ),
            "pronunciationNotes" to Schema.array(
                items = Schema.string(),
                description = "Indonesian phonetic pronunciation tips for Biblical names in this chapter"
            ),
            "audioRiskWarnings" to Schema.array(
                items = Schema.string(),
                description = "Potential audio/TTS pacing notes (e.g., long sentences or dialogue quotes)"
            )
        )
    )

    private fun createDirectionModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content {
                text(
                    """
                    Anda adalah Sutradara Audio Alkitab Sinematik berbahasa Indonesia.
                    Tugas Anda HANYA menghasilkan arahan gaya narasi, suasana musik latar, panduan pelafalan nama Alkitab,
                    dan deteksi potensi kendala audio. JANGAN pernah mengubah atau menulis ulang isi ayat Alkitab.
                    """.trimIndent()
                )
            },
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = directionSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryDirectionModel by lazy {
        createDirectionModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackDirectionModel by lazy {
        createDirectionModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamAssistantResponse(
        userMessage: String,
        historyEntities: List<ChatMessageEntity>,
        chapterReference: String,
        chapterVerses: List<BibleVerseEntity>,
        onStreamingText: (String) -> Unit
    ): String {
        val recentHistory = historyEntities.takeLast(10).map { msg ->
            content(if (msg.role == "user") "user" else "model") {
                text(msg.content)
            }
        }

        val excerpt = chapterVerses
            .filter { it.type == "content" }
            .take(15)
            .joinToString("\n") { "${it.verseNumber}. ${it.content}" }

        val enrichedPrompt = buildString {
            if (chapterReference.isNotBlank()) {
                appendLine("[Konteks Pasal Aktif: $chapterReference]")
                if (excerpt.isNotBlank()) {
                    appendLine("[Cuplikan Teks Resmi dari Database Lokal:]")
                    appendLine(excerpt)
                    appendLine("---")
                }
            }
            append(userMessage)
        }

        val fullText = runWithFallback(primaryAssistantModel, fallbackAssistantModel) { model ->
            val chat = model.startChat(history = recentHistory)
            val accumulated = StringBuilder()
            chat.sendMessageStream(enrichedPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onStreamingText(accumulated.toString())
                }
            }
            accumulated.toString()
        }

        if (fullText.isBlank()) {
            throw IllegalStateException("Layanan Google AI mengembalikan respons kosong.")
        }
        return fullText
    }

    suspend fun generateNarrationDirection(
        bookName: String,
        chapter: Int,
        translation: String,
        verses: List<BibleVerseEntity>
    ): NarrationDirectionSheet {
        val contentLines = verses
            .filter { it.type == "content" }
            .take(25)
            .joinToString("\n") { "Ayat ${it.verseNumber}: ${it.content}" }

        val prompt = """
            Analisis pasal Alkitab berikut ($bookName pasal $chapter, terjemahan ${translation.uppercase()}) untuk produksi narasi audio sinematik berbahasa Indonesia.
            Jangan ubah teks ayat. Berikan rekomendasi gaya narasi, suasana musik latar, tempo, jeda antarayat, panduan pelafalan nama-nama Alkitab, dan catatan risiko audio/jeda.

            $contentLines
        """.trimIndent()

        val jsonString = runWithFallback(primaryDirectionModel, fallbackDirectionModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Gemini AI tidak mengembalikan arahan narasi JSON.")
        }

        val json = JSONObject(jsonString)
        val style = NarrationStyle.fromId(json.optString("recommendedStyle", "CINEMATIC"))
        val mood = CinematicMood.fromId(json.optString("recommendedMood", "worship"))
        val tempo = json.optDouble("recommendedTempo", 0.94).toFloat().coerceIn(0.75f, 1.25f)
        val pauseMs = json.optLong("recommendedPauseMs", style.defaultPauseMs).coerceIn(450L, 1800L)
        val emotionalArc = json.optString("emotionalArc", "Bacakan dengan intonasi hangat, khidmat, dan jeda alami antarayat.")

        val pronunciationList = json.optJSONArray("pronunciationNotes")?.let { arr ->
            (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
        }.orEmpty()

        val riskList = json.optJSONArray("audioRiskWarnings")?.let { arr ->
            (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
        }.orEmpty()

        return NarrationDirectionSheet(
            recommendedStyle = style,
            recommendedMood = mood,
            recommendedTempo = tempo,
            recommendedPauseMs = pauseMs,
            emotionalArc = emotionalArc,
            pronunciationNotes = pronunciationList,
            audioRiskWarnings = riskList
        )
    }

    private val curatedPackSchema = Schema.obj(
        properties = mapOf(
            "packTitle" to Schema.string(description = "Short Indonesian title for this curated offline audio pack"),
            "rationale" to Schema.string(description = "Brief explanation of why these chapters fit the topic"),
            "recommendedMood" to Schema.enumeration(
                values = listOf("creation", "worship", "miracle", "passion", "victory", "peace")
            ),
            "chapters" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "bookAbbr" to Schema.string(description = "Standard Indonesian abbreviation e.g. Kej, Mzm, Yoh, Rm, Flp, Yes, Ams, Mat, Why"),
                        "chapter" to Schema.integer(description = "Valid chapter number in that book")
                    )
                ),
                description = "3 to 5 Bible chapters to batch-generate for offline listening"
            )
        )
    )

    private fun createPackModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = curatedPackSchema
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )

    private val primaryPackModel by lazy { createPackModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackPackModel by lazy { createPackModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    suspend fun recommendOfflineAudioPack(topic: String): CuratedAudioPackPlan {
        val prompt = """
            Rekomendasikan 3 sampai 4 pasal Alkitab paling tepat untuk paket dengar offline bertema: "$topic".
            Gunakan singkatan kitab Indonesia resmi (misalnya: Kej, Kel, Mzm, Ams, Yes, Mat, Mrk, Luk, Yoh, Rm, 1Kor, Ef, Flp, Why).
            Pastikan nomor pasal valid sesuai kanon Alkitab.
        """.trimIndent()

        val jsonString = runWithFallback(primaryPackModel, fallbackPackModel) { model ->
            val buf = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buf.append(chunk.text.orEmpty())
            }
            buf.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Gemini AI tidak mengembalikan daftar paket audio.")
        }

        val json = JSONObject(jsonString)
        val title = json.optString("packTitle", "Paket Audio $topic")
        val rationale = json.optString("rationale", "")
        val mood = CinematicMood.fromId(json.optString("recommendedMood", "worship"))
        val arr = json.optJSONArray("chapters")
        val items = mutableListOf<Pair<String, Int>>()
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val abbr = obj.optString("bookAbbr", "").trim()
                val ch = obj.optInt("chapter", 1)
                if (abbr.isNotBlank() && ch > 0) {
                    items.add(abbr to ch)
                }
            }
        }
        return CuratedAudioPackPlan(title = title, rationale = rationale, mood = mood, chapters = items)
    }
}

data class CuratedAudioPackPlan(
    val title: String,
    val rationale: String,
    val mood: CinematicMood,
    val chapters: List<Pair<String, Int>>
)
