package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.chat.E2eeChatEngine
import com.example.data.chat.SharedTicketSnapshot
import com.example.data.local.LocalConversationEntity
import kotlinx.coroutines.launch

/**
 * Instagram-style bottom share sheet styled in the vintage cream & brown Ticket Memories palette.
 * Shows your chat/invited people FIRST in a horizontal avatar row (supporting multi-select +
 * Signal-encrypted direct send), followed directly underneath by action buttons (Copy, Other Apps, More).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareToChatDialog(
    initialText: String,
    e2eeEngine: E2eeChatEngine?,
    currentUserId: String?,
    onSignInWithGoogle: () -> Unit,
    onSentToConversation: (LocalConversationEntity) -> Unit,
    onDismiss: () -> Unit,
    title: String = "Share",
    subtitle: String = "Send encrypted to a friend first, or share to other apps.",
    onShareToOtherApps: ((String) -> Unit)? = null,
    onShowToast: ((String) -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var messageText by remember(initialText) { mutableStateOf(initialText) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var isSending by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val conversationsFlow = remember(e2eeEngine) { e2eeEngine?.observeConversations() }
    val conversations by (conversationsFlow?.collectAsStateWithLifecycle(initialValue = emptyList())
        ?: remember { mutableStateOf(emptyList<LocalConversationEntity>()) })

    val openSystemShare: () -> Unit = {
        if (onShareToOtherApps != null) {
            onShareToOtherApps(messageText)
        } else {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, messageText)
            }
            context.startActivity(Intent.createChooser(intent, "Share"))
        }
    }

    val copyToClipboard: () -> Unit = {
        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cb.setPrimaryClip(ClipData.newPlainText("Shared note", messageText))
        onShowToast?.invoke("Copied | Ready to paste anywhere.")
        onDismiss()
    }

    ModalBottomSheet(
        onDismissRequest = { if (!isSending) onDismiss() },
        sheetState = sheetState,
        containerColor = ChatPalette.Background,
        contentColor = ChatPalette.PrimaryBrown,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        modifier = Modifier.testTag("instagram_share_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 28.dp)
        ) {
            // Header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = ChatPalette.PrimaryBrown
                    )
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = "End-to-end encrypted",
                        tint = ChatPalette.VerifiedSage,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = ChatPalette.SecondaryBrown
                )
            }

            Spacer(Modifier.height(14.dp))

            // SECTION 1 (FIRST): People in your chat / invited list — Instagram-style horizontal avatars
            if (currentUserId == null || e2eeEngine == null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ChatPalette.CardCream,
                    border = BorderStroke(1.dp, ChatPalette.SubtleBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Sign in to see your invited friends and send privately.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ChatPalette.SecondaryBrown,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = onSignInWithGoogle,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ChatPalette.PrimaryBrown,
                                contentColor = ChatPalette.Background
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("share_signin_button")
                        ) {
                            Text("Sign in")
                        }
                    }
                }
            } else {
                Text(
                    text = "SEND TO PEOPLE",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    ),
                    color = ChatPalette.MutedBrown,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                Spacer(Modifier.height(10.dp))

                if (conversations.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = ChatPalette.CardCream,
                        border = BorderStroke(1.dp, ChatPalette.SoftDivider),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                    ) {
                        Text(
                            text = "No friends in your chat list yet. Invite someone from Chat to see them right here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ChatPalette.SecondaryBrown,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                } else {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("share_people_row")
                    ) {
                        items(conversations, key = { it.id }) { convo ->
                            val isSelected = convo.id in selectedIds
                            ShareContactAvatarItem(
                                conversation = convo,
                                isSelected = isSelected,
                                onClick = {
                                    selectedIds = if (isSelected) selectedIds - convo.id else selectedIds + convo.id
                                }
                            )
                        }
                    }
                }

                // Inline message editor + Send button when at least one person is picked
                if (selectedIds.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        VintageOutlinedTextField(
                            value = messageText,
                            onValueChange = { messageText = it },
                            label = "Add a message",
                            singleLine = false,
                            maxLines = 3,
                            modifier = Modifier.testTag("share_message_input")
                        )
                        Button(
                            enabled = !isSending && messageText.isNotBlank(),
                            onClick = {
                                val targets = conversations.filter { it.id in selectedIds }
                                if (targets.isEmpty()) return@Button
                                isSending = true
                                errorText = null
                                scope.launch {
                                    var firstSuccess: LocalConversationEntity? = null
                                    var lastError: String? = null
                                    targets.forEach { target ->
                                        e2eeEngine.sendTextMessage(target.id, messageText)
                                            .onSuccess { if (firstSuccess == null) firstSuccess = target }
                                            .onFailure { lastError = it.message }
                                    }
                                    isSending = false
                                    val sentConvo = firstSuccess
                                    if (sentConvo != null) {
                                        onShowToast?.invoke(
                                            if (targets.size == 1) "Sent to ${sentConvo.title}"
                                            else "Sent to ${targets.size} chats"
                                        )
                                        onSentToConversation(sentConvo)
                                    } else {
                                        errorText = lastError ?: "Could not send message."
                                    }
                                }
                            },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ChatPalette.PrimaryBrown,
                                contentColor = ChatPalette.Background
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("share_send_selected_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = when {
                                    isSending -> "Encrypting & sending…"
                                    selectedIds.size == 1 -> "Send"
                                    else -> "Send to ${selectedIds.size}"
                                },
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            errorText?.let {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = it,
                    color = ChatPalette.WarningTerracotta,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }

            Spacer(Modifier.height(18.dp))
            HorizontalDivider(color = ChatPalette.SoftDivider, modifier = Modifier.padding(horizontal = 20.dp))
            Spacer(Modifier.height(14.dp))

            // SECTION 2 (UNDER PEOPLE): Instagram-style circular action buttons row
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("share_actions_row")
            ) {
                item {
                    ShareActionCircle(
                        label = "Copy",
                        icon = Icons.Outlined.ContentCopy,
                        testTag = "share_action_copy",
                        onClick = copyToClipboard
                    )
                }
                item {
                    ShareActionCircle(
                        label = "Share",
                        icon = Icons.Outlined.Share,
                        testTag = "share_choice_other_apps_button",
                        onClick = {
                            onDismiss()
                            openSystemShare()
                        }
                    )
                }
                item {
                    ShareActionCircle(
                        label = "More",
                        icon = Icons.Outlined.MoreHoriz,
                        testTag = "share_action_more",
                        onClick = {
                            onDismiss()
                            openSystemShare()
                        }
                    )
                }
            }
        }
    }
}

/**
 * Instagram-style share sheet used on Ticket Preview and Gift Envelope dialogs.
 * Shows your chat/invited people FIRST in a horizontal avatar row (when [e2eeEngine] is provided),
 * and places Share / Copy / Other Apps action buttons underneath.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareDestinationChoiceDialog(
    title: String,
    subtitle: String,
    onSendInChat: () -> Unit,
    onShareToOtherApps: () -> Unit,
    onDismiss: () -> Unit,
    shareText: String = "",
    ticketSnapshot: SharedTicketSnapshot? = null,
    e2eeEngine: E2eeChatEngine? = null,
    currentUserId: String? = null,
    onSignInWithGoogle: () -> Unit = {},
    onSentToConversation: (LocalConversationEntity) -> Unit = {},
    onDownload: (() -> Unit)? = null,
    onInviteFriend: (() -> Unit)? = null,
    onShowToast: ((String) -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val conversationsFlow = remember(e2eeEngine) { e2eeEngine?.observeConversations() }
    val conversations by (conversationsFlow?.collectAsStateWithLifecycle(initialValue = emptyList())
        ?: remember { mutableStateOf(emptyList<LocalConversationEntity>()) })

    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var isSending by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = { if (!isSending) onDismiss() },
        sheetState = sheetState,
        containerColor = ChatPalette.Background,
        contentColor = ChatPalette.PrimaryBrown,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        modifier = Modifier.testTag("share_destination_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 28.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = ChatPalette.PrimaryBrown
                    )
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = "Encrypted",
                        tint = ChatPalette.VerifiedSage,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = ChatPalette.SecondaryBrown
                )
            }

            Spacer(Modifier.height(14.dp))

            // SECTION 1 (FIRST): People in your invited/chat list — Instagram-style circular avatars
            if (e2eeEngine != null && currentUserId != null) {
                Text(
                    text = "SEND TO PEOPLE",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    ),
                    color = ChatPalette.MutedBrown,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                Spacer(Modifier.height(10.dp))
                if (conversations.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = ChatPalette.CardCream,
                        border = BorderStroke(1.dp, ChatPalette.SoftDivider),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Invite friends to chat and they'll appear right here for one-tap sharing.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ChatPalette.SecondaryBrown,
                                modifier = Modifier.weight(1f)
                            )
                            if (onInviteFriend != null) {
                                Button(
                                    onClick = {
                                        onDismiss()
                                        onInviteFriend()
                                    },
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ChatPalette.PrimaryBrown,
                                        contentColor = ChatPalette.Background
                                    ),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("share_invite_friend_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Link,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Invite")
                                }
                            }
                        }
                    }
                } else {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("share_people_row")
                    ) {
                        items(conversations, key = { it.id }) { convo ->
                            val isSelected = convo.id in selectedIds
                            ShareContactAvatarItem(
                                conversation = convo,
                                isSelected = isSelected,
                                onClick = {
                                    selectedIds = if (isSelected) selectedIds - convo.id else selectedIds + convo.id
                                }
                            )
                        }
                    }
                    if (selectedIds.isNotEmpty()) {
                        Spacer(Modifier.height(14.dp))
                        Button(
                            enabled = !isSending,
                            onClick = {
                                val targets = conversations.filter { it.id in selectedIds }
                                if (targets.isEmpty()) return@Button
                                isSending = true
                                scope.launch {
                                    var firstSuccess: LocalConversationEntity? = null
                                    targets.forEach { target ->
                                        val res = if (ticketSnapshot != null) {
                                            e2eeEngine.sendTicketMessage(target.id, ticketSnapshot)
                                        } else {
                                            e2eeEngine.sendTextMessage(target.id, shareText)
                                        }
                                        res.onSuccess { if (firstSuccess == null) firstSuccess = target }
                                    }
                                    isSending = false
                                    val sentConvo = firstSuccess
                                    if (sentConvo != null) {
                                        onShowToast?.invoke(
                                            if (targets.size == 1) "Sent to ${sentConvo.title}"
                                            else "Sent to ${targets.size} chats"
                                        )
                                        onDismiss()
                                        onSentToConversation(sentConvo)
                                    } else {
                                        onShowToast?.invoke("Could not send right now.")
                                    }
                                }
                            },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ChatPalette.PrimaryBrown,
                                contentColor = ChatPalette.Background
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                                .height(48.dp)
                                .testTag("share_send_selected_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = when {
                                    isSending -> "Encrypting & sending…"
                                    selectedIds.size == 1 -> "Send"
                                    else -> "Send to ${selectedIds.size}"
                                },
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ChatPalette.CardCream,
                    border = BorderStroke(1.dp, ChatPalette.SubtleBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Sign in to see your invited friends and share right inside chat.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ChatPalette.SecondaryBrown,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = onSignInWithGoogle,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ChatPalette.PrimaryBrown,
                                contentColor = ChatPalette.Background
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("share_signin_button")
                        ) {
                            Text("Sign in")
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            HorizontalDivider(color = ChatPalette.SoftDivider, modifier = Modifier.padding(horizontal = 20.dp))
            Spacer(Modifier.height(14.dp))

            // SECTION 2 (UNDER PEOPLE): Instagram-style circular action buttons row
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("share_actions_row")
            ) {
                if (shareText.isNotBlank()) {
                    item {
                        ShareActionCircle(
                            label = "Copy",
                            icon = Icons.Outlined.ContentCopy,
                            testTag = "share_action_copy",
                            onClick = {
                                val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cb.setPrimaryClip(ClipData.newPlainText("Memory Ticket", shareText))
                                onShowToast?.invoke("Copied | Ticket text copied to clipboard.")
                                onDismiss()
                            }
                        )
                    }
                }
                item {
                    ShareActionCircle(
                        label = "Share",
                        icon = Icons.Outlined.Share,
                        testTag = "share_choice_other_apps_button",
                        onClick = {
                            onDismiss()
                            onShareToOtherApps()
                        }
                    )
                }
                if (onDownload != null) {
                    item {
                        ShareActionCircle(
                            label = "Download",
                            icon = Icons.Outlined.Download,
                            testTag = "share_action_download",
                            onClick = {
                                onDismiss()
                                onDownload()
                            }
                        )
                    }
                }
                item {
                    ShareActionCircle(
                        label = "Chat",
                        icon = Icons.Outlined.Lock,
                        testTag = "share_action_open_chat",
                        onClick = {
                            onDismiss()
                            onSendInChat()
                        }
                    )
                }
                if (onInviteFriend != null) {
                    item {
                        ShareActionCircle(
                            label = "Invite",
                            icon = Icons.Outlined.Link,
                            testTag = "share_action_invite",
                            onClick = {
                                onDismiss()
                                onInviteFriend()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShareContactAvatarItem(
    conversation: LocalConversationEntity,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(72.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp)
            .testTag("share_target_${conversation.id}")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(60.dp)
                .then(
                    if (isSelected) {
                        Modifier
                            .clip(CircleShape)
                            .border(2.5.dp, ChatPalette.PrimaryBrown, CircleShape)
                            .padding(3.dp)
                    } else {
                        Modifier.padding(2.dp)
                    }
                )
        ) {
            if (conversation.isGroup) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(ChatPalette.SecondaryBrown),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Groups,
                        contentDescription = conversation.title,
                        tint = ChatPalette.Background,
                        modifier = Modifier.size(24.dp)
                    )
                }
            } else {
                ChatAvatar(
                    name = conversation.title,
                    photoUrl = conversation.peerPhotoUrl,
                    sizeDp = 54
                )
            }

            if (isSelected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(ChatPalette.Background)
                        .padding(2.dp)
                        .clip(CircleShape)
                        .background(ChatPalette.PrimaryBrown),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Check,
                        contentDescription = "Selected",
                        tint = ChatPalette.Background,
                        modifier = Modifier.size(12.dp)
                    )
                }
            } else if (!conversation.isGroup && conversation.peerOnline) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(ChatPalette.Background)
                        .padding(2.dp)
                        .clip(CircleShape)
                        .background(ChatPalette.OnlineDot)
                )
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(
            text = conversation.title.split(" ").firstOrNull().orEmpty().ifBlank { conversation.title },
            fontSize = 11.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            color = ChatPalette.PrimaryBrown,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ShareActionCircle(
    label: String,
    icon: ImageVector,
    testTag: String,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(68.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp)
            .testTag(testTag)
    ) {
        Surface(
            shape = CircleShape,
            color = ChatPalette.CardCream,
            border = BorderStroke(1.dp, ChatPalette.SubtleBorder),
            modifier = Modifier.size(52.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = ChatPalette.PrimaryBrown,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            color = ChatPalette.SecondaryBrown,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}
