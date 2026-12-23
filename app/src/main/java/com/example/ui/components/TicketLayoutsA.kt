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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.LocalActivity
import androidx.compose.material.icons.outlined.MusicNote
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
import com.example.model.TicketAlign
import com.example.model.TicketDraft
import com.example.ui.theme.CourierPrimeFamily
import com.example.ui.theme.DmSansFamily
import com.example.ui.theme.PlayfairDisplayFamily
import com.example.ui.theme.toFontFamily

internal fun TicketAlign.toComposeAlign(): TextAlign = when (this) {
    TicketAlign.START -> TextAlign.Start
    TicketAlign.CENTER -> TextAlign.Center
    TicketAlign.END -> TextAlign.End
}

internal fun TicketAlign.toHorizontalAlign(): Alignment.Horizontal = when (this) {
    TicketAlign.START -> Alignment.Start
    TicketAlign.CENTER -> Alignment.CenterHorizontally
    TicketAlign.END -> Alignment.End
}

@Composable
internal fun TicketStubFooter(
    draft: TicketDraft,
    modifier: Modifier = Modifier
) {
    val t = draft.colorTheme
    val codesUnlocked = LocalTicketCodesUnlocked.current
    val onUnlock = LocalRequestUnlockTicketCodes.current
    val displayedCode = if (codesUnlocked) draft.uniqueCode else "•••• •••• ••••"
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (!codesUnlocked && onUnlock != null && (draft.showBarcode || draft.showQrCode)) {
                    Modifier.clickable(onClick = onUnlock)
                } else {
                    Modifier
                }
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            if (draft.showBarcode) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.96f)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color(0xFFFFFFFF))
                        .padding(horizontal = 4.dp, vertical = 3.dp)
                ) {
                    TicketBarcode(
                        serialNumber = draft.uniqueCode,
                        color = Color(0xFF1A1614),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = displayedCode,
                    fontFamily = CourierPrimeFamily,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp,
                    color = t.ink.copy(alpha = 0.88f),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier.fillMaxWidth(0.96f)
                )
            } else {
                Text(
                    text = "ID $displayedCode",
                    fontFamily = CourierPrimeFamily,
                    fontSize = 8.5.sp,
                    letterSpacing = 1.1.sp,
                    color = t.mutedInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (draft.showQrCode) {
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFFFFFFFF))
                    .border(1.dp, t.border, RoundedCornerShape(4.dp))
                    .padding(4.dp)
            ) {
                TicketQrStamp(
                    serialNumber = draft.uniqueCode,
                    color = Color(0xFF1A1614),
                    modifier = Modifier.size(40.dp)
                )
            }
        }
    }
}

/** 1. CINEMA — Scalloped marquee ticket with double border & admit-one header. */
@Composable
internal fun CinemaTicketLayout(
    draft: TicketDraft,
    enablePhotoPanZoom: Boolean,
    onPhotoTransform: ((Float, Float, Float) -> Unit)?
) {
    val t = draft.colorTheme
    val titleFont = draft.fontStyle.toFontFamily()

    Surface(
        shape = ScallopedTicketShape(scallopRadius = 5.dp, horizontalEdges = true),
        color = t.background,
        shadowElevation = 2.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
                .border(1.5.dp, t.ink.copy(alpha = 0.7f))
                .padding(4.dp)
                .border(0.8.dp, t.border)
                .padding(14.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = draft.textAlign.toHorizontalAlign()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "★ ADMIT ONE ★",
                        fontFamily = CourierPrimeFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.6.sp,
                        color = t.accent
                    )
                    Text(
                        text = draft.extraDetail.uppercase(),
                        fontFamily = CourierPrimeFamily,
                        fontSize = 10.sp,
                        color = t.ink,
                        maxLines = 1
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = draft.title,
                    fontFamily = titleFont,
                    fontSize = 24.sp,
                    lineHeight = 28.sp,
                    color = t.ink,
                    textAlign = draft.textAlign.toComposeAlign(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${draft.names}  •  ${draft.location}",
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
                        .border(1.dp, t.border)
                )
                if (draft.message.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "“${draft.message}”",
                        fontFamily = PlayfairDisplayFamily,
                        fontStyle = FontStyle.Italic,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = t.ink.copy(alpha = 0.85f),
                        textAlign = draft.textAlign.toComposeAlign(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(Modifier.height(12.dp))
                DashedLineHorizontal(color = t.border)
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = draft.dateText.uppercase(),
                        fontFamily = CourierPrimeFamily,
                        fontSize = 10.sp,
                        color = t.ink
                    )
                    Text(
                        text = draft.timeText.uppercase(),
                        fontFamily = CourierPrimeFamily,
                        fontSize = 10.sp,
                        color = t.ink
                    )
                }
                Spacer(Modifier.height(8.dp))
                TicketStubFooter(draft = draft)
            }
        }
    }
}

/** 2. TRAVEL — Airline boarding pass with notched sides & departure/arrival header. */
@Composable
internal fun TravelTicketLayout(
    draft: TicketDraft,
    enablePhotoPanZoom: Boolean,
    onPhotoTransform: ((Float, Float, Float) -> Unit)?
) {
    val t = draft.colorTheme
    val titleFont = draft.fontStyle.toFontFamily()

    Surface(
        shape = TicketNotchShape(cornerRadius = 14.dp, notchRadius = 11.dp, notchPositionFraction = 0.72f),
        color = t.background,
        border = BorderStroke(1.dp, t.border),
        shadowElevation = 2.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Top boarding stripe
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(t.ink)
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Flight,
                        contentDescription = null,
                        tint = t.background,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "BOARDING PASS",
                        fontFamily = CourierPrimeFamily,
                        fontSize = 10.sp,
                        letterSpacing = 1.6.sp,
                        color = t.background
                    )
                }
                Text(
                    text = draft.extraDetail.uppercase(),
                    fontFamily = CourierPrimeFamily,
                    fontSize = 10.sp,
                    color = t.accent
                )
            }

            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = draft.location.uppercase(),
                    fontFamily = CourierPrimeFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    letterSpacing = 1.4.sp,
                    color = t.ink
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = draft.title,
                    fontFamily = titleFont,
                    fontSize = 18.sp,
                    color = t.mutedInk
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
                        .aspectRatio(1.55f)
                        .clip(RoundedCornerShape(8.dp))
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    MetaCell("PASSENGER", draft.names, t.mutedInk, t.ink, Modifier.weight(1.2f))
                    MetaCell("DATE", draft.dateText, t.mutedInk, t.ink, Modifier.weight(1f))
                    MetaCell("BOARD", draft.timeText, t.mutedInk, t.ink, Modifier.weight(0.8f))
                }
                if (draft.message.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = draft.message,
                        fontFamily = DmSansFamily,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = t.mutedInk
                    )
                }
            }

            DashedLineHorizontal(color = t.border, modifier = Modifier.padding(horizontal = 16.dp))

            Box(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                TicketStubFooter(draft = draft)
            }
        }
    }
}

/** 3. FRIENDSHIP — Scrapbook ticket with taped photo corner & handwritten notes. */
@Composable
internal fun FriendshipTicketLayout(
    draft: TicketDraft,
    enablePhotoPanZoom: Boolean,
    onPhotoTransform: ((Float, Float, Float) -> Unit)?
) {
    val t = draft.colorTheme
    val titleFont = draft.fontStyle.toFontFamily()

    Surface(
        shape = RoundedCornerShape(18.dp),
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                SparkleDoodle(color = t.accent, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "FRIENDSHIP EDITION",
                    fontFamily = CourierPrimeFamily,
                    fontSize = 10.sp,
                    letterSpacing = 1.4.sp,
                    color = t.mutedInk
                )
                Spacer(Modifier.width(6.dp))
                SparkleDoodle(color = t.accent, modifier = Modifier.size(14.dp))
            }
            Spacer(Modifier.height(10.dp))
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                Box(
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .fillMaxWidth()
                        .rotate(-1.2f)
                        .background(Color.White.copy(alpha = 0.8f), RoundedCornerShape(6.dp))
                        .border(1.dp, t.border.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                        .padding(7.dp)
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
                            .aspectRatio(1.32f)
                            .clip(RoundedCornerShape(4.dp))
                    )
                }
                // Paper tape strip
                Box(
                    modifier = Modifier
                        .width(68.dp)
                        .height(16.dp)
                        .rotate(-2.5f)
                        .background(t.accent.copy(alpha = 0.45f), RoundedCornerShape(2.dp))
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = draft.title,
                fontFamily = titleFont,
                fontSize = 27.sp,
                lineHeight = 30.sp,
                color = t.ink,
                textAlign = draft.textAlign.toComposeAlign(),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = draft.names,
                fontFamily = DmSansFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp,
                color = t.accent,
                textAlign = draft.textAlign.toComposeAlign(),
                modifier = Modifier.fillMaxWidth()
            )
            if (draft.message.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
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
            DashedLineHorizontal(color = t.border)
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(draft.location, fontFamily = DmSansFamily, fontSize = 11.sp, color = t.mutedInk)
                Text("${draft.dateText} · ${draft.timeText}", fontFamily = CourierPrimeFamily, fontSize = 10.sp, color = t.ink)
            }
            if (draft.showBarcode || draft.showQrCode) {
                Spacer(Modifier.height(8.dp))
                TicketStubFooter(draft = draft)
            }
        }
    }
}

/** 4. LOVE MEMORY — Romantic arched frame & heart keepsake pass. */
@Composable
internal fun LoveTicketLayout(
    draft: TicketDraft,
    enablePhotoPanZoom: Boolean,
    onPhotoTransform: ((Float, Float, Float) -> Unit)?
) {
    val t = draft.colorTheme
    val titleFont = draft.fontStyle.toFontFamily()

    Surface(
        shape = TicketNotchShape(cornerRadius = 16.dp, notchRadius = 9.dp, notchPositionFraction = 0.78f),
        color = t.background,
        border = BorderStroke(1.dp, t.border),
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
                .border(1.dp, t.accent.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = draft.extraDetail.uppercase(),
                fontFamily = CourierPrimeFamily,
                fontSize = 9.sp,
                letterSpacing = 1.8.sp,
                color = t.accent
            )
            Spacer(Modifier.height(8.dp))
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
                    .fillMaxWidth(0.86f)
                    .aspectRatio(1.1f)
                    .clip(RoundedCornerShape(topStart = 90.dp, topEnd = 90.dp, bottomStart = 8.dp, bottomEnd = 8.dp))
                    .border(1.dp, t.border, RoundedCornerShape(topStart = 90.dp, topEnd = 90.dp, bottomStart = 8.dp, bottomEnd = 8.dp))
            )
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                Text(
                    text = draft.names,
                    fontFamily = PlayfairDisplayFamily,
                    fontStyle = FontStyle.Italic,
                    fontSize = 16.sp,
                    color = t.ink
                )
                Spacer(Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Outlined.Favorite,
                    contentDescription = null,
                    tint = t.accent,
                    modifier = Modifier.size(14.dp)
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = draft.title,
                fontFamily = titleFont,
                fontSize = 23.sp,
                color = t.ink,
                textAlign = draft.textAlign.toComposeAlign(),
                modifier = Modifier.fillMaxWidth()
            )
            if (draft.message.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = draft.message,
                    fontFamily = DmSansFamily,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = t.mutedInk,
                    textAlign = TextAlign.Center
                )
            }
            Spacer(Modifier.height(12.dp))
            DashedLineHorizontal(color = t.border)
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(draft.location, fontFamily = DmSansFamily, fontSize = 10.sp, color = t.mutedInk)
                Text(draft.dateText, fontFamily = CourierPrimeFamily, fontSize = 10.sp, color = t.ink)
            }
            Spacer(Modifier.height(8.dp))
            TicketStubFooter(draft = draft)
        }
    }
}

/** 5. CONCERT — Bold gig ticket with dark headline & right perforated stub. */
@Composable
internal fun ConcertTicketLayout(
    draft: TicketDraft,
    enablePhotoPanZoom: Boolean,
    onPhotoTransform: ((Float, Float, Float) -> Unit)?
) {
    val t = draft.colorTheme
    val titleFont = draft.fontStyle.toFontFamily()

    Surface(
        shape = TicketNotchShape(cornerRadius = 12.dp, notchRadius = 10.dp, notchPositionFraction = 0.74f, verticalNotches = true),
        color = t.background,
        border = BorderStroke(1.2.dp, t.border),
        shadowElevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(androidx.compose.foundation.layout.IntrinsicSize.Min)
        ) {
            Column(
                modifier = Modifier
                    .weight(0.74f)
                    .padding(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.MusicNote,
                        contentDescription = null,
                        tint = t.accent,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "LIVE IN CONCERT",
                        fontFamily = CourierPrimeFamily,
                        fontSize = 9.sp,
                        letterSpacing = 1.4.sp,
                        color = t.accent
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = draft.names.uppercase(),
                    fontFamily = titleFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 19.sp,
                    lineHeight = 22.sp,
                    color = t.ink
                )
                Text(
                    text = draft.title,
                    fontFamily = DmSansFamily,
                    fontSize = 12.sp,
                    color = t.mutedInk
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
                        .aspectRatio(1.45f)
                        .clip(RoundedCornerShape(6.dp))
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "${draft.location} · ${draft.dateText}",
                    fontFamily = CourierPrimeFamily,
                    fontSize = 10.sp,
                    color = t.ink
                )
                if (draft.message.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = draft.message,
                        fontFamily = DmSansFamily,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        color = t.mutedInk,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            DashedLineVertical(
                color = t.border,
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(vertical = 12.dp)
            )

            // Right tear-off stub
            Column(
                modifier = Modifier
                    .weight(0.26f)
                    .fillMaxHeight()
                    .background(t.surfaceAlt.copy(alpha = 0.7f))
                    .padding(10.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = draft.extraDetail.uppercase(),
                    fontFamily = CourierPrimeFamily,
                    fontSize = 9.sp,
                    color = t.ink,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = draft.timeText,
                    fontFamily = CourierPrimeFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = t.accent,
                    textAlign = TextAlign.Center
                )
                if (draft.showQrCode) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(0xFFFFFFFF))
                            .padding(3.dp)
                    ) {
                        TicketQrStamp(
                            serialNumber = draft.uniqueCode,
                            color = Color(0xFF1A1614),
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }
                if (draft.showBarcode) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color(0xFFFFFFFF))
                            .padding(horizontal = 2.dp, vertical = 2.dp)
                    ) {
                        TicketBarcode(
                            serialNumber = draft.uniqueCode,
                            color = Color(0xFF1A1614),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(24.dp)
                        )
                    }
                }
                Text(
                    text = if (LocalTicketCodesUnlocked.current) draft.uniqueCode else "••••••••••••",
                    fontFamily = CourierPrimeFamily,
                    fontSize = 7.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                    color = t.ink.copy(alpha = 0.88f),
                    maxLines = 1,
                    overflow = TextOverflow.Clip
                )
            }
        }
    }
}

/** 6. PHOTO BOOTH — Classic vertical 4-photo strip. */
@Composable
internal fun PhotoBoothTicketLayout(
    draft: TicketDraft,
    enablePhotoPanZoom: Boolean,
    onPhotoTransform: ((Float, Float, Float) -> Unit)?
) {
    val t = draft.colorTheme
    val titleFont = draft.fontStyle.toFontFamily()
    val photos = List(4) { idx ->
        draft.photoPaths.getOrNull(idx) ?: draft.photoPaths.firstOrNull()
    }

    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.76f),
            shape = RoundedCornerShape(8.dp),
            color = t.background,
            border = BorderStroke(1.2.dp, t.border),
            shadowElevation = 2.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "PHOTO BOOTH",
                    fontFamily = CourierPrimeFamily,
                    fontSize = 10.sp,
                    letterSpacing = 2.2.sp,
                    color = t.mutedInk
                )
                Spacer(Modifier.height(10.dp))
                photos.forEachIndexed { idx, path ->
                    val slightOffset = when (idx) {
                        0 -> 0f
                        1 -> -8f
                        2 -> 8f
                        else -> 0f
                    }
                    TicketPhotoFrame(
                        photoPath = path,
                        fallbackRes = draft.templateType.samplePhotoRes,
                        monochrome = draft.monochrome,
                        scale = if (idx == 0) draft.photoScale else (draft.photoScale + (idx % 2) * 0.08f),
                        offsetX = if (draft.photoPaths.size > 1) 0f else draft.photoOffsetX + slightOffset,
                        offsetY = if (draft.photoPaths.size > 1) 0f else draft.photoOffsetY,
                        contentDescription = "${draft.title} frame ${idx + 1}",
                        placeholderBg = t.surfaceAlt,
                        enablePanZoom = enablePhotoPanZoom && idx == 0,
                        onTransform = onPhotoTransform,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1.48f)
                            .clip(RoundedCornerShape(4.dp))
                            .border(1.dp, t.border.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                    )
                    Spacer(Modifier.height(8.dp))
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = draft.title,
                    fontFamily = titleFont,
                    fontSize = 18.sp,
                    color = t.ink,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "${draft.names} · ${draft.dateText}",
                    fontFamily = CourierPrimeFamily,
                    fontSize = 9.sp,
                    color = t.mutedInk,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(6.dp))
                if (draft.showBarcode) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.92f)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(0xFFFFFFFF))
                            .padding(horizontal = 3.dp, vertical = 2.dp)
                    ) {
                        TicketBarcode(
                            serialNumber = draft.uniqueCode,
                            color = Color(0xFF1A1614),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(24.dp)
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                }
                Text(
                    text = if (LocalTicketCodesUnlocked.current) draft.uniqueCode else "•••• •••• ••••",
                    fontFamily = CourierPrimeFamily,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp,
                    color = t.accent,
                    maxLines = 1
                )
            }
        }
    }
}

/** 7. BIRTHDAY — Celebration stub with ribbon badge & wish card. */
@Composable
internal fun BirthdayTicketLayout(
    draft: TicketDraft,
    enablePhotoPanZoom: Boolean,
    onPhotoTransform: ((Float, Float, Float) -> Unit)?
) {
    val t = draft.colorTheme
    val titleFont = draft.fontStyle.toFontFamily()

    Surface(
        shape = ScallopedTicketShape(scallopRadius = 5.dp, horizontalEdges = true),
        color = t.background,
        border = BorderStroke(1.dp, t.border),
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .background(t.accent.copy(alpha = 0.2f), RoundedCornerShape(50))
                    .border(1.dp, t.accent.copy(alpha = 0.55f), RoundedCornerShape(50))
                    .padding(horizontal = 14.dp, vertical = 4.dp)
            ) {
                Text(
                    text = draft.extraDetail.uppercase(),
                    fontFamily = CourierPrimeFamily,
                    fontSize = 9.sp,
                    letterSpacing = 1.5.sp,
                    color = t.ink
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                SparkleDoodle(color = t.accent, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = draft.title,
                    fontFamily = titleFont,
                    fontSize = 26.sp,
                    color = t.ink,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.width(8.dp))
                SparkleDoodle(color = t.accent, modifier = Modifier.size(16.dp))
            }
            Text(
                text = "Celebrating ${draft.names}",
                fontFamily = DmSansFamily,
                fontSize = 12.sp,
                color = t.mutedInk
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
                    .aspectRatio(1.42f)
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, t.border, RoundedCornerShape(14.dp))
            )
            if (draft.message.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(t.surfaceAlt.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                        .padding(12.dp)
                ) {
                    Text(
                        text = draft.message,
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
            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(draft.location, fontFamily = DmSansFamily, fontSize = 10.sp, color = t.mutedInk)
                Text("${draft.dateText} · ${draft.timeText}", fontFamily = CourierPrimeFamily, fontSize = 10.sp, color = t.ink)
            }
            Spacer(Modifier.height(8.dp))
            TicketStubFooter(draft = draft)
        }
    }
}

/** 8. ADVENTURE — Field journal trail pass with compass stamp & elevation tag. */
@Composable
internal fun AdventureTicketLayout(
    draft: TicketDraft,
    enablePhotoPanZoom: Boolean,
    onPhotoTransform: ((Float, Float, Float) -> Unit)?
) {
    val t = draft.colorTheme
    val titleFont = draft.fontStyle.toFontFamily()

    Surface(
        shape = TicketNotchShape(cornerRadius = 10.dp, notchRadius = 9.dp, notchPositionFraction = 0.74f),
        color = t.background,
        border = BorderStroke(1.2.dp, t.ink.copy(alpha = 0.65f)),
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
                        imageVector = Icons.Outlined.Explore,
                        contentDescription = null,
                        tint = t.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "FIELD LOG",
                        fontFamily = CourierPrimeFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        letterSpacing = 1.6.sp,
                        color = t.ink
                    )
                }
                Text(
                    text = draft.extraDetail.uppercase(),
                    fontFamily = CourierPrimeFamily,
                    fontSize = 10.sp,
                    color = t.mutedInk
                )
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
                    .aspectRatio(1.5f)
                    .border(1.dp, t.border)
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = draft.title,
                fontFamily = titleFont,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = t.ink,
                textAlign = draft.textAlign.toComposeAlign(),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(draft.location, fontFamily = CourierPrimeFamily, fontSize = 10.sp, color = t.accent)
                Text(draft.dateText, fontFamily = CourierPrimeFamily, fontSize = 10.sp, color = t.mutedInk)
            }
            if (draft.message.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = draft.message,
                    fontFamily = DmSansFamily,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = t.mutedInk
                )
            }
            Spacer(Modifier.height(12.dp))
            DashedLineHorizontal(color = t.border)
            Spacer(Modifier.height(10.dp))
            TicketStubFooter(draft = draft)
        }
    }
}

@Composable
internal fun MetaCell(
    label: String,
    value: String,
    mutedInk: Color,
    ink: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            fontFamily = CourierPrimeFamily,
            fontSize = 8.sp,
            letterSpacing = 1.sp,
            color = mutedInk
        )
        Text(
            text = value,
            fontFamily = DmSansFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            color = ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
