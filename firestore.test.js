const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE = "alice_uid_1";
const BOB = "bob_uid_2";
const ADMIN_EMAIL = "mtsige1@gmail.com";
const ADMIN_UID = "admin_uid_9";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
}

function validAccount(uid, email = "alice@example.com") {
  const ts = pastDate();
  return {
    userId: uid,
    email,
    displayName: "Selam",
    premium: false,
    premiumPlan: "",
    premiumEndMs: 0,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validProfile(uid, name = "Selam") {
  const ts = pastDate();
  return {
    userId: uid,
    name,
    age: 25,
    gender: "female",
    lookingFor: "male",
    city: "Addis Ababa",
    bio: "Love buna ceremonies and weekend hikes.",
    photos: [],
    interests: ["Coffee", "Music"],
    language: "en",
    premium: false,
    premiumPlan: "",
    premiumStartMs: 0,
    premiumEndMs: 0,
    createdAt: ts,
    updatedAt: ts,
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write any collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("profiles").get());
  await assertFails(db.collection("users").doc(ALICE).get());
  await assertFails(db.collection("profiles").doc(ALICE).set(validProfile(ALICE)));
  await assertFails(db.collection("premium_requests").get());
});

test("PII isolation and email integrity on /users", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(BOB).set(validAccount(BOB, "bob@example.com"));
  });
  const aliceDb = testEnv.authenticatedContext(ALICE, { email: "alice@example.com" }).firestore();
  // Cannot spoof another email when token carries email
  await assertFails(aliceDb.collection("users").doc(ALICE).set(validAccount(ALICE, "spoof@example.com")));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).set(validAccount(ALICE, "alice@example.com")));
  await assertFails(aliceDb.collection("users").doc(BOB).get());
  await assertFails(aliceDb.collection("users").get());
});

test("Admin with verified email can list users, paginate, and activate valid premium windows", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE).set(validAccount(ALICE));
    await ctx.firestore().collection("profiles").doc(ALICE).set(validProfile(ALICE));
  });

  // Spoofed unverified admin email must be rejected
  const spoofAdmin = testEnv.authenticatedContext("spoof_1", { email: ADMIN_EMAIL, email_verified: false }).firestore();
  await assertFails(spoofAdmin.collection("users").get());
  await assertFails(
    spoofAdmin.collection("profiles").doc(ALICE).update({
      premium: true,
      premiumPlan: "3_month",
      premiumStartMs: Date.now() - 1000,
      premiumEndMs: Date.now() + 90 * 86400000,
      updatedAt: pastDate(100),
    })
  );

  // Verified admin succeeds for ordered/limited query and valid premium activation
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  await assertSucceeds(adminDb.collection("users").orderBy("updatedAt", "desc").limit(25).get());

  // Inverted premium window (endMs <= startMs) must fail
  const nowMs = Date.now();
  await assertFails(
    adminDb.collection("profiles").doc(ALICE).update({
      premium: true,
      premiumPlan: "1_month",
      premiumStartMs: nowMs,
      premiumEndMs: nowMs - 1000,
      updatedAt: pastDate(100),
    })
  );

  const startMs = nowMs - 1000;
  const endMs = nowMs + 90 * 86400000;
  await assertSucceeds(
    adminDb.collection("profiles").doc(ALICE).update({
      premium: true,
      premiumPlan: "12_month",
      premiumStartMs: startMs,
      premiumEndMs: endMs,
      updatedAt: pastDate(100),
    })
  );
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE).update({
      premium: true,
      premiumPlan: "12_month",
      premiumEndMs: endMs,
      updatedAt: pastDate(100),
    })
  );
});

test("User cannot self-activate premium or inject extra fields; filtered discovery queries work", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  // Cannot create profile with premium=true
  await assertFails(
    aliceDb.collection("profiles").doc(ALICE).set({ ...validProfile(ALICE), premium: true, premiumPlan: "12_month" })
  );
  // Cannot create profile with ghost field or @DocumentId `id`
  await assertFails(
    aliceDb.collection("profiles").doc(ALICE).set({ ...validProfile(ALICE), id: ALICE })
  );

  await assertSucceeds(aliceDb.collection("profiles").doc(ALICE).set(validProfile(ALICE)));

  // Filtered + ordered + limited discovery query succeeds
  await assertSucceeds(
    aliceDb.collection("profiles")
      .where("city", "==", "Addis Ababa")
      .where("gender", "==", "female")
      .orderBy("premium", "desc")
      .orderBy("updatedAt", "desc")
      .limit(20)
      .get()
  );

  // Normal profile edit succeeds
  await assertSucceeds(
    aliceDb.collection("profiles").doc(ALICE).update({
      bio: "Updated bio!",
      language: "am",
      updatedAt: pastDate(100),
    })
  );

  // Self-upgrade to premium fails
  await assertFails(
    aliceDb.collection("profiles").doc(ALICE).update({
      premium: true,
      premiumPlan: "1_month",
      updatedAt: pastDate(100),
    })
  );
});

test("Mutual swipes unlock canonical match with denormalized photos and paginated chat", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();

  await assertSucceeds(aliceDb.collection("profiles").doc(ALICE).set(validProfile(ALICE, "Selam")));
  await assertSucceeds(bobDb.collection("profiles").doc(BOB).set({ ...validProfile(BOB, "Dawit"), gender: "male", lookingFor: "female" }));

  // Alice likes Bob
  await assertSucceeds(
    aliceDb.collection("swipes").doc(`${ALICE}_${BOB}`).set({
      fromUid: ALICE,
      toUid: BOB,
      action: "like",
      createdAt: pastDate(2000),
    })
  );

  // Ordered + limited own-swipes query succeeds
  await assertSucceeds(
    aliceDb.collection("swipes")
      .where("fromUid", "==", ALICE)
      .orderBy("createdAt", "desc")
      .limit(500)
      .get()
  );

  const matchId = `${ALICE}_${BOB}`;
  const ts = pastDate(1000);
  // Cannot create match before mutual like
  await assertFails(
    aliceDb.collection("matches").doc(matchId).set({
      memberUids: [ALICE, BOB],
      userAId: ALICE,
      userAName: "Selam",
      userAPhoto: "",
      userBId: BOB,
      userBName: "Dawit",
      userBPhoto: "",
      lastMessage: "",
      lastSenderId: ALICE,
      lastMessageAt: ts,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob likes Alice back
  await assertSucceeds(
    bobDb.collection("swipes").doc(`${BOB}_${ALICE}`).set({
      fromUid: BOB,
      toUid: ALICE,
      action: "like",
      createdAt: pastDate(1500),
    })
  );

  // Reversed non-canonical match ID (bob_alice) must fail
  await assertFails(
    bobDb.collection("matches").doc(`${BOB}_${ALICE}`).set({
      memberUids: [BOB, ALICE],
      userAId: BOB,
      userAName: "Dawit",
      userAPhoto: "",
      userBId: ALICE,
      userBName: "Selam",
      userBPhoto: "",
      lastMessage: "",
      lastSenderId: BOB,
      lastMessageAt: ts,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Outsider lastSenderId must fail
  await assertFails(
    bobDb.collection("matches").doc(matchId).set({
      memberUids: [ALICE, BOB],
      userAId: ALICE,
      userAName: "Selam",
      userAPhoto: "",
      userBId: BOB,
      userBName: "Dawit",
      userBPhoto: "",
      lastMessage: "",
      lastSenderId: "eve_uid_3",
      lastMessageAt: ts,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid canonical match succeeds
  await assertSucceeds(
    bobDb.collection("matches").doc(matchId).set({
      memberUids: [ALICE, BOB],
      userAId: ALICE,
      userAName: "Selam",
      userAPhoto: "https://example.com/selam.jpg",
      userBId: BOB,
      userBName: "Dawit",
      userBPhoto: "",
      lastMessage: "",
      lastSenderId: BOB,
      lastMessageAt: ts,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Filtered + ordered + limited match list succeeds; unfiltered fails
  await assertSucceeds(
    aliceDb.collection("matches")
      .where("memberUids", "array-contains", ALICE)
      .orderBy("lastMessageAt", "desc")
      .limit(20)
      .get()
  );
  await assertFails(aliceDb.collection("matches").get());

  // Chat message allowed for member, paginated query works, denied for outsider
  await assertSucceeds(
    aliceDb.collection("matches").doc(matchId).collection("messages").doc("msg_1").set({
      matchId,
      senderId: ALICE,
      memberUids: [ALICE, BOB],
      text: "Selam! How are you?",
      createdAt: pastDate(500),
    })
  );
  await assertSucceeds(
    bobDb.collection("matches").doc(matchId).collection("messages")
      .where("memberUids", "array-contains", BOB)
      .orderBy("createdAt", "desc")
      .limit(30)
      .get()
  );
  const eveDb = testEnv.authenticatedContext("eve_uid_3").firestore();
  await assertFails(
    eveDb.collection("matches").doc(matchId).collection("messages").doc("msg_1").get()
  );
  await assertFails(
    eveDb.collection("matches").doc(matchId).collection("messages").get()
  );
  await assertFails(
    eveDb.collection("matches").doc(matchId).collection("messages").doc("msg_2").set({
      matchId,
      senderId: "eve_uid_3",
      memberUids: [ALICE, BOB],
      text: "Intruder",
      createdAt: pastDate(200),
    })
  );
});

test("Telebirr premium requests: owner creates pending; paginated pending filter works; only admin approves", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();

  const ts = pastDate(2000);
  await assertSucceeds(
    aliceDb.collection("premium_requests").doc("req_1").set({
      userId: ALICE,
      userName: "Selam",
      plan: "1_month",
      amountEtb: 200,
      telebirrRef: "TB12345678",
      status: "pending",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("premium_requests").doc("req_yr").set({
      userId: ALICE,
      userName: "Selam",
      plan: "12_month",
      amountEtb: 1000,
      telebirrRef: "TB87654321",
      status: "pending",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Wrong amount rejected
  await assertFails(
    aliceDb.collection("premium_requests").doc("req_bad").set({
      userId: ALICE,
      userName: "Selam",
      plan: "1_month",
      amountEtb: 50,
      telebirrRef: "TB99999999",
      status: "pending",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Owner cannot self-approve
  await assertFails(
    aliceDb.collection("premium_requests").doc("req_1").update({
      status: "approved",
      updatedAt: pastDate(100),
    })
  );

  // Ordered + limited owner request query succeeds
  await assertSucceeds(
    aliceDb.collection("premium_requests")
      .where("userId", "==", ALICE)
      .orderBy("createdAt", "desc")
      .limit(20)
      .get()
  );

  // Admin pending filter query succeeds and approves
  await assertSucceeds(
    adminDb.collection("premium_requests")
      .where("status", "==", "pending")
      .orderBy("createdAt", "desc")
      .limit(25)
      .get()
  );
  await assertSucceeds(
    adminDb.collection("premium_requests").doc("req_1").update({
      status: "approved",
      updatedAt: pastDate(100),
    })
  );
});
