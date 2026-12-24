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
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.local.TicketDatabase
import com.example.model.TicketDraft
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class FavoriteTicketWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_CYCLE_TICKET) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val tickets = loadSortedTickets(context)
                    if (tickets.isNotEmpty()) {
                        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                        val nextIdx = (prefs.getInt(KEY_TICKET_INDEX, 0) + 1) % tickets.size
                        prefs.edit().putInt(KEY_TICKET_INDEX, nextIdx).apply()
                    }
                    TicketWidgetUpdater.refreshAllBlocking(context)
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
                val ticket = resolveCurrentTicket(context)
                appWidgetIds.forEach { widgetId ->
                    val options = appWidgetManager.getAppWidgetOptions(widgetId)
                    val views = buildRemoteViews(context, ticket, widgetId, options)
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
                val ticket = resolveCurrentTicket(context)
                val views = buildRemoteViews(context, ticket, appWidgetId, newOptions)
                appWidgetManager.updateAppWidget(appWidgetId, views)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val EXTRA_OPEN_TICKET_ID = "com.example.extra.OPEN_TICKET_ID"
        const val EXTRA_PLAY_VOICE = "com.example.extra.PLAY_VOICE"
        const val EXTRA_WIDGET_ACTION = "com.example.extra.WIDGET_ACTION"
        const val ACTION_CAMERA = "camera"
        const val ACTION_CYCLE_TICKET = "com.example.action.CYCLE_TICKET"

        private const val PREFS_NAME = "ticket_widget_prefs"
        private const val KEY_TICKET_INDEX = "favorite_widget_index"

        internal suspend fun loadSortedTickets(context: Context): List<TicketDraft> {
            return runCatching {
                val all = TicketDatabase.getInstance(context).ticketDao().getAllOnce().map { it.toDomain() }
                // Favorites appear first, then newest memories
                all.sortedWith(compareByDescending<TicketDraft> { it.isFavorite }.thenByDescending { it.id })
            }.getOrDefault(emptyList())
        }

        internal suspend fun resolveCurrentTicket(context: Context): TicketDraft? {
            val tickets = loadSortedTickets(context)
            if (tickets.isEmpty()) return null
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val savedIdx = prefs.getInt(KEY_TICKET_INDEX, 0).coerceAtLeast(0)
            return tickets[savedIdx % tickets.size]
        }

        internal fun buildRemoteViews(
            context: Context,
            ticket: TicketDraft?,
            widgetId: Int,
            options: Bundle? = null
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_favorite_ticket)

            // Match render dimensions loosely to the launcher's allocated widget size for crisp lines
            val minWdp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) ?: 300
            val minHdp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT) ?: 116
            val ratio = (minWdp.toFloat() / minHdp.coerceAtLeast(80).toFloat()).coerceIn(1.8f, 3.8f)
            val renderW = 960
            val renderH = (renderW / ratio).toInt().coerceIn(240, 480)

            val artwork = TicketWidgetArtRenderer.renderFavoriteTicket(
                context = context,
                ticket = ticket,
                widthPx = renderW,
                heightPx = renderH
            )
            views.setImageViewBitmap(R.id.widget_ticket_art, artwork)

            // Main face tap opens the ticket directly (or the app if empty)
            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                data = Uri.parse("ticketmemories://widget/open/${ticket?.id ?: 0L}")
                if (ticket != null) {
                    putExtra(EXTRA_OPEN_TICKET_ID, ticket.id)
                }
            }
            val openPending = PendingIntent.getActivity(
                context,
                200 + widgetId,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_main_tap, openPending)

            // Right stub icon: Cycle to next ticket directly on home screen
            val cycleIntent = Intent(context, FavoriteTicketWidgetProvider::class.java).apply {
                action = ACTION_CYCLE_TICKET
                data = Uri.parse("ticketmemories://widget/cycle/$widgetId")
            }
            val cyclePending = PendingIntent.getBroadcast(
                context,
                300 + widgetId,
                cycleIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_btn_next, cyclePending)

            // Right stub icon: Play attached voice note (triggers tear-off & auto-play!) OR quick Camera
            if (ticket != null && ticket.hasVoiceNote) {
                views.setViewVisibility(R.id.widget_btn_voice, View.VISIBLE)
                views.setViewVisibility(R.id.widget_btn_camera, View.GONE)

                val voiceIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    data = Uri.parse("ticketmemories://widget/voice/${ticket.id}")
                    putExtra(EXTRA_OPEN_TICKET_ID, ticket.id)
                    putExtra(EXTRA_PLAY_VOICE, true)
                }
                val voicePending = PendingIntent.getActivity(
                    context,
                    400 + widgetId,
                    voiceIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widget_btn_voice, voicePending)
            } else {
                views.setViewVisibility(R.id.widget_btn_voice, View.GONE)
                views.setViewVisibility(R.id.widget_btn_camera, View.VISIBLE)

                val camIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    data = Uri.parse("ticketmemories://widget/fav_camera/$widgetId")
                    putExtra(EXTRA_WIDGET_ACTION, ACTION_CAMERA)
                }
                val camPending = PendingIntent.getActivity(
                    context,
                    500 + widgetId,
                    camIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widget_btn_camera, camPending)
            }

            return views
        }
    }
}

object TicketWidgetUpdater {
    fun requestPin(context: Context): Boolean {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && manager.isRequestPinAppWidgetSupported) {
            val component = ComponentName(appContext, FavoriteTicketWidgetProvider::class.java)
            return manager.requestPinAppWidget(component, null, null)
        }
        return false
    }

    internal suspend fun refreshAllBlocking(context: Context) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        val component = ComponentName(appContext, FavoriteTicketWidgetProvider::class.java)
        val ids = manager.getAppWidgetIds(component)
        if (ids.isEmpty()) return

        runCatching {
            val ticket = FavoriteTicketWidgetProvider.resolveCurrentTicket(appContext)
            ids.forEach { widgetId ->
                val options = manager.getAppWidgetOptions(widgetId)
                val views = FavoriteTicketWidgetProvider.buildRemoteViews(appContext, ticket, widgetId, options)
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
