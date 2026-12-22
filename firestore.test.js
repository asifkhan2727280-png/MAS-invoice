const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");
const nowTs = () => new Date();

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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user cannot read or write customers or invoices", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("customers").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("invoices").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
});

test("Authenticated user cannot access another user's workspace", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(BOB_UID).collection("customers").doc("cust_1").set({
      userId: BOB_UID,
      customerCode: "CUST-001",
      customerName: "Bob Client",
      mobileNumber: "03001234567",
      previousBalance: 0,
      totalInvoices: 0,
      totalPayments: 0,
      createdAt: nowTs(),
      updatedAt: nowTs(),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("customers").doc("cust_1").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("customers").get());
});

test("Owner can create user profile and rejects ghost fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Asif Khan",
      email: "asif@masengineering.pk",
      preferredLanguage: "en",
      createdAt: nowTs(),
      updatedAt: nowTs(),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Asif Khan",
      email: "asif@masengineering.pk",
      preferredLanguage: "en",
      isVerified: true,
      createdAt: nowTs(),
      updatedAt: nowTs(),
    })
  );
});

test("Owner can create customer, invoice, and invoice_items atomically in batch", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const userDoc = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(
    userDoc.collection("customers").doc("cust_1").set({
      userId: ALICE_UID,
      customerCode: "CUST-0001",
      customerName: "Al-Fatah Industries",
      mobileNumber: "03211234567",
      previousBalance: 0,
      totalInvoices: 0,
      totalPayments: 0,
      createdAt: nowTs(),
      updatedAt: nowTs(),
    })
  );

  const batch = aliceDb.batch();
  batch.set(userDoc.collection("invoices").doc("inv_1"), {
    userId: ALICE_UID,
    invoiceNumber: "INV-2026-0001",
    customerId: "cust_1",
    customerName: "Al-Fatah Industries",
    issueDate: "2026-11-15",
    dueDate: "2026-11-30",
    subtotal: 50000,
    discount: 0,
    taxAmount: 8500,
    netAmount: 58500,
    totalAmount: 58500,
    advancePayment: 0,
    previousBalance: 0,
    amountPaid: 0,
    remainingDue: 58500,
    paymentStatus: "unpaid",
    createdAt: nowTs(),
    updatedAt: nowTs(),
  });
  batch.set(userDoc.collection("invoice_items").doc("item_1"), {
    userId: ALICE_UID,
    invoiceId: "inv_1",
    itemName: "CNC Shaft Fabrication",
    description: "Precision stainless steel shaft",
    unit: "pcs",
    unitPrice: 25000,
    quantity: 2,
    lineAmount: 50000,
    sortOrder: 0,
    createdAt: nowTs(),
    updatedAt: nowTs(),
  });

  await assertSucceeds(batch.commit());
});

test("Orphaned invoice without existing customer is rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("invoices").doc("inv_orphan").set({
      userId: ALICE_UID,
      invoiceNumber: "INV-2026-0002",
      customerId: "nonexistent_cust",
      customerName: "Ghost",
      issueDate: "2026-11-15",
      dueDate: "2026-11-30",
      subtotal: 1000,
      discount: 0,
      taxAmount: 0,
      netAmount: 1000,
      totalAmount: 1000,
      advancePayment: 0,
      previousBalance: 0,
      amountPaid: 0,
      remainingDue: 1000,
      paymentStatus: "unpaid",
      createdAt: nowTs(),
      updatedAt: nowTs(),
    })
  );
});

test("Receipts, ledger entries, and activity logs are immutable after creation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const userDoc = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(
    userDoc.collection("activity_logs").doc("log_1").set({
      userId: ALICE_UID,
      actorEmail: "asif@masengineering.pk",
      actorRole: "Owner",
      action: "CREATE_INVOICE",
      entityType: "invoice",
      entityId: "inv_1",
      summary: "Created INV-2026-0001",
      timestampStr: "2026-11-15 08:30 PKT",
      createdAt: nowTs(),
    })
  );

  await assertFails(
    userDoc.collection("activity_logs").doc("log_1").update({
      summary: "Tampered",
    })
  );
  await assertFails(userDoc.collection("activity_logs").doc("log_1").delete());
});

test("Invalid document ID poisoning is rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("categories").doc("bad id with spaces!").set({
      userId: ALICE_UID,
      name: "Machining",
      createdAt: nowTs(),
      updatedAt: nowTs(),
    })
  );
});

test("Owner can save customizable company title styling and update invoice advanceEntries", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const userDoc = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(
    userDoc.collection("company_settings").doc("default").set({
      userId: ALICE_UID,
      companyName: "MAS Engineering",
      officeAddress: "Lahore, Pakistan",
      email: "info@masengineering.pk",
      phone: "0300-0000000",
      ntn: "1234567-8",
      bankName: "HBL",
      branchName: "Main",
      accountTitle: "MAS Engineering",
      accountNumber: "00112233",
      iban: "PK00HABB00112233",
      paymentInstructions: "Pay via bank",
      authorizedPerson: "Director",
      termsAndConditions: "Due in 15 days",
      agreementStatement: "Agreed",
      logoBase64: "",
      signatureBase64: "",
      titleFontFamily: "Serif",
      titleFontSize: 24,
      titleFontWeight: "Bold",
      titleColorHex: "#1D4ED8",
      titleBannerBase64: "",
      invoiceLayoutStyle: "BOLD_EXECUTIVE",
      invoicePrimaryColorHex: "#064E3B",
      invoiceSecondaryColorHex: "#374151",
      invoiceAccentColorHex: "#059669",
      invoiceBgTintHex: "#F7FCFA",
      watermarkEnabled: true,
      lastBackupAt: "",
      createdAt: nowTs(),
      updatedAt: nowTs(),
    })
  );

  await assertSucceeds(
    userDoc.collection("company_settings").doc("default").update({
      invoiceLayoutStyle: "BORDERED_FRAME_ELEGANT",
      invoiceBgTintHex: "#FFFFFF",
      watermarkEnabled: false,
      updatedAt: nowTs(),
    })
  );

  await assertSucceeds(
    userDoc.collection("customers").doc("cust_adv").set({
      userId: ALICE_UID,
      customerCode: "CUST-0009",
      customerName: "Lahore Steel Works",
      mobileNumber: "03001234567",
      previousBalance: 0,
      totalInvoices: 0,
      totalPayments: 0,
      createdAt: nowTs(),
      updatedAt: nowTs(),
    })
  );

  await assertSucceeds(
    userDoc.collection("invoices").doc("inv_adv").set({
      userId: ALICE_UID,
      invoiceNumber: "INV-2026-0099",
      customerId: "cust_adv",
      customerName: "Lahore Steel Works",
      issueDate: "2026-11-15",
      dueDate: "2026-11-30",
      subtotal: 40000,
      discount: 0,
      taxAmount: 0,
      netAmount: 40000,
      totalAmount: 40000,
      advancePayment: 10000,
      advanceEntries: [
        { amount: 10000, date: "2026-11-15", method: "Cash", note: "Booking" },
      ],
      previousBalance: 0,
      amountPaid: 10000,
      remainingDue: 30000,
      paymentStatus: "partial",
      createdAt: nowTs(),
      updatedAt: nowTs(),
    })
  );

  await assertSucceeds(
    userDoc.collection("invoices").doc("inv_adv").update({
      advancePayment: 22000,
      advanceEntries: [
        { amount: 10000, date: "2026-11-15", method: "Cash", note: "Booking" },
        { amount: 12000, date: "2026-11-16", method: "Bank Transfer", note: "2nd advance" },
      ],
      amountPaid: 22000,
      remainingDue: 18000,
      paymentStatus: "partial",
      updatedAt: nowTs(),
    })
  );
});

test("Owner can configure UPI QR and Auto Daily Cloud Backups and manage immutable cloud_backups snapshots", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDoc = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(
    aliceDoc.collection("company_settings").doc("default").set({
      userId: ALICE_UID,
      companyName: "MAS Engineering",
      upiId: "maseng@okaxis",
      paymentQrEnabled: true,
      autoDailyBackupEnabled: true,
      backupFrequency: "Daily (Auto Sync)",
      backupRetentionDays: 30,
      lastAutoBackupDate: "2026-11-15",
      createdAt: nowTs(),
      updatedAt: nowTs(),
    })
  );

  await assertSucceeds(
    aliceDoc.collection("cloud_backups").doc("auto_2026-11-15").set({
      userId: ALICE_UID,
      backupDate: "2026-11-15",
      backupTimeLabel: "2026-11-15 10:00 PKT",
      backupType: "auto_daily",
      recordCount: 5,
      invoiceCount: 2,
      quotationCount: 1,
      customerCount: 2,
      payloadJson: "{\"version\":1}",
      createdAt: nowTs(),
    })
  );

  await assertSucceeds(aliceDoc.collection("cloud_backups").get());
  await assertFails(
    aliceDoc.collection("cloud_backups").doc("auto_2026-11-15").update({
      recordCount: 999,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("cloud_backups").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("cloud_backups").get());
  await assertSucceeds(aliceDoc.collection("cloud_backups").doc("auto_2026-11-15").delete());
});

test("Owner can configure reminder settings, recurring clients, invoice signatures, and payment_reminders", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDoc = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(
    aliceDoc.collection("company_settings").doc("default").set({
      userId: ALICE_UID,
      companyName: "MAS Engineering",
      remindersEnabled: true,
      reminderDaysBefore: 5,
      reminderDaysAfter: 7,
      reminderEmailEnabled: true,
      reminderWhatsappEnabled: true,
      reminderEmailTemplate: "Hello {customer}, invoice {invoice} is {status}.",
      reminderWhatsappTemplate: "Reminder {invoice}: {amount}",
      createdAt: nowTs(),
      updatedAt: nowTs(),
    })
  );

  await assertSucceeds(
    aliceDoc.collection("customers").doc("cust_rec").set({
      userId: ALICE_UID,
      customerCode: "CUST-0100",
      customerName: "Indus Heavy Works",
      mobileNumber: "03005556677",
      ntn: "9876543-2",
      address: "SITE Karachi",
      recurring: true,
      previousBalance: 0,
      totalInvoices: 0,
      totalPayments: 0,
      createdAt: nowTs(),
      updatedAt: nowTs(),
    })
  );

  await assertSucceeds(
    aliceDoc.collection("invoices").doc("inv_sig").set({
      userId: ALICE_UID,
      invoiceNumber: "INV-2026-0150",
      customerId: "cust_rec",
      customerName: "Indus Heavy Works",
      issueDate: "2026-11-15",
      dueDate: "2026-11-18",
      subtotal: 12000,
      discount: 0,
      taxAmount: 0,
      netAmount: 12000,
      totalAmount: 12000,
      advancePayment: 0,
      previousBalance: 0,
      amountPaid: 0,
      remainingDue: 12000,
      paymentStatus: "unpaid",
      signatureBase64: "iVBORw0KGgoAAAANSUhEUg==",
      signedBy: "Engr. Tariq",
      signedAt: "2026-11-15 10:30 PKT",
      createdAt: nowTs(),
      updatedAt: nowTs(),
    })
  );

  await assertSucceeds(
    aliceDoc.collection("invoices").doc("inv_sig").update({
      signatureBase64: "AAAA",
      signedBy: "Director MAS",
      signedAt: "2026-11-15 11:00 PKT",
      updatedAt: nowTs(),
    })
  );

  await assertSucceeds(
    aliceDoc.collection("payment_reminders").doc("rem_1").set({
      userId: ALICE_UID,
      invoiceId: "inv_sig",
      invoiceNumber: "INV-2026-0150",
      customerId: "cust_rec",
      customerName: "Indus Heavy Works",
      channel: "whatsapp",
      triggerStage: "before_due",
      daysOffset: 3,
      recipient: "+923005556677",
      messagePreview: "Reminder for INV-2026-0150",
      status: "sent",
      reminderDate: "2026-11-15",
      createdAt: nowTs(),
    })
  );

  await assertSucceeds(aliceDoc.collection("payment_reminders").get());
  await assertFails(
    aliceDoc.collection("payment_reminders").doc("rem_1").update({
      status: "dismissed",
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("payment_reminders").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("payment_reminders").get());
  await assertSucceeds(aliceDoc.collection("payment_reminders").doc("rem_1").delete());
});

test("Owner can attach and update payment screenshot and TID on invoices while others cannot", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceDoc = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(
    aliceDoc.collection("customers").doc("cust_proof").set({
      userId: ALICE_UID,
      customerCode: "CUST-0200",
      customerName: "Crescent Fabrication",
      mobileNumber: "03019998877",
      previousBalance: 0,
      totalInvoices: 0,
      totalPayments: 0,
      createdAt: nowTs(),
      updatedAt: nowTs(),
    })
  );

  await assertSucceeds(
    aliceDoc.collection("invoices").doc("inv_proof").set({
      userId: ALICE_UID,
      invoiceNumber: "INV-2026-0201",
      customerId: "cust_proof",
      customerName: "Crescent Fabrication",
      issueDate: "2026-12-20",
      dueDate: "2027-01-05",
      subtotal: 25000,
      discount: 0,
      taxAmount: 0,
      netAmount: 25000,
      totalAmount: 25000,
      advancePayment: 0,
      previousBalance: 0,
      amountPaid: 25000,
      remainingDue: 0,
      paymentStatus: "paid",
      paymentProofBase64: "/9j/4AAQSkZJRgABAQ==",
      transactionId: "EP-5566778899",
      paymentProofProvider: "Easypaisa",
      createdAt: nowTs(),
      updatedAt: nowTs(),
    })
  );

  await assertSucceeds(
    aliceDoc.collection("invoices").doc("inv_proof").update({
      paymentProofBase64: "/9j/4AAQSkZJRgABAg==",
      transactionId: "JC-1122334455",
      paymentProofProvider: "JazzCash",
      updatedAt: nowTs(),
    })
  );

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("invoices").doc("inv_proof").update({
      transactionId: "HIJACKED",
      updatedAt: nowTs(),
    })
  );
});

test("Owner can save default company stamp and attach/update stampBase64 on invoices while others cannot", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceDoc = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(
    aliceDoc.collection("company_settings").doc("default").set({
      userId: ALICE_UID,
      companyName: "MAS Engineering",
      stampBase64: "iVBORw0KGgoAAAANSUhEUg==",
      autoAttachStamp: true,
      createdAt: nowTs(),
      updatedAt: nowTs(),
    })
  );

  await assertSucceeds(
    aliceDoc.collection("company_settings").doc("default").update({
      stampBase64: "iVBORw0KGgoAAAANSUhEUgAAAAE=",
      autoAttachStamp: false,
      updatedAt: nowTs(),
    })
  );

  await assertSucceeds(
    aliceDoc.collection("customers").doc("cust_stamp").set({
      userId: ALICE_UID,
      customerCode: "CUST-0300",
      customerName: "Indus Stamp Test",
      mobileNumber: "03029998877",
      previousBalance: 0,
      totalInvoices: 0,
      totalPayments: 0,
      createdAt: nowTs(),
      updatedAt: nowTs(),
    })
  );

  await assertSucceeds(
    aliceDoc.collection("invoices").doc("inv_stamp").set({
      userId: ALICE_UID,
      invoiceNumber: "INV-2026-0301",
      customerId: "cust_stamp",
      customerName: "Indus Stamp Test",
      issueDate: "2026-12-20",
      dueDate: "2027-01-05",
      subtotal: 18000,
      discount: 0,
      taxAmount: 0,
      netAmount: 18000,
      totalAmount: 18000,
      advancePayment: 0,
      previousBalance: 0,
      amountPaid: 0,
      remainingDue: 18000,
      paymentStatus: "unpaid",
      stampBase64: "iVBORw0KGgoAAAANSUhEUg==",
      createdAt: nowTs(),
      updatedAt: nowTs(),
    })
  );

  await assertSucceeds(
    aliceDoc.collection("invoices").doc("inv_stamp").update({
      stampBase64: "iVBORw0KGgoAAAANSUhEUgAAAAE=",
      updatedAt: nowTs(),
    })
  );

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("invoices").doc("inv_stamp").update({
      stampBase64: "HIJACKED_STAMP",
      updatedAt: nowTs(),
    })
  );
});

test("Owner can save and update custom payment QR codes (Easypaisa, JazzCash, banks) and defaultQrId", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const aliceDoc = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(
    aliceDoc.collection("company_settings").doc("default").set({
      userId: ALICE_UID,
      companyName: "MAS Engineering",
      paymentQrEnabled: true,
      customQrCodes: [
        {
          id: "qr_ep",
          providerName: "Easypaisa",
          accountTitle: "MAS Engineering",
          accountNumber: "0300-1122334",
          qrImageBase64: "iVBORw0KGgoAAAANSUhEUg==",
          isActive: true,
        },
        {
          id: "qr_jc",
          providerName: "JazzCash",
          accountTitle: "MAS Engineering",
          accountNumber: "0301-5566778",
          qrImageBase64: "iVBORw0KGgoAAAANSUhEUg==",
          isActive: true,
        },
      ],
      defaultQrId: "qr_ep",
      createdAt: nowTs(),
      updatedAt: nowTs(),
    })
  );

  await assertSucceeds(
    aliceDoc.collection("company_settings").doc("default").update({
      defaultQrId: "qr_jc",
      updatedAt: nowTs(),
    })
  );

  const tooMany = Array.from({ length: 11 }, (_, i) => ({
    id: `qr_${i}`,
    providerName: `Bank ${i}`,
    accountTitle: "",
    accountNumber: "",
    qrImageBase64: "AAAA",
    isActive: true,
  }));
  await assertFails(
    aliceDoc.collection("company_settings").doc("default").update({
      customQrCodes: tooMany,
      updatedAt: nowTs(),
    })
  );
});
