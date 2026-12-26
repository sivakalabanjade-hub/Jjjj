const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_driver_1";
const BOB_UID = "bob_driver_2";
const CAROL_UID = "carol_outsider_3";
const ROOM_ID = "HZ9K4P";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function baseConvoy(overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    roomCode: ROOM_ID,
    name: "Sunset Coastal Run",
    hostUid: ALICE_UID,
    biomeId: "COASTAL",
    modeId: "FREE_ROAM",
    cityName: "",
    targetLat: 36.2704,
    targetLng: -121.8081,
    waypointX: 250.0,
    waypointZ: -400.0,
    memberUids: [ALICE_UID],
    maxPlayers: 8,
    publicRoom: true,
    active: true,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function basePresence(uid, memberUids, overrides = {}) {
  return {
    userId: uid,
    roomId: ROOM_ID,
    displayName: "Horizon Driver",
    vehicleId: "SUPERCAR",
    paintHex: -670173,
    posX: 12.5,
    posY: 0.4,
    posZ: -88.2,
    lat: 36.2704,
    lng: -121.8081,
    yaw: 0.35,
    pitch: 0.01,
    roll: -0.02,
    speedKmh: 112.4,
    headlightsOn: true,
    onFoot: false,
    hornPulseAt: 0,
    memberUids,
    updatedAt: new Date(Date.now() - 1000),
    ...overrides,
  };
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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users cannot read or write convoys, players, or messages", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("convoys").where("publicRoom", "==", true).get());
  await assertFails(unauthDb.collection("convoys").doc(ROOM_ID).set(baseConvoy()));
  await assertFails(
    unauthDb
      .collection("convoys")
      .doc(ROOM_ID)
      .collection("players")
      .doc(ALICE_UID)
      .set(basePresence(ALICE_UID, [ALICE_UID]))
  );
});

test("Host can create, list public convoys, update waypoint, and reject ghost fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const roomRef = aliceDb.collection("convoys").doc(ROOM_ID);

  await assertSucceeds(roomRef.set(baseConvoy()));
  await assertSucceeds(aliceDb.collection("convoys").where("publicRoom", "==", true).get());
  await assertFails(aliceDb.collection("convoys").get());

  // Host updates waypoint
  await assertSucceeds(
    roomRef.update({
      waypointX: 600.0,
      waypointZ: -950.0,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field on create
  await assertFails(
    aliceDb.collection("convoys").doc("BAD123").set(
      baseConvoy({ roomCode: "BAD123", isVerified: true })
    )
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("convoys").doc("FUT123").set(
      baseConvoy({ roomCode: "FUT123", createdAt: new Date(Date.now() + 60000) })
    )
  );
});

test("Bob can join and leave convoy; Carol cannot hijack host or spoof identity", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const carolDb = testEnv.authenticatedContext(CAROL_UID).firestore();

  await assertSucceeds(aliceDb.collection("convoys").doc(ROOM_ID).set(baseConvoy()));

  // Bob joins
  await assertSucceeds(
    bobDb.collection("convoys").doc(ROOM_ID).update({
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // Bob cannot modify waypoint or hostUid
  await assertFails(
    bobDb.collection("convoys").doc(ROOM_ID).update({
      waypointX: 999.0,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    carolDb.collection("convoys").doc(ROOM_ID).update({
      hostUid: CAROL_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob leaves cleanly
  await assertSucceeds(
    bobDb.collection("convoys").doc(ROOM_ID).update({
      memberUids: [ALICE_UID],
      updatedAt: new Date(Date.now() - 400),
    })
  );
});

test("Player presence sync enforces ownership and memberUids list filter", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const carolDb = testEnv.authenticatedContext(CAROL_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("convoys").doc(ROOM_ID).set(baseConvoy({ memberUids: [ALICE_UID, BOB_UID] }))
  );

  const alicePlayerRef = aliceDb.collection("convoys").doc(ROOM_ID).collection("players").doc(ALICE_UID);
  await assertSucceeds(alicePlayerRef.set(basePresence(ALICE_UID, [ALICE_UID, BOB_UID])));

  // Bob can query presence docs containing his UID
  await assertSucceeds(
    bobDb
      .collection("convoys")
      .doc(ROOM_ID)
      .collection("players")
      .where("memberUids", "array-contains", BOB_UID)
      .get()
  );

  // Bob cannot overwrite Alice's pose
  await assertFails(
    bobDb
      .collection("convoys")
      .doc(ROOM_ID)
      .collection("players")
      .doc(ALICE_UID)
      .update({ posX: 999.0, updatedAt: new Date(Date.now() - 500) })
  );

  // Unfiltered list fails
  await assertFails(
    carolDb.collection("convoys").doc(ROOM_ID).collection("players").get()
  );

  // Non-member Carol cannot write presence into convoy
  await assertFails(
    carolDb
      .collection("convoys")
      .doc(ROOM_ID)
      .collection("players")
      .doc(CAROL_UID)
      .set(basePresence(CAROL_UID, [ALICE_UID, BOB_UID, CAROL_UID]))
  );
});

test("Chat messages are validated, immutable, and restricted to convoy members", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const carolDb = testEnv.authenticatedContext(CAROL_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("convoys").doc(ROOM_ID).set(baseConvoy({ memberUids: [ALICE_UID, BOB_UID] }))
  );

  const msgRef = aliceDb.collection("convoys").doc(ROOM_ID).collection("messages").doc("msg_1");
  await assertSucceeds(
    msgRef.set({
      roomId: ROOM_ID,
      userId: ALICE_UID,
      senderName: "Alice",
      text: "Follow me to the overlook!",
      messageType: "CHAT",
      memberUids: [ALICE_UID, BOB_UID],
      createdAt: new Date(Date.now() - 1000),
    })
  );

  // Bob can list messages where memberUids contains Bob
  await assertSucceeds(
    bobDb
      .collection("convoys")
      .doc(ROOM_ID)
      .collection("messages")
      .where("memberUids", "array-contains", BOB_UID)
      .get()
  );

  // Immutable: cannot update message
  await assertFails(msgRef.update({ text: "Tampered" }));

  // Carol cannot post into convoy
  await assertFails(
    carolDb.collection("convoys").doc(ROOM_ID).collection("messages").doc("msg_2").set({
      roomId: ROOM_ID,
      userId: CAROL_UID,
      senderName: "Carol",
      text: "Intruder!",
      messageType: "CHAT",
      memberUids: [CAROL_UID],
      createdAt: new Date(Date.now() - 1000),
    })
  );

  // Oversized message rejected
  await assertFails(
    aliceDb.collection("convoys").doc(ROOM_ID).collection("messages").doc("msg_3").set({
      roomId: ROOM_ID,
      userId: ALICE_UID,
      senderName: "Alice",
      text: "x".repeat(250),
      messageType: "CHAT",
      memberUids: [ALICE_UID, BOB_UID],
      createdAt: new Date(Date.now() - 1000),
    })
  );
});
