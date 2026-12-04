package com.example.data.local

import android.content.Context
import android.util.Log
import com.example.domain.BibleCatalog
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val TAG = "BibleSeedLoader"
private const val SEED_ASSET_NAME = "bible_seed.json"

/**
 * Imports a pre-bundled Bible text JSON asset (`app/src/main/assets/bible_seed.json`) into Room SQLite
 * on first launch if present (for example, when packaging a Public Domain or licensed Indonesian Bible
 * dataset directly inside the APK).
 *
 * Expected JSON format:
 * {
 *   "translation": "tb",
 *   "sourceName": "Bundled Offline Bible",
 *   "chapters": [
 *     {
 *       "bookAbbr": "Kej",
 *       "chapter": 1,
 *       "verses": [
 *         { "verse": 1, "type": "content", "content": "..." }
 *       ]
 *     }
 *   ]
 * }
 */
object BundledBibleSeedLoader {

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    @Suppress("UNCHECKED_CAST")
    suspend fun importIfPresent(context: Context, bibleDao: BibleDao): Int = withContext(Dispatchers.IO) {
        val assetList = runCatching { context.assets.list("")?.toList().orEmpty() }.getOrDefault(emptyList())
        if (SEED_ASSET_NAME !in assetList) return@withContext 0

        runCatching {
            val rawJson = context.assets.open(SEED_ASSET_NAME).bufferedReader().use { it.readText() }
            val mapType = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
            val root = moshi.adapter<Map<String, Any>>(mapType).fromJson(rawJson) ?: return@withContext 0
            val translation = (root["translation"] as? String)?.lowercase()?.ifBlank { "tb" } ?: "tb"
            val sourceName = (root["sourceName"] as? String)?.ifBlank { "Bundled Offline Bible" } ?: "Bundled Offline Bible"
            val chapters = root["chapters"] as? List<Map<String, Any>> ?: return@withContext 0

            var importedCount = 0
            val now = System.currentTimeMillis()
            val sourceUrl = "asset://$SEED_ASSET_NAME"
            for (chObj in chapters) {
                val bookAbbr = (chObj["bookAbbr"] as? String).orEmpty()
                val chapter = (chObj["chapter"] as? Number)?.toInt() ?: continue
                val book = BibleCatalog.findByAbbr(bookAbbr)
                val chapterId = "$translation:${book.abbr}:$chapter"
                if (bibleDao.isChapterSynced(chapterId)) continue

                val rawVerses = chObj["verses"] as? List<Map<String, Any>> ?: continue
                if (rawVerses.isEmpty()) continue

                val entities = rawVerses.mapIndexedNotNull { idx, v ->
                    val content = (v["content"] as? String)?.trim().orEmpty()
                    if (content.isBlank()) return@mapIndexedNotNull null
                    val verseNum = (v["verse"] as? Number)?.toInt() ?: (idx + 1)
                    val type = (v["type"] as? String)?.ifBlank { "content" } ?: "content"
                    BibleVerseEntity(
                        translation = translation,
                        bookAbbr = book.abbr,
                        bookName = book.name,
                        chapter = chapter,
                        sortOrder = idx,
                        verseNumber = verseNum,
                        type = type,
                        content = content,
                        sourceUrl = sourceUrl,
                        syncedAt = now
                    )
                }
                if (entities.isNotEmpty()) {
                    val chapterMeta = SyncedChapterEntity(
                        id = chapterId,
                        translation = translation,
                        bookAbbr = book.abbr,
                        bookName = book.name,
                        chapter = chapter,
                        verseCount = entities.count { it.type == "content" },
                        sourceName = sourceName,
                        sourceUrl = sourceUrl,
                        syncedAt = now
                    )
                    bibleDao.replaceChapter(chapterMeta, entities)
                    importedCount++
                }
            }
            Log.i(TAG, "Imported $importedCount bundled chapters from $SEED_ASSET_NAME")
            importedCount
        }.onFailure { e ->
            Log.w(TAG, "Bundled seed import skipped: ${e.localizedMessage}")
        }.getOrDefault(0)
    }
}
