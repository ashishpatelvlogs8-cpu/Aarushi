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
const SAMPLE_KEY_HASH = "a1b2c3d4e5f6a1b2c3d4e5f6a1b2c3d4e5f6a1b2c3d4e5f6a1b2c3d4e5f6a1b2";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("public_profiles").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("voice_rooms").where("status", "==", "OPEN").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Hacker",
      username: "hacker",
      edition: "PLAY",
      accessVerified: false,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("UserProfile isolates PII email and blocks self-upgrade without valid Access Key", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      username: "alice_hud",
      email: "alice@example.com",
      edition: "PLAY",
      accessVerified: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Owner can edit displayName & username
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Patel",
      username: "alice_p",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user read & write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Spoof" }));

  // Self-upgrade to FULL without a claimed Access Key document is denied
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      edition: "FULL",
      accessVerified: true,
      accessKeyLastFour: "9999",
      accessKeyHash: SAMPLE_KEY_HASH,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Shadow field injection is denied
  await assertFails(
    aliceDb.collection("users").doc("alice_extra").set({
      userId: ALICE_UID,
      displayName: "Alice",
      username: "alice_x",
      edition: "PLAY",
      accessVerified: false,
      isAdmin: true,
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Access Key is non-listable and valid atomic claim upgrades user to FULL", async () => {
  const past = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      username: "alice_hud",
      edition: "PLAY",
      accessVerified: false,
      createdAt: past,
      updatedAt: past,
    });
    await adminDb.collection("access_keys").doc(SAMPLE_KEY_HASH).set({
      active: true,
      tier: "FULL",
      createdAt: past,
      updatedAt: past,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Cannot list access keys
  await assertFails(aliceDb.collection("access_keys").get());

  // Atomic batch claim + profile upgrade succeeds
  const batch = aliceDb.batch();
  const now = new Date(Date.now() - 1000);
  batch.update(aliceDb.collection("access_keys").doc(SAMPLE_KEY_HASH), {
    redeemedByUid: ALICE_UID,
    updatedAt: now,
  });
  batch.update(aliceDb.collection("users").doc(ALICE_UID), {
    edition: "FULL",
    accessVerified: true,
    accessKeyLastFour: "TEST",
    accessKeyHash: SAMPLE_KEY_HASH,
    updatedAt: now,
  });
  await assertSucceeds(batch.commit());

  // Another user cannot steal an already-redeemed key
  await assertFails(
    bobDb.collection("access_keys").doc(SAMPLE_KEY_HASH).update({
      redeemedByUid: BOB_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Voice Rooms enforce audioRecorded == false and participant ownership", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Attempting to create a room with audioRecorded: true MUST fail
  await assertFails(
    aliceDb.collection("voice_rooms").doc("room_bad").set({
      hostUid: ALICE_UID,
      hostName: "Alice",
      title: "Bad Room",
      roomCode: "BAD123",
      status: "OPEN",
      memberCount: 1,
      maxMembers: 8,
      audioRecorded: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid OPEN room with audioRecorded: false succeeds
  await assertSucceeds(
    aliceDb.collection("voice_rooms").doc("room_1").set({
      hostUid: ALICE_UID,
      hostName: "Alice",
      title: "Friends Hangout",
      description: "Live talk only",
      roomCode: "AARU42",
      status: "OPEN",
      memberCount: 1,
      maxMembers: 8,
      audioRecorded: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Aligned OPEN query succeeds; unfiltered query fails
  await assertSucceeds(aliceDb.collection("voice_rooms").where("status", "==", "OPEN").get());
  await assertFails(aliceDb.collection("voice_rooms").get());

  // Bob joins as himself (cannot impersonate Alice)
  await assertFails(
    bobDb.collection("voice_rooms").doc("room_1").collection("participants").doc(ALICE_UID).set({
      userId: ALICE_UID,
      roomId: "room_1",
      displayName: "Spoof",
      username: "spoof",
      muted: true,
      speaking: false,
      audioLevel: 0.0,
      joinedAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("voice_rooms").doc("room_1").collection("participants").doc(BOB_UID).set({
      userId: BOB_UID,
      roomId: "room_1",
      displayName: "Bob",
      username: "bob_hud",
      muted: false,
      speaking: true,
      audioLevel: 0.65,
      joinedAt: now,
      updatedAt: now,
    })
  );

  // Aligned participant list query succeeds
  await assertSucceeds(
    aliceDb
      .collection("voice_rooms")
      .doc("room_1")
      .collection("participants")
      .where("roomId", "==", "room_1")
      .get()
  );

  // Only Bob can update his own mute state
  await assertFails(
    aliceDb
      .collection("voice_rooms")
      .doc("room_1")
      .collection("participants")
      .doc(BOB_UID)
      .update({ muted: true, updatedAt: new Date(Date.now() - 500) })
  );
  await assertSucceeds(
    bobDb
      .collection("voice_rooms")
      .doc("room_1")
      .collection("participants")
      .doc(BOB_UID)
      .update({ muted: true, speaking: false, audioLevel: 0.0, updatedAt: new Date(Date.now() - 500) })
  );
});
