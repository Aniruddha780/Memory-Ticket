package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.chat.IncomingChatBanner
import kotlinx.coroutines.delay

/**
 * Instagram / WhatsApp-style floating in-app message banner.
 * Displays the sender's circular profile picture, sender name, locally decrypted message text,
 * AND an inline writing bar + Send button so users can reply immediately without
 * leaving the screen they are on.
 */
@Composable
fun InAppChatBannerOverlay(
    banner: IncomingChatBanner?,
    onOpenChat: (IncomingChatBanner) -> Unit,
    onSendQuickReply: (IncomingChatBanner, String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var replyText by remember(banner?.messageId) { mutableStateOf("") }
    var isFocused by remember(banner?.messageId) { mutableStateOf(false) }

    // Auto-dismiss after 9 seconds unless the user is actively typing a reply
    LaunchedEffect(banner?.messageId, isFocused, replyText) {
        if (banner != null && !isFocused && replyText.isEmpty()) {
            delay(9_000)
            onDismiss()
        }
    }

    AnimatedVisibility(
        visible = banner != null,
        enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        val current = banner ?: return@AnimatedVisibility
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = ChatPalette.Background,
            shadowElevation = 10.dp,
            border = BorderStroke(1.dp, ChatPalette.SubtleBorder),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("in_app_chat_banner")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                // Header: Avatar + Sender + Message + Close
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenChat(current) },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ChatAvatar(
                        name = current.senderName,
                        photoUrl = current.senderPhotoUrl,
                        sizeDp = 42
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (current.isGroup && current.groupTitle.isNotBlank())
                                    "${current.senderName} · ${current.groupTitle}"
                                else current.senderName,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = ChatPalette.PrimaryBrown,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = "Encrypted",
                                tint = ChatPalette.VerifiedSage,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                        Spacer(Modifier.height(1.dp))
                        Text(
                            text = current.messageText,
                            style = MaterialTheme.typography.bodySmall,
                            color = ChatPalette.SecondaryBrown,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("in_app_banner_dismiss_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Dismiss notification",
                            tint = ChatPalette.MutedBrown,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Inline quick-reply writing bar + Send button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = ChatPalette.CardCream,
                        border = BorderStroke(1.dp, ChatPalette.SubtleBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (replyText.isEmpty()) {
                                Text(
                                    text = "Reply to ${current.senderName}…",
                                    fontSize = 13.sp,
                                    color = ChatPalette.MutedBrown,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = replyText,
                                onValueChange = { replyText = it },
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = ChatPalette.PrimaryBrown,
                                    fontSize = 13.sp
                                ),
                                cursorBrush = SolidColor(ChatPalette.PrimaryBrown),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusChanged { isFocused = it.isFocused }
                                    .testTag("in_app_banner_reply_input")
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = if (replyText.isNotBlank()) ChatPalette.PrimaryBrown else ChatPalette.SubtleBorder,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(enabled = replyText.isNotBlank()) {
                                val text = replyText.trim()
                                replyText = ""
                                onSendQuickReply(current, text)
                            }
                            .testTag("in_app_banner_send_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Send quick reply",
                                tint = ChatPalette.Background,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Reusable circular avatar displaying the user's real profile picture via Coil,
 * with a warm dark brown vintage monogram fallback when offline or missing photoUrl.
 */
@Composable
fun ChatAvatar(
    name: String,
    photoUrl: String,
    sizeDp: Int = 44,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(ChatPalette.PrimaryBrown),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = name.trim().take(1).uppercase().ifBlank { "?" },
            color = ChatPalette.Background,
            fontWeight = FontWeight.Bold,
            fontSize = (sizeDp * 0.4f).sp
        )
        if (photoUrl.startsWith("http", ignoreCase = true)) {
            AsyncImage(
                model = photoUrl,
                contentDescription = "$name profile picture",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(sizeDp.dp)
                    .clip(CircleShape)
            )
        }
    }
}
