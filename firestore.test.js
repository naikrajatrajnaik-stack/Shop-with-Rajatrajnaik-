const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const CUSTOMER_UID = "cust_alice_01";
const OTHER_UID = "cust_bob_02";
const ADMIN_UID = "owner_rajathraj_01";
const ADMIN_EMAIL = "naikrajatrajnaik@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function adminContext(uid = ADMIN_UID, emailVerified = true) {
  return testEnv.authenticatedContext(uid, {
    email: ADMIN_EMAIL,
    email_verified: emailVerified,
  });
}

function customerContext(uid = CUSTOMER_UID) {
  return testEnv.authenticatedContext(uid, {
    email: `${uid}@example.com`,
    email_verified: true,
  });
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

test("Unauthenticated users are denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("products").where("available", "==", true).get());
  await assertFails(unauthDb.collection("categories").where("active", "==", true).get());
  await assertFails(unauthDb.collection("store_settings").doc("config").get());
  await assertFails(unauthDb.collection("orders").where("userId", "==", CUSTOMER_UID).get());
  await assertFails(unauthDb.collection("users").doc(CUSTOMER_UID).get());
});

test("Admin can manage store_settings, categories, and products; customers cannot write them", async () => {
  const adminDb = adminContext().firestore();
  const aliceDb = customerContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    adminDb.collection("store_settings").doc("config").set({
      shopName: "Shop with Rajathraj Naik",
      contactEmail: ADMIN_EMAIL,
      deliveryChargeInr: 49,
      freeDeliveryThresholdInr: 999,
      estimatedDeliveryWindow: "5-7 working days",
      upiVpa: "rajathraj@upi",
      upiMerchantName: "Shop with Rajathraj Naik",
      updatedAt: now,
    })
  );

  await assertSucceeds(aliceDb.collection("store_settings").doc("config").get());
  await assertFails(
    aliceDb.collection("store_settings").doc("config").update({
      upiVpa: "attacker@upi",
      updatedAt: now,
    })
  );

  await assertSucceeds(
    adminDb.collection("categories").doc("cat_1").set({
      name: "Handcrafted Decor",
      description: "Artisan pieces",
      active: true,
      displayOrder: 1,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    adminDb.collection("products").doc("prod_1").set({
      name: "Brass Diya Set",
      description: "Pure handcrafted brass",
      categoryId: "cat_1",
      categoryName: "Handcrafted Decor",
      priceInr: 1299,
      discountPriceInr: 999,
      offerBadge: "23% OFF",
      stockQuantity: 15,
      available: true,
      featured: true,
      trending: true,
      newArrival: true,
      bestSeller: false,
      imageUrls: [],
      salesCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Customer can query available products and active categories, but unfiltered query fails
  await assertSucceeds(aliceDb.collection("products").where("available", "==", true).get());
  await assertFails(aliceDb.collection("products").get());
  await assertSucceeds(aliceDb.collection("categories").where("active", "==", true).get());
  await assertFails(aliceDb.collection("categories").get());

  // Customer cannot create or modify products
  await assertFails(
    aliceDb.collection("products").doc("prod_hack").set({
      name: "Fake",
      categoryId: "cat_1",
      priceInr: 1,
      stockQuantity: 1,
      available: true,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Email spoofing test: unverified admin email is rejected", async () => {
  const spoofedAdminDb = adminContext("spoof_uid", false).firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(
    spoofedAdminDb.collection("store_settings").doc("config").set({
      shopName: "Hijacked",
      contactEmail: ADMIN_EMAIL,
      deliveryChargeInr: 0,
      estimatedDeliveryWindow: "1 day",
      updatedAt: now,
    })
  );
});

test("Customer profile, cart, wishlist, and addresses are strictly isolated per user", async () => {
  const aliceDb = customerContext(CUSTOMER_UID).firestore();
  const bobDb = customerContext(OTHER_UID).firestore();
  const adminDb = adminContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(CUSTOMER_UID).set({
      userId: CUSTOMER_UID,
      name: "Alice Sharma",
      email: "alice@example.com",
      mobileNumber: "9876543210",
      deliveryAddress: "12 MG Road",
      city: "Bengaluru",
      state: "Karnataka",
      pinCode: "560001",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot read, list, or update Alice's profile
  await assertFails(bobDb.collection("users").doc(CUSTOMER_UID).get());
  await assertFails(bobDb.collection("users").get());
  await assertFails(
    bobDb.collection("users").doc(CUSTOMER_UID).update({
      name: "Hacked",
      updatedAt: now,
    })
  );

  // Admin can list and inspect customer profiles
  await assertSucceeds(adminDb.collection("users").get());

  // Cart & wishlist & address isolation
  await assertSucceeds(
    aliceDb.collection("users").doc(CUSTOMER_UID).collection("cart").doc("prod_1").set({
      userId: CUSTOMER_UID,
      productId: "prod_1",
      productName: "Brass Diya Set",
      unitPriceInr: 999,
      mrpInr: 1299,
      quantity: 2,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(CUSTOMER_UID).collection("cart").get()
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(CUSTOMER_UID).collection("addresses").doc("addr_1").set({
      userId: CUSTOMER_UID,
      label: "Home",
      fullName: "Alice Sharma",
      mobileNumber: "9876543210",
      addressLine: "12 MG Road, Indiranagar",
      city: "Bengaluru",
      state: "Karnataka",
      pinCode: "560038",
      defaultAddress: true,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Orders and UPI payment verification prevent client payment spoofing", async () => {
  const aliceDb = customerContext(CUSTOMER_UID).firestore();
  const bobDb = customerContext(OTHER_UID).firestore();
  const adminDb = adminContext().firestore();
  const now = new Date(Date.now() - 1000);

  // Customer cannot create an order already marked CONFIRMED/PAID
  await assertFails(
    aliceDb.collection("orders").doc("ord_forged").set({
      userId: CUSTOMER_UID,
      customerName: "Alice Sharma",
      mobileNumber: "9876543210",
      deliveryAddress: "12 MG Road, Bengaluru",
      pinCode: "560001",
      items: [{ productId: "prod_1", productName: "Brass Diya", quantity: 1, unitPriceInr: 999, lineTotalInr: 999 }],
      subtotalInr: 999,
      deliveryChargeInr: 0,
      totalAmountInr: 999,
      currency: "INR",
      paymentMethod: "UPI_ONLY",
      paymentStatus: "CONFIRMED",
      orderStatus: "PAYMENT_CONFIRMED",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid order creation with PENDING_VERIFICATION and ORDER_PLACED succeeds
  await assertSucceeds(
    aliceDb.collection("orders").doc("ord_1").set({
      userId: CUSTOMER_UID,
      customerName: "Alice Sharma",
      customerEmail: "alice@example.com",
      mobileNumber: "9876543210",
      deliveryAddress: "12 MG Road, Bengaluru",
      city: "Bengaluru",
      state: "Karnataka",
      pinCode: "560001",
      items: [{ productId: "prod_1", productName: "Brass Diya", quantity: 1, unitPriceInr: 999, lineTotalInr: 999 }],
      subtotalInr: 999,
      deliveryChargeInr: 0,
      totalAmountInr: 999,
      currency: "INR",
      paymentMethod: "UPI_ONLY",
      paymentStatus: "PENDING_VERIFICATION",
      orderStatus: "ORDER_PLACED",
      estimatedDeliveryWindow: "5-7 working days",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Payment transaction must also start as PENDING_VERIFICATION
  await assertFails(
    aliceDb.collection("payments").doc("pay_forged").set({
      orderId: "ord_1",
      userId: CUSTOMER_UID,
      amountInr: 999,
      upiVpa: "rajathraj@upi",
      status: "CONFIRMED",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("payments").doc("pay_1").set({
      orderId: "ord_1",
      userId: CUSTOMER_UID,
      customerName: "Alice Sharma",
      amountInr: 999,
      upiVpa: "rajathraj@upi",
      gatewayProvider: "Razorpay UPI",
      status: "PENDING_VERIFICATION",
      verificationSource: "UPI_INTENT_PENDING_WEBHOOK",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Customer cannot self-confirm payment
  await assertFails(
    aliceDb.collection("orders").doc("ord_1").update({
      paymentStatus: "CONFIRMED",
      orderStatus: "PAYMENT_CONFIRMED",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Scoped customer query succeeds; unfiltered query fails for non-admin; cross-user read fails
  await assertSucceeds(aliceDb.collection("orders").where("userId", "==", CUSTOMER_UID).get());
  await assertFails(aliceDb.collection("orders").get());
  await assertFails(bobDb.collection("orders").doc("ord_1").get());

  // Admin can verify payment, update order status, and add tracking
  await assertSucceeds(
    adminDb.collection("orders").doc("ord_1").update({
      paymentStatus: "CONFIRMED",
      orderStatus: "SHIPPED",
      trackingCarrier: "Delhivery",
      trackingId: "DLV123456789",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    adminDb.collection("payments").doc("pay_1").update({
      status: "CONFIRMED",
      gatewayReferenceId: "UTR1234567890",
      verificationSource: "ADMIN_GATEWAY_VERIFIED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Contact messages can be created by customer and managed only by admin", async () => {
  const aliceDb = customerContext(CUSTOMER_UID).firestore();
  const bobDb = customerContext(OTHER_UID).firestore();
  const adminDb = adminContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("contact_messages").doc("msg_1").set({
      userId: CUSTOMER_UID,
      customerName: "Alice Sharma",
      email: "alice@example.com",
      mobileNumber: "9876543210",
      message: "Please share delivery timeline for Mumbai.",
      status: "NEW",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(bobDb.collection("contact_messages").doc("msg_1").get());
  await assertSucceeds(adminDb.collection("contact_messages").get());
  await assertSucceeds(
    adminDb.collection("contact_messages").doc("msg_1").update({
      status: "REPLIED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
