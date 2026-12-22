package com.example.game.characters

import androidx.compose.ui.graphics.Color
import com.example.R

/**
 * Centralized 8-fighter roster configuration for MAMSYA COMBAT: ULTIMATE SHOWDOWN.
 * Visual identities, outfits, props, cropped portraits, and move names match the
 * official MAMSYA COMBAT roster artwork.
 */
object FighterRoster {

    val RAFLY = FighterProfile(
        id = "rafly",
        name = "RAFLY",
        title = "SOVEREIGN EXECUTIVE",
        archetype = "Tactical Striker",
        postureLabel = "Gagah • Tegap",
        outfitLabel = "Jas CEO • Sorban • Pena • Buku",
        lore = "A sharp-minded executive wielding a sovereign pen, ancient ledger book, and ceremonial white sorban.",
        quote = "\"Every duel is a boardroom takeover.\"",
        portraitRes = R.drawable.portrait_rafly,
        turnaroundSheet = TurnaroundSheetSpec(
            frontRes = R.drawable.rafly_turn_front,
            frontThreeQuarterRes = R.drawable.rafly_turn_front34,
            sideRes = R.drawable.rafly_turn_side,
            backRes = R.drawable.rafly_turn_back,
        ),
        modelAsset = ModelAssetSpec(
            glbAssetPath = "models/fighters/rafly.glb",
            scale = 1.05f,
            defaultYawDegrees = 32f,
        ),
        appearance = FighterAppearance(
            skinTone = Color(0xFFD6A07B),
            hairColor = Color(0xFF141317),
            outfitPrimary = Color(0xFF1B1C21), // Tailored charcoal-black executive wool suit
            outfitSecondary = Color(0xFF101014), // Matte black Windsor silk tie
            pantsColor = Color(0xFF17181D),
            shoeColor = Color(0xFF0C0B0E), // Polished black leather cap-toe oxford shoes
            accentColor = Color(0xFFE7DFD3), // Ivory patterned sorban with maroon trim
            fxPrimaryColor = Color(0xFFF5D47A),
            fxSecondaryColor = Color(0xFF8E2A2A),
            hasGlasses = true,
            rimlessGlasses = true,
            sharpExpression = true,
            glassesFrameColor = Color(0xFFC8CFD9), // Sleek brushed titanium rimless bridge & temples
            outfitStyle = OutfitStyle.CEO_SUIT,
            hairStyle = HairStyle.SLICKED_BACK,
            accessoryProp = AccessoryProp.EXECUTIVE_SIGNET,
            proportions = BodyProportions(
                heightScale = 1.06f,
                torsoWidth = 1.06f,
                shoulderWidth = 1.14f,
                legLength = 1.05f,
            ),
        ),
        stats = FighterStats(attack = 88, speed = 82, defense = 80, range = 84),
        abilities = listOf(
            SpecialAbilityConfig(
                index = 0, id = "rafly_pen_strike", name = "Pen Strike", shortCode = "A1",
                description = "Launches a razor-sharp golden ink slash across the arena.",
                kind = AbilityKind.ENERGY_WAVE, energyCost = 24f, cooldownSeconds = 2.0f,
                damage = 118f, range = 0.85f, fxColor = Color(0xFFF5D47A), secondaryFxColor = Color(0xFFC81E2E),
            ),
            SpecialAbilityConfig(
                index = 1, id = "rafly_sorban_whip", name = "Sorban Whip", shortCode = "A2",
                description = "High-speed dashing whip strike with his ceremonial white sorban.",
                kind = AbilityKind.DASH_STRIKE, energyCost = 28f, cooldownSeconds = 2.8f,
                damage = 136f, range = 0.32f, fxColor = Color(0xFFFFE6B0), secondaryFxColor = Color(0xFF9E1420),
            ),
            SpecialAbilityConfig(
                index = 2, id = "rafly_book_slam", name = "Book Slam", shortCode = "A3",
                description = "Slams the heavy ledger shut to emit a golden shockwave shield.",
                kind = AbilityKind.SHIELD_PULSE, energyCost = 26f, cooldownSeconds = 3.8f,
                damage = 92f, range = 0.25f, fxColor = Color(0xFFFFE082), secondaryFxColor = Color(0xFF4EA8FF),
            ),
            SpecialAbilityConfig(
                index = 3, id = "rafly_verdict", name = "Imperial Verdict", shortCode = "ULT",
                description = "Summons a colossal sovereign pillar of judgment upon the rival.",
                kind = AbilityKind.METEOR_SLAM, energyCost = 65f, cooldownSeconds = 6.0f,
                damage = 255f, range = 0.90f, fxColor = Color(0xFFF5D47A), secondaryFxColor = Color(0xFFFF4654),
                knockback = 0.48f,
            ),
        ),
        maxHealth = 1020f, moveSpeed = 0.64f, lightDamage = 55f, heavyDamage = 105f,
        lightRange = 0.14f, heavyRange = 0.18f, defenseFactor = 0.94f,
    )

    val HASIF = FighterProfile(
        id = "hasif",
        name = "HASIF",
        title = "IRON FIST MASTER",
        archetype = "Heavy Brawler",
        postureLabel = "Berotot Besar • Kuat",
        outfitLabel = "Singlet Putih • Ikat Kepala • iPhone • Sajadah",
        lore = "A powerhouse martial artist in white gi pants & black belt, blending discipline with iPhone & sajadah combos.",
        quote = "\"Discipline forged stronger than obsidian.\"",
        portraitRes = R.drawable.portrait_hasif,
        modelAsset = ModelAssetSpec(
            glbAssetPath = "models/fighters/hasif.glb",
            scale = 1.07f,
            defaultYawDegrees = 32f,
        ),
        appearance = FighterAppearance(
            skinTone = Color(0xFFC98E68),
            hairColor = Color(0xFF141112),
            outfitPrimary = Color(0xFFF0EFEA), // White tank top singlet
            outfitSecondary = Color(0xFFF4F3EF), // White headband
            pantsColor = Color(0xFFECEAE4), // White martial arts gi pants
            shoeColor = Color(0xFF171314),
            accentColor = Color(0xFF2B6F67), // Teal-emerald & gold sajadah accent
            fxPrimaryColor = Color(0xFFFF5938),
            fxSecondaryColor = Color(0xFF3FD9BE),
            hasGlasses = false,
            outfitStyle = OutfitStyle.MARTIAL_SINGLET,
            hairStyle = HairStyle.SHORT_ATHLETIC,
            accessoryProp = AccessoryProp.HEADBAND_TAILS,
            proportions = BodyProportions(
                heightScale = 1.06f,
                torsoWidth = 1.24f,
                torsoDepth = 1.18f,
                shoulderWidth = 1.30f,
                armThickness = 1.32f,
                legThickness = 1.18f,
            ),
        ),
        stats = FighterStats(attack = 96, speed = 64, defense = 92, range = 72),
        abilities = listOf(
            SpecialAbilityConfig(
                index = 0, id = "hasif_iphone_strike", name = "iPhone Strike", shortCode = "A1",
                description = "Explosive forward dash punch carrying gleaming silver phone impact.",
                kind = AbilityKind.DASH_STRIKE, energyCost = 24f, cooldownSeconds = 2.2f,
                damage = 130f, range = 0.32f, fxColor = Color(0xFFE0ECFF), secondaryFxColor = Color(0xFFFF5938),
                knockback = 0.40f,
            ),
            SpecialAbilityConfig(
                index = 1, id = "hasif_sajadah_smash", name = "Sajadah Smash", shortCode = "A2",
                description = "Whips out an emerald-gold energy wave from the patterned sajadah.",
                kind = AbilityKind.ENERGY_WAVE, energyCost = 28f, cooldownSeconds = 2.6f,
                damage = 142f, range = 0.80f, fxColor = Color(0xFF3FD9BE), secondaryFxColor = Color(0xFFF5D47A),
                knockback = 0.36f,
            ),
            SpecialAbilityConfig(
                index = 2, id = "hasif_power_flex", name = "Power Flex", shortCode = "A3",
                description = "Unleashes an iron-muscle shockwave barrier and light stamina boost.",
                kind = AbilityKind.SHIELD_PULSE, energyCost = 25f, cooldownSeconds = 3.8f,
                damage = 88f, range = 0.25f, fxColor = Color(0xFFF5D47A), secondaryFxColor = Color(0xFFFF5938),
            ),
            SpecialAbilityConfig(
                index = 3, id = "hasif_titan_flex", name = "Titan Flex", shortCode = "ULT",
                description = "Drops a radiant crimson-gold impact column on the target.",
                kind = AbilityKind.METEOR_SLAM, energyCost = 65f, cooldownSeconds = 6.0f,
                damage = 275f, range = 0.85f, fxColor = Color(0xFFFF4654), secondaryFxColor = Color(0xFFF5D47A),
                knockback = 0.56f,
            ),
        ),
        maxHealth = 1140f, moveSpeed = 0.55f, lightDamage = 62f, heavyDamage = 120f,
        lightRange = 0.135f, heavyRange = 0.175f, defenseFactor = 0.86f,
    )

    val HANIF = FighterProfile(
        id = "hanif",
        name = "HANIF",
        title = "WILD WUKONG SAGE",
        archetype = "Arcane Zoner",
        postureLabel = "Sawo Matang • Atletis",
        outfitLabel = "Rompi Bulu Hutan • Kacamata • Tongkat Wukong",
        lore = "A fearless jungle warrior draped in fur pelts, channeling ancient Sun Wukong power through his gnarled staff.",
        quote = "\"The wild remembers every footstep.\"",
        portraitRes = R.drawable.portrait_hanif,
        modelAsset = ModelAssetSpec(
            glbAssetPath = "models/fighters/hanif.glb",
            scale = 1.0f,
            defaultYawDegrees = 28f,
        ),
        appearance = FighterAppearance(
            skinTone = Color(0xFFA8734E), // Sawo matang
            hairColor = Color(0xFF1A1412),
            outfitPrimary = Color(0xFF6B4828), // Brown faux-fur vest
            outfitSecondary = Color(0xFF3E2918), // Rope sash & fur trim
            pantsColor = Color(0xFF3A2A1E), // Rugged loincloth / shorts
            shoeColor = Color(0xFF473020),
            accentColor = Color(0xFFD4AF37), // Gold staff rings & pendant
            fxPrimaryColor = Color(0xFFE8B94A),
            fxSecondaryColor = Color(0xFF3CE38D),
            hasGlasses = true,
            glassesFrameColor = Color(0xFF2B231D),
            outfitStyle = OutfitStyle.FOREST_ADVENTURER,
            hairStyle = HairStyle.EXPLORER_MEDIUM,
            accessoryProp = AccessoryProp.FANTASY_STAFF,
            proportions = BodyProportions(
                heightScale = 1.01f,
                torsoWidth = 1.04f,
                shoulderWidth = 1.08f,
            ),
        ),
        stats = FighterStats(attack = 82, speed = 80, defense = 74, range = 96),
        abilities = listOf(
            SpecialAbilityConfig(
                index = 0, id = "hanif_staff_strike", name = "Staff Strike", shortCode = "A1",
                description = "Sends a golden rune shockwave sweeping from his gnarled staff.",
                kind = AbilityKind.ENERGY_WAVE, energyCost = 22f, cooldownSeconds = 1.8f,
                damage = 118f, range = 0.96f, fxColor = Color(0xFFE8B94A), secondaryFxColor = Color(0xFF3CE38D),
            ),
            SpecialAbilityConfig(
                index = 1, id = "hanif_wukong_style", name = "Sun Wukong Style", shortCode = "A2",
                description = "Raises a swirling golden-emerald spirit aura deflecting hits.",
                kind = AbilityKind.SHIELD_PULSE, energyCost = 26f, cooldownSeconds = 3.8f,
                damage = 86f, range = 0.28f, fxColor = Color(0xFF3CE38D), secondaryFxColor = Color(0xFFF5D47A),
            ),
            SpecialAbilityConfig(
                index = 2, id = "hanif_jungle_leap", name = "Jungle Leap", shortCode = "A3",
                description = "Leaps forward in a fierce staff-vaulting lunge strike.",
                kind = AbilityKind.DASH_STRIKE, energyCost = 28f, cooldownSeconds = 2.6f,
                damage = 132f, range = 0.34f, fxColor = Color(0xFFFFD066), secondaryFxColor = Color(0xFF3CE38D),
            ),
            SpecialAbilityConfig(
                index = 3, id = "hanif_wukong_wrath", name = "Wukong Wrath", shortCode = "ULT",
                description = "Calls down a colossal golden jungle pillar from the skies.",
                kind = AbilityKind.METEOR_SLAM, energyCost = 65f, cooldownSeconds = 6.0f,
                damage = 250f, range = 0.96f, fxColor = Color(0xFFE8B94A), secondaryFxColor = Color(0xFF3CE38D),
                knockback = 0.46f,
            ),
        ),
        maxHealth = 980f, moveSpeed = 0.65f, lightDamage = 52f, heavyDamage = 96f,
        lightRange = 0.16f, heavyRange = 0.205f, defenseFactor = 0.98f,
    )

    val ISMAIL = FighterProfile(
        id = "ismail",
        name = "ISMAIL",
        title = "SKENA PHANTOM",
        archetype = "Speed Trickster",
        postureLabel = "Pendek • Lincah",
        outfitLabel = "Hoodie Hitam • Rambut Ikal • Pouch Bag",
        lore = "Quick-footed underground tactician in an oversized black hoodie and crossbody pouch bag.",
        quote = "\"Stay off-beat and they can't touch you.\"",
        portraitRes = R.drawable.portrait_ismail,
        modelAsset = ModelAssetSpec(
            glbAssetPath = "models/fighters/ismail.glb",
            scale = 0.91f,
            defaultYawDegrees = 34f,
        ),
        appearance = FighterAppearance(
            skinTone = Color(0xFFC58D6A),
            hairColor = Color(0xFF141114),
            outfitPrimary = Color(0xFF1B1A1F), // Black oversized hoodie
            outfitSecondary = Color(0xFF28272F), // Dark layered hem / hood
            pantsColor = Color(0xFF151519), // Wide dark pants
            shoeColor = Color(0xFFE0D8CD), // Crisp sneakers
            accentColor = Color(0xFF9EA6B8), // Silver pouch clasp & subtle accent
            fxPrimaryColor = Color(0xFF53C7FF),
            fxSecondaryColor = Color(0xFFD06BFF),
            hasGlasses = true,
            glassesFrameColor = Color(0xFF111115),
            outfitStyle = OutfitStyle.SKENA_STREETWEAR,
            hairStyle = HairStyle.CURLY,
            accessoryProp = AccessoryProp.POUCH_BAG,
            proportions = BodyProportions(
                heightScale = 0.89f,
                torsoWidth = 1.06f,
                shoulderWidth = 1.04f,
                legLength = 0.88f,
                headScale = 1.06f,
            ),
        ),
        stats = FighterStats(attack = 79, speed = 96, defense = 68, range = 76),
        abilities = listOf(
            SpecialAbilityConfig(
                index = 0, id = "ismail_pouch_attack", name = "Pouch Attack", shortCode = "A1",
                description = "Zip-fast forward swing lashing out with his black pouch bag.",
                kind = AbilityKind.DASH_STRIKE, energyCost = 24f, cooldownSeconds = 2.2f,
                damage = 122f, range = 0.34f, fxColor = Color(0xFF69D4FF), secondaryFxColor = Color(0xFFD06BFF),
            ),
            SpecialAbilityConfig(
                index = 1, id = "ismail_mole_shot", name = "Mole Shot", shortCode = "A2",
                description = "Fires a sharp electric cyan sonic shot across the stage.",
                kind = AbilityKind.ENERGY_WAVE, energyCost = 22f, cooldownSeconds = 1.6f,
                damage = 108f, range = 0.84f, fxColor = Color(0xFF53C7FF), secondaryFxColor = Color(0xFFFF4654),
            ),
            SpecialAbilityConfig(
                index = 2, id = "ismail_skena_combo", name = "Skena Combo", shortCode = "A3",
                description = "Triggers a rhythmic shockwave ring that resets distance.",
                kind = AbilityKind.SHIELD_PULSE, energyCost = 24f, cooldownSeconds = 3.5f,
                damage = 80f, range = 0.24f, fxColor = Color(0xFFD06BFF), secondaryFxColor = Color(0xFF53C7FF),
            ),
            SpecialAbilityConfig(
                index = 3, id = "ismail_encore", name = "Encore Drop", shortCode = "ULT",
                description = "Triggers an electric harmonic beam from above.",
                kind = AbilityKind.METEOR_SLAM, energyCost = 62f, cooldownSeconds = 5.6f,
                damage = 238f, range = 0.88f, fxColor = Color(0xFF53C7FF), secondaryFxColor = Color(0xFFF5D47A),
                knockback = 0.44f,
            ),
        ),
        maxHealth = 930f, moveSpeed = 0.78f, lightDamage = 48f, heavyDamage = 90f,
        lightRange = 0.13f, heavyRange = 0.16f, defenseFactor = 1.03f,
    )

    val MARCELO = FighterProfile(
        id = "marcelo",
        name = "MARCELO",
        title = "GILDED ARISTOCRAT",
        archetype = "Precision Duelist",
        postureLabel = "Pendek • Elegan",
        outfitLabel = "Kemeja Krem • Celana Khaki • Old Money",
        lore = "Refined, composed, and unhurried—blending tailored old-money style with swirling silver-gold mist strikes.",
        quote = "\"True class strikes without rushing.\"",
        portraitRes = R.drawable.portrait_marcelo,
        modelAsset = ModelAssetSpec(
            glbAssetPath = "models/fighters/marcelo.glb",
            scale = 0.92f,
            defaultYawDegrees = 26f,
        ),
        appearance = FighterAppearance(
            skinTone = Color(0xFFDAB092),
            hairColor = Color(0xFF231812),
            outfitPrimary = Color(0xFFE8DFCE), // Cream ivory button-up shirt
            outfitSecondary = Color(0xFF5B412A), // Warm leather belt & collar depth
            pantsColor = Color(0xFFB59F82), // Khaki beige pleated trousers
            shoeColor = Color(0xFF422717), // Polished brown loafers
            accentColor = Color(0xFFD4AF37), // Gold watch & buckle
            fxPrimaryColor = Color(0xFFE2E6F0), // Cool mist swirl
            fxSecondaryColor = Color(0xFFD4AF37),
            hasGlasses = false,
            outfitStyle = OutfitStyle.OLD_MONEY,
            hairStyle = HairStyle.SIDE_PART_CLASSIC,
            accessoryProp = AccessoryProp.GOLD_WATCH,
            proportions = BodyProportions(
                heightScale = 0.90f,
                torsoWidth = 0.96f,
                shoulderWidth = 0.98f,
                legLength = 0.90f,
                headScale = 1.04f,
            ),
        ),
        stats = FighterStats(attack = 84, speed = 88, defense = 78, range = 80),
        abilities = listOf(
            SpecialAbilityConfig(
                index = 0, id = "marcelo_smoke_burst", name = "Smoke Burst", shortCode = "A1",
                description = "Dispatches a swirling silver-mist wave forward across the arena.",
                kind = AbilityKind.ENERGY_WAVE, energyCost = 24f, cooldownSeconds = 1.9f,
                damage = 114f, range = 0.88f, fxColor = Color(0xFFDDE4F2), secondaryFxColor = Color(0xFFD4AF37),
            ),
            SpecialAbilityConfig(
                index = 1, id = "marcelo_tobacco_dust", name = "Tobacco Dust", shortCode = "A2",
                description = "Expands a dense haze shield around Marcelo to deflect counters.",
                kind = AbilityKind.SHIELD_PULSE, energyCost = 24f, cooldownSeconds = 3.6f,
                damage = 82f, range = 0.25f, fxColor = Color(0xFFE8D0A9), secondaryFxColor = Color(0xFFFFFFFF),
            ),
            SpecialAbilityConfig(
                index = 2, id = "marcelo_chill_step", name = "Chill Step", shortCode = "A3",
                description = "Effortless gliding step piercing straight through enemy guard.",
                kind = AbilityKind.DASH_STRIKE, energyCost = 26f, cooldownSeconds = 2.4f,
                damage = 128f, range = 0.34f, fxColor = Color(0xFFFFEAB0), secondaryFxColor = Color(0xFF9AC8FF),
            ),
            SpecialAbilityConfig(
                index = 3, id = "marcelo_mirage", name = "Velvet Mirage", shortCode = "ULT",
                description = "Drops a regal gilded prism beam shrouded in silver mist.",
                kind = AbilityKind.METEOR_SLAM, energyCost = 64f, cooldownSeconds = 5.8f,
                damage = 248f, range = 0.90f, fxColor = Color(0xFFF7E09E), secondaryFxColor = Color(0xFFC8D6EA),
                knockback = 0.46f,
            ),
        ),
        maxHealth = 970f, moveSpeed = 0.72f, lightDamage = 52f, heavyDamage = 100f,
        lightRange = 0.145f, heavyRange = 0.175f, defenseFactor = 0.95f,
    )

    val FAIZAN = FighterProfile(
        id = "faizan",
        name = "FAIZAN",
        title = "ACE ALL-STAR",
        archetype = "Long-Range Disciplinarian",
        postureLabel = "Tinggi • Ramping",
        outfitLabel = "Kemeja Putih • Celana Cingkrang • Basket • Kasti",
        lore = "Tall and composed in a crisp white shirt and cropped trousers, pairing a wooden kasti bat with jump-shot power.",
        quote = "\"Clarity outlasts chaos.\"",
        portraitRes = R.drawable.portrait_faizan,
        modelAsset = ModelAssetSpec(
            glbAssetPath = "models/fighters/faizan.glb",
            scale = 1.09f,
            defaultYawDegrees = 29f,
        ),
        appearance = FighterAppearance(
            skinTone = Color(0xFFCFA07A),
            hairColor = Color(0xFF1D1715),
            outfitPrimary = Color(0xFFF1EFEA), // Crisp white button-up shirt
            outfitSecondary = Color(0xFF23252C), // Belt & subtle collar depth
            pantsColor = Color(0xFF1B1C20), // Black cropped trousers (celana cingkrang)
            shoeColor = Color(0xFF1B1816),
            accentColor = Color(0xFFD9722C), // Basketball orange & warm bat tone
            fxPrimaryColor = Color(0xFFFFA954),
            fxSecondaryColor = Color(0xFFE6F0FF),
            hasGlasses = false,
            outfitStyle = OutfitStyle.NEAT_CINGKRANG,
            hairStyle = HairStyle.THIN_NEAT,
            accessoryProp = AccessoryProp.CRESCENT_CHARM,
            proportions = BodyProportions(
                heightScale = 1.11f,
                torsoWidth = 0.92f,
                torsoDepth = 0.94f,
                shoulderWidth = 0.98f,
                armThickness = 0.92f,
                legLength = 1.14f,
                legThickness = 0.90f,
                headScale = 0.96f,
                croppedAnkles = true,
            ),
        ),
        stats = FighterStats(attack = 85, speed = 84, defense = 76, range = 92),
        abilities = listOf(
            SpecialAbilityConfig(
                index = 0, id = "faizan_kasti_strike", name = "Kasti Strike", shortCode = "A1",
                description = "High-reach forward swing driving with his wooden kasti bat.",
                kind = AbilityKind.DASH_STRIKE, energyCost = 26f, cooldownSeconds = 2.4f,
                damage = 132f, range = 0.36f, fxColor = Color(0xFFF5D47A), secondaryFxColor = Color(0xFFFF9248),
            ),
            SpecialAbilityConfig(
                index = 1, id = "faizan_jump_shot", name = "Jump Shot", shortCode = "A2",
                description = "Launches a blazing orange-gold basketball arc down the lane.",
                kind = AbilityKind.ENERGY_WAVE, energyCost = 24f, cooldownSeconds = 1.9f,
                damage = 118f, range = 0.92f, fxColor = Color(0xFFFF9248), secondaryFxColor = Color(0xFFE6F0FF),
            ),
            SpecialAbilityConfig(
                index = 2, id = "faizan_basketball_slam", name = "Basketball Slam", shortCode = "A3",
                description = "Dunks a booming shockwave ring onto the floor around him.",
                kind = AbilityKind.SHIELD_PULSE, energyCost = 28f, cooldownSeconds = 3.8f,
                damage = 92f, range = 0.26f, fxColor = Color(0xFFFFA954), secondaryFxColor = Color(0xFF8AB8FF),
            ),
            SpecialAbilityConfig(
                index = 3, id = "faizan_slam_dunk", name = "Grand Slam Dunk", shortCode = "ULT",
                description = "Calls down a meteoric orange-silver all-star pillar of impact.",
                kind = AbilityKind.METEOR_SLAM, energyCost = 64f, cooldownSeconds = 5.8f,
                damage = 256f, range = 0.92f, fxColor = Color(0xFFFF9248), secondaryFxColor = Color(0xFFD4AF37),
                knockback = 0.48f,
            ),
        ),
        maxHealth = 1000f, moveSpeed = 0.68f, lightDamage = 53f, heavyDamage = 102f,
        lightRange = 0.165f, heavyRange = 0.20f, defenseFactor = 0.96f,
    )

    val RAYYAN = FighterProfile(
        id = "rayyan",
        name = "RAYYAN",
        title = "RED DEVIL STRIKER",
        archetype = "Power Vanguard",
        postureLabel = "Besar • Kokoh",
        outfitLabel = "Jersey MU Snapdragon • Kartu Kuning • Bola",
        lore = "A towering Red Devil powerhouse brandishing a yellow referee card and cannon-shot football power.",
        quote = "\"Glory hits hardest at full throttle.\"",
        portraitRes = R.drawable.portrait_rayyan,
        modelAsset = ModelAssetSpec(
            glbAssetPath = "models/fighters/rayyan.glb",
            scale = 1.07f,
            defaultYawDegrees = 31f,
        ),
        appearance = FighterAppearance(
            skinTone = Color(0xFF7B5035), // Kulit sedikit gelap
            hairColor = Color(0xFF120F0E),
            outfitPrimary = Color(0xFFC8102E), // Red MU Snapdragon jersey
            outfitSecondary = Color(0xFF141214), // Black shoulder accents
            pantsColor = Color(0xFF16171B), // Black baggy track pants
            shoeColor = Color(0xFFCC172B), // Red boots
            accentColor = Color(0xFFFBE122), // Gold crest & yellow referee card
            fxPrimaryColor = Color(0xFFFF3646),
            fxSecondaryColor = Color(0xFFFBE122),
            hasGlasses = false,
            outfitStyle = OutfitStyle.MAN_UTD_JERSEY,
            hairStyle = HairStyle.SPORTY_FADE,
            accessoryProp = AccessoryProp.UNITED_CREST,
            proportions = BodyProportions(
                heightScale = 1.06f,
                torsoWidth = 1.26f,
                torsoDepth = 1.20f,
                shoulderWidth = 1.24f,
                armThickness = 1.22f,
                legThickness = 1.22f,
            ),
        ),
        stats = FighterStats(attack = 93, speed = 72, defense = 88, range = 82),
        abilities = listOf(
            SpecialAbilityConfig(
                index = 0, id = "rayyan_football_kick", name = "Football Kick", shortCode = "A1",
                description = "Volleys a blazing scarlet football comet across the pitch.",
                kind = AbilityKind.ENERGY_WAVE, energyCost = 24f, cooldownSeconds = 2.0f,
                damage = 126f, range = 0.88f, fxColor = Color(0xFFFF3646), secondaryFxColor = Color(0xFFFBE122),
            ),
            SpecialAbilityConfig(
                index = 1, id = "rayyan_united_tackle", name = "United Tackle", shortCode = "A2",
                description = "Unstoppable full-body tackle surge draped in crimson sparks.",
                kind = AbilityKind.DASH_STRIKE, energyCost = 30f, cooldownSeconds = 2.6f,
                damage = 144f, range = 0.34f, fxColor = Color(0xFFFF4654), secondaryFxColor = Color(0xFFFBE122),
                knockback = 0.44f,
            ),
            SpecialAbilityConfig(
                index = 2, id = "rayyan_referee_card", name = "Referee Card", shortCode = "A3",
                description = "Flashes the yellow card to unleash a booming warning pulse.",
                kind = AbilityKind.SHIELD_PULSE, energyCost = 25f, cooldownSeconds = 3.8f,
                damage = 88f, range = 0.25f, fxColor = Color(0xFFFBE122), secondaryFxColor = Color(0xFFFF3646),
            ),
            SpecialAbilityConfig(
                index = 3, id = "rayyan_final_whistle", name = "Final Whistle", shortCode = "ULT",
                description = "Ignites a roaring scarlet-gold stadium pillar from orbit.",
                kind = AbilityKind.METEOR_SLAM, energyCost = 65f, cooldownSeconds = 6.0f,
                damage = 272f, range = 0.90f, fxColor = Color(0xFFFF3646), secondaryFxColor = Color(0xFFFBE122),
                knockback = 0.54f,
            ),
        ),
        maxHealth = 1120f, moveSpeed = 0.59f, lightDamage = 60f, heavyDamage = 116f,
        lightRange = 0.145f, heavyRange = 0.185f, defenseFactor = 0.88f,
    )

    val ASIF = FighterProfile(
        id = "asif",
        name = "ASIF",
        title = "CHILL MYSTIC",
        archetype = "Balanced All-Rounder",
        postureLabel = "Pendek • Santai",
        outfitLabel = "Kaos Oversize • Jeans Biru • Kacamata • Mist Pod",
        lore = "Laid-back in an oversized dark tee and baggy denim until provoked—unleashing volt clouds and static shock.",
        quote = "\"Relax... I already saw that move.\"",
        portraitRes = R.drawable.portrait_asif,
        modelAsset = ModelAssetSpec(
            glbAssetPath = "models/fighters/asif.glb",
            scale = 0.90f,
            defaultYawDegrees = 32f,
        ),
        appearance = FighterAppearance(
            skinTone = Color(0xFFCFA07E),
            hairColor = Color(0xFF1A1617),
            outfitPrimary = Color(0xFF232635), // Dark navy/charcoal graphic oversized tee
            outfitSecondary = Color(0xFFCDD4E0), // White front graphic print
            pantsColor = Color(0xFF5C7596), // Light blue baggy denim jeans
            shoeColor = Color(0xFFE4E0D8),
            accentColor = Color(0xFF9EE8FF), // Vapor/volt mist accent
            fxPrimaryColor = Color(0xFFBCEEFF),
            fxSecondaryColor = Color(0xFFD47BFF),
            hasGlasses = true,
            glassesFrameColor = Color(0xFF1B1B20),
            outfitStyle = OutfitStyle.CASUAL_RELAXED,
            hairStyle = HairStyle.CASUAL_MESSY,
            accessoryProp = AccessoryProp.HOODIE_CORDS,
            proportions = BodyProportions(
                heightScale = 0.89f,
                torsoWidth = 1.07f,
                shoulderWidth = 1.05f,
                legLength = 0.88f,
                headScale = 1.06f,
            ),
        ),
        stats = FighterStats(attack = 82, speed = 84, defense = 82, range = 82),
        abilities = listOf(
            SpecialAbilityConfig(
                index = 0, id = "asif_vape_cloud", name = "Vape Cloud", shortCode = "A1",
                description = "Releases a drifting glowing mist cloud across the arena.",
                kind = AbilityKind.ENERGY_WAVE, energyCost = 22f, cooldownSeconds = 1.8f,
                damage = 110f, range = 0.86f, fxColor = Color(0xFFD7F3FF), secondaryFxColor = Color(0xFFD47BFF),
            ),
            SpecialAbilityConfig(
                index = 1, id = "asif_chill_vibe", name = "Chill Vibe", shortCode = "A2",
                description = "Expands a serene protective aura ring that cushions strikes.",
                kind = AbilityKind.SHIELD_PULSE, energyCost = 22f, cooldownSeconds = 3.6f,
                damage = 76f, range = 0.25f, fxColor = Color(0xFF9EE8FF), secondaryFxColor = Color(0xFFD47BFF),
            ),
            SpecialAbilityConfig(
                index = 2, id = "asif_short_circuit", name = "Short Circuit", shortCode = "A3",
                description = "Zips ahead with a crackling blue-violet electric dash strike.",
                kind = AbilityKind.DASH_STRIKE, energyCost = 26f, cooldownSeconds = 2.4f,
                damage = 128f, range = 0.32f, fxColor = Color(0xFF7CE2FF), secondaryFxColor = Color(0xFFF5D47A),
            ),
            SpecialAbilityConfig(
                index = 3, id = "asif_astral_surge", name = "Astral Surge", shortCode = "ULT",
                description = "Calls a radiant starlight mist column down onto the arena.",
                kind = AbilityKind.METEOR_SLAM, energyCost = 62f, cooldownSeconds = 5.8f,
                damage = 246f, range = 0.90f, fxColor = Color(0xFFD47BFF), secondaryFxColor = Color(0xFF9EE8FF),
                knockback = 0.46f,
            ),
        ),
        maxHealth = 1010f, moveSpeed = 0.68f, lightDamage = 51f, heavyDamage = 98f,
        lightRange = 0.14f, heavyRange = 0.175f, defenseFactor = 0.94f,
    )

    val all: List<FighterProfile> = listOf(
        RAFLY, HASIF, HANIF, ISMAIL, MARCELO, FAIZAN, RAYYAN, ASIF
    )

    fun byId(id: String): FighterProfile = all.firstOrNull { it.id == id } ?: RAFLY
}
