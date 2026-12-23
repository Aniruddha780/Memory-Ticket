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
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

data class ScannedTicketRecord(
    val code: String,
    val ownerUid: String,
    val ownerName: String,
    val draft: TicketDraft
)

/**
 * Global registry backed by `/ticketCodes/{code}` guaranteeing that every ticket's
 * 12-character uppercase alphanumeric Code 128 / QR ID is unique across all users,
 * while letting any signed-in user scan someone else's code to view its details.
 */
class TicketCodeRegistryRepository(private val db: FirebaseFirestore) {

    private val auth = Firebase.auth

    /**
     * Atomically claims or updates [draft]'s 12-char alphanumeric code in `/ticketCodes/{code}`.
     * If the candidate code is already claimed by another user, automatically retries with a
     * fresh cryptographically random 12-char ID until an unused code is secured.
     */
    suspend fun claimOrUpdateCode(
        draft: TicketDraft,
        ownerName: String
    ): Result<String> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("User must be signed in to register a ticket code."))
        val safeOwnerName = ownerName.trim().ifBlank { "Memory Keeper" }.take(60)
        var candidate = draft.uniqueCode
        var lastError: Exception? = null

        repeat(MAX_COLLISION_RETRIES) {
            if (!TicketDraft.isValidUniqueCode(candidate)) {
                candidate = TicketDraft.generateUniqueCode()
            }
            val codeToClaim = candidate
            val docRef = db.collection("ticketCodes").document(codeToClaim)
            try {
                val claimed = db.runTransaction { transaction ->
                    val existing = transaction.get(docRef)
                    val payload = buildPayload(
                        code = codeToClaim,
                        ownerUid = uid,
                        ownerName = safeOwnerName,
                        draft = draft,
                        createdAt = existing.getTimestamp("createdAt")
                    )
                    if (!existing.exists()) {
                        transaction.set(docRef, payload)
                        true
                    } else if (existing.getString("ownerUid") == uid) {
                        transaction.update(docRef, payload)
                        true
                    } else {
                        false
                    }
                }.await()
                if (claimed) return Result.success(codeToClaim)
                // Code belongs to another user: generate a brand-new unique 12-char code and retry
                candidate = TicketDraft.generateUniqueCode()
            } catch (e: CancellationException) {
                throw e
            } catch (e: FirebaseFirestoreException) {
                lastError = e
                if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ||
                    e.code == FirebaseFirestoreException.Code.ALREADY_EXISTS
                ) {
                    candidate = TicketDraft.generateUniqueCode()
                } else {
                    handleFirestoreError(e, OperationType.WRITE, "ticketCodes/$codeToClaim")
                    return Result.failure(e)
                }
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.WRITE, "ticketCodes/$codeToClaim")
                return Result.failure(e)
            }
        }
        return Result.failure(
            lastError ?: IllegalStateException("Could not allocate a unique 12-character ticket code.")
        )
    }

    /** Looks up a ticket by its scanned 12-char Code 128 or QR ID across all users. */
    suspend fun lookupCode(rawCode: String): Result<ScannedTicketRecord?> {
        val code = rawCode.trim().uppercase(java.util.Locale.US)
            .filter { it in 'A'..'Z' || it in '0'..'9' }
        if (!TicketDraft.isValidUniqueCode(code)) {
            return Result.success(null)
        }
        return try {
            val uid = auth.currentUser?.uid
                ?: return Result.failure(IllegalStateException("Please sign in with Google to look up scanned tickets."))
            if (uid.isBlank()) return Result.success(null)
            val snap = db.collection("ticketCodes").document(code).get().await()
            if (!snap.exists()) return Result.success(null)

            val ownerUid = snap.getString("ownerUid").orEmpty()
            val ownerName = snap.getString("ownerName").orEmpty().ifBlank { "Memory Keeper" }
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
                serialNumber = code,
                fontStyle = fontStyle,
                textAlign = textAlign,
                colorTheme = colorTheme,
                showBarcode = snap.getBoolean("showBarcode") ?: true,
                showQrCode = snap.getBoolean("showQrCode") ?: true,
                paperTexture = PaperTextureStyle.fromName(snap.getString("paperTexture")),
                edgeStyle = TicketEdgeStyle.fromName(snap.getString("edgeStyle")),
                washiConfig = TicketWashiConfig.deserialize(snap.getString("washiSerialized")),
                moodTag = TicketMoodTag.fromName(snap.getString("moodTag")),
                waxSeal = WaxSealColor.fromName(snap.getString("waxSeal")),
                waxEmblem = WaxSealEmblem.fromName(snap.getString("waxEmblem")),
                foilBorder = FoilBorderStyle.fromName(snap.getString("foilBorder")),
                doodlesSerialized = snap.getString("doodlesSerialized").orEmpty()
            )
            Result.success(ScannedTicketRecord(code = code, ownerUid = ownerUid, ownerName = ownerName, draft = draft))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "ticketCodes/$code")
            Result.failure(e)
        }
    }

    /** Releases a code owned by the signed-in user when permanently deleting a ticket. */
    suspend fun releaseCode(rawCode: String): Result<Unit> {
        val code = rawCode.trim().uppercase(java.util.Locale.US)
        if (!TicketDraft.isValidUniqueCode(code)) return Result.success(Unit)
        return try {
            auth.currentUser?.uid ?: return Result.success(Unit)
            db.collection("ticketCodes").document(code).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "ticketCodes/$code")
            Result.failure(e)
        }
    }

    private fun buildPayload(
        code: String,
        ownerUid: String,
        ownerName: String,
        draft: TicketDraft,
        createdAt: com.google.firebase.Timestamp?
    ): Map<String, Any> = mapOf(
        "code" to code,
        "ownerUid" to ownerUid,
        "ownerName" to ownerName,
        "templateType" to draft.templateType.name.take(40),
        "title" to draft.title.trim().take(120),
        "names" to draft.names.trim().take(120),
        "location" to draft.location.trim().take(160),
        "extraDetail" to draft.extraDetail.trim().take(120),
        "dateText" to draft.dateText.trim().take(60),
        "timeText" to draft.timeText.trim().take(40),
        "message" to draft.message.trim().take(1000),
        "backSideNote" to draft.backSideNote.trim().take(2000),
        "fontStyle" to draft.fontStyle.name,
        "textAlign" to draft.textAlign.name,
        "colorTheme" to draft.colorTheme.name,
        "paperTexture" to draft.paperTexture.name,
        "edgeStyle" to draft.edgeStyle.name,
        "washiSerialized" to draft.washiConfig.serialize().take(200),
        "moodTag" to draft.moodTag.name,
        "waxSeal" to draft.waxSeal.name,
        "waxEmblem" to draft.waxEmblem.name,
        "foilBorder" to draft.foilBorder.name,
        "doodlesSerialized" to draft.doodlesSerialized.take(16000),
        "showBarcode" to draft.showBarcode,
        "showQrCode" to draft.showQrCode,
        "createdAt" to (createdAt ?: FieldValue.serverTimestamp()),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    companion object {
        private const val MAX_COLLISION_RETRIES = 8
    }
}
