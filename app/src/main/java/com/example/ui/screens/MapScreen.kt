package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.PinDrop
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import com.example.ui.components.TemporaryShareMapBanner
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.BatteryOptimizationMode
import com.example.data.model.FamilyMember
import com.example.ui.components.GoogleMap
import com.example.ui.components.InteractiveFamilyMap
import com.example.ui.theme.DangerCrimson
import com.example.ui.theme.PrimaryBlue
import com.example.viewmodel.FamilyUiState
import kotlin.math.roundToInt

@Composable
fun MapScreen(
    state: FamilyUiState,
    onSelectMember: (String?) -> Unit,
    onTriggerSos: () -> Unit,
    onToggleSimulation: () -> Unit,
    onSetBatteryMode: (BatteryOptimizationMode) -> Unit,
    onOpenAddZone: () -> Unit,
    onOpenMemberDetails: (FamilyMember) -> Unit,
    onNavigateToAlerts: () -> Unit,
    modifier: Modifier = Modifier,
    onRequestRealGps: () -> Unit = {},
    onSwitchToDemo: () -> Unit = {},
    onRequestLocationUpdate: () -> Unit = {},
    onOpenPaywall: () -> Unit = {},
    isLocationPermissionGranted: Boolean = false,
    shouldShowPermissionRationale: Boolean = false,
    onOpenAppSettings: () -> Unit = {},
    onToggleForegroundTracking: () -> Unit = {},
    onSetCustomLocation: (cityName: String, lat: Double, lng: Double) -> Unit = { _, _, _ -> },
    onResetDeviceGps: () -> Unit = {},
    onOpenTemporaryShare: () -> Unit = {},
    onStopTemporaryShare: () -> Unit = {},
    onExtendTemporaryShare: (minutes: Int) -> Unit = {}
) {
    val isGoogleMapsKeyValid = remember { hasValidGoogleMapsApiKey() }
    var batteryMenuExpanded by remember { mutableStateOf(false) }
    var useGoogleMapsSdk by remember { mutableStateOf(isGoogleMapsKeyValid) }
    var hasBypassedPermission by remember { mutableStateOf(false) }
    var showCityLocationDialog by remember { mutableStateOf(false) }

    // Launcher nativo de permissão para solicitar ACCESS_FINE_LOCATION e ACCESS_COARSE_LOCATION
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarseGranted = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (fineGranted || coarseGranted) {
            onRequestRealGps()
        }
    }

    if (!isLocationPermissionGranted && !hasBypassedPermission) {
        FineLocationPermissionPrompt(
            shouldShowRationale = shouldShowPermissionRationale,
            onRequestPermission = {
                locationPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
                onRequestRealGps()
            },
            onOpenAppSettings = onOpenAppSettings,
            onContinueSimulation = {
                hasBypassedPermission = true
                onSwitchToDemo()
            },
            modifier = modifier.fillMaxSize()
        )
    } else {
        Box(modifier = modifier.fillMaxSize()) {
        // 1. Central Map Canvas (Google Maps SDK quando chave válida está configurada, ou OpenStreetMap)
        if (useGoogleMapsSdk && isGoogleMapsKeyValid) {
            GoogleMap(
                userLocation = state.realUserLocation,
                members = state.members,
                safeZones = state.safeZones,
                selectedMemberId = state.selectedMemberId,
                breadcrumbs = state.selectedBreadcrumbs,
                onSelectMember = onSelectMember,
                isRealGpsActive = !state.isSimulationActive && state.isGpsActive,
                gpsAccuracy = state.userGpsAccuracy,
                userSpeedKmh = state.userSpeedKmh,
                onCenterRequested = onRequestRealGps,
                temporaryShareSession = state.temporaryShareSession,
                currentUserId = state.currentUserId,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            InteractiveFamilyMap(
                members = state.members,
                safeZones = state.safeZones,
                selectedMemberId = state.selectedMemberId,
                breadcrumbs = state.selectedBreadcrumbs,
                onSelectMember = onSelectMember,
                userLocation = state.realUserLocation,
                isRealGpsActive = !state.isSimulationActive && state.isGpsActive,
                gpsAccuracy = state.userGpsAccuracy,
                userSpeedKmh = state.userSpeedKmh,
                firestoreSyncState = state.firestoreSyncState,
                onCenterRequested = onRequestRealGps,
                temporaryShareSession = state.temporaryShareSession,
                currentUserId = state.currentUserId,
                modifier = Modifier.fillMaxSize()
            )
        }

        // 2. Sleek Floating Top Header & Telemetry Pill
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Banner Flutuante de Compartilhamento Temporário Ao Vivo (Quando ativo)
            TemporaryShareMapBanner(
                session = state.temporaryShareSession,
                onExtendShare = onExtendTemporaryShare,
                onStopShare = onStopTemporaryShare,
                onOpenDetails = onOpenTemporaryShare
            )
            // Floating Top Header Pill
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                shadowElevation = 5.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.Shield,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = state.familyGroup.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .background(Color(0xFF10B981), CircleShape)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "${state.members.count { it.status == "ACTIVE" }} online • ${state.familyGroup.inviteCode}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // Botão de Compartilhamento Temporário Ao Vivo
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (state.temporaryShareSession.isActive) Color(0xFF10B981).copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, if (state.temporaryShareSession.isActive) Color(0xFF10B981) else Color.Transparent),
                            modifier = Modifier
                                .clickable { onOpenTemporaryShare() }
                                .testTag("top_live_share_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Sensors,
                                    contentDescription = "Compartilhar Ao Vivo",
                                    tint = if (state.temporaryShareSession.isActive) Color(0xFF059669) else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = if (state.temporaryShareSession.isActive) "Ao Vivo" else "Partilhar",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (state.temporaryShareSession.isActive) Color(0xFF047857) else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Alternar entre Google Maps SDK e OpenStreetMap (exibido somente se MAPS_API_KEY válida estiver configurada)
                        if (isGoogleMapsKeyValid) {
                            Spacer(modifier = Modifier.width(4.dp))

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (useGoogleMapsSdk) Color(0xFF4285F4).copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, if (useGoogleMapsSdk) Color(0xFF4285F4) else Color.Transparent),
                                modifier = Modifier
                                    .clickable { useGoogleMapsSdk = !useGoogleMapsSdk }
                                    .testTag("toggle_map_sdk_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .background(if (useGoogleMapsSdk) Color(0xFF4285F4) else Color(0xFF10B981), CircleShape)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (useGoogleMapsSdk) "Google" else "OSM",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (useGoogleMapsSdk) Color(0xFF1A73E8) else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(4.dp))

                        // Battery Mode Selector Button
                        Box {
                            IconButton(
                                onClick = { batteryMenuExpanded = true },
                                modifier = Modifier.size(36.dp).testTag("battery_mode_button")
                            ) {
                                Icon(
                                    Icons.Default.Bolt,
                                    contentDescription = "Modo de Bateria",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = batteryMenuExpanded,
                                onDismissRequest = { batteryMenuExpanded = false }
                            ) {
                                BatteryOptimizationMode.values().forEach { mode ->
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(mode.label, fontWeight = FontWeight.Bold)
                                                Text(mode.description, style = MaterialTheme.typography.labelSmall)
                                            }
                                        },
                                        onClick = {
                                            onSetBatteryMode(mode)
                                            batteryMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        // Simulation Play/Pause Button
                        IconButton(
                            onClick = onToggleSimulation,
                            modifier = Modifier.size(36.dp).testTag("toggle_simulation_button")
                        ) {
                            Icon(
                                if (state.isSimulationActive) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = "Simulação",
                                tint = if (state.isSimulationActive) Color(0xFF10B981) else Color.Gray,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        // Alerts Notification Bell
                        val unreadCount = state.alerts.count { !it.isRead }
                        IconButton(
                            onClick = onNavigateToAlerts,
                            modifier = Modifier.size(36.dp).testTag("map_alerts_bell")
                        ) {
                            BadgedBox(
                                badge = {
                                    if (unreadCount > 0) {
                                        Badge { Text(unreadCount.toString()) }
                                    }
                                }
                            ) {
                                Icon(
                                    Icons.Default.Notifications,
                                    contentDescription = "Alertas",
                                    tint = if (unreadCount > 0) DangerCrimson else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Compact Floating Live GPS & Plan Quota Pill
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                shadowElevation = 3.dp,
                border = BorderStroke(
                    1.dp,
                    if (state.subscriptionStatus.isOnline) Color(0xFF10B981)
                    else if (state.subscriptionStatus.hasReachedDailyQuota) Color(0xFFEF4444)
                    else Color(0xFF0284C7)
                ),
                modifier = Modifier.align(Alignment.Start)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(Color(0xFF10B981), CircleShape)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    if (state.subscriptionStatus.isPremium) {
                        Text(
                            text = "🟢 Proteção Ativa 24/7",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF047857)
                        )
                    } else {
                        Text(
                            text = "✨ Demo Gratuita (7 dias) • GPS Ilimitado",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0284C7)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    TextButton(
                        onClick = { onRequestLocationUpdate() },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                        modifier = Modifier.height(26.dp).testTag("sync_live_gps_button")
                    ) {
                        Text(
                            text = "Atualizar GPS",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0284C7)
                        )
                    }

                    if (!isLocationPermissionGranted) {
                        TextButton(
                            onClick = onRequestRealGps,
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                            modifier = Modifier.height(26.dp)
                        ) {
                            Text("Ativar", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0284C7))
                        }
                    } else if (state.isSimulationActive) {
                        TextButton(
                            onClick = onRequestRealGps,
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                            modifier = Modifier.height(26.dp)
                        ) {
                            Text("Usar Real", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF10B981))
                        }
                    } else {
                        TextButton(
                            onClick = onRequestRealGps,
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                            modifier = Modifier.height(26.dp).testTag("center_gps_button")
                        ) {
                            Text("Centralizar", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0284C7))
                        }
                        TextButton(
                            onClick = onToggleForegroundTracking,
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                            modifier = Modifier.height(26.dp).testTag("toggle_foreground_service_button")
                        ) {
                            Text(
                                text = if (state.isForegroundTrackingActive) "2ºP On" else "2ºP Off",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (state.isForegroundTrackingActive) Color(0xFF10B981) else Color(0xFFD97706)
                            )
                        }

                        TextButton(
                            onClick = { showCityLocationDialog = true },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                            modifier = Modifier.height(26.dp).testTag("select_brazil_city_button")
                        ) {
                            Text("📍 Brasil", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF047857))
                        }
                    }
                }
            }
        }

        // Diálogo para simulação de cidades brasileiras (útil durante testes no emulador em nuvem)
        if (showCityLocationDialog) {
            val brazilianCities = listOf(
                Triple("São Paulo, SP", -23.5505, -46.6333),
                Triple("Rio de Janeiro, RJ", -22.9068, -43.1729),
                Triple("Brasília, DF", -15.7975, -47.8919),
                Triple("Belo Horizonte, MG", -19.9167, -43.9345),
                Triple("Curitiba, PR", -25.4284, -49.2733),
                Triple("Porto Alegre, RS", -30.0346, -51.2177),
                Triple("Salvador, BA", -12.9777, -38.5016),
                Triple("Florianópolis, SC", -27.5954, -48.5480),
                Triple("Fortaleza, CE", -3.7172, -38.5433),
                Triple("Recife, PE", -8.0476, -34.8770),
                Triple("Goiânia, GO", -16.6869, -49.2648),
                Triple("Manaus, AM", -3.1190, -60.0217)
            )

            AlertDialog(
                onDismissRequest = { showCityLocationDialog = false },
                icon = {
                    Text(text = "🇧🇷", fontSize = 32.sp)
                },
                title = {
                    Text(
                        text = "Simular Localização (Brasil)",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )
                },
                text = {
                    Column {
                        Text(
                            text = "Por que o emulador mostrava os EUA? O emulador de testes na nuvem fica fisicamente em servidores da Califórnia (EUA). No seu celular físico real com o APK instalado, o GPS detecta sua rua e cidade no Brasil automaticamente.\n\nEscolha uma cidade abaixo para testar no mapa agora:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        LazyColumn(
                            modifier = Modifier.heightIn(max = 240.dp)
                        ) {
                            items(brazilianCities) { (name, lat, lng) ->
                                Surface(
                                    onClick = {
                                        onSetCustomLocation(name, lat, lng)
                                        showCityLocationDialog = false
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("📍", fontSize = 16.sp)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = name,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            onResetDeviceGps()
                            showCityLocationDialog = false
                        }
                    ) {
                        Text("Restaurar GPS Nativo")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showCityLocationDialog = false }) {
                        Text("Fechar")
                    }
                }
            )
        }

        // Botão Flutuante de Compartilhamento Temporário de Localização
        FloatingActionButton(
            onClick = onOpenTemporaryShare,
            containerColor = if (state.temporaryShareSession.isActive) Color(0xFF059669) else MaterialTheme.colorScheme.surface,
            contentColor = if (state.temporaryShareSession.isActive) Color.White else Color(0xFF059669),
            elevation = FloatingActionButtonDefaults.elevation(5.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 100.dp)
                .testTag("fab_temporary_share_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Sensors,
                    contentDescription = "Compartilhar Localização",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (state.temporaryShareSession.isActive) "Ao Vivo (${state.temporaryShareSession.remainingFormatted})" else "Partilhar Ao Vivo",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // 3. Horizontal Member Status Cards Carousel (Pinned Bottom)
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            color = Color.Transparent
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(state.members.filter { it.status == "ACTIVE" }) { member ->
                    val isSelected = member.id == state.selectedMemberId
                    MemberMiniCard(
                        member = member,
                        isSelected = isSelected,
                        onClick = {
                            if (isSelected) {
                                onOpenMemberDetails(member)
                            } else {
                                onSelectMember(member.id)
                            }
                        }
                    )
                }
            }
        }
    }
}
}

/**
 * Tela de solicitação de permissão de Localização Precisa (Fine Location).
 * Bloqueia o carregamento do mapa até a concessão da permissão ou escolha explícita do modo demonstração.
 */
@Composable
fun FineLocationPermissionPrompt(
    shouldShowRationale: Boolean,
    onRequestPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onContinueSimulation: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()

    Surface(
        modifier = modifier.testTag("fine_location_permission_gate"),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Ícone Pulsante de Radar / GPS
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(110.dp)
                    .background(Color(0xFF0284C7).copy(alpha = 0.12f), CircleShape)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(80.dp)
                        .background(Color(0xFF0284C7).copy(alpha = 0.25f), CircleShape)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(56.dp)
                            .background(Color(0xFF0284C7), CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MyLocation,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Título
            Text(
                text = "Localização Precisa (GPS)",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Descrição explicativa do porquê Fine Location é necessária antes do mapa
            Text(
                text = "Para carregar o mapa interativo no Google Maps e exibir a sua localização exata e de seus familiares com precisão métrica em tempo real, precisamos de acesso ao GPS do aparelho.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp)
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Cartões de Benefícios e Recursos que dependem do GPS
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                PermissionFeatureBenefitItem(
                    icon = Icons.Default.PinDrop,
                    iconTint = Color(0xFF0284C7),
                    title = "Posicionamento em Tempo Real",
                    description = "Acompanhamento no Google Maps com satélite e precisão de metros."
                )

                PermissionFeatureBenefitItem(
                    icon = Icons.Default.Shield,
                    iconTint = Color(0xFF10B981),
                    title = "Zonas Seguras (Geofences)",
                    description = "Alertas instantâneos quando membros entram ou saem de casa, escola ou trabalho."
                )

                PermissionFeatureBenefitItem(
                    icon = Icons.Default.Speed,
                    iconTint = Color(0xFFF59E0B),
                    title = "Velocímetro e Histórico de Rotas",
                    description = "Cálculo exato de velocidade, histórico de pão e telemetria de viagem."
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Cartão de Alerta Obrigatório: Consequência em caso de negação
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.9f),
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "AVISO OBRIGATÓRIO DE SEGURANÇA",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Se você negar ou recusar esta permissão, o aplicativo NÃO conseguirá realizar o monitoramento e a proteção da sua família de forma adequada:\n• Sua localização não atualizará no mapa para seus familiares\n• O socorro de emergência SOS não enviará suas coordenadas exatas\n• Alertas de chegada e saída em Zonas Seguras (escola/casa) não dispararão",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Botão Principal: Solicitar Permissão do GPS
            Button(
                onClick = onRequestPermission,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("grant_fine_location_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7))
            ) {
                Icon(
                    imageVector = Icons.Default.GpsFixed,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "ATIVAR GPS E CARREGAR MAPA",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }

            // Se o usuário negou anteriormente ou precisa de rationale
            if (shouldShowRationale) {
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onOpenAppSettings,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("open_settings_permission_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("ABRIR CONFIGURAÇÕES DO SISTEMA")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Botão de contingência para modo simulado
            TextButton(
                onClick = onContinueSimulation,
                modifier = Modifier.testTag("continue_simulation_mode_button")
            ) {
                Text(
                    text = "Explorar mapa com dados simulados (Sem GPS)",
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp
                )
            }
        }
    }
}

@Composable
private fun PermissionFeatureBenefitItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    title: String,
    description: String
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(iconTint.copy(alpha = 0.15f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun MemberMiniCard(
    member: FamilyMember,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val avatarColor = try {
        Color(android.graphics.Color.parseColor(member.avatarColorHex))
    } catch (e: Exception) {
        PrimaryBlue
    }

    Card(
        modifier = Modifier
            .width(170.dp)
            .clickable { onClick() }
            .then(
                if (isSelected) Modifier.border(2.dp, PrimaryBlue, RoundedCornerShape(16.dp))
                else Modifier
            ),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 8.dp else 3.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Avatar Circle
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(avatarColor, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = member.avatarInitials,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }

                // Battery Badge
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val batteryColor = if (member.batteryPercent <= 20) DangerCrimson else Color(0xFF10B981)
                    Icon(
                        if (member.batteryPercent <= 20) Icons.Default.BatteryAlert else Icons.Default.BatteryFull,
                        contentDescription = null,
                        tint = batteryColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = "${member.batteryPercent}%",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = batteryColor
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = member.name,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (member.isAdmin) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Surface(
                        color = if (member.isProtectedParent) Color(0xFFF59E0B).copy(alpha = 0.2f) else Color(0xFF3B82F6).copy(alpha = 0.2f),
                        shape = RoundedCornerShape(3.dp)
                    ) {
                        Text(
                            text = if (member.isProtectedParent) "ADM Pai/Mãe" else "ADM",
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (member.isProtectedParent) Color(0xFFD97706) else Color(0xFF1D4ED8),
                            modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp)
                        )
                    }
                } else if (member.isChild) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Surface(
                        color = Color(0xFF8B5CF6).copy(alpha = 0.15f),
                        shape = RoundedCornerShape(3.dp)
                    ) {
                        Text(
                            text = "Filho",
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF7C3AED),
                            modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp)
                        )
                    }
                }
            }

            if (member.isLiveSharingTemporary) {
                Surface(
                    color = Color(0xFF10B981).copy(alpha = 0.2f),
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.size(5.dp).background(Color(0xFF10B981), CircleShape))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = if (!member.temporaryShareDestination.isNullOrBlank()) "AO VIVO • ${member.temporaryShareDestination}" else "AO VIVO",
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFF047857)
                        )
                    }
                }
            }

            Text(
                text = if (member.isGhostMode) "👻 Fantasma (${member.ghostModeRemainingFormatted})"
                else if (member.isLiveSharingTemporary && !member.temporaryShareDestination.isNullOrBlank()) "Rumo a ${member.temporaryShareDestination}"
                else (member.currentZoneName ?: if (member.speedKmh > 3) "${member.speedKmh.roundToInt()} km/h" else "Parado"),
                style = MaterialTheme.typography.labelSmall,
                color = if (member.isGhostMode) Color(0xFF8B5CF6) else if (member.isLiveSharingTemporary) Color(0xFF059669) else if (member.currentZoneName != null) Color(0xFF10B981) else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

private fun hasValidGoogleMapsApiKey(): Boolean {
    val key = com.example.BuildConfig.MAPS_API_KEY.trim()
    return key.isNotBlank() &&
        key.startsWith("AIza") &&
        key.length >= 30 &&
        !key.contains("YOUR_", ignoreCase = true) &&
        !key.contains("PLACEHOLDER", ignoreCase = true) &&
        !key.contains("SUA_CHAVE", ignoreCase = true)
}
