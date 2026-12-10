const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_uid_001";
const ADMIN_EMAIL = "smiiro97@gmail.com";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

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
  await assertFails(unauthDb.collection("app_config").doc("vip_payment").get());
  await assertFails(unauthDb.collection("vip_entitlements").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("vip_requests").where("userId", "==", ALICE_UID).get());
});

test("Payment config: signed-in user can read vip_payment, only verified admin can write", async () => {
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  const spoofedAdminDb = testEnv
    .authenticatedContext("spoof_uid", { email: ADMIN_EMAIL, email_verified: false })
    .firestore();
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true })
    .firestore();

  const payload = {
    depositNumber: "0700931968",
    depositNetwork: "Airtel Money Uganda",
    accountName: "Aviator Predictor VIP",
    weeklyPriceUgx: 20000,
    monthlyPriceUgx: 20000,
    updatedAt: new Date(Date.now() - 1000),
  };

  // Unverified email spoof & regular user cannot write payment config
  await assertFails(spoofedAdminDb.collection("app_config").doc("vip_payment").set(payload));
  await assertFails(aliceDb.collection("app_config").doc("vip_payment").set(payload));

  // Verified admin succeeds
  await assertSucceeds(adminDb.collection("app_config").doc("vip_payment").set(payload));

  // Regular signed-in user can read vip_payment
  await assertSucceeds(aliceDb.collection("app_config").doc("vip_payment").get());
});

test("VIP requests: user can create PENDING request and query own requests, cannot self-approve", async () => {
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true })
    .firestore();
  const bobDb = testEnv
    .authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true })
    .firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();

  const created = new Date(Date.now() - 5000);
  const reqPayload = {
    userId: ALICE_UID,
    userEmail: "alice@example.com",
    userName: "Alice",
    planId: "VIP_MONTHLY",
    amountUgx: 20000,
    depositNumber: "0700931968",
    payerPhone: "0700112233",
    transactionRef: "MP261209A123",
    status: "PENDING",
    createdAt: created,
    updatedAt: created,
  };

  // Valid create succeeds
  await assertSucceeds(aliceDb.collection("vip_requests").doc("req_1").set(reqPayload));

  // Cannot create directly as APPROVED
  await assertFails(
    aliceDb.collection("vip_requests").doc("req_2").set({
      ...reqPayload,
      status: "APPROVED",
    })
  );

  // Cannot inject @DocumentId 'id' field
  await assertFails(
    aliceDb.collection("vip_requests").doc("req_3").set({
      ...reqPayload,
      id: "req_3",
    })
  );

  // Alice can query her own requests; unfiltered query fails for Alice; Bob cannot read Alice's request
  await assertSucceeds(aliceDb.collection("vip_requests").where("userId", "==", ALICE_UID).get());
  await assertFails(aliceDb.collection("vip_requests").get());
  await assertFails(bobDb.collection("vip_requests").doc("req_1").get());

  // Alice cannot self-approve her request
  await assertFails(
    aliceDb.collection("vip_requests").doc("req_1").update({
      status: "APPROVED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Admin can list all requests and approve Alice's request
  await assertSucceeds(adminDb.collection("vip_requests").get());
  await assertSucceeds(
    adminDb.collection("vip_requests").doc("req_1").update({
      status: "APPROVED",
      adminNote: "Verified Airtel deposit",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state lock: once APPROVED, cannot update again
  await assertFails(
    adminDb.collection("vip_requests").doc("req_1").update({
      status: "REJECTED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("VIP entitlements: users cannot forge own VIP; admin can grant and user can read own", async () => {
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true })
    .firestore();
  const bobDb = testEnv
    .authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true })
    .firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();

  const created = new Date(Date.now() - 4000);
  const entitlement = {
    userId: ALICE_UID,
    userEmail: "alice@example.com",
    tier: "VIP",
    planId: "VIP_WEEKLY",
    status: "ACTIVE",
    expiresAtMillis: Date.now() + 7 * 86400000,
    grantedBy: ADMIN_EMAIL,
    createdAt: created,
    updatedAt: created,
  };

  // Alice cannot write her own VIP entitlement
  await assertFails(aliceDb.collection("vip_entitlements").doc(ALICE_UID).set(entitlement));

  // Admin grants VIP to Alice
  await assertSucceeds(adminDb.collection("vip_entitlements").doc(ALICE_UID).set(entitlement));

  // Alice can read her own entitlement; Bob cannot
  await assertSucceeds(aliceDb.collection("vip_entitlements").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("vip_entitlements").doc(ALICE_UID).get());
});
