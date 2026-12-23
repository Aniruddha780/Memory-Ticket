package com.example.data.chat.crypto

import com.example.data.local.ChatE2eeDao
import com.example.data.local.E2eeIdentityEntity
import com.example.data.local.E2eeKyberPreKeyEntity
import com.example.data.local.E2eeMetaEntity
import com.example.data.local.E2eePreKeyEntity
import com.example.data.local.E2eeSenderKeyEntity
import com.example.data.local.E2eeSessionEntity
import com.example.data.local.E2eeSignedPreKeyEntity
import kotlinx.coroutines.runBlocking
import org.signal.libsignal.protocol.IdentityKey
import org.signal.libsignal.protocol.IdentityKeyPair
import org.signal.libsignal.protocol.InvalidKeyIdException
import org.signal.libsignal.protocol.NoSessionException
import org.signal.libsignal.protocol.SignalProtocolAddress
import org.signal.libsignal.protocol.ecc.ECPublicKey
import org.signal.libsignal.protocol.groups.state.SenderKeyRecord
import org.signal.libsignal.protocol.state.IdentityKeyStore
import org.signal.libsignal.protocol.state.KyberPreKeyRecord
import org.signal.libsignal.protocol.state.PreKeyRecord
import org.signal.libsignal.protocol.state.SessionRecord
import org.signal.libsignal.protocol.state.SignalProtocolStore
import org.signal.libsignal.protocol.state.SignedPreKeyRecord
import java.util.UUID

data class IdentityRecordData(
    val ownerUid: String,
    val name: String,
    val deviceId: Int,
    val encryptedBytes: ByteArray,
    val isSelf: Boolean,
    val isVerified: Boolean,
    val identityChanged: Boolean,
    val updatedAtMs: Long
)

data class StoredMeta(
    val ownerUid: String,
    val deviceId: Int,
    val registrationId: Int,
    val activeSignedPreKeyId: Int,
    val activeKyberPreKeyId: Int,
    val nextPreKeyId: Int,
    val lastKeyRotationMs: Long,
    val keyBundlePublished: Boolean
)

/**
 * Storage abstraction so Signal Protocol state can run against Room + AndroidKeyStore on Android
 * and in-memory + SoftwareTestCipher in fast JVM unit tests.
 */
interface SignalStatePersistence {
    fun getMeta(ownerUid: String): StoredMeta?
    fun putMeta(meta: StoredMeta)

    fun getIdentity(ownerUid: String, name: String, deviceId: Int): IdentityRecordData?
    fun putIdentity(record: IdentityRecordData)
    fun setPeerVerified(ownerUid: String, remoteUid: String, verified: Boolean, nowMs: Long)

    fun getPreKey(ownerUid: String, preKeyId: Int): ByteArray?
    fun putPreKey(ownerUid: String, preKeyId: Int, encrypted: ByteArray, nowMs: Long)
    fun removePreKey(ownerUid: String, preKeyId: Int)
    fun countPreKeys(ownerUid: String): Int
    fun getAllPreKeys(ownerUid: String): Map<Int, ByteArray>

    fun getSignedPreKey(ownerUid: String, id: Int): ByteArray?
    fun getAllSignedPreKeys(ownerUid: String): List<Pair<Int, ByteArray>>
    fun putSignedPreKey(ownerUid: String, id: Int, encrypted: ByteArray, nowMs: Long)
    fun removeSignedPreKey(ownerUid: String, id: Int)

    fun getKyberPreKey(ownerUid: String, id: Int): ByteArray?
    fun getAllKyberPreKeys(ownerUid: String): List<Pair<Int, ByteArray>>
    fun putKyberPreKey(ownerUid: String, id: Int, encrypted: ByteArray, nowMs: Long)
    fun markKyberPreKeyUsed(ownerUid: String, id: Int)

    fun getSession(ownerUid: String, name: String, deviceId: Int): ByteArray?
    fun getSubDeviceIds(ownerUid: String, name: String): List<Int>
    fun putSession(ownerUid: String, name: String, deviceId: Int, encrypted: ByteArray, nowMs: Long)
    fun deleteSession(ownerUid: String, name: String, deviceId: Int)
    fun deleteAllSessions(ownerUid: String, name: String)

    fun getSenderKey(ownerUid: String, senderName: String, deviceId: Int, distributionId: String): ByteArray?
    fun putSenderKey(ownerUid: String, senderName: String, deviceId: Int, distributionId: String, encrypted: ByteArray, nowMs: Long)

    fun wipeOwnerKeys(ownerUid: String)
}

/**
 * Room-backed implementation storing ONLY AES-256-GCM wrapped blobs (via AndroidKeystoreCipher).
 */
class RoomSignalStatePersistence(
    private val dao: ChatE2eeDao
) : SignalStatePersistence {

    override fun getMeta(ownerUid: String): StoredMeta? = runBlocking {
        dao.getMeta(ownerUid)?.let {
            StoredMeta(
                ownerUid = it.ownerUid,
                deviceId = it.deviceId,
                registrationId = it.registrationId,
                activeSignedPreKeyId = it.activeSignedPreKeyId,
                activeKyberPreKeyId = it.activeKyberPreKeyId,
                nextPreKeyId = it.nextPreKeyId,
                lastKeyRotationMs = it.lastKeyRotationMs,
                keyBundlePublished = it.keyBundlePublished
            )
        }
    }

    override fun putMeta(meta: StoredMeta) = runBlocking {
        dao.upsertMeta(
            E2eeMetaEntity(
                ownerUid = meta.ownerUid,
                deviceId = meta.deviceId,
                registrationId = meta.registrationId,
                activeSignedPreKeyId = meta.activeSignedPreKeyId,
                activeKyberPreKeyId = meta.activeKyberPreKeyId,
                nextPreKeyId = meta.nextPreKeyId,
                lastKeyRotationMs = meta.lastKeyRotationMs,
                keyBundlePublished = meta.keyBundlePublished
            )
        )
    }

    override fun getIdentity(ownerUid: String, name: String, deviceId: Int): IdentityRecordData? = runBlocking {
        dao.getIdentity(ownerUid, name, deviceId)?.let {
            IdentityRecordData(
                ownerUid = it.ownerUid,
                name = it.remoteAddressName,
                deviceId = it.remoteDeviceId,
                encryptedBytes = it.encryptedKeyBytes,
                isSelf = it.isSelf,
                isVerified = it.isVerified,
                identityChanged = it.identityChanged,
                updatedAtMs = it.updatedAtMs
            )
        }
    }

    override fun putIdentity(record: IdentityRecordData) = runBlocking {
        dao.upsertIdentity(
            E2eeIdentityEntity(
                ownerUid = record.ownerUid,
                remoteAddressName = record.name,
                remoteDeviceId = record.deviceId,
                encryptedKeyBytes = record.encryptedBytes,
                isSelf = record.isSelf,
                isVerified = record.isVerified,
                identityChanged = record.identityChanged,
                updatedAtMs = record.updatedAtMs
            )
        )
    }

    override fun setPeerVerified(ownerUid: String, remoteUid: String, verified: Boolean, nowMs: Long) = runBlocking {
        dao.setPeerVerified(ownerUid, remoteUid, verified, nowMs)
    }

    override fun getPreKey(ownerUid: String, preKeyId: Int): ByteArray? = runBlocking {
        dao.getPreKey(ownerUid, preKeyId)?.encryptedRecord
    }

    override fun putPreKey(ownerUid: String, preKeyId: Int, encrypted: ByteArray, nowMs: Long) = runBlocking {
        dao.upsertPreKey(E2eePreKeyEntity(ownerUid, preKeyId, encrypted, nowMs))
    }

    override fun removePreKey(ownerUid: String, preKeyId: Int) = runBlocking {
        dao.deletePreKey(ownerUid, preKeyId)
    }

    override fun countPreKeys(ownerUid: String): Int = runBlocking {
        dao.countPreKeys(ownerUid)
    }

    override fun getAllPreKeys(ownerUid: String): Map<Int, ByteArray> = runBlocking {
        dao.getAllPreKeysForOwner(ownerUid).associate { it.preKeyId to it.encryptedRecord }
    }

    override fun getSignedPreKey(ownerUid: String, id: Int): ByteArray? = runBlocking {
        dao.getSignedPreKey(ownerUid, id)?.encryptedRecord
    }

    override fun getAllSignedPreKeys(ownerUid: String): List<Pair<Int, ByteArray>> = runBlocking {
        dao.getAllSignedPreKeys(ownerUid).map { it.signedPreKeyId to it.encryptedRecord }
    }

    override fun putSignedPreKey(ownerUid: String, id: Int, encrypted: ByteArray, nowMs: Long) = runBlocking {
        dao.upsertSignedPreKey(E2eeSignedPreKeyEntity(ownerUid, id, encrypted, nowMs))
    }

    override fun removeSignedPreKey(ownerUid: String, id: Int) = runBlocking {
        dao.deleteSignedPreKey(ownerUid, id)
    }

    override fun getKyberPreKey(ownerUid: String, id: Int): ByteArray? = runBlocking {
        dao.getKyberPreKey(ownerUid, id)?.encryptedRecord
    }

    override fun getAllKyberPreKeys(ownerUid: String): List<Pair<Int, ByteArray>> = runBlocking {
        dao.getAllKyberPreKeys(ownerUid).map { it.kyberPreKeyId to it.encryptedRecord }
    }

    override fun putKyberPreKey(ownerUid: String, id: Int, encrypted: ByteArray, nowMs: Long) = runBlocking {
        dao.upsertKyberPreKey(E2eeKyberPreKeyEntity(ownerUid, id, encrypted, isUsed = false, createdAtMs = nowMs))
    }

    override fun markKyberPreKeyUsed(ownerUid: String, id: Int) = runBlocking {
        dao.markKyberPreKeyUsed(ownerUid, id)
    }

    override fun getSession(ownerUid: String, name: String, deviceId: Int): ByteArray? = runBlocking {
        dao.getSession(ownerUid, name, deviceId)?.encryptedRecord
    }

    override fun getSubDeviceIds(ownerUid: String, name: String): List<Int> = runBlocking {
        dao.getSubDeviceSessionIds(ownerUid, name)
    }

    override fun putSession(ownerUid: String, name: String, deviceId: Int, encrypted: ByteArray, nowMs: Long) = runBlocking {
        dao.upsertSession(E2eeSessionEntity(ownerUid, name, deviceId, encrypted, nowMs))
    }

    override fun deleteSession(ownerUid: String, name: String, deviceId: Int) = runBlocking {
        dao.deleteSession(ownerUid, name, deviceId)
    }

    override fun deleteAllSessions(ownerUid: String, name: String) = runBlocking {
        dao.deleteAllSessionsForName(ownerUid, name)
    }

    override fun getSenderKey(ownerUid: String, senderName: String, deviceId: Int, distributionId: String): ByteArray? = runBlocking {
        dao.getSenderKey(ownerUid, senderName, deviceId, distributionId)?.encryptedRecord
    }

    override fun putSenderKey(
        ownerUid: String,
        senderName: String,
        deviceId: Int,
        distributionId: String,
        encrypted: ByteArray,
        nowMs: Long
    ) = runBlocking {
        dao.upsertSenderKey(E2eeSenderKeyEntity(ownerUid, senderName, deviceId, distributionId, encrypted, nowMs))
    }

    override fun wipeOwnerKeys(ownerUid: String) = runBlocking {
        dao.wipeKeysForOwner(ownerUid)
    }
}

/**
 * In-memory implementation strictly for local JVM unit tests.
 */
class InMemorySignalStatePersistence : SignalStatePersistence {
    private val meta = mutableMapOf<String, StoredMeta>()
    private val identities = mutableMapOf<Triple<String, String, Int>, IdentityRecordData>()
    private val preKeys = mutableMapOf<Pair<String, Int>, ByteArray>()
    private val signedPreKeys = mutableMapOf<Pair<String, Int>, ByteArray>()
    private val kyberPreKeys = mutableMapOf<Pair<String, Int>, ByteArray>()
    private val usedKyber = mutableSetOf<Pair<String, Int>>()
    private val sessions = mutableMapOf<Triple<String, String, Int>, ByteArray>()
    private val senderKeys = mutableMapOf<String, ByteArray>()

    override fun getMeta(ownerUid: String): StoredMeta? = meta[ownerUid]
    override fun putMeta(meta: StoredMeta) { this.meta[meta.ownerUid] = meta }

    override fun getIdentity(ownerUid: String, name: String, deviceId: Int): IdentityRecordData? =
        identities[Triple(ownerUid, name, deviceId)]

    override fun putIdentity(record: IdentityRecordData) {
        identities[Triple(record.ownerUid, record.name, record.deviceId)] = record
    }

    override fun setPeerVerified(ownerUid: String, remoteUid: String, verified: Boolean, nowMs: Long) {
        identities.keys.filter { it.first == ownerUid && it.second == remoteUid }.forEach { key ->
            val old = identities[key] ?: return@forEach
            if (!old.isSelf) {
                identities[key] = old.copy(isVerified = verified, identityChanged = false, updatedAtMs = nowMs)
            }
        }
    }

    override fun getPreKey(ownerUid: String, preKeyId: Int): ByteArray? = preKeys[ownerUid to preKeyId]
    override fun putPreKey(ownerUid: String, preKeyId: Int, encrypted: ByteArray, nowMs: Long) {
        preKeys[ownerUid to preKeyId] = encrypted
    }
    override fun removePreKey(ownerUid: String, preKeyId: Int) { preKeys.remove(ownerUid to preKeyId) }
    override fun countPreKeys(ownerUid: String): Int = preKeys.keys.count { it.first == ownerUid }
    override fun getAllPreKeys(ownerUid: String): Map<Int, ByteArray> =
        preKeys.filterKeys { it.first == ownerUid }.mapKeys { it.key.second }

    override fun getSignedPreKey(ownerUid: String, id: Int): ByteArray? = signedPreKeys[ownerUid to id]
    override fun getAllSignedPreKeys(ownerUid: String): List<Pair<Int, ByteArray>> =
        signedPreKeys.filterKeys { it.first == ownerUid }.map { it.key.second to it.value }
    override fun putSignedPreKey(ownerUid: String, id: Int, encrypted: ByteArray, nowMs: Long) {
        signedPreKeys[ownerUid to id] = encrypted
    }
    override fun removeSignedPreKey(ownerUid: String, id: Int) { signedPreKeys.remove(ownerUid to id) }

    override fun getKyberPreKey(ownerUid: String, id: Int): ByteArray? = kyberPreKeys[ownerUid to id]
    override fun getAllKyberPreKeys(ownerUid: String): List<Pair<Int, ByteArray>> =
        kyberPreKeys.filterKeys { it.first == ownerUid }.map { it.key.second to it.value }
    override fun putKyberPreKey(ownerUid: String, id: Int, encrypted: ByteArray, nowMs: Long) {
        kyberPreKeys[ownerUid to id] = encrypted
    }
    override fun markKyberPreKeyUsed(ownerUid: String, id: Int) { usedKyber.add(ownerUid to id) }

    override fun getSession(ownerUid: String, name: String, deviceId: Int): ByteArray? =
        sessions[Triple(ownerUid, name, deviceId)]
    override fun getSubDeviceIds(ownerUid: String, name: String): List<Int> =
        sessions.keys.filter { it.first == ownerUid && it.second == name && it.third != 1 }.map { it.third }
    override fun putSession(ownerUid: String, name: String, deviceId: Int, encrypted: ByteArray, nowMs: Long) {
        sessions[Triple(ownerUid, name, deviceId)] = encrypted
    }
    override fun deleteSession(ownerUid: String, name: String, deviceId: Int) {
        sessions.remove(Triple(ownerUid, name, deviceId))
    }
    override fun deleteAllSessions(ownerUid: String, name: String) {
        sessions.keys.filter { it.first == ownerUid && it.second == name }.toList().forEach { sessions.remove(it) }
    }

    override fun getSenderKey(ownerUid: String, senderName: String, deviceId: Int, distributionId: String): ByteArray? =
        senderKeys["$ownerUid|$senderName|$deviceId|$distributionId"]
    override fun putSenderKey(
        ownerUid: String,
        senderName: String,
        deviceId: Int,
        distributionId: String,
        encrypted: ByteArray,
        nowMs: Long
    ) {
        senderKeys["$ownerUid|$senderName|$deviceId|$distributionId"] = encrypted
    }

    override fun wipeOwnerKeys(ownerUid: String) {
        meta.remove(ownerUid)
        identities.keys.filter { it.first == ownerUid }.toList().forEach { identities.remove(it) }
        preKeys.keys.filter { it.first == ownerUid }.toList().forEach { preKeys.remove(it) }
        signedPreKeys.keys.filter { it.first == ownerUid }.toList().forEach { signedPreKeys.remove(it) }
        kyberPreKeys.keys.filter { it.first == ownerUid }.toList().forEach { kyberPreKeys.remove(it) }
        sessions.keys.filter { it.first == ownerUid }.toList().forEach { sessions.remove(it) }
        senderKeys.keys.filter { it.startsWith("$ownerUid|") }.toList().forEach { senderKeys.remove(it) }
    }
}

/**
 * Full libsignal-android SignalProtocolStore implementation backed by encrypted local storage.
 * Uses Trust-On-First-Use (TOFU) with explicit identity-change flagging so the UI immediately
 * warns the user whenever a contact reinstalls or switches devices.
 */
class EncryptedSignalProtocolStore(
    private val ownerUid: String,
    private val persistence: SignalStatePersistence,
    private val cipher: LocalAtRestCipher,
    private val onIdentityChanged: (peerUid: String) -> Unit = {}
) : SignalProtocolStore {

    fun storeLocalIdentity(keyPair: IdentityKeyPair, deviceId: Int) {
        persistence.putIdentity(
            IdentityRecordData(
                ownerUid = ownerUid,
                name = ownerUid,
                deviceId = deviceId,
                encryptedBytes = cipher.encrypt(keyPair.serialize()),
                isSelf = true,
                isVerified = true,
                identityChanged = false,
                updatedAtMs = System.currentTimeMillis()
            )
        )
    }

    fun hasLocalIdentity(deviceId: Int): Boolean {
        val row = persistence.getIdentity(ownerUid, ownerUid, deviceId)
        return row != null && row.isSelf
    }

    override fun getIdentityKeyPair(): IdentityKeyPair {
        val meta = persistence.getMeta(ownerUid)
            ?: throw IllegalStateException("E2EE identity metadata not initialized.")
        val row = persistence.getIdentity(ownerUid, ownerUid, meta.deviceId)
            ?: throw IllegalStateException("Local E2EE identity keypair missing.")
        return IdentityKeyPair(cipher.decrypt(row.encryptedBytes))
    }

    override fun getLocalRegistrationId(): Int {
        return persistence.getMeta(ownerUid)?.registrationId
            ?: throw IllegalStateException("E2EE registration ID not initialized.")
    }

    override fun saveIdentity(
        address: SignalProtocolAddress,
        identityKey: IdentityKey
    ): IdentityKeyStore.IdentityChange {
        val existing = persistence.getIdentity(ownerUid, address.name, address.deviceId)
        val newBytes = identityKey.serialize()
        if (existing != null && !existing.isSelf) {
            val prevBytes = cipher.decrypt(existing.encryptedBytes)
            if (!prevBytes.contentEquals(newBytes)) {
                persistence.putIdentity(
                    IdentityRecordData(
                        ownerUid = ownerUid,
                        name = address.name,
                        deviceId = address.deviceId,
                        encryptedBytes = cipher.encrypt(newBytes),
                        isSelf = false,
                        isVerified = false,
                        identityChanged = true,
                        updatedAtMs = System.currentTimeMillis()
                    )
                )
                onIdentityChanged(address.name)
                return IdentityKeyStore.IdentityChange.REPLACED_EXISTING
            }
            return IdentityKeyStore.IdentityChange.NEW_OR_UNCHANGED
        }
        persistence.putIdentity(
            IdentityRecordData(
                ownerUid = ownerUid,
                name = address.name,
                deviceId = address.deviceId,
                encryptedBytes = cipher.encrypt(newBytes),
                isSelf = false,
                isVerified = false,
                identityChanged = false,
                updatedAtMs = System.currentTimeMillis()
            )
        )
        return IdentityKeyStore.IdentityChange.NEW_OR_UNCHANGED
    }

    /**
     * TOFU trust policy: trust first seen identity and allow session re-establishment after
     * recording the change so users still receive a prominent "Safety number changed" warning.
     * Strict manual block on changed identity can be applied in the UI when desired.
     */
    override fun isTrustedIdentity(
        address: SignalProtocolAddress,
        identityKey: IdentityKey,
        direction: IdentityKeyStore.Direction
    ): Boolean {
        val existing = persistence.getIdentity(ownerUid, address.name, address.deviceId)
            ?: return true
        if (existing.isSelf) {
            return IdentityKeyPair(cipher.decrypt(existing.encryptedBytes)).publicKey == identityKey
        }
        val storedKey = IdentityKey(cipher.decrypt(existing.encryptedBytes))
        return if (storedKey == identityKey) {
            true
        } else {
            // Flag the change immediately on incoming/outgoing mismatch, while still allowing
            // Signal's SessionBuilder/SessionCipher to rotate cleanly once updated.
            saveIdentity(address, identityKey)
            true
        }
    }

    override fun getIdentity(address: SignalProtocolAddress): IdentityKey? {
        val row = persistence.getIdentity(ownerUid, address.name, address.deviceId) ?: return null
        val bytes = cipher.decrypt(row.encryptedBytes)
        return if (row.isSelf) {
            IdentityKeyPair(bytes).publicKey
        } else {
            IdentityKey(bytes)
        }
    }

    fun isIdentityChanged(remoteUid: String, remoteDeviceId: Int): Boolean {
        return persistence.getIdentity(ownerUid, remoteUid, remoteDeviceId)?.identityChanged == true
    }

    fun isPeerVerified(remoteUid: String, remoteDeviceId: Int): Boolean {
        return persistence.getIdentity(ownerUid, remoteUid, remoteDeviceId)?.isVerified == true
    }

    fun setPeerVerified(remoteUid: String, verified: Boolean) {
        persistence.setPeerVerified(ownerUid, remoteUid, verified, System.currentTimeMillis())
    }

    // --- One-time PreKeys ---
    override fun loadPreKey(preKeyId: Int): PreKeyRecord {
        val raw = persistence.getPreKey(ownerUid, preKeyId)
            ?: throw InvalidKeyIdException("Missing prekey $preKeyId")
        return PreKeyRecord(cipher.decrypt(raw))
    }

    override fun storePreKey(preKeyId: Int, record: PreKeyRecord) {
        persistence.putPreKey(ownerUid, preKeyId, cipher.encrypt(record.serialize()), System.currentTimeMillis())
    }

    override fun containsPreKey(preKeyId: Int): Boolean =
        persistence.getPreKey(ownerUid, preKeyId) != null

    override fun removePreKey(preKeyId: Int) {
        persistence.removePreKey(ownerUid, preKeyId)
    }

    // --- Signed PreKeys ---
    override fun loadSignedPreKey(signedPreKeyId: Int): SignedPreKeyRecord {
        val raw = persistence.getSignedPreKey(ownerUid, signedPreKeyId)
            ?: throw InvalidKeyIdException("Missing signed prekey $signedPreKeyId")
        return SignedPreKeyRecord(cipher.decrypt(raw))
    }

    override fun loadSignedPreKeys(): List<SignedPreKeyRecord> =
        persistence.getAllSignedPreKeys(ownerUid).map { SignedPreKeyRecord(cipher.decrypt(it.second)) }

    override fun storeSignedPreKey(signedPreKeyId: Int, record: SignedPreKeyRecord) {
        persistence.putSignedPreKey(ownerUid, signedPreKeyId, cipher.encrypt(record.serialize()), System.currentTimeMillis())
    }

    override fun containsSignedPreKey(signedPreKeyId: Int): Boolean =
        persistence.getSignedPreKey(ownerUid, signedPreKeyId) != null

    override fun removeSignedPreKey(signedPreKeyId: Int) {
        persistence.removeSignedPreKey(ownerUid, signedPreKeyId)
    }

    // --- Kyber Post-Quantum PreKeys ---
    override fun loadKyberPreKey(kyberPreKeyId: Int): KyberPreKeyRecord {
        val raw = persistence.getKyberPreKey(ownerUid, kyberPreKeyId)
            ?: throw InvalidKeyIdException("Missing Kyber prekey $kyberPreKeyId")
        return KyberPreKeyRecord(cipher.decrypt(raw))
    }

    override fun loadKyberPreKeys(): List<KyberPreKeyRecord> =
        persistence.getAllKyberPreKeys(ownerUid).map { KyberPreKeyRecord(cipher.decrypt(it.second)) }

    override fun storeKyberPreKey(kyberPreKeyId: Int, record: KyberPreKeyRecord) {
        persistence.putKyberPreKey(ownerUid, kyberPreKeyId, cipher.encrypt(record.serialize()), System.currentTimeMillis())
    }

    override fun containsKyberPreKey(kyberPreKeyId: Int): Boolean =
        persistence.getKyberPreKey(ownerUid, kyberPreKeyId) != null

    override fun markKyberPreKeyUsed(kyberPreKeyId: Int, signedPreKeyId: Int, baseKey: ECPublicKey) {
        // Last-resort Kyber prekeys stay decryptable for concurrent offline PQXDH handshakes;
        // we mark usage in metadata for scheduled rotation.
        persistence.markKyberPreKeyUsed(ownerUid, kyberPreKeyId)
    }

    // --- Double Ratchet Sessions ---
    override fun loadSession(address: SignalProtocolAddress): SessionRecord {
        val raw = persistence.getSession(ownerUid, address.name, address.deviceId)
        return if (raw != null) SessionRecord(cipher.decrypt(raw)) else SessionRecord()
    }

    override fun loadExistingSessions(addresses: List<SignalProtocolAddress>): List<SessionRecord> {
        return addresses.map { addr ->
            val raw = persistence.getSession(ownerUid, addr.name, addr.deviceId)
                ?: throw NoSessionException("No session for $addr")
            SessionRecord(cipher.decrypt(raw))
        }
    }

    override fun getSubDeviceSessions(name: String): List<Int> =
        persistence.getSubDeviceIds(ownerUid, name)

    override fun storeSession(address: SignalProtocolAddress, record: SessionRecord) {
        persistence.putSession(
            ownerUid,
            address.name,
            address.deviceId,
            cipher.encrypt(record.serialize()),
            System.currentTimeMillis()
        )
    }

    override fun containsSession(address: SignalProtocolAddress): Boolean {
        val raw = persistence.getSession(ownerUid, address.name, address.deviceId) ?: return false
        return SessionRecord(cipher.decrypt(raw)).hasSenderChain()
    }

    override fun deleteSession(address: SignalProtocolAddress) {
        persistence.deleteSession(ownerUid, address.name, address.deviceId)
    }

    override fun deleteAllSessions(name: String) {
        persistence.deleteAllSessions(ownerUid, name)
    }

    // --- Group Sender Keys ---
    override fun storeSenderKey(
        sender: SignalProtocolAddress,
        distributionId: UUID,
        record: SenderKeyRecord
    ) {
        persistence.putSenderKey(
            ownerUid = ownerUid,
            senderName = sender.name,
            deviceId = sender.deviceId,
            distributionId = distributionId.toString(),
            encrypted = cipher.encrypt(record.serialize()),
            nowMs = System.currentTimeMillis()
        )
    }

    override fun loadSenderKey(
        sender: SignalProtocolAddress,
        distributionId: UUID
    ): SenderKeyRecord? {
        val raw = persistence.getSenderKey(ownerUid, sender.name, sender.deviceId, distributionId.toString())
            ?: return null
        return SenderKeyRecord(cipher.decrypt(raw))
    }
}
