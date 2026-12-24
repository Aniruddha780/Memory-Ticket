package com.example.data.chat

import org.json.JSONArray
import org.json.JSONObject

/**
 * Public-only cryptographic prekey bundle published to Firestore under
 * /userKeyBundles/{userId}/devices/{deviceId}.
 *
 * ZERO private keys are ever included in this object.
 */
data class PublicDeviceKeyBundle(
    val userId: String,
    val deviceId: Int,
    val registrationId: Int,
    val identityKeyBase64: String,
    val signedPreKeyId: Int,
    val signedPreKeyBase64: String,
    val signedPreKeySigBase64: String,
    val kyberPreKeyId: Int,
    val kyberPreKeyBase64: String,
    val kyberPreKeySigBase64: String,
    val displayName: String = "",
    val photoUrl: String = "",
    val online: Boolean = false,
    val lastSeenMs: Long = 0L,
    val updatedAtMs: Long = 0L
)

data class PublicOneTimePreKey(
    val preKeyId: Int,
    val publicKeyBase64: String
)

data class E2eeConversationDoc(
    val id: String,
    val isGroup: Boolean = false,
    val title: String = "",
    val memberUids: List<String> = emptyList(),
    val adminUids: List<String> = emptyList(),
    val memberNames: Map<String, String> = emptyMap(),
    val distributionId: String = "",
    val disappearingSeconds: Long = 0L,
    val typingUid: String = "",
    val typingName: String = "",
    val typingAtMs: Long = 0L,
    val lastActivityMs: Long = 0L,
    val createdBy: String = "",
    val createdAtMs: Long = 0L
)

data class PendingEnvelopeDoc(
    val envelopeId: String,
    val conversationId: String,
    val senderUid: String,
    val senderDeviceId: Int,
    val recipientUid: String,
    val recipientDeviceId: Int,
    val envelopeKind: String,
    val ciphertextBase64: String,
    val attachmentId: String? = null,
    val expiresAtMs: Long = 0L,
    val createdAtMs: Long = 0L
)

data class EncryptedAttachmentDoc(
    val attachmentId: String,
    val senderUid: String,
    val pendingUids: List<String>,
    val ciphertextBase64: String,
    val sha256Hex: String,
    val byteLength: Int
)

/**
 * Ticket snapshot serialized INSIDE the Signal-encrypted message payload so shared memory
 * tickets never leak plaintext titles, notes, or locations to Firestore.
 */
data class SharedTicketSnapshot(
    val ticketId: String,
    val title: String,
    val subtitle: String = "",
    val dateLabel: String = "",
    val location: String = "",
    val themeName: String = "CLASSIC",
    val categoryName: String = "MEMORY",
    val unlockCode: String = ""
) {
    fun toJson(): String = JSONObject()
        .put("ticketId", ticketId)
        .put("title", title)
        .put("subtitle", subtitle)
        .put("dateLabel", dateLabel)
        .put("location", location)
        .put("themeName", themeName)
        .put("categoryName", categoryName)
        .put("unlockCode", unlockCode)
        .toString()

    companion object {
        fun fromJson(raw: String?): SharedTicketSnapshot? {
            if (raw.isNullOrBlank()) return null
            return runCatching {
                val obj = JSONObject(raw)
                SharedTicketSnapshot(
                    ticketId = obj.optString("ticketId"),
                    title = obj.optString("title", "Memory Ticket"),
                    subtitle = obj.optString("subtitle"),
                    dateLabel = obj.optString("dateLabel"),
                    location = obj.optString("location"),
                    themeName = obj.optString("themeName", "CLASSIC"),
                    categoryName = obj.optString("categoryName", "MEMORY"),
                    unlockCode = obj.optString("unlockCode")
                )
            }.getOrNull()
        }
    }
}

/**
 * Application-layer wire payload carried strictly INSIDE Signal Protocol ciphertext.
 * The server never sees any of these fields.
 */
data class E2eePayload(
    val kind: String, // TEXT, IMAGE, TICKET, EDIT, DELETE, REACTION, DELIVERY_ACK, READ_ACK, DISAPPEARING_TIMER, GROUP_META, SENDER_KEY_DIST
    val messageId: String,
    val conversationId: String,
    val senderName: String = "",
    val text: String = "",
    val replyToId: String? = null,
    val replyPreview: String? = null,
    val targetMessageId: String? = null,
    val reactionEmoji: String? = null,
    val reactionRemove: Boolean = false,
    val attachmentId: String? = null,
    val attachmentKeyBase64: String? = null,
    val attachmentIvBase64: String? = null,
    val attachmentSha256Hex: String? = null,
    val ticketJson: String? = null,
    val disappearingSeconds: Long? = null,
    val groupTitle: String? = null,
    val groupMembers: Map<String, String>? = null,
    val distributionId: String? = null,
    val senderKeyDistBase64: String? = null,
    val timestampMs: Long = System.currentTimeMillis()
) {
    fun toJsonString(): String {
        val obj = JSONObject()
            .put("kind", kind)
            .put("messageId", messageId)
            .put("conversationId", conversationId)
            .put("senderName", senderName)
            .put("text", text)
            .put("timestampMs", timestampMs)
        replyToId?.let { obj.put("replyToId", it) }
        replyPreview?.let { obj.put("replyPreview", it) }
        targetMessageId?.let { obj.put("targetMessageId", it) }
        reactionEmoji?.let { obj.put("reactionEmoji", it) }
        if (reactionRemove) obj.put("reactionRemove", true)
        attachmentId?.let { obj.put("attachmentId", it) }
        attachmentKeyBase64?.let { obj.put("attachmentKeyBase64", it) }
        attachmentIvBase64?.let { obj.put("attachmentIvBase64", it) }
        attachmentSha256Hex?.let { obj.put("attachmentSha256Hex", it) }
        ticketJson?.let { obj.put("ticketJson", it) }
        disappearingSeconds?.let { obj.put("disappearingSeconds", it) }
        groupTitle?.let { obj.put("groupTitle", it) }
        if (!groupMembers.isNullOrEmpty()) {
            val membersObj = JSONObject()
            groupMembers.forEach { (k, v) -> membersObj.put(k, v) }
            obj.put("groupMembers", membersObj)
        }
        distributionId?.let { obj.put("distributionId", it) }
        senderKeyDistBase64?.let { obj.put("senderKeyDistBase64", it) }
        return obj.toString()
    }

    companion object {
        fun fromJsonString(raw: String): E2eePayload {
            val obj = JSONObject(raw)
            val members = if (obj.has("groupMembers") && !obj.isNull("groupMembers")) {
                val mObj = obj.getJSONObject("groupMembers")
                buildMap<String, String> {
                    val it = mObj.keys()
                    while (it.hasNext()) {
                        val k = it.next()
                        put(k, mObj.optString(k, ""))
                    }
                }
            } else null

            return E2eePayload(
                kind = obj.getString("kind"),
                messageId = obj.getString("messageId"),
                conversationId = obj.getString("conversationId"),
                senderName = obj.optString("senderName", ""),
                text = obj.optString("text", ""),
                replyToId = obj.optNullableString("replyToId"),
                replyPreview = obj.optNullableString("replyPreview"),
                targetMessageId = obj.optNullableString("targetMessageId"),
                reactionEmoji = obj.optNullableString("reactionEmoji"),
                reactionRemove = obj.optBoolean("reactionRemove", false),
                attachmentId = obj.optNullableString("attachmentId"),
                attachmentKeyBase64 = obj.optNullableString("attachmentKeyBase64"),
                attachmentIvBase64 = obj.optNullableString("attachmentIvBase64"),
                attachmentSha256Hex = obj.optNullableString("attachmentSha256Hex"),
                ticketJson = obj.optNullableString("ticketJson"),
                disappearingSeconds = if (obj.has("disappearingSeconds") && !obj.isNull("disappearingSeconds")) obj.getLong("disappearingSeconds") else null,
                groupTitle = obj.optNullableString("groupTitle"),
                groupMembers = members,
                distributionId = obj.optNullableString("distributionId"),
                senderKeyDistBase64 = obj.optNullableString("senderKeyDistBase64"),
                timestampMs = obj.optLong("timestampMs", System.currentTimeMillis())
            )
        }

        private fun JSONObject.optNullableString(key: String): String? =
            if (has(key) && !isNull(key)) optString(key).takeIf { it.isNotEmpty() } else null
    }
}

object EnvelopeKinds {
    const val SIGNAL_PREKEY = "SIGNAL_PREKEY"
    const val SIGNAL_MSG = "SIGNAL_MSG"
    const val GROUP_SENDER_KEY = "GROUP_SENDER_KEY"
    const val GROUP_MSG = "GROUP_MSG"
    const val DELIVERY_ACK = "DELIVERY_ACK"
    const val READ_ACK = "READ_ACK"
    const val EDIT = "EDIT"
    const val DELETE = "DELETE"
    const val REACTION = "REACTION"
}

object PayloadKinds {
    const val TEXT = "TEXT"
    const val IMAGE = "IMAGE"
    const val TICKET = "TICKET"
    const val EDIT = "EDIT"
    const val DELETE = "DELETE"
    const val REACTION = "REACTION"
    const val DELIVERY_ACK = "DELIVERY_ACK"
    const val READ_ACK = "READ_ACK"
    const val DISAPPEARING_TIMER = "DISAPPEARING_TIMER"
    const val GROUP_META = "GROUP_META"
    const val SENDER_KEY_DIST = "SENDER_KEY_DIST"
}

object DeliveryStatuses {
    const val QUEUED = "QUEUED"
    const val SENT = "SENT"
    const val DELIVERED = "DELIVERY_CONFIRMED"
    const val DELIVERED_SHORT = "DELIVERED"
    const val READ = "READ"
    const val FAILED = "FAILED"
}

/**
 * Helper to encode/decode message reactions map (`emoji -> List<uid>`) in Room.
 */
object ReactionsCodec {
    fun decode(json: String?): Map<String, List<String>> {
        if (json.isNullOrBlank() || json == "{}") return emptyMap()
        return runCatching {
            val obj = JSONObject(json)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val emoji = keys.next()
                    val arr = obj.optJSONArray(emoji) ?: JSONArray()
                    val uids = (0 until arr.length()).mapNotNull { arr.optString(it).takeIf(String::isNotEmpty) }
                    if (uids.isNotEmpty()) put(emoji, uids)
                }
            }
        }.getOrDefault(emptyMap())
    }

    fun toggle(existingJson: String?, emoji: String, uid: String, remove: Boolean? = null): Pair<String, Boolean> {
        val mutable = decode(existingJson).mapValues { it.value.toMutableList() }.toMutableMap()
        val list = mutable.getOrPut(emoji) { mutableListOf() }
        val shouldRemove = remove ?: list.contains(uid)
        if (shouldRemove) {
            list.remove(uid)
            if (list.isEmpty()) mutable.remove(emoji)
        } else if (!list.contains(uid)) {
            list.add(uid)
        }
        val out = JSONObject()
        mutable.forEach { (k, v) -> out.put(k, JSONArray(v)) }
        return out.toString() to shouldRemove
    }
}

object MemberNamesCodec {
    fun encode(map: Map<String, String>): String {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        return obj.toString()
    }

    fun decode(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank() || raw == "{}") return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                val it = obj.keys()
                while (it.hasNext()) {
                    val k = it.next()
                    put(k, obj.optString(k, ""))
                }
            }
        }.getOrDefault(emptyMap())
    }
}

data class SafetyNumberInfo(
    val peerUid: String,
    val peerName: String,
    val formatted60Digits: String,
    val isVerified: Boolean,
    val identityChanged: Boolean
)

data class DirectoryUser(
    val userId: String,
    val displayName: String,
    val photoUrl: String = "",
    val phoneHash: String = "",
    val online: Boolean = false,
    val lastSeenMs: Long = 0L,
    val hasKeyBundle: Boolean = false
)
