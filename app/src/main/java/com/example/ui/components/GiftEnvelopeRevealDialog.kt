package com.example.ui.components

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.example.model.TicketDraft
import com.example.model.WaxSealColor
import com.example.ui.audio.TactileSoundEngine
import com.example.ui.theme.CaveatFamily
import com.example.ui.theme.CourierPrimeFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class EnvelopeStage {
    SEALED, OPENING, REVEALED
}

/**
 * Interactive full-screen kraft paper gift envelope reveal.
 * The ticket stays completely hidden inside the sealed pocket until the wax seal breaks
 * AND the top flap finishes folding back, then glides cleanly upward out of the pocket.
 */
@Composable
fun GiftEnvelopeRevealDialog(
    draft: TicketDraft,
    senderName: String? = null,
    isSignedIn: Boolean = false,
    onSignInWithGoogle: () -> Unit = {},
    onShareGiftLink: ((TicketDraft, (String?) -> Unit) -> Unit)? = null,
    onSendLinkToChat: ((String) -> Unit)? = null,
    onSaveReceivedGift: ((TicketDraft) -> Unit)? = null,
    onShowMessage: (String) -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var stage by remember { mutableStateOf(EnvelopeStage.SEALED) }
    var isSharingLink by remember { mutableStateOf(false) }
    var pendingShareLinkText by remember { mutableStateOf<String?>(null) }
    var isRevealedFlipped by remember { mutableStateOf(false) }
    val ticketRecoilY = remember { Animatable(0f) }

    val sealScale = remember { Animatable(1f) }
    val sealAlpha = remember { Animatable(1f) }
    val flapAngle = remember { Animatable(0f) }      // 0° closed -> 178° folded open behind pocket
    val ticketAlpha = remember { Animatable(0f) }    // Strictly 0f until flap finishes opening!
    val ticketLift = remember { Animatable(0f) }     // 0f tucked deep in pocket -> 1f presented high
    val ticketScale = remember { Animatable(0.72f) } // Starts narrow inside pocket, grows to 1f
    val pocketFade = remember { Animatable(1f) }     // Front pocket gently recedes once ticket clears

    val sealColor = if (draft.waxSeal == WaxSealColor.NONE) WaxSealColor.CRIMSON else draft.waxSeal
    val recipientLine = if (!senderName.isNullOrBlank()) "From $senderName" else "For ${draft.names.ifBlank { "Someone Special" }}"
    val isReceivedGift = !senderName.isNullOrBlank()

    fun openEnvelope() {
        if (stage != EnvelopeStage.SEALED) return
        stage = EnvelopeStage.OPENING
        scope.launch {
            // 1. Crack & dissolve wax seal (ticket stays strictly invisible)
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            TactileSoundEngine.play(context, TactileSoundEngine.Cue.STAMP_THUD)
            sealScale.animateTo(1.16f, animationSpec = tween(130))
            launch {
                sealScale.animateTo(1.52f, animationSpec = tween(230))
            }
            sealAlpha.animateTo(0f, animationSpec = tween(220))

            // 2. Fold top triangular flap completely open BEFORE revealing the ticket
            TactileSoundEngine.play(context, TactileSoundEngine.Cue.PAPER_FLIP)
            flapAngle.animateTo(
                targetValue = 178f,
                animationSpec = tween(durationMillis = 540, easing = FastOutSlowInEasing)
            )

            // 3. Only now fade ticket in deep inside the open pocket and glide it cleanly upward
            delay(60L)
            launch {
                ticketAlpha.animateTo(1f, animationSpec = tween(200))
            }
            launch {
                ticketScale.animateTo(
                    targetValue = 1.0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessLow
                    )
                )
            }
            launch {
                delay(280L)
                pocketFade.animateTo(0.14f, animationSpec = tween(420, easing = FastOutSlowInEasing))
            }
            ticketLift.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 720, easing = FastOutSlowInEasing)
            )
            stage = EnvelopeStage.REVEALED
        }
    }

    fun triggerShareLink() {
        val shareHandler = onShareGiftLink ?: return
        if (!isSignedIn) {
            onShowMessage("Sign In Needed | Sign in with Google to create a shareable gift link.")
            onSignInWithGoogle()
            return
        }
        if (isSharingLink) return
        isSharingLink = true
        shareHandler(draft) { link ->
            isSharingLink = false
            if (!link.isNullOrBlank()) {
                val shareText = "I sealed a keepsake ticket for you in a wax-stamped gift envelope!\n\nTap to break the seal and open it in Ticket Memories:\n$link"
                if (onSendLinkToChat != null) {
                    pendingShareLinkText = shareText
                } else {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "A Ticket Gift For You: ${draft.title}")
                        putExtra(Intent.EXTRA_TEXT, shareText)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Send Gift Envelope Link"))
                }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF2B211A), Color(0xFF3E3026), Color(0xFF261D17))
                    )
                )
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            PaperGrainOverlay(
                modifier = Modifier.fillMaxSize(),
                dotColor = Color(0xFFFAF3EA).copy(alpha = 0.04f)
            )

            // Top chrome bar: Cross button on LEFT, title centered, Share button on RIGHT (no refresh button)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .align(Alignment.TopCenter),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("gift_envelope_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close gift envelope",
                        tint = Color(0xFFFAF3EA)
                    )
                }
                Text(
                    text = if (isReceivedGift) "GIFT FOR YOU" else "GIFT ENVELOPE",
                    fontFamily = CourierPrimeFamily,
                    fontSize = 11.sp,
                    letterSpacing = 2.sp,
                    color = Color(0xFFE7CFA8)
                )
                if (onShareGiftLink != null && !isReceivedGift) {
                    IconButton(
                        onClick = { triggerShareLink() },
                        enabled = !isSharingLink,
                        modifier = Modifier.testTag("gift_envelope_top_share_button")
                    ) {
                        if (isSharingLink) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = Color(0xFFE7CFA8)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Share,
                                contentDescription = "Share gift envelope",
                                tint = Color(0xFFE7CFA8)
                            )
                        }
                    }
                } else {
                    Spacer(Modifier.size(48.dp))
                }
            }

            // Center Stage: Envelope reveal animation, then full unobstructed ticket + voice note
            if (stage != EnvelopeStage.REVEALED) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1.12f),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        val stageHeightPx = constraints.maxHeight.toFloat()

                        // 1. Envelope back wall
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.94f)
                                .aspectRatio(1.48f)
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 14.dp)
                                .zIndex(0f)
                                .graphicsLayer { alpha = pocketFade.value }
                                .shadow(18.dp, RoundedCornerShape(10.dp))
                                .background(Color(0xFFC4A782), RoundedCornerShape(10.dp))
                        )

                        // 2. Top triangular flap folding up in 3D
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.94f)
                                .aspectRatio(1.48f)
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 14.dp)
                                .zIndex(if (flapAngle.value < 90f) 4f else 1f)
                                .graphicsLayer {
                                    alpha = pocketFade.value
                                    transformOrigin = TransformOrigin(0.5f, 0f)
                                    rotationX = -flapAngle.value
                                    cameraDistance = 14f * density
                                }
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val w = size.width
                                val h = size.height
                                val flapPath = Path().apply {
                                    moveTo(0f, 0f)
                                    lineTo(w, 0f)
                                    lineTo(w * 0.5f, h * 0.58f)
                                    close()
                                }
                                drawPath(
                                    path = flapPath,
                                    color = if (flapAngle.value < 90f) Color(0xFFE7D3B7) else Color(0xFFB59774)
                                )
                                drawPath(
                                    path = flapPath,
                                    color = Color(0xFF967855).copy(alpha = 0.45f),
                                    style = Stroke(width = 1.2.dp.toPx())
                                )
                            }
                        }

                        // 3. Rising Ticket (strictly invisible until flap finishes folding open)
                        if (ticketAlpha.value > 0.001f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.92f)
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 26.dp)
                                    .zIndex(2f)
                                    .graphicsLayer {
                                        alpha = ticketAlpha.value
                                        val startY = stageHeightPx * 0.04f
                                        val endY = -stageHeightPx * 0.24f
                                        translationY = startY + (endY - startY) * ticketLift.value
                                        scaleX = ticketScale.value
                                        scaleY = ticketScale.value
                                        rotationZ = (1f - ticketLift.value) * -2.5f
                                    }
                            ) {
                                TicketArtwork(draft = draft)
                            }
                        }

                        // 4. Envelope front pocket folds
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.94f)
                                .aspectRatio(1.48f)
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 14.dp)
                                .zIndex(3f)
                                .graphicsLayer { alpha = pocketFade.value }
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val w = size.width
                                val h = size.height
                                val leftPath = Path().apply {
                                    moveTo(0f, 0f)
                                    lineTo(w * 0.52f, h * 0.52f)
                                    lineTo(0f, h)
                                    close()
                                }
                                drawPath(leftPath, color = Color(0xFFD9C09D))
                                val rightPath = Path().apply {
                                    moveTo(w, 0f)
                                    lineTo(w * 0.48f, h * 0.52f)
                                    lineTo(w, h)
                                    close()
                                }
                                drawPath(rightPath, color = Color(0xFFD2B792))
                                val bottomPath = Path().apply {
                                    moveTo(0f, h)
                                    lineTo(w * 0.5f, h * 0.44f)
                                    lineTo(w, h)
                                    close()
                                }
                                drawPath(bottomPath, color = Color(0xFFE3CCB0))
                                drawPath(
                                    path = bottomPath,
                                    color = Color(0xFF9F825F).copy(alpha = 0.45f),
                                    style = Stroke(width = 1.2.dp.toPx())
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 18.dp, start = 20.dp, end = 20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = recipientLine,
                                    fontFamily = CaveatFamily,
                                    fontSize = 26.sp,
                                    color = Color(0xFF4A3528),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = draft.dateText.uppercase(),
                                    fontFamily = CourierPrimeFamily,
                                    fontSize = 9.sp,
                                    letterSpacing = 1.4.sp,
                                    color = Color(0xFF7B614B)
                                )
                            }
                        }

                        // 5. Interactive Wax Seal trigger
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 96.dp)
                                .zIndex(5f)
                                .graphicsLayer {
                                    scaleX = sealScale.value
                                    scaleY = sealScale.value
                                    alpha = sealAlpha.value
                                }
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    enabled = stage == EnvelopeStage.SEALED,
                                    onClick = { openEnvelope() }
                                )
                                .testTag("gift_envelope_seal_button")
                        ) {
                            WaxSealStamp(
                                color = sealColor,
                                emblem = draft.waxEmblem,
                                initialChar = draft.names.ifBlank { draft.title },
                                size = 74.dp,
                                rotationDeg = -6f
                            )
                        }
                    }

                    Spacer(Modifier.height(22.dp))

                    AnimatedVisibility(
                        visible = stage == EnvelopeStage.SEALED,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Text(
                            text = "Tap the wax seal to open",
                            fontFamily = CourierPrimeFamily,
                            fontSize = 12.sp,
                            letterSpacing = 1.2.sp,
                            color = Color(0xFFE7CFA8)
                        )
                    }
                }
            } else {
                // Full unobstructed ticket + voice note reveal
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth()
                        .padding(top = 60.dp, bottom = 16.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = recipientLine,
                        fontFamily = CaveatFamily,
                        fontSize = 26.sp,
                        color = Color(0xFFE7CFA8),
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(10.dp))

                    FlippableTicketStage(
                        isFlipped = isRevealedFlipped,
                        onToggleFlip = { isRevealedFlipped = !isRevealedFlipped },
                        flipButtonTestTag = "gift_envelope_flip_button",
                        frontContent = {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                TicketArtwork(
                                    draft = draft,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .graphicsLayer { translationY = ticketRecoilY.value }
                                )
                                val voicePath = draft.voiceNotePath
                                if (!voicePath.isNullOrBlank()) {
                                    TearableVoiceStub(
                                        voiceNotePath = voicePath,
                                        voiceNoteDurationMs = draft.voiceNoteDurationMs,
                                        colorTheme = draft.colorTheme,
                                        onShowMessage = onShowMessage,
                                        onTicketRecoil = {
                                            scope.launch {
                                                ticketRecoilY.animateTo(-14f, tween(90))
                                                ticketRecoilY.animateTo(
                                                    0f,
                                                    spring(
                                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                                        stiffness = Spring.StiffnessMedium
                                                    )
                                                )
                                            }
                                        },
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                } else if (draft.hasVoiceNote) {
                                    Spacer(Modifier.height(8.dp))
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = Color(0xFFFAF3EA).copy(alpha = 0.12f),
                                        border = BorderStroke(1.dp, Color(0xFFE7CFA8).copy(alpha = 0.35f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.GraphicEq,
                                                contentDescription = null,
                                                tint = Color(0xFFE7CFA8),
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = "Voice note attached to original ticket",
                                                fontFamily = CourierPrimeFamily,
                                                fontSize = 11.sp,
                                                color = Color(0xFFEFE3D2)
                                            )
                                        }
                                    }
                                }
                            }
                        },
                        backContent = {
                            TicketBackArtwork(
                                draft = draft,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    )

                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = draft.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color(0xFFFAF3EA),
                        textAlign = TextAlign.Center
                    )
                    if (draft.backSideNote.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFFFAF3EA).copy(alpha = 0.09f),
                            border = BorderStroke(1.dp, Color(0xFFE7CFA8).copy(alpha = 0.28f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "\"${draft.backSideNote.trim()}\"",
                                fontFamily = CaveatFamily,
                                fontSize = 21.sp,
                                color = Color(0xFFEFE3D2),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(20.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isReceivedGift && onSaveReceivedGift != null) {
                            Button(
                                onClick = { onSaveReceivedGift(draft) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFFE7CFA8),
                                    contentColor = Color(0xFF2B211A)
                                ),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.testTag("gift_envelope_save_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.BookmarkBorder,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Save to Memories")
                            }
                        } else {
                            if (onShareGiftLink != null) {
                                OutlinedButton(
                                    onClick = { triggerShareLink() },
                                    enabled = !isSharingLink,
                                    border = BorderStroke(1.dp, Color(0xFFE7CFA8).copy(alpha = 0.72f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFE7CFA8)),
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.testTag("gift_envelope_send_link_button")
                                ) {
                                    if (isSharingLink) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = Color(0xFFE7CFA8)
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Outlined.Share,
                                            contentDescription = null,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("Share")
                                    }
                                }
                            }
                            Button(
                                onClick = onDismiss,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFFE7CFA8),
                                    contentColor = Color(0xFF2B211A)
                                ),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.testTag("gift_envelope_open_ticket_button")
                            ) {
                                Text("Keep Ticket")
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }
        }
    }

    pendingShareLinkText?.let { shareText ->
        ShareDestinationChoiceDialog(
            title = "Share Gift Envelope",
            subtitle = "Send your sealed gift link right in Chat or to another app.",
            onSendInChat = {
                pendingShareLinkText = null
                onDismiss()
                onSendLinkToChat?.invoke(shareText)
            },
            onShareToOtherApps = {
                pendingShareLinkText = null
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "A Ticket Gift For You: ${draft.title}")
                    putExtra(Intent.EXTRA_TEXT, shareText)
                }
                context.startActivity(Intent.createChooser(shareIntent, "Send Gift Envelope Link"))
            },
            onDismiss = { pendingShareLinkText = null }
        )
    }
}
