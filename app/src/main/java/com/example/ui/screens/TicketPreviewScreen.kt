package com.example.ui.screens

import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.export.TicketExporter
import com.example.data.chat.E2eeChatEngine
import com.example.data.chat.SharedTicketSnapshot
import com.example.data.local.LocalConversationEntity
import com.example.model.ExportFormat
import com.example.model.TicketDraft
import com.example.ui.components.CapturableTicketContainer
import com.example.ui.components.DoodlePadDialog
import com.example.ui.components.FlippableTicketStage
import com.example.ui.components.GiftEnvelopeRevealDialog
import com.example.ui.components.LocalRequestUnlockTicketCodes
import com.example.ui.components.LocalTicketCodesUnlocked
import com.example.ui.components.PaperGrainOverlay
import com.example.ui.components.ShareDestinationChoiceDialog
import com.example.ui.components.TearableVoiceStub
import com.example.ui.components.TicketBackArtwork
import com.example.ui.components.VintageOutlinedButton
import com.example.ui.components.VintagePrimaryButton
import com.example.ui.components.captureViewToHighResBitmap
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun TicketPreviewScreen(
    draft: TicketDraft,
    defaultExportFormat: ExportFormat,
    onSave: () -> Unit,
    onEdit: () -> Unit,
    onToggleFavorite: () -> Unit,
    onUpdateBackSideNote: (String) -> Unit,
    onUpdateDoodles: (String) -> Unit = {},
    onVoiceNoteAttached: (String, Long) -> Unit,
    onVoiceNoteRemoved: () -> Unit,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    autoTearVoice: Boolean = false,
    onAutoTearVoiceConsumed: () -> Unit = {},
    isSignedIn: Boolean = false,
    onSignInWithGoogle: () -> Unit = {},
    onShareGiftLink: (TicketDraft, (String?) -> Unit) -> Unit = { _, done -> done(null) },
    onSendToChat: (String) -> Unit = {},
    e2eeEngine: E2eeChatEngine? = null,
    currentUserId: String? = null,
    onSentToConversation: (LocalConversationEntity) -> Unit = {}
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var ticketHostView by remember { mutableStateOf<View?>(null) }
    var isExporting by remember { mutableStateOf(false) }
    var revealed by remember { mutableStateOf(false) }
    var isFlipped by remember { mutableStateOf(false) }
    var showBackNoteDialog by remember { mutableStateOf(false) }
    var showDoodlePad by remember { mutableStateOf(false) }
    var showGiftEnvelope by remember { mutableStateOf(false) }
    var showShareChoiceDialog by remember { mutableStateOf(false) }
    var backNoteDraft by remember(draft.id, draft.backSideNote) { mutableStateOf(draft.backSideNote) }
    val ticketRecoilY = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        delay(80)
        revealed = true
    }

    fun export(format: ExportFormat, shareAfter: Boolean = false) {
        val view = ticketHostView ?: run {
            onShowMessage("Still Rendering | Your ticket preview is finishing up. Please try again in a moment.")
            return
        }
        scope.launch {
            isExporting = true
            val bitmap = captureViewToHighResBitmap(view, scaleFactor = 2.4f)
            if (bitmap == null) {
                isExporting = false
                onShowMessage("Preview Error | Could not capture your ticket image right now. Please try again.")
                return@launch
            }
            val result = TicketExporter.saveAndPrepareShare(
                context = context,
                bitmap = bitmap,
                ticketTitle = draft.title,
                serialNumber = draft.serialNumber,
                format = format
            )
            bitmap.recycle()
            isExporting = false
            if (shareAfter && result.success && result.shareUri != null && result.mimeType != null) {
                onShowMessage("Ready to Share | Opening share menu with your ticket image and details.")
                TicketExporter.launchShareSheet(
                    context = context,
                    uri = result.shareUri,
                    mimeType = result.mimeType,
                    title = draft.title,
                    detailedText = TicketExporter.buildShareText(draft)
                )
            } else {
                onShowMessage(result.displayMessage)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        PaperGrainOverlay(
            modifier = Modifier.fillMaxSize(),
            dotColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.03f)
        )

        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("preview_back_button")) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                val codesUnlocked = LocalTicketCodesUnlocked.current
                val onUnlockCodes = LocalRequestUnlockTicketCodes.current
                Text(
                    text = if (codesUnlocked) draft.serialNumber else "•••• •••• ••••",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.clickable(enabled = !codesUnlocked && onUnlockCodes != null) {
                        onUnlockCodes?.invoke()
                    }
                )
                Row {
                    if (draft.id != 0L) {
                        IconButton(onClick = onToggleFavorite) {
                            Icon(
                                imageVector = if (draft.isFavorite) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = "Toggle favourite",
                                tint = if (draft.isFavorite) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                    IconButton(onClick = onEdit, modifier = Modifier.testTag("preview_edit_button")) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Edit ticket",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Vintage Ticket Slot Lip Decoration
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.55f)
                        .height(6.dp)
                        .background(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                            RoundedCornerShape(50)
                        )
                )
                Spacer(Modifier.height(14.dp))

                // Interactive 3D Flippable Ticket Container with Corner Flip Medallion
                AnimatedVisibility(
                    visible = revealed,
                    enter = fadeIn() + slideInVertically(
                        initialOffsetY = { -it / 4 },
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessLow
                        )
                    )
                ) {
                    FlippableTicketStage(
                        isFlipped = isFlipped,
                        onToggleFlip = { isFlipped = !isFlipped },
                        flipButtonTestTag = "preview_flip_button",
                        modifier = Modifier.testTag("preview_flippable_ticket"),
                        frontContent = {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                CapturableTicketContainer(
                                    draft = draft,
                                    onViewReady = { ticketHostView = it },
                                    modifier = Modifier.graphicsLayer {
                                        translationY = ticketRecoilY.value
                                    }
                                )
                                val voicePath = draft.voiceNotePath
                                if (!voicePath.isNullOrBlank()) {
                                    TearableVoiceStub(
                                        voiceNotePath = voicePath,
                                        voiceNoteDurationMs = draft.voiceNoteDurationMs,
                                        colorTheme = draft.colorTheme,
                                        onShowMessage = onShowMessage,
                                        autoTearAndPlay = autoTearVoice,
                                        onAutoTearConsumed = onAutoTearVoiceConsumed,
                                        onTicketRecoil = {
                                            scope.launch {
                                                ticketRecoilY.animateTo(-18f, tween(90))
                                                ticketRecoilY.animateTo(
                                                    0f,
                                                    spring(
                                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                                        stiffness = Spring.StiffnessMedium
                                                    )
                                                )
                                            }
                                        },
                                        modifier = Modifier
                                            .padding(horizontal = 8.dp)
                                            .offset(y = (-10).dp)
                                    )
                                }
                            }
                        },
                        backContent = {
                            TicketBackArtwork(
                                draft = draft,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(8.dp)
                            )
                        }
                    )
                }

                Spacer(Modifier.height(12.dp))

                // Back-Side Note, Ink Doodle & Gift Reveal Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        modifier = Modifier
                            .clickable {
                                backNoteDraft = draft.backSideNote
                                showBackNoteDialog = true
                            }
                            .testTag("preview_edit_back_note_button"),
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.EditNote,
                                contentDescription = "Edit back-side note",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = if (draft.backSideNote.isBlank()) "Note" else "Edit Note",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .clickable { showDoodlePad = true }
                            .testTag("preview_draw_doodle_button"),
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Brush,
                                contentDescription = "Draw ink doodle on back",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "Doodle",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .clickable { showGiftEnvelope = true }
                            .testTag("preview_gift_reveal_button"),
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CardGiftcard,
                                contentDescription = "Open gift envelope reveal",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "Gift",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                // Export Actions Card
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "EXPORT & KEEP",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Spacer(Modifier.height(10.dp))

                        if (isExporting) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "Developing your ticket print...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                VintageOutlinedButton(
                                    text = "Share",
                                    icon = Icons.Outlined.Share,
                                    onClick = { showShareChoiceDialog = true },
                                    testTag = "preview_share_button",
                                    modifier = Modifier.weight(1f)
                                )
                                if (draft.id == 0L) {
                                    VintagePrimaryButton(
                                        text = "Save Ticket",
                                        icon = Icons.Outlined.BookmarkBorder,
                                        onClick = onSave,
                                        testTag = "preview_save_button",
                                        modifier = Modifier.weight(1f)
                                    )
                                } else {
                                    VintagePrimaryButton(
                                        text = "Download",
                                        icon = Icons.Outlined.Download,
                                        onClick = { export(defaultExportFormat, shareAfter = false) },
                                        testTag = "preview_download_button",
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }

        if (showBackNoteDialog) {
            AlertDialog(
                onDismissRequest = { showBackNoteDialog = false },
                title = { Text("Back-Side Journal Note") },
                text = {
                    OutlinedTextField(
                        value = backNoteDraft,
                        onValueChange = { backNoteDraft = it },
                        placeholder = { Text("Write a memory, quote, or story for the reverse side...") },
                        minLines = 4,
                        maxLines = 8,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("preview_back_note_dialog_input")
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            onUpdateBackSideNote(backNoteDraft.trim())
                            isFlipped = true
                            showBackNoteDialog = false
                        },
                        modifier = Modifier.testTag("preview_back_note_save_button")
                    ) {
                        Text("Save Note", color = MaterialTheme.colorScheme.primary)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showBackNoteDialog = false }) {
                        Text("Cancel")
                    }
                }
            )
        }

        if (showDoodlePad) {
            DoodlePadDialog(
                draft = draft,
                onSave = { serialized ->
                    onUpdateDoodles(serialized)
                    isFlipped = true
                    showDoodlePad = false
                },
                onDismiss = { showDoodlePad = false }
            )
        }

        if (showShareChoiceDialog) {
            val ticketShareText = remember(draft) { TicketExporter.buildShareText(draft) }
            val ticketSnapshot = remember(draft) {
                SharedTicketSnapshot(
                    ticketId = draft.id.toString(),
                    title = draft.title.ifBlank { draft.templateType.displayName },
                    subtitle = draft.names.ifBlank { draft.extraDetail },
                    dateLabel = draft.dateText,
                    location = draft.location,
                    themeName = draft.colorTheme.name,
                    categoryName = draft.templateType.shortName,
                    unlockCode = draft.serialNumber
                )
            }
            ShareDestinationChoiceDialog(
                title = "Share Ticket",
                subtitle = "Send privately to your friends first, or share to another app.",
                shareText = ticketShareText,
                ticketSnapshot = ticketSnapshot,
                e2eeEngine = e2eeEngine,
                currentUserId = currentUserId,
                onSignInWithGoogle = onSignInWithGoogle,
                onSentToConversation = onSentToConversation,
                onDownload = { export(defaultExportFormat, shareAfter = false) },
                onShowToast = onShowMessage,
                onSendInChat = { onSendToChat(ticketShareText) },
                onShareToOtherApps = { export(defaultExportFormat, shareAfter = true) },
                onDismiss = { showShareChoiceDialog = false }
            )
        }

        if (showGiftEnvelope) {
            GiftEnvelopeRevealDialog(
                draft = draft,
                isSignedIn = isSignedIn,
                onSignInWithGoogle = onSignInWithGoogle,
                onShareGiftLink = onShareGiftLink,
                onSendLinkToChat = onSendToChat,
                onShowMessage = onShowMessage,
                onDismiss = { showGiftEnvelope = false }
            )
        }
    }
}
