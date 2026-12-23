package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.example.model.TicketDraft
import com.example.model.TicketMoodTag
import com.example.ui.components.PaperGrainOverlay
import com.example.ui.components.ScaledTicketPreview
import com.example.ui.theme.CourierPrimeFamily
import com.example.ui.theme.PlayfairDisplayFamily
import java.io.File
import java.io.FileOutputStream
import java.util.Calendar

/**
 * Interactive tappable story deck celebrating a collector's year in tickets.
 */
@Composable
fun TicketWrappedDialog(
    tickets: List<TicketDraft>,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val currentYear = remember { Calendar.getInstance().get(Calendar.YEAR) }
    val yearBuckets = remember(tickets) {
        tickets.groupBy { t ->
            Calendar.getInstance().apply { timeInMillis = t.createdAt }.get(Calendar.YEAR)
        }
    }
    val years = remember(yearBuckets) {
        yearBuckets.keys.sortedDescending().ifEmpty { listOf(currentYear) }
    }
    var selectedYear by remember { mutableIntStateOf(years.first()) }
    var slideIndex by remember { mutableIntStateOf(0) }
    val yearTickets = remember(yearBuckets, selectedYear, tickets) {
        yearBuckets[selectedYear] ?: tickets
    }

    val topCategory = remember(yearTickets) {
        yearTickets.groupingBy { it.templateType.shortName }.eachCount().maxByOrNull { it.value }
    }
    val topCity = remember(yearTickets) {
        yearTickets.map { it.location.trim() }.filter { it.isNotBlank() }
            .groupingBy { it }.eachCount().maxByOrNull { it.value }
    }
    val topFilter = remember(yearTickets) {
        yearTickets.groupingBy { it.effectivePhotoFilter.label }.eachCount().maxByOrNull { it.value }
    }
    val topPaper = remember(yearTickets) {
        yearTickets.groupingBy { it.paperTexture.label }.eachCount().maxByOrNull { it.value }
    }
    val moodCounts = remember(yearTickets) {
        yearTickets.filter { it.moodTag != TicketMoodTag.NONE }
            .groupingBy { it.moodTag }.eachCount()
            .entries.sortedByDescending { it.value }
    }
    val voiceCount = remember(yearTickets) { yearTickets.count { it.hasVoiceNote } }
    val doodleCount = remember(yearTickets) { yearTickets.count { it.hasDoodles } }
    val spotlight = remember(yearTickets) {
        yearTickets.firstOrNull { it.isFavorite } ?: yearTickets.firstOrNull()
    }

    val slideCount = 6

    val bgBrush = when (slideIndex) {
        0 -> Brush.verticalGradient(listOf(Color(0xFF3E2D22), Color(0xFF5A4030), Color(0xFF2D211A)))
        1 -> Brush.verticalGradient(listOf(Color(0xFF4A3129), Color(0xFF7D3B32), Color(0xFF3E2620)))
        2 -> Brush.verticalGradient(listOf(Color(0xFF2A3E57), Color(0xFF3E5978), Color(0xFF1F2F42)))
        3 -> Brush.verticalGradient(listOf(Color(0xFF3B5A45), Color(0xFF567A61), Color(0xFF263B2D)))
        4 -> Brush.verticalGradient(listOf(Color(0xFF5D3A4E), Color(0xFF8A5463), Color(0xFF3A2431)))
        else -> Brush.verticalGradient(listOf(Color(0xFF2B211A), Color(0xFF543C29), Color(0xFF2B211A)))
    }

    fun shareWrappedCard() {
        runCatching {
            val w = 1080
            val h = 1350
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val bg = Paint().apply { color = android.graphics.Color.parseColor("#3E2D22") }
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bg)
            val frame = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 4f
                color = android.graphics.Color.parseColor("#E7CFA8")
            }
            canvas.drawRoundRect(RectF(48f, 48f, w - 48f, h - 48f), 42f, 42f, frame)

            val gold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.parseColor("#E7CFA8")
                textSize = 32f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.MONOSPACE
            }
            val hero = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.parseColor("#FAF3EA")
                textSize = 112f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            }
            val sub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.parseColor("#EFE3D2")
                textSize = 42f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.SERIF
            }
            canvas.drawText("TICKET MEMORIES WRAPPED", w / 2f, 180f, gold)
            canvas.drawText("$selectedYear", w / 2f, 320f, hero)
            canvas.drawText("${yearTickets.size} Tickets Collected", w / 2f, 460f, sub)
            canvas.drawText("Top Style: ${topCategory?.key ?: "—"}", w / 2f, 600f, sub)
            canvas.drawText("Top Place: ${topCity?.key ?: "—"}", w / 2f, 690f, sub)
            canvas.drawText("Favorite Film: ${topFilter?.key ?: "Original"}", w / 2f, 780f, sub)
            canvas.drawText("Voice Stubs: $voiceCount · Doodles: $doodleCount", w / 2f, 890f, gold)
            if (moodCounts.isNotEmpty()) {
                canvas.drawText("Top Mood: ${moodCounts.first().key.label}", w / 2f, 1000f, sub)
            }
            canvas.drawText("ARCHIVE EDITION · $selectedYear", w / 2f, 1210f, gold)

            val file = File(File(context.cacheDir, "exports").apply { mkdirs() }, "wrapped_$selectedYear.png")
            FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 95, it) }
            bmp.recycle()
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, "My $selectedYear Ticket Memories Wrapped!")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share Wrapped Story"))
        }.onFailure {
            onShowMessage("Share Error | Could not create Wrapped card right now.")
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(bgBrush)
                .statusBarsPadding()
                .navigationBarsPadding()
                .pointerInput(slideIndex) {
                    detectTapGestures { offset ->
                        if (offset.x < size.width * 0.35f) {
                            if (slideIndex > 0) slideIndex -= 1
                        } else {
                            if (slideIndex < slideCount - 1) slideIndex += 1
                        }
                    }
                }
        ) {
            PaperGrainOverlay(
                modifier = Modifier.fillMaxSize(),
                dotColor = Color(0xFFFAF3EA).copy(alpha = 0.04f)
            )

            // Top progress bars + chrome
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    for (i in 0 until slideCount) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(3.dp)
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (i <= slideIndex) Color(0xFFE7CFA8)
                                    else Color(0xFFFAF3EA).copy(alpha = 0.28f)
                                )
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        years.take(4).forEach { y ->
                            val active = y == selectedYear
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (active) Color(0xFFE7CFA8) else Color(0xFFFAF3EA).copy(alpha = 0.14f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable {
                                        selectedYear = y
                                        slideIndex = 0
                                    }
                            ) {
                                Text(
                                    text = "$y",
                                    fontFamily = CourierPrimeFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (active) Color(0xFF2B211A) else Color(0xFFFAF3EA),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("wrapped_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Close Wrapped",
                            tint = Color(0xFFFAF3EA)
                        )
                    }
                }
            }

            // Story Slide Body
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .padding(horizontal = 30.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (slideIndex) {
                    0 -> {
                        Text(
                            text = "TICKET MEMORIES WRAPPED",
                            fontFamily = CourierPrimeFamily,
                            fontSize = 12.sp,
                            letterSpacing = 2.2.sp,
                            color = Color(0xFFE7CFA8)
                        )
                        Text(
                            text = "$selectedYear",
                            fontFamily = PlayfairDisplayFamily,
                            fontSize = 72.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFAF3EA)
                        )
                        Text(
                            text = "Every ticket stub, film grain & voice note from your year — collected.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color(0xFFEFE3D2).copy(alpha = 0.9f),
                            textAlign = TextAlign.Center
                        )
                    }
                    1 -> {
                        WrappedKicker("ARCHIVED THIS YEAR")
                        Text(
                            text = "${yearTickets.size}",
                            fontFamily = PlayfairDisplayFamily,
                            fontSize = 86.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFAF3EA)
                        )
                        Text(
                            text = "Memory Tickets Saved",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color(0xFFE7CFA8)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "${yearTickets.count { it.isFavorite }} favourites · $voiceCount voice notes · $doodleCount ink doodles",
                            fontFamily = CourierPrimeFamily,
                            fontSize = 12.sp,
                            color = Color(0xFFEFE3D2),
                            textAlign = TextAlign.Center
                        )
                    }
                    2 -> {
                        WrappedKicker("YOUR SIGNATURE STYLE")
                        Text(
                            text = topCategory?.key ?: "Cinema",
                            fontFamily = PlayfairDisplayFamily,
                            fontSize = 48.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFAF3EA),
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = if (topCategory != null) "${topCategory.value} stubs in this template" else "Ready for more memories",
                            fontFamily = CourierPrimeFamily,
                            fontSize = 12.sp,
                            color = Color(0xFFE7CFA8)
                        )
                        if (topCity != null) {
                            Spacer(Modifier.height(14.dp))
                            WrappedKicker("MOST-VISITED PLACE")
                            Text(
                                text = topCity.key,
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color(0xFFFAF3EA),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                    3 -> {
                        WrappedKicker("CRAFT & PAPER STOCK")
                        Text(
                            text = topFilter?.key ?: "Original",
                            fontFamily = PlayfairDisplayFamily,
                            fontSize = 48.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFAF3EA)
                        )
                        Text(
                            text = "Favorite film look",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(0xFFE7CFA8)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Preferred paper: ${topPaper?.key ?: "Smooth"}",
                            fontFamily = CourierPrimeFamily,
                            fontSize = 13.sp,
                            color = Color(0xFFEFE3D2)
                        )
                    }
                    4 -> {
                        WrappedKicker("YOUR MOOD PALETTE")
                        if (moodCounts.isEmpty()) {
                            Text(
                                text = "Add mood tags in the editor to unlock your color palette.",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color(0xFFFAF3EA),
                                textAlign = TextAlign.Center
                            )
                        } else {
                            moodCounts.take(4).forEach { (mood, count) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = mood.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = Color(0xFFFAF3EA),
                                        modifier = Modifier.width(88.dp)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(12.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(Color(0xFFFAF3EA).copy(alpha = 0.16f))
                                    ) {
                                        val frac = (count.toFloat() / moodCounts.first().value.toFloat()).coerceIn(0.12f, 1f)
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(frac)
                                                .fillMaxHeight()
                                                .clip(RoundedCornerShape(50))
                                                .background(mood.color)
                                        )
                                    }
                                    Text(
                                        text = "$count",
                                        fontFamily = CourierPrimeFamily,
                                        fontSize = 12.sp,
                                        color = Color(0xFFE7CFA8)
                                    )
                                }
                            }
                        }
                    }
                    else -> {
                        WrappedKicker("MEMORY SPOTLIGHT")
                        if (spotlight != null) {
                            Box(modifier = Modifier.width(230.dp).rotate(-2.5f)) {
                                ScaledTicketPreview(draft = spotlight, modifier = Modifier.fillMaxWidth())
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = spotlight.title,
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color(0xFFFAF3EA),
                                textAlign = TextAlign.Center
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { shareWrappedCard() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFE7CFA8),
                                contentColor = Color(0xFF2B211A)
                            ),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("wrapped_share_button")
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Share Story Card")
                        }
                    }
                }
            }

            // Bottom hint
            Text(
                text = if (slideIndex < slideCount - 1) "Tap right for next · ${slideIndex + 1}/$slideCount" else "Tap left to revisit · $slideCount/$slideCount",
                fontFamily = CourierPrimeFamily,
                fontSize = 10.sp,
                letterSpacing = 1.2.sp,
                color = Color(0xFFE7CFA8).copy(alpha = 0.72f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 22.dp)
            )
        }
    }
}

@Composable
private fun WrappedKicker(text: String) {
    Text(
        text = text,
        fontFamily = CourierPrimeFamily,
        fontSize = 11.sp,
        letterSpacing = 2.sp,
        color = Color(0xFFE7CFA8)
    )
}
