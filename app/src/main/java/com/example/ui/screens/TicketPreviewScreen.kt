package com.example.ui.screens

import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.export.TicketExporter
import com.example.model.ExportFormat
import com.example.model.TicketDraft
import com.example.ui.components.CapturableTicketContainer
import com.example.ui.components.PaperGrainOverlay
import com.example.ui.components.VintageOutlinedButton
import com.example.ui.components.VintagePrimaryButton
import com.example.ui.components.captureViewToHighResBitmap
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun TicketPreviewScreen(
    draft: TicketDraft,
    defaultExportFormat: ExportFormat,
    onSave: () -> Unit,
    onEdit: () -> Unit,
    onToggleFavorite: () -> Unit,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var ticketHostView by remember { mutableStateOf<View?>(null) }
    var isExporting by remember { mutableStateOf(false) }
    var revealed by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(80)
        revealed = true
    }

    fun export(format: ExportFormat, shareAfter: Boolean = false) {
        val view = ticketHostView ?: run {
            onShowMessage("Ticket is still rendering, please try again.")
            return
        }
        scope.launch {
            isExporting = true
            val bitmap = captureViewToHighResBitmap(view, scaleFactor = 2.4f)
            if (bitmap == null) {
                isExporting = false
                onShowMessage("Could not capture ticket preview.")
                return@launch
            }
            val result = TicketExporter.saveAndPrepareShare(
                context = context,
                bitmap = bitmap,
                ticketTitle = draft.title,
                serialNumber = draft.serialNumber,
                format = format
            )
            bitmap.recycle()
            isExporting = false
            onShowMessage(result.displayMessage)
            if (shareAfter && result.success && result.shareUri != null && result.mimeType != null) {
                TicketExporter.launchShareSheet(context, result.shareUri, result.mimeType, draft.title)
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

        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("preview_back_button")) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Your Ticket",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = draft.serialNumber,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Row {
                    if (draft.id != 0L) {
                        IconButton(onClick = onToggleFavorite) {
                            Icon(
                                imageVector = if (draft.isFavorite) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = "Toggle favourite",
                                tint = if (draft.isFavorite) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                    IconButton(onClick = onEdit, modifier = Modifier.testTag("preview_edit_button")) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Edit ticket",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Vintage Ticket Slot Lip Decoration
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.55f)
                        .height(6.dp)
                        .background(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                            RoundedCornerShape(50)
                        )
                )
                Spacer(Modifier.height(14.dp))

                // Sliding collectible ticket print-out animation
                AnimatedVisibility(
                    visible = revealed,
                    enter = fadeIn() + slideInVertically(
                        initialOffsetY = { -it / 4 },
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessLow
                        )
                    )
                ) {
                    CapturableTicketContainer(
                        draft = draft,
                        onViewReady = { ticketHostView = it }
                    )
                }

                Spacer(Modifier.height(22.dp))

                // Export Actions Card
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "EXPORT & KEEP",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Spacer(Modifier.height(10.dp))

                        if (isExporting) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "Developing your ticket print...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                VintagePrimaryButton(
                                    text = "PNG",
                                    icon = Icons.Outlined.Download,
                                    onClick = { export(ExportFormat.PNG) },
                                    testTag = "export_png_button",
                                    modifier = Modifier.weight(1f)
                                )
                                VintageOutlinedButton(
                                    text = "JPEG",
                                    onClick = { export(ExportFormat.JPEG) },
                                    testTag = "export_jpeg_button",
                                    modifier = Modifier.weight(1f)
                                )
                                VintageOutlinedButton(
                                    text = "PDF",
                                    icon = Icons.Outlined.PictureAsPdf,
                                    onClick = { export(ExportFormat.PDF) },
                                    testTag = "export_pdf_button",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            VintageOutlinedButton(
                                text = "Share",
                                icon = Icons.Outlined.Share,
                                onClick = { export(defaultExportFormat, shareAfter = true) },
                                testTag = "preview_share_button",
                                modifier = Modifier.weight(1f)
                            )
                            VintagePrimaryButton(
                                text = if (draft.id == 0L) "Save Ticket" else "Update",
                                icon = Icons.Outlined.BookmarkBorder,
                                onClick = onSave,
                                testTag = "preview_save_button",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}
