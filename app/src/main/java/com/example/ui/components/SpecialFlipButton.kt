package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/**
 * Minimalist animated folded-paper corner curl ("page peel" dog-ear) tucked cleanly at the
 * bottom-right corner of a ticket. Gently breathes to invite a flip without cluttering the artwork.
 */
@Composable
fun TicketCornerPeelButton(
    isFlipped: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "special_flip_button"
) {
    val infiniteTransition = rememberInfiniteTransition(label = "corner_peel_breath")
    val peelBreath by infiniteTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "peel_breath"
    )

    val flipScale by animateFloatAsState(
        targetValue = if (isFlipped) 1.08f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 280f),
        label = "peel_flip_scale"
    )

    val paperLight = Color(0xFFFCF7F0)
    val paperFoldShadow = Color(0xFFD8C6B0)
    val creaseColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.58f)
    val arrowInk = MaterialTheme.colorScheme.primary
    val soundContext = androidx.compose.ui.platform.LocalContext.current

    Box(
        modifier = modifier
            .size(54.dp)
            .testTag(testTag)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false, radius = 28.dp),
                onClick = {
                    com.example.ui.audio.TactileSoundEngine.play(
                        soundContext,
                        com.example.ui.audio.TactileSoundEngine.Cue.PAPER_FLIP
                    )
                    onClick()
                }
            ),
        contentAlignment = Alignment.BottomEnd
    ) {
        Canvas(
            modifier = Modifier
                .size(44.dp)
                .graphicsLayer {
                    scaleX = peelBreath * flipScale
                    scaleY = peelBreath * flipScale
                }
        ) {
            val w = size.width
            val h = size.height
            val fold = w * 0.76f

            // Soft recessed dark shadow triangle beneath the curled corner
            val underShadow = Path().apply {
                moveTo(w, h - fold)
                lineTo(w - fold, h)
                lineTo(w, h)
                close()
            }
            drawPath(
                path = underShadow,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF3E2B1E).copy(alpha = 0.22f),
                        Color(0xFF3E2B1E).copy(alpha = 0.06f)
                    ),
                    start = Offset(w - fold * 0.5f, h - fold * 0.5f),
                    end = Offset(w, h)
                )
            )

            // Raised curled paper flap
            val flap = Path().apply {
                moveTo(w, h - fold)
                lineTo(w - fold, h)
                quadraticTo(w - fold * 0.58f, h - fold * 0.58f, w - fold * 0.14f, h - fold * 0.14f)
                close()
            }
            drawPath(
                path = flap,
                brush = Brush.linearGradient(
                    colors = listOf(paperLight, paperFoldShadow),
                    start = Offset(w - fold * 0.7f, h - fold * 0.7f),
                    end = Offset(w, h)
                )
            )

            // Crisp diagonal crease line
            drawLine(
                color = creaseColor,
                start = Offset(w, h - fold),
                end = Offset(w - fold, h),
                strokeWidth = 1.2.dp.toPx()
            )
            // Subtle bottom-left edge of flap
            drawPath(
                path = Path().apply {
                    moveTo(w, h - fold)
                    lineTo(w - fold * 0.14f, h - fold * 0.14f)
                    lineTo(w - fold, h)
                },
                color = creaseColor.copy(alpha = 0.35f),
                style = Stroke(width = 0.9.dp.toPx())
            )
        }

        // Tiny understated curved flip arrow perched cleanly on the corner fold
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.Undo,
            contentDescription = if (isFlipped) "Flip to front" else "Flip to back",
            tint = arrowInk.copy(alpha = 0.85f),
            modifier = Modifier
                .size(14.dp)
                .offset(x = (-10).dp, y = (-10).dp)
                .graphicsLayer {
                    rotationZ = if (isFlipped) 180f else 0f
                }
        )
    }
}

/**
 * Reusable 3D flippable ticket stage with a minimalist animated folded-paper corner curl
 * on the bottom-right edge (no bulky coin or overlay cluttering the top corners).
 */
@Composable
fun FlippableTicketStage(
    isFlipped: Boolean,
    onToggleFlip: () -> Unit,
    modifier: Modifier = Modifier,
    flipButtonTestTag: String = "special_flip_button",
    frontContent: @Composable () -> Unit,
    backContent: @Composable () -> Unit
) {
    val density = LocalDensity.current.density
    val flipRotation by animateFloatAsState(
        targetValue = if (isFlipped) 180f else 0f,
        animationSpec = spring(
            dampingRatio = 0.8f,
            stiffness = 200f
        ),
        label = "ticket_3d_stage_flip"
    )
    // Subtle desk lift as the card turns over
    val liftScale by animateFloatAsState(
        targetValue = if (flipRotation in 25f..155f) 0.95f else 1f,
        animationSpec = tween(durationMillis = 200),
        label = "ticket_3d_lift"
    )

    Box(
        modifier = modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    rotationY = flipRotation
                    scaleX = liftScale
                    scaleY = liftScale
                    cameraDistance = 14f * density
                },
            contentAlignment = Alignment.Center
        ) {
            // Front stays laid out for clean Bitmap capture
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = if (flipRotation <= 90f) 1f else 0f
                    }
            ) {
                frontContent()
            }

            if (flipRotation > 90f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { rotationY = 180f }
                ) {
                    backContent()
                }
            }
        }

        // Minimalist folded-paper corner curl tucked neatly at the bottom-right
        TicketCornerPeelButton(
            isFlipped = isFlipped,
            onClick = onToggleFlip,
            testTag = flipButtonTestTag,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = (-2).dp, y = (-2).dp)
        )
    }
}
