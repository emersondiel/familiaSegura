package com.example.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.data.model.FamilyCalendarEvent

object CalendarNotificationHelper {

    const val CHANNEL_ID = "family_calendar_channel"
    private const val CHANNEL_NAME = "Lembretes da Agenda Familiar"
    private const val CHANNEL_DESC = "Notificações push de compromissos e atividades familiares compartilhadas"

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val importance = NotificationManager.IMPORTANCE_HIGH
            val channel = NotificationChannel(CHANNEL_ID, CHANNEL_NAME, importance).apply {
                description = CHANNEL_DESC
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 300, 150, 300)
                setShowBadge(true)
            }
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    fun showEventReminderNotification(context: Context, event: FamilyCalendarEvent) {
        // Ensure channel exists
        createNotificationChannel(context)

        // Check POST_NOTIFICATIONS permission on Android 13+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val hasPermission = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasPermission) {
                return
            }
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            event.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

        val locationText = if (!event.locationName.isNullOrBlank()) "📍 ${event.locationName}" else "🏠 Círculo Familiar"
        val participantsText = if (event.invitedMemberNames.isNotEmpty()) {
            "👥 " + event.invitedMemberNames.joinToString(", ")
        } else if (!event.assignedMemberName.isNullOrBlank()) {
            "👤 ${event.assignedMemberName}"
        } else {
            "👥 Família"
        }
        val timeInterval = if (!event.endTimeString.isNullOrBlank()) "${event.timeString} às ${event.endTimeString}" else event.timeString
        val recurrenceInfo = if (event.isRecurring) " • ${event.recurrenceFormattedText}" else ""
        val body = "⏰ Horário: $timeInterval$recurrenceInfo • $locationText • $participantsText"

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("📅 Lembrete: ${event.title}")
            .setContentText(body)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("$body\n\n${if (event.description.isNotBlank()) "📝 " + event.description else "Compromisso familiar agendado."}")
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setSound(soundUri)
            .setVibrate(longArrayOf(0, 350, 150, 350))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(event.id.hashCode(), notification)
        } catch (e: SecurityException) {
            // Permission missing
        }
    }
}
