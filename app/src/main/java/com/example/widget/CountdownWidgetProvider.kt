package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.text.TextPaint
import android.text.TextUtils
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.local.TicketDatabase
import com.example.model.TicketDraft
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class CountdownWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_CYCLE_COUNTDOWN) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    val nextOffset = prefs.getInt(KEY_CYCLE_OFFSET, 0) + 1
                    prefs.edit().putInt(KEY_CYCLE_OFFSET, nextOffset).apply()
                    CountdownWidgetUpdater.refreshAllBlocking(context)
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val (ticket, totalCount) = resolveNextUpcoming(context)
                appWidgetIds.forEach { widgetId ->
                    val options = appWidgetManager.getAppWidgetOptions(widgetId)
                    val views = buildRemoteViews(context, ticket, totalCount, widgetId, options)
                    appWidgetManager.updateAppWidget(widgetId, views)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val (ticket, totalCount) = resolveNextUpcoming(context)
                val views = buildRemoteViews(context, ticket, totalCount, appWidgetId, newOptions)
                appWidgetManager.updateAppWidget(appWidgetId, views)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_CYCLE_COUNTDOWN = "com.example.action.CYCLE_COUNTDOWN"
        private const val PREFS_NAME = "ticket_countdown_widget_prefs"
        private const val KEY_CYCLE_OFFSET = "countdown_cycle_offset"

        internal suspend fun resolveNextUpcoming(context: Context): Pair<TicketDraft?, Int> {
            return runCatching {
                val now = System.currentTimeMillis()
                val upcoming = TicketDatabase.getInstance(context).ticketDao().getAllOnce()
                    .map { it.toDomain() }
                    .filter { it.isUpcomingEvent && !it.isInRecycleBin }
                    .filter { (it.daysUntilEvent(now) ?: -1) >= 0 }
                    .sortedBy { it.eventDateEpochMs ?: Long.MAX_VALUE }
                if (upcoming.isEmpty()) {
                    null to 0
                } else {
                    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    val offset = prefs.getInt(KEY_CYCLE_OFFSET, 0)
                    upcoming[offset % upcoming.size] to upcoming.size
                }
            }.getOrElse { null to 0 }
        }

        internal fun buildRemoteViews(
            context: Context,
            ticket: TicketDraft?,
            totalUpcoming: Int,
            widgetId: Int,
            options: Bundle? = null
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_countdown)
            val minWdp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) ?: 300
            val minHdp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT) ?: 116
            val ratio = (minWdp.toFloat() / minHdp.coerceAtLeast(80).toFloat()).coerceIn(1.8f, 3.8f)
            val renderW = 960
            val renderH = (renderW / ratio).toInt().coerceIn(240, 440)

            val artwork = renderCountdownTicketBitmap(ticket, totalUpcoming, renderW, renderH)
            views.setImageViewBitmap(R.id.countdown_widget_art, artwork)

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                data = Uri.parse("ticketmemories://countdown_widget/open/${ticket?.id ?: 0L}")
                if (ticket != null) {
                    putExtra(FavoriteTicketWidgetProvider.EXTRA_OPEN_TICKET_ID, ticket.id)
                }
            }
            val openPending = PendingIntent.getActivity(
                context,
                900 + widgetId,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.countdown_widget_main_tap, openPending)

            val cycleIntent = Intent(context, CountdownWidgetProvider::class.java).apply {
                action = ACTION_CYCLE_COUNTDOWN
                data = Uri.parse("ticketmemories://countdown_widget/cycle/$widgetId")
            }
            val cyclePending = PendingIntent.getBroadcast(
                context,
                950 + widgetId,
                cycleIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.countdown_widget_btn_next, cyclePending)
            return views
        }

        private fun renderCountdownTicketBitmap(
            ticket: TicketDraft?,
            totalUpcoming: Int,
            widthPx: Int,
            heightPx: Int
        ): Bitmap {
            val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val w = widthPx.toFloat()
            val h = heightPx.toFloat()
            val pad = h * 0.04f
            val notchR = h * 0.095f
            val cornerR = h * 0.06f
            val perfX = w * 0.30f

            // Notched vintage kraft ticket shape
            val ticketPath = Path().apply {
                moveTo(pad + cornerR, pad)
                lineTo(perfX - notchR * 0.55f, pad)
                arcTo(
                    RectF(perfX - notchR * 0.55f, pad - notchR * 0.55f, perfX + notchR * 0.55f, pad + notchR * 0.55f),
                    180f, -180f, false
                )
                lineTo(w - pad - cornerR, pad)
                quadTo(w - pad, pad, w - pad, pad + cornerR)
                lineTo(w - pad, h * 0.5f - notchR)
                arcTo(
                    RectF(w - pad - notchR, h * 0.5f - notchR, w - pad + notchR, h * 0.5f + notchR),
                    -90f, -180f, false
                )
                lineTo(w - pad, h - pad - cornerR)
                quadTo(w - pad, h - pad, w - pad - cornerR, h - pad)
                lineTo(perfX + notchR * 0.55f, h - pad)
                arcTo(
                    RectF(perfX - notchR * 0.55f, h - pad - notchR * 0.55f, perfX + notchR * 0.55f, h - pad + notchR * 0.55f),
                    0f, -180f, false
                )
                lineTo(pad + cornerR, h - pad)
                quadTo(pad, h - pad, pad, h - pad - cornerR)
                lineTo(pad, h * 0.5f + notchR)
                arcTo(
                    RectF(pad - notchR, h * 0.5f - notchR, pad + notchR, h * 0.5f + notchR),
                    90f, -180f, false
                )
                lineTo(pad, pad + cornerR)
                quadTo(pad, pad, pad + cornerR, pad)
                close()
            }

            // Soft drop shadow
            val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0x332B1D13
                setShadowLayer(h * 0.03f, 0f, h * 0.015f, 0x3A2B1D13)
            }
            canvas.drawPath(ticketPath, shadowPaint)

            // Warm kraft fill
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (ticket != null) 0xFFF3E6D3.toInt() else 0xFFF6EFE5.toInt()
                style = Paint.Style.FILL
            }
            canvas.drawPath(ticketPath, fillPaint)

            // Clip to ticket to paint darker countdown stub
            canvas.save()
            canvas.clipPath(ticketPath)
            val stubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF4A3426.toInt()
                style = Paint.Style.FILL
            }
            canvas.drawRect(pad, pad, perfX, h - pad, stubPaint)

            // Subtle hairline border inside main body
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0x668C6B4B
                style = Paint.Style.STROKE
                strokeWidth = 2.5f
            }
            val inset = h * 0.055f
            canvas.drawRoundRect(
                RectF(perfX + inset, pad + inset, w - pad - inset, h - pad - inset),
                cornerR * 0.5f, cornerR * 0.5f, borderPaint
            )

            // Perforation dashed line
            val perfPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFCDB498.toInt()
                style = Paint.Style.STROKE
                strokeWidth = 3f
                pathEffect = DashPathEffect(floatArrayOf(10f, 9f), 0f)
            }
            canvas.drawLine(perfX, pad + notchR * 0.65f, perfX, h - pad - notchR * 0.65f, perfPaint)
            canvas.restore()

            // Outer border
            val outerStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF8C6B4B.toInt()
                style = Paint.Style.STROKE
                strokeWidth = 2.5f
            }
            canvas.drawPath(ticketPath, outerStroke)

            val days = ticket?.daysUntilEvent()
            val centerStubX = (pad + perfX) * 0.5f

            val stubTopPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFE3C8A8.toInt()
                textSize = h * 0.088f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                letterSpacing = 0.14f
            }
            val bigNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFFAF3EA.toInt()
                textSize = if (days == 0) h * 0.21f else h * 0.34f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val stubBottomPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFD9BEA0.toInt()
                textSize = h * 0.082f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
                textAlign = Paint.Align.CENTER
                letterSpacing = 0.12f
            }

            if (ticket != null && days != null) {
                canvas.drawText("COUNTDOWN", centerStubX, h * 0.27f, stubTopPaint)
                val bigLabel = when {
                    days == 0 -> "TODAY"
                    days == 1 -> "1"
                    else -> days.toString()
                }
                canvas.drawText(bigLabel, centerStubX, h * 0.60f, bigNumPaint)
                val unitLabel = when {
                    days == 0 -> "D-DAY!"
                    days == 1 -> "DAY LEFT"
                    else -> "DAYS LEFT"
                }
                canvas.drawText(unitLabel, centerStubX, h * 0.77f, stubBottomPaint)
            } else {
                canvas.drawText("UPCOMING", centerStubX, h * 0.30f, stubTopPaint)
                canvas.drawText("—", centerStubX, h * 0.59f, bigNumPaint)
                canvas.drawText("NO EVENT", centerStubX, h * 0.76f, stubBottomPaint)
            }

            // Right side content (leave space at far right for next button)
            val contentLeft = perfX + h * 0.14f
            val contentRight = w - h * 0.36f
            val contentW = (contentRight - contentLeft).coerceAtLeast(180f)

            val kickerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFA84236.toInt()
                textSize = h * 0.085f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                letterSpacing = 0.14f
            }
            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF3E2D22.toInt()
                textSize = h * 0.18f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            }
            val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF6B5342.toInt()
                textSize = h * 0.095f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val codePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF8C6B4B.toInt()
                textSize = h * 0.078f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
                letterSpacing = 0.08f
            }

            if (ticket != null) {
                val badge = if (totalUpcoming > 1) "NEXT EVENT  ·  $totalUpcoming UPCOMING" else "NEXT EVENT TICKET"
                canvas.drawText(badge, contentLeft, h * 0.27f, kickerPaint)

                val ellipsizedTitle = TextUtils.ellipsize(ticket.title.ifBlank { "Upcoming Event" }, titlePaint, contentW, TextUtils.TruncateAt.END).toString()
                canvas.drawText(ellipsizedTitle, contentLeft, h * 0.50f, titlePaint)

                val dateStr = ticket.eventDateEpochMs?.let {
                    SimpleDateFormat("EEE, MMM dd, yyyy", Locale.US).format(Date(it))
                } ?: ticket.dateText
                val placeStr = ticket.location.ifBlank { "Tap to view details" }
                val metaText = TextUtils.ellipsize("$dateStr  ·  $placeStr", metaPaint, contentW, TextUtils.TruncateAt.END).toString()
                canvas.drawText(metaText, contentLeft, h * 0.67f, metaPaint)

                canvas.drawText(ticket.serialNumber, contentLeft, h * 0.81f, codePaint)
            } else {
                canvas.drawText("UPCOMING COUNTDOWN", contentLeft, h * 0.30f, kickerPaint)
                canvas.drawText("No event scheduled", contentLeft, h * 0.52f, titlePaint)
                val emptySub = TextUtils.ellipsize("Mark a ticket as Upcoming in Create", metaPaint, contentW, TextUtils.TruncateAt.END).toString()
                canvas.drawText(emptySub, contentLeft, h * 0.69f, metaPaint)
            }

            return bitmap
        }
    }
}

object CountdownWidgetUpdater {
    fun requestPin(context: Context): Boolean {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && manager.isRequestPinAppWidgetSupported) {
            val component = ComponentName(appContext, CountdownWidgetProvider::class.java)
            return manager.requestPinAppWidget(component, null, null)
        }
        return false
    }

    internal suspend fun refreshAllBlocking(context: Context) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        val component = ComponentName(appContext, CountdownWidgetProvider::class.java)
        val ids = manager.getAppWidgetIds(component)
        if (ids.isEmpty()) return
        runCatching {
            val (ticket, totalUpcoming) = CountdownWidgetProvider.resolveNextUpcoming(appContext)
            ids.forEach { widgetId ->
                val options = manager.getAppWidgetOptions(widgetId)
                val views = CountdownWidgetProvider.buildRemoteViews(appContext, ticket, totalUpcoming, widgetId, options)
                manager.updateAppWidget(widgetId, views)
            }
        }
    }

    fun refreshAll(context: Context) {
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            refreshAllBlocking(appContext)
        }
    }
}
