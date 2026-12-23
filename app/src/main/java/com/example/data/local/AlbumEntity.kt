package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.model.AlbumAccentInk
import com.example.model.ScrapbookAlbum

@Entity(tableName = "albums")
data class AlbumEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val remoteId: String? = null,
    val name: String,
    val subtitle: String = "",
    val accentInk: String = AlbumAccentInk.ESPRESSO.name,
    val iconKey: String = "folder",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val sharedAlbumId: String? = null,
    val inviteCode: String? = null,
    val isSharedOwner: Boolean = true,
    val memberCount: Int = 1
) {
    fun toDomain(): ScrapbookAlbum = ScrapbookAlbum(
        id = id,
        remoteId = remoteId,
        name = name,
        subtitle = subtitle,
        accentInk = AlbumAccentInk.fromName(accentInk),
        iconKey = iconKey,
        createdAt = createdAt,
        updatedAt = updatedAt,
        sharedAlbumId = sharedAlbumId,
        inviteCode = inviteCode,
        isSharedOwner = isSharedOwner,
        memberCount = memberCount
    )

    companion object {
        fun fromDomain(album: ScrapbookAlbum): AlbumEntity = AlbumEntity(
            id = album.id,
            remoteId = album.remoteId,
            name = album.name,
            subtitle = album.subtitle,
            accentInk = album.accentInk.name,
            iconKey = album.iconKey,
            createdAt = album.createdAt,
            updatedAt = album.updatedAt,
            sharedAlbumId = album.sharedAlbumId,
            inviteCode = album.inviteCode,
            isSharedOwner = album.isSharedOwner,
            memberCount = album.memberCount
        )
    }
}
