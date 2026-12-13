package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.data.NotificationSound
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Zero-dependency synthesized botanical notification chimes using Android AudioTrack PCM synthesis.
 * Generates Soft Marimba, Gentle Wind Chime, Morning Water Droplet, and Acoustic Pluck locally.
 */
object ChimeSoundEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private const val SAMPLE_RATE = 44100

    fun play(sound: NotificationSound) {
        scope.launch {
            runCatching {
                val samples = when (sound) {
                    NotificationSound.MARIMBA -> synthesizeMarimba()
                    NotificationSound.WIND_CHIME -> synthesizeWindChime()
                    NotificationSound.WATER_DROP -> synthesizeWaterDroplet()
                    NotificationSound.ACOUSTIC_PLUCK -> synthesizeAcousticPluck()
                }
                playPcmSamples(samples)
            }
        }
    }

    private fun synthesizeMarimba(): ShortArray {
        val totalSamples = (SAMPLE_RATE * 0.72).toInt()
        val buffer = DoubleArray(totalSamples)
        // Warm C5 - E5 - G5 marimba arpeggio
        val notes = listOf(
            Triple(523.25, 0.0, 0.35),
            Triple(659.25, 0.14, 0.38),
            Triple(783.99, 0.28, 0.44)
        )
        for ((freq, startSec, durSec) in notes) {
            val startIdx = (startSec * SAMPLE_RATE).toInt()
            val len = (durSec * SAMPLE_RATE).toInt()
            for (i in 0 until len) {
                val idx = startIdx + i
                if (idx >= totalSamples) break
                val t = i.toDouble() / SAMPLE_RATE
                val attack = (t / 0.008).coerceAtMost(1.0)
                val env = attack * exp(-t * 9.5)
                val wave = sin(2.0 * PI * freq * t) + 0.25 * sin(2.0 * PI * freq * 4.0 * t) * exp(-t * 25.0)
                buffer[idx] += wave * env * 0.36
            }
        }
        return toShortArray(buffer)
    }

    private fun synthesizeWindChime(): ShortArray {
        val totalSamples = (SAMPLE_RATE * 0.95).toInt()
        val buffer = DoubleArray(totalSamples)
        val notes = listOf(
            Pair(1318.51, 0.00), // E6
            Pair(987.77, 0.11),  // B5
            Pair(830.61, 0.23),  // G#5
            Pair(1046.50, 0.36)  // C6
        )
        for ((freq, startSec) in notes) {
            val startIdx = (startSec * SAMPLE_RATE).toInt()
            for (i in 0 until (totalSamples - startIdx)) {
                val t = i.toDouble() / SAMPLE_RATE
                val env = (t / 0.012).coerceAtMost(1.0) * exp(-t * 4.8)
                val shimmer = sin(2.0 * PI * freq * t) + 0.18 * sin(2.0 * PI * freq * 2.75 * t) * exp(-t * 10.0)
                buffer[startIdx + i] += shimmer * env * 0.28
            }
        }
        return toShortArray(buffer)
    }

    private fun synthesizeWaterDroplet(): ShortArray {
        val totalSamples = (SAMPLE_RATE * 0.42).toInt()
        val buffer = DoubleArray(totalSamples)
        var phase = 0.0
        for (i in 0 until totalSamples) {
            val t = i.toDouble() / SAMPLE_RATE
            val freq = 580.0 + 950.0 * (1.0 - exp(-t * 18.0))
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val attack = (t / 0.006).coerceAtMost(1.0)
            val env = attack * exp(-t * 12.0)
            buffer[i] = sin(phase) * env * 0.52
        }
        return toShortArray(buffer)
    }

    private fun synthesizeAcousticPluck(): ShortArray {
        val totalSamples = (SAMPLE_RATE * 0.78).toInt()
        val buffer = DoubleArray(totalSamples)
        val notes = listOf(
            Pair(440.0, 0.00),   // A4
            Pair(554.37, 0.12),  // C#5
            Pair(659.25, 0.24)   // E5
        )
        for ((freq, startSec) in notes) {
            val startIdx = (startSec * SAMPLE_RATE).toInt()
            for (i in 0 until (totalSamples - startIdx)) {
                val t = i.toDouble() / SAMPLE_RATE
                val attack = (t / 0.004).coerceAtMost(1.0)
                val env = attack * exp(-t * 6.5)
                val wave = sin(2.0 * PI * freq * t) * 0.65 +
                    sin(2.0 * PI * freq * 2.0 * t) * 0.25 * exp(-t * 9.0) +
                    sin(2.0 * PI * freq * 3.0 * t) * 0.10 * exp(-t * 14.0)
                buffer[startIdx + i] += wave * env * 0.35
            }
        }
        return toShortArray(buffer)
    }

    private fun toShortArray(buffer: DoubleArray): ShortArray {
        return ShortArray(buffer.size) { i ->
            (buffer[i].coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
    }

    private fun playPcmSamples(samples: ShortArray) {
        val byteCount = samples.size * 2
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(byteCount)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        try {
            track.write(samples, 0, samples.size)
            track.play()
            val durationMs = (samples.size * 1000L) / SAMPLE_RATE + 120L
            Thread.sleep(durationMs)
        } finally {
            runCatching {
                track.stop()
                track.release()
            }
        }
    }
}
