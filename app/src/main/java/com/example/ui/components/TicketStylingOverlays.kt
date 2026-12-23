package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.PaperTextureStyle
import com.example.model.PhotoFilterStyle
import com.example.model.TicketDraft
import com.example.model.TicketEdgeStyle
import com.example.model.TicketStickerType
import com.example.model.TicketWashiConfig
import com.example.model.WashiPlacement
import com.example.model.WashiTapeStyle
import com.example.ui.theme.CourierPrimeFamily
import kotlin.math.sin
import kotlin.random.Random

/** Provides the active vintage film filter to all TicketPhotoFrame instances inside TicketArtwork. */
val LocalTicketPhotoFilter = compositionLocalOf<PhotoFilterStyle?> { null }

/** Returns a clipping Shape matching the chosen torn/perforated/deckle paper edge style. */
fun ticketEdgeShape(style: TicketEdgeStyle): Shape? = when (style) {
    TicketEdgeStyle.NOTCHED -> null
    TicketEdgeStyle.PERFORATED -> PerforatedAllEdgesShape(holeRadiusDp = 3.5f, spacingDp = 11f)
    TicketEdgeStyle.DECKLE -> DeckleTearEdgeShape(amplitudeDp = 3.2f)
    TicketEdgeStyle.SCALLOPED -> AllEdgeScallopedShape(radiusDp = 4.5f)
    TicketEdgeStyle.PUNCH_STUB -> PunchStubEdgeShape()
}

private class PerforatedAllEdgesShape(
    private val holeRadiusDp: Float,
    private val spacingDp: Float
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val r = holeRadiusDp * density.density
        val step = spacingDp * density.density
        val base = Path().apply { addRect(Rect(Offset.Zero, size)) }
        val holes = Path().apply {
            val topCount = (size.width / step).toInt().coerceAtLeast(6)
            val dx = size.width / topCount
            for (i in 1 until topCount) {
                val cx = i * dx
                addOval(Rect(Offset(cx - r, -r * 0.85f), Size(r * 2f, r * 2f)))
                addOval(Rect(Offset(cx - r, size.height - r * 1.15f), Size(r * 2f, r * 2f)))
            }
            val sideCount = (size.height / step).toInt().coerceAtLeast(4)
            val dy = size.height / sideCount
            for (i in 1 until sideCount) {
                val cy = i * dy
                addOval(Rect(Offset(-r * 0.85f, cy - r), Size(r * 2f, r * 2f)))
                addOval(Rect(Offset(size.width - r * 1.15f, cy - r), Size(r * 2f, r * 2f)))
            }
        }
        return Outline.Generic(Path.combine(PathOperation.Difference, base, holes))
    }
}

private class AllEdgeScallopedShape(
    private val radiusDp: Float
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val r = radiusDp * density.density
        val step = r * 2.9f
        val base = Path().apply { addRect(Rect(Offset.Zero, size)) }
        val holes = Path().apply {
            val cols = (size.width / step).toInt().coerceAtLeast(6)
            val dx = size.width / cols
            for (i in 0..cols) {
                val cx = i * dx
                addOval(Rect(Offset(cx - r, -r * 0.9f), Size(r * 2f, r * 2f)))
                addOval(Rect(Offset(cx - r, size.height - r * 1.1f), Size(r * 2f, r * 2f)))
            }
        }
        return Outline.Generic(Path.combine(PathOperation.Difference, base, holes))
    }
}

private class DeckleTearEdgeShape(
    private val amplitudeDp: Float
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val amp = amplitudeDp * density.density
        val steps = 28
        val path = Path()
        path.moveTo(0f, amp * 0.5f)
        for (i in 1..steps) {
            val t = i.toFloat() / steps
            val wobble = sin(t * 23f) * 0.55f + sin(t * 47f + 1.2f) * 0.45f
            path.lineTo(size.width * t, (amp * 0.55f + wobble * amp * 0.45f).coerceAtLeast(0f))
        }
        for (i in 1..steps) {
            val t = i.toFloat() / steps
            val wobble = sin(t * 19f + 0.7f) * 0.5f + sin(t * 39f) * 0.5f
            path.lineTo((size.width - amp * 0.55f - wobble * amp * 0.45f).coerceAtMost(size.width), size.height * t)
        }
        for (i in steps downTo 0) {
            val t = i.toFloat() / steps
            val wobble = sin(t * 27f + 2.1f) * 0.55f + sin(t * 53f) * 0.45f
            path.lineTo(size.width * t, (size.height - amp * 0.55f - wobble * amp * 0.45f).coerceAtMost(size.height))
        }
        for (i in steps downTo 0) {
            val t = i.toFloat() / steps
            val wobble = sin(t * 21f + 3.0f) * 0.5f + sin(t * 41f) * 0.5f
            path.lineTo((amp * 0.55f + wobble * amp * 0.45f).coerceAtLeast(0f), size.height * t)
        }
        path.close()
        return Outline.Generic(path)
    }
}

private class PunchStubEdgeShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val cRad = 14f * density.density
        val punch = 11f * density.density
        val base = Path().apply {
            addRoundRect(
                RoundRect(
                    rect = Rect(Offset.Zero, size),
                    cornerRadius = CornerRadius(cRad, cRad)
                )
            )
        }
        val cutouts = Path().apply {
            // Classic corner clip + twin side punch notches
            val midY = size.height * 0.5f
            addOval(Rect(Offset(-punch, midY - punch), Size(punch * 2f, punch * 2f)))
            addOval(Rect(Offset(size.width - punch, midY - punch), Size(punch * 2f, punch * 2f)))
            addOval(Rect(Offset(size.width * 0.5f - punch * 0.65f, -punch * 0.72f), Size(punch * 1.3f, punch * 1.3f)))
        }
        return Outline.Generic(Path.combine(PathOperation.Difference, base, cutouts))
    }
}

@Composable
fun PaperTextureOverlay(
    texture: PaperTextureStyle,
    modifier: Modifier = Modifier
) {
    if (texture == PaperTextureStyle.SMOOTH) return
    Canvas(modifier = modifier.fillMaxSize()) {
        when (texture) {
            PaperTextureStyle.SMOOTH -> Unit
            PaperTextureStyle.FIBROUS_KRAFT -> {
                val rng = Random(404)
                val fiberColor = Color(0xFF6B4C33).copy(alpha = 0.08f)
                repeat(95) {
                    val x = rng.nextFloat() * size.width
                    val y = rng.nextFloat() * size.height
                    val len = (5f + rng.nextFloat() * 14f) * density
                    val angle = rng.nextFloat() * 3.14f
                    drawLine(
                        color = fiberColor,
                        start = Offset(x, y),
                        end = Offset(x + kotlin.math.cos(angle) * len, y + sin(angle) * len),
                        strokeWidth = 0.7f * density
                    )
                }
                val speckColor = Color(0xFF4B372B).copy(alpha = 0.06f)
                repeat(120) {
                    drawCircle(
                        color = speckColor,
                        radius = (0.5f + rng.nextFloat() * 1.1f) * density,
                        center = Offset(rng.nextFloat() * size.width, rng.nextFloat() * size.height)
                    )
                }
            }
            PaperTextureStyle.WOVEN_LINEN -> {
                val step = 5f * density
                val lineColor = Color(0xFF6A5745).copy(alpha = 0.055f)
                var y = 0f
                while (y < size.height) {
                    drawLine(lineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 0.6f * density)
                    y += step
                }
                var x = 0f
                while (x < size.width) {
                    drawLine(lineColor.copy(alpha = 0.04f), Offset(x, 0f), Offset(x, size.height), strokeWidth = 0.6f * density)
                    x += step * 1.15f
                }
            }
            PaperTextureStyle.AGED_PARCHMENT -> {
                val rng = Random(919)
                drawRect(Color(0xFFB38B59).copy(alpha = 0.08f))
                repeat(14) {
                    drawCircle(
                        color = Color(0xFF8B6239).copy(alpha = 0.045f),
                        radius = (18f + rng.nextFloat() * 44f) * density,
                        center = Offset(rng.nextFloat() * size.width, rng.nextFloat() * size.height)
                    )
                }
                drawRect(
                    color = Color(0xFF5D4026).copy(alpha = 0.09f),
                    style = Stroke(width = 16f * density)
                )
            }
            PaperTextureStyle.SUBTLE_GRID -> {
                val step = 14f * density
                val gridColor = Color(0xFF4F6478).copy(alpha = 0.075f)
                var x = step
                while (x < size.width) {
                    drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 0.6f * density)
                    x += step
                }
                var y = step
                while (y < size.height) {
                    drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 0.6f * density)
                    y += step
                }
            }
        }
    }
}

@Composable
fun WashiAndStickerOverlay(
    config: TicketWashiConfig,
    modifier: Modifier = Modifier
) {
    if (!config.hasAny) return
    Box(modifier = modifier.fillMaxSize()) {
        val tape = config.tapeStyle
        if (tape != null) {
            when (config.placement) {
                WashiPlacement.TOP_CENTER -> {
                    WashiStrip(
                        style = tape,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .offset(y = (-8).dp)
                            .rotate(-2.5f)
                    )
                }
                WashiPlacement.TOP_CORNERS -> {
                    WashiStrip(
                        style = tape,
                        widthDp = 52f,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .offset(x = (-10).dp, y = (-4).dp)
                            .rotate(-34f)
                    )
                    WashiStrip(
                        style = tape,
                        widthDp = 52f,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 10.dp, y = (-4).dp)
                            .rotate(34f)
                    )
                }
                WashiPlacement.DIAGONAL -> {
                    WashiStrip(
                        style = tape,
                        widthDp = 52f,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .offset(x = (-10).dp, y = (-4).dp)
                            .rotate(-32f)
                    )
                    WashiStrip(
                        style = tape,
                        widthDp = 52f,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = 10.dp, y = 4.dp)
                            .rotate(-32f)
                    )
                }
            }
        }

        if (config.stickerType != TicketStickerType.NONE) {
            val tint = when (config.stickerType) {
                TicketStickerType.PIN -> Color(0xFFA84236)
                TicketStickerType.PRESSED_LEAF -> Color(0xFF496649)
                TicketStickerType.GOLD_STAR -> Color(0xFFC1923D)
                TicketStickerType.HEART_CLIP -> Color(0xFFA84236)
                TicketStickerType.SPARKLE -> Color(0xFF4E3A2D)
                TicketStickerType.NONE -> Color.Transparent
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 8.dp, end = 10.dp)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFFAF6EE).copy(alpha = 0.90f))
                    .border(1.dp, tint.copy(alpha = 0.45f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = config.stickerType.glyph,
                    fontSize = 12.sp,
                    color = tint
                )
            }
        }
    }
}

@Composable
private fun WashiStrip(
    style: WashiTapeStyle,
    modifier: Modifier = Modifier,
    widthDp: Float = 78f
) {
    Canvas(
        modifier = modifier
            .size(width = widthDp.dp, height = 17.dp)
    ) {
        drawRoundRect(
            color = style.baseColor.copy(alpha = 0.86f),
            cornerRadius = CornerRadius(2f * density, 2f * density)
        )
        val stripe = style.stripeColor.copy(alpha = 0.45f)
        when (style) {
            WashiTapeStyle.KRAFT_STRIPE -> {
                var x = -size.height
                while (x < size.width + size.height) {
                    drawLine(
                        color = stripe,
                        start = Offset(x, size.height),
                        end = Offset(x + size.height * 0.9f, 0f),
                        strokeWidth = 2.6f * density
                    )
                    x += 9f * density
                }
            }
            WashiTapeStyle.AIRMAIL_CHEVRON -> {
                var x = 0f
                var toggle = false
                while (x < size.width) {
                    val col = if (toggle) Color(0xFF2D436D).copy(alpha = 0.55f) else stripe
                    drawLine(col, Offset(x, size.height), Offset(x + 7f * density, 0f), strokeWidth = 3.2f * density)
                    x += 12f * density
                    toggle = !toggle
                }
            }
            WashiTapeStyle.ROSE_GINGHAM -> {
                var x = 4f * density
                while (x < size.width) {
                    drawLine(stripe, Offset(x, 0f), Offset(x, size.height), strokeWidth = 2f * density)
                    x += 8f * density
                }
                drawLine(stripe, Offset(0f, size.height * 0.5f), Offset(size.width, size.height * 0.5f), strokeWidth = 2f * density)
            }
            WashiTapeStyle.SAGE_BOTANICAL -> {
                var x = 8f * density
                while (x < size.width - 4f * density) {
                    drawCircle(stripe, radius = 2.3f * density, center = Offset(x, size.height * 0.35f))
                    drawCircle(stripe, radius = 2.0f * density, center = Offset(x + 4f * density, size.height * 0.68f))
                    x += 11f * density
                }
            }
            WashiTapeStyle.ESPRESSO_DOT -> {
                var x = 7f * density
                while (x < size.width - 4f * density) {
                    drawCircle(stripe, radius = 1.9f * density, center = Offset(x, size.height * 0.5f))
                    x += 9f * density
                }
            }
        }
    }
}

@Composable
fun CountdownCornerBadge(
    draft: TicketDraft,
    modifier: Modifier = Modifier
) {
    val label = draft.countdownBadgeText() ?: return
    val isPassed = (draft.daysUntilEvent() ?: 0) < 0
    Surface(
        shape = RoundedCornerShape(7.dp),
        color = if (isPassed) Color(0xFF3B5A45) else Color(0xFFA84236),
        shadowElevation = 2.dp,
        modifier = modifier
            .padding(8.dp)
            .rotate(-3f)
    ) {
        Text(
            text = label,
            fontFamily = CourierPrimeFamily,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            color = Color(0xFFFAF6EE),
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}
