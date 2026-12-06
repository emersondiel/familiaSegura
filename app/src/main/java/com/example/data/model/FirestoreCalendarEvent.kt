package com.example.data.model

/**
 * Representação da entidade de Eventos de Agenda no Cloud Firestore (NoSQL).
 * 
 * Estrutura no Firestore:
 * Caminho da Coleção: `family_groups/{groupId}/calendar_events/{eventId}`
 */
data class FirestoreCalendarEvent(
    val id: String = "",
    val groupId: String = "group_fam_1",
    val title: String = "",
    val description: String = "",
    val dateMillis: Long = 0L,
    val timeString: String = "",
    val endTimeString: String? = null,
    val recurrenceType: String = "NONE",
    val recurrenceDaysOfWeek: List<Int> = emptyList(),
    val locationName: String? = null,
    val safeZoneId: String? = null,
    val assignedMemberId: String? = null,
    val assignedMemberName: String? = null,
    val invitedMemberIds: List<String> = emptyList(),
    val invitedMemberNames: List<String> = emptyList(),
    val category: String = "Geral",
    val isCompleted: Boolean = false,
    val reminderEnabled: Boolean = true,
    val reminderMinutesBefore: Int = 15,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    /**
     * Serializa o objeto para o formato Map aceito pelo Firestore SDK.
     */
    fun toMap(): Map<String, Any?> = mapOf(
        "id" to id,
        "groupId" to groupId,
        "title" to title,
        "description" to description,
        "dateMillis" to dateMillis,
        "timeString" to timeString,
        "endTimeString" to endTimeString,
        "recurrenceType" to recurrenceType,
        "recurrenceDaysOfWeek" to recurrenceDaysOfWeek,
        "locationName" to locationName,
        "safeZoneId" to safeZoneId,
        "assignedMemberId" to assignedMemberId,
        "assignedMemberName" to assignedMemberName,
        "invitedMemberIds" to invitedMemberIds,
        "invitedMemberNames" to invitedMemberNames,
        "category" to category,
        "isCompleted" to isCompleted,
        "reminderEnabled" to reminderEnabled,
        "reminderMinutesBefore" to reminderMinutesBefore,
        "createdAt" to createdAt,
        "updatedAt" to updatedAt
    )

    /**
     * Converte o modelo Firestore para o modelo de domínio do aplicativo.
     */
    fun toDomain(): FamilyCalendarEvent = FamilyCalendarEvent(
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
        reminderTriggered = false
    )

    companion object {
        /**
         * Cria uma instância a partir do modelo de domínio FamilyCalendarEvent.
         */
        fun fromDomain(domain: FamilyCalendarEvent, groupId: String = "group_fam_1"): FirestoreCalendarEvent =
            FirestoreCalendarEvent(
                id = domain.id,
                groupId = groupId,
                title = domain.title,
                description = domain.description,
                dateMillis = domain.dateMillis,
                timeString = domain.timeString,
                endTimeString = domain.endTimeString,
                recurrenceType = domain.recurrenceType.name,
                recurrenceDaysOfWeek = domain.recurrenceDaysOfWeek,
                locationName = domain.locationName,
                safeZoneId = domain.safeZoneId,
                assignedMemberId = domain.assignedMemberId,
                assignedMemberName = domain.assignedMemberName,
                invitedMemberIds = domain.invitedMemberIds,
                invitedMemberNames = domain.invitedMemberNames,
                category = domain.category,
                isCompleted = domain.isCompleted,
                reminderEnabled = domain.reminderEnabled,
                reminderMinutesBefore = domain.reminderMinutesBefore,
                createdAt = domain.dateMillis,
                updatedAt = System.currentTimeMillis()
            )

        /**
         * Desserializa a partir de um documento do Firestore (Map<String, Any?>).
         */
        @Suppress("UNCHECKED_CAST")
        fun fromMap(id: String, map: Map<String, Any?>): FirestoreCalendarEvent =
            FirestoreCalendarEvent(
                id = id,
                groupId = (map["groupId"] as? String) ?: "group_fam_1",
                title = (map["title"] as? String) ?: "",
                description = (map["description"] as? String) ?: "",
                dateMillis = (map["dateMillis"] as? Number)?.toLong() ?: 0L,
                timeString = (map["timeString"] as? String) ?: "",
                endTimeString = map["endTimeString"] as? String,
                recurrenceType = (map["recurrenceType"] as? String) ?: "NONE",
                recurrenceDaysOfWeek = ((map["recurrenceDaysOfWeek"] as? List<*>)?.mapNotNull { (it as? Number)?.toInt() }) ?: emptyList(),
                locationName = map["locationName"] as? String,
                safeZoneId = map["safeZoneId"] as? String,
                assignedMemberId = map["assignedMemberId"] as? String,
                assignedMemberName = map["assignedMemberName"] as? String,
                invitedMemberIds = (map["invitedMemberIds"] as? List<String>) ?: emptyList(),
                invitedMemberNames = (map["invitedMemberNames"] as? List<String>) ?: emptyList(),
                category = (map["category"] as? String) ?: "Geral",
                isCompleted = (map["isCompleted"] as? Boolean) ?: false,
                reminderEnabled = (map["reminderEnabled"] as? Boolean) ?: true,
                reminderMinutesBefore = (map["reminderMinutesBefore"] as? Number)?.toInt() ?: 15,
                createdAt = (map["createdAt"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                updatedAt = (map["updatedAt"] as? Number)?.toLong() ?: System.currentTimeMillis()
            )
    }
}
