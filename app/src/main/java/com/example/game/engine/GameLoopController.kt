package com.example.game.engine

import com.example.game.characters.FighterProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Decoupled fixed-timestep simulation loop controller.
 * Keeps game physics, collision, AI, camera smoothing, and delta-time accumulation
 * cleanly separated from Jetpack Compose UI rendering.
 */
class GameLoopController(
    private val engine: CombatEngine,
    val inputMapper: InputMapper,
    private val p1Profile: FighterProfile,
    private val p2Profile: FighterProfile,
    private val onSoundEvent: (CombatSoundEvent) -> Unit = {},
    private val onMatchOver: (MatchState) -> Unit = {},
) {
    private val _matchState = MutableStateFlow(engine.createInitialMatch(p1Profile, p2Profile))
    val matchState: StateFlow<MatchState> = _matchState.asStateFlow()

    @Volatile private var paused: Boolean = false
    private var accumulator: Float = 0f
    private var matchReported: Boolean = false
    private var lastFrameNanos: Long = 0L

    fun isPaused(): Boolean = paused

    fun setPaused(value: Boolean) {
        paused = value
        if (value) {
            inputMapper.clearAll()
            lastFrameNanos = 0L
        }
    }

    fun restart() {
        accumulator = 0f
        lastFrameNanos = 0L
        matchReported = false
        inputMapper.clearAll()
        _matchState.value = engine.createInitialMatch(p1Profile, p2Profile)
        paused = false
    }

    /**
     * Advances simulation deterministically using a fixed-timestep accumulator (60 Hz)
     * with clamped delta time so movement stays identical across 30Hz, 60Hz, 90Hz, and 120Hz displays.
     */
    fun onDisplayFrame(frameNanos: Long) {
        if (paused) return
        if (lastFrameNanos == 0L) {
            lastFrameNanos = frameNanos
            return
        }
        val rawDt = ((frameNanos - lastFrameNanos) / 1_000_000_000.0).toFloat()
        lastFrameNanos = frameNanos

        // Clamp delta time to avoid spiral of death on background pauses or lag spikes
        val clampedDt = rawDt.coerceIn(0f, MAX_FRAME_DT)
        accumulator += clampedDt

        var state = _matchState.value
        val collectedEvents = mutableListOf<CombatSoundEvent>()
        var steps = 0

        while (accumulator >= FIXED_DT && steps < MAX_STEPS_PER_FRAME) {
            val input = inputMapper.consumeControlInput()
            state = engine.step(state, FIXED_DT, input)
            if (state.pendingEvents.isNotEmpty()) {
                collectedEvents.addAll(state.pendingEvents)
            }
            accumulator -= FIXED_DT
            steps++
        }

        // Prevent runaway backlog on slow devices
        if (steps >= MAX_STEPS_PER_FRAME) {
            accumulator = 0f
        }

        if (steps > 0) {
            _matchState.value = state
            collectedEvents.forEach(onSoundEvent)

            if (state.phase == RoundPhase.MATCH_OVER && !matchReported) {
                matchReported = true
                onMatchOver(state)
            }
        }
    }

    companion object {
        const val FIXED_DT: Float = 1f / 60f
        private const val MAX_FRAME_DT: Float = 0.05f
        private const val MAX_STEPS_PER_FRAME: Int = 4
    }
}
