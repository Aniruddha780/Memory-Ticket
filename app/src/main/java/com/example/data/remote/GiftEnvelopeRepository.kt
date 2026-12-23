package com.example.data.remote

import com.example.model.FoilBorderStyle
import com.example.model.PaperTextureStyle
import com.example.model.TicketAlign
import com.example.model.TicketColorTheme
import com.example.model.TicketDraft
import com.example.model.TicketEdgeStyle
import com.example.model.TicketFontStyle
import com.example.model.TicketMoodTag
import com.example.model.TicketTemplateType
import com.example.model.TicketWashiConfig
import com.example.model.WaxSealColor
import com.example.model.WaxSealEmblem
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

/**
 * Stores shareable gift-envelope ticket snapshots in Firestore so recipients can open
 * an interactive wax-sealed envelope right inside the app via a `ticketmemories://gift/{id}` link.
 */
class GiftEnvelopeRepository(private val db: FirebaseFirestore) {

    private val auth = Firebase.auth

    private fun generateGiftId(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789"
        return buildString {
            repeat(10) { append(alphabet[Random.nextInt(alphabet.length)]) }
        }
    }

    suspend fun publishGift(
        draft: TicketDraft,
        senderName: String
    ): Result<String> {
        return try {
            val uid = auth.currentUser?.uid
                ?: return Result.failure(IllegalStateException("Please sign in with Google to send a gift link."))
            val giftId = generateGiftId()
            val payload = mapOf(
                "senderUid" to uid,
                "senderName" to senderName.trim().ifBlank { "A Friend" }.take(60),
                "templateType" to draft.templateType.name.take(40),
                "title" to draft.title.trim().ifBlank { "A Memory For You" }.take(120),
                "names" to draft.names.trim().take(120),
                "location" to draft.location.trim().take(160),
                "extraDetail" to draft.extraDetail.trim().take(120),
                "dateText" to draft.dateText.trim().take(60),
                "timeText" to draft.timeText.trim().take(40),
                "message" to draft.message.trim().take(1000),
                "backSideNote" to draft.backSideNote.trim().take(2000),
                "serialNumber" to draft.serialNumber.ifBlank { TicketDraft.generateSerial(draft.templateType.serialPrefix) }.take(60),
                "fontStyle" to draft.fontStyle.name,
                "textAlign" to draft.textAlign.name,
                "colorTheme" to draft.colorTheme.name,
                "paperTexture" to draft.paperTexture.name,
                "edgeStyle" to draft.edgeStyle.name,
                "washiSerialized" to draft.washiConfig.serialize().take(200),
                "moodTag" to draft.moodTag.name,
                "waxSeal" to (if (draft.waxSeal == WaxSealColor.NONE) WaxSealColor.CRIMSON else draft.waxSeal).name,
                "waxEmblem" to draft.waxEmblem.name,
                "foilBorder" to draft.foilBorder.name,
                "doodlesSerialized" to draft.doodlesSerialized.take(16000),
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("giftEnvelopes").document(giftId).set(payload).await()
            Result.success(giftId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "giftEnvelopes/create")
            Result.failure(e)
        }
    }

    suspend fun fetchGift(rawGiftId: String): Result<Pair<String, TicketDraft>> {
        return try {
            val giftId = rawGiftId.trim().filter { it.isLetterOrDigit() || it == '_' || it == '-' }
            if (giftId.length < 6) {
                return Result.failure(IllegalArgumentException("That gift link appears invalid."))
            }
            val snap = db.collection("giftEnvelopes").document(giftId).get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalStateException("This gift envelope could not be found or was removed."))
            }
            val senderName = snap.getString("senderName").orEmpty().ifBlank { "A Friend" }
            val template = TicketTemplateType.fromName(snap.getString("templateType").orEmpty())
            val colorTheme = TicketColorTheme.entries.firstOrNull { it.name == snap.getString("colorTheme") }
                ?: template.defaultTheme
            val fontStyle = TicketFontStyle.entries.firstOrNull { it.name == snap.getString("fontStyle") }
                ?: template.defaultFont
            val textAlign = TicketAlign.entries.firstOrNull { it.name == snap.getString("textAlign") }
                ?: TicketAlign.CENTER
            val draft = TicketDraft(
                id = 0L,
                templateType = template,
                title = snap.getString("title").orEmpty().ifBlank { template.defaultTitle },
                names = snap.getString("names").orEmpty(),
                location = snap.getString("location").orEmpty(),
                extraDetail = snap.getString("extraDetail").orEmpty(),
                dateText = snap.getString("dateText").orEmpty().ifBlank { TicketDraft.todayDateString() },
                timeText = snap.getString("timeText").orEmpty(),
                message = snap.getString("message").orEmpty(),
                backSideNote = snap.getString("backSideNote").orEmpty(),
                serialNumber = snap.getString("serialNumber").orEmpty().ifBlank { TicketDraft.generateSerial(template.serialPrefix) },
                fontStyle = fontStyle,
                textAlign = textAlign,
                colorTheme = colorTheme,
                paperTexture = PaperTextureStyle.fromName(snap.getString("paperTexture")),
                edgeStyle = TicketEdgeStyle.fromName(snap.getString("edgeStyle")),
                washiConfig = TicketWashiConfig.deserialize(snap.getString("washiSerialized")),
                moodTag = TicketMoodTag.fromName(snap.getString("moodTag")),
                waxSeal = WaxSealColor.fromName(snap.getString("waxSeal")),
                waxEmblem = WaxSealEmblem.fromName(snap.getString("waxEmblem")),
                foilBorder = FoilBorderStyle.fromName(snap.getString("foilBorder")),
                doodlesSerialized = snap.getString("doodlesSerialized").orEmpty()
            )
            Result.success(senderName to draft)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "giftEnvelopes/get")
            Result.failure(e)
        }
    }

    companion object {
        fun buildDeepLink(giftId: String): String = "ticketmemories://gift/$giftId"
    }
}
