package com.triack.app.core.designsystem.audio

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Pure Kotlin procedural synthesizer emitting clean 16-bit mono PCM WAV buffers.
 * Follows acoustic UI design rules: fast cosine attack, exponential decay, soft harmonic
 * intervals, and bounded conservative headroom so rapid interactions never distort.
 */
object TriackSoundSynthesizer {
    const val SAMPLE_RATE = 44_100
    private const val CHANNELS = 1
    private const val BITS_PER_SAMPLE = 16
    private const val TWO_PI = 2.0 * PI

    fun generateWavBytes(
        effect: TriackSoundEffect,
        profile: SoundProfile,
    ): ByteArray {
        if (profile == SoundProfile.SILENT) {
            return encodePcm16MonoWav(ShortArray(64))
        }
        val samples = synthesizeSamples(effect, profile)
        return encodePcm16MonoWav(samples)
    }

    internal fun synthesizeSamples(
        effect: TriackSoundEffect,
        profile: SoundProfile,
    ): ShortArray {
        val durationSec = when (effect) {
            TriackSoundEffect.CLICK -> 0.032
            TriackSoundEffect.TAB_TICK -> 0.044
            TriackSoundEffect.STEP -> 0.026
            TriackSoundEffect.TOGGLE_ON -> 0.115
            TriackSoundEffect.TOGGLE_OFF -> 0.105
            TriackSoundEffect.COMPLETE -> 0.280
            TriackSoundEffect.SHEET_OPEN -> 0.130
            TriackSoundEffect.REJECT -> 0.155
        }
        val frameCount = (SAMPLE_RATE * durationSec).toInt().coerceAtLeast(1)
        val raw = DoubleArray(frameCount)

        when (effect) {
            TriackSoundEffect.CLICK -> renderClick(raw, profile)
            TriackSoundEffect.TAB_TICK -> renderTabTick(raw, profile)
            TriackSoundEffect.STEP -> renderStep(raw, profile)
            TriackSoundEffect.TOGGLE_ON -> renderToggle(raw, profile, ascending = true)
            TriackSoundEffect.TOGGLE_OFF -> renderToggle(raw, profile, ascending = false)
            TriackSoundEffect.COMPLETE -> renderComplete(raw, profile)
            TriackSoundEffect.SHEET_OPEN -> renderSheetOpen(raw, profile)
            TriackSoundEffect.REJECT -> renderReject(raw, profile)
        }

        // Apply universal 1.8ms attack & 4ms tail smoothing to guarantee zero DC clicks.
        val attackSamples = (SAMPLE_RATE * 0.0018).toInt().coerceAtLeast(1)
        val releaseSamples = (SAMPLE_RATE * 0.0040).toInt().coerceAtLeast(1)
        var peak = 0.001
        for (i in raw.indices) {
            var s = raw[i]
            if (i < attackSamples) {
                s *= (i.toDouble() / attackSamples)
            }
            val distFromEnd = raw.size - 1 - i
            if (distFromEnd < releaseSamples) {
                s *= (distFromEnd.toDouble() / releaseSamples)
            }
            raw[i] = s
            val absVal = kotlin.math.abs(s)
            if (absVal > peak) peak = absVal
        }

        val normFactor = if (peak > 0.82) 0.82 / peak else 1.0
        return ShortArray(frameCount) { i ->
            val shaped = tanh(raw[i] * normFactor * 1.1)
            (shaped * 29_500.0).toInt().coerceIn(-32_767, 32_767).toShort()
        }
    }

    private fun renderClick(out: DoubleArray, profile: SoundProfile) {
        val baseFreq = when (profile) {
            SoundProfile.CRYSTAL -> 1580.0
            SoundProfile.MECHANICAL -> 420.0
            SoundProfile.AMBIENT -> 640.0
            SoundProfile.SILENT -> 0.0
        }
        val decayRate = when (profile) {
            SoundProfile.CRYSTAL -> 125.0
            SoundProfile.MECHANICAL -> 145.0
            SoundProfile.AMBIENT -> 95.0
            SoundProfile.SILENT -> 100.0
        }
        var phase = 0.0
        var phaseHarmonic = 0.0
        var noiseState = 1337u
        for (i in out.indices) {
            val t = i.toDouble() / SAMPLE_RATE
            val glide = 1.0 + 0.55 * exp(-t * 280.0)
            val freq = baseFreq * glide
            phase += TWO_PI * freq / SAMPLE_RATE
            phaseHarmonic += TWO_PI * (freq * 1.92) / SAMPLE_RATE
            noiseState = noiseState * 1664525u + 1013904223u
            val white = ((noiseState and 0xFFFFu).toDouble() / 32768.0) - 1.0
            val transient = white * exp(-t * 420.0) * when (profile) {
                SoundProfile.MECHANICAL -> 0.42
                SoundProfile.CRYSTAL -> 0.14
                else -> 0.08
            }
            val env = exp(-t * decayRate)
            val tonal = sin(phase) * 0.65 + sin(phaseHarmonic) * 0.22
            out[i] = tonal * env + transient
        }
    }

    private fun renderTabTick(out: DoubleArray, profile: SoundProfile) {
        val startFreq = when (profile) {
            SoundProfile.CRYSTAL -> 1040.0
            SoundProfile.MECHANICAL -> 520.0
            SoundProfile.AMBIENT -> 580.0
            SoundProfile.SILENT -> 0.0
        }
        val endFreq = startFreq * 0.72
        var phase = 0.0
        var phaseOver = 0.0
        for (i in out.indices) {
            val t = i.toDouble() / SAMPLE_RATE
            val progress = t / (out.size.toDouble() / SAMPLE_RATE)
            val freq = endFreq + (startFreq - endFreq) * exp(-progress * 4.5)
            phase += TWO_PI * freq / SAMPLE_RATE
            phaseOver += TWO_PI * (freq * 2.48) / SAMPLE_RATE
            val env = exp(-t * 78.0)
            out[i] = (sin(phase) * 0.72 + sin(phaseOver) * 0.14 * exp(-t * 140.0)) * env
        }
    }

    private fun renderStep(out: DoubleArray, profile: SoundProfile) {
        val freqBase = when (profile) {
            SoundProfile.CRYSTAL -> 1920.0
            SoundProfile.MECHANICAL -> 760.0
            SoundProfile.AMBIENT -> 740.0
            SoundProfile.SILENT -> 0.0
        }
        var phase = 0.0
        var phaseBody = 0.0
        for (i in out.indices) {
            val t = i.toDouble() / SAMPLE_RATE
            val freq = freqBase * (1.0 + 0.30 * exp(-t * 320.0))
            phase += TWO_PI * freq / SAMPLE_RATE
            phaseBody += TWO_PI * (freq * 0.5) / SAMPLE_RATE
            val env = exp(-t * 155.0)
            out[i] = (sin(phase) * 0.58 + sin(phaseBody) * 0.28) * env
        }
    }

    private fun renderToggle(out: DoubleArray, profile: SoundProfile, ascending: Boolean) {
        val lowFreq = when (profile) {
            SoundProfile.CRYSTAL -> 620.0
            SoundProfile.MECHANICAL -> 380.0
            SoundProfile.AMBIENT -> 420.0
            SoundProfile.SILENT -> 0.0
        }
        val highFreq = lowFreq * 1.48
        var phase = 0.0
        var phaseHarmonic = 0.0
        val totalTime = out.size.toDouble() / SAMPLE_RATE
        for (i in out.indices) {
            val t = i.toDouble() / SAMPLE_RATE
            val u = (t / totalTime).coerceIn(0.0, 1.0)
            val freq = if (ascending) {
                lowFreq * (highFreq / lowFreq).pow(u)
            } else {
                highFreq * (lowFreq / highFreq).pow(u)
            }
            phase += TWO_PI * freq / SAMPLE_RATE
            phaseHarmonic += TWO_PI * (freq * 1.5) / SAMPLE_RATE
            val env = exp(-t * 28.0)
            val shimmer = if (profile == SoundProfile.CRYSTAL) 0.24 else 0.12
            out[i] = (sin(phase) * 0.68 + sin(phaseHarmonic) * shimmer) * env
        }
    }

    private fun renderComplete(out: DoubleArray, profile: SoundProfile) {
        val rootFreq = when (profile) {
            SoundProfile.CRYSTAL -> 587.33 // D5
            SoundProfile.MECHANICAL -> 523.25 // C5
            SoundProfile.AMBIENT -> 440.0 // A4
            SoundProfile.SILENT -> 0.0
        }
        // Major triad staggered crystal chime: 1.0 (root), 1.25 (M3), 1.5 (P5)
        val notes = doubleArrayOf(rootFreq, rootFreq * 1.25, rootFreq * 1.5)
        val offsets = doubleArrayOf(0.0, 0.048, 0.098)
        val amps = doubleArrayOf(0.42, 0.36, 0.45)

        val phases = DoubleArray(notes.size)
        val overPhases = DoubleArray(notes.size)
        for (i in out.indices) {
            val t = i.toDouble() / SAMPLE_RATE
            var acc = 0.0
            for (n in notes.indices) {
                val nt = t - offsets[n]
                if (nt >= 0.0) {
                    val f = notes[n]
                    phases[n] += TWO_PI * f / SAMPLE_RATE
                    overPhases[n] += TWO_PI * (f * 2.0) / SAMPLE_RATE
                    val env = exp(-nt * 16.0)
                    val over = if (profile == SoundProfile.CRYSTAL) 0.22 * exp(-nt * 34.0) else 0.08 * exp(-nt * 34.0)
                    acc += amps[n] * (sin(phases[n]) + over * sin(overPhases[n])) * env
                }
            }
            out[i] = acc
        }
    }

    private fun renderSheetOpen(out: DoubleArray, profile: SoundProfile) {
        val startFreq = when (profile) {
            SoundProfile.CRYSTAL -> 380.0
            SoundProfile.AMBIENT -> 280.0
            else -> 320.0
        }
        val endFreq = startFreq * 1.65
        var phase = 0.0
        var subPhase = 0.0
        var noiseState = 9001u
        val total = out.size.toDouble() / SAMPLE_RATE
        for (i in out.indices) {
            val t = i.toDouble() / SAMPLE_RATE
            val u = (t / total).coerceIn(0.0, 1.0)
            val freq = startFreq + (endFreq - startFreq) * (1.0 - (1.0 - u) * (1.0 - u))
            phase += TWO_PI * freq / SAMPLE_RATE
            subPhase += TWO_PI * (freq * 1.5) / SAMPLE_RATE
            noiseState = noiseState * 1664525u + 1013904223u
            val air = (((noiseState and 0xFFFFu).toDouble() / 32768.0) - 1.0) * 0.09 * sin(u * PI)
            val env = sin(u * PI).pow(0.75) * exp(-t * 14.0)
            out[i] = (sin(phase) * 0.55 + sin(subPhase) * 0.16) * env + air
        }
    }

    private fun renderReject(out: DoubleArray, profile: SoundProfile) {
        val startFreq = 260.0
        val endFreq = 135.0
        var phase = 0.0
        var subPhase = 0.0
        val total = out.size.toDouble() / SAMPLE_RATE
        for (i in out.indices) {
            val t = i.toDouble() / SAMPLE_RATE
            val u = (t / total).coerceIn(0.0, 1.0)
            val freq = startFreq * (endFreq / startFreq).pow(u)
            phase += TWO_PI * freq / SAMPLE_RATE
            subPhase += TWO_PI * (freq * 1.38) / SAMPLE_RATE
            val env = exp(-t * 21.0)
            val grit = if (profile == SoundProfile.AMBIENT) 0.14 else 0.28
            out[i] = (sin(phase) * 0.64 + sin(subPhase) * grit) * env
        }
    }

    internal fun encodePcm16MonoWav(samples: ShortArray): ByteArray {
        val dataBytes = samples.size * 2
        val totalSize = 44 + dataBytes
        val buffer = ByteBuffer.allocate(totalSize).order(ByteOrder.LITTLE_ENDIAN)
        buffer.put("RIFF".toByteArray(Charsets.US_ASCII))
        buffer.putInt(36 + dataBytes)
        buffer.put("WAVE".toByteArray(Charsets.US_ASCII))
        buffer.put("fmt ".toByteArray(Charsets.US_ASCII))
        buffer.putInt(16) // PCM fmt chunk size
        buffer.putShort(1) // PCM audio format
        buffer.putShort(CHANNELS.toShort())
        buffer.putInt(SAMPLE_RATE)
        buffer.putInt(SAMPLE_RATE * CHANNELS * (BITS_PER_SAMPLE / 8))
        buffer.putShort((CHANNELS * (BITS_PER_SAMPLE / 8)).toShort())
        buffer.putShort(BITS_PER_SAMPLE.toShort())
        buffer.put("data".toByteArray(Charsets.US_ASCII))
        buffer.putInt(dataBytes)
        for (s in samples) {
            buffer.putShort(s)
        }
        return buffer.array()
    }
}
