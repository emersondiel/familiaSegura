package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.FamilyMember
import com.example.data.model.LocationBreadcrumb
import com.example.data.model.SafeZone
import com.example.data.model.TemporaryShareSession
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.Dash
import com.google.android.gms.maps.model.Gap
import com.google.android.gms.maps.model.JointType
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.RoundCap
import com.google.maps.android.compose.Circle
import com.google.maps.android.compose.GoogleMap as ComposeGoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapType
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.MarkerComposable
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberMarkerState
import kotlinx.coroutines.launch

/**
 * Componente GoogleMap nativo usando Google Maps SDK for Android (Maps Compose).
 * Centralizado na tela principal para exibir a localização real do usuário e membros da família.
 */
@Composable
fun GoogleMap(
    userLocation: Pair<Double, Double>?,
    members: List<FamilyMember>,
    safeZones: List<SafeZone>,
    selectedMemberId: String?,
    breadcrumbs: List<LocationBreadcrumb> = emptyList(),
    onSelectMember: (String?) -> Unit,
    modifier: Modifier = Modifier,
    isRealGpsActive: Boolean = false,
    gpsAccuracy: Float? = null,
    userSpeedKmh: Float = 0f,
    onCenterRequested: (() -> Unit)? = null,
    temporaryShareSession: TemporaryShareSession = TemporaryShareSession(),
    currentUserId: String = "mem_user"
) {
    val coroutineScope = rememberCoroutineScope()
    var currentMapType by remember { mutableStateOf(MapType.NORMAL) }

    // Determinar coordenada central
    val userMember = members.find { it.id == currentUserId } ?: members.firstOrNull()
    val centerLat = userLocation?.first ?: (userMember?.takeIf { it.latitude != 0.0 }?.latitude) ?: -23.5632
    val centerLng = userLocation?.second ?: (userMember?.takeIf { it.longitude != 0.0 }?.longitude) ?: -46.6538
    val initialLatLng = remember { LatLng(centerLat, centerLng) }

    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(initialLatLng, 16f)
    }

    // Centralizar automaticamente quando uma nova coordenada de GPS real for detectada
    LaunchedEffect(userLocation?.first, userLocation?.second) {
        if (userLocation != null && userLocation.first != 0.0 && userLocation.second != 0.0) {
            cameraPositionState.animate(
                CameraUpdateFactory.newLatLngZoom(
                    LatLng(userLocation.first, userLocation.second),
                    16f
                ),
                1000
            )
        }
    }

    // Centralizar em membro selecionado
    LaunchedEffect(selectedMemberId) {
        if (selectedMemberId != null) {
            val targetMember = members.find { it.id == selectedMemberId }
            if (targetMember != null && targetMember.latitude != 0.0) {
                cameraPositionState.animate(
                    CameraUpdateFactory.newLatLngZoom(
                        LatLng(targetMember.latitude, targetMember.longitude),
                        17f
                    ),
                    800
                )
            }
        }
    }

    val mapUiSettings = remember {
        MapUiSettings(
            zoomControlsEnabled = false,
            myLocationButtonEnabled = false,
            compassEnabled = true,
            mapToolbarEnabled = false
        )
    }

    val mapProperties = remember(currentMapType) {
        MapProperties(
            mapType = currentMapType,
            isMyLocationEnabled = false
        )
    }

    Box(modifier = modifier.fillMaxSize().testTag("google_map_container")) {
        // 1. Google Maps SDK Compose Component
        ComposeGoogleMap(
            modifier = Modifier.fillMaxSize(),
            cameraPositionState = cameraPositionState,
            properties = mapProperties,
            uiSettings = mapUiSettings,
            onMapClick = {
                onSelectMember(null)
            }
        ) {
            // Renderizar Zonas Seguras (Safe Zones)
            safeZones.forEach { zone ->
                val parsedColor = remember(zone.colorHex) {
                    try {
                        Color(android.graphics.Color.parseColor(zone.colorHex))
                    } catch (e: Exception) {
                        Color(0xFF0284C7)
                    }
                }
                Circle(
                    center = LatLng(zone.latitude, zone.longitude),
                    radius = zone.radiusMeters,
                    fillColor = parsedColor.copy(alpha = 0.20f),
                    strokeColor = parsedColor.copy(alpha = 0.85f),
                    strokeWidth = 4f,
                    clickable = true,
                    onClick = {
                        // Clicar na zona centraliza nela
                        coroutineScope.launch {
                            cameraPositionState.animate(
                                CameraUpdateFactory.newLatLngZoom(
                                    LatLng(zone.latitude, zone.longitude),
                                    16f
                                )
                            )
                        }
                    }
                )
            }

            // Círculo de Precisão do GPS Real do Usuário (Accuracy)
            if (userLocation != null && gpsAccuracy != null && gpsAccuracy > 0f) {
                Circle(
                    center = LatLng(userLocation.first, userLocation.second),
                    radius = gpsAccuracy.toDouble().coerceIn(4.0, 150.0),
                    fillColor = Color(0xFF0284C7).copy(alpha = 0.18f),
                    strokeColor = Color(0xFF0284C7).copy(alpha = 0.65f),
                    strokeWidth = 3f
                )
            }

            // Renderizar Histórico de Trajetos (Breadcrumbs / Polyline) do membro selecionado
            if (selectedMemberId != null && breadcrumbs.isNotEmpty()) {
                val sortedBreadcrumbs = remember(breadcrumbs) { breadcrumbs.sortedBy { it.timestamp } }
                val pathPoints = remember(sortedBreadcrumbs) {
                    sortedBreadcrumbs.map { LatLng(it.latitude, it.longitude) }
                }
                val selectedMember = members.find { it.id == selectedMemberId }
                val routeColor = remember(selectedMember?.avatarColorHex) {
                    try {
                        Color(android.graphics.Color.parseColor(selectedMember?.avatarColorHex ?: "#0284C7"))
                    } catch (e: Exception) {
                        Color(0xFF0284C7)
                    }
                }

                if (pathPoints.size >= 2) {
                    Polyline(
                        points = pathPoints,
                        color = routeColor,
                        width = 8f,
                        jointType = JointType.ROUND,
                        startCap = RoundCap(),
                        endCap = RoundCap()
                    )
                }

                // Círculos marcadores nas posições do histórico
                sortedBreadcrumbs.forEachIndexed { index, crumb ->
                    val isFirst = index == 0
                    val isLast = index == sortedBreadcrumbs.size - 1
                    Circle(
                        center = LatLng(crumb.latitude, crumb.longitude),
                        radius = if (isLast) 10.0 else 5.0,
                        fillColor = if (isLast) Color(0xFF10B981) else routeColor.copy(alpha = 0.7f),
                        strokeColor = Color.White,
                        strokeWidth = 2f
                    )
                }
            }

            // Renderizar Destino da Transmissão Temporária de Localização
            if (temporaryShareSession.isActive && temporaryShareSession.destinationLat != null && temporaryShareSession.destinationLng != null) {
                val destLatLng = LatLng(temporaryShareSession.destinationLat, temporaryShareSession.destinationLng)

                // Círculo de Chegada da Zona de Destino
                Circle(
                    center = destLatLng,
                    radius = temporaryShareSession.destinationRadiusMeters,
                    fillColor = Color(0xFF10B981).copy(alpha = 0.22f),
                    strokeColor = Color(0xFF10B981),
                    strokeWidth = 3.5f
                )

                // Marcador com Bandeira do Destino
                MarkerComposable(
                    state = rememberMarkerState(
                        key = "temp_share_destination",
                        position = destLatLng
                    ),
                    title = temporaryShareSession.destinationName ?: "Destino de Chegada",
                    snippet = "Transmissão ao vivo em andamento"
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF0F172A),
                        border = BorderStroke(1.5.dp, Color(0xFF10B981)),
                        shadowElevation = 6.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Flag,
                                contentDescription = null,
                                tint = Color(0xFF34D399),
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Column {
                                Text(
                                    text = temporaryShareSession.destinationName ?: "Destino",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = "Até a chegada",
                                    fontSize = 9.sp,
                                    color = Color(0xFF34D399),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                // Rota tracejada conectando usuário ao destino
                val userCoord = userLocation?.let { LatLng(it.first, it.second) }
                    ?: userMember?.takeIf { it.latitude != 0.0 }?.let { LatLng(it.latitude, it.longitude) }
                if (userCoord != null) {
                    Polyline(
                        points = listOf(userCoord, destLatLng),
                        color = Color(0xFF10B981),
                        width = 6f,
                        pattern = listOf(Dash(20f), Gap(10f))
                    )
                }
            }

            // Renderizar Membros da Família
            members.forEach { member ->
                if (member.latitude != 0.0 && member.longitude != 0.0) {
                    val memberPos = LatLng(member.latitude, member.longitude)
                    val isSelected = member.id == selectedMemberId
                    val isUser = member.id == currentUserId
                    val isLive = member.isLiveSharingTemporary || (isUser && temporaryShareSession.isActive)
                    val liveDest = if (isUser && temporaryShareSession.isActive) temporaryShareSession.destinationName else member.temporaryShareDestination

                    val markerColor = remember(member.avatarColorHex) {
                        try {
                            Color(android.graphics.Color.parseColor(member.avatarColorHex))
                        } catch (e: Exception) {
                            if (isUser) Color(0xFF0284C7) else Color(0xFF10B981)
                        }
                    }

                    MarkerComposable(
                        state = rememberMarkerState(key = member.id, position = memberPos),
                        title = member.name,
                        snippet = "${member.relationship} • Bateria: ${member.batteryPercent}%",
                        onClick = {
                            onSelectMember(member.id)
                            true
                        }
                    ) {
                        GoogleMapMemberPin(
                            member = member,
                            isSelected = isSelected,
                            isUser = isUser,
                            pinColor = markerColor,
                            isLiveSharing = isLive,
                            liveDestination = liveDest
                        )
                    }
                }
            }
        }

        // 2. Controles Flutuantes do Google Maps (Zoom, Camada Satélite e Centralizar)
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Alternar entre Mapa de Ruas e Satélite
            SmallFloatingActionButton(
                onClick = {
                    currentMapType = if (currentMapType == MapType.NORMAL) {
                        MapType.HYBRID
                    } else {
                        MapType.NORMAL
                    }
                },
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.primary,
                elevation = FloatingActionButtonDefaults.elevation(4.dp),
                modifier = Modifier.testTag("google_map_toggle_satellite")
            ) {
                Icon(
                    Icons.Default.Layers,
                    contentDescription = "Alternar Satélite Google Maps"
                )
            }

            // Zoom In (+)
            SmallFloatingActionButton(
                onClick = {
                    coroutineScope.launch {
                        cameraPositionState.animate(CameraUpdateFactory.zoomIn())
                    }
                },
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
                elevation = FloatingActionButtonDefaults.elevation(4.dp),
                modifier = Modifier.testTag("google_map_zoom_in")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Aproximar")
            }

            // Zoom Out (-)
            SmallFloatingActionButton(
                onClick = {
                    coroutineScope.launch {
                        cameraPositionState.animate(CameraUpdateFactory.zoomOut())
                    }
                },
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
                elevation = FloatingActionButtonDefaults.elevation(4.dp),
                modifier = Modifier.testTag("google_map_zoom_out")
            ) {
                Icon(Icons.Default.Remove, contentDescription = "Afastar")
            }

            // Centralizar no GPS Real do Usuário
            FloatingActionButton(
                onClick = {
                    onCenterRequested?.invoke()
                    val targetLat = userLocation?.first ?: centerLat
                    val targetLng = userLocation?.second ?: centerLng
                    coroutineScope.launch {
                        cameraPositionState.animate(
                            CameraUpdateFactory.newLatLngZoom(
                                LatLng(targetLat, targetLng),
                                17f
                            ),
                            800
                        )
                    }
                },
                containerColor = Color(0xFF0284C7),
                contentColor = Color.White,
                shape = CircleShape,
                elevation = FloatingActionButtonDefaults.elevation(6.dp),
                modifier = Modifier.testTag("google_map_center_button")
            ) {
                Icon(
                    Icons.Default.MyLocation,
                    contentDescription = "Centralizar no meu GPS real (Google Maps)"
                )
            }
        }

        // 3. Badge indicador do Google Maps SDK (Canto Superior Direito)
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
            shape = RoundedCornerShape(20.dp),
            shadowElevation = 3.dp,
            border = BorderStroke(1.dp, Color(0xFF4285F4).copy(alpha = 0.5f)),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 80.dp, end = 16.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(Color(0xFF4285F4), CircleShape)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (currentMapType == MapType.NORMAL) "Google Maps" else "Google Satélite",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

/**
 * Marcador personalizado para o membro da família no Google Maps SDK.
 */
@Composable
private fun GoogleMapMemberPin(
    member: FamilyMember,
    isSelected: Boolean,
    isUser: Boolean,
    pinColor: Color,
    isLiveSharing: Boolean = false,
    liveDestination: String? = null
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(4.dp)
    ) {
        // Tag com nome do membro
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (isLiveSharing) Color(0xFF0F172A) else if (isSelected) Color(0xFF0284C7) else Color.White,
            shadowElevation = 4.dp,
            border = BorderStroke(
                1.5.dp,
                if (isLiveSharing) Color(0xFF10B981) else if (isSelected) Color.White else Color(0xFFE2E8F0)
            )
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (isLiveSharing) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(bottom = 1.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .background(Color(0xFF34D399), CircleShape)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "AO VIVO",
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFF34D399),
                            letterSpacing = 0.5.sp
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isUser) "Você" else member.name.split(" ").firstOrNull() ?: member.name,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isLiveSharing || isSelected) Color.White else Color(0xFF1E293B)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${member.batteryPercent}%",
                        fontSize = 9.sp,
                        color = if (isLiveSharing) Color(0xFF34D399) else if (isSelected) Color.White.copy(alpha = 0.9f) else Color(0xFF10B981),
                        fontWeight = FontWeight.Bold
                    )
                }
                if (isLiveSharing && !liveDestination.isNullOrBlank()) {
                    Text(
                        text = "Rumo a $liveDestination",
                        fontSize = 8.sp,
                        color = Color(0xFF93C5FD),
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        // Avatar Circular do Marcador (com anel pulsante se estiver ao vivo)
        Box(contentAlignment = Alignment.Center) {
            if (isLiveSharing) {
                Box(
                    modifier = Modifier
                        .size(if (isSelected) 52.dp else 46.dp)
                        .background(Color(0xFF10B981).copy(alpha = 0.35f), CircleShape)
                )
            }
            Box(
                modifier = Modifier
                    .size(if (isSelected) 44.dp else 38.dp)
                    .background(if (isLiveSharing) Color(0xFF059669) else pinColor, CircleShape)
                    .border(2.dp, if (isLiveSharing) Color(0xFF34D399) else Color.White, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = member.avatarInitials,
                    color = Color.White,
                    fontSize = if (isSelected) 14.sp else 12.sp,
                    fontWeight = FontWeight.Bold
                )

                // Ponto de status online
                if (member.isOnline) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .background(Color(0xFF10B981), CircleShape)
                            .border(1.5.dp, Color.White, CircleShape)
                            .align(Alignment.BottomEnd)
                    )
                }
            }
        }
    }
}
