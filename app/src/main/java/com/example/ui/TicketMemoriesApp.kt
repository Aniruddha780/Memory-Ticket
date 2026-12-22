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
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import java.io.File
import java.util.UUID
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.LocalTicketRepository
import com.example.data.local.PreferencesRepository
import com.example.data.local.TicketDatabase
import com.example.data.remote.UserProfileRepository
import com.example.model.AppThemeMode
import com.example.ui.theme.TicketMemoriesTheme
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay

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

@Composable
fun TicketMemoriesApp(
    currentUserId: String?,
    userEmail: String?,
    userDisplayName: String,
    userPhotoUrl: String?,
    isAuthInProgress: Boolean,
    authErrorMessage: String?,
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
                    userProfileRepository = UserProfileRepository(db)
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
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val currentDraft by viewModel.currentDraft.collectAsStateWithLifecycle()
    val pendingPhotoPath by viewModel.pendingPhotoPath.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()

    val context = LocalContext.current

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

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val capturedUri = pendingCaptureUriString?.let(Uri::parse)
        val tempFilePath = pendingCapturePath
        val editorSlot = captureForEditorSlot
        pendingCaptureUriString = null
        pendingCapturePath = null
        captureForEditorSlot = null

        if (success && capturedUri != null) {
            if (editorSlot != null) {
                viewModel.setDraftPhotoFromUri(capturedUri, editorSlot)
            } else {
                viewModel.setPendingPhotoFromUri(capturedUri) { savedPath ->
                    if (savedPath != null) {
                        navController.navigate(TicketRoutes.TEMPLATES) {
                            launchSingleTop = true
                        }
                    }
                }
            }
        } else if (tempFilePath != null) {
            runCatching { File(tempFilePath).delete() }
        }
    }

    fun launchDeviceCamera(editorSlot: Int? = null) {
        val (uri, filePath) = createTempCameraUri(context)
        if (uri == null || filePath == null) {
            viewModel.showToast("Could not prepare camera storage.")
            return
        }
        pendingCaptureUriString = uri.toString()
        pendingCapturePath = filePath
        captureForEditorSlot = editorSlot
        try {
            takePictureLauncher.launch(uri)
        } catch (_: ActivityNotFoundException) {
            pendingCaptureUriString = null
            pendingCapturePath = null
            captureForEditorSlot = null
            runCatching { File(filePath).delete() }
            viewModel.showToast("No camera app found — opening photo picker.")
            galleryPicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        } catch (_: Exception) {
            pendingCaptureUriString = null
            pendingCapturePath = null
            captureForEditorSlot = null
            runCatching { File(filePath).delete() }
            viewModel.showToast("Unable to open device camera.")
        }
    }

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(2800)
            viewModel.clearToast()
        }
    }

    var hasDismissedFirstSaveWarning by rememberSaveable { mutableStateOf(false) }
    var showLocalStorageWarning by remember { mutableStateOf(false) }
    var pendingSaveOnSuccess by remember { mutableStateOf<(() -> Unit)?>(null) }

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
            launchDeviceCamera(editorSlot = null)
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
                        MemoriesScreen(
                            tickets = savedTickets,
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
                            onDeleteTicket = viewModel::deleteTicket
                        )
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
                                onUpdateDisplayName = viewModel::updateDisplayName,
                                onUpdateKeepLocalOnly = viewModel::updateKeepLocalOnly,
                                onUpdateStripMetadata = viewModel::updateStripMetadata,
                                onClearAllMemories = viewModel::clearAllTickets,
                                onSignInWithGoogle = onSignInWithGoogle,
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
                                Spacer(Modifier.weight(1f))
                                IconButton(
                                    onClick = { launchDeviceCamera(editorSlot = null) },
                                    modifier = Modifier.testTag("templates_retake_camera_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CameraAlt,
                                        contentDescription = "Retake photo with camera",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        galleryPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    modifier = Modifier.testTag("templates_pick_gallery_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.PhotoLibrary,
                                        contentDescription = "Choose photo from gallery",
                                        tint = MaterialTheme.colorScheme.primary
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
                            onUpdateDraft = viewModel::updateDraft,
                            onPickPhotoUri = viewModel::setDraftPhotoFromUri,
                            onOpenCamera = { launchDeviceCamera(editorSlot = 0) },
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
                            onShowMessage = viewModel::showToast,
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }

            // Animated Vintage Success / Feedback Toast
            AnimatedVisibility(
                visible = toastMessage != null,
                enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                AnimatedContent(
                    targetState = toastMessage.orEmpty(),
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "toast_text"
                ) { text ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)),
                        shadowElevation = 4.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = text,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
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
