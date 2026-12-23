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
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.random.Random

/**
 * Shape character applied to each half of a station's railway segment so the track
 * feels organic and varied rather than repeating identical S-curves.
 */
enum class RailCurveStyle {
    SMOOTH_SWEEP,
    SHARP_SWITCH,
    ANGLED_GRADE,
    WIDE_MEANDER
}

/**
 * Precomputed C1-continuous geometry for one station row along the randomized railway line.
 * Neighboring rows strictly share (exitXFraction, exitSlopeNorm) == (entryXFraction, entrySlopeNorm)
 * so the track never breaks or kinks regardless of row height differences.
 */
data class RailSegmentSpec(
    val railIsLeft: Boolean,
    val entryXFraction: Float,
    val exitXFraction: Float,
    val entrySlopeNorm: Float,
    val exitSlopeNorm: Float,
    val tangentXFraction: Float,
    val tangentYFraction: Float,
    val topStyle: RailCurveStyle,
    val bottomStyle: RailCurveStyle,
    val topTensionA: Float,
    val topTensionB: Float,
    val bottomTensionA: Float,
    val bottomTensionB: Float,
    val topMeanderPull: Float,
    val bottomMeanderPull: Float,
    val topMeanderY: Float,
    val bottomMeanderY: Float
) {
    val cardOnLeft: Boolean get() = !railIsLeft
}

/**
 * Builds a seeded, organic railway layout for [totalCount] station rows.
 * - Sides are randomized (max 2 consecutive on the same side) instead of strictly alternating.
 * - Entry/exit X coordinates wander across the open corridor between adjacent cards.
 * - Curves mix smooth sweeps, tighter railway switches, straighter angled grades, and wide meanders.
 * - Rivet attachment height varies along each card edge (30%–70%).
 * - Final row always aligns cleanly into MemoriesTerminusFooter at (0.50w, 0 slope).
 */
fun buildRandomRailwayPlan(totalCount: Int, seed: Int): List<RailSegmentSpec> {
    if (totalCount <= 0) return emptyList()
    val rng = Random(seed)

    // 1. Randomize which side the rail occupies (avoid long monotonous streaks on one side)
    val railIsLeft = BooleanArray(totalCount)
    var streak = 0
    for (i in 0 until totalCount) {
        if (i == 0) {
            railIsLeft[i] = rng.nextBoolean()
            streak = 1
        } else {
            val prev = railIsLeft[i - 1]
            val flip = if (streak >= 2) true else rng.nextFloat() < 0.62f
            railIsLeft[i] = if (flip) !prev else prev
            streak = if (railIsLeft[i] == prev) streak + 1 else 1
        }
    }

    // 2. Randomize tangent X & Y attachment point per row while keeping cards comfortably wide
    val tangentX = FloatArray(totalCount)
    val tangentY = FloatArray(totalCount)
    for (i in 0 until totalCount) {
        val offsetFromEdge = rng.nextFloat() * 0.07f // 0.00..0.07
        tangentX[i] = if (railIsLeft[i]) {
            0.54f + offsetFromEdge // 0.54..0.61 (card on right gets 0.39..0.46)
        } else {
            0.46f - offsetFromEdge // 0.39..0.46 (card on left gets 0.39..0.46)
        }
        tangentY[i] = 0.31f + rng.nextFloat() * 0.38f // 0.31..0.69
    }

    // 3. Randomize shared boundary X & slope between consecutive rows
    val boundaryX = FloatArray(totalCount + 1)
    val boundarySlope = FloatArray(totalCount + 1)

    // Start at top origin buffer stop on the open rail side of station 0
    boundaryX[0] = if (railIsLeft[0]) {
        0.22f + rng.nextFloat() * (tangentX[0] - 0.24f).coerceAtLeast(0.08f)
    } else {
        (tangentX[0] + 0.04f) + rng.nextFloat() * (0.78f - (tangentX[0] + 0.04f)).coerceAtLeast(0.08f)
    }
    boundarySlope[0] = 0f

    // End seamlessly centered at MemoriesTerminusFooter
    boundaryX[totalCount] = 0.50f
    boundarySlope[totalCount] = 0f

    for (k in 1 until totalCount) {
        val prevRailLeft = railIsLeft[k - 1]
        val nextRailLeft = railIsLeft[k]
        if (prevRailLeft == nextRailLeft) {
            // Same side: wide open corridor lets the rail swing far outward or hug the station line
            boundaryX[k] = if (prevRailLeft) {
                val maxSafe = (minOf(tangentX[k - 1], tangentX[k]) - 0.07f).coerceAtLeast(0.18f)
                0.15f + rng.nextFloat() * (maxSafe - 0.15f).coerceAtLeast(0.05f)
            } else {
                val minSafe = (maxOf(tangentX[k - 1], tangentX[k]) + 0.07f).coerceAtMost(0.82f)
                minSafe + rng.nextFloat() * (0.85f - minSafe).coerceAtLeast(0.05f)
            }
            boundarySlope[k] = (rng.nextFloat() * 2f - 1f) * 0.20f
        } else {
            // Opposite sides: track crosses smoothly through the gap between cards
            val leftCardEdge = if (!prevRailLeft) tangentX[k - 1] else tangentX[k]
            val rightCardEdge = if (prevRailLeft) tangentX[k - 1] else tangentX[k]
            val lo = leftCardEdge + 0.015f
            val hi = rightCardEdge - 0.015f
            boundaryX[k] = if (hi > lo) {
                lo + rng.nextFloat() * (hi - lo)
            } else {
                (leftCardEdge + rightCardEdge) * 0.5f
            }
            // Match flow direction so C1 handles point cleanly away from both neighboring cards
            val dir = if (prevRailLeft) 1f else -1f
            boundarySlope[k] = dir * (0.06f + rng.nextFloat() * 0.26f)
        }
    }

    fun pickStyle(allowMeander: Boolean): RailCurveStyle {
        val roll = rng.nextFloat()
        return when {
            roll < 0.30f -> RailCurveStyle.SMOOTH_SWEEP
            roll < 0.54f -> RailCurveStyle.SHARP_SWITCH
            roll < 0.78f -> RailCurveStyle.ANGLED_GRADE
            allowMeander -> RailCurveStyle.WIDE_MEANDER
            else -> RailCurveStyle.SMOOTH_SWEEP
        }
    }

    fun tensionsFor(style: RailCurveStyle): Pair<Float, Float> {
        return when (style) {
            RailCurveStyle.SMOOTH_SWEEP -> (0.30f + rng.nextFloat() * 0.28f) to (0.30f + rng.nextFloat() * 0.28f)
            RailCurveStyle.SHARP_SWITCH -> {
                if (rng.nextBoolean()) {
                    (0.68f + rng.nextFloat() * 0.20f) to (0.16f + rng.nextFloat() * 0.20f)
                } else {
                    (0.16f + rng.nextFloat() * 0.20f) to (0.68f + rng.nextFloat() * 0.20f)
                }
            }
            RailCurveStyle.ANGLED_GRADE -> (0.11f + rng.nextFloat() * 0.13f) to (0.11f + rng.nextFloat() * 0.13f)
            RailCurveStyle.WIDE_MEANDER -> (0.28f + rng.nextFloat() * 0.20f) to (0.28f + rng.nextFloat() * 0.20f)
        }
    }

    return List(totalCount) { i ->
        val topStyle = pickStyle(allowMeander = true)
        val bottomStyle = pickStyle(allowMeander = true)
        val (topA, topB) = tensionsFor(topStyle)
        val (botA, botB) = tensionsFor(bottomStyle)
        RailSegmentSpec(
            railIsLeft = railIsLeft[i],
            entryXFraction = boundaryX[i],
            exitXFraction = boundaryX[i + 1],
            entrySlopeNorm = boundarySlope[i],
            exitSlopeNorm = boundarySlope[i + 1],
            tangentXFraction = tangentX[i],
            tangentYFraction = tangentY[i],
            topStyle = topStyle,
            bottomStyle = bottomStyle,
            topTensionA = topA,
            topTensionB = topB,
            bottomTensionA = botA,
            bottomTensionB = botB,
            topMeanderPull = 0.08f + rng.nextFloat() * 0.16f,
            bottomMeanderPull = 0.08f + rng.nextFloat() * 0.16f,
            topMeanderY = 0.36f + rng.nextFloat() * 0.26f,
            bottomMeanderY = 0.36f + rng.nextFloat() * 0.26f
        )
    }
}

private fun defaultRailSegmentSpec(index: Int, totalCount: Int): RailSegmentSpec {
    return buildRandomRailwayPlan(totalCount.coerceAtLeast(index + 1), seed = 104729)[index]
}

/**
 * Single station item along a continuous C1-smooth randomized railway track.
 * Consecutive rows share exact boundary position and slope so the track connects
 * seamlessly into one unbroken route ending at the static terminus footer.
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
    modifier: Modifier = Modifier,
    segmentSpec: RailSegmentSpec? = null
) {
    val spec = segmentSpec ?: remember(index, totalCount) { defaultRailSegmentSpec(index, totalCount) }
    val ticketOnLeft = spec.cardOnLeft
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
        val cardFraction = if (ticketOnLeft) spec.tangentXFraction else (1f - spec.tangentXFraction)
        val cardWidth = (maxWidth * cardFraction - sideMargin - railClearance).coerceAtLeast(108.dp)

        // Continuous randomized rail track; rivet attaches tangentially to the opposite side card edge
        Canvas(
            modifier = Modifier.matchParentSize()
        ) {
            drawZigzagRailSegment(
                spec = spec,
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
    modifier: Modifier = Modifier,
    segmentSpec: RailSegmentSpec? = null
) {
    val spec = segmentSpec ?: remember(index, totalCount) { defaultRailSegmentSpec(index, totalCount) }
    val albumOnLeft = spec.cardOnLeft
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
        val cardFraction = if (albumOnLeft) spec.tangentXFraction else (1f - spec.tangentXFraction)
        val cardWidth = (maxWidth * cardFraction - sideMargin - railClearance).coerceAtLeast(108.dp)

        Canvas(modifier = Modifier.matchParentSize()) {
            drawZigzagRailSegment(
                spec = spec,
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
 * Computes C1-continuous centerline points for a randomized half-segment.
 * Handles preserve exact slope dx/dy = startSlope at p0 and dx/dy = endSlope at p3,
 * clamping handle length gracefully so control points never stray toward cards.
 */
private fun appendHalfSegmentPoints(
    out: MutableList<Offset>,
    p0: Offset,
    p3: Offset,
    startSlopePx: Float,
    endSlopePx: Float,
    style: RailCurveStyle,
    tensionA: Float,
    tensionB: Float,
    railIsLeft: Boolean,
    tangentX: Float,
    width: Float,
    meanderPull: Float,
    meanderYFrac: Float,
    stepsPerSpan: Int
) {
    val spanY = (p3.y - p0.y).coerceAtLeast(1f)
    val minOpenX = if (railIsLeft) width * 0.06f else tangentX + width * 0.005f
    val maxOpenX = if (railIsLeft) tangentX - width * 0.005f else width * 0.94f

    fun safeOffsetDy(originX: Float, slopePx: Float, rawDy: Float, isForward: Boolean): Float {
        if (abs(slopePx) < 0.0001f) return rawDy
        val signedSlope = if (isForward) slopePx else -slopePx
        val projectedX = originX + signedSlope * rawDy
        if (projectedX in minOpenX..maxOpenX) return rawDy
        val limitX = if (projectedX < minOpenX) minOpenX else maxOpenX
        val allowed = abs(limitX - originX) / abs(slopePx)
        return rawDy.coerceAtMost(allowed).coerceAtLeast(spanY * 0.06f)
    }

    if (style == RailCurveStyle.WIDE_MEANDER && spanY > 24f) {
        val openDir = if (railIsLeft) -1f else 1f
        val anchorX = if (railIsLeft) minOf(p0.x, p3.x) else maxOf(p0.x, p3.x)
        val midX = (anchorX + openDir * meanderPull * width).coerceIn(width * 0.08f, width * 0.92f)
        val midY = p0.y + spanY * meanderYFrac.coerceIn(0.32f, 0.68f)
        val mid = Offset(midX, midY)
        val s1SpanY = (mid.y - p0.y).coerceAtLeast(1f)
        val s2SpanY = (p3.y - mid.y).coerceAtLeast(1f)
        val dy1 = safeOffsetDy(p0.x, startSlopePx, s1SpanY * tensionA, isForward = true)
        val c1A = Offset(p0.x + startSlopePx * dy1, p0.y + dy1)
        val c1B = Offset(mid.x, mid.y - s1SpanY * tensionB)
        val halfSteps = (stepsPerSpan / 2).coerceAtLeast(10)
        for (i in 1..halfSteps) {
            out.add(cubicBezier(p0, c1A, c1B, mid, i.toFloat() / halfSteps))
        }
        val c2A = Offset(mid.x, mid.y + s2SpanY * tensionA)
        val dy2 = safeOffsetDy(p3.x, endSlopePx, s2SpanY * tensionB, isForward = false)
        val c2B = Offset(p3.x - endSlopePx * dy2, p3.y - dy2)
        for (i in 1..halfSteps) {
            out.add(cubicBezier(mid, c2A, c2B, p3, i.toFloat() / halfSteps))
        }
        return
    }

    val dyA = safeOffsetDy(p0.x, startSlopePx, spanY * tensionA, isForward = true)
    val dyB = safeOffsetDy(p3.x, endSlopePx, spanY * tensionB, isForward = false)
    val c1 = Offset(p0.x + startSlopePx * dyA, p0.y + dyA)
    val c2 = Offset(p3.x - endSlopePx * dyB, p3.y - dyB)
    for (i in 1..stepsPerSpan) {
        out.add(cubicBezier(p0, c1, c2, p3, i.toFloat() / stepsPerSpan))
    }
}

/**
 * Shared exact centerline coordinates for one station row along the randomized C1-smooth track.
 */
internal fun buildZigzagSegmentPoints(
    width: Float,
    height: Float,
    spec: RailSegmentSpec,
    isFirst: Boolean,
    density: Float,
    yOffset: Float = 0f,
    stepsPerHalf: Int = 26
): List<Offset> {
    val entryX = width * spec.entryXFraction
    val exitX = width * spec.exitXFraction
    val tangentX = width * spec.tangentXFraction
    val tangentY = height * spec.tangentYFraction
    val topStartY = if (isFirst) (12f * density).coerceAtMost(height * 0.1f) else 0f

    // Normalize slope in px/px against a constant reference row height so adjacent rows
    // match angles exactly even when an Album row meets a taller/shorter Ticket row.
    val refRowHeight = (200f * density).coerceAtLeast(1f)
    val entrySlopePx = spec.entrySlopeNorm * (width / refRowHeight)
    val exitSlopePx = spec.exitSlopeNorm * (width / refRowHeight)

    val points = ArrayList<Offset>(stepsPerHalf * 2 + 4)
    val start = Offset(entryX, topStartY + yOffset)
    val station = Offset(tangentX, tangentY + yOffset)
    val end = Offset(exitX, height + yOffset)
    points.add(start)

    appendHalfSegmentPoints(
        out = points,
        p0 = start,
        p3 = station,
        startSlopePx = entrySlopePx,
        endSlopePx = 0f,
        style = spec.topStyle,
        tensionA = spec.topTensionA,
        tensionB = spec.topTensionB,
        railIsLeft = spec.railIsLeft,
        tangentX = tangentX,
        width = width,
        meanderPull = spec.topMeanderPull,
        meanderYFrac = spec.topMeanderY,
        stepsPerSpan = stepsPerHalf
    )

    appendHalfSegmentPoints(
        out = points,
        p0 = station,
        p3 = end,
        startSlopePx = 0f,
        endSlopePx = exitSlopePx,
        style = spec.bottomStyle,
        tensionA = spec.bottomTensionA,
        tensionB = spec.bottomTensionB,
        railIsLeft = spec.railIsLeft,
        tangentX = tangentX,
        width = width,
        meanderPull = spec.bottomMeanderPull,
        meanderYFrac = spec.bottomMeanderY,
        stepsPerSpan = stepsPerHalf
    )

    return points
}

private fun DrawScope.drawZigzagRailSegment(
    spec: RailSegmentSpec,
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

    val entryX = w * spec.entryXFraction
    val tangentX = w * spec.tangentXFraction
    val tangentY = h * spec.tangentYFraction
    val topStartY = if (isFirst) 12.dp.toPx().coerceAtMost(h * 0.1f) else 0f

    val points = buildZigzagSegmentPoints(
        width = w,
        height = h,
        spec = spec,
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
            start = Offset(entryX - barHalf, topStartY),
            end = Offset(entryX + barHalf, topStartY),
            strokeWidth = 4.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawCircle(
            color = brassColor,
            radius = 2.5.dp.toPx(),
            center = Offset(entryX - barHalf + 2.dp.toPx(), topStartY)
        )
        drawCircle(
            color = brassColor,
            radius = 2.5.dp.toPx(),
            center = Offset(entryX + barHalf - 2.dp.toPx(), topStartY)
        )
    }

    // 5. Direct tangent attachment rivet (connects to card edge on the opposite side of the rail)
    val cardEdgeX = if (spec.cardOnLeft) tangentX - 8.dp.toPx() else tangentX + 8.dp.toPx()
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
