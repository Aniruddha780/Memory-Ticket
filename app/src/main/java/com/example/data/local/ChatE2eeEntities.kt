package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "e2ee_meta")
data class E2eeMetaEntity(
    @PrimaryKey val ownerUid: String,
    val deviceId: Int,
    val registrationId: Int,
    val activeSignedPreKeyId: Int,
    val activeKyberPreKeyId: Int,
    val nextPreKeyId: Int,
    val lastKeyRotationMs: Long,
    val keyBundlePublished: Boolean = false
)

@Entity(tableName = "e2ee_identities", primaryKeys = ["ownerUid", "remoteAddressName", "remoteDeviceId"])
data class E2eeIdentityEntity(
    val ownerUid: String,
    val remoteAddressName: String,
    val remoteDeviceId: Int,
    val encryptedKeyBytes: ByteArray,
    val isSelf: Boolean = false,
    val isVerified: Boolean = false,
    val identityChanged: Boolean = false,
    val updatedAtMs: Long = 0L
)

@Entity(tableName = "e2ee_prekeys", primaryKeys = ["ownerUid", "preKeyId"])
data class E2eePreKeyEntity(
    val ownerUid: String,
    val preKeyId: Int,
    val encryptedRecord: ByteArray,
    val createdAtMs: Long
)

@Entity(tableName = "e2ee_signed_prekeys", primaryKeys = ["ownerUid", "signedPreKeyId"])
data class E2eeSignedPreKeyEntity(
    val ownerUid: String,
    val signedPreKeyId: Int,
    val encryptedRecord: ByteArray,
    val createdAtMs: Long
)

@Entity(tableName = "e2ee_kyber_prekeys", primaryKeys = ["ownerUid", "kyberPreKeyId"])
data class E2eeKyberPreKeyEntity(
    val ownerUid: String,
    val kyberPreKeyId: Int,
    val encryptedRecord: ByteArray,
    val isUsed: Boolean = false,
    val createdAtMs: Long
)

@Entity(tableName = "e2ee_sessions", primaryKeys = ["ownerUid", "remoteAddressName", "remoteDeviceId"])
data class E2eeSessionEntity(
    val ownerUid: String,
    val remoteAddressName: String,
    val remoteDeviceId: Int,
    val encryptedRecord: ByteArray,
    val updatedAtMs: Long
)

@Entity(tableName = "e2ee_sender_keys", primaryKeys = ["ownerUid", "senderName", "senderDeviceId", "distributionId"])
data class E2eeSenderKeyEntity(
    val ownerUid: String,
    val senderName: String,
    val senderDeviceId: Int,
    val distributionId: String,
    val encryptedRecord: ByteArray,
    val updatedAtMs: Long
)

@Entity(
    tableName = "chat_conversations_local",
    indices = [Index(value = ["ownerUid", "lastMessageAtMs"])]
)
data class LocalConversationEntity(
    @PrimaryKey val id: String,
    val ownerUid: String,
    val isGroup: Boolean = false,
    val title: String = "Friend",
    val peerUid: String = "",
    val peerPhotoUrl: String = "",
    val memberUidsCsv: String = "",
    val adminUidsCsv: String = "",
    val memberNamesJson: String = "{}",
    val distributionId: String = "",
    val lastMessagePreview: String = "",
    val lastMessageSenderUid: String = "",
    val lastMessageAtMs: Long = 0L,
    val unreadCount: Int = 0,
    val disappearingSeconds: Long = 0L,
    val isBlocked: Boolean = false,
    val isMuted: Boolean = false,
    val isVerified: Boolean = false,
    val identityChanged: Boolean = false,
    val peerOnline: Boolean = false,
    val peerLastSeenMs: Long = 0L,
    val typingUserName: String = "",
    val typingUpdatedMs: Long = 0L,
    val createdAtMs: Long = 0L
)

@Entity(
    tableName = "chat_messages_local",
    indices = [
        Index(value = ["ownerUid", "conversationId", "createdAtMs"]),
        Index(value = ["expiresAtMs"])
    ]
)
data class LocalMessageEntity(
    @PrimaryKey val id: String,
    val ownerUid: String,
    val conversationId: String,
    val senderUid: String,
    val senderName: String = "",
    val senderDeviceId: Int = 1,
    val messageType: String = "TEXT", // TEXT, IMAGE, TICKET, SYSTEM
    val bodyText: String = "",
    val replyToMessageId: String? = null,
    val replyPreviewText: String? = null,
    val reactionsJson: String = "{}",
    val localMediaPath: String? = null,
    val ticketJson: String? = null,
    val deliveryStatus: String = "QUEUED", // QUEUED, SENT, DELIVERED, READ, FAILED
    val isEdited: Boolean = false,
    val isDeleted: Boolean = false,
    val expiresAtMs: Long? = null,
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L
)

@Entity(
    tableName = "chat_outbox",
    indices = [Index(value = ["ownerUid", "nextRetryAtMs"])]
)
data class OutboxEnvelopeEntity(
    @PrimaryKey val envelopeId: String,
    val ownerUid: String,
    val localMessageId: String,
    val conversationId: String,
    val recipientUid: String,
    val recipientDeviceId: Int,
    val envelopeKind: String, // SIGNAL_PREKEY, SIGNAL_MSG, GROUP_SENDER_KEY, GROUP_MSG, DELIVERY_ACK, READ_ACK, EDIT, DELETE, REACTION
    val ciphertextBase64: String,
    val attachmentId: String? = null,
    val memberUidsCsv: String = "",
    val notifyGeneric: Boolean = false,
    val notifyKind: String = "CHAT_MESSAGE",
    val retryCount: Int = 0,
    val nextRetryAtMs: Long = 0L,
    val lastError: String? = null,
    val createdAtMs: Long = 0L
)

@Entity(tableName = "chat_processed_receipts")
data class ProcessedReceiptEntity(
    @PrimaryKey val envelopeId: String,
    val ownerUid: String,
    val processedAtMs: Long
)
