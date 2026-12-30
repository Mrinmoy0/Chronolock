const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_study_01";
const BOB_UID = "bob_study_02";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validEntryPayload(uid, overrides = {}) {
  const ts = new Date(Date.now() - 5000);
  return {
    userId: uid,
    displayName: "Maya Patel",
    avatarInitials: "MP",
    avatarColorIndex: 2,
    totalFocusMinutes: 420,
    weekFocusMinutes: 180,
    todayFocusMinutes: 50,
    completedSessions: 14,
    currentStreakDays: 5,
    punctualityScore: 93,
    distractionsBlocked: 19,
    totalFineRs: 25,
    listed: true,
    createdAt: ts,
    updatedAt: ts,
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

test("Unauthenticated user: cannot read, list, create, update, or delete leaderboard entries", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("leaderboard_entries")
      .doc(ALICE_UID)
      .set(validEntryPayload(ALICE_UID));
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("leaderboard_entries").doc(ALICE_UID).get()
  );
  await assertFails(
    unauthDb
      .collection("leaderboard_entries")
      .where("listed", "==", true)
      .get()
  );
  await assertFails(
    unauthDb
      .collection("leaderboard_entries")
      .doc("anon_1")
      .set(validEntryPayload("anon_1"))
  );
});

test("Authenticated owner: valid create, partial update, read, and delete succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ref = aliceDb.collection("leaderboard_entries").doc(ALICE_UID);

  // Create mirrors Kotlin publishEntry() payload (no @DocumentId `id` field)
  await assertSucceeds(ref.set(validEntryPayload(ALICE_UID)));

  // Owner can read own entry
  await assertSucceeds(ref.get());

  // Partial update mirrors Kotlin syncStats() (preserves createdAt and userId)
  await assertSucceeds(
    ref.update({
      displayName: "Maya P.",
      avatarInitials: "MP",
      avatarColorIndex: 2,
      totalFocusMinutes: 470,
      weekFocusMinutes: 230,
      todayFocusMinutes: 100,
      completedSessions: 16,
      currentStreakDays: 6,
      punctualityScore: 94,
      distractionsBlocked: 22,
      totalFineRs: 45,
      listed: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Owner can delete own entry
  await assertSucceeds(ref.delete());
});

test("Authenticated user: listed query succeeds; unfiltered query fails", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db
      .collection("leaderboard_entries")
      .doc(ALICE_UID)
      .set(validEntryPayload(ALICE_UID, { listed: true }));
    await db
      .collection("leaderboard_entries")
      .doc(BOB_UID)
      .set(validEntryPayload(BOB_UID, { displayName: "Bob", avatarInitials: "B", listed: false }));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Matches Kotlin query: collection("leaderboard_entries").whereEqualTo("listed", true).limit(100)
  await assertSucceeds(
    aliceDb
      .collection("leaderboard_entries")
      .where("listed", "==", true)
      .limit(100)
      .get()
  );

  // Unfiltered list query must be rejected
  await assertFails(aliceDb.collection("leaderboard_entries").get());

  // Other user cannot directly read an unlisted entry
  await assertFails(
    aliceDb.collection("leaderboard_entries").doc(BOB_UID).get()
  );

  // Owner CAN directly read their own unlisted entry
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertSucceeds(
    bobDb.collection("leaderboard_entries").doc(BOB_UID).get()
  );
});

test("Cross-user isolation: cannot create, update, or delete another user's entry", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("leaderboard_entries")
      .doc(BOB_UID)
      .set(validEntryPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Spoofed doc id
  await assertFails(
    aliceDb
      .collection("leaderboard_entries")
      .doc(BOB_UID)
      .update({ totalFocusMinutes: 9999, updatedAt: new Date(Date.now() - 1000) })
  );
  await assertFails(
    aliceDb.collection("leaderboard_entries").doc(BOB_UID).delete()
  );

  // Spoofed userId inside own doc
  await assertFails(
    aliceDb
      .collection("leaderboard_entries")
      .doc(ALICE_UID)
      .set(validEntryPayload(ALICE_UID, { userId: BOB_UID }))
  );
});

test("Schema validation: rejects ghost fields, @DocumentId id, invalid bounds, future timestamps, and immutable createdAt changes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Reject explicit `id` key (@DocumentId guard)
  await assertFails(
    aliceDb
      .collection("leaderboard_entries")
      .doc(ALICE_UID)
      .set(validEntryPayload(ALICE_UID, { id: ALICE_UID }))
  );

  // Reject ghost field
  await assertFails(
    aliceDb
      .collection("leaderboard_entries")
      .doc(ALICE_UID)
      .set(validEntryPayload(ALICE_UID, { isAdmin: true }))
  );

  // Reject oversized display name
  await assertFails(
    aliceDb
      .collection("leaderboard_entries")
      .doc(ALICE_UID)
      .set(validEntryPayload(ALICE_UID, { displayName: "A".repeat(41) }))
  );

  // Reject out-of-range punctualityScore
  await assertFails(
    aliceDb
      .collection("leaderboard_entries")
      .doc(ALICE_UID)
      .set(validEntryPayload(ALICE_UID, { punctualityScore: 101 }))
  );

  // Reject negative minutes
  await assertFails(
    aliceDb
      .collection("leaderboard_entries")
      .doc(ALICE_UID)
      .set(validEntryPayload(ALICE_UID, { totalFocusMinutes: -1 }))
  );

  // Reject negative fine
  await assertFails(
    aliceDb
      .collection("leaderboard_entries")
      .doc(ALICE_UID)
      .set(validEntryPayload(ALICE_UID, { totalFineRs: -5 }))
  );

  // Reject future timestamp
  await assertFails(
    aliceDb
      .collection("leaderboard_entries")
      .doc(ALICE_UID)
      .set(
        validEntryPayload(ALICE_UID, {
          updatedAt: new Date(Date.now() + 60000),
        })
      )
  );

  // Reject immutable createdAt mutation on update
  await assertSucceeds(
    aliceDb
      .collection("leaderboard_entries")
      .doc(ALICE_UID)
      .set(validEntryPayload(ALICE_UID))
  );
  await assertFails(
    aliceDb
      .collection("leaderboard_entries")
      .doc(ALICE_UID)
      .update({
        createdAt: new Date(Date.now() - 100),
        updatedAt: new Date(Date.now() - 100),
      })
  );
});

function validSessionPayload(uid, overrides = {}) {
  const ts = new Date(Date.now() - 5000);
  const now = Date.now();
  return {
    userId: uid,
    startEpochMs: now - 25 * 60000,
    plannedEndEpochMs: now,
    actualEndEpochMs: now,
    plannedMinutes: 25,
    completedMinutes: 25,
    strictnessName: "STRICT",
    statusName: "COMPLETED",
    blockedAttempts: 2,
    roundNumber: 1,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validMetaPayload(uid, overrides = {}) {
  return {
    userId: uid,
    totalFineRs: 25,
    earlyStopFineRs: 20,
    appPassFineRs: 5,
    dailyGoalMinutes: 180,
    totalDistractionsBlocked: 12,
    updatedAt: new Date(Date.now() - 5000),
    ...overrides,
  };
}

test("Private study sessions: owner CRUD & query succeed; unauth & cross-user fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const sessionKey = "1735450000000_1735451500000_25_COMPLETED";
  const aliceRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("sessions")
    .doc(sessionKey);

  // Owner create, get, list, update, delete succeed
  await assertSucceeds(aliceRef.set(validSessionPayload(ALICE_UID)));
  await assertSucceeds(aliceRef.get());
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("sessions")
      .where("actualEndEpochMs", ">=", Date.now() - 35 * 86400000)
      .orderBy("actualEndEpochMs", "desc")
      .limit(500)
      .get()
  );
  await assertSucceeds(
    aliceRef.update({
      blockedAttempts: 3,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Unauthenticated and cross-user denied
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("sessions").doc(sessionKey).get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("sessions").doc(sessionKey).get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("sessions").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("sessions").doc(sessionKey).delete()
  );

  // Reject ghost field (e.g. subjectName) and invalid enum
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("sessions")
      .doc("bad_ghost")
      .set(validSessionPayload(ALICE_UID, { subjectName: "Algorithms" }))
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("sessions")
      .doc("bad_status")
      .set(validSessionPayload(ALICE_UID, { statusName: "PAUSED" }))
  );

  // Owner delete succeeds
  await assertSucceeds(aliceRef.delete());
});

test("Private progress meta: owner read/write succeed; unauth, cross-user & bad docId fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const metaRef = aliceDb.collection("users").doc(ALICE_UID).collection("meta").doc("progress");

  await assertSucceeds(metaRef.set(validMetaPayload(ALICE_UID)));
  await assertSucceeds(metaRef.get());
  await assertSucceeds(metaRef.set(validMetaPayload(ALICE_UID, { totalFineRs: 45, earlyStopFineRs: 40 })));

  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("meta").doc("progress").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("meta").doc("progress").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("meta").doc("progress").set(validMetaPayload(ALICE_UID))
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("meta").doc("other").set(validMetaPayload(ALICE_UID))
  );
  await assertFails(
    metaRef.set(validMetaPayload(ALICE_UID, { dailyGoalMinutes: 10 }))
  );
  await assertSucceeds(metaRef.delete());
});

function validGroupPayload(ownerUid, code, overrides = {}) {
  const ts = new Date(Date.now() - 5000);
  return {
    name: "Exam Squad",
    joinCode: code,
    ownerUid,
    memberUids: [ownerUid],
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validGroupMemberPayload(uid, code, overrides = {}) {
  const ts = new Date(Date.now() - 5000);
  return {
    userId: uid,
    groupCode: code,
    displayName: "Maya Patel",
    avatarInitials: "MP",
    avatarColorIndex: 2,
    weekFocusMinutes: 180,
    todayFocusMinutes: 50,
    currentStreakDays: 5,
    totalFineRs: 10,
    joinedAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

test("Study groups: create, join by code, member standings, leave, delete & cross-user guards", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const code = "CHR7K2";
  const groupRef = aliceDb.collection("study_groups").doc(code);

  // Unauthenticated cannot create or read group
  await assertFails(unauthDb.collection("study_groups").doc(code).set(validGroupPayload(ALICE_UID, code)));
  await assertFails(unauthDb.collection("study_groups").doc(code).get());

  // Invalid group code rejected
  await assertFails(aliceDb.collection("study_groups").doc("bad").set(validGroupPayload(ALICE_UID, "bad")));

  // Owner creates group + own member doc
  await assertSucceeds(groupRef.set(validGroupPayload(ALICE_UID, code)));
  await assertSucceeds(
    groupRef.collection("members").doc(ALICE_UID).set(validGroupMemberPayload(ALICE_UID, code))
  );

  // Owner query by memberUids array-contains succeeds; unfiltered list fails
  await assertSucceeds(
    aliceDb.collection("study_groups").where("memberUids", "array-contains", ALICE_UID).get()
  );
  await assertFails(aliceDb.collection("study_groups").get());

  // Bob cannot list members before joining
  await assertFails(bobDb.collection("study_groups").doc(code).collection("members").get());

  // Bob fetches by exact join code and joins himself (only adding own UID)
  await assertSucceeds(bobDb.collection("study_groups").doc(code).get());
  await assertFails(
    bobDb.collection("study_groups").doc(code).update({
      name: "Hacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    bobDb.collection("study_groups").doc(code).update({
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    bobDb.collection("study_groups").doc(code).collection("members").doc(BOB_UID).set(
      validGroupMemberPayload(BOB_UID, code, { displayName: "Bob", avatarInitials: "B" })
    )
  );

  // Bob can now read members list & update own stats, but NOT Alice's stats
  await assertSucceeds(bobDb.collection("study_groups").doc(code).collection("members").get());
  await assertSucceeds(
    bobDb.collection("study_groups").doc(code).collection("members").doc(BOB_UID).update({
      weekFocusMinutes: 240,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("study_groups").doc(code).collection("members").doc(ALICE_UID).update({
      weekFocusMinutes: 0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob cannot delete group
  await assertFails(bobDb.collection("study_groups").doc(code).delete());

  // Bob leaves group cleanly
  await assertSucceeds(
    bobDb.collection("study_groups").doc(code).collection("members").doc(BOB_UID).delete()
  );
  await assertSucceeds(
    bobDb.collection("study_groups").doc(code).update({
      memberUids: [ALICE_UID],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Owner deletes group
  await assertSucceeds(groupRef.collection("members").doc(ALICE_UID).delete());
  await assertSucceeds(groupRef.delete());
});


