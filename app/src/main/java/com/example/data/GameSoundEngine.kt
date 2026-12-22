package com.example.data

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.game.engine.CombatSoundEvent
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight procedural SFX synthesizer for sword clashes, heavy impacts,
 * energy casts, and K.O. thunder — requires zero bundled audio files.
 */
object GameSoundEngine {
    @Volatile
    var volume: Float = 0.8f

    fun play(event: CombatSoundEvent) {
        val currentVolume = volume.coerceIn(0f, 1f)
        if (currentVolume <= 0.01f) return

        thread(start = true, isDaemon = true, name = "mamsya-sfx") {
            try {
                when (event) {
                    CombatSoundEvent.LIGHT_SWING -> playTone(260.0, 120.0, 75, 0.25f * currentVolume, noiseMix = 0.45f)
                    CombatSoundEvent.LIGHT_HIT -> playTone(180.0, 75.0, 90, 0.55f * currentVolume, noiseMix = 0.5f)
                    CombatSoundEvent.HEAVY_HIT -> playTone(135.0, 42.0, 180, 0.82f * currentVolume, noiseMix = 0.6f)
                    CombatSoundEvent.BLOCK -> playTone(760.0, 420.0, 85, 0.45f * currentVolume, noiseMix = 0.2f)
                    CombatSoundEvent.SPECIAL_CAST -> playTone(240.0, 620.0, 210, 0.55f * currentVolume, noiseMix = 0.15f)
                    CombatSoundEvent.ULTIMATE_FLASH -> playTone(440.0, 88.0, 420, 0.85f * currentVolume, noiseMix = 0.35f)
                    CombatSoundEvent.KO_IMPACT -> playTone(120.0, 32.0, 520, 0.92f * currentVolume, noiseMix = 0.45f)
                    CombatSoundEvent.ROUND_START -> playTone(220.0, 330.0, 280, 0.45f * currentVolume, noiseMix = 0.05f)
                    CombatSoundEvent.JUMP -> playTone(160.0, 340.0, 80, 0.22f * currentVolume, noiseMix = 0.1f)
                    CombatSoundEvent.DODGE -> playTone(380.0, 140.0, 110, 0.30f * currentVolume, noiseMix = 0.55f)
                }
            } catch (_: Exception) {
                // Swallow audio hardware edge cases on emulators without audio sinks
            }
        }
    }

    private fun playTone(
        startFreq: Double,
        endFreq: Double,
        durationMs: Int,
        gain: Float,
        noiseMix: Float,
    ) {
        val sampleRate = 22050
        val count = (sampleRate * durationMs) / 1000
        if (count <= 0) return

        val samples = ShortArray(count)
        var phase = 0.0
        val rng = Random(System.nanoTime())
        for (i in 0 until count) {
            val t = i.toDouble() / count
            val freq = startFreq + (endFreq - startFreq) * t
            phase += 2.0 * PI * freq / sampleRate
            val env = (1.0 - t) * (1.0 - t)
            val sine = sin(phase)
            val noise = rng.nextDouble(-1.0, 1.0)
            val mixed = sine * (1.0 - noiseMix) + noise * noiseMix
            samples[i] = (mixed * env * gain * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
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
        Thread.sleep((durationMs + 40).toLong())
        track.stop()
        track.release()
    }
}
