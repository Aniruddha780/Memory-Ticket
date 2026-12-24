package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.example.data.local.UserPreferences
import com.example.model.TicketDraft
import com.example.notifications.AnniversaryReminderManager
import com.example.ui.TicketSyncState
import com.example.ui.components.ArchivedTicketsDialog
import com.example.ui.components.ModernBackIcon
import com.example.ui.components.UniformOutlinedTextField
import com.example.ui.components.RecycleBinDialog
import com.example.ui.security.MemoriesLockHelper
import com.example.widget.TicketWidgetUpdater

@Composable
fun ProfileScreen(
    preferences: UserPreferences,
    userEmail: String?,
    userPhotoUrl: String?,
    isSignedIn: Boolean,
    isAuthInProgress: Boolean,
    savedCount: Int,
    favoriteCount: Int,
    syncState: TicketSyncState,
    onSyncNow: () -> Unit,
    onUpdateDisplayName: (String) -> Unit,
    onUpdateKeepLocalOnly: (Boolean) -> Unit,
    onUpdateStripMetadata: (Boolean) -> Unit,
    onUpdateUseExifLocation: (Boolean) -> Unit = {},
    onUpdateReadReceiptsEnabled: (Boolean) -> Unit = {},
    onUpdateAiPhotoAnalysisEnabled: (Boolean) -> Unit = {},
    onRequestDataExport: ((java.io.File?) -> Unit) -> Unit = { cb -> cb(null) },
    onSetMemoriesPin: (String) -> Unit,
    onUpdateMemoriesLockEnabled: (Boolean) -> Unit,
    onUpdateMemoriesUseBiometrics: (Boolean) -> Unit,
    onClearMemoriesLock: () -> Unit,
    onClearAllMemories: () -> Unit,
    onSignInWithGoogle: () -> Unit,
    onSignOut: () -> Unit,
    archivedTickets: List<TicketDraft> = emptyList(),
    onUnarchiveTicket: (Long) -> Unit = {},
    onDeleteArchivedTicket: (Long) -> Unit = {},
    recycledTickets: List<TicketDraft> = emptyList(),
    onOpenRecycleBin: () -> Unit = {},
    onRestoreTicket: (Long) -> Unit = {},
    onDeleteTicketForever: (Long) -> Unit = {},
    onEmptyRecycleBin: () -> Unit = {},
    onUpdateSoundEffects: (Boolean) -> Unit = {},
    onUpdateAnniversaryReminders: (Boolean, Int?, Int?) -> Unit = { _, _, _ -> },
    onOpenWrapped: () -> Unit = {},
    onShowMessage: (String) -> Unit = {},
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onUpdateAnniversaryReminders(true, preferences.reminderHour, preferences.reminderMinute)
            AnniversaryReminderManager.scheduleDaily(context, preferences.reminderHour, preferences.reminderMinute)
            onShowMessage("Reminders Enabled | Daily check scheduled for your ticket anniversaries & events.")
        } else {
            onUpdateAnniversaryReminders(false, null, null)
            onShowMessage("Permission Needed | Allow notifications in Settings to receive anniversary alerts.")
        }
    }
    val biometricsSupported = remember(context) { MemoriesLockHelper.canUseBiometrics(context) }

    var activeLegalDoc by remember { mutableStateOf<LegalDocumentType?>(null) }
    var showAccountManagementPage by remember { mutableStateOf(false) }
    var showPersonalInfoPage by remember { mutableStateOf(false) }
    var showViewProfileSheet by remember { mutableStateOf(false) }
    var showNotificationsSheet by remember { mutableStateOf(false) }
    var showPrivacyDataPage by remember { mutableStateOf(false) }
    var showSecurityPage by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showNameDialog by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }
    var showRecycleBin by remember { mutableStateOf(false) }
    var showArchivedDialog by remember { mutableStateOf(false) }
    var showPinDialog by remember { mutableStateOf(false) }
    var pinInput by remember { mutableStateOf("") }
    var pinConfirm by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }
    var draftName by remember(preferences.displayName) { mutableStateOf(preferences.displayName) }

    activeLegalDoc?.let { doc ->
        LegalDocumentPage(
            document = doc,
            onBack = { activeLegalDoc = null }
        )
        return
    }

    if (showSecurityPage) {
        SecurityScreen(
            preferences = preferences,
            isSignedIn = isSignedIn,
            biometricsSupported = biometricsSupported,
            onSignInWithGoogle = onSignInWithGoogle,
            onSignOut = {
                showSecurityPage = false
                onSignOut()
            },
            onUpdateMemoriesLockEnabled = onUpdateMemoriesLockEnabled,
            onUpdateMemoriesUseBiometrics = onUpdateMemoriesUseBiometrics,
            onRequestSetPin = {
                pinInput = ""
                pinConfirm = ""
                pinError = null
                showPinDialog = true
            },
            onClearMemoriesLock = onClearMemoriesLock,
            onOpenPrivacyPolicy = { activeLegalDoc = LegalDocumentType.PRIVACY_POLICY },
            onShowMessage = onShowMessage,
            onBack = { showSecurityPage = false }
        )
        if (showPinDialog) {
            AppPasswordDialog(
                hasExistingPassword = preferences.hasMemoriesPin,
                passwordInput = pinInput,
                confirmInput = pinConfirm,
                errorText = pinError,
                onPasswordChange = { v ->
                    pinInput = v.take(128)
                    pinError = null
                },
                onConfirmChange = { v ->
                    pinConfirm = v.take(128)
                    pinError = null
                },
                onErrorChange = { pinError = it },
                onSave = {
                    onSetMemoriesPin(pinInput)
                    showPinDialog = false
                },
                onDismiss = { showPinDialog = false }
            )
        }
        return
    }

    if (showPrivacyDataPage) {
        PrivacyAndDataScreen(
            preferences = preferences,
            userEmail = userEmail,
            userPhotoUrl = userPhotoUrl,
            isSignedIn = isSignedIn,
            savedCount = savedCount,
            syncState = syncState,
            onSyncNow = onSyncNow,
            onSignInWithGoogle = onSignInWithGoogle,
            onUpdateKeepLocalOnly = onUpdateKeepLocalOnly,
            onUpdateStripMetadata = onUpdateStripMetadata,
            onUpdateUseExifLocation = onUpdateUseExifLocation,
            onUpdateReadReceiptsEnabled = onUpdateReadReceiptsEnabled,
            onUpdateAiPhotoAnalysisEnabled = onUpdateAiPhotoAnalysisEnabled,
            onRequestDataExport = onRequestDataExport,
            onDeleteAccountAndData = {
                showPrivacyDataPage = false
                onClearAllMemories()
                if (isSignedIn) onSignOut()
            },
            onShowMessage = onShowMessage,
            onBack = { showPrivacyDataPage = false }
        )
        return
    }

    if (showPersonalInfoPage) {
        PersonalInformationScreen(
            onShowMessage = onShowMessage,
            onBack = { showPersonalInfoPage = false }
        )
        return
    }

    if (showAccountManagementPage) {
        AccountManagementScreen(
            preferences = preferences,
            userEmail = userEmail,
            userPhotoUrl = userPhotoUrl,
            isSignedIn = isSignedIn,
            isAuthInProgress = isAuthInProgress,
            savedCount = savedCount,
            onOpenPersonalInfo = { showPersonalInfoPage = true },
            onSetMemoriesPin = onSetMemoriesPin,
            onClearMemoriesLock = onClearMemoriesLock,
            onUpdateSoundEffects = onUpdateSoundEffects,
            onOpenPrivacyPolicy = { activeLegalDoc = LegalDocumentType.PRIVACY_POLICY },
            onSignInWithGoogle = onSignInWithGoogle,
            onDeactivateAccount = {
                showAccountManagementPage = false
                onSignOut()
            },
            onDeleteAccountAndData = {
                showAccountManagementPage = false
                onClearAllMemories()
                if (isSignedIn) onSignOut()
            },
            onShowMessage = onShowMessage,
            onBack = { showAccountManagementPage = false }
        )
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Minimal top header: centered "Your account" (no back chevron on main profile tab)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            Text(
                text = "Your account",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        // Pure flat text-only account list (no cards, no leading icons, no borders)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 8.dp, bottom = 120.dp)
        ) {
            // Flat profile row: circular photo, name, "View profile", trailing >
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            if (isSignedIn) {
                                showViewProfileSheet = true
                            } else {
                                onSignInWithGoogle()
                            }
                        }
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                        .testTag("profile_header_row"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(50.dp)
                    ) {
                        val fallbackInitial: @Composable () -> Unit = {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = preferences.displayName.take(1).uppercase(),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                        if (!userPhotoUrl.isNullOrBlank()) {
                            SubcomposeAsyncImage(
                                model = userPhotoUrl,
                                contentDescription = "Profile picture",
                                contentScale = ContentScale.Crop,
                                loading = { fallbackInitial() },
                                error = { fallbackInitial() },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                            )
                        } else {
                            fallbackInitial()
                        }
                    }

                    Spacer(Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = preferences.displayName,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isSignedIn) "View profile" else "Sign in with Google",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            // Settings section
            item { AccountSectionHeading("Settings") }
            item {
                AccountMenuRow(
                    title = "Account management",
                    testTag = "profile_account_management_row",
                    onClick = { showAccountManagementPage = true }
                )
            }
            item {
                AccountMenuRow(
                    title = "Notifications",
                    testTag = "profile_notifications_row",
                    onClick = { showNotificationsSheet = true }
                )
            }
            item {
                AccountMenuRow(
                    title = "Privacy and data",
                    testTag = "profile_privacy_data_row",
                    onClick = { showPrivacyDataPage = true }
                )
            }
            item {
                AccountMenuRow(
                    title = "Home screen widget",
                    testTag = "profile_add_widget_button",
                    onClick = {
                        val pinned = TicketWidgetUpdater.requestPin(context)
                        if (pinned) {
                            onShowMessage("Widget Ready | Confirm on your home screen to place your Favorite Ticket widget.")
                        } else {
                            onShowMessage("Add From Widgets | Long-press your home screen, open Widgets, and pick Ticket Memories.")
                        }
                    }
                )
            }
            item {
                AccountMenuRow(
                    title = "Yearly Ticket Wrapped",
                    testTag = "profile_open_wrapped_row",
                    onClick = onOpenWrapped
                )
            }

            // Archive & bin section
            item { AccountSectionHeading("Archive & bin") }
            item {
                AccountMenuRow(
                    title = "Archived tickets",
                    testTag = "profile_archived_button",
                    onClick = { showArchivedDialog = true }
                )
            }
            item {
                AccountMenuRow(
                    title = "Recycle bin",
                    testTag = "profile_recycle_bin_button",
                    onClick = {
                        onOpenRecycleBin()
                        showRecycleBin = true
                    }
                )
            }

            // Login section
            item { AccountSectionHeading("Login") }
            if (!isSignedIn) {
                item {
                    AccountMenuRow(
                        title = if (isAuthInProgress) "Opening Google…" else "Sign in with Google",
                        testTag = "profile_google_sign_in_button",
                        enabled = !isAuthInProgress,
                        onClick = onSignInWithGoogle
                    )
                }
            }
            item {
                AccountMenuRow(
                    title = "Security",
                    testTag = "profile_security_row",
                    onClick = { showSecurityPage = true }
                )
            }
            if (isSignedIn) {
                item {
                    AccountMenuRow(
                        title = "Log out",
                        showChevron = false,
                        testTag = "profile_sign_out_button",
                        onClick = onSignOut
                    )
                }
            }

            // Support section
            item { AccountSectionHeading("Support") }
            item {
                AccountMenuRow(
                    title = "Terms of Service",
                    testTag = "profile_terms_row",
                    onClick = { activeLegalDoc = LegalDocumentType.TERMS_AND_CONDITIONS }
                )
            }
            item {
                AccountMenuRow(
                    title = "Privacy Policy",
                    testTag = "profile_privacy_policy_row",
                    onClick = { activeLegalDoc = LegalDocumentType.PRIVACY_POLICY }
                )
            }
            item {
                AccountMenuRow(
                    title = "About",
                    testTag = "profile_about_row",
                    onClick = { showAboutDialog = true }
                )
            }
        }
    }

    if (showViewProfileSheet) {
        ViewProfileSheet(
            preferences = preferences,
            userEmail = userEmail,
            userPhotoUrl = userPhotoUrl,
            isSignedIn = isSignedIn,
            savedCount = savedCount,
            favoriteCount = favoriteCount,
            onEditName = {
                draftName = preferences.displayName
                showNameDialog = true
            },
            onOpenWrapped = onOpenWrapped,
            onDismiss = { showViewProfileSheet = false }
        )
    }

    if (showNotificationsSheet) {
        NotificationsSettingsSheet(
            preferences = preferences,
            onUpdateSoundEffects = onUpdateSoundEffects,
            onUpdateAnniversaryReminders = onUpdateAnniversaryReminders,
            onRequestNotificationPermission = { perm -> notifPermissionLauncher.launch(perm) },
            onShowMessage = onShowMessage,
            onDismiss = { showNotificationsSheet = false }
        )
    }

    if (showAboutDialog) {
        AboutAppDialog(onDismiss = { showAboutDialog = false })
    }

    if (showNameDialog) {
        AlertDialog(
            onDismissRequest = { showNameDialog = false },
            title = { Text("Display Name", style = MaterialTheme.typography.headlineSmall) },
            text = {
                UniformOutlinedTextField(
                    value = draftName,
                    onValueChange = { draftName = it },
                    singleLine = true,
                    label = { Text("Your name") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onUpdateDisplayName(draftName)
                        showNameDialog = false
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showNameDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Clear all saved memories?", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Text(
                    "All $savedCount saved tickets will be permanently removed from this device.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearAllMemories()
                        showClearDialog = false
                    }
                ) { Text("Clear All", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showPinDialog) {
        AppPasswordDialog(
            hasExistingPassword = preferences.hasMemoriesPin,
            passwordInput = pinInput,
            confirmInput = pinConfirm,
            errorText = pinError,
            onPasswordChange = { v ->
                pinInput = v.take(128)
                pinError = null
            },
            onConfirmChange = { v ->
                pinConfirm = v.take(128)
                pinError = null
            },
            onErrorChange = { pinError = it },
            onSave = {
                onSetMemoriesPin(pinInput)
                showPinDialog = false
            },
            onDismiss = { showPinDialog = false }
        )
    }

    if (showArchivedDialog) {
        ArchivedTicketsDialog(
            archivedTickets = archivedTickets,
            onUnarchiveTicket = onUnarchiveTicket,
            onDeleteTicket = onDeleteArchivedTicket,
            onDismiss = { showArchivedDialog = false }
        )
    }

    if (showRecycleBin) {
        RecycleBinDialog(
            recycledTickets = recycledTickets,
            onRestoreTicket = onRestoreTicket,
            onDeleteForever = onDeleteTicketForever,
            onEmptyBin = onEmptyRecycleBin,
            onDismiss = { showRecycleBin = false }
        )
    }
}

@Composable
private fun AccountSectionHeading(title: String) {
    Spacer(Modifier.height(22.dp))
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
private fun AccountMenuRow(
    title: String,
    testTag: String,
    showChevron: Boolean = true,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f)
        )
        if (showChevron) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun AppPasswordDialog(
    hasExistingPassword: Boolean,
    passwordInput: String,
    confirmInput: String,
    errorText: String?,
    onPasswordChange: (String) -> Unit,
    onConfirmChange: (String) -> Unit,
    onErrorChange: (String?) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    var passwordVisible by remember { mutableStateOf(false) }
    var confirmVisible by remember { mutableStateOf(false) }
    val status = remember(passwordInput) { MemoriesLockHelper.evaluatePassword(passwordInput) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (hasExistingPassword) "Change App Password" else "Set App Password")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                UniformOutlinedTextField(
                    value = passwordInput,
                    onValueChange = onPasswordChange,
                    label = { Text("New password") },
                    singleLine = true,
                    isError = errorText != null && !status.isValid,
                    visualTransformation = if (passwordVisible) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = if (passwordVisible) "Hide password" else "Show password"
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_pin_input")
                )
                UniformOutlinedTextField(
                    value = confirmInput,
                    onValueChange = onConfirmChange,
                    label = { Text("Confirm password") },
                    singleLine = true,
                    isError = errorText != null && status.isValid && passwordInput != confirmInput,
                    visualTransformation = if (confirmVisible) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    trailingIcon = {
                        IconButton(onClick = { confirmVisible = !confirmVisible }) {
                            Icon(
                                imageVector = if (confirmVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = if (confirmVisible) "Hide confirm password" else "Show confirm password"
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_pin_confirm_input")
                )
                if (errorText != null) {
                    Text(
                        text = errorText,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("profile_password_error_text")
                    )
                }
                PasswordRequirementsChecklist(
                    status = status,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val missingMessage = MemoriesLockHelper.passwordValidationMessage(passwordInput)
                    when {
                        passwordInput.isEmpty() -> {
                            onErrorChange("Please enter a password. Password must include at least 8 characters, 1 uppercase letter, 1 number, and 1 special character.")
                        }
                        missingMessage != null -> onErrorChange(missingMessage)
                        passwordInput != confirmInput -> onErrorChange("Passwords do not match.")
                        else -> onSave()
                    }
                },
                modifier = Modifier.testTag("profile_pin_save_button")
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

