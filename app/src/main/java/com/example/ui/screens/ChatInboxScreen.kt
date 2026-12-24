package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.telephony.TelephonyManager
import java.util.Locale
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.chat.DirectoryUser
import com.example.data.chat.E2eeChatEngine
import com.example.data.local.LocalConversationEntity
import com.example.data.remote.AppNotification
import com.example.data.remote.ChatRepository
import com.example.ui.components.ChatAvatar
import com.example.ui.components.ChatPalette
import com.example.ui.components.InviteContactsSearchSheet
import com.example.ui.components.InviteFriendsBottomSheet
import com.example.ui.components.ModernBackIcon
import com.example.ui.components.NewMessageComposeSheet
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ChatInboxScreen(
    e2eeEngine: E2eeChatEngine?,
    chatRepository: ChatRepository,
    currentUserId: String?,
    currentUserName: String,
    currentUserEmail: String = "",
    currentUserPhotoUrl: String,
    onSignInWithGoogle: () -> Unit,
    onOpenConversation: (LocalConversationEntity) -> Unit,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit,
    showBackButton: Boolean = true,
    notifications: List<AppNotification> = emptyList(),
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var directoryResults by remember { mutableStateOf<List<DirectoryUser>>(emptyList()) }
    var suggestedPeople by remember { mutableStateOf<List<DirectoryUser>>(emptyList()) }
    var isSearchingDirectory by remember { mutableStateOf(false) }
    var showPeopleDialog by remember { mutableStateOf(false) }
    var showInviteDialog by remember { mutableStateOf(false) }
    var showInviteContactsSearch by remember { mutableStateOf(false) }
    var showAllActivity by remember { mutableStateOf(false) }
    var showAllMessages by remember { mutableStateOf(false) }
    var isJoiningByLink by remember { mutableStateOf(false) }

    val contactPrefs = remember(context) {
        context.getSharedPreferences("tm_contact_discovery", Context.MODE_PRIVATE)
    }

    // Permanent, unique personal invite link computed instantly in 0ms from user UID
    val personalInviteLink = remember(currentUserId) {
        currentUserId?.let { ChatRepository.buildPersonalInviteLink(it) }.orEmpty()
    }

    // Silently register the permanent personal link once per account in Firestore
    LaunchedEffect(currentUserId, currentUserName, currentUserPhotoUrl) {
        val uid = currentUserId ?: return@LaunchedEffect
        val registeredKey = "personal_invite_registered_$uid"
        if (!contactPrefs.getBoolean(registeredKey, false)) {
            chatRepository.ensurePersonalInviteLink(currentUserName, currentUserPhotoUrl)
                .onSuccess {
                    contactPrefs.edit().putBoolean(registeredKey, true).apply()
                }
        }
    }

    // Preload a few suggested friends for the Activity section
    LaunchedEffect(currentUserId, e2eeEngine) {
        if (currentUserId == null || e2eeEngine == null) {
            suggestedPeople = emptyList()
            return@LaunchedEffect
        }
        e2eeEngine.searchUsers("")
            .onSuccess { list ->
                suggestedPeople = list
                if (directoryResults.isEmpty()) {
                    directoryResults = list
                }
            }
    }

    val conversationsFlow = remember(e2eeEngine) { e2eeEngine?.observeConversations() }
    val conversations by (conversationsFlow?.collectAsStateWithLifecycle(initialValue = emptyList())
        ?: remember { mutableStateOf(emptyList<LocalConversationEntity>()) })

    val existingPeerUids = remember(conversations) {
        conversations.mapNotNull { it.peerUid.takeIf(String::isNotBlank) }.toSet()
    }
    val activitySuggestions = remember(suggestedPeople, existingPeerUids) {
        suggestedPeople.filter { it.userId !in existingPeerUids }
    }
    val visibleSuggestions = if (showAllActivity) activitySuggestions else activitySuggestions.take(2)
    val visibleConversations = if (showAllMessages) conversations else conversations.take(8)
    val visibleUpdates = remember(notifications) { notifications.take(6) }
    val quickSharePeople = remember(conversations, suggestedPeople) {
        val convPeers = conversations
            .filter { !it.isGroup && it.peerUid.isNotBlank() }
            .map {
                DirectoryUser(
                    userId = it.peerUid,
                    displayName = it.title,
                    photoUrl = it.peerPhotoUrl
                )
            }
        (convPeers + suggestedPeople).distinctBy { it.userId }
    }

    val startChatWithUser: (DirectoryUser) -> Unit = { user ->
        if (e2eeEngine != null) {
            scope.launch {
                e2eeEngine.startDirectConversation(user.userId, user.displayName, user.photoUrl)
                    .onSuccess { conv ->
                        showPeopleDialog = false
                        onOpenConversation(conv)
                    }
                    .onFailure { onShowMessage(it.message ?: "Could not open chat.") }
            }
        }
    }

    val openComposeSheet: () -> Unit = {
        showPeopleDialog = true
        if (e2eeEngine != null) {
            scope.launch {
                isSearchingDirectory = directoryResults.isEmpty()
                e2eeEngine.searchUsers("").onSuccess {
                    directoryResults = it
                    suggestedPeople = it
                }
                isSearchingDirectory = false
            }
        }
    }

    val joinByInviteLink: (String) -> Unit = { rawInput ->
        if (!isJoiningByLink && e2eeEngine != null) {
            isJoiningByLink = true
            scope.launch {
                chatRepository.previewInvite(rawInput)
                    .onSuccess { invite ->
                        e2eeEngine.startDirectConversation(
                            peerUid = invite.creatorUid,
                            peerName = invite.creatorName,
                            peerPhotoUrl = invite.creatorPhotoUrl
                        ).onSuccess { convo ->
                            chatRepository.notifyInviteAccepted(invite, currentUserName, convo.id)
                            showInviteDialog = false
                            showPeopleDialog = false
                            onOpenConversation(convo)
                        }.onFailure { err ->
                            onShowMessage(err.message ?: "Could not open chat.")
                        }
                    }
                    .onFailure { err ->
                        onShowMessage(err.message ?: "That invite link is invalid or not found.")
                    }
                isJoiningByLink = false
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ChatPalette.Background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Pinterest-style centered Inbox header (NO 3-dots menu)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp)
            ) {
                if (showBackButton) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .testTag("inbox_back_button")
                    ) {
                        ModernBackIcon(
                            contentDescription = "Back",
                            tint = ChatPalette.PrimaryBrown
                        )
                    }
                }

                Text(
                    text = "Inbox",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Normal,
                        letterSpacing = 0.sp
                    ),
                    color = ChatPalette.PrimaryBrown,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.align(Alignment.Center)
                )

                if (currentUserId != null && e2eeEngine != null) {
                    IconButton(
                        onClick = openComposeSheet,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .testTag("inbox_compose_button")
                    ) {
                        ComposePencilIcon(
                            tint = ChatPalette.PrimaryBrown,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            if (currentUserId == null || e2eeEngine == null) {
                SignedOutInboxState(onSignInWithGoogle = onSignInWithGoogle)
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 18.dp,
                        end = 18.dp,
                        top = 6.dp,
                        bottom = 112.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // --- ACTIVITY SECTION ---
                    if (activitySuggestions.isNotEmpty()) {
                        item(key = "header_activity") {
                            InboxSectionHeader(
                                title = "Activity",
                                showSeeAll = activitySuggestions.size > 2,
                                seeAllLabel = if (showAllActivity) "Less" else "See all",
                                onSeeAllClick = { showAllActivity = !showAllActivity }
                            )
                        }

                        items(visibleSuggestions, key = { "suggest_${it.userId}" }) { user ->
                            ActivitySuggestionRow(
                                user = user,
                                onMessageClick = { startChatWithUser(user) }
                            )
                        }

                        item(key = "spacer_after_activity") {
                            Spacer(Modifier.height(6.dp))
                        }
                    }

                    // --- MESSAGES SECTION ---
                    item(key = "header_messages") {
                        InboxSectionHeader(
                            title = "Messages",
                            showSeeAll = conversations.size > 8,
                            seeAllLabel = if (showAllMessages) "Less" else "See all",
                            onSeeAllClick = if (conversations.isNotEmpty()) {
                                { showAllMessages = !showAllMessages }
                            } else openComposeSheet
                        )
                    }

                    // Always-present "Invite your friends" row (instant personal link!)
                    item(key = "invite_friends_row") {
                        InviteFriendsRow(
                            onClick = { showInviteDialog = true }
                        )
                    }

                    items(visibleConversations, key = { "conv_${it.id}" }) { convo ->
                        InboxConversationRow(
                            conversation = convo,
                            onClick = { onOpenConversation(convo) }
                        )
                    }

                    // --- UPDATES SECTION ---
                    if (visibleUpdates.isNotEmpty()) {
                        item(key = "spacer_before_updates") {
                            Spacer(Modifier.height(8.dp))
                        }
                        item(key = "header_updates") {
                            Text(
                                text = "Updates",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = ChatPalette.PrimaryBrown,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        }
                        items(visibleUpdates, key = { "upd_${it.id}" }) { notif ->
                            UpdateRow(
                                notification = notif,
                                onClick = {
                                    if (notif.conversationId.isNotBlank()) {
                                        scope.launch {
                                            val convo = e2eeEngine.getConversationById(notif.conversationId)
                                            if (convo != null) {
                                                onOpenConversation(convo)
                                            } else if (notif.senderUid.isNotBlank()) {
                                                e2eeEngine.startDirectConversation(notif.senderUid, notif.senderName)
                                                    .onSuccess { onOpenConversation(it) }
                                            }
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showPeopleDialog && e2eeEngine != null) {
        val shareInviteLinkAction: (String) -> Unit = { link ->
            val share = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, ChatRepository.buildInviteShareText(link))
            }
            context.startActivity(Intent.createChooser(share, "Share invite link"))
        }
        NewMessageComposeSheet(
            directoryUsers = directoryResults,
            isLoadingUsers = isSearchingDirectory,
            inviteLink = personalInviteLink,
            isJoiningByLink = isJoiningByLink,
            onSearchQueryChange = { query ->
                scope.launch {
                    isSearchingDirectory = true
                    e2eeEngine.searchUsers(query.trim())
                        .onSuccess { directoryResults = it }
                    isSearchingDirectory = false
                }
            },
            onSelectPerson = startChatWithUser,
            onCopyInviteLink = { link ->
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Invite Link", link))
                onShowMessage("Copied | Your invite link is copied.")
            },
            onShareInviteLink = shareInviteLinkAction,
            onInviteContact = { contact ->
                val text = "Hey ${contact.displayName}! ${ChatRepository.buildInviteShareText(personalInviteLink)}"
                openWhatsAppInvite(
                    context = context,
                    rawPhone = contact.phoneNumber,
                    message = text,
                    fallbackTitle = "Invite ${contact.displayName}"
                )
            },
            onJoinByLink = joinByInviteLink,
            onLoadContactMatches = { hashes ->
                e2eeEngine.findContactsOnApp(hashes).getOrDefault(emptyList())
            },
            onDismiss = { showPeopleDialog = false }
        )
    }

    if (showInviteDialog && e2eeEngine != null) {
        InviteFriendsBottomSheet(
            userName = currentUserName,
            userEmail = currentUserEmail,
            userPhotoUrl = currentUserPhotoUrl,
            inviteLink = personalInviteLink,
            quickSharePeople = quickSharePeople,
            isJoiningByLink = isJoiningByLink,
            onCopyLink = { link ->
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Invite Link", link))
                onShowMessage("Copied | Your invite link is copied.")
            },
            onQuickSharePerson = { person ->
                showInviteDialog = false
                startChatWithUser(person)
            },
            onSearchFriends = {
                showInviteDialog = false
                showInviteContactsSearch = true
            },
            onJoinByLink = joinByInviteLink,
            onDismiss = { showInviteDialog = false }
        )
    }

    if (showInviteContactsSearch && e2eeEngine != null) {
        InviteContactsSearchSheet(
            directoryUsers = suggestedPeople,
            onSelectPerson = { user ->
                showInviteContactsSearch = false
                startChatWithUser(user)
            },
            onInviteContact = { contact ->
                val text = "Hey ${contact.displayName}! ${ChatRepository.buildInviteShareText(personalInviteLink)}"
                openWhatsAppInvite(
                    context = context,
                    rawPhone = contact.phoneNumber,
                    message = text,
                    fallbackTitle = "Invite ${contact.displayName}"
                )
            },
            onLoadContactMatches = { hashes ->
                e2eeEngine.findContactsOnApp(hashes).getOrDefault(emptyList())
            },
            onDismiss = { showInviteContactsSearch = false }
        )
    }
}

/**
 * Crisp diagonal pencil inside an open rounded square matching Pinterest's compose button.
 */
@Composable
private fun ComposePencilIcon(
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.semantics { contentDescription = "New message" }) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.085f
        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)

        // Open rounded square (top-right corner open for the pencil)
        val boxPath = Path().apply {
            moveTo(w * 0.56f, h * 0.16f)
            lineTo(w * 0.24f, h * 0.16f)
            quadraticTo(w * 0.12f, h * 0.16f, w * 0.12f, h * 0.28f)
            lineTo(w * 0.12f, h * 0.76f)
            quadraticTo(w * 0.12f, h * 0.88f, w * 0.24f, h * 0.88f)
            lineTo(w * 0.72f, h * 0.88f)
            quadraticTo(w * 0.84f, h * 0.88f, w * 0.84f, h * 0.76f)
            lineTo(w * 0.84f, h * 0.44f)
        }
        drawPath(boxPath, color = tint, style = stroke)

        // Diagonal pencil cleanly angled from center into top-right
        val pencilBody = Path().apply {
            moveTo(w * 0.41f, h * 0.59f)
            lineTo(w * 0.44f, h * 0.46f)
            lineTo(w * 0.78f, h * 0.12f)
            quadraticTo(w * 0.84f, h * 0.06f, w * 0.90f, h * 0.12f)
            quadraticTo(w * 0.96f, h * 0.18f, w * 0.90f, h * 0.24f)
            lineTo(w * 0.54f, h * 0.56f)
            close()
        }
        drawPath(pencilBody, color = tint, style = stroke)
    }
}

@Composable
private fun InboxSectionHeader(
    title: String,
    showSeeAll: Boolean,
    seeAllLabel: String = "See all",
    onSeeAllClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = ChatPalette.PrimaryBrown
        )
        if (showSeeAll) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onSeeAllClick)
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = seeAllLabel,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = ChatPalette.PrimaryBrown
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = null,
                    tint = ChatPalette.PrimaryBrown,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun ActivitySuggestionRow(
    user: DirectoryUser,
    onMessageClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onMessageClick)
            .padding(vertical = 6.dp)
            .testTag("activity_suggest_${user.userId}"),
        verticalAlignment = Alignment.Top
    ) {
        ChatAvatar(
            name = user.displayName,
            photoUrl = user.photoUrl,
            sizeDp = 46
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = ChatPalette.SecondaryBrown)) {
                        append("You may know ")
                    }
                    withStyle(SpanStyle(color = ChatPalette.PrimaryBrown, fontWeight = FontWeight.Bold)) {
                        append(user.displayName)
                    }
                },
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(50),
                color = ChatPalette.CardSoft,
                modifier = Modifier
                    .height(40.dp)
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onMessageClick)
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Message",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = ChatPalette.PrimaryBrown
                    )
                }
            }
        }
    }
}

@Composable
private fun InviteFriendsRow(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp)
            .testTag("invite_friends_row"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = ChatPalette.CardSoft,
            modifier = Modifier.size(48.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.PersonAdd,
                    contentDescription = "Invite your friends",
                    tint = ChatPalette.PrimaryBrown,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Invite your friends",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = ChatPalette.PrimaryBrown
            )
            Text(
                text = "Connect to start chatting",
                style = MaterialTheme.typography.bodySmall,
                color = ChatPalette.MutedBrown
            )
        }
    }
}

@Composable
private fun InboxConversationRow(
    conversation: LocalConversationEntity,
    onClick: () -> Unit
) {
    var typingExpired by remember(conversation.typingUserName, conversation.typingUpdatedMs) {
        mutableStateOf(
            conversation.typingUserName.isBlank() ||
                (System.currentTimeMillis() - conversation.typingUpdatedMs >= 7_000L)
        )
    }
    LaunchedEffect(conversation.typingUserName, conversation.typingUpdatedMs) {
        if (conversation.typingUserName.isNotBlank()) {
            val remaining = 7_000L - (System.currentTimeMillis() - conversation.typingUpdatedMs)
            if (remaining > 0L) {
                typingExpired = false
                delay(remaining)
            }
            typingExpired = true
        } else {
            typingExpired = true
        }
    }
    val isTyping = conversation.typingUserName.isNotBlank() && !typingExpired

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp)
            .testTag("conversation_item_${conversation.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box {
            if (conversation.isGroup) {
                Surface(
                    shape = CircleShape,
                    color = ChatPalette.SecondaryBrown,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Outlined.Groups,
                            contentDescription = conversation.title,
                            tint = ChatPalette.Background,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            } else {
                ChatAvatar(
                    name = conversation.title,
                    photoUrl = conversation.peerPhotoUrl,
                    sizeDp = 48
                )
            }
            if (!conversation.isGroup && conversation.peerOnline) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(13.dp)
                        .clip(CircleShape)
                        .background(ChatPalette.Background)
                        .padding(2.dp)
                        .clip(CircleShape)
                        .background(ChatPalette.OnlineDot)
                )
            }
        }

        Spacer(Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = conversation.title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = if (conversation.unreadCount > 0) FontWeight.Bold else FontWeight.SemiBold
                ),
                color = ChatPalette.PrimaryBrown,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(1.dp))
            AnimatedVisibility(visible = isTyping, enter = fadeIn(), exit = fadeOut()) {
                Text(
                    text = "typing…",
                    style = MaterialTheme.typography.bodySmall,
                    color = ChatPalette.VerifiedSage,
                    maxLines = 1
                )
            }
            if (!isTyping) {
                Text(
                    text = when {
                        conversation.isBlocked -> "Blocked"
                        conversation.lastMessagePreview.isNotBlank() -> conversation.lastMessagePreview
                        else -> "Say hi"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (conversation.unreadCount > 0) ChatPalette.PrimaryBrown else ChatPalette.MutedBrown,
                    fontWeight = if (conversation.unreadCount > 0) FontWeight.Medium else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(Modifier.width(8.dp))

        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = formatCompactAge(conversation.lastMessageAtMs),
                fontSize = 11.sp,
                color = ChatPalette.MutedBrown
            )
            if (conversation.unreadCount > 0) {
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(ChatPalette.UnreadBadge)
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (conversation.unreadCount > 99) "99+" else conversation.unreadCount.toString(),
                        color = ChatPalette.Background,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun UpdateRow(
    notification: AppNotification,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ChatAvatar(
            name = notification.senderName.ifBlank { "T" },
            photoUrl = "",
            sizeDp = 44
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = notification.title.ifBlank { notification.senderName },
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (!notification.read) FontWeight.SemiBold else FontWeight.Normal
                ),
                color = ChatPalette.PrimaryBrown,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (notification.body.isNotBlank()) {
                Text(
                    text = notification.body,
                    style = MaterialTheme.typography.bodySmall,
                    color = ChatPalette.MutedBrown,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = formatCompactAge(notification.createdAtMs),
            fontSize = 11.sp,
            color = ChatPalette.MutedBrown
        )
    }
}

@Composable
private fun SignedOutInboxState(onSignInWithGoogle: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = CircleShape,
            color = ChatPalette.CardCream,
            border = BorderStroke(1.dp, ChatPalette.SubtleBorder),
            modifier = Modifier.size(84.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.PersonAdd,
                    contentDescription = null,
                    tint = ChatPalette.PrimaryBrown,
                    modifier = Modifier.size(34.dp)
                )
            }
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = "Chat with your friends",
            style = MaterialTheme.typography.headlineSmall,
            color = ChatPalette.PrimaryBrown,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Sign in with Google to message friends and share memories.",
            style = MaterialTheme.typography.bodyMedium,
            color = ChatPalette.SecondaryBrown,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(22.dp))
        Button(
            onClick = onSignInWithGoogle,
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(
                containerColor = ChatPalette.PrimaryBrown,
                contentColor = ChatPalette.Background
            ),
            modifier = Modifier
                .height(48.dp)
                .testTag("inbox_signin_button")
        ) {
            Text("Sign in with Google", fontWeight = FontWeight.SemiBold)
        }
    }
}

private fun formatCompactAge(epochMs: Long): String {
    if (epochMs <= 0L) return ""
    val diffMs = (System.currentTimeMillis() - epochMs).coerceAtLeast(0L)
    val mins = diffMs / 60_000L
    val hours = diffMs / 3_600_000L
    val days = diffMs / 86_400_000L
    return when {
        mins < 1L -> "now"
        mins < 60L -> "${mins}m"
        hours < 24L -> "${hours}h"
        days < 7L -> "${days}d"
        else -> "${days / 7L}w"
    }
}

private fun openWhatsAppInvite(
    context: Context,
    rawPhone: String,
    message: String,
    fallbackTitle: String
) {
    val waDigits = normalizePhoneForWhatsApp(context, rawPhone)
    val encodedText = Uri.encode(message)
    val waPackages = listOf("com.whatsapp", "com.whatsapp.w4b")

    if (waDigits.isNotEmpty()) {
        val waUri = Uri.parse("https://api.whatsapp.com/send?phone=$waDigits&text=$encodedText")
        for (pkg in waPackages) {
            val intent = Intent(Intent.ACTION_VIEW, waUri).apply {
                setPackage(pkg)
            }
            try {
                context.startActivity(intent)
                return
            } catch (_: ActivityNotFoundException) {
                // Try next WhatsApp variant
            }
        }
    }

    // Fallback: open WhatsApp share picker with pre-filled text
    for (pkg in waPackages) {
        val shareWa = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
            setPackage(pkg)
        }
        try {
            context.startActivity(shareWa)
            return
        } catch (_: ActivityNotFoundException) {
            // Try next option
        }
    }

    // Fallback: SMS pre-filled to that contact's number
    if (waDigits.isNotEmpty()) {
        val smsIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$waDigits")).apply {
            putExtra("sms_body", message)
        }
        try {
            context.startActivity(smsIntent)
            return
        } catch (_: ActivityNotFoundException) {
            // Fall through to system share sheet
        }
    }

    val share = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, message)
    }
    context.startActivity(Intent.createChooser(share, fallbackTitle))
}

private fun normalizePhoneForWhatsApp(context: Context, rawPhone: String): String {
    val cleaned = rawPhone.trim().filter { it.isDigit() || it == '+' }
    if (cleaned.isEmpty()) return ""
    if (cleaned.startsWith("+")) {
        return cleaned.drop(1).filter { it.isDigit() }
    }
    var digits = cleaned.filter { it.isDigit() }
    if (digits.startsWith("00") && digits.length > 4) {
        digits = digits.drop(2)
        return digits
    }
    // Strip single leading trunk zero for local 11-digit numbers (e.g., 09876543210)
    if (digits.startsWith("0") && digits.length == 11) {
        digits = digits.drop(1)
    }
    if (digits.length == 10) {
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        val country = (tm?.networkCountryIso?.takeIf(String::isNotBlank)
            ?: tm?.simCountryIso?.takeIf(String::isNotBlank)
            ?: Locale.getDefault().country)
            .uppercase(Locale.US)
        val prefix = when (country) {
            "IN" -> "91"
            "US", "CA" -> "1"
            "GB" -> "44"
            "AU" -> "61"
            "PK" -> "92"
            "BD" -> "880"
            "NP" -> "977"
            "LK" -> "94"
            "AE" -> "971"
            "SG" -> "65"
            "MY" -> "60"
            "ID" -> "62"
            "PH" -> "63"
            "DE" -> "49"
            "FR" -> "33"
            "BR" -> "55"
            else -> ""
        }
        if (prefix.isNotEmpty()) return "$prefix$digits"
    }
    return digits
}
