package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.model.FoilBorderStyle
import com.example.model.PaperTextureStyle
import com.example.model.PhotoFilterStyle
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

@Entity(tableName = "tickets")
data class TicketEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val templateType: String,
    val title: String,
    val names: String,
    val location: String,
    val extraDetail: String,
    val dateText: String,
    val timeText: String,
    val message: String,
    val serialNumber: String,
    val photoPathsSerialized: String,
    val fontStyle: String,
    val textAlign: String,
    val colorTheme: String,
    val photoScale: Float,
    val photoOffsetX: Float,
    val photoOffsetY: Float,
    val monochrome: Boolean,
    val showBarcode: Boolean,
    val showQrCode: Boolean,
    val isFavorite: Boolean,
    val voiceNotePath: String? = null,
    val voiceNoteDurationMs: Long = 0L,
    val backSideNote: String = "",
    val stampsSerialized: String = "",
    val remoteId: String? = null,
    val lastSyncedAt: Long = 0L,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAtEpochMs: Long? = null,
    val albumId: Long? = null,
    val isUpcomingEvent: Boolean = false,
    val eventDateEpochMs: Long? = null,
    val photoFilter: String = PhotoFilterStyle.ORIGINAL.name,
    val paperTexture: String = PaperTextureStyle.SMOOTH.name,
    val edgeStyle: String = TicketEdgeStyle.NOTCHED.name,
    val washiSerialized: String = "",
    val moodTag: String = TicketMoodTag.NONE.name,
    val waxSeal: String = WaxSealColor.NONE.name,
    val waxEmblem: String = WaxSealEmblem.HEART.name,
    val foilBorder: String = FoilBorderStyle.NONE.name,
    val doodlesSerialized: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val isArchived: Boolean = false
) {
    fun toDomain(): TicketDraft {
        val parsedFilter = PhotoFilterStyle.fromName(photoFilter)
        val effectiveFilter = if (parsedFilter == PhotoFilterStyle.ORIGINAL && monochrome) {
            PhotoFilterStyle.CLASSIC_BW
        } else {
            parsedFilter
        }
        return TicketDraft(
            id = id,
            templateType = TicketTemplateType.fromName(templateType),
            title = title,
            names = names,
            location = location,
            extraDetail = extraDetail,
            dateText = dateText,
            timeText = timeText,
            message = message,
            serialNumber = serialNumber,
            photoPaths = photoPathsSerialized.split(DELIMITER).filter { it.isNotBlank() },
            fontStyle = TicketFontStyle.entries.firstOrNull { it.name == fontStyle } ?: TicketFontStyle.SERIF,
            textAlign = TicketAlign.entries.firstOrNull { it.name == textAlign } ?: TicketAlign.CENTER,
            colorTheme = TicketColorTheme.entries.firstOrNull { it.name == colorTheme } ?: TicketColorTheme.CREAM_CLASSIC,
            photoScale = photoScale,
            photoOffsetX = photoOffsetX,
            photoOffsetY = photoOffsetY,
            monochrome = effectiveFilter == PhotoFilterStyle.CLASSIC_BW,
            showBarcode = showBarcode,
            showQrCode = showQrCode,
            isFavorite = isFavorite,
            voiceNotePath = voiceNotePath,
            voiceNoteDurationMs = voiceNoteDurationMs,
            backSideNote = backSideNote,
            stamps = TicketStampPlacement.deserializeList(stampsSerialized),
            remoteId = remoteId,
            lastSyncedAt = lastSyncedAt,
            createdAt = createdAt,
            updatedAt = updatedAt,
            deletedAtEpochMs = deletedAtEpochMs,
            albumId = albumId,
            isUpcomingEvent = isUpcomingEvent,
            eventDateEpochMs = eventDateEpochMs,
            photoFilter = effectiveFilter,
            paperTexture = PaperTextureStyle.fromName(paperTexture),
            edgeStyle = TicketEdgeStyle.fromName(edgeStyle),
            washiConfig = TicketWashiConfig.deserialize(washiSerialized),
            moodTag = TicketMoodTag.fromName(moodTag),
            waxSeal = WaxSealColor.fromName(waxSeal),
            waxEmblem = WaxSealEmblem.fromName(waxEmblem),
            foilBorder = FoilBorderStyle.fromName(foilBorder),
            doodlesSerialized = doodlesSerialized,
            latitude = latitude,
            longitude = longitude,
            isArchived = isArchived
        )
    }

    companion object {
        private const val DELIMITER = "|||"

        fun fromDomain(draft: TicketDraft): TicketEntity = TicketEntity(
            id = draft.id,
            templateType = draft.templateType.name,
            title = draft.title,
            names = draft.names,
            location = draft.location,
            extraDetail = draft.extraDetail,
            dateText = draft.dateText,
            timeText = draft.timeText,
            message = draft.message,
            serialNumber = draft.serialNumber,
            photoPathsSerialized = draft.photoPaths.joinToString(DELIMITER),
            fontStyle = draft.fontStyle.name,
            textAlign = draft.textAlign.name,
            colorTheme = draft.colorTheme.name,
            photoScale = draft.photoScale,
            photoOffsetX = draft.photoOffsetX,
            photoOffsetY = draft.photoOffsetY,
            monochrome = draft.effectivePhotoFilter == PhotoFilterStyle.CLASSIC_BW,
            showBarcode = draft.showBarcode,
            showQrCode = draft.showQrCode,
            isFavorite = draft.isFavorite,
            voiceNotePath = draft.voiceNotePath,
            voiceNoteDurationMs = draft.voiceNoteDurationMs,
            backSideNote = draft.backSideNote,
            stampsSerialized = TicketStampPlacement.serializeList(draft.stamps),
            remoteId = draft.remoteId,
            lastSyncedAt = draft.lastSyncedAt,
            createdAt = draft.createdAt,
            updatedAt = draft.updatedAt,
            deletedAtEpochMs = draft.deletedAtEpochMs,
            albumId = draft.albumId,
            isUpcomingEvent = draft.isUpcomingEvent,
            eventDateEpochMs = draft.eventDateEpochMs,
            photoFilter = draft.effectivePhotoFilter.name,
            paperTexture = draft.paperTexture.name,
            edgeStyle = draft.edgeStyle.name,
            washiSerialized = draft.washiConfig.serialize(),
            moodTag = draft.moodTag.name,
            waxSeal = draft.waxSeal.name,
            waxEmblem = draft.waxEmblem.name,
            foilBorder = draft.foilBorder.name,
            doodlesSerialized = draft.doodlesSerialized,
            latitude = draft.latitude,
            longitude = draft.longitude,
            isArchived = draft.isArchived
        )
    }
}
