package com.example.data.repository

import com.example.BuildConfig
import com.example.data.local.AlertDao
import com.example.data.local.AlertEntity
import com.example.data.local.BreadcrumbDao
import com.example.data.local.BreadcrumbEntity
import com.example.data.local.CalendarEventDao
import com.example.data.local.CalendarEventEntity
import com.example.data.local.MemberDao
import com.example.data.local.MemberEntity
import com.example.data.local.SafeZoneDao
import com.example.data.local.SafeZoneEntity
import com.example.data.model.AlertEvent
import com.example.data.model.AlertSeverity
import com.example.data.model.AlertType
import com.example.data.model.BatteryOptimizationMode
import com.example.data.model.EventRecurrenceType
import com.example.data.model.FamilyCalendarEvent
import com.example.data.model.FamilyGroup
import com.example.data.model.FamilyMember
import com.example.data.model.LocationBreadcrumb
import com.example.data.model.SafeZone
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class FamilyRepository(
    private val memberDao: MemberDao,
    private val safeZoneDao: SafeZoneDao,
    private val alertDao: AlertDao,
    private val breadcrumbDao: BreadcrumbDao,
    private val calendarEventDao: CalendarEventDao
) {

    val membersFlow: Flow<List<FamilyMember>> = memberDao.getAllMembers().map { entities ->
        entities.map { it.toDomain() }
    }

    val safeZonesFlow: Flow<List<SafeZone>> = safeZoneDao.getAllZones().map { entities ->
        entities.map { it.toDomain() }
    }

    val alertsFlow: Flow<List<AlertEvent>> = alertDao.getAllAlerts().map { entities ->
        entities.map { it.toDomain() }
    }

    val calendarEventsFlow: Flow<List<FamilyCalendarEvent>> = calendarEventDao.getAllEvents().map { entities ->
        entities.map { it.toDomain() }
    }

    fun getBreadcrumbsForMember(memberId: String, cutoffTimestamp: Long = 0): Flow<List<LocationBreadcrumb>> {
        return breadcrumbDao.getRecentBreadcrumbsSince(memberId, cutoffTimestamp).map { entities ->
            entities.map { it.toDomain() }
        }
    }

    suspend fun getAllMembers(): List<FamilyMember> {
        return memberDao.getAllMembersSync().map { it.toDomain() }
    }

    suspend fun initializeDefaultDataIfEmpty(
        currentUserId: String = "mem_user",
        userName: String = "Você",
        userRelationship: String = "Administrador",
        userRole: String = "Administrador",
        userEmail: String? = null,
        isAdmin: Boolean = true
    ) {
        val existingMembers = memberDao.getAllMembersSync()
        if (existingMembers.isEmpty()) {
            // Sempre inicia limpo com o perfil único do dispositivo real (sem injetar membros falsos de demonstração)
            seedProductionInitialData(
                currentUserId = currentUserId,
                userName = userName,
                userRelationship = userRelationship,
                userRole = userRole,
                userEmail = userEmail,
                isAdmin = isAdmin
            )
            return
        }

        // Migração transparente caso a instalação anterior tenha usado o ID fixo legado "mem_user"
        if (currentUserId != "mem_user") {
            val legacyUser = existingMembers.find { it.id == "mem_user" }
            val currentExists = existingMembers.any { it.id == currentUserId }
            if (legacyUser != null) {
                if (!currentExists) {
                    memberDao.insertOrUpdate(legacyUser.copy(id = currentUserId))
                }
                memberDao.deleteMember("mem_user")
            } else if (!currentExists) {
                seedProductionInitialData(
                    currentUserId = currentUserId,
                    userName = userName,
                    userRelationship = userRelationship,
                    userRole = userRole,
                    userEmail = userEmail,
                    isAdmin = isAdmin
                )
            }
        }
    }

    private suspend fun seedProductionInitialData(
        currentUserId: String = "mem_user",
        userName: String = "Você",
        userRelationship: String = "Administrador",
        userRole: String = "Administrador",
        userEmail: String? = null,
        isAdmin: Boolean = true
    ) {
        val now = System.currentTimeMillis()
        val initials = userName.trim().split(" ")
            .mapNotNull { it.firstOrNull()?.toString() }
            .take(2)
            .joinToString("")
            .uppercase()
            .ifEmpty { "EU" }

        val initialUser = MemberEntity(
            id = currentUserId,
            name = userName,
            relationship = userRelationship,
            role = userRole,
            avatarColorHex = "#0284C7",
            avatarInitials = initials,
            latitude = 0.0,
            longitude = 0.0,
            batteryPercent = 100,
            isCharging = false,
            isOnline = true,
            speedKmh = 0f,
            lastSeenTimestamp = now,
            isGhostMode = false,
            ghostModeUntilMillis = null,
            isAdmin = isAdmin,
            currentZoneName = null,
            headingDegrees = 0f,
            email = userEmail,
            status = "ACTIVE"
        )
        memberDao.insertOrUpdate(initialUser)
    }

    suspend fun clearDemoData(currentUserId: String = "mem_user") {
        // Preserva apenas o perfil real deste dispositivo e remove todos os dados simulados
        val currentUser = memberDao.getMemberById(currentUserId)
            ?: memberDao.getMemberById("mem_user")?.copy(id = currentUserId)
            ?: MemberEntity(
                id = currentUserId,
                name = "Você",
                relationship = "Administrador",
                role = "Administrador",
                avatarColorHex = "#0284C7",
                avatarInitials = "EU",
                latitude = 0.0,
                longitude = 0.0,
                batteryPercent = 100,
                isCharging = false,
                isOnline = true,
                speedKmh = 0f,
                lastSeenTimestamp = System.currentTimeMillis(),
                isGhostMode = false,
                ghostModeUntilMillis = null,
                isAdmin = true,
                currentZoneName = null,
                headingDegrees = 0f,
                email = null,
                status = "ACTIVE"
            )
        memberDao.deleteAllMembers()
        memberDao.insertOrUpdate(currentUser)
        safeZoneDao.deleteAllZones()
        calendarEventDao.deleteAllEvents()
        breadcrumbDao.deleteAllBreadcrumbs()
        alertDao.clearAllAlerts()
    }

    suspend fun restoreDemoData(currentUserId: String = "mem_user") {
        memberDao.deleteAllMembers()
        safeZoneDao.deleteAllZones()
        calendarEventDao.deleteAllEvents()
        breadcrumbDao.deleteAllBreadcrumbs()
        alertDao.clearAllAlerts()
        seedDemoData(currentUserId)
    }

    private suspend fun seedDemoData(currentUserId: String = "mem_user") {
        val now = System.currentTimeMillis()
        // 1. Administrador (Primeiro a instalar o aplicativo) - Papel de Pai / ADM
            val initialUser = MemberEntity(
                id = currentUserId,
                name = "Você",
                relationship = "Pai / Administrador",
                role = "Pai / Administrador",
                avatarColorHex = "#0284C7",
                avatarInitials = "ADM",
                latitude = -23.5632,
                longitude = -46.6538,
                batteryPercent = 95,
                isCharging = false,
                isOnline = true,
                speedKmh = 0f,
                lastSeenTimestamp = now,
                isGhostMode = false,
                ghostModeUntilMillis = null,
                isAdmin = true,
                currentZoneName = "Casa",
                headingDegrees = 0f,
                email = "admin@familia.com",
                status = "ACTIVE"
            )
            memberDao.insertOrUpdate(initialUser)

            // 2. Lucas (Filho) - Inicialmente em Modo Fantasma (com 4h restantes de máx. 6h)
            // Permite ao Administrador testar imediatamente o botão de desativar Modo Fantasma de filhos!
            val sonMember = MemberEntity(
                id = "mem_son",
                name = "Lucas (Filho)",
                relationship = "Filho",
                role = "Criança / Filho",
                avatarColorHex = "#8B5CF6",
                avatarInitials = "LU",
                latitude = -23.5658,
                longitude = -46.6510,
                batteryPercent = 68,
                isCharging = false,
                isOnline = true,
                speedKmh = 14f,
                lastSeenTimestamp = now - 60_000,
                isGhostMode = true,
                ghostModeUntilMillis = now + (4 * 3600 * 1000L),
                isAdmin = false,
                currentZoneName = "Escola",
                headingDegrees = 45f,
                email = "lucas@escola.com",
                status = "ACTIVE"
            )
            memberDao.insertOrUpdate(sonMember)

            // 3. Sofia (Filha)
            val daughterMember = MemberEntity(
                id = "mem_daughter",
                name = "Sofia (Filha)",
                relationship = "Filha",
                role = "Criança / Filha",
                avatarColorHex = "#EC4899",
                avatarInitials = "SO",
                latitude = -23.5615,
                longitude = -46.6495,
                batteryPercent = 82,
                isCharging = false,
                isOnline = true,
                speedKmh = 0f,
                lastSeenTimestamp = now - 120_000,
                isGhostMode = false,
                ghostModeUntilMillis = null,
                isAdmin = false,
                currentZoneName = "Parque",
                headingDegrees = 180f,
                email = "sofia@escola.com",
                status = "ACTIVE"
            )
            memberDao.insertOrUpdate(daughterMember)

            // 4. Mariana (Mãe) - Administradora Protegida (Pai e Mãe não podem ser revogados)
            val motherMember = MemberEntity(
                id = "mem_mother",
                name = "Mariana (Mãe)",
                relationship = "Mãe",
                role = "Mãe / Administradora",
                avatarColorHex = "#10B981",
                avatarInitials = "MA",
                latitude = -23.5610,
                longitude = -46.6570,
                batteryPercent = 91,
                isCharging = true,
                isOnline = true,
                speedKmh = 0f,
                lastSeenTimestamp = now - 30_000,
                isGhostMode = false,
                ghostModeUntilMillis = null,
                isAdmin = true,
                currentZoneName = "Casa",
                headingDegrees = 0f,
                email = "mariana@gmail.com",
                status = "ACTIVE"
            )
            memberDao.insertOrUpdate(motherMember)

            // Zonas Seguras Iniciais
            safeZoneDao.insertOrUpdate(
                SafeZoneEntity(
                    id = "zone_home",
                    name = "Casa",
                    category = "Casa",
                    latitude = -23.5620,
                    longitude = -46.6550,
                    radiusMeters = 200.0,
                    alertOnEnter = true,
                    alertOnExit = true,
                    colorHex = "#10B981"
                )
            )
            safeZoneDao.insertOrUpdate(
                SafeZoneEntity(
                    id = "zone_school",
                    name = "Escola",
                    category = "Escola",
                    latitude = -23.5660,
                    longitude = -46.6505,
                    radiusMeters = 250.0,
                    alertOnEnter = true,
                    alertOnExit = true,
                    colorHex = "#8B5CF6"
                )
            )

            // Breadcrumbs de teste:
            // - Pontos dentro das últimas 24h (visíveis no plano padrão)
            // - Pontos de 3 dias e 7 dias atrás (visíveis ao configurar retenção de até 30d no Premium)
            breadcrumbDao.insertBreadcrumb(
                BreadcrumbEntity(
                    memberId = "mem_son",
                    latitude = -23.5658,
                    longitude = -46.6510,
                    timestamp = now - (2 * 3600 * 1000L), // 2 horas atrás (recente)
                    speedKmh = 14f
                )
            )
            breadcrumbDao.insertBreadcrumb(
                BreadcrumbEntity(
                    memberId = "mem_son",
                    latitude = -23.5645,
                    longitude = -46.6525,
                    timestamp = now - (6 * 3600 * 1000L), // 6 horas atrás (recente)
                    speedKmh = 22f
                )
            )
            breadcrumbDao.insertBreadcrumb(
                BreadcrumbEntity(
                    memberId = "mem_son",
                    latitude = -23.5620,
                    longitude = -46.6550,
                    timestamp = now - (3 * 24 * 3600 * 1000L), // 3 dias atrás (apenas Premium com retenção >= 7 dias)
                    speedKmh = 5f
                )
            )

            // Compromissos Iniciais da Família com Recorrência
            if (calendarEventDao.getEventsCount() == 0) {
                // 1. Recorrente: Natação toda Segunda-feira
                calendarEventDao.insertOrUpdate(
                    CalendarEventEntity(
                        id = "evt_natacao_segunda",
                        title = "Natação do Lucas",
                        description = "Levar mochila com óculos e toalha. Aulas semanais na academia.",
                        dateMillis = now,
                        timeString = "17:30",
                        endTimeString = "18:30",
                        recurrenceType = "WEEKLY",
                        recurrenceDaysOfWeek = listOf(2), // 2 = Calendar.MONDAY (Segunda-feira)
                        locationName = "Academia / Natação",
                        safeZoneId = null,
                        assignedMemberId = "mem_son",
                        assignedMemberName = "Lucas (Filho)",
                        invitedMemberIds = listOf(currentUserId, "mem_mother", "mem_son"),
                        invitedMemberNames = listOf("Você", "Mariana (Mãe)", "Lucas (Filho)"),
                        category = "Esporte",
                        isCompleted = false,
                        reminderEnabled = true,
                        reminderMinutesBefore = 30,
                        reminderTriggered = false
                    )
                )

                // 2. Recorrente: Saída da Escola Sofia (Segunda a Sexta)
                calendarEventDao.insertOrUpdate(
                    CalendarEventEntity(
                        id = "evt_escola_sofia_diaria",
                        title = "Buscar Sofia no Colégio",
                        description = "Carona compartilhada do meio-dia. Saída portão B.",
                        dateMillis = now,
                        timeString = "12:00",
                        endTimeString = "12:30",
                        recurrenceType = "WORKDAYS",
                        recurrenceDaysOfWeek = listOf(2, 3, 4, 5, 6),
                        locationName = "Escola",
                        safeZoneId = "zone_school",
                        assignedMemberId = "mem_daughter",
                        assignedMemberName = "Sofia (Filha)",
                        invitedMemberIds = listOf(currentUserId, "mem_mother"),
                        invitedMemberNames = listOf("Você", "Mariana (Mãe)"),
                        category = "Escola",
                        isCompleted = false,
                        reminderEnabled = true,
                        reminderMinutesBefore = 15,
                        reminderTriggered = false
                    )
                )

                // 3. Pontual: Consulta Pediátrica
                calendarEventDao.insertOrUpdate(
                    CalendarEventEntity(
                        id = "evt_pediatra_pontual",
                        title = "Consulta Pediátrica de Rotina",
                        description = "Levar carteirinha de vacinação e exames recentes.",
                        dateMillis = now + (24 * 3600 * 1000L),
                        timeString = "14:00",
                        endTimeString = "15:00",
                        recurrenceType = "NONE",
                        recurrenceDaysOfWeek = emptyList(),
                        locationName = "Clínica Infantil São Paulo",
                        safeZoneId = null,
                        assignedMemberId = "mem_daughter",
                        assignedMemberName = "Sofia (Filha)",
                        invitedMemberIds = listOf(currentUserId, "mem_mother", "mem_daughter"),
                        invitedMemberNames = listOf("Você", "Mariana (Mãe)", "Sofia (Filha)"),
                        category = "Saúde",
                        isCompleted = false,
                        reminderEnabled = true,
                        reminderMinutesBefore = 60,
                        reminderTriggered = false
                    )
                )
            }
        }

    suspend fun inviteMemberByEmail(
        name: String,
        email: String,
        relationship: String,
        role: String = "Membro",
        colorHex: String = "#EC4899"
    ): String {
        val newId = "mem_invite_" + UUID.randomUUID().toString().take(8)
        val initials = name.trim().split(" ")
            .mapNotNull { it.firstOrNull()?.toString() }
            .take(2)
            .joinToString("")
            .uppercase()
            .ifEmpty { "MB" }

        val entity = MemberEntity(
            id = newId,
            name = name,
            relationship = relationship,
            role = role,
            avatarColorHex = colorHex,
            avatarInitials = initials,
            latitude = 0.0,
            longitude = 0.0,
            batteryPercent = 100,
            isCharging = false,
            isOnline = false,
            speedKmh = 0f,
            lastSeenTimestamp = System.currentTimeMillis(),
            isGhostMode = false,
            ghostModeUntilMillis = null,
            isAdmin = false,
            currentZoneName = null,
            headingDegrees = 0f,
            email = email,
            status = "PENDING_INVITE"
        )
        memberDao.insertOrUpdate(entity)
        return newId
    }

    suspend fun acceptInviteAndConnectDevice(
        memberId: String,
        baseLat: Double,
        baseLng: Double
    ) {
        val now = System.currentTimeMillis()
        val lat = if (baseLat != 0.0) baseLat + 0.0006 else -23.5632
        val lng = if (baseLng != 0.0) baseLng + 0.0005 else -46.6538
        memberDao.updateMemberStatusAndLocation(
            id = memberId,
            status = "ACTIVE",
            isOnline = true,
            lat = lat,
            lng = lng,
            timestamp = now
        )
    }

    suspend fun upsertMemberFromCloud(member: FamilyMember) {
        memberDao.insertOrUpdate(member.toEntity())
    }

    suspend fun insertRemoteAlert(alert: AlertEvent) {
        alertDao.insertAlert(alert.toEntity())
    }

    suspend fun addCalendarEvent(event: FamilyCalendarEvent) {
        calendarEventDao.insertOrUpdate(event.toEntity())
    }

    suspend fun toggleCalendarEventCompleted(eventId: String, completed: Boolean) {
        calendarEventDao.setCompleted(eventId, completed)
    }

    suspend fun toggleCalendarEventReminder(eventId: String, enabled: Boolean) {
        calendarEventDao.setReminderEnabled(eventId, enabled)
    }

    suspend fun setCalendarEventReminderMinutes(eventId: String, minutes: Int) {
        calendarEventDao.setReminderMinutes(eventId, minutes)
    }

    suspend fun markCalendarEventReminderTriggered(eventId: String) {
        calendarEventDao.setReminderTriggered(eventId, true)
    }

    suspend fun triggerCalendarReminderAlert(event: FamilyCalendarEvent) {
        if (!event.reminderEnabled) return

        val participants = if (event.invitedMemberNames.isNotEmpty()) {
            event.invitedMemberNames.zip(event.invitedMemberIds)
        } else {
            listOf((event.assignedMemberName ?: "Família") to (event.assignedMemberId ?: "mem_group"))
        }

        val allNames = if (event.invitedMemberNames.isNotEmpty()) event.invitedMemberNames.joinToString(", ") else (event.assignedMemberName ?: "Família")

        // Cria alerta individual no feed para cada participante selecionado (ex: Mãe e Filho)
        for ((name, memberId) in participants) {
            val alert = AlertEntity(
                id = UUID.randomUUID().toString(),
                memberId = memberId,
                memberName = name,
                type = AlertType.CALENDAR_REMINDER.name,
                title = "📅 Lembrete de Agenda: ${event.title}",
                description = "Compromisso às ${event.timeString}${if (!event.locationName.isNullOrBlank()) " em " + event.locationName else ""}. Participantes: $allNames.",
                timestamp = System.currentTimeMillis(),
                isRead = false,
                severity = AlertSeverity.INFO.name
            )
            alertDao.insertAlert(alert)
        }
        markCalendarEventReminderTriggered(event.id)
    }

    suspend fun deleteCalendarEvent(eventId: String) {
        calendarEventDao.deleteEvent(eventId)
    }

    suspend fun updateMemberLocation(
        memberId: String,
        latitude: Double,
        longitude: Double,
        speedKmh: Float,
        heading: Float,
        batteryPercent: Int,
        isCharging: Boolean
    ) {
        val member = memberDao.getMemberById(memberId) ?: return

        // Geofencing detection contra as zonas seguras cadastradas
        val zones = safeZoneDao.getAllZonesSync()
        val matchedZone = zones.firstOrNull { zone ->
            calculateDistanceMeters(latitude, longitude, zone.latitude, zone.longitude) <= zone.radiusMeters
        }
        val activeZoneName: String? = matchedZone?.name
        val updatedTimestamp = System.currentTimeMillis()

        memberDao.updateLocationAndBattery(
            id = memberId,
            lat = latitude,
            lng = longitude,
            speed = speedKmh,
            heading = heading,
            timestamp = updatedTimestamp,
            battery = batteryPercent,
            isCharging = isCharging,
            currentZone = activeZoneName
        )

        // Store breadcrumb (se coordenadas válidas)
        if (latitude != 0.0 || longitude != 0.0) {
            breadcrumbDao.insertBreadcrumb(
                BreadcrumbEntity(
                    memberId = memberId,
                    latitude = latitude,
                    longitude = longitude,
                    timestamp = updatedTimestamp,
                    speedKmh = speedKmh
                )
            )
        }
    }

    suspend fun getMemberById(memberId: String): FamilyMember? {
        return memberDao.getMemberById(memberId)?.toDomain()
    }

    suspend fun setTemporaryLiveSharing(memberId: String, isLive: Boolean, destination: String? = null) {
        memberDao.updateTemporaryLiveSharing(memberId, isLive, destination)
    }

    suspend fun toggleGhostMode(memberId: String, enableGhost: Boolean, durationHours: Int = 6) {
        val cappedHours = durationHours.coerceIn(1, 6)
        val untilMillis = if (enableGhost) System.currentTimeMillis() + (cappedHours * 3600 * 1000L) else null
        memberDao.setGhostMode(memberId, enableGhost, untilMillis)
    }

    suspend fun disableGhostModeByAdmin(adminName: String, targetMemberId: String) {
        val member = memberDao.getMemberById(targetMemberId)
        memberDao.setGhostMode(targetMemberId, false, null)
        if (member != null) {
            triggerCustomAlert(
                memberId = targetMemberId,
                memberName = member.name,
                type = AlertType.ADMIN_WARNING,
                title = "👁️ Modo Fantasma Desativado pelo Administrador",
                description = "O Administrador ($adminName) desativou o Modo Fantasma de ${member.name} remotamente e restaurou a visibilidade em tempo real.",
                severity = AlertSeverity.INFO
            )
        }
    }

    suspend fun checkAndRevertExpiredGhostModes() {
        val members = memberDao.getAllMembersSync()
        val now = System.currentTimeMillis()
        for (m in members) {
            if (m.isGhostMode && m.ghostModeUntilMillis != null && now >= m.ghostModeUntilMillis) {
                memberDao.setGhostMode(m.id, false, null)
                triggerCustomAlert(
                    memberId = m.id,
                    memberName = m.name,
                    type = AlertType.GEOFENCE_EXIT,
                    title = "👻 Modo Fantasma Expirado (Limite 6h)",
                    description = "O limite máximo de 6 horas do Modo Fantasma de ${m.name} expirou e a localização em tempo real voltou a ser visível automaticamente.",
                    severity = AlertSeverity.INFO
                )
            }
        }
    }

    suspend fun purgeBreadcrumbsOlderThan(cutoffTimestamp: Long) {
        breadcrumbDao.purgeOldBreadcrumbs(cutoffTimestamp)
    }

    suspend fun setMemberAdminRole(memberId: String, isAdmin: Boolean): Result<Unit> {
        val member = memberDao.getMemberById(memberId) ?: return Result.failure(Exception("Membro não encontrado"))
        val domain = member.toDomain()
        if (!isAdmin && domain.isProtectedParent) {
            return Result.failure(Exception("Papel Protegido: Pai e Mãe são administradores permanentes e não podem ter o cargo revogado."))
        }
        val currentRole = member.role
        val updatedRole = if (isAdmin) {
            if (currentRole.contains("Administrador", ignoreCase = true)) currentRole else "$currentRole / Administrador"
        } else {
            currentRole.replace(" / Administrador", "").replace("Administrador", "Membro").trim()
        }
        val updated = member.copy(isAdmin = isAdmin, role = updatedRole)
        memberDao.insertOrUpdate(updated)
        return Result.success(Unit)
    }

    suspend fun addMember(member: FamilyMember) {
        memberDao.insertOrUpdate(member.toEntity())
    }

    suspend fun removeMember(memberId: String) {
        memberDao.deleteMember(memberId)
    }

    suspend fun recenterAllAround(baseLat: Double, baseLng: Double, currentUserId: String = "mem_user") {
        // 1. Atualiza o usuário real deste dispositivo com a coordenada exata do GPS
        val now = System.currentTimeMillis()
        val zones = safeZoneDao.getAllZonesSync()
        val matchedZone = zones.firstOrNull {
            calculateDistanceMeters(baseLat, baseLng, it.latitude, it.longitude) <= it.radiusMeters
        }
        memberDao.updateLocationAndBattery(
            id = currentUserId,
            lat = baseLat,
            lng = baseLng,
            speed = 0f,
            heading = 0f,
            timestamp = now,
            battery = 95,
            isCharging = false,
            currentZone = matchedZone?.name
        )

        // 2. Somente reposiciona membros/zonas de demonstração se o modo demo tiver sido explicitamente restaurado
        val hasDemoMembers = memberDao.getMemberById("mem_son") != null || memberDao.getMemberById("mem_mother") != null
        if (hasDemoMembers) {
            memberDao.updateLocationAndBattery(
                id = "mem_mother",
                lat = baseLat + 0.0022,
                lng = baseLng - 0.0035,
                speed = 0f,
                heading = 0f,
                timestamp = now - 30000,
                battery = 94,
                isCharging = true,
                currentZone = "Casa"
            )

            memberDao.updateLocationAndBattery(
                id = "mem_son",
                lat = baseLat - 0.0032,
                lng = baseLng + 0.0028,
                speed = 18f,
                heading = 90f,
                timestamp = now - 15000,
                battery = 65,
                isCharging = false,
                currentZone = "Escola"
            )

            memberDao.updateLocationAndBattery(
                id = "mem_daughter",
                lat = baseLat + 0.0018,
                lng = baseLng + 0.0042,
                speed = 4f,
                heading = 180f,
                timestamp = now - 20000,
                battery = 45,
                isCharging = false,
                currentZone = "Parque"
            )
        }

        // 3. Insere breadcrumb inicial do usuário real
        breadcrumbDao.insertBreadcrumb(
            BreadcrumbEntity(
                memberId = currentUserId,
                latitude = baseLat,
                longitude = baseLng,
                timestamp = now,
                speedKmh = 0f
            )
        )
    }

    suspend fun addSafeZone(zone: SafeZone) {
        safeZoneDao.insertOrUpdate(zone.toEntity())
    }

    suspend fun deleteSafeZone(zoneId: String) {
        safeZoneDao.deleteZone(zoneId)
    }

    suspend fun broadcastSosAlert(senderId: String, senderName: String, lat: Double, lng: Double): AlertEvent {
        val alert = AlertEntity(
            id = UUID.randomUUID().toString(),
            memberId = senderId,
            memberName = senderName,
            type = AlertType.SOS.name,
            title = "🚨 EMERGÊNCIA SOS DISPARADA!",
            description = "$senderName ativou o botão de socorro SOS! Localização: Lat ${"%.4f".format(lat)}, Lng ${"%.4f".format(lng)}",
            timestamp = System.currentTimeMillis(),
            isRead = false,
            severity = AlertSeverity.CRITICAL.name
        )
        alertDao.insertAlert(alert)
        return alert.toDomain()
    }

    suspend fun triggerCustomAlert(
        memberId: String,
        memberName: String,
        type: AlertType,
        title: String,
        description: String,
        severity: AlertSeverity
    ): AlertEvent {
        val alert = AlertEntity(
            id = UUID.randomUUID().toString(),
            memberId = memberId,
            memberName = memberName,
            type = type.name,
            title = title,
            description = description,
            timestamp = System.currentTimeMillis(),
            isRead = false,
            severity = severity.name
        )
        alertDao.insertAlert(alert)
        return alert.toDomain()
    }

    suspend fun markAlertAsRead(alertId: String) {
        alertDao.markAsRead(alertId)
    }

    suspend fun markAllAlertsAsRead() {
        alertDao.markAllAsRead()
    }

    suspend fun clearAllAlerts() {
        alertDao.clearAllAlerts()
    }

    companion object {
        fun calculateDistanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val r = 6371000.0 // Earth radius in meters
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val a = sin(dLat / 2) * sin(dLat / 2) +
                    cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                    sin(dLon / 2) * sin(dLon / 2)
            val c = 2 * atan2(sqrt(a), sqrt(1 - a))
            return r * c
        }
    }
}

private fun MemberEntity.toDomain(): FamilyMember = FamilyMember(
    id = id,
    name = name,
    relationship = relationship,
    role = role,
    avatarColorHex = avatarColorHex,
    avatarInitials = avatarInitials,
    latitude = latitude,
    longitude = longitude,
    batteryPercent = batteryPercent,
    isCharging = isCharging,
    isOnline = isOnline,
    speedKmh = speedKmh,
    lastSeenTimestamp = lastSeenTimestamp,
    isGhostMode = isGhostMode,
    ghostModeUntilMillis = ghostModeUntilMillis,
    isAdmin = isAdmin,
    currentZoneName = currentZoneName,
    headingDegrees = headingDegrees,
    email = email,
    status = status,
    isLiveSharingTemporary = isLiveSharingTemporary,
    temporaryShareDestination = temporaryShareDestination
)

private fun FamilyMember.toEntity(): MemberEntity = MemberEntity(
    id = id,
    name = name,
    relationship = relationship,
    role = role,
    avatarColorHex = avatarColorHex,
    avatarInitials = avatarInitials,
    latitude = latitude,
    longitude = longitude,
    batteryPercent = batteryPercent,
    isCharging = isCharging,
    isOnline = isOnline,
    speedKmh = speedKmh,
    lastSeenTimestamp = lastSeenTimestamp,
    isGhostMode = isGhostMode,
    ghostModeUntilMillis = ghostModeUntilMillis,
    isAdmin = isAdmin,
    currentZoneName = currentZoneName,
    headingDegrees = headingDegrees,
    email = email,
    status = status,
    isLiveSharingTemporary = isLiveSharingTemporary,
    temporaryShareDestination = temporaryShareDestination
)

private fun SafeZoneEntity.toDomain(): SafeZone = SafeZone(
    id = id,
    name = name,
    category = category,
    latitude = latitude,
    longitude = longitude,
    radiusMeters = radiusMeters,
    alertOnEnter = alertOnEnter,
    alertOnExit = alertOnExit,
    colorHex = colorHex
)

private fun SafeZone.toEntity(): SafeZoneEntity = SafeZoneEntity(
    id = id,
    name = name,
    category = category,
    latitude = latitude,
    longitude = longitude,
    radiusMeters = radiusMeters,
    alertOnEnter = alertOnEnter,
    alertOnExit = alertOnExit,
    colorHex = colorHex
)

private fun AlertEntity.toDomain(): AlertEvent = AlertEvent(
    id = id,
    memberId = memberId,
    memberName = memberName,
    type = try { AlertType.valueOf(type) } catch (e: Exception) { AlertType.GEOFENCE_ENTER },
    title = title,
    description = description,
    timestamp = timestamp,
    isRead = isRead,
    severity = try { AlertSeverity.valueOf(severity) } catch (e: Exception) { AlertSeverity.INFO }
)

private fun AlertEvent.toEntity(): AlertEntity = AlertEntity(
    id = id,
    memberId = memberId,
    memberName = memberName,
    type = type.name,
    title = title,
    description = description,
    timestamp = timestamp,
    isRead = isRead,
    severity = severity.name
)

private fun BreadcrumbEntity.toDomain(): LocationBreadcrumb = LocationBreadcrumb(
    id = id,
    memberId = memberId,
    latitude = latitude,
    longitude = longitude,
    timestamp = timestamp,
    speedKmh = speedKmh
)

private fun CalendarEventEntity.toDomain(): FamilyCalendarEvent = FamilyCalendarEvent(
    id = id,
    title = title,
    description = description,
    dateMillis = dateMillis,
    timeString = timeString,
    endTimeString = endTimeString,
    recurrenceType = try { EventRecurrenceType.valueOf(recurrenceType) } catch (e: Exception) { EventRecurrenceType.NONE },
    recurrenceDaysOfWeek = recurrenceDaysOfWeek,
    locationName = locationName,
    safeZoneId = safeZoneId,
    assignedMemberId = assignedMemberId,
    assignedMemberName = assignedMemberName,
    invitedMemberIds = invitedMemberIds,
    invitedMemberNames = invitedMemberNames,
    category = category,
    isCompleted = isCompleted,
    reminderEnabled = reminderEnabled,
    reminderMinutesBefore = reminderMinutesBefore,
    reminderTriggered = reminderTriggered
)

private fun FamilyCalendarEvent.toEntity(): CalendarEventEntity = CalendarEventEntity(
    id = id,
    title = title,
    description = description,
    dateMillis = dateMillis,
    timeString = timeString,
    endTimeString = endTimeString,
    recurrenceType = recurrenceType.name,
    recurrenceDaysOfWeek = recurrenceDaysOfWeek,
    locationName = locationName,
    safeZoneId = safeZoneId,
    assignedMemberId = assignedMemberId,
    assignedMemberName = assignedMemberName,
    invitedMemberIds = invitedMemberIds,
    invitedMemberNames = invitedMemberNames,
    category = category,
    isCompleted = isCompleted,
    reminderEnabled = reminderEnabled,
    reminderMinutesBefore = reminderMinutesBefore,
    reminderTriggered = reminderTriggered
)

