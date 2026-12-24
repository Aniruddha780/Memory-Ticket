package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.RemoteInput
import com.example.data.chat.E2eeChatEngine
import com.example.data.chat.E2eeEngineHolder
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Handles Instagram / WhatsApp-style inline reply and "Mark as read" actions directly
 * from the Android notification shade without opening the app.
 * Replies are encrypted locally via Signal Protocol before leaving the device.
 */
class ChatReplyReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val convId = intent.getStringExtra(AnniversaryReminderManager.EXTRA_OPEN_CONVERSATION_ID) ?: return
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, 0)
        val senderName = intent.getStringExtra(EXTRA_SENDER_NAME).orEmpty().ifBlank { "Friend" }
        val senderPhotoUrl = intent.getStringExtra(EXTRA_SENDER_PHOTO_URL).orEmpty()

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val activeEngine = E2eeEngineHolder.current
                val tempEngine: E2eeChatEngine? = if (activeEngine != null) {
                    null
                } else {
                    val user = Firebase.auth.currentUser
                    if (user != null) {
                        E2eeChatEngine(
                            context = context.applicationContext,
                            ownerUid = user.uid,
                            ownerName = user.displayName.orEmpty().ifBlank { "Memory Keeper" },
                            ownerPhotoUrl = user.photoUrl?.toString().orEmpty()
                        )
                    } else null
                }
                val engine = activeEngine ?: tempEngine ?: return@launch
                if (tempEngine != null) {
                    tempEngine.ensureReadyForBackgroundSend()
                }

                when (action) {
                    ACTION_INLINE_REPLY -> {
                        val replyText = RemoteInput.getResultsFromIntent(intent)
                            ?.getCharSequence(KEY_TEXT_REPLY)
                            ?.toString()
                            ?.trim()
                            .orEmpty()
                        if (replyText.isNotEmpty()) {
                            val isGroup = convId.startsWith("grp_")
                            val groupTitle = if (isGroup) {
                                engine.getConversationById(convId)?.title.orEmpty().ifBlank { "Group Chat" }
                            } else {
                                senderName
                            }
                            engine.sendTextMessage(convId, replyText)
                            engine.markConversationRead(convId)
                            // Update notification to confirm reply was sent inline (lock screen stays generic via VISIBILITY_PRIVATE)
                            AnniversaryReminderManager.postChatMessagingNotification(
                                context = context.applicationContext,
                                notificationId = notificationId,
                                conversationId = convId,
                                senderName = senderName,
                                senderPhotoUrl = senderPhotoUrl,
                                messageText = "You replied: $replyText",
                                isGroup = isGroup,
                                groupTitle = if (isGroup) groupTitle else ""
                            )
                        }
                    }
                    ACTION_MARK_READ -> {
                        engine.markConversationRead(convId)
                        if (notificationId != 0) {
                            runCatching { NotificationManagerCompat.from(context).cancel(notificationId) }
                        }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_INLINE_REPLY = "com.example.action.CHAT_INLINE_REPLY"
        const val ACTION_MARK_READ = "com.example.action.CHAT_MARK_READ"
        const val KEY_TEXT_REPLY = "key_chat_text_reply"
        const val EXTRA_NOTIFICATION_ID = "extra_chat_notification_id"
        const val EXTRA_SENDER_NAME = "extra_chat_sender_name"
        const val EXTRA_SENDER_PHOTO_URL = "extra_chat_sender_photo_url"
    }
}
