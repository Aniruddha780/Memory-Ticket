package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.audio.formatVoiceDuration
import com.example.model.TicketDraft

/**
 * Vintage postal/keepsake reverse face shown when the user flips a ticket in 3D.
 */
@Composable
fun TicketBackArtwork(
    draft: TicketDraft,
    modifier: Modifier = Modifier
) {
    val theme = draft.colorTheme
    val noteBody = draft.backSideNote.trim()

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = theme.background,
        border = BorderStroke(1.5.dp, theme.border),
        shadowElevation = 4.dp
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 22.dp)
            ) {
                // Header row with cancellation postmark
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "KEEPSAKE NOTES · BACK",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.6.sp,
                            color = theme.mutedInk
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = draft.title.ifBlank { draft.templateType.displayName },
                            style = MaterialTheme.typography.titleMedium,
                            color = theme.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (draft.names.isNotBlank()) {
                            Text(
                                text = draft.names,
                                style = MaterialTheme.typography.bodySmall,
                                color = theme.mutedInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(Modifier.width(12.dp))

                    // Circular postal cancellation mark with verified date & location
                    Box(
                        modifier = Modifier
                            .size(66.dp)
                            .border(1.5.dp, theme.accent.copy(alpha = 0.8f), CircleShape)
                            .padding(3.dp)
                            .border(0.8.dp, theme.accent.copy(alpha = 0.55f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        ) {
                            Text(
                                text = draft.location.ifBlank { "VERIFIED" }.uppercase().take(10),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 5.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = theme.accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = draft.dateText.uppercase().take(12),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 6.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = theme.ink,
                                maxLines = 1,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = draft.timeText.uppercase().take(8),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 5.5.sp,
                                color = theme.mutedInk,
                                maxLines = 1,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                DashedLineHorizontal(color = theme.border.copy(alpha = 0.8f))
                Spacer(Modifier.height(14.dp))

                // Ruled journal writing area
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(168.dp)
                ) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        val lineCount = 6
                        val step = size.height / (lineCount + 0.5f)
                        for (i in 1..lineCount) {
                            val y = i * step
                            drawLine(
                                color = theme.border.copy(alpha = 0.52f),
                                start = Offset(0f, y),
                                end = Offset(size.width, y),
                                strokeWidth = 1.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                    }

                    if (noteBody.isNotBlank()) {
                        Text(
                            text = noteBody,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                lineHeight = 26.sp,
                                fontFamily = FontFamily.Serif
                            ),
                            color = theme.ink,
                            maxLines = 6,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(top = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.EditNote,
                                contentDescription = null,
                                tint = theme.mutedInk.copy(alpha = 0.7f),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Write a private journal note, inside joke, or memory details for the back of this ticket.",
                                style = MaterialTheme.typography.bodySmall,
                                color = theme.mutedInk.copy(alpha = 0.78f)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Voice memory indicator + serial footer
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (draft.voiceNoteDurationMs > 0L || draft.hasVoiceNote) {
                        Row(
                            modifier = Modifier
                                .background(theme.surfaceAlt, RoundedCornerShape(50))
                                .border(0.8.dp, theme.border, RoundedCornerShape(50))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.GraphicEq,
                                contentDescription = "Voice memory attached",
                                tint = theme.accent,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = if (draft.voiceNoteDurationMs > 0L) {
                                    "Voice · ${formatVoiceDuration(draft.voiceNoteDurationMs)}"
                                } else {
                                    "Voice Memory"
                                },
                                fontFamily = FontFamily.Monospace,
                                fontSize = 9.sp,
                                color = theme.ink
                            )
                        }
                    } else {
                        Text(
                            text = draft.extraDetail.ifBlank { "ARCHIVE COPY" },
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp,
                            color = theme.mutedInk
                        )
                    }

                    Text(
                        text = draft.serialNumber,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        color = theme.mutedInk
                    )
                }
            }

            // Centered vintage watermark stamp on the reverse side
            TicketStampOverlay(
                stamps = draft.backStamps,
                dateText = draft.dateText,
                locationText = draft.location,
                serialNumber = draft.serialNumber,
                isBackSide = true,
                modifier = Modifier.matchParentSize()
            )
        }
    }
}
