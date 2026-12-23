package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TicketDao {
    @Query("SELECT * FROM tickets WHERE deletedAtEpochMs IS NULL AND isArchived = 0 ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<TicketEntity>>

    @Query("SELECT * FROM tickets WHERE deletedAtEpochMs IS NULL AND isArchived = 1 ORDER BY updatedAt DESC")
    fun observeArchived(): Flow<List<TicketEntity>>

    @Query("SELECT * FROM tickets WHERE deletedAtEpochMs IS NOT NULL ORDER BY deletedAtEpochMs DESC")
    fun observeRecycleBin(): Flow<List<TicketEntity>>

    @Query("SELECT * FROM tickets WHERE deletedAtEpochMs IS NOT NULL ORDER BY deletedAtEpochMs DESC")
    suspend fun getAllRecycledOnce(): List<TicketEntity>

    @Query("SELECT * FROM tickets WHERE deletedAtEpochMs IS NOT NULL AND deletedAtEpochMs <= :cutoffMs")
    suspend fun getExpiredRecycled(cutoffMs: Long): List<TicketEntity>

    @Query("SELECT * FROM tickets WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): TicketEntity?

    @Query("SELECT * FROM tickets WHERE remoteId = :remoteId LIMIT 1")
    suspend fun getByRemoteId(remoteId: String): TicketEntity?

    @Query("SELECT * FROM tickets WHERE serialNumber = :serialNumber LIMIT 1")
    suspend fun getBySerialNumber(serialNumber: String): TicketEntity?

    @Query("SELECT serialNumber FROM tickets")
    suspend fun getAllSerialNumbers(): List<String>

    @Query("SELECT * FROM tickets WHERE deletedAtEpochMs IS NULL AND isArchived = 0 ORDER BY createdAt DESC")
    suspend fun getAllOnce(): List<TicketEntity>

    @Query("SELECT * FROM tickets WHERE deletedAtEpochMs IS NULL AND isArchived = 0 ORDER BY isFavorite DESC, updatedAt DESC LIMIT 1")
    suspend fun getFavoriteOrLatest(): TicketEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: TicketEntity): Long

    @Query("UPDATE tickets SET isFavorite = :isFavorite, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateFavorite(id: Long, isFavorite: Boolean, updatedAt: Long)

    @Query("UPDATE tickets SET voiceNotePath = :path, voiceNoteDurationMs = :durationMs, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateVoiceNote(id: Long, path: String?, durationMs: Long, updatedAt: Long)

    @Query("UPDATE tickets SET backSideNote = :note, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateBackSideNote(id: Long, note: String, updatedAt: Long)

    @Query("UPDATE tickets SET stampsSerialized = :stampsSerialized, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateStamps(id: Long, stampsSerialized: String, updatedAt: Long)

    @Query("UPDATE tickets SET serialNumber = :serialNumber, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateSerialNumber(id: Long, serialNumber: String, updatedAt: Long)

    @Query("UPDATE tickets SET remoteId = :remoteId, lastSyncedAt = :syncedAt WHERE id = :id")
    suspend fun markSynced(id: Long, remoteId: String, syncedAt: Long)

    @Query("UPDATE tickets SET deletedAtEpochMs = :deletedAt, isFavorite = 0, updatedAt = :updatedAt WHERE id = :id")
    suspend fun moveToRecycleBin(id: Long, deletedAt: Long, updatedAt: Long)

    @Query("UPDATE tickets SET deletedAtEpochMs = NULL, updatedAt = :updatedAt WHERE id = :id")
    suspend fun restoreFromRecycleBin(id: Long, updatedAt: Long)

    @Query("UPDATE tickets SET albumId = :albumId, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateAlbumId(id: Long, albumId: Long?, updatedAt: Long)

    @Query("UPDATE tickets SET albumId = NULL, updatedAt = :updatedAt WHERE albumId = :albumId")
    suspend fun clearAlbumFromTickets(albumId: Long, updatedAt: Long)

    @Query("UPDATE tickets SET isUpcomingEvent = 0, updatedAt = :updatedAt WHERE id = :id")
    suspend fun markEventCompleted(id: Long, updatedAt: Long)

    @Query("UPDATE tickets SET doodlesSerialized = :doodles, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateDoodles(id: Long, doodles: String, updatedAt: Long)

    @Query("UPDATE tickets SET latitude = :latitude, longitude = :longitude WHERE id = :id")
    suspend fun updateCoordinates(id: Long, latitude: Double, longitude: Double)

    @Query("UPDATE tickets SET isArchived = :isArchived, isFavorite = CASE WHEN :isArchived = 1 THEN 0 ELSE isFavorite END, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateArchived(id: Long, isArchived: Boolean, updatedAt: Long)

    @Query("DELETE FROM tickets WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM tickets WHERE deletedAtEpochMs IS NOT NULL")
    suspend fun deleteAllRecycled()

    @Query("DELETE FROM tickets")
    suspend fun deleteAll()
}
