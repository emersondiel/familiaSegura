package com.example.data.remote

import android.content.Context
import android.util.Log
import com.example.BuildConfig
import com.example.data.local.SessionPreferencesManager
import com.example.data.model.AlertEvent
import com.example.data.model.AlertSeverity
import com.example.data.model.AlertType
import com.example.data.model.EventRecurrenceType
import com.example.data.model.FamilyCalendarEvent
import com.example.data.model.FamilyGroup
import com.example.data.model.FamilyMember
import com.example.data.model.SafeZone
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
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
    LOCAL_PERSISTENCE("Modo Local (Configure o Firebase)", false),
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

    fun isCloudAvailable(): Boolean = isInitialized && firestore != null

    /**
     * Inicializa o Firebase somente quando credenciais reais estiverem presentes
     * (via google-services.json nativo ou variáveis FIREBASE_* no .env/local.properties),
     * autenticando o dispositivo via FirebaseAuth para cumprir regras de segurança em produção.
     */
    @Synchronized
    private fun initialize(): Boolean {
        if (isInitialized && firestore != null) return true

        return try {
            val existingApps = FirebaseApp.getApps(context)
            if (existingApps.isEmpty()) {
                val projectId = BuildConfig.FIREBASE_PROJECT_ID.trim()
                val apiKey = BuildConfig.FIREBASE_API_KEY.trim()
                val appId = BuildConfig.FIREBASE_APPLICATION_ID.trim()

                val hasValidEnvConfig = projectId.isNotBlank() &&
                        apiKey.isNotBlank() &&
                        !apiKey.contains("Placeholder", ignoreCase = true) &&
                        projectId != "familytracker-cloud"

                if (!hasValidEnvConfig) {
                    _syncState.value = FirestoreSyncState.LOCAL_PERSISTENCE
                    Log.i(tag, "Credenciais Firebase não configuradas (adicione google-services.json ou FIREBASE_* no .env). Operando em persistência local Room.")
                    return false
                }

                val optionsBuilder = FirebaseOptions.Builder()
                    .setProjectId(projectId)
                    .setApiKey(apiKey)
                    .setApplicationId(appId.ifBlank { "1:000000000000:android:familiasegura" })

                FirebaseApp.initializeApp(context.applicationContext, optionsBuilder.build())
            } else {
                // Verifica se o app existente não foi criado com chave placeholder antiga
                val defaultApp = FirebaseApp.getInstance()
                val currentKey = defaultApp.options.apiKey ?: ""
                if (currentKey.isBlank() || currentKey.contains("Placeholder", ignoreCase = true)) {
                    _syncState.value = FirestoreSyncState.LOCAL_PERSISTENCE
                    return false
                }
            }

            ensureAnonymousFirebaseAuth()

            val db = FirebaseFirestore.getInstance()
            try {
                val settings = FirebaseFirestoreSettings.Builder(db.firestoreSettings)
                    .setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
                    .build()
                db.firestoreSettings = settings
            } catch (_: Exception) {
                // Caso firestoreSettings já tenha sido aplicado na mesma instância da JVM
            }

            firestore = db
            isInitialized = true
            _syncState.value = FirestoreSyncState.SYNCED
            Log.i(tag, "Cloud Firestore inicializado com sucesso.")
            true
        } catch (e: Exception) {
            Log.w(tag, "Aviso na inicialização do Cloud Firestore: ${e.message}. Usando persistência local.")
            _syncState.value = FirestoreSyncState.LOCAL_PERSISTENCE
            false
        }
    }

    private fun ensureAnonymousFirebaseAuth() {
        try {
            val auth = FirebaseAuth.getInstance()
            val currentUser = auth.currentUser
            if (currentUser != null) {
                SessionPreferencesManager.setFirebaseUid(context, currentUser.uid)
            } else {
                auth.signInAnonymously()
                    .addOnSuccessListener { result ->
                        result.user?.uid?.let { uid ->
                            SessionPreferencesManager.setFirebaseUid(context, uid)
                            Log.i(tag, "FirebaseAuth autenticado com UID seguro.")
                        }
                    }
                    .addOnFailureListener { e ->
                        Log.w(tag, "FirebaseAuth signInAnonymously aviso: ${e.message}")
                    }
            }
        } catch (e: Exception) {
            Log.w(tag, "FirebaseAuth indisponível: ${e.message}")
        }
    }

    /**
     * Publica localização, bateria, status e token FCM do dispositivo em
     * /family_groups/{groupId}/members/{member.id}
     */
    fun publishDeviceLocation(groupId: String, member: FamilyMember) {
        if (groupId.isBlank() || !initialize()) return
        try {
            val fcmToken = SessionPreferencesManager.getFcmToken(context) ?: ""
            val firebaseUid = SessionPreferencesManager.getFirebaseUid(context) ?: ""

            val memberData = hashMapOf(
                "id" to member.id,
                "firebaseUid" to firebaseUid,
                "fcmToken" to fcmToken,
                "name" to member.name,
                "relationship" to member.relationship,
                "role" to member.role,
                "avatarColorHex" to member.avatarColorHex,
                "avatarInitials" to member.avatarInitials,
                "latitude" to member.latitude,
                "longitude" to member.longitude,
                "batteryPercent" to member.batteryPercent,
                "isCharging" to member.isCharging,
                "isOnline" to member.isOnline,
                "speedKmh" to member.speedKmh,
                "headingDegrees" to member.headingDegrees,
                "lastSeenTimestamp" to member.lastSeenTimestamp,
                "isGhostMode" to member.isGhostMode,
                "ghostModeUntilMillis" to (member.ghostModeUntilMillis ?: 0L),
                "isAdmin" to member.isAdmin,
                "currentZoneName" to (member.currentZoneName ?: ""),
                "email" to (member.email ?: ""),
                "status" to member.status,
                "isLiveSharingTemporary" to member.isLiveSharingTemporary,
                "temporaryShareDestination" to (member.temporaryShareDestination ?: ""),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            firestore?.collection("family_groups")
                ?.document(groupId.trim().uppercase())
                ?.collection("members")
                ?.document(member.id)
                ?.set(memberData, SetOptions.merge())
                ?.addOnSuccessListener {
                    _syncState.value = FirestoreSyncState.SYNCED
                }
                ?.addOnFailureListener { e ->
                    Log.w(tag, "Falha ao publicar localização no Firestore: ${e.message}")
                    _syncState.value = FirestoreSyncState.ERROR
                }
        } catch (e: Exception) {
            Log.e(tag, "Erro ao publicar localização no Firestore: ${e.message}")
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
        if (groupId.isBlank() || !initialize()) return
        membersListener?.remove()

        try {
            membersListener = firestore?.collection("family_groups")
                ?.document(groupId.trim().uppercase())
                ?.collection("members")
                ?.addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        Log.w(tag, "Aviso listener de membros: ${error.message}")
                        return@addSnapshotListener
                    }

                    _syncState.value = FirestoreSyncState.SYNCED

                    snapshot?.documentChanges?.forEach { change ->
                        val doc = change.document
                        val memberId = doc.getString("id") ?: doc.id

                        // Se o próprio documento sofreu alteração remota de Modo Fantasma pelo Administrador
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
            Log.e(tag, "Erro ao observar membros: ${e.message}")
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
        if (groupId.isBlank() || !initialize()) return
        try {
            val cleanGroup = groupId.trim().uppercase()
            val alertData = hashMapOf(
                "id" to alert.id,
                "memberId" to alert.memberId,
                "memberName" to alert.memberName,
                "type" to alert.type.name,
                "title" to alert.title,
                "description" to alert.description,
                "timestamp" to alert.timestamp,
                "severity" to alert.severity.name,
                "isRead" to false,
                "latitude" to (latitude ?: 0.0),
                "longitude" to (longitude ?: 0.0),
                "serverTime" to FieldValue.serverTimestamp()
            )

            firestore?.collection("family_groups")
                ?.document(cleanGroup)
                ?.collection("alerts")
                ?.document(alert.id)
                ?.set(alertData)
        } catch (e: Exception) {
            Log.e(tag, "Falha ao publicar alerta no Firestore: ${e.message}")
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
        if (groupId.isBlank() || !initialize()) return
        try {
            val cleanGroup = groupId.trim().uppercase()
            publishAlert(cleanGroup, alert, latitude, longitude)

            val emergencyData = hashMapOf(
                "active" to true,
                "alertId" to alert.id,
                "senderId" to alert.memberId,
                "senderName" to alert.memberName,
                "latitude" to (latitude ?: 0.0),
                "longitude" to (longitude ?: 0.0),
                "timestamp" to alert.timestamp,
                "serverTime" to FieldValue.serverTimestamp()
            )
            firestore?.collection("family_groups")
                ?.document(cleanGroup)
                ?.collection("emergency_sos")
                ?.document("latest")
                ?.set(emergencyData)

            Log.i(tag, "Alerta SOS ($latitude, $longitude) publicado com sucesso no grupo $cleanGroup.")
        } catch (e: Exception) {
            Log.e(tag, "Erro ao transmitir SOS: ${e.message}")
        }
    }

    /**
     * Observa alertas da família em tempo real.
     * Informa se o alerta é recém-disparado (`isLiveEvent = true`) para acionar sirene/notificação.
     */
    fun startObservingAlerts(
        groupId: String,
        onAlertReceived: (AlertEvent, Boolean) -> Unit
    ) {
        if (groupId.isBlank() || !initialize()) return
        alertsListener?.remove()
        val listenerAttachedAt = System.currentTimeMillis()

        try {
            alertsListener = firestore?.collection("family_groups")
                ?.document(groupId.trim().uppercase())
                ?.collection("alerts")
                ?.addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        Log.w(tag, "Aviso listener de alertas: ${error.message}")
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
                                type = try { AlertType.valueOf(typeStr) } catch (_: Exception) { AlertType.SOS },
                                title = doc.getString("title") ?: "Alerta Familiar",
                                description = doc.getString("description") ?: "",
                                timestamp = ts,
                                isRead = doc.getBoolean("isRead") ?: false,
                                severity = try { AlertSeverity.valueOf(severityStr) } catch (_: Exception) { AlertSeverity.CRITICAL }
                            )
                            val isLiveEvent = ts >= (listenerAttachedAt - 30_000L)
                            onAlertReceived(alert, isLiveEvent)
                        }
                    }
                }
        } catch (e: Exception) {
            Log.e(tag, "Erro ao observar alertas: ${e.message}")
        }
    }

    /**
     * Sincronização em tempo real de Zonas Seguras (Geofences) da família
     */
    fun publishSafeZone(groupId: String, zone: SafeZone) {
        if (groupId.isBlank() || !initialize()) return
        try {
            val data = hashMapOf(
                "id" to zone.id,
                "name" to zone.name,
                "category" to zone.category,
                "latitude" to zone.latitude,
                "longitude" to zone.longitude,
                "radiusMeters" to zone.radiusMeters,
                "alertOnEnter" to zone.alertOnEnter,
                "alertOnExit" to zone.alertOnExit,
                "colorHex" to zone.colorHex,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            firestore?.collection("family_groups")
                ?.document(groupId.trim().uppercase())
                ?.collection("safe_zones")
                ?.document(zone.id)
                ?.set(data, SetOptions.merge())
        } catch (e: Exception) {
            Log.e(tag, "Erro ao publicar zona segura: ${e.message}")
        }
    }

    fun deleteSafeZone(groupId: String, zoneId: String) {
        if (groupId.isBlank() || !initialize()) return
        try {
            firestore?.collection("family_groups")
                ?.document(groupId.trim().uppercase())
                ?.collection("safe_zones")
                ?.document(zoneId)
                ?.delete()
        } catch (e: Exception) {
            Log.e(tag, "Erro ao remover zona segura da nuvem: ${e.message}")
        }
    }

    fun startObservingSafeZones(
        groupId: String,
        onZoneUpdated: (SafeZone) -> Unit,
        onZoneRemoved: (String) -> Unit
    ) {
        if (groupId.isBlank() || !initialize()) return
        zonesListener?.remove()

        try {
            zonesListener = firestore?.collection("family_groups")
                ?.document(groupId.trim().uppercase())
                ?.collection("safe_zones")
                ?.addSnapshotListener { snapshot, error ->
                    if (error != null) return@addSnapshotListener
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
            Log.e(tag, "Erro ao observar zonas seguras: ${e.message}")
        }
    }

    /**
     * Sincronização em tempo real de Compromissos da Agenda Familiar
     */
    fun publishCalendarEvent(groupId: String, event: FamilyCalendarEvent) {
        if (groupId.isBlank() || !initialize()) return
        try {
            val data = hashMapOf(
                "id" to event.id,
                "title" to event.title,
                "description" to event.description,
                "dateMillis" to event.dateMillis,
                "timeString" to event.timeString,
                "endTimeString" to (event.endTimeString ?: ""),
                "recurrenceType" to event.recurrenceType.name,
                "recurrenceDaysOfWeek" to event.recurrenceDaysOfWeek,
                "locationName" to (event.locationName ?: ""),
                "safeZoneId" to (event.safeZoneId ?: ""),
                "assignedMemberId" to (event.assignedMemberId ?: ""),
                "assignedMemberName" to (event.assignedMemberName ?: ""),
                "invitedMemberIds" to event.invitedMemberIds,
                "invitedMemberNames" to event.invitedMemberNames,
                "category" to event.category,
                "isCompleted" to event.isCompleted,
                "reminderEnabled" to event.reminderEnabled,
                "reminderMinutesBefore" to event.reminderMinutesBefore,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            firestore?.collection("family_groups")
                ?.document(groupId.trim().uppercase())
                ?.collection("calendar_events")
                ?.document(event.id)
                ?.set(data, SetOptions.merge())
        } catch (e: Exception) {
            Log.e(tag, "Erro ao publicar evento na nuvem: ${e.message}")
        }
    }

    fun deleteCalendarEvent(groupId: String, eventId: String) {
        if (groupId.isBlank() || !initialize()) return
        try {
            firestore?.collection("family_groups")
                ?.document(groupId.trim().uppercase())
                ?.collection("calendar_events")
                ?.document(eventId)
                ?.delete()
        } catch (e: Exception) {
            Log.e(tag, "Erro ao remover evento da nuvem: ${e.message}")
        }
    }

    fun startObservingCalendarEvents(
        groupId: String,
        onEventUpdated: (FamilyCalendarEvent) -> Unit,
        onEventRemoved: (String) -> Unit
    ) {
        if (groupId.isBlank() || !initialize()) return
        calendarListener?.remove()

        try {
            calendarListener = firestore?.collection("family_groups")
                ?.document(groupId.trim().uppercase())
                ?.collection("calendar_events")
                ?.addSnapshotListener { snapshot, error ->
                    if (error != null) return@addSnapshotListener
                    snapshot?.documentChanges?.forEach { change ->
                        val doc = change.document
                        val eventId = doc.getString("id") ?: doc.id
                        if (change.type == DocumentChange.Type.REMOVED) {
                            onEventRemoved(eventId)
                        } else {
                            @Suppress("UNCHECKED_CAST")
                            val daysRaw = (doc.get("recurrenceDaysOfWeek") as? List<*>)
                                ?.mapNotNull { (it as? Number)?.toInt() } ?: emptyList()
                            @Suppress("UNCHECKED_CAST")
                            val invitedIds = (doc.get("invitedMemberIds") as? List<*>)
                                ?.mapNotNull { it?.toString() } ?: emptyList()
                            @Suppress("UNCHECKED_CAST")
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
                                recurrenceType = runCatching { EventRecurrenceType.valueOf(recStr) }.getOrDefault(EventRecurrenceType.NONE),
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
            Log.e(tag, "Erro ao observar agenda da família: ${e.message}")
        }
    }

    /**
     * Publica os metadados do grupo familiar usando o código de convite como chave canônica
     */
    fun publishGroup(group: FamilyGroup) {
        if (group.inviteCode.isBlank() || !initialize()) return
        try {
            val cleanCode = group.inviteCode.trim().uppercase()
            val groupData = hashMapOf(
                "id" to group.id,
                "name" to group.name,
                "inviteCode" to cleanCode,
                "adminMemberId" to group.adminMemberId,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            firestore?.collection("family_groups")
                ?.document(cleanCode)
                ?.set(groupData, SetOptions.merge())
        } catch (e: Exception) {
            Log.e(tag, "Erro ao publicar grupo familiar: ${e.message}")
        }
    }

    /**
     * Remove um membro do grupo no Cloud Firestore
     */
    fun removeMember(groupId: String, memberId: String) {
        if (groupId.isBlank() || !initialize()) return
        try {
            firestore?.collection("family_groups")
                ?.document(groupId.trim().uppercase())
                ?.collection("members")
                ?.document(memberId)
                ?.delete()
        } catch (e: Exception) {
            Log.e(tag, "Erro ao remover membro do Firestore: ${e.message}")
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
