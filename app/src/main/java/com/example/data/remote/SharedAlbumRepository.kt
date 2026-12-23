package com.example.data.remote

import com.example.model.AlbumAccentInk
import com.example.model.ScrapbookAlbum
import com.example.model.TicketColorTheme
import com.example.model.TicketDraft
import com.example.model.TicketFontStyle
import com.example.model.TicketMoodTag
import com.example.model.TicketTemplateType
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.util.Locale
import java.util.UUID
import kotlin.random.Random

data class SharedAlbumJoinResult(
    val sharedAlbumId: String,
    val name: String,
    val subtitle: String,
    val accentInk: AlbumAccentInk,
    val iconKey: String,
    val inviteCode: String,
    val isOwner: Boolean,
    val memberCount: Int,
    val tickets: List<TicketDraft>
)

/**
 * Collaborative Firestore repository enabling friends to publish and join trip albums via
 * short 6-character invite codes with denormalized memberUids zero-trust security rules.
 */
class SharedAlbumRepository(private val db: FirebaseFirestore) {

    private val auth = Firebase.auth

    private fun requireUid(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to share or join albums.")

    private fun generateInviteCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString {
            repeat(6) { append(alphabet[Random.nextInt(alphabet.length)]) }
        }
    }

    suspend fun publishAlbum(
        album: ScrapbookAlbum,
        tickets: List<TicketDraft>,
        authorName: String
    ): Result<Pair<String, String>> {
        return try {
            val uid = requireUid()
            val sharedId = album.sharedAlbumId?.takeIf { it.isNotBlank() }
                ?: "sh_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val code = album.inviteCode?.takeIf { it.isNotBlank() } ?: generateInviteCode()
            val albumRef = db.collection("sharedAlbums").document(sharedId)
            val existing = albumRef.get().await()

            if (!existing.exists()) {
                val payload = mapOf(
                    "ownerUid" to uid,
                    "name" to album.name.trim().ifBlank { "Shared Trip" }.take(60),
                    "subtitle" to album.subtitle.trim().take(120),
                    "accentInk" to album.accentInk.name,
                    "iconKey" to album.iconKey.ifBlank { "folder" }.take(32),
                    "inviteCode" to code,
                    "memberUids" to listOf(uid),
                    "memberCount" to 1,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                albumRef.set(payload).await()

                val inviteRef = db.collection("albumInvites").document(code)
                inviteRef.set(
                    mapOf(
                        "albumId" to sharedId,
                        "albumName" to album.name.trim().ifBlank { "Shared Trip" }.take(60),
                        "ownerUid" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val currentMembers = (existing.get("memberUids") as? List<*>)
                ?.filterIsInstance<String>()
                ?.ifEmpty { listOf(uid) }
                ?: listOf(uid)

            tickets.take(40).forEach { t ->
                val tDocId = (t.remoteId ?: "st_${t.serialNumber.replace(Regex("[^a-zA-Z0-9_-]"), "")}_${t.id}")
                    .take(120)
                val tRef = albumRef.collection("tickets").document(tDocId)
                val existingTicket = tRef.get().await()
                if (!existingTicket.exists()) {
                    tRef.set(
                        mapOf(
                            "authorUid" to uid,
                            "authorName" to authorName.ifBlank { "Friend" }.take(60),
                            "memberUids" to currentMembers,
                            "title" to t.title.take(120),
                            "location" to t.location.take(160),
                            "dateText" to t.dateText.take(60),
                            "serialNumber" to t.serialNumber.ifBlank { "MEM-000000" }.take(60),
                            "templateType" to t.templateType.name.take(40),
                            "colorTheme" to t.colorTheme.name,
                            "fontStyle" to t.fontStyle.name,
                            "backSideNote" to t.backSideNote.take(2000),
                            "moodTag" to t.moodTag.name,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(sharedId to code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "sharedAlbums/publish")
            Result.failure(e)
        }
    }

    suspend fun joinByCode(rawCode: String): Result<SharedAlbumJoinResult> {
        return try {
            val uid = requireUid()
            val code = rawCode.trim().uppercase(Locale.US).replace("-", "").replace(" ", "")
            require(code.length in 4..12) { "Invite code should be 6 characters." }

            val inviteSnap = db.collection("albumInvites").document(code).get().await()
            if (!inviteSnap.exists()) {
                return Result.failure(IllegalArgumentException("Invite code \"$code\" was not found."))
            }
            val sharedId = inviteSnap.getString("albumId")
                ?: return Result.failure(IllegalStateException("Invite link is missing album data."))

            val albumRef = db.collection("sharedAlbums").document(sharedId)
            // Try reading first (succeeds immediately if already a member); otherwise join atomically
            val albumSnap = runCatching { albumRef.get().await() }.getOrElse {
                albumRef.update(
                    mapOf(
                        "memberUids" to FieldValue.arrayUnion(uid),
                        "memberCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                albumRef.get().await()
            }

            if (!albumSnap.exists()) {
                return Result.failure(IllegalStateException("Shared album no longer exists."))
            }

            val ticketSnaps = albumRef.collection("tickets")
                .whereArrayContains("memberUids", uid)
                .get()
                .await()
            val server = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            val now = System.currentTimeMillis()
            val tickets = ticketSnaps.documents.mapNotNull { doc ->
                val serial = doc.getString("serialNumber") ?: return@mapNotNull null
                val createdMs = (doc.getTimestamp("createdAt", server) ?: Timestamp.now()).toDate().time
                val updatedMs = (doc.getTimestamp("updatedAt", server) ?: Timestamp.now()).toDate().time
                TicketDraft(
                    templateType = TicketTemplateType.fromName(doc.getString("templateType") ?: "TRAVEL"),
                    title = doc.getString("title") ?: "Shared Memory",
                    names = doc.getString("authorName") ?: "Friend",
                    location = doc.getString("location") ?: "",
                    dateText = doc.getString("dateText") ?: TicketDraft.todayDateString(),
                    serialNumber = serial,
                    colorTheme = TicketColorTheme.entries.firstOrNull { it.name == doc.getString("colorTheme") }
                        ?: TicketColorTheme.WARM_KRAFT,
                    fontStyle = TicketFontStyle.entries.firstOrNull { it.name == doc.getString("fontStyle") }
                        ?: TicketFontStyle.SERIF,
                    backSideNote = doc.getString("backSideNote") ?: "",
                    moodTag = TicketMoodTag.fromName(doc.getString("moodTag")),
                    remoteId = doc.id,
                    createdAt = if (createdMs > 0L) createdMs else now,
                    updatedAt = if (updatedMs > 0L) updatedMs else now
                )
            }

            Result.success(
                SharedAlbumJoinResult(
                    sharedAlbumId = sharedId,
                    name = albumSnap.getString("name") ?: "Shared Album",
                    subtitle = albumSnap.getString("subtitle") ?: "",
                    accentInk = AlbumAccentInk.fromName(albumSnap.getString("accentInk")),
                    iconKey = albumSnap.getString("iconKey") ?: "flight",
                    inviteCode = albumSnap.getString("inviteCode") ?: code,
                    isOwner = albumSnap.getString("ownerUid") == uid,
                    memberCount = (albumSnap.getLong("memberCount") ?: 1L).toInt().coerceAtLeast(1),
                    tickets = tickets
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "albumInvites/join")
            Result.failure(e)
        }
    }
}
