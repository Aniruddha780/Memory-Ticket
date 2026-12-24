package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Report
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.chat.DirectoryUser
import com.example.data.chat.SafetyNumberInfo
import com.example.data.chat.SharedTicketSnapshot
import com.example.model.TicketDraft
import com.example.ui.theme.CourierPrimeFamily

@Composable
fun VintageOutlinedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    maxLines: Int = if (singleLine) 1 else 4,
    password: Boolean = false
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, color = ChatPalette.SecondaryBrown) },
        singleLine = singleLine,
        maxLines = maxLines,
        visualTransformation = if (password) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = ChatPalette.PrimaryBrown,
            unfocusedBorderColor = ChatPalette.SubtleBorder,
            focusedContainerColor = ChatPalette.Background,
            unfocusedContainerColor = ChatPalette.Background,
            focusedTextColor = ChatPalette.PrimaryBrown,
            unfocusedTextColor = ChatPalette.PrimaryBrown,
            cursorColor = ChatPalette.PrimaryBrown
        ),
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
fun SafetyNumberDialog(
    info: SafetyNumberInfo?,
    isLoading: Boolean,
    onToggleVerified: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ChatPalette.Background,
        icon = {
            Icon(
                imageVector = if (info?.identityChanged == true) Icons.Outlined.WarningAmber else Icons.Outlined.Shield,
                contentDescription = null,
                tint = if (info?.identityChanged == true) ChatPalette.WarningTerracotta else ChatPalette.VerifiedSage,
                modifier = Modifier.size(30.dp)
            )
        },
        title = {
            Text(
                text = "Verify Safety Number",
                style = MaterialTheme.typography.headlineSmall,
                color = ChatPalette.PrimaryBrown,
                textAlign = TextAlign.Center
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (isLoading) {
                    Spacer(Modifier.height(12.dp))
                    CircularProgressIndicator(color = ChatPalette.PrimaryBrown, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.height(12.dp))
                } else if (info == null) {
                    Text(
                        text = "Safety number will appear once your contact publishes their encrypted key bundle.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ChatPalette.SecondaryBrown,
                        textAlign = TextAlign.Center
                    )
                } else {
                    if (info.identityChanged) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ChatPalette.WarningBg,
                            border = BorderStroke(1.dp, ChatPalette.WarningTerracotta.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                        ) {
                            Text(
                                text = "Security key changed for ${info.peerName}. This happens after a reinstall or device switch. Compare numbers before trusting.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ChatPalette.WarningTerracotta,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Text(
                        text = "Compare these 60 digits with ${info.peerName} in person or on a separate call. Messages use Signal Protocol (PQXDH + Double Ratchet).",
                        style = MaterialTheme.typography.bodySmall,
                        color = ChatPalette.SecondaryBrown,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ChatPalette.CardCream,
                        border = BorderStroke(1.dp, ChatPalette.SubtleBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = info.formatted60Digits,
                            fontFamily = CourierPrimeFamily,
                            fontSize = 14.sp,
                            lineHeight = 22.sp,
                            color = ChatPalette.PrimaryBrown,
                            textAlign = TextAlign.Center,
                            letterSpacing = 1.sp,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    TextButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Safety Number", info.formatted60Digits))
                            copied = true
                        },
                        modifier = Modifier.testTag("copy_safety_number_button")
                    ) {
                        Icon(
                            imageVector = if (copied) Icons.Outlined.CheckCircle else Icons.Outlined.ContentCopy,
                            contentDescription = "Copy safety number",
                            tint = ChatPalette.PrimaryBrown,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (copied) "Copied" else "Copy safety number", color = ChatPalette.PrimaryBrown)
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Mark as verified",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = ChatPalette.PrimaryBrown
                        )
                        Switch(
                            checked = info.isVerified,
                            onCheckedChange = onToggleVerified,
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = ChatPalette.VerifiedSage,
                                checkedThumbColor = ChatPalette.Background
                            ),
                            modifier = Modifier.testTag("verify_safety_number_switch")
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ChatPalette.PrimaryBrown,
                    contentColor = ChatPalette.Background
                ),
                modifier = Modifier.testTag("close_safety_number_button")
            ) {
                Text("Done")
            }
        }
    )
}

@Composable
fun DisappearingTimerDialog(
    currentSeconds: Long,
    onSelect: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val options = listOf(
        0L to "Off (keep locally forever)",
        3600L to "1 hour",
        86_400L to "24 hours",
        604_800L to "7 days",
        2_592_000L to "30 days"
    )
    var selected by remember { mutableLongStateOf(currentSeconds) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ChatPalette.Background,
        icon = { Icon(Icons.Outlined.Timer, contentDescription = null, tint = ChatPalette.PrimaryBrown) },
        title = {
            Text(
                text = "Disappearing messages",
                style = MaterialTheme.typography.headlineSmall,
                color = ChatPalette.PrimaryBrown
            )
        },
        text = {
            Column {
                Text(
                    text = "New encrypted messages automatically delete from your device after this time.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ChatPalette.SecondaryBrown
                )
                Spacer(Modifier.height(10.dp))
                options.forEach { (sec, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { selected = sec }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selected == sec,
                            onClick = { selected = sec },
                            colors = RadioButtonDefaults.colors(selectedColor = ChatPalette.PrimaryBrown)
                        )
                        Text(label, style = MaterialTheme.typography.bodyMedium, color = ChatPalette.PrimaryBrown)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSelect(selected) },
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(containerColor = ChatPalette.PrimaryBrown, contentColor = ChatPalette.Background),
                modifier = Modifier.testTag("apply_disappearing_timer_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = ChatPalette.SecondaryBrown) }
        }
    )
}

@Composable
fun ReportUserDialog(
    peerName: String,
    onSubmit: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var reason by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ChatPalette.Background,
        icon = { Icon(Icons.Outlined.Report, contentDescription = null, tint = ChatPalette.WarningTerracotta) },
        title = { Text("Report $peerName", color = ChatPalette.PrimaryBrown) },
        text = {
            Column {
                Text(
                    text = "No decrypted message content is attached automatically. Describe what happened:",
                    style = MaterialTheme.typography.bodySmall,
                    color = ChatPalette.SecondaryBrown
                )
                Spacer(Modifier.height(10.dp))
                VintageOutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = "Reason for report",
                    singleLine = false,
                    maxLines = 4,
                    modifier = Modifier.testTag("report_reason_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(reason.ifBlank { "Reported from encrypted chat" }) },
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(containerColor = ChatPalette.WarningTerracotta, contentColor = ChatPalette.Background),
                modifier = Modifier.testTag("submit_report_button")
            ) {
                Text("Submit Report")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = ChatPalette.SecondaryBrown) }
        }
    )
}

@Composable
fun NewGroupChatDialog(
    directoryUsers: List<DirectoryUser>,
    isCreating: Boolean,
    onCreate: (title: String, members: List<Pair<String, String>>) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    val selectedUids = remember { mutableStateListOf<String>() }

    AlertDialog(
        onDismissRequest = { if (!isCreating) onDismiss() },
        containerColor = ChatPalette.Background,
        title = {
            Text("New Encrypted Group", style = MaterialTheme.typography.headlineSmall, color = ChatPalette.PrimaryBrown)
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                VintageOutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = "Group name",
                    modifier = Modifier.testTag("group_name_input")
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Uses Signal Sender Keys so every member encrypts locally.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ChatPalette.SecondaryBrown
                )
                Spacer(Modifier.height(10.dp))
                if (directoryUsers.isEmpty()) {
                    Text(
                        text = "No friends found yet. Search or share your invite link first.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ChatPalette.MutedBrown
                    )
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 220.dp)) {
                        items(directoryUsers, key = { it.userId }) { user ->
                            val checked = user.userId in selectedUids
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        if (checked) selectedUids.remove(user.userId)
                                        else selectedUids.add(user.userId)
                                    }
                                    .padding(vertical = 4.dp, horizontal = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = {
                                        if (checked) selectedUids.remove(user.userId)
                                        else selectedUids.add(user.userId)
                                    },
                                    colors = CheckboxDefaults.colors(checkedColor = ChatPalette.PrimaryBrown)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(user.displayName, color = ChatPalette.PrimaryBrown, fontWeight = FontWeight.Medium)
                                    if (!user.hasKeyBundle) {
                                        Text(
                                            text = "Key not published yet",
                                            fontSize = 11.sp,
                                            color = ChatPalette.WarningTerracotta
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isCreating && selectedUids.isNotEmpty(),
                onClick = {
                    val chosen = directoryUsers
                        .filter { it.userId in selectedUids }
                        .map { it.userId to it.displayName }
                    onCreate(title.trim().ifBlank { "Memory Circle" }, chosen)
                },
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(containerColor = ChatPalette.PrimaryBrown, contentColor = ChatPalette.Background),
                modifier = Modifier.testTag("create_group_confirm_button")
            ) {
                Text(if (isCreating) "Creating…" else "Create Group")
            }
        },
        dismissButton = {
            TextButton(enabled = !isCreating, onClick = onDismiss) {
                Text("Cancel", color = ChatPalette.SecondaryBrown)
            }
        }
    )
}

@Composable
fun KeySecurityAndBackupDialog(
    onExportBackup: (String, (Result<String>) -> Unit) -> Unit,
    onImportBackup: (String, String, (Result<Unit>) -> Unit) -> Unit,
    onRotateKeys: ((Result<Unit>) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var tab by remember { mutableIntStateOf(0) }
    var passphrase by remember { mutableStateOf("") }
    var exportedJson by remember { mutableStateOf("") }
    var importJson by remember { mutableStateOf("") }
    var statusText by remember { mutableStateOf<String?>(null) }
    var isBusy by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        containerColor = ChatPalette.Background,
        icon = { Icon(Icons.Outlined.Security, contentDescription = null, tint = ChatPalette.PrimaryBrown) },
        title = {
            Text("Encryption Keys & Backup", style = MaterialTheme.typography.headlineSmall, color = ChatPalette.PrimaryBrown)
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Private keys stay on this device only. Backups are encrypted locally with your passphrase (PBKDF2 + AES-256-GCM) and never sent to Firebase.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ChatPalette.SecondaryBrown
                )
                Spacer(Modifier.height(10.dp))
                TabRow(
                    selectedTabIndex = tab,
                    containerColor = ChatPalette.CardCream,
                    contentColor = ChatPalette.PrimaryBrown
                ) {
                    Tab(selected = tab == 0, onClick = { tab = 0; statusText = null }, text = { Text("Export") })
                    Tab(selected = tab == 1, onClick = { tab = 1; statusText = null }, text = { Text("Restore") })
                }
                Spacer(Modifier.height(10.dp))
                VintageOutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    label = "Passphrase (8+ chars)",
                    password = true,
                    modifier = Modifier.testTag("backup_passphrase_input")
                )
                Spacer(Modifier.height(8.dp))
                if (tab == 0) {
                    Button(
                        enabled = !isBusy && passphrase.length >= 8,
                        onClick = {
                            isBusy = true
                            onExportBackup(passphrase) { res ->
                                isBusy = false
                                res.onSuccess {
                                    exportedJson = it
                                    statusText = "Encrypted backup created. Copy and store it safely offline."
                                }.onFailure { statusText = it.message ?: "Export failed." }
                            }
                        },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = ChatPalette.PrimaryBrown, contentColor = ChatPalette.Background),
                        modifier = Modifier.fillMaxWidth().testTag("export_backup_button")
                    ) {
                        Text("Generate Encrypted Backup")
                    }
                    if (exportedJson.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("TicketMemories E2EE Backup", exportedJson))
                                statusText = "Encrypted backup copied to clipboard."
                            },
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, ChatPalette.SubtleBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp), tint = ChatPalette.PrimaryBrown)
                            Spacer(Modifier.width(6.dp))
                            Text("Copy Encrypted Backup", color = ChatPalette.PrimaryBrown)
                        }
                    }
                } else {
                    VintageOutlinedTextField(
                        value = importJson,
                        onValueChange = { importJson = it },
                        label = "Paste encrypted backup JSON",
                        singleLine = false,
                        maxLines = 3,
                        modifier = Modifier.testTag("import_backup_input")
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        enabled = !isBusy && passphrase.length >= 8 && importJson.isNotBlank(),
                        onClick = {
                            isBusy = true
                            onImportBackup(importJson.trim(), passphrase) { res ->
                                isBusy = false
                                statusText = if (res.isSuccess) "Keys restored and public bundle republished."
                                else res.exceptionOrNull()?.message ?: "Wrong passphrase or invalid backup."
                            }
                        },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = ChatPalette.PrimaryBrown, contentColor = ChatPalette.Background),
                        modifier = Modifier.fillMaxWidth().testTag("restore_backup_button")
                    ) {
                        Text("Restore Keys")
                    }
                }
                Spacer(Modifier.height(8.dp))
                HorizontalDivider(color = ChatPalette.SoftDivider)
                Spacer(Modifier.height(6.dp))
                TextButton(
                    enabled = !isBusy,
                    onClick = {
                        isBusy = true
                        onRotateKeys { res ->
                            isBusy = false
                            statusText = if (res.isSuccess) "Signed & Kyber-1024 prekeys rotated."
                            else res.exceptionOrNull()?.message ?: "Key rotation failed."
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("rotate_prekeys_button")
                ) {
                    Icon(Icons.Outlined.Lock, contentDescription = null, tint = ChatPalette.PrimaryBrown, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Rotate PreKeys Now", color = ChatPalette.PrimaryBrown)
                }
                statusText?.let {
                    Spacer(Modifier.height(4.dp))
                    Text(it, style = MaterialTheme.typography.bodySmall, color = ChatPalette.SecondaryBrown)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = ChatPalette.PrimaryBrown) }
        }
    )
}

@Composable
fun BlockedUsersDialog(
    blockedUids: Set<String>,
    onUnblock: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ChatPalette.Background,
        title = { Text("Blocked Users", color = ChatPalette.PrimaryBrown) },
        text = {
            if (blockedUids.isEmpty()) {
                Text("No blocked users.", color = ChatPalette.SecondaryBrown)
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 220.dp)) {
                    items(blockedUids.toList()) { uid ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = uid.take(18),
                                color = ChatPalette.PrimaryBrown,
                                fontFamily = CourierPrimeFamily,
                                fontSize = 12.sp,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { onUnblock(uid) }) {
                                Text("Unblock", color = ChatPalette.PrimaryBrown)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done", color = ChatPalette.PrimaryBrown) }
        }
    )
}

@Composable
fun TicketPickerDialog(
    tickets: List<TicketDraft>,
    onSelect: (SharedTicketSnapshot) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ChatPalette.Background,
        icon = { Icon(Icons.Outlined.ConfirmationNumber, contentDescription = null, tint = ChatPalette.PrimaryBrown) },
        title = { Text("Share Memory Ticket", color = ChatPalette.PrimaryBrown) },
        text = {
            if (tickets.isEmpty()) {
                Text(
                    text = "Create a Memory Ticket first to share it encrypted inside chat.",
                    color = ChatPalette.SecondaryBrown,
                    style = MaterialTheme.typography.bodyMedium
                )
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 300.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(tickets, key = { it.id }) { t ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ChatPalette.CardCream,
                            border = BorderStroke(1.dp, ChatPalette.SubtleBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    onSelect(
                                        SharedTicketSnapshot(
                                            ticketId = t.id.toString(),
                                            title = t.title.ifBlank { t.templateType.displayName },
                                            subtitle = t.names.ifBlank { t.extraDetail },
                                            dateLabel = t.dateText,
                                            location = t.location,
                                            themeName = t.colorTheme.name,
                                            categoryName = t.templateType.shortName,
                                            unlockCode = t.serialNumber
                                        )
                                    )
                                }
                                .testTag("pick_ticket_${t.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(ChatPalette.PrimaryBrown.copy(alpha = 0.1f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Outlined.ConfirmationNumber,
                                        contentDescription = null,
                                        tint = ChatPalette.PrimaryBrown,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = t.title.ifBlank { "Untitled Ticket" },
                                        color = ChatPalette.PrimaryBrown,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = listOf(t.dateText, t.location).filter { it.isNotBlank() }.joinToString(" · "),
                                        color = ChatPalette.SecondaryBrown,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = ChatPalette.PrimaryBrown) }
        }
    )
}

/**
 * Pinterest-style "New message / People" sheet-dialog for starting direct 1:1 chats,
 * pasting an invite link/code, or sharing your own invite link.
 */
@Composable
fun PeopleChatDialog(
    directoryUsers: List<DirectoryUser>,
    isLoadingUsers: Boolean,
    isJoiningByLink: Boolean,
    onSelectPerson: (DirectoryUser) -> Unit,
    onJoinByLink: (String) -> Unit,
    onOpenInviteLink: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var searchText by remember { mutableStateOf("") }
    var inviteInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ChatPalette.Background,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.PersonAdd,
                    contentDescription = null,
                    tint = ChatPalette.PrimaryBrown,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = "New Message",
                    style = MaterialTheme.typography.headlineSmall,
                    color = ChatPalette.PrimaryBrown
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                VintageOutlinedTextField(
                    value = searchText,
                    onValueChange = {
                        searchText = it
                        onSearchQueryChange(it)
                    },
                    label = "Search people",
                    modifier = Modifier.testTag("people_chat_search_input")
                )

                Text(
                    text = "PEOPLE",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    ),
                    color = ChatPalette.MutedBrown
                )

                if (isLoadingUsers) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = ChatPalette.PrimaryBrown,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                } else if (directoryUsers.isEmpty()) {
                    Text(
                        text = "No people found yet. Invite a friend with your link below.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ChatPalette.MutedBrown
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 200.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(directoryUsers, key = { it.userId }) { user ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = ChatPalette.CardCream,
                                border = BorderStroke(1.dp, ChatPalette.SoftDivider),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onSelectPerson(user) }
                                    .testTag("people_chat_item_${user.userId}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ChatAvatar(
                                        name = user.displayName,
                                        photoUrl = user.photoUrl,
                                        sizeDp = 38
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = user.displayName,
                                            color = ChatPalette.PrimaryBrown,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (user.hasKeyBundle) "Tap to message" else "Waiting to sign in",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (user.hasKeyBundle) ChatPalette.VerifiedSage else ChatPalette.MutedBrown
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Outlined.Lock,
                                        contentDescription = null,
                                        tint = ChatPalette.MutedBrown,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = ChatPalette.SoftDivider)

                Text(
                    text = "JOIN WITH INVITE LINK",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    ),
                    color = ChatPalette.MutedBrown
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VintageOutlinedTextField(
                        value = inviteInput,
                        onValueChange = { inviteInput = it },
                        label = "Paste link or code",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("people_chat_invite_input")
                    )
                    Button(
                        enabled = !isJoiningByLink && inviteInput.isNotBlank(),
                        onClick = { onJoinByLink(inviteInput.trim()) },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ChatPalette.PrimaryBrown,
                            contentColor = ChatPalette.Background
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("people_chat_join_button")
                    ) {
                        Text(if (isJoiningByLink) "…" else "Join")
                    }
                }

                OutlinedButton(
                    onClick = onOpenInviteLink,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, ChatPalette.SubtleBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("people_chat_share_invite_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Link,
                        contentDescription = null,
                        tint = ChatPalette.PrimaryBrown,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Share My Invite Link", color = ChatPalette.PrimaryBrown)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = ChatPalette.SecondaryBrown)
            }
        }
    )
}

/**
 * Dialog displaying a real, clickable HTTPS chat invite link with Copy, Share,
 * and a paste field so friends can also join directly inside the app.
 */
@Composable
fun InviteLinkDialog(
    inviteLink: String?,
    isCreatingLink: Boolean,
    isJoining: Boolean,
    onRetryCreate: () -> Unit,
    onCopyLink: (String) -> Unit,
    onShareLink: (String) -> Unit,
    onJoinByLink: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var pasteInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ChatPalette.Background,
        icon = {
            Icon(
                imageVector = Icons.Outlined.Link,
                contentDescription = null,
                tint = ChatPalette.PrimaryBrown,
                modifier = Modifier.size(28.dp)
            )
        },
        title = {
            Text(
                text = "Invite People",
                style = MaterialTheme.typography.headlineSmall,
                color = ChatPalette.PrimaryBrown,
                textAlign = TextAlign.Center
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Share this link on WhatsApp, Instagram, or SMS. When your friend taps or pastes it in Ticket Memories, they can join your private chat.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ChatPalette.SecondaryBrown
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ChatPalette.CardCream,
                    border = BorderStroke(1.dp, ChatPalette.SubtleBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            isCreatingLink -> Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = ChatPalette.PrimaryBrown,
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                                Text(
                                    text = "Creating invite link…",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ChatPalette.SecondaryBrown
                                )
                            }
                            !inviteLink.isNullOrBlank() -> Text(
                                text = inviteLink,
                                fontFamily = CourierPrimeFamily,
                                fontSize = 11.sp,
                                color = ChatPalette.PrimaryBrown,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("invite_link_text")
                            )
                            else -> TextButton(onClick = onRetryCreate) {
                                Text("Tap to generate invite link", color = ChatPalette.PrimaryBrown)
                            }
                        }
                    }
                }

                if (!inviteLink.isNullOrBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onCopyLink(inviteLink) },
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, ChatPalette.SubtleBorder),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("invite_copy_link_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ContentCopy,
                                contentDescription = null,
                                tint = ChatPalette.PrimaryBrown,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Copy", color = ChatPalette.PrimaryBrown, maxLines = 1)
                        }
                        Button(
                            onClick = { onShareLink(inviteLink) },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ChatPalette.PrimaryBrown,
                                contentColor = ChatPalette.Background
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("invite_share_link_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Share,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Share", maxLines = 1)
                        }
                    }
                }

                HorizontalDivider(color = ChatPalette.SoftDivider)

                Text(
                    text = "HAVE A FRIEND'S LINK?",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    ),
                    color = ChatPalette.MutedBrown
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VintageOutlinedTextField(
                        value = pasteInput,
                        onValueChange = { pasteInput = it },
                        label = "Paste link or code",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("invite_dialog_paste_input")
                    )
                    Button(
                        enabled = !isJoining && pasteInput.isNotBlank(),
                        onClick = { onJoinByLink(pasteInput.trim()) },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ChatPalette.PrimaryBrown,
                            contentColor = ChatPalette.Background
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("invite_dialog_join_button")
                    ) {
                        Text(if (isJoining) "…" else "Join")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = ChatPalette.SecondaryBrown)
            }
        }
    )
}
