package com.example.game.engine

import kotlin.math.abs

/**
 * Axis-aligned bounding volume in normalized 2.5D stage space (x: 0..1, y: height >= 0).
 * Used cleanly across fighter pushboxes, hurtboxes, melee hitboxes, and projectiles.
 */
data class BoundingBox25D(
    val left: Float,
    val right: Float,
    val bottom: Float,
    val top: Float,
) {
    fun intersects(other: BoundingBox25D): Boolean =
        left <= other.right &&
            right >= other.left &&
            bottom <= other.top &&
            top >= other.bottom
}

/**
 * Dedicated collision detection & arena boundary enforcement module.
 * Ensures fighters never clip through each other or escape the 3D arena walls.
 */
object CollisionSystem {
    const val STAGE_MIN_X = 0.09f
    const val STAGE_MAX_X = 0.91f
    private const val FIGHTER_HALF_WIDTH = 0.044f
    private const val PUSH_MIN_SEPARATION = FIGHTER_HALF_WIDTH * 2f

    fun clampToArena(x: Float): Float = x.coerceIn(STAGE_MIN_X, STAGE_MAX_X)

    fun distanceToNearestWall(x: Float): Float = minOf(x - STAGE_MIN_X, STAGE_MAX_X - x)

    fun computeHurtbox(fighter: FighterState): BoundingBox25D {
        val height = if (fighter.action == FighterAction.DODGE || fighter.action == FighterAction.KNOCKDOWN) {
            0.22f
        } else {
            0.34f * fighter.profile.appearance.proportions.heightScale
        }
        val halfW = FIGHTER_HALF_WIDTH * fighter.profile.appearance.proportions.torsoWidth
        return BoundingBox25D(
            left = fighter.x - halfW,
            right = fighter.x + halfW,
            bottom = fighter.y,
            top = fighter.y + height,
        )
    }

    fun computeMeleeHitbox(attacker: FighterState): BoundingBox25D? {
        val range = when (attacker.action) {
            FighterAction.LIGHT_ATTACK -> attacker.profile.lightRange
            FighterAction.HEAVY_ATTACK -> attacker.profile.heavyRange
            FighterAction.ULTIMATE -> attacker.profile.abilities.getOrNull(3)?.range ?: 0.90f
            else -> return null
        }
        val topY = attacker.y + 0.32f
        return if (attacker.action == FighterAction.ULTIMATE) {
            BoundingBox25D(
                left = attacker.x - range,
                right = attacker.x + range,
                bottom = 0f,
                top = 1.2f,
            )
        } else if (attacker.facing >= 0) {
            BoundingBox25D(
                left = attacker.x - 0.02f,
                right = attacker.x + range,
                bottom = attacker.y - 0.04f,
                top = topY,
            )
        } else {
            BoundingBox25D(
                left = attacker.x - range,
                right = attacker.x + 0.02f,
                bottom = attacker.y - 0.04f,
                top = topY,
            )
        }
    }

    fun computeProjectileBox(projectile: Projectile): BoundingBox25D {
        val r = 0.036f
        return BoundingBox25D(
            left = projectile.x - r,
            right = projectile.x + r,
            bottom = projectile.y - r,
            top = projectile.y + r,
        )
    }

    fun checkMeleeHit(attacker: FighterState, defender: FighterState): Boolean {
        if (!defender.isAlive || defender.isInvulnerable) return false
        val hitbox = computeMeleeHitbox(attacker) ?: return false
        val hurtbox = computeHurtbox(defender)
        return hitbox.intersects(hurtbox)
    }

    fun checkProjectileHit(projectile: Projectile, defender: FighterState): Boolean {
        if (!defender.isAlive || defender.isInvulnerable) return false
        return computeProjectileBox(projectile).intersects(computeHurtbox(defender))
    }

    /**
     * Resolves soft pushbox collision between both fighters while respecting hard arena bounds.
     * Dodging fighters may pass slightly closer for crisp evasive crossovers.
     */
    fun resolveFighterSeparation(p1: FighterState, p2: FighterState): Pair<FighterState, FighterState> {
        val isDodging = p1.action == FighterAction.DODGE || p2.action == FighterAction.DODGE
        val minSep = if (isDodging) PUSH_MIN_SEPARATION * 0.45f else PUSH_MIN_SEPARATION
        val dx = abs(p2.x - p1.x)
        val dy = abs(p1.y - p2.y)
        if (dx >= minSep || dy >= 0.16f) {
            return p1.copy(x = clampToArena(p1.x)) to p2.copy(x = clampToArena(p2.x))
        }

        val overlap = (minSep - dx) * 0.5f
        val dir = if (p1.x <= p2.x) 1f else -1f
        var nextP1X = clampToArena(p1.x - dir * overlap)
        var nextP2X = clampToArena(p2.x + dir * overlap)

        // If one fighter is pinned against an arena wall, push the other out cleanly
        val remaining = minSep - abs(nextP2X - nextP1X)
        if (remaining > 0.001f) {
            if (nextP1X <= STAGE_MIN_X + 0.002f) {
                nextP2X = clampToArena(nextP2X + remaining)
            } else if (nextP2X >= STAGE_MAX_X - 0.002f) {
                nextP1X = clampToArena(nextP1X - remaining)
            }
        }
        return p1.copy(x = nextP1X) to p2.copy(x = nextP2X)
    }
}
