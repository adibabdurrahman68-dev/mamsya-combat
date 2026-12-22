package com.example.network

import androidx.compose.ui.graphics.Color
import com.example.game.characters.FighterRoster
import com.example.game.engine.EnergyBeamFx
import com.example.game.engine.FighterAction
import com.example.game.engine.FighterState
import com.example.game.engine.MatchState
import com.example.game.engine.Projectile
import com.example.game.engine.RoundPhase
import org.json.JSONArray
import org.json.JSONObject

enum class ConnectionStatus(val label: String) {
    DISCONNECTED("OFFLINE"),
    CONNECTING("CONNECTING"),
    AUTHENTICATING("VERIFYING"),
    CONNECTED("ONLINE"),
    RECONNECTING("RECONNECTING"),
}

data class NetPlayerInfo(
    val uid: String,
    val name: String,
    val fighterId: String,
    val ready: Boolean,
    val connected: Boolean,
)

data class NetOnlinePlayer(
    val uid: String,
    val name: String,
    val fighterId: String,
    val rankPoints: Int,
    val status: String, // in_lobby | in_room | in_match
)

data class NetRoomState(
    val roomId: String,
    val roomCode: String,
    val roomName: String,
    val arenaId: String,
    val status: String, // waiting | countdown | in_progress | finished
    val countdown: Int,
    val rematchVotes: List<String>,
    val p1: NetPlayerInfo?,
    val p2: NetPlayerInfo?,
) {
    val isFull: Boolean get() = p1 != null && p2 != null
    val canStart: Boolean get() = isFull && p1?.ready == true && p2?.ready == true && status == "waiting"
}

data class NetFighterSnapshot(
    val fighterId: String,
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val facing: Int,
    val health: Float,
    val maxHealth: Float,
    val energy: Float,
    val action: FighterAction,
    val actionTimer: Float,
    val actionDuration: Float,
    val hitFlashTimer: Float,
    val shieldActiveTimer: Float,
    val invulnerableTimer: Float,
    val dodgeCooldown: Float,
    val dodgeDirection: Int,
    val abilityCooldowns: List<Float>,
    val comboCount: Int,
    val roundsWon: Int,
    val maxCombo: Int,
    val totalDamageDealt: Int,
    val lastAckSeq: Int,
)

data class NetProjectileSnapshot(
    val id: Int,
    val ownerSlot: Int,
    val x: Float,
    val y: Float,
    val radius: Float,
)

data class NetBeamSnapshot(
    val id: Int,
    val x: Float,
    val life: Float,
    val maxLife: Float,
    val widthRatio: Float,
)

data class NetMatchSnapshot(
    val tick: Int,
    val serverTimeMs: Long,
    val roundNumber: Int,
    val roundTimeRemaining: Float,
    val phase: RoundPhase,
    val phaseTimer: Float,
    val winnerSlot: Int?,
    val lastRoundWinnerText: String,
    val p1: NetFighterSnapshot,
    val p2: NetFighterSnapshot,
    val projectiles: List<NetProjectileSnapshot>,
    val energyBeams: List<NetBeamSnapshot>,
)

data class NetMatchResult(
    val roomId: String,
    val arenaId: String,
    val winnerSlot: Int,
    val winnerUid: String,
    val p1Uid: String,
    val p2Uid: String,
    val p1FighterId: String,
    val p2FighterId: String,
    val roundsWonP1: Int,
    val roundsWonP2: Int,
    val maxComboP1: Int,
    val maxComboP2: Int,
    val damageDealtP1: Int,
    val damageDealtP2: Int,
    val finalTimeRemaining: Int,
    val forfeit: Boolean,
    val serverVerified: Boolean,
)

data class NetOpponentStatus(
    val connected: Boolean,
    val graceMs: Long,
)

object NetJsonParser {
    fun parsePlayer(obj: JSONObject?): NetPlayerInfo? {
        if (obj == null) return null
        return NetPlayerInfo(
            uid = obj.optString("uid"),
            name = obj.optString("name", "Challenger"),
            fighterId = obj.optString("fighterId", FighterRoster.RAFLY.id),
            ready = obj.optBoolean("ready", false),
            connected = obj.optBoolean("connected", false),
        )
    }

    fun parseRoom(obj: JSONObject): NetRoomState {
        val votesArr = obj.optJSONArray("rematchVotes") ?: JSONArray()
        val votes = buildList {
            for (i in 0 until votesArr.length()) {
                val uid = votesArr.optString(i)
                if (uid.isNotBlank()) add(uid)
            }
        }
        return NetRoomState(
            roomId = obj.optString("roomId"),
            roomCode = obj.optString("roomCode"),
            roomName = obj.optString("roomName", "Arena Duel"),
            arenaId = obj.optString("arenaId", "citadel"),
            status = obj.optString("status", "waiting"),
            countdown = obj.optInt("countdown", 0),
            rematchVotes = votes,
            p1 = parsePlayer(obj.optJSONObject("p1")),
            p2 = parsePlayer(obj.optJSONObject("p2")),
        )
    }

    fun parseRoomList(arr: JSONArray?): List<NetRoomState> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.let { add(parseRoom(it)) }
            }
        }
    }

    fun parseOnlinePlayers(arr: JSONArray?): List<NetOnlinePlayer> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val p = arr.optJSONObject(i) ?: continue
                val uid = p.optString("uid")
                if (uid.isBlank()) continue
                add(
                    NetOnlinePlayer(
                        uid = uid,
                        name = p.optString("name", "Challenger"),
                        fighterId = p.optString("fighterId", FighterRoster.RAFLY.id),
                        rankPoints = p.optInt("rankPoints", 1000),
                        status = p.optString("status", "in_lobby"),
                    )
                )
            }
        }
    }

    private fun parseFighter(obj: JSONObject): NetFighterSnapshot {
        val cdArr = obj.optJSONArray("abilityCooldowns")
        val cooldowns = if (cdArr != null && cdArr.length() >= 4) {
            listOf(
                cdArr.optDouble(0, 0.0).toFloat(),
                cdArr.optDouble(1, 0.0).toFloat(),
                cdArr.optDouble(2, 0.0).toFloat(),
                cdArr.optDouble(3, 0.0).toFloat(),
            )
        } else {
            listOf(0f, 0f, 0f, 0f)
        }
        val actionRaw = obj.optString("action", "IDLE")
        val action = FighterAction.entries.firstOrNull { it.name == actionRaw } ?: FighterAction.IDLE

        return NetFighterSnapshot(
            fighterId = obj.optString("fighterId", FighterRoster.RAFLY.id),
            x = obj.optDouble("x", 0.5).toFloat(),
            y = obj.optDouble("y", 0.0).toFloat(),
            vx = obj.optDouble("vx", 0.0).toFloat(),
            vy = obj.optDouble("vy", 0.0).toFloat(),
            facing = obj.optInt("facing", 1),
            health = obj.optDouble("health", 1000.0).toFloat(),
            maxHealth = obj.optDouble("maxHealth", 1000.0).toFloat(),
            energy = obj.optDouble("energy", 0.0).toFloat(),
            action = action,
            actionTimer = obj.optDouble("actionTimer", 0.0).toFloat(),
            actionDuration = obj.optDouble("actionDuration", 0.0).toFloat(),
            hitFlashTimer = obj.optDouble("hitFlashTimer", 0.0).toFloat(),
            shieldActiveTimer = obj.optDouble("shieldActiveTimer", 0.0).toFloat(),
            invulnerableTimer = obj.optDouble("invulnerableTimer", 0.0).toFloat(),
            dodgeCooldown = obj.optDouble("dodgeCooldown", 0.0).toFloat(),
            dodgeDirection = obj.optInt("dodgeDirection", 1),
            abilityCooldowns = cooldowns,
            comboCount = obj.optInt("comboCount", 0),
            roundsWon = obj.optInt("roundsWon", 0),
            maxCombo = obj.optInt("maxCombo", 0),
            totalDamageDealt = obj.optInt("totalDamageDealt", 0),
            lastAckSeq = obj.optInt("lastAckSeq", 0),
        )
    }

    fun parseSnapshot(obj: JSONObject): NetMatchSnapshot {
        val phaseRaw = obj.optString("phase", "ROUND_INTRO")
        val phase = RoundPhase.entries.firstOrNull { it.name == phaseRaw } ?: RoundPhase.ROUND_INTRO
        val projArr = obj.optJSONArray("projectiles") ?: JSONArray()
        val projectiles = buildList {
            for (i in 0 until projArr.length()) {
                val p = projArr.optJSONObject(i) ?: continue
                add(
                    NetProjectileSnapshot(
                        id = p.optInt("id"),
                        ownerSlot = p.optInt("ownerSlot", 0),
                        x = p.optDouble("x", 0.5).toFloat(),
                        y = p.optDouble("y", 0.14).toFloat(),
                        radius = p.optDouble("radius", 22.0).toFloat(),
                    )
                )
            }
        }
        val beamArr = obj.optJSONArray("energyBeams") ?: JSONArray()
        val beams = buildList {
            for (i in 0 until beamArr.length()) {
                val b = beamArr.optJSONObject(i) ?: continue
                add(
                    NetBeamSnapshot(
                        id = b.optInt("id"),
                        x = b.optDouble("x", 0.5).toFloat(),
                        life = b.optDouble("life", 0.5).toFloat(),
                        maxLife = b.optDouble("maxLife", 0.65).toFloat().coerceAtLeast(0.01f),
                        widthRatio = b.optDouble("widthRatio", 0.11).toFloat(),
                    )
                )
            }
        }
        val winnerSlot = if (obj.isNull("winnerSlot")) null else obj.optInt("winnerSlot")
        return NetMatchSnapshot(
            tick = obj.optInt("tick", 0),
            serverTimeMs = obj.optLong("serverTime", 0L),
            roundNumber = obj.optInt("roundNumber", 1),
            roundTimeRemaining = obj.optDouble("roundTimeRemaining", 99.0).toFloat(),
            phase = phase,
            phaseTimer = obj.optDouble("phaseTimer", 0.0).toFloat(),
            winnerSlot = winnerSlot,
            lastRoundWinnerText = obj.optString("lastRoundWinnerText", ""),
            p1 = parseFighter(obj.getJSONObject("p1")),
            p2 = parseFighter(obj.getJSONObject("p2")),
            projectiles = projectiles,
            energyBeams = beams,
        )
    }

    fun parseMatchResult(obj: JSONObject): NetMatchResult {
        return NetMatchResult(
            roomId = obj.optString("roomId"),
            arenaId = obj.optString("arenaId", "citadel"),
            winnerSlot = obj.optInt("winnerSlot", 0),
            winnerUid = obj.optString("winnerUid"),
            p1Uid = obj.optString("p1Uid"),
            p2Uid = obj.optString("p2Uid"),
            p1FighterId = obj.optString("p1FighterId", FighterRoster.RAFLY.id),
            p2FighterId = obj.optString("p2FighterId", FighterRoster.HASIF.id),
            roundsWonP1 = obj.optInt("roundsWonP1", 0),
            roundsWonP2 = obj.optInt("roundsWonP2", 0),
            maxComboP1 = obj.optInt("maxComboP1", 0),
            maxComboP2 = obj.optInt("maxComboP2", 0),
            damageDealtP1 = obj.optInt("damageDealtP1", 0),
            damageDealtP2 = obj.optInt("damageDealtP2", 0),
            finalTimeRemaining = obj.optInt("finalTimeRemaining", 0),
            forfeit = obj.optBoolean("forfeit", false),
            serverVerified = obj.optBoolean("serverVerified", false),
        )
    }
}

internal fun NetFighterSnapshot.toFighterState(
    displayHealth: Float,
    animTime: Float,
    predictedX: Float? = null,
): FighterState {
    val profile = FighterRoster.byId(fighterId)
    return FighterState(
        profile = profile,
        x = (predictedX ?: x).coerceIn(0.09f, 0.91f),
        y = y,
        vx = vx,
        vy = vy,
        facing = facing,
        health = health,
        displayHealth = displayHealth.coerceIn(health, maxHealth),
        energy = energy,
        action = action,
        actionTimer = actionTimer,
        actionDuration = actionDuration,
        hitFlashTimer = hitFlashTimer,
        shieldActiveTimer = shieldActiveTimer,
        invulnerableTimer = invulnerableTimer,
        dodgeCooldown = dodgeCooldown,
        dodgeDirection = dodgeDirection,
        abilityCooldowns = abilityCooldowns,
        comboCount = comboCount,
        roundsWon = roundsWon,
        maxCombo = maxCombo,
        totalDamageDealt = totalDamageDealt,
        animTime = animTime,
    )
}

internal fun NetMatchSnapshot.toVisualEntities(
    p1Color: Color,
    p2Color: Color,
): Pair<List<Projectile>, List<EnergyBeamFx>> {
    val projs = projectiles.map { p ->
        Projectile(
            id = p.id,
            ownerIndex = p.ownerSlot,
            x = p.x,
            y = p.y,
            vx = 0f,
            damage = 0f,
            color = if (p.ownerSlot == 0) p1Color else p2Color,
            radius = p.radius,
        )
    }
    val beams = energyBeams.map { b ->
        EnergyBeamFx(
            id = b.id,
            x = b.x,
            color = Color(0xFFFFD66B),
            secondaryColor = Color(0xFFB3202A),
            life = b.life,
            maxLife = b.maxLife,
            widthRatio = b.widthRatio,
        )
    }
    return projs to beams
}
