package com.example.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.chat.DirectoryUser
import com.example.data.remote.ChatRepository
import java.util.Locale

/**
 * Pinterest-style "Invite your friends" bottom sheet featuring:
 *  - Full-width brown dotted arched profile card with avatar on the left,
 *    display name, and email on the right
 *  - Quick "Share invite link" row with friend avatars and a Search button
 *  - Scrollable direct-share app buttons with 3D glossy latest app logos
 *    (Copy link, Telegram, WhatsApp, Messages, Messenger, Instagram, Gmail, Facebook, More...)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InviteFriendsBottomSheet(
    userName: String,
    userEmail: String,
    userPhotoUrl: String,
    inviteLink: String,
    quickSharePeople: List<DirectoryUser>,
    onCopyLink: (String) -> Unit,
    onQuickSharePerson: (DirectoryUser) -> Unit,
    onSearchFriends: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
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

            HorizontalDivider(
                color = ChatPalette.SoftDivider,
                modifier = Modifier.padding(top = 6.dp, bottom = 16.dp)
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

            // Direct-app share row with crisp 3D glossy logos (Copy link, Telegram, WhatsApp, Messages, Messenger, Instagram, Gmail, Facebook, More)
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "share_copy") {
                    DirectShareTile(
                        label = "Copy link",
                        testTag = "invite_share_copy_button",
                        onClick = { onCopyLink(inviteLink) },
                        icon = {
                            ShareAppIcon3D(
                                drawableRes = R.drawable.img_share_copy_link_3d,
                                contentDescription = "Copy link"
                            )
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
                        icon = {
                            ShareAppIcon3D(
                                drawableRes = R.drawable.img_share_telegram_3d,
                                contentDescription = "Share on Telegram",
                                imageScale = 1.10f
                            )
                        }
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
                        icon = {
                            ShareAppIcon3D(
                                drawableRes = R.drawable.img_share_whatsapp_3d,
                                contentDescription = "Share on WhatsApp",
                                imageScale = 1.24f
                            )
                        }
                    )
                }

                item(key = "share_messages") {
                    DirectShareTile(
                        label = "Messages",
                        testTag = "invite_share_messages_button",
                        onClick = { shareViaSms(context, shareText) },
                        icon = {
                            ShareAppIcon3D(
                                drawableRes = R.drawable.img_share_messages_3d,
                                contentDescription = "Share via Messages",
                                showLightBorder = true
                            )
                        }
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
                        icon = {
                            ShareAppIcon3D(
                                drawableRes = R.drawable.img_share_messenger_3d,
                                contentDescription = "Share on Messenger",
                                imageScale = 1.22f,
                                showLightBorder = true
                            )
                        }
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
                        icon = {
                            ShareAppIcon3D(
                                drawableRes = R.drawable.img_share_instagram_3d,
                                contentDescription = "Share on Instagram",
                                imageScale = 1.12f
                            )
                        }
                    )
                }

                item(key = "share_gmail") {
                    DirectShareTile(
                        label = "Gmail",
                        testTag = "invite_share_gmail_button",
                        onClick = { shareViaGmail(context, shareText) },
                        icon = {
                            ShareAppIcon3D(
                                drawableRes = R.drawable.img_share_gmail_3d,
                                contentDescription = "Share via Gmail",
                                showLightBorder = true
                            )
                        }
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
                        icon = {
                            ShareAppIcon3D(
                                drawableRes = R.drawable.img_share_facebook_3d,
                                contentDescription = "Share on Facebook"
                            )
                        }
                    )
                }

                item(key = "share_more") {
                    DirectShareTile(
                        label = "More",
                        testTag = "invite_share_more_button",
                        onClick = { openSystemShareChooser(context, shareText) },
                        icon = {
                            ShareAppIcon3D(
                                drawableRes = R.drawable.img_share_more_3d,
                                contentDescription = "More share options",
                                showLightBorder = true
                            )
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
            .width(74.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 2.dp)
            .testTag(testTag)
    ) {
        icon()
        Spacer(Modifier.height(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium
            ),
            color = ChatPalette.PrimaryBrown,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ShareAppIcon3D(
    drawableRes: Int,
    contentDescription: String,
    modifier: Modifier = Modifier,
    imageScale: Float = 1f,
    showLightBorder: Boolean = false
) {
    val iconShape = RoundedCornerShape(16.dp)
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(drawableRes)
    } else {
        null
    }

    Box(
        modifier = modifier
            .size(56.dp)
            .shadow(
                elevation = 5.dp,
                shape = iconShape,
                ambientColor = Color(0x332D211A),
                spotColor = Color(0x442D211A),
                clip = false
            )
            .clip(iconShape)
            .then(
                if (showLightBorder) {
                    Modifier.border(
                        border = BorderStroke(0.6.dp, ChatPalette.SubtleBorder.copy(alpha = 0.65f)),
                        shape = iconShape
                    )
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = drawableRes,
            contentDescription = contentDescription,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = imageScale
                    scaleY = imageScale
                }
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
