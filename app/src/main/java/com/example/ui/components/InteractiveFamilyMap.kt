package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.example.data.remote.FirestoreSyncState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.model.FamilyMember
import com.example.data.model.LocationBreadcrumb
import com.example.data.model.SafeZone
import com.example.data.model.TemporaryShareSession
import org.json.JSONArray
import org.json.JSONObject

class MapWebInterface(
    private val onMemberClicked: (String) -> Unit,
    private val onMapBackgroundClicked: () -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun onMemberClick(memberId: String) {
        mainHandler.post {
            onMemberClicked(memberId)
        }
    }

    @JavascriptInterface
    fun onMapClick() {
        mainHandler.post {
            onMapBackgroundClicked()
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun InteractiveFamilyMap(
    members: List<FamilyMember>,
    safeZones: List<SafeZone>,
    selectedMemberId: String?,
    breadcrumbs: List<LocationBreadcrumb>,
    onSelectMember: (String?) -> Unit,
    modifier: Modifier = Modifier,
    userLocation: Pair<Double, Double>? = null,
    isRealGpsActive: Boolean = false,
    gpsAccuracy: Float? = null,
    userSpeedKmh: Float = 0f,
    firestoreSyncState: FirestoreSyncState? = null,
    onCenterRequested: (() -> Unit)? = null,
    temporaryShareSession: TemporaryShareSession = TemporaryShareSession(),
    currentUserId: String = "mem_user"
) {
    val context = LocalContext.current
    var isSatelliteView by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var isMapLoaded by remember { mutableStateOf(false) }
    var hasCenteredOnRealGps by remember { mutableStateOf(false) }

    val userMember = members.find { it.id == currentUserId } ?: members.firstOrNull()
    val centerLat = userLocation?.first ?: (userMember?.takeIf { it.latitude != 0.0 }?.latitude) ?: -23.5632
    val centerLng = userLocation?.second ?: (userMember?.takeIf { it.longitude != 0.0 }?.longitude) ?: -46.6538

    // Generate JSON for active members only
    val membersJson = remember(members, userLocation, isRealGpsActive, temporaryShareSession, currentUserId) {
        val array = JSONArray()
        members.filter { it.status == "ACTIVE" }.forEach { m ->
            val isCurrentUser = m.id == currentUserId
            val lat = if (isCurrentUser && userLocation != null) userLocation.first else m.latitude
            val lng = if (isCurrentUser && userLocation != null) userLocation.second else m.longitude
            // Don't render marker at 0.0, 0.0
            if (lat != 0.0 || lng != 0.0) {
                val speed = if (isCurrentUser && isRealGpsActive) userSpeedKmh else m.speedKmh
                val isLive = m.isLiveSharingTemporary || (isCurrentUser && temporaryShareSession.isActive)
                val liveDest = if (isCurrentUser && temporaryShareSession.isActive) temporaryShareSession.destinationName else m.temporaryShareDestination

                val obj = JSONObject().apply {
                    put("id", m.id)
                    put("name", if (isCurrentUser && isRealGpsActive) "Você (GPS Real)" else m.name)
                    put("initials", m.avatarInitials)
                    put("color", m.avatarColorHex)
                    put("lat", lat)
                    put("lng", lng)
                    put("battery", m.batteryPercent)
                    put("speed", speed)
                    put("isUser", isCurrentUser)
                    put("isLive", isLive)
                    put("liveDest", liveDest ?: "")
                }
                array.put(obj)
            }
        }
        array.toString()
    }

    // Generate JSON for safe zones
    val zonesJson = remember(safeZones) {
        val array = JSONArray()
        safeZones.forEach { z ->
            val obj = JSONObject().apply {
                put("id", z.id)
                put("name", z.name)
                put("lat", z.latitude)
                put("lng", z.longitude)
                put("radius", z.radiusMeters)
                put("color", z.colorHex)
            }
            array.put(obj)
        }
        array.toString()
    }

    // Update map data when members, safe zones or GPS telemetry change
    LaunchedEffect(isMapLoaded, membersJson, zonesJson, selectedMemberId, userLocation, gpsAccuracy, isRealGpsActive, temporaryShareSession) {
        if (isMapLoaded) {
            val uLat = userLocation?.first ?: "null"
            val uLng = userLocation?.second ?: "null"
            val acc = gpsAccuracy ?: "null"
            val destLat = if (temporaryShareSession.isActive) (temporaryShareSession.destinationLat ?: "null") else "null"
            val destLng = if (temporaryShareSession.isActive) (temporaryShareSession.destinationLng ?: "null") else "null"
            val destName = if (temporaryShareSession.isActive) (temporaryShareSession.destinationName ?: "") else ""
            val destRadius = if (temporaryShareSession.isActive) temporaryShareSession.destinationRadiusMeters else 150.0

            val script = """
                if (typeof updateMapData === 'function') {
                    updateMapData($membersJson, $zonesJson, '${selectedMemberId ?: ""}', $isRealGpsActive, $acc, $uLat, $uLng, '$destName', $destLat, $destLng, $destRadius);
                }
            """.trimIndent()
            webViewRef?.evaluateJavascript(script, null)
        }
    }

    // Automatically center when real GPS is acquired or updated
    LaunchedEffect(isMapLoaded, userLocation) {
        if (isMapLoaded && userLocation != null) {
            val script = """
                if (typeof centerOnCoord === 'function') {
                    centerOnCoord(${userLocation.first}, ${userLocation.second}, 17);
                }
            """.trimIndent()
            webViewRef?.evaluateJavascript(script, null)
        }
    }

    // Update tile layer (streets vs satellite)
    LaunchedEffect(isMapLoaded, isSatelliteView) {
        if (isMapLoaded) {
            val layerType = if (isSatelliteView) "satellite" else "streets"
            webViewRef?.evaluateJavascript("if (typeof setMapType === 'function') { setMapType('$layerType'); }", null)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        databaseEnabled = true
                        loadWithOverviewMode = true
                        useWideViewPort = true
                        cacheMode = WebSettings.LOAD_DEFAULT
                        mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                        allowContentAccess = true
                        allowFileAccess = true
                        userAgentString = "FamilyTrackerApp/1.0 (Linux; Android 14; Mobile; emersondiel@gmail.com)"
                    }
                    webChromeClient = WebChromeClient()
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            isMapLoaded = true
                            // Initial data population
                            val uLat = userLocation?.first ?: "null"
                            val uLng = userLocation?.second ?: "null"
                            val acc = gpsAccuracy ?: "null"
                            val script = """
                                updateMapData($membersJson, $zonesJson, '${selectedMemberId ?: ""}', $isRealGpsActive, $acc, $uLat, $uLng);
                                centerOnCoord($centerLat, $centerLng);
                            """.trimIndent()
                            evaluateJavascript(script, null)
                        }
                    }

                    addJavascriptInterface(
                        MapWebInterface(
                            onMemberClicked = { memberId -> onSelectMember(memberId) },
                            onMapBackgroundClicked = { onSelectMember(null) }
                        ),
                        "AndroidBridge"
                    )

                    val html = buildLeafletHtml(centerLat, centerLng)
                    loadDataWithBaseURL("https://unpkg.com", html, "text/html", "UTF-8", null)
                    webViewRef = this
                }
            },
            update = { webView ->
                webViewRef = webView
            }
        )

        // Floating Map Controls (Zoom in/out, Satellite Switch, Re-center)
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.End
        ) {
            // Layer Toggle: Streets / Satellite
            SmallFloatingActionButton(
                onClick = { isSatelliteView = !isSatelliteView },
                containerColor = if (isSatelliteView) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                contentColor = if (isSatelliteView) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                elevation = FloatingActionButtonDefaults.elevation(4.dp),
                modifier = Modifier.testTag("toggle_satellite_button")
            ) {
                Icon(
                    Icons.Default.Layers,
                    contentDescription = if (isSatelliteView) "Ver Mapa de Ruas" else "Ver Satélite"
                )
            }

            // Zoom In
            SmallFloatingActionButton(
                onClick = {
                    webViewRef?.evaluateJavascript("if (typeof map !== 'undefined') { map.zoomIn(); }", null)
                },
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.primary,
                elevation = FloatingActionButtonDefaults.elevation(4.dp),
                modifier = Modifier.testTag("zoom_in_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Aumentar zoom")
            }

            // Zoom Out
            SmallFloatingActionButton(
                onClick = {
                    webViewRef?.evaluateJavascript("if (typeof map !== 'undefined') { map.zoomOut(); }", null)
                },
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.primary,
                elevation = FloatingActionButtonDefaults.elevation(4.dp),
                modifier = Modifier.testTag("zoom_out_button")
            ) {
                Icon(Icons.Default.Remove, contentDescription = "Diminuir zoom")
            }

            // Center on Real Location
            FloatingActionButton(
                onClick = {
                    val lat = userLocation?.first ?: centerLat
                    val lng = userLocation?.second ?: centerLng
                    webViewRef?.evaluateJavascript("if (typeof centerOnCoord === 'function') { centerOnCoord($lat, $lng, 17); }", null)
                    onCenterRequested?.invoke()
                },
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = if (isRealGpsActive) Color(0xFF10B981) else MaterialTheme.colorScheme.primary,
                elevation = FloatingActionButtonDefaults.elevation(6.dp),
                modifier = Modifier.testTag("center_map_button")
            ) {
                Icon(
                    Icons.Default.MyLocation,
                    contentDescription = "Centralizar no meu GPS real"
                )
            }
        }

        // Layer Indicator Badge (Ruas / Satélite)
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
            shape = RoundedCornerShape(20.dp),
            shadowElevation = 2.dp,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 16.dp, end = 16.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isSatelliteView) "🛰️ Satélite Esri" else "🗺️ OpenStreetMap Real",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

private fun buildLeafletHtml(initialLat: Double, initialLng: Double): String {
    return """
<!DOCTYPE html>
<html>
<head>
    <meta charset="utf-8" />
    <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
    <link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css" />
    <script src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js"></script>
    <style>
        * { box-sizing: border-box; }
        html, body, #map { height: 100%; width: 100%; margin: 0; padding: 0; background: #e2e8f0; }
        
        .member-container {
            display: flex;
            flex-direction: column;
            align-items: center;
            cursor: pointer;
            text-align: center;
        }
        
        .member-bubble {
            width: 40px;
            height: 40px;
            border-radius: 50%;
            border: 3px solid #ffffff;
            box-shadow: 0 4px 10px rgba(0, 0, 0, 0.35);
            display: flex;
            align-items: center;
            justify-content: center;
            color: #ffffff;
            font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif;
            font-weight: 700;
            font-size: 13px;
            position: relative;
            transition: transform 0.2s ease;
        }
        
        .member-bubble.selected {
            transform: scale(1.2);
            border-color: #facc15;
            box-shadow: 0 0 15px rgba(250, 204, 21, 0.8);
        }
        
        .battery-badge {
            position: absolute;
            bottom: -3px;
            right: -5px;
            background: #10b981;
            color: white;
            font-size: 8px;
            font-weight: 800;
            padding: 1px 3px;
            border-radius: 6px;
            border: 1px solid white;
            font-family: monospace;
        }
        .battery-badge.low {
            background: #ef4444;
        }

        .member-label {
            background: rgba(15, 23, 42, 0.88);
            color: #ffffff;
            font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif;
            font-size: 10px;
            font-weight: 600;
            padding: 2px 7px;
            border-radius: 12px;
            margin-top: 4px;
            white-space: nowrap;
            box-shadow: 0 2px 5px rgba(0,0,0,0.25);
            max-width: 90px;
            overflow: hidden;
            text-overflow: ellipsis;
        }
        
        /* User pulsating radar dot */
        .user-pulse-marker {
            width: 24px;
            height: 24px;
            position: relative;
        }
        .user-pulse-dot {
            width: 16px;
            height: 16px;
            background: #0284c7;
            border: 3px solid #ffffff;
            border-radius: 50%;
            position: absolute;
            top: 4px;
            left: 4px;
            box-shadow: 0 2px 6px rgba(0,0,0,0.4);
            z-index: 2;
        }
        .user-pulse-ring {
            width: 32px;
            height: 32px;
            border: 2px solid #0284c7;
            border-radius: 50%;
            position: absolute;
            top: -4px;
            left: -4px;
            animation: radar 2s infinite ease-out;
            opacity: 0;
            z-index: 1;
        }
        @keyframes radar {
            0% { transform: scale(0.5); opacity: 0.9; }
            100% { transform: scale(2.2); opacity: 0; }
        }
    </style>
</head>
<body>
    <div id="map"></div>
    <script>
        var map = L.map('map', {
            zoomControl: false,
            attributionControl: false
        }).setView([$initialLat, $initialLng], 16);

        // CartoDB Voyager - high performance, modern style, mobile-friendly raster tiles
        var streetsLayer = L.tileLayer('https://{s}.basemaps.cartocdn.com/rastertiles/voyager/{z}/{x}/{y}{r}.png', {
            maxZoom: 19,
            subdomains: 'abcd',
            attribution: '&copy; OpenStreetMap contributors &copy; CARTO'
        }).addTo(map);

        var satelliteLayer = L.tileLayer('https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}', {
            maxZoom: 19,
            attribution: '&copy; Esri'
        });

        // Ensure tiles load immediately upon WebView layout
        setTimeout(function() { map.invalidateSize(); }, 200);
        setTimeout(function() { map.invalidateSize(); }, 600);
        setTimeout(function() { map.invalidateSize(); }, 1200);
        window.addEventListener('resize', function() { map.invalidateSize(); });

        function setMapType(type) {
            if (type === 'satellite') {
                if (map.hasLayer(streetsLayer)) map.removeLayer(streetsLayer);
                satelliteLayer.addTo(map);
            } else {
                if (map.hasLayer(satelliteLayer)) map.removeLayer(satelliteLayer);
                streetsLayer.addTo(map);
            }
            setTimeout(function() { map.invalidateSize(); }, 100);
        }

        var markersGroup = L.layerGroup().addTo(map);
        var zonesGroup = L.layerGroup().addTo(map);

        map.on('click', function() {
            if (window.AndroidBridge && window.AndroidBridge.onMapClick) {
                window.AndroidBridge.onMapClick();
            }
        });

        function centerOnCoord(lat, lng, zoomLevel) {
            map.invalidateSize();
            var targetZoom = zoomLevel || map.getZoom() || 16;
            map.flyTo([lat, lng], targetZoom, { animate: true, duration: 0.8 });
        }

        var userAccuracyCircle = null;

        function updateMapData(members, zones, selectedId, isRealGps, accuracy, userLat, userLng, destName, destLat, destLng, destRadius) {
            map.invalidateSize();
            markersGroup.clearLayers();
            zonesGroup.clearLayers();

            if (userAccuracyCircle) {
                map.removeLayer(userAccuracyCircle);
                userAccuracyCircle = null;
            }

            // Draw GPS accuracy radius circle for real device location
            if (isRealGps && accuracy && accuracy > 0 && userLat !== null && userLng !== null) {
                userAccuracyCircle = L.circle([userLat, userLng], {
                    radius: accuracy,
                    color: '#0284c7',
                    fillColor: '#38bdf8',
                    fillOpacity: 0.15,
                    weight: 1.5,
                    dashArray: '3, 4'
                }).addTo(map);
            }

            // Draw Safe Zones
            if (zones && zones.length > 0) {
                zones.forEach(function(zone) {
                    var circle = L.circle([zone.lat, zone.lng], {
                        radius: zone.radius,
                        color: zone.color,
                        fillColor: zone.color,
                        fillOpacity: 0.18,
                        weight: 2,
                        dashArray: '4, 6'
                    });
                    circle.bindTooltip(zone.name, { permanent: false, direction: 'top' });
                    circle.addTo(zonesGroup);
                });
            }

            // Draw Temporary Live Share Destination
            if (destLat && destLng && destLat !== null && destLng !== null && !isNaN(destLat) && !isNaN(destLng)) {
                var destCircle = L.circle([destLat, destLng], {
                    radius: destRadius || 150,
                    color: '#10b981',
                    fillColor: '#10b981',
                    fillOpacity: 0.22,
                    weight: 2.5
                });
                destCircle.addTo(zonesGroup);

                var destHtml = '<div style="background:#0f172a;border:2px solid #10b981;border-radius:12px;padding:3px 8px;color:#fff;font-size:10px;font-weight:700;box-shadow:0 4px 6px rgba(0,0,0,0.3);white-space:nowrap;">' +
                               '🏁 ' + (destName || 'Destino') + '<div style="color:#34d399;font-size:8px;">Até a chegada</div></div>';
                var destIcon = L.divIcon({
                    className: '',
                    html: destHtml,
                    iconSize: [80, 30],
                    iconAnchor: [40, 15]
                });
                var destMarker = L.marker([destLat, destLng], { icon: destIcon });
                destMarker.addTo(markersGroup);

                if (userLat !== null && userLng !== null && !isNaN(userLat) && !isNaN(userLng)) {
                    var dashLine = L.polyline([[userLat, userLng], [destLat, destLng]], {
                        color: '#10b981',
                        weight: 4,
                        dashArray: '6, 8'
                    });
                    dashLine.addTo(zonesGroup);
                }
            }

            // Draw Member Markers
            if (members && members.length > 0) {
                members.forEach(function(m) {
                    var isSelected = (m.id === selectedId);
                    var html = '';

                    if (m.isUser) {
                        var speedText = (m.speed && m.speed > 1) ? m.speed.toFixed(0) + ' km/h' : 'Parado';
                        var accText = (isRealGps && accuracy && accuracy > 0) ? ' • ±' + Math.round(accuracy) + 'm' : '';
                        var liveBadge = m.isLive ? '<div style="background:#059669;color:#fff;font-size:8px;font-weight:900;padding:1px 4px;border-radius:4px;margin-bottom:2px;letter-spacing:0.5px;">● AO VIVO</div>' : '';
                        var destText = (m.isLive && m.liveDest) ? '<div style="background:rgba(15,23,42,0.9);color:#93c5fd;font-size:8px;padding:1px 4px;border-radius:4px;margin-top:2px;">🏁 ' + m.liveDest + '</div>' : '';
                        html = '<div class="member-container" onclick="onMemberTapped(\'' + m.id + '\')">' +
                               liveBadge +
                               '<div class="user-pulse-marker">' +
                               '  <div class="user-pulse-ring" style="' + (m.isLive ? 'border-color:#10b981;' : '') + '"></div>' +
                               '  <div class="user-pulse-dot" style="background:' + (m.isLive ? '#059669' : m.color) + '"></div>' +
                               '</div>' +
                               '<div class="member-label" style="background:' + (m.isLive ? '#059669' : '#0284c7') + ';font-weight:700;">📍 Você (' + (isRealGps ? 'GPS Real' : 'Simulado') + ')</div>' +
                               '<div style="background:rgba(15,23,42,0.85);color:#38bdf8;font-size:9px;font-weight:700;padding:1px 5px;border-radius:6px;margin-top:2px;">' + speedText + accText + '</div>' +
                               destText +
                               '</div>';
                    } else {
                        var batClass = (m.battery <= 20) ? 'battery-badge low' : 'battery-badge';
                        var selectedClass = isSelected ? 'member-bubble selected' : 'member-bubble';
                        var liveBadge = m.isLive ? '<div style="background:#059669;color:#fff;font-size:8px;font-weight:900;padding:1px 4px;border-radius:4px;margin-bottom:2px;">● AO VIVO</div>' : '';
                        var destText = (m.isLive && m.liveDest) ? '<div style="background:rgba(15,23,42,0.9);color:#93c5fd;font-size:8px;padding:1px 4px;border-radius:4px;margin-top:2px;">🏁 ' + m.liveDest + '</div>' : '';
                        html = '<div class="member-container" onclick="onMemberTapped(\'' + m.id + '\')">' +
                               liveBadge +
                               '<div class="' + selectedClass + '" style="background:' + (m.isLive ? '#059669' : m.color) + '">' +
                                  m.initials +
                               '  <span class="' + batClass + '">' + m.battery + '%</span>' +
                               '</div>' +
                               '<div class="member-label">' + m.name + '</div>' +
                               destText +
                               '</div>';
                    }

                    var customIcon = L.divIcon({
                        className: '',
                        html: html,
                        iconSize: [60, 60],
                        iconAnchor: [30, 30]
                    });

                    var marker = L.marker([m.lat, m.lng], { icon: customIcon });
                    marker.addTo(markersGroup);
                });
            }
        }

        function onMemberTapped(memberId) {
            if (window.AndroidBridge && window.AndroidBridge.onMemberClick) {
                window.AndroidBridge.onMemberClick(memberId);
            }
        }
    </script>
</body>
</html>
    """.trimIndent()
}
