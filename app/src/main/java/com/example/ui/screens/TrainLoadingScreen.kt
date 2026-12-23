package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.PaperGrainOverlay
import com.example.ui.components.drawHorizontalRailwayTrack
import com.example.ui.components.drawIndianSteamTrain
import com.example.ui.theme.CourierPrimeFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Opening app loading screen featuring a heritage Indian Railways steam engine
 * running along a broad-gauge track as the live loading progress bar.
 */
@Composable
fun TrainLoadingScreen(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progress = remember { Animatable(0f) }
    val steamPhase = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        val steamJob = launch {
            while (true) {
                steamPhase.snapTo(0f)
                steamPhase.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 1200, easing = LinearEasing)
                )
            }
        }
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 2200, easing = FastOutSlowInEasing)
        )
        delay(220L)
        steamJob.cancel()
        onFinished()
    }

    val p = progress.value
    val percent = (p * 100f).toInt().coerceIn(0, 100)
    val statusText = when {
        p < 0.35f -> "LIGHTING THE BOILER…"
        p < 0.72f -> "COLLECTING YOUR TICKETS…"
        p < 0.98f -> "PULLING INTO PLATFORM…"
        else -> "ALL ABOARD!"
    }

    val onBgColor = MaterialTheme.colorScheme.onBackground
    val trackAccent = Color(0xFFB83227)
    val brassColor = Color(0xFFD9A441)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("train_loading_screen"),
        contentAlignment = Alignment.Center
    ) {
        PaperGrainOverlay(
            modifier = Modifier.fillMaxSize(),
            dotColor = onBgColor.copy(alpha = 0.035f)
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = Color(0xFFF2C144),
                border = BorderStroke(1.5.dp, Color(0xFF1E1A16)),
                shadowElevation = 2.dp
            ) {
                Text(
                    text = "HERITAGE EXPRESS",
                    fontFamily = CourierPrimeFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.4.sp,
                    color = Color(0xFF1B1612),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }

            Spacer(Modifier.height(14.dp))

            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.displaySmall,
                color = onBgColor,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(6.dp))

            Text(
                text = "Boarding your memories",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(32.dp))

            // Steam train running across the railway track loading bar
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 18.dp, bottom = 14.dp)
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(132.dp)
                            .clip(RoundedCornerShape(12.dp))
                    ) {
                        val w = size.width
                        val h = size.height
                        val railY = h * 0.80f
                        val trackStartX = 14.dp.toPx()
                        val trackEndX = w - 14.dp.toPx()
                        val trackLen = (trackEndX - trackStartX).coerceAtLeast(1f)

                        // Warm subtle horizon wash behind the moving locomotive
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color(0xFFF3DFBE).copy(alpha = 0.25f),
                                    Color(0xFFE7C79B).copy(alpha = 0.38f)
                                ),
                                startY = 0f,
                                endY = railY + 8.dp.toPx()
                            ),
                            size = Size(w, railY + 10.dp.toPx())
                        )

                        // Unfilled broad-gauge track spanning the full loading bar
                        drawHorizontalRailwayTrack(
                            railY = railY,
                            width = w,
                            ballastColor = onBgColor.copy(alpha = 0.10f)
                        )

                        // Train front rides smoothly from left edge to right end of track bar
                        val trainScale = 0.62f * density
                        val trainFrontX = trackStartX + trackLen * p
                        val progressX = trainFrontX.coerceIn(trackStartX, trackEndX)

                        // Filled crimson + brass progress rail trail directly behind the engine
                        drawLine(
                            color = trackAccent,
                            start = Offset(trackStartX, railY + 1.5.dp.toPx()),
                            end = Offset(progressX, railY + 1.5.dp.toPx()),
                            strokeWidth = 4.6.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = brassColor,
                            start = Offset(trackStartX, railY - 0.1.dp.toPx()),
                            end = Offset(progressX, railY - 0.1.dp.toPx()),
                            strokeWidth = 1.6.dp.toPx(),
                            cap = StrokeCap.Round
                        )

                        // Station milestone ticks on the loading rail
                        listOf(0f, 0.5f, 1f).forEach { frac ->
                            val mx = trackStartX + trackLen * frac
                            val reached = p >= frac
                            drawCircle(
                                color = if (reached) trackAccent else Color(0xFF8C7B6B),
                                radius = 4.dp.toPx(),
                                center = Offset(mx, railY + 1.5.dp.toPx())
                            )
                            drawCircle(
                                color = if (reached) Color(0xFFF2C144) else Color(0xFFEAE3DA),
                                radius = 2.dp.toPx(),
                                center = Offset(mx, railY + 1.5.dp.toPx())
                            )
                        }

                        // The steam locomotive + tender driving the progress bar
                        drawIndianSteamTrain(
                            frontX = trainFrontX,
                            railY = railY,
                            travelPx = trainFrontX * 1.35f,
                            steamPhase = steamPhase.value,
                            scale = trainScale
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = statusText,
                            fontFamily = CourierPrimeFamily,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "$percent%",
                            fontFamily = CourierPrimeFamily,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = trackAccent
                        )
                    }
                }
            }
        }
    }
}
