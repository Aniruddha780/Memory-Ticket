package com.example.ui.screens

import android.app.DatePickerDialog
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.ModernBackIcon
import com.example.ui.components.UniformOutlinedTextField
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private enum class PersonalInfoSubPage {
    MAIN,
    DATE_OF_BIRTH,
    GENDER,
    COUNTRY_REGION
}

/**
 * Private on-device storage for the user's personal information settings
 * (date of birth, gender, and country/region).
 */
internal data class PersonalInfoData(
    val dateOfBirthMillis: Long? = null,
    val gender: String = "",
    val countryCode: String = defaultCountryCode()
) {
    val formattedDateOfBirth: String
        get() = dateOfBirthMillis?.let { millis ->
            SimpleDateFormat("d MMM yyyy", Locale.ENGLISH).format(millis)
        } ?: "Add"

    val formattedGender: String
        get() = gender.trim().ifBlank { "Add" }

    val countryDisplayName: String
        get() = Locale("", countryCode)
            .getDisplayCountry(Locale.ENGLISH)
            .ifBlank { countryCode }
}

private fun defaultCountryCode(): String {
    return Locale.getDefault().country.uppercase(Locale.ROOT).ifBlank { "IN" }
}

internal object PersonalInfoStorage {
    private const val PREFS_NAME = "tm_personal_info"
    private const val KEY_DOB_MILLIS = "date_of_birth_millis"
    private const val KEY_GENDER = "gender"
    private const val KEY_COUNTRY_CODE = "country_code"

    fun load(context: Context): PersonalInfoData {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val hasDob = prefs.contains(KEY_DOB_MILLIS)
        val dobMillis = if (hasDob) prefs.getLong(KEY_DOB_MILLIS, 0L).takeIf { it != 0L } else null
        val gender = prefs.getString(KEY_GENDER, "").orEmpty()
        val country = prefs.getString(KEY_COUNTRY_CODE, null)
            ?.takeIf { it.isNotBlank() }
            ?: defaultCountryCode()
        return PersonalInfoData(
            dateOfBirthMillis = dobMillis,
            gender = gender,
            countryCode = country.uppercase(Locale.ROOT)
        )
    }

    fun saveDateOfBirth(context: Context, millis: Long) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_DOB_MILLIS, millis)
            .apply()
    }

    fun saveGender(context: Context, gender: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_GENDER, gender.trim())
            .apply()
    }

    fun saveCountryCode(context: Context, countryCode: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_COUNTRY_CODE, countryCode.uppercase(Locale.ROOT))
            .apply()
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
    }

    fun isBirthdayToday(millis: Long): Boolean {
        val today = Calendar.getInstance()
        val dob = Calendar.getInstance().apply { timeInMillis = millis }
        return today.get(Calendar.MONTH) == dob.get(Calendar.MONTH) &&
            today.get(Calendar.DAY_OF_MONTH) == dob.get(Calendar.DAY_OF_MONTH)
    }
}

private data class CountryOption(
    val isoCode: String,
    val englishName: String,
    val nativeName: String
)

private fun buildCountryList(): List<CountryOption> {
    val nativeLocaleByCountry = HashMap<String, Locale>()
    Locale.getAvailableLocales().forEach { loc ->
        val c = loc.country
        if (c.length == 2 && loc.language.isNotBlank()) {
            val existing = nativeLocaleByCountry[c]
            // Prefer non-English native locale when available so native script shows cleanly.
            if (existing == null || (existing.language == "en" && loc.language != "en")) {
                nativeLocaleByCountry[c] = loc
            }
        }
    }

    return Locale.getISOCountries()
        .mapNotNull { code ->
            val english = Locale("", code).getDisplayCountry(Locale.ENGLISH).trim()
            if (english.isBlank() || english.equals(code, ignoreCase = true)) {
                null
            } else {
                val nativeLoc = nativeLocaleByCountry[code]
                val native = if (nativeLoc != null && nativeLoc.language != "en") {
                    Locale("", code).getDisplayCountry(nativeLoc).trim()
                } else {
                    ""
                }
                CountryOption(
                    isoCode = code.uppercase(Locale.ROOT),
                    englishName = english,
                    nativeName = if (native.isNotBlank() && !native.equals(english, ignoreCase = true)) native else ""
                )
            }
        }
        .sortedBy { it.englishName.lowercase(Locale.ENGLISH) }
}

private fun formatDeviceLanguageLabel(): String {
    val locale = Locale.getDefault()
    val language = locale.getDisplayLanguage(locale).replaceFirstChar {
        if (it.isLowerCase()) it.titlecase(locale) else it.toString()
    }.ifBlank { "English" }
    val country = locale.country.uppercase(Locale.ROOT)
    return if (country.isNotBlank()) "$language ($country)" else language
}

/**
 * Full-page flat text-only "Personal information" screen matching "Your account" and
 * "Account management" — zero cards, zero borders, warm kraft background.
 */
@Composable
internal fun PersonalInformationScreen(
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var subPage by remember { mutableStateOf(PersonalInfoSubPage.MAIN) }
    var info by remember { mutableStateOf(PersonalInfoStorage.load(context)) }
    val deviceLanguage = remember { formatDeviceLanguageLabel() }

    when (subPage) {
        PersonalInfoSubPage.DATE_OF_BIRTH -> {
            DateOfBirthPage(
                initialMillis = info.dateOfBirthMillis,
                onSave = { millis ->
                    PersonalInfoStorage.saveDateOfBirth(context, millis)
                    info = info.copy(dateOfBirthMillis = millis)
                    val formatted = SimpleDateFormat("d MMM yyyy", Locale.ENGLISH).format(millis)
                    if (PersonalInfoStorage.isBirthdayToday(millis)) {
                        onShowMessage("Happy Birthday | Date of birth updated to $formatted.")
                    } else {
                        onShowMessage("Saved | Date of birth updated to $formatted.")
                    }
                    subPage = PersonalInfoSubPage.MAIN
                },
                onShowMessage = onShowMessage,
                onBack = { subPage = PersonalInfoSubPage.MAIN },
                modifier = modifier
            )
        }

        PersonalInfoSubPage.GENDER -> {
            GenderPage(
                currentGender = info.gender,
                onSave = { selected ->
                    PersonalInfoStorage.saveGender(context, selected)
                    info = info.copy(gender = selected.trim())
                    onShowMessage("Saved | Gender updated to ${selected.trim()}.")
                    subPage = PersonalInfoSubPage.MAIN
                },
                onBack = { subPage = PersonalInfoSubPage.MAIN },
                modifier = modifier
            )
        }

        PersonalInfoSubPage.COUNTRY_REGION -> {
            CountryRegionPage(
                selectedCountryCode = info.countryCode,
                onSelectCountry = { option ->
                    PersonalInfoStorage.saveCountryCode(context, option.isoCode)
                    info = info.copy(countryCode = option.isoCode)
                    onShowMessage("Saved | Country/region set to ${option.englishName}.")
                    subPage = PersonalInfoSubPage.MAIN
                },
                onBack = { subPage = PersonalInfoSubPage.MAIN },
                modifier = modifier
            )
        }

        PersonalInfoSubPage.MAIN -> {
            BackHandler(onBack = onBack)

            Column(
                modifier = modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .testTag("personal_information_screen")
            ) {
                PersonalInfoTopBar(
                    title = "Personal information",
                    backTestTag = "personal_info_back_button",
                    onBack = onBack
                )

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 120.dp)
                ) {
                    item {
                        Text(
                            text = "Edit your basic personal info. This information won't appear in your public profile.",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 15.sp,
                                lineHeight = 21.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 8.dp)
                        )
                    }

                    item {
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = "Your personal information",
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
                        PersonalInfoValueRow(
                            title = "Date of birth",
                            value = info.formattedDateOfBirth,
                            testTag = "personal_info_dob_row",
                            onClick = { subPage = PersonalInfoSubPage.DATE_OF_BIRTH }
                        )
                    }

                    item {
                        PersonalInfoValueRow(
                            title = "Gender",
                            value = info.formattedGender,
                            testTag = "personal_info_gender_row",
                            onClick = { subPage = PersonalInfoSubPage.GENDER }
                        )
                    }

                    item {
                        PersonalInfoValueRow(
                            title = "Country/region",
                            value = info.countryDisplayName,
                            testTag = "personal_info_country_row",
                            onClick = { subPage = PersonalInfoSubPage.COUNTRY_REGION }
                        )
                    }

                    item {
                        PersonalInfoValueRow(
                            title = "Language",
                            value = deviceLanguage,
                            testTag = "personal_info_language_row",
                            onClick = {
                                val opened = runCatching {
                                    context.startActivity(
                                        Intent(Settings.ACTION_LOCALE_SETTINGS)
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }.isSuccess
                                if (!opened) {
                                    onShowMessage("Language | Change your language in your phone settings.")
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DateOfBirthPage(
    initialMillis: Long?,
    onSave: (Long) -> Unit,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    var selectedMillis by remember(initialMillis) { mutableStateOf(initialMillis) }
    val displayText = remember(selectedMillis) {
        selectedMillis?.let { millis ->
            SimpleDateFormat("d MMM yyyy", Locale.ENGLISH).format(millis)
        } ?: "Select date"
    }
    val underlineColor = MaterialTheme.colorScheme.primary

    fun openNativeDatePicker() {
        val calendar = Calendar.getInstance().apply {
            if (selectedMillis != null) {
                timeInMillis = selectedMillis!!
            } else {
                set(2000, Calendar.JANUARY, 1)
            }
        }
        DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                val picked = Calendar.getInstance().apply {
                    set(Calendar.YEAR, year)
                    set(Calendar.MONTH, month)
                    set(Calendar.DAY_OF_MONTH, dayOfMonth)
                    set(Calendar.HOUR_OF_DAY, 12)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                selectedMillis = picked.timeInMillis
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        ).apply {
            datePicker.maxDate = System.currentTimeMillis()
        }.show()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("date_of_birth_screen")
    ) {
        PersonalInfoTopBar(
            title = "Date of birth",
            backTestTag = "dob_back_button",
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(10.dp))

            Text(
                text = "We use your date of birth to keep Ticket Memories safe and mark your special day. We won't share this information without your permission and it won't be visible on your profile.",
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 15.sp,
                    lineHeight = 22.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(34.dp))

            Box(
                modifier = Modifier
                    .clickable(onClick = ::openNativeDatePicker)
                    .padding(horizontal = 8.dp, vertical = 10.dp)
                    .drawBehind {
                        val strokeWidth = 2.dp.toPx()
                        val y = size.height - strokeWidth / 2f
                        drawLine(
                            color = underlineColor,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = strokeWidth
                        )
                    }
                    .testTag("dob_value_picker_button"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = displayText,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (selectedMillis != null) {
                        MaterialTheme.colorScheme.onBackground
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            Spacer(Modifier.height(22.dp))

            Text(
                text = "Use your own date of birth.",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.5.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.weight(1f))

            Button(
                onClick = {
                    val millis = selectedMillis
                    if (millis != null) {
                        onSave(millis)
                    } else {
                        onShowMessage("Select Date | Tap above to choose your date of birth.")
                        openNativeDatePicker()
                    }
                },
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("dob_update_button")
            ) {
                Text(
                    text = "Update",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                )
            }

            Spacer(Modifier.height(120.dp))
        }
    }
}

@Composable
private fun GenderPage(
    currentGender: String,
    onSave: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val isPresetMale = currentGender.equals("Male", ignoreCase = true)
    val isPresetFemale = currentGender.equals("Female", ignoreCase = true)
    val isInitialCustom = currentGender.isNotBlank() && !isPresetMale && !isPresetFemale

    var selectedOption by remember(currentGender) {
        mutableStateOf(
            when {
                isPresetMale -> "Male"
                isPresetFemale -> "Female"
                isInitialCustom -> "Custom"
                else -> ""
            }
        )
    }
    var customInput by remember(currentGender) {
        mutableStateOf(if (isInitialCustom) currentGender else "")
    }
    var customError by remember { mutableStateOf<String?>(null) }

    val options = listOf("Male", "Female", "Custom")

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("gender_screen")
    ) {
        PersonalInfoTopBar(
            title = "Gender",
            backTestTag = "gender_back_button",
            onBack = onBack
        )

        Spacer(Modifier.height(6.dp))

        options.forEach { option ->
            val isSelected = selectedOption == option
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clickable {
                        selectedOption = option
                        customError = null
                        if (option == "Male" || option == "Female") {
                            onSave(option)
                        }
                    }
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .testTag("gender_option_${option.lowercase(Locale.ROOT)}"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(
                    selected = isSelected,
                    onClick = {
                        selectedOption = option
                        customError = null
                        if (option == "Male" || option == "Female") {
                            onSave(option)
                        }
                    },
                    colors = RadioButtonDefaults.colors(
                        selectedColor = MaterialTheme.colorScheme.primary,
                        unselectedColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = option,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
        }

        AnimatedVisibility(visible = selectedOption == "Custom") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                UniformOutlinedTextField(
                    value = customInput,
                    onValueChange = {
                        customInput = it.take(40)
                        customError = null
                    },
                    label = { Text("Enter custom gender") },
                    singleLine = true,
                    isError = customError != null,
                    supportingText = customError?.let { msg -> { Text(msg) } },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gender_custom_input")
                )
                Button(
                    onClick = {
                        val trimmed = customInput.trim()
                        if (trimmed.isEmpty()) {
                            customError = "Please enter a value."
                        } else {
                            onSave(trimmed)
                        }
                    },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("gender_custom_save_button")
                ) {
                    Text(
                        text = "Save",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun CountryRegionPage(
    selectedCountryCode: String,
    onSelectCountry: (CountryOption) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val countries = remember { buildCountryList() }
    val listState = rememberLazyListState()

    LaunchedEffect(selectedCountryCode, countries) {
        val index = countries.indexOfFirst { it.isoCode.equals(selectedCountryCode, ignoreCase = true) }
        if (index > 2) {
            listState.scrollToItem(index - 1)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("country_region_screen")
    ) {
        PersonalInfoTopBar(
            title = "Country/region",
            backTestTag = "country_back_button",
            onBack = onBack
        )

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 4.dp, bottom = 120.dp)
        ) {
            item {
                Text(
                    text = "For your language, we use the language selected in your phone settings.",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 15.sp,
                        lineHeight = 21.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                )
            }

            items(countries, key = { it.isoCode }) { option ->
                val isSelected = option.isoCode.equals(selectedCountryCode, ignoreCase = true)
                val primaryColor = MaterialTheme.colorScheme.primary
                val baseColor = if (isSelected) primaryColor else MaterialTheme.colorScheme.onBackground

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clickable { onSelectCountry(option) }
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                        .testTag("country_option_${option.isoCode.lowercase(Locale.ROOT)}"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = buildAnnotatedString {
                            withStyle(
                                SpanStyle(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 17.sp,
                                    color = baseColor
                                )
                            ) {
                                append(option.englishName)
                            }
                            if (option.nativeName.isNotBlank()) {
                                withStyle(
                                    SpanStyle(
                                        fontWeight = FontWeight.Normal,
                                        fontSize = 15.sp,
                                        color = baseColor.copy(alpha = 0.85f)
                                    )
                                ) {
                                    append(" (${option.nativeName})")
                                }
                            }
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    if (isSelected) {
                        Spacer(Modifier.width(10.dp))
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = "Selected",
                            tint = primaryColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PersonalInfoTopBar(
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
private fun PersonalInfoValueRow(
    title: String,
    value: String,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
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
            modifier = Modifier.padding(end = 12.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.5.sp),
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
            textAlign = TextAlign.End,
            maxLines = 1,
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
}
