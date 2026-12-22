package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.characters.ArenaCatalog
import com.example.game.characters.FighterRoster
import com.example.game.engine.Fighter3DPortraitCanvas
import com.example.game.engine.FighterShowcaseCanvas
import com.example.game.engine.GraphicsQuality
import com.example.network.ConnectionStatus
import com.example.network.NetRoomState
import com.example.ui.components.DarkGlassPanel
import com.example.ui.components.FloatingEmbersLayer
import com.example.ui.components.MamsyaPrimaryButton
import com.example.ui.components.MamsyaSecondaryButton
import com.example.ui.components.MamsyaTopBar
import com.example.ui.theme.AshGray
import com.example.ui.theme.BoneWhite
import com.example.ui.theme.BrightGold
import com.example.ui.theme.DangerScarlet
import com.example.ui.theme.EmberCrimson
import com.example.ui.theme.MoltenGold
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.VictoryEmerald
import kotlinx.coroutines.delay

@Composable
fun RoomLobbyScreen(
    room: NetRoomState?,
    localSlot: Int,
    connectionStatus: ConnectionStatus,
    latencyMs: Int?,
    countdownSeconds: Int?,
    lobbyNotice: String?,
    graphicsQuality: GraphicsQuality = GraphicsQuality.HIGH,
    onSelectFighter: (String) -> Unit,
    onSelectArena: (String) -> Unit,
    onToggleReady: () -> Unit,
    onStartMatch: () -> Unit,
    onLeaveRoom: () -> Unit,
) {
    BackHandler { onLeaveRoom() }

    val context = LocalContext.current
    var copiedFeedback by remember { mutableStateOf(false) }

    LaunchedEffect(copiedFeedback) {
        if (copiedFeedback) {
            delay(1800L)
            copiedFeedback = false
        }
    }

    val transition = rememberInfiniteTransition(label = "lobby_idle")
    val animTime by transition.animateFloat(
        initialValue = 0f,
        targetValue = 12f,
        animationSpec = infiniteRepeatable(
            animation = tween(12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "lobby_anim",
    )

    val arena = ArenaCatalog.byId(room?.arenaId ?: ArenaCatalog.CITADEL.id)
    val connColor = when (connectionStatus) {
        ConnectionStatus.CONNECTED -> VictoryEmerald
        ConnectionStatus.RECONNECTING, ConnectionStatus.CONNECTING, ConnectionStatus.AUTHENTICATING -> BrightGold
        ConnectionStatus.DISCONNECTED -> DangerScarlet
    }

    Box(modifier = Modifier.fillMaxSize().background(ObsidianVoid)) {
        Image(
            painter = painterResource(arena.backdropRes),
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
                            ObsidianVoid.copy(alpha = 0.88f),
                            ObsidianVoid.copy(alpha = 0.62f),
                            ObsidianVoid.copy(alpha = 0.94f),
                        )
                    )
                ),
        )
        FloatingEmbersLayer(
            emberColor = arena.emberColor,
            secondaryColor = EmberCrimson,
            count = graphicsQuality.emberCount.coerceAtMost(36),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            MamsyaTopBar(
                title = room?.roomName ?: "Match Lobby",
                subtitle = if (room != null) {
                    "MAMSYA COMBAT  •  ID: ${room.roomId.take(8).uppercase()}  •  ${arena.name}"
                } else {
                    "Menghubungkan ke lobby..."
                },
                onBack = onLeaveRoom,
                trailing = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Live Connection Indicator Pill
                        Surface(
                            color = ObsidianCard.copy(alpha = 0.92f),
                            shape = RoundedCornerShape(4.dp),
                            border = BorderStroke(1.dp, connColor.copy(alpha = 0.8f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(connColor))
                                Text(
                                    text = if (connectionStatus == ConnectionStatus.CONNECTED) "${latencyMs ?: "--"}ms" else connectionStatus.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = connColor,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }

                        if (room != null) {
                            // Copyable Room Code Chip
                            Surface(
                                color = ObsidianCard.copy(alpha = 0.92f),
                                shape = RoundedCornerShape(4.dp),
                                border = BorderStroke(1.5.dp, if (copiedFeedback) VictoryEmerald else MoltenGold),
                                modifier = Modifier
                                    .clickable {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("Room Code", room.roomCode))
                                        copiedFeedback = true
                                    }
                                    .testTag("lobby_copy_code_button"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = if (copiedFeedback) "TERSALIN!" else "CODE: ${room.roomCode}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (copiedFeedback) VictoryEmerald else BrightGold,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = "Salin kode room",
                                        tint = if (copiedFeedback) VictoryEmerald else BrightGold,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }

                            // Share Invite Button
                            Surface(
                                color = ObsidianCard.copy(alpha = 0.9f),
                                shape = RoundedCornerShape(4.dp),
                                border = BorderStroke(1.dp, MoltenGold.copy(alpha = 0.6f)),
                            ) {
                                IconButton(
                                    onClick = {
                                        val shareText = "Tantang saya di MAMSYA COMBAT!\nRoom: ${room.roomName}\nKode Room: ${room.roomCode}"
                                        val intent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, shareText)
                                        }
                                        context.startActivity(Intent.createChooser(intent, "Undang Teman"))
                                    },
                                    modifier = Modifier.testTag("lobby_invite_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Share,
                                        contentDescription = "Undang teman dengan kode room",
                                        tint = BrightGold,
                                    )
                                }
                            }
                        }
                    }
                },
            )

            // Real-time notice strip (countdown cancelled / opponent disconnected)
            if (!lobbyNotice.isNullOrBlank()) {
                Surface(
                    color = EmberCrimson.copy(alpha = 0.25f),
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(1.dp, EmberCrimson),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = BrightGold, modifier = Modifier.size(16.dp))
                        Text(lobbyNotice, style = MaterialTheme.typography.bodySmall, color = BoneWhite, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            if (room == null) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(color = MoltenGold)
                        Text("Menyinkronkan lobby...", color = BoneWhite)
                    }
                }
            } else {
                val isHost = localSlot == 0
                val p1 = room.p1
                val p2 = room.p2
                val myReady = if (isHost) p1?.ready == true else p2?.ready == true
                val myFighterId = if (isHost) (p1?.fighterId ?: FighterRoster.RAFLY.id) else (p2?.fighterId ?: FighterRoster.HASIF.id)
                val hostFighter = FighterRoster.byId(p1?.fighterId ?: FighterRoster.RAFLY.id)
                val guestFighter = p2?.let { FighterRoster.byId(it.fighterId) }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Player 1 Card
                    LobbyPlayerSlotCard(
                        slotLabel = "P1 HOST",
                        playerName = p1?.name ?: "Host",
                        isMe = isHost,
                        connected = p1?.connected ?: false,
                        ready = p1?.ready ?: false,
                        fighter = hostFighter,
                        facing = 1,
                        animTime = animTime,
                        accentColor = MoltenGold,
                        graphicsQuality = graphicsQuality,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )

                    // Center VS & Match Flow Indicator + Host Arena Switcher
                    Column(
                        modifier = Modifier.width(156.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("VS", style = MaterialTheme.typography.displaySmall, color = EmberCrimson)
                        Surface(
                            color = ObsidianCard.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(4.dp),
                            border = BorderStroke(1.dp, ObsidianBorder),
                        ) {
                            Text(
                                text = when {
                                    p2 == null -> "Menunggu P2..."
                                    p1?.ready == true && p2.ready -> "SEMUA READY!"
                                    else -> "Tekan Ready"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (p1?.ready == true && p2?.ready == true) VictoryEmerald else BrightGold,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                        if (isHost) {
                            ArenaCatalog.all.forEach { stage ->
                                val selected = stage.id == room.arenaId
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clickable(enabled = room.status == "waiting") { onSelectArena(stage.id) },
                                    color = if (selected) MoltenGold.copy(alpha = 0.25f) else ObsidianCard,
                                    shape = RoundedCornerShape(3.dp),
                                    border = BorderStroke(1.dp, if (selected) MoltenGold else ObsidianBorder),
                                ) {
                                    Box(Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                        Text(
                                            text = stage.name.substringBefore(" "),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (selected) BrightGold else AshGray,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                        )
                                    }
                                }
                            }
                        } else {
                            Text(
                                text = arena.name,
                                style = MaterialTheme.typography.labelMedium,
                                color = BrightGold,
                            )
                        }
                    }

                    // Player 2 Card
                    if (p2 != null && guestFighter != null) {
                        LobbyPlayerSlotCard(
                            slotLabel = "P2 GUEST",
                            playerName = p2.name,
                            isMe = !isHost,
                            connected = p2.connected,
                            ready = p2.ready,
                            fighter = guestFighter,
                            facing = -1,
                            animTime = animTime + 1.2f,
                            accentColor = EmberCrimson,
                            graphicsQuality = graphicsQuality,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                    } else {
                        DarkGlassPanel(
                            borderColor = EmberCrimson.copy(alpha = 0.55f),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        ) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(16.dp),
                                ) {
                                    CircularProgressIndicator(color = MoltenGold, modifier = Modifier.size(32.dp))
                                    Text("MENUNGGU PEMAIN KEDUA", style = MaterialTheme.typography.titleSmall, color = BoneWhite)
                                    Surface(
                                        color = ObsidianCard,
                                        shape = RoundedCornerShape(4.dp),
                                        border = BorderStroke(1.dp, MoltenGold),
                                    ) {
                                        Text(
                                            text = room.roomCode,
                                            style = MaterialTheme.typography.headlineMedium,
                                            color = BrightGold,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                                        )
                                    }
                                    Text("Bagikan kode ini ke perangkat lain", style = MaterialTheme.typography.labelSmall, color = AshGray)
                                }
                            }
                        }
                    }
                }

                // Bottom Fighter Switch Strip + Ready / Not Ready / Exit
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LazyRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(FighterRoster.all, key = { it.id }) { fighter ->
                            val selected = fighter.id == myFighterId
                            Row(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (selected) fighter.accentColor.copy(alpha = 0.25f) else ObsidianCard)
                                    .border(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) BrightGold else ObsidianBorder,
                                        shape = RoundedCornerShape(4.dp),
                                    )
                                    .clickable(enabled = room.status == "waiting") { onSelectFighter(fighter.id) }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                    .testTag("lobby_fighter_${fighter.id}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(ObsidianVoid.copy(alpha = 0.65f)),
                                ) {
                                    Fighter3DPortraitCanvas(profile = fighter)
                                }
                                Text(
                                    text = fighter.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) BrightGold else BoneWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    MamsyaPrimaryButton(
                        text = if (myReady) "Not Ready" else "Ready",
                        icon = if (myReady) Icons.Default.Cancel else Icons.Default.CheckCircle,
                        isCrimson = !myReady,
                        enabled = room.status == "waiting" || room.status == "countdown",
                        onClick = onToggleReady,
                        testTag = "lobby_ready_button",
                    )
                    if (isHost && room.canStart) {
                        MamsyaPrimaryButton(
                            text = "Start",
                            icon = Icons.Default.PlayArrow,
                            isCrimson = false,
                            onClick = onStartMatch,
                            testTag = "lobby_start_button",
                        )
                    }
                    MamsyaSecondaryButton(
                        text = "Exit",
                        icon = Icons.AutoMirrored.Filled.ExitToApp,
                        onClick = onLeaveRoom,
                        testTag = "lobby_leave_button",
                    )
                }
            }
        }

        // Synchronized Server Countdown Overlay (3 -> 2 -> 1 -> FIGHT) with Cancel Option
        AnimatedVisibility(
            visible = countdownSeconds != null && countdownSeconds > 0,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianVoid.copy(alpha = 0.78f)),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "PERTANDINGAN DIMULAI DALAM",
                        style = MaterialTheme.typography.titleMedium.copy(letterSpacing = 4.sp),
                        color = BoneWhite,
                    )
                    Text(
                        text = "${countdownSeconds ?: 3}",
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = 112.sp,
                            shadow = Shadow(color = Color.Black, blurRadius = 26f),
                        ),
                        color = BrightGold,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    MamsyaSecondaryButton(
                        text = "Batalkan (Not Ready)",
                        icon = Icons.Default.Cancel,
                        onClick = onToggleReady,
                        testTag = "countdown_cancel_button",
                    )
                }
            }
        }
    }
}

@Composable
private fun LobbyPlayerSlotCard(
    slotLabel: String,
    playerName: String,
    isMe: Boolean,
    connected: Boolean,
    ready: Boolean,
    fighter: com.example.game.characters.FighterProfile,
    facing: Int,
    animTime: Float,
    accentColor: Color,
    graphicsQuality: GraphicsQuality = GraphicsQuality.HIGH,
    modifier: Modifier = Modifier,
) {
    DarkGlassPanel(
        borderColor = when {
            !connected -> DangerScarlet
            ready -> VictoryEmerald
            else -> accentColor.copy(alpha = 0.85f)
        },
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (connected) VictoryEmerald else DangerScarlet),
                    )
                    Text(
                        text = "$slotLabel • $playerName${if (isMe) " (YOU)" else ""}",
                        style = MaterialTheme.typography.titleSmall,
                        color = if (isMe) BrightGold else BoneWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Surface(
                    color = when {
                        !connected -> DangerScarlet.copy(alpha = 0.28f)
                        ready -> VictoryEmerald.copy(alpha = 0.28f)
                        else -> ObsidianCard
                    },
                    shape = RoundedCornerShape(3.dp),
                    border = BorderStroke(
                        1.dp,
                        when {
                            !connected -> DangerScarlet
                            ready -> VictoryEmerald
                            else -> ObsidianBorder
                        },
                    ),
                ) {
                    Text(
                        text = when {
                            !connected -> "TERPUTUS"
                            ready -> "READY"
                            else -> "NOT READY"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = when {
                            !connected -> DangerScarlet
                            ready -> VictoryEmerald
                            else -> AshGray
                        },
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                FighterShowcaseCanvas(profile = fighter, facing = facing, animTime = animTime, quality = graphicsQuality)
            }
            Text(fighter.name, style = MaterialTheme.typography.titleMedium, color = BoneWhite)
            Text(fighter.title, style = MaterialTheme.typography.labelSmall, color = fighter.accentColor)
        }
    }
}
