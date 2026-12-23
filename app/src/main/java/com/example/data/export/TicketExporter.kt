package com.example.data.export

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.data.audio.formatVoiceDuration
import com.example.model.ExportFormat
import com.example.model.TicketDraft
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class ExportResult(
    val success: Boolean,
    val displayMessage: String,
    val shareUri: Uri? = null,
    val mimeType: String? = null
)

object TicketExporter {

    suspend fun saveAndPrepareShare(
        context: Context,
        bitmap: Bitmap,
        ticketTitle: String,
        serialNumber: String,
        format: ExportFormat
    ): ExportResult = withContext(Dispatchers.IO) {
        val safeName = buildString {
            append("ticket_")
            append(ticketTitle.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').take(28))
            if (isNotEmpty()) append("_")
            append(serialNumber.lowercase().replace(Regex("[^a-z0-9]+"), ""))
        }
        val fileName = "$safeName.${format.extension}"

        runCatching {
            // Prepare cache copy for instant sharing via FileProvider
            val exportsDir = File(context.cacheDir, "exports").apply { if (!exists()) mkdirs() }
            val cacheFile = File(exportsDir, fileName)
            writeFormattedFile(cacheFile, bitmap, format)

            val shareUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                cacheFile
            )

            // Save permanently to MediaStore so users find it in Gallery / Downloads
            saveToMediaStore(context, cacheFile, fileName, format)

            ExportResult(
                success = true,
                displayMessage = if (format == ExportFormat.PDF) {
                    "Ticket Downloaded | Saved ${format.label} copy to Documents/Ticket Memories ($fileName)."
                } else {
                    "Ticket Downloaded | Saved ${format.label} print to Gallery/Ticket Memories."
                },
                shareUri = shareUri,
                mimeType = format.mimeType
            )
        }.getOrElse { err ->
            ExportResult(
                success = false,
                displayMessage = "Download Failed | ${err.localizedMessage ?: "Please check storage permissions and try again."}"
            )
        }
    }

    fun buildShareText(draft: TicketDraft): String = buildString {
        appendLine("🎟 ${draft.title.ifBlank { draft.templateType.displayName }}")
        if (draft.names.isNotBlank()) {
            appendLine(draft.names)
        }
        val dateTime = listOf(draft.dateText, draft.timeText)
            .filter { it.isNotBlank() }
            .joinToString(" · ")
        if (dateTime.isNotBlank()) {
            appendLine("Date & Time: $dateTime")
        }
        if (draft.location.isNotBlank()) {
            appendLine("Location: ${draft.location}")
        }
        if (draft.extraDetail.isNotBlank()) {
            appendLine(draft.extraDetail)
        }
        if (draft.message.isNotBlank()) {
            appendLine()
            appendLine("\"${draft.message.trim()}\"")
        }
        if (draft.hasVoiceNote) {
            appendLine()
            appendLine("Voice Memory Attached (${formatVoiceDuration(draft.voiceNoteDurationMs)})")
        }
        appendLine()
        append("Ticket Code: ${draft.serialNumber}")
    }

    fun launchShareSheet(
        context: Context,
        uri: Uri,
        mimeType: String,
        title: String,
        detailedText: String
    ) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Ticket Memory — $title")
            putExtra(Intent.EXTRA_TEXT, detailedText)
            clipData = ClipData.newRawUri(title.ifBlank { "Ticket Memory" }, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Share ticket memory").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(chooser)
    }

    private fun writeFormattedFile(target: File, bitmap: Bitmap, format: ExportFormat) {
        when (format) {
            ExportFormat.PNG -> {
                FileOutputStream(target).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
            }
            ExportFormat.JPEG -> {
                // Flatten onto creamy paper background so no black edges appear
                val flat = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(flat)
                canvas.drawColor(Color.parseColor("#FAF8F5"))
                canvas.drawBitmap(bitmap, 0f, 0f, null)
                FileOutputStream(target).use { out ->
                    flat.compress(Bitmap.CompressFormat.JPEG, 95, out)
                }
                flat.recycle()
            }
            ExportFormat.PDF -> {
                val margin = 48
                val pageWidth = bitmap.width + margin * 2
                val pageHeight = bitmap.height + margin * 2
                val doc = PdfDocument()
                val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
                val page = doc.startPage(pageInfo)
                page.canvas.drawColor(Color.parseColor("#FAF8F5"))
                val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                page.canvas.drawBitmap(bitmap, margin.toFloat(), margin.toFloat(), paint)
                doc.finishPage(page)
                FileOutputStream(target).use { out -> doc.writeTo(out) }
                doc.close()
            }
        }
    }

    private fun saveToMediaStore(
        context: Context,
        sourceFile: File,
        fileName: String,
        format: ExportFormat
    ) {
        val resolver = context.contentResolver
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val collection = if (format == ExportFormat.PDF) {
                MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            }
            val relPath = if (format == ExportFormat.PDF) {
                "${Environment.DIRECTORY_DOCUMENTS}/Ticket Memories"
            } else {
                "${Environment.DIRECTORY_PICTURES}/Ticket Memories"
            }
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, format.mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relPath)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = resolver.insert(collection, values) ?: return
            resolver.openOutputStream(uri)?.use { out ->
                sourceFile.inputStream().use { input -> input.copyTo(out) }
            }
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        } else {
            @Suppress("DEPRECATION")
            val dir = if (format == ExportFormat.PDF) {
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
            } else {
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
            }
            val appDir = File(dir, "Ticket Memories").apply { if (!exists()) mkdirs() }
            sourceFile.copyTo(File(appDir, fileName), overwrite = true)
        }
    }

    /**
     * Generates a paginated A4 print-sheet PDF (595 x 842 pts) arranging multiple tickets
     * per page in either 2x2 (4/page) or 2x3 (6/page) grid with dashed scissor cut guides.
     */
    suspend fun exportPrintSheetPdf(
        context: Context,
        tickets: List<TicketDraft>,
        rowsPerPage: Int
    ): ExportResult = withContext(Dispatchers.IO) {
        if (tickets.isEmpty()) {
            return@withContext ExportResult(
                success = false,
                displayMessage = "Nothing Selected | Choose at least one saved ticket to create a print sheet."
            )
        }
        val columns = 2
        val safeRows = if (rowsPerPage >= 3) 3 else 2
        val perPage = columns * safeRows
        val pageWidth = 595
        val pageHeight = 842
        val outerMargin = 28f
        val gap = 14f
        val cellWidth = (pageWidth - outerMargin * 2 - gap * (columns - 1)) / columns
        val cellHeight = (pageHeight - outerMargin * 2 - gap * (safeRows - 1)) / safeRows

        val fileName = "ticket_sheet_${columns}x${safeRows}_${System.currentTimeMillis()}.pdf"
        runCatching {
            val exportsDir = File(context.cacheDir, "exports").apply { if (!exists()) mkdirs() }
            val cacheFile = File(exportsDir, fileName)
            val doc = PdfDocument()
            val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#9C8B7A")
                style = Paint.Style.STROKE
                strokeWidth = 0.8f
                pathEffect = android.graphics.DashPathEffect(floatArrayOf(6f, 4f), 0f)
            }
            val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

            val pages = tickets.chunked(perPage)
            pages.forEachIndexed { pageIndex, pageTickets ->
                val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIndex + 1).create()
                val page = doc.startPage(pageInfo)
                val canvas = page.canvas
                canvas.drawColor(Color.parseColor("#FAF8F5"))

                pageTickets.forEachIndexed { idx, ticket ->
                    val col = idx % columns
                    val row = idx / columns
                    val left = outerMargin + col * (cellWidth + gap)
                    val top = outerMargin + row * (cellHeight + gap)
                    val right = left + cellWidth
                    val bottom = top + cellHeight

                    // Dashed cut guide box
                    canvas.drawRect(left - 3f, top - 3f, right + 3f, bottom + 3f, dashPaint)

                    val cardBitmap = renderPrintCardBitmap(
                        context = context,
                        draft = ticket,
                        widthPx = (cellWidth * 2.5f).toInt(),
                        heightPx = (cellHeight * 2.5f).toInt()
                    )
                    val dest = android.graphics.RectF(left, top, right, bottom)
                    canvas.drawBitmap(cardBitmap, null, dest, bitmapPaint)
                    cardBitmap.recycle()
                }
                doc.finishPage(page)
            }

            FileOutputStream(cacheFile).use { out -> doc.writeTo(out) }
            doc.close()

            saveToMediaStore(context, cacheFile, fileName, ExportFormat.PDF)
            val shareUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                cacheFile
            )
            ExportResult(
                success = true,
                displayMessage = "Print Sheet Ready | Saved ${tickets.size} tickets (${columns}×${safeRows}) to Documents/Ticket Memories.",
                shareUri = shareUri,
                mimeType = ExportFormat.PDF.mimeType
            )
        }.getOrElse { err ->
            ExportResult(
                success = false,
                displayMessage = "Sheet Export Failed | ${err.localizedMessage ?: "Please try again."}"
            )
        }
    }

    /**
     * Saves every selected ticket to the device Gallery as high-resolution PNG images.
     * User-facing messages intentionally omit the format name.
     */
    suspend fun saveTicketsAsPngBatch(
        context: Context,
        tickets: List<TicketDraft>
    ): ExportResult = withContext(Dispatchers.IO) {
        if (tickets.isEmpty()) {
            return@withContext ExportResult(
                success = false,
                displayMessage = "Nothing Selected | Long-press a ticket to select one or more memories."
            )
        }
        runCatching {
            val exportsDir = File(context.cacheDir, "exports").apply { if (!exists()) mkdirs() }
            var savedCount = 0
            tickets.forEach { ticket ->
                val safeTitle = ticket.title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').take(28)
                val safeSerial = ticket.serialNumber.lowercase().replace(Regex("[^a-z0-9]+"), "")
                val fileName = "ticket_${if (safeTitle.isNotEmpty()) "${safeTitle}_" else ""}${safeSerial.ifEmpty { ticket.id.toString() }}.png"
                val cacheFile = File(exportsDir, fileName)
                val bitmap = renderPrintCardBitmap(
                    context = context,
                    draft = ticket,
                    widthPx = 960,
                    heightPx = 1360
                )
                writeFormattedFile(cacheFile, bitmap, ExportFormat.PNG)
                bitmap.recycle()
                saveToMediaStore(context, cacheFile, fileName, ExportFormat.PNG)
                savedCount++
            }
            ExportResult(
                success = true,
                displayMessage = if (savedCount == 1) {
                    "Ticket Downloaded | Saved 1 ticket to Gallery/Ticket Memories."
                } else {
                    "All Downloaded | Saved $savedCount tickets to Gallery/Ticket Memories."
                }
            )
        }.getOrElse { err ->
            ExportResult(
                success = false,
                displayMessage = "Download Failed | ${err.localizedMessage ?: "Please try again."}"
            )
        }
    }

    /**
     * Renders selected tickets to cache and returns shareable FileProvider URIs for the system share sheet.
     */
    suspend fun prepareShareUris(
        context: Context,
        tickets: List<TicketDraft>
    ): ArrayList<Uri> = withContext(Dispatchers.IO) {
        val uris = ArrayList<Uri>(tickets.size)
        val exportsDir = File(context.cacheDir, "exports").apply { if (!exists()) mkdirs() }
        tickets.forEach { ticket ->
            val safeTitle = ticket.title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').take(28)
            val safeSerial = ticket.serialNumber.lowercase().replace(Regex("[^a-z0-9]+"), "")
            val fileName = "share_${if (safeTitle.isNotEmpty()) "${safeTitle}_" else ""}${safeSerial.ifEmpty { ticket.id.toString() }}.png"
            val cacheFile = File(exportsDir, fileName)
            val bitmap = renderPrintCardBitmap(
                context = context,
                draft = ticket,
                widthPx = 960,
                heightPx = 1360
            )
            writeFormattedFile(cacheFile, bitmap, ExportFormat.PNG)
            bitmap.recycle()
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                cacheFile
            )
            uris.add(uri)
        }
        uris
    }

    fun launchMultiShareSheet(
        context: Context,
        uris: ArrayList<Uri>,
        tickets: List<TicketDraft>
    ) {
        if (uris.isEmpty()) return
        if (uris.size == 1 && tickets.isNotEmpty()) {
            launchShareSheet(
                context = context,
                uri = uris.first(),
                mimeType = ExportFormat.PNG.mimeType,
                title = tickets.first().title,
                detailedText = buildShareText(tickets.first())
            )
            return
        }
        val summary = "Sharing ${uris.size} Ticket Memories"
        val shareIntent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = ExportFormat.PNG.mimeType
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            putExtra(Intent.EXTRA_SUBJECT, summary)
            putExtra(Intent.EXTRA_TEXT, tickets.joinToString("\n\n") { "🎟 ${it.title.ifBlank { it.templateType.displayName }} (${it.serialNumber})" })
            val clip = ClipData.newRawUri("Ticket Memory", uris.first())
            uris.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
            clipData = clip
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Share ticket memories").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(chooser)
    }

    private fun renderPrintCardBitmap(
        context: Context,
        draft: TicketDraft,
        widthPx: Int,
        heightPx: Int
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val theme = draft.colorTheme
        val bgColor = android.graphics.Color.argb(
            255,
            (theme.background.red * 255).toInt(),
            (theme.background.green * 255).toInt(),
            (theme.background.blue * 255).toInt()
        )
        val borderColor = android.graphics.Color.argb(
            255,
            (theme.border.red * 255).toInt(),
            (theme.border.green * 255).toInt(),
            (theme.border.blue * 255).toInt()
        )
        val inkColor = android.graphics.Color.argb(
            255,
            (theme.ink.red * 255).toInt(),
            (theme.ink.green * 255).toInt(),
            (theme.ink.blue * 255).toInt()
        )
        val mutedColor = android.graphics.Color.argb(
            255,
            (theme.mutedInk.red * 255).toInt(),
            (theme.mutedInk.green * 255).toInt(),
            (theme.mutedInk.blue * 255).toInt()
        )

        val pad = widthPx * 0.055f
        val rect = android.graphics.RectF(pad * 0.5f, pad * 0.5f, widthPx - pad * 0.5f, heightPx - pad * 0.5f)
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderColor
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        canvas.drawRoundRect(rect, 26f, 26f, cardPaint)
        canvas.drawRoundRect(rect, 26f, 26f, borderPaint)

        // Photo region
        val photoLeft = rect.left + pad
        val photoTop = rect.top + pad
        val photoRight = rect.right - pad
        val photoBottom = rect.top + rect.height() * 0.56f
        val photoRect = android.graphics.RectF(photoLeft, photoTop, photoRight, photoBottom)
        val photoBitmap = loadSampledPhoto(context, draft.primaryPhotoPath, draft.templateType.samplePhotoRes)
        if (photoBitmap != null) {
            val saveCount = canvas.save()
            val clipPath = android.graphics.Path().apply {
                addRoundRect(photoRect, 16f, 16f, android.graphics.Path.Direction.CW)
            }
            canvas.clipPath(clipPath)
            val srcRatio = photoBitmap.width.toFloat() / photoBitmap.height.toFloat()
            val dstRatio = photoRect.width() / photoRect.height()
            val srcRect = if (srcRatio > dstRatio) {
                val cropW = (photoBitmap.height * dstRatio).toInt()
                val sx = (photoBitmap.width - cropW) / 2
                android.graphics.Rect(sx, 0, sx + cropW, photoBitmap.height)
            } else {
                val cropH = (photoBitmap.width / dstRatio).toInt()
                val sy = (photoBitmap.height - cropH) / 2
                android.graphics.Rect(0, sy, photoBitmap.width, sy + cropH)
            }
            canvas.drawBitmap(photoBitmap, srcRect, photoRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            canvas.restoreToCount(saveCount)
            photoBitmap.recycle()
        }

        // Metadata typography
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedColor
            textSize = widthPx * 0.036f
            typeface = android.graphics.Typeface.MONOSPACE
            letterSpacing = 0.08f
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            textSize = widthPx * 0.068f
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.SERIF, android.graphics.Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedColor
            textSize = widthPx * 0.042f
            typeface = android.graphics.Typeface.SANS_SERIF
        }

        var y = photoBottom + widthPx * 0.07f
        canvas.drawText(draft.templateType.categoryLabel.uppercase(), photoLeft, y, metaPaint)
        y += widthPx * 0.085f
        val titleText = draft.title.ifBlank { draft.templateType.displayName }.take(24)
        canvas.drawText(titleText, photoLeft, y, titlePaint)
        y += widthPx * 0.06f
        if (draft.names.isNotBlank()) {
            canvas.drawText(draft.names.take(30), photoLeft, y, bodyPaint)
            y += widthPx * 0.055f
        }
        val dateLoc = listOf(draft.dateText, draft.location).filter { it.isNotBlank() }.joinToString(" · ")
        if (dateLoc.isNotBlank()) {
            canvas.drawText(dateLoc.take(34), photoLeft, y, bodyPaint)
        }

        // Footer divider & serial code
        val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderColor
            strokeWidth = 2f
            pathEffect = android.graphics.DashPathEffect(floatArrayOf(10f, 8f), 0f)
        }
        val footerLineY = rect.bottom - widthPx * 0.12f
        canvas.drawLine(photoLeft, footerLineY, photoRight, footerLineY, dashPaint)
        canvas.drawText(draft.serialNumber, photoLeft, rect.bottom - widthPx * 0.048f, metaPaint)

        return bitmap
    }

    private fun loadSampledPhoto(context: Context, path: String?, fallbackRes: Int): Bitmap? {
        return runCatching {
            val opts = android.graphics.BitmapFactory.Options().apply { inSampleSize = 2 }
            if (!path.isNullOrBlank() && File(path).exists()) {
                android.graphics.BitmapFactory.decodeFile(path, opts)
            } else {
                android.graphics.BitmapFactory.decodeResource(context.resources, fallbackRes, opts)
            }
        }.getOrNull()
    }
}
