package com.example.audio

import com.example.data.local.VerseTimestamp
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

data class VerseAudioSegment(
    val verseNumber: Int,
    val wavFile: File,
    val pauseAfterMs: Long
)

data class MergedChapterAudio(
    val outputFile: File,
    val totalDurationMs: Long,
    val fileSizeBytes: Long,
    val timestamps: List<VerseTimestamp>
)

private data class ParsedWavData(
    val sampleRate: Int,
    val channels: Int,
    val bitsPerSample: Int,
    val pcmBytes: ByteArray
)

/**
 * Merges ordered per-verse WAV segments synthesized by Android TTS into a single continuous
 * chapter WAV file with configured inter-verse silence pauses, producing exact millisecond
 * timestamps for synchronized verse highlighting during Media3 playback.
 */
object WavAudioMerger {

    fun mergeSegments(
        segments: List<VerseAudioSegment>,
        outputFile: File
    ): MergedChapterAudio {
        require(segments.isNotEmpty()) { "Tidak ada segmen audio ayat untuk digabungkan." }

        val parsedList = segments.mapNotNull { seg ->
            if (seg.wavFile.exists() && seg.wavFile.length() > 44) {
                seg to readWav(seg.wavFile)
            } else {
                null
            }
        }
        require(parsedList.isNotEmpty()) { "Semua berkas audio ayat kosong atau tidak valid." }

        val targetFormat = parsedList.first().second
        val sampleRate = targetFormat.sampleRate
        val channels = targetFormat.channels
        val bitsPerSample = targetFormat.bitsPerSample
        val bytesPerFrame = (channels * bitsPerSample) / 8
        val bytesPerMs = (sampleRate * bytesPerFrame) / 1000.0

        val pcmStream = ByteArrayOutputStream()
        val timestamps = mutableListOf<VerseTimestamp>()
        var cursorMs = 0L

        // Short cinematic intro breath (450ms silence) so background music can bloom before verse 1
        val introMs = 450L
        val introBytes = ((introMs * bytesPerMs).toInt() / bytesPerFrame) * bytesPerFrame
        if (introBytes > 0) {
            pcmStream.write(ByteArray(introBytes))
            cursorMs += introMs
        }

        for ((index, pair) in parsedList.withIndex()) {
            val (seg, wav) = pair
            val normalizedPcm = normalizePcm(wav, sampleRate, channels, bitsPerSample)
            val segDurationMs = ((normalizedPcm.size.toDouble() / bytesPerFrame) / sampleRate * 1000.0).toLong()

            val startMs = cursorMs
            pcmStream.write(normalizedPcm)
            cursorMs += segDurationMs
            val endMs = cursorMs

            timestamps.add(
                VerseTimestamp(
                    verseNumber = seg.verseNumber,
                    startMs = startMs,
                    endMs = endMs
                )
            )

            if (index < parsedList.lastIndex && seg.pauseAfterMs > 0L) {
                val pauseBytes = ((seg.pauseAfterMs * bytesPerMs).toInt() / bytesPerFrame) * bytesPerFrame
                if (pauseBytes > 0) {
                    pcmStream.write(ByteArray(pauseBytes))
                    cursorMs += seg.pauseAfterMs
                }
            }
        }

        // Gentle outro tail (700ms) for cinematic fade-out
        val outroMs = 700L
        val outroBytes = ((outroMs * bytesPerMs).toInt() / bytesPerFrame) * bytesPerFrame
        if (outroBytes > 0) {
            pcmStream.write(ByteArray(outroBytes))
            cursorMs += outroMs
        }

        val allPcm = pcmStream.toByteArray()
        outputFile.parentFile?.mkdirs()
        writeWav(outputFile, allPcm, sampleRate, channels, bitsPerSample)

        return MergedChapterAudio(
            outputFile = outputFile,
            totalDurationMs = cursorMs,
            fileSizeBytes = outputFile.length(),
            timestamps = timestamps
        )
    }

    private fun readWav(file: File): ParsedWavData {
        val bytes = FileInputStream(file).use { it.readBytes() }
        if (bytes.size < 44) return ParsedWavData(22050, 1, 16, ByteArray(0))

        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        var offset = 12 // skip RIFF + size + WAVE
        var sampleRate = 22050
        var channels = 1
        var bitsPerSample = 16
        var pcm = ByteArray(0)

        while (offset + 8 <= bytes.size) {
            val chunkId = String(bytes, offset, 4, Charsets.US_ASCII)
            val chunkSize = buf.getInt(offset + 4)
            val dataStart = offset + 8
            if (chunkSize < 0 || dataStart > bytes.size) break

            when (chunkId) {
                "fmt " -> {
                    if (dataStart + 16 <= bytes.size) {
                        channels = buf.getShort(dataStart + 2).toInt().coerceAtLeast(1)
                        sampleRate = buf.getInt(dataStart + 4).coerceAtLeast(8000)
                        bitsPerSample = buf.getShort(dataStart + 14).toInt().coerceAtLeast(8)
                    }
                }
                "data" -> {
                    val end = (dataStart + chunkSize).coerceAtMost(bytes.size)
                    pcm = bytes.copyOfRange(dataStart, end)
                    break
                }
            }
            offset = dataStart + chunkSize + (chunkSize and 1)
        }

        return ParsedWavData(sampleRate, channels, bitsPerSample, pcm)
    }

    private fun normalizePcm(
        wav: ParsedWavData,
        targetRate: Int,
        targetChannels: Int,
        targetBits: Int
    ): ByteArray {
        if (wav.sampleRate == targetRate && wav.channels == targetChannels && wav.bitsPerSample == targetBits) {
            return wav.pcmBytes
        }
        // Simple linear resampling & mono/stereo conversion for 16-bit PCM
        if (wav.bitsPerSample != 16 || targetBits != 16 || wav.pcmBytes.isEmpty()) {
            return wav.pcmBytes
        }
        val inBuf = ByteBuffer.wrap(wav.pcmBytes).order(ByteOrder.LITTLE_ENDIAN)
        val inFrames = wav.pcmBytes.size / (2 * wav.channels)
        val outFrames = ((inFrames.toLong() * targetRate) / wav.sampleRate).toInt().coerceAtLeast(1)
        val outBuf = ByteBuffer.allocate(outFrames * 2 * targetChannels).order(ByteOrder.LITTLE_ENDIAN)

        for (i in 0 until outFrames) {
            val srcPos = (i.toDouble() * wav.sampleRate / targetRate)
            val idx0 = srcPos.toInt().coerceIn(0, inFrames - 1)
            val sample = inBuf.getShort(idx0 * 2 * wav.channels)
            for (c in 0 until targetChannels) {
                outBuf.putShort(sample)
            }
        }
        return outBuf.array()
    }

    private fun writeWav(
        file: File,
        pcm: ByteArray,
        sampleRate: Int,
        channels: Int,
        bitsPerSample: Int
    ) {
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val blockAlign = channels * bitsPerSample / 8
        val riffSize = 36 + pcm.size

        BufferedOutputStream(FileOutputStream(file), 65536).use { out ->
            val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
            header.put("RIFF".toByteArray(Charsets.US_ASCII))
            header.putInt(riffSize)
            header.put("WAVE".toByteArray(Charsets.US_ASCII))
            header.put("fmt ".toByteArray(Charsets.US_ASCII))
            header.putInt(16)
            header.putShort(1)
            header.putShort(channels.toShort())
            header.putInt(sampleRate)
            header.putInt(byteRate)
            header.putShort(blockAlign.toShort())
            header.putShort(bitsPerSample.toShort())
            header.put("data".toByteArray(Charsets.US_ASCII))
            header.putInt(pcm.size)
            out.write(header.array())
            out.write(pcm)
        }
    }

    private val moshi = com.squareup.moshi.Moshi.Builder()
        .addLast(com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory())
        .build()

    private val timestampListAdapter = moshi.adapter<List<VerseTimestamp>>(
        com.squareup.moshi.Types.newParameterizedType(List::class.java, VerseTimestamp::class.java)
    )

    fun timestampsToJson(timestamps: List<VerseTimestamp>): String {
        return timestampListAdapter.toJson(timestamps)
    }

    fun timestampsFromJson(json: String): List<VerseTimestamp> {
        if (json.isBlank()) return emptyList()
        return runCatching { timestampListAdapter.fromJson(json).orEmpty() }.getOrDefault(emptyList())
    }
}
