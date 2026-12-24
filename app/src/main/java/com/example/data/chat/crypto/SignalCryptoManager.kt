package com.example.data.chat.crypto

import com.example.data.chat.EnvelopeKinds
import com.example.data.chat.PublicDeviceKeyBundle
import com.example.data.chat.PublicOneTimePreKey
import com.example.data.chat.SafetyNumberInfo
import org.json.JSONArray
import org.json.JSONObject
import org.signal.libsignal.protocol.IdentityKey
import org.signal.libsignal.protocol.IdentityKeyPair
import org.signal.libsignal.protocol.SessionBuilder
import org.signal.libsignal.protocol.SessionCipher
import org.signal.libsignal.protocol.SignalProtocolAddress
import org.signal.libsignal.protocol.ecc.ECKeyPair
import org.signal.libsignal.protocol.ecc.ECPublicKey
import org.signal.libsignal.protocol.fingerprint.NumericFingerprintGenerator
import org.signal.libsignal.protocol.groups.GroupCipher
import org.signal.libsignal.protocol.groups.GroupSessionBuilder
import org.signal.libsignal.protocol.kem.KEMKeyPair
import org.signal.libsignal.protocol.kem.KEMKeyType
import org.signal.libsignal.protocol.kem.KEMPublicKey
import org.signal.libsignal.protocol.message.CiphertextMessage
import org.signal.libsignal.protocol.message.PreKeySignalMessage
import org.signal.libsignal.protocol.message.SenderKeyDistributionMessage
import org.signal.libsignal.protocol.message.SignalMessage
import org.signal.libsignal.protocol.state.KyberPreKeyRecord
import org.signal.libsignal.protocol.state.PreKeyBundle
import org.signal.libsignal.protocol.state.PreKeyRecord
import org.signal.libsignal.protocol.state.SignedPreKeyRecord
import org.signal.libsignal.protocol.util.KeyHelper
import java.util.Base64
import java.util.UUID

data class InitializedKeys(
    val publicBundle: PublicDeviceKeyBundle,
    val oneTimePreKeys: List<PublicOneTimePreKey>
)

data class SignalEncryptedEnvelope(
    val envelopeKind: String,
    val ciphertextBase64: String
)

/**
 * Audited Signal Protocol (libsignal-android 0.86.5) manager implementing:
 *  - PQXDH (Kyber-1024 + X3DH) authenticated key agreement
 *  - Double Ratchet with forward secrecy & post-compromise security
 *  - Group Sender Keys (encrypted pairwise distribution + O(1) group encrypt)
 *  - NumericFingerprintGenerator v2 (60-digit safety numbers)
 *  - Scheduled signed-prekey & Kyber-prekey rotation + OTPK replenishment
 *  - Passphrase-protected local backup export/import (never uploaded to server)
 */
class SignalCryptoManager(
    private val ownerUid: String,
    private val persistence: SignalStatePersistence,
    private val cipher: LocalAtRestCipher,
    val deviceId: Int = DEFAULT_DEVICE_ID,
    onIdentityChanged: (peerUid: String) -> Unit = {}
) {
    private val b64Enc = Base64.getEncoder()
    private val b64Dec = Base64.getDecoder()
    private val lock = Any()

    val store = EncryptedSignalProtocolStore(
        ownerUid = ownerUid,
        persistence = persistence,
        cipher = cipher,
        onIdentityChanged = onIdentityChanged
    )

    val selfAddress: SignalProtocolAddress
        get() = SignalProtocolAddress(ownerUid, deviceId)

    /**
     * Ensures this device has an IdentityKeyPair, registration ID, Signed PreKey,
     * Kyber-1024 Post-Quantum PreKey, and a fresh batch of one-time prekeys.
     * Also rotates the Signed PreKey / Kyber PreKey if older than 7 days.
     */
    fun ensureInitialized(
        displayName: String = "",
        photoUrl: String = "",
        forceRotateSignedPreKey: Boolean = false
    ): InitializedKeys = synchronized(lock) {
        val now = System.currentTimeMillis()
        var meta = persistence.getMeta(ownerUid)
        val freshOtps = mutableListOf<PublicOneTimePreKey>()

        if (meta == null || !store.hasLocalIdentity(deviceId)) {
            val identityKeyPair = IdentityKeyPair.generate()
            val registrationId = KeyHelper.generateRegistrationId(false)
            val signedPreKeyId = 1
            val kyberPreKeyId = 1

            val signedKeyPair = ECKeyPair.generate()
            val signedSig = identityKeyPair.privateKey.calculateSignature(signedKeyPair.publicKey.serialize())
            val signedRecord = SignedPreKeyRecord(signedPreKeyId, now, signedKeyPair, signedSig)

            val kyberKeyPair = KEMKeyPair.generate(KEMKeyType.KYBER_1024)
            val kyberSig = identityKeyPair.privateKey.calculateSignature(kyberKeyPair.publicKey.serialize())
            val kyberRecord = KyberPreKeyRecord(kyberPreKeyId, now, kyberKeyPair, kyberSig)

            meta = StoredMeta(
                ownerUid = ownerUid,
                deviceId = deviceId,
                registrationId = registrationId,
                activeSignedPreKeyId = signedPreKeyId,
                activeKyberPreKeyId = kyberPreKeyId,
                nextPreKeyId = 1,
                lastKeyRotationMs = now,
                keyBundlePublished = false
            )
            persistence.putMeta(meta)
            store.storeLocalIdentity(identityKeyPair, deviceId)
            store.storeSignedPreKey(signedPreKeyId, signedRecord)
            store.storeKyberPreKey(kyberPreKeyId, kyberRecord)

            freshOtps.addAll(generateMorePreKeysLocked(meta, OTPK_BATCH_SIZE))
            meta = persistence.getMeta(ownerUid)!!
        } else if (forceRotateSignedPreKey || (now - meta.lastKeyRotationMs > ROTATION_INTERVAL_MS)) {
            val nextSignedId = meta.activeSignedPreKeyId + 1
            val nextKyberId = meta.activeKyberPreKeyId + 1
            val idPair = store.identityKeyPair

            val signedKeyPair = ECKeyPair.generate()
            val signedSig = idPair.privateKey.calculateSignature(signedKeyPair.publicKey.serialize())
            store.storeSignedPreKey(nextSignedId, SignedPreKeyRecord(nextSignedId, now, signedKeyPair, signedSig))

            val kyberKeyPair = KEMKeyPair.generate(KEMKeyType.KYBER_1024)
            val kyberSig = idPair.privateKey.calculateSignature(kyberKeyPair.publicKey.serialize())
            store.storeKyberPreKey(nextKyberId, KyberPreKeyRecord(nextKyberId, now, kyberKeyPair, kyberSig))

            meta = meta.copy(
                activeSignedPreKeyId = nextSignedId,
                activeKyberPreKeyId = nextKyberId,
                lastKeyRotationMs = now,
                keyBundlePublished = false
            )
            persistence.putMeta(meta)

            // Prune very old signed prekeys while keeping the previous 2 for delayed offline messages
            store.loadSignedPreKeys()
                .sortedByDescending { it.id }
                .drop(3)
                .forEach { store.removeSignedPreKey(it.id) }
        }

        val bundle = buildPublicBundleLocked(meta, displayName, photoUrl)
        InitializedKeys(publicBundle = bundle, oneTimePreKeys = freshOtps)
    }

    fun markBundlePublished() {
        synchronized(lock) {
            val meta = persistence.getMeta(ownerUid) ?: return
            persistence.putMeta(meta.copy(keyBundlePublished = true))
        }
    }

    fun isBundlePublished(): Boolean = synchronized(lock) {
        persistence.getMeta(ownerUid)?.keyBundlePublished == true
    }

    fun replenishPreKeysIfLow(minCount: Int = 8, batchSize: Int = OTPK_BATCH_SIZE): List<PublicOneTimePreKey> =
        synchronized(lock) {
            val meta = persistence.getMeta(ownerUid) ?: return emptyList()
            val currentCount = persistence.countPreKeys(ownerUid)
            if (currentCount >= minCount) return emptyList()
            generateMorePreKeysLocked(meta, batchSize)
        }

    private fun generateMorePreKeysLocked(meta: StoredMeta, count: Int): List<PublicOneTimePreKey> {
        val out = mutableListOf<PublicOneTimePreKey>()
        var nextId = meta.nextPreKeyId
        repeat(count) {
            val kp = ECKeyPair.generate()
            val rec = PreKeyRecord(nextId, kp)
            store.storePreKey(nextId, rec)
            out.add(
                PublicOneTimePreKey(
                    preKeyId = nextId,
                    publicKeyBase64 = b64Enc.encodeToString(kp.publicKey.serialize())
                )
            )
            nextId++
        }
        persistence.putMeta(meta.copy(nextPreKeyId = nextId))
        return out
    }

    fun buildPublicBundle(displayName: String = "", photoUrl: String = ""): PublicDeviceKeyBundle =
        synchronized(lock) {
            val meta = persistence.getMeta(ownerUid)
                ?: throw IllegalStateException("Signal keys not initialized yet.")
            buildPublicBundleLocked(meta, displayName, photoUrl)
        }

    private fun buildPublicBundleLocked(
        meta: StoredMeta,
        displayName: String,
        photoUrl: String
    ): PublicDeviceKeyBundle {
        val idPub = store.identityKeyPair.publicKey
        val signedRec = store.loadSignedPreKey(meta.activeSignedPreKeyId)
        val kyberRec = store.loadKyberPreKey(meta.activeKyberPreKeyId)
        return PublicDeviceKeyBundle(
            userId = ownerUid,
            deviceId = meta.deviceId,
            registrationId = meta.registrationId,
            identityKeyBase64 = b64Enc.encodeToString(idPub.serialize()),
            signedPreKeyId = signedRec.id,
            signedPreKeyBase64 = b64Enc.encodeToString(signedRec.keyPair.publicKey.serialize()),
            signedPreKeySigBase64 = b64Enc.encodeToString(signedRec.signature),
            kyberPreKeyId = kyberRec.id,
            kyberPreKeyBase64 = b64Enc.encodeToString(kyberRec.keyPair.publicKey.serialize()),
            kyberPreKeySigBase64 = b64Enc.encodeToString(kyberRec.signature),
            displayName = displayName,
            photoUrl = photoUrl,
            updatedAtMs = System.currentTimeMillis()
        )
    }

    fun hasSession(peerUid: String, peerDeviceId: Int = DEFAULT_DEVICE_ID): Boolean = synchronized(lock) {
        store.containsSession(SignalProtocolAddress(peerUid, peerDeviceId))
    }

    /**
     * Establishes a PQXDH (Kyber-1024 + X3DH) session with a peer device using their public bundle
     * and an optional claimed one-time prekey.
     */
    fun processPreKeyBundle(
        peerBundle: PublicDeviceKeyBundle,
        oneTimePreKey: PublicOneTimePreKey?
    ) = synchronized(lock) {
        val addr = SignalProtocolAddress(peerBundle.userId, peerBundle.deviceId)
        val identityKey = IdentityKey(b64Dec.decode(peerBundle.identityKeyBase64))
        val signedPreKey = ECPublicKey(b64Dec.decode(peerBundle.signedPreKeyBase64))
        val signedPreKeySig = b64Dec.decode(peerBundle.signedPreKeySigBase64)
        val kyberPreKey = KEMPublicKey(b64Dec.decode(peerBundle.kyberPreKeyBase64))
        val kyberPreKeySig = b64Dec.decode(peerBundle.kyberPreKeySigBase64)

        val otpId = oneTimePreKey?.preKeyId ?: PreKeyBundle.NULL_PRE_KEY_ID
        val otpPub = oneTimePreKey?.let { ECPublicKey(b64Dec.decode(it.publicKeyBase64)) }

        val bundle = PreKeyBundle(
            peerBundle.registrationId,
            peerBundle.deviceId,
            otpId,
            otpPub,
            peerBundle.signedPreKeyId,
            signedPreKey,
            signedPreKeySig,
            identityKey,
            peerBundle.kyberPreKeyId,
            kyberPreKey,
            kyberPreKeySig
        )
        SessionBuilder(store, addr).process(bundle)
    }

    fun encryptDirect(
        peerUid: String,
        peerDeviceId: Int = DEFAULT_DEVICE_ID,
        plaintext: ByteArray
    ): SignalEncryptedEnvelope = synchronized(lock) {
        val addr = SignalProtocolAddress(peerUid, peerDeviceId)
        val cipherMessage: CiphertextMessage = SessionCipher(store, addr).encrypt(plaintext)
        val kind = if (cipherMessage.type == CiphertextMessage.PREKEY_TYPE) {
            EnvelopeKinds.SIGNAL_PREKEY
        } else {
            EnvelopeKinds.SIGNAL_MSG
        }
        SignalEncryptedEnvelope(
            envelopeKind = kind,
            ciphertextBase64 = b64Enc.encodeToString(cipherMessage.serialize())
        )
    }

    fun decryptDirect(
        senderUid: String,
        senderDeviceId: Int = DEFAULT_DEVICE_ID,
        envelopeKind: String,
        ciphertextBase64: String
    ): ByteArray = synchronized(lock) {
        val addr = SignalProtocolAddress(senderUid, senderDeviceId)
        val raw = b64Dec.decode(ciphertextBase64)
        val sessionCipher = SessionCipher(store, addr)
        return when (envelopeKind) {
            EnvelopeKinds.SIGNAL_PREKEY -> {
                sessionCipher.decrypt(PreKeySignalMessage(raw))
            }
            EnvelopeKinds.SIGNAL_MSG -> {
                sessionCipher.decrypt(SignalMessage(raw))
            }
            else -> {
                // Handles GROUP_SENDER_KEY and legacy labeled control envelopes that may carry
                // either a PreKeySignalMessage (initial session) or a SignalMessage (existing session).
                val preKeyMsg = try {
                    PreKeySignalMessage(raw)
                } catch (_: org.signal.libsignal.protocol.InvalidMessageException) {
                    null
                } catch (_: org.signal.libsignal.protocol.InvalidVersionException) {
                    null
                }
                if (preKeyMsg != null) {
                    sessionCipher.decrypt(preKeyMsg)
                } else {
                    sessionCipher.decrypt(SignalMessage(raw))
                }
            }
        }
    }

    // --- Group Sender Keys ---
    fun createSenderKeyDistribution(distributionId: String): String = synchronized(lock) {
        val uuid = UUID.fromString(distributionId)
        val skdm: SenderKeyDistributionMessage = GroupSessionBuilder(store).create(selfAddress, uuid)
        b64Enc.encodeToString(skdm.serialize())
    }

    fun processSenderKeyDistribution(
        senderUid: String,
        senderDeviceId: Int,
        distributionBase64: String
    ) = synchronized(lock) {
        val skdm = SenderKeyDistributionMessage(b64Dec.decode(distributionBase64))
        GroupSessionBuilder(store).process(SignalProtocolAddress(senderUid, senderDeviceId), skdm)
    }

    fun encryptGroup(distributionId: String, plaintext: ByteArray): SignalEncryptedEnvelope =
        synchronized(lock) {
            val uuid = UUID.fromString(distributionId)
            val msg = GroupCipher(store, selfAddress).encrypt(uuid, plaintext)
            SignalEncryptedEnvelope(
                envelopeKind = EnvelopeKinds.GROUP_MSG,
                ciphertextBase64 = b64Enc.encodeToString(msg.serialize())
            )
        }

    fun decryptGroup(
        senderUid: String,
        senderDeviceId: Int,
        ciphertextBase64: String
    ): ByteArray = synchronized(lock) {
        val raw = b64Dec.decode(ciphertextBase64)
        GroupCipher(store, SignalProtocolAddress(senderUid, senderDeviceId)).decrypt(raw)
    }

    // --- Safety Number Verification (60 digits, version 2) ---
    fun computeSafetyNumber(
        peerUid: String,
        peerName: String,
        peerDeviceId: Int = DEFAULT_DEVICE_ID,
        remoteIdentityOverride: IdentityKey? = null
    ): SafetyNumberInfo? = synchronized(lock) {
        val remoteKey = remoteIdentityOverride
            ?: store.getIdentity(SignalProtocolAddress(peerUid, peerDeviceId))
            ?: return null
        val localKey = store.identityKeyPair.publicKey
        val fingerprint = NumericFingerprintGenerator(FINGERPRINT_ITERATIONS).createFor(
            FINGERPRINT_VERSION,
            ownerUid.toByteArray(Charsets.UTF_8),
            localKey,
            peerUid.toByteArray(Charsets.UTF_8),
            remoteKey
        )
        val digits = fingerprint.displayableFingerprint.displayText
        val grouped = digits.chunked(5).joinToString(" ")
        SafetyNumberInfo(
            peerUid = peerUid,
            peerName = peerName,
            formatted60Digits = grouped,
            isVerified = store.isPeerVerified(peerUid, peerDeviceId),
            identityChanged = store.isIdentityChanged(peerUid, peerDeviceId)
        )
    }

    fun setPeerVerified(peerUid: String, verified: Boolean) = synchronized(lock) {
        store.setPeerVerified(peerUid, verified)
    }

    fun isIdentityChanged(peerUid: String, peerDeviceId: Int = DEFAULT_DEVICE_ID): Boolean =
        synchronized(lock) { store.isIdentityChanged(peerUid, peerDeviceId) }

    fun resetPeerSession(peerUid: String) = synchronized(lock) {
        store.deleteAllSessions(peerUid)
    }

    /**
     * Exports local Signal identity & prekey state into an encrypted JSON blob protected by
     * PBKDF2WithHmacSHA256 + AES-256-GCM. Passphrase is never stored or uploaded.
     */
    fun exportEncryptedBackup(passphrase: String): String = synchronized(lock) {
        val meta = persistence.getMeta(ownerUid)
            ?: throw IllegalStateException("No E2EE keys exist to back up.")
        val idKeyPair = store.identityKeyPair
        val signedArr = JSONArray()
        store.loadSignedPreKeys().forEach {
            signedArr.put(JSONObject().put("id", it.id).put("rec", b64Enc.encodeToString(it.serialize())))
        }
        val kyberArr = JSONArray()
        store.loadKyberPreKeys().forEach {
            kyberArr.put(JSONObject().put("id", it.id).put("rec", b64Enc.encodeToString(it.serialize())))
        }
        val preKeysArr = JSONArray()
        persistence.getAllPreKeys(ownerUid).forEach { (id, enc) ->
            preKeysArr.put(JSONObject().put("id", id).put("rec", b64Enc.encodeToString(cipher.decrypt(enc))))
        }

        val payload = JSONObject()
            .put("ownerUid", ownerUid)
            .put("deviceId", meta.deviceId)
            .put("registrationId", meta.registrationId)
            .put("activeSignedPreKeyId", meta.activeSignedPreKeyId)
            .put("activeKyberPreKeyId", meta.activeKyberPreKeyId)
            .put("nextPreKeyId", meta.nextPreKeyId)
            .put("identityKeyPair", b64Enc.encodeToString(idKeyPair.serialize()))
            .put("signedPreKeys", signedArr)
            .put("kyberPreKeys", kyberArr)
            .put("preKeys", preKeysArr)
            .toString()

        AttachmentAndBackupCrypto.encryptKeyBackup(payload, passphrase)
    }

    /**
     * Restores a passphrase-protected local Signal key backup onto this device.
     */
    fun importEncryptedBackup(backupJson: String, passphrase: String) = synchronized(lock) {
        val plaintext = AttachmentAndBackupCrypto.decryptKeyBackup(backupJson, passphrase)
        val obj = JSONObject(plaintext)
        val backupOwner = obj.getString("ownerUid")
        require(backupOwner == ownerUid) {
            "This backup belongs to a different account."
        }
        val now = System.currentTimeMillis()
        val devId = obj.getInt("deviceId")
        val meta = StoredMeta(
            ownerUid = ownerUid,
            deviceId = devId,
            registrationId = obj.getInt("registrationId"),
            activeSignedPreKeyId = obj.getInt("activeSignedPreKeyId"),
            activeKyberPreKeyId = obj.getInt("activeKyberPreKeyId"),
            nextPreKeyId = obj.getInt("nextPreKeyId"),
            lastKeyRotationMs = now,
            keyBundlePublished = false
        )
        persistence.wipeOwnerKeys(ownerUid)
        persistence.putMeta(meta)
        store.storeLocalIdentity(IdentityKeyPair(b64Dec.decode(obj.getString("identityKeyPair"))), devId)

        val signedArr = obj.getJSONArray("signedPreKeys")
        for (i in 0 until signedArr.length()) {
            val item = signedArr.getJSONObject(i)
            store.storeSignedPreKey(item.getInt("id"), SignedPreKeyRecord(b64Dec.decode(item.getString("rec"))))
        }
        val kyberArr = obj.getJSONArray("kyberPreKeys")
        for (i in 0 until kyberArr.length()) {
            val item = kyberArr.getJSONObject(i)
            store.storeKyberPreKey(item.getInt("id"), KyberPreKeyRecord(b64Dec.decode(item.getString("rec"))))
        }
        val preArr = obj.getJSONArray("preKeys")
        for (i in 0 until preArr.length()) {
            val item = preArr.getJSONObject(i)
            store.storePreKey(item.getInt("id"), PreKeyRecord(b64Dec.decode(item.getString("rec"))))
        }
    }

    companion object {
        const val DEFAULT_DEVICE_ID = 1
        private const val OTPK_BATCH_SIZE = 25
        private const val ROTATION_INTERVAL_MS = 7L * 24 * 60 * 60 * 1000 // 7 days
        private const val FINGERPRINT_ITERATIONS = 5200
        private const val FINGERPRINT_VERSION = 2
    }
}
