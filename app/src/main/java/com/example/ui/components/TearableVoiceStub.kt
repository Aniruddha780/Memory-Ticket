package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.audio.VoiceNotePlayer
import com.example.data.audio.formatVoiceDuration
import com.example.data.audio.generateWaveformSignature
import com.example.model.TicketColorTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private const val STUB_WAVEFORM_BARS = 24

private enum class VoiceStubStage { INTACT, FALLING, DETACHED }

private data class PaperParticle(
    val startXFrac: Float,
    val vx: Float,
    val vy: Float,
    val size: Float,
    val rotSpeed: Float,
    val colorIndex: Int,
    val isSparkle: Boolean
)

/**
 * Interactive perforated "Voice Stub" physically attached to the bottom edge of a ticket.
 * Drag across the dashed seam (or tap) to rip it free — bursting paper fibers, fluttering
 * down like a real ticket stub, automatically playing the attached voice memory with a
 * spinning brass reel, rising musical notes, radiating sound rings, and live waveform!
 */
@Composable
fun TearableVoiceStub(
    voiceNotePath: String,
    voiceNoteDurationMs: Long,
    colorTheme: TicketColorTheme,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
    autoTearAndPlay: Boolean = false,
    onAutoTearConsumed: () -> Unit = {},
    onTicketRecoil: () -> Unit = {}
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current.density
    val scope = rememberCoroutineScope()
    val player = remember { VoiceNotePlayer() }

    var stage by remember(voiceNotePath) { mutableStateOf(VoiceStubStage.INTACT) }
    var isTearingAuto by remember(voiceNotePath) { mutableStateOf(false) }
    var lastHapticBucket by remember(voiceNotePath) { mutableIntStateOf(0) }
    var stubWidthPx by remember { mutableFloatStateOf(1f) }

    val tearProgress = remember(voiceNotePath) { Animatable(0f) }
    val fallProgress = remember(voiceNotePath) { Animatable(0f) }
    val particleProgress = remember(voiceNotePath) { Animatable(0f) }

    var isPlaying by remember(voiceNotePath) { mutableStateOf(false) }
    var playbackPositionMs by remember(voiceNotePath) { mutableLongStateOf(0L) }
    var playbackDurationMs by remember(voiceNotePath, voiceNoteDurationMs) {
        mutableLongStateOf(voiceNoteDurationMs.coerceAtLeast(0L))
    }

    val signatureBars = remember(voiceNotePath) {
        generateWaveformSignature(voiceNotePath, STUB_WAVEFORM_BARS)
    }

    val particles = remember(voiceNotePath) {
        val rng = Random(voiceNotePath.hashCode())
        List(24) { idx ->
            PaperParticle(
                startXFrac = 0.06f + rng.nextFloat() * 0.88f,
                vx = (rng.nextFloat() - 0.5f) * 260f,
                vy = -80f - rng.nextFloat() * 190f,
                size = 4f + rng.nextFloat() * 7f,
                rotSpeed = (rng.nextFloat() - 0.5f) * 520f,
                colorIndex = idx % 3,
                isSparkle = idx % 5 == 0
            )
        }
    }

    // Cleanup MediaPlayer safely
    DisposableEffect(voiceNotePath) {
        onDispose {
            player.release()
        }
    }

    // Smooth playhead polling while voice is playing
    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            playbackPositionMs = player.currentPositionMs.toLong()
            val dur = player.durationMs.toLong()
            if (dur > 0L) playbackDurationMs = dur
            delay(45L)
        }
    }

    fun startVoicePlayback() {
        player.startOrResume(
            filePath = voiceNotePath,
            onPrepared = { dur ->
                if (dur > 0) playbackDurationMs = dur.toLong()
                isPlaying = true
            },
            onComplete = {
                isPlaying = false
                playbackPositionMs = 0L
            },
            onError = { msg ->
                isPlaying = false
                playbackPositionMs = 0L
                onShowMessage("Playback Error | $msg")
            }
        )
    }

    fun togglePlayback() {
        if (isPlaying) {
            player.pause()
            isPlaying = false
        } else {
            startVoicePlayback()
        }
    }

    fun triggerCompleteTearAndDrop() {
        if (stage != VoiceStubStage.INTACT || isTearingAuto) return
        isTearingAuto = true
        scope.launch {
            // 1. Zip remaining perforation open cleanly
            if (tearProgress.value < 0.99f) {
                tearProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = ((1f - tearProgress.value) * 340f).toInt().coerceAtLeast(90),
                        easing = FastOutSlowInEasing
                    )
                )
            }
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            com.example.ui.audio.TactileSoundEngine.play(
                context,
                com.example.ui.audio.TactileSoundEngine.Cue.PAPER_TEAR
            )
            onTicketRecoil()
            stage = VoiceStubStage.FALLING

            // 2. Launch paper-fiber burst particles simultaneously with fluttering fall
            launch {
                particleProgress.snapTo(0f)
                particleProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 820, easing = FastOutSlowInEasing)
                )
            }

            // 3. Fluttering drop down to rest position below ticket
            fallProgress.snapTo(0f)
            fallProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 720, easing = FastOutSlowInEasing)
            )
            stage = VoiceStubStage.DETACHED
            isTearingAuto = false

            // 4. Auto-play the voice message right as the stub lands!
            startVoicePlayback()
        }
    }

    fun reattachStub() {
        if (stage == VoiceStubStage.INTACT || isTearingAuto) return
        player.pause()
        isPlaying = false
        playbackPositionMs = 0L
        scope.launch {
            fallProgress.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
            tearProgress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 220)
            )
            stage = VoiceStubStage.INTACT
            lastHapticBucket = 0
            particleProgress.snapTo(0f)
        }
    }

    // Optional trigger when opened from the Home Screen Widget's Voice icon
    LaunchedEffect(autoTearAndPlay, voiceNotePath) {
        if (autoTearAndPlay) {
            onAutoTearConsumed()
            delay(360L)
            triggerCompleteTearAndDrop()
        }
    }

    // Continuous lively ambient animations
    val infinite = rememberInfiniteTransition(label = "voice_stub_ambient")
    val scissorSlide by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "scissor_slide"
    )
    val reelSpin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "reel_spin"
    )
    val wavePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 980, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "stub_wave_phase"
    )
    val ringPulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring_pulse"
    )
    val floatNotes by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "floating_notes"
    )

    val tTear = tearProgress.value
    val tFall = fallProgress.value
    val tPart = particleProgress.value

    // Physical paper flutter physics while dropping from ticket edge
    val dropOffsetYDp = tFall * 46f
    val swayXDp = if (stage == VoiceStubStage.FALLING) sin(tFall * PI * 2.5).toFloat() * 14f * (1f - tFall * 0.4f) else 0f
    val fallRotZ = when (stage) {
        VoiceStubStage.INTACT -> -tTear * 4.5f // Hangs slightly down from the un-ripped right side!
        VoiceStubStage.FALLING -> sin(tFall * PI * 2.2).toFloat() * 9.5f * (1f - tFall * 0.35f) - 2.2f * tFall
        VoiceStubStage.DETACHED -> -2.2f + if (isPlaying) sin(wavePhase) * 0.9f else 0f
    }
    val fallRotX = if (stage == VoiceStubStage.FALLING) sin(tFall * PI * 1.5).toFloat() * 18f else 0f
    val liftElevation = (2f + tFall * 8f).dp

    val safeDuration = playbackDurationMs.coerceAtLeast(voiceNoteDurationMs).coerceAtLeast(1L)
    val playFraction = (playbackPositionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)

    // Reserve extra vertical height below when detached/falling so nothing clips
    val containerExtraBottom = if (stage == VoiceStubStage.INTACT) 14.dp else 64.dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = containerExtraBottom)
            .onSizeChanged { stubWidthPx = it.width.coerceAtLeast(1).toFloat() }
    ) {
        // 1. Remaining torn top-lip attached right underneath the ticket once ripped
        if (tTear > 0.02f) {
            TornTopLipSeam(
                tearFraction = tTear,
                paperColor = colorTheme.background,
                borderColor = colorTheme.border,
                accentColor = colorTheme.accent,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .align(Alignment.TopCenter)
            )
        }

        // 2. Bursting vintage paper-fiber & sparkle confetti particles along the tear line
        if (tPart > 0.001f && tPart < 0.999f) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .align(Alignment.TopCenter)
            ) {
                val pColors = listOf(colorTheme.background, colorTheme.border, colorTheme.accent)
                val gravity = 460f
                particles.forEach { p ->
                    val x = p.startXFrac * size.width + p.vx * tPart
                    val y = 6f + p.vy * tPart + 0.5f * gravity * tPart * tPart
                    val alpha = (1f - tPart).coerceIn(0f, 1f)
                    val col = pColors[p.colorIndex].copy(alpha = alpha)
                    if (p.isSparkle) {
                        drawCircle(color = colorTheme.accent.copy(alpha = alpha), radius = p.size * 0.55f, center = Offset(x, y))
                    } else {
                        drawRect(
                            color = col,
                            topLeft = Offset(x - p.size / 2f, y - p.size * 0.35f),
                            size = Size(p.size, p.size * 0.7f)
                        )
                    }
                }
            }
        }

        // 3. Soft floating musical notes rising above the fallen voice stub while playing
        if (stage == VoiceStubStage.DETACHED && isPlaying) {
            FloatingMusicNotesOverlay(
                progress = floatNotes,
                accentColor = colorTheme.accent,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .align(Alignment.TopCenter)
                    .offset(y = 2.dp)
            )
        }

        // 4. The physical Tear-Off Voice Stub Card (drags, rips, drops, flutters, spins & plays!)
        val stubShape = if (stage == VoiceStubStage.INTACT && tTear < 0.05f) {
            RoundedCornerShape(bottomStart = 18.dp, bottomEnd = 18.dp, topStart = 4.dp, topEnd = 4.dp)
        } else {
            RoundedCornerShape(16.dp)
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset {
                    IntOffset(
                        x = (swayXDp * density).roundToInt(),
                        y = (dropOffsetYDp * density).roundToInt()
                    )
                }
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0.92f, 0f)
                    rotationZ = fallRotZ
                    rotationX = fallRotX
                    cameraDistance = 12f * density
                }
                .shadow(elevation = liftElevation, shape = stubShape, clip = false)
                .clip(stubShape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(colorTheme.surfaceAlt, colorTheme.background)
                    )
                )
                .testTag("tearable_voice_stub")
                .pointerInput(stage, isTearingAuto) {
                    if (stage == VoiceStubStage.INTACT && !isTearingAuto) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                if (tearProgress.value >= 0.56f) {
                                    triggerCompleteTearAndDrop()
                                } else {
                                    scope.launch {
                                        tearProgress.animateTo(0f, spring(stiffness = Spring.StiffnessMedium))
                                        lastHapticBucket = 0
                                    }
                                }
                            },
                            onDragCancel = {
                                scope.launch {
                                    tearProgress.animateTo(0f, spring(stiffness = Spring.StiffnessMedium))
                                    lastHapticBucket = 0
                                }
                            },
                            onHorizontalDrag = { _, dragAmount ->
                                scope.launch {
                                    val next = (tearProgress.value + dragAmount / (stubWidthPx * 0.72f)).coerceIn(0f, 1f)
                                    tearProgress.snapTo(next)
                                    val bucket = (next * 5).toInt()
                                    if (bucket > lastHapticBucket) {
                                        lastHapticBucket = bucket
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    if (next >= 0.96f) {
                                        triggerCompleteTearAndDrop()
                                    }
                                }
                            }
                        )
                    }
                }
                .pointerInput(stage, isTearingAuto) {
                    if (stage == VoiceStubStage.INTACT && !isTearingAuto) {
                        detectTapGestures { triggerCompleteTearAndDrop() }
                    }
                }
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Top Perforation / Jagged Rip Edge
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (stage == VoiceStubStage.INTACT) 20.dp else 10.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val edgeColor = colorTheme.border
                        if (stage == VoiceStubStage.INTACT) {
                            // Intact dashed perforation seam + progressive open tear highlight
                            val y = size.height * 0.35f
                            val rippedX = size.width * tTear
                            // Unripped dashed perforation
                            drawLine(
                                color = edgeColor.copy(alpha = 0.85f),
                                start = Offset(rippedX, y),
                                end = Offset(size.width, y),
                                strokeWidth = 1.6.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                            )
                            // Ripped jagged teeth already torn
                            if (tTear > 0.02f) {
                                val teeth = Path()
                                val toothW = 10.dp.toPx()
                                var x = 0f
                                teeth.moveTo(0f, y)
                                var up = true
                                while (x < rippedX) {
                                    x = (x + toothW).coerceAtMost(rippedX)
                                    teeth.lineTo(x, if (up) y - 3.5.dp.toPx() else y + 3.5.dp.toPx())
                                    up = !up
                                }
                                drawPath(
                                    path = teeth,
                                    color = colorTheme.accent.copy(alpha = 0.72f),
                                    style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
                                )
                            }
                            // Side semicircular punch notches
                            val notchR = 7.dp.toPx()
                            drawCircle(color = Color.Transparent, radius = notchR, center = Offset(0f, y))
                            drawCircle(color = edgeColor.copy(alpha = 0.55f), radius = notchR, center = Offset(0f, y), style = Stroke(1.2.dp.toPx()))
                            drawCircle(color = edgeColor.copy(alpha = 0.55f), radius = notchR, center = Offset(size.width, y), style = Stroke(1.2.dp.toPx()))
                        } else {
                            // Detached jagged torn top edge
                            val teeth = Path()
                            val toothW = 10.dp.toPx()
                            var x = 0f
                            val baseY = 5.dp.toPx()
                            teeth.moveTo(0f, baseY)
                            var up = true
                            while (x < size.width) {
                                x = (x + toothW).coerceAtMost(size.width)
                                teeth.lineTo(x, if (up) 1.5.dp.toPx() else 8.dp.toPx())
                                up = !up
                            }
                            drawPath(
                                path = teeth,
                                color = edgeColor.copy(alpha = 0.85f),
                                style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                    }

                    // Animated gliding scissors icon on intact perforation seam
                    if (stage == VoiceStubStage.INTACT) {
                        val iconFrac = if (tTear > 0.02f) tTear else (scissorSlide * 0.84f + 0.06f)
                        Icon(
                            imageVector = Icons.Outlined.ContentCut,
                            contentDescription = "Tear here",
                            tint = colorTheme.accent.copy(alpha = if (tTear > 0.02f) 1f else 0.78f),
                            modifier = Modifier
                                .size(14.dp)
                                .align(Alignment.TopStart)
                                .offset {
                                    IntOffset(
                                        x = ((stubWidthPx * iconFrac) - 10f * density).roundToInt().coerceAtLeast(4),
                                        y = 0
                                    )
                                }
                                .graphicsLayer {
                                    rotationZ = if (tTear > 0.02f) -12f else sin(scissorSlide * PI * 4).toFloat() * 10f
                                }
                        )
                    }
                }

                // Inner Stub Body: switches smoothly between INTACT teaser and DETACHED live player!
                if (stage == VoiceStubStage.INTACT) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = 0.dp, bottom = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Spinning-hint vintage brass reel medallion
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(colorTheme.accent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.MusicNote,
                                contentDescription = "Voice message attached",
                                tint = colorTheme.accent,
                                modifier = Modifier
                                    .size(18.dp)
                                    .graphicsLayer { rotationZ = sin(scissorSlide * PI * 2).toFloat() * 8f }
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "VOICE STUB · ${formatVoiceDuration(voiceNoteDurationMs)}",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp,
                                color = colorTheme.ink
                            )
                            Text(
                                text = if (tTear > 0.08f) "Keep sliding to detach" else "Slide across seam to listen",
                                style = MaterialTheme.typography.bodySmall,
                                color = colorTheme.mutedInk
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        // Minimalist attached waveform silhouette (no button!)
                        Canvas(
                            modifier = Modifier
                                .width(54.dp)
                                .height(22.dp)
                        ) {
                            val barCount = 9
                            val gap = size.width * 0.06f
                            val barW = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(2f)
                            val midY = size.height / 2f
                            val corner = CornerRadius(barW / 2f, barW / 2f)
                            for (i in 0 until barCount) {
                                val srcIdx = (i * signatureBars.size / barCount).coerceIn(0, signatureBars.lastIndex)
                                val base = signatureBars[srcIdx].coerceIn(0.24f, 0.95f)
                                val h = (size.height * base).coerceAtLeast(4f)
                                drawRoundRect(
                                    color = colorTheme.accent.copy(alpha = 0.45f),
                                    topLeft = Offset(i * (barW + gap), midY - h / 2f),
                                    size = Size(barW, h),
                                    cornerRadius = corner
                                )
                            }
                        }
                    }
                } else {
                    // DETACHED / FALLING LIVE PLAYING VOICE TICKET!
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Spinning vinyl/reel Play-Pause button with radiating soundwave rings
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clickable(onClick = ::togglePlayback)
                                .testTag("voice_stub_play_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isPlaying) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val maxR = size.minDimension * 0.50f
                                    val r1 = size.minDimension * 0.30f + (maxR - size.minDimension * 0.30f) * ringPulse
                                    drawCircle(
                                        color = colorTheme.accent.copy(alpha = (1f - ringPulse) * 0.55f),
                                        radius = r1,
                                        style = Stroke(width = 2.dp.toPx())
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(colorTheme.accent)
                                    .graphicsLayer {
                                        rotationZ = if (isPlaying) reelSpin else 0f
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                // Subtle vinyl groove arc
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    drawCircle(
                                        color = Color.White.copy(alpha = 0.22f),
                                        radius = size.minDimension * 0.38f,
                                        style = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
                                    )
                                }
                                Icon(
                                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause voice stub" else "Play voice stub",
                                    tint = Color(0xFFFAF4EB),
                                    modifier = Modifier
                                        .size(20.dp)
                                        .graphicsLayer {
                                            rotationZ = if (isPlaying) -reelSpin else 0f
                                        }
                                )
                            }
                        }

                        Spacer(Modifier.width(6.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isPlaying) "♪ NOW PLAYING" else "VOICE STUB · TORN",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.9.sp,
                                    color = colorTheme.accent
                                )
                                Text(
                                    text = "${formatVoiceDuration(playbackPositionMs)} / ${formatVoiceDuration(safeDuration)}",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 9.sp,
                                    color = colorTheme.mutedInk
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            // Interactive bouncing live waveform bar (tap to seek!)
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(28.dp)
                                    .pointerInput(safeDuration) {
                                        detectTapGestures { offset ->
                                            if (size.width > 0) {
                                                val frac = (offset.x / size.width).coerceIn(0f, 1f)
                                                val targetMs = (frac * safeDuration).toLong()
                                                playbackPositionMs = targetMs
                                                player.seekTo(targetMs.toInt())
                                            }
                                        }
                                    }
                            ) {
                                val count = signatureBars.size.coerceAtLeast(1)
                                val gap = size.width * 0.02f
                                val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2f)
                                val midY = size.height / 2f
                                val corner = CornerRadius(barW / 2f, barW / 2f)

                                signatureBars.forEachIndexed { idx, base ->
                                    val frac = idx / (count - 1f).coerceAtLeast(1f)
                                    val played = frac <= playFraction
                                    val bounce = if (isPlaying) {
                                        val dist = abs(frac - playFraction)
                                        val focus = (1f - dist * 2.4f).coerceIn(0.28f, 1f)
                                        1f + sin(wavePhase + idx * 0.7f) * 0.32f * focus
                                    } else 1f
                                    val h = (size.height * (base * bounce).coerceIn(0.18f, 1f)).coerceAtLeast(4f)
                                    drawRoundRect(
                                        color = if (played) colorTheme.accent else colorTheme.border.copy(alpha = 0.7f),
                                        topLeft = Offset(idx * (barW + gap), midY - h / 2f),
                                        size = Size(barW, h),
                                        cornerRadius = corner
                                    )
                                }
                            }
                        }

                        // Re-attach stub button (flies back onto the ticket so you can tear it again!)
                        IconButton(
                            onClick = ::reattachStub,
                            modifier = Modifier.testTag("voice_stub_reattach_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Replay,
                                contentDescription = "Re-attach voice stub to ticket",
                                tint = colorTheme.mutedInk,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TornTopLipSeam(
    tearFraction: Float,
    paperColor: Color,
    borderColor: Color,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val teeth = Path().apply {
            moveTo(0f, 0f)
            lineTo(size.width, 0f)
            lineTo(size.width, size.height * 0.35f)
            val toothW = 10.dp.toPx()
            var x = size.width
            var down = true
            val minX = size.width * (1f - tearFraction)
            while (x > 0f) {
                x = (x - toothW).coerceAtLeast(0f)
                val y = if (x >= minX) {
                    if (down) size.height * 0.85f else size.height * 0.42f
                } else {
                    size.height * 0.4f
                }
                lineTo(x, y)
                down = !down
            }
            close()
        }
        drawPath(teeth, color = paperColor)
        drawPath(teeth, color = borderColor.copy(alpha = 0.55f), style = Stroke(1.dp.toPx()))
        drawLine(
            color = accentColor.copy(alpha = 0.35f),
            start = Offset(0f, size.height * 0.42f),
            end = Offset(size.width * tearFraction, size.height * 0.42f),
            strokeWidth = 1.dp.toPx()
        )
    }
}

@Composable
private fun FloatingMusicNotesOverlay(
    progress: Float,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val notes = listOf(
        Triple(0.16f, 0.0f, "♪"),
        Triple(0.38f, 0.28f, "♫"),
        Triple(0.62f, 0.55f, "♪"),
        Triple(0.84f, 0.8f, "♫")
    )
    BoxWithConstraints(modifier = modifier) {
        val availableWidth = maxWidth.value
        notes.forEach { (xFrac, phaseOffset, glyph) ->
            val p = (progress + phaseOffset) % 1f
            val alpha = sin(p * PI).toFloat().coerceIn(0f, 1f) * 0.9f
            val sway = sin(p * PI * 2f).toFloat() * 9f
            Text(
                text = glyph,
                fontSize = (13f + p * 4f).sp,
                fontWeight = FontWeight.Bold,
                color = accentColor.copy(alpha = alpha),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .offset(
                        x = ((xFrac * availableWidth) + sway).dp,
                        y = (-(p * 36f)).dp
                    )
                    .alpha(alpha)
            )
        }
    }
}
