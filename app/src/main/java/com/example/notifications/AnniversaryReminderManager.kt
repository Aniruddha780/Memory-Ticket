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

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (_: SecurityException) {
            // Permission revoked concurrently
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
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (_: SecurityException) {
            // Permission revoked concurrently
        }
    }

    const val CHAT_CHANNEL_ID = "ticket_memories_chat_messages"
    const val EXTRA_OPEN_CONVERSATION_ID = "extra_open_conversation_id"

    fun ensureChatChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(CHAT_CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHAT_CHANNEL_ID,
                    "Chat Messages",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Incoming encrypted messages with sender avatar and quick reply."
                    enableVibration(true)
                    setShowBadge(true)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    /**
     * Posts an Instagram / WhatsApp-style heads-up notification decrypted strictly on-device:
     *  - Sender name + circular profile picture (or vintage monogram circle fallback)
     *  - Decrypted message preview when unlocked
     *  - Generic public version on lock screens (VISIBILITY_PRIVATE)
     *  - Inline writing bar + Send button (RemoteInput) to reply without opening the app
     *  - "Mark as read" button that sends an encrypted READ_ACK
     */
    fun postChatMessagingNotification(
        context: Context,
        notificationId: Int,
        conversationId: String,
        senderName: String,
        senderPhotoUrl: String,
        messageText: String,
        isGroup: Boolean = false,
        groupTitle: String = "",
        timestampMs: Long = System.currentTimeMillis()
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChatChannel(context)

        val safeName = senderName.ifBlank { "Friend" }
        val safeText = messageText.ifBlank {
            if (isGroup) "You received a new group message." else "You received a new message."
        }
        val avatarBitmap = loadCircularAvatarBitmap(context, senderPhotoUrl, safeName)
        val senderIcon = androidx.core.graphics.drawable.IconCompat.createWithBitmap(avatarBitmap)

        val senderPerson = androidx.core.app.Person.Builder()
            .setName(safeName)
            .setIcon(senderIcon)
            .setImportant(true)
            .build()

        val mePerson = androidx.core.app.Person.Builder()
            .setName("You")
            .build()

        val messagingStyle = NotificationCompat.MessagingStyle(mePerson)
        messagingStyle.isGroupConversation = isGroup
        if (isGroup && groupTitle.isNotBlank()) {
            messagingStyle.setConversationTitle(groupTitle)
        }
        messagingStyle.addMessage(safeText, timestampMs, senderPerson)

        // Open exact chat thread on tap
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            data = Uri.parse("ticketmemories://openchat/$conversationId")
            putExtra(EXTRA_OPEN_CONVERSATION_ID, conversationId)
        }
        val contentPending = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Inline writing bar + Send button (RemoteInput)
        val remoteInput = androidx.core.app.RemoteInput.Builder(ChatReplyReceiver.KEY_TEXT_REPLY)
            .setLabel("Message $safeName…")
            .build()

        val replyIntent = Intent(context, ChatReplyReceiver::class.java).apply {
            action = ChatReplyReceiver.ACTION_INLINE_REPLY
            putExtra(EXTRA_OPEN_CONVERSATION_ID, conversationId)
            putExtra(ChatReplyReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(ChatReplyReceiver.EXTRA_SENDER_NAME, safeName)
            putExtra(ChatReplyReceiver.EXTRA_SENDER_PHOTO_URL, senderPhotoUrl)
        }
        val replyFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val replyPending = PendingIntent.getBroadcast(
            context,
            notificationId + 10_000,
            replyIntent,
            replyFlags
        )
        val replyAction = NotificationCompat.Action.Builder(
            android.R.drawable.ic_menu_send,
            "Reply",
            replyPending
        )
            .addRemoteInput(remoteInput)
            .setAllowGeneratedReplies(true)
            .setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_REPLY)
            .setShowsUserInterface(false)
            .build()

        // Mark as read action
        val readIntent = Intent(context, ChatReplyReceiver::class.java).apply {
            action = ChatReplyReceiver.ACTION_MARK_READ
            putExtra(EXTRA_OPEN_CONVERSATION_ID, conversationId)
            putExtra(ChatReplyReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(ChatReplyReceiver.EXTRA_SENDER_NAME, safeName)
        }
        val readPending = PendingIntent.getBroadcast(
            context,
            notificationId + 20_000,
            readIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val readAction = NotificationCompat.Action.Builder(
            0,
            "Mark as read",
            readPending
        )
            .setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_MARK_AS_READ)
            .setShowsUserInterface(false)
            .build()

        // Generic lock-screen fallback (no plaintext exposed on locked screen)
        val publicFallback = NotificationCompat.Builder(context, CHAT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_widget_star)
            .setContentTitle("Ticket Memories")
            .setContentText("You received a new message.")
            .build()

        val notification = NotificationCompat.Builder(context, CHAT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_widget_star)
            .setLargeIcon(avatarBitmap)
            .setStyle(messagingStyle)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicFallback)
            .setColor(0xFF65432F.toInt())
            .setAutoCancel(true)
            .setContentIntent(contentPending)
            .addAction(replyAction)
            .addAction(readAction)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (_: SecurityException) {
            // Permission revoked concurrently
        }
    }

    /**
     * Fetches and crops the sender's profile picture into a circular bitmap, falling back
     * to a warm dark brown vintage monogram circle when offline or missing photoUrl.
     */
    private fun loadCircularAvatarBitmap(
        context: Context,
        photoUrl: String,
        senderName: String
    ): android.graphics.Bitmap {
        val sizePx = 128
        if (photoUrl.startsWith("http", ignoreCase = true)) {
            val remote = runCatching {
                val conn = (java.net.URL(photoUrl).openConnection() as java.net.HttpURLConnection).apply {
                    connectTimeout = 3000
                    readTimeout = 3000
                    doInput = true
                }
                try {
                    conn.inputStream.use { android.graphics.BitmapFactory.decodeStream(it) }
                } finally {
                    conn.disconnect()
                }
            }.getOrNull()
            if (remote != null && remote.width > 0 && remote.height > 0) {
                val output = android.graphics.Bitmap.createBitmap(sizePx, sizePx, android.graphics.Bitmap.Config.ARGB_8888)
                val canvas = android.graphics.Canvas(output)
                val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
                val path = android.graphics.Path().apply {
                    addOval(0f, 0f, sizePx.toFloat(), sizePx.toFloat(), android.graphics.Path.Direction.CW)
                }
                canvas.clipPath(path)
                val scale = maxOf(sizePx.toFloat() / remote.width, sizePx.toFloat() / remote.height)
                val dx = (sizePx - remote.width * scale) / 2f
                val dy = (sizePx - remote.height * scale) / 2f
                val matrix = android.graphics.Matrix().apply {
                    setScale(scale, scale)
                    postTranslate(dx, dy)
                }
                canvas.drawBitmap(remote, matrix, paint)
                remote.recycle()
                return output
            } else {
                remote?.recycle()
            }
        }
        // Fallback vintage brown monogram circle (#65432F with #FAF8F5 initial)
        val output = android.graphics.Bitmap.createBitmap(sizePx, sizePx, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(output)
        val bgPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF65432F.toInt()
        }
        canvas.drawCircle(sizePx / 2f, sizePx / 2f, sizePx / 2f, bgPaint)
        val textPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFAF8F5.toInt()
            textSize = sizePx * 0.48f
            textAlign = android.graphics.Paint.Align.CENTER
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.SERIF, android.graphics.Typeface.BOLD)
        }
        val initial = senderName.trim().take(1).uppercase().ifBlank { "?" }
        val yOffset = (sizePx / 2f) - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(initial, sizePx / 2f, yOffset, textPaint)
        return output
    }
}

