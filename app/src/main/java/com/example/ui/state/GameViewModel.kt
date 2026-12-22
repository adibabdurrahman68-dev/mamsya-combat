package com.example.ui.state

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.GameRoom
import com.example.data.GameSettings
import com.example.data.GameSoundEngine
import com.example.data.MatchRecord
import com.example.data.MultiplayerRepository
import com.example.data.PlayerProfile
import com.example.data.SettingsRepository
import com.example.game.characters.ArenaCatalog
import com.example.game.characters.FighterRoster
import com.example.game.engine.AiDifficulty
import com.example.game.engine.GameInputAction
import com.example.game.engine.GraphicsQuality
import com.example.game.engine.InputMappingConfig
import com.example.game.engine.InputPreset
import com.example.game.engine.MatchResultSummary
import com.example.network.ConnectionStatus
import com.example.network.MultiplayerSocketClient
import com.example.network.NetMatchResult
import com.example.network.NetMatchSnapshot
import com.example.network.NetOnlinePlayer
import com.example.network.NetOpponentStatus
import com.example.network.NetRoomState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

sealed interface AsyncUiState<out T> {
    data object Idle : AsyncUiState<Nothing>
    data object Loading : AsyncUiState<Nothing>
    data class Success<T>(val data: T) : AsyncUiState<T>
    data class Error(val message: String) : AsyncUiState<Nothing>
}

data class GameUiState(
    val backStack: List<GameScreen> = listOf(GameScreen.MAIN_MENU),
    val p1FighterId: String = FighterRoster.RAFLY.id,
    val p2FighterId: String = FighterRoster.HASIF.id,
    val arenaId: String = ArenaCatalog.CITADEL.id,
    val matchMode: MatchMode = MatchMode.LOCAL_AI,
    val activeRoomId: String? = null,
    val lastMatchSummary: MatchResultSummary? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val isBusy: Boolean = false,
) {
    val currentScreen: GameScreen get() = backStack.lastOrNull() ?: GameScreen.MAIN_MENU
}

@OptIn(ExperimentalCoroutinesApi::class)
class GameViewModel(
    private val multiplayerRepository: MultiplayerRepository,
    private val settingsRepository: SettingsRepository,
    private val auth: FirebaseAuth = Firebase.auth,
) : ViewModel() {

    private val _uiState = MutableStateFlow(GameUiState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    private val _currentUser = MutableStateFlow<FirebaseUser?>(auth.currentUser)
    val currentUser: StateFlow<FirebaseUser?> = _currentUser.asStateFlow()

    private val _openRoomsState = MutableStateFlow<AsyncUiState<List<GameRoom>>>(AsyncUiState.Idle)
    val openRoomsState: StateFlow<AsyncUiState<List<GameRoom>>> = _openRoomsState.asStateFlow()

    private val _activeRoomState = MutableStateFlow<AsyncUiState<GameRoom?>>(AsyncUiState.Idle)
    val activeRoomState: StateFlow<AsyncUiState<GameRoom?>> = _activeRoomState.asStateFlow()

    private val _profileState = MutableStateFlow<PlayerProfile?>(null)
    val profileState: StateFlow<PlayerProfile?> = _profileState.asStateFlow()

    private val _matchHistoryState = MutableStateFlow<List<MatchRecord>>(emptyList())
    val matchHistoryState: StateFlow<List<MatchRecord>> = _matchHistoryState.asStateFlow()

    val settings: StateFlow<GameSettings> = settingsRepository.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = GameSettings(),
        )

    private var roomsJob: Job? = null
    private var activeRoomJob: Job? = null
    private var profileJob: Job? = null
    private var historyJob: Job? = null

    val socketClient = MultiplayerSocketClient()

    val connectionStatus: StateFlow<ConnectionStatus> = socketClient.connectionStatus
    val onlinePlayers: StateFlow<Int> = socketClient.onlinePlayers
    val onlineRoster: StateFlow<List<NetOnlinePlayer>> = socketClient.onlineRoster
    val latencyMs: StateFlow<Int?> = socketClient.latencyMs
    val netOpenRooms: StateFlow<List<NetRoomState>> = socketClient.openRooms
    val netActiveRoom: StateFlow<NetRoomState?> = socketClient.activeRoom
    val localSlot: StateFlow<Int> = socketClient.localSlot
    val countdownSeconds: StateFlow<Int?> = socketClient.countdownSeconds
    val lobbyNotice: StateFlow<String?> = socketClient.lobbyNotice
    val opponentStatus: StateFlow<NetOpponentStatus> = socketClient.opponentStatus

    private val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        val user = firebaseAuth.currentUser
        _currentUser.value = user
        if (user != null) {
            onUserAuthenticated(user)
        } else {
            detachCloudListeners()
            socketClient.disconnect()
            _profileState.value = null
            _matchHistoryState.value = emptyList()
            _openRoomsState.value = AsyncUiState.Idle
            _activeRoomState.value = AsyncUiState.Idle
        }
    }

    init {
        auth.addAuthStateListener(authListener)
        viewModelScope.launch {
            settings.collect { current ->
                GameSoundEngine.volume = current.sfxVolume
            }
        }
        observeSocketEvents()
    }

    private fun observeSocketEvents() {
        viewModelScope.launch {
            socketClient.lastError.collect { err ->
                if (!err.isNullOrBlank()) {
                    _uiState.update { it.copy(errorMessage = err, isBusy = false) }
                }
            }
        }
        viewModelScope.launch {
            socketClient.activeRoom.collect { room ->
                if (room != null && _uiState.value.currentScreen == GameScreen.ONLINE_MULTIPLAYER) {
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            activeRoomId = room.roomId,
                            matchMode = MatchMode.ONLINE_ROOM,
                            statusMessage = "Connected to room ${room.roomCode}.",
                        )
                    }
                    navigateTo(GameScreen.ROOM_LOBBY)
                }
            }
        }
        viewModelScope.launch {
            socketClient.matchStartEvents.collect { snap ->
                launchOnlineBattleFromSocket(snap)
            }
        }
        viewModelScope.launch {
            socketClient.matchResultEvents.collect { result ->
                onServerMatchResult(result)
            }
        }
        viewModelScope.launch {
            socketClient.leftRoomEvents.collect {
                _uiState.update { it.copy(activeRoomId = null, matchMode = MatchMode.LOCAL_AI) }
                val cur = _uiState.value.currentScreen
                if (cur == GameScreen.ROOM_LOBBY || cur == GameScreen.BATTLE || cur == GameScreen.VICTORY) {
                    _uiState.update { state ->
                        val existingIdx = state.backStack.indexOfLast { it == GameScreen.ONLINE_MULTIPLAYER }
                        if (existingIdx >= 0) {
                            state.copy(backStack = state.backStack.take(existingIdx + 1))
                        } else {
                            val base = if (state.backStack.size > 1) state.backStack.dropLast(1) else emptyList()
                            state.copy(backStack = base + GameScreen.ONLINE_MULTIPLAYER)
                        }
                    }
                }
            }
        }
    }

    private fun onUserAuthenticated(user: FirebaseUser) {
        val displayName = user.displayName?.trim()?.take(24).takeUnless { it.isNullOrBlank() }
            ?: settings.value.playerAlias
        viewModelScope.launch {
            multiplayerRepository.ensureProfile(displayName, _uiState.value.p1FighterId)
            settingsRepository.updateSettings { it.copy(playerAlias = displayName) }
        }
        startProfileListeners(user.uid)
        if (_uiState.value.currentScreen == GameScreen.ONLINE_MULTIPLAYER && settings.value.matchServerUrl.isNotBlank()) {
            connectMatchServer(settings.value.matchServerUrl)
        }
    }

    private fun startProfileListeners(uid: String) {
        profileJob?.cancel()
        profileJob = viewModelScope.launch {
            multiplayerRepository.observeProfile(uid)
                .catch { error ->
                    val fsErr = extractFirestoreException(error)
                    if (fsErr == null && error is CancellationException) throw error
                    Log.w(TAG, "Profile listener error", fsErr ?: error)
                }
                .collect { profile ->
                    _profileState.value = profile
                }
        }

        historyJob?.cancel()
        historyJob = viewModelScope.launch {
            multiplayerRepository.observeMatchHistory(uid)
                .catch { error ->
                    val fsErr = extractFirestoreException(error)
                    if (fsErr == null && error is CancellationException) throw error
                    Log.w(TAG, "History listener error", fsErr ?: error)
                }
                .collect { records ->
                    _matchHistoryState.value = records
                }
        }
    }

    // Online rooms and combat state are served strictly by the authoritative WebSocket server.

    private fun detachCloudListeners() {
        roomsJob?.cancel()
        roomsJob = null
        activeRoomJob?.cancel()
        activeRoomJob = null
        profileJob?.cancel()
        profileJob = null
        historyJob?.cancel()
        historyJob = null
    }

    // --- Navigation Helpers (preserves all 8 screens cleanly) ---

    fun navigateTo(screen: GameScreen) {
        clearMessages()
        _uiState.update { state ->
            val updated = if (state.backStack.lastOrNull() == screen) {
                state.backStack
            } else {
                state.backStack + screen
            }
            state.copy(backStack = updated)
        }
        if (screen == GameScreen.ONLINE_MULTIPLAYER && _currentUser.value != null) {
            val savedUrl = settings.value.matchServerUrl
            if (savedUrl.isNotBlank()) connectMatchServer(savedUrl)
        }
    }

    fun replaceTop(screen: GameScreen) {
        clearMessages()
        _uiState.update { state ->
            val base = if (state.backStack.size > 1) state.backStack.dropLast(1) else emptyList()
            state.copy(backStack = base + screen)
        }
    }

    fun goHome() {
        clearMessages()
        activeRoomJob?.cancel()
        roomsJob?.cancel()
        _uiState.update { it.copy(backStack = listOf(GameScreen.MAIN_MENU)) }
    }

    fun navigateBack(): Boolean {
        clearMessages()
        val stack = _uiState.value.backStack
        if (stack.size <= 1) return false
        val popped = stack.last()
        val nextStack = stack.dropLast(1)
        if (popped == GameScreen.ONLINE_MULTIPLAYER) roomsJob?.cancel()
        if (popped == GameScreen.ROOM_LOBBY) {
            activeRoomJob?.cancel()
            _uiState.update { it.copy(activeRoomId = null, backStack = nextStack) }
            return true
        }
        _uiState.update { it.copy(backStack = nextStack) }
        return true
    }

    // --- Selection Helpers ---

    fun selectP1Fighter(id: String) {
        _uiState.update { it.copy(p1FighterId = id) }
    }

    fun selectP2Fighter(id: String) {
        _uiState.update { it.copy(p2FighterId = id) }
    }

    fun selectArena(id: String) {
        _uiState.update { it.copy(arenaId = id) }
    }

    fun startLocalMatchFlow() {
        _uiState.update { it.copy(matchMode = MatchMode.LOCAL_AI) }
        navigateTo(GameScreen.CHARACTER_SELECTION)
    }

    fun startTrainingFlow() {
        _uiState.update { it.copy(matchMode = MatchMode.TRAINING) }
        navigateTo(GameScreen.BATTLE)
    }

    fun enterBattle() {
        navigateTo(GameScreen.BATTLE)
    }

    fun rematch() {
        replaceTop(GameScreen.BATTLE)
    }

    fun onMatchCompleted(summary: MatchResultSummary) {
        _uiState.update { it.copy(lastMatchSummary = summary) }
        val user = _currentUser.value
        val activeRoom = (_activeRoomState.value as? AsyncUiState.Success)?.data
        if (user != null && !summary.isTraining) {
            viewModelScope.launch {
                val outcome = if (summary.winnerIndex == 0) "WIN" else "LOSS"
                val modeStr = if (summary.isOnlineMatch) "ONLINE_ROOM" else "LOCAL_AI"
                multiplayerRepository.recordMatchResult(
                    opponentName = summary.opponentName,
                    myFighterId = summary.p1FighterId,
                    opponentFighterId = summary.p2FighterId,
                    arenaId = summary.arenaId,
                    mode = modeStr,
                    outcome = outcome,
                    roundsWon = summary.roundsWonP1,
                    roundsLost = summary.roundsWonP2,
                    maxCombo = summary.maxComboP1,
                    damageDealt = summary.damageDealtP1,
                )
                if (summary.isOnlineMatch && activeRoom != null && activeRoom.status == "in_progress") {
                    val winnerUid = if (summary.winnerIndex == 0) user.uid else (
                        if (activeRoom.hostUid == user.uid) (activeRoom.guestUid ?: user.uid)
                        else activeRoom.hostUid
                    )
                    multiplayerRepository.finishRoomMatch(activeRoom.id, winnerUid)
                }
            }
        }
        replaceTop(GameScreen.VICTORY)
    }

    // --- Authoritative WebSocket Online Multiplayer Actions ---
    // Firestore is NEVER used for per-frame fighter coordinates — strictly profile & match history.

    fun saveAndConnectMatchServer(url: String) {
        val trimmed = url.trim().take(200)
        viewModelScope.launch {
            settingsRepository.updateSettings { it.copy(matchServerUrl = trimmed) }
        }
        if (trimmed.isBlank()) {
            socketClient.disconnect()
            return
        }
        connectMatchServer(trimmed)
    }

    fun connectMatchServer(url: String = settings.value.matchServerUrl) {
        val user = _currentUser.value ?: run {
            _uiState.update { it.copy(errorMessage = "Silakan masuk dengan Google terlebih dahulu.") }
            return
        }
        if (url.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Masukkan URL server multiplayer terlebih dahulu.") }
            return
        }
        val alias = _profileState.value?.displayName ?: settings.value.playerAlias
        val rp = (_profileState.value?.rankPoints ?: 1000L).toInt()
        clearMessages()
        socketClient.connect(
            url = url,
            uid = user.uid,
            displayName = alias,
            fighterId = _uiState.value.p1FighterId,
            rankPoints = rp,
            idTokenProvider = {
                runCatching { user.getIdToken(false).await().token }.getOrNull()
            },
        )
    }

    fun disconnectMatchServer() {
        socketClient.disconnect()
    }

    fun refreshOnlineLobbies() {
        if (socketClient.connectionStatus.value == ConnectionStatus.CONNECTED) {
            socketClient.refreshLobbyList()
        } else if (settings.value.matchServerUrl.isNotBlank()) {
            connectMatchServer(settings.value.matchServerUrl)
        }
    }

    fun selectOnlineHubFighter(fighterId: String) {
        selectP1Fighter(fighterId)
        val alias = _profileState.value?.displayName ?: settings.value.playerAlias
        val rp = (_profileState.value?.rankPoints ?: 1000L).toInt()
        socketClient.updatePresence(fighterId, alias, rp)
    }

    fun quickMatchOnline() {
        if (_currentUser.value == null) {
            _uiState.update { it.copy(errorMessage = "Silakan masuk dengan Google terlebih dahulu.") }
            return
        }
        if (socketClient.connectionStatus.value != ConnectionStatus.CONNECTED) {
            _uiState.update { it.copy(errorMessage = "Hubungkan ke server multiplayer terlebih dahulu.") }
            return
        }
        _uiState.update { it.copy(isBusy = true, errorMessage = null) }
        socketClient.quickMatch(_uiState.value.p1FighterId, _uiState.value.arenaId)
    }

    fun createOnlineRoom(roomName: String) {
        if (_currentUser.value == null) {
            _uiState.update { it.copy(errorMessage = "Silakan masuk dengan Google terlebih dahulu.") }
            return
        }
        if (socketClient.connectionStatus.value != ConnectionStatus.CONNECTED) {
            _uiState.update { it.copy(errorMessage = "Hubungkan ke server multiplayer terlebih dahulu.") }
            return
        }
        _uiState.update { it.copy(isBusy = true, errorMessage = null) }
        socketClient.createRoom(roomName, _uiState.value.p1FighterId, _uiState.value.arenaId)
    }

    fun joinRoomById(roomId: String) {
        if (socketClient.connectionStatus.value != ConnectionStatus.CONNECTED) {
            _uiState.update { it.copy(errorMessage = "Hubungkan ke server multiplayer terlebih dahulu.") }
            return
        }
        _uiState.update { it.copy(isBusy = true, errorMessage = null) }
        socketClient.joinRoomById(roomId, _uiState.value.p1FighterId)
    }

    fun joinRoomByCode(code: String) {
        if (socketClient.connectionStatus.value != ConnectionStatus.CONNECTED) {
            _uiState.update { it.copy(errorMessage = "Hubungkan ke server multiplayer terlebih dahulu.") }
            return
        }
        _uiState.update { it.copy(isBusy = true, errorMessage = null) }
        socketClient.joinRoomByCode(code, _uiState.value.p1FighterId)
    }

    fun updateLobbyFighter(fighterId: String) {
        selectP1Fighter(fighterId)
        socketClient.selectFighter(fighterId)
    }

    fun updateLobbyArena(arenaId: String) {
        val room = socketClient.activeRoom.value ?: return
        val uid = _currentUser.value?.uid ?: return
        if (room.p1?.uid != uid) return
        selectArena(arenaId)
        socketClient.selectArena(arenaId)
    }

    fun toggleLobbyReady() {
        val room = socketClient.activeRoom.value ?: return
        val slot = socketClient.localSlot.value
        val myReady = if (slot == 0) room.p1?.ready == true else room.p2?.ready == true
        socketClient.setReady(!myReady)
    }

    fun startOnlineMatch() {
        val room = socketClient.activeRoom.value ?: return
        if (socketClient.localSlot.value != 0 || !room.canStart) return
        socketClient.startMatch()
    }

    fun requestOnlineRematch() {
        socketClient.requestRematch()
    }

    private fun launchOnlineBattleFromSocket(snap: NetMatchSnapshot) {
        val room = socketClient.activeRoom.value
        _uiState.update {
            it.copy(
                p1FighterId = snap.p1.fighterId,
                p2FighterId = snap.p2.fighterId,
                arenaId = room?.arenaId ?: it.arenaId,
                matchMode = MatchMode.ONLINE_ROOM,
            )
        }
        replaceTop(GameScreen.BATTLE)
    }

    private fun onServerMatchResult(result: NetMatchResult) {
        val user = _currentUser.value
        val mySlot = socketClient.localSlot.value
        val room = socketClient.activeRoom.value
        val didIWin = result.winnerSlot == mySlot
        val oppName = if (mySlot == 0) (room?.p2?.name ?: "Online Rival") else (room?.p1?.name ?: "Host Rival")
        val myFighterId = if (mySlot == 0) result.p1FighterId else result.p2FighterId
        val oppFighterId = if (mySlot == 0) result.p2FighterId else result.p1FighterId
        val roundsWonMe = if (mySlot == 0) result.roundsWonP1 else result.roundsWonP2
        val roundsWonOpp = if (mySlot == 0) result.roundsWonP2 else result.roundsWonP1
        val maxComboMe = if (mySlot == 0) result.maxComboP1 else result.maxComboP2
        val dmgMe = if (mySlot == 0) result.damageDealtP1 else result.damageDealtP2
        val dmgOpp = if (mySlot == 0) result.damageDealtP2 else result.damageDealtP1

        val summary = MatchResultSummary(
            winnerIndex = if (didIWin) 0 else 1,
            p1FighterId = myFighterId,
            p2FighterId = oppFighterId,
            opponentName = oppName,
            arenaId = result.arenaId,
            roundsWonP1 = roundsWonMe,
            roundsWonP2 = roundsWonOpp,
            maxComboP1 = maxComboMe,
            damageDealtP1 = dmgMe,
            damageDealtP2 = dmgOpp,
            finalTimeRemaining = result.finalTimeRemaining,
            isOnlineMatch = true,
            isTraining = false,
            serverVerified = result.serverVerified,
            forfeit = result.forfeit,
        )
        _uiState.update { it.copy(lastMatchSummary = summary) }

        if (user != null) {
            viewModelScope.launch {
                multiplayerRepository.recordMatchResult(
                    opponentName = oppName,
                    myFighterId = myFighterId,
                    opponentFighterId = oppFighterId,
                    arenaId = result.arenaId,
                    mode = "ONLINE_ROOM",
                    outcome = if (didIWin) "WIN" else "LOSS",
                    roundsWon = roundsWonMe,
                    roundsLost = roundsWonOpp,
                    maxCombo = maxComboMe,
                    damageDealt = dmgMe,
                )
            }
        }
        replaceTop(GameScreen.VICTORY)
    }

    fun leaveCurrentRoom() {
        if (socketClient.activeRoom.value != null) {
            socketClient.leaveRoom()
        } else {
            _uiState.update { it.copy(activeRoomId = null, matchMode = MatchMode.LOCAL_AI) }
            navigateBack()
        }
    }

    // --- Settings Actions ---

    fun updatePlayerAlias(name: String) {
        val trimmed = name.take(24)
        viewModelScope.launch {
            settingsRepository.updateSettings { it.copy(playerAlias = trimmed) }
            if (_currentUser.value != null && trimmed.isNotBlank()) {
                multiplayerRepository.updateProfileNameAndFavorite(trimmed, _uiState.value.p1FighterId)
            }
        }
    }

    fun updateSfxVolume(volume: Float) {
        viewModelScope.launch { settingsRepository.updateSettings { it.copy(sfxVolume = volume) } }
    }

    fun updateHaptics(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.updateSettings { it.copy(hapticsEnabled = enabled) } }
    }

    fun updateScreenShake(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.updateSettings { it.copy(screenShakeEnabled = enabled) } }
    }

    fun updateControlScale(scale: Float) {
        viewModelScope.launch { settingsRepository.updateSettings { it.copy(controlScale = scale) } }
    }

    fun updateRoundDuration(seconds: Int) {
        viewModelScope.launch { settingsRepository.updateSettings { it.copy(roundDurationSeconds = seconds) } }
    }

    fun updateAiDifficulty(difficulty: AiDifficulty) {
        viewModelScope.launch { settingsRepository.updateSettings { it.copy(aiDifficulty = difficulty) } }
    }

    fun updateGraphicsQuality(quality: GraphicsQuality) {
        viewModelScope.launch { settingsRepository.updateSettings { it.copy(graphicsQuality = quality) } }
    }

    fun updateHighContrastHud(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.updateSettings { it.copy(highContrastHud = enabled) } }
    }

    fun updateInputPreset(preset: InputPreset) {
        viewModelScope.launch {
            settingsRepository.updateSettings { current ->
                current.copy(
                    inputMapping = current.inputMapping.copy(
                        preset = preset,
                        keyBindings = InputMappingConfig.defaultBindings(preset),
                    )
                )
            }
        }
    }

    fun updateSwapTouchSides(swapped: Boolean) {
        viewModelScope.launch {
            settingsRepository.updateSettings { current ->
                current.copy(inputMapping = current.inputMapping.copy(swapTouchSides = swapped))
            }
        }
    }

    fun updateKeyBinding(action: GameInputAction, keyCode: Int) {
        viewModelScope.launch {
            settingsRepository.updateSettings { current ->
                current.copy(inputMapping = current.inputMapping.withBinding(action, keyCode))
            }
        }
    }

    fun resetInputBindings() {
        viewModelScope.launch {
            settingsRepository.updateSettings { current ->
                val defaultPreset = InputPreset.CLASSIC_WASD
                current.copy(
                    inputMapping = InputMappingConfig(
                        preset = defaultPreset,
                        swapTouchSides = false,
                        keyBindings = InputMappingConfig.defaultBindings(defaultPreset),
                    )
                )
            }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, statusMessage = null) }
    }

    fun setErrorMessage(message: String) {
        _uiState.update { it.copy(errorMessage = message) }
    }

    fun setStatusMessage(message: String) {
        _uiState.update { it.copy(statusMessage = message) }
    }

    private fun extractFirestoreException(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    override fun onCleared() {
        super.onCleared()
        auth.removeAuthStateListener(authListener)
        detachCloudListeners()
        socketClient.release()
    }

    private companion object {
        const val TAG = "GameViewModel"
    }
}
