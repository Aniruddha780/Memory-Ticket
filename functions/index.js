/**
 * Reference Cloud Functions (2nd Gen) for Ticket Memories E2EE Chat.
 *
 * Requires Firebase Blaze plan to deploy.
 * Responsibilities:
 *  1. Send strictly GENERIC FCM push notifications when a new encrypted envelope waits
 *     for an offline recipient (ZERO plaintext message content, ZERO attachments).
 *  2. Scheduled cleanup of expired undelivered envelopes (14-day TTL) and stale
 *     temporary encrypted attachments to minimize backend storage costs.
 */
const { onDocumentCreated } = require("firebase-functions/v2/firestore");
const { onSchedule } = require("firebase-functions/v2/scheduler");
const admin = require("firebase-admin");

admin.initializeApp();

// Matches app/src/main/res/values/firebase_applet_config.xml
const DATABASE_ID = "ai-studio-android-memoryti-6966a271-2ce4-473a-91a1-78e483193a6d";

const getDb = () => {
  const { getFirestore } = require("firebase-admin/firestore");
  return getFirestore(DATABASE_ID);
};

exports.notifyPendingEnvelope = onDocumentCreated(
  {
    document: "e2eePendingEnvelopes/{envelopeId}",
    database: DATABASE_ID,
  },
  async (event) => {
    const data = event.data?.data();
    if (!data || !data.recipientUid) return;

    // Never send noisy pushes for silent delivery/read receipts or sender-key setup.
    if (
      data.envelopeKind === "DELIVERY_ACK" ||
      data.envelopeKind === "READ_ACK" ||
      data.envelopeKind === "GROUP_SENDER_KEY"
    ) {
      return;
    }

    const db = getDb();
    const tokensSnap = await db
      .collection("e2eeDeviceTokens")
      .doc(data.recipientUid)
      .collection("devices")
      .get();

    const tokens = tokensSnap.docs
      .map((d) => d.get("token"))
      .filter((t) => typeof t === "string" && t.length > 0);

    if (tokens.length === 0) return;

    const isGroup =
      typeof data.conversationId === "string" &&
      data.conversationId.startsWith("grp_");

    // STRICTLY GENERIC — never include plaintext, sender message text, or captions.
    const body = isGroup
      ? "You received a new group message."
      : "You received a new message.";

    const response = await admin.messaging().sendEachForMulticast({
      tokens,
      notification: {
        title: "Ticket Memories",
        body,
      },
      data: {
        conversationId: String(data.conversationId || ""),
        kind: isGroup ? "GROUP_MESSAGE" : "CHAT_MESSAGE",
      },
      android: {
        priority: "high",
        notification: {
          channelId: "ticket_memories_chat_messages",
          visibility: "PRIVATE",
        },
      },
    });

    // Clean up invalid / unregistered FCM tokens.
    const deletions = [];
    response.responses.forEach((res, idx) => {
      if (
        !res.success &&
        (res.error?.code === "messaging/registration-token-not-registered" ||
          res.error?.code === "messaging/invalid-registration-token")
      ) {
        const doc = tokensSnap.docs[idx];
        if (doc) deletions.push(doc.ref.delete());
      }
    });
    await Promise.all(deletions);
  }
);

exports.cleanupExpiredE2eeQueue = onSchedule("every 6 hours", async () => {
  const db = getDb();
  const now = admin.firestore.Timestamp.now();

  // Delete expired pending envelopes (14-day TTL safety net).
  const expiredEnvs = await db
    .collection("e2eePendingEnvelopes")
    .where("expiresAt", "<=", now)
    .limit(200)
    .get();

  if (!expiredEnvs.empty) {
    const batch = db.batch();
    expiredEnvs.docs.forEach((d) => batch.delete(d.ref));
    await batch.commit();
  }

  // Delete orphaned encrypted attachments older than 15 days.
  const cutoff = admin.firestore.Timestamp.fromMillis(
    Date.now() - 15 * 24 * 60 * 60 * 1000
  );
  const staleAtts = await db
    .collection("e2eeAttachments")
    .where("createdAt", "<=", cutoff)
    .limit(100)
    .get();

  if (!staleAtts.empty) {
    const batch = db.batch();
    staleAtts.docs.forEach((d) => batch.delete(d.ref));
    await batch.commit();
  }
});
