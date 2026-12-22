package com.example.game.characters

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color

/**
 * Modular asset slot for replacing procedural 3D placeholders with real GLB/GLTF models
 * without changing CombatEngine or UI screen code.
 */
data class ModelAssetSpec(
    val glbAssetPath: String,
    val gltfFallbackPath: String? = null,
    val scale: Float = 1.0f,
    val yOffset: Float = 0f,
    val defaultYawDegrees: Float = 28f,
    val usesProceduralPlaceholder: Boolean = true,
)

/**
 * Optional high-resolution multi-angle turnaround sheet cutouts displayed on
 * Character Selection, Room Lobby, and Victory showcases while dragging to rotate 360°.
 * Live BattleScreen gameplay always uses the articulated 3D combat rig.
 */
data class TurnaroundSheetSpec(
    @DrawableRes val frontRes: Int,
    @DrawableRes val frontThreeQuarterRes: Int,
    @DrawableRes val sideRes: Int,
    @DrawableRes val backRes: Int,
)

enum class OutfitStyle {
    CEO_SUIT,
    MARTIAL_SINGLET,
    FOREST_ADVENTURER,
    SKENA_STREETWEAR,
    OLD_MONEY,
    NEAT_CINGKRANG,
    MAN_UTD_JERSEY,
    CASUAL_RELAXED,
}

enum class HairStyle {
    SLICKED_BACK,
    SHORT_ATHLETIC,
    EXPLORER_MEDIUM,
    CURLY,
    SIDE_PART_CLASSIC,
    THIN_NEAT,
    SPORTY_FADE,
    CASUAL_MESSY,
}

enum class AccessoryProp {
    EXECUTIVE_SIGNET,   // Rafly: black CEO suit + white sorban + pen + book
    HEADBAND_TAILS,     // Hasif: white headband + silver iPhone + teal sajadah
    FANTASY_STAFF,      // Hanif: gnarled wooden Sun Wukong staff
    POUCH_BAG,          // Ismail: black crossbody pouch bag
    GOLD_WATCH,         // Marcelo: old-money watch & mist ember swirl
    CRESCENT_CHARM,     // Faizan: wooden kasti bat + orange basketball
    UNITED_CREST,       // Rayyan: yellow referee card + soccer ball
    HOODIE_CORDS,       // Asif: dark vapor pod & swirling mist cloud
}

/**
 * True 3D parametric body proportions (height, build width, shoulder breadth, limbs).
 */
data class BodyProportions(
    val heightScale: Float = 1.0f,
    val torsoWidth: Float = 1.0f,
    val torsoDepth: Float = 1.0f,
    val shoulderWidth: Float = 1.0f,
    val armThickness: Float = 1.0f,
    val legLength: Float = 1.0f,
    val legThickness: Float = 1.0f,
    val headScale: Float = 1.0f,
    val croppedAnkles: Boolean = false, // Celana cingkrang
)

data class FighterAppearance(
    val skinTone: Color,
    val hairColor: Color,
    val outfitPrimary: Color,
    val outfitSecondary: Color,
    val pantsColor: Color,
    val shoeColor: Color,
    val accentColor: Color,
    val fxPrimaryColor: Color,
    val fxSecondaryColor: Color,
    val hasGlasses: Boolean = false,
    val rimlessGlasses: Boolean = false,
    val sharpExpression: Boolean = false,
    val glassesFrameColor: Color = Color(0xFFD4AF37),
    val outfitStyle: OutfitStyle,
    val hairStyle: HairStyle,
    val accessoryProp: AccessoryProp,
    val proportions: BodyProportions = BodyProportions(),
)

/**
 * Non-graphic fantasy ability behavior types consumed by CombatEngine.
 */
enum class AbilityKind {
    ENERGY_WAVE,   // Launches glowing geometric/elemental projectile
    DASH_STRIKE,   // High-speed lunge slash with energy trail
    SHIELD_PULSE,  // Expanding defensive rune barrier + small recovery
    METEOR_SLAM,   // Sky-beam fantasy pillar strike at opponent's position
}

data class SpecialAbilityConfig(
    val index: Int, // 0..3
    val id: String,
    val name: String,
    val shortCode: String,
    val description: String,
    val kind: AbilityKind,
    val energyCost: Float,
    val cooldownSeconds: Float,
    val damage: Float,
    val range: Float,
    val fxColor: Color,
    val secondaryFxColor: Color,
    val knockback: Float = 0.28f,
)

data class FighterStats(
    val attack: Int,   // 0..100
    val speed: Int,    // 0..100
    val defense: Int,  // 0..100
    val range: Int,    // 0..100
)

/**
 * Self-contained fighter configuration. Tune stats, outfits, abilities, or swap GLB/GLTF paths
 * here without touching CombatEngine or BattleScreen.
 */
data class FighterProfile(
    val id: String,
    val name: String,
    val title: String,
    val archetype: String,
    val postureLabel: String,
    val outfitLabel: String,
    val lore: String,
    val quote: String,
    @DrawableRes val portraitRes: Int = 0,
    val turnaroundSheet: TurnaroundSheetSpec? = null,
    val modelAsset: ModelAssetSpec,
    val appearance: FighterAppearance,
    val stats: FighterStats,
    val abilities: List<SpecialAbilityConfig>,
    // Core combat tuning derived independently from engine code
    val maxHealth: Float,
    val moveSpeed: Float,
    val lightDamage: Float,
    val heavyDamage: Float,
    val lightRange: Float,
    val heavyRange: Float,
    val defenseFactor: Float,
) {
    // Convenience aliases matching existing UI theme helpers
    val accentColor: Color get() = appearance.accentColor
    val slashColor: Color get() = appearance.fxPrimaryColor
    val armorPrimary: Color get() = appearance.outfitPrimary
    val armorSecondary: Color get() = appearance.outfitSecondary
    val capeColor: Color get() = appearance.fxSecondaryColor
    val visorGlow: Color get() = appearance.fxPrimaryColor
    val scaleHeight: Float get() = appearance.proportions.heightScale
    val specialName: String get() = abilities.getOrNull(0)?.name ?: "Energy Burst"
    val ultimateName: String get() = abilities.getOrNull(3)?.name ?: "Final Ascension"
}

/**
 * Registry contract for plugging in an external GLB/GLTF renderer (e.g., Filament / SceneView)
 * in a future milestone while preserving the procedural 3D placeholder fallback.
 */
interface CharacterModelProvider {
    fun resolveAssetPath(profile: FighterProfile): String = profile.modelAsset.glbAssetPath
    fun isGlbLoaded(fighterId: String): Boolean = false
}

object DefaultPlaceholderModelProvider : CharacterModelProvider
