package com.example.game.engine

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.game.characters.ArenaInfo
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Shared projection helper mapping normalized 2.5D stage coordinates (x: 0..1, y: >=0, z: depth)
 * through the active side-perspective Camera3DState into screen coordinates.
 */
object StageProjection3D {
    fun projectWorldX(stageX: Float, camera: Camera3DState, width: Float): Float {
        return width * 0.5f + (stageX - camera.targetX) * width * camera.zoom + camera.shakeX
    }

    fun projectPoint(
        stageX: Float,
        stageY: Float,
        depthZ: Float,
        camera: Camera3DState,
        width: Float,
        baseFloorY: Float,
        unitHeight: Float,
    ): Offset {
        // Positive depthZ is closer to camera; negative depthZ recedes toward horizon
        val persp = camera.fovDistance / (camera.fovDistance - depthZ).coerceAtLeast(1.1f)
        val dxWorld = (stageX - camera.targetX) * width * camera.zoom
        val dyWorld = (stageY - camera.targetY) * unitHeight * 1.15f * camera.zoom
        val sx = width * 0.5f + dxWorld * persp + camera.shakeX
        val sy = baseFloorY - dyWorld * persp - depthZ * unitHeight * 0.085f + camera.shakeY
        return Offset(sx, sy)
    }
}

/**
 * Perspective-projected 3D fighting arena with volumetric light shafts, stone slab bevels,
 * ambient occlusion seams, dynamic lighting response, and glowing sanctum runes scaled by LOD.
 */
fun DrawScope.drawArena3DStage(
    arena: ArenaInfo,
    camera: Camera3DState,
    p1X: Float,
    p2X: Float,
    elapsedTime: Float,
    quality: GraphicsQuality = GraphicsQuality.HIGH,
    dynamicLightColor: Color = Color.Transparent,
    dynamicLightStrength: Float = 0f,
) {
    val w = size.width
    val h = size.height
    val baseFloorY = h * arena.floorRatioY
    val unitH = h * 0.46f

    val leftBound = CollisionSystem.STAGE_MIN_X - 0.05f
    val rightBound = CollisionSystem.STAGE_MAX_X + 0.05f
    val zBack = -2.2f
    val zFront = 0.72f

    // 0. Volumetric diagonal god-rays descending behind the stage (HIGH / ULTRA)
    if (quality.enableVolumetricRays) {
        val raySway = sin(elapsedTime * 0.35f) * w * 0.025f
        val rays = listOf(0.22f, 0.52f, 0.78f)
        for ((idx, rxNorm) in rays.withIndex()) {
            val topX = w * rxNorm + raySway * (if (idx % 2 == 0) 1f else -0.8f)
            val botX = topX + w * 0.09f
            val halfTop = w * 0.045f
            val halfBot = w * 0.14f
            val rayPath = Path().apply {
                moveTo(topX - halfTop, 0f)
                lineTo(topX + halfTop, 0f)
                lineTo(botX + halfBot, baseFloorY + unitH * 0.15f)
                lineTo(botX - halfBot, baseFloorY + unitH * 0.15f)
                close()
            }
            val rayTint = if (dynamicLightStrength > 0.12f) dynamicLightColor else arena.emberColor
            val alpha = if (idx == 1) 0.10f else 0.06f
            drawPath(
                path = rayPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        rayTint.copy(alpha = alpha + dynamicLightStrength * 0.08f),
                        Color.Transparent,
                    ),
                    startY = 0f,
                    endY = baseFloorY,
                ),
            )
        }
    }

    // 1. Mid-depth 3D temple columns with bevel sheen & base Ambient Occlusion
    val columnPositions = listOf(0.08f, 0.28f, 0.50f, 0.72f, 0.92f)
    for (colX in columnPositions) {
        val baseL = StageProjection3D.projectPoint(colX - 0.024f, 0f, -1.95f, camera, w, baseFloorY, unitH)
        val baseR = StageProjection3D.projectPoint(colX + 0.024f, 0f, -1.95f, camera, w, baseFloorY, unitH)
        val topL = StageProjection3D.projectPoint(colX - 0.022f, 1.38f, -1.95f, camera, w, baseFloorY, unitH)
        val topR = StageProjection3D.projectPoint(colX + 0.022f, 1.38f, -1.95f, camera, w, baseFloorY, unitH)

        val colPath = Path().apply {
            moveTo(baseL.x, baseL.y)
            lineTo(baseR.x, baseR.y)
            lineTo(topR.x, topR.y)
            lineTo(topL.x, topL.y)
            close()
        }
        drawPath(
            path = colPath,
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color(0xFF0A0708).copy(alpha = 0.90f),
                    arena.primaryTint.copy(alpha = 0.28f),
                    if (quality.enableSpecularAndDualRim) Color(0xFFD4AF37).copy(alpha = 0.16f) else arena.primaryTint.copy(alpha = 0.18f),
                    Color(0xFF140D10).copy(alpha = 0.92f),
                ),
                startX = baseL.x,
                endX = baseR.x,
            ),
        )
        drawPath(colPath, color = Color(0xFFD4AF37).copy(alpha = 0.16f), style = Stroke(width = 1.2f))

        // Vertical carved rune groove glow on each column
        if (quality.enableSpecularAndDualRim) {
            val midBot = Offset((baseL.x + baseR.x) * 0.5f, baseL.y - 6f)
            val midTop = Offset((topL.x + topR.x) * 0.5f, topL.y + 12f)
            val runeAlpha = 0.16f + 0.12f * sin(elapsedTime * 2.1f + colX * 8f)
            drawLine(
                color = arena.emberColor.copy(alpha = runeAlpha + dynamicLightStrength * 0.16f),
                start = midBot,
                end = midTop,
                strokeWidth = 1.8f,
            )
        }

        // Column base ambient occlusion pool
        if (quality.enableJointAo) {
            val baseMid = Offset((baseL.x + baseR.x) * 0.5f, (baseL.y + baseR.y) * 0.5f)
            val colW = abs(baseR.x - baseL.x)
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent),
                    center = baseMid,
                    radius = colW * 1.4f,
                ),
                topLeft = Offset(baseMid.x - colW * 1.35f, baseMid.y - colW * 0.28f),
                size = Size(colW * 2.7f, colW * 0.58f),
            )
        }
    }

    // 2. Main 3D Arena Polished Stone Slab (perspective quad)
    val flBL = StageProjection3D.projectPoint(leftBound, 0f, zBack, camera, w, baseFloorY, unitH)
    val flBR = StageProjection3D.projectPoint(rightBound, 0f, zBack, camera, w, baseFloorY, unitH)
    val flFR = StageProjection3D.projectPoint(rightBound, 0f, zFront, camera, w, baseFloorY, unitH)
    val flFL = StageProjection3D.projectPoint(leftBound, 0f, zFront, camera, w, baseFloorY, unitH)

    val floorPath = Path().apply {
        moveTo(flBL.x, flBL.y)
        lineTo(flBR.x, flBR.y)
        lineTo(flFR.x, flFR.y)
        lineTo(flFL.x, flFL.y)
        close()
    }
    drawPath(
        path = floorPath,
        brush = Brush.verticalGradient(
            colors = listOf(
                arena.fogColor.copy(alpha = 0.78f),
                Color(0xFF150E11).copy(alpha = 0.92f),
                Color(0xFF0A0608).copy(alpha = 0.97f),
            ),
            startY = flBL.y,
            endY = flFL.y,
        ),
    )

    // Reactive polished stone specular bounce beneath center battle zone
    if (quality.enableSpecularAndDualRim) {
        val midBattleX = StageProjection3D.projectWorldX((p1X + p2X) * 0.5f, camera, w)
        val sheenColor = if (dynamicLightStrength > 0.08f) dynamicLightColor else arena.emberColor
        val sheenAlpha = (0.14f + dynamicLightStrength * 0.28f).coerceIn(0f, 0.45f)
        val floorCenterY = (flBL.y + flFL.y) * 0.52f
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(sheenColor.copy(alpha = sheenAlpha), Color.Transparent),
                center = Offset(midBattleX, floorCenterY),
                radius = w * 0.34f * camera.zoom,
            ),
            topLeft = Offset(midBattleX - w * 0.34f * camera.zoom, floorCenterY - unitH * 0.22f),
            size = Size(w * 0.68f * camera.zoom, unitH * 0.46f),
        )
    }

    // Horizon seam Ambient Occlusion where wall meets floor
    if (quality.enableJointAo) {
        drawLine(
            color = Color.Black.copy(alpha = 0.58f),
            start = flBL,
            end = flBR,
            strokeWidth = 10f,
        )
    }

    // Front vertical rim edge of the 3D arena slab (console-grade sculpted bevel)
    val slabBottomY = flFL.y + 30f * camera.zoom
    val frontRimPath = Path().apply {
        moveTo(flFL.x, flFL.y)
        lineTo(flFR.x, flFR.y)
        lineTo(flFR.x, slabBottomY)
        lineTo(flFL.x, slabBottomY)
        close()
    }
    drawPath(
        path = frontRimPath,
        brush = Brush.verticalGradient(
            listOf(Color(0xFF281C20), Color(0xFF100A0C), Color(0xFF040304)),
            startY = flFL.y,
            endY = slabBottomY,
        ),
    )

    // 3. Perspective tile grid lines + subtle procedural stone cracks / bevel glints
    val tileCountX = 12
    for (i in 0..tileCountX) {
        val tx = leftBound + (rightBound - leftBound) * (i.toFloat() / tileCountX)
        val backPt = StageProjection3D.projectPoint(tx, 0f, zBack, camera, w, baseFloorY, unitH)
        val frontPt = StageProjection3D.projectPoint(tx, 0f, zFront, camera, w, baseFloorY, unitH)
        drawLine(
            color = if (i == tileCountX / 2) Color(0xFFD4AF37).copy(alpha = 0.50f) else arena.emberColor.copy(alpha = 0.16f),
            start = backPt,
            end = frontPt,
            strokeWidth = if (i == tileCountX / 2) 2.4f else 1.1f,
        )
        if (quality.enableProceduralTexture && i % 2 == 0) {
            drawLine(
                color = Color.White.copy(alpha = 0.045f),
                start = Offset(backPt.x + 2f, backPt.y),
                end = Offset(frontPt.x + 3f, frontPt.y),
                strokeWidth = 1.0f,
            )
        }
    }
    val zLines = listOf(-1.6f, -1.0f, -0.45f, 0.0f, 0.4f)
    for (lz in zLines) {
        val pL = StageProjection3D.projectPoint(leftBound, 0f, lz, camera, w, baseFloorY, unitH)
        val pR = StageProjection3D.projectPoint(rightBound, 0f, lz, camera, w, baseFloorY, unitH)
        drawLine(
            color = if (abs(lz) < 0.05f) Color(0xFFD4AF37).copy(alpha = 0.40f) else Color.White.copy(alpha = 0.07f),
            start = pL,
            end = pR,
            strokeWidth = if (abs(lz) < 0.05f) 2.0f else 1.0f,
        )
    }

    // Procedural stone micro-fractures across the deck (HIGH / ULTRA)
    if (quality.enableProceduralTexture) {
        val crackSeeds = listOf(0.18f to -0.6f, 0.34f to 0.12f, 0.66f to -0.25f, 0.80f to 0.18f)
        for ((cxN, czN) in crackSeeds) {
            val a = StageProjection3D.projectPoint(cxN, 0f, czN, camera, w, baseFloorY, unitH)
            val b = StageProjection3D.projectPoint(cxN + 0.035f, 0f, czN + 0.22f, camera, w, baseFloorY, unitH)
            val c = StageProjection3D.projectPoint(cxN + 0.055f, 0f, czN + 0.38f, camera, w, baseFloorY, unitH)
            drawLine(Color.Black.copy(alpha = 0.42f), a, b, strokeWidth = 1.6f, cap = StrokeCap.Round)
            drawLine(Color.Black.copy(alpha = 0.32f), b, c, strokeWidth = 1.1f, cap = StrokeCap.Round)
        }
    }

    // 4. Glowing Center Sanctum Rune Ring lying flat in perspective
    val centerPt = StageProjection3D.projectPoint(0.5f, 0f, 0f, camera, w, baseFloorY, unitH)
    val runeRx = w * 0.14f * camera.zoom
    val runeRy = unitH * 0.125f * camera.zoom
    val pulse = 0.72f + 0.28f * sin(elapsedTime * 2.2f)
    val runeTint = if (dynamicLightStrength > 0.12f) dynamicLightColor else arena.emberColor
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(runeTint.copy(alpha = 0.14f * pulse + dynamicLightStrength * 0.12f), Color.Transparent),
            center = centerPt,
            radius = runeRx * 1.15f,
        ),
        topLeft = Offset(centerPt.x - runeRx * 1.15f, centerPt.y - runeRy * 1.15f),
        size = Size(runeRx * 2.3f, runeRy * 2.3f),
    )
    drawOval(
        color = runeTint.copy(alpha = 0.24f * pulse),
        topLeft = Offset(centerPt.x - runeRx, centerPt.y - runeRy),
        size = Size(runeRx * 2f, runeRy * 2f),
        style = Stroke(width = 3.4f),
    )
    drawOval(
        color = Color(0xFFD4AF37).copy(alpha = 0.38f * pulse),
        topLeft = Offset(centerPt.x - runeRx * 0.65f, centerPt.y - runeRy * 0.65f),
        size = Size(runeRx * 1.3f, runeRy * 1.3f),
        style = Stroke(width = 1.8f),
    )
    if (quality.enableSpecularAndDualRim) {
        for (k in 0..7) {
            val ang = elapsedTime * 0.45f + k * (PI.toFloat() / 4f)
            val inner = Offset(centerPt.x + cos(ang) * runeRx * 0.65f, centerPt.y + sin(ang) * runeRy * 0.65f)
            val outer = Offset(centerPt.x + cos(ang) * runeRx, centerPt.y + sin(ang) * runeRy)
            drawLine(Color(0xFFFFD873).copy(alpha = 0.22f * pulse), inner, outer, strokeWidth = 1.4f)
        }
    }

    // Gold border trim along front & back floor edges with metallic sheen
    drawLine(Color(0xFFD4AF37).copy(alpha = 0.68f), flFL, flFR, strokeWidth = 2.8f)
    drawLine(Color(0xFFFFEAB0).copy(alpha = 0.25f), Offset(flFL.x, flFL.y + 1.5f), Offset(flFR.x, flFR.y + 1.5f), strokeWidth = 1.2f)
    drawLine(arena.emberColor.copy(alpha = 0.36f), flBL, flBR, strokeWidth = 1.8f)

    // 5. Left & Right Hard Arena Boundary Energy Obelisks (flare when a fighter nears the edge)
    val nearLeft = (minOf(p1X, p2X) - CollisionSystem.STAGE_MIN_X) < 0.10f
    val nearRight = (CollisionSystem.STAGE_MAX_X - maxOf(p1X, p2X)) < 0.10f
    drawBoundaryPillar(
        stageX = CollisionSystem.STAGE_MIN_X - 0.03f,
        isHighlighted = nearLeft,
        accent = if (dynamicLightStrength > 0.22f) dynamicLightColor else arena.emberColor,
        camera = camera,
        width = w,
        baseFloorY = baseFloorY,
        unitHeight = unitH,
        elapsedTime = elapsedTime,
        enableAo = quality.enableJointAo,
    )
    drawBoundaryPillar(
        stageX = CollisionSystem.STAGE_MAX_X + 0.03f,
        isHighlighted = nearRight,
        accent = if (dynamicLightStrength > 0.22f) dynamicLightColor else arena.emberColor,
        camera = camera,
        width = w,
        baseFloorY = baseFloorY,
        unitHeight = unitH,
        elapsedTime = elapsedTime,
        enableAo = quality.enableJointAo,
    )
}

private fun DrawScope.drawBoundaryPillar(
    stageX: Float,
    isHighlighted: Boolean,
    accent: Color,
    camera: Camera3DState,
    width: Float,
    baseFloorY: Float,
    unitHeight: Float,
    elapsedTime: Float,
    enableAo: Boolean,
) {
    val botL = StageProjection3D.projectPoint(stageX - 0.016f, 0f, -0.3f, camera, width, baseFloorY, unitHeight)
    val botR = StageProjection3D.projectPoint(stageX + 0.016f, 0f, -0.3f, camera, width, baseFloorY, unitHeight)
    val topL = StageProjection3D.projectPoint(stageX - 0.012f, 0.88f, -0.3f, camera, width, baseFloorY, unitHeight)
    val topR = StageProjection3D.projectPoint(stageX + 0.012f, 0.88f, -0.3f, camera, width, baseFloorY, unitHeight)

    if (enableAo) {
        val midBase = Offset((botL.x + botR.x) * 0.5f, botL.y)
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent),
                center = midBase,
                radius = 30f,
            ),
            topLeft = Offset(midBase.x - 30f, midBase.y - 8f),
            size = Size(60f, 18f),
        )
    }

    val pillar = Path().apply {
        moveTo(botL.x, botL.y)
        lineTo(botR.x, botR.y)
        lineTo(topR.x, topR.y)
        lineTo(topL.x, topL.y)
        close()
    }
    drawPath(
        pillar,
        brush = Brush.horizontalGradient(
            listOf(Color(0xFF0E0A0C), Color(0xFF281E22), Color(0xFF120C0F)),
            startX = botL.x,
            endX = botR.x,
        ),
    )
    drawPath(
        pillar,
        color = if (isHighlighted) Color(0xFFFFD66B) else accent.copy(alpha = 0.50f),
        style = Stroke(width = if (isHighlighted) 2.8f else 1.5f),
    )

    // Translucent fantasy containment barrier glow when approached
    val glowAlpha = if (isHighlighted) (0.42f + 0.16f * sin(elapsedTime * 10f)) else 0.10f
    val barrierX = (botL.x + botR.x) * 0.5f
    drawLine(
        color = accent.copy(alpha = glowAlpha),
        start = Offset(barrierX, topL.y - 44f),
        end = Offset(barrierX, botL.y),
        strokeWidth = if (isHighlighted) 11f else 4.2f,
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFFE59A).copy(alpha = if (isHighlighted) 0.95f else 0.45f), accent.copy(alpha = 0f)),
            center = Offset(barrierX, topL.y),
            radius = if (isHighlighted) 38f else 22f,
        ),
        radius = if (isHighlighted) 38f else 22f,
        center = Offset(barrierX, topL.y),
    )
}
