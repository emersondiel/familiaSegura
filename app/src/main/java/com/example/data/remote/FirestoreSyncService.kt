package com.example.data.remote

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.local.SessionPreferencesManager
import com.example.data.model.AlertEvent
import com.example.data.model.AlertSeverity
import com.example.data.model.AlertType
import com.example.data.model.EventRecurrenceType
import com.example.data.model.FamilyCalendarEvent
import com.example.data.model.FamilyGroup
import com.example.data.model.FamilyMember
import com.example.data.model.SafeZone
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class FirestoreSyncState(val label: String, val isConnected: Boolean) {
    CONNECTING("Conectando ao Cloud Firestore...", false),
    SYNCED("Cloud Firestore Sincronizado", true),
    LOCAL_PERSISTENCE("Aguardando login Google", false),
    ERROR("Erro na Nuvem", false)
}

class FirestoreSyncService(private val context: Context) {

    private val tag = "FirestoreSyncService"
    private var isInitialized = false
    private var firestore: FirebaseFirestore? = null

    private var membersListener: ListenerRegistration? = null
    private var alertsListener: ListenerRegistration? = null
    private var zonesListener: ListenerRegistration? = null
    private var calendarListener: ListenerRegistration? = null

    private val _syncState = MutableStateFlow(FirestoreSyncState.CONNECTING)
    val syncState: StateFlow<FirestoreSyncState> = _syncState.asStateFlow()

    init {
        initialize()
    }

    private fun currentAuthenticatedUid(): String? {
        return try {
            Firebase.auth.currentUser?.uid?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    fun isCloudAvailable(): Boolean = isInitialized && firestore != null && currentAuthenticatedUid() != null

    /**
     * Inicializa o Cloud Firestore usando exclusivamente o database ID provisionado
     * em R.string.firestore_database_id (nunca o banco "(default)").
     * A autenticação é gerenciada na camada de UI via Google Sign-In (Credential Manager).
     */
    @Synchronized
    private fun initialize(): Boolean {
        val uid = currentAuthenticatedUid()
        if (uid == null) {
            _syncState.value = FirestoreSyncState.LOCAL_PERSISTENCE
            return false
        }

        if (isInitialized && firestore != null) return true

        return try {
            val databaseId = context.applicationContext.getString(R.string.firestore_database_id).trim()
            if (databaseId.isBlank()) {
                _syncState.value = FirestoreSyncState.LOCAL_PERSISTENCE
                return false
            }

            val db = FirebaseFirestore.getInstance(databaseId)
            try {
                val settings = FirebaseFirestoreSettings.Builder(db.firestoreSettings)
                    .setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
                    .build()
                db.firestoreSettings = settings
            } catch (_: Exception) {
                // Caso firestoreSettings já tenha sido aplicado na mesma instância da JVM
            }

            SessionPreferencesManager.setFirebaseUid(context, uid)
            firestore = db
            isInitialized = true
            _syncState.value = FirestoreSyncState.SYNCED
            Log.i(tag, "Cloud Firestore ($databaseId) inicializado para usuário autenticado.")
            true
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "init")
            _syncState.value = FirestoreSyncState.ERROR
            false
        }
    }

    private fun sanitizeGroupCode(raw: String): String {
        return raw.trim().uppercase().replace(Regex("[^A-Z0-9_\\-]"), "")
    }

    private fun sanitizeDocId(raw: String): String {
        return raw.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
    }

    /**
     * Garante que o documento /family_groups/{groupCode} exista e contenha o UID atual em memberUids
     * antes de anexar listeners ou gravar em subcoleções (respeitando o Parent Gate das regras).
     */
    fun ensureGroupMembership(group: FamilyGroup, onReady: () -> Unit = {}) {
        val uid = currentAuthenticatedUid() ?: return
        val cleanCode = sanitizeGroupCode(group.inviteCode)
        if (cleanCode.length < 6 || !initialize()) return

        val docPath = "family_groups/$cleanCode"
        val docRef = firestore?.collection("family_groups")?.document(cleanCode) ?: return

        val createPayload = hashMapOf<String, Any>(
            "id" to sanitizeDocId(group.id.ifBlank { "group_${cleanCode.lowercase()}" }),
            "name" to group.name.trim().ifBlank { "Minha Família" }.take(80),
            "inviteCode" to cleanCode,
            "adminMemberId" to sanitizeDocId(group.adminMemberId.ifBlank { uid }),
            "ownerUid" to uid,
            "memberUids" to listOf(uid),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        // 1. Tenta criar o documento do grupo caso ainda não exista (allow create)
        docRef.set(createPayload)
            .addOnSuccessListener {
                _syncState.value = FirestoreSyncState.SYNCED
                onReady()
            }
            .addOnFailureListener {
                // 2. Se o grupo já existir, executa update com arrayUnion(uid) (Action 1 se já membro, Action 2 se ingressando)
                val joinUpdate = hashMapOf<String, Any>(
                    "memberUids" to FieldValue.arrayUnion(uid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(joinUpdate)
                    .addOnSuccessListener {
                        _syncState.value = FirestoreSyncState.SYNCED
                        onReady()
                    }
                    .addOnFailureListener { updateError ->
                        handleFirestoreError(updateError, OperationType.UPDATE, docPath)
                        _syncState.value = FirestoreSyncState.ERROR
                    }
            }
    }

    fun publishGroup(group: FamilyGroup) {
        ensureGroupMembership(group)
    }

    /**
     * Publica localização, bateria, status e token FCM do dispositivo em
     * /family_groups/{groupId}/members/{member.id}
     */
    fun publishDeviceLocation(groupId: String, member: FamilyMember) {
        val uid = currentAuthenticatedUid() ?: return
        val cleanGroup = sanitizeGroupCode(groupId)
        val cleanMemberId = sanitizeDocId(member.id)
        if (cleanGroup.length < 6 || cleanMemberId.isBlank() || !initialize()) return

        val docPath = "family_groups/$cleanGroup/members/$cleanMemberId"
        try {
            val fcmToken = (SessionPreferencesManager.getFcmToken(context) ?: "").take(512)
            val validStatus = when (member.status) {
                "ACTIVE", "PENDING_INVITE", "OFFLINE" -> member.status
                else -> "ACTIVE"
            }

            val memberData = hashMapOf<String, Any>(
                "id" to cleanMemberId,
                "firebaseUid" to uid,
                "fcmToken" to fcmToken,
                "name" to member.name.trim().ifBlank { "Familiar" }.take(80),
                "relationship" to member.relationship.trim().ifBlank { "Membro" }.take(60),
                "role" to member.role.trim().ifBlank { "Membro" }.take(60),
                "avatarColorHex" to member.avatarColorHex.trim().ifBlank { "#0284C7" }.take(16),
                "avatarInitials" to member.avatarInitials.trim().ifBlank { "FM" }.take(4),
                "latitude" to member.latitude.coerceIn(-90.0, 90.0),
                "longitude" to member.longitude.coerceIn(-180.0, 180.0),
                "batteryPercent" to member.batteryPercent.coerceIn(0, 100),
                "isCharging" to member.isCharging,
                "isOnline" to member.isOnline,
                "speedKmh" to member.speedKmh.toDouble().coerceIn(0.0, 500.0),
                "headingDegrees" to member.headingDegrees.toDouble().coerceIn(-360.0, 360.0),
                "lastSeenTimestamp" to member.lastSeenTimestamp.coerceAtLeast(0L),
                "isGhostMode" to member.isGhostMode,
                "ghostModeUntilMillis" to (member.ghostModeUntilMillis ?: 0L).coerceAtLeast(0L),
                "isAdmin" to member.isAdmin,
                "currentZoneName" to (member.currentZoneName ?: "").take(100),
                "email" to (member.email ?: "").take(160),
                "status" to validStatus,
                "isLiveSharingTemporary" to member.isLiveSharingTemporary,
                "temporaryShareDestination" to (member.temporaryShareDestination ?: "").take(120),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            firestore?.collection("family_groups")
                ?.document(cleanGroup)
                ?.collection("members")
                ?.document(cleanMemberId)
                ?.set(memberData, SetOptions.merge())
                ?.addOnSuccessListener {
                    _syncState.value = FirestoreSyncState.SYNCED
                }
                ?.addOnFailureListener { e ->
                    handleFirestoreError(e, OperationType.WRITE, docPath)
                    _syncState.value = FirestoreSyncState.ERROR
                }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
        }
    }

    /**
     * Observa membros do grupo familiar em tempo real.
     */
    fun startObservingMembers(
        groupId: String,
        currentUserId: String,
        onMemberUpdated: (FamilyMember) -> Unit,
        onMemberRemoved: (String) -> Unit,
        onCurrentUserGhostOverride: ((Boolean) -> Unit)? = null
    ) {
        val cleanGroup = sanitizeGroupCode(groupId)
        if (cleanGroup.length < 6 || !initialize()) return
        membersListener?.remove()

        val collectionPath = "family_groups/$cleanGroup/members"
        try {
            membersListener = firestore?.collection("family_groups")
                ?.document(cleanGroup)
                ?.collection("members")
                ?.addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        if (currentAuthenticatedUid() != null) {
                            handleFirestoreError(error, OperationType.LIST, collectionPath)
                            _syncState.value = FirestoreSyncState.ERROR
                        }
                        return@addSnapshotListener
                    }

                    _syncState.value = FirestoreSyncState.SYNCED

                    snapshot?.documentChanges?.forEach { change ->
                        val doc = change.document
                        val memberId = doc.getString("id") ?: doc.id

                        if (memberId == currentUserId) {
                            if (change.type == DocumentChange.Type.MODIFIED) {
                                val remoteGhost = doc.getBoolean("isGhostMode") ?: false
                                onCurrentUserGhostOverride?.invoke(remoteGhost)
                            }
                            return@forEach
                        }

                        if (change.type == DocumentChange.Type.REMOVED) {
                            onMemberRemoved(memberId)
                        } else {
                            val member = FamilyMember(
                                id = memberId,
                                name = doc.getString("name") ?: "Familiar",
                                relationship = doc.getString("relationship") ?: "Membro",
                                role = doc.getString("role") ?: "Membro",
                                avatarColorHex = doc.getString("avatarColorHex") ?: "#0284C7",
                                avatarInitials = doc.getString("avatarInitials") ?: "FM",
                                latitude = doc.getDouble("latitude") ?: 0.0,
                                longitude = doc.getDouble("longitude") ?: 0.0,
                                batteryPercent = (doc.getLong("batteryPercent") ?: 100L).toInt(),
                                isCharging = doc.getBoolean("isCharging") ?: false,
                                isOnline = doc.getBoolean("isOnline") ?: true,
                                speedKmh = (doc.getDouble("speedKmh") ?: 0.0).toFloat(),
                                headingDegrees = (doc.getDouble("headingDegrees") ?: 0.0).toFloat(),
                                lastSeenTimestamp = doc.getLong("lastSeenTimestamp") ?: System.currentTimeMillis(),
                                isGhostMode = doc.getBoolean("isGhostMode") ?: false,
                                ghostModeUntilMillis = doc.getLong("ghostModeUntilMillis")?.takeIf { it > 0 },
                                isAdmin = doc.getBoolean("isAdmin") ?: false,
                                currentZoneName = doc.getString("currentZoneName")?.takeIf { it.isNotBlank() },
                                email = doc.getString("email")?.takeIf { it.isNotBlank() },
                                status = doc.getString("status") ?: "ACTIVE",
                                isLiveSharingTemporary = doc.getBoolean("isLiveSharingTemporary") ?: false,
                                temporaryShareDestination = doc.getString("temporaryShareDestination")?.takeIf { it.isNotBlank() }
                            )
                            onMemberUpdated(member)
                        }
                    }
                }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, collectionPath)
        }
    }

    /**
     * Publica qualquer alerta familiar (SOS, cerca virtual, aviso do ADM, alarme sonoro)
     * em /family_groups/{groupId}/alerts/{alert.id}
     */
    fun publishAlert(
        groupId: String,
        alert: AlertEvent,
        latitude: Double? = null,
        longitude: Double? = null
    ) {
        val uid = currentAuthenticatedUid() ?: return
        val cleanGroup = sanitizeGroupCode(groupId)
        val cleanAlertId = sanitizeDocId(alert.id)
        if (cleanGroup.length < 6 || cleanAlertId.isBlank() || !initialize()) return

        val docPath = "family_groups/$cleanGroup/alerts/$cleanAlertId"
        try {
            val alertData = hashMapOf<String, Any>(
                "id" to cleanAlertId,
                "senderUid" to uid,
                "memberId" to alert.memberId.take(128),
                "memberName" to alert.memberName.trim().ifBlank { "Familiar" }.take(120),
                "type" to alert.type.name,
                "title" to alert.title.trim().ifBlank { "Alerta Familiar" }.take(160),
                "description" to alert.description.take(600),
                "timestamp" to alert.timestamp.coerceAtLeast(0L),
                "severity" to alert.severity.name,
                "isRead" to false,
                "latitude" to (latitude ?: 0.0).coerceIn(-90.0, 90.0),
                "longitude" to (longitude ?: 0.0).coerceIn(-180.0, 180.0),
                "serverTime" to FieldValue.serverTimestamp()
            )

            firestore?.collection("family_groups")
                ?.document(cleanGroup)
                ?.collection("alerts")
                ?.document(cleanAlertId)
                ?.set(alertData)
                ?.addOnFailureListener { e ->
                    handleFirestoreError(e, OperationType.CREATE, docPath)
                }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
        }
    }

    /**
     * Publica alerta crítico de SOS e atualiza o nó /emergency_sos/latest
     */
    fun publishSosAlert(
        groupId: String,
        alert: AlertEvent,
        latitude: Double? = null,
        longitude: Double? = null
    ) {
        val uid = currentAuthenticatedUid() ?: return
        val cleanGroup = sanitizeGroupCode(groupId)
        if (cleanGroup.length < 6 || !initialize()) return

        val docPath = "family_groups/$cleanGroup/emergency_sos/latest"
        try {
            publishAlert(cleanGroup, alert, latitude, longitude)

            val emergencyData = hashMapOf<String, Any>(
                "active" to true,
                "alertId" to sanitizeDocId(alert.id),
                "senderId" to sanitizeDocId(alert.memberId.ifBlank { uid }),
                "senderUid" to uid,
                "senderName" to alert.memberName.trim().ifBlank { "Familiar" }.take(120),
                "latitude" to (latitude ?: 0.0).coerceIn(-90.0, 90.0),
                "longitude" to (longitude ?: 0.0).coerceIn(-180.0, 180.0),
                "timestamp" to alert.timestamp.coerceAtLeast(0L),
                "serverTime" to FieldValue.serverTimestamp()
            )
            firestore?.collection("family_groups")
                ?.document(cleanGroup)
                ?.collection("emergency_sos")
                ?.document("latest")
                ?.set(emergencyData)
                ?.addOnFailureListener { e ->
                    handleFirestoreError(e, OperationType.WRITE, docPath)
                }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
        }
    }

    /**
     * Observa alertas da família em tempo real.
     */
    fun startObservingAlerts(
        groupId: String,
        onAlertReceived: (AlertEvent, Boolean) -> Unit
    ) {
        val cleanGroup = sanitizeGroupCode(groupId)
        if (cleanGroup.length < 6 || !initialize()) return
        alertsListener?.remove()
        val listenerAttachedAt = System.currentTimeMillis()
        val collectionPath = "family_groups/$cleanGroup/alerts"

        try {
            alertsListener = firestore?.collection("family_groups")
                ?.document(cleanGroup)
                ?.collection("alerts")
                ?.addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        if (currentAuthenticatedUid() != null) {
                            handleFirestoreError(error, OperationType.LIST, collectionPath)
                        }
                        return@addSnapshotListener
                    }

                    snapshot?.documentChanges?.forEach { change ->
                        if (change.type == DocumentChange.Type.ADDED) {
                            val doc = change.document
                            val typeStr = doc.getString("type") ?: AlertType.SOS.name
                            val severityStr = doc.getString("severity") ?: AlertSeverity.CRITICAL.name
                            val ts = doc.getLong("timestamp") ?: System.currentTimeMillis()

                            val alert = AlertEvent(
                                id = doc.getString("id") ?: doc.id,
                                memberId = doc.getString("memberId") ?: "",
                                memberName = doc.getString("memberName") ?: "Familiar",
                                type = AlertType.entries.firstOrNull { it.name == typeStr } ?: AlertType.SOS,
                                title = doc.getString("title") ?: "Alerta Familiar",
                                description = doc.getString("description") ?: "",
                                timestamp = ts,
                                isRead = doc.getBoolean("isRead") ?: false,
                                severity = AlertSeverity.entries.firstOrNull { it.name == severityStr } ?: AlertSeverity.CRITICAL
                            )
                            val isLiveEvent = ts >= (listenerAttachedAt - 30_000L)
                            onAlertReceived(alert, isLiveEvent)
                        }
                    }
                }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, collectionPath)
        }
    }

    /**
     * Sincronização em tempo real de Zonas Seguras (Geofences) da família
     */
    fun publishSafeZone(groupId: String, zone: SafeZone) {
        val uid = currentAuthenticatedUid() ?: return
        val cleanGroup = sanitizeGroupCode(groupId)
        val cleanZoneId = sanitizeDocId(zone.id)
        if (cleanGroup.length < 6 || cleanZoneId.isBlank() || !initialize()) return

        val docPath = "family_groups/$cleanGroup/safe_zones/$cleanZoneId"
        try {
            val data = hashMapOf<String, Any>(
                "id" to cleanZoneId,
                "ownerUid" to uid,
                "name" to zone.name.trim().ifBlank { "Zona Segura" }.take(80),
                "category" to zone.category.trim().ifBlank { "Casa" }.take(40),
                "latitude" to zone.latitude.coerceIn(-90.0, 90.0),
                "longitude" to zone.longitude.coerceIn(-180.0, 180.0),
                "radiusMeters" to zone.radiusMeters.coerceIn(10.0, 50000.0),
                "alertOnEnter" to zone.alertOnEnter,
                "alertOnExit" to zone.alertOnExit,
                "colorHex" to zone.colorHex.trim().ifBlank { "#10B981" }.take(16),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            firestore?.collection("family_groups")
                ?.document(cleanGroup)
                ?.collection("safe_zones")
                ?.document(cleanZoneId)
                ?.set(data, SetOptions.merge())
                ?.addOnFailureListener { e ->
                    handleFirestoreError(e, OperationType.WRITE, docPath)
                }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
        }
    }

    fun deleteSafeZone(groupId: String, zoneId: String) {
        val cleanGroup = sanitizeGroupCode(groupId)
        val cleanZoneId = sanitizeDocId(zoneId)
        if (cleanGroup.length < 6 || cleanZoneId.isBlank() || !initialize()) return

        val docPath = "family_groups/$cleanGroup/safe_zones/$cleanZoneId"
        try {
            firestore?.collection("family_groups")
                ?.document(cleanGroup)
                ?.collection("safe_zones")
                ?.document(cleanZoneId)
                ?.delete()
                ?.addOnFailureListener { e ->
                    handleFirestoreError(e, OperationType.DELETE, docPath)
                }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
        }
    }

    fun startObservingSafeZones(
        groupId: String,
        onZoneUpdated: (SafeZone) -> Unit,
        onZoneRemoved: (String) -> Unit
    ) {
        val cleanGroup = sanitizeGroupCode(groupId)
        if (cleanGroup.length < 6 || !initialize()) return
        zonesListener?.remove()

        val collectionPath = "family_groups/$cleanGroup/safe_zones"
        try {
            zonesListener = firestore?.collection("family_groups")
                ?.document(cleanGroup)
                ?.collection("safe_zones")
                ?.addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        if (currentAuthenticatedUid() != null) {
                            handleFirestoreError(error, OperationType.LIST, collectionPath)
                        }
                        return@addSnapshotListener
                    }
                    snapshot?.documentChanges?.forEach { change ->
                        val doc = change.document
                        val zoneId = doc.getString("id") ?: doc.id
                        if (change.type == DocumentChange.Type.REMOVED) {
                            onZoneRemoved(zoneId)
                        } else {
                            val zone = SafeZone(
                                id = zoneId,
                                name = doc.getString("name") ?: "Zona Segura",
                                category = doc.getString("category") ?: "Casa",
                                latitude = doc.getDouble("latitude") ?: 0.0,
                                longitude = doc.getDouble("longitude") ?: 0.0,
                                radiusMeters = doc.getDouble("radiusMeters") ?: 200.0,
                                alertOnEnter = doc.getBoolean("alertOnEnter") ?: true,
                                alertOnExit = doc.getBoolean("alertOnExit") ?: true,
                                colorHex = doc.getString("colorHex") ?: "#10B981"
                            )
                            if (zone.latitude != 0.0 || zone.longitude != 0.0) {
                                onZoneUpdated(zone)
                            }
                        }
                    }
                }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, collectionPath)
        }
    }

    /**
     * Sincronização em tempo real de Compromissos da Agenda Familiar
     */
    fun publishCalendarEvent(groupId: String, event: FamilyCalendarEvent) {
        val uid = currentAuthenticatedUid() ?: return
        val cleanGroup = sanitizeGroupCode(groupId)
        val cleanEventId = sanitizeDocId(event.id)
        if (cleanGroup.length < 6 || cleanEventId.isBlank() || !initialize()) return

        val docPath = "family_groups/$cleanGroup/calendar_events/$cleanEventId"
        try {
            val data = hashMapOf<String, Any>(
                "id" to cleanEventId,
                "ownerUid" to uid,
                "title" to event.title.trim().ifBlank { "Compromisso" }.take(120),
                "description" to event.description.take(600),
                "dateMillis" to event.dateMillis.coerceAtLeast(0L),
                "timeString" to event.timeString.trim().ifBlank { "12:00" }.take(16),
                "endTimeString" to (event.endTimeString ?: "").take(16),
                "recurrenceType" to event.recurrenceType.name,
                "recurrenceDaysOfWeek" to event.recurrenceDaysOfWeek.take(7),
                "locationName" to (event.locationName ?: "").take(120),
                "safeZoneId" to (event.safeZoneId ?: "").take(128),
                "assignedMemberId" to (event.assignedMemberId ?: "").take(128),
                "assignedMemberName" to (event.assignedMemberName ?: "").take(80),
                "invitedMemberIds" to event.invitedMemberIds.take(15),
                "invitedMemberNames" to event.invitedMemberNames.take(15),
                "category" to event.category.trim().ifBlank { "Geral" }.take(40),
                "isCompleted" to event.isCompleted,
                "reminderEnabled" to event.reminderEnabled,
                "reminderMinutesBefore" to event.reminderMinutesBefore.coerceIn(0, 10080),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            firestore?.collection("family_groups")
                ?.document(cleanGroup)
                ?.collection("calendar_events")
                ?.document(cleanEventId)
                ?.set(data, SetOptions.merge())
                ?.addOnFailureListener { e ->
                    handleFirestoreError(e, OperationType.WRITE, docPath)
                }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
        }
    }

    fun deleteCalendarEvent(groupId: String, eventId: String) {
        val cleanGroup = sanitizeGroupCode(groupId)
        val cleanEventId = sanitizeDocId(eventId)
        if (cleanGroup.length < 6 || cleanEventId.isBlank() || !initialize()) return

        val docPath = "family_groups/$cleanGroup/calendar_events/$cleanEventId"
        try {
            firestore?.collection("family_groups")
                ?.document(cleanGroup)
                ?.collection("calendar_events")
                ?.document(cleanEventId)
                ?.delete()
                ?.addOnFailureListener { e ->
                    handleFirestoreError(e, OperationType.DELETE, docPath)
                }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
        }
    }

    fun startObservingCalendarEvents(
        groupId: String,
        onEventUpdated: (FamilyCalendarEvent) -> Unit,
        onEventRemoved: (String) -> Unit
    ) {
        val cleanGroup = sanitizeGroupCode(groupId)
        if (cleanGroup.length < 6 || !initialize()) return
        calendarListener?.remove()

        val collectionPath = "family_groups/$cleanGroup/calendar_events"
        try {
            calendarListener = firestore?.collection("family_groups")
                ?.document(cleanGroup)
                ?.collection("calendar_events")
                ?.addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        if (currentAuthenticatedUid() != null) {
                            handleFirestoreError(error, OperationType.LIST, collectionPath)
                        }
                        return@addSnapshotListener
                    }
                    snapshot?.documentChanges?.forEach { change ->
                        val doc = change.document
                        val eventId = doc.getString("id") ?: doc.id
                        if (change.type == DocumentChange.Type.REMOVED) {
                            onEventRemoved(eventId)
                        } else {
                            val daysRaw = (doc.get("recurrenceDaysOfWeek") as? List<*>)
                                ?.mapNotNull { (it as? Number)?.toInt() } ?: emptyList()
                            val invitedIds = (doc.get("invitedMemberIds") as? List<*>)
                                ?.mapNotNull { it?.toString() } ?: emptyList()
                            val invitedNames = (doc.get("invitedMemberNames") as? List<*>)
                                ?.mapNotNull { it?.toString() } ?: emptyList()

                            val recStr = doc.getString("recurrenceType") ?: EventRecurrenceType.NONE.name
                            val event = FamilyCalendarEvent(
                                id = eventId,
                                title = doc.getString("title") ?: "Compromisso",
                                description = doc.getString("description") ?: "",
                                dateMillis = doc.getLong("dateMillis") ?: System.currentTimeMillis(),
                                timeString = doc.getString("timeString") ?: "12:00",
                                endTimeString = doc.getString("endTimeString")?.takeIf { it.isNotBlank() },
                                recurrenceType = EventRecurrenceType.entries.firstOrNull { it.name == recStr } ?: EventRecurrenceType.NONE,
                                recurrenceDaysOfWeek = daysRaw,
                                locationName = doc.getString("locationName")?.takeIf { it.isNotBlank() },
                                safeZoneId = doc.getString("safeZoneId")?.takeIf { it.isNotBlank() },
                                assignedMemberId = doc.getString("assignedMemberId")?.takeIf { it.isNotBlank() },
                                assignedMemberName = doc.getString("assignedMemberName")?.takeIf { it.isNotBlank() },
                                invitedMemberIds = invitedIds,
                                invitedMemberNames = invitedNames,
                                category = doc.getString("category") ?: "Geral",
                                isCompleted = doc.getBoolean("isCompleted") ?: false,
                                reminderEnabled = doc.getBoolean("reminderEnabled") ?: true,
                                reminderMinutesBefore = (doc.getLong("reminderMinutesBefore") ?: 15L).toInt()
                            )
                            onEventUpdated(event)
                        }
                    }
                }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, collectionPath)
        }
    }

    /**
     * Remove um membro do grupo no Cloud Firestore
     */
    fun removeMember(groupId: String, memberId: String) {
        val cleanGroup = sanitizeGroupCode(groupId)
        val cleanMemberId = sanitizeDocId(memberId)
        if (cleanGroup.length < 6 || cleanMemberId.isBlank() || !initialize()) return

        val docPath = "family_groups/$cleanGroup/members/$cleanMemberId"
        try {
            firestore?.collection("family_groups")
                ?.document(cleanGroup)
                ?.collection("members")
                ?.document(cleanMemberId)
                ?.delete()
                ?.addOnFailureListener { e ->
                    handleFirestoreError(e, OperationType.DELETE, docPath)
                }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
        }
    }

    fun stopAllListeners() {
        membersListener?.remove()
        alertsListener?.remove()
        zonesListener?.remove()
        calendarListener?.remove()
        membersListener = null
        alertsListener = null
        zonesListener = null
        calendarListener = null
    }
}
