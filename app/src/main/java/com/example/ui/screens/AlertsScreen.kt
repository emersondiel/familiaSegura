package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AlertEvent
import com.example.data.model.AlertSeverity
import com.example.data.model.AlertType
import com.example.ui.theme.DangerCrimson
import com.example.ui.theme.DangerRed
import com.example.ui.theme.PrimaryBlue
import com.example.viewmodel.FamilyUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AlertsScreen(
    state: FamilyUiState,
    onMarkAsRead: (String) -> Unit,
    onMarkAllAsRead: () -> Unit,
    onClearAlerts: () -> Unit,
    onOpenEmergencyHub: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedFilter by remember { mutableStateOf("TODOS") }

    val filteredAlerts = remember(state.alerts, selectedFilter) {
        when (selectedFilter) {
            "SOS" -> state.alerts.filter { it.type == AlertType.SOS }
            "ZONAS" -> state.alerts.filter { it.type == AlertType.GEOFENCE_ENTER || it.type == AlertType.GEOFENCE_EXIT }
            "AGENDA" -> state.alerts.filter { it.type == AlertType.CALENDAR_REMINDER }
            "BATERIA" -> state.alerts.filter { it.type == AlertType.LOW_BATTERY }
            else -> state.alerts
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(12.dp))

            // Central de Emergência, Telefones Úteis 1-Toque e SOS
            Surface(
                color = DangerCrimson.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, DangerCrimson.copy(alpha = 0.25f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenEmergencyHub() }
                    .testTag("emergency_hub_banner")
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = DangerCrimson,
                            shape = CircleShape,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Central de Emergência e SOS",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Polícia (190) • SAMU (192) • Bombeiros (193) • SOS 3x",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Surface(
                        color = DangerCrimson,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "Abrir",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Header with bulk actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Histórico de Alertas",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${state.alerts.count { !it.isRead }} alertas não lidos",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row {
                    IconButton(
                        onClick = onMarkAllAsRead,
                        modifier = Modifier.testTag("mark_all_read_button")
                    ) {
                        Icon(Icons.Default.DoneAll, contentDescription = "Marcar todos como lidos")
                    }
                    IconButton(
                        onClick = onClearAlerts,
                        modifier = Modifier.testTag("clear_alerts_button")
                    ) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = "Limpar histórico")
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Filter Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedFilter == "TODOS",
                    onClick = { selectedFilter = "TODOS" },
                    label = { Text("Todos (${state.alerts.size})") }
                )
                FilterChip(
                    selected = selectedFilter == "SOS",
                    onClick = { selectedFilter = "SOS" },
                    label = { Text("🚨 SOS") }
                )
                FilterChip(
                    selected = selectedFilter == "ZONAS",
                    onClick = { selectedFilter = "ZONAS" },
                    label = { Text("🛡️ Zonas") }
                )
                FilterChip(
                    selected = selectedFilter == "AGENDA",
                    onClick = { selectedFilter = "AGENDA" },
                    label = { Text("📅 Agenda") }
                )
                FilterChip(
                    selected = selectedFilter == "BATERIA",
                    onClick = { selectedFilter = "BATERIA" },
                    label = { Text("🔋 Bateria") }
                )
            }
        }

        if (filteredAlerts.isEmpty()) {
            item {
                OutlinedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 40.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Default.NotificationsNone,
                            contentDescription = null,
                            tint = Color.Gray,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Nenhum alerta registrado",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Todos os membros da família estão em segurança.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(filteredAlerts) { alert ->
                val cardColor = when (alert.severity) {
                    AlertSeverity.CRITICAL -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                    AlertSeverity.WARNING -> Color(0xFFFEF3C7).copy(alpha = 0.7f)
                    AlertSeverity.INFO -> MaterialTheme.colorScheme.surface
                }

                val iconBgColor = when (alert.type) {
                    AlertType.SOS -> DangerCrimson
                    AlertType.GEOFENCE_ENTER -> Color(0xFF10B981)
                    AlertType.GEOFENCE_EXIT -> Color(0xFFF59E0B)
                    AlertType.LOW_BATTERY -> Color(0xFFEF4444)
                    AlertType.CALENDAR_REMINDER -> Color(0xFF0284C7)
                    AlertType.OFFLINE -> Color(0xFF64748B)
                    AlertType.ADMIN_WARNING -> Color(0xFFD97706)
                    AlertType.SOUND_ALERT -> Color(0xFFDC2626)
                    AlertType.TEMPORARY_SHARE -> Color(0xFF059669)
                }

                val alertIcon = when (alert.type) {
                    AlertType.SOS -> Icons.Default.Warning
                    AlertType.GEOFENCE_ENTER -> Icons.Default.Login
                    AlertType.GEOFENCE_EXIT -> Icons.Default.Logout
                    AlertType.LOW_BATTERY -> Icons.Default.BatteryAlert
                    AlertType.CALENDAR_REMINDER -> Icons.Default.CalendarToday
                    AlertType.OFFLINE -> Icons.Default.WifiOff
                    AlertType.ADMIN_WARNING -> Icons.Default.Campaign
                    AlertType.SOUND_ALERT -> Icons.Default.NotificationsActive
                    AlertType.TEMPORARY_SHARE -> Icons.Default.Sensors
                }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onMarkAsRead(alert.id) }
                        .testTag("alert_item_${alert.id}"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = cardColor),
                    elevation = CardDefaults.cardElevation(defaultElevation = if (alert.isRead) 1.dp else 3.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .background(iconBgColor, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                alertIcon,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = alert.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = if (alert.isRead) FontWeight.SemiBold else FontWeight.Bold,
                                    color = if (alert.type == AlertType.SOS) DangerCrimson else MaterialTheme.colorScheme.onSurface
                                )

                                if (!alert.isRead) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .background(PrimaryBlue, CircleShape)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = alert.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Spacer(modifier = Modifier.height(6.dp))
                            val formattedTime = SimpleDateFormat("dd/MM • HH:mm:ss", Locale.getDefault())
                                .format(Date(alert.timestamp))
                            Text(
                                text = "$formattedTime • ${alert.memberName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                            )
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
