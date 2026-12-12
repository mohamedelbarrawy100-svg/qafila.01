package com.example.core

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Provides immediate non-blocking auditory + haptic emergency cues when an urgent
 * health deterioration alert or pilgrim SOS arrives in the supervisor workspace.
 */
object EmergencyAlarmHelper {
    private val alarmScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var activeFeedbackJob: Job? = null
    private var activeToneGen: ToneGenerator? = null

    fun triggerEmergencyFeedback(context: Context) {
        stopEmergencyFeedback()
        val settings = AppSettingsStore.current()
        if (settings.emergencyVibrationEnabled) {
            triggerVibrationPulse(context.applicationContext)
        }
        if (!settings.emergencySoundEnabled) return

        activeFeedbackJob = alarmScope.launch {
            runCatching {
                val tone = ToneGenerator(AudioManager.STREAM_ALARM, 85)
                activeToneGen = tone
                // Three distinct urgent medical alert chimes
                repeat(3) { idx ->
                    tone.startTone(ToneGenerator.TONE_SUP_PIP, 240)
                    delay(320L)
                    if (idx < 2) delay(160L)
                }
            }
            runCatching {
                activeToneGen?.release()
            }
            activeToneGen = null
        }
    }

    fun stopEmergencyFeedback() {
        activeFeedbackJob?.cancel()
        activeFeedbackJob = null
        runCatching { activeToneGen?.stopTone() }
        runCatching { activeToneGen?.release() }
        activeToneGen = null
    }

    private fun triggerVibrationPulse(context: Context) {
        runCatching {
            val pattern = longArrayOf(0L, 300L, 140L, 300L, 140L, 450L)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                val vibrator = vm?.defaultVibrator
                if (vibrator?.hasVibrator() == true) {
                    vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
                }
            } else {
                @Suppress("DEPRECATION")
                val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                if (vibrator?.hasVibrator() == true) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
                    } else {
                        @Suppress("DEPRECATION")
                        vibrator.vibrate(pattern, -1)
                    }
                }
            }
        }
    }
}
