package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.model.AlbumAccentInk
import com.example.model.FoilBorderStyle
import com.example.model.PaperTextureStyle
import com.example.model.PhotoFilterStyle
import com.example.model.ScrapbookAlbum
import com.example.model.TicketAlign
import com.example.model.TicketColorTheme
import com.example.model.TicketDraft
import com.example.model.TicketEdgeStyle
import com.example.model.TicketFontStyle
import com.example.model.TicketMoodTag
import com.example.model.TicketStampPlacement
import com.example.model.TicketTemplateType
import com.example.model.TicketWashiConfig
import com.example.model.WaxSealColor
import com.example.model.WaxSealEmblem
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

data class SyncedAlbumRecord(
    val remoteId: String,
    val name: String,
    val subtitle: String,
    val accentInk: AlbumAccentInk,
    val iconKey: String,
    val createdAtMs: Long,
    val updatedAtMs: Long
) {
    fun toNewLocalAlbum(): ScrapbookAlbum = ScrapbookAlbum(
        remoteId = remoteId,
        name = name,
        subtitle = subtitle,
        accentInk = accentInk,
        iconKey = iconKey,
        createdAt = createdAtMs,
        updatedAt = updatedAtMs
    )
}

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
    val updatedAtMs: Long,
    val isUpcomingEvent: Boolean = false,
    val eventDateEpochMs: Long? = null,
    val photoFilter: PhotoFilterStyle = PhotoFilterStyle.ORIGINAL,
    val paperTexture: PaperTextureStyle = PaperTextureStyle.SMOOTH,
    val edgeStyle: TicketEdgeStyle = TicketEdgeStyle.NOTCHED,
    val washiConfig: TicketWashiConfig = TicketWashiConfig(),
    val albumRemoteId: String? = null,
    val moodTag: TicketMoodTag = TicketMoodTag.NONE,
    val waxSeal: WaxSealColor = WaxSealColor.NONE,
    val waxEmblem: WaxSealEmblem = WaxSealEmblem.HEART,
    val foilBorder: FoilBorderStyle = FoilBorderStyle.NONE,
    val doodlesSerialized: String = ""
) {
    fun toNewLocalDraft(resolvedAlbumId: Long? = null): TicketDraft = TicketDraft(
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
        monochrome = photoFilter == PhotoFilterStyle.CLASSIC_BW || monochrome,
        showBarcode = showBarcode,
        showQrCode = showQrCode,
        isFavorite = isFavorite,
        stamps = stamps,
        voiceNotePath = null,
        voiceNoteDurationMs = voiceNoteDurationMs,
        remoteId = remoteId,
        lastSyncedAt = System.currentTimeMillis(),
        createdAt = createdAtMs,
        updatedAt = updatedAtMs,
        albumId = resolvedAlbumId,
        isUpcomingEvent = isUpcomingEvent,
        eventDateEpochMs = eventDateEpochMs,
        photoFilter = if (photoFilter == PhotoFilterStyle.ORIGINAL && monochrome) PhotoFilterStyle.CLASSIC_BW else photoFilter,
        paperTexture = paperTexture,
        edgeStyle = edgeStyle,
        washiConfig = washiConfig,
        moodTag = moodTag,
        waxSeal = waxSeal,
        waxEmblem = waxEmblem,
        foilBorder = foilBorder,
        doodlesSerialized = doodlesSerialized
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

    fun generateAlbumRemoteId(): String =
        "alb_${UUID.randomUUID().toString().replace("-", "").take(16)}"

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

    fun observeAlbums(userId: String): Flow<List<SyncedAlbumRecord>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val collectionPath = "users/$uid/albums"
        emitAll(
            db.collection("users").document(uid).collection("albums")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc -> doc.toSyncedAlbumRecord() }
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

    suspend fun upsertAlbum(album: ScrapbookAlbum): Result<String> {
        var docPath = "users/unauthenticated/albums/unknown"
        return try {
            val uid = requireUserId()
            val docId = sanitizeDocId(album.remoteId ?: generateAlbumRemoteId())
            docPath = "users/$uid/albums/$docId"
            val docRef = db.collection("users").document(uid).collection("albums").document(docId)
            val existing = docRef.get().await()
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "name" to album.name.trim().ifBlank { "Memories" }.take(60),
                "subtitle" to album.subtitle.trim().take(120),
                "accentInk" to album.accentInk.name,
                "iconKey" to album.iconKey.ifBlank { "folder" }.take(32),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!existing.exists()) {
                payload["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(payload).await()
            } else {
                payload["createdAt"] = existing.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()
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

    suspend fun deleteAlbum(remoteId: String): Result<Unit> {
        var docPath = "users/unauthenticated/albums/unknown"
        return try {
            val uid = requireUserId()
            val safeId = sanitizeDocId(remoteId)
            docPath = "users/$uid/albums/$safeId"
            db.collection("users").document(uid).collection("albums").document(safeId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertTicket(
        draft: TicketDraft,
        remoteIdOverride: String? = null,
        albumRemoteId: String? = null
    ): Result<String> {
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
                "monochrome" to (draft.effectivePhotoFilter == PhotoFilterStyle.CLASSIC_BW),
                "showBarcode" to draft.showBarcode,
                "showQrCode" to draft.showQrCode,
                "isFavorite" to draft.isFavorite,
                "stampsSerialized" to TicketStampPlacement.serializeList(draft.stamps).take(1200),
                "hasVoiceNote" to draft.hasVoiceNote,
                "voiceNoteDurationMs" to draft.voiceNoteDurationMs.coerceIn(0L, 3_600_000L),
                "isUpcomingEvent" to draft.isUpcomingEvent,
                "photoFilter" to draft.effectivePhotoFilter.name,
                "paperTexture" to draft.paperTexture.name,
                "edgeStyle" to draft.edgeStyle.name,
                "washiSerialized" to draft.washiConfig.serialize().take(200),
                "moodTag" to draft.moodTag.name,
                "waxSeal" to draft.waxSeal.name,
                "waxEmblem" to draft.waxEmblem.name,
                "foilBorder" to draft.foilBorder.name,
                "doodlesSerialized" to draft.doodlesSerialized.take(16_000),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            draft.eventDateEpochMs?.takeIf { it >= 0L }?.let { payload["eventDateEpochMs"] = it }
            albumRemoteId?.takeIf { it.isNotBlank() }?.let { payload["albumRemoteId"] = it.take(128) }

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

    private fun DocumentSnapshot.toSyncedAlbumRecord(): SyncedAlbumRecord? {
        if (!exists()) return null
        val server = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
        val now = System.currentTimeMillis()
        val name = getString("name")?.takeIf { it.isNotBlank() } ?: return null
        val createdTs = getTimestamp("createdAt", server) ?: Timestamp.now()
        val updatedTs = getTimestamp("updatedAt", server) ?: createdTs
        return SyncedAlbumRecord(
            remoteId = id,
            name = name,
            subtitle = getString("subtitle") ?: "",
            accentInk = AlbumAccentInk.fromName(getString("accentInk")),
            iconKey = getString("iconKey") ?: "folder",
            createdAtMs = createdTs.toDate().time.takeIf { it > 0L } ?: now,
            updatedAtMs = updatedTs.toDate().time.takeIf { it > 0L } ?: now
        )
    }

    private fun DocumentSnapshot.toSyncedRecord(): SyncedTicketRecord? {
        if (!exists()) return null
        val server = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
        val now = System.currentTimeMillis()
        val createdTs = getTimestamp("createdAt", server) ?: Timestamp.now()
        val updatedTs = getTimestamp("updatedAt", server) ?: createdTs
        val serial = getString("serialNumber")?.takeIf { it.isNotBlank() } ?: return null
        val mono = getBoolean("monochrome") ?: false
        val parsedFilter = PhotoFilterStyle.fromName(getString("photoFilter"))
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
            monochrome = mono,
            showBarcode = getBoolean("showBarcode") ?: true,
            showQrCode = getBoolean("showQrCode") ?: false,
            isFavorite = getBoolean("isFavorite") ?: false,
            stamps = TicketStampPlacement.deserializeList(getString("stampsSerialized") ?: ""),
            hasVoiceNote = getBoolean("hasVoiceNote") ?: false,
            voiceNoteDurationMs = (getLong("voiceNoteDurationMs") ?: 0L).coerceAtLeast(0L),
            createdAtMs = createdTs.toDate().time.takeIf { it > 0L } ?: now,
            updatedAtMs = updatedTs.toDate().time.takeIf { it > 0L } ?: now,
            isUpcomingEvent = getBoolean("isUpcomingEvent") ?: false,
            eventDateEpochMs = getLong("eventDateEpochMs"),
            photoFilter = if (parsedFilter == PhotoFilterStyle.ORIGINAL && mono) PhotoFilterStyle.CLASSIC_BW else parsedFilter,
            paperTexture = PaperTextureStyle.fromName(getString("paperTexture")),
            edgeStyle = TicketEdgeStyle.fromName(getString("edgeStyle")),
            washiConfig = TicketWashiConfig.deserialize(getString("washiSerialized")),
            albumRemoteId = getString("albumRemoteId"),
            moodTag = TicketMoodTag.fromName(getString("moodTag")),
            waxSeal = WaxSealColor.fromName(getString("waxSeal")),
            waxEmblem = WaxSealEmblem.fromName(getString("waxEmblem")),
            foilBorder = FoilBorderStyle.fromName(getString("foilBorder")),
            doodlesSerialized = getString("doodlesSerialized") ?: ""
        )
    }
}
