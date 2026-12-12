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

test("Supervisor can manage ritualSteps while strangers are denied", async () => {
  const supDb = testEnv.authenticatedContext(SUP_UID).firestore();
  const strangerDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const ts = new Date(Date.now() - 1000);

  await assertSucceeds(
    supDb.collection("campaigns").doc(SUP_UID).collection("ritualSteps").doc("ihram_umrah").set({
      userId: SUP_UID,
      stepKey: "ihram_umrah",
      completed: true,
      notes: "تم إحرام الفوج الأول من الميقات",
      updatedAt: ts,
    })
  );

  await assertFails(
    strangerDb.collection("campaigns").doc(SUP_UID).collection("ritualSteps").doc("ihram_umrah").get()
  );
  await assertFails(
    strangerDb.collection("campaigns").doc(SUP_UID).collection("ritualSteps").get()
  );
});

test("Supervisor can create and resolve health/delay alerts and update pilgrim delayStatus", async () => {
  const supDb = testEnv.authenticatedContext(SUP_UID).firestore();
  const strangerDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const ts = new Date(Date.now() - 2000);

  await assertSucceeds(
    supDb.collection("campaigns").doc(SUP_UID).collection("pilgrims").doc("p10").set({
      userId: SUP_UID,
      linkedUserId: "",
      refCode: "Q-010",
      accessCode: "918273",
      fullName: "حسين محمود",
      gender: "male",
      age: 68,
      phone: "01012223344",
      passportNo: "A555000",
      visaNo: "",
      qrPayload: "",
      address: "القاهرة",
      country: "مصر",
      hotelName: "فندق أجياد",
      roomNo: "204",
      bedNo: "1",
      egyptContactName: "",
      egyptContactPhone: "",
      healthStatus: "healthy",
      delayStatus: "on_time",
      delayNote: "",
      conditions: "",
      habits: "",
      commitments: "",
      groupId: "g1",
      notes: "",
      demo: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    supDb.collection("campaigns").doc(SUP_UID).collection("pilgrims").doc("p10").update({
      healthStatus: "needs_care",
      delayStatus: "delayed",
      delayNote: "متأخر عن نقطة التجمع 15 دقيقة",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject invalid delayStatus enum
  await assertFails(
    supDb.collection("campaigns").doc(SUP_UID).collection("pilgrims").doc("p10").update({
      delayStatus: "lost",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Create supervisor alert
  await assertSucceeds(
    supDb.collection("campaigns").doc(SUP_UID).collection("alerts").doc("al_1").set({
      userId: SUP_UID,
      alertType: "group_delay",
      pilgrimId: "p10",
      pilgrimName: "حسين محمود",
      roomNo: "204",
      groupId: "g1",
      groupName: "المجموعة الأولى",
      title: "تأخر عن المجموعة",
      message: "الحاج حسين محمود متأخر عن التجمع في لوبي الفندق",
      severity: "high",
      resolved: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Resolve alert (partial update)
  await assertSucceeds(
    supDb.collection("campaigns").doc(SUP_UID).collection("alerts").doc("al_1").update({
      resolved: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable field modification or invalid alertType
  await assertFails(
    supDb.collection("campaigns").doc(SUP_UID).collection("alerts").doc("al_1").update({
      pilgrimId: "p99",
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    supDb.collection("campaigns").doc(SUP_UID).collection("alerts").doc("al_2").set({
      userId: SUP_UID,
      alertType: "unknown_type",
      pilgrimId: "p10",
      pilgrimName: "حسين محمود",
      roomNo: "204",
      groupId: "g1",
      groupName: "المجموعة الأولى",
      title: "تنبيه",
      message: "رسالة",
      severity: "high",
      resolved: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Stranger cannot read, list, create, or resolve alerts
  await assertFails(strangerDb.collection("campaigns").doc(SUP_UID).collection("alerts").get());
  await assertFails(strangerDb.collection("campaigns").doc(SUP_UID).collection("alerts").doc("al_1").get());
  await assertFails(
    strangerDb.collection("campaigns").doc(SUP_UID).collection("alerts").doc("al_1").update({
      resolved: false,
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Supervisor can manage pharmacy medInventory, dispense atomically to pilgrims, and strangers are denied", async () => {
  const supDb = testEnv.authenticatedContext(SUP_UID).firestore();
  const strangerDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const ts = new Date(Date.now() - 2000);

  // Create inventory item
  await assertSucceeds(
    supDb.collection("campaigns").doc(SUP_UID).collection("medInventory").doc("st_1").set({
      userId: SUP_UID,
      name: "جلوكوفاج 500",
      category: "chronic",
      strength: "500 ملجم",
      unit: "tablet",
      quantity: 60,
      lowThreshold: 15,
      expiryDate: "2027-05-01",
      notes: "يحفظ في درجة حرارة الغرفة",
      demo: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject negative quantity or invalid category
  await assertFails(
    supDb.collection("campaigns").doc(SUP_UID).collection("medInventory").doc("st_bad").set({
      userId: SUP_UID,
      name: "دواء خطأ",
      category: "invalid_cat",
      strength: "",
      unit: "tablet",
      quantity: 10,
      lowThreshold: 5,
      expiryDate: "",
      notes: "",
      demo: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    supDb.collection("campaigns").doc(SUP_UID).collection("medInventory").doc("st_1").update({
      quantity: -1,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Atomic dispense batch: decrement stock + create dispenseLog + optional low_stock alert
  const batch = supDb.batch();
  batch.update(supDb.collection("campaigns").doc(SUP_UID).collection("medInventory").doc("st_1"), {
    quantity: 10,
    updatedAt: new Date(Date.now() - 500),
  });
  batch.set(supDb.collection("campaigns").doc(SUP_UID).collection("dispenseLogs").doc("disp_1"), {
    userId: SUP_UID,
    stockItemId: "st_1",
    medicationName: "جلوكوفاج 500",
    pilgrimId: "p1",
    pilgrimName: "عبد الرحمن سالم",
    quantityDispensed: 50,
    unit: "tablet",
    reason: "صرف شهري للحاج",
    dispensedBy: "supervisor",
    day: "2026-06-01",
    demo: false,
    dispensedAt: new Date(Date.now() - 500),
  });
  batch.set(supDb.collection("campaigns").doc(SUP_UID).collection("alerts").doc("al_stock_1"), {
    userId: SUP_UID,
    alertType: "low_stock",
    pilgrimId: "st_1",
    pilgrimName: "صيدلية القافلة",
    roomNo: "",
    groupId: "",
    groupName: "",
    title: "انخفاض مخزون: جلوكوفاج 500",
    message: "المتبقي ١٠ قرص فقط",
    severity: "high",
    resolved: false,
    createdAt: new Date(Date.now() - 500),
    updatedAt: new Date(Date.now() - 500),
  });
  await assertSucceeds(batch.commit());

  // Reject dispense pointing to non-existent stockItemId
  await assertFails(
    supDb.collection("campaigns").doc(SUP_UID).collection("dispenseLogs").doc("disp_orphan").set({
      userId: SUP_UID,
      stockItemId: "missing_stock",
      medicationName: "وهمي",
      pilgrimId: "p1",
      pilgrimName: "حاج",
      quantityDispensed: 2,
      unit: "tablet",
      reason: "",
      dispensedBy: "supervisor",
      day: "2026-06-01",
      demo: false,
      dispensedAt: new Date(Date.now() - 200),
    })
  );

  // Reject update on dispenseLogs (immutable)
  await assertFails(
    supDb.collection("campaigns").doc(SUP_UID).collection("dispenseLogs").doc("disp_1").update({
      quantityDispensed: 1,
    })
  );

  // Stranger cannot access medInventory or dispenseLogs
  await assertFails(strangerDb.collection("campaigns").doc(SUP_UID).collection("medInventory").get());
  await assertFails(strangerDb.collection("campaigns").doc(SUP_UID).collection("dispenseLogs").get());
});

test("Supervisor can manage supplyItems and aiCaptureArchives while invalid writes and strangers are denied", async () => {
  const supDb = testEnv.authenticatedContext(SUP_UID).firestore();
  const strangerDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const ts = new Date(Date.now() - 2000);

  await assertSucceeds(
    supDb.collection("campaigns").doc(SUP_UID).collection("supplyItems").doc("sup_1").set({
      userId: SUP_UID,
      name: "كرسي متحرك قابل للطي",
      category: "mobility",
      specs: "ألومنيوم خفيف",
      unitLabel: "كرسي",
      quantity: 3,
      ownerScope: "supervisor",
      pilgrimId: "",
      pilgrimName: "",
      storageLocation: "غرفة المشرف",
      status: "active",
      source: "ai_camera",
      notes: "مجهز لكبار السن بعرفة ومنى",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    supDb.collection("campaigns").doc(SUP_UID).collection("supplyItems").doc("sup_pilgrim_1").set({
      userId: SUP_UID,
      name: "حقيبة طبية محمولة",
      category: "pilgrim_belonging",
      specs: "أنسولين + جهاز قياس سكر",
      unitLabel: "حقيبة",
      quantity: 1,
      ownerScope: "pilgrim",
      pilgrimId: "p1",
      pilgrimName: "عبد الرحمن سالم",
      storageLocation: "غرفة 312",
      status: "active",
      source: "ai_voice",
      notes: "تحفظ مبردة",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Update quantity & archive status
  await assertSucceeds(
    supDb.collection("campaigns").doc(SUP_UID).collection("supplyItems").doc("sup_1").update({
      quantity: 2,
      status: "archived",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject invalid ownerScope or negative quantity
  await assertFails(
    supDb.collection("campaigns").doc(SUP_UID).collection("supplyItems").doc("sup_bad").set({
      userId: SUP_UID,
      name: "غرض",
      category: "other",
      specs: "",
      unitLabel: "قطعة",
      quantity: 1,
      ownerScope: "stranger_scope",
      pilgrimId: "",
      pilgrimName: "",
      storageLocation: "",
      status: "active",
      source: "manual",
      notes: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    supDb.collection("campaigns").doc(SUP_UID).collection("supplyItems").doc("sup_1").update({
      quantity: -2,
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Create AI capture archive record
  await assertSucceeds(
    supDb.collection("campaigns").doc(SUP_UID).collection("aiCaptureArchives").doc("arch_1").set({
      userId: SUP_UID,
      captureMode: "image",
      title: "فرز صيدلية ومعدات الفوج الأول",
      summary: "تم عد ٣ علب بنادول و٢ كرسي متحرك وتوزيعهم.",
      transcript: "",
      ownerScope: "mixed",
      pilgrimId: "",
      pilgrimName: "",
      totalItems: 2,
      totalUnits: 5,
      itemsSummary: "بنادول إكسترا (٣ علب) • كرسي متحرك (٢ كرسي)",
      routedSections: ["مخزن الصيدلية", "عهدة المشرف"],
      archivedOnly: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject invalid captureMode or modifying transcript on update
  await assertFails(
    supDb.collection("campaigns").doc(SUP_UID).collection("aiCaptureArchives").doc("arch_bad").set({
      userId: SUP_UID,
      captureMode: "video_raw",
      title: "سجل",
      summary: "",
      transcript: "",
      ownerScope: "supervisor",
      pilgrimId: "",
      pilgrimName: "",
      totalItems: 0,
      totalUnits: 0,
      itemsSummary: "",
      routedSections: [],
      archivedOnly: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    supDb.collection("campaigns").doc(SUP_UID).collection("aiCaptureArchives").doc("arch_1").update({
      transcript: "تعديل ممنوع",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Stranger cannot access supplyItems or aiCaptureArchives
  await assertFails(strangerDb.collection("campaigns").doc(SUP_UID).collection("supplyItems").get());
  await assertFails(strangerDb.collection("campaigns").doc(SUP_UID).collection("aiCaptureArchives").get());
});

test("Linked pilgrim can trigger health_emergency distress and escalate healthStatus to needs_care while abuses fail", async () => {
  const ts = new Date(Date.now() - 4000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("campaigns").doc(SUP_UID).collection("pilgrims").doc("p1").set({
      userId: SUP_UID,
      linkedUserId: PILGRIM_UID,
      refCode: "Q-001",
      accessCode: "654321",
      fullName: "حسين محمود",
      gender: "male",
      age: 69,
      phone: "01012345678",
      passportNo: "",
      visaNo: "",
      qrPayload: "",
      address: "",
      country: "مصر",
      hotelName: "أجياد",
      roomNo: "205",
      bedNo: "1",
      egyptContactName: "",
      egyptContactPhone: "",
      healthStatus: "chronic",
      conditions: "ضغط وسكر",
      habits: "",
      commitments: "",
      groupId: "g1",
      notes: "",
      demo: false,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("pilgrimLinks").doc(PILGRIM_UID).set({
      supervisorUid: SUP_UID,
      pilgrimId: "p1",
      accessCode: "654321",
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const pilgrimDb = testEnv.authenticatedContext(PILGRIM_UID).firestore();
  const supDb = testEnv.authenticatedContext(SUP_UID).firestore();
  const strangerDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const nowTs = new Date(Date.now() - 500);

  // Linked pilgrim can send health_emergency alert and escalate healthStatus to needs_care
  const batch = pilgrimDb.batch();
  batch.set(pilgrimDb.collection("campaigns").doc(SUP_UID).collection("alerts").doc("emg_1"), {
    userId: SUP_UID,
    alertType: "health_emergency",
    pilgrimId: "p1",
    pilgrimName: "حسين محمود",
    roomNo: "205",
    groupId: "g1",
    groupName: "المجموعة ١",
    title: "نداء طوارئ صحي: حسين محمود",
    message: "تدهور مفاجئ بالحالة الصحية (ضيق تنفس)",
    severity: "high",
    resolved: false,
    createdAt: nowTs,
    updatedAt: nowTs,
  });
  batch.update(pilgrimDb.collection("campaigns").doc(SUP_UID).collection("pilgrims").doc("p1"), {
    healthStatus: "needs_care",
    updatedAt: nowTs,
  });
  await assertSucceeds(batch.commit());

  // Pilgrim cannot spoof low_stock alert or change fullName
  await assertFails(
    pilgrimDb.collection("campaigns").doc(SUP_UID).collection("alerts").doc("emg_bad").set({
      userId: SUP_UID,
      alertType: "low_stock",
      pilgrimId: "p1",
      pilgrimName: "حسين محمود",
      roomNo: "205",
      groupId: "g1",
      groupName: "",
      title: "تنبيه وهمي",
      message: "غير مصرح",
      severity: "high",
      resolved: false,
      createdAt: nowTs,
      updatedAt: nowTs,
    })
  );
  await assertFails(
    pilgrimDb.collection("campaigns").doc(SUP_UID).collection("pilgrims").doc("p1").update({
      fullName: "اسم معدل",
      updatedAt: nowTs,
    })
  );

  // Stranger cannot create emergency alerts
  await assertFails(
    strangerDb.collection("campaigns").doc(SUP_UID).collection("alerts").doc("emg_stranger").set({
      userId: SUP_UID,
      alertType: "health_emergency",
      pilgrimId: "p1",
      pilgrimName: "حسين محمود",
      roomNo: "205",
      groupId: "g1",
      groupName: "",
      title: "نداء",
      message: "غريب",
      severity: "high",
      resolved: false,
      createdAt: nowTs,
      updatedAt: nowTs,
    })
  );

  // Supervisor can resolve emergency alert
  await assertSucceeds(
    supDb.collection("campaigns").doc(SUP_UID).collection("alerts").doc("emg_1").update({
      resolved: true,
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Supervisor and linked pilgrim can update Mashaaer locations while invalid coordinates/strangers fail", async () => {
  const ts = new Date(Date.now() - 4000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("campaigns").doc(SUP_UID).collection("groups").doc("g1").set({
      userId: SUP_UID,
      name: "المجموعة الأولى",
      umrahDate: "",
      umrahTime: "",
      meetingPoint: "مخيم منى",
      notes: "",
      sortOrder: 0,
      locationZone: "mina",
      latitude: 21.4133,
      longitude: 39.8933,
      locationNote: "مخيم ١٤",
      locationUpdatedAtMillis: 1700000000000,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("campaigns").doc(SUP_UID).collection("pilgrims").doc("p1").set({
      userId: SUP_UID,
      linkedUserId: PILGRIM_UID,
      refCode: "Q-001",
      accessCode: "654321",
      fullName: "خالد عبد الله",
      gender: "male",
      age: 64,
      phone: "01012345678",
      passportNo: "",
      visaNo: "",
      qrPayload: "",
      address: "",
      country: "مصر",
      hotelName: "أجياد",
      roomNo: "102",
      bedNo: "1",
      egyptContactName: "",
      egyptContactPhone: "",
      healthStatus: "healthy",
      conditions: "",
      habits: "",
      commitments: "",
      groupId: "g1",
      notes: "",
      demo: false,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const supDb = testEnv.authenticatedContext(SUP_UID).firestore();
  const pilgrimDb = testEnv.authenticatedContext(PILGRIM_UID).firestore();
  const strangerDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const nowTs = new Date(Date.now() - 300);

  // Supervisor updates group location to Arafat
  await assertSucceeds(
    supDb.collection("campaigns").doc(SUP_UID).collection("groups").doc("g1").update({
      locationZone: "arafat",
      latitude: 21.3549,
      longitude: 39.9841,
      locationNote: "مربع ١٠ جبل الرحمة",
      locationUpdatedAtMillis: Date.now(),
      updatedAt: nowTs,
    })
  );

  // Linked pilgrim updates own GPS location to Jamarat
  await assertSucceeds(
    pilgrimDb.collection("campaigns").doc(SUP_UID).collection("pilgrims").doc("p1").update({
      locationZone: "jamarat",
      latitude: 21.4207,
      longitude: 39.8732,
      locationNote: "الدور الثاني - الجمرات",
      locationSource: "gps",
      locationUpdatedAtMillis: Date.now(),
      updatedAt: nowTs,
    })
  );

  // Invalid locationZone or out-of-range latitude fails
  await assertFails(
    pilgrimDb.collection("campaigns").doc(SUP_UID).collection("pilgrims").doc("p1").update({
      locationZone: "invalid_site",
      updatedAt: nowTs,
    })
  );
  await assertFails(
    pilgrimDb.collection("campaigns").doc(SUP_UID).collection("pilgrims").doc("p1").update({
      latitude: 120.0,
      updatedAt: nowTs,
    })
  );

  // Stranger cannot update group or pilgrim location
  await assertFails(
    strangerDb.collection("campaigns").doc(SUP_UID).collection("groups").doc("g1").update({
      locationZone: "haram",
      updatedAt: nowTs,
    })
  );
});




