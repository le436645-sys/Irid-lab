package com.example.core

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.view.SoundEffectConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

enum class LabSoundType {
    TAP,
    SEND,
    RECEIVE,
    CANCEL
}

/**
 * Lightweight procedural PCM sound effects for calm, responsive UI feedback.
 * Synthesizes soft sine-envelope micro-tones in memory (no bundled media files needed),
 * respects device ringer mode, and falls back gracefully if audio output is unavailable.
 */
object LabSoundEffects {
    private const val SAMPLE_RATE = 22050
    private val audioExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "IridLabSound").apply { isDaemon = true }
    }

    @Volatile
    var isEnabled: Boolean = true

    private val tapSamples by lazy {
        synthesizeSweep(durationMs = 36, startHz = 620.0, endHz = 490.0, volume = 0.14)
    }
    private val sendSamples by lazy {
        synthesizeSweep(durationMs = 74, startHz = 510.0, endHz = 820.0, volume = 0.17)
    }
    private val receiveSamples by lazy {
        synthesizeTwoNoteChime(firstHz = 659.25, secondHz = 880.0, noteMs = 58, volume = 0.15)
    }
    private val cancelSamples by lazy {
        synthesizeSweep(durationMs = 60, startHz = 460.0, endHz = 320.0, volume = 0.14)
    }

    fun play(context: Context, view: View?, type: LabSoundType) {
        if (!isEnabled) return
        val appCtx = context.applicationContext
        val am = appCtx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (am != null && am.ringerMode != AudioManager.RINGER_MODE_NORMAL) return

        val samples = when (type) {
            LabSoundType.TAP -> tapSamples
            LabSoundType.SEND -> sendSamples
            LabSoundType.RECEIVE -> receiveSamples
            LabSoundType.CANCEL -> cancelSamples
        }

        if (type == LabSoundType.TAP) {
            // Also hint View accessibility/UI sound where appropriate if AudioTrack fails
            audioExecutor.execute {
                if (!playPcm(samples)) {
                    view?.post { view.playSoundEffect(SoundEffectConstants.CLICK) }
                }
            }
        } else {
            audioExecutor.execute {
                playPcm(samples)
            }
        }
    }

    private fun playPcm(samples: ShortArray): Boolean {
        return try {
            val bufferBytes = samples.size * 2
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
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(bufferBytes)
                .build()

            track.write(samples, 0, samples.size)
            track.play()
            val sleepMs = (samples.size * 1000L / SAMPLE_RATE) + 25L
            Thread.sleep(sleepMs)
            try {
                track.stop()
            } catch (_: IllegalStateException) {
            }
            track.release()
            true
        } catch (_: Throwable) {
            false
        }
    }

    private fun synthesizeSweep(
        durationMs: Int,
        startHz: Double,
        endHz: Double,
        volume: Double
    ): ShortArray {
        val count = (SAMPLE_RATE * durationMs) / 1000
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / count
            val freq = startHz + (endHz - startHz) * t
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val attack = (i / (SAMPLE_RATE * 0.005)).coerceIn(0.0, 1.0)
            val decay = exp(-4.8 * t)
            val env = attack * decay
            out[i] = (sin(phase) * env * volume * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }
        return out
    }

    private fun synthesizeTwoNoteChime(
        firstHz: Double,
        secondHz: Double,
        noteMs: Int,
        volume: Double
    ): ShortArray {
        val noteSamples = (SAMPLE_RATE * noteMs) / 1000
        val total = noteSamples * 2
        val out = ShortArray(total)
        val notes = doubleArrayOf(firstHz, secondHz)
        for (n in 0..1) {
            var phase = 0.0
            val offset = n * noteSamples
            for (i in 0 until noteSamples) {
                val t = i.toDouble() / noteSamples
                phase += 2.0 * PI * notes[n] / SAMPLE_RATE
                val attack = (i / (SAMPLE_RATE * 0.006)).coerceIn(0.0, 1.0)
                val decay = exp(-4.2 * t)
                val env = attack * decay
                out[offset + i] = (sin(phase) * env * volume * Short.MAX_VALUE).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    .toShort()
            }
        }
        return out
    }
}

class LabInteractionFeedback(
    private val context: Context,
    private val view: View,
    private val haptic: HapticFeedback
) {
    fun tap() {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        LabSoundEffects.play(context, view, LabSoundType.TAP)
    }

    fun send() {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        LabSoundEffects.play(context, view, LabSoundType.SEND)
    }

    fun receive() {
        LabSoundEffects.play(context, view, LabSoundType.RECEIVE)
    }

    fun cancel() {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        LabSoundEffects.play(context, view, LabSoundType.CANCEL)
    }
}

@Composable
fun rememberLabFeedback(): LabInteractionFeedback {
    val context = LocalContext.current
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    return remember(context, view, haptic) {
        LabInteractionFeedback(context, view, haptic)
    }
}
