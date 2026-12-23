package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.TicketDraft
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private data class TornShardSpec(
    val xDir: Float,
    val startDelay: Float,
    val burstX: Float,
    val burstY: Float,
    val targetOffsetX: Float,
    val spinDeg: Float,
    val quadrant: Int // 0 = TL, 1 = TR, 2 = BL, 3 = BR
)

private data class RipFiber(
    val ox: Float,
    val oy: Float,
    val vx: Float,
    val vy: Float,
    val size: Float,
    val colorIdx: Int
)

/**
 * Full-screen tactile animation played whenever a user deletes a ticket:
 * 1) Shakes the ticket briefly under tension
 * 2) Rips the ticket into 4 jagged torn paper shards with bursting fibers & haptics
 * 3) Pops up a vintage kraft recycle bin and flips open its lid
 * 4) Arcs and tumbles every torn piece directly into the open bin
 * 5) Bounces the bin, snaps the lid shut, shows a brief 30-day badge, and finishes!
 */
@Composable
fun TicketDeleteAnimationOverlay(
    ticket: TicketDraft,
    onAnimationComplete: () -> Unit,
    modifier: Modifier = Modifier,
    extraTickets: List<TicketDraft> = emptyList(),
    animationKey: Any = ticket.id
) {
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current.density
    val totalCount = 1 + extraTickets.size

    val backdropAlpha = remember(animationKey) { Animatable(0f) }
    val shakePhase = remember(animationKey) { Animatable(0f) }
    val ripProgress = remember(animationKey) { Animatable(0f) }
    val binReveal = remember(animationKey) { Animatable(0f) }
    val lidAngle = remember(animationKey) { Animatable(0f) }
    val throwProgress = remember(animationKey) { Animatable(0f) }
    val binCatchScale = remember(animationKey) { Animatable(1f) }
    val badgeAlpha = remember(animationKey) { Animatable(0f) }
    val fibersProgress = remember(animationKey) { Animatable(0f) }

    val shards = remember {
        listOf(
            TornShardSpec(xDir = -1f, startDelay = 0.00f, burstX = -46f, burstY = -28f, targetOffsetX = -10f, spinDeg = -290f, quadrant = 0),
            TornShardSpec(xDir = 1f, startDelay = 0.06f, burstX = 50f, burstY = -36f, targetOffsetX = 12f, spinDeg = 310f, quadrant = 1),
            TornShardSpec(xDir = -1f, startDelay = 0.12f, burstX = -38f, burstY = 26f, targetOffsetX = -6f, spinDeg = -240f, quadrant = 2),
            TornShardSpec(xDir = 1f, startDelay = 0.18f, burstX = 42f, burstY = 22f, targetOffsetX = 8f, spinDeg = 260f, quadrant = 3)
        )
    }

    val fibers = remember(animationKey) {
        val rng = Random(animationKey.hashCode() + 73)
        List(if (totalCount > 1) 36 else 26) { i ->
            RipFiber(
                ox = (rng.nextFloat() - 0.5f) * 140f,
                oy = (rng.nextFloat() - 0.5f) * 90f,
                vx = (rng.nextFloat() - 0.5f) * 320f,
                vy = -120f - rng.nextFloat() * 190f,
                size = 4f + rng.nextFloat() * 6.5f,
                colorIdx = i % 3
            )
        }
    }

    val soundContext = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(animationKey) {
        // 1. Fade in warm frosted backdrop & bring recycle bin up
        launch { backdropAlpha.animateTo(1f, tween(200)) }
        launch {
            binReveal.animateTo(
                1f,
                spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)
            )
        }

        // 2. Quick nervous tension shake on the ticket
        shakePhase.animateTo(1f, tween(260, easing = LinearEasing))

        // 3. Rip ticket into 4 jagged pieces + open bin lid + burst fibers
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        com.example.ui.audio.TactileSoundEngine.play(
            soundContext,
            com.example.ui.audio.TactileSoundEngine.Cue.PAPER_TEAR
        )
        launch { lidAngle.animateTo(-44f, tween(260, easing = FastOutSlowInEasing)) }
        launch { fibersProgress.animateTo(1f, tween(760, easing = FastOutSlowInEasing)) }
        ripProgress.animateTo(1f, tween(340, easing = FastOutSlowInEasing))

        // 4. Toss all 4 spinning torn pieces along curved arcs into the open bin
        throwProgress.animateTo(1f, tween(680, easing = FastOutSlowInEasing))

        // 5. Catch bounce + close lid + flash "Moved to Recycle Bin · 30 days"
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        com.example.ui.audio.TactileSoundEngine.play(
            soundContext,
            com.example.ui.audio.TactileSoundEngine.Cue.BIN_LID
        )
        launch {
            binCatchScale.animateTo(1.16f, tween(110))
            binCatchScale.animateTo(
                1f,
                spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium)
            )
        }
        launch { lidAngle.animateTo(0f, tween(240, easing = FastOutSlowInEasing)) }
        badgeAlpha.animateTo(1f, tween(180))
        delay(360L)

        // 6. Clean fade out and trigger the soft delete
        backdropAlpha.animateTo(0f, tween(220))
        onAnimationComplete()
    }

    val shakeX = if (shakePhase.value in 0.01f..0.99f) {
        sin(shakePhase.value * PI * 7.0).toFloat() * 7f
    } else 0f

    val theme = ticket.colorTheme

    Box(
        modifier = modifier
            .fillMaxSize()
            .alpha(backdropAlpha.value)
            .background(Color(0xFF2B1D14).copy(alpha = 0.62f)),
        contentAlignment = Alignment.Center
    ) {
        // Paper-fiber confetti burst around tear center
        if (fibersProgress.value in 0.01f..0.99f) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .align(Alignment.Center)
                    .offset(y = (-65).dp)
            ) {
                val t = fibersProgress.value
                val palette = listOf(theme.background, theme.border, theme.accent)
                val cx = size.width / 2f
                val cy = size.height / 2f
                fibers.forEach { f ->
                    val x = cx + f.ox + f.vx * t
                    val y = cy + f.oy + f.vy * t + 260f * t * t
                    val a = (1f - t).coerceIn(0f, 1f)
                    drawRect(
                        color = palette[f.colorIdx].copy(alpha = a),
                        topLeft = Offset(x, y),
                        size = Size(f.size, f.size * 0.68f)
                    )
                }
            }
        }

        // Intact ticket (before rip finishes) OR 4 flying jagged torn shards
        Box(
            modifier = Modifier
                .width(240.dp)
                .height(148.dp)
                .align(Alignment.Center)
                .offset(y = (-85).dp)
        ) {
            if (ripProgress.value < 0.04f) {
                // Show fanned backing tickets behind the top ticket when deleting multiple selected items
                val backing = extraTickets.take(2).reversed()
                backing.forEachIndexed { idx, extra ->
                    val layer = backing.size - idx
                    val rot = if (layer % 2 == 1) -6f else 6f
                    val ox = if (layer % 2 == 1) -12f else 12f
                    val oy = -8f * layer
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .offset { IntOffset(((shakeX * (1f - 0.2f * layer) + ox) * density).roundToInt(), (oy * density).roundToInt()) }
                            .graphicsLayer { rotationZ = rot }
                            .shadow(8.dp, RoundedCornerShape(12.dp))
                    ) {
                        ScaledTicketPreview(
                            draft = extra,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .offset { IntOffset((shakeX * density).roundToInt(), 0) }
                        .shadow(12.dp, RoundedCornerShape(12.dp))
                ) {
                    ScaledTicketPreview(
                        draft = ticket,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (extraTickets.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.error,
                            shadowElevation = 4.dp,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                        ) {
                            Text(
                                text = "$totalCount SELECTED",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            } else {
                // When batch-deleting, rip & toss extra backing shards slightly offset in time
                val extraToAnimate = extraTickets.take(2)
                extraToAnimate.forEachIndexed { extraIdx, extraDraft ->
                    val delayOffset = 0.08f * (extraIdx + 1)
                    val extraThrow = ((throwProgress.value - delayOffset) / (1f - delayOffset)).coerceIn(0f, 1f)
                    val ripT = ripProgress.value
                    val side = if (extraIdx % 2 == 0) -1f else 1f
                    listOf(0, 1).forEach { half ->
                        val hDir = if (half == 0) -1f else 1f
                        val xDp = (hDir * (28f + extraIdx * 10f) * ripT) * (1f - extraThrow) + (side * 8f * extraThrow)
                        val arcLift = -sin(extraThrow * PI).toFloat() * (46f + extraIdx * 12f)
                        val yDp = (-18f * (extraIdx + 1) * ripT) * (1f - extraThrow) + (extraThrow * extraThrow) * 270f + arcLift
                        val scale = (1f - extraThrow * 0.72f).coerceAtLeast(0.22f)
                        val alpha = if (extraThrow > 0.75f) ((1f - extraThrow) / 0.25f).coerceIn(0f, 1f) else 0.92f
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    translationX = xDp * density
                                    translationY = yDp * density
                                    scaleX = scale
                                    scaleY = scale
                                    rotationZ = hDir * 12f * ripT + hDir * (220f + extraIdx * 50f) * extraThrow
                                    this.alpha = alpha
                                    cameraDistance = 14f * density
                                }
                                .clip(jaggedQuadrantShape(if (half == 0) 0 else 3))
                                .background(extraDraft.colorTheme.background)
                        ) {
                            ScaledTicketPreview(draft = extraDraft, modifier = Modifier.fillMaxSize())
                        }
                    }
                }
                shards.forEach { shard ->
                    val localThrow = ((throwProgress.value - shard.startDelay) / (1f - shard.startDelay))
                        .coerceIn(0f, 1f)
                    val ripT = ripProgress.value

                    // Initial pop apart from tear seams + parabolic throw down into the bin mouth
                    val popX = shard.burstX * ripT
                    val popY = shard.burstY * ripT
                    val xDp = popX * (1f - localThrow) + shard.targetOffsetX * localThrow
                    // Parabolic toss arc slightly upwards then straight down ~250dp into the bin
                    val arcLift = -sin(localThrow * PI).toFloat() * 58f
                    val yDp = popY * (1f - localThrow) + (localThrow * localThrow) * 265f + arcLift
                    val scale = (1f - localThrow * 0.68f).coerceAtLeast(0.24f)
                    val alpha = if (localThrow > 0.78f) {
                        ((1f - localThrow) / 0.22f).coerceIn(0f, 1f)
                    } else 1f
                    val rotZ = shard.xDir * 14f * ripT + shard.spinDeg * localThrow
                    val rotX = localThrow * 58f * shard.xDir

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                translationX = xDp * density
                                translationY = yDp * density
                                scaleX = scale
                                scaleY = scale
                                rotationZ = rotZ
                                rotationX = rotX
                                this.alpha = alpha
                                cameraDistance = 14f * density
                            }
                            .clip(jaggedQuadrantShape(shard.quadrant))
                            .background(theme.background)
                    ) {
                        ScaledTicketPreview(
                            draft = ticket,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }

        // Vintage Kraft Recycle Bin at the bottom catching the torn pieces
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = (165f + (1f - binReveal.value) * 90f).dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (badgeAlpha.value > 0.02f) {
                Surface(
                    modifier = Modifier
                        .alpha(badgeAlpha.value)
                        .padding(bottom = 12.dp),
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 6.dp
                ) {
                    Text(
                        text = if (totalCount == 1) {
                            "MOVED TO RECYCLE BIN · 30 DAYS"
                        } else {
                            "$totalCount MOVED TO RECYCLE BIN · 30 DAYS"
                        },
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.9.sp,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }

            VintageAnimatedBin(
                lidAngleDeg = lidAngle.value,
                catchScale = binCatchScale.value,
                modifier = Modifier.size(116.dp)
            )
        }
    }
}

@Composable
private fun VintageAnimatedBin(
    lidAngleDeg: Float,
    catchScale: Float,
    modifier: Modifier = Modifier
) {
    val bodyLight = Color(0xFFB38961)
    val bodyDark = Color(0xFF7B5738)
    val rimColor = Color(0xFF5A3C24)
    val creamLine = Color(0xFFFAF2E6).copy(alpha = 0.45f)

    Canvas(
        modifier = modifier.graphicsLayer {
            val stretch = (catchScale - 1f) * 0.45f
            scaleX = 1f + stretch
            scaleY = 1f - stretch * 0.8f
        }
    ) {
        val w = size.width
        val h = size.height

        // Ground shadow ellipse
        drawOval(
            color = Color.Black.copy(alpha = 0.25f),
            topLeft = Offset(w * 0.14f, h * 0.88f),
            size = Size(w * 0.72f, h * 0.10f)
        )

        // Tapered woven kraft bin body
        val binPath = Path().apply {
            moveTo(w * 0.18f, h * 0.30f)
            lineTo(w * 0.82f, h * 0.30f)
            lineTo(w * 0.74f, h * 0.90f)
            lineTo(w * 0.26f, h * 0.90f)
            close()
        }
        drawPath(binPath, color = bodyLight)
        drawPath(binPath, color = rimColor, style = Stroke(width = 2.4.dp.toPx()))

        // Vertical slat ribs for tactile vintage wastebasket look
        listOf(0.32f, 0.44f, 0.56f, 0.68f).forEach { xf ->
            val topX = w * xf
            val botX = w * (0.26f + (xf - 0.18f) / 0.64f * 0.48f)
            drawLine(
                color = bodyDark.copy(alpha = 0.55f),
                start = Offset(topX, h * 0.36f),
                end = Offset(botX, h * 0.85f),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = creamLine,
                start = Offset(topX + 2f, h * 0.36f),
                end = Offset(botX + 2f, h * 0.85f),
                strokeWidth = 1.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        // Subtle stitched dashed band across center of bin
        drawLine(
            color = creamLine,
            start = Offset(w * 0.22f, h * 0.58f),
            end = Offset(w * 0.78f, h * 0.58f),
            strokeWidth = 1.4.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
        )

        // Hinged lid opening from left pivot
        rotate(degrees = lidAngleDeg, pivot = Offset(w * 0.15f, h * 0.28f)) {
            drawRoundRect(
                color = bodyDark,
                topLeft = Offset(w * 0.14f, h * 0.21f),
                size = Size(w * 0.72f, h * 0.095f),
                cornerRadius = CornerRadius(12f, 12f)
            )
            drawRoundRect(
                color = rimColor,
                topLeft = Offset(w * 0.14f, h * 0.21f),
                size = Size(w * 0.72f, h * 0.095f),
                cornerRadius = CornerRadius(12f, 12f),
                style = Stroke(width = 2.dp.toPx())
            )
            // Small top handle loop
            drawRoundRect(
                color = rimColor,
                topLeft = Offset(w * 0.40f, h * 0.14f),
                size = Size(w * 0.20f, h * 0.08f),
                cornerRadius = CornerRadius(8f, 8f),
                style = Stroke(width = 2.5.dp.toPx())
            )
        }
    }
}

private fun jaggedQuadrantShape(quadrant: Int) = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    val mx = w * 0.50f
    val my = h * 0.50f
    val jag = 9f
    when (quadrant) {
        0 -> { // Top-left jagged piece
            moveTo(0f, 0f)
            lineTo(mx, 0f)
            lineTo(mx + jag, my * 0.35f)
            lineTo(mx - jag, my * 0.65f)
            lineTo(mx, my)
            lineTo(mx * 0.65f, my + jag)
            lineTo(mx * 0.35f, my - jag)
            lineTo(0f, my)
            close()
        }
        1 -> { // Top-right jagged piece
            moveTo(mx, 0f)
            lineTo(w, 0f)
            lineTo(w, my)
            lineTo(mx + (w - mx) * 0.65f, my + jag)
            lineTo(mx + (w - mx) * 0.35f, my - jag)
            lineTo(mx, my)
            lineTo(mx - jag, my * 0.65f)
            lineTo(mx + jag, my * 0.35f)
            close()
        }
        2 -> { // Bottom-left jagged piece
            moveTo(0f, my)
            lineTo(mx * 0.35f, my - jag)
            lineTo(mx * 0.65f, my + jag)
            lineTo(mx, my)
            lineTo(mx + jag, my + (h - my) * 0.35f)
            lineTo(mx - jag, my + (h - my) * 0.68f)
            lineTo(mx, h)
            lineTo(0f, h)
            close()
        }
        else -> { // Bottom-right jagged piece
            moveTo(mx, my)
            lineTo(mx + (w - mx) * 0.35f, my - jag)
            lineTo(mx + (w - mx) * 0.65f, my + jag)
            lineTo(w, my)
            lineTo(w, h)
            lineTo(mx, h)
            lineTo(mx - jag, my + (h - my) * 0.68f)
            lineTo(mx + jag, my + (h - my) * 0.35f)
            close()
        }
    }
}
