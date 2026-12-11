package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Star
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.subscription.RevenueCatManager
import com.example.viewmodel.FamilyUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountScreen(
    state: FamilyUiState,
    onNavigateBack: () -> Unit,
    onOpenPaywall: () -> Unit,
    onCancelSubscriptionTesting: () -> Unit,
    onRestorePurchases: (onResult: (String) -> Unit) -> Unit,
    onAddExtraMember: () -> Unit = {},
    onRemoveExtraMember: () -> Unit = {},
    onSetHistoryRetention: (com.example.data.model.HistoryRetentionPeriod) -> Unit = {},
    onClearDemoData: () -> Unit = {},
    onRestoreDemoData: () -> Unit = {},
    onSignOut: () -> Unit = {}
) {
    BackHandler { onNavigateBack() }

    var actionFeedback by remember { mutableStateOf<String?>(null) }
    var showConfirmClearDemo by remember { mutableStateOf(false) }
    val isPremium = state.subscriptionStatus.isPremium
    val activePlanTitle = state.subscriptionStatus.planTitle

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Gerenciamento de Conta", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("account_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Voltar"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Profile Header Card
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                ),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("account_profile_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val currentUser = state.members.find { it.id == state.currentUserId }
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.primary,
                                        MaterialTheme.colorScheme.tertiary
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = currentUser?.avatarInitials ?: "EU",
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 22.sp
                        )
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = currentUser?.name ?: "Você",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Text(
                            text = "${currentUser?.email?.takeIf { it.isNotBlank() } ?: "Dispositivo Conectado"} • Grupo ${state.familyGroup.inviteCode}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFFF59E0B).copy(alpha = 0.2f)
                        ) {
                            Text(
                                text = if (state.isCurrentUserAdmin) "👑 ${currentUser?.role ?: "Administrador"}" else "👤 ${currentUser?.role ?: "Membro da Família"}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFD97706),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Current Plan Card (Destaque Principal)
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (isPremium) Color(0xFF10B981).copy(alpha = 0.12f)
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                ),
                border = BorderStroke(
                    1.5.dp,
                    if (isPremium) Color(0xFF10B981) else MaterialTheme.colorScheme.outlineVariant
                ),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("account_current_plan_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (isPremium) Icons.Default.Star else Icons.Default.CreditCard,
                                contentDescription = null,
                                tint = if (isPremium) Color(0xFF10B981) else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Plano Atual",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isPremium) Color(0xFF10B981) else Color(0xFF0284C7).copy(alpha = 0.2f)
                        ) {
                            Text(
                                text = if (isPremium) "ATIVO • PREMIUM" else "DEMO (SEM CARTÃO)",
                                color = if (isPremium) Color.White else Color(0xFF0284C7),
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = activePlanTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    val expiryText = state.subscriptionStatus.expirationDateMillis?.let {
                        val dateFormatted = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(it))
                        if (state.subscriptionStatus.isTrialPeriod) {
                            "Período de Demonstração ativo até $dateFormatted (sem cartão)"
                        } else {
                            "Próxima renovação automática: $dateFormatted"
                        }
                    } ?: if (isPremium) "Renovação ativa via Google Play" else "Acesso de demonstração 100% gratuito • Sem cartão de crédito"

                    Text(
                        text = expiryText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp)
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Status of Features
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        PlanFeatureRow(
                            label = "Modo de Rastreamento",
                            value = "Tempo Real Contínuo",
                            status = "Ilimitado 24/7 ✓",
                            isHighlight = true
                        )
                        PlanFeatureRow(
                            label = "Forma de Pagamento",
                            value = if (isPremium) "Google Play Billing" else "Nenhum cartão cadastrado",
                            status = if (isPremium) "Ativo ✓" else "100% Grátis ✓",
                            isHighlight = !isPremium
                        )
                        val extraSlots = state.subscriptionStatus.extraMembersPurchased
                        val extraText = if (extraSlots > 0) " (base ${state.subscriptionStatus.baseMaxMembers} + $extraSlots extras)" else ""
                        PlanFeatureRow(
                            label = "Membros da Família",
                            value = "${state.members.size} de ${state.subscriptionStatus.maxMembers}$extraText",
                            status = if (extraSlots > 0) "+$extraSlots extras (+R$ ${extraSlots * 10})" else "Máx. ${state.subscriptionStatus.maxMembers}",
                            isHighlight = state.members.size >= state.subscriptionStatus.maxMembers
                        )
                        PlanFeatureRow(
                            label = "Zonas Seguras (Geofences)",
                            value = "${state.safeZones.size} zonas",
                            status = if (isPremium) "Ilimitado ✓" else "Máx. 1 no Grátis",
                            isHighlight = !isPremium && state.safeZones.size >= 1
                        )
                        PlanFeatureRow(
                            label = "Histórico de Trajetos GPS",
                            value = state.historyRetention.label,
                            status = if (state.historyRetention.isRealTimeOnly) "0h Tempo Real Puro ✓"
                                     else if (isPremium) "Configurável até 30d ✓"
                                     else "Padrão 24h",
                            isHighlight = isPremium || state.historyRetention.isRealTimeOnly
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Configuração de Retenção do Histórico GPS (0h Tempo Real, 24h Padrão, até 30 dias no Premium)
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("🕒", fontSize = 18.sp)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Retenção de Histórico de Trajetos",
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (state.historyRetention.isRealTimeOnly) Color(0xFF0284C7).copy(alpha = 0.2f)
                                            else if (isPremium) Color(0xFF10B981).copy(alpha = 0.2f)
                                            else Color.Gray.copy(alpha = 0.2f)
                                ) {
                                    Text(
                                        text = if (state.historyRetention.isRealTimeOnly) "TEMPO REAL (0H)"
                                               else if (isPremium) "PREMIUM (ATÉ 30D)"
                                               else "PADRÃO (24H)",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (state.historyRetention.isRealTimeOnly) Color(0xFF0284C7)
                                                else if (isPremium) Color(0xFF047857)
                                                else Color.DarkGray,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = if (state.historyRetention.isRealTimeOnly) {
                                    "Modo 0 Horas Ativo: Nenhum log ou histórico de percursos é gravado no aparelho. Apenas localização instantânea em tempo real é exibida no mapa."
                                } else if (isPremium) {
                                    "Plano Premium Ativo: Escolha entre 0h (Tempo Real), 24 horas, 7 dias, 15 dias ou até 30 dias de histórico de trajetos GPS salvos."
                                } else {
                                    "Plano Padrão: Você pode alternar livremente entre 0h (Apenas Tempo Real) ou 24 horas (Padrão). Faça upgrade para o Premium para salvar até 30 dias de histórico."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                com.example.data.model.HistoryRetentionPeriod.values().forEach { period ->
                                    val isSelected = state.historyRetention == period
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = {
                                            if (period.isPremiumOnly && !isPremium) {
                                                onOpenPaywall()
                                            } else {
                                                onSetHistoryRetention(period)
                                            }
                                        },
                                        label = {
                                            Text(
                                                text = if (period.isPremiumOnly && !isPremium) "${period.label} 🔒" else period.label,
                                                fontSize = 11.sp,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                            )
                                        }
                                    )
                                }
                            }

                            // Validação explicativa sobre o modo 0 Horas (Tempo Real)
                            Spacer(modifier = Modifier.height(10.dp))
                            if (state.historyRetention.isRealTimeOnly) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0xFF0284C7).copy(alpha = 0.1f),
                                    border = BorderStroke(1.dp, Color(0xFF0284C7).copy(alpha = 0.3f))
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text("⚡", fontSize = 16.sp)
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "Validação: Atrapalha alguma funcionalidade?",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp,
                                                color = Color(0xFF0369A1)
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "• NÃO atrapalha! Rastreamento ao vivo no mapa, alertas de cerca virtual (zonas seguras), botão SOS e alarme sonoro continuam funcionando 100% em tempo real.\n• Apenas a linha de percurso anterior (breadcrumbs) deixa de ser gravada, garantindo privacidade absoluta e menor consumo de bateria e memória.",
                                            fontSize = 11.sp,
                                            color = Color(0xFF0C4A6E),
                                            lineHeight = 15.sp
                                        )
                                    }
                                }
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f)
                                ) {
                                    Text(
                                        text = "💡 Dica de Privacidade: Selecione \"0h (Apenas Tempo Real)\" se preferir que o aplicativo funcione exclusivamente ao vivo, sem guardar nenhum histórico de localização.",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // Botão Principal para Abrir o Paywall do RevenueCat
                    Button(
                        onClick = onOpenPaywall,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isPremium) MaterialTheme.colorScheme.primary else Color(0xFF10B981)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("account_open_paywall_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isPremium) "VER PLANOS OU ALTERAR ASSINATURA" else "FAZER UPGRADE PARA PREMIUM (7 DIAS GRÁTIS)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }
            }

            // Gerenciamento de Membros Extras (R$ 10/mês, até 10 membros)
            if (isPremium) {
                Spacer(modifier = Modifier.height(14.dp))

                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                    border = BorderStroke(1.dp, Color(0xFF0284C7).copy(alpha = 0.3f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("account_extra_members_card")
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(text = "👨‍👩‍👧‍👦", fontSize = 20.sp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "Membros Adicionais",
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "R$ 10,00 / membro / mês (limite de 10)",
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF0284C7),
                                        fontSize = 12.sp
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (!state.subscriptionStatus.canAddMoreExtraMembers) Color(0xFFEF4444).copy(alpha = 0.15f)
                                       else Color(0xFF10B981).copy(alpha = 0.15f)
                            ) {
                                Text(
                                    text = if (!state.subscriptionStatus.canAddMoreExtraMembers) "MÁX. 10"
                                           else "${state.subscriptionStatus.maxMembers}/10 VAGAS",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (!state.subscriptionStatus.canAddMoreExtraMembers) Color(0xFFDC2626)
                                           else Color(0xFF047857),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "Conecte mais familiares ao plano atual por apenas R$ 10,00/mês para cada vaga adicional, limitado a no máximo 10 membros no grupo.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "Vagas: ${state.subscriptionStatus.maxMembers} membros",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Base: ${state.subscriptionStatus.baseMaxMembers} + Extras: ${state.subscriptionStatus.extraMembersPurchased}",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (state.subscriptionStatus.extraMembersPurchased > 0) {
                                    OutlinedButton(
                                        onClick = onRemoveExtraMember,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        modifier = Modifier
                                            .height(34.dp)
                                            .testTag("account_remove_extra_member_button")
                                    ) {
                                        Text("Remover Vaga", fontSize = 11.sp)
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                }

                                Button(
                                    onClick = onAddExtraMember,
                                    enabled = state.subscriptionStatus.canAddMoreExtraMembers,
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                    modifier = Modifier
                                        .height(34.dp)
                                        .testTag("account_add_extra_member_button")
                                ) {
                                    Text(
                                        text = if (state.subscriptionStatus.canAddMoreExtraMembers) "+ Membro (+R$ 10)" else "Máximo 10",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Ações de Gestão & Teste
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Gestão da Assinatura & Suporte",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                onRestorePurchases { msg -> actionFeedback = msg }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("account_restore_purchases_button")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Restaurar", fontSize = 12.sp)
                        }

                        OutlinedButton(
                            onClick = {
                                onCancelSubscriptionTesting()
                                actionFeedback = "Assinatura redefinida para Plano Gratuito (Modo Sandbox)"
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("account_test_cancel_button")
                        ) {
                            Text("Resetar (Teste)", fontSize = 12.sp)
                        }
                    }

                    actionFeedback?.let { feedback ->
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = feedback,
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Modo Demonstração & Gestão de Dados
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "🧪 Ambiente e Dados",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleSmall
                        )

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (state.isDebugBuild) Color(0xFFF59E0B).copy(alpha = 0.15f)
                                   else Color(0xFF10B981).copy(alpha = 0.15f)
                        ) {
                            Text(
                                text = if (state.isDebugBuild) "🛠️ Debug (Testes)" else "🚀 Produção (Release)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (state.isDebugBuild) Color(0xFFD97706) else Color(0xFF059669),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    if (state.isDebugBuild) {
                        Text(
                            text = "• Em modo de desenvolvimento no AI Studio (Debug), dados de exemplo (Lucas, Sofia, Mariana, zonas e agenda) são gerados apenas para facilitar a demonstração visual das funcionalidades.\n• Na compilação de PRODUÇÃO (Release / Play Store), o carregamento de dados simulados é DESLIGADO AUTOMATICAMENTE: o app inicia 100% limpo, com apenas o seu perfil real pronto para convidar familiares.\n• Você também pode limpar os dados simulados agora mesmo com o botão abaixo para testar em branco.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 16.sp
                        )
                    } else {
                        Text(
                            text = "Você está na versão de Produção! O banco de dados opera exclusivamente com seus dados reais e membros convidados. Nenhum dado simulado é inserido.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 16.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showConfirmClearDemo = true },
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = Color(0xFFDC2626)
                            ),
                            border = BorderStroke(1.dp, Color(0xFFDC2626).copy(alpha = 0.5f)),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("account_clear_demo_button")
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Limpar Dados Simulados", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }

                        if (state.isDebugBuild) {
                            Button(
                                onClick = {
                                    onRestoreDemoData()
                                    actionFeedback = "Dados de demonstração restaurados com sucesso!"
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("account_restore_demo_button")
                            ) {
                                Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Restaurar Demo", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            if (showConfirmClearDemo) {
                AlertDialog(
                    onDismissRequest = { showConfirmClearDemo = false },
                    title = {
                        Text("Limpar Dados Simulados?", fontWeight = FontWeight.Bold)
                    },
                    text = {
                        Text("Isso removerá os membros simulados (Lucas, Sofia, Mariana), as zonas de teste e os compromissos da agenda de exemplo.\n\nSeu perfil de Administrador será mantido para que você possa cadastrar sua família real e novos compromissos.")
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                showConfirmClearDemo = false
                                onClearDemoData()
                                actionFeedback = "Dados simulados removidos. Aplicativo pronto para uso real!"
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                        ) {
                            Text("Sim, Limpar", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showConfirmClearDemo = false }) {
                            Text("Cancelar")
                        }
                    }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Family Circle Info Card
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Group,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Círculo Familiar: ${state.familyGroup.name}",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleSmall
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "Código de convite: ${state.familyGroup.inviteCode}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Text(
                        text = "Qualquer membro convidado conectado a este círculo usufrui automaticamente dos benefícios da sua assinatura Premium.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Conta Google / Logout Card
            val googleUser = Firebase.auth.currentUser
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Sessão Google Conectada",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall
                    )
                    if (!googleUser?.email.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = googleUser?.email ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("account_sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "Sair da conta Google",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Sair da Conta Google",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Footer note
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Security,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Google Play In-App Billing • Criptografia AES-256",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            }
        }
    }
}

@Composable
private fun PlanFeatureRow(
    label: String,
    value: String,
    status: String,
    isHighlight: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = if (isHighlight) Color(0xFFEF4444).copy(alpha = 0.15f)
            else MaterialTheme.colorScheme.surfaceVariant
        ) {
            Text(
                text = status,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (isHighlight) Color(0xFFDC2626) else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}
