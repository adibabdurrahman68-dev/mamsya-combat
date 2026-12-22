package com.example.game.engine

import androidx.compose.ui.graphics.Color
import com.example.game.characters.AbilityKind
import com.example.game.characters.FighterProfile
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pure Kotlin fixed-step 2.5D/3D fighting simulation engine.
 * Reads fighter stats and all 4 unique fantasy abilities from FighterProfile configuration.
 */
class CombatEngine(
    private val roundDurationSeconds: Int = 99,
    private val difficulty: AiDifficulty = AiDifficulty.KNIGHT,
    private val isTrainingMode: Boolean = false,
) {
    private var aiDecisionTimer = 0.25f
    private var cachedAiInput = ControlInput()
    private val rng = Random(System.currentTimeMillis())

    fun createInitialMatch(p1Profile: FighterProfile, p2Profile: FighterProfile): MatchState {
        return MatchState(
            p1 = FighterState(profile = p1Profile, x = 0.28f, facing = 1, energy = 50f),
            p2 = FighterState(profile = p2Profile, x = 0.72f, facing = -1, energy = 40f),
            roundNumber = 1,
            roundTimeRemaining = roundDurationSeconds.toFloat(),
            phase = RoundPhase.ROUND_INTRO,
            phaseTimer = 1.65f,
            pendingEvents = listOf(CombatSoundEvent.ROUND_START),
        )
    }

    fun step(state: MatchState, rawDt: Float, p1Input: ControlInput): MatchState {
        val dt = rawDt.coerceIn(0.001f, 0.04f)
        val events = mutableListOf<CombatSoundEvent>()
        val elapsed = state.elapsedTime + dt

        val shake = (state.screenShake - dt * 28f).coerceAtLeast(0f)
        val flash = (state.flashAlpha - dt * 2.8f).coerceAtLeast(0f)
        val particles = updateParticles(state.particles, dt)
        val popups = updatePopups(state.popups, dt)
        val beams = state.energyBeams.mapNotNull { b ->
            val left = b.life - dt
            if (left <= 0f) null else b.copy(life = left)
        }.toMutableList()
        val dodgeGhosts = state.dodgeGhosts.mapNotNull { g ->
            val left = g.life - dt
            if (left <= 0f) null else g.copy(life = left)
        }.toMutableList()

        if (state.hitstopTimer > 0f) {
            val nextCam = Camera3DController.update(state.camera, state.p1, state.p2, shake, dt, elapsed, state.phase)
            return state.copy(
                camera = nextCam,
                hitstopTimer = (state.hitstopTimer - dt).coerceAtLeast(0f),
                screenShake = shake,
                flashAlpha = flash,
                energyBeams = beams,
                dodgeGhosts = dodgeGhosts,
                particles = particles,
                popups = popups,
                pendingEvents = emptyList(),
                elapsedTime = elapsed,
            )
        }

        var nextId = state.nextEntityId
        var p1 = tickTimers(state.p1, dt)
        var p2 = tickTimers(state.p2, dt)

        when (state.phase) {
            RoundPhase.ROUND_INTRO -> {
                val nextTimer = state.phaseTimer - dt
                val nextPhase = if (nextTimer <= 0f) RoundPhase.FIGHTING else RoundPhase.ROUND_INTRO
                val nextCam = Camera3DController.update(state.camera, p1, p2, shake, dt, elapsed, nextPhase)
                return state.copy(
                    p1 = p1,
                    p2 = p2,
                    camera = nextCam,
                    phase = nextPhase,
                    phaseTimer = if (nextPhase == RoundPhase.FIGHTING) 0f else nextTimer,
                    energyBeams = beams,
                    dodgeGhosts = dodgeGhosts,
                    particles = particles,
                    popups = popups,
                    screenShake = shake,
                    flashAlpha = flash,
                    pendingEvents = events,
                    elapsedTime = elapsed,
                )
            }

            RoundPhase.KO_BANNER, RoundPhase.TIME_OVER -> {
                val nextTimer = state.phaseTimer - dt
                p1 = tickGravityOnly(p1, dt)
                p2 = tickGravityOnly(p2, dt)
                if (nextTimer <= 0f) {
                    val roundsToWin = 2
                    if (p1.roundsWon >= roundsToWin || p2.roundsWon >= roundsToWin) {
                        val matchWinner = if (p1.roundsWon >= p2.roundsWon) 0 else 1
                        p1 = p1.copy(action = if (matchWinner == 0) FighterAction.VICTORY else FighterAction.KNOCKDOWN)
                        p2 = p2.copy(action = if (matchWinner == 1) FighterAction.VICTORY else FighterAction.KNOCKDOWN)
                        val nextCam = Camera3DController.update(state.camera, p1, p2, shake, dt, elapsed, RoundPhase.MATCH_OVER)
                        return state.copy(
                            p1 = p1,
                            p2 = p2,
                            camera = nextCam,
                            phase = RoundPhase.MATCH_OVER,
                            winnerIndex = matchWinner,
                            energyBeams = beams,
                            dodgeGhosts = dodgeGhosts,
                            particles = particles,
                            popups = popups,
                            screenShake = shake,
                            flashAlpha = flash,
                            pendingEvents = events,
                            elapsedTime = elapsed,
                        )
                    } else {
                        val nextP1 = FighterState(
                            profile = p1.profile,
                            x = 0.28f,
                            facing = 1,
                            energy = (p1.energy + 30f).coerceAtMost(100f),
                            roundsWon = p1.roundsWon,
                            maxCombo = p1.maxCombo,
                            totalDamageDealt = p1.totalDamageDealt,
                        )
                        val nextP2 = FighterState(
                            profile = p2.profile,
                            x = 0.72f,
                            facing = -1,
                            energy = (p2.energy + 30f).coerceAtMost(100f),
                            roundsWon = p2.roundsWon,
                            maxCombo = p2.maxCombo,
                            totalDamageDealt = p2.totalDamageDealt,
                        )
                        return state.copy(
                            p1 = nextP1,
                            p2 = nextP2,
                            camera = Camera3DState(),
                            roundNumber = state.roundNumber + 1,
                            roundTimeRemaining = roundDurationSeconds.toFloat(),
                            phase = RoundPhase.ROUND_INTRO,
                            phaseTimer = 1.6f,
                            projectiles = emptyList(),
                            energyBeams = emptyList(),
                            dodgeGhosts = emptyList(),
                            particles = particles,
                            popups = popups,
                            screenShake = 0f,
                            flashAlpha = 0f,
                            pendingEvents = listOf(CombatSoundEvent.ROUND_START),
                            elapsedTime = elapsed,
                        )
                    }
                }
                val nextCam = Camera3DController.update(state.camera, p1, p2, shake, dt, elapsed, state.phase)
                return state.copy(
                    p1 = p1,
                    p2 = p2,
                    camera = nextCam,
                    phaseTimer = nextTimer,
                    energyBeams = beams,
                    dodgeGhosts = dodgeGhosts,
                    particles = particles,
                    popups = popups,
                    screenShake = shake,
                    flashAlpha = flash,
                    pendingEvents = events,
                    elapsedTime = elapsed,
                )
            }

            RoundPhase.MATCH_OVER -> {
                val nextCam = Camera3DController.update(state.camera, p1, p2, shake, dt, elapsed, RoundPhase.MATCH_OVER)
                return state.copy(
                    p1 = p1,
                    p2 = p2,
                    camera = nextCam,
                    energyBeams = beams,
                    dodgeGhosts = dodgeGhosts,
                    particles = particles,
                    popups = popups,
                    screenShake = shake,
                    flashAlpha = flash,
                    pendingEvents = emptyList(),
                    elapsedTime = elapsed,
                )
            }

            RoundPhase.FIGHTING -> Unit
        }

        val p2Input = if (isTrainingMode) {
            ControlInput(block = rng.nextFloat() < 0.06f)
        } else {
            computeAiInput(p2, p1, dt)
        }

        if (!p1.isBusy) p1 = p1.copy(facing = if (p2.x >= p1.x) 1 else -1)
        if (!p2.isBusy) p2 = p2.copy(facing = if (p1.x >= p2.x) 1 else -1)

        val spawnedProjectiles = mutableListOf<Projectile>()
        val spawnedParticles = particles.toMutableList()
        val spawnedPopups = popups.toMutableList()
        var nextShake = shake
        var nextHitstop = 0f
        var nextFlash = flash
        var nextFlashColor = state.flashColor

        // Resolve requested ability indices (map legacy special -> ability 0, ultimate -> ability 3)
        val p1Resolved = normalizeAbilityInput(p1Input)
        val p2Resolved = normalizeAbilityInput(p2Input)

        val p1Res = updateFighter(p1, p2, p1Resolved, 0, dt, nextId, beams, dodgeGhosts, spawnedParticles, spawnedPopups)
        p1 = p1Res.fighter
        p2 = p1Res.opponent
        nextId = p1Res.nextId
        spawnedProjectiles.addAll(p1Res.projectiles)
        events.addAll(p1Res.events)
        if (p1Res.flashTrigger) {
            nextFlash = 0.65f
            nextFlashColor = p1.profile.appearance.fxPrimaryColor
            nextShake = maxOf(nextShake, 12f)
        }

        val p2Res = updateFighter(p2, p1, p2Resolved, 1, dt, nextId, beams, dodgeGhosts, spawnedParticles, spawnedPopups)
        p2 = p2Res.fighter
        p1 = p2Res.opponent
        nextId = p2Res.nextId
        spawnedProjectiles.addAll(p2Res.projectiles)
        events.addAll(p2Res.events)
        if (p2Res.flashTrigger) {
            nextFlash = 0.65f
            nextFlashColor = p2.profile.appearance.fxPrimaryColor
            nextShake = maxOf(nextShake, 12f)
        }

        // Dedicated CollisionSystem pushbox resolution + hard arena wall bounds
        val separated = CollisionSystem.resolveFighterSeparation(p1, p2)
        p1 = separated.first
        p2 = separated.second

        // Smooth energy regen so players can showcase all 4 abilities often
        p1 = p1.copy(energy = (p1.energy + dt * 7.5f).coerceAtMost(100f))
        p2 = p2.copy(energy = (p2.energy + dt * 6.2f).coerceAtMost(100f))

        // Melee hit detection
        val hit1 = resolveMeleeHit(p1, p2, spawnedParticles, spawnedPopups, nextId)
        p1 = hit1.attacker
        p2 = hit1.defender
        nextId = hit1.nextId
        if (hit1.didHit) {
            nextHitstop = maxOf(nextHitstop, hit1.hitstop)
            nextShake = maxOf(nextShake, hit1.shake)
            events.add(hit1.event!!)
        }

        val hit2 = resolveMeleeHit(p2, p1, spawnedParticles, spawnedPopups, nextId)
        p2 = hit2.attacker
        p1 = hit2.defender
        nextId = hit2.nextId
        if (hit2.didHit) {
            nextHitstop = maxOf(nextHitstop, hit2.hitstop)
            nextShake = maxOf(nextShake, hit2.shake)
            events.add(hit2.event!!)
        }

        // Projectiles update & impact
        val activeProjectiles = mutableListOf<Projectile>()
        for (proj in state.projectiles + spawnedProjectiles) {
            val moved = proj.copy(x = proj.x + proj.vx * dt, life = proj.life - dt)
            if (moved.life <= 0f || moved.x < -0.05f || moved.x > 1.05f) continue

            val target = if (moved.ownerIndex == 0) p2 else p1
            val attacker = if (moved.ownerIndex == 0) p1 else p2
            if (CollisionSystem.checkProjectileHit(moved, target)) {
                val applied = applyDamage(attacker, target, moved.damage, 0.25f, moved.color, spawnedParticles, spawnedPopups, nextId, isHeavy = true)
                if (moved.ownerIndex == 0) {
                    p1 = applied.attacker
                    p2 = applied.defender
                } else {
                    p2 = applied.attacker
                    p1 = applied.defender
                }
                nextId = applied.nextId
                nextShake = maxOf(nextShake, applied.shake)
                nextHitstop = maxOf(nextHitstop, applied.hitstop)
                events.add(applied.event)
            } else {
                activeProjectiles.add(moved)
            }
        }

        if (isTrainingMode && p2.health < p2.profile.maxHealth * 0.25f) {
            p2 = p2.copy(health = p2.profile.maxHealth, displayHealth = p2.profile.maxHealth)
        }

        val timeLeft = if (isTrainingMode) roundDurationSeconds.toFloat() else (state.roundTimeRemaining - dt).coerceAtLeast(0f)

        if (!isTrainingMode && (!p1.isAlive || !p2.isAlive)) {
            val p1WonRound = p1.isAlive && !p2.isAlive
            if (p1WonRound) {
                p1 = p1.copy(roundsWon = p1.roundsWon + 1, action = FighterAction.VICTORY)
                p2 = p2.copy(action = FighterAction.KNOCKDOWN)
            } else {
                p2 = p2.copy(roundsWon = p2.roundsWon + 1, action = FighterAction.VICTORY)
                p1 = p1.copy(action = FighterAction.KNOCKDOWN)
            }
            events.add(CombatSoundEvent.KO_IMPACT)
            val koCam = Camera3DController.update(state.camera, p1, p2, 16f, dt, elapsed, RoundPhase.KO_BANNER)
            return state.copy(
                p1 = p1,
                p2 = p2,
                camera = koCam,
                roundTimeRemaining = timeLeft,
                phase = RoundPhase.KO_BANNER,
                phaseTimer = 2.0f,
                lastRoundWinnerText = if (p1WonRound) "${p1.profile.name} K.O.!" else "${p2.profile.name} K.O.!",
                projectiles = emptyList(),
                energyBeams = beams,
                particles = spawnedParticles,
                popups = spawnedPopups,
                hitstopTimer = 0.08f,
                screenShake = 16f,
                flashAlpha = 0.72f,
                flashColor = Color(0xFFF5D47A),
                nextEntityId = nextId,
                pendingEvents = events,
                elapsedTime = elapsed,
            )
        }

        if (!isTrainingMode && timeLeft <= 0f) {
            val p1Won = (p1.health / p1.profile.maxHealth) >= (p2.health / p2.profile.maxHealth)
            if (p1Won) p1 = p1.copy(roundsWon = p1.roundsWon + 1, action = FighterAction.VICTORY)
            else p2 = p2.copy(roundsWon = p2.roundsWon + 1, action = FighterAction.VICTORY)
            return state.copy(
                p1 = p1,
                p2 = p2,
                roundTimeRemaining = 0f,
                phase = RoundPhase.TIME_OVER,
                phaseTimer = 2.0f,
                lastRoundWinnerText = if (p1Won) "${p1.profile.name} WINS" else "${p2.profile.name} WINS",
                projectiles = emptyList(),
                energyBeams = beams,
                particles = spawnedParticles,
                popups = spawnedPopups,
                nextEntityId = nextId,
                pendingEvents = listOf(CombatSoundEvent.KO_IMPACT),
                elapsedTime = elapsed,
            )
        }

        val nextCam = Camera3DController.update(state.camera, p1, p2, nextShake, dt, elapsed, RoundPhase.FIGHTING)

        return state.copy(
            p1 = p1,
            p2 = p2,
            camera = nextCam,
            roundTimeRemaining = timeLeft,
            projectiles = activeProjectiles,
            energyBeams = beams,
            dodgeGhosts = dodgeGhosts,
            particles = spawnedParticles,
            popups = spawnedPopups,
            hitstopTimer = nextHitstop,
            screenShake = nextShake,
            flashAlpha = nextFlash,
            flashColor = nextFlashColor,
            nextEntityId = nextId,
            pendingEvents = events,
            elapsedTime = elapsed,
        )
    }

    private fun tickTimers(f: FighterState, dt: Float): FighterState {
        val nextCooldowns = f.abilityCooldowns.map { (it - dt).coerceAtLeast(0f) }
        var next = f.copy(
            animTime = f.animTime + dt,
            hitFlashTimer = (f.hitFlashTimer - dt).coerceAtLeast(0f),
            shieldActiveTimer = (f.shieldActiveTimer - dt).coerceAtLeast(0f),
            invulnerableTimer = (f.invulnerableTimer - dt).coerceAtLeast(0f),
            dodgeCooldown = (f.dodgeCooldown - dt).coerceAtLeast(0f),
            abilityCooldowns = nextCooldowns,
            displayHealth = approach(f.displayHealth, f.health, dt * 420f),
        )
        if (next.comboResetTimer > 0f) {
            next = next.copy(comboResetTimer = (next.comboResetTimer - dt).coerceAtLeast(0f))
            if (next.comboResetTimer == 0f) next = next.copy(comboCount = 0)
        }
        return next
    }

    private fun normalizeAbilityInput(input: ControlInput): ControlInput {
        val mapped = input.abilityIndex ?: when {
            input.ultimate -> 3
            input.special -> 0
            else -> null
        }
        return input.copy(abilityIndex = mapped)
    }

    private data class FighterUpdateResult(
        val fighter: FighterState,
        val opponent: FighterState,
        val projectiles: List<Projectile>,
        val events: List<CombatSoundEvent>,
        val nextId: Int,
        val flashTrigger: Boolean = false,
    )

    private fun updateFighter(
        fighter: FighterState,
        opponent: FighterState,
        input: ControlInput,
        ownerIndex: Int,
        dt: Float,
        startId: Int,
        beams: MutableList<EnergyBeamFx>,
        dodgeGhosts: MutableList<DodgeGhostFx>,
        particles: MutableList<Particle>,
        popups: MutableList<DamagePopup>,
    ): FighterUpdateResult {
        var f = fighter
        var opp = opponent
        val projectiles = mutableListOf<Projectile>()
        val events = mutableListOf<CombatSoundEvent>()
        var nextId = startId
        var flashTrigger = false

        if (f.actionTimer > 0f) {
            f = f.copy(actionTimer = (f.actionTimer - dt).coerceAtLeast(0f))
            if (f.action == FighterAction.DODGE) {
                // Emit subtle glowing afterimage trail during evade dash
                if ((f.actionTimer * 30f).toInt() % 2 == 0) {
                    dodgeGhosts.add(
                        DodgeGhostFx(
                            id = nextId++,
                            x = f.x,
                            y = f.y,
                            color = f.profile.appearance.fxPrimaryColor,
                            life = 0.24f,
                            maxLife = 0.24f,
                            facing = f.facing,
                        )
                    )
                }
            }
            if (f.action == FighterAction.SPECIAL && !f.hitApplied && f.activeAbilityIndex != null && f.actionTimer <= f.actionDuration * 0.56f) {
                val ability = f.profile.abilities.getOrNull(f.activeAbilityIndex!!)
                if (ability != null) {
                    f = f.copy(hitApplied = true)
                    when (ability.kind) {
                        AbilityKind.ENERGY_WAVE -> {
                            projectiles.add(
                                Projectile(
                                    id = nextId++,
                                    ownerIndex = ownerIndex,
                                    x = f.x + f.facing * 0.09f,
                                    y = f.y + 0.14f,
                                    vx = f.facing * 0.96f,
                                    damage = ability.damage,
                                    color = ability.fxColor,
                                    radius = 22f,
                                )
                            )
                        }
                        AbilityKind.DASH_STRIKE -> {
                            val dx = abs(opp.x - f.x)
                            if (dx < ability.range + 0.08f) {
                                val applied = applyDamage(f, opp, ability.damage, ability.knockback, ability.fxColor, particles, popups, nextId, isHeavy = true)
                                f = applied.attacker
                                opp = applied.defender
                                nextId = applied.nextId
                                events.add(applied.event)
                            }
                        }
                        AbilityKind.SHIELD_PULSE -> {
                            val dx = abs(opp.x - f.x)
                            if (dx < ability.range + 0.06f) {
                                val applied = applyDamage(f, opp, ability.damage, 0.36f, ability.fxColor, particles, popups, nextId, isHeavy = false)
                                f = applied.attacker
                                opp = applied.defender
                                nextId = applied.nextId
                                events.add(applied.event)
                            }
                        }
                        AbilityKind.METEOR_SLAM -> {
                            val targetX = opp.x
                            beams.add(
                                EnergyBeamFx(
                                    id = nextId++,
                                    x = targetX,
                                    color = ability.fxColor,
                                    secondaryColor = ability.secondaryFxColor,
                                    life = 0.65f,
                                    maxLife = 0.65f,
                                    widthRatio = 0.11f,
                                )
                            )
                            val applied = applyDamage(f, opp, ability.damage, ability.knockback, ability.fxColor, particles, popups, nextId, isHeavy = true)
                            f = applied.attacker
                            opp = applied.defender
                            nextId = applied.nextId
                            events.add(applied.event)
                            flashTrigger = true
                        }
                    }
                }
            }
            if (f.actionTimer == 0f) {
                f = f.copy(action = FighterAction.IDLE, hitApplied = false, activeAbilityIndex = null)
            }
        }

        if (!f.isBusy) {
            val reqAbility = input.abilityIndex
            val abilityCfg = reqAbility?.let { f.profile.abilities.getOrNull(it) }
            val abilityReady = abilityCfg != null &&
                f.energy >= abilityCfg.energyCost &&
                (f.abilityCooldowns.getOrElse(reqAbility) { 0f } <= 0f)

            when {
                abilityReady && abilityCfg != null && reqAbility != null -> {
                    val updatedCd = f.abilityCooldowns.toMutableList()
                    if (reqAbility in updatedCd.indices) updatedCd[reqAbility] = abilityCfg.cooldownSeconds
                    val isUlt = abilityCfg.kind == AbilityKind.METEOR_SLAM
                    val dashVx = if (abilityCfg.kind == AbilityKind.DASH_STRIKE) f.facing * 0.92f else 0f
                    val nextShield = if (abilityCfg.kind == AbilityKind.SHIELD_PULSE) 2.2f else f.shieldActiveTimer
                    val healBoost = if (abilityCfg.kind == AbilityKind.SHIELD_PULSE) (f.health + 45f).coerceAtMost(f.profile.maxHealth) else f.health

                    f = f.copy(
                        action = if (isUlt) FighterAction.ULTIMATE else FighterAction.SPECIAL,
                        actionDuration = if (isUlt) 0.62f else 0.44f,
                        actionTimer = if (isUlt) 0.62f else 0.44f,
                        activeAbilityIndex = reqAbility,
                        energy = (f.energy - abilityCfg.energyCost).coerceAtLeast(0f),
                        abilityCooldowns = updatedCd,
                        shieldActiveTimer = nextShield,
                        health = healBoost,
                        hitApplied = false,
                        vx = dashVx,
                    )
                    popups.add(
                        DamagePopup(
                            id = nextId++,
                            x = f.x,
                            y = f.y + 0.46f,
                            text = abilityCfg.name.uppercase(),
                            color = abilityCfg.fxColor,
                            life = 0.85f,
                            maxLife = 0.85f,
                            isBig = isUlt,
                        )
                    )
                    events.add(if (isUlt) CombatSoundEvent.ULTIMATE_FLASH else CombatSoundEvent.SPECIAL_CAST)
                    if (isUlt) {
                        flashTrigger = true
                        // Spawn beam immediately for dramatic timing if ULTIMATE
                        beams.add(
                            EnergyBeamFx(
                                id = nextId++,
                                x = opp.x,
                                color = abilityCfg.fxColor,
                                secondaryColor = abilityCfg.secondaryFxColor,
                                life = 0.72f,
                                maxLife = 0.72f,
                                widthRatio = 0.12f,
                            )
                        )
                    }
                }
                input.dodge && f.dodgeCooldown <= 0f -> {
                    val dirInput = (if (input.moveRight) 1 else 0) - (if (input.moveLeft) 1 else 0)
                    val evadeDir = if (dirInput != 0) dirInput else -f.facing
                    f = f.copy(
                        action = FighterAction.DODGE,
                        actionDuration = 0.26f,
                        actionTimer = 0.26f,
                        invulnerableTimer = 0.24f,
                        dodgeCooldown = 1.05f,
                        dodgeDirection = evadeDir,
                        vx = evadeDir * 0.94f,
                    )
                    dodgeGhosts.add(
                        DodgeGhostFx(
                            id = nextId++,
                            x = f.x,
                            y = f.y,
                            color = f.profile.appearance.fxSecondaryColor,
                            life = 0.28f,
                            maxLife = 0.28f,
                            facing = f.facing,
                        )
                    )
                    popups.add(
                        DamagePopup(
                            id = nextId++,
                            x = f.x,
                            y = f.y + 0.34f,
                            text = "EVADE",
                            color = Color(0xFF9DE3FF),
                            life = 0.45f,
                            maxLife = 0.45f,
                            isBig = false,
                        )
                    )
                    events.add(CombatSoundEvent.DODGE)
                }
                input.heavy -> {
                    f = f.copy(
                        action = FighterAction.HEAVY_ATTACK,
                        actionDuration = 0.40f,
                        actionTimer = 0.40f,
                        hitApplied = false,
                        vx = f.facing * 0.18f,
                    )
                    events.add(CombatSoundEvent.LIGHT_SWING)
                }
                input.light -> {
                    f = f.copy(
                        action = FighterAction.LIGHT_ATTACK,
                        actionDuration = 0.24f,
                        actionTimer = 0.24f,
                        hitApplied = false,
                        vx = f.facing * 0.08f,
                    )
                    events.add(CombatSoundEvent.LIGHT_SWING)
                }
                input.block && f.y <= 0.001f -> {
                    f = f.copy(action = FighterAction.BLOCK, vx = 0f)
                }
                else -> {
                    val moveDir = (if (input.moveRight) 1 else 0) - (if (input.moveLeft) 1 else 0)
                    val moveVx = moveDir * f.profile.moveSpeed
                    val nextAction = when {
                        f.y > 0.001f -> FighterAction.JUMP
                        moveDir == 0 -> FighterAction.IDLE
                        moveDir == f.facing -> FighterAction.WALK_FORWARD
                        else -> FighterAction.WALK_BACK
                    }
                    f = f.copy(vx = moveVx, action = nextAction)
                }
            }

            if (input.jump && f.y <= 0.001f && !f.isBusy) {
                f = f.copy(vy = 1.48f, action = FighterAction.JUMP)
                events.add(CombatSoundEvent.JUMP)
            }
        } else {
            f = f.copy(vx = f.vx * (1f - dt * 5.8f))
        }

        var nextY = f.y + f.vy * dt
        var nextVy = f.vy - GRAVITY * dt
        if (nextY <= 0f) {
            nextY = 0f
            nextVy = 0f
        }
        val nextX = CollisionSystem.clampToArena(f.x + f.vx * dt)
        f = f.copy(x = nextX, y = nextY, vy = nextVy)

        return FighterUpdateResult(f, opp, projectiles, events, nextId, flashTrigger)
    }

    private data class HitResult(
        val attacker: FighterState,
        val defender: FighterState,
        val nextId: Int,
        val didHit: Boolean = false,
        val hitstop: Float = 0f,
        val shake: Float = 0f,
        val event: CombatSoundEvent? = null,
    )

    private fun resolveMeleeHit(
        attacker: FighterState,
        defender: FighterState,
        particles: MutableList<Particle>,
        popups: MutableList<DamagePopup>,
        startId: Int,
    ): HitResult {
        if (attacker.hitApplied || !defender.isAlive) {
            return HitResult(attacker, defender, startId)
        }
        val activeWindow = when (attacker.action) {
            FighterAction.LIGHT_ATTACK -> attacker.actionTimer in 0.07f..0.16f
            FighterAction.HEAVY_ATTACK -> attacker.actionTimer in 0.14f..0.28f
            FighterAction.ULTIMATE -> attacker.actionTimer in 0.22f..0.46f
            else -> false
        }
        if (!activeWindow) return HitResult(attacker, defender, startId)

        val ultAbility = attacker.profile.abilities.getOrNull(3)
        if (CollisionSystem.checkMeleeHit(attacker, defender)) {
            val dmg = when (attacker.action) {
                FighterAction.LIGHT_ATTACK -> attacker.profile.lightDamage
                FighterAction.HEAVY_ATTACK -> attacker.profile.heavyDamage
                FighterAction.ULTIMATE -> ultAbility?.damage ?: 240f
                else -> 0f
            }
            val knockback = when (attacker.action) {
                FighterAction.LIGHT_ATTACK -> 0.16f
                FighterAction.HEAVY_ATTACK -> 0.34f
                FighterAction.ULTIMATE -> ultAbility?.knockback ?: 0.48f
                else -> 0f
            }
            val isHeavy = attacker.action != FighterAction.LIGHT_ATTACK
            val res = applyDamage(
                attacker = attacker.copy(hitApplied = true),
                defender = defender,
                rawDamage = dmg,
                knockback = knockback,
                accent = attacker.profile.appearance.fxPrimaryColor,
                particles = particles,
                popups = popups,
                startId = startId,
                isHeavy = isHeavy,
            )
            return HitResult(res.attacker, res.defender, res.nextId, didHit = true, hitstop = res.hitstop, shake = res.shake, event = res.event)
        }
        return HitResult(attacker, defender, startId)
    }

    private data class ApplyDamageResult(
        val attacker: FighterState,
        val defender: FighterState,
        val nextId: Int,
        val hitstop: Float,
        val shake: Float,
        val event: CombatSoundEvent,
    )

    private fun applyDamage(
        attacker: FighterState,
        defender: FighterState,
        rawDamage: Float,
        knockback: Float,
        accent: Color,
        particles: MutableList<Particle>,
        popups: MutableList<DamagePopup>,
        startId: Int,
        isHeavy: Boolean,
    ): ApplyDamageResult {
        var nextId = startId
        val blocking = (defender.action == FighterAction.BLOCK && defender.y <= 0.001f)
        val shieldMitigation = if (defender.shieldActiveTimer > 0f) 0.55f else 1.0f
        val scaledDamage = rawDamage * defender.profile.defenseFactor * shieldMitigation
        val finalDamage = if (blocking) (scaledDamage * 0.22f) else scaledDamage
        val nextHealth = (defender.health - finalDamage).coerceAtLeast(0f)

        val pushDir = if (defender.x >= attacker.x) 1 else -1
        val nextCombo = if (blocking) attacker.comboCount else attacker.comboCount + 1
        val nextMaxCombo = maxOf(attacker.maxCombo, nextCombo)

        val updatedAttacker = attacker.copy(
            energy = (attacker.energy + if (blocking) 6f else if (isHeavy) 16f else 12f).coerceAtMost(100f),
            comboCount = nextCombo,
            comboResetTimer = if (blocking) attacker.comboResetTimer else 1.9f,
            maxCombo = nextMaxCombo,
            totalDamageDealt = attacker.totalDamageDealt + finalDamage.toInt(),
        )
        val updatedDefender = defender.copy(
            health = nextHealth,
            energy = (defender.energy + if (blocking) 9f else 13f).coerceAtMost(100f),
            vx = pushDir * knockback * (if (blocking) 0.4f else 1f),
            action = if (blocking) FighterAction.BLOCK else FighterAction.HITSTUN,
            actionDuration = if (blocking) 0f else if (isHeavy) 0.30f else 0.18f,
            actionTimer = if (blocking) 0f else if (isHeavy) 0.30f else 0.18f,
            hitFlashTimer = if (blocking) 0.08f else 0.14f,
        )

        // Non-graphic fantasy energy spark burst
        val sparkColor = if (blocking) Color(0xFF68C2FF) else accent
        val count = if (blocking) 8 else if (isHeavy) 18 else 11
        repeat(count) { i ->
            val angle = (i.toFloat() / count) * (Math.PI * 2.0) + rng.nextDouble(-0.25, 0.25)
            val speed = (if (isHeavy) 0.46f else 0.30f) * (0.4f + rng.nextFloat() * 0.8f)
            particles.add(
                Particle(
                    x = (attacker.x + defender.x) * 0.5f,
                    y = defender.y + 0.16f + rng.nextFloat() * 0.05f,
                    vx = (cos(angle) * speed).toFloat(),
                    vy = (sin(angle) * speed).toFloat(),
                    size = if (isHeavy) 6.2f else 4.2f,
                    color = if (i % 3 == 0) Color.White else sparkColor,
                    life = 0.26f + rng.nextFloat() * 0.16f,
                    maxLife = 0.42f,
                )
            )
        }

        popups.add(
            DamagePopup(
                id = nextId++,
                x = defender.x + (rng.nextFloat() - 0.5f) * 0.04f,
                y = defender.y + 0.36f,
                text = if (blocking) "GUARD ${finalDamage.toInt()}" else "-${finalDamage.toInt()}",
                color = if (blocking) Color(0xFF70C0FF) else if (isHeavy) Color(0xFFFFD66B) else accent,
                life = 0.65f,
                maxLife = 0.65f,
                isBig = isHeavy && !blocking,
            )
        )

        return ApplyDamageResult(
            attacker = updatedAttacker,
            defender = updatedDefender,
            nextId = nextId,
            hitstop = if (blocking) 0.025f else if (isHeavy) 0.055f else 0.032f,
            shake = if (blocking) 3f else if (isHeavy) 10f else 5f,
            event = if (blocking) CombatSoundEvent.BLOCK else if (isHeavy) CombatSoundEvent.HEAVY_HIT else CombatSoundEvent.LIGHT_HIT,
        )
    }

    private fun computeAiInput(ai: FighterState, target: FighterState, dt: Float): ControlInput {
        aiDecisionTimer -= dt
        if (aiDecisionTimer > 0f) return cachedAiInput
        aiDecisionTimer = difficulty.reactionDelay * (0.75f + rng.nextFloat() * 0.5f)

        val dist = abs(target.x - ai.x)
        val moveTowardRight = target.x > ai.x
        val targetAttacking = target.action == FighterAction.LIGHT_ATTACK || target.action == FighterAction.HEAVY_ATTACK || target.action == FighterAction.SPECIAL

        if (targetAttacking && dist < 0.28f) {
            val defRoll = rng.nextFloat()
            if (defRoll < difficulty.blockChance * 0.45f && ai.dodgeCooldown <= 0f) {
                cachedAiInput = ControlInput(dodge = true)
                return cachedAiInput
            }
            if (defRoll < difficulty.blockChance) {
                cachedAiInput = ControlInput(block = true)
                return cachedAiInput
            }
        }

        val readyAbilities = ai.profile.abilities.filterIndexed { idx, ab ->
            ai.energy >= ab.energyCost && ai.abilityCooldowns.getOrElse(idx) { 0f } <= 0f
        }
        val roll = rng.nextFloat()

        cachedAiInput = when {
            readyAbilities.isNotEmpty() && roll < difficulty.aggression * 0.45f -> {
                val chosen = when {
                    readyAbilities.any { it.index == 3 } && roll < 0.16f -> 3
                    dist > 0.30f && readyAbilities.any { it.index == 0 } -> 0
                    dist in 0.18f..0.38f && readyAbilities.any { it.index == 1 } -> 1
                    ai.health < ai.profile.maxHealth * 0.65f && readyAbilities.any { it.index == 2 } -> 2
                    else -> readyAbilities.first().index
                }
                ControlInput(abilityIndex = chosen)
            }
            dist < ai.profile.lightRange + 0.03f && roll < difficulty.aggression -> {
                if (rng.nextFloat() < 0.38f) ControlInput(heavy = true) else ControlInput(light = true)
            }
            dist > 0.14f -> ControlInput(
                moveRight = moveTowardRight,
                moveLeft = !moveTowardRight,
                jump = rng.nextFloat() < 0.08f,
            )
            else -> ControlInput(
                moveRight = !moveTowardRight && rng.nextFloat() < 0.35f,
                moveLeft = moveTowardRight && rng.nextFloat() < 0.35f,
            )
        }
        return cachedAiInput
    }

    private fun tickGravityOnly(f: FighterState, dt: Float): FighterState {
        var nextY = f.y + f.vy * dt
        var nextVy = f.vy - GRAVITY * dt
        if (nextY <= 0f) {
            nextY = 0f
            nextVy = 0f
        }
        return f.copy(y = nextY, vy = nextVy)
    }

    private fun updateParticles(list: List<Particle>, dt: Float): List<Particle> =
        list.mapNotNull { p ->
            val life = p.life - dt
            if (life <= 0f) null
            else p.copy(x = p.x + p.vx * dt, y = p.y + p.vy * dt, vy = p.vy - 0.8f * dt, life = life)
        }

    private fun updatePopups(list: List<DamagePopup>, dt: Float): List<DamagePopup> =
        list.mapNotNull { pop ->
            val life = pop.life - dt
            if (life <= 0f) null
            else pop.copy(y = pop.y + dt * 0.12f, life = life)
        }

    private fun approach(current: Float, target: Float, delta: Float): Float = when {
        current > target -> (current - delta).coerceAtLeast(target)
        current < target -> (current + delta).coerceAtMost(target)
        else -> target
    }

    private companion object {
        const val GRAVITY = 4.2f
    }
}
