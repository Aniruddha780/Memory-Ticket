package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FlipCameraAndroid
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Signature tactile brass-and-kraft coin flip medallion positioned on the ticket edge.
 * Features a slow-orbiting dashed ring, subtle breathing elevation, and a 3D coin turn on flip.
 */
@Composable
fun SpecialFlipMedallion(
    isFlipped: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "special_flip_button"
) {
    val density = LocalDensity.current.density
    val infiniteTransition = rememberInfiniteTransition(label = "flip_medallion_orbit")
    val orbitAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 14000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbit_ring"
    )
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "medallion_pulse"
    )

    val coinSpin by animateFloatAsState(
        targetValue = if (isFlipped) 180f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "coin_spin"
    )

    val accentRingColor = MaterialTheme.colorScheme.primary
    val warmGold = Color(0xFFC8A06E)
    val deepKraft = Color(0xFF5A3F2B)
    val creamInk = Color(0xFFFAF4EB)

    Box(
        modifier = modifier
            .size(56.dp)
            .testTag(testTag)
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false, radius = 32.dp),
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        // Rotating dashed vintage stamp halo
        Canvas(
            modifier = Modifier
                .size(54.dp)
                .graphicsLayer {
                    rotationZ = orbitAngle
                    scaleX = pulseScale
                    scaleY = pulseScale
                }
        ) {
            drawCircle(
                color = warmGold.copy(alpha = 0.65f),
                style = Stroke(
                    width = 1.6.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 7f), 0f)
                )
            )
        }

        // Tactile 3D-spinning brass/kraft medallion button
        Surface(
            modifier = Modifier
                .size(46.dp)
                .shadow(elevation = 6.dp, shape = CircleShape)
                .graphicsLayer {
                    rotationY = coinSpin
                    cameraDistance = 12f * density
                },
            shape = CircleShape,
            color = if (isFlipped) deepKraft else accentRingColor,
            border = BorderStroke(1.8.dp, warmGold.copy(alpha = 0.9f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = if (isFlipped) {
                                listOf(Color(0xFF705038), Color(0xFF473020))
                            } else {
                                listOf(Color(0xFF8C674A), deepKraft)
                            }
                        )
                    )
                    .graphicsLayer {
                        if (coinSpin > 90f) rotationY = 180f
                    },
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = isFlipped,
                    transitionSpec = {
                        (fadeIn(tween(180)) + scaleIn(initialScale = 0.8f)) togetherWith
                            (fadeOut(tween(120)) + scaleOut(targetScale = 0.8f))
                    },
                    label = "flip_icon_label"
                ) { backVisible ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = if (backVisible) Icons.Outlined.Replay else Icons.Outlined.FlipCameraAndroid,
                            contentDescription = if (backVisible) "Flip to front" else "Flip to back",
                            tint = creamInk,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (backVisible) "FRONT" else "BACK",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 6.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.6.sp,
                            color = creamInk
                        )
                    }
                }
            }
        }
    }
}

/**
 * Reusable 3D flippable ticket stage with the signature edge-mounted Flip Medallion.
 * Keeps the front view mounted when flipped so export capture always succeeds.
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
            dampingRatio = 0.78f,
            stiffness = 190f
        ),
        label = "ticket_3d_stage_flip"
    )
    // Subtle physical lift off the desk as the card turns over
    val liftScale by animateFloatAsState(
        targetValue = if (flipRotation in 25f..155f) 0.94f else 1f,
        animationSpec = tween(durationMillis = 220),
        label = "ticket_3d_lift"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 12.dp, end = 6.dp)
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

        // Signature Flip Medallion floating on the top-right ticket corner
        SpecialFlipMedallion(
            isFlipped = isFlipped,
            onClick = onToggleFlip,
            testTag = flipButtonTestTag,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 6.dp, y = (-14).dp)
        )
    }
}
