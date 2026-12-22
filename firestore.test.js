const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const HOST_UID = "host_rafly_1";
const GUEST_UID = "guest_hasif_2";
const STRANGER_UID = "stranger_3";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

function baseRoomPayload(overrides = {}) {
  const ts = new Date(Date.now() - 2000);
  return {
    roomCode: "MC7A2X",
    roomName: "Blood Citadel Duel",
    hostUid: HOST_UID,
    hostName: "RaflyCEO",
    hostFighterId: "rafly",
    hostReady: false,
    guestReady: false,
    arenaId: "citadel",
    status: "waiting",
    memberUids: [HOST_UID],
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

test("Unauthenticated users cannot read or write profiles or rooms", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("rooms").where("status", "==", "waiting").get());
  await assertFails(db.collection("users").doc(HOST_UID).get());
  await assertFails(db.collection("rooms").doc("room_1").set(baseRoomPayload()));
});

test("Player profile and match history are strictly owner-isolated", async () => {
  const hostDb = testEnv.authenticatedContext(HOST_UID).firestore();
  const strangerDb = testEnv.authenticatedContext(STRANGER_UID).firestore();
  const ts = new Date(Date.now() - 2000);

  await assertSucceeds(
    hostDb.collection("users").doc(HOST_UID).set({
      userId: HOST_UID,
      displayName: "RaflyCEO",
      favoriteFighterId: "rafly",
      wins: 0,
      losses: 0,
      rankPoints: 1000,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject ghost field & cross-user read
  await assertFails(
    hostDb.collection("users").doc(HOST_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(strangerDb.collection("users").doc(HOST_UID).get());

  // Valid owner update
  await assertSucceeds(
    hostDb.collection("users").doc(HOST_UID).update({
      wins: 1,
      rankPoints: 1025,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Personal match history create & list
  await assertSucceeds(
    hostDb.collection("users").doc(HOST_UID).collection("matches").doc("match_1").set({
      userId: HOST_UID,
      opponentName: "AI Knight",
      myFighterId: "hanif",
      opponentFighterId: "rayyan",
      arenaId: "forge",
      mode: "LOCAL_AI",
      outcome: "WIN",
      roundsWon: 2,
      roundsLost: 1,
      maxCombo: 6,
      damageDealt: 245,
      createdAt: ts,
    })
  );
  await assertSucceeds(
    hostDb.collection("users").doc(HOST_UID).collection("matches").get()
  );
  await assertFails(
    strangerDb.collection("users").doc(HOST_UID).collection("matches").get()
  );
});

test("Room lifecycle: create -> list -> join -> ready -> start -> finish -> terminal lock", async () => {
  const hostDb = testEnv.authenticatedContext(HOST_UID).firestore();
  const guestDb = testEnv.authenticatedContext(GUEST_UID).firestore();
  const strangerDb = testEnv.authenticatedContext(STRANGER_UID).firestore();

  // Host creates room (no @DocumentId `id` key)
  await assertSucceeds(hostDb.collection("rooms").doc("room_1").set(baseRoomPayload()));

  // Filtered waiting query succeeds; unfiltered query fails
  await assertSucceeds(guestDb.collection("rooms").where("status", "==", "waiting").get());
  await assertFails(guestDb.collection("rooms").get());

  // Reject future timestamp
  await assertFails(
    hostDb.collection("rooms").doc("room_future").set(
      baseRoomPayload({ createdAt: new Date(Date.now() + 60000), updatedAt: new Date(Date.now() + 60000) })
    )
  );

  // Reject invalid/legacy fighter ID
  await assertFails(
    hostDb.collection("rooms").doc("room_bad_fighter").set(
      baseRoomPayload({ hostFighterId: "malakor" })
    )
  );

  // Guest joins room with a valid new fighter ID
  await assertSucceeds(
    guestDb.collection("rooms").doc("room_1").update({
      guestUid: GUEST_UID,
      guestName: "HasifBrawler",
      guestFighterId: "hasif",
      guestReady: false,
      memberUids: [HOST_UID, GUEST_UID],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Both ready up
  await assertSucceeds(
    hostDb.collection("rooms").doc("room_1").update({
      hostReady: true,
      arenaId: "sanctum",
      updatedAt: new Date(Date.now() - 900),
    })
  );
  await assertSucceeds(
    guestDb.collection("rooms").doc("room_1").update({
      guestReady: true,
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // Guest cannot start match; Host can start match
  await assertFails(
    guestDb.collection("rooms").doc("room_1").update({
      status: "in_progress",
      updatedAt: new Date(Date.now() - 700),
    })
  );
  await assertSucceeds(
    hostDb.collection("rooms").doc("room_1").update({
      status: "in_progress",
      updatedAt: new Date(Date.now() - 600),
    })
  );

  // Stranger cannot finish or read in_progress room
  await assertFails(strangerDb.collection("rooms").doc("room_1").get());
  await assertFails(
    strangerDb.collection("rooms").doc("room_1").update({
      status: "finished",
      winnerUid: STRANGER_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Host finishes match
  await assertSucceeds(
    hostDb.collection("rooms").doc("room_1").update({
      status: "finished",
      winnerUid: HOST_UID,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Terminal state locked
  await assertFails(
    hostDb.collection("rooms").doc("room_1").update({
      winnerUid: GUEST_UID,
      updatedAt: new Date(Date.now() - 300),
    })
  );
});
