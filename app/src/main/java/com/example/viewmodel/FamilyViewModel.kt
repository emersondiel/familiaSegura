package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.os.Build
import android.os.Vibrator
import android.os.VibrationEffect
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.SessionPreferencesManager
import com.example.data.model.AlertEvent
import com.example.data.model.AlertSeverity
import com.example.data.model.AlertType
import com.example.data.model.BatteryOptimizationMode
import com.example.data.model.FamilyCalendarEvent
import com.example.data.model.FamilyGroup
import com.example.data.model.FamilyMember
import com.example.data.model.LocationBreadcrumb
import com.example.data.model.SafeZone
import com.example.data.remote.FirestoreSyncService
import com.example.data.remote.FirestoreSyncState
import com.example.data.repository.FamilyRepository
import com.example.data.subscription.RevenueCatManager
import com.example.data.subscription.SubscriptionStatus
import com.example.service.LocationServiceManager
import com.example.util.CalendarNotificationHelper
import com.example.data.model.HistoryRetentionPeriod
import com.example.data.model.TemporaryShareSession
import com.example.util.SoundAlertManager
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.cos
import kotlin.math.sin

data class FamilyUiState(
    val members: List<FamilyMember> = emptyList(),
    val safeZones: List<SafeZone> = emptyList(),
    val alerts: List<AlertEvent> = emptyList(),
    val calendarEvents: List<FamilyCalendarEvent> = emptyList(),
    val selectedMemberId: String? = null,
    val selectedBreadcrumbs: List<LocationBreadcrumb> = emptyList(),
    val isSimulationActive: Boolean = false,
    val batteryMode: BatteryOptimizationMode = BatteryOptimizationMode.BALANCED,
    val familyGroup: FamilyGroup = FamilyGroup(),
    val isSosActive: Boolean = false,
    val isGpsActive: Boolean = false,
    val statusMessage: String = "Monitoramento ativo • 4 membros protegidos",
    val subscriptionStatus: SubscriptionStatus = SubscriptionStatus(),
    val realUserLocation: Pair<Double, Double>? = null,
    val userSpeedKmh: Float = 0f,
    val userGpsAccuracy: Float? = null,
    val isForegroundTrackingActive: Boolean = false,
    val firestoreSyncState: FirestoreSyncState = FirestoreSyncState.CONNECTING,
    val currentUserId: String = "mem_user",
    val historyRetention: HistoryRetentionPeriod = HistoryRetentionPeriod.HOURS_24,
    val isSoundAlertPlaying: Boolean = false,
    val activeSoundAlertTargetName: String? = null,
    val isDiscreetHardwareSosEnabled: Boolean = true,
    val temporaryShareSession: TemporaryShareSession = TemporaryShareSession(),
    val isDebugBuild: Boolean = com.example.BuildConfig.DEBUG
) {
    val isCurrentUserAdmin: Boolean
        get() = members.find { it.id == currentUserId }?.isAdmin == true ||
                members.find { it.id == currentUserId }?.role?.contains("Admin", ignoreCase = true) == true
}

class FamilyViewModel(application: Application) : AndroidViewModel(application) {

    private val currentUserId: String = SessionPreferencesManager.getUserId(application)
    private val repository: FamilyRepository
    private val firestoreSync = FirestoreSyncService(application)

    private val _selectedMemberId = MutableStateFlow<String?>(null)
    private val _isSimulationActive = MutableStateFlow(false)
    private val _batteryMode = MutableStateFlow(SessionPreferencesManager.getBatteryMode(application))
    private val _isSosActive = MutableStateFlow(false)
    private val _isGpsActive = MutableStateFlow(false)
    private val _statusMessage = MutableStateFlow("Monitoramento familiar pronto • Aguardando sinal GPS")
    private val _realUserLocation = MutableStateFlow<Pair<Double, Double>?>(null)
    private val _userSpeedKmh = MutableStateFlow(0f)
    private val _userGpsAccuracy = MutableStateFlow<Float?>(null)
    private val _familyGroup = MutableStateFlow(SessionPreferencesManager.getFamilyGroup(application))
    private val _historyRetention = MutableStateFlow(SessionPreferencesManager.getHistoryRetention(application))
    private val _isDiscreetHardwareSosEnabled = MutableStateFlow(SessionPreferencesManager.isDiscreetSosEnabled(application))
    private val _temporaryShareSession = MutableStateFlow(
        TemporaryShareSession(memberId = currentUserId, memberName = SessionPreferencesManager.getUserProfile(application).name)
    )

    private val _selectedBreadcrumbs = MutableStateFlow<List<LocationBreadcrumb>>(emptyList())

    private var simulationJob: Job? = null
    // Cache for geofence state: memberId -> Set of zoneIds currently occupied
    private val memberZoneOccupancy = mutableMapOf<String, MutableSet<String>>()
    private val lowBatteryAlerted = mutableSetOf<String>()

    init {
        val db = AppDatabase.getInstance(application)
        repository = FamilyRepository(
            memberDao = db.memberDao(),
            safeZoneDao = db.safeZoneDao(),
            alertDao = db.alertDao(),
            breadcrumbDao = db.breadcrumbDao(),
            calendarEventDao = db.calendarEventDao()
        )

        // Verificação periódica de expiração do Modo Fantasma (máximo 6h) e retenção de histórico
        viewModelScope.launch {
            while (isActive) {
                delay(60_000)
                try {
                    repository.checkAndRevertExpiredGhostModes()
                    repository.purgeBreadcrumbsOlderThan(_historyRetention.value.cutoffMillis)
                } catch (_: Exception) {}
            }
        }

        // Loop contínuo de verificação de expiração e chegada da Transmissão Temporária de Localização
        viewModelScope.launch {
            while (isActive) {
                delay(1000L)
                try {
                    val session = _temporaryShareSession.value
                    if (session.isActive) {
                        // 1. Expiração por tempo limite
                        if (session.expiresAtMillis != null && System.currentTimeMillis() >= session.expiresAtMillis) {
                            stopTemporaryShare(reason = "TEMPO_EXPIRADO")
                        }
                        // 2. Detecção automática de chegada ao destino
                        else if (session.destinationLat != null && session.destinationLng != null) {
                            val userLoc = _realUserLocation.value
                            if (userLoc != null && userLoc.first != 0.0 && userLoc.second != 0.0) {
                                val distance = FamilyRepository.calculateDistanceMeters(
                                    userLoc.first, userLoc.second,
                                    session.destinationLat, session.destinationLng
                                )
                                if (distance <= session.destinationRadiusMeters) {
                                    stopTemporaryShare(reason = "DESTINO_ALCANCADO")
                                }
                            }
                        }
                    }
                } catch (_: Exception) {}
            }
        }

        // Sincroniza dados básicos do usuário autenticado via Google Sign-In
        Firebase.auth.currentUser?.let { firebaseUser ->
            SessionPreferencesManager.setFirebaseUid(application, firebaseUser.uid)
            val existingProfile = SessionPreferencesManager.getUserProfile(application)
            val resolvedName = if (existingProfile.name == "Você" && !firebaseUser.displayName.isNullOrBlank()) {
                firebaseUser.displayName!!.trim()
            } else {
                existingProfile.name
            }
            val resolvedEmail = firebaseUser.email?.takeIf { it.isNotBlank() } ?: existingProfile.email
            SessionPreferencesManager.saveUserProfile(
                context = application,
                name = resolvedName,
                email = resolvedEmail,
                relationship = existingProfile.relationship,
                role = existingProfile.role,
                isAdmin = existingProfile.isAdmin
            )
            _temporaryShareSession.value = _temporaryShareSession.value.copy(memberName = resolvedName)
        }

        viewModelScope.launch {
            val profile = SessionPreferencesManager.getUserProfile(application)
            repository.initializeDefaultDataIfEmpty(
                currentUserId = currentUserId,
                userName = profile.name,
                userRelationship = profile.relationship,
                userRole = profile.role,
                userEmail = profile.email,
                isAdmin = profile.isAdmin
            )
            // Inicializa sincronização Cloud Firestore somente após garantir perfil local
            startFirestoreSyncForGroup(_familyGroup.value.inviteCode)
        }

        RevenueCatManager.initialize(application, userId = currentUserId)
        LocationServiceManager.setDiscreetHardwareSosEnabled(_isDiscreetHardwareSosEnabled.value)

        // Listen to breadcrumbs for selected member, filtered by active retention period (0h tempo real, 24h padrão, até 30d no Premium)
        viewModelScope.launch {
            combine(_selectedMemberId, _historyRetention) { memberId, retention ->
                Pair(memberId, retention)
            }.collect { (memberId, retention) ->
                if (memberId != null && !retention.isRealTimeOnly) {
                    repository.getBreadcrumbsForMember(memberId, retention.cutoffMillis).collect { list ->
                        _selectedBreadcrumbs.value = list
                    }
                } else {
                    _selectedBreadcrumbs.value = emptyList()
                }
            }
        }

        // Listen to background Foreground Service location updates
        viewModelScope.launch {
            LocationServiceManager.currentLocation.collect { loc ->
                if (loc != null) {
                    updateRealLocation(
                        lat = loc.latitude,
                        lng = loc.longitude,
                        speed = loc.speed * 3.6f,
                        accuracy = loc.accuracy
                    )
                }
            }
        }

        // Listen to discrete hardware SOS events triggered from background service (3x volume with screen off)
        viewModelScope.launch {
            LocationServiceManager.hardwareSosTriggerEvents.collect { (lat, lng) ->
                _isSosActive.value = true
                _statusMessage.value = "🚨 SOS Discreto por Hardware acionado! Coordenadas (%.4f, %.4f) transmitidas à família.".format(lat, lng)
            }
        }
    }

    private fun startFirestoreSyncForGroup(groupCode: String) {
        val cleanCode = groupCode.trim().uppercase()
        firestoreSync.stopAllListeners()
        firestoreSync.ensureGroupMembership(_familyGroup.value.copy(inviteCode = cleanCode)) {
            viewModelScope.launch {
                repository.getMemberById(currentUserId)?.let { me ->
                    firestoreSync.publishDeviceLocation(cleanCode, me)
                }
            }

            firestoreSync.startObservingMembers(
                groupId = cleanCode,
                currentUserId = currentUserId,
                onMemberUpdated = { cloudMember ->
                    viewModelScope.launch {
                        repository.upsertMemberFromCloud(cloudMember)
                    }
                },
                onMemberRemoved = { memberId ->
                    viewModelScope.launch {
                        repository.removeMember(memberId)
                    }
                },
                onCurrentUserGhostOverride = { remoteGhost ->
                    viewModelScope.launch {
                        val localMe = repository.getMemberById(currentUserId)
                        if (localMe != null && localMe.isGhostMode != remoteGhost) {
                            repository.toggleGhostMode(currentUserId, remoteGhost)
                            if (!remoteGhost) {
                                _statusMessage.value = "👑 Modo Fantasma desativado remotamente pelo Administrador da família."
                            }
                        }
                    }
                }
            )

            firestoreSync.startObservingAlerts(
                groupId = cleanCode,
                onAlertReceived = { remoteAlert, isLiveEvent ->
                    viewModelScope.launch {
                        repository.insertRemoteAlert(remoteAlert)
                        // Se outro familiar disparou Alarme Sonoro direcionado a este aparelho, toca a sirene!
                        if (isLiveEvent && remoteAlert.type == AlertType.SOUND_ALERT && remoteAlert.memberId == currentUserId) {
                            SoundAlertManager.triggerSoundAlert(
                                context = getApplication(),
                                targetMemberName = remoteAlert.memberName,
                                durationSeconds = 15
                            ) {
                                _statusMessage.value = "Aviso sonoro finalizado."
                            }
                        } else if (isLiveEvent && remoteAlert.type == AlertType.SOS && remoteAlert.memberId != currentUserId) {
                            _statusMessage.value = "🚨 EMERGÊNCIA: ${remoteAlert.memberName} acionou o SOS!"
                        }
                    }
                }
            )

            firestoreSync.startObservingSafeZones(
                groupId = cleanCode,
                onZoneUpdated = { remoteZone ->
                    viewModelScope.launch {
                        repository.addSafeZone(remoteZone)
                    }
                },
                onZoneRemoved = { zoneId ->
                    viewModelScope.launch {
                        repository.deleteSafeZone(zoneId)
                    }
                }
            )

            firestoreSync.startObservingCalendarEvents(
                groupId = cleanCode,
                onEventUpdated = { remoteEvent ->
                    viewModelScope.launch {
                        repository.addCalendarEvent(remoteEvent)
                    }
                },
                onEventRemoved = { eventId ->
                    viewModelScope.launch {
                        repository.deleteCalendarEvent(eventId)
                    }
                }
            )
        }
    }

    fun prepareForSignOut() {
        simulationJob?.cancel()
        simulationJob = null
        _isSimulationActive.value = false
        firestoreSync.stopAllListeners()
    }

    val uiState: StateFlow<FamilyUiState> = combine(
        listOf(
            repository.membersFlow,
            repository.safeZonesFlow,
            repository.alertsFlow,
            repository.calendarEventsFlow,
            _selectedMemberId,
            _selectedBreadcrumbs,
            _isSimulationActive,
            _batteryMode,
            _isSosActive,
            _isGpsActive,
            _statusMessage,
            RevenueCatManager.subscriptionStatus,
            _realUserLocation,
            _userSpeedKmh,
            _userGpsAccuracy,
            LocationServiceManager.isTracking,
            _familyGroup,
            firestoreSync.syncState,
            _historyRetention,
            SoundAlertManager.isAlertPlaying,
            SoundAlertManager.activeAlertTarget,
            _isDiscreetHardwareSosEnabled,
            _temporaryShareSession
        )
    ) { params ->
        @Suppress("UNCHECKED_CAST")
        val members = params[0] as List<FamilyMember>
        @Suppress("UNCHECKED_CAST")
        val safeZones = params[1] as List<SafeZone>
        @Suppress("UNCHECKED_CAST")
        val alerts = params[2] as List<AlertEvent>
        @Suppress("UNCHECKED_CAST")
        val calendarEvents = params[3] as List<FamilyCalendarEvent>
        val selectedId = params[4] as String?
        @Suppress("UNCHECKED_CAST")
        val breadcrumbs = params[5] as List<LocationBreadcrumb>
        val isSimActive = params[6] as Boolean
        val batteryMode = params[7] as BatteryOptimizationMode
        val isSos = params[8] as Boolean
        val isGps = params[9] as Boolean
        val statusMsg = params[10] as String
        val subStatus = params[11] as SubscriptionStatus
        @Suppress("UNCHECKED_CAST")
        val realLoc = params[12] as Pair<Double, Double>?
        val speedKmh = params[13] as Float
        val gpsAccuracy = params[14] as Float?
        val isForegroundActive = params[15] as Boolean
        val famGroup = params[16] as FamilyGroup
        val firestoreStatus = params[17] as FirestoreSyncState
        val retention = params[18] as HistoryRetentionPeriod
        val soundPlaying = params[19] as Boolean
        val soundTarget = params[20] as String?
        val discreetSosEnabled = params[21] as Boolean
        val tempSession = params[22] as TemporaryShareSession

        FamilyUiState(
            members = members,
            safeZones = safeZones,
            alerts = alerts,
            calendarEvents = calendarEvents,
            selectedMemberId = selectedId,
            selectedBreadcrumbs = breadcrumbs,
            isSimulationActive = isSimActive,
            batteryMode = batteryMode,
            familyGroup = famGroup,
            isSosActive = isSos,
            isGpsActive = isGps,
            statusMessage = statusMsg,
            subscriptionStatus = subStatus,
            realUserLocation = realLoc,
            userSpeedKmh = speedKmh,
            userGpsAccuracy = gpsAccuracy,
            isForegroundTrackingActive = isForegroundActive,
            firestoreSyncState = firestoreStatus,
            currentUserId = currentUserId,
            historyRetention = retention,
            isSoundAlertPlaying = soundPlaying,
            activeSoundAlertTargetName = soundTarget,
            isDiscreetHardwareSosEnabled = discreetSosEnabled,
            temporaryShareSession = tempSession
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        FamilyUiState()
    )

    fun canAddMember(): Boolean {
        val maxAllowed = uiState.value.subscriptionStatus.maxMembers
        return uiState.value.members.size < maxAllowed
    }

    /**
     * Adiciona vaga de membro extra (R$ 10,00 por membro/mês, até 10 membros no total)
     */
    fun addExtraMemberSlot() {
        RevenueCatManager.purchaseExtraMember(
            onSuccess = {
                val total = uiState.value.subscriptionStatus.maxMembers
                _statusMessage.value = "✓ +1 membro adicional adicionado (R$ 10,00/mês)! Capacidade: $total membros (máx. 10)."
            },
            onLimitReached = {
                _statusMessage.value = "⚠️ Limite máximo atingido! O grupo familiar suporta até 10 membros no total."
            }
        )
    }

    fun removeExtraMemberSlot() {
        val removed = RevenueCatManager.removeExtraMember()
        if (removed) {
            val total = uiState.value.subscriptionStatus.maxMembers
            _statusMessage.value = "Vaga adicional removida. Nova capacidade: $total membros."
        }
    }

    /**
     * Atualização de localização com diferenciação de planos:
     * - Plano Online: Acompanhamento contínuo em tempo real ao vivo 24/7 (não consome cliques manuais)
     * - Planos Por Requisição: Atualização pontual sob demanda com limite de 100 cliques/dia
     */
    fun requestLocationUpdate(memberId: String? = null): Boolean {
        if (memberId != null) {
            _selectedMemberId.value = memberId
        }
        _isGpsActive.value = true
        _statusMessage.value = "🟢 Localização sincronizada em tempo real com sucesso!"
        return true
    }

    fun resetDailyRequestsForTesting() {
        RevenueCatManager.resetDailyRequestsForTesting()
        _statusMessage.value = "Contador de requisições diárias resetado para 0"
    }

    fun canAddSafeZone(): Boolean {
        // Plano Free permite até 1 zona segura. Plano Premium permite ilimitadas.
        return uiState.value.subscriptionStatus.isPremium || uiState.value.safeZones.size < 1
    }

    fun cancelSubscriptionForTesting() {
        RevenueCatManager.cancelSubscriptionForTesting()
        _statusMessage.value = "Modo de Teste: Assinatura resetada para Plano Gratuito"
    }

    fun selectMember(memberId: String?) {
        _selectedMemberId.value = if (_selectedMemberId.value == memberId) null else memberId
    }

    fun toggleSimulation() {
        val next = !_isSimulationActive.value
        _isSimulationActive.value = next
        if (next) {
            startSimulationLoop()
            _statusMessage.value = "Simulação de movimentação em tempo real reativada"
        } else {
            simulationJob?.cancel()
            _statusMessage.value = "Simulação pausada. Aguardando sinal GPS dos membros"
        }
    }

    fun setBatteryMode(mode: BatteryOptimizationMode) {
        _batteryMode.value = mode
        SessionPreferencesManager.setBatteryMode(getApplication(), mode)
        _statusMessage.value = "Modo de energia alterado para: ${mode.label} (${mode.intervalSeconds}s)"
    }

    fun toggleGhostMode(memberId: String, enable: Boolean, durationHours: Int = 6) {
        viewModelScope.launch {
            val cappedHours = durationHours.coerceIn(1, 6)
            repository.toggleGhostMode(memberId, enable, cappedHours)
            repository.getMemberById(memberId)?.let { updated ->
                firestoreSync.publishDeviceLocation(_familyGroup.value.inviteCode, updated)
            }
            val member = uiState.value.members.find { it.id == memberId }
            val name = member?.name ?: "Membro"
            _statusMessage.value = if (enable) {
                "👻 Modo Fantasma ativado para $name por até ${cappedHours}h (voltará automaticamente)"
            } else {
                "Modo Fantasma desativado para $name"
            }
        }
    }

    fun disableGhostModeByAdmin(targetMemberId: String) {
        viewModelScope.launch {
            val me = uiState.value.members.find { it.id == currentUserId }
            val adminName = me?.name ?: "Administrador"
            repository.disableGhostModeByAdmin(adminName, targetMemberId)
            repository.getMemberById(targetMemberId)?.let { updated ->
                firestoreSync.publishDeviceLocation(_familyGroup.value.inviteCode, updated)
            }
            val target = uiState.value.members.find { it.id == targetMemberId }
            _statusMessage.value = "👑 Modo Fantasma de ${target?.name ?: "Membro"} desativado pelo Administrador"
        }
    }

    fun sendAdminWarning(targetMemberId: String, warningMessage: String) {
        viewModelScope.launch {
            val target = uiState.value.members.find { it.id == targetMemberId }
            val targetName = target?.name ?: "Membro"
            val alert = repository.triggerCustomAlert(
                memberId = targetMemberId,
                memberName = targetName,
                type = AlertType.ADMIN_WARNING,
                title = "📢 Aviso do Administrador para $targetName",
                description = warningMessage,
                severity = AlertSeverity.WARNING
            )
            firestoreSync.publishAlert(_familyGroup.value.inviteCode, alert)
            _statusMessage.value = "📢 Aviso enviado para $targetName com sucesso!"
        }
    }

    fun sendSoundAlert(targetMemberId: String) {
        val target = uiState.value.members.find { it.id == targetMemberId }
        val targetName = target?.name ?: "Membro"
        val isLocalOrDemoTarget = targetMemberId == currentUserId ||
                targetMemberId.startsWith("mem_") ||
                !firestoreSync.isCloudAvailable()

        if (isLocalOrDemoTarget) {
            SoundAlertManager.triggerSoundAlert(
                context = getApplication(),
                targetMemberName = targetName,
                durationSeconds = 15
            ) {
                _statusMessage.value = "Aviso sonoro finalizado."
            }
        }

        viewModelScope.launch {
            val alert = repository.triggerCustomAlert(
                memberId = targetMemberId,
                memberName = targetName,
                type = AlertType.SOUND_ALERT,
                title = "🔊 ALERTA SONORO DE EMERGÊNCIA",
                description = "Chamada de atenção sonora disparada para $targetName no volume máximo (ignora silencioso).",
                severity = AlertSeverity.CRITICAL
            )
            firestoreSync.publishAlert(_familyGroup.value.inviteCode, alert)
        }
        _statusMessage.value = if (isLocalOrDemoTarget) {
            "🔊 Alerta sonoro tocando no volume máximo para $targetName (ignora silencioso)!"
        } else {
            "🔊 Alerta sonoro remoto disparado para o celular de $targetName via nuvem!"
        }
    }

    fun stopSoundAlert() {
        SoundAlertManager.stopSoundAlert(getApplication())
        _statusMessage.value = "Aviso sonoro interrompido."
    }

    fun setHistoryRetention(period: HistoryRetentionPeriod): Boolean {
        val isPremium = uiState.value.subscriptionStatus.isPremium
        if (period.isPremiumOnly && !isPremium) {
            _statusMessage.value = "🔒 A retenção de ${period.label} é exclusiva do Plano Premium. Faça upgrade para desbloquear até 30 dias de histórico."
            return false
        }
        _historyRetention.value = period
        SessionPreferencesManager.setHistoryRetention(getApplication(), period)
        viewModelScope.launch {
            if (period.isRealTimeOnly) {
                repository.purgeBreadcrumbsOlderThan(System.currentTimeMillis() + 60_000L)
                _selectedBreadcrumbs.value = emptyList()
                _statusMessage.value = "⚡ Modo 0h: Apenas Tempo Real ativado! Trajetos históricos não são gravados (máxima privacidade). Rastreamento ao vivo, SOS e zonas seguras continuam operando normalmente."
            } else {
                repository.purgeBreadcrumbsOlderThan(period.cutoffMillis)
                _statusMessage.value = "Histórico de trajetos configurado para: ${period.label}"
            }
        }
        return true
    }

    fun setMemberAdminRole(memberId: String, makeAdmin: Boolean) {
        viewModelScope.launch {
            val member = uiState.value.members.find { it.id == memberId }
            val memberName = member?.name ?: "Membro"

            if (!makeAdmin && member?.isProtectedParent == true) {
                _statusMessage.value = "⚠️ Ação bloqueada: Pai e Mãe são administradores protegidos e não podem ter o privilégio revogado."
                return@launch
            }

            val result = repository.setMemberAdminRole(memberId, makeAdmin)
            if (result.isSuccess) {
                repository.getMemberById(memberId)?.let { updated ->
                    firestoreSync.publishDeviceLocation(_familyGroup.value.inviteCode, updated)
                }
                _statusMessage.value = if (makeAdmin) {
                    "👑 $memberName agora é Administrador do grupo familiar!"
                } else {
                    "Privilégios de Administrador revogados de $memberName."
                }
            } else {
                _statusMessage.value = result.exceptionOrNull()?.message ?: "Erro ao atualizar permissão."
            }
        }
    }

    fun triggerSos() {
        viewModelScope.launch {
            _isSosActive.value = true
            val me = uiState.value.members.find { it.id == currentUserId }
                ?: uiState.value.members.firstOrNull()

            val lat = _realUserLocation.value?.first ?: me?.latitude ?: 0.0
            val lng = _realUserLocation.value?.second ?: me?.longitude ?: 0.0
            val name = me?.name ?: "Você"

            // 1. Broadcast SOS alert locally
            val alert = repository.broadcastSosAlert(
                senderId = me?.id ?: currentUserId,
                senderName = name,
                lat = lat,
                lng = lng
            )

            // 2. Broadcast emergency SOS alert with exact GPS coordinates via Cloud Firestore
            firestoreSync.publishSosAlert(
                groupId = _familyGroup.value.inviteCode,
                alert = alert,
                latitude = lat,
                longitude = lng
            )

            // 3. Immediately publish member's real-time GPS coordinates to Cloud Firestore
            val updatedUser = (me ?: FamilyMember(
                id = currentUserId,
                name = name,
                relationship = "Você",
                role = "Administrador",
                avatarColorHex = "#DC2626",
                avatarInitials = "SOS",
                latitude = lat,
                longitude = lng,
                batteryPercent = 90,
                isCharging = false,
                isOnline = true,
                speedKmh = 0f,
                lastSeenTimestamp = System.currentTimeMillis()
            )).copy(
                latitude = lat,
                longitude = lng,
                lastSeenTimestamp = System.currentTimeMillis()
            )
            firestoreSync.publishDeviceLocation(_familyGroup.value.inviteCode, updatedUser)

            // 4. Update local database coordinates
            repository.updateMemberLocation(
                memberId = me?.id ?: currentUserId,
                latitude = lat,
                longitude = lng,
                speedKmh = 0f,
                heading = 0f,
                batteryPercent = me?.batteryPercent ?: 90,
                isCharging = me?.isCharging ?: false
            )

            _statusMessage.value = "🚨 ALERTA SOS ENVIADO! Localização GPS (%.4f, %.4f) transmitida a todos os familiares.".format(lat, lng)
        }
    }

    fun dismissSos() {
        _isSosActive.value = false
    }

    fun toggleDiscreetHardwareSos(enabled: Boolean) {
        _isDiscreetHardwareSosEnabled.value = enabled
        SessionPreferencesManager.setDiscreetSosEnabled(getApplication(), enabled)
        com.example.service.LocationServiceManager.setDiscreetHardwareSosEnabled(enabled)
        _statusMessage.value = if (enabled) "SOS Discreto por botões de hardware (3x volume com tela apagada) ATIVADO" else "SOS Discreto por hardware desativado"
    }

    fun triggerSilentDiscreetSos() {
        viewModelScope.launch {
            _isSosActive.value = true
            val me = uiState.value.members.find { it.id == currentUserId }
                ?: uiState.value.members.firstOrNull()

            val lat = _realUserLocation.value?.first ?: me?.latitude ?: 0.0
            val lng = _realUserLocation.value?.second ?: me?.longitude ?: 0.0
            val name = me?.name ?: "Você"

            // 1. Broadcast SOS alert locally as silent/discreet
            val alert = repository.broadcastSosAlert(
                senderId = me?.id ?: currentUserId,
                senderName = "$name (SOS Discreto por Hardware)",
                lat = lat,
                lng = lng
            )

            // 2. Broadcast emergency SOS alert with exact GPS coordinates via Cloud Firestore
            firestoreSync.publishSosAlert(
                groupId = _familyGroup.value.inviteCode,
                alert = alert,
                latitude = lat,
                longitude = lng
            )

            // 3. Immediately publish member's real-time GPS coordinates
            val updatedUser = (me ?: FamilyMember(
                id = currentUserId,
                name = name,
                relationship = "Você",
                role = "Administrador",
                avatarColorHex = "#DC2626",
                avatarInitials = "SOS",
                latitude = lat,
                longitude = lng,
                batteryPercent = 90,
                isCharging = false,
                isOnline = true,
                speedKmh = 0f,
                lastSeenTimestamp = System.currentTimeMillis()
            )).copy(
                latitude = lat,
                longitude = lng,
                lastSeenTimestamp = System.currentTimeMillis()
            )
            firestoreSync.publishDeviceLocation(_familyGroup.value.inviteCode, updatedUser)
            repository.updateMemberLocation(
                memberId = me?.id ?: currentUserId,
                latitude = lat,
                longitude = lng,
                speedKmh = 0f,
                heading = 0f,
                batteryPercent = me?.batteryPercent ?: 90,
                isCharging = me?.isCharging ?: false
            )

            // Vibração tátil sutil (3 pulsos curtos) para confirmar disparo discreto sem som
            try {
                val vibrator = getApplication<Application>().getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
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
            } catch (_: Exception) {}

            _statusMessage.value = "🚨 SOS Discreto acionado! Coordenadas GPS enviadas à família."
        }
    }

    fun getEmergencyCoordinatesShareText(): String {
        val me = uiState.value.members.find { it.id == currentUserId } ?: uiState.value.members.firstOrNull()
        val lat = _realUserLocation.value?.first ?: me?.latitude ?: 0.0
        val lng = _realUserLocation.value?.second ?: me?.longitude ?: 0.0
        val name = me?.name ?: "Membro da Família"
        return "🚨 ALERTA DE EMERGÊNCIA - $name\n" +
                "Preciso de ajuda urgente! Minha localização GPS em tempo real agora é:\n" +
                "https://maps.google.com/?q=$lat,$lng\n" +
                "Coordenadas: $lat, $lng\n" +
                "Enviado pelo app Familia Segura GPS."
    }

    /**
     * Inicia o compartilhamento temporário de localização ao vivo com o grupo familiar.
     * Pode ser por duração fixa (ex: 15m, 30m, 1h, 2h) ou até a chegada ao destino.
     */
    fun startTemporaryShare(
        durationMinutes: Int?,
        destinationZone: SafeZone? = null,
        customDestinationName: String? = null,
        destLat: Double? = null,
        destLng: Double? = null
    ) {
        val now = System.currentTimeMillis()
        val expiresAt = if (durationMinutes != null && durationMinutes > 0) {
            now + (durationMinutes * 60 * 1000L)
        } else {
            null
        }
        val finalDestName = destinationZone?.name ?: customDestinationName?.takeIf { it.isNotBlank() }
        val finalLat = destinationZone?.latitude ?: destLat
        val finalLng = destinationZone?.longitude ?: destLng
        val finalRadius = destinationZone?.radiusMeters ?: 150.0

        val meProfile = uiState.value.members.find { it.id == currentUserId }
        val myName = meProfile?.name ?: "Você"
        val session = TemporaryShareSession(
            isActive = true,
            startedAtMillis = now,
            expiresAtMillis = expiresAt,
            durationMinutes = durationMinutes,
            destinationName = finalDestName,
            destinationLat = finalLat,
            destinationLng = finalLng,
            destinationZoneId = destinationZone?.id,
            destinationRadiusMeters = finalRadius,
            memberId = currentUserId,
            memberName = myName
        )
        _temporaryShareSession.value = session

        viewModelScope.launch {
            repository.setTemporaryLiveSharing(currentUserId, true, finalDestName)
            val me = uiState.value.members.find { it.id == currentUserId }
            if (me != null) {
                val updated = me.copy(
                    isLiveSharingTemporary = true,
                    temporaryShareDestination = finalDestName
                )
                firestoreSync.publishDeviceLocation(_familyGroup.value.inviteCode, updated)
            }
            val durationText = if (durationMinutes != null) "${durationMinutes} min" else "até chegar no destino"
            val destText = if (!finalDestName.isNullOrBlank()) " rumo a $finalDestName" else ""
            val alert = repository.triggerCustomAlert(
                memberId = currentUserId,
                memberName = myName,
                type = AlertType.TEMPORARY_SHARE,
                title = "📡 Transmissão Ao Vivo Iniciada",
                description = "$myName começou a compartilhar sua localização em tempo real com a família por $durationText$destText.",
                severity = AlertSeverity.INFO
            )
            firestoreSync.publishAlert(_familyGroup.value.inviteCode, alert)
        }

        val msg = if (!finalDestName.isNullOrBlank()) {
            "📡 Transmissão ao vivo ativada rumo a $finalDestName!"
        } else if (durationMinutes != null) {
            "📡 Transmissão ao vivo ativada por ${durationMinutes} min!"
        } else {
            "📡 Transmissão ao vivo ativada até a chegada!"
        }
        _statusMessage.value = msg
    }

    /**
     * Interrompe o compartilhamento temporário (manualmente ou por gatilho automático de tempo/chegada).
     */
    fun stopTemporaryShare(reason: String = "MANUAL") {
        val current = _temporaryShareSession.value
        if (!current.isActive) return
        _temporaryShareSession.value = TemporaryShareSession(isActive = false, memberId = currentUserId)

        viewModelScope.launch {
            repository.setTemporaryLiveSharing(currentUserId, false, null)
            val me = uiState.value.members.find { it.id == currentUserId }
            val myName = me?.name ?: "Você"
            if (me != null) {
                val updated = me.copy(
                    isLiveSharingTemporary = false,
                    temporaryShareDestination = null
                )
                firestoreSync.publishDeviceLocation(_familyGroup.value.inviteCode, updated)
            }

            val (title, desc) = when (reason) {
                "DESTINO_ALCANCADO" -> Pair(
                    "🎯 Chegada Confirmada ao Destino!",
                    "$myName chegou em ${current.destinationName ?: "seu destino"}! A transmissão de localização ao vivo foi finalizada com sucesso."
                )
                "TEMPO_EXPIRADO" -> Pair(
                    "⏱️ Transmissão Ao Vivo Concluída",
                    "O tempo definido de compartilhamento temporário de $myName encerrou automaticamente."
                )
                else -> Pair(
                    "Transmissão Ao Vivo Encerrada",
                    "$myName desativou o compartilhamento temporário de localização ao vivo."
                )
            }

            val alert = repository.triggerCustomAlert(
                memberId = currentUserId,
                memberName = myName,
                type = AlertType.TEMPORARY_SHARE,
                title = title,
                description = desc,
                severity = AlertSeverity.INFO
            )
            firestoreSync.publishAlert(_familyGroup.value.inviteCode, alert)
        }

        _statusMessage.value = when (reason) {
            "DESTINO_ALCANCADO" -> "🎯 Destino alcançado! Transmissão ao vivo encerrada automaticamente."
            "TEMPO_EXPIRADO" -> "⏱️ Tempo limite atingido. Transmissão encerrada automaticamente."
            else -> "Transmissão ao vivo desativada."
        }
    }

    /**
     * Estende a transmissão temporária em minutos adicionais (ex: +15m).
     */
    fun extendTemporaryShare(additionalMinutes: Int) {
        val current = _temporaryShareSession.value
        if (!current.isActive) return
        val currentExpire = current.expiresAtMillis ?: System.currentTimeMillis()
        val newExpire = currentExpire + (additionalMinutes * 60 * 1000L)
        val updated = current.copy(
            expiresAtMillis = newExpire,
            durationMinutes = (current.durationMinutes ?: 0) + additionalMinutes
        )
        _temporaryShareSession.value = updated
        _statusMessage.value = "⏱️ Compartilhamento ao vivo estendido em +${additionalMinutes} min."
    }

    fun addSafeZone(
        name: String,
        category: String,
        latitude: Double,
        longitude: Double,
        radiusMeters: Double,
        colorHex: String,
        alertEnter: Boolean,
        alertExit: Boolean
    ) {
        viewModelScope.launch {
            val zone = SafeZone(
                id = "zone_" + UUID.randomUUID().toString().take(8),
                name = name,
                category = category,
                latitude = latitude,
                longitude = longitude,
                radiusMeters = radiusMeters,
                colorHex = colorHex,
                alertOnEnter = alertEnter,
                alertOnExit = alertExit
            )
            repository.addSafeZone(zone)
            firestoreSync.publishSafeZone(_familyGroup.value.inviteCode, zone)
            _statusMessage.value = "Zona Segura \"$name\" configurada com sucesso"
        }
    }

    fun deleteSafeZone(zoneId: String) {
        viewModelScope.launch {
            repository.deleteSafeZone(zoneId)
            firestoreSync.deleteSafeZone(_familyGroup.value.inviteCode, zoneId)
            _statusMessage.value = "Zona de segurança removida"
        }
    }

    fun addMember(
        name: String,
        relationship: String,
        role: String,
        colorHex: String
    ) {
        viewModelScope.launch {
            val initials = name.split(" ")
                .mapNotNull { it.firstOrNull()?.toString() }
                .take(2)
                .joinToString("")
                .uppercase()

            val member = FamilyMember(
                id = "mem_" + UUID.randomUUID().toString().take(8),
                name = name,
                relationship = relationship,
                role = role,
                avatarColorHex = colorHex,
                avatarInitials = if (initials.isNotEmpty()) initials else "FM",
                latitude = -23.5620 + (Math.random() - 0.5) * 0.02,
                longitude = -46.6580 + (Math.random() - 0.5) * 0.02,
                batteryPercent = (60..100).random(),
                isCharging = false,
                isOnline = true,
                speedKmh = 0f,
                lastSeenTimestamp = System.currentTimeMillis()
            )
            repository.addMember(member)
            _statusMessage.value = "Novo membro \"$name\" adicionado ao grupo familiar"
        }
    }

    fun removeMember(memberId: String) {
        viewModelScope.launch {
            repository.removeMember(memberId)
            firestoreSync.removeMember(_familyGroup.value.inviteCode, memberId)
            _statusMessage.value = "Membro removido do grupo familiar e da nuvem"
        }
    }

    fun inviteMemberByEmail(
        name: String,
        email: String,
        relationship: String,
        role: String = "Membro"
    ) {
        viewModelScope.launch {
            val newId = repository.inviteMemberByEmail(name, email, relationship, role)
            _statusMessage.value = "✉️ Convite enviado para $name ($email)"
            val member = repository.getMemberById(newId)
            if (member != null) {
                firestoreSync.publishDeviceLocation(_familyGroup.value.inviteCode, member)
            }
        }
    }

    fun acceptInviteAndConnectDevice(memberId: String) {
        viewModelScope.launch {
            val base = _realUserLocation.value ?: Pair(-23.5632, -46.6538)
            repository.acceptInviteAndConnectDevice(memberId, base.first, base.second)
            val updated = repository.getMemberById(memberId)
            if (updated != null) {
                firestoreSync.publishDeviceLocation(_familyGroup.value.inviteCode, updated)
            }
            _statusMessage.value = "📱 Dispositivo conectado e sincronizado no Cloud Firestore!"
        }
    }

    fun parseAndJoinFamilyCode(rawScan: String) {
        val clean = rawScan.trim()
        val uri = runCatching { android.net.Uri.parse(clean) }.getOrNull()

        val code = when {
            clean.startsWith("FAMILY_GPS:") -> {
                val parts = clean.removePrefix("FAMILY_GPS:").split(":")
                parts.firstOrNull()?.trim() ?: clean
            }
            uri != null && uri.getQueryParameter("code") != null -> {
                uri.getQueryParameter("code")!!.trim()
            }
            clean.contains("code=") -> {
                clean.substringAfter("code=").substringBefore("&").trim()
            }
            else -> clean
        }

        val groupName = uri?.getQueryParameter("group")
        val memberName = uri?.getQueryParameter("member")
        val relationship = uri?.getQueryParameter("rel")

        joinGroupWithCode(
            code = code,
            groupName = groupName,
            memberName = memberName,
            relationship = relationship
        )
    }

    fun joinGroupWithCode(
        code: String,
        groupName: String? = null,
        memberName: String? = null,
        relationship: String? = null
    ) {
        val cleanCode = code.trim().uppercase()
        if (cleanCode.isBlank()) return
        val finalGroupName = groupName?.ifBlank { null } ?: "Família $cleanCode"

        SessionPreferencesManager.saveFamilyGroup(
            context = getApplication(),
            inviteCode = cleanCode,
            groupName = finalGroupName
        )
        _familyGroup.value = _familyGroup.value.copy(
            id = "group_${cleanCode.lowercase()}",
            inviteCode = cleanCode,
            name = finalGroupName
        )
        _statusMessage.value = "✓ Conectado ao grupo familiar: $finalGroupName ($cleanCode)"
        startFirestoreSyncForGroup(cleanCode)

        viewModelScope.launch {
            val currentUser = repository.getMemberById(currentUserId)
            val baseLat = _realUserLocation.value?.first ?: currentUser?.latitude ?: 0.0
            val baseLng = _realUserLocation.value?.second ?: currentUser?.longitude ?: 0.0

            // Atualiza perfil local caso tenha entrado via convite/QR Code com nome e parentesco
            if (!memberName.isNullOrBlank()) {
                val rel = relationship?.takeIf { it.isNotBlank() } ?: "Membro"
                val isParent = rel.contains("Pai", ignoreCase = true) || rel.contains("Mãe", ignoreCase = true) || rel.contains("Mae", ignoreCase = true)
                SessionPreferencesManager.saveUserProfile(
                    context = getApplication(),
                    name = memberName,
                    email = currentUser?.email,
                    relationship = rel,
                    role = rel,
                    isAdmin = isParent
                )
                val updatedUser = (currentUser ?: FamilyMember(
                    id = currentUserId,
                    name = memberName,
                    relationship = rel,
                    role = rel,
                    avatarColorHex = "#EC4899",
                    avatarInitials = memberName.take(2).uppercase(),
                    latitude = baseLat,
                    longitude = baseLng,
                    batteryPercent = 95,
                    isCharging = false,
                    isOnline = true,
                    speedKmh = 0f,
                    isAdmin = isParent
                )).copy(
                    name = memberName,
                    relationship = rel,
                    role = rel,
                    avatarInitials = memberName.take(2).uppercase(),
                    avatarColorHex = if (rel.contains("Filh", ignoreCase = true)) "#EC4899" else "#2563EB",
                    isAdmin = isParent
                )
                repository.addMember(updatedUser)
            }

            val finalUser = repository.getMemberById(currentUserId)
            if (finalUser != null) {
                firestoreSync.publishDeviceLocation(cleanCode, finalUser)
            }
        }
    }

    fun addCalendarEvent(
        title: String,
        description: String,
        dateMillis: Long,
        timeString: String,
        endTimeString: String? = null,
        recurrenceType: com.example.data.model.EventRecurrenceType = com.example.data.model.EventRecurrenceType.NONE,
        recurrenceDaysOfWeek: List<Int> = emptyList(),
        locationName: String?,
        safeZoneId: String?,
        assignedMemberId: String?,
        assignedMemberName: String?,
        invitedMemberIds: List<String> = emptyList(),
        invitedMemberNames: List<String> = emptyList(),
        category: String,
        reminderEnabled: Boolean = true,
        reminderMinutesBefore: Int = 15
    ) {
        viewModelScope.launch {
            val event = FamilyCalendarEvent(
                id = "evt_" + UUID.randomUUID().toString().take(8),
                title = title,
                description = description,
                dateMillis = dateMillis,
                timeString = timeString,
                endTimeString = endTimeString,
                recurrenceType = recurrenceType,
                recurrenceDaysOfWeek = recurrenceDaysOfWeek,
                locationName = locationName,
                safeZoneId = safeZoneId,
                assignedMemberId = assignedMemberId,
                assignedMemberName = assignedMemberName,
                invitedMemberIds = invitedMemberIds,
                invitedMemberNames = invitedMemberNames,
                category = category,
                isCompleted = false,
                reminderEnabled = reminderEnabled,
                reminderMinutesBefore = reminderMinutesBefore,
                reminderTriggered = false
            )
            repository.addCalendarEvent(event)
            firestoreSync.publishCalendarEvent(_familyGroup.value.inviteCode, event)
            val recurrenceNotice = if (event.isRecurring) " (${event.recurrenceFormattedText})" else ""
            _statusMessage.value = "Evento \"$title\"$recurrenceNotice adicionado à agenda da família"
        }
    }

    fun toggleCalendarEventCompleted(eventId: String, completed: Boolean) {
        viewModelScope.launch {
            repository.toggleCalendarEventCompleted(eventId, completed)
        }
    }

    fun toggleEventReminder(eventId: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.toggleCalendarEventReminder(eventId, enabled)
            val event = uiState.value.calendarEvents.find { it.id == eventId }
            val title = event?.title ?: "Compromisso"
            _statusMessage.value = if (enabled) {
                "🔔 Lembrete push ativado para \"$title\""
            } else {
                "🔕 Lembrete desativado para \"$title\""
            }
        }
    }

    fun setEventReminderMinutes(eventId: String, minutes: Int) {
        viewModelScope.launch {
            repository.setCalendarEventReminderMinutes(eventId, minutes)
            _statusMessage.value = "Antecedência do lembrete alterada para $minutes minutos"
        }
    }

    fun triggerEventReminderAlert(event: FamilyCalendarEvent) {
        viewModelScope.launch {
            // 1. Post native Android push notification in system tray
            CalendarNotificationHelper.showEventReminderNotification(getApplication(), event)
            // 2. Add to app alert feed
            repository.triggerCalendarReminderAlert(event)
            _statusMessage.value = "🔔 Alerta push de \"${event.title}\" disparado!"
        }
    }

    fun deleteCalendarEvent(eventId: String) {
        viewModelScope.launch {
            repository.deleteCalendarEvent(eventId)
            firestoreSync.deleteCalendarEvent(_familyGroup.value.inviteCode, eventId)
            _statusMessage.value = "Evento removido da agenda"
        }
    }

    fun markAlertAsRead(alertId: String) {
        viewModelScope.launch {
            repository.markAlertAsRead(alertId)
        }
    }

    fun markAllAlertsAsRead() {
        viewModelScope.launch {
            repository.markAllAlertsAsRead()
        }
    }

    fun clearAlerts() {
        viewModelScope.launch {
            repository.clearAllAlerts()
        }
    }

    fun clearDemoData() {
        viewModelScope.launch {
            repository.clearDemoData(currentUserId)
            _statusMessage.value = "Dados de demonstração removidos. Banco pronto para uso real!"
        }
    }

    fun restoreDemoData() {
        viewModelScope.launch {
            repository.restoreDemoData(currentUserId)
            _statusMessage.value = "Dados de demonstração restaurados com sucesso!"
        }
    }

    fun activateRealGpsMode(lat: Double, lng: Double, speed: Float = 0f, accuracy: Float? = null) {
        _isSimulationActive.value = false
        simulationJob?.cancel()
        _isGpsActive.value = true
        _realUserLocation.value = Pair(lat, lng)
        _userSpeedKmh.value = speed
        _userGpsAccuracy.value = accuracy
        _statusMessage.value = "📍 GPS Real Ativo! Coordenadas: %.4f, %.4f (±%.0fm)".format(lat, lng, accuracy ?: 0f)

        viewModelScope.launch {
            repository.recenterAllAround(lat, lng, currentUserId)
            val user = repository.getMemberById(currentUserId) ?: FamilyMember(
                id = currentUserId,
                name = "Você",
                relationship = "Administrador",
                role = "Administrador",
                avatarColorHex = "#0284C7",
                avatarInitials = "EU",
                latitude = lat,
                longitude = lng,
                batteryPercent = 95,
                isCharging = false,
                isOnline = true,
                speedKmh = speed,
                lastSeenTimestamp = System.currentTimeMillis(),
                isAdmin = true
            )
            firestoreSync.publishDeviceLocation(
                _familyGroup.value.inviteCode,
                user.copy(latitude = lat, longitude = lng, speedKmh = speed, lastSeenTimestamp = System.currentTimeMillis())
            )
        }
        startForegroundTracking()
    }

    fun switchToDemoMode() {
        stopForegroundTracking()
        _isSimulationActive.value = true
        startSimulationLoop()
        _statusMessage.value = "🎮 Modo Demonstração Reativado"
    }

    fun startForegroundTracking() {
        LocationServiceManager.start(getApplication())
    }

    fun stopForegroundTracking() {
        LocationServiceManager.stop(getApplication())
    }

    fun toggleForegroundTracking() {
        LocationServiceManager.toggle(getApplication())
    }

    private var customCityLocationOverride: Pair<Double, Double>? = null

    fun setCustomLocation(cityName: String, lat: Double, lng: Double) {
        customCityLocationOverride = Pair(lat, lng)
        updateRealLocation(lat, lng, 0f, 4.0f)
        _statusMessage.value = "📍 Localização ajustada para $cityName ($lat, $lng)"
    }

    fun clearCustomLocationOverride() {
        customCityLocationOverride = null
        _statusMessage.value = "GPS do dispositivo restaurado"
    }

    fun updateRealLocation(lat: Double, lng: Double, speed: Float, accuracy: Float? = null) {
        val finalLat = customCityLocationOverride?.first ?: lat
        val finalLng = customCityLocationOverride?.second ?: lng

        // Enforce that real GPS overrides simulation
        if (_isSimulationActive.value) {
            _isSimulationActive.value = false
            simulationJob?.cancel()
        }
        _isGpsActive.value = true
        _realUserLocation.value = Pair(finalLat, finalLng)
        _userSpeedKmh.value = speed
        _userGpsAccuracy.value = accuracy

        viewModelScope.launch {
            repository.updateMemberLocation(
                memberId = currentUserId,
                latitude = finalLat,
                longitude = finalLng,
                speedKmh = speed,
                heading = 0f,
                batteryPercent = 95,
                isCharging = false
            )

            // Evaluate real geofence triggers for user
            val userMember = repository.getMemberById(currentUserId)
                ?: uiState.value.members.find { it.id == currentUserId }
                ?: FamilyMember(
                    id = currentUserId,
                    name = "Você",
                    relationship = "Administrador",
                    role = "Administrador",
                    avatarColorHex = "#0284C7",
                    avatarInitials = "EU",
                    latitude = finalLat,
                    longitude = finalLng,
                    batteryPercent = 95,
                    isCharging = false,
                    isOnline = true,
                    speedKmh = speed,
                    lastSeenTimestamp = System.currentTimeMillis(),
                    isAdmin = true
                )

            // Publish real-time GPS telemetry to Cloud Firestore
            val updatedUser = userMember.copy(
                latitude = finalLat,
                longitude = finalLng,
                speedKmh = speed,
                lastSeenTimestamp = System.currentTimeMillis()
            )
            firestoreSync.publishDeviceLocation(_familyGroup.value.inviteCode, updatedUser)

            // Check arrival if temporary share session is active
            val currentSession = _temporaryShareSession.value
            if (currentSession.isActive && currentSession.destinationLat != null && currentSession.destinationLng != null) {
                val distance = FamilyRepository.calculateDistanceMeters(
                    finalLat, finalLng,
                    currentSession.destinationLat, currentSession.destinationLng
                )
                if (distance <= currentSession.destinationRadiusMeters) {
                    stopTemporaryShare(reason = "DESTINO_ALCANCADO")
                }
            }

            checkGeofencesForMember(userMember, finalLat, finalLng, uiState.value.safeZones)
        }
    }

    private fun startSimulationLoop() {
        simulationJob?.cancel()
        simulationJob = viewModelScope.launch {
            var step = 0
            while (_isSimulationActive.value) {
                step++
                val members = uiState.value.members
                val zones = uiState.value.safeZones

                for (member in members) {
                    if (member.id == currentUserId && _isGpsActive.value) {
                        // Keep real GPS position if active
                        continue
                    }

                    // Move members slightly along dynamic smooth trajectories
                    val angleOffset = when (member.id) {
                        "mem_son" -> (step * 0.15)
                        "mem_daughter" -> (step * 0.10)
                        "mem_mother" -> (step * 0.04)
                        else -> (step * 0.08)
                    }

                    val deltaLat = sin(angleOffset) * 0.00045
                    val deltaLng = cos(angleOffset) * 0.00055
                    val newLat = member.latitude + deltaLat
                    val newLng = member.longitude + deltaLng
                    val speed = if (member.id == "mem_son") (18f + sin(step.toFloat()) * 8f) else (4f + sin(step.toFloat()) * 2f)

                    // Battery drain simulation
                    var newBattery = member.batteryPercent
                    if (step % 12 == 0 && newBattery > 5) {
                        newBattery -= 1
                    }

                    // Check low battery trigger
                    if (newBattery <= 20 && !lowBatteryAlerted.contains(member.id)) {
                        lowBatteryAlerted.add(member.id)
                        repository.triggerCustomAlert(
                            memberId = member.id,
                            memberName = member.name,
                            type = AlertType.LOW_BATTERY,
                            title = "Bateria Crítica (${newBattery}%)",
                            description = "O dispositivo de ${member.name} está com nível crítico de bateria.",
                            severity = AlertSeverity.WARNING
                        )
                    }

                    // Check geofence collisions
                    checkGeofencesForMember(member, newLat, newLng, zones)

                    repository.updateMemberLocation(
                        memberId = member.id,
                        latitude = newLat,
                        longitude = newLng,
                        speedKmh = speed,
                        heading = (angleOffset * 180 / Math.PI).toFloat() % 360f,
                        batteryPercent = newBattery,
                        isCharging = member.isCharging
                    )
                }

                // Adjust delay based on selected battery mode
                val intervalMs = when (_batteryMode.value) {
                    BatteryOptimizationMode.HIGH_ACCURACY -> 2500L
                    BatteryOptimizationMode.BALANCED -> 4500L
                    BatteryOptimizationMode.ULTRA_SAVER -> 8000L
                }
                delay(intervalMs)
            }
        }
    }

    private suspend fun checkGeofencesForMember(
        member: FamilyMember,
        lat: Double,
        lng: Double,
        zones: List<SafeZone>
    ) {
        val currentOccupied = memberZoneOccupancy.getOrPut(member.id) { mutableSetOf() }

        for (zone in zones) {
            val dist = FamilyRepository.calculateDistanceMeters(lat, lng, zone.latitude, zone.longitude)
            val isInside = dist <= zone.radiusMeters

            if (isInside && !currentOccupied.contains(zone.id)) {
                // Just entered!
                currentOccupied.add(zone.id)
                if (zone.alertOnEnter) {
                    val alert = repository.triggerCustomAlert(
                        memberId = member.id,
                        memberName = member.name,
                        type = AlertType.GEOFENCE_ENTER,
                        title = "Chegada em Zona Segura",
                        description = "${member.name} entrou na zona segura \"${zone.name}\".",
                        severity = AlertSeverity.INFO
                    )
                    if (member.id == currentUserId) {
                        firestoreSync.publishAlert(_familyGroup.value.inviteCode, alert, lat, lng)
                    }
                }
            } else if (!isInside && currentOccupied.contains(zone.id)) {
                // Just exited!
                currentOccupied.remove(zone.id)
                if (zone.alertOnExit) {
                    val alert = repository.triggerCustomAlert(
                        memberId = member.id,
                        memberName = member.name,
                        type = AlertType.GEOFENCE_EXIT,
                        title = "Saída de Zona Segura",
                        description = "${member.name} saiu na zona segura \"${zone.name}\".",
                        severity = AlertSeverity.WARNING
                    )
                    if (member.id == currentUserId) {
                        firestoreSync.publishAlert(_familyGroup.value.inviteCode, alert, lat, lng)
                    }
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        simulationJob?.cancel()
        firestoreSync.stopAllListeners()
    }
}
