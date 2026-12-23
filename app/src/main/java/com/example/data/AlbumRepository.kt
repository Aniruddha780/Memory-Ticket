package com.example.data

import com.example.data.local.AlbumDao
import com.example.data.local.AlbumEntity
import com.example.model.ScrapbookAlbum
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class AlbumRepository(private val dao: AlbumDao) {
    val albums: Flow<List<ScrapbookAlbum>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    suspend fun getAllOnce(): List<ScrapbookAlbum> =
        dao.getAllOnce().map { it.toDomain() }

    suspend fun getById(id: Long): ScrapbookAlbum? =
        dao.getById(id)?.toDomain()

    suspend fun getByRemoteId(remoteId: String): ScrapbookAlbum? =
        dao.getByRemoteId(remoteId)?.toDomain()

    suspend fun getBySharedAlbumId(sharedAlbumId: String): ScrapbookAlbum? =
        dao.getBySharedAlbumId(sharedAlbumId)?.toDomain()

    suspend fun saveAlbum(album: ScrapbookAlbum): Long {
        val now = System.currentTimeMillis()
        val toSave = album.copy(
            createdAt = if (album.id == 0L) now else album.createdAt,
            updatedAt = now
        )
        return dao.upsert(AlbumEntity.fromDomain(toSave))
    }

    suspend fun markSynced(id: Long, remoteId: String) {
        dao.markSynced(id, remoteId, System.currentTimeMillis())
    }

    suspend fun updateSharedMeta(
        id: Long,
        sharedAlbumId: String?,
        inviteCode: String?,
        isOwner: Boolean,
        memberCount: Int
    ) {
        dao.updateSharedMeta(id, sharedAlbumId, inviteCode, isOwner, memberCount, System.currentTimeMillis())
    }

    suspend fun deleteAlbum(id: Long) {
        dao.deleteById(id)
    }

    suspend fun clearAll() {
        dao.deleteAll()
    }
}
