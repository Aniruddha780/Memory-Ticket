package com.example.ui.components

import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.TicketStampInk
import com.example.model.TicketStampPlacement
import com.example.model.TicketStampSide
import com.example.model.TicketStampStrength
import com.example.model.TicketStampType
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Renders the vintage postal stamp centered like an authentic archival watermark on BOTH
 * front and back faces of a ticket.
 */
@Composable
fun TicketStampOverlay(
    stamps: List<TicketStampPlacement>,
    dateText: String,
    locationText: String = "",
    serialNumber: String = "",
    isBackSide: Boolean = false,
    modifier: Modifier = Modifier
) {
    val activeStamp = stamps.lastOrNull() ?: return
    val watermarkAlpha = if (isBackSide) activeStamp.strength.backAlpha else activeStamp.strength.frontAlpha

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        VintageStampGraphic(
            type = activeStamp.type,
            inkColor = activeStamp.ink.color,
            dateText = dateText,
            locationText = locationText,
            serialNumber = serialNumber,
            size = if (activeStamp.type == TicketStampType.AIR_MAIL ||
                activeStamp.type == TicketStampType.DESPATCHED ||
                activeStamp.type == TicketStampType.REGISTERED
            ) 216.dp else 184.dp,
            modifier = Modifier
                .rotate(activeStamp.rotationDeg)
                .alpha(watermarkAlpha)
        )
    }
}

/**
 * Authentic distressed old-vintage postal/cancellation stamp artwork drawn with Canvas.
 * Used both as the large centered watermark on tickets AND as crisp mini previews in the Editor tray.
 */
@Composable
fun VintageStampGraphic(
    type: TicketStampType,
    inkColor: Color,
    dateText: String = "MAY 20, 1965",
    locationText: String = "TICKET ARCHIVE",
    serialNumber: String = "NO. 07",
    size: Dp = 180.dp,
    modifier: Modifier = Modifier
) {
    val shortLoc = locationText
        .trim()
        .uppercase(Locale.US)
        .take(18)
        .ifBlank { "TICKET ARCHIVE" }
    val shortDate = dateText
        .trim()
        .uppercase(Locale.US)
        .take(12)
        .ifBlank { "ARCHIVE" }
    val shortSerial = serialNumber
        .trim()
        .uppercase(Locale.US)
        .take(12)
        .ifBlank { "NO. 07" }

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f
        val r = minOf(w, h) * 0.44f
        val argb = inkColor.toArgb()

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = argb
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val monoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = argb
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        when (type) {
            TicketStampType.POSTMARK_CIRCLE -> {
                // Double outer & inner postal rings
                drawCircle(inkColor, radius = r, center = Offset(cx, cy), style = Stroke(width = r * 0.055f))
                drawCircle(inkColor, radius = r * 0.89f, center = Offset(cx, cy), style = Stroke(width = r * 0.024f))
                drawCircle(inkColor, radius = r * 0.62f, center = Offset(cx, cy), style = Stroke(width = r * 0.028f))

                // Wavy cancellation lines extending right (like classic Bombay G.P.O. / Berlin)
                val waveStartX = cx + r * 0.56f
                val waveEndX = w * 0.99f
                for (row in -2..2) {
                    val wy = cy + row * (r * 0.13f)
                    val path = Path().apply {
                        moveTo(waveStartX, wy)
                        val steps = 5
                        val dx = (waveEndX - waveStartX) / steps
                        for (s in 0 until steps) {
                            val sx = waveStartX + s * dx
                            val amp = r * 0.045f * (if (s % 2 == 0) 1f else -1f)
                            quadraticTo(sx + dx * 0.5f, wy + amp, sx + dx, wy)
                        }
                    }
                    drawPath(path, inkColor, style = Stroke(width = r * 0.026f, cap = StrokeCap.Round))
                }

                // Curved top & bottom text around the ring
                val nc = drawContext.canvas.nativeCanvas
                val textR = r * 0.72f
                val topArc = AndroidPath().apply {
                    val oval = RectF(cx - textR, cy - textR, cx + textR, cy + textR)
                    addArc(oval, 195f, 150f)
                }
                textPaint.textSize = r * 0.19f
                textPaint.letterSpacing = 0.08f
                nc.drawTextOnPath(shortLoc.take(15), topArc, 0f, r * 0.06f, textPaint)

                val bottomArc = AndroidPath().apply {
                    val oval = RectF(cx - textR * 1.07f, cy - textR * 1.07f, cx + textR * 1.07f, cy + textR * 1.07f)
                    addArc(oval, 160f, -140f)
                }
                monoPaint.textSize = r * 0.15f
                nc.drawTextOnPath("★ ${type.badgeText} · ${type.subText} ★", bottomArc, 0f, r * 0.02f, monoPaint)

                // Center date block
                drawLine(inkColor, Offset(cx - r * 0.5f, cy - r * 0.2f), Offset(cx + r * 0.5f, cy - r * 0.2f), strokeWidth = r * 0.022f)
                drawLine(inkColor, Offset(cx - r * 0.5f, cy + r * 0.2f), Offset(cx + r * 0.5f, cy + r * 0.2f), strokeWidth = r * 0.022f)
                monoPaint.textSize = r * 0.21f
                nc.drawText(shortDate.take(10), cx, cy + r * 0.075f, monoPaint)
                textPaint.textSize = r * 0.13f
                nc.drawText("KEEPSAKE", cx, cy - r * 0.26f, textPaint)
                nc.drawText("MEMORIES", cx, cy + r * 0.38f, textPaint)
            }

            TicketStampType.OVAL_OFFICE -> {
                // Classic European oval postal seal (Bucharest / Bern / N°7 style)
                val ovalW = w * 0.88f
                val ovalH = h * 0.58f
                val left = (w - ovalW) / 2f
                val top = (h - ovalH) / 2f
                drawOval(inkColor, Offset(left, top), Size(ovalW, ovalH), style = Stroke(width = r * 0.055f))
                drawOval(
                    inkColor,
                    Offset(left + r * 0.09f, top + r * 0.09f),
                    Size(ovalW - r * 0.18f, ovalH - r * 0.18f),
                    style = Stroke(width = r * 0.02f)
                )

                // Center horizontal banner lines
                drawLine(inkColor, Offset(left + r * 0.1f, cy - r * 0.18f), Offset(left + ovalW - r * 0.1f, cy - r * 0.18f), strokeWidth = r * 0.025f)
                drawLine(inkColor, Offset(left + r * 0.1f, cy + r * 0.18f), Offset(left + ovalW - r * 0.1f, cy + r * 0.18f), strokeWidth = r * 0.025f)

                val nc = drawContext.canvas.nativeCanvas
                textPaint.textSize = r * 0.20f
                nc.drawText("★ ${type.badgeText} ★", cx, cy - r * 0.27f, textPaint)
                monoPaint.textSize = r * 0.25f
                nc.drawText(shortDate.take(10), cx, cy + r * 0.085f, monoPaint)
                textPaint.textSize = r * 0.16f
                nc.drawText(shortLoc.take(16), cx, cy + r * 0.39f, textPaint)
            }

            TicketStampType.SCALLOPED -> {
                // Scalloped wavy-edge round heritage stamp (Dublin / London / Athens style)
                val outerPath = Path()
                val innerPath = Path()
                val lobes = 16
                val steps = 160
                for (i in 0..steps) {
                    val angle = (i.toDouble() / steps) * 2.0 * PI
                    val wave = sin(angle * lobes).toFloat() * (r * 0.075f)
                    val ro = r * 0.96f + wave
                    val ri = r * 0.82f + wave * 0.55f
                    val ox = cx + cos(angle).toFloat() * ro
                    val oy = cy + sin(angle).toFloat() * ro
                    val ix = cx + cos(angle).toFloat() * ri
                    val iy = cy + sin(angle).toFloat() * ri
                    if (i == 0) {
                        outerPath.moveTo(ox, oy)
                        innerPath.moveTo(ix, iy)
                    } else {
                        outerPath.lineTo(ox, oy)
                        innerPath.lineTo(ix, iy)
                    }
                }
                outerPath.close()
                innerPath.close()
                drawPath(outerPath, inkColor, style = Stroke(width = r * 0.05f))
                drawPath(innerPath, inkColor, style = Stroke(width = r * 0.024f))

                val nc = drawContext.canvas.nativeCanvas
                textPaint.textSize = r * 0.18f
                nc.drawText(type.badgeText, cx, cy - r * 0.24f, textPaint)
                monoPaint.textSize = r * 0.22f
                nc.drawText(shortDate.take(10), cx, cy + r * 0.06f, monoPaint)
                textPaint.textSize = r * 0.15f
                nc.drawText("★ ${type.subText} ★", cx, cy + r * 0.32f, textPaint)
                textPaint.textSize = r * 0.12f
                nc.drawText(shortLoc.take(14), cx, cy + r * 0.50f, textPaint)
            }

            TicketStampType.AIR_MAIL -> {
                // Vintage VIA AIR MAIL / PAR AVION double-ruled despatch box
                val bw = w * 0.90f
                val bh = h * 0.46f
                val left = (w - bw) / 2f
                val top = (h - bh) / 2f
                drawRect(inkColor, Offset(left, top), Size(bw, bh), style = Stroke(width = r * 0.05f))
                drawRect(
                    inkColor,
                    Offset(left + r * 0.09f, top + r * 0.09f),
                    Size(bw - r * 0.18f, bh - r * 0.18f),
                    style = Stroke(width = r * 0.02f)
                )
                // Side diagonal chevrons
                val chevX = left + r * 0.22f
                drawLine(inkColor, Offset(chevX, top + bh * 0.28f), Offset(chevX + r * 0.16f, cy), strokeWidth = r * 0.03f)
                drawLine(inkColor, Offset(chevX + r * 0.16f, cy), Offset(chevX, top + bh * 0.72f), strokeWidth = r * 0.03f)
                val rChevX = left + bw - r * 0.22f
                drawLine(inkColor, Offset(rChevX, top + bh * 0.28f), Offset(rChevX - r * 0.16f, cy), strokeWidth = r * 0.03f)
                drawLine(inkColor, Offset(rChevX - r * 0.16f, cy), Offset(rChevX, top + bh * 0.72f), strokeWidth = r * 0.03f)

                val nc = drawContext.canvas.nativeCanvas
                textPaint.textSize = r * 0.25f
                textPaint.letterSpacing = 0.09f
                nc.drawText(type.badgeText, cx, cy - r * 0.04f, textPaint)
                monoPaint.textSize = r * 0.15f
                nc.drawText("${type.subText} · $shortDate", cx, cy + r * 0.24f, monoPaint)
            }

            TicketStampType.POSTAGE_STAMP -> {
                // Perforated serrated vintage postage stamp (inspired by Mumbai 25P attachment)
                val sw = w * 0.72f
                val sh = h * 0.86f
                val left = (w - sw) / 2f
                val top = (h - sh) / 2f
                drawRect(
                    inkColor,
                    Offset(left, top),
                    Size(sw, sh),
                    style = Stroke(
                        width = r * 0.055f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(r * 0.08f, r * 0.08f), 0f)
                    )
                )
                drawRect(
                    inkColor,
                    Offset(left + r * 0.12f, top + r * 0.12f),
                    Size(sw - r * 0.24f, sh - r * 0.24f),
                    style = Stroke(width = r * 0.032f)
                )
                drawRect(
                    inkColor,
                    Offset(left + r * 0.18f, top + r * 0.18f),
                    Size(sw - r * 0.36f, sh - r * 0.36f),
                    style = Stroke(width = r * 0.015f)
                )

                // Denomination corner boxes
                val boxSize = r * 0.24f
                drawRect(inkColor, Offset(left + r * 0.2f, top + r * 0.2f), Size(boxSize, boxSize), style = Stroke(width = r * 0.02f))
                drawRect(inkColor, Offset(left + sw - r * 0.2f - boxSize, top + r * 0.2f), Size(boxSize, boxSize), style = Stroke(width = r * 0.02f))

                val nc = drawContext.canvas.nativeCanvas
                monoPaint.textSize = r * 0.12f
                nc.drawText("25¢", left + r * 0.2f + boxSize / 2f, top + r * 0.36f, monoPaint)
                nc.drawText("25¢", left + sw - r * 0.2f - boxSize / 2f, top + r * 0.36f, monoPaint)
                textPaint.textSize = r * 0.11f
                nc.drawText("POSTAGE", cx, top + r * 0.35f, textPaint)

                // Bold vintage destination word
                textPaint.textSize = r * 0.26f
                nc.drawText(shortLoc.take(8), cx, cy + r * 0.02f, textPaint)
                monoPaint.textSize = r * 0.13f
                nc.drawText(shortDate.take(10), cx, cy + r * 0.24f, monoPaint)
                textPaint.textSize = r * 0.11f
                nc.drawText("· ${type.badgeText} ·", cx, top + sh - r * 0.28f, textPaint)

                // Overlapping mini cancellation postmark at bottom-right
                val cancelCx = left + sw - r * 0.18f
                val cancelCy = top + sh - r * 0.24f
                val cancelR = r * 0.26f
                drawCircle(inkColor, cancelR, Offset(cancelCx, cancelCy), style = Stroke(width = r * 0.024f))
                drawCircle(inkColor, cancelR * 0.72f, Offset(cancelCx, cancelCy), style = Stroke(width = r * 0.014f))
            }

            TicketStampType.DESPATCHED -> {
                // Tilted rectangular rubber despatch stamp (like DESPATCHED 8.10.1938)
                val bw = w * 0.86f
                val bh = h * 0.42f
                val left = (w - bw) / 2f
                val top = (h - bh) / 2f
                drawRect(inkColor, Offset(left, top), Size(bw, bh), style = Stroke(width = r * 0.06f))
                drawLine(inkColor, Offset(left, cy + r * 0.04f), Offset(left + bw, cy + r * 0.04f), strokeWidth = r * 0.024f)

                val nc = drawContext.canvas.nativeCanvas
                textPaint.textSize = r * 0.26f
                textPaint.letterSpacing = 0.06f
                nc.drawText(type.badgeText, cx, cy - r * 0.05f, textPaint)
                monoPaint.textSize = r * 0.20f
                nc.drawText(shortDate, cx, cy + r * 0.29f, monoPaint)
            }

            TicketStampType.REGISTERED -> {
                // Registered label frame (like R No. 407 / CHIERI No. 1723)
                val bw = w * 0.88f
                val bh = h * 0.44f
                val left = (w - bw) / 2f
                val top = (h - bh) / 2f
                drawRect(inkColor, Offset(left, top), Size(bw, bh), style = Stroke(width = r * 0.055f))
                val rBoxW = bw * 0.24f
                drawLine(inkColor, Offset(left + rBoxW, top), Offset(left + rBoxW, top + bh), strokeWidth = r * 0.045f)

                val nc = drawContext.canvas.nativeCanvas
                textPaint.textSize = r * 0.44f
                nc.drawText("R", left + rBoxW / 2f, cy + r * 0.16f, textPaint)

                val rightCx = left + rBoxW + (bw - rBoxW) / 2f
                monoPaint.textSize = r * 0.15f
                nc.drawText(type.badgeText, rightCx, cy - r * 0.10f, monoPaint)
                textPaint.textSize = r * 0.22f
                nc.drawText(shortSerial.take(10), rightCx, cy + r * 0.20f, textPaint)
            }

            TicketStampType.WAX_HEART -> {
                // Vintage embossed circular wax seal
                drawCircle(inkColor, radius = r * 0.78f, center = Offset(cx, cy), style = Stroke(width = r * 0.08f))
                drawCircle(inkColor, radius = r * 0.62f, center = Offset(cx, cy), style = Stroke(width = r * 0.03f))
                val heart = Path().apply {
                    moveTo(cx, cy + r * 0.28f)
                    cubicTo(cx - r * 0.50f, cy - r * 0.06f, cx - r * 0.30f, cy - r * 0.44f, cx, cy - r * 0.16f)
                    cubicTo(cx + r * 0.30f, cy - r * 0.44f, cx + r * 0.50f, cy - r * 0.06f, cx, cy + r * 0.28f)
                    close()
                }
                drawPath(heart, inkColor)
            }
        }

        // Deterministic distressed ink speckle texture so every stamp looks authentically aged
        val seedBase = type.ordinal * 997 + 13
        for (i in 0 until 42) {
            val fx = (((seedBase + i * 73) * 193) % 1000) / 1000f
            val fy = (((seedBase + i * 131) * 257) % 1000) / 1000f
            val px = w * (0.08f + fx * 0.84f)
            val py = h * (0.12f + fy * 0.76f)
            val sr = (0.8f + (i % 3) * 0.6f).dp.toPx()
            drawCircle(
                color = inkColor.copy(alpha = 0.28f),
                radius = sr,
                center = Offset(px, py)
            )
        }
    }
}

/**
 * Interactive vintage stamp & ink decorator tray used inside TicketEditorScreen.
 * Every tap immediately updates the live ticket on the active side — AND switching between
 * Front and Back automatically flips the live ticket preview so every change is visible!
 */
@Composable
fun StampDecoratorTray(
    stamps: List<TicketStampPlacement>,
    selectedSide: TicketStampSide,
    onSideChanged: (TicketStampSide) -> Unit,
    onUpdateStamps: (List<TicketStampPlacement>) -> Unit,
    dateText: String = "",
    locationText: String = "",
    serialNumber: String = "",
    modifier: Modifier = Modifier
) {
    val activeStamp = stamps.lastOrNull { it.side == selectedSide }
    val activeInk = activeStamp?.ink ?: TicketStampInk.ESPRESSO
    val activeStrength = activeStamp?.strength ?: TicketStampStrength.CLASSIC

    fun replaceActiveStamp(newStamp: TicketStampPlacement?) {
        val others = stamps.filterNot { it.side == selectedSide }
        onUpdateStamps(if (newStamp != null) others + newStamp else others)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        // Row 1: Front / Back side switch (auto-flips live ticket!) + quick Rotate & Clear
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TicketStampSide.entries.forEach { side ->
                    val isSelected = side == selectedSide
                    Surface(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .clickable { onSideChanged(side) }
                            .testTag("stamp_side_${side.name.lowercase()}"),
                        shape = RoundedCornerShape(50),
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
                        )
                    ) {
                        Text(
                            text = "${side.label} Stamp",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            if (activeStamp != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Surface(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable {
                                val nextRot = when {
                                    activeStamp.rotationDeg < -8f -> 0f
                                    activeStamp.rotationDeg < 6f -> 10f
                                    else -> -12f
                                }
                                replaceActiveStamp(activeStamp.copy(rotationDeg = nextRot))
                            }
                            .testTag("stamp_rotate_button"),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Box(modifier = Modifier.padding(8.dp), contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.RotateRight,
                                contentDescription = "Tilt stamp angle",
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable { replaceActiveStamp(null) }
                            .testTag("stamp_clear_button"),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f))
                    ) {
                        Box(modifier = Modifier.padding(8.dp), contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Remove stamp",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Row 2: Stamp Style Picker with live mini vintage vector previews
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(TicketStampType.entries, key = { it.name }) { type ->
                val isSelected = activeStamp?.type == type
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            if (isSelected) {
                                replaceActiveStamp(null)
                            } else {
                                replaceActiveStamp(
                                    TicketStampPlacement(
                                        type = type,
                                        ink = activeInk,
                                        side = selectedSide,
                                        slotIndex = 0,
                                        rotationDeg = activeStamp?.rotationDeg
                                            ?: TicketStampPlacement.defaultRotationForSide(selectedSide),
                                        strengthLevel = activeStrength.ordinal
                                    )
                                )
                            }
                        }
                        .testTag("stamp_preset_${type.name.lowercase()}"),
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) activeInk.color.copy(alpha = 0.12f)
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    border = BorderStroke(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) activeInk.color else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                    )
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(82.dp)
                            .padding(horizontal = 6.dp, vertical = 8.dp)
                    ) {
                        VintageStampGraphic(
                            type = type,
                            inkColor = if (isSelected) activeInk.color else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.72f),
                            dateText = dateText,
                            locationText = locationText,
                            serialNumber = serialNumber,
                            size = 52.dp
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = type.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) activeInk.color else MaterialTheme.colorScheme.onBackground,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Row 3: Vintage Ink Color Swatches — live-recolors the active stamp immediately!
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "INK",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TicketStampInk.entries.forEach { ink ->
                    val isSelected = activeInk == ink
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(ink.color)
                            .border(
                                width = if (isSelected) 3.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.onBackground else Color.White.copy(alpha = 0.65f),
                                shape = CircleShape
                            )
                            .clickable {
                                val target = activeStamp ?: TicketStampPlacement(
                                    type = TicketStampType.POSTMARK_CIRCLE,
                                    ink = ink,
                                    side = selectedSide,
                                    slotIndex = 0,
                                    rotationDeg = TicketStampPlacement.defaultRotationForSide(selectedSide),
                                    strengthLevel = activeStrength.ordinal
                                )
                                replaceActiveStamp(target.copy(ink = ink))
                            }
                            .testTag("stamp_ink_${ink.name.lowercase()}")
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Row 4: Watermark Opacity Strength (Faint / Classic / Bold)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "WATERMARK",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary
            )
            Spacer(Modifier.weight(1f))
            TicketStampStrength.entries.forEach { strength ->
                val isSelected = activeStrength == strength
                Surface(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(50))
                        .clickable {
                            val target = activeStamp ?: TicketStampPlacement(
                                type = TicketStampType.POSTMARK_CIRCLE,
                                ink = activeInk,
                                side = selectedSide,
                                slotIndex = 0,
                                rotationDeg = TicketStampPlacement.defaultRotationForSide(selectedSide),
                                strengthLevel = strength.ordinal
                            )
                            replaceActiveStamp(target.copy(strengthLevel = strength.ordinal))
                        }
                        .testTag("stamp_strength_${strength.name.lowercase()}"),
                    shape = RoundedCornerShape(50),
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                    )
                ) {
                    Text(
                        text = strength.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}
