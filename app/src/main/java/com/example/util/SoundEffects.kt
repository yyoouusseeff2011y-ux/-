package com.example.util

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.Ringtone
import android.media.RingtoneManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.exp
import kotlin.math.sin

enum class BobiSoundType {
    LIKE,
    COMMENT,
    SEND,
    FOLLOW,
    CAMERA,
    SHARE,
    OPEN_CHAT,
    CLICK
}

object SoundEffects {
    @Volatile
    var enabled: Boolean = true

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var activeRingtone: Ringtone? = null

    fun play(type: BobiSoundType) {
        if (!enabled) return
        val (freqHz, durationMs, secondFreqHz) = when (type) {
            BobiSoundType.LIKE -> Triple(660.0, 75, 880.0)
            BobiSoundType.COMMENT -> Triple(520.0, 55, 620.0)
            BobiSoundType.SEND -> Triple(587.0, 65, 784.0)
            BobiSoundType.FOLLOW -> Triple(494.0, 70, 659.0)
            BobiSoundType.CAMERA -> Triple(920.0, 45, 420.0)
            BobiSoundType.SHARE -> Triple(540.0, 60, 720.0)
            BobiSoundType.OPEN_CHAT -> Triple(440.0, 50, 554.0)
            BobiSoundType.CLICK -> Triple(480.0, 35, 0.0)
        }
        scope.launch {
            playWarmTone(freqHz, durationMs, secondFreqHz)
        }
    }

    fun startRingtone(context: Context) {
        try {
            stopRingtone()
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val ringtone = RingtoneManager.getRingtone(context.applicationContext, uri)
            activeRingtone = ringtone
            ringtone?.play()
        } catch (_: Exception) {
        }
    }

    fun stopRingtone() {
        try {
            activeRingtone?.stop()
            activeRingtone = null
        } catch (_: Exception) {
        }
    }

    private fun playWarmTone(freq1: Double, durationMs: Int, freq2: Double) {
        try {
            val sampleRate = 22050
            val count = (sampleRate * durationMs) / 1000
            if (count <= 0) return
            val samples = ShortArray(count)
            val split = count / 2
            for (i in 0 until count) {
                val t = i.toDouble() / sampleRate
                val f = if (freq2 > 0.0 && i >= split) freq2 else freq1
                val env = exp(-5.0 * i / count)
                val wave = sin(2.0 * Math.PI * f * t) * env * 0.25
                samples[i] = (wave * Short.MAX_VALUE).toInt().toShort()
            }
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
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
            Thread.sleep(durationMs.toLong() + 30L)
            track.release()
        } catch (_: Exception) {
        }
    }
}
