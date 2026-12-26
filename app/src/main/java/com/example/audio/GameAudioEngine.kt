package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.data.WeatherType
import com.example.data.network.AmbientAudioMood
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight procedural audio synthesizer generating RPM-scaled engine harmonics,
 * tire drift noise, rain/wind ambience, synchronized ambient world synth pads,
 * and dual-tone car horn with zero MP3 bloat.
 */
class GameAudioEngine {
    @Volatile private var running = false
    @Volatile var enabled = true
    @Volatile private var targetRpm = 900f
    @Volatile private var speedKmh = 0f
    @Volatile private var drifting = false
    @Volatile private var hornActive = false
    @Volatile private var rainIntensity = 0f
    @Volatile private var throttle = 0f
    @Volatile private var inMenu = true
    @Volatile private var ambientMood: AmbientAudioMood = AmbientAudioMood.OCEAN_BREEZE

    private var worker: Thread? = null

    fun updateTelemetry(
        rpm: Float,
        speedKmh: Float,
        drifting: Boolean,
        hornActive: Boolean,
        weather: WeatherType,
        throttle: Float,
        inMenu: Boolean,
        mood: AmbientAudioMood = AmbientAudioMood.OCEAN_BREEZE
    ) {
        this.targetRpm = rpm
        this.speedKmh = speedKmh
        this.drifting = drifting
        this.hornActive = hornActive
        this.rainIntensity = weather.precipitationIntensity
        this.throttle = throttle
        this.inMenu = inMenu
        this.ambientMood = mood
    }

    fun start() {
        if (running) return
        running = true
        worker = Thread({
            val sampleRate = 22050
            val bufSize = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(2048)

            val track = try {
                AudioTrack.Builder()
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
                    .setBufferSizeInBytes(bufSize)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            } catch (_: Exception) {
                running = false
                return@Thread
            }

            try {
                track.play()
                val samples = ShortArray(512)
                var enginePhase = 0.0
                var enginePhase2 = 0.0
                var hornPhase1 = 0.0
                var hornPhase2 = 0.0
                var padPhase1 = 0.0
                var padPhase2 = 0.0
                var lfoPhase = 0.0
                var smoothedRpm = 900.0
                var noiseFilter = 0.0
                val twoPi = 2.0 * PI

                while (running) {
                    if (!enabled || inMenu) {
                        samples.fill(0)
                        track.write(samples, 0, samples.size)
                        Thread.sleep(20)
                        continue
                    }

                    val target = targetRpm.toDouble().coerceIn(750.0, 8200.0)
                    val driftAmt = if (drifting) 0.16 else 0.0
                    val windAmt = (speedKmh / 260.0).coerceIn(0.0, 0.12)
                    val rainAmt = rainIntensity.toDouble() * 0.06
                    val throttleGain = 0.08 + throttle.toDouble() * 0.11
                    val mood = ambientMood
                    val padFreq = when (mood) {
                        AmbientAudioMood.SYNTH_HORIZON -> 110.0
                        AmbientAudioMood.ALPINE_WIND -> 146.8
                        AmbientAudioMood.CITY_HUM -> 82.4
                        AmbientAudioMood.DESERT_DRIFT -> 130.8
                        else -> 98.0
                    }
                    val padGain = when (mood) {
                        AmbientAudioMood.SYNTH_HORIZON -> 0.055
                        AmbientAudioMood.CITY_HUM -> 0.04
                        else -> 0.025
                    }

                    for (i in samples.indices) {
                        smoothedRpm += (target - smoothedRpm) * 0.0025
                        val freq = (smoothedRpm / 60.0) * 2.0
                        enginePhase += twoPi * freq / sampleRate
                        enginePhase2 += twoPi * (freq * 1.995) / sampleRate
                        if (enginePhase > twoPi) enginePhase -= twoPi
                        if (enginePhase2 > twoPi) enginePhase2 -= twoPi

                        val eng = (sin(enginePhase) * 0.65 + sin(enginePhase2) * 0.35 +
                            sin(enginePhase * 0.5) * 0.25) * throttleGain

                        padPhase1 += twoPi * padFreq / sampleRate
                        padPhase2 += twoPi * (padFreq * 1.498) / sampleRate
                        lfoPhase += twoPi * 0.16 / sampleRate
                        if (padPhase1 > twoPi) padPhase1 -= twoPi
                        if (padPhase2 > twoPi) padPhase2 -= twoPi
                        if (lfoPhase > twoPi) lfoPhase -= twoPi
                        val pad = (sin(padPhase1) + sin(padPhase2) * 0.6) * padGain * (0.6 + 0.4 * sin(lfoPhase))

                        val white = Random.nextDouble(-1.0, 1.0)
                        noiseFilter = noiseFilter * 0.86 + white * 0.14
                        val drift = if (driftAmt > 0.0) (white - noiseFilter) * driftAmt else 0.0
                        val ambience = noiseFilter * (windAmt + rainAmt)

                        var horn = 0.0
                        if (hornActive) {
                            hornPhase1 += twoPi * 415.0 / sampleRate
                            hornPhase2 += twoPi * 523.25 / sampleRate
                            if (hornPhase1 > twoPi) hornPhase1 -= twoPi
                            if (hornPhase2 > twoPi) hornPhase2 -= twoPi
                            horn = (sin(hornPhase1) + sin(hornPhase2)) * 0.12
                        }

                        val mixed = (eng + pad + drift + ambience + horn).coerceIn(-0.95, 0.95)
                        samples[i] = (mixed * 32000.0).toInt().toShort()
                    }
                    track.write(samples, 0, samples.size)
                }
            } catch (_: Exception) {
                // Safe shutdown
            } finally {
                try {
                    track.stop()
                    track.release()
                } catch (_: Exception) {
                }
            }
        }, "HorizonAudioSynth").apply {
            isDaemon = true
            start()
        }
    }

    fun release() {
        running = false
        worker?.interrupt()
        worker = null
    }
}
