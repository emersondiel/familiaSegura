package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
import android.util.Log

/**
 * Detects discrete emergency SOS trigger via hardware buttons:
 * - 3 presses of volume buttons (Up or Down) within 2.5 seconds
 * - Operates reliably in the background with the screen turned OFF via LocationForegroundService
 * - Provides secret 3-pulse tactile vibration feedback without making any noise
 */
class DiscreetHardwareSosDetector(
    private val context: Context,
    private val onTriggerSos: () -> Unit
) {
    companion object {
        private const val TAG = "HardwareSosDetector"
        private const val MAX_WINDOW_MS = 2500L
        private const val DEBOUNCE_MS = 140L
        private const val REQUIRED_PRESS_COUNT = 3
        const val VOLUME_CHANGED_ACTION = "android.media.VOLUME_CHANGED_ACTION"
    }

    private val pressTimestamps = mutableListOf<Long>()
    private var lastRecordedTime = 0L
    private var isListening = false

    private val mainHandler = Handler(Looper.getMainLooper())

    private val volumeContentObserver = object : ContentObserver(mainHandler) {
        override fun onChange(selfChange: Boolean) {
            super.onChange(selfChange)
            registerHardwarePress("ContentObserver")
        }
    }

    private val hardwareBroadcastReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            when (action) {
                VOLUME_CHANGED_ACTION -> {
                    registerHardwarePress("VolumeBroadcast")
                }
                Intent.ACTION_SCREEN_OFF -> {
                    Log.d(TAG, "Screen went OFF. Discreet Hardware SOS monitoring active.")
                }
                Intent.ACTION_SCREEN_ON -> {
                    Log.d(TAG, "Screen went ON.")
                }
            }
        }
    }

    /**
     * Starts listening to volume and screen hardware events.
     */
    fun startListening() {
        if (isListening) return
        isListening = true

        try {
            val filter = IntentFilter().apply {
                addAction(VOLUME_CHANGED_ACTION)
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
            }
            context.registerReceiver(hardwareBroadcastReceiver, filter)
        } catch (e: Exception) {
            Log.e(TAG, "Error registering broadcast receiver for hardware SOS", e)
        }

        try {
            context.contentResolver.registerContentObserver(
                Settings.System.CONTENT_URI,
                true,
                volumeContentObserver
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error registering content observer for hardware SOS", e)
        }

        Log.i(TAG, "Discreet Hardware SOS detector started (Monitoring 3x volume presses)")
    }

    /**
     * Stops listening and cleans up observers.
     */
    fun stopListening() {
        if (!isListening) return
        isListening = false

        try {
            context.unregisterReceiver(hardwareBroadcastReceiver)
        } catch (_: Exception) {}

        try {
            context.contentResolver.unregisterContentObserver(volumeContentObserver)
        } catch (_: Exception) {}

        synchronized(pressTimestamps) {
            pressTimestamps.clear()
        }
        Log.i(TAG, "Discreet Hardware SOS detector stopped")
    }

    /**
     * Call when a volume key event is captured in Activity.
     * Returns true if 3 presses were detected and consumed.
     */
    fun onActivityKeyEvent(): Boolean {
        return registerHardwarePress("ActivityKeyEvent")
    }

    /**
     * Registers a single hardware press and checks if 3 consecutive presses occurred.
     */
    @Synchronized
    private fun registerHardwarePress(source: String): Boolean {
        // Only trigger if feature is enabled in settings
        if (!LocationServiceManager.isDiscreetHardwareSosEnabled.value) {
            return false
        }

        val now = System.currentTimeMillis()

        // Debounce: prevent duplicate observer and broadcast triggers for a single physical click
        if (now - lastRecordedTime < DEBOUNCE_MS) {
            return false
        }
        lastRecordedTime = now

        // Remove presses older than MAX_WINDOW_MS
        pressTimestamps.removeAll { now - it > MAX_WINDOW_MS }
        pressTimestamps.add(now)

        Log.d(TAG, "Hardware press registered from $source. Count in window: ${pressTimestamps.size}/$REQUIRED_PRESS_COUNT")

        if (pressTimestamps.size >= REQUIRED_PRESS_COUNT) {
            pressTimestamps.clear()
            Log.w(TAG, "🚨 DISCREET HARDWARE SOS DETECTED! (3 presses within ${MAX_WINDOW_MS}ms)")
            emitSilentHapticFeedback()
            onTriggerSos()
            return true
        }

        return false
    }

    /**
     * Emits 3 discreet vibration pulses (tactile confirmation) without playing any audio.
     */
    fun emitSilentHapticFeedback() {
        try {
            val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            if (vibrator?.hasVibrator() == true) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val timings = longArrayOf(0, 180, 120, 180, 120, 250)
                    val amplitudes = intArrayOf(0, 255, 0, 255, 0, 255)
                    vibrator.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(longArrayOf(0, 180, 120, 180, 120, 250), -1)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error emitting haptic feedback", e)
        }
    }
}
