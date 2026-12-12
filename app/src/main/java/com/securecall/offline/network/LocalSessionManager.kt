package com.securecall.offline.network

import android.content.Context
import com.securecall.offline.audio.VoiceCallEngine
import com.securecall.offline.crypto.SessionCrypto
import com.securecall.offline.model.ActiveCallState
import com.securecall.offline.model.CallDirection
import com.securecall.offline.model.CallPhase
import com.securecall.offline.model.ChatMessage
import com.securecall.offline.model.ConnectionStatus
import com.securecall.offline.model.PeerUser
import com.securecall.offline.model.QrSessionPayload
import com.securecall.offline.model.SessionRole
import com.securecall.offline.model.UserProfilePrefs
import com.securecall.offline.service.CallForegroundService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.SecretKey

data class CallLogEvent(
    val peerName: String,
    val direction: CallDirection,
    val durationSeconds: Long,
    val wasEncrypted: Boolean
)

class LocalSessionManager(
    private val context: Context,
    private val discoveryManager: LocalDiscoveryManager,
    private val voiceEngine: VoiceCallEngine
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _role = MutableStateFlow(SessionRole.NONE)
    val role: StateFlow<SessionRole> = _role.asStateFlow()

    private val _connectionStatus = MutableStateFlow(ConnectionStatus.OFFLINE)
    val connectionStatus: StateFlow<ConnectionStatus> = _connectionStatus.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _peers = MutableStateFlow<List<PeerUser>>(emptyList())
    val peers: StateFlow<List<PeerUser>> = _peers.asStateFlow()

    private val _chatMessages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val chatMessages: StateFlow<List<ChatMessage>> = _chatMessages.asStateFlow()

    private val _qrPayload = MutableStateFlow<QrSessionPayload?>(null)
    val qrPayload: StateFlow<QrSessionPayload?> = _qrPayload.asStateFlow()

    private val _activeCall = MutableStateFlow(ActiveCallState())
    val activeCall: StateFlow<ActiveCallState> = _activeCall.asStateFlow()

    private val _selfPeerId = MutableStateFlow("")
    val selfPeerId: StateFlow<String> = _selfPeerId.asStateFlow()

    private val _callLogEvents = MutableSharedFlow<CallLogEvent>(extraBufferCapacity = 8)
    val callLogEvents: SharedFlow<CallLogEvent> = _callLogEvents.asSharedFlow()

    @Volatile
    var latestPrefs: UserProfilePrefs = UserProfilePrefs()

    private var serverSocket: ServerSocket? = null
    private var hostAcceptJob: Job? = null
    private var hostVoiceKey: SecretKey? = null
    private var hostSessionId: String = ""
    private val connectedClients = ConcurrentHashMap<String, ClientConnection>()

    private var clientSocket: Socket? = null
    private var clientWriter: BufferedWriter? = null
    private var clientLinkKey: SecretKey? = null
    private var clientVoiceKey: SecretKey? = null
    private var clientReadJob: Job? = null
    private var heartbeatJob: Job? = null
    private var lastJoinParams: JoinParams? = null
    @Volatile
    private var intentionalDisconnect = false

    private var callTimerJob: Job? = null
    private var activeCallDirection: CallDirection = CallDirection.OUTGOING
    private var activeCallConnectedAt: Long = 0L

    private data class JoinParams(
        val hostIp: String,
        val hostPort: Int,
        val displayName: String,
        val selfPhone: String,
        val sharePhone: Boolean,
        val expectedSessionId: String
    )

    private class ClientConnection(
        val peerId: String,
        val socket: Socket,
        val writer: BufferedWriter,
        val linkKey: SecretKey,
        @Volatile var peerUser: PeerUser,
        @Volatile var lastHeartbeatAt: Long = System.currentTimeMillis()
    )

    fun startHostSession(
        displayName: String,
        selfPhone: String,
        sharePhone: Boolean
    ) {
        intentionalDisconnect = true
        stopEverythingInternal(clearStatus = false)
        _role.value = SessionRole.HOST
        _connectionStatus.value = ConnectionStatus.STARTING

        scope.launch {
            val netInfo = LocalIpUtils.detectLocalNetworkInfo(context)
            if (netInfo == null) {
                _connectionStatus.value = ConnectionStatus.ERROR
                _statusMessage.value = "No local Wi-Fi or Hotspot detected. Enable Portable Hotspot or Wi-Fi first."
                _role.value = SessionRole.NONE
                return@launch
            }

            val boundServer = openAvailableServerSocket()
            if (boundServer == null) {
                _connectionStatus.value = ConnectionStatus.ERROR
                _statusMessage.value = "Could not bind local server port."
                _role.value = SessionRole.NONE
                return@launch
            }

            serverSocket = boundServer
            val port = boundServer.localPort
            val voiceKey = SessionCrypto.generateRandomAesKey()
            val sid = UUID.randomUUID().toString().take(8)
            val hostPeerId = "host-${UUID.randomUUID().toString().take(6)}"
            val udpPort = voiceEngine.ensureUdpPortBound()

            hostVoiceKey = voiceKey
            hostSessionId = sid
            _selfPeerId.value = hostPeerId

            val safeName = displayName.trim().ifBlank { "Host" }
            val selfPeer = PeerUser(
                peerId = hostPeerId,
                displayName = safeName,
                sharedPhoneNumber = if (sharePhone) selfPhone.trim() else "",
                ipAddress = netInfo.ipAddress,
                udpAudioPort = udpPort,
                isHost = true,
                isSelf = true
            )
            _peers.value = listOf(selfPeer)

            _qrPayload.value = QrSessionPayload(
                ip = netInfo.ipAddress,
                port = port,
                sessionKeyBase64 = SessionCrypto.encodeKeyBase64(voiceKey),
                hostName = safeName,
                sessionId = sid,
                wifiSsidHint = netInfo.wifiSsidHint
            )

            _connectionStatus.value = ConnectionStatus.HOSTING
            _statusMessage.value = "Hosting on ${netInfo.ipAddress}:$port"
            discoveryManager.registerHostService(safeName, sid, port)
            CallForegroundService.start(context, CallForegroundService.MODE_HOSTING)

            startHostAcceptLoop(boundServer, selfPeer)
            startHostWatchdog()
        }
    }

    private fun openAvailableServerSocket(): ServerSocket? {
        for (port in 8989..8999) {
            try {
                return ServerSocket(port).apply {
                    reuseAddress = true
                }
            } catch (_: Exception) {
            }
        }
        return try {
            ServerSocket(0)
        } catch (_: Exception) {
            null
        }
    }

    private fun startHostAcceptLoop(server: ServerSocket, hostPeer: PeerUser) {
        hostAcceptJob = scope.launch {
            while (isActive && !server.isClosed) {
                val socket = try {
                    server.accept()
                } catch (_: Exception) {
                    break
                }
                launch {
                    handleIncomingClientSocket(socket, hostPeer)
                }
            }
        }
    }

    private suspend fun handleIncomingClientSocket(socket: Socket, hostPeer: PeerUser) {
        var assignedId: String? = null
        try {
            socket.soTimeout = 15000
            val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
            val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8))

            val helloLine = reader.readLine() ?: throw IllegalStateException("Closed before HELLO")
            val helloJson = JSONObject(helloLine)
            if (helloJson.optString("type") != "HELLO") throw IllegalStateException("Invalid HELLO")
            val clientPub = helloJson.getString("pub")

            val hostKp = SessionCrypto.generateEcdhKeyPair()
            val ackJson = JSONObject().apply {
                put("type", "HELLO_ACK")
                put("pub", SessionCrypto.encodePublicKey(hostKp))
                put("sid", hostSessionId)
            }
            synchronized(writer) {
                writer.write(ackJson.toString())
                writer.newLine()
                writer.flush()
            }

            val linkKey = SessionCrypto.deriveSharedAesKey(hostKp, clientPub, hostSessionId)

            val joinEncryptedLine = reader.readLine() ?: throw IllegalStateException("Closed before JOIN_REQ")
            val joinPlain = decryptFrame(joinEncryptedLine, linkKey)
                ?: throw IllegalStateException("Decrypt failed")
            val joinJson = JSONObject(joinPlain)
            if (joinJson.optString("type") != "JOIN_REQ") throw IllegalStateException("Expected JOIN_REQ")

            val name = joinJson.optString("name").trim().ifBlank { "Peer" }
            val phone = joinJson.optString("phone").trim()
            val udpPort = joinJson.optInt("udpPort", 0)
            val peerId = "peer-${UUID.randomUUID().toString().take(8)}"
            val clientIp = socket.inetAddress.hostAddress ?: "0.0.0.0"

            assignedId = peerId
            val peer = PeerUser(
                peerId = peerId,
                displayName = name,
                sharedPhoneNumber = phone,
                ipAddress = clientIp,
                udpAudioPort = udpPort,
                isHost = false,
                isSelf = false
            )

            val conn = ClientConnection(
                peerId = peerId,
                socket = socket,
                writer = writer,
                linkKey = linkKey,
                peerUser = peer
            )
            connectedClients[peerId] = conn

            val vKey = hostVoiceKey ?: SessionCrypto.generateRandomAesKey()
            val joinAck = JSONObject().apply {
                put("type", "JOIN_ACK")
                put("peerId", peerId)
                put("hostPeerId", hostPeer.peerId)
                put("hostIp", socket.localAddress?.hostAddress ?: hostPeer.ipAddress)
                put("voiceKey", SessionCrypto.encodeKeyBase64(vKey))
            }
            sendEncryptedToWriter(writer, linkKey, joinAck)

            socket.soTimeout = 15000
            broadcastPeerListFromHost()

            while (!socket.isClosed) {
                val line = reader.readLine() ?: break
                val plain = decryptFrame(line, linkKey) ?: continue
                conn.lastHeartbeatAt = System.currentTimeMillis()
                val msg = JSONObject(plain)
                handleHostReceivedMessage(conn, msg)
            }
        } catch (_: Exception) {
        } finally {
            if (assignedId != null) {
                val removed = connectedClients.remove(assignedId)
                if (removed != null) {
                    if (_activeCall.value.peerId == assignedId && _activeCall.value.phase != CallPhase.IDLE) {
                        endActiveCallInternal("Peer disconnected")
                    }
                    broadcastPeerListFromHost()
                }
            }
            try {
                socket.close()
            } catch (_: Exception) {
            }
        }
    }

    private fun startHostWatchdog() {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (isActive && _role.value == SessionRole.HOST) {
                delay(4000)
                val now = System.currentTimeMillis()
                val staleIds = connectedClients.values
                    .filter { now - it.lastHeartbeatAt > 14000L }
                    .map { it.peerId }
                if (staleIds.isNotEmpty()) {
                    staleIds.forEach { id ->
                        connectedClients.remove(id)?.let {
                            try { it.socket.close() } catch (_: Exception) {}
                        }
                        if (_activeCall.value.peerId == id) {
                            endActiveCallInternal("Peer connection timed out")
                        }
                    }
                    broadcastPeerListFromHost()
                }
            }
        }
    }

    private fun handleHostReceivedMessage(sender: ClientConnection, msg: JSONObject) {
        when (msg.optString("type")) {
            "HEARTBEAT" -> {
                sendEncryptedToWriter(
                    sender.writer,
                    sender.linkKey,
                    JSONObject().put("type", "HEARTBEAT_ACK")
                )
            }

            "CHAT_MSG" -> {
                val text = msg.optString("text").trim()
                if (text.isEmpty()) return
                val recipientId = msg.optString("recipientId").takeIf { it.isNotBlank() }
                val chat = ChatMessage(
                    id = msg.optString("id").ifBlank { UUID.randomUUID().toString() },
                    senderId = sender.peerId,
                    senderName = sender.peerUser.displayName,
                    recipientId = recipientId,
                    text = text,
                    timestampMillis = msg.optLong("ts", System.currentTimeMillis()),
                    isMine = false,
                    isEncrypted = true
                )
                val relay = JSONObject().apply {
                    put("type", "CHAT_MSG")
                    put("id", chat.id)
                    put("senderId", chat.senderId)
                    put("senderName", chat.senderName)
                    put("recipientId", recipientId ?: "")
                    put("text", chat.text)
                    put("ts", chat.timestampMillis)
                }
                if (recipientId == null) {
                    _chatMessages.update { it + chat }
                    connectedClients.values
                        .filter { it.peerId != sender.peerId }
                        .forEach { sendEncryptedToWriter(it.writer, it.linkKey, relay) }
                } else if (recipientId == _selfPeerId.value) {
                    _chatMessages.update { it + chat }
                } else {
                    connectedClients[recipientId]?.let { target ->
                        sendEncryptedToWriter(target.writer, target.linkKey, relay)
                    }
                }
            }

            "CALL_SIGNAL" -> {
                val targetId = msg.optString("targetId")
                val action = msg.optString("action")
                val callId = msg.optString("callId")
                val udpPort = msg.optInt("udpPort", sender.peerUser.udpAudioPort)

                val enriched = JSONObject(msg.toString()).apply {
                    put("fromId", sender.peerId)
                    put("fromName", sender.peerUser.displayName)
                    put("fromIp", sender.peerUser.ipAddress)
                    put("fromPhone", sender.peerUser.sharedPhoneNumber)
                    put("fromUdpPort", udpPort)
                }

                if (targetId == _selfPeerId.value) {
                    handleIncomingCallSignal(
                        action = action,
                        callId = callId,
                        fromId = sender.peerId,
                        fromName = sender.peerUser.displayName,
                        fromPhone = sender.peerUser.sharedPhoneNumber,
                        fromIp = sender.peerUser.ipAddress,
                        fromUdpPort = udpPort
                    )
                } else {
                    connectedClients[targetId]?.let { target ->
                        sendEncryptedToWriter(target.writer, target.linkKey, enriched)
                    }
                }
            }
        }
    }

    private fun broadcastPeerListFromHost() {
        val hostSelf = _peers.value.firstOrNull { it.isHost } ?: return
        val allPeers = listOf(hostSelf) + connectedClients.values.map { it.peerUser }
        _peers.value = allPeers

        val arr = JSONArray()
        for (p in allPeers) {
            arr.put(
                JSONObject().apply {
                    put("peerId", p.peerId)
                    put("displayName", p.displayName)
                    put("phone", p.sharedPhoneNumber)
                    put("ip", p.ipAddress)
                    put("udpPort", p.udpAudioPort)
                    put("isHost", p.isHost)
                }
            )
        }
        val payload = JSONObject().apply {
            put("type", "PEER_LIST")
            put("peers", arr)
        }
        connectedClients.values.forEach { conn ->
            sendEncryptedToWriter(conn.writer, conn.linkKey, payload)
        }
    }

    fun kickPeer(peerId: String) {
        if (_role.value != SessionRole.HOST) return
        val conn = connectedClients.remove(peerId) ?: return
        scope.launch {
            sendEncryptedToWriter(
                conn.writer,
                conn.linkKey,
                JSONObject().put("type", "KICKED")
            )
            try {
                conn.socket.close()
            } catch (_: Exception) {
            }
            if (_activeCall.value.peerId == peerId) {
                endActiveCallInternal("Participant removed")
            }
            broadcastPeerListFromHost()
        }
    }

    fun joinHostSession(
        hostIp: String,
        hostPort: Int,
        displayName: String,
        selfPhone: String,
        sharePhone: Boolean,
        expectedSessionId: String = ""
    ) {
        val params = JoinParams(hostIp, hostPort, displayName, selfPhone, sharePhone, expectedSessionId)
        lastJoinParams = params
        intentionalDisconnect = false
        connectClientInternal(params, attemptReconnect = true)
    }

    private fun connectClientInternal(params: JoinParams, attemptReconnect: Boolean) {
        stopEverythingInternal(clearStatus = false, resetIntentionalFlag = false)
        _role.value = SessionRole.CLIENT
        _connectionStatus.value = ConnectionStatus.CONNECTING
        _statusMessage.value = "Connecting to ${params.hostIp}:${params.hostPort}..."

        clientReadJob = scope.launch {
            try {
                val socket = Socket()
                socket.connect(InetSocketAddress(params.hostIp, params.hostPort), 6000)
                socket.soTimeout = 15000
                clientSocket = socket

                val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8))
                clientWriter = writer

                val clientKp = SessionCrypto.generateEcdhKeyPair()
                val hello = JSONObject().apply {
                    put("type", "HELLO")
                    put("pub", SessionCrypto.encodePublicKey(clientKp))
                    put("sid", params.expectedSessionId)
                }
                synchronized(writer) {
                    writer.write(hello.toString())
                    writer.newLine()
                    writer.flush()
                }

                val ackLine = reader.readLine() ?: throw IllegalStateException("Host closed during handshake")
                val ackJson = JSONObject(ackLine)
                if (ackJson.optString("type") != "HELLO_ACK") throw IllegalStateException("Invalid HELLO_ACK")
                val hostPub = ackJson.getString("pub")
                val sid = ackJson.optString("sid")

                val linkKey = SessionCrypto.deriveSharedAesKey(clientKp, hostPub, sid)
                clientLinkKey = linkKey

                val udpPort = voiceEngine.ensureUdpPortBound()
                val safeName = params.displayName.trim().ifBlank { "Guest" }
                val joinReq = JSONObject().apply {
                    put("type", "JOIN_REQ")
                    put("name", safeName)
                    put("phone", if (params.sharePhone) params.selfPhone.trim() else "")
                    put("udpPort", udpPort)
                }
                sendEncryptedToWriter(writer, linkKey, joinReq)

                val joinAckLine = reader.readLine() ?: throw IllegalStateException("No JOIN_ACK")
                val joinAckPlain = decryptFrame(joinAckLine, linkKey)
                    ?: throw IllegalStateException("Handshake verification failed")
                val joinAck = JSONObject(joinAckPlain)
                if (joinAck.optString("type") != "JOIN_ACK") throw IllegalStateException("Rejected")

                val assignedId = joinAck.getString("peerId")
                val vKeyBase64 = joinAck.getString("voiceKey")
                clientVoiceKey = SessionCrypto.decodeKeyBase64(vKeyBase64)
                _selfPeerId.value = assignedId
                _connectionStatus.value = ConnectionStatus.CONNECTED
                _statusMessage.value = "Connected to ${params.hostIp}:${params.hostPort}"
                CallForegroundService.start(context, CallForegroundService.MODE_HOSTING)

                startClientHeartbeatLoop()

                while (isActive && !socket.isClosed) {
                    val line = reader.readLine() ?: break
                    val plain = decryptFrame(line, linkKey) ?: continue
                    val msg = JSONObject(plain)
                    handleClientReceivedMessage(msg, params.hostIp)
                }

                if (!intentionalDisconnect && attemptReconnect) {
                    attemptAutoReconnect(params)
                } else if (_connectionStatus.value == ConnectionStatus.CONNECTED) {
                    onDisconnectedFromHost("Host connection lost")
                }
            } catch (e: Exception) {
                if (!intentionalDisconnect && attemptReconnect) {
                    attemptAutoReconnect(params)
                } else {
                    onDisconnectedFromHost(e.localizedMessage ?: "Unable to connect to ${params.hostIp}:${params.hostPort}")
                }
            }
        }
    }

    private suspend fun attemptAutoReconnect(params: JoinParams) {
        _connectionStatus.value = ConnectionStatus.RECONNECTING
        _statusMessage.value = "Connection interrupted — attempting to reconnect..."
        for (attempt in 1..2) {
            if (intentionalDisconnect) return
            delay(2000L * attempt)
            try {
                connectClientInternal(params, attemptReconnect = false)
                return
            } catch (_: Exception) {
            }
        }
        onDisconnectedFromHost("Connection lost — please reconnect to Host")
    }

    private fun startClientHeartbeatLoop() {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (isActive && _connectionStatus.value == ConnectionStatus.CONNECTED) {
                delay(3500)
                val w = clientWriter ?: break
                val k = clientLinkKey ?: break
                sendEncryptedToWriter(w, k, JSONObject().put("type", "HEARTBEAT"))
            }
        }
    }

    private fun handleClientReceivedMessage(msg: JSONObject, hostIp: String) {
        when (msg.optString("type")) {
            "PEER_LIST" -> {
                val arr = msg.optJSONArray("peers") ?: JSONArray()
                val myId = _selfPeerId.value
                val parsed = buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        val pid = obj.getString("peerId")
                        val isHost = obj.optBoolean("isHost", false)
                        val ip = obj.optString("ip").let {
                            if (isHost && (it.isBlank() || it == "0.0.0.0")) hostIp else it
                        }
                        add(
                            PeerUser(
                                peerId = pid,
                                displayName = obj.getString("displayName"),
                                sharedPhoneNumber = obj.optString("phone"),
                                ipAddress = ip,
                                udpAudioPort = obj.optInt("udpPort", 0),
                                isHost = isHost,
                                isSelf = pid == myId
                            )
                        )
                    }
                }
                _peers.value = parsed
            }

            "CHAT_MSG" -> {
                val senderId = msg.optString("senderId")
                if (senderId == _selfPeerId.value) return
                val chat = ChatMessage(
                    id = msg.optString("id").ifBlank { UUID.randomUUID().toString() },
                    senderId = senderId,
                    senderName = msg.optString("senderName", "Peer"),
                    recipientId = msg.optString("recipientId").takeIf { it.isNotBlank() },
                    text = msg.optString("text"),
                    timestampMillis = msg.optLong("ts", System.currentTimeMillis()),
                    isMine = false,
                    isEncrypted = true
                )
                _chatMessages.update { it + chat }
            }

            "CALL_SIGNAL" -> {
                handleIncomingCallSignal(
                    action = msg.optString("action"),
                    callId = msg.optString("callId"),
                    fromId = msg.optString("fromId"),
                    fromName = msg.optString("fromName", "Peer"),
                    fromPhone = msg.optString("fromPhone"),
                    fromIp = msg.optString("fromIp").ifBlank { hostIp },
                    fromUdpPort = msg.optInt("fromUdpPort", 0)
                )
            }

            "KICKED" -> {
                intentionalDisconnect = true
                onDisconnectedFromHost("Removed by host")
            }

            "SESSION_ENDED" -> {
                intentionalDisconnect = true
                onDisconnectedFromHost("Host ended the session")
            }
        }
    }

    private fun onDisconnectedFromHost(reason: String) {
        if (_activeCall.value.phase != CallPhase.IDLE) {
            endActiveCallInternal(reason)
        }
        stopEverythingInternal(clearStatus = false, resetIntentionalFlag = false)
        _connectionStatus.value = ConnectionStatus.DISCONNECTED
        _statusMessage.value = reason
    }

    fun sendChatMessage(text: String, senderDisplayName: String, recipientId: String? = null) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val myId = _selfPeerId.value
        val chat = ChatMessage(
            id = UUID.randomUUID().toString(),
            senderId = myId,
            senderName = senderDisplayName.ifBlank { "Me" },
            recipientId = recipientId,
            text = clean,
            timestampMillis = System.currentTimeMillis(),
            isMine = true,
            isEncrypted = true
        )
        _chatMessages.update { it + chat }

        val json = JSONObject().apply {
            put("type", "CHAT_MSG")
            put("id", chat.id)
            put("senderId", myId)
            put("senderName", chat.senderName)
            put("recipientId", recipientId ?: "")
            put("text", clean)
            put("ts", chat.timestampMillis)
        }

        scope.launch {
            if (_role.value == SessionRole.HOST) {
                if (recipientId == null) {
                    connectedClients.values.forEach { sendEncryptedToWriter(it.writer, it.linkKey, json) }
                } else {
                    connectedClients[recipientId]?.let { sendEncryptedToWriter(it.writer, it.linkKey, json) }
                }
            } else {
                val w = clientWriter ?: return@launch
                val k = clientLinkKey ?: return@launch
                sendEncryptedToWriter(w, k, json)
            }
        }
    }

    fun startVoiceCall(targetPeer: PeerUser, selfName: String) {
        if (_activeCall.value.phase != CallPhase.IDLE) return
        val callId = UUID.randomUUID().toString().take(10)
        activeCallDirection = CallDirection.OUTGOING
        activeCallConnectedAt = 0L

        _activeCall.value = ActiveCallState(
            callId = callId,
            peerId = targetPeer.peerId,
            peerName = targetPeer.displayName,
            peerPhone = targetPeer.sharedPhoneNumber,
            peerIp = targetPeer.ipAddress,
            peerUdpPort = targetPeer.udpAudioPort,
            phase = CallPhase.OUTGOING_RINGING,
            isEncrypted = true,
            audioStatus = "Ringing..."
        )

        scope.launch {
            val myUdp = voiceEngine.ensureUdpPortBound()
            sendCallSignal(
                action = "INVITE",
                callId = callId,
                targetId = targetPeer.peerId,
                myName = selfName,
                myUdpPort = myUdp
            )
        }
    }

    fun acceptIncomingCall(selfName: String) {
        val current = _activeCall.value
        if (current.phase != CallPhase.INCOMING_RINGING) return
        voiceEngine.stopIncomingRingtone()
        CallForegroundService.cancelIncomingCallNotification(context)
        scope.launch {
            val myUdp = voiceEngine.ensureUdpPortBound()
            sendCallSignal(
                action = "ACCEPT",
                callId = current.callId,
                targetId = current.peerId,
                myName = selfName,
                myUdpPort = myUdp
            )
            beginActiveVoiceStream(current.peerIp, current.peerUdpPort)
        }
    }

    fun rejectIncomingCall(selfName: String) {
        val current = _activeCall.value
        if (current.phase != CallPhase.INCOMING_RINGING) return
        voiceEngine.stopIncomingRingtone()
        CallForegroundService.cancelIncomingCallNotification(context)
        sendCallSignal(
            action = "REJECT",
            callId = current.callId,
            targetId = current.peerId,
            myName = selfName,
            myUdpPort = 0
        )
        _callLogEvents.tryEmit(
            CallLogEvent(current.peerName, CallDirection.MISSED, 0L, true)
        )
        _activeCall.value = ActiveCallState()
    }

    fun endCurrentCall(selfName: String) {
        val current = _activeCall.value
        if (current.phase == CallPhase.IDLE) return
        sendCallSignal(
            action = "END",
            callId = current.callId,
            targetId = current.peerId,
            myName = selfName,
            myUdpPort = 0
        )
        endActiveCallInternal(null)
    }

    fun toggleMute() {
        val next = !_activeCall.value.isMuted
        voiceEngine.setMuted(next)
        _activeCall.update { it.copy(isMuted = next) }
    }

    fun toggleSpeaker() {
        val next = !_activeCall.value.isSpeakerOn
        voiceEngine.setSpeakerEnabled(next)
        _activeCall.update { it.copy(isSpeakerOn = next) }
    }

    private fun handleIncomingCallSignal(
        action: String,
        callId: String,
        fromId: String,
        fromName: String,
        fromPhone: String,
        fromIp: String,
        fromUdpPort: Int
    ) {
        val current = _activeCall.value
        when (action) {
            "INVITE" -> {
                if (current.phase != CallPhase.IDLE) {
                    sendCallSignal("BUSY", callId, fromId, "", 0)
                    return
                }
                activeCallDirection = CallDirection.INCOMING
                activeCallConnectedAt = 0L
                _activeCall.value = ActiveCallState(
                    callId = callId,
                    peerId = fromId,
                    peerName = fromName,
                    peerPhone = fromPhone,
                    peerIp = fromIp,
                    peerUdpPort = fromUdpPort,
                    phase = CallPhase.INCOMING_RINGING,
                    isEncrypted = true,
                    audioStatus = "Incoming call..."
                )
                voiceEngine.startIncomingRingtone(
                    playSound = latestPrefs.ringtoneEnabled,
                    vibrate = latestPrefs.vibrationEnabled
                )
                CallForegroundService.showIncomingCallNotification(context, fromName)
            }

            "ACCEPT" -> {
                if (current.phase == CallPhase.OUTGOING_RINGING && current.callId == callId) {
                    val targetIp = fromIp.ifBlank { current.peerIp }
                    val targetUdp = if (fromUdpPort > 0) fromUdpPort else current.peerUdpPort
                    _activeCall.update {
                        it.copy(peerIp = targetIp, peerUdpPort = targetUdp)
                    }
                    beginActiveVoiceStream(targetIp, targetUdp)
                }
            }

            "REJECT", "BUSY" -> {
                if (current.callId == callId) {
                    val reason = if (action == "BUSY") "Line busy" else "Call declined"
                    endActiveCallInternal(reason)
                }
            }

            "END" -> {
                if (current.callId == callId || current.peerId == fromId) {
                    endActiveCallInternal("Call ended")
                }
            }
        }
    }

    private fun beginActiveVoiceStream(remoteIp: String, remoteUdpPort: Int) {
        val key = currentVoiceKey() ?: SessionCrypto.generateRandomAesKey()
        activeCallConnectedAt = System.currentTimeMillis()
        val initialSpeaker = latestPrefs.defaultSpeakerOn
        _activeCall.update {
            it.copy(
                phase = CallPhase.ACTIVE,
                isSpeakerOn = initialSpeaker,
                durationSeconds = 0L,
                audioStatus = "Connecting audio...",
                endReason = null
            )
        }
        CallForegroundService.start(context, CallForegroundService.MODE_CALL)

        scope.launch {
            voiceEngine.startCallAudio(
                remoteIp = remoteIp,
                remoteUdpPort = remoteUdpPort,
                voiceKey = key,
                enableEffects = latestPrefs.noiseSuppressionEnabled,
                initialSpeaker = initialSpeaker,
                onLevels = { local, remote ->
                    _activeCall.update { state ->
                        state.copy(
                            localAudioLevel = if (local >= 0f) local else state.localAudioLevel,
                            remoteAudioLevel = if (remote >= 0f) remote else state.remoteAudioLevel
                        )
                    }
                },
                onStatusChanged = { status ->
                    _activeCall.update { it.copy(audioStatus = status) }
                },
                onConnectionLost = {
                    endActiveCallInternal("Connection lost")
                }
            )
        }

        callTimerJob?.cancel()
        callTimerJob = scope.launch {
            while (isActive && _activeCall.value.phase == CallPhase.ACTIVE) {
                delay(1000)
                val elapsed = (System.currentTimeMillis() - activeCallConnectedAt) / 1000L
                _activeCall.update { it.copy(durationSeconds = elapsed) }
            }
        }
    }

    private fun endActiveCallInternal(reason: String?) {
        val current = _activeCall.value
        if (current.phase == CallPhase.IDLE) return
        voiceEngine.stopIncomingRingtone()
        voiceEngine.stopCallAudio()
        CallForegroundService.cancelIncomingCallNotification(context)
        callTimerJob?.cancel()
        callTimerJob = null

        val finalDuration = if (current.phase == CallPhase.ACTIVE) {
            ((System.currentTimeMillis() - activeCallConnectedAt) / 1000L).coerceAtLeast(current.durationSeconds)
        } else {
            0L
        }

        val loggedDir = if (current.phase == CallPhase.INCOMING_RINGING && activeCallDirection == CallDirection.INCOMING) {
            CallDirection.MISSED
        } else {
            activeCallDirection
        }
        if (current.peerName.isNotBlank()) {
            _callLogEvents.tryEmit(
                CallLogEvent(current.peerName, loggedDir, finalDuration, current.isEncrypted)
            )
        }

        _activeCall.value = ActiveCallState()
        if (!reason.isNullOrBlank()) {
            _statusMessage.value = reason
        }
        if (_connectionStatus.value == ConnectionStatus.HOSTING || _connectionStatus.value == ConnectionStatus.CONNECTED) {
            CallForegroundService.start(context, CallForegroundService.MODE_HOSTING)
        } else {
            CallForegroundService.stop(context)
        }
    }

    private fun sendCallSignal(
        action: String,
        callId: String,
        targetId: String,
        myName: String,
        myUdpPort: Int
    ) {
        scope.launch {
            val payload = JSONObject().apply {
                put("type", "CALL_SIGNAL")
                put("action", action)
                put("callId", callId)
                put("targetId", targetId)
                put("udpPort", myUdpPort)
                put("fromId", _selfPeerId.value)
                put("fromName", myName)
                put("fromPhone", if (latestPrefs.sharePhoneWithPeers) latestPrefs.selfPhoneNumber else "")
                put("fromUdpPort", myUdpPort)
            }
            if (_role.value == SessionRole.HOST) {
                val target = connectedClients[targetId] ?: return@launch
                val hostIp = target.socket.localAddress?.hostAddress
                    ?: _peers.value.firstOrNull { it.isHost }?.ipAddress.orEmpty()
                payload.put("fromIp", hostIp)
                sendEncryptedToWriter(target.writer, target.linkKey, payload)
            } else {
                val w = clientWriter ?: return@launch
                val k = clientLinkKey ?: return@launch
                sendEncryptedToWriter(w, k, payload)
            }
        }
    }

    fun endOrLeaveSession() {
        intentionalDisconnect = true
        val currentRole = _role.value
        val clientsSnapshot = connectedClients.values.toList()
        scope.launch {
            if (currentRole == SessionRole.HOST) {
                val endMsg = JSONObject().put("type", "SESSION_ENDED")
                clientsSnapshot.forEach { conn ->
                    try {
                        sendEncryptedToWriter(conn.writer, conn.linkKey, endMsg)
                        conn.socket.close()
                    } catch (_: Exception) {
                    }
                }
            }
            stopEverythingInternal(clearStatus = true, resetIntentionalFlag = true)
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    private fun stopEverythingInternal(clearStatus: Boolean, resetIntentionalFlag: Boolean = true) {
        if (resetIntentionalFlag) {
            intentionalDisconnect = true
        }
        if (_activeCall.value.phase != CallPhase.IDLE) {
            voiceEngine.stopIncomingRingtone()
            voiceEngine.stopCallAudio()
        }
        CallForegroundService.cancelIncomingCallNotification(context)
        callTimerJob?.cancel()
        callTimerJob = null
        heartbeatJob?.cancel()
        heartbeatJob = null
        hostAcceptJob?.cancel()
        hostAcceptJob = null
        clientReadJob?.cancel()
        clientReadJob = null

        discoveryManager.unregisterHostService()

        val oldServer = serverSocket
        serverSocket = null

        val oldClients = connectedClients.values.toList()
        connectedClients.clear()

        val oldClientSocket = clientSocket
        clientSocket = null
        clientWriter = null
        clientLinkKey = null
        clientVoiceKey = null
        hostVoiceKey = null
        hostSessionId = ""

        scope.launch {
            try { oldServer?.close() } catch (_: Exception) {}
            oldClients.forEach {
                try { it.socket.close() } catch (_: Exception) {}
            }
            try { oldClientSocket?.close() } catch (_: Exception) {}
        }

        _peers.value = emptyList()
        _chatMessages.value = emptyList()
        _qrPayload.value = null
        _activeCall.value = ActiveCallState()
        _selfPeerId.value = ""
        _role.value = SessionRole.NONE
        _connectionStatus.value = ConnectionStatus.OFFLINE
        if (clearStatus) {
            _statusMessage.value = null
        }
        CallForegroundService.stop(context)
    }

    private fun currentVoiceKey(): SecretKey? =
        if (_role.value == SessionRole.HOST) hostVoiceKey else clientVoiceKey

    private fun sendEncryptedToWriter(writer: BufferedWriter, key: SecretKey, json: JSONObject) {
        try {
            val encrypted = "ENC:" + SessionCrypto.encryptString(json.toString(), key)
            synchronized(writer) {
                writer.write(encrypted)
                writer.newLine()
                writer.flush()
            }
        } catch (_: Exception) {
        }
    }

    private fun decryptFrame(line: String, key: SecretKey): String? {
        if (!line.startsWith("ENC:")) return null
        return SessionCrypto.decryptString(line.removePrefix("ENC:"), key)
    }

    fun releaseAll() {
        stopEverythingInternal(clearStatus = true)
        voiceEngine.releaseAll()
        discoveryManager.releaseAll()
    }
}
