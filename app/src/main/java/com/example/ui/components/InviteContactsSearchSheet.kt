package com.example.ui.components

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
 * Minimal popup opened from the "Search" button inside Share invite link.
 * Shows strictly the Search bar and the contacts list (WhatsApp invite for phone contacts
 * and direct Chat for friends already on Ticket Memories).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InviteContactsSearchSheet(
    directoryUsers: List<DirectoryUser>,
    onSelectPerson: (DirectoryUser) -> Unit,
    onInviteContact: (DeviceContactSuggestion) -> Unit,
    onLoadContactMatches: suspend (Set<String>) -> List<DirectoryUser> = { emptyList() },
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var searchText by remember { mutableStateOf("") }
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
            val loaded = DeviceContactsHelper.loadSuggestedContacts(context, limit = 150)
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
    val unmatchedContacts = remember(filteredContacts, matchedContactsOnApp) {
        val matchedIds = matchedContactsOnApp.map { it.first.id }.toSet()
        filteredContacts.filter { it.id !in matchedIds }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ChatPalette.Background,
        contentColor = ChatPalette.PrimaryBrown,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 10.dp)
                    .width(40.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(ChatPalette.SubtleBorder)
            )
        },
        modifier = Modifier.testTag("invite_contacts_search_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 18.dp)
        ) {
            // Search bar only
            OutlinedTextField(
                value = searchText,
                onValueChange = { searchText = it },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        tint = ChatPalette.SecondaryBrown,
                        modifier = Modifier.size(20.dp)
                    )
                },
                placeholder = {
                    Text(
                        text = "Search contacts",
                        color = ChatPalette.MutedBrown,
                        fontSize = 15.sp
                    )
                },
                trailingIcon = {
                    if (searchText.isNotEmpty()) {
                        IconButton(onClick = { searchText = "" }) {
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
                    focusedContainerColor = ChatPalette.CardCream,
                    unfocusedContainerColor = ChatPalette.CardCream,
                    focusedTextColor = ChatPalette.PrimaryBrown,
                    unfocusedTextColor = ChatPalette.PrimaryBrown,
                    cursorColor = ChatPalette.PrimaryBrown
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("invite_contacts_search_input")
            )

            Spacer(Modifier.height(12.dp))

            // Contacts list only
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 240.dp, max = 500.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!hasContactsPermission) {
                    item(key = "contacts_allow_prompt") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ChatPalette.CardCream,
                            border = BorderStroke(1.dp, ChatPalette.SubtleBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Phone contacts",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = ChatPalette.PrimaryBrown
                                    )
                                    Text(
                                        text = "Allow access to invite friends on WhatsApp",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ChatPalette.MutedBrown
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = ChatPalette.PrimaryBrown,
                                    modifier = Modifier
                                        .height(42.dp)
                                        .clip(RoundedCornerShape(50))
                                        .clickable {
                                            contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                                        }
                                        .testTag("invite_contacts_allow_button")
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 18.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "Allow",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                            color = ChatPalette.Background
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else if (isLoadingContacts) {
                    item(key = "contacts_loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                color = ChatPalette.PrimaryBrown,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                } else if (matchedContactsOnApp.isEmpty() && unmatchedContacts.isEmpty()) {
                    item(key = "contacts_empty") {
                        Text(
                            text = if (normalizedQuery.isNotEmpty()) {
                                "No contacts matching \"$searchText\"."
                            } else {
                                "No contacts found on this device."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = ChatPalette.MutedBrown,
                            modifier = Modifier.padding(vertical = 24.dp, horizontal = 4.dp)
                        )
                    }
                } else {
                    items(matchedContactsOnApp, key = { "match_${it.first.id}" }) { (contact, user) ->
                        ContactSearchRow(
                            name = contact.displayName,
                            subtitle = "On Ticket Memories",
                            photoUrl = user.photoUrl.ifBlank { contact.photoUri },
                            actionLabel = "Chat",
                            primaryAction = true,
                            onClick = { onSelectPerson(user) },
                            testTag = "invite_contact_match_${user.userId}"
                        )
                    }
                    items(unmatchedContacts, key = { "wa_${it.id}" }) { contact ->
                        ContactSearchRow(
                            name = contact.displayName,
                            subtitle = "WhatsApp · ${contact.phoneNumber}",
                            photoUrl = contact.photoUri,
                            actionLabel = "Invite",
                            primaryAction = false,
                            onClick = { onInviteContact(contact) },
                            testTag = "invite_contact_wa_${contact.id}"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ContactSearchRow(
    name: String,
    subtitle: String,
    photoUrl: String,
    actionLabel: String,
    primaryAction: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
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
            color = if (primaryAction) ChatPalette.PrimaryBrown else ChatPalette.CardSoft,
            modifier = Modifier
                .height(40.dp)
                .clip(RoundedCornerShape(50))
                .clickable(onClick = onClick)
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = if (primaryAction) ChatPalette.Background else ChatPalette.PrimaryBrown
                )
            }
        }
    }
}
