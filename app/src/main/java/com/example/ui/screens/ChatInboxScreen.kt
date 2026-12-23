package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.remote.ChatConversation
import com.example.data.remote.ChatProfile
import com.example.data.remote.ChatRepository
import com.example.ui.components.PaperGrainOverlay
import com.example.ui.theme.CourierPrimeFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ChatInboxScreen(
    chatRepository: ChatRepository,
    currentUserId: String?,
    currentUserName: String,
    currentUserPhotoUrl: String?,
    onSignInWithGoogle: () -> Unit,
    onOpenConversation: (ChatConversation) -> Unit,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit,
    showBackButton: Boolean = false,
    modifier: Modifier = Modifier
) {
    var isComposing by remember { mutableStateOf(false) }

    BackHandler(enabled = isComposing) {
        isComposing = false
    }

    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    // Keep user's searchable chat profile fresh whenever signed in
    LaunchedEffect(currentUserId, currentUserName, currentUserPhotoUrl) {
        if (currentUserId != null) {
            chatRepository.upsertOwnProfile(
                displayName = currentUserName.ifBlank { "Memory Keeper" },
                photoUrl = currentUserPhotoUrl
            )
        }
    }

    val conversationsFlow = remember(currentUserId, chatRepository) {
        if (currentUserId != null) chatRepository.observeConversations() else null
    }
    val conversations by (conversationsFlow?.collectAsStateWithLifecycle(initialValue = emptyList())
        ?: remember { mutableStateOf(emptyList()) })

    var generatedInviteLink by remember { mutableStateOf<String?>(null) }
    var isGeneratingInvite by remember { mutableStateOf(false) }

    fun shareInviteLink(existingOrNew: Boolean = true) {
        if (currentUserId == null) {
            onSignInWithGoogle()
            return
        }
        if (existingOrNew && !generatedInviteLink.isNullOrBlank()) {
            launchChatInviteShareSheet(context, generatedInviteLink!!)
            return
        }
        scope.launch {
            isGeneratingInvite = true
            val result = chatRepository.createInviteLink(currentUserName, currentUserPhotoUrl)
            isGeneratingInvite = false
            result.onSuccess { link ->
                generatedInviteLink = link
                launchChatInviteShareSheet(context, link)
            }.onFailure { err ->
                onShowMessage("Invite Failed | ${err.message ?: "Could not create chat link."}")
            }
        }
    }

    fun copyInviteLink() {
        if (currentUserId == null) {
            onSignInWithGoogle()
            return
        }
        scope.launch {
            val link = generatedInviteLink ?: run {
                isGeneratingInvite = true
                val created = chatRepository.createInviteLink(currentUserName, currentUserPhotoUrl)
                isGeneratingInvite = false
                created.getOrElse { err ->
                    onShowMessage("Invite Failed | ${err.message ?: "Could not create chat link."}")
                    return@launch
                }.also { generatedInviteLink = it }
            }
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            clipboard?.setPrimaryClip(ClipData.newPlainText("Ticket Memories Chat Invite", link))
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

        AnimatedContent(
            targetState = isComposing,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "inbox_mode"
        ) { composeMode ->
            if (!composeMode) {
                // INBOX LIST VIEW
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = if (showBackButton) 8.dp else 18.dp,
                                end = 8.dp,
                                top = 10.dp,
                                bottom = 10.dp
                            ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (showBackButton) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier.testTag("inbox_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                    contentDescription = "Back",
                                    tint = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }
                        Text(
                            text = "Inbox",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 4.dp)
                        )
                        IconButton(
                            onClick = { isComposing = true },
                            modifier = Modifier.testTag("inbox_new_message_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = "New message",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                    if (currentUserId == null) {
                        InboxSignedOutState(
                            onSignInWithGoogle = onSignInWithGoogle,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else if (conversations.isEmpty()) {
                        InboxEmptyState(
                            isGeneratingInvite = isGeneratingInvite,
                            onNewMessage = { isComposing = true },
                            onInviteByLink = { shareInviteLink(existingOrNew = false) },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 116.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Subtle Pinterest-style invite banner at top of Inbox
                            item(key = "invite_banner") {
                                InviteByLinkCard(
                                    inviteLink = generatedInviteLink,
                                    isBusy = isGeneratingInvite,
                                    onShare = { shareInviteLink(existingOrNew = true) },
                                    onCopy = ::copyInviteLink
                                )
                                Spacer(Modifier.height(4.dp))
                            }
                            items(conversations, key = { it.id }) { convo ->
                                ConversationRow(
                                    conversation = convo,
                                    myUid = currentUserId,
                                    onClick = { onOpenConversation(convo) }
                                )
                            }
                        }
                    }
                }
            } else {
                // NEW MESSAGE VIEW (Search people + Invite by link + Join link)
                NewMessagePanel(
                    chatRepository = chatRepository,
                    currentUserId = currentUserId,
                    currentUserName = currentUserName,
                    currentUserPhotoUrl = currentUserPhotoUrl,
                    inviteLink = generatedInviteLink,
                    isGeneratingInvite = isGeneratingInvite,
                    onSignInWithGoogle = onSignInWithGoogle,
                    onShareInvite = { shareInviteLink(existingOrNew = false) },
                    onCopyInvite = ::copyInviteLink,
                    onOpenConversation = { convo ->
                        isComposing = false
                        onOpenConversation(convo)
                    },
                    onShowMessage = onShowMessage,
                    onClose = { isComposing = false }
                )
            }
        }
    }
}

@Composable
private fun NewMessagePanel(
    chatRepository: ChatRepository,
    currentUserId: String?,
    currentUserName: String,
    currentUserPhotoUrl: String?,
    inviteLink: String?,
    isGeneratingInvite: Boolean,
    onSignInWithGoogle: () -> Unit,
    onShareInvite: () -> Unit,
    onCopyInvite: () -> Unit,
    onOpenConversation: (ChatConversation) -> Unit,
    onShowMessage: (String) -> Unit,
    onClose: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var people by remember { mutableStateOf<List<ChatProfile>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }
    var isStartingChat by remember { mutableStateOf(false) }

    LaunchedEffect(currentUserId, query) {
        if (currentUserId == null) {
            people = emptyList()
            return@LaunchedEffect
        }
        isSearching = true
        if (query.isNotBlank()) delay(220L)
        val result = chatRepository.searchPeople(query)
        isSearching = false
        result.onSuccess { people = it }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier.testTag("new_message_close_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Close new message",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            Text(
                text = "New message",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f)
            )
            if (isStartingChat) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .padding(end = 12.dp)
                        .size(20.dp),
                    strokeWidth = 2.dp
                )
            }
        }

        if (currentUserId == null) {
            InboxSignedOutState(
                onSignInWithGoogle = onSignInWithGoogle,
                modifier = Modifier.fillMaxSize()
            )
            return@Column
        }

        // Search bar for people
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search people by name") },
            leadingIcon = {
                Icon(Icons.Outlined.Search, contentDescription = null)
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(50),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("new_message_search_input")
        )

        Spacer(Modifier.height(14.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 116.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Invite people to chat by link (opens directly inside Ticket Memories)
            item(key = "invite_card") {
                InviteByLinkCard(
                    inviteLink = inviteLink,
                    isBusy = isGeneratingInvite,
                    onShare = onShareInvite,
                    onCopy = onCopyInvite
                )
            }

            item(key = "people_header") {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (query.isBlank()) "Suggested people" else "Search results",
                    fontFamily = CourierPrimeFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            if (isSearching) {
                item(key = "searching") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.4.dp)
                    }
                }
            } else if (people.isEmpty()) {
                item(key = "no_people") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (query.isBlank()) "No other members found yet" else "No one matched \"$query\"",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onBackground,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Send an invite link above to bring friends straight into your Inbox.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(people, key = { it.userId }) { person ->
                    PersonSearchRow(
                        person = person,
                        onClick = {
                            if (!isStartingChat) {
                                scope.launch {
                                    isStartingChat = true
                                    val res = chatRepository.startOrGetConversation(
                                        peerUid = person.userId,
                                        peerName = person.displayName,
                                        peerPhotoUrl = person.photoUrl,
                                        myName = currentUserName,
                                        myPhotoUrl = currentUserPhotoUrl
                                    )
                                    isStartingChat = false
                                    res.onSuccess(onOpenConversation)
                                        .onFailure { err ->
                                            onShowMessage("Chat Error | ${err.message ?: "Could not open conversation."}")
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

@Composable
private fun InviteByLinkCard(
    inviteLink: String?,
    isBusy: Boolean,
    onShare: () -> Unit,
    onCopy: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("invite_by_link_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Link,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Invite friends by link",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = inviteLink ?: "Share a personal link so friends can message you",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onCopy,
                enabled = !isBusy,
                modifier = Modifier.testTag("copy_chat_invite_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.ContentCopy,
                    contentDescription = "Copy invite link",
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(
                onClick = onShare,
                enabled = !isBusy,
                modifier = Modifier.testTag("share_chat_invite_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = "Share invite link",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ConversationRow(
    conversation: ChatConversation,
    myUid: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
        border = BorderStroke(0.9.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("conversation_row_${conversation.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MonogramAvatar(name = conversation.peerName, seedKey = conversation.peerUid)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = conversation.peerName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = formatChatTimestamp(conversation.lastMessageAtMs),
                        fontFamily = CourierPrimeFamily,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(3.dp))
                val preview = when {
                    conversation.lastMessageText.isBlank() -> "Say hello 👋"
                    conversation.lastSenderUid == myUid -> "You: ${conversation.lastMessageText}"
                    else -> conversation.lastMessageText
                }
                Text(
                    text = preview,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun PersonSearchRow(
    person: ChatProfile,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("search_person_${person.userId}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MonogramAvatar(name = person.displayName, seedKey = person.userId)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = person.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Tap to start chatting",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                contentDescription = "Message ${person.displayName}",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
internal fun MonogramAvatar(
    name: String,
    seedKey: String,
    sizeDp: Int = 44
) {
    val palette = listOf(
        Color(0xFFD4A373),
        Color(0xFFB56576),
        Color(0xFF6D8B74),
        Color(0xFF5C6B73),
        Color(0xFFC97C5D),
        Color(0xFF8C6D62)
    )
    val bg = palette[(seedKey.hashCode().let { if (it < 0) -it else it }) % palette.size]
    val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initial,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = Color.White
        )
    }
}

@Composable
private fun InboxEmptyState(
    isGeneratingInvite: Boolean,
    onNewMessage: () -> Unit,
    onInviteByLink: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.size(72.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.ChatBubbleOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(34.dp)
                )
            }
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = "No messages yet",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Tap the pencil icon to search for friends or share an invite link to start a conversation.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(22.dp))
        Button(
            onClick = onNewMessage,
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier.testTag("inbox_empty_new_message_button")
        ) {
            Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("New message")
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = onInviteByLink,
            enabled = !isGeneratingInvite,
            shape = RoundedCornerShape(50),
            modifier = Modifier.testTag("inbox_empty_invite_button")
        ) {
            if (isGeneratingInvite) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
            } else {
                Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(8.dp))
            Text("Invite by link")
        }
    }
}

@Composable
private fun InboxSignedOutState(
    onSignInWithGoogle: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.size(72.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.ChatBubbleOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(34.dp)
                )
            }
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = "Sign in to chat",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Sign in with Google so friends can find you, open your invite links, and message you in real time.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(22.dp))
        Button(
            onClick = onSignInWithGoogle,
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier.testTag("inbox_signin_button")
        ) {
            Text("Sign in with Google")
        }
    }
}

private fun launchChatInviteShareSheet(context: Context, link: String) {
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "Chat with me on Ticket Memories")
        putExtra(
            Intent.EXTRA_TEXT,
            "Let's share memories and chat on Ticket Memories! Open this invite link:\n$link"
        )
    }
    context.startActivity(Intent.createChooser(shareIntent, "Invite to chat"))
}

private fun formatChatTimestamp(epochMs: Long): String {
    if (epochMs <= 0L) return ""
    val now = System.currentTimeMillis()
    val diff = (now - epochMs).coerceAtLeast(0L)
    return when {
        diff < 60_000L -> "Now"
        diff < 3_600_000L -> "${diff / 60_000L}m"
        diff < 86_400_000L -> SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(epochMs))
        else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(epochMs))
    }
}
