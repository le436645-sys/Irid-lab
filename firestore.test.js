const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_01";
const BOB_UID = "bob_uid_02";
const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules, host: emulatorHost, port: emulatorPort },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

function pastDate() {
  return new Date(Date.now() - 2000);
}

test("Unauthenticated users cannot access any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection(`users/${ALICE_UID}/chemicals`).get());
  await assertFails(unauth.collection(`users/${ALICE_UID}/notebooks`).get());
  await assertFails(
    unauth.collection(`users/${ALICE_UID}/chemicals`).doc("c1").set({
      userId: ALICE_UID,
      name: "NaCl",
      formula: "NaCl",
      quantity: 100,
      unit: "g",
      ghsCategory: "Non-hazardous",
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("Owner can CRUD chemicals and cross-user access is denied", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const t = pastDate();

  await assertSucceeds(
    alice.collection(`users/${ALICE_UID}/chemicals`).doc("chem_1").set({
      userId: ALICE_UID,
      name: "Sodium Chloride",
      formula: "NaCl",
      casNumber: "7647-14-5",
      molecularWeight: 58.44,
      quantity: 500,
      unit: "g",
      ghsCategory: "Không nguy hại",
      incompatibilityGroup: "NEUTRAL",
      createdAt: t,
      updatedAt: t,
    })
  );

  // List query allowed for owner
  await assertSucceeds(alice.collection(`users/${ALICE_UID}/chemicals`).get());
  // Partial update allowed
  await assertSucceeds(
    alice.collection(`users/${ALICE_UID}/chemicals`).doc("chem_1").update({
      quantity: 450,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Shadow field rejected
  await assertFails(
    alice.collection(`users/${ALICE_UID}/chemicals`).doc("chem_2").set({
      userId: ALICE_UID,
      id: "chem_2",
      name: "Water",
      formula: "H2O",
      quantity: 1,
      unit: "L",
      ghsCategory: "Safe",
      createdAt: t,
      updatedAt: t,
    })
  );
  // Immutable createdAt change rejected
  await assertFails(
    alice.collection(`users/${ALICE_UID}/chemicals`).doc("chem_1").update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
  // Future timestamp rejected
  await assertFails(
    alice.collection(`users/${ALICE_UID}/chemicals`).doc("chem_future").set({
      userId: ALICE_UID,
      name: "FutureChem",
      formula: "H2O",
      quantity: 1,
      unit: "L",
      ghsCategory: "Safe",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
  // Cross-user read/write denied
  await assertFails(bob.collection(`users/${ALICE_UID}/chemicals`).get());
  await assertFails(bob.collection(`users/${ALICE_UID}/chemicals`).doc("chem_1").get());
  await assertFails(
    bob.collection(`users/${ALICE_UID}/chemicals`).doc("chem_1").delete()
  );
});

test("Notebooks, equipment, projects, library, ai_threads, and calculations enforce strict schema", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const t = pastDate();

  await assertSucceeds(
    alice.collection(`users/${ALICE_UID}/equipment`).doc("eq_1").set({
      userId: ALICE_UID,
      name: "pH Meter",
      category: "Thiết bị đo",
      status: "ACTIVE",
      createdAt: t,
      updatedAt: t,
    })
  );
  await assertFails(
    alice.collection(`users/${ALICE_UID}/equipment`).doc("eq_bad").set({
      userId: ALICE_UID,
      name: "Bad",
      category: "Thiết bị đo",
      status: "INVALID_STATUS",
      createdAt: t,
      updatedAt: t,
    })
  );

  await assertSucceeds(
    alice.collection(`users/${ALICE_UID}/notebooks`).doc("nb_1").set({
      userId: ALICE_UID,
      experimentCode: "EXP-001",
      title: "Chuẩn độ HCl bằng NaOH",
      objective: "Xác định nồng độ HCl chưa biết",
      observations: "Đổi màu hồng nhạt tại điểm tương đương",
      createdAt: t,
      updatedAt: t,
    })
  );

  await assertSucceeds(
    alice.collection(`users/${ALICE_UID}/projects`).doc("pr_1").set({
      userId: ALICE_UID,
      title: "Phân tích nước",
      researchQuestion: "Xác định độ cứng tổng",
      stage: "EXPERIMENT_DESIGN",
      progressPercent: 25,
      createdAt: t,
      updatedAt: t,
    })
  );

  await assertSucceeds(
    alice.collection(`users/${ALICE_UID}/library`).doc("lib_1").set({
      userId: ALICE_UID,
      title: "IUPAC Compendium",
      folder: "Chuẩn mực",
      year: 2024,
      createdAt: t,
      updatedAt: t,
    })
  );

  await assertSucceeds(
    alice.collection(`users/${ALICE_UID}/ai_threads`).doc("th_1").set({
      userId: ALICE_UID,
      title: "Hỏi về cân bằng",
      mode: "GENERAL",
      lastModel: "gemini-4-hydrogen",
      messages: ["user::Xin chào", "model::Chào bạn"],
      createdAt: t,
      updatedAt: t,
    })
  );

  await assertSucceeds(
    alice.collection(`users/${ALICE_UID}/calculations`).doc("calc_1").set({
      userId: ALICE_UID,
      category: "STOICHIOMETRY",
      title: "Số mol NaCl",
      inputSummary: "m=5.844g, M=58.44g/mol",
      resultSummary: "n=0.1000 mol",
      formulaUsed: "n = m / M",
      provenanceType: "DETERMINISTIC",
      createdAt: t,
    })
  );
  // Calculations are immutable
  await assertFails(
    alice.collection(`users/${ALICE_UID}/calculations`).doc("calc_1").update({
      resultSummary: "tampered",
    })
  );
});
