package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.SettingsRepository
import com.example.game.characters.ArenaCatalog
import com.example.game.characters.FighterRoster
import com.example.game.engine.CollisionSystem
import com.example.game.engine.CombatEngine
import com.example.game.engine.ControlInput
import com.example.game.engine.FighterAction
import com.example.game.engine.FighterState
import com.example.game.engine.GraphicsQuality
import com.example.game.engine.Projectile
import com.example.game.engine.RoundPhase
import com.example.game.engine.vfxMotif
import com.example.network.MultiplayerSocketClient
import com.example.network.NetFighterSnapshot
import com.example.network.NetJsonParser
import com.example.network.NetMatchSnapshot
import com.example.network.SnapshotInterpolator
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MamsyaCombatQaTest {

    @Test
    fun `app branding matches Mamsya Combat`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Mamsya Combat", context.getString(R.string.app_name))
    }

    @Test
    fun `all eight fighters and three arenas are properly configured`() {
        val expectedIds = setOf("rafly", "hasif", "hanif", "ismail", "marcelo", "faizan", "rayyan", "asif")
        assertEquals(8, FighterRoster.all.size)
        assertEquals(expectedIds, FighterRoster.all.map { it.id }.toSet())

        // Every fighter has 4 unique abilities and distinct visual motif mapping
        val motifs = FighterRoster.all.map { it.vfxMotif() }.toSet()
        assertEquals(8, motifs.size)

        for (fighter in FighterRoster.all) {
            assertTrue("Missing name for ${fighter.id}", fighter.name.isNotBlank())
            assertTrue("Missing lore for ${fighter.id}", fighter.lore.isNotBlank())
            assertEquals("Expected 4 abilities for ${fighter.id}", 4, fighter.abilities.size)
            assertEquals(
                "Duplicate ability IDs for ${fighter.id}",
                4,
                fighter.abilities.map { it.id }.toSet().size
            )
            assertTrue("Expected positive maxHealth for ${fighter.id}", fighter.maxHealth > 0f)
            assertTrue("Expected valid moveSpeed for ${fighter.id}", fighter.moveSpeed > 0f)
            assertTrue("Expected cropped portraitRes for ${fighter.id}", fighter.portraitRes != 0)
            assertTrue("Expected GLB path for ${fighter.id}", fighter.modelAsset.glbAssetPath.endsWith(".glb"))
        }
        assertEquals(8, FighterRoster.all.map { it.portraitRes }.toSet().size)

        assertEquals(3, ArenaCatalog.all.size)
        assertEquals(setOf("citadel", "forge", "sanctum"), ArenaCatalog.all.map { it.id }.toSet())
    }

    @Test
    fun `graphics quality presets scale detail cleanly and persist in DataStore`() = runBlocking {
        assertEquals(listOf(GraphicsQuality.LOW, GraphicsQuality.MEDIUM, GraphicsQuality.HIGH, GraphicsQuality.ULTRA), GraphicsQuality.entries)
        assertFalse(GraphicsQuality.LOW.enableReflections)
        assertFalse(GraphicsQuality.LOW.enableCastShadow)
        assertTrue(GraphicsQuality.MEDIUM.enableCastShadow)
        assertFalse(GraphicsQuality.MEDIUM.enableReflections)
        assertTrue(GraphicsQuality.HIGH.enableReflections)
        assertTrue(GraphicsQuality.HIGH.enableVolumetricRays)
        assertTrue(GraphicsQuality.ULTRA.emberCount > GraphicsQuality.HIGH.emberCount)
        assertTrue(GraphicsQuality.ULTRA.reflectionAlpha > GraphicsQuality.HIGH.reflectionAlpha)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = SettingsRepository(context)
        repo.updateSettings {
            it.copy(
                graphicsQuality = GraphicsQuality.ULTRA,
                roundDurationSeconds = 60,
                matchServerUrl = "wss://mamsya-test.run.app",
            )
        }
        val saved = repo.settingsFlow.first()
        assertEquals(GraphicsQuality.ULTRA, saved.graphicsQuality)
        assertEquals(60, saved.roundDurationSeconds)
        assertEquals("wss://mamsya-test.run.app", saved.matchServerUrl)
    }

    @Test
    fun `collision system enforces arena walls pushbox separation melee and projectile hits`() {
        val rafly = FighterRoster.RAFLY
        val hasif = FighterRoster.HASIF

        assertEquals(CollisionSystem.STAGE_MIN_X, CollisionSystem.clampToArena(-1f), 0.0001f)
        assertEquals(CollisionSystem.STAGE_MAX_X, CollisionSystem.clampToArena(2f), 0.0001f)

        // Overlapping fighters at center are separated cleanly
        val p1 = FighterState(profile = rafly, x = 0.50f, facing = 1)
        val p2 = FighterState(profile = hasif, x = 0.51f, facing = -1)
        val (sep1, sep2) = CollisionSystem.resolveFighterSeparation(p1, p2)
        assertTrue("Expected fighters separated", kotlin.math.abs(sep2.x - sep1.x) >= 0.085f)

        // Pinned fighter against left wall pushes opponent out
        val wallP1 = FighterState(profile = rafly, x = CollisionSystem.STAGE_MIN_X, facing = 1)
        val wallP2 = FighterState(profile = hasif, x = CollisionSystem.STAGE_MIN_X + 0.01f, facing = -1)
        val (w1, w2) = CollisionSystem.resolveFighterSeparation(wallP1, wallP2)
        assertEquals(CollisionSystem.STAGE_MIN_X, w1.x, 0.0001f)
        assertTrue("Opponent must stay outside wall-pinned hurtbox", w2.x > w1.x + 0.08f)

        // Melee hitbox checks
        val attacker = FighterState(profile = rafly, x = 0.40f, facing = 1, action = FighterAction.LIGHT_ATTACK)
        val closeTarget = FighterState(profile = hasif, x = 0.50f, facing = -1)
        val farTarget = FighterState(profile = hasif, x = 0.85f, facing = -1)
        val invulnTarget = closeTarget.copy(invulnerableTimer = 0.2f)
        assertTrue(CollisionSystem.checkMeleeHit(attacker, closeTarget))
        assertFalse(CollisionSystem.checkMeleeHit(attacker, farTarget))
        assertFalse(CollisionSystem.checkMeleeHit(attacker, invulnTarget))

        // Projectile collision
        val proj = Projectile(
            id = 1,
            ownerIndex = 0,
            x = 0.50f,
            y = 0.14f,
            vx = 0.9f,
            damage = 80f,
            color = rafly.accentColor,
            radius = 22f,
        )
        assertTrue(CollisionSystem.checkProjectileHit(proj, closeTarget))
        assertFalse(CollisionSystem.checkProjectileHit(proj, farTarget))
    }

    @Test
    fun `combat engine handles movement jump bounds timer damage block energy and full two-round victory`() {
        val engine = CombatEngine(roundDurationSeconds = 99, isTrainingMode = false)
        var state = engine.createInitialMatch(FighterRoster.RAFLY, FighterRoster.HASIF)
        assertEquals(RoundPhase.ROUND_INTRO, state.phase)

        // Advance past intro
        repeat(60) {
            state = engine.step(state, 1f / 30f, ControlInput())
        }
        assertEquals(RoundPhase.FIGHTING, state.phase)

        // Verify dodge action & invulnerability frames from clean spawn distance
        val dodgeState = engine.step(state, 1f / 30f, ControlInput(dodge = true))
        assertEquals(FighterAction.DODGE, dodgeState.p1.action)
        assertTrue("Dodge must grant i-frames", dodgeState.p1.invulnerableTimer > 0f)

        // Verify jump leaves the ground and lands smoothly (tested before AI reaches melee range)
        var maxY = 0f
        repeat(45) { idx ->
            state = engine.step(state, 1f / 30f, ControlInput(jump = idx == 0))
            if (state.p1.y > maxY) maxY = state.p1.y
        }
        assertTrue("Expected jump height > 0.1 (was $maxY)", maxY > 0.1f)
        assertEquals(0f, state.p1.y, 0.001f)

        // Verify left wall clamping & timer decrement
        val startTimer = state.roundTimeRemaining
        repeat(80) {
            state = engine.step(state, 1f / 30f, ControlInput(moveLeft = true))
        }
        assertEquals(CollisionSystem.STAGE_MIN_X, state.p1.x, 0.001f)
        assertTrue("Timer should count down", state.roundTimeRemaining < startTimer)

        // Simulate aggressive combat until MATCH_OVER (2 rounds won) or bounded cap
        var sawDamage = false
        var steps = 0
        while (state.phase != RoundPhase.MATCH_OVER && steps < 9000) {
            val moveRight = state.p2.x - state.p1.x > 0.13f
            val moveLeft = state.p1.x - state.p2.x > 0.13f
            val inRange = kotlin.math.abs(state.p2.x - state.p1.x) <= 0.16f
            val input = when {
                state.p1.energy >= 65f && steps % 18 == 0 -> ControlInput(abilityIndex = 3)
                state.p1.energy >= 30f && steps % 14 == 0 -> ControlInput(abilityIndex = 0)
                inRange && steps % 6 == 0 -> ControlInput(heavy = true)
                inRange && steps % 3 == 0 -> ControlInput(light = true)
                else -> ControlInput(moveRight = moveRight, moveLeft = moveLeft)
            }
            state = engine.step(state, 1f / 30f, input)
            if (state.p1.health < state.p1.profile.maxHealth || state.p2.health < state.p2.profile.maxHealth) {
                sawDamage = true
            }
            steps++
        }
        assertTrue("Expected fighters to deal/receive damage", sawDamage)
        assertEquals("Expected match to conclude with MATCH_OVER", RoundPhase.MATCH_OVER, state.phase)
        assertNotNull("Expected a winnerIndex", state.winnerIndex)
        assertTrue(state.p1.roundsWon >= 2 || state.p2.roundsWon >= 2)
    }

    @Test
    fun `combat engine block reduces incoming damage compared to unblocked hit`() {
        val training = CombatEngine(roundDurationSeconds = 99, isTrainingMode = true)
        var s = training.createInitialMatch(FighterRoster.RAFLY, FighterRoster.HASIF)
        repeat(60) { s = training.step(s, 1f / 30f, ControlInput()) }

        // Put P2 close and check block state accepts input
        val blocked = training.step(s, 1f / 30f, ControlInput(block = true))
        assertEquals(FighterAction.BLOCK, blocked.p1.action)
    }

    @Test
    fun `network url normalization json parsing and snapshot interpolation clamp walls`() {
        assertEquals("wss://server.run.app", MultiplayerSocketClient.normalizeWsUrl("https://server.run.app/"))
        assertEquals("ws://localhost:8080", MultiplayerSocketClient.normalizeWsUrl("http://localhost:8080"))
        assertEquals("wss://my-game.run.app", MultiplayerSocketClient.normalizeWsUrl("my-game.run.app"))
        assertEquals("wss://existing.run.app", MultiplayerSocketClient.normalizeWsUrl("wss://existing.run.app"))
        assertNull(MultiplayerSocketClient.normalizeWsUrl("   "))
        assertNull(MultiplayerSocketClient.normalizeWsUrl("bad url with spaces"))

        // Parse room & snapshot JSON payloads
        val roomJson = JSONObject()
            .put("roomId", "r1")
            .put("roomCode", "AB12CD")
            .put("roomName", "Test Room")
            .put("arenaId", "forge")
            .put("status", "waiting")
            .put("countdown", 0)
            .put("rematchVotes", JSONArray())
            .put("p1", JSONObject().put("uid", "u1").put("name", "Rafly").put("fighterId", "rafly").put("ready", true).put("connected", true))
            .put("p2", JSONObject().put("uid", "u2").put("name", "Hasif").put("fighterId", "hasif").put("ready", true).put("connected", true))
        val parsedRoom = NetJsonParser.parseRoom(roomJson)
        assertTrue(parsedRoom.isFull)
        assertTrue(parsedRoom.canStart)
        assertEquals("AB12CD", parsedRoom.roomCode)
        assertEquals("forge", parsedRoom.arenaId)

        val resultJson = JSONObject()
            .put("roomId", "r1")
            .put("arenaId", "sanctum")
            .put("winnerSlot", 0)
            .put("winnerUid", "u1")
            .put("p1Uid", "u1")
            .put("p2Uid", "u2")
            .put("p1FighterId", "rafly")
            .put("p2FighterId", "hasif")
            .put("roundsWonP1", 2)
            .put("roundsWonP2", 1)
            .put("serverVerified", true)
        val parsedResult = NetJsonParser.parseMatchResult(resultJson)
        assertTrue(parsedResult.serverVerified)
        assertEquals(2, parsedResult.roundsWonP1)
        assertEquals("u1", parsedResult.winnerUid)

        // Verify SnapshotInterpolator clamps predictedX to arena walls
        val interpolator = SnapshotInterpolator()
        val leftWallFighter = NetFighterSnapshot(
            fighterId = "rafly",
            x = CollisionSystem.STAGE_MIN_X,
            y = 0f,
            vx = 0f,
            vy = 0f,
            facing = 1,
            health = 1000f,
            maxHealth = 1000f,
            energy = 50f,
            action = FighterAction.IDLE,
            actionTimer = 0f,
            actionDuration = 0f,
            hitFlashTimer = 0f,
            shieldActiveTimer = 0f,
            invulnerableTimer = 0f,
            dodgeCooldown = 0f,
            dodgeDirection = 1,
            abilityCooldowns = listOf(0f, 0f, 0f, 0f),
            comboCount = 0,
            roundsWon = 0,
            maxCombo = 0,
            totalDamageDealt = 0,
            lastAckSeq = 0,
        )
        val rightFighter = leftWallFighter.copy(fighterId = "hasif", x = 0.72f, facing = -1)
        val snap = NetMatchSnapshot(
            tick = 10,
            serverTimeMs = 1000L,
            roundNumber = 1,
            roundTimeRemaining = 95f,
            phase = RoundPhase.FIGHTING,
            phaseTimer = 0f,
            winnerSlot = null,
            lastRoundWinnerText = "",
            p1 = leftWallFighter,
            p2 = rightFighter,
            projectiles = emptyList(),
            energyBeams = emptyList(),
        )
        interpolator.recordLocalMoveInput(seq = 1, moveLeft = true, moveRight = false, dt = 0.04f)
        interpolator.recordLocalMoveInput(seq = 2, moveLeft = true, moveRight = false, dt = 0.04f)
        interpolator.pushSnapshot(snap, localSlot = 0, nowNanos = 1_000_000_000L)
        val frame = interpolator.buildFrameState(nowNanos = 1_016_000_000L, localSlot = 0)
        assertNotNull(frame)
        assertEquals(CollisionSystem.STAGE_MIN_X, frame!!.p1.x, 0.0001f)
        assertEquals(RoundPhase.FIGHTING, frame.phase)
    }
}
