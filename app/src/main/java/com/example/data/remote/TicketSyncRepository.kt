package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.model.TicketAlign
import com.example.model.TicketColorTheme
import com.example.model.TicketDraft
import com.example.model.TicketFontStyle
import com.example.model.TicketStampPlacement
import com.example.model.TicketTemplateType
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

data class SyncedTicketRecord(
    val remoteId: String,
    val templateType: TicketTemplateType,
    val title: String,
    val names: String,
    val location: String,
    val extraDetail: String,
    val dateText: String,
    val timeText: String,
    val message: String,
    val backSideNote: String,
    val serialNumber: String,
    val fontStyle: TicketFontStyle,
    val textAlign: TicketAlign,
    val colorTheme: TicketColorTheme,
    val monochrome: Boolean,
    val showBarcode: Boolean,
    val showQrCode: Boolean,
    val isFavorite: Boolean,
    val stamps: List<TicketStampPlacement>,
    val hasVoiceNote: Boolean,
    val voiceNoteDurationMs: Long,
    val createdAtMs: Long,
    val updatedAtMs: Long
) {
    fun toNewLocalDraft(): TicketDraft = TicketDraft(
        templateType = templateType,
        title = title,
        names = names,
        location = location,
        extraDetail = extraDetail,
        dateText = dateText,
        timeText = timeText,
        message = message,
        backSideNote = backSideNote,
        serialNumber = serialNumber,
        photoPaths = emptyList(),
        fontStyle = fontStyle,
        textAlign = textAlign,
        colorTheme = colorTheme,
        monochrome = monochrome,
        showBarcode = showBarcode,
        showQrCode = showQrCode,
        isFavorite = isFavorite,
        stamps = stamps,
        voiceNotePath = null,
        voiceNoteDurationMs = voiceNoteDurationMs,
        remoteId = remoteId,
        lastSyncedAt = System.currentTimeMillis(),
        createdAt = createdAtMs,
        updatedAt = updatedAtMs
    )
}

class TicketSyncRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in before syncing tickets.")

    fun generateRemoteId(serialNumber: String): String {
        val sanitized = serialNumber.replace(Regex("[^a-zA-Z0-9_-]"), "").take(24)
        val suffix = UUID.randomUUID().toString().replace("-", "").take(12)
        return if (sanitized.isNotBlank()) "t_${sanitized}_$suffix" else "t_$suffix"
    }

    fun observeTickets(userId: String): Flow<List<SyncedTicketRecord>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val collectionPath = "users/$uid/tickets"
        emitAll(
            db.collection("users").document(uid).collection("tickets")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc -> doc.toSyncedRecord() }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, collectionPath)
                    }
                    throw error
                }
        )
    }

    suspend fun fetchAllTicketsOnce(): Result<List<SyncedTicketRecord>> {
        var path = "users/unauthenticated/tickets"
        return try {
            val uid = requireUserId()
            path = "users/$uid/tickets"
            val snapshot = db.collection("users").document(uid).collection("tickets").get().await()
            val records = snapshot.documents.mapNotNull { it.toSyncedRecord() }
            Result.success(records)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun upsertTicket(draft: TicketDraft, remoteIdOverride: String? = null): Result<String> {
        var docPath = "users/unauthenticated/tickets/unknown"
        return try {
            val uid = requireUserId()
            val docId = sanitizeDocId(remoteIdOverride ?: draft.remoteId ?: generateRemoteId(draft.serialNumber))
            docPath = "users/$uid/tickets/$docId"
            val docRef = db.collection("users").document(uid).collection("tickets").document(docId)
            val existing = docRef.get().await()

            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "templateType" to draft.templateType.name.take(40),
                "title" to draft.title.take(120),
                "names" to draft.names.take(120),
                "location" to draft.location.take(160),
                "extraDetail" to draft.extraDetail.take(120),
                "dateText" to draft.dateText.take(60),
                "timeText" to draft.timeText.take(40),
                "message" to draft.message.take(1000),
                "backSideNote" to draft.backSideNote.take(2000),
                "serialNumber" to draft.serialNumber.ifBlank { "MEM-000000" }.take(60),
                "fontStyle" to draft.fontStyle.name,
                "textAlign" to draft.textAlign.name,
                "colorTheme" to draft.colorTheme.name,
                "monochrome" to draft.monochrome,
                "showBarcode" to draft.showBarcode,
                "showQrCode" to draft.showQrCode,
                "isFavorite" to draft.isFavorite,
                "stampsSerialized" to TicketStampPlacement.serializeList(draft.stamps).take(1200),
                "hasVoiceNote" to draft.hasVoiceNote,
                "voiceNoteDurationMs" to draft.voiceNoteDurationMs.coerceIn(0L, 3_600_000L),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            if (!existing.exists()) {
                payload["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(payload).await()
            } else {
                val createdAt = existing.getTimestamp("createdAt")
                payload["createdAt"] = createdAt ?: FieldValue.serverTimestamp()
                docRef.update(payload).await()
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTicket(remoteId: String): Result<Unit> {
        var docPath = "users/unauthenticated/tickets/unknown"
        return try {
            val uid = requireUserId()
            val safeId = sanitizeDocId(remoteId)
            docPath = "users/$uid/tickets/$safeId"
            db.collection("users").document(uid).collection("tickets").document(safeId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private fun sanitizeDocId(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_-]"), "").take(128)
        return cleaned.ifBlank { "t_${UUID.randomUUID().toString().replace("-", "").take(16)}" }
    }

    private fun DocumentSnapshot.toSyncedRecord(): SyncedTicketRecord? {
        if (!exists()) return null
        val server = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
        val now = System.currentTimeMillis()
        val createdTs = getTimestamp("createdAt", server) ?: Timestamp.now()
        val updatedTs = getTimestamp("updatedAt", server) ?: createdTs
        val serial = getString("serialNumber")?.takeIf { it.isNotBlank() } ?: return null
        return SyncedTicketRecord(
            remoteId = id,
            templateType = TicketTemplateType.fromName(getString("templateType") ?: "CINEMA"),
            title = getString("title") ?: "",
            names = getString("names") ?: "",
            location = getString("location") ?: "",
            extraDetail = getString("extraDetail") ?: "",
            dateText = getString("dateText") ?: "",
            timeText = getString("timeText") ?: "",
            message = getString("message") ?: "",
            backSideNote = getString("backSideNote") ?: "",
            serialNumber = serial,
            fontStyle = TicketFontStyle.entries.firstOrNull { it.name == getString("fontStyle") } ?: TicketFontStyle.SERIF,
            textAlign = TicketAlign.entries.firstOrNull { it.name == getString("textAlign") } ?: TicketAlign.CENTER,
            colorTheme = TicketColorTheme.entries.firstOrNull { it.name == getString("colorTheme") } ?: TicketColorTheme.CREAM_CLASSIC,
            monochrome = getBoolean("monochrome") ?: false,
            showBarcode = getBoolean("showBarcode") ?: true,
            showQrCode = getBoolean("showQrCode") ?: false,
            isFavorite = getBoolean("isFavorite") ?: false,
            stamps = TicketStampPlacement.deserializeList(getString("stampsSerialized") ?: ""),
            hasVoiceNote = getBoolean("hasVoiceNote") ?: false,
            voiceNoteDurationMs = (getLong("voiceNoteDurationMs") ?: 0L).coerceAtLeast(0L),
            createdAtMs = createdTs.toDate().time.takeIf { it > 0L } ?: now,
            updatedAtMs = updatedTs.toDate().time.takeIf { it > 0L } ?: now
        )
    }
}
