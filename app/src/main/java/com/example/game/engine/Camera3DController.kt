package com.example.game.engine

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * Dynamic side-perspective 3D camera controller.
 * Smoothly frames both fighters, zooms based on separation distance, subtly follows jumps,
 * adds cinematic breathing drift, intro dolly-in, and dutch-tilt emphasis during Ultimates/KO,
 * and folds screen-shake energy directly into the view offset.
 */
object Camera3DController {
    private const val MIN_ZOOM = 0.94f
    private const val MAX_ZOOM = 1.24f
    private const val PAN_LIMIT = 0.14f

    fun update(
        current: Camera3DState,
        p1: FighterState,
        p2: FighterState,
        screenShake: Float,
        dt: Float,
        elapsedTime: Float,
        phase: RoundPhase = RoundPhase.FIGHTING,
    ): Camera3DState {
        val midX = ((p1.x + p2.x) * 0.5f).coerceIn(0.5f - PAN_LIMIT, 0.5f + PAN_LIMIT)
        val separation = abs(p2.x - p1.x)

        val p1Ult = p1.action == FighterAction.ULTIMATE
        val p2Ult = p2.action == FighterAction.ULTIMATE
        val p1Spec = p1.action == FighterAction.SPECIAL
        val p2Spec = p2.action == FighterAction.SPECIAL

        // Subtle console-style handheld camera breathing drift
        val breathX = sin(elapsedTime * 0.72f) * 0.0045f
        val breathY = cos(elapsedTime * 0.54f) * 0.003f

        // Closer duel => tighter dramatic zoom; far apart => wider arena view
        val baseZoom = (1.30f - separation * 0.62f).coerceIn(MIN_ZOOM, MAX_ZOOM)
        val zoomTarget = when {
            p1Ult || p2Ult -> (baseZoom + 0.14f).coerceAtMost(1.36f)
            phase == RoundPhase.KO_BANNER || phase == RoundPhase.MATCH_OVER -> (baseZoom + 0.10f).coerceAtMost(1.30f)
            phase == RoundPhase.ROUND_INTRO -> (baseZoom - 0.04f).coerceAtLeast(0.92f)
            p1Spec || p2Spec -> (baseZoom + 0.04f).coerceAtMost(1.28f)
            else -> baseZoom
        }

        val targetFocusX = when {
            p1Ult && !p2Ult -> ((p1.x * 0.68f + p2.x * 0.32f)).coerceIn(0.5f - PAN_LIMIT, 0.5f + PAN_LIMIT)
            p2Ult && !p1Ult -> ((p2.x * 0.68f + p1.x * 0.32f)).coerceIn(0.5f - PAN_LIMIT, 0.5f + PAN_LIMIT)
            else -> midX
        } + breathX

        val heightTarget = (maxOf(p1.y, p2.y) * 0.24f).coerceIn(0f, 0.12f) + breathY

        val rollTarget = when {
            p1Ult && !p2Ult -> -2.2f
            p2Ult && !p1Ult -> 2.2f
            phase == RoundPhase.KO_BANNER -> if (p1.health >= p2.health) -1.6f else 1.6f
            else -> sin(elapsedTime * 0.41f) * 0.25f
        }

        // Frame-rate independent exponential smoothing
        val smooth = 1f - exp(-7.5f * dt)
        val rollSmooth = 1f - exp(-5.2f * dt)
        val nextX = current.targetX + (targetFocusX - current.targetX) * smooth
        val nextY = current.targetY + (heightTarget - current.targetY) * smooth
        val nextZoom = current.zoom + (zoomTarget - current.zoom) * smooth
        val nextRoll = current.rollDegrees + (rollTarget - current.rollDegrees) * rollSmooth

        // Deterministic high-frequency shake wave (stable without allocations)
        val shakeMag = screenShake.coerceAtLeast(0f)
        val sx = if (shakeMag > 0.1f) sin(elapsedTime * 79f) * shakeMag else 0f
        val sy = if (shakeMag > 0.1f) cos(elapsedTime * 97f) * shakeMag * 0.7f else 0f

        return current.copy(
            targetX = nextX,
            targetY = nextY,
            zoom = nextZoom,
            shakeX = sx,
            shakeY = sy,
            rollDegrees = nextRoll,
        )
    }
}
