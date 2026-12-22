// Authoritative fighter & arena catalog mirroring Android FighterRoster.kt and ArenaCatalog.kt.
// The server uses these stats exclusively — client-submitted damage, health, or speed values are ignored.

export const STAGE_MIN_X = 0.09;
export const STAGE_MAX_X = 0.91;
export const GRAVITY = 4.2;
export const ROUND_DURATION_SECONDS = 99;
export const ROUNDS_TO_WIN = 2;

export const VALID_ARENAS = new Set(["citadel", "forge", "sanctum"]);

export const FIGHTERS = Object.freeze({
  rafly: {
    id: "rafly",
    name: "RAFLY",
    maxHealth: 1020,
    moveSpeed: 0.45,
    lightDamage: 56,
    heavyDamage: 106,
    lightRange: 0.16,
    heavyRange: 0.20,
    defenseFactor: 0.94,
    torsoWidth: 1.06,
    heightScale: 1.05,
    abilities: [
      { index: 0, id: "rafly_pen_strike", name: "Pen Strike", kind: "ENERGY_WAVE", energyCost: 24, cooldown: 2.0, damage: 118, range: 0.85, knockback: 0.28 },
      { index: 1, id: "rafly_sorban_whip", name: "Sorban Whip", kind: "DASH_STRIKE", energyCost: 28, cooldown: 2.8, damage: 136, range: 0.32, knockback: 0.34 },
      { index: 2, id: "rafly_book_slam", name: "Book Slam", kind: "SHIELD_PULSE", energyCost: 26, cooldown: 3.8, damage: 92, range: 0.25, knockback: 0.36 },
      { index: 3, id: "rafly_verdict", name: "Imperial Verdict", kind: "METEOR_SLAM", energyCost: 65, cooldown: 6.0, damage: 255, range: 0.90, knockback: 0.48 },
    ],
  },
  hasif: {
    id: "hasif",
    name: "HASIF",
    maxHealth: 1140,
    moveSpeed: 0.40,
    lightDamage: 62,
    heavyDamage: 120,
    lightRange: 0.15,
    heavyRange: 0.19,
    defenseFactor: 0.86,
    torsoWidth: 1.24,
    heightScale: 1.06,
    abilities: [
      { index: 0, id: "hasif_iphone_strike", name: "iPhone Strike", kind: "DASH_STRIKE", energyCost: 24, cooldown: 2.2, damage: 130, range: 0.32, knockback: 0.40 },
      { index: 1, id: "hasif_sajadah_smash", name: "Sajadah Smash", kind: "ENERGY_WAVE", energyCost: 28, cooldown: 2.6, damage: 142, range: 0.80, knockback: 0.36 },
      { index: 2, id: "hasif_power_flex", name: "Power Flex", kind: "SHIELD_PULSE", energyCost: 25, cooldown: 3.8, damage: 88, range: 0.25, knockback: 0.40 },
      { index: 3, id: "hasif_titan_flex", name: "Titan Flex", kind: "METEOR_SLAM", energyCost: 65, cooldown: 6.0, damage: 275, range: 0.85, knockback: 0.56 },
    ],
  },
  hanif: {
    id: "hanif",
    name: "HANIF",
    maxHealth: 980,
    moveSpeed: 0.44,
    lightDamage: 52,
    heavyDamage: 96,
    lightRange: 0.19,
    heavyRange: 0.24,
    defenseFactor: 0.98,
    torsoWidth: 1.04,
    heightScale: 1.01,
    abilities: [
      { index: 0, id: "hanif_staff_strike", name: "Staff Strike", kind: "ENERGY_WAVE", energyCost: 22, cooldown: 1.8, damage: 118, range: 0.96, knockback: 0.26 },
      { index: 1, id: "hanif_wukong_style", name: "Sun Wukong Style", kind: "SHIELD_PULSE", energyCost: 26, cooldown: 3.8, damage: 86, range: 0.28, knockback: 0.36 },
      { index: 2, id: "hanif_jungle_leap", name: "Jungle Leap", kind: "DASH_STRIKE", energyCost: 28, cooldown: 2.6, damage: 132, range: 0.34, knockback: 0.30 },
      { index: 3, id: "hanif_wukong_wrath", name: "Wukong Wrath", kind: "METEOR_SLAM", energyCost: 65, cooldown: 6.0, damage: 250, range: 0.96, knockback: 0.46 },
    ],
  },
  ismail: {
    id: "ismail",
    name: "ISMAIL",
    maxHealth: 930,
    moveSpeed: 0.50,
    lightDamage: 48,
    heavyDamage: 90,
    lightRange: 0.15,
    heavyRange: 0.19,
    defenseFactor: 1.03,
    torsoWidth: 1.06,
    heightScale: 0.89,
    abilities: [
      { index: 0, id: "ismail_pouch_attack", name: "Pouch Attack", kind: "DASH_STRIKE", energyCost: 24, cooldown: 2.2, damage: 122, range: 0.34, knockback: 0.28 },
      { index: 1, id: "ismail_mole_shot", name: "Mole Shot", kind: "ENERGY_WAVE", energyCost: 22, cooldown: 1.6, damage: 108, range: 0.84, knockback: 0.26 },
      { index: 2, id: "ismail_skena_combo", name: "Skena Combo", kind: "SHIELD_PULSE", energyCost: 24, cooldown: 3.5, damage: 80, range: 0.24, knockback: 0.34 },
      { index: 3, id: "ismail_encore", name: "Encore Drop", kind: "METEOR_SLAM", energyCost: 62, cooldown: 5.6, damage: 238, range: 0.88, knockback: 0.44 },
    ],
  },
  marcelo: {
    id: "marcelo",
    name: "MARCELO",
    maxHealth: 970,
    moveSpeed: 0.46,
    lightDamage: 52,
    heavyDamage: 100,
    lightRange: 0.16,
    heavyRange: 0.20,
    defenseFactor: 0.95,
    torsoWidth: 0.96,
    heightScale: 0.90,
    abilities: [
      { index: 0, id: "marcelo_smoke_burst", name: "Smoke Burst", kind: "ENERGY_WAVE", energyCost: 24, cooldown: 1.9, damage: 114, range: 0.88, knockback: 0.28 },
      { index: 1, id: "marcelo_tobacco_dust", name: "Tobacco Dust", kind: "SHIELD_PULSE", energyCost: 24, cooldown: 3.6, damage: 82, range: 0.25, knockback: 0.36 },
      { index: 2, id: "marcelo_chill_step", name: "Chill Step", kind: "DASH_STRIKE", energyCost: 26, cooldown: 2.4, damage: 128, range: 0.34, knockback: 0.32 },
      { index: 3, id: "marcelo_mirage", name: "Velvet Mirage", kind: "METEOR_SLAM", energyCost: 64, cooldown: 5.8, damage: 248, range: 0.90, knockback: 0.46 },
    ],
  },
  faizan: {
    id: "faizan",
    name: "FAIZAN",
    maxHealth: 1000,
    moveSpeed: 0.47,
    lightDamage: 53,
    heavyDamage: 102,
    lightRange: 0.18,
    heavyRange: 0.23,
    defenseFactor: 0.96,
    torsoWidth: 0.92,
    heightScale: 1.11,
    abilities: [
      { index: 0, id: "faizan_kasti_strike", name: "Kasti Strike", kind: "DASH_STRIKE", energyCost: 26, cooldown: 2.4, damage: 132, range: 0.36, knockback: 0.30 },
      { index: 1, id: "faizan_jump_shot", name: "Jump Shot", kind: "ENERGY_WAVE", energyCost: 24, cooldown: 1.9, damage: 118, range: 0.92, knockback: 0.26 },
      { index: 2, id: "faizan_basketball_slam", name: "Basketball Slam", kind: "SHIELD_PULSE", energyCost: 28, cooldown: 3.8, damage: 92, range: 0.26, knockback: 0.34 },
      { index: 3, id: "faizan_slam_dunk", name: "Grand Slam Dunk", kind: "METEOR_SLAM", energyCost: 64, cooldown: 5.8, damage: 256, range: 0.92, knockback: 0.48 },
    ],
  },
  rayyan: {
    id: "rayyan",
    name: "RAYYAN",
    maxHealth: 1120,
    moveSpeed: 0.42,
    lightDamage: 60,
    heavyDamage: 116,
    lightRange: 0.16,
    heavyRange: 0.21,
    defenseFactor: 0.88,
    torsoWidth: 1.26,
    heightScale: 1.06,
    abilities: [
      { index: 0, id: "rayyan_football_kick", name: "Football Kick", kind: "ENERGY_WAVE", energyCost: 24, cooldown: 2.0, damage: 126, range: 0.88, knockback: 0.32 },
      { index: 1, id: "rayyan_united_tackle", name: "United Tackle", kind: "DASH_STRIKE", energyCost: 30, cooldown: 2.6, damage: 144, range: 0.34, knockback: 0.44 },
      { index: 2, id: "rayyan_referee_card", name: "Referee Card", kind: "SHIELD_PULSE", energyCost: 25, cooldown: 3.8, damage: 88, range: 0.25, knockback: 0.38 },
      { index: 3, id: "rayyan_final_whistle", name: "Final Whistle", kind: "METEOR_SLAM", energyCost: 65, cooldown: 6.0, damage: 272, range: 0.90, knockback: 0.54 },
    ],
  },
  asif: {
    id: "asif",
    name: "ASIF",
    maxHealth: 1010,
    moveSpeed: 0.48,
    lightDamage: 51,
    heavyDamage: 98,
    lightRange: 0.15,
    heavyRange: 0.19,
    defenseFactor: 0.94,
    torsoWidth: 1.07,
    heightScale: 0.89,
    abilities: [
      { index: 0, id: "asif_vape_cloud", name: "Vape Cloud", kind: "ENERGY_WAVE", energyCost: 22, cooldown: 1.8, damage: 110, range: 0.86, knockback: 0.28 },
      { index: 1, id: "asif_chill_vibe", name: "Chill Vibe", kind: "SHIELD_PULSE", energyCost: 22, cooldown: 3.6, damage: 76, range: 0.25, knockback: 0.36 },
      { index: 2, id: "asif_short_circuit", name: "Short Circuit", kind: "DASH_STRIKE", energyCost: 26, cooldown: 2.4, damage: 128, range: 0.32, knockback: 0.30 },
      { index: 3, id: "asif_astral_surge", name: "Astral Surge", kind: "METEOR_SLAM", energyCost: 62, cooldown: 5.8, damage: 246, range: 0.90, knockback: 0.46 },
    ],
  },
});

export function isValidFighterId(id) {
  return typeof id === "string" && Object.prototype.hasOwnProperty.call(FIGHTERS, id);
}

export function getFighter(id) {
  return isValidFighterId(id) ? FIGHTERS[id] : FIGHTERS.rafly;
}

export function isValidArenaId(id) {
  return typeof id === "string" && VALID_ARENAS.has(id);
}
