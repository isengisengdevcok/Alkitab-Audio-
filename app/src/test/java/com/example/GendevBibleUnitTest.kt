package com.example

import com.example.audio.VerseAudioSegment
import com.example.audio.WavAudioMerger
import com.example.data.remote.AlkitabApiClient
import com.example.domain.BibleCatalog
import com.example.domain.Testament
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files

class GendevBibleUnitTest {

    @Test
    fun bibleCatalogHasCanonical66BooksAnd1189Chapters() {
        assertEquals(66, BibleCatalog.books.size)
        assertEquals(39, BibleCatalog.books.count { it.testament == Testament.OLD })
        assertEquals(27, BibleCatalog.books.count { it.testament == Testament.NEW })
        assertEquals(1189, BibleCatalog.totalChapters)

        // Verify cross-book navigation (Genesis 50 -> Exodus 1)
        val next = BibleCatalog.nextChapter("Kej", 50)
        assertNotNull(next)
        assertEquals("Kel", next?.first?.abbr)
        assertEquals(1, next?.second)
    }

    @Test
    fun parseAlkitabApiGraphQlJsonPreservesExactSchema() {
        val sampleJson = """
            {
              "data": {
                "passages": {
                  "verses": [
                    { "verse": 1, "type": "title", "content": "TUHAN, gembalaku yang baik" },
                    { "verse": 1, "type": "content", "content": "Mazmur Daud. TUHAN adalah gembalaku, takkan kekurangan aku." },
                    { "verse": 2, "type": "content", "content": "Ia membaringkan aku di padang yang berumput hijau." }
                  ]
                }
              }
            }
        """.trimIndent()

        val parsed = AlkitabApiClient.parseAlkitabApiGraphQlJson(sampleJson)
        assertEquals(3, parsed.size)
        assertEquals("title", parsed[0].type)
        assertEquals("TUHAN, gembalaku yang baik", parsed[0].content)
        assertEquals(1, parsed[1].verse)
        assertEquals("content", parsed[1].type)
        assertEquals(2, parsed[2].verse)
    }

    @Test
    fun parseAlkitabMobiHtmlPreservesVerbatimTextAndTitles() {
        val sampleHtml = """
            <html><body>
              <p><span class="style1">TUHAN, gembalaku yang baik</span></p>
              <p><span class="reftxt"><a href="#">1</a></span> <span data-begin="1">Mazmur Daud. TUHAN adalah gembalaku, takkan kekurangan aku.</span></p>
              <p><span class="reftxt"><a href="#">2</a></span> <span data-begin="2">Ia membaringkan aku di padang yang berumput hijau.</span></p>
            </body></html>
        """.trimIndent()

        val parsed = AlkitabApiClient.parseAlkitabMobiHtml(sampleHtml)
        assertTrue(parsed.any { it.type == "title" && it.content == "TUHAN, gembalaku yang baik" })
        val contentVerses = parsed.filter { it.type == "content" }
        assertEquals(2, contentVerses.size)
        assertEquals(1, contentVerses[0].verse)
        assertEquals("Mazmur Daud. TUHAN adalah gembalaku, takkan kekurangan aku.", contentVerses[0].content)
        assertEquals(2, contentVerses[1].verse)
    }

    @Test
    fun wavAudioMergerConcatenatesSegmentsAndTracksTimestamps() {
        val tmpDir = Files.createTempDirectory("gendev_wav_test").toFile()
        try {
            val seg1 = File(tmpDir, "v1.wav").also { writeTestMonoWav(it, durationMs = 500) }
            val seg2 = File(tmpDir, "v2.wav").also { writeTestMonoWav(it, durationMs = 600) }
            val outFile = File(tmpDir, "chapter.wav")

            val merged = WavAudioMerger.mergeSegments(
                segments = listOf(
                    VerseAudioSegment(verseNumber = 1, wavFile = seg1, pauseAfterMs = 400L),
                    VerseAudioSegment(verseNumber = 2, wavFile = seg2, pauseAfterMs = 400L)
                ),
                outputFile = outFile
            )

            assertTrue(outFile.exists())
            assertTrue(merged.fileSizeBytes > 44L)
            assertEquals(2, merged.timestamps.size)
            assertEquals(1, merged.timestamps[0].verseNumber)
            assertEquals(2, merged.timestamps[1].verseNumber)
            assertTrue(merged.timestamps[1].startMs >= merged.timestamps[0].endMs + 350L)

            val json = WavAudioMerger.timestampsToJson(merged.timestamps)
            val restored = WavAudioMerger.timestampsFromJson(json)
            assertEquals(merged.timestamps, restored)
        } finally {
            tmpDir.deleteRecursively()
        }
    }

    private fun writeTestMonoWav(file: File, sampleRate: Int = 16000, durationMs: Int = 500) {
        val frames = (sampleRate * durationMs) / 1000
        val dataSize = frames * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1)
            putShort(1)
            putInt(sampleRate)
            putInt(sampleRate * 2)
            putShort(2)
            putShort(16)
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }
        FileOutputStream(file).use { out ->
            out.write(header.array())
            out.write(ByteArray(dataSize))
        }
    }

    @Test
    fun parseChapterAudioFileNameRecoversMetadataAfterApkUpgrade() {
        val parsed = com.example.viewmodel.GendevBibleViewModel.parseChapterAudioFileName("tb_Mat_6_daniel_male.wav")
        assertNotNull(parsed)
        assertEquals("tb", parsed?.translation)
        assertEquals("Mat", parsed?.bookAbbr)
        assertEquals(6, parsed?.chapter)
        assertEquals("daniel_male", parsed?.narratorId)

        assertEquals(null, com.example.viewmodel.GendevBibleViewModel.parseChapterAudioFileName("invalid.mp3"))
    }

    @Test
    fun sleepTimerDurationFormattingIsAccurate() {
        assertEquals("15:00", com.example.viewmodel.GendevBibleViewModel.formatDuration(15 * 60_000L))
        assertEquals("00:05", com.example.viewmodel.GendevBibleViewModel.formatDuration(5_000L))
        assertEquals("00:00", com.example.viewmodel.GendevBibleViewModel.formatDuration(-100L))
    }

    @Test
    @Suppress("UNCHECKED_CAST")
    fun bundledBibleSeedContainsAll66BooksAnd1189Chapters() {
        val assetFile = listOf(
            File("src/main/assets/bible_seed.json.gz"),
            File("app/src/main/assets/bible_seed.json.gz")
        ).firstOrNull { it.exists() }
        assertNotNull("bible_seed.json.gz asset must exist in APK assets", assetFile)

        val jsonText = java.util.zip.GZIPInputStream(assetFile!!.inputStream()).bufferedReader(Charsets.UTF_8).use {
            it.readText()
        }
        val moshi = com.squareup.moshi.Moshi.Builder()
            .addLast(com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory())
            .build()
        val type = com.squareup.moshi.Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
        val root = moshi.adapter<Map<String, Any>>(type).fromJson(jsonText)
        assertNotNull(root)
        assertEquals("tb", root!!["translation"])
        val chapters = root["chapters"] as List<Map<String, Any>>
        assertEquals(BibleCatalog.totalChapters, chapters.size)
        val firstChapterVerses = chapters.first()["verses"] as List<Map<String, Any>>
        assertTrue(firstChapterVerses.size >= 31)
    }

    @Test
    fun pronunciationHelperNormalizesDivineNamesWithoutChangingWords() {
        val verbatim = "Pada mulanya ALLAH menciptakan langit dan bumi; TUHAN ALLAH berfirman: \"Jadilah terang… HALELUYA!\""
        val spoken = com.example.audio.IndonesianPronunciationHelper.prepareSpokenScripture(verbatim)

        assertTrue(spoken.contains("Allah menciptakan"))
        assertTrue(spoken.contains("Tuhan Allah berfirman"))
        assertTrue(spoken.contains("Haleluya!"))
        assertTrue(!spoken.contains("ALLAH"))
        assertTrue(!spoken.contains("TUHAN"))
        assertTrue(!spoken.contains("HALELUYA"))

        val styleMale = com.example.audio.IndonesianPronunciationHelper.buildCinematicSpeechStyle(
            narrator = com.example.domain.NarratorProfile.MALE_DANIEL,
            style = com.example.domain.NarrationStyle.CINEMATIC,
            mood = com.example.domain.CinematicMood.CREATION
        )
        assertTrue(styleMale.contains("id-ID"))
        assertTrue(styleMale.contains("Al-lah"))
        assertTrue(styleMale.contains("film", ignoreCase = true))
    }

    @Test
    fun wavAudioMergerWritesGeminiRawPcmAndResamplesMixedRates() {
        val tmpDir = Files.createTempDirectory("gendev_pcm_mix_test").toFile()
        try {
            // Raw 24kHz mono 16-bit PCM (0.4s)
            val rawPcmFrames = (24000 * 4) / 10
            val rawBytes = ByteBuffer.allocate(rawPcmFrames * 2).order(ByteOrder.LITTLE_ENDIAN).apply {
                for (i in 0 until rawPcmFrames) {
                    putShort((kotlin.math.sin(2.0 * kotlin.math.PI * 440.0 * i / 24000.0) * 12000).toInt().toShort())
                }
            }.array()
            val geminiSeg = File(tmpDir, "gemini_v1.wav")
            WavAudioMerger.writeAudioPartToWav(rawBytes, "audio/L16;codec=pcm;rate=24000", geminiSeg)
            assertTrue(geminiSeg.exists())
            assertEquals((44 + rawBytes.size).toLong(), geminiSeg.length())

            // Fallback offline 16kHz segment
            val fallbackSeg = File(tmpDir, "offline_v2.wav").also { writeTestMonoWav(it, sampleRate = 16000, durationMs = 400) }
            val outFile = File(tmpDir, "merged_hybrid.wav")
            val merged = WavAudioMerger.mergeSegments(
                segments = listOf(
                    VerseAudioSegment(1, geminiSeg, 350L),
                    VerseAudioSegment(2, fallbackSeg, 350L)
                ),
                outputFile = outFile,
                engineLabel = "Hybrid Test"
            )
            assertTrue(outFile.exists())
            assertEquals(2, merged.timestamps.size)
            assertEquals("Hybrid Test", merged.engineLabel)
            assertTrue(merged.totalDurationMs >= 1800L)
        } finally {
            tmpDir.deleteRecursively()
        }
    }

    @Test
    fun studioV3MusicSynthesizerProducesValidStereoWavAndRejectsCorruptFiles() {
        val tmpDir = Files.createTempDirectory("gendev_music_v3_test").toFile()
        try {
            val moods = com.example.domain.CinematicMood.entries.filter { it != com.example.domain.CinematicMood.NONE }
            val sr = 16000
            val durSec = 4
            val expectedBytes = 44L + sr.toLong() * durSec.toLong() * 4L

            for (mood in moods) {
                val (left, right) = com.example.audio.CinematicMusicSynthesizer.renderMoodSamples(
                    mood = mood,
                    sampleRate = sr,
                    durationSec = durSec
                )
                assertEquals(sr * durSec, left.size)
                assertEquals(sr * durSec, right.size)
                val maxAbs = maxOf(
                    left.maxOf { kotlin.math.abs(it) },
                    right.maxOf { kotlin.math.abs(it) }
                )
                assertTrue("Mood ${mood.id} should produce audible non-silent signal", maxAbs > 0.1f)
                assertTrue("Mood ${mood.id} should never clip above 0.98", maxAbs <= 0.98f)

                val wavFile = File(tmpDir, "score_v3_${mood.id}.wav")
                com.example.audio.CinematicMusicSynthesizer.writeStereoWav16(wavFile, left, right, sr)
                assertTrue(
                    "Written WAV for ${mood.id} must pass strict RIFF/WAVE size check",
                    com.example.audio.CinematicMusicSynthesizer.isValidScoreWav(wavFile, expectedBytes)
                )
            }

            // Verify truncated/corrupt files are rejected rather than crashing ExoPlayer
            val corruptFile = File(tmpDir, "corrupt.wav").apply { writeBytes(ByteArray(128)) }
            assertTrue(!com.example.audio.CinematicMusicSynthesizer.isValidScoreWav(corruptFile, expectedBytes))
        } finally {
            tmpDir.deleteRecursively()
        }
    }

    @Test
    fun dailyVerseOffsetIsDeterministicPerDayAndBoundedWhenRandomized() {
        val total = 15_000
        val dayOneA = com.example.data.repository.BibleRepository.computeVerseOffset(total, daySeed = 2026L * 400L + 10L, randomize = false)
        val dayOneB = com.example.data.repository.BibleRepository.computeVerseOffset(total, daySeed = 2026L * 400L + 10L, randomize = false)
        val dayTwo = com.example.data.repository.BibleRepository.computeVerseOffset(total, daySeed = 2026L * 400L + 11L, randomize = false)

        assertEquals(dayOneA, dayOneB)
        assertTrue(dayOneA in 0 until total)
        assertTrue(dayTwo in 0 until total)
        assertTrue(dayOneA != dayTwo)

        assertEquals(0, com.example.data.repository.BibleRepository.computeVerseOffset(1, daySeed = 99L, randomize = false))

        repeat(20) {
            val shuffled = com.example.data.repository.BibleRepository.computeVerseOffset(total, daySeed = 0L, randomize = true)
            assertTrue(shuffled in 0 until total)
        }
    }

    @Test
    fun allSixEmbeddedBackgroundMusicOggAssetsExistAndAreNonEmpty() {
        val moods = com.example.domain.CinematicMood.entries.filter { it != com.example.domain.CinematicMood.NONE }
        assertEquals(6, moods.size)
        for (mood in moods) {
            val assetFile = listOf(
                File("src/main/assets/music/score_${mood.id}.ogg"),
                File("app/src/main/assets/music/score_${mood.id}.ogg")
            ).firstOrNull { it.exists() }
            assertNotNull("Embedded score_${mood.id}.ogg must exist in assets/music", assetFile)
            assertTrue("score_${mood.id}.ogg must be non-empty", assetFile!!.length() > 16_000L)
        }
    }

    @Test
    fun audioTimelineEstimatorComputesMonotonicTimestampsForLiveTts() {
        val verses = listOf(
            com.example.data.local.BibleVerseEntity(
                translation = "tb",
                bookAbbr = "Mzm",
                bookName = "Mazmur",
                chapter = 23,
                sortOrder = 0,
                verseNumber = 1,
                type = "content",
                content = "TUHAN adalah gembalaku, takkan kekurangan aku.",
                sourceUrl = "local://tb/Mzm/23",
                syncedAt = 0L
            ),
            com.example.data.local.BibleVerseEntity(
                translation = "tb",
                bookAbbr = "Mzm",
                bookName = "Mazmur",
                chapter = 23,
                sortOrder = 1,
                verseNumber = 2,
                type = "content",
                content = "Ia membaringkan aku di padang yang berumput hijau, Ia membimbing aku ke air yang tenang;",
                sourceUrl = "local://tb/Mzm/23",
                syncedAt = 0L
            )
        )
        val (timestamps, totalMs) = com.example.audio.AudioTimelineEstimator.estimateChapterTimestamps(
            verses = verses,
            tempo = 0.95f,
            style = com.example.domain.NarrationStyle.CINEMATIC,
            interVersePauseMs = 850L
        )
        assertEquals(2, timestamps.size)
        assertEquals(1, timestamps[0].verseNumber)
        assertEquals(0L, timestamps[0].startMs)
        assertTrue(timestamps[0].endMs >= 1_200L)
        assertTrue(timestamps[1].startMs >= timestamps[0].endMs + 850L)
        assertEquals(timestamps[1].endMs, totalMs)
    }
}
