package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AlbumDao {
    @Query("SELECT * FROM albums ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<AlbumEntity>>

    @Query("SELECT * FROM albums ORDER BY updatedAt DESC")
    suspend fun getAllOnce(): List<AlbumEntity>

    @Query("SELECT * FROM albums WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): AlbumEntity?

    @Query("SELECT * FROM albums WHERE remoteId = :remoteId LIMIT 1")
    suspend fun getByRemoteId(remoteId: String): AlbumEntity?

    @Query("SELECT * FROM albums WHERE sharedAlbumId = :sharedAlbumId LIMIT 1")
    suspend fun getBySharedAlbumId(sharedAlbumId: String): AlbumEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: AlbumEntity): Long

    @Query("UPDATE albums SET remoteId = :remoteId, updatedAt = :updatedAt WHERE id = :id")
    suspend fun markSynced(id: Long, remoteId: String, updatedAt: Long)

    @Query("UPDATE albums SET sharedAlbumId = :sharedAlbumId, inviteCode = :inviteCode, isSharedOwner = :isOwner, memberCount = :memberCount, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateSharedMeta(id: Long, sharedAlbumId: String?, inviteCode: String?, isOwner: Boolean, memberCount: Int, updatedAt: Long)

    @Query("DELETE FROM albums WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM albums")
    suspend fun deleteAll()
}
