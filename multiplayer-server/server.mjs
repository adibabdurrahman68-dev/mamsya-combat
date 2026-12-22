import crypto from "node:crypto";
import fs from "node:fs";
import http from "node:http";
import path from "node:path";
import { fileURLToPath, pathToFileURL } from "node:url";
import { AuthoritativeMatch, sanitizeInput } from "./matchSimulation.mjs";
import { isValidArenaId, isValidFighterId } from "./fighterData.mjs";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const WEB_HTML_PATH = path.resolve(__dirname, "../public/mamsya-combat.html");

const PORT = Number(process.env.PORT || 8080);
const HOST = process.env.HOST || "0.0.0.0";
const FIREBASE_WEB_API_KEY = process.env.FIREBASE_WEB_API_KEY || "";
const VERIFY_FIREBASE_TOKENS = process.env.VERIFY_FIREBASE_TOKENS === "true" && FIREBASE_WEB_API_KEY.length > 0;
const ALLOWED_ORIGINS = (process.env.ALLOWED_ORIGINS || "")
  .split(",")
  .map((s) => s.trim())
  .filter(Boolean);

const MAX_FRAME_BYTES = 16 * 1024;
const MAX_INPUT_HZ = 35;
const MAX_CONTROL_HZ = 12;
const SIM_TICK_MS = 1000 / 60;
const BROADCAST_EVERY_TICKS = 3; // 20 Hz snapshots (clients interpolate smoothly to 60+ FPS)
const RECONNECT_GRACE_MS = 15_000;
const CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

/** @type {Map<string, any>} */
const rooms = new Map();
/** @type {Map<string, string>} */
const codeToRoomId = new Map();
/** @type {Set<any>} */
const connections = new Set();

function generateRoomCode() {
  for (let attempt = 0; attempt < 20; attempt++) {
    let code = "";
    for (let i = 0; i < 6; i++) code += CODE_CHARS[crypto.randomInt(CODE_CHARS.length)];
    if (!codeToRoomId.has(code)) return code;
  }
  return crypto.randomBytes(3).toString("hex").toUpperCase();
}

function encodeTextFrame(text) {
  const payload = Buffer.from(text, "utf8");
  const len = payload.length;
  let header;
  if (len < 126) {
    header = Buffer.from([0x81, len]);
  } else if (len < 65536) {
    header = Buffer.alloc(4);
    header[0] = 0x81;
    header[1] = 126;
    header.writeUInt16BE(len, 2);
  } else {
    header = Buffer.alloc(10);
    header[0] = 0x81;
    header[1] = 127;
    header.writeBigUInt64BE(BigInt(len), 2);
  }
  return Buffer.concat([header, payload]);
}

function sendJson(conn, obj) {
  if (!conn || !conn.socket || conn.socket.destroyed || !conn.open) return;
  try {
    conn.socket.write(encodeTextFrame(JSON.stringify(obj)));
  } catch {
    // Ignore broken pipe; close event cleans up
  }
}

function broadcastAll(obj) {
  for (const c of connections) sendJson(c, obj);
}

function broadcastRoom(room, obj) {
  for (const p of [room.p1, room.p2]) {
    if (p && p.conn && p.connected) sendJson(p.conn, obj);
  }
}

function roomSummary(room) {
  return {
    roomId: room.roomId,
    roomCode: room.roomCode,
    roomName: room.roomName,
    arenaId: room.arenaId,
    status: room.status,
    countdown: room.countdown,
    rematchVotes: Array.from(room.rematchVotes),
    p1: room.p1
      ? {
          uid: room.p1.uid,
          name: room.p1.name,
          fighterId: room.p1.fighterId,
          ready: room.p1.ready,
          connected: room.p1.connected,
        }
      : null,
    p2: room.p2
      ? {
          uid: room.p2.uid,
          name: room.p2.name,
          fighterId: room.p2.fighterId,
          ready: room.p2.ready,
          connected: room.p2.connected,
        }
      : null,
  };
}

function buildOnlineRoster() {
  const seen = new Set();
  const list = [];
  for (const c of connections) {
    if (!c.authenticated || !c.uid || seen.has(c.uid)) continue;
    seen.add(c.uid);
    let status = "in_lobby";
    if (c.roomId) {
      const r = rooms.get(c.roomId);
      if (r) {
        status = r.status === "in_progress" || r.status === "countdown" ? "in_match" : "in_room";
      }
    }
    list.push({
      uid: c.uid,
      name: c.name,
      fighterId: c.fighterId || "rafly",
      rankPoints: c.rankPoints ?? 1000,
      status,
    });
  }
  return list;
}

function sendLobbyList(targetConn = null) {
  const waitingRooms = [];
  for (const r of rooms.values()) {
    if (r.status === "waiting") waitingRooms.push(roomSummary(r));
  }
  const players = buildOnlineRoster();
  const msg = {
    type: "lobby_list",
    onlinePlayers: players.length,
    players,
    rooms: waitingRooms,
  };
  if (targetConn) sendJson(targetConn, msg);
  else {
    for (const c of connections) {
      if (c.authenticated) sendJson(c, msg);
    }
  }
}

function checkRateLimit(conn, bucketKey, maxPerSecond) {
  const now = Date.now();
  const bucket = conn.rateBuckets.get(bucketKey) || { start: now, count: 0 };
  if (now - bucket.start >= 1000) {
    bucket.start = now;
    bucket.count = 1;
    conn.rateBuckets.set(bucketKey, bucket);
    return true;
  }
  if (bucket.count >= maxPerSecond) return false;
  bucket.count += 1;
  conn.rateBuckets.set(bucketKey, bucket);
  return true;
}

async function verifyIdentityToken(msg) {
  const rawUid = typeof msg.uid === "string" ? msg.uid.trim().slice(0, 128) : "";
  const rawName = typeof msg.displayName === "string" ? msg.displayName.trim().slice(0, 24) : "Challenger";
  const safeName = rawName.length >= 1 ? rawName : "Challenger";

  if (VERIFY_FIREBASE_TOKENS) {
    const idToken = typeof msg.idToken === "string" ? msg.idToken.trim() : "";
    if (!idToken) throw new Error("Firebase ID token required.");
    const res = await fetch(`https://identitytoolkit.googleapis.com/v1/accounts:lookup?key=${encodeURIComponent(FIREBASE_WEB_API_KEY)}`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ idToken }),
      signal: AbortSignal.timeout(5000),
    });
    if (!res.ok) throw new Error("Invalid Firebase Auth token.");
    const body = await res.json();
    const user = body?.users?.[0];
    if (!user?.localId) throw new Error("Token verification failed.");
    return { uid: user.localId, name: (user.displayName || safeName).slice(0, 24) };
  }

  if (!rawUid || !/^[a-zA-Z0-9_\-]{3,128}$/.test(rawUid)) {
    throw new Error("Invalid player UID.");
  }
  return { uid: rawUid, name: safeName };
}

function clearRoomTimers(room) {
  if (room.simTimer) {
    clearInterval(room.simTimer);
    room.simTimer = null;
  }
  if (room.countdownTimer) {
    clearInterval(room.countdownTimer);
    room.countdownTimer = null;
  }
  for (const p of [room.p1, room.p2]) {
    if (p && p.reconnectTimer) {
      clearTimeout(p.reconnectTimer);
      p.reconnectTimer = null;
    }
  }
}

function destroyRoom(roomId) {
  const room = rooms.get(roomId);
  if (!room) return;
  clearRoomTimers(room);
  codeToRoomId.delete(room.roomCode);
  rooms.delete(roomId);
  sendLobbyList();
}

function cancelCountdown(room, reason = "Countdown dibatalkan.") {
  if (room.status !== "countdown") return;
  if (room.countdownTimer) {
    clearInterval(room.countdownTimer);
    room.countdownTimer = null;
  }
  room.status = "waiting";
  room.countdown = 0;
  broadcastRoom(room, { type: "countdown_cancelled", reason });
  broadcastRoom(room, { type: "room_update", room: roomSummary(room) });
  sendLobbyList();
}

function startCountdownAndMatch(room) {
  if (!room.p1 || !room.p2 || !room.p1.ready || !room.p2.ready) return;
  if (room.status !== "waiting" && room.status !== "finished") return;
  clearRoomTimers(room);
  room.status = "countdown";
  room.countdown = 3;
  room.rematchVotes.clear();
  broadcastRoom(room, { type: "room_update", room: roomSummary(room) });
  broadcastRoom(room, { type: "countdown", seconds: room.countdown });
  sendLobbyList();

  room.countdownTimer = setInterval(() => {
    // Abort safely if a player disconnected or unreadied mid-countdown
    if (!room.p1?.connected || !room.p2?.connected) {
      cancelCountdown(room, "Pemain terputus saat countdown.");
      return;
    }
    if (!room.p1.ready || !room.p2.ready) {
      cancelCountdown(room, "Pemain membatalkan status Ready.");
      return;
    }
    room.countdown -= 1;
    if (room.countdown > 0) {
      broadcastRoom(room, { type: "countdown", seconds: room.countdown });
    } else {
      clearInterval(room.countdownTimer);
      room.countdownTimer = null;
      startAuthoritativeSimulation(room);
    }
  }, 1000);
}

function startAuthoritativeSimulation(room) {
  room.status = "in_progress";
  room.match = new AuthoritativeMatch(room.p1.fighterId, room.p2.fighterId, 99);
  room.inputs = [sanitizeInput(null), sanitizeInput(null)];
  let lastTs = Date.now();

  broadcastRoom(room, { type: "room_update", room: roomSummary(room) });
  broadcastRoom(room, {
    type: "match_start",
    roomId: room.roomId,
    arenaId: room.arenaId,
    p1FighterId: room.p1.fighterId,
    p2FighterId: room.p2.fighterId,
    snapshot: room.match.buildSnapshot(),
  });

  room.simTimer = setInterval(() => {
    const now = Date.now();
    const dt = (now - lastTs) / 1000;
    lastTs = now;

    // Pause simulation gracefully while one player is reconnecting
    if (!room.p1?.connected || !room.p2?.connected) return;

    const wasHitstop = room.match.hitstopTimer > 0;
    const wasFighting = room.match.phase === "FIGHTING";
    room.match.step(dt, room.inputs[0], room.inputs[1]);

    // Only clear one-shot triggers when the simulation actually consumed them (never drop inputs pressed during hitstop)
    if (!wasHitstop && wasFighting) {
      for (let i = 0; i < 2; i++) {
        room.inputs[i].jump = false;
        room.inputs[i].dodge = false;
        room.inputs[i].light = false;
        room.inputs[i].heavy = false;
        room.inputs[i].abilityIndex = null;
      }
    }

    if (room.match.tickCount % BROADCAST_EVERY_TICKS === 0 || room.match.phase === "MATCH_OVER") {
      broadcastRoom(room, { type: "state_snapshot", snapshot: room.match.buildSnapshot() });
    }

    if (room.match.phase === "MATCH_OVER") {
      clearInterval(room.simTimer);
      room.simTimer = null;
      room.status = "finished";
      room.p1.ready = false;
      room.p2.ready = false;
      const winnerSlot = room.match.winnerSlot ?? 0;
      const winnerUid = winnerSlot === 0 ? room.p1.uid : room.p2.uid;
      broadcastRoom(room, {
        type: "match_result",
        result: {
          roomId: room.roomId,
          arenaId: room.arenaId,
          winnerSlot,
          winnerUid,
          p1Uid: room.p1.uid,
          p2Uid: room.p2.uid,
          p1FighterId: room.p1.fighterId,
          p2FighterId: room.p2.fighterId,
          roundsWonP1: room.match.p1.roundsWon,
          roundsWonP2: room.match.p2.roundsWon,
          maxComboP1: room.match.p1.maxCombo,
          maxComboP2: room.match.p2.maxCombo,
          damageDealtP1: Math.round(room.match.p1.totalDamageDealt),
          damageDealtP2: Math.round(room.match.p2.totalDamageDealt),
          finalTimeRemaining: Math.round(room.match.roundTimeRemaining),
          serverVerified: true,
        },
      });
      broadcastRoom(room, { type: "room_update", room: roomSummary(room) });
    }
  }, SIM_TICK_MS);
}

function getPlayerSlot(room, uid) {
  if (room.p1 && room.p1.uid === uid) return 0;
  if (room.p2 && room.p2.uid === uid) return 1;
  return -1;
}

function handleDisconnect(conn) {
  if (!conn.open) return;
  conn.open = false;
  connections.delete(conn);

  if (conn.roomId) {
    const room = rooms.get(conn.roomId);
    if (room) {
      const slot = getPlayerSlot(room, conn.uid);
      const player = slot === 0 ? room.p1 : slot === 1 ? room.p2 : null;
      if (player && player.conn === conn) {
        player.connected = false;
        player.conn = null;
        broadcastRoom(room, { type: "opponent_status", connected: false, graceMs: RECONNECT_GRACE_MS });
        broadcastRoom(room, { type: "room_update", room: roomSummary(room) });

        player.reconnectTimer = setTimeout(() => {
          if (player.connected) return;
          if (room.status === "in_progress" && room.match) {
            const forfeitWinnerSlot = slot === 0 ? 1 : 0;
            const winnerPlayer = forfeitWinnerSlot === 0 ? room.p1 : room.p2;
            clearRoomTimers(room);
            room.status = "finished";
            if (winnerPlayer) {
              broadcastRoom(room, {
                type: "match_result",
                result: {
                  roomId: room.roomId,
                  arenaId: room.arenaId,
                  winnerSlot: forfeitWinnerSlot,
                  winnerUid: winnerPlayer.uid,
                  p1Uid: room.p1?.uid || "",
                  p2Uid: room.p2?.uid || "",
                  p1FighterId: room.p1?.fighterId || "rafly",
                  p2FighterId: room.p2?.fighterId || "hasif",
                  roundsWonP1: forfeitWinnerSlot === 0 ? 2 : room.match.p1.roundsWon,
                  roundsWonP2: forfeitWinnerSlot === 1 ? 2 : room.match.p2.roundsWon,
                  maxComboP1: room.match.p1.maxCombo,
                  maxComboP2: room.match.p2.maxCombo,
                  damageDealtP1: Math.round(room.match.p1.totalDamageDealt),
                  damageDealtP2: Math.round(room.match.p2.totalDamageDealt),
                  finalTimeRemaining: Math.round(room.match.roundTimeRemaining),
                  forfeit: true,
                  serverVerified: true,
                },
              });
            }
          } else {
            leaveRoom(conn, true);
          }
        }, RECONNECT_GRACE_MS);
        player.reconnectTimer.unref?.();
      }
    }
  }
  sendLobbyList();
}

function leaveRoom(conn, silentIfMissing = false) {
  const room = rooms.get(conn.roomId);
  if (!room) {
    conn.roomId = null;
    if (!silentIfMissing) sendJson(conn, { type: "left_room" });
    return;
  }
  const slot = getPlayerSlot(room, conn.uid);
  conn.roomId = null;
  if (slot === 0) {
    if (room.p2 && room.p2.connected) {
      room.p1 = room.p2;
      room.p2 = null;
      room.p1.ready = false;
      room.rematchVotes.clear();
      clearRoomTimers(room);
      room.status = "waiting";
      broadcastRoom(room, { type: "room_update", room: roomSummary(room) });
    } else {
      destroyRoom(room.roomId);
      sendJson(conn, { type: "left_room" });
      return;
    }
  } else if (slot === 1) {
    room.p2 = null;
    room.rematchVotes.clear();
    clearRoomTimers(room);
    room.status = "waiting";
    if (room.p1) room.p1.ready = false;
    broadcastRoom(room, { type: "room_update", room: roomSummary(room) });
  }
  sendJson(conn, { type: "left_room" });
  sendLobbyList();
}

async function handleMessage(conn, rawText) {
  let msg;
  try {
    msg = JSON.parse(rawText);
  } catch {
    return sendJson(conn, { type: "error", message: "Malformed JSON payload." });
  }
  if (!msg || typeof msg.type !== "string") return;

  if (msg.type === "ping") {
    return sendJson(conn, { type: "pong", clientTs: Number(msg.clientTs) || Date.now(), serverTs: Date.now() });
  }

  if (msg.type === "auth") {
    try {
      const identity = await verifyIdentityToken(msg);
      conn.uid = identity.uid;
      conn.name = identity.name;
      conn.fighterId = isValidFighterId(msg.fighterId) ? msg.fighterId : "rafly";
      conn.rankPoints = Number.isFinite(msg.rankPoints) ? Math.max(0, Math.min(99999, Math.floor(msg.rankPoints))) : 1000;
      conn.authenticated = true;
      const players = buildOnlineRoster();
      sendJson(conn, {
        type: "auth_ok",
        uid: conn.uid,
        displayName: conn.name,
        onlinePlayers: players.length,
        players,
      });
      sendLobbyList();
    } catch (err) {
      sendJson(conn, { type: "error", code: "AUTH_FAILED", message: err.message || "Autentikasi gagal." });
    }
    return;
  }

  if (!conn.authenticated) {
    return sendJson(conn, { type: "error", message: "Authenticate first." });
  }

  // Separate high-frequency combat inputs from lobby control rate limits
  if (msg.type === "player_input") {
    if (!checkRateLimit(conn, "input", MAX_INPUT_HZ)) return;
    const room = rooms.get(conn.roomId);
    if (!room || room.status !== "in_progress" || !room.match || room.match.phase !== "FIGHTING") return;
    const slot = getPlayerSlot(room, conn.uid);
    if (slot < 0) return;

    // Server explicitly ignores any client-provided health, damage, energy, or coordinates
    const clean = sanitizeInput(msg.input);
    const current = room.inputs[slot];
    // Preserve unconsumed one-shot triggers between broadcast ticks
    room.inputs[slot] = {
      moveLeft: clean.moveLeft,
      moveRight: clean.moveRight,
      block: clean.block,
      jump: current.jump || clean.jump,
      dodge: current.dodge || clean.dodge,
      light: current.light || clean.light,
      heavy: current.heavy || clean.heavy,
      abilityIndex: clean.abilityIndex !== null ? clean.abilityIndex : current.abilityIndex,
      seq: Math.max(current.seq, clean.seq),
    };
    return;
  }

  if (!checkRateLimit(conn, "ctrl", MAX_CONTROL_HZ)) {
    return sendJson(conn, { type: "error", message: "Too many requests." });
  }

  switch (msg.type) {
    case "list_rooms": {
      sendLobbyList(conn);
      break;
    }

    case "update_presence": {
      if (isValidFighterId(msg.fighterId)) {
        conn.fighterId = msg.fighterId;
      }
      if (typeof msg.displayName === "string") {
        const cleanName = msg.displayName.trim().slice(0, 24);
        if (cleanName.length >= 1) conn.name = cleanName;
      }
      if (Number.isFinite(msg.rankPoints)) {
        conn.rankPoints = Math.max(0, Math.min(99999, Math.floor(msg.rankPoints)));
      }
      sendLobbyList();
      break;
    }

    case "quick_match": {
      const fighterId = isValidFighterId(msg.fighterId) ? msg.fighterId : (conn.fighterId || "rafly");
      const arenaId = isValidArenaId(msg.arenaId) ? msg.arenaId : "citadel";
      conn.fighterId = fighterId;

      if (conn.roomId) leaveRoom(conn, true);

      // Pair immediately with the first open waiting room hosted by another player
      let matchedRoom = null;
      for (const r of rooms.values()) {
        if (r.status === "waiting" && r.p1 && !r.p2 && r.p1.connected && r.p1.uid !== conn.uid) {
          matchedRoom = r;
          break;
        }
      }

      if (matchedRoom) {
        const reconnectToken = crypto.randomBytes(24).toString("hex");
        matchedRoom.p2 = {
          uid: conn.uid,
          name: conn.name,
          fighterId,
          ready: false,
          connected: true,
          reconnectToken,
          conn,
          reconnectTimer: null,
        };
        conn.roomId = matchedRoom.roomId;
        sendJson(conn, { type: "room_joined", slot: 1, reconnectToken, quickMatched: true, room: roomSummary(matchedRoom) });
        broadcastRoom(matchedRoom, { type: "room_update", room: roomSummary(matchedRoom) });
        sendLobbyList();
        break;
      }

      // Otherwise create a new waiting lobby so the next Quick Match player pairs instantly
      const roomId = crypto.randomUUID();
      const roomCode = generateRoomCode();
      const reconnectToken = crypto.randomBytes(24).toString("hex");
      const room = {
        roomId,
        roomCode,
        roomName: `Quick Duel • ${conn.name}`.slice(0, 32),
        arenaId,
        status: "waiting",
        countdown: 0,
        rematchVotes: new Set(),
        p1: { uid: conn.uid, name: conn.name, fighterId, ready: false, connected: true, reconnectToken, conn, reconnectTimer: null },
        p2: null,
        match: null,
        inputs: [sanitizeInput(null), sanitizeInput(null)],
        simTimer: null,
        countdownTimer: null,
      };
      rooms.set(roomId, room);
      codeToRoomId.set(roomCode, roomId);
      conn.roomId = roomId;

      sendJson(conn, { type: "room_joined", slot: 0, reconnectToken, quickMatched: true, room: roomSummary(room) });
      sendLobbyList();
      break;
    }

    case "create_room": {
      if (conn.roomId) leaveRoom(conn, true);
      const roomName = typeof msg.roomName === "string" ? msg.roomName.trim().slice(0, 32) : "Legends Arena";
      if (roomName.length < 2) {
        return sendJson(conn, { type: "error", code: "INVALID_ROOM_NAME", message: "Nama room minimal 2 karakter." });
      }
      const fighterId = isValidFighterId(msg.fighterId) ? msg.fighterId : (conn.fighterId || "rafly");
      const arenaId = isValidArenaId(msg.arenaId) ? msg.arenaId : "citadel";
      conn.fighterId = fighterId;
      const roomId = crypto.randomUUID();
      const roomCode = generateRoomCode();
      const reconnectToken = crypto.randomBytes(24).toString("hex");

      const room = {
        roomId,
        roomCode,
        roomName,
        arenaId,
        status: "waiting",
        countdown: 0,
        rematchVotes: new Set(),
        p1: { uid: conn.uid, name: conn.name, fighterId, ready: false, connected: true, reconnectToken, conn, reconnectTimer: null },
        p2: null,
        match: null,
        inputs: [sanitizeInput(null), sanitizeInput(null)],
        simTimer: null,
        countdownTimer: null,
      };
      rooms.set(roomId, room);
      codeToRoomId.set(roomCode, roomId);
      conn.roomId = roomId;

      sendJson(conn, { type: "room_joined", slot: 0, reconnectToken, room: roomSummary(room) });
      sendLobbyList();
      break;
    }

    case "join_room": {
      const rawCode = typeof msg.roomCode === "string" ? msg.roomCode.trim() : "";
      const normCode = rawCode.toUpperCase().replace(/[^A-Z0-9]/g, "");
      const directRoomId = typeof msg.roomId === "string" ? msg.roomId.trim() : "";

      let room = null;
      if (directRoomId) {
        room = rooms.get(directRoomId) || null;
      }
      if (!room && normCode.length > 0) {
        const byCodeId = codeToRoomId.get(normCode);
        if (byCodeId) {
          room = rooms.get(byCodeId) || null;
        } else {
          // Also allow entering full UUID or unique prefix of roomId
          const lowerRaw = rawCode.toLowerCase();
          for (const [id, r] of rooms.entries()) {
            if (id.toLowerCase() === lowerRaw || (lowerRaw.length >= 6 && id.toLowerCase().startsWith(lowerRaw))) {
              room = r;
              break;
            }
          }
        }
      }

      if (!room) {
        return sendJson(conn, {
          type: "error",
          code: "ROOM_NOT_FOUND",
          message: "Kode room salah atau room tidak ditemukan.",
        });
      }

      // Check reconnect via exact player UID & reconnectToken
      const existingSlot = getPlayerSlot(room, conn.uid);
      if (existingSlot >= 0) {
        const player = existingSlot === 0 ? room.p1 : room.p2;
        if (typeof msg.reconnectToken !== "string" || msg.reconnectToken !== player.reconnectToken) {
          return sendJson(conn, {
            type: "error",
            code: "INVALID_RECONNECT_TOKEN",
            message: "Invalid reconnect token.",
          });
        }
        if (player.reconnectTimer) {
          clearTimeout(player.reconnectTimer);
          player.reconnectTimer = null;
        }
        player.conn = conn;
        player.connected = true;
        conn.roomId = room.roomId;
        sendJson(conn, { type: "room_joined", slot: existingSlot, reconnectToken: player.reconnectToken, room: roomSummary(room) });
        if (room.match) {
          sendJson(conn, { type: "state_snapshot", snapshot: room.match.buildSnapshot() });
        }
        broadcastRoom(room, { type: "opponent_status", connected: true, graceMs: 0 });
        broadcastRoom(room, { type: "room_update", room: roomSummary(room) });
        sendLobbyList();
        return;
      }

      if (room.p2) {
        return sendJson(conn, {
          type: "error",
          code: "ROOM_FULL",
          message: "Room sudah penuh (2/2 pemain).",
        });
      }
      if (room.status !== "waiting") {
        return sendJson(conn, {
          type: "error",
          code: "MATCH_IN_PROGRESS",
          message: "Pertandingan di room ini sudah dimulai.",
        });
      }
      if (conn.roomId) leaveRoom(conn, true);

      const fighterId = isValidFighterId(msg.fighterId) ? msg.fighterId : (conn.fighterId || "hasif");
      conn.fighterId = fighterId;
      const reconnectToken = crypto.randomBytes(24).toString("hex");
      room.p2 = { uid: conn.uid, name: conn.name, fighterId, ready: false, connected: true, reconnectToken, conn, reconnectTimer: null };
      conn.roomId = room.roomId;

      sendJson(conn, { type: "room_joined", slot: 1, reconnectToken, room: roomSummary(room) });
      broadcastRoom(room, { type: "room_update", room: roomSummary(room) });
      sendLobbyList();
      break;
    }

    case "select_fighter": {
      const room = rooms.get(conn.roomId);
      if (!room || (room.status !== "waiting" && room.status !== "finished")) return;
      if (!isValidFighterId(msg.fighterId)) {
        return sendJson(conn, { type: "error", code: "INVALID_FIGHTER", message: "Fighter tidak valid." });
      }
      const slot = getPlayerSlot(room, conn.uid);
      conn.fighterId = msg.fighterId;
      if (slot === 0) room.p1.fighterId = msg.fighterId;
      else if (slot === 1) room.p2.fighterId = msg.fighterId;
      else return;
      broadcastRoom(room, { type: "room_update", room: roomSummary(room) });
      sendLobbyList();
      break;
    }

    case "select_arena": {
      const room = rooms.get(conn.roomId);
      if (!room || (room.status !== "waiting" && room.status !== "finished")) return;
      if (getPlayerSlot(room, conn.uid) !== 0) return; // Host only
      if (!isValidArenaId(msg.arenaId)) {
        return sendJson(conn, { type: "error", code: "INVALID_ARENA", message: "Arena tidak valid." });
      }
      room.arenaId = msg.arenaId;
      broadcastRoom(room, { type: "room_update", room: roomSummary(room) });
      sendLobbyList();
      break;
    }

    case "set_ready": {
      const room = rooms.get(conn.roomId);
      if (!room || (room.status !== "waiting" && room.status !== "countdown")) return;
      const slot = getPlayerSlot(room, conn.uid);
      const nextReady = msg.ready === true;
      if (slot === 0) room.p1.ready = nextReady;
      else if (slot === 1) room.p2.ready = nextReady;
      else return;

      // Cancel active countdown immediately if either player switches back to Not Ready
      if (room.status === "countdown" && !nextReady) {
        cancelCountdown(room, `${conn.name} membatalkan status Ready.`);
        return;
      }

      broadcastRoom(room, { type: "room_update", room: roomSummary(room) });

      // Automatically start synchronized server countdown as soon as both players are Ready!
      if (room.status === "waiting" && room.p1 && room.p2 && room.p1.ready && room.p2.ready) {
        startCountdownAndMatch(room);
      }
      break;
    }

    case "start_match": {
      const room = rooms.get(conn.roomId);
      if (!room || room.status !== "waiting") return;
      if (getPlayerSlot(room, conn.uid) !== 0) {
        return sendJson(conn, { type: "error", code: "HOST_ONLY", message: "Hanya host yang dapat memulai pertandingan." });
      }
      if (!room.p1?.ready || !room.p2?.ready) {
        return sendJson(conn, { type: "error", code: "NOT_READY", message: "Kedua pemain harus menekan Ready terlebih dahulu." });
      }
      startCountdownAndMatch(room);
      break;
    }

    case "request_rematch": {
      const room = rooms.get(conn.roomId);
      if (!room || room.status !== "finished") return;
      if (!room.p1 || !room.p2 || !room.p1.connected || !room.p2.connected) {
        return sendJson(conn, { type: "error", code: "OPPONENT_LEFT", message: "Lawan sudah meninggalkan room atau terputus." });
      }
      const slot = getPlayerSlot(room, conn.uid);
      if (slot < 0) return;
      room.rematchVotes.add(conn.uid);
      broadcastRoom(room, { type: "room_update", room: roomSummary(room) });
      if (room.rematchVotes.size >= 2) {
        room.p1.ready = true;
        room.p2.ready = true;
        startCountdownAndMatch(room);
      }
      break;
    }

    case "leave_room": {
      leaveRoom(conn);
      break;
    }

    default:
      sendJson(conn, { type: "error", code: "UNKNOWN_COMMAND", message: "Perintah tidak dikenali." });
  }
}

function parseFrames(buffer, onText, onClose) {
  let offset = 0;
  while (offset + 2 <= buffer.length) {
    const b0 = buffer[offset];
    const b1 = buffer[offset + 1];
    const opcode = b0 & 0x0f;
    const masked = (b1 & 0x80) !== 0;
    let payloadLen = b1 & 0x7f;
    let headerLen = 2;

    if (payloadLen === 126) {
      if (offset + 4 > buffer.length) break;
      payloadLen = buffer.readUInt16BE(offset + 2);
      headerLen = 4;
    } else if (payloadLen === 127) {
      if (offset + 10 > buffer.length) break;
      const bigLen = buffer.readBigUInt64BE(offset + 2);
      if (bigLen > BigInt(MAX_FRAME_BYTES)) {
        onClose();
        return Buffer.alloc(0);
      }
      payloadLen = Number(bigLen);
      headerLen = 10;
    }

    if (payloadLen > MAX_FRAME_BYTES) {
      onClose();
      return Buffer.alloc(0);
    }

    const maskLen = masked ? 4 : 0;
    if (offset + headerLen + maskLen + payloadLen > buffer.length) break;

    let payload = buffer.subarray(offset + headerLen + maskLen, offset + headerLen + maskLen + payloadLen);
    if (masked) {
      const mask = buffer.subarray(offset + headerLen, offset + headerLen + 4);
      const unmasked = Buffer.alloc(payloadLen);
      for (let i = 0; i < payloadLen; i++) unmasked[i] = payload[i] ^ mask[i & 3];
      payload = unmasked;
    }

    offset += headerLen + maskLen + payloadLen;

    if (opcode === 0x08) {
      if (typeof onText === "function") {
        onText(null, Buffer.from([0x88, 0x00]));
      }
      onClose();
      return Buffer.alloc(0);
    } else if (opcode === 0x09) {
      // Reply with pong frame if caller supplied handler
      if (typeof onText === "function" && payload.length <= 125) {
        const pongFrame = Buffer.concat([Buffer.from([0x8a, payload.length]), payload]);
        onText(null, pongFrame);
      }
    } else if (opcode === 0x01) {
      onText(payload.toString("utf8"), null);
    }
  }
  return buffer.subarray(offset);
}

export function createMultiplayerServer() {
  const server = http.createServer((req, res) => {
    const origin = req.headers.origin;
    if (origin && ALLOWED_ORIGINS.length > 0 && ALLOWED_ORIGINS.includes(origin)) {
      res.setHeader("Access-Control-Allow-Origin", origin);
      res.setHeader("Vary", "Origin");
    }
    if (req.url === "/health" && req.method === "GET") {
      let inProgressMatches = 0;
      for (const r of rooms.values()) {
        if (r.status === "in_progress") inProgressMatches += 1;
      }
      res.writeHead(200, { "Content-Type": "application/json" });
      res.end(
        JSON.stringify({
          status: "ok",
          service: "mamsya-combat-multiplayer-server",
          uptimeSec: Math.round(process.uptime()),
          onlinePlayers: buildOnlineRoster().length,
          openSockets: connections.size,
          activeRooms: rooms.size,
          inProgressMatches,
          originAllowListActive: ALLOWED_ORIGINS.length > 0,
          firebaseTokenVerification: VERIFY_FIREBASE_TOKENS,
        })
      );
      return;
    }
    const cleanPath = (req.url || "/").split("?")[0];
    if ((cleanPath === "/" || cleanPath === "/index.html" || cleanPath === "/mamsya-combat.html") && req.method === "GET") {
      if (fs.existsSync(WEB_HTML_PATH)) {
        res.writeHead(200, { "Content-Type": "text/html; charset=utf-8" });
        fs.createReadStream(WEB_HTML_PATH).pipe(res);
        return;
      }
    }
    res.writeHead(404, { "Content-Type": "application/json" });
    res.end(JSON.stringify({ error: "Not Found" }));
  });

  server.on("upgrade", (req, socket) => {
    const origin = req.headers.origin;
    if (origin && ALLOWED_ORIGINS.length > 0 && !ALLOWED_ORIGINS.includes(origin)) {
      socket.write("HTTP/1.1 403 Forbidden\r\n\r\n");
      socket.destroy();
      return;
    }

    const wsKey = req.headers["sec-websocket-key"];
    if (!wsKey || typeof wsKey !== "string") {
      socket.write("HTTP/1.1 400 Bad Request\r\n\r\n");
      socket.destroy();
      return;
    }

    const accept = crypto
      .createHash("sha1")
      .update(`${wsKey}258EAFA5-E914-47DA-95CA-C5AB0DC85B11`)
      .digest("base64");

    socket.write(
      "HTTP/1.1 101 Switching Protocols\r\n" +
        "Upgrade: websocket\r\n" +
        "Connection: Upgrade\r\n" +
        `Sec-WebSocket-Accept: ${accept}\r\n\r\n`
    );

    const conn = {
      socket,
      open: true,
      authenticated: false,
      uid: "",
      name: "Challenger",
      roomId: null,
      rateBuckets: new Map(),
      recvBuf: Buffer.alloc(0),
    };
    connections.add(conn);

    socket.on("data", (chunk) => {
      conn.recvBuf = Buffer.concat([conn.recvBuf, chunk]);
      if (conn.recvBuf.length > MAX_FRAME_BYTES * 4) {
        socket.destroy();
        return;
      }
      conn.recvBuf = parseFrames(
        conn.recvBuf,
        (text, rawReply) => {
          if (rawReply) {
            if (!socket.destroyed) socket.write(rawReply);
            return;
          }
          handleMessage(conn, text).catch(() => {});
        },
        () => socket.end()
      );
    });

    socket.on("close", () => handleDisconnect(conn));
    socket.on("error", () => handleDisconnect(conn));
  });

  server.on("close", () => {
    for (const room of rooms.values()) {
      clearRoomTimers(room);
    }
    rooms.clear();
    codeToRoomId.clear();
  });

  return server;
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  const server = createMultiplayerServer();
  server.listen(PORT, HOST, () => {
    console.log(
      `MAMSYA COMBAT authoritative server listening on ws://${HOST}:${PORT} ` +
        `(firebaseVerify=${VERIFY_FIREBASE_TOKENS}, allowedOrigins=${ALLOWED_ORIGINS.length || "ANY"})`
    );
  });

  const shutdown = (signal) => {
    console.log(`Received ${signal}, shutting down gracefully...`);
    for (const c of connections) {
      try {
        c.socket.write(Buffer.from([0x88, 0x00]));
        c.socket.end();
      } catch {
        // Ignore close errors during shutdown
      }
    }
    server.close(() => process.exit(0));
    setTimeout(() => process.exit(0), 5000).unref?.();
  };

  process.on("SIGTERM", () => shutdown("SIGTERM"));
  process.on("SIGINT", () => shutdown("SIGINT"));
}
