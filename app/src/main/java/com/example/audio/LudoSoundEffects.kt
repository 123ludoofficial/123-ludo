package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Lightweight, zero-asset procedural sound synthesizer for tactile AAA UI & Ludo feedback.
 * Serializes short PCM tones off the main thread and guarantees AudioTrack release.
 */
object LudoSoundEffects {
    @OptIn(ExperimentalCoroutinesApi::class)
    private val audioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private const val SAMPLE_RATE = 22050

    fun playDiceRoll(enabled: Boolean) {
        if (!enabled) return
        audioScope.launch {
            playToneSequence(listOf(280f to 35, 360f to 35, 310f to 35, 420f to 40))
        }
    }

    fun playDiceLand(enabled: Boolean) {
        if (!enabled) return
        audioScope.launch {
            playTone(freqHz = 520f, durationMs = 55, volume = 0.22f)
        }
    }

    fun playTokenHop(enabled: Boolean) {
        if (!enabled) return
        audioScope.launch {
            playTone(freqHz = 660f, durationMs = 36, volume = 0.16f)
        }
    }

    fun playCapture(enabled: Boolean) {
        if (!enabled) return
        audioScope.launch {
            playToneSequence(listOf(340f to 65, 510f to 65, 760f to 110), volume = 0.26f)
        }
    }

    fun playHomeFinish(enabled: Boolean) {
        if (!enabled) return
        audioScope.launch {
            playToneSequence(listOf(523f to 80, 659f to 80, 784f to 80, 1046f to 160), volume = 0.25f)
        }
    }

    fun playCoinCollect(enabled: Boolean) {
        if (!enabled) return
        audioScope.launch {
            playToneSequence(listOf(988f to 60, 1318f to 120), volume = 0.20f)
        }
    }

    fun playVictoryFanfare(enabled: Boolean) {
        if (!enabled) return
        audioScope.launch {
            playToneSequence(listOf(523f to 110, 659f to 110, 784f to 110, 1046f to 280), volume = 0.28f)
        }
    }

    fun playButtonTap(enabled: Boolean) {
        if (!enabled) return
        audioScope.launch {
            playTone(freqHz = 740f, durationMs = 24, volume = 0.12f)
        }
    }

    private fun playToneSequence(notes: List<Pair<Float, Int>>, volume: Float = 0.22f) {
        notes.forEach { (freq, dur) ->
            playTone(freq, dur, volume)
        }
    }

    private fun playTone(freqHz: Float, durationMs: Int, volume: Float) {
        runCatching {
            val count = (SAMPLE_RATE * durationMs / 1000).coerceAtLeast(120)
            val samples = ShortArray(count)
            for (i in 0 until count) {
                val t = i.toDouble() / SAMPLE_RATE
                val decay = exp(-6.0 * i / count)
                val wave = sin(2.0 * PI * freqHz * t)
                samples[i] = (wave * decay * Short.MAX_VALUE * volume).toInt().toShort()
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
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(samples.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            try {
                track.write(samples, 0, samples.size)
                track.play()
                Thread.sleep(durationMs.toLong() + 12L)
            } finally {
                runCatching { track.stop() }
                runCatching { track.release() }
            }
        }
    }
}
