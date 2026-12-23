package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.model.TicketDraft
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.oned.Code128Writer
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Vintage collectible ticket silhouette with circular punched notches along left/right
 * or top/bottom edges for authentic paper-stub geometry.
 */
class TicketNotchShape(
    private val cornerRadius: Dp = 14.dp,
    private val notchRadius: Dp = 10.dp,
    private val notchPositionFraction: Float = 0.72f,
    private val verticalNotches: Boolean = false
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val cRad = with(density) { cornerRadius.toPx() }
        val nRad = with(density) { notchRadius.toPx() }

        val base = Path().apply {
            addRoundRect(
                androidx.compose.ui.geometry.RoundRect(
                    rect = Rect(Offset.Zero, size),
                    cornerRadius = CornerRadius(cRad, cRad)
                )
            )
        }
        val cutouts = Path().apply {
            if (verticalNotches) {
                val x = size.width * notchPositionFraction
                addOval(Rect(Offset(x - nRad, -nRad), Size(nRad * 2, nRad * 2)))
                addOval(Rect(Offset(x - nRad, size.height - nRad), Size(nRad * 2, nRad * 2)))
            } else {
                val y = size.height * notchPositionFraction
                addOval(Rect(Offset(-nRad, y - nRad), Size(nRad * 2, nRad * 2)))
                addOval(Rect(Offset(size.width - nRad, y - nRad), Size(nRad * 2, nRad * 2)))
            }
        }
        val result = Path.combine(PathOperation.Difference, base, cutouts)
        return Outline.Generic(result)
    }
}

/** Scalloped serrated edges for cinema / classic tear-off tickets. */
class ScallopedTicketShape(
    private val scallopRadius: Dp = 5.dp,
    private val horizontalEdges: Boolean = true
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val r = with(density) { scallopRadius.toPx() }
        val base = Path().apply { addRect(Rect(Offset.Zero, size)) }
        val holes = Path().apply {
            if (horizontalEdges) {
                val step = r * 3.2f
                val count = ((size.width - r * 2) / step).toInt().coerceAtLeast(3)
                val spacing = size.width / (count + 1)
                for (i in 1..count) {
                    val cx = spacing * i
                    addOval(Rect(Offset(cx - r, -r * 0.7f), Size(r * 2, r * 2)))
                    addOval(Rect(Offset(cx - r, size.height - r * 1.3f), Size(r * 2, r * 2)))
                }
            } else {
                val step = r * 3.2f
                val count = ((size.height - r * 2) / step).toInt().coerceAtLeast(3)
                val spacing = size.height / (count + 1)
                for (i in 1..count) {
                    val cy = spacing * i
                    addOval(Rect(Offset(-r * 0.7f, cy - r), Size(r * 2, r * 2)))
                    addOval(Rect(Offset(size.width - r * 1.3f, cy - r), Size(r * 2, r * 2)))
                }
            }
        }
        return Outline.Generic(Path.combine(PathOperation.Difference, base, holes))
    }
}

@Composable
fun DashedLineHorizontal(
    color: Color,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 1.dp
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(strokeWidth)
    ) {
        drawLine(
            color = color,
            start = Offset(0f, size.height / 2f),
            end = Offset(size.width, size.height / 2f),
            strokeWidth = strokeWidth.toPx(),
            cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
        )
    }
}

@Composable
fun DashedLineVertical(
    color: Color,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 1.dp
) {
    Canvas(
        modifier = modifier.width(strokeWidth)
    ) {
        drawLine(
            color = color,
            start = Offset(size.width / 2f, 0f),
            end = Offset(size.width / 2f, size.height),
            strokeWidth = strokeWidth.toPx(),
            cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 7f), 0f)
        )
    }
}

/**
 * Controls whether sensitive ticket codes (Code 128 barcode, QR code, and 12-char ID text)
 * are currently revealed via device biometric / screen-lock authentication.
 */
val LocalTicketCodesUnlocked = compositionLocalOf { false }

/** Callback invoked when tapping a blurred barcode/QR or lock control to authenticate. */
val LocalRequestUnlockTicketCodes = compositionLocalOf<(() -> Unit)?> { null }

/** Callback invoked to manually re-blur ticket codes immediately. */
val LocalLockTicketCodes = compositionLocalOf<(() -> Unit)?> { null }

/** Sanitizes the code string encoded in both Code 128 barcode and QR code. */
internal fun extractBarcodeValue(serialNumber: String): String {
    val cleaned = serialNumber.trim().uppercase(Locale.US).filter { it in 'A'..'Z' || it in '0'..'9' }
    return cleaned.take(TicketDraft.UNIQUE_CODE_LENGTH).ifBlank { "000000000000" }
}

private val LOCKED_BAR_WIDTHS = floatArrayOf(
    2f, 1f, 3f, 2f, 1f, 2f, 4f, 1f, 2f, 3f, 1f, 2f, 2f, 1f, 3f, 2f, 1f, 3f, 2f, 1f, 2f, 3f, 2f
)

/**
 * Real scannable ISO/IEC 15417 Code 128 barcode encoding the ticket's unique 12-character
 * alphanumeric ID. Remains obscured and blurred until unlocked via phone/device unlock.
 */
@Composable
fun TicketBarcode(
    serialNumber: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    val isUnlocked = LocalTicketCodesUnlocked.current
    val onUnlock = LocalRequestUnlockTicketCodes.current

    if (!isUnlocked) {
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(6.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            color.copy(alpha = 0.06f),
                            Color.White.copy(alpha = 0.42f),
                            color.copy(alpha = 0.05f)
                        )
                    )
                )
                .then(
                    if (onUnlock != null) {
                        Modifier.clickable(onClick = onUnlock)
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            // Soft, subtly blurred abstract bar mist — visually hints at a barcode
            // while containing zero valid Code 128 start/stop/data patterns.
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp, vertical = 2.dp)
                    .blur(5.dp)
            ) {
                val count = LOCKED_BAR_WIDTHS.size
                val slotW = size.width / count
                for (i in 0 until count) {
                    val wFrac = (LOCKED_BAR_WIDTHS[i] / 4f).coerceIn(0.32f, 0.85f)
                    val barW = slotW * wFrac
                    val topPad = size.height * ((i * 7 % 5) * 0.055f)
                    val barH = (size.height - topPad * 1.4f).coerceAtLeast(size.height * 0.42f)
                    val barAlpha = 0.16f + ((i * 13) % 7) * 0.045f
                    drawRoundRect(
                        color = color.copy(alpha = barAlpha),
                        topLeft = Offset(i * slotW + (slotW - barW) / 2f, topPad),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                    )
                }
            }
            // Delicate diagonal frosted-glass sheen & scan-line break
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.36f),
                            Color.White.copy(alpha = 0.14f),
                            Color.White.copy(alpha = 0.38f)
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(size.width, size.height)
                    )
                )
                val stripeGap = 10.dp.toPx()
                var sx = -size.height
                while (sx < size.width + size.height) {
                    drawLine(
                        color = Color.White.copy(alpha = 0.24f),
                        start = Offset(sx, size.height),
                        end = Offset(sx + size.height, 0f),
                        strokeWidth = 2.dp.toPx()
                    )
                    sx += stripeGap
                }
            }
            Surface(
                shape = CircleShape,
                color = color.copy(alpha = 0.82f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.65f)),
                shadowElevation = 2.dp,
                modifier = Modifier.size(20.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = "Unlock barcode with device lock",
                        tint = Color.White,
                        modifier = Modifier.size(11.dp)
                    )
                }
            }
        }
        return
    }

    val matrix = remember(serialNumber) {
        val value = extractBarcodeValue(serialNumber)
        runCatching {
            Code128Writer().encode(
                value,
                BarcodeFormat.CODE_128,
                0,
                1,
                mapOf(EncodeHintType.MARGIN to 0)
            )
        }.getOrNull()
    }
    Canvas(modifier = modifier) {
        val bits = matrix ?: return@Canvas
        val cols = bits.width.coerceAtLeast(1)
        val quietModules = 4f
        val moduleW = size.width / (cols + quietModules * 2f)
        val startX = quietModules * moduleW
        var runStart = -1
        for (x in 0..cols) {
            val isDark = x < cols && bits.get(x, 0)
            if (isDark && runStart == -1) {
                runStart = x
            } else if (!isDark && runStart != -1) {
                drawRect(
                    color = color,
                    topLeft = Offset(startX + runStart * moduleW, 0f),
                    size = Size((x - runStart) * moduleW + 0.35f, size.height)
                )
                runStart = -1
            }
        }
    }
}

/**
 * Renders full-fidelity [TicketArtwork] at its comfortable design width and scales it down
 * smoothly to fit compact 2-column grid cards without cramping text or distorting barcodes.
 */
@Composable
fun ScaledTicketPreview(
    draft: TicketDraft,
    modifier: Modifier = Modifier,
    virtualWidth: Dp = 336.dp
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val density = LocalDensity.current
        val targetPx = with(density) { maxWidth.toPx() }
        val virtualPx = with(density) { virtualWidth.toPx() }.coerceAtLeast(1f)
        val scale = (targetPx / virtualPx).coerceIn(0.25f, 1.5f)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .layout { measurable, constraints ->
                    val virtualWidthPx = virtualPx.roundToInt()
                    val placeable = measurable.measure(
                        constraints.copy(
                            minWidth = virtualWidthPx,
                            maxWidth = virtualWidthPx,
                            maxHeight = Constraints.Infinity
                        )
                    )
                    val scaledHeight = (placeable.height * scale).roundToInt()
                    layout(constraints.maxWidth, scaledHeight) {
                        placeable.placeRelativeWithLayer(0, 0) {
                            transformOrigin = TransformOrigin(0f, 0f)
                            scaleX = scale
                            scaleY = scale
                        }
                    }
                }
        ) {
            TicketArtwork(draft = draft)
        }
    }
}

/**
 * Real scannable ISO/IEC 18004 QR Code encoding the exact same 12-character alphanumeric ID
 * as the ticket's Code 128 barcode. Remains obscured and blurred until unlocked via device unlock.
 */
@Composable
fun TicketQrStamp(
    serialNumber: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    val isUnlocked = LocalTicketCodesUnlocked.current
    val onUnlock = LocalRequestUnlockTicketCodes.current

    if (!isUnlocked) {
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(6.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            color.copy(alpha = 0.06f),
                            Color.White.copy(alpha = 0.42f),
                            color.copy(alpha = 0.05f)
                        )
                    )
                )
                .then(
                    if (onUnlock != null) {
                        Modifier.clickable(onClick = onUnlock)
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            // Soft frosted dot-mosaic without QR finder squares so no scanner can detect or lock on.
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(3.dp)
                    .blur(4.5.dp)
            ) {
                val grid = 6
                val cell = size.width / grid
                for (r in 0 until grid) {
                    for (c in 0 until grid) {
                        val seed = (r * 11 + c * 7 + r * c * 3) % 10
                        if (seed >= 3) {
                            val dotSize = cell * (0.48f + (seed % 3) * 0.14f)
                            val dotAlpha = 0.14f + (seed % 5) * 0.065f
                            val cx = c * cell + cell / 2f
                            val cy = r * cell + cell / 2f
                            drawRoundRect(
                                color = color.copy(alpha = dotAlpha),
                                topLeft = Offset(cx - dotSize / 2f, cy - dotSize / 2f),
                                size = Size(dotSize, dotSize),
                                cornerRadius = CornerRadius(dotSize * 0.42f, dotSize * 0.42f)
                            )
                        }
                    }
                }
            }
            // Diagonal frosted-glass glaze over the soft mosaic
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.34f),
                            Color.White.copy(alpha = 0.12f),
                            Color.White.copy(alpha = 0.38f)
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(size.width, size.height)
                    )
                )
                val stripeGap = 9.dp.toPx()
                var sx = -size.height
                while (sx < size.width + size.height) {
                    drawLine(
                        color = Color.White.copy(alpha = 0.22f),
                        start = Offset(sx, size.height),
                        end = Offset(sx + size.height, 0f),
                        strokeWidth = 1.8.dp.toPx()
                    )
                    sx += stripeGap
                }
            }
            Surface(
                shape = CircleShape,
                color = color.copy(alpha = 0.82f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.65f)),
                shadowElevation = 2.dp,
                modifier = Modifier.size(19.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = "Unlock QR code with device lock",
                        tint = Color.White,
                        modifier = Modifier.size(10.5.dp)
                    )
                }
            }
        }
        return
    }

    val matrix = remember(serialNumber) {
        val value = extractBarcodeValue(serialNumber)
        runCatching {
            QRCodeWriter().encode(
                value,
                BarcodeFormat.QR_CODE,
                0,
                0,
                mapOf(
                    EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
                    EncodeHintType.MARGIN to 0
                )
            )
        }.getOrNull()
    }
    Canvas(modifier = modifier) {
        val bits = matrix ?: return@Canvas
        val cols = bits.width.coerceAtLeast(1)
        val rows = bits.height.coerceAtLeast(1)
        val cellW = size.width / cols
        val cellH = size.height / rows
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                if (bits.get(c, r)) {
                    drawRect(
                        color = color,
                        topLeft = Offset(c * cellW, r * cellH),
                        size = Size(cellW + 0.35f, cellH + 0.35f)
                    )
                }
            }
        }
    }
}

/** Small hand-drawn four-point sparkle doodle. */
@Composable
fun SparkleDoodle(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val rx = size.width * 0.44f
        val ry = size.height * 0.44f
        val path = Path().apply {
            moveTo(cx, cy - ry)
            quadraticTo(cx, cy, cx + rx, cy)
            quadraticTo(cx, cy, cx, cy + ry)
            quadraticTo(cx, cy, cx - rx, cy)
            quadraticTo(cx, cy, cx, cy - ry)
            close()
        }
        drawPath(path = path, color = color)
    }
}

@Composable
fun PaperGrainOverlay(
    modifier: Modifier = Modifier,
    dotColor: Color = Color(0xFF604A3D).copy(alpha = 0.035f)
) {
    Canvas(modifier = modifier) {
        val step = 28f
        var y = 8f
        var row = 0
        while (y < size.height) {
            var x = if (row % 2 == 0) 6f else 18f
            var col = 0
            while (x < size.width) {
                val r = if ((row + col) % 3 == 0) 1.4f else 0.9f
                drawCircle(color = dotColor, radius = r, center = Offset(x, y))
                x += step
                col++
            }
            y += step
            row++
        }
    }
}

@Composable
fun VintagePrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    testTag: String? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(stiffness = 500f),
        label = "btn_scale"
    )
    Surface(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(color = MaterialTheme.colorScheme.onPrimary),
                onClick = onClick
            ),
        shape = RoundedCornerShape(16.dp),
        color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
fun VintageOutlinedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
    testTag: String? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(stiffness = 500f),
        label = "outline_btn_scale"
    )
    Surface(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick
            ),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier
                .padding(contentPadding)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}
