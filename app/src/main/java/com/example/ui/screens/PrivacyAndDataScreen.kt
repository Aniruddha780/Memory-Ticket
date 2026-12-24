package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import coil.Coil
import coil.annotation.ExperimentalCoilApi
import coil.compose.SubcomposeAsyncImage
import com.example.data.local.UserPreferences
import com.example.ui.TicketSyncState
import com.example.ui.components.ModernBackIcon
import com.example.ui.security.TwoFactorAuthStorage
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class LearnMoreTopic(
    val title: String,
    val message: String
)

private fun computeDirectorySizeBytes(dir: File?): Long {
    if (dir == null || !dir.exists()) return 0L
    var total = 0L
    val children = dir.listFiles() ?: return 0L
    for (child in children) {
        total += if (child.isDirectory) computeDirectorySizeBytes(child) else child.length()
    }
    return total
}

private fun deleteDirectoryContents(dir: File?) {
    if (dir == null || !dir.exists()) return
    dir.listFiles()?.forEach { child ->
        runCatching { child.deleteRecursively() }
    }
}

private fun formatReadableSize(bytes: Long): String {
    return when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
        bytes < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
        else -> String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
    }
}

/**
 * Full-page flat text-only "Privacy and data" screen matching the "Your account",
 * "Account management", and "Personal information" pages — zero cards, zero borders,
 * every switch/link/button wired to real on-device and cloud behavior in real time.
 */
@OptIn(ExperimentalCoilApi::class)
@Composable
internal fun PrivacyAndDataScreen(
    preferences: UserPreferences,
    userEmail: String?,
    userPhotoUrl: String?,
    isSignedIn: Boolean,
    savedCount: Int,
    syncState: TicketSyncState,
    onSyncNow: () -> Unit,
    onSignInWithGoogle: () -> Unit,
    onUpdateKeepLocalOnly: (Boolean) -> Unit,
    onUpdateStripMetadata: (Boolean) -> Unit,
    onUpdateUseExifLocation: (Boolean) -> Unit,
    onUpdateReadReceiptsEnabled: (Boolean) -> Unit,
    onUpdateAiPhotoAnalysisEnabled: (Boolean) -> Unit,
    onRequestDataExport: ((File?) -> Unit) -> Unit,
    onDeleteAccountAndData: () -> Unit,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showDeleteAccountPage by remember { mutableStateOf(false) }
    var learnMoreTopic by remember { mutableStateOf<LearnMoreTopic?>(null) }
    var loadingLabel by remember { mutableStateOf<String?>(null) }
    var cacheBytes by remember { mutableLongStateOf(0L) }

    LaunchedEffect(Unit) {
        cacheBytes = withContext(Dispatchers.IO) {
            computeDirectorySizeBytes(context.cacheDir) +
                computeDirectorySizeBytes(context.externalCacheDir)
        }
    }

    if (showDeleteAccountPage) {
        DeleteAccountFullPage(
            displayName = preferences.displayName,
            userEmail = userEmail,
            userPhotoUrl = userPhotoUrl,
            isSignedIn = isSignedIn,
            savedCount = savedCount,
            onContinueDelete = {
                loadingLabel = "Deleting…"
                scope.launch {
                    withContext(Dispatchers.IO) {
                        PersonalInfoStorage.clear(context)
                        AccountContactStorage.clear(context)
                        TwoFactorAuthStorage.clear(context)
                        deleteDirectoryContents(context.cacheDir)
                        deleteDirectoryContents(context.externalCacheDir)
                        runCatching {
                            val imageLoader = Coil.imageLoader(context)
                            imageLoader.memoryCache?.clear()
                            imageLoader.diskCache?.clear()
                        }
                    }
                    delay(280)
                    loadingLabel = null
                    showDeleteAccountPage = false
                    onDeleteAccountAndData()
                }
            },
            onClose = { showDeleteAccountPage = false },
            modifier = modifier
        )
        loadingLabel?.let { label -> PrivacyLoadingDialog(label = label) }
        return
    }

    BackHandler(onBack = onBack)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("privacy_and_data_screen")
    ) {
        // Minimal top bar: < on left, centered "Privacy and data"
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 10.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .testTag("privacy_back_button")
            ) {
                ModernBackIcon(
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }

            Text(
                text = "Privacy and data",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 4.dp, bottom = 120.dp)
        ) {
            // Intro paragraph with inline underlined Learn more
            item {
                PrivacyLinkedText(
                    body = "Manage how Ticket Memories stores, backs up, and protects your memories and photos. ",
                    linkLabel = "Learn more",
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    onLinkClick = {
                        learnMoreTopic = LearnMoreTopic(
                            title = "Your Privacy",
                            message = "Ticket Memories keeps your tickets, photos, and voice notes privately inside app storage on your device by default. Cloud backup and AI photo checks only run when enabled, and private messages stay end-to-end encrypted."
                        )
                    }
                )
            }

            // Section: Data & storage
            item { PrivacySectionHeading("Data & storage") }

            item {
                PrivacyToggleRow(
                    title = "Keep memories on-device",
                    description = "Store tickets strictly on this device and pause automatic cloud backup. ",
                    checked = preferences.keepLocalOnly,
                    testTag = "privacy_keep_local_switch",
                    onCheckedChange = { enabled ->
                        onUpdateKeepLocalOnly(enabled)
                        onShowMessage(
                            if (enabled) "Local Only | Automatic cloud backup is now paused."
                            else "Auto Backup Active | Saved tickets will sync to your Google account."
                        )
                    },
                    onLearnMore = {
                        learnMoreTopic = LearnMoreTopic(
                            title = "Keep memories on-device",
                            message = "When turned on, new and edited tickets stay solely on this phone and background cloud uploads are paused immediately. Turn this off while signed in to back up changes automatically."
                        )
                    }
                )
            }

            item {
                PrivacyToggleRow(
                    title = "Strip photo location on export",
                    description = "Omit GPS and location metadata when exporting tickets or requesting your data. ",
                    checked = preferences.stripMetadataOnExport,
                    testTag = "privacy_strip_metadata_switch",
                    onCheckedChange = { enabled ->
                        onUpdateStripMetadata(enabled)
                        onShowMessage(
                            if (enabled) "Privacy On | Location metadata will be omitted from exports."
                            else "Metadata Included | Ticket exports and archives will keep location text."
                        )
                    },
                    onLearnMore = {
                        learnMoreTopic = LearnMoreTopic(
                            title = "Strip photo location on export",
                            message = "When enabled, exported ticket images and your Request your data archive omit location details so you can share safely without exposing where photos were taken."
                        )
                    }
                )
            }

            item {
                PrivacyToggleRow(
                    title = "Use photo EXIF location",
                    description = "Read capture date, time, and location tags from photos you pick for a ticket. ",
                    checked = preferences.useExifLocation,
                    testTag = "privacy_use_exif_switch",
                    onCheckedChange = { enabled ->
                        onUpdateUseExifLocation(enabled)
                        onShowMessage(
                            if (enabled) "EXIF Reading On | Photo date and place tags will fill new tickets."
                            else "EXIF Reading Off | Ticket Memories won't read GPS or date tags from photos."
                        )
                    },
                    onLearnMore = {
                        learnMoreTopic = LearnMoreTopic(
                            title = "Use photo EXIF location",
                            message = "When enabled, selecting a photo reads its embedded date, time, and approximate GPS place to help fill out your ticket automatically. Turning this off stops reading EXIF tags immediately."
                        )
                    }
                )
            }

            item {
                PrivacyToggleRow(
                    title = "Read receipts in chat",
                    description = "Let friends know when you've seen their encrypted messages. ",
                    checked = preferences.readReceiptsEnabled,
                    testTag = "privacy_read_receipts_switch",
                    onCheckedChange = { enabled ->
                        onUpdateReadReceiptsEnabled(enabled)
                        onShowMessage(
                            if (enabled) "Read Receipts On | Friends will see when you read their messages."
                            else "Read Receipts Off | Opening chats won't send Seen confirmations."
                        )
                    },
                    onLearnMore = {
                        learnMoreTopic = LearnMoreTopic(
                            title = "Read receipts in chat",
                            message = "When turned off, opening a conversation still clears your unread badge locally, but does not send Seen acknowledgements to the other person."
                        )
                    }
                )
            }

            // Cloud backup action row
            item {
                val isSyncing = syncState is TicketSyncState.Syncing
                val subtitle = when {
                    !isSignedIn -> "Sign in with Google to back up your tickets"
                    isSyncing -> "Syncing your tickets…"
                    syncState is TicketSyncState.Synced -> {
                        val timeStr = remember(syncState.lastSyncedAt) {
                            SimpleDateFormat("MMM dd, h:mm a", Locale.US).format(Date(syncState.lastSyncedAt))
                        }
                        "${syncState.count} backed up · $timeStr"
                    }
                    syncState is TicketSyncState.Error -> syncState.message
                    preferences.keepLocalOnly -> "Automatic backup paused (tap Sync now to back up manually)"
                    else -> "Back up your tickets to Google"
                }

                PrivacyActionPillRow(
                    title = "Cloud backup",
                    subtitle = subtitle,
                    buttonLabel = when {
                        !isSignedIn -> "Sign in"
                        isSyncing -> "Syncing"
                        else -> "Sync now"
                    },
                    isBusy = isSyncing,
                    testTag = "privacy_sync_now_button",
                    onClick = {
                        if (!isSignedIn) {
                            onSignInWithGoogle()
                        } else if (!isSyncing) {
                            onSyncNow()
                        }
                    }
                )
            }

            // Section: GenAI
            item { PrivacySectionHeading("GenAI") }

            item {
                PrivacyToggleRow(
                    title = "Use AI photo verification",
                    description = "Automatically identify ticket title, date, and place from your photos using AI. ",
                    checked = preferences.aiPhotoAnalysisEnabled,
                    testTag = "privacy_ai_analysis_switch",
                    onCheckedChange = { enabled ->
                        onUpdateAiPhotoAnalysisEnabled(enabled)
                        onShowMessage(
                            if (enabled) "AI Verification On | New ticket photos will be analyzed automatically."
                            else "AI Verification Off | Photos stay strictly on-device with no AI calls."
                        )
                    },
                    onLearnMore = {
                        learnMoreTopic = LearnMoreTopic(
                            title = "Use AI photo verification",
                            message = "When enabled, newly selected photos are briefly analyzed to suggest a fitting ticket title, date, time, and location. Turning this off disables AI photo analysis immediately across the app."
                        )
                    }
                )
            }

            // Data deletion & export rows
            item { Spacer(Modifier.height(10.dp)) }

            item {
                PrivacyNavigationRow(
                    title = "Delete your data and account",
                    subtitle = "Delete your data and account",
                    testTag = "privacy_delete_account_row",
                    onClick = { showDeleteAccountPage = true }
                )
            }

            item {
                PrivacyNavigationRow(
                    title = "Request your data",
                    subtitle = "Export a copy of the memories and profile info saved on this device. ",
                    linkLabel = "Learn more",
                    testTag = "privacy_request_data_row",
                    onLearnMore = {
                        learnMoreTopic = LearnMoreTopic(
                            title = "Request your data",
                            message = "Creates a downloadable JSON file containing your Ticket Memories profile, personal information, privacy preferences, and ticket records (respecting your Strip photo location toggle), then opens Android's share sheet so you can save or send it."
                        )
                    },
                    onClick = {
                        loadingLabel = "Loading…"
                        onRequestDataExport { file ->
                            loadingLabel = null
                            if (file != null && file.exists()) {
                                val opened = runCatching {
                                    val uri = FileProvider.getUriForFile(
                                        context,
                                        "${context.packageName}.fileprovider",
                                        file
                                    )
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "application/json"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        putExtra(Intent.EXTRA_SUBJECT, "Ticket Memories — My Data Export")
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(
                                        Intent.createChooser(shareIntent, "Save or share your data")
                                    )
                                }.isSuccess
                                if (!opened) {
                                    onShowMessage("Export Failed | Could not open the share menu for your data file.")
                                }
                            } else {
                                onShowMessage("Export Failed | Could not create your data archive right now.")
                            }
                        }
                    }
                )
            }

            // Section: Geolocation
            item { PrivacySectionHeading("Geolocation") }

            item {
                PrivacyActionPillRow(
                    title = "Location",
                    subtitle = "Update how Ticket Memories accesses permissions in your device settings",
                    buttonLabel = "Update",
                    isBusy = false,
                    testTag = "privacy_location_update_button",
                    onClick = {
                        val opened = runCatching {
                            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = Uri.fromParts("package", context.packageName, null)
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                        }.isSuccess
                        if (!opened) {
                            onShowMessage("Settings Unavailable | Open your phone's App settings to manage permissions.")
                        }
                    }
                )
            }

            // Section: Cached data
            item { PrivacySectionHeading("Cached data") }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clickable {
                            loadingLabel = "Loading…"
                            scope.launch {
                                withContext(Dispatchers.IO) {
                                    deleteDirectoryContents(context.cacheDir)
                                    deleteDirectoryContents(context.externalCacheDir)
                                    runCatching {
                                        val imageLoader = Coil.imageLoader(context)
                                        imageLoader.memoryCache?.clear()
                                        imageLoader.diskCache?.clear()
                                    }
                                }
                                delay(260)
                                val updatedBytes = withContext(Dispatchers.IO) {
                                    computeDirectorySizeBytes(context.cacheDir) +
                                        computeDirectorySizeBytes(context.externalCacheDir)
                                }
                                cacheBytes = updatedBytes
                                loadingLabel = null
                                onShowMessage("Cache Cleared | Temporary files removed (${formatReadableSize(updatedBytes)} remaining).")
                            }
                        }
                        .padding(horizontal = 20.dp, vertical = 14.dp)
                        .testTag("privacy_clear_cache_row"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Clear app cache",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Temporary images & exports (${formatReadableSize(cacheBytes)})",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.5.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    learnMoreTopic?.let { topic ->
        AlertDialog(
            onDismissRequest = { learnMoreTopic = null },
            title = { Text(topic.title, style = MaterialTheme.typography.headlineSmall) },
            text = {
                Text(
                    text = topic.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(onClick = { learnMoreTopic = null }) {
                    Text("Got it")
                }
            }
        )
    }

    loadingLabel?.let { label ->
        PrivacyLoadingDialog(label = label)
    }
}

@Composable
internal fun DeleteAccountFullPage(
    displayName: String,
    userEmail: String?,
    userPhotoUrl: String?,
    isSignedIn: Boolean,
    savedCount: Int,
    onContinueDelete: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onClose)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("delete_account_full_page")
    ) {
        // Top-left X close icon
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 10.dp)
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .testTag("delete_account_close_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Close",
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(26.dp)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(6.dp))

            Text(
                text = "Delete your account",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(16.dp))

            Text(
                text = "Closing your account means you won't be able to get your $savedCount saved tickets back. All of your Ticket Memories data on this device will be permanently deleted.",
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 16.sp,
                    lineHeight = 23.sp
                ),
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.88f),
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(28.dp))

            // Avatar + Name row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp)
                ) {
                    val fallback: @Composable () -> Unit = {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = displayName.take(1).uppercase(),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                    if (!userPhotoUrl.isNullOrBlank()) {
                        SubcomposeAsyncImage(
                            model = userPhotoUrl,
                            contentDescription = "Profile photo",
                            contentScale = ContentScale.Crop,
                            loading = { fallback() },
                            error = { fallback() },
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                        )
                    } else {
                        fallback()
                    }
                }
                Spacer(Modifier.width(14.dp))
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            Spacer(Modifier.height(28.dp))

            Text(
                text = if (isSignedIn && !userEmail.isNullOrBlank()) {
                    "$displayName, if you're ready to delete your Ticket Memories data and sign out, continue below for:"
                } else {
                    "$displayName, if you're ready to permanently delete all tickets, photos, and settings saved on this device, tap Continue below."
                },
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 16.sp,
                    lineHeight = 23.sp
                ),
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.88f),
                textAlign = TextAlign.Center
            )

            if (isSignedIn && !userEmail.isNullOrBlank()) {
                Spacer(Modifier.height(18.dp))
                Text(
                    text = userEmail,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(Modifier.height(28.dp))

            Button(
                onClick = onContinueDelete,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF4F4F4E),
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("delete_account_continue_button")
            ) {
                Text(
                    text = "Continue",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    modifier = Modifier.padding(horizontal = 18.dp)
                )
            }
        }
    }
}

@Composable
private fun PrivacyLoadingDialog(label: String) {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(26.dp),
                    strokeWidth = 3.dp,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun PrivacySectionHeading(title: String) {
    Spacer(Modifier.height(18.dp))
    Text(
        text = title,
        style = MaterialTheme.typography.bodyLarge.copy(
            fontSize = 15.sp,
            fontWeight = FontWeight.Normal
        ),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp)
    )
}

@Composable
private fun PrivacyToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit,
    onLearnMore: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = MaterialTheme.colorScheme.onBackground
            )
            PrivacyLinkedText(
                body = description,
                linkLabel = "Learn more",
                onLinkClick = onLearnMore
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun PrivacyNavigationRow(
    title: String,
    subtitle: String,
    testTag: String,
    linkLabel: String? = null,
    onLearnMore: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = MaterialTheme.colorScheme.onBackground
            )
            if (linkLabel != null && onLearnMore != null) {
                PrivacyLinkedText(
                    body = subtitle,
                    linkLabel = linkLabel,
                    onLinkClick = onLearnMore
                )
            } else {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 13.5.sp,
                        lineHeight = 19.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun PrivacyActionPillRow(
    title: String,
    subtitle: String,
    buttonLabel: String,
    isBusy: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 13.5.sp,
                    lineHeight = 19.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(12.dp))
        Button(
            enabled = !isBusy,
            onClick = onClick,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onBackground
            ),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
            modifier = Modifier
                .height(48.dp)
                .testTag(testTag)
        ) {
            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onBackground
                )
            } else {
                Text(
                    text = buttonLabel,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                )
            }
        }
    }
}

@Suppress("DEPRECATION")
@Composable
private fun PrivacyLinkedText(
    body: String,
    linkLabel: String,
    onLinkClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val textColor = MaterialTheme.colorScheme.onSurfaceVariant
    val linkColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f)
    val annotated = remember(body, linkLabel, textColor, linkColor) {
        buildAnnotatedString {
            withStyle(SpanStyle(color = textColor, fontSize = 13.5.sp)) {
                append(body)
            }
            pushStringAnnotation(tag = "learn_more", annotation = linkLabel)
            withStyle(
                SpanStyle(
                    color = linkColor,
                    fontSize = 13.5.sp,
                    textDecoration = TextDecoration.Underline,
                    fontWeight = FontWeight.Medium
                )
            ) {
                append(linkLabel)
            }
            pop()
        }
    }
    ClickableText(
        text = annotated,
        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
        modifier = modifier,
        onClick = { offset ->
            annotated.getStringAnnotations(tag = "learn_more", start = offset, end = offset)
                .firstOrNull()?.let { onLinkClick() }
        }
    )
}
