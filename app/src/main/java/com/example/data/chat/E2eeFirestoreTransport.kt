package com.example.data.chat

import android.content.Context
import com.example.R
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.util.Date
import java.util.UUID

/**
 * Firestore transport for the Signal Protocol E2EE Chat System.
 *
 * STRICT PRIVACY INVARIANTS:
 * - Always connects to the project's named Firestore database (`R.string.firestore_database_id`).
 * - Never writes private keys, plaintext messages, plaintext attachments, or message previews.
 * - Pending envelopes are ephemeral ciphertext deleted by the recipient AFTER local commit.
 */
class E2eeFirestoreTransport(
    context: Context
) {
    private val appContext = context.applicationContext
    private val db: FirebaseFirestore by lazy {
        val dbId = appContext.getString(R.string.firestore_database_id)
        FirebaseFirestore.getInstance(dbId)
    }

    private fun keyBundlesCol(userId: String) =
        db.collection("userKeyBundles").document(userId).collection("devices")

    private fun oneTimePreKeysCol(userId: String, deviceId: Int) =
        keyBundlesCol(userId).document(deviceId.toString()).collection("oneTimePreKeys")

    private fun conversationsCol() = db.collection("e2eeConversations")
    private fun envelopesCol() = db.collection("e2eePendingEnvelopes")
    private fun attachmentsCol() = db.collection("e2eeAttachments")
    private fun blockedCol(userId: String) =
        db.collection("e2eeUserControls").document(userId).collection("blocked")
    private fun reportsCol() = db.collection("e2eeReports")
    private fun tokensCol(userId: String) =
        db.collection("e2eeDeviceTokens").document(userId).collection("devices")
    private fun notificationsCol() = db.collection("appNotifications")
    private fun chatProfilesCol() = db.collection("chatProfiles")

    // --- Public Key Bundles & Presence ---

    suspend fun publishKeyBundle(
        bundle: PublicDeviceKeyBundle,
        newOneTimePreKeys: List<PublicOneTimePreKey> = emptyList(),
        online: Boolean = true
    ): Result<Unit> = runFirestoreOp(OperationType.WRITE, "userKeyBundles/${bundle.userId}") {
        val serverNow = FieldValue.serverTimestamp()
        val data = hashMapOf(
            "userId" to bundle.userId,
            "deviceId" to bundle.deviceId,
            "registrationId" to bundle.registrationId,
            "identityKeyBase64" to bundle.identityKeyBase64,
            "signedPreKeyId" to bundle.signedPreKeyId,
            "signedPreKeyBase64" to bundle.signedPreKeyBase64,
            "signedPreKeySigBase64" to bundle.signedPreKeySigBase64,
            "kyberPreKeyId" to bundle.kyberPreKeyId,
            "kyberPreKeyBase64" to bundle.kyberPreKeyBase64,
            "kyberPreKeySigBase64" to bundle.kyberPreKeySigBase64,
            "displayName" to bundle.displayName.take(60).ifBlank { "Memory Keeper" },
            "photoUrl" to bundle.photoUrl.take(500),
            "online" to online,
            "lastSeenAt" to serverNow,
            "updatedAt" to serverNow
        )
        keyBundlesCol(bundle.userId).document(bundle.deviceId.toString()).set(data).await()

        if (newOneTimePreKeys.isNotEmpty()) {
            newOneTimePreKeys.chunked(20).forEach { chunk ->
                val batch = db.batch()
                val otpkCol = oneTimePreKeysCol(bundle.userId, bundle.deviceId)
                chunk.forEach { otpk ->
                    batch.set(
                        otpkCol.document(otpk.preKeyId.toString()),
                        hashMapOf(
                            "preKeyId" to otpk.preKeyId,
                            "publicKeyBase64" to otpk.publicKeyBase64,
                            "createdAt" to serverNow
                        )
                    )
                }
                batch.commit().await()
            }
        }
    }

    suspend fun updatePresence(userId: String, deviceId: Int, online: Boolean): Result<Unit> =
        runFirestoreOp(OperationType.UPDATE, "userKeyBundles/$userId/devices/$deviceId") {
            val serverNow = FieldValue.serverTimestamp()
            keyBundlesCol(userId).document(deviceId.toString())
                .update(mapOf("online" to online, "lastSeenAt" to serverNow, "updatedAt" to serverNow))
                .await()
        }

    suspend fun fetchPeerKeyBundle(peerUid: String, deviceId: Int = 1): Result<PublicDeviceKeyBundle?> =
        runFirestoreOp(OperationType.GET, "userKeyBundles/$peerUid/devices/$deviceId") {
            val snap = keyBundlesCol(peerUid).document(deviceId.toString()).get().await()
            if (!snap.exists()) null else snap.toKeyBundle()
        }

    /**
     * Atomically claims and removes one public Curve25519 one-time prekey from a peer device
     * during PQXDH/X3DH session establishment so two senders never reuse the same OTPK.
     */
    suspend fun claimOneTimePreKey(peerUid: String, deviceId: Int = 1): Result<PublicOneTimePreKey?> =
        runFirestoreOp(OperationType.DELETE, "userKeyBundles/$peerUid/devices/$deviceId/oneTimePreKeys") {
            val querySnap = oneTimePreKeysCol(peerUid, deviceId).limit(3).get().await()
            for (candidate in querySnap.documents) {
                val claimed = runCatching {
                    db.runTransaction { tx ->
                        val fresh = tx.get(candidate.reference)
                        if (!fresh.exists()) return@runTransaction null
                        val preKeyId = (fresh.getLong("preKeyId") ?: return@runTransaction null).toInt()
                        val pub = fresh.getString("publicKeyBase64") ?: return@runTransaction null
                        tx.delete(candidate.reference)
                        PublicOneTimePreKey(preKeyId = preKeyId, publicKeyBase64 = pub)
                    }.await()
                }.getOrNull()
                if (claimed != null) return@runFirestoreOp claimed
            }
            null
        }

    suspend fun searchDirectoryUsers(queryText: String, currentUid: String): Result<List<DirectoryUser>> =
        runFirestoreOp(OperationType.LIST, "chatProfiles") {
            val q = queryText.trim().lowercase()
            val snap = if (q.isEmpty()) {
                chatProfilesCol().limit(60).get().await()
            } else {
                chatProfilesCol()
                    .orderBy("searchKey")
                    .startAt(q)
                    .endAt(q + "\uf8ff")
                    .limit(25)
                    .get()
                    .await()
            }
            snap.documents.mapNotNull { doc ->
                val uid = doc.getString("userId") ?: return@mapNotNull null
                if (uid == currentUid) return@mapNotNull null
                val name = doc.getString("displayName") ?: "Memory Keeper"
                val photo = doc.getString("photoUrl").orEmpty()
                val phoneHash = doc.getString("phoneHash").orEmpty()
                DirectoryUser(
                    userId = uid,
                    displayName = name,
                    photoUrl = photo,
                    phoneHash = phoneHash,
                    online = false,
                    lastSeenMs = 0L,
                    hasKeyBundle = true
                )
            }
        }

    suspend fun findDirectoryUsersByPhoneHashes(
        hashes: Set<String>,
        currentUid: String
    ): Result<List<DirectoryUser>> = runFirestoreOp(OperationType.LIST, "chatProfiles") {
        val validHashes = hashes
            .map { it.trim().lowercase() }
            .filter { it.length == 64 && it.all { ch -> ch in '0'..'9' || ch in 'a'..'f' } }
            .distinct()
        if (validHashes.isEmpty()) return@runFirestoreOp emptyList()

        val matched = LinkedHashMap<String, DirectoryUser>()
        // Firestore whereIn supports up to 30 items per query
        validHashes.chunked(30).forEach { chunk ->
            val snap = chatProfilesCol()
                .whereIn("phoneHash", chunk)
                .get()
                .await()
            snap.documents.forEach { doc ->
                val uid = doc.getString("userId") ?: return@forEach
                if (uid == currentUid || matched.containsKey(uid)) return@forEach
                val name = doc.getString("displayName") ?: "Memory Keeper"
                val photo = doc.getString("photoUrl").orEmpty()
                val phoneHash = doc.getString("phoneHash").orEmpty()
                matched[uid] = DirectoryUser(
                    userId = uid,
                    displayName = name,
                    photoUrl = photo,
                    phoneHash = phoneHash,
                    online = false,
                    lastSeenMs = 0L,
                    hasKeyBundle = true
                )
            }
        }
        matched.values.toList()
    }

    suspend fun upsertDirectoryProfile(uid: String, displayName: String, photoUrl: String): Result<Unit> =
        runFirestoreOp(OperationType.WRITE, "chatProfiles/$uid") {
            val safeName = displayName.trim().take(60).ifBlank { "Memory Keeper" }
            chatProfilesCol().document(uid).set(
                hashMapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "searchKey" to safeName.lowercase(),
                    "photoUrl" to photoUrl.take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
        }

    suspend fun updateDirectoryPhoneHash(
        uid: String,
        displayName: String,
        photoUrl: String,
        phoneHash: String
    ): Result<Unit> = runFirestoreOp(OperationType.WRITE, "chatProfiles/$uid") {
        val safeName = displayName.trim().take(60).ifBlank { "Memory Keeper" }
        val cleanHash = phoneHash.trim().lowercase()
        val payload = hashMapOf<String, Any>(
            "userId" to uid,
            "displayName" to safeName,
            "searchKey" to safeName.lowercase(),
            "photoUrl" to photoUrl.take(500),
            "phoneHash" to cleanHash,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        chatProfilesCol().document(uid).set(payload, SetOptions.merge()).await()
    }

    // --- E2EE Conversations (metadata only, zero plaintext) ---

    suspend fun createOrGetDirectConversation(
        myUid: String,
        myName: String,
        peerUid: String,
        peerName: String
    ): Result<E2eeConversationDoc> = runFirestoreOp(OperationType.WRITE, "e2eeConversations") {
        val sorted = listOf(myUid, peerUid).sorted()
        val convId = "${sorted[0]}_${sorted[1]}"
        val ref = conversationsCol().document(convId)
        val snap = ref.get().await()
        if (snap.exists()) {
            return@runFirestoreOp snap.toConversationDoc()
        }
        val nowMs = System.currentTimeMillis()
        val serverNow = FieldValue.serverTimestamp()
        val memberNames = mapOf(
            myUid to myName.take(60).ifBlank { "Memory Keeper" },
            peerUid to peerName.take(60).ifBlank { "Friend" }
        )
        val doc = hashMapOf(
            "id" to convId,
            "isGroup" to false,
            "title" to "",
            "memberUids" to sorted,
            "adminUids" to sorted,
            "memberNames" to memberNames,
            "distributionId" to "",
            "disappearingSeconds" to 0L,
            "typingUid" to "",
            "typingName" to "",
            "typingAt" to serverNow,
            "lastActivityAt" to serverNow,
            "createdBy" to myUid,
            "createdAt" to serverNow
        )
        ref.set(doc).await()
        E2eeConversationDoc(
            id = convId,
            isGroup = false,
            title = "",
            memberUids = sorted,
            adminUids = sorted,
            memberNames = memberNames,
            distributionId = "",
            disappearingSeconds = 0L,
            lastActivityMs = nowMs,
            createdBy = myUid,
            createdAtMs = nowMs
        )
    }

    suspend fun createGroupConversation(
        myUid: String,
        myName: String,
        title: String,
        members: List<Pair<String, String>>
    ): Result<E2eeConversationDoc> = runFirestoreOp(OperationType.CREATE, "e2eeConversations") {
        val convId = "grp_${UUID.randomUUID().toString().replace("-", "").take(18)}"
        val distId = UUID.randomUUID().toString()
        val nowMs = System.currentTimeMillis()
        val serverNow = FieldValue.serverTimestamp()
        val namesMap = linkedMapOf<String, String>()
        namesMap[myUid] = myName.take(60).ifBlank { "Memory Keeper" }
        members.forEach { (uid, name) ->
            if (uid.isNotBlank() && uid != myUid) {
                namesMap[uid] = name.take(60).ifBlank { "Friend" }
            }
        }
        val memberUids = namesMap.keys.toList()
        require(memberUids.size >= 2) { "Select at least one friend to start a group." }
        val doc = hashMapOf(
            "id" to convId,
            "isGroup" to true,
            "title" to title.trim().take(80).ifBlank { "Memory Circle" },
            "memberUids" to memberUids,
            "adminUids" to listOf(myUid),
            "memberNames" to namesMap,
            "distributionId" to distId,
            "disappearingSeconds" to 0L,
            "typingUid" to "",
            "typingName" to "",
            "typingAt" to serverNow,
            "lastActivityAt" to serverNow,
            "createdBy" to myUid,
            "createdAt" to serverNow
        )
        conversationsCol().document(convId).set(doc).await()
        E2eeConversationDoc(
            id = convId,
            isGroup = true,
            title = title.trim().take(80).ifBlank { "Memory Circle" },
            memberUids = memberUids,
            adminUids = listOf(myUid),
            memberNames = namesMap,
            distributionId = distId,
            disappearingSeconds = 0L,
            lastActivityMs = nowMs,
            createdBy = myUid,
            createdAtMs = nowMs
        )
    }

    suspend fun fetchConversation(convId: String): Result<E2eeConversationDoc?> =
        runFirestoreOp(OperationType.GET, "e2eeConversations/$convId") {
            val snap = conversationsCol().document(convId).get().await()
            if (!snap.exists()) null else snap.toConversationDoc()
        }

    fun observeConversations(
        myUid: String,
        onUpdate: (List<E2eeConversationDoc>) -> Unit
    ): ListenerRegistration {
        return conversationsCol()
            .whereArrayContains("memberUids", myUid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, "e2eeConversations")
                    return@addSnapshotListener
                }
                val docs = snapshot?.documents?.mapNotNull { runCatching { it.toConversationDoc() }.getOrNull() }
                    .orEmpty()
                onUpdate(docs)
            }
    }

    suspend fun setTyping(convId: String, uid: String, displayName: String, typing: Boolean): Result<Unit> =
        runFirestoreOp(OperationType.UPDATE, "e2eeConversations/$convId") {
            val serverNow = FieldValue.serverTimestamp()
            conversationsCol().document(convId).update(
                mapOf(
                    "typingUid" to if (typing) uid else "",
                    "typingName" to if (typing) displayName.take(60) else "",
                    "typingAt" to serverNow,
                    "lastActivityAt" to serverNow
                )
            ).await()
        }

    suspend fun setDisappearingTimer(convId: String, seconds: Long): Result<Unit> =
        runFirestoreOp(OperationType.UPDATE, "e2eeConversations/$convId") {
            val bounded = seconds.coerceIn(0L, 2_592_000L)
            conversationsCol().document(convId).update(
                mapOf(
                    "disappearingSeconds" to bounded,
                    "lastActivityAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    suspend fun touchConversationActivity(convId: String): Result<Unit> =
        runFirestoreOp(OperationType.UPDATE, "e2eeConversations/$convId") {
            conversationsCol().document(convId).update("lastActivityAt", FieldValue.serverTimestamp()).await()
        }

    // --- Ephemeral Pending Ciphertext Envelopes ---

    suspend fun uploadPendingEnvelope(
        envelopeId: String,
        conversationId: String,
        senderUid: String,
        senderDeviceId: Int,
        recipientUid: String,
        recipientDeviceId: Int,
        envelopeKind: String,
        ciphertextBase64: String,
        attachmentId: String? = null
    ): Result<Unit> = runFirestoreOp(OperationType.CREATE, "e2eePendingEnvelopes/$envelopeId") {
        val nowMs = System.currentTimeMillis()
        val expires = Timestamp(Date(nowMs + ENVELOPE_TTL_MS))
        val data = hashMapOf<String, Any>(
            "envelopeId" to envelopeId,
            "conversationId" to conversationId,
            "senderUid" to senderUid,
            "senderDeviceId" to senderDeviceId,
            "recipientUid" to recipientUid,
            "recipientDeviceId" to recipientDeviceId,
            "envelopeKind" to envelopeKind,
            "ciphertextBase64" to ciphertextBase64,
            "createdAt" to FieldValue.serverTimestamp(),
            "expiresAt" to expires
        )
        if (!attachmentId.isNullOrBlank()) {
            data["attachmentId"] = attachmentId
        }
        envelopesCol().document(envelopeId).set(data).await()
    }

    fun observePendingEnvelopes(
        myUid: String,
        onEnvelopes: (List<PendingEnvelopeDoc>) -> Unit
    ): ListenerRegistration {
        return envelopesCol()
            .whereEqualTo("recipientUid", myUid)
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    // If composite index isn't ready yet, fall back to unordered query (we sort in memory)
                    handleFirestoreError(error, OperationType.LIST, "e2eePendingEnvelopes")
                    return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { it.toPendingEnvelope() }.orEmpty()
                onEnvelopes(list)
            }
    }

    /**
     * Fallback listener without orderBy so pending envelopes arrive immediately even if a
     * composite index has not been created yet in Firestore Console.
     */
    fun observePendingEnvelopesSimple(
        myUid: String,
        onEnvelopes: (List<PendingEnvelopeDoc>) -> Unit
    ): ListenerRegistration {
        return envelopesCol()
            .whereEqualTo("recipientUid", myUid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, "e2eePendingEnvelopes")
                    return@addSnapshotListener
                }
                val list = snapshot?.documents
                    ?.mapNotNull { it.toPendingEnvelope() }
                    ?.sortedBy { it.createdAtMs }
                    .orEmpty()
                onEnvelopes(list)
            }
    }

    suspend fun fetchPendingEnvelopes(myUid: String): Result<List<PendingEnvelopeDoc>> =
        runFirestoreOp(OperationType.LIST, "e2eePendingEnvelopes") {
            val snap = envelopesCol()
                .whereEqualTo("recipientUid", myUid)
                .limit(100)
                .get()
                .await()
            snap.documents
                .mapNotNull { it.toPendingEnvelope() }
                .sortedBy { it.createdAtMs }
        }

    suspend fun deletePendingEnvelope(envelopeId: String): Result<Unit> =
        runFirestoreOp(OperationType.DELETE, "e2eePendingEnvelopes/$envelopeId") {
            envelopesCol().document(envelopeId).delete().await()
        }

    // --- Ephemeral Encrypted Attachments (AES-256-GCM ciphertext, deleted post-download) ---

    suspend fun uploadEncryptedAttachment(
        attachmentId: String,
        senderUid: String,
        pendingUids: List<String>,
        ciphertextBase64: String,
        sha256Hex: String,
        byteLength: Int
    ): Result<Unit> = runFirestoreOp(OperationType.CREATE, "e2eeAttachments/$attachmentId") {
        attachmentsCol().document(attachmentId).set(
            hashMapOf(
                "attachmentId" to attachmentId,
                "senderUid" to senderUid,
                "pendingUids" to pendingUids.distinct(),
                "ciphertextBase64" to ciphertextBase64,
                "sha256Hex" to sha256Hex,
                "byteLength" to byteLength,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun downloadEncryptedAttachment(attachmentId: String): Result<EncryptedAttachmentDoc?> =
        runFirestoreOp(OperationType.GET, "e2eeAttachments/$attachmentId") {
            val snap = attachmentsCol().document(attachmentId).get().await()
            if (!snap.exists()) return@runFirestoreOp null
            EncryptedAttachmentDoc(
                attachmentId = snap.getString("attachmentId") ?: snap.id,
                senderUid = snap.getString("senderUid").orEmpty(),
                pendingUids = (snap.get("pendingUids") as? List<*>)?.mapNotNull { it as? String }.orEmpty(),
                ciphertextBase64 = snap.getString("ciphertextBase64") ?: return@runFirestoreOp null,
                sha256Hex = snap.getString("sha256Hex") ?: return@runFirestoreOp null,
                byteLength = (snap.getLong("byteLength") ?: 0L).toInt()
            )
        }

    /**
     * Marks this recipient finished with the encrypted attachment. Deletes the server copy
     * immediately once the last pending recipient acknowledges download & decryption.
     */
    suspend fun ackAttachmentAndCleanup(attachmentId: String, myUid: String): Result<Unit> =
        runFirestoreOp(OperationType.DELETE, "e2eeAttachments/$attachmentId") {
            val ref = attachmentsCol().document(attachmentId)
            val snap = ref.get().await()
            if (!snap.exists()) return@runFirestoreOp
            val pending = (snap.get("pendingUids") as? List<*>)?.mapNotNull { it as? String }.orEmpty()
            if (pending.size <= 1 && myUid in pending) {
                ref.delete().await()
            } else if (myUid in pending) {
                ref.update("pendingUids", FieldValue.arrayRemove(myUid)).await()
            }
        }

    // --- Block / Report / Push Token Registration ---

    suspend fun blockUser(myUid: String, peerUid: String, reason: String = ""): Result<Unit> =
        runFirestoreOp(OperationType.WRITE, "e2eeUserControls/$myUid/blocked/$peerUid") {
            val data = hashMapOf<String, Any>(
                "blockedUid" to peerUid,
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (reason.isNotBlank()) data["reason"] = reason.take(200)
            blockedCol(myUid).document(peerUid).set(data).await()
        }

    suspend fun unblockUser(myUid: String, peerUid: String): Result<Unit> =
        runFirestoreOp(OperationType.DELETE, "e2eeUserControls/$myUid/blocked/$peerUid") {
            blockedCol(myUid).document(peerUid).delete().await()
        }

    suspend fun getBlockedUsers(myUid: String): Result<Set<String>> =
        runFirestoreOp(OperationType.LIST, "e2eeUserControls/$myUid/blocked") {
            blockedCol(myUid).get().await().documents.map { it.id }.toSet()
        }

    suspend fun submitReport(
        reporterUid: String,
        reportedUid: String,
        conversationId: String,
        reason: String
    ): Result<Unit> = runFirestoreOp(OperationType.CREATE, "e2eeReports") {
        val reportId = "rep_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        reportsCol().document(reportId).set(
            hashMapOf(
                "reporterUid" to reporterUid,
                "reportedUid" to reportedUid,
                "conversationId" to conversationId.take(260),
                "reason" to reason.trim().take(500).ifBlank { "Reported from chat" },
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun registerDeviceToken(myUid: String, deviceId: Int, token: String): Result<Unit> =
        runFirestoreOp(OperationType.WRITE, "e2eeDeviceTokens/$myUid/devices/$deviceId") {
            tokensCol(myUid).document(deviceId.toString()).set(
                hashMapOf(
                    "userId" to myUid,
                    "deviceId" to deviceId.toString(),
                    "token" to token.take(1024),
                    "platform" to "ANDROID",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    /**
     * Writes a strictly generic notification record with ZERO plaintext message content.
     */
    suspend fun sendGenericNotification(
        recipientUid: String,
        senderUid: String,
        senderName: String,
        conversationId: String,
        kind: String // CHAT_MESSAGE, GROUP_MESSAGE, REPLY
    ): Result<Unit> = runFirestoreOp(OperationType.CREATE, "appNotifications") {
        if (recipientUid == senderUid || recipientUid.isBlank()) return@runFirestoreOp
        val (title, body) = when (kind) {
            "GROUP_MESSAGE" -> "New group message" to "You received a new group message."
            "REPLY" -> "New reply" to "Someone replied to your message."
            else -> "New message" to "You received a new message."
        }
        val notifId = "e2ee_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        notificationsCol().document(notifId).set(
            hashMapOf(
                "recipientUid" to recipientUid,
                "senderUid" to senderUid,
                "senderName" to senderName.take(60).ifBlank { "Friend" },
                "type" to "CHAT_MESSAGE",
                "title" to title,
                "body" to body,
                "conversationId" to conversationId.take(260),
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    private fun DocumentSnapshot.toKeyBundle(): PublicDeviceKeyBundle {
        val est = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
        return PublicDeviceKeyBundle(
            userId = getString("userId").orEmpty(),
            deviceId = (getLong("deviceId") ?: 1L).toInt(),
            registrationId = (getLong("registrationId") ?: 0L).toInt(),
            identityKeyBase64 = getString("identityKeyBase64").orEmpty(),
            signedPreKeyId = (getLong("signedPreKeyId") ?: 0L).toInt(),
            signedPreKeyBase64 = getString("signedPreKeyBase64").orEmpty(),
            signedPreKeySigBase64 = getString("signedPreKeySigBase64").orEmpty(),
            kyberPreKeyId = (getLong("kyberPreKeyId") ?: 0L).toInt(),
            kyberPreKeyBase64 = getString("kyberPreKeyBase64").orEmpty(),
            kyberPreKeySigBase64 = getString("kyberPreKeySigBase64").orEmpty(),
            displayName = getString("displayName").orEmpty(),
            photoUrl = getString("photoUrl").orEmpty(),
            online = getBoolean("online") == true,
            lastSeenMs = getTimestamp("lastSeenAt", est)?.toDate()?.time ?: 0L,
            updatedAtMs = getTimestamp("updatedAt", est)?.toDate()?.time ?: 0L
        )
    }

    @Suppress("UNCHECKED_CAST")
    private fun DocumentSnapshot.toConversationDoc(): E2eeConversationDoc {
        val est = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
        return E2eeConversationDoc(
            id = getString("id") ?: id,
            isGroup = getBoolean("isGroup") == true,
            title = getString("title").orEmpty(),
            memberUids = (get("memberUids") as? List<*>)?.mapNotNull { it as? String }.orEmpty(),
            adminUids = (get("adminUids") as? List<*>)?.mapNotNull { it as? String }.orEmpty(),
            memberNames = (get("memberNames") as? Map<*, *>)
                ?.mapNotNull { (k, v) -> if (k is String && v is String) k to v else null }
                ?.toMap()
                .orEmpty(),
            distributionId = getString("distributionId").orEmpty(),
            disappearingSeconds = getLong("disappearingSeconds") ?: 0L,
            typingUid = getString("typingUid").orEmpty(),
            typingName = getString("typingName").orEmpty(),
            typingAtMs = getTimestamp("typingAt", est)?.toDate()?.time ?: 0L,
            lastActivityMs = getTimestamp("lastActivityAt", est)?.toDate()?.time ?: 0L,
            createdBy = getString("createdBy").orEmpty(),
            createdAtMs = getTimestamp("createdAt", est)?.toDate()?.time ?: 0L
        )
    }

    private fun DocumentSnapshot.toPendingEnvelope(): PendingEnvelopeDoc? {
        val est = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
        val id = getString("envelopeId") ?: id
        val ct = getString("ciphertextBase64") ?: return null
        val sender = getString("senderUid") ?: return null
        val recipient = getString("recipientUid") ?: return null
        return PendingEnvelopeDoc(
            envelopeId = id,
            conversationId = getString("conversationId").orEmpty(),
            senderUid = sender,
            senderDeviceId = (getLong("senderDeviceId") ?: 1L).toInt(),
            recipientUid = recipient,
            recipientDeviceId = (getLong("recipientDeviceId") ?: 1L).toInt(),
            envelopeKind = getString("envelopeKind") ?: EnvelopeKinds.SIGNAL_MSG,
            ciphertextBase64 = ct,
            attachmentId = getString("attachmentId"),
            expiresAtMs = getTimestamp("expiresAt", est)?.toDate()?.time ?: 0L,
            createdAtMs = getTimestamp("createdAt", est)?.toDate()?.time ?: 0L
        )
    }

    private suspend fun <T> runFirestoreOp(
        op: OperationType,
        path: String,
        block: suspend () -> T
    ): Result<T> {
        return try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            handleFirestoreError(e, op, path)
            Result.failure(e)
        }
    }

    companion object {
        private const val ENVELOPE_TTL_MS = 14L * 24 * 60 * 60 * 1000 // 14 days offline queue TTL
    }
}
