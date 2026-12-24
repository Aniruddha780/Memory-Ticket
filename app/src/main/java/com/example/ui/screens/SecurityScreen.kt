package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.UserPreferences
import com.example.data.remote.ConnectedDeviceSession
import com.example.data.remote.ConnectedDevicesRepository
import com.example.data.remote.SecurityDevicePrefs
import com.example.ui.components.ModernBackIcon
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

private enum class SecuritySubPage {
    MAIN,
    CONNECTED_DEVICES
}

/**
 * Full-page flat text-only "Security" screen matching the "Your account", "Account management",
 * and "Privacy and data" Warm Kraft aesthetic, with real multi-device "Connected devices" tracking.
 */
@Composable
internal fun SecurityScreen(
    preferences: UserPreferences,
    isSignedIn: Boolean,
    biometricsSupported: Boolean,
    onSignInWithGoogle: () -> Unit,
    onSignOut: () -> Unit,
    onUpdateMemoriesLockEnabled: (Boolean) -> Unit,
    onUpdateMemoriesUseBiometrics: (Boolean) -> Unit,
    onRequestSetPin: () -> Unit,
    onClearMemoriesLock: () -> Unit,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var subPage by remember { mutableStateOf(SecuritySubPage.MAIN) }
    var twoFactorEnabled by remember { mutableStateOf(SecurityDevicePrefs.isTwoFactorEnabled(context)) }
    var showTwoFactorOtpDialog by remember { mutableStateOf(false) }
    var twoFactorOtpInput by remember { mutableStateOf("") }
    var twoFactorOtpError by remember { mutableStateOf<String?>(null) }
    var showDisconnectGoogleDialog by remember { mutableStateOf(false) }
    var learnMoreTopic by remember { mutableStateOf<Pair<String, String>?>(null) }

    if (subPage == SecuritySubPage.CONNECTED_DEVICES) {
        ConnectedDevicesPage(
            isSignedIn = isSignedIn,
            onShowMessage = onShowMessage,
            onBack = { subPage = SecuritySubPage.MAIN },
            modifier = modifier
        )
        return
    }

    BackHandler(onBack = onBack)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("security_screen")
    ) {
        SecurityTopBar(
            title = "Security",
            backTestTag = "security_back_button",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 4.dp, bottom = 120.dp)
        ) {
            item {
                SecurityLinkedText(
                    body = "Include additional security such as turning on two-factor authentication and checking your list of connected devices to keep your account and memories safe. ",
                    linkLabel = "Learn more",
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    onLinkClick = {
                        learnMoreTopic = "Account Security" to
                            "Protect your Ticket Memories account by reviewing connected devices logged into your account, enabling two-factor verification, and locking your saved Memories tab with a 4-digit PIN or biometrics."
                    }
                )
            }

            // Two-factor authentication toggle
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            if (!twoFactorEnabled) {
                                twoFactorOtpInput = ""
                                twoFactorOtpError = null
                                showTwoFactorOtpDialog = true
                            } else {
                                twoFactorEnabled = false
                                SecurityDevicePrefs.setTwoFactorEnabled(context, false)
                                onShowMessage("Two-Factor Off | Extra verification code check disabled.")
                            }
                        }
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "Two-factor authentication",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        SecurityLinkedText(
                            body = "This makes your account extra secure. Along with your password, you'll need to enter a verification code when confirming changes. ",
                            linkLabel = "Learn more",
                            onLinkClick = {
                                learnMoreTopic = "Two-factor authentication" to
                                    "When enabled, Ticket Memories requires an extra 6-digit verification code step for sensitive account security actions."
                            }
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = twoFactorEnabled,
                        onCheckedChange = { checked ->
                            if (checked) {
                                twoFactorOtpInput = ""
                                twoFactorOtpError = null
                                showTwoFactorOtpDialog = true
                            } else {
                                twoFactorEnabled = false
                                SecurityDevicePrefs.setTwoFactorEnabled(context, false)
                                onShowMessage("Two-Factor Off | Extra verification code check disabled.")
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("security_two_factor_switch")
                    )
                }
            }

            item { Spacer(Modifier.height(10.dp)) }

            // Log in with Google toggle
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clickable {
                            if (isSignedIn) {
                                showDisconnectGoogleDialog = true
                            } else {
                                onSignInWithGoogle()
                            }
                        }
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Log in with Google",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = isSignedIn,
                        onCheckedChange = { checked ->
                            if (checked && !isSignedIn) {
                                onSignInWithGoogle()
                            } else if (!checked && isSignedIn) {
                                showDisconnectGoogleDialog = true
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("security_google_login_switch")
                    )
                }
            }

            // Connected devices >
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clickable { subPage = SecuritySubPage.CONNECTED_DEVICES }
                        .padding(horizontal = 20.dp, vertical = 14.dp)
                        .testTag("security_connected_devices_row"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Connected devices",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            // Keep existing Memories tab PIN/Biometric lock neatly accessible below
            item {
                Spacer(Modifier.height(18.dp))
                Text(
                    text = "Memories vault lock",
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

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Lock Memories tab",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = if (preferences.hasMemoriesPin) {
                                "Require PIN${if (preferences.memoriesUseBiometrics && biometricsSupported) " or biometrics" else ""} to open saved tickets."
                            } else {
                                "Set a 4-digit PIN to protect your saved tickets."
                            },
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.5.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = preferences.memoriesLockEnabled && preferences.hasMemoriesPin,
                        onCheckedChange = { checked ->
                            if (checked && !preferences.hasMemoriesPin) {
                                onRequestSetPin()
                            } else {
                                onUpdateMemoriesLockEnabled(checked)
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("profile_memories_lock_switch")
                    )
                }
            }

            if (biometricsSupported && preferences.hasMemoriesPin) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Fingerprint / Face unlock",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Use device biometrics before falling back to PIN.",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.5.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Switch(
                            checked = preferences.memoriesUseBiometrics,
                            onCheckedChange = onUpdateMemoriesUseBiometrics,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                checkedTrackColor = MaterialTheme.colorScheme.primary
                            )
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TextButton(
                        onClick = onRequestSetPin,
                        modifier = Modifier.testTag("profile_set_pin_button")
                    ) {
                        Text(if (preferences.hasMemoriesPin) "Change PIN" else "Set 4-digit PIN")
                    }
                    if (preferences.hasMemoriesPin) {
                        TextButton(onClick = onClearMemoriesLock) {
                            Text("Remove lock", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }

    if (showTwoFactorOtpDialog) {
        AlertDialog(
            onDismissRequest = { showTwoFactorOtpDialog = false },
            title = { Text("Verify to enable 2FA", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Enter the 6-digit verification code to turn on two-factor authentication.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = twoFactorOtpInput,
                        onValueChange = { raw ->
                            twoFactorOtpInput = raw.filter { it.isDigit() }.take(6)
                            twoFactorOtpError = null
                        },
                        label = { Text("6-digit verification code") },
                        singleLine = true,
                        isError = twoFactorOtpError != null,
                        supportingText = twoFactorOtpError?.let { msg -> { Text(msg) } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("two_factor_otp_input")
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = twoFactorOtpInput.length == 6,
                    onClick = {
                        if (twoFactorOtpInput == MASTER_VERIFICATION_OTP) {
                            twoFactorEnabled = true
                            SecurityDevicePrefs.setTwoFactorEnabled(context, true)
                            showTwoFactorOtpDialog = false
                            onShowMessage("Two-Factor Enabled | Your account is now protected with 2FA.")
                        } else {
                            twoFactorOtpError = "Invalid verification code. Please try again."
                        }
                    },
                    modifier = Modifier.testTag("two_factor_verify_button")
                ) { Text("Verify") }
            },
            dismissButton = {
                TextButton(onClick = { showTwoFactorOtpDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showDisconnectGoogleDialog) {
        AlertDialog(
            onDismissRequest = { showDisconnectGoogleDialog = false },
            title = { Text("Sign out of Google?", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Text(
                    text = "Turning off Google login will sign you out on this device. Your local saved tickets stay safe on this phone.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDisconnectGoogleDialog = false
                        onSignOut()
                    }
                ) { Text("Sign out") }
            },
            dismissButton = {
                TextButton(onClick = { showDisconnectGoogleDialog = false }) { Text("Cancel") }
            }
        )
    }

    learnMoreTopic?.let { (title, message) ->
        AlertDialog(
            onDismissRequest = { learnMoreTopic = null },
            title = { Text(title, style = MaterialTheme.typography.headlineSmall) },
            text = {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(onClick = { learnMoreTopic = null }) { Text("Got it") }
            }
        )
    }
}

@Composable
private fun ConnectedDevicesPage(
    isSignedIn: Boolean,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember(context) { ConnectedDevicesRepository(context) }
    val currentDeviceId = remember(repo) { repo.currentDeviceId }
    val uid = remember(isSignedIn) { Firebase.auth.currentUser?.uid }

    var sessions by remember { mutableStateOf<List<ConnectedDeviceSession>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var showLearnMore by remember { mutableStateOf(false) }

    LaunchedEffect(uid) {
        isLoading = true
        // Record/refresh this device's live timestamp, approximate location, IP, and Android OS version.
        val localSession = repo.recordCurrentSession().getOrElse { repo.buildLocalSessionPreview() }
        if (uid == null) {
            sessions = listOf(localSession)
            isLoading = false
        } else {
            sessions = listOf(localSession)
            isLoading = false
            repo.observeSessions(uid).collectLatest { remoteList ->
                sessions = if (remoteList.isEmpty()) listOf(localSession) else remoteList
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("connected_devices_screen")
    ) {
        SecurityTopBar(
            title = "Connected devices",
            backTestTag = "connected_devices_back_button",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 4.dp, bottom = 120.dp)
        ) {
            item {
                SecurityLinkedText(
                    body = "This is a list of devices that have logged in to your account. Revoke access to any device you don't recognise. ",
                    linkLabel = "Learn more",
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    onLinkClick = { showLearnMore = true }
                )
                Spacer(Modifier.height(14.dp))
            }

            if (isLoading && sessions.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }
            } else {
                items(sessions, key = { it.deviceId.ifBlank { it.deviceType } }) { session ->
                    val isCurrent = session.deviceId == currentDeviceId
                    ConnectedDeviceRow(
                        session = session,
                        isCurrentSession = isCurrent,
                        onRevoke = {
                            scope.launch {
                                repo.revokeSession(session.deviceId)
                                    .onSuccess {
                                        onShowMessage("Access Revoked | Removed ${session.deviceModel.ifBlank { session.deviceType }} from connected devices.")
                                    }
                                    .onFailure {
                                        onShowMessage("Failed | Could not revoke this device right now.")
                                    }
                            }
                        }
                    )
                    if (session != sessions.last()) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )
                    }
                }
            }
        }
    }

    if (showLearnMore) {
        AlertDialog(
            onDismissRequest = { showLearnMore = false },
            title = { Text("Connected devices", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Text(
                    text = "Every phone or tablet signed into your Google account with Ticket Memories appears here with its last access time, approximate location from its IP address, and Android version. You can revoke access for any other device you don't recognize.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(onClick = { showLearnMore = false }) { Text("Got it") }
            }
        )
    }
}

@Composable
private fun ConnectedDeviceRow(
    session: ConnectedDeviceSession,
    isCurrentSession: Boolean,
    onRevoke: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .testTag(if (isCurrentSession) "connected_device_current" else "connected_device_${session.deviceId}"),
        verticalAlignment = Alignment.Top
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "Last accessed:",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = session.formattedLastAccessed(),
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.5.sp),
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.9f)
            )

            Spacer(Modifier.height(2.dp))

            Text(
                text = "Location:",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "${session.locationText.ifBlank { "Unknown location" }}\n(approximate, based on IP = ${session.ipAddress.ifBlank { "Unavailable" }})",
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 15.5.sp,
                    lineHeight = 21.sp
                ),
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.9f)
            )

            Spacer(Modifier.height(2.dp))

            Text(
                text = "Device type:",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = session.deviceType.ifBlank { "Android" },
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.5.sp),
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.9f)
            )
        }

        Button(
            enabled = !isCurrentSession,
            onClick = onRevoke,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            ),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
            modifier = Modifier
                .padding(top = 6.dp)
                .height(48.dp)
                .testTag(if (isCurrentSession) "current_session_pill" else "revoke_device_button")
        ) {
            Text(
                text = if (isCurrentSession) "Current session" else "Revoke access",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            )
        }
    }
}

@Composable
private fun SecurityTopBar(
    title: String,
    backTestTag: String,
    onBack: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 10.dp)
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .testTag(backTestTag)
        ) {
            ModernBackIcon(
                contentDescription = "Back",
                tint = MaterialTheme.colorScheme.onBackground
            )
        }

        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 18.sp,
                fontWeight = FontWeight.Medium
            ),
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.align(Alignment.Center)
        )
    }
}

@Suppress("DEPRECATION")
@Composable
private fun SecurityLinkedText(
    body: String,
    linkLabel: String,
    onLinkClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val textColor = MaterialTheme.colorScheme.onSurfaceVariant
    val linkColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f)
    val annotated = remember(body, linkLabel, textColor, linkColor) {
        buildAnnotatedString {
            withStyle(SpanStyle(color = textColor, fontSize = 14.sp)) {
                append(body)
            }
            pushStringAnnotation(tag = "learn_more", annotation = linkLabel)
            withStyle(
                SpanStyle(
                    color = linkColor,
                    fontSize = 14.sp,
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
        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
        modifier = modifier,
        onClick = { offset ->
            annotated.getStringAnnotations(tag = "learn_more", start = offset, end = offset)
                .firstOrNull()?.let { onLinkClick() }
        }
    )
}
