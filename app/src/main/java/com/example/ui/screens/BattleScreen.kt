package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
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
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.GameSettings
import com.example.data.GameSoundEngine
import com.example.game.characters.AbilityKind
import com.example.game.characters.ArenaCatalog
import com.example.game.characters.FighterRoster
import com.example.game.characters.SpecialAbilityConfig
import com.example.game.engine.CombatEngine
import com.example.game.engine.CombatSoundEvent
import com.example.game.engine.FighterAction
import com.example.game.engine.GameInputAction
import com.example.game.engine.GameLoopController
import com.example.game.engine.InputMapper
import com.example.game.engine.MatchResultSummary
import com.example.game.engine.RoundPhase
import com.example.game.engine.StageProjection3D
import com.example.game.engine.drawArena3DStage
import com.example.game.engine.drawDodgeGhostFx
import com.example.game.engine.drawFighter3DModel
import com.example.game.engine.dynamicGlowColor
import com.example.network.ConnectionStatus
import com.example.network.MultiplayerSocketClient
import com.example.network.NetOpponentStatus
import com.example.ui.components.DarkGlassPanel
import com.example.ui.components.FloatingEmbersLayer
import com.example.ui.components.MamsyaPrimaryButton
import com.example.ui.components.MamsyaSecondaryButton
import com.example.ui.state.MatchMode
import com.example.ui.theme.AshGray
import com.example.ui.theme.BloodCrimson
import com.example.ui.theme.BoneWhite
import com.example.ui.theme.BrightGold
import com.example.ui.theme.EmberCrimson
import com.example.ui.theme.MoltenGold
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.ShieldCyan
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun BattleScreen(
    p1FighterId: String,
    p2FighterId: String,
    arenaId: String,
    matchMode: MatchMode,
    opponentLabel: String,
    settings: GameSettings,
    onMatchFinished: (MatchResultSummary) -> Unit,
    onExitToMenu: () -> Unit,
    socketClient: MultiplayerSocketClient? = null,
    localSlot: Int = 0,
    latencyMs: Int? = null,
    opponentStatus: NetOpponentStatus? = null,
    connectionStatus: ConnectionStatus = ConnectionStatus.DISCONNECTED,
) {
    val isOnline = matchMode == MatchMode.ONLINE_ROOM && socketClient != null
    val p1Profile = remember(p1FighterId) { FighterRoster.byId(p1FighterId) }
    val p2Profile = remember(p2FighterId) { FighterRoster.byId(p2FighterId) }
    val arena = remember(arenaId) { ArenaCatalog.byId(arenaId) }
    val haptics = LocalHapticFeedback.current
    val focusRequester = remember { FocusRequester() }

    val inputMapper = remember { InputMapper(settings.inputMapping) }
    LaunchedEffect(settings.inputMapping) {
        inputMapper.config = settings.inputMapping
    }

    var paused by remember { mutableStateOf(false) }

    val loopController = remember(p1FighterId, p2FighterId, arenaId, matchMode, settings.aiDifficulty, settings.roundDurationSeconds) {
        val engine = CombatEngine(
            roundDurationSeconds = settings.roundDurationSeconds,
            difficulty = settings.aiDifficulty,
            isTrainingMode = matchMode == MatchMode.TRAINING,
        )
        GameLoopController(
            engine = engine,
            inputMapper = inputMapper,
            p1Profile = p1Profile,
            p2Profile = p2Profile,
            onSoundEvent = { ev ->
                GameSoundEngine.play(ev)
                if (settings.hapticsEnabled &&
                    (ev == CombatSoundEvent.HEAVY_HIT || ev == CombatSoundEvent.KO_IMPACT || ev == CombatSoundEvent.ULTIMATE_FLASH)
                ) {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                }
            },
            onMatchOver = { finished ->
                onMatchFinished(
                    MatchResultSummary(
                        winnerIndex = finished.winnerIndex ?: 0,
                        p1FighterId = p1Profile.id,
                        p2FighterId = p2Profile.id,
                        opponentName = opponentLabel,
                        arenaId = arena.id,
                        roundsWonP1 = finished.p1.roundsWon,
                        roundsWonP2 = finished.p2.roundsWon,
                        maxComboP1 = finished.p1.maxCombo,
                        damageDealtP1 = finished.p1.totalDamageDealt,
                        damageDealtP2 = finished.p2.totalDamageDealt,
                        finalTimeRemaining = finished.roundTimeRemaining.roundToInt(),
                        isOnlineMatch = matchMode == MatchMode.ONLINE_ROOM,
                        isTraining = matchMode == MatchMode.TRAINING,
                    )
                )
            },
        )
    }

    LaunchedEffect(Unit) {
        inputMapper.onPauseRequested = { paused = !paused }
        runCatching { focusRequester.requestFocus() }
    }

    LaunchedEffect(paused, isOnline) {
        if (!isOnline) {
            loopController.setPaused(paused)
        }
    }

    // Local fixed-timestep simulation ticker (used for LOCAL_AI and TRAINING only)
    LaunchedEffect(loopController, paused, isOnline) {
        if (isOnline || paused) return@LaunchedEffect
        while (true) {
            withFrameNanos { frameNanos ->
                loopController.onDisplayFrame(frameNanos)
            }
        }
    }

    val localMatchState by loopController.matchState.collectAsStateWithLifecycle()
    var onlineMatchState by remember { mutableStateOf(localMatchState) }

    // Online authoritative mode: stream inputs to server & render smoothly interpolated snapshots
    LaunchedEffect(socketClient, isOnline, localSlot) {
        if (!isOnline || socketClient == null) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                val dt = if (lastNanos == 0L) 1f / 60f else ((frameNanos - lastNanos) / 1e9f).coerceIn(0.004f, 0.05f)
                lastNanos = frameNanos
                if (!paused) {
                    val input = inputMapper.consumeControlInput()
                    socketClient.sendPlayerInput(input, dt)
                } else {
                    inputMapper.consumeControlInput()
                }
                socketClient.interpolator.buildFrameState(frameNanos, localSlot)?.let { interpolated ->
                    onlineMatchState = interpolated
                }
            }
        }
    }

    val matchState = if (isOnline) onlineMatchState else localMatchState
    val myFighter = if (isOnline && localSlot == 1) matchState.p2 else matchState.p1
    val camera = remember(matchState.camera, settings.screenShakeEnabled) {
        if (settings.screenShakeEnabled) matchState.camera
        else matchState.camera.copy(shakeX = 0f, shakeY = 0f)
    }

    BackHandler { paused = !paused }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { keyEv ->
                val native = keyEv.nativeKeyEvent
                when (keyEv.type) {
                    KeyEventType.KeyDown -> inputMapper.handleKeyDown(native.keyCode, native.repeatCount)
                    KeyEventType.KeyUp -> inputMapper.handleKeyUp(native.keyCode)
                    else -> false
                }
            },
    ) {
        // 3D Stage World Container (subtle cinematic camera roll applies to world only, keeping HUD sharp)
        val gfxQuality = settings.graphicsQuality
        val p1Ult = matchState.p1.action == FighterAction.ULTIMATE
        val p2Ult = matchState.p2.action == FighterAction.ULTIMATE
        val p1Spec = matchState.p1.action == FighterAction.SPECIAL
        val p2Spec = matchState.p2.action == FighterAction.SPECIAL
        val dynamicLightColor = when {
            p1Ult || p1Spec -> matchState.p1.profile.dynamicGlowColor()
            p2Ult || p2Spec -> matchState.p2.profile.dynamicGlowColor()
            matchState.energyBeams.isNotEmpty() -> matchState.energyBeams.last().color
            matchState.flashAlpha > 0.08f -> matchState.flashColor
            else -> arena.emberColor
        }
        val dynamicLightStrength = when {
            p1Ult || p2Ult -> 0.85f
            p1Spec || p2Spec -> 0.45f
            matchState.energyBeams.isNotEmpty() -> 0.50f
            matchState.flashAlpha > 0.06f -> (matchState.flashAlpha * 0.7f).coerceIn(0f, 0.7f)
            else -> 0f
        }
        val cinematicRoll = when {
            p1Ult && !p2Ult -> -1.8f
            p2Ult && !p1Ult -> 1.8f
            else -> camera.rollDegrees
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val rollActive = gfxQuality.enableSpecularAndDualRim
                    rotationZ = if (rollActive) cinematicRoll else 0f
                    val rollScale = if (rollActive && kotlin.math.abs(cinematicRoll) > 0.3f) 1.045f else 1.0f
                    scaleX = rollScale
                    scaleY = rollScale
                },
        ) {
            Image(
                painter = painterResource(arena.backdropRes),
                contentDescription = arena.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val bgZoom = 1.04f + (camera.zoom - 0.94f) * 0.25f
                        scaleX = bgZoom
                        scaleY = bgZoom
                        translationX = (0.5f - camera.targetX) * 140f + camera.shakeX * 0.35f
                        translationY = camera.targetY * 45f + camera.shakeY * 0.35f
                    },
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to ObsidianVoid.copy(alpha = 0.42f),
                                0.46f to Color.Transparent,
                                0.80f to ObsidianVoid.copy(alpha = 0.48f),
                                1.0f to ObsidianVoid.copy(alpha = 0.88f),
                            )
                        )
                    ),
            )
            FloatingEmbersLayer(
                emberColor = if (dynamicLightStrength > 0.3f) dynamicLightColor else arena.emberColor,
                secondaryColor = arena.primaryTint,
                count = gfxQuality.emberCount,
            )

            // Unified 3D Perspective Canvas: Arena 3D Deck + Dodge Ghosts + Energy Beams + 3D Fighters + Projectiles
            Canvas(modifier = Modifier.fillMaxSize()) {
                val floorY = size.height * arena.floorRatioY
                val unitH = size.height * 0.46f

                // 1. Perspective-projected 3D fighting arena, god-rays, AO & reactive boundary obelisks
                drawArena3DStage(
                    arena = arena,
                    camera = camera,
                    p1X = matchState.p1.x,
                    p2X = matchState.p2.x,
                    elapsedTime = matchState.elapsedTime,
                    quality = gfxQuality,
                    dynamicLightColor = dynamicLightColor,
                    dynamicLightStrength = dynamicLightStrength,
                )

                // 2. Non-graphic dodge/evade afterimage trails
                matchState.dodgeGhosts.forEach { ghost ->
                    drawDodgeGhostFx(ghost, camera, floorY, unitH, size.width)
                }

                // 3. Non-graphic fantasy energy pillar VFX + floor bounce reflection
                matchState.energyBeams.forEach { beam ->
                    val alpha = (beam.life / beam.maxLife).coerceIn(0f, 1f)
                    val pt = StageProjection3D.projectPoint(beam.x, 0f, 0f, camera, size.width, floorY, unitH)
                    val outerW = size.width * beam.widthRatio * camera.zoom * (0.7f + (1f - alpha) * 0.65f)
                    val innerW = outerW * 0.36f
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                beam.secondaryColor.copy(alpha = 0.45f * alpha),
                                beam.color.copy(alpha = 0.78f * alpha),
                                beam.secondaryColor.copy(alpha = 0.45f * alpha),
                                Color.Transparent,
                            ),
                            startX = pt.x - outerW,
                            endX = pt.x + outerW,
                        ),
                        topLeft = Offset(pt.x - outerW, 0f),
                        size = Size(outerW * 2f, pt.y + 18f),
                    )
                    drawRect(
                        color = Color.White.copy(alpha = 0.78f * alpha),
                        topLeft = Offset(pt.x - innerW * 0.5f, 0f),
                        size = Size(innerW, pt.y + 10f),
                    )
                    drawOval(
                        color = beam.color.copy(alpha = 0.68f * alpha),
                        topLeft = Offset(pt.x - outerW * 1.1f, pt.y - 22f),
                        size = Size(outerW * 2.2f, 44f),
                    )
                    if (gfxQuality.enableReflections) {
                        drawOval(
                            brush = Brush.radialGradient(
                                colors = listOf(beam.color.copy(alpha = 0.38f * alpha), Color.Transparent),
                                center = Offset(pt.x, pt.y + 26f),
                                radius = outerW * 1.6f,
                            ),
                            topLeft = Offset(pt.x - outerW * 1.6f, pt.y),
                            size = Size(outerW * 3.2f, 64f),
                        )
                    }
                }

                // 4. Both articulated PBR-lit 3D fighters + floor reflections (HIGH / ULTRA)
                val renderRefl = gfxQuality.enableReflections
                if (matchState.p1.isBusy) {
                    drawFighter3DModel(matchState.p2, floorY, unitH, size.width, camera = camera, quality = gfxQuality, dynamicLightColor = dynamicLightColor, dynamicLightStrength = dynamicLightStrength, renderFloorReflection = renderRefl)
                    drawFighter3DModel(matchState.p1, floorY, unitH, size.width, camera = camera, quality = gfxQuality, dynamicLightColor = dynamicLightColor, dynamicLightStrength = dynamicLightStrength, renderFloorReflection = renderRefl)
                } else {
                    drawFighter3DModel(matchState.p1, floorY, unitH, size.width, camera = camera, quality = gfxQuality, dynamicLightColor = dynamicLightColor, dynamicLightStrength = dynamicLightStrength, renderFloorReflection = renderRefl)
                    drawFighter3DModel(matchState.p2, floorY, unitH, size.width, camera = camera, quality = gfxQuality, dynamicLightColor = dynamicLightColor, dynamicLightStrength = dynamicLightStrength, renderFloorReflection = renderRefl)
                }

                // 5. Fantasy energy projectiles in camera space
                matchState.projectiles.forEach { proj ->
                    val pt = StageProjection3D.projectPoint(proj.x, proj.y, 0f, camera, size.width, floorY, unitH)
                    val r = proj.radius * camera.zoom
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.White, proj.color, proj.color.copy(alpha = 0f)),
                            center = pt,
                            radius = r * (2.2f + if (gfxQuality.enableSpecularAndDualRim) 0.5f else 0f),
                        ),
                        radius = r * (2.2f + if (gfxQuality.enableSpecularAndDualRim) 0.5f else 0f),
                        center = pt,
                    )
                    drawCircle(color = Color.White, radius = r * 0.58f, center = pt)
                    if (gfxQuality.enableReflections) {
                        val floorRefl = StageProjection3D.projectPoint(proj.x, 0f, 0f, camera, size.width, floorY, unitH)
                        drawOval(
                            brush = Brush.radialGradient(
                                colors = listOf(proj.color.copy(alpha = 0.28f), Color.Transparent),
                                center = floorRefl,
                                radius = r * 1.8f,
                            ),
                            topLeft = Offset(floorRefl.x - r * 1.8f, floorRefl.y - r * 0.4f),
                            size = Size(r * 3.6f, r * 0.9f),
                        )
                    }
                }

                // 6. Combat glow particles scaled by GraphicsQuality LOD
                val pScale = gfxQuality.particleMultiplier
                matchState.particles.forEach { p ->
                    val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
                    val pt = StageProjection3D.projectPoint(p.x, p.y, 0f, camera, size.width, floorY, unitH)
                    val rad = p.size * camera.zoom * (0.5f + alpha * 0.6f) * pScale.coerceIn(0.6f, 1.45f)
                    if (gfxQuality.enableSpecularAndDualRim && rad > 4.5f) {
                        drawCircle(
                            color = p.color.copy(alpha = alpha * 0.28f),
                            radius = rad * 1.85f,
                            center = pt,
                        )
                    }
                    drawCircle(
                        color = p.color.copy(alpha = alpha),
                        radius = rad,
                        center = pt,
                    )
                }
            }

            // Floating Combat Popups projected via the same Camera3DState
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val widthPx = constraints.maxWidth.toFloat()
                val heightPx = constraints.maxHeight.toFloat()
                val unitH = heightPx * 0.46f
                val floorY = heightPx * arena.floorRatioY
                matchState.popups.forEach { pop ->
                    val alpha = (pop.life / pop.maxLife).coerceIn(0f, 1f)
                    val pt = StageProjection3D.projectPoint(pop.x, pop.y, 0f, camera, widthPx, floorY, unitH)
                    Text(
                        text = pop.text,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = if (pop.isBig) 26.sp else 18.sp,
                            shadow = Shadow(color = Color.Black, blurRadius = 8f),
                        ),
                        color = pop.color.copy(alpha = alpha),
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .graphicsLayer {
                                translationX = pt.x - 36f
                                translationY = pt.y
                            },
                    )
                }
            }

            if (matchState.flashAlpha > 0.02f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(matchState.flashColor.copy(alpha = matchState.flashAlpha * 0.45f)),
                )
            }
        }

        // HUD Overlay + Responsive Touch Controls
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top Fighting Game HUD (HP, Energy, 99s Timer, Round Diamonds, Pause)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FighterHudBar(
                        name = if (isOnline && localSlot == 0) "${p1Profile.name} (YOU)" else p1Profile.name,
                        portraitRes = p1Profile.portraitRes,
                        health = matchState.p1.health,
                        displayHealth = matchState.p1.displayHealth,
                        maxHealth = matchState.p1.profile.maxHealth,
                        energy = matchState.p1.energy,
                        roundsWon = matchState.p1.roundsWon,
                        isLeft = true,
                        modifier = Modifier.weight(1f),
                    )

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Surface(
                            color = ObsidianCard.copy(alpha = 0.92f),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.5.dp, MoltenGold),
                        ) {
                            Text(
                                text = if (matchMode == MatchMode.TRAINING) "∞" else "${matchState.roundTimeRemaining.toInt().coerceAtLeast(0)}",
                                style = MaterialTheme.typography.displaySmall.copy(fontSize = 24.sp),
                                color = if (matchState.roundTimeRemaining < 15f && matchMode != MatchMode.TRAINING) EmberCrimson else BrightGold,
                                modifier = Modifier
                                    .padding(horizontal = 16.dp, vertical = 4.dp)
                                    .testTag("battle_timer"),
                            )
                        }
                        Text(
                            text = when {
                                matchMode == MatchMode.TRAINING -> "TRAINING"
                                isOnline -> "SERVER AUTH • ${latencyMs ?: "--"}ms"
                                else -> "ROUND ${matchState.roundNumber}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isOnline) Color(0xFF69F0AE) else BoneWhite.copy(alpha = 0.8f),
                        )
                    }

                    FighterHudBar(
                        name = if (isOnline && localSlot == 1) "${p2Profile.name} (YOU)" else p2Profile.name,
                        portraitRes = p2Profile.portraitRes,
                        health = matchState.p2.health,
                        displayHealth = matchState.p2.displayHealth,
                        maxHealth = matchState.p2.profile.maxHealth,
                        energy = matchState.p2.energy,
                        roundsWon = matchState.p2.roundsWon,
                        isLeft = false,
                        modifier = Modifier.weight(1f),
                    )

                    Surface(
                        color = ObsidianCard.copy(alpha = 0.86f),
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, ObsidianBorder),
                    ) {
                        IconButton(
                            onClick = { paused = true },
                            modifier = Modifier.testTag("battle_pause_button"),
                        ) {
                            Icon(Icons.Default.Pause, contentDescription = "Pause match", tint = BrightGold)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    if (matchState.p1.comboCount >= 2) {
                        ComboBadge(matchState.p1.comboCount, BrightGold)
                    } else Spacer(Modifier.width(1.dp))

                    if (matchState.p2.comboCount >= 2) {
                        ComboBadge(matchState.p2.comboCount, EmberCrimson)
                    } else Spacer(Modifier.width(1.dp))
                }
            }

            // Center Round / KO Banner
            AnimatedVisibility(
                visible = matchState.phase == RoundPhase.ROUND_INTRO ||
                    matchState.phase == RoundPhase.KO_BANNER ||
                    matchState.phase == RoundPhase.TIME_OVER,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                val bannerTitle = when (matchState.phase) {
                    RoundPhase.ROUND_INTRO -> if (matchState.phaseTimer > 0.75f) "ROUND ${matchState.roundNumber}" else "FIGHT!"
                    RoundPhase.KO_BANNER -> "K.O.!"
                    RoundPhase.TIME_OVER -> "TIME OVER"
                    else -> ""
                }
                val bannerSub = when (matchState.phase) {
                    RoundPhase.KO_BANNER, RoundPhase.TIME_OVER -> matchState.lastRoundWinnerText
                    else -> arena.name
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = bannerTitle,
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = 54.sp,
                            letterSpacing = 6.sp,
                            shadow = Shadow(color = Color.Black, blurRadius = 18f),
                        ),
                        color = if (bannerTitle == "K.O.!") EmberCrimson else BrightGold,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = bannerSub,
                        style = MaterialTheme.typography.titleMedium.copy(
                            letterSpacing = 3.sp,
                            shadow = Shadow(color = Color.Black, blurRadius = 12f),
                        ),
                        color = BoneWhite,
                    )
                }
            }

            // Bottom Configurable Touch Controls (supports left/right side swap + DODGE button)
            val btnSize = (50f * settings.controlScale).dp.coerceAtLeast(48.dp)
            val abilSize = (48f * settings.controlScale).dp.coerceAtLeast(48.dp)
            val dodgeReady = myFighter.dodgeCooldown <= 0.01f

            val movementCluster: @Composable () -> Unit = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    HoldControlButton(
                        icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        label = "LEFT",
                        size = btnSize,
                        accent = BoneWhite,
                        onPressedChange = { inputMapper.setActionHeld(GameInputAction.MOVE_LEFT, it) },
                        testTag = "btn_move_left",
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        TapControlButton(
                            icon = Icons.Default.KeyboardArrowUp,
                            label = "JUMP",
                            size = abilSize,
                            accent = BrightGold,
                            onTap = { inputMapper.triggerAction(GameInputAction.JUMP) },
                            testTag = "btn_jump",
                        )
                        HoldControlButton(
                            icon = Icons.Default.Shield,
                            label = "GUARD",
                            size = btnSize,
                            accent = ShieldCyan,
                            onPressedChange = { inputMapper.setActionHeld(GameInputAction.BLOCK, it) },
                            testTag = "btn_block",
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        TapControlButton(
                            icon = Icons.AutoMirrored.Filled.DirectionsRun,
                            label = if (dodgeReady) "DODGE" else String.format(Locale.US, "%.1f", myFighter.dodgeCooldown),
                            size = abilSize,
                            accent = if (dodgeReady) Color(0xFF9DE3FF) else AshGray,
                            highlighted = dodgeReady,
                            enabled = dodgeReady,
                            onTap = { inputMapper.triggerAction(GameInputAction.DODGE) },
                            testTag = "btn_dodge",
                        )
                        HoldControlButton(
                            icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            label = "RIGHT",
                            size = btnSize,
                            accent = BoneWhite,
                            onPressedChange = { inputMapper.setActionHeld(GameInputAction.MOVE_RIGHT, it) },
                            testTag = "btn_move_right",
                        )
                    }
                }
            }

            val attackCluster: @Composable () -> Unit = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    val abilities = myFighter.profile.abilities
                    if (abilities.size >= 4) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                SpecialAbilityButton(
                                    ability = abilities[0],
                                    energy = myFighter.energy,
                                    cooldown = myFighter.abilityCooldowns.getOrElse(0) { 0f },
                                    size = abilSize,
                                    onTap = { inputMapper.triggerAction(GameInputAction.ABILITY_1) },
                                )
                                SpecialAbilityButton(
                                    ability = abilities[1],
                                    energy = myFighter.energy,
                                    cooldown = myFighter.abilityCooldowns.getOrElse(1) { 0f },
                                    size = abilSize,
                                    onTap = { inputMapper.triggerAction(GameInputAction.ABILITY_2) },
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                SpecialAbilityButton(
                                    ability = abilities[2],
                                    energy = myFighter.energy,
                                    cooldown = myFighter.abilityCooldowns.getOrElse(2) { 0f },
                                    size = abilSize,
                                    onTap = { inputMapper.triggerAction(GameInputAction.ABILITY_3) },
                                )
                                SpecialAbilityButton(
                                    ability = abilities[3],
                                    energy = myFighter.energy,
                                    cooldown = myFighter.abilityCooldowns.getOrElse(3) { 0f },
                                    size = abilSize,
                                    isUltimate = true,
                                    onTap = { inputMapper.triggerAction(GameInputAction.ABILITY_4) },
                                )
                            }
                        }
                    }

                    TapActionTextButton(
                        label = "LIGHT",
                        sub = "FAST",
                        size = btnSize + 4.dp,
                        bg = ObsidianCard.copy(alpha = 0.85f),
                        border = MoltenGold,
                        onTap = { inputMapper.triggerAction(GameInputAction.LIGHT_ATTACK) },
                        testTag = "btn_light",
                    )
                    TapActionTextButton(
                        label = "HEAVY",
                        sub = "POWER",
                        size = btnSize + 10.dp,
                        bg = BloodCrimson.copy(alpha = 0.9f),
                        border = BrightGold,
                        onTap = { inputMapper.triggerAction(GameInputAction.HEAVY_ATTACK) },
                        testTag = "btn_heavy",
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                if (settings.inputMapping.swapTouchSides) {
                    attackCluster()
                    movementCluster()
                } else {
                    movementCluster()
                    attackCluster()
                }
            }
        }

        // Online Disconnect / Reconnecting Banner
        if (isOnline && !paused && (connectionStatus == ConnectionStatus.RECONNECTING || opponentStatus?.connected == false)) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianVoid.copy(alpha = 0.65f)),
                contentAlignment = Alignment.Center,
            ) {
                DarkGlassPanel(borderColor = EmberCrimson, modifier = Modifier.width(380.dp)) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = if (connectionStatus == ConnectionStatus.RECONNECTING) "RECONNECTING TO SERVER" else "OPPONENT DISCONNECTED",
                            style = MaterialTheme.typography.titleMedium,
                            color = BrightGold,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (connectionStatus == ConnectionStatus.RECONNECTING) {
                                "Restoring your fighter slot automatically..."
                            } else {
                                "Match paused. Waiting up to 15 seconds for reconnect..."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = BoneWhite,
                        )
                    }
                }
            }
        }

        // Pause Overlay
        if (paused) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianVoid.copy(alpha = 0.78f)),
                contentAlignment = Alignment.Center,
            ) {
                DarkGlassPanel(
                    borderColor = MoltenGold,
                    modifier = Modifier.width(340.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(if (isOnline) "MATCH MENU" else "PAUSED", style = MaterialTheme.typography.displaySmall, color = BrightGold)
                        Text(
                            text = "${p1Profile.name} vs ${p2Profile.name}",
                            style = MaterialTheme.typography.labelMedium,
                            color = AshGray,
                        )
                        Spacer(Modifier.height(4.dp))
                        MamsyaPrimaryButton(
                            text = "Resume Battle",
                            icon = Icons.Default.PlayArrow,
                            onClick = { paused = false },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "pause_resume_button",
                        )
                        if (!isOnline) {
                            MamsyaSecondaryButton(
                                text = "Restart Match",
                                onClick = {
                                    loopController.restart()
                                    paused = false
                                },
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "pause_restart_button",
                            )
                        }
                        MamsyaSecondaryButton(
                            text = if (isOnline) "Leave Online Room" else "Exit to Main Menu",
                            onClick = onExitToMenu,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "pause_exit_button",
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SpecialAbilityButton(
    ability: SpecialAbilityConfig,
    energy: Float,
    cooldown: Float,
    size: Dp,
    isUltimate: Boolean = false,
    onTap: () -> Unit,
) {
    val ready = energy >= ability.energyCost && cooldown <= 0.01f
    val icon = when (ability.kind) {
        AbilityKind.ENERGY_WAVE -> Icons.Default.Bolt
        AbilityKind.DASH_STRIKE -> Icons.Default.FlashOn
        AbilityKind.SHIELD_PULSE -> Icons.Default.Shield
        AbilityKind.METEOR_SLAM -> Icons.Default.AutoAwesome
    }
    val accent = if (ready) (if (isUltimate) BrightGold else ability.fxColor) else AshGray

    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (ready) ability.fxColor.copy(alpha = if (isUltimate) 0.30f else 0.22f)
                else ObsidianCard.copy(alpha = 0.72f)
            )
            .border(
                width = if (ready) 1.8.dp else 1.dp,
                color = accent.copy(alpha = if (ready) 0.95f else 0.32f),
                shape = RoundedCornerShape(10.dp),
            )
            .pointerInput(ready) {
                if (ready) {
                    detectTapGestures(onPress = { onTap() })
                }
            }
            .testTag("btn_ability_${ability.index}"),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (cooldown > 0.05f) {
                Text(
                    text = String.format(Locale.US, "%.1f", cooldown),
                    style = MaterialTheme.typography.labelMedium,
                    color = BoneWhite.copy(alpha = 0.85f),
                    fontWeight = FontWeight.Bold,
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = ability.name,
                    tint = accent,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = ability.shortCode,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                color = accent,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun FighterHudBar(
    name: String,
    portraitRes: Int,
    health: Float,
    displayHealth: Float,
    maxHealth: Float,
    energy: Float,
    roundsWon: Int,
    isLeft: Boolean,
    modifier: Modifier = Modifier,
) {
    val hpFrac = (health / maxHealth).coerceIn(0f, 1f)
    val trailFrac = (displayHealth / maxHealth).coerceIn(hpFrac, 1f)
    val enFrac = (energy / 100f).coerceIn(0f, 1f)
    val frameColor = if (isLeft) MoltenGold else EmberCrimson

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (isLeft && portraitRes != 0) {
            Image(
                painter = painterResource(id = portraitRes),
                contentDescription = name,
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .border(1.5.dp, frameColor, RoundedCornerShape(4.dp)),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = if (isLeft) Alignment.Start else Alignment.End,
        ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isLeft) {
                Text(name, style = MaterialTheme.typography.titleSmall, color = BoneWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${health.toInt()}", style = MaterialTheme.typography.labelSmall, color = BrightGold)
                    RoundDiamonds(roundsWon, isLeft = true)
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    RoundDiamonds(roundsWon, isLeft = false)
                    Text("${health.toInt()}", style = MaterialTheme.typography.labelSmall, color = BrightGold)
                }
                Text(name, style = MaterialTheme.typography.titleSmall, color = BoneWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(16.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(ObsidianVoid.copy(alpha = 0.85f))
                .border(1.2.dp, MoltenGold.copy(alpha = 0.75f), RoundedCornerShape(3.dp)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(trailFrac)
                    .fillMaxHeight()
                    .align(if (isLeft) Alignment.CenterStart else Alignment.CenterEnd)
                    .background(Color(0xFFFFD8A8)),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(hpFrac)
                    .fillMaxHeight()
                    .align(if (isLeft) Alignment.CenterStart else Alignment.CenterEnd)
                    .background(
                        Brush.horizontalGradient(
                            if (isLeft) listOf(BloodCrimson, EmberCrimson, BrightGold)
                            else listOf(BrightGold, EmberCrimson, BloodCrimson)
                        )
                    ),
            )
        }
        Spacer(Modifier.height(3.dp))
        Row(
            modifier = Modifier.fillMaxWidth(0.78f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(7.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(ObsidianVoid.copy(alpha = 0.85f))
                    .border(0.8.dp, ObsidianBorder, RoundedCornerShape(2.dp)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(enFrac)
                        .fillMaxHeight()
                        .align(if (isLeft) Alignment.CenterStart else Alignment.CenterEnd)
                        .background(if (energy >= 100f) BrightGold else MoltenGold.copy(alpha = 0.85f)),
                )
            }
            Text(
                text = "${energy.toInt()}%",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                color = if (energy >= 100f) BrightGold else AshGray,
            )
        }
        }
        if (!isLeft && portraitRes != 0) {
            Image(
                painter = painterResource(id = portraitRes),
                contentDescription = name,
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .border(1.5.dp, frameColor, RoundedCornerShape(4.dp)),
            )
        }
    }
}

@Composable
private fun RoundDiamonds(wins: Int, isLeft: Boolean) {
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        val slots = if (isLeft) listOf(0, 1) else listOf(1, 0)
        slots.forEach { idx ->
            val lit = wins > idx
            Box(
                modifier = Modifier
                    .size(11.dp)
                    .graphicsLayer { rotationZ = 45f }
                    .background(if (lit) BrightGold else ObsidianCard)
                    .border(1.dp, if (lit) BoneWhite else MoltenGold.copy(alpha = 0.5f)),
            )
        }
    }
}

@Composable
private fun ComboBadge(count: Int, color: Color) {
    Surface(
        color = ObsidianVoid.copy(alpha = 0.72f),
        shape = RoundedCornerShape(4.dp),
        border = BorderStroke(1.dp, color),
    ) {
        Text(
            text = "$count HIT COMBO",
            style = MaterialTheme.typography.titleMedium,
            color = color,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun HoldControlButton(
    icon: ImageVector,
    label: String,
    size: Dp,
    accent: Color,
    onPressedChange: (Boolean) -> Unit,
    testTag: String,
) {
    var pressed by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(if (pressed) BloodCrimson.copy(alpha = 0.85f) else ObsidianCard.copy(alpha = 0.76f))
            .border(1.4.dp, if (pressed) BrightGold else accent.copy(alpha = 0.55f), CircleShape)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        onPressedChange(true)
                        try {
                            awaitRelease()
                        } finally {
                            pressed = false
                            onPressedChange(false)
                        }
                    },
                )
            }
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = label, tint = if (pressed) BrightGold else accent, modifier = Modifier.size(22.dp))
            Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp), color = BoneWhite.copy(alpha = 0.75f))
        }
    }
}

@Composable
private fun TapControlButton(
    icon: ImageVector,
    label: String,
    size: Dp,
    accent: Color,
    highlighted: Boolean = false,
    enabled: Boolean = true,
    onTap: () -> Unit,
    testTag: String,
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(
                if (highlighted) accent.copy(alpha = 0.22f) else ObsidianCard.copy(alpha = 0.72f)
            )
            .border(if (highlighted) 1.8.dp else 1.2.dp, accent.copy(alpha = if (enabled) 0.9f else 0.3f), CircleShape)
            .pointerInput(enabled) {
                if (enabled) {
                    detectTapGestures(onPress = { onTap() })
                }
            }
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(19.dp))
            Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp), color = accent)
        }
    }
}

@Composable
private fun TapActionTextButton(
    label: String,
    sub: String,
    size: Dp,
    bg: Color,
    border: Color,
    onTap: () -> Unit,
    testTag: String,
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(bg)
            .border(1.8.dp, border, CircleShape)
            .pointerInput(Unit) {
                detectTapGestures(onPress = { onTap() })
            }
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = BoneWhite, fontWeight = FontWeight.ExtraBold)
            Text(sub, style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp), color = BrightGold)
        }
    }
}
