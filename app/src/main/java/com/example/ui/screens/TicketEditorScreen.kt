package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.FormatAlignLeft
import androidx.compose.material.icons.automirrored.outlined.FormatAlignRight
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FormatAlignCenter
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.ai.PhotoAiState
import com.example.model.TicketAlign
import com.example.model.TicketColorTheme
import com.example.model.TicketDraft
import com.example.model.TicketFontStyle
import com.example.model.TicketStampSide
import com.example.ui.components.DashedLineHorizontal
import com.example.ui.components.FlippableTicketStage
import com.example.ui.components.StampDecoratorTray
import com.example.ui.components.TearableVoiceStub
import com.example.ui.components.TicketArtwork
import com.example.ui.components.TicketBackArtwork
import com.example.ui.components.VintageOutlinedButton
import com.example.ui.components.VintagePrimaryButton
import com.example.ui.components.VoiceNoteCard
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TicketEditorScreen(
    draft: TicketDraft,
    isSaving: Boolean,
    photoAiState: PhotoAiState,
    onRetryAiVerification: () -> Unit,
    onUpdateDraft: ((TicketDraft) -> TicketDraft) -> Unit,
    onPickPhotoUri: (android.net.Uri) -> Unit,
    onPickMultiplePhotos: (List<android.net.Uri>) -> Unit,
    onOpenCamera: () -> Unit,
    onVoiceNoteAttached: (String, Long) -> Unit,
    onVoiceNoteRemoved: () -> Unit,
    onShowMessage: (String) -> Unit,
    onSaveTicket: () -> Unit,
    onPreviewTicket: () -> Unit,
    onBackToTemplates: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBackToTemplates)

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onPickPhotoUri(uri)
        }
    }

    val multiPhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 4)
    ) { uris ->
        if (uris.isNotEmpty()) {
            onPickMultiplePhotos(uris)
        }
    }

    val isMultiPhotoTemplate = draft.templateType.maxPhotos > 1
    var isTicketFlipped by remember { mutableStateOf(false) }
    val editorScope = rememberCoroutineScope()
    val ticketRecoilY = remember { Animatable(0f) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Minimal Editor Header (back button only)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBackToTemplates,
                modifier = Modifier.testTag("editor_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Back to templates",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Live Flippable Ticket Preview with signature corner Flip Medallion
            item {
                FlippableTicketStage(
                    isFlipped = isTicketFlipped,
                    onToggleFlip = { isTicketFlipped = !isTicketFlipped },
                    flipButtonTestTag = "editor_flip_button",
                    frontContent = {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            TicketArtwork(
                                draft = draft,
                                enablePhotoPanZoom = true,
                                onPhotoTransform = { scale, ox, oy ->
                                    onUpdateDraft {
                                        it.copy(
                                            photoScale = scale,
                                            photoOffsetX = ox,
                                            photoOffsetY = oy
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .graphicsLayer {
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
                                    onTicketRecoil = {
                                        editorScope.launch {
                                            ticketRecoilY.animateTo(-16f, tween(90))
                                            ticketRecoilY.animateTo(
                                                0f,
                                                spring(
                                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                                    stiffness = Spring.StiffnessMedium
                                                )
                                            )
                                        }
                                    },
                                    modifier = Modifier.offset(y = (-6).dp)
                                )
                            }
                        }
                    },
                    backContent = {
                        TicketBackArtwork(
                            draft = draft,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        )
                    }
                )
            }

            // Automatic AI photo verification status
            item {
                AiVerificationBanner(
                    state = photoAiState,
                    hasPhoto = draft.primaryPhotoPath != null,
                    onRetry = onRetryAiVerification
                )
            }

            // Photo Controls
            item {
                val photoCount = draft.photoPaths.size.coerceAtMost(draft.templateType.maxPhotos)
                SectionLabel(
                    if (isMultiPhotoTemplate) "Photographs ($photoCount/${draft.templateType.maxPhotos})"
                    else "Photograph"
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    VintageOutlinedButton(
                        text = when {
                            isMultiPhotoTemplate -> "Select Photos"
                            draft.primaryPhotoPath == null -> "Upload Photo"
                            else -> "Replace Photo"
                        },
                        icon = Icons.Outlined.PhotoLibrary,
                        onClick = {
                            if (isMultiPhotoTemplate) {
                                multiPhotoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            } else {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        },
                        testTag = "editor_upload_photo_button",
                        modifier = Modifier.weight(1f)
                    )
                    VintageOutlinedButton(
                        text = if (isMultiPhotoTemplate && photoCount in 1 until draft.templateType.maxPhotos) {
                            "Next Shot"
                        } else {
                            "Camera"
                        },
                        icon = Icons.Outlined.CameraAlt,
                        onClick = onOpenCamera,
                        testTag = "editor_camera_button",
                        modifier = Modifier.weight(0.75f)
                    )
                }
            }

            item { DashedLineHorizontal(color = MaterialTheme.colorScheme.outlineVariant) }

            // Voice Memory Recorder & Animated Player
            item {
                SectionLabel("Voice Message")
                Spacer(Modifier.height(8.dp))
                VoiceNoteCard(
                    voiceNotePath = draft.voiceNotePath,
                    voiceNoteDurationMs = draft.voiceNoteDurationMs,
                    onVoiceNoteAttached = onVoiceNoteAttached,
                    onVoiceNoteRemoved = onVoiceNoteRemoved,
                    onShowMessage = onShowMessage,
                    compactEmptyPrompt = false
                )
            }

            item { DashedLineHorizontal(color = MaterialTheme.colorScheme.outlineVariant) }

            // Text Fields
            item {
                SectionLabel("Ticket Details")
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = draft.title,
                    onValueChange = { v -> onUpdateDraft { it.copy(title = v) } },
                    label = { Text("Title") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("editor_title_input")
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = draft.names,
                    onValueChange = { v -> onUpdateDraft { it.copy(names = v) } },
                    label = { Text("Names / Artist / Venue") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = draft.location,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Location (AI-verified · locked)") },
                    trailingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = "Location is locked",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("editor_location_locked")
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("editor_date_locked"),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CalendarToday,
                                contentDescription = "Verified date",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = draft.dateText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = "Date is locked",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .weight(0.9f)
                            .testTag("editor_time_locked"),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Schedule,
                                contentDescription = "Verified time",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = draft.timeText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = "Time is locked",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = draft.extraDetail,
                    onValueChange = { v -> onUpdateDraft { it.copy(extraDetail = v) } },
                    label = { Text("Badge / Seat / Gate / Chapter") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = draft.message,
                    onValueChange = { v -> onUpdateDraft { it.copy(message = v) } },
                    label = { Text("Personal message") },
                    placeholder = { Text("Optional note for this memory") },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("editor_message_input")
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = draft.backSideNote,
                    onValueChange = { v -> onUpdateDraft { it.copy(backSideNote = v) } },
                    label = { Text("Back-side journal note") },
                    placeholder = { Text("Private story, quotes, or inside jokes on the reverse side") },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("editor_back_note_input")
                )
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = draft.serialNumber,
                        onValueChange = { v -> onUpdateDraft { it.copy(serialNumber = v) } },
                        label = { Text("Ticket serial number") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(6.dp))
                    IconButton(
                        onClick = {
                            onUpdateDraft {
                                it.copy(serialNumber = TicketDraft.generateSerial(it.templateType.serialPrefix))
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Generate new serial number",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            item { DashedLineHorizontal(color = MaterialTheme.colorScheme.outlineVariant) }

            // Vintage Stamps & Ink Marks
            item {
                SectionLabel("Vintage Stamps & Ink")
                Spacer(Modifier.height(8.dp))
                StampDecoratorTray(
                    stamps = draft.stamps,
                    selectedSide = if (isTicketFlipped) TicketStampSide.BACK else TicketStampSide.FRONT,
                    onSideChanged = { side -> isTicketFlipped = (side == TicketStampSide.BACK) },
                    onUpdateStamps = { updated ->
                        onUpdateDraft { it.copy(stamps = updated) }
                    },
                    dateText = draft.dateText,
                    locationText = draft.location,
                    serialNumber = draft.serialNumber
                )
            }

            item { DashedLineHorizontal(color = MaterialTheme.colorScheme.outlineVariant) }

            // Style Controls
            item {
                SectionLabel("Typography")
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(TicketFontStyle.entries, key = { it.name }) { style ->
                        val active = style == draft.fontStyle
                        Surface(
                            modifier = Modifier.clickable {
                                onUpdateDraft { it.copy(fontStyle = style) }
                            },
                            shape = RoundedCornerShape(50),
                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(
                                1.dp,
                                if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                            )
                        ) {
                            Text(
                                text = style.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                SectionLabel("Alignment")
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TicketAlign.entries.forEach { align ->
                        val active = align == draft.textAlign
                        val icon = when (align) {
                            TicketAlign.START -> Icons.AutoMirrored.Outlined.FormatAlignLeft
                            TicketAlign.CENTER -> Icons.Outlined.FormatAlignCenter
                            TicketAlign.END -> Icons.AutoMirrored.Outlined.FormatAlignRight
                        }
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onUpdateDraft { it.copy(textAlign = align) } },
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = align.label,
                                    tint = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                SectionLabel("Paper Theme")
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(TicketColorTheme.entries, key = { it.name }) { theme ->
                        val active = theme == draft.colorTheme
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.clickable {
                                onUpdateDraft { it.copy(colorTheme = theme) }
                            }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(theme.swatch)
                                    .border(
                                        width = if (active) 2.5.dp else 1.dp,
                                        color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                        shape = CircleShape
                                    )
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = theme.label,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (active) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                EditorSwitchRow("Monochrome film filter", draft.monochrome) { checked ->
                    onUpdateDraft { it.copy(monochrome = checked) }
                }
                EditorSwitchRow("Decorative barcode", draft.showBarcode) { checked ->
                    onUpdateDraft { it.copy(showBarcode = checked) }
                }
                EditorSwitchRow("Decorative QR stamp", draft.showQrCode) { checked ->
                    onUpdateDraft { it.copy(showQrCode = checked) }
                }
            }
        }

        // Bottom Editor Action Bar
        Surface(
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                VintageOutlinedButton(
                    text = "Preview",
                    icon = Icons.Outlined.Download,
                    onClick = onPreviewTicket,
                    testTag = "editor_preview_button",
                    modifier = Modifier.weight(0.9f)
                )
                VintagePrimaryButton(
                    text = when {
                        isSaving -> "Saving..."
                        draft.id != 0L -> "Save Changes"
                        else -> "Save Ticket"
                    },
                    icon = Icons.Outlined.BookmarkBorder,
                    enabled = !isSaving,
                    onClick = onSaveTicket,
                    testTag = "editor_save_button",
                    modifier = Modifier.weight(1.1f)
                )
            }
        }
    }

}

@Composable
private fun AiVerificationBanner(
    state: PhotoAiState,
    hasPhoto: Boolean,
    onRetry: () -> Unit
) {
    val containerColor = when (state) {
        is PhotoAiState.Error -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
        is PhotoAiState.Verified -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.58f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        border = BorderStroke(
            1.dp,
            if (state is PhotoAiState.Error) MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("editor_ai_status_banner")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            when (state) {
                is PhotoAiState.Analyzing -> {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Verifying photo with AI — identifying title, location, date & time…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f)
                    )
                }

                is PhotoAiState.Verified -> {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = "AI verified",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (state.result.isVerified) "Verified automatically by AI" else "Photo checked by AI",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = state.result.verificationNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                is PhotoAiState.Error -> {
                    Icon(
                        imageVector = Icons.Outlined.ErrorOutline,
                        contentDescription = "AI verification error",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = onRetry,
                        modifier = Modifier.testTag("editor_ai_retry_button")
                    ) {
                        Text("Retry", color = MaterialTheme.colorScheme.primary)
                    }
                }

                is PhotoAiState.Idle -> {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = if (hasPhoto) {
                            "Location, date & time are locked to photo verification."
                        } else {
                            "Add a photo to automatically verify title, location, date & time."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.secondary
    )
}

@Composable
private fun EditorSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary
            )
        )
    }
}
