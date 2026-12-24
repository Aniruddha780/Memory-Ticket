package com.example.ui.components

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.outlined.BorderColor
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Search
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
import androidx.compose.material3.OutlinedButton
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
import com.example.ui.theme.CourierPrimeFamily

/**
 * Full New Message compose sheet opened from the pencil-on-a-line icon in the top right of Messages.
 * Supports:
 *  - Searching users in the app directory & starting a new 1:1 encrypted message
 *  - Sending/copying your clickable HTTPS invite link (plus pasting a friend's link/code)
 *  - Suggesting real friends from phone contacts (on-device matching, on-demand READ_CONTACTS permission)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewMessageComposeSheet(
    directoryUsers: List<DirectoryUser>,
    isLoadingUsers: Boolean,
    inviteLink: String?,
    isCreatingInviteLink: Boolean,
    isJoiningByLink: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onSelectPerson: (DirectoryUser) -> Unit,
    onRetryCreateInvite: () -> Unit,
    onCopyInviteLink: (String) -> Unit,
    onShareInviteLink: (String) -> Unit,
    onInviteContact: (DeviceContactSuggestion) -> Unit,
    onJoinByLink: (String) -> Unit,
    onDismiss: () -> Unit,
    onLoadContactMatches: suspend (Set<String>) -> List<DirectoryUser> = { emptyList() },
    hasOwnPhoneHash: Boolean = true,
    onOpenPhoneSetup: () -> Unit = {}
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var searchText by remember { mutableStateOf("") }
    var pasteInput by remember { mutableStateOf("") }
    var hasContactsPermission by remember {
        mutableStateOf(DeviceContactsHelper.hasReadContactsPermission(context))
    }
    var contactsDeniedOnce by remember { mutableStateOf(false) }
    var deviceContacts by remember { mutableStateOf<List<DeviceContactSuggestion>>(emptyList()) }
    var phoneHashMatchedUsers by remember { mutableStateOf<List<DirectoryUser>>(emptyList()) }
    var isLoadingContacts by remember { mutableStateOf(false) }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasContactsPermission = granted
        contactsDeniedOnce = !granted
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

    val normalizedQuery = searchText.trim().lowercase()
    val filteredContacts = remember(deviceContacts, normalizedQuery) {
        if (normalizedQuery.isEmpty()) deviceContacts
        else deviceContacts.filter {
            it.displayName.lowercase().contains(normalizedQuery) ||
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
            .associateBy { it.displayName.trim().lowercase() }
    }
    val matchedContactsOnApp = remember(filteredContacts, directoryByPhoneHash, directoryByLowerName) {
        filteredContacts.mapNotNull { contact ->
            val match = (if (contact.phoneHash.isNotBlank()) directoryByPhoneHash[contact.phoneHash] else null)
                ?: directoryByLowerName[contact.displayName.trim().lowercase()]
            match?.let { contact to it }
        }
    }
    val unmatchedContacts = remember(filteredContacts, matchedContactsOnApp) {
        val matchedIds = matchedContactsOnApp.map { it.first.id }.toSet()
        filteredContacts.filter { it.id !in matchedIds }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ChatPalette.Background,
        contentColor = ChatPalette.PrimaryBrown,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        modifier = Modifier.testTag("new_message_compose_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.BorderColor,
                    contentDescription = null,
                    tint = ChatPalette.PrimaryBrown,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "New Message",
                    style = MaterialTheme.typography.headlineSmall,
                    color = ChatPalette.PrimaryBrown,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("compose_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close",
                        tint = ChatPalette.SecondaryBrown
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            // Search bar
            OutlinedTextField(
                value = searchText,
                onValueChange = {
                    searchText = it
                    onSearchQueryChange(it)
                },
                placeholder = {
                    Text(
                        text = "Search users or contacts…",
                        color = ChatPalette.MutedBrown,
                        fontSize = 14.sp
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        tint = ChatPalette.SecondaryBrown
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
                    .padding(horizontal = 20.dp)
                    .testTag("compose_search_input")
            )

            Spacer(Modifier.height(12.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 500.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 1) Invitation Link Card
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = ChatPalette.CardCream,
                        border = BorderStroke(1.dp, ChatPalette.SubtleBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Outlined.Link,
                                    contentDescription = null,
                                    tint = ChatPalette.PrimaryBrown,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "INVITATION LINK",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.8.sp
                                    ),
                                    color = ChatPalette.MutedBrown
                                )
                            }

                            when {
                                isCreatingInviteLink -> Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CircularProgressIndicator(
                                        color = ChatPalette.PrimaryBrown,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Creating invite link…",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ChatPalette.SecondaryBrown
                                    )
                                }
                                !inviteLink.isNullOrBlank() -> {
                                    Text(
                                        text = inviteLink,
                                        fontFamily = CourierPrimeFamily,
                                        fontSize = 11.sp,
                                        color = ChatPalette.PrimaryBrown,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.testTag("compose_invite_link_text")
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = { onCopyInviteLink(inviteLink) },
                                            shape = RoundedCornerShape(50),
                                            border = BorderStroke(1.dp, ChatPalette.SubtleBorder),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("compose_copy_link_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.ContentCopy,
                                                contentDescription = null,
                                                tint = ChatPalette.PrimaryBrown,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text("Copy Link", color = ChatPalette.PrimaryBrown, maxLines = 1)
                                        }
                                        Button(
                                            onClick = { onShareInviteLink(inviteLink) },
                                            shape = RoundedCornerShape(50),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = ChatPalette.PrimaryBrown,
                                                contentColor = ChatPalette.Background
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("compose_share_link_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Share,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text("Send Link", maxLines = 1)
                                        }
                                    }
                                }
                                else -> TextButton(onClick = onRetryCreateInvite) {
                                    Text("Generate invite link", color = ChatPalette.PrimaryBrown)
                                }
                            }

                            HorizontalDivider(color = ChatPalette.SoftDivider)

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                VintageOutlinedTextField(
                                    value = pasteInput,
                                    onValueChange = { pasteInput = it },
                                    label = "Paste invite link or code",
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("compose_paste_invite_input")
                                )
                                Button(
                                    enabled = !isJoiningByLink && pasteInput.isNotBlank(),
                                    onClick = { onJoinByLink(pasteInput.trim()) },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ChatPalette.PrimaryBrown,
                                        contentColor = ChatPalette.Background
                                    ),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("compose_join_invite_button")
                                ) {
                                    Text(if (isJoiningByLink) "…" else "Join")
                                }
                            }
                        }
                    }
                }

                // 2) Directory Users / Start New Message
                item {
                    Text(
                        text = if (normalizedQuery.isEmpty()) "PEOPLE ON TICKET MEMORIES" else "MATCHING USERS",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        ),
                        color = ChatPalette.MutedBrown,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                if (isLoadingUsers) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                color = ChatPalette.PrimaryBrown,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                } else if (directoryUsers.isEmpty()) {
                    item {
                        Text(
                            text = if (normalizedQuery.isEmpty()) {
                                "No other users found yet. Share your invitation link above."
                            } else {
                                "No users match \"$searchText\"."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = ChatPalette.SecondaryBrown
                        )
                    }
                } else {
                    items(directoryUsers, key = { "dir_${it.userId}" }) { user ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = ChatPalette.CardSoft,
                            border = BorderStroke(1.dp, ChatPalette.SoftDivider),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onSelectPerson(user) }
                                .testTag("compose_user_${user.userId}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ChatAvatar(
                                    name = user.displayName,
                                    photoUrl = user.photoUrl,
                                    sizeDp = 42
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
                                        text = if (user.hasKeyBundle) "Start encrypted chat" else "Tap to start chatting",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (user.hasKeyBundle) ChatPalette.VerifiedSage else ChatPalette.MutedBrown
                                    )
                                }
                                Button(
                                    onClick = { onSelectPerson(user) },
                                    shape = RoundedCornerShape(50),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ChatPalette.PrimaryBrown,
                                        contentColor = ChatPalette.Background
                                    ),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("Message", fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }

                // 3) Suggested from Contacts (Real ContactsContract, on-device matching)
                item {
                    HorizontalDivider(
                        color = ChatPalette.SoftDivider,
                        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Contacts,
                            contentDescription = null,
                            tint = ChatPalette.PrimaryBrown,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "SUGGESTED FROM CONTACTS",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            ),
                            color = ChatPalette.MutedBrown
                        )
                    }
                }

                if (!hasOwnPhoneHash) {
                    item {
                        OutlinedButton(
                            onClick = onOpenPhoneSetup,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, ChatPalette.SubtleBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("compose_add_phone_button")
                        ) {
                            Text(
                                text = "Add your phone number so friends can find you",
                                color = ChatPalette.PrimaryBrown,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (!hasContactsPermission) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = ChatPalette.CardCream,
                            border = BorderStroke(1.dp, ChatPalette.SubtleBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = if (contactsDeniedOnce) {
                                        "Contacts access was denied. Allow Contacts to see friends who already use Ticket Memories — contacts are hashed privately on your phone."
                                    } else {
                                        "Allow access to your contacts to find friends who already have Ticket Memories and message them directly."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ChatPalette.SecondaryBrown
                                )
                                Button(
                                    onClick = {
                                        contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                                    },
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ChatPalette.PrimaryBrown,
                                        contentColor = ChatPalette.Background
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("compose_allow_contacts_button")
                                ) {
                                    Text(if (contactsDeniedOnce) "Try Again" else "Allow Contacts")
                                }
                            }
                        }
                    }
                } else if (isLoadingContacts) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                color = ChatPalette.PrimaryBrown,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                } else if (filteredContacts.isEmpty()) {
                    item {
                        Text(
                            text = if (normalizedQuery.isEmpty()) {
                                "No contacts with phone numbers found on this device."
                            } else {
                                "No contacts match \"$searchText\"."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = ChatPalette.SecondaryBrown
                        )
                    }
                } else {
                    if (matchedContactsOnApp.isNotEmpty()) {
                        item {
                            Text(
                                text = "ON TICKET MEMORIES (${matchedContactsOnApp.size})",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp
                                ),
                                color = ChatPalette.VerifiedSage,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                        items(matchedContactsOnApp, key = { "match_${it.first.id}" }) { (contact, matchedUser) ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = ChatPalette.CardSoft,
                                border = BorderStroke(1.dp, ChatPalette.SubtleBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onSelectPerson(matchedUser) }
                                    .testTag("compose_matched_contact_${matchedUser.userId}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ChatAvatar(
                                        name = matchedUser.displayName,
                                        photoUrl = matchedUser.photoUrl.ifBlank { contact.photoUri },
                                        sizeDp = 42
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = contact.displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = ChatPalette.PrimaryBrown,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${matchedUser.displayName} · In your contacts",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ChatPalette.VerifiedSage,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Button(
                                        onClick = { onSelectPerson(matchedUser) },
                                        shape = RoundedCornerShape(50),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = ChatPalette.PrimaryBrown,
                                            contentColor = ChatPalette.Background
                                        ),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text("Message", fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }

                    if (unmatchedContacts.isNotEmpty()) {
                        item {
                            Text(
                                text = "INVITE FROM CONTACTS",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp
                                ),
                                color = ChatPalette.MutedBrown,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                        items(unmatchedContacts, key = { "contact_${it.id}" }) { contact ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = ChatPalette.CardCream,
                                border = BorderStroke(1.dp, ChatPalette.SoftDivider),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("compose_contact_${contact.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ChatAvatar(
                                        name = contact.displayName,
                                        photoUrl = contact.photoUri,
                                        sizeDp = 42
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = contact.displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = ChatPalette.PrimaryBrown,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = contact.phoneNumber,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ChatPalette.MutedBrown,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { onInviteContact(contact) },
                                        shape = RoundedCornerShape(50),
                                        border = BorderStroke(1.dp, ChatPalette.SubtleBorder),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text("Invite", color = ChatPalette.PrimaryBrown, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
