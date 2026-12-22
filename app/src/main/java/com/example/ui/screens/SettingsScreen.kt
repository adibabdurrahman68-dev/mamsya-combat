package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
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
import com.example.data.GameSettings
import com.example.data.onGoogleSignInClicked
import com.example.data.signOutUser
import com.example.game.engine.AiDifficulty
import com.example.game.engine.GameInputAction
import com.example.game.engine.GraphicsQuality
import com.example.game.engine.InputPreset
import com.example.ui.components.DarkGlassPanel
import com.example.ui.components.MamsyaPrimaryButton
import com.example.ui.components.MamsyaSecondaryButton
import com.example.ui.components.MamsyaTopBar
import com.example.ui.theme.AshGray
import com.example.ui.theme.BloodCrimson
import com.example.ui.theme.BoneWhite
import com.example.ui.theme.BrightGold
import com.example.ui.theme.EmberCrimson
import com.example.ui.theme.MoltenGold
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianVoid
import com.google.firebase.auth.FirebaseUser
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: GameSettings,
    currentUser: FirebaseUser?,
    onAliasChange: (String) -> Unit,
    onSfxVolumeChange: (Float) -> Unit,
    onHapticsChange: (Boolean) -> Unit,
    onScreenShakeChange: (Boolean) -> Unit,
    onControlScaleChange: (Float) -> Unit,
    onRoundDurationChange: (Int) -> Unit,
    onAiDifficultyChange: (AiDifficulty) -> Unit,
    onGraphicsQualityChange: (GraphicsQuality) -> Unit,
    onInputPresetChange: (InputPreset) -> Unit,
    onSwapTouchSidesChange: (Boolean) -> Unit,
    onKeyBindingChange: (GameInputAction, Int) -> Unit,
    onResetInputBindings: () -> Unit,
    onAuthError: (String) -> Unit,
    onBack: () -> Unit,
) {
    var rebindingAction by remember { mutableStateOf<GameInputAction?>(null) }
    val keyFocusRequester = remember { FocusRequester() }

    LaunchedEffect(rebindingAction) {
        if (rebindingAction != null) {
            runCatching { keyFocusRequester.requestFocus() }
        }
    }

    BackHandler {
        if (rebindingAction != null) rebindingAction = null else onBack()
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var aliasDraft by remember(settings.playerAlias) { mutableStateOf(settings.playerAlias) }
    var signingIn by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
            .focusRequester(keyFocusRequester)
            .focusable()
            .onPreviewKeyEvent { ev ->
                val target = rebindingAction
                if (target != null && ev.type == KeyEventType.KeyDown) {
                    onKeyBindingChange(target, ev.nativeKeyEvent.keyCode)
                    rebindingAction = null
                    true
                } else {
                    false
                }
            },
    ) {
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
                            ObsidianVoid.copy(alpha = 0.92f),
                            ObsidianVoid.copy(alpha = 0.84f),
                            ObsidianVoid.copy(alpha = 0.96f),
                        )
                    )
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            MamsyaTopBar(
                title = "Settings",
                subtitle = "Audio, combat tuning, input mapping & account",
                onBack = onBack,
            )

            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Left Column: Combat & Audio
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    DarkGlassPanel(borderColor = MoltenGold.copy(alpha = 0.45f)) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text("COMBAT SETTINGS", style = MaterialTheme.typography.titleMedium, color = BrightGold)

                            Text("AI Difficulty", style = MaterialTheme.typography.labelMedium, color = AshGray)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                AiDifficulty.entries.forEach { diff ->
                                    val selected = diff == settings.aiDifficulty
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("diff_${diff.name.lowercase()}"),
                                        color = if (selected) BloodCrimson else ObsidianCard,
                                        shape = RoundedCornerShape(4.dp),
                                        border = BorderStroke(1.dp, if (selected) BrightGold else ObsidianBorder),
                                        onClick = { onAiDifficultyChange(diff) },
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = diff.label,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (selected) BoneWhite else AshGray,
                                            )
                                        }
                                    }
                                }
                            }

                            Text("Round Timer", style = MaterialTheme.typography.labelMedium, color = AshGray)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                listOf(60, 99, 120).forEach { sec ->
                                    val selected = sec == settings.roundDurationSeconds
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp),
                                        color = if (selected) MoltenGold.copy(alpha = 0.25f) else ObsidianCard,
                                        shape = RoundedCornerShape(4.dp),
                                        border = BorderStroke(1.dp, if (selected) MoltenGold else ObsidianBorder),
                                        onClick = { onRoundDurationChange(sec) },
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = "${sec}s",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (selected) BrightGold else AshGray,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    DarkGlassPanel(borderColor = BrightGold.copy(alpha = 0.50f)) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("GRAPHICS QUALITY (LOD)", style = MaterialTheme.typography.titleMedium, color = BrightGold)
                                Text(
                                    text = settings.graphicsQuality.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MoltenGold,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                GraphicsQuality.entries.forEach { q ->
                                    val selected = q == settings.graphicsQuality
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("gfx_${q.name.lowercase()}"),
                                        color = if (selected) BloodCrimson else ObsidianCard,
                                        shape = RoundedCornerShape(4.dp),
                                        border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) BrightGold else ObsidianBorder),
                                        onClick = { onGraphicsQualityChange(q) },
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = q.label,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (selected) BoneWhite else AshGray,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            )
                                        }
                                    }
                                }
                            }
                            Text(
                                text = settings.graphicsQuality.shortSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = AshGray,
                            )
                        }
                    }

                    DarkGlassPanel(borderColor = ObsidianBorder) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text("AUDIO & FEEDBACK", style = MaterialTheme.typography.titleMedium, color = BrightGold)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("SFX Volume", style = MaterialTheme.typography.bodyMedium, color = BoneWhite)
                                Text("${(settings.sfxVolume * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = BrightGold)
                            }
                            Slider(
                                value = settings.sfxVolume,
                                onValueChange = onSfxVolumeChange,
                                colors = SliderDefaults.colors(
                                    thumbColor = BrightGold,
                                    activeTrackColor = EmberCrimson,
                                    inactiveTrackColor = ObsidianBorder,
                                ),
                            )
                            SettingSwitchRow("Impact Screen Shake", settings.screenShakeEnabled, onScreenShakeChange)
                            SettingSwitchRow("Haptic Feedback", settings.hapticsEnabled, onHapticsChange)
                        }
                    }
                }

                // Right Column: Configurable Input Mapping & Account
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    DarkGlassPanel(borderColor = MoltenGold.copy(alpha = 0.5f)) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("INPUT MAPPING", style = MaterialTheme.typography.titleMedium, color = BrightGold)
                                Surface(
                                    onClick = onResetInputBindings,
                                    shape = RoundedCornerShape(4.dp),
                                    color = ObsidianCard,
                                    border = BorderStroke(1.dp, ObsidianBorder),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_reset_inputs"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        androidx.compose.material3.Icon(
                                            Icons.Default.Restore,
                                            contentDescription = "Reset input mapping",
                                            tint = BrightGold,
                                        )
                                        Text("Reset", style = MaterialTheme.typography.labelSmall, color = BoneWhite)
                                    }
                                }
                            }

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Touch Button Scale", style = MaterialTheme.typography.bodyMedium, color = BoneWhite)
                                Text("${(settings.controlScale * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = BrightGold)
                            }
                            Slider(
                                value = settings.controlScale,
                                valueRange = 0.85f..1.2f,
                                onValueChange = onControlScaleChange,
                                colors = SliderDefaults.colors(
                                    thumbColor = BrightGold,
                                    activeTrackColor = MoltenGold,
                                    inactiveTrackColor = ObsidianBorder,
                                ),
                            )

                            SettingSwitchRow(
                                label = "Swap Left / Right Controls",
                                checked = settings.inputMapping.swapTouchSides,
                                onCheckedChange = onSwapTouchSidesChange,
                            )

                            Text("Key Preset", style = MaterialTheme.typography.labelMedium, color = AshGray)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                InputPreset.entries.forEach { preset ->
                                    val selected = settings.inputMapping.preset == preset
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("preset_${preset.name.lowercase()}"),
                                        color = if (selected) BloodCrimson else ObsidianCard,
                                        shape = RoundedCornerShape(4.dp),
                                        border = BorderStroke(1.dp, if (selected) BrightGold else ObsidianBorder),
                                        onClick = {
                                            rebindingAction = null
                                            onInputPresetChange(preset)
                                        },
                                    ) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                                            Text(
                                                text = preset.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (selected) BoneWhite else AshGray,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }
                            }

                            if (rebindingAction != null) {
                                Text(
                                    text = "Press any hardware key for ${rebindingAction!!.label} (Back to cancel)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BrightGold,
                                )
                            }

                            // 2-column compact bind grid for core combat keys
                            val bindableRows = listOf(
                                GameInputAction.MOVE_LEFT to GameInputAction.MOVE_RIGHT,
                                GameInputAction.JUMP to GameInputAction.DODGE,
                                GameInputAction.BLOCK to GameInputAction.LIGHT_ATTACK,
                                GameInputAction.HEAVY_ATTACK to GameInputAction.ABILITY_1,
                                GameInputAction.ABILITY_2 to GameInputAction.ABILITY_3,
                                GameInputAction.ABILITY_4 to GameInputAction.PAUSE,
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                bindableRows.forEach { (leftAct, rightAct) ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                        KeyBindChip(
                                            action = leftAct,
                                            keyLabel = settings.inputMapping.keyLabelFor(leftAct),
                                            listening = rebindingAction == leftAct,
                                            onClick = { rebindingAction = leftAct },
                                            modifier = Modifier.weight(1f),
                                        )
                                        KeyBindChip(
                                            action = rightAct,
                                            keyLabel = settings.inputMapping.keyLabelFor(rightAct),
                                            listening = rebindingAction == rightAct,
                                            onClick = { rebindingAction = rightAct },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    DarkGlassPanel(borderColor = EmberCrimson.copy(alpha = 0.45f)) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text("FIGHTER PROFILE & ACCOUNT", style = MaterialTheme.typography.titleMedium, color = BrightGold)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedTextField(
                                    value = aliasDraft,
                                    onValueChange = { if (it.length <= 24) aliasDraft = it },
                                    label = { Text("Display Alias") },
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = MoltenGold,
                                        unfocusedBorderColor = ObsidianBorder,
                                        focusedTextColor = BoneWhite,
                                        unfocusedTextColor = BoneWhite,
                                    ),
                                    modifier = Modifier.weight(1f),
                                )
                                MamsyaSecondaryButton(
                                    text = "Save",
                                    onClick = { onAliasChange(aliasDraft) },
                                    testTag = "settings_save_alias",
                                )
                            }

                            Spacer(Modifier.height(2.dp))
                            if (currentUser != null) {
                                Text(
                                    text = "Signed in as ${currentUser.displayName ?: currentUser.email ?: "Champion"}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AshGray,
                                )
                                MamsyaSecondaryButton(
                                    text = "Sign Out",
                                    icon = Icons.Default.Logout,
                                    onClick = { signOutUser(credentialManager, scope) },
                                    modifier = Modifier.fillMaxWidth(),
                                    testTag = "settings_sign_out",
                                )
                            } else {
                                MamsyaPrimaryButton(
                                    text = if (signingIn) "Signing in..." else "Sign in with Google",
                                    icon = Icons.Default.Login,
                                    isCrimson = false,
                                    enabled = !signingIn,
                                    modifier = Modifier.fillMaxWidth(),
                                    testTag = "settings_google_sign_in",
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
                }
            }
        }
    }
}

@Composable
private fun KeyBindChip(
    action: GameInputAction,
    keyLabel: String,
    listening: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag("bind_${action.name.lowercase()}"),
        shape = RoundedCornerShape(4.dp),
        color = if (listening) MoltenGold.copy(alpha = 0.25f) else ObsidianCard,
        border = BorderStroke(if (listening) 1.5.dp else 1.dp, if (listening) BrightGold else ObsidianBorder),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = action.shortHint,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = AshGray,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (listening) "..." else keyLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = if (listening) BrightGold else BoneWhite,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun SettingSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = BoneWhite)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ObsidianVoid,
                checkedTrackColor = BrightGold,
                uncheckedThumbColor = AshGray,
                uncheckedTrackColor = ObsidianCard,
            ),
        )
    }
}
