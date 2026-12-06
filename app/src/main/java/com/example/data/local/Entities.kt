package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.AlertSeverity
import com.example.data.model.AlertType

@Entity(tableName = "family_members")
data class MemberEntity(
    @PrimaryKey val id: String,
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
    val speedKmh: Float,
    val lastSeenTimestamp: Long,
    val isGhostMode: Boolean,
    val ghostModeUntilMillis: Long? = null,
    val isAdmin: Boolean = false,
    val currentZoneName: String?,
    val headingDegrees: Float,
    val email: String? = null,
    val status: String = "ACTIVE",
    val isLiveSharingTemporary: Boolean = false,
    val temporaryShareDestination: String? = null
)

@Entity(tableName = "safe_zones")
data class SafeZoneEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String,
    val latitude: Double,
    val longitude: Double,
    val radiusMeters: Double,
    val alertOnEnter: Boolean,
    val alertOnExit: Boolean,
    val colorHex: String
)

@Entity(tableName = "family_alerts")
data class AlertEntity(
    @PrimaryKey val id: String,
    val memberId: String,
    val memberName: String,
    val type: String, // from AlertType.name
    val title: String,
    val description: String,
    val timestamp: Long,
    val isRead: Boolean,
    val severity: String // from AlertSeverity.name
)

@Entity(tableName = "location_breadcrumbs")
data class BreadcrumbEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val memberId: String,
    val latitude: Double,
    val longitude: Double,
    val timestamp: Long,
    val speedKmh: Float
)

@Entity(tableName = "family_calendar_events")
data class CalendarEventEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val dateMillis: Long,
    val timeString: String,
    val endTimeString: String? = null,
    val recurrenceType: String = "NONE",
    val recurrenceDaysOfWeek: List<Int> = emptyList(),
    val locationName: String?,
    val safeZoneId: String?,
    val assignedMemberId: String?,
    val assignedMemberName: String?,
    val invitedMemberIds: List<String>,
    val invitedMemberNames: List<String>,
    val category: String,
    val isCompleted: Boolean,
    val reminderEnabled: Boolean,
    val reminderMinutesBefore: Int,
    val reminderTriggered: Boolean
)

