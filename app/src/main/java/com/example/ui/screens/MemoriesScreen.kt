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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.export.TicketExporter
import com.example.model.TicketDraft
import com.example.model.TicketTemplateType
import com.example.ui.components.DashedLineHorizontal
import com.example.ui.components.PaperGrainOverlay
import com.example.ui.components.ScaledTicketPreview
import com.example.ui.components.VintagePrimaryButton
import com.example.ui.scanner.TicketCodeScanner
import kotlinx.coroutines.launch

@Composable
fun MemoriesScreen(
    tickets: List<TicketDraft>,
    autoStartScan: Boolean = false,
    onAutoStartScanConsumed: () -> Unit = {},
    onCreateFirst: () -> Unit,
    onPreviewTicket: (TicketDraft) -> Unit,
    onEditTicket: (TicketDraft) -> Unit,
    onToggleFavorite: (TicketDraft) -> Unit,
    onDeleteTicket: (Long) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var pendingDeleteTicket by remember { mutableStateOf<TicketDraft?>(null) }
    var isSelectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var sheetRowsPerPage by remember { mutableIntStateOf(2) }
    var isExportingSheet by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    val categories = remember {
        listOf("All", "Favourites") + TicketTemplateType.entries.map { it.shortName }
    }

    val filtered = remember(tickets, searchQuery, selectedCategory) {
        val q = searchQuery.trim().lowercase()
        tickets
            .filter { ticket ->
                val matchesCat = when (selectedCategory) {
                    "All" -> true
                    "Favourites" -> ticket.isFavorite
                    else -> ticket.templateType.shortName == selectedCategory
                }
                val matchesQuery = q.isEmpty() ||
                    ticket.title.lowercase().contains(q) ||
                    ticket.names.lowercase().contains(q) ||
                    ticket.location.lowercase().contains(q) ||
                    ticket.message.lowercase().contains(q) ||
                    ticket.backSideNote.lowercase().contains(q) ||
                    ticket.serialNumber.lowercase().contains(q)
                matchesCat && matchesQuery
            }
            .sortedByDescending { it.createdAt }
    }
    val filteredRows = remember(filtered) { filtered.chunked(2) }

    fun toggleTicketSelection(id: Long) {
        selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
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

    fun exportSelectedSheet() {
        val chosen = tickets.filter { it.id in selectedIds }
        if (chosen.isEmpty()) {
            onShowMessage("Nothing Selected | Tap one or more tickets to build your print sheet.")
            return
        }
        scope.launch {
            isExportingSheet = true
            val result = TicketExporter.exportPrintSheetPdf(
                context = context,
                tickets = chosen,
                rowsPerPage = sheetRowsPerPage
            )
            isExportingSheet = false
            onShowMessage(result.displayMessage)
            if (result.success) {
                isSelectionMode = false
                selectedIds = emptySet()
            }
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

        if (tickets.isEmpty()) {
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
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 14.dp, bottom = if (isSelectionMode) 156.dp else 116.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Smooth pill search bar with QR Scanner & Print-Sheet toggle
                item(key = "memories_search_bar", contentType = "search") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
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

                        // Print Sheet Multi-Select Toggle
                        Surface(
                            shape = CircleShape,
                            color = if (isSelectionMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f),
                            border = BorderStroke(
                                1.dp,
                                if (isSelectionMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
                            )
                        ) {
                            IconButton(
                                onClick = {
                                    isSelectionMode = !isSelectionMode
                                    if (!isSelectionMode) selectedIds = emptySet()
                                },
                                modifier = Modifier.testTag("memories_print_sheet_toggle")
                            ) {
                                Icon(
                                    imageVector = if (isSelectionMode) Icons.Outlined.Close else Icons.Outlined.GridView,
                                    contentDescription = if (isSelectionMode) "Cancel print sheet selection" else "Create print sheet PDF",
                                    tint = if (isSelectionMode) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                item(key = "memories_categories", contentType = "chips") {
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
                }

                if (filteredRows.isEmpty()) {
                    item(key = "memories_empty", contentType = "empty") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(40.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "No tickets match this filter.",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    itemsIndexed(
                        items = filteredRows,
                        key = { _, row -> row.joinToString("_") { it.id.toString() } },
                        contentType = { _, _ -> "memory_row" }
                    ) { rowIndex, row ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                row.forEach { ticket ->
                                    val isSelected = ticket.id in selectedIds
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .testTag("saved_ticket_${ticket.id}")
                                            .clickable {
                                                if (isSelectionMode) {
                                                    toggleTicketSelection(ticket.id)
                                                } else {
                                                    onPreviewTicket(ticket)
                                                }
                                            }
                                            .padding(vertical = 2.dp)
                                    ) {
                                        Box {
                                            ScaledTicketPreview(draft = ticket)
                                            if (isSelectionMode) {
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .padding(8.dp)
                                                        .size(28.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            if (isSelected) MaterialTheme.colorScheme.primary
                                                            else MaterialTheme.colorScheme.background.copy(alpha = 0.88f)
                                                        )
                                                        .border(
                                                            2.dp,
                                                            if (isSelected) MaterialTheme.colorScheme.primary
                                                            else MaterialTheme.colorScheme.outline,
                                                            CircleShape
                                                        ),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    if (isSelected) {
                                                        Icon(
                                                            imageVector = Icons.Outlined.Check,
                                                            contentDescription = "Selected",
                                                            tint = MaterialTheme.colorScheme.onPrimary,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = ticket.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onBackground,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (ticket.hasVoiceNote) {
                                                Spacer(Modifier.width(4.dp))
                                                Icon(
                                                    imageVector = Icons.Outlined.GraphicEq,
                                                    contentDescription = "Has voice memory",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            }
                                        }
                                        if (!isSelectionMode) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceEvenly,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                IconButton(onClick = { onToggleFavorite(ticket) }) {
                                                    Icon(
                                                        imageVector = if (ticket.isFavorite) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                                                        contentDescription = "Favourite",
                                                        tint = if (ticket.isFavorite) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                                IconButton(onClick = { onEditTicket(ticket) }) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.Edit,
                                                        contentDescription = "Edit ticket",
                                                        tint = MaterialTheme.colorScheme.onBackground,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                                IconButton(onClick = { pendingDeleteTicket = ticket }) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.DeleteOutline,
                                                        contentDescription = "Delete ticket",
                                                        tint = MaterialTheme.colorScheme.error,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                if (row.size == 1) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                            if (rowIndex < filteredRows.lastIndex) {
                                Spacer(Modifier.height(14.dp))
                                DashedLineHorizontal(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                            }
                        }
                    }
                }
            }
        }

        // Bottom Multi-Select Print Sheet Export Bar
        AnimatedVisibility(
            visible = isSelectionMode,
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 92.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(2 to "2×2", 3 to "2×3").forEach { (rows, label) ->
                        val active = sheetRowsPerPage == rows
                        Surface(
                            modifier = Modifier
                                .clickable { sheetRowsPerPage = rows }
                                .testTag("print_grid_${rows}"),
                            shape = RoundedCornerShape(50),
                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    VintagePrimaryButton(
                        text = if (isExportingSheet) "Creating..." else "PDF (${selectedIds.size})",
                        icon = if (isExportingSheet) null else Icons.Outlined.PictureAsPdf,
                        enabled = !isExportingSheet && selectedIds.isNotEmpty(),
                        onClick = { exportSelectedSheet() },
                        testTag = "export_print_sheet_button"
                    )
                    if (isExportingSheet) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    }
                }
            }
        }
    }

    pendingDeleteTicket?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteTicket = null },
            title = { Text("Delete this ticket?", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Text(
                    "\"${target.title}\" will be removed from your saved collection.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteTicket(target.id)
                        pendingDeleteTicket = null
                    }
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
}
