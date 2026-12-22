package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.MultiplayerRepository
import com.example.data.SettingsRepository
import com.example.data.attemptAutoSignIn
import com.example.ui.screens.ArenaSelectionScreen
import com.example.ui.screens.BattleScreen
import com.example.ui.screens.CharacterSelectionScreen
import com.example.ui.screens.MainMenuScreen
import com.example.ui.screens.OnlineMultiplayerScreen
import com.example.ui.screens.RoomLobbyScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VictoryScreen
import com.example.ui.state.AsyncUiState
import com.example.ui.state.GameScreen
import com.example.ui.state.GameViewModel
import com.example.ui.state.MatchMode
import com.example.ui.theme.MamsyaCombatTheme
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb()),
        )
        // Immersive dark fantasy landscape presentation
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }

        setContent {
            MamsyaCombatTheme {
                MamsyaCombatApp()
            }
        }
    }
}

@Composable
fun MamsyaCombatApp() {
    val viewModel: GameViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                GameViewModel(
                    multiplayerRepository = MultiplayerRepository(db),
                    settingsRepository = SettingsRepository(app),
                )
            }
        }
    )

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    // Silent auto sign-in for returning players without blocking offline/local play
    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {},
            onUnauthenticated = {},
            scope = scope,
        )
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val connectionStatus by viewModel.connectionStatus.collectAsStateWithLifecycle()
    val onlinePlayers by viewModel.onlinePlayers.collectAsStateWithLifecycle()
    val onlineRoster by viewModel.onlineRoster.collectAsStateWithLifecycle()
    val latencyMs by viewModel.latencyMs.collectAsStateWithLifecycle()
    val netOpenRooms by viewModel.netOpenRooms.collectAsStateWithLifecycle()
    val netActiveRoom by viewModel.netActiveRoom.collectAsStateWithLifecycle()
    val localSlot by viewModel.localSlot.collectAsStateWithLifecycle()
    val countdownSeconds by viewModel.countdownSeconds.collectAsStateWithLifecycle()
    val lobbyNotice by viewModel.lobbyNotice.collectAsStateWithLifecycle()
    val opponentStatus by viewModel.opponentStatus.collectAsStateWithLifecycle()
    val profile by viewModel.profileState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    AnimatedContent(
        targetState = uiState.currentScreen,
        transitionSpec = {
            fadeIn(animationSpec = tween(220)) togetherWith fadeOut(animationSpec = tween(180))
        },
        label = "screen_transition",
    ) { screen ->
        when (screen) {
            GameScreen.MAIN_MENU -> MainMenuScreen(
                selectedFighterId = uiState.p1FighterId,
                selectedArenaId = uiState.arenaId,
                currentUser = currentUser,
                profile = profile,
                playerAlias = settings.playerAlias,
                onPlayLocal = viewModel::startLocalMatchFlow,
                onOpenCharacters = { viewModel.navigateTo(GameScreen.CHARACTER_SELECTION) },
                onOpenOnline = { viewModel.navigateTo(GameScreen.ONLINE_MULTIPLAYER) },
                onOpenArenas = { viewModel.navigateTo(GameScreen.ARENA_SELECTION) },
                onStartTraining = viewModel::startTrainingFlow,
                onOpenSettings = { viewModel.navigateTo(GameScreen.SETTINGS) },
            )

            GameScreen.CHARACTER_SELECTION -> CharacterSelectionScreen(
                p1FighterId = uiState.p1FighterId,
                p2FighterId = uiState.p2FighterId,
                selectedArenaId = uiState.arenaId,
                graphicsQuality = settings.graphicsQuality,
                onSelectP1 = viewModel::selectP1Fighter,
                onSelectP2 = viewModel::selectP2Fighter,
                onNextArena = { viewModel.navigateTo(GameScreen.ARENA_SELECTION) },
                onQuickFight = viewModel::enterBattle,
                onBack = { viewModel.navigateBack() },
            )

            GameScreen.ONLINE_MULTIPLAYER -> OnlineMultiplayerScreen(
                currentUser = currentUser,
                profile = profile,
                playerAlias = settings.playerAlias,
                selectedFighterId = uiState.p1FighterId,
                connectionStatus = connectionStatus,
                onlinePlayers = onlinePlayers,
                onlineRoster = onlineRoster,
                latencyMs = latencyMs,
                matchServerUrl = settings.matchServerUrl,
                openRooms = netOpenRooms,
                errorMessage = uiState.errorMessage,
                statusMessage = uiState.statusMessage,
                isBusy = uiState.isBusy,
                onSelectFighter = viewModel::selectOnlineHubFighter,
                onSaveServerUrl = viewModel::saveAndConnectMatchServer,
                onQuickMatch = viewModel::quickMatchOnline,
                onCreateRoom = viewModel::createOnlineRoom,
                onJoinRoom = viewModel::joinRoomById,
                onJoinByCode = viewModel::joinRoomByCode,
                onRefreshRooms = viewModel::refreshOnlineLobbies,
                onDismissMessages = viewModel::clearMessages,
                onAuthError = viewModel::setErrorMessage,
                onBack = { viewModel.navigateBack() },
            )

            GameScreen.ROOM_LOBBY -> RoomLobbyScreen(
                room = netActiveRoom,
                localSlot = localSlot,
                connectionStatus = connectionStatus,
                latencyMs = latencyMs,
                countdownSeconds = countdownSeconds,
                lobbyNotice = lobbyNotice,
                graphicsQuality = settings.graphicsQuality,
                onSelectFighter = viewModel::updateLobbyFighter,
                onSelectArena = viewModel::updateLobbyArena,
                onToggleReady = viewModel::toggleLobbyReady,
                onStartMatch = viewModel::startOnlineMatch,
                onLeaveRoom = viewModel::leaveCurrentRoom,
            )

            GameScreen.ARENA_SELECTION -> ArenaSelectionScreen(
                selectedArenaId = uiState.arenaId,
                onSelectArena = viewModel::selectArena,
                onEnterArena = viewModel::enterBattle,
                onBack = { viewModel.navigateBack() },
            )

            GameScreen.BATTLE -> {
                val opponentLabel = when (uiState.matchMode) {
                    MatchMode.TRAINING -> "Training Dummy"
                    MatchMode.ONLINE_ROOM -> {
                        if (localSlot == 0) (netActiveRoom?.p2?.name ?: "Online Rival")
                        else (netActiveRoom?.p1?.name ?: "Host Rival")
                    }
                    MatchMode.LOCAL_AI -> "AI ${settings.aiDifficulty.label}"
                }
                BattleScreen(
                    p1FighterId = uiState.p1FighterId,
                    p2FighterId = uiState.p2FighterId,
                    arenaId = uiState.arenaId,
                    matchMode = uiState.matchMode,
                    opponentLabel = opponentLabel,
                    settings = settings,
                    onMatchFinished = viewModel::onMatchCompleted,
                    onExitToMenu = {
                        if (uiState.matchMode == MatchMode.ONLINE_ROOM) viewModel.leaveCurrentRoom()
                        else viewModel.goHome()
                    },
                    socketClient = if (uiState.matchMode == MatchMode.ONLINE_ROOM) viewModel.socketClient else null,
                    localSlot = localSlot,
                    latencyMs = latencyMs,
                    opponentStatus = opponentStatus,
                    connectionStatus = connectionStatus,
                )
            }

            GameScreen.VICTORY -> {
                val isOnlineSummary = uiState.lastMatchSummary?.isOnlineMatch == true
                val votes = netActiveRoom?.rematchVotes.orEmpty()
                VictoryScreen(
                    summary = uiState.lastMatchSummary,
                    rematchVotesCount = votes.size,
                    hasVotedRematch = currentUser?.uid?.let { it in votes } == true,
                    graphicsQuality = settings.graphicsQuality,
                    onRematch = {
                        if (isOnlineSummary) viewModel.requestOnlineRematch()
                        else viewModel.rematch()
                    },
                    onSelectCharacters = { viewModel.replaceTop(GameScreen.CHARACTER_SELECTION) },
                    onExitRoom = if (isOnlineSummary) viewModel::leaveCurrentRoom else null,
                    onMainMenu = {
                        if (isOnlineSummary) viewModel.leaveCurrentRoom()
                        viewModel.goHome()
                    },
                )
            }

            GameScreen.SETTINGS -> SettingsScreen(
                settings = settings,
                currentUser = currentUser,
                onAliasChange = viewModel::updatePlayerAlias,
                onSfxVolumeChange = viewModel::updateSfxVolume,
                onHapticsChange = viewModel::updateHaptics,
                onScreenShakeChange = viewModel::updateScreenShake,
                onControlScaleChange = viewModel::updateControlScale,
                onRoundDurationChange = viewModel::updateRoundDuration,
                onAiDifficultyChange = viewModel::updateAiDifficulty,
                onGraphicsQualityChange = viewModel::updateGraphicsQuality,
                onInputPresetChange = viewModel::updateInputPreset,
                onSwapTouchSidesChange = viewModel::updateSwapTouchSides,
                onKeyBindingChange = viewModel::updateKeyBinding,
                onResetInputBindings = viewModel::resetInputBindings,
                onAuthError = viewModel::setErrorMessage,
                onBack = { viewModel.navigateBack() },
            )
        }
    }
}
