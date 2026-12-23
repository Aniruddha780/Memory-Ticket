package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.FormatAlignLeft
import androidx.compose.material.icons.automirrored.outlined.FormatAlignRight
import androidx.compose.material.icons.outlined.Approval
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.FilterVintage
import androidx.compose.material.icons.outlined.FormatAlignCenter
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Texture
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.FoilBorderStyle
import com.example.model.PaperTextureStyle
import com.example.model.PhotoFilterStyle
import com.example.model.TicketAlign
import com.example.model.TicketColorTheme
import com.example.model.TicketDraft
import com.example.model.TicketEdgeStyle
import com.example.model.TicketFontStyle
import com.example.model.TicketStickerType
import com.example.model.WashiPlacement
import com.example.model.WashiTapeStyle
import com.example.model.WaxSealColor
import com.example.model.WaxSealEmblem
import com.example.ui.audio.TactileSoundEngine

enum class EditorSubTool(
    val label: String,
    val icon: ImageVector,
    val testTag: String
) {
    THEME("Theme", Icons.Outlined.Palette, "editor_subtool_theme"),
    FONT("Font", Icons.Outlined.TextFields, "editor_subtool_font"),
    ALIGN("Align", Icons.Outlined.FormatAlignCenter, "editor_subtool_align"),
    FILTER("Filter", Icons.Outlined.FilterVintage, "editor_subtool_filter"),
    TEXTURE("Texture", Icons.Outlined.Texture, "editor_subtool_texture"),
    EDGE("Edge", Icons.Outlined.ContentCut, "editor_subtool_edge"),
    FOIL("Foil", Icons.Outlined.AutoAwesome, "editor_subtool_foil"),

    STAMP("Stamp", Icons.Outlined.Approval, "editor_subtool_stamp"),
    TAPE("Tape", Icons.Outlined.Bookmarks, "editor_subtool_tape"),
    STICKER("Sticker", Icons.Outlined.StarOutline, "editor_subtool_sticker"),
    WAX_SEAL("Wax Seal", Icons.Outlined.WorkspacePremium, "editor_subtool_wax"),
    DOODLE("Doodle", Icons.Outlined.Draw, "editor_subtool_doodle");

    companion object {
        val styleTools = listOf(THEME, FONT, ALIGN, FILTER, TEXTURE, EDGE, FOIL)
        val decorTools = listOf(STAMP, TAPE, STICKER, WAX_SEAL, DOODLE)
    }
}

/**
 * Compact floating icon bar shown directly above the editor bottom bar for Style & Decor.
 */
@Composable
fun EditorSubToolIconBar(
    tools: List<EditorSubTool>,
    onSelectTool: (EditorSubTool) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)),
        shadowElevation = 6.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .testTag("editor_subtool_icon_bar")
    ) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(tools, key = { it.name }) { tool ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onSelectTool(tool) }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag(tool.testTag)
                ) {
                    Icon(
                        imageVector = tool.icon,
                        contentDescription = tool.label,
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(21.dp)
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = tool.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * Exclusive focused option picker bar that temporarily replaces the bottom bar and icon bar
 * when editing a single Style or Decor attribute (e.g., Paper Texture, Ticket Edge, Stamp).
 */
@Composable
fun EditorSubToolOptionBar(
    tool: EditorSubTool,
    draft: TicketDraft,
    onUpdateDraft: ((TicketDraft) -> TicketDraft) -> Unit,
    onStampEdited: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)),
        shadowElevation = 10.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("editor_subtool_option_bar")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("editor_subtool_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back to tool bar",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Icon(
                    imageVector = tool.icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = tool.label,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                when (tool) {
                    EditorSubTool.THEME -> {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(TicketColorTheme.entries, key = { it.name }) { theme ->
                                val active = theme == draft.colorTheme
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.clickable {
                                        onUpdateDraft { it.copy(colorTheme = theme) }
                                    }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(theme.swatch)
                                            .border(
                                                width = if (active) 2.5.dp else 1.dp,
                                                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                                shape = CircleShape
                                            )
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = theme.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (active) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    EditorSubTool.FONT -> {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(TicketFontStyle.entries, key = { it.name }) { style ->
                                OptionBarChip(
                                    label = style.label,
                                    selected = style == draft.fontStyle,
                                    onClick = { onUpdateDraft { it.copy(fontStyle = style) } }
                                )
                            }
                        }
                    }

                    EditorSubTool.ALIGN -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TicketAlign.entries.forEach { align ->
                                val active = align == draft.textAlign
                                val icon = when (align) {
                                    TicketAlign.START -> Icons.AutoMirrored.Outlined.FormatAlignLeft
                                    TicketAlign.CENTER -> Icons.Outlined.FormatAlignCenter
                                    TicketAlign.END -> Icons.AutoMirrored.Outlined.FormatAlignRight
                                }
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                    border = BorderStroke(
                                        1.dp,
                                        if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onUpdateDraft { it.copy(textAlign = align) } }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(vertical = 12.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = align.label,
                                            tint = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = align.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground
                                        )
                                    }
                                }
                            }
                        }
                    }

                    EditorSubTool.FILTER -> {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(PhotoFilterStyle.entries, key = { it.name }) { filter ->
                                OptionBarChip(
                                    label = filter.label,
                                    selected = draft.effectivePhotoFilter == filter,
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
                    }

                    EditorSubTool.TEXTURE -> {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(PaperTextureStyle.entries, key = { it.name }) { texture ->
                                OptionBarChip(
                                    label = texture.label,
                                    selected = draft.paperTexture == texture,
                                    onClick = {
                                        TactileSoundEngine.play(context, TactileSoundEngine.Cue.PAPER_FLIP)
                                        onUpdateDraft { it.copy(paperTexture = texture) }
                                    }
                                )
                            }
                        }
                    }

                    EditorSubTool.EDGE -> {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(TicketEdgeStyle.entries, key = { it.name }) { edge ->
                                OptionBarChip(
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

                    EditorSubTool.FOIL -> {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(FoilBorderStyle.entries, key = { it.name }) { foil ->
                                val selected = draft.foilBorder == foil
                                OptionBarChip(
                                    label = foil.label,
                                    selected = selected,
                                    swatchColor = if (foil != FoilBorderStyle.NONE) foil.midColor else null,
                                    swatchBorder = if (foil != FoilBorderStyle.NONE) foil.startColor else null,
                                    onClick = {
                                        TactileSoundEngine.play(context, TactileSoundEngine.Cue.PAPER_FLIP)
                                        onUpdateDraft { it.copy(foilBorder = foil) }
                                    }
                                )
                            }
                        }
                    }

                    EditorSubTool.STAMP -> {
                        StampDecoratorTray(
                            stamps = draft.stamps,
                            onUpdateStamps = { updated ->
                                onUpdateDraft { it.copy(stamps = updated) }
                            },
                            onStampEdited = onStampEdited,
                            dateText = draft.dateText,
                            locationText = draft.location,
                            serialNumber = draft.serialNumber
                        )
                    }

                    EditorSubTool.TAPE -> {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item(key = "tape_none") {
                                    OptionBarChip(
                                        label = "None",
                                        selected = draft.washiConfig.tapeStyle == null,
                                        onClick = {
                                            onUpdateDraft { it.copy(washiConfig = it.washiConfig.copy(tapeStyle = null)) }
                                        }
                                    )
                                }
                                items(WashiTapeStyle.entries, key = { it.name }) { tape ->
                                    OptionBarChip(
                                        label = tape.label,
                                        selected = draft.washiConfig.tapeStyle == tape,
                                        swatchColor = tape.baseColor,
                                        swatchBorder = tape.stripeColor,
                                        onClick = {
                                            TactileSoundEngine.play(context, TactileSoundEngine.Cue.STAMP_THUD)
                                            onUpdateDraft { it.copy(washiConfig = it.washiConfig.copy(tapeStyle = tape)) }
                                        }
                                    )
                                }
                            }
                            if (draft.washiConfig.tapeStyle != null) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(WashiPlacement.entries, key = { it.name }) { placement ->
                                        OptionBarChip(
                                            label = placement.label,
                                            selected = draft.washiConfig.placement == placement,
                                            onClick = {
                                                onUpdateDraft {
                                                    it.copy(washiConfig = it.washiConfig.copy(placement = placement))
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    EditorSubTool.STICKER -> {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(TicketStickerType.entries, key = { it.name }) { sticker ->
                                OptionBarChip(
                                    label = if (sticker.glyph.isNotBlank()) "${sticker.glyph} ${sticker.label}" else sticker.label,
                                    selected = draft.washiConfig.stickerType == sticker,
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

                    EditorSubTool.WAX_SEAL -> {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(WaxSealColor.entries, key = { it.name }) { seal ->
                                    val selected = draft.waxSeal == seal
                                    OptionBarChip(
                                        label = seal.label,
                                        selected = selected,
                                        swatchColor = if (seal != WaxSealColor.NONE) seal.primary else null,
                                        swatchBorder = if (seal != WaxSealColor.NONE) seal.highlight else null,
                                        activeContainerColor = if (seal != WaxSealColor.NONE) seal.primary else null,
                                        onClick = {
                                            if (seal != WaxSealColor.NONE) {
                                                TactileSoundEngine.play(context, TactileSoundEngine.Cue.STAMP_THUD)
                                            }
                                            onUpdateDraft { it.copy(waxSeal = seal) }
                                        }
                                    )
                                }
                            }
                            if (draft.waxSeal != WaxSealColor.NONE) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(WaxSealEmblem.entries, key = { it.name }) { emblem ->
                                        OptionBarChip(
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
                        }
                    }

                    EditorSubTool.DOODLE -> Unit
                }
            }
        }
    }
}

@Composable
private fun OptionBarChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    swatchColor: Color? = null,
    swatchBorder: Color? = null,
    activeContainerColor: Color? = null
) {
    val bgColor = when {
        selected && activeContainerColor != null -> activeContainerColor
        selected -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val borderColor = when {
        selected && activeContainerColor != null -> activeContainerColor
        selected -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    val textColor = when {
        selected && activeContainerColor != null -> Color.White
        selected -> MaterialTheme.colorScheme.onPrimary
        else -> MaterialTheme.colorScheme.onBackground
    }

    Surface(
        shape = RoundedCornerShape(50),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (swatchColor != null && swatchBorder != null) {
                Box(
                    modifier = Modifier
                        .size(11.dp)
                        .clip(CircleShape)
                        .background(swatchColor)
                        .border(1.dp, swatchBorder, CircleShape)
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = textColor,
                maxLines = 1
            )
        }
    }
}
