package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Train
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CourierPrimeFamily
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Vintage Indian Railways WP-heritage steam locomotive crossing footer.
 * Connects seamlessly to the bottom of the vertical zigzag rail line, drops its
 * semaphore signal green, and chugs across the horizontal track with rotating
 * spoked crimson wheels, pumping coupling/piston rods, a glowing headlight beam,
 * and billowing animated steam plumes.
 */
@Composable
fun IndianSteamTrainFooter(
    isVisibleAtBottom: Boolean,
    stationSubtitle: String,
    isExternalTrainActive: Boolean = false,
    onTriggerExpress: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    // Fallback local horizontal run only used when no external zigzag runner is supplied
    val progress = remember { Animatable(0f) }
    var runTrigger by remember { mutableIntStateOf(0) }
    var hasAutoPlayedForCurrentVisit by remember { androidx.compose.runtime.mutableStateOf(false) }
    val steamClock = remember { Animatable(0f) }

    val triggerRun: () -> Unit = {
        if (onTriggerExpress != null) {
            onTriggerExpress()
        } else {
            runTrigger++
        }
    }

    LaunchedEffect(isVisibleAtBottom, onTriggerExpress != null) {
        if (onTriggerExpress != null) return@LaunchedEffect
        if (isVisibleAtBottom && !hasAutoPlayedForCurrentVisit) {
            hasAutoPlayedForCurrentVisit = true
            runTrigger++
        } else if (!isVisibleAtBottom) {
            hasAutoPlayedForCurrentVisit = false
        }
    }

    LaunchedEffect(runTrigger) {
        if (runTrigger == 0 || onTriggerExpress != null) return@LaunchedEffect
        progress.snapTo(0f)
        delay(120L)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 5600, easing = LinearEasing)
        )
    }

    LaunchedEffect(isVisibleAtBottom, onTriggerExpress != null) {
        if (!isVisibleAtBottom || onTriggerExpress != null) return@LaunchedEffect
        while (true) {
            steamClock.snapTo(0f)
            steamClock.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1600, easing = LinearEasing)
            )
        }
    }

    val isTrainActive = if (onTriggerExpress != null) {
        isExternalTrainActive
    } else {
        progress.value in 0.001f..0.999f
    }
    val onBgColor = MaterialTheme.colorScheme.onBackground
    val bgTint = MaterialTheme.colorScheme.surfaceVariant

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("memories_steam_train_footer")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
                .clickable(onClick = triggerRun)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
            ) {
                val w = size.width
                val h = size.height
                val railY = h * 0.80f
                val centerX = w * 0.50f

                // 1. Subtle warm Indian twilight sky arch behind the track
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color(0xFFF3DFBE).copy(alpha = 0.28f),
                            Color(0xFFE7C79B).copy(alpha = 0.42f),
                            Color(0xFFB39B84).copy(alpha = 0.20f)
                        ),
                        startY = 0f,
                        endY = railY + 12.dp.toPx()
                    ),
                    size = Size(w, railY + 16.dp.toPx())
                )

                // Soft distant hills silhouette
                val hillPath = Path().apply {
                    moveTo(0f, railY)
                    cubicTo(w * 0.14f, railY - 38.dp.toPx(), w * 0.28f, railY - 12.dp.toPx(), w * 0.45f, railY - 32.dp.toPx())
                    cubicTo(w * 0.65f, railY - 56.dp.toPx(), w * 0.82f, railY - 18.dp.toPx(), w, railY - 28.dp.toPx())
                    lineTo(w, railY)
                    close()
                }
                drawPath(hillPath, color = Color(0xFFA98C72).copy(alpha = 0.18f))

                // 2. Seamless vertical rail connector curving down into the horizontal line
                drawVerticalToHorizontalJunction(
                    centerX = centerX,
                    railY = railY
                )

                // 3. Vintage Semaphore Signal Post on the right side
                val signalX = w * 0.88f
                val isGreen = isTrainActive
                drawSemaphoreSignal(
                    baseX = signalX,
                    railY = railY,
                    isProceed = isGreen
                )

                // 4. Horizontal Indian Railways Broad-Gauge Track
                drawHorizontalRailwayTrack(railY = railY, width = w, ballastColor = onBgColor.copy(alpha = 0.11f))

                // 5. Classic Indian Railways yellow junction platform board (behind the train)
                drawJunctionBoard(
                    centerX = centerX,
                    railY = railY
                )

                // 6. Fallback local horizontal train (disabled when external zigzag rail runner drives it)
                if (onTriggerExpress == null && progress.value > 0f && progress.value < 1f) {
                    val scalePx = 1.dp.toPx()
                    val totalTrainLen = 258f * scalePx
                    val travelStart = -totalTrainLen - 24f * scalePx
                    val travelEnd = w + 36f * scalePx
                    val trainFrontX = travelStart + (travelEnd - travelStart) * progress.value + totalTrainLen
                    drawIndianSteamTrain(
                        frontX = trainFrontX,
                        railY = railY,
                        travelPx = trainFrontX - travelStart,
                        steamPhase = steamClock.value,
                        scale = scalePx
                    )
                }
            }

            // Friendly vintage station board text centered on the yellow Indian Railways sign
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 56.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = Color(0xFFF2C144),
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .border(2.dp, Color(0xFF1E1A16), RoundedCornerShape(4.dp))
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "MEMORIES JN.",
                            fontFamily = CourierPrimeFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1B1612),
                            letterSpacing = 1.2.sp
                        )
                        Text(
                            text = stationSubtitle,
                            fontFamily = CourierPrimeFamily,
                            fontSize = 8.sp,
                            color = Color(0xFF3E3125),
                            letterSpacing = 0.6.sp
                        )
                    }
                }
            }
        }

        // Discreet replay button so the user can whistle & run the Indian steam engine anytime
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = bgTint.copy(alpha = 0.85f),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(50))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(50))
                    .clickable(onClick = triggerRun)
                    .testTag("replay_steam_train_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Train,
                        contentDescription = "Run steam train",
                        tint = Color(0xFFB83227),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isTrainActive) "Steam Express Passing…" else "Run Steam Express",
                        fontFamily = CourierPrimeFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        letterSpacing = 0.4.sp
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawVerticalToHorizontalJunction(
    centerX: Float,
    railY: Float
) {
    val sleeperColor = Color(0xFF6A4E3A)
    val railColor = Color(0xFF474340)
    val curveStartY = 0f
    val curveEndY = railY - 2.dp.toPx()

    // Subtle feeder spur descending from the last zigzag row into the station line
    var y = curveStartY + 4.dp.toPx()
    while (y < curveEndY - 8.dp.toPx()) {
        drawLine(
            color = sleeperColor.copy(alpha = 0.72f),
            start = Offset(centerX - 7.dp.toPx(), y),
            end = Offset(centerX + 7.dp.toPx(), y),
            strokeWidth = 2.6.dp.toPx(),
            cap = StrokeCap.Round
        )
        y += 11.dp.toPx()
    }
    drawLine(
        color = railColor,
        start = Offset(centerX - 4.6.dp.toPx(), curveStartY),
        end = Offset(centerX - 4.6.dp.toPx(), curveEndY),
        strokeWidth = 2.dp.toPx()
    )
    drawLine(
        color = railColor,
        start = Offset(centerX + 4.6.dp.toPx(), curveStartY),
        end = Offset(centerX + 4.6.dp.toPx(), curveEndY),
        strokeWidth = 2.dp.toPx()
    )
    // Gentle curved frog switch bars where vertical meets main horizontal line
    val leftSwitch = Path().apply {
        moveTo(centerX - 4.6.dp.toPx(), railY - 28.dp.toPx())
        quadraticTo(centerX - 4.6.dp.toPx(), railY, centerX - 38.dp.toPx(), railY)
    }
    val rightSwitch = Path().apply {
        moveTo(centerX + 4.6.dp.toPx(), railY - 28.dp.toPx())
        quadraticTo(centerX + 4.6.dp.toPx(), railY, centerX + 38.dp.toPx(), railY)
    }
    drawPath(leftSwitch, color = railColor.copy(alpha = 0.65f), style = Stroke(width = 1.6.dp.toPx()))
    drawPath(rightSwitch, color = railColor.copy(alpha = 0.65f), style = Stroke(width = 1.6.dp.toPx()))
}

private fun DrawScope.drawJunctionBoard(
    centerX: Float,
    railY: Float
) {
    val postColor = Color(0xFF2B2420)
    val postTopY = 82.dp.toPx()
    drawLine(
        color = postColor,
        start = Offset(centerX - 46.dp.toPx(), postTopY),
        end = Offset(centerX - 46.dp.toPx(), railY + 2.dp.toPx()),
        strokeWidth = 3.2.dp.toPx(),
        cap = StrokeCap.Round
    )
    drawLine(
        color = postColor,
        start = Offset(centerX + 46.dp.toPx(), postTopY),
        end = Offset(centerX + 46.dp.toPx(), railY + 2.dp.toPx()),
        strokeWidth = 3.2.dp.toPx(),
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawSemaphoreSignal(
    baseX: Float,
    railY: Float,
    isProceed: Boolean
) {
    val mastTopY = railY - 94.dp.toPx()
    // Iron lattice mast
    drawLine(
        color = Color(0xFF3E3A36),
        start = Offset(baseX, mastTopY),
        end = Offset(baseX, railY + 2.dp.toPx()),
        strokeWidth = 3.6.dp.toPx(),
        cap = StrokeCap.Round
    )
    // Finial ball on top
    drawCircle(
        color = Color(0xFF2B2622),
        radius = 3.4.dp.toPx(),
        center = Offset(baseX, mastTopY - 2.dp.toPx())
    )
    // Semaphore arm rotates down to green when train passes
    val armPivot = Offset(baseX, mastTopY + 14.dp.toPx())
    val armAngle = if (isProceed) 32f else 0f
    rotate(degrees = armAngle, pivot = armPivot) {
        drawRoundRect(
            color = if (isProceed) Color(0xFF2E7D32) else Color(0xFFB83227),
            topLeft = Offset(armPivot.x - 24.dp.toPx(), armPivot.y - 3.6.dp.toPx()),
            size = Size(26.dp.toPx(), 7.2.dp.toPx()),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
        )
        drawLine(
            color = Color(0xFFF6F1E7),
            start = Offset(armPivot.x - 16.dp.toPx(), armPivot.y - 3.4.dp.toPx()),
            end = Offset(armPivot.x - 16.dp.toPx(), armPivot.y + 3.4.dp.toPx()),
            strokeWidth = 2.6.dp.toPx()
        )
    }
    // Glowing signal lamp
    drawCircle(
        color = if (isProceed) Color(0xFF4CAF50) else Color(0xFFE53935),
        radius = 4.2.dp.toPx(),
        center = Offset(baseX + 2.dp.toPx(), armPivot.y + 2.dp.toPx())
    )
    drawCircle(
        color = (if (isProceed) Color(0xFF66BB6A) else Color(0xFFFF5252)).copy(alpha = 0.28f),
        radius = 9.dp.toPx(),
        center = Offset(baseX + 2.dp.toPx(), armPivot.y + 2.dp.toPx())
    )
}

internal fun DrawScope.drawHorizontalRailwayTrack(
    railY: Float,
    width: Float,
    ballastColor: Color
) {
    // Crushed stone embankment bed
    drawRect(
        color = ballastColor,
        topLeft = Offset(0f, railY + 2.dp.toPx()),
        size = Size(width, 13.dp.toPx())
    )
    // Wooden cross-sleepers
    val spacing = 12.dp.toPx()
    var x = 0f
    while (x <= width + spacing) {
        drawRoundRect(
            color = Color(0xFF5D4332),
            topLeft = Offset(x, railY + 1.8.dp.toPx()),
            size = Size(5.6.dp.toPx(), 9.dp.toPx()),
            cornerRadius = CornerRadius(1.2.dp.toPx(), 1.2.dp.toPx())
        )
        drawLine(
            color = Color(0xFF8C6B53).copy(alpha = 0.6f),
            start = Offset(x + 1.dp.toPx(), railY + 2.6.dp.toPx()),
            end = Offset(x + 4.6.dp.toPx(), railY + 2.6.dp.toPx()),
            strokeWidth = 1.dp.toPx()
        )
        x += spacing
    }
    // Lower flange & bright top running rail
    drawLine(
        color = Color(0xFF3E3A36),
        start = Offset(0f, railY + 1.5.dp.toPx()),
        end = Offset(width, railY + 1.5.dp.toPx()),
        strokeWidth = 4.2.dp.toPx()
    )
    drawLine(
        color = Color(0xFFB9B2A8),
        start = Offset(0f, railY - 0.1.dp.toPx()),
        end = Offset(width, railY - 0.1.dp.toPx()),
        strokeWidth = 1.3.dp.toPx()
    )
}

/**
 * Draws a heritage Indian Railways WP-style steam locomotive and coupled coal tender
 * facing RIGHT, with rolling spoked crimson wheels, reciprocating piston & coupling rods,
 * golden brass domes, bullet nose star, warm headlight cone, and billowing steam clouds.
 */
internal fun DrawScope.drawIndianSteamTrain(
    frontX: Float,
    railY: Float,
    travelPx: Float,
    steamPhase: Float,
    scale: Float
) {
    val s = scale
    val charcoal = Color(0xFF1D1E22)
    val smokeboxGray = Color(0xFF34383F)
    val heritageCrimson = Color(0xFFB83227)
    val creamStripe = Color(0xFFF3E2B8)
    val brass = Color(0xFFD9A441)
    val brassHighlight = Color(0xFFF4D58D)
    val steel = Color(0xFF9EA3A9)
    val warmWindow = Color(0xFFFFD573)

    // Subtle heavy steam engine vertical chug bounce synchronized with wheel rotation
    val mainWheelR = 14.5f * s
    val mainWheelAngleRad = travelPx / mainWheelR
    val chugBounceY = sin(mainWheelAngleRad * 2f) * 0.9f * s

    // Key horizontal coordinates (measured backward from frontX)
    val engineFrontX = frontX
    val chimneyX = engineFrontX - 31f * s
    val chimneyTopY = railY - 76f * s + chugBounceY
    val cylinderX = engineFrontX - 32f * s
    val cylinderY = railY - 19f * s + chugBounceY

    // Ground contact shadow beneath train
    drawOval(
        color = Color.Black.copy(alpha = 0.22f),
        topLeft = Offset(engineFrontX - 256f * s, railY - 2f * s),
        size = Size(254f * s, 7f * s)
    )

    // --- 1. BILLOWING ANIMATED STEAM PLUME (drawn behind chimney rim so it pours out cleanly) ---
    drawSteamPlume(
        originX = chimneyX,
        originY = chimneyTopY,
        phase = steamPhase,
        driftBack = true,
        isCylinder = false,
        scale = s
    )

    // Low cylinder steam exhaust puffs
    drawSteamPlume(
        originX = cylinderX - 4f * s,
        originY = railY - 8f * s,
        phase = (steamPhase + 0.35f) % 1f,
        driftBack = true,
        isCylinder = true,
        scale = s
    )

    // --- 2. WARM HEADLIGHT BEAM CONE ---
    val lampCenter = Offset(engineFrontX - 2f * s, railY - 46f * s + chugBounceY)
    val beamPath = Path().apply {
        moveTo(lampCenter.x + 2f * s, lampCenter.y - 3f * s)
        lineTo(lampCenter.x + 92f * s, lampCenter.y - 24f * s)
        lineTo(lampCenter.x + 92f * s, railY + 2f * s)
        lineTo(lampCenter.x + 2f * s, lampCenter.y + 4f * s)
        close()
    }
    drawPath(
        path = beamPath,
        brush = Brush.horizontalGradient(
            colors = listOf(
                Color(0xFFFFE59E).copy(alpha = 0.44f),
                Color(0xFFFFDF85).copy(alpha = 0.14f),
                Color.Transparent
            ),
            startX = lampCenter.x,
            endX = lampCenter.x + 92f * s
        )
    )

    // --- 3. COAL TENDER (coupled behind locomotive) ---
    val tenderRightX = engineFrontX - 170f * s
    // Coupling bar between engine & tender
    drawLine(
        color = charcoal,
        start = Offset(tenderRightX - 2f * s, railY - 19f * s + chugBounceY * 0.8f),
        end = Offset(engineFrontX - 158f * s, railY - 19f * s + chugBounceY),
        strokeWidth = 5f * s
    )
    drawIndianTenderUnit(
        rightX = tenderRightX,
        railY = railY,
        travelPx = travelPx,
        scale = s,
        chugBounceY = chugBounceY * 0.65f
    )

    // --- 4. LOCOMOTIVE UPPER BODY ---
    val cabLeftX = engineFrontX - 160f * s
    val cabWidth = 42f * s
    val cabTopY = railY - 68f * s + chugBounceY
    val boilerLeftX = cabLeftX + cabWidth - 2f * s
    val boilerRightX = engineFrontX - 12f * s
    val boilerTopY = railY - 58f * s + chugBounceY
    val boilerHeight = 32f * s

    // Engine underframe
    drawRect(
        color = charcoal,
        topLeft = Offset(cabLeftX + 4f * s, railY - 29f * s + chugBounceY),
        size = Size(146f * s, 15f * s)
    )

    // Locomotive Cab (deep charcoal with curved overhanging roof)
    drawRoundRect(
        color = charcoal,
        topLeft = Offset(cabLeftX, cabTopY),
        size = Size(cabWidth, 42f * s),
        cornerRadius = CornerRadius(3f * s, 3f * s)
    )
    // Crimson lower cab panel
    drawRect(
        color = heritageCrimson,
        topLeft = Offset(cabLeftX + 2f * s, cabTopY + 26f * s),
        size = Size(cabWidth - 4f * s, 14f * s)
    )
    // Cream stripe on cab
    drawRect(
        color = creamStripe,
        topLeft = Offset(cabLeftX + 2f * s, cabTopY + 24f * s),
        size = Size(cabWidth - 4f * s, 2.4f * s)
    )
    // Brass IR nameplate on cab side
    drawRoundRect(
        color = brass,
        topLeft = Offset(cabLeftX + 10f * s, cabTopY + 29.5f * s),
        size = Size(22f * s, 7f * s),
        cornerRadius = CornerRadius(1.5f * s, 1.5f * s)
    )
    drawRect(
        color = heritageCrimson,
        topLeft = Offset(cabLeftX + 11.5f * s, cabTopY + 31f * s),
        size = Size(19f * s, 4f * s)
    )
    // Cab arched roof overhang
    val roofPath = Path().apply {
        moveTo(cabLeftX - 6f * s, cabTopY + 2f * s)
        quadraticTo(cabLeftX + cabWidth * 0.5f, cabTopY - 7f * s, cabLeftX + cabWidth + 4f * s, cabTopY + 2f * s)
        lineTo(cabLeftX + cabWidth + 2f * s, cabTopY + 5f * s)
        lineTo(cabLeftX - 5f * s, cabTopY + 5f * s)
        close()
    }
    drawPath(roofPath, color = Color(0xFF141518))
    // Warm glowing arched cab windows
    listOf(cabLeftX + 6f * s, cabLeftX + 22f * s).forEach { wx ->
        drawRoundRect(
            color = brass,
            topLeft = Offset(wx, cabTopY + 7f * s),
            size = Size(13f * s, 14f * s),
            cornerRadius = CornerRadius(3f * s, 3f * s)
        )
        drawRoundRect(
            color = warmWindow,
            topLeft = Offset(wx + 1.5f * s, cabTopY + 8.5f * s),
            size = Size(10f * s, 11f * s),
            cornerRadius = CornerRadius(2f * s, 2f * s)
        )
    }

    // Main Boiler Barrel
    drawRoundRect(
        color = charcoal,
        topLeft = Offset(boilerLeftX, boilerTopY),
        size = Size(boilerRightX - boilerLeftX, boilerHeight),
        cornerRadius = CornerRadius(6f * s, 6f * s)
    )
    // Subtle cylindrical highlight along upper boiler
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.16f),
                Color.Transparent
            ),
            startY = boilerTopY + 2f * s,
            endY = boilerTopY + 13f * s
        ),
        topLeft = Offset(boilerLeftX + 4f * s, boilerTopY + 2f * s),
        size = Size(boilerRightX - boilerLeftX - 28f * s, 11f * s)
    )

    // Silver-graphite WP smokebox section & iconic bullet nose
    val smokeboxLeftX = boilerRightX - 30f * s
    drawRoundRect(
        color = smokeboxGray,
        topLeft = Offset(smokeboxLeftX, boilerTopY - 1f * s),
        size = Size(30f * s, boilerHeight + 2f * s),
        cornerRadius = CornerRadius(4f * s, 4f * s)
    )
    // WP conical bullet nose
    val nosePath = Path().apply {
        moveTo(boilerRightX - 2f * s, boilerTopY + 1f * s)
        quadraticTo(engineFrontX + 4f * s, boilerTopY + boilerHeight * 0.5f, boilerRightX - 2f * s, boilerTopY + boilerHeight - 1f * s)
        close()
    }
    drawPath(nosePath, color = smokeboxGray)
    // Golden winged star accent on front smokebox
    drawCircle(color = brass, radius = 3.2f * s, center = Offset(boilerRightX - 1f * s, boilerTopY + 16f * s))

    // Three polished brass boiler bands
    listOf(boilerLeftX + 20f * s, boilerLeftX + 44f * s, smokeboxLeftX).forEach { bx ->
        drawRect(
            color = brass,
            topLeft = Offset(bx, boilerTopY),
            size = Size(2.4f * s, boilerHeight)
        )
    }

    // Horizontal brass handrail along boiler
    drawLine(
        color = brassHighlight,
        start = Offset(boilerLeftX + 2f * s, boilerTopY + 11f * s),
        end = Offset(smokeboxLeftX - 1f * s, boilerTopY + 11f * s),
        strokeWidth = 1.6f * s,
        cap = StrokeCap.Round
    )

    // Gleaming Brass Steam Dome & Whistle Valves
    val domeX = boilerLeftX + 34f * s
    drawRoundRect(
        color = brass,
        topLeft = Offset(domeX - 9f * s, boilerTopY - 13f * s),
        size = Size(18f * s, 15f * s),
        cornerRadius = CornerRadius(9f * s, 9f * s)
    )
    drawCircle(
        color = brassHighlight.copy(alpha = 0.7f),
        radius = 4f * s,
        center = Offset(domeX - 2f * s, boilerTopY - 8f * s)
    )
    // Secondary sand dome closer to cab
    drawRoundRect(
        color = Color(0xFF282A30),
        topLeft = Offset(boilerLeftX + 12f * s, boilerTopY - 9f * s),
        size = Size(13f * s, 11f * s),
        cornerRadius = CornerRadius(5f * s, 5f * s)
    )
    // Twin brass safety valves / whistle
    drawRect(
        color = brass,
        topLeft = Offset(boilerLeftX + 2f * s, boilerTopY - 10f * s),
        size = Size(3f * s, 10f * s)
    )

    // Tall Flared Heritage Smokestack / Chimney with brass crown
    val chimneyPath = Path().apply {
        moveTo(chimneyX - 5.5f * s, boilerTopY + 2f * s)
        lineTo(chimneyX - 7.5f * s, chimneyTopY + 4f * s)
        lineTo(chimneyX - 10f * s, chimneyTopY)
        lineTo(chimneyX + 10f * s, chimneyTopY)
        lineTo(chimneyX + 7.5f * s, chimneyTopY + 4f * s)
        lineTo(chimneyX + 5.5f * s, boilerTopY + 2f * s)
        close()
    }
    drawPath(chimneyPath, color = charcoal)
    // Brass crown rim
    drawRoundRect(
        color = brass,
        topLeft = Offset(chimneyX - 10.5f * s, chimneyTopY - 1.5f * s),
        size = Size(21f * s, 4f * s),
        cornerRadius = CornerRadius(2f * s, 2f * s)
    )

    // Front circular headlight housing
    drawRoundRect(
        color = brass,
        topLeft = Offset(lampCenter.x - 5.5f * s, lampCenter.y - 5.5f * s),
        size = Size(8f * s, 11f * s),
        cornerRadius = CornerRadius(2f * s, 2f * s)
    )
    drawCircle(
        color = Color(0xFFFFF3C4),
        radius = 3.8f * s,
        center = lampCenter
    )

    // Crimson running board (footplate) with cream trim
    drawRect(
        color = heritageCrimson,
        topLeft = Offset(cabLeftX - 2f * s, boilerTopY + boilerHeight - 2f * s),
        size = Size(engineFrontX - cabLeftX + 1f * s, 5.2f * s)
    )
    drawRect(
        color = creamStripe,
        topLeft = Offset(cabLeftX - 2f * s, boilerTopY + boilerHeight - 2.6f * s),
        size = Size(engineFrontX - cabLeftX, 1.4f * s)
    )

    // Slanted iron Cowcatcher (pilot grille) at front buffer beam
    val cowPath = Path().apply {
        moveTo(engineFrontX - 16f * s, railY - 18f * s + chugBounceY)
        lineTo(engineFrontX + 2f * s, railY - 18f * s + chugBounceY)
        lineTo(engineFrontX + 12f * s, railY - 2.5f * s)
        lineTo(engineFrontX - 16f * s, railY - 2.5f * s)
        close()
    }
    drawPath(cowPath, color = heritageCrimson)
    // Slatted iron bars across cowcatcher
    for (i in 0..3) {
        val barX = engineFrontX - 10f * s + i * 5f * s
        drawLine(
            color = charcoal,
            start = Offset(barX, railY - 17f * s + chugBounceY),
            end = Offset(barX + 7f * s, railY - 3f * s),
            strokeWidth = 1.6f * s
        )
    }
    // Front iron buffer
    drawRect(
        color = steel,
        topLeft = Offset(engineFrontX - 1f * s, railY - 20f * s + chugBounceY),
        size = Size(6.5f * s, 4.5f * s)
    )

    // --- 5. ROTATING SPOKED WHEELS ---
    val driveWheelCentersX = listOf(
        engineFrontX - 118f * s,
        engineFrontX - 86f * s,
        engineFrontX - 54f * s
    )
    // Trailing cab support wheel
    val trailingR = 8.4f * s
    drawSpokedWheel(
        center = Offset(engineFrontX - 147f * s, railY - trailingR),
        radius = trailingR,
        angleRad = travelPx / trailingR,
        rimColor = heritageCrimson,
        spokeCount = 6,
        drawCounterweight = false
    )
    // 3 Large WP Crimson Spoked Driving Wheels
    driveWheelCentersX.forEach { wx ->
        drawSpokedWheel(
            center = Offset(wx, railY - mainWheelR),
            radius = mainWheelR,
            angleRad = mainWheelAngleRad,
            rimColor = heritageCrimson,
            spokeCount = 10,
            drawCounterweight = true
        )
    }
    // 2 Small front guide bogie wheels
    val bogieR = 6.8f * s
    listOf(engineFrontX - 24f * s, engineFrontX - 8f * s).forEach { wx ->
        drawSpokedWheel(
            center = Offset(wx, railY - bogieR),
            radius = bogieR,
            angleRad = travelPx / bogieR,
            rimColor = heritageCrimson,
            spokeCount = 6,
            drawCounterweight = false
        )
    }

    // --- 6. FRONT STEAM CYLINDER CHEST ---
    drawRoundRect(
        color = charcoal,
        topLeft = Offset(cylinderX - 12f * s, cylinderY - 6f * s),
        size = Size(24f * s, 14f * s),
        cornerRadius = CornerRadius(3f * s, 3f * s)
    )
    drawRect(
        color = heritageCrimson,
        topLeft = Offset(cylinderX - 11f * s, cylinderY - 1f * s),
        size = Size(22f * s, 4f * s)
    )
    drawCircle(color = brass, radius = 2.4f * s, center = Offset(cylinderX + 9f * s, cylinderY + 1f * s))

    // --- 7. ANIMATED COUPLING ROD & RECIPROCATING MAIN PISTON ROD ---
    val crankOffset = mainWheelR * 0.56f
    val crankDx = cos(mainWheelAngleRad) * crankOffset
    val crankDy = sin(mainWheelAngleRad) * crankOffset
    val crankPins = driveWheelCentersX.map { wx ->
        Offset(wx + crankDx, railY - mainWheelR + crankDy)
    }

    // Horizontal coupling bar tying all 3 big driving wheels together
    drawLine(
        color = Color(0xFFD6DCE2),
        start = crankPins.first(),
        end = crankPins.last(),
        strokeWidth = 4.2f * s,
        cap = StrokeCap.Round
    )
    drawLine(
        color = Color(0xFF565B63),
        start = crankPins.first(),
        end = crankPins.last(),
        strokeWidth = 1.4f * s,
        cap = StrokeCap.Round
    )

    // Piston crosshead reciprocating smoothly in front of cylinder
    val pistonStart = Offset(cylinderX - 12f * s, cylinderY + 1f * s)
    val crossheadX = pistonStart.x - 14f * s + crankDx * 0.8f
    drawLine(
        color = steel,
        start = pistonStart,
        end = Offset(crossheadX, pistonStart.y),
        strokeWidth = 3f * s,
        cap = StrokeCap.Round
    )
    // Diagonal main connecting rod linking crosshead to center driving wheel crankpin
    drawLine(
        color = Color(0xFFE0E5EA),
        start = Offset(crossheadX, pistonStart.y),
        end = crankPins[1],
        strokeWidth = 3.8f * s,
        cap = StrokeCap.Round
    )
    drawCircle(color = brass, radius = 2.6f * s, center = Offset(crossheadX, pistonStart.y))
    // Brass crankpin caps on each driving wheel
    crankPins.forEach { pin ->
        drawCircle(color = brass, radius = 2.6f * s, center = pin)
        drawCircle(color = charcoal, radius = 1f * s, center = pin)
    }
}

private fun DrawScope.drawSpokedWheel(
    center: Offset,
    radius: Float,
    angleRad: Float,
    rimColor: Color,
    spokeCount: Int,
    drawCounterweight: Boolean
) {
    // Outer steel tire ring
    drawCircle(
        color = Color(0xFF2B2D32),
        radius = radius,
        center = center
    )
    // Inner heritage crimson rim
    drawCircle(
        color = rimColor,
        radius = radius * 0.88f,
        center = center
    )
    // Hollow dark interior behind spokes
    drawCircle(
        color = Color(0xFF1A1918),
        radius = radius * 0.72f,
        center = center
    )

    // Rotating spokes
    val angleDeg = (angleRad * (180.0 / PI)).toFloat()
    rotate(degrees = angleDeg, pivot = center) {
        for (i in 0 until spokeCount) {
            val theta = (2.0 * PI * i / spokeCount)
            val end = Offset(
                center.x + (cos(theta) * radius * 0.74f).toFloat(),
                center.y + (sin(theta) * radius * 0.74f).toFloat()
            )
            drawLine(
                color = rimColor,
                start = center,
                end = end,
                strokeWidth = (radius * 0.14f).coerceAtLeast(1.4f),
                cap = StrokeCap.Round
            )
        }
        // Classic curved steam-wheel counterweight
        if (drawCounterweight) {
            drawArc(
                color = Color(0xFFD6DCE2),
                startAngle = 140f,
                sweepAngle = 80f,
                useCenter = false,
                topLeft = Offset(center.x - radius * 0.62f, center.y - radius * 0.62f),
                size = Size(radius * 1.24f, radius * 1.24f),
                style = Stroke(width = radius * 0.22f, cap = StrokeCap.Round)
            )
        }
    }

    // Bright steel hub cap
    drawCircle(color = Color(0xFFD9A441), radius = radius * 0.24f, center = center)
    drawCircle(color = Color(0xFF25262B), radius = radius * 0.11f, center = center)
}

/**
 * Draws the articulated heritage Indian Railways coal tender facing RIGHT,
 * centered horizontally from (rightX - 78*scale) to rightX with wheel bottoms at railY.
 */
internal fun DrawScope.drawIndianTenderUnit(
    rightX: Float,
    railY: Float,
    travelPx: Float,
    scale: Float,
    chugBounceY: Float = 0f
) {
    val s = scale
    val charcoal = Color(0xFF1D1E22)
    val heritageCrimson = Color(0xFFB83227)
    val creamStripe = Color(0xFFF3E2B8)
    val brass = Color(0xFFD9A441)
    val steel = Color(0xFF9EA3A9)
    val tenderLeftX = rightX - 78f * s
    val tenderTopY = railY - 49f * s + chugBounceY

    val coalPath = Path().apply {
        moveTo(tenderLeftX + 6f * s, tenderTopY + 2f * s)
        lineTo(tenderLeftX + 16f * s, tenderTopY - 8f * s)
        lineTo(tenderLeftX + 32f * s, tenderTopY - 12f * s)
        lineTo(tenderLeftX + 49f * s, tenderTopY - 9f * s)
        lineTo(tenderLeftX + 64f * s, tenderTopY - 11f * s)
        lineTo(rightX - 7f * s, tenderTopY + 2f * s)
        close()
    }
    drawPath(coalPath, color = Color(0xFF151618))
    drawCircle(Color(0xFF393C44), radius = 3.2f * s, center = Offset(tenderLeftX + 30f * s, tenderTopY - 5f * s))
    drawCircle(Color(0xFF33363E), radius = 2.6f * s, center = Offset(tenderLeftX + 52f * s, tenderTopY - 4f * s))

    drawRoundRect(
        color = charcoal,
        topLeft = Offset(tenderLeftX, tenderTopY),
        size = Size(78f * s, 31f * s),
        cornerRadius = CornerRadius(3f * s, 3f * s)
    )
    drawRect(
        color = creamStripe,
        topLeft = Offset(tenderLeftX + 2f * s, tenderTopY + 18f * s),
        size = Size(74f * s, 2.8f * s)
    )
    drawRect(
        color = heritageCrimson,
        topLeft = Offset(tenderLeftX - 3f * s, railY - 18f * s + chugBounceY),
        size = Size(84f * s, 7f * s)
    )
    drawRect(
        color = brass,
        topLeft = Offset(tenderLeftX + 8f * s, tenderTopY + 4f * s),
        size = Size(62f * s, 1.4f * s)
    )
    drawRect(
        color = steel,
        topLeft = Offset(tenderLeftX - 8f * s, railY - 17f * s + chugBounceY),
        size = Size(5.5f * s, 5f * s)
    )

    val tenderWheelR = 8.2f * s
    val tenderWheelAngle = travelPx / tenderWheelR
    listOf(tenderLeftX + 16f * s, tenderLeftX + 39f * s, tenderLeftX + 62f * s).forEach { wx ->
        drawSpokedWheel(
            center = Offset(wx, railY - tenderWheelR),
            radius = tenderWheelR,
            angleRad = tenderWheelAngle,
            rimColor = heritageCrimson,
            spokeCount = 6,
            drawCounterweight = false
        )
    }
}

/**
 * Draws the standalone WP-style Indian Railways steam locomotive engine (without tender or steam plumes)
 * so an articulated overlay can follow curved zigzag rails cleanly while drawing steam upright in world space.
 */
internal fun DrawScope.drawIndianLocomotiveUnit(
    frontX: Float,
    railY: Float,
    travelPx: Float,
    scale: Float
) {
    val s = scale
    val charcoal = Color(0xFF1D1E22)
    val smokeboxGray = Color(0xFF34383F)
    val heritageCrimson = Color(0xFFB83227)
    val creamStripe = Color(0xFFF3E2B8)
    val brass = Color(0xFFD9A441)
    val brassHighlight = Color(0xFFF4D58D)
    val steel = Color(0xFF9EA3A9)
    val warmWindow = Color(0xFFFFD573)

    val mainWheelR = 14.5f * s
    val mainWheelAngleRad = travelPx / mainWheelR
    val chugBounceY = sin(mainWheelAngleRad * 2f) * 0.9f * s

    val engineFrontX = frontX
    val chimneyX = engineFrontX - 31f * s
    val chimneyTopY = railY - 76f * s + chugBounceY
    val cylinderX = engineFrontX - 32f * s
    val cylinderY = railY - 19f * s + chugBounceY

    // Soft wheel shadow on the rail bed
    drawOval(
        color = Color.Black.copy(alpha = 0.22f),
        topLeft = Offset(engineFrontX - 162f * s, railY - 2f * s),
        size = Size(168f * s, 6f * s)
    )

    // Headlight beam cone sweeping down the curve ahead
    val lampCenter = Offset(engineFrontX - 2f * s, railY - 46f * s + chugBounceY)
    val beamPath = Path().apply {
        moveTo(lampCenter.x + 2f * s, lampCenter.y - 3f * s)
        lineTo(lampCenter.x + 86f * s, lampCenter.y - 22f * s)
        lineTo(lampCenter.x + 86f * s, railY + 2f * s)
        lineTo(lampCenter.x + 2f * s, lampCenter.y + 4f * s)
        close()
    }
    drawPath(
        path = beamPath,
        brush = Brush.horizontalGradient(
            colors = listOf(
                Color(0xFFFFE59E).copy(alpha = 0.44f),
                Color(0xFFFFDF85).copy(alpha = 0.14f),
                Color.Transparent
            ),
            startX = lampCenter.x,
            endX = lampCenter.x + 86f * s
        )
    )

    val cabLeftX = engineFrontX - 160f * s
    val cabWidth = 42f * s
    val cabTopY = railY - 68f * s + chugBounceY
    val boilerLeftX = cabLeftX + cabWidth - 2f * s
    val boilerRightX = engineFrontX - 12f * s
    val boilerTopY = railY - 58f * s + chugBounceY
    val boilerHeight = 32f * s

    drawRect(
        color = charcoal,
        topLeft = Offset(cabLeftX + 4f * s, railY - 29f * s + chugBounceY),
        size = Size(146f * s, 15f * s)
    )
    drawRoundRect(
        color = charcoal,
        topLeft = Offset(cabLeftX, cabTopY),
        size = Size(cabWidth, 42f * s),
        cornerRadius = CornerRadius(3f * s, 3f * s)
    )
    drawRect(
        color = heritageCrimson,
        topLeft = Offset(cabLeftX + 2f * s, cabTopY + 26f * s),
        size = Size(cabWidth - 4f * s, 14f * s)
    )
    drawRect(
        color = creamStripe,
        topLeft = Offset(cabLeftX + 2f * s, cabTopY + 24f * s),
        size = Size(cabWidth - 4f * s, 2.4f * s)
    )
    drawRoundRect(
        color = brass,
        topLeft = Offset(cabLeftX + 10f * s, cabTopY + 29.5f * s),
        size = Size(22f * s, 7f * s),
        cornerRadius = CornerRadius(1.5f * s, 1.5f * s)
    )
    drawRect(
        color = heritageCrimson,
        topLeft = Offset(cabLeftX + 11.5f * s, cabTopY + 31f * s),
        size = Size(19f * s, 4f * s)
    )
    val roofPath = Path().apply {
        moveTo(cabLeftX - 6f * s, cabTopY + 2f * s)
        quadraticTo(cabLeftX + cabWidth * 0.5f, cabTopY - 7f * s, cabLeftX + cabWidth + 4f * s, cabTopY + 2f * s)
        lineTo(cabLeftX + cabWidth + 2f * s, cabTopY + 5f * s)
        lineTo(cabLeftX - 5f * s, cabTopY + 5f * s)
        close()
    }
    drawPath(roofPath, color = Color(0xFF141518))
    listOf(cabLeftX + 6f * s, cabLeftX + 22f * s).forEach { wx ->
        drawRoundRect(
            color = brass,
            topLeft = Offset(wx, cabTopY + 7f * s),
            size = Size(13f * s, 14f * s),
            cornerRadius = CornerRadius(3f * s, 3f * s)
        )
        drawRoundRect(
            color = warmWindow,
            topLeft = Offset(wx + 1.5f * s, cabTopY + 8.5f * s),
            size = Size(10f * s, 11f * s),
            cornerRadius = CornerRadius(2f * s, 2f * s)
        )
    }

    drawRoundRect(
        color = charcoal,
        topLeft = Offset(boilerLeftX, boilerTopY),
        size = Size(boilerRightX - boilerLeftX, boilerHeight),
        cornerRadius = CornerRadius(6f * s, 6f * s)
    )
    val smokeboxLeftX = boilerRightX - 30f * s
    drawRoundRect(
        color = smokeboxGray,
        topLeft = Offset(smokeboxLeftX, boilerTopY - 1f * s),
        size = Size(30f * s, boilerHeight + 2f * s),
        cornerRadius = CornerRadius(4f * s, 4f * s)
    )
    val nosePath = Path().apply {
        moveTo(boilerRightX - 2f * s, boilerTopY + 1f * s)
        quadraticTo(engineFrontX + 4f * s, boilerTopY + boilerHeight * 0.5f, boilerRightX - 2f * s, boilerTopY + boilerHeight - 1f * s)
        close()
    }
    drawPath(nosePath, color = smokeboxGray)
    drawCircle(color = brass, radius = 3.2f * s, center = Offset(boilerRightX - 1f * s, boilerTopY + 16f * s))

    listOf(boilerLeftX + 20f * s, boilerLeftX + 44f * s, smokeboxLeftX).forEach { bx ->
        drawRect(
            color = brass,
            topLeft = Offset(bx, boilerTopY),
            size = Size(2.4f * s, boilerHeight)
        )
    }
    drawLine(
        color = brassHighlight,
        start = Offset(boilerLeftX + 2f * s, boilerTopY + 11f * s),
        end = Offset(smokeboxLeftX - 1f * s, boilerTopY + 11f * s),
        strokeWidth = 1.6f * s,
        cap = StrokeCap.Round
    )
    val domeX = boilerLeftX + 34f * s
    drawRoundRect(
        color = brass,
        topLeft = Offset(domeX - 9f * s, boilerTopY - 13f * s),
        size = Size(18f * s, 15f * s),
        cornerRadius = CornerRadius(9f * s, 9f * s)
    )
    drawRoundRect(
        color = Color(0xFF282A30),
        topLeft = Offset(boilerLeftX + 12f * s, boilerTopY - 9f * s),
        size = Size(13f * s, 11f * s),
        cornerRadius = CornerRadius(5f * s, 5f * s)
    )
    drawRect(
        color = brass,
        topLeft = Offset(boilerLeftX + 2f * s, boilerTopY - 10f * s),
        size = Size(3f * s, 10f * s)
    )
    val chimneyPath = Path().apply {
        moveTo(chimneyX - 5.5f * s, boilerTopY + 2f * s)
        lineTo(chimneyX - 7.5f * s, chimneyTopY + 4f * s)
        lineTo(chimneyX - 10f * s, chimneyTopY)
        lineTo(chimneyX + 10f * s, chimneyTopY)
        lineTo(chimneyX + 7.5f * s, chimneyTopY + 4f * s)
        lineTo(chimneyX + 5.5f * s, boilerTopY + 2f * s)
        close()
    }
    drawPath(chimneyPath, color = charcoal)
    drawRoundRect(
        color = brass,
        topLeft = Offset(chimneyX - 10.5f * s, chimneyTopY - 1.5f * s),
        size = Size(21f * s, 4f * s),
        cornerRadius = CornerRadius(2f * s, 2f * s)
    )
    drawRoundRect(
        color = brass,
        topLeft = Offset(lampCenter.x - 5.5f * s, lampCenter.y - 5.5f * s),
        size = Size(8f * s, 11f * s),
        cornerRadius = CornerRadius(2f * s, 2f * s)
    )
    drawCircle(color = Color(0xFFFFF3C4), radius = 3.8f * s, center = lampCenter)

    drawRect(
        color = heritageCrimson,
        topLeft = Offset(cabLeftX - 2f * s, boilerTopY + boilerHeight - 2f * s),
        size = Size(engineFrontX - cabLeftX + 1f * s, 5.2f * s)
    )
    drawRect(
        color = creamStripe,
        topLeft = Offset(cabLeftX - 2f * s, boilerTopY + boilerHeight - 2.6f * s),
        size = Size(engineFrontX - cabLeftX, 1.4f * s)
    )

    val cowPath = Path().apply {
        moveTo(engineFrontX - 16f * s, railY - 18f * s + chugBounceY)
        lineTo(engineFrontX + 2f * s, railY - 18f * s + chugBounceY)
        lineTo(engineFrontX + 12f * s, railY - 2.5f * s)
        lineTo(engineFrontX - 16f * s, railY - 2.5f * s)
        close()
    }
    drawPath(cowPath, color = heritageCrimson)
    for (i in 0..3) {
        val barX = engineFrontX - 10f * s + i * 5f * s
        drawLine(
            color = charcoal,
            start = Offset(barX, railY - 17f * s + chugBounceY),
            end = Offset(barX + 7f * s, railY - 3f * s),
            strokeWidth = 1.6f * s
        )
    }

    val driveWheelCentersX = listOf(
        engineFrontX - 118f * s,
        engineFrontX - 86f * s,
        engineFrontX - 54f * s
    )
    val trailingR = 8.4f * s
    drawSpokedWheel(
        center = Offset(engineFrontX - 147f * s, railY - trailingR),
        radius = trailingR,
        angleRad = travelPx / trailingR,
        rimColor = heritageCrimson,
        spokeCount = 6,
        drawCounterweight = false
    )
    driveWheelCentersX.forEach { wx ->
        drawSpokedWheel(
            center = Offset(wx, railY - mainWheelR),
            radius = mainWheelR,
            angleRad = mainWheelAngleRad,
            rimColor = heritageCrimson,
            spokeCount = 10,
            drawCounterweight = true
        )
    }
    val bogieR = 6.8f * s
    listOf(engineFrontX - 24f * s, engineFrontX - 8f * s).forEach { wx ->
        drawSpokedWheel(
            center = Offset(wx, railY - bogieR),
            radius = bogieR,
            angleRad = travelPx / bogieR,
            rimColor = heritageCrimson,
            spokeCount = 6,
            drawCounterweight = false
        )
    }

    drawRoundRect(
        color = charcoal,
        topLeft = Offset(cylinderX - 12f * s, cylinderY - 6f * s),
        size = Size(24f * s, 14f * s),
        cornerRadius = CornerRadius(3f * s, 3f * s)
    )
    drawRect(
        color = heritageCrimson,
        topLeft = Offset(cylinderX - 11f * s, cylinderY - 1f * s),
        size = Size(22f * s, 4f * s)
    )
    drawCircle(color = brass, radius = 2.4f * s, center = Offset(cylinderX + 9f * s, cylinderY + 1f * s))

    val crankOffset = mainWheelR * 0.56f
    val crankDx = cos(mainWheelAngleRad) * crankOffset
    val crankDy = sin(mainWheelAngleRad) * crankOffset
    val crankPins = driveWheelCentersX.map { wx ->
        Offset(wx + crankDx, railY - mainWheelR + crankDy)
    }
    drawLine(
        color = Color(0xFFD6DCE2),
        start = crankPins.first(),
        end = crankPins.last(),
        strokeWidth = 4.2f * s,
        cap = StrokeCap.Round
    )
    val pistonStart = Offset(cylinderX - 12f * s, cylinderY + 1f * s)
    val crossheadX = pistonStart.x - 14f * s + crankDx * 0.8f
    drawLine(
        color = steel,
        start = pistonStart,
        end = Offset(crossheadX, pistonStart.y),
        strokeWidth = 3f * s,
        cap = StrokeCap.Round
    )
    drawLine(
        color = Color(0xFFE0E5EA),
        start = Offset(crossheadX, pistonStart.y),
        end = crankPins[1],
        strokeWidth = 3.8f * s,
        cap = StrokeCap.Round
    )
    drawCircle(color = brass, radius = 2.6f * s, center = Offset(crossheadX, pistonStart.y))
    crankPins.forEach { pin ->
        drawCircle(color = brass, radius = 2.6f * s, center = pin)
    }
}

internal fun DrawScope.drawSteamPlume(
    originX: Float,
    originY: Float,
    phase: Float,
    driftBack: Boolean,
    isCylinder: Boolean,
    scale: Float
) {
    val count = if (isCylinder) 6 else 12
    val dir = if (driftBack) -1f else 1f
    for (i in 0 until count) {
        val t = (phase + i.toFloat() / count) % 1f
        val puffX = if (isCylinder) {
            originX + dir * (t * 58f * scale)
        } else {
            originX + dir * (t * 145f * scale) + sin(t * 9f + i) * 5f * scale
        }
        val puffY = if (isCylinder) {
            originY - t * 14f * scale - sin(t * PI.toFloat()) * 4f * scale
        } else {
            originY - (t * t * 32f + t * 28f) * scale
        }
        val radius = if (isCylinder) {
            (4.5f + t * 12f) * scale
        } else {
            (6.5f + t * 22f) * scale
        }
        val alpha = ((1f - t) * (if (isCylinder) 0.50f else 0.72f)).coerceIn(0f, 1f)
        val cloudColor = if (t < 0.35f) Color(0xFFFAF6EE) else Color(0xFFE7E2D8)
        drawCircle(
            color = cloudColor.copy(alpha = alpha),
            radius = radius,
            center = Offset(puffX, puffY)
        )
        // Secondary fluffy lobe for organic steam volume
        if (!isCylinder) {
            drawCircle(
                color = Color.White.copy(alpha = alpha * 0.65f),
                radius = radius * 0.65f,
                center = Offset(puffX + 4f * scale, puffY - 4f * scale)
            )
        }
    }
}
