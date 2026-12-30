package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight real-time synthesized audio engine for vehicle engines (distinct tone per type),
 * klakson horn, splashes, bite alerts, reel clicks, doors, and shop chimes.
 * Zero bundled audio files required!
 */
class GameAudioEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val sampleRate = 22050
    @Volatile
    var enabled: Boolean = true

    private var engineTrack: AudioTrack? = null
    @Volatile private var engineRunning = false
    @Volatile private var engineFreq = 68f
    @Volatile private var engineVolume = 0f
    @Volatile private var engineIsBike = false

    private fun playPcm(samples: ShortArray, volume: Float = 0.5f) {
        if (!enabled) return
        scope.launch {
            runCatching {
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
                track.setVolume(volume.coerceIn(0f, 1f))
                track.play()
                delay((samples.size * 1000L / sampleRate) + 40L)
                track.stop()
                track.release()
            }
        }
    }

    fun startEngineLoop(baseHz: Float, isMotorcycle: Boolean) {
        engineFreq = baseHz
        engineIsBike = isMotorcycle
        if (engineRunning) return
        engineRunning = true
        scope.launch {
            val bufSize = maxOf(
                AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ),
                2048
            )
            val track = runCatching {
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
            }.getOrNull() ?: run {
                engineRunning = false
                return@launch
            }
            engineTrack = track
            track.play()
            val chunk = ShortArray(512)
            var phase = 0.0
            while (engineRunning) {
                val vol = if (enabled) engineVolume.coerceIn(0f, 0.28f) else 0f
                val f = engineFreq.coerceIn(35f, 340f)
                for (i in chunk.indices) {
                    phase += 2.0 * PI * f / sampleRate
                    val wave = if (engineIsBike) {
                        0.65 * sin(phase) + 0.30 * sin(phase * 2.0) + 0.15 * sin(phase * 3.0)
                    } else {
                        0.75 * sin(phase) + 0.22 * sin(phase * 1.5) + 0.10 * sin(phase * 0.5)
                    }
                    chunk[i] = (wave * vol * 32000.0).toInt().coerceIn(-32767, 32767).toShort()
                }
                track.write(chunk, 0, chunk.size)
            }
            runCatching {
                track.stop()
                track.release()
            }
            engineTrack = null
        }
    }

    fun updateEngine(baseHz: Float, speedRatio: Float, isMotorcycle: Boolean) {
        engineIsBike = isMotorcycle
        engineFreq = baseHz * (1f + speedRatio.coerceIn(0f, 1.4f) * if (isMotorcycle) 1.55f else 1.15f)
        engineVolume = 0.09f + speedRatio.coerceIn(0f, 1f) * 0.13f
    }

    fun stopEngineLoop() {
        engineRunning = false
        engineVolume = 0f
    }

    fun playHorn(isMotorcycle: Boolean) {
        val len = (sampleRate * 0.28f).toInt()
        val buf = ShortArray(len)
        val f1 = if (isMotorcycle) 480.0 else 390.0
        val f2 = if (isMotorcycle) 605.0 else 490.0
        for (i in 0 until len) {
            val t = i.toDouble() / sampleRate
            val env = when {
                t < 0.02 -> t / 0.02
                t > 0.24 -> (0.28 - t) / 0.04
                else -> 1.0
            }.coerceIn(0.0, 1.0)
            val s = 0.55 * sin(2 * PI * f1 * t) + 0.45 * sin(2 * PI * f2 * t)
            buf[i] = (s * env * 20000).toInt().toShort()
        }
        playPcm(buf, 0.42f)
    }

    fun playSplash() {
        val len = (sampleRate * 0.35f).toInt()
        val buf = ShortArray(len)
        var lp = 0f
        for (i in 0 until len) {
            val t = i.toFloat() / len
            val env = exp(-t * 5.2f)
            val noise = Random.nextFloat() * 2f - 1f
            lp = lp * 0.72f + noise * 0.28f
            buf[i] = (lp * env * 24000f).toInt().toShort()
        }
        playPcm(buf, 0.45f)
    }

    fun playBiteAlert() {
        val len = (sampleRate * 0.38f).toInt()
        val buf = ShortArray(len)
        for (i in 0 until len) {
            val t = i.toDouble() / sampleRate
            val f = if (t < 0.14) 740.0 else 1046.0
            val env = exp(-(t % 0.18) * 14.0)
            buf[i] = (sin(2 * PI * f * t) * env * 21000).toInt().toShort()
        }
        playPcm(buf, 0.5f)
    }

    fun playCatchFanfare() {
        val notes = doubleArrayOf(523.25, 659.25, 783.99, 1046.50)
        val noteLen = (sampleRate * 0.12f).toInt()
        val buf = ShortArray(noteLen * notes.size)
        for (n in notes.indices) {
            for (i in 0 until noteLen) {
                val t = i.toDouble() / sampleRate
                val env = exp(-t * 7.0)
                val v = sin(2 * PI * notes[n] * t) * env * 19000
                buf[n * noteLen + i] = v.toInt().toShort()
            }
        }
        playPcm(buf, 0.52f)
    }

    fun playSnapOrMiss() {
        val len = (sampleRate * 0.24f).toInt()
        val buf = ShortArray(len)
        for (i in 0 until len) {
            val t = i.toDouble() / sampleRate
            val f = 320.0 - t * 650.0
            val env = exp(-t * 10.0)
            buf[i] = (sin(2 * PI * f.coerceAtLeast(90.0) * t) * env * 19000).toInt().toShort()
        }
        playPcm(buf, 0.42f)
    }

    fun playClick() {
        val len = (sampleRate * 0.04f).toInt()
        val buf = ShortArray(len)
        for (i in 0 until len) {
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 80.0)
            buf[i] = (sin(2 * PI * 980.0 * t) * env * 15000).toInt().toShort()
        }
        playPcm(buf, 0.30f)
    }

    fun playDoorToggle() {
        val len = (sampleRate * 0.16f).toInt()
        val buf = ShortArray(len)
        for (i in 0 until len) {
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 18.0)
            val s = 0.7 * sin(2 * PI * 190.0 * t) + 0.3 * sin(2 * PI * 115.0 * t)
            buf[i] = (s * env * 18000).toInt().toShort()
        }
        playPcm(buf, 0.4f)
    }

    fun release() {
        stopEngineLoop()
        scope.cancel()
    }
}
