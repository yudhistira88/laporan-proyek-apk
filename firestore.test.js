const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "contractor_alice";
const BOB_UID = "stranger_bob";
const OWNER_UID = "owner_carol";
const OWNER_EMAIL = "carol.owner@example.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProjectPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 5000);
  return {
    userId: uid,
    contractorName: "CV Karya Konstruksi",
    name: "Renovasi Villa Ubud",
    clientName: "Ibu Carol",
    ownerEmail: OWNER_EMAIL,
    location: "Gianyar, Bali",
    contractValue: 850000000,
    overallProgress: 25,
    plannedProgress: 30,
    status: "ACTIVE",
    startDate: "2026-11-01",
    targetEndDate: "2027-03-01",
    dailyCount: 0,
    weeklyCount: 0,
    monthlyCount: 0,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validReportPayload(uid, projectId, overrides = {}) {
  const now = new Date(Date.now() - 4000);
  return {
    userId: uid,
    ownerEmail: OWNER_EMAIL,
    projectId: projectId,
    projectName: "Renovasi Villa Ubud",
    clientName: "Ibu Carol",
    reportType: "DAILY",
    periodLabel: "14 Des 2026",
    reportDate: "2026-12-14",
    weather: "CERAH",
    workerCount: 14,
    progressPercent: 28,
    plannedPercent: 30,
    costSpent: 12500000,
    workSummary: "Pengecoran kolom lantai 2 dan pemasangan bekisting balok induk.",
    materialsNote: "Semen 40 sak masuk, besi ulir 13mm terpakai 25 batang.",
    issuesNote: "Tidak ada kendala berarti.",
    nextPlan: "Lanjut pembesian plat lantai 2.",
    safetyNote: "Seluruh pekerja menggunakan helm dan sepatu safety.",
    status: "DRAFT",
    createdAt: now,
    updatedAt: now,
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

test("Unauthenticated user cannot read or write projects or reports", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("projects").get());
  await assertFails(
    unauthDb.collection("projects").doc("proj_1").set(validProjectPayload(ALICE_UID))
  );
  await assertFails(
    unauthDb
      .collection("projects")
      .doc("proj_1")
      .collection("reports")
      .doc("rep_1")
      .set(validReportPayload(ALICE_UID, "proj_1"))
  );
});

test("Contractor can create and partially update own project; rejects ghost fields & immutable mutations", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb.collection("projects").doc("proj_1").set(validProjectPayload(ALICE_UID))
  );

  await assertSucceeds(
    aliceDb.collection("projects").doc("proj_1").update({
      overallProgress: 40,
      status: "ACTIVE",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field ("Shadow Update Test")
  await assertFails(
    aliceDb.collection("projects").doc("proj_2").set(
      validProjectPayload(ALICE_UID, { id: "proj_2", ghostField: true })
    )
  );

  // Reject modifying createdAt
  await assertFails(
    aliceDb.collection("projects").doc("proj_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Verified owner can read shared project & reports but cannot modify them; unverified email is blocked", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("projects").doc("proj_shared").set(validProjectPayload(ALICE_UID));
    await db
      .collection("projects")
      .doc("proj_shared")
      .collection("reports")
      .doc("rep_1")
      .set(validReportPayload(ALICE_UID, "proj_shared", { status: "SENT" }));
  });

  // Spoofed unverified email must be denied
  const unverifiedOwnerDb = testEnv
    .authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: false })
    .firestore();
  await assertFails(unverifiedOwnerDb.collection("projects").doc("proj_shared").get());
  await assertFails(
    unverifiedOwnerDb
      .collection("projects")
      .where("ownerEmail", "==", OWNER_EMAIL)
      .get()
  );

  // Verified owner can read/list shared project and its reports
  const verifiedOwnerDb = testEnv
    .authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true })
    .firestore();
  await assertSucceeds(verifiedOwnerDb.collection("projects").doc("proj_shared").get());
  await assertSucceeds(
    verifiedOwnerDb
      .collection("projects")
      .where("ownerEmail", "==", OWNER_EMAIL)
      .get()
  );
  await assertSucceeds(
    verifiedOwnerDb
      .collection("projects")
      .doc("proj_shared")
      .collection("reports")
      .where("ownerEmail", "==", OWNER_EMAIL)
      .get()
  );

  // Verified owner cannot mutate contractor's project or reports
  await assertFails(
    verifiedOwnerDb.collection("projects").doc("proj_shared").update({
      overallProgress: 99,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    verifiedOwnerDb
      .collection("projects")
      .doc("proj_shared")
      .collection("reports")
      .doc("rep_1")
      .delete()
  );

  // Unrelated stranger Bob is denied
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  await assertFails(bobDb.collection("projects").doc("proj_shared").get());
});

test("Report lifecycle: create under own project, edit DRAFT, lock after SENT, and collectionGroup query", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb.collection("projects").doc("proj_1").set(validProjectPayload(ALICE_UID))
  );

  const reportRef = aliceDb
    .collection("projects")
    .doc("proj_1")
    .collection("reports")
    .doc("rep_1");

  await assertSucceeds(
    reportRef.set(
      validReportPayload(ALICE_UID, "proj_1", {
        localPhotoUri: "content://media/picker/0/com.android.providers.media.photopicker/media/10",
      })
    )
  );

  // Edit DRAFT report succeeds
  await assertSucceeds(
    reportRef.update({
      progressPercent: 32,
      workSummary: "Pengecoran kolom lantai 2 selesai 100%.",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Finalize DRAFT -> SENT succeeds
  await assertSucceeds(
    reportRef.update({
      status: "SENT",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Terminal state lock: editing content after SENT must fail
  await assertFails(
    reportRef.update({
      workSummary: "Diubah diam-diam setelah dikirim",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Query alignment: filtered queries succeed, unfiltered fail
  await assertSucceeds(
    aliceDb.collection("projects").where("userId", "==", ALICE_UID).get()
  );
  await assertSucceeds(
    aliceDb.collectionGroup("reports").where("userId", "==", ALICE_UID).get()
  );
  await assertFails(aliceDb.collection("projects").get());
  await assertFails(aliceDb.collectionGroup("reports").get());
});
