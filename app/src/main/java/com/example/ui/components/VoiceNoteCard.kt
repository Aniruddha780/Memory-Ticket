package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Mic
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.audio.VoiceNotePlayer
import com.example.data.audio.VoiceNoteRecorder
import com.example.data.audio.formatVoiceDuration
import com.example.data.audio.generateWaveformSignature
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

private const val MAX_VOICE_DURATION_MS = 120_000L
private const val WAVEFORM_BAR_COUNT = 28
private val RecordAccent = Color(0xFFB54A3A)

private enum class VoiceCardMode { IDLE, RECORDING, ATTACHED }

/**
 * Tactile Warm Kraft voice memory slip supporting animated live recording and interactive
 * animated waveform playback (including tap-to-seek).
 */
@Composable
fun VoiceNoteCard(
    voiceNotePath: String?,
    voiceNoteDurationMs: Long,
    onVoiceNoteAttached: (filePath: String, durationMs: Long) -> Unit,
    onVoiceNoteRemoved: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
    compactEmptyPrompt: Boolean = false
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val recorder = remember(context) { VoiceNoteRecorder(context) }
    val player = remember { VoiceNotePlayer() }

    var isRecording by remember { mutableStateOf(false) }
    var recordingElapsedMs by remember { mutableLongStateOf(0L) }
    var liveAmplitude by remember { mutableFloatStateOf(0.1f) }
    val liveBars = remember {
        mutableStateListOf<Float>().apply { repeat(WAVEFORM_BAR_COUNT) { add(0.14f) } }
    }

    var isPlaying by remember { mutableStateOf(false) }
    var playbackPositionMs by remember { mutableLongStateOf(0L) }
    var playbackDurationMs by remember(voiceNotePath, voiceNoteDurationMs) {
        mutableLongStateOf(voiceNoteDurationMs.coerceAtLeast(0L))
    }

    val signatureBars = remember(voiceNotePath) {
        if (voiceNotePath.isNullOrBlank()) emptyList()
        else generateWaveformSignature(voiceNotePath, WAVEFORM_BAR_COUNT)
    }

    // Stop playback cleanly if the attached audio changes or disappears
    LaunchedEffect(voiceNotePath) {
        player.release()
        isPlaying = false
        playbackPositionMs = 0L
        playbackDurationMs = voiceNoteDurationMs.coerceAtLeast(0L)
    }

    DisposableEffect(Unit) {
        onDispose {
            recorder.cancel()
            player.release()
        }
    }

    fun finishAndAttachRecording() {
        val result = recorder.stop()
        isRecording = false
        recordingElapsedMs = 0L
        liveAmplitude = 0.1f
        if (result == null) {
            onShowMessage("Recording Too Short | Hold a little longer to save your voice memory.")
            return
        }
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        onVoiceNoteAttached(result.filePath, result.durationMs)
    }

    fun cancelRecording() {
        recorder.cancel()
        isRecording = false
        recordingElapsedMs = 0L
        liveAmplitude = 0.1f
    }

    fun beginRecording() {
        player.release()
        isPlaying = false
        playbackPositionMs = 0L
        liveBars.indices.forEach { liveBars[it] = 0.14f }
        recordingElapsedMs = 0L
        val started = recorder.start()
        if (started) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            isRecording = true
        } else {
            onShowMessage("Recorder Unavailable | Could not start microphone recording right now.")
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            beginRecording()
        } else {
            onShowMessage("Microphone Needed | Allow microphone access to record a voice memory.")
        }
    }

    fun requestRecord() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            beginRecording()
        } else {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    // Live amplitude & timer polling loop during recording
    LaunchedEffect(isRecording) {
        while (isRecording) {
            val amp = recorder.readNormalizedAmplitude()
            liveAmplitude = amp
            recordingElapsedMs = recorder.elapsedDurationMs()
            liveBars.removeAt(0)
            liveBars.add(amp)
            if (recordingElapsedMs >= MAX_VOICE_DURATION_MS) {
                finishAndAttachRecording()
                onShowMessage("Voice Limit Reached | Saved your 2:00 voice memory with this ticket.")
                break
            }
            delay(55L)
        }
    }

    // Smooth playback playhead polling loop
    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            playbackPositionMs = player.currentPositionMs.toLong()
            val dur = player.durationMs.toLong()
            if (dur > 0L) playbackDurationMs = dur
            delay(45L)
        }
    }

    val mode = when {
        isRecording -> VoiceCardMode.RECORDING
        !voiceNotePath.isNullOrBlank() -> VoiceCardMode.ATTACHED
        else -> VoiceCardMode.IDLE
    }

    val borderColor = when (mode) {
        VoiceCardMode.RECORDING -> RecordAccent.copy(alpha = 0.55f)
        VoiceCardMode.ATTACHED -> MaterialTheme.colorScheme.primary.copy(alpha = 0.38f)
        VoiceCardMode.IDLE -> MaterialTheme.colorScheme.outlineVariant
    }

    val containerColor = when (mode) {
        VoiceCardMode.RECORDING -> RecordAccent.copy(alpha = 0.08f)
        VoiceCardMode.ATTACHED -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
        VoiceCardMode.IDLE -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("voice_note_card"),
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        AnimatedContent(
            targetState = mode,
            transitionSpec = {
                (fadeIn(tween(220)) + scaleIn(tween(220), initialScale = 0.96f)) togetherWith
                    fadeOut(tween(150))
            },
            label = "voice_note_state"
        ) { state ->
            when (state) {
                VoiceCardMode.IDLE -> {
                    VoiceIdleContent(
                        compact = compactEmptyPrompt,
                        onRecordClick = ::requestRecord
                    )
                }

                VoiceCardMode.RECORDING -> {
                    VoiceRecordingContent(
                        elapsedMs = recordingElapsedMs,
                        liveAmplitude = liveAmplitude,
                        bars = liveBars,
                        onCancel = ::cancelRecording,
                        onStopAndSave = ::finishAndAttachRecording
                    )
                }

                VoiceCardMode.ATTACHED -> {
                    val path = voiceNotePath ?: return@AnimatedContent
                    VoicePlaybackContent(
                        isPlaying = isPlaying,
                        positionMs = playbackPositionMs,
                        durationMs = playbackDurationMs.coerceAtLeast(voiceNoteDurationMs),
                        signatureBars = signatureBars,
                        onTogglePlay = {
                            if (isPlaying) {
                                player.pause()
                                isPlaying = false
                            } else {
                                player.startOrResume(
                                    filePath = path,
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
                        },
                        onSeekFraction = { fraction ->
                            val targetDur = playbackDurationMs.coerceAtLeast(voiceNoteDurationMs)
                            if (targetDur > 0L) {
                                val targetMs = (fraction * targetDur).toLong().coerceIn(0L, targetDur)
                                playbackPositionMs = targetMs
                                player.seekTo(targetMs.toInt())
                            }
                        },
                        onReRecord = ::requestRecord,
                        onDelete = {
                            player.release()
                            isPlaying = false
                            playbackPositionMs = 0L
                            onVoiceNoteRemoved()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun VoiceIdleContent(
    compact: Boolean,
    onRecordClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onRecordClick)
            .padding(horizontal = 14.dp, vertical = if (compact) 11.dp else 14.dp)
            .testTag("voice_note_idle_row"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Mic,
                contentDescription = "Record voice message",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(21.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Voice Memory",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = if (compact) "Tap to attach a spoken note"
                else "Record a spoken message to keep with this ticket",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(8.dp))
        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.primary
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.Mic,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = "Record",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    }
}

@Composable
private fun VoiceRecordingContent(
    elapsedMs: Long,
    liveAmplitude: Float,
    bars: List<Float>,
    onCancel: () -> Unit,
    onStopAndSave: () -> Unit
) {
    val infinite = rememberInfiniteTransition(label = "voice_recording_pulse")
    val ringScale by infinite.animateFloat(
        initialValue = 1f,
        targetValue = 1.55f,
        animationSpec = infiniteRepeatable(
            animation = tween(950, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rec_ring_scale"
    )
    val ringAlpha by infinite.animateFloat(
        initialValue = 0.55f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(950, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rec_ring_alpha"
    )
    val dotAlpha by infinite.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(620, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "rec_dot_alpha"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 14.dp)
            .testTag("voice_note_recording_view")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Animated pulsing microphone halo reacting to real-time speech amplitude
            Box(
                modifier = Modifier.size(48.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(48.dp)) {
                    val baseRadius = size.minDimension * 0.34f
                    val ampBoost = 1f + liveAmplitude * 0.25f
                    drawCircle(
                        color = RecordAccent.copy(alpha = ringAlpha),
                        radius = baseRadius * ringScale * ampBoost
                    )
                    drawCircle(
                        color = RecordAccent.copy(alpha = 0.18f),
                        radius = baseRadius * (1.06f + liveAmplitude * 0.22f)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(RecordAccent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Mic,
                        contentDescription = "Recording active",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(RecordAccent.copy(alpha = dotAlpha))
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "RECORDING",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = RecordAccent
                    )
                }
                Text(
                    text = "${formatVoiceDuration(elapsedMs)} / ${formatVoiceDuration(MAX_VOICE_DURATION_MS)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            IconButton(
                onClick = onCancel,
                modifier = Modifier.testTag("voice_note_cancel_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Cancel recording",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onStopAndSave)
                    .testTag("voice_note_stop_button"),
                shape = RoundedCornerShape(50),
                color = RecordAccent
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Stop,
                        contentDescription = "Stop and attach",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "Attach",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Live scrolling audio waveform equalizer
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
        ) {
            val count = bars.size.coerceAtLeast(1)
            val gap = size.width * 0.015f
            val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2f)
            val centerY = size.height / 2f
            val corner = CornerRadius(barWidth / 2f, barWidth / 2f)

            bars.forEachIndexed { idx, value ->
                val clamped = value.coerceIn(0.1f, 1f)
                val barHeight = (size.height * clamped).coerceAtLeast(5f)
                val x = idx * (barWidth + gap)
                val freshness = 0.35f + 0.65f * (idx / (count - 1f).coerceAtLeast(1f))
                drawRoundRect(
                    color = RecordAccent.copy(alpha = freshness),
                    topLeft = Offset(x, centerY - barHeight / 2f),
                    size = Size(barWidth, barHeight),
                    cornerRadius = corner
                )
            }
        }
    }
}

@Composable
private fun VoicePlaybackContent(
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    signatureBars: List<Float>,
    onTogglePlay: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    onReRecord: () -> Unit,
    onDelete: () -> Unit
) {
    val infinite = rememberInfiniteTransition(label = "voice_playback_anim")
    val wavePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "playback_wave_phase"
    )
    val playPulse by infinite.animateFloat(
        initialValue = 1f,
        targetValue = 1.42f,
        animationSpec = infiniteRepeatable(
            animation = tween(1050, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "play_halo_pulse"
    )
    val playPulseAlpha by infinite.animateFloat(
        initialValue = 0.42f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1050, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "play_halo_alpha"
    )

    val safeDuration = durationMs.coerceAtLeast(1L)
    val progressFraction = (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    val activeColor = MaterialTheme.colorScheme.primary
    val inactiveColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 6.dp, top = 11.dp, bottom = 10.dp)
            .testTag("voice_note_player_view")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.GraphicEq,
                contentDescription = null,
                tint = activeColor,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = if (isPlaying) "PLAYING VOICE MEMORY" else "VOICE MEMORY",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = if (isPlaying || positionMs > 0L) {
                    "${formatVoiceDuration(positionMs)} / ${formatVoiceDuration(durationMs)}"
                } else {
                    formatVoiceDuration(durationMs)
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 8.dp)
            )
        }

        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Circular Play / Pause button with smooth animated ripple while playing
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clickable(onClick = onTogglePlay)
                    .testTag("voice_note_play_button"),
                contentAlignment = Alignment.Center
            ) {
                if (isPlaying) {
                    Canvas(modifier = Modifier.size(48.dp)) {
                        drawCircle(
                            color = activeColor.copy(alpha = playPulseAlpha),
                            radius = size.minDimension * 0.34f * playPulse
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(activeColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (isPlaying) "Pause voice memory" else "Play voice memory",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }

            Spacer(Modifier.width(8.dp))

            // Interactive animated waveform bar (tap anywhere to seek)
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(36.dp)
                    .pointerInput(durationMs) {
                        detectTapGestures { offset ->
                            if (size.width > 0) {
                                onSeekFraction((offset.x / size.width).coerceIn(0f, 1f))
                            }
                        }
                    }
                    .testTag("voice_note_waveform")
            ) {
                val count = signatureBars.size.coerceAtLeast(1)
                val gap = size.width * 0.018f
                val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2f)
                val centerY = size.height / 2f
                val corner = CornerRadius(barWidth / 2f, barWidth / 2f)

                signatureBars.forEachIndexed { idx, baseHeight ->
                    val barFrac = idx / (count - 1f).coerceAtLeast(1f)
                    val isPlayed = barFrac <= progressFraction
                    val bounce = if (isPlaying) {
                        val distance = abs(barFrac - progressFraction)
                        val focus = (1f - distance * 2.5f).coerceIn(0.25f, 1f)
                        val wave = sin(wavePhase + idx * 0.65f)
                        1f + wave * 0.24f * focus
                    } else {
                        1f
                    }
                    val heightFrac = (baseHeight * bounce).coerceIn(0.16f, 1f)
                    val barHeight = (size.height * heightFrac).coerceAtLeast(5f)
                    val x = idx * (barWidth + gap)
                    drawRoundRect(
                        color = if (isPlayed) activeColor else inactiveColor,
                        topLeft = Offset(x, centerY - barHeight / 2f),
                        size = Size(barWidth, barHeight),
                        cornerRadius = corner
                    )
                }
            }

            IconButton(
                onClick = onReRecord,
                modifier = Modifier.testTag("voice_note_rerecord_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Mic,
                    contentDescription = "Re-record voice memory",
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(19.dp)
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("voice_note_delete_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = "Remove voice memory",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}
