package com.example.game.engine

import androidx.compose.ui.graphics.Color
import com.example.game.characters.FighterProfile

/**
 * Level-of-Detail (LOD) graphics presets tuned so mid-range devices stay smooth
 * while High/Ultra unlock floor reflections, volumetric lighting, AO, PBR specular,
 * procedural fabric micro-textures, and richer particle density.
 */
enum class GraphicsQuality(
    val label: String,
    val shortSummary: String,
    val enableReflections: Boolean,
    val enableVolumetricRays: Boolean,
    val enableProceduralTexture: Boolean,
    val enableSpecularAndDualRim: Boolean,
    val enableCastShadow: Boolean,
    val enableJointAo: Boolean,
    val enableFacialMicroDetail: Boolean,
    val emberCount: Int,
    val particleMultiplier: Float,
    val reflectionAlpha: Float,
) {
    LOW(
        label = "LOW",
        shortSummary = "Performa maksimal • bayangan dasar & partikel ringan",
        enableReflections = false,
        enableVolumetricRays = false,
        enableProceduralTexture = false,
        enableSpecularAndDualRim = false,
        enableCastShadow = false,
        enableJointAo = false,
        enableFacialMicroDetail = false,
        emberCount = 12,
        particleMultiplier = 0.5f,
        reflectionAlpha = 0f,
    ),
    MEDIUM(
        label = "MEDIUM",
        shortSummary = "Seimbang • bayangan kontak, detail wajah & dual-rim",
        enableReflections = false,
        enableVolumetricRays = false,
        enableProceduralTexture = false,
        enableSpecularAndDualRim = true,
        enableCastShadow = true,
        enableJointAo = true,
        enableFacialMicroDetail = true,
        emberCount = 24,
        particleMultiplier = 0.85f,
        reflectionAlpha = 0f,
    ),
    HIGH(
        label = "HIGH",
        shortSummary = "Konsol • PBR, AO penuh, god-rays & refleksi lantai",
        enableReflections = true,
        enableVolumetricRays = true,
        enableProceduralTexture = true,
        enableSpecularAndDualRim = true,
        enableCastShadow = true,
        enableJointAo = true,
        enableFacialMicroDetail = true,
        emberCount = 40,
        particleMultiplier = 1.2f,
        reflectionAlpha = 0.24f,
    ),
    ULTRA(
        label = "ULTRA",
        shortSummary = "Sinematik penuh • refleksi tajam, partikel & pencahayaan dinamis",
        enableReflections = true,
        enableVolumetricRays = true,
        enableProceduralTexture = true,
        enableSpecularAndDualRim = true,
        enableCastShadow = true,
        enableJointAo = true,
        enableFacialMicroDetail = true,
        emberCount = 58,
        particleMultiplier = 1.65f,
        reflectionAlpha = 0.34f,
    ),
}

/**
 * Physically-inspired surface response used by the software 3D fighter & prop shader.
 */
data class MaterialPbr(
    val metallic: Float,
    val roughness: Float,
    val specularPower: Float,
    val specularStrength: Float,
    val subsurfaceWarmth: Float = 0f,
)

object MaterialPresets {
    val SKIN = MaterialPbr(metallic = 0.02f, roughness = 0.62f, specularPower = 18f, specularStrength = 0.20f, subsurfaceWarmth = 0.14f)
    val SUIT_SILK = MaterialPbr(metallic = 0.14f, roughness = 0.42f, specularPower = 26f, specularStrength = 0.30f)
    val COTTON_KNIT = MaterialPbr(metallic = 0.04f, roughness = 0.78f, specularPower = 10f, specularStrength = 0.10f)
    val LEATHER = MaterialPbr(metallic = 0.18f, roughness = 0.34f, specularPower = 38f, specularStrength = 0.42f)
    val METAL_GOLD = MaterialPbr(metallic = 0.88f, roughness = 0.18f, specularPower = 64f, specularStrength = 0.78f)
    val CRYSTAL_GLASS = MaterialPbr(metallic = 0.50f, roughness = 0.10f, specularPower = 80f, specularStrength = 0.88f)
    val HAIR_STRAND = MaterialPbr(metallic = 0.12f, roughness = 0.46f, specularPower = 32f, specularStrength = 0.34f)
    val WOOD_CRAFT = MaterialPbr(metallic = 0.06f, roughness = 0.60f, specularPower = 16f, specularStrength = 0.16f)
    val ENERGY_EMISSIVE = MaterialPbr(metallic = 0.0f, roughness = 0.12f, specularPower = 12f, specularStrength = 0.55f)
}

/**
 * Identity-matched special ability & attack visual motif per fighter.
 */
enum class FighterVfxMotif {
    GOLD_SOVEREIGN_SIGIL,   // Rafly: executive golden geometric crest & laser ledger lines
    CRIMSON_AURA_SURGE,     // Hasif: martial arts shock rings & fiery chi ribbons
    SYLVAN_RUNE_BLOOM,      // Hanif: arcane emerald leaf runes & floating crystal orbit
    PRISM_ECHO_GLITCH,      // Ismail: magenta-violet sonic wave rings & echo squares
    ROYAL_SAPPHIRE_ARC,     // Marcelo: aristocratic silver-blue crescent arcs & diamond glints
    CELESTIAL_AERO_STREAM,  // Faizan: crisp cyan-white wind ribbons & vertical precision beams
    STADIUM_SCARLET_FLARE,  // Rayyan: crimson-gold flare streaks & blazing match sparks
    NEBULA_ORBIT_WAVE,      // Asif: relaxed amber-teal orbiting rings & soft comet motes
}

fun FighterProfile.vfxMotif(): FighterVfxMotif = when (id) {
    "rafly" -> FighterVfxMotif.GOLD_SOVEREIGN_SIGIL
    "hasif" -> FighterVfxMotif.CRIMSON_AURA_SURGE
    "hanif" -> FighterVfxMotif.SYLVAN_RUNE_BLOOM
    "ismail" -> FighterVfxMotif.PRISM_ECHO_GLITCH
    "marcelo" -> FighterVfxMotif.ROYAL_SAPPHIRE_ARC
    "faizan" -> FighterVfxMotif.CELESTIAL_AERO_STREAM
    "rayyan" -> FighterVfxMotif.STADIUM_SCARLET_FLARE
    "asif" -> FighterVfxMotif.NEBULA_ORBIT_WAVE
    else -> FighterVfxMotif.GOLD_SOVEREIGN_SIGIL
}

fun FighterProfile.dynamicGlowColor(): Color = when {
    id == "rafly" -> Color(0xFFFFCF5C)
    id == "hasif" -> Color(0xFFFF5938)
    id == "hanif" -> Color(0xFF42F09A)
    id == "ismail" -> Color(0xFFD06BFF)
    id == "marcelo" -> Color(0xFF7CC4FF)
    id == "faizan" -> Color(0xFF6EF5E8)
    id == "rayyan" -> Color(0xFFFF384D)
    id == "asif" -> Color(0xFFFFB266)
    else -> appearance.fxPrimaryColor
}
