const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const COMPANY_A_UID = "company_a_admin";
const COMPANY_B_UID = "company_b_admin";
const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const validVisitor = {
  passNumber: "SAIT-DXB-260001",
  branchName: "Sait FZCO - Dubai",
  branchCode: "SAIT-DXB",
  fullName: "John Doe",
  mobileNumber: "+971 50 123 4567",
  companyName: "Acme Corp",
  visitType: "Walk-In",
  department: "PROJECTS",
  purpose: "Meeting",
  personToMeet: "Jane Smith",
  email: "john@acme.com",
  status: "CHECKED_IN",
  checkInFormattedTime: "04 Dec 2026, 10:00 AM",
  timestamp: Date.now(),
};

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
  await testEnv.clearFirestore();
});

test("multi-tenant isolation prevents Company B and unauthenticated users from reading Company A logs or private settings", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.doc(`users/${COMPANY_A_UID}/visitors/SAIT-DXB-260001`).set(validVisitor);
    await db.doc(`users/${COMPANY_A_UID}/settings/organization`).set({
      adminPin: "9999",
      smtpConfig: { password: "secret" },
    });
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const companyADb = testEnv.authenticatedContext(COMPANY_A_UID).firestore();
  const companyBDb = testEnv.authenticatedContext(COMPANY_B_UID).firestore();

  await assertFails(unauthDb.doc(`users/${COMPANY_A_UID}/visitors/SAIT-DXB-260001`).get());
  await assertFails(unauthDb.doc(`users/${COMPANY_A_UID}/settings/organization`).get());
  await assertFails(companyBDb.doc(`users/${COMPANY_A_UID}/visitors/SAIT-DXB-260001`).get());
  await assertFails(companyBDb.doc(`users/${COMPANY_A_UID}/settings/organization`).get());

  await assertSucceeds(companyADb.doc(`users/${COMPANY_A_UID}/visitors/SAIT-DXB-260001`).get());
  await assertSucceeds(companyADb.doc(`users/${COMPANY_A_UID}/settings/organization`).get());
});

test("public_portal config is readable for Touchless QR while rejecting sensitive fields", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const companyADb = testEnv.authenticatedContext(COMPANY_A_UID).firestore();

  await assertSucceeds(
    companyADb.doc(`users/${COMPANY_A_UID}/public_portal/config`).set({
      branches: [{ id: "sait_dxb", name: "Sait FZCO - Dubai" }],
      visitPurposes: ["Meeting"],
    })
  );
  await assertSucceeds(unauthDb.doc(`users/${COMPANY_A_UID}/public_portal/config`).get());
  await assertFails(unauthDb.collection(`users/${COMPANY_A_UID}/public_portal`).get());

  await assertFails(
    companyADb.doc(`users/${COMPANY_A_UID}/public_portal/config`).set({
      branches: [],
      smtpConfig: { password: "leaked" },
    })
  );
});

test("touchless QR portal can submit valid visitor check-in to target tenant but cannot exceed field size limits", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  await assertSucceeds(
    unauthDb.doc(`users/${COMPANY_A_UID}/visitors/WEB-REG-12345`).set({
      ...validVisitor,
      passNumber: "WEB-REG-12345",
    })
  );

  await assertFails(
    unauthDb.doc(`users/${COMPANY_A_UID}/visitors/WEB-REG-OVERSIZED`).set({
      ...validVisitor,
      passNumber: "WEB-REG-OVERSIZED",
      fullName: "A".repeat(200),
    })
  );

  await assertFails(
    unauthDb.doc(`users/${COMPANY_A_UID}/visitors/WEB-REG-SPOOF`).set({
      ...validVisitor,
      passNumber: "WEB-REG-SPOOF",
      status: "CHECKED_OUT",
    })
  );

  await assertFails(
    unauthDb.doc(`users/${COMPANY_A_UID}/visitors/WEB-REG-UID`).set({
      ...validVisitor,
      passNumber: "WEB-REG-UID",
      userId: COMPANY_A_UID,
    })
  );

  await assertFails(
    unauthDb.doc(`users/${COMPANY_A_UID}/visitors/WEB-REG-BADTS`).set({
      ...validVisitor,
      passNumber: "WEB-REG-BADTS",
      timestamp: 1000,
    })
  );
});

test("mail queue and legacy global collections block unauthenticated spam and cross-account access", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const companyADb = testEnv.authenticatedContext(COMPANY_A_UID).firestore();

  await assertFails(unauthDb.collection("mail").add({ to: ["victim@example.com"], message: { subject: "Hi" } }));
  await assertFails(
    companyADb.collection("mail").add({ userId: COMPANY_B_UID, to: ["victim@example.com"], message: { subject: "Hi" } })
  );
  await assertFails(
    companyADb.collection("mail").add({
      userId: COMPANY_A_UID,
      to: Array.from({ length: 12 }, (_, i) => `user${i}@example.com`),
      message: { subject: "Bulk spam" },
    })
  );
  await assertSucceeds(
    companyADb.collection("mail").add({
      userId: COMPANY_A_UID,
      to: ["host@company-a.com"],
      message: { subject: "Visitor Checked In" },
    })
  );

  await assertFails(unauthDb.doc("settings/organization").get());
  await assertFails(companyADb.doc("visitors/SAIT-DXB-260001").get());
});
