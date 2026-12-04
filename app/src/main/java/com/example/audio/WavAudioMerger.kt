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
    val timestamps: List<VerseTimestamp>,
    val engineLabel: String = "TTS Lokal Indonesia"
)

private data class ParsedWavData(
    val sampleRate: Int,
    val channels: Int,
    val bitsPerSample: Int,
    val pcmBytes: ByteArray
)

/**
 * Merges ordered per-verse WAV segments synthesized by Gemini AI Voice and/or offline
 * Android TTS into a single continuous, studio-leveled chapter WAV file with configured
 * inter-verse silence pauses and millisecond timestamps for synchronized highlighting.
 */
object WavAudioMerger {

    private val SAMPLE_RATE_REGEX = Regex("(?:rate|samplerate)=(\\d+)", RegexOption.IGNORE_CASE)
    private val CHANNELS_REGEX = Regex("channels=(\\d+)", RegexOption.IGNORE_CASE)

    /**
     * Writes an audio payload returned by Gemini TTS (`audio/wav` or headerless `audio/L16` /
     * `audio/pcm` at 24kHz) into a standard 16-bit little-endian PCM WAV file.
     */
    fun writeAudioPartToWav(
        audioBytes: ByteArray,
        mimeType: String,
        outputFile: File
    ) {
        require(audioBytes.isNotEmpty()) { "Data audio kosong." }
        outputFile.parentFile?.mkdirs()

        val hasRiffHeader = audioBytes.size >= 44 &&
            audioBytes[0] == 'R'.code.toByte() &&
            audioBytes[1] == 'I'.code.toByte() &&
            audioBytes[2] == 'F'.code.toByte() &&
            audioBytes[3] == 'F'.code.toByte() &&
            audioBytes[8] == 'W'.code.toByte() &&
            audioBytes[9] == 'A'.code.toByte() &&
            audioBytes[10] == 'V'.code.toByte() &&
            audioBytes[11] == 'E'.code.toByte()

        if (hasRiffHeader) {
            FileOutputStream(outputFile).use { it.write(audioBytes) }
            return
        }

        val sampleRate = SAMPLE_RATE_REGEX.find(mimeType)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?.coerceIn(8000, 96000) ?: 24000
        val channels = CHANNELS_REGEX.find(mimeType)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?.coerceIn(1, 2) ?: 1

        val isExplicitBigEndian = mimeType.contains("endianness=big", ignoreCase = true) ||
            mimeType.contains("pcm_be", ignoreCase = true)

        val alignedSize = audioBytes.size and 1.inv()
        val pcmBytes = if (isExplicitBigEndian && alignedSize >= 2) {
            ByteArray(alignedSize).also { out ->
                var idx = 0
                while (idx < alignedSize) {
                    out[idx] = audioBytes[idx + 1]
                    out[idx + 1] = audioBytes[idx]
                    idx += 2
                }
            }
        } else if (alignedSize == audioBytes.size) {
            audioBytes
        } else {
            audioBytes.copyOf(alignedSize)
        }

        writeWav(
            file = outputFile,
            pcm = pcmBytes,
            sampleRate = sampleRate,
            channels = channels,
            bitsPerSample = 16
        )
    }

    fun mergeSegments(
        segments: List<VerseAudioSegment>,
        outputFile: File,
        engineLabel: String = "TTS Lokal Indonesia"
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
            val masteredPcm = masterSegmentPcm(normalizedPcm, sampleRate, channels, bitsPerSample)
            val segDurationMs = ((masteredPcm.size.toDouble() / bytesPerFrame) / sampleRate * 1000.0).toLong()

            val startMs = cursorMs
            pcmStream.write(masteredPcm)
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
            timestamps = timestamps,
            engineLabel = engineLabel
        )
    }

    private fun readWav(file: File): ParsedWavData {
        val bytes = FileInputStream(file).use { it.readBytes() }
        if (bytes.size < 44) return ParsedWavData(24000, 1, 16, ByteArray(0))

        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        var offset = 12 // skip RIFF + size + WAVE
        var sampleRate = 24000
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
        // Linear interpolation resampling & channel adaptation for 16-bit PCM
        if (wav.bitsPerSample != 16 || targetBits != 16 || wav.pcmBytes.isEmpty()) {
            return wav.pcmBytes
        }
        val inBuf = ByteBuffer.wrap(wav.pcmBytes).order(ByteOrder.LITTLE_ENDIAN)
        val inFrames = wav.pcmBytes.size / (2 * wav.channels)
        if (inFrames <= 0) return ByteArray(0)
        val outFrames = ((inFrames.toLong() * targetRate) / wav.sampleRate).toInt().coerceAtLeast(1)
        val outBuf = ByteBuffer.allocate(outFrames * 2 * targetChannels).order(ByteOrder.LITTLE_ENDIAN)

        for (i in 0 until outFrames) {
            val srcPos = (i.toDouble() * wav.sampleRate / targetRate)
            val idx0 = srcPos.toInt().coerceIn(0, inFrames - 1)
            val idx1 = (idx0 + 1).coerceIn(0, inFrames - 1)
            val frac = srcPos - idx0
            for (c in 0 until targetChannels) {
                val srcChan = c.coerceAtMost(wav.channels - 1)
                val s0 = inBuf.getShort((idx0 * wav.channels + srcChan) * 2).toDouble()
                val s1 = inBuf.getShort((idx1 * wav.channels + srcChan) * 2).toDouble()
                val interpolated = (s0 + (s1 - s0) * frac).toInt().coerceIn(-32768, 32767).toShort()
                outBuf.putShort(interpolated)
            }
        }
        return outBuf.array()
    }

    /**
     * Applies studio broadcast vocal-clarity mastering per verse segment:
     * - Removes DC offset
     * - ~90 Hz high-pass filter removes boxiness/mud so voice sits above warm string music
     * - Gentle ~3 kHz presence shelf sharpens vocal consonants & Indonesian vowel clarity ("Allah", "Tuhan")
     * - RMS-aware gain leveling + soft-knee limiting toward -1.5 dBFS headroom
     * - 10ms cosine fade-in and 15ms cosine fade-out so merged segments never click or pop
     */
    private fun masterSegmentPcm(
        pcmBytes: ByteArray,
        sampleRate: Int,
        channels: Int,
        bitsPerSample: Int
    ): ByteArray {
        if (bitsPerSample != 16 || pcmBytes.size < 4) return pcmBytes
        val safeChannels = channels.coerceAtLeast(1)
        val totalSamples = pcmBytes.size / 2
        val totalFrames = totalSamples / safeChannels
        if (totalFrames <= 0) return pcmBytes

        val inBuf = ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN)
        val samples = DoubleArray(totalSamples)
        var sum = 0.0
        for (i in 0 until totalSamples) {
            val v = inBuf.getShort(i * 2).toDouble()
            samples[i] = v
            sum += v
        }
        val dcOffset = sum / totalSamples

        // 1-pole high-pass (~90 Hz) + gentle upper-mid vocal presence shelf (~3.0 kHz)
        val dt = 1.0 / sampleRate.coerceAtLeast(8000)
        val hpRc = 1.0 / (2.0 * kotlin.math.PI * 90.0)
        val hpAlpha = hpRc / (hpRc + dt)
        val presenceRc = 1.0 / (2.0 * kotlin.math.PI * 2800.0)
        val presenceAlpha = dt / (presenceRc + dt)

        val hpPrevIn = DoubleArray(safeChannels)
        val hpPrevOut = DoubleArray(safeChannels)
        val lpPresence = DoubleArray(safeChannels)

        var peak = 0.0
        var sumSq = 0.0
        for (f in 0 until totalFrames) {
            for (c in 0 until safeChannels) {
                val idx = f * safeChannels + c
                val x = samples[idx] - dcOffset
                // High-pass clean vocal bottom end
                val hp = hpAlpha * (hpPrevOut[c] + x - hpPrevIn[c])
                hpPrevIn[c] = x
                hpPrevOut[c] = hp

                // Gentle +22% presence clarity boost on upper-mid speech frequencies
                lpPresence[c] += presenceAlpha * (hp - lpPresence[c])
                val highPart = hp - lpPresence[c]
                val clarified = hp + highPart * 0.24
                samples[idx] = clarified

                val absVal = kotlin.math.abs(clarified)
                if (absVal > peak) peak = absVal
                sumSq += clarified * clarified
            }
        }

        val rms = kotlin.math.sqrt(sumSq / totalSamples.coerceAtLeast(1))
        val targetPeak = 32767.0 * 0.85 // ~ -1.4 dBFS headroom
        val targetRms = 32767.0 * 0.21  // Clear conversational broadcast loudness
        val gain = if (peak > 450.0 && rms > 80.0) {
            val peakLimitedGain = targetPeak / peak
            val rmsGain = targetRms / rms
            kotlin.math.min(peakLimitedGain * 1.12, rmsGain).coerceIn(0.70, 3.0)
        } else {
            1.0
        }

        val fadeInFrames = ((sampleRate * 10) / 1000).coerceAtMost(totalFrames / 4)
        val fadeOutFrames = ((sampleRate * 15) / 1000).coerceAtMost(totalFrames / 4)

        val outBuf = ByteBuffer.allocate(totalSamples * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (f in 0 until totalFrames) {
            var env = 1.0
            if (f < fadeInFrames && fadeInFrames > 0) {
                val p = f.toDouble() / fadeInFrames
                env *= 0.5 - 0.5 * kotlin.math.cos(kotlin.math.PI * p)
            }
            val distFromEnd = totalFrames - 1 - f
            if (distFromEnd < fadeOutFrames && fadeOutFrames > 0) {
                val p = distFromEnd.toDouble() / fadeOutFrames
                env *= 0.5 - 0.5 * kotlin.math.cos(kotlin.math.PI * p)
            }
            for (c in 0 until safeChannels) {
                val idx = f * safeChannels + c
                val driven = samples[idx] * gain
                // Gentle soft-knee limiting above 82% full-scale so consonants never clip harshly
                val norm = driven / 32767.0
                val softSample = if (kotlin.math.abs(norm) > 0.82) {
                    kotlin.math.tanh(norm / 0.92) * 0.92 * 32767.0
                } else {
                    driven
                }
                val mastered = (softSample * env).toInt().coerceIn(-32767, 32767).toShort()
                outBuf.putShort(mastered)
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
