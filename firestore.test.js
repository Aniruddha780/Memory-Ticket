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

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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

test("Unauthenticated user cannot read or write any user profile", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      themeMode: "CREAM",
      defaultExportFormat: "PNG",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can create, read, partially update, and delete own profile", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      themeMode: "CREAM",
      defaultExportFormat: "PNG",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Keeper",
      themeMode: "EVENING_SEPIA",
      defaultExportFormat: "PDF",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).delete());
});

test("Cross-user access, list scraping, shadow fields, and invalid mutations are denied", async () => {
  const created = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      themeMode: "CREAM",
      defaultExportFormat: "PNG",
      createdAt: created,
      updatedAt: created,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).update({
      displayName: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(aliceDb.collection("users").doc(BOB_UID).delete());
  await assertFails(aliceDb.collection("users").get());
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      themeMode: "CREAM",
      defaultExportFormat: "PNG",
      isAdmin: true,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "A".repeat(80),
      themeMode: "CREAM",
      defaultExportFormat: "PNG",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      themeMode: "CREAM",
      defaultExportFormat: "PNG",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: created,
    })
  );
});

test("Owner cannot mutate immutable createdAt or userId", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      themeMode: "CREAM",
      defaultExportFormat: "PNG",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

function validTicket(userId, overrides = {}) {
  const ts = new Date(Date.now() - 3000);
  return {
    userId,
    templateType: "CINEMA",
    title: "Midnight Screening",
    names: "Grand Bijou",
    location: "Screen 04",
    extraDetail: "ROW D · SEAT 08",
    dateText: "Dec 22, 2026",
    timeText: "08:30 PM",
    message: "Great night out",
    backSideNote: "Popcorn spilled twice.",
    serialNumber: "CIN-123456",
    fontStyle: "SERIF",
    textAlign: "CENTER",
    colorTheme: "SLATE_CINEMA",
    monochrome: false,
    showBarcode: true,
    showQrCode: false,
    isFavorite: true,
    stampsSerialized: "VISITED:TERRACOTTA:FRONT:0:-11.0",
    hasVoiceNote: false,
    voiceNoteDurationMs: 0,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

test("Owner can create, read, list, update, and delete own synced tickets", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("tickets").doc("t_cin_123456");
  const initial = validTicket(ALICE_UID);

  await assertSucceeds(ref.set(initial));
  await assertSucceeds(ref.get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("tickets").get());
  await assertSucceeds(
    ref.set({
      ...initial,
      backSideNote: "Updated journal note.",
      isFavorite: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(ref.delete());
});

test("Unauthenticated and cross-user access to tickets subcollection is denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("users").doc(BOB_UID).collection("tickets").doc("t_bob_1").set(validTicket(BOB_UID));
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(BOB_UID).collection("tickets").doc("t_bob_1").get());
  await assertFails(unauthDb.collection("users").doc(BOB_UID).collection("tickets").get());

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("tickets").doc("t_bob_1").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("tickets").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("tickets").doc("t_bob_1").delete());
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("tickets").doc("t_bad").set(
      validTicket(ALICE_UID, { photoPath: "/local/path.jpg" })
    )
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("tickets").doc("t_bad_theme").set(
      validTicket(ALICE_UID, { colorTheme: "NEON_INVALID" })
    )
  );
});

test("Chat join notifications allow sender create and recipient-only read, mark-read, and delete", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 2000);

  const notifRefBob = bobDb.collection("appNotifications").doc("notif_join_1");
  const validPayload = {
    recipientUid: ALICE_UID,
    senderUid: BOB_UID,
    senderName: "Bob",
    type: "CHAT_JOINED",
    title: "Bob joined your chat",
    body: "Bob has joined your chat from your invite link.",
    conversationId: `${ALICE_UID}_${BOB_UID}`,
    read: false,
    createdAt: ts,
  };

  // Unauthenticated denied
  await assertFails(unauthDb.collection("appNotifications").doc("notif_join_1").set(validPayload));

  // Self-notification denied
  await assertFails(
    bobDb.collection("appNotifications").doc("notif_self").set({
      ...validPayload,
      recipientUid: BOB_UID,
    })
  );

  // Spoofed senderUid denied
  await assertFails(
    bobDb.collection("appNotifications").doc("notif_spoof").set({
      ...validPayload,
      senderUid: ALICE_UID,
    })
  );

  // Bob can create notification for Alice
  await assertSucceeds(notifRefBob.set(validPayload));

  // Bob (sender) cannot read or list Alice's notifications
  await assertFails(bobDb.collection("appNotifications").doc("notif_join_1").get());
  await assertFails(bobDb.collection("appNotifications").where("recipientUid", "==", ALICE_UID).get());

  // Alice (recipient) can read, list her own, mark read, and delete
  await assertSucceeds(aliceDb.collection("appNotifications").doc("notif_join_1").get());
  await assertSucceeds(aliceDb.collection("appNotifications").where("recipientUid", "==", ALICE_UID).get());
  await assertSucceeds(aliceDb.collection("appNotifications").doc("notif_join_1").update({ read: true }));
  await assertFails(
    aliceDb.collection("appNotifications").doc("notif_join_1").update({ title: "Tampered" })
  );
  await assertSucceeds(aliceDb.collection("appNotifications").doc("notif_join_1").delete());
});

test("Ticket code registry enforces globally unique 12-char alphanumeric IDs and cross-user scan lookup", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 2000);
  const code = "A7K9M2X4P8Q3";

  const makePayload = (ownerUid, ownerName, overrides = {}) => ({
    code,
    ownerUid,
    ownerName,
    templateType: "CINEMA",
    title: "Midnight Screening",
    names: "Alice & Bob",
    location: "Roxy Theater",
    extraDetail: "Row D Seat 4",
    dateText: "Dec 23, 2026",
    timeText: "09:30 PM",
    message: "Best night",
    backSideNote: "Saved forever",
    fontStyle: "SERIF",
    textAlign: "CENTER",
    colorTheme: "CREAM_CLASSIC",
    paperTexture: "SMOOTH",
    edgeStyle: "NOTCHED",
    washiSerialized: "",
    moodTag: "JOYFUL",
    waxSeal: "NONE",
    waxEmblem: "HEART",
    foilBorder: "NONE",
    doodlesSerialized: "",
    showBarcode: true,
    showQrCode: true,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  });

  // Unauthenticated denied
  await assertFails(unauthDb.collection("ticketCodes").doc(code).set(makePayload(ALICE_UID, "Alice")));
  await assertFails(unauthDb.collection("ticketCodes").doc(code).get());

  // Invalid code format denied
  await assertFails(aliceDb.collection("ticketCodes").doc("short").set(makePayload(ALICE_UID, "Alice", { code: "short" })));
  await assertFails(aliceDb.collection("ticketCodes").doc("a7k9m2x4p8q3").set(makePayload(ALICE_UID, "Alice", { code: "a7k9m2x4p8q3" })));

  // Owner claims unique 12-char code
  await assertSucceeds(aliceDb.collection("ticketCodes").doc(code).set(makePayload(ALICE_UID, "Alice")));

  // Duplicate claim by Bob MUST fail
  await assertFails(bobDb.collection("ticketCodes").doc(code).set(makePayload(BOB_UID, "Bob")));

  // Any signed-in user can scan & get ticket details by exact 12-char code
  await assertSucceeds(bobDb.collection("ticketCodes").doc(code).get());

  // Enumeration / list denied
  await assertFails(bobDb.collection("ticketCodes").get());

  // Bob cannot overwrite or delete Alice's ticket code
  await assertFails(bobDb.collection("ticketCodes").doc(code).update({ title: "Hijacked", updatedAt: ts }));
  await assertFails(bobDb.collection("ticketCodes").doc(code).delete());

  // Alice can update and later delete her own ticket code
  await assertSucceeds(aliceDb.collection("ticketCodes").doc(code).update({ title: "Updated Title", updatedAt: ts }));
  await assertSucceeds(aliceDb.collection("ticketCodes").doc(code).delete());
});

