package com.chilka12.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

object SoundEffects {
    var enabled: Boolean = true

    fun playPlace() {
        if (!enabled) return
        playTone(frequency = 310.0, durationMs = 70, volume = 0.36)
    }

    fun playCapture() {
        if (!enabled) return
        playTone(frequency = 540.0, durationMs = 125, volume = 0.45)
    }

    private fun playTone(frequency: Double, durationMs: Int, volume: Double) {
        Thread {
            try {
                val sampleRate = 22050
                val numSamples = ((sampleRate * durationMs) / 1000.0).toInt().coerceAtLeast(1)
                val samples = ShortArray(numSamples)
                for (i in 0 until numSamples) {
                    val t = i.toDouble() / sampleRate
                    val envelope = exp(-t * 28.0)
                    val wave = sin(2.0 * PI * frequency * t) * envelope * volume
                    samples[i] = (wave * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }

                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(samples.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(samples, 0, samples.size)
                track.play()
                Thread.sleep((durationMs + 25).toLong())
                track.release()
            } catch (_: Exception) {
            }
        }.start()
    }
}
