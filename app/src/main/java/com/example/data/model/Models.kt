package com.example.data.model

enum class AlertType {
    GEOFENCE_ENTER,
    GEOFENCE_EXIT,
    LOW_BATTERY,
    SOS,
    OFFLINE,
    CALENDAR_REMINDER,
    ADMIN_WARNING,
    SOUND_ALERT,
    TEMPORARY_SHARE
}

enum class AlertSeverity {
    INFO,
    WARNING,
    CRITICAL
}

enum class HistoryRetentionPeriod(val label: String, val days: Int, val isPremiumOnly: Boolean) {
    REALTIME_ONLY("0h (Apenas Tempo Real)", 0, false),
    HOURS_24("24 Horas (Padrão)", 1, false),
    DAYS_7("7 Dias", 7, true),
    DAYS_15("15 Dias", 15, true),
    DAYS_30("30 Dias (Máximo)", 30, true);

    val isRealTimeOnly: Boolean get() = days == 0

    val cutoffMillis: Long get() = if (days == 0) System.currentTimeMillis() else System.currentTimeMillis() - (days * 24L * 3600 * 1000L)
}

enum class BatteryOptimizationMode(val label: String, val intervalSeconds: Int, val description: String) {
    HIGH_ACCURACY("Alta Precisão", 15, "GPS contínuo + Wi-Fi. Ideal para viagens e percursos rápidos."),
    BALANCED("Equilibrado (Recomendado)", 60, "Geofencing inteligente com economia adaptativa de bateria."),
    ULTRA_SAVER("Ultra Economia", 300, "Atualiza somente sob movimento significativo (sensores de passos/acelerômetro).")
}

data class FamilyMember(
    val id: String,
    val name: String,
    val relationship: String,
    val role: String,
    val avatarColorHex: String,
    val avatarInitials: String,
    val latitude: Double,
    val longitude: Double,
    val batteryPercent: Int,
    val isCharging: Boolean,
    val isOnline: Boolean,
    val speedKmh: Float = 0f,
    val lastSeenTimestamp: Long = System.currentTimeMillis(),
    val isGhostMode: Boolean = false,
    val ghostModeUntilMillis: Long? = null,
    val isAdmin: Boolean = false,
    val currentZoneName: String? = null,
    val headingDegrees: Float = 0f,
    val email: String? = null,
    val status: String = "ACTIVE", // "ACTIVE" or "PENDING_INVITE"
    val isLiveSharingTemporary: Boolean = false,
    val temporaryShareDestination: String? = null
) {
    val isChild: Boolean
        get() = relationship.contains("Filh", ignoreCase = true) ||
                relationship.contains("Crian", ignoreCase = true) ||
                role.contains("Filh", ignoreCase = true) ||
                role.contains("Crian", ignoreCase = true) ||
                name.contains("Filh", ignoreCase = true) ||
                name.contains("Lucas", ignoreCase = true) ||
                name.contains("Sofia", ignoreCase = true) ||
                id in listOf("mem_son", "mem_daughter")

    val isProtectedParent: Boolean
        get() = relationship.contains("Pai", ignoreCase = true) ||
                relationship.contains("Mãe", ignoreCase = true) ||
                relationship.contains("Mae", ignoreCase = true) ||
                role.contains("Pai", ignoreCase = true) ||
                role.contains("Mãe", ignoreCase = true) ||
                role.contains("Mae", ignoreCase = true) ||
                id == "mem_user" || id == "mem_mother"

    val isGhostModeActive: Boolean
        get() = isGhostMode && (ghostModeUntilMillis == null || System.currentTimeMillis() < ghostModeUntilMillis)

    val ghostModeRemainingFormatted: String
        get() {
            if (!isGhostMode) return ""
            val until = ghostModeUntilMillis ?: return "máx. 6h"
            val remaining = until - System.currentTimeMillis()
            if (remaining <= 0) return "expirado"
            val totalMinutes = (remaining / 60000L).toInt()
            val hours = totalMinutes / 60
            val mins = totalMinutes % 60
            return if (hours > 0) "${hours}h ${mins}m" else "${mins}m"
        }
}

data class TemporaryShareSession(
    val isActive: Boolean = false,
    val startedAtMillis: Long = 0L,
    val expiresAtMillis: Long? = null, // null = until arrival at destination
    val durationMinutes: Int? = null, // 15, 30, 60, 120, null for arrival
    val destinationName: String? = null,
    val destinationLat: Double? = null,
    val destinationLng: Double? = null,
    val destinationZoneId: String? = null,
    val destinationRadiusMeters: Double = 150.0,
    val memberId: String = "mem_user",
    val memberName: String = "Você"
) {
    val isExpired: Boolean
        get() = isActive && expiresAtMillis != null && System.currentTimeMillis() >= expiresAtMillis

    val remainingMillis: Long
        get() = if (expiresAtMillis != null) (expiresAtMillis - System.currentTimeMillis()).coerceAtLeast(0L) else 0L

    val remainingFormatted: String
        get() {
            if (!isActive) return ""
            if (expiresAtMillis == null) {
                return if (!destinationName.isNullOrBlank()) "Até chegar em $destinationName" else "Até a chegada"
            }
            val remaining = remainingMillis
            if (remaining <= 0) return "Expirado"
            val totalSeconds = remaining / 1000L
            val minutes = (totalSeconds / 60L).toInt()
            val seconds = (totalSeconds % 60L).toInt()
            val hours = minutes / 60
            val mins = minutes % 60
            return if (hours > 0) "${hours}h ${mins}m" else "${mins}m ${seconds}s"
        }
}

data class SafeZone(
    val id: String,
    val name: String,
    val category: String,
    val latitude: Double,
    val longitude: Double,
    val radiusMeters: Double,
    val alertOnEnter: Boolean = true,
    val alertOnExit: Boolean = true,
    val colorHex: String = "#10B981"
)

data class AlertEvent(
    val id: String,
    val memberId: String,
    val memberName: String,
    val type: AlertType,
    val title: String,
    val description: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isRead: Boolean = false,
    val severity: AlertSeverity = AlertSeverity.INFO
)

data class LocationBreadcrumb(
    val id: Long = 0,
    val memberId: String,
    val latitude: Double,
    val longitude: Double,
    val timestamp: Long,
    val speedKmh: Float = 0f
)

data class FamilyGroup(
    val id: String = "group_fam_1",
    val name: String = "Família Silva",
    val inviteCode: String = "FAM-7892",
    val adminMemberId: String = "mem_user"
)

enum class EventRecurrenceType(val label: String, val shortLabel: String) {
    NONE("Não repete", "Único"),
    WEEKLY("Semanal", "Semanal"),
    WORKDAYS("Segunda a Sexta", "Dias Úteis"),
    DAILY("Diariamente", "Diário"),
    MONTHLY("Mensal", "Mensal")
}

data class FamilyCalendarEvent(
    val id: String,
    val title: String,
    val description: String = "",
    val dateMillis: Long,
    val timeString: String, // e.g. "17:30"
    val endTimeString: String? = null, // e.g. "18:30"
    val recurrenceType: EventRecurrenceType = EventRecurrenceType.NONE,
    val recurrenceDaysOfWeek: List<Int> = emptyList(), // e.g. [Calendar.MONDAY (2)]
    val locationName: String? = null,
    val safeZoneId: String? = null,
    val assignedMemberId: String? = null,
    val assignedMemberName: String? = null,
    val invitedMemberIds: List<String> = emptyList(), // Lista de membros convidados
    val invitedMemberNames: List<String> = emptyList(),
    val category: String = "Geral", // Escola, Saúde, Esporte, Lazer, Rotina
    val isCompleted: Boolean = false,
    val reminderEnabled: Boolean = true,
    val reminderMinutesBefore: Int = 15,
    val reminderTriggered: Boolean = false
) {
    val isRecurring: Boolean
        get() = recurrenceType != EventRecurrenceType.NONE

    val recurrenceFormattedText: String
        get() = when (recurrenceType) {
            EventRecurrenceType.NONE -> ""
            EventRecurrenceType.DAILY -> "🔁 Diariamente"
            EventRecurrenceType.WORKDAYS -> "🔁 Seg a Sex (Dias Úteis)"
            EventRecurrenceType.MONTHLY -> "🔁 Mensal"
            EventRecurrenceType.WEEKLY -> {
                if (recurrenceDaysOfWeek.isEmpty()) {
                    "🔁 Semanal"
                } else if (recurrenceDaysOfWeek.size == 1) {
                    val dayName = when (recurrenceDaysOfWeek.first()) {
                        2 -> "Toda Segunda-feira"
                        3 -> "Toda Terça-feira"
                        4 -> "Toda Quarta-feira"
                        5 -> "Toda Quinta-feira"
                        6 -> "Toda Sexta-feira"
                        7 -> "Todo Sábado"
                        1 -> "Todo Domingo"
                        else -> "Semanal"
                    }
                    "🔁 $dayName"
                } else {
                    val days = recurrenceDaysOfWeek.sorted().mapNotNull {
                        when (it) {
                            2 -> "Seg"
                            3 -> "Ter"
                            4 -> "Qua"
                            5 -> "Qui"
                            6 -> "Sex"
                            7 -> "Sáb"
                            1 -> "Dom"
                            else -> null
                        }
                    }.joinToString(", ")
                    "🔁 Toda $days"
                }
            }
        }
}

