package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.characters.ArenaCatalog
import com.example.game.characters.FighterRoster
import com.example.game.engine.FighterShowcaseCanvas
import com.example.game.engine.GraphicsQuality
import com.example.game.engine.MatchResultSummary
import com.example.ui.components.DarkGlassPanel
import com.example.ui.components.FloatingEmbersLayer
import com.example.ui.components.MamsyaPrimaryButton
import com.example.ui.components.MamsyaSecondaryButton
import com.example.ui.theme.AshGray
import com.example.ui.theme.BloodCrimson
import com.example.ui.theme.BoneWhite
import com.example.ui.theme.BrightGold
import com.example.ui.theme.EmberCrimson
import com.example.ui.theme.MoltenGold
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.VictoryEmerald

@Composable
fun VictoryScreen(
    summary: MatchResultSummary?,
    rematchVotesCount: Int = 0,
    hasVotedRematch: Boolean = false,
    graphicsQuality: GraphicsQuality = GraphicsQuality.HIGH,
    onRematch: () -> Unit,
    onSelectCharacters: () -> Unit,
    onExitRoom: (() -> Unit)? = null,
    onMainMenu: () -> Unit,
) {
    BackHandler { onMainMenu() }
    val isOnline = summary?.isOnlineMatch == true

    val p1 = FighterRoster.byId(summary?.p1FighterId ?: FighterRoster.RAFLY.id)
    val p2 = FighterRoster.byId(summary?.p2FighterId ?: FighterRoster.HASIF.id)
    val arena = ArenaCatalog.byId(summary?.arenaId ?: ArenaCatalog.CITADEL.id)
    val p1Won = (summary?.winnerIndex ?: 0) == 0
    val winner = if (p1Won) p1 else p2

    val transition = rememberInfiniteTransition(label = "victory_idle")
    val animTime by transition.animateFloat(
        initialValue = 0f,
        targetValue = 12f,
        animationSpec = infiniteRepeatable(
            animation = tween(12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "victory_anim",
    )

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
                    Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0.0f to (if (p1Won) MoltenGold.copy(alpha = 0.22f) else BloodCrimson.copy(alpha = 0.34f)),
                            0.45f to ObsidianVoid.copy(alpha = 0.65f),
                            1.0f to ObsidianVoid.copy(alpha = 0.94f),
                        )
                    )
                ),
        )
        FloatingEmbersLayer(
            emberColor = if (p1Won) BrightGold else EmberCrimson,
            secondaryColor = if (p1Won) MoltenGold else BloodCrimson,
            count = graphicsQuality.emberCount.coerceAtLeast(24),
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 28.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // Left: Animated Champion 3D Pedestal
            Box(
                modifier = Modifier
                    .weight(0.45f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center,
            ) {
                FighterShowcaseCanvas(
                    profile = winner,
                    facing = 1,
                    animTime = animTime,
                    victoryPose = true,
                    yawOverrideDegrees = 26f + kotlin.math.sin(animTime * 1.05f) * 20f,
                    quality = graphicsQuality,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            // Right: Outcome, Stats & CTAs
            Column(
                modifier = Modifier.weight(0.55f),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.EmojiEvents,
                        contentDescription = null,
                        tint = if (p1Won) BrightGold else EmberCrimson,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (p1Won) "SUPREME VICTORY" else "DEFEAT",
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontSize = 36.sp,
                            letterSpacing = 4.sp,
                            shadow = Shadow(color = Color.Black, blurRadius = 14f),
                        ),
                        color = if (p1Won) BrightGold else EmberCrimson,
                    )
                }

                Text(
                    text = buildString {
                        append("${winner.name} • ${winner.title}")
                        if (summary?.serverVerified == true) append("  •  SERVER VERIFIED")
                        if (summary?.forfeit == true) append(" (FORFEIT)")
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = if (summary?.serverVerified == true) VictoryEmerald else BoneWhite,
                )

                DarkGlassPanel(
                    borderColor = if (p1Won) MoltenGold.copy(alpha = 0.7f) else EmberCrimson.copy(alpha = 0.7f),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        VictoryStat("ROUNDS", "${summary?.roundsWonP1 ?: 2} - ${summary?.roundsWonP2 ?: 0}", BrightGold)
                        VictoryStat("MAX COMBO", "${summary?.maxComboP1 ?: 0} HITS", EmberCrimson)
                        VictoryStat("DAMAGE", "${summary?.damageDealtP1 ?: 0}", BoneWhite)
                        VictoryStat(
                            "RANK",
                            if (summary?.isTraining == true) "TRAINING" else if (p1Won) "+25 RP" else "-10 RP",
                            if (p1Won) VictoryEmerald else EmberCrimson,
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))

                MamsyaPrimaryButton(
                    text = when {
                        isOnline && hasVotedRematch -> "Waiting for Rival ($rematchVotesCount/2)"
                        isOnline -> "Request Rematch ($rematchVotesCount/2)"
                        else -> "Rematch"
                    },
                    icon = Icons.Default.Replay,
                    enabled = !(isOnline && hasVotedRematch),
                    isCrimson = true,
                    onClick = onRematch,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "victory_rematch_button",
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (isOnline && onExitRoom != null) {
                        MamsyaSecondaryButton(
                            text = "Exit Room",
                            icon = Icons.Default.Home,
                            onClick = onExitRoom,
                            modifier = Modifier.weight(1f),
                            testTag = "victory_exit_room_button",
                        )
                    } else {
                        MamsyaSecondaryButton(
                            text = "Fighters",
                            icon = Icons.Default.Groups,
                            onClick = onSelectCharacters,
                            modifier = Modifier.weight(1f),
                            testTag = "victory_fighters_button",
                        )
                    }
                    MamsyaSecondaryButton(
                        text = "Main Menu",
                        icon = Icons.Default.Home,
                        onClick = onMainMenu,
                        modifier = Modifier.weight(1f),
                        testTag = "victory_menu_button",
                    )
                }
            }
        }
    }
}

@Composable
private fun VictoryStat(label: String, value: String, valueColor: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = AshGray)
        Spacer(Modifier.height(4.dp))
        Text(value, style = MaterialTheme.typography.headlineMedium, color = valueColor, fontWeight = FontWeight.Bold)
    }
}
