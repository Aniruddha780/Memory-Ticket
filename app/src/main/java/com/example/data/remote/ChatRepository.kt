package com.example.data.remote

import androidx.annotation.Keep
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.math.BigInteger
import java.security.MessageDigest
import java.util.Locale
import kotlin.random.Random

@Keep
@IgnoreExtraProperties
data class ChatProfile(
    val userId: String = "",
    val displayName: String = "Memory Keeper",
    val searchKey: String = "",
    val photoUrl: String = "",
    val updatedAtMs: Long = 0L
)

@Keep
@IgnoreExtraProperties
data class ChatConversation(
    val id: String = "",
    val memberUids: List<String> = emptyList(),
    val peerUid: String = "",
    val peerName: String = "Friend",
    val peerPhotoUrl: String = "",
    val lastMessageText: String = "",
    val lastSenderUid: String = "",
    val lastMessageAtMs: Long = 0L,
    val createdAtMs: Long = 0L
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    val id: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val text: String = "",
    val createdAtMs: Long = 0L
)

@Keep
@IgnoreExtraProperties
data class ChatInvitePreview(
    val inviteCode: String = "",
    val creatorUid: String = "",
    val creatorName: String = "Friend",
    val creatorPhotoUrl: String = ""
)

@Keep
@IgnoreExtraProperties
data class AppNotification(
    val id: String = "",
    val recipientUid: String = "",
    val senderUid: String = "",
    val senderName: String = "Friend",
    val type: String = "CHAT_JOINED",
    val title: String = "",
    val body: String = "",
    val conversationId: String = "",
    val read: Boolean = false,
    val createdAtMs: Long = 0L
)

/**
 * Firestore repository powering the Pinterest-style Inbox:
 * searchable people directory, shareable `ticketmemories://chat/{code}` invite links,
 * and real-time 1:1 conversations gated behind Google Sign-In.
 */
class ChatRepository(private val db: FirebaseFirestore) {

    private val auth = Firebase.auth

    private fun requireUid(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to use Inbox & Chat.")

    private fun sanitizeName(raw: String): String =
        raw.trim().ifBlank { "Memory Keeper" }.take(60)

    private fun generateInviteCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789"
        return buildString {
            repeat(10) { append(alphabet[Random.nextInt(alphabet.length)]) }
        }
    }

    suspend fun upsertOwnProfile(
        displayName: String,
        photoUrl: String?
    ): Result<Unit> {
        return try {
            val uid = requireUid()
            val safeName = sanitizeName(displayName)
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "displayName" to safeName,
                "searchKey" to safeName.lowercase(Locale.US),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val cleanPhoto = photoUrl?.trim().orEmpty().take(500)
            if (cleanPhoto.isNotEmpty()) {
                payload["photoUrl"] = cleanPhoto
            }
            db.collection("chatProfiles").document(uid)
                .set(payload, com.google.firebase.firestore.SetOptions.merge())
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "chatProfiles/upsert")
            Result.failure(e)
        }
    }

    suspend fun searchPeople(query: String): Result<List<ChatProfile>> {
        return try {
            val myUid = requireUid()
            val normalized = query.trim().lowercase(Locale.US)
            val snaps = if (normalized.isEmpty()) {
                db.collection("chatProfiles")
                    .orderBy("searchKey")
                    .limit(20)
                    .get()
                    .await()
            } else {
                db.collection("chatProfiles")
                    .orderBy("searchKey")
                    .startAt(normalized)
                    .endAt(normalized + "\uf8ff")
                    .limit(20)
                    .get()
                    .await()
            }
            val server = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            val profiles = snaps.documents.mapNotNull { doc ->
                val uid = doc.getString("userId") ?: doc.id
                if (uid == myUid) return@mapNotNull null
                val name = doc.getString("displayName").orEmpty().ifBlank { "Memory Keeper" }
                val updatedMs = (doc.getTimestamp("updatedAt", server) ?: Timestamp.now()).toDate().time
                ChatProfile(
                    userId = uid,
                    displayName = name,
                    searchKey = doc.getString("searchKey").orEmpty(),
                    photoUrl = doc.getString("photoUrl").orEmpty(),
                    updatedAtMs = updatedMs
                )
            }
            Result.success(profiles)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "chatProfiles/search")
            Result.failure(e)
        }
    }

    /**
     * Ensures the user's permanent, unique personal invite link document exists in Firestore.
     * The link itself is computed locally via [buildPersonalInviteLink] in 0ms with zero waiting.
     */
    suspend fun ensurePersonalInviteLink(
        creatorName: String,
        creatorPhotoUrl: String?
    ): Result<String> {
        return try {
            val uid = requireUid()
            val code = buildPersonalInviteCode(uid)
            val link = buildAppSchemeInviteLink(code)
            val ref = db.collection("chatInvites").document(code)
            val existing = ref.get().await()
            if (existing.exists()) {
                return Result.success(link)
            }
            val payload = mutableMapOf<String, Any>(
                "inviteCode" to code,
                "creatorUid" to uid,
                "creatorName" to sanitizeName(creatorName),
                "createdAt" to FieldValue.serverTimestamp()
            )
            val cleanPhoto = creatorPhotoUrl?.trim().orEmpty().take(500)
            if (cleanPhoto.isNotEmpty()) {
                payload["creatorPhotoUrl"] = cleanPhoto
            }
            ref.set(payload).await()
            Result.success(link)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "chatInvites/create")
            Result.failure(e)
        }
    }

    suspend fun createInviteLink(
        creatorName: String,
        creatorPhotoUrl: String?
    ): Result<String> = ensurePersonalInviteLink(creatorName, creatorPhotoUrl)

    suspend fun previewInvite(rawLinkOrCode: String): Result<ChatInvitePreview> {
        return try {
            val myUid = requireUid()
            val code = extractInviteCode(rawLinkOrCode)
                ?: return Result.failure(IllegalArgumentException("That chat invite link is invalid."))
            val snap = db.collection("chatInvites").document(code).get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalStateException("This chat invite link was not found or expired."))
            }
            val creatorUid = snap.getString("creatorUid")
                ?: return Result.failure(IllegalStateException("Invite link is missing sender details."))
            if (creatorUid == myUid) {
                return Result.failure(IllegalArgumentException("That's your own invite link."))
            }
            Result.success(
                ChatInvitePreview(
                    inviteCode = code,
                    creatorUid = creatorUid,
                    creatorName = sanitizeName(snap.getString("creatorName").orEmpty()),
                    creatorPhotoUrl = snap.getString("creatorPhotoUrl").orEmpty()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "chatInvites/preview")
            Result.failure(e)
        }
    }

    suspend fun acceptInvite(
        rawLinkOrCode: String,
        myName: String,
        myPhotoUrl: String?
    ): Result<ChatConversation> {
        return try {
            val myUid = requireUid()
            val safeMyName = sanitizeName(myName)
            val preview = previewInvite(rawLinkOrCode).getOrElse { return Result.failure(it) }
            val convo = startOrGetConversation(
                peerUid = preview.creatorUid,
                peerName = preview.creatorName,
                peerPhotoUrl = preview.creatorPhotoUrl,
                myName = safeMyName,
                myPhotoUrl = myPhotoUrl
            ).getOrElse { return Result.failure(it) }

            // Record a brief join line inside the chat thread
            val joinLine = "$safeMyName has joined the chat."
            runCatching {
                val members = convo.memberUids.ifEmpty { listOf(myUid, preview.creatorUid).sorted() }
                val convRef = db.collection("chatConversations").document(convo.id)
                convRef.collection("messages").document().set(
                    mapOf(
                        "senderUid" to myUid,
                        "senderName" to safeMyName,
                        "text" to joinLine,
                        "memberUids" to members,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                convRef.update(
                    mapOf(
                        "memberNames" to mapOf(myUid to safeMyName, preview.creatorUid to preview.creatorName),
                        "memberPhotos" to mapOf(
                            myUid to myPhotoUrl?.trim().orEmpty().take(500),
                            preview.creatorUid to preview.creatorPhotoUrl.take(500)
                        ),
                        "lastMessageText" to joinLine.take(500),
                        "lastSenderUid" to myUid,
                        "lastMessageAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            // Deliver a notification to the inviter's phone Notifications page
            sendNotification(
                recipientUid = preview.creatorUid,
                senderUid = myUid,
                senderName = safeMyName,
                type = "CHAT_JOINED",
                title = "$safeMyName joined your chat",
                body = "$safeMyName has joined your chat from your invite link.",
                conversationId = convo.id
            )

            Result.success(convo)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "chatInvites/accept")
            Result.failure(e)
        }
    }

    suspend fun notifyInviteAccepted(
        invite: ChatInvitePreview,
        myName: String,
        conversationId: String
    ) {
        val myUid = auth.currentUser?.uid ?: return
        val safeMyName = sanitizeName(myName)
        runCatching {
            sendNotification(
                recipientUid = invite.creatorUid,
                senderUid = myUid,
                senderName = safeMyName,
                type = "CHAT_JOINED",
                title = "$safeMyName joined your chat",
                body = "$safeMyName joined your chat from your invite link.",
                conversationId = conversationId
            )
        }
    }

    suspend fun startOrGetConversation(
        peerUid: String,
        peerName: String,
        peerPhotoUrl: String?,
        myName: String,
        myPhotoUrl: String?
    ): Result<ChatConversation> {
        return try {
            val myUid = requireUid()
            if (peerUid.isBlank() || peerUid == myUid) {
                return Result.failure(IllegalArgumentException("Choose another person to start a chat."))
            }
            val convId = buildConversationId(myUid, peerUid)
            val convRef = db.collection("chatConversations").document(convId)
            val existing = convRef.get().await()
            val members = listOf(myUid, peerUid).sorted()
            val safeMyName = sanitizeName(myName)
            val safePeerName = sanitizeName(peerName)
            val cleanMyPhoto = myPhotoUrl?.trim().orEmpty().take(500)
            val cleanPeerPhoto = peerPhotoUrl?.trim().orEmpty().take(500)

            if (!existing.exists()) {
                val payload = mapOf(
                    "memberUids" to members,
                    "memberNames" to mapOf(myUid to safeMyName, peerUid to safePeerName),
                    "memberPhotos" to mapOf(myUid to cleanMyPhoto, peerUid to cleanPeerPhoto),
                    "lastMessageText" to "",
                    "lastSenderUid" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "lastMessageAt" to FieldValue.serverTimestamp()
                )
                convRef.set(payload).await()
                val now = System.currentTimeMillis()
                Result.success(
                    ChatConversation(
                        id = convId,
                        memberUids = members,
                        peerUid = peerUid,
                        peerName = safePeerName,
                        peerPhotoUrl = cleanPeerPhoto,
                        lastMessageText = "",
                        lastSenderUid = "",
                        lastMessageAtMs = now,
                        createdAtMs = now
                    )
                )
            } else {
                Result.success(snapshotToConversation(existing, myUid))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "chatConversations/start")
            Result.failure(e)
        }
    }

    fun observeConversations(): Flow<List<ChatConversation>> = flow {
        val myUid = requireUid()
        emitAll(
            db.collection("chatConversations")
                .whereArrayContains("memberUids", myUid)
                .snapshots()
                .map { snap ->
                    snap.documents
                        .map { snapshotToConversation(it, myUid) }
                        .sortedByDescending { it.lastMessageAtMs }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (firestoreError != null && auth.currentUser?.uid == myUid) {
                        handleFirestoreError(firestoreError, OperationType.LIST, "chatConversations")
                    }
                    emit(emptyList())
                }
        )
    }

    fun observeMessages(convId: String): Flow<List<ChatMessage>> = flow {
        val myUid = requireUid()
        emitAll(
            db.collection("chatConversations")
                .document(convId)
                .collection("messages")
                .whereArrayContains("memberUids", myUid)
                .snapshots()
                .map { snap ->
                    val server = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    snap.documents.map { doc ->
                        val createdMs = (doc.getTimestamp("createdAt", server) ?: Timestamp.now()).toDate().time
                        ChatMessage(
                            id = doc.id,
                            senderUid = doc.getString("senderUid").orEmpty(),
                            senderName = doc.getString("senderName").orEmpty(),
                            text = doc.getString("text").orEmpty(),
                            createdAtMs = createdMs
                        )
                    }.sortedBy { it.createdAtMs }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (firestoreError != null && auth.currentUser?.uid == myUid) {
                        handleFirestoreError(firestoreError, OperationType.LIST, "chatConversations/$convId/messages")
                    }
                    emit(emptyList())
                }
        )
    }

    suspend fun sendMessage(
        conversation: ChatConversation,
        text: String,
        myName: String,
        myPhotoUrl: String?
    ): Result<Unit> {
        return try {
            val myUid = requireUid()
            val trimmed = text.trim().take(2000)
            if (trimmed.isEmpty()) return Result.success(Unit)
            val members = conversation.memberUids.ifEmpty { listOf(myUid, conversation.peerUid).sorted() }
            val convRef = db.collection("chatConversations").document(conversation.id)
            val msgRef = convRef.collection("messages").document()

            val msgPayload = mapOf(
                "senderUid" to myUid,
                "senderName" to sanitizeName(myName),
                "text" to trimmed,
                "memberUids" to members,
                "createdAt" to FieldValue.serverTimestamp()
            )
            msgRef.set(msgPayload).await()

            val updatedNames = mapOf(
                myUid to sanitizeName(myName),
                conversation.peerUid to sanitizeName(conversation.peerName)
            )
            val updatedPhotos = mapOf(
                myUid to myPhotoUrl?.trim().orEmpty().take(500),
                conversation.peerUid to conversation.peerPhotoUrl.take(500)
            )
            convRef.update(
                mapOf(
                    "memberNames" to updatedNames,
                    "memberPhotos" to updatedPhotos,
                    "lastMessageText" to trimmed.take(500),
                    "lastSenderUid" to myUid,
                    "lastMessageAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // Deliver message alert to the recipient's Notifications page
            sendNotification(
                recipientUid = conversation.peerUid,
                senderUid = myUid,
                senderName = sanitizeName(myName),
                type = "CHAT_MESSAGE",
                title = "New message from ${sanitizeName(myName)}",
                body = trimmed.take(300),
                conversationId = conversation.id
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "chatConversations/${conversation.id}/messages")
            Result.failure(e)
        }
    }

    suspend fun fetchConversationById(convId: String): Result<ChatConversation> {
        return try {
            val myUid = requireUid()
            val snap = db.collection("chatConversations").document(convId).get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalStateException("Conversation not found."))
            }
            Result.success(snapshotToConversation(snap, myUid))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "chatConversations/$convId")
            Result.failure(e)
        }
    }

    private suspend fun sendNotification(
        recipientUid: String,
        senderUid: String,
        senderName: String,
        type: String,
        title: String,
        body: String,
        conversationId: String
    ) {
        if (recipientUid.isBlank() || recipientUid == senderUid) return
        runCatching {
            val payload = mapOf(
                "recipientUid" to recipientUid.take(128),
                "senderUid" to senderUid.take(128),
                "senderName" to sanitizeName(senderName),
                "type" to type,
                "title" to title.trim().ifBlank { "New alert" }.take(120),
                "body" to body.trim().take(300),
                "conversationId" to conversationId.take(260),
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("appNotifications").document().set(payload).await()
        }.onFailure { err ->
            if (err is CancellationException) throw err
            handleFirestoreError(err, OperationType.CREATE, "appNotifications")
        }
    }

    fun observeNotifications(): Flow<List<AppNotification>> = flow {
        val myUid = requireUid()
        emitAll(
            db.collection("appNotifications")
                .whereEqualTo("recipientUid", myUid)
                .snapshots()
                .map { snap ->
                    val server = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    snap.documents.map { doc ->
                        val createdMs = (doc.getTimestamp("createdAt", server) ?: Timestamp.now()).toDate().time
                        AppNotification(
                            id = doc.id,
                            recipientUid = doc.getString("recipientUid").orEmpty(),
                            senderUid = doc.getString("senderUid").orEmpty(),
                            senderName = doc.getString("senderName").orEmpty().ifBlank { "Friend" },
                            type = doc.getString("type").orEmpty().ifBlank { "CHAT_JOINED" },
                            title = doc.getString("title").orEmpty(),
                            body = doc.getString("body").orEmpty(),
                            conversationId = doc.getString("conversationId").orEmpty(),
                            read = doc.getBoolean("read") ?: false,
                            createdAtMs = createdMs
                        )
                    }.sortedByDescending { it.createdAtMs }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (firestoreError != null && auth.currentUser?.uid == myUid) {
                        handleFirestoreError(firestoreError, OperationType.LIST, "appNotifications")
                    }
                    emit(emptyList())
                }
        )
    }

    suspend fun markNotificationRead(notifId: String): Result<Unit> {
        return try {
            requireUid()
            db.collection("appNotifications").document(notifId)
                .update("read", true)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "appNotifications/$notifId")
            Result.failure(e)
        }
    }

    suspend fun markAllNotificationsRead(notifIds: List<String>): Result<Unit> {
        return try {
            requireUid()
            if (notifIds.isEmpty()) return Result.success(Unit)
            val batch = db.batch()
            notifIds.take(400).forEach { id ->
                batch.update(db.collection("appNotifications").document(id), "read", true)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "appNotifications/markAllRead")
            Result.failure(e)
        }
    }

    suspend fun deleteNotification(notifId: String): Result<Unit> {
        return try {
            requireUid()
            db.collection("appNotifications").document(notifId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "appNotifications/$notifId")
            Result.failure(e)
        }
    }

    private fun snapshotToConversation(doc: DocumentSnapshot, myUid: String): ChatConversation {
        val server = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
        val members = (doc.get("memberUids") as? List<*>)?.filterIsInstance<String>().orEmpty()
        val peerUid = members.firstOrNull { it != myUid }.orEmpty()
        @Suppress("UNCHECKED_CAST")
        val names = doc.get("memberNames") as? Map<String, String> ?: emptyMap()
        @Suppress("UNCHECKED_CAST")
        val photos = doc.get("memberPhotos") as? Map<String, String> ?: emptyMap()
        val lastAtMs = (doc.getTimestamp("lastMessageAt", server) ?: Timestamp.now()).toDate().time
        val createdAtMs = (doc.getTimestamp("createdAt", server) ?: Timestamp.now()).toDate().time
        return ChatConversation(
            id = doc.id,
            memberUids = members,
            peerUid = peerUid,
            peerName = names[peerUid].orEmpty().ifBlank { "Friend" },
            peerPhotoUrl = photos[peerUid].orEmpty(),
            lastMessageText = doc.getString("lastMessageText").orEmpty(),
            lastSenderUid = doc.getString("lastSenderUid").orEmpty(),
            lastMessageAtMs = lastAtMs,
            createdAtMs = createdAtMs
        )
    }

    companion object {
        const val INVITE_HOST = "ais-pre-4v53a6e4fs7uhxypkeaxv6-743237809333.asia-southeast1.run.app"
        const val INVITE_BASE_URL = "https://$INVITE_HOST/chat/"

        private val INVITE_URL_REGEX = Regex(
            """(?:ticketmemories://chat/|https?://[^/\s]+/chat/|[A-Za-z0-9.\-]+\.[A-Za-z]{2,}/chat/|/chat/|[?&](?:invite|code)=)([A-Za-z0-9_\-]{6,24})""",
            RegexOption.IGNORE_CASE
        )

        fun buildConversationId(uidA: String, uidB: String): String {
            val pair = listOf(uidA.trim(), uidB.trim()).sorted()
            return "${pair[0]}_${pair[1]}"
        }

        private const val BASE62 = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz"

        /**
         * Derives a permanent, globally unique 14-char invite code for each Firebase UID
         * (83+ bits of entropy from SHA-256) so every user gets their own instant personal link
         * that never changes and never collides with any other user's link.
         */
        fun buildPersonalInviteCode(uid: String): String {
            val clean = uid.trim()
            if (clean.isEmpty()) return ""
            val digest = MessageDigest.getInstance("SHA-256")
                .digest("tm_invite_v1:$clean".toByteArray(Charsets.UTF_8))
            var value = BigInteger(1, digest.copyOfRange(0, 12))
            val base = BigInteger.valueOf(62)
            val chars = StringBuilder()
            while (value > BigInteger.ZERO && chars.length < 14) {
                val divRem = value.divideAndRemainder(base)
                chars.append(BASE62[divRem[1].toInt()])
                value = divRem[0]
            }
            while (chars.length < 14) {
                chars.append('0')
            }
            return chars.reverse().toString()
        }

        fun buildPersonalInviteLink(uid: String): String {
            val code = buildPersonalInviteCode(uid)
            return if (code.isEmpty()) "" else buildAppSchemeInviteLink(code)
        }

        fun buildInviteDeepLink(inviteCode: String): String = "$INVITE_BASE_URL$inviteCode"

        fun buildAppSchemeInviteLink(inviteCode: String): String = "ticketmemories://chat/$inviteCode"

        fun buildInviteShareText(inviteLink: String): String {
            val code = extractInviteCode(inviteLink)
            val directLink = if (!code.isNullOrBlank()) buildAppSchemeInviteLink(code) else inviteLink
            return if (!code.isNullOrBlank()) {
                "Add me on Ticket Memories to chat:\n$directLink\n\nCode (paste in Inbox → Invite):\n$code"
            } else {
                "Add me on Ticket Memories to chat:\n$directLink"
            }
        }

        fun extractInviteCodeFromText(raw: String): String? {
            if (raw.isBlank()) return null
            val match = INVITE_URL_REGEX.find(raw)?.groupValues?.getOrNull(1)
            return match?.takeIf { code ->
                code.length in 6..24 && code.all { it.isLetterOrDigit() || it == '_' || it == '-' }
            }
        }

        fun extractInviteCode(raw: String): String? {
            val trimmed = raw.trim().trimEnd('.', ',', '!', '?', ')', ']', '"', '\'')
            if (trimmed.isEmpty()) return null
            extractInviteCodeFromText(trimmed)?.let { return it }
            val cleaned = trimmed.filter { it.isLetterOrDigit() || it == '_' || it == '-' }
            return cleaned.takeIf { it.length in 6..24 && it == trimmed }
        }
    }
}
