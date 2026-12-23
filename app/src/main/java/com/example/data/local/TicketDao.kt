package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TicketDao {
    @Query("SELECT * FROM tickets ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<TicketEntity>>

    @Query("SELECT * FROM tickets WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): TicketEntity?

    @Query("SELECT * FROM tickets WHERE remoteId = :remoteId LIMIT 1")
    suspend fun getByRemoteId(remoteId: String): TicketEntity?

    @Query("SELECT * FROM tickets WHERE serialNumber = :serialNumber LIMIT 1")
    suspend fun getBySerialNumber(serialNumber: String): TicketEntity?

    @Query("SELECT * FROM tickets ORDER BY createdAt DESC")
    suspend fun getAllOnce(): List<TicketEntity>

    @Query("SELECT * FROM tickets ORDER BY isFavorite DESC, updatedAt DESC LIMIT 1")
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

    @Query("UPDATE tickets SET remoteId = :remoteId, lastSyncedAt = :syncedAt WHERE id = :id")
    suspend fun markSynced(id: Long, remoteId: String, syncedAt: Long)

    @Query("DELETE FROM tickets WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM tickets")
    suspend fun deleteAll()
}
