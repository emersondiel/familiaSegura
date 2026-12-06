package com.example.service

import android.content.Context
import android.content.Intent
import android.location.Location
import android.os.Build
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Singleton state manager for the Foreground Location Service.
 * Bridges background location tracking with Compose UI and ViewModels.
 */
object LocationServiceManager {
    private const val TAG = "LocationServiceManager"

    private val _isTracking = MutableStateFlow(false)
    val isTracking: StateFlow<Boolean> = _isTracking.asStateFlow()

    private val _currentLocation = MutableStateFlow<Location?>(null)
    val currentLocation: StateFlow<Location?> = _currentLocation.asStateFlow()

    private val _lastUpdateTimestamp = MutableStateFlow(0L)
    val lastUpdateTimestamp: StateFlow<Long> = _lastUpdateTimestamp.asStateFlow()

    private val _isDiscreetHardwareSosEnabled = MutableStateFlow(true)
    val isDiscreetHardwareSosEnabled: StateFlow<Boolean> = _isDiscreetHardwareSosEnabled.asStateFlow()

    private val _hardwareSosTriggerEvents = kotlinx.coroutines.flow.MutableSharedFlow<Pair<Double, Double>>(extraBufferCapacity = 1)
    val hardwareSosTriggerEvents: kotlinx.coroutines.flow.SharedFlow<Pair<Double, Double>> = _hardwareSosTriggerEvents

    fun setDiscreetHardwareSosEnabled(enabled: Boolean) {
        _isDiscreetHardwareSosEnabled.value = enabled
    }

    fun notifyHardwareSosTriggered(lat: Double, lng: Double) {
        _hardwareSosTriggerEvents.tryEmit(lat to lng)
    }

    internal fun setTrackingActive(active: Boolean) {
        _isTracking.value = active
    }

    internal fun updateLocation(location: Location) {
        _currentLocation.value = location
        _lastUpdateTimestamp.value = System.currentTimeMillis()
    }

    /**
     * Starts the Foreground Location Service.
     */
    fun start(context: Context) {
        val intent = Intent(context, LocationForegroundService::class.java).apply {
            action = LocationForegroundService.ACTION_START
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start LocationForegroundService", e)
        }
    }

    /**
     * Stops the Foreground Location Service.
     */
    fun stop(context: Context) {
        val intent = Intent(context, LocationForegroundService::class.java).apply {
            action = LocationForegroundService.ACTION_STOP
        }
        try {
            context.startService(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to stop LocationForegroundService", e)
        }
    }

    /**
     * Toggles the background tracking service.
     */
    fun toggle(context: Context) {
        if (_isTracking.value) {
            stop(context)
        } else {
            start(context)
        }
    }
}
