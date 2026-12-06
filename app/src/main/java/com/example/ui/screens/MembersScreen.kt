package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.FamilyMember
import com.example.ui.theme.DangerCrimson
import com.example.ui.theme.DangerRed
import com.example.ui.theme.PrimaryBlue
import com.example.viewmodel.FamilyUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun MembersScreen(
    state: FamilyUiState,
    onOpenAddMember: () -> Unit,
    onOpenMemberDetails: (FamilyMember) -> Unit = {},
    onToggleGhostMode: (String, Boolean) -> Unit,
    onToggleGhostModeWithDuration: (String, Boolean, Int) -> Unit = { id, enabled, hours -> onToggleGhostMode(id, enabled) },
    onDisableGhostModeByAdmin: (String) -> Unit = {},
    onSendWarning: (String, String) -> Unit = { _, _ -> },
    onSendSoundAlert: (String) -> Unit = {},
    onSetMemberAdminRole: (String, Boolean) -> Unit = { _, _ -> },
    onRemoveMember: (String) -> Unit,
    onSelectMemberOnMap: (String) -> Unit,
    onAcceptInviteTest: (String) -> Unit = {},
    onAddExtraMember: () -> Unit = {},
    onOpenQrScanner: () -> Unit = {},
    onOpenJoinCodeDialog: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current

    val activeMembers = state.members.filter { it.status == "ACTIVE" }
    val pendingMembers = state.members.filter { it.status == "PENDING_INVITE" }

    var warningDialogMember by remember { mutableStateOf<FamilyMember?>(null) }
    var warningMessageText by remember { mutableStateOf("🚨 Onde você está? Me responda urgente!") }
    var ghostDurationMember by remember { mutableStateOf<FamilyMember?>(null) }
    var selectedDurationHours by remember { mutableStateOf(6) }
    var soundAlertDialogMember by remember { mutableStateOf<FamilyMember?>(null) }
    var adminRoleDialogMember by remember { mutableStateOf<Pair<FamilyMember, Boolean>?>(null) }

    // Diálogo de Atribuição e Revogação de Administrador (com proteção inviolável para Pai e Mãe)
    val currentAdminTarget = adminRoleDialogMember
    if (currentAdminTarget != null) {
        val targetMember = currentAdminTarget.first
        val makeAdmin = currentAdminTarget.second

        if (!makeAdmin && targetMember.isProtectedParent) {
            AlertDialog(
                onDismissRequest = { adminRoleDialogMember = null },
                icon = { Text("👑🛡️", fontSize = 36.sp) },
                title = {
                    Text(
                        text = "Administrador Protegido",
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFD97706)
                    )
                },
                text = {
                    Column {
                        Text(
                            text = "${targetMember.name} possui papel de Pai/Mãe na família e seus privilégios de administrador NÃO podem ser revogados.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFFFEF3C7)
                        ) {
                            Text(
                                text = "🔒 Regra de Tutela Parental: Pai e Mãe mantêm acesso administrativo perpétuo para gerenciar a segurança e proteção das crianças.",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF92400E),
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { adminRoleDialogMember = null },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7))
                    ) {
                        Text("Entendido", fontWeight = FontWeight.Bold)
                    }
                }
            )
        } else if (makeAdmin) {
            AlertDialog(
                onDismissRequest = { adminRoleDialogMember = null },
                icon = { Text("👑", fontSize = 36.sp) },
                title = {
                    Text(
                        text = "Tornar ${targetMember.name} Administrador?",
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Column {
                        Text(
                            text = "Ao atribuir o papel de Administrador, ${targetMember.name} receberá os mesmos privilégios administrativos do grupo:",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFFF0FDF4)
                        ) {
                            Text(
                                text = "✓ Desativar Modo Fantasma de outros membros\n✓ Disparar avisos sonoros e mensagens na tela\n✓ Gerenciar zonas seguras e convites",
                                fontSize = 11.sp,
                                color = Color(0xFF166534),
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val id = targetMember.id
                            adminRoleDialogMember = null
                            onSetMemberAdminRole(id, true)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706))
                    ) {
                        Text("Confirmar ADM", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { adminRoleDialogMember = null }) {
                        Text("Cancelar")
                    }
                }
            )
        } else {
            AlertDialog(
                onDismissRequest = { adminRoleDialogMember = null },
                icon = { Text("👑❌", fontSize = 36.sp) },
                title = {
                    Text(
                        text = "Revogar Administrador?",
                        fontWeight = FontWeight.Bold,
                        color = DangerRed
                    )
                },
                text = {
                    Text(
                        text = "Tem certeza de que deseja revogar o cargo de Administrador de ${targetMember.name}? O usuário voltará a ser membro comum sem poderes de gerenciamento.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val id = targetMember.id
                            adminRoleDialogMember = null
                            onSetMemberAdminRole(id, false)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                    ) {
                        Text("Revogar ADM", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { adminRoleDialogMember = null }) {
                        Text("Cancelar")
                    }
                }
            )
        }
    }

    // Diálogo de Confirmação de Alerta Sonoro (Toca mesmo no modo silencioso)
    val currentSoundTarget = soundAlertDialogMember
    if (currentSoundTarget != null) {
        AlertDialog(
            onDismissRequest = { soundAlertDialogMember = null },
            icon = { Text("🔊", fontSize = 36.sp) },
            title = {
                Text(
                    text = "Disparar Alerta Sonoro?",
                    fontWeight = FontWeight.Bold,
                    color = DangerRed
                )
            },
            text = {
                Column {
                    Text(
                        text = "O alarme sonoro tocará no volume MÁXIMO no aparelho de ${currentSoundTarget.name}, mesmo que o celular esteja no modo silencioso, vibração ou Não Perturbe.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = DangerRed.copy(alpha = 0.1f)
                    ) {
                        Text(
                            text = "⚡ Prioridade Crítica: utiliza o canal de áudio de alarme do sistema (USAGE_ALARM) para garantir que seja audível em emergências.",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = DangerRed,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val memberId = currentSoundTarget.id
                        soundAlertDialogMember = null
                        onSendSoundAlert(memberId)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                ) {
                    Text("TOCAR NO SILENCIOSO AGORA", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { soundAlertDialogMember = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    // Diálogo de Seleção de Duração do Modo Fantasma (Máx. 6h)
    val currentGhostTarget = ghostDurationMember
    if (currentGhostTarget != null) {
        AlertDialog(
            onDismissRequest = { ghostDurationMember = null },
            icon = { Text("👻", fontSize = 32.sp) },
            title = {
                Text(
                    text = "Modo Fantasma para ${currentGhostTarget.name} (Máx. 6h)",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                Column {
                    Text(
                        text = "O Modo Fantasma oculta a localização em tempo real por no máximo 6 horas. Após o período, ela volta a ser exibida automaticamente para toda a família.\n\nO Administrador pode desabilitar esse modo a qualquer momento.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Selecione o tempo de duração:",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelMedium
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(1, 2, 4, 6).forEach { hours ->
                            val isSelected = selectedDurationHours == hours
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedDurationHours = hours },
                                label = { Text("${hours}h${if (hours == 6) " (Máx)" else ""}", fontSize = 11.sp) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val memberId = currentGhostTarget.id
                        ghostDurationMember = null
                        onToggleGhostModeWithDuration(memberId, true, selectedDurationHours)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                ) {
                    Text("ATIVAR POR ${selectedDurationHours}H", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { ghostDurationMember = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    // Diálogo para Mandar Aviso do Administrador
    val currentWarningTarget = warningDialogMember
    if (currentWarningTarget != null) {
        AlertDialog(
            onDismissRequest = { warningDialogMember = null },
            icon = { Text("📢", fontSize = 32.sp) },
            title = {
                Text(
                    text = "Mandar Aviso para ${currentWarningTarget.name}",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                Column {
                    Text(
                        text = "Envie uma mensagem prioritária com alerta na tela:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    listOf(
                        "🚨 Onde você está? Me responda agora!",
                        "🏠 Venha para casa imediatamente!",
                        "🔋 Sua bateria está muito baixa, carregue o celular!",
                        "🚗 Dirija com calma e reduza a velocidade!"
                    ).forEach { preset ->
                        Surface(
                            onClick = { warningMessageText = preset },
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                        ) {
                            Text(
                                text = preset,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = warningMessageText,
                        onValueChange = { warningMessageText = it },
                        label = { Text("Mensagem") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val memberId = currentWarningTarget.id
                        warningDialogMember = null
                        onSendWarning(memberId, warningMessageText)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                ) {
                    Text("ENVIAR AVISO", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { warningDialogMember = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(8.dp))
            // Family Group Header Card (Clean & Modern)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = state.familyGroup.name,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "${activeMembers.size} membros no grupo",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                        }

                        Button(
                            onClick = onOpenAddMember,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("add_member_header_button")
                        ) {
                            Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Convidar", fontSize = 12.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Invite Code Banner
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "CÓDIGO DE CONVITE:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = state.familyGroup.inviteCode,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 2.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        clipboardManager.setText(AnnotatedString(state.familyGroup.inviteCode))
                                        Toast.makeText(context, "Código copiado: ${state.familyGroup.inviteCode}", Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier.testTag("copy_invite_code_button")
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "Copiar Código")
                                }

                                IconButton(
                                    onClick = onOpenAddMember,
                                    modifier = Modifier.testTag("view_qr_code_button")
                                ) {
                                    Icon(Icons.Default.QrCode, contentDescription = "Ver QR Code", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }
        }

        // PROMINENT FAMILY LINKING CARD (QR CODE & CÓDIGO)
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("family_linking_card"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Link, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Vincular a Outro Celular / Família",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Conecte os celulares de pais e filhos para ficarem no mesmo mapa.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onOpenQrScanner,
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("scan_qr_code_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Ler QR Code", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = onOpenJoinCodeDialog,
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("enter_join_code_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Keyboard, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Digitar Código", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // SECTION: ACTIVE MEMBERS
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Membros Ativos (${activeMembers.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        items(activeMembers) { member ->
            val avatarColor = try {
                Color(android.graphics.Color.parseColor(member.avatarColorHex))
            } catch (e: Exception) {
                PrimaryBlue
            }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenMemberDetails(member) }
                    .testTag("member_card_${member.id}"),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Avatar com indicador online
                        Box(contentAlignment = Alignment.BottomEnd) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .background(avatarColor, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = member.avatarInitials,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .background(if (member.isOnline) Color(0xFF10B981) else Color.Gray, CircleShape)
                                    .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                            )
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        // Nome, Papel e Localização
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = member.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (member.id == state.currentUserId) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "(Você)",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                } else if (member.isAdmin) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "👑 ADM",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFD97706)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(2.dp))

                            // Localização resumida elegante
                            val locationText = if (member.isGhostMode) {
                                "👻 Modo Fantasma ativo"
                            } else if (member.latitude != 0.0 || member.longitude != 0.0) {
                                member.currentZoneName?.let { "🛡️ $it" } ?: "📍 Em trânsito (${member.speedKmh.roundToInt()} km/h)"
                            } else {
                                "🛰️ Aguardando GPS..."
                            }

                            val timeStr = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(member.lastSeenTimestamp))
                            Text(
                                text = "$locationText • $timeStr",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (member.isGhostMode) Color(0xFF8B5CF6) else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        // Nível de Bateria
                        val batteryColor = if (member.batteryPercent <= 20) DangerRed else Color(0xFF10B981)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                if (member.isCharging) Icons.Default.BatteryChargingFull
                                else if (member.batteryPercent <= 20) Icons.Default.BatteryAlert
                                else Icons.Default.BatteryFull,
                                contentDescription = null,
                                tint = batteryColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "${member.batteryPercent}%",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = batteryColor
                            )
                        }
                    }

                    // Botão discreto para desativar Modo Fantasma se for ADM
                    if (state.isCurrentUserAdmin && member.isGhostMode && member.id != state.currentUserId) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = { onDisableGhostModeByAdmin(member.id) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(32.dp)
                                .testTag("disable_ghost_admin_${member.id}")
                        ) {
                            Text(
                                text = "Desativar Modo Fantasma (ADM)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Linha limpa de ações principais: Ver no Mapa e Opções/Detalhes
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onSelectMemberOnMap(member.id) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .testTag("view_on_map_${member.id}"),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                        ) {
                            Icon(Icons.Default.Place, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Ver no Mapa", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = { onOpenMemberDetails(member) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .testTag("member_details_btn_${member.id}"),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                        ) {
                            Text("Opções & Alertas", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // SECTION: PENDING INVITATIONS (GMAIL / QR)
        if (pendingMembers.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.HourglassTop,
                        contentDescription = null,
                        tint = Color(0xFFD97706),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Convites Pendentes (${pendingMembers.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFB45309)
                    )
                }
            }

            items(pendingMembers) { pending ->
                OutlinedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pending_card_${pending.id}"),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.6f)),
                    colors = CardDefaults.outlinedCardColors(
                        containerColor = Color(0xFFFEF3C7).copy(alpha = 0.35f)
                    )
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xFFF59E0B).copy(alpha = 0.2f),
                                    modifier = Modifier.size(42.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = pending.avatarInitials,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFFB45309),
                                            fontSize = 15.sp
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = pending.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${pending.relationship} • ${pending.email ?: "Sem e-mail"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color(0xFFF59E0B).copy(alpha = 0.2f)
                            ) {
                                Text(
                                    text = "Aguardando",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFB45309),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Resend Gmail
                            pending.email?.let { email ->
                                OutlinedButton(
                                    onClick = {
                                        val inviteSubject = "Convite Família Segura"
                                        val inviteBody = "Olá ${pending.name}, entre no grupo da nossa família com o código: ${state.familyGroup.inviteCode}"
                                        val emailIntent = Intent(Intent.ACTION_SENDTO).apply {
                                            data = Uri.parse("mailto:$email")
                                            putExtra(Intent.EXTRA_SUBJECT, inviteSubject)
                                            putExtra(Intent.EXTRA_TEXT, inviteBody)
                                        }
                                        try {
                                            context.startActivity(emailIntent)
                                        } catch (e: Exception) {
                                            Toast.makeText(context, "Cliente de e-mail não disponível", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.testTag("resend_gmail_${pending.id}")
                                ) {
                                    Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Reenviar Gmail", fontSize = 11.sp)
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                            }

                            // Connect Device Test (simulates acceptance)
                            Button(
                                onClick = { onAcceptInviteTest(pending.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.testTag("simulate_accept_${pending.id}")
                            ) {
                                Icon(Icons.Default.Smartphone, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Conectar (Teste)", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }

                            Spacer(modifier = Modifier.width(4.dp))

                            IconButton(
                                onClick = { onRemoveMember(pending.id) },
                                modifier = Modifier.testTag("cancel_invite_${pending.id}")
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Cancelar Convite", tint = DangerCrimson)
                            }
                        }
                    }
                }
            }
        }

        // Empty state when only current user is in the group
        if (activeMembers.size <= 1 && pendingMembers.isEmpty()) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Default.PersonAdd,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Nenhum familiar conectado ainda",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Envie convites por e-mail @gmail ou mostre seu QR Code para que seus filhos, cônjuge ou pais apareçam no mapa em tempo real!",
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = onOpenAddMember,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("empty_state_invite_button")
                        ) {
                            Text("Convidar Meu Primeiro Familiar")
                        }
                    }
                }
            }
        }

        item {
            // Privacy and Permissions Notice
            OutlinedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        Icons.Default.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Privacidade Familiar e Permissões",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Cada membro pode ativar o 'Modo Fantasma' a qualquer momento para pausar o rastreamento em tempo real. Os dados de localização são criptografados e acessíveis exclusivamente pelos membros autenticados deste círculo familiar.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
