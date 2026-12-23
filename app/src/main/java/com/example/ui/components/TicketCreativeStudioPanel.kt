package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.outlined.Draw
import com.example.model.FoilBorderStyle
import com.example.model.PaperTextureStyle
import com.example.model.PhotoFilterStyle
import com.example.model.ScrapbookAlbum
import com.example.model.TicketDraft
import com.example.model.TicketEdgeStyle
import com.example.model.TicketMoodTag
import com.example.model.TicketStickerType
import com.example.model.WashiPlacement
import com.example.model.WashiTapeStyle
import com.example.model.WaxSealColor
import com.example.model.WaxSealEmblem
import com.example.ui.audio.TactileSoundEngine
import com.example.ui.theme.CourierPrimeFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class StudioSectionGroup {
    ALL, STYLE, DECOR, EXTRAS
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TicketCreativeStudioSection(
    draft: TicketDraft,
    albums: List<ScrapbookAlbum>,
    onUpdateDraft: ((TicketDraft) -> TicketDraft) -> Unit,
    onCreateAlbum: () -> Unit,
    modifier: Modifier = Modifier,
    sectionGroup: StudioSectionGroup = StudioSectionGroup.ALL
) {
    val context = LocalContext.current
    var showDatePicker by remember { mutableStateOf(false) }
    var showAlbumPicker by remember { mutableStateOf(false) }
    var showDoodlePad by remember { mutableStateOf(false) }
    val dateFmt = remember { SimpleDateFormat("MMM dd, yyyy", Locale.US) }
    val showStyle = sectionGroup == StudioSectionGroup.ALL || sectionGroup == StudioSectionGroup.STYLE
    val showDecor = sectionGroup == StudioSectionGroup.ALL || sectionGroup == StudioSectionGroup.DECOR
    val showExtras = sectionGroup == StudioSectionGroup.ALL || sectionGroup == StudioSectionGroup.EXTRAS

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (showStyle) {
        // 1. Vintage Film Filters
        SectionLabel("Film Filter")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(PhotoFilterStyle.entries, key = { it.name }) { filter ->
                val selected = draft.effectivePhotoFilter == filter
                StudioChip(
                    label = filter.label,
                    selected = selected,
                    onClick = {
                        onUpdateDraft {
                            it.copy(
                                photoFilter = filter,
                                monochrome = filter == PhotoFilterStyle.CLASSIC_BW
                            )
                        }
                    }
                )
            }
        }

        // 2. Paper Stock Textures
        SectionLabel("Paper Texture")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(PaperTextureStyle.entries, key = { it.name }) { texture ->
                StudioChip(
                    label = texture.label,
                    selected = draft.paperTexture == texture,
                    onClick = {
                        TactileSoundEngine.play(context, TactileSoundEngine.Cue.PAPER_FLIP)
                        onUpdateDraft { it.copy(paperTexture = texture) }
                    }
                )
            }
        }

        // 3. Torn & Cut Edge Styles
        SectionLabel("Ticket Edge")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(TicketEdgeStyle.entries, key = { it.name }) { edge ->
                StudioChip(
                    label = edge.label,
                    selected = draft.edgeStyle == edge,
                    onClick = {
                        TactileSoundEngine.play(context, TactileSoundEngine.Cue.PAPER_FLIP)
                        onUpdateDraft { it.copy(edgeStyle = edge) }
                    }
                )
            }
        }

        }

        if (showDecor) {
        // 4. Washi Tape & Minimal Stickers
        SectionLabel("Washi Tape")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                StudioChip(
                    label = "None",
                    selected = draft.washiConfig.tapeStyle == null,
                    onClick = {
                        onUpdateDraft { it.copy(washiConfig = it.washiConfig.copy(tapeStyle = null)) }
                    }
                )
            }
            items(WashiTapeStyle.entries, key = { it.name }) { tape ->
                val selected = draft.washiConfig.tapeStyle == tape
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable {
                            TactileSoundEngine.play(context, TactileSoundEngine.Cue.STAMP_THUD)
                            onUpdateDraft { it.copy(washiConfig = it.washiConfig.copy(tapeStyle = tape)) }
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(tape.baseColor)
                                .border(1.dp, tape.stripeColor, CircleShape)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = tape.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }
        }

        if (draft.washiConfig.tapeStyle != null) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(WashiPlacement.entries, key = { it.name }) { placement ->
                    StudioChip(
                        label = placement.label,
                        selected = draft.washiConfig.placement == placement,
                        onClick = {
                            onUpdateDraft { it.copy(washiConfig = it.washiConfig.copy(placement = placement)) }
                        }
                    )
                }
            }
        }

        SectionLabel("Corner Sticker")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(TicketStickerType.entries, key = { it.name }) { sticker ->
                val selected = draft.washiConfig.stickerType == sticker
                StudioChip(
                    label = if (sticker.glyph.isNotBlank()) "${sticker.glyph} ${sticker.label}" else sticker.label,
                    selected = selected,
                    onClick = {
                        if (sticker != TicketStickerType.NONE) {
                            TactileSoundEngine.play(context, TactileSoundEngine.Cue.STAMP_THUD)
                        }
                        onUpdateDraft { it.copy(washiConfig = it.washiConfig.copy(stickerType = sticker)) }
                    }
                )
            }
        }

        }

        if (showExtras) {
        // 4b. Mood Tag (Color-coded ink pill)
        SectionLabel("Mood Tag")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(TicketMoodTag.entries, key = { it.name }) { mood ->
                val selected = draft.moodTag == mood
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (selected) mood.color else MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(
                        1.dp,
                        if (selected) mood.color else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable {
                            onUpdateDraft { it.copy(moodTag = mood) }
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (mood != TicketMoodTag.NONE) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) Color.White else mood.color)
                            )
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(
                            text = mood.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) Color.White else MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }
        }
        }

        if (showStyle) {
        // 4c. Embossed Foil Border
        SectionLabel("Embossed Foil Border")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(FoilBorderStyle.entries, key = { it.name }) { foil ->
                val selected = draft.foilBorder == foil
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(
                        1.dp,
                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable {
                            TactileSoundEngine.play(context, TactileSoundEngine.Cue.PAPER_FLIP)
                            onUpdateDraft { it.copy(foilBorder = foil) }
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (foil != FoilBorderStyle.NONE) {
                            Box(
                                modifier = Modifier
                                    .size(11.dp)
                                    .clip(CircleShape)
                                    .background(foil.midColor)
                                    .border(1.dp, foil.startColor, CircleShape)
                            )
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(
                            text = foil.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }
        }
        }

        if (showDecor) {
        // 4d. Wax Seal & Emblem
        SectionLabel("Wax Seal")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(WaxSealColor.entries, key = { it.name }) { seal ->
                val selected = draft.waxSeal == seal
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (selected && seal != WaxSealColor.NONE) seal.primary
                    else if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(
                        1.dp,
                        if (selected && seal != WaxSealColor.NONE) seal.rim else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable {
                            if (seal != WaxSealColor.NONE) {
                                TactileSoundEngine.play(context, TactileSoundEngine.Cue.STAMP_THUD)
                            }
                            onUpdateDraft { it.copy(waxSeal = seal) }
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (seal != WaxSealColor.NONE) {
                            Box(
                                modifier = Modifier
                                    .size(11.dp)
                                    .clip(CircleShape)
                                    .background(seal.primary)
                                    .border(1.dp, seal.highlight, CircleShape)
                            )
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(
                            text = seal.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) Color.White else MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }
        }

        if (draft.waxSeal != WaxSealColor.NONE) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(WaxSealEmblem.entries, key = { it.name }) { emblem ->
                    StudioChip(
                        label = "${emblem.glyph} ${emblem.label}",
                        selected = draft.waxEmblem == emblem,
                        onClick = {
                            TactileSoundEngine.play(context, TactileSoundEngine.Cue.STAMP_THUD)
                            onUpdateDraft { it.copy(waxEmblem = emblem) }
                        }
                    )
                }
            }
        }

        // 4e. Back-Side Handwritten Doodles & Ink Notes
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showDoodlePad = true }
                .testTag("studio_draw_back_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.Draw,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Back-Side Ink Doodle",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = if (draft.hasDoodles) "Handwritten sketch attached · Tap to edit" else "Sign or sketch freehand on the back",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = if (draft.hasDoodles) "Edit" else "Draw",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        }

        if (showExtras) {
        // 5. Scrapbook Album Assignment
        val currentAlbum = albums.firstOrNull { it.id == draft.albumId }
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showAlbumPicker = true }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = currentAlbum?.let { albumIconForKey(it.iconKey) } ?: Icons.Outlined.Folder,
                    contentDescription = null,
                    tint = currentAlbum?.accentInk?.color ?: MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Scrapbook Album",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = currentAlbum?.name ?: "None (All Memories)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "Choose",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        // 6. Upcoming Event Countdown Mode
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Upcoming event countdown",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = if (draft.isUpcomingEvent && draft.eventDateEpochMs != null) {
                                "${dateFmt.format(Date(draft.eventDateEpochMs))} · ${draft.countdownBadgeText() ?: ""}"
                            } else {
                                "Show live Days Left badge for a future show or trip"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = draft.isUpcomingEvent,
                        onCheckedChange = { checked ->
                            if (checked) {
                                onUpdateDraft {
                                    it.copy(
                                        isUpcomingEvent = true,
                                        eventDateEpochMs = it.eventDateEpochMs ?: (System.currentTimeMillis() + 7L * 24 * 60 * 60 * 1000)
                                    )
                                }
                                showDatePicker = true
                            } else {
                                onUpdateDraft { it.copy(isUpcomingEvent = false, eventDateEpochMs = null) }
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
                if (draft.isUpcomingEvent) {
                    TextButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Pick Event Date")
                    }
                }
            }
        }
        }
    }

    if (showDatePicker) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = draft.eventDateEpochMs ?: (System.currentTimeMillis() + 7L * 24 * 60 * 60 * 1000)
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { chosen ->
                            onUpdateDraft { it.copy(isUpcomingEvent = true, eventDateEpochMs = chosen) }
                        }
                        showDatePicker = false
                    }
                ) { Text("Set Date") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = state)
        }
    }

    if (showAlbumPicker) {
        AssignAlbumDialog(
            albums = albums,
            currentAlbumId = draft.albumId,
            onDismiss = { showAlbumPicker = false },
            onSelectAlbum = { albumId ->
                onUpdateDraft { it.copy(albumId = albumId) }
                showAlbumPicker = false
            },
            onCreateAlbum = {
                showAlbumPicker = false
                onCreateAlbum()
            }
        )
    }

    if (showDoodlePad) {
        DoodlePadDialog(
            draft = draft,
            onSave = { serialized ->
                onUpdateDraft { it.copy(doodlesSerialized = serialized) }
                showDoodlePad = false
            },
            onDismiss = { showDoodlePad = false }
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text.uppercase(Locale.US),
        fontFamily = CourierPrimeFamily,
        fontSize = 11.sp,
        letterSpacing = 1.2.sp,
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
private fun StudioChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        )
    }
}
