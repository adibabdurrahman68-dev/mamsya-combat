package com.example.game.engine

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.example.game.characters.AccessoryProp
import com.example.game.characters.FighterProfile
import com.example.game.characters.OutfitStyle
import com.example.game.characters.TurnaroundSheetSpec
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Renders an organic, sculpted, anatomically-proportioned articulated 3D fighter using
 * true 3D joint rotation, depth-sorted tapered capsules, sculpted cubic torso & garment
 * hulls, realistic oval head & layered hair, spherical shaded props, and smooth gradients
 * with zero blocky Minecraft edges.
 */
fun DrawScope.drawFighter3DModel(
    fighter: FighterState,
    stageFloorY: Float,
    unitHeight: Float,
    groundWidth: Float,
    overrideYawDegrees: Float? = null,
    camera: Camera3DState? = null,
    quality: GraphicsQuality = GraphicsQuality.HIGH,
    dynamicLightColor: Color = Color.Transparent,
    dynamicLightStrength: Float = 0f,
    renderFloorReflection: Boolean = false,
) {
    val profile = fighter.profile
    val app = profile.appearance
    val prop = app.proportions

    val screenBase = if (camera != null) {
        StageProjection3D.projectPoint(
            stageX = fighter.x,
            stageY = 0f,
            depthZ = 0f,
            camera = camera,
            width = groundWidth,
            baseFloorY = stageFloorY,
            unitHeight = unitHeight,
        )
    } else {
        Offset(fighter.x * groundWidth, stageFloorY)
    }
    val zoomScale = camera?.zoom ?: 1.0f
    val cx = screenBase.x
    val groundY = screenBase.y
    val jumpOffset = fighter.y * unitHeight * 1.15f * zoomScale
    val feetY = groundY - jumpOffset
    val scalePx = unitHeight * 0.55f * prop.heightScale * zoomScale

    // 1. Soft directional cast shadow & grounded contact ambient occlusion
    val shadowScale = (1f - fighter.y * 1.05f).coerceIn(0.30f, 1f)
    if (quality.enableCastShadow) {
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(Color.Black.copy(alpha = 0.42f * shadowScale), Color.Transparent),
                center = Offset(cx - scalePx * 0.24f, groundY + scalePx * 0.04f),
                radius = scalePx * 0.88f * shadowScale,
            ),
            topLeft = Offset(cx - scalePx * 0.98f * shadowScale, groundY - scalePx * 0.05f),
            size = Size(scalePx * 1.48f * shadowScale, scalePx * 0.20f),
        )
    }
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(
                Color.Black.copy(alpha = (if (quality.enableJointAo) 0.82f else 0.62f) * shadowScale),
                Color.Black.copy(alpha = 0.28f * shadowScale),
                Color.Transparent,
            ),
            center = Offset(cx, groundY + 2f),
            radius = scalePx * 0.52f * shadowScale,
        ),
        topLeft = Offset(cx - scalePx * 0.48f * shadowScale, groundY - scalePx * 0.07f),
        size = Size(scalePx * 0.96f * shadowScale, scalePx * 0.18f),
    )

    // 2. Subtle atmospheric floor reflection silhouette on HIGH/ULTRA
    val glowColor = profile.dynamicGlowColor()
    if (renderFloorReflection && quality.enableReflections && fighter.y < 0.7f) {
        val reflAlpha = (quality.reflectionAlpha * (1f - fighter.y * 1.1f) * 0.55f).coerceIn(0f, 0.22f)
        if (reflAlpha > 0.02f) {
            drawOval(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        app.outfitPrimary.mix(glowColor, 0.22f).copy(alpha = reflAlpha),
                        Color.Transparent,
                    ),
                    startY = groundY,
                    endY = groundY + scalePx * 0.82f,
                ),
                topLeft = Offset(cx - scalePx * 0.34f, groundY),
                size = Size(scalePx * 0.68f, scalePx * 0.82f),
            )
        }
    }

    // 3. Reactive energy / special / ultimate floor aura
    val hasAura = fighter.energy >= 92f || fighter.action == FighterAction.ULTIMATE ||
        fighter.action == FighterAction.SPECIAL || fighter.action == FighterAction.VICTORY || fighter.isInvulnerable
    if (hasAura) {
        val pulse = 0.86f + 0.14f * sin(fighter.animTime * 8.5f)
        val auraColor = if (fighter.isInvulnerable) Color(0xFF8CD2FF) else glowColor
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(auraColor.copy(alpha = 0.30f * pulse), Color.Transparent),
                center = Offset(cx, groundY + 2f),
                radius = scalePx * 0.82f * pulse,
            ),
            topLeft = Offset(cx - scalePx * 0.82f * pulse, groundY - scalePx * 0.15f),
            size = Size(scalePx * 1.64f * pulse, scalePx * 0.32f),
        )
        drawOval(
            color = auraColor.copy(alpha = 0.58f * pulse),
            topLeft = Offset(cx - scalePx * 0.56f * pulse, groundY - scalePx * 0.09f),
            size = Size(scalePx * 1.12f * pulse, scalePx * 0.20f),
            style = Stroke(width = if (quality.enableSpecularAndDualRim) 3.2f else 2.0f),
        )
    }

    // 4. Skeletal Animation Pose (two-segment legs & arms with realistic knees/elbows!)
    val t = fighter.animTime
    val breathe = sin(t * 3.3f) * 0.018f
    val actionProgress = if (fighter.actionDuration > 0f) {
        (1f - (fighter.actionTimer / fighter.actionDuration)).coerceIn(0f, 1f)
    } else 0f
    val walkWave = if (fighter.action == FighterAction.WALK_FORWARD || fighter.action == FighterAction.WALK_BACK) {
        sin(t * 10.6f)
    } else 0f

    val yawBase = overrideYawDegrees ?: if (fighter.facing >= 0) 32f else -32f
    val rootYaw = when (fighter.action) {
        FighterAction.IDLE -> yawBase + sin(t * 1.7f) * 2.5f
        FighterAction.LIGHT_ATTACK -> yawBase + fighter.facing * (sin(actionProgress * PI.toFloat()) * 22f)
        FighterAction.HEAVY_ATTACK -> yawBase + fighter.facing * (sin(actionProgress * PI.toFloat()) * 36f)
        FighterAction.SPECIAL -> yawBase + fighter.facing * (sin(actionProgress * PI.toFloat()) * 24f)
        FighterAction.DODGE -> yawBase + fighter.dodgeDirection * (actionProgress * 82f)
        FighterAction.ULTIMATE -> yawBase + fighter.facing * (sin(actionProgress * PI.toFloat()) * 32f)
        else -> yawBase
    }

    val rootTilt = when (fighter.action) {
        FighterAction.IDLE -> sin(t * 1.6f) * 1.0f
        FighterAction.WALK_FORWARD -> -6.5f * fighter.facing
        FighterAction.WALK_BACK -> 4.8f * fighter.facing
        FighterAction.DODGE -> -24f * fighter.dodgeDirection
        FighterAction.HITSTUN -> 20f * fighter.facing
        FighterAction.KNOCKDOWN -> 72f * fighter.facing
        FighterAction.HEAVY_ATTACK -> -9f * fighter.facing * sin(actionProgress * PI.toFloat())
        else -> 0f
    }

    val crouchDrop = when (fighter.action) {
        FighterAction.DODGE -> -0.15f
        FighterAction.KNOCKDOWN -> -0.14f
        FighterAction.BLOCK -> -0.04f
        else -> 0f
    }

    val rig = RigTransform(
        yawRoot = rootYaw,
        tiltRoot = rootTilt,
        bobOffset = Vec3(0f, breathe + crouchDrop, 0f),
        cx = cx,
        feetY = feetY,
        scalePx = scalePx,
    )

    val legUpperSwingL = when (fighter.action) {
        FighterAction.WALK_FORWARD, FighterAction.WALK_BACK -> walkWave * 28f
        FighterAction.JUMP -> -34f
        FighterAction.DODGE -> -38f
        FighterAction.HITSTUN -> 14f
        else -> -6f
    }
    val legUpperSwingR = when (fighter.action) {
        FighterAction.WALK_FORWARD, FighterAction.WALK_BACK -> -walkWave * 28f
        FighterAction.JUMP -> 24f
        FighterAction.DODGE -> 30f
        FighterAction.HITSTUN -> -10f
        else -> 7f
    }
    val kneeBendL = when (fighter.action) {
        FighterAction.WALK_FORWARD, FighterAction.WALK_BACK -> max(0f, -walkWave) * 34f + 8f
        FighterAction.JUMP -> 48f
        FighterAction.DODGE -> 34f
        else -> 6f
    }
    val kneeBendR = when (fighter.action) {
        FighterAction.WALK_FORWARD, FighterAction.WALK_BACK -> max(0f, walkWave) * 34f + 8f
        FighterAction.JUMP -> 42f
        FighterAction.DODGE -> 26f
        else -> 6f
    }

    // Heroic idle arm pitches showcasing each fighter's signature props naturally
    // Note: arm idx=0 (-X) is viewer's LEFT (fighter's RIGHT hand when facing viewer);
    // arm idx=1 (+X) is viewer's RIGHT (fighter's LEFT hand when facing viewer).
    val defaultRightShoulder = when (app.accessoryProp) {
        AccessoryProp.UNITED_CREST -> -48f // Rayyan holding yellow card raised
        AccessoryProp.EXECUTIVE_SIGNET -> -8f // Rafly relaxed left arm beside sorban
        AccessoryProp.HEADBAND_TAILS -> -32f // Hasif holding silver iPhone up
        AccessoryProp.GOLD_WATCH, AccessoryProp.HOODIE_CORDS -> -36f // Marcelo/Asif raised hand
        else -> -10f
    }
    val defaultLeftShoulder = when (app.accessoryProp) {
        AccessoryProp.EXECUTIVE_SIGNET -> -16f // Rafly holding thick black hardcover book at right hip
        AccessoryProp.HEADBAND_TAILS -> -20f // Hasif sajadah draped
        AccessoryProp.CRESCENT_CHARM, AccessoryProp.UNITED_CREST -> -14f // Faizan basketball / Rayyan ball
        else -> -6f
    }

    val armPitchR = when (fighter.action) {
        FighterAction.IDLE -> defaultRightShoulder + sin(t * 3.3f) * 3.5f
        FighterAction.WALK_FORWARD, FighterAction.WALK_BACK -> -walkWave * 24f
        FighterAction.JUMP -> -64f
        FighterAction.DODGE -> -42f
        FighterAction.BLOCK -> -74f
        FighterAction.LIGHT_ATTACK -> -96f + sin(actionProgress * PI.toFloat()) * 24f
        FighterAction.HEAVY_ATTACK -> -138f + actionProgress * 116f
        FighterAction.SPECIAL -> -90f + sin(actionProgress * PI.toFloat()) * 16f
        FighterAction.ULTIMATE -> -148f + actionProgress * 38f
        FighterAction.VICTORY -> -136f + sin(t * 4.2f) * 6f
        FighterAction.HITSTUN -> 38f
        else -> 0f
    }
    val armPitchL = when (fighter.action) {
        FighterAction.IDLE -> defaultLeftShoulder - sin(t * 3.3f) * 3.5f
        FighterAction.WALK_FORWARD, FighterAction.WALK_BACK -> walkWave * 24f
        FighterAction.JUMP -> -58f
        FighterAction.DODGE -> -34f
        FighterAction.BLOCK -> -78f
        FighterAction.LIGHT_ATTACK -> -32f
        FighterAction.HEAVY_ATTACK -> 22f
        FighterAction.SPECIAL -> -82f
        FighterAction.ULTIMATE -> -142f
        FighterAction.VICTORY -> -28f
        FighterAction.HITSTUN -> 34f
        else -> 0f
    }

    val elbowBendR = when (fighter.action) {
        FighterAction.IDLE -> when (app.accessoryProp) {
            AccessoryProp.UNITED_CREST, AccessoryProp.EXECUTIVE_SIGNET, AccessoryProp.HEADBAND_TAILS -> 64f
            AccessoryProp.GOLD_WATCH, AccessoryProp.HOODIE_CORDS -> 86f
            else -> 28f
        }
        FighterAction.BLOCK -> 72f
        FighterAction.LIGHT_ATTACK -> 16f
        FighterAction.HEAVY_ATTACK -> 18f
        FighterAction.VICTORY -> 24f
        else -> 32f
    }
    val elbowBendL = when (fighter.action) {
        FighterAction.IDLE -> when (app.accessoryProp) {
            AccessoryProp.EXECUTIVE_SIGNET -> 24f // Rafly book resting naturally at hip
            AccessoryProp.HEADBAND_TAILS -> 56f
            AccessoryProp.CRESCENT_CHARM, AccessoryProp.UNITED_CREST -> 44f
            else -> 26f
        }
        FighterAction.BLOCK -> 76f
        else -> 28f
    }

    val sway = sin(t * 5.2f) * 5.0f

    // 5. Dynamic Lighting & Hit Flash Colors
    val flash = fighter.hitFlashTimer > 0f
    val dynTint = if (dynamicLightStrength > 0.01f) dynamicLightColor else Color.Transparent
    val dynMix = (dynamicLightStrength * 0.30f).coerceIn(0f, 0.38f)

    fun tint(c: Color): Color = when {
        flash -> c.mix(Color(0xFFFFEFE6), 0.72f)
        dynMix > 0.01f -> c.mix(dynTint, dynMix)
        else -> c
    }

    val skin = tint(app.skinTone)
    val hair = tint(app.hairColor)
    val outfitMain = tint(app.outfitPrimary)
    val outfitSub = tint(app.outfitSecondary)
    val pants = tint(app.pantsColor)
    val shoes = tint(app.shoeColor)
    val accent = tint(app.accentColor)
    val rim = glowColor

    // --- 6. Anatomical Human Proportions (Feet = 0, Head Top ~ 1.94) ---
    val thighLen = 0.42f * prop.legLength
    val shinLen = 0.40f * prop.legLength
    val hipY = thighLen + shinLen + 0.04f
    val torsoLen = 0.56f
    val shoulderY = hipY + torsoLen
    val torsoW = 0.24f * prop.torsoWidth
    val shoulderHalfX = 0.25f * prop.shoulderWidth
    val hipHalfX = 0.125f * prop.torsoWidth
    val upperArmLen = 0.30f
    val forearmLen = 0.28f
    val armBaseR = 0.056f * prop.armThickness
    val legBaseR = 0.072f * prop.legThickness
    val headR = 0.165f * prop.headScale
    val neckTopY = shoulderY + 0.10f
    val headCenterLocal = Vec3(0f, neckTopY + headR * 0.92f, 0.01f)

    val facingScreenX = if (rig.toWorld(Vec3(0f, 0f, 1f)).x >= rig.toWorld(Vec3(0f, 0f, 0f)).x) 1f else -1f
    val scene = OrganicScene()

    val isBaggyPants = app.outfitStyle == OutfitStyle.CASUAL_RELAXED ||
        app.outfitStyle == OutfitStyle.MAN_UTD_JERSEY ||
        app.outfitStyle == OutfitStyle.MARTIAL_SINGLET ||
        app.outfitStyle == OutfitStyle.SKENA_STREETWEAR ||
        app.outfitStyle == OutfitStyle.OLD_MONEY
    val pantWidthMult = if (isBaggyPants) 1.24f else 1.04f

    // --- LEGS (Hip -> Knee -> Ankle -> Sculpted Shoe) ---
    val legsData = listOf(
        Triple(-hipHalfX, legUpperSwingL, kneeBendL),
        Triple(hipHalfX, legUpperSwingR, kneeBendR),
    )
    legsData.forEachIndexed { idx, (hx, thighPitch, kneeBend) ->
        val hipLocal = Vec3(hx, hipY, 0f)
        val kneeDir = rotateX3(Vec3(0f, -thighLen, 0f), thighPitch)
        val kneeLocal = hipLocal + kneeDir
        val shinDir = rotateX3(Vec3(0f, -shinLen, 0f), thighPitch + kneeBend)
        val ankleLocal = kneeLocal + shinDir

        val hipW = rig.toWorld(hipLocal)
        val kneeW = rig.toWorld(kneeLocal)
        val ankleW = rig.toWorld(ankleLocal)

        val pHip = rig.projectWorld(hipW)
        val pKnee = rig.projectWorld(kneeW)
        val pAnkle = rig.projectWorld(ankleW)

        val rThigh = legBaseR * rig.perspScale(hipW.z) * pantWidthMult
        val rKnee = legBaseR * 0.78f * rig.perspScale(kneeW.z) * pantWidthMult
        val rAnkle = legBaseR * 0.62f * rig.perspScale(ankleW.z) * (if (isBaggyPants) 1.16f else 0.94f)

        val depthLeg = (hipW.z + kneeW.z + ankleW.z) / 3f

        scene.add(depthLeg - 0.01f) {
            if (app.outfitStyle == OutfitStyle.FOREST_ADVENTURER) {
                // Hanif: muscular bare tanned legs below brown rugged shorts
                drawOrganicCapsule(
                    pA = pHip, pB = pKnee, rA = rThigh * 1.05f, rB = rKnee * 0.92f,
                    baseColor = skin, rimColor = rim, isSkin = true, muscleBulge = 0.14f, sheenAlpha = 0.24f,
                )
                drawOrganicCapsule(
                    pA = pHip, pB = Offset((pHip.x + pKnee.x) * 0.5f, (pHip.y + pKnee.y) * 0.55f),
                    rA = rThigh * 1.24f, rB = rThigh * 1.18f,
                    baseColor = pants, rimColor = rim, drawCrease = true, sheenAlpha = 0.08f,
                )
                drawOrganicCapsule(
                    pA = pKnee, pB = pAnkle, rA = rKnee * 0.92f, rB = rAnkle * 0.78f,
                    baseColor = skin, rimColor = rim, isSkin = true, muscleBulge = 0.18f, sheenAlpha = 0.22f,
                )
                drawSculptedShoe(
                    ankle = pAnkle, radius = rAnkle * 0.95f, facingScreenX = facingScreenX,
                    shoeColor = shoes, soleColor = Color(0xFF2B1D14),
                )
            } else {
                // Thigh
                drawOrganicCapsule(
                    pA = pHip, pB = pKnee, rA = rThigh, rB = rKnee,
                    baseColor = pants, rimColor = rim, muscleBulge = 0.08f,
                    drawCrease = true, sheenAlpha = if (app.outfitStyle == OutfitStyle.CEO_SUIT) 0.20f else 0.12f,
                )
                // Shin (cropped ankle sock for Faizan!)
                if (prop.croppedAnkles) {
                    val cuffPt = Offset(pKnee.x + (pAnkle.x - pKnee.x) * 0.68f, pKnee.y + (pAnkle.y - pKnee.y) * 0.68f)
                    drawOrganicCapsule(
                        pA = cuffPt, pB = pAnkle, rA = rAnkle * 0.76f, rB = rAnkle * 0.72f,
                        baseColor = Color(0xFFF0EEE8), rimColor = rim, sheenAlpha = 0.08f,
                    )
                    drawOrganicCapsule(
                        pA = pKnee, pB = cuffPt, rA = rKnee, rB = rAnkle * 0.96f,
                        baseColor = pants, rimColor = rim, drawCrease = true, sheenAlpha = 0.14f,
                    )
                } else {
                    drawOrganicCapsule(
                        pA = pKnee, pB = pAnkle, rA = rKnee, rB = rAnkle,
                        baseColor = pants, rimColor = rim, drawCrease = true,
                        sheenAlpha = if (app.outfitStyle == OutfitStyle.CEO_SUIT) 0.18f else 0.10f,
                    )
                }
                // Sculpted sneaker / loafer / boot
                val sole = when (app.outfitStyle) {
                    OutfitStyle.CEO_SUIT, OutfitStyle.OLD_MONEY, OutfitStyle.NEAT_CINGKRANG -> Color(0xFF1F1918)
                    else -> Color(0xFFEEEAE2)
                }
                drawSculptedShoe(
                    ankle = pAnkle,
                    radius = (rAnkle * 0.92f).coerceAtLeast(6f),
                    facingScreenX = facingScreenX,
                    shoeColor = shoes,
                    soleColor = sole,
                    accentColor = if (app.outfitStyle == OutfitStyle.MAN_UTD_JERSEY) Color(0xFFFBE122) else Color.Transparent,
                )
            }
        }
    }

    // --- TORSO, NECK & TAILORED OUTFIT LAYERS ---
    val hipCenterW = rig.toWorld(Vec3(0f, hipY, 0f))
    val shCenterW = rig.toWorld(Vec3(0f, shoulderY, 0f))
    val pHipCenter = rig.projectWorld(hipCenterW)
    val pShCenter = rig.projectWorld(shCenterW)
    val torsoScale = rig.perspScale((hipCenterW.z + shCenterW.z) * 0.5f)
    val shHalfW = shoulderHalfX * torsoScale * 0.96f
    val chestHalfW = torsoW * torsoScale * 0.98f
    val waistHalfW = torsoW * torsoScale * 0.78f * (if (app.outfitStyle == OutfitStyle.SKENA_STREETWEAR || app.outfitStyle == OutfitStyle.CASUAL_RELAXED) 1.24f else 1.0f)
    val hipHalfW = torsoW * torsoScale * 0.86f * (if (app.outfitStyle == OutfitStyle.SKENA_STREETWEAR || app.outfitStyle == OutfitStyle.CASUAL_RELAXED) 1.20f else 1.0f)
    val torsoZ = (hipCenterW.z + shCenterW.z) * 0.5f + 0.02f

    // Sculpted neck capsule connecting torso to oval head
    val neckBaseLocal = Vec3(0f, shoulderY - 0.04f, 0f)
    val neckTopLocal = Vec3(0f, neckTopY + 0.04f, 0f)
    val pNeckBase = rig.projectLocal(neckBaseLocal)
    val pNeckTop = rig.projectLocal(neckTopLocal)
    scene.add(torsoZ - 0.005f) {
        drawOrganicCapsule(
            pA = pNeckBase, pB = pNeckTop,
            rA = 0.068f * torsoScale, rB = 0.056f * torsoScale,
            baseColor = skin, rimColor = rim, isSkin = true, sheenAlpha = 0.14f,
        )
    }

    // Back hoodie volume behind neck (Ismail)
    if (app.outfitStyle == OutfitStyle.SKENA_STREETWEAR) {
        scene.add(torsoZ - 0.06f) {
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(outfitMain.brighten(0.18f), outfitMain, outfitMain.darken(0.55f)),
                    center = Offset(pShCenter.x, pShCenter.y - shHalfW * 0.18f),
                    radius = shHalfW * 0.62f,
                ),
                topLeft = Offset(pShCenter.x - shHalfW * 0.52f, pShCenter.y - shHalfW * 0.42f),
                size = Size(shHalfW * 1.04f, shHalfW * 0.62f),
            )
        }
    }

    // Rafly: Rear hanging half of the patterned ivory sorban draped over LEFT shoulder (+X)
    if (app.outfitStyle == OutfitStyle.CEO_SUIT) {
        val torsoHBack = (pHipCenter.y - pShCenter.y).coerceAtLeast(10f)
        val backSorbanX = pShCenter.x + chestHalfW * 0.48f
        scene.add(torsoZ - 0.055f) {
            drawPatternedSorbanPanel(
                anchorX = backSorbanX,
                topY = pShCenter.y - torsoHBack * 0.03f,
                panelW = chestHalfW * 0.44f,
                panelH = torsoHBack * 1.24f,
                sway = sway * 0.85f,
                isBackSide = true,
            )
        }
    }

    // Main sculpted torso hull + fighter-specific tailored overlays
    scene.add(torsoZ) {
        val isBareTorso = app.outfitStyle == OutfitStyle.FOREST_ADVENTURER
        drawSculptedTorsoHull(
            shoulderCenter = pShCenter,
            hipCenter = pHipCenter,
            shoulderHalfW = shHalfW,
            chestHalfW = chestHalfW,
            waistHalfW = waistHalfW,
            hipHalfW = hipHalfW,
            baseColor = if (isBareTorso) skin else outfitMain,
            rimColor = rim,
            isSkin = isBareTorso,
            facingSign = facingScreenX,
            drawFabricFolds = !isBareTorso,
        )

        val chestMid = Offset((pShCenter.x + pHipCenter.x) * 0.5f, pShCenter.y + (pHipCenter.y - pShCenter.y) * 0.36f)
        val torsoH = (pHipCenter.y - pShCenter.y).coerceAtLeast(10f)

        when (app.outfitStyle) {
            OutfitStyle.CEO_SUIT -> {
                // Crisp white spread-collar shirt + slim matte black tie + tailored jacket lapels
                val vShirt = Path().apply {
                    moveTo(pShCenter.x - chestHalfW * 0.30f, pShCenter.y)
                    lineTo(pShCenter.x + chestHalfW * 0.30f, pShCenter.y)
                    lineTo(pShCenter.x, pShCenter.y + torsoH * 0.56f)
                    close()
                }
                drawPath(vShirt, Color(0xFFF3EFE8))
                // Structured shirt collar wings
                for (side in listOf(-1f, 1f)) {
                    drawLine(
                        Color(0xFFD9D3C9),
                        Offset(pShCenter.x, pShCenter.y + torsoH * 0.08f),
                        Offset(pShCenter.x + side * chestHalfW * 0.28f, pShCenter.y + torsoH * 0.02f),
                        strokeWidth = 1.6f,
                    )
                }
                // Slim matte black silk tie
                val tie = Path().apply {
                    moveTo(pShCenter.x - chestHalfW * 0.075f, pShCenter.y + torsoH * 0.04f)
                    lineTo(pShCenter.x + chestHalfW * 0.075f, pShCenter.y + torsoH * 0.04f)
                    lineTo(pShCenter.x + chestHalfW * 0.095f, pShCenter.y + torsoH * 0.50f)
                    lineTo(pShCenter.x, pShCenter.y + torsoH * 0.57f)
                    lineTo(pShCenter.x - chestHalfW * 0.095f, pShCenter.y + torsoH * 0.50f)
                    close()
                }
                drawPath(tie, Color(0xFF121216))
                // Curved tailored charcoal wool lapels
                for (side in listOf(-1f, 1f)) {
                    val lapel = Path().apply {
                        moveTo(pShCenter.x + side * chestHalfW * 0.26f, pShCenter.y - 2f)
                        quadraticTo(
                            pShCenter.x + side * chestHalfW * 0.40f, pShCenter.y + torsoH * 0.26f,
                            pShCenter.x + side * chestHalfW * 0.05f, pShCenter.y + torsoH * 0.58f,
                        )
                    }
                    drawPath(lapel, Color(0xFF2D2F36), style = Stroke(width = (chestHalfW * 0.13f).coerceAtLeast(3f), cap = StrokeCap.Round))
                }
                // Two subtle tailored jacket buttons
                for (bY in listOf(0.60f, 0.78f)) {
                    drawCircle(Color(0xFF101014), (chestHalfW * 0.045f).coerceAtLeast(2.2f), Offset(pShCenter.x, pShCenter.y + torsoH * bY))
                    drawCircle(Color(0xFF454852), (chestHalfW * 0.02f).coerceAtLeast(1.0f), Offset(pShCenter.x - 0.6f, pShCenter.y + torsoH * bY - 0.6f))
                }
                // Structured waist pocket flaps on both sides
                for (side in listOf(-1f, 1f)) {
                    drawRoundRect(
                        color = Color(0xFF15161B),
                        topLeft = Offset(pShCenter.x + side * chestHalfW * 0.36f - chestHalfW * 0.18f, pShCenter.y + torsoH * 0.74f),
                        size = Size(chestHalfW * 0.36f, (torsoH * 0.048f).coerceAtLeast(3f)),
                        cornerRadius = CornerRadius(2f, 2f),
                    )
                }
                // Crisp white silk pocket square tucked behind the gold fountain pen clip
                val psX = pShCenter.x + chestHalfW * 0.26f
                val psY = pShCenter.y + torsoH * 0.29f
                val pocketSq = Path().apply {
                    moveTo(psX - chestHalfW * 0.12f, psY)
                    lineTo(psX - chestHalfW * 0.03f, psY - torsoH * 0.06f)
                    lineTo(psX + chestHalfW * 0.12f, psY - torsoH * 0.02f)
                    lineTo(psX + chestHalfW * 0.14f, psY + torsoH * 0.02f)
                    close()
                }
                drawPath(pocketSq, Color(0xFFF3EFE8).copy(alpha = 0.92f))
                // Tiny vertical gold fountain pen clip tucked neatly into left breast pocket
                val penX = pShCenter.x + chestHalfW * 0.28f
                val penTopY = pShCenter.y + torsoH * 0.26f
                drawLine(
                    color = Color(0xFFD9AE5F),
                    start = Offset(penX, penTopY),
                    end = Offset(penX, penTopY + torsoH * 0.12f),
                    strokeWidth = (chestHalfW * 0.036f).coerceAtLeast(1.8f),
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = Color(0xFFF7DC94),
                    start = Offset(penX - 2.5f, penTopY + torsoH * 0.02f),
                    end = Offset(penX + 2.5f, penTopY + torsoH * 0.02f),
                    strokeWidth = 1.6f,
                )
                // Patterned ivory sorban draped over LEFT shoulder (+X side, matching turnaround sheet!)
                drawPatternedSorbanPanel(
                    anchorX = pShCenter.x + chestHalfW * 0.52f,
                    topY = pShCenter.y - torsoH * 0.04f,
                    panelW = chestHalfW * 0.44f,
                    panelH = torsoH * 1.18f,
                    sway = sway * 0.75f,
                    isBackSide = false,
                )
            }

            OutfitStyle.MARTIAL_SINGLET -> {
                // Exposed muscular upper chest & collarbone + sculpted pectoral contours under white tank
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(skin.mix(Color(0xFFFFE2C8), 0.28f), skin, skin.darken(0.32f)),
                        center = Offset(pShCenter.x, pShCenter.y + torsoH * 0.08f),
                        radius = chestHalfW * 0.62f,
                    ),
                    topLeft = Offset(pShCenter.x - chestHalfW * 0.44f, pShCenter.y - torsoH * 0.06f),
                    size = Size(chestHalfW * 0.88f, torsoH * 0.34f),
                )
                drawAthleticChestContours(chestMid, chestHalfW * 0.92f, torsoH * 0.32f, skin, isClothedSinglet = true)
                // Black martial arts belt + knot + fluttering curved tails
                drawRoundRect(
                    color = Color(0xFF141114),
                    topLeft = Offset(pHipCenter.x - hipHalfW * 1.04f, pHipCenter.y - torsoH * 0.11f),
                    size = Size(hipHalfW * 2.08f, torsoH * 0.13f),
                    cornerRadius = CornerRadius(6f, 6f),
                )
                drawCircle(Color(0xFF201A1D), torsoH * 0.075f, Offset(pHipCenter.x, pHipCenter.y - torsoH * 0.05f))
                for (side in listOf(-1f, 1f)) {
                    val tail = Path().apply {
                        moveTo(pHipCenter.x, pHipCenter.y - torsoH * 0.02f)
                        quadraticTo(
                            pHipCenter.x + side * hipHalfW * 0.28f + sway * 0.8f,
                            pHipCenter.y + torsoH * 0.24f,
                            pHipCenter.x + side * hipHalfW * 0.44f + sway * 1.1f,
                            pHipCenter.y + torsoH * 0.44f,
                        )
                    }
                    drawPath(tail, Color(0xFF171316), style = Stroke(width = (torsoH * 0.075f).coerceAtLeast(3f), cap = StrokeCap.Round))
                }
            }

            OutfitStyle.FOREST_ADVENTURER -> {
                // Hanif: Defined bare chest/abs + textured open brown faux-fur pelt vest + necklace + rope belt
                drawAthleticChestContours(chestMid, chestHalfW * 0.94f, torsoH * 0.34f, skin, isClothedSinglet = false)
                // Fur vest left & right draped panels
                for (side in listOf(-1f, 1f)) {
                    val vest = Path().apply {
                        moveTo(pShCenter.x + side * shHalfW * 0.32f, pShCenter.y - torsoH * 0.04f)
                        lineTo(pShCenter.x + side * shHalfW * 1.06f, pShCenter.y + torsoH * 0.05f)
                        quadraticTo(
                            pShCenter.x + side * chestHalfW * 1.02f, pShCenter.y + torsoH * 0.56f,
                            pHipCenter.x + side * hipHalfW * 0.90f, pHipCenter.y + torsoH * 0.04f,
                        )
                        lineTo(pHipCenter.x + side * hipHalfW * 0.42f, pHipCenter.y + torsoH * 0.04f)
                        quadraticTo(
                            pShCenter.x + side * chestHalfW * 0.44f, pShCenter.y + torsoH * 0.44f,
                            pShCenter.x + side * shHalfW * 0.32f, pShCenter.y - torsoH * 0.04f,
                        )
                        close()
                    }
                    drawPath(
                        path = vest,
                        brush = Brush.verticalGradient(listOf(Color(0xFF8C6239), Color(0xFF5C3C20), Color(0xFF3A2413))),
                    )
                    // Soft organic fur tuft rim along vest edge
                    drawPath(vest, Color(0xFF9C7245).copy(alpha = 0.55f), style = Stroke(width = 2.8f, cap = StrokeCap.Round))
                }
                // Cord necklace + carved gold/bone pendant
                val cord = Path().apply {
                    moveTo(pShCenter.x - shHalfW * 0.24f, pShCenter.y)
                    quadraticTo(pShCenter.x, pShCenter.y + torsoH * 0.30f, pShCenter.x + shHalfW * 0.24f, pShCenter.y)
                }
                drawPath(cord, Color(0xFF281C14), style = Stroke(width = 2.0f))
                drawCircle(Color(0xFFD4AF37), (chestHalfW * 0.08f).coerceAtLeast(3f), Offset(pShCenter.x, pShCenter.y + torsoH * 0.22f))
                // Rugged rope sash belt
                drawRoundRect(
                    color = Color(0xFF47301C),
                    topLeft = Offset(pHipCenter.x - hipHalfW * 1.06f, pHipCenter.y - torsoH * 0.12f),
                    size = Size(hipHalfW * 2.12f, torsoH * 0.16f),
                    cornerRadius = CornerRadius(8f, 8f),
                )
            }

            OutfitStyle.SKENA_STREETWEAR -> {
                // Ismail: Oversized black hoodie + crossbody diagonal strap + black leather pouch bag
                drawLine(
                    color = Color(0xFF0E0D11),
                    start = Offset(pShCenter.x - shHalfW * 0.58f, pShCenter.y + torsoH * 0.02f),
                    end = Offset(pHipCenter.x + hipHalfW * 0.55f, pHipCenter.y - torsoH * 0.18f),
                    strokeWidth = (chestHalfW * 0.11f).coerceAtLeast(3.5f),
                    cap = StrokeCap.Round,
                )
                val bagRect = Rect(
                    left = pHipCenter.x + hipHalfW * 0.04f,
                    top = pHipCenter.y - torsoH * 0.38f,
                    right = pHipCenter.x + hipHalfW * 0.88f,
                    bottom = pHipCenter.y + torsoH * 0.06f,
                )
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(Color(0xFF2E2C34), Color(0xFF161519))),
                    topLeft = bagRect.topLeft,
                    size = bagRect.size,
                    cornerRadius = CornerRadius(8f, 8f),
                )
                drawRoundRect(
                    color = Color(0xFF6B7080).copy(alpha = 0.5f),
                    topLeft = bagRect.topLeft,
                    size = bagRect.size,
                    cornerRadius = CornerRadius(8f, 8f),
                    style = Stroke(1.2f),
                )
                // Metallic pouch clasp
                drawRoundRect(
                    color = Color(0xFFCFD4DE),
                    topLeft = Offset(bagRect.center.x - 5f, bagRect.center.y - 3f),
                    size = Size(10f, 6f),
                    cornerRadius = CornerRadius(2f, 2f),
                )
            }

            OutfitStyle.OLD_MONEY -> {
                // Marcelo: Crisp tucked ivory button-up collar + brown leather belt + gold buckle
                val collarL = Path().apply {
                    moveTo(pShCenter.x - chestHalfW * 0.28f, pShCenter.y - 2f)
                    lineTo(pShCenter.x, pShCenter.y + torsoH * 0.18f)
                    lineTo(pShCenter.x + chestHalfW * 0.28f, pShCenter.y - 2f)
                }
                drawPath(collarL, outfitMain.darken(0.28f), style = Stroke(width = 2.4f, cap = StrokeCap.Round))
                // Button placket
                drawLine(
                    color = outfitMain.darken(0.20f),
                    start = Offset(pShCenter.x, pShCenter.y + torsoH * 0.16f),
                    end = Offset(pHipCenter.x, pHipCenter.y - torsoH * 0.08f),
                    strokeWidth = 1.6f,
                )
                // Tailored brown leather belt + brass buckle
                drawRoundRect(
                    color = Color(0xFF3F2818),
                    topLeft = Offset(pHipCenter.x - hipHalfW * 1.04f, pHipCenter.y - torsoH * 0.10f),
                    size = Size(hipHalfW * 2.08f, torsoH * 0.12f),
                    cornerRadius = CornerRadius(5f, 5f),
                )
                drawRoundRect(
                    color = Color(0xFFD4AF37),
                    topLeft = Offset(pHipCenter.x - chestHalfW * 0.11f, pHipCenter.y - torsoH * 0.11f),
                    size = Size(chestHalfW * 0.22f, torsoH * 0.14f),
                    cornerRadius = CornerRadius(3f, 3f),
                )
            }

            OutfitStyle.NEAT_CINGKRANG -> {
                // Faizan: Crisp white dress shirt collar + button placket + slim black belt
                drawLine(
                    color = Color(0xFFD3CEC4),
                    start = Offset(pShCenter.x, pShCenter.y + torsoH * 0.14f),
                    end = Offset(pHipCenter.x, pHipCenter.y - torsoH * 0.08f),
                    strokeWidth = 1.8f,
                )
                for (k in listOf(0.24f, 0.42f, 0.60f, 0.78f)) {
                    drawCircle(Color(0xFFC0BAB0), 2.2f, Offset(pShCenter.x, pShCenter.y + torsoH * k))
                }
                drawRoundRect(
                    color = Color(0xFF19191D),
                    topLeft = Offset(pHipCenter.x - hipHalfW * 1.02f, pHipCenter.y - torsoH * 0.10f),
                    size = Size(hipHalfW * 2.04f, torsoH * 0.12f),
                    cornerRadius = CornerRadius(4f, 4f),
                )
                drawRoundRect(
                    color = Color(0xFFBDC2CC),
                    topLeft = Offset(pHipCenter.x - 6f, pHipCenter.y - torsoH * 0.10f),
                    size = Size(12f, torsoH * 0.12f),
                    cornerRadius = CornerRadius(2f, 2f),
                )
            }

            OutfitStyle.MAN_UTD_JERSEY -> {
                // Rayyan: Iconic Red MU Snapdragon jersey + gold shield crest + white chest bar + collar
                drawArc(
                    color = Color(0xFFF6F2EC),
                    startAngle = 20f, sweepAngle = 140f, useCenter = false,
                    topLeft = Offset(pShCenter.x - chestHalfW * 0.28f, pShCenter.y - torsoH * 0.06f),
                    size = Size(chestHalfW * 0.56f, torsoH * 0.18f),
                    style = Stroke(width = 3.0f, cap = StrokeCap.Round),
                )
                // Gold shield crest
                drawCircle(Color(0xFFFBE122), (chestHalfW * 0.12f).coerceAtLeast(4f), Offset(pShCenter.x + chestHalfW * 0.36f, pShCenter.y + torsoH * 0.24f))
                drawCircle(Color(0xFFC8102E), (chestHalfW * 0.07f).coerceAtLeast(2.5f), Offset(pShCenter.x + chestHalfW * 0.36f, pShCenter.y + torsoH * 0.24f))
                // White Snapdragon emblem & sponsor bar
                drawCircle(Color.White.copy(alpha = 0.92f), (chestHalfW * 0.09f).coerceAtLeast(3f), Offset(pShCenter.x, pShCenter.y + torsoH * 0.42f))
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.92f),
                    topLeft = Offset(pShCenter.x - chestHalfW * 0.52f, pShCenter.y + torsoH * 0.53f),
                    size = Size(chestHalfW * 1.04f, (torsoH * 0.075f).coerceAtLeast(4f)),
                    cornerRadius = CornerRadius(3f, 3f),
                )
            }

            OutfitStyle.CASUAL_RELAXED -> {
                // Asif: Oversized dark graphic tee with stylized crisp white chest art
                val gTop = pShCenter.y + torsoH * 0.22f
                val gRect = Rect(
                    pShCenter.x - chestHalfW * 0.56f, gTop,
                    pShCenter.x + chestHalfW * 0.56f, gTop + torsoH * 0.42f,
                )
                drawRoundRect(
                    color = Color(0xFFD6DCE8).copy(alpha = 0.85f),
                    topLeft = gRect.topLeft,
                    size = gRect.size,
                    cornerRadius = CornerRadius(6f, 6f),
                    style = Stroke(width = 2.4f),
                )
                for (k in 0..3) {
                    val xx = gRect.left + gRect.width * (0.18f + k * 0.21f)
                    drawLine(
                        Color(0xFFE0E6F0).copy(alpha = 0.82f),
                        Offset(xx, gRect.top + 4f),
                        Offset(xx - 4f, gRect.bottom - 4f),
                        strokeWidth = 3.2f,
                        cap = StrokeCap.Round,
                    )
                }
            }
        }
    }

    // --- HEAD & SCULPTED REALISTIC FACE ---
    val headW = rig.toWorld(headCenterLocal)
    val pHead = rig.projectWorld(headW)
    val scaledHeadR = headR * rig.perspScale(headW.z)
    scene.add(headW.z + 0.02f) {
        drawRealisticHeadAndHair(
            center = pHead,
            headR = scaledHeadR,
            yawDeg = rootYaw,
            app = app,
            skin = skin,
            hair = hair,
            rimColor = rim,
            action = fighter.action,
            hasHeadband = app.accessoryProp == AccessoryProp.HEADBAND_TAILS,
            hasStubble = profile.id == "hanif" || profile.id == "rayyan",
            sway = sway,
            enableMicroDetail = quality.enableFacialMicroDetail,
            enableSpecular = quality.enableSpecularAndDualRim,
        )
    }

    // --- ARMS (Shoulder -> Elbow -> Wrist -> Hand -> Signature Props) ---
    val isShortSleeve = app.outfitStyle == OutfitStyle.MAN_UTD_JERSEY || app.outfitStyle == OutfitStyle.CASUAL_RELAXED
    val isSleeveless = app.outfitStyle == OutfitStyle.MARTIAL_SINGLET || app.outfitStyle == OutfitStyle.FOREST_ADVENTURER

    val armsData = listOf(
        Triple(-shoulderHalfX, armPitchL, elbowBendL), // 0 = left arm
        Triple(shoulderHalfX, armPitchR, elbowBendR),  // 1 = right arm
    )
    armsData.forEachIndexed { idx, (sx, shPitch, elbowBend) ->
        val shLocal = Vec3(sx, shoulderY - 0.03f, 0f)
        val upperVec = rotateX3(Vec3(0f, -upperArmLen, 0f), shPitch)
        val elbowLocal = shLocal + upperVec
        val foreVec = rotateX3(Vec3(0f, -forearmLen, 0f), shPitch - elbowBend)
        val wristLocal = elbowLocal + foreVec

        val shW = rig.toWorld(shLocal)
        val elW = rig.toWorld(elbowLocal)
        val wrW = rig.toWorld(wristLocal)

        val pSh = rig.projectWorld(shW)
        val pEl = rig.projectWorld(elW)
        val pWr = rig.projectWorld(wrW)

        val rSh = armBaseR * rig.perspScale(shW.z) * (if (isSleeveless) 1.15f else 1.08f)
        val rEl = armBaseR * 0.86f * rig.perspScale(elW.z)
        val rWr = armBaseR * 0.66f * rig.perspScale(wrW.z)

        val armZ = (shW.z + elW.z + wrW.z) / 3f + (if (idx == 1) 0.06f else 0.01f)

        scene.add(armZ) {
            val upperColor = if (isSleeveless) skin else outfitMain
            val upperIsSkin = isSleeveless
            val foreColor = if (isSleeveless || isShortSleeve) skin else outfitMain
            val foreIsSkin = isSleeveless || isShortSleeve

            // Upper arm (rounded deltoid & bicep)
            drawOrganicCapsule(
                pA = pSh, pB = pEl, rA = rSh, rB = rEl,
                baseColor = upperColor, rimColor = rim, isSkin = upperIsSkin,
                muscleBulge = if (isSleeveless) 0.16f else 0.06f,
                drawCrease = !upperIsSkin, sheenAlpha = if (upperIsSkin) 0.24f else 0.16f,
            )
            // Forearm (tapered wrist)
            drawOrganicCapsule(
                pA = pEl, pB = pWr, rA = rEl * 0.96f, rB = rWr,
                baseColor = foreColor, rimColor = rim, isSkin = foreIsSkin,
                muscleBulge = if (foreIsSkin) 0.14f else 0.04f,
                drawCrease = !foreIsSkin, sheenAlpha = if (foreIsSkin) 0.22f else 0.14f,
            )
            // Crisp white shirt cuff + gold French cufflink + 3 tailored sleeve buttons on Rafly's CEO suit
            if (app.outfitStyle == OutfitStyle.CEO_SUIT) {
                val cuffBase = Offset(pEl.x + (pWr.x - pEl.x) * 0.90f, pEl.y + (pWr.y - pEl.y) * 0.90f)
                drawOrganicCapsule(
                    pA = cuffBase, pB = pWr,
                    rA = rWr * 1.06f, rB = rWr * 0.98f,
                    baseColor = Color(0xFFF3EFE8), rimColor = rim, sheenAlpha = 0.16f,
                )
                // Gold executive cufflink on white French cuff
                drawCircle(
                    Color(0xFFD9AE5F),
                    (rWr * 0.24f).coerceAtLeast(1.8f),
                    Offset(cuffBase.x + (pWr.x - cuffBase.x) * 0.45f, cuffBase.y + (pWr.y - cuffBase.y) * 0.45f),
                )
                for (btn in listOf(0.70f, 0.77f, 0.84f)) {
                    val bx = pEl.x + (pWr.x - pEl.x) * btn
                    val by = pEl.y + (pWr.y - pEl.y) * btn
                    drawCircle(Color(0xFF0E0E12), (rWr * 0.18f).coerceAtLeast(1.4f), Offset(bx, by))
                }
            }
            // Marcelo gold wristwatch
            if (idx == 0 && app.accessoryProp == AccessoryProp.GOLD_WATCH) {
                drawCircle(Color(0xFFD4AF37), rWr * 1.15f, pWr)
            }
            // Sculpted hand/fist
            drawSculptedHand(pWr, rWr * 1.05f, skin, rim)

            // --- Realistic Signature Props Matching Attached Artwork ---
            when (app.accessoryProp) {
                AccessoryProp.EXECUTIVE_SIGNET -> {
                    if (idx == 0) {
                        // Rafly's thick black hardcover leather-bound book with cream/gold pages in RIGHT hand (-X)!
                        val bw = rWr * 2.2f
                        val bh = rWr * 4.4f
                        val bx = pWr.x - bw * 0.62f
                        val by = pWr.y - bh * 0.56f
                        drawRoundRect(
                            brush = Brush.linearGradient(listOf(Color(0xFF28282E), Color(0xFF121216))),
                            topLeft = Offset(bx, by),
                            size = Size(bw, bh),
                            cornerRadius = CornerRadius(4f, 4f),
                        )
                        // Exposed warm cream/gold page block along front spine edge
                        drawRoundRect(
                            color = Color(0xFFE5D2AE),
                            topLeft = Offset(bx + bw * 0.72f, by + bh * 0.06f),
                            size = Size(bw * 0.28f, bh * 0.88f),
                            cornerRadius = CornerRadius(2f, 2f),
                        )
                        drawLine(Color(0xFFB59A6C), Offset(bx + bw * 0.86f, by + bh * 0.08f), Offset(bx + bw * 0.86f, by + bh * 0.92f), strokeWidth = 1.0f)
                    } else if (fighter.action == FighterAction.LIGHT_ATTACK ||
                        fighter.action == FighterAction.HEAVY_ATTACK ||
                        fighter.action == FighterAction.SPECIAL ||
                        fighter.action == FighterAction.ULTIMATE
                    ) {
                        // During strikes, Rafly draws his sleek black-and-gold sovereign pen!
                        drawLine(
                            Color(0xFF19191D),
                            Offset(pWr.x - 4f, pWr.y + 8f),
                            Offset(pWr.x + facingScreenX * 26f, pWr.y - 34f),
                            strokeWidth = (rWr * 0.50f).coerceAtLeast(3.4f),
                            cap = StrokeCap.Round,
                        )
                        drawCircle(Color(0xFFF5D47A), 3.6f, Offset(pWr.x + facingScreenX * 26f, pWr.y - 34f))
                    }
                }
                AccessoryProp.HEADBAND_TAILS -> {
                    if (idx == 1) {
                        // Hasif's gleaming silver triple-camera iPhone
                        val pw = rWr * 2.2f
                        val ph = rWr * 4.1f
                        drawRoundRect(
                            brush = Brush.linearGradient(listOf(Color(0xFFF0F4FA), Color(0xFFC3CBD8))),
                            topLeft = Offset(pWr.x - pw * 0.5f, pWr.y - ph * 0.72f),
                            size = Size(pw, ph),
                            cornerRadius = CornerRadius(5f, 5f),
                        )
                        // Subtle camera bump
                        drawRoundRect(
                            color = Color(0xFF8E96A4),
                            topLeft = Offset(pWr.x - pw * 0.42f, pWr.y - ph * 0.66f),
                            size = Size(pw * 0.44f, pw * 0.44f),
                            cornerRadius = CornerRadius(3f, 3f),
                        )
                    } else {
                        // Hasif's teal-emerald & gold patterned sajadah draped over left forearm
                        val sw = rWr * 3.8f
                        val sh = rWr * 6.4f
                        val mat = Path().apply {
                            moveTo(pWr.x - sw * 0.4f, pWr.y - sh * 0.08f)
                            lineTo(pWr.x + sw * 0.55f, pWr.y - sh * 0.05f)
                            quadraticTo(pWr.x + sw * 0.62f + sway, pWr.y + sh * 0.55f, pWr.x + sw * 0.42f + sway, pWr.y + sh * 0.90f)
                            lineTo(pWr.x - sw * 0.46f + sway, pWr.y + sh * 0.86f)
                            close()
                        }
                        drawPath(mat, Brush.verticalGradient(listOf(Color(0xFF2B6F67), Color(0xFF1A4742), Color(0xFF102D2A))))
                        drawPath(mat, Color(0xFFD4AF37).copy(alpha = 0.78f), style = Stroke(2.2f))
                    }
                }
                AccessoryProp.FANTASY_STAFF -> {
                    if (idx == 1) {
                        // Hanif's tall gnarled curved wooden Sun Wukong staff
                        val bot = Offset(pWr.x - facingScreenX * 26f, pWr.y + scalePx * 0.72f)
                        val top = Offset(pWr.x + facingScreenX * 18f, pWr.y - scalePx * 0.98f)
                        val staffPath = Path().apply {
                            moveTo(bot.x, bot.y)
                            cubicTo(
                                pWr.x - facingScreenX * 10f, pWr.y + scalePx * 0.25f,
                                pWr.x + facingScreenX * 24f, pWr.y - scalePx * 0.45f,
                                top.x, top.y,
                            )
                        }
                        drawPath(staffPath, Color(0xFF6B4423), style = Stroke(width = (rWr * 0.92f).coerceAtLeast(5.5f), cap = StrokeCap.Round))
                        drawPath(staffPath, Color(0xFFA07244).copy(alpha = 0.55f), style = Stroke(width = (rWr * 0.28f).coerceAtLeast(2.0f), cap = StrokeCap.Round))
                        // Glowing Wukong gold ferrule band + emerald aura spark
                        drawCircle(Color(0xFFD4AF37), rWr * 0.85f, top)
                        drawCircle(Color(0xFF3CE38D).copy(alpha = 0.55f), rWr * 1.45f, top)
                    }
                }
                AccessoryProp.CRESCENT_CHARM -> {
                    if (idx == 1) {
                        // Faizan's tapered wooden kasti / baseball bat
                        val handle = Offset(pWr.x, pWr.y - rWr * 0.6f)
                        val barrel = Offset(pWr.x + facingScreenX * 22f, pWr.y + scalePx * 0.78f)
                        drawOrganicCapsule(
                            pA = handle, pB = barrel,
                            rA = (rWr * 0.40f).coerceAtLeast(2.5f),
                            rB = (rWr * 0.92f).coerceAtLeast(5.5f),
                            baseColor = Color(0xFFC5965C), rimColor = Color(0xFFF5D47A),
                            sheenAlpha = 0.26f,
                        )
                    } else {
                        // Faizan's realistic shaded spherical orange basketball
                        drawShadedBall(Offset(pWr.x - facingScreenX * rWr * 0.6f, pWr.y + rWr * 0.2f), rWr * 2.45f, isBasketball = true)
                    }
                }
                AccessoryProp.UNITED_CREST -> {
                    if (idx == 1) {
                        // Rayyan's crisp glowing yellow referee card raised in right hand
                        val cw = rWr * 2.0f
                        val ch = rWr * 2.9f
                        drawRoundRect(
                            color = Color(0xFFFBE122),
                            topLeft = Offset(pWr.x - cw * 0.5f, pWr.y - ch * 1.05f),
                            size = Size(cw, ch),
                            cornerRadius = CornerRadius(3f, 3f),
                        )
                    } else {
                        // Rayyan's realistic spherical black-and-white football
                        drawShadedBall(Offset(pWr.x - facingScreenX * rWr * 0.6f, pWr.y + rWr * 0.4f), rWr * 2.35f, isBasketball = false)
                    }
                }
                AccessoryProp.GOLD_WATCH -> {
                    if (idx == 1) {
                        // Marcelo's rising soft billowing silver-gold mist puffs
                        for (k in 0..2) {
                            val rise = (sin(t * 2.6f + k) * 0.5f + 0.5f) * 18f
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color(0xFFF0F4FA).copy(alpha = 0.42f - k * 0.10f), Color.Transparent),
                                    center = Offset(pWr.x + k * 7f, pWr.y - 24f - k * 14f - rise),
                                    radius = rWr * (1.8f + k * 0.55f),
                                ),
                                radius = rWr * (1.8f + k * 0.55f),
                                center = Offset(pWr.x + k * 7f, pWr.y - 24f - k * 14f - rise),
                            )
                        }
                    }
                }
                AccessoryProp.HOODIE_CORDS -> {
                    if (idx == 1) {
                        // Asif's compact dark pod + billowing translucent cyan-white mist cloud
                        drawRoundRect(
                            color = Color(0xFF282B36),
                            topLeft = Offset(pWr.x - rWr * 0.45f, pWr.y - rWr * 1.8f),
                            size = Size(rWr * 0.9f, rWr * 2.6f),
                            cornerRadius = CornerRadius(4f, 4f),
                        )
                        for (k in 0..2) {
                            val drift = k * 11f * facingScreenX + sin(t * 3.2f + k) * 4f
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color(0xFFE0F7FF).copy(alpha = 0.48f - k * 0.11f), Color.Transparent),
                                    center = Offset(pWr.x + drift, pWr.y - 26f - k * 10f),
                                    radius = rWr * (2.0f + k * 0.65f),
                                ),
                                radius = rWr * (2.0f + k * 0.65f),
                                center = Offset(pWr.x + drift, pWr.y - 26f - k * 10f),
                            )
                        }
                    }
                }
                else -> Unit
            }
        }
    }

    // --- 7. Render Depth-Sorted Organic Character ---
    scene.render(this)

    // --- 8. Identity-Matched Fantasy Combat VFX ---
    val motif = profile.vfxMotif()
    if (fighter.action == FighterAction.LIGHT_ATTACK ||
        fighter.action == FighterAction.HEAVY_ATTACK ||
        fighter.action == FighterAction.SPECIAL ||
        fighter.action == FighterAction.ULTIMATE
    ) {
        val arcAlpha = (sin(actionProgress * PI.toFloat()) * 0.94f).coerceIn(0f, 0.94f)
        val dir = fighter.facing.toFloat()
        val arcR = when (fighter.action) {
            FighterAction.ULTIMATE -> scalePx * 1.56f
            FighterAction.SPECIAL -> scalePx * 1.32f
            FighterAction.HEAVY_ATTACK -> scalePx * 1.18f
            else -> scalePx * 0.90f
        }
        val center = Offset(cx + dir * scalePx * 0.24f, feetY - scalePx * 1.05f)
        val outerStroke = when (fighter.action) {
            FighterAction.ULTIMATE -> 18f
            FighterAction.HEAVY_ATTACK, FighterAction.SPECIAL -> 14f
            else -> 7f
        }
        drawArc(
            color = glowColor.copy(alpha = arcAlpha),
            startAngle = if (dir > 0) -78f else 102f,
            sweepAngle = if (dir > 0) 156f * max(0.2f, actionProgress) else -156f * max(0.2f, actionProgress),
            useCenter = false,
            topLeft = Offset(center.x - arcR, center.y - arcR * 0.78f),
            size = Size(arcR * 2f, arcR * 1.56f),
            style = Stroke(width = outerStroke, cap = StrokeCap.Round),
        )
        drawArc(
            color = Color.White.copy(alpha = arcAlpha * 0.82f),
            startAngle = if (dir > 0) -66f else 114f,
            sweepAngle = if (dir > 0) 132f * max(0.2f, actionProgress) else -132f * max(0.2f, actionProgress),
            useCenter = false,
            topLeft = Offset(center.x - arcR * 0.92f, center.y - arcR * 0.70f),
            size = Size(arcR * 1.84f, arcR * 1.40f),
            style = Stroke(width = if (quality.enableSpecularAndDualRim) 4.2f else 2.8f, cap = StrokeCap.Round),
        )

        if (fighter.action != FighterAction.LIGHT_ATTACK && quality.enableSpecularAndDualRim) {
            when (motif) {
                FighterVfxMotif.GOLD_SOVEREIGN_SIGIL -> {
                    val sigR = arcR * (0.48f + actionProgress * 0.36f)
                    drawCircle(color = glowColor.copy(alpha = arcAlpha * 0.70f), radius = sigR, center = center, style = Stroke(width = 2.6f))
                }
                FighterVfxMotif.CRIMSON_AURA_SURGE -> {
                    for (k in 0..2) {
                        val rr = arcR * (0.45f + k * 0.24f + actionProgress * 0.16f)
                        drawCircle(color = app.fxSecondaryColor.copy(alpha = arcAlpha * (0.72f - k * 0.18f)), radius = rr, center = center, style = Stroke(width = 3.2f))
                    }
                }
                FighterVfxMotif.SYLVAN_RUNE_BLOOM -> {
                    for (k in 0..5) {
                        val ang = t * 6f + k * (PI.toFloat() / 3f)
                        val pt = Offset(center.x + cos(ang) * arcR * 0.72f, center.y + sin(ang) * arcR * 0.52f)
                        drawCircle(color = glowColor.copy(alpha = arcAlpha * 0.9f), radius = 6.5f, center = pt)
                    }
                }
                FighterVfxMotif.PRISM_ECHO_GLITCH -> {
                    for (k in 0..2) {
                        val shift = dir * (k * 16f + actionProgress * 22f)
                        drawCircle(
                            color = (if (k % 2 == 0) glowColor else Color(0xFF6EF5E8)).copy(alpha = arcAlpha * 0.65f),
                            radius = 16f, center = Offset(center.x + shift, center.y - 24f + k * 18f),
                            style = Stroke(width = 2.6f),
                        )
                    }
                }
                FighterVfxMotif.ROYAL_SAPPHIRE_ARC -> {
                    drawArc(
                        color = Color(0xFFE6F4FF).copy(alpha = arcAlpha * 0.85f),
                        startAngle = if (dir > 0) -110f else 70f,
                        sweepAngle = if (dir > 0) 210f * actionProgress else -210f * actionProgress,
                        useCenter = false,
                        topLeft = Offset(center.x - arcR * 1.12f, center.y - arcR * 0.92f),
                        size = Size(arcR * 2.24f, arcR * 1.84f),
                        style = Stroke(width = 3.0f, cap = StrokeCap.Round),
                    )
                }
                FighterVfxMotif.CELESTIAL_AERO_STREAM -> {
                    for (k in -1..1) {
                        val yy = center.y + k * scalePx * 0.24f
                        drawLine(
                            color = glowColor.copy(alpha = arcAlpha * 0.85f),
                            start = Offset(cx - dir * scalePx * 0.20f, yy),
                            end = Offset(cx + dir * arcR * 1.25f, yy - 8f),
                            strokeWidth = if (k == 0) 4.2f else 2.2f,
                            cap = StrokeCap.Round,
                        )
                    }
                }
                FighterVfxMotif.STADIUM_SCARLET_FLARE -> {
                    for (k in 0..4) {
                        val spread = (k - 2) * 0.26f
                        drawLine(
                            color = (if (k % 2 == 0) glowColor else Color(0xFFFFD86B)).copy(alpha = arcAlpha * 0.9f),
                            start = center,
                            end = Offset(center.x + dir * arcR * 1.15f, center.y + spread * arcR),
                            strokeWidth = 3.2f,
                            cap = StrokeCap.Round,
                        )
                    }
                }
                FighterVfxMotif.NEBULA_ORBIT_WAVE -> {
                    for (k in 0..3) {
                        val ang = actionProgress * PI.toFloat() * 2.5f + k * (PI.toFloat() * 0.5f)
                        val pt = Offset(center.x + cos(ang) * arcR * 0.84f, center.y + sin(ang) * arcR * 0.34f)
                        drawCircle(color = glowColor.copy(alpha = arcAlpha * 0.85f), radius = 7.5f, center = pt)
                    }
                }
            }
        }
    }

    if (fighter.action == FighterAction.BLOCK || fighter.shieldActiveTimer > 0f) {
        val radius = scalePx * 0.94f
        val center = Offset(cx, feetY - scalePx * 0.95f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.Transparent, app.fxSecondaryColor.copy(alpha = 0.28f), Color(0xFF7AD0FF).copy(alpha = 0.58f)),
                center = center,
                radius = radius,
            ),
            radius = radius,
            center = center,
        )
        drawCircle(
            color = Color(0xFFA0DEFF).copy(alpha = 0.78f),
            radius = radius,
            center = center,
            style = Stroke(width = 3.4f),
        )
    }
}

/**
 * Draws Rafly's signature ivory patterned sorban draped over his left shoulder with
 * ornate dark maroon-brown horizontal bands and swaying fringed cream tassels.
 */
private fun DrawScope.drawPatternedSorbanPanel(
    anchorX: Float,
    topY: Float,
    panelW: Float,
    panelH: Float,
    sway: Float,
    isBackSide: Boolean,
) {
    val botY = topY + panelH
    val drift = if (isBackSide) -sway * 0.8f else sway * 0.8f
    val path = Path().apply {
        moveTo(anchorX - panelW * 0.34f, topY)
        quadraticTo(
            anchorX + panelW * 0.42f, topY + panelH * 0.08f,
            anchorX + panelW * 0.56f, topY + panelH * 0.22f,
        )
        quadraticTo(
            anchorX + panelW * 0.60f + drift * 0.5f, topY + panelH * 0.68f,
            anchorX + panelW * 0.50f + drift, botY,
        )
        lineTo(anchorX - panelW * 0.34f + drift, botY + panelH * 0.03f)
        quadraticTo(
            anchorX - panelW * 0.42f + drift * 0.4f, topY + panelH * 0.62f,
            anchorX - panelW * 0.34f, topY,
        )
        close()
    }
    drawPath(
        path = path,
        brush = Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to Color(0xFFF3ECE2),
                0.55f to Color(0xFFE6DDD2),
                1.0f to Color(0xFFD5C8BA),
            ),
            startY = topY,
            endY = botY,
        ),
    )
    // Soft vertical linen fold shadows
    for (foldFrac in listOf(-0.10f, 0.16f)) {
        drawLine(
            color = Color(0xFFB5A495).copy(alpha = 0.48f),
            start = Offset(anchorX + panelW * foldFrac, topY + panelH * 0.06f),
            end = Offset(anchorX + panelW * foldFrac + drift * 0.9f, botY),
            strokeWidth = 1.4f,
        )
    }
    // Ornate maroon-brown geometric/floral horizontal motif bands matching the turnaround sheet
    val bandColor = Color(0xFF6B423D)
    val bandSoft = Color(0xFF8B615A).copy(alpha = 0.72f)
    for (bandFrac in listOf(0.58f, 0.72f, 0.85f)) {
        val by = topY + panelH * bandFrac
        val bxDrift = drift * bandFrac
        val leftX = anchorX - panelW * 0.32f + bxDrift
        val rightX = anchorX + panelW * 0.50f + bxDrift
        drawLine(bandColor, Offset(leftX, by), Offset(rightX, by), strokeWidth = 2.6f)
        drawLine(bandSoft, Offset(leftX, by + 5.5f), Offset(rightX, by + 5.5f), strokeWidth = 1.5f)
        // Small geometric diamonds along motif strip
        val steps = 4
        for (k in 0..steps) {
            val dx = leftX + (rightX - leftX) * (k + 0.5f) / (steps + 1f)
            drawCircle(bandColor.copy(alpha = 0.85f), 2.0f, Offset(dx, by + 2.8f))
        }
    }
    // Hanging cream fringed tassels at the bottom hem
    val fringeCount = 6
    for (k in 0 until fringeCount) {
        val frac = -0.30f + k * (0.76f / (fringeCount - 1))
        val fx = anchorX + panelW * frac + drift
        drawLine(
            color = Color(0xFFDED2C2),
            start = Offset(fx, botY),
            end = Offset(fx + drift * 0.16f + (k % 2 - 0.5f) * 2.5f, botY + panelH * 0.09f),
            strokeWidth = 1.6f,
            cap = StrokeCap.Round,
        )
    }
}

/**
 * Interactive 3D Character Showcase used in Character Selection, Room Lobby, and Victory Screen.
 * When a fighter has a real multi-angle [TurnaroundSheetSpec] (e.g. Rafly), horizontal drag
 * seamlessly spins across all real transparent-background turnaround views while preserving
 * gentle idle breathing, soft floor contact shadow, and subtle rim glow. Live BattleScreen
 * gameplay always renders the articulated 3D combat rig via [drawFighter3DModel].
 */
@Composable
fun FighterShowcaseCanvas(
    profile: FighterProfile,
    facing: Int = 1,
    animTime: Float = 0f,
    victoryPose: Boolean = false,
    yawOverrideDegrees: Float? = null,
    quality: GraphicsQuality = GraphicsQuality.HIGH,
    modifier: Modifier = Modifier,
) {
    val sheet = profile.turnaroundSheet
    if (sheet != null) {
        TurnaroundShowcaseView(
            profile = profile,
            sheet = sheet,
            facing = facing,
            animTime = animTime,
            victoryPose = victoryPose,
            yawDegrees = yawOverrideDegrees ?: if (facing >= 0) profile.modelAsset.defaultYawDegrees else -profile.modelAsset.defaultYawDegrees,
            quality = quality,
            modifier = modifier,
        )
    } else {
        Canvas(modifier = modifier.fillMaxSize()) {
            val state = FighterState(
                profile = profile,
                x = 0.5f,
                y = 0f,
                facing = facing,
                energy = if (victoryPose) 100f else 45f,
                action = if (victoryPose) FighterAction.VICTORY else FighterAction.IDLE,
                animTime = animTime,
            )
            drawFighter3DModel(
                fighter = state,
                stageFloorY = size.height * 0.89f,
                unitHeight = size.height * 0.74f,
                groundWidth = size.width,
                overrideYawDegrees = yawOverrideDegrees ?: if (facing >= 0) profile.modelAsset.defaultYawDegrees else -profile.modelAsset.defaultYawDegrees,
                quality = quality,
                renderFloorReflection = quality.enableReflections,
            )
        }
    }
}

@Composable
private fun TurnaroundShowcaseView(
    profile: FighterProfile,
    sheet: TurnaroundSheetSpec,
    facing: Int,
    animTime: Float,
    victoryPose: Boolean,
    yawDegrees: Float,
    quality: GraphicsQuality,
    modifier: Modifier = Modifier,
) {
    // Normalize yaw into (-180, 180]
    var yaw = yawDegrees % 360f
    if (yaw > 180f) yaw -= 360f
    if (yaw <= -180f) yaw += 360f
    val absYaw = abs(yaw)

    // Pick closest true high-res turnaround view and flip horizontally only for mirrored negative yaw
    val (drawableRes, flipX) = when {
        absYaw <= 20f -> sheet.frontRes to false
        absYaw <= 62f -> sheet.frontThreeQuarterRes to (yaw < 0f)
        absYaw <= 130f -> sheet.sideRes to (yaw < 0f)
        else -> sheet.backRes to false
    }

    // Subtle living breathing bob & gentle edge foreshortening
    val breathePx = sin(animTime * 2.4f) * 3.0f
    val breatheScale = 1f + sin(animTime * 2.4f) * 0.008f
    val glowColor = profile.dynamicGlowColor()
    val angleLabel = when {
        absYaw <= 20f -> "FRONT"
        absYaw <= 62f -> "3/4"
        absYaw <= 130f -> "SIDE"
        else -> "BACK"
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        // Grounded pedestal shadow & aura glow matching the dark fantasy arena floor
        Canvas(modifier = Modifier.fillMaxSize()) {
            val floorY = size.height * 0.89f
            val cx = size.width * 0.5f
            val shadowR = size.width * 0.34f
            if (quality.enableReflections || victoryPose) {
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(glowColor.copy(alpha = if (victoryPose) 0.34f else 0.22f), Color.Transparent),
                        center = Offset(cx, floorY),
                        radius = shadowR * 1.45f,
                    ),
                    topLeft = Offset(cx - shadowR * 1.35f, floorY - size.height * 0.07f),
                    size = Size(shadowR * 2.7f, size.height * 0.14f),
                )
            }
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Black.copy(alpha = 0.82f), Color.Black.copy(alpha = 0.30f), Color.Transparent),
                    center = Offset(cx, floorY + 2f),
                    radius = shadowR,
                ),
                topLeft = Offset(cx - shadowR, floorY - size.height * 0.045f),
                size = Size(shadowR * 2f, size.height * 0.09f),
            )
        }

        // High-resolution transparent turnaround sprite seamlessly aligned to pedestal floor
        Image(
            painter = painterResource(id = drawableRes),
            contentDescription = "${profile.name} ($angleLabel)",
            contentScale = ContentScale.Fit,
            alignment = Alignment.BottomCenter,
            modifier = Modifier
                .fillMaxSize(0.89f)
                .graphicsLayer {
                    scaleX = (if (flipX) -1f else 1f) * breatheScale
                    scaleY = breatheScale
                    translationY = -size.height * 0.055f + breathePx
                    rotationY = (yaw % 45f) * 0.14f * (if (facing >= 0) 1f else -1f)
                    cameraDistance = 16f * density
                },
        )
    }
}

/**
 * Non-graphic glowing energy afterimage silhouette emitted during a DODGE / evade dash.
 */
fun DrawScope.drawDodgeGhostFx(
    ghost: DodgeGhostFx,
    camera: Camera3DState,
    stageFloorY: Float,
    unitHeight: Float,
    groundWidth: Float,
) {
    val alpha = (ghost.life / ghost.maxLife).coerceIn(0f, 1f) * 0.52f
    val pt = StageProjection3D.projectPoint(
        stageX = ghost.x,
        stageY = ghost.y + 0.24f,
        depthZ = 0f,
        camera = camera,
        width = groundWidth,
        baseFloorY = stageFloorY,
        unitHeight = unitHeight,
    )
    val radius = unitHeight * 0.27f * camera.zoom
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = alpha * 0.85f), ghost.color.copy(alpha = alpha), Color.Transparent),
            center = pt,
            radius = radius,
        ),
        topLeft = Offset(pt.x - radius * 0.72f, pt.y - radius * 1.15f),
        size = Size(radius * 1.44f, radius * 2.3f),
    )
}

/**
 * Fighter Portrait displaying the real cropped character portrait from the official
 * MAMSYA COMBAT roster artwork, with seamless fallback to the sculpted organic renderer.
 */
@Composable
fun Fighter3DPortraitCanvas(
    profile: FighterProfile,
    quality: GraphicsQuality = GraphicsQuality.MEDIUM,
    modifier: Modifier = Modifier,
) {
    if (profile.portraitRes != 0) {
        Image(
            painter = painterResource(id = profile.portraitRes),
            contentDescription = profile.name,
            contentScale = ContentScale.Crop,
            alignment = Alignment.TopCenter,
            modifier = modifier.fillMaxSize(),
        )
    } else {
        Canvas(modifier = modifier.fillMaxSize()) {
            val state = FighterState(
                profile = profile,
                x = 0.5f,
                y = 0f,
                facing = 1,
                action = FighterAction.IDLE,
                animTime = 0f,
            )
            drawFighter3DModel(
                fighter = state,
                stageFloorY = size.height * 2.18f,
                unitHeight = size.height * 1.45f,
                groundWidth = size.width,
                overrideYawDegrees = 20f,
                quality = quality,
                renderFloorReflection = false,
            )
        }
    }
}
