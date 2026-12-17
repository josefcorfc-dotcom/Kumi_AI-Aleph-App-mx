const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_operator_1";
const BOB_UID = "bob_operator_2";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validAuditPayload(uid, overrides = {}) {
  const past = new Date(Date.now() - 2000);
  return {
    userId: uid,
    mode: "check",
    requestedModel: "gemini-4-hydrogen",
    effectiveModel: "gemini-4-hydrogen",
    failoverUsed: false,
    allowSend: false,
    maxOutputTokens: 1024,
    promptBytes: 128,
    checksPassed: 6,
    checksTotal: 6,
    verdict: "PASSED",
    summary: "Local check passed: 6/6 checks OK, no API key embedded.",
    createdAt: past,
    updatedAt: past,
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

test("Unauthenticated user cannot read or write audit_runs", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("audit_runs").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("audit_runs").doc("run_1").set(
      validAuditPayload(ALICE_UID)
    )
  );
});

test("Owner can create, list, get, partially update summary, and delete audit_run", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const runsCol = aliceDb.collection("users").doc(ALICE_UID).collection("audit_runs");

  await assertSucceeds(runsCol.doc("run_001").set(validAuditPayload(ALICE_UID)));
  await assertSucceeds(runsCol.get());
  await assertSucceeds(runsCol.doc("run_001").get());
  await assertSucceeds(
    runsCol.doc("run_001").update({
      summary: "Updated redacted note for Frankfurt pilot review.",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(runsCol.doc("run_001").delete());
});

test("Cross-user access is denied for read, list, create, update, and delete", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore()
      .collection("users").doc(BOB_UID)
      .collection("audit_runs").doc("bob_run_1")
      .set(validAuditPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobRuns = aliceDb.collection("users").doc(BOB_UID).collection("audit_runs");
  await assertFails(bobRuns.get());
  await assertFails(bobRuns.doc("bob_run_1").get());
  await assertFails(bobRuns.doc("bob_run_1").update({ summary: "Hijacked", updatedAt: new Date(Date.now() - 500) }));
  await assertFails(bobRuns.doc("bob_run_1").delete());
  await assertFails(bobRuns.doc("alice_injected").set(validAuditPayload(ALICE_UID)));
});

test("Shadow fields, deprecated models, oversized bytes, future timestamps, and immutable mutations are rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const runsCol = aliceDb.collection("users").doc(ALICE_UID).collection("audit_runs");

  // Extra @DocumentId 'id' or ghost field rejected
  await assertFails(runsCol.doc("run_ghost").set(validAuditPayload(ALICE_UID, { id: "run_ghost" })));
  await assertFails(runsCol.doc("run_admin").set(validAuditPayload(ALICE_UID, { isAdmin: true })));

  // Deprecated model rejected
  await assertFails(runsCol.doc("run_dep").set(validAuditPayload(ALICE_UID, { requestedModel: "gemini-2.5-flash" })));

  // Prompt bytes > 32000 rejected
  await assertFails(runsCol.doc("run_big").set(validAuditPayload(ALICE_UID, { promptBytes: 32001 })));

  // maxOutputTokens out of bounds rejected
  await assertFails(runsCol.doc("run_tok").set(validAuditPayload(ALICE_UID, { maxOutputTokens: 9000 })));

  // Future timestamp rejected
  await assertFails(runsCol.doc("run_future").set(validAuditPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) })));

  // Valid create, then immutable createdAt mutation rejected
  await assertSucceeds(runsCol.doc("run_imm").set(validAuditPayload(ALICE_UID)));
  await assertFails(
    runsCol.doc("run_imm").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Attempting to mutate mode via update rejected
  await assertFails(
    runsCol.doc("run_imm").update({
      mode: "live",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
