const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";
const CHARLIE_UID = "charlie_789";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function ts(offsetMs = -2000) {
  return new Date(Date.now() + offsetMs);
}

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write profiles, rooms, or room players", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("rooms").where("memberUids", "array-contains", ALICE_UID).get());
  await assertFails(unauthDb.collection("rooms").doc("4821").get());
  await assertFails(
    unauthDb.collection("rooms").doc("4821").set({
      hostUid: ALICE_UID,
      code: "4821",
      mode: "PVP",
      status: "LOBBY",
      memberUids: [ALICE_UID],
      maxPlayers: 4,
      wave: 1,
      createdAt: ts(),
      updatedAt: ts(),
    })
  );
});

test("User profile isolation and strict schema validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = ts(-5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      callsign: "SHADOW-1",
      bestScore: 1200,
      totalKills: 18,
      onlineWins: 2,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      bestScore: 2400,
      updatedAt: ts(-500),
    })
  );

  // Cross-user read & write must fail
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      callsign: "HACKED",
      updatedAt: ts(-500),
    })
  );

  // Immutable createdAt tamper & ghost field must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: ts(-100),
      updatedAt: ts(-100),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: ts(-100),
    })
  );
});

test("Online rooms & room players parity, combat damage bounds, and terminal lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const created = ts(-10000);

  // Host creates room
  await assertSucceeds(
    aliceDb.collection("rooms").doc("BAKU1").set({
      hostUid: ALICE_UID,
      code: "BAKU1",
      mode: "PVP",
      status: "LOBBY",
      memberUids: [ALICE_UID],
      maxPlayers: 4,
      wave: 1,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Bob looks up room by exact code and joins memberUids
  await assertSucceeds(bobDb.collection("rooms").doc("BAKU1").get());
  await assertSucceeds(
    bobDb.collection("rooms").doc("BAKU1").update({
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: ts(-3000),
    })
  );

  // Filtered list query succeeds; unfiltered list fails
  await assertSucceeds(
    aliceDb.collection("rooms").where("memberUids", "array-contains", ALICE_UID).get()
  );
  await assertFails(charlieDb.collection("rooms").get());

  // Non-host Bob cannot start/change room status or mode
  await assertFails(
    bobDb.collection("rooms").doc("BAKU1").update({
      status: "ACTIVE",
      updatedAt: ts(-2000),
    })
  );

  // Host starts room
  await assertSucceeds(
    aliceDb.collection("rooms").doc("BAKU1").update({
      status: "ACTIVE",
      updatedAt: ts(-2000),
    })
  );

  // Players create their own subcollection pose docs with denormalized memberUids
  const basePlayer = {
    roomId: "BAKU1",
    playerUid: ALICE_UID,
    memberUids: [ALICE_UID, BOB_UID],
    callsign: "ALPHA",
    x: 0.0,
    y: 1.65,
    z: 13.5,
    yaw: 0.0,
    pitch: 0.0,
    crouch: 0.0,
    leanRoll: 0.0,
    weapon: "M4A1",
    hp: 100,
    alive: true,
    kills: 0,
    deaths: 0,
    shotSeq: 0,
    createdAt: created,
    updatedAt: created,
  };
  await assertSucceeds(
    aliceDb.collection("rooms").doc("BAKU1").collection("players").doc(ALICE_UID).set(basePlayer)
  );
  await assertSucceeds(
    bobDb.collection("rooms").doc("BAKU1").collection("players").doc(BOB_UID).set({
      ...basePlayer,
      playerUid: BOB_UID,
      callsign: "BRAVO",
      z: -12.0,
    })
  );

  // Member query succeeds; outsider Charlie cannot list unfiltered, read Alice's doc, or query Alice's membership
  await assertSucceeds(
    bobDb.collection("rooms").doc("BAKU1").collection("players")
      .where("memberUids", "array-contains", BOB_UID).get()
  );
  await assertFails(
    charlieDb.collection("rooms").doc("BAKU1").collection("players").get()
  );
  await assertFails(
    charlieDb.collection("rooms").doc("BAKU1").collection("players").doc(ALICE_UID).get()
  );
  await assertFails(
    charlieDb.collection("rooms").doc("BAKU1").collection("players")
      .where("memberUids", "array-contains", ALICE_UID).get()
  );

  // Bob can hit Alice (reducing hp/alive), but cannot teleport Alice or heal Alice above existing hp
  await assertSucceeds(
    bobDb.collection("rooms").doc("BAKU1").collection("players").doc(ALICE_UID).update({
      hp: 0,
      alive: false,
      updatedAt: ts(-1000),
    })
  );
  await assertFails(
    bobDb.collection("rooms").doc("BAKU1").collection("players").doc(ALICE_UID).update({
      x: 50.0,
      updatedAt: ts(-900),
    })
  );
  await assertFails(
    bobDb.collection("rooms").doc("BAKU1").collection("players").doc(ALICE_UID).update({
      hp: 100,
      alive: true,
      updatedAt: ts(-900),
    })
  );

  // Host finishes match -> terminal lock blocks further updates
  await assertSucceeds(
    aliceDb.collection("rooms").doc("BAKU1").update({
      status: "FINISHED",
      updatedAt: ts(-500),
    })
  );
  await assertFails(
    aliceDb.collection("rooms").doc("BAKU1").update({
      status: "ACTIVE",
      updatedAt: ts(-400),
    })
  );
});
