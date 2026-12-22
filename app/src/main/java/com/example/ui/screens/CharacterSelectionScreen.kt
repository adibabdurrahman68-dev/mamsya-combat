package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.characters.ArenaCatalog
import com.example.game.characters.FighterProfile
import com.example.game.characters.FighterRoster
import com.example.game.characters.SpecialAbilityConfig
import com.example.game.engine.Fighter3DPortraitCanvas
import com.example.game.engine.FighterShowcaseCanvas
import com.example.game.engine.GraphicsQuality
import com.example.game.engine.dynamicGlowColor
import com.example.ui.components.DarkGlassPanel
import com.example.ui.components.FighterStatBar
import com.example.ui.components.FloatingEmbersLayer
import com.example.ui.components.MamsyaPrimaryButton
import com.example.ui.components.MamsyaSecondaryButton
import com.example.ui.components.MamsyaTopBar
import com.example.ui.theme.AshGray
import com.example.ui.theme.BoneWhite
import com.example.ui.theme.BrightGold
import com.example.ui.theme.EmberCrimson
import com.example.ui.theme.MoltenGold
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianVoid

@Composable
fun CharacterSelectionScreen(
    p1FighterId: String,
    p2FighterId: String,
    selectedArenaId: String,
    graphicsQuality: GraphicsQuality = GraphicsQuality.HIGH,
    onSelectP1: (String) -> Unit,
    onSelectP2: (String) -> Unit,
    onNextArena: () -> Unit,
    onQuickFight: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }

    var editingSlot by remember { mutableIntStateOf(0) } // 0 = P1, 1 = P2
    val p1 = FighterRoster.byId(p1FighterId)
    val p2 = FighterRoster.byId(p2FighterId)
    val arena = ArenaCatalog.byId(selectedArenaId)

    var p1Yaw by remember(p1FighterId) { mutableFloatStateOf(p1.modelAsset.defaultYawDegrees) }
    var p2Yaw by remember(p2FighterId) { mutableFloatStateOf(-p2.modelAsset.defaultYawDegrees) }

    val idleTransition = rememberInfiniteTransition(label = "select_idle")
    val animTime by idleTransition.animateFloat(
        initialValue = 0f,
        targetValue = 12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "anim_time",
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
                    Brush.verticalGradient(
                        colors = listOf(
                            ObsidianVoid.copy(alpha = 0.86f),
                            ObsidianVoid.copy(alpha = 0.50f),
                            ObsidianVoid.copy(alpha = 0.94f),
                        )
                    )
                ),
        )
        FloatingEmbersLayer(
            emberColor = arena.emberColor,
            secondaryColor = EmberCrimson,
            count = graphicsQuality.emberCount.coerceAtMost(42),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            MamsyaTopBar(
                title = "Choose Your Champion",
                subtitle = "${FighterRoster.all.size} Fighters  •  Official Portraits & Interactive 3D Models",
                onBack = onBack,
                trailing = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SlotToggleChip(
                            label = "PICK P1",
                            selected = editingSlot == 0,
                            accent = BrightGold,
                            onClick = { editingSlot = 0 },
                            testTag = "pick_p1_tab",
                        )
                        SlotToggleChip(
                            label = "PICK P2 (AI)",
                            selected = editingSlot == 1,
                            accent = EmberCrimson,
                            onClick = { editingSlot = 1 },
                            testTag = "pick_p2_tab",
                        )
                    }
                },
            )

            // Center VS Showcase: P1 Profile | Large 3D P1 | VS | Large 3D P2 | P2 Profile
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AnimatedContent(
                    targetState = p1,
                    transitionSpec = {
                        (fadeIn(tween(240)) + slideInHorizontally(tween(240)) { -it / 5 }) togetherWith
                            (fadeOut(tween(150)) + slideOutHorizontally(tween(150)) { -it / 6 })
                    },
                    label = "p1_details_anim",
                    modifier = Modifier
                        .weight(0.24f)
                        .fillMaxHeight()
                        .padding(vertical = 4.dp),
                ) { fighter ->
                    FighterDetailsColumn(
                        label = "PLAYER 1",
                        fighter = fighter,
                        accent = BrightGold,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                // Large Interactive 3D P1 Pedestal with smooth transition & glow halo
                Box(
                    modifier = Modifier
                        .weight(0.24f)
                        .fillMaxHeight()
                        .pointerInput(p1FighterId) {
                            detectHorizontalDragGestures { _, dragAmount ->
                                p1Yaw += dragAmount * 0.65f
                            }
                        }
                        .testTag("p1_3d_showcase"),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(p1.dynamicGlowColor().copy(alpha = 0.24f), Color.Transparent),
                                )
                            ),
                    )
                    AnimatedContent(
                        targetState = p1,
                        transitionSpec = {
                            (fadeIn(tween(260)) + scaleIn(tween(260), initialScale = 0.88f) + slideInHorizontally(tween(260)) { -it / 4 }) togetherWith
                                (fadeOut(tween(160)) + slideOutHorizontally(tween(160)) { -it / 6 })
                        },
                        label = "p1_3d_anim",
                        modifier = Modifier.fillMaxSize(),
                    ) { fighter ->
                        FighterShowcaseCanvas(
                            profile = fighter,
                            facing = 1,
                            animTime = animTime,
                            yawOverrideDegrees = if (fighter.id == p1FighterId) p1Yaw else fighter.modelAsset.defaultYawDegrees,
                            quality = graphicsQuality,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    RotateHintPill(
                        color = BrightGold,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 2.dp),
                    )
                }

                // Center VS Crest
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.width(44.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .width(1.5.dp)
                            .height(28.dp)
                            .background(MoltenGold.copy(alpha = 0.55f)),
                    )
                    Text(
                        text = "VS",
                        style = MaterialTheme.typography.headlineMedium.copy(fontSize = 22.sp),
                        color = EmberCrimson,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Box(
                        modifier = Modifier
                            .width(1.5.dp)
                            .height(28.dp)
                            .background(MoltenGold.copy(alpha = 0.55f)),
                    )
                }

                // Large Interactive 3D P2 Pedestal with smooth transition & glow halo
                Box(
                    modifier = Modifier
                        .weight(0.24f)
                        .fillMaxHeight()
                        .pointerInput(p2FighterId) {
                            detectHorizontalDragGestures { _, dragAmount ->
                                p2Yaw += dragAmount * 0.65f
                            }
                        }
                        .testTag("p2_3d_showcase"),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(p2.dynamicGlowColor().copy(alpha = 0.24f), Color.Transparent),
                                )
                            ),
                    )
                    AnimatedContent(
                        targetState = p2,
                        transitionSpec = {
                            (fadeIn(tween(260)) + scaleIn(tween(260), initialScale = 0.88f) + slideInHorizontally(tween(260)) { it / 4 }) togetherWith
                                (fadeOut(tween(160)) + slideOutHorizontally(tween(160)) { it / 6 })
                        },
                        label = "p2_3d_anim",
                        modifier = Modifier.fillMaxSize(),
                    ) { fighter ->
                        FighterShowcaseCanvas(
                            profile = fighter,
                            facing = -1,
                            animTime = animTime + 1.4f,
                            yawOverrideDegrees = if (fighter.id == p2FighterId) p2Yaw else -fighter.modelAsset.defaultYawDegrees,
                            quality = graphicsQuality,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    RotateHintPill(
                        color = EmberCrimson,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 2.dp),
                    )
                }

                AnimatedContent(
                    targetState = p2,
                    transitionSpec = {
                        (fadeIn(tween(240)) + slideInHorizontally(tween(240)) { it / 5 }) togetherWith
                            (fadeOut(tween(150)) + slideOutHorizontally(tween(150)) { it / 6 })
                    },
                    label = "p2_details_anim",
                    modifier = Modifier
                        .weight(0.24f)
                        .fillMaxHeight()
                        .padding(vertical = 4.dp),
                ) { fighter ->
                    FighterDetailsColumn(
                        label = "PLAYER 2 • AI",
                        fighter = fighter,
                        accent = EmberCrimson,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            // Bottom 8-Portrait Strip + Fight / Arena CTAs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    FighterRoster.all.forEach { fighter ->
                        val isP1 = fighter.id == p1FighterId
                        val isP2 = fighter.id == p2FighterId
                        val borderColor = when {
                            isP1 && isP2 -> BrightGold
                            isP1 -> MoltenGold
                            isP2 -> EmberCrimson
                            else -> ObsidianBorder
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(78.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            if (isP1 || isP2) fighter.accentColor.copy(alpha = 0.28f) else ObsidianCard,
                                            ObsidianVoid,
                                        )
                                    )
                                )
                                .border(
                                    width = if (isP1 || isP2) 2.dp else 1.dp,
                                    color = borderColor,
                                    shape = RoundedCornerShape(5.dp),
                                )
                                .clickable {
                                    if (editingSlot == 0) onSelectP1(fighter.id)
                                    else onSelectP2(fighter.id)
                                }
                                .testTag("roster_card_${fighter.id}"),
                        ) {
                            // Live 3D bust portrait matching the fighter's actual 3D model
                            Fighter3DPortraitCanvas(
                                profile = fighter,
                                modifier = Modifier.fillMaxSize(),
                            )

                            // Top corner P1 / P2 selection pills
                            Row(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(3.dp),
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                if (isP1) CornerTag("P1", MoltenGold, ObsidianVoid)
                                if (isP2) CornerTag("P2", EmberCrimson, BoneWhite)
                            }

                            // Bottom gradient scrim + Fighter Name
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color.Transparent, ObsidianVoid.copy(alpha = 0.94f))
                                        )
                                    )
                                    .padding(horizontal = 3.dp, vertical = 3.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = fighter.name,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                    color = if (isP1 || isP2) BrightGold else BoneWhite,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.width(152.dp),
                ) {
                    MamsyaPrimaryButton(
                        text = "Fight Now",
                        icon = Icons.AutoMirrored.Filled.ArrowForward,
                        onClick = onQuickFight,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "char_fight_now",
                    )
                    MamsyaSecondaryButton(
                        text = "Pick Arena",
                        icon = Icons.Default.Landscape,
                        onClick = onNextArena,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "char_pick_arena",
                    )
                }
            }
        }
    }
}

@Composable
private fun FighterDetailsColumn(
    label: String,
    fighter: FighterProfile,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()
    DarkGlassPanel(
        modifier = modifier,
        borderColor = accent.copy(alpha = 0.55f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(10.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = accent,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = fighter.name,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp),
                color = BoneWhite,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = fighter.title,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = BrightGold.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${fighter.postureLabel} • ${fighter.outfitLabel}",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = AshGray,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "\"${fighter.quote}\"",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 9.5.sp,
                    fontStyle = FontStyle.Italic,
                    lineHeight = 12.sp,
                ),
                color = BoneWhite.copy(alpha = 0.78f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(Modifier.height(6.dp))
            FighterStatBar("ATK", fighter.stats.attack, EmberCrimson)
            Spacer(Modifier.height(3.dp))
            FighterStatBar("SPD", fighter.stats.speed, BrightGold)
            Spacer(Modifier.height(3.dp))
            FighterStatBar("DEF", fighter.stats.defense, MoltenGold)
            Spacer(Modifier.height(3.dp))
            FighterStatBar("RNG", fighter.stats.range, fighter.accentColor)

            Spacer(Modifier.height(6.dp))
            Text(
                text = "SPECIAL ABILITIES",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                color = accent,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(3.dp))
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                fighter.abilities.forEach { ability ->
                    AbilityPreviewRow(ability)
                }
            }
        }
    }
}

@Composable
private fun AbilityPreviewRow(ability: SpecialAbilityConfig) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(3.dp))
            .background(ObsidianVoid.copy(alpha = 0.65f))
            .border(0.7.dp, ability.fxColor.copy(alpha = 0.45f), RoundedCornerShape(3.dp))
            .padding(horizontal = 5.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(2.dp))
                .background(ability.fxColor.copy(alpha = 0.25f))
                .padding(horizontal = 4.dp, vertical = 1.dp),
        ) {
            Text(
                text = ability.shortCode,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                color = ability.fxColor,
                fontWeight = FontWeight.ExtraBold,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = ability.name,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = BoneWhite,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = "${ability.energyCost.toInt()}E",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
            color = BrightGold,
        )
    }
}

@Composable
private fun RotateHintPill(color: Color, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(ObsidianVoid.copy(alpha = 0.68f))
            .border(0.8.dp, color.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = Icons.Default.SwapHoriz,
            contentDescription = "Drag to rotate 3D fighter",
            tint = color,
            modifier = Modifier.size(12.dp),
        )
        Text(
            text = "ROTATE",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
            color = BoneWhite.copy(alpha = 0.8f),
        )
    }
}

@Composable
private fun SlotToggleChip(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag(testTag),
        color = if (selected) accent.copy(alpha = 0.2f) else ObsidianCard.copy(alpha = 0.85f),
        shape = RoundedCornerShape(4.dp),
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) accent else ObsidianBorder),
        onClick = onClick,
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) accent else AshGray,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun CornerTag(text: String, bg: Color, fg: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(2.dp))
            .background(bg)
            .padding(horizontal = 4.dp, vertical = 1.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
            color = fg,
            fontWeight = FontWeight.ExtraBold,
        )
    }
}
