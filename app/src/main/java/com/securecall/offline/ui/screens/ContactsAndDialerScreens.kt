package com.securecall.offline.ui.screens

import android.graphics.Bitmap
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GroupOff
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.securecall.offline.data.repository.SecureCallRepository
import com.securecall.offline.localization.AppStrings
import com.securecall.offline.model.ChatMessage
import com.securecall.offline.model.PeerUser
import com.securecall.offline.model.QrSessionPayload
import com.securecall.offline.model.SessionRole
import com.securecall.offline.ui.components.HostQrShareCard
import com.securecall.offline.ui.components.PeerContactCard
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ContactsScreen(
    role: SessionRole,
    peers: List<PeerUser>,
    chatMessages: List<ChatMessage>,
    nicknamesMap: Map<String, String>,
    qrPayload: QrSessionPayload?,
    qrBitmap: Bitmap?,
    strings: AppStrings,
    onCallPeer: (PeerUser) -> Unit,
    onKickPeer: (String) -> Unit,
    onEndOrLeaveSession: () -> Unit,
    onSendChatMessage: (String, String?) -> Unit,
    onSaveNickname: (String, String) -> Unit,
    onGoToHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showQrCard by rememberSaveable { mutableStateOf(false) }
    var messageDraft by rememberSaveable { mutableStateOf("") }
    var selectedDmPeer by remember { mutableStateOf<PeerUser?>(null) }
    var editingPeerNickname by remember { mutableStateOf<PeerUser?>(null) }
    var nicknameDraft by remember { mutableStateOf("") }

    val filteredPeers = remember(peers, searchQuery, nicknamesMap) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) peers else peers.filter { peer ->
            val nick = nicknamesMap[SecureCallRepository.normalizePeerKey(peer.displayName)].orEmpty()
            peer.displayName.lowercase().contains(q) ||
                nick.lowercase().contains(q) ||
                peer.sharedPhoneNumber.lowercase().contains(q)
        }
    }

    if (editingPeerNickname != null) {
        val target = editingPeerNickname!!
        AlertDialog(
            onDismissRequest = { editingPeerNickname = null },
            containerColor = CardSlate,
            title = { Text(strings.editNickname, color = PureWhite) },
            text = {
                OutlinedTextField(
                    value = nicknameDraft,
                    onValueChange = { nicknameDraft = it },
                    label = { Text(strings.nicknameLabel) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricBlue,
                        unfocusedBorderColor = BorderSlate,
                        focusedTextColor = PureWhite,
                        unfocusedTextColor = PureWhite
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSaveNickname(target.displayName, nicknameDraft)
                        editingPeerNickname = null
                    }
                ) { Text(strings.saveButton, color = CyanPulse) }
            },
            dismissButton = {
                TextButton(onClick = { editingPeerNickname = null }) {
                    Text(strings.cancelButton, color = MutedSilver)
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
        if (role == SessionRole.NONE) {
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
                        Icon(Icons.Rounded.GroupOff, null, tint = MutedSilver, modifier = Modifier.size(38.dp))
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
                Text(strings.noSessionActiveTitle, style = MaterialTheme.typography.titleLarge, color = PureWhite)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = strings.noSessionActiveDesc,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedSilver,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = onGoToHome,
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("go_to_home_button")
                ) {
                    Text(strings.navHome)
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "${strings.contactsTitle} (${peers.size})",
                            style = MaterialTheme.typography.titleLarge,
                            color = PureWhite
                        )
                        Text(
                            text = strings.ephemeralDataNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedSilver
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (role == SessionRole.HOST && qrPayload != null) {
                            FilledTonalButton(
                                onClick = { showQrCard = !showQrCard },
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = ElevatedSlate,
                                    contentColor = CyanPulse
                                ),
                                modifier = Modifier
                                    .height(44.dp)
                                    .testTag("toggle_qr_button")
                            ) {
                                Icon(Icons.Rounded.QrCode2, null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (showQrCard) strings.hideQr else strings.showQrToJoin)
                            }
                        }
                        Button(
                            onClick = onEndOrLeaveSession,
                            colors = ButtonDefaults.buttonColors(containerColor = DangerCrimson),
                            modifier = Modifier
                                .height(44.dp)
                                .testTag("end_or_leave_session_button")
                        ) {
                            Text(if (role == SessionRole.HOST) strings.endSessionButton else strings.leaveSessionButton)
                        }
                    }
                }

                // Search Contacts Input
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(strings.searchContactsPlaceholder) },
                    leadingIcon = { Icon(Icons.Rounded.Search, null, tint = CyanPulse) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricBlue,
                        unfocusedBorderColor = BorderSlate,
                        focusedTextColor = PureWhite,
                        unfocusedTextColor = PureWhite,
                        focusedContainerColor = CardSlate,
                        unfocusedContainerColor = CardSlate
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("search_contacts_input")
                )

                Spacer(modifier = Modifier.height(8.dp))

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (showQrCard && qrPayload != null) {
                        item {
                            HostQrShareCard(payload = qrPayload, qrBitmap = qrBitmap, strings = strings)
                        }
                    }

                    items(filteredPeers, key = { it.peerId }) { peer ->
                        val nick = nicknamesMap[SecureCallRepository.normalizePeerKey(peer.displayName)]
                        PeerContactCard(
                            peer = peer,
                            nickname = nick,
                            isHostViewing = role == SessionRole.HOST,
                            strings = strings,
                            onCallClick = { onCallPeer(peer) },
                            onMessageClick = { selectedDmPeer = peer },
                            onEditNicknameClick = {
                                editingPeerNickname = peer
                                nicknameDraft = nick ?: ""
                            },
                            onKickClick = if (role == SessionRole.HOST && !peer.isSelf) {
                                { onKickPeer(peer.peerId) }
                            } else null
                        )
                    }

                    item {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.Lock, null, tint = EncryptedEmerald, modifier = Modifier.size(16.dp))
                                Text(strings.sessionChatTitle, style = MaterialTheme.typography.titleMedium, color = PureWhite)
                            }
                            if (selectedDmPeer != null) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = NeonPurple.copy(alpha = 0.2f),
                                    border = BorderStroke(1.dp, NeonPurple),
                                    onClick = { selectedDmPeer = null }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text("DM: ${selectedDmPeer!!.displayName}", style = MaterialTheme.typography.labelMedium, color = PureWhite)
                                        Icon(Icons.Rounded.Close, "Clear DM", tint = PureWhite, modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                        }
                    }

                    if (chatMessages.isEmpty()) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = DeepSpace),
                                border = BorderStroke(1.dp, BorderSlate)
                            ) {
                                Text(
                                    text = strings.sessionChatEmpty,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MutedSilver,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    } else {
                        items(chatMessages, key = { it.id }) { msg ->
                            ChatBubbleItem(msg = msg)
                        }
                    }
                }

                Surface(color = DeepSpace, border = BorderStroke(1.dp, BorderSlate)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = messageDraft,
                            onValueChange = { messageDraft = it },
                            placeholder = { Text(strings.messageHint) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ElectricBlue,
                                unfocusedBorderColor = BorderSlate,
                                focusedTextColor = PureWhite,
                                unfocusedTextColor = PureWhite
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("session_chat_input")
                        )
                        FilledIconButton(
                            onClick = {
                                if (messageDraft.isNotBlank()) {
                                    onSendChatMessage(messageDraft, selectedDmPeer?.peerId)
                                    messageDraft = ""
                                }
                            },
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = ElectricBlue,
                                contentColor = PureWhite
                            ),
                            modifier = Modifier
                                .size(50.dp)
                                .testTag("session_send_message_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Send, strings.sendButton)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatBubbleItem(msg: ChatMessage) {
    val timeText = remember(msg.timestampMillis) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(msg.timestampMillis))
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (msg.isMine) Alignment.End else Alignment.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (msg.isMine) 16.dp else 4.dp,
                bottomEnd = if (msg.isMine) 4.dp else 16.dp
            ),
            color = if (msg.isMine) ElectricBlue.copy(alpha = 0.25f) else CardSlate,
            border = BorderStroke(1.dp, if (msg.isMine) ElectricBlue.copy(alpha = 0.5f) else BorderSlate),
            modifier = Modifier.widthIn(max = 310.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = msg.senderName + if (msg.recipientId != null) " (DM)" else "",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (msg.isMine) CyanPulse else NeonPurple
                    )
                    Text(timeText, style = MaterialTheme.typography.labelSmall, color = MutedSilver)
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(msg.text, style = MaterialTheme.typography.bodyLarge, color = PureWhite)
            }
        }
    }
}

@Composable
fun DialerScreen(
    peers: List<PeerUser>,
    nicknamesMap: Map<String, String>,
    strings: AppStrings,
    onCallPeer: (PeerUser) -> Unit,
    onFindPeerByNumber: (String) -> PeerUser?,
    onNoMatchNotice: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var dialedNumber by rememberSaveable { mutableStateOf("") }
    val callablePeers = remember(peers) { peers.filter { !it.isSelf } }

    val keys = remember {
        listOf(
            listOf("1" to "", "2" to "ABC", "3" to "DEF"),
            listOf("4" to "GHI", "5" to "JKL", "6" to "MNO"),
            listOf("7" to "PQRS", "8" to "TUV", "9" to "WXYZ"),
            listOf("*" to "", "0" to "+", "#" to "")
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .testTag("dialer_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 460.dp)
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = strings.dialerTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = PureWhite
                )
                Spacer(modifier = Modifier.height(10.dp))

                // Number Display Box
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = CardSlate,
                    border = BorderStroke(1.dp, BorderSlate),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = dialedNumber.ifBlank { strings.dialerHint },
                            style = if (dialedNumber.isBlank()) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.headlineMedium,
                            color = if (dialedNumber.isBlank()) MutedSilver else PureWhite,
                            modifier = Modifier.weight(1f)
                        )
                        if (dialedNumber.isNotEmpty()) {
                            IconButton(
                                onClick = { dialedNumber = dialedNumber.dropLast(1) },
                                modifier = Modifier.testTag("dialer_backspace_button")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Backspace, "Backspace", tint = CyanPulse)
                            }
                        }
                    }
                }

                // Connected session peers quick-dial strip
                if (callablePeers.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = strings.dialerTapConnectedHint,
                        style = MaterialTheme.typography.labelSmall,
                        color = CyanPulse,
                        modifier = Modifier.align(Alignment.Start)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        callablePeers.take(3).forEach { peer ->
                            val nick = nicknamesMap[SecureCallRepository.normalizePeerKey(peer.displayName)]
                            val label = nick?.takeIf { it.isNotBlank() } ?: peer.displayName
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = ElevatedSlate,
                                border = BorderStroke(1.dp, EncryptedEmerald.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable { onCallPeer(peer) }
                            ) {
                                Text(
                                    text = "● $label",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PureWhite,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Keypad Grid
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                keys.forEach { row ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        row.forEach { (digit, letters) ->
                            Surface(
                                shape = CircleShape,
                                color = CardSlate,
                                border = BorderStroke(1.dp, BorderSlate),
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape)
                                    .clickable { dialedNumber += digit }
                                    .testTag("dialer_key_$digit")
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = digit,
                                        fontSize = 24.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PureWhite
                                    )
                                    if (letters.isNotEmpty()) {
                                        Text(
                                            text = letters,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MutedSilver
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Glowing Green Call Button
            FilledIconButton(
                onClick = {
                    val matched = onFindPeerByNumber(dialedNumber)
                    if (matched != null) {
                        onCallPeer(matched)
                    } else if (callablePeers.size == 1 && dialedNumber.isBlank()) {
                        onCallPeer(callablePeers.first())
                    } else {
                        onNoMatchNotice(strings.dialerNoMatch)
                    }
                },
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = EncryptedEmerald,
                    contentColor = PureWhite
                ),
                modifier = Modifier
                    .size(68.dp)
                    .testTag("dialer_call_button")
            ) {
                Icon(Icons.Rounded.Call, contentDescription = strings.voiceCallButton, modifier = Modifier.size(30.dp))
            }
        }
    }
}
