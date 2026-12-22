package com.example.game.engine

import androidx.compose.ui.graphics.Color
import com.example.game.characters.FighterProfile

enum class FighterAction {
    IDLE,
    WALK_FORWARD,
    WALK_BACK,
    JUMP,
    DODGE,
    BLOCK,
    LIGHT_ATTACK,
    HEAVY_ATTACK,
    SPECIAL,
    ULTIMATE,
    HITSTUN,
    KNOCKDOWN,
    VICTORY,
}

enum class RoundPhase {
    ROUND_INTRO,
    FIGHTING,
    KO_BANNER,
    TIME_OVER,
    MATCH_OVER,
}

enum class AiDifficulty(val label: String, val reactionDelay: Float, val aggression: Float, val blockChance: Float) {
    NOVICE("NOVICE", 0.55f, 0.36f, 0.14f),
    KNIGHT("KNIGHT", 0.34f, 0.56f, 0.32f),
    OVERLORD("OVERLORD", 0.19f, 0.78f, 0.52f),
}

enum class CombatSoundEvent {
    LIGHT_SWING,
    HEAVY_HIT,
    LIGHT_HIT,
    BLOCK,
    SPECIAL_CAST,
    ULTIMATE_FLASH,
    KO_IMPACT,
    ROUND_START,
    JUMP,
    DODGE,
}

data class ControlInput(
    val moveLeft: Boolean = false,
    val moveRight: Boolean = false,
    val jump: Boolean = false,
    val dodge: Boolean = false,
    val block: Boolean = false,
    val light: Boolean = false,
    val heavy: Boolean = false,
    val special: Boolean = false,
    val ultimate: Boolean = false,
    val abilityIndex: Int? = null, // 0..3 for fighter's 4 unique special abilities
)

/**
 * Side-perspective 3D camera state shared between Arena3DRenderer and Fighter3DMeshRenderer.
 * All coordinates are normalized stage units (center X = 0.5, floor Y = 0).
 */
data class Camera3DState(
    val targetX: Float = 0.5f,
    val targetY: Float = 0.0f,
    val zoom: Float = 1.0f,
    val shakeX: Float = 0f,
    val shakeY: Float = 0f,
    val pitchDegrees: Float = 8f,
    val fovDistance: Float = 4.6f,
    val rollDegrees: Float = 0f,
)

/**
 * Non-graphic fantasy energy afterimage trail emitted during a dodge / evade dash.
 */
data class DodgeGhostFx(
    val id: Int,
    val x: Float,
    val y: Float,
    val color: Color,
    val life: Float,
    val maxLife: Float,
    val facing: Int,
)

data class FighterState(
    val profile: FighterProfile,
    val x: Float, // Normalized stage X: 0.09..0.91
    val y: Float = 0f, // Height above floor: 0 = ground, > 0 = airborne
    val vx: Float = 0f,
    val vy: Float = 0f,
    val facing: Int = 1, // +1 right, -1 left
    val health: Float = profile.maxHealth,
    val displayHealth: Float = profile.maxHealth,
    val energy: Float = 45f, // 0..100
    val action: FighterAction = FighterAction.IDLE,
    val actionTimer: Float = 0f,
    val actionDuration: Float = 0f,
    val hitApplied: Boolean = false,
    val hitFlashTimer: Float = 0f,
    val shieldActiveTimer: Float = 0f,
    val invulnerableTimer: Float = 0f,
    val dodgeCooldown: Float = 0f,
    val dodgeDirection: Int = 1,
    val activeAbilityIndex: Int? = null,
    val abilityCooldowns: List<Float> = listOf(0f, 0f, 0f, 0f),
    val comboCount: Int = 0,
    val comboResetTimer: Float = 0f,
    val roundsWon: Int = 0,
    val maxCombo: Int = 0,
    val totalDamageDealt: Int = 0,
    val animTime: Float = 0f,
) {
    val isAlive: Boolean get() = health > 0f
    val isInvulnerable: Boolean get() = invulnerableTimer > 0f
    val isBusy: Boolean
        get() = action == FighterAction.LIGHT_ATTACK ||
            action == FighterAction.HEAVY_ATTACK ||
            action == FighterAction.SPECIAL ||
            action == FighterAction.ULTIMATE ||
            action == FighterAction.DODGE ||
            action == FighterAction.HITSTUN ||
            action == FighterAction.KNOCKDOWN
}

data class Projectile(
    val id: Int,
    val ownerIndex: Int, // 0 = P1, 1 = P2
    val x: Float,
    val y: Float,
    val vx: Float,
    val damage: Float,
    val color: Color,
    val radius: Float,
    val life: Float = 1.9f,
)

/**
 * Non-graphic fantasy energy pillar or shockwave ring VFX rendered on BattleScreen.
 */
data class EnergyBeamFx(
    val id: Int,
    val x: Float,
    val color: Color,
    val secondaryColor: Color,
    val life: Float,
    val maxLife: Float,
    val widthRatio: Float = 0.08f,
)

data class Particle(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val size: Float,
    val color: Color,
    val life: Float,
    val maxLife: Float,
)

data class DamagePopup(
    val id: Int,
    val x: Float,
    val y: Float,
    val text: String,
    val color: Color,
    val life: Float,
    val maxLife: Float,
    val isBig: Boolean = false,
)

data class MatchState(
    val p1: FighterState,
    val p2: FighterState,
    val camera: Camera3DState = Camera3DState(),
    val roundNumber: Int = 1,
    val roundTimeRemaining: Float = 99f,
    val phase: RoundPhase = RoundPhase.ROUND_INTRO,
    val phaseTimer: Float = 1.6f,
    val winnerIndex: Int? = null,
    val lastRoundWinnerText: String = "",
    val projectiles: List<Projectile> = emptyList(),
    val energyBeams: List<EnergyBeamFx> = emptyList(),
    val dodgeGhosts: List<DodgeGhostFx> = emptyList(),
    val particles: List<Particle> = emptyList(),
    val popups: List<DamagePopup> = emptyList(),
    val hitstopTimer: Float = 0f,
    val screenShake: Float = 0f,
    val flashAlpha: Float = 0f,
    val flashColor: Color = Color(0xFFFFD66B),
    val nextEntityId: Int = 1,
    val pendingEvents: List<CombatSoundEvent> = emptyList(),
    val elapsedTime: Float = 0f,
)

data class MatchResultSummary(
    val winnerIndex: Int, // 0 = P1, 1 = P2
    val p1FighterId: String,
    val p2FighterId: String,
    val opponentName: String,
    val arenaId: String,
    val roundsWonP1: Int,
    val roundsWonP2: Int,
    val maxComboP1: Int,
    val damageDealtP1: Int,
    val damageDealtP2: Int,
    val finalTimeRemaining: Int,
    val isOnlineMatch: Boolean,
    val isTraining: Boolean,
    val serverVerified: Boolean = false,
    val forfeit: Boolean = false,
)
