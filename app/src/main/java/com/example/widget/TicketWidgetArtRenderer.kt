package com.example.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.graphics.toArgb
import com.example.data.audio.formatVoiceDuration
import com.example.model.TicketDraft
import java.io.File
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Pure Android Canvas renderer that paints authentic vintage kraft ticket stubs
 * with punched side notches, double hairline frames, perforated tear lines,
 * faded postal cancellation marks, mini barcodes, and archival paper grain.
 */
object TicketWidgetArtRenderer {

    private val Code39Patterns = mapOf(
        '0' to "101001101101", '1' to "110100101011", '2' to "101100101011", '3' to "110110010101",
        '4' to "101001101011", '5' to "110100110101", '6' to "101100110101", '7' to "101001011011",
        '8' to "110100101101", '9' to "101100101101", 'A' to "110101001011", 'B' to "101101001011",
        'C' to "110110100101", 'D' to "101011001011", 'E' to "110101100101", 'F' to "101101100101",
        'G' to "101010011011", 'H' to "110101001101", 'I' to "101101001101", 'J' to "101011001101",
        'K' to "110101010011", 'L' to "101101010011", 'M' to "110110101001", 'N' to "101011010011",
        'O' to "110101101001", 'P' to "101101101001", 'Q' to "101010110011", 'R' to "110101011001",
        'S' to "101101011001", 'T' to "101011011001", 'U' to "110010101011", 'V' to "100110101011",
        'W' to "110011010101", 'X' to "100101101011", 'Y' to "110010110101", 'Z' to "100110110101",
        '-' to "100101011011", ' ' to "100110101101", '*' to "100101101101"
    )

    fun renderFavoriteTicket(
        context: Context,
        ticket: TicketDraft?,
        widthPx: Int = 920,
        heightPx: Int = 340
    ): Bitmap {
        val w = widthPx.coerceIn(520, 1280)
        val h = heightPx.coerceIn(220, 620)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val theme = ticket?.colorTheme
        val paperTop = theme?.background?.toArgb() ?: Color.parseColor("#F7EFE3")
        val paperBottom = theme?.surfaceAlt?.toArgb() ?: Color.parseColor("#EADCCB")
        val borderColor = theme?.border?.toArgb() ?: Color.parseColor("#BFA68C")
        val inkColor = theme?.ink?.toArgb() ?: Color.parseColor("#3E2B1E")
        val mutedInk = theme?.mutedInk?.toArgb() ?: Color.parseColor("#7D634E")
        val accentColor = theme?.accent?.toArgb() ?: Color.parseColor("#A45236")

        val pad = min(w, h) * 0.03f
        val ticketRect = RectF(pad, pad, w - pad, h - pad)
        val cornerRad = min(w, h) * 0.095f
        val stubX = ticketRect.left + ticketRect.width() * 0.77f
        val notchRad = min(w, h) * 0.068f

        val ticketPath = buildNotchedTicketPath(
            rect = ticketRect,
            cornerRad = cornerRad,
            cutPositions = listOf(stubX),
            notchRad = notchRad,
            verticalCut = true
        )

        // Subtle warm desk drop shadow
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(52, 46, 28, 16)
        }
        canvas.save()
        canvas.translate(0f, pad * 0.55f)
        canvas.drawPath(ticketPath, shadowPaint)
        canvas.restore()

        // Main clipped vintage ticket face
        canvas.save()
        canvas.clipPath(ticketPath)

        // Warm kraft gradient paper
        val paperPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                ticketRect.left, ticketRect.top,
                ticketRect.right, ticketRect.bottom,
                paperTop, paperBottom, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(ticketRect, paperPaint)

        // Subtle tinted right stub panel
        val stubBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(26, Color.red(inkColor), Color.green(inkColor), Color.blue(inkColor))
        }
        canvas.drawRect(stubX, ticketRect.top, ticketRect.right, ticketRect.bottom, stubBgPaint)

        // Deterministic archival paper grain speckles
        drawPaperGrain(canvas, ticketRect, inkColor, seed = 41)

        // Double hairline vintage inner frame
        val insetOuter = pad * 1.45f
        val outerFrame = RectF(
            ticketRect.left + insetOuter,
            ticketRect.top + insetOuter,
            ticketRect.right - insetOuter,
            ticketRect.bottom - insetOuter
        )
        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = adjustAlpha(borderColor, 0.85f)
            strokeWidth = maxOf(2f, min(w, h) * 0.008f)
        }
        canvas.drawRoundRect(outerFrame, cornerRad * 0.55f, cornerRad * 0.55f, framePaint)

        val insetInner = insetOuter + maxOf(5f, min(w, h) * 0.019f)
        val innerFrame = RectF(
            ticketRect.left + insetInner,
            ticketRect.top + insetInner,
            ticketRect.right - insetInner,
            ticketRect.bottom - insetInner
        )
        framePaint.strokeWidth = maxOf(1.2f, min(w, h) * 0.004f)
        framePaint.color = adjustAlpha(borderColor, 0.52f)
        canvas.drawRoundRect(innerFrame, cornerRad * 0.4f, cornerRad * 0.4f, framePaint)

        // Vintage perforation dashed line separating main face from stub
        val perfPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = adjustAlpha(mutedInk, 0.65f)
            strokeWidth = maxOf(2f, min(w, h) * 0.008f)
            pathEffect = DashPathEffect(floatArrayOf(12f, 10f), 0f)
        }
        canvas.drawLine(stubX, ticketRect.top + notchRad, stubX, ticketRect.bottom - notchRad, perfPaint)

        // Centered-across-perforation vintage postal cancellation stamp (subtle watermark)
        drawMiniPostmark(
            canvas = canvas,
            cx = stubX - ticketRect.width() * 0.03f,
            cy = ticketRect.centerY() - ticketRect.height() * 0.06f,
            radius = min(w, h) * 0.25f,
            color = adjustAlpha(accentColor, 0.24f),
            dateText = ticket?.dateText?.uppercase(Locale.US)?.take(10) ?: "ARCHIVE",
            locationText = ticket?.location?.uppercase(Locale.US)?.take(12) ?: "KEEPSAKE"
        )

        // Polaroid-style framed photo thumbnail on the left
        val thumbSize = (ticketRect.height() * 0.68f).coerceAtMost(ticketRect.width() * 0.25f)
        val thumbLeft = innerFrame.left + thumbSize * 0.14f
        val thumbTop = ticketRect.centerY() - thumbSize / 2f
        val polaroidPad = thumbSize * 0.065f
        val polaroidRect = RectF(
            thumbLeft - polaroidPad,
            thumbTop - polaroidPad,
            thumbLeft + thumbSize + polaroidPad,
            thumbTop + thumbSize + polaroidPad * 1.9f
        )

        canvas.save()
        canvas.rotate(-2.4f, polaroidRect.centerX(), polaroidRect.centerY())
        val polaroidShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(38, 40, 24, 14)
        }
        canvas.drawRoundRect(
            RectF(polaroidRect.left + 3f, polaroidRect.top + 5f, polaroidRect.right + 3f, polaroidRect.bottom + 5f),
            12f, 12f, polaroidShadow
        )
        val polaroidBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FCF8F2") }
        canvas.drawRoundRect(polaroidRect, 12f, 12f, polaroidBg)
        val polaroidBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = adjustAlpha(borderColor, 0.65f)
            strokeWidth = 2f
        }
        canvas.drawRoundRect(polaroidRect, 12f, 12f, polaroidBorder)

        val photoBitmap = loadCenterCropPhoto(
            context = context,
            path = ticket?.primaryPhotoPath,
            fallbackRes = ticket?.templateType?.samplePhotoRes ?: com.example.R.drawable.img_sample_cafe,
            sizePx = thumbSize.toInt().coerceAtLeast(80)
        )
        if (photoBitmap != null) {
            val photoRect = RectF(thumbLeft, thumbTop, thumbLeft + thumbSize, thumbTop + thumbSize)
            val roundedPhoto = roundBitmap(photoBitmap, 6f)
            canvas.drawBitmap(roundedPhoto, null, photoRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            if (roundedPhoto != photoBitmap) roundedPhoto.recycle()
            photoBitmap.recycle()
        }

        // Tiny vintage corner tape strip on top of the polaroid
        val tapePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(150, 224, 203, 168)
        }
        val tapeW = thumbSize * 0.36f
        val tapeH = thumbSize * 0.11f
        canvas.drawRect(
            polaroidRect.centerX() - tapeW / 2f,
            polaroidRect.top - tapeH * 0.42f,
            polaroidRect.centerX() + tapeW / 2f,
            polaroidRect.top + tapeH * 0.58f,
            tapePaint
        )
        canvas.restore()

        // Text column between photo and perforation
        val textLeft = polaroidRect.right + ticketRect.width() * 0.032f
        val textRight = stubX - ticketRect.width() * 0.025f
        val textWidth = (textRight - textLeft).coerceAtLeast(100f)

        val eyebrowPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = h * 0.058f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            letterSpacing = 0.14f
        }
        val eyebrow = when {
            ticket == null -> "TICKET ARCHIVE"
            ticket.isFavorite -> "★ FAVOURITE STUB"
            else -> "LATEST MEMORY"
        }
        canvas.drawText(eyebrow, textLeft, ticketRect.top + h * 0.22f, eyebrowPaint)

        // Serif Title
        val titleText = ticket?.title?.ifBlank { ticket.templateType.displayName } ?: "Start Your First Ticket"
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            textSize = h * 0.135f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val ellipsizedTitle = TextUtils.ellipsize(titleText, titlePaint, textWidth, TextUtils.TruncateAt.END).toString()
        canvas.drawText(ellipsizedTitle, textLeft, ticketRect.top + h * 0.39f, titlePaint)

        // Metadata line
        val metaText = if (ticket == null) {
            "Tap camera or scan icon to save"
        } else {
            listOf(ticket.dateText, ticket.location)
                .filter { it.isNotBlank() }
                .joinToString(" · ")
                .ifBlank { ticket.templateType.categoryLabel }
        }
        val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedInk
            textSize = h * 0.072f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val ellipsizedMeta = TextUtils.ellipsize(metaText, metaPaint, textWidth, TextUtils.TruncateAt.END).toString()
        canvas.drawText(ellipsizedMeta, textLeft, ticketRect.top + h * 0.51f, metaPaint)

        // Small decorative hairline divider under metadata
        val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = adjustAlpha(borderColor, 0.7f)
            strokeWidth = 1.6f
        }
        val ruleY = ticketRect.top + h * 0.575f
        canvas.drawLine(textLeft, ruleY, textRight - textWidth * 0.12f, ruleY, rulePaint)

        // Serial number + optional voice pill below hairline
        val serialText = ticket?.serialNumber ?: "TKT-000001"
        val serialPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = adjustAlpha(mutedInk, 0.92f)
            textSize = h * 0.062f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        canvas.drawText(serialText, textLeft, ticketRect.top + h * 0.695f, serialPaint)

        if (ticket != null && ticket.hasVoiceNote) {
            val voiceLabel = if (ticket.voiceNoteDurationMs > 0L) {
                "♪ ${formatVoiceDuration(ticket.voiceNoteDurationMs)}"
            } else {
                "♪ VOICE"
            }
            val pillPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accentColor
                textSize = h * 0.056f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
            val pillW = pillPaint.measureText(voiceLabel) + h * 0.08f
            val pillRect = RectF(
                textLeft,
                ticketRect.top + h * 0.745f,
                (textLeft + pillW).coerceAtMost(textRight),
                ticketRect.top + h * 0.855f
            )
            val pillBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = adjustAlpha(accentColor, 0.16f)
            }
            canvas.drawRoundRect(pillRect, pillRect.height() / 2f, pillRect.height() / 2f, pillBg)
            val pillStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                color = adjustAlpha(accentColor, 0.45f)
                strokeWidth = 1.4f
            }
            canvas.drawRoundRect(pillRect, pillRect.height() / 2f, pillRect.height() / 2f, pillStroke)
            canvas.drawText(
                voiceLabel,
                pillRect.left + h * 0.04f,
                pillRect.centerY() + h * 0.02f,
                pillPaint
            )
        } else {
            val stubHintPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = adjustAlpha(mutedInk, 0.78f)
                textSize = h * 0.054f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            }
            canvas.drawText("ADMIT ONE · ARCHIVE", textLeft, ticketRect.top + h * 0.815f, stubHintPaint)
        }

        // Right stub header ("STUB") + mini Code 39 barcode at bottom of stub
        val stubCenterX = (stubX + ticketRect.right) / 2f
        val stubLabelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = adjustAlpha(mutedInk, 0.85f)
            textSize = h * 0.052f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.16f
        }
        canvas.drawText("STUB", stubCenterX, ticketRect.top + h * 0.14f, stubLabelPaint)

        // Vertical decorative barcode at bottom of right stub (leaving middle space clear for clickable icon buttons!)
        val barcodeRect = RectF(
            stubX + (ticketRect.right - stubX) * 0.14f,
            ticketRect.bottom - h * 0.18f,
            ticketRect.right - (ticketRect.right - stubX) * 0.16f,
            ticketRect.bottom - h * 0.085f
        )
        drawCode39Barcode(canvas, serialText, barcodeRect, adjustAlpha(inkColor, 0.72f))

        canvas.restore()

        // Crisp outer ticket edge stroke around the notched silhouette
        val outerEdgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = borderColor
            strokeWidth = maxOf(2.4f, min(w, h) * 0.011f)
        }
        canvas.drawPath(ticketPath, outerEdgePaint)

        return bitmap
    }

    /**
     * Vintage perforated 4-slot ticket strip bitmap for the Quick Actions icon-only widget.
     */
    fun renderQuickActionsStrip(
        ticketCount: Int,
        widthPx: Int = 920,
        heightPx: Int = 220
    ): Bitmap {
        val w = widthPx.coerceIn(520, 1280)
        val h = heightPx.coerceIn(140, 380)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val pad = min(w, h) * 0.045f
        val rect = RectF(pad, pad, w - pad, h - pad)
        val cornerRad = min(w, h) * 0.14f
        val notchRad = min(w, h) * 0.095f
        val div1 = rect.left + rect.width() * 0.25f
        val div2 = rect.left + rect.width() * 0.50f
        val div3 = rect.left + rect.width() * 0.75f

        val stripPath = buildNotchedTicketPath(
            rect = rect,
            cornerRad = cornerRad,
            cutPositions = listOf(div1, div2, div3),
            notchRad = notchRad * 0.65f,
            verticalCut = true
        )

        // Subtle warm shadow
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(46, 46, 28, 16)
        }
        canvas.save()
        canvas.translate(0f, pad * 0.55f)
        canvas.drawPath(stripPath, shadowPaint)
        canvas.restore()

        canvas.save()
        canvas.clipPath(stripPath)

        // Warm kraft paper gradient
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                rect.left, rect.top, rect.right, rect.bottom,
                Color.parseColor("#F8F1E6"),
                Color.parseColor("#E9DAC8"),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(rect, bgPaint)

        // Slightly richer espresso-tinted first compartment (Camera primary stub)
        val primaryTint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(24, 164, 82, 54)
        }
        canvas.drawRect(rect.left, rect.top, div1, rect.bottom, primaryTint)

        drawPaperGrain(canvas, rect, Color.parseColor("#463225"), seed = 19)

        // Double vintage hairline frame
        val frameInset = pad * 1.15f
        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.parseColor("#BFA68C")
            strokeWidth = maxOf(1.8f, min(w, h) * 0.011f)
        }
        canvas.drawRoundRect(
            RectF(rect.left + frameInset, rect.top + frameInset, rect.right - frameInset, rect.bottom - frameInset),
            cornerRad * 0.6f, cornerRad * 0.6f, framePaint
        )

        // Dashed vertical perforation dividers between the 4 icon slots
        val perfPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = adjustAlpha(Color.parseColor("#8E725A"), 0.58f)
            strokeWidth = maxOf(1.8f, min(w, h) * 0.01f)
            pathEffect = DashPathEffect(floatArrayOf(9f, 8f), 0f)
        }
        listOf(div1, div2, div3).forEach { x ->
            canvas.drawLine(x, rect.top + notchRad, x, rect.bottom - notchRad, perfPaint)
        }

        // Faint circular vintage stamp ring centered behind each icon slot
        val slotCenters = listOf(
            (rect.left + div1) / 2f,
            (div1 + div2) / 2f,
            (div2 + div3) / 2f,
            (div3 + rect.right) / 2f
        )
        val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = adjustAlpha(Color.parseColor("#A45236"), 0.14f)
            strokeWidth = 2f
            pathEffect = DashPathEffect(floatArrayOf(7f, 6f), 0f)
        }
        val haloR = min((rect.width() / 4f), rect.height()) * 0.37f
        slotCenters.forEach { cx ->
            canvas.drawCircle(cx, rect.centerY(), haloR, haloPaint)
        }

        // Tiny subtle count stamp mark on far top-right edge (no bulky header!)
        if (ticketCount > 0) {
            val countText = ticketCount.toString()
            val cPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = adjustAlpha(Color.parseColor("#A45236"), 0.78f)
                textSize = h * 0.085f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText("#$countText", rect.right - frameInset * 2.1f, rect.top + frameInset * 2.5f, cPaint)
        }

        canvas.restore()

        // Outer crisp kraft edge
        val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.parseColor("#BFA68C")
            strokeWidth = maxOf(2.4f, min(w, h) * 0.014f)
        }
        canvas.drawPath(stripPath, edgePaint)

        return bitmap
    }

    private fun buildNotchedTicketPath(
        rect: RectF,
        cornerRad: Float,
        cutPositions: List<Float>,
        notchRad: Float,
        verticalCut: Boolean
    ): Path {
        val base = Path().apply {
            addRoundRect(rect, cornerRad, cornerRad, Path.Direction.CW)
        }
        val cuts = Path()
        cutPositions.forEach { pos ->
            if (verticalCut) {
                cuts.addCircle(pos, rect.top, notchRad, Path.Direction.CW)
                cuts.addCircle(pos, rect.bottom, notchRad, Path.Direction.CW)
            } else {
                cuts.addCircle(rect.left, pos, notchRad, Path.Direction.CW)
                cuts.addCircle(rect.right, pos, notchRad, Path.Direction.CW)
            }
        }
        val out = Path()
        out.op(base, cuts, Path.Op.DIFFERENCE)
        return out
    }

    private fun drawPaperGrain(canvas: Canvas, rect: RectF, inkColor: Int, seed: Int) {
        val speckPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        var s = seed * 1103515245 + 12345
        repeat(150) {
            s = s * 1103515245 + 12345
            val fx = ((s ushr 8) and 0xFFFF) / 65535f
            s = s * 1103515245 + 12345
            val fy = ((s ushr 8) and 0xFFFF) / 65535f
            s = s * 1103515245 + 12345
            val alpha = 6 + ((s ushr 12) and 0x0F)
            val rad = 1.0f + ((s ushr 16) and 0x03) * 0.65f
            speckPaint.color = Color.argb(alpha, Color.red(inkColor), Color.green(inkColor), Color.blue(inkColor))
            canvas.drawCircle(rect.left + fx * rect.width(), rect.top + fy * rect.height(), rad, speckPaint)
        }
    }

    private fun drawMiniPostmark(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        color: Int,
        dateText: String,
        locationText: String
    ) {
        canvas.save()
        canvas.rotate(-14f, cx, cy)
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            this.color = color
            strokeWidth = 3f
        }
        canvas.drawCircle(cx, cy, radius, stroke)
        stroke.strokeWidth = 1.6f
        canvas.drawCircle(cx, cy, radius * 0.8f, stroke)

        // Wavy cancellation lines extending left-to-right slightly
        val wave = Path()
        for (row in -1..1) {
            val baseY = cy + row * (radius * 0.22f)
            wave.reset()
            var x = cx + radius * 0.65f
            wave.moveTo(x, baseY)
            for (step in 1..6) {
                x += radius * 0.16f
                val y = baseY + sin(step * PI / 1.5).toFloat() * 4.5f
                wave.lineTo(x, y)
            }
            stroke.strokeWidth = 2f
            canvas.drawPath(wave, stroke)
        }

        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            textSize = radius * 0.22f
        }
        canvas.drawText(locationText.take(10), cx, cy - radius * 0.26f, textPaint)
        textPaint.textSize = radius * 0.24f
        canvas.drawText(dateText.take(10), cx, cy + radius * 0.1f, textPaint)
        textPaint.textSize = radius * 0.16f
        canvas.drawText("VERIFIED", cx, cy + radius * 0.42f, textPaint)
        canvas.restore()
    }

    private fun drawCode39Barcode(canvas: Canvas, raw: String, rect: RectF, color: Int) {
        val cleaned = raw.uppercase(Locale.US).filter { it in Code39Patterns && it != '*' }.take(12).ifEmpty { "TKT" }
        val encoded = "*$cleaned*"
        val bits = buildString {
            encoded.forEach { ch ->
                append(Code39Patterns[ch] ?: Code39Patterns['-'])
                append('0')
            }
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        val barW = rect.width() / bits.length.toFloat()
        bits.forEachIndexed { i, b ->
            if (b == '1') {
                val x = rect.left + i * barW
                canvas.drawRect(x, rect.top, x + barW * 1.04f, rect.bottom, paint)
            }
        }
    }

    private fun loadCenterCropPhoto(context: Context, path: String?, fallbackRes: Int, sizePx: Int): Bitmap? {
        return runCatching {
            val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
            val raw = if (!path.isNullOrBlank() && File(path).exists()) {
                BitmapFactory.decodeFile(path, opts)
            } else {
                BitmapFactory.decodeResource(context.resources, fallbackRes, opts)
            } ?: return null

            val minSide = min(raw.width, raw.height)
            val sx = (raw.width - minSide) / 2
            val sy = (raw.height - minSide) / 2
            val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            canvas.drawBitmap(
                raw,
                Rect(sx, sy, sx + minSide, sy + minSide),
                Rect(0, 0, sizePx, sizePx),
                Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            )
            raw.recycle()
            out
        }.getOrNull()
    }

    private fun roundBitmap(source: Bitmap, radius: Float): Bitmap {
        val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val rect = RectF(0f, 0f, source.width.toFloat(), source.height.toFloat())
        canvas.drawRoundRect(rect, radius, radius, paint)
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        canvas.drawBitmap(source, 0f, 0f, paint)
        return out
    }

    private fun adjustAlpha(color: Int, factor: Float): Int {
        val a = (Color.alpha(color) * factor).toInt().coerceIn(0, 255)
        return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color))
    }
}
