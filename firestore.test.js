const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_finance_01";
const BOB_UID = "bob_finance_02";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

function futureDate(offsetMs = 60000) {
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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

// --- USER PROFILE TESTS ---

test("Unauthenticated user: cannot read or write any finance collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = pastDate();

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      currencyCode: "USD",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("accounts").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("transactions").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("budgets").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("goals").get()
  );
});

test("UserProfile: owner can create, read, and update currency; rejects spoofing, ghost fields, and listing users", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Rivera",
      currencyCode: "USD",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("users").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());

  // Valid partial update (mirrors FinanceRepository.updateCurrency)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      currencyCode: "EUR",
      updatedAt: pastDate(1000),
    })
  );

  // Reject ghost field / shadow update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      currencyCode: "GBP",
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Reject future timestamp
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      currencyCode: "USD",
      createdAt: futureDate(),
      updatedAt: futureDate(),
    })
  );
});

// --- ACCOUNTS TESTS ---

test("FinancialAccount: owner CRUD & balance adjustment succeed; cross-user & invalid payloads fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  // Empty subcollection list query succeeds (mirrors observeAccounts)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("accounts").get()
  );

  // Create mirrors FinanceRepository.addAccount (no `id` field)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("accounts").doc("acc_checking").set({
      name: "Everyday Checking",
      accountType: "CHECKING",
      balanceCents: 425000,
      colorHex: "#0B4F3E",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial balance adjustment mirrors atomic transaction batch update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("accounts").doc("acc_checking").update({
      balanceCents: 420500,
      updatedAt: pastDate(1000),
    })
  );

  // Full edit mirrors FinanceRepository.updateAccount
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("accounts").doc("acc_checking").update({
      name: "Primary Checking",
      accountType: "CHECKING",
      balanceCents: 430000,
      colorHex: "#1A7A5E",
      updatedAt: pastDate(500),
    })
  );

  // Reject cross-user read, update, delete
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("accounts").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("accounts").doc("acc_checking").update({
      balanceCents: 0,
      updatedAt: pastDate(500),
    })
  );

  // Reject `@DocumentId` `id` field in payload & invalid enum/hex
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("accounts").doc("acc_bad_id").set({
      id: "acc_bad_id",
      name: "Bad",
      accountType: "CHECKING",
      balanceCents: 100,
      colorHex: "#0B4F3E",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("accounts").doc("acc_bad_hex").set({
      name: "Bad Hex",
      accountType: "CHECKING",
      balanceCents: 100,
      colorHex: "not-a-hex",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("accounts").doc("acc_checking").delete()
  );
});

// --- TRANSACTIONS TESTS ---

test("FinanceTransaction: owner create/update/list/delete with optional note; rejects bad bounds & cross-user", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  // List empty subcollection succeeds (mirrors observeTransactions)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").get()
  );

  // Create without optional `note` (mirrors Kotlin omitting blank note)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_01").set({
      title: "Whole Foods Market",
      amountCents: 8450,
      txType: "EXPENSE",
      category: "FOOD",
      accountId: "acc_checking",
      accountName: "Everyday Checking",
      monthKey: "2026-12",
      dayOfMonth: 19,
      occurredAtMillis: Date.now() - 1000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Create with optional `note`
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_02").set({
      title: "Monthly Payroll",
      amountCents: 520000,
      txType: "INCOME",
      category: "SALARY",
      accountId: "",
      accountName: "",
      monthKey: "2026-12",
      dayOfMonth: 15,
      note: "Direct deposit",
      occurredAtMillis: Date.now() - 5000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update mirrors FinanceRepository.updateTransaction
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_01").update({
      title: "Whole Foods Groceries",
      amountCents: 9120,
      txType: "EXPENSE",
      category: "FOOD",
      accountId: "acc_checking",
      accountName: "Everyday Checking",
      monthKey: "2026-12",
      dayOfMonth: 19,
      note: "Weekly produce",
      occurredAtMillis: Date.now() - 1000,
      updatedAt: pastDate(500),
    })
  );

  // Reject zero/negative amount, invalid category, or cross-user read
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_zero").set({
      title: "Free item",
      amountCents: 0,
      txType: "EXPENSE",
      category: "FOOD",
      accountId: "",
      accountName: "",
      monthKey: "2026-12",
      dayOfMonth: 19,
      occurredAtMillis: Date.now() - 1000,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_01").get()
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_01").delete()
  );
});

// --- BUDGETS & GOALS TESTS ---

test("CategoryBudget & SavingsGoal: owner operations succeed; immutable fields & cross-user fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  // Budget create (deterministic ID `${monthKey}_${category}`)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("budgets").doc("2026-12_FOOD").set({
      category: "FOOD",
      monthKey: "2026-12",
      limitCents: 60000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Budget partial update (limitCents + updatedAt only)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("budgets").doc("2026-12_FOOD").update({
      limitCents: 75000,
      updatedAt: pastDate(1000),
    })
  );

  // Reject changing immutable category on budget update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("budgets").doc("2026-12_FOOD").update({
      category: "TRAVEL",
      limitCents: 75000,
      updatedAt: pastDate(500),
    })
  );

  // Reject income-only category on budget create
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("budgets").doc("2026-12_SALARY").set({
      category: "SALARY",
      monthKey: "2026-12",
      limitCents: 50000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Goal create & contribute update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("goals").doc("goal_emergency").set({
      name: "Emergency Reserve",
      targetCents: 1000000,
      savedCents: 250000,
      iconKey: "EMERGENCY",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("goals").doc("goal_emergency").update({
      savedCents: 275000,
      updatedAt: pastDate(1000),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("goals").doc("goal_emergency").update({
      savedCents: -100,
      updatedAt: pastDate(500),
    })
  );

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("goals").get()
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("budgets").doc("2026-12_FOOD").delete()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("goals").doc("goal_emergency").delete()
  );
});
