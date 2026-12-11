package com.example

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.key
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.service.DiscreetHardwareSosDetector
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.authStateFlow
import com.example.ui.screens.signOutWithCredentialManager
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import android.os.Build
import android.os.Looper
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.runtime.DisposableEffect
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import com.google.accompanist.permissions.shouldShowRationale
import com.example.data.model.FamilyMember
import com.example.data.subscription.RevenueCatManager
import com.example.ui.components.AddCalendarEventDialog
import com.example.ui.components.AddMemberDialog
import com.example.ui.components.AddSafeZoneDialog
import com.example.ui.components.FamilyInviteDialog
import com.example.ui.components.QrCodeScannerDialog
import com.example.ui.components.MemberDetailsSheet
import com.example.ui.components.TemporaryShareDialog
import com.example.ui.components.EmergencyGuideDialog
import com.example.ui.components.SosEmergencyDialog
import com.example.ui.screens.AccountScreen
import com.example.ui.screens.AlertsScreen
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.MapScreen
import com.example.ui.screens.MembersScreen
import com.example.ui.screens.PaywallBottomSheet
import com.example.ui.screens.SafeZonesScreen
import com.example.ui.theme.DangerCrimson
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.FamilyViewModel
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.launch

enum class AppTab(val titleResId: Int) {
    MAP(R.string.tab_map),
    MEMBERS(R.string.tab_members),
    CALENDAR(R.string.tab_calendar),
    ZONES(R.string.tab_zones),
    ALERTS(R.string.tab_alerts),
    ACCOUNT(R.string.tab_account)
}

class MainActivity : ComponentActivity() {
    private var hardwareSosDetector: DiscreetHardwareSosDetector? = null
    private var activeHardwareSosTrigger: (() -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Detector de SOS por Hardware em primeiro plano (3x botões de volume)
        hardwareSosDetector = DiscreetHardwareSosDetector(this) {
            activeHardwareSosTrigger?.invoke()
        }

        setContent {
            MyApplicationTheme {
                AppRootNavigation(
                    onRegisterHardwareSosTrigger = { trigger ->
                        activeHardwareSosTrigger = trigger
                    }
                )
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN &&
            (event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN || event.keyCode == KeyEvent.KEYCODE_VOLUME_UP)
        ) {
            if (hardwareSosDetector?.onActivityKeyEvent() == true) {
                return true // Consome evento para evitar alteração estridente de volume
            }
        }
        return super.dispatchKeyEvent(event)
    }
}

@Composable
fun AppRootNavigation(
    onRegisterHardwareSosTrigger: ((() -> Unit)?) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val authFlow = remember { Firebase.auth.authStateFlow() }
    val currentUser by authFlow.collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    val user = currentUser
    if (user == null) {
        DisposableEffect(Unit) {
            onRegisterHardwareSosTrigger(null)
            onDispose { }
        }
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            val familyViewModel: FamilyViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        FamilyViewModel(checkNotNull(this[APPLICATION_KEY]))
                    }
                }
            )
            DisposableEffect(familyViewModel) {
                onRegisterHardwareSosTrigger { familyViewModel.triggerSilentDiscreetSos() }
                onDispose { onRegisterHardwareSosTrigger(null) }
            }
            MainAppScreen(
                viewModel = familyViewModel,
                onSignOut = {
                    signOutWithCredentialManager(
                        context = context,
                        scope = scope,
                        onBeforeSignOut = { familyViewModel.prepareForSignOut() }
                    )
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalPermissionsApi::class)
@SuppressLint("MissingPermission")
@Composable
fun MainAppScreen(
    viewModel: FamilyViewModel,
    onSignOut: () -> Unit = {}
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(AppTab.MAP) }

    BackHandler(enabled = currentTab != AppTab.MAP && currentTab != AppTab.ACCOUNT) {
        currentTab = AppTab.MAP
    }

    // Dialog & Sheet States
    var showEmergencyGuideDialog by remember { mutableStateOf(false) }
    var showAddZoneDialog by remember { mutableStateOf(false) }
    var showFamilyInviteDialog by remember { mutableStateOf(false) }
    var showQrScannerDialog by remember { mutableStateOf(false) }
    var showAddCalendarDialog by remember { mutableStateOf(false) }
    var showTemporaryShareDialog by remember { mutableStateOf(false) }
    var showPaywall by remember { mutableStateOf(false) }
    var selectedSheetMember by remember { mutableStateOf<FamilyMember?>(null) }

    val fusedLocationClient = remember { LocationServices.getFusedLocationProviderClient(context) }

    // Accompanist Permissions: Manage ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION and POST_NOTIFICATIONS
    val permissionsToRequest = remember {
        buildList {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val locationPermissionsState = rememberMultiplePermissionsState(
        permissions = permissionsToRequest
    )

    val anyLocationPermissionGranted = locationPermissionsState.permissions.any {
        (it.permission == Manifest.permission.ACCESS_FINE_LOCATION || it.permission == Manifest.permission.ACCESS_COARSE_LOCATION) && it.status.isGranted
    }
    val fineLocationGranted = locationPermissionsState.permissions.find {
        it.permission == Manifest.permission.ACCESS_FINE_LOCATION
    }?.status?.isGranted == true

    var showRationaleDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showGpsDisabledDialog by remember { mutableStateOf(false) }
    var hasRequestedPermissionsOnce by remember { mutableStateOf(false) }

    fun checkIsGpsHardwareEnabled(): Boolean {
        val lm = context.getSystemService(android.content.Context.LOCATION_SERVICE) as? android.location.LocationManager
        return lm?.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER) == true ||
               lm?.isProviderEnabled(android.location.LocationManager.NETWORK_PROVIDER) == true
    }

    fun fetchLocationNowAndActivate(showToast: Boolean = false) {
        if (!anyLocationPermissionGranted) {
            if (locationPermissionsState.shouldShowRationale) {
                showRationaleDialog = true
            } else if (hasRequestedPermissionsOnce) {
                showSettingsDialog = true
            } else {
                hasRequestedPermissionsOnce = true
                locationPermissionsState.launchMultiplePermissionRequest()
            }
            return
        }

        if (!checkIsGpsHardwareEnabled()) {
            showGpsDisabledDialog = true
            return
        }

        try {
            fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                .addOnSuccessListener { loc ->
                    if (loc != null) {
                        viewModel.activateRealGpsMode(
                            lat = loc.latitude,
                            lng = loc.longitude,
                            speed = loc.speed * 3.6f,
                            accuracy = loc.accuracy
                        )
                    } else {
                        fusedLocationClient.lastLocation.addOnSuccessListener { lastLoc ->
                            if (lastLoc != null) {
                                viewModel.activateRealGpsMode(
                                    lat = lastLoc.latitude,
                                    lng = lastLoc.longitude,
                                    speed = lastLoc.speed * 3.6f,
                                    accuracy = lastLoc.accuracy
                                )
                            } else if (showToast) {
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar("Aguardando satélites GPS... Certifique-se de que a localização está ativada nas configurações.")
                                }
                            }
                        }
                    }
                }
                .addOnFailureListener {
                    fusedLocationClient.lastLocation.addOnSuccessListener { lastLoc ->
                        if (lastLoc != null) {
                            viewModel.activateRealGpsMode(
                                lat = lastLoc.latitude,
                                lng = lastLoc.longitude,
                                speed = lastLoc.speed * 3.6f,
                                accuracy = lastLoc.accuracy
                            )
                        } else if (showToast) {
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar("Não foi possível obter o sinal GPS no momento.")
                            }
                        }
                    }
                }
        } catch (e: SecurityException) {
            // Handled
        }
    }

    // Continuous Real-time GPS Listener controlled by Accompanist Permission State
    DisposableEffect(anyLocationPermissionGranted) {
        if (!anyLocationPermissionGranted) {
            return@DisposableEffect onDispose { }
        }

        val locationRequest = LocationRequest.Builder(
            Priority.PRIORITY_HIGH_ACCURACY,
            3000L
        ).setMinUpdateDistanceMeters(2f)
         .setMinUpdateIntervalMillis(1500L)
         .build()

        val locationCallback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let { loc ->
                    viewModel.updateRealLocation(
                        lat = loc.latitude,
                        lng = loc.longitude,
                        speed = loc.speed * 3.6f,
                        accuracy = loc.accuracy
                    )
                }
            }
        }

        try {
            fusedLocationClient.requestLocationUpdates(
                locationRequest,
                locationCallback,
                Looper.getMainLooper()
            )
            fetchLocationNowAndActivate(showToast = false)
        } catch (e: SecurityException) {
            // Handled gracefully
        }

        onDispose {
            fusedLocationClient.removeLocationUpdates(locationCallback)
        }
    }

    // Reactively start real GPS tracking when Accompanist permissions are granted
    LaunchedEffect(anyLocationPermissionGranted) {
        if (anyLocationPermissionGranted) {
            fetchLocationNowAndActivate(showToast = false)
        }
    }

    // Automatically request permissions with educational rationale on initial launch
    LaunchedEffect(Unit) {
        if (!anyLocationPermissionGranted) {
            showRationaleDialog = true
        }
    }

    // Show status snackbar whenever message updates
    LaunchedEffect(state.statusMessage) {
        if (state.statusMessage.isNotBlank()) {
            snackbarHostState.showSnackbar(state.statusMessage)
        }
    }

    val unreadAlertsCount = state.alerts.count { !it.isRead }

    Scaffold(
        topBar = {
            if (currentTab != AppTab.ACCOUNT) {
                TopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(end = 4.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_app_logo),
                                contentDescription = "Ícone Familia Segura GPS",
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(RoundedCornerShape(6.dp))
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.app_name),
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    actions = {
                        // 1. Botão de Emergência (Guia de Telefones Úteis 190, 192, 193 e Coordenadas)
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                            shadowElevation = 2.dp,
                            modifier = Modifier
                                .clickable {
                                    showEmergencyGuideDialog = true
                                }
                                .testTag("top_emergency_guide_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Phone,
                                    contentDescription = "Guia de Telefones de Emergência",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Emergência",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        // 2. Botão SOS (DISPARO IMEDIATO DO ALERTA)
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = DangerCrimson,
                            shadowElevation = 6.dp,
                            modifier = Modifier
                                .clickable {
                                    viewModel.triggerSos()
                                }
                                .testTag("prominent_top_sos_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = "Disparo SOS Imediato com GPS",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "SOS",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                currentTab = if (currentTab == AppTab.ACCOUNT) AppTab.MAP else AppTab.ACCOUNT
                            },
                            modifier = Modifier.size(38.dp).testTag("top_account_button")
                        ) {
                            Icon(
                                imageVector = if (currentTab == AppTab.ACCOUNT) Icons.Filled.AccountCircle else Icons.Outlined.AccountCircle,
                                contentDescription = "Gerenciamento de Conta",
                                tint = if (currentTab == AppTab.ACCOUNT) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            }
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            if (currentTab != AppTab.ACCOUNT) {
                NavigationBar(
                    modifier = Modifier
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .testTag("main_navigation_bar"),
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 8.dp
                ) {
                // 1. MAP TAB
                NavigationBarItem(
                    selected = currentTab == AppTab.MAP,
                    onClick = { currentTab = AppTab.MAP },
                    icon = {
                        Icon(
                            if (currentTab == AppTab.MAP) Icons.Filled.Map else Icons.Outlined.Map,
                            contentDescription = stringResource(R.string.tab_map)
                        )
                    },
                    label = { Text(stringResource(R.string.tab_map), fontSize = 11.sp) },
                    modifier = Modifier.testTag("nav_map")
                )

                // 2. MEMBERS TAB
                NavigationBarItem(
                    selected = currentTab == AppTab.MEMBERS,
                    onClick = { currentTab = AppTab.MEMBERS },
                    icon = {
                        Icon(
                            if (currentTab == AppTab.MEMBERS) Icons.Filled.People else Icons.Outlined.People,
                            contentDescription = stringResource(R.string.tab_members)
                        )
                    },
                    label = { Text(stringResource(R.string.tab_members), fontSize = 11.sp) },
                    modifier = Modifier.testTag("nav_members")
                )

                // 3. CALENDAR TAB (AGENDA FAMILIAR)
                NavigationBarItem(
                    selected = currentTab == AppTab.CALENDAR,
                    onClick = { currentTab = AppTab.CALENDAR },
                    icon = {
                        Icon(
                            if (currentTab == AppTab.CALENDAR) Icons.Filled.CalendarMonth else Icons.Outlined.CalendarMonth,
                            contentDescription = stringResource(R.string.tab_calendar)
                        )
                    },
                    label = { Text(stringResource(R.string.tab_calendar), fontSize = 11.sp) },
                    modifier = Modifier.testTag("nav_calendar")
                )

                // 4. SAFE ZONES TAB
                NavigationBarItem(
                    selected = currentTab == AppTab.ZONES,
                    onClick = { currentTab = AppTab.ZONES },
                    icon = {
                        Icon(
                            if (currentTab == AppTab.ZONES) Icons.Filled.Shield else Icons.Outlined.Shield,
                            contentDescription = stringResource(R.string.tab_zones)
                        )
                    },
                    label = { Text(stringResource(R.string.tab_zones), fontSize = 11.sp) },
                    modifier = Modifier.testTag("nav_zones")
                )

                // 5. ALERTS TAB (WITH BADGE)
                NavigationBarItem(
                    selected = currentTab == AppTab.ALERTS,
                    onClick = { currentTab = AppTab.ALERTS },
                    icon = {
                        BadgedBox(
                            badge = {
                                if (unreadAlertsCount > 0) {
                                    Badge(containerColor = DangerCrimson) {
                                        Text(unreadAlertsCount.toString())
                                    }
                                }
                            }
                        ) {
                            Icon(
                                if (currentTab == AppTab.ALERTS) Icons.Filled.Notifications else Icons.Outlined.Notifications,
                                contentDescription = stringResource(R.string.tab_alerts)
                            )
                        }
                    },
                    label = { Text(stringResource(R.string.tab_alerts), fontSize = 11.sp) },
                    modifier = Modifier.testTag("nav_alerts")
                )
            }
        }
    },
    modifier = Modifier.fillMaxSize()
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (currentTab) {
                AppTab.MAP -> {
                    MapScreen(
                        state = state,
                        onSelectMember = { viewModel.selectMember(it) },
                        onTriggerSos = { viewModel.triggerSos() },
                        onToggleSimulation = { viewModel.toggleSimulation() },
                        onSetBatteryMode = { viewModel.setBatteryMode(it) },
                        onOpenAddZone = {
                            if (viewModel.canAddSafeZone()) showAddZoneDialog = true else showPaywall = true
                        },
                        onOpenMemberDetails = { member ->
                            viewModel.selectMember(member.id)
                            selectedSheetMember = member
                        },
                        onNavigateToAlerts = { currentTab = AppTab.ALERTS },
                        onRequestRealGps = {
                            if (anyLocationPermissionGranted) {
                                fetchLocationNowAndActivate(showToast = true)
                            } else {
                                if (locationPermissionsState.shouldShowRationale) {
                                    showRationaleDialog = true
                                } else if (hasRequestedPermissionsOnce) {
                                    showSettingsDialog = true
                                } else {
                                    hasRequestedPermissionsOnce = true
                                    locationPermissionsState.launchMultiplePermissionRequest()
                                }
                            }
                        },
                        onSwitchToDemo = {
                            viewModel.switchToDemoMode()
                        },
                        onRequestLocationUpdate = {
                            viewModel.requestLocationUpdate()
                        },
                        onOpenPaywall = {
                            showPaywall = true
                        },
                        isLocationPermissionGranted = anyLocationPermissionGranted,
                        shouldShowPermissionRationale = locationPermissionsState.shouldShowRationale,
                        onOpenAppSettings = {
                            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = Uri.fromParts("package", context.packageName, null)
                            }
                            context.startActivity(intent)
                        },
                        onToggleForegroundTracking = {
                            viewModel.toggleForegroundTracking()
                        },
                        onSetCustomLocation = { city, lat, lng ->
                            viewModel.setCustomLocation(city, lat, lng)
                        },
                        onResetDeviceGps = {
                            viewModel.clearCustomLocationOverride()
                        },
                        onOpenTemporaryShare = {
                            showTemporaryShareDialog = true
                        },
                        onStopTemporaryShare = {
                            viewModel.stopTemporaryShare()
                        },
                        onExtendTemporaryShare = { minutes ->
                            viewModel.extendTemporaryShare(minutes)
                        }
                    )
                }

                AppTab.MEMBERS -> {
                    MembersScreen(
                        state = state,
                        onOpenAddMember = {
                            if (viewModel.canAddMember()) showFamilyInviteDialog = true else showPaywall = true
                        },
                        onOpenMemberDetails = { member ->
                            viewModel.selectMember(member.id)
                            selectedSheetMember = member
                        },
                        onToggleGhostMode = { id, enabled -> viewModel.toggleGhostMode(id, enabled) },
                        onToggleGhostModeWithDuration = { id, enabled, hours ->
                            viewModel.toggleGhostMode(id, enabled, hours)
                        },
                        onDisableGhostModeByAdmin = { id ->
                            viewModel.disableGhostModeByAdmin(id)
                        },
                        onSendWarning = { id, msg ->
                            viewModel.sendAdminWarning(id, msg)
                        },
                        onSendSoundAlert = { id ->
                            viewModel.sendSoundAlert(id)
                        },
                        onSetMemberAdminRole = { id, isAdmin ->
                            viewModel.setMemberAdminRole(id, isAdmin)
                        },
                        onRemoveMember = { viewModel.removeMember(it) },
                        onSelectMemberOnMap = { memberId ->
                            viewModel.selectMember(memberId)
                            currentTab = AppTab.MAP
                        },
                        onAcceptInviteTest = { memberId ->
                            viewModel.acceptInviteAndConnectDevice(memberId)
                        },
                        onAddExtraMember = {
                            viewModel.addExtraMemberSlot()
                        },
                        onOpenQrScanner = { showQrScannerDialog = true },
                        onOpenJoinCodeDialog = { showFamilyInviteDialog = true }
                    )
                }

                AppTab.CALENDAR -> {
                    CalendarScreen(
                        state = state,
                        onOpenAddEvent = { showAddCalendarDialog = true },
                        onToggleCompleted = { id, completed -> viewModel.toggleCalendarEventCompleted(id, completed) },
                        onToggleReminder = { id, enabled -> viewModel.toggleEventReminder(id, enabled) },
                        onTriggerTestReminder = { event -> viewModel.triggerEventReminderAlert(event) },
                        onDeleteEvent = { viewModel.deleteCalendarEvent(it) }
                    )
                }

                AppTab.ZONES -> {
                    SafeZonesScreen(
                        state = state,
                        onOpenAddZone = {
                            if (viewModel.canAddSafeZone()) showAddZoneDialog = true else showPaywall = true
                        },
                        onDeleteZone = { viewModel.deleteSafeZone(it) }
                    )
                }

                AppTab.ALERTS -> {
                    AlertsScreen(
                        state = state,
                        onMarkAsRead = { viewModel.markAlertAsRead(it) },
                        onMarkAllAsRead = { viewModel.markAllAlertsAsRead() },
                        onClearAlerts = { viewModel.clearAlerts() },
                        onOpenEmergencyHub = { showEmergencyGuideDialog = true }
                    )
                }

                AppTab.ACCOUNT -> {
                    AccountScreen(
                        state = state,
                        onNavigateBack = { currentTab = AppTab.MAP },
                        onOpenPaywall = { showPaywall = true },
                        onCancelSubscriptionTesting = { viewModel.cancelSubscriptionForTesting() },
                        onRestorePurchases = { onResult ->
                            RevenueCatManager.restorePurchases(
                                onSuccess = { hasPremium ->
                                    val msg = if (hasPremium) "Compras restauradas: Plano Premium Ativo!"
                                    else "Nenhuma assinatura ativa encontrada."
                                    onResult(msg)
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(msg)
                                    }
                                },
                                onError = { err ->
                                    val msg = "Erro ao restaurar: $err"
                                    onResult(msg)
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(msg)
                                    }
                                }
                            )
                        },
                        onAddExtraMember = { viewModel.addExtraMemberSlot() },
                        onRemoveExtraMember = { viewModel.removeExtraMemberSlot() },
                        onSetHistoryRetention = { viewModel.setHistoryRetention(it) },
                        onClearDemoData = { viewModel.clearDemoData() },
                        onRestoreDemoData = { viewModel.restoreDemoData() },
                        onSignOut = onSignOut
                    )
                }
            }

            // Top SOS Emergency Banner if SOS is actively triggered
            if (state.isSosActive) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter),
                    color = DangerCrimson,
                    shadowElevation = 8.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "🚨 SOS ATIVO • Localização GPS enviada!",
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.sp
                            )
                            val userLat = state.realUserLocation?.first ?: -23.5632
                            val userLng = state.realUserLocation?.second ?: -46.6538
                            Text(
                                text = "Coordenadas (%.4f, %.4f) transmitidas para a família via Firebase Firestore".format(userLat, userLng),
                                color = Color.White.copy(alpha = 0.95f),
                                fontSize = 11.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = { viewModel.dismissSos() },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                            modifier = Modifier
                                .height(32.dp)
                                .testTag("dismiss_sos_button")
                        ) {
                            Text(
                                text = "Encerrar",
                                color = DangerCrimson,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }
    }

    val currentLoc = state.realUserLocation ?: (state.members.find { it.id == state.currentUserId }?.takeIf { it.latitude != 0.0 || it.longitude != 0.0 }?.let { it.latitude to it.longitude })

    // Guia de Telefones de Emergência (190, 192, 193), Envio de Coordenadas e SOS Discreto
    EmergencyGuideDialog(
        isOpen = showEmergencyGuideDialog,
        onConfirmSos = { viewModel.triggerSos() },
        onDismiss = { showEmergencyGuideDialog = false },
        currentLatitude = currentLoc?.first,
        currentLongitude = currentLoc?.second,
        emergencyShareText = viewModel.getEmergencyCoordinatesShareText(),
        isDiscreetHardwareSosEnabled = state.isDiscreetHardwareSosEnabled,
        onToggleDiscreetHardwareSos = { viewModel.toggleDiscreetHardwareSos(it) },
        onTestDiscreetHardwareSos = { viewModel.triggerSilentDiscreetSos() }
    )

    // Add Safe Zone Dialog
    AddSafeZoneDialog(
        isOpen = showAddZoneDialog,
        onSave = { name, category, lat, lng, radius, colorHex, alertEnter, alertExit ->
            viewModel.addSafeZone(name, category, lat, lng, radius, colorHex, alertEnter, alertExit)
        },
        onDismiss = { showAddZoneDialog = false }
    )

    // Family Invite Dialog (Gmail, QR Code, Join Group)
    FamilyInviteDialog(
        isOpen = showFamilyInviteDialog,
        familyGroup = state.familyGroup,
        onInviteEmail = { name, email, rel, role ->
            viewModel.inviteMemberByEmail(name, email, rel, role)
        },
        onJoinWithCode = { code ->
            viewModel.joinGroupWithCode(code)
        },
        onOpenQrScanner = { showQrScannerDialog = true },
        onDismiss = { showFamilyInviteDialog = false }
    )

    // Real-time Camera QR Code Scanner Dialog
    QrCodeScannerDialog(
        isOpen = showQrScannerDialog,
        onCodeScanned = { rawCode ->
            viewModel.parseAndJoinFamilyCode(rawCode)
        },
        onDismiss = { showQrScannerDialog = false }
    )

    // Add Shared Family Calendar Event Dialog
    AddCalendarEventDialog(
        isOpen = showAddCalendarDialog,
        members = state.members,
        safeZones = state.safeZones,
        onSave = { title, desc, dateMillis, timeString, endTimeString, recurrenceType, recurrenceDaysOfWeek, loc, zoneId, memberId, memberName, invitedMemberIds, invitedMemberNames, category, reminderEnabled, reminderMinutes ->
            viewModel.addCalendarEvent(
                title, desc, dateMillis, timeString, endTimeString, recurrenceType, recurrenceDaysOfWeek, loc, zoneId, memberId, memberName, invitedMemberIds, invitedMemberNames, category, reminderEnabled, reminderMinutes
            )
        },
        onDismiss = { showAddCalendarDialog = false }
    )

    // Temporary Live Location Sharing Dialog
    TemporaryShareDialog(
        isOpen = showTemporaryShareDialog,
        currentSession = state.temporaryShareSession,
        safeZones = state.safeZones,
        onStartShare = { duration, zone, customDest, lat, lng ->
            viewModel.startTemporaryShare(duration, zone, customDest, lat, lng)
            showTemporaryShareDialog = false
        },
        onStopShare = {
            viewModel.stopTemporaryShare()
            showTemporaryShareDialog = false
        },
        onExtendShare = { minutes ->
            viewModel.extendTemporaryShare(minutes)
        },
        onDismiss = { showTemporaryShareDialog = false }
    )

    // Member Details Bottom Sheet
    MemberDetailsSheet(
        member = selectedSheetMember,
        breadcrumbsCount = state.selectedBreadcrumbs.size,
        breadcrumbs = state.selectedBreadcrumbs,
        historyRetentionLabel = state.historyRetention.label,
        onToggleGhostMode = { enabled ->
            selectedSheetMember?.let { viewModel.toggleGhostMode(it.id, enabled) }
        },
        onToggleGhostModeWithDuration = { enabled, hours ->
            selectedSheetMember?.let { viewModel.toggleGhostMode(it.id, enabled, hours) }
        },
        onDisableGhostModeByAdmin = {
            selectedSheetMember?.let { viewModel.disableGhostModeByAdmin(it.id) }
        },
        onSendWarning = { msg ->
            selectedSheetMember?.let { viewModel.sendAdminWarning(it.id, msg) }
        },
        onSendSoundAlert = {
            selectedSheetMember?.let { viewModel.sendSoundAlert(it.id) }
        },
        onViewOnMap = {
            selectedSheetMember?.let { viewModel.selectMember(it.id) }
            currentTab = AppTab.MAP
        },
        isCurrentUserAdmin = state.isCurrentUserAdmin,
        currentUserId = state.currentUserId,
        onDismiss = { selectedSheetMember = null }
    )

    // Alerta Sonoro Ativo (Toca no Silencioso)
    if (state.isSoundAlertPlaying) {
        AlertDialog(
            onDismissRequest = { viewModel.stopSoundAlert() },
            icon = { Text("🔊", fontSize = 36.sp) },
            title = {
                Text(
                    text = "ALERTA SONORO DE EMERGÊNCIA",
                    fontWeight = FontWeight.ExtraBold,
                    color = DangerCrimson
                )
            },
            text = {
                Text(
                    text = "Um aviso sonoro prioritário foi disparado para ${state.activeSoundAlertTargetName ?: "Membro"}. O alarme está tocando no volume máximo (mesmo no modo silencioso) para chamar a atenção imediata.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.stopSoundAlert() },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerCrimson)
                ) {
                    Text("PARAR SOM DO ALARME", fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    // RevenueCat Paywall Bottom Sheet
    PaywallBottomSheet(
        isOpen = showPaywall,
        onDismiss = { showPaywall = false },
        onPurchaseSuccess = {
            coroutineScope.launch {
                snackbarHostState.showSnackbar("👑 Plano Família Segura Premium ativado com sucesso!")
            }
        }
    )

    // Accompanist Permissions: Rationale Dialog for Real-Time GPS
    if (showRationaleDialog) {
        AlertDialog(
            onDismissRequest = { showRationaleDialog = false },
            icon = {
                Icon(
                    Icons.Default.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(36.dp)
                )
            },
            title = {
                Text(
                    text = "Aviso de Segurança: Monitoramento Familiar",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                Column {
                    Text(
                        text = "Para que o Familia Segura GPS proteja você e sua família, precisamos de permissão para Localização e Notificações.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                    ) {
                        Text(
                            text = "⚠️ ATENÇÃO:\nSe você NEGAR estas permissões, o aplicativo NÃO conseguirá realizar o monitoramento da sua família de forma adequada:\n• O socorro de emergência (SOS) não enviará suas coordenadas exatas.\n• Os alertas de chegada e saída de Zonas Seguras (escola/casa) não funcionarão.\n• A sua localização não atualizará no mapa familiar.",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRationaleDialog = false
                        locationPermissionsState.launchMultiplePermissionRequest()
                    }
                ) {
                    Text("Entendi e Permitir Monitoramento", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRationaleDialog = false }) {
                    Text("Continuar Sem Monitoramento")
                }
            }
        )
    }

    // Dialog when permission has been permanently denied and requires App Settings
    if (showSettingsDialog) {
        AlertDialog(
            onDismissRequest = { showSettingsDialog = false },
            icon = {
                Icon(
                    Icons.Default.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(36.dp)
                )
            },
            title = {
                Text(
                    text = "⚠️ Monitoramento Familiar Desativado",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                Column {
                    Text(
                        text = "A permissão de localização precisa (ACCESS_FINE_LOCATION) foi negada no sistema.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                    ) {
                        Text(
                            text = "⚠️ CONSEQUÊNCIA:\nO monitoramento preventivo da sua família foi interrompido e o socorro de emergência SOS está indisponível. Para reativar, abra as configurações do celular e conceda o acesso à localização.",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSettingsDialog = false
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                        }
                        context.startActivity(intent)
                    }
                ) {
                    Text("Abrir Configurações", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSettingsDialog = false }) {
                    Text("Ficar Sem Monitoramento")
                }
            }
        )
    }

    // Dialog when device location services (GPS hardware) are turned off
    if (showGpsDisabledDialog) {
        AlertDialog(
            onDismissRequest = { showGpsDisabledDialog = false },
            icon = {
                Icon(
                    Icons.Default.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(32.dp)
                )
            },
            title = {
                Text(
                    text = "GPS do Aparelho Desativado",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                Text(
                    text = "Os serviços de localização do seu dispositivo estão desligados. Deseja abrir as configurações de localização para ativar o GPS?",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showGpsDisabledDialog = false
                        try {
                            context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                        } catch (e: Exception) {
                            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = Uri.fromParts("package", context.packageName, null)
                            }
                            context.startActivity(intent)
                        }
                    }
                ) {
                    Text("Ativar GPS")
                }
            },
            dismissButton = {
                TextButton(onClick = { showGpsDisabledDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}
