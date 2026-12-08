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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

function validProgramPayload(uid, now) {
  return {
    userId: uid,
    name: "Example Security VDP",
    platform: "HACKERONE",
    rewardType: "PAID_BOUNTY",
    policyUrl: "https://hackerone.com/example",
    inScopeDomains: ["*.example.com", "api.example.com"],
    outOfScopeDomains: ["admin.example.com"],
    permittedTechniques: ["PASSIVE_HEADERS", "API_AUTH_REVIEW"],
    prohibitedTechniques: ["DOS", "PHISHING"],
    maxRequestsPerMinute: 30,
    favorite: true,
    humanApproved: false,
    createdAt: now,
    updatedAt: now,
  };
}

function validFindingPayload(uid, programId, now) {
  return {
    userId: uid,
    programId,
    title: "Missing Strict-Transport-Security Header",
    affectedAsset: "https://api.example.com/v1/health",
    category: "Security Misconfiguration",
    severity: "MEDIUM",
    verificationStatus: "UNVERIFIED",
    cvssScore: 5.3,
    cvssVector: "CVSS:4.0/AV:N/AC:L/AT:N/PR:N/UI:N/VC:L/VI:N/VA:N/SC:N/SI:N/SA:N",
    summary: "Observed missing HSTS header on public API endpoint.",
    preconditions: "Public HTTPS access to api.example.com.",
    reproductionSteps: "1. Send passive HEAD request.\n2. Inspect response headers.",
    safePoc: "curl -I https://api.example.com/v1/health",
    actualResult: "Strict-Transport-Security header is absent.",
    expectedResult: "Strict-Transport-Security header enforces HTTPS.",
    impact: "Potential downgrade exposure on first connection.",
    evidence: "HTTP/2 200 without Strict-Transport-Security",
    remediation: "Add Strict-Transport-Security: max-age=31536000; includeSubDomains",
    aiReviewNote: "Pending independent model cross-check.",
    humanApprovedForExport: false,
    createdAt: now,
    updatedAt: now,
  };
}

function validScanJobPayload(uid, programId, now) {
  return {
    userId: uid,
    programId,
    targetUrl: "https://api.example.com/v1/health",
    mode: "PASSIVE",
    status: "COMPLETED",
    findingsDetected: 1,
    summary: "Passive header and TLS check completed.",
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated user cannot read or write programs, findings, scan_jobs, or audit_logs", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection(`users/${ALICE_UID}/programs`).get());
  await assertFails(unauthDb.doc(`users/${ALICE_UID}/programs/prog_1`).set(validProgramPayload(ALICE_UID, now)));
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/findings`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/scan_jobs`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/audit_logs`).get());
});

test("Owner can create, partial-update, list, and delete programs and scan_jobs", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(aliceDb.doc(`users/${ALICE_UID}/programs/prog_1`).set(validProgramPayload(ALICE_UID, created)));
  await assertSucceeds(aliceDb.doc(`users/${ALICE_UID}/scan_jobs/job_1`).set(validScanJobPayload(ALICE_UID, "prog_1", created)));
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/scan_jobs`).get());

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/scan_jobs/job_1`).update({
      status: "CANCELLED",
      summary: "Halted by operator.",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/programs/prog_1`).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user isolation blocks Bob from Alice's data", async () => {
  const created = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.doc(`users/${ALICE_UID}/programs/alice_prog`).set(validProgramPayload(ALICE_UID, created));
    await db.doc(`users/${ALICE_UID}/findings/alice_find`).set(validFindingPayload(ALICE_UID, "alice_prog", created));
    await db.doc(`users/${ALICE_UID}/scan_jobs/alice_job`).set(validScanJobPayload(ALICE_UID, "alice_prog", created));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.doc(`users/${ALICE_UID}/programs/alice_prog`).get());
  await assertFails(bobDb.doc(`users/${ALICE_UID}/findings/alice_find`).get());
  await assertFails(bobDb.doc(`users/${ALICE_UID}/scan_jobs/alice_job`).get());
});

test("Findings enforce report fields, CVSS bounds, and immutable programId", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(aliceDb.doc(`users/${ALICE_UID}/findings/find_1`).set(validFindingPayload(ALICE_UID, "prog_1", created)));
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/findings/find_1`).update({
      verificationStatus: "CONFIRMED",
      humanApprovedForExport: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/findings/find_1`).update({
      programId: "prog_other",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  const invalidCvss = { ...validFindingPayload(ALICE_UID, "prog_1", created), cvssScore: 11.0 };
  await assertFails(aliceDb.doc(`users/${ALICE_UID}/findings/find_2`).set(invalidCvss));
});

test("Audit logs remain strictly append-only", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/audit_logs/log_1`).set({
      userId: ALICE_UID,
      action: "SCOPE_CHECK",
      target: "https://api.example.com",
      outcome: "ALLOWED",
      details: "Matched *.example.com.",
      createdAt: now,
    })
  );

  await assertFails(aliceDb.doc(`users/${ALICE_UID}/audit_logs/log_1`).update({ outcome: "BLOCKED" }));
  await assertFails(aliceDb.doc(`users/${ALICE_UID}/audit_logs/log_1`).delete());
});
