package com.example.model

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import com.example.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

enum class ExploreCollection(val label: String) {
    ALL("All"),
    TRENDING("Trending"),
    VINTAGE("Vintage"),
    ROMANTIC("Romantic"),
    TRAVEL("Travel"),
    MINIMAL("Minimal"),
    PHOTO_BOOTH("Photo Booth")
}

enum class TicketFontStyle(val label: String) {
    SERIF("Serif"),
    HANDWRITTEN("Handwritten"),
    MONO("Typewriter"),
    SANS("Clean Sans")
}

enum class TicketAlign(val label: String) {
    START("Left"),
    CENTER("Center"),
    END("Right")
}

enum class ExportFormat(val label: String, val extension: String, val mimeType: String) {
    PNG("PNG", "png", "image/png"),
    JPEG("JPEG", "jpg", "image/jpeg"),
    PDF("PDF", "pdf", "application/pdf")
}

enum class AppThemeMode(val label: String, val subtitle: String) {
    CREAM("Cream Paper", "Airy classic #FAF8F5"),
    PAPER_WARM("Warm Kraft", "Soft nostalgic linen #F4ECE1"),
    EVENING_SEPIA("Evening Booth", "Cozy dim sepia paper")
}

enum class TicketColorTheme(
    val label: String,
    val background: Color,
    val surfaceAlt: Color,
    val ink: Color,
    val mutedInk: Color,
    val border: Color,
    val accent: Color,
    val swatch: Color
) {
    CREAM_CLASSIC(
        label = "Cream",
        background = Color(0xFFFAF6F0),
        surfaceAlt = Color(0xFFF1E8DC),
        ink = Color(0xFF4B372B),
        mutedInk = Color(0xFF8E7766),
        border = Color(0xFFC9B8A7),
        accent = Color(0xFFB99B7B),
        swatch = Color(0xFFFAF6F0)
    ),
    WARM_KRAFT(
        label = "Kraft",
        background = Color(0xFFEEE3D3),
        surfaceAlt = Color(0xFFE3D3BE),
        ink = Color(0xFF463225),
        mutedInk = Color(0xFF7D6553),
        border = Color(0xFFB7A089),
        accent = Color(0xFF8F6C4C),
        swatch = Color(0xFFDFCEB7)
    ),
    ROSE_PARCHMENT(
        label = "Blush",
        background = Color(0xFFF7ECE8),
        surfaceAlt = Color(0xFFEDDDD7),
        ink = Color(0xFF5A3F3B),
        mutedInk = Color(0xFF967872),
        border = Color(0xFFD1B7B0),
        accent = Color(0xFFB6837A),
        swatch = Color(0xFFEDDDD7)
    ),
    SAGE_LINEN(
        label = "Sage",
        background = Color(0xFFEDF0E8),
        surfaceAlt = Color(0xFFE1E6DA),
        ink = Color(0xFF3E493C),
        mutedInk = Color(0xFF727F6F),
        border = Color(0xFFB5BEAD),
        accent = Color(0xFF7E9178),
        swatch = Color(0xFFE1E6DA)
    ),
    INK_ESPRESSO(
        label = "Espresso",
        background = Color(0xFF3E3028),
        surfaceAlt = Color(0xFF4B3A30),
        ink = Color(0xFFFAF3EA),
        mutedInk = Color(0xFFCBB8A6),
        border = Color(0xFF7C6454),
        accent = Color(0xFFD4B492),
        swatch = Color(0xFF3E3028)
    ),
    SLATE_CINEMA(
        label = "Matinee",
        background = Color(0xFFEDE8DF),
        surfaceAlt = Color(0xFFE0D9CC),
        ink = Color(0xFF332D28),
        mutedInk = Color(0xFF746A5F),
        border = Color(0xFFB2A696),
        accent = Color(0xFF8B5E4B),
        swatch = Color(0xFFD8CEBF)
    )
}

enum class TicketTemplateType(
    val displayName: String,
    val shortName: String,
    val tagline: String,
    val categoryLabel: String,
    val collections: Set<ExploreCollection>,
    val defaultTitle: String,
    val defaultNames: String,
    val defaultLocation: String,
    val defaultExtra: String,
    val defaultMessage: String,
    val defaultTime: String,
    val serialPrefix: String,
    val defaultTheme: TicketColorTheme,
    val defaultFont: TicketFontStyle,
    @DrawableRes val samplePhotoRes: Int
) {
    CINEMA(
        displayName = "Cinema Ticket",
        shortName = "Cinema",
        tagline = "Admit one to a favorite screening",
        categoryLabel = "Cinema",
        collections = setOf(ExploreCollection.ALL, ExploreCollection.TRENDING, ExploreCollection.VINTAGE),
        defaultTitle = "Midnight in Lisbon",
        defaultNames = "Grand Bijou Cinema",
        defaultLocation = "Screen 04 · Balcony",
        defaultExtra = "ROW D · SEAT 08",
        defaultMessage = "Two hours where the whole room forgot the outside world.",
        defaultTime = "08:30 PM",
        serialPrefix = "CIN",
        defaultTheme = TicketColorTheme.SLATE_CINEMA,
        defaultFont = TicketFontStyle.SERIF,
        samplePhotoRes = R.drawable.img_sample_night
    ),
    TRAVEL(
        displayName = "Travel Ticket",
        shortName = "Travel",
        tagline = "Vintage boarding pass for faraway places",
        categoryLabel = "Travel",
        collections = setOf(ExploreCollection.ALL, ExploreCollection.TRENDING, ExploreCollection.TRAVEL, ExploreCollection.VINTAGE),
        defaultTitle = "Amalfi Coast Escape",
        defaultNames = "Elena Moreau",
        defaultLocation = "NAP → FLR",
        defaultExtra = "GATE B4 · SEAT 12A",
        defaultMessage = "Salt air, open windows, and miles of golden afternoon.",
        defaultTime = "10:15 AM",
        serialPrefix = "TRV",
        defaultTheme = TicketColorTheme.CREAM_CLASSIC,
        defaultFont = TicketFontStyle.MONO,
        samplePhotoRes = R.drawable.img_sample_travel
    ),
    FRIENDSHIP(
        displayName = "Friendship Ticket",
        shortName = "Friendship",
        tagline = "Keep the laughter printed forever",
        categoryLabel = "Friendship",
        collections = setOf(ExploreCollection.ALL, ExploreCollection.TRENDING, ExploreCollection.MINIMAL),
        defaultTitle = "Sunday Coffee Club",
        defaultNames = "Maya, Chloe & Sam",
        defaultLocation = "Cedar Street Bakery",
        defaultExtra = "TABLE NO. 07",
        defaultMessage = "For the best kind of company and endless refills.",
        defaultTime = "11:00 AM",
        serialPrefix = "FRD",
        defaultTheme = TicketColorTheme.WARM_KRAFT,
        defaultFont = TicketFontStyle.HANDWRITTEN,
        samplePhotoRes = R.drawable.img_sample_cafe
    ),
    LOVE(
        displayName = "Love Memory Ticket",
        shortName = "Love",
        tagline = "Quiet romantic keepsake pass",
        categoryLabel = "Love",
        collections = setOf(ExploreCollection.ALL, ExploreCollection.ROMANTIC, ExploreCollection.VINTAGE),
        defaultTitle = "Golden Hour With You",
        defaultNames = "Clara & Theo",
        defaultLocation = "Riverside Terrace",
        defaultExtra = "ADMIT TWO · ALWAYS",
        defaultMessage = "Every ordinary day softens when we spend it together.",
        defaultTime = "06:40 PM",
        serialPrefix = "LUV",
        defaultTheme = TicketColorTheme.ROSE_PARCHMENT,
        defaultFont = TicketFontStyle.SERIF,
        samplePhotoRes = R.drawable.img_sample_cafe
    ),
    CONCERT(
        displayName = "Concert Ticket",
        shortName = "Concert",
        tagline = "Live stage stub with bold headline",
        categoryLabel = "Concert",
        collections = setOf(ExploreCollection.ALL, ExploreCollection.TRENDING, ExploreCollection.VINTAGE),
        defaultTitle = "Garden Acoustic Night",
        defaultNames = "The Paper Lanterns",
        defaultLocation = "Botanical Courtyard",
        defaultExtra = "FLOOR · SEC A",
        defaultMessage = "Still humming the encore all the way home.",
        defaultTime = "09:00 PM",
        serialPrefix = "GIG",
        defaultTheme = TicketColorTheme.INK_ESPRESSO,
        defaultFont = TicketFontStyle.SERIF,
        samplePhotoRes = R.drawable.img_sample_night
    ),
    PHOTO_BOOTH(
        displayName = "Photo Booth Strip",
        shortName = "Photo Booth",
        tagline = "Classic 4-frame vertical strip",
        categoryLabel = "Photo Booth",
        collections = setOf(ExploreCollection.ALL, ExploreCollection.TRENDING, ExploreCollection.PHOTO_BOOTH, ExploreCollection.VINTAGE),
        defaultTitle = "Arcade Booth No. 3",
        defaultNames = "Just Us Two",
        defaultLocation = "Downtown Arcade",
        defaultExtra = "4-FRAME STRIP",
        defaultMessage = "Four quick flashes and zero serious faces.",
        defaultTime = "04:20 PM",
        serialPrefix = "PTH",
        defaultTheme = TicketColorTheme.CREAM_CLASSIC,
        defaultFont = TicketFontStyle.MONO,
        samplePhotoRes = R.drawable.img_sample_cafe
    ),
    BIRTHDAY(
        displayName = "Birthday Ticket",
        shortName = "Birthday",
        tagline = "Wish-making celebration stub",
        categoryLabel = "Birthday",
        collections = setOf(ExploreCollection.ALL, ExploreCollection.ROMANTIC, ExploreCollection.MINIMAL),
        defaultTitle = "Chapter Twenty-Five",
        defaultNames = "Hana Takahashi",
        defaultLocation = "Maple Roof Garden",
        defaultExtra = "MAKE A WISH",
        defaultMessage = "Here is to slower mornings, louder laughter, and bright days.",
        defaultTime = "07:30 PM",
        serialPrefix = "BDY",
        defaultTheme = TicketColorTheme.ROSE_PARCHMENT,
        defaultFont = TicketFontStyle.HANDWRITTEN,
        samplePhotoRes = R.drawable.img_sample_night
    ),
    ADVENTURE(
        displayName = "Adventure Ticket",
        shortName = "Adventure",
        tagline = "Field journal expedition pass",
        categoryLabel = "Adventure",
        collections = setOf(ExploreCollection.ALL, ExploreCollection.TRAVEL, ExploreCollection.VINTAGE),
        defaultTitle = "Ridge Overlook Trail",
        defaultNames = "Solo Explorer",
        defaultLocation = "Sierra Coastline",
        defaultExtra = "ELEV. 1,240M",
        defaultMessage = "Followed the winding path until the sea came into view.",
        defaultTime = "05:10 PM",
        serialPrefix = "ADV",
        defaultTheme = TicketColorTheme.SAGE_LINEN,
        defaultFont = TicketFontStyle.MONO,
        samplePhotoRes = R.drawable.img_sample_travel
    ),
    COUPLE(
        displayName = "Couple Memory Ticket",
        shortName = "Couple",
        tagline = "Editorial diptych keepsake card",
        categoryLabel = "Couple",
        collections = setOf(ExploreCollection.ALL, ExploreCollection.ROMANTIC, ExploreCollection.MINIMAL),
        defaultTitle = "Three Years Together",
        defaultNames = "Nora & Julian",
        defaultLocation = "Harbor Promenade",
        defaultExtra = "ANNIVERSARY EDITION",
        defaultMessage = "Thank you for making every season feel like home.",
        defaultTime = "05:45 PM",
        serialPrefix = "CPL",
        defaultTheme = TicketColorTheme.CREAM_CLASSIC,
        defaultFont = TicketFontStyle.SERIF,
        samplePhotoRes = R.drawable.img_sample_travel
    ),
    FESTIVAL(
        displayName = "Festival Ticket",
        shortName = "Festival",
        tagline = "Weekend wristband-style vintage pass",
        categoryLabel = "Festival",
        collections = setOf(ExploreCollection.ALL, ExploreCollection.VINTAGE, ExploreCollection.TRENDING),
        defaultTitle = "Lantern & Folk Fest",
        defaultNames = "Weekend Pass Holder",
        defaultLocation = "Willow Meadow Park",
        defaultExtra = "PASS · 3 DAYS",
        defaultMessage = "String lights, warm cider, and songs beneath the trees.",
        defaultTime = "06:00 PM",
        serialPrefix = "FST",
        defaultTheme = TicketColorTheme.WARM_KRAFT,
        defaultFont = TicketFontStyle.SERIF,
        samplePhotoRes = R.drawable.img_sample_night
    ),
    FIRST_MEETING(
        displayName = "First Meeting Ticket",
        shortName = "First Meet",
        tagline = "Where a favorite story began",
        categoryLabel = "First Meeting",
        collections = setOf(ExploreCollection.ALL, ExploreCollection.ROMANTIC, ExploreCollection.VINTAGE),
        defaultTitle = "Day One of Us",
        defaultNames = "Ava & Leo",
        defaultLocation = "Bookshop on 5th",
        defaultExtra = "CHAPTER 01",
        defaultMessage = "One borrowed umbrella and three hours of easy conversation.",
        defaultTime = "03:15 PM",
        serialPrefix = "FST",
        defaultTheme = TicketColorTheme.ROSE_PARCHMENT,
        defaultFont = TicketFontStyle.SERIF,
        samplePhotoRes = R.drawable.img_sample_cafe
    ),
    POLAROID(
        displayName = "Polaroid Ticket",
        shortName = "Polaroid",
        tagline = "Classic instant frame & stub",
        categoryLabel = "Polaroid",
        collections = setOf(ExploreCollection.ALL, ExploreCollection.TRENDING, ExploreCollection.PHOTO_BOOTH, ExploreCollection.MINIMAL),
        defaultTitle = "Slow Saturday Light",
        defaultNames = "My Film Roll",
        defaultLocation = "Living Room Window",
        defaultExtra = "EXP. 14 / 36",
        defaultMessage = "Caught the afternoon sun just before it slipped away.",
        defaultTime = "02:30 PM",
        serialPrefix = "PLR",
        defaultTheme = TicketColorTheme.CREAM_CLASSIC,
        defaultFont = TicketFontStyle.HANDWRITTEN,
        samplePhotoRes = R.drawable.img_sample_cafe
    ),
    RETRO_TRAIN(
        displayName = "Retro Train Ticket",
        shortName = "Train",
        tagline = "Old-world railway punched stub",
        categoryLabel = "Train",
        collections = setOf(ExploreCollection.ALL, ExploreCollection.TRAVEL, ExploreCollection.VINTAGE),
        defaultTitle = "Coastal Express 402",
        defaultNames = "M. Bennett",
        defaultLocation = "GENOA → CINQUE",
        defaultExtra = "CAR 03 · 1ST CLASS",
        defaultMessage = "The rhythmic hum of tracks beside the afternoon sea.",
        defaultTime = "09:42 AM",
        serialPrefix = "RLY",
        defaultTheme = TicketColorTheme.WARM_KRAFT,
        defaultFont = TicketFontStyle.MONO,
        samplePhotoRes = R.drawable.img_sample_travel
    ),
    EVERYDAY(
        displayName = "Everyday Moments",
        shortName = "Everyday",
        tagline = "Quiet beauty in ordinary hours",
        categoryLabel = "Everyday",
        collections = setOf(ExploreCollection.ALL, ExploreCollection.MINIMAL, ExploreCollection.PHOTO_BOOTH),
        defaultTitle = "Morning Ritual",
        defaultNames = "Personal Archive",
        defaultLocation = "Home Table",
        defaultExtra = "ISSUE NO. 012",
        defaultMessage = "Warm mug, quiet playlist, nowhere to rush today.",
        defaultTime = "08:05 AM",
        serialPrefix = "DAY",
        defaultTheme = TicketColorTheme.SAGE_LINEN,
        defaultFont = TicketFontStyle.SANS,
        samplePhotoRes = R.drawable.img_sample_cafe
    ),
    CUSTOM_BLANK(
        displayName = "Custom Blank Ticket",
        shortName = "Custom",
        tagline = "Open stationery layout made yours",
        categoryLabel = "Custom",
        collections = setOf(ExploreCollection.ALL, ExploreCollection.MINIMAL),
        defaultTitle = "Untitled Memory",
        defaultNames = "Your Name",
        defaultLocation = "Add Location",
        defaultExtra = "EDITION 01",
        defaultMessage = "Write a short note worth remembering years from now.",
        defaultTime = "12:00 PM",
        serialPrefix = "MEM",
        defaultTheme = TicketColorTheme.CREAM_CLASSIC,
        defaultFont = TicketFontStyle.SERIF,
        samplePhotoRes = R.drawable.img_sample_travel
    );

    companion object {
        fun fromName(name: String): TicketTemplateType =
            entries.firstOrNull { it.name == name } ?: CINEMA
    }
}

data class TicketDraft(
    val id: Long = 0L,
    val templateType: TicketTemplateType = TicketTemplateType.CINEMA,
    val title: String = templateType.defaultTitle,
    val names: String = templateType.defaultNames,
    val location: String = templateType.defaultLocation,
    val extraDetail: String = templateType.defaultExtra,
    val dateText: String = todayDateString(),
    val timeText: String = templateType.defaultTime,
    val message: String = templateType.defaultMessage,
    val serialNumber: String = generateSerial(templateType.serialPrefix),
    val photoPaths: List<String> = emptyList(),
    val fontStyle: TicketFontStyle = templateType.defaultFont,
    val textAlign: TicketAlign = TicketAlign.CENTER,
    val colorTheme: TicketColorTheme = templateType.defaultTheme,
    val photoScale: Float = 1f,
    val photoOffsetX: Float = 0f,
    val photoOffsetY: Float = 0f,
    val monochrome: Boolean = false,
    val showBarcode: Boolean = true,
    val showQrCode: Boolean = false,
    val isFavorite: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    val primaryPhotoPath: String? get() = photoPaths.firstOrNull()

    /** Unique 6-digit ticket code encoded in the barcode (falls back to alphanumeric serial). */
    val uniqueCode: String
        get() {
            val match = SIX_DIGIT_PATTERN.findAll(serialNumber).lastOrNull()
            if (match != null) return match.value
            val cleaned = serialNumber.uppercase(Locale.US).filter { it.isLetterOrDigit() || it == '-' }
            return cleaned.ifBlank { "000000" }
        }

    companion object {
        private val SIX_DIGIT_PATTERN = Regex("""\d{6}""")

        fun fromTemplate(
            template: TicketTemplateType,
            initialPhotoPaths: List<String> = emptyList(),
            serialOverride: String? = null
        ): TicketDraft = TicketDraft(
            templateType = template,
            title = template.defaultTitle,
            names = template.defaultNames,
            location = template.defaultLocation,
            extraDetail = template.defaultExtra,
            dateText = todayDateString(),
            timeText = template.defaultTime,
            message = template.defaultMessage,
            serialNumber = serialOverride ?: generateSerial(template.serialPrefix),
            photoPaths = initialPhotoPaths,
            fontStyle = template.defaultFont,
            textAlign = if (template == TicketTemplateType.TRAVEL || template == TicketTemplateType.RETRO_TRAIN) {
                TicketAlign.START
            } else {
                TicketAlign.CENTER
            },
            colorTheme = template.defaultTheme,
            monochrome = false
        )

        fun todayDateString(): String {
            return SimpleDateFormat("MMM dd, yyyy", Locale.US).format(Date())
        }

        fun generateSerial(prefix: String): String {
            val uniqueSix = Random.nextInt(100000, 1000000)
            return "$prefix-$uniqueSix"
        }

        /** Deterministic 6-digit preview code for template galleries so barcodes stay unique and steady. */
        fun stablePreviewSerial(template: TicketTemplateType): String {
            val hash = kotlin.math.abs(template.name.hashCode() * 31 + template.ordinal * 7919)
            val code = 100000 + (hash % 900000)
            return "${template.serialPrefix}-$code"
        }
    }
}
