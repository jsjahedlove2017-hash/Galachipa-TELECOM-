const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "owner_galachipa";
const OTHER_UID = "intruder_999";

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

test("Unauthenticated users cannot read or write shop data", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(OWNER_UID).collection("products").get());
  await assertFails(db.collection("users").doc(OWNER_UID).collection("settings").doc("shop").get());
});

test("Owner can create, read, update product and cannot inject ghost fields or bad types", async () => {
  const db = testEnv.authenticatedContext(OWNER_UID).firestore();
  const now = new Date(Date.now() - 2000);
  const ref = db.collection("users").doc(OWNER_UID).collection("products").doc("prod_1");

  await assertSucceeds(
    ref.set({
      name: "Advance Charger",
      categoryId: "cat_mobile",
      categoryName: "মোবাইল এক্সেসরিজ",
      subcategory: "চার্জার ও অ্যাডাপ্টার",
      unit: "পিস",
      purchasePrice: 64.5,
      sellingPrice: 75,
      stock: 1000,
      lowStockThreshold: 20,
      priceEditable: false,
      imageKey: "mobile",
      featured: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    db.collection("users").doc(OWNER_UID).collection("products").get()
  );

  await assertSucceeds(
    ref.update({
      stock: 998,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field
  await assertFails(
    ref.update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    ref.update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Reject invalid unit
  await assertFails(
    ref.update({
      unit: "কেজি",
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Reject future timestamp
  await assertFails(
    db.collection("users").doc(OWNER_UID).collection("products").doc("prod_future").set({
      name: "Future Item",
      categoryId: "cat_mobile",
      categoryName: "মোবাইল এক্সেসরিজ",
      subcategory: "চার্জার ও অ্যাডাপ্টার",
      unit: "পিস",
      purchasePrice: 10,
      sellingPrice: 20,
      stock: 1000,
      lowStockThreshold: 20,
      priceEditable: false,
      imageKey: "mobile",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject @DocumentId field inside body
  await assertFails(
    db.collection("users").doc(OWNER_UID).collection("products").doc("prod_id_bad").set({
      id: "prod_id_bad",
      name: "Bad Id",
      categoryId: "cat_mobile",
      categoryName: "মোবাইল এক্সেসরিজ",
      subcategory: "চার্জার ও অ্যাডাপ্টার",
      unit: "পিস",
      purchasePrice: 10,
      sellingPrice: 20,
      stock: 1000,
      lowStockThreshold: 20,
      priceEditable: false,
      imageKey: "mobile",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Another signed-in user cannot read or modify owner data", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    ownerDb.collection("users").doc(OWNER_UID).collection("settings").doc("shop").set({
      shopName: "গলাচিপা টেলিকম অ্যান্ড মার্ট",
      phone: "01791699610",
      address: "গলাচিপা কলেজপাড়া",
      pinHash: "a".repeat(64),
      pinSalt: "1234567890abcdef",
      defaultPrintSize: "58mm",
      catalogSeeded: true,
      memoCounter: 1,
      lowStockThreshold: 20,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    otherDb.collection("users").doc(OWNER_UID).collection("settings").doc("shop").get()
  );
  await assertFails(
    otherDb.collection("users").doc(OWNER_UID).collection("products").get()
  );
  await assertFails(
    otherDb.collection("users").doc(OWNER_UID).collection("customers").doc("c1").set({
      name: "Spoof",
      phone: "01700000000",
      address: "Hack",
      totalPurchased: 0,
      totalDue: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Owner can create valid memo, customer, cashbox tx, due payment, expense, staff, supplier", async () => {
  const db = testEnv.authenticatedContext(OWNER_UID).firestore();
  const now = new Date(Date.now() - 2000);
  const root = db.collection("users").doc(OWNER_UID);

  await assertSucceeds(
    root.collection("customers").doc("cust_1").set({
      name: "রহিম মিয়া",
      phone: "01711112222",
      address: "গলাচিপা সদর",
      totalPurchased: 500,
      totalDue: 200,
      lastDueDate: "2026-12-30",
      lastMemoDate: "2026-12-29",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    root.collection("memos").doc("memo_1").set({
      memoNumber: "GM-0001",
      dateStr: "2026-12-29",
      customerId: "cust_1",
      customerName: "রহিম মিয়া",
      customerPhone: "01711112222",
      customerAddress: "গলাচিপা সদর",
      items: [{ productId: "prod_1", name: "Advance Charger", unit: "পিস", qty: 2, price: 75, lineTotal: 150 }],
      subtotal: 150,
      discount: 0,
      totalAmount: 150,
      paidAmount: 100,
      dueAmount: 50,
      paymentChannel: "bkash",
      dueDateStr: "2026-12-30",
      delivered: true,
      staffName: "Admin",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    root.collection("cash_transactions").doc("tx_1").set({
      channel: "bkash",
      txType: "in",
      amount: 100,
      referenceId: "GM-0001",
      note: "মেমো পেমেন্ট",
      dateStr: "2026-12-29",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    root.collection("due_payments").doc("dp_1").set({
      customerId: "cust_1",
      customerName: "রহিম মিয়া",
      customerPhone: "01711112222",
      memoNumber: "GM-0001",
      amount: 50,
      previousDue: 50,
      remainingDue: 0,
      paymentChannel: "cash",
      dateStr: "2026-12-29",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    root.collection("expenses").doc("exp_1").set({
      title: "দোকান চা-নাস্তা",
      category: "আপ্যায়ন",
      amount: 120,
      paymentChannel: "cash",
      dateStr: "2026-12-29",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    root.collection("staff").doc("st_1").set({
      name: "কামাল",
      role: "সেলসম্যান",
      phone: "01733334444",
      monthlySalary: 8000,
      paidSalary: 4000,
      memoCount: 1,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    root.collection("suppliers").doc("sup_1").set({
      name: "করিম ট্রেডার্স",
      company: "ঢাকা হোলসেল",
      phone: "01755556666",
      totalPurchased: 25000,
      totalPaid: 20000,
      dueAmount: 5000,
      lastPurchaseDate: "2026-12-28",
      createdAt: now,
      updatedAt: now,
    })
  );
});
