package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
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
import java.util.Locale
import kotlin.math.abs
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

/** Standard Code 39 patterns (9 elements: alternating bar/space; 'n'=narrow, 'w'=wide). */
private val CODE39_PATTERNS = mapOf(
    '0' to "nnnwwnwnn", '1' to "wnnwnnnnw", '2' to "nnwwnnnnw", '3' to "wnwwnnnnn",
    '4' to "nnnwwnnnw", '5' to "wnnwwnnnn", '6' to "nnwwwnnnn", '7' to "nnnwnnwnw",
    '8' to "wnnwnnwnn", '9' to "nnwwnnwnn", 'A' to "wnnnnwnnw", 'B' to "nnwnnwnnw",
    'C' to "wnwnnwnnn", 'D' to "nnnnwwnnw", 'E' to "wnnnwwnnn", 'F' to "nnwnwwnnn",
    'G' to "nnnnnwwnw", 'H' to "wnnnnwwnn", 'I' to "nnwnnwwnn", 'J' to "nnnnwwwnn",
    'K' to "wnnnnnnww", 'L' to "nnwnnnnww", 'M' to "wnwnnnnwn", 'N' to "nnnnwnnww",
    'O' to "wnnnwnnwn", 'P' to "nnwnwnnwn", 'Q' to "nnnnnnwww", 'R' to "wnnnnnwwn",
    'S' to "nnwnnnwwn", 'T' to "nnnnwnwwn", 'U' to "wwnnnnnnw", 'V' to "nwwnnnnnw",
    'W' to "wwwnnnnnn", 'X' to "nwnnwnnnw", 'Y' to "wwnnwnnnn", 'Z' to "nwwnwnnnn",
    '-' to "nwnnnnwnw", '.' to "wwnnnnwnn", ' ' to "nwwnnnwnn", '*' to "nwnnwnwnn"
)

private val SIX_DIGIT_BARCODE_REGEX = Regex("""\d{6}""")

/** Extracts the unique 6-digit code (or sanitised Code 39 string) encoded inside a ticket barcode. */
internal fun extractBarcodeValue(serialNumber: String): String {
    val match = SIX_DIGIT_BARCODE_REGEX.findAll(serialNumber).lastOrNull()
    if (match != null) return match.value
    val cleaned = serialNumber.uppercase(Locale.US).filter { it in CODE39_PATTERNS && it != '*' }
    return cleaned.take(10).ifBlank { "000000" }
}

/**
 * Real scannable Code 39 barcode encoding the ticket's unique code with standard start/stop
 * guards and quiet zones.
 */
@Composable
fun TicketBarcode(
    serialNumber: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    val encoded = remember(serialNumber) {
        val value = extractBarcodeValue(serialNumber)
        "*$value*"
    }
    Canvas(modifier = modifier) {
        val wideRatio = 2.4f
        val quietUnits = 4f
        val interCharUnits = 1f
        // Compute total width in narrow-module units
        var totalUnits = quietUnits * 2f
        encoded.forEachIndexed { idx, ch ->
            val pattern = CODE39_PATTERNS[ch] ?: CODE39_PATTERNS['0']!!
            for (c in pattern) {
                totalUnits += if (c == 'w') wideRatio else 1f
            }
            if (idx != encoded.lastIndex) {
                totalUnits += interCharUnits
            }
        }
        val unitW = size.width / totalUnits
        var x = quietUnits * unitW
        encoded.forEachIndexed { idx, ch ->
            val pattern = CODE39_PATTERNS[ch] ?: CODE39_PATTERNS['0']!!
            pattern.forEachIndexed { elIdx, el ->
                val elW = (if (el == 'w') wideRatio else 1f) * unitW
                if (elIdx % 2 == 0) {
                    drawRect(
                        color = color,
                        topLeft = Offset(x, 0f),
                        size = Size(elW.coerceAtLeast(1f), size.height)
                    )
                }
                x += elW
            }
            if (idx != encoded.lastIndex) {
                x += interCharUnits * unitW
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

/** Decorative vintage QR stamp derived deterministically from the serial number. */
@Composable
fun TicketQrStamp(
    serialNumber: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val grid = 9
        val cell = size.width / grid
        val seed = serialNumber.hashCode()

        // Corner finder frames
        fun drawFinder(col: Int, row: Int) {
            drawRect(
                color = color,
                topLeft = Offset(col * cell, row * cell),
                size = Size(cell * 3, cell * 3),
                style = Stroke(width = cell * 0.45f)
            )
            drawRect(
                color = color,
                topLeft = Offset((col + 0.9f) * cell, (row + 0.9f) * cell),
                size = Size(cell * 1.2f, cell * 1.2f)
            )
        }
        drawFinder(0, 0)
        drawFinder(grid - 3, 0)
        drawFinder(0, grid - 3)

        for (r in 0 until grid) {
            for (c in 0 until grid) {
                val inTopLeft = r < 3 && c < 3
                val inTopRight = r < 3 && c >= grid - 3
                val inBottomLeft = r >= grid - 3 && c < 3
                if (inTopLeft || inTopRight || inBottomLeft) continue
                val h = abs((seed * 19 + r * 37 + c * 53))
                if (h % 2 == 0) {
                    drawRect(
                        color = color,
                        topLeft = Offset(c * cell + cell * 0.1f, r * cell + cell * 0.1f),
                        size = Size(cell * 0.8f, cell * 0.8f)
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
