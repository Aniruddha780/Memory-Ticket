package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.local.TicketDatabase
import com.example.ui.components.MemoriesAnalytics
import com.example.ui.components.OnThisDayMatch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class OnThisDayWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_SHUFFLE_THROWBACK) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    val nextOffset = prefs.getInt(KEY_SHUFFLE_OFFSET, 0) + 1
                    prefs.edit().putInt(KEY_SHUFFLE_OFFSET, nextOffset).apply()
                    OnThisDayWidgetUpdater.refreshAllBlocking(context)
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
                val match = resolveThrowback(context)
                appWidgetIds.forEach { widgetId ->
                    val options = appWidgetManager.getAppWidgetOptions(widgetId)
                    val views = buildRemoteViews(context, match, widgetId, options)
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
                val match = resolveThrowback(context)
                val views = buildRemoteViews(context, match, appWidgetId, newOptions)
                appWidgetManager.updateAppWidget(appWidgetId, views)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_SHUFFLE_THROWBACK = "com.example.action.SHUFFLE_THROWBACK"
        private const val PREFS_NAME = "ticket_otd_widget_prefs"
        private const val KEY_SHUFFLE_OFFSET = "otd_shuffle_offset"

        internal suspend fun resolveThrowback(context: Context): OnThisDayMatch? {
            return runCatching {
                val tickets = TicketDatabase.getInstance(context).ticketDao().getAllOnce().map { it.toDomain() }
                val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val offset = prefs.getInt(KEY_SHUFFLE_OFFSET, 0)
                MemoriesAnalytics.findThrowbackTicket(tickets, offset = offset)
            }.getOrNull()
        }

        internal fun buildRemoteViews(
            context: Context,
            match: OnThisDayMatch?,
            widgetId: Int,
            options: Bundle? = null
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_on_this_day)
            val minWdp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) ?: 300
            val minHdp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT) ?: 116
            val ratio = (minWdp.toFloat() / minHdp.coerceAtLeast(80).toFloat()).coerceIn(1.8f, 3.8f)
            val renderW = 960
            val renderH = (renderW / ratio).toInt().coerceIn(240, 480)

            val ticket = match?.ticket
            val styledTicket = match?.let { it.ticket.copy(extraDetail = it.badgeLabel) }
            val artwork = TicketWidgetArtRenderer.renderFavoriteTicket(
                context = context,
                ticket = styledTicket,
                widthPx = renderW,
                heightPx = renderH
            )
            views.setImageViewBitmap(R.id.otd_widget_art, artwork)

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                data = Uri.parse("ticketmemories://otd_widget/open/${ticket?.id ?: 0L}")
                if (ticket != null) {
                    putExtra(FavoriteTicketWidgetProvider.EXTRA_OPEN_TICKET_ID, ticket.id)
                }
            }
            val openPending = PendingIntent.getActivity(
                context,
                700 + widgetId,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.otd_widget_main_tap, openPending)

            val shuffleIntent = Intent(context, OnThisDayWidgetProvider::class.java).apply {
                action = ACTION_SHUFFLE_THROWBACK
                data = Uri.parse("ticketmemories://otd_widget/shuffle/$widgetId")
            }
            val shufflePending = PendingIntent.getBroadcast(
                context,
                800 + widgetId,
                shuffleIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.otd_widget_btn_shuffle, shufflePending)
            return views
        }
    }
}

object OnThisDayWidgetUpdater {
    fun requestPin(context: Context): Boolean {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && manager.isRequestPinAppWidgetSupported) {
            val component = ComponentName(appContext, OnThisDayWidgetProvider::class.java)
            return manager.requestPinAppWidget(component, null, null)
        }
        return false
    }

    internal suspend fun refreshAllBlocking(context: Context) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        val component = ComponentName(appContext, OnThisDayWidgetProvider::class.java)
        val ids = manager.getAppWidgetIds(component)
        if (ids.isEmpty()) return
        runCatching {
            val match = OnThisDayWidgetProvider.resolveThrowback(appContext)
            ids.forEach { widgetId ->
                val options = manager.getAppWidgetOptions(widgetId)
                val views = OnThisDayWidgetProvider.buildRemoteViews(appContext, match, widgetId, options)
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
