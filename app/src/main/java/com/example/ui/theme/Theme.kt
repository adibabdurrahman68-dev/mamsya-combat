package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorElevatedHighest = androidx.compose.ui.graphics.Color(0xFF331D22)

private val MamsyaDarkColorScheme = darkColorScheme(
    primary = MoltenGold,
    onPrimary = ObsidianVoid,
    primaryContainer = GoldTint,
    onPrimaryContainer = BrightGold,
    secondary = EmberCrimson,
    onSecondary = BoneWhite,
    secondaryContainer = CrimsonMuted,
    onSecondaryContainer = CrimsonGlow,
    tertiary = BrightGold,
    onTertiary = ObsidianVoid,
    background = ObsidianVoid,
    onBackground = BoneWhite,
    surface = ObsidianSurface,
    onSurface = BoneWhite,
    surfaceVariant = ObsidianCard,
    onSurfaceVariant = AshGray,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianCard,
    surfaceContainerHigh = ObsidianElevated,
    surfaceContainerHighest = ColorElevatedHighest,
    outline = ObsidianBorder,
    outlineVariant = ObsidianBorderBright,
    error = DangerScarlet,
    onError = ObsidianVoid,
)

private val MamsyaShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(3.dp),
    medium = RoundedCornerShape(4.dp),
    large = RoundedCornerShape(6.dp),
    extraLarge = RoundedCornerShape(10.dp),
)

@Composable
fun MamsyaCombatTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = MamsyaDarkColorScheme,
        typography = MamsyaTypography,
        shapes = MamsyaShapes,
        content = content,
    )
}
