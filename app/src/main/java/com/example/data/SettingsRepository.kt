package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.game.engine.AiDifficulty
import com.example.game.engine.GraphicsQuality
import com.example.game.engine.InputMappingConfig
import com.example.game.engine.InputPreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "mamsya_settings")

data class GameSettings(
    val playerAlias: String = "Shadow Champion",
    val sfxVolume: Float = 0.8f,
    val hapticsEnabled: Boolean = true,
    val screenShakeEnabled: Boolean = true,
    val controlScale: Float = 1.0f,
    val roundDurationSeconds: Int = 99,
    val aiDifficulty: AiDifficulty = AiDifficulty.KNIGHT,
    val graphicsQuality: GraphicsQuality = GraphicsQuality.HIGH,
    val highContrastHud: Boolean = false,
    val inputMapping: InputMappingConfig = InputMappingConfig(),
    val matchServerUrl: String = "",
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val PLAYER_ALIAS = stringPreferencesKey("player_alias")
        val SFX_VOLUME = floatPreferencesKey("sfx_volume")
        val HAPTICS = booleanPreferencesKey("haptics_enabled")
        val SCREEN_SHAKE = booleanPreferencesKey("screen_shake_enabled")
        val CONTROL_SCALE = floatPreferencesKey("control_scale")
        val ROUND_DURATION = intPreferencesKey("round_duration")
        val AI_DIFFICULTY = stringPreferencesKey("ai_difficulty")
        val GRAPHICS_QUALITY = stringPreferencesKey("graphics_quality")
        val HIGH_CONTRAST_HUD = booleanPreferencesKey("high_contrast_hud")
        val INPUT_PRESET = stringPreferencesKey("input_preset")
        val SWAP_TOUCH_SIDES = booleanPreferencesKey("swap_touch_sides")
        val KEY_BINDINGS_RAW = stringPreferencesKey("key_bindings_raw")
        val MATCH_SERVER_URL = stringPreferencesKey("match_server_url")
    }

    val settingsFlow: Flow<GameSettings> = context.settingsDataStore.data.map { prefs ->
        decodeSettings(prefs)
    }

    suspend fun updateSettings(transform: (GameSettings) -> GameSettings) {
        context.settingsDataStore.edit { prefs ->
            val next = transform(decodeSettings(prefs))
            prefs[Keys.PLAYER_ALIAS] = next.playerAlias.trim().take(24).ifEmpty { "Shadow Champion" }
            prefs[Keys.SFX_VOLUME] = next.sfxVolume.coerceIn(0f, 1f)
            prefs[Keys.HAPTICS] = next.hapticsEnabled
            prefs[Keys.SCREEN_SHAKE] = next.screenShakeEnabled
            prefs[Keys.CONTROL_SCALE] = next.controlScale.coerceIn(0.85f, 1.2f)
            prefs[Keys.ROUND_DURATION] = next.roundDurationSeconds
            prefs[Keys.AI_DIFFICULTY] = next.aiDifficulty.name
            prefs[Keys.GRAPHICS_QUALITY] = next.graphicsQuality.name
            prefs[Keys.HIGH_CONTRAST_HUD] = next.highContrastHud
            prefs[Keys.INPUT_PRESET] = next.inputMapping.preset.name
            prefs[Keys.SWAP_TOUCH_SIDES] = next.inputMapping.swapTouchSides
            prefs[Keys.KEY_BINDINGS_RAW] = next.inputMapping.serializeBindings()
            prefs[Keys.MATCH_SERVER_URL] = next.matchServerUrl.trim().take(200)
        }
    }

    private fun decodeSettings(prefs: Preferences): GameSettings {
        val diff = AiDifficulty.entries.firstOrNull { it.name == prefs[Keys.AI_DIFFICULTY] } ?: AiDifficulty.KNIGHT
        val gfx = GraphicsQuality.entries.firstOrNull { it.name == prefs[Keys.GRAPHICS_QUALITY] } ?: GraphicsQuality.HIGH
        val preset = InputPreset.entries.firstOrNull { it.name == prefs[Keys.INPUT_PRESET] } ?: InputPreset.CLASSIC_WASD
        val swapSides = prefs[Keys.SWAP_TOUCH_SIDES] ?: false
        val bindings = InputMappingConfig.deserializeBindings(prefs[Keys.KEY_BINDINGS_RAW] ?: "", preset)

        return GameSettings(
            playerAlias = prefs[Keys.PLAYER_ALIAS] ?: "Shadow Champion",
            sfxVolume = prefs[Keys.SFX_VOLUME] ?: 0.8f,
            hapticsEnabled = prefs[Keys.HAPTICS] ?: true,
            screenShakeEnabled = prefs[Keys.SCREEN_SHAKE] ?: true,
            controlScale = prefs[Keys.CONTROL_SCALE] ?: 1.0f,
            roundDurationSeconds = prefs[Keys.ROUND_DURATION] ?: 99,
            aiDifficulty = diff,
            graphicsQuality = gfx,
            highContrastHud = prefs[Keys.HIGH_CONTRAST_HUD] ?: false,
            inputMapping = InputMappingConfig(
                preset = preset,
                swapTouchSides = swapSides,
                keyBindings = bindings,
            ),
            matchServerUrl = prefs[Keys.MATCH_SERVER_URL] ?: "",
        )
    }
}
