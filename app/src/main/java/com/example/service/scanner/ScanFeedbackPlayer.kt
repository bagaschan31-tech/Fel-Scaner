package com.example.service.scanner

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Throttled haptic & optional tone feedback for barcode scans.
 */
class ScanFeedbackPlayer(
    private val minIntervalMs: Long = 350L,
) {
    private var lastFeedbackAtMs: Long = 0L
    private var toneGenerator: ToneGenerator? = null

    fun playFeedback(
        context: Context,
        vibrate: Boolean,
        sound: Boolean,
        nowMs: Long = System.currentTimeMillis(),
    ) {
        if (!vibrate && !sound) return
        if (lastFeedbackAtMs > 0L && (nowMs - lastFeedbackAtMs) < minIntervalMs) return
        lastFeedbackAtMs = nowMs

        if (vibrate) {
            triggerVibration(context)
        }
        if (sound) {
            triggerBeep()
        }
    }

    private fun triggerVibration(context: Context) {
        runCatching {
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator?.hasVibrator() == true) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(
                        VibrationEffect.createOneShot(55L, VibrationEffect.DEFAULT_AMPLITUDE)
                    )
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(55L)
                }
            }
        }
    }

    private fun triggerBeep() {
        runCatching {
            val generator = toneGenerator ?: ToneGenerator(AudioManager.STREAM_NOTIFICATION, 70).also {
                toneGenerator = it
            }
            generator.startTone(ToneGenerator.TONE_PROP_BEEP, 85)
        }
    }

    fun release() {
        runCatching { toneGenerator?.release() }
        toneGenerator = null
    }
}
