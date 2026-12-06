package com.example.ui.components

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.FamilyGroup
import com.example.util.QrCodeGenerator
import androidx.compose.material3.ExperimentalMaterial3Api

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun FamilyInviteDialog(
    isOpen: Boolean,
    familyGroup: FamilyGroup,
    onInviteEmail: (name: String, email: String, relationship: String, role: String) -> Unit,
    onJoinWithCode: (code: String) -> Unit,
    onOpenQrScanner: () -> Unit = {},
    onDismiss: () -> Unit
) {
    if (!isOpen) return

    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    var selectedTab by remember { mutableIntStateOf(0) }

    // Tab 0: Email state
    var memberName by remember { mutableStateOf("") }
    var memberEmail by remember { mutableStateOf("") }
    var selectedRelationship by remember { mutableStateOf("Filho(a)") }
    var selectedRole by remember { mutableStateOf("Membro") }

    // Tab 2: Join state
    var inputJoinCode by remember { mutableStateOf("") }

    val relationships = listOf("Filho(a)", "Cônjuge", "Mãe/Pai", "Irmão(ã)", "Avô(ó)", "Outro")

    val isEmailValid = memberEmail.isNotBlank() && android.util.Patterns.EMAIL_ADDRESS.matcher(memberEmail.trim()).matches()
    val isGmail = memberEmail.trim().endsWith("@gmail.com", ignoreCase = true)

    val qrContent = "famtrack://join?group=${Uri.encode(familyGroup.name)}&code=${familyGroup.inviteCode}"
    val qrImageBitmap = remember(qrContent) {
        QrCodeGenerator.generateQrBitmap(qrContent, size = 480)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .clip(RoundedCornerShape(28.dp))
                .testTag("family_invite_dialog"),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.GroupAdd,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Conectar Família",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = familyGroup.name,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_invite_dialog")) {
                        Icon(Icons.Default.Close, contentDescription = "Fechar")
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Tabs: Gmail | QR Code | Entrar com Código
                SecondaryTabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.clip(RoundedCornerShape(12.dp))
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Convite Gmail", fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                        icon = { Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("tab_invite_email")
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("QR Code", fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                        icon = { Icon(Icons.Default.QrCode, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("tab_invite_qr")
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = { Text("Entrar", fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                        icon = { Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("tab_invite_join")
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                when (selectedTab) {
                    // TAB 0: CONVITE POR GMAIL
                    0 -> {
                        Text(
                            text = "Envie um convite direto para a conta Google / Gmail do seu familiar para sincronizar localização real.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        OutlinedTextField(
                            value = memberName,
                            onValueChange = { memberName = it },
                            label = { Text("Nome do familiar (ex: Lucas Silva)") },
                            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("invite_name_input"),
                            shape = RoundedCornerShape(12.dp),
                            singleLine = true
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedTextField(
                            value = memberEmail,
                            onValueChange = { memberEmail = it },
                            label = { Text("E-mail @gmail.com") },
                            placeholder = { Text("exemplo@gmail.com") },
                            leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("invite_email_input"),
                            shape = RoundedCornerShape(12.dp),
                            singleLine = true,
                            supportingText = {
                                if (memberEmail.isNotBlank()) {
                                    if (isGmail) {
                                        Text("✓ Conta Gmail compatível com Google Play Services", color = Color(0xFF059669))
                                    } else if (isEmailValid) {
                                        Text("E-mail válido. Recomendamos @gmail.com no Android", color = MaterialTheme.colorScheme.primary)
                                    } else {
                                        Text("Digite um e-mail válido (ex: nome@gmail.com)", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "Grau de Parentesco:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            relationships.forEach { rel ->
                                FilterChip(
                                    selected = selectedRelationship == rel,
                                    onClick = { selectedRelationship = rel },
                                    label = { Text(rel, fontSize = 12.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Button(
                            onClick = {
                                if (memberName.isNotBlank() && isEmailValid) {
                                    val trimmedEmail = memberEmail.trim()
                                    onInviteEmail(memberName.trim(), trimmedEmail, selectedRelationship, selectedRole)

                                    // Open Gmail Intent
                                    val inviteSubject = "Convite para Grupo Familiar - Família Segura"
                                    val inviteBody = """
Olá ${memberName.trim()},

Você foi convidado(a) para se conectar ao grupo familiar '${familyGroup.name}' no aplicativo Família Segura.

Com ele podemos ver nossa localização em tempo real no mapa, receber notificações de segurança e emitir alertas de emergência SOS instantâneos.

🔑 SEU CÓDIGO DE CONVITE: ${familyGroup.inviteCode}

Para entrar:
1. Abra o app Família Segura no seu celular.
2. Na aba Membros, toque em 'Entrar com Código' e digite: ${familyGroup.inviteCode}

Atenciosamente,
Sua Família
                                    """.trimIndent()

                                    val emailIntent = Intent(Intent.ACTION_SENDTO).apply {
                                        data = Uri.parse("mailto:$trimmedEmail")
                                        putExtra(Intent.EXTRA_SUBJECT, inviteSubject)
                                        putExtra(Intent.EXTRA_TEXT, inviteBody)
                                    }

                                    try {
                                        context.startActivity(Intent.createChooser(emailIntent, "Enviar convite via Gmail"))
                                    } catch (e: Exception) {
                                        Toast.makeText(context, "Convite registrado no app!", Toast.LENGTH_SHORT).show()
                                    }

                                    onDismiss()
                                }
                            },
                            enabled = memberName.isNotBlank() && isEmailValid,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("send_gmail_invite_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7))
                        ) {
                            Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Enviar Convite via Gmail", fontWeight = FontWeight.Bold)
                        }
                    }

                    // TAB 1: QR CODE & CÓDIGO
                    1 -> {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Aproxime a câmera do outro aparelho ou digite o código de acesso.",
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Spacer(modifier = Modifier.height(16.dp))

                            // QR Code Card
                            Card(
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                border = BorderStroke(2.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .size(240.dp)
                                    .padding(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxWidth().height(224.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (qrImageBitmap != null) {
                                        Image(
                                            bitmap = qrImageBitmap,
                                            contentDescription = "QR Code de Convite",
                                            modifier = Modifier.size(210.dp)
                                        )
                                    } else {
                                        Text("Gerando QR Code...", color = Color.Gray, fontSize = 12.sp)
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            // Invite Code Box
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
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
                                            text = familyGroup.inviteCode,
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = 3.sp,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }

                                    Button(
                                        onClick = {
                                            clipboardManager.setText(AnnotatedString(familyGroup.inviteCode))
                                            Toast.makeText(context, "Código copiado: ${familyGroup.inviteCode}", Toast.LENGTH_SHORT).show()
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.testTag("copy_invite_code_button")
                                    ) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Copiar", fontSize = 12.sp)
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            OutlinedButton(
                                onClick = {
                                    val shareText = """
Faça parte do meu grupo familiar '${familyGroup.name}' no app Família Segura!

🔑 Código do Grupo: ${familyGroup.inviteCode}

Baixe o aplicativo e insira o código para vermos nossa localização em tempo real e recebermos alertas de emergência.
                                    """.trimIndent()
                                    val sendIntent = Intent().apply {
                                        action = Intent.ACTION_SEND
                                        putExtra(Intent.EXTRA_TEXT, shareText)
                                        type = "text/plain"
                                    }
                                    context.startActivity(Intent.createChooser(sendIntent, "Compartilhar Convite da Família"))
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("share_invite_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Compartilhar Convite via WhatsApp/Outros")
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            FilledTonalButton(
                                onClick = {
                                    onDismiss()
                                    onOpenQrScanner()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("scan_other_device_qr_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Ler QR Code do Familiar com a Câmera")
                            }
                        }
                    }

                    // TAB 2: ENTRAR EM UM GRUPO FAMILIAR
                    2 -> {
                        Text(
                            text = "Já recebeu um convite de outro familiar? Insira o código de 6 a 8 dígitos do grupo para se conectar a ele.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        OutlinedTextField(
                            value = inputJoinCode,
                            onValueChange = { inputJoinCode = it.uppercase() },
                            label = { Text("Código de Convite (ex: FAM-7892)") },
                            placeholder = { Text("FAM-XXXX") },
                            leadingIcon = { Icon(Icons.Default.QrCode, contentDescription = null) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("join_code_input"),
                            shape = RoundedCornerShape(12.dp),
                            singleLine = true
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        Button(
                            onClick = {
                                if (inputJoinCode.trim().length >= 4) {
                                    onJoinWithCode(inputJoinCode.trim())
                                    Toast.makeText(context, "Conectado ao grupo familiar com sucesso!", Toast.LENGTH_SHORT).show()
                                    onDismiss()
                                }
                            },
                            enabled = inputJoinCode.trim().length >= 4,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("confirm_join_group_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Entrar no Grupo Familiar", fontWeight = FontWeight.Bold)
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedButton(
                            onClick = {
                                onDismiss()
                                onOpenQrScanner()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("open_qr_scanner_from_tab"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.QrCode, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Escanear QR Code com a Câmera", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
