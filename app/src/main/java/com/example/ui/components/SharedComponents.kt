package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AshGray
import com.example.ui.theme.BloodCrimson
import com.example.ui.theme.BoneWhite
import com.example.ui.theme.BrightGold
import com.example.ui.theme.EmberCrimson
import com.example.ui.theme.MoltenGold
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid
import kotlin.math.sin
import kotlin.random.Random

/**
 * Ambient rising golden/crimson embers backdrop overlay for dark cinematic fantasy feel.
 */
@Composable
fun FloatingEmbersLayer(
    emberColor: Color = BrightGold,
    secondaryColor: Color = EmberCrimson,
    modifier: Modifier = Modifier,
    count: Int = 26,
) {
    val transition = rememberInfiniteTransition(label = "embers")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "ember_progress",
    )

    val seeds = remember(count) {
        val rng = Random(1337)
        List(count) {
            Triple(
                rng.nextFloat(), // x base
                rng.nextFloat(), // y phase
                0.5f + rng.nextFloat() * 1.1f, // size/speed factor
            )
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        seeds.forEachIndexed { idx, (bx, by, factor) ->
            val yFrac = (1f - ((by + progress * factor) % 1f))
            val xFrac = (bx + sin((progress * 6.28f + idx) * factor) * 0.025f).coerceIn(0f, 1f)
            val alpha = (sin(yFrac * Math.PI.toFloat()) * 0.72f).coerceIn(0f, 0.72f)
            val color = if (idx % 3 == 0) secondaryColor else emberColor
            drawCircle(
                color = color.copy(alpha = alpha),
                radius = (2.2f + factor * 2.2f),
                center = Offset(xFrac * size.width, yFrac * size.height),
            )
        }
    }
}

@Composable
fun MamsyaTopBar(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            color = ObsidianCard.copy(alpha = 0.88f),
            shape = RoundedCornerShape(4.dp),
            border = BorderStroke(1.dp, MoltenGold.copy(alpha = 0.55f)),
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("top_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = BrightGold,
                )
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.displaySmall,
                color = BrightGold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = AshGray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (trailing != null) {
            trailing()
        }
    }
}

@Composable
fun MamsyaPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    isCrimson: Boolean = true,
    testTag: String = "primary_button",
) {
    val bgBrush = if (!enabled) {
        Brush.horizontalGradient(listOf(Color(0xFF281F21), Color(0xFF1F181A)))
    } else if (isCrimson) {
        Brush.horizontalGradient(listOf(BloodCrimson, EmberCrimson, Color(0xFF7B0E17)))
    } else {
        Brush.horizontalGradient(listOf(Color(0xFF9F7A21), MoltenGold, Color(0xFF8A6719)))
    }
    val borderColor = if (!enabled) ObsidianBorder else if (isCrimson) MoltenGold else BoneWhite.copy(alpha = 0.7f)
    val contentColor = if (!enabled) AshGray else if (isCrimson) BoneWhite else ObsidianVoid

    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(bgBrush)
            .border(1.2.dp, borderColor, RoundedCornerShape(4.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text.uppercase(),
                style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.6.sp),
                color = contentColor,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun MamsyaSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    accentBorder: Color = MoltenGold.copy(alpha = 0.5f),
    testTag: String = "secondary_button",
) {
    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(testTag),
        color = ObsidianCard.copy(alpha = if (enabled) 0.9f else 0.5f),
        shape = RoundedCornerShape(4.dp),
        border = BorderStroke(1.dp, if (enabled) accentBorder else ObsidianBorder),
        onClick = onClick,
        enabled = enabled,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) BrightGold else AshGray,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text.uppercase(),
                style = MaterialTheme.typography.labelLarge,
                color = if (enabled) BoneWhite else AshGray,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun FighterStatBar(
    label: String,
    value: Int,
    barColor: Color = MoltenGold,
    modifier: Modifier = Modifier,
    barHeight: Dp = 7.dp,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = AshGray,
            )
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = BoneWhite,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight)
                .clip(RoundedCornerShape(2.dp))
                .background(ObsidianSurface)
                .border(0.8.dp, ObsidianBorder, RoundedCornerShape(2.dp)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth((value / 100f).coerceIn(0f, 1f))
                    .height(barHeight)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(BloodCrimson, barColor),
                        )
                    ),
            )
        }
    }
}

@Composable
fun DarkGlassPanel(
    modifier: Modifier = Modifier,
    borderColor: Color = ObsidianBorder,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier,
        color = ObsidianCard.copy(alpha = 0.9f),
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, borderColor),
    ) {
        content()
    }
}
