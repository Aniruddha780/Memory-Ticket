package com.example.ui.components

import android.Manifest
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.chat.DeviceContactSuggestion
import com.example.data.chat.DeviceContactsHelper
import com.example.data.chat.DirectoryUser
import java.util.Locale

/**
 * Pinterest-style "New message" sheet matching the clean minimal layout:
 *  - Header: Back arrow, centered "New message", pill "Next" button
 *  - Rounded pill search bar ("Search for people")
 *  - Minimal people rows (avatar, name, @handle, rounded "Add" button)
 *  - Instant personal invite link (0ms, no generation delay) + contacts matching
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewMessageComposeSheet(
    directoryUsers: List<DirectoryUser>,
    isLoadingUsers: Boolean,
    inviteLink: String,
    isJoiningByLink: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onSelectPerson: (DirectoryUser) -> Unit,
    onCopyInviteLink: (String) -> Unit,
    onShareInviteLink: (String) -> Unit,
    onInviteContact: (DeviceContactSuggestion) -> Unit,
    onJoinByLink: (String) -> Unit,
    onDismiss: () -> Unit,
    onLoadContactMatches: suspend (Set<String>) -> List<DirectoryUser> = { emptyList() }
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var searchText by remember { mutableStateOf("") }
    var selectedUser by remember { mutableStateOf<DirectoryUser?>(null) }
    var pasteInput by remember { mutableStateOf("") }

    var hasContactsPermission by remember {
        mutableStateOf(DeviceContactsHelper.hasReadContactsPermission(context))
    }
    var deviceContacts by remember { mutableStateOf<List<DeviceContactSuggestion>>(emptyList()) }
    var phoneHashMatchedUsers by remember { mutableStateOf<List<DirectoryUser>>(emptyList()) }
    var isLoadingContacts by remember { mutableStateOf(false) }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasContactsPermission = granted
    }

    LaunchedEffect(hasContactsPermission) {
        if (hasContactsPermission) {
            isLoadingContacts = true
            val loaded = DeviceContactsHelper.loadSuggestedContacts(context, limit = 120)
            deviceContacts = loaded
            val hashes = loaded.mapNotNull { it.phoneHash.takeIf(String::isNotBlank) }.toSet()
            if (hashes.isNotEmpty()) {
                phoneHashMatchedUsers = onLoadContactMatches(hashes)
            }
            isLoadingContacts = false
        }
    }

    val normalizedQuery = searchText.trim().lowercase(Locale.US)
    val filteredContacts = remember(deviceContacts, normalizedQuery) {
        if (normalizedQuery.isEmpty()) deviceContacts
        else deviceContacts.filter {
            it.displayName.lowercase(Locale.US).contains(normalizedQuery) ||
                it.phoneNumber.contains(normalizedQuery)
        }
    }

    val directoryByPhoneHash = remember(directoryUsers, phoneHashMatchedUsers) {
        (directoryUsers + phoneHashMatchedUsers)
            .filter { it.phoneHash.isNotBlank() }
            .associateBy { it.phoneHash }
    }
    val directoryByLowerName = remember(directoryUsers, phoneHashMatchedUsers) {
        (directoryUsers + phoneHashMatchedUsers)
            .associateBy { it.displayName.trim().lowercase(Locale.US) }
    }
    val matchedContactsOnApp = remember(filteredContacts, directoryByPhoneHash, directoryByLowerName) {
        filteredContacts.mapNotNull { contact ->
            val match = (if (contact.phoneHash.isNotBlank()) directoryByPhoneHash[contact.phoneHash] else null)
                ?: directoryByLowerName[contact.displayName.trim().lowercase(Locale.US)]
            match?.let { contact to it }
        }
    }
    val matchedUserIds = remember(matchedContactsOnApp) {
        matchedContactsOnApp.map { it.second.userId }.toSet()
    }
    val remainingDirectoryUsers = remember(directoryUsers, matchedUserIds) {
        directoryUsers.filter { it.userId !in matchedUserIds }
    }
    val unmatchedContacts = remember(filteredContacts, matchedContactsOnApp) {
        val matchedContactIds = matchedContactsOnApp.map { it.first.id }.toSet()
        filteredContacts.filter { it.id !in matchedContactIds }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ChatPalette.Background,
        contentColor = ChatPalette.PrimaryBrown,
        dragHandle = null,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        modifier = Modifier.testTag("new_message_compose_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp, bottom = 24.dp)
        ) {
            // Pinterest-style Header: < | New message | Next
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .testTag("compose_close_button")
                ) {
                    ModernBackIcon(
                        contentDescription = "Back",
                        tint = ChatPalette.PrimaryBrown
                    )
                }

                Text(
                    text = "New message",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = ChatPalette.PrimaryBrown,
                    modifier = Modifier.align(Alignment.Center)
                )

                Button(
                    enabled = selectedUser != null,
                    onClick = {
                        selectedUser?.let(onSelectPerson)
                    },
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 0.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ChatPalette.PrimaryBrown,
                        contentColor = ChatPalette.Background,
                        disabledContainerColor = ChatPalette.CardSoft,
                        disabledContentColor = ChatPalette.MutedBrown
                    ),
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 6.dp)
                        .height(42.dp)
                        .testTag("compose_next_button")
                ) {
                    Text("Next", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                }
            }

            Spacer(Modifier.height(10.dp))

            // Clean Pinterest pill search bar ("Search for people")
            OutlinedTextField(
                value = searchText,
                onValueChange = {
                    searchText = it
                    onSearchQueryChange(it)
                },
                placeholder = {
                    Text(
                        text = "Search for people",
                        color = ChatPalette.MutedBrown,
                        fontSize = 15.sp
                    )
                },
                trailingIcon = {
                    if (searchText.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                searchText = ""
                                onSearchQueryChange("")
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Clear search",
                                tint = ChatPalette.SecondaryBrown
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(50),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ChatPalette.PrimaryBrown,
                    unfocusedBorderColor = ChatPalette.SubtleBorder,
                    focusedContainerColor = ChatPalette.Background,
                    unfocusedContainerColor = ChatPalette.Background,
                    focusedTextColor = ChatPalette.PrimaryBrown,
                    unfocusedTextColor = ChatPalette.PrimaryBrown,
                    cursorColor = ChatPalette.PrimaryBrown
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .testTag("compose_search_input")
            )

            Spacer(Modifier.height(12.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Contact matches already on Ticket Memories (shown first!)
                if (matchedContactsOnApp.isNotEmpty()) {
                    items(matchedContactsOnApp, key = { "match_${it.first.id}" }) { (contact, matchedUser) ->
                        val isAdded = selectedUser?.userId == matchedUser.userId
                        PersonRow(
                            name = contact.displayName,
                            subtitle = "${toHandle(matchedUser.displayName)} · In contacts",
                            photoUrl = matchedUser.photoUrl.ifBlank { contact.photoUri },
                            actionLabel = if (isAdded) "Added" else "Add",
                            isSelected = isAdded,
                            onRowClick = { onSelectPerson(matchedUser) },
                            onActionClick = {
                                selectedUser = if (isAdded) null else matchedUser
                            },
                            testTag = "compose_matched_contact_${matchedUser.userId}"
                        )
                    }
                }

                // Directory users
                if (isLoadingUsers) {
                    item(key = "users_loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 18.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                color = ChatPalette.PrimaryBrown,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                } else {
                    items(remainingDirectoryUsers, key = { "dir_${it.userId}" }) { user ->
                        val isAdded = selectedUser?.userId == user.userId
                        PersonRow(
                            name = user.displayName,
                            subtitle = toHandle(user.displayName),
                            photoUrl = user.photoUrl,
                            actionLabel = if (isAdded) "Added" else "Add",
                            isSelected = isAdded,
                            onRowClick = { onSelectPerson(user) },
                            onActionClick = {
                                selectedUser = if (isAdded) null else user
                            },
                            testTag = "compose_user_${user.userId}"
                        )
                    }
                }

                if (!isLoadingUsers && directoryUsers.isEmpty() && matchedContactsOnApp.isEmpty() && normalizedQuery.isNotEmpty()) {
                    item(key = "no_matches") {
                        Text(
                            text = "No people found for \"$searchText\".",
                            style = MaterialTheme.typography.bodySmall,
                            color = ChatPalette.MutedBrown,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                }

                // Instant permanent invite link row (always ready — zero wait!)
                if (inviteLink.isNotBlank()) {
                    item(key = "personal_link_section") {
                        HorizontalDivider(
                            color = ChatPalette.SoftDivider,
                            modifier = Modifier.padding(top = 8.dp, bottom = 6.dp)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ChatPalette.CardSoft,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.Link,
                                        contentDescription = null,
                                        tint = ChatPalette.PrimaryBrown,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Your invite link",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = ChatPalette.PrimaryBrown
                                )
                                Text(
                                    text = inviteLink.removePrefix("https://"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ChatPalette.MutedBrown,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("compose_invite_link_text")
                                )
                            }
                            IconButton(
                                onClick = { onCopyInviteLink(inviteLink) },
                                modifier = Modifier.testTag("compose_copy_link_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ContentCopy,
                                    contentDescription = "Copy invite link",
                                    tint = ChatPalette.PrimaryBrown,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = { onShareInviteLink(inviteLink) },
                                modifier = Modifier.testTag("compose_share_link_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Share,
                                    contentDescription = "Share invite link",
                                    tint = ChatPalette.PrimaryBrown,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        Text(
                            text = "Paste a friend's link to chat",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = ChatPalette.PrimaryBrown,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = pasteInput,
                                onValueChange = { pasteInput = it },
                                placeholder = {
                                    Text("Paste invite link", color = ChatPalette.MutedBrown, fontSize = 14.sp)
                                },
                                trailingIcon = {
                                    IconButton(
                                        onClick = {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            val clip = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty().trim()
                                            if (clip.isNotEmpty()) {
                                                pasteInput = clip
                                            }
                                        },
                                        modifier = Modifier.testTag("compose_clipboard_paste_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.ContentPaste,
                                            contentDescription = "Paste from clipboard",
                                            tint = ChatPalette.SecondaryBrown,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(50),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = ChatPalette.PrimaryBrown,
                                    unfocusedBorderColor = ChatPalette.SubtleBorder,
                                    focusedContainerColor = ChatPalette.CardCream,
                                    unfocusedContainerColor = ChatPalette.CardCream,
                                    focusedTextColor = ChatPalette.PrimaryBrown,
                                    unfocusedTextColor = ChatPalette.PrimaryBrown
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("compose_paste_invite_input")
                            )
                            Button(
                                enabled = !isJoiningByLink && pasteInput.isNotBlank(),
                                onClick = { onJoinByLink(pasteInput.trim()) },
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ChatPalette.PrimaryBrown,
                                    contentColor = ChatPalette.Background
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("compose_join_invite_button")
                            ) {
                                Text(if (isJoiningByLink) "…" else "Chat")
                            }
                        }
                    }
                }

                // Contacts access prompt (clean single row)
                if (!hasContactsPermission) {
                    item(key = "contacts_permission_row") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "From your contacts",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = ChatPalette.PrimaryBrown
                                )
                                Text(
                                    text = "See friends already here",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ChatPalette.MutedBrown
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = ChatPalette.CardSoft,
                                modifier = Modifier
                                    .height(42.dp)
                                    .clip(RoundedCornerShape(50))
                                    .clickable {
                                        contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                                    }
                                    .testTag("compose_allow_contacts_button")
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 18.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Allow",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = ChatPalette.PrimaryBrown
                                    )
                                }
                            }
                        }
                    }
                }

                if (hasContactsPermission && isLoadingContacts) {
                    item(key = "contacts_loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                color = ChatPalette.PrimaryBrown,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                } else if (hasContactsPermission && unmatchedContacts.isNotEmpty()) {
                    item(key = "invite_contacts_header") {
                        Text(
                            text = "Invite contacts",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = ChatPalette.SecondaryBrown,
                            modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                        )
                    }
                    items(unmatchedContacts, key = { "contact_${it.id}" }) { contact ->
                        PersonRow(
                            name = contact.displayName,
                            subtitle = "WhatsApp · ${contact.phoneNumber}",
                            photoUrl = contact.photoUri,
                            actionLabel = "Invite",
                            isSelected = false,
                            onRowClick = { onInviteContact(contact) },
                            onActionClick = { onInviteContact(contact) },
                            testTag = "compose_contact_${contact.id}"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PersonRow(
    name: String,
    subtitle: String,
    photoUrl: String,
    actionLabel: String,
    isSelected: Boolean,
    onRowClick: () -> Unit,
    onActionClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onRowClick)
            .padding(vertical = 6.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ChatAvatar(
            name = name,
            photoUrl = photoUrl,
            sizeDp = 46
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = ChatPalette.PrimaryBrown,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = ChatPalette.MutedBrown,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Surface(
            shape = RoundedCornerShape(50),
            color = if (isSelected) ChatPalette.PrimaryBrown else ChatPalette.CardSoft,
            border = if (isSelected) null else BorderStroke(0.dp, ChatPalette.CardSoft),
            modifier = Modifier
                .height(42.dp)
                .clip(RoundedCornerShape(50))
                .clickable(onClick = onActionClick)
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = if (isSelected) ChatPalette.Background else ChatPalette.PrimaryBrown
                )
            }
        }
    }
}

private fun toHandle(displayName: String): String {
    val clean = displayName.lowercase(Locale.US).filter { it.isLetterOrDigit() }.take(18)
    return if (clean.isNotEmpty()) "@$clean" else "@friend"
}
