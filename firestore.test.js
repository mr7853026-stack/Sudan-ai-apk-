const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";
const ADMIN_UID = "admin_uid_789";
const ADMIN_EMAIL = "mr7853026@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validUserPayload(uid, extra = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    userId: uid,
    email: "alice@example.com",
    displayName: "Alice Sudan",
    plan: "free",
    role: "user",
    accountStatus: "active",
    dailyChatCount: 0,
    dailyImageCount: 0,
    dailyChatLimit: 10,
    dailyImageLimit: 5,
    bonusChatMessages: 0,
    totalRequests: 0,
    lastUsageDate: "2026-11-23",
    language: "ar",
    themeMode: "dark",
    createdAt: now,
    updatedAt: now,
    ...extra,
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

test("Unauthenticated user: denied all reads and writes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID)));
  await assertFails(unauthDb.collection("service_integrations").get());
});

test("User profile: owner create & safe update succeed, privilege escalation fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();

  // Valid create (no @DocumentId `id` field, optional photoUrl omitted)
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID)));

  // Valid self-update of preferences and usage counters
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      language: "en",
      dailyChatCount: 1,
      totalRequests: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject privilege escalation (plan / role / limit tampering without valid VIP code)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      plan: "enterprise",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      plan: "pro",
      vipActivationCode: "INVALID-CODE",
      dailyChatLimit: 100000,
      dailyImageLimit: 40,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "admin",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      dailyChatLimit: 9999,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Rewarded ad +5 bonus messages succeeds, arbitrary +50 jump fails
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      bonusChatMessages: 5,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      bonusChatMessages: 50,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Valid VIP activation code unlocks VIP status permanently
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      plan: "pro",
      vipActivationCode: "JAMAL-VIP-2026",
      dailyChatLimit: 100000,
      dailyImageLimit: 40,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field / @DocumentId field on create
  await assertFails(
    aliceDb.collection("users").doc("ghost_user").set(validUserPayload("ghost_user", { id: "ghost_user" }))
  );

  // Reject cross-user profile read and list
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").get());
});

test("Admin bootstrap: verified admin email can list users, update plans, and manage integrations; unverified spoof fails", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID));
  });

  // Spoofed unverified admin email MUST fail
  const spoofDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  await assertFails(spoofDb.collection("users").get());
  await assertFails(
    spoofDb.collection("users").doc(ALICE_UID).update({
      plan: "pro",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Verified admin succeeds
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  await assertSucceeds(adminDb.collection("users").get());
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_UID).update({
      plan: "pro",
      dailyChatLimit: 250,
      dailyImageLimit: 40,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Admin can create and update service integration status
  const now = new Date(Date.now() - 1000);
  await assertSucceeds(
    adminDb.collection("service_integrations").doc("video_api").set({
      serviceKey: "video_api",
      displayNameEn: "AI Video Studio",
      displayNameAr: "استوديو الفيديو",
      provider: "External Video API",
      connected: false,
      enabled: false,
      endpointNote: "Connect Veo/Runway endpoint in backend",
      updatedBy: ADMIN_UID,
      updatedAt: now,
    })
  );

  // Non-admin can read service integrations but cannot modify them
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(aliceDb.collection("service_integrations").get());
  await assertFails(
    aliceDb.collection("service_integrations").doc("video_api").update({
      connected: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Chat sessions, messages & studio creations: strictly scoped to owner", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  // Empty subcollection list works for owner, denied for other user
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("sessions").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("sessions").get());

  // Create session & message
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("sessions").doc("sess_1").set({
      userId: ALICE_UID,
      title: "Sudan AI Intro",
      mode: "chat",
      lastMessagePreview: "مرحباً بكم في سودان AI",
      messageCount: 1,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("sessions")
      .doc("sess_1")
      .collection("messages")
      .doc("msg_1")
      .set({
        userId: ALICE_UID,
        sessionId: "sess_1",
        sender: "user",
        text: "مرحباً سودان AI",
        hasImage: false,
        modelUsed: "gemini-3.8-flash",
        createdAt: now,
      })
  );

  // Cross-user write & read fail
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("sessions")
      .doc("sess_1")
      .collection("messages")
      .doc("msg_2")
      .set({
        userId: BOB_UID,
        sessionId: "sess_1",
        sender: "user",
        text: "Hijack",
        hasImage: false,
        createdAt: now,
      })
  );

  // Studio creation succeeds for owner, fails for other user
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("creations").doc("cr_1").set({
      userId: ALICE_UID,
      studioType: "music",
      title: "Khartoum Sunrise",
      prompt: "Sudanese oud fusion",
      outputText: "Verse 1...",
      style: "Sudanese Tarab",
      status: "completed",
      createdAt: now,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("creations").get());
});

test("Notifications & announcements: owner scoping, VIP ad-free invariant, and admin broadcasts", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 1000);

  // Owner can create & mark read on own notification
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n1").set({
      userId: ALICE_UID,
      category: "welcome",
      title: "Welcome to Sudan AI",
      body: "Ready to assist you.",
      promoNote: "",
      isVipAdFree: true,
      isRead: false,
      targetTab: 0,
      createdAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n1").update({
      isRead: true,
    })
  );

  // VIP ad-free invariant: isVipAdFree=true with non-empty promoNote MUST fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n_bad_vip").set({
      userId: ALICE_UID,
      category: "vip_activation",
      title: "VIP",
      body: "VIP active",
      promoNote: "Buy promo!",
      isVipAdFree: true,
      isRead: false,
      targetTab: 4,
      createdAt: now,
    })
  );

  // Cross-user read & write fail
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("notifications").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n2").set({
      userId: BOB_UID,
      category: "welcome",
      title: "Spoof",
      body: "Spoof",
      promoNote: "",
      isVipAdFree: true,
      isRead: false,
      targetTab: 0,
      createdAt: now,
    })
  );

  // Admin can publish global update announcements, regular users can read but not create
  await assertFails(
    aliceDb.collection("announcements").doc("upd_1").set({
      announcementId: "upd_1",
      category: "app_update",
      titleEn: "Fake Update",
      titleAr: "تحديث وهمي",
      bodyEn: "No",
      bodyAr: "لا",
      versionTag: "1.1",
      promoNote: "",
      createdBy: ALICE_UID,
      createdAt: now,
    })
  );
  await assertSucceeds(
    adminDb.collection("announcements").doc("upd_1").set({
      announcementId: "upd_1",
      category: "app_update",
      titleEn: "Sudan AI 1.2 Available",
      titleAr: "تحديث جديد لتطبيق سودان AI",
      bodyEn: "Faster Gemini streaming and glowing emerald notifications.",
      bodyAr: "سرعة أعلى وتنبيهات محسنة.",
      versionTag: "1.2.0",
      promoNote: "",
      createdBy: ADMIN_UID,
      createdAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("announcements").get());
});
