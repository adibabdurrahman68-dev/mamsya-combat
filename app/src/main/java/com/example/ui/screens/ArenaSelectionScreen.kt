package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.SportsMma
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.game.characters.ArenaCatalog
import com.example.ui.components.DarkGlassPanel
import com.example.ui.components.FloatingEmbersLayer
import com.example.ui.components.MamsyaPrimaryButton
import com.example.ui.components.MamsyaTopBar
import com.example.ui.theme.AshGray
import com.example.ui.theme.BoneWhite
import com.example.ui.theme.BrightGold
import com.example.ui.theme.EmberCrimson
import com.example.ui.theme.MoltenGold
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianVoid

@Composable
fun ArenaSelectionScreen(
    selectedArenaId: String,
    onSelectArena: (String) -> Unit,
    onEnterArena: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }

    val selectedArena = ArenaCatalog.byId(selectedArenaId)

    Box(modifier = Modifier.fillMaxSize().background(ObsidianVoid)) {
        Image(
            painter = painterResource(selectedArena.backdropRes),
            contentDescription = selectedArena.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            ObsidianVoid.copy(alpha = 0.78f),
                            Color.Transparent,
                            ObsidianVoid.copy(alpha = 0.92f),
                        )
                    )
                ),
        )
        FloatingEmbersLayer(emberColor = selectedArena.emberColor, secondaryColor = selectedArena.primaryTint, count = 24)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            MamsyaTopBar(
                title = "Arena Selection",
                subtitle = "Choose your battleground",
                onBack = onBack,
            )

            // Bottom Cinematic Stage Info + Thumbnail Strip
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    DarkGlassPanel(
                        borderColor = selectedArena.emberColor.copy(alpha = 0.65f),
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = selectedArena.emberColor,
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = selectedArena.difficultyLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = selectedArena.emberColor,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Text(
                                text = selectedArena.name,
                                style = MaterialTheme.typography.displaySmall,
                                color = BrightGold,
                            )
                            Text(
                                text = selectedArena.subtitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = EmberCrimson,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = selectedArena.lore,
                                style = MaterialTheme.typography.bodyMedium,
                                color = AshGray,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Spacer(Modifier.width(16.dp))

                    MamsyaPrimaryButton(
                        text = "Enter Arena",
                        icon = Icons.Default.SportsMma,
                        onClick = onEnterArena,
                        isCrimson = true,
                        modifier = Modifier.width(210.dp),
                        testTag = "enter_arena_button",
                    )
                }

                // 3 Wide Thumbnail Cards
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ArenaCatalog.all.forEach { stage ->
                        val isSelected = stage.id == selectedArenaId
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(82.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .border(
                                    width = if (isSelected) 2.5.dp else 1.dp,
                                    color = if (isSelected) BrightGold else ObsidianBorder,
                                    shape = RoundedCornerShape(5.dp),
                                )
                                .clickable { onSelectArena(stage.id) }
                                .testTag("arena_card_${stage.id}"),
                        ) {
                            Image(
                                painter = painterResource(stage.backdropRes),
                                contentDescription = stage.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                Color.Transparent,
                                                ObsidianVoid.copy(alpha = if (isSelected) 0.72f else 0.88f),
                                            )
                                        )
                                    ),
                            )
                            if (isSelected) {
                                Surface(
                                    color = MoltenGold,
                                    shape = RoundedCornerShape(2.dp),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp),
                                ) {
                                    Text(
                                        text = "SELECTED",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ObsidianVoid,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = stage.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (isSelected) BrightGold else BoneWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
