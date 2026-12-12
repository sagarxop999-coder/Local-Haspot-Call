package com.securecall.offline.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SettingsInputAntenna
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.securecall.offline.localization.AppStrings
import com.securecall.offline.model.AppLanguage
import com.securecall.offline.model.ConnectionStatus
import com.securecall.offline.model.DiscoveredHost
import com.securecall.offline.model.QrSessionPayload
import com.securecall.offline.model.SessionRole
import com.securecall.offline.model.UserProfilePrefs
import com.securecall.offline.model.WifiDirectPeer
import com.securecall.offline.ui.components.ConnectionStatusBadge
import com.securecall.offline.ui.components.HostQrShareCard
import com.securecall.offline.ui.components.SecureCallLogoMark
import com.securecall.offline.ui.components.SecureCallWordmark
import com.securecall.offline.ui.theme.AlertAmber
import com.securecall.offline.ui.theme.BorderSlate
import com.securecall.offline.ui.theme.CardSlate
import com.securecall.offline.ui.theme.CyanPulse
import com.securecall.offline.ui.theme.DangerCrimson
import com.securecall.offline.ui.theme.DeepSpace
import com.securecall.offline.ui.theme.ElectricBlue
import com.securecall.offline.ui.theme.ElevatedSlate
import com.securecall.offline.ui.theme.EncryptedEmerald
import com.securecall.offline.ui.theme.MutedSilver
import com.securecall.offline.ui.theme.NeonPurple
import com.securecall.offline.ui.theme.ObsidianBlack
import com.securecall.offline.ui.theme.PureWhite

@Composable
fun HomeDashboardScreen(
    prefs: UserProfilePrefs,
    role: SessionRole,
    connectionStatus: ConnectionStatus,
    statusMessage: String?,
    connectedPeerCount: Int,
    qrPayload: QrSessionPayload?,
    qrBitmap: Bitmap?,
    discoveredHosts: List<DiscoveredHost>,
    wifiDirectPeers: List<WifiDirectPeer>,
    wifiDirectStatus: String?,
    localHotspotCredentials: Pair<String, String>?,
    isScanning: Boolean,
    strings: AppStrings,
    onSelectLanguage: (AppLanguage) -> Unit,
    onNavigateContacts: () -> Unit,
    onNavigateDialer: () -> Unit,
    onNavigateHistory: () -> Unit,
    onNavigateSettings: () -> Unit,
    onStartHost: () -> Unit,
    onStartLocalAp: () -> Unit,
    onCreateWifiDirectGroup: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onScanNearby: () -> Unit,
    onDiscoverWifiDirect: () -> Unit,
    onConnectWifiDirectPeer: (String) -> Unit,
    onRejectWifiDirectPeer: () -> Unit,
    onJoinHost: (DiscoveredHost) -> Unit,
    onJoinManualAddress: (String) -> Unit,
    onEndSession: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var manualIpInput by rememberSaveable { mutableStateOf("") }
    var pendingP2pRequest by remember { mutableStateOf<WifiDirectPeer?>(null) }

    val nearbyPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.NEARBY_WIFI_DEVICES
    } else {
        Manifest.permission.ACCESS_FINE_LOCATION
    }

    var pendingNearbyAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val nearbyPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) pendingNearbyAction?.invoke()
        pendingNearbyAction = null
    }

    fun runWithNearbyPermission(action: () -> Unit) {
        val hasPerm = ContextCompat.checkSelfPermission(context, nearbyPermission) ==
            PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            action()
        } else {
            pendingNearbyAction = action
            nearbyPermissionLauncher.launch(nearbyPermission)
        }
    }

    if (pendingP2pRequest != null) {
        val target = pendingP2pRequest!!
        AlertDialog(
            onDismissRequest = { pendingP2pRequest = null },
            containerColor = CardSlate,
            title = { Text(strings.wifiDirectRequestTitle, color = PureWhite) },
            text = {
                Text(
                    text = strings.wifiDirectRequestBody.format(target.deviceName),
                    color = MutedSilver
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onConnectWifiDirectPeer(target.deviceAddress)
                        pendingP2pRequest = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EncryptedEmerald)
                ) {
                    Text(strings.acceptRequest)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        onRejectWifiDirectPeer()
                        pendingP2pRequest = null
                    }
                ) {
                    Text(strings.rejectRequest, color = DangerCrimson)
                }
            }
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBlack),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Hero Header + Language Switcher + Logo
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.large)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF100E2B), DeepSpace, ObsidianBlack)
                            )
                        )
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ConnectionStatusBadge(
                            status = connectionStatus,
                            strings = strings,
                            lowBatteryMode = prefs.batteryOptimizationMode,
                            modifier = Modifier.testTag("connection_status_badge")
                        )
                        LanguageTogglePill(
                            selected = prefs.language,
                            onSelect = onSelectLanguage
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SecureCallLogoMark(size = 56.dp)
                        Column {
                            SecureCallWordmark(fontSize = 26.sp)
                            Text(
                                text = strings.tagline,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedSilver
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Glass User Profile Card
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = CardSlate.copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, NeonPurple.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val name = prefs.displayName.ifBlank { "SecureCall User" }
                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(ElectricBlue, NeonPurple))),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = name.firstOrNull()?.uppercaseChar()?.toString() ?: "S",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = PureWhite,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PureWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (prefs.selfPhoneNumber.isNotBlank()) {
                                    Text(
                                        text = prefs.selfPhoneNumber,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MutedSilver
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    val isOnline = role != SessionRole.NONE
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(if (isOnline) EncryptedEmerald else MutedSilver)
                                    )
                                    Text(
                                        text = if (isOnline) {
                                            "${strings.onlineLabel} • $connectedPeerCount"
                                        } else {
                                            strings.offlineLabel
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isOnline) EncryptedEmerald else MutedSilver
                                    )
                                }
                            }
                            if (role != SessionRole.NONE) {
                                FilledTonalButton(
                                    onClick = onEndSession,
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = DangerCrimson.copy(alpha = 0.2f),
                                        contentColor = DangerCrimson
                                    ),
                                    modifier = Modifier.testTag("home_disconnect_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PowerSettingsNew,
                                        contentDescription = strings.disconnectButton,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(strings.disconnectButton, maxLines = 1)
                                }
                            }
                        }
                    }

                    if (!statusMessage.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ElevatedSlate,
                            border = BorderStroke(1.dp, BorderSlate)
                        ) {
                            Text(
                                text = statusMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = PureWhite,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            // 2x2 Vibrant Action Tiles (matching mockup Home Dashboard)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DashboardTile(
                            title = strings.navContacts,
                            icon = Icons.Rounded.Groups,
                            gradient = listOf(ElectricBlue, Color(0xFF1E40AF)),
                            onClick = onNavigateContacts,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tile_contacts")
                        )
                        DashboardTile(
                            title = strings.navDialer,
                            icon = Icons.Rounded.Dialpad,
                            gradient = listOf(NeonPurple, Color(0xFF6D28D9)),
                            onClick = onNavigateDialer,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tile_dialer")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DashboardTile(
                            title = strings.navHistory,
                            icon = Icons.Rounded.History,
                            gradient = listOf(EncryptedEmerald, Color(0xFF047857)),
                            onClick = onNavigateHistory,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tile_history")
                        )
                        DashboardTile(
                            title = strings.navSettings,
                            icon = Icons.Rounded.Settings,
                            gradient = listOf(AlertAmber, Color(0xFFC2410C)),
                            onClick = onNavigateSettings,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tile_settings")
                        )
                    }
                }
            }

            // Active Host QR Card
            if (role == SessionRole.HOST && qrPayload != null) {
                item {
                    HostQrShareCard(
                        payload = qrPayload,
                        qrBitmap = qrBitmap,
                        strings = strings
                    )
                }
            }

            // A. Wi-Fi Hotspot Host Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = CardSlate),
                    border = BorderStroke(1.dp, NeonPurple.copy(alpha = 0.4f)),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.WifiTethering, contentDescription = null, tint = NeonPurple)
                            Text(
                                text = strings.hostModeTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = PureWhite
                            )
                        }
                        Text(
                            text = strings.hostModeDesc,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedSilver
                        )

                        if (localHotspotCredentials != null) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ElevatedSlate
                            ) {
                                Text(
                                    text = "Local AP: ${localHotspotCredentials.first}  |  Pass: ${localHotspotCredentials.second}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CyanPulse,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    try {
                                        context.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS))
                                    } catch (_: Exception) {
                                    }
                                },
                                border = BorderStroke(1.dp, BorderSlate),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("open_hotspot_settings_button")
                            ) {
                                Icon(Icons.Rounded.SettingsInputAntenna, null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.openHotspotSettings, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { runWithNearbyPermission { onStartLocalAp() } },
                                border = BorderStroke(1.dp, BorderSlate),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("start_local_ap_button")
                            ) {
                                Icon(Icons.Rounded.Router, null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.startLocalHotspot, maxLines = 1)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { if (role == SessionRole.HOST) onEndSession() else onStartHost() },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (role == SessionRole.HOST) DangerCrimson else NeonPurple
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("start_host_session_button")
                            ) {
                                Icon(Icons.Rounded.QrCode2, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    if (role == SessionRole.HOST) strings.endSessionButton else strings.startHostSession,
                                    maxLines = 1
                                )
                            }
                            FilledTonalButton(
                                onClick = { runWithNearbyPermission { onCreateWifiDirectGroup() } },
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = ElevatedSlate,
                                    contentColor = PureWhite
                                ),
                                modifier = Modifier
                                    .height(50.dp)
                                    .testTag("wifi_direct_host_button")
                            ) {
                                Text(strings.createWifiDirectGroup, maxLines = 1)
                            }
                        }
                    }
                }
            }

            // B. Join Hotspot / Wi-Fi Direct Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = CardSlate),
                    border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.4f)),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Radar, contentDescription = null, tint = ElectricBlue)
                            Text(
                                text = strings.joinModeTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = PureWhite
                            )
                        }
                        Text(
                            text = strings.joinModeDesc,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedSilver
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onOpenQrScanner,
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("scan_qr_button")
                            ) {
                                Icon(Icons.Rounded.QrCodeScanner, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.scanQrCode, maxLines = 1)
                            }
                            FilledTonalButton(
                                onClick = onScanNearby,
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = ElevatedSlate,
                                    contentColor = CyanPulse
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("scan_nearby_button")
                            ) {
                                Icon(Icons.Rounded.Wifi, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.scanNearbyHosts, maxLines = 1)
                            }
                        }

                        if (isScanning) {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth(),
                                color = CyanPulse,
                                trackColor = ElevatedSlate
                            )
                            Text(
                                text = strings.scanningNearby,
                                style = MaterialTheme.typography.labelMedium,
                                color = CyanPulse
                            )
                        }

                        if (discoveredHosts.isEmpty()) {
                            Text(
                                text = strings.noNearbyHosts,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedSilver
                            )
                        } else {
                            discoveredHosts.forEach { host ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = ElevatedSlate,
                                    border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.5f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onJoinHost(host) }
                                        .testTag("discovered_host_${host.ipAddress}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(Icons.Rounded.CellTower, null, tint = CyanPulse)
                                            Column {
                                                Text(host.hostName, style = MaterialTheme.typography.titleMedium, color = PureWhite)
                                                Text("${host.ipAddress}:${host.port}", style = MaterialTheme.typography.labelMedium, color = MutedSilver)
                                            }
                                        }
                                        Icon(Icons.Rounded.Lock, strings.encryptedTag, tint = EncryptedEmerald, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = manualIpInput,
                                onValueChange = { manualIpInput = it },
                                label = { Text(strings.manualIpLabel) },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = ElectricBlue,
                                    unfocusedBorderColor = BorderSlate,
                                    focusedLabelColor = CyanPulse,
                                    unfocusedLabelColor = MutedSilver,
                                    focusedTextColor = PureWhite,
                                    unfocusedTextColor = PureWhite
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("manual_ip_input")
                            )
                            Button(
                                onClick = { onJoinManualAddress(manualIpInput) },
                                enabled = manualIpInput.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                                modifier = Modifier
                                    .height(54.dp)
                                    .testTag("manual_join_button")
                            ) {
                                Text(strings.joinByIpButton)
                            }
                        }

                        // Wi-Fi Direct Peers with Accept / Reject Request Dialog
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = strings.wifiDirectPeersTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = PureWhite
                            )
                            OutlinedButton(
                                onClick = { runWithNearbyPermission { onDiscoverWifiDirect() } },
                                border = BorderStroke(1.dp, BorderSlate),
                                modifier = Modifier
                                    .height(42.dp)
                                    .testTag("discover_wifi_direct_button")
                            ) {
                                Text(strings.discoverWifiDirect)
                            }
                        }

                        if (!wifiDirectStatus.isNullOrBlank()) {
                            Text(wifiDirectStatus, style = MaterialTheme.typography.labelMedium, color = MutedSilver)
                        }

                        wifiDirectPeers.forEach { p2p ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = DeepSpace,
                                border = BorderStroke(1.dp, BorderSlate),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { pendingP2pRequest = p2p }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(p2p.deviceName, style = MaterialTheme.typography.titleMedium, color = PureWhite)
                                        Text(p2p.deviceAddress, style = MaterialTheme.typography.labelSmall, color = MutedSilver)
                                    }
                                    Text(
                                        text = p2p.statusLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (p2p.isConnected) EncryptedEmerald else CyanPulse
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardTile(
    title: String,
    icon: ImageVector,
    gradient: List<Color>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.14f)),
        modifier = modifier
            .height(92.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(gradient))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.Start
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = PureWhite,
                modifier = Modifier.size(28.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = PureWhite,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
