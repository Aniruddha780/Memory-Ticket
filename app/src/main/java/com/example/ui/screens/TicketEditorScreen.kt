package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.FormatAlignLeft
import androidx.compose.material.icons.automirrored.outlined.FormatAlignRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FormatAlignCenter
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ai.PhotoAiState
import com.example.model.ScrapbookAlbum
import com.example.model.TicketAlign
import com.example.model.TicketColorTheme
import com.example.model.TicketDraft
import com.example.model.TicketFontStyle
import com.example.ui.components.FlippableTicketStage
import com.example.ui.components.GlassNavItem
import com.example.ui.components.LiquidGlassBottomBar
import com.example.ui.components.StampDecoratorTray
import com.example.ui.components.StudioSectionGroup
import com.example.ui.components.TearableVoiceStub
import com.example.ui.components.TicketArtwork
import com.example.ui.components.TicketBackArtwork
import com.example.ui.components.TicketCreativeStudioSection
import com.example.ui.components.VintageOutlinedButton
import com.example.ui.components.VoiceNoteCard
import kotlinx.coroutines.launch

private const val SECTION_DETAILS = "details"
private const val SECTION_STYLE = "style"
private const val SECTION_DECOR = "decor"
private const val SECTION_EXTRAS = "extras"

private const val INDEX_DETAILS = 1
private const val INDEX_STYLE = 4
private const val INDEX_DECOR = 7
private const val INDEX_EXTRAS = 9

private val EditorBottomBarItems = listOf(
    GlassNavItem(SECTION_DETAILS, "Details", Icons.Outlined.Edit, Icons.Filled.Edit, "editor_tab_details"),
    GlassNavItem(SECTION_STYLE, "Style", Icons.Outlined.Palette, Icons.Filled.Palette, "editor_tab_style"),
    GlassNavItem(SECTION_DECOR, "Decor", Icons.Outlined.AutoAwesome, Icons.Filled.AutoAwesome, "editor_tab_decor"),
    GlassNavItem(SECTION_EXTRAS, "Extras", Icons.Outlined.Tune, Icons.Filled.Tune, "editor_tab_extras")
)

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
    @Suppress("UNUSED_PARAMETER") onPreviewTicket: () -> Unit,
    onBackToTemplates: () -> Unit,
    albums: List<ScrapbookAlbum> = emptyList(),
    onCreateAlbum: () -> Unit = {},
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
    val listState = rememberLazyListState()
    val ticketRecoilY = remember { Animatable(0f) }

    val activeSection by remember {
        derivedStateOf {
            val firstVisible = listState.firstVisibleItemIndex
            when {
                firstVisible >= INDEX_EXTRAS -> SECTION_EXTRAS
                firstVisible >= INDEX_DECOR -> SECTION_DECOR
                firstVisible >= INDEX_STYLE -> SECTION_STYLE
                else -> SECTION_DETAILS
            }
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Editor Top Header: Back button on left, template title, Save button on right (no Preview button)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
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
                Text(
                    text = draft.templateType.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp)
                )
                Button(
                    onClick = onSaveTicket,
                    enabled = !isSaving,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("editor_save_button")
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Saving",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.BookmarkBorder,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Save",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            // ALL editing features in one smooth scrollable list, with the live ticket scrolling naturally at the top
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 112.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Index 0: Live flippable ticket preview (scrolls naturally so full screen is available for editing)
                item(key = "editor_ticket_preview") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 4.dp)
                            .testTag("editor_preview_stage")
                    ) {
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
                                            modifier = Modifier.offset(y = (-6).dp)
                                        )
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
                    }
                }

                // Index 1: DETAILS — AI Verification Banner
                item(key = "section_details_ai") {
                    AiVerificationBanner(
                        state = photoAiState,
                        hasPhoto = draft.primaryPhotoPath != null,
                        onRetry = onRetryAiVerification
                    )
                }

                // Index 2: DETAILS — Photographs
                item(key = "section_details_photos") {
                    val photoCount = draft.photoPaths.size.coerceAtMost(draft.templateType.maxPhotos)
                    SectionLabel(
                        if (isMultiPhotoTemplate) "Photographs ($photoCount/${draft.templateType.maxPhotos})"
                        else "Photograph"
                    )
                    Spacer(Modifier.height(6.dp))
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

                // Index 3: DETAILS — Ticket Info Fields
                item(key = "section_details_fields") {
                    SectionLabel("Ticket Info")
                    Spacer(Modifier.height(8.dp))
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
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 13.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CalendarToday,
                                    contentDescription = "Verified date",
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = draft.dateText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = Icons.Outlined.Lock,
                                    contentDescription = "Date is locked",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                    modifier = Modifier.size(13.dp)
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
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 13.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Schedule,
                                    contentDescription = "Verified time",
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = draft.timeText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = Icons.Outlined.Lock,
                                    contentDescription = "Time is locked",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                    modifier = Modifier.size(13.dp)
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
                    val codesUnlocked = com.example.ui.components.LocalTicketCodesUnlocked.current
                    val onUnlockCodes = com.example.ui.components.LocalRequestUnlockTicketCodes.current
                    val onLockCodes = com.example.ui.components.LocalLockTicketCodes.current
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = if (codesUnlocked) draft.serialNumber else "••••••••••••",
                            onValueChange = { v ->
                                if (codesUnlocked) {
                                    val cleaned = TicketDraft.normalizeCodeInput(v)
                                    onUpdateDraft { it.copy(serialNumber = cleaned) }
                                }
                            },
                            readOnly = !codesUnlocked,
                            label = { Text("Unique ID (12-char Code 128 & QR)") },
                            supportingText = {
                                Text(
                                    text = if (codesUnlocked) {
                                        "Shared by both barcode and QR code. Duplicates are auto-replaced."
                                    } else {
                                        "Tap lock icon to unlock with device security. Duplicates are auto-replaced."
                                    },
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            trailingIcon = {
                                IconButton(
                                    onClick = {
                                        if (codesUnlocked) onLockCodes?.invoke() else onUnlockCodes?.invoke()
                                    },
                                    modifier = Modifier.testTag("editor_toggle_code_lock_button")
                                ) {
                                    Icon(
                                        imageVector = if (codesUnlocked) Icons.Outlined.LockOpen else Icons.Outlined.Lock,
                                        contentDescription = if (codesUnlocked) "Hide unique ID" else "Unlock unique ID with device security",
                                        tint = if (codesUnlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("editor_unique_code_input")
                        )
                        Spacer(Modifier.width(6.dp))
                        IconButton(
                            onClick = {
                                onUpdateDraft {
                                    it.copy(serialNumber = TicketDraft.generateUniqueCode())
                                }
                            },
                            modifier = Modifier.testTag("editor_regenerate_code_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = "Generate new unique 12-character code",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                // Index 4: STYLE — Paper Theme
                item(key = "section_style_theme") {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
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
                }

                // Index 5: STYLE — Typography & Alignment
                item(key = "section_style_typography") {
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
                    Spacer(Modifier.height(12.dp))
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
                }

                // Index 6: STYLE — Film Filter, Paper Texture, Ticket Edge, Embossed Foil Border
                item(key = "section_style_studio") {
                    TicketCreativeStudioSection(
                        draft = draft,
                        albums = albums,
                        onUpdateDraft = onUpdateDraft,
                        onCreateAlbum = onCreateAlbum,
                        sectionGroup = StudioSectionGroup.STYLE
                    )
                }

                // Index 7: DECOR — Vintage Back Stamp
                item(key = "section_decor_stamps") {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                    SectionLabel("Vintage Back Stamp")
                    Spacer(Modifier.height(8.dp))
                    StampDecoratorTray(
                        stamps = draft.stamps,
                        onUpdateStamps = { updated ->
                            onUpdateDraft { it.copy(stamps = updated) }
                        },
                        onStampEdited = { isTicketFlipped = true },
                        dateText = draft.dateText,
                        locationText = draft.location,
                        serialNumber = draft.serialNumber
                    )
                }

                // Index 8: DECOR — Washi Tape, Corner Sticker, Wax Seal, Back-Side Ink Doodle
                item(key = "section_decor_studio") {
                    TicketCreativeStudioSection(
                        draft = draft,
                        albums = albums,
                        onUpdateDraft = onUpdateDraft,
                        onCreateAlbum = onCreateAlbum,
                        sectionGroup = StudioSectionGroup.DECOR
                    )
                }

                // Index 9: EXTRAS — Voice Message
                item(key = "section_extras_voice") {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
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

                // Index 10: EXTRAS — Mood Tag, Scrapbook Album, Upcoming Event Countdown
                item(key = "section_extras_studio") {
                    TicketCreativeStudioSection(
                        draft = draft,
                        albums = albums,
                        onUpdateDraft = onUpdateDraft,
                        onCreateAlbum = onCreateAlbum,
                        sectionGroup = StudioSectionGroup.EXTRAS
                    )
                }

                // Index 11: EXTRAS — Decorative barcode & QR stamp switches
                item(key = "section_extras_switches") {
                    EditorSwitchRow("Decorative barcode", draft.showBarcode) { checked ->
                        onUpdateDraft { it.copy(showBarcode = checked) }
                    }
                    EditorSwitchRow("Decorative QR stamp", draft.showQrCode) { checked ->
                        onUpdateDraft { it.copy(showQrCode = checked) }
                    }
                }
            }
        }

        // Floating Liquid Glass bottom bar (matches 1st & 2nd bottom bars) to jump straight to any editing section
        LiquidGlassBottomBar(
            items = EditorBottomBarItems,
            currentRoute = activeSection,
            onSelectRoute = { section ->
                val targetIndex = when (section) {
                    SECTION_DETAILS -> INDEX_DETAILS
                    SECTION_STYLE -> INDEX_STYLE
                    SECTION_DECOR -> INDEX_DECOR
                    SECTION_EXTRAS -> INDEX_EXTRAS
                    else -> INDEX_DETAILS
                }
                editorScope.launch {
                    listState.animateScrollToItem(targetIndex)
                }
            },
            applyNavBarPadding = false,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .testTag("editor_glass_bottom_bar")
        )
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
