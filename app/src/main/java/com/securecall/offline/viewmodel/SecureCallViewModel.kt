package com.securecall.offline.viewmodel

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.securecall.offline.audio.VoiceCallEngine
import com.securecall.offline.data.local.CallHistoryEntity
import com.securecall.offline.data.local.SecureCallDatabase
import com.securecall.offline.data.prefs.UserPreferencesStore
import com.securecall.offline.data.repository.SecureCallRepository
import com.securecall.offline.model.ActiveCallState
import com.securecall.offline.model.AppLanguage
import com.securecall.offline.model.ChatMessage
import com.securecall.offline.model.ConnectionStatus
import com.securecall.offline.model.DiscoveredHost
import com.securecall.offline.model.PeerUser
import com.securecall.offline.model.QrSessionPayload
import com.securecall.offline.model.SessionRole
import com.securecall.offline.model.UserProfilePrefs
import com.securecall.offline.model.WifiDirectPeer
import com.securecall.offline.network.LocalDiscoveryManager
import com.securecall.offline.network.LocalSessionManager
import com.securecall.offline.network.QrCodeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SecureCallViewModel(application: Application) : AndroidViewModel(application) {

    private val db = SecureCallDatabase.getInstance(application)
    private val repository = SecureCallRepository(db.callHistoryDao(), db.contactNicknameDao())
    private val prefsStore = UserPreferencesStore(application)

    private val discoveryManager = LocalDiscoveryManager(application)
    private val voiceEngine = VoiceCallEngine(application)
    private val sessionManager = LocalSessionManager(application, discoveryManager, voiceEngine)

    private val _prefsLoaded = MutableStateFlow(false)
    val prefsLoaded: StateFlow<Boolean> = _prefsLoaded.asStateFlow()

    val userPrefs: StateFlow<UserProfilePrefs> = prefsStore.prefsFlow
        .onEach { prefs ->
            sessionManager.latestPrefs = prefs
            _prefsLoaded.value = true
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = UserProfilePrefs()
        )

    val role: StateFlow<SessionRole> = sessionManager.role
    val connectionStatus: StateFlow<ConnectionStatus> = sessionManager.connectionStatus
    val statusMessage: StateFlow<String?> = sessionManager.statusMessage
    val peers: StateFlow<List<PeerUser>> = sessionManager.peers
    val chatMessages: StateFlow<List<ChatMessage>> = sessionManager.chatMessages
    val qrPayload: StateFlow<QrSessionPayload?> = sessionManager.qrPayload
    val activeCall: StateFlow<ActiveCallState> = sessionManager.activeCall

    val qrBitmap: StateFlow<Bitmap?> = sessionManager.qrPayload
        .map { payload ->
            payload?.let { QrCodeUtils.generateQrBitmap(QrCodeUtils.encodePayload(it), 520) }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    val discoveredHosts: StateFlow<List<DiscoveredHost>> = discoveryManager.discoveredHosts
    val wifiDirectPeers: StateFlow<List<WifiDirectPeer>> = discoveryManager.wifiDirectPeers
    val wifiDirectStatus: StateFlow<String?> = discoveryManager.wifiDirectStatus
    val localHotspotCredentials: StateFlow<Pair<String, String>?> = discoveryManager.localHotspotCredentials
    val isScanning: StateFlow<Boolean> = discoveryManager.isScanning

    val callHistory: StateFlow<List<CallHistoryEntity>> = repository.callHistory.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val nicknamesMap: StateFlow<Map<String, String>> = repository.nicknamesMap.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyMap()
    )

    init {
        viewModelScope.launch {
            sessionManager.callLogEvents.collect { event ->
                val nick = nicknamesMap.value[SecureCallRepository.normalizePeerKey(event.peerName)].orEmpty()
                repository.recordCall(
                    peerDisplayName = event.peerName,
                    peerNickname = nick,
                    direction = event.direction,
                    durationSeconds = event.durationSeconds,
                    wasEncrypted = event.wasEncrypted
                )
            }
        }
    }

    fun createAccount(fullName: String, phoneNumber: String) {
        viewModelScope.launch {
            prefsStore.createOrUpdateAccount(fullName, phoneNumber)
        }
    }

    fun loginWithSavedAccount() {
        viewModelScope.launch {
            if (userPrefs.value.hasAccount) {
                prefsStore.setLoggedIn(true)
            }
        }
    }

    fun loginWithInputs(fullName: String, phoneNumber: String): Boolean {
        val current = userPrefs.value
        val cleanPhone = phoneNumber.trim().replace(" ", "").replace("-", "")
        val savedPhone = current.selfPhoneNumber.trim().replace(" ", "").replace("-", "")
        val matchesExisting = current.hasAccount && (
            (cleanPhone.isNotEmpty() && cleanPhone == savedPhone) ||
                fullName.trim().equals(current.displayName.trim(), ignoreCase = true)
            )
        return if (matchesExisting) {
            viewModelScope.launch { prefsStore.setLoggedIn(true) }
            true
        } else {
            false
        }
    }

    fun logout() {
        sessionManager.endOrLeaveSession()
        viewModelScope.launch {
            prefsStore.setLoggedIn(false)
        }
    }

    fun deleteAccount() {
        sessionManager.endOrLeaveSession()
        viewModelScope.launch {
            prefsStore.deleteAccount()
        }
    }

    fun setSharePhoneWithPeers(enabled: Boolean) {
        viewModelScope.launch { prefsStore.setSharePhoneWithPeers(enabled) }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { prefsStore.setLanguage(language) }
    }

    fun setBatteryOptimization(enabled: Boolean) {
        viewModelScope.launch { prefsStore.setBatteryOptimization(enabled) }
    }

    fun setRingtoneEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsStore.setRingtoneEnabled(enabled) }
    }

    fun setVibrationEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsStore.setVibrationEnabled(enabled) }
    }

    fun setNoiseSuppressionEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsStore.setNoiseSuppressionEnabled(enabled) }
    }

    fun setDefaultSpeakerOn(enabled: Boolean) {
        viewModelScope.launch { prefsStore.setDefaultSpeakerOn(enabled) }
    }

    fun startHostSession() {
        val prefs = userPrefs.value
        sessionManager.startHostSession(
            displayName = prefs.displayName.ifBlank { android.os.Build.MODEL ?: "Host" },
            selfPhone = prefs.selfPhoneNumber,
            sharePhone = prefs.sharePhoneWithPeers
        )
    }

    fun startLocalOnlyHotspot(onNotice: (String) -> Unit) {
        discoveryManager.startLocalOnlyHotspot { ok, info ->
            if (ok) onNotice("Local AP active: $info") else onNotice(info)
        }
    }

    fun createWifiDirectGroup(onNotice: (String) -> Unit) {
        discoveryManager.createWifiDirectGroup { ok, info ->
            if (ok) onNotice("Wi-Fi Direct Group ready ($info)") else onNotice(info)
        }
    }

    fun scanNearbyHosts() {
        discoveryManager.startNsdDiscovery()
    }

    fun discoverWifiDirectPeers() {
        discoveryManager.initWifiDirectAndDiscover { ownerIp ->
            val prefs = userPrefs.value
            if (role.value == SessionRole.NONE) {
                sessionManager.joinHostSession(
                    hostIp = ownerIp,
                    hostPort = 8989,
                    displayName = prefs.displayName.ifBlank { android.os.Build.MODEL ?: "Peer" },
                    selfPhone = prefs.selfPhoneNumber,
                    sharePhone = prefs.sharePhoneWithPeers
                )
            }
        }
    }

    fun connectWifiDirectPeer(deviceAddress: String) {
        discoveryManager.connectWifiDirectPeer(deviceAddress)
    }

    fun cancelWifiDirectConnect() {
        discoveryManager.cancelWifiDirectConnect()
    }

    fun joinByQrOrAddress(rawInput: String): Boolean {
        val parsed = QrCodeUtils.parsePayload(rawInput) ?: return false
        val prefs = userPrefs.value
        sessionManager.joinHostSession(
            hostIp = parsed.ip,
            hostPort = parsed.port,
            displayName = prefs.displayName.ifBlank { android.os.Build.MODEL ?: "Peer" },
            selfPhone = prefs.selfPhoneNumber,
            sharePhone = prefs.sharePhoneWithPeers,
            expectedSessionId = parsed.sessionId
        )
        return true
    }

    fun joinDiscoveredHost(host: DiscoveredHost) {
        val prefs = userPrefs.value
        sessionManager.joinHostSession(
            hostIp = host.ipAddress,
            hostPort = host.port,
            displayName = prefs.displayName.ifBlank { android.os.Build.MODEL ?: "Peer" },
            selfPhone = prefs.selfPhoneNumber,
            sharePhone = prefs.sharePhoneWithPeers,
            expectedSessionId = host.sessionId
        )
    }

    fun kickPeer(peerId: String) = sessionManager.kickPeer(peerId)

    fun endOrLeaveSession() = sessionManager.endOrLeaveSession()

    fun sendChatMessage(text: String, recipientId: String? = null) {
        val selfName = userPrefs.value.displayName.ifBlank { android.os.Build.MODEL ?: "Me" }
        sessionManager.sendChatMessage(text, selfName, recipientId)
    }

    fun startVoiceCall(peer: PeerUser) {
        val selfName = userPrefs.value.displayName.ifBlank { android.os.Build.MODEL ?: "Me" }
        sessionManager.startVoiceCall(peer, selfName)
    }

    fun findConnectedPeerByNumberOrName(query: String): PeerUser? {
        val cleanDigits = query.replace(Regex("[^0-9+]"), "")
        if (cleanDigits.isBlank()) return null
        return peers.value.firstOrNull { peer ->
            !peer.isSelf && (
                peer.sharedPhoneNumber.replace(Regex("[^0-9+]"), "").endsWith(cleanDigits) ||
                    peer.ipAddress.endsWith(cleanDigits)
                )
        }
    }

    fun acceptIncomingCall() {
        val selfName = userPrefs.value.displayName.ifBlank { android.os.Build.MODEL ?: "Me" }
        sessionManager.acceptIncomingCall(selfName)
    }

    fun rejectIncomingCall() {
        val selfName = userPrefs.value.displayName.ifBlank { android.os.Build.MODEL ?: "Me" }
        sessionManager.rejectIncomingCall(selfName)
    }

    fun endCurrentCall() {
        val selfName = userPrefs.value.displayName.ifBlank { android.os.Build.MODEL ?: "Me" }
        sessionManager.endCurrentCall(selfName)
    }

    fun toggleMute() = sessionManager.toggleMute()

    fun toggleSpeaker() = sessionManager.toggleSpeaker()

    fun saveNickname(peerDisplayName: String, nickname: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.saveNickname(peerDisplayName, nickname)
        }
    }

    fun deleteCallHistoryItem(id: Long) {
        viewModelScope.launch(Dispatchers.IO) { repository.deleteCall(id) }
    }

    fun clearCallHistory() {
        viewModelScope.launch(Dispatchers.IO) { repository.clearCallHistory() }
    }

    override fun onCleared() {
        sessionManager.releaseAll()
        super.onCleared()
    }
}
