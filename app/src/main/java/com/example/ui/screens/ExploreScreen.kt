package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.ExploreCollection
import com.example.model.TicketDraft
import com.example.model.TicketTemplateType
import com.example.ui.components.DashedLineHorizontal
import com.example.ui.components.PaperGrainOverlay
import com.example.ui.components.ScaledTicketPreview

@Composable
fun ExploreScreen(
    onSelectTemplate: (TicketTemplateType) -> Unit,
    modifier: Modifier = Modifier,
    previewPhotoPath: String? = null,
    headerTitle: String = "Explore Designs",
    headerSubtitle: String = "15 handcrafted vintage ticket layouts ready for your moment."
) {
    var selectedCollection by remember { mutableStateOf(ExploreCollection.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    val focusManager = LocalFocusManager.current

    // Precompute preview drafts once per photoPath for silky-smooth scrolling
    val allPreviewDrafts = remember(previewPhotoPath) {
        val photos = if (previewPhotoPath != null) listOf(previewPhotoPath) else emptyList()
        TicketTemplateType.entries.associateWith { template ->
            TicketDraft.fromTemplate(
                template = template,
                initialPhotoPaths = photos,
                serialOverride = TicketDraft.stablePreviewSerial(template)
            )
        }
    }

    val filteredTemplates = remember(selectedCollection, searchQuery) {
        val q = searchQuery.trim().lowercase()
        TicketTemplateType.entries.filter { template ->
            if (selectedCollection !in template.collections) return@filter false
            if (q.isEmpty()) return@filter true
            val previewSerial = TicketDraft.stablePreviewSerial(template).lowercase()
            template.displayName.lowercase().contains(q) ||
                template.shortName.lowercase().contains(q) ||
                template.categoryLabel.lowercase().contains(q) ||
                template.tagline.lowercase().contains(q) ||
                template.defaultTitle.lowercase().contains(q) ||
                template.defaultNames.lowercase().contains(q) ||
                template.defaultLocation.lowercase().contains(q) ||
                template.defaultExtra.lowercase().contains(q) ||
                template.defaultMessage.lowercase().contains(q) ||
                template.serialPrefix.lowercase().contains(q) ||
                template.defaultTheme.label.lowercase().contains(q) ||
                template.defaultFont.label.lowercase().contains(q) ||
                previewSerial.contains(q) ||
                template.collections.any { it.label.lowercase().contains(q) }
        }
    }
    val templateRows = remember(filteredTemplates) { filteredTemplates.chunked(2) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        PaperGrainOverlay(
            modifier = Modifier.fillMaxSize(),
            dotColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.03f)
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 14.dp, bottom = 116.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Classic smooth pill search bar
            item(key = "explore_search_bar", contentType = "search") {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
                    shadowElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = "Search tickets",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 12.dp, vertical = 11.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = "Search tickets, categories, styles…",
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
                                    .testTag("explore_search_input")
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.testTag("explore_search_clear_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Clear search",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Classic category filter pills
            item(key = "explore_chips", contentType = "chips") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(ExploreCollection.entries, key = { it.name }) { collection ->
                        val selected = collection == selectedCollection
                        Surface(
                            modifier = Modifier
                                .testTag("explore_chip_${collection.name.lowercase()}")
                                .clip(RoundedCornerShape(50))
                                .clickable { selectedCollection = collection },
                            shape = RoundedCornerShape(50),
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            border = BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                            )
                        ) {
                            Text(
                                text = collection.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }

            if (templateRows.isEmpty()) {
                item(key = "explore_empty", contentType = "empty") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "No tickets match \"$searchQuery\".",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        TextButton(onClick = {
                            searchQuery = ""
                            selectedCollection = ExploreCollection.ALL
                        }) {
                            Text("Clear search", color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            // Classic card-less 2-column gallery directly on warm paper
            itemsIndexed(
                items = templateRows,
                key = { _, row -> row.joinToString("_") { it.name } },
                contentType = { _, _ -> "ticket_row" }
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
                        row.forEach { template ->
                            val previewDraft = allPreviewDrafts[template]
                                ?: remember(template, previewPhotoPath) {
                                    TicketDraft.fromTemplate(
                                        template = template,
                                        serialOverride = TicketDraft.stablePreviewSerial(template)
                                    )
                                }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .testTag("template_card_${template.name.lowercase()}")
                                    .clickable { onSelectTemplate(template) }
                                    .padding(vertical = 2.dp)
                            ) {
                                ScaledTicketPreview(draft = previewDraft)
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = template.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = template.categoryLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                        if (row.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                    if (rowIndex < templateRows.lastIndex) {
                        Spacer(Modifier.height(16.dp))
                        DashedLineHorizontal(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                    }
                }
            }
        }
    }
}
