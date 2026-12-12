package com.securecall.offline.ui.screens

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallMissed
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.securecall.offline.data.local.CallHistoryEntity
import com.securecall.offline.localization.AppStrings
import com.securecall.offline.model.AppLanguage
import com.securecall.offline.model.CallDirection
import com.securecall.offline.model.UserProfilePrefs
import com.securecall.offline.ui.theme.BorderSlate
import com.securecall.offline.ui.theme.CardSlate
import com.securecall.offline.ui.theme.CyanPulse
import com.securecall.offline.ui.theme.DangerCrimson
import com.securecall.offline.ui.theme.DeepSpace
import com.securecall.offline.ui.theme.ElectricBlue
import com.securecall.offline.ui.theme.EncryptedEmerald
import com.securecall.offline.ui.theme.MutedSilver
import com.securecall.offline.ui.theme.NeonPurple
import com.securecall.offline.ui.theme.ObsidianBlack
import com.securecall.offline.ui.theme.PureWhite
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
    history: List<CallHistoryEntity>,
    strings: AppStrings,
    onDeleteItem: (Long) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBlack),
        contentAlignment = Alignment.TopCenter
    ) {
        if (history.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 500.dp)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = CircleShape,
                    color = CardSlate,
                    border = BorderStroke(1.dp, BorderSlate),
                    modifier = Modifier.size(84.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.History, null, tint = MutedSilver, modifier = Modifier.size(38.dp))
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(strings.noCallHistoryTitle, style = MaterialTheme.typography.titleLarge, color = PureWhite)
                Spacer(modifier = Modifier.height(8.dp))
                Text(strings.noCallHistoryDesc, style = MaterialTheme.typography.bodyMedium, color = MutedSilver)
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.callHistoryTitle, style = MaterialTheme.typography.titleLarge, color = PureWhite)
                        TextButton(
                            onClick = onClearAll,
                            modifier = Modifier.testTag("clear_history_button")
                        ) {
                            Text(strings.clearHistory, color = DangerCrimson)
                        }
                    }
                }

                items(history, key = { it.id }) { item ->
                    CallHistoryCard(
                        item = item,
                        strings = strings,
                        onDelete = { onDeleteItem(item.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun CallHistoryCard(
    item: CallHistoryEntity,
    strings: AppStrings,
    onDelete: () -> Unit
) {
    val direction = runCatching { CallDirection.valueOf(item.direction) }
        .getOrDefault(CallDirection.OUTGOING)
    val (icon, tint, dirText) = when (direction) {
        CallDirection.OUTGOING -> Triple(Icons.AutoMirrored.Rounded.CallMade, CyanPulse, strings.outgoingLabel)
        CallDirection.INCOMING -> Triple(Icons.AutoMirrored.Rounded.CallReceived, EncryptedEmerald, strings.incomingLabel)
        CallDirection.MISSED -> Triple(Icons.AutoMirrored.Rounded.CallMissed, DangerCrimson, strings.missedLabel)
    }

    val formattedTime = remember(item.timestampMillis) {
        SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault()).format(Date(item.timestampMillis))
    }
    val mins = item.durationSeconds / 60
    val secs = item.durationSeconds % 60
    val durationText = "%02d:%02d".format(mins, secs)

    Card(
        colors = CardDefaults.cardColors(containerColor = CardSlate),
        border = BorderStroke(1.dp, BorderSlate),
        shape = MaterialTheme.shapes.medium
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = tint.copy(alpha = 0.14f),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(imageVector = icon, contentDescription = dirText, tint = tint)
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                val title = item.peerNickname.ifBlank { item.peerDisplayName }
                Text(title, style = MaterialTheme.typography.titleMedium, color = PureWhite)
                Text("$dirText • $durationText • $formattedTime", style = MaterialTheme.typography.bodyMedium, color = MutedSilver)
            }
            if (item.wasEncrypted) {
                Icon(Icons.Rounded.Lock, strings.encryptedTag, tint = EncryptedEmerald, modifier = Modifier.size(16.dp))
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(44.dp)) {
                Icon(Icons.Rounded.DeleteOutline, "Delete", tint = MutedSilver)
            }
        }
    }
}

@Composable
fun SettingsScreen(
    prefs: UserProfilePrefs,
    strings: AppStrings,
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleSharePhone: (Boolean) -> Unit,
    onToggleBatteryOpt: (Boolean) -> Unit,
    onToggleRingtone: (Boolean) -> Unit,
    onToggleVibration: (Boolean) -> Unit,
    onToggleNoiseSuppression: (Boolean) -> Unit,
    onToggleDefaultSpeaker: (Boolean) -> Unit,
    onLogout: () -> Unit,
    onDeleteAccount: () -> Unit,
    modifier: Modifier = Modifier
) {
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
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(strings.settingsTitle, style = MaterialTheme.typography.headlineMedium, color = PureWhite)
            }

            // Language Switcher
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = CardSlate),
                    border = BorderStroke(1.dp, BorderSlate),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Language, null, tint = CyanPulse)
                            Text(strings.languageSection, style = MaterialTheme.typography.titleMedium, color = PureWhite)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            AppLanguage.entries.forEach { lang ->
                                val selected = prefs.language == lang
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectLanguage(lang) },
                                    label = { Text(lang.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ElectricBlue,
                                        selectedLabelColor = PureWhite,
                                        containerColor = DeepSpace,
                                        labelColor = MutedSilver
                                    ),
                                    modifier = Modifier.testTag("lang_chip_${lang.code}")
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.DarkMode, null, tint = NeonPurple, modifier = Modifier.size(18.dp))
                            Text("${strings.themeSection}: ${strings.darkThemeActive}", style = MaterialTheme.typography.bodyMedium, color = MutedSilver)
                        }
                    }
                }
            }

            // Sound, Microphone & Speaker Settings
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = CardSlate),
                    border = BorderStroke(1.dp, BorderSlate),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, tint = CyanPulse)
                            Text(strings.soundSettingsSection, style = MaterialTheme.typography.titleMedium, color = PureWhite)
                        }
                        SettingsSwitchRow(
                            title = strings.ringtoneToggleTitle,
                            subtitle = null,
                            checked = prefs.ringtoneEnabled,
                            onCheckedChange = onToggleRingtone,
                            testTag = "ringtone_switch"
                        )
                        SettingsSwitchRow(
                            title = strings.vibrationToggleTitle,
                            subtitle = null,
                            checked = prefs.vibrationEnabled,
                            onCheckedChange = onToggleVibration,
                            testTag = "vibration_switch"
                        )
                        SettingsSwitchRow(
                            title = strings.micNoiseSuppressionTitle,
                            subtitle = strings.micNoiseSuppressionDesc,
                            checked = prefs.noiseSuppressionEnabled,
                            onCheckedChange = onToggleNoiseSuppression,
                            testTag = "noise_suppression_switch"
                        )
                        SettingsSwitchRow(
                            title = strings.defaultSpeakerTitle,
                            subtitle = strings.defaultSpeakerDesc,
                            checked = prefs.defaultSpeakerOn,
                            onCheckedChange = onToggleDefaultSpeaker,
                            testTag = "default_speaker_switch"
                        )
                    }
                }
            }

            // Privacy Toggle
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = CardSlate),
                    border = BorderStroke(1.dp, BorderSlate),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Security, null, tint = EncryptedEmerald)
                            Text(strings.privacySection, style = MaterialTheme.typography.titleMedium, color = PureWhite)
                        }
                        SettingsSwitchRow(
                            title = strings.sharePhoneToggleTitle,
                            subtitle = strings.sharePhoneToggleDesc,
                            checked = prefs.sharePhoneWithPeers,
                            onCheckedChange = onToggleSharePhone,
                            testTag = "share_phone_switch"
                        )
                        Text(strings.unverifiedPhoneDisclaimer, style = MaterialTheme.typography.labelSmall, color = MutedSilver)
                    }
                }
            }

            // Battery & Low-End Optimization
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = CardSlate),
                    border = BorderStroke(1.dp, BorderSlate),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.BatterySaver, null, tint = NeonPurple)
                            Text(strings.performanceSection, style = MaterialTheme.typography.titleMedium, color = PureWhite)
                        }
                        SettingsSwitchRow(
                            title = strings.batterySaverTitle,
                            subtitle = strings.batterySaverDesc,
                            checked = prefs.batteryOptimizationMode,
                            onCheckedChange = onToggleBatteryOpt,
                            testTag = "battery_saver_switch"
                        )
                    }
                }
            }

            // Account & Logout
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = CardSlate),
                    border = BorderStroke(1.dp, BorderSlate),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Person, null, tint = ElectricBlue)
                            Text(strings.accountSection, style = MaterialTheme.typography.titleMedium, color = PureWhite)
                        }
                        Text("${prefs.displayName} • ${prefs.selfPhoneNumber}", style = MaterialTheme.typography.bodyMedium, color = MutedSilver)

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = onLogout,
                                border = BorderStroke(1.dp, BorderSlate),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("logout_button")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Logout, null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.logoutButton, color = PureWhite)
                            }
                            Button(
                                onClick = onDeleteAccount,
                                colors = ButtonDefaults.buttonColors(containerColor = DangerCrimson),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("delete_account_button")
                            ) {
                                Icon(Icons.Rounded.DeleteForever, null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.deleteAccountButton, maxLines = 1)
                            }
                        }
                    }
                }
            }

            // Guide & About SecureCall
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = CardSlate),
                    border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.35f)),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Info, null, tint = CyanPulse)
                            Text(strings.offlineGuideTitle, style = MaterialTheme.typography.titleMedium, color = PureWhite)
                        }
                        Text(strings.offlineGuideSteps, style = MaterialTheme.typography.bodyMedium, color = MutedSilver)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(strings.aboutSection, style = MaterialTheme.typography.titleMedium, color = PureWhite)
                        Text(strings.aboutDesc, style = MaterialTheme.typography.bodyMedium, color = MutedSilver)
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = PureWhite)
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MutedSilver)
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = PureWhite,
                checkedTrackColor = ElectricBlue
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}
