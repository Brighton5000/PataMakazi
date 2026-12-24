const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_primary_uid";
const ADMIN_EMAIL = "shamteally03@gmail.com";
const SECOND_ADMIN_UID = "admin_second_uid";
const OWNER_UID = "owner_123";
const AGENT_UID = "agent_789";
const CUSTOMER_UID = "customer_456";
const SUSPENDED_OWNER_UID = "suspended_owner_999";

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

const past = (ms = 2000) => new Date(Date.now() - ms);

function makeProfile(uid, role, email, overrides = {}) {
  const now = past(5000);
  return {
    userId: uid,
    fullName: "Test User",
    phone: "+255712345678",
    email,
    region: "Dar es Salaam",
    district: "Kinondoni",
    role,
    verificationStatus: role === "ADMIN" ? "VERIFIED" : "UNVERIFIED",
    accountStatus: "ACTIVE",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function makeProperty(ownerId, ownerRole, overrides = {}) {
  const now = past(5000);
  return {
    ownerId,
    ownerName: "Test Publisher",
    ownerPhone: "+255712345678",
    ownerRole,
    title: "Nyumba ya kisasa Masaki",
    description: "Nyumba yenye vyumba vinne vya kulala, bustani na maegesho salama.",
    category: "HOUSE_RENT",
    listingType: "RENT",
    priceTsh: 1800000,
    region: "Dar es Salaam",
    district: "Kinondoni",
    specificLocation: "Masaki karibu na Slipway",
    bedrooms: 4,
    bathrooms: 3,
    photoUrls: ["res:house"],
    availability: "AVAILABLE",
    status: "PENDING",
    featured: false,
    viewsCount: 0,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

async function seedUserProfiles() {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ADMIN_UID).set(makeProfile(ADMIN_UID, "ADMIN", ADMIN_EMAIL));
    await db.collection("admins").doc(ADMIN_UID).set({
      uid: ADMIN_UID,
      email: ADMIN_EMAIL,
      createdAt: past(5000),
    });
    await db.collection("users").doc(SECOND_ADMIN_UID).set(makeProfile(SECOND_ADMIN_UID, "ADMIN", "secondadmin@example.com"));
    await db.collection("admins").doc(SECOND_ADMIN_UID).set({
      uid: SECOND_ADMIN_UID,
      email: "secondadmin@example.com",
      createdAt: past(5000),
    });
    await db.collection("users").doc(CUSTOMER_UID).set(makeProfile(CUSTOMER_UID, "CUSTOMER", "customer@example.com"));
    await db.collection("users").doc(OWNER_UID).set(makeProfile(OWNER_UID, "OWNER", "owner@example.com"));
    await db.collection("users").doc(AGENT_UID).set(makeProfile(AGENT_UID, "AGENT", "agent@example.com"));
    await db.collection("users").doc(SUSPENDED_OWNER_UID).set(
      makeProfile(SUSPENDED_OWNER_UID, "OWNER", "suspended@example.com", { accountStatus: "SUSPENDED" })
    );
  });
}

test("Unauthenticated users cannot read or write any protected collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("properties").where("status", "==", "APPROVED").get());
  await assertFails(db.collection("payments").where("userId", "==", OWNER_UID).get());
  await assertFails(db.collection("users").doc(OWNER_UID).get());
  await assertFails(db.collection("admins").doc(ADMIN_UID).get());
});

test("New users must default to CUSTOMER and cannot self-assign OWNER, AGENT, or ADMIN", async () => {
  const newUid = "brand_new_user_1";
  const db = testEnv.authenticatedContext(newUid, { email: "new@example.com", email_verified: true }).firestore();

  await assertFails(db.collection("users").doc(newUid).set(makeProfile(newUid, "ADMIN", "new@example.com")));
  await assertFails(db.collection("users").doc(newUid).set(makeProfile(newUid, "OWNER", "new@example.com")));
  await assertFails(db.collection("users").doc(newUid).set(makeProfile(newUid, "AGENT", "new@example.com")));
  await assertFails(
    db.collection("users").doc(newUid).set(makeProfile(newUid, "CUSTOMER", "new@example.com", { requestedRole: "OWNER" }))
  );
  await assertSucceeds(db.collection("users").doc(newUid).set(makeProfile(newUid, "CUSTOMER", "new@example.com")));
});

test("Users cannot change their own role, but can submit a role upgrade request", async () => {
  await seedUserProfiles();
  const customerDb = testEnv.authenticatedContext(CUSTOMER_UID, { email: "customer@example.com", email_verified: true }).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: "owner@example.com", email_verified: true }).firestore();

  // Direct self-role upgrades are strictly denied
  await assertFails(customerDb.collection("users").doc(CUSTOMER_UID).update({ role: "OWNER", updatedAt: past(1000) }));
  await assertFails(customerDb.collection("users").doc(CUSTOMER_UID).update({ role: "AGENT", updatedAt: past(1000) }));
  await assertFails(customerDb.collection("users").doc(CUSTOMER_UID).update({ role: "ADMIN", updatedAt: past(1000) }));
  await assertFails(ownerDb.collection("users").doc(OWNER_UID).update({ role: "AGENT", updatedAt: past(1000) }));
  await assertFails(ownerDb.collection("users").doc(OWNER_UID).update({ verificationStatus: "VERIFIED", updatedAt: past(1000) }));

  // Role upgrade request is allowed without modifying actual role
  await assertSucceeds(
    customerDb.collection("users").doc(CUSTOMER_UID).update({ requestedRole: "OWNER", updatedAt: past(1000) })
  );
  await assertFails(
    customerDb.collection("users").doc(CUSTOMER_UID).update({ requestedRole: "AGENT", role: "AGENT", updatedAt: past(500) })
  );
});

test("Bootstrap admin access is preserved and cannot be downgraded, suspended, or deleted", async () => {
  await seedUserProfiles();
  const primaryAdminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  const secondAdminDb = testEnv
    .authenticatedContext(SECOND_ADMIN_UID, { email: "secondadmin@example.com", email_verified: true })
    .firestore();

  // Primary admin has full access
  await assertSucceeds(primaryAdminDb.collection("users").get());
  await assertSucceeds(primaryAdminDb.collection("payments").get());

  // Even another authorized admin cannot downgrade, suspend, rename, or delete bootstrap admin
  await assertFails(secondAdminDb.collection("users").doc(ADMIN_UID).update({ role: "CUSTOMER", updatedAt: past(1000) }));
  await assertFails(secondAdminDb.collection("users").doc(ADMIN_UID).update({ accountStatus: "SUSPENDED", updatedAt: past(1000) }));
  await assertFails(secondAdminDb.collection("users").doc(ADMIN_UID).update({ email: "other@example.com", updatedAt: past(1000) }));
  await assertFails(secondAdminDb.collection("users").doc(ADMIN_UID).delete());
  await assertFails(secondAdminDb.collection("admins").doc(ADMIN_UID).delete());

  // Admin can promote/update a regular customer
  await assertSucceeds(
    primaryAdminDb.collection("users").doc(CUSTOMER_UID).update({
      role: "OWNER",
      requestedRole: "NONE",
      updatedAt: past(1000),
    })
  );
});

test("Unverified admin email spoof attack is rejected", async () => {
  const spoofDb = testEnv
    .authenticatedContext("spoof_uid", { email: ADMIN_EMAIL, email_verified: false })
    .firestore();
  await assertFails(spoofDb.collection("users").get());
  await assertFails(spoofDb.collection("admins").get());
  await assertFails(
    spoofDb.collection("payment_providers").doc("mpesa").set({
      code: "MPESA",
      displayName: "M-Pesa",
      paymentNumber: "000000",
      recipientName: "Spoof",
      instructionsSw: "Fake",
      enabled: true,
      updatedAt: past(1000),
    })
  );
});

test("CUSTOMER, OWNER, AGENT, and suspended accounts have strictly separated property permissions", async () => {
  await seedUserProfiles();
  const customerDb = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const agentDb = testEnv.authenticatedContext(AGENT_UID).firestore();
  const suspendedDb = testEnv.authenticatedContext(SUSPENDED_OWNER_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();

  // CUSTOMER cannot create properties
  await assertFails(customerDb.collection("properties").doc("c_prop").set(makeProperty(CUSTOMER_UID, "OWNER")));
  // Suspended OWNER cannot create properties
  await assertFails(suspendedDb.collection("properties").doc("s_prop").set(makeProperty(SUSPENDED_OWNER_UID, "OWNER")));

  // OWNER can create direct OWNER listing, cannot spoof AGENT or set representedOwnerName or self-approve
  await assertFails(ownerDb.collection("properties").doc("o_bad_role").set(makeProperty(OWNER_UID, "AGENT")));
  await assertFails(
    ownerDb.collection("properties").doc("o_bad_rep").set(makeProperty(OWNER_UID, "OWNER", { representedOwnerName: "Someone Else" }))
  );
  await assertFails(ownerDb.collection("properties").doc("o_bad_status").set(makeProperty(OWNER_UID, "OWNER", { status: "APPROVED" })));
  await assertSucceeds(ownerDb.collection("properties").doc("o_prop").set(makeProperty(OWNER_UID, "OWNER")));

  // AGENT can create AGENT listing with representedOwnerName, cannot spoof OWNER
  await assertFails(agentDb.collection("properties").doc("a_bad_role").set(makeProperty(AGENT_UID, "OWNER")));
  await assertSucceeds(
    agentDb.collection("properties").doc("a_prop").set(makeProperty(AGENT_UID, "AGENT", { representedOwnerName: "Mzee Juma" }))
  );

  // Cross-role isolation: AGENT cannot edit/delete OWNER's listing and vice versa
  await assertFails(agentDb.collection("properties").doc("o_prop").update({ title: "Hijacked", updatedAt: past(500) }));
  await assertFails(ownerDb.collection("properties").doc("a_prop").delete());

  // Customer cannot read pending listing
  await assertFails(customerDb.collection("properties").doc("o_prop").get());
  // Admin approves listing
  await assertSucceeds(adminDb.collection("properties").doc("o_prop").update({ status: "APPROVED", featured: true, updatedAt: past(500) }));
  // Customer reads approved listings
  await assertSucceeds(customerDb.collection("properties").where("status", "==", "APPROVED").get());
  // Unfiltered query denied for customer
  await assertFails(customerDb.collection("properties").get());
});

async function seedPaymentConfig() {
  const now = past(5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("platform_settings").doc("config").set({
      listingFeeTsh: 10000,
      featuredAdFeeTsh: 25000,
      premiumPromoFeeTsh: 50000,
      supportPhone: "+255700000000",
      supportWhatsapp: "+255700000000",
      currency: "TSh",
      updatedAt: now,
    });
    await db.collection("payment_providers").doc("mpesa").set({
      code: "MPESA",
      displayName: "M-Pesa",
      paymentNumber: "554433",
      recipientName: "PataMakazi Ltd",
      instructionsSw: "Lipia kupitia M-Pesa Lipa Namba.",
      enabled: true,
      updatedAt: now,
    });
    await db.collection("payment_providers").doc("tigopesa").set({
      code: "TIGOPESA",
      displayName: "Tigo Pesa",
      paymentNumber: "665544",
      recipientName: "PataMakazi Ltd",
      instructionsSw: "Lipia kupitia Tigo Pesa.",
      enabled: true,
      updatedAt: now,
    });
    await db.collection("payment_providers").doc("halopesa").set({
      code: "HALOPESA",
      displayName: "HaloPesa",
      paymentNumber: "",
      recipientName: "",
      instructionsSw: "",
      enabled: false,
      updatedAt: now,
    });
  });
}

test("Payments enforce configured providers, exact fees, valid reference, immutable audit trail, and manual admin approval", async () => {
  await seedUserProfiles();
  await seedPaymentConfig();
  const customerDb = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const agentDb = testEnv.authenticatedContext(AGENT_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const now = past(5000);

  const basePayment = (userId, purpose, amountTsh = 10000, overrides = {}) => ({
    userId,
    userName: "Test User",
    reference: "PM-261223-AB12CD",
    purpose,
    amountTsh,
    providerCode: "MPESA",
    providerName: "M-Pesa",
    transactionId: "SHK8294710",
    status: "PENDING_VERIFICATION",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  });

  // CUSTOMER cannot submit publisher-only fees, CAN submit RENTAL_PAYMENT with positive amount
  await assertFails(customerDb.collection("payments").doc("p_cust_fee").set(basePayment(CUSTOMER_UID, "LISTING_FEE", 10000)));
  await assertFails(customerDb.collection("payments").doc("p_cust_zero_rent").set(basePayment(CUSTOMER_UID, "RENTAL_PAYMENT", 0)));
  await assertSucceeds(customerDb.collection("payments").doc("p_cust_rent").set(basePayment(CUSTOMER_UID, "RENTAL_PAYMENT", 350000)));

  // Disabled / unconfigured provider (HALOPESA) rejected
  await assertFails(
    ownerDb.collection("payments").doc("p_bad_prov").set(basePayment(OWNER_UID, "LISTING_FEE", 10000, { providerCode: "HALOPESA", providerName: "HaloPesa" }))
  );

  // Fee mismatch against platform_settings rejected
  await assertFails(ownerDb.collection("payments").doc("p_bad_fee").set(basePayment(OWNER_UID, "LISTING_FEE", 500)));
  await assertFails(agentDb.collection("payments").doc("p_bad_feat").set(basePayment(AGENT_UID, "FEATURED_AD", 10000)));

  // Invalid reference format or self-approved status or forged reviewer rejected on create
  await assertFails(ownerDb.collection("payments").doc("p_bad_ref").set(basePayment(OWNER_UID, "LISTING_FEE", 10000, { reference: "BAD-123" })));
  await assertFails(ownerDb.collection("payments").doc("p_owner_auto").set(basePayment(OWNER_UID, "LISTING_FEE", 10000, { status: "APPROVED" })));
  await assertFails(ownerDb.collection("payments").doc("p_forge_rev").set(basePayment(OWNER_UID, "LISTING_FEE", 10000, { reviewedBy: ADMIN_UID })));

  // Valid OWNER & AGENT submissions with evidence succeed; oversized evidence fails
  await assertFails(
    ownerDb.collection("payments").doc("p_big_ev").set(basePayment(OWNER_UID, "LISTING_FEE", 10000, { evidenceImageBase64: "A".repeat(180005) }))
  );
  await assertSucceeds(
    ownerDb.collection("payments").doc("p_owner_fee").set(basePayment(OWNER_UID, "LISTING_FEE", 10000, { evidenceImageBase64: "data_base64_sample" }))
  );
  await assertSucceeds(
    agentDb.collection("payments").doc("p_agent_feat").set(basePayment(AGENT_UID, "FEATURED_AD", 25000, { reference: "PM-261223-EF34GH", providerCode: "TIGOPESA", providerName: "Tigo Pesa" }))
  );

  // Non-admin cannot read another user's payment, list all payments, modify or delete their own payment
  await assertFails(customerDb.collection("payments").doc("p_owner_fee").get());
  await assertFails(ownerDb.collection("payments").get());
  await assertFails(ownerDb.collection("payments").doc("p_owner_fee").update({ status: "APPROVED", updatedAt: past(500) }));
  await assertFails(ownerDb.collection("payments").doc("p_owner_fee").update({ transactionId: "TAMPERED999", updatedAt: past(500) }));
  await assertFails(ownerDb.collection("payments").doc("p_owner_fee").delete());

  // Admin cannot delete payment or mutate immutable transaction fields
  await assertFails(adminDb.collection("payments").doc("p_owner_fee").delete());
  await assertFails(adminDb.collection("payments").doc("p_owner_fee").update({ status: "APPROVED", reviewedBy: ADMIN_UID, amountTsh: 999999, updatedAt: past(500) }));
  await assertFails(adminDb.collection("payments").doc("p_owner_fee").update({ status: "APPROVED", reviewedBy: "someone_else", updatedAt: past(500) }));

  // Admin can manually approve or reject while recording reviewedBy = admin uid
  await assertSucceeds(
    adminDb.collection("payments").doc("p_owner_fee").update({
      status: "APPROVED",
      reviewedBy: ADMIN_UID,
      reviewedByEmail: ADMIN_EMAIL,
      reviewedAt: past(500),
      adminNote: "Confirmed on M-Pesa statement",
      updatedAt: past(500),
    })
  );
  await assertSucceeds(
    adminDb.collection("payments").doc("p_agent_feat").update({
      status: "REJECTED",
      rejectionReason: "Transaction ID not found on statement",
      reviewedBy: ADMIN_UID,
      reviewedByEmail: ADMIN_EMAIL,
      reviewedAt: past(400),
      updatedAt: past(400),
    })
  );

  // Even after rejection, owner cannot edit or delete the rejected payment (must submit a brand new linked payment)
  await assertFails(agentDb.collection("payments").doc("p_agent_feat").update({ status: "PENDING_VERIFICATION", transactionId: "NEW12345", updatedAt: past(200) }));
  await assertSucceeds(
    agentDb.collection("payments").doc("p_agent_retry").set(
      basePayment(AGENT_UID, "FEATURED_AD", 25000, {
        reference: "PM-261223-JK56LM",
        previousPaymentId: "p_agent_feat",
        transactionId: "SHK9991112",
      })
    )
  );
});

test("Non-admins cannot access Admin Dashboard data or actions", async () => {
  await seedUserProfiles();
  const customerDb = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const agentDb = testEnv.authenticatedContext(AGENT_UID).firestore();

  for (const db of [customerDb, ownerDb, agentDb]) {
    await assertFails(db.collection("users").get());
    await assertFails(db.collection("admins").get());
    await assertFails(db.collection("payments").get());
    await assertFails(db.collection("properties").get());
    await assertFails(
      db.collection("payment_providers").doc("mpesa").set({
        code: "MPESA",
        displayName: "M-Pesa",
        paymentNumber: "123456",
        recipientName: "Unauthorized",
        instructionsSw: "No",
        enabled: true,
        updatedAt: past(1000),
      })
    );
    await assertFails(
      db.collection("announcements").doc("ann_1").set({
        title: "Fake Notice",
        message: "Unauthorized announcement",
        active: true,
        createdBy: CUSTOMER_UID,
        createdAt: past(1000),
        updatedAt: past(1000),
      })
    );
  }
});

test("Real-time chat workflow: customer starts chat, owner receives/replies, both share photos, unread counts update, and notifications work", async () => {
  await seedUserProfiles();
  const customerDb = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const convId = "conv_cust_owner_prop1";
  const now = past(2000);
  const participantIds = [CUSTOMER_UID, OWNER_UID];

  // 1. Customer starts conversation linked to a property and initializes both participant state docs
  await assertSucceeds(
    customerDb.collection("conversations").doc(convId).set({
      participantIds,
      participantNames: { [CUSTOMER_UID]: "Amina Customer", [OWNER_UID]: "Juma Owner" },
      participantPhotos: { [CUSTOMER_UID]: "", [OWNER_UID]: "" },
      participantRoles: { [CUSTOMER_UID]: "CUSTOMER", [OWNER_UID]: "OWNER" },
      propertyId: "prop_masaki_1",
      propertyTitle: "Nyumba ya kisasa Masaki",
      propertyThumbnail: "res:house",
      propertyPriceTsh: 1800000,
      propertyLocation: "Masaki, Kinondoni",
      lastMessageText: "",
      lastMessageType: "TEXT",
      lastMessageSenderId: "",
      lastMessageAt: now,
      createdBy: CUSTOMER_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    customerDb.collection("conversationParticipants").doc(`${convId}_${CUSTOMER_UID}`).set({
      conversationId: convId,
      userId: CUSTOMER_UID,
      otherUserId: OWNER_UID,
      unreadCount: 0,
      lastReadAt: now,
      muted: false,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    customerDb.collection("conversationParticipants").doc(`${convId}_${OWNER_UID}`).set({
      conversationId: convId,
      userId: OWNER_UID,
      otherUserId: CUSTOMER_UID,
      unreadCount: 0,
      lastReadAt: null,
      muted: false,
      updatedAt: now,
    })
  );

  // 2. Customer sends text message, increments Owner unread count, updates conversation preview, and notifies Owner
  await assertSucceeds(
    customerDb.collection("messages").doc("msg_1").set({
      conversationId: convId,
      participantIds,
      senderId: CUSTOMER_UID,
      receiverId: OWNER_UID,
      senderName: "Amina Customer",
      senderPhotoUrl: "",
      messageType: "TEXT",
      text: "Habari! Je nyumba hii bado ipo wazi?",
      attachmentId: "",
      propertyId: "prop_masaki_1",
      propertyTitle: "Nyumba ya kisasa Masaki",
      propertyPriceTsh: 1800000,
      propertyLocation: "Masaki, Kinondoni",
      propertyThumbnail: "res:house",
      status: "SENT",
      read: false,
      deliveredAt: null,
      readAt: null,
      createdAt: past(1500),
    })
  );

  await assertSucceeds(
    customerDb.collection("conversationParticipants").doc(`${convId}_${OWNER_UID}`).update({
      unreadCount: 1,
      updatedAt: past(1200),
    })
  );

  await assertSucceeds(
    customerDb.collection("conversations").doc(convId).update({
      lastMessageText: "Habari! Je nyumba hii bado ipo wazi?",
      lastMessageType: "TEXT",
      lastMessageSenderId: CUSTOMER_UID,
      lastMessageAt: past(1200),
      updatedAt: past(1200),
    })
  );

  await assertSucceeds(
    customerDb.collection("notifications").doc("notif_owner_1").set({
      userId: OWNER_UID,
      senderId: CUSTOMER_UID,
      conversationId: convId,
      propertyId: "prop_masaki_1",
      title: "Ujumbe mpya",
      message: "Amina Customer: Habari! Je nyumba hii bado ipo wazi?",
      type: "NEW_MESSAGE",
      read: false,
      createdAt: past(1200),
    })
  );

  // 3. Sender cannot forge DELIVERED/READ status or edit message text
  await assertFails(
    customerDb.collection("messages").doc("msg_1").update({
      status: "READ",
      read: true,
      readAt: past(1000),
    })
  );
  await assertFails(
    customerDb.collection("messages").doc("msg_1").update({
      text: "Imebadilishwa",
    })
  );

  // 4. Owner receives message, marks DELIVERED then READ, clears unread count, reads & marks notification read
  const ownerConvs = await assertSucceeds(
    ownerDb.collection("conversations").where("participantIds", "array-contains", OWNER_UID).get()
  );
  if (ownerConvs.size !== 1) throw new Error(`Expected 1 conversation for owner, got ${ownerConvs.size}`);

  await assertSucceeds(
    ownerDb.collection("messages").doc("msg_1").update({
      status: "DELIVERED",
      deliveredAt: past(1000),
    })
  );
  await assertSucceeds(
    ownerDb.collection("messages").doc("msg_1").update({
      status: "READ",
      read: true,
      readAt: past(900),
    })
  );
  await assertSucceeds(
    ownerDb.collection("conversationParticipants").doc(`${convId}_${OWNER_UID}`).update({
      unreadCount: 0,
      lastReadAt: past(900),
      updatedAt: past(900),
    })
  );
  await assertSucceeds(
    ownerDb.collection("notifications").doc("notif_owner_1").update({ read: true })
  );

  // 5. Owner replies and Customer receives it
  await assertSucceeds(
    ownerDb.collection("messages").doc("msg_2").set({
      conversationId: convId,
      participantIds,
      senderId: OWNER_UID,
      receiverId: CUSTOMER_UID,
      senderName: "Juma Owner",
      senderPhotoUrl: "",
      messageType: "TEXT",
      text: "Ndiyo ipo wazi, karibu uione Jumamosi.",
      attachmentId: "",
      propertyId: "",
      propertyTitle: "",
      propertyPriceTsh: null,
      propertyLocation: "",
      propertyThumbnail: "",
      status: "SENT",
      read: false,
      deliveredAt: null,
      readAt: null,
      createdAt: past(800),
    })
  );

  const custMsgs = await assertSucceeds(
    customerDb.collection("messages")
      .where("conversationId", "==", convId)
      .where("participantIds", "array-contains", CUSTOMER_UID)
      .get()
  );
  if (custMsgs.size !== 2) throw new Error(`Expected 2 messages for customer, got ${custMsgs.size}`);

  // 6. Both Customer and Owner can share valid photo attachments; invalid MIME or oversized payloads fail
  await assertSucceeds(
    customerDb.collection("messageAttachments").doc("att_cust_1").set({
      conversationId: convId,
      messageId: "msg_img_1",
      participantIds,
      senderId: CUSTOMER_UID,
      receiverId: OWNER_UID,
      mimeType: "image/jpeg",
      width: 800,
      height: 600,
      sizeBytes: 42000,
      imageBase64: "dGVzdC1pbWFnZS1ieXRlcw==",
      storagePath: "",
      createdAt: past(700),
    })
  );
  await assertSucceeds(
    ownerDb.collection("messageAttachments").doc("att_owner_1").set({
      conversationId: convId,
      messageId: "msg_img_2",
      participantIds,
      senderId: OWNER_UID,
      receiverId: CUSTOMER_UID,
      mimeType: "image/png",
      width: 640,
      height: 480,
      sizeBytes: 38000,
      imageBase64: "b3duZXItcGhvdG8tYnl0ZXM=",
      storagePath: "",
      createdAt: past(600),
    })
  );
  await assertFails(
    customerDb.collection("messageAttachments").doc("att_bad_size").set({
      conversationId: convId,
      messageId: "msg_img_bad",
      participantIds,
      senderId: CUSTOMER_UID,
      receiverId: OWNER_UID,
      mimeType: "image/jpeg",
      width: 800,
      height: 600,
      sizeBytes: 250000,
      imageBase64: "dGVzdA==",
      storagePath: "",
      createdAt: past(500),
    })
  );
  await assertFails(
    ownerDb.collection("messageAttachments").doc("att_bad_mime").set({
      conversationId: convId,
      messageId: "msg_img_bad2",
      participantIds,
      senderId: OWNER_UID,
      receiverId: CUSTOMER_UID,
      mimeType: "application/pdf",
      width: 800,
      height: 600,
      sizeBytes: 12000,
      imageBase64: "dGVzdA==",
      storagePath: "",
      createdAt: past(500),
    })
  );

  // Neither participant can delete messages, attachments, or conversations
  await assertFails(customerDb.collection("messages").doc("msg_1").delete());
  await assertFails(ownerDb.collection("messageAttachments").doc("att_cust_1").delete());
  await assertFails(customerDb.collection("conversations").doc(convId).delete());
});

test("Private conversations, messages, attachments, notifications, and preferences block unauthorized users AND Admin", async () => {
  await seedUserProfiles();
  const customerDb = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const agentDb = testEnv.authenticatedContext(AGENT_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  const convId = "conv_private_1";
  const now = past(2000);
  const participantIds = [CUSTOMER_UID, OWNER_UID];

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("conversations").doc(convId).set({
      participantIds,
      participantNames: { [CUSTOMER_UID]: "Customer", [OWNER_UID]: "Owner" },
      participantPhotos: { [CUSTOMER_UID]: "", [OWNER_UID]: "" },
      participantRoles: { [CUSTOMER_UID]: "CUSTOMER", [OWNER_UID]: "OWNER" },
      propertyId: "",
      propertyTitle: "",
      propertyThumbnail: "",
      propertyPriceTsh: null,
      propertyLocation: "",
      lastMessageText: "Siri ya binafsi",
      lastMessageType: "TEXT",
      lastMessageSenderId: CUSTOMER_UID,
      lastMessageAt: now,
      createdBy: CUSTOMER_UID,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("conversationParticipants").doc(`${convId}_${OWNER_UID}`).set({
      conversationId: convId,
      userId: OWNER_UID,
      otherUserId: CUSTOMER_UID,
      unreadCount: 1,
      lastReadAt: null,
      muted: false,
      updatedAt: now,
    });
    await db.collection("messages").doc("secret_msg").set({
      conversationId: convId,
      participantIds,
      senderId: CUSTOMER_UID,
      receiverId: OWNER_UID,
      senderName: "Customer",
      senderPhotoUrl: "",
      messageType: "TEXT",
      text: "Mazungumzo binafsi ya kodi",
      attachmentId: "",
      propertyId: "",
      propertyTitle: "",
      propertyPriceTsh: null,
      propertyLocation: "",
      propertyThumbnail: "",
      status: "SENT",
      read: false,
      deliveredAt: null,
      readAt: null,
      createdAt: now,
    });
    await db.collection("messageAttachments").doc("secret_att").set({
      conversationId: convId,
      messageId: "secret_msg",
      participantIds,
      senderId: CUSTOMER_UID,
      receiverId: OWNER_UID,
      mimeType: "image/jpeg",
      width: 500,
      height: 500,
      sizeBytes: 15000,
      imageBase64: "c2VjcmV0",
      storagePath: "",
      createdAt: now,
    });
    await db.collection("notifications").doc("secret_notif").set({
      userId: OWNER_UID,
      senderId: CUSTOMER_UID,
      conversationId: convId,
      propertyId: "",
      title: "Ujumbe mpya",
      message: "Customer: Mazungumzo binafsi",
      type: "NEW_MESSAGE",
      read: false,
      createdAt: now,
    });
  });

  // Both third-party (AGENT) and authorized ADMIN are strictly denied access to private chat data
  for (const unauthorizedDb of [agentDb, adminDb]) {
    await assertFails(unauthorizedDb.collection("conversations").doc(convId).get());
    await assertFails(unauthorizedDb.collection("conversations").get());
    await assertFails(unauthorizedDb.collection("conversationParticipants").doc(`${convId}_${OWNER_UID}`).get());
    await assertFails(unauthorizedDb.collection("messages").doc("secret_msg").get());
    await assertFails(unauthorizedDb.collection("messages").where("conversationId", "==", convId).get());
    await assertFails(unauthorizedDb.collection("messageAttachments").doc("secret_att").get());
    await assertFails(unauthorizedDb.collection("notifications").doc("secret_notif").get());
  }

  // Admin and Agent cannot inject forged messages into a private conversation
  await assertFails(
    adminDb.collection("messages").doc("admin_inject").set({
      conversationId: convId,
      participantIds,
      senderId: ADMIN_UID,
      receiverId: OWNER_UID,
      senderName: "Admin",
      senderPhotoUrl: "",
      messageType: "TEXT",
      text: "Intrusion",
      attachmentId: "",
      propertyId: "",
      propertyTitle: "",
      propertyPriceTsh: null,
      propertyLocation: "",
      propertyThumbnail: "",
      status: "SENT",
      read: false,
      deliveredAt: null,
      readAt: null,
      createdAt: past(500),
    })
  );

  // Notification preferences are strictly owner-only
  const validPrefs = {
    userId: CUSTOMER_UID,
    newMessages: true,
    propertyInquiries: true,
    viewingRequests: false,
    listingUpdates: true,
    paymentUpdates: true,
    announcements: true,
    pushEnabled: true,
    updatedAt: past(500),
  };
  await assertSucceeds(customerDb.collection("notificationPreferences").doc(CUSTOMER_UID).set(validPrefs));
  await assertSucceeds(customerDb.collection("notificationPreferences").doc(CUSTOMER_UID).get());
  await assertFails(agentDb.collection("notificationPreferences").doc(CUSTOMER_UID).get());
  await assertFails(adminDb.collection("notificationPreferences").doc(CUSTOMER_UID).get());
  await assertFails(adminDb.collection("notificationPreferences").get());
  await assertFails(customerDb.collection("notificationPreferences").doc(CUSTOMER_UID).delete());
});

test("Properties validate structured location fields, GPS bounds, and location visibility while preserving legacy records", async () => {
  await seedUserProfiles();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const agentDb = testEnv.authenticatedContext(AGENT_UID).firestore();
  const customerDb = testEnv.authenticatedContext(CUSTOMER_UID).firestore();

  // Valid OWNER listing with manual Region/District/Ward/Neighborhood + optional coordinates
  await assertSucceeds(
    ownerDb.collection("properties").doc("loc_owner_ok").set(
      makeProperty(OWNER_UID, "OWNER", {
        country: "Tanzania",
        ward: "Msasani",
        neighborhood: "Masaki",
        address: "Slipway Road, Plot 12",
        latitude: -6.7518,
        longitude: 39.2775,
        locationVisibility: "APPROXIMATE",
      })
    )
  );

  // Valid AGENT listing with EXACT visibility authorized
  await assertSucceeds(
    agentDb.collection("properties").doc("loc_agent_ok").set(
      makeProperty(AGENT_UID, "AGENT", {
        representedOwnerName: "Bi. Fatuma",
        country: "Tanzania",
        ward: "Upanga Mashariki",
        neighborhood: "Upanga Mashariki",
        address: "Malik Road",
        latitude: -6.8091,
        longitude: 39.2827,
        locationVisibility: "EXACT",
      })
    )
  );

  // Invalid coordinates and invalid visibility enum rejected
  await assertFails(
    ownerDb.collection("properties").doc("loc_bad_lat").set(
      makeProperty(OWNER_UID, "OWNER", { latitude: -99.5, longitude: 39.27 })
    )
  );
  await assertFails(
    ownerDb.collection("properties").doc("loc_bad_lng").set(
      makeProperty(OWNER_UID, "OWNER", { latitude: -6.75, longitude: 210.0 })
    )
  );
  await assertFails(
    ownerDb.collection("properties").doc("loc_bad_vis").set(
      makeProperty(OWNER_UID, "OWNER", { locationVisibility: "PUBLIC_SECRET" })
    )
  );

  // Owner can update own ward, coordinates, and visibility; customer cannot modify them
  await assertSucceeds(
    ownerDb.collection("properties").doc("loc_owner_ok").update({
      ward: "Mikocheni",
      latitude: -6.7525,
      longitude: 39.2781,
      locationVisibility: "EXACT",
      updatedAt: past(500),
    })
  );
  await assertFails(
    customerDb.collection("properties").doc("loc_owner_ok").update({
      ward: "Hacked",
      locationVisibility: "EXACT",
      updatedAt: past(400),
    })
  );
});

test("Security Audit: Unauthenticated access is denied across all collections", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(CUSTOMER_UID).set(makeProfile(CUSTOMER_UID, "CUSTOMER", "c@tz.com"));
    await db.collection("admins").doc(ADMIN_UID).set({ uid: ADMIN_UID, email: ADMIN_EMAIL, createdAt: past(5000) });
    await db.collection("properties").doc("pub_prop").set(makeProperty(OWNER_UID, "OWNER", { status: "APPROVED" }));
    await db.collection("payment_providers").doc("mpesa").set({
      code: "MPESA",
      displayName: "M-Pesa",
      paymentNumber: "0755000000",
      recipientName: "PataMakazi",
      instructionsSw: "Lipa kupitia M-Pesa",
      enabled: true,
      updatedAt: past(2000),
    });
    await db.collection("payments").doc("pay_1").set({
      userId: OWNER_UID,
      userName: "Owner",
      reference: "PM-UNAUTH1",
      purpose: "LISTING_FEE",
      amountTsh: 10000,
      providerCode: "MPESA",
      providerName: "M-Pesa",
      transactionId: "TX12345678",
      status: "PENDING_VERIFICATION",
      createdAt: past(2000),
      updatedAt: past(2000),
    });
    await db.collection("platform_settings").doc("config").set({
      listingFeeTsh: 10000,
      featuredAdFeeTsh: 25000,
      premiumPromoFeeTsh: 50000,
      supportPhone: "+255700000000",
      supportWhatsApp: "+255700000000",
      disabledCategories: [],
      maintenanceMode: false,
      updatedAt: past(2000),
    });
    await db.collection("announcements").doc("ann_1").set({
      title: "Karibu",
      message: "Karibu PataMakazi Tanzania",
      active: true,
      createdBy: ADMIN_UID,
      createdAt: past(2000),
      updatedAt: past(2000),
    });
  });

  const anonDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(anonDb.collection("users").doc(CUSTOMER_UID).get());
  await assertFails(anonDb.collection("admins").doc(ADMIN_UID).get());
  await assertFails(anonDb.collection("properties").doc("pub_prop").get());
  await assertFails(anonDb.collection("properties").get());
  await assertFails(anonDb.collection("payment_providers").doc("mpesa").get());
  await assertFails(anonDb.collection("payments").doc("pay_1").get());
  await assertFails(anonDb.collection("inquiries").get());
  await assertFails(anonDb.collection("platform_settings").doc("config").get());
  await assertFails(anonDb.collection("announcements").doc("ann_1").get());
  await assertFails(anonDb.collection("conversations").get());
  await assertFails(anonDb.collection("conversationParticipants").get());
  await assertFails(anonDb.collection("messages").get());
  await assertFails(anonDb.collection("messageAttachments").get());
  await assertFails(anonDb.collection("notifications").get());
  await assertFails(anonDb.collection("notificationPreferences").doc(CUSTOMER_UID).get());
});

test("Security Audit: Legacy user notifications block admin reads and sender spoofing", async () => {
  await seedUserProfiles();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const customerDb = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const agentDb = testEnv.authenticatedContext(AGENT_UID).firestore();

  // Spoofed senderId (or missing senderId) rejected
  await assertFails(
    customerDb.collection("users").doc(OWNER_UID).collection("notifications").doc("spoof_missing").set({
      userId: OWNER_UID,
      title: "Fake msg",
      message: "Pretend from agent",
      type: "NEW_MESSAGE",
      read: false,
      createdAt: past(1000),
    })
  );
  await assertFails(
    customerDb.collection("users").doc(OWNER_UID).collection("notifications").doc("spoof_wrong").set({
      userId: OWNER_UID,
      senderId: AGENT_UID,
      title: "Fake msg",
      message: "Spoofed agent id",
      type: "PROPERTY_INQUIRY",
      read: false,
      createdAt: past(1000),
    })
  );

  // Valid senderId succeeds
  await assertSucceeds(
    customerDb.collection("users").doc(OWNER_UID).collection("notifications").doc("valid_n").set({
      userId: OWNER_UID,
      senderId: CUSTOMER_UID,
      title: "Swali la Nyumba",
      message: "Je, nyumba bado ipo?",
      type: "PROPERTY_INQUIRY",
      read: false,
      createdAt: past(1000),
    })
  );

  // Admin and other users cannot read, modify, or delete owner's private legacy notification
  await assertFails(adminDb.collection("users").doc(OWNER_UID).collection("notifications").doc("valid_n").get());
  await assertFails(adminDb.collection("users").doc(OWNER_UID).collection("notifications").get());
  await assertFails(adminDb.collection("users").doc(OWNER_UID).collection("notifications").doc("valid_n").update({ read: true }));
  await assertFails(adminDb.collection("users").doc(OWNER_UID).collection("notifications").doc("valid_n").delete());
  await assertFails(agentDb.collection("users").doc(OWNER_UID).collection("notifications").doc("valid_n").get());

  // Recipient owner can read, mark read, and delete
  await assertSucceeds(ownerDb.collection("users").doc(OWNER_UID).collection("notifications").doc("valid_n").get());
  await assertSucceeds(ownerDb.collection("users").doc(OWNER_UID).collection("notifications").doc("valid_n").update({ read: true }));
  await assertSucceeds(ownerDb.collection("users").doc(OWNER_UID).collection("notifications").doc("valid_n").delete());
});

test("Security Audit: Chat enforces conversation existence, matching participants, and immutable roles", async () => {
  await seedUserProfiles();
  const customerDb = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const sorted = [CUSTOMER_UID, OWNER_UID].sort();
  const convId = `audit_conv_${sorted[0]}_${sorted[1]}`;

  // Cannot inject message, attachment, or participant state for a nonexistent conversation
  await assertFails(
    customerDb.collection("messages").doc("orphan_msg").set({
      conversationId: "nonexistent_conv",
      participantIds: sorted,
      senderId: CUSTOMER_UID,
      receiverId: OWNER_UID,
      messageType: "TEXT",
      text: "Hello ghost",
      status: "SENT",
      read: false,
      createdAt: past(1000),
    })
  );
  await assertFails(
    customerDb.collection("messageAttachments").doc("orphan_att").set({
      conversationId: "nonexistent_conv",
      messageId: "orphan_msg",
      participantIds: sorted,
      senderId: CUSTOMER_UID,
      receiverId: OWNER_UID,
      mimeType: "image/jpeg",
      width: 100,
      height: 100,
      sizeBytes: 1000,
      imageBase64: "AAAA",
      createdAt: past(1000),
    })
  );
  await assertFails(
    customerDb.collection("conversationParticipants").doc(`orphan_${CUSTOMER_UID}`).set({
      conversationId: "nonexistent_conv",
      userId: CUSTOMER_UID,
      otherUserId: OWNER_UID,
      unreadCount: 0,
      muted: false,
      updatedAt: past(1000),
    })
  );

  // Create real conversation
  await assertSucceeds(
    customerDb.collection("conversations").doc(convId).set({
      participantIds: sorted,
      participantNames: { [CUSTOMER_UID]: "Mteja", [OWNER_UID]: "Mmiliki" },
      participantPhotos: { [CUSTOMER_UID]: "", [OWNER_UID]: "" },
      participantRoles: { [CUSTOMER_UID]: "CUSTOMER", [OWNER_UID]: "OWNER" },
      lastMessageText: "",
      lastMessageType: "TEXT",
      lastMessageSenderId: "",
      lastMessageAt: past(1000),
      createdBy: CUSTOMER_UID,
      createdAt: past(1000),
      updatedAt: past(1000),
    })
  );

  // Participant cannot spoof participantRoles after conversation creation
  await assertFails(
    customerDb.collection("conversations").doc(convId).update({
      participantRoles: { [CUSTOMER_UID]: "ADMIN", [OWNER_UID]: "OWNER" },
      updatedAt: past(500),
    })
  );

  // Cannot inject message with mismatched participantIds referencing real conversation
  await assertFails(
    customerDb.collection("messages").doc("mismatch_msg").set({
      conversationId: convId,
      participantIds: [AGENT_UID, CUSTOMER_UID].sort(),
      senderId: CUSTOMER_UID,
      receiverId: AGENT_UID,
      messageType: "TEXT",
      text: "Hijack attempt",
      status: "SENT",
      read: false,
      createdAt: past(500),
    })
  );

  // Valid message & participant doc succeed
  await assertSucceeds(
    customerDb.collection("conversationParticipants").doc(`${convId}_${CUSTOMER_UID}`).set({
      conversationId: convId,
      userId: CUSTOMER_UID,
      otherUserId: OWNER_UID,
      unreadCount: 0,
      muted: false,
      updatedAt: past(500),
    })
  );
  await assertSucceeds(
    customerDb.collection("messages").doc("valid_audit_msg").set({
      conversationId: convId,
      participantIds: sorted,
      senderId: CUSTOMER_UID,
      receiverId: OWNER_UID,
      messageType: "TEXT",
      text: "Habari, naomba maelezo zaidi.",
      status: "SENT",
      read: false,
      createdAt: past(500),
    })
  );
  await assertSucceeds(ownerDb.collection("messages").doc("valid_audit_msg").get());
});

test("Security Audit: Service fee payments must reference caller's own property when propertyId is set", async () => {
  await seedUserProfiles();
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("payment_providers").doc("mpesa").set({
      code: "MPESA",
      displayName: "M-Pesa",
      paymentNumber: "0755000000",
      recipientName: "PataMakazi",
      instructionsSw: "Lipa kupitia M-Pesa",
      enabled: true,
      updatedAt: past(5000),
    });
    await db.collection("platform_settings").doc("config").set({
      listingFeeTsh: 10000,
      featuredAdFeeTsh: 25000,
      premiumPromoFeeTsh: 50000,
      supportPhone: "+255700000000",
      supportWhatsApp: "+255700000000",
      disabledCategories: [],
      maintenanceMode: false,
      updatedAt: past(5000),
    });
    await db.collection("properties").doc("owner_prop_1").set(makeProperty(OWNER_UID, "OWNER"));
    await db.collection("properties").doc("agent_prop_1").set(makeProperty(AGENT_UID, "AGENT"));
  });

  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const basePay = {
    userId: OWNER_UID,
    userName: "Owner",
    reference: "PM-OWNCHK1",
    purpose: "LISTING_FEE",
    amountTsh: 10000,
    providerCode: "MPESA",
    providerName: "M-Pesa",
    transactionId: "TX99887766",
    status: "PENDING_VERIFICATION",
    createdAt: past(1000),
    updatedAt: past(1000),
  };

  // Owner cannot submit listing fee referencing agent's property
  await assertFails(
    ownerDb.collection("payments").doc("pay_foreign_prop").set({
      ...basePay,
      propertyId: "agent_prop_1",
      propertyTitle: "Agent Listing",
    })
  );

  // Owner cannot submit listing fee referencing a nonexistent propertyId
  await assertFails(
    ownerDb.collection("payments").doc("pay_ghost_prop").set({
      ...basePay,
      propertyId: "ghost_prop_999",
      propertyTitle: "Ghost Listing",
    })
  );

  // Owner CAN submit listing fee referencing own property
  await assertSucceeds(
    ownerDb.collection("payments").doc("pay_own_prop").set({
      ...basePay,
      propertyId: "owner_prop_1",
      propertyTitle: "Owner Listing",
    })
  );
});
