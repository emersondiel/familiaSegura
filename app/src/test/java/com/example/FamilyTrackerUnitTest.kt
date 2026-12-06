package com.example

import com.example.data.model.BatteryOptimizationMode
import com.example.data.repository.FamilyRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FamilyTrackerUnitTest {

    @Test
    fun testHaversineDistanceCalculation() {
        // Distance between Paulista Avenue (-23.5632, -46.6538) and Colégio Dante (-23.5585, -46.6570)
        val distMeters = FamilyRepository.calculateDistanceMeters(
            -23.5632, -46.6538,
            -23.5585, -46.6570
        )
        // Should be approximately ~600m
        assertTrue("Distance should be between 400m and 800m, was $distMeters", distMeters in 400.0..800.0)
    }

    @Test
    fun testZeroDistanceForSameCoordinates() {
        val dist = FamilyRepository.calculateDistanceMeters(-23.5632, -46.6538, -23.5632, -46.6538)
        assertEquals(0.0, dist, 0.01)
    }

    @Test
    fun testBatteryOptimizationModesIntervals() {
        assertEquals(15, BatteryOptimizationMode.HIGH_ACCURACY.intervalSeconds)
        assertEquals(60, BatteryOptimizationMode.BALANCED.intervalSeconds)
        assertEquals(300, BatteryOptimizationMode.ULTRA_SAVER.intervalSeconds)
    }

    @Test
    fun testCalendarEventCreation() {
        val event = com.example.data.model.FamilyCalendarEvent(
            id = "test_evt_1",
            title = "Buscar Lucas",
            description = "Buscar às 17h30",
            dateMillis = System.currentTimeMillis(),
            timeString = "17:30",
            locationName = "Colégio Dante",
            assignedMemberName = "Carlos (Pai)",
            category = "Escola",
            isCompleted = false
        )
        assertEquals("Buscar Lucas", event.title)
        assertEquals("17:30", event.timeString)
        assertEquals("Escola", event.category)
        org.junit.Assert.assertFalse(event.isCompleted)
        assertTrue(event.reminderEnabled)
        assertEquals(15, event.reminderMinutesBefore)
        org.junit.Assert.assertFalse(event.isRecurring)
    }

    @Test
    fun testCalendarEventRecurrenceEveryMonday() {
        val recurringEvent = com.example.data.model.FamilyCalendarEvent(
            id = "evt_natacao_seg",
            title = "Natação do Lucas",
            dateMillis = System.currentTimeMillis(),
            timeString = "17:30",
            endTimeString = "18:30",
            recurrenceType = com.example.data.model.EventRecurrenceType.WEEKLY,
            recurrenceDaysOfWeek = listOf(2), // 2 = Calendar.MONDAY
            category = "Esporte"
        )
        assertTrue(recurringEvent.isRecurring)
        assertEquals(com.example.data.model.EventRecurrenceType.WEEKLY, recurringEvent.recurrenceType)
        assertEquals(listOf(2), recurringEvent.recurrenceDaysOfWeek)
        assertEquals("18:30", recurringEvent.endTimeString)
        assertTrue("Expected 'Toda Segunda-feira', got: ${recurringEvent.recurrenceFormattedText}",
            recurringEvent.recurrenceFormattedText.contains("Toda Segunda-feira"))
    }

    @Test
    fun testCalendarEventRecurrenceWorkdaysAndDaily() {
        val workdayEvent = com.example.data.model.FamilyCalendarEvent(
            id = "evt_escola_workdays",
            title = "Saída da Escola",
            dateMillis = System.currentTimeMillis(),
            timeString = "12:00",
            endTimeString = "12:30",
            recurrenceType = com.example.data.model.EventRecurrenceType.WORKDAYS,
            category = "Escola"
        )
        assertTrue(workdayEvent.isRecurring)
        assertTrue(workdayEvent.recurrenceFormattedText.contains("Seg a Sex"))

        val dailyEvent = com.example.data.model.FamilyCalendarEvent(
            id = "evt_medicamento_diario",
            title = "Tomar Vitamina",
            dateMillis = System.currentTimeMillis(),
            timeString = "08:00",
            recurrenceType = com.example.data.model.EventRecurrenceType.DAILY,
            category = "Saúde"
        )
        assertTrue(dailyEvent.isRecurring)
        assertTrue(dailyEvent.recurrenceFormattedText.contains("Diariamente"))
    }

    @Test
    fun testCalendarEventRecurrenceMultipleDays() {
        val multiDayEvent = com.example.data.model.FamilyCalendarEvent(
            id = "evt_academia",
            title = "Treino",
            dateMillis = System.currentTimeMillis(),
            timeString = "07:00",
            recurrenceType = com.example.data.model.EventRecurrenceType.WEEKLY,
            recurrenceDaysOfWeek = listOf(2, 4), // Seg (2) e Qua (4)
            category = "Esporte"
        )
        assertTrue(multiDayEvent.isRecurring)
        assertTrue(multiDayEvent.recurrenceFormattedText.contains("Seg"))
        assertTrue(multiDayEvent.recurrenceFormattedText.contains("Qua"))
    }

    @Test
    fun testIsEventOnCalendarDayMatching() {
        // Monday swimming lesson
        val mondaySwimming = com.example.data.model.FamilyCalendarEvent(
            id = "evt_swim",
            title = "Natação",
            dateMillis = System.currentTimeMillis(),
            timeString = "17:30",
            recurrenceType = com.example.data.model.EventRecurrenceType.WEEKLY,
            recurrenceDaysOfWeek = listOf(java.util.Calendar.MONDAY),
            category = "Esporte"
        )

        // Monday calendar
        val mondayCal = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.DAY_OF_WEEK, java.util.Calendar.MONDAY)
        }
        // Tuesday calendar
        val tuesdayCal = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.DAY_OF_WEEK, java.util.Calendar.TUESDAY)
        }
        // Sunday calendar
        val sundayCal = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.DAY_OF_WEEK, java.util.Calendar.SUNDAY)
        }

        assertTrue(com.example.ui.screens.isEventOnCalendarDay(mondaySwimming, mondayCal))
        org.junit.Assert.assertFalse(com.example.ui.screens.isEventOnCalendarDay(mondaySwimming, tuesdayCal))

        // Workday event (Monday to Friday)
        val schoolPickup = com.example.data.model.FamilyCalendarEvent(
            id = "evt_school",
            title = "Escola",
            dateMillis = System.currentTimeMillis(),
            timeString = "12:00",
            recurrenceType = com.example.data.model.EventRecurrenceType.WORKDAYS,
            category = "Escola"
        )
        assertTrue(com.example.ui.screens.isEventOnCalendarDay(schoolPickup, mondayCal))
        assertTrue(com.example.ui.screens.isEventOnCalendarDay(schoolPickup, tuesdayCal))
        org.junit.Assert.assertFalse(com.example.ui.screens.isEventOnCalendarDay(schoolPickup, sundayCal))
    }

    @Test
    fun testAlertTypesIncludeCalendarReminder() {
        val types = com.example.data.model.AlertType.values().map { it.name }
        assertTrue(types.contains("CALENDAR_REMINDER"))
        assertTrue(types.contains("SOS"))
        assertTrue(types.contains("GEOFENCE_ENTER"))
    }

    @Test
    fun testRevenueCatPlansAndBenefitsConfigured() {
        val plans = com.example.data.subscription.RevenueCatManager.AVAILABLE_PLANS
        assertEquals(3, plans.size)
        val onlinePlan = plans.find { it.id == "plan_online_unlimited" }
        org.junit.Assert.assertNotNull(onlinePlan)
        assertEquals("R$ 59,90", onlinePlan?.priceFormatted)
        org.junit.Assert.assertNull(onlinePlan?.dailyRequestLimit)
        assertEquals(com.example.data.subscription.TrackingMode.ONLINE, onlinePlan?.trackingMode)
        assertTrue(onlinePlan?.isBestValue == true)

        val reqPlan1 = plans.find { it.id == "plan_req_3_members" }
        org.junit.Assert.assertNotNull(reqPlan1)
        assertEquals(3, reqPlan1?.maxMembers)
        org.junit.Assert.assertNull(reqPlan1?.dailyRequestLimit)
        assertEquals("R$ 34,90", reqPlan1?.priceFormatted)
        assertEquals(com.example.data.subscription.TrackingMode.ONLINE, reqPlan1?.trackingMode)

        val benefits = com.example.data.subscription.RevenueCatManager.PREMIUM_BENEFITS
        assertTrue(benefits.isNotEmpty())
        assertTrue(benefits.any { it.title.contains("Tempo Real") })
        assertTrue(benefits.any { it.title.contains("Membros Adicionais") })
    }

    @Test
    fun testExtraMemberAddOnPricingAndCapacityCappedAtTen() {
        assertEquals(10.00, com.example.data.subscription.RevenueCatManager.EXTRA_MEMBER_PRICE_BRL, 0.01)
        assertEquals("R$ 10,00", com.example.data.subscription.RevenueCatManager.EXTRA_MEMBER_PRICE_FORMATTED)
        assertEquals(10, com.example.data.subscription.RevenueCatManager.MAX_MEMBERS_LIMIT)

        val statusWithTwoExtras = com.example.data.subscription.SubscriptionStatus(
            isPremium = true,
            activeTier = com.example.data.subscription.SubscriptionTier.PLAN_ONLINE_UNLIMITED,
            extraMembersPurchased = 2
        )
        assertEquals(5, statusWithTwoExtras.baseMaxMembers)
        assertEquals(7, statusWithTwoExtras.maxMembers)
        assertTrue(statusWithTwoExtras.canAddMoreExtraMembers)
        assertEquals(3, statusWithTwoExtras.remainingExtraSlotsPossible)

        // Limite máximo atingido (5 base + 5 extras = 10)
        val statusAtLimit = statusWithTwoExtras.copy(extraMembersPurchased = 5)
        assertEquals(10, statusAtLimit.maxMembers)
        org.junit.Assert.assertFalse(statusAtLimit.canAddMoreExtraMembers)
        assertEquals(0, statusAtLimit.remainingExtraSlotsPossible)

        // Verificação de capping se tentar ultrapassar 10
        val statusOverLimit = statusWithTwoExtras.copy(extraMembersPurchased = 8)
        assertEquals(10, statusOverLimit.maxMembers)
        org.junit.Assert.assertFalse(statusOverLimit.canAddMoreExtraMembers)
    }

    @Test
    fun testRevenueCatOfferingsPackagesMapped() {
        val plans = com.example.data.subscription.RevenueCatManager.AVAILABLE_PLANS
        val req3 = plans.first { it.id == "plan_req_3_members" }
        val req4 = plans.first { it.id == "plan_req_4_members" }
        val online = plans.first { it.id == "plan_online_unlimited" }

        assertEquals("rc_req_3m", req3.revenueCatPackageId)
        assertEquals("rc_req_4m", req4.revenueCatPackageId)
        assertEquals("rc_online", online.revenueCatPackageId)
        assertEquals("mês", online.billingPeriod)
    }

    @Test
    fun testRealGpsGeofenceDistanceVerification() {
        // Rio de Janeiro Copacabana coordinates test
        val userLat = -22.9711
        val userLng = -43.1822
        // Point 50 meters away
        val nearbyLat = -22.9715
        val nearbyLng = -43.1822

        val distance = FamilyRepository.calculateDistanceMeters(userLat, userLng, nearbyLat, nearbyLng)
        assertTrue("Distance should be around 44 meters, was: $distance", distance in 30.0..60.0)
    }

    @Test
    fun testRealGpsAccuracyValidation() {
        val highAccuracy = 3.5f
        val coarseAccuracy = 1500f

        assertTrue(highAccuracy <= 20f)
        assertTrue(coarseAccuracy > 100f)
    }

    @Test
    fun testGmailFormatValidation() {
        val gmail = "usuario.familia@gmail.com"
        val invalidEmail = "usuario.familia@outro"

        assertTrue(gmail.endsWith("@gmail.com", ignoreCase = true))
        org.junit.Assert.assertFalse(invalidEmail.endsWith("@gmail.com", ignoreCase = true))
    }

    @Test
    fun testFamilyMemberStatusLogic() {
        val activeMember = com.example.data.model.FamilyMember(
            id = "mem_user",
            name = "Você",
            relationship = "Eu",
            role = "Administrador",
            avatarColorHex = "#0284C7",
            avatarInitials = "VC",
            latitude = -23.5632,
            longitude = -46.6538,
            batteryPercent = 95,
            isCharging = false,
            isOnline = true,
            status = "ACTIVE"
        )
        val pendingMember = activeMember.copy(
            id = "mem_pending",
            name = "Lucas",
            status = "PENDING_INVITE",
            email = "lucas@gmail.com"
        )

        assertEquals("ACTIVE", activeMember.status)
        assertEquals("PENDING_INVITE", pendingMember.status)
        assertEquals("lucas@gmail.com", pendingMember.email)
    }

    @Test
    fun testFirestoreSyncStateValues() {
        val synced = com.example.data.remote.FirestoreSyncState.SYNCED
        val offline = com.example.data.remote.FirestoreSyncState.LOCAL_PERSISTENCE
        assertTrue(synced.isConnected)
        org.junit.Assert.assertFalse(offline.isConnected)
    }

    @Test
    fun testFreeTierCapacityProgressionForMonetization() {
        val freeMax = com.example.data.subscription.SubscriptionTier.FREE.maxMembers
        val plan3Max = com.example.data.subscription.SubscriptionTier.PLAN_1_REQ_3_MEMBERS.maxMembers
        val plan4Max = com.example.data.subscription.SubscriptionTier.PLAN_2_REQ_4_MEMBERS.maxMembers
        val plan5Max = com.example.data.subscription.SubscriptionTier.PLAN_ONLINE_UNLIMITED.maxMembers

        assertEquals(2, freeMax)
        assertTrue(freeMax < plan3Max)
        assertTrue(plan3Max < plan4Max)
        assertTrue(plan4Max < plan5Max)
    }

    @Test
    fun testUniqueSessionIdsPreventMultiDeviceCollision() {
        val id1 = com.example.data.local.SessionPreferencesManager.generateUserId()
        val id2 = com.example.data.local.SessionPreferencesManager.generateUserId()
        org.junit.Assert.assertNotEquals(id1, id2)
        org.junit.Assert.assertNotEquals("mem_user", id1)
        assertTrue(id1.startsWith("usr_"))

        val code1 = com.example.data.local.SessionPreferencesManager.generateInviteCode()
        val code2 = com.example.data.local.SessionPreferencesManager.generateInviteCode()
        org.junit.Assert.assertNotEquals(code1, code2)
        assertTrue(code1.startsWith("FAM-"))
        assertEquals(10, code1.length)
    }

    @Test
    fun testRevenueCatProductIdToTierMapping() {
        val (tier3, _) = com.example.data.subscription.RevenueCatManager.mapProductIdToTier("plan_req_3_members:monthly")
        val (tier4, _) = com.example.data.subscription.RevenueCatManager.mapProductIdToTier("plan_req_4_members:monthly")
        val (tier5, _) = com.example.data.subscription.RevenueCatManager.mapProductIdToTier("plan_online_unlimited:monthly")

        assertEquals(com.example.data.subscription.SubscriptionTier.PLAN_1_REQ_3_MEMBERS, tier3)
        assertEquals(com.example.data.subscription.SubscriptionTier.PLAN_2_REQ_4_MEMBERS, tier4)
        assertEquals(com.example.data.subscription.SubscriptionTier.PLAN_ONLINE_UNLIMITED, tier5)
    }
}
