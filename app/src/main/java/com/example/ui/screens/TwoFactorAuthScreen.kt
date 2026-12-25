package com.example.ui.screens

import android.content.Context
import android.os.Build
import android.provider.Settings
import android.util.Patterns
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.UniformOutlinedTextField
import com.example.ui.security.MemoriesLockHelper
import com.example.ui.security.SavedPasskey
import com.example.ui.security.TwoFactorAuthStorage
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

private enum class TwoFactorSubPage {
    MAIN,
    EMAIL,
    EMAIL_EDIT,
    PHONE,
    PHONE_EDIT,
    PASSKEY,
    GOOGLE_AUTH
}

/**
 * Full-page flat Warm Kraft "Two-factor authentication" hub matching "Account management",
 * "Privacy and data", and "Security". Houses Email, Phone number, Passkey, and stepwise
 * Google Authenticator (TOTP) setup.
 */
@Composable
internal fun TwoFactorAuthScreen(
    isSignedIn: Boolean,
    onOpenPrivacyPolicy: () -> Unit,
    onStateChanged: (Boolean) -> Unit,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val googleEmail = remember(isSignedIn) {
        runCatching { Firebase.auth.currentUser?.email?.takeIf { it.isNotBlank() } }.getOrNull()
    }
    val googlePhone = remember(isSignedIn) {
        runCatching { Firebase.auth.currentUser?.phoneNumber?.takeIf { it.isNotBlank() } }.getOrNull()
    }

    var subPage by remember { mutableStateOf(TwoFactorSubPage.MAIN) }
    var verifiedEmail by remember { mutableStateOf(AccountContactStorage.getVerifiedEmail(context)) }
    var emailRemovedOverride by remember { mutableStateOf(TwoFactorAuthStorage.isEmailRemovedOverride(context)) }
    var emailEnabled by remember { mutableStateOf(TwoFactorAuthStorage.isEmailEnabled(context)) }

    var verifiedPhone by remember { mutableStateOf(AccountContactStorage.getVerifiedPhone(context)) }
    var phoneRemovedOverride by remember { mutableStateOf(TwoFactorAuthStorage.isPhoneRemovedOverride(context)) }
    var phoneEnabled by remember { mutableStateOf(TwoFactorAuthStorage.isPhoneEnabled(context)) }

    var passkeys by remember { mutableStateOf(TwoFactorAuthStorage.getPasskeys(context)) }
    var totpEnabled by remember { mutableStateOf(TwoFactorAuthStorage.isTotpEnabled(context)) }
    var showDisableAllDialog by remember { mutableStateOf(false) }

    val effectiveEmail = verifiedEmail?.takeIf { it.isNotBlank() }
        ?: if (!emailRemovedOverride && isSignedIn) googleEmail else null
    val effectivePhone = verifiedPhone?.fullFormatted
        ?: if (!phoneRemovedOverride) googlePhone else null
    val effectiveGooglePhone = if (!phoneRemovedOverride) googlePhone else null

    fun syncOverallEnabled() {
        val anyActive = TwoFactorAuthStorage.hasAnyActiveMethod(context)
        onStateChanged(anyActive)
    }

    when (subPage) {
        TwoFactorSubPage.EMAIL_EDIT -> {
            EmailAddressPage(
                currentConfirmedEmail = if (effectiveEmail.isNullOrBlank()) null else effectiveEmail,
                onEmailVerified = { newEmail ->
                    AccountContactStorage.saveVerifiedEmail(context, newEmail)
                    TwoFactorAuthStorage.setEmailRemovedOverride(context, false)
                    TwoFactorAuthStorage.setEmailEnabled(context, true)
                    verifiedEmail = newEmail
                    emailRemovedOverride = false
                    emailEnabled = true
                    syncOverallEnabled()
                    onShowMessage("Email Verified | Two-factor notifications enabled for $newEmail.")
                    subPage = TwoFactorSubPage.EMAIL
                },
                onShowMessage = onShowMessage,
                onBack = { subPage = TwoFactorSubPage.EMAIL },
                modifier = modifier
            )
            return
        }

        TwoFactorSubPage.EMAIL -> {
            TwoFactorEmailSubPage(
                confirmedEmail = effectiveEmail,
                emailEnabled = emailEnabled,
                onToggleEnabled = { enabled ->
                    emailEnabled = enabled
                    if (!effectiveEmail.isNullOrBlank()) {
                        TwoFactorAuthStorage.setEmailEnabled(context, enabled)
                        syncOverallEnabled()
                        onShowMessage(
                            if (enabled) "Email 2FA On | Security codes and alerts will be sent to $effectiveEmail."
                            else "Email 2FA Off | Email notifications and codes paused."
                        )
                    } else if (!enabled) {
                        TwoFactorAuthStorage.setEmailEnabled(context, false)
                        syncOverallEnabled()
                    }
                },
                onEmailVerifiedInline = { newEmail ->
                    AccountContactStorage.saveVerifiedEmail(context, newEmail)
                    TwoFactorAuthStorage.setEmailRemovedOverride(context, false)
                    TwoFactorAuthStorage.setEmailEnabled(context, true)
                    verifiedEmail = newEmail
                    emailRemovedOverride = false
                    emailEnabled = true
                    syncOverallEnabled()
                    onShowMessage("Email Verified | Two-factor notifications enabled for $newEmail.")
                },
                onAddOrChangeEmail = { subPage = TwoFactorSubPage.EMAIL_EDIT },
                onRemoveEmail = {
                    AccountContactStorage.clearVerifiedEmail(context)
                    TwoFactorAuthStorage.setEmailRemovedOverride(context, true)
                    TwoFactorAuthStorage.setEmailEnabled(context, false)
                    verifiedEmail = null
                    emailRemovedOverride = true
                    emailEnabled = false
                    syncOverallEnabled()
                    onShowMessage("Removed | Email removed from two-factor authentication.")
                },
                onShowMessage = onShowMessage,
                onBack = {
                    if (effectiveEmail.isNullOrBlank()) {
                        emailEnabled = false
                        TwoFactorAuthStorage.setEmailEnabled(context, false)
                    }
                    subPage = TwoFactorSubPage.MAIN
                },
                modifier = modifier
            )
            return
        }

        TwoFactorSubPage.PHONE_EDIT -> {
            PhoneNumberPage(
                verifiedPhone = null,
                googleLinkedPhone = null,
                onPhoneVerified = { newPhone ->
                    AccountContactStorage.saveVerifiedPhone(context, newPhone)
                    TwoFactorAuthStorage.setPhoneRemovedOverride(context, false)
                    TwoFactorAuthStorage.setPhoneEnabled(context, true)
                    verifiedPhone = newPhone
                    phoneRemovedOverride = false
                    phoneEnabled = true
                    syncOverallEnabled()
                    onShowMessage("Phone Verified | Two-factor notifications enabled for ${newPhone.fullFormatted}.")
                    subPage = TwoFactorSubPage.PHONE
                },
                onDeletePhone = {
                    AccountContactStorage.clearVerifiedPhone(context)
                    TwoFactorAuthStorage.setPhoneRemovedOverride(context, true)
                    TwoFactorAuthStorage.setPhoneEnabled(context, false)
                    verifiedPhone = null
                    phoneRemovedOverride = true
                    phoneEnabled = false
                    syncOverallEnabled()
                },
                onOpenPrivacyPolicy = onOpenPrivacyPolicy,
                onShowMessage = onShowMessage,
                onBack = { subPage = TwoFactorSubPage.PHONE },
                modifier = modifier
            )
            return
        }

        TwoFactorSubPage.PHONE -> {
            TwoFactorPhoneSubPage(
                verifiedPhone = verifiedPhone,
                googleLinkedPhone = effectiveGooglePhone,
                phoneEnabled = phoneEnabled,
                onToggleEnabled = { enabled ->
                    phoneEnabled = enabled
                    if (!effectivePhone.isNullOrBlank()) {
                        TwoFactorAuthStorage.setPhoneEnabled(context, enabled)
                        syncOverallEnabled()
                        onShowMessage(
                            if (enabled) "Phone 2FA On | SMS codes and alerts enabled for $effectivePhone."
                            else "Phone 2FA Off | Phone notifications and codes paused."
                        )
                    } else if (!enabled) {
                        TwoFactorAuthStorage.setPhoneEnabled(context, false)
                        syncOverallEnabled()
                    }
                },
                onPhoneVerifiedInline = { newPhone ->
                    AccountContactStorage.saveVerifiedPhone(context, newPhone)
                    TwoFactorAuthStorage.setPhoneRemovedOverride(context, false)
                    TwoFactorAuthStorage.setPhoneEnabled(context, true)
                    verifiedPhone = newPhone
                    phoneRemovedOverride = false
                    phoneEnabled = true
                    syncOverallEnabled()
                    onShowMessage("Phone Verified | Two-factor notifications enabled for ${newPhone.fullFormatted}.")
                },
                onAddOrChangePhone = { subPage = TwoFactorSubPage.PHONE_EDIT },
                onRemovePhone = {
                    AccountContactStorage.clearVerifiedPhone(context)
                    TwoFactorAuthStorage.setPhoneRemovedOverride(context, true)
                    TwoFactorAuthStorage.setPhoneEnabled(context, false)
                    verifiedPhone = null
                    phoneRemovedOverride = true
                    phoneEnabled = false
                    syncOverallEnabled()
                    onShowMessage("Removed | Phone number removed from two-factor authentication.")
                },
                onShowMessage = onShowMessage,
                onBack = {
                    if (effectivePhone.isNullOrBlank()) {
                        phoneEnabled = false
                        TwoFactorAuthStorage.setPhoneEnabled(context, false)
                    }
                    subPage = TwoFactorSubPage.MAIN
                },
                modifier = modifier
            )
            return
        }

        TwoFactorSubPage.PASSKEY -> {
            TwoFactorPasskeySubPage(
                passkeys = passkeys,
                onPasskeysChanged = { updated ->
                    passkeys = updated
                    syncOverallEnabled()
                },
                onShowMessage = onShowMessage,
                onBack = { subPage = TwoFactorSubPage.MAIN },
                modifier = modifier
            )
            return
        }

        TwoFactorSubPage.GOOGLE_AUTH -> {
            TwoFactorGoogleAuthPage(
                accountLabel = effectiveEmail ?: googleEmail ?: "Ticket Memories",
                isAlreadyEnabled = totpEnabled,
                onTotpChanged = { enabled ->
                    totpEnabled = enabled
                    syncOverallEnabled()
                },
                onShowMessage = onShowMessage,
                onBack = { subPage = TwoFactorSubPage.MAIN },
                modifier = modifier
            )
            return
        }

        TwoFactorSubPage.MAIN -> Unit
    }

    BackHandler(onBack = onBack)

    val isEmailActive = emailEnabled && !effectiveEmail.isNullOrBlank()
    val anyMethodEnabled = isEmailActive ||
        (phoneEnabled && !effectivePhone.isNullOrBlank()) ||
        passkeys.isNotEmpty() ||
        totpEnabled

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("two_factor_auth_screen")
    ) {
        SecurityTopBar(
            title = "Two-factor authentication",
            backTestTag = "tfa_back_button",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 6.dp, bottom = 120.dp)
        ) {
            item {
                Text(
                    text = "Choose how you want to verify your account and receive security notifications.",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 14.5.sp,
                        lineHeight = 20.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                )
            }

            item {
                TwoFactorMethodRow(
                    title = "Email",
                    subtitle = effectiveEmail?.takeIf { it.isNotBlank() }
                        ?: "Add an email for codes & alerts",
                    isActive = isEmailActive,
                    testTag = "tfa_email_row",
                    onClick = { subPage = TwoFactorSubPage.EMAIL }
                )
            }

            item {
                TwoFactorMethodRow(
                    title = "Phone number",
                    subtitle = effectivePhone?.takeIf { it.isNotBlank() }
                        ?: "Add a number for SMS codes & alerts",
                    isActive = phoneEnabled && !effectivePhone.isNullOrBlank(),
                    testTag = "tfa_phone_row",
                    onClick = { subPage = TwoFactorSubPage.PHONE }
                )
            }

            item {
                TwoFactorMethodRow(
                    title = "Passkey",
                    subtitle = when (passkeys.size) {
                        0 -> "Use fingerprint, face, or screen lock"
                        1 -> "1 passkey added"
                        else -> "${passkeys.size} passkeys added"
                    },
                    isActive = passkeys.isNotEmpty(),
                    testTag = "tfa_passkey_row",
                    onClick = { subPage = TwoFactorSubPage.PASSKEY }
                )
            }

            item {
                TwoFactorMethodRow(
                    title = "Google Authenticator",
                    subtitle = if (totpEnabled) {
                        "6-digit app codes"
                    } else {
                        "Set up step by step with QR code or key"
                    },
                    isActive = totpEnabled,
                    testTag = "tfa_google_auth_row",
                    onClick = { subPage = TwoFactorSubPage.GOOGLE_AUTH }
                )
            }

            if (anyMethodEnabled) {
                item {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                    )
                    TextButton(
                        onClick = { showDisableAllDialog = true },
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .testTag("tfa_turn_off_all_button")
                    ) {
                        Text(
                            text = "Turn off two-factor authentication",
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }

    if (showDisableAllDialog) {
        AlertDialog(
            onDismissRequest = { showDisableAllDialog = false },
            title = { Text("Turn off 2FA?", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Text(
                    text = "This turns off email, phone, and Google Authenticator verification checks on this device. Saved contact details remain intact unless you remove them.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        TwoFactorAuthStorage.setEmailEnabled(context, false)
                        TwoFactorAuthStorage.setPhoneEnabled(context, false)
                        TwoFactorAuthStorage.disableTotp(context)
                        emailEnabled = false
                        phoneEnabled = false
                        totpEnabled = false
                        showDisableAllDialog = false
                        onStateChanged(false)
                        onShowMessage("Two-Factor Off | Extra verification checks disabled.")
                    }
                ) { Text("Turn off", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDisableAllDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun TwoFactorMethodRow(
    title: String,
    subtitle: String,
    isActive: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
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
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (isActive) {
            Spacer(Modifier.width(10.dp))
            Surface(
                shape = CircleShape,
                color = Color(0xFFDDEDE5)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .background(Color(0xFF1E6B47), CircleShape)
                    )
                    Text(
                        text = "Active",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = Color(0xFF1E6B47)
                    )
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun TwoFactorEmailSubPage(
    confirmedEmail: String?,
    emailEnabled: Boolean,
    onToggleEnabled: (Boolean) -> Unit,
    onEmailVerifiedInline: (String) -> Unit,
    onAddOrChangeEmail: () -> Unit,
    onRemoveEmail: () -> Unit,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    var showRemoveConfirm by remember { mutableStateOf(false) }
    var emailInput by remember(confirmedEmail) { mutableStateOf(confirmedEmail.orEmpty()) }
    var awaitingOtp by remember { mutableStateOf(false) }
    var otpInput by remember { mutableStateOf("") }
    var otpError by remember { mutableStateOf<String?>(null) }

    val trimmed = emailInput.trim()
    val isValidFormat = trimmed.isNotEmpty() && Patterns.EMAIL_ADDRESS.matcher(trimmed).matches()

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("tfa_email_page")
    ) {
        SecurityTopBar(
            title = "Email",
            backTestTag = "tfa_email_back_button",
            onBack = {
                if (awaitingOtp) {
                    awaitingOtp = false
                    otpInput = ""
                    otpError = null
                } else {
                    onBack()
                }
            }
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Receive 2FA verification codes and account security notifications by email.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        awaitingOtp = false
                        otpInput = ""
                        otpError = null
                        onToggleEnabled(!emailEnabled)
                    }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Email notifications & codes",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 16.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = if (confirmedEmail.isNullOrBlank()) {
                            if (emailEnabled) "Enter your email below to verify" else "Turn on to add your email address"
                        } else if (emailEnabled) {
                            confirmedEmail
                        } else {
                            "Off"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(12.dp))
                Switch(
                    checked = emailEnabled,
                    onCheckedChange = { checked ->
                        awaitingOtp = false
                        otpInput = ""
                        otpError = null
                        onToggleEnabled(checked)
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.testTag("tfa_email_switch")
                )
            }

            if (emailEnabled) {
                if (!confirmedEmail.isNullOrBlank()) {
                    OutlinedTextField(
                        value = confirmedEmail,
                        onValueChange = {},
                        readOnly = true,
                        enabled = false,
                        label = { Text("Email address") },
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            disabledBorderColor = Color.Transparent,
                            disabledTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    ConfirmedGreenBadge()

                    Button(
                        onClick = onAddOrChangeEmail,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("tfa_email_change_button")
                    ) {
                        Text("Change email", fontWeight = FontWeight.SemiBold)
                    }

                    OutlinedButton(
                        onClick = { showRemoveConfirm = true },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("tfa_email_remove_button")
                    ) {
                        Text("Remove email", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Medium)
                    }
                } else if (!awaitingOtp) {
                    UniformOutlinedTextField(
                        value = emailInput,
                        onValueChange = { emailInput = it },
                        label = { Text("Email address") },
                        placeholder = { Text("Enter your email") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tfa_email_inline_input")
                    )

                    if (trimmed.isNotEmpty() && !isValidFormat) {
                        Text(
                            text = "Enter a valid email address.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    Button(
                        enabled = isValidFormat,
                        onClick = {
                            otpInput = ""
                            otpError = null
                            awaitingOtp = true
                            onShowMessage("Code Sent | Verification code sent to $trimmed.")
                        },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("tfa_email_inline_confirm_button")
                    ) {
                        Text("Confirm email address", fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    Text(
                        text = "Enter the 6-digit verification code sent to $trimmed.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    UniformOutlinedTextField(
                        value = otpInput,
                        onValueChange = { value ->
                            otpInput = value.filter { it.isDigit() }.take(6)
                            otpError = null
                        },
                        label = { Text("6-digit verification code") },
                        singleLine = true,
                        isError = otpError != null,
                        supportingText = otpError?.let { msg -> { Text(msg) } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tfa_email_inline_otp_input")
                    )

                    Button(
                        enabled = otpInput.length == 6,
                        onClick = {
                            if (otpInput == MASTER_VERIFICATION_OTP) {
                                awaitingOtp = false
                                otpInput = ""
                                otpError = null
                                onEmailVerifiedInline(trimmed)
                            } else {
                                otpError = "Invalid verification code. Please try again."
                            }
                        },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("tfa_email_inline_verify_button")
                    ) {
                        Text("Verify email", fontWeight = FontWeight.SemiBold)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TextButton(
                            onClick = {
                                awaitingOtp = false
                                otpInput = ""
                                otpError = null
                            }
                        ) { Text("Change email") }

                        TextButton(
                            onClick = {
                                otpInput = ""
                                otpError = null
                                onShowMessage("Code Resent | New verification code sent to $trimmed.")
                            }
                        ) { Text("Resend code") }
                    }
                }
            }
        }
    }

    if (showRemoveConfirm) {
        AlertDialog(
            onDismissRequest = { showRemoveConfirm = false },
            title = { Text("Remove email?", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Text(
                    text = "Removing $confirmedEmail will turn off email two-factor codes and notifications.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRemoveConfirm = false
                        onRemoveEmail()
                    }
                ) { Text("Remove", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showRemoveConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun TwoFactorPhoneSubPage(
    verifiedPhone: VerifiedPhoneData?,
    googleLinkedPhone: String?,
    phoneEnabled: Boolean,
    onToggleEnabled: (Boolean) -> Unit,
    onPhoneVerifiedInline: (VerifiedPhoneData) -> Unit,
    onAddOrChangePhone: () -> Unit,
    onRemovePhone: () -> Unit,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    var showRemoveConfirm by remember { mutableStateOf(false) }
    var showCountryPicker by remember { mutableStateOf(false) }
    var selectedCountry by remember(verifiedPhone) {
        mutableStateOf(
            if (verifiedPhone != null) {
                COMMON_DIAL_CODES.firstOrNull {
                    it.countryName == verifiedPhone.countryName && it.dialCode == verifiedPhone.dialCode
                } ?: DialCodeOption(verifiedPhone.countryName, verifiedPhone.dialCode)
            } else {
                COMMON_DIAL_CODES.first()
            }
        )
    }
    var numberInput by remember(verifiedPhone) { mutableStateOf(verifiedPhone?.nationalNumber.orEmpty()) }
    var awaitingOtp by remember { mutableStateOf(false) }
    var otpInput by remember { mutableStateOf("") }
    var otpError by remember { mutableStateOf<String?>(null) }

    val displayNumber = verifiedPhone?.nationalNumber ?: googleLinkedPhone
    val hasPhone = !displayNumber.isNullOrBlank()
    val fullPhone = verifiedPhone?.fullFormatted ?: googleLinkedPhone.orEmpty()
    val digitsOnly = numberInput.filter { it.isDigit() }
    val canSendCode = digitsOnly.length in 7..15

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("tfa_phone_page")
    ) {
        SecurityTopBar(
            title = "Phone number",
            backTestTag = "tfa_phone_back_button",
            onBack = {
                if (awaitingOtp) {
                    awaitingOtp = false
                    otpInput = ""
                    otpError = null
                } else {
                    onBack()
                }
            }
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Receive 2FA verification codes and security alerts via SMS on your phone number.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        awaitingOtp = false
                        otpInput = ""
                        otpError = null
                        onToggleEnabled(!phoneEnabled)
                    }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Phone notifications & codes",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 16.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = if (!hasPhone) {
                            if (phoneEnabled) "Enter your phone number below to verify" else "Turn on to add your phone number"
                        } else if (phoneEnabled) {
                            fullPhone
                        } else {
                            "Off"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(12.dp))
                Switch(
                    checked = phoneEnabled,
                    onCheckedChange = { checked ->
                        awaitingOtp = false
                        otpInput = ""
                        otpError = null
                        onToggleEnabled(checked)
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.testTag("tfa_phone_switch")
                )
            }

            if (phoneEnabled) {
                if (hasPhone) {
                    val countryDisplay = verifiedPhone?.countryDisplay ?: "Linked via Google"
                    OutlinedTextField(
                        value = countryDisplay,
                        onValueChange = {},
                        readOnly = true,
                        enabled = false,
                        label = { Text("Country code") },
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            disabledBorderColor = Color.Transparent,
                            disabledTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = displayNumber.orEmpty(),
                        onValueChange = {},
                        readOnly = true,
                        enabled = false,
                        label = { Text("Phone number") },
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            disabledBorderColor = Color.Transparent,
                            disabledTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    ConfirmedGreenBadge()

                    Button(
                        onClick = onAddOrChangePhone,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("tfa_phone_change_button")
                    ) {
                        Text("Change number", fontWeight = FontWeight.SemiBold)
                    }

                    OutlinedButton(
                        onClick = { showRemoveConfirm = true },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("tfa_phone_remove_button")
                    ) {
                        Text("Remove number", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Medium)
                    }
                } else if (!awaitingOtp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.Transparent,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .width(114.dp)
                                .height(60.dp)
                                .clickable { showCountryPicker = true }
                                .testTag("tfa_phone_country_picker_button")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = "Country",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = selectedCountry.dialCode,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    Icon(
                                        imageVector = Icons.Filled.KeyboardArrowDown,
                                        contentDescription = "Choose country code",
                                        tint = MaterialTheme.colorScheme.onBackground,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        UniformOutlinedTextField(
                            value = numberInput,
                            onValueChange = { raw ->
                                numberInput = raw.filter { it.isDigit() }.take(15)
                            },
                            label = { Text("Phone number") },
                            placeholder = { Text("Enter number") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tfa_phone_inline_input")
                        )
                    }

                    Button(
                        enabled = canSendCode,
                        onClick = {
                            otpInput = ""
                            otpError = null
                            awaitingOtp = true
                            onShowMessage("Code Sent | Verification code sent to ${selectedCountry.dialCode} $digitsOnly.")
                        },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("tfa_phone_inline_send_code_button")
                    ) {
                        Text("Send code", fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    Text(
                        text = "Enter the 6-digit verification code sent to ${selectedCountry.dialCode} $digitsOnly.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    UniformOutlinedTextField(
                        value = otpInput,
                        onValueChange = { value ->
                            otpInput = value.filter { it.isDigit() }.take(6)
                            otpError = null
                        },
                        label = { Text("6-digit verification code") },
                        singleLine = true,
                        isError = otpError != null,
                        supportingText = otpError?.let { msg -> { Text(msg) } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tfa_phone_inline_otp_input")
                    )

                    Button(
                        enabled = otpInput.length == 6,
                        onClick = {
                            if (otpInput == MASTER_VERIFICATION_OTP) {
                                awaitingOtp = false
                                otpInput = ""
                                otpError = null
                                onPhoneVerifiedInline(
                                    VerifiedPhoneData(
                                        countryName = selectedCountry.countryName,
                                        dialCode = selectedCountry.dialCode,
                                        nationalNumber = digitsOnly
                                    )
                                )
                            } else {
                                otpError = "Invalid verification code. Please try again."
                            }
                        },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("tfa_phone_inline_verify_button")
                    ) {
                        Text("Verify number", fontWeight = FontWeight.SemiBold)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TextButton(
                            onClick = {
                                awaitingOtp = false
                                otpInput = ""
                                otpError = null
                            }
                        ) { Text("Change number") }

                        TextButton(
                            onClick = {
                                otpInput = ""
                                otpError = null
                                onShowMessage("Code Resent | New verification code sent to ${selectedCountry.dialCode} $digitsOnly.")
                            }
                        ) { Text("Resend code") }
                    }
                }
            }
        }
    }

    if (showCountryPicker) {
        AlertDialog(
            onDismissRequest = { showCountryPicker = false },
            title = { Text("Select country code", style = MaterialTheme.typography.headlineSmall) },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                ) {
                    items(COMMON_DIAL_CODES) { option ->
                        val isSelected = option.countryName == selectedCountry.countryName &&
                            option.dialCode == selectedCountry.dialCode
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable {
                                    selectedCountry = option
                                    showCountryPicker = false
                                }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${option.countryName} (${option.dialCode})",
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                ),
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = "Selected",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCountryPicker = false }) { Text("Close") }
            }
        )
    }

    if (showRemoveConfirm) {
        AlertDialog(
            onDismissRequest = { showRemoveConfirm = false },
            title = { Text("Remove phone number?", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Text(
                    text = "Removing $fullPhone will turn off phone two-factor codes and notifications.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRemoveConfirm = false
                        onRemovePhone()
                    }
                ) { Text("Remove", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showRemoveConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun TwoFactorPasskeySubPage(
    passkeys: List<SavedPasskey>,
    onPasskeysChanged: (List<SavedPasskey>) -> Unit,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var passkeyToDelete by remember { mutableStateOf<SavedPasskey?>(null) }

    fun createPasskeyNow(label: String) {
        val result = TwoFactorAuthStorage.createDevicePasskey(context, label)
        result.onSuccess { entry ->
            val updated = TwoFactorAuthStorage.getPasskeys(context)
            onPasskeysChanged(updated)
            onShowMessage("Passkey Added | '${entry.name}' is now saved on this device.")
        }.onFailure { err ->
            onShowMessage("Passkey Error | ${err.localizedMessage ?: "Could not create device passkey."}")
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("tfa_passkey_page")
    ) {
        SecurityTopBar(
            title = "Passkey",
            backTestTag = "tfa_passkey_back_button",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "Passkeys let you verify securely using your device's fingerprint, face, or screen lock. Private keys stay inside this phone's Android Keystore.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            item {
                Spacer(Modifier.height(2.dp))
                Button(
                    onClick = {
                        val deviceLabel = resolveDevicePasskeyName(context)
                        val activity = MemoriesLockHelper.findFragmentActivity(context)
                        if (activity != null && MemoriesLockHelper.canUseDeviceUnlock(context)) {
                            MemoriesLockHelper.launchDeviceUnlockPrompt(
                                activity = activity,
                                title = "Create Passkey",
                                subtitle = "Verify your identity to register '$deviceLabel'",
                                onSuccess = { createPasskeyNow(deviceLabel) },
                                onError = { msg -> onShowMessage(msg) }
                            )
                        } else {
                            createPasskeyNow(deviceLabel)
                        }
                    },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("tfa_add_passkey_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Fingerprint,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Add a passkey", fontWeight = FontWeight.SemiBold)
                }
            }

            if (passkeys.isEmpty()) {
                item {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "No passkeys added yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                item {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Your passkeys",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                items(passkeys, key = { it.id }) { pk ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Fingerprint,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = pk.name,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "${pk.deviceModel} · Added ${pk.formattedCreatedDate()}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Key ID: ${pk.publicKeyFingerprint}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                            )
                        }
                        IconButton(
                            onClick = { passkeyToDelete = pk },
                            modifier = Modifier.testTag("tfa_remove_passkey_${pk.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Remove passkey",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                }
            }
        }
    }

    passkeyToDelete?.let { pk ->
        AlertDialog(
            onDismissRequest = { passkeyToDelete = null },
            title = { Text("Remove passkey?", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Text(
                    text = "Remove '${pk.name}' from this device? You can add a new passkey anytime.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        TwoFactorAuthStorage.removePasskey(context, pk.id)
                        onPasskeysChanged(TwoFactorAuthStorage.getPasskeys(context))
                        passkeyToDelete = null
                        onShowMessage("Passkey Removed | '${pk.name}' has been deleted.")
                    }
                ) { Text("Remove", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { passkeyToDelete = null }) { Text("Cancel") }
            }
        )
    }
}

private fun resolveDevicePasskeyName(context: Context): String {
    val globalName = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N_MR1) {
            Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME)
        } else {
            null
        }
    }.getOrNull()?.trim()
    if (!globalName.isNullOrBlank()) return globalName.take(60)

    val brand = Build.MANUFACTURER?.trim().orEmpty()
    val model = Build.MODEL?.trim().orEmpty()
    val combined = when {
        model.startsWith(brand, ignoreCase = true) -> model
        brand.isNotBlank() && model.isNotBlank() -> "$brand $model"
        else -> model.ifBlank { "Android device" }
    }
    return combined.replaceFirstChar { it.uppercase() }.take(60)
}
