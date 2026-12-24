package com.example.ui.components

import android.content.ActivityNotFoundException
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.chat.DirectoryUser
import com.example.data.remote.ChatRepository
import com.example.ui.theme.CourierPrimeFamily
import java.util.Locale

/**
 * Pinterest-style "Invite your friends" bottom sheet featuring:
 *  - Brown dotted vintage profile card (matching Wrapped slide 0) with avatar on the left,
 *    display name, and email on the right
 *  - Quick "Share invite link" row with friend avatars and a Search button
 *  - Collapsible "Have a friend's link?" paste input
 *  - Scrollable direct-share app buttons (Copy link, Telegram, WhatsApp, Messages,
 *    Messenger, Instagram, Gmail, Facebook, More...)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InviteFriendsBottomSheet(
    userName: String,
    userEmail: String,
    userPhotoUrl: String,
    inviteLink: String,
    quickSharePeople: List<DirectoryUser>,
    isJoiningByLink: Boolean,
    onCopyLink: (String) -> Unit,
    onQuickSharePerson: (DirectoryUser) -> Unit,
    onSearchFriends: () -> Unit,
    onJoinByLink: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var pasteInput by remember { mutableStateOf("") }
    val shareText = remember(inviteLink) { ChatRepository.buildInviteShareText(inviteLink) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ChatPalette.Background,
        contentColor = ChatPalette.PrimaryBrown,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 10.dp)
                    .width(40.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(ChatPalette.SubtleBorder)
            )
        },
        modifier = Modifier.testTag("invite_friends_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(bottom = 20.dp)
        ) {
            // Full-width brown dotted arched profile card (no side margins, no ticket notches, no link)
            WrappedStyleProfileCard(
                userName = userName.ifBlank { "Memory Keeper" },
                userEmail = userEmail,
                userPhotoUrl = userPhotoUrl,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(10.dp))

            // Copy link button centered beneath card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                TextButton(
                    onClick = { onCopyLink(inviteLink) },
                    modifier = Modifier.testTag("invite_sheet_copy_top_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = null,
                        tint = ChatPalette.PrimaryBrown,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Copy my invite link",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                        color = ChatPalette.PrimaryBrown
                    )
                }
            }

            // Always-visible paste-link box to start chatting immediately
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Paste a friend's link to chat",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = ChatPalette.PrimaryBrown
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = pasteInput,
                        onValueChange = { pasteInput = it },
                        placeholder = {
                            Text("Paste link or code", color = ChatPalette.MutedBrown, fontSize = 14.sp)
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    val clip = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty().trim()
                                    if (clip.isNotEmpty()) {
                                        pasteInput = clip
                                    }
                                },
                                modifier = Modifier.testTag("invite_sheet_clipboard_paste_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ContentPaste,
                                    contentDescription = "Paste from clipboard",
                                    tint = ChatPalette.SecondaryBrown,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(50),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ChatPalette.PrimaryBrown,
                            unfocusedBorderColor = ChatPalette.SubtleBorder,
                            focusedContainerColor = ChatPalette.CardCream,
                            unfocusedContainerColor = ChatPalette.CardCream,
                            focusedTextColor = ChatPalette.PrimaryBrown,
                            unfocusedTextColor = ChatPalette.PrimaryBrown,
                            cursorColor = ChatPalette.PrimaryBrown
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("invite_link_paste_input")
                    )
                    Button(
                        enabled = !isJoiningByLink && pasteInput.isNotBlank(),
                        onClick = { onJoinByLink(pasteInput.trim()) },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ChatPalette.PrimaryBrown,
                            contentColor = ChatPalette.Background
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("invite_link_join_button")
                    ) {
                        Text(if (isJoiningByLink) "…" else "Chat")
                    }
                }
            }

            HorizontalDivider(
                color = ChatPalette.SoftDivider,
                modifier = Modifier.padding(top = 12.dp, bottom = 16.dp)
            )

            // Share invite link quick-send row (matching Pinterest screenshot)
            Text(
                text = "Share invite link",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp
                ),
                color = ChatPalette.PrimaryBrown,
                modifier = Modifier.padding(horizontal = 20.dp)
            )

            Spacer(Modifier.height(14.dp))

            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(quickSharePeople.take(8), key = { "quick_${it.userId}" }) { person ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(68.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onQuickSharePerson(person) }
                            .padding(vertical = 4.dp)
                            .testTag("invite_quick_person_${person.userId}")
                    ) {
                        ChatAvatar(
                            name = person.displayName,
                            photoUrl = person.photoUrl,
                            sizeDp = 56
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = person.displayName,
                            style = MaterialTheme.typography.bodySmall,
                            color = ChatPalette.PrimaryBrown,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            lineHeight = 14.sp
                        )
                    }
                }

                item(key = "quick_search") {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(68.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = onSearchFriends)
                            .padding(vertical = 4.dp)
                            .testTag("invite_search_people_button")
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = ChatPalette.CardSoft,
                            modifier = Modifier.size(56.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.PersonAdd,
                                    contentDescription = "Search friends",
                                    tint = ChatPalette.PrimaryBrown,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Search",
                            style = MaterialTheme.typography.bodySmall,
                            color = ChatPalette.PrimaryBrown,
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(Modifier.height(22.dp))

            // Direct-app share row (Copy link, Telegram, WhatsApp, Messages, Messenger, Instagram, Gmail, Facebook, More)
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "share_copy") {
                    DirectShareTile(
                        label = "Copy link",
                        testTag = "invite_share_copy_button",
                        onClick = { onCopyLink(inviteLink) },
                        icon = {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = ChatPalette.PrimaryBrown,
                                modifier = Modifier.size(54.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.Link,
                                        contentDescription = "Copy link",
                                        tint = ChatPalette.Background,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                        }
                    )
                }

                item(key = "share_telegram") {
                    DirectShareTile(
                        label = "Telegram",
                        testTag = "invite_share_telegram_button",
                        onClick = {
                            shareToPackage(
                                context = context,
                                packages = listOf("org.telegram.messenger", "org.telegram.messenger.web"),
                                text = shareText
                            )
                        },
                        icon = { TelegramBadge(Modifier.size(54.dp)) }
                    )
                }

                item(key = "share_whatsapp") {
                    DirectShareTile(
                        label = "WhatsApp",
                        testTag = "invite_share_whatsapp_button",
                        onClick = {
                            shareToPackage(
                                context = context,
                                packages = listOf("com.whatsapp", "com.whatsapp.w4b"),
                                text = shareText
                            )
                        },
                        icon = { WhatsAppBadge(Modifier.size(54.dp)) }
                    )
                }

                item(key = "share_messages") {
                    DirectShareTile(
                        label = "Messages",
                        testTag = "invite_share_messages_button",
                        onClick = { shareViaSms(context, shareText) },
                        icon = { MessagesBadge(Modifier.size(54.dp)) }
                    )
                }

                item(key = "share_messenger") {
                    DirectShareTile(
                        label = "Messenger",
                        testTag = "invite_share_messenger_button",
                        onClick = {
                            shareToPackage(
                                context = context,
                                packages = listOf("com.facebook.orca"),
                                text = shareText
                            )
                        },
                        icon = { MessengerBadge(Modifier.size(54.dp)) }
                    )
                }

                item(key = "share_instagram") {
                    DirectShareTile(
                        label = "Instagram",
                        testTag = "invite_share_instagram_button",
                        onClick = {
                            shareToPackage(
                                context = context,
                                packages = listOf("com.instagram.android"),
                                text = shareText
                            )
                        },
                        icon = { InstagramBadge(Modifier.size(54.dp)) }
                    )
                }

                item(key = "share_gmail") {
                    DirectShareTile(
                        label = "Gmail",
                        testTag = "invite_share_gmail_button",
                        onClick = { shareViaGmail(context, shareText) },
                        icon = { GmailBadge(Modifier.size(54.dp)) }
                    )
                }

                item(key = "share_facebook") {
                    DirectShareTile(
                        label = "Facebook",
                        testTag = "invite_share_facebook_button",
                        onClick = {
                            shareToPackage(
                                context = context,
                                packages = listOf("com.facebook.katana", "com.facebook.lite"),
                                text = shareText
                            )
                        },
                        icon = { FacebookBadge(Modifier.size(54.dp)) }
                    )
                }

                item(key = "share_more") {
                    DirectShareTile(
                        label = "More",
                        testTag = "invite_share_more_button",
                        onClick = { openSystemShareChooser(context, shareText) },
                        icon = {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = ChatPalette.CardSoft,
                                border = BorderStroke(1.dp, ChatPalette.SubtleBorder),
                                modifier = Modifier.size(54.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.MoreHoriz,
                                        contentDescription = "More share options",
                                        tint = ChatPalette.PrimaryBrown,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }
                        }
                    )
                }
            }
        }
    }
}

/**
 * Full-width brown dotted arched profile card (zero side margins, no ticket notches,
 * no dashed ticket frame, no invite link text, and gentle arched bottom so it isn't a rectangle).
 */
@Composable
private fun WrappedStyleProfileCard(
    userName: String,
    userEmail: String,
    userPhotoUrl: String,
    modifier: Modifier = Modifier
) {
    val wrappedBrownBrush = remember {
        Brush.verticalGradient(
            listOf(Color(0xFF3E2D22), Color(0xFF5A4030), Color(0xFF2D211A))
        )
    }
    val creamText = Color(0xFFFAF3EA)
    val softCream = Color(0xFFEFE3D2)
    val goldAccent = Color(0xFFE7CFA8)
    val fallbackHandle = remember(userName) {
        val clean = userName.lowercase(Locale.US).filter { it.isLetterOrDigit() }.take(18)
        if (clean.isNotEmpty()) "@$clean" else "Ticket Memories"
    }

    val archedCardShape = remember {
        GenericShape { size, _ ->
            val w = size.width
            val h = size.height
            val curveDrop = (h * 0.22f).coerceAtLeast(24f)
            moveTo(0f, 0f)
            lineTo(w, 0f)
            lineTo(w, h - curveDrop)
            quadraticTo(w * 0.5f, h + curveDrop * 0.55f, 0f, h - curveDrop)
            close()
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(archedCardShape)
            .background(wrappedBrownBrush)
            .testTag("invite_profile_card")
    ) {
        // Subtle cream dot pattern matching Wrapped first slide
        PaperGrainOverlay(
            modifier = Modifier.matchParentSize(),
            dotColor = creamText.copy(alpha = 0.08f)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 22.dp, end = 22.dp, top = 30.dp, bottom = 46.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: Circular profile picture
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(goldAccent.copy(alpha = 0.22f))
                    .padding(2.dp)
            ) {
                ChatAvatar(
                    name = userName,
                    photoUrl = userPhotoUrl,
                    sizeDp = 68
                )
            }

            Spacer(Modifier.width(16.dp))

            // Right: Name and email only
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = userName,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = creamText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = userEmail.ifBlank { fallbackHandle },
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.5.sp),
                    color = softCream.copy(alpha = 0.9f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun DirectShareTile(
    label: String,
    testTag: String,
    onClick: () -> Unit,
    icon: @Composable () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(68.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 2.dp)
            .testTag(testTag)
    ) {
        icon()
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
            color = ChatPalette.PrimaryBrown,
            textAlign = TextAlign.Center,
            maxLines = 2,
            lineHeight = 13.sp,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TelegramBadge(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF2AABEE)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(26.dp)) {
            val w = size.width
            val h = size.height
            val plane = Path().apply {
                moveTo(w * 0.92f, h * 0.14f)
                lineTo(w * 0.08f, h * 0.48f)
                lineTo(w * 0.36f, h * 0.59f)
                lineTo(w * 0.78f, h * 0.28f)
                lineTo(w * 0.47f, h * 0.65f)
                lineTo(w * 0.74f, h * 0.86f)
                close()
            }
            drawPath(plane, color = Color.White)
        }
    }
}

@Composable
private fun WhatsAppBadge(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF25D366)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(30.dp)) {
            val w = size.width
            val h = size.height
            val stroke = Stroke(width = w * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            drawCircle(
                color = Color.White,
                radius = w * 0.38f,
                center = Offset(w * 0.52f, h * 0.48f),
                style = stroke
            )
            // Speech bubble tail
            val tail = Path().apply {
                moveTo(w * 0.23f, h * 0.71f)
                lineTo(w * 0.13f, h * 0.89f)
                lineTo(w * 0.34f, h * 0.80f)
            }
            drawPath(tail, color = Color.White, style = stroke)
            // Simplified phone handset curve inside bubble
            val handset = Path().apply {
                moveTo(w * 0.40f, h * 0.35f)
                quadraticTo(w * 0.42f, h * 0.56f, w * 0.65f, h * 0.60f)
            }
            drawPath(
                handset,
                color = Color.White,
                style = Stroke(width = w * 0.10f, cap = StrokeCap.Round)
            )
        }
    }
}

@Composable
private fun MessagesBadge(modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(0.8.dp, ChatPalette.SubtleBorder.copy(alpha = 0.7f)),
        modifier = modifier
    ) {
        Box(contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(34.dp)) {
            val w = size.width
            val h = size.height
            val bubble = Path().apply {
                addRoundRect(
                    androidx.compose.ui.geometry.RoundRect(
                        rect = Rect(w * 0.10f, h * 0.14f, w * 0.90f, h * 0.74f),
                        cornerRadius = CornerRadius(w * 0.22f, w * 0.22f)
                    )
                )
            }
            drawPath(bubble, color = Color(0xFF1A73E8))
            val tail = Path().apply {
                moveTo(w * 0.28f, h * 0.70f)
                lineTo(w * 0.14f, h * 0.90f)
                lineTo(w * 0.48f, h * 0.72f)
                close()
            }
            drawPath(tail, color = Color(0xFF1A73E8))
            // Two soft message lines
            drawLine(
                color = Color.White,
                start = Offset(w * 0.28f, h * 0.38f),
                end = Offset(w * 0.72f, h * 0.38f),
                strokeWidth = h * 0.08f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color.White.copy(alpha = 0.85f),
                start = Offset(w * 0.28f, h * 0.54f),
                end = Offset(w * 0.58f, h * 0.54f),
                strokeWidth = h * 0.08f,
                cap = StrokeCap.Round
            )
        }
        }
    }
}

@Composable
private fun MessengerBadge(modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(0.8.dp, ChatPalette.SubtleBorder.copy(alpha = 0.7f)),
        modifier = modifier
    ) {
        Box(contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(32.dp)) {
            val w = size.width
            val h = size.height
            drawOval(
                color = Color(0xFF0084FF),
                topLeft = Offset(w * 0.08f, h * 0.08f),
                size = Size(w * 0.84f, h * 0.76f)
            )
            val tail = Path().apply {
                moveTo(w * 0.24f, h * 0.72f)
                lineTo(w * 0.20f, h * 0.94f)
                lineTo(w * 0.42f, h * 0.81f)
                close()
            }
            drawPath(tail, color = Color(0xFF0084FF))
            // Bolt
            val bolt = Path().apply {
                moveTo(w * 0.26f, h * 0.55f)
                lineTo(w * 0.46f, h * 0.34f)
                lineTo(w * 0.56f, h * 0.46f)
                lineTo(w * 0.75f, h * 0.35f)
                lineTo(w * 0.55f, h * 0.57f)
                lineTo(w * 0.45f, h * 0.45f)
                close()
            }
            drawPath(bolt, color = Color.White)
        }
        }
    }
}

@Composable
private fun InstagramBadge(modifier: Modifier = Modifier) {
    val igBrush = remember {
        Brush.linearGradient(
            colors = listOf(
                Color(0xFF833AB4),
                Color(0xFFE1306C),
                Color(0xFFFD1D1D),
                Color(0xFFFCAF45)
            ),
            start = Offset(0f, 0f),
            end = Offset(150f, 150f)
        )
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(igBrush),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(28.dp)) {
            val w = size.width
            val h = size.height
            val stroke = Stroke(width = w * 0.09f)
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(w * 0.1f, h * 0.1f),
                size = Size(w * 0.8f, h * 0.8f),
                cornerRadius = CornerRadius(w * 0.24f, w * 0.24f),
                style = stroke
            )
            drawCircle(
                color = Color.White,
                radius = w * 0.19f,
                center = Offset(w * 0.5f, h * 0.5f),
                style = stroke
            )
            drawCircle(
                color = Color.White,
                radius = w * 0.06f,
                center = Offset(w * 0.72f, h * 0.28f)
            )
        }
    }
}

@Composable
private fun GmailBadge(modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(0.8.dp, ChatPalette.SubtleBorder.copy(alpha = 0.7f)),
        modifier = modifier
    ) {
        Box(contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(30.dp)) {
            val w = size.width
            val h = size.height
            val sw = w * 0.16f
            // Left blue bar
            drawLine(
                color = Color(0xFF4285F4),
                start = Offset(w * 0.16f, h * 0.28f),
                end = Offset(w * 0.16f, h * 0.78f),
                strokeWidth = sw,
                cap = StrokeCap.Round
            )
            // Right green bar
            drawLine(
                color = Color(0xFF34A853),
                start = Offset(w * 0.84f, h * 0.28f),
                end = Offset(w * 0.84f, h * 0.78f),
                strokeWidth = sw,
                cap = StrokeCap.Round
            )
            // Center red V
            val vPath = Path().apply {
                moveTo(w * 0.16f, h * 0.28f)
                lineTo(w * 0.50f, h * 0.56f)
                lineTo(w * 0.84f, h * 0.28f)
            }
            drawPath(
                vPath,
                color = Color(0xFFEA4335),
                style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            // Small yellow accent tip
            drawLine(
                color = Color(0xFFFBBC05),
                start = Offset(w * 0.84f, h * 0.28f),
                end = Offset(w * 0.70f, h * 0.40f),
                strokeWidth = sw,
                cap = StrokeCap.Round
            )
        }
        }
    }
}

@Composable
private fun FacebookBadge(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF1877F2)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "f",
            color = Color.White,
            fontSize = 36.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

private fun shareToPackage(
    context: Context,
    packages: List<String>,
    text: String
) {
    for (pkg in packages) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            setPackage(pkg)
        }
        try {
            context.startActivity(intent)
            return
        } catch (_: ActivityNotFoundException) {
            // Try next package variant or fall back to system chooser
        }
    }
    openSystemShareChooser(context, text)
}

private fun shareViaSms(context: Context, text: String) {
    val smsIntent = Intent(Intent.ACTION_SENDTO).apply {
        data = Uri.parse("smsto:")
        putExtra("sms_body", text)
    }
    try {
        context.startActivity(smsIntent)
    } catch (_: ActivityNotFoundException) {
        openSystemShareChooser(context, text)
    }
}

private fun shareViaGmail(context: Context, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "Chat with me on Ticket Memories")
        putExtra(Intent.EXTRA_TEXT, text)
        setPackage("com.google.android.gm")
    }
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        openSystemShareChooser(context, text)
    }
}

private fun openSystemShareChooser(context: Context, text: String) {
    val share = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(share, "Invite friends"))
}
