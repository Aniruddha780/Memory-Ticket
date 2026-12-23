package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import com.example.data.local.TicketDao
import com.example.data.local.TicketEntity
import com.example.model.TicketDraft
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/**
 * Abstract repository contract designed so a remote/cloud sync adapter can be added later
 * without changing ViewModel or UI code.
 */
interface TicketRepository {
    val tickets: Flow<List<TicketDraft>>
    val archivedTickets: Flow<List<TicketDraft>>
    val recycledTickets: Flow<List<TicketDraft>>
    suspend fun getTicket(id: Long): TicketDraft?
    suspend fun getAllTicketsOnce(): List<TicketDraft>
    suspend fun getFavoriteOrLatest(): TicketDraft?
    suspend fun getByRemoteId(remoteId: String): TicketDraft?
    suspend fun getBySerialNumber(serialNumber: String): TicketDraft?
    suspend fun getAllSerialNumbers(): List<String>
    suspend fun saveTicket(draft: TicketDraft): Long
    suspend fun setFavorite(id: Long, favorite: Boolean)
    suspend fun updateVoiceNote(id: Long, path: String?, durationMs: Long)
    suspend fun updateBackSideNote(id: Long, note: String)
    suspend fun updateAlbumId(id: Long, albumId: Long?)
    suspend fun clearAlbumFromTickets(albumId: Long)
    suspend fun markEventCompleted(id: Long)
    suspend fun updateDoodles(id: Long, doodles: String)
    suspend fun updateCoordinates(id: Long, latitude: Double, longitude: Double)
    suspend fun updateSerialNumber(id: Long, serialNumber: String)
    suspend fun markSynced(id: Long, remoteId: String, syncedAt: Long)
    suspend fun deleteVoiceNoteFile(path: String?)
    suspend fun moveToRecycleBin(id: Long)
    suspend fun setArchived(id: Long, archived: Boolean)
    suspend fun restoreTicket(id: Long)
    suspend fun deleteTicket(id: Long)
    suspend fun emptyRecycleBin(): List<TicketDraft>
    suspend fun purgeExpiredRecycleBin(): List<TicketDraft>
    suspend fun clearAll()
    suspend fun persistPhotoUri(uri: Uri): String?
    suspend fun savePhotoFile(bitmap: Bitmap): String?
}

class LocalTicketRepository(
    private val context: Context,
    private val dao: TicketDao
) : TicketRepository {

    private val photosDir: File
        get() = File(context.filesDir, "photos").apply { if (!exists()) mkdirs() }

    private val voiceNotesDir: File
        get() = File(context.filesDir, "voice_notes").apply { if (!exists()) mkdirs() }

    override val tickets: Flow<List<TicketDraft>> =
        dao.observeAll().map { entities -> entities.map { it.toDomain() } }

    override val archivedTickets: Flow<List<TicketDraft>> =
        dao.observeArchived().map { entities -> entities.map { it.toDomain() } }

    override val recycledTickets: Flow<List<TicketDraft>> =
        dao.observeRecycleBin().map { entities -> entities.map { it.toDomain() } }

    override suspend fun getTicket(id: Long): TicketDraft? =
        dao.getById(id)?.toDomain()

    override suspend fun getAllTicketsOnce(): List<TicketDraft> =
        dao.getAllOnce().map { it.toDomain() }

    override suspend fun getFavoriteOrLatest(): TicketDraft? =
        dao.getFavoriteOrLatest()?.toDomain()

    override suspend fun getByRemoteId(remoteId: String): TicketDraft? =
        dao.getByRemoteId(remoteId)?.toDomain()

    override suspend fun getBySerialNumber(serialNumber: String): TicketDraft? =
        dao.getBySerialNumber(serialNumber)?.toDomain()

    override suspend fun getAllSerialNumbers(): List<String> =
        dao.getAllSerialNumbers()

    override suspend fun saveTicket(draft: TicketDraft): Long = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val persistedPaths = draft.photoPaths.mapNotNull { path ->
            when {
                path.startsWith("content://") -> persistPhotoUri(Uri.parse(path))
                path.isNotBlank() -> path
                else -> null
            }
        }
        val toSave = draft.copy(
            photoPaths = persistedPaths,
            createdAt = if (draft.id == 0L) now else draft.createdAt,
            updatedAt = now
        )
        dao.upsert(TicketEntity.fromDomain(toSave))
    }

    override suspend fun setFavorite(id: Long, favorite: Boolean) {
        dao.updateFavorite(id, favorite, System.currentTimeMillis())
    }

    override suspend fun updateVoiceNote(id: Long, path: String?, durationMs: Long) {
        dao.updateVoiceNote(id, path, durationMs, System.currentTimeMillis())
    }

    override suspend fun updateBackSideNote(id: Long, note: String) {
        dao.updateBackSideNote(id, note, System.currentTimeMillis())
    }

    override suspend fun updateAlbumId(id: Long, albumId: Long?) {
        dao.updateAlbumId(id, albumId, System.currentTimeMillis())
    }

    override suspend fun clearAlbumFromTickets(albumId: Long) {
        dao.clearAlbumFromTickets(albumId, System.currentTimeMillis())
    }

    override suspend fun markEventCompleted(id: Long) {
        dao.markEventCompleted(id, System.currentTimeMillis())
    }

    override suspend fun updateDoodles(id: Long, doodles: String) {
        dao.updateDoodles(id, doodles, System.currentTimeMillis())
    }

    override suspend fun updateCoordinates(id: Long, latitude: Double, longitude: Double) {
        dao.updateCoordinates(id, latitude, longitude)
    }

    override suspend fun updateSerialNumber(id: Long, serialNumber: String) {
        dao.updateSerialNumber(id, serialNumber, System.currentTimeMillis())
    }

    override suspend fun markSynced(id: Long, remoteId: String, syncedAt: Long) {
        dao.markSynced(id, remoteId, syncedAt)
    }

    override suspend fun deleteVoiceNoteFile(path: String?) {
        if (path.isNullOrBlank()) return
        withContext(Dispatchers.IO) {
            runCatching { File(path).takeIf { it.exists() }?.delete() }
        }
    }

    override suspend fun moveToRecycleBin(id: Long) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        dao.moveToRecycleBin(id, deletedAt = now, updatedAt = now)
    }

    override suspend fun setArchived(id: Long, archived: Boolean) = withContext(Dispatchers.IO) {
        dao.updateArchived(id, isArchived = archived, updatedAt = System.currentTimeMillis())
    }

    override suspend fun restoreTicket(id: Long) = withContext(Dispatchers.IO) {
        dao.restoreFromRecycleBin(id, updatedAt = System.currentTimeMillis())
    }

    override suspend fun deleteTicket(id: Long) = withContext(Dispatchers.IO) {
        val existing = dao.getById(id)
        existing?.voiceNotePath?.let { path ->
            runCatching { File(path).takeIf { it.exists() }?.delete() }
        }
        dao.deleteById(id)
    }

    override suspend fun emptyRecycleBin(): List<TicketDraft> = withContext(Dispatchers.IO) {
        val recycled = dao.getAllRecycledOnce().map { it.toDomain() }
        recycled.forEach { ticket ->
            ticket.voiceNotePath?.let { path ->
                runCatching { File(path).takeIf { it.exists() }?.delete() }
            }
        }
        dao.deleteAllRecycled()
        recycled
    }

    override suspend fun purgeExpiredRecycleBin(): List<TicketDraft> = withContext(Dispatchers.IO) {
        val cutoff = System.currentTimeMillis() - TicketDraft.RECYCLE_BIN_RETENTION_MS
        val expired = dao.getExpiredRecycled(cutoff).map { it.toDomain() }
        expired.forEach { ticket ->
            ticket.voiceNotePath?.let { path ->
                runCatching { File(path).takeIf { it.exists() }?.delete() }
            }
            dao.deleteById(ticket.id)
        }
        expired
    }

    override suspend fun clearAll() {
        withContext(Dispatchers.IO) {
            dao.deleteAll()
            photosDir.listFiles()?.forEach { it.delete() }
            voiceNotesDir.listFiles()?.forEach { it.delete() }
        }
    }

    override suspend fun persistPhotoUri(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val destFile = File(photosDir, "ticket_${UUID.randomUUID()}.jpg")
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            val maxDim = 1600
            var sampleSize = 1
            while (boundsOpts.outWidth / sampleSize > maxDim || boundsOpts.outHeight / sampleSize > maxDim) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@withContext null

            val exifRotation = readExifRotation(uri)
            val finalBitmap = if (exifRotation != 0f) {
                val matrix = Matrix().apply { postRotate(exifRotation) }
                val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
                if (rotated !== decoded) decoded.recycle()
                rotated
            } else {
                decoded
            }

            FileOutputStream(destFile).use { out ->
                finalBitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
            finalBitmap.recycle()
            destFile.absolutePath
        }.getOrNull()
    }

    override suspend fun savePhotoFile(bitmap: Bitmap): String? = withContext(Dispatchers.IO) {
        runCatching {
            val destFile = File(photosDir, "ticket_${UUID.randomUUID()}.jpg")
            FileOutputStream(destFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
            }
            destFile.absolutePath
        }.getOrNull()
    }

    private fun readExifRotation(uri: Uri): Float {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val exif = android.media.ExifInterface(stream)
                when (exif.getAttributeInt(
                    android.media.ExifInterface.TAG_ORIENTATION,
                    android.media.ExifInterface.ORIENTATION_NORMAL
                )) {
                    android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        }.getOrDefault(0f)
    }
}
