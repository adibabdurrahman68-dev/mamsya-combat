import {
  GRAVITY,
  ROUNDS_TO_WIN,
  ROUND_DURATION_SECONDS,
  STAGE_MAX_X,
  STAGE_MIN_X,
  getFighter,
} from "./fighterData.mjs";

const clamp = (v, min, max) => Math.max(min, Math.min(max, v));

function createFighterState(fighterId, x, facing, energy = 45) {
  const cfg = getFighter(fighterId);
  return {
    fighterId: cfg.id,
    x,
    y: 0,
    vx: 0,
    vy: 0,
    facing,
    health: cfg.maxHealth,
    maxHealth: cfg.maxHealth,
    energy,
    action: "IDLE",
    actionTimer: 0,
    actionDuration: 0,
    hitApplied: false,
    hitFlashTimer: 0,
    shieldActiveTimer: 0,
    invulnerableTimer: 0,
    dodgeCooldown: 0,
    dodgeDirection: facing,
    activeAbilityIndex: null,
    abilityCooldowns: [0, 0, 0, 0],
    comboCount: 0,
    comboResetTimer: 0,
    roundsWon: 0,
    maxCombo: 0,
    totalDamageDealt: 0,
    lastAckSeq: 0,
  };
}

function isBusy(f) {
  return (
    f.action === "LIGHT_ATTACK" ||
    f.action === "HEAVY_ATTACK" ||
    f.action === "SPECIAL" ||
    f.action === "ULTIMATE" ||
    f.action === "DODGE" ||
    f.action === "HITSTUN" ||
    f.action === "KNOCKDOWN"
  );
}

function hurtbox(f) {
  const cfg = getFighter(f.fighterId);
  const halfW = 0.044 * cfg.torsoWidth;
  const h = f.action === "DODGE" || f.action === "KNOCKDOWN" ? 0.22 : 0.34 * cfg.heightScale;
  return { left: f.x - halfW, right: f.x + halfW, bottom: f.y, top: f.y + h };
}

function intersects(a, b) {
  return a.left <= b.right && a.right >= b.left && a.bottom <= b.top && a.top >= b.bottom;
}

export function sanitizeInput(raw) {
  if (!raw || typeof raw !== "object") {
    return { moveLeft: false, moveRight: false, jump: false, dodge: false, block: false, light: false, heavy: false, abilityIndex: null, seq: 0 };
  }
  const idx = Number.isInteger(raw.abilityIndex) && raw.abilityIndex >= 0 && raw.abilityIndex <= 3 ? raw.abilityIndex : null;
  const seq = Number.isFinite(raw.seq) && raw.seq >= 0 ? Math.floor(raw.seq) : 0;
  return {
    moveLeft: raw.moveLeft === true,
    moveRight: raw.moveRight === true,
    jump: raw.jump === true,
    dodge: raw.dodge === true,
    block: raw.block === true,
    light: raw.light === true,
    heavy: raw.heavy === true,
    abilityIndex: idx,
    seq,
  };
}

/**
 * Pure server-authoritative match simulation isolated per room.
 * Health, damage, cooldowns, positions, and winner are computed strictly here.
 */
export class AuthoritativeMatch {
  constructor(p1FighterId, p2FighterId, roundDuration = ROUND_DURATION_SECONDS) {
    this.roundDuration = roundDuration;
    this.reset(p1FighterId, p2FighterId);
  }

  reset(p1FighterId, p2FighterId) {
    this.p1 = createFighterState(p1FighterId, 0.28, 1, 50);
    this.p2 = createFighterState(p2FighterId, 0.72, -1, 40);
    this.roundNumber = 1;
    this.roundTimeRemaining = this.roundDuration;
    this.phase = "ROUND_INTRO";
    this.phaseTimer = 1.6;
    this.winnerSlot = null;
    this.lastRoundWinnerText = "";
    this.projectiles = [];
    this.energyBeams = [];
    this.nextEntityId = 1;
    this.hitstopTimer = 0;
    this.elapsedTime = 0;
    this.tickCount = 0;
  }

  step(rawDt, p1Input, p2Input) {
    const dt = clamp(rawDt, 0.001, 0.05);
    this.elapsedTime += dt;
    this.tickCount += 1;

    this.energyBeams = this.energyBeams.filter((b) => {
      b.life -= dt;
      return b.life > 0;
    });

    if (this.hitstopTimer > 0) {
      this.hitstopTimer = Math.max(0, this.hitstopTimer - dt);
      return;
    }

    this._tickTimers(this.p1, dt);
    this._tickTimers(this.p2, dt);

    if (this.phase === "ROUND_INTRO") {
      this.phaseTimer -= dt;
      if (this.phaseTimer <= 0) {
        this.phase = "FIGHTING";
        this.phaseTimer = 0;
      }
      return;
    }

    if (this.phase === "KO_BANNER" || this.phase === "TIME_OVER") {
      this._tickGravityOnly(this.p1, dt);
      this._tickGravityOnly(this.p2, dt);
      this.phaseTimer -= dt;
      if (this.phaseTimer <= 0) {
        if (this.p1.roundsWon >= ROUNDS_TO_WIN || this.p2.roundsWon >= ROUNDS_TO_WIN) {
          this.winnerSlot = this.p1.roundsWon >= this.p2.roundsWon ? 0 : 1;
          this.p1.action = this.winnerSlot === 0 ? "VICTORY" : "KNOCKDOWN";
          this.p2.action = this.winnerSlot === 1 ? "VICTORY" : "KNOCKDOWN";
          this.phase = "MATCH_OVER";
        } else {
          const p1Wins = this.p1.roundsWon;
          const p2Wins = this.p2.roundsWon;
          const p1MaxC = this.p1.maxCombo;
          const p2MaxC = this.p2.maxCombo;
          const p1Dmg = this.p1.totalDamageDealt;
          const p2Dmg = this.p2.totalDamageDealt;
          const p1En = clamp(this.p1.energy + 30, 0, 100);
          const p2En = clamp(this.p2.energy + 30, 0, 100);

          this.p1 = { ...createFighterState(this.p1.fighterId, 0.28, 1, p1En), roundsWon: p1Wins, maxCombo: p1MaxC, totalDamageDealt: p1Dmg };
          this.p2 = { ...createFighterState(this.p2.fighterId, 0.72, -1, p2En), roundsWon: p2Wins, maxCombo: p2MaxC, totalDamageDealt: p2Dmg };
          this.roundNumber += 1;
          this.roundTimeRemaining = this.roundDuration;
          this.phase = "ROUND_INTRO";
          this.phaseTimer = 1.6;
          this.projectiles = [];
          this.energyBeams = [];
        }
      }
      return;
    }

    if (this.phase !== "FIGHTING") return;

    if (p1Input.seq > this.p1.lastAckSeq) this.p1.lastAckSeq = p1Input.seq;
    if (p2Input.seq > this.p2.lastAckSeq) this.p2.lastAckSeq = p2Input.seq;

    if (!isBusy(this.p1)) this.p1.facing = this.p2.x >= this.p1.x ? 1 : -1;
    if (!isBusy(this.p2)) this.p2.facing = this.p1.x >= this.p2.x ? 1 : -1;

    this._updateFighter(this.p1, this.p2, p1Input, 0, dt);
    this._updateFighter(this.p2, this.p1, p2Input, 1, dt);

    // Pushbox separation + hard wall bounds
    const dodging = this.p1.action === "DODGE" || this.p2.action === "DODGE";
    const minSep = dodging ? 0.04 : 0.088;
    const dx = Math.abs(this.p2.x - this.p1.x);
    if (dx < minSep && Math.abs(this.p1.y - this.p2.y) < 0.16) {
      const overlap = (minSep - dx) * 0.5;
      const dir = this.p1.x <= this.p2.x ? 1 : -1;
      this.p1.x = clamp(this.p1.x - dir * overlap, STAGE_MIN_X, STAGE_MAX_X);
      this.p2.x = clamp(this.p2.x + dir * overlap, STAGE_MIN_X, STAGE_MAX_X);
    }

    // Energy regen
    this.p1.energy = clamp(this.p1.energy + dt * 7.5, 0, 100);
    this.p2.energy = clamp(this.p2.energy + dt * 7.5, 0, 100);

    // Melee collision
    this._resolveMelee(this.p1, this.p2);
    this._resolveMelee(this.p2, this.p1);

    // Projectiles collision
    const remainingProj = [];
    for (const proj of this.projectiles) {
      proj.x += proj.vx * dt;
      proj.life -= dt;
      if (proj.life <= 0 || proj.x < -0.05 || proj.x > 1.05) continue;

      const attacker = proj.ownerSlot === 0 ? this.p1 : this.p2;
      const defender = proj.ownerSlot === 0 ? this.p2 : this.p1;
      const pBox = { left: proj.x - 0.036, right: proj.x + 0.036, bottom: proj.y - 0.036, top: proj.y + 0.036 };
      if (defender.health > 0 && defender.invulnerableTimer <= 0 && intersects(pBox, hurtbox(defender))) {
        this._applyDamage(attacker, defender, proj.damage, 0.25, true);
      } else {
        remainingProj.push(proj);
      }
    }
    this.projectiles = remainingProj;

    // Timer & KO checks
    this.roundTimeRemaining = Math.max(0, this.roundTimeRemaining - dt);
    if (this.p1.health <= 0 || this.p2.health <= 0) {
      const p1Won = this.p1.health > 0 && this.p2.health <= 0;
      if (p1Won) {
        this.p1.roundsWon += 1;
        this.p1.action = "VICTORY";
        this.p2.action = "KNOCKDOWN";
      } else {
        this.p2.roundsWon += 1;
        this.p2.action = "VICTORY";
        this.p1.action = "KNOCKDOWN";
      }
      this.phase = "KO_BANNER";
      this.phaseTimer = 2.0;
      this.projectiles = [];
      this.lastRoundWinnerText = `${p1Won ? getFighter(this.p1.fighterId).name : getFighter(this.p2.fighterId).name} K.O.!`;
      this.hitstopTimer = 0.08;
      return;
    }

    if (this.roundTimeRemaining <= 0) {
      const p1Frac = this.p1.health / this.p1.maxHealth;
      const p2Frac = this.p2.health / this.p2.maxHealth;
      const p1Won = p1Frac >= p2Frac;
      if (p1Won) {
        this.p1.roundsWon += 1;
        this.p1.action = "VICTORY";
      } else {
        this.p2.roundsWon += 1;
        this.p2.action = "VICTORY";
      }
      this.phase = "TIME_OVER";
      this.phaseTimer = 2.0;
      this.projectiles = [];
      this.lastRoundWinnerText = `${p1Won ? getFighter(this.p1.fighterId).name : getFighter(this.p2.fighterId).name} WINS`;
    }
  }

  _tickTimers(f, dt) {
    f.hitFlashTimer = Math.max(0, f.hitFlashTimer - dt);
    f.shieldActiveTimer = Math.max(0, f.shieldActiveTimer - dt);
    f.invulnerableTimer = Math.max(0, f.invulnerableTimer - dt);
    f.dodgeCooldown = Math.max(0, f.dodgeCooldown - dt);
    f.abilityCooldowns = f.abilityCooldowns.map((cd) => Math.max(0, cd - dt));
    if (f.comboResetTimer > 0) {
      f.comboResetTimer = Math.max(0, f.comboResetTimer - dt);
      if (f.comboResetTimer === 0) f.comboCount = 0;
    }
  }

  _tickGravityOnly(f, dt) {
    f.y += f.vy * dt;
    f.vy -= GRAVITY * dt;
    if (f.y <= 0) {
      f.y = 0;
      f.vy = 0;
    }
  }

  _updateFighter(f, opp, input, ownerSlot, dt) {
    const cfg = getFighter(f.fighterId);

    if (f.actionTimer > 0) {
      f.actionTimer = Math.max(0, f.actionTimer - dt);
      if (f.action === "SPECIAL" && !f.hitApplied && f.activeAbilityIndex !== null && f.actionTimer <= f.actionDuration * 0.56) {
        const ab = cfg.abilities[f.activeAbilityIndex];
        f.hitApplied = true;
        if (ab) {
          if (ab.kind === "ENERGY_WAVE") {
            this.projectiles.push({
              id: this.nextEntityId++,
              ownerSlot,
              x: f.x + f.facing * 0.09,
              y: f.y + 0.14,
              vx: f.facing * 0.96,
              damage: ab.damage,
              radius: 22,
              life: 1.9,
            });
          } else if (ab.kind === "DASH_STRIKE" || ab.kind === "SHIELD_PULSE") {
            if (Math.abs(opp.x - f.x) < ab.range + 0.08 && opp.invulnerableTimer <= 0) {
              this._applyDamage(f, opp, ab.damage, ab.knockback, ab.kind === "DASH_STRIKE");
            }
          } else if (ab.kind === "METEOR_SLAM") {
            this.energyBeams.push({ id: this.nextEntityId++, x: opp.x, life: 0.65, maxLife: 0.65, widthRatio: 0.11 });
            if (opp.invulnerableTimer <= 0) {
              this._applyDamage(f, opp, ab.damage, ab.knockback, true);
            }
          }
        }
      }
      if (f.actionTimer === 0) {
        f.action = "IDLE";
        f.hitApplied = false;
        f.activeAbilityIndex = null;
      }
    }

    if (!isBusy(f)) {
      const reqIdx = input.abilityIndex;
      const ab = reqIdx !== null ? cfg.abilities[reqIdx] : null;
      const abReady = ab && f.energy >= ab.energyCost && (f.abilityCooldowns[reqIdx] ?? 0) <= 0;

      if (abReady) {
        const isUlt = ab.kind === "METEOR_SLAM";
        f.action = isUlt ? "ULTIMATE" : "SPECIAL";
        f.actionDuration = isUlt ? 0.62 : 0.44;
        f.actionTimer = f.actionDuration;
        f.activeAbilityIndex = reqIdx;
        f.energy = clamp(f.energy - ab.energyCost, 0, 100);
        f.abilityCooldowns[reqIdx] = ab.cooldown;
        f.hitApplied = false;
        f.vx = ab.kind === "DASH_STRIKE" ? f.facing * 0.92 : 0;
        if (ab.kind === "SHIELD_PULSE") {
          f.shieldActiveTimer = 2.2;
          f.health = Math.min(f.maxHealth, f.health + 45);
        }
        if (isUlt) {
          this.energyBeams.push({ id: this.nextEntityId++, x: opp.x, life: 0.72, maxLife: 0.72, widthRatio: 0.12 });
        }
      } else if (input.dodge && f.dodgeCooldown <= 0) {
        const dirInput = (input.moveRight ? 1 : 0) - (input.moveLeft ? 1 : 0);
        const evadeDir = dirInput !== 0 ? dirInput : -f.facing;
        f.action = "DODGE";
        f.actionDuration = 0.26;
        f.actionTimer = 0.26;
        f.invulnerableTimer = 0.24;
        f.dodgeCooldown = 1.05;
        f.dodgeDirection = evadeDir;
        f.vx = evadeDir * 0.94;
      } else if (input.heavy) {
        f.action = "HEAVY_ATTACK";
        f.actionDuration = 0.40;
        f.actionTimer = 0.40;
        f.hitApplied = false;
        f.vx = f.facing * 0.18;
      } else if (input.light) {
        f.action = "LIGHT_ATTACK";
        f.actionDuration = 0.24;
        f.actionTimer = 0.24;
        f.hitApplied = false;
        f.vx = f.facing * 0.08;
      } else if (input.block && f.y <= 0.001) {
        f.action = "BLOCK";
        f.vx = 0;
      } else {
        const moveDir = (input.moveRight ? 1 : 0) - (input.moveLeft ? 1 : 0);
        f.vx = moveDir * cfg.moveSpeed;
        f.action = f.y > 0.001 ? "JUMP" : moveDir === 0 ? "IDLE" : moveDir === f.facing ? "WALK_FORWARD" : "WALK_BACK";
      }

      if (input.jump && f.y <= 0.001 && !isBusy(f)) {
        f.vy = 1.48;
        f.action = "JUMP";
      }
    } else {
      f.vx *= 1 - dt * 5.8;
    }

    f.y += f.vy * dt;
    f.vy -= GRAVITY * dt;
    if (f.y <= 0) {
      f.y = 0;
      f.vy = 0;
    }
    f.x = clamp(f.x + f.vx * dt, STAGE_MIN_X, STAGE_MAX_X);
  }

  _resolveMelee(attacker, defender) {
    if (attacker.hitApplied || defender.health <= 0 || defender.invulnerableTimer > 0) return;
    const cfg = getFighter(attacker.fighterId);
    const active =
      (attacker.action === "LIGHT_ATTACK" && attacker.actionTimer >= 0.07 && attacker.actionTimer <= 0.16) ||
      (attacker.action === "HEAVY_ATTACK" && attacker.actionTimer >= 0.14 && attacker.actionTimer <= 0.28) ||
      (attacker.action === "ULTIMATE" && attacker.actionTimer >= 0.22 && attacker.actionTimer <= 0.46);
    if (!active) return;

    const range =
      attacker.action === "LIGHT_ATTACK"
        ? cfg.lightRange
        : attacker.action === "HEAVY_ATTACK"
          ? cfg.heavyRange
          : cfg.abilities[3]?.range ?? 0.9;

    const hitbox =
      attacker.action === "ULTIMATE"
        ? { left: attacker.x - range, right: attacker.x + range, bottom: 0, top: 1.2 }
        : attacker.facing >= 0
          ? { left: attacker.x - 0.02, right: attacker.x + range, bottom: attacker.y - 0.04, top: attacker.y + 0.32 }
          : { left: attacker.x - range, right: attacker.x + 0.02, bottom: attacker.y - 0.04, top: attacker.y + 0.32 };

    if (intersects(hitbox, hurtbox(defender))) {
      attacker.hitApplied = true;
      const dmg =
        attacker.action === "LIGHT_ATTACK"
          ? cfg.lightDamage
          : attacker.action === "HEAVY_ATTACK"
            ? cfg.heavyDamage
            : cfg.abilities[3]?.damage ?? 240;
      const kb = attacker.action === "LIGHT_ATTACK" ? 0.16 : attacker.action === "HEAVY_ATTACK" ? 0.34 : 0.48;
      this._applyDamage(attacker, defender, dmg, kb, attacker.action !== "LIGHT_ATTACK");
    }
  }

  _applyDamage(attacker, defender, rawDamage, knockback, isHeavy) {
    const defCfg = getFighter(defender.fighterId);
    const blocking = defender.action === "BLOCK" && defender.y <= 0.001;
    const shieldMul = defender.shieldActiveTimer > 0 ? 0.55 : 1.0;
    const scaled = rawDamage * defCfg.defenseFactor * shieldMul;
    const finalDmg = blocking ? scaled * 0.22 : scaled;

    defender.health = Math.max(0, defender.health - finalDmg);
    const pushDir = defender.x >= attacker.x ? 1 : -1;

    attacker.energy = clamp(attacker.energy + (blocking ? 6 : isHeavy ? 16 : 12), 0, 100);
    if (!blocking) {
      attacker.comboCount += 1;
      attacker.comboResetTimer = 1.9;
      attacker.maxCombo = Math.max(attacker.maxCombo, attacker.comboCount);
    }
    attacker.totalDamageDealt += Math.round(finalDmg);

    defender.energy = clamp(defender.energy + (blocking ? 9 : 13), 0, 100);
    defender.vx = pushDir * knockback * (blocking ? 0.4 : 1);
    defender.action = blocking ? "BLOCK" : "HITSTUN";
    defender.actionDuration = blocking ? 0 : isHeavy ? 0.30 : 0.18;
    defender.actionTimer = defender.actionDuration;
    defender.hitFlashTimer = blocking ? 0.08 : 0.14;
    this.hitstopTimer = blocking ? 0.025 : isHeavy ? 0.055 : 0.032;
  }

  buildSnapshot() {
    const serializeFighter = (f) => ({
      fighterId: f.fighterId,
      x: Number(f.x.toFixed(4)),
      y: Number(f.y.toFixed(4)),
      vx: Number(f.vx.toFixed(4)),
      vy: Number(f.vy.toFixed(4)),
      facing: f.facing,
      health: Number(f.health.toFixed(1)),
      maxHealth: f.maxHealth,
      energy: Number(f.energy.toFixed(1)),
      action: f.action,
      actionTimer: Number(f.actionTimer.toFixed(3)),
      actionDuration: Number(f.actionDuration.toFixed(3)),
      hitFlashTimer: Number(f.hitFlashTimer.toFixed(3)),
      shieldActiveTimer: Number(f.shieldActiveTimer.toFixed(3)),
      invulnerableTimer: Number(f.invulnerableTimer.toFixed(3)),
      dodgeCooldown: Number(f.dodgeCooldown.toFixed(2)),
      dodgeDirection: f.dodgeDirection,
      abilityCooldowns: f.abilityCooldowns.map((c) => Number(c.toFixed(2))),
      comboCount: f.comboCount,
      roundsWon: f.roundsWon,
      maxCombo: f.maxCombo,
      totalDamageDealt: f.totalDamageDealt,
      lastAckSeq: f.lastAckSeq,
    });

    return {
      tick: this.tickCount,
      serverTime: Date.now(),
      roundNumber: this.roundNumber,
      roundTimeRemaining: Number(this.roundTimeRemaining.toFixed(2)),
      phase: this.phase,
      phaseTimer: Number(this.phaseTimer.toFixed(2)),
      winnerSlot: this.winnerSlot,
      lastRoundWinnerText: this.lastRoundWinnerText,
      p1: serializeFighter(this.p1),
      p2: serializeFighter(this.p2),
      projectiles: this.projectiles.map((p) => ({
        id: p.id,
        ownerSlot: p.ownerSlot,
        x: Number(p.x.toFixed(4)),
        y: Number(p.y.toFixed(4)),
        radius: p.radius,
      })),
      energyBeams: this.energyBeams.map((b) => ({
        id: b.id,
        x: Number(b.x.toFixed(4)),
        life: Number(b.life.toFixed(3)),
        maxLife: b.maxLife,
        widthRatio: b.widthRatio,
      })),
    };
  }
}
