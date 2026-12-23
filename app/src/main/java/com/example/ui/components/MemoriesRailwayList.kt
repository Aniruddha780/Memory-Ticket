package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.LibraryAdd
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ScrapbookAlbum
import com.example.model.TicketDraft
import com.example.model.TicketMoodTag
import com.example.ui.theme.CourierPrimeFamily
import kotlin.math.hypot

/**
 * Single alternating station item along a continuous C1-smooth zigzag railway track.
 * Every item's rail enters at (0.50w, 0) and exits at (0.50w, h) so consecutive rows
 * connect seamlessly into one unbroken track ending at the vintage steam engine footer.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RailwayTicketItem(
    ticket: TicketDraft,
    index: Int,
    totalCount: Int,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    onTicketClick: () -> Unit,
    onTicketLongClick: () -> Unit = {},
    onToggleFavorite: () -> Unit,
    onEditTicket: () -> Unit,
    onDownloadTicket: () -> Unit = {},
    onArchiveTicket: () -> Unit = {},
    onShareTicket: () -> Unit = {},
    onMoveTicketToAlbum: () -> Unit = {},
    onDuplicateTicket: () -> Unit = {},
    onDeleteTicket: () -> Unit,
    modifier: Modifier = Modifier
) {
    val railIsLeft = index % 2 != 0
    val ticketOnLeft = !railIsLeft
    val haptics = LocalHapticFeedback.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val onBgColor = MaterialTheme.colorScheme.onBackground
    val surfaceColor = MaterialTheme.colorScheme.surface
    val stationCode = "STN ${(index + 1).toString().padStart(2, '0')}"
    var menuExpanded by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .testTag("railway_ticket_row_$index")
    ) {
        val sideMargin = 8.dp
        val railClearance = 8.dp
        val cardWidth = (maxWidth * (1f - ZIGZAG_TANGENT_FRACTION) - sideMargin - railClearance).coerceAtLeast(108.dp)

        // Continuous zigzag rail track (unchanged geometry); rivet attaches to the opposite side
        Canvas(
            modifier = Modifier.matchParentSize()
        ) {
            drawZigzagRailSegment(
                isLeft = railIsLeft,
                attachOnLeft = ticketOnLeft,
                isFirst = index == 0,
                isLast = index == totalCount - 1,
                accentColor = primaryColor,
                brassColor = Color(0xFFB88635),
                sleeperColor = Color(0xFF6A4E3A),
                sleeperHighlight = Color(0xFF8B6A52),
                railColor = Color(0xFF474340),
                railHighlight = Color(0xFFA29B92),
                ballastColor = onBgColor.copy(alpha = 0.09f),
                stationFill = surfaceColor
            )
        }

        // Station milepost stamp positioned cleanly in the open outer corner opposite the ticket
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = Color(0xFFF3C64E),
            shadowElevation = 1.dp,
            modifier = Modifier
                .align(if (ticketOnLeft) Alignment.TopEnd else Alignment.TopStart)
                .padding(
                    start = if (ticketOnLeft) 0.dp else 10.dp,
                    end = if (ticketOnLeft) 10.dp else 0.dp,
                    top = if (index == 0) 20.dp else 14.dp
                )
                .border(1.dp, Color(0xFF2B241E), RoundedCornerShape(4.dp))
        ) {
            Text(
                text = stationCode,
                fontFamily = CourierPrimeFamily,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF1F1A17),
                letterSpacing = 0.6.sp,
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
            )
        }

        // Ticket card placed on the opposite side of the curved rail (unchanged track)
        Column(
            modifier = Modifier
                .align(if (ticketOnLeft) Alignment.CenterStart else Alignment.CenterEnd)
                .padding(
                    start = if (ticketOnLeft) sideMargin else 0.dp,
                    end = if (ticketOnLeft) 0.dp else sideMargin,
                    top = if (index == 0) 16.dp else 10.dp,
                    bottom = 10.dp
                )
                .width(cardWidth)
                .graphicsLayer {
                    scaleX = if (isSelected) 0.97f else 1f
                    scaleY = if (isSelected) 0.97f else 1f
                }
                .then(
                    if (isSelected) {
                        Modifier.border(2.dp, primaryColor, RoundedCornerShape(14.dp))
                    } else {
                        Modifier
                    }
                )
                .clip(RoundedCornerShape(12.dp))
                .testTag("saved_ticket_${ticket.id}")
                .combinedClickable(
                    onClick = onTicketClick,
                    onLongClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onTicketLongClick()
                    }
                )
                .padding(vertical = 2.dp)
        ) {
            Box {
                ScaledTicketPreview(draft = ticket)

                if (isSelectionMode) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(
                                if (isSelected) primaryColor
                                else MaterialTheme.colorScheme.background.copy(alpha = 0.9f)
                            )
                            .border(
                                2.dp,
                                if (isSelected) primaryColor else MaterialTheme.colorScheme.outline,
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = "Selected",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                } else {
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .testTag("ticket_fav_button_${ticket.id}")
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
                            shadowElevation = 1.dp,
                            border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                            modifier = Modifier.size(26.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (ticket.isFavorite) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                                    contentDescription = "Favourite",
                                    tint = if (ticket.isFavorite) secondaryColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            // Ticket metadata bar (kept clean and compact beside the track)
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                shadowElevation = 1.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = 0.8.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(10.dp)
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 8.dp, end = 2.dp, top = 5.dp, bottom = if (isSelectionMode) 5.dp else 0.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (ticket.moodTag != TicketMoodTag.NONE) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(ticket.moodTag.color)
                            )
                            Spacer(Modifier.width(5.dp))
                        }
                        Text(
                            text = ticket.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (ticket.hasVoiceNote) {
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Outlined.GraphicEq,
                                contentDescription = "Has voice memory",
                                tint = primaryColor,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }

                    Text(
                        text = ticket.dateText.ifBlank { ticket.templateType.shortName },
                        fontFamily = CourierPrimeFamily,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (!isSelectionMode) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = onEditTicket,
                                    modifier = Modifier.testTag("ticket_edit_button_${ticket.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Edit,
                                        contentDescription = "Edit ticket",
                                        tint = MaterialTheme.colorScheme.onBackground,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Box {
                                    IconButton(
                                        onClick = { menuExpanded = true },
                                        modifier = Modifier.testTag("ticket_more_button_${ticket.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.MoreVert,
                                            contentDescription = "More ticket actions",
                                            tint = MaterialTheme.colorScheme.onBackground,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = menuExpanded,
                                        onDismissRequest = { menuExpanded = false }
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("Share") },
                                            leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
                                            onClick = {
                                                menuExpanded = false
                                                onShareTicket()
                                            },
                                            modifier = Modifier.testTag("ticket_menu_share_${ticket.id}")
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Archive") },
                                            leadingIcon = { Icon(Icons.Outlined.Archive, contentDescription = null) },
                                            onClick = {
                                                menuExpanded = false
                                                onArchiveTicket()
                                            },
                                            modifier = Modifier.testTag("ticket_menu_archive_${ticket.id}")
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Download") },
                                            leadingIcon = { Icon(Icons.Outlined.Download, contentDescription = null) },
                                            onClick = {
                                                menuExpanded = false
                                                onDownloadTicket()
                                            },
                                            modifier = Modifier.testTag("ticket_menu_download_${ticket.id}")
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                                            leadingIcon = {
                                                Icon(
                                                    Icons.Outlined.DeleteOutline,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            },
                                            onClick = {
                                                menuExpanded = false
                                                onDeleteTicket()
                                            },
                                            modifier = Modifier.testTag("ticket_menu_delete_${ticket.id}")
                                        )
                                        HorizontalDivider()
                                        DropdownMenuItem(
                                            text = { Text("Move to album") },
                                            leadingIcon = {
                                                Icon(Icons.AutoMirrored.Outlined.DriveFileMove, contentDescription = null)
                                            },
                                            onClick = {
                                                menuExpanded = false
                                                onMoveTicketToAlbum()
                                            },
                                            modifier = Modifier.testTag("ticket_menu_move_album_${ticket.id}")
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Duplicate") },
                                            leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                                            onClick = {
                                                menuExpanded = false
                                                onDuplicateTicket()
                                            },
                                            modifier = Modifier.testTag("ticket_menu_duplicate_${ticket.id}")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Album station rendered right along the same C1-smooth zigzag railway track as tickets,
 * with a vintage folder preview card, Edit icon, and 3-dots overflow menu.
 */
@Composable
fun RailwayAlbumItem(
    album: ScrapbookAlbum,
    coverTickets: List<TicketDraft>,
    ticketCount: Int,
    index: Int,
    totalCount: Int,
    onOpenAlbum: () -> Unit,
    onEditAlbum: () -> Unit,
    onImportTickets: () -> Unit,
    onDownloadAlbum: () -> Unit,
    onArchiveAlbum: () -> Unit,
    onShareAlbum: () -> Unit,
    onDuplicateAlbum: () -> Unit,
    onDeleteAlbum: () -> Unit,
    modifier: Modifier = Modifier
) {
    val railIsLeft = index % 2 != 0
    val albumOnLeft = !railIsLeft
    val primaryColor = MaterialTheme.colorScheme.primary
    val onBgColor = MaterialTheme.colorScheme.onBackground
    val surfaceColor = MaterialTheme.colorScheme.surface
    val stationCode = "STN ${(index + 1).toString().padStart(2, '0')}"
    var menuExpanded by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .testTag("railway_album_row_${album.id}")
    ) {
        val sideMargin = 8.dp
        val railClearance = 8.dp
        val cardWidth = (maxWidth * (1f - ZIGZAG_TANGENT_FRACTION) - sideMargin - railClearance).coerceAtLeast(108.dp)

        Canvas(modifier = Modifier.matchParentSize()) {
            drawZigzagRailSegment(
                isLeft = railIsLeft,
                attachOnLeft = albumOnLeft,
                isFirst = index == 0,
                isLast = index == totalCount - 1,
                accentColor = primaryColor,
                brassColor = Color(0xFFB88635),
                sleeperColor = Color(0xFF6A4E3A),
                sleeperHighlight = Color(0xFF8B6A52),
                railColor = Color(0xFF474340),
                railHighlight = Color(0xFFA29B92),
                ballastColor = onBgColor.copy(alpha = 0.09f),
                stationFill = surfaceColor
            )
        }

        Surface(
            shape = RoundedCornerShape(4.dp),
            color = Color(0xFFF3C64E),
            shadowElevation = 1.dp,
            modifier = Modifier
                .align(if (albumOnLeft) Alignment.TopEnd else Alignment.TopStart)
                .padding(
                    start = if (albumOnLeft) 0.dp else 10.dp,
                    end = if (albumOnLeft) 10.dp else 0.dp,
                    top = if (index == 0) 20.dp else 14.dp
                )
                .border(1.dp, Color(0xFF2B241E), RoundedCornerShape(4.dp))
        ) {
            Text(
                text = stationCode,
                fontFamily = CourierPrimeFamily,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF1F1A17),
                letterSpacing = 0.6.sp,
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
            )
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.94f),
            border = BorderStroke(1.2.dp, primaryColor.copy(alpha = 0.45f)),
            shadowElevation = 2.dp,
            modifier = Modifier
                .align(if (albumOnLeft) Alignment.CenterStart else Alignment.CenterEnd)
                .padding(
                    start = if (albumOnLeft) sideMargin else 0.dp,
                    end = if (albumOnLeft) 0.dp else sideMargin,
                    top = if (index == 0) 16.dp else 10.dp,
                    bottom = 10.dp
                )
                .width(cardWidth)
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onOpenAlbum)
                .testTag("saved_album_${album.id}")
        ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 8.dp, end = 2.dp, top = 8.dp, bottom = 0.dp)
                ) {
                    // Header strip: album badge + "ALBUM" tag
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(primaryColor.copy(alpha = 0.14f))
                                .border(1.dp, primaryColor.copy(alpha = 0.35f), RoundedCornerShape(8.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = albumIconForKey(album.iconKey),
                                contentDescription = album.name,
                                tint = primaryColor,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ALBUM",
                                fontFamily = CourierPrimeFamily,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.7.sp,
                                color = primaryColor,
                                maxLines = 1
                            )
                            Text(
                                text = album.name,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    // Cover preview or empty placeholder
                    if (coverTickets.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(end = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            coverTickets.take(2).forEach { cover ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(6.dp))
                                        .border(0.8.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp))
                                ) {
                                    ScaledTicketPreview(draft = cover)
                                }
                            }
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.background.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(end = 6.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.PhotoLibrary,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "No photo present",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(4.dp))

                    Text(
                        text = if (ticketCount == 0) "Empty album" else "$ticketCount ticket${if (ticketCount == 1) "" else "s"}",
                        fontFamily = CourierPrimeFamily,
                        fontSize = 9.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    // Bottom row: Edit + 3-dots menu
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.End
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onEditAlbum,
                                modifier = Modifier.testTag("album_edit_button_${album.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = "Edit album",
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { menuExpanded = true },
                                modifier = Modifier.testTag("album_more_button_${album.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.MoreVert,
                                    contentDescription = "More album actions",
                                    tint = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Share") },
                                    leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        onShareAlbum()
                                    },
                                    modifier = Modifier.testTag("album_menu_share_${album.id}")
                                )
                                if (ticketCount > 0) {
                                    DropdownMenuItem(
                                        text = { Text("Archive") },
                                        leadingIcon = { Icon(Icons.Outlined.Archive, contentDescription = null) },
                                        onClick = {
                                            menuExpanded = false
                                            onArchiveAlbum()
                                        },
                                        modifier = Modifier.testTag("album_menu_archive_${album.id}")
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Download") },
                                        leadingIcon = { Icon(Icons.Outlined.Download, contentDescription = null) },
                                        onClick = {
                                            menuExpanded = false
                                            onDownloadAlbum()
                                        },
                                        modifier = Modifier.testTag("album_menu_download_${album.id}")
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Outlined.DeleteOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onDeleteAlbum()
                                    },
                                    modifier = Modifier.testTag("album_menu_delete_${album.id}")
                                )
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("Import") },
                                    leadingIcon = { Icon(Icons.Outlined.LibraryAdd, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        onImportTickets()
                                    },
                                    modifier = Modifier.testTag("album_menu_import_${album.id}")
                                )
                                DropdownMenuItem(
                                    text = { Text("Duplicate") },
                                    leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        onDuplicateAlbum()
                                    },
                                    modifier = Modifier.testTag("album_menu_duplicate_${album.id}")
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

internal const val ZIGZAG_TANGENT_FRACTION = 0.62f

/**
 * Shared exact centerline coordinates for one station row along the C1-smooth zigzag track.
 * Enters vertically at (0.50w, topStartY), touches the station edge tangentially at
 * (0.80w or 0.20w, 0.50h) with a strictly vertical tangent, and exits vertically at (0.50w, h).
 */
internal fun buildZigzagSegmentPoints(
    width: Float,
    height: Float,
    isLeft: Boolean,
    isFirst: Boolean,
    density: Float,
    yOffset: Float = 0f,
    stepsPerHalf: Int = 26
): List<Offset> {
    val centerX = width * 0.50f
    val tangentX = if (isLeft) width * ZIGZAG_TANGENT_FRACTION else width * (1f - ZIGZAG_TANGENT_FRACTION)
    val tangentY = height * 0.50f
    val topStartY = if (isFirst) (12f * density).coerceAtMost(height * 0.1f) else 0f

    val points = ArrayList<Offset>(stepsPerHalf * 2 + 1)

    // Top half: (centerX, topStartY) -> (tangentX, tangentY) with vertical tangents at both ends
    val topSpan = tangentY - topStartY
    val tP0 = Offset(centerX, topStartY + yOffset)
    val tC1 = Offset(centerX, topStartY + topSpan * 0.46f + yOffset)
    val tC2 = Offset(tangentX, topStartY + topSpan * 0.54f + yOffset)
    val tP3 = Offset(tangentX, tangentY + yOffset)
    for (i in 0..stepsPerHalf) {
        val t = i.toFloat() / stepsPerHalf
        points.add(cubicBezier(tP0, tC1, tC2, tP3, t))
    }

    // Bottom half: (tangentX, tangentY) -> (centerX, height) with vertical tangents at both ends
    val botSpan = height - tangentY
    val bP0 = Offset(tangentX, tangentY + yOffset)
    val bC1 = Offset(tangentX, tangentY + botSpan * 0.46f + yOffset)
    val bC2 = Offset(centerX, tangentY + botSpan * 0.54f + yOffset)
    val bP3 = Offset(centerX, height + yOffset)
    for (i in 1..stepsPerHalf) {
        val t = i.toFloat() / stepsPerHalf
        points.add(cubicBezier(bP0, bC1, bC2, bP3, t))
    }

    return points
}

private fun DrawScope.drawZigzagRailSegment(
    isLeft: Boolean,
    attachOnLeft: Boolean = isLeft,
    isFirst: Boolean,
    isLast: Boolean,
    accentColor: Color,
    brassColor: Color,
    sleeperColor: Color,
    sleeperHighlight: Color,
    railColor: Color,
    railHighlight: Color,
    ballastColor: Color,
    stationFill: Color
) {
    val w = size.width
    val h = size.height
    if (w <= 1f || h <= 1f) return

    val centerX = w * 0.50f
    val tangentX = if (isLeft) w * ZIGZAG_TANGENT_FRACTION else w * (1f - ZIGZAG_TANGENT_FRACTION)
    val tangentY = h * 0.50f
    val topStartY = if (isFirst) 12.dp.toPx().coerceAtMost(h * 0.1f) else 0f

    val points = buildZigzagSegmentPoints(
        width = w,
        height = h,
        isLeft = isLeft,
        isFirst = isFirst,
        density = density
    )

    // Compute cumulative arc lengths for evenly spaced wooden sleepers
    val arcLengths = FloatArray(points.size)
    for (i in 1 until points.size) {
        arcLengths[i] = arcLengths[i - 1] + hypot(
            points[i].x - points[i - 1].x,
            points[i].y - points[i - 1].y
        )
    }
    val totalLen = arcLengths.last()

    // 1. Soft gravel ballast bed underneath
    val centerPath = Path().apply {
        moveTo(points[0].x, points[0].y)
        for (i in 1 until points.size) {
            lineTo(points[i].x, points[i].y)
        }
    }
    drawPath(
        path = centerPath,
        color = ballastColor,
        style = Stroke(width = 18.dp.toPx(), cap = StrokeCap.Round)
    )

    // 2. Wooden sleeper ties perpendicular to curve tangent
    val tieSpacingPx = 10.dp.toPx()
    val tieHalfWidthPx = 7.4.dp.toPx()
    val tieStrokePx = 2.8.dp.toPx()
    var dist = if (isFirst) 3.dp.toPx() else tieSpacingPx * 0.4f
    var segIdx = 0
    while (dist <= totalLen - 2.dp.toPx()) {
        while (segIdx < points.lastIndex - 1 && arcLengths[segIdx + 1] < dist) segIdx++
        val segLen = (arcLengths[segIdx + 1] - arcLengths[segIdx]).coerceAtLeast(0.001f)
        val frac = ((dist - arcLengths[segIdx]) / segLen).coerceIn(0f, 1f)
        val pA = points[segIdx]
        val pB = points[segIdx + 1]
        val px = pA.x + (pB.x - pA.x) * frac
        val py = pA.y + (pB.y - pA.y) * frac
        val dx = pB.x - pA.x
        val dy = pB.y - pA.y
        val len = hypot(dx, dy).coerceAtLeast(0.001f)
        val nx = -dy / len
        val ny = dx / len

        drawLine(
            color = sleeperColor,
            start = Offset(px - nx * tieHalfWidthPx, py - ny * tieHalfWidthPx),
            end = Offset(px + nx * tieHalfWidthPx, py + ny * tieHalfWidthPx),
            strokeWidth = tieStrokePx,
            cap = StrokeCap.Round
        )
        drawLine(
            color = sleeperHighlight.copy(alpha = 0.55f),
            start = Offset(px - nx * (tieHalfWidthPx - 1.2.dp.toPx()), py - ny * (tieHalfWidthPx - 1.2.dp.toPx()) - 0.6.dp.toPx()),
            end = Offset(px + nx * (tieHalfWidthPx - 1.2.dp.toPx()), py + ny * (tieHalfWidthPx - 1.2.dp.toPx()) - 0.6.dp.toPx()),
            strokeWidth = 1.dp.toPx(),
            cap = StrokeCap.Round
        )
        dist += tieSpacingPx
    }

    // 3. Parallel iron rails offset on both sides of the curve
    val railOffsetPx = 4.2.dp.toPx()
    val leftRail = Path()
    val rightRail = Path()
    for (i in points.indices) {
        val prev = points[(i - 1).coerceAtLeast(0)]
        val next = points[(i + 1).coerceAtMost(points.lastIndex)]
        val dx = next.x - prev.x
        val dy = next.y - prev.y
        val len = hypot(dx, dy).coerceAtLeast(0.001f)
        val nx = -dy / len
        val ny = dx / len
        val lx = points[i].x + nx * railOffsetPx
        val ly = points[i].y + ny * railOffsetPx
        val rx = points[i].x - nx * railOffsetPx
        val ry = points[i].y - ny * railOffsetPx
        if (i == 0) {
            leftRail.moveTo(lx, ly)
            rightRail.moveTo(rx, ry)
        } else {
            leftRail.lineTo(lx, ly)
            rightRail.lineTo(rx, ry)
        }
    }
    val railStroke = Stroke(width = 2.1.dp.toPx(), cap = StrokeCap.Round)
    val railShine = Stroke(width = 0.75.dp.toPx(), cap = StrokeCap.Round)
    drawPath(leftRail, color = railColor, style = railStroke)
    drawPath(rightRail, color = railColor, style = railStroke)
    drawPath(leftRail, color = railHighlight.copy(alpha = 0.65f), style = railShine)
    drawPath(rightRail, color = railHighlight.copy(alpha = 0.65f), style = railShine)

    // 4. First station origin buffer bar
    if (isFirst) {
        val barHalf = 11.dp.toPx()
        drawLine(
            color = Color(0xFFB83227),
            start = Offset(centerX - barHalf, topStartY),
            end = Offset(centerX + barHalf, topStartY),
            strokeWidth = 4.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawCircle(
            color = brassColor,
            radius = 2.5.dp.toPx(),
            center = Offset(centerX - barHalf + 2.dp.toPx(), topStartY)
        )
        drawCircle(
            color = brassColor,
            radius = 2.5.dp.toPx(),
            center = Offset(centerX + barHalf - 2.dp.toPx(), topStartY)
        )
    }

    // 5. Direct tangent attachment rivet (connects to card edge on the opposite side of the rail)
    val cardEdgeX = if (attachOnLeft) tangentX - 8.dp.toPx() else tangentX + 8.dp.toPx()
    drawLine(
        color = brassColor,
        start = Offset(cardEdgeX, tangentY),
        end = Offset(tangentX, tangentY),
        strokeWidth = 3.dp.toPx(),
        cap = StrokeCap.Round
    )
    drawCircle(
        color = stationFill,
        radius = 8.dp.toPx(),
        center = Offset(tangentX, tangentY)
    )
    drawCircle(
        color = brassColor,
        radius = 6.8.dp.toPx(),
        center = Offset(tangentX, tangentY),
        style = Stroke(width = 1.9.dp.toPx())
    )
    drawCircle(
        color = if (isLast) Color(0xFFB83227) else accentColor,
        radius = 3.3.dp.toPx(),
        center = Offset(tangentX, tangentY)
    )
    drawCircle(
        color = brassColor,
        radius = 3.1.dp.toPx(),
        center = Offset(cardEdgeX, tangentY)
    )
}

/**
 * Clean static railway terminus ending the zigzag track on MemoriesScreen (no moving train).
 */
@Composable
fun MemoriesTerminusFooter(
    stationSubtitle: String,
    modifier: Modifier = Modifier
) {
    val onBgColor = MaterialTheme.colorScheme.onBackground
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(104.dp)
            .testTag("memories_terminus_footer"),
        contentAlignment = Alignment.BottomCenter
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp)
        ) {
            val centerX = size.width * 0.50f
            val stopY = 34.dp.toPx()
            // Ballast bed down to buffer stop
            drawLine(
                color = onBgColor.copy(alpha = 0.09f),
                start = Offset(centerX, 0f),
                end = Offset(centerX, stopY + 4.dp.toPx()),
                strokeWidth = 18.dp.toPx(),
                cap = StrokeCap.Round
            )
            var y = 6.dp.toPx()
            while (y <= stopY) {
                drawLine(
                    color = Color(0xFF6A4E3A),
                    start = Offset(centerX - 7.4.dp.toPx(), y),
                    end = Offset(centerX + 7.4.dp.toPx(), y),
                    strokeWidth = 2.8.dp.toPx(),
                    cap = StrokeCap.Round
                )
                y += 10.dp.toPx()
            }
            val railOffset = 4.2.dp.toPx()
            drawLine(Color(0xFF474340), Offset(centerX - railOffset, 0f), Offset(centerX - railOffset, stopY), strokeWidth = 2.1.dp.toPx())
            drawLine(Color(0xFF474340), Offset(centerX + railOffset, 0f), Offset(centerX + railOffset, stopY), strokeWidth = 2.1.dp.toPx())
            // Classic crimson railway buffer stop
            drawLine(
                color = Color(0xFFB83227),
                start = Offset(centerX - 13.dp.toPx(), stopY),
                end = Offset(centerX + 13.dp.toPx(), stopY),
                strokeWidth = 4.5.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawCircle(Color(0xFFB88635), radius = 2.5.dp.toPx(), center = Offset(centerX - 10.dp.toPx(), stopY))
            drawCircle(Color(0xFFB88635), radius = 2.5.dp.toPx(), center = Offset(centerX + 10.dp.toPx(), stopY))
        }

        Surface(
            shape = RoundedCornerShape(6.dp),
            color = Color(0xFFF2C144),
            shadowElevation = 2.dp,
            modifier = Modifier
                .padding(bottom = 14.dp)
                .border(1.8.dp, Color(0xFF1E1A16), RoundedCornerShape(6.dp))
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "MEMORIES JN.",
                    fontFamily = CourierPrimeFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1B1612),
                    letterSpacing = 1.1.sp
                )
                Text(
                    text = stationSubtitle,
                    fontFamily = CourierPrimeFamily,
                    fontSize = 8.5.sp,
                    color = Color(0xFF3E3125),
                    letterSpacing = 0.6.sp
                )
            }
        }
    }
}

private fun cubicBezier(p0: Offset, p1: Offset, p2: Offset, p3: Offset, t: Float): Offset {
    val u = 1f - t
    val tt = t * t
    val uu = u * u
    val uuu = uu * u
    val ttt = tt * t
    return Offset(
        x = uuu * p0.x + 3f * uu * t * p1.x + 3f * u * tt * p2.x + ttt * p3.x,
        y = uuu * p0.y + 3f * uu * t * p1.y + 3f * u * tt * p2.y + ttt * p3.y
    )
}
