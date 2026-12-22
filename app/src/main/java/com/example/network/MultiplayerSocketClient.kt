package com.example.network

import android.util.Log
import com.example.game.engine.ControlInput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.min

/**
 * Authoritative multiplayer WebSocket client using OkHttp.
 * Handles Firebase ID token auth, room lifecycle, RTT ping/pong, input throttling (<= 30 Hz),
 * automatic exponential-backoff reconnect with issued reconnectToken, and snapshot interpolation.
 */
class MultiplayerSocketClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS) // Keep open for WebSocket frames
        .pingInterval(15, TimeUnit.SECONDS)
        .build(),
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var webSocket: WebSocket? = null
    private var serverUrl: String = ""
    private var authUid: String = ""
    private var authDisplayName: String = "Challenger"
    private var authFighterId: String = "rafly"
    private var authRankPoints: Int = 1000
    private var authIdTokenProvider: (suspend () -> String?)? = null
    private var manualDisconnect = true
    private var reconnectAttempt = 0
    private var reconnectJob: Job? = null
    private var pingJob: Job? = null

    private var reconnectToken: String? = null
    private var lastRoomCode: String? = null
    private var lastSentInputMs: Long = 0L
    private val inputSeq = AtomicInteger(0)

    val interpolator = SnapshotInterpolator()

    private val _connectionStatus = MutableStateFlow(ConnectionStatus.DISCONNECTED)
    val connectionStatus: StateFlow<ConnectionStatus> = _connectionStatus.asStateFlow()

    private val _onlinePlayers = MutableStateFlow(0)
    val onlinePlayers: StateFlow<Int> = _onlinePlayers.asStateFlow()

    private val _latencyMs = MutableStateFlow<Int?>(null)
    val latencyMs: StateFlow<Int?> = _latencyMs.asStateFlow()

    private val _openRooms = MutableStateFlow<List<NetRoomState>>(emptyList())
    val openRooms: StateFlow<List<NetRoomState>> = _openRooms.asStateFlow()

    private val _onlineRoster = MutableStateFlow<List<NetOnlinePlayer>>(emptyList())
    val onlineRoster: StateFlow<List<NetOnlinePlayer>> = _onlineRoster.asStateFlow()

    private val _activeRoom = MutableStateFlow<NetRoomState?>(null)
    val activeRoom: StateFlow<NetRoomState?> = _activeRoom.asStateFlow()

    private val _localSlot = MutableStateFlow(0)
    val localSlot: StateFlow<Int> = _localSlot.asStateFlow()

    private val _countdownSeconds = MutableStateFlow<Int?>(null)
    val countdownSeconds: StateFlow<Int?> = _countdownSeconds.asStateFlow()

    private val _lobbyNotice = MutableStateFlow<String?>(null)
    val lobbyNotice: StateFlow<String?> = _lobbyNotice.asStateFlow()

    private val _latestSnapshot = MutableStateFlow<NetMatchSnapshot?>(null)
    val latestSnapshot: StateFlow<NetMatchSnapshot?> = _latestSnapshot.asStateFlow()

    private val _opponentStatus = MutableStateFlow(NetOpponentStatus(connected = true, graceMs = 0L))
    val opponentStatus: StateFlow<NetOpponentStatus> = _opponentStatus.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private val _lastErrorCode = MutableStateFlow<String?>(null)
    val lastErrorCode: StateFlow<String?> = _lastErrorCode.asStateFlow()

    private val _matchStartEvents = MutableSharedFlow<NetMatchSnapshot>(extraBufferCapacity = 4)
    val matchStartEvents: SharedFlow<NetMatchSnapshot> = _matchStartEvents.asSharedFlow()

    private val _matchResultEvents = MutableSharedFlow<NetMatchResult>(extraBufferCapacity = 4)
    val matchResultEvents: SharedFlow<NetMatchResult> = _matchResultEvents.asSharedFlow()

    private val _leftRoomEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val leftRoomEvents: SharedFlow<Unit> = _leftRoomEvents.asSharedFlow()

    fun connect(
        url: String,
        uid: String,
        displayName: String,
        fighterId: String = "rafly",
        rankPoints: Int = 1000,
        idTokenProvider: suspend () -> String?,
    ) {
        val normalized = normalizeWsUrl(url)
        if (normalized == null) {
            _lastError.value = "Masukkan URL WebSocket yang valid (wss://... atau ws://...)."
            _connectionStatus.value = ConnectionStatus.DISCONNECTED
            return
        }

        // Reuse existing healthy connection to the same server URL
        if (serverUrl == normalized && authUid == uid &&
            (_connectionStatus.value == ConnectionStatus.CONNECTED ||
                _connectionStatus.value == ConnectionStatus.CONNECTING ||
                _connectionStatus.value == ConnectionStatus.AUTHENTICATING)
        ) {
            return
        }

        manualDisconnect = false
        serverUrl = normalized
        authUid = uid
        authDisplayName = displayName.trim().take(24).ifEmpty { "Challenger" }
        authFighterId = fighterId
        authRankPoints = rankPoints
        authIdTokenProvider = idTokenProvider
        reconnectAttempt = 0
        _lastError.value = null
        _lastErrorCode.value = null
        openSocket(isReconnect = false)
    }

    fun disconnect() {
        manualDisconnect = true
        reconnectJob?.cancel()
        reconnectJob = null
        pingJob?.cancel()
        pingJob = null
        reconnectToken = null
        lastRoomCode = null
        webSocket?.close(1000, "Client closed")
        webSocket = null
        _connectionStatus.value = ConnectionStatus.DISCONNECTED
        _latencyMs.value = null
        _onlinePlayers.value = 0
        _openRooms.value = emptyList()
        _onlineRoster.value = emptyList()
        _activeRoom.value = null
        _countdownSeconds.value = null
        _lobbyNotice.value = null
        _latestSnapshot.value = null
        interpolator.reset()
    }

    fun clearError() {
        _lastError.value = null
        _lastErrorCode.value = null
    }

    private fun openSocket(isReconnect: Boolean) {
        webSocket?.cancel()
        _connectionStatus.value = if (isReconnect) ConnectionStatus.RECONNECTING else ConnectionStatus.CONNECTING

        val request = try {
            Request.Builder().url(serverUrl).build()
        } catch (e: IllegalArgumentException) {
            _lastError.value = "Invalid server URL."
            _connectionStatus.value = ConnectionStatus.DISCONNECTED
            return
        }

        webSocket = httpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                if (this@MultiplayerSocketClient.webSocket !== webSocket) return
                _connectionStatus.value = ConnectionStatus.AUTHENTICATING
                scope.launch {
                    val token = runCatching { authIdTokenProvider?.invoke() }.getOrNull()
                    val authJson = JSONObject().apply {
                        put("type", "auth")
                        put("uid", authUid)
                        put("displayName", authDisplayName)
                        put("fighterId", authFighterId)
                        put("rankPoints", authRankPoints)
                        if (!token.isNullOrBlank()) put("idToken", token)
                    }
                    sendJson(authJson)
                }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (this@MultiplayerSocketClient.webSocket !== webSocket) return
                handleMessage(text)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (this@MultiplayerSocketClient.webSocket !== webSocket) return
                Log.w(TAG, "WebSocket failure: ${t.message}")
                pingJob?.cancel()
                if (!manualDisconnect) {
                    _lastError.value = t.message ?: "Connection lost. Reconnecting..."
                    scheduleReconnect()
                } else {
                    _connectionStatus.value = ConnectionStatus.DISCONNECTED
                }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (this@MultiplayerSocketClient.webSocket !== webSocket) return
                pingJob?.cancel()
                if (!manualDisconnect && code != 1000) {
                    scheduleReconnect()
                } else {
                    _connectionStatus.value = ConnectionStatus.DISCONNECTED
                }
            }
        })
    }

    private fun scheduleReconnect() {
        if (manualDisconnect || reconnectJob?.isActive == true) return
        val delayMs = min(8000L, 1000L shl min(reconnectAttempt, 3))
        reconnectAttempt += 1
        _connectionStatus.value = ConnectionStatus.RECONNECTING
        reconnectJob = scope.launch {
            delay(delayMs)
            reconnectJob = null
            if (!manualDisconnect && serverUrl.isNotBlank()) {
                openSocket(isReconnect = true)
            }
        }
    }

    private fun startPingLoop() {
        pingJob?.cancel()
        pingJob = scope.launch {
            while (isActive && _connectionStatus.value == ConnectionStatus.CONNECTED) {
                sendJson(JSONObject().apply {
                    put("type", "ping")
                    put("clientTs", System.currentTimeMillis())
                })
                delay(2500L)
            }
        }
    }

    private fun handleMessage(raw: String) {
        val msg = runCatching { JSONObject(raw) }.getOrNull() ?: return
        when (msg.optString("type")) {
            "pong" -> {
                val clientTs = msg.optLong("clientTs", 0L)
                if (clientTs > 0L) {
                    val rtt = (System.currentTimeMillis() - clientTs).coerceIn(0L, 9999L).toInt()
                    _latencyMs.value = rtt
                }
            }

            "auth_ok" -> {
                reconnectAttempt = 0
                _connectionStatus.value = ConnectionStatus.CONNECTED
                _onlinePlayers.value = msg.optInt("onlinePlayers", 1)
                msg.optJSONArray("players")?.let { _onlineRoster.value = NetJsonParser.parseOnlinePlayers(it) }
                _lastError.value = null
                _lastErrorCode.value = null
                startPingLoop()
                // Attempt seamless slot recovery if we dropped from an active room
                val savedCode = lastRoomCode
                val savedToken = reconnectToken
                if (!savedCode.isNullOrBlank() && !savedToken.isNullOrBlank()) {
                    sendJson(JSONObject().apply {
                        put("type", "join_room")
                        put("roomCode", savedCode)
                        put("reconnectToken", savedToken)
                    })
                } else {
                    refreshLobbyList()
                }
            }

            "lobby_list" -> {
                _onlinePlayers.value = msg.optInt("onlinePlayers", _onlinePlayers.value)
                _openRooms.value = NetJsonParser.parseRoomList(msg.optJSONArray("rooms"))
                msg.optJSONArray("players")?.let { _onlineRoster.value = NetJsonParser.parseOnlinePlayers(it) }
            }

            "room_joined" -> {
                val room = msg.optJSONObject("room")?.let(NetJsonParser::parseRoom) ?: return
                _localSlot.value = msg.optInt("slot", 0)
                reconnectToken = msg.optString("reconnectToken").takeIf { it.isNotBlank() }
                lastRoomCode = room.roomCode
                _activeRoom.value = room
                _opponentStatus.value = NetOpponentStatus(connected = true, graceMs = 0L)
                _lobbyNotice.value = null
                _lastError.value = null
                _lastErrorCode.value = null
            }

            "room_update" -> {
                val room = msg.optJSONObject("room")?.let(NetJsonParser::parseRoom) ?: return
                _activeRoom.value = room
                if (room.status != "countdown") {
                    _countdownSeconds.value = null
                }
            }

            "countdown" -> {
                _lobbyNotice.value = null
                _countdownSeconds.value = msg.optInt("seconds", 0)
            }

            "countdown_cancelled" -> {
                _countdownSeconds.value = null
                _lobbyNotice.value = msg.optString("reason", "Countdown dibatalkan.")
            }

            "match_start" -> {
                _countdownSeconds.value = null
                _lobbyNotice.value = null
                interpolator.reset()
                inputSeq.set(0)
                val snapObj = msg.optJSONObject("snapshot")
                if (snapObj != null) {
                    val snap = NetJsonParser.parseSnapshot(snapObj)
                    interpolator.pushSnapshot(snap, _localSlot.value)
                    _latestSnapshot.value = snap
                    _matchStartEvents.tryEmit(snap)
                }
            }

            "state_snapshot" -> {
                val snapObj = msg.optJSONObject("snapshot") ?: return
                val snap = NetJsonParser.parseSnapshot(snapObj)
                interpolator.pushSnapshot(snap, _localSlot.value)
                _latestSnapshot.value = snap
            }

            "match_result" -> {
                val resObj = msg.optJSONObject("result") ?: return
                _matchResultEvents.tryEmit(NetJsonParser.parseMatchResult(resObj))
            }

            "opponent_status" -> {
                val isConn = msg.optBoolean("connected", true)
                _opponentStatus.value = NetOpponentStatus(
                    connected = isConn,
                    graceMs = msg.optLong("graceMs", 0L),
                )
                if (!isConn) {
                    _lobbyNotice.value = "Pemain lawan terputus. Menunggu reconnect..."
                } else {
                    _lobbyNotice.value = null
                }
            }

            "left_room" -> {
                reconnectToken = null
                lastRoomCode = null
                _activeRoom.value = null
                _countdownSeconds.value = null
                _lobbyNotice.value = null
                _latestSnapshot.value = null
                interpolator.reset()
                _leftRoomEvents.tryEmit(Unit)
            }

            "error" -> {
                val code = msg.optString("code", "SERVER_ERROR")
                val message = msg.optString("message", "Server error.")
                _lastErrorCode.value = code
                _lastError.value = message
                // If reconnect token expired/invalid or reconnecting to a vanished room, clear stale session
                if (code == "INVALID_RECONNECT_TOKEN" ||
                    message.contains("Invalid reconnect token", ignoreCase = true)
                ) {
                    reconnectToken = null
                    lastRoomCode = null
                    _activeRoom.value = null
                } else if (code == "ROOM_NOT_FOUND" && _activeRoom.value == null) {
                    reconnectToken = null
                    lastRoomCode = null
                }
            }
        }
    }

    // --- Outbound Lobby & Match Actions ---

    fun refreshLobbyList() {
        sendJson(JSONObject().apply { put("type", "list_rooms") })
    }

    fun updatePresence(fighterId: String, displayName: String, rankPoints: Int) {
        if (_connectionStatus.value != ConnectionStatus.CONNECTED) return
        sendJson(JSONObject().apply {
            put("type", "update_presence")
            put("fighterId", fighterId)
            put("displayName", displayName.trim().take(24))
            put("rankPoints", rankPoints)
        })
    }

    fun quickMatch(fighterId: String, arenaId: String) {
        sendJson(JSONObject().apply {
            put("type", "quick_match")
            put("fighterId", fighterId)
            put("arenaId", arenaId)
        })
    }

    fun createRoom(roomName: String, fighterId: String, arenaId: String) {
        sendJson(JSONObject().apply {
            put("type", "create_room")
            put("roomName", roomName.trim().take(32))
            put("fighterId", fighterId)
            put("arenaId", arenaId)
        })
    }

    fun joinRoomByCode(roomCodeOrId: String, fighterId: String) {
        val cleaned = roomCodeOrId.trim().filter { it.isLetterOrDigit() || it == '-' }.take(36)
        sendJson(JSONObject().apply {
            put("type", "join_room")
            put("roomCode", cleaned)
            put("fighterId", fighterId)
        })
    }

    fun joinRoomById(roomId: String, fighterId: String) {
        sendJson(JSONObject().apply {
            put("type", "join_room")
            put("roomId", roomId)
            put("fighterId", fighterId)
        })
    }

    fun selectFighter(fighterId: String) {
        sendJson(JSONObject().apply {
            put("type", "select_fighter")
            put("fighterId", fighterId)
        })
    }

    fun selectArena(arenaId: String) {
        sendJson(JSONObject().apply {
            put("type", "select_arena")
            put("arenaId", arenaId)
        })
    }

    fun setReady(ready: Boolean) {
        sendJson(JSONObject().apply {
            put("type", "set_ready")
            put("ready", ready)
        })
    }

    fun startMatch() {
        sendJson(JSONObject().apply { put("type", "start_match") })
    }

    fun requestRematch() {
        sendJson(JSONObject().apply { put("type", "request_rematch") })
    }

    fun leaveRoom() {
        reconnectToken = null
        lastRoomCode = null
        sendJson(JSONObject().apply { put("type", "leave_room") })
    }

    /**
     * Streams local player control inputs (never health, damage, or coordinates) at <= 30 Hz.
     * Discrete one-shot triggers (jump, dodge, light, heavy, abilityIndex) bypass the throttle floor
     * while staying under the server's 35 Hz cap.
     */
    fun sendPlayerInput(input: ControlInput, frameDt: Float = 1f / 30f) {
        if (_connectionStatus.value != ConnectionStatus.CONNECTED) return
        val now = System.currentTimeMillis()
        val hasDiscrete = input.jump || input.dodge || input.light || input.heavy || input.abilityIndex != null
        if (!hasDiscrete && (now - lastSentInputMs) < 34L) return
        lastSentInputMs = now

        val seq = inputSeq.incrementAndGet()
        interpolator.recordLocalMoveInput(seq, input.moveLeft, input.moveRight, frameDt)

        val payload = JSONObject().apply {
            put("type", "player_input")
            put("input", JSONObject().apply {
                put("moveLeft", input.moveLeft)
                put("moveRight", input.moveRight)
                put("jump", input.jump)
                put("dodge", input.dodge)
                put("block", input.block)
                put("light", input.light)
                put("heavy", input.heavy)
                if (input.abilityIndex != null) put("abilityIndex", input.abilityIndex)
                put("seq", seq)
            })
        }
        sendJson(payload)
    }

    private fun sendJson(obj: JSONObject) {
        val ws = webSocket ?: return
        ws.send(obj.toString())
    }

    fun release() {
        disconnect()
        scope.cancel()
    }

    companion object {
        private const val TAG = "MultiplayerSocketClient"

        fun normalizeWsUrl(raw: String): String? {
            val trimmed = raw.trim().trimEnd('/')
            if (trimmed.isEmpty()) return null
            val wsUrl = when {
                trimmed.startsWith("wss://", ignoreCase = true) -> trimmed
                trimmed.startsWith("ws://", ignoreCase = true) -> trimmed
                trimmed.startsWith("https://", ignoreCase = true) -> "wss://" + trimmed.substring(8)
                trimmed.startsWith("http://", ignoreCase = true) -> "ws://" + trimmed.substring(7)
                else -> "wss://$trimmed"
            }
            return if (wsUrl.length > 6 && !wsUrl.contains(" ")) wsUrl else null
        }
    }
}
