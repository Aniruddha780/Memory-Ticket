package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Report
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.chat.DeliveryStatuses
import com.example.data.chat.E2eeChatEngine
import com.example.data.chat.PayloadKinds
import com.example.data.chat.ReactionsCodec
import com.example.data.chat.SafetyNumberInfo
import com.example.data.chat.SharedTicketSnapshot
import com.example.data.local.LocalConversationEntity
import com.example.data.local.LocalMessageEntity
import com.example.model.TicketDraft
import com.example.ui.components.ChatAvatar
import com.example.ui.components.ChatPalette
import com.example.ui.components.DisappearingTimerDialog
import com.example.ui.components.PaperGrainOverlay
import com.example.ui.components.ReportUserDialog
import com.example.ui.components.SafetyNumberDialog
import com.example.ui.components.TicketPickerDialog
import com.example.ui.theme.CourierPrimeFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val QUICK_REACTIONS = listOf("❤️", "👍", "😂", "✨", "🥹", "🔥")

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatThreadScreen(
    e2eeEngine: E2eeChatEngine,
    conversation: LocalConversationEntity,
    currentUserId: String,
    availableTickets: List<TicketDraft>,
    onShowMessage: (String) -> Unit,
    onOpenDeepLink: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var pageLimit by remember(conversation.id) { mutableIntStateOf(40) }
    val liveConvo by e2eeEngine.observeConversation(conversation.id)
        .collectAsStateWithLifecycle(initialValue = conversation)
    val activeConvo = liveConvo ?: conversation

    val messages by e2eeEngine.observeMessages(conversation.id, pageLimit)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val totalCount by e2eeEngine.observeMessageCount(conversation.id)
        .collectAsStateWithLifecycle(initialValue = 0)

    var composerText by remember { mutableStateOf("") }
    var replyTarget by remember { mutableStateOf<LocalMessageEntity?>(null) }
    var editingTarget by remember { mutableStateOf<LocalMessageEntity?>(null) }
    var actionTarget by remember { mutableStateOf<LocalMessageEntity?>(null) }
    var fullscreenImagePath by remember { mutableStateOf<String?>(null) }

    var showOverflowMenu by remember { mutableStateOf(false) }
    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<LocalMessageEntity>>(emptyList()) }

    var showSafetyDialog by remember { mutableStateOf(false) }
    var safetyInfo by remember { mutableStateOf<SafetyNumberInfo?>(null) }
    var loadingSafety by remember { mutableStateOf(false) }
    var showTimerDialog by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var showTicketPicker by remember { mutableStateOf(false) }
    var showBlockConfirm by remember { mutableStateOf(false) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val reply = replyTarget
            replyTarget = null
            scope.launch {
                e2eeEngine.sendImageMessage(activeConvo.id, uri, composerText, reply)
                    .onSuccess { composerText = "" }
                    .onFailure { onShowMessage(it.message ?: "Could not send encrypted photo.") }
            }
        }
    }

    BackHandler(enabled = showSearchBar || fullscreenImagePath != null) {
        when {
            fullscreenImagePath != null -> fullscreenImagePath = null
            showSearchBar -> {
                showSearchBar = false
                searchQuery = ""
            }
        }
    }

    DisposableEffect(activeConvo.id) {
        e2eeEngine.setActiveConversation(activeConvo.id)
        scope.launch { e2eeEngine.refreshPeerPresence(activeConvo.id) }
        onDispose {
            e2eeEngine.setActiveConversation(null)
            scope.launch { e2eeEngine.setTyping(activeConvo.id, false) }
        }
    }

    var typingExpired by remember(activeConvo.typingUserName, activeConvo.typingUpdatedMs) {
        mutableStateOf(
            activeConvo.typingUserName.isBlank() ||
                (System.currentTimeMillis() - activeConvo.typingUpdatedMs >= 7_000L)
        )
    }
    LaunchedEffect(activeConvo.typingUserName, activeConvo.typingUpdatedMs) {
        if (activeConvo.typingUserName.isNotBlank()) {
            val remaining = 7_000L - (System.currentTimeMillis() - activeConvo.typingUpdatedMs)
            if (remaining > 0L) {
                typingExpired = false
                delay(remaining)
            }
            typingExpired = true
        } else {
            typingExpired = true
        }
    }
    val isTyping = activeConvo.typingUserName.isNotBlank() && !typingExpired

    LaunchedEffect(messages.size, isTyping, showSearchBar, totalCount) {
        if (!showSearchBar && (messages.isNotEmpty() || isTyping)) {
            val loadMoreOffset = if (totalCount > messages.size) 1 else 0
            val headerPillOffset = 1
            val typingOffset = if (isTyping) 1 else 0
            val lastIndex = (loadMoreOffset + headerPillOffset + messages.size + typingOffset - 1).coerceAtLeast(0)
            listState.animateScrollToItem(lastIndex)
        }
    }

    // Continuous heartbeat typing indicator (metadata only, zero message content)
    LaunchedEffect(composerText.isNotBlank(), activeConvo.id) {
        if (composerText.isNotBlank()) {
            while (true) {
                e2eeEngine.setTyping(activeConvo.id, true)
                delay(3_000)
            }
        } else {
            e2eeEngine.setTyping(activeConvo.id, false)
        }
    }

    LaunchedEffect(searchQuery, showSearchBar) {
        if (!showSearchBar || searchQuery.isBlank()) {
            searchResults = emptyList()
            return@LaunchedEffect
        }
        delay(180)
        searchResults = e2eeEngine.searchMessages(activeConvo.id, searchQuery)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ChatPalette.Background)
            .imePadding()
    ) {
        PaperGrainOverlay(
            modifier = Modifier.fillMaxSize(),
            dotColor = ChatPalette.PrimaryBrown.copy(alpha = 0.022f)
        )

        Column(modifier = Modifier.fillMaxSize()) {
            // Top Bar
            Surface(
                color = ChatPalette.Background,
                shadowElevation = 0.dp
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("chat_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = "Back to inbox",
                                tint = ChatPalette.PrimaryBrown
                            )
                        }

                        if (activeConvo.isGroup) {
                            Surface(
                                shape = CircleShape,
                                color = ChatPalette.SecondaryBrown,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Outlined.Groups, contentDescription = "${activeConvo.title} group", tint = ChatPalette.Background, modifier = Modifier.size(20.dp))
                                }
                            }
                        } else {
                            ChatAvatar(
                                name = activeConvo.title,
                                photoUrl = activeConvo.peerPhotoUrl,
                                sizeDp = 40
                            )
                        }

                        Spacer(Modifier.width(10.dp))

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    if (!activeConvo.isGroup && activeConvo.peerUid.isNotBlank()) {
                                        showSafetyDialog = true
                                        loadingSafety = true
                                        scope.launch {
                                            safetyInfo = e2eeEngine.getSafetyNumber(activeConvo.peerUid, activeConvo.title)
                                            loadingSafety = false
                                        }
                                    }
                                }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = activeConvo.title,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = ChatPalette.PrimaryBrown,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (activeConvo.isVerified) {
                                    Spacer(Modifier.width(4.dp))
                                    Icon(
                                        Icons.Outlined.VerifiedUser,
                                        contentDescription = "Verified contact",
                                        tint = ChatPalette.VerifiedSage,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                            Text(
                                text = when {
                                    isTyping -> "${activeConvo.typingUserName} is typing…"
                                    activeConvo.isGroup -> "${activeConvo.memberUidsCsv.split(',').count { it.isNotBlank() }} members · Encrypted"
                                    activeConvo.peerOnline -> "Online · Encrypted"
                                    activeConvo.peerLastSeenMs > 0L -> "Last seen ${formatTimeShort(activeConvo.peerLastSeenMs)}"
                                    else -> "End-to-end encrypted"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isTyping || activeConvo.peerOnline) ChatPalette.VerifiedSage else ChatPalette.SecondaryBrown,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        IconButton(
                            onClick = { showSearchBar = !showSearchBar; if (!showSearchBar) searchQuery = "" },
                            modifier = Modifier.testTag("chat_search_button")
                        ) {
                            Icon(Icons.Outlined.Search, contentDescription = "Search messages", tint = ChatPalette.PrimaryBrown)
                        }

                        Box {
                            IconButton(
                                onClick = { showOverflowMenu = true },
                                modifier = Modifier.testTag("chat_menu_button")
                            ) {
                                Icon(Icons.Outlined.MoreVert, contentDescription = "Chat options", tint = ChatPalette.PrimaryBrown)
                            }
                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false },
                                containerColor = ChatPalette.Background
                            ) {
                                if (!activeConvo.isGroup && activeConvo.peerUid.isNotBlank()) {
                                    DropdownMenuItem(
                                        text = { Text("Verify safety number", color = ChatPalette.PrimaryBrown) },
                                        leadingIcon = { Icon(Icons.Outlined.Shield, contentDescription = null, tint = ChatPalette.VerifiedSage) },
                                        onClick = {
                                            showOverflowMenu = false
                                            showSafetyDialog = true
                                            loadingSafety = true
                                            scope.launch {
                                                safetyInfo = e2eeEngine.getSafetyNumber(activeConvo.peerUid, activeConvo.title)
                                                loadingSafety = false
                                            }
                                        },
                                        modifier = Modifier.testTag("menu_verify_safety_number")
                                    )
                                }
                                DropdownMenuItem(
                                    text = {
                                        val label = if (activeConvo.disappearingSeconds > 0L)
                                            "Disappearing: ${formatTimerLabel(activeConvo.disappearingSeconds)}"
                                        else "Disappearing messages"
                                        Text(label, color = ChatPalette.PrimaryBrown)
                                    },
                                    leadingIcon = { Icon(Icons.Outlined.Timer, contentDescription = null, tint = ChatPalette.PrimaryBrown) },
                                    onClick = {
                                        showOverflowMenu = false
                                        showTimerDialog = true
                                    },
                                    modifier = Modifier.testTag("menu_disappearing_timer")
                                )
                                if (!activeConvo.isGroup && activeConvo.peerUid.isNotBlank()) {
                                    DropdownMenuItem(
                                        text = { Text(if (activeConvo.isBlocked) "Unblock user" else "Block user", color = ChatPalette.WarningTerracotta) },
                                        leadingIcon = { Icon(Icons.Outlined.Block, contentDescription = null, tint = ChatPalette.WarningTerracotta) },
                                        onClick = {
                                            showOverflowMenu = false
                                            if (activeConvo.isBlocked) {
                                                scope.launch { e2eeEngine.unblockPeer(activeConvo.peerUid) }
                                            } else {
                                                showBlockConfirm = true
                                            }
                                        },
                                        modifier = Modifier.testTag("menu_block_user")
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Report user", color = ChatPalette.WarningTerracotta) },
                                        leadingIcon = { Icon(Icons.Outlined.Report, contentDescription = null, tint = ChatPalette.WarningTerracotta) },
                                        onClick = {
                                            showOverflowMenu = false
                                            showReportDialog = true
                                        },
                                        modifier = Modifier.testTag("menu_report_user")
                                    )
                                }
                            }
                        }
                    }

                    // Search Bar
                    AnimatedVisibility(visible = showSearchBar, enter = fadeIn(), exit = fadeOut()) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search decrypted local history…", color = ChatPalette.MutedBrown, fontSize = 13.sp) },
                            trailingIcon = {
                                IconButton(onClick = { showSearchBar = false; searchQuery = "" }) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Close search", tint = ChatPalette.SecondaryBrown)
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ChatPalette.PrimaryBrown,
                                unfocusedBorderColor = ChatPalette.SubtleBorder,
                                focusedContainerColor = ChatPalette.CardCream,
                                unfocusedContainerColor = ChatPalette.CardCream,
                                focusedTextColor = ChatPalette.PrimaryBrown,
                                unfocusedTextColor = ChatPalette.PrimaryBrown
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                                .testTag("chat_search_input")
                        )
                    }

                    HorizontalDivider(color = ChatPalette.SoftDivider)
                }
            }

            // Security Key Changed Warning Banner
            if (activeConvo.identityChanged) {
                Surface(
                    color = ChatPalette.WarningBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            showSafetyDialog = true
                            loadingSafety = true
                            scope.launch {
                                safetyInfo = e2eeEngine.getSafetyNumber(activeConvo.peerUid, activeConvo.title)
                                loadingSafety = false
                            }
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = ChatPalette.WarningTerracotta, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Security key changed for ${activeConvo.title}. Tap to verify safety number.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ChatPalette.WarningTerracotta
                        )
                    }
                }
            }

            // Message List (Paginated local history)
            val displayList = if (showSearchBar && searchQuery.isNotBlank()) searchResults else messages
            val latestOutgoingId = remember(displayList, currentUserId) {
                displayList.lastOrNull { it.senderUid == currentUserId && !it.isDeleted }?.id
            }
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!showSearchBar && totalCount > messages.size) {
                    item {
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            TextButton(
                                onClick = { pageLimit += 40 },
                                modifier = Modifier.testTag("load_older_messages_button")
                            ) {
                                Text("Load earlier messages", color = ChatPalette.SecondaryBrown)
                            }
                        }
                    }
                }

                // Encryption notice pill
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp), contentAlignment = Alignment.Center) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ChatPalette.CardCream,
                            border = BorderStroke(1.dp, ChatPalette.SoftDivider)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Outlined.Lock, contentDescription = null, tint = ChatPalette.VerifiedSage, modifier = Modifier.size(12.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = buildString {
                                        append("Messages are Signal-encrypted end-to-end")
                                        if (activeConvo.disappearingSeconds > 0L) {
                                            append(" · Disappears in ${formatTimerLabel(activeConvo.disappearingSeconds)}")
                                        }
                                    },
                                    fontSize = 11.sp,
                                    color = ChatPalette.SecondaryBrown
                                )
                            }
                        }
                    }
                }

                items(displayList, key = { it.id }) { msg ->
                    val isMine = msg.senderUid == currentUserId
                    MessageBubble(
                        message = msg,
                        isMine = isMine,
                        isGroup = activeConvo.isGroup,
                        isLatestOutgoing = isMine && msg.id == latestOutgoingId,
                        currentUserId = currentUserId,
                        onLongClick = { actionTarget = msg },
                        onImageClick = { path -> fullscreenImagePath = path },
                        onToggleReaction = { emoji ->
                            scope.launch { e2eeEngine.toggleReaction(activeConvo.id, msg.id, emoji) }
                        },
                        onOpenDeepLink = onOpenDeepLink
                    )
                }

                // Instagram-style animated 3-dot Typing Bubble inside message feed
                if (isTyping && !showSearchBar) {
                    item(key = "typing_indicator_bubble") {
                        TypingIndicatorBubble(
                            typingName = activeConvo.typingUserName,
                            photoUrl = if (activeConvo.isGroup) "" else activeConvo.peerPhotoUrl
                        )
                    }
                }
            }

            // Reply / Edit Preview Bar
            AnimatedVisibility(visible = replyTarget != null || editingTarget != null) {
                Surface(
                    color = ChatPalette.CardCream,
                    border = BorderStroke(1.dp, ChatPalette.SoftDivider),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (editingTarget != null) Icons.Outlined.Edit else Icons.AutoMirrored.Outlined.Reply,
                            contentDescription = null,
                            tint = ChatPalette.PrimaryBrown,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (editingTarget != null) "Editing message" else "Replying to ${replyTarget?.senderName ?: ""}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = ChatPalette.PrimaryBrown
                            )
                            Text(
                                text = (editingTarget ?: replyTarget)?.bodyText.orEmpty().ifBlank { "Attachment" },
                                style = MaterialTheme.typography.bodySmall,
                                color = ChatPalette.SecondaryBrown,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { replyTarget = null; editingTarget = null; composerText = "" }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Cancel", tint = ChatPalette.SecondaryBrown)
                        }
                    }
                }
            }

            // Composer Bar
            Surface(
                color = ChatPalette.Background,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    HorizontalDivider(color = ChatPalette.SoftDivider)
                    if (activeConvo.isBlocked) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("You blocked this user.", color = ChatPalette.SecondaryBrown)
                            TextButton(onClick = { scope.launch { e2eeEngine.unblockPeer(activeConvo.peerUid) } }) {
                                Text("Unblock", color = ChatPalette.PrimaryBrown, fontWeight = FontWeight.Bold)
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            IconButton(
                                onClick = {
                                    imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                modifier = Modifier.testTag("chat_attach_photo_button")
                            ) {
                                Icon(Icons.Outlined.PhotoLibrary, contentDescription = "Attach encrypted photo", tint = ChatPalette.PrimaryBrown)
                            }
                            IconButton(
                                onClick = { showTicketPicker = true },
                                modifier = Modifier.testTag("chat_attach_ticket_button")
                            ) {
                                Icon(Icons.Outlined.ConfirmationNumber, contentDescription = "Share memory ticket", tint = ChatPalette.PrimaryBrown)
                            }
                            OutlinedTextField(
                                value = composerText,
                                onValueChange = { composerText = it },
                                placeholder = {
                                    Text("Write an encrypted note…", color = ChatPalette.MutedBrown, fontSize = 14.sp)
                                },
                                maxLines = 4,
                                shape = RoundedCornerShape(22.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = ChatPalette.PrimaryBrown,
                                    unfocusedBorderColor = ChatPalette.SubtleBorder,
                                    focusedContainerColor = ChatPalette.CardCream,
                                    unfocusedContainerColor = ChatPalette.CardCream,
                                    focusedTextColor = ChatPalette.PrimaryBrown,
                                    unfocusedTextColor = ChatPalette.PrimaryBrown,
                                    cursorColor = ChatPalette.PrimaryBrown
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("chat_message_input")
                            )
                            Spacer(Modifier.width(6.dp))
                            Surface(
                                shape = CircleShape,
                                color = if (composerText.isNotBlank()) ChatPalette.PrimaryBrown else ChatPalette.SubtleBorder,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = composerText.isNotBlank()) {
                                        val txt = composerText
                                        val edit = editingTarget
                                        val reply = replyTarget
                                        composerText = ""
                                        editingTarget = null
                                        replyTarget = null
                                        scope.launch {
                                            if (edit != null) {
                                                e2eeEngine.editMessage(activeConvo.id, edit.id, txt)
                                                    .onFailure { onShowMessage(it.message ?: "Edit failed.") }
                                            } else {
                                                e2eeEngine.sendTextMessage(activeConvo.id, txt, reply)
                                                    .onFailure { onShowMessage(it.message ?: "Send queued or failed.") }
                                            }
                                        }
                                    }
                                    .testTag("chat_send_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (editingTarget != null) Icons.Outlined.Check else Icons.AutoMirrored.Rounded.Send,
                                        contentDescription = "Send encrypted message",
                                        tint = ChatPalette.Background,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Message Action Dialog (Reply, React, Edit, Delete, Copy)
    actionTarget?.let { target ->
        val isMine = target.senderUid == currentUserId
        AlertDialog(
            onDismissRequest = { actionTarget = null },
            containerColor = ChatPalette.Background,
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    QUICK_REACTIONS.forEach { emoji ->
                        Surface(
                            shape = CircleShape,
                            color = ChatPalette.CardCream,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .clickable {
                                    actionTarget = null
                                    scope.launch { e2eeEngine.toggleReaction(activeConvo.id, target.id, emoji) }
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(emoji, fontSize = 18.sp)
                            }
                        }
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (!target.isDeleted) {
                        ActionMenuRow(Icons.AutoMirrored.Outlined.Reply, "Reply") {
                            replyTarget = target
                            editingTarget = null
                            actionTarget = null
                        }
                        if (target.bodyText.isNotBlank()) {
                            ActionMenuRow(Icons.Outlined.ContentCopy, "Copy text") {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Message", target.bodyText))
                                onShowMessage("Copied to clipboard.")
                                actionTarget = null
                            }
                        }
                        if (isMine && target.messageType == PayloadKinds.TEXT) {
                            ActionMenuRow(Icons.Outlined.Edit, "Edit") {
                                editingTarget = target
                                replyTarget = null
                                composerText = target.bodyText
                                actionTarget = null
                            }
                        }
                        if (isMine) {
                            ActionMenuRow(Icons.Outlined.DeleteOutline, "Delete for everyone", ChatPalette.WarningTerracotta) {
                                actionTarget = null
                                scope.launch { e2eeEngine.deleteMessageForEveryone(activeConvo.id, target.id) }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { actionTarget = null }) { Text("Close", color = ChatPalette.SecondaryBrown) }
            }
        )
    }

    // Fullscreen Decrypted Image Preview
    fullscreenImagePath?.let { path ->
        Dialog(onDismissRequest = { fullscreenImagePath = null }) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ChatPalette.PrimaryBrown,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box {
                    AsyncImage(
                        model = File(path),
                        contentDescription = "Encrypted photo preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(420.dp)
                    )
                    IconButton(
                        onClick = { fullscreenImagePath = null },
                        modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close preview", tint = ChatPalette.Background)
                    }
                }
            }
        }
    }

    if (showSafetyDialog) {
        SafetyNumberDialog(
            info = safetyInfo,
            isLoading = loadingSafety,
            onToggleVerified = { verified ->
                scope.launch {
                    e2eeEngine.markSafetyNumberVerified(activeConvo.id, activeConvo.peerUid, verified)
                    safetyInfo = safetyInfo?.copy(isVerified = verified, identityChanged = false)
                }
            },
            onDismiss = { showSafetyDialog = false }
        )
    }

    if (showTimerDialog) {
        DisappearingTimerDialog(
            currentSeconds = activeConvo.disappearingSeconds,
            onSelect = { sec ->
                showTimerDialog = false
                scope.launch { e2eeEngine.updateDisappearingTimer(activeConvo.id, sec) }
            },
            onDismiss = { showTimerDialog = false }
        )
    }

    if (showReportDialog && activeConvo.peerUid.isNotBlank()) {
        ReportUserDialog(
            peerName = activeConvo.title,
            onSubmit = { reason ->
                showReportDialog = false
                scope.launch {
                    e2eeEngine.reportPeer(activeConvo.peerUid, activeConvo.id, reason)
                        .onSuccess { onShowMessage("Report submitted.") }
                        .onFailure { onShowMessage("Could not submit report.") }
                }
            },
            onDismiss = { showReportDialog = false }
        )
    }

    if (showBlockConfirm && activeConvo.peerUid.isNotBlank()) {
        AlertDialog(
            onDismissRequest = { showBlockConfirm = false },
            containerColor = ChatPalette.Background,
            title = { Text("Block ${activeConvo.title}?", color = ChatPalette.PrimaryBrown) },
            text = {
                Text(
                    "You will no longer receive encrypted messages from ${activeConvo.title}.",
                    color = ChatPalette.SecondaryBrown
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showBlockConfirm = false
                        scope.launch { e2eeEngine.blockPeer(activeConvo.peerUid) }
                    },
                    modifier = Modifier.testTag("confirm_block_user_button")
                ) {
                    Text("Block", color = ChatPalette.WarningTerracotta, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showBlockConfirm = false }) { Text("Cancel", color = ChatPalette.SecondaryBrown) }
            }
        )
    }

    if (showTicketPicker) {
        TicketPickerDialog(
            tickets = availableTickets,
            onSelect = { snapshot ->
                showTicketPicker = false
                val note = composerText
                composerText = ""
                scope.launch {
                    e2eeEngine.sendTicketMessage(activeConvo.id, snapshot, note)
                        .onFailure { onShowMessage(it.message ?: "Could not share ticket.") }
                }
            },
            onDismiss = { showTicketPicker = false }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(
    message: LocalMessageEntity,
    isMine: Boolean,
    isGroup: Boolean,
    isLatestOutgoing: Boolean,
    currentUserId: String,
    onLongClick: () -> Unit,
    onImageClick: (String) -> Unit,
    onToggleReaction: (String) -> Unit,
    onOpenDeepLink: (String) -> Unit
) {
    val reactions = remember(message.reactionsJson) { ReactionsCodec.decode(message.reactionsJson) }
    val ticketSnapshot = remember(message.ticketJson) { SharedTicketSnapshot.fromJson(message.ticketJson) }
    val bubbleBg = if (isMine) ChatPalette.BubbleOutgoing else ChatPalette.BubbleIncoming
    val textColor = if (isMine) ChatPalette.BubbleOutgoingText else ChatPalette.BubbleIncomingText
    val metaColor = if (isMine) ChatPalette.BubbleOutgoingText.copy(alpha = 0.72f) else ChatPalette.MutedBrown

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isMine) 18.dp else 4.dp,
                bottomEnd = if (isMine) 4.dp else 18.dp
            ),
            color = bubbleBg,
            border = if (isMine) null else BorderStroke(1.dp, ChatPalette.SubtleBorder),
            modifier = Modifier
                .widthIn(max = 290.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = 18.dp,
                        topEnd = 18.dp,
                        bottomStart = if (isMine) 18.dp else 4.dp,
                        bottomEnd = if (isMine) 4.dp else 18.dp
                    )
                )
                .combinedClickable(
                    onClick = {
                        val maybeUrl = Regex("(?:ticketmemories://|https?://)\\S+").find(message.bodyText)?.value
                        if (maybeUrl != null) onOpenDeepLink(maybeUrl)
                    },
                    onLongClick = onLongClick
                )
                .testTag("message_bubble_${message.id}")
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                if (!isMine && isGroup && message.senderName.isNotBlank()) {
                    Text(
                        text = message.senderName,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = ChatPalette.SecondaryBrown,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                }

                // Quoted reply block
                if (!message.replyPreviewText.isNullOrBlank() && !message.isDeleted) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isMine) Color.White.copy(alpha = 0.14f) else ChatPalette.CardCream,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
                    ) {
                        Text(
                            text = message.replyPreviewText,
                            style = MaterialTheme.typography.bodySmall,
                            color = textColor.copy(alpha = 0.85f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                when {
                    message.isDeleted -> {
                        Text(
                            text = "This message was deleted",
                            style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                            color = textColor.copy(alpha = 0.68f)
                        )
                    }
                    message.messageType == PayloadKinds.IMAGE && !message.localMediaPath.isNullOrBlank() -> {
                        AsyncImage(
                            model = File(message.localMediaPath),
                            contentDescription = "Encrypted shared photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onImageClick(message.localMediaPath) }
                        )
                        if (message.bodyText.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(message.bodyText, color = textColor, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    message.messageType == PayloadKinds.TICKET && ticketSnapshot != null -> {
                        SharedTicketCard(snapshot = ticketSnapshot, isMine = isMine)
                        if (message.bodyText.isNotBlank() && message.bodyText != ticketSnapshot.title) {
                            Spacer(Modifier.height(6.dp))
                            Text(message.bodyText, color = textColor, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    else -> {
                        Text(
                            text = message.bodyText,
                            color = textColor,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (message.isEdited && !message.isDeleted) {
                        Text("edited", fontSize = 9.sp, color = metaColor, fontStyle = FontStyle.Italic)
                    }
                    Text(
                        text = formatTimeShort(message.createdAtMs),
                        fontFamily = CourierPrimeFamily,
                        fontSize = 10.sp,
                        color = metaColor
                    )
                    if (isMine && !message.isDeleted) {
                        val statusIcon = when (message.deliveryStatus) {
                            DeliveryStatuses.READ -> Icons.Outlined.DoneAll
                            DeliveryStatuses.DELIVERED_SHORT, DeliveryStatuses.DELIVERED -> Icons.Outlined.DoneAll
                            DeliveryStatuses.SENT -> Icons.Outlined.Check
                            DeliveryStatuses.FAILED -> Icons.Outlined.ErrorOutline
                            else -> Icons.Outlined.Schedule
                        }
                        val statusTint = when (message.deliveryStatus) {
                            DeliveryStatuses.READ -> Color(0xFF9CD19F)
                            DeliveryStatuses.FAILED -> Color(0xFFF3B5A5)
                            else -> metaColor
                        }
                        Icon(
                            imageVector = statusIcon,
                            contentDescription = message.deliveryStatus.lowercase(),
                            tint = statusTint,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }
        }

        // Reaction pills
        if (reactions.isNotEmpty() && !message.isDeleted) {
            Row(
                modifier = Modifier.padding(top = 3.dp, start = 4.dp, end = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                reactions.forEach { (emoji, uids) ->
                    val mine = currentUserId in uids
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (mine) ChatPalette.PrimaryBrown.copy(alpha = 0.14f) else ChatPalette.CardCream,
                        border = BorderStroke(1.dp, if (mine) ChatPalette.PrimaryBrown else ChatPalette.SubtleBorder),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { onToggleReaction(emoji) }
                    ) {
                        Text(
                            text = if (uids.size > 1) "$emoji ${uids.size}" else emoji,
                            fontSize = 12.sp,
                            color = ChatPalette.PrimaryBrown,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
        // Instagram-style explicit Seen / Delivered / Sent label under the latest outgoing message
        if (isLatestOutgoing && !message.isDeleted) {
            val statusLabel = when (message.deliveryStatus) {
                DeliveryStatuses.READ -> "Seen"
                DeliveryStatuses.DELIVERED_SHORT, DeliveryStatuses.DELIVERED -> "Delivered"
                DeliveryStatuses.SENT -> "Sent"
                DeliveryStatuses.FAILED -> "Not sent"
                else -> "Sending…"
            }
            val labelColor = when (message.deliveryStatus) {
                DeliveryStatuses.READ -> ChatPalette.VerifiedSage
                DeliveryStatuses.FAILED -> ChatPalette.WarningTerracotta
                else -> ChatPalette.MutedBrown
            }
            Text(
                text = statusLabel,
                fontSize = 11.sp,
                fontWeight = if (message.deliveryStatus == DeliveryStatuses.READ) FontWeight.SemiBold else FontWeight.Normal,
                color = labelColor,
                modifier = Modifier
                    .padding(top = 2.dp, end = 6.dp)
                    .testTag("latest_outgoing_status_label")
            )
        }
    }
}

@Composable
private fun TypingIndicatorBubble(
    typingName: String,
    photoUrl: String
) {
    val transition = rememberInfiniteTransition(label = "typing_dots")
    Row(
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .padding(top = 2.dp, bottom = 4.dp)
            .testTag("typing_indicator_bubble")
    ) {
        ChatAvatar(
            name = typingName.ifBlank { "?" },
            photoUrl = photoUrl,
            sizeDp = 28
        )
        Surface(
            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 4.dp),
            color = ChatPalette.BubbleIncoming,
            border = BorderStroke(1.dp, ChatPalette.SubtleBorder)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(3) { index ->
                    val alpha by transition.animateFloat(
                        initialValue = 0.25f,
                        targetValue = 1f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 520, delayMillis = index * 150, easing = LinearEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "dot_$index"
                    )
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(ChatPalette.SecondaryBrown.copy(alpha = alpha))
                    )
                }
            }
        }
    }
}

@Composable
private fun SharedTicketCard(snapshot: SharedTicketSnapshot, isMine: Boolean) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isMine) ChatPalette.Background.copy(alpha = 0.94f) else ChatPalette.Background,
        border = BorderStroke(1.dp, ChatPalette.SubtleBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.ConfirmationNumber, contentDescription = null, tint = ChatPalette.PrimaryBrown, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = snapshot.categoryName.uppercase(),
                    fontFamily = CourierPrimeFamily,
                    fontSize = 10.sp,
                    color = ChatPalette.SecondaryBrown,
                    letterSpacing = 1.sp
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = snapshot.title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = ChatPalette.PrimaryBrown,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            val meta = listOf(snapshot.dateLabel, snapshot.location).filter { it.isNotBlank() }.joinToString(" · ")
            if (meta.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(meta, style = MaterialTheme.typography.bodySmall, color = ChatPalette.SecondaryBrown, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (snapshot.unlockCode.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "NO. ${snapshot.unlockCode}",
                    fontFamily = CourierPrimeFamily,
                    fontSize = 10.sp,
                    color = ChatPalette.MutedBrown
                )
            }
        }
    }
}

@Composable
private fun ActionMenuRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color = ChatPalette.PrimaryBrown,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(label, color = tint, style = MaterialTheme.typography.bodyMedium)
    }
}

private fun formatTimeShort(epochMs: Long): String {
    if (epochMs <= 0L) return ""
    return SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(epochMs))
}

private fun formatTimerLabel(seconds: Long): String = when {
    seconds < 3600L -> "${seconds / 60}m"
    seconds < 86_400L -> "${seconds / 3600}h"
    else -> "${seconds / 86_400}d"
}
