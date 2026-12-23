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
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Handles the timed unlock window and silent system countdown notification for ticket
 * barcode and QR code access.
 */
object TicketCodeUnlockManager {
    const val UNLOCK_DURATION_MS = 10L * 60L * 1000L

    private const val PREFS_NAME = "ticket_code_unlock_prefs"
    private const val KEY_EXPIRES_AT_MS = "unlock_expires_at_ms"

    private const val CHANNEL_ID = "ticket_code_access"
    private const val CHANNEL_NAME = "Ticket Code Access"
    private const val NOTIFICATION_ID = 9401
    private const val REQUEST_OPEN_APP = 9402
    private const val REQUEST_LOCK_NOW = 9403
    private const val REQUEST_EXPIRE_ALARM = 9404

    const val ACTION_LOCK_NOW = "com.example.action.LOCK_TICKET_CODES"
    const val ACTION_UNLOCK_EXPIRED = "com.example.action.TICKET_CODES_UNLOCK_EXPIRED"

    private val _unlockExpiresAtMs = MutableStateFlow(0L)
    val unlockExpiresAtMs: StateFlow<Long> = _unlockExpiresAtMs.asStateFlow()

    fun refreshState(context: Context): Long {
        val appContext = context.applicationContext
        val stored = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getLong(KEY_EXPIRES_AT_MS, 0L)
        val now = System.currentTimeMillis()
        return if (stored > now) {
            _unlockExpiresAtMs.value = stored
            stored
        } else {
            if (stored != 0L) {
                lockNow(appContext)
            } else {
                _unlockExpiresAtMs.value = 0L
            }
            0L
        }
    }

    fun unlock(context: Context): Long {
        val appContext = context.applicationContext
        val expiresAt = System.currentTimeMillis() + UNLOCK_DURATION_MS
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_EXPIRES_AT_MS, expiresAt)
            .apply()
        _unlockExpiresAtMs.value = expiresAt
        showCountdownNotification(appContext, expiresAt)
        scheduleExpiryBroadcast(appContext, expiresAt)
        return expiresAt
    }

    fun lockNow(context: Context) {
        val appContext = context.applicationContext
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_EXPIRES_AT_MS)
            .apply()
        _unlockExpiresAtMs.value = 0L
        cancelExpiryBroadcast(appContext)
        runCatching {
            NotificationManagerCompat.from(appContext).cancel(NOTIFICATION_ID)
        }
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Shows active countdown while ticket barcodes and QR codes are unlocked."
                    setShowBadge(false)
                    enableVibration(false)
                    enableLights(false)
                    setSound(null, null)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    private fun showCountdownNotification(context: Context, expiresAtMs: Long) {
        if (!AnniversaryReminderManager.hasNotificationPermission(context)) return
        ensureChannel(context)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val openPending = PendingIntent.getActivity(
            context,
            REQUEST_OPEN_APP,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val lockIntent = Intent(context, TicketCodeLockReceiver::class.java).apply {
            action = ACTION_LOCK_NOW
        }
        val lockPending = PendingIntent.getBroadcast(
            context,
            REQUEST_LOCK_NOW,
            lockIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val remainingMs = (expiresAtMs - System.currentTimeMillis()).coerceAtLeast(1_000L)

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_widget_star)
            .setContentTitle("Ticket codes unlocked")
            .setContentText("Tap Lock now to hide barcode & QR immediately")
            .setWhen(expiresAtMs)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setTimeoutAfter(remainingMs)
            .setContentIntent(openPending)
            .addAction(0, "Lock now", lockPending)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // Permission revoked concurrently
        }
    }

    private fun scheduleExpiryBroadcast(context: Context, expiresAtMs: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, TicketCodeLockReceiver::class.java).apply {
            action = ACTION_UNLOCK_EXPIRED
        }
        val pending = PendingIntent.getBroadcast(
            context,
            REQUEST_EXPIRE_ALARM,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        runCatching {
            alarmManager.set(AlarmManager.RTC, expiresAtMs, pending)
        }
    }

    private fun cancelExpiryBroadcast(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, TicketCodeLockReceiver::class.java).apply {
            action = ACTION_UNLOCK_EXPIRED
        }
        val pending = PendingIntent.getBroadcast(
            context,
            REQUEST_EXPIRE_ALARM,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        runCatching {
            alarmManager.cancel(pending)
        }
    }
}

class TicketCodeLockReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            TicketCodeUnlockManager.ACTION_LOCK_NOW,
            TicketCodeUnlockManager.ACTION_UNLOCK_EXPIRED -> {
                TicketCodeUnlockManager.lockNow(context)
            }
        }
    }
}
