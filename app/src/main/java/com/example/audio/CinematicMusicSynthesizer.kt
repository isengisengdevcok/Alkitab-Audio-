package com.example.audio

import android.content.Context
import com.example.domain.CinematicMood
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Synthesizes original, 100% royalty-free stereo 16-bit PCM WAV cinematic instrumental
 * background scores locally on-device for each of the 6 mood categories.
 *
 * Cached in app internal storage (`filesDir/music_scores/`) so playback is instant and
 * works completely offline with zero copyright encumbrance.
 */
class CinematicMusicSynthesizer(private val context: Context) {

    private val scoreDir: File by lazy {
        File(context.filesDir, "music_scores").apply { mkdirs() }
    }

    suspend fun getOrCreateScoreFile(mood: CinematicMood): File? = withContext(Dispatchers.Default) {
        if (mood == CinematicMood.NONE) return@withContext null
        val target = File(scoreDir, "score_v1_${mood.id}.wav")
        if (target.exists() && target.length() > 44_100L) {
            return@withContext target
        }

        val sampleRate = 22050
        val durationSec = 24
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
            CinematicMood.NONE -> return@withContext null
        }

        // Seamless loop crossfade over 1.5 seconds so looping never clicks
        applySeamlessLoopCrossfade(left, right, (sampleRate * 1.5).toInt())

        val tempFile = File(scoreDir, "score_v1_${mood.id}.tmp")
        writeStereoWav16(tempFile, left, right, sampleRate)
        if (target.exists()) target.delete()
        tempFile.renameTo(target)
        target
    }

    private fun renderCreation(left: FloatArray, right: FloatArray, sr: Int) {
        // Majestic C-Lydian orchestral pad swell (C - G - D/F# - Cmaj7)
        val chords = listOf(
            listOf(65.41, 130.81, 196.00, 261.63, 329.63), // C2, C3, G3, C4, E4
            listOf(98.00, 146.83, 196.00, 293.66, 392.00), // G2, D3, G3, D4, G4
            listOf(87.31, 130.81, 196.00, 261.63, 329.63), // F2, C3, G3, C4, E4
            listOf(65.41, 130.81, 196.00, 246.94, 329.63)  // C2, C3, G3, B3, E4
        )
        renderOrchestralPad(left, right, sr, chords, shimmer = true, warmth = 0.72f)
    }

    private fun renderWorship(left: FloatArray, right: FloatArray, sr: Int) {
        // Warm felt piano arpeggio + gentle G-major string pad (G - Em7 - Cmaj7 - Dsus4)
        val chords = listOf(
            listOf(98.00, 196.00, 246.94, 293.66),  // G
            listOf(82.41, 164.81, 246.94, 293.66),  // Em7
            listOf(130.81, 196.00, 246.94, 329.63), // Cmaj7
            listOf(146.83, 220.00, 293.66, 392.00)  // Dsus4
        )
        renderOrchestralPad(left, right, sr, chords, shimmer = false, warmth = 0.55f)
        val arpeggio = listOf(
            392.00, 493.88, 587.33, 493.88,
            329.63, 493.88, 587.33, 493.88,
            261.63, 392.00, 493.88, 392.00,
            293.66, 440.00, 587.33, 440.00
        )
        addFeltPianoNotes(left, right, sr, arpeggio, stepSec = 1.5, gain = 0.24f)
    }

    private fun renderMiracle(left: FloatArray, right: FloatArray, sr: Int) {
        // Uplifting radiant D-major pad + crystalline harp tones
        val chords = listOf(
            listOf(73.42, 146.83, 220.00, 293.66, 369.99), // D
            listOf(110.00, 164.81, 220.00, 329.63, 440.00), // A
            listOf(123.47, 185.00, 246.94, 293.66, 369.99), // Bm
            listOf(98.00, 146.83, 196.00, 293.66, 369.99)   // Gmaj7
        )
        renderOrchestralPad(left, right, sr, chords, shimmer = true, warmth = 0.60f)
        val harp = listOf(
            587.33, 440.00, 369.99, 587.33,
            659.25, 554.37, 440.00, 659.25,
            739.99, 587.33, 493.88, 587.33,
            587.33, 493.88, 392.00, 493.88
        )
        addFeltPianoNotes(left, right, sr, harp, stepSec = 1.5, gain = 0.19f)
    }

    private fun renderPassion(left: FloatArray, right: FloatArray, sr: Int) {
        // Deep emotive A-minor strings + tender contemplative piano (Am - Fmaj7 - Dm9 - E7sus4)
        val chords = listOf(
            listOf(55.00, 110.00, 164.81, 220.00, 261.63), // Am
            listOf(87.31, 130.81, 174.61, 261.63, 329.63), // Fmaj7
            listOf(73.42, 146.83, 220.00, 261.63, 329.63), // Dm9
            listOf(82.41, 123.47, 164.81, 220.00, 246.94)  // Esus4
        )
        renderOrchestralPad(left, right, sr, chords, shimmer = false, warmth = 0.68f)
        val tender = listOf(
            329.63, 261.63, 220.00, 261.63,
            349.23, 329.63, 261.63, 220.00,
            293.66, 261.63, 220.00, 293.66,
            329.63, 246.94, 220.00, 246.94
        )
        addFeltPianoNotes(left, right, sr, tender, stepSec = 1.5, gain = 0.21f)
    }

    private fun renderVictory(left: FloatArray, right: FloatArray, sr: Int) {
        // Triumphant Eb-major noble brass-warm orchestral chords (Eb - Bb - Cm - Ab)
        val chords = listOf(
            listOf(77.78, 155.56, 233.08, 311.13, 392.00), // Eb
            listOf(116.54, 174.61, 233.08, 293.66, 349.23), // Bb
            listOf(65.41, 130.81, 196.00, 233.08, 311.13), // Cm7
            listOf(103.83, 155.56, 207.65, 311.13, 392.00)  // Abmaj7
        )
        renderOrchestralPad(left, right, sr, chords, shimmer = true, warmth = 0.78f)
    }

    private fun renderPeace(left: FloatArray, right: FloatArray, sr: Int) {
        // Ultra-calm F-major pentatonic breathing ambient drone for prayer and rest
        val chords = listOf(
            listOf(87.31, 174.61, 261.63, 349.23), // F
            listOf(87.31, 196.00, 261.63, 392.00), // Fadd9
            listOf(116.54, 174.61, 261.63, 349.23), // Bbmaj7/F
            listOf(87.31, 174.61, 220.00, 349.23)  // F
        )
        renderOrchestralPad(left, right, sr, chords, shimmer = false, warmth = 0.45f)
    }

    private fun renderOrchestralPad(
        left: FloatArray,
        right: FloatArray,
        sr: Int,
        chords: List<List<Double>>,
        shimmer: Boolean,
        warmth: Float
    ) {
        val total = left.size
        val segFrames = total / chords.size
        val twoPi = 2.0 * PI

        for (i in 0 until total) {
            val t = i.toDouble() / sr
            val chordIdx = (i / segFrames).coerceAtMost(chords.lastIndex)
            val nextIdx = (chordIdx + 1) % chords.size
            val posInSeg = (i % segFrames).toDouble() / segFrames

            // Smooth cosine crossfade between consecutive chords in the last 30% of each bar
            val blend = if (posInSeg > 0.70) {
                val x = (posInSeg - 0.70) / 0.30
                (0.5 - 0.5 * kotlin.math.cos(x * PI)).toFloat()
            } else {
                0f
            }

            // Gentle breathing LFO
            val lfoL = (0.86 + 0.14 * sin(twoPi * 0.125 * t)).toFloat()
            val lfoR = (0.86 + 0.14 * sin(twoPi * 0.125 * t + 0.9)).toFloat()

            val curSample = synthChordFrame(chords[chordIdx], t, shimmer, detune = 0.0022)
            val nxtSample = if (blend > 0f) synthChordFrame(chords[nextIdx], t, shimmer, detune = 0.0022) else Pair(0f, 0f)

            val outL = (curSample.first * (1f - blend) + nxtSample.first * blend) * warmth * lfoL
            val outR = (curSample.second * (1f - blend) + nxtSample.second * blend) * warmth * lfoR

            left[i] += outL
            right[i] += outR
        }
    }

    private fun synthChordFrame(
        freqs: List<Double>,
        t: Double,
        shimmer: Boolean,
        detune: Double
    ): Pair<Float, Float> {
        val twoPi = 2.0 * PI
        var l = 0.0
        var r = 0.0
        val scale = 0.42 / freqs.size
        for ((idx, f) in freqs.withIndex()) {
            val fL = f * (1.0 - detune * (idx % 2 + 0.5))
            val fR = f * (1.0 + detune * (idx % 2 + 0.5))
            // Warm fundamental + soft 2nd & 3rd string-like harmonics
            l += (sin(twoPi * fL * t) * 0.70 + sin(twoPi * fL * 2.0 * t) * 0.22 + sin(twoPi * fL * 3.0 * t) * 0.08)
            r += (sin(twoPi * fR * t) * 0.70 + sin(twoPi * fR * 2.0 * t) * 0.22 + sin(twoPi * fR * 3.0 * t) * 0.08)
            if (shimmer && idx >= freqs.size - 2) {
                val shimEnv = 0.5 + 0.5 * sin(twoPi * 0.25 * t + idx)
                l += sin(twoPi * f * 2.0 * t) * 0.12 * shimEnv
                r += sin(twoPi * f * 2.0 * t + 0.5) * 0.12 * shimEnv
            }
        }
        return (l * scale).toFloat() to (r * scale).toFloat()
    }

    private fun addFeltPianoNotes(
        left: FloatArray,
        right: FloatArray,
        sr: Int,
        notes: List<Double>,
        stepSec: Double,
        gain: Float
    ) {
        val twoPi = 2.0 * PI
        val stepFrames = (stepSec * sr).toInt()
        val noteDurFrames = (stepSec * 2.4 * sr).toInt()

        for ((idx, freq) in notes.withIndex()) {
            val start = idx * stepFrames
            val pan = if (idx % 2 == 0) 0.42f else 0.58f
            for (n in 0 until noteDurFrames) {
                val frame = start + n
                if (frame >= left.size) break
                val dt = n.toDouble() / sr
                // Soft felt-piano attack + warm exponential decay
                val attack = (dt / 0.035).coerceAtMost(1.0)
                val decay = exp(-dt * 1.45)
                val env = (attack * decay).toFloat()
                val tone = (sin(twoPi * freq * dt) * 0.75 + sin(twoPi * freq * 2.0 * dt) * 0.20 + sin(twoPi * freq * 3.0 * dt) * 0.05).toFloat()
                val sample = tone * env * gain
                left[frame] += sample * (1f - pan) * 1.4f
                right[frame] += sample * pan * 1.4f
            }
        }
    }

    private fun applySeamlessLoopCrossfade(left: FloatArray, right: FloatArray, fadeFrames: Int) {
        val n = left.size
        val f = fadeFrames.coerceAtMost(n / 4)
        for (i in 0 until f) {
            val ratio = i.toFloat() / f
            val tailIdx = n - f + i
            left[i] = left[i] * ratio + left[tailIdx] * (1f - ratio)
            right[i] = right[i] * ratio + right[tailIdx] * (1f - ratio)
        }
    }

    private fun writeStereoWav16(file: File, left: FloatArray, right: FloatArray, sampleRate: Int) {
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
            header.putShort(1) // PCM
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
                val l = (left[i].coerceIn(-0.92f, 0.92f) * 32767f).toInt().toShort()
                val r = (right[i].coerceIn(-0.92f, 0.92f) * 32767f).toInt().toShort()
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
        }
    }
}
