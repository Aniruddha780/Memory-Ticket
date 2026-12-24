package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.TicketMemoriesApp
import com.example.ui.ai.configureAppCheck
import com.example.ui.auth.attemptAutoSignIn
import com.example.ui.auth.authStateFlow
import com.example.ui.auth.onGoogleSignInClicked
import com.example.ui.auth.performSignOut
import com.example.ui.auth.showCompactGooglePopup
import com.example.widget.FavoriteTicketWidgetProvider
import com.example.widget.QuickActionsWidgetProvider
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

class MainActivity : FragmentActivity() {
    private val pendingOpenTicketId = mutableStateOf<Long?>(null)
    private val pendingPlayVoice = mutableStateOf(false)
    private val pendingWidgetAction = mutableStateOf<String?>(null)
    private val pendingGiftId = mutableStateOf<String?>(null)
    private val pendingChatInviteCode = mutableStateOf<String?>(null)
    private val pendingSharedText = mutableStateOf<String?>(null)
    private val pendingOpenConversationId = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        readWidgetExtras(intent)
        enableEdgeToEdge()
        setContent {
            val deepLinkTicketId by pendingOpenTicketId
            val shouldPlayVoice by pendingPlayVoice
            val widgetAction by pendingWidgetAction
            val giftId by pendingGiftId
            val chatInviteCode by pendingChatInviteCode
            val sharedText by pendingSharedText
            val openConversationId by pendingOpenConversationId
            AppRoot(
                pendingOpenTicketId = deepLinkTicketId,
                onClearPendingOpenTicketId = { pendingOpenTicketId.value = null },
                pendingPlayVoice = shouldPlayVoice,
                onClearPendingPlayVoice = { pendingPlayVoice.value = false },
                pendingWidgetAction = widgetAction,
                onClearPendingWidgetAction = { pendingWidgetAction.value = null },
                pendingGiftId = giftId,
                onClearPendingGiftId = { pendingGiftId.value = null },
                pendingChatInviteCode = chatInviteCode,
                onClearPendingChatInviteCode = { pendingChatInviteCode.value = null },
                pendingSharedText = sharedText,
                onClearPendingSharedText = { pendingSharedText.value = null },
                pendingOpenConversationId = openConversationId,
                onClearPendingOpenConversationId = { pendingOpenConversationId.value = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readWidgetExtras(intent)
    }

    private fun readWidgetExtras(intent: Intent?) {
        val convoId = intent?.getStringExtra(com.example.notifications.AnniversaryReminderManager.EXTRA_OPEN_CONVERSATION_ID)
        if (!convoId.isNullOrBlank()) {
            pendingOpenConversationId.value = convoId
            intent.removeExtra(com.example.notifications.AnniversaryReminderManager.EXTRA_OPEN_CONVERSATION_ID)
        }
        val ticketId = intent?.getLongExtra(FavoriteTicketWidgetProvider.EXTRA_OPEN_TICKET_ID, -1L) ?: -1L
        if (ticketId > 0L) {
            pendingOpenTicketId.value = ticketId
            intent?.removeExtra(FavoriteTicketWidgetProvider.EXTRA_OPEN_TICKET_ID)
        }
        if (intent?.getBooleanExtra(FavoriteTicketWidgetProvider.EXTRA_PLAY_VOICE, false) == true) {
            pendingPlayVoice.value = true
            intent.removeExtra(FavoriteTicketWidgetProvider.EXTRA_PLAY_VOICE)
        }
        val action = intent?.getStringExtra(QuickActionsWidgetProvider.EXTRA_WIDGET_ACTION)
        if (!action.isNullOrBlank()) {
            pendingWidgetAction.value = action
            intent.removeExtra(QuickActionsWidgetProvider.EXTRA_WIDGET_ACTION)
        }
        val uri = intent?.data
        if (uri != null && intent.action == Intent.ACTION_VIEW) {
            val scheme = uri.scheme?.lowercase().orEmpty()
            when {
                scheme == "ticketmemories" && uri.host.equals("gift", ignoreCase = true) -> {
                    val rawGiftId = uri.pathSegments.firstOrNull()?.trim()
                    if (!rawGiftId.isNullOrBlank()) {
                        pendingGiftId.value = rawGiftId
                        intent.data = null
                    }
                }
                scheme == "ticketmemories" && uri.host.equals("chat", ignoreCase = true) -> {
                    val rawInviteCode = uri.pathSegments.firstOrNull()?.trim()
                        ?: uri.getQueryParameter("code")?.trim()
                    if (!rawInviteCode.isNullOrBlank()) {
                        pendingChatInviteCode.value = rawInviteCode
                        intent.data = null
                    }
                }
                scheme == "https" || scheme == "http" -> {
                    val extractedInvite = com.example.data.remote.ChatRepository.extractInviteCodeFromText(uri.toString())
                    if (!extractedInvite.isNullOrBlank()) {
                        pendingChatInviteCode.value = extractedInvite
                        intent.data = null
                    }
                }
            }
        }
        if (intent?.action == Intent.ACTION_SEND && intent.type?.startsWith("text/") == true) {
            val extraText = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
            val extraSubject = intent.getStringExtra(Intent.EXTRA_SUBJECT)?.trim().orEmpty()
            val combined = when {
                extraText.isNotEmpty() && extraSubject.isNotEmpty() && !extraText.contains(extraSubject, ignoreCase = true) ->
                    "$extraSubject\n$extraText"
                extraText.isNotEmpty() -> extraText
                else -> extraSubject
            }
            intent.removeExtra(Intent.EXTRA_TEXT)
            intent.removeExtra(Intent.EXTRA_SUBJECT)
            intent.action = null
            if (combined.isNotBlank()) {
                val chatInviteMatch = com.example.data.remote.ChatRepository.extractInviteCodeFromText(combined)
                val giftMatch = Regex("""ticketmemories://gift/([A-Za-z0-9_\-]+)""", RegexOption.IGNORE_CASE)
                    .find(combined)
                    ?.groupValues
                    ?.getOrNull(1)
                when {
                    !chatInviteMatch.isNullOrBlank() -> pendingChatInviteCode.value = chatInviteMatch
                    !giftMatch.isNullOrBlank() -> pendingGiftId.value = giftMatch
                    else -> pendingSharedText.value = combined.take(2000)
                }
            }
        }
    }
}

@Composable
private fun AppRoot(
    pendingOpenTicketId: Long?,
    onClearPendingOpenTicketId: () -> Unit,
    pendingPlayVoice: Boolean,
    onClearPendingPlayVoice: () -> Unit,
    pendingWidgetAction: String?,
    onClearPendingWidgetAction: () -> Unit,
    pendingGiftId: String?,
    onClearPendingGiftId: () -> Unit,
    pendingChatInviteCode: String?,
    onClearPendingChatInviteCode: () -> Unit,
    pendingSharedText: String?,
    onClearPendingSharedText: () -> Unit,
    pendingOpenConversationId: String?,
    onClearPendingOpenConversationId: () -> Unit
) {
    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    var isAuthInProgress by remember { mutableStateOf(false) }
    var authErrorMessage by remember { mutableStateOf<String?>(null) }

    val launchInteractiveGooglePopup: (() -> Unit) -> Unit = { onAuthenticated ->
        if (!isAuthInProgress) {
            isAuthInProgress = true
            onGoogleSignInClicked(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    isAuthInProgress = false
                    authErrorMessage = null
                    onAuthenticated()
                },
                onAuthCancelled = {
                    isAuthInProgress = false
                },
                onAuthError = { message ->
                    isAuthInProgress = false
                    authErrorMessage = message
                },
                scope = scope
            )
        }
    }

    val launchGooglePopupForProfile: (() -> Unit) -> Unit = { onAuthenticated ->
        if (auth.currentUser != null) {
            onAuthenticated()
        } else if (!isAuthInProgress) {
            isAuthInProgress = true
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    isAuthInProgress = false
                    authErrorMessage = null
                    onAuthenticated()
                },
                onUnauthenticated = {
                    if (auth.currentUser != null) {
                        isAuthInProgress = false
                        onAuthenticated()
                    } else {
                        showCompactGooglePopup(
                            context = context,
                            credentialManager = credentialManager,
                            onAuthSuccess = {
                                isAuthInProgress = false
                                authErrorMessage = null
                                onAuthenticated()
                            },
                            onDismissed = {
                                isAuthInProgress = false
                            },
                            onUnavailable = {
                                isAuthInProgress = false
                                launchInteractiveGooglePopup(onAuthenticated)
                            },
                            scope = scope
                        )
                    }
                },
                scope = scope
            )
        }
    }

    val user = currentUser
    TicketMemoriesApp(
        currentUserId = user?.uid,
        userEmail = user?.email,
        userDisplayName = user?.displayName.orEmpty(),
        userPhotoUrl = user?.photoUrl?.toString(),
        isAuthInProgress = isAuthInProgress,
        authErrorMessage = authErrorMessage,
        pendingOpenTicketId = pendingOpenTicketId,
        onClearPendingOpenTicketId = onClearPendingOpenTicketId,
        pendingPlayVoice = pendingPlayVoice,
        onClearPendingPlayVoice = onClearPendingPlayVoice,
        pendingWidgetAction = pendingWidgetAction,
        onClearPendingWidgetAction = onClearPendingWidgetAction,
        pendingGiftId = pendingGiftId,
        onClearPendingGiftId = onClearPendingGiftId,
        pendingChatInviteCode = pendingChatInviteCode,
        onClearPendingChatInviteCode = onClearPendingChatInviteCode,
        pendingSharedText = pendingSharedText,
        onClearPendingSharedText = onClearPendingSharedText,
        pendingOpenConversationId = pendingOpenConversationId,
        onClearPendingOpenConversationId = onClearPendingOpenConversationId,
        onClearAuthError = { authErrorMessage = null },
        onProfileOpened = { onAuthenticated ->
            launchGooglePopupForProfile(onAuthenticated)
        },
        onSignInWithGoogle = {
            launchInteractiveGooglePopup {}
        },
        onSignOut = {
            isAuthInProgress = false
            performSignOut(
                credentialManager = credentialManager,
                scope = scope
            )
        }
    )
}

