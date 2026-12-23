package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.model.TicketAlign
import com.example.model.TicketColorTheme
import com.example.model.TicketDraft
import com.example.model.TicketFontStyle
import com.example.model.TicketStampPlacement
import com.example.model.TicketTemplateType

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
    val updatedAt: Long
) {
    fun toDomain(): TicketDraft = TicketDraft(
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
        monochrome = monochrome,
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
        updatedAt = updatedAt
    )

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
            monochrome = draft.monochrome,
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
            updatedAt = draft.updatedAt
        )
    }
}
