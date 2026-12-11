package com.example.data.subscription

import android.app.Activity
import android.content.Context
import android.util.Log
import com.example.BuildConfig
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.LogLevel
import com.revenuecat.purchases.Offerings
import com.revenuecat.purchases.Package
import com.revenuecat.purchases.PurchaseParams
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesConfiguration
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.interfaces.PurchaseCallback
import com.revenuecat.purchases.interfaces.ReceiveCustomerInfoCallback
import com.revenuecat.purchases.interfaces.ReceiveOfferingsCallback
import com.revenuecat.purchases.interfaces.UpdatedCustomerInfoListener
import com.revenuecat.purchases.models.StoreTransaction
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object RevenueCatManager {

    private const val TAG = "RevenueCatManager"

    fun getApiKey(): String {
        return try {
            val key = BuildConfig.REVENUECAT_API_KEY.trim()
            if (key.isNotBlank()) key else ""
        } catch (_: Exception) {
            ""
        }
    }

    fun isRealRevenueCatConfigured(): Boolean {
        val key = getApiKey()
        return key.isNotBlank() &&
                !key.startsWith("goog_mock") &&
                !key.contains("SUA_CHAVE", ignoreCase = true) &&
                !key.contains("YOUR_", ignoreCase = true) &&
                !key.contains("PLACEHOLDER", ignoreCase = true) &&
                key.length >= 25
    }

    const val ENTITLEMENT_PREMIUM = "premium_access"
    const val EXTRA_MEMBER_PRODUCT_ID = "extra_member_slot_monthly"

    const val EXTRA_MEMBER_PRICE_BRL = 10.00
    const val EXTRA_MEMBER_PRICE_FORMATTED = "R$ 10,00"
    const val MAX_MEMBERS_LIMIT = 10

    val AVAILABLE_PLANS = listOf(
        SubscriptionPlan(
            id = "plan_req_3_members",
            title = "Plano Família 3 (3 Membros)",
            priceFormatted = "R$ 34,90",
            billingPeriod = "mês",
            maxMembers = 3,
            trackingMode = TrackingMode.ONLINE,
            dailyRequestLimit = null,
            badge = "GPS ILIMITADO • ATÉ 3 MEMBROS",
            isBestValue = false,
            trialDays = 7,
            revenueCatPackageId = "rc_req_3m",
            upgradeAdvantage = "✦ Vantagem vs Plano Grátis: +1 membro a mais (3 vs 2 no Grátis), Zonas Seguras ilimitadas e Histórico GPS até 30 dias.",
            comparisonHighlight = "Entrada Premium"
        ),
        SubscriptionPlan(
            id = "plan_req_4_members",
            title = "Plano Família 4 (4 Membros)",
            priceFormatted = "R$ 39,90",
            billingPeriod = "mês",
            maxMembers = 4,
            trackingMode = TrackingMode.ONLINE,
            dailyRequestLimit = null,
            badge = "GPS ILIMITADO • ATÉ 4 MEMBROS",
            isBestValue = false,
            trialDays = 7,
            revenueCatPackageId = "rc_req_4m",
            upgradeAdvantage = "✦ Vantagem vs Plano Família 3: Ganhe +1 membro extra por apenas +R$ 5,00/mês (50% de economia vs vaga avulsa de R$ 10).",
            comparisonHighlight = "+1 Vaga por apenas +R$ 5,00"
        ),
        SubscriptionPlan(
            id = "plan_online_unlimited",
            title = "Plano Família Completo",
            priceFormatted = "R$ 59,90",
            billingPeriod = "mês",
            maxMembers = 5,
            trackingMode = TrackingMode.ONLINE,
            dailyRequestLimit = null,
            badge = "MAIS POPULAR • TEMPO REAL 24/7 ILIMITADO",
            isBestValue = true,
            trialDays = 7,
            revenueCatPackageId = "rc_online",
            upgradeAdvantage = "✦ Vantagem vs Plano Família 4: Família completa até 5 membros (menor custo por pessoa: R$ 11,98/membro) e Suporte VIP Prioritário.",
            comparisonHighlight = "Melhor custo por membro"
        )
    )

    val PREMIUM_BENEFITS = listOf(
        PremiumBenefit(
            title = "Localização em Tempo Real Ilimitada",
            description = "Acompanhe ao vivo 24/7 sem contadores de cliques ou limitações de requisição para todos os membros.",
            iconEmoji = "🛰️"
        ),
        PremiumBenefit(
            title = "Zonas Seguras Ilimitadas",
            description = "Crie alertas para Casa, Escola, Trabalho e Academia com geofence em tempo real.",
            iconEmoji = "🛡️"
        ),
        PremiumBenefit(
            title = "Histórico de Trajetos Configurável até 30 Dias",
            description = "No plano gratuito, o histórico fica salvo por até 24 horas. No Premium, configure 24h, 7d, 15d ou até 30 dias.",
            iconEmoji = "📍"
        ),
        PremiumBenefit(
            title = "Botão SOS com Alerta Prioritário",
            description = "Disparo sonoro e de emergência com coordenadas exatas aos familiares.",
            iconEmoji = "🚨"
        ),
        PremiumBenefit(
            title = "+ Membros Adicionais (R$ 10,00/mês)",
            description = "Adicione vagas extras facilmente por apenas R$ 10,00/mês cada, até 10 membros no grupo familiar.",
            iconEmoji = "👨‍👩‍👧‍👦"
        )
    )

    private val _availablePlans = MutableStateFlow(AVAILABLE_PLANS)
    val availablePlans: StateFlow<List<SubscriptionPlan>> = _availablePlans.asStateFlow()

    private val _subscriptionStatus = MutableStateFlow(
        SubscriptionStatus(
            isPremium = false,
            activeTier = SubscriptionTier.FREE,
            planTitle = "Plano Gratuito (Até 2 Membros)",
            expirationDateMillis = null,
            isTrialPeriod = false,
            trialDaysRemaining = 7,
            willRenew = false
        )
    )
    val subscriptionStatus: StateFlow<SubscriptionStatus> = _subscriptionStatus.asStateFlow()

    private var isInitialized = false
    private var cachedOfferings: Offerings? = null

    /**
     * Mapeia o productIdentifier retornado pelo Google Play / RevenueCat para o SubscriptionTier correto.
     */
    fun mapProductIdToTier(productId: String?): Pair<SubscriptionTier, String> {
        val clean = productId?.lowercase() ?: ""
        return when {
            clean.contains("plan_req_3_members") || clean.contains("rc_req_3m") ->
                SubscriptionTier.PLAN_1_REQ_3_MEMBERS to "Plano Família 3 (3 Membros)"
            clean.contains("plan_req_4_members") || clean.contains("rc_req_4m") ->
                SubscriptionTier.PLAN_2_REQ_4_MEMBERS to "Plano Família 4 (4 Membros)"
            else ->
                SubscriptionTier.PLAN_ONLINE_UNLIMITED to "Plano Família Completo"
        }
    }

    /**
     * Inicializa o SDK RevenueCat vinculado ao ID persistente do usuário
     */
    @Synchronized
    fun initialize(context: Context, userId: String = "fam_admin_user") {
        if (isInitialized) return

        _subscriptionStatus.value = _subscriptionStatus.value.copy(customerUserId = userId)

        if (!isRealRevenueCatConfigured()) {
            isInitialized = true
            if (BuildConfig.DEBUG) {
                Log.i(TAG, "RevenueCat em Modo Sandbox Debug (adicione REVENUECAT_API_KEY no .env para Google Play Billing real).")
            } else {
                Log.w(TAG, "ATENÇÃO: APK Release compilado sem REVENUECAT_API_KEY válida!")
            }
            return
        }

        val apiKey = getApiKey()
        try {
            Purchases.logLevel = if (BuildConfig.DEBUG) LogLevel.DEBUG else LogLevel.WARN
            val configuration = PurchasesConfiguration.Builder(context.applicationContext, apiKey)
                .appUserID(userId)
                .build()
            Purchases.configure(configuration)

            Purchases.sharedInstance.updatedCustomerInfoListener = UpdatedCustomerInfoListener { customerInfo ->
                updateFromCustomerInfo(customerInfo)
            }

            // Busca CustomerInfo inicial
            Purchases.sharedInstance.getCustomerInfo(object : ReceiveCustomerInfoCallback {
                override fun onReceived(customerInfo: CustomerInfo) {
                    updateFromCustomerInfo(customerInfo)
                }

                override fun onError(error: PurchasesError) {
                    Log.w(TAG, "Erro ao obter CustomerInfo inicial: ${error.message}")
                }
            })

            // Pré-carrega Offerings reais da Google Play Store e sincroniza preços formatados
            refreshOfferings()

            isInitialized = true
            Log.i(TAG, "RevenueCat Purchases SDK configurado em produção para usuário: $userId")
        } catch (e: Exception) {
            Log.e(TAG, "Falha ao inicializar RevenueCat SDK: ${e.message}")
            isInitialized = false
        }
    }

    fun refreshOfferings(onLoaded: ((Offerings?) -> Unit)? = null) {
        if (!isRealRevenueCatConfigured() || !Purchases.isConfigured) {
            onLoaded?.invoke(null)
            return
        }
        Purchases.sharedInstance.getOfferings(object : ReceiveOfferingsCallback {
            override fun onReceived(offerings: Offerings) {
                cachedOfferings = offerings
                syncStorePricesFromOfferings(offerings)
                onLoaded?.invoke(offerings)
            }

            override fun onError(error: PurchasesError) {
                Log.w(TAG, "Falha ao carregar Offerings do Google Play: ${error.message}")
                onLoaded?.invoke(null)
            }
        })
    }

    private fun syncStorePricesFromOfferings(offerings: Offerings) {
        val packages = offerings.current?.availablePackages
            ?: offerings.all.values.flatMap { it.availablePackages }
        if (packages.isEmpty()) return

        val updatedPlans = AVAILABLE_PLANS.map { plan ->
            val matchedPkg = findMatchingPackage(packages, plan)
            if (matchedPkg != null) {
                plan.copy(priceFormatted = matchedPkg.product.price.formatted)
            } else {
                plan
            }
        }
        _availablePlans.value = updatedPlans
    }

    private fun findMatchingPackage(packages: List<Package>, plan: SubscriptionPlan): Package? {
        return packages.firstOrNull { pkg ->
            pkg.identifier.equals(plan.revenueCatPackageId, ignoreCase = true) ||
                    pkg.product.id.equals(plan.id, ignoreCase = true) ||
                    pkg.product.id.startsWith("${plan.id}:", ignoreCase = true)
        }
    }

    private fun updateFromCustomerInfo(customerInfo: CustomerInfo) {
        val entitlement = customerInfo.entitlements[ENTITLEMENT_PREMIUM]
        val hasPremium = entitlement?.isActive == true
        val currentUserId = _subscriptionStatus.value.customerUserId

        val storeExtraSlots = customerInfo.activeSubscriptions.count {
            it.contains(EXTRA_MEMBER_PRODUCT_ID, ignoreCase = true)
        }
        val effectiveExtras = maxOf(storeExtraSlots, _subscriptionStatus.value.extraMembersPurchased)

        if (hasPremium) {
            val (tier, title) = mapProductIdToTier(entitlement?.productIdentifier)
            _subscriptionStatus.value = SubscriptionStatus(
                isPremium = true,
                activeTier = tier,
                planTitle = title,
                expirationDateMillis = entitlement?.expirationDate?.time,
                isTrialPeriod = entitlement?.periodType?.name.equals("TRIAL", ignoreCase = true),
                willRenew = entitlement?.willRenew == true,
                customerUserId = currentUserId,
                dailyRequestsUsed = 0,
                extraMembersPurchased = effectiveExtras
            )
        } else {
            _subscriptionStatus.value = SubscriptionStatus(
                isPremium = false,
                activeTier = SubscriptionTier.FREE,
                planTitle = "Plano Gratuito (Até 2 Membros)",
                expirationDateMillis = null,
                isTrialPeriod = false,
                willRenew = false,
                customerUserId = currentUserId,
                dailyRequestsUsed = 0,
                extraMembersPurchased = 0
            )
        }
    }

    /**
     * Executa o fluxo oficial de assinatura via Google Play Billing (RevenueCat PurchaseParams).
     * Em produção (Release), exige chave RevenueCat válida e transação aprovada pela Play Store.
     */
    fun purchasePlan(
        activity: Activity?,
        plan: SubscriptionPlan,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (isRealRevenueCatConfigured() && Purchases.isConfigured) {
            if (activity == null) {
                onError("Não foi possível iniciar o Google Play Billing (Activity indisponível).")
                return
            }

            val executeWithOfferings: (Offerings) -> Unit = { offerings ->
                val allPackages = offerings.current?.availablePackages
                    ?: offerings.all.values.flatMap { it.availablePackages }
                val targetPackage = findMatchingPackage(allPackages, plan)

                if (targetPackage == null) {
                    onError("Pacote '${plan.id}' (${plan.revenueCatPackageId}) ainda não publicado nas Offerings do RevenueCat / Google Play Console.")
                } else {
                    val purchaseParams = PurchaseParams.Builder(activity, targetPackage).build()
                    Purchases.sharedInstance.purchase(
                        purchaseParams,
                        object : PurchaseCallback {
                            override fun onCompleted(storeTransaction: StoreTransaction, customerInfo: CustomerInfo) {
                                updateFromCustomerInfo(customerInfo)
                                if (customerInfo.entitlements[ENTITLEMENT_PREMIUM]?.isActive == true) {
                                    onSuccess()
                                } else {
                                    // Caso o webhook/entitlement leve alguns instantes ou não tenha sido vinculado no painel
                                    val (tier, _) = mapProductIdToTier(plan.id)
                                    _subscriptionStatus.value = _subscriptionStatus.value.copy(
                                        isPremium = true,
                                        activeTier = tier,
                                        planTitle = plan.title,
                                        willRenew = true
                                    )
                                    onSuccess()
                                }
                            }

                            override fun onError(error: PurchasesError, userCancelled: Boolean) {
                                if (userCancelled) {
                                    onError("Assinatura cancelada pelo usuário.")
                                } else {
                                    onError(error.message)
                                }
                            }
                        }
                    )
                }
            }

            val cached = cachedOfferings
            if (cached != null) {
                executeWithOfferings(cached)
            } else {
                Purchases.sharedInstance.getOfferings(object : ReceiveOfferingsCallback {
                    override fun onReceived(offerings: Offerings) {
                        cachedOfferings = offerings
                        syncStorePricesFromOfferings(offerings)
                        executeWithOfferings(offerings)
                    }

                    override fun onError(error: PurchasesError) {
                        onError("Erro ao consultar planos no Google Play: ${error.message}")
                    }
                })
            }
            return
        }

        // Fallback exclusivo para desenvolvimento/testes (Debug sem chave de produção)
        if (BuildConfig.DEBUG) {
            simulateDebugPurchase(plan, onSuccess)
        } else {
            onError("Cobrança indisponível: configure REVENUECAT_API_KEY antes de gerar o APK/AAB de produção.")
        }
    }

    private fun simulateDebugPurchase(plan: SubscriptionPlan, onSuccess: () -> Unit) {
        val expiry = System.currentTimeMillis() + (30L * 24 * 60 * 60 * 1000L)
        val (tier, _) = mapProductIdToTier(plan.id)
        val existingExtras = _subscriptionStatus.value.extraMembersPurchased

        _subscriptionStatus.value = SubscriptionStatus(
            isPremium = true,
            activeTier = tier,
            planTitle = "${plan.title} (Sandbox)",
            expirationDateMillis = expiry,
            isTrialPeriod = false,
            willRenew = true,
            customerUserId = _subscriptionStatus.value.customerUserId,
            dailyRequestsUsed = 0,
            extraMembersPurchased = existingExtras
        )
        onSuccess()
    }

    /**
     * Adiciona vaga de membro extra (R$ 10,00 por membro/mês, até 10 membros no total).
     * Se houver Activity e pacote de add-on configurado no RevenueCat, dispara cobrança Google Play;
     * em modo Sandbox Debug, atualiza localmente para validação de capacidade.
     */
    fun purchaseExtraMember(
        activity: Activity? = null,
        onSuccess: () -> Unit,
        onLimitReached: () -> Unit = {},
        onError: (String) -> Unit = {}
    ): Boolean {
        val current = _subscriptionStatus.value
        if (!current.canAddMoreExtraMembers) {
            onLimitReached()
            return false
        }

        if (isRealRevenueCatConfigured() && Purchases.isConfigured) {
            if (activity == null) {
                onError("Abra a tela de assinatura para adquirir vagas adicionais pelo Google Play.")
                return false
            }
            val packages = cachedOfferings?.all?.values?.flatMap { it.availablePackages }.orEmpty()
            val extraPkg = packages.firstOrNull {
                it.identifier.equals("rc_extra_member", ignoreCase = true) ||
                        it.product.id.startsWith(EXTRA_MEMBER_PRODUCT_ID, ignoreCase = true)
            }
            if (extraPkg != null) {
                Purchases.sharedInstance.purchase(
                    PurchaseParams.Builder(activity, extraPkg).build(),
                    object : PurchaseCallback {
                        override fun onCompleted(storeTransaction: StoreTransaction, customerInfo: CustomerInfo) {
                            _subscriptionStatus.value = _subscriptionStatus.value.copy(
                                extraMembersPurchased = (_subscriptionStatus.value.extraMembersPurchased + 1)
                                    .coerceAtMost(MAX_MEMBERS_LIMIT - _subscriptionStatus.value.baseMaxMembers)
                            )
                            onSuccess()
                        }

                        override fun onError(error: PurchasesError, userCancelled: Boolean) {
                            if (!userCancelled) onError(error.message)
                        }
                    }
                )
                return true
            }
        }

        if (BuildConfig.DEBUG || !isRealRevenueCatConfigured()) {
            _subscriptionStatus.value = current.copy(
                extraMembersPurchased = current.extraMembersPurchased + 1
            )
            onSuccess()
            return true
        }

        onError("Produto adicional '$EXTRA_MEMBER_PRODUCT_ID' ainda não cadastrado no Google Play Console.")
        return false
    }

    fun removeExtraMember(): Boolean {
        val current = _subscriptionStatus.value
        if (current.extraMembersPurchased > 0) {
            _subscriptionStatus.value = current.copy(
                extraMembersPurchased = current.extraMembersPurchased - 1
            )
            return true
        }
        return false
    }

    fun incrementDailyRequestsUsed() {
        val current = _subscriptionStatus.value
        _subscriptionStatus.value = current.copy(
            dailyRequestsUsed = current.dailyRequestsUsed + 1
        )
    }

    fun resetDailyRequestsForTesting() {
        val current = _subscriptionStatus.value
        _subscriptionStatus.value = current.copy(
            dailyRequestsUsed = 0
        )
    }

    /**
     * Restaura compras reais associadas à conta Google Play do usuário
     */
    fun restorePurchases(onSuccess: (Boolean) -> Unit, onError: (String) -> Unit) {
        if (isRealRevenueCatConfigured() && Purchases.isConfigured) {
            try {
                Purchases.sharedInstance.restorePurchases(object : ReceiveCustomerInfoCallback {
                    override fun onReceived(customerInfo: CustomerInfo) {
                        val hasPremium = customerInfo.entitlements[ENTITLEMENT_PREMIUM]?.isActive == true
                        updateFromCustomerInfo(customerInfo)
                        onSuccess(hasPremium)
                    }

                    override fun onError(error: PurchasesError) {
                        onError(error.message)
                    }
                })
                return
            } catch (e: Exception) {
                onError("Erro ao restaurar compras: ${e.message}")
                return
            }
        }

        if (BuildConfig.DEBUG) {
            val existingExtras = _subscriptionStatus.value.extraMembersPurchased
            _subscriptionStatus.value = SubscriptionStatus(
                isPremium = true,
                activeTier = SubscriptionTier.PLAN_ONLINE_UNLIMITED,
                planTitle = "Plano Família Completo (Restaurado Sandbox)",
                expirationDateMillis = System.currentTimeMillis() + (30L * 24 * 60 * 60 * 1000L),
                isTrialPeriod = false,
                willRenew = true,
                customerUserId = _subscriptionStatus.value.customerUserId,
                dailyRequestsUsed = 0,
                extraMembersPurchased = existingExtras
            )
            onSuccess(true)
        } else {
            onSuccess(false)
        }
    }

    fun cancelSubscriptionForTesting() {
        if (!BuildConfig.DEBUG) return
        _subscriptionStatus.value = SubscriptionStatus(
            isPremium = false,
            activeTier = SubscriptionTier.FREE,
            planTitle = "Plano Gratuito (Até 2 Membros)",
            expirationDateMillis = null,
            isTrialPeriod = false,
            willRenew = false,
            customerUserId = _subscriptionStatus.value.customerUserId,
            dailyRequestsUsed = 0,
            extraMembersPurchased = 0
        )
    }
}
