package com.example.ui.screens

import android.content.Context
import android.util.Patterns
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.example.ui.components.ModernBackIcon
import com.example.ui.components.UniformOutlinedTextField
import com.example.ui.security.MemoriesLockHelper
import com.example.ui.security.PasswordRequirementStatus

internal const val MASTER_VERIFICATION_OTP = "123456"

internal data class VerifiedPhoneData(
    val countryName: String,
    val dialCode: String,
    val nationalNumber: String
) {
    val fullFormatted: String get() = "$dialCode$nationalNumber"
    val countryDisplay: String get() = "$countryName ($dialCode)"
}

internal object AccountContactStorage {
    private const val PREFS_NAME = "tm_account_contacts"
    private const val KEY_VERIFIED_EMAIL = "verified_email"
    private const val KEY_PHONE_COUNTRY = "phone_country_name"
    private const val KEY_PHONE_DIAL = "phone_dial_code"
    private const val KEY_PHONE_NUMBER = "phone_national_number"

    fun getVerifiedEmail(context: Context): String? =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_VERIFIED_EMAIL, null)
            ?.takeIf { it.isNotBlank() }

    fun saveVerifiedEmail(context: Context, email: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_VERIFIED_EMAIL, email.trim())
            .apply()
    }

    fun clearVerifiedEmail(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_VERIFIED_EMAIL)
            .apply()
    }

    fun getVerifiedPhone(context: Context): VerifiedPhoneData? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val number = prefs.getString(KEY_PHONE_NUMBER, null)?.takeIf { it.isNotBlank() } ?: return null
        val country = prefs.getString(KEY_PHONE_COUNTRY, "India").orEmpty().ifBlank { "India" }
        val dial = prefs.getString(KEY_PHONE_DIAL, "+91").orEmpty().ifBlank { "+91" }
        return VerifiedPhoneData(countryName = country, dialCode = dial, nationalNumber = number)
    }

    fun saveVerifiedPhone(context: Context, phone: VerifiedPhoneData) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PHONE_COUNTRY, phone.countryName)
            .putString(KEY_PHONE_DIAL, phone.dialCode)
            .putString(KEY_PHONE_NUMBER, phone.nationalNumber.filter { it.isDigit() })
            .apply()
    }

    fun clearVerifiedPhone(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_PHONE_COUNTRY)
            .remove(KEY_PHONE_DIAL)
            .remove(KEY_PHONE_NUMBER)
            .apply()
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
    }
}

private data class DialCodeOption(
    val countryName: String,
    val dialCode: String
)

private val COMMON_DIAL_CODES = listOf(
    DialCodeOption("India", "+91"),
    DialCodeOption("United States", "+1"),
    DialCodeOption("United Kingdom", "+44"),
    DialCodeOption("Canada", "+1"),
    DialCodeOption("Australia", "+61"),
    DialCodeOption("Germany", "+49"),
    DialCodeOption("France", "+33"),
    DialCodeOption("Japan", "+81"),
    DialCodeOption("South Korea", "+82"),
    DialCodeOption("Singapore", "+65"),
    DialCodeOption("United Arab Emirates", "+971"),
    DialCodeOption("Brazil", "+55"),
    DialCodeOption("Italy", "+39"),
    DialCodeOption("Spain", "+34"),
    DialCodeOption("Netherlands", "+31"),
    DialCodeOption("Indonesia", "+62"),
    DialCodeOption("Malaysia", "+60"),
    DialCodeOption("Philippines", "+63"),
    DialCodeOption("Bangladesh", "+880"),
    DialCodeOption("Nepal", "+977"),
    DialCodeOption("Sri Lanka", "+94"),
    DialCodeOption("Pakistan", "+92"),
    DialCodeOption("South Africa", "+27"),
    DialCodeOption("New Zealand", "+64")
)

@Composable
internal fun EmailAddressPage(
    currentConfirmedEmail: String?,
    onEmailVerified: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var emailInput by remember(currentConfirmedEmail) { mutableStateOf(currentConfirmedEmail.orEmpty()) }
    var awaitingOtp by remember { mutableStateOf(false) }
    var otpInput by remember { mutableStateOf("") }
    var otpError by remember { mutableStateOf<String?>(null) }

    val trimmed = emailInput.trim()
    val isValidFormat = trimmed.isNotEmpty() && Patterns.EMAIL_ADDRESS.matcher(trimmed).matches()
    val isAlreadyConfirmed = !currentConfirmedEmail.isNullOrBlank() &&
        trimmed.equals(currentConfirmedEmail.trim(), ignoreCase = true)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("email_address_page")
    ) {
        SubPageTopBar(
            title = "Email address",
            backTestTag = "email_page_back_button",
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!awaitingOtp) {
                UniformOutlinedTextField(
                    value = emailInput,
                    onValueChange = { emailInput = it },
                    label = { Text("Email address") },
                    singleLine = true,
                    enabled = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("email_address_input")
                )

                if (isAlreadyConfirmed) {
                    ConfirmedGreenBadge()
                } else if (trimmed.isNotEmpty() && !isValidFormat) {
                    Text(
                        text = "Enter a valid email address.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Spacer(Modifier.height(2.dp))

                Button(
                    enabled = isValidFormat && !isAlreadyConfirmed,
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
                        .testTag("email_confirm_button")
                ) {
                    Text(
                        text = "Confirm email address",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }
            } else {
                Text(
                    text = "Verify your email",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onBackground
                )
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
                        .testTag("email_otp_input")
                )

                Button(
                    enabled = otpInput.length == 6,
                    onClick = {
                        if (otpInput == MASTER_VERIFICATION_OTP) {
                            awaitingOtp = false
                            otpInput = ""
                            otpError = null
                            onEmailVerified(trimmed)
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
                        .testTag("email_otp_verify_button")
                ) {
                    Text(
                        text = "Verify email",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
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

@Composable
internal fun PasswordRequirementsChecklist(
    status: PasswordRequirementStatus,
    modifier: Modifier = Modifier
) {
    val metColor = Color(0xFF2E7D32)
    val unmetColor = MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "Password requirements",
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = MaterialTheme.colorScheme.onBackground
        )
        PasswordRuleRow(label = "At least 8 characters", met = status.hasMinLength, metColor = metColor, unmetColor = unmetColor)
        PasswordRuleRow(label = "At least 1 uppercase letter (A–Z)", met = status.hasUppercase, metColor = metColor, unmetColor = unmetColor)
        PasswordRuleRow(label = "At least 1 number (0–9)", met = status.hasNumber, metColor = metColor, unmetColor = unmetColor)
        PasswordRuleRow(label = "At least 1 special character (!@#$%...)", met = status.hasSpecialChar, metColor = metColor, unmetColor = unmetColor)
    }
}

@Composable
private fun PasswordRuleRow(
    label: String,
    met: Boolean,
    metColor: Color,
    unmetColor: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = if (met) Icons.Filled.CheckCircle else Icons.Outlined.Lock,
            contentDescription = if (met) "Requirement met" else "Requirement not met",
            tint = if (met) metColor else unmetColor.copy(alpha = 0.7f),
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 13.sp,
                fontWeight = if (met) FontWeight.Medium else FontWeight.Normal
            ),
            color = if (met) metColor else unmetColor
        )
    }
}

@Composable
internal fun PasswordPage(
    hasExistingPin: Boolean,
    onSavePin: (String) -> Unit,
    onRemovePin: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var passwordInput by remember { mutableStateOf("") }
    var confirmPasswordInput by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var confirmVisible by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val requirementStatus = remember(passwordInput) {
        MemoriesLockHelper.evaluatePassword(passwordInput)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("password_page")
    ) {
        // Top bar: < | centered "Password" | right pill "Done"
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .testTag("password_page_back_button")
            ) {
                ModernBackIcon(
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }

            Text(
                text = "Password",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.align(Alignment.Center)
            )

            Button(
                onClick = {
                    val missingMessage = MemoriesLockHelper.passwordValidationMessage(passwordInput)
                    when {
                        passwordInput.isEmpty() -> {
                            errorText = "Please enter a password. Password must include at least 8 characters, 1 uppercase letter, 1 number, and 1 special character."
                        }
                        missingMessage != null -> {
                            errorText = missingMessage
                        }
                        passwordInput != confirmPasswordInput -> {
                            errorText = "Passwords do not match."
                        }
                        else -> {
                            errorText = null
                            onSavePin(passwordInput)
                            onBack()
                        }
                    }
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (requirementStatus.isValid && passwordInput == confirmPasswordInput) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    contentColor = if (requirementStatus.isValid && passwordInput == confirmPasswordInput) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .height(48.dp)
                    .padding(vertical = 4.dp)
                    .testTag("password_done_button")
            ) {
                Text(
                    text = "Done",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            UniformOutlinedTextField(
                value = passwordInput,
                onValueChange = { raw ->
                    passwordInput = raw.take(128)
                    errorText = null
                },
                label = { Text("New password") },
                placeholder = { Text("Create an app password") },
                singleLine = true,
                isError = errorText != null && !requirementStatus.isValid,
                visualTransformation = if (passwordVisible) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                trailingIcon = {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            imageVector = if (passwordVisible) {
                                Icons.Outlined.VisibilityOff
                            } else {
                                Icons.Outlined.Visibility
                            },
                            contentDescription = if (passwordVisible) "Hide password" else "Show password",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("password_new_input")
            )

            UniformOutlinedTextField(
                value = confirmPasswordInput,
                onValueChange = { raw ->
                    confirmPasswordInput = raw.take(128)
                    errorText = null
                },
                label = { Text("Confirm password") },
                placeholder = { Text("Re-enter your app password") },
                singleLine = true,
                isError = errorText != null && requirementStatus.isValid && passwordInput != confirmPasswordInput,
                visualTransformation = if (confirmVisible) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                trailingIcon = {
                    IconButton(onClick = { confirmVisible = !confirmVisible }) {
                        Icon(
                            imageVector = if (confirmVisible) {
                                Icons.Outlined.VisibilityOff
                            } else {
                                Icons.Outlined.Visibility
                            },
                            contentDescription = if (confirmVisible) "Hide confirm password" else "Show confirm password",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("password_confirm_input")
            )

            if (errorText != null) {
                Text(
                    text = errorText.orEmpty(),
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag("password_error_text")
                )
            }

            PasswordRequirementsChecklist(
                status = requirementStatus,
                modifier = Modifier.padding(top = 4.dp)
            )

            Text(
                text = if (hasExistingPin) {
                    "Enter a new app password to update your app lock, then tap Done."
                } else {
                    "Create an app password to protect your saved Memories tab, then tap Done."
                },
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (hasExistingPin) {
                TextButton(
                    onClick = {
                        onRemovePin()
                        onBack()
                    },
                    modifier = Modifier.testTag("password_remove_pin_button")
                ) {
                    Text("Remove app password", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Suppress("DEPRECATION")
@Composable
internal fun PhoneNumberPage(
    verifiedPhone: VerifiedPhoneData?,
    googleLinkedPhone: String?,
    onPhoneVerified: (VerifiedPhoneData) -> Unit,
    onDeletePhone: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var selectedCountry by remember { mutableStateOf(COMMON_DIAL_CODES.first()) }
    var numberInput by remember { mutableStateOf("") }
    var showCountryPicker by remember { mutableStateOf(false) }
    var awaitingOtp by remember { mutableStateOf(false) }
    var otpInput by remember { mutableStateOf("") }
    var otpError by remember { mutableStateOf<String?>(null) }
    var showMoreInfo by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val activeConfirmedNumber = verifiedPhone?.nationalNumber ?: googleLinkedPhone
    val isConfirmed = !activeConfirmedNumber.isNullOrBlank()
    val digitsOnly = numberInput.filter { it.isDigit() }
    val canSendCode = digitsOnly.length >= 7

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("phone_number_page")
    ) {
        SubPageTopBar(
            title = "Phone number",
            backTestTag = "phone_page_back_button",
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
            if (isConfirmed && !awaitingOtp) {
                // Confirmed state (matching screenshot 214156)
                PhoneSubtitleWithMore(onMoreClick = { showMoreInfo = true })

                val countryDisplay = verifiedPhone?.countryDisplay ?: "Linked via Google"
                val displayNumber = verifiedPhone?.nationalNumber ?: googleLinkedPhone.orEmpty()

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
                    value = displayNumber,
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

                Spacer(Modifier.height(4.dp))

                Button(
                    onClick = { showDeleteConfirm = true },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onBackground
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("phone_delete_number_button")
                ) {
                    Text(
                        text = "Delete number",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }
            } else if (!awaitingOtp) {
                // Add your number state (matching screenshot 213935)
                Text(
                    text = "Add your number",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onBackground
                )

                PhoneSubtitleWithMore(onMoreClick = { showMoreInfo = true })

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Country dial code box
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.Transparent,
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .width(114.dp)
                            .height(60.dp)
                            .clickable { showCountryPicker = true }
                            .testTag("phone_country_picker_button")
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
                            .testTag("phone_number_input")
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
                        .testTag("phone_send_code_button")
                ) {
                    Text(
                        text = "Send code",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Your phone number won't be shown on your profile",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                val muted = MaterialTheme.colorScheme.onSurfaceVariant
                val linkColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f)
                val policyAnnotated = remember(muted, linkColor) {
                    buildAnnotatedString {
                        withStyle(SpanStyle(color = muted, fontSize = 12.5.sp)) {
                            append("We'll handle your information according to our ")
                        }
                        pushStringAnnotation(tag = "privacy", annotation = "privacy")
                        withStyle(
                            SpanStyle(
                                color = linkColor,
                                fontSize = 12.5.sp,
                                textDecoration = TextDecoration.Underline,
                                fontWeight = FontWeight.Medium
                            )
                        ) {
                            append("Privacy Policy")
                        }
                        pop()
                        withStyle(SpanStyle(color = muted, fontSize = 12.5.sp)) {
                            append(". When you enter your phone number, we'll verify it using a 6-digit code.")
                        }
                    }
                }
                ClickableText(
                    text = policyAnnotated,
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                    onClick = { offset ->
                        policyAnnotated.getStringAnnotations(tag = "privacy", start = offset, end = offset)
                            .firstOrNull()?.let { onOpenPrivacyPolicy() }
                    }
                )
            } else {
                // OTP verification step
                Text(
                    text = "Enter verification code",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Enter the 6-digit code sent to ${selectedCountry.dialCode} $digitsOnly.",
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
                        .testTag("phone_otp_input")
                )

                Button(
                    enabled = otpInput.length == 6,
                    onClick = {
                        if (otpInput == MASTER_VERIFICATION_OTP) {
                            awaitingOtp = false
                            otpInput = ""
                            otpError = null
                            onPhoneVerified(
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
                        .testTag("phone_otp_verify_button")
                ) {
                    Text(
                        text = "Verify number",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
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

    if (showMoreInfo) {
        AlertDialog(
            onDismissRequest = { showMoreInfo = false },
            title = { Text("Why verify your number?", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Text(
                    text = "Your phone number helps confirm your identity inside Ticket Memories and is never displayed publicly on your profile or shared with other users.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(onClick = { showMoreInfo = false }) { Text("Got it") }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete phone number?", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Text(
                    text = "This removes your verified phone number from Ticket Memories on this device. You can add and verify a new number anytime.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        numberInput = ""
                        onDeletePhone()
                    }
                ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
internal fun DeactivateAccountFullPage(
    displayName: String,
    userEmail: String?,
    userPhotoUrl: String?,
    isSignedIn: Boolean,
    onContinueDeactivate: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onClose)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("deactivate_account_full_page")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 10.dp)
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .testTag("deactivate_account_close_button")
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
                text = "Deactivate your account",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 38.sp
                ),
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(16.dp))

            Text(
                text = "Deactivating your account means you will be signed out on this device and your profile will be hidden until you log back in.",
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 16.sp,
                    lineHeight = 23.sp
                ),
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.88f),
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(28.dp))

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
                    buildAnnotatedString {
                        append("You can reactivate your account at any time. If you want to use Ticket Memories again, just log in with ")
                        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
                            append(userEmail)
                        }
                    }
                } else {
                    buildAnnotatedString {
                        append("You can sign back in with your Google account at any time to pick up where you left off.")
                    }
                },
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 16.sp,
                    lineHeight = 23.sp
                ),
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.88f),
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(28.dp))

            Button(
                onClick = onContinueDeactivate,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF4F4F4E),
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("deactivate_account_continue_button")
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
private fun SubPageTopBar(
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

@Composable
internal fun ConfirmedGreenBadge() {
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

@Suppress("DEPRECATION")
@Composable
private fun PhoneSubtitleWithMore(onMoreClick: () -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val linkColor = MaterialTheme.colorScheme.onBackground
    val annotated = remember(muted, linkColor) {
        buildAnnotatedString {
            withStyle(SpanStyle(color = muted, fontSize = 15.sp)) {
                append("We'll use your number to verify your identity, keep your account safe, and ")
            }
            pushStringAnnotation(tag = "more", annotation = "more")
            withStyle(
                SpanStyle(
                    color = linkColor,
                    fontSize = 15.sp,
                    textDecoration = TextDecoration.Underline,
                    fontWeight = FontWeight.Medium
                )
            ) {
                append("more")
            }
            pop()
            withStyle(SpanStyle(color = muted, fontSize = 15.sp)) {
                append(".")
            }
        }
    }
    ClickableText(
        text = annotated,
        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
        onClick = { offset ->
            annotated.getStringAnnotations(tag = "more", start = offset, end = offset)
                .firstOrNull()?.let { onMoreClick() }
        }
    )
}
