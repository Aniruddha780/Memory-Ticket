package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.BorderColor
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.chat.DirectoryUser
import com.example.data.chat.E2eeChatEngine
import com.example.data.local.LocalConversationEntity
import com.example.data.remote.ChatRepository
import com.example.ui.components.BlockedUsersDialog
import com.example.ui.components.ChatAvatar
import com.example.ui.components.ChatPalette
import com.example.ui.components.FindFriendsSetupDialog
import com.example.ui.components.InviteLinkDialog
import com.example.ui.components.NewMessageComposeSheet
import com.example.ui.components.PaperGrainOverlay
import com.example.ui.theme.CourierPrimeFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ChatInboxScreen(
    e2eeEngine: E2eeChatEngine?,
    chatRepository: ChatRepository,
    currentUserId: String?,
    currentUserName: String,
    currentUserPhotoUrl: String,
    onSignInWithGoogle: () -> Unit,
    onOpenConversation: (LocalConversationEntity) -> Unit,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit,
    showBackButton: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var searchQuery by remember { mutableStateOf("") }
    var directoryResults by remember { mutableStateOf<List<DirectoryUser>>(emptyList()) }
    var isSearchingDirectory by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showPeopleDialog by remember { mutableStateOf(false) }
    var showInviteDialog by remember { mutableStateOf(false) }
    var createdInviteLink by remember { mutableStateOf<String?>(null) }
    var isJoiningByLink by remember { mutableStateOf(false) }
    var showBlockedDialog by remember { mutableStateOf(false) }
    var isCreatingInvite by remember { mutableStateOf(false) }
    var showPhoneSetupDialog by remember { mutableStateOf(false) }
    var isSavingPhone by remember { mutableStateOf(false) }
    val contactPrefs = remember(context) {
        context.getSharedPreferences("tm_contact_discovery", Context.MODE_PRIVATE)
    }
    var hasOwnPhoneHash by remember(currentUserId) {
        mutableStateOf(
            currentUserId != null &&
                !contactPrefs.getString("phone_hash_$currentUserId", null).isNullOrBlank()
        )
    }

    val conversationsFlow = remember(e2eeEngine) { e2eeEngine?.observeConversations() }
    val conversations by (conversationsFlow?.collectAsStateWithLifecycle(initialValue = emptyList())
        ?: remember { mutableStateOf(emptyList<LocalConversationEntity>()) })

    val blockedUids by (e2eeEngine?.blockedUids?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(emptySet<String>()) })

    val filteredConversations = remember(conversations, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) conversations
        else conversations.filter {
            it.title.lowercase().contains(q) || it.lastMessagePreview.lowercase().contains(q)
        }
    }

    LaunchedEffect(searchQuery, e2eeEngine, currentUserId) {
        if (e2eeEngine == null || currentUserId == null) return@LaunchedEffect
        val q = searchQuery.trim()
        if (q.isEmpty()) {
            directoryResults = emptyList()
            return@LaunchedEffect
        }
        delay(220)
        isSearchingDirectory = true
        e2eeEngine.searchUsers(q)
            .onSuccess { directoryResults = it }
            .onFailure { directoryResults = emptyList() }
        isSearchingDirectory = false
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ChatPalette.Background)
    ) {
        PaperGrainOverlay(
            modifier = Modifier.fillMaxSize(),
            dotColor = ChatPalette.PrimaryBrown.copy(alpha = 0.025f)
        )

        Column(modifier = Modifier.fillMaxSize()) {
            // Vintage Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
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
                            tint = ChatPalette.PrimaryBrown
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = if (showBackButton) 4.dp else 8.dp)
                ) {
                    Text(
                        text = "Messages",
                        style = MaterialTheme.typography.headlineMedium,
                        color = ChatPalette.PrimaryBrown,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (currentUserId != null && e2eeEngine != null) {
                    IconButton(
                        onClick = {
                            showPeopleDialog = true
                            scope.launch {
                                isSearchingDirectory = true
                                e2eeEngine.searchUsers("").onSuccess { directoryResults = it }
                                isSearchingDirectory = false
                            }
                            if (createdInviteLink.isNullOrBlank() && !isCreatingInvite) {
                                isCreatingInvite = true
                                scope.launch {
                                    chatRepository.createInviteLink(currentUserName, currentUserPhotoUrl)
                                        .onSuccess { createdInviteLink = it }
                                        .onFailure { onShowMessage("Could not create invite link right now.") }
                                    isCreatingInvite = false
                                }
                            }
                        },
                        modifier = Modifier.testTag("inbox_compose_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.BorderColor,
                            contentDescription = "New message, invite link & contacts",
                            tint = ChatPalette.PrimaryBrown
                        )
                    }

                    Box {
                        IconButton(
                            onClick = { showOverflowMenu = true },
                            modifier = Modifier.testTag("inbox_menu_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.MoreVert,
                                contentDescription = "More chat options",
                                tint = ChatPalette.PrimaryBrown
                            )
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false },
                            containerColor = ChatPalette.Background
                        ) {
                            DropdownMenuItem(
                                text = { Text("Blocked users (${blockedUids.size})", color = ChatPalette.PrimaryBrown) },
                                leadingIcon = { Icon(Icons.Outlined.Block, contentDescription = null, tint = ChatPalette.PrimaryBrown) },
                                onClick = {
                                    showOverflowMenu = false
                                    showBlockedDialog = true
                                },
                                modifier = Modifier.testTag("menu_blocked_users")
                            )
                        }
                    }
                }
            }

            if (currentUserId == null || e2eeEngine == null) {
                SignedOutChatState(onSignInWithGoogle = onSignInWithGoogle)
            } else {
                // Search Bar
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text("Search people or chats…", color = ChatPalette.MutedBrown, fontSize = 14.sp)
                    },
                    leadingIcon = {
                        Icon(Icons.Outlined.Search, contentDescription = null, tint = ChatPalette.SecondaryBrown)
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Clear search", tint = ChatPalette.SecondaryBrown)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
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
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("inbox_search_input")
                )

                Spacer(Modifier.height(10.dp))

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 4.dp,
                        bottom = 110.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Search directory results when typing
                    if (searchQuery.trim().isNotEmpty()) {
                        item {
                            Text(
                                text = "PEOPLE",
                                style = MaterialTheme.typography.labelSmall,
                                color = ChatPalette.MutedBrown,
                                letterSpacing = 1.sp,
                                modifier = Modifier.padding(vertical = 4.dp, horizontal = 4.dp)
                            )
                        }
                        if (isSearchingDirectory) {
                            item {
                                Box(modifier = Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(color = ChatPalette.PrimaryBrown, modifier = Modifier.size(22.dp))
                                }
                            }
                        } else if (directoryResults.isEmpty()) {
                            item {
                                Text(
                                    text = "No matching friends found.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ChatPalette.MutedBrown,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                                )
                            }
                        } else {
                            items(directoryResults, key = { "dir_${it.userId}" }) { user ->
                                DirectoryUserCard(
                                    user = user,
                                    onClick = {
                                        scope.launch {
                                            e2eeEngine.startDirectConversation(user.userId, user.displayName, user.photoUrl)
                                                .onSuccess { conv ->
                                                    searchQuery = ""
                                                    onOpenConversation(conv)
                                                }
                                                .onFailure { onShowMessage(it.message ?: "Could not open chat.") }
                                        }
                                    }
                                )
                            }
                        }
                        item {
                            HorizontalDivider(color = ChatPalette.SoftDivider, modifier = Modifier.padding(vertical = 6.dp))
                        }
                    }

                    // Active local conversations
                    if (filteredConversations.isEmpty()) {
                        item {
                            EmptyInboxCard(
                                onFindPeople = {
                                    showPeopleDialog = true
                                    scope.launch {
                                        isSearchingDirectory = true
                                        e2eeEngine.searchUsers("").onSuccess { directoryResults = it }
                                        isSearchingDirectory = false
                                    }
                                },
                                onInviteByLink = {
                                    showInviteDialog = true
                                    if (createdInviteLink.isNullOrBlank() && !isCreatingInvite) {
                                        isCreatingInvite = true
                                        scope.launch {
                                            chatRepository.createInviteLink(currentUserName, currentUserPhotoUrl)
                                                .onSuccess { createdInviteLink = it }
                                                .onFailure { onShowMessage("Could not create invite link right now.") }
                                            isCreatingInvite = false
                                        }
                                    }
                                }
                            )
                        }
                    } else {
                        items(filteredConversations, key = { it.id }) { convo ->
                            ConversationRowCard(
                                conversation = convo,
                                onClick = { onOpenConversation(convo) }
                            )
                        }
                    }
                }
            }
        }

        // Pinterest-style New People Chat FAB
        if (currentUserId != null && e2eeEngine != null) {
            FloatingActionButton(
                onClick = {
                    showPeopleDialog = true
                    scope.launch {
                        isSearchingDirectory = true
                        e2eeEngine.searchUsers("").onSuccess { directoryResults = it }
                        isSearchingDirectory = false
                    }
                },
                containerColor = ChatPalette.PrimaryBrown,
                contentColor = ChatPalette.Background,
                shape = CircleShape,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 20.dp, bottom = 96.dp)
                    .testTag("inbox_new_message_fab")
            ) {
                Icon(Icons.Outlined.PersonAdd, contentDescription = "Message people")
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
                        onShowMessage(err.message ?: "That invite link is invalid or expired.")
                    }
                isJoiningByLink = false
            }
        }
    }

    if (showPeopleDialog && e2eeEngine != null) {
        val shareInviteLinkAction: (String) -> Unit = { link ->
            val share = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, ChatRepository.buildInviteShareText(link))
            }
            context.startActivity(Intent.createChooser(share, "Share Invite Link"))
        }
        val ensureInviteLinkAction: () -> Unit = {
            if (!isCreatingInvite) {
                isCreatingInvite = true
                scope.launch {
                    chatRepository.createInviteLink(currentUserName, currentUserPhotoUrl)
                        .onSuccess { createdInviteLink = it }
                        .onFailure { onShowMessage("Could not create invite link right now.") }
                    isCreatingInvite = false
                }
            }
        }
        NewMessageComposeSheet(
            directoryUsers = directoryResults,
            isLoadingUsers = isSearchingDirectory,
            inviteLink = createdInviteLink,
            isCreatingInviteLink = isCreatingInvite,
            isJoiningByLink = isJoiningByLink,
            onSearchQueryChange = { query ->
                scope.launch {
                    isSearchingDirectory = true
                    e2eeEngine.searchUsers(query.trim())
                        .onSuccess { directoryResults = it }
                    isSearchingDirectory = false
                }
            },
            onSelectPerson = { user ->
                scope.launch {
                    e2eeEngine.startDirectConversation(user.userId, user.displayName, user.photoUrl)
                        .onSuccess { conv ->
                            showPeopleDialog = false
                            onOpenConversation(conv)
                        }
                        .onFailure { onShowMessage(it.message ?: "Could not open chat.") }
                }
            },
            onRetryCreateInvite = ensureInviteLinkAction,
            onCopyInviteLink = { link ->
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Invite Link", link))
                onShowMessage("Copied | Invite link copied to clipboard.")
            },
            onShareInviteLink = shareInviteLinkAction,
            onInviteContact = { contact ->
                val existing = createdInviteLink
                if (!existing.isNullOrBlank()) {
                    val text = "Hey ${contact.displayName}! ${ChatRepository.buildInviteShareText(existing)}"
                    val share = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, text)
                    }
                    context.startActivity(Intent.createChooser(share, "Invite ${contact.displayName}"))
                } else if (!isCreatingInvite) {
                    isCreatingInvite = true
                    scope.launch {
                        chatRepository.createInviteLink(currentUserName, currentUserPhotoUrl)
                            .onSuccess { link ->
                                createdInviteLink = link
                                val text = "Hey ${contact.displayName}! ${ChatRepository.buildInviteShareText(link)}"
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, text)
                                }
                                context.startActivity(Intent.createChooser(share, "Invite ${contact.displayName}"))
                            }
                            .onFailure { onShowMessage("Could not create invite link right now.") }
                        isCreatingInvite = false
                    }
                }
            },
            onJoinByLink = joinByInviteLink,
            onLoadContactMatches = { hashes ->
                e2eeEngine.findContactsOnApp(hashes).getOrDefault(emptyList())
            },
            hasOwnPhoneHash = hasOwnPhoneHash,
            onOpenPhoneSetup = {
                showPeopleDialog = false
                showPhoneSetupDialog = true
            },
            onDismiss = { showPeopleDialog = false }
        )
    }

    if (showPhoneSetupDialog && e2eeEngine != null && currentUserId != null) {
        FindFriendsSetupDialog(
            title = "Add Your Phone Number",
            isSaving = isSavingPhone,
            showSkipButton = true,
            onConfirm = { phone, _ ->
                if (phone.isBlank()) {
                    showPhoneSetupDialog = false
                    showPeopleDialog = true
                    return@FindFriendsSetupDialog
                }
                isSavingPhone = true
                scope.launch {
                    e2eeEngine.updateOwnPhoneHash(phone)
                        .onSuccess { hash ->
                            contactPrefs.edit()
                                .putString("phone_hash_$currentUserId", hash)
                                .putBoolean("contact_setup_done_$currentUserId", true)
                                .apply()
                            hasOwnPhoneHash = true
                            showPhoneSetupDialog = false
                            showPeopleDialog = true
                            onShowMessage("Saved | Friends with your number can now find you.")
                        }
                        .onFailure { err ->
                            onShowMessage(err.message ?: "Could not save phone number.")
                        }
                    isSavingPhone = false
                }
            },
            onSkip = { showPhoneSetupDialog = false }
        )
    }

    if (showInviteDialog && e2eeEngine != null) {
        InviteLinkDialog(
            inviteLink = createdInviteLink,
            isCreatingLink = isCreatingInvite,
            isJoining = isJoiningByLink,
            onRetryCreate = {
                if (!isCreatingInvite) {
                    isCreatingInvite = true
                    scope.launch {
                        chatRepository.createInviteLink(currentUserName, currentUserPhotoUrl)
                            .onSuccess { createdInviteLink = it }
                            .onFailure { onShowMessage("Could not create invite link right now.") }
                        isCreatingInvite = false
                    }
                }
            },
            onCopyLink = { link ->
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Invite Link", link))
                onShowMessage("Copied | Invite link copied to clipboard.")
            },
            onShareLink = { link ->
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, ChatRepository.buildInviteShareText(link))
                }
                context.startActivity(Intent.createChooser(share, "Share Invite Link"))
            },
            onJoinByLink = joinByInviteLink,
            onDismiss = { showInviteDialog = false }
        )
    }

    if (showBlockedDialog && e2eeEngine != null) {
        BlockedUsersDialog(
            blockedUids = blockedUids,
            onUnblock = { uid -> scope.launch { e2eeEngine.unblockPeer(uid) } },
            onDismiss = { showBlockedDialog = false }
        )
    }
}

@Composable
private fun SignedOutChatState(onSignInWithGoogle: () -> Unit) {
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
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = ChatPalette.PrimaryBrown,
                    modifier = Modifier.size(36.dp)
                )
            }
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = "Private Messages",
            style = MaterialTheme.typography.headlineSmall,
            color = ChatPalette.PrimaryBrown,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Sign in with Google to exchange Signal-encrypted messages, photos, and memory tickets with friends.",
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

@Composable
private fun EmptyInboxCard(
    onFindPeople: () -> Unit,
    onInviteByLink: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = ChatPalette.CardCream,
        border = BorderStroke(1.dp, ChatPalette.SubtleBorder),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Outlined.PersonAdd,
                contentDescription = null,
                tint = ChatPalette.SecondaryBrown,
                modifier = Modifier.size(30.dp)
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Message your people",
                style = MaterialTheme.typography.titleMedium,
                color = ChatPalette.PrimaryBrown,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Search for a friend above, paste an invite link, or share your link to start chatting.",
                style = MaterialTheme.typography.bodySmall,
                color = ChatPalette.SecondaryBrown,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onFindPeople,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ChatPalette.PrimaryBrown,
                        contentColor = ChatPalette.Background
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("empty_find_people_button")
                ) {
                    Text("Find People")
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = ChatPalette.Background,
                    border = BorderStroke(1.dp, ChatPalette.SubtleBorder),
                    modifier = Modifier
                        .height(48.dp)
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onInviteByLink)
                        .testTag("empty_invite_link_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Link,
                            contentDescription = null,
                            tint = ChatPalette.PrimaryBrown,
                            modifier = Modifier.size(16.dp)
                        )
                        Text("Invite", color = ChatPalette.PrimaryBrown, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun DirectoryUserCard(
    user: DirectoryUser,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ChatPalette.CardSoft,
        border = BorderStroke(1.dp, ChatPalette.SubtleBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("directory_user_${user.userId}")
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChatAvatar(
                name = user.displayName,
                photoUrl = user.photoUrl,
                sizeDp = 44
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = user.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = ChatPalette.PrimaryBrown,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (user.hasKeyBundle) "Encrypted key ready" else "Awaiting first sign-in to chat",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (user.hasKeyBundle) ChatPalette.VerifiedSage else ChatPalette.SecondaryBrown
                )
            }
            Icon(
                imageVector = Icons.Outlined.Lock,
                contentDescription = null,
                tint = ChatPalette.SecondaryBrown,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun ConversationRowCard(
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
                kotlinx.coroutines.delay(remaining)
            }
            typingExpired = true
        } else {
            typingExpired = true
        }
    }
    val isTyping = conversation.typingUserName.isNotBlank() && !typingExpired

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ChatPalette.CardCream,
        border = BorderStroke(1.dp, ChatPalette.SoftDivider),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("conversation_item_${conversation.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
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
                                contentDescription = "${conversation.title} group",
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

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = conversation.title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = if (conversation.unreadCount > 0) FontWeight.Bold else FontWeight.SemiBold
                        ),
                        color = ChatPalette.PrimaryBrown,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (conversation.isVerified) {
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            Icons.Outlined.VerifiedUser,
                            contentDescription = "Safety number verified",
                            tint = ChatPalette.VerifiedSage,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                AnimatedVisibility(visible = isTyping, enter = fadeIn(), exit = fadeOut()) {
                    Text(
                        text = "${conversation.typingUserName} is typing…",
                        style = MaterialTheme.typography.bodySmall,
                        color = ChatPalette.VerifiedSage,
                        maxLines = 1
                    )
                }
                if (!isTyping) {
                    Text(
                        text = when {
                            conversation.isBlocked -> "Blocked"
                            conversation.identityChanged -> "Security key changed — tap to verify"
                            conversation.lastMessagePreview.isNotBlank() -> conversation.lastMessagePreview
                            else -> "End-to-end encrypted chat"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = when {
                            conversation.identityChanged -> ChatPalette.WarningTerracotta
                            conversation.unreadCount > 0 -> ChatPalette.PrimaryBrown
                            else -> ChatPalette.SecondaryBrown
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(Modifier.width(8.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formatInboxTime(conversation.lastMessageAtMs),
                    fontFamily = CourierPrimeFamily,
                    fontSize = 10.sp,
                    color = ChatPalette.MutedBrown
                )
                Spacer(Modifier.height(6.dp))
                if (conversation.unreadCount > 0) {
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
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = "Encrypted",
                        tint = ChatPalette.MutedBrown.copy(alpha = 0.7f),
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
    }
}

private fun formatInboxTime(epochMs: Long): String {
    if (epochMs <= 0L) return ""
    val now = System.currentTimeMillis()
    val diff = (now - epochMs).coerceAtLeast(0L)
    return when {
        diff < 60_000L -> "Now"
        diff < 86_400_000L -> SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(epochMs))
        else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(epochMs))
    }
}
