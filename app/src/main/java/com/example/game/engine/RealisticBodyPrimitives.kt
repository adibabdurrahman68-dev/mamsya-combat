package com.example.game.engine

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import com.example.game.characters.FighterAppearance
import com.example.game.characters.HairStyle
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

// --- 3D Skeletal Math & Projection Helpers ---

internal data class Vec3(val x: Float, val y: Float, val z: Float) {
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Float) = Vec3(x * s, y * s, z * s)
    fun dot(o: Vec3) = x * o.x + y * o.y + z * o.z
    fun normalized(): Vec3 {
        val len = sqrt(x * x + y * y + z * z).coerceAtLeast(1e-5f)
        return Vec3(x / len, y / len, z / len)
    }
}

internal fun rotateX3(v: Vec3, deg: Float): Vec3 {
    if (deg == 0f) return v
    val r = deg * (PI.toFloat() / 180f)
    val c = cos(r)
    val s = sin(r)
    return Vec3(v.x, v.y * c - v.z * s, v.y * s + v.z * c)
}

internal fun rotateY3(v: Vec3, deg: Float): Vec3 {
    if (deg == 0f) return v
    val r = deg * (PI.toFloat() / 180f)
    val c = cos(r)
    val s = sin(r)
    return Vec3(v.x * c + v.z * s, v.y, -v.x * s + v.z * c)
}

internal fun rotateZ3(v: Vec3, deg: Float): Vec3 {
    if (deg == 0f) return v
    val r = deg * (PI.toFloat() / 180f)
    val c = cos(r)
    val s = sin(r)
    return Vec3(v.x * c - v.y * s, v.x * s + v.y * c, v.z)
}

internal data class RigTransform(
    val yawRoot: Float,
    val tiltRoot: Float,
    val bobOffset: Vec3,
    val cx: Float,
    val feetY: Float,
    val scalePx: Float,
    val cameraDist: Float = 4.6f,
) {
    fun toWorld(local: Vec3): Vec3 {
        val tilted = rotateZ3(local, tiltRoot)
        val yawed = rotateY3(tilted, yawRoot)
        return yawed + bobOffset
    }

    fun projectWorld(w: Vec3): Offset {
        val persp = cameraDist / (cameraDist - w.z).coerceAtLeast(0.85f)
        return Offset(cx + w.x * scalePx * persp, feetY - w.y * scalePx * persp)
    }

    fun projectLocal(local: Vec3): Offset = projectWorld(toWorld(local))

    fun perspScale(worldZ: Float): Float =
        (cameraDist / (cameraDist - worldZ).coerceAtLeast(0.85f)) * scalePx
}

internal fun Color.mix(other: Color, t: Float): Color {
    val k = t.coerceIn(0f, 1f)
    return Color(
        red = red + (other.red - red) * k,
        green = green + (other.green - green) * k,
        blue = blue + (other.blue - blue) * k,
        alpha = alpha + (other.alpha - alpha) * k,
    )
}

internal fun Color.brighten(amount: Float): Color = mix(Color(0xFFFFF5E6), amount)
internal fun Color.darken(amount: Float): Color = mix(Color(0xFF100C12), amount)

// --- Painter-Sorted Organic Draw Command Queue ---

internal data class DrawLayer(
    val depthZ: Float,
    val draw: DrawScope.() -> Unit,
)

internal class OrganicScene {
    private val layers = mutableListOf<DrawLayer>()

    fun add(depthZ: Float, draw: DrawScope.() -> Unit) {
        layers.add(DrawLayer(depthZ, draw))
    }

    fun render(scope: DrawScope) {
        layers.sortBy { it.depthZ }
        for (layer in layers) {
            layer.draw(scope)
        }
    }
}

// --- Realistic Volumetric Organic Primitives (NO Minecraft Boxes!) ---

/**
 * Draws a smooth, anatomically tapered capsule between two 3D world joints with
 * directional key-light cylindrical gradient, soft subsurface edge warmth, specular sheen,
 * and optional muscle bulge / fabric crease detail.
 */
internal fun DrawScope.drawOrganicCapsule(
    pA: Offset,
    pB: Offset,
    rA: Float,
    rB: Float,
    baseColor: Color,
    rimColor: Color,
    isSkin: Boolean = false,
    muscleBulge: Float = 0f, // > 0 widens mid-section smoothly (bicep/calf/thigh)
    sheenAlpha: Float = 0.22f,
    drawCrease: Boolean = false,
    shadowTint: Color = Color(0xFF120C14),
    keyLightDir: Offset = Offset(0.68f, -0.73f),
) {
    val dx = pB.x - pA.x
    val dy = pB.y - pA.y
    val len = hypot(dx, dy).coerceAtLeast(1f)
    val ux = dx / len
    val uy = dy / len
    // Unit perpendicular
    val nx = -uy
    val ny = ux

    val midX = (pA.x + pB.x) * 0.5f
    val midY = (pA.y + pB.y) * 0.5f
    val rMid = ((rA + rB) * 0.5f) * (1f + muscleBulge)

    // Choose perpendicular side facing key light
    val sideDot = nx * keyLightDir.x + ny * keyLightDir.y
    val litDir = if (sideDot >= 0f) 1f else -1f

    val path = Path().apply {
        val aL = Offset(pA.x + nx * rA, pA.y + ny * rA)
        val aR = Offset(pA.x - nx * rA, pA.y - ny * rA)
        val bL = Offset(pB.x + nx * rB, pB.y + ny * rB)
        val bR = Offset(pB.x - nx * rB, pB.y - ny * rB)
        val mL = Offset(midX + nx * rMid, midY + ny * rMid)
        val mR = Offset(midX - nx * rMid, midY - ny * rMid)

        moveTo(aL.x, aL.y)
        quadraticTo(mL.x, mL.y, bL.x, bL.y)
        // Smooth rounded end-cap B
        quadraticTo(
            pB.x + ux * rB * 1.18f, pB.y + uy * rB * 1.18f,
            bR.x, bR.y,
        )
        quadraticTo(mR.x, mR.y, aR.x, aR.y)
        // Smooth rounded end-cap A
        quadraticTo(
            pA.x - ux * rA * 1.18f, pA.y - uy * rA * 1.18f,
            aL.x, aL.y,
        )
        close()
    }

    val span = maxOf(rA, rB, rMid) * 1.05f
    val litCol = if (isSkin) baseColor.mix(Color(0xFFFFDCC2), 0.30f) else baseColor.brighten(0.28f)
    val midCol = baseColor
    val darkCol = if (isSkin) baseColor.mix(Color(0xFF5A2A20), 0.44f) else baseColor.mix(shadowTint, 0.50f)
    val rimEdge = baseColor.mix(rimColor, 0.55f)

    val gradStart = Offset(midX + nx * litDir * span, midY + ny * litDir * span)
    val gradEnd = Offset(midX - nx * litDir * span, midY - ny * litDir * span)

    drawPath(
        path = path,
        brush = Brush.linearGradient(
            colorStops = arrayOf(
                0.0f to litCol,
                0.28f to midCol,
                0.76f to darkCol,
                1.0f to rimEdge.copy(alpha = 0.96f),
            ),
            start = gradStart,
            end = gradEnd,
        ),
    )

    // Subtle specular core highlight along muscle / fabric ridge
    if (sheenAlpha > 0.01f) {
        val hiOff = span * 0.40f * litDir
        drawLine(
            brush = Brush.linearGradient(
                colors = listOf(Color.Transparent, Color.White.copy(alpha = sheenAlpha), Color.Transparent),
                start = Offset(pA.x + nx * hiOff, pA.y + ny * hiOff),
                end = Offset(pB.x + nx * hiOff, pB.y + ny * hiOff),
            ),
            start = Offset(pA.x + nx * hiOff + ux * len * 0.14f, pA.y + ny * hiOff + uy * len * 0.14f),
            end = Offset(pB.x + nx * hiOff - ux * len * 0.14f, pB.y + ny * hiOff - uy * len * 0.14f),
            strokeWidth = (rMid * 0.32f).coerceAtLeast(1.2f),
            cap = StrokeCap.Round,
        )
    }

    // Subtle natural fabric fold / crease curve
    if (drawCrease && len > 18f) {
        val c1 = Offset(midX - nx * rMid * 0.45f - ux * len * 0.08f, midY - ny * rMid * 0.45f - uy * len * 0.08f)
        val c2 = Offset(midX + nx * rMid * 0.50f + ux * len * 0.07f, midY + ny * rMid * 0.50f + uy * len * 0.07f)
        val crease = Path().apply {
            moveTo(c1.x, c1.y)
            quadraticTo(midX, midY, c2.x, c2.y)
        }
        drawPath(
            path = crease,
            color = darkCol.copy(alpha = 0.36f),
            style = Stroke(width = (rMid * 0.10f).coerceAtLeast(1.0f), cap = StrokeCap.Round),
        )
    }
}

/**
 * Draws a sculpted 3D rounded torso/garment hull using smooth cubic curves between
 * shoulder width, chest fullness, tapered athletic waist, and hip curve.
 */
internal fun DrawScope.drawSculptedTorsoHull(
    shoulderCenter: Offset,
    hipCenter: Offset,
    shoulderHalfW: Float,
    chestHalfW: Float,
    waistHalfW: Float,
    hipHalfW: Float,
    baseColor: Color,
    rimColor: Color,
    isSkin: Boolean = false,
    facingSign: Float = 1f,
    drawFabricFolds: Boolean = true,
) {
    val dirY = hipCenter.y - shoulderCenter.y
    val topArcY = shoulderCenter.y - shoulderHalfW * 0.16f

    val sL = Offset(shoulderCenter.x - shoulderHalfW, shoulderCenter.y + dirY * 0.06f)
    val sR = Offset(shoulderCenter.x + shoulderHalfW, shoulderCenter.y + dirY * 0.06f)
    val cL = Offset(shoulderCenter.x - chestHalfW, shoulderCenter.y + dirY * 0.34f)
    val cR = Offset(shoulderCenter.x + chestHalfW, shoulderCenter.y + dirY * 0.34f)
    val wL = Offset(hipCenter.x - waistHalfW, shoulderCenter.y + dirY * 0.72f)
    val wR = Offset(hipCenter.x + waistHalfW, shoulderCenter.y + dirY * 0.72f)
    val hL = Offset(hipCenter.x - hipHalfW, hipCenter.y + dirY * 0.06f)
    val hR = Offset(hipCenter.x + hipHalfW, hipCenter.y + dirY * 0.06f)

    val path = Path().apply {
        moveTo(sL.x, sL.y)
        quadraticTo(shoulderCenter.x, topArcY, sR.x, sR.y)
        cubicTo(
            cR.x + shoulderHalfW * 0.08f, cR.y - dirY * 0.08f,
            wR.x + waistHalfW * 0.04f, wR.y - dirY * 0.14f,
            hR.x, hR.y,
        )
        quadraticTo(hipCenter.x, hipCenter.y + dirY * 0.14f, hL.x, hL.y)
        cubicTo(
            wL.x - waistHalfW * 0.04f, wL.y - dirY * 0.14f,
            cL.x - shoulderHalfW * 0.08f, cL.y - dirY * 0.08f,
            sL.x, sL.y,
        )
        close()
    }

    val litSide = if (facingSign >= 0f) 1f else -1f
    val litCol = if (isSkin) baseColor.mix(Color(0xFFFFDBC0), 0.32f) else baseColor.brighten(0.24f)
    val darkCol = if (isSkin) baseColor.mix(Color(0xFF56291D), 0.42f) else baseColor.darken(0.46f)
    val rimEdge = baseColor.mix(rimColor, 0.48f)

    drawPath(
        path = path,
        brush = Brush.linearGradient(
            colorStops = arrayOf(
                0.0f to rimEdge,
                0.22f to darkCol,
                0.56f to baseColor,
                0.86f to litCol,
                1.0f to litCol.brighten(0.08f),
            ),
            start = Offset(shoulderCenter.x - litSide * shoulderHalfW, shoulderCenter.y),
            end = Offset(shoulderCenter.x + litSide * shoulderHalfW, hipCenter.y),
        ),
    )

    // Subtle vertical chest-to-waist shadow shaping
    drawPath(
        path = path,
        brush = Brush.verticalGradient(
            colors = listOf(Color.White.copy(alpha = 0.08f), Color.Transparent, Color.Black.copy(alpha = 0.24f)),
            startY = topArcY,
            endY = hipCenter.y + dirY * 0.14f,
        ),
    )

    if (drawFabricFolds) {
        clipPath(path) {
            val foldColor = darkCol.copy(alpha = 0.30f)
            val foldL = Path().apply {
                moveTo(wL.x + waistHalfW * 0.24f, wL.y - dirY * 0.18f)
                quadraticTo(
                    shoulderCenter.x - waistHalfW * 0.25f, hipCenter.y - dirY * 0.15f,
                    hL.x + hipHalfW * 0.36f, hL.y,
                )
            }
            val foldR = Path().apply {
                moveTo(wR.x - waistHalfW * 0.22f, wR.y - dirY * 0.20f)
                quadraticTo(
                    shoulderCenter.x + waistHalfW * 0.30f, hipCenter.y - dirY * 0.16f,
                    hR.x - hipHalfW * 0.32f, hR.y,
                )
            }
            drawPath(foldL, foldColor, style = Stroke(width = 1.6f, cap = StrokeCap.Round))
            drawPath(foldR, foldColor, style = Stroke(width = 1.4f, cap = StrokeCap.Round))
        }
    }
}

/**
 * Draws a sculpted muscular pectoral/ab contour overlay on bare chest or fitted singlet.
 */
internal fun DrawScope.drawAthleticChestContours(
    chestCenter: Offset,
    chestW: Float,
    chestH: Float,
    skinTone: Color,
    isClothedSinglet: Boolean = false,
) {
    val lineColor = if (isClothedSinglet) Color.Black.copy(alpha = 0.12f) else skinTone.mix(Color(0xFF4A2016), 0.48f).copy(alpha = 0.56f)
    val hiColor = Color.White.copy(alpha = if (isClothedSinglet) 0.14f else 0.16f)

    // Left & right pectoral curves
    for (side in listOf(-1f, 1f)) {
        val pec = Path().apply {
            moveTo(chestCenter.x + side * chestW * 0.05f, chestCenter.y + chestH * 0.06f)
            quadraticTo(
                chestCenter.x + side * chestW * 0.42f, chestCenter.y + chestH * 0.22f,
                chestCenter.x + side * chestW * 0.72f, chestCenter.y - chestH * 0.04f,
            )
        }
        drawPath(pec, lineColor, style = Stroke(width = (chestW * 0.055f).coerceAtLeast(1.2f), cap = StrokeCap.Round))
        // Subtle pec top highlight
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(hiColor, Color.Transparent),
                center = Offset(chestCenter.x + side * chestW * 0.32f, chestCenter.y - chestH * 0.16f),
                radius = chestW * 0.32f,
            ),
            topLeft = Offset(chestCenter.x + side * chestW * 0.32f - chestW * 0.28f, chestCenter.y - chestH * 0.34f),
            size = Size(chestW * 0.56f, chestH * 0.34f),
        )
    }

    // Center sternum / abs line (only stronger when bare chest)
    if (!isClothedSinglet) {
        drawLine(
            color = lineColor.copy(alpha = 0.44f),
            start = Offset(chestCenter.x, chestCenter.y - chestH * 0.18f),
            end = Offset(chestCenter.x, chestCenter.y + chestH * 1.15f),
            strokeWidth = (chestW * 0.045f).coerceAtLeast(1.0f),
            cap = StrokeCap.Round,
        )
        for (row in listOf(0.38f, 0.68f, 0.96f)) {
            drawLine(
                color = lineColor.copy(alpha = 0.32f),
                start = Offset(chestCenter.x - chestW * 0.34f, chestCenter.y + chestH * row),
                end = Offset(chestCenter.x + chestW * 0.34f, chestCenter.y + chestH * row),
                strokeWidth = (chestW * 0.038f).coerceAtLeast(1.0f),
                cap = StrokeCap.Round,
            )
        }
    }
}

/**
 * Draws a sculpted realistic human sneaker / loafer / combat shoe oriented along the facing vector.
 */
internal fun DrawScope.drawSculptedShoe(
    ankle: Offset,
    radius: Float,
    facingScreenX: Float,
    shoeColor: Color,
    soleColor: Color = Color(0xFFEEECE7),
    accentColor: Color = Color.Transparent,
) {
    val dir = if (facingScreenX >= 0f) 1f else -1f
    val heelX = ankle.x - dir * radius * 0.95f
    val toeX = ankle.x + dir * radius * 2.15f
    val baseY = ankle.y + radius * 0.55f

    val upper = Path().apply {
        moveTo(heelX, baseY)
        quadraticTo(heelX - dir * radius * 0.15f, ankle.y - radius * 0.35f, ankle.x, ankle.y - radius * 0.55f)
        cubicTo(
            ankle.x + dir * radius * 0.9f, ankle.y - radius * 0.45f,
            toeX - dir * radius * 0.35f, baseY - radius * 0.95f,
            toeX, baseY - radius * 0.12f,
        )
        lineTo(toeX, baseY)
        lineTo(heelX, baseY)
        close()
    }
    drawPath(
        path = upper,
        brush = Brush.verticalGradient(
            colors = listOf(shoeColor.brighten(0.24f), shoeColor, shoeColor.darken(0.42f)),
            startY = ankle.y - radius * 0.55f,
            endY = baseY,
        ),
    )
    // Smooth midsole cushion bar
    drawLine(
        color = soleColor,
        start = Offset(heelX, baseY),
        end = Offset(toeX, baseY),
        strokeWidth = (radius * 0.34f).coerceAtLeast(2.2f),
        cap = StrokeCap.Round,
    )
    if (accentColor.alpha > 0.1f) {
        drawLine(
            color = accentColor,
            start = Offset(ankle.x - dir * radius * 0.3f, ankle.y + radius * 0.05f),
            end = Offset(ankle.x + dir * radius * 0.95f, ankle.y + radius * 0.18f),
            strokeWidth = (radius * 0.18f).coerceAtLeast(1.4f),
            cap = StrokeCap.Round,
        )
    }
}

/**
 * Draws a sculpted realistic hand / fist with soft thumb highlight.
 */
internal fun DrawScope.drawSculptedHand(
    wrist: Offset,
    radius: Float,
    skinColor: Color,
    rimColor: Color,
) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                skinColor.mix(Color(0xFFFFE2C9), 0.35f),
                skinColor,
                skinColor.mix(Color(0xFF53281C), 0.45f),
            ),
            center = Offset(wrist.x + radius * 0.25f, wrist.y - radius * 0.25f),
            radius = radius * 1.35f,
        ),
        radius = radius * 1.02f,
        center = wrist,
    )
    drawCircle(
        color = rimColor.copy(alpha = 0.22f),
        radius = radius * 1.02f,
        center = wrist,
        style = Stroke(width = 1.0f),
    )
}

/**
 * Draws a realistic shaded 3D spherical basketball or classic soccer ball.
 */
internal fun DrawScope.drawShadedBall(
    center: Offset,
    radius: Float,
    isBasketball: Boolean,
) {
    if (isBasketball) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFFAD5C), Color(0xFFD9691E), Color(0xFF6B2A06)),
                center = Offset(center.x - radius * 0.32f, center.y - radius * 0.32f),
                radius = radius * 1.45f,
            ),
            radius = radius,
            center = center,
        )
        val seam = Color(0xFF2B1306).copy(alpha = 0.72f)
        val sw = (radius * 0.085f).coerceAtLeast(1.0f)
        drawLine(seam, Offset(center.x - radius * 0.95f, center.y), Offset(center.x + radius * 0.95f, center.y), strokeWidth = sw)
        drawLine(seam, Offset(center.x, center.y - radius * 0.95f), Offset(center.x, center.y + radius * 0.95f), strokeWidth = sw)
        drawArc(
            color = seam, startAngle = -60f, sweepAngle = 120f, useCenter = false,
            topLeft = Offset(center.x - radius * 0.9f, center.y - radius * 0.75f),
            size = Size(radius * 0.9f, radius * 1.5f), style = Stroke(sw),
        )
        drawArc(
            color = seam, startAngle = 120f, sweepAngle = 120f, useCenter = false,
            topLeft = Offset(center.x, center.y - radius * 0.75f),
            size = Size(radius * 0.9f, radius * 1.5f), style = Stroke(sw),
        )
    } else {
        // Classic white-and-black paneled soccer ball
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFFFFFF), Color(0xFFE0DDD6), Color(0xFF6E6B68)),
                center = Offset(center.x - radius * 0.30f, center.y - radius * 0.30f),
                radius = radius * 1.45f,
            ),
            radius = radius,
            center = center,
        )
        val patch = Color(0xFF1A191E)
        drawCircle(patch, radius * 0.28f, center)
        for (k in 0..4) {
            val a = k * (2f * PI.toFloat() / 5f) - 0.3f
            val px = center.x + cos(a) * radius * 0.72f
            val py = center.y + sin(a) * radius * 0.72f
            drawCircle(patch.copy(alpha = 0.88f), radius * 0.22f, Offset(px, py))
            drawLine(patch.copy(alpha = 0.45f), center, Offset(px, py), strokeWidth = 1.0f)
        }
    }
    // Crisp specular glint
    drawCircle(
        color = Color.White.copy(alpha = 0.32f),
        radius = radius * 0.22f,
        center = Offset(center.x - radius * 0.34f, center.y - radius * 0.34f),
    )
}

/**
 * Draws a sculpted realistic human head, neck shadow, cheekbones, jawline, almond eyes
 * with iris catchlights, expressive brows, nose bridge, lips, glasses, headband, and
 * organic layered hair matching each of the 8 fighters' unique silhouettes.
 */
internal fun DrawScope.drawRealisticHeadAndHair(
    center: Offset,
    headR: Float,
    yawDeg: Float,
    app: FighterAppearance,
    skin: Color,
    hair: Color,
    rimColor: Color,
    action: FighterAction,
    hasHeadband: Boolean,
    hasStubble: Boolean,
    sway: Float,
    enableMicroDetail: Boolean,
    enableSpecular: Boolean,
) {
    // Compute horizontal face turn factor (-1 full left profile .. +1 full right profile)
    val yawRad = yawDeg * (PI.toFloat() / 180f)
    val faceShiftX = sin(yawRad) * headR * 0.46f
    val facingFront = cos(yawRad) // > 0 looking toward camera
    val headW = headR * 0.86f
    val headH = headR * 1.12f

    // 1. Back hair mass (drawn behind skull/ears for realistic volume)
    val backHair = Path().apply {
        val bw = if (app.hairStyle == HairStyle.CURLY) headW * 1.32f else headW * 1.16f
        val bh = if (app.hairStyle == HairStyle.CURLY) headH * 1.08f else headH * 0.92f
        addOval(
            androidx.compose.ui.geometry.Rect(
                center.x - bw - faceShiftX * 0.14f,
                center.y - bh * 1.12f,
                center.x + bw - faceShiftX * 0.14f,
                center.y + bh * 0.28f,
            )
        )
    }
    drawPath(
        path = backHair,
        brush = Brush.verticalGradient(
            colors = listOf(hair.brighten(0.18f), hair, hair.darken(0.5f)),
            startY = center.y - headH,
            endY = center.y + headH * 0.3f,
        ),
    )

    // 2. Sculpted ears flanking skull
    for (side in listOf(-1f, 1f)) {
        val earVis = 1f - (side * sin(yawRad)).coerceIn(0f, 0.72f)
        if (earVis > 0.30f) {
            val ex = center.x + side * headW * 0.94f - faceShiftX * 0.12f
            val ey = center.y + headH * 0.02f
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(skin, skin.mix(Color(0xFF56281C), 0.45f)),
                    center = Offset(ex, ey),
                    radius = headR * 0.24f,
                ),
                topLeft = Offset(ex - headR * 0.15f * earVis, ey - headR * 0.24f),
                size = Size(headR * 0.30f * earVis, headR * 0.48f),
            )
        }
    }

    // 3. Sculpted oval cranium + tapered athletic jawline (NOT a box!)
    val facePath = Path().apply {
        val topY = center.y - headH * 0.94f
        val templeY = center.y - headH * 0.28f
        val cheekY = center.y + headH * 0.24f
        val chinY = center.y + headH * 0.92f
        val chinX = center.x + faceShiftX * 0.42f

        moveTo(center.x, topY)
        cubicTo(
            center.x + headW * 1.06f, topY + headH * 0.05f,
            center.x + headW * 1.08f, templeY + headH * 0.22f,
            center.x + headW * 0.92f, cheekY,
        )
        cubicTo(
            center.x + headW * 0.72f, chinY - headH * 0.22f,
            chinX + headW * 0.36f, chinY - headH * 0.02f,
            chinX, chinY,
        )
        cubicTo(
            chinX - headW * 0.36f, chinY - headH * 0.02f,
            center.x - headW * 0.72f, chinY - headH * 0.22f,
            center.x - headW * 0.92f, cheekY,
        )
        cubicTo(
            center.x - headW * 1.08f, templeY + headH * 0.22f,
            center.x - headW * 1.06f, topY + headH * 0.05f,
            center.x, topY,
        )
        close()
    }

    val skinLit = skin.mix(Color(0xFFFFE1C6), 0.30f)
    val skinDark = skin.mix(Color(0xFF4F2418), 0.48f)
    drawPath(
        path = facePath,
        brush = Brush.radialGradient(
            colors = listOf(skinLit, skin, skinDark),
            center = Offset(center.x + faceShiftX * 0.38f + headW * 0.22f, center.y - headH * 0.26f),
            radius = headR * 1.55f,
        ),
    )

    // Soft jawline shadow under chin & subtle cheekbone rim highlight
    drawPath(
        path = facePath,
        brush = Brush.verticalGradient(
            colors = listOf(Color.Transparent, Color.Transparent, Color(0xFF3A1A14).copy(alpha = if (app.sharpExpression) 0.34f else 0.28f)),
            startY = center.y,
            endY = center.y + headH,
        ),
    )
    if (app.sharpExpression && facingFront > -0.18f) {
        // Sculpted angular cheekbone contour for sharp executive 2.5D silhouette
        for (side in listOf(-1f, 1f)) {
            drawLine(
                color = skinDark.copy(alpha = 0.28f),
                start = Offset(center.x + side * headW * 0.80f, center.y + headH * 0.14f),
                end = Offset(center.x + side * headW * 0.44f + faceShiftX * 0.3f, center.y + headH * 0.42f),
                strokeWidth = (headR * 0.08f).coerceAtLeast(1.2f),
                cap = StrokeCap.Round,
            )
        }
    }
    drawPath(
        path = facePath,
        color = rimColor.copy(alpha = 0.26f),
        style = Stroke(width = 1.1f),
    )

    // Subtle stubble / goatee shadow for Hanif & Rayyan matching artwork
    if (hasStubble && facingFront > -0.25f) {
        val stubbleCenter = Offset(center.x + faceShiftX * 0.52f, center.y + headH * 0.64f)
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(hair.copy(alpha = 0.44f), Color.Transparent),
                center = stubbleCenter,
                radius = headW * 0.42f,
            ),
            topLeft = Offset(stubbleCenter.x - headW * 0.34f, stubbleCenter.y - headH * 0.20f),
            size = Size(headW * 0.68f, headH * 0.38f),
        )
    }

    // 4. Facial Features (visible whenever turned toward camera)
    if (facingFront > -0.18f) {
        val eyeCenterY = center.y - headH * 0.08f
        val eyeBaseX = center.x + faceShiftX * 0.58f
        val eyeSpacing = headW * 0.36f * (0.65f + 0.35f * facingFront.coerceAtLeast(0f))
        val noseBaseX = center.x + faceShiftX * 0.78f

        // Warm cheek subsurface blush
        if (enableMicroDetail) {
            for (side in listOf(-1f, 1f)) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFC85D4E).copy(alpha = 0.14f), Color.Transparent),
                        center = Offset(eyeBaseX + side * eyeSpacing * 1.12f, center.y + headH * 0.16f),
                        radius = headR * 0.34f,
                    ),
                    radius = headR * 0.34f,
                    center = Offset(eyeBaseX + side * eyeSpacing * 1.12f, center.y + headH * 0.16f),
                )
            }
        }

        // Expressive sculpted eyebrows (sharper & angled inward when sharpExpression = true)
        val browTilt = when (action) {
            FighterAction.LIGHT_ATTACK, FighterAction.HEAVY_ATTACK, FighterAction.SPECIAL, FighterAction.ULTIMATE ->
                if (app.sharpExpression) 0.16f else 0.12f
            FighterAction.HITSTUN -> -0.10f
            else -> if (app.sharpExpression) 0.11f else 0.04f
        }
        for (side in listOf(-1f, 1f)) {
            val ex = eyeBaseX + side * eyeSpacing
            val bw = headW * 0.27f
            val brow = Path().apply {
                moveTo(ex - side * bw * 0.68f, eyeCenterY - headH * (0.19f - browTilt))
                quadraticTo(
                    ex + side * bw * 0.10f, eyeCenterY - headH * (if (app.sharpExpression) 0.24f else 0.27f),
                    ex + side * bw * 0.74f, eyeCenterY - headH * (0.18f + browTilt * 0.45f),
                )
            }
            drawPath(
                path = brow,
                color = hair.copy(alpha = 0.94f),
                style = Stroke(width = (headR * (if (app.sharpExpression) 0.11f else 0.105f)).coerceAtLeast(1.4f), cap = StrokeCap.Round),
            )

            // Almond-shaped eye sclera + dark iris + bright catchlight (narrower focused aperture for sharpExpression)
            val eyeW = headW * 0.205f
            val eyeH = headH * (if (app.sharpExpression) 0.070f else 0.088f)
            drawOval(
                color = Color(0xFFF7F4F0),
                topLeft = Offset(ex - eyeW, eyeCenterY - eyeH),
                size = Size(eyeW * 2f, eyeH * 2f),
            )
            // Upper lash crease
            drawArc(
                color = Color(0xFF1D1312).copy(alpha = 0.90f),
                startAngle = 195f,
                sweepAngle = 150f,
                useCenter = false,
                topLeft = Offset(ex - eyeW * 1.05f, eyeCenterY - eyeH * 1.25f),
                size = Size(eyeW * 2.1f, eyeH * 2.15f),
                style = Stroke(width = (headR * 0.06f).coerceAtLeast(1.0f), cap = StrokeCap.Round),
            )
            val irisShift = faceShiftX * 0.12f
            drawCircle(
                color = Color(0xFF1D1411),
                radius = eyeH * 0.92f,
                center = Offset(ex + irisShift, eyeCenterY),
            )
            if (enableSpecular) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.95f),
                    radius = eyeH * 0.34f,
                    center = Offset(ex + irisShift + eyeH * 0.26f, eyeCenterY - eyeH * 0.26f),
                )
            }
        }

        // Sculpted nose bridge highlight & subtle underside shadow
        val noseTipY = center.y + headH * 0.26f
        val nosePath = Path().apply {
            moveTo(eyeBaseX + faceShiftX * 0.08f, eyeCenterY - headH * 0.04f)
            lineTo(noseBaseX, noseTipY)
            lineTo(noseBaseX - headW * 0.14f, noseTipY + headH * 0.03f)
        }
        drawPath(
            path = nosePath,
            color = skinDark.copy(alpha = 0.50f),
            style = Stroke(width = (headR * 0.065f).coerceAtLeast(1.0f), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        drawLine(
            color = skinLit.copy(alpha = 0.55f),
            start = Offset(eyeBaseX + faceShiftX * 0.14f, eyeCenterY - headH * 0.02f),
            end = Offset(noseBaseX + headW * 0.03f, noseTipY - headH * 0.04f),
            strokeWidth = (headR * 0.05f).coerceAtLeast(1.0f),
            cap = StrokeCap.Round,
        )

        // Realistic mouth / lips shaped per combat state
        val mouthY = center.y + headH * 0.52f
        val mouthX = center.x + faceShiftX * 0.62f
        val mouthHalfW = headW * 0.27f
        when (action) {
            FighterAction.HITSTUN, FighterAction.ULTIMATE -> {
                drawOval(
                    color = Color(0xFF471B1E),
                    topLeft = Offset(mouthX - mouthHalfW * 0.72f, mouthY - headH * 0.09f),
                    size = Size(mouthHalfW * 1.44f, headH * 0.18f),
                )
            }
            FighterAction.VICTORY -> {
                val smile = Path().apply {
                    moveTo(mouthX - mouthHalfW, mouthY - headH * 0.02f)
                    quadraticTo(mouthX, mouthY + headH * (if (app.sharpExpression) 0.09f else 0.14f), mouthX + mouthHalfW, mouthY - headH * 0.05f)
                }
                drawPath(smile, Color(0xFFF3ECE4), style = Stroke(width = (headR * 0.085f).coerceAtLeast(1.4f), cap = StrokeCap.Round))
            }
            else -> {
                val lips = Path().apply {
                    if (app.sharpExpression) {
                        // Razor-composed executive smirk / focused jaw tension
                        moveTo(mouthX - mouthHalfW * 0.88f, mouthY + headH * 0.01f)
                        quadraticTo(mouthX + mouthHalfW * 0.15f, mouthY + headH * 0.02f, mouthX + mouthHalfW * 0.90f, mouthY - headH * 0.03f)
                    } else {
                        moveTo(mouthX - mouthHalfW * 0.85f, mouthY)
                        quadraticTo(mouthX, mouthY + headH * 0.05f, mouthX + mouthHalfW * 0.85f, mouthY - headH * 0.015f)
                    }
                }
                drawPath(lips, Color(0xFF6B3A32).copy(alpha = 0.85f), style = Stroke(width = (headR * 0.075f).coerceAtLeast(1.2f), cap = StrokeCap.Round))
            }
        }

        // Glasses: Rimless titanium executive lenses (Rafly) vs Full-rimmed frames (Hanif, Ismail, Asif)
        if (app.hasGlasses) {
            val gFrame = app.glassesFrameColor
            val lensW = headW * (if (app.rimlessGlasses) 0.31f else 0.30f)
            val lensH = headH * (if (app.rimlessGlasses) 0.175f else 0.19f)
            for (side in listOf(-1f, 1f)) {
                val lx = eyeBaseX + side * eyeSpacing
                val rect = androidx.compose.ui.geometry.Rect(lx - lensW, eyeCenterY - lensH * 0.84f, lx + lensW, eyeCenterY + lensH * 0.98f)
                if (app.rimlessGlasses) {
                    // Crystal beveled glass lens with NO heavy outer rim
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFFD6EEFF).copy(alpha = 0.24f), Color(0xFF91BEE0).copy(alpha = 0.10f)),
                            start = rect.topLeft,
                            end = rect.bottomRight,
                        ),
                        topLeft = rect.topLeft,
                        size = rect.size,
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(lensH * 0.32f, lensH * 0.32f),
                    )
                    // Hairline frosted glass bevel edge (subtle reflection, not a dark rim)
                    drawRoundRect(
                        color = Color(0xFFEAF6FF).copy(alpha = 0.42f),
                        topLeft = rect.topLeft,
                        size = rect.size,
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(lensH * 0.32f, lensH * 0.32f),
                        style = Stroke(width = (headR * 0.028f).coerceAtLeast(0.8f)),
                    )
                    // Tiny metallic titanium hinge pin on outer lens edge + slender temple arm toward ear
                    val outerX = lx + side * lensW * 0.94f
                    val earX = center.x + side * headW * 0.92f - faceShiftX * 0.12f
                    drawCircle(gFrame, (headR * 0.042f).coerceAtLeast(1.1f), Offset(outerX, eyeCenterY - lensH * 0.16f))
                    drawLine(
                        color = gFrame,
                        start = Offset(outerX, eyeCenterY - lensH * 0.16f),
                        end = Offset(earX, eyeCenterY - lensH * 0.10f),
                        strokeWidth = (headR * 0.036f).coerceAtLeast(1.0f),
                        cap = StrokeCap.Round,
                    )
                } else {
                    drawRoundRect(
                        color = Color(0xFF8EC5EE).copy(alpha = 0.18f),
                        topLeft = rect.topLeft,
                        size = rect.size,
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(lensH * 0.45f, lensH * 0.45f),
                    )
                    drawRoundRect(
                        color = gFrame,
                        topLeft = rect.topLeft,
                        size = rect.size,
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(lensH * 0.45f, lensH * 0.45f),
                        style = Stroke(width = (headR * 0.075f).coerceAtLeast(1.4f)),
                    )
                }
                if (enableSpecular) {
                    drawLine(
                        color = Color.White.copy(alpha = if (app.rimlessGlasses) 0.68f else 0.55f),
                        start = Offset(lx - lensW * 0.52f, eyeCenterY - lensH * 0.48f),
                        end = Offset(lx - lensW * 0.04f, eyeCenterY + lensH * 0.42f),
                        strokeWidth = if (app.rimlessGlasses) 1.5f else 1.2f,
                        cap = StrokeCap.Round,
                    )
                }
            }
            // Minimalist metallic titanium bridge between lenses
            drawLine(
                color = gFrame,
                start = Offset(eyeBaseX - eyeSpacing + lensW * 0.90f, eyeCenterY - lensH * 0.18f),
                end = Offset(eyeBaseX + eyeSpacing - lensW * 0.90f, eyeCenterY - lensH * 0.18f),
                strokeWidth = (headR * (if (app.rimlessGlasses) 0.045f else 0.068f)).coerceAtLeast(1.1f),
                cap = StrokeCap.Round,
            )
        }
    }

    // 5. Layered Organic Sculpted Hair (NO flat cubes!)
    drawLayeredHair(
        center = center,
        headW = headW,
        headH = headH,
        faceShiftX = faceShiftX,
        hairStyle = app.hairStyle,
        hairColor = hair,
    )

    // 6. Hasif's white martial arts headband + softly fluttering curved tails
    if (hasHeadband) {
        val bandY = center.y - headH * 0.56f
        val bandH = headH * 0.24f
        val bandPath = Path().apply {
            moveTo(center.x - headW * 1.06f, bandY + bandH * 0.25f)
            quadraticTo(center.x, bandY - bandH * 0.28f, center.x + headW * 1.06f, bandY + bandH * 0.25f)
            lineTo(center.x + headW * 1.04f, bandY + bandH * 1.15f)
            quadraticTo(center.x, bandY + bandH * 0.65f, center.x - headW * 1.04f, bandY + bandH * 1.15f)
            close()
        }
        drawPath(
            path = bandPath,
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFFFAF9F6), Color(0xFFE0DDD6), Color(0xFFC5C0B6)),
                startY = bandY,
                endY = bandY + bandH * 1.2f,
            ),
        )
        // Fluttering rear knot tails
        val knotX = center.x - faceShiftX * 0.8f - headW * 0.88f
        val tail1 = Path().apply {
            moveTo(knotX, bandY + bandH * 0.6f)
            quadraticTo(knotX - headW * 0.48f, bandY + bandH * 1.6f + sway * 0.6f, knotX - headW * 0.34f, bandY + headH * 0.95f)
        }
        val tail2 = Path().apply {
            moveTo(knotX, bandY + bandH * 0.6f)
            quadraticTo(knotX - headW * 0.72f, bandY + bandH * 1.2f - sway * 0.5f, knotX - headW * 0.62f, bandY + headH * 0.78f)
        }
        drawPath(tail1, Color(0xFFEBE8E1), style = Stroke(width = headR * 0.16f, cap = StrokeCap.Round))
        drawPath(tail2, Color(0xFFDAD6CE), style = Stroke(width = headR * 0.13f, cap = StrokeCap.Round))
    }
}

private fun DrawScope.drawLayeredHair(
    center: Offset,
    headW: Float,
    headH: Float,
    faceShiftX: Float,
    hairStyle: HairStyle,
    hairColor: Color,
) {
    val hi = hairColor.mix(Color(0xFF8C7E76), 0.34f)
    val dark = hairColor.darken(0.55f)
    val topY = center.y - headH * 1.06f

    when (hairStyle) {
        HairStyle.CURLY -> {
            // Ismail: organic fluffy curly mass (overlapping soft rounded curls)
            val curls = listOf(
                Triple(-0.68f, -0.58f, 0.44f),
                Triple(-0.32f, -0.88f, 0.48f),
                Triple(0.14f, -0.92f, 0.48f),
                Triple(0.58f, -0.72f, 0.46f),
                Triple(0.84f, -0.32f, 0.38f),
                Triple(-0.88f, -0.22f, 0.38f),
                Triple(0.0f, -0.66f, 0.42f),
                Triple(-0.48f, -0.44f, 0.34f),
                Triple(0.46f, -0.44f, 0.34f),
            )
            for ((ox, oy, rr) in curls) {
                val c = Offset(center.x + ox * headW + faceShiftX * 0.12f, center.y + oy * headH)
                val rad = rr * headW
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(hi, hairColor, dark),
                        center = Offset(c.x + rad * 0.25f, c.y - rad * 0.25f),
                        radius = rad * 1.3f,
                    ),
                    radius = rad,
                    center = c,
                )
            }
        }
        HairStyle.SLICKED_BACK, HairStyle.SIDE_PART_CLASSIC -> {
            // Rafly & Marcelo: sleek sculpted executive / old-money swept hair with tailored side taper
            val isRaflySlick = hairStyle == HairStyle.SLICKED_BACK
            val sweep = Path().apply {
                moveTo(center.x - headW * 0.96f, center.y - headH * 0.26f)
                cubicTo(
                    center.x - headW * (if (isRaflySlick) 1.09f else 1.05f), topY + headH * 0.10f,
                    center.x - headW * 0.32f, topY - headH * (if (isRaflySlick) 0.28f else 0.22f),
                    center.x + headW * 0.46f, topY - headH * (if (isRaflySlick) 0.20f else 0.14f),
                )
                cubicTo(
                    center.x + headW * (if (isRaflySlick) 1.08f else 1.04f), topY + headH * 0.04f,
                    center.x + headW * 1.06f, center.y - headH * 0.30f,
                    center.x + headW * 0.92f, center.y - headH * 0.24f,
                )
                if (isRaflySlick) {
                    // Clean sculpted executive part curve framing temple & forehead
                    quadraticTo(
                        center.x + headW * 0.34f + faceShiftX * 0.25f, center.y - headH * 0.68f,
                        center.x + faceShiftX * 0.18f, center.y - headH * 0.56f,
                    )
                    quadraticTo(
                        center.x - headW * 0.42f, center.y - headH * 0.72f,
                        center.x - headW * 0.88f, center.y - headH * 0.26f,
                    )
                } else {
                    quadraticTo(
                        center.x + faceShiftX * 0.25f, center.y - headH * 0.72f,
                        center.x - headW * 0.86f, center.y - headH * 0.28f,
                    )
                }
                close()
            }
            drawPath(
                path = sweep,
                brush = Brush.linearGradient(
                    colors = listOf(dark, hairColor, hi, hairColor),
                    start = Offset(center.x - headW, topY),
                    end = Offset(center.x + headW, center.y - headH * 0.3f),
                ),
            )
            // Glossy executive hair strand highlight arcs
            drawArc(
                color = hi.copy(alpha = if (isRaflySlick) 0.68f else 0.55f),
                startAngle = 205f,
                sweepAngle = 115f,
                useCenter = false,
                topLeft = Offset(center.x - headW * 0.65f, topY + headH * 0.02f),
                size = Size(headW * 1.35f, headH * 0.55f),
                style = Stroke(width = 2.4f, cap = StrokeCap.Round),
            )
            if (isRaflySlick) {
                drawArc(
                    color = Color.White.copy(alpha = 0.22f),
                    startAngle = 225f,
                    sweepAngle = 72f,
                    useCenter = false,
                    topLeft = Offset(center.x - headW * 0.48f, topY + headH * 0.06f),
                    size = Size(headW * 0.96f, headH * 0.38f),
                    style = Stroke(width = 1.6f, cap = StrokeCap.Round),
                )
            }
        }
        HairStyle.EXPLORER_MEDIUM, HairStyle.CASUAL_MESSY -> {
            // Hanif & Asif: textured wavy layered hair tufts framing forehead
            val crown = Path().apply {
                moveTo(center.x - headW * 1.02f, center.y - headH * 0.18f)
                cubicTo(
                    center.x - headW * 1.12f, topY + headH * 0.05f,
                    center.x - headW * 0.25f, topY - headH * 0.30f,
                    center.x + headW * 0.52f, topY - headH * 0.16f,
                )
                cubicTo(
                    center.x + headW * 1.12f, topY + headH * 0.08f,
                    center.x + headW * 1.06f, center.y - headH * 0.22f,
                    center.x + headW * 0.92f, center.y - headH * 0.18f,
                )
                quadraticTo(center.x + headW * 0.32f, center.y - headH * 0.64f, center.x + faceShiftX * 0.25f, center.y - headH * 0.44f)
                quadraticTo(center.x - headW * 0.42f, center.y - headH * 0.72f, center.x - headW * 0.96f, center.y - headH * 0.20f)
                close()
            }
            drawPath(
                path = crown,
                brush = Brush.radialGradient(
                    colors = listOf(hi, hairColor, dark),
                    center = Offset(center.x + headW * 0.18f, topY + headH * 0.28f),
                    radius = headW * 1.35f,
                ),
            )
        }
        HairStyle.SHORT_ATHLETIC, HairStyle.SPORTY_FADE, HairStyle.THIN_NEAT -> {
            // Hasif, Rayyan, Faizan: crisp athletic taper & sculpted textured top
            val cap = Path().apply {
                moveTo(center.x - headW * 0.92f, center.y - headH * 0.34f)
                cubicTo(
                    center.x - headW * 0.96f, topY + headH * 0.02f,
                    center.x - headW * 0.25f, topY - headH * 0.18f,
                    center.x + headW * 0.35f, topY - headH * 0.14f,
                )
                cubicTo(
                    center.x + headW * 0.96f, topY + headH * 0.02f,
                    center.x + headW * 0.98f, center.y - headH * 0.36f,
                    center.x + headW * 0.88f, center.y - headH * 0.32f,
                )
                quadraticTo(
                    center.x + faceShiftX * 0.22f, center.y - headH * 0.76f,
                    center.x - headW * 0.88f, center.y - headH * 0.34f,
                )
                close()
            }
            drawPath(
                path = cap,
                brush = Brush.verticalGradient(
                    colors = listOf(hi, hairColor, dark),
                    startY = topY - headH * 0.1f,
                    endY = center.y - headH * 0.32f,
                ),
            )
        }
    }
}
