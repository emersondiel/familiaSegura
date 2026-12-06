package com.example.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.AlertEntity
import com.example.data.local.AppDatabase
import com.example.data.local.SessionPreferencesManager
import com.example.data.model.AlertSeverity
import com.example.data.model.AlertType
import com.example.data.model.FamilyMember
import com.example.data.remote.FirestoreSyncService
import com.example.util.SoundAlertManager
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Serviço de notificações push em nuvem (Firebase Cloud Messaging).
 * Garante entrega prioritária de SOS, Alarme Sonoro remoto, entrada/saída de Zonas Seguras
 * e lembretes familiares mesmo quando o aplicativo está encerrado.
 */
class FamilyFirebaseMessagingService : FirebaseMessagingService() {

    companion object {
        private const val TAG = "FamilyFCMService"
        private const val EMERGENCY_CHANNEL_ID = "family_emergency_alerts_channel"
        private const val GENERAL_CHANNEL_ID = "family_general_alerts_channel"
    }

    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.i(TAG, "Novo token FCM registrado.")
        SessionPreferencesManager.setFcmToken(applicationContext, token)

        serviceScope.launch {
            try {
                val userId = SessionPreferencesManager.getUserId(applicationContext)
                val groupCode = SessionPreferencesManager.getGroupCode(applicationContext)
                val db = AppDatabase.getInstance(applicationContext)
                val me = db.memberDao().getMemberById(userId)
                if (me != null) {
                    val member = FamilyMember(
                        id = me.id,
                        name = me.name,
                        relationship = me.relationship,
                        role = me.role,
                        avatarColorHex = me.avatarColorHex,
                        avatarInitials = me.avatarInitials,
                        latitude = me.latitude,
                        longitude = me.longitude,
                        batteryPercent = me.batteryPercent,
                        isCharging = me.isCharging,
                        isOnline = me.isOnline,
                        speedKmh = me.speedKmh,
                        lastSeenTimestamp = me.lastSeenTimestamp,
                        isGhostMode = me.isGhostMode,
                        ghostModeUntilMillis = me.ghostModeUntilMillis,
                        isAdmin = me.isAdmin,
                        currentZoneName = me.currentZoneName,
                        headingDegrees = me.headingDegrees,
                        email = me.email,
                        status = me.status,
                        isLiveSharingTemporary = me.isLiveSharingTemporary,
                        temporaryShareDestination = me.temporaryShareDestination
                    )
                    FirestoreSyncService(applicationContext).publishDeviceLocation(groupCode, member)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Aviso ao sincronizar token FCM: ${e.message}")
            }
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        ensureChannels()

        val data = remoteMessage.data
        val typeRaw = data["type"] ?: AlertType.SOS.name
        val alertType = runCatching { AlertType.valueOf(typeRaw) }.getOrDefault(AlertType.SOS)
        val severityRaw = data["severity"] ?: if (alertType == AlertType.SOS || alertType == AlertType.SOUND_ALERT) {
            AlertSeverity.CRITICAL.name
        } else {
            AlertSeverity.INFO.name
        }

        val title = data["title"]
            ?: remoteMessage.notification?.title
            ?: "Alerta Família Segura"
        val body = data["description"]
            ?: data["body"]
            ?: remoteMessage.notification?.body
            ?: "Nova atualização importante no seu grupo familiar."
        val memberId = data["memberId"] ?: ""
        val memberName = data["memberName"] ?: "Familiar"
        val currentUserId = SessionPreferencesManager.getUserId(applicationContext)

        // Salva no histórico local de alertas
        serviceScope.launch {
            try {
                val db = AppDatabase.getInstance(applicationContext)
                db.alertDao().insertAlert(
                    AlertEntity(
                        id = data["id"] ?: UUID.randomUUID().toString(),
                        memberId = memberId,
                        memberName = memberName,
                        type = alertType.name,
                        title = title,
                        description = body,
                        timestamp = System.currentTimeMillis(),
                        isRead = false,
                        severity = severityRaw
                    )
                )
            } catch (e: Exception) {
                Log.e(TAG, "Erro ao gravar alerta FCM no Room: ${e.message}")
            }
        }

        // Aciona sirene prioritária se for Alarme Sonoro direcionado a este aparelho
        if (alertType == AlertType.SOUND_ALERT && (memberId.isBlank() || memberId == currentUserId)) {
            SoundAlertManager.triggerSoundAlert(
                context = applicationContext,
                targetMemberName = memberName,
                durationSeconds = 15
            )
        }

        showSystemNotification(
            title = title,
            body = body,
            isCritical = severityRaw == AlertSeverity.CRITICAL.name || alertType == AlertType.SOS || alertType == AlertType.SOUND_ALERT
        )
    }

    private fun showSystemNotification(title: String, body: String, isCritical: Boolean) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            UUID.randomUUID().hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val channelId = if (isCritical) EMERGENCY_CHANNEL_ID else GENERAL_CHANNEL_ID
        val priority = if (isCritical) NotificationCompat.PRIORITY_MAX else NotificationCompat.PRIORITY_HIGH

        val notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_location_service)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(priority)
            .setCategory(if (isCritical) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_EVENT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        manager.notify((System.currentTimeMillis() % Int.MAX_VALUE).toInt(), notification)
    }

    private fun ensureChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val emergency = NotificationChannel(
                EMERGENCY_CHANNEL_ID,
                "Emergências SOS e Alarme Sonoro",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alertas críticos de socorro SOS e sirene familiar"
                enableVibration(true)
            }
            val general = NotificationChannel(
                GENERAL_CHANNEL_ID,
                "Zonas Seguras e Avisos da Família",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Notificações de chegada/saída de zonas seguras e agenda compartilhada"
            }
            manager.createNotificationChannel(emergency)
            manager.createNotificationChannel(general)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }
}
