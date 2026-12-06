package com.example.ui.screens

import android.app.Activity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.subscription.RevenueCatManager
import com.example.data.subscription.SubscriptionPlan
import com.example.ui.components.RevenueCatPaywallOfferingsComponent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaywallBottomSheet(
    isOpen: Boolean,
    onDismiss: () -> Unit,
    onPurchaseSuccess: () -> Unit
) {
    if (!isOpen) return

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = null
    ) {
        PaywallContent(
            onClose = onDismiss,
            onPurchaseSuccess = {
                onPurchaseSuccess()
                onDismiss()
            }
        )
    }
}

@Composable
fun PaywallContent(
    onClose: () -> Unit,
    onPurchaseSuccess: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val status by RevenueCatManager.subscriptionStatus.collectAsState()
    val plans by RevenueCatManager.availablePlans.collectAsState()

    var selectedPlanId by remember { mutableStateOf(RevenueCatManager.AVAILABLE_PLANS.first().id) }
    var statusFeedback by remember { mutableStateOf<String?>(null) }

    val selectedPlan = plans.find { it.id == selectedPlanId }
        ?: plans.first()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top row: Close button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(20.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "GOOGLE PLAY BILLING",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            IconButton(
                onClick = onClose,
                modifier = Modifier.testTag("paywall_close_button")
            ) {
                Icon(Icons.Default.Close, contentDescription = "Fechar")
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Hero Icon with Gradient Shield
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Security,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(38.dp)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "Familia Segura GPS Premium",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )

        Text(
            text = "Proteção ilimitada em tempo real para todos os membros da sua família em uma única assinatura.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )

        // Banner de Demonstração / Avaliação Gratuita Sem Cartão
        Surface(
            color = Color(0xFF10B981).copy(alpha = 0.15f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("✨", fontSize = 24.sp)
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Período de Demonstração Gratuito (7 Dias)",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall,
                        color = Color(0xFF10B981)
                    )
                    Text(
                        text = "Não é necessário informar cartão de crédito ou fazer nenhum pagamento para testar todas as funcionalidades.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Se já for assinante, exibe cartão de status ativo
        if (status.isPremium) {
            Spacer(modifier = Modifier.height(12.dp))
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF10B981).copy(alpha = 0.15f)),
                border = BorderStroke(1.dp, Color(0xFF10B981)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = Color(0xFF10B981),
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Você já é Assinante Premium!",
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF047857),
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                    val expiryStr = status.expirationDateMillis?.let {
                        SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(it))
                    } ?: "Renovação contínua"
                    Text(
                        text = "Plano ativo: ${status.planTitle} • Próxima renovação: $expiryStr",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        var isPurchasing by remember { mutableStateOf(false) }

        // Componente Compose modular para exibição das ofertas RevenueCat e botão de compra
        RevenueCatPaywallOfferingsComponent(
            availablePlans = plans,
            selectedPlan = selectedPlan,
            onSelectPlan = { plan -> selectedPlanId = plan.id },
            onPurchaseClicked = { plan ->
                isPurchasing = true
                RevenueCatManager.purchasePlan(
                    activity = activity,
                    plan = plan,
                    onSuccess = {
                        isPurchasing = false
                        statusFeedback = "Assinatura ativada com sucesso pelo Google Play!"
                        onPurchaseSuccess()
                    },
                    onError = { err ->
                        isPurchasing = false
                        statusFeedback = "Erro ao processar: $err"
                    }
                )
            },
            isPurchasing = isPurchasing,
            statusFeedback = statusFeedback,
            onRestorePurchases = {
                RevenueCatManager.restorePurchases(
                    onSuccess = { hasPremium ->
                        if (hasPremium) {
                            statusFeedback = "Compras restauradas com sucesso!"
                            onPurchaseSuccess()
                        } else {
                            statusFeedback = "Nenhuma assinatura ativa encontrada para esta conta Google Play."
                        }
                    },
                    onError = { err ->
                        statusFeedback = "Erro ao restaurar: $err"
                    }
                )
            },
            showBenefits = true,
            extraMembersCount = status.extraMembersPurchased,
            onAddExtraMember = {
                RevenueCatManager.purchaseExtraMember(
                    activity = activity,
                    onSuccess = {
                        statusFeedback = "+1 membro extra adicionado (+R$ 10,00/mês)! Capacidade: ${status.maxMembers + 1} membros."
                    },
                    onLimitReached = {
                        statusFeedback = "Limite máximo atingido! O grupo familiar suporta até 10 membros no total."
                    },
                    onError = { err ->
                        statusFeedback = err
                    }
                )
            },
            onRemoveExtraMember = {
                val removed = RevenueCatManager.removeExtraMember()
                if (removed) {
                    statusFeedback = "Vaga extra removida. Capacidade atual: ${status.maxMembers - 1} membros."
                }
            }
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Legal Compliance Disclaimer (Obrigatório para Google Play)
        Text(
            text = "Cobrança recorrente processada com segurança pelo Google Play. O pagamento será debitado na sua conta Google ao confirmar a compra. A assinatura renova automaticamente a menos que seja cancelada pelo menos 24 horas antes do término do período atual nas Configurações da Google Play Store. Termos de Uso • Política de Privacidade.",
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
        )
    }
}
