import assert from "node:assert/strict";
import { after, before, test } from "node:test";
import { AuthoritativeMatch } from "./matchSimulation.mjs";
import { createMultiplayerServer } from "./server.mjs";

let server;
let basePort;
let wsUrl;
let httpUrl;

function createWsClient(url) {
  return new Promise((resolve, reject) => {
    const ws = new WebSocket(url);
    const queue = [];
    const waiters = [];

    ws.addEventListener("message", (event) => {
      const msg = JSON.parse(event.data);
      const waiterIdx = waiters.findIndex((w) => w.predicate(msg));
      if (waiterIdx >= 0) {
        const w = waiters.splice(waiterIdx, 1)[0];
        clearTimeout(w.timer);
        w.resolve(msg);
      } else {
        queue.push(msg);
      }
    });

    ws.addEventListener("open", () => {
      resolve({
        ws,
        send(obj) {
          ws.send(JSON.stringify(obj));
        },
        waitFor(predicate, timeoutMs = 6000) {
          const hit = queue.findIndex(predicate);
          if (hit >= 0) {
            return Promise.resolve(queue.splice(hit, 1)[0]);
          }
          return new Promise((res, rej) => {
            const timer = setTimeout(() => {
              const idx = waiters.indexOf(entry);
              if (idx >= 0) waiters.splice(idx, 1);
              rej(new Error(`Timed out waiting for WebSocket message (${timeoutMs}ms)`));
            }, timeoutMs);
            const entry = { predicate, resolve: res, timer };
            waiters.push(entry);
          });
        },
        close() {
          ws.close();
        },
      });
    });

    ws.addEventListener("error", reject);
  });
}

before(async () => {
  server = createMultiplayerServer();
  await new Promise((resolve) => server.listen(0, "127.0.0.1", resolve));
  const addr = server.address();
  basePort = addr.port;
  wsUrl = `ws://127.0.0.1:${basePort}`;
  httpUrl = `http://127.0.0.1:${basePort}`;
});

after(async () => {
  if (server) {
    await new Promise((resolve) => server.close(resolve));
  }
});

test("Authoritative simulation verifies combat, collision, bounds, timer, KO, and full 2-round MATCH_OVER", () => {
  const match = new AuthoritativeMatch("rafly", "hasif", 99);
  assert.equal(match.phase, "ROUND_INTRO");

  // Advance through intro
  for (let i = 0; i < 60; i++) match.step(1 / 30, {}, {});
  assert.equal(match.phase, "FIGHTING");
  const startTimer = match.roundTimeRemaining;

  // Test hard arena wall bounds (left & right)
  for (let i = 0; i < 90; i++) match.step(1 / 30, { moveLeft: true }, { moveRight: true });
  assert.ok(match.p1.x >= 0.09, `P1 escaped left wall: ${match.p1.x}`);
  assert.ok(match.p2.x <= 0.91, `P2 escaped right wall: ${match.p2.x}`);
  assert.ok(match.roundTimeRemaining < startTimer - 2.0, "Match timer must tick down during FIGHTING");

  // Walk fighters together and exchange heavy attacks until MATCH_OVER (2 rounds won)
  let safetyTicks = 0;
  let sawKo = false;
  let sawRound2 = false;
  while (match.phase !== "MATCH_OVER" && safetyTicks < 6000) {
    safetyTicks += 1;
    const dist = Math.abs(match.p2.x - match.p1.x);
    const p1In =
      match.phase === "FIGHTING"
        ? dist > 0.14
          ? { moveRight: true, seq: safetyTicks }
          : { heavy: safetyTicks % 5 === 0, abilityIndex: match.p1.energy >= 85 ? 3 : null, seq: safetyTicks }
        : {};
    match.step(1 / 30, p1In, { seq: safetyTicks });
    if (match.phase === "KO_BANNER") sawKo = true;
    if (match.roundNumber === 2) sawRound2 = true;
  }

  assert.equal(sawKo, true, "Must trigger KO_BANNER when HP hits 0");
  assert.equal(sawRound2, true, "Must advance cleanly to Round 2");
  assert.equal(match.phase, "MATCH_OVER", "Must finish full best-of-3 match");
  assert.equal(match.winnerSlot, 0, "Active attacker P1 must win");
  assert.equal(match.p1.roundsWon, 2);
  assert.ok(match.p1.totalDamageDealt >= 2000, "Authoritative damage must accumulate");
});

test("Health endpoint, latency ping/pong, lobby roster, room errors, countdown, combat sync, and reconnect", async () => {
  const healthRes = await fetch(`${httpUrl}/health`);
  assert.equal(healthRes.status, 200);
  const health = await healthRes.json();
  assert.equal(health.status, "ok");
  assert.equal(health.service, "mamsya-combat-multiplayer-server");

  const c1 = await createWsClient(wsUrl);
  const c2 = await createWsClient(wsUrl);
  const c3 = await createWsClient(wsUrl);

  try {
    // 1. Authenticate 3 players
    c1.send({ type: "auth", uid: "player_one_uid", displayName: "RaflyHost", fighterId: "rafly", rankPoints: 1250 });
    c2.send({ type: "auth", uid: "player_two_uid", displayName: "HasifGuest", fighterId: "hasif", rankPoints: 1180 });
    c3.send({ type: "auth", uid: "player_three_uid", displayName: "Spectator", fighterId: "ismail", rankPoints: 1020 });

    await c1.waitFor((m) => m.type === "auth_ok");
    await c2.waitFor((m) => m.type === "auth_ok");
    await c3.waitFor((m) => m.type === "auth_ok");

    // 2. Latency RTT ping/pong test
    const pingSentAt = Date.now();
    c1.send({ type: "ping", clientTs: pingSentAt });
    const pong = await c1.waitFor((m) => m.type === "pong");
    const rttMs = Date.now() - pong.clientTs;
    assert.equal(pong.clientTs, pingSentAt);
    assert.ok(rttMs >= 0 && rttMs < 500, `Unexpected local RTT: ${rttMs}ms`);

    // Verify online roster lists all 3 authenticated players
    const rosterMsg = await c1.waitFor((m) => m.type === "lobby_list" && Array.isArray(m.players) && m.players.length === 3);
    assert.equal(rosterMsg.onlinePlayers, 3);

    // 3. Create Room A & verify wrong code + room full
    c1.send({ type: "create_room", roomName: "Legends Finals", fighterId: "rafly", arenaId: "citadel" });
    const joined1 = await c1.waitFor((m) => m.type === "room_joined");
    const roomCode = joined1.room.roomCode;
    const roomId = joined1.room.roomId;
    assert.equal(roomCode.length, 6);

    c2.send({ type: "join_room", roomCode: "ZZZZZZ", fighterId: "hasif" });
    await c2.waitFor((m) => m.type === "error" && m.code === "ROOM_NOT_FOUND");

    c2.send({ type: "join_room", roomCode, fighterId: "hasif" });
    const joined2 = await c2.waitFor((m) => m.type === "room_joined");
    const guestReconnectToken = joined2.reconnectToken;
    assert.equal(joined2.room.roomId, roomId);

    c3.send({ type: "join_room", roomCode, fighterId: "ismail" });
    await c3.waitFor((m) => m.type === "error" && m.code === "ROOM_FULL");

    // 4. Shared character selection + auto-countdown + cancel on Not Ready
    c1.send({ type: "select_fighter", fighterId: "hanif" });
    c2.send({ type: "select_fighter", fighterId: "rayyan" });
    await c1.waitFor((m) => m.type === "room_update" && m.room.p1.fighterId === "hanif" && m.room.p2.fighterId === "rayyan");

    c1.send({ type: "set_ready", ready: true });
    c2.send({ type: "set_ready", ready: true });
    await c1.waitFor((m) => m.type === "countdown" && m.seconds === 3);
    await c2.waitFor((m) => m.type === "countdown" && m.seconds === 3);

    c2.send({ type: "set_ready", ready: false });
    await c1.waitFor((m) => m.type === "countdown_cancelled");
    await c2.waitFor((m) => m.type === "countdown_cancelled");

    // 5. Re-ready -> synchronized match_start
    c2.send({ type: "set_ready", ready: true });
    const startMsg = await c1.waitFor((m) => m.type === "match_start", 5500);
    await c2.waitFor((m) => m.type === "match_start", 5500);
    assert.equal(startMsg.p1FighterId, "hanif");
    assert.equal(startMsg.p2FighterId, "rayyan");

    // Anti-cheat spoof rejected
    c1.send({ type: "player_input", input: { moveRight: true, health: 0, damage: 9999, seq: 1 } });
    const firstSnap = await c1.waitFor((m) => m.type === "state_snapshot", 3000);
    assert.equal(firstSnap.snapshot.p2.health, 1120);

    // 6. Simultaneous Room B via Quick Match with strict isolation
    let c3Leaked = false;
    c3.ws.addEventListener("message", (ev) => {
      const m = JSON.parse(ev.data);
      if (m.type === "state_snapshot" && m.snapshot?.p1?.fighterId === "hanif") c3Leaked = true;
    });
    c3.send({ type: "quick_match", fighterId: "ismail", arenaId: "forge" });
    const qmHost = await c3.waitFor((m) => m.type === "room_joined");
    assert.notEqual(qmHost.room.roomId, roomId);

    const c4 = await createWsClient(wsUrl);
    try {
      c4.send({ type: "auth", uid: "player_four_uid", displayName: "QuickRival", fighterId: "asif" });
      await c4.waitFor((m) => m.type === "auth_ok");
      c4.send({ type: "quick_match", fighterId: "asif", arenaId: "sanctum" });
      const qmGuest = await c4.waitFor((m) => m.type === "room_joined");
      assert.equal(qmGuest.room.roomId, qmHost.room.roomId);

      // Start Room B simultaneously so TWO real matches tick concurrently!
      c3.send({ type: "set_ready", ready: true });
      c4.send({ type: "set_ready", ready: true });
      await c3.waitFor((m) => m.type === "match_start", 5500);
      await c4.waitFor((m) => m.type === "match_start", 5500);

      const multiHealth = await (await fetch(`${httpUrl}/health`)).json();
      assert.equal(multiHealth.activeRooms, 2, "Server must isolate 2 simultaneous rooms");
      assert.equal(multiHealth.inProgressMatches, 2, "Both rooms must run concurrently");

      // Both matches advance independently
      const snapA = await c1.waitFor((m) => m.type === "state_snapshot" && m.snapshot.phase === "FIGHTING", 3500);
      const snapB = await c3.waitFor((m) => m.type === "state_snapshot" && m.snapshot.phase === "FIGHTING", 3500);
      assert.equal(snapA.snapshot.p1.fighterId, "hanif");
      assert.equal(snapB.snapshot.p1.fighterId, "ismail");
      assert.equal(c3Leaked, false, "Room A snapshots must NEVER leak to Room B");

      // Verify movement synchronization in Room A
      const beforeX = snapA.snapshot.p1.x;
      for (let s = 2; s <= 12; s++) {
        c1.send({ type: "player_input", input: { moveRight: true, seq: s } });
        await new Promise((r) => setTimeout(r, 35));
      }
      const afterSnap = await c1.waitFor((m) => m.type === "state_snapshot" && m.snapshot.p1.x > beforeX + 0.02, 2500);
      assert.ok(afterSnap.snapshot.p1.x > beforeX);

      // 7. Disconnect & Reconnect verification in Room A
      c2.close();
      await c1.waitFor((m) => m.type === "opponent_status" && m.connected === false, 3000);

      const c2Re = await createWsClient(wsUrl);
      try {
        c2Re.send({ type: "auth", uid: "player_two_uid", displayName: "HasifGuest" });
        await c2Re.waitFor((m) => m.type === "auth_ok");

        c2Re.send({ type: "join_room", roomCode, reconnectToken: "invalid_token" });
        await c2Re.waitFor((m) => m.type === "error" && m.code === "INVALID_RECONNECT_TOKEN");

        c2Re.send({ type: "join_room", roomCode, reconnectToken: guestReconnectToken });
        await c2Re.waitFor((m) => m.type === "room_joined");
        await c1.waitFor((m) => m.type === "opponent_status" && m.connected === true, 3000);

        c2Re.send({ type: "leave_room" });
        await c2Re.waitFor((m) => m.type === "left_room");
      } finally {
        c2Re.close();
      }
    } finally {
      c4.close();
    }
  } finally {
    c1.close();
    c2.close();
    c3.close();
  }
});
