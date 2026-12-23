package com.example.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.PreferencesRepository
import com.example.data.local.TicketDatabase
import com.example.ui.components.MemoriesAnalytics
import com.example.widget.FavoriteTicketWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar

class AnniversaryReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val (enabled, _, _) = PreferencesRepository(context).getReminderScheduleSync()
                if (!enabled) return@launch
                AnniversaryReminderManager.evaluateAndNotify(context)
            } finally {
                pendingResult.finish()
            }
        }
    }
}

object AnniversaryReminderManager {
    private const val CHANNEL_ID = "ticket_memories_reminders"
    private const val CHANNEL_NAME = "Anniversaries & Event Reminders"
    private const val ALARM_REQUEST_CODE = 7101

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Gentle reminders for ticket anniversaries and upcoming countdown events."
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun scheduleDaily(context: Context, hour: Int, minute: Int) {
        ensureChannel(context)
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(appContext, AnniversaryReminderReceiver::class.java)
        val pending = PendingIntent.getBroadcast(
            appContext,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis() + 60_000L) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        // Inexact daily alarm requires zero restricted exact-alarm permissions.
        alarmManager.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            target.timeInMillis,
            AlarmManager.INTERVAL_DAY,
            pending
        )
    }

    fun cancel(context: Context) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(appContext, AnniversaryReminderReceiver::class.java)
        val pending = PendingIntent.getBroadcast(
            appContext,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pending)
    }

    suspend fun evaluateAndNotify(context: Context) {
        if (!hasNotificationPermission(context)) return
        ensureChannel(context)
        val tickets = runCatching {
            TicketDatabase.getInstance(context).ticketDao().getAllOnce().map { it.toDomain() }
        }.getOrDefault(emptyList())
        if (tickets.isEmpty()) return

        val anniversaries = MemoriesAnalytics.findOnThisDayMatches(tickets)
        anniversaries.firstOrNull()?.let { match ->
            postTicketNotification(
                context = context,
                notificationId = 8100 + (match.ticket.id.toInt() % 50),
                title = "${match.badgeLabel}: ${match.ticket.title}",
                body = match.ticket.location.ifBlank { "Tap to flip open this memory ticket." },
                ticketId = match.ticket.id
            )
        }

        val upcoming = MemoriesAnalytics.findUpcomingEventAlerts(tickets)
        upcoming.firstOrNull()?.let { (ticket, label) ->
            postTicketNotification(
                context = context,
                notificationId = 8200 + (ticket.id.toInt() % 50),
                title = "$label · ${ticket.title}",
                body = ticket.location.ifBlank { "Your event countdown ticket is ready." },
                ticketId = ticket.id
            )
        }
    }

    fun sendPreviewNotification(context: Context): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannel(context)
        postTicketNotification(
            context = context,
            notificationId = 8999,
            title = "Ticket Memories · Reminder Preview",
            body = "You'll receive gentle notes like this for anniversaries and upcoming events.",
            ticketId = null
        )
        return true
    }

    private fun postTicketNotification(
        context: Context,
        notificationId: Int,
        title: String,
        body: String,
        ticketId: Long?
    ) {
        if (!hasNotificationPermission(context)) return
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            data = Uri.parse("ticketmemories://reminder/${ticketId ?: 0L}/$notificationId")
            if (ticketId != null && ticketId > 0L) {
                putExtra(FavoriteTicketWidgetProvider.EXTRA_OPEN_TICKET_ID, ticketId)
            }
        }
        val pending = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_widget_star)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pending)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }

    fun postChatNotification(
        context: Context,
        notificationId: Int,
        title: String,
        body: String
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannel(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pending = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_widget_star)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pending)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }
}
