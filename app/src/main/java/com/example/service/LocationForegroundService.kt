package com.example.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.AlertEntity
import com.example.data.local.AppDatabase
import com.example.data.local.BreadcrumbEntity
import com.example.data.local.SessionPreferencesManager
import com.example.data.model.AlertEvent
import com.example.data.model.AlertSeverity
import com.example.data.model.AlertType
import com.example.data.model.BatteryOptimizationMode
import com.example.data.model.FamilyMember
import com.example.data.remote.FirestoreSyncService
import com.example.data.repository.FamilyRepository
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class LocationForegroundService : Service() {

    companion object {
        private const val TAG = "LocationForegroundServ"
        const val ACTION_START = "com.example.service.action.START"
        const val ACTION_STOP = "com.example.service.action.STOP"

        private const val NOTIFICATION_CHANNEL_ID = "family_location_tracking_channel"
        private const val NOTIFICATION_ID = 1001
        private const val CLOUD_SYNC_MIN_INTERVAL_MS = 10_000L
        private const val CLOUD_SYNC_MIN_DISTANCE_M = 15.0
    }

    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(Dispatchers.IO + serviceJob)

    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var notificationManager: NotificationManager
    private lateinit var firestoreSync: FirestoreSyncService

    private var isTracking = false
    private var hardwareSosDetector: DiscreetHardwareSosDetector? = null

    private var lastCloudSyncTimeMs: Long = 0L
    private var lastCloudLat: Double = 0.0
    private var lastCloudLng: Double = 0.0
    private val occupiedZoneIds = mutableSetOf<String>()
    private var zonesInitialized = false

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            val location = result.lastLocation ?: return
            handleLocationUpdate(location)
        }
    }

    override fun onCreate() {
        super.onCreate()
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        firestoreSync = FirestoreSyncService(applicationContext)
        createNotificationChannel()

        // Inicia o detector discreto de SOS por hardware (3x botões de volume com tela apagada)
        hardwareSosDetector = DiscreetHardwareSosDetector(this) {
            if (SessionPreferencesManager.isDiscreetSosEnabled(applicationContext)) {
                handleHardwareSosTriggered()
            }
        }
        hardwareSosDetector?.startListening()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: ACTION_START
        when (action) {
            ACTION_STOP -> {
                Log.d(TAG, "Stopping location foreground service requested")
                stopTracking()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START -> {
                Log.d(TAG, "Starting location foreground service requested")
                startTracking()
                return START_STICKY
            }
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startTracking() {
        if (isTracking) {
            Log.d(TAG, "Service is already tracking")
            return
        }

        val hasFine = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasFine && !hasCoarse) {
            Log.w(TAG, "Location permissions missing. Stopping foreground service.")
            stopSelf()
            return
        }

        val initialNotification = buildNotification(null)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                initialNotification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            )
        } else {
            startForeground(NOTIFICATION_ID, initialNotification)
        }

        val batteryMode = SessionPreferencesManager.getBatteryMode(applicationContext)
        val (priority, intervalMs, minDistanceM) = when (batteryMode) {
            BatteryOptimizationMode.HIGH_ACCURACY -> Triple(Priority.PRIORITY_HIGH_ACCURACY, 5_000L, 2f)
            BatteryOptimizationMode.BALANCED -> Triple(Priority.PRIORITY_BALANCED_POWER_ACCURACY, 15_000L, 8f)
            BatteryOptimizationMode.ULTRA_SAVER -> Triple(Priority.PRIORITY_BALANCED_POWER_ACCURACY, 60_000L, 25f)
        }

        val locationRequest = LocationRequest.Builder(priority, intervalMs)
            .setMinUpdateIntervalMillis(intervalMs / 2)
            .setMinUpdateDistanceMeters(minDistanceM)
            .build()

        try {
            fusedLocationClient.requestLocationUpdates(
                locationRequest,
                locationCallback,
                Looper.getMainLooper()
            )
            isTracking = true
            LocationServiceManager.setTrackingActive(true)
            Log.i(TAG, "FusedLocationProviderClient started in foreground service (${batteryMode.name})")
        } catch (e: SecurityException) {
            Log.e(TAG, "SecurityException starting location updates", e)
            stopSelf()
        }
    }

    private fun stopTracking() {
        if (!isTracking) return
        try {
            fusedLocationClient.removeLocationUpdates(locationCallback)
        } catch (e: Exception) {
            Log.e(TAG, "Error removing location updates", e)
        }
        isTracking = false
        LocationServiceManager.setTrackingActive(false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
    }

    private fun handleLocationUpdate(location: Location) {
        LocationServiceManager.updateLocation(location)

        val batteryPct = getBatteryPercentage()
        val isCharging = getIsCharging()
        val speedKmh = location.speed * 3.6f

        serviceScope.launch {
            try {
                val userId = SessionPreferencesManager.getUserId(applicationContext)
                val groupCode = SessionPreferencesManager.getGroupCode(applicationContext)
                val profile = SessionPreferencesManager.getUserProfile(applicationContext)
                val retention = SessionPreferencesManager.getHistoryRetention(applicationContext)

                val db = AppDatabase.getInstance(applicationContext)
                val now = System.currentTimeMillis()

                // Avalia Zonas Seguras em 2º plano (mesmo com tela bloqueada ou UI fechada)
                val safeZones = db.safeZoneDao().getAllZonesSync()
                var activeZoneName: String? = null

                for (zone in safeZones) {
                    val dist = FamilyRepository.calculateDistanceMeters(
                        location.latitude,
                        location.longitude,
                        zone.latitude,
                        zone.longitude
                    )
                    val isInside = dist <= zone.radiusMeters
                    if (isInside && activeZoneName == null) {
                        activeZoneName = zone.name
                    }

                    if (!zonesInitialized) {
                        if (isInside) occupiedZoneIds.add(zone.id)
                    } else if (isInside && !occupiedZoneIds.contains(zone.id)) {
                        occupiedZoneIds.add(zone.id)
                        if (zone.alertOnEnter) {
                            emitBackgroundGeofenceAlert(
                                db = db,
                                groupCode = groupCode,
                                userId = userId,
                                userName = profile.name,
                                zoneName = zone.name,
                                entered = true,
                                lat = location.latitude,
                                lng = location.longitude
                            )
                        }
                    } else if (!isInside && occupiedZoneIds.contains(zone.id)) {
                        occupiedZoneIds.remove(zone.id)
                        if (zone.alertOnExit) {
                            emitBackgroundGeofenceAlert(
                                db = db,
                                groupCode = groupCode,
                                userId = userId,
                                userName = profile.name,
                                zoneName = zone.name,
                                entered = false,
                                lat = location.latitude,
                                lng = location.longitude
                            )
                        }
                    }
                }
                zonesInitialized = true

                db.memberDao().updateLocationAndBattery(
                    id = userId,
                    lat = location.latitude,
                    lng = location.longitude,
                    speed = speedKmh,
                    heading = location.bearing,
                    timestamp = now,
                    battery = batteryPct,
                    isCharging = isCharging,
                    currentZone = activeZoneName
                )

                // Respeita o modo de privacidade 0h (Apenas Tempo Real)
                if (!retention.isRealTimeOnly) {
                    db.breadcrumbDao().insertBreadcrumb(
                        BreadcrumbEntity(
                            memberId = userId,
                            latitude = location.latitude,
                            longitude = location.longitude,
                            timestamp = now,
                            speedKmh = speedKmh
                        )
                    )
                }

                // Sincroniza coordenadas na nuvem em 2º plano com controle inteligente de frequência/distância
                val movedMeters = if (lastCloudLat == 0.0 && lastCloudLng == 0.0) Double.MAX_VALUE
                else FamilyRepository.calculateDistanceMeters(lastCloudLat, lastCloudLng, location.latitude, location.longitude)

                if ((now - lastCloudSyncTimeMs) >= CLOUD_SYNC_MIN_INTERVAL_MS || movedMeters >= CLOUD_SYNC_MIN_DISTANCE_M) {
                    val memberEntity = db.memberDao().getMemberById(userId)
                    val isGhost = memberEntity?.isGhostMode == true &&
                            (memberEntity.ghostModeUntilMillis == null || now < memberEntity.ghostModeUntilMillis)

                    val cloudMember = FamilyMember(
                        id = userId,
                        name = memberEntity?.name ?: profile.name,
                        relationship = memberEntity?.relationship ?: profile.relationship,
                        role = memberEntity?.role ?: profile.role,
                        avatarColorHex = memberEntity?.avatarColorHex ?: "#0284C7",
                        avatarInitials = memberEntity?.avatarInitials ?: profile.name.take(2).uppercase().ifEmpty { "EU" },
                        latitude = location.latitude,
                        longitude = location.longitude,
                        batteryPercent = batteryPct,
                        isCharging = isCharging,
                        isOnline = true,
                        speedKmh = speedKmh,
                        lastSeenTimestamp = now,
                        isGhostMode = isGhost,
                        ghostModeUntilMillis = memberEntity?.ghostModeUntilMillis,
                        isAdmin = memberEntity?.isAdmin ?: profile.isAdmin,
                        currentZoneName = activeZoneName,
                        headingDegrees = location.bearing,
                        email = memberEntity?.email ?: profile.email,
                        status = "ACTIVE",
                        isLiveSharingTemporary = memberEntity?.isLiveSharingTemporary ?: false,
                        temporaryShareDestination = memberEntity?.temporaryShareDestination
                    )
                    firestoreSync.publishDeviceLocation(groupCode, cloudMember)
                    lastCloudSyncTimeMs = now
                    lastCloudLat = location.latitude
                    lastCloudLng = location.longitude
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error saving/syncing location in background", e)
            }
        }

        val updatedNotification = buildNotification(location)
        notificationManager.notify(NOTIFICATION_ID, updatedNotification)
    }

    private suspend fun emitBackgroundGeofenceAlert(
        db: AppDatabase,
        groupCode: String,
        userId: String,
        userName: String,
        zoneName: String,
        entered: Boolean,
        lat: Double,
        lng: Double
    ) {
        val now = System.currentTimeMillis()
        val type = if (entered) AlertType.GEOFENCE_ENTER else AlertType.GEOFENCE_EXIT
        val severity = if (entered) AlertSeverity.INFO else AlertSeverity.WARNING
        val title = if (entered) "Chegada em Zona Segura" else "Saída de Zona Segura"
        val desc = if (entered) "$userName entrou na zona segura \"$zoneName\"." else "$userName saiu da zona segura \"$zoneName\"."

        val entity = AlertEntity(
            id = UUID.randomUUID().toString(),
            memberId = userId,
            memberName = userName,
            type = type.name,
            title = title,
            description = desc,
            timestamp = now,
            isRead = false,
            severity = severity.name
        )
        db.alertDao().insertAlert(entity)

        val alertEvent = AlertEvent(
            id = entity.id,
            memberId = userId,
            memberName = userName,
            type = type,
            title = title,
            description = desc,
            timestamp = now,
            isRead = false,
            severity = severity
        )
        firestoreSync.publishAlert(groupCode, alertEvent, lat, lng)
    }

    private fun buildNotification(location: Location?): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openAppPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, LocationForegroundService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        val currentTime = timeFormat.format(Date())

        val contentText = if (location != null) {
            val speedKmh = location.speed * 3.6f
            "GPS: %.4f, %.4f • %.0f km/h • %s".format(
                location.latitude,
                location.longitude,
                speedKmh,
                currentTime
            )
        } else {
            "Sincronizando satélites GPS em segundo plano..."
        }

        return NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)
            .setContentTitle("Família Segura • Proteção em Segundo Plano")
            .setContentText(contentText)
            .setSmallIcon(R.drawable.ic_location_service)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openAppPendingIntent)
            .addAction(
                android.R.drawable.ic_media_pause,
                "Pausar",
                stopPendingIntent
            )
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                "Rastreamento em Segundo Plano",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Notificação contínua do serviço de localização para proteção em tempo real da família"
                setShowBadge(false)
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun getBatteryPercentage(): Int {
        return try {
            val batteryStatus: Intent? = IntentFilter(Intent.ACTION_BATTERY_CHANGED).let { ifilter ->
                applicationContext.registerReceiver(null, ifilter)
            }
            val level: Int = batteryStatus?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale: Int = batteryStatus?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
            if (level >= 0 && scale > 0) (level * 100 / scale) else 90
        } catch (_: Exception) {
            90
        }
    }

    private fun getIsCharging(): Boolean {
        return try {
            val batteryStatus: Intent? = IntentFilter(Intent.ACTION_BATTERY_CHANGED).let { ifilter ->
                applicationContext.registerReceiver(null, ifilter)
            }
            val plugged: Int = batteryStatus?.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1) ?: -1
            plugged == BatteryManager.BATTERY_PLUGGED_AC ||
                    plugged == BatteryManager.BATTERY_PLUGGED_USB ||
                    plugged == BatteryManager.BATTERY_PLUGGED_WIRELESS
        } catch (_: Exception) {
            false
        }
    }

    private fun handleHardwareSosTriggered() {
        Log.w(TAG, "🚨 Hardware SOS Trigger received in LocationForegroundService!")
        serviceScope.launch {
            try {
                val userId = SessionPreferencesManager.getUserId(applicationContext)
                val groupCode = SessionPreferencesManager.getGroupCode(applicationContext)
                val profile = SessionPreferencesManager.getUserProfile(applicationContext)
                val db = AppDatabase.getInstance(applicationContext)
                val memberEntity = db.memberDao().getMemberById(userId)

                val lastLoc = LocationServiceManager.currentLocation.value
                val lat = lastLoc?.latitude ?: memberEntity?.latitude ?: 0.0
                val lng = lastLoc?.longitude ?: memberEntity?.longitude ?: 0.0
                val now = System.currentTimeMillis()
                val senderDisplayName = "${memberEntity?.name ?: profile.name} (SOS Discreto por Hardware)"

                val alertEntity = AlertEntity(
                    id = "alert_sos_discreet_$now",
                    memberId = userId,
                    memberName = senderDisplayName,
                    type = "SOS",
                    title = "🚨 EMERGÊNCIA SOS DISCRETA ACIONADA!",
                    description = "Disparo de emergência silencioso por botões de volume (3x com tela apagada). Coordenadas: Lat %.4f, Lng %.4f".format(lat, lng),
                    timestamp = now,
                    isRead = false,
                    severity = "CRITICAL"
                )
                db.alertDao().insertAlert(alertEntity)

                val alertEvent = AlertEvent(
                    id = alertEntity.id,
                    memberId = alertEntity.memberId,
                    memberName = alertEntity.memberName,
                    type = AlertType.SOS,
                    title = alertEntity.title,
                    description = alertEntity.description,
                    timestamp = now,
                    severity = AlertSeverity.CRITICAL,
                    isRead = false
                )

                // Publica no grupo familiar real em nuvem
                firestoreSync.publishSosAlert(
                    groupId = groupCode,
                    alert = alertEvent,
                    latitude = lat,
                    longitude = lng
                )

                LocationServiceManager.notifyHardwareSosTriggered(lat, lng)

                db.memberDao().updateLocationAndBattery(
                    id = userId,
                    lat = lat,
                    lng = lng,
                    speed = 0f,
                    heading = 0f,
                    timestamp = now,
                    battery = getBatteryPercentage(),
                    isCharging = getIsCharging(),
                    currentZone = "🚨 SOS Discreto Disparado"
                )
            } catch (e: Exception) {
                Log.e(TAG, "Error handling hardware SOS trigger", e)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        stopTracking()
        hardwareSosDetector?.stopListening()
        hardwareSosDetector = null
        serviceScope.cancel()
        Log.i(TAG, "LocationForegroundService destroyed")
    }
}
