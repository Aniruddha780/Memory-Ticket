package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Train
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.TicketDraft
import com.example.ui.theme.CourierPrimeFamily
import com.example.ui.theme.DmSansFamily
import com.example.ui.theme.PlayfairDisplayFamily
import com.example.ui.theme.toFontFamily

/** 9. COUPLE — Editorial side-by-side diptych keepsake card. */
@Composable
internal fun CoupleTicketLayout(
    draft: TicketDraft,
    enablePhotoPanZoom: Boolean,
    onPhotoTransform: ((Float, Float, Float) -> Unit)?
) {
    val t = draft.colorTheme
    val titleFont = draft.fontStyle.toFontFamily()

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = t.background,
        border = BorderStroke(1.dp, t.border),
        shadowElevation = 2.dp
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                TicketPhotoFrame(
                    photoPath = draft.primaryPhotoPath,
                    fallbackRes = draft.templateType.samplePhotoRes,
                    monochrome = draft.monochrome,
                    scale = draft.photoScale,
                    offsetX = draft.photoOffsetX,
                    offsetY = draft.photoOffsetY,
                    contentDescription = draft.title,
                    placeholderBg = t.surfaceAlt,
                    enablePanZoom = enablePhotoPanZoom,
                    onTransform = onPhotoTransform,
                    modifier = Modifier
                        .weight(0.52f)
                        .aspectRatio(0.84f)
                        .clip(RoundedCornerShape(8.dp))
                )
                Column(
                    modifier = Modifier
                        .weight(0.48f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = draft.extraDetail.uppercase(),
                            fontFamily = CourierPrimeFamily,
                            fontSize = 8.sp,
                            letterSpacing = 1.4.sp,
                            color = t.accent
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = draft.names,
                            fontFamily = PlayfairDisplayFamily,
                            fontStyle = FontStyle.Italic,
                            fontSize = 18.sp,
                            lineHeight = 22.sp,
                            color = t.ink
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = draft.title,
                            fontFamily = titleFont,
                            fontSize = 14.sp,
                            color = t.ink.copy(alpha = 0.85f)
                        )
                        Spacer(Modifier.height(8.dp))
                        if (draft.message.isNotBlank()) {
                            Text(
                                text = draft.message,
                                fontFamily = DmSansFamily,
                                fontSize = 11.sp,
                                lineHeight = 16.sp,
                                color = t.mutedInk,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Column {
                        Text(draft.location, fontFamily = DmSansFamily, fontSize = 10.sp, color = t.mutedInk)
                        Text(draft.dateText, fontFamily = CourierPrimeFamily, fontSize = 10.sp, color = t.ink)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            DashedLineHorizontal(color = t.border)
            Spacer(Modifier.height(10.dp))
            TicketStubFooter(draft = draft)
        }
    }
}

/** 10. FESTIVAL — Multi-band weekend pass ticket. */
@Composable
internal fun FestivalTicketLayout(
    draft: TicketDraft,
    enablePhotoPanZoom: Boolean,
    onPhotoTransform: ((Float, Float, Float) -> Unit)?
) {
    val t = draft.colorTheme
    val titleFont = draft.fontStyle.toFontFamily()

    Surface(
        shape = TicketNotchShape(cornerRadius = 14.dp, notchRadius = 11.dp, notchPositionFraction = 0.72f),
        color = t.background,
        border = BorderStroke(1.2.dp, t.ink.copy(alpha = 0.75f)),
        shadowElevation = 2.dp
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(t.accent.copy(alpha = 0.35f))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = draft.extraDetail.uppercase(),
                    fontFamily = CourierPrimeFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    letterSpacing = 1.6.sp,
                    color = t.ink
                )
                Text(
                    text = "EST. ${draft.dateText.takeLast(4)}",
                    fontFamily = CourierPrimeFamily,
                    fontSize = 10.sp,
                    color = t.ink
                )
            }
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = draft.textAlign.toHorizontalAlign()
            ) {
                Text(
                    text = draft.title.uppercase(),
                    fontFamily = titleFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 21.sp,
                    letterSpacing = 0.6.sp,
                    color = t.ink,
                    textAlign = draft.textAlign.toComposeAlign(),
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "${draft.location}  ·  ${draft.timeText}",
                    fontFamily = DmSansFamily,
                    fontSize = 11.sp,
                    color = t.mutedInk,
                    textAlign = draft.textAlign.toComposeAlign(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                TicketPhotoFrame(
                    photoPath = draft.primaryPhotoPath,
                    fallbackRes = draft.templateType.samplePhotoRes,
                    monochrome = draft.monochrome,
                    scale = draft.photoScale,
                    offsetX = draft.photoOffsetX,
                    offsetY = draft.photoOffsetY,
                    contentDescription = draft.title,
                    placeholderBg = t.surfaceAlt,
                    enablePanZoom = enablePhotoPanZoom,
                    onTransform = onPhotoTransform,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.6f)
                        .clip(RoundedCornerShape(8.dp))
                        .border(1.dp, t.border, RoundedCornerShape(8.dp))
                )
                if (draft.message.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = draft.message,
                        fontFamily = DmSansFamily,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = t.ink.copy(alpha = 0.85f),
                        textAlign = draft.textAlign.toComposeAlign(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    MetaCell("HOLDER", draft.names, t.mutedInk, t.ink, Modifier.weight(1f))
                    MetaCell("DATE", draft.dateText, t.mutedInk, t.ink, Modifier.weight(1f))
                }
            }
            DashedLineHorizontal(color = t.border, modifier = Modifier.padding(horizontal = 14.dp))
            Box(modifier = Modifier.padding(16.dp)) {
                TicketStubFooter(draft = draft)
            }
        }
    }
}

/** 11. FIRST MEETING — Archival index card with numbered chapter tab. */
@Composable
internal fun FirstMeetingTicketLayout(
    draft: TicketDraft,
    enablePhotoPanZoom: Boolean,
    onPhotoTransform: ((Float, Float, Float) -> Unit)?
) {
    val t = draft.colorTheme
    val titleFont = draft.fontStyle.toFontFamily()

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = t.background,
        border = BorderStroke(1.dp, t.border),
        shadowElevation = 2.dp
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .background(t.ink, RoundedCornerShape(4.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = draft.extraDetail.uppercase(),
                        fontFamily = CourierPrimeFamily,
                        fontSize = 9.sp,
                        letterSpacing = 1.4.sp,
                        color = t.background
                    )
                }
                Text(
                    text = draft.dateText,
                    fontFamily = CourierPrimeFamily,
                    fontSize = 10.sp,
                    color = t.mutedInk
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = draft.title,
                fontFamily = titleFont,
                fontSize = 25.sp,
                color = t.ink,
                textAlign = draft.textAlign.toComposeAlign(),
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = "${draft.names}  •  ${draft.location}",
                fontFamily = DmSansFamily,
                fontSize = 12.sp,
                color = t.accent,
                textAlign = draft.textAlign.toComposeAlign(),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            TicketPhotoFrame(
                photoPath = draft.primaryPhotoPath,
                fallbackRes = draft.templateType.samplePhotoRes,
                monochrome = draft.monochrome,
                scale = draft.photoScale,
                offsetX = draft.photoOffsetX,
                offsetY = draft.photoOffsetY,
                contentDescription = draft.title,
                placeholderBg = t.surfaceAlt,
                enablePanZoom = enablePhotoPanZoom,
                onTransform = onPhotoTransform,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.38f)
                    .border(1.dp, t.border)
            )
            if (draft.message.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(0.8.dp, t.border, RoundedCornerShape(6.dp))
                        .padding(12.dp)
                ) {
                    Text(
                        text = "“${draft.message}”",
                        fontFamily = PlayfairDisplayFamily,
                        fontStyle = FontStyle.Italic,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = t.ink,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(draft.timeText, fontFamily = CourierPrimeFamily, fontSize = 9.sp, color = t.mutedInk)
                Text(draft.extraDetail, fontFamily = CourierPrimeFamily, fontSize = 9.sp, color = t.mutedInk)
            }
            if (draft.showBarcode || draft.showQrCode) {
                Spacer(Modifier.height(8.dp))
                DashedLineHorizontal(color = t.border.copy(alpha = 0.7f))
                Spacer(Modifier.height(8.dp))
                TicketStubFooter(draft = draft)
            }
        }
    }
}

/** 12. POLAROID — Instant photograph frame with wide handwritten chin & subtle stub. */
@Composable
internal fun PolaroidTicketLayout(
    draft: TicketDraft,
    enablePhotoPanZoom: Boolean,
    onPhotoTransform: ((Float, Float, Float) -> Unit)?
) {
    val t = draft.colorTheme
    val titleFont = draft.fontStyle.toFontFamily()

    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Surface(
            modifier = Modifier
                .padding(top = 8.dp)
                .fillMaxWidth(0.92f),
            shape = RoundedCornerShape(6.dp),
            color = if (t.background == Color(0xFF3E3028)) t.background else Color(0xFFFFFDFA),
            border = BorderStroke(1.dp, t.border.copy(alpha = 0.85f)),
            shadowElevation = 3.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 18.dp),
                horizontalAlignment = draft.textAlign.toHorizontalAlign()
            ) {
                TicketPhotoFrame(
                    photoPath = draft.primaryPhotoPath,
                    fallbackRes = draft.templateType.samplePhotoRes,
                    monochrome = draft.monochrome,
                    scale = draft.photoScale,
                    offsetX = draft.photoOffsetX,
                    offsetY = draft.photoOffsetY,
                    contentDescription = draft.title,
                    placeholderBg = t.surfaceAlt,
                    enablePanZoom = enablePhotoPanZoom,
                    onTransform = onPhotoTransform,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.06f)
                        .border(0.6.dp, t.border.copy(alpha = 0.5f))
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = draft.title,
                    fontFamily = titleFont,
                    fontSize = 27.sp,
                    color = t.ink,
                    textAlign = draft.textAlign.toComposeAlign(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (draft.message.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = draft.message,
                        fontFamily = DmSansFamily,
                        fontSize = 11.sp,
                        color = t.mutedInk,
                        textAlign = draft.textAlign.toComposeAlign(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(Modifier.height(14.dp))
                DashedLineHorizontal(color = t.border.copy(alpha = 0.7f))
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(draft.extraDetail.uppercase(), fontFamily = CourierPrimeFamily, fontSize = 9.sp, color = t.mutedInk)
                    Text(draft.dateText, fontFamily = CourierPrimeFamily, fontSize = 9.sp, color = t.accent)
                }
                if (draft.showBarcode || draft.showQrCode) {
                    Spacer(Modifier.height(8.dp))
                    TicketStubFooter(draft = draft)
                }
            }
        }
        // Subtle masking tape at top
        Box(
            modifier = Modifier
                .width(74.dp)
                .height(18.dp)
                .rotate(1.8f)
                .background(t.accent.copy(alpha = 0.42f), RoundedCornerShape(2.dp))
        )
    }
}

/** 13. RETRO TRAIN — Vintage railway ticket with double stamp box & side notches. */
@Composable
internal fun RetroTrainTicketLayout(
    draft: TicketDraft,
    enablePhotoPanZoom: Boolean,
    onPhotoTransform: ((Float, Float, Float) -> Unit)?
) {
    val t = draft.colorTheme
    val titleFont = draft.fontStyle.toFontFamily()

    Surface(
        shape = TicketNotchShape(cornerRadius = 8.dp, notchRadius = 11.dp, notchPositionFraction = 0.76f),
        color = t.background,
        border = BorderStroke(1.5.dp, t.ink.copy(alpha = 0.75f)),
        shadowElevation = 2.dp
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Train,
                        contentDescription = null,
                        tint = t.ink,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "RAILWAY TICKET",
                        fontFamily = CourierPrimeFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        letterSpacing = 1.6.sp,
                        color = t.ink
                    )
                }
                Text(
                    text = draft.extraDetail.uppercase(),
                    fontFamily = CourierPrimeFamily,
                    fontSize = 9.sp,
                    color = t.accent
                )
            }
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(t.surfaceAlt, RoundedCornerShape(4.dp))
                    .border(1.dp, t.border, RoundedCornerShape(4.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = draft.location.uppercase(),
                        fontFamily = CourierPrimeFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = t.ink
                    )
                    Text(
                        text = draft.timeText,
                        fontFamily = CourierPrimeFamily,
                        fontSize = 11.sp,
                        color = t.mutedInk
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            TicketPhotoFrame(
                photoPath = draft.primaryPhotoPath,
                fallbackRes = draft.templateType.samplePhotoRes,
                monochrome = draft.monochrome,
                scale = draft.photoScale,
                offsetX = draft.photoOffsetX,
                offsetY = draft.photoOffsetY,
                contentDescription = draft.title,
                placeholderBg = t.surfaceAlt,
                enablePanZoom = enablePhotoPanZoom,
                onTransform = onPhotoTransform,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.7f)
                    .border(1.dp, t.border)
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = draft.title,
                fontFamily = titleFont,
                fontSize = 19.sp,
                color = t.ink
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("PASSENGER: ${draft.names}", fontFamily = CourierPrimeFamily, fontSize = 9.sp, color = t.mutedInk)
                Text(draft.dateText.uppercase(), fontFamily = CourierPrimeFamily, fontSize = 9.sp, color = t.ink)
            }
            Spacer(Modifier.height(10.dp))
            DashedLineHorizontal(color = t.border)
            Spacer(Modifier.height(10.dp))
            TicketStubFooter(draft = draft)
        }
    }
}

/** 14. EVERYDAY MOMENTS — Ultra-minimal Japanese stationery layout. */
@Composable
internal fun EverydayTicketLayout(
    draft: TicketDraft,
    enablePhotoPanZoom: Boolean,
    onPhotoTransform: ((Float, Float, Float) -> Unit)?
) {
    val t = draft.colorTheme
    val titleFont = draft.fontStyle.toFontFamily()

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = t.background,
        border = BorderStroke(1.dp, t.border),
        shadowElevation = 1.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = draft.textAlign.toHorizontalAlign()
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(draft.extraDetail.uppercase(), fontFamily = CourierPrimeFamily, fontSize = 9.sp, color = t.mutedInk)
                Text(draft.dateText, fontFamily = CourierPrimeFamily, fontSize = 9.sp, color = t.mutedInk)
            }
            Spacer(Modifier.height(12.dp))
            TicketPhotoFrame(
                photoPath = draft.primaryPhotoPath,
                fallbackRes = draft.templateType.samplePhotoRes,
                monochrome = draft.monochrome,
                scale = draft.photoScale,
                offsetX = draft.photoOffsetX,
                offsetY = draft.photoOffsetY,
                contentDescription = draft.title,
                placeholderBg = t.surfaceAlt,
                enablePanZoom = enablePhotoPanZoom,
                onTransform = onPhotoTransform,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.22f)
                    .clip(RoundedCornerShape(10.dp))
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = draft.title,
                fontFamily = titleFont,
                fontWeight = FontWeight.Medium,
                fontSize = 20.sp,
                color = t.ink,
                textAlign = draft.textAlign.toComposeAlign(),
                modifier = Modifier.fillMaxWidth()
            )
            if (draft.message.isNotBlank()) {
                Spacer(Modifier.height(5.dp))
                Text(
                    text = draft.message,
                    fontFamily = DmSansFamily,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = t.mutedInk,
                    textAlign = draft.textAlign.toComposeAlign(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${draft.location} · ${draft.timeText}", fontFamily = DmSansFamily, fontSize = 10.sp, color = t.accent)
                Text(draft.names, fontFamily = DmSansFamily, fontSize = 10.sp, color = t.mutedInk)
            }
            if (draft.showBarcode || draft.showQrCode) {
                Spacer(Modifier.height(10.dp))
                DashedLineHorizontal(color = t.border.copy(alpha = 0.7f))
                Spacer(Modifier.height(8.dp))
                TicketStubFooter(draft = draft)
            }
        }
    }
}

/** 15. CUSTOM BLANK — Open versatile keepsake canvas responding to every control. */
@Composable
internal fun CustomBlankTicketLayout(
    draft: TicketDraft,
    enablePhotoPanZoom: Boolean,
    onPhotoTransform: ((Float, Float, Float) -> Unit)?
) {
    val t = draft.colorTheme
    val titleFont = draft.fontStyle.toFontFamily()

    Surface(
        shape = TicketNotchShape(cornerRadius = 16.dp, notchRadius = 10.dp, notchPositionFraction = 0.78f),
        color = t.background,
        border = BorderStroke(1.2.dp, t.border),
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            horizontalAlignment = draft.textAlign.toHorizontalAlign()
        ) {
            if (draft.extraDetail.isNotBlank()) {
                Text(
                    text = draft.extraDetail.uppercase(),
                    fontFamily = CourierPrimeFamily,
                    fontSize = 9.sp,
                    letterSpacing = 1.6.sp,
                    color = t.accent
                )
                Spacer(Modifier.height(8.dp))
            }
            TicketPhotoFrame(
                photoPath = draft.primaryPhotoPath,
                fallbackRes = draft.templateType.samplePhotoRes,
                monochrome = draft.monochrome,
                scale = draft.photoScale,
                offsetX = draft.photoOffsetX,
                offsetY = draft.photoOffsetY,
                contentDescription = draft.title,
                placeholderBg = t.surfaceAlt,
                enablePanZoom = enablePhotoPanZoom,
                onTransform = onPhotoTransform,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.36f)
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, t.border.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = draft.title,
                fontFamily = titleFont,
                fontSize = 23.sp,
                color = t.ink,
                textAlign = draft.textAlign.toComposeAlign(),
                modifier = Modifier.fillMaxWidth()
            )
            if (draft.names.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = draft.names,
                    fontFamily = DmSansFamily,
                    fontSize = 12.sp,
                    color = t.accent,
                    textAlign = draft.textAlign.toComposeAlign(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (draft.message.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = draft.message,
                    fontFamily = DmSansFamily,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = t.mutedInk,
                    textAlign = draft.textAlign.toComposeAlign(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(Modifier.height(12.dp))
            DashedLineHorizontal(color = t.border)
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(draft.location, fontFamily = DmSansFamily, fontSize = 10.sp, color = t.mutedInk)
                Text("${draft.dateText} · ${draft.timeText}", fontFamily = CourierPrimeFamily, fontSize = 10.sp, color = t.ink)
            }
            if (draft.showBarcode || draft.showQrCode) {
                Spacer(Modifier.height(8.dp))
                TicketStubFooter(draft = draft)
            }
        }
    }
}
