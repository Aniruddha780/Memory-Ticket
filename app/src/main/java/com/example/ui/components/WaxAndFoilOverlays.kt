package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.DoodleSerializer
import com.example.model.FoilBorderStyle
import com.example.model.TicketMoodTag
import com.example.model.WaxSealColor
import com.example.model.WaxSealEmblem
import com.example.ui.theme.CourierPrimeFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Metallic embossed foil double-frame sheen rendered just inside the ticket edge clip.
 */
@Composable
fun FoilBorderOverlay(
    style: FoilBorderStyle,
    modifier: Modifier = Modifier
) {
    if (style == FoilBorderStyle.NONE) return
    Canvas(modifier = modifier) {
        val brush = Brush.linearGradient(
            colors = listOf(
                style.startColor,
                style.midColor,
                style.endColor,
                style.midColor.copy(alpha = 0.85f),
                style.startColor
            ),
            start = Offset(0f, 0f),
            end = Offset(size.width, size.height)
        )
        val outerInset = 4.dp.toPx()
        val innerInset = 9.dp.toPx()
        val outerRadius = 14.dp.toPx()
        val innerRadius = 10.dp.toPx()
        drawRoundRect(
            brush = brush,
            topLeft = Offset(outerInset, outerInset),
            size = Size(size.width - outerInset * 2f, size.height - outerInset * 2f),
            cornerRadius = CornerRadius(outerRadius, outerRadius),
            style = Stroke(width = 2.6.dp.toPx())
        )
        drawRoundRect(
            brush = brush,
            topLeft = Offset(innerInset, innerInset),
            size = Size(size.width - innerInset * 2f, size.height - innerInset * 2f),
            cornerRadius = CornerRadius(innerRadius, innerRadius),
            style = Stroke(width = 0.9.dp.toPx()),
            alpha = 0.72f
        )
    }
}

/**
 * Organic scalloped wax seal with bevelled inner ring, specular highlight, and stamped emblem.
 */
@Composable
fun WaxSealStamp(
    color: WaxSealColor,
    emblem: WaxSealEmblem,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    initialChar: String = "A",
    rotationDeg: Float = -8f
) {
    if (color == WaxSealColor.NONE) return
    val glyph = if (emblem == WaxSealEmblem.INITIAL) {
        initialChar.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "A"
    } else {
        emblem.glyph
    }

    Box(
        modifier = modifier
            .size(size)
            .rotate(rotationDeg),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f
            val baseR = minOf(cx, cy) * 0.92f
            val path = Path()
            val lobes = 12
            val steps = 96
            for (i in 0..steps) {
                val theta = (i.toFloat() / steps) * 2f * PI.toFloat()
                val wobble = 1f + 0.085f * sin(theta * lobes) + 0.045f * cos(theta * 5f + 0.8f)
                val r = baseR * wobble
                val px = cx + r * cos(theta)
                val py = cy + r * sin(theta)
                if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            path.close()

            // Soft drop shadow beneath the poured wax
            drawCircle(
                color = Color.Black.copy(alpha = 0.24f),
                radius = baseR * 0.98f,
                center = Offset(cx + 1.5.dp.toPx(), cy + 2.5.dp.toPx())
            )
            // Outer scalloped wax body
            drawPath(
                path = path,
                brush = Brush.radialGradient(
                    colors = listOf(color.highlight, color.primary, color.rim),
                    center = Offset(cx - baseR * 0.28f, cy - baseR * 0.28f),
                    radius = baseR * 1.45f
                )
            )
            // Bevelled inner rim depression
            drawCircle(
                color = color.rim.copy(alpha = 0.78f),
                radius = baseR * 0.68f,
                center = Offset(cx, cy),
                style = Stroke(width = 2.dp.toPx())
            )
            drawCircle(
                color = color.highlight.copy(alpha = 0.34f),
                radius = baseR * 0.62f,
                center = Offset(cx - 0.8.dp.toPx(), cy - 0.8.dp.toPx()),
                style = Stroke(width = 1.dp.toPx())
            )
        }
        Text(
            text = glyph,
            color = Color(0xFFFFF4DE).copy(alpha = 0.90f),
            fontSize = (size.value * 0.34f).sp,
            fontWeight = FontWeight.Bold
        )
    }
}

/**
 * Compact vintage ink mood badge pill.
 */
@Composable
fun MoodTagPill(
    mood: TicketMoodTag,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    if (mood == TicketMoodTag.NONE) return
    Surface(
        shape = RoundedCornerShape(50),
        color = Color(0xFFFAF6F0).copy(alpha = 0.92f),
        border = BorderStroke(1.dp, mood.color.copy(alpha = 0.65f)),
        shadowElevation = 2.dp,
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = if (compact) 6.dp else 8.dp, vertical = 3.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(mood.color)
            )
            if (!compact) {
                Spacer(Modifier.width(4.dp))
                Text(
                    text = mood.label.uppercase(),
                    fontFamily = CourierPrimeFamily,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                    color = mood.color
                )
            }
        }
    }
}

/**
 * Renders normalized freehand ink doodle strokes on the back of a ticket.
 */
@Composable
fun DoodleOverlay(
    doodlesSerialized: String,
    modifier: Modifier = Modifier
) {
    val strokes = remember(doodlesSerialized) { DoodleSerializer.deserialize(doodlesSerialized) }
    if (strokes.isEmpty()) return
    Canvas(modifier = modifier) {
        strokes.forEach { stroke ->
            if (stroke.points.size >= 2) {
                val path = Path().apply {
                    val first = stroke.points.first()
                    moveTo(first.first * size.width, first.second * size.height)
                    for (i in 1 until stroke.points.size) {
                        val pt = stroke.points[i]
                        lineTo(pt.first * size.width, pt.second * size.height)
                    }
                }
                drawPath(
                    path = path,
                    color = stroke.color.copy(alpha = 0.88f),
                    style = Stroke(
                        width = stroke.widthDp.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }
        }
    }
}
