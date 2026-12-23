package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatE2eeDao {

    // --- E2EE Meta ---
    @Query("SELECT * FROM e2ee_meta WHERE ownerUid = :ownerUid LIMIT 1")
    suspend fun getMeta(ownerUid: String): E2eeMetaEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMeta(meta: E2eeMetaEntity)

    // --- Identity Keys ---
    @Query("SELECT * FROM e2ee_identities WHERE ownerUid = :ownerUid AND remoteAddressName = :name AND remoteDeviceId = :deviceId LIMIT 1")
    suspend fun getIdentity(ownerUid: String, name: String, deviceId: Int): E2eeIdentityEntity?

    @Query("SELECT * FROM e2ee_identities WHERE ownerUid = :ownerUid AND remoteAddressName = :name AND isSelf = 0")
    suspend fun getPeerIdentities(ownerUid: String, name: String): List<E2eeIdentityEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertIdentity(entity: E2eeIdentityEntity)

    @Query("UPDATE e2ee_identities SET isVerified = :verified, identityChanged = 0, updatedAtMs = :now WHERE ownerUid = :ownerUid AND remoteAddressName = :remoteUid AND isSelf = 0")
    suspend fun setPeerVerified(ownerUid: String, remoteUid: String, verified: Boolean, now: Long)

    // --- One-time PreKeys ---
    @Query("SELECT * FROM e2ee_prekeys WHERE ownerUid = :ownerUid AND preKeyId = :preKeyId LIMIT 1")
    suspend fun getPreKey(ownerUid: String, preKeyId: Int): E2eePreKeyEntity?

    @Query("SELECT COUNT(*) FROM e2ee_prekeys WHERE ownerUid = :ownerUid")
    suspend fun countPreKeys(ownerUid: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPreKey(entity: E2eePreKeyEntity)

    @Query("DELETE FROM e2ee_prekeys WHERE ownerUid = :ownerUid AND preKeyId = :preKeyId")
    suspend fun deletePreKey(ownerUid: String, preKeyId: Int)

    // --- Signed PreKeys ---
    @Query("SELECT * FROM e2ee_signed_prekeys WHERE ownerUid = :ownerUid AND signedPreKeyId = :id LIMIT 1")
    suspend fun getSignedPreKey(ownerUid: String, id: Int): E2eeSignedPreKeyEntity?

    @Query("SELECT * FROM e2ee_signed_prekeys WHERE ownerUid = :ownerUid ORDER BY createdAtMs DESC")
    suspend fun getAllSignedPreKeys(ownerUid: String): List<E2eeSignedPreKeyEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSignedPreKey(entity: E2eeSignedPreKeyEntity)

    @Query("DELETE FROM e2ee_signed_prekeys WHERE ownerUid = :ownerUid AND signedPreKeyId = :id")
    suspend fun deleteSignedPreKey(ownerUid: String, id: Int)

    // --- Kyber Post-Quantum PreKeys ---
    @Query("SELECT * FROM e2ee_kyber_prekeys WHERE ownerUid = :ownerUid AND kyberPreKeyId = :id LIMIT 1")
    suspend fun getKyberPreKey(ownerUid: String, id: Int): E2eeKyberPreKeyEntity?

    @Query("SELECT * FROM e2ee_kyber_prekeys WHERE ownerUid = :ownerUid ORDER BY createdAtMs DESC")
    suspend fun getAllKyberPreKeys(ownerUid: String): List<E2eeKyberPreKeyEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertKyberPreKey(entity: E2eeKyberPreKeyEntity)

    @Query("UPDATE e2ee_kyber_prekeys SET isUsed = 1 WHERE ownerUid = :ownerUid AND kyberPreKeyId = :id")
    suspend fun markKyberPreKeyUsed(ownerUid: String, id: Int)

    // --- Double Ratchet Sessions ---
    @Query("SELECT * FROM e2ee_sessions WHERE ownerUid = :ownerUid AND remoteAddressName = :name AND remoteDeviceId = :deviceId LIMIT 1")
    suspend fun getSession(ownerUid: String, name: String, deviceId: Int): E2eeSessionEntity?

    @Query("SELECT remoteDeviceId FROM e2ee_sessions WHERE ownerUid = :ownerUid AND remoteAddressName = :name AND remoteDeviceId != 1")
    suspend fun getSubDeviceSessionIds(ownerUid: String, name: String): List<Int>

    @Query("SELECT * FROM e2ee_sessions WHERE ownerUid = :ownerUid")
    suspend fun getAllSessions(ownerUid: String): List<E2eeSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSession(entity: E2eeSessionEntity)

    @Query("DELETE FROM e2ee_sessions WHERE ownerUid = :ownerUid AND remoteAddressName = :name AND remoteDeviceId = :deviceId")
    suspend fun deleteSession(ownerUid: String, name: String, deviceId: Int)

    @Query("DELETE FROM e2ee_sessions WHERE ownerUid = :ownerUid AND remoteAddressName = :name")
    suspend fun deleteAllSessionsForName(ownerUid: String, name: String)

    // --- Group Sender Keys ---
    @Query("SELECT * FROM e2ee_sender_keys WHERE ownerUid = :ownerUid AND senderName = :senderName AND senderDeviceId = :deviceId AND distributionId = :distributionId LIMIT 1")
    suspend fun getSenderKey(ownerUid: String, senderName: String, deviceId: Int, distributionId: String): E2eeSenderKeyEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSenderKey(entity: E2eeSenderKeyEntity)

    // --- Local Conversations ---
    @Query("SELECT * FROM chat_conversations_local WHERE ownerUid = :ownerUid ORDER BY lastMessageAtMs DESC")
    fun observeConversations(ownerUid: String): Flow<List<LocalConversationEntity>>

    @Query("SELECT * FROM chat_conversations_local WHERE id = :convId AND ownerUid = :ownerUid LIMIT 1")
    fun observeConversation(ownerUid: String, convId: String): Flow<LocalConversationEntity?>

    @Query("SELECT * FROM chat_conversations_local WHERE id = :convId AND ownerUid = :ownerUid LIMIT 1")
    suspend fun getConversation(ownerUid: String, convId: String): LocalConversationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConversation(conversation: LocalConversationEntity)

    @Query("UPDATE chat_conversations_local SET unreadCount = 0 WHERE ownerUid = :ownerUid AND id = :convId")
    suspend fun clearUnreadCount(ownerUid: String, convId: String)

    @Query("UPDATE chat_conversations_local SET unreadCount = unreadCount + 1 WHERE ownerUid = :ownerUid AND id = :convId")
    suspend fun incrementUnreadCount(ownerUid: String, convId: String)

    @Query("UPDATE chat_conversations_local SET lastMessagePreview = :preview, lastMessageSenderUid = :senderUid, lastMessageAtMs = :atMs WHERE ownerUid = :ownerUid AND id = :convId")
    suspend fun updateConversationPreview(ownerUid: String, convId: String, preview: String, senderUid: String, atMs: Long)

    @Query("UPDATE chat_conversations_local SET isBlocked = :blocked WHERE ownerUid = :ownerUid AND peerUid = :peerUid AND isGroup = 0")
    suspend fun setPeerBlocked(ownerUid: String, peerUid: String, blocked: Boolean)

    @Query("UPDATE chat_conversations_local SET disappearingSeconds = :seconds WHERE ownerUid = :ownerUid AND id = :convId")
    suspend fun setDisappearingSeconds(ownerUid: String, convId: String, seconds: Long)

    @Query("UPDATE chat_conversations_local SET isVerified = :verified, identityChanged = 0 WHERE ownerUid = :ownerUid AND id = :convId")
    suspend fun setConversationVerified(ownerUid: String, convId: String, verified: Boolean)

    @Query("UPDATE chat_conversations_local SET identityChanged = 1, isVerified = 0 WHERE ownerUid = :ownerUid AND peerUid = :peerUid AND isGroup = 0")
    suspend fun markConversationIdentityChanged(ownerUid: String, peerUid: String)

    @Query("UPDATE chat_conversations_local SET peerOnline = :online, peerLastSeenMs = :lastSeenMs WHERE ownerUid = :ownerUid AND peerUid = :peerUid AND isGroup = 0")
    suspend fun updatePeerPresence(ownerUid: String, peerUid: String, online: Boolean, lastSeenMs: Long)

    @Query("UPDATE chat_conversations_local SET typingUserName = :typingName, typingUpdatedMs = :atMs WHERE ownerUid = :ownerUid AND id = :convId")
    suspend fun updateTypingIndicator(ownerUid: String, convId: String, typingName: String, atMs: Long)

    @Query("DELETE FROM chat_conversations_local WHERE ownerUid = :ownerUid AND id = :convId")
    suspend fun deleteConversation(ownerUid: String, convId: String)

    // --- Local Messages (Paginated + Searchable) ---
    @Query(
        """
        SELECT * FROM (
            SELECT * FROM chat_messages_local
            WHERE ownerUid = :ownerUid AND conversationId = :convId
            ORDER BY createdAtMs DESC
            LIMIT :limit
        ) ORDER BY createdAtMs ASC
        """
    )
    fun observeLatestMessages(ownerUid: String, convId: String, limit: Int): Flow<List<LocalMessageEntity>>

    @Query("SELECT COUNT(*) FROM chat_messages_local WHERE ownerUid = :ownerUid AND conversationId = :convId")
    fun observeMessageCount(ownerUid: String, convId: String): Flow<Int>

    @Query("SELECT * FROM chat_messages_local WHERE ownerUid = :ownerUid AND conversationId = :convId AND isDeleted = 0 AND bodyText LIKE '%' || :query || '%' ORDER BY createdAtMs DESC LIMIT 50")
    suspend fun searchMessagesInConversation(ownerUid: String, convId: String, query: String): List<LocalMessageEntity>

    @Query("SELECT * FROM chat_messages_local WHERE ownerUid = :ownerUid AND id = :msgId LIMIT 1")
    suspend fun getMessageById(ownerUid: String, msgId: String): LocalMessageEntity?

    @Query("SELECT * FROM chat_messages_local WHERE ownerUid = :ownerUid AND conversationId = :convId AND senderUid != :ownerUid AND deliveryStatus != 'READ' AND isDeleted = 0")
    suspend fun getUnreadIncomingMessages(ownerUid: String, convId: String): List<LocalMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessage(message: LocalMessageEntity)

    @Query("UPDATE chat_messages_local SET deliveryStatus = :status, updatedAtMs = :now WHERE ownerUid = :ownerUid AND id = :msgId AND deliveryStatus != 'READ'")
    suspend fun updateMessageStatus(ownerUid: String, msgId: String, status: String, now: Long)

    @Query("UPDATE chat_messages_local SET bodyText = :newText, isEdited = 1, updatedAtMs = :now WHERE ownerUid = :ownerUid AND id = :msgId")
    suspend fun editMessage(ownerUid: String, msgId: String, newText: String, now: Long)

    @Query("UPDATE chat_messages_local SET bodyText = '', localMediaPath = NULL, ticketJson = NULL, isDeleted = 1, updatedAtMs = :now WHERE ownerUid = :ownerUid AND id = :msgId")
    suspend fun softDeleteMessage(ownerUid: String, msgId: String, now: Long)

    @Query("UPDATE chat_messages_local SET reactionsJson = :reactionsJson, updatedAtMs = :now WHERE ownerUid = :ownerUid AND id = :msgId")
    suspend fun updateMessageReactions(ownerUid: String, msgId: String, reactionsJson: String, now: Long)

    @Query("SELECT localMediaPath FROM chat_messages_local WHERE ownerUid = :ownerUid AND expiresAtMs IS NOT NULL AND expiresAtMs <= :nowMs AND localMediaPath IS NOT NULL")
    suspend fun getExpiredMediaPaths(ownerUid: String, nowMs: Long): List<String>

    @Query("DELETE FROM chat_messages_local WHERE ownerUid = :ownerUid AND expiresAtMs IS NOT NULL AND expiresAtMs <= :nowMs")
    suspend fun deleteExpiredMessages(ownerUid: String, nowMs: Long): Int

    @Query("DELETE FROM chat_messages_local WHERE ownerUid = :ownerUid AND conversationId = :convId")
    suspend fun deleteAllMessagesInConversation(ownerUid: String, convId: String)

    // --- Replay & Duplicate Protection ---
    @Query("SELECT EXISTS(SELECT 1 FROM chat_processed_receipts WHERE envelopeId = :envelopeId AND ownerUid = :ownerUid)")
    suspend fun hasProcessedEnvelope(ownerUid: String, envelopeId: String): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun markEnvelopeProcessed(receipt: ProcessedReceiptEntity)

    @Query("DELETE FROM chat_processed_receipts WHERE ownerUid = :ownerUid AND processedAtMs < :cutoffMs")
    suspend fun pruneOldReceipts(ownerUid: String, cutoffMs: Long)

    // --- Offline Retry Outbox ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueueOutbox(envelope: OutboxEnvelopeEntity)

    @Query("SELECT * FROM chat_outbox WHERE ownerUid = :ownerUid AND nextRetryAtMs <= :nowMs ORDER BY createdAtMs ASC LIMIT 25")
    suspend fun getPendingOutbox(ownerUid: String, nowMs: Long): List<OutboxEnvelopeEntity>

    @Query("SELECT COUNT(*) FROM chat_outbox WHERE ownerUid = :ownerUid AND envelopeKind NOT IN ('DELIVERY_ACK', 'READ_ACK')")
    fun observePendingOutgoingCount(ownerUid: String): Flow<Int>

    @Query("UPDATE chat_outbox SET retryCount = retryCount + 1, nextRetryAtMs = :nextRetryAtMs, lastError = :error WHERE envelopeId = :envelopeId")
    suspend fun markOutboxRetry(envelopeId: String, nextRetryAtMs: Long, error: String?)

    @Query("DELETE FROM chat_outbox WHERE envelopeId = :envelopeId")
    suspend fun deleteOutbox(envelopeId: String)

    // --- Atomic commit helper for incoming message + replay receipt ---
    @Transaction
    suspend fun commitIncomingMessageAtomically(
        envelopeId: String,
        ownerUid: String,
        message: LocalMessageEntity,
        previewText: String,
        incrementUnread: Boolean,
        nowMs: Long
    ): Boolean {
        if (hasProcessedEnvelope(ownerUid, envelopeId)) return false
        markEnvelopeProcessed(ProcessedReceiptEntity(envelopeId, ownerUid, nowMs))
        upsertMessage(message)
        updateConversationPreview(
            ownerUid = ownerUid,
            convId = message.conversationId,
            preview = previewText,
            senderUid = message.senderUid,
            atMs = message.createdAtMs
        )
        if (incrementUnread) {
            incrementUnreadCount(ownerUid, message.conversationId)
        }
        return true
    }

    // --- Wipe all E2EE keys/chat data for an account on explicit reset ---
    @Query("DELETE FROM e2ee_meta WHERE ownerUid = :ownerUid")
    suspend fun wipeMeta(ownerUid: String)

    @Query("DELETE FROM e2ee_identities WHERE ownerUid = :ownerUid")
    suspend fun wipeIdentities(ownerUid: String)

    @Query("DELETE FROM e2ee_prekeys WHERE ownerUid = :ownerUid")
    suspend fun wipePreKeys(ownerUid: String)

    @Query("DELETE FROM e2ee_signed_prekeys WHERE ownerUid = :ownerUid")
    suspend fun wipeSignedPreKeys(ownerUid: String)

    @Query("DELETE FROM e2ee_kyber_prekeys WHERE ownerUid = :ownerUid")
    suspend fun wipeKyberPreKeys(ownerUid: String)

    @Query("DELETE FROM e2ee_sessions WHERE ownerUid = :ownerUid")
    suspend fun wipeSessions(ownerUid: String)

    @Query("DELETE FROM e2ee_sender_keys WHERE ownerUid = :ownerUid")
    suspend fun wipeSenderKeys(ownerUid: String)

    @Transaction
    suspend fun wipeKeysForOwner(ownerUid: String) {
        wipeMeta(ownerUid)
        wipeIdentities(ownerUid)
        wipePreKeys(ownerUid)
        wipeSignedPreKeys(ownerUid)
        wipeKyberPreKeys(ownerUid)
        wipeSessions(ownerUid)
        wipeSenderKeys(ownerUid)
    }

    // --- Export helpers for encrypted local backup ---
    @Query("SELECT * FROM e2ee_identities WHERE ownerUid = :ownerUid")
    suspend fun getAllIdentitiesForOwner(ownerUid: String): List<E2eeIdentityEntity>

    @Query("SELECT * FROM e2ee_prekeys WHERE ownerUid = :ownerUid")
    suspend fun getAllPreKeysForOwner(ownerUid: String): List<E2eePreKeyEntity>

    @Query("SELECT * FROM e2ee_sender_keys WHERE ownerUid = :ownerUid")
    suspend fun getAllSenderKeysForOwner(ownerUid: String): List<E2eeSenderKeyEntity>

    @Query("SELECT * FROM chat_conversations_local WHERE ownerUid = :ownerUid")
    suspend fun getAllConversationsOnce(ownerUid: String): List<LocalConversationEntity>

    @Query("SELECT * FROM chat_messages_local WHERE ownerUid = :ownerUid")
    suspend fun getAllMessagesOnce(ownerUid: String): List<LocalMessageEntity>

    @Query("SELECT SUM(unreadCount) FROM chat_conversations_local WHERE ownerUid = :ownerUid AND isMuted = 0")
    fun observeTotalUnreadCount(ownerUid: String): Flow<Int?>
}
