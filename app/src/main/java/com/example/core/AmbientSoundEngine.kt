package com.example.core

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import java.util.Random
import kotlin.concurrent.thread
import kotlin.math.sin

enum class AmbientSound(val label: String) {
    SILENCE("Silence"),
    BROWN_NOISE("Brown Noise"),
    SOFT_RAIN("Soft Rain")
}

/**
 * Pure Kotlin real-time PCM ambient sound generator (zero external audio files).
 * Uses Android AudioTrack to synthesize warm brown noise or softly modulated rain.
 */
class AmbientSoundEngine {
    private val sampleRate = 22_050
    @Volatile private var playing = false
    @Volatile private var activeSound: AmbientSound = AmbientSound.SILENCE
    private var workerThread: Thread? = null

    fun setSound(sound: AmbientSound) {
        if (sound == AmbientSound.SILENCE) {
            stop()
            return
        }
        val wasSame = playing && activeSound == sound
        if (wasSame) return
        stop()
        activeSound = sound
        playing = true
        workerThread = thread(start = true, isDaemon = true, name = "CadenceAmbientAudio") {
            runLoop(sound)
        }
    }

    fun stop() {
        playing = false
        activeSound = AmbientSound.SILENCE
        val t = workerThread
        workerThread = null
        try {
            t?.join(250L)
        } catch (_: InterruptedException) {
        }
    }

    private fun runLoop(sound: AmbientSound) {
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (e: Exception) {
            Log.w("AmbientAudio", "Unable to initialize AudioTrack", e)
            playing = false
            return
        }

        val chunk = ShortArray(2048)
        val rng = Random(42L)
        var lastBrown = 0.0
        var rainFilter = 0.0
        var sampleIndex = 0L

        try {
            track.play()
            while (playing) {
                for (i in chunk.indices) {
                    val white = rng.nextDouble() * 2.0 - 1.0
                    val sample = when (sound) {
                        AmbientSound.BROWN_NOISE -> {
                            lastBrown = (lastBrown + 0.025 * white) / 1.025
                            (lastBrown * 3.2).coerceIn(-0.9, 0.9) * 0.42
                        }
                        AmbientSound.SOFT_RAIN -> {
                            // Slow gentle wind/rain swell modulation
                            val swell = 0.65 + 0.35 * sin(sampleIndex * 0.00008)
                            rainFilter = rainFilter * 0.88 + white * 0.12
                            val shimmer = if (rng.nextInt(900) == 0) (rng.nextDouble() - 0.5) * 0.22 else 0.0
                            ((rainFilter * 1.4 + shimmer) * swell).coerceIn(-0.85, 0.85) * 0.38
                        }
                        AmbientSound.SILENCE -> 0.0
                    }
                    sampleIndex++
                    chunk[i] = (sample * Short.MAX_VALUE).toInt().toShort()
                }
                track.write(chunk, 0, chunk.size)
            }
        } catch (e: Exception) {
            Log.w("AmbientAudio", "AudioTrack loop interrupted", e)
        } finally {
            try {
                track.stop()
                track.release()
            } catch (_: Exception) {
            }
        }
    }
}
