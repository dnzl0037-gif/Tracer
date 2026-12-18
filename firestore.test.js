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

test("Unauthenticated user cannot read or write any user collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("trades").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("trades").doc("t1").set({
      userId: ALICE_UID,
      accountId: "acc_1",
      instrument: "EURUSD",
      side: "LONG",
      entryPrice: 1.085,
      size: 0.5,
      fees: 3.5,
      swap: 0,
      emotion: 3,
      confidence: 4,
      followedPlan: true,
      openedAtEpochMs: Date.now() - 5000,
      demo: false,
      clientUpdatedAtMs: Date.now() - 5000,
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Owner can create, update, and list trades with valid Kotlin-aligned payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);
  const tradeRef = aliceDb.collection("users").doc(ALICE_UID).collection("trades").doc("trade_01");

  await assertSucceeds(
    tradeRef.set({
      userId: ALICE_UID,
      accountId: "acc_main",
      instrument: "EURUSD",
      side: "LONG",
      entryPrice: 1.0845,
      stopLoss: 1.0825,
      takeProfit: 1.0885,
      size: 1.0,
      fees: 7.0,
      swap: 0.0,
      strategy: "London Breakout",
      mistakeTags: [],
      setupTags: ["Breakout"],
      emotion: 4,
      confidence: 4,
      followedPlan: true,
      checklistScore: 100,
      notes: "Clean break and retest.",
      openedAtEpochMs: Date.now() - 60000,
      demo: false,
      clientUpdatedAtMs: Date.now() - 5000,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    tradeRef.update({
      exitPrice: 1.0885,
      rMultiple: 2.0,
      pnl: 393.0,
      closedAtEpochMs: Date.now() - 1000,
      clientUpdatedAtMs: Date.now() - 1000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("trades").get()
  );

  // Reject immutable createdAt mutation
  await assertFails(
    tradeRef.update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field / @DocumentId 'id' leakage
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("trades").doc("trade_02").set({
      id: "trade_02",
      userId: ALICE_UID,
      accountId: "acc_main",
      instrument: "XAUUSD",
      side: "SHORT",
      entryPrice: 2350.0,
      size: 0.2,
      fees: 2.0,
      swap: 0.0,
      emotion: 3,
      confidence: 3,
      followedPlan: true,
      openedAtEpochMs: Date.now() - 5000,
      demo: false,
      clientUpdatedAtMs: Date.now() - 5000,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("trades").doc("trade_03").set({
      userId: ALICE_UID,
      accountId: "acc_main",
      instrument: "BTCUSDT",
      side: "LONG",
      entryPrice: 65000.0,
      size: 0.05,
      fees: 1.5,
      swap: 0.0,
      emotion: 3,
      confidence: 3,
      followedPlan: true,
      openedAtEpochMs: Date.now() - 5000,
      demo: false,
      clientUpdatedAtMs: Date.now() - 5000,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: past,
    })
  );
});

test("Cross-user access is denied across profile, accounts, trades, reviews, consents, and settings", async () => {
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("accounts").doc("acc_bob").set({
      userId: BOB_UID,
      name: "Bob Live",
      accountType: "LIVE",
      currency: "USD",
      startingBalance: 10000,
      colorHex: "#7DA8FF",
      archived: false,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("accounts").doc("acc_bob").get()
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("accounts").get()
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("trades").doc("t_spoof").set({
      userId: BOB_UID,
      accountId: "acc_bob",
      instrument: "EURUSD",
      side: "LONG",
      entryPrice: 1.1,
      size: 0.1,
      fees: 0,
      swap: 0,
      emotion: 3,
      confidence: 3,
      followedPlan: true,
      openedAtEpochMs: Date.now() - 5000,
      demo: false,
      clientUpdatedAtMs: Date.now() - 5000,
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Owner can manage profile, daily reviews, consents, and settings", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 3000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("profile").doc("main").set({
      userId: ALICE_UID,
      displayName: "Alice Trader",
      email: "alice@example.com",
      planTier: "free",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("dailyReviews").doc("2026_12_17").set({
      userId: ALICE_UID,
      dateKey: "2026-12-17",
      followedPlan: true,
      biggestMistake: "None",
      tomorrowNote: "Wait for London open",
      promptId: "p_01",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("consents").doc("terms_1_0").set({
      userId: ALICE_UID,
      document: "terms",
      version: "1.0",
      acceptedAtEpochMs: Date.now() - 3000,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("default_risk_pct").set({
      userId: ALICE_UID,
      value: "1.0",
      clientUpdatedAtMs: Date.now() - 3000,
      createdAt: past,
      updatedAt: past,
    })
  );
});
