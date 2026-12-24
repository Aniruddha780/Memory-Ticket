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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.UserPreferences
import com.example.ui.components.ModernBackIcon
import com.example.ui.security.TwoFactorAuthStorage
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

private enum class AccountManagementSubPage {
    MAIN,
    EMAIL,
    PASSWORD,
    PHONE,
    DEACTIVATE,
    DELETE
}

/**
 * Full-page flat text-only "Account management" screen matching the "Your account" style:
 * no cards, no borders, no leading icons. Excludes "Convert to a business account" and "App theme".
 */
@Composable
internal fun AccountManagementScreen(
    preferences: UserPreferences,
    userEmail: String?,
    userPhotoUrl: String?,
    isSignedIn: Boolean,
    isAuthInProgress: Boolean,
    savedCount: Int,
    onOpenPersonalInfo: () -> Unit,
    onSetMemoriesPin: (String) -> Unit,
    onClearMemoriesLock: () -> Unit,
    onUpdateSoundEffects: (Boolean) -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
    onSignInWithGoogle: () -> Unit,
    onDeactivateAccount: () -> Unit,
    onDeleteAccountAndData: () -> Unit,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val googlePhone = remember(isSignedIn) {
        runCatching { Firebase.auth.currentUser?.phoneNumber?.takeIf { it.isNotBlank() } }.getOrNull()
    }
    var subPage by remember { mutableStateOf(AccountManagementSubPage.MAIN) }
    var verifiedEmail by remember { mutableStateOf(AccountContactStorage.getVerifiedEmail(context)) }
    var verifiedPhone by remember { mutableStateOf(AccountContactStorage.getVerifiedPhone(context)) }

    val effectiveEmail = verifiedEmail?.takeIf { it.isNotBlank() } ?: userEmail
    val isEmailConfirmed = !verifiedEmail.isNullOrBlank() || (isSignedIn && !userEmail.isNullOrBlank())
    val effectivePhoneDisplay = verifiedPhone?.fullFormatted ?: googlePhone
    val isPhoneConfirmed = !effectivePhoneDisplay.isNullOrBlank()

    when (subPage) {
        AccountManagementSubPage.EMAIL -> {
            EmailAddressPage(
                currentConfirmedEmail = effectiveEmail,
                onEmailVerified = { newEmail ->
                    AccountContactStorage.saveVerifiedEmail(context, newEmail)
                    TwoFactorAuthStorage.setEmailRemovedOverride(context, false)
                    verifiedEmail = newEmail
                    onShowMessage("Verified | $newEmail has been confirmed.")
                    subPage = AccountManagementSubPage.MAIN
                },
                onShowMessage = onShowMessage,
                onBack = { subPage = AccountManagementSubPage.MAIN },
                modifier = modifier
            )
            return
        }

        AccountManagementSubPage.PASSWORD -> {
            PasswordPage(
                hasExistingPin = preferences.hasMemoriesPin,
                onSavePin = onSetMemoriesPin,
                onRemovePin = onClearMemoriesLock,
                onBack = { subPage = AccountManagementSubPage.MAIN },
                modifier = modifier
            )
            return
        }

        AccountManagementSubPage.PHONE -> {
            PhoneNumberPage(
                verifiedPhone = verifiedPhone,
                googleLinkedPhone = googlePhone,
                onPhoneVerified = { newPhone ->
                    AccountContactStorage.saveVerifiedPhone(context, newPhone)
                    TwoFactorAuthStorage.setPhoneRemovedOverride(context, false)
                    verifiedPhone = newPhone
                    onShowMessage("Verified | ${newPhone.fullFormatted} has been confirmed.")
                },
                onDeletePhone = {
                    AccountContactStorage.clearVerifiedPhone(context)
                    verifiedPhone = null
                    onShowMessage("Removed | Phone number deleted from your account.")
                },
                onOpenPrivacyPolicy = onOpenPrivacyPolicy,
                onShowMessage = onShowMessage,
                onBack = { subPage = AccountManagementSubPage.MAIN },
                modifier = modifier
            )
            return
        }

        AccountManagementSubPage.DEACTIVATE -> {
            DeactivateAccountFullPage(
                displayName = preferences.displayName,
                userEmail = effectiveEmail,
                userPhotoUrl = userPhotoUrl,
                isSignedIn = isSignedIn,
                onContinueDeactivate = {
                    subPage = AccountManagementSubPage.MAIN
                    onDeactivateAccount()
                },
                onClose = { subPage = AccountManagementSubPage.MAIN },
                modifier = modifier
            )
            return
        }

        AccountManagementSubPage.DELETE -> {
            DeleteAccountFullPage(
                displayName = preferences.displayName,
                userEmail = effectiveEmail,
                userPhotoUrl = userPhotoUrl,
                isSignedIn = isSignedIn,
                savedCount = savedCount,
                onContinueDelete = {
                    PersonalInfoStorage.clear(context)
                    AccountContactStorage.clear(context)
                    TwoFactorAuthStorage.clear(context)
                    subPage = AccountManagementSubPage.MAIN
                    onDeleteAccountAndData()
                },
                onClose = { subPage = AccountManagementSubPage.MAIN },
                modifier = modifier
            )
            return
        }

        AccountManagementSubPage.MAIN -> Unit
    }

    BackHandler(onBack = onBack)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("account_management_screen")
    ) {
        // Minimal top header: < on left, centered "Account management"
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 10.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .testTag("account_management_back_button")
            ) {
                ModernBackIcon(
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }

            Text(
                text = "Account management",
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
            item {
                Text(
                    text = "Make changes to your personal information or account type",
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                )
            }

            // Section: Your account
            item {
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Your account",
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

            // Personal information >
            item {
                FlatAccountRow(
                    title = "Personal information",
                    testTag = "account_personal_info_row",
                    onClick = onOpenPersonalInfo
                )
            }

            // Email address (with Confirmed pill and OTP verification page)
            item {
                FlatAccountValueRow(
                    title = "Email address",
                    value = when {
                        !effectiveEmail.isNullOrBlank() -> effectiveEmail
                        isAuthInProgress -> "Opening Google…"
                        else -> "Add email"
                    },
                    showConfirmedBadge = isEmailConfirmed,
                    testTag = "account_email_row",
                    onClick = { subPage = AccountManagementSubPage.EMAIL }
                )
            }

            // Password -> full-page Password/PIN editor
            item {
                FlatAccountValueRow(
                    title = "Password",
                    value = if (preferences.hasMemoriesPin) "Change password" else "Set password",
                    showConfirmedBadge = false,
                    testTag = "account_password_row",
                    onClick = { subPage = AccountManagementSubPage.PASSWORD }
                )
            }

            // Phone number (Add with OTP or Confirmed with Delete)
            item {
                FlatAccountValueRow(
                    title = "Phone number",
                    value = effectivePhoneDisplay ?: "Add number",
                    showConfirmedBadge = isPhoneConfirmed,
                    testTag = "account_phone_row",
                    onClick = { subPage = AccountManagementSubPage.PHONE }
                )
            }

            // App sounds toggle
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 68.dp)
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "App sounds",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Turn on app sounds from the Ticket Memories app",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.5.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = preferences.soundEffectsEnabled,
                        onCheckedChange = { checked ->
                            onUpdateSoundEffects(checked)
                            if (checked) {
                                com.example.ui.audio.TactileSoundEngine.play(
                                    context,
                                    com.example.ui.audio.TactileSoundEngine.Cue.STAMP_THUD
                                )
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("account_app_sounds_switch")
                    )
                }
            }

            // Section: Deactivation and deletion
            item {
                Spacer(Modifier.height(18.dp))
                Text(
                    text = "Deactivation and deletion",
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

            // Deactivate account
            item {
                FlatAccountSubtitleRow(
                    title = "Deactivate account",
                    subtitle = "Deactivate to temporarily sign out and hide your account",
                    testTag = "account_deactivate_row",
                    onClick = { subPage = AccountManagementSubPage.DEACTIVATE }
                )
            }

            // Delete your data and account
            item {
                FlatAccountSubtitleRow(
                    title = "Delete your data and account",
                    subtitle = "Permanently delete your data and everything associated with your account",
                    testTag = "account_delete_data_row",
                    onClick = { subPage = AccountManagementSubPage.DELETE }
                )
            }
        }
    }
}

@Composable
private fun FlatAccountRow(
    title: String,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .clickable(onClick = onClick)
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
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun FlatAccountValueRow(
    title: String,
    value: String,
    showConfirmedBadge: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 13.dp)
            .testTag(testTag),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(end = 12.dp)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.5.sp),
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
                textAlign = TextAlign.End,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(22.dp)
            )
        }

        if (showConfirmedBadge) {
            ConfirmedPillBadge()
        }
    }
}

@Composable
private fun ConfirmedPillBadge() {
    val bgColor = Color(0xFFDDEDE5)
    val fgColor = Color(0xFF1E6B47)
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bgColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = "Confirmed",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = fgColor
            )
        }
    }
}

@Composable
private fun FlatAccountSubtitleRow(
    title: String,
    subtitle: String,
    testTag: String,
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
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 13.5.sp,
                    lineHeight = 18.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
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
