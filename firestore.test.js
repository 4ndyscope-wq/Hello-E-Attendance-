const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_teacher_01";
const BOB_UID = "bob_teacher_02";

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

test("Unauthenticated user: cannot read or write batches, students, or attendance", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/batches`).get());
  await assertFails(
    unauthDb.doc(`users/${ALICE_UID}/batches/batch_1`).set({
      userId: ALICE_UID,
      name: "EPS Morning",
      customColumns: ["Roll No"],
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/batches/batch_1/students`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/batches/batch_1/attendance`).get());
});

test("Authenticated owner: valid Kotlin batch, student, and attendance payloads succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  // 1. Create batch (NO @DocumentId `id` field)
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/batches/batch_1`).set({
      userId: ALICE_UID,
      name: "Hello EPS Batch A",
      customColumns: ["Roll No", "Phone"],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // 2. Partial update batch customColumns
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/batches/batch_1`).update({
      customColumns: ["Roll No", "Phone", "Shift"],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // 3. Create student inside batch (with teacher-assigned qrCode)
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/batches/batch_1/students/stu_1`).set({
      userId: ALICE_UID,
      batchId: "batch_1",
      name: "Aarav Sharma",
      qrCode: "EPS-101",
      columnValues: { "Roll No": "EPS-01", Phone: "9800000001", Shift: "Morning" },
      sortOrder: 1,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // 3b. Partial update student qrCode succeeds, oversized qrCode (>120) fails
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/batches/batch_1/students/stu_1`).update({
      qrCode: "EPS-101-A",
      updatedAt: new Date(Date.now() - 800),
    })
  );
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/batches/batch_1/students/stu_1`).update({
      qrCode: "X".repeat(121),
      updatedAt: new Date(Date.now() - 700),
    })
  );

  // 3c. Unedited student save (only updatedAt changes) succeeds
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/batches/batch_1/students/stu_1`).update({
      name: "Aarav Sharma",
      qrCode: "EPS-101-A",
      columnValues: { "Roll No": "EPS-01", Phone: "9800000001", Shift: "Morning" },
      updatedAt: new Date(Date.now() - 650),
    })
  );

  // 4. Create attendance record for month 2026-11
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/batches/batch_1/attendance/2026-11_stu_1`).set({
      userId: ALICE_UID,
      batchId: "batch_1",
      studentId: "stu_1",
      monthKey: "2026-11",
      presentDays: [1, 2, 5, 30],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // 5. Update attendance record (tick/untick days, lock/unlock, combined update, idempotent updatedAt-only, & invalid day fails)
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/batches/batch_1/attendance/2026-11_stu_1`).update({
      presentDays: [1, 2, 30],
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/batches/batch_1/attendance/2026-11_stu_1`).update({
      lockedDays: [1, 30],
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/batches/batch_1/attendance/2026-11_stu_1`).update({
      presentDays: [1, 2, 3, 30],
      lockedDays: [1, 3, 30],
      updatedAt: new Date(Date.now() - 350),
    })
  );
  // Idempotent arrayUnion/arrayRemove resolved as no-op on arrays (only updatedAt changes)
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/batches/batch_1/attendance/2026-11_stu_1`).update({
      presentDays: [1, 2, 3, 30],
      updatedAt: new Date(Date.now() - 320),
    })
  );
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/batches/batch_1/attendance/2026-11_stu_1`).update({
      lockedDays: [35],
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // 5b. Bulk markAllStudentsForDay writeBatch succeeds (create second student + batch update/create)
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/batches/batch_1/students/stu_2`).set({
      userId: ALICE_UID,
      batchId: "batch_1",
      name: "Sita Rai",
      qrCode: "EPS-102",
      columnValues: {},
      sortOrder: 2,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  const batchWrite = aliceDb.batch();
  batchWrite.update(
    aliceDb.doc(`users/${ALICE_UID}/batches/batch_1/attendance/2026-11_stu_1`),
    { presentDays: [1, 2, 3, 4, 30], updatedAt: new Date(Date.now() - 250) }
  );
  batchWrite.set(
    aliceDb.doc(`users/${ALICE_UID}/batches/batch_1/attendance/2026-11_stu_2`),
    {
      userId: ALICE_UID,
      batchId: "batch_1",
      studentId: "stu_2",
      monthKey: "2026-11",
      presentDays: [4],
      lockedDays: [],
      createdAt: new Date(Date.now() - 250),
      updatedAt: new Date(Date.now() - 250),
    }
  );
  await assertSucceeds(batchWrite.commit());

  // 6. Kotlin-mirrored queries succeed
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/batches`).get());
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/batches/batch_1/students`).get());
  await assertSucceeds(
    aliceDb
      .collection(`users/${ALICE_UID}/batches/batch_1/attendance`)
      .where("monthKey", "==", "2026-11")
      .get()
  );
});

test("Security negative bounds: ghost fields, immutable mutation, missing parent, and cross-user isolation fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/batches/batch_1`).set({
      userId: ALICE_UID,
      name: "Hello EPS Batch A",
      customColumns: ["Roll No"],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Ghost @DocumentId `id` field rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/batches/batch_2`).set({
      id: "batch_2",
      userId: ALICE_UID,
      name: "Ghost Field Batch",
      customColumns: [],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Orphaned student without existing batch rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/batches/missing_batch/students/stu_1`).set({
      userId: ALICE_UID,
      batchId: "missing_batch",
      name: "Orphan Student",
      columnValues: {},
      sortOrder: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Tampered future timestamp rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/batches/batch_future`).set({
      userId: ALICE_UID,
      name: "Future Batch",
      customColumns: [],
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Immutable createdAt mutation rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/batches/batch_1`).update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user isolation: Bob cannot read or write Alice's batch or students
  await assertFails(bobDb.collection(`users/${ALICE_UID}/batches`).get());
  await assertFails(bobDb.doc(`users/${ALICE_UID}/batches/batch_1`).get());
  await assertFails(
    bobDb.doc(`users/${ALICE_UID}/batches/batch_1`).update({
      name: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobDb.doc(`users/${ALICE_UID}/batches/batch_1`).delete());
});
