package com.example.data.subscription

enum class TrackingMode(val label: String, val description: String) {
    ON_DEMAND(
        label = "Tempo Real Sob Demanda",
        description = "Atualizações instantâneas de GPS ao solicitar ou movimentar sem limite de cliques"
    ),
    ONLINE(
        label = "Tempo Real Contínuo",
        description = "Acompanhe ao vivo tudo o que está acontecendo 24/7 sem qualquer limite de requisições"
    )
}

enum class SubscriptionTier(
    val maxMembers: Int,
    val trackingMode: TrackingMode,
    val dailyRequestLimit: Int? = null // Ilimitado para todos os modos (sem trava de cliques)
) {
    FREE(maxMembers = 2, trackingMode = TrackingMode.ONLINE, dailyRequestLimit = null),
    PLAN_1_REQ_3_MEMBERS(maxMembers = 3, trackingMode = TrackingMode.ONLINE, dailyRequestLimit = null),
    PLAN_2_REQ_4_MEMBERS(maxMembers = 4, trackingMode = TrackingMode.ONLINE, dailyRequestLimit = null),
    PLAN_ONLINE_UNLIMITED(maxMembers = 5, trackingMode = TrackingMode.ONLINE, dailyRequestLimit = null);

    val isOnline: Boolean get() = true
}

data class SubscriptionPlan(
    val id: String,
    val title: String,
    val priceFormatted: String,
    val billingPeriod: String, // "mês"
    val maxMembers: Int,
    val trackingMode: TrackingMode,
    val dailyRequestLimit: Int? = null,
    val monthlyEquivalentFormatted: String? = null,
    val trialDays: Int = 7,
    val badge: String? = null,
    val isBestValue: Boolean = false,
    val revenueCatPackageId: String = "",
    val upgradeAdvantage: String = "",
    val comparisonHighlight: String = ""
)

data class SubscriptionStatus(
    val isPremium: Boolean = false,
    val activeTier: SubscriptionTier = SubscriptionTier.FREE,
    val planTitle: String = "Plano Gratuito (Até 2 Membros)",
    val expirationDateMillis: Long? = null,
    val isTrialPeriod: Boolean = true,
    val trialDaysRemaining: Int = 7,
    val willRenew: Boolean = false,
    val customerUserId: String = "fam_admin_user",
    val dailyRequestsUsed: Int = 0,
    val extraMembersPurchased: Int = 0
) {
    companion object {
        const val MAX_MEMBERS_CAP = 10
        const val NO_CARD_REQUIRED_NOTICE = "Não é necessário informar cartão de crédito ou fazer pagamento para testar."
    }

    val trackingMode: TrackingMode get() = TrackingMode.ONLINE
    val baseMaxMembers: Int get() = activeTier.maxMembers
    val maxMembers: Int get() = (activeTier.maxMembers + extraMembersPurchased).coerceAtMost(MAX_MEMBERS_CAP)
    val canAddMoreExtraMembers: Boolean get() = (activeTier.maxMembers + extraMembersPurchased) < MAX_MEMBERS_CAP
    val remainingExtraSlotsPossible: Int get() = (MAX_MEMBERS_CAP - (activeTier.maxMembers + extraMembersPurchased)).coerceAtLeast(0)

    val dailyRequestLimit: Int? get() = null
    val isOnline: Boolean get() = true
    val remainingRequestsToday: Int? get() = null
    val hasReachedDailyQuota: Boolean get() = false
}

data class PremiumBenefit(
    val title: String,
    val description: String,
    val iconEmoji: String
)
