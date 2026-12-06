package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MemberDao {
    @Query("SELECT * FROM family_members ORDER BY name ASC")
    fun getAllMembers(): Flow<List<MemberEntity>>

    @Query("SELECT * FROM family_members WHERE id = :id")
    suspend fun getMemberById(id: String): MemberEntity?

    @Query("SELECT * FROM family_members")
    suspend fun getAllMembersSync(): List<MemberEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(member: MemberEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(members: List<MemberEntity>)

    @Query("UPDATE family_members SET status = :status, isOnline = :isOnline, latitude = :lat, longitude = :lng, lastSeenTimestamp = :timestamp WHERE id = :id")
    suspend fun updateMemberStatusAndLocation(id: String, status: String, isOnline: Boolean, lat: Double, lng: Double, timestamp: Long)

    @Query("UPDATE family_members SET latitude = :lat, longitude = :lng, speedKmh = :speed, headingDegrees = :heading, lastSeenTimestamp = :timestamp, batteryPercent = :battery, isCharging = :isCharging, currentZoneName = :currentZone WHERE id = :id")
    suspend fun updateLocationAndBattery(
        id: String,
        lat: Double,
        lng: Double,
        speed: Float,
        heading: Float,
        timestamp: Long,
        battery: Int,
        isCharging: Boolean,
        currentZone: String?
    )

    @Query("UPDATE family_members SET isGhostMode = :isGhost, ghostModeUntilMillis = :untilMillis WHERE id = :id")
    suspend fun setGhostMode(id: String, isGhost: Boolean, untilMillis: Long? = null)

    @Query("UPDATE family_members SET isLiveSharingTemporary = :isLive, temporaryShareDestination = :destination WHERE id = :id")
    suspend fun updateTemporaryLiveSharing(id: String, isLive: Boolean, destination: String? = null)

    @Query("DELETE FROM family_members WHERE id = :id")
    suspend fun deleteMember(id: String)

    @Query("DELETE FROM family_members")
    suspend fun deleteAllMembers()
}

@Dao
interface SafeZoneDao {
    @Query("SELECT * FROM safe_zones ORDER BY name ASC")
    fun getAllZones(): Flow<List<SafeZoneEntity>>

    @Query("SELECT * FROM safe_zones")
    suspend fun getAllZonesSync(): List<SafeZoneEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(zone: SafeZoneEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(zones: List<SafeZoneEntity>)

    @Query("DELETE FROM safe_zones WHERE id = :id")
    suspend fun deleteZone(id: String)

    @Query("DELETE FROM safe_zones")
    suspend fun deleteAllZones()
}

@Dao
interface AlertDao {
    @Query("SELECT * FROM family_alerts ORDER BY timestamp DESC")
    fun getAllAlerts(): Flow<List<AlertEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlert(alert: AlertEntity)

    @Query("UPDATE family_alerts SET isRead = 1 WHERE id = :id")
    suspend fun markAsRead(id: String)

    @Query("UPDATE family_alerts SET isRead = 1")
    suspend fun markAllAsRead()

    @Query("DELETE FROM family_alerts")
    suspend fun clearAllAlerts()
}

@Dao
interface BreadcrumbDao {
    @Query("SELECT * FROM location_breadcrumbs WHERE memberId = :memberId ORDER BY timestamp DESC LIMIT :limit")
    fun getRecentBreadcrumbs(memberId: String, limit: Int = 100): Flow<List<BreadcrumbEntity>>

    @Query("SELECT * FROM location_breadcrumbs WHERE memberId = :memberId AND timestamp >= :cutoffTimestamp ORDER BY timestamp DESC LIMIT :limit")
    fun getRecentBreadcrumbsSince(memberId: String, cutoffTimestamp: Long, limit: Int = 300): Flow<List<BreadcrumbEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBreadcrumb(breadcrumb: BreadcrumbEntity)

    @Query("DELETE FROM location_breadcrumbs WHERE timestamp < :cutoffTimestamp")
    suspend fun purgeOldBreadcrumbs(cutoffTimestamp: Long)

    @Query("DELETE FROM location_breadcrumbs")
    suspend fun deleteAllBreadcrumbs()
}

@Dao
interface CalendarEventDao {
    @Query("SELECT * FROM family_calendar_events ORDER BY dateMillis ASC, timeString ASC")
    fun getAllEvents(): Flow<List<CalendarEventEntity>>

    @Query("SELECT COUNT(*) FROM family_calendar_events")
    suspend fun getEventsCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(event: CalendarEventEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(events: List<CalendarEventEntity>)

    @Query("UPDATE family_calendar_events SET isCompleted = :completed WHERE id = :id")
    suspend fun setCompleted(id: String, completed: Boolean)

    @Query("UPDATE family_calendar_events SET reminderEnabled = :enabled WHERE id = :id")
    suspend fun setReminderEnabled(id: String, enabled: Boolean)

    @Query("UPDATE family_calendar_events SET reminderMinutesBefore = :minutes WHERE id = :id")
    suspend fun setReminderMinutes(id: String, minutes: Int)

    @Query("UPDATE family_calendar_events SET reminderTriggered = :triggered WHERE id = :id")
    suspend fun setReminderTriggered(id: String, triggered: Boolean)

    @Query("DELETE FROM family_calendar_events WHERE id = :id")
    suspend fun deleteEvent(id: String)

    @Query("DELETE FROM family_calendar_events")
    suspend fun deleteAllEvents()
}

