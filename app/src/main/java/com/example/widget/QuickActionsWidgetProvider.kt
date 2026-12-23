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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class QuickActionsWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val count = runCatching {
                    TicketDatabase.getInstance(context).ticketDao().getAllOnce().size
                }.getOrDefault(0)
                appWidgetIds.forEach { widgetId ->
                    val options = appWidgetManager.getAppWidgetOptions(widgetId)
                    val views = buildRemoteViews(context, count, options)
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
                val count = runCatching {
                    TicketDatabase.getInstance(context).ticketDao().getAllOnce().size
                }.getOrDefault(0)
                val views = buildRemoteViews(context, count, newOptions)
                appWidgetManager.updateAppWidget(appWidgetId, views)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val EXTRA_WIDGET_ACTION = "com.example.extra.WIDGET_ACTION"
        const val ACTION_CAMERA = "camera"
        const val ACTION_UPLOAD = "upload"
        const val ACTION_MEMORIES = "memories"
        const val ACTION_SCAN = "scan"

        internal fun buildRemoteViews(
            context: Context,
            ticketCount: Int,
            options: Bundle? = null
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_quick_actions)

            val minWdp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) ?: 300
            val minHdp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT) ?: 78
            val ratio = (minWdp.toFloat() / minHdp.coerceAtLeast(60).toFloat()).coerceIn(2.6f, 5.2f)
            val renderW = 920
            val renderH = (renderW / ratio).toInt().coerceIn(170, 320)

            val stripBitmap = TicketWidgetArtRenderer.renderQuickActionsStrip(
                ticketCount = ticketCount,
                widthPx = renderW,
                heightPx = renderH
            )
            views.setImageViewBitmap(R.id.qa_strip_bg, stripBitmap)

            views.setOnClickPendingIntent(R.id.qa_btn_camera, actionPendingIntent(context, ACTION_CAMERA, 101))
            views.setOnClickPendingIntent(R.id.qa_btn_upload, actionPendingIntent(context, ACTION_UPLOAD, 102))
            views.setOnClickPendingIntent(R.id.qa_btn_memories, actionPendingIntent(context, ACTION_MEMORIES, 103))
            views.setOnClickPendingIntent(R.id.qa_btn_scan, actionPendingIntent(context, ACTION_SCAN, 104))
            views.setOnClickPendingIntent(R.id.qa_widget_root, actionPendingIntent(context, "", 100))
            return views
        }

        private fun actionPendingIntent(context: Context, action: String, requestCode: Int): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                // Unique URI guarantees Android keeps every widget button's PendingIntent distinct
                data = Uri.parse("ticketmemories://widget/action/${action.ifEmpty { "home" }}")
                if (action.isNotEmpty()) {
                    putExtra(EXTRA_WIDGET_ACTION, action)
                }
            }
            return PendingIntent.getActivity(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}

object QuickActionsWidgetUpdater {
    fun requestPin(context: Context): Boolean {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && manager.isRequestPinAppWidgetSupported) {
            val component = ComponentName(appContext, QuickActionsWidgetProvider::class.java)
            return manager.requestPinAppWidget(component, null, null)
        }
        return false
    }

    fun refreshAll(context: Context) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        val component = ComponentName(appContext, QuickActionsWidgetProvider::class.java)
        val ids = manager.getAppWidgetIds(component)
        if (ids.isEmpty()) return

        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                val count = TicketDatabase.getInstance(appContext).ticketDao().getAllOnce().size
                ids.forEach { widgetId ->
                    val options = manager.getAppWidgetOptions(widgetId)
                    val views = QuickActionsWidgetProvider.buildRemoteViews(appContext, count, options)
                    manager.updateAppWidget(widgetId, views)
                }
            }
        }
    }
}
