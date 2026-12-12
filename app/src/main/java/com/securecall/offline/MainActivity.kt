package com.securecall.offline

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.securecall.offline.data.repository.SecureCallRepository
import com.securecall.offline.localization.StringsProvider
import com.securecall.offline.model.CallPhase
import com.securecall.offline.model.PeerUser
import com.securecall.offline.ui.screens.ActiveCallOverlay
import com.securecall.offline.ui.screens.ContactsScreen
import com.securecall.offline.ui.screens.CreateAccountScreen
import com.securecall.offline.ui.screens.DialerScreen
import com.securecall.offline.ui.screens.HistoryScreen
import com.securecall.offline.ui.screens.HomeDashboardScreen
import com.securecall.offline.ui.screens.IncomingCallOverlay
import com.securecall.offline.ui.screens.LoadingScreen
import com.securecall.offline.ui.screens.LoginScreen
import com.securecall.offline.ui.screens.QrScannerOverlay
import com.securecall.offline.ui.screens.SettingsScreen
import com.securecall.offline.ui.screens.SplashScreen
import com.securecall.offline.ui.theme.CyanPulse
import com.securecall.offline.ui.theme.DeepSpace
import com.securecall.offline.ui.theme.ElectricBlue
import com.securecall.offline.ui.theme.MutedSilver
import com.securecall.offline.ui.theme.ObsidianBlack
import com.securecall.offline.ui.theme.PureWhite
import com.securecall.offline.ui.theme.SecureCallTheme
import com.securecall.offline.viewmodel.SecureCallViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private object SecureCallRoutes {
    const val HOME = "home"
    const val CONTACTS = "contacts"
    const val DIALER = "dialer"
    const val HISTORY = "history"
    const val SETTINGS = "settings"
}

private data class NavTabItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val badgeCount: Int = 0
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SecureCallTheme {
                SecureCallApp()
            }
        }
    }
}

@Composable
fun SecureCallApp(
    viewModel: SecureCallViewModel = viewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val prefsLoaded by viewModel.prefsLoaded.collectAsStateWithLifecycle()
    val userPrefs by viewModel.userPrefs.collectAsStateWithLifecycle()
    val role by viewModel.role.collectAsStateWithLifecycle()
    val connectionStatus by viewModel.connectionStatus.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val peers by viewModel.peers.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val qrPayload by viewModel.qrPayload.collectAsStateWithLifecycle()
    val qrBitmap by viewModel.qrBitmap.collectAsStateWithLifecycle()
    val discoveredHosts by viewModel.discoveredHosts.collectAsStateWithLifecycle()
    val wifiDirectPeers by viewModel.wifiDirectPeers.collectAsStateWithLifecycle()
    val wifiDirectStatus by viewModel.wifiDirectStatus.collectAsStateWithLifecycle()
    val localHotspotCredentials by viewModel.localHotspotCredentials.collectAsStateWithLifecycle()
    val isScanning by viewModel.isScanning.collectAsStateWithLifecycle()
    val activeCall by viewModel.activeCall.collectAsStateWithLifecycle()
    val callHistory by viewModel.callHistory.collectAsStateWithLifecycle()
    val nicknamesMap by viewModel.nicknamesMap.collectAsStateWithLifecycle()

    val strings = remember(userPrefs.language) { StringsProvider.get(userPrefs.language) }

    var showSplash by rememberSaveable { mutableStateOf(true) }
    var authScreenOverride by rememberSaveable { mutableStateOf<String?>(null) }
    var showQrScanner by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(900L)
        showSplash = false
    }

    fun showNotice(message: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    // Microphone permission flow before calling or accepting
    var pendingAudioAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            pendingAudioAction?.invoke()
        } else {
            showNotice(strings.micPermissionRequired)
        }
        pendingAudioAction = null
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    fun ensureNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    fun runWithMicPermission(action: () -> Unit) {
        val hasMic = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasMic) {
            action()
        } else {
            pendingAudioAction = action
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun placeVoiceCall(peer: PeerUser) {
        ensureNotificationPermissionIfNeeded()
        runWithMicPermission {
            viewModel.startVoiceCall(peer)
        }
    }

    // 1. Splash Screen
    if (showSplash) {
        SplashScreen(strings = strings)
        return
    }

    // 2. Loading Screen
    if (!prefsLoaded) {
        LoadingScreen(strings = strings)
        return
    }

    // 3 & 4. Create Account / Login Flow
    if (!userPrefs.isLoggedIn || !userPrefs.hasAccount) {
        val showLogin = when (authScreenOverride) {
            "login" -> true
            "create" -> false
            else -> userPrefs.hasAccount
        }

        if (showLogin) {
            BackHandler(enabled = authScreenOverride == "login" && !userPrefs.hasAccount) {
                authScreenOverride = null
            }
            LoginScreen(
                prefs = userPrefs,
                strings = strings,
                onLoginSaved = {
                    viewModel.loginWithSavedAccount()
                    authScreenOverride = null
                },
                onLoginWithCredentials = { name, phone ->
                    val ok = viewModel.loginWithInputs(name, phone)
                    if (ok) authScreenOverride = null
                    ok
                },
                onNavigateToCreateAccount = { authScreenOverride = "create" },
                onSelectLanguage = { viewModel.setLanguage(it) }
            )
        } else {
            BackHandler(enabled = userPrefs.hasAccount) {
                authScreenOverride = "login"
            }
            CreateAccountScreen(
                prefs = userPrefs,
                strings = strings,
                canNavigateBackToLogin = userPrefs.hasAccount,
                onCreateAccount = { name, phone ->
                    viewModel.createAccount(name, phone)
                    authScreenOverride = null
                },
                onNavigateToLogin = { authScreenOverride = "login" },
                onSelectLanguage = { viewModel.setLanguage(it) }
            )
        }
        return
    }

    // Main App Navigation Shell
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: SecureCallRoutes.HOME

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val peerCountExcludingSelf = remember(peers) { peers.count { !it.isSelf } }
    val navItems = remember(strings, peerCountExcludingSelf) {
        listOf(
            NavTabItem(SecureCallRoutes.HOME, strings.navHome, Icons.Rounded.Home),
            NavTabItem(
                SecureCallRoutes.CONTACTS,
                strings.navContacts,
                Icons.Rounded.Groups,
                badgeCount = peerCountExcludingSelf
            ),
            NavTabItem(SecureCallRoutes.DIALER, strings.navDialer, Icons.Rounded.Dialpad),
            NavTabItem(SecureCallRoutes.HISTORY, strings.navHistory, Icons.Rounded.History),
            NavTabItem(SecureCallRoutes.SETTINGS, strings.navSettings, Icons.Rounded.Settings)
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = ObsidianBlack,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = DeepSpace,
                            tonalElevation = 0.dp,
                            modifier = Modifier.navigationBarsPadding()
                        ) {
                            navItems.forEach { item ->
                                val selected = currentRoute == item.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToTab(item.route) },
                                    icon = {
                                        NavTabIcon(item = item)
                                    },
                                    label = {
                                        Text(
                                            text = item.label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = CyanPulse,
                                        selectedTextColor = PureWhite,
                                        unselectedIconColor = MutedSilver,
                                        unselectedTextColor = MutedSilver,
                                        indicatorColor = ElectricBlue.copy(alpha = 0.22f)
                                    ),
                                    modifier = Modifier.testTag("nav_tab_${item.route}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = DeepSpace,
                            modifier = Modifier
                                .fillMaxHeight()
                                .statusBarsPadding()
                        ) {
                            navItems.forEach { item ->
                                val selected = currentRoute == item.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateToTab(item.route) },
                                    icon = { NavTabIcon(item = item) },
                                    label = {
                                        Text(
                                            text = item.label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = CyanPulse,
                                        selectedTextColor = PureWhite,
                                        unselectedIconColor = MutedSilver,
                                        unselectedTextColor = MutedSilver,
                                        indicatorColor = ElectricBlue.copy(alpha = 0.22f)
                                    ),
                                    modifier = Modifier.testTag("nav_rail_${item.route}")
                                )
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = SecureCallRoutes.HOME,
                        modifier = Modifier.weight(1f)
                    ) {
                        composable(SecureCallRoutes.HOME) {
                            HomeDashboardScreen(
                                prefs = userPrefs,
                                role = role,
                                connectionStatus = connectionStatus,
                                statusMessage = statusMessage,
                                connectedPeerCount = peers.size,
                                qrPayload = qrPayload,
                                qrBitmap = qrBitmap,
                                discoveredHosts = discoveredHosts,
                                wifiDirectPeers = wifiDirectPeers,
                                wifiDirectStatus = wifiDirectStatus,
                                localHotspotCredentials = localHotspotCredentials,
                                isScanning = isScanning,
                                strings = strings,
                                onSelectLanguage = { viewModel.setLanguage(it) },
                                onNavigateContacts = { navigateToTab(SecureCallRoutes.CONTACTS) },
                                onNavigateDialer = { navigateToTab(SecureCallRoutes.DIALER) },
                                onNavigateHistory = { navigateToTab(SecureCallRoutes.HISTORY) },
                                onNavigateSettings = { navigateToTab(SecureCallRoutes.SETTINGS) },
                                onStartHost = {
                                    ensureNotificationPermissionIfNeeded()
                                    viewModel.startHostSession()
                                },
                                onStartLocalAp = {
                                    viewModel.startLocalOnlyHotspot { notice -> showNotice(notice) }
                                },
                                onCreateWifiDirectGroup = {
                                    viewModel.createWifiDirectGroup { notice -> showNotice(notice) }
                                },
                                onOpenQrScanner = { showQrScanner = true },
                                onScanNearby = { viewModel.scanNearbyHosts() },
                                onDiscoverWifiDirect = { viewModel.discoverWifiDirectPeers() },
                                onConnectWifiDirectPeer = { addr -> viewModel.connectWifiDirectPeer(addr) },
                                onRejectWifiDirectPeer = { viewModel.cancelWifiDirectConnect() },
                                onJoinHost = { host ->
                                    ensureNotificationPermissionIfNeeded()
                                    viewModel.joinDiscoveredHost(host)
                                    navigateToTab(SecureCallRoutes.CONTACTS)
                                },
                                onJoinManualAddress = { raw ->
                                    ensureNotificationPermissionIfNeeded()
                                    if (viewModel.joinByQrOrAddress(raw)) {
                                        navigateToTab(SecureCallRoutes.CONTACTS)
                                    } else {
                                        showNotice("Invalid IP/QR format. Expected e.g. 192.168.43.1:8989")
                                    }
                                },
                                onEndSession = { viewModel.endOrLeaveSession() }
                            )
                        }

                        composable(SecureCallRoutes.CONTACTS) {
                            ContactsScreen(
                                role = role,
                                peers = peers,
                                chatMessages = chatMessages,
                                nicknamesMap = nicknamesMap,
                                qrPayload = qrPayload,
                                qrBitmap = qrBitmap,
                                strings = strings,
                                onCallPeer = { peer -> placeVoiceCall(peer) },
                                onKickPeer = { peerId -> viewModel.kickPeer(peerId) },
                                onEndOrLeaveSession = { viewModel.endOrLeaveSession() },
                                onSendChatMessage = { text, dmPeerId ->
                                    viewModel.sendChatMessage(text, dmPeerId)
                                },
                                onSaveNickname = { peerName, nickname ->
                                    viewModel.saveNickname(peerName, nickname)
                                },
                                onGoToHome = { navigateToTab(SecureCallRoutes.HOME) }
                            )
                        }

                        composable(SecureCallRoutes.DIALER) {
                            DialerScreen(
                                peers = peers,
                                nicknamesMap = nicknamesMap,
                                strings = strings,
                                onCallPeer = { peer -> placeVoiceCall(peer) },
                                onFindPeerByNumber = { query -> viewModel.findConnectedPeerByNumberOrName(query) },
                                onNoMatchNotice = { msg -> showNotice(msg) }
                            )
                        }

                        composable(SecureCallRoutes.HISTORY) {
                            HistoryScreen(
                                history = callHistory,
                                strings = strings,
                                onDeleteItem = { id -> viewModel.deleteCallHistoryItem(id) },
                                onClearAll = { viewModel.clearCallHistory() }
                            )
                        }

                        composable(SecureCallRoutes.SETTINGS) {
                            SettingsScreen(
                                prefs = userPrefs,
                                strings = strings,
                                onSelectLanguage = { viewModel.setLanguage(it) },
                                onToggleSharePhone = { viewModel.setSharePhoneWithPeers(it) },
                                onToggleBatteryOpt = { viewModel.setBatteryOptimization(it) },
                                onToggleRingtone = { viewModel.setRingtoneEnabled(it) },
                                onToggleVibration = { viewModel.setVibrationEnabled(it) },
                                onToggleNoiseSuppression = { viewModel.setNoiseSuppressionEnabled(it) },
                                onToggleDefaultSpeaker = { viewModel.setDefaultSpeakerOn(it) },
                                onLogout = { viewModel.logout() },
                                onDeleteAccount = { viewModel.deleteAccount() }
                            )
                        }
                    }
                }
            }
        }

        // QR Code Scanner Overlay
        if (showQrScanner) {
            QrScannerOverlay(
                strings = strings,
                onQrDetected = { rawQr ->
                    showQrScanner = false
                    ensureNotificationPermissionIfNeeded()
                    if (viewModel.joinByQrOrAddress(rawQr)) {
                        navigateToTab(SecureCallRoutes.CONTACTS)
                    } else {
                        showNotice("Unrecognized SecureCall QR payload")
                    }
                },
                onClose = { showQrScanner = false }
            )
        }

        // Full-Screen Incoming Call Overlay
        if (activeCall.phase == CallPhase.INCOMING_RINGING) {
            val nick = nicknamesMap[SecureCallRepository.normalizePeerKey(activeCall.peerName)]
            IncomingCallOverlay(
                callState = activeCall,
                nickname = nick,
                strings = strings,
                lowBatteryMode = userPrefs.batteryOptimizationMode,
                onAccept = {
                    runWithMicPermission {
                        viewModel.acceptIncomingCall()
                    }
                },
                onReject = { viewModel.rejectIncomingCall() }
            )
        }

        // Full-Screen Active / Outgoing Call Overlay
        if (activeCall.phase == CallPhase.OUTGOING_RINGING || activeCall.phase == CallPhase.ACTIVE) {
            val nick = nicknamesMap[SecureCallRepository.normalizePeerKey(activeCall.peerName)]
            ActiveCallOverlay(
                callState = activeCall,
                nickname = nick,
                strings = strings,
                onToggleMute = { viewModel.toggleMute() },
                onToggleSpeaker = { viewModel.toggleSpeaker() },
                onEndCall = { viewModel.endCurrentCall() }
            )
        }
    }
}

@Composable
private fun NavTabIcon(item: NavTabItem) {
    if (item.badgeCount > 0) {
        BadgedBox(
            badge = {
                Badge(containerColor = ElectricBlue, contentColor = PureWhite) {
                    Text(item.badgeCount.toString())
                }
            }
        ) {
            Icon(imageVector = item.icon, contentDescription = item.label)
        }
    } else {
        Icon(imageVector = item.icon, contentDescription = item.label)
    }
}
