package com.example.ui.components

import com.example.model.ScrapbookAlbum
import com.example.model.TicketDraft
import com.example.model.TicketStampInk
import com.example.model.TicketTemplateType
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class OnThisDayMatch(
    val ticket: TicketDraft,
    val badgeLabel: String,
    val isExactAnniversary: Boolean
)

data class TimelineSection(
    val key: String,
    val label: String,
    val tickets: List<TicketDraft>
)

data class PassportStampEntry(
    val id: String,
    val title: String,
    val code: String,
    val detail: String,
    val ink: TicketStampInk,
    val isUnlocked: Boolean,
    val unlockedDate: String = "",
    val sourceTicket: TicketDraft? = null
)

data class PassportSummary(
    val totalTickets: Int,
    val uniquePlaces: Int,
    val voiceNotesCount: Int,
    val albumsCount: Int,
    val monthStreak: Int,
    val favoriteTemplate: String,
    val stamps: List<PassportStampEntry>
) {
    val unlockedCount: Int get() = stamps.count { it.isUnlocked }
}

object MemoriesAnalytics {
    private val monthYearFmt = SimpleDateFormat("MMMM yyyy", Locale.US)
    private val shortDateFmt = SimpleDateFormat("MMM dd, yyyy", Locale.US)

    fun findOnThisDayMatches(
        tickets: List<TicketDraft>,
        nowMs: Long = System.currentTimeMillis()
    ): List<OnThisDayMatch> {
        val nowCal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val todayYear = nowCal.get(Calendar.YEAR)
        val todayMonth = nowCal.get(Calendar.MONTH)
        val todayDay = nowCal.get(Calendar.DAY_OF_MONTH)

        val exact = mutableListOf<OnThisDayMatch>()
        for (ticket in tickets) {
            if (ticket.isUpcomingEvent) continue
            val tCal = Calendar.getInstance().apply { timeInMillis = ticket.createdAt }
            val y = tCal.get(Calendar.YEAR)
            val m = tCal.get(Calendar.MONTH)
            val d = tCal.get(Calendar.DAY_OF_MONTH)
            if (d != todayDay) continue
            val yearsDiff = todayYear - y
            val totalMonthsDiff = yearsDiff * 12 + (todayMonth - m)
            when {
                yearsDiff >= 1 && m == todayMonth -> exact += OnThisDayMatch(
                    ticket = ticket,
                    badgeLabel = if (yearsDiff == 1) "1 YEAR AGO" else "$yearsDiff YEARS AGO",
                    isExactAnniversary = true
                )
                totalMonthsDiff == 6 -> exact += OnThisDayMatch(
                    ticket = ticket,
                    badgeLabel = "6 MONTHS AGO",
                    isExactAnniversary = true
                )
                totalMonthsDiff == 1 -> exact += OnThisDayMatch(
                    ticket = ticket,
                    badgeLabel = "1 MONTH AGO",
                    isExactAnniversary = true
                )
            }
        }
        return exact.sortedByDescending { it.ticket.createdAt }
    }

    fun findUpcomingEventAlerts(
        tickets: List<TicketDraft>,
        nowMs: Long = System.currentTimeMillis()
    ): List<Pair<TicketDraft, String>> {
        return tickets.mapNotNull { ticket ->
            val days = ticket.daysUntilEvent(nowMs) ?: return@mapNotNull null
            when (days) {
                0 -> ticket to "TODAY"
                1 -> ticket to "TOMORROW"
                else -> null
            }
        }
    }

    fun findThrowbackTicket(
        tickets: List<TicketDraft>,
        offset: Int = 0,
        nowMs: Long = System.currentTimeMillis()
    ): OnThisDayMatch? {
        val memoryTickets = tickets.filter { !it.isUpcomingEvent }
        if (memoryTickets.isEmpty()) return null
        val exact = findOnThisDayMatches(memoryTickets, nowMs)
        if (exact.isNotEmpty() && offset == 0) {
            return exact.first()
        }
        val pool = memoryTickets.sortedBy { it.createdAt }
        val daySeed = Calendar.getInstance().apply { timeInMillis = nowMs }.get(Calendar.DAY_OF_YEAR)
        val index = kotlin.math.abs(daySeed + offset) % pool.size
        val chosen = pool[index]
        val daysAgo = ((nowMs - chosen.createdAt) / (24L * 60L * 60L * 1000L)).toInt().coerceAtLeast(0)
        val label = when {
            daysAgo >= 365 -> "${daysAgo / 365}Y THROWBACK"
            daysAgo >= 30 -> "${daysAgo / 30}M THROWBACK"
            daysAgo >= 1 -> "${daysAgo}D AGO"
            else -> "MEMORY SPOTLIGHT"
        }
        return OnThisDayMatch(
            ticket = chosen,
            badgeLabel = label,
            isExactAnniversary = false
        )
    }

    fun buildTimelineSections(tickets: List<TicketDraft>): List<TimelineSection> {
        return tickets
            .filter { !it.isUpcomingEvent }
            .sortedByDescending { it.createdAt }
            .groupBy { ticket ->
                val cal = Calendar.getInstance().apply { timeInMillis = ticket.createdAt }
                val key = "%04d-%02d".format(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH))
                key
            }
            .entries
            .sortedByDescending { it.key }
            .map { (key, list) ->
                TimelineSection(
                    key = key,
                    label = monthYearFmt.format(Date(list.first().createdAt)).uppercase(Locale.US),
                    tickets = list
                )
            }
    }

    fun buildPassportSummary(
        tickets: List<TicketDraft>,
        albums: List<ScrapbookAlbum>
    ): PassportSummary {
        val active = tickets.filter { !it.isInRecycleBin }
        val places = active
            .map { it.location.trim() }
            .filter { it.isNotBlank() && !it.equals("Add Location", ignoreCase = true) }
            .distinctBy { it.lowercase(Locale.US) }
        val voiceTickets = active.filter { it.hasVoiceNote }
        val favTemplate = active
            .groupingBy { it.templateType }
            .eachCount()
            .maxByOrNull { it.value }
            ?.key
            ?.shortName
            ?: "None yet"

        val monthKeys = active.map { ticket ->
            val cal = Calendar.getInstance().apply { timeInMillis = ticket.createdAt }
            cal.get(Calendar.YEAR) * 12 + cal.get(Calendar.MONTH)
        }.distinct().sortedDescending()
        var streak = 0
        if (monthKeys.isNotEmpty()) {
            val nowCal = Calendar.getInstance()
            val curKey = nowCal.get(Calendar.YEAR) * 12 + nowCal.get(Calendar.MONTH)
            var expected = if (monthKeys.first() >= curKey - 1) monthKeys.first() else -999
            for (k in monthKeys) {
                if (k == expected) {
                    streak++
                    expected--
                } else {
                    break
                }
            }
        }

        val stamps = mutableListOf<PassportStampEntry>()
        val firstTicket = active.minByOrNull { it.createdAt }
        stamps += PassportStampEntry(
            id = "first_ticket",
            title = "First Entry",
            code = "NO. 001",
            detail = "Save your very first memory ticket.",
            ink = TicketStampInk.ESPRESSO,
            isUnlocked = firstTicket != null,
            unlockedDate = firstTicket?.let { shortDateFmt.format(Date(it.createdAt)) }.orEmpty(),
            sourceTicket = firstTicket
        )

        val travelTicket = active.firstOrNull {
            it.templateType == TicketTemplateType.TRAVEL ||
                it.templateType == TicketTemplateType.RETRO_TRAIN ||
                it.templateType == TicketTemplateType.ADVENTURE
        }
        stamps += PassportStampEntry(
            id = "wanderer",
            title = "Voyager",
            code = "TRANSIT",
            detail = "Keep a Travel, Train, or Adventure pass.",
            ink = TicketStampInk.INDIGO,
            isUnlocked = travelTicket != null,
            unlockedDate = travelTicket?.let { shortDateFmt.format(Date(it.createdAt)) }.orEmpty(),
            sourceTicket = travelTicket
        )

        val musicTicket = active.firstOrNull {
            it.templateType == TicketTemplateType.CONCERT ||
                it.templateType == TicketTemplateType.FESTIVAL
        }
        stamps += PassportStampEntry(
            id = "encore",
            title = "Front Row",
            code = "ENCORE",
            detail = "Archive a Concert or Festival ticket.",
            ink = TicketStampInk.BURGUNDY,
            isUnlocked = musicTicket != null,
            unlockedDate = musicTicket?.let { shortDateFmt.format(Date(it.createdAt)) }.orEmpty(),
            sourceTicket = musicTicket
        )

        val loveTicket = active.firstOrNull {
            it.templateType == TicketTemplateType.LOVE ||
                it.templateType == TicketTemplateType.COUPLE ||
                it.templateType == TicketTemplateType.FIRST_MEETING
        }
        stamps += PassportStampEntry(
            id = "hearts",
            title = "Keepsake",
            code = "AMOUR",
            detail = "Preserve a Love, Couple, or First Meeting ticket.",
            ink = TicketStampInk.TERRACOTTA,
            isUnlocked = loveTicket != null,
            unlockedDate = loveTicket?.let { shortDateFmt.format(Date(it.createdAt)) }.orEmpty(),
            sourceTicket = loveTicket
        )

        val voiceTicket = voiceTickets.firstOrNull()
        stamps += PassportStampEntry(
            id = "voice_seal",
            title = "Voice Seal",
            code = "AUDIO",
            detail = "Attach a tear-off voice memory to a ticket.",
            ink = TicketStampInk.FOREST,
            isUnlocked = voiceTicket != null,
            unlockedDate = voiceTicket?.let { shortDateFmt.format(Date(it.createdAt)) }.orEmpty(),
            sourceTicket = voiceTicket
        )

        val collectorTicket = active.takeIf { it.size >= 5 }?.sortedBy { it.createdAt }?.getOrNull(4)
        stamps += PassportStampEntry(
            id = "collector_5",
            title = "Shoebox",
            code = "FIVE+",
            detail = "Collect 5 saved tickets in your archive.",
            ink = TicketStampInk.SLATE,
            isUnlocked = active.size >= 5,
            unlockedDate = collectorTicket?.let { shortDateFmt.format(Date(it.createdAt)) }.orEmpty(),
            sourceTicket = collectorTicket
        )

        val albumTicket = active.firstOrNull { it.albumId != null }
        stamps += PassportStampEntry(
            id = "curator",
            title = "Curator",
            code = "ALBUMS",
            detail = "Create a scrapbook album and organize tickets.",
            ink = TicketStampInk.INDIGO,
            isUnlocked = albums.isNotEmpty(),
            unlockedDate = albums.firstOrNull()?.let { shortDateFmt.format(Date(it.createdAt)) }.orEmpty(),
            sourceTicket = albumTicket
        )

        val noteTicket = active.firstOrNull { it.backSideNote.isNotBlank() }
        stamps += PassportStampEntry(
            id = "journalist",
            title = "Back Note",
            code = "SCRIPT",
            detail = "Write a memory note on the back of a ticket.",
            ink = TicketStampInk.ESPRESSO,
            isUnlocked = noteTicket != null,
            unlockedDate = noteTicket?.let { shortDateFmt.format(Date(it.updatedAt)) }.orEmpty(),
            sourceTicket = noteTicket
        )

        // Add up to 8 unique destination visa stamps from real saved locations
        places.take(8).forEachIndexed { idx, place ->
            val src = active.firstOrNull { it.location.trim().equals(place, ignoreCase = true) }
            val ink = TicketStampInk.entries[(idx + 1) % TicketStampInk.entries.size]
            val cleanCode = place.uppercase(Locale.US).filter { it.isLetter() }.take(4).ifBlank { "STOP" }
            stamps += PassportStampEntry(
                id = "place_$cleanCode",
                title = place.take(16),
                code = cleanCode,
                detail = "Visited & ticketed in your archive.",
                ink = ink,
                isUnlocked = true,
                unlockedDate = src?.let { shortDateFmt.format(Date(it.createdAt)) }.orEmpty(),
                sourceTicket = src
            )
        }

        return PassportSummary(
            totalTickets = active.size,
            uniquePlaces = places.size,
            voiceNotesCount = voiceTickets.size,
            albumsCount = albums.size,
            monthStreak = streak,
            favoriteTemplate = favTemplate,
            stamps = stamps
        )
    }
}
