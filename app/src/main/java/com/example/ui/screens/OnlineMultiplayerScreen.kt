package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SettingsEthernet
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.PlayerProfile
import com.example.data.onGoogleSignInClicked
import com.example.game.characters.ArenaCatalog
import com.example.game.characters.FighterRoster
import com.example.game.engine.Fighter3DPortraitCanvas
import com.example.network.ConnectionStatus
import com.example.network.NetOnlinePlayer
import com.example.network.NetRoomState
import com.example.ui.components.DarkGlassPanel
import com.example.ui.components.FloatingEmbersLayer
import com.example.ui.components.MamsyaPrimaryButton
import com.example.ui.components.MamsyaSecondaryButton
import com.example.ui.components.MamsyaTopBar
import com.example.ui.theme.AshGray
import com.example.ui.theme.BloodCrimson
import com.example.ui.theme.BoneWhite
import com.example.ui.theme.BrightGold
import com.example.ui.theme.DangerScarlet
import com.example.ui.theme.EmberCrimson
import com.example.ui.theme.MoltenGold
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.VictoryEmerald
import com.google.firebase.auth.FirebaseUser

@Composable
fun OnlineMultiplayerScreen(
    currentUser: FirebaseUser?,
    profile: PlayerProfile?,
    playerAlias: String,
    selectedFighterId: String,
    connectionStatus: ConnectionStatus,
    onlinePlayers: Int,
    onlineRoster: List<NetOnlinePlayer>,
    latencyMs: Int?,
    matchServerUrl: String,
    openRooms: List<NetRoomState>,
    errorMessage: String?,
    statusMessage: String?,
    isBusy: Boolean,
    onSelectFighter: (String) -> Unit,
    onSaveServerUrl: (String) -> Unit,
    onQuickMatch: () -> Unit,
    onCreateRoom: (String) -> Unit,
    onJoinRoom: (String) -> Unit,
    onJoinByCode: (String) -> Unit,
    onRefreshRooms: () -> Unit,
    onDismissMessages: () -> Unit,
    onAuthError: (String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var roomName by remember { mutableStateOf("Legends Arena") }
    var joinCode by remember { mutableStateOf("") }
    var signingIn by remember { mutableStateOf(false) }
    var showServerDialog by remember { mutableStateOf(false) }
    var draftServerUrl by remember(matchServerUrl) { mutableStateOf(matchServerUrl) }

    val isConnected = connectionStatus == ConnectionStatus.CONNECTED
    val statusColor = when (connectionStatus) {
        ConnectionStatus.CONNECTED -> VictoryEmerald
        ConnectionStatus.CONNECTING, ConnectionStatus.AUTHENTICATING, ConnectionStatus.RECONNECTING -> BrightGold
        ConnectionStatus.DISCONNECTED -> DangerScarlet
    }

    val pulseTransition = rememberInfiniteTransition(label = "online_conn_pulse")
    val dotAlpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
        label = "conn_dot_alpha",
    )

    val selectedFighter = remember(selectedFighterId) { FighterRoster.byId(selectedFighterId) }
    val displayName = profile?.displayName?.takeIf { it.isNotBlank() }
        ?: currentUser?.displayName?.takeIf { it.isNotBlank() }
        ?: playerAlias
    val rankPoints = profile?.rankPoints ?: 1000L
    val wins = profile?.wins ?: 0L
    val losses = profile?.losses ?: 0L

    Box(modifier = Modifier.fillMaxSize().background(ObsidianVoid)) {
        Image(
            painter = painterResource(R.drawable.img_hero_menu),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            ObsidianVoid.copy(alpha = 0.90f),
                            ObsidianVoid.copy(alpha = 0.78f),
                            ObsidianVoid.copy(alpha = 0.94f),
                        )
                    )
                ),
        )
        FloatingEmbersLayer(emberColor = MoltenGold, secondaryColor = EmberCrimson, count = 16)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            MamsyaTopBar(
                title = "Online Multiplayer",
                subtitle = when {
                    currentUser == null -> "MAMSYA COMBAT  •  Login Google Diperlukan"
                    isConnected -> "MAMSYA COMBAT  •  $onlinePlayers Pemain Online${latencyMs?.let { "  •  ${it}ms" } ?: ""}"
                    matchServerUrl.isBlank() -> "MAMSYA COMBAT  •  Atur URL Server Multiplayer"
                    else -> "MAMSYA COMBAT  •  ${connectionStatus.label}"
                },
                onBack = onBack,
                trailing = {
                    if (currentUser != null) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                color = ObsidianCard.copy(alpha = 0.94f),
                                shape = RoundedCornerShape(4.dp),
                                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.85f)),
                                modifier = Modifier
                                    .clickable {
                                        draftServerUrl = matchServerUrl
                                        showServerDialog = true
                                    }
                                    .testTag("online_server_config_button"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .alpha(if (connectionStatus == ConnectionStatus.RECONNECTING || connectionStatus == ConnectionStatus.CONNECTING) dotAlpha else 1f)
                                            .clip(CircleShape)
                                            .background(statusColor),
                                    )
                                    Text(
                                        text = if (isConnected) "ONLINE • ${latencyMs ?: "--"}ms" else connectionStatus.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = statusColor,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                            Surface(
                                color = ObsidianCard.copy(alpha = 0.9f),
                                shape = RoundedCornerShape(4.dp),
                                border = BorderStroke(1.dp, MoltenGold.copy(alpha = 0.45f)),
                            ) {
                                IconButton(
                                    onClick = onRefreshRooms,
                                    modifier = Modifier.testTag("online_refresh_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = "Muat ulang lobi",
                                        tint = BrightGold,
                                    )
                                }
                            }
                        }
                    }
                },
            )

            // Real-time error / status toast strip (wrong code, room full, disconnected)
            if (errorMessage != null) {
                Surface(
                    color = BloodCrimson.copy(alpha = 0.90f),
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(1.dp, DangerScarlet),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 2.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = BrightGold, modifier = Modifier.size(18.dp))
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = BoneWhite,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = onDismissMessages) {
                            Icon(Icons.Default.Close, contentDescription = "Tutup pesan", tint = BoneWhite, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            } else if (statusMessage != null) {
                Surface(
                    color = VictoryEmerald.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(1.dp, VictoryEmerald),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = BoneWhite,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    )
                }
            }

            if (currentUser == null) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    DarkGlassPanel(
                        borderColor = MoltenGold.copy(alpha = 0.65f),
                        modifier = Modifier.width(480.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Public,
                                contentDescription = null,
                                tint = BrightGold,
                                modifier = Modifier.size(44.dp),
                            )
                            Text(
                                text = "MAMSYA COMBAT",
                                style = MaterialTheme.typography.headlineMedium,
                                color = BrightGold,
                            )
                            Text(
                                text = "Masuk dengan akun Google untuk terhubung ke server pertarungan real-time, melihat pemain online, membuat atau bergabung ke room, dan menyinkronkan rank points.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = AshGray,
                            )
                            Spacer(Modifier.height(4.dp))
                            MamsyaPrimaryButton(
                                text = if (signingIn) "Menghubungkan..." else "Sign in with Google",
                                icon = Icons.Default.Login,
                                enabled = !signingIn,
                                isCrimson = false,
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "online_google_sign_in_button",
                                onClick = {
                                    signingIn = true
                                    onGoogleSignInClicked(
                                        context = context,
                                        credentialManager = credentialManager,
                                        onAuthSuccess = { signingIn = false },
                                        onAuthError = { msg ->
                                            signingIn = false
                                            onAuthError(msg)
                                        },
                                        scope = scope,
                                        onAuthCancelled = { signingIn = false },
                                    )
                                },
                            )
                        }
                    }
                }
            } else {
                // 3-Column Professional Online Lobby Hub (Landscape 16:9)
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // LEFT: Player Profile + Fighter Quick-Pick + Quick Match + Create Room
                    Column(
                        modifier = Modifier
                            .weight(0.34f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DarkGlassPanel(borderColor = MoltenGold.copy(alpha = 0.55f)) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(50.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(ObsidianVoid)
                                            .border(1.5.dp, selectedFighter.accentColor, RoundedCornerShape(6.dp)),
                                    ) {
                                        Fighter3DPortraitCanvas(profile = selectedFighter)
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = BrightGold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${selectedFighter.name}  •  $rankPoints RP",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = BoneWhite,
                                            maxLines = 1,
                                        )
                                        Text(
                                            text = "W: $wins  •  L: $losses",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = AshGray,
                                        )
                                    }
                                }

                                // Quick 8-Legend Fighter Switcher
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    items(FighterRoster.all, key = { it.id }) { fighter ->
                                        val selected = fighter.id == selectedFighterId
                                        Box(
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(RoundedCornerShape(5.dp))
                                                .background(if (selected) fighter.accentColor.copy(alpha = 0.28f) else ObsidianSurface)
                                                .border(
                                                    width = if (selected) 1.5.dp else 1.dp,
                                                    color = if (selected) BrightGold else ObsidianBorder,
                                                    shape = RoundedCornerShape(5.dp),
                                                )
                                                .clickable { onSelectFighter(fighter.id) }
                                                .testTag("online_pick_${fighter.id}"),
                                        ) {
                                            Fighter3DPortraitCanvas(profile = fighter)
                                        }
                                    }
                                }
                            }
                        }

                        DarkGlassPanel(
                            borderColor = EmberCrimson.copy(alpha = 0.55f),
                            modifier = Modifier.weight(1f),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.SpaceBetween,
                            ) {
                                MamsyaPrimaryButton(
                                    text = if (isBusy) "Mencari..." else "Quick Match",
                                    icon = Icons.Default.Bolt,
                                    enabled = isConnected && !isBusy,
                                    isCrimson = true,
                                    onClick = onQuickMatch,
                                    modifier = Modifier.fillMaxWidth(),
                                    testTag = "quick_match_button",
                                )

                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedTextField(
                                        value = roomName,
                                        onValueChange = { if (it.length <= 32) roomName = it },
                                        label = { Text("Nama Room", fontSize = 11.sp) },
                                        singleLine = true,
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = MoltenGold,
                                            unfocusedBorderColor = ObsidianBorder,
                                            focusedTextColor = BoneWhite,
                                            unfocusedTextColor = BoneWhite,
                                            focusedLabelColor = BrightGold,
                                            unfocusedLabelColor = AshGray,
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("create_room_name_input"),
                                    )
                                    MamsyaPrimaryButton(
                                        text = "Create Room",
                                        icon = Icons.Default.Add,
                                        enabled = isConnected && !isBusy && roomName.trim().length >= 2,
                                        isCrimson = false,
                                        onClick = { onCreateRoom(roomName) },
                                        modifier = Modifier.fillMaxWidth(),
                                        testTag = "create_room_button",
                                    )
                                }
                            }
                        }
                    }

                    // CENTER: Join by Code / Room ID + Live Open Rooms List
                    Column(
                        modifier = Modifier
                            .weight(0.38f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DarkGlassPanel(borderColor = MoltenGold.copy(alpha = 0.48f)) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "MASUK DENGAN KODE / ROOM ID",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = BrightGold,
                                    fontWeight = FontWeight.Bold,
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    OutlinedTextField(
                                        value = joinCode,
                                        onValueChange = {
                                            joinCode = it.uppercase().filter { ch -> ch.isLetterOrDigit() || ch == '-' }.take(36)
                                        },
                                        placeholder = { Text("Kode 6 huruf / ID", fontSize = 12.sp) },
                                        singleLine = true,
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = EmberCrimson,
                                            unfocusedBorderColor = ObsidianBorder,
                                            focusedTextColor = BoneWhite,
                                            unfocusedTextColor = BoneWhite,
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("join_code_input"),
                                    )
                                    MamsyaSecondaryButton(
                                        text = "Join",
                                        icon = Icons.Default.MeetingRoom,
                                        enabled = isConnected && !isBusy && joinCode.trim().length >= 4,
                                        onClick = { onJoinByCode(joinCode) },
                                        testTag = "join_by_code_button",
                                    )
                                }
                            }
                        }

                        DarkGlassPanel(
                            borderColor = ObsidianBorder,
                            modifier = Modifier.weight(1f),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "ROOM TERBUKA",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = BrightGold,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = if (isConnected) "${openRooms.size} AKTIF" else connectionStatus.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = statusColor,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Spacer(Modifier.height(6.dp))

                                when {
                                    connectionStatus == ConnectionStatus.CONNECTING ||
                                        connectionStatus == ConnectionStatus.AUTHENTICATING ||
                                        connectionStatus == ConnectionStatus.RECONNECTING -> {
                                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                CircularProgressIndicator(color = MoltenGold, modifier = Modifier.size(30.dp))
                                                Text(connectionStatus.label, color = BrightGold, style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                    !isConnected -> {
                                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier.padding(horizontal = 12.dp),
                                            ) {
                                                Icon(Icons.Default.CloudOff, contentDescription = null, tint = EmberCrimson, modifier = Modifier.size(34.dp))
                                                Text("Server Belum Terhubung", style = MaterialTheme.typography.titleSmall, color = BoneWhite)
                                                Text(
                                                    "Masukkan URL WebSocket server (wss://... atau ws://10.0.2.2:8080) untuk memulai duel online.",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = AshGray,
                                                )
                                                MamsyaPrimaryButton(
                                                    text = "Atur Server",
                                                    icon = Icons.Default.SettingsEthernet,
                                                    onClick = {
                                                        draftServerUrl = matchServerUrl
                                                        showServerDialog = true
                                                    },
                                                    testTag = "open_server_dialog_button",
                                                )
                                            }
                                        }
                                    }
                                    openRooms.isEmpty() -> {
                                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Icon(Icons.Default.MeetingRoom, contentDescription = null, tint = AshGray, modifier = Modifier.size(30.dp))
                                                Text("Belum ada room terbuka.", style = MaterialTheme.typography.titleSmall, color = BoneWhite)
                                                Text("Tekan Quick Match atau Create Room.", style = MaterialTheme.typography.labelSmall, color = AshGray)
                                            }
                                        }
                                    }
                                    else -> {
                                        LazyColumn(
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.fillMaxSize(),
                                        ) {
                                            items(openRooms, key = { it.roomId }) { room ->
                                                val arena = ArenaCatalog.byId(room.arenaId)
                                                Surface(
                                                    color = ObsidianSurface,
                                                    shape = RoundedCornerShape(4.dp),
                                                    border = BorderStroke(1.dp, ObsidianBorder),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clickable(enabled = !isBusy && !room.isFull) {
                                                            onJoinRoom(room.roomId)
                                                        }
                                                        .testTag("room_row_${room.roomCode}"),
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(10.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                    ) {
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(
                                                                text = room.roomName,
                                                                style = MaterialTheme.typography.titleSmall,
                                                                color = BoneWhite,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                            )
                                                            Text(
                                                                text = "${room.p1?.name ?: "Host"} • ${arena.name.substringBefore(" ")} • ${room.roomCode}",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = AshGray,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                            )
                                                        }
                                                        Spacer(Modifier.width(8.dp))
                                                        Surface(
                                                            color = if (room.isFull) ObsidianBorder else BloodCrimson,
                                                            shape = RoundedCornerShape(3.dp),
                                                        ) {
                                                            Text(
                                                                text = if (room.isFull) "PENUH" else "JOIN 1/2",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = BoneWhite,
                                                                fontWeight = FontWeight.Bold,
                                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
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
                    }

                    // RIGHT: Live Online Players Roster
                    DarkGlassPanel(
                        borderColor = ObsidianBorder,
                        modifier = Modifier
                            .weight(0.28f)
                            .fillMaxHeight(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(Icons.Default.People, contentDescription = null, tint = BrightGold, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = "PEMAIN ONLINE",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = BrightGold,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Text(
                                    text = "${onlineRoster.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isConnected) VictoryEmerald else AshGray,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Spacer(Modifier.height(6.dp))

                            if (!isConnected) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "Offline — hubungkan server untuk melihat pemain.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AshGray,
                                    )
                                }
                            } else if (onlineRoster.isEmpty()) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text("Memuat daftar pemain...", style = MaterialTheme.typography.labelSmall, color = AshGray)
                                }
                            } else {
                                LazyColumn(
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.fillMaxSize(),
                                ) {
                                    items(onlineRoster, key = { it.uid }) { player ->
                                        val isMe = player.uid == currentUser.uid
                                        val fighter = FighterRoster.byId(player.fighterId)
                                        val pStatusColor = when (player.status) {
                                            "in_match" -> EmberCrimson
                                            "in_room" -> BrightGold
                                            else -> VictoryEmerald
                                        }
                                        val pStatusLabel = when (player.status) {
                                            "in_match" -> "DUEL"
                                            "in_room" -> "ROOM"
                                            else -> "LOBBY"
                                        }
                                        Surface(
                                            color = if (isMe) MoltenGold.copy(alpha = 0.14f) else ObsidianSurface,
                                            shape = RoundedCornerShape(4.dp),
                                            border = BorderStroke(1.dp, if (isMe) MoltenGold.copy(alpha = 0.65f) else ObsidianBorder),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(7.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(32.dp)
                                                        .clip(RoundedCornerShape(4.dp))
                                                        .background(ObsidianVoid),
                                                ) {
                                                    Fighter3DPortraitCanvas(profile = fighter)
                                                }
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = if (isMe) "${player.name} (YOU)" else player.name,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = if (isMe) BrightGold else BoneWhite,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    Text(
                                                        text = "${fighter.name} • ${player.rankPoints} RP",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                                        color = AshGray,
                                                        maxLines = 1,
                                                    )
                                                }
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(6.dp)
                                                            .clip(CircleShape)
                                                            .background(pStatusColor),
                                                    )
                                                    Text(
                                                        text = pStatusLabel,
                                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                                                        color = pStatusColor,
                                                        fontWeight = FontWeight.Bold,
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
            }
        }
    }

    if (showServerDialog) {
        AlertDialog(
            onDismissRequest = { showServerDialog = false },
            containerColor = ObsidianCard,
            title = {
                Text("Konfigurasi Server Multiplayer", color = BrightGold, style = MaterialTheme.typography.titleLarge)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Gunakan wss://domain-server untuk bermain lintas internet, atau ws://10.0.2.2:8080 untuk server Node.js lokal.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AshGray,
                    )
                    OutlinedTextField(
                        value = draftServerUrl,
                        onValueChange = { if (it.length <= 200) draftServerUrl = it },
                        label = { Text("URL WebSocket Server") },
                        placeholder = { Text("wss://combat.example.com") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MoltenGold,
                            unfocusedBorderColor = ObsidianBorder,
                            focusedTextColor = BoneWhite,
                            unfocusedTextColor = BoneWhite,
                            focusedLabelColor = BrightGold,
                            unfocusedLabelColor = AshGray,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("server_url_input"),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSaveServerUrl(draftServerUrl)
                        showServerDialog = false
                    },
                    modifier = Modifier.testTag("server_url_connect_button"),
                ) {
                    Text("HUBUNGKAN", color = BrightGold, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showServerDialog = false }) {
                    Text("BATAL", color = AshGray)
                }
            },
        )
    }
}
