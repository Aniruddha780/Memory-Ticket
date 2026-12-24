package com.example.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Share
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.compose.foundation.layout.navigationBarsPadding
import com.example.R
import com.example.ui.components.AssignAlbumDialog
import com.example.ui.components.GlassNavItem
import com.example.ui.components.GlassSelectionAction
import com.example.ui.components.GlassSelectionMenuItem
import com.example.ui.components.LiquidGlassBottomBar
import androidx.compose.ui.platform.LocalContext
import com.example.ui.screens.ChatInboxScreen
import com.example.ui.screens.ChatThreadScreen
import com.example.ui.screens.CreateHubScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MemoriesScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.TicketEditorScreen
import com.example.ui.screens.TicketPreviewScreen
import com.example.ui.screens.WelcomeTermsScreen
import java.io.File
import java.util.UUID
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AlbumRepository
import com.example.data.LocalTicketRepository
import com.example.data.PhotoMetadataExtractor
import com.example.data.chat.DeviceContactsHelper
import com.example.data.chat.E2eeChatEngine
import com.example.data.chat.IncomingChatBanner
import com.example.ui.components.FindFriendsSetupDialog
import com.example.data.local.LocalConversationEntity
import com.example.data.local.PreferencesRepository
import com.example.data.local.TicketDatabase
import com.example.data.export.TicketExporter
import com.example.data.remote.AppNotification
import com.example.data.remote.ChatInvitePreview
import com.example.data.remote.ChatRepository
import com.example.data.remote.GiftEnvelopeRepository
import com.example.data.remote.ScannedTicketRecord
import com.example.data.remote.SharedAlbumRepository
import com.example.data.remote.TicketCodeRegistryRepository
import com.example.data.remote.TicketSyncRepository
import com.example.data.remote.UserProfileRepository
import com.example.notifications.AnniversaryReminderManager
import com.example.notifications.TicketCodeUnlockManager
import com.example.model.AppThemeMode
import com.example.model.TicketDraft
import com.example.ui.audio.TactileSoundEngine
import com.example.ui.components.AlbumEditorDialog
import com.example.ui.components.GiftEnvelopeRevealDialog
import com.example.ui.components.InAppChatBannerOverlay
import com.example.ui.components.LocalLockTicketCodes
import com.example.ui.components.LocalRequestUnlockTicketCodes
import com.example.ui.components.LocalTicketCodesUnlocked
import com.example.ui.components.MemoriesLockGate
import com.example.data.chat.SharedTicketSnapshot
import com.example.ui.components.ScannedTicketDetailsDialog
import com.example.ui.components.ShareDestinationChoiceDialog
import com.example.ui.components.ShareToChatDialog
import com.example.ui.components.TicketDeleteAnimationOverlay
import com.example.ui.screens.TicketWrappedDialog
import com.example.ui.security.MemoriesLockHelper
import com.example.ui.theme.TicketMemoriesTheme
import com.example.widget.CountdownWidgetUpdater
import com.example.widget.OnThisDayWidgetUpdater
import com.example.widget.QuickActionsWidgetProvider
import com.example.widget.QuickActionsWidgetUpdater
import com.example.widget.TicketWidgetUpdater
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.runtime.DisposableEffect
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

object TicketRoutes {
    const val HOME = "home"
    const val CREATE = "create"
    const val MEMORIES = "memories"
    const val EXPLORE = "explore"
    const val PROFILE = "profile"
    const val TEMPLATES = "templates"
    const val EDITOR = "editor"
    const val PREVIEW = "preview"
    const val INBOX = "inbox"
    const val CHAT = "chat"
    const val NOTIFICATIONS = "notifications"
}

private val PrimaryTabs = listOf(
    GlassNavItem(TicketRoutes.HOME, "Home", Icons.Outlined.Home, Icons.Filled.Home, "nav_home"),
    GlassNavItem(TicketRoutes.MEMORIES, "Memories", Icons.Outlined.CollectionsBookmark, Icons.Filled.CollectionsBookmark, "nav_memories"),
    GlassNavItem(TicketRoutes.CREATE, "Create", Icons.Filled.Add, Icons.Filled.Add, "nav_create", isCenterAction = true),
    GlassNavItem(TicketRoutes.INBOX, "Chat", Icons.Outlined.ChatBubbleOutline, Icons.Filled.ChatBubble, "nav_chat"),
    GlassNavItem(TicketRoutes.PROFILE, "Profile", Icons.Outlined.PersonOutline, Icons.Filled.Person, "nav_profile")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TicketMemoriesApp(
    currentUserId: String?,
    userEmail: String?,
    userDisplayName: String,
    userPhotoUrl: String?,
    isAuthInProgress: Boolean,
    authErrorMessage: String?,
    pendingOpenTicketId: Long? = null,
    onClearPendingOpenTicketId: () -> Unit = {},
    pendingPlayVoice: Boolean = false,
    onClearPendingPlayVoice: () -> Unit = {},
    pendingWidgetAction: String? = null,
    onClearPendingWidgetAction: () -> Unit = {},
    pendingGiftId: String? = null,
    onClearPendingGiftId: () -> Unit = {},
    pendingChatInviteCode: String? = null,
    onClearPendingChatInviteCode: () -> Unit = {},
    pendingSharedText: String? = null,
    onClearPendingSharedText: () -> Unit = {},
    pendingOpenConversationId: String? = null,
    onClearPendingOpenConversationId: () -> Unit = {},
    onClearAuthError: () -> Unit,
    onProfileOpened: (onAuthenticated: () -> Unit) -> Unit,
    onSignInWithGoogle: () -> Unit,
    onSignOut: () -> Unit
) {
    val viewModel: TicketMemoriesViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val ticketDb = TicketDatabase.getInstance(app)
                TicketMemoriesViewModel(
                    repository = LocalTicketRepository(
                        context = app,
                        dao = ticketDb.ticketDao()
                    ),
                    preferencesRepository = PreferencesRepository(app),
                    userProfileRepository = UserProfileRepository(db),
                    albumRepository = AlbumRepository(ticketDb.albumDao()),
                    ticketSyncRepository = TicketSyncRepository(db),
                    sharedAlbumRepository = SharedAlbumRepository(db),
                    giftEnvelopeRepository = GiftEnvelopeRepository(db),
                    ticketCodeRegistryRepository = TicketCodeRegistryRepository(db),
                    metadataExtractor = PhotoMetadataExtractor(app),
                    onWidgetRefresh = {
                        TicketWidgetUpdater.refreshAll(app)
                        QuickActionsWidgetUpdater.refreshAll(app)
                        OnThisDayWidgetUpdater.refreshAll(app)
                        CountdownWidgetUpdater.refreshAll(app)
                    }
                )
            }
        }
    )

    LaunchedEffect(currentUserId, userDisplayName) {
        viewModel.onAuthUserChanged(currentUserId, userDisplayName)
    }

    LaunchedEffect(authErrorMessage) {
        if (authErrorMessage != null) {
            viewModel.showToast(authErrorMessage)
            onClearAuthError()
        }
    }
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: TicketRoutes.HOME

    val savedTickets by viewModel.savedTickets.collectAsStateWithLifecycle()
    val archivedTickets by viewModel.archivedTickets.collectAsStateWithLifecycle()
    val albums by viewModel.albums.collectAsStateWithLifecycle()
    val recycledTickets by viewModel.recycledTickets.collectAsStateWithLifecycle()
    val hasAcceptedTerms by viewModel.hasAcceptedTerms.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val currentDraft by viewModel.currentDraft.collectAsStateWithLifecycle()
    val pendingPhotoPath by viewModel.pendingPhotoPath.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val photoAiState by viewModel.photoAiState.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val chatRepository = remember(context) {
        val databaseId = context.applicationContext.getString(R.string.firestore_database_id)
        ChatRepository(FirebaseFirestore.getInstance(databaseId))
    }
    val effectiveUserName = userDisplayName.ifBlank { preferences.displayName.ifBlank { "Memory Keeper" } }
    val e2eeEngine = remember(currentUserId, context) {
        if (currentUserId != null) {
            E2eeChatEngine(
                context = context,
                ownerUid = currentUserId,
                ownerName = effectiveUserName,
                ownerPhotoUrl = userPhotoUrl.orEmpty()
            )
        } else {
            null
        }
    }
    DisposableEffect(e2eeEngine) {
        e2eeEngine?.start()
        onDispose { e2eeEngine?.stop() }
    }
    var activeConversation by remember { mutableStateOf<LocalConversationEntity?>(null) }
    var activeChatBanner by remember { mutableStateOf<IncomingChatBanner?>(null) }
    var shareToChatText by remember { mutableStateOf<String?>(null) }
    var pendingShareTickets by remember { mutableStateOf<List<TicketDraft>?>(null) }
    var pendingChatInviteDialog by remember { mutableStateOf<ChatInvitePreview?>(null) }
    var isJoiningInviteDialog by remember { mutableStateOf(false) }
    var showWrappedDialog by remember { mutableStateOf(false) }
    var showGlobalNewAlbumDialog by remember { mutableStateOf(false) }
    var receivedGiftState by remember { mutableStateOf<Pair<String, TicketDraft>?>(null) }
    var scannedTicketState by remember { mutableStateOf<ScannedTicketRecord?>(null) }
    var selectedMemoryIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var pendingBatchDeleteIds by remember { mutableStateOf<Set<Long>?>(null) }
    var animatingBatchDeleteState by remember { mutableStateOf<Pair<Set<Long>, List<TicketDraft>>?>(null) }
    var pendingMoveToAlbumIds by remember { mutableStateOf<Set<Long>?>(null) }
    var pendingCreateAlbumAssignIds by remember { mutableStateOf<Set<Long>?>(null) }
    var isBatchActionBusy by remember { mutableStateOf(false) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()

    val contactDiscoveryPrefs = remember(context) {
        context.getSharedPreferences("tm_contact_discovery", Context.MODE_PRIVATE)
    }
    var showFindFriendsPrompt by remember { mutableStateOf(false) }
    var isSavingFindFriendsPhone by remember { mutableStateOf(false) }
    val postLoginContactsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            coroutineScope.launch {
                val engine = e2eeEngine
                val contacts = DeviceContactsHelper.loadSuggestedContacts(context, limit = 120)
                val hashes = contacts.mapNotNull { it.phoneHash.takeIf(String::isNotBlank) }.toSet()
                val matches = if (engine != null && hashes.isNotEmpty()) {
                    engine.findContactsOnApp(hashes).getOrDefault(emptyList())
                } else emptyList()
                if (matches.isNotEmpty()) {
                    viewModel.showToast("Found ${matches.size} ${if (matches.size == 1) "friend" else "friends"} from your contacts! Open Messages to chat.")
                } else {
                    viewModel.showToast("Contacts connected | Open Messages to invite or message friends.")
                }
            }
        }
    }

    // Keep signed-in user searchable in Inbox directory
    LaunchedEffect(currentUserId, userDisplayName, userPhotoUrl) {
        if (currentUserId != null) {
            chatRepository.upsertOwnProfile(
                displayName = userDisplayName.ifBlank { "Memory Keeper" },
                photoUrl = userPhotoUrl
            )
        }
    }

    // Show post-login phone number & contact permission prompt once per Google account
    LaunchedEffect(currentUserId, hasAcceptedTerms) {
        val uid = currentUserId ?: return@LaunchedEffect
        if (!hasAcceptedTerms) return@LaunchedEffect
        val done = contactDiscoveryPrefs.getBoolean("contact_setup_done_$uid", false)
        if (!done) {
            delay(500)
            showFindFriendsPrompt = true
        }
    }

    // Observe real-time notifications for the signed-in user
    val notificationsFlow = remember(currentUserId, chatRepository) {
        if (currentUserId != null) chatRepository.observeNotifications() else null
    }
    val notifications by (notificationsFlow?.collectAsStateWithLifecycle(initialValue = emptyList())
        ?: remember { mutableStateOf(emptyList<AppNotification>()) })
    val unreadNotificationCount = notifications.count { !it.read }

    // Post real Android OS notification for newly arriving unread items (skip initial backlog)
    var seenNotificationIds by remember(currentUserId) { mutableStateOf<Set<String>?>(null) }
    LaunchedEffect(notifications, currentUserId) {
        if (currentUserId == null) return@LaunchedEffect
        val currentIds = notifications.map { it.id }.toSet()
        val previous = seenNotificationIds
        if (previous == null) {
            seenNotificationIds = currentIds
        } else {
            val fresh = notifications.filter { it.id !in previous && !it.read }
            fresh.take(3).forEach { item ->
                val isChatMsg = item.type == "CHAT_MESSAGE" || item.type == "GROUP_MESSAGE" || item.type == "REPLY"
                // Avoid duplicate generic notification while E2eeChatEngine posts the rich avatar + inline-reply alert
                if (isChatMsg && e2eeEngine != null) return@forEach
                AnniversaryReminderManager.postChatNotification(
                    context = context,
                    notificationId = (item.id.hashCode() and 0x7FFFFFFF) % 50_000 + 9_000,
                    title = if (isChatMsg) "New message" else item.title.ifBlank { "${item.senderName} joined your chat" },
                    body = if (isChatMsg) "You received a new message." else item.body.ifBlank { "Open Ticket Memories to view." }
                )
            }
            seenNotificationIds = previous + currentIds
        }
    }

    LaunchedEffect(currentRoute) {
        if (currentRoute != TicketRoutes.MEMORIES && selectedMemoryIds.isNotEmpty()) {
            selectedMemoryIds = emptySet()
        }
    }
    val isMemoriesLockActive = preferences.memoriesLockEnabled && preferences.hasMemoriesPin
    var isMemoriesUnlocked by rememberSaveable { mutableStateOf(false) }
    val unlockExpiresAtMs by TicketCodeUnlockManager.unlockExpiresAtMs.collectAsStateWithLifecycle()
    var areTicketCodesUnlocked by remember { mutableStateOf(false) }
    var deferredDeepLinkTicketId by rememberSaveable { mutableStateOf<Long?>(null) }
    var autoStartScanner by rememberSaveable { mutableStateOf(false) }
    var autoTearVoiceForPreview by rememberSaveable { mutableStateOf(false) }

    // Silently restore and enforce the active unlock window with zero in-app timer UI
    LaunchedEffect(Unit) {
        val activeExpiry = TicketCodeUnlockManager.refreshState(context)
        areTicketCodesUnlocked = activeExpiry > System.currentTimeMillis()
    }
    LaunchedEffect(unlockExpiresAtMs) {
        val remaining = unlockExpiresAtMs - System.currentTimeMillis()
        if (remaining > 0L) {
            areTicketCodesUnlocked = true
            delay(remaining)
            TicketCodeUnlockManager.lockNow(context)
            areTicketCodesUnlocked = false
        } else {
            areTicketCodesUnlocked = false
        }
    }

    val requestUnlockTicketCodes: () -> Unit = remember(context) {
        {
            val activity = MemoriesLockHelper.findFragmentActivity(context)
            if (activity == null) {
                viewModel.showToast("Unlock Unavailable | Please try again from the app window.")
            } else {
                MemoriesLockHelper.launchDeviceUnlockPrompt(
                    activity = activity,
                    onSuccess = {
                        TicketCodeUnlockManager.unlock(context)
                        areTicketCodesUnlocked = true
                    },
                    onError = viewModel::showToast
                )
            }
        }
    }

    // Re-lock Memories on background (if enabled), and sync ticket-code unlock window on resume
    DisposableEffect(lifecycleOwner, isMemoriesLockActive) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    if (isMemoriesLockActive) {
                        isMemoriesUnlocked = false
                    }
                }
                Lifecycle.Event.ON_RESUME -> {
                    val activeExpiry = TicketCodeUnlockManager.refreshState(context)
                    areTicketCodesUnlocked = activeExpiry > System.currentTimeMillis()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Handle Home Screen widget deep-link taps
    LaunchedEffect(pendingOpenTicketId, pendingPlayVoice, savedTickets, isMemoriesLockActive, isMemoriesUnlocked) {
        val targetId = pendingOpenTicketId ?: return@LaunchedEffect
        val ticket = savedTickets.firstOrNull { it.id == targetId } ?: return@LaunchedEffect
        onClearPendingOpenTicketId()
        if (pendingPlayVoice) {
            autoTearVoiceForPreview = true
            onClearPendingPlayVoice()
        }
        if (isMemoriesLockActive && !isMemoriesUnlocked) {
            deferredDeepLinkTicketId = targetId
            navController.navigate(TicketRoutes.MEMORIES) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
            }
        } else {
            viewModel.editExistingTicket(ticket)
            navController.navigate(TicketRoutes.PREVIEW) {
                launchSingleTop = true
            }
        }
    }

    // Handle incoming shareable gift envelope deep links (ticketmemories://gift/{giftId})
    LaunchedEffect(pendingGiftId, hasAcceptedTerms) {
        val giftId = pendingGiftId ?: return@LaunchedEffect
        if (!hasAcceptedTerms) return@LaunchedEffect
        onClearPendingGiftId()
        viewModel.fetchGiftEnvelope(giftId) { result ->
            if (result != null) {
                receivedGiftState = result
            }
        }
    }

    // Handle incoming text, Reels links, or URLs shared from other phone apps (ACTION_SEND)
    LaunchedEffect(pendingSharedText, hasAcceptedTerms) {
        val incoming = pendingSharedText ?: return@LaunchedEffect
        if (!hasAcceptedTerms) return@LaunchedEffect
        onClearPendingSharedText()
        shareToChatText = incoming
    }

    // Handle tapping an OS chat notification (opens the exact E2EE conversation thread)
    LaunchedEffect(pendingOpenConversationId, e2eeEngine, hasAcceptedTerms) {
        val convId = pendingOpenConversationId ?: return@LaunchedEffect
        val engine = e2eeEngine ?: return@LaunchedEffect
        if (!hasAcceptedTerms) return@LaunchedEffect
        onClearPendingOpenConversationId()
        val convo = engine.getConversationById(convId) ?: return@LaunchedEffect
        engine.markConversationRead(convId)
        activeConversation = convo
        navController.navigate(TicketRoutes.INBOX) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
        }
        navController.navigate(TicketRoutes.CHAT) {
            launchSingleTop = true
        }
    }

    // Collect incoming decrypted messages to show the Instagram/WhatsApp-style floating banner
    LaunchedEffect(e2eeEngine) {
        val engine = e2eeEngine ?: run {
            activeChatBanner = null
            return@LaunchedEffect
        }
        engine.incomingBanner.collect { banner ->
            activeChatBanner = banner
        }
    }

    // Handle incoming shareable chat invite links (HTTPS or ticketmemories://chat/{inviteCode})
    // Opens Messages and shows a Join confirmation dialog instead of auto-joining silently.
    LaunchedEffect(pendingChatInviteCode, hasAcceptedTerms, currentUserId) {
        val inviteCode = pendingChatInviteCode ?: return@LaunchedEffect
        if (!hasAcceptedTerms) return@LaunchedEffect
        navController.navigate(TicketRoutes.INBOX) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
        if (currentUserId == null) {
            viewModel.showToast("Sign in to accept this chat invite link.")
            return@LaunchedEffect
        }
        onClearPendingChatInviteCode()
        chatRepository.previewInvite(inviteCode)
            .onSuccess { preview ->
                pendingChatInviteDialog = preview
            }
            .onFailure { err ->
                viewModel.showToast(err.message ?: "That chat invite link is invalid or expired.")
            }
    }

    // Zero-permission native Android Photo Picker (JPG, PNG, WEBP)
    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.setPendingPhotoFromUri(uri) { savedPath ->
                if (savedPath != null) {
                    navController.navigate(TicketRoutes.TEMPLATES) {
                        launchSingleTop = true
                    }
                }
            }
        }
    }

    // Native device Camera capture via FileProvider URI (no in-app camera or CAMERA permission needed)
    var pendingCaptureUriString by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingCapturePath by rememberSaveable { mutableStateOf<String?>(null) }
    var captureForEditorSlot by rememberSaveable { mutableStateOf<Int?>(null) }
    var captureSequenceMax by rememberSaveable { mutableStateOf(1) }
    var captureSequenceTaken by rememberSaveable { mutableStateOf(0) }

    var launchCameraCallback: ((Int?, Int, Boolean) -> Unit)? = null

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val capturedUri = pendingCaptureUriString?.let(Uri::parse)
        val tempFilePath = pendingCapturePath
        val editorSlot = captureForEditorSlot
        val maxPhotos = captureSequenceMax
        val takenBefore = captureSequenceTaken
        pendingCaptureUriString = null
        pendingCapturePath = null
        captureForEditorSlot = null

        if (success && capturedUri != null) {
            TactileSoundEngine.play(context, TactileSoundEngine.Cue.CAMERA_SHUTTER)
            if (editorSlot != null) {
                val isMultiSequence = maxPhotos > 1
                val nextSlot = editorSlot + 1
                val hasMoreShots = isMultiSequence && nextSlot < maxPhotos
                val takenNow = takenBefore + 1
                val shouldRunAi = !isMultiSequence || editorSlot == 0

                if (hasMoreShots) {
                    captureSequenceTaken = takenNow
                } else {
                    captureSequenceTaken = 0
                    captureSequenceMax = 1
                }

                viewModel.setDraftPhotoFromUri(
                    uri = capturedUri,
                    slotIndex = editorSlot,
                    runAiVerification = shouldRunAi,
                    onLoaded = { savedPath ->
                        if (savedPath == null) {
                            captureSequenceTaken = 0
                            captureSequenceMax = 1
                        } else if (hasMoreShots) {
                            viewModel.showToast(
                                "Photo Booth (${editorSlot + 1}/$maxPhotos) | Photo loaded. Opening camera for shot ${nextSlot + 1}."
                            )
                            coroutineScope.launch {
                                delay(450L)
                                launchCameraCallback?.invoke(nextSlot, maxPhotos, false)
                            }
                        } else if (isMultiSequence) {
                            viewModel.showToast(
                                "Photo Booth Ready | All $maxPhotos photos captured and loaded into your strip."
                            )
                        }
                    }
                )
            } else {
                captureSequenceTaken = 0
                captureSequenceMax = 1
                viewModel.setPendingPhotoFromUri(capturedUri) { savedPath ->
                    if (savedPath != null) {
                        navController.navigate(TicketRoutes.TEMPLATES) {
                            launchSingleTop = true
                        }
                    }
                }
            }
        } else {
            if (tempFilePath != null) {
                runCatching { File(tempFilePath).delete() }
            }
            if (editorSlot != null && maxPhotos > 1 && takenBefore > 0) {
                viewModel.showToast(
                    "Capture Paused | Kept your $takenBefore captured photo${if (takenBefore == 1) "" else "s"} in the strip."
                )
            }
            captureSequenceTaken = 0
            captureSequenceMax = 1
        }
    }

    fun launchDeviceCamera(
        editorSlot: Int? = null,
        maxSequencePhotos: Int = 1,
        resetSequenceCount: Boolean = true
    ) {
        val (uri, filePath) = createTempCameraUri(context)
        if (uri == null || filePath == null) {
            captureSequenceTaken = 0
            captureSequenceMax = 1
            viewModel.showToast("Storage Error | Could not prepare temporary storage for the camera photo.")
            return
        }
        if (resetSequenceCount) {
            captureSequenceTaken = 0
        }
        captureSequenceMax = maxSequencePhotos
        pendingCaptureUriString = uri.toString()
        pendingCapturePath = filePath
        captureForEditorSlot = editorSlot
        try {
            takePictureLauncher.launch(uri)
        } catch (_: ActivityNotFoundException) {
            pendingCaptureUriString = null
            pendingCapturePath = null
            captureForEditorSlot = null
            captureSequenceTaken = 0
            captureSequenceMax = 1
            runCatching { File(filePath).delete() }
            viewModel.showToast("Camera Unavailable | No camera app was found, so the photo picker is opening instead.")
            galleryPicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        } catch (_: Exception) {
            pendingCaptureUriString = null
            pendingCapturePath = null
            captureForEditorSlot = null
            captureSequenceTaken = 0
            captureSequenceMax = 1
            runCatching { File(filePath).delete() }
            viewModel.showToast("Camera Error | Unable to open your device camera right now. Please try again.")
        }
    }
    launchCameraCallback = { slot, maxPhotos, resetCount ->
        launchDeviceCamera(
            editorSlot = slot,
            maxSequencePhotos = maxPhotos,
            resetSequenceCount = resetCount
        )
    }

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(3400)
            viewModel.clearToast()
        }
    }

    // Handle Quick Actions Home Screen widget taps
    LaunchedEffect(pendingWidgetAction, hasAcceptedTerms) {
        val action = pendingWidgetAction ?: return@LaunchedEffect
        if (!hasAcceptedTerms) return@LaunchedEffect
        onClearPendingWidgetAction()
        when (action) {
            QuickActionsWidgetProvider.ACTION_CAMERA -> {
                delay(180L)
                launchDeviceCamera(editorSlot = null)
            }
            QuickActionsWidgetProvider.ACTION_UPLOAD -> {
                delay(180L)
                galleryPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            }
            QuickActionsWidgetProvider.ACTION_MEMORIES -> {
                navController.navigate(TicketRoutes.MEMORIES) {
                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                }
            }
            QuickActionsWidgetProvider.ACTION_SCAN -> {
                autoStartScanner = true
                navController.navigate(TicketRoutes.MEMORIES) {
                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                }
            }
        }
    }

    var hasDismissedFirstSaveWarning by rememberSaveable { mutableStateOf(false) }
    var showLocalStorageWarning by remember { mutableStateOf(false) }
    var pendingSaveOnSuccess by remember { mutableStateOf<(() -> Unit)?>(null) }
    var showCreateChoiceSheet by remember { mutableStateOf(false) }

    fun requestSaveDraft(onSaved: () -> Unit = {}) {
        val shouldWarn = currentUserId == null &&
            savedTickets.isEmpty() &&
            !hasDismissedFirstSaveWarning
        if (shouldWarn) {
            pendingSaveOnSuccess = onSaved
            showLocalStorageWarning = true
        } else {
            viewModel.saveCurrentDraft { onSaved() }
        }
    }

    val showBottomBar = currentRoute in PrimaryTabs.map { it.route }

    fun switchTab(route: String) {
        if (route == TicketRoutes.CREATE) {
            showCreateChoiceSheet = true
            return
        }
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    TicketMemoriesTheme(themeMode = AppThemeMode.PAPER_WARM) {
        CompositionLocalProvider(
            LocalTicketCodesUnlocked provides areTicketCodesUnlocked,
            LocalRequestUnlockTicketCodes provides requestUnlockTicketCodes,
            LocalLockTicketCodes provides {
                TicketCodeUnlockManager.lockNow(context)
                areTicketCodesUnlocked = false
            }
        ) {
        if (!hasAcceptedTerms) {
            WelcomeTermsScreen(onAccepted = viewModel::acceptTerms)
            return@CompositionLocalProvider
        }

        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing.only(
                    androidx.compose.foundation.layout.WindowInsetsSides.Top +
                        androidx.compose.foundation.layout.WindowInsetsSides.Horizontal
                )
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = TicketRoutes.HOME,
                    enterTransition = {
                        fadeIn(tween(240, easing = FastOutSlowInEasing)) +
                            scaleIn(
                                initialScale = 0.985f,
                                animationSpec = tween(240, easing = FastOutSlowInEasing)
                            )
                    },
                    exitTransition = {
                        fadeOut(tween(180, easing = FastOutSlowInEasing))
                    },
                    popEnterTransition = {
                        fadeIn(tween(240, easing = FastOutSlowInEasing)) +
                            scaleIn(
                                initialScale = 0.985f,
                                animationSpec = tween(240, easing = FastOutSlowInEasing)
                            )
                    },
                    popExitTransition = {
                        fadeOut(tween(180, easing = FastOutSlowInEasing))
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .then(if (!showBottomBar) Modifier.navigationBarsPadding() else Modifier)
                ) {
                    composable(TicketRoutes.HOME) {
                        HomeScreen(
                            savedTickets = savedTickets,
                            onTakePhoto = { launchDeviceCamera(editorSlot = null) },
                            onUploadPhoto = {
                                galleryPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onExploreTemplates = {
                                navController.navigate(TicketRoutes.TEMPLATES) { launchSingleTop = true }
                            },
                            onSelectTemplate = { tpl ->
                                viewModel.startNewFromTemplate(tpl, usePendingPhoto = false)
                                navController.navigate(TicketRoutes.EDITOR)
                            },
                            onOpenTicket = { ticket ->
                                viewModel.editExistingTicket(ticket)
                                navController.navigate(TicketRoutes.PREVIEW)
                            },
                            onToggleFavorite = viewModel::toggleFavorite,
                            onOpenProfile = { switchTab(TicketRoutes.PROFILE) },
                            onOpenMemories = { switchTab(TicketRoutes.MEMORIES) },
                            onOpenNotifications = {
                                navController.navigate(TicketRoutes.NOTIFICATIONS) { launchSingleTop = true }
                            },
                            unreadNotificationCount = unreadNotificationCount
                        )
                    }

                    composable(TicketRoutes.NOTIFICATIONS) {
                        NotificationsScreen(
                            notifications = notifications,
                            currentUserId = currentUserId,
                            onSignInWithGoogle = onSignInWithGoogle,
                            onNotificationClick = { notif ->
                                coroutineScope.launch {
                                    if (!notif.read) {
                                        chatRepository.markNotificationRead(notif.id)
                                    }
                                    if (notif.senderUid.isNotBlank() && e2eeEngine != null) {
                                        e2eeEngine.startDirectConversation(notif.senderUid, notif.senderName)
                                            .onSuccess { convo ->
                                                activeConversation = convo
                                                navController.navigate(TicketRoutes.CHAT) { launchSingleTop = true }
                                            }
                                    }
                                }
                            },
                            onMarkAllRead = {
                                val unreadIds = notifications.filter { !it.read }.map { it.id }
                                if (unreadIds.isNotEmpty()) {
                                    coroutineScope.launch {
                                        chatRepository.markAllNotificationsRead(unreadIds)
                                    }
                                }
                            },
                            onDeleteNotification = { notif ->
                                coroutineScope.launch {
                                    chatRepository.deleteNotification(notif.id)
                                }
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(TicketRoutes.INBOX) {
                        ChatInboxScreen(
                            e2eeEngine = e2eeEngine,
                            chatRepository = chatRepository,
                            currentUserId = currentUserId,
                            currentUserName = effectiveUserName,
                            currentUserPhotoUrl = userPhotoUrl.orEmpty(),
                            onSignInWithGoogle = onSignInWithGoogle,
                            onOpenConversation = { convo ->
                                activeConversation = convo
                                navController.navigate(TicketRoutes.CHAT) { launchSingleTop = true }
                            },
                            onShowMessage = viewModel::showToast,
                            onBack = { navController.popBackStack() },
                            showBackButton = false,
                            notifications = notifications
                        )
                    }

                    composable(TicketRoutes.CHAT) {
                        val convo = activeConversation
                        val engine = e2eeEngine
                        if (convo == null || currentUserId == null || engine == null) {
                            LaunchedEffect(Unit) {
                                navController.popBackStack(TicketRoutes.INBOX, false)
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.background)
                            )
                        } else {
                            ChatThreadScreen(
                                e2eeEngine = engine,
                                conversation = convo,
                                currentUserId = currentUserId,
                                availableTickets = savedTickets,
                                onShowMessage = viewModel::showToast,
                                onOpenDeepLink = { rawUrl ->
                                    val cleanUrl = rawUrl.trimEnd('.', ',', ';', ')', ']')
                                    val uri = runCatching { Uri.parse(cleanUrl) }.getOrNull()
                                    val host = uri?.host?.lowercase().orEmpty()
                                    val segment = uri?.pathSegments?.firstOrNull()?.trim().orEmpty()
                                    val inviteCode = com.example.data.remote.ChatRepository.extractInviteCodeFromText(cleanUrl)
                                    if (!inviteCode.isNullOrBlank()) {
                                        coroutineScope.launch {
                                            chatRepository.previewInvite(inviteCode)
                                                .onSuccess { preview ->
                                                    pendingChatInviteDialog = preview
                                                }
                                                .onFailure { err ->
                                                    viewModel.showToast(err.message ?: "That chat invite link is invalid or expired.")
                                                }
                                        }
                                    } else if (host == "gift" && segment.isNotBlank()) {
                                        viewModel.fetchGiftEnvelope(segment) { result ->
                                            if (result != null) receivedGiftState = result
                                        }
                                    } else if (uri != null && (uri.scheme == "https" || uri.scheme == "http")) {
                                        runCatching {
                                            context.startActivity(
                                                android.content.Intent(android.content.Intent.ACTION_VIEW, uri)
                                            )
                                        }.onFailure {
                                            viewModel.showToast("Could not open link.")
                                        }
                                    }
                                },
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }

                    composable(TicketRoutes.CREATE) {
                        CreateHubScreen(
                            onTakePhoto = { launchDeviceCamera(editorSlot = null) },
                            onUploadPhoto = {
                                galleryPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onPickTemplateDirect = { tpl ->
                                viewModel.startNewFromTemplate(tpl, usePendingPhoto = true)
                                navController.navigate(TicketRoutes.EDITOR)
                            },
                            onBrowseAllTemplates = { navController.navigate(TicketRoutes.TEMPLATES) }
                        )
                    }

                    composable(TicketRoutes.MEMORIES) {
                        if (isMemoriesLockActive && !isMemoriesUnlocked) {
                            MemoriesLockGate(
                                useBiometrics = preferences.memoriesUseBiometrics,
                                pinSalt = preferences.memoriesPinSalt,
                                pinHash = preferences.memoriesPinHash,
                                onUnlocked = {
                                    isMemoriesUnlocked = true
                                    val pendingId = deferredDeepLinkTicketId
                                    if (pendingId != null) {
                                        deferredDeepLinkTicketId = null
                                        savedTickets.firstOrNull { it.id == pendingId }?.let { ticket ->
                                            viewModel.editExistingTicket(ticket)
                                            navController.navigate(TicketRoutes.PREVIEW) {
                                                launchSingleTop = true
                                            }
                                        }
                                    }
                                }
                            )
                        } else {
                            MemoriesScreen(
                                tickets = savedTickets,
                                albums = albums,
                                autoStartScan = autoStartScanner,
                                onAutoStartScanConsumed = { autoStartScanner = false },
                                onCreateFirst = { launchDeviceCamera(editorSlot = null) },
                                onPreviewTicket = { ticket ->
                                    viewModel.editExistingTicket(ticket)
                                    navController.navigate(TicketRoutes.PREVIEW)
                                },
                                onEditTicket = { ticket ->
                                    viewModel.editExistingTicket(ticket)
                                    navController.navigate(TicketRoutes.EDITOR)
                                },
                                onToggleFavorite = viewModel::toggleFavorite,
                                onDeleteTicket = viewModel::deleteTicket,
                                onSaveAlbum = { name, subtitle, accent, iconKey, existingId, onSaved ->
                                    viewModel.saveAlbum(name, subtitle, accent, iconKey, existingId, onSaved)
                                },
                                onImportTicketsToAlbum = viewModel::importTicketsToAlbum,
                                onDeleteAlbum = viewModel::deleteAlbum,
                                onDuplicateAlbum = viewModel::duplicateAlbum,
                                onDownloadTickets = { chosen ->
                                    if (chosen.isNotEmpty()) {
                                        coroutineScope.launch {
                                            isBatchActionBusy = true
                                            val result = TicketExporter.saveTicketsAsPngBatch(context, chosen)
                                            isBatchActionBusy = false
                                            viewModel.showToast(result.displayMessage)
                                        }
                                    }
                                },
                                onArchiveTickets = viewModel::archiveTickets,
                                onShareTickets = { chosen ->
                                    if (chosen.isNotEmpty()) {
                                        pendingShareTickets = chosen
                                    }
                                },
                                onMoveTicketsToAlbum = { ids -> pendingMoveToAlbumIds = ids },
                                onDuplicateTickets = viewModel::duplicateTickets,
                                onMarkEventCompleted = viewModel::markEventCompleted,
                                onOpenWrapped = { showWrappedDialog = true },
                                onCacheCoordinates = viewModel::cacheTicketCoordinates,
                                selectedIds = selectedMemoryIds,
                                onSelectedIdsChange = { selectedMemoryIds = it },
                                isSignedIn = currentUserId != null,
                                onSignInWithGoogle = onSignInWithGoogle,
                                onPublishSharedAlbum = viewModel::publishSharedAlbum,
                                onJoinSharedAlbum = viewModel::joinSharedAlbumByCode,
                                onLookupScannedCode = { rawCode ->
                                    viewModel.lookupScannedTicket(rawCode) { record ->
                                        if (record != null) scannedTicketState = record
                                    }
                                },
                                onShowMessage = viewModel::showToast
                            )
                        }
                    }

                    composable(TicketRoutes.EXPLORE) {
                        ExploreScreen(
                            onSelectTemplate = { tpl ->
                                viewModel.startNewFromTemplate(tpl, usePendingPhoto = false)
                                navController.navigate(TicketRoutes.EDITOR)
                            }
                        )
                    }

                    composable(TicketRoutes.PROFILE) {
                        ProfileScreen(
                            preferences = preferences,
                            userEmail = userEmail,
                            userPhotoUrl = userPhotoUrl,
                            isSignedIn = currentUserId != null,
                            isAuthInProgress = isAuthInProgress,
                            savedCount = savedTickets.size,
                            favoriteCount = savedTickets.count { it.isFavorite },
                            syncState = syncState,
                            onSyncNow = viewModel::syncNow,
                            onUpdateDisplayName = viewModel::updateDisplayName,
                            onUpdateKeepLocalOnly = viewModel::updateKeepLocalOnly,
                            onUpdateStripMetadata = viewModel::updateStripMetadata,
                            onSetMemoriesPin = { pin ->
                                viewModel.setMemoriesPin(pin)
                                isMemoriesUnlocked = true
                            },
                            onUpdateMemoriesLockEnabled = viewModel::updateMemoriesLockEnabled,
                            onUpdateMemoriesUseBiometrics = viewModel::updateMemoriesUseBiometrics,
                            onClearMemoriesLock = viewModel::clearMemoriesLock,
                            onClearAllMemories = viewModel::clearAllTickets,
                            onSignInWithGoogle = onSignInWithGoogle,
                            archivedTickets = archivedTickets,
                            onUnarchiveTicket = viewModel::unarchiveTicket,
                            onDeleteArchivedTicket = viewModel::deleteTicket,
                            recycledTickets = recycledTickets,
                            onOpenRecycleBin = viewModel::purgeExpiredRecycleBin,
                            onRestoreTicket = viewModel::restoreFromRecycleBin,
                            onDeleteTicketForever = viewModel::permanentlyDeleteTicket,
                            onEmptyRecycleBin = viewModel::emptyRecycleBin,
                            onUpdateSoundEffects = viewModel::updateSoundEffectsEnabled,
                            onUpdateAnniversaryReminders = viewModel::updateAnniversaryReminders,
                            onOpenWrapped = { showWrappedDialog = true },
                            onShowMessage = viewModel::showToast,
                            onSignOut = {
                                onSignOut()
                                navController.navigate(TicketRoutes.HOME) {
                                    popUpTo(TicketRoutes.HOME) { inclusive = false }
                                    launchSingleTop = true
                                }
                            }
                        )
                    }

                    composable(TicketRoutes.TEMPLATES) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.background)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = { navController.popBackStack() }) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                        contentDescription = "Back",
                                        tint = MaterialTheme.colorScheme.onBackground
                                    )
                                }
                            }
                            ExploreScreen(
                                previewPhotoPath = pendingPhotoPath,
                                headerTitle = "Your Ticket Styles",
                                headerSubtitle = "Tap any design to continue with this photo.",
                                onSelectTemplate = { tpl ->
                                    viewModel.startNewFromTemplate(tpl, usePendingPhoto = true)
                                    navController.navigate(TicketRoutes.EDITOR)
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    composable(TicketRoutes.EDITOR) {
                        TicketEditorScreen(
                            draft = currentDraft,
                            albums = albums,
                            isSaving = isSaving,
                            photoAiState = photoAiState,
                            onRetryAiVerification = viewModel::retryPhotoVerification,
                            onUpdateDraft = viewModel::updateDraft,
                            onCreateAlbum = { showGlobalNewAlbumDialog = true },
                            onPickPhotoUri = { uri ->
                                viewModel.setDraftPhotoFromUri(uri, slotIndex = 0, runAiVerification = true)
                            },
                            onPickMultiplePhotos = viewModel::setDraftPhotosFromUris,
                            onOpenCamera = {
                                val maxPhotos = currentDraft.templateType.maxPhotos
                                if (maxPhotos > 1) {
                                    val startSlot = if (currentDraft.photoPaths.size < maxPhotos) {
                                        currentDraft.photoPaths.size
                                    } else {
                                        0
                                    }
                                    if (startSlot > 0) {
                                        viewModel.showToast(
                                            "Photo Booth | Starting camera from shot ${startSlot + 1} of $maxPhotos."
                                        )
                                    }
                                    launchDeviceCamera(
                                        editorSlot = startSlot,
                                        maxSequencePhotos = maxPhotos,
                                        resetSequenceCount = true
                                    )
                                } else {
                                    launchDeviceCamera(
                                        editorSlot = 0,
                                        maxSequencePhotos = 1,
                                        resetSequenceCount = true
                                    )
                                }
                            },
                            onVoiceNoteAttached = { path, durationMs ->
                                viewModel.attachVoiceNote(path, durationMs, persistImmediately = false)
                            },
                            onVoiceNoteRemoved = {
                                viewModel.removeVoiceNote(persistImmediately = false)
                            },
                            onShowMessage = viewModel::showToast,
                            onSaveTicket = {
                                requestSaveDraft {
                                    navController.navigate(TicketRoutes.PREVIEW)
                                }
                            },
                            onPreviewTicket = { navController.navigate(TicketRoutes.PREVIEW) },
                            onBackToTemplates = {
                                if (!navController.popBackStack(TicketRoutes.TEMPLATES, false)) {
                                    navController.popBackStack()
                                }
                            }
                        )
                    }

                    composable(TicketRoutes.PREVIEW) {
                        TicketPreviewScreen(
                            draft = currentDraft,
                            defaultExportFormat = preferences.defaultExportFormat,
                            onSave = { requestSaveDraft() },
                            onEdit = {
                                navController.navigate(TicketRoutes.EDITOR) {
                                    launchSingleTop = true
                                }
                            },
                            onToggleFavorite = { viewModel.toggleFavorite(currentDraft) },
                            onUpdateBackSideNote = { note ->
                                viewModel.updateBackSideNote(note, persistImmediately = currentDraft.id != 0L)
                            },
                            onUpdateDoodles = { serialized ->
                                viewModel.updateTicketDoodles(serialized, persistImmediately = currentDraft.id != 0L)
                            },
                            onVoiceNoteAttached = { path, durationMs ->
                                viewModel.attachVoiceNote(path, durationMs, persistImmediately = currentDraft.id != 0L)
                            },
                            onVoiceNoteRemoved = {
                                viewModel.removeVoiceNote(persistImmediately = currentDraft.id != 0L)
                            },
                            onShowMessage = viewModel::showToast,
                            onBack = { navController.popBackStack() },
                            autoTearVoice = autoTearVoiceForPreview,
                            onAutoTearVoiceConsumed = { autoTearVoiceForPreview = false },
                            isSignedIn = currentUserId != null,
                            onSignInWithGoogle = onSignInWithGoogle,
                            onShareGiftLink = viewModel::publishGiftLink,
                            onSendToChat = { text -> shareToChatText = text },
                            e2eeEngine = e2eeEngine,
                            currentUserId = currentUserId,
                            onSentToConversation = { convo ->
                                activeConversation = convo
                                navController.navigate(TicketRoutes.INBOX) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                }
                                navController.navigate(TicketRoutes.CHAT) {
                                    launchSingleTop = true
                                }
                            }
                        )
                    }
                }
            }

            // Floating notification popups removed per user request (alerts live in the Notifications page).
            // Floating iOS-style Liquid Glass dynamic bottom bar (swaps icons during Memories multi-select)
            val memorySelectionActions = if (currentRoute == TicketRoutes.MEMORIES && selectedMemoryIds.isNotEmpty()) {
                listOf(
                    GlassSelectionAction(
                        id = "share_selected",
                        label = "Share",
                        icon = Icons.Outlined.Share,
                        testTag = "selection_bar_share",
                        enabled = !isBatchActionBusy,
                        onClick = {
                            val chosen = savedTickets.filter { it.id in selectedMemoryIds }
                            if (chosen.isNotEmpty()) {
                                coroutineScope.launch {
                                    isBatchActionBusy = true
                                    val result = runCatching {
                                        val uris = TicketExporter.prepareShareUris(context, chosen)
                                        TicketExporter.launchMultiShareSheet(context, uris, chosen)
                                    }
                                    isBatchActionBusy = false
                                    result.onFailure {
                                        viewModel.showToast("Share Failed | Could not prepare selected tickets for sharing.")
                                    }.onSuccess {
                                        selectedMemoryIds = emptySet()
                                    }
                                }
                            }
                        }
                    ),
                    GlassSelectionAction(
                        id = "archive_selected",
                        label = "Archive",
                        icon = Icons.Outlined.Archive,
                        testTag = "selection_bar_archive",
                        enabled = !isBatchActionBusy,
                        onClick = {
                            val ids = selectedMemoryIds
                            selectedMemoryIds = emptySet()
                            viewModel.archiveTickets(ids)
                        }
                    ),
                    GlassSelectionAction(
                        id = "download_all",
                        label = "Download",
                        icon = Icons.Outlined.Download,
                        testTag = "selection_bar_download",
                        enabled = !isBatchActionBusy,
                        onClick = {
                            val chosen = savedTickets.filter { it.id in selectedMemoryIds }
                            if (chosen.isNotEmpty()) {
                                coroutineScope.launch {
                                    isBatchActionBusy = true
                                    val result = TicketExporter.saveTicketsAsPngBatch(context, chosen)
                                    isBatchActionBusy = false
                                    viewModel.showToast(result.displayMessage)
                                    if (result.success) selectedMemoryIds = emptySet()
                                }
                            }
                        }
                    ),
                    GlassSelectionAction(
                        id = "delete_selected",
                        label = "Delete",
                        icon = Icons.Outlined.DeleteOutline,
                        testTag = "selection_bar_delete",
                        isDestructive = true,
                        enabled = !isBatchActionBusy,
                        onClick = {
                            pendingBatchDeleteIds = selectedMemoryIds
                        }
                    ),
                    GlassSelectionAction(
                        id = "more_selected",
                        label = "More",
                        icon = Icons.Outlined.MoreVert,
                        testTag = "selection_bar_more",
                        enabled = !isBatchActionBusy,
                        menuItems = listOf(
                            GlassSelectionMenuItem(
                                id = "move_to_album",
                                label = "Move to album",
                                icon = Icons.AutoMirrored.Outlined.DriveFileMove,
                                testTag = "selection_bar_menu_move_album",
                                onClick = {
                                    pendingMoveToAlbumIds = selectedMemoryIds
                                }
                            ),
                            GlassSelectionMenuItem(
                                id = "duplicate_selected",
                                label = "Duplicate",
                                icon = Icons.Outlined.ContentCopy,
                                testTag = "selection_bar_menu_duplicate",
                                onClick = {
                                    val ids = selectedMemoryIds
                                    selectedMemoryIds = emptySet()
                                    viewModel.duplicateTickets(ids)
                                }
                            )
                        ),
                        onClick = {}
                    )
                )
            } else {
                null
            }

            AnimatedVisibility(
                visible = showBottomBar,
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                LiquidGlassBottomBar(
                    items = PrimaryTabs,
                    currentRoute = currentRoute,
                    onSelectRoute = ::switchTab,
                    selectionActions = memorySelectionActions
                )
            }

            // Bottom sheet with 2 options when tapping the center + icon
            if (showCreateChoiceSheet) {
                val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                ModalBottomSheet(
                    onDismissRequest = { showCreateChoiceSheet = false },
                    sheetState = sheetState,
                    containerColor = MaterialTheme.colorScheme.background,
                    contentColor = MaterialTheme.colorScheme.onBackground,
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp)
                            .padding(bottom = 32.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Add a Memory",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Choose how you would like to add your photo.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .testTag("create_sheet_upload_button")
                                .clickable {
                                    showCreateChoiceSheet = false
                                    galleryPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 18.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Outlined.PhotoLibrary,
                                            contentDescription = "Upload picture",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Upload Picture",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    Text(
                                        text = "Pick from your gallery",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .testTag("create_sheet_camera_button")
                                .clickable {
                                    showCreateChoiceSheet = false
                                    launchDeviceCamera(editorSlot = null)
                                },
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 18.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.18f),
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Outlined.CameraAlt,
                                            contentDescription = "Click picture",
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Click Picture",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Text(
                                        text = "Capture a new photo with your camera",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Small centered popup before saving the 1st ticket while not logged in
            if (showLocalStorageWarning) {
                AlertDialog(
                    onDismissRequest = {
                        hasDismissedFirstSaveWarning = true
                        val callback = pendingSaveOnSuccess
                        pendingSaveOnSuccess = null
                        showLocalStorageWarning = false
                        viewModel.saveCurrentDraft { callback?.invoke() }
                    },
                    shape = RoundedCornerShape(24.dp),
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    title = {
                        Text(
                            text = "Saved Locally",
                            style = MaterialTheme.typography.headlineSmall,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    },
                    text = {
                        Text(
                            text = "You aren't logged in. Your tickets will be saved only on this device and could be lost if you uninstall or switch phones.",
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                hasDismissedFirstSaveWarning = true
                                pendingSaveOnSuccess = null
                                showLocalStorageWarning = false
                                onSignInWithGoogle()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("first_save_login_button")
                        ) {
                            Text("Log in")
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = {
                                hasDismissedFirstSaveWarning = true
                                val callback = pendingSaveOnSuccess
                                pendingSaveOnSuccess = null
                                showLocalStorageWarning = false
                                viewModel.saveCurrentDraft { callback?.invoke() }
                            },
                            modifier = Modifier.testTag("first_save_ignore_button")
                        ) {
                            Text(
                                text = "Ignore",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                )
            }

            pendingBatchDeleteIds?.let { ids ->
                AlertDialog(
                    onDismissRequest = { pendingBatchDeleteIds = null },
                    title = {
                        Text(
                            text = if (ids.size == 1) "Move ticket to Recycle Bin?" else "Move ${ids.size} tickets to Recycle Bin?",
                            style = MaterialTheme.typography.headlineSmall
                        )
                    },
                    text = {
                        Text(
                            text = if (ids.size == 1) {
                                "This ticket will be moved to the Recycle Bin for 30 days."
                            } else {
                                "These ${ids.size} tickets will be moved to the Recycle Bin for 30 days."
                            },
                            style = MaterialTheme.typography.bodyMedium
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                val chosenDrafts = savedTickets.filter { it.id in ids }
                                pendingBatchDeleteIds = null
                                selectedMemoryIds = emptySet()
                                if (chosenDrafts.isNotEmpty()) {
                                    animatingBatchDeleteState = ids to chosenDrafts
                                } else {
                                    viewModel.deleteTicketsBatch(ids)
                                }
                            },
                            modifier = Modifier.testTag("confirm_batch_delete_button")
                        ) {
                            Text("Delete", color = MaterialTheme.colorScheme.error)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { pendingBatchDeleteIds = null }) {
                            Text("Cancel")
                        }
                    }
                )
            }

            pendingChatInviteDialog?.let { invite ->
                AlertDialog(
                    onDismissRequest = {
                        if (!isJoiningInviteDialog) pendingChatInviteDialog = null
                    },
                    title = {
                        Text(
                            text = "Join chat?",
                            style = MaterialTheme.typography.headlineSmall
                        )
                    },
                    text = {
                        Text(
                            text = "${invite.creatorName} invited you to chat on Ticket Memories. Would you like to join?",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    },
                    confirmButton = {
                        TextButton(
                            enabled = !isJoiningInviteDialog,
                            onClick = {
                                if (!isJoiningInviteDialog) {
                                    isJoiningInviteDialog = true
                                    coroutineScope.launch {
                                        val engine = e2eeEngine
                                        val res = if (engine != null) {
                                            engine.startDirectConversation(
                                                peerUid = invite.creatorUid,
                                                peerName = invite.creatorName,
                                                peerPhotoUrl = invite.creatorPhotoUrl
                                            )
                                        } else {
                                            Result.failure(IllegalStateException("Sign in to join chat."))
                                        }
                                        isJoiningInviteDialog = false
                                        pendingChatInviteDialog = null
                                        res.onSuccess { convo ->
                                            chatRepository.notifyInviteAccepted(invite, effectiveUserName, convo.id)
                                            activeConversation = convo
                                            navController.navigate(TicketRoutes.CHAT) { launchSingleTop = true }
                                        }.onFailure { err ->
                                            viewModel.showToast(err.message ?: "Could not join chat right now.")
                                        }
                                    }
                                }
                            },
                            modifier = Modifier.testTag("confirm_join_chat_button")
                        ) {
                            Text(
                                text = if (isJoiningInviteDialog) "Joining..." else "Join",
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    dismissButton = {
                        TextButton(
                            enabled = !isJoiningInviteDialog,
                            onClick = { pendingChatInviteDialog = null },
                            modifier = Modifier.testTag("cancel_join_chat_button")
                        ) {
                            Text("Cancel")
                        }
                    }
                )
            }

            animatingBatchDeleteState?.let { (ids, drafts) ->
                val lead = drafts.first()
                TicketDeleteAnimationOverlay(
                    ticket = lead,
                    extraTickets = drafts.drop(1),
                    animationKey = ids.sorted().joinToString("_"),
                    onAnimationComplete = {
                        animatingBatchDeleteState = null
                        viewModel.deleteTicketsBatch(ids)
                    }
                )
            }

            if (showWrappedDialog) {
                TicketWrappedDialog(
                    tickets = savedTickets,
                    onShowMessage = viewModel::showToast,
                    onDismiss = { showWrappedDialog = false }
                )
            }

            pendingMoveToAlbumIds?.let { ids ->
                val commonAlbumId = remember(ids, savedTickets) {
                    val albumIds = savedTickets.filter { it.id in ids }.map { it.albumId }.distinct()
                    if (albumIds.size == 1) albumIds.first() else null
                }
                AssignAlbumDialog(
                    albums = albums,
                    currentAlbumId = commonAlbumId,
                    onDismiss = { pendingMoveToAlbumIds = null },
                    onSelectAlbum = { targetAlbumId ->
                        pendingMoveToAlbumIds = null
                        selectedMemoryIds = emptySet()
                        viewModel.moveTicketsToAlbum(ids, targetAlbumId)
                    },
                    onCreateAlbum = {
                        pendingCreateAlbumAssignIds = ids
                        pendingMoveToAlbumIds = null
                        showGlobalNewAlbumDialog = true
                    }
                )
            }

            if (showGlobalNewAlbumDialog) {
                AlbumEditorDialog(
                    existing = null,
                    onDismiss = {
                        showGlobalNewAlbumDialog = false
                        pendingCreateAlbumAssignIds = null
                    },
                    onSave = { name, subtitle, accent, iconKey ->
                        val assignIds = pendingCreateAlbumAssignIds
                        pendingCreateAlbumAssignIds = null
                        showGlobalNewAlbumDialog = false
                        viewModel.saveAlbum(name, subtitle, accent, iconKey) { createdId ->
                            if (!assignIds.isNullOrEmpty()) {
                                selectedMemoryIds = emptySet()
                                viewModel.moveTicketsToAlbum(assignIds, createdId)
                            } else {
                                viewModel.updateDraft { it.copy(albumId = createdId) }
                            }
                        }
                    }
                )
            }

            receivedGiftState?.let { (senderName, giftDraft) ->
                GiftEnvelopeRevealDialog(
                    draft = giftDraft,
                    senderName = senderName,
                    isSignedIn = currentUserId != null,
                    onSignInWithGoogle = onSignInWithGoogle,
                    onSaveReceivedGift = { draftToSave ->
                        receivedGiftState = null
                        viewModel.saveReceivedGiftTicket(draftToSave) {
                            navController.navigate(TicketRoutes.PREVIEW) {
                                launchSingleTop = true
                            }
                        }
                    },
                    onShowMessage = viewModel::showToast,
                    onDismiss = { receivedGiftState = null }
                )
            }

            scannedTicketState?.let { record ->
                ScannedTicketDetailsDialog(
                    record = record,
                    onSaveCopy = {
                        scannedTicketState = null
                        viewModel.saveScannedTicketCopy(record) {
                            navController.navigate(TicketRoutes.PREVIEW) {
                                launchSingleTop = true
                            }
                        }
                    },
                    onDismiss = { scannedTicketState = null }
                )
            }

            shareToChatText?.let { textToSend ->
                ShareToChatDialog(
                    initialText = textToSend,
                    e2eeEngine = e2eeEngine,
                    currentUserId = currentUserId,
                    onSignInWithGoogle = onSignInWithGoogle,
                    onShowToast = viewModel::showToast,
                    onSentToConversation = { convo ->
                        shareToChatText = null
                        activeConversation = convo
                        navController.navigate(TicketRoutes.INBOX) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                        }
                        navController.navigate(TicketRoutes.CHAT) {
                            launchSingleTop = true
                        }
                    },
                    onDismiss = { shareToChatText = null }
                )
            }

            pendingShareTickets?.let { chosen ->
                val shareText = remember(chosen) {
                    chosen.joinToString("\n\n") { TicketExporter.buildShareText(it) }
                }
                val singleSnapshot = remember(chosen) {
                    chosen.singleOrNull()?.let { d ->
                        SharedTicketSnapshot(
                            ticketId = d.id.toString(),
                            title = d.title.ifBlank { d.templateType.displayName },
                            subtitle = d.names.ifBlank { d.extraDetail },
                            dateLabel = d.dateText,
                            location = d.location,
                            themeName = d.colorTheme.name,
                            categoryName = d.templateType.shortName,
                            unlockCode = d.serialNumber
                        )
                    }
                }
                ShareDestinationChoiceDialog(
                    title = if (chosen.size == 1) "Share Ticket" else "Share ${chosen.size} Tickets",
                    subtitle = "Send to your invited friends first, or share to another app.",
                    shareText = shareText,
                    ticketSnapshot = singleSnapshot,
                    e2eeEngine = e2eeEngine,
                    currentUserId = currentUserId,
                    onSignInWithGoogle = onSignInWithGoogle,
                    onSentToConversation = { convo ->
                        pendingShareTickets = null
                        activeConversation = convo
                        navController.navigate(TicketRoutes.INBOX) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                        }
                        navController.navigate(TicketRoutes.CHAT) {
                            launchSingleTop = true
                        }
                    },
                    onSendInChat = {
                        pendingShareTickets = null
                        shareToChatText = shareText
                    },
                    onShareToOtherApps = {
                        pendingShareTickets = null
                        coroutineScope.launch {
                            isBatchActionBusy = true
                            val result = runCatching {
                                val uris = TicketExporter.prepareShareUris(context, chosen)
                                TicketExporter.launchMultiShareSheet(context, uris, chosen)
                            }
                            isBatchActionBusy = false
                            result.onFailure {
                                viewModel.showToast("Share Failed | Could not prepare tickets for sharing.")
                            }
                        }
                    },
                    onDownload = {
                        pendingShareTickets = null
                        coroutineScope.launch {
                            isBatchActionBusy = true
                            val result = TicketExporter.saveTicketsAsPngBatch(context, chosen)
                            isBatchActionBusy = false
                            viewModel.showToast(result.displayMessage)
                        }
                    },
                    onInviteFriend = {
                        pendingShareTickets = null
                        coroutineScope.launch {
                            chatRepository.createInviteLink(effectiveUserName, userPhotoUrl)
                                .onSuccess { inviteLink ->
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(
                                            Intent.EXTRA_TEXT,
                                            com.example.data.remote.ChatRepository.buildInviteShareText(inviteLink)
                                        )
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Share Invite Link"))
                                }
                                .onFailure { viewModel.showToast("Could not create invite link right now.") }
                        }
                    },
                    onShowToast = viewModel::showToast,
                    onDismiss = { pendingShareTickets = null }
                )
            }

            // Floating Instagram/WhatsApp-style incoming message banner with inline writing bar
            InAppChatBannerOverlay(
                banner = activeChatBanner,
                onOpenChat = { banner ->
                    activeChatBanner = null
                    coroutineScope.launch {
                        val engine = e2eeEngine ?: return@launch
                        val convo = engine.getConversationById(banner.conversationId) ?: return@launch
                        engine.markConversationRead(banner.conversationId)
                        activeConversation = convo
                        navController.navigate(TicketRoutes.INBOX) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                        }
                        navController.navigate(TicketRoutes.CHAT) {
                            launchSingleTop = true
                        }
                    }
                },
                onSendQuickReply = { banner, replyText ->
                    activeChatBanner = null
                    coroutineScope.launch {
                        val engine = e2eeEngine ?: return@launch
                        engine.sendTextMessage(banner.conversationId, replyText)
                            .onSuccess {
                                engine.markConversationRead(banner.conversationId)
                                viewModel.showToast("Sent to ${banner.senderName}")
                            }
                            .onFailure {
                                viewModel.showToast("Could not send reply right now.")
                            }
                    }
                },
                onDismiss = { activeChatBanner = null },
                modifier = Modifier.align(Alignment.TopCenter)
            )

            if (showFindFriendsPrompt && currentUserId != null) {
                FindFriendsSetupDialog(
                    isSaving = isSavingFindFriendsPhone,
                    onConfirm = { phoneNumber, requestContacts ->
                        val uid = currentUserId
                        isSavingFindFriendsPhone = true
                        coroutineScope.launch {
                            if (phoneNumber.isNotBlank()) {
                                val engine = e2eeEngine
                                if (engine != null) {
                                    engine.updateOwnPhoneHash(phoneNumber)
                                        .onSuccess { hash ->
                                            contactDiscoveryPrefs.edit()
                                                .putString("phone_hash_$uid", hash)
                                                .apply()
                                        }
                                        .onFailure {
                                            viewModel.showToast(it.message ?: "Could not save phone number.")
                                        }
                                } else {
                                    DeviceContactsHelper.hashPhoneNumber(phoneNumber)?.let { hash ->
                                        contactDiscoveryPrefs.edit()
                                            .putString("phone_hash_$uid", hash)
                                            .apply()
                                    }
                                }
                            }
                            contactDiscoveryPrefs.edit()
                                .putBoolean("contact_setup_done_$uid", true)
                                .apply()
                            isSavingFindFriendsPhone = false
                            showFindFriendsPrompt = false
                            if (requestContacts && !DeviceContactsHelper.hasReadContactsPermission(context)) {
                                postLoginContactsLauncher.launch(Manifest.permission.READ_CONTACTS)
                            }
                        }
                    },
                    onSkip = {
                        contactDiscoveryPrefs.edit()
                            .putBoolean("contact_setup_done_$currentUserId", true)
                            .apply()
                        showFindFriendsPrompt = false
                    }
                )
            }
        }
        }
    }
}

private fun createTempCameraUri(context: Context): Pair<Uri?, String?> {
    return runCatching {
        val dir = File(context.cacheDir, "exports").apply { if (!exists()) mkdirs() }
        val file = File(dir, "capture_${UUID.randomUUID()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        uri to file.absolutePath
    }.getOrDefault(null to null)
}

