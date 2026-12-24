package com.example.data.chat

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.util.Log
import com.example.data.chat.crypto.AndroidKeystoreCipher
import com.example.data.chat.crypto.AttachmentAndBackupCrypto
import com.example.data.chat.crypto.RoomSignalStatePersistence
import com.example.data.chat.crypto.SignalCryptoManager
import com.example.data.local.ChatE2eeDao
import com.example.data.local.LocalConversationEntity
import com.example.data.local.LocalMessageEntity
import com.example.data.local.OutboxEnvelopeEntity
import com.example.data.local.TicketDatabase
import com.example.notifications.AnniversaryReminderManager
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Base64
import java.util.UUID

/**
 * Orchestrates the full WhatsApp-style End-to-End Encrypted Chat pipeline:
 *  - Signal Protocol PQXDH (Kyber-1024 + X3DH) + Double Ratchet + Group Sender Keys
 *  - Device-local encrypted key storage (Room + AndroidKeyStore AES-256-GCM)
 *  - Offline retry outbox with exponential backoff and automatic reconnect flush
 *  - Atomic local commit BEFORE sending DELIVERY_ACK and deleting the server envelope
 *  - Encrypted image compression + AES-256-GCM upload + SHA-256 verification + cleanup
 *  - Generic notifications only (never exposes plaintext message previews)
 */
class E2eeChatEngine(
    context: Context,
    private val ownerUid: String,
    private val ownerName: String,
    private val ownerPhotoUrl: String = ""
) {
    private val appContext = context.applicationContext
    private val dao: ChatE2eeDao = TicketDatabase.getInstance(appContext).chatE2eeDao()
    private val transport = E2eeFirestoreTransport(appContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val receiveMutex = Mutex()
    private val outboxMutex = Mutex()
    private val mediaDir = File(appContext.filesDir, "chat_media").apply { mkdirs() }
    private val b64Enc = Base64.getEncoder()
    private val b64Dec = Base64.getDecoder()

    val crypto = SignalCryptoManager(
        ownerUid = ownerUid,
        persistence = RoomSignalStatePersistence(dao),
        cipher = AndroidKeystoreCipher(),
        deviceId = SignalCryptoManager.DEFAULT_DEVICE_ID,
        onIdentityChanged = { peerUid ->
            scope.launch {
                dao.markConversationIdentityChanged(ownerUid, peerUid)
            }
        }
    )

    private var envelopeListener: ListenerRegistration? = null
    private var conversationListener: ListenerRegistration? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private var retryJob: Job? = null
    private var expiryJob: Job? = null
    private var activeConversationId: String? = null

    private val _syncStatus = MutableStateFlow("Connecting…")
    val syncStatus: StateFlow<String> = _syncStatus.asStateFlow()

    private val _isOnline = MutableStateFlow(true)
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private val _keysReady = MutableStateFlow(false)
    val keysReady: StateFlow<Boolean> = _keysReady.asStateFlow()

    private val _blockedUids = MutableStateFlow<Set<String>>(emptySet())
    val blockedUids: StateFlow<Set<String>> = _blockedUids.asStateFlow()

    private val _incomingBanner = MutableSharedFlow<IncomingChatBanner>(extraBufferCapacity = 8)
    val incomingBanner: SharedFlow<IncomingChatBanner> = _incomingBanner.asSharedFlow()

    fun observeConversations(): Flow<List<LocalConversationEntity>> =
        dao.observeConversations(ownerUid)

    fun observeConversation(convId: String): Flow<LocalConversationEntity?> =
        dao.observeConversation(ownerUid, convId)

    fun observeMessages(convId: String, limit: Int): Flow<List<LocalMessageEntity>> =
        dao.observeLatestMessages(ownerUid, convId, limit)

    fun observeMessageCount(convId: String): Flow<Int> =
        dao.observeMessageCount(ownerUid, convId)

    fun observeTotalUnreadCount(): Flow<Int?> =
        dao.observeTotalUnreadCount(ownerUid)

    fun observePendingOutgoingCount(): Flow<Int> =
        dao.observePendingOutgoingCount(ownerUid)

    fun setActiveConversation(convId: String?) {
        activeConversationId = convId
        if (convId != null) {
            scope.launch {
                dao.clearUnreadCount(ownerUid, convId)
                sendReadReceiptsForConversation(convId)
            }
        }
    }

    suspend fun getConversationById(convId: String): LocalConversationEntity? =
        withContext(Dispatchers.IO) { dao.getConversation(ownerUid, convId) }

    suspend fun markConversationRead(convId: String) = withContext(Dispatchers.IO) {
        dao.clearUnreadCount(ownerUid, convId)
        sendReadReceiptsForConversation(convId)
    }

    suspend fun ensureReadyForBackgroundSend() = withContext(Dispatchers.IO) {
        crypto.ensureInitialized(ownerName, ownerPhotoUrl)
    }

    fun start() {
        E2eeEngineHolder.current = this
        registerNetworkMonitor()
        scope.launch {
            try {
                _syncStatus.value = "Connecting…"
                val init = crypto.ensureInitialized(ownerName, ownerPhotoUrl)
                // Start listeners immediately so chats and incoming messages appear right away
                startListeners()
                transport.upsertDirectoryProfile(ownerUid, ownerName, ownerPhotoUrl)
                transport.publishKeyBundle(init.publicBundle, init.oneTimePreKeys, online = true)
                    .onSuccess {
                        crypto.markBundlePublished()
                        _keysReady.value = true
                        _syncStatus.value = "Ready"
                    }
                    .onFailure {
                        _keysReady.value = true
                        _syncStatus.value = "Offline"
                    }

                // Replenish one-time prekeys if getting low
                val extraOtps = crypto.replenishPreKeysIfLow()
                if (extraOtps.isNotEmpty()) {
                    transport.publishKeyBundle(
                        bundle = crypto.buildPublicBundle(ownerName, ownerPhotoUrl),
                        newOneTimePreKeys = extraOtps,
                        online = true
                    )
                }

                // Load blocked users cache
                transport.getBlockedUsers(ownerUid).onSuccess { set ->
                    _blockedUids.value = set
                    set.forEach { dao.setPeerBlocked(ownerUid, it, true) }
                }

                startBackgroundLoops()
                flushOutbox()
                purgeExpiredMessages()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to initialize chat engine", e)
                _syncStatus.value = "Offline"
            }
        }
    }

    fun stop() {
        scope.launch {
            runCatching { transport.updatePresence(ownerUid, crypto.deviceId, online = false) }
        }
        envelopeListener?.remove()
        conversationListener?.remove()
        retryJob?.cancel()
        expiryJob?.cancel()
        networkCallback?.let { cb ->
            runCatching {
                val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                cm?.unregisterNetworkCallback(cb)
            }
        }
        if (E2eeEngineHolder.current === this) {
            E2eeEngineHolder.current = null
        }
        scope.cancel()
    }

    private fun startListeners() {
        envelopeListener?.remove()
        envelopeListener = transport.observePendingEnvelopesSimple(ownerUid) { envelopes ->
            if (envelopes.isNotEmpty()) {
                scope.launch { processIncomingEnvelopes(envelopes) }
            }
        }

        conversationListener?.remove()
        conversationListener = transport.observeConversations(ownerUid) { docs ->
            scope.launch { syncRemoteConversations(docs) }
        }
    }

    private fun startBackgroundLoops() {
        retryJob?.cancel()
        retryJob = scope.launch {
            while (isActive) {
                delay(RETRY_POLL_MS)
                if (_isOnline.value) {
                    flushOutbox()
                }
            }
        }
        expiryJob?.cancel()
        expiryJob = scope.launch {
            while (isActive) {
                delay(EXPIRY_SWEEP_MS)
                purgeExpiredMessages()
            }
        }
    }

    private fun registerNetworkMonitor() {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val activeCaps = cm.getNetworkCapabilities(cm.activeNetwork)
        _isOnline.value = activeCaps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true

        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                _isOnline.value = true
                _syncStatus.value = "Reconnected · syncing…"
                scope.launch {
                    if (!crypto.isBundlePublished()) {
                        transport.publishKeyBundle(crypto.buildPublicBundle(ownerName, ownerPhotoUrl), online = true)
                            .onSuccess { crypto.markBundlePublished() }
                    } else {
                        transport.updatePresence(ownerUid, crypto.deviceId, online = true)
                    }
                    flushOutbox()
                    transport.fetchPendingEnvelopes(ownerUid).onSuccess { pending ->
                        if (pending.isNotEmpty()) {
                            processIncomingEnvelopes(pending)
                        }
                    }
                    _syncStatus.value = "Ready"
                }
            }

            override fun onLost(network: Network) {
                _isOnline.value = false
                _syncStatus.value = "Offline · messages queued"
            }
        }
        networkCallback = cb
        runCatching { cm.registerDefaultNetworkCallback(cb) }
    }

    // --- Conversations & Discovery ---

    suspend fun searchUsers(query: String): Result<List<DirectoryUser>> =
        transport.searchDirectoryUsers(query, ownerUid)

    suspend fun findContactsOnApp(phoneHashes: Set<String>): Result<List<DirectoryUser>> =
        transport.findDirectoryUsersByPhoneHashes(phoneHashes, ownerUid)

    suspend fun updateOwnPhoneHash(rawPhoneNumber: String): Result<String> {
        val hash = DeviceContactsHelper.hashPhoneNumber(rawPhoneNumber)
            ?: return Result.failure(IllegalArgumentException("Please enter a valid phone number (at least 7 digits)."))
        val res = transport.updateDirectoryPhoneHash(ownerUid, ownerName, ownerPhotoUrl, hash)
        return res.map { hash }
    }

    suspend fun startDirectConversation(peerUid: String, peerName: String, peerPhotoUrl: String = ""): Result<LocalConversationEntity> =
        withContext(Dispatchers.IO) {
            val remote = transport.createOrGetDirectConversation(ownerUid, ownerName, peerUid, peerName)
            val convDoc = remote.getOrElse { return@withContext Result.failure(it) }
            val existing = dao.getConversation(ownerUid, convDoc.id)
            val peerBundle = transport.fetchPeerKeyBundle(peerUid).getOrNull()
            val entity = (existing ?: LocalConversationEntity(id = convDoc.id, ownerUid = ownerUid)).copy(
                isGroup = false,
                title = peerName.ifBlank { convDoc.memberNames[peerUid] ?: "Friend" },
                peerUid = peerUid,
                peerPhotoUrl = peerPhotoUrl.ifBlank { peerBundle?.photoUrl.orEmpty() },
                memberUidsCsv = convDoc.memberUids.joinToString(","),
                adminUidsCsv = convDoc.adminUids.joinToString(","),
                memberNamesJson = MemberNamesCodec.encode(convDoc.memberNames),
                disappearingSeconds = convDoc.disappearingSeconds,
                isBlocked = _blockedUids.value.contains(peerUid),
                isVerified = crypto.store.isPeerVerified(peerUid, SignalCryptoManager.DEFAULT_DEVICE_ID),
                identityChanged = crypto.isIdentityChanged(peerUid),
                peerOnline = peerBundle?.online == true,
                peerLastSeenMs = peerBundle?.lastSeenMs ?: 0L,
                lastMessageAtMs = existing?.lastMessageAtMs?.takeIf { it > 0L } ?: convDoc.lastActivityMs,
                createdAtMs = convDoc.createdAtMs
            )
            dao.upsertConversation(entity)
            Result.success(entity)
        }

    suspend fun createGroup(title: String, members: List<Pair<String, String>>): Result<LocalConversationEntity> =
        withContext(Dispatchers.IO) {
            val convDoc = transport.createGroupConversation(ownerUid, ownerName, title, members)
                .getOrElse { return@withContext Result.failure(it) }
            val entity = LocalConversationEntity(
                id = convDoc.id,
                ownerUid = ownerUid,
                isGroup = true,
                title = convDoc.title,
                memberUidsCsv = convDoc.memberUids.joinToString(","),
                adminUidsCsv = convDoc.adminUids.joinToString(","),
                memberNamesJson = MemberNamesCodec.encode(convDoc.memberNames),
                distributionId = convDoc.distributionId,
                lastMessagePreview = "Chat created",
                lastMessageAtMs = convDoc.createdAtMs,
                createdAtMs = convDoc.createdAtMs
            )
            dao.upsertConversation(entity)

            // Distribute our Sender Key immediately to every group member over 1:1 Signal sessions
            distributeGroupSenderKey(entity, convDoc.memberUids.filter { it != ownerUid })
            Result.success(entity)
        }

    private suspend fun syncRemoteConversations(docs: List<E2eeConversationDoc>) {
        val now = System.currentTimeMillis()
        for (doc in docs) {
            val existing = dao.getConversation(ownerUid, doc.id)
            val peerUid = if (!doc.isGroup) doc.memberUids.firstOrNull { it != ownerUid }.orEmpty() else ""
            val peerName = if (!doc.isGroup) doc.memberNames[peerUid] ?: existing?.title ?: "Friend" else doc.title
            val isTypingFresh = doc.typingUid.isNotBlank() && doc.typingUid != ownerUid && (now - doc.typingAtMs < 7_000L)

            val cachedPhoto = existing?.peerPhotoUrl.orEmpty().ifBlank {
                if (!doc.isGroup && peerUid.isNotBlank()) {
                    transport.fetchPeerKeyBundle(peerUid).getOrNull()?.photoUrl.orEmpty()
                } else ""
            }
            val updated = (existing ?: LocalConversationEntity(id = doc.id, ownerUid = ownerUid)).copy(
                isGroup = doc.isGroup,
                title = peerName.ifBlank { if (doc.isGroup) "Memory Circle" else "Friend" },
                peerUid = peerUid,
                peerPhotoUrl = cachedPhoto,
                memberUidsCsv = doc.memberUids.joinToString(","),
                adminUidsCsv = doc.adminUids.joinToString(","),
                memberNamesJson = MemberNamesCodec.encode(doc.memberNames),
                distributionId = doc.distributionId.ifBlank { existing?.distributionId.orEmpty() },
                disappearingSeconds = doc.disappearingSeconds,
                isBlocked = if (peerUid.isNotBlank()) _blockedUids.value.contains(peerUid) else false,
                typingUserName = if (isTypingFresh) doc.typingName.ifBlank { "Someone" } else "",
                typingUpdatedMs = if (isTypingFresh) doc.typingAtMs else 0L,
                lastMessageAtMs = maxOf(existing?.lastMessageAtMs ?: 0L, doc.lastActivityMs),
                createdAtMs = existing?.createdAtMs?.takeIf { it > 0L } ?: doc.createdAtMs
            )
            dao.upsertConversation(updated)
        }
    }

    suspend fun refreshPeerPresence(convId: String) = withContext(Dispatchers.IO) {
        val conv = dao.getConversation(ownerUid, convId) ?: return@withContext
        if (conv.isGroup || conv.peerUid.isBlank()) return@withContext
        val bundle = transport.fetchPeerKeyBundle(conv.peerUid).getOrNull() ?: return@withContext
        dao.updatePeerPresence(ownerUid, conv.peerUid, bundle.online, bundle.lastSeenMs)
        if (bundle.photoUrl.isNotBlank() && bundle.photoUrl != conv.peerPhotoUrl) {
            dao.upsertConversation(conv.copy(peerPhotoUrl = bundle.photoUrl, peerOnline = bundle.online, peerLastSeenMs = bundle.lastSeenMs))
        }
    }

    // --- Outgoing Messages ---

    suspend fun sendTextMessage(
        convId: String,
        text: String,
        replyTo: LocalMessageEntity? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val clean = text.trim()
        if (clean.isEmpty()) return@withContext Result.failure(IllegalArgumentException("Message cannot be empty."))
        val conv = dao.getConversation(ownerUid, convId)
            ?: return@withContext Result.failure(IllegalStateException("Conversation not found."))
        if (conv.isBlocked) {
            return@withContext Result.failure(IllegalStateException("Unblock this user before sending messages."))
        }
        val msgId = newId("msg")
        val now = System.currentTimeMillis()
        val expiresAt = if (conv.disappearingSeconds > 0L) now + conv.disappearingSeconds * 1000L else null
        val localMsg = LocalMessageEntity(
            id = msgId,
            ownerUid = ownerUid,
            conversationId = convId,
            senderUid = ownerUid,
            senderName = ownerName,
            senderDeviceId = crypto.deviceId,
            messageType = PayloadKinds.TEXT,
            bodyText = clean,
            replyToMessageId = replyTo?.id,
            replyPreviewText = replyTo?.let { previewForReply(it) },
            deliveryStatus = DeliveryStatuses.QUEUED,
            expiresAtMs = expiresAt,
            createdAtMs = now,
            updatedAtMs = now
        )
        dao.upsertMessage(localMsg)
        dao.updateConversationPreview(ownerUid, convId, clean, ownerUid, now)

        val payload = E2eePayload(
            kind = PayloadKinds.TEXT,
            messageId = msgId,
            conversationId = convId,
            senderName = ownerName,
            text = clean,
            replyToId = replyTo?.id,
            replyPreview = replyTo?.let { previewForReply(it) },
            disappearingSeconds = conv.disappearingSeconds.takeIf { it > 0L },
            timestampMs = now
        )
        encryptAndQueuePayload(
            conv = conv,
            payload = payload,
            localMessageId = msgId,
            notifyKind = if (replyTo != null) "REPLY" else if (conv.isGroup) "GROUP_MESSAGE" else "CHAT_MESSAGE"
        )
    }

    suspend fun sendImageMessage(
        convId: String,
        imageUri: Uri,
        caption: String = "",
        replyTo: LocalMessageEntity? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val conv = dao.getConversation(ownerUid, convId)
            ?: return@withContext Result.failure(IllegalStateException("Conversation not found."))
        if (conv.isBlocked) {
            return@withContext Result.failure(IllegalStateException("Unblock this user before sending images."))
        }
        val compressed = try {
            AttachmentAndBackupCrypto.compressImageForUpload(appContext, imageUri)
        } catch (e: Exception) {
            return@withContext Result.failure(e)
        }

        val msgId = newId("img")
        val attachmentId = newId("att")
        val localFile = File(mediaDir, "$msgId.jpg")
        localFile.writeBytes(compressed)

        val recipients = recipientsFor(conv)
        if (recipients.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("No recipients in conversation."))
        }

        val encryptedAtt = AttachmentAndBackupCrypto.encryptAttachment(compressed)
        val attB64 = b64Enc.encodeToString(encryptedAtt.ciphertext)
        val uploadResult = transport.uploadEncryptedAttachment(
            attachmentId = attachmentId,
            senderUid = ownerUid,
            pendingUids = recipients,
            ciphertextBase64 = attB64,
            sha256Hex = encryptedAtt.sha256Hex,
            byteLength = encryptedAtt.ciphertext.size
        )
        if (uploadResult.isFailure) {
            return@withContext Result.failure(uploadResult.exceptionOrNull() ?: Exception("Image upload failed."))
        }

        val now = System.currentTimeMillis()
        val expiresAt = if (conv.disappearingSeconds > 0L) now + conv.disappearingSeconds * 1000L else null
        val preview = caption.trim().ifBlank { "Photo" }
        val localMsg = LocalMessageEntity(
            id = msgId,
            ownerUid = ownerUid,
            conversationId = convId,
            senderUid = ownerUid,
            senderName = ownerName,
            senderDeviceId = crypto.deviceId,
            messageType = PayloadKinds.IMAGE,
            bodyText = caption.trim(),
            localMediaPath = localFile.absolutePath,
            replyToMessageId = replyTo?.id,
            replyPreviewText = replyTo?.let { previewForReply(it) },
            deliveryStatus = DeliveryStatuses.QUEUED,
            expiresAtMs = expiresAt,
            createdAtMs = now,
            updatedAtMs = now
        )
        dao.upsertMessage(localMsg)
        dao.updateConversationPreview(ownerUid, convId, "📷 $preview", ownerUid, now)

        val payload = E2eePayload(
            kind = PayloadKinds.IMAGE,
            messageId = msgId,
            conversationId = convId,
            senderName = ownerName,
            text = caption.trim(),
            replyToId = replyTo?.id,
            replyPreview = replyTo?.let { previewForReply(it) },
            attachmentId = attachmentId,
            attachmentKeyBase64 = encryptedAtt.keyBase64,
            attachmentIvBase64 = encryptedAtt.ivBase64,
            attachmentSha256Hex = encryptedAtt.sha256Hex,
            timestampMs = now
        )
        encryptAndQueuePayload(
            conv = conv,
            payload = payload,
            localMessageId = msgId,
            attachmentId = attachmentId,
            notifyKind = if (conv.isGroup) "GROUP_MESSAGE" else "CHAT_MESSAGE"
        )
    }

    suspend fun sendTicketMessage(
        convId: String,
        ticket: SharedTicketSnapshot,
        note: String = ""
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val conv = dao.getConversation(ownerUid, convId)
            ?: return@withContext Result.failure(IllegalStateException("Conversation not found."))
        if (conv.isBlocked) {
            return@withContext Result.failure(IllegalStateException("Unblock this user before sharing tickets."))
        }
        val msgId = newId("tkt")
        val now = System.currentTimeMillis()
        val expiresAt = if (conv.disappearingSeconds > 0L) now + conv.disappearingSeconds * 1000L else null
        val tktJson = ticket.toJson()
        val localMsg = LocalMessageEntity(
            id = msgId,
            ownerUid = ownerUid,
            conversationId = convId,
            senderUid = ownerUid,
            senderName = ownerName,
            senderDeviceId = crypto.deviceId,
            messageType = PayloadKinds.TICKET,
            bodyText = note.trim().ifBlank { ticket.title },
            ticketJson = tktJson,
            deliveryStatus = DeliveryStatuses.QUEUED,
            expiresAtMs = expiresAt,
            createdAtMs = now,
            updatedAtMs = now
        )
        dao.upsertMessage(localMsg)
        dao.updateConversationPreview(ownerUid, convId, "🎟 ${ticket.title}", ownerUid, now)

        val payload = E2eePayload(
            kind = PayloadKinds.TICKET,
            messageId = msgId,
            conversationId = convId,
            senderName = ownerName,
            text = note.trim(),
            ticketJson = tktJson,
            timestampMs = now
        )
        encryptAndQueuePayload(
            conv = conv,
            payload = payload,
            localMessageId = msgId,
            notifyKind = if (conv.isGroup) "GROUP_MESSAGE" else "CHAT_MESSAGE"
        )
    }

    suspend fun editMessage(convId: String, msgId: String, newText: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            val clean = newText.trim()
            if (clean.isEmpty()) return@withContext Result.failure(IllegalArgumentException("Message cannot be empty."))
            val conv = dao.getConversation(ownerUid, convId)
                ?: return@withContext Result.failure(IllegalStateException("Conversation not found."))
            val now = System.currentTimeMillis()
            dao.editMessage(ownerUid, msgId, clean, now)
            dao.updateConversationPreview(ownerUid, convId, clean, ownerUid, now)
            val payload = E2eePayload(
                kind = PayloadKinds.EDIT,
                messageId = newId("edt"),
                conversationId = convId,
                senderName = ownerName,
                targetMessageId = msgId,
                text = clean,
                timestampMs = now
            )
            encryptAndQueuePayload(conv, payload, localMessageId = "", notify = false)
        }

    suspend fun deleteMessageForEveryone(convId: String, msgId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            val conv = dao.getConversation(ownerUid, convId)
                ?: return@withContext Result.failure(IllegalStateException("Conversation not found."))
            val existing = dao.getMessageById(ownerUid, msgId)
            existing?.localMediaPath?.let { runCatching { File(it).delete() } }
            val now = System.currentTimeMillis()
            dao.softDeleteMessage(ownerUid, msgId, now)
            val payload = E2eePayload(
                kind = PayloadKinds.DELETE,
                messageId = newId("del"),
                conversationId = convId,
                senderName = ownerName,
                targetMessageId = msgId,
                timestampMs = now
            )
            encryptAndQueuePayload(conv, payload, localMessageId = "", notify = false)
        }

    suspend fun toggleReaction(convId: String, msgId: String, emoji: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            val conv = dao.getConversation(ownerUid, convId)
                ?: return@withContext Result.failure(IllegalStateException("Conversation not found."))
            val existing = dao.getMessageById(ownerUid, msgId)
                ?: return@withContext Result.failure(IllegalStateException("Message not found."))
            val (updatedJson, removed) = ReactionsCodec.toggle(existing.reactionsJson, emoji, ownerUid)
            dao.updateMessageReactions(ownerUid, msgId, updatedJson, System.currentTimeMillis())
            val payload = E2eePayload(
                kind = PayloadKinds.REACTION,
                messageId = newId("rxn"),
                conversationId = convId,
                senderName = ownerName,
                targetMessageId = msgId,
                reactionEmoji = emoji,
                reactionRemove = removed,
                timestampMs = System.currentTimeMillis()
            )
            encryptAndQueuePayload(conv, payload, localMessageId = "", notify = false)
        }

    suspend fun setTyping(convId: String, typing: Boolean) = withContext(Dispatchers.IO) {
        transport.setTyping(convId, ownerUid, ownerName, typing)
    }

    suspend fun updateDisappearingTimer(convId: String, seconds: Long): Result<Unit> =
        withContext(Dispatchers.IO) {
            val conv = dao.getConversation(ownerUid, convId)
                ?: return@withContext Result.failure(IllegalStateException("Conversation not found."))
            dao.setDisappearingSeconds(ownerUid, convId, seconds)
            transport.setDisappearingTimer(convId, seconds)
            val payload = E2eePayload(
                kind = PayloadKinds.DISAPPEARING_TIMER,
                messageId = newId("tmr"),
                conversationId = convId,
                senderName = ownerName,
                disappearingSeconds = seconds,
                timestampMs = System.currentTimeMillis()
            )
            encryptAndQueuePayload(conv, payload, localMessageId = "", notify = false)
        }

    // --- Core Encrypt + Outbox Queue + Retry ---

    private suspend fun encryptAndQueuePayload(
        conv: LocalConversationEntity,
        payload: E2eePayload,
        localMessageId: String,
        attachmentId: String? = null,
        envelopeOverride: String? = null,
        notify: Boolean = true,
        notifyKind: String = "CHAT_MESSAGE"
    ): Result<Unit> {
        val plaintext = payload.toJsonString().toByteArray(Charsets.UTF_8)
        val recipients = recipientsFor(conv)
        if (recipients.isEmpty()) {
            return Result.failure(IllegalStateException("No recipients available."))
        }

        if (conv.isGroup && conv.distributionId.isNotBlank()) {
            // Ensure our sender key is distributed pairwise to every member before group encrypt
            distributeGroupSenderKey(conv, recipients)
            val groupEncrypted = try {
                crypto.encryptGroup(conv.distributionId, plaintext)
            } catch (e: Exception) {
                Log.w(TAG, "Group sender key missing locally; re-initializing", e)
                distributeGroupSenderKey(conv, recipients)
                crypto.encryptGroup(conv.distributionId, plaintext)
            }
            val now = System.currentTimeMillis()
            recipients.forEach { recipientUid ->
                val envId = newId("env")
                dao.enqueueOutbox(
                    OutboxEnvelopeEntity(
                        envelopeId = envId,
                        ownerUid = ownerUid,
                        localMessageId = localMessageId,
                        conversationId = conv.id,
                        recipientUid = recipientUid,
                        recipientDeviceId = SignalCryptoManager.DEFAULT_DEVICE_ID,
                        envelopeKind = envelopeOverride ?: groupEncrypted.envelopeKind,
                        ciphertextBase64 = groupEncrypted.ciphertextBase64,
                        attachmentId = attachmentId,
                        memberUidsCsv = conv.memberUidsCsv,
                        notifyGeneric = notify,
                        notifyKind = notifyKind,
                        nextRetryAtMs = now,
                        createdAtMs = now
                    )
                )
            }
        } else {
            val peerUid = recipients.first()
            val sessionReady = ensureSessionWithPeer(peerUid)
            if (!sessionReady) {
                dao.updateMessageStatus(ownerUid, localMessageId, DeliveryStatuses.FAILED, System.currentTimeMillis())
                return Result.failure(IllegalStateException("This person hasn't opened Inbox on their phone yet. Please try again after they sign in."))
            }
            val encrypted = try {
                crypto.encryptDirect(peerUid, SignalCryptoManager.DEFAULT_DEVICE_ID, plaintext)
            } catch (e: Exception) {
                Log.w(TAG, "Encrypt failed for $peerUid", e)
                dao.updateMessageStatus(ownerUid, localMessageId, DeliveryStatuses.FAILED, System.currentTimeMillis())
                return Result.failure(e)
            }
            val now = System.currentTimeMillis()
            dao.enqueueOutbox(
                OutboxEnvelopeEntity(
                    envelopeId = newId("env"),
                    ownerUid = ownerUid,
                    localMessageId = localMessageId,
                    conversationId = conv.id,
                    recipientUid = peerUid,
                    recipientDeviceId = SignalCryptoManager.DEFAULT_DEVICE_ID,
                    envelopeKind = envelopeOverride ?: encrypted.envelopeKind,
                    ciphertextBase64 = encrypted.ciphertextBase64,
                    attachmentId = attachmentId,
                    memberUidsCsv = conv.memberUidsCsv,
                    notifyGeneric = notify,
                    notifyKind = notifyKind,
                    nextRetryAtMs = now,
                    createdAtMs = now
                )
            )
        }

        flushOutbox()
        return Result.success(Unit)
    }

    private suspend fun distributeGroupSenderKey(conv: LocalConversationEntity, recipients: List<String>) {
        if (conv.distributionId.isBlank()) return
        val skdmBase64 = crypto.createSenderKeyDistribution(conv.distributionId)
        val distPayload = E2eePayload(
            kind = PayloadKinds.SENDER_KEY_DIST,
            messageId = newId("skd"),
            conversationId = conv.id,
            senderName = ownerName,
            distributionId = conv.distributionId,
            senderKeyDistBase64 = skdmBase64,
            timestampMs = System.currentTimeMillis()
        ).toJsonString().toByteArray(Charsets.UTF_8)

        recipients.forEach { recipientUid ->
            if (!ensureSessionWithPeer(recipientUid)) return@forEach
            val encrypted = runCatching {
                crypto.encryptDirect(recipientUid, SignalCryptoManager.DEFAULT_DEVICE_ID, distPayload)
            }.getOrNull() ?: return@forEach
            dao.enqueueOutbox(
                OutboxEnvelopeEntity(
                    envelopeId = newId("env"),
                    ownerUid = ownerUid,
                    localMessageId = "",
                    conversationId = conv.id,
                    recipientUid = recipientUid,
                    recipientDeviceId = SignalCryptoManager.DEFAULT_DEVICE_ID,
                    envelopeKind = EnvelopeKinds.GROUP_SENDER_KEY,
                    ciphertextBase64 = encrypted.ciphertextBase64,
                    notifyGeneric = false,
                    nextRetryAtMs = System.currentTimeMillis(),
                    createdAtMs = System.currentTimeMillis()
                )
            )
        }
    }

    private suspend fun ensureSessionWithPeer(peerUid: String): Boolean {
        if (crypto.hasSession(peerUid)) return true
        val bundle = transport.fetchPeerKeyBundle(peerUid).getOrNull() ?: return false
        val otpk = transport.claimOneTimePreKey(peerUid).getOrNull()
        return runCatching {
            crypto.processPreKeyBundle(bundle, otpk)
            true
        }.getOrElse { e ->
            Log.e(TAG, "Failed to establish PQXDH session with $peerUid", e)
            false
        }
    }

    suspend fun flushOutbox() = outboxMutex.withLock {
        val now = System.currentTimeMillis()
        val pending = dao.getPendingOutbox(ownerUid, now)
        if (pending.isEmpty()) return@withLock

        for (item in pending) {
            val result = transport.uploadPendingEnvelope(
                envelopeId = item.envelopeId,
                conversationId = item.conversationId,
                senderUid = ownerUid,
                senderDeviceId = crypto.deviceId,
                recipientUid = item.recipientUid,
                recipientDeviceId = item.recipientDeviceId,
                envelopeKind = item.envelopeKind,
                ciphertextBase64 = item.ciphertextBase64,
                attachmentId = item.attachmentId
            )
            if (result.isSuccess) {
                dao.deleteOutbox(item.envelopeId)
                if (item.localMessageId.isNotBlank() &&
                    item.envelopeKind !in setOf(EnvelopeKinds.DELIVERY_ACK, EnvelopeKinds.READ_ACK, EnvelopeKinds.GROUP_SENDER_KEY, EnvelopeKinds.EDIT, EnvelopeKinds.DELETE, EnvelopeKinds.REACTION)
                ) {
                    dao.updateMessageStatus(ownerUid, item.localMessageId, DeliveryStatuses.SENT, System.currentTimeMillis())
                }
                if (item.notifyGeneric) {
                    transport.sendGenericNotification(
                        recipientUid = item.recipientUid,
                        senderUid = ownerUid,
                        senderName = ownerName,
                        conversationId = item.conversationId,
                        kind = item.notifyKind
                    )
                    transport.touchConversationActivity(item.conversationId)
                }
            } else {
                val backoffMs = BACKOFF_STEPS_MS.getOrElse(item.retryCount) { BACKOFF_STEPS_MS.last() }
                dao.markOutboxRetry(
                    envelopeId = item.envelopeId,
                    nextRetryAtMs = System.currentTimeMillis() + backoffMs,
                    error = result.exceptionOrNull()?.message
                )
            }
        }
    }

    // --- Incoming Pipeline (Decrypt -> Commit Room -> Send DELIVERY_ACK -> Delete Server Copy) ---

    private suspend fun processIncomingEnvelopes(envelopes: List<PendingEnvelopeDoc>) = receiveMutex.withLock {
        val ordered = envelopes.sortedWith(
            compareBy<PendingEnvelopeDoc>(
                { if (it.envelopeKind == EnvelopeKinds.GROUP_SENDER_KEY) 0 else 1 },
                { it.createdAtMs }
            )
        )
        for (env in ordered) {
            try {
                // 1. Replay/duplicate prevention
                if (dao.hasProcessedEnvelope(ownerUid, env.envelopeId)) {
                    transport.deletePendingEnvelope(env.envelopeId)
                    continue
                }

                // 2. Skip messages from blocked senders (still delete mailbox copy so queue doesn't stall)
                if (_blockedUids.value.contains(env.senderUid)) {
                    dao.markEnvelopeProcessed(
                        com.example.data.local.ProcessedReceiptEntity(env.envelopeId, ownerUid, System.currentTimeMillis())
                    )
                    transport.deletePendingEnvelope(env.envelopeId)
                    continue
                }

                // 3. Decrypt ciphertext on this device ONLY
                val plaintextBytes = when (env.envelopeKind) {
                    EnvelopeKinds.GROUP_MSG -> {
                        crypto.decryptGroup(env.senderUid, env.senderDeviceId, env.ciphertextBase64)
                    }
                    else -> {
                        crypto.decryptDirect(
                            senderUid = env.senderUid,
                            senderDeviceId = env.senderDeviceId,
                            envelopeKind = env.envelopeKind,
                            ciphertextBase64 = env.ciphertextBase64
                        )
                    }
                }
                val payload = E2eePayload.fromJsonString(String(plaintextBytes, Charsets.UTF_8))

                // 4. Process payload locally BEFORE deleting server envelope
                val committed = handleDecryptedPayload(env, payload)
                if (committed) {
                    // 5. Send encrypted DELIVERY_ACK for user-visible messages
                    if (payload.kind in setOf(PayloadKinds.TEXT, PayloadKinds.IMAGE, PayloadKinds.TICKET)) {
                        enqueueAck(env.conversationId, env.senderUid, payload.messageId, isRead = (activeConversationId == env.conversationId))
                        if (activeConversationId != env.conversationId) {
                            val conv = dao.getConversation(ownerUid, env.conversationId)
                            val senderBundle = transport.fetchPeerKeyBundle(env.senderUid).getOrNull()
                            val senderName = payload.senderName.ifBlank { senderBundle?.displayName ?: conv?.title ?: "Friend" }
                            val senderPhoto = senderBundle?.photoUrl.orEmpty().ifBlank { conv?.peerPhotoUrl.orEmpty() }
                            val isGroup = conv?.isGroup == true || env.conversationId.startsWith("grp_")
                            // Decrypted strictly on-device; lock-screen public fallback remains generic (VISIBILITY_PRIVATE).
                            val displayPreview = when (payload.kind) {
                                PayloadKinds.IMAGE -> "📷 ${payload.text.ifBlank { "Sent a photo" }}"
                                PayloadKinds.TICKET -> {
                                    val tTitle = SharedTicketSnapshot.fromJson(payload.ticketJson)?.title ?: "Memory Ticket"
                                    "🎟 Shared ticket: $tTitle"
                                }
                                else -> payload.text.ifBlank { "New message" }
                            }
                            if (senderPhoto.isNotBlank() && conv != null && !conv.isGroup && conv.peerPhotoUrl != senderPhoto) {
                                dao.upsertConversation(conv.copy(peerPhotoUrl = senderPhoto))
                            }
                            // 1. Emit live Instagram/WhatsApp-style floating in-app banner with avatar, sender, message & reply bar
                            _incomingBanner.tryEmit(
                                IncomingChatBanner(
                                    conversationId = env.conversationId,
                                    messageId = payload.messageId,
                                    senderName = senderName,
                                    senderPhotoUrl = senderPhoto,
                                    messageText = displayPreview,
                                    isGroup = isGroup,
                                    groupTitle = conv?.title.orEmpty(),
                                    timestampMs = payload.timestampMs
                                )
                            )
                            // 2. Post Instagram/WhatsApp-style OS heads-up notification with avatar, sender, message & inline reply bar
                            AnniversaryReminderManager.postChatMessagingNotification(
                                context = appContext,
                                notificationId = 9400 + (env.conversationId.hashCode() and 0x7FF),
                                conversationId = env.conversationId,
                                senderName = senderName,
                                senderPhotoUrl = senderPhoto,
                                messageText = displayPreview,
                                isGroup = isGroup,
                                groupTitle = conv?.title.orEmpty(),
                                timestampMs = payload.timestampMs
                            )
                        }
                    }
                    // 6. ONLY AFTER confirmed local Room commit, delete server-side envelope copy
                    transport.deletePendingEnvelope(env.envelopeId)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to decrypt/process envelope ${env.envelopeId} (${env.envelopeKind})", e)
                // Keep server envelope intact on transient failure so it can retry;
                // do NOT delete before local persistence succeeds!
            }
        }
    }

    private suspend fun handleDecryptedPayload(env: PendingEnvelopeDoc, payload: E2eePayload): Boolean {
        val now = System.currentTimeMillis()
        ensureLocalConversationExists(env, payload)

        return when (payload.kind) {
            PayloadKinds.SENDER_KEY_DIST -> {
                val dist = payload.senderKeyDistBase64
                if (!dist.isNullOrBlank()) {
                    crypto.processSenderKeyDistribution(env.senderUid, env.senderDeviceId, dist)
                }
                dao.markEnvelopeProcessed(com.example.data.local.ProcessedReceiptEntity(env.envelopeId, ownerUid, now))
                true
            }
            PayloadKinds.DELIVERY_ACK -> {
                val targetId = payload.targetMessageId ?: payload.messageId
                dao.updateMessageStatus(ownerUid, targetId, DeliveryStatuses.DELIVERED_SHORT, now)
                dao.markEnvelopeProcessed(com.example.data.local.ProcessedReceiptEntity(env.envelopeId, ownerUid, now))
                true
            }
            PayloadKinds.READ_ACK -> {
                val targetId = payload.targetMessageId ?: payload.messageId
                dao.updateMessageStatus(ownerUid, targetId, DeliveryStatuses.READ, now)
                dao.markEnvelopeProcessed(com.example.data.local.ProcessedReceiptEntity(env.envelopeId, ownerUid, now))
                true
            }
            PayloadKinds.EDIT -> {
                val targetId = payload.targetMessageId ?: return false
                dao.editMessage(ownerUid, targetId, payload.text, now)
                dao.markEnvelopeProcessed(com.example.data.local.ProcessedReceiptEntity(env.envelopeId, ownerUid, now))
                true
            }
            PayloadKinds.DELETE -> {
                val targetId = payload.targetMessageId ?: return false
                dao.getMessageById(ownerUid, targetId)?.localMediaPath?.let { runCatching { File(it).delete() } }
                dao.softDeleteMessage(ownerUid, targetId, now)
                dao.markEnvelopeProcessed(com.example.data.local.ProcessedReceiptEntity(env.envelopeId, ownerUid, now))
                true
            }
            PayloadKinds.REACTION -> {
                val targetId = payload.targetMessageId ?: return false
                val emoji = payload.reactionEmoji ?: return false
                val msg = dao.getMessageById(ownerUid, targetId)
                if (msg != null) {
                    val (updated, _) = ReactionsCodec.toggle(msg.reactionsJson, emoji, env.senderUid, payload.reactionRemove)
                    dao.updateMessageReactions(ownerUid, targetId, updated, now)
                }
                dao.markEnvelopeProcessed(com.example.data.local.ProcessedReceiptEntity(env.envelopeId, ownerUid, now))
                true
            }
            PayloadKinds.DISAPPEARING_TIMER -> {
                val sec = payload.disappearingSeconds ?: 0L
                dao.setDisappearingSeconds(ownerUid, env.conversationId, sec)
                dao.markEnvelopeProcessed(com.example.data.local.ProcessedReceiptEntity(env.envelopeId, ownerUid, now))
                true
            }
            PayloadKinds.TEXT, PayloadKinds.IMAGE, PayloadKinds.TICKET -> {
                var localMediaPath: String? = null
                if (payload.kind == PayloadKinds.IMAGE && !payload.attachmentId.isNullOrBlank()) {
                    val attDoc = transport.downloadEncryptedAttachment(payload.attachmentId).getOrNull()
                        ?: return false // Retry later before deleting envelope!
                    val plaintextBytes = AttachmentAndBackupCrypto.decryptAttachment(
                        ciphertext = b64Dec.decode(attDoc.ciphertextBase64),
                        keyBase64 = payload.attachmentKeyBase64 ?: return false,
                        ivBase64 = payload.attachmentIvBase64 ?: return false,
                        expectedSha256Hex = payload.attachmentSha256Hex ?: return false
                    )
                    val outFile = File(mediaDir, "${payload.messageId}.jpg")
                    outFile.writeBytes(plaintextBytes)
                    localMediaPath = outFile.absolutePath
                }

                val conv = dao.getConversation(ownerUid, env.conversationId)
                val timerSec = conv?.disappearingSeconds ?: 0L
                val expiresAt = if (timerSec > 0L) now + timerSec * 1000L else null
                val preview = when (payload.kind) {
                    PayloadKinds.IMAGE -> "📷 ${payload.text.ifBlank { "Photo" }}"
                    PayloadKinds.TICKET -> {
                        val title = SharedTicketSnapshot.fromJson(payload.ticketJson)?.title ?: "Memory Ticket"
                        "🎟 $title"
                    }
                    else -> payload.text
                }
                val message = LocalMessageEntity(
                    id = payload.messageId,
                    ownerUid = ownerUid,
                    conversationId = env.conversationId,
                    senderUid = env.senderUid,
                    senderName = payload.senderName.ifBlank { "Friend" },
                    senderDeviceId = env.senderDeviceId,
                    messageType = payload.kind,
                    bodyText = payload.text,
                    replyToMessageId = payload.replyToId,
                    replyPreviewText = payload.replyPreview,
                    localMediaPath = localMediaPath,
                    ticketJson = payload.ticketJson,
                    deliveryStatus = DeliveryStatuses.DELIVERED_SHORT,
                    expiresAtMs = expiresAt,
                    createdAtMs = payload.timestampMs,
                    updatedAtMs = now
                )
                val isUnread = activeConversationId != env.conversationId
                dao.commitIncomingMessageAtomically(
                    envelopeId = env.envelopeId,
                    ownerUid = ownerUid,
                    message = message,
                    previewText = preview,
                    incrementUnread = isUnread,
                    nowMs = now
                )
                // Only clean up the temporary encrypted server attachment AFTER local Room commit succeeds
                if (payload.kind == PayloadKinds.IMAGE && !payload.attachmentId.isNullOrBlank()) {
                    transport.ackAttachmentAndCleanup(payload.attachmentId, ownerUid)
                }
                true
            }
            else -> {
                dao.markEnvelopeProcessed(com.example.data.local.ProcessedReceiptEntity(env.envelopeId, ownerUid, now))
                true
            }
        }
    }

    private suspend fun ensureLocalConversationExists(env: PendingEnvelopeDoc, payload: E2eePayload) {
        if (dao.getConversation(ownerUid, env.conversationId) != null) return
        val remote = transport.fetchConversation(env.conversationId).getOrNull()
        val peerUid = if (remote?.isGroup == true) "" else env.senderUid
        val title = if (remote?.isGroup == true) {
            remote.title.ifBlank { "Memory Circle" }
        } else {
            payload.senderName.ifBlank { remote?.memberNames?.get(env.senderUid) ?: "Friend" }
        }
        dao.upsertConversation(
            LocalConversationEntity(
                id = env.conversationId,
                ownerUid = ownerUid,
                isGroup = remote?.isGroup == true,
                title = title,
                peerUid = peerUid,
                memberUidsCsv = remote?.memberUids?.joinToString(",") ?: "$ownerUid,${env.senderUid}",
                adminUidsCsv = remote?.adminUids?.joinToString(",") ?: env.senderUid,
                memberNamesJson = MemberNamesCodec.encode(remote?.memberNames ?: mapOf(env.senderUid to title)),
                distributionId = remote?.distributionId.orEmpty(),
                disappearingSeconds = remote?.disappearingSeconds ?: 0L,
                lastMessageAtMs = payload.timestampMs,
                createdAtMs = payload.timestampMs
            )
        )
    }

    private suspend fun enqueueAck(convId: String, senderUid: String, msgId: String, isRead: Boolean) {
        if (!ensureSessionWithPeer(senderUid)) return
        val deliveryPayload = E2eePayload(
            kind = PayloadKinds.DELIVERY_ACK,
            messageId = newId("ack"),
            conversationId = convId,
            targetMessageId = msgId,
            timestampMs = System.currentTimeMillis()
        ).toJsonString().toByteArray(Charsets.UTF_8)

        runCatching {
            val enc = crypto.encryptDirect(senderUid, SignalCryptoManager.DEFAULT_DEVICE_ID, deliveryPayload)
            dao.enqueueOutbox(
                OutboxEnvelopeEntity(
                    envelopeId = newId("env"),
                    ownerUid = ownerUid,
                    localMessageId = "",
                    conversationId = convId,
                    recipientUid = senderUid,
                    recipientDeviceId = SignalCryptoManager.DEFAULT_DEVICE_ID,
                    envelopeKind = enc.envelopeKind,
                    ciphertextBase64 = enc.ciphertextBase64,
                    notifyGeneric = false,
                    nextRetryAtMs = System.currentTimeMillis(),
                    createdAtMs = System.currentTimeMillis()
                )
            )
        }.onFailure { e ->
            Log.w(TAG, "Failed to encrypt DELIVERY_ACK for $senderUid", e)
        }

        if (isRead) {
            enqueueReadAckOnly(convId, senderUid, msgId)
        }
        scope.launch { flushOutbox() }
    }

    private suspend fun enqueueReadAckOnly(convId: String, senderUid: String, msgId: String) {
        if (!ensureSessionWithPeer(senderUid)) return
        val readPayload = E2eePayload(
            kind = PayloadKinds.READ_ACK,
            messageId = newId("rd"),
            conversationId = convId,
            targetMessageId = msgId,
            timestampMs = System.currentTimeMillis()
        ).toJsonString().toByteArray(Charsets.UTF_8)
        runCatching {
            val enc = crypto.encryptDirect(senderUid, SignalCryptoManager.DEFAULT_DEVICE_ID, readPayload)
            dao.enqueueOutbox(
                OutboxEnvelopeEntity(
                    envelopeId = newId("env"),
                    ownerUid = ownerUid,
                    localMessageId = "",
                    conversationId = convId,
                    recipientUid = senderUid,
                    recipientDeviceId = SignalCryptoManager.DEFAULT_DEVICE_ID,
                    envelopeKind = enc.envelopeKind,
                    ciphertextBase64 = enc.ciphertextBase64,
                    notifyGeneric = false,
                    nextRetryAtMs = System.currentTimeMillis(),
                    createdAtMs = System.currentTimeMillis()
                )
            )
        }.onFailure { e ->
            Log.w(TAG, "Failed to encrypt READ_ACK for $senderUid", e)
        }
        dao.updateMessageStatus(ownerUid, msgId, DeliveryStatuses.READ, System.currentTimeMillis())
    }

    private suspend fun sendReadReceiptsForConversation(convId: String) {
        if (!com.example.data.local.PreferencesRepository.isReadReceiptsEnabledSync(appContext)) return
        val unread = dao.getUnreadIncomingMessages(ownerUid, convId)
        if (unread.isEmpty()) return
        unread.forEach { msg ->
            enqueueReadAckOnly(convId, msg.senderUid, msg.id)
        }
        flushOutbox()
    }

    // --- Search, Disappearing Messages, Safety Numbers, Block/Report, Key Backup ---

    suspend fun searchMessages(convId: String, query: String): List<LocalMessageEntity> =
        withContext(Dispatchers.IO) {
            if (query.isBlank()) emptyList()
            else dao.searchMessagesInConversation(ownerUid, convId, query.trim())
        }

    suspend fun purgeExpiredMessages() = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        dao.getExpiredMediaPaths(ownerUid, now).forEach { path ->
            runCatching { File(path).delete() }
        }
        dao.deleteExpiredMessages(ownerUid, now)
        dao.pruneOldReceipts(ownerUid, now - RECEIPT_RETENTION_MS)
    }

    suspend fun getSafetyNumber(peerUid: String, peerName: String): SafetyNumberInfo? =
        withContext(Dispatchers.IO) {
            val cached = crypto.computeSafetyNumber(peerUid, peerName)
            if (cached != null) return@withContext cached
            val bundle = transport.fetchPeerKeyBundle(peerUid).getOrNull() ?: return@withContext null
            val idKey = runCatching {
                org.signal.libsignal.protocol.IdentityKey(b64Dec.decode(bundle.identityKeyBase64))
            }.getOrNull() ?: return@withContext null
            crypto.computeSafetyNumber(peerUid, peerName, remoteIdentityOverride = idKey)
        }

    suspend fun markSafetyNumberVerified(convId: String, peerUid: String, verified: Boolean) =
        withContext(Dispatchers.IO) {
            crypto.setPeerVerified(peerUid, verified)
            dao.setConversationVerified(ownerUid, convId, verified)
        }

    suspend fun blockPeer(peerUid: String, reason: String = ""): Result<Unit> =
        withContext(Dispatchers.IO) {
            val res = transport.blockUser(ownerUid, peerUid, reason)
            if (res.isSuccess) {
                _blockedUids.value = _blockedUids.value + peerUid
                dao.setPeerBlocked(ownerUid, peerUid, true)
            }
            res
        }

    suspend fun unblockPeer(peerUid: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            val res = transport.unblockUser(ownerUid, peerUid)
            if (res.isSuccess) {
                _blockedUids.value = _blockedUids.value - peerUid
                dao.setPeerBlocked(ownerUid, peerUid, false)
            }
            res
        }

    suspend fun reportPeer(peerUid: String, convId: String, reason: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            transport.submitReport(ownerUid, peerUid, convId, reason)
        }

    suspend fun exportEncryptedBackup(passphrase: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching { crypto.exportEncryptedBackup(passphrase) }
    }

    suspend fun importEncryptedBackup(backupJson: String, passphrase: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                crypto.importEncryptedBackup(backupJson, passphrase)
                val bundle = crypto.buildPublicBundle(ownerName, ownerPhotoUrl)
                transport.publishKeyBundle(bundle, online = true)
                crypto.markBundlePublished()
            }
        }

    suspend fun rotateSignedPreKeyNow(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val init = crypto.ensureInitialized(ownerName, ownerPhotoUrl, forceRotateSignedPreKey = true)
            transport.publishKeyBundle(init.publicBundle, init.oneTimePreKeys, online = true).getOrThrow()
            crypto.markBundlePublished()
        }
    }

    suspend fun deleteLocalConversation(convId: String) = withContext(Dispatchers.IO) {
        dao.deleteAllMessagesInConversation(ownerUid, convId)
        dao.deleteConversation(ownerUid, convId)
    }

    private fun recipientsFor(conv: LocalConversationEntity): List<String> =
        conv.memberUidsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() && it != ownerUid }

    private fun previewForReply(msg: LocalMessageEntity): String = when {
        msg.isDeleted -> "Deleted message"
        msg.messageType == PayloadKinds.IMAGE -> "Photo"
        msg.messageType == PayloadKinds.TICKET -> SharedTicketSnapshot.fromJson(msg.ticketJson)?.title ?: "Memory Ticket"
        else -> msg.bodyText.take(80)
    }

    private fun newId(prefix: String): String =
        "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(16)}"

    companion object {
        private const val TAG = "E2eeChatEngine"
        private const val RETRY_POLL_MS = 12_000L
        private const val EXPIRY_SWEEP_MS = 60_000L
        private const val RECEIPT_RETENTION_MS = 30L * 24 * 60 * 60 * 1000
        private val BACKOFF_STEPS_MS = longArrayOf(5_000L, 15_000L, 45_000L, 120_000L, 300_000L)
    }
}

data class IncomingChatBanner(
    val conversationId: String,
    val messageId: String,
    val senderName: String,
    val senderPhotoUrl: String,
    val messageText: String,
    val isGroup: Boolean = false,
    val groupTitle: String = "",
    val timestampMs: Long = System.currentTimeMillis()
)

object E2eeEngineHolder {
    @Volatile
    var current: E2eeChatEngine? = null
}

