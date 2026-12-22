package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SportsMma
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.PlayerProfile
import com.example.game.characters.ArenaCatalog
import com.example.game.characters.FighterRoster
import com.example.ui.components.FloatingEmbersLayer
import com.example.ui.components.MamsyaPrimaryButton
import com.example.ui.components.MamsyaSecondaryButton
import com.example.ui.theme.AshGray
import com.example.ui.theme.BloodCrimson
import com.example.ui.theme.BoneWhite
import com.example.ui.theme.BrightGold
import com.example.ui.theme.EmberCrimson
import com.example.ui.theme.MoltenGold
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianVoid
import com.google.firebase.auth.FirebaseUser

@Composable
fun MainMenuScreen(
    selectedFighterId: String,
    selectedArenaId: String,
    currentUser: FirebaseUser?,
    profile: PlayerProfile?,
    playerAlias: String,
    onPlayLocal: () -> Unit,
    onOpenCharacters: () -> Unit,
    onOpenOnline: () -> Unit,
    onOpenArenas: () -> Unit,
    onStartTraining: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val fighter = FighterRoster.byId(selectedFighterId)
    val arena = ArenaCatalog.byId(selectedArenaId)

    val transition = rememberInfiniteTransition(label = "hero_drift")
    val drift by transition.animateFloat(
        initialValue = 1.02f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "scale_drift",
    )

    Box(modifier = Modifier.fillMaxSize().background(ObsidianVoid)) {
        // Full-bleed cinematic hero art with slow Ken Burns drift
        Image(
            painter = painterResource(R.drawable.img_hero_menu),
            contentDescription = "Mamsya Combat dark fantasy arena backdrop",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = drift
                    scaleY = drift
                },
        )

        // Cinematic left-to-right obsidian & crimson vignette so menu pops sharply
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0.0f to ObsidianVoid.copy(alpha = 0.94f),
                            0.45f to ObsidianVoid.copy(alpha = 0.68f),
                            0.78f to BloodCrimson.copy(alpha = 0.16f),
                            1.0f to ObsidianVoid.copy(alpha = 0.52f),
                        )
                    )
                ),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            ObsidianVoid.copy(alpha = 0.55f),
                            Color.Transparent,
                            ObsidianVoid.copy(alpha = 0.85f),
                        )
                    )
                ),
        )

        // Ambient floating golden embers
        FloatingEmbersLayer(emberColor = BrightGold, secondaryColor = EmberCrimson, count = 28)

        // Main 16:9 landscape layout
        Row(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Left Command Rail: Brand Lockup + Fighting Menu
            Column(
                modifier = Modifier
                    .weight(0.46f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                // Crest + Title Lockup
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(R.drawable.ic_mamsya_emblem),
                            contentDescription = "Mamsya Combat Emblem",
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .border(1.dp, MoltenGold.copy(alpha = 0.7f), RoundedCornerShape(6.dp)),
                            contentScale = ContentScale.Crop,
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "MAMSYA",
                                style = MaterialTheme.typography.displayMedium.copy(
                                    fontSize = 32.sp,
                                    letterSpacing = 5.sp,
                                ),
                                color = BrightGold,
                            )
                            Text(
                                text = "COMBAT",
                                style = MaterialTheme.typography.headlineLarge.copy(
                                    fontSize = 20.sp,
                                    letterSpacing = 8.sp,
                                ),
                                color = EmberCrimson,
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .width(28.dp)
                                .height(2.dp)
                                .background(MoltenGold),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "ULTIMATE SHOWDOWN",
                            style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 3.sp),
                            color = BoneWhite.copy(alpha = 0.85f),
                        )
                    }
                }

                // Menu Actions
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(0.92f),
                ) {
                    MamsyaPrimaryButton(
                        text = "Play Duel",
                        icon = Icons.Default.SportsMma,
                        onClick = onPlayLocal,
                        isCrimson = true,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "menu_play_duel",
                    )
                    MamsyaPrimaryButton(
                        text = "Online Multiplayer",
                        icon = Icons.Default.Public,
                        onClick = onOpenOnline,
                        isCrimson = false,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "menu_online",
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MamsyaSecondaryButton(
                            text = "Fighters",
                            icon = Icons.Default.Groups,
                            onClick = onOpenCharacters,
                            modifier = Modifier.weight(1f),
                            testTag = "menu_characters",
                        )
                        MamsyaSecondaryButton(
                            text = "Arenas",
                            icon = Icons.Default.Landscape,
                            onClick = onOpenArenas,
                            modifier = Modifier.weight(1f),
                            testTag = "menu_arenas",
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MamsyaSecondaryButton(
                            text = "Training",
                            icon = Icons.Default.Shield,
                            onClick = onStartTraining,
                            modifier = Modifier.weight(1f),
                            testTag = "menu_training",
                        )
                        MamsyaSecondaryButton(
                            text = "Settings",
                            icon = Icons.Default.Settings,
                            onClick = onOpenSettings,
                            modifier = Modifier.weight(1f),
                            testTag = "menu_settings",
                        )
                    }
                }

                // Subtle Footer Status
                Text(
                    text = "STAGE: ${arena.name}  •  CHAMPION: ${fighter.name}",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp),
                    color = AshGray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Right Side: Player Card Badge (keeps center hero art unobstructed)
            Column(
                modifier = Modifier
                    .weight(0.54f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End,
            ) {
                // Player Profile Pill
                Surface(
                    color = ObsidianCard.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, MoltenGold.copy(alpha = 0.55f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(
                                    if (currentUser != null) BloodCrimson else Color(0xFF2B2022)
                                )
                                .border(1.dp, MoltenGold, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = "Player avatar",
                                tint = BrightGold,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = (profile?.displayName ?: playerAlias).uppercase(),
                                style = MaterialTheme.typography.titleSmall,
                                color = BoneWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (currentUser != null) {
                                    "ONLINE • ${profile?.wins ?: 0}W - ${profile?.losses ?: 0}L  •  ${profile?.rankPoints ?: 1000} RP"
                                } else {
                                    "LOCAL MODE • SIGN IN FOR ONLINE"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (currentUser != null) BrightGold else AshGray,
                            )
                        }
                    }
                }

                // Bottom-Right Quick Loadout Card
                Surface(
                    color = ObsidianCard.copy(alpha = 0.78f),
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, fighter.accentColor.copy(alpha = 0.45f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = null,
                            tint = fighter.accentColor,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = fighter.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = BrightGold,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "${fighter.title} • ${fighter.archetype}",
                                style = MaterialTheme.typography.labelSmall,
                                color = AshGray,
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Box(
                            modifier = Modifier
                                .alpha(0.7f)
                                .width(1.dp)
                                .height(26.dp)
                                .background(MoltenGold.copy(alpha = 0.5f)),
                        )
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text(
                                text = "ATK ${fighter.stats.attack}",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmberCrimson,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "SPD ${fighter.stats.speed}",
                                style = MaterialTheme.typography.labelSmall,
                                color = BrightGold,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}
