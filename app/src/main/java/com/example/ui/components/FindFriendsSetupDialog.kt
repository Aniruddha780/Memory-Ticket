package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Shown once after Google Sign-In so users can optionally confirm their phone number
 * (Google Sign-In ID tokens don't share phone numbers) and allow contact search to find
 * friends already using Ticket Memories. Only a local SHA-256 hash is ever saved to Firestore.
 */
@Composable
fun FindFriendsSetupDialog(
    initialPhone: String = "",
    isSaving: Boolean = false,
    title: String = "Find Friends from Contacts",
    showSkipButton: Boolean = true,
    onConfirm: (phoneNumber: String, requestContactsPermission: Boolean) -> Unit,
    onSkip: () -> Unit
) {
    var phoneInput by remember(initialPhone) { mutableStateOf(initialPhone) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onSkip() },
        containerColor = ChatPalette.Background,
        icon = {
            Icon(
                imageVector = Icons.Outlined.Contacts,
                contentDescription = null,
                tint = ChatPalette.PrimaryBrown,
                modifier = Modifier.size(30.dp)
            )
        },
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = ChatPalette.PrimaryBrown,
                textAlign = TextAlign.Center
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Google Sign-In doesn't share your phone number automatically. Add your number so friends in your contacts can find and message you.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ChatPalette.SecondaryBrown,
                    textAlign = TextAlign.Center
                )

                OutlinedTextField(
                    value = phoneInput,
                    onValueChange = {
                        phoneInput = it.filter { ch -> ch.isDigit() || ch == '+' || ch == ' ' || ch == '-' }
                        errorText = null
                    },
                    label = { Text("Phone number (optional)", color = ChatPalette.SecondaryBrown) },
                    placeholder = { Text("+91 98765 43210", color = ChatPalette.MutedBrown) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    shape = RoundedCornerShape(14.dp),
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
                        .fillMaxWidth()
                        .testTag("find_friends_phone_input")
                )

                errorText?.let {
                    Text(
                        text = it,
                        color = ChatPalette.WarningTerracotta,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ChatPalette.CardCream,
                    border = BorderStroke(1.dp, ChatPalette.SoftDivider),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = ChatPalette.VerifiedSage,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Your phone number & contacts are matched using private SHA-256 hashes. Raw numbers are never saved on our servers.",
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            color = ChatPalette.SecondaryBrown
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isSaving,
                onClick = {
                    val trimmed = phoneInput.trim()
                    if (trimmed.isNotEmpty() && trimmed.count { it.isDigit() } < 7) {
                        errorText = "Enter at least 7 digits or leave blank to skip."
                        return@Button
                    }
                    onConfirm(trimmed, true)
                },
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ChatPalette.PrimaryBrown,
                    contentColor = ChatPalette.Background
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("find_friends_confirm_button")
            ) {
                Text(
                    text = if (isSaving) "Saving…" else "Allow & Find",
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        dismissButton = {
            if (showSkipButton) {
                TextButton(
                    enabled = !isSaving,
                    onClick = onSkip,
                    modifier = Modifier.testTag("find_friends_skip_button")
                ) {
                    Text("Not now", color = ChatPalette.SecondaryBrown)
                }
            }
        }
    )
}
