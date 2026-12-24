package com.example

import com.example.data.chat.E2eePayload
import com.example.data.chat.PayloadKinds
import com.example.data.chat.ReactionsCodec
import com.example.data.chat.SharedTicketSnapshot
import com.example.data.chat.crypto.AttachmentAndBackupCrypto
import com.example.data.chat.crypto.InMemorySignalStatePersistence
import com.example.data.chat.crypto.SignalCryptoManager
import com.example.data.chat.crypto.SoftwareTestCipher
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.signal.libsignal.protocol.DuplicateMessageException
import org.signal.libsignal.protocol.IdentityKey
import java.util.Base64
import java.util.UUID

/**
 * Verifies the real Signal Protocol (org.signal:libsignal-client:0.86.5) Rust cryptographic
 * engine wired into Ticket Memories — PQXDH (Kyber-1024 + X3DH), Double Ratchet, Group
 * Sender Keys, safety numbers, identity-change alerts, encrypted attachments, and backups.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class E2eeSignalProtocolTest {

    private fun newManager(uid: String, onChange: (String) -> Unit = {}): SignalCryptoManager =
        SignalCryptoManager(
            ownerUid = uid,
            persistence = InMemorySignalStatePersistence(),
            cipher = SoftwareTestCipher(),
            deviceId = 1,
            onIdentityChanged = onChange
        )

    @Test
    fun pqxdhSession_doubleRatchet_and_forwardSecrecy_workEndToEnd() {
        val alice = newManager("alice_uid")
        val bob = newManager("bob_uid")

        alice.ensureInitialized("Alice")
        val bobInit = bob.ensureInitialized("Bob")

        // Alice establishes PQXDH session with Bob's public bundle + 1 OTPK while Bob is offline
        alice.processPreKeyBundle(bobInit.publicBundle, bobInit.oneTimePreKeys.first())

        val samePlaintext = "Meet at Grand Bijou at 8pm!"
        val env1 = alice.encryptDirect("bob_uid", 1, samePlaintext.toByteArray(Charsets.UTF_8))
        val env2 = alice.encryptDirect("bob_uid", 1, samePlaintext.toByteArray(Charsets.UTF_8))

        // Forward secrecy / randomized ratcheting: identical plaintext yields distinct ciphertexts
        assertNotEquals(env1.ciphertextBase64, env2.ciphertextBase64)

        // Bob comes back online and decrypts both pending envelopes in order
        val dec1 = String(bob.decryptDirect("alice_uid", 1, env1.envelopeKind, env1.ciphertextBase64), Charsets.UTF_8)
        val dec2 = String(bob.decryptDirect("alice_uid", 1, env2.envelopeKind, env2.ciphertextBase64), Charsets.UTF_8)
        assertEquals(samePlaintext, dec1)
        assertEquals(samePlaintext, dec2)

        // Bob replies; Alice decrypts
        val replyText = "On my way with the tickets!"
        val envReply = bob.encryptDirect("alice_uid", 1, replyText.toByteArray(Charsets.UTF_8))
        val decReply = String(alice.decryptDirect("bob_uid", 1, envReply.envelopeKind, envReply.ciphertextBase64), Charsets.UTF_8)
        assertEquals(replyText, decReply)
    }

    @Test(expected = DuplicateMessageException::class)
    fun replayingAlreadyDecryptedEnvelope_isRejectedBySignalRatchet() {
        val alice = newManager("alice_uid")
        val bob = newManager("bob_uid")

        alice.ensureInitialized("Alice")
        val bobInit = bob.ensureInitialized("Bob")
        alice.processPreKeyBundle(bobInit.publicBundle, bobInit.oneTimePreKeys.first())

        val env = alice.encryptDirect("bob_uid", 1, "one-time secret".toByteArray(Charsets.UTF_8))
        bob.decryptDirect("alice_uid", 1, env.envelopeKind, env.ciphertextBase64)
        // Replaying the exact same ciphertext MUST throw DuplicateMessageException
        bob.decryptDirect("alice_uid", 1, env.envelopeKind, env.ciphertextBase64)
    }

    @Test
    fun groupSenderKeys_encryptOnce_decryptForAllMembers() {
        val alice = newManager("alice_uid")
        val bob = newManager("bob_uid")
        val carol = newManager("carol_uid")

        alice.ensureInitialized("Alice")
        bob.ensureInitialized("Bob")
        carol.ensureInitialized("Carol")

        val distId = UUID.randomUUID().toString()
        val skdm = alice.createSenderKeyDistribution(distId)

        bob.processSenderKeyDistribution("alice_uid", 1, skdm)
        carol.processSenderKeyDistribution("alice_uid", 1, skdm)

        val groupPlaintext = "Trip crew: ferry tickets booked!"
        val groupEnv = alice.encryptGroup(distId, groupPlaintext.toByteArray(Charsets.UTF_8))

        val bobDec = String(bob.decryptGroup("alice_uid", 1, groupEnv.ciphertextBase64), Charsets.UTF_8)
        val carolDec = String(carol.decryptGroup("alice_uid", 1, groupEnv.ciphertextBase64), Charsets.UTF_8)

        assertEquals(groupPlaintext, bobDec)
        assertEquals(groupPlaintext, carolDec)
    }

    @Test
    fun safetyNumber_matchesOnBothDevices_andFlagsIdentityChange() {
        var aliceSawChange = false
        val alice = newManager("alice_uid") { peer -> if (peer == "bob_uid") aliceSawChange = true }
        val bob = newManager("bob_uid")

        val aliceInit = alice.ensureInitialized("Alice")
        val bobInit = bob.ensureInitialized("Bob")

        val bobKey = IdentityKey(Base64.getDecoder().decode(bobInit.publicBundle.identityKeyBase64))
        val aliceKey = IdentityKey(Base64.getDecoder().decode(aliceInit.publicBundle.identityKeyBase64))

        val snAlice = alice.computeSafetyNumber("bob_uid", "Bob", remoteIdentityOverride = bobKey)
        val snBob = bob.computeSafetyNumber("alice_uid", "Alice", remoteIdentityOverride = aliceKey)
        assertNotNull(snAlice)
        assertNotNull(snBob)
        assertEquals(snAlice!!.formatted60Digits, snBob!!.formatted60Digits)
        assertEquals(60, snAlice.formatted60Digits.replace(" ", "").length)

        // Establish session, then simulate Bob reinstalling with brand new keys
        alice.processPreKeyBundle(bobInit.publicBundle, bobInit.oneTimePreKeys.first())
        assertFalse(aliceSawChange)

        val bobReinstalled = newManager("bob_uid")
        val bobNewInit = bobReinstalled.ensureInitialized("Bob")
        alice.processPreKeyBundle(bobNewInit.publicBundle, bobNewInit.oneTimePreKeys.first())

        assertTrue(aliceSawChange)
        assertTrue(alice.isIdentityChanged("bob_uid"))
    }

    @Test
    fun attachmentEncryption_roundTrips_andRejectsTamperedCiphertext() {
        val original = ByteArray(1024) { (it * 31 % 256).toByte() }
        val encrypted = AttachmentAndBackupCrypto.encryptAttachment(original)

        assertFalse(original.contentEquals(encrypted.ciphertext))

        val decrypted = AttachmentAndBackupCrypto.decryptAttachment(
            ciphertext = encrypted.ciphertext,
            keyBase64 = encrypted.keyBase64,
            ivBase64 = encrypted.ivBase64,
            expectedSha256Hex = encrypted.sha256Hex
        )
        assertArrayEquals(original, decrypted)

        // Flip 1 byte in ciphertext — MUST fail SHA-256 verification
        val tampered = encrypted.ciphertext.copyOf().apply { this[0] = (this[0].toInt() xor 0xFF).toByte() }
        var threw = false
        try {
            AttachmentAndBackupCrypto.decryptAttachment(
                ciphertext = tampered,
                keyBase64 = encrypted.keyBase64,
                ivBase64 = encrypted.ivBase64,
                expectedSha256Hex = encrypted.sha256Hex
            )
        } catch (_: SecurityException) {
            threw = true
        }
        assertTrue("Tampered ciphertext must be rejected", threw)
    }

    @Test
    fun encryptedKeyBackup_restoresIdentity_andRejectsWrongPassphrase() {
        val original = newManager("alice_uid")
        val initBundle = original.ensureInitialized("Alice").publicBundle
        val backupJson = original.exportEncryptedBackup("correct-horse-battery")

        val restored = newManager("alice_uid")
        restored.importEncryptedBackup(backupJson, "correct-horse-battery")
        assertEquals(initBundle.identityKeyBase64, restored.buildPublicBundle("Alice").identityKeyBase64)

        var wrongFailed = false
        try {
            newManager("alice_uid").importEncryptedBackup(backupJson, "wrong-passphrase")
        } catch (_: Exception) {
            wrongFailed = true
        }
        assertTrue("Wrong passphrase must fail decryption", wrongFailed)
    }

    @Test
    fun wirePayload_ticketSnapshot_andReactions_roundTripCleanly() {
        val ticket = SharedTicketSnapshot(
            ticketId = "42",
            title = "Midnight in Lisbon",
            subtitle = "Grand Bijou",
            dateLabel = "Dec 23, 2026",
            location = "Screen 04",
            themeName = "CREAM_CLASSIC",
            categoryName = "Cinema",
            unlockCode = "CIN-420099"
        )
        val payload = E2eePayload(
            kind = PayloadKinds.TICKET,
            messageId = "msg_1",
            conversationId = "alice_bob",
            senderName = "Alice",
            text = "Saved this for us",
            ticketJson = ticket.toJson(),
            timestampMs = 1_700_000_000_000L
        )
        val decoded = E2eePayload.fromJsonString(payload.toJsonString())
        assertEquals(PayloadKinds.TICKET, decoded.kind)
        assertEquals("Midnight in Lisbon", SharedTicketSnapshot.fromJson(decoded.ticketJson)?.title)

        val (afterAdd, removedAdd) = ReactionsCodec.toggle("{}", "❤️", "alice")
        assertFalse(removedAdd)
        assertEquals(listOf("alice"), ReactionsCodec.decode(afterAdd)["❤️"])
        val (afterRemove, removedRem) = ReactionsCodec.toggle(afterAdd, "❤️", "alice")
        assertTrue(removedRem)
        assertTrue(ReactionsCodec.decode(afterRemove).isEmpty())
    }

    @Test
    fun groupSenderKey_overExistingOneToOneSession_decryptsCleanly() {
        val alice = newManager("alice_uid")
        val bob = newManager("bob_uid")

        alice.ensureInitialized("Alice")
        val bobInit = bob.ensureInitialized("Bob")

        // Establish 1:1 session first and exchange a message so subsequent encryptDirect uses SIGNAL_MSG
        alice.processPreKeyBundle(bobInit.publicBundle, bobInit.oneTimePreKeys.first())
        val first = alice.encryptDirect("bob_uid", 1, "hello".toByteArray(Charsets.UTF_8))
        bob.decryptDirect("alice_uid", 1, first.envelopeKind, first.ciphertextBase64)
        val reply = bob.encryptDirect("alice_uid", 1, "hey!".toByteArray(Charsets.UTF_8))
        alice.decryptDirect("bob_uid", 1, reply.envelopeKind, reply.ciphertextBase64)

        // Now Alice sends a SenderKeyDistributionMessage labeled as GROUP_SENDER_KEY
        val distId = UUID.randomUUID().toString()
        val skdm = alice.createSenderKeyDistribution(distId)
        val distPayload = E2eePayload(
            kind = PayloadKinds.SENDER_KEY_DIST,
            messageId = "skd_1",
            conversationId = "grp_test",
            senderName = "Alice",
            distributionId = distId,
            senderKeyDistBase64 = skdm
        ).toJsonString().toByteArray(Charsets.UTF_8)
        val wrappedDist = alice.encryptDirect("bob_uid", 1, distPayload)
        assertEquals(com.example.data.chat.EnvelopeKinds.SIGNAL_MSG, wrappedDist.envelopeKind)

        // Decrypting with GROUP_SENDER_KEY label MUST succeed even when wrapped in SignalMessage
        val decBytes = bob.decryptDirect(
            senderUid = "alice_uid",
            senderDeviceId = 1,
            envelopeKind = com.example.data.chat.EnvelopeKinds.GROUP_SENDER_KEY,
            ciphertextBase64 = wrappedDist.ciphertextBase64
        )
        val decoded = E2eePayload.fromJsonString(String(decBytes, Charsets.UTF_8))
        assertEquals(PayloadKinds.SENDER_KEY_DIST, decoded.kind)
        bob.processSenderKeyDistribution("alice_uid", 1, decoded.senderKeyDistBase64!!)

        // Group text + group edit both decrypt cleanly with GROUP_MSG envelope kind
        val gMsg = alice.encryptGroup(distId, "Original group msg".toByteArray(Charsets.UTF_8))
        assertEquals("Original group msg", String(bob.decryptGroup("alice_uid", 1, gMsg.ciphertextBase64), Charsets.UTF_8))

        val gEdit = E2eePayload(
            kind = PayloadKinds.EDIT,
            messageId = "edt_1",
            conversationId = "grp_test",
            targetMessageId = "msg_1",
            text = "Edited group msg"
        ).toJsonString().toByteArray(Charsets.UTF_8)
        val gEditEnv = alice.encryptGroup(distId, gEdit)
        val gEditDec = E2eePayload.fromJsonString(String(bob.decryptGroup("alice_uid", 1, gEditEnv.ciphertextBase64), Charsets.UTF_8))
        assertEquals(PayloadKinds.EDIT, gEditDec.kind)
        assertEquals("Edited group msg", gEditDec.text)
    }

    @Test
    fun offlineQueue_multipleMessages_decryptInOrderAndAfterKeyRotation() {
        val alice = newManager("alice_uid")
        val bob = newManager("bob_uid")

        alice.ensureInitialized("Alice")
        val bobInit = bob.ensureInitialized("Bob")
        alice.processPreKeyBundle(bobInit.publicBundle, bobInit.oneTimePreKeys.first())

        // Alice queues 5 messages while Bob is offline
        val queued = (1..5).map { idx ->
            alice.encryptDirect("bob_uid", 1, "Offline note #$idx".toByteArray(Charsets.UTF_8))
        }

        // Bob rotates signed/Kyber prekeys after coming back, old queued messages still decrypt
        bob.ensureInitialized("Bob", forceRotateSignedPreKey = true)
        queued.forEachIndexed { idx, env ->
            val dec = String(bob.decryptDirect("alice_uid", 1, env.envelopeKind, env.ciphertextBase64), Charsets.UTF_8)
            assertEquals("Offline note #${idx + 1}", dec)
        }
    }
}
