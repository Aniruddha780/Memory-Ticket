package com.example.ui

import android.content.ActivityNotFoundException
import android.content.Context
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
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Mic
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
import com.example.ui.components.GlassNavItem
import com.example.ui.components.LiquidGlassBottomBar
import androidx.compose.ui.platform.LocalContext
import com.example.ui.screens.CreateHubScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MemoriesScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.TicketEditorScreen
import com.example.ui.screens.TicketPreviewScreen
import com.example.ui.screens.WelcomeTermsScreen
import java.io.File
import java.util.UUID
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.LocalTicketRepository
import com.example.data.PhotoMetadataExtractor
import com.example.data.local.PreferencesRepository
import com.example.data.local.TicketDatabase
import com.example.data.remote.TicketSyncRepository
import com.example.data.remote.UserProfileRepository
import com.example.model.AppThemeMode
import com.example.ui.components.MemoriesLockGate
import com.example.ui.theme.TicketMemoriesTheme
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
}

private val PrimaryTabs = listOf(
    GlassNavItem(TicketRoutes.HOME, "Home", Icons.Outlined.Home, Icons.Filled.Home, "nav_home"),
    GlassNavItem(TicketRoutes.EXPLORE, "Explore", Icons.Outlined.GridView, Icons.Filled.GridView, "nav_explore"),
    GlassNavItem(TicketRoutes.CREATE, "Create", Icons.Filled.Add, Icons.Filled.Add, "nav_create", isCenterAction = true),
    GlassNavItem(TicketRoutes.MEMORIES, "Memories", Icons.Outlined.CollectionsBookmark, Icons.Filled.CollectionsBookmark, "nav_memories"),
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
                TicketMemoriesViewModel(
                    repository = LocalTicketRepository(
                        context = app,
                        dao = TicketDatabase.getInstance(app).ticketDao()
                    ),
                    preferencesRepository = PreferencesRepository(app),
                    userProfileRepository = UserProfileRepository(db),
                    ticketSyncRepository = TicketSyncRepository(db),
                    metadataExtractor = PhotoMetadataExtractor(app),
                    onWidgetRefresh = {
                        TicketWidgetUpdater.refreshAll(app)
                        QuickActionsWidgetUpdater.refreshAll(app)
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
    val hasAcceptedTerms by viewModel.hasAcceptedTerms.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val currentDraft by viewModel.currentDraft.collectAsStateWithLifecycle()
    val pendingPhotoPath by viewModel.pendingPhotoPath.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val photoAiState by viewModel.photoAiState.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isMemoriesLockActive = preferences.memoriesLockEnabled && preferences.hasMemoriesPin
    var isMemoriesUnlocked by rememberSaveable { mutableStateOf(false) }
    var deferredDeepLinkTicketId by rememberSaveable { mutableStateOf<Long?>(null) }
    var autoStartScanner by rememberSaveable { mutableStateOf(false) }
    var autoTearVoiceForPreview by rememberSaveable { mutableStateOf(false) }

    // Automatically re-lock Memories when app goes to background
    DisposableEffect(lifecycleOwner, isMemoriesLockActive) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && isMemoriesLockActive) {
                isMemoriesUnlocked = false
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
    val coroutineScope = rememberCoroutineScope()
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

    var pendingOpenProfile by rememberSaveable { mutableStateOf(false) }
    var sawAuthInProgressForProfile by remember { mutableStateOf(false) }

    fun navigateToProfileNow() {
        navController.navigate(TicketRoutes.PROFILE) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    LaunchedEffect(currentUserId, isAuthInProgress) {
        if (pendingOpenProfile) {
            if (currentUserId != null) {
                pendingOpenProfile = false
                sawAuthInProgressForProfile = false
                navigateToProfileNow()
            } else if (isAuthInProgress) {
                sawAuthInProgressForProfile = true
            } else if (sawAuthInProgressForProfile) {
                // Google popup was dismissed or failed; don't jump to Profile on a later unrelated sign-in.
                pendingOpenProfile = false
                sawAuthInProgressForProfile = false
            }
        } else {
            sawAuthInProgressForProfile = false
        }
    }

    fun switchTab(route: String) {
        if (route == TicketRoutes.CREATE) {
            showCreateChoiceSheet = true
            return
        }
        if (route == TicketRoutes.PROFILE && currentUserId == null) {
            pendingOpenProfile = true
            sawAuthInProgressForProfile = isAuthInProgress
            onProfileOpened {
                // LaunchedEffect(currentUserId, isAuthInProgress) navigates immediately once auth state commits
            }
            return
        }
        if (route != TicketRoutes.PROFILE) {
            pendingOpenProfile = false
            sawAuthInProgressForProfile = false
        }
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    TicketMemoriesTheme(themeMode = AppThemeMode.PAPER_WARM) {
        if (!hasAcceptedTerms) {
            WelcomeTermsScreen(onAccepted = viewModel::acceptTerms)
            return@TicketMemoriesTheme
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
                            onExploreTemplates = { switchTab(TicketRoutes.EXPLORE) },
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
                            onOpenMemories = { switchTab(TicketRoutes.MEMORIES) }
                        )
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
                        if (currentUserId == null) {
                            LaunchedEffect(Unit) {
                                navController.navigate(TicketRoutes.HOME) {
                                    popUpTo(TicketRoutes.HOME) { inclusive = false }
                                    launchSingleTop = true
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.background)
                            )
                        } else {
                            ProfileScreen(
                                preferences = preferences,
                                userEmail = userEmail,
                                userPhotoUrl = userPhotoUrl,
                                isSignedIn = true,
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
                            isSaving = isSaving,
                            photoAiState = photoAiState,
                            onRetryAiVerification = viewModel::retryPhotoVerification,
                            onUpdateDraft = viewModel::updateDraft,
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
                            onVoiceNoteAttached = { path, durationMs ->
                                viewModel.attachVoiceNote(path, durationMs, persistImmediately = currentDraft.id != 0L)
                            },
                            onVoiceNoteRemoved = {
                                viewModel.removeVoiceNote(persistImmediately = currentDraft.id != 0L)
                            },
                            onShowMessage = viewModel::showToast,
                            onBack = { navController.popBackStack() },
                            autoTearVoice = autoTearVoiceForPreview,
                            onAutoTearVoiceConsumed = { autoTearVoiceForPreview = false }
                        )
                    }
                }
            }

            // Minimal modern floating notification banner
            AnimatedVisibility(
                visible = toastMessage != null,
                enter = slideInVertically(initialOffsetY = { -it }) +
                    fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                    scaleIn(initialScale = 0.96f, animationSpec = tween(220, easing = FastOutSlowInEasing)),
                exit = slideOutVertically(targetOffsetY = { -it }) +
                    fadeOut(tween(180, easing = FastOutSlowInEasing)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                AnimatedContent(
                    targetState = toastMessage.orEmpty(),
                    transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) },
                    label = "notification_banner"
                ) { raw ->
                    ModernNotificationBanner(
                        rawMessage = raw,
                        onDismiss = viewModel::clearToast
                    )
                }
            }
            // Floating iOS-style Liquid Glass dynamic bottom bar
            AnimatedVisibility(
                visible = showBottomBar,
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                LiquidGlassBottomBar(
                    items = PrimaryTabs,
                    currentRoute = currentRoute,
                    onSelectRoute = ::switchTab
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
                                pendingOpenProfile = false
                                sawAuthInProgressForProfile = false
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

@Composable
private fun ModernNotificationBanner(
    rawMessage: String,
    onDismiss: () -> Unit
) {
    val parts = rawMessage.split(" | ", limit = 2)
    val hasExplicitTitle = parts.size == 2
    val lower = rawMessage.lowercase()

    val isError = listOf("fail", "error", "could not", "unsupported", "unable", "missing", "cancelled", "too short", "needed").any { it in lower }
    val isVoice = "voice" in lower || "microphone" in lower || "recording" in lower
    val isDownload = "download" in lower || "saved png" in lower || "saved jpeg" in lower || "saved pdf" in lower
    val isShare = "share" in lower
    val isDelete = "removed" in lower || "deleted" in lower || "cleared" in lower
    val isInfo = "no changes" in lower || "no camera" in lower || "up to date" in lower

    val title = if (hasExplicitTitle) {
        parts[0].trim()
    } else {
        when {
            isError -> "Action Needed"
            isVoice -> "Voice Memory"
            isDownload -> "Ticket Downloaded"
            isShare -> "Ready to Share"
            isDelete -> "Memories Updated"
            isInfo -> "Already Up to Date"
            else -> "Done"
        }
    }
    val detail = if (hasExplicitTitle) parts[1].trim() else rawMessage.trim()

    val icon = when {
        isError -> Icons.Outlined.ErrorOutline
        isVoice -> Icons.Outlined.Mic
        isDownload -> Icons.Outlined.Download
        isShare -> Icons.Outlined.Share
        isDelete -> Icons.Outlined.DeleteOutline
        isInfo -> Icons.Outlined.Info
        else -> Icons.Outlined.CheckCircle
    }
    val accent = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.24f)),
        shadowElevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onDismiss)
            .testTag("modern_notification_banner")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = accent.copy(alpha = 0.12f),
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (detail.isNotBlank()) {
                    Spacer(Modifier.height(1.dp))
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

