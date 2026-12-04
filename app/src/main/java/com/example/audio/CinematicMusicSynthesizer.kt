package com.example.audio

import android.content.Context
import com.example.domain.CinematicMood
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Studio V3 Cinematic Film-Score Synthesizer:
 * Renders original, 100% royalty-free 22.05 kHz stereo 16-bit PCM orchestral & acoustic
 * soundtracks locally on-device for all 6 mood categories with thread-safe `Mutex` locking
 * and strict RIFF/WAVE integrity verification so ExoPlayer never reads partial or corrupt files.
 */
class CinematicMusicSynthesizer(private val context: Context) {

    private val synthMutex = Mutex()

    private val scoreDir: File by lazy {
        File(context.filesDir, "music_scores").apply { mkdirs() }
    }

    suspend fun getOrCreateScoreFile(mood: CinematicMood): File? = withContext(Dispatchers.Default) {
        if (mood == CinematicMood.NONE) return@withContext null

        synthMutex.withLock {
            // Remove any broken v1/v2 or stale temp files from prior builds/crashes
            scoreDir.listFiles { f ->
                f.name.startsWith("score_v1_") ||
                    f.name.startsWith("score_v2_") ||
                    f.name.endsWith(".tmp")
            }?.forEach { runCatching { it.delete() } }

            val target = File(scoreDir, "score_v3_${mood.id}.wav")
            val sampleRate = DEFAULT_SAMPLE_RATE
            val durationSec = DEFAULT_DURATION_SEC
            val expectedFileSize = 44L + sampleRate.toLong() * durationSec.toLong() * 4L

            if (isValidScoreWav(target, expectedFileSize)) {
                return@withLock target
            }

            // Delete corrupted or mismatched score before re-synthesizing
            if (target.exists()) {
                runCatching { target.delete() }
            }

            val (left, right) = renderMoodSamples(mood, sampleRate, durationSec)

            val tempFile = File(scoreDir, "score_v3_${mood.id}_${System.nanoTime()}.tmp")
            try {
                writeStereoWav16(tempFile, left, right, sampleRate)
                if (!isValidScoreWav(tempFile, expectedFileSize)) {
                    error("Berkas musik latar gagal lolos validasi WAV (${tempFile.length()} != $expectedFileSize)")
                }
                if (target.exists()) target.delete()
                if (!tempFile.renameTo(target)) {
                    tempFile.copyTo(target, overwrite = true)
                    tempFile.delete()
                }
                if (isValidScoreWav(target, expectedFileSize)) target else null
            } catch (t: Throwable) {
                runCatching { tempFile.delete() }
                runCatching { target.delete() }
                throw t
            }
        }
    }

    fun invalidateScoreFile(mood: CinematicMood) {
        if (mood == CinematicMood.NONE) return
        runCatching {
            File(scoreDir, "score_v3_${mood.id}.wav").delete()
        }
    }

    internal companion object {
        const val DEFAULT_SAMPLE_RATE = 22050
        const val DEFAULT_DURATION_SEC = 24

        fun isValidScoreWav(file: File, expectedFileSize: Long): Boolean {
            if (!file.exists() || !file.isFile || file.length() != expectedFileSize) return false
            return runCatching {
                val header = ByteArray(44)
                FileInputStream(file).use { input ->
                    if (input.read(header) != 44) return false
                }
                val riff = String(header, 0, 4, Charsets.US_ASCII)
                val wave = String(header, 8, 4, Charsets.US_ASCII)
                val fmt = String(header, 12, 4, Charsets.US_ASCII)
                val data = String(header, 36, 4, Charsets.US_ASCII)
                val buf = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
                val dataSize = buf.getInt(40).toLong()
                riff == "RIFF" && wave == "WAVE" && fmt == "fmt " && data == "data" &&
                    dataSize == expectedFileSize - 44L
            }.getOrDefault(false)
        }

        fun renderMoodSamples(
            mood: CinematicMood,
            sampleRate: Int = DEFAULT_SAMPLE_RATE,
            durationSec: Int = DEFAULT_DURATION_SEC
        ): Pair<FloatArray, FloatArray> {
            val totalFrames = sampleRate * durationSec
            val left = FloatArray(totalFrames)
            val right = FloatArray(totalFrames)

            when (mood) {
                CinematicMood.CREATION -> renderCreation(left, right, sampleRate)
                CinematicMood.WORSHIP -> renderWorship(left, right, sampleRate)
                CinematicMood.MIRACLE -> renderMiracle(left, right, sampleRate)
                CinematicMood.PASSION -> renderPassion(left, right, sampleRate)
                CinematicMood.VICTORY -> renderVictory(left, right, sampleRate)
                CinematicMood.PEACE -> renderPeace(left, right, sampleRate)
                CinematicMood.NONE -> return left to right
            }

            // Warm scoring-stage hall reverb + low-pass silk smoothing
            applyScoringStageReverbAndWarmth(left, right, sampleRate)
            // Soft analog saturation + consistent headroom
            applyWarmMastering(left, right, targetPeak = 0.80f)
            // 2.0-second seamless loop crossfade so repetition is completely invisible
            applySeamlessLoopCrossfade(left, right, (sampleRate * 2.0).toInt())

            return left to right
        }

        private fun renderCreation(left: FloatArray, right: FloatArray, sr: Int) {
            // Sweeping C-Lydian cinema score (Cadd9 - G/B - Fmaj7#11 - Cmaj7) + warm horn/cello melody
            val chords = listOf(
                listOf(65.41, 130.81, 196.00, 261.63, 293.66, 329.63),
                listOf(61.74, 123.47, 196.00, 293.66, 392.00, 493.88),
                listOf(87.31, 130.81, 174.61, 246.94, 329.63, 392.00),
                listOf(65.41, 130.81, 196.00, 246.94, 329.63, 392.00)
            )
            renderWarmStringEnsemble(left, right, sr, chords, shimmer = true, warmth = 0.72f, filterBaseHz = 720.0)
            val melody = listOf(
                261.63, 329.63, 392.00, 493.88,
                392.00, 440.00, 493.88, 587.33,
                523.25, 493.88, 440.00, 392.00,
                329.63, 392.00, 493.88, 392.00
            )
            addLyricalCelloFluteVoice(left, right, sr, melody, stepSec = 1.50, gain = 0.16f)
        }

        private fun renderWorship(left: FloatArray, right: FloatArray, sr: Int) {
            // Intimate worship: felt piano + warm G-major string choir (G - Em9 - Cmaj7 - D6sus4)
            val chords = listOf(
                listOf(98.00, 146.83, 196.00, 246.94, 293.66),
                listOf(82.41, 164.81, 246.94, 293.66, 369.99),
                listOf(65.41, 130.81, 196.00, 246.94, 329.63),
                listOf(73.42, 146.83, 220.00, 293.66, 392.00)
            )
            renderWarmStringEnsemble(left, right, sr, chords, shimmer = false, warmth = 0.56f, filterBaseHz = 620.0)
            val feltPiano = listOf(
                392.00, 493.88, 587.33, 493.88,
                329.63, 493.88, 587.33, 739.99,
                261.63, 392.00, 493.88, 659.25,
                293.66, 440.00, 587.33, 440.00
            )
            addExpressiveFeltPiano(left, right, sr, feltPiano, stepSec = 1.50, gain = 0.27f)
        }

        private fun renderMiracle(left: FloatArray, right: FloatArray, sr: Int) {
            // Luminous D-major wonder pad + crystal concert harp + hopeful upper strings
            val chords = listOf(
                listOf(73.42, 146.83, 220.00, 293.66, 369.99),
                listOf(110.00, 164.81, 220.00, 329.63, 440.00),
                listOf(123.47, 185.00, 246.94, 293.66, 369.99),
                listOf(98.00, 146.83, 196.00, 293.66, 369.99)
            )
            renderWarmStringEnsemble(left, right, sr, chords, shimmer = true, warmth = 0.62f, filterBaseHz = 780.0)
            val harp = listOf(
                587.33, 440.00, 369.99, 587.33,
                659.25, 554.37, 440.00, 659.25,
                739.99, 587.33, 493.88, 587.33,
                587.33, 493.88, 392.00, 493.88
            )
            addExpressiveFeltPiano(left, right, sr, harp, stepSec = 1.50, gain = 0.23f, brightHarp = true)
        }

        private fun renderPassion(left: FloatArray, right: FloatArray, sr: Int) {
            // Heartfelt A-minor emotional score (Am9 - Fmaj7 - Dm9 - Esus4->E) with singing cello voice
            val chords = listOf(
                listOf(55.00, 110.00, 164.81, 220.00, 246.94, 261.63),
                listOf(87.31, 130.81, 174.61, 261.63, 329.63),
                listOf(73.42, 146.83, 220.00, 261.63, 329.63),
                listOf(82.41, 123.47, 164.81, 220.00, 246.94)
            )
            renderWarmStringEnsemble(left, right, sr, chords, shimmer = false, warmth = 0.68f, filterBaseHz = 560.0)
            val tenderPiano = listOf(
                329.63, 261.63, 220.00, 246.94,
                349.23, 329.63, 261.63, 220.00,
                293.66, 261.63, 220.00, 293.66,
                329.63, 246.94, 220.00, 207.65
            )
            addExpressiveFeltPiano(left, right, sr, tenderPiano, stepSec = 1.50, gain = 0.24f)
            val soloCello = listOf(
                220.00, 246.94, 261.63, 220.00,
                174.61, 196.00, 220.00, 174.61
            )
            addLyricalCelloFluteVoice(left, right, sr, soloCello, stepSec = 3.0, gain = 0.14f)
        }

        private fun renderVictory(left: FloatArray, right: FloatArray, sr: Int) {
            // Noble Eb-major orchestral anthem (Eb - Bb/D - Cm7 - Abmaj7)
            val chords = listOf(
                listOf(77.78, 155.56, 233.08, 311.13, 392.00),
                listOf(73.42, 116.54, 174.61, 233.08, 349.23),
                listOf(65.41, 130.81, 196.00, 233.08, 311.13),
                listOf(103.83, 155.56, 207.65, 311.13, 392.00)
            )
            renderWarmStringEnsemble(left, right, sr, chords, shimmer = true, warmth = 0.76f, filterBaseHz = 820.0)
            val nobleTheme = listOf(
                311.13, 392.00, 466.16, 392.00,
                349.23, 466.16, 587.33, 466.16
            )
            addLyricalCelloFluteVoice(left, right, sr, nobleTheme, stepSec = 3.0, gain = 0.17f)
        }

        private fun renderPeace(left: FloatArray, right: FloatArray, sr: Int) {
            // Serene F-major breathing meditation pad for night prayer & rest
            val chords = listOf(
                listOf(87.31, 174.61, 261.63, 349.23),
                listOf(87.31, 196.00, 261.63, 392.00),
                listOf(116.54, 174.61, 261.63, 349.23),
                listOf(87.31, 174.61, 220.00, 349.23)
            )
            renderWarmStringEnsemble(left, right, sr, chords, shimmer = false, warmth = 0.50f, filterBaseHz = 480.0)
            val gentleDrops = listOf(
                523.25, 392.00, 440.00, 349.23,
                523.25, 440.00, 392.00, 349.23
            )
            addExpressiveFeltPiano(left, right, sr, gentleDrops, stepSec = 3.0, gain = 0.16f)
        }

        private fun renderWarmStringEnsemble(
            left: FloatArray,
            right: FloatArray,
            sr: Int,
            chords: List<List<Double>>,
            shimmer: Boolean,
            warmth: Float,
            filterBaseHz: Double
        ) {
            val total = left.size
            val segFrames = (total / chords.size).coerceAtLeast(1)
            val twoPi = 2.0 * PI

            var lpL = 0.0
            var lpR = 0.0

            for (i in 0 until total) {
                val t = i.toDouble() / sr
                val chordIdx = (i / segFrames).coerceAtMost(chords.lastIndex)
                val nextIdx = (chordIdx + 1) % chords.size
                val posInSeg = (i % segFrames).toDouble() / segFrames

                // Smooth cosine crossfade over the final 34% of each chord bar
                val blend = if (posInSeg > 0.66) {
                    val x = (posInSeg - 0.66) / 0.34
                    (0.5 - 0.5 * cos(x * PI)).toFloat()
                } else {
                    0f
                }

                // Organic stereo chorus breathing LFOs
                val lfoL = (0.85 + 0.15 * sin(twoPi * 0.11 * t)).toFloat()
                val lfoR = (0.85 + 0.15 * sin(twoPi * 0.11 * t + 1.05)).toFloat()

                val cur = synthEnsembleFrame(chords[chordIdx], t, shimmer)
                val nxt = if (blend > 0f) synthEnsembleFrame(chords[nextIdx], t, shimmer) else Pair(0f, 0f)

                val rawL = (cur.first * (1f - blend) + nxt.first * blend) * warmth * lfoL
                val rawR = (cur.second * (1f - blend) + nxt.second * blend) * warmth * lfoR

                // Dynamic low-pass sweep makes synthetic strings sound silky like real bowing
                val cutoff = filterBaseHz * (0.80 + 0.35 * (0.5 + 0.5 * sin(twoPi * 0.09 * t)))
                val alpha = (1.0 - exp(-twoPi * cutoff / sr)).coerceIn(0.02, 0.55)
                lpL += alpha * (rawL - lpL)
                lpR += alpha * (rawR - lpR)

                left[i] += lpL.toFloat()
                right[i] += lpR.toFloat()
            }
        }

        private fun synthEnsembleFrame(
            freqs: List<Double>,
            t: Double,
            shimmer: Boolean
        ): Pair<Float, Float> {
            val twoPi = 2.0 * PI
            var l = 0.0
            var r = 0.0
            val scale = 0.50 / freqs.size.coerceAtLeast(1)
            for ((idx, f) in freqs.withIndex()) {
                // Slow organic vibrato + dual chorus voices per note
                val vib = 1.0 + 0.0018 * sin(twoPi * (4.6 + idx * 0.15) * t + idx)
                val fL1 = f * vib * (1.0 - 0.0024)
                val fR1 = f * vib * (1.0 + 0.0024)
                val fL2 = f * (1.0 + 0.0011)
                val fR2 = f * (1.0 - 0.0011)

                val waveL = 0.56 * sin(twoPi * fL1 * t) +
                    0.26 * sin(twoPi * fL2 * t) +
                    0.12 * sin(twoPi * fL1 * 2.0 * t) +
                    0.06 * sin(twoPi * fL1 * 3.0 * t)
                val waveR = 0.56 * sin(twoPi * fR1 * t) +
                    0.26 * sin(twoPi * fR2 * t) +
                    0.12 * sin(twoPi * fR1 * 2.0 * t) +
                    0.06 * sin(twoPi * fR1 * 3.0 * t)

                val pan = 0.32 + 0.36 * (idx.toDouble() / (freqs.size - 1).coerceAtLeast(1))
                l += waveL * (1.1 - pan)
                r += waveR * (0.1 + pan)

                if (shimmer && idx >= freqs.size - 2) {
                    val shimEnv = 0.45 + 0.55 * sin(twoPi * 0.22 * t + idx * 0.8)
                    l += sin(twoPi * f * 2.0 * t) * 0.10 * shimEnv
                    r += sin(twoPi * f * 2.0 * t + 0.7) * 0.10 * shimEnv
                }
            }
            return (l * scale).toFloat() to (r * scale).toFloat()
        }

        private fun addExpressiveFeltPiano(
            left: FloatArray,
            right: FloatArray,
            sr: Int,
            notes: List<Double>,
            stepSec: Double,
            gain: Float,
            brightHarp: Boolean = false
        ) {
            val twoPi = 2.0 * PI
            val stepFrames = (stepSec * sr).toInt()
            val noteDurFrames = (stepSec * 2.6 * sr).toInt()

            for ((idx, freq) in notes.withIndex()) {
                // Subtle human rubato timing feel (±14ms) & velocity contour
                val microShift = (((idx * 37) % 13) - 6) * (sr / 450)
                val start = (idx * stepFrames + microShift).coerceAtLeast(0)
                val velocity = 0.84f + 0.16f * sin(idx * 0.9).toFloat()
                val pan = 0.36f + 0.28f * ((idx % 4) / 3f)

                for (n in 0 until noteDurFrames) {
                    val frame = start + n
                    if (frame >= left.size) break
                    val dt = n.toDouble() / sr
                    val attackTime = if (brightHarp) 0.014 else 0.028
                    val attack = (dt / attackTime).coerceAtMost(1.0)
                    val fundamentalDecay = exp(-dt * if (brightHarp) 1.55 else 1.15)
                    val upperDecay = exp(-dt * 4.2)

                    val body = sin(twoPi * freq * dt) * 0.72 * fundamentalDecay +
                        sin(twoPi * freq * 2.0 * dt) * (if (brightHarp) 0.24 else 0.19) * upperDecay +
                        sin(twoPi * freq * 3.0 * dt) * (if (brightHarp) 0.10 else 0.06) * upperDecay +
                        sin(twoPi * freq * 0.5 * dt) * 0.08 * exp(-dt * 2.2)

                    val sample = (body * attack).toFloat() * gain * velocity
                    left[frame] += sample * (1f - pan) * 1.35f
                    right[frame] += sample * pan * 1.35f
                }
            }
        }

        private fun addLyricalCelloFluteVoice(
            left: FloatArray,
            right: FloatArray,
            sr: Int,
            notes: List<Double>,
            stepSec: Double,
            gain: Float
        ) {
            val twoPi = 2.0 * PI
            val stepFrames = (stepSec * sr).toInt()
            val durFrames = (stepSec * 1.25 * sr).toInt()

            for ((idx, freq) in notes.withIndex()) {
                val start = idx * stepFrames
                val pan = if (idx % 2 == 0) 0.44f else 0.56f
                for (n in 0 until durFrames) {
                    val frame = start + n
                    if (frame >= left.size) break
                    val dt = n.toDouble() / sr
                    val progress = n.toDouble() / durFrames
                    // Singing bow swell envelope
                    val swell = sin(PI * progress).coerceAtLeast(0.0)
                    val delayedVib = ((dt - 0.25).coerceIn(0.0, 0.5) / 0.5)
                    val vibrato = 1.0 + 0.0045 * delayedVib * sin(twoPi * 5.1 * dt)
                    val f = freq * vibrato

                    val tone = (0.68 * sin(twoPi * f * dt) +
                        0.22 * sin(twoPi * f * 2.0 * dt) +
                        0.10 * sin(twoPi * f * 3.0 * dt))
                    val sample = (tone * swell * swell).toFloat() * gain
                    left[frame] += sample * (1f - pan) * 1.25f
                    right[frame] += sample * pan * 1.25f
                }
            }
        }

        /**
         * Warm stereo concert-hall diffusion matrix (4 cross-coupled damped delay taps)
         * so piano/harp/strings sit naturally in a resonant cinema space.
         */
        private fun applyScoringStageReverbAndWarmth(left: FloatArray, right: FloatArray, sr: Int) {
            val tap1 = (0.029 * sr).toInt()
            val tap2 = (0.047 * sr).toInt()
            val tap3 = (0.071 * sr).toInt()
            val tap4 = (0.103 * sr).toInt()
            val wetL = FloatArray(left.size)
            val wetR = FloatArray(right.size)

            var dampL = 0f
            var dampR = 0f
            for (i in left.indices) {
                val r1 = if (i >= tap1) left[i - tap1] * 0.42f else 0f
                val r2 = if (i >= tap2) right[i - tap2] * 0.34f else 0f
                val r3 = if (i >= tap3) left[i - tap3] * 0.26f else 0f
                val r4 = if (i >= tap4) right[i - tap4] * 0.20f else 0f

                val l1 = if (i >= tap1) right[i - tap1] * 0.42f else 0f
                val l2 = if (i >= tap2) left[i - tap2] * 0.34f else 0f
                val l3 = if (i >= tap3) right[i - tap3] * 0.26f else 0f
                val l4 = if (i >= tap4) left[i - tap4] * 0.20f else 0f

                val inWetL = r1 + r2 + r3 + r4 + (if (i >= tap3) wetR[i - tap3] * 0.34f else 0f)
                val inWetR = l1 + l2 + l3 + l4 + (if (i >= tap3) wetL[i - tap3] * 0.34f else 0f)

                // Warm high-frequency hall damping
                dampL = dampL * 0.58f + inWetL * 0.42f
                dampR = dampR * 0.58f + inWetR * 0.42f
                wetL[i] = dampL
                wetR[i] = dampR
            }

            for (i in left.indices) {
                left[i] = left[i] * 0.78f + wetL[i] * 0.32f
                right[i] = right[i] * 0.78f + wetR[i] * 0.32f
            }
        }

        private fun applyWarmMastering(left: FloatArray, right: FloatArray, targetPeak: Float) {
            var peak = 0.001f
            for (i in left.indices) {
                val al = abs(left[i])
                val ar = abs(right[i])
                if (al > peak) peak = al
                if (ar > peak) peak = ar
            }
            val normGain = (targetPeak / peak).coerceIn(0.3f, 2.2f)
            for (i in left.indices) {
                left[i] = tanh((left[i] * normGain * 1.15).toDouble()).toFloat() * 0.88f
                right[i] = tanh((right[i] * normGain * 1.15).toDouble()).toFloat() * 0.88f
            }
        }

        private fun applySeamlessLoopCrossfade(left: FloatArray, right: FloatArray, fadeFrames: Int) {
            val n = left.size
            val f = fadeFrames.coerceAtMost(n / 4)
            for (i in 0 until f) {
                val ratio = (0.5 - 0.5 * cos(PI * i / f)).toFloat()
                val tailIdx = n - f + i
                left[i] = left[i] * ratio + left[tailIdx] * (1f - ratio)
                right[i] = right[i] * ratio + right[tailIdx] * (1f - ratio)
            }
        }

        internal fun writeStereoWav16(file: File, left: FloatArray, right: FloatArray, sampleRate: Int) {
            val numFrames = left.size
            val channels = 2
            val bitsPerSample = 16
            val byteRate = sampleRate * channels * bitsPerSample / 8
            val dataSize = numFrames * channels * 2
            val riffSize = 36 + dataSize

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
                header.putShort((channels * bitsPerSample / 8).toShort())
                header.putShort(bitsPerSample.toShort())
                header.put("data".toByteArray(Charsets.US_ASCII))
                header.putInt(dataSize)
                out.write(header.array())

                val pcmBuf = ByteBuffer.allocate(4096).order(ByteOrder.LITTLE_ENDIAN)
                for (i in 0 until numFrames) {
                    val l = (left[i].coerceIn(-0.95f, 0.95f) * 32767f).toInt().toShort()
                    val r = (right[i].coerceIn(-0.95f, 0.95f) * 32767f).toInt().toShort()
                    if (pcmBuf.remaining() < 4) {
                        out.write(pcmBuf.array(), 0, pcmBuf.position())
                        pcmBuf.clear()
                    }
                    pcmBuf.putShort(l)
                    pcmBuf.putShort(r)
                }
                if (pcmBuf.position() > 0) {
                    out.write(pcmBuf.array(), 0, pcmBuf.position())
                }
                out.flush()
            }
        }
    }
}
