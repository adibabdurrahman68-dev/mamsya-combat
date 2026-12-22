package com.example.game.characters

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import com.example.R

data class ArenaInfo(
    val id: String,
    val name: String,
    val subtitle: String,
    val lore: String,
    val difficultyLabel: String,
    @DrawableRes val backdropRes: Int,
    val primaryTint: Color,
    val emberColor: Color,
    val fogColor: Color,
    val floorRatioY: Float,
)

object ArenaCatalog {
    val CITADEL = ArenaInfo(
        id = "citadel",
        name = "BLOOD CITADEL",
        subtitle = "Crimson Moon Courtyard",
        lore = "A shattered gothic fortress overlooking the abyss beneath an eternal blood eclipse.",
        difficultyLabel = "STANDARD ARENA",
        backdropRes = R.drawable.img_arena_citadel,
        primaryTint = Color(0xFF8E111C),
        emberColor = Color(0xFFFF4D5A),
        fogColor = Color(0xFF2B080D),
        floorRatioY = 0.82f,
    )

    val FORGE = ArenaInfo(
        id = "forge",
        name = "MOLTEN FORGE",
        subtitle = "Bridge of the Crown",
        lore = "Suspended over rivers of volcanic gold where the ancient sovereign weapons were tempered.",
        difficultyLabel = "HIGH INTENSITY",
        backdropRes = R.drawable.img_arena_forge,
        primaryTint = Color(0xFFB84A14),
        emberColor = Color(0xFFFFB732),
        fogColor = Color(0xFF2E1205),
        floorRatioY = 0.78f,
    )

    val SANCTUM = ArenaInfo(
        id = "sanctum",
        name = "ECLIPSE SANCTUM",
        subtitle = "Ring of First Gold",
        lore = "A sacred obsidian dais carved with solar runes where champions ascend or turn to dust.",
        difficultyLabel = "GRAND FINALS",
        backdropRes = R.drawable.img_arena_sanctum,
        primaryTint = Color(0xFFD4AF37),
        emberColor = Color(0xFFF5D47A),
        fogColor = Color(0xFF1F160A),
        floorRatioY = 0.81f,
    )

    val all: List<ArenaInfo> = listOf(CITADEL, FORGE, SANCTUM)

    fun byId(id: String): ArenaInfo = all.firstOrNull { it.id == id } ?: CITADEL
}
