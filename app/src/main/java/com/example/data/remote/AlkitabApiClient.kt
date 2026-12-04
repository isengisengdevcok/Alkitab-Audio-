package com.example.data.remote

import com.example.domain.BibleBook
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import org.jsoup.Jsoup
import java.io.IOException
import java.util.concurrent.TimeUnit

data class ParsedVerse(
    val verse: Int,
    val type: String, // "title" or "content" — exact schema of sonnylazuardi/alkitab-api
    val content: String
)

data class FetchedChapter(
    val translation: String,
    val book: BibleBook,
    val chapter: Int,
    val verses: List<ParsedVerse>,
    val sourceName: String,
    val sourceUrl: String
)

/**
 * Integrates strictly with the architecture & schema of:
 * https://github.com/sonnylazuardi/alkitab-api
 *
 * 1. If a custom deployed `sonnylazuardi/alkitab-api` GraphQL endpoint is configured in Settings,
 *    queries `passages(version: <ver>, book: "<book>", chapter: <ch>) { verses { verse type content } }`.
 * 2. Otherwise (or on endpoint fallback), fetches directly from `alkitab-api`'s documented upstream
 *    source (`https://alkitab.mobi/<version>/<bookAbbr>/<chapter>/` — Alkitab Mobile SABDA / YLSA)
 *    and parses the exact HTML verse & perikop structure using Jsoup (Kotlin equivalent of Cheerio).
 *
 * Never uses AI to fabricate or modify Scripture text.
 */
class AlkitabApiClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .callTimeout(45, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .followRedirects(true)
        .build()
) {

    suspend fun fetchChapter(
        translation: String,
        book: BibleBook,
        chapter: Int,
        customGraphQlUrl: String = ""
    ): Result<FetchedChapter> = withContext(Dispatchers.IO) {
        val cleanUrl = customGraphQlUrl.trim()
        if (cleanUrl.isNotEmpty()) {
            val graphQlResult = retryWithBackoff(maxAttempts = 2) {
                fetchFromAlkitabApiGraphQl(cleanUrl, translation, book, chapter)
            }
            if (graphQlResult.isSuccess && graphQlResult.getOrNull()?.verses?.isNotEmpty() == true) {
                return@withContext graphQlResult
            }
        }

        retryWithBackoff(maxAttempts = 3) {
            fetchFromAlkitabMobiUpstream(translation, book, chapter)
        }
    }

    private suspend fun <T> retryWithBackoff(
        maxAttempts: Int,
        initialDelayMs: Long = 650L,
        block: () -> T
    ): Result<T> {
        var lastError: Throwable? = null
        var delayMs = initialDelayMs
        for (attempt in 1..maxAttempts) {
            val result = runCatching(block)
            if (result.isSuccess) return result
            lastError = result.exceptionOrNull()
            if (attempt < maxAttempts) {
                kotlinx.coroutines.delay(delayMs)
                delayMs = (delayMs * 2L).coerceAtMost(3_500L)
            }
        }
        return Result.failure(lastError ?: IOException("Gagal terhubung ke server Alkitab setelah $maxAttempts percobaan."))
    }

    private fun fetchFromAlkitabApiGraphQl(
        endpointUrl: String,
        translation: String,
        book: BibleBook,
        chapter: Int
    ): FetchedChapter {
        // Exact GraphQL query documented in sonnylazuardi/alkitab-api
        val safeVersion = translation.lowercase().filter { it.isLetterOrDigit() }
        val escapedBook = book.name.replace("\"", "\\\"")
        val graphqlQuery = """
            {
              passages(version: $safeVersion, book: "$escapedBook", chapter: $chapter) {
                verses {
                  verse
                  type
                  content
                }
              }
            }
        """.trimIndent()

        val escapedQuery = graphqlQuery
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
        val bodyJson = """{"query":"$escapedQuery"}"""
        val request = Request.Builder()
            .url(endpointUrl)
            .post(bodyJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .header("Accept", "application/json")
            .header("User-Agent", "GendevAudioBible/1.0 (Android)")
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("Alkitab API GraphQL error HTTP ${response.code}")
            }
            val rawBody = response.body?.string().orEmpty()
            val parsed = parseAlkitabApiGraphQlJson(rawBody)
            if (parsed.isEmpty()) {
                throw IOException("Respons Alkitab API GraphQL tidak berisi ayat untuk ${book.name} $chapter")
            }
            return FetchedChapter(
                translation = safeVersion,
                book = book,
                chapter = chapter,
                verses = parsed,
                sourceName = "sonnylazuardi/alkitab-api (GraphQL)",
                sourceUrl = endpointUrl
            )
        }
    }

    private fun fetchFromAlkitabMobiUpstream(
        translation: String,
        book: BibleBook,
        chapter: Int
    ): FetchedChapter {
        val safeVersion = translation.lowercase().filter { it.isLetterOrDigit() }
        val url = "https://alkitab.mobi/$safeVersion/${book.abbr}/$chapter/"
        val request = Request.Builder()
            .url(url)
            .get()
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) GendevAudioBible/1.0")
            .header("Accept", "text/html,application/xhtml+xml")
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("Gagal memuat ${book.name} $chapter dari alkitab.mobi (HTTP ${response.code})")
            }
            val html = response.body?.string().orEmpty()
            val parsed = parseAlkitabMobiHtml(html)
            if (parsed.isEmpty()) {
                throw IOException("Tidak ditemukan teks ayat pada halaman ${book.name} $chapter ($safeVersion).")
            }
            return FetchedChapter(
                translation = safeVersion,
                book = book,
                chapter = chapter,
                verses = parsed,
                sourceName = "Alkitab Mobile SABDA (via spesifikasi alkitab-api)",
                sourceUrl = url
            )
        }
    }

    companion object {
        private val moshi = com.squareup.moshi.Moshi.Builder()
            .addLast(com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory())
            .build()

        /**
         * Parses JSON returned by sonnylazuardi/alkitab-api GraphQL query:
         * { "data": { "passages": { "verses": [ { "verse": 1, "type": "content", "content": "..." } ] } } }
         */
        @Suppress("UNCHECKED_CAST")
        fun parseAlkitabApiGraphQlJson(jsonString: String): List<ParsedVerse> {
            val mapAdapter = moshi.adapter<Map<String, Any>>(
                com.squareup.moshi.Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
            )
            val root = runCatching { mapAdapter.fromJson(jsonString) }.getOrNull() ?: return emptyList()
            val data = root["data"] as? Map<String, Any> ?: return emptyList()
            val passages = data["passages"] as? Map<String, Any> ?: return emptyList()
            val versesList = passages["verses"] as? List<Map<String, Any>> ?: return emptyList()

            val results = mutableListOf<ParsedVerse>()
            for (obj in versesList) {
                val verseNum = (obj["verse"] as? Number)?.toInt() ?: 0
                val type = (obj["type"] as? String).orEmpty().ifBlank { "content" }
                val content = (obj["content"] as? String).orEmpty().trim()
                if (content.isNotBlank()) {
                    results.add(ParsedVerse(verse = verseNum, type = type, content = content))
                }
            }
            return results
        }

        /**
         * Parses HTML from https://alkitab.mobi/<version>/<book>/<chapter>/
         * mirroring the exact Cheerio scraping logic of sonnylazuardi/alkitab-api.
         */
        fun parseAlkitabMobiHtml(html: String): List<ParsedVerse> {
            val doc = Jsoup.parse(html)
            val results = mutableListOf<ParsedVerse>()
            val paragraphs = doc.select("p")
            var currentVerseNumber = 1

            for (p in paragraphs) {
                // Skip navigation/footer paragraphs
                if (p.hasClass("nav") || p.hasClass("footer") || p.selectFirst("a[href*='index.php']") != null) {
                    continue
                }

                // Perikop / section title handling (matching alkitab.mobi spans/classes)
                val titleSpan = p.selectFirst("span.paragraphtitle, span.style1, b")
                val refSpan = p.selectFirst("span.reftxt")

                if (refSpan != null) {
                    val verseDigits = refSpan.text().filter { it.isDigit() }.toIntOrNull()
                    if (verseDigits != null && verseDigits > 0) {
                        currentVerseNumber = verseDigits
                    }

                    // Clone paragraph and remove reference anchor so verse content remains verbatim
                    val clone = p.clone()
                    clone.select("span.reftxt").remove()
                    clone.select("a.reftxt").remove()
                    // Also check if a title span is nested inside the paragraph before the verse
                    val nestedTitle = clone.selectFirst("span.paragraphtitle")
                    if (nestedTitle != null) {
                        val titleText = nestedTitle.text().trim()
                        if (titleText.isNotEmpty()) {
                            results.add(ParsedVerse(verse = currentVerseNumber, type = "title", content = titleText))
                        }
                        nestedTitle.remove()
                    }

                    val contentSpan = clone.selectFirst("span[data-begin]")
                    val rawVerseText = (contentSpan?.text() ?: clone.text())
                        .replace(Regex("^\\s*\\d+\\s*"), "")
                        .replace(Regex("\\s+"), " ")
                        .trim()

                    if (rawVerseText.isNotBlank()) {
                        results.add(
                            ParsedVerse(
                                verse = currentVerseNumber,
                                type = "content",
                                content = rawVerseText
                            )
                        )
                    }
                } else if (titleSpan != null && p.select("a").isEmpty()) {
                    val titleText = titleSpan.text().trim()
                    // Exclude copyright / metadata banners from verse stream
                    if (
                        titleText.length in 3..140 &&
                        !titleText.contains("SABDA", ignoreCase = true) &&
                        !titleText.contains("alkitab.mobi", ignoreCase = true) &&
                        !titleText.contains("©") &&
                        !titleText.startsWith("Pasal", ignoreCase = true)
                    ) {
                        results.add(
                            ParsedVerse(
                                verse = currentVerseNumber,
                                type = "title",
                                content = titleText
                            )
                        )
                    }
                }
            }

            // Fallback selector for alternate alkitab.mobi div/table layouts
            if (results.none { it.type == "content" }) {
                val verseSpans = doc.select("span[data-begin]")
                for ((idx, span) in verseSpans.withIndex()) {
                    val text = span.text().replace(Regex("\\s+"), " ").trim()
                    if (text.isNotBlank()) {
                        results.add(ParsedVerse(verse = idx + 1, type = "content", content = text))
                    }
                }
            }

            return results
        }
    }
}
