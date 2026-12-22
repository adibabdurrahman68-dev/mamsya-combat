package com.example.network

import androidx.compose.ui.graphics.Color
import com.example.game.characters.FighterRoster
import com.example.game.engine.Camera3DController
import com.example.game.engine.Camera3DState
import com.example.game.engine.CollisionSystem
import com.example.game.engine.FighterAction
import com.example.game.engine.MatchState
import kotlin.math.abs
import kotlin.math.exp

private data class PendingMoveSample(
    val seq: Int,
    val moveDir: Float,
    val dt: Float,
)

/**
 * Interpolates 20 Hz server-authoritative snapshots smoothly to display frame rate (60+ FPS)
 * and applies bounded horizontal prediction ONLY to the local player's slot.
 * Health, damage, cooldowns, energy, and round outcomes always come strictly from the server.
 */
class SnapshotInterpolator {
    private var prevSnapshot: NetMatchSnapshot? = null
    private var currSnapshot: NetMatchSnapshot? = null
    private var prevArrivalNanos: Long = 0L
    private var currArrivalNanos: Long = 0L

    private var p1DisplayHealth: Float = 1000f
    private var p2DisplayHealth: Float = 1000f
    private var cameraState: Camera3DState = Camera3DState()
    private var elapsedTime: Float = 0f
    private var lastFrameNanos: Long = 0L

    private val pendingMoves = ArrayDeque<PendingMoveSample>()
    private var predictedOffsetX: Float = 0f
    private var lastLocalSlot: Int = 0

    @Synchronized
    fun reset() {
        prevSnapshot = null
        currSnapshot = null
        prevArrivalNanos = 0L
        currArrivalNanos = 0L
        pendingMoves.clear()
        predictedOffsetX = 0f
        cameraState = Camera3DState()
        elapsedTime = 0f
        lastFrameNanos = 0L
    }

    @Synchronized
    fun pushSnapshot(snapshot: NetMatchSnapshot, localSlot: Int, nowNanos: Long = System.nanoTime()) {
        if (prevSnapshot == null) {
            prevSnapshot = snapshot
            prevArrivalNanos = nowNanos
            p1DisplayHealth = snapshot.p1.maxHealth
            p2DisplayHealth = snapshot.p2.maxHealth
        } else {
            prevSnapshot = currSnapshot
            prevArrivalNanos = currArrivalNanos
        }
        currSnapshot = snapshot
        currArrivalNanos = nowNanos
        lastLocalSlot = localSlot

        // Reconcile bounded prediction buffer against authoritative lastAckSeq
        val ackSeq = if (localSlot == 1) snapshot.p2.lastAckSeq else snapshot.p1.lastAckSeq
        while (pendingMoves.isNotEmpty() && pendingMoves.first().seq <= ackSeq) {
            pendingMoves.removeFirst()
        }
        val moveSpeed = FighterRoster.byId(
            if (localSlot == 1) snapshot.p2.fighterId else snapshot.p1.fighterId
        ).moveSpeed
        val rawOffset = pendingMoves.sumOf { (it.moveDir * moveSpeed * it.dt).toDouble() }.toFloat()
        predictedOffsetX = rawOffset.coerceIn(-MAX_PREDICTION_OFFSET, MAX_PREDICTION_OFFSET)
    }

    @Synchronized
    fun recordLocalMoveInput(seq: Int, moveLeft: Boolean, moveRight: Boolean, dt: Float) {
        val dir = (if (moveRight) 1f else 0f) - (if (moveLeft) 1f else 0f)
        if (dir == 0f) return
        if (pendingMoves.size > 24) pendingMoves.removeFirst()
        pendingMoves.addLast(PendingMoveSample(seq, dir, dt.coerceIn(0.01f, 0.05f)))
    }

    @Synchronized
    fun buildFrameState(nowNanos: Long, localSlot: Int): MatchState? {
        val curr = currSnapshot ?: return null
        val prev = prevSnapshot ?: curr

        val dt = if (lastFrameNanos == 0L) 1f / 60f else ((nowNanos - lastFrameNanos) / 1e9f).coerceIn(0.001f, 0.05f)
        lastFrameNanos = nowNanos
        elapsedTime += dt

        val intervalNanos = (currArrivalNanos - prevArrivalNanos).coerceIn(25_000_000L, 120_000_000L)
        val alpha = ((nowNanos - currArrivalNanos).toFloat() / intervalNanos.toFloat()).coerceIn(0f, 1.0f)

        // Smooth decay on trailing HP bar for crisp fighting-game impact feel
        p1DisplayHealth = if (curr.p1.health < p1DisplayHealth) {
            p1DisplayHealth + (curr.p1.health - p1DisplayHealth) * (1f - exp(-4.8f * dt))
        } else {
            curr.p1.health
        }
        p2DisplayHealth = if (curr.p2.health < p2DisplayHealth) {
            p2DisplayHealth + (curr.p2.health - p2DisplayHealth) * (1f - exp(-4.8f * dt))
        } else {
            curr.p2.health
        }

        // Prevent rubber-banding across round resets
        val sameRound = prev.roundNumber == curr.roundNumber
        val p1InterpX = if (sameRound && abs(curr.p1.x - prev.p1.x) < 0.25f) {
            prev.p1.x + (curr.p1.x - prev.p1.x) * alpha
        } else curr.p1.x
        val p1InterpY = if (sameRound) prev.p1.y + (curr.p1.y - prev.p1.y) * alpha else curr.p1.y

        val p2InterpX = if (sameRound && abs(curr.p2.x - prev.p2.x) < 0.25f) {
            prev.p2.x + (curr.p2.x - prev.p2.x) * alpha
        } else curr.p2.x
        val p2InterpY = if (sameRound) prev.p2.y + (curr.p2.y - prev.p2.y) * alpha else curr.p2.y

        val activePred = if (curr.phase == com.example.game.engine.RoundPhase.FIGHTING) predictedOffsetX else 0f
        val p1CanPred = localSlot == 0 && !isLockedAction(curr.p1.action)
        val p2CanPred = localSlot == 1 && !isLockedAction(curr.p2.action)

        val p1State = curr.p1.toFighterState(
            displayHealth = p1DisplayHealth,
            animTime = elapsedTime,
            predictedX = CollisionSystem.clampToArena(p1InterpX + (if (p1CanPred) activePred else 0f)),
        ).copy(y = p1InterpY)

        val p2State = curr.p2.toFighterState(
            displayHealth = p2DisplayHealth,
            animTime = elapsedTime,
            predictedX = CollisionSystem.clampToArena(p2InterpX + (if (p2CanPred) activePred else 0f)),
        ).copy(y = p2InterpY)

        val (projs, beams) = curr.toVisualEntities(
            p1Color = p1State.profile.accentColor,
            p2Color = p2State.profile.accentColor,
        )

        val shake = when {
            curr.p1.hitFlashTimer > 0.08f || curr.p2.hitFlashTimer > 0.08f -> 7.5f
            curr.phase == com.example.game.engine.RoundPhase.KO_BANNER && curr.phaseTimer > 1.4f -> 12f
            else -> 0f
        }
        cameraState = Camera3DController.update(
            current = cameraState,
            p1 = p1State,
            p2 = p2State,
            screenShake = shake,
            dt = dt,
            elapsedTime = elapsedTime,
            phase = curr.phase,
        )

        val flashAlpha = when {
            curr.p1.action == FighterAction.ULTIMATE || curr.p2.action == FighterAction.ULTIMATE -> 0.25f
            curr.p1.hitFlashTimer > 0.1f || curr.p2.hitFlashTimer > 0.1f -> 0.14f
            else -> 0f
        }

        return MatchState(
            p1 = p1State,
            p2 = p2State,
            camera = cameraState,
            roundNumber = curr.roundNumber,
            roundTimeRemaining = curr.roundTimeRemaining,
            phase = curr.phase,
            phaseTimer = curr.phaseTimer,
            winnerIndex = curr.winnerSlot,
            lastRoundWinnerText = curr.lastRoundWinnerText,
            projectiles = projs,
            energyBeams = beams,
            flashAlpha = flashAlpha,
            flashColor = Color(0xFFFFD66B),
            elapsedTime = elapsedTime,
        )
    }

    private fun isLockedAction(action: FighterAction): Boolean {
        return action == FighterAction.HITSTUN ||
            action == FighterAction.KNOCKDOWN ||
            action == FighterAction.BLOCK ||
            action == FighterAction.VICTORY
    }

    private companion object {
        const val MAX_PREDICTION_OFFSET = 0.055f
    }
}
