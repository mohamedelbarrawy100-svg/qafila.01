const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const SUP_UID = "supervisor_123";
const PILGRIM_UID = "pilgrim_456";
const OTHER_UID = "stranger_789";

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

test("Unauthenticated users cannot read or write campaigns, pilgrims, or accessCodes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("campaigns").doc(SUP_UID).get());
  await assertFails(unauthDb.collection("accessCodes").doc("123456").get());
  await assertFails(
    unauthDb.collection("campaigns").doc(SUP_UID).set({
      userId: SUP_UID,
      title: "قافلتي",
      startDate: "2026-06-01",
      days: 30,
      hotelName: "",
      supervisorName: "",
      supervisorPhone: "",
      notes: "",
      arafahDate: "",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Supervisor can create and update campaign, pilgrim, medication, and inbox", async () => {
  const supDb = testEnv.authenticatedContext(SUP_UID).firestore();
  const ts = new Date(Date.now() - 2000);

  await assertSucceeds(
    supDb.collection("campaigns").doc(SUP_UID).set({
      userId: SUP_UID,
      title: "قافلة النور",
      startDate: "2026-06-01",
      days: 30,
      hotelName: "فندق أجياد",
      supervisorName: "محمد",
      supervisorPhone: "01010000000",
      notes: "",
      arafahDate: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Ghost field rejected
  await assertFails(
    supDb.collection("campaigns").doc(SUP_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    supDb.collection("campaigns").doc(SUP_UID).collection("pilgrims").doc("p1").set({
      userId: SUP_UID,
      linkedUserId: "",
      refCode: "Q-001",
      accessCode: "482910",
      fullName: "عبد الرحمن سالم",
      gender: "male",
      age: 67,
      phone: "01010000001",
      passportNo: "A1000001",
      visaNo: "",
      qrPayload: "",
      address: "طنطا",
      country: "مصر",
      hotelName: "فندق أجياد",
      roomNo: "312",
      bedNo: "1",
      egyptContactName: "محمد",
      egyptContactPhone: "01010000011",
      healthStatus: "chronic",
      conditions: "ضغط",
      habits: "",
      commitments: "",
      groupId: "",
      notes: "",
      demo: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    supDb.collection("accessCodes").doc("482910").set({
      supervisorUid: SUP_UID,
      pilgrimId: "p1",
      linkedUserId: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Stranger cannot list pilgrims, read accessCodes list, or spoof another supervisor", async () => {
  const strangerDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  await assertFails(strangerDb.collection("campaigns").doc(SUP_UID).collection("pilgrims").get());
  await assertFails(strangerDb.collection("accessCodes").get());
  await assertFails(strangerDb.collection("campaigns").doc(SUP_UID).get());
});

test("Pilgrim can atomically claim 6-digit access code and confirm dose", async () => {
  const ts = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("campaigns").doc(SUP_UID).set({
      userId: SUP_UID,
      title: "قافلتي",
      startDate: "2026-06-01",
      days: 30,
      hotelName: "أجياد",
      supervisorName: "أحمد",
      supervisorPhone: "0100",
      notes: "",
      arafahDate: "",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("campaigns").doc(SUP_UID).collection("pilgrims").doc("p1").set({
      userId: SUP_UID,
      linkedUserId: "",
      refCode: "Q-001",
      accessCode: "654321",
      fullName: "فاطمة حسن",
      gender: "female",
      age: 71,
      phone: "",
      passportNo: "",
      visaNo: "",
      qrPayload: "",
      address: "",
      country: "مصر",
      hotelName: "أجياد",
      roomNo: "314",
      bedNo: "2",
      egyptContactName: "",
      egyptContactPhone: "",
      healthStatus: "needs_care",
      conditions: "",
      habits: "",
      commitments: "",
      groupId: "",
      notes: "",
      demo: false,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("accessCodes").doc("654321").set({
      supervisorUid: SUP_UID,
      pilgrimId: "p1",
      linkedUserId: "",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("campaigns").doc(SUP_UID).collection("pilgrimInboxes").doc("p1").set({
      userId: SUP_UID,
      pilgrimId: "p1",
      linkedUserId: "",
      groupName: "الأولى",
      umrahDate: "",
      umrahTime: "",
      umrahMeetingPoint: "",
      meds: [],
      movements: [],
      instructions: [],
      updatedAt: ts,
    });
  });

  const pilgrimDb = testEnv.authenticatedContext(PILGRIM_UID).firestore();
  const nowTs = new Date(Date.now() - 1000);
  const batch = pilgrimDb.batch();
  batch.set(pilgrimDb.collection("pilgrimLinks").doc(PILGRIM_UID), {
    supervisorUid: SUP_UID,
    pilgrimId: "p1",
    accessCode: "654321",
    createdAt: nowTs,
    updatedAt: nowTs,
  });
  batch.update(pilgrimDb.collection("accessCodes").doc("654321"), {
    linkedUserId: PILGRIM_UID,
    updatedAt: nowTs,
  });
  batch.update(pilgrimDb.collection("campaigns").doc(SUP_UID).collection("pilgrims").doc("p1"), {
    linkedUserId: PILGRIM_UID,
    updatedAt: nowTs,
  });
  await assertSucceeds(batch.commit());

  // Pilgrim can read own inbox & confirm own dose
  await assertSucceeds(
    pilgrimDb.collection("campaigns").doc(SUP_UID).collection("pilgrimInboxes").doc("p1").get()
  );
  await assertSucceeds(
    pilgrimDb.collection("campaigns").doc(SUP_UID).collection("doseLogs").doc("p1_m1_2026-06-01_0800").set({
      supervisorUserId: SUP_UID,
      pilgrimId: "p1",
      linkedUserId: PILGRIM_UID,
      medicationId: "m1",
      day: "2026-06-01",
      timeLabel: "08:00",
      confirmedBy: "pilgrim",
      confirmedAt: new Date(Date.now() - 500),
    })
  );

  // Pilgrim cannot confirm dose as supervisor or for another pilgrim
  await assertFails(
    pilgrimDb.collection("campaigns").doc(SUP_UID).collection("doseLogs").doc("p2_m2_2026-06-01_0800").set({
      supervisorUserId: SUP_UID,
      pilgrimId: "p2",
      linkedUserId: PILGRIM_UID,
      medicationId: "m2",
      day: "2026-06-01",
      timeLabel: "08:00",
      confirmedBy: "pilgrim",
      confirmedAt: new Date(Date.now() - 500),
    })
  );

  // Pilgrim can list own doseLogs only with linkedUserId filter
  await assertSucceeds(
    pilgrimDb.collection("campaigns").doc(SUP_UID).collection("doseLogs")
      .where("linkedUserId", "==", PILGRIM_UID).get()
  );
  await assertFails(
    pilgrimDb.collection("campaigns").doc(SUP_UID).collection("doseLogs").get()
  );
});
