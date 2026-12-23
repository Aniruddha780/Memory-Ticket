package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LibraryAdd
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.heightIn
import com.example.R
import com.example.model.AlbumAccentInk
import com.example.model.ScrapbookAlbum
import com.example.model.TicketDraft
import com.example.model.TicketMoodTag
import com.example.model.TicketTemplateType
import com.example.ui.components.AlbumEditorDialog
import com.example.ui.components.ImportTicketsToAlbumDialog
import com.example.ui.components.JoinSharedAlbumDialog
import com.example.ui.components.MemoriesAnalytics
import com.example.ui.components.MemoriesTerminusFooter
import com.example.ui.components.OnThisDayCard
import com.example.ui.components.PaperGrainOverlay
import com.example.ui.components.RailwayAlbumItem
import com.example.ui.components.RailwayTicketItem
import com.example.ui.components.ShareAlbumDialog
import com.example.ui.components.TicketDeleteAnimationOverlay
import com.example.ui.components.UpcomingCountdownStrip
import com.example.ui.components.VintagePrimaryButton
import com.example.ui.components.albumIconForKey
import com.example.ui.scanner.TicketCodeScanner
import com.example.ui.theme.CourierPrimeFamily

private sealed class MemoriesRailEntry(val sortTimestamp: Long, val itemKey: String) {
    data class TicketStation(val ticket: TicketDraft) :
        MemoriesRailEntry(ticket.createdAt, "rail_ticket_${ticket.id}")

    data class AlbumStation(
        val album: ScrapbookAlbum,
        val ticketCount: Int,
        val coverTickets: List<TicketDraft>
    ) : MemoriesRailEntry(album.updatedAt, "rail_album_${album.id}")
}

@Composable
fun MemoriesScreen(
    tickets: List<TicketDraft>,
    albums: List<ScrapbookAlbum> = emptyList(),
    autoStartScan: Boolean = false,
    onAutoStartScanConsumed: () -> Unit = {},
    onCreateFirst: () -> Unit,
    onPreviewTicket: (TicketDraft) -> Unit,
    onEditTicket: (TicketDraft) -> Unit,
    onToggleFavorite: (TicketDraft) -> Unit,
    onDeleteTicket: (Long) -> Unit,
    onSaveAlbum: (String, String, AlbumAccentInk, String, Long, (Long) -> Unit) -> Unit = { _, _, _, _, _, _ -> },
    onImportTicketsToAlbum: (Set<Long>, Long) -> Unit = { _, _ -> },
    onDeleteAlbum: (ScrapbookAlbum) -> Unit = {},
    onDuplicateAlbum: (ScrapbookAlbum) -> Unit = {},
    onDownloadTickets: (List<TicketDraft>) -> Unit = {},
    onArchiveTickets: (Set<Long>) -> Unit = {},
    onShareTickets: (List<TicketDraft>) -> Unit = {},
    onMoveTicketsToAlbum: (Set<Long>) -> Unit = {},
    onDuplicateTickets: (Set<Long>) -> Unit = {},
    onMarkEventCompleted: (TicketDraft) -> Unit = {},
    onOpenWrapped: () -> Unit = {},
    onCacheCoordinates: (Long, Double, Double) -> Unit = { _, _, _ -> },
    selectedIds: Set<Long> = emptySet(),
    onSelectedIdsChange: (Set<Long>) -> Unit = {},
    isSignedIn: Boolean = false,
    onSignInWithGoogle: () -> Unit = {},
    onPublishSharedAlbum: (ScrapbookAlbum, (ScrapbookAlbum?) -> Unit) -> Unit = { _, done -> done(null) },
    onJoinSharedAlbum: (String, (ScrapbookAlbum?) -> Unit) -> Unit = { _, done -> done(null) },
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var selectedMood by remember { mutableStateOf<TicketMoodTag?>(null) }
    var selectedAlbumId by remember { mutableStateOf<Long?>(null) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showAlbumEditor by remember { mutableStateOf(false) }
    var importTargetAlbum by remember { mutableStateOf<ScrapbookAlbum?>(null) }
    var shareTargetAlbum by remember { mutableStateOf<ScrapbookAlbum?>(null) }
    var editingAlbum by remember { mutableStateOf<ScrapbookAlbum?>(null) }
    var pendingDeleteAlbum by remember { mutableStateOf<ScrapbookAlbum?>(null) }
    var pendingDeleteTicket by remember { mutableStateOf<TicketDraft?>(null) }
    var animatingDeleteTicket by remember { mutableStateOf<TicketDraft?>(null) }
    var showJoinAlbumDialog by remember { mutableStateOf(false) }
    var isSharedAlbumBusy by remember { mutableStateOf(false) }

    val isSelectionMode = selectedIds.isNotEmpty()
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    val activeAlbum = remember(albums, selectedAlbumId) {
        selectedAlbumId?.let { id -> albums.firstOrNull { it.id == id } }
    }
    BackHandler(enabled = isSelectionMode) {
        onSelectedIdsChange(emptySet())
    }
    BackHandler(enabled = !isSelectionMode && activeAlbum != null) {
        selectedAlbumId = null
        onSelectedIdsChange(emptySet())
    }

    val categories = remember {
        listOf("All", "Favourites") + TicketTemplateType.entries.map { it.shortName }
    }

    val onThisDayMatch = remember(tickets) {
        MemoriesAnalytics.findOnThisDayMatches(tickets).firstOrNull()
    }
    val upcomingTickets = remember(tickets) {
        MemoriesAnalytics.findUpcomingEventAlerts(tickets)
    }

    val filtered = remember(tickets, searchQuery, selectedCategory, selectedMood, activeAlbum) {
        val q = searchQuery.trim().lowercase()
        tickets
            .filter { ticket ->
                val matchesAlbum = activeAlbum == null || ticket.albumId == activeAlbum.id
                val matchesCat = when (selectedCategory) {
                    "All" -> true
                    "Favourites" -> ticket.isFavorite
                    else -> ticket.templateType.shortName == selectedCategory
                }
                val matchesMood = selectedMood == null || ticket.moodTag == selectedMood
                val matchesQuery = q.isEmpty() ||
                    ticket.title.lowercase().contains(q) ||
                    ticket.names.lowercase().contains(q) ||
                    ticket.location.lowercase().contains(q) ||
                    ticket.message.lowercase().contains(q) ||
                    ticket.backSideNote.lowercase().contains(q) ||
                    ticket.serialNumber.lowercase().contains(q)
                matchesAlbum && matchesCat && matchesMood && matchesQuery
            }
            .sortedByDescending { it.createdAt }
    }
    val railEntries = remember(filtered, albums, tickets, searchQuery, selectedCategory, selectedMood, activeAlbum) {
        val entries = mutableListOf<MemoriesRailEntry>()
        if (activeAlbum == null && selectedCategory == "All" && selectedMood == null) {
            val q = searchQuery.trim().lowercase()
            albums
                .filter { q.isEmpty() || it.name.lowercase().contains(q) }
                .forEach { album ->
                    val inside = tickets
                        .filter { it.albumId == album.id }
                        .sortedByDescending { it.createdAt }
                    entries.add(
                        MemoriesRailEntry.AlbumStation(
                            album = album,
                            ticketCount = inside.size,
                            coverTickets = inside.take(2)
                        )
                    )
                }
        }
        filtered.forEach { ticket ->
            entries.add(MemoriesRailEntry.TicketStation(ticket))
        }
        entries.sortedByDescending { it.sortTimestamp }
    }
    val railListState = rememberLazyListState()

    fun toggleTicketSelection(id: Long) {
        onSelectedIdsChange(if (id in selectedIds) selectedIds - id else selectedIds + id)
    }

    fun startQrScan() {
        TicketCodeScanner.scan(
            context = context,
            onCodeScanned = { rawCode ->
                val matched = TicketCodeScanner.findTicketByScannedCode(tickets, rawCode)
                if (matched != null) {
                    onPreviewTicket(matched)
                } else {
                    onShowMessage("No Match Found | Could not find a saved ticket for code \"$rawCode\".")
                }
            },
            onError = { message ->
                onShowMessage(message)
            }
        )
    }

    LaunchedEffect(autoStartScan) {
        if (autoStartScan) {
            onAutoStartScanConsumed()
            startQrScan()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        PaperGrainOverlay(
            modifier = Modifier.fillMaxSize(),
            dotColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.03f)
        )

        if (tickets.isEmpty() && albums.isEmpty() && activeAlbum == null) {
            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 14.dp, end = 12.dp)
                ) {
                    IconButton(
                        onClick = { showOverflowMenu = true },
                        modifier = Modifier.testTag("memories_overflow_menu_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = "More options",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    DropdownMenu(
                        expanded = showOverflowMenu,
                        onDismissRequest = { showOverflowMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Select all") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.SelectAll,
                                    contentDescription = null
                                )
                            },
                            onClick = {
                                showOverflowMenu = false
                                onShowMessage("No tickets yet | Create a ticket first to select all.")
                            },
                            modifier = Modifier.testTag("memories_menu_select_all")
                        )
                        DropdownMenuItem(
                            text = { Text("Create album") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.CreateNewFolder,
                                    contentDescription = null
                                )
                            },
                            onClick = {
                                showOverflowMenu = false
                                editingAlbum = null
                                showAlbumEditor = true
                            },
                            modifier = Modifier.testTag("memories_menu_create_album")
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 36.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ConfirmationNumber,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier
                                .padding(22.dp)
                                .size(44.dp)
                        )
                    }
                    Spacer(Modifier.height(22.dp))
                    Text(
                        text = stringResource(R.string.empty_memories_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.empty_memories_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(24.dp))
                    VintagePrimaryButton(
                        text = stringResource(R.string.action_create_first),
                        onClick = onCreateFirst,
                        testTag = "empty_create_first_button",
                        modifier = Modifier.fillMaxWidth(0.84f)
                    )
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header: Search Bar + Passport + Print Sheet toggle (or Album detail header)
                Spacer(Modifier.height(14.dp))
                if (activeAlbum != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(
                            onClick = {
                                selectedAlbumId = null
                                onSelectedIdsChange(emptySet())
                            },
                            modifier = Modifier.testTag("album_detail_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = "Back to albums",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(activeAlbum.accentInk.color.copy(alpha = 0.16f))
                                .border(1.dp, activeAlbum.accentInk.color.copy(alpha = 0.4f), RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = albumIconForKey(activeAlbum.iconKey),
                                contentDescription = activeAlbum.name,
                                tint = activeAlbum.accentInk.color,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeAlbum.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${filtered.size} ticket${if (filtered.size == 1) "" else "s"}" +
                                    if (activeAlbum.subtitle.isNotBlank()) " · ${activeAlbum.subtitle}" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { importTargetAlbum = activeAlbum },
                            modifier = Modifier.testTag("album_detail_import_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LibraryAdd,
                                contentDescription = "Import tickets to album",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = { shareTargetAlbum = activeAlbum },
                            modifier = Modifier.testTag("album_detail_share_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Share,
                                contentDescription = "Share album with invite code",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = {
                                editingAlbum = activeAlbum
                                showAlbumEditor = true
                            },
                            modifier = Modifier.testTag("album_detail_edit_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = "Edit album",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        IconButton(
                            onClick = { pendingDeleteAlbum = activeAlbum },
                            modifier = Modifier.testTag("album_detail_delete_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Delete album",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                } else if (isSelectionMode) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .testTag("memories_selection_header")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 18.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${selectedIds.size} selected",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = { onSelectedIdsChange(emptySet()) },
                                modifier = Modifier.testTag("memories_selection_clear_button")
                            ) {
                                Text("Clear", color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
                            shadowElevation = 1.dp,
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Search,
                                    contentDescription = "Search",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(19.dp)
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 10.dp, vertical = 11.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (searchQuery.isEmpty()) {
                                        Text(
                                            text = "Search memories…",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    BasicTextField(
                                        value = searchQuery,
                                        onValueChange = { searchQuery = it },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                                            color = MaterialTheme.colorScheme.onBackground
                                        ),
                                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("memories_search_input")
                                    )
                                }
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = { searchQuery = "" },
                                        modifier = Modifier.testTag("memories_search_clear_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Close,
                                            contentDescription = "Clear search",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                } else {
                                    IconButton(
                                        onClick = { startQrScan() },
                                        modifier = Modifier.testTag("memories_scan_qr_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.QrCodeScanner,
                                            contentDescription = "Scan ticket QR or barcode",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Box {
                            IconButton(
                                onClick = { showOverflowMenu = true },
                                modifier = Modifier.testTag("memories_overflow_menu_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.MoreVert,
                                    contentDescription = "More options",
                                    tint = MaterialTheme.colorScheme.onBackground
                                )
                            }
                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Select all") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.SelectAll,
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        val allIds = filtered.map { it.id }.toSet()
                                        if (allIds.isEmpty()) {
                                            onShowMessage("No tickets | No visible tickets to select.")
                                        } else {
                                            onSelectedIdsChange(allIds)
                                        }
                                    },
                                    modifier = Modifier.testTag("memories_menu_select_all")
                                )
                                DropdownMenuItem(
                                    text = { Text("Create album") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.CreateNewFolder,
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        editingAlbum = null
                                        showAlbumEditor = true
                                    },
                                    modifier = Modifier.testTag("memories_menu_create_album")
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                }

                // Upcoming event countdown strip across views when not inside album detail
                if (activeAlbum == null && upcomingTickets.isNotEmpty()) {
                    UpcomingCountdownStrip(
                        upcomingTickets = upcomingTickets.map { it.first },
                        onOpenTicket = onPreviewTicket,
                        onMarkMemory = onMarkEventCompleted
                    )
                }

                val albumTotalCount = remember(tickets, activeAlbum) {
                    activeAlbum?.let { alb -> tickets.count { it.albumId == alb.id } } ?: 0
                }
                if (activeAlbum != null && albumTotalCount == 0) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 36.dp)
                            .padding(bottom = 104.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PhotoLibrary,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .padding(20.dp)
                                    .size(40.dp)
                            )
                        }
                        Spacer(Modifier.height(18.dp))
                        Text(
                            text = "No photo present",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(18.dp))
                        VintagePrimaryButton(
                            text = "Import",
                            onClick = { importTargetAlbum = activeAlbum },
                            testTag = "album_empty_import_button",
                            modifier = Modifier.fillMaxWidth(0.62f)
                        )
                    }
                } else {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        LazyColumn(
                            state = railListState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(top = 4.dp, bottom = if (isSelectionMode) 156.dp else 116.dp),
                            verticalArrangement = Arrangement.spacedBy(0.dp)
                        ) {
                // On This Day throwback banner inside Rail view when browsing all tickets
                if (activeAlbum == null && selectedCategory == "All" && searchQuery.isBlank() && onThisDayMatch != null) {
                    item(key = "memories_on_this_day", contentType = "otd") {
                        OnThisDayCard(
                            match = onThisDayMatch,
                            onOpenTicket = onPreviewTicket,
                            modifier = Modifier
                                .padding(horizontal = 20.dp)
                                .padding(bottom = 14.dp)
                        )
                    }
                }

                item(key = "memories_categories", contentType = "chips") {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(bottom = 10.dp)
                    ) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(categories, key = { it }) { cat ->
                                val selected = cat == selectedCategory
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .clickable { selectedCategory = cat },
                                    shape = RoundedCornerShape(50),
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                                    )
                                ) {
                                    Text(
                                        text = cat,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }

                        // Color-coded Mood Filters + Yearly Wrapped Shortcut
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            item(key = "wrapped_pill") {
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .clickable(onClick = onOpenWrapped)
                                        .testTag("memories_wrapped_chip"),
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.AutoAwesome,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            text = "Wrapped",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                            items(
                                TicketMoodTag.entries.filter { it != TicketMoodTag.NONE },
                                key = { "mood_${it.name}" }
                            ) { mood ->
                                val active = selectedMood == mood
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .clickable { selectedMood = if (active) null else mood }
                                        .testTag("memories_mood_${mood.name.lowercase()}"),
                                    shape = RoundedCornerShape(50),
                                    color = if (active) mood.color.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (active) mood.color else MaterialTheme.colorScheme.outlineVariant
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(mood.color)
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            text = mood.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (active) mood.color else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (railEntries.isEmpty()) {
                    item(key = "memories_empty", contentType = "empty") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(40.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "No memories match this filter.",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    itemsIndexed(
                        items = railEntries,
                        key = { _, entry -> entry.itemKey },
                        contentType = { _, entry ->
                            when (entry) {
                                is MemoriesRailEntry.AlbumStation -> "railway_album"
                                is MemoriesRailEntry.TicketStation -> "railway_ticket"
                            }
                        }
                    ) { index, entry ->
                        when (entry) {
                            is MemoriesRailEntry.AlbumStation -> {
                                val album = entry.album
                                RailwayAlbumItem(
                                    album = album,
                                    coverTickets = entry.coverTickets,
                                    ticketCount = entry.ticketCount,
                                    index = index,
                                    totalCount = railEntries.size,
                                    onOpenAlbum = {
                                        selectedAlbumId = album.id
                                        selectedCategory = "All"
                                        selectedMood = null
                                        searchQuery = ""
                                        onSelectedIdsChange(emptySet())
                                    },
                                    onEditAlbum = {
                                        editingAlbum = album
                                        showAlbumEditor = true
                                    },
                                    onImportTickets = { importTargetAlbum = album },
                                    onDownloadAlbum = {
                                        val inside = tickets.filter { it.albumId == album.id }
                                        onDownloadTickets(inside)
                                    },
                                    onArchiveAlbum = {
                                        val insideIds = tickets.filter { it.albumId == album.id }.map { it.id }.toSet()
                                        onArchiveTickets(insideIds)
                                    },
                                    onShareAlbum = { shareTargetAlbum = album },
                                    onDuplicateAlbum = { onDuplicateAlbum(album) },
                                    onDeleteAlbum = { pendingDeleteAlbum = album }
                                )
                            }

                            is MemoriesRailEntry.TicketStation -> {
                                val ticket = entry.ticket
                                RailwayTicketItem(
                                    ticket = ticket,
                                    index = index,
                                    totalCount = railEntries.size,
                                    isSelectionMode = isSelectionMode,
                                    isSelected = ticket.id in selectedIds,
                                    onTicketClick = {
                                        if (isSelectionMode) {
                                            toggleTicketSelection(ticket.id)
                                        } else {
                                            onPreviewTicket(ticket)
                                        }
                                    },
                                    onTicketLongClick = {
                                        if (ticket.id !in selectedIds) {
                                            onSelectedIdsChange(selectedIds + ticket.id)
                                        }
                                    },
                                    onToggleFavorite = { onToggleFavorite(ticket) },
                                    onEditTicket = { onEditTicket(ticket) },
                                    onDownloadTicket = { onDownloadTickets(listOf(ticket)) },
                                    onArchiveTicket = { onArchiveTickets(setOf(ticket.id)) },
                                    onShareTicket = { onShareTickets(listOf(ticket)) },
                                    onMoveTicketToAlbum = { onMoveTicketsToAlbum(setOf(ticket.id)) },
                                    onDuplicateTicket = { onDuplicateTickets(setOf(ticket.id)) },
                                    onDeleteTicket = { pendingDeleteTicket = ticket }
                                )
                            }
                        }
                    }

                    item(key = "memories_terminus_footer", contentType = "terminus_footer") {
                        val subtitle = "${railEntries.size} STOP${if (railEntries.size == 1) "" else "S"} · HERITAGE LINE"
                        MemoriesTerminusFooter(stationSubtitle = subtitle)
                    }
                }
            }
                    }
        }
        }
    }
    }

    pendingDeleteTicket?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteTicket = null },
            title = { Text("Move ticket to Recycle Bin?", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Text(
                    "\"${target.title}\" will be torn and moved to the Recycle Bin for 30 days.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeleteTicket = null
                        animatingDeleteTicket = target
                    },
                    modifier = Modifier.testTag("confirm_delete_ticket_button")
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteTicket = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    animatingDeleteTicket?.let { target ->
        TicketDeleteAnimationOverlay(
            ticket = target,
            onAnimationComplete = {
                animatingDeleteTicket = null
                onDeleteTicket(target.id)
            }
        )
    }

    if (showAlbumEditor) {
        AlbumEditorDialog(
            existing = editingAlbum,
            onDismiss = {
                showAlbumEditor = false
                editingAlbum = null
            },
            onSave = { name, subtitle, accent, iconKey ->
                val isCreating = editingAlbum == null
                val targetId = editingAlbum?.id ?: 0L
                onSaveAlbum(name, subtitle, accent, iconKey, targetId) { savedId ->
                    if (isCreating && savedId > 0L) {
                        selectedAlbumId = savedId
                        selectedCategory = "All"
                        selectedMood = null
                        searchQuery = ""
                        onSelectedIdsChange(emptySet())
                    }
                }
                showAlbumEditor = false
                editingAlbum = null
            }
        )
    }

    importTargetAlbum?.let { target ->
        ImportTicketsToAlbumDialog(
            tickets = tickets,
            albumId = target.id,
            albumName = target.name,
            onImport = { chosenIds ->
                onImportTicketsToAlbum(chosenIds, target.id)
                importTargetAlbum = null
            },
            onDismiss = { importTargetAlbum = null }
        )
    }

    pendingDeleteAlbum?.let { album ->
        AlertDialog(
            onDismissRequest = { pendingDeleteAlbum = null },
            title = { Text("Delete album?", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Text(
                    "Remove \"${album.name}\"? Your saved tickets inside it will stay safe in All Memories.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeleteAlbum = null
                        selectedAlbumId = null
                        onDeleteAlbum(album)
                    },
                    modifier = Modifier.testTag("confirm_delete_album_button")
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteAlbum = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showJoinAlbumDialog) {
        JoinSharedAlbumDialog(
            isBusy = isSharedAlbumBusy,
            isSignedIn = isSignedIn,
            onSignIn = onSignInWithGoogle,
            onJoin = { code ->
                isSharedAlbumBusy = true
                onJoinSharedAlbum(code) { joinedAlbum ->
                    isSharedAlbumBusy = false
                    if (joinedAlbum != null) {
                        showJoinAlbumDialog = false
                        selectedAlbumId = joinedAlbum.id
                    }
                }
            },
            onDismiss = { showJoinAlbumDialog = false }
        )
    }

    shareTargetAlbum?.let { target ->
        ShareAlbumDialog(
            album = target,
            isBusy = isSharedAlbumBusy,
            isSignedIn = isSignedIn,
            onSignIn = onSignInWithGoogle,
            onPublishShare = {
                isSharedAlbumBusy = true
                onPublishSharedAlbum(target) {
                    isSharedAlbumBusy = false
                }
            },
            onShowMessage = onShowMessage,
            onDismiss = { shareTargetAlbum = null }
        )
    }
}
