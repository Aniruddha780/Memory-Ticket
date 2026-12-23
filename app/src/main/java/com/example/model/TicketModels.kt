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
        defaultMessage = "",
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
        defaultMessage = "",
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
        defaultMessage = "",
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
        defaultMessage = "",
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
        defaultMessage = "",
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
        defaultMessage = "",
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
        defaultMessage = "",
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
        defaultMessage = "",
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
        defaultMessage = "",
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
        defaultMessage = "",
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
        defaultMessage = "",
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
        defaultMessage = "",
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
        defaultMessage = "",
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
        defaultMessage = "",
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
        defaultMessage = "",
        defaultTime = "12:00 PM",
        serialPrefix = "MEM",
        defaultTheme = TicketColorTheme.CREAM_CLASSIC,
        defaultFont = TicketFontStyle.SERIF,
        samplePhotoRes = R.drawable.img_sample_travel
    );

    val maxPhotos: Int
        get() = if (this == PHOTO_BOOTH) 4 else 1

    companion object {
        fun fromName(name: String): TicketTemplateType =
            entries.firstOrNull { it.name == name } ?: CINEMA
    }
}

enum class TicketStampType(
    val label: String,
    val badgeText: String,
    val subText: String = "",
    val isSeal: Boolean = false
) {
    POSTMARK_CIRCLE("Postmark", "G.P.O.", "ARCHIVE"),
    OVAL_OFFICE("Oval Seal", "CERTIFIED", "EDITION"),
    SCALLOPED("Heritage", "VERIFIED", "CLASSIC"),
    AIR_MAIL("Air Mail", "VIA AIR MAIL", "PAR AVION"),
    POSTAGE_STAMP("Postage", "KEEPSAKE", "25¢"),
    DESPATCHED("Despatched", "DESPATCHED", "OFFICIAL"),
    REGISTERED("Registered", "REGISTERED", "NO. 07"),
    WAX_HEART("Wax Seal", "♥", "", isSeal = true);

    companion object {
        /** Maps legacy saved names smoothly to the upgraded vintage styles. */
        fun fromName(name: String): TicketStampType =
            entries.firstOrNull { it.name == name } ?: when (name) {
                "VISITED", "DATE_MARK" -> POSTMARK_CIRCLE
                "FAVOURITE" -> SCALLOPED
                "ADMIT_ONE" -> POSTAGE_STAMP
                "SPECIAL" -> OVAL_OFFICE
                "VIP" -> REGISTERED
                "MEMORIES" -> DESPATCHED
                else -> POSTMARK_CIRCLE
            }
    }
}

enum class TicketStampInk(val label: String, val color: Color) {
    ESPRESSO("Sepia Ink", Color(0xFF3E2D22)),
    TERRACOTTA("Post Red", Color(0xFFA83E31)),
    INDIGO("Air Blue", Color(0xFF2D436D)),
    FOREST("Pine Ink", Color(0xFF34523E)),
    BURGUNDY("Wax Wine", Color(0xFF6F2B34)),
    SLATE("Charcoal", Color(0xFF3A3A3A))
}

enum class TicketStampSide(val label: String) {
    FRONT("Front"),
    BACK("Back")
}

enum class TicketStampStrength(val label: String, val frontAlpha: Float, val backAlpha: Float) {
    LIGHT("Faint", 0.18f, 0.20f),
    CLASSIC("Classic", 0.30f, 0.32f),
    BOLD("Bold", 0.48f, 0.46f);

    companion object {
        fun fromLevel(level: Int): TicketStampStrength = when (level) {
            0 -> LIGHT
            2 -> BOLD
            else -> CLASSIC
        }
    }
}

data class TicketStampPlacement(
    val type: TicketStampType,
    val ink: TicketStampInk = TicketStampInk.ESPRESSO,
    val side: TicketStampSide = TicketStampSide.FRONT,
    val slotIndex: Int = 0,
    val rotationDeg: Float = -10f,
    val strengthLevel: Int = 1
) {
    val strength: TicketStampStrength get() = TicketStampStrength.fromLevel(strengthLevel)

    companion object {
        private const val ITEM_SEP = ";"
        private const val FIELD_SEP = ":"

        fun serializeList(stamps: List<TicketStampPlacement>): String =
            stamps.joinToString(ITEM_SEP) { stamp ->
                listOf(
                    stamp.type.name,
                    stamp.ink.name,
                    stamp.side.name,
                    stamp.slotIndex.toString(),
                    stamp.rotationDeg.toString(),
                    stamp.strengthLevel.coerceIn(0, 2).toString()
                ).joinToString(FIELD_SEP)
            }

        fun deserializeList(raw: String): List<TicketStampPlacement> {
            if (raw.isBlank()) return emptyList()
            return raw.split(ITEM_SEP).mapNotNull { entry ->
                val parts = entry.split(FIELD_SEP)
                if (parts.size < 3) return@mapNotNull null
                val type = TicketStampType.fromName(parts[0])
                val ink = TicketStampInk.entries.firstOrNull { it.name == parts[1] } ?: TicketStampInk.ESPRESSO
                val side = TicketStampSide.entries.firstOrNull { it.name == parts[2] } ?: TicketStampSide.FRONT
                val slot = parts.getOrNull(3)?.toIntOrNull()?.coerceIn(0, 3) ?: 0
                val rot = parts.getOrNull(4)?.toFloatOrNull() ?: defaultRotationForSide(side)
                val strength = parts.getOrNull(5)?.toIntOrNull()?.coerceIn(0, 2) ?: 1
                TicketStampPlacement(
                    type = type,
                    ink = ink,
                    side = side,
                    slotIndex = slot,
                    rotationDeg = rot,
                    strengthLevel = strength
                )
            }
        }

        fun defaultRotationForSide(side: TicketStampSide): Float =
            if (side == TicketStampSide.FRONT) -10f else -6f

        fun defaultRotationForSlot(slotIndex: Int): Float = when (slotIndex % 4) {
            0 -> -10f
            1 -> 8f
            2 -> -6f
            else -> 11f
        }
    }
}

enum class PhotoFilterStyle(val label: String) {
    ORIGINAL("Original"),
    CLASSIC_BW("B&W"),
    WARM_SEPIA("Sepia"),
    FADED_POLAROID("Polaroid"),
    MATINEE_FILM("Matinee"),
    NOIR_GRAIN("Noir");

    fun colorMatrixValues(): FloatArray = when (this) {
        ORIGINAL -> floatArrayOf(
            1f, 0f, 0f, 0f, 0f,
            0f, 1f, 0f, 0f, 0f,
            0f, 0f, 1f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )
        CLASSIC_BW -> floatArrayOf(
            0.299f, 0.587f, 0.114f, 0f, 0f,
            0.299f, 0.587f, 0.114f, 0f, 0f,
            0.299f, 0.587f, 0.114f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )
        WARM_SEPIA -> floatArrayOf(
            0.393f, 0.769f, 0.189f, 0f, 8f,
            0.349f, 0.686f, 0.168f, 0f, 4f,
            0.272f, 0.534f, 0.131f, 0f, -6f,
            0f, 0f, 0f, 1f, 0f
        )
        FADED_POLAROID -> floatArrayOf(
            0.94f, 0.06f, 0.02f, 0f, 18f,
            0.03f, 0.91f, 0.06f, 0f, 14f,
            0.02f, 0.08f, 0.80f, 0f, 12f,
            0f, 0f, 0f, 1f, 0f
        )
        MATINEE_FILM -> floatArrayOf(
            1.08f, 0.06f, -0.04f, 0f, 6f,
            0.02f, 1.01f, 0.01f, 0f, 2f,
            -0.05f, 0.04f, 0.88f, 0f, -8f,
            0f, 0f, 0f, 1f, 0f
        )
        NOIR_GRAIN -> floatArrayOf(
            0.38f, 0.74f, 0.15f, 0f, -26f,
            0.38f, 0.74f, 0.15f, 0f, -26f,
            0.38f, 0.74f, 0.15f, 0f, -26f,
            0f, 0f, 0f, 1f, 0f
        )
    }

    companion object {
        fun fromName(raw: String?): PhotoFilterStyle =
            entries.firstOrNull { it.name == raw } ?: ORIGINAL
    }
}

enum class PaperTextureStyle(val label: String) {
    SMOOTH("Smooth"),
    FIBROUS_KRAFT("Kraft"),
    WOVEN_LINEN("Linen"),
    AGED_PARCHMENT("Parchment"),
    SUBTLE_GRID("Grid");

    companion object {
        fun fromName(raw: String?): PaperTextureStyle =
            entries.firstOrNull { it.name == raw } ?: SMOOTH
    }
}

enum class TicketEdgeStyle(val label: String) {
    NOTCHED("Notched"),
    PERFORATED("Perforated"),
    DECKLE("Deckle"),
    SCALLOPED("Scalloped"),
    PUNCH_STUB("Punch Stub");

    companion object {
        fun fromName(raw: String?): TicketEdgeStyle =
            entries.firstOrNull { it.name == raw } ?: NOTCHED
    }
}

enum class WashiTapeStyle(val label: String, val baseColor: Color, val stripeColor: Color) {
    KRAFT_STRIPE("Kraft Stripe", Color(0xFFD7BC98), Color(0xFF8C6B4B)),
    SAGE_BOTANICAL("Sage Leaf", Color(0xFFC2CEB9), Color(0xFF60745A)),
    AIRMAIL_CHEVRON("Air Mail", Color(0xFFEBE4D7), Color(0xFFA84236)),
    ROSE_GINGHAM("Rose Check", Color(0xFFE6C5BF), Color(0xFFB36D63)),
    ESPRESSO_DOT("Espresso Dot", Color(0xFFC8B6A4), Color(0xFF4B372B));

    companion object {
        fun fromName(raw: String?): WashiTapeStyle =
            entries.firstOrNull { it.name == raw } ?: KRAFT_STRIPE
    }
}

enum class TicketStickerType(val label: String, val glyph: String) {
    NONE("None", ""),
    PIN("Pin", "●"),
    PRESSED_LEAF("Leaf", "❦"),
    GOLD_STAR("Star", "★"),
    HEART_CLIP("Heart", "♥"),
    SPARKLE("Spark", "✦");

    companion object {
        fun fromName(raw: String?): TicketStickerType =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class WashiPlacement(val label: String) {
    TOP_CENTER("Top Center"),
    TOP_CORNERS("Top Corners"),
    DIAGONAL("Diagonal");

    companion object {
        fun fromName(raw: String?): WashiPlacement =
            entries.firstOrNull { it.name == raw } ?: TOP_CENTER
    }
}

data class TicketWashiConfig(
    val tapeStyle: WashiTapeStyle? = null,
    val placement: WashiPlacement = WashiPlacement.TOP_CENTER,
    val stickerType: TicketStickerType = TicketStickerType.NONE
) {
    val hasAny: Boolean get() = tapeStyle != null || stickerType != TicketStickerType.NONE

    fun serialize(): String {
        if (!hasAny) return ""
        return listOf(
            tapeStyle?.name ?: "NONE",
            placement.name,
            stickerType.name
        ).joinToString(":")
    }

    companion object {
        fun deserialize(raw: String?): TicketWashiConfig {
            if (raw.isNullOrBlank()) return TicketWashiConfig()
            val parts = raw.split(":")
            val tapeName = parts.getOrNull(0)
            val tape = if (tapeName.isNullOrBlank() || tapeName == "NONE") null else WashiTapeStyle.fromName(tapeName)
            val placement = WashiPlacement.fromName(parts.getOrNull(1))
            val sticker = TicketStickerType.fromName(parts.getOrNull(2))
            return TicketWashiConfig(tapeStyle = tape, placement = placement, stickerType = sticker)
        }
    }
}

enum class AlbumAccentInk(val label: String, val color: Color) {
    ESPRESSO("Espresso", Color(0xFF5A4030)),
    TERRACOTTA("Post Red", Color(0xFFA84236)),
    INDIGO("Air Blue", Color(0xFF334B72)),
    FOREST("Pine", Color(0xFF3B5A45)),
    BURGUNDY("Wax Wine", Color(0xFF722E37)),
    OCHRE("Brass", Color(0xFF9C7838));

    companion object {
        fun fromName(raw: String?): AlbumAccentInk =
            entries.firstOrNull { it.name == raw } ?: ESPRESSO
    }
}

enum class TicketMoodTag(val label: String, val color: Color, val glyph: String) {
    NONE("None", Color(0xFF9C8B7A), ""),
    JOYFUL("Joyful", Color(0xFFC98B2B), "☀"),
    NOSTALGIC("Nostalgic", Color(0xFF8C6247), "◷"),
    ROMANTIC("Romantic", Color(0xFFA84C54), "♥"),
    ADVENTUROUS("Adventure", Color(0xFF3E6650), "▲"),
    COZY("Cozy", Color(0xFF9A7052), "☕"),
    WILD("Wild", Color(0xFF5D3A6E), "✦"),
    PEACEFUL("Peaceful", Color(0xFF426280), "≈");

    companion object {
        fun fromName(raw: String?): TicketMoodTag =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class WaxSealColor(val label: String, val primary: Color, val rim: Color, val highlight: Color) {
    NONE("None", Color.Transparent, Color.Transparent, Color.Transparent),
    CRIMSON("Crimson", Color(0xFF8E2E2B), Color(0xFF5F1B18), Color(0xFFC75E58)),
    AGED_GOLD("Aged Gold", Color(0xFFB58B3B), Color(0xFF7B5B1E), Color(0xFFE3C279)),
    FOREST_WAX("Forest", Color(0xFF3B5A45), Color(0xFF233A2A), Color(0xFF6B8E74)),
    MIDNIGHT_NAVY("Midnight", Color(0xFF2A3E57), Color(0xFF172536), Color(0xFF567396)),
    ROSE_WAX("Rose", Color(0xFF9E5E63), Color(0xFF6F3A3F), Color(0xFFCF9196));

    companion object {
        fun fromName(raw: String?): WaxSealColor =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class WaxSealEmblem(val label: String, val glyph: String) {
    HEART("Heart", "♥"),
    STAR("Star", "★"),
    PLANE("Plane", "✈"),
    ANCHOR("Anchor", "⚓"),
    MUSIC("Music", "♪"),
    INITIAL("Monogram", "A");

    companion object {
        fun fromName(raw: String?): WaxSealEmblem =
            entries.firstOrNull { it.name == raw } ?: HEART
    }
}

enum class FoilBorderStyle(
    val label: String,
    val startColor: Color,
    val midColor: Color,
    val endColor: Color
) {
    NONE("None", Color.Transparent, Color.Transparent, Color.Transparent),
    ANTIQUE_GOLD("Gold", Color(0xFF9E7B34), Color(0xFFF0D58A), Color(0xFF8F6C28)),
    BRUSHED_SILVER("Silver", Color(0xFF8A8E94), Color(0xFFE6E9EE), Color(0xFF767B82)),
    ROSE_COPPER("Rose Foil", Color(0xFF9C5E4E), Color(0xFFEDC2B3), Color(0xFF8B4F40)),
    CHAMPAGNE("Champagne", Color(0xFFA89474), Color(0xFFF4E6C8), Color(0xFF947F5E));

    companion object {
        fun fromName(raw: String?): FoilBorderStyle =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class DoodleInkColor(val label: String, val colorHex: String, val color: Color) {
    ESPRESSO("Espresso", "3E2D22", Color(0xFF3E2D22)),
    SEPIA("Sepia", "7A4F2C", Color(0xFF7A4F2C)),
    CRIMSON("Crimson", "9A332D", Color(0xFF9A332D)),
    INDIGO("Indigo", "2A446E", Color(0xFF2A446E));

    companion object {
        fun fromHex(hex: String): DoodleInkColor =
            entries.firstOrNull { it.colorHex.equals(hex, ignoreCase = true) } ?: ESPRESSO
    }
}

data class DoodleStroke(
    val colorHex: String,
    val widthDp: Float,
    val points: List<Pair<Float, Float>> // normalized 0f..1f
) {
    val color: Color
        get() {
            val clean = colorHex.trim().removePrefix("#")
            if (clean.length == 6 && clean.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) {
                return runCatching {
                    Color(android.graphics.Color.parseColor("#$clean"))
                }.getOrElse { DoodleInkColor.fromHex(clean).color }
            }
            return DoodleInkColor.fromHex(clean).color
        }
}

object DoodleSerializer {
    private const val STROKE_SEP = "|"
    private const val HEADER_SEP = ":"
    private const val POINT_SEP = ";"
    private const val COORD_SEP = ","

    fun serialize(strokes: List<DoodleStroke>): String {
        if (strokes.isEmpty()) return ""
        return strokes.filter { it.points.size >= 2 }.joinToString(STROKE_SEP) { stroke ->
            val pts = stroke.points.joinToString(POINT_SEP) { (x, y) ->
                val sx = "%.3f".format(Locale.US, x.coerceIn(0f, 1f))
                val sy = "%.3f".format(Locale.US, y.coerceIn(0f, 1f))
                "$sx$COORD_SEP$sy"
            }
            "${stroke.colorHex}$HEADER_SEP${"%.1f".format(Locale.US, stroke.widthDp.coerceIn(1f, 12f))}$HEADER_SEP$pts"
        }
    }

    fun deserialize(raw: String?): List<DoodleStroke> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(STROKE_SEP).mapNotNull { chunk ->
            val parts = chunk.split(HEADER_SEP)
            if (parts.size != 3) return@mapNotNull null
            val hex = parts[0].ifBlank { DoodleInkColor.ESPRESSO.colorHex }
            val width = parts[1].toFloatOrNull()?.coerceIn(1f, 12f) ?: 2.5f
            val pts = parts[2].split(POINT_SEP).mapNotNull { p ->
                val xy = p.split(COORD_SEP)
                if (xy.size != 2) return@mapNotNull null
                val x = xy[0].toFloatOrNull() ?: return@mapNotNull null
                val y = xy[1].toFloatOrNull() ?: return@mapNotNull null
                x.coerceIn(0f, 1f) to y.coerceIn(0f, 1f)
            }
            if (pts.size < 2) null else DoodleStroke(hex, width, pts)
        }
    }
}

data class ScrapbookAlbum(
    val id: Long = 0L,
    val remoteId: String? = null,
    val name: String,
    val subtitle: String = "",
    val accentInk: AlbumAccentInk = AlbumAccentInk.ESPRESSO,
    val iconKey: String = "folder",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val sharedAlbumId: String? = null,
    val inviteCode: String? = null,
    val isSharedOwner: Boolean = true,
    val memberCount: Int = 1
) {
    val isShared: Boolean get() = !sharedAlbumId.isNullOrBlank()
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
    val message: String = "",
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
    val voiceNotePath: String? = null,
    val voiceNoteDurationMs: Long = 0L,
    val backSideNote: String = "",
    val stamps: List<TicketStampPlacement> = emptyList(),
    val remoteId: String? = null,
    val lastSyncedAt: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val deletedAtEpochMs: Long? = null,
    val albumId: Long? = null,
    val isUpcomingEvent: Boolean = false,
    val eventDateEpochMs: Long? = null,
    val photoFilter: PhotoFilterStyle = PhotoFilterStyle.ORIGINAL,
    val paperTexture: PaperTextureStyle = PaperTextureStyle.SMOOTH,
    val edgeStyle: TicketEdgeStyle = TicketEdgeStyle.NOTCHED,
    val washiConfig: TicketWashiConfig = TicketWashiConfig(),
    val moodTag: TicketMoodTag = TicketMoodTag.NONE,
    val waxSeal: WaxSealColor = WaxSealColor.NONE,
    val waxEmblem: WaxSealEmblem = WaxSealEmblem.HEART,
    val foilBorder: FoilBorderStyle = FoilBorderStyle.NONE,
    val doodlesSerialized: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val isArchived: Boolean = false
) {
    val primaryPhotoPath: String? get() = photoPaths.firstOrNull()
    val hasVoiceNote: Boolean get() = !voiceNotePath.isNullOrBlank()
    val frontStamps: List<TicketStampPlacement> get() = stamps.filter { it.side == TicketStampSide.FRONT }
    val backStamps: List<TicketStampPlacement> get() = stamps.filter { it.side == TicketStampSide.BACK }
    val isInRecycleBin: Boolean get() = deletedAtEpochMs != null
    val hasDoodles: Boolean get() = doodlesSerialized.isNotBlank()
    val hasCoordinates: Boolean get() = latitude != null && longitude != null
    val effectivePhotoFilter: PhotoFilterStyle
        get() = if (photoFilter == PhotoFilterStyle.ORIGINAL && monochrome) PhotoFilterStyle.CLASSIC_BW else photoFilter

    fun daysUntilEvent(nowMs: Long = System.currentTimeMillis()): Int? {
        if (!isUpcomingEvent) return null
        val target = eventDateEpochMs ?: return null
        val calNow = java.util.Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val calTarget = java.util.Calendar.getInstance().apply {
            timeInMillis = target
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val diff = calTarget.timeInMillis - calNow.timeInMillis
        return (diff / DAY_MS).toInt()
    }

    fun countdownBadgeText(nowMs: Long = System.currentTimeMillis()): String? {
        val days = daysUntilEvent(nowMs) ?: return null
        return when {
            days > 1 -> "IN $days DAYS"
            days == 1 -> "TOMORROW"
            days == 0 -> "TODAY!"
            else -> "MEMORIES READY"
        }
    }

    fun daysUntilPermanentDelete(nowMs: Long = System.currentTimeMillis()): Int {
        val deletedAt = deletedAtEpochMs ?: return RECYCLE_BIN_RETENTION_DAYS
        val expiresAt = deletedAt + RECYCLE_BIN_RETENTION_MS
        val remainingMs = (expiresAt - nowMs).coerceAtLeast(0L)
        return ((remainingMs + DAY_MS - 1L) / DAY_MS).toInt().coerceIn(0, RECYCLE_BIN_RETENTION_DAYS)
    }

    /**
     * Canonical 12-character uppercase alphanumeric ID shared by both the Code 128 barcode
     * and the QR code on this ticket.
     */
    val uniqueCode: String
        get() {
            val cleaned = serialNumber.trim().uppercase(Locale.US)
            if (ALPHANUMERIC_12_PATTERN.matches(cleaned)) return cleaned
            return deriveStableCode12(cleaned.ifBlank { "$id-${templateType.name}" })
        }

    companion object {
        const val UNIQUE_CODE_LENGTH = 12
        const val RECYCLE_BIN_RETENTION_DAYS = 30
        private const val DAY_MS = 24L * 60L * 60L * 1000L
        const val RECYCLE_BIN_RETENTION_MS = RECYCLE_BIN_RETENTION_DAYS * DAY_MS
        private const val CODE_ALPHABET = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ"
        private val ALPHANUMERIC_12_PATTERN = Regex("""^[A-Z0-9]{12}$""")
        private val secureRandom = java.security.SecureRandom()

        fun isValidUniqueCode(raw: String): Boolean =
            ALPHANUMERIC_12_PATTERN.matches(raw.trim().uppercase(Locale.US))

        fun normalizeCodeInput(raw: String): String =
            raw.uppercase(Locale.US).filter { it in 'A'..'Z' || it in '0'..'9' }.take(UNIQUE_CODE_LENGTH)

        /** Generates a cryptographically random 12-character uppercase alphanumeric ticket ID. */
        fun generateUniqueCode(): String = buildString(UNIQUE_CODE_LENGTH) {
            repeat(UNIQUE_CODE_LENGTH) {
                append(CODE_ALPHABET[secureRandom.nextInt(CODE_ALPHABET.length)])
            }
        }

        private fun deriveStableCode12(seedInput: String): String {
            val digest = java.security.MessageDigest.getInstance("SHA-256")
                .digest(seedInput.toByteArray(Charsets.UTF_8))
            return buildString(UNIQUE_CODE_LENGTH) {
                for (i in 0 until UNIQUE_CODE_LENGTH) {
                    val idx = (digest[i].toInt() and 0xFF) % CODE_ALPHABET.length
                    append(CODE_ALPHABET[idx])
                }
            }
        }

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
            message = "",
            serialNumber = serialOverride ?: generateUniqueCode(),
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

        fun generateSerial(prefix: String = ""): String = generateUniqueCode()

        /** Deterministic 12-character alphanumeric code for template gallery previews. */
        fun stablePreviewSerial(template: TicketTemplateType): String =
            deriveStableCode12("PREVIEW-${template.name}-${template.ordinal}")
    }
}
