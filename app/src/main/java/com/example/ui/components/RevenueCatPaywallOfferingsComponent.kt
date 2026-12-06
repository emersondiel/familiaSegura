package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.subscription.PremiumBenefit
import com.example.data.subscription.RevenueCatManager
import com.example.data.subscription.SubscriptionPlan

/**
 * Componente Compose dedicado à exibição das ofertas disponíveis configuradas
 * no RevenueCat e botão de compra com integração Google Play Billing.
 */
@Composable
fun RevenueCatPaywallOfferingsComponent(
    availablePlans: List<SubscriptionPlan> = RevenueCatManager.AVAILABLE_PLANS,
    selectedPlan: SubscriptionPlan,
    onSelectPlan: (SubscriptionPlan) -> Unit,
    onPurchaseClicked: (SubscriptionPlan) -> Unit,
    modifier: Modifier = Modifier,
    isPurchasing: Boolean = false,
    statusFeedback: String? = null,
    onRestorePurchases: (() -> Unit)? = null,
    benefits: List<PremiumBenefit> = RevenueCatManager.PREMIUM_BENEFITS,
    showBenefits: Boolean = true,
    extraMembersCount: Int = 0,
    onAddExtraMember: (() -> Unit)? = null,
    onRemoveExtraMember: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("revenuecat_offerings_component"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Cabeçalho de Ofertas do RevenueCat
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Escolha seu plano familiar:",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Google Play",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Lista de Cards de Ofertas configuradas no RevenueCat
        availablePlans.forEach { plan ->
            val isSelected = plan.id == selectedPlan.id

            RevenueCatOfferingCard(
                plan = plan,
                isSelected = isSelected,
                onClick = { onSelectPlan(plan) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 5.dp)
                    .testTag("offering_card_${plan.id}")
            )
        }

        // Cartão para Adicionar Membros Extras (R$ 10,00 por membro)
        Spacer(modifier = Modifier.height(10.dp))
        ExtraMemberAddOnCard(
            extraMembersCount = extraMembersCount,
            onAddExtraMember = onAddExtraMember,
            onRemoveExtraMember = onRemoveExtraMember,
            modifier = Modifier.fillMaxWidth()
        )

        if (showBenefits && benefits.isNotEmpty()) {
            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Benefícios inclusos na assinatura Premium:",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))

            benefits.forEach { benefit ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = benefit.iconEmoji,
                        fontSize = 18.sp,
                        modifier = Modifier.padding(top = 1.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = benefit.title,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = benefit.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Mensagem de feedback de status (se houver)
        statusFeedback?.let { msg ->
            Text(
                text = msg,
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
            )
        }

        // Botão de Compra com Detalhes da Oferta Selecionada
        RevenueCatPurchaseButton(
            selectedPlan = selectedPlan,
            isPurchasing = isPurchasing,
            onClick = { onPurchaseClicked(selectedPlan) },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("revenuecat_purchase_button")
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Botão Secundário de Restauração de Compras
        if (onRestorePurchases != null) {
            TextButton(
                onClick = onRestorePurchases,
                modifier = Modifier.testTag("revenuecat_restore_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Restaurar Compras Anteriores",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

/**
 * Card individual para cada pacote/oferta do RevenueCat
 */
@Composable
fun RevenueCatOfferingCard(
    plan: SubscriptionPlan,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
        ),
        border = if (isSelected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
        else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.clickable { onClick() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Seletor Circular Indicativo
                Surface(
                    shape = CircleShape,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                    border = BorderStroke(
                        2.dp,
                        if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier.size(24.dp)
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Selecionado",
                            tint = Color.White,
                            modifier = Modifier
                                .size(16.dp)
                                .padding(2.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(14.dp))

                // Detalhes da Oferta (Título, Badge, Capacidade e Recursos)
                Column(modifier = Modifier.weight(1f)) {
                    if (plan.badge != null) {
                        Surface(
                            color = if (plan.isBestValue) Color(0xFF10B981) else Color(0xFF0284C7),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = plan.badge,
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                    }

                    Text(
                        text = plan.title,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = "Proteção para até ${plan.maxMembers} membros",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF38BDF8)
                    )

                    Text(
                        text = "⚡ GPS em tempo real contínuo",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                // Preço e Período de Cobrança
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = plan.priceFormatted,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 20.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "/ ${plan.billingPeriod}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Destaque de Vantagem sobre o plano anterior (Alto Contraste)
            if (plan.upgradeAdvantage.isNotBlank()) {
                Surface(
                    color = if (isSelected) Color(0xFF10B981).copy(alpha = 0.15f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) Color(0xFF10B981).copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("💡", fontSize = 12.sp)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = plan.upgradeAdvantage,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) Color(0xFF34D399) else Color(0xFF38BDF8),
                            lineHeight = 15.sp
                        )
                    }
                }
            }
        }
    }
}

/**
 * Botão de compra primário que se adapta automaticamente ao plano selecionado
 */
@Composable
fun RevenueCatPurchaseButton(
    selectedPlan: SubscriptionPlan,
    isPurchasing: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primaryText = if (selectedPlan.trialDays > 0) {
        "EXPERIMENTAR ${selectedPlan.trialDays} DIAS GRÁTIS"
    } else {
        "ASSINAR AGORA (${selectedPlan.priceFormatted}/${selectedPlan.billingPeriod})"
    }

    val subtitleText = if (selectedPlan.trialDays > 0) {
        "Depois ${selectedPlan.priceFormatted}/${selectedPlan.billingPeriod} • Cancele quando quiser no Google Play"
    } else {
        "Renovação automática • Cancele a qualquer momento"
    }

    Button(
        onClick = onClick,
        enabled = !isPurchasing,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (selectedPlan.isBestValue) Color(0xFF10B981) else MaterialTheme.colorScheme.primary
        ),
        modifier = modifier.height(56.dp)
    ) {
        if (isPurchasing) {
            CircularProgressIndicator(
                color = Color.White,
                modifier = Modifier.size(24.dp),
                strokeWidth = 2.5.dp
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "Conectando ao Google Play...",
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = primaryText,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp,
                    color = Color.White
                )
                Text(
                    text = subtitleText,
                    fontSize = 10.sp,
                    color = Color.White.copy(alpha = 0.85f)
                )
            }
        }
    }
}

/**
 * Cartão para compra de membros extras (R$ 10,00 por membro/mês)
 */
@Composable
fun ExtraMemberAddOnCard(
    extraMembersCount: Int,
    onAddExtraMember: (() -> Unit)?,
    onRemoveExtraMember: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
        modifier = modifier.testTag("extra_member_add_on_card")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = "➕", fontSize = 18.sp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Adicionar Mais Membros",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "R$ 10,00 / membro / mês (máx. 10 membros)",
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF0284C7),
                            fontSize = 12.sp
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color(0xFF0284C7).copy(alpha = 0.15f)
                ) {
                    Text(
                        text = "+R$ 10/membro",
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0284C7),
                        fontSize = 10.sp,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Precisa conectar mais pessoas na família? Adicione vagas de membros adicionais individualmente por R$ 10,00 cada ao seu plano, com limite máximo de 10 membros.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Vagas extras adicionadas: $extraMembersCount",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag("extra_members_count_text")
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { onRemoveExtraMember?.invoke() },
                        enabled = extraMembersCount > 0,
                        modifier = Modifier.size(32.dp).testTag("remove_extra_member_button")
                    ) {
                        Text(
                            text = "－",
                            fontWeight = FontWeight.Black,
                            fontSize = 16.sp,
                            color = if (extraMembersCount > 0) MaterialTheme.colorScheme.onSurface else Color.Gray
                        )
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    Button(
                        onClick = { onAddExtraMember?.invoke() },
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                        modifier = Modifier.height(32.dp).testTag("add_extra_member_button")
                    ) {
                        Text(
                            text = "+ Adicionar (+R$ 10)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }
    }
}
