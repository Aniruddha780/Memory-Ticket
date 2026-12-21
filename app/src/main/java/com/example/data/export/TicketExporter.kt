package com.example.data.export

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
import com.example.model.ExportFormat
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
                displayMessage = "Saved ${format.label} to ${if (format == ExportFormat.PDF) "Documents" else "Gallery"}",
                shareUri = shareUri,
                mimeType = format.mimeType
            )
        }.getOrElse { err ->
            ExportResult(
                success = false,
                displayMessage = "Export failed: ${err.localizedMessage ?: "unknown error"}"
            )
        }
    }

    fun launchShareSheet(context: Context, uri: Uri, mimeType: String, title: String) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Ticket Memory — $title")
            putExtra(Intent.EXTRA_TEXT, "A little moment turned into a ticket worth keeping.")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Share memory ticket").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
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
}
