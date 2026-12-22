package com.example.game.engine

import android.view.KeyEvent
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue

/**
 * All bindable player combat & navigation actions.
 */
enum class GameInputAction(val label: String, val shortHint: String) {
    MOVE_LEFT("Move Left", "LEFT"),
    MOVE_RIGHT("Move Right", "RIGHT"),
    JUMP("Jump", "JUMP"),
    DODGE("Dodge / Evade", "DODGE"),
    BLOCK("Guard / Block", "GUARD"),
    LIGHT_ATTACK("Light Attack", "LIGHT"),
    HEAVY_ATTACK("Heavy Attack", "HEAVY"),
    ABILITY_1("Special 1", "SP1"),
    ABILITY_2("Special 2", "SP2"),
    ABILITY_3("Special 3", "SP3"),
    ABILITY_4("Ultimate", "ULT"),
    PAUSE("Pause", "PAUSE"),
}

enum class InputPreset(val label: String) {
    CLASSIC_WASD("WASD + JKL"),
    ARROW_FIGHTER("Arrows + ZXC"),
}

/**
 * Configurable input mapping saved in DataStore.
 * Supports hardware keyboard rebinding AND swapping left/right touch control zones.
 */
data class InputMappingConfig(
    val preset: InputPreset = InputPreset.CLASSIC_WASD,
    val swapTouchSides: Boolean = false,
    val keyBindings: Map<GameInputAction, Int> = defaultBindings(InputPreset.CLASSIC_WASD),
) {
    fun keyCodeFor(action: GameInputAction): Int =
        keyBindings[action] ?: defaultBindings(preset)[action] ?: KeyEvent.KEYCODE_UNKNOWN

    fun keyLabelFor(action: GameInputAction): String = keyCodeToReadableLabel(keyCodeFor(action))

    fun withBinding(action: GameInputAction, keyCode: Int): InputMappingConfig {
        val updated = keyBindings.toMutableMap()
        // Prevent duplicate binding collisions by clearing the previous owner
        updated.entries.firstOrNull { it.value == keyCode && it.key != action }?.let { conflict ->
            updated.remove(conflict.key)
        }
        updated[action] = keyCode
        return copy(keyBindings = updated)
    }

    fun serializeBindings(): String =
        keyBindings.entries.joinToString(",") { "${it.key.name}:${it.value}" }

    companion object {
        fun defaultBindings(preset: InputPreset): Map<GameInputAction, Int> = when (preset) {
            InputPreset.CLASSIC_WASD -> mapOf(
                GameInputAction.MOVE_LEFT to KeyEvent.KEYCODE_A,
                GameInputAction.MOVE_RIGHT to KeyEvent.KEYCODE_D,
                GameInputAction.JUMP to KeyEvent.KEYCODE_W,
                GameInputAction.DODGE to KeyEvent.KEYCODE_SHIFT_LEFT,
                GameInputAction.BLOCK to KeyEvent.KEYCODE_S,
                GameInputAction.LIGHT_ATTACK to KeyEvent.KEYCODE_J,
                GameInputAction.HEAVY_ATTACK to KeyEvent.KEYCODE_K,
                GameInputAction.ABILITY_1 to KeyEvent.KEYCODE_U,
                GameInputAction.ABILITY_2 to KeyEvent.KEYCODE_I,
                GameInputAction.ABILITY_3 to KeyEvent.KEYCODE_O,
                GameInputAction.ABILITY_4 to KeyEvent.KEYCODE_L,
                GameInputAction.PAUSE to KeyEvent.KEYCODE_ESCAPE,
            )
            InputPreset.ARROW_FIGHTER -> mapOf(
                GameInputAction.MOVE_LEFT to KeyEvent.KEYCODE_DPAD_LEFT,
                GameInputAction.MOVE_RIGHT to KeyEvent.KEYCODE_DPAD_RIGHT,
                GameInputAction.JUMP to KeyEvent.KEYCODE_DPAD_UP,
                GameInputAction.DODGE to KeyEvent.KEYCODE_SPACE,
                GameInputAction.BLOCK to KeyEvent.KEYCODE_DPAD_DOWN,
                GameInputAction.LIGHT_ATTACK to KeyEvent.KEYCODE_Z,
                GameInputAction.HEAVY_ATTACK to KeyEvent.KEYCODE_X,
                GameInputAction.ABILITY_1 to KeyEvent.KEYCODE_C,
                GameInputAction.ABILITY_2 to KeyEvent.KEYCODE_V,
                GameInputAction.ABILITY_3 to KeyEvent.KEYCODE_B,
                GameInputAction.ABILITY_4 to KeyEvent.KEYCODE_N,
                GameInputAction.PAUSE to KeyEvent.KEYCODE_ESCAPE,
            )
        }

        fun deserializeBindings(raw: String, fallbackPreset: InputPreset): Map<GameInputAction, Int> {
            if (raw.isBlank()) return defaultBindings(fallbackPreset)
            val result = defaultBindings(fallbackPreset).toMutableMap()
            raw.split(",").forEach { pair ->
                val parts = pair.split(":")
                if (parts.size == 2) {
                    val action = GameInputAction.entries.firstOrNull { it.name == parts[0] }
                    val code = parts[1].toIntOrNull()
                    if (action != null && code != null && code != KeyEvent.KEYCODE_UNKNOWN) {
                        result[action] = code
                    }
                }
            }
            return result
        }

        fun keyCodeToReadableLabel(keyCode: Int): String = when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> "←"
            KeyEvent.KEYCODE_DPAD_RIGHT -> "→"
            KeyEvent.KEYCODE_DPAD_UP -> "↑"
            KeyEvent.KEYCODE_DPAD_DOWN -> "↓"
            KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT -> "SHIFT"
            KeyEvent.KEYCODE_SPACE -> "SPACE"
            KeyEvent.KEYCODE_ESCAPE -> "ESC"
            KeyEvent.KEYCODE_ENTER -> "ENTER"
            else -> KeyEvent.keyCodeToString(keyCode).removePrefix("KEYCODE_").take(6)
        }
    }
}

/**
 * Thread-safe, zero-allocation runtime input buffer decoupling touch & keyboard events
 * from the fixed-timestep game loop.
 */
class InputMapper(initialConfig: InputMappingConfig = InputMappingConfig()) {
    @Volatile var config: InputMappingConfig = initialConfig
    var onPauseRequested: (() -> Unit)? = null

    private val heldActions = ConcurrentHashMap<GameInputAction, Boolean>()
    private val queuedOneShots = ConcurrentLinkedQueue<GameInputAction>()

    fun setActionHeld(action: GameInputAction, held: Boolean) {
        heldActions[action] = held
    }

    fun triggerAction(action: GameInputAction) {
        if (action == GameInputAction.PAUSE) {
            onPauseRequested?.invoke()
            return
        }
        queuedOneShots.offer(action)
    }

    fun clearAll() {
        heldActions.clear()
        queuedOneShots.clear()
    }

    fun handleKeyDown(keyCode: Int, repeatCount: Int): Boolean {
        val action = config.keyBindings.entries.firstOrNull { it.value == keyCode }?.key ?: return false
        when (action) {
            GameInputAction.MOVE_LEFT,
            GameInputAction.MOVE_RIGHT,
            GameInputAction.BLOCK -> setActionHeld(action, true)
            else -> if (repeatCount == 0) triggerAction(action)
        }
        return true
    }

    fun handleKeyUp(keyCode: Int): Boolean {
        val action = config.keyBindings.entries.firstOrNull { it.value == keyCode }?.key ?: return false
        if (action == GameInputAction.MOVE_LEFT ||
            action == GameInputAction.MOVE_RIGHT ||
            action == GameInputAction.BLOCK
        ) {
            setActionHeld(action, false)
        }
        return true
    }

    fun consumeControlInput(): ControlInput {
        var jump = false
        var dodge = false
        var light = false
        var heavy = false
        var abilityIdx: Int? = null

        while (true) {
            val next = queuedOneShots.poll() ?: break
            when (next) {
                GameInputAction.JUMP -> jump = true
                GameInputAction.DODGE -> dodge = true
                GameInputAction.LIGHT_ATTACK -> light = true
                GameInputAction.HEAVY_ATTACK -> heavy = true
                GameInputAction.ABILITY_1 -> abilityIdx = 0
                GameInputAction.ABILITY_2 -> abilityIdx = 1
                GameInputAction.ABILITY_3 -> abilityIdx = 2
                GameInputAction.ABILITY_4 -> abilityIdx = 3
                else -> Unit
            }
        }

        return ControlInput(
            moveLeft = heldActions[GameInputAction.MOVE_LEFT] == true,
            moveRight = heldActions[GameInputAction.MOVE_RIGHT] == true,
            block = heldActions[GameInputAction.BLOCK] == true,
            jump = jump,
            dodge = dodge,
            light = light,
            heavy = heavy,
            abilityIndex = abilityIdx,
        )
    }
}
