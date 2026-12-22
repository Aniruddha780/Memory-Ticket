package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.TicketMemoriesApp
import com.example.ui.ai.configureAppCheck
import com.example.ui.auth.attemptAutoSignIn
import com.example.ui.auth.authStateFlow
import com.example.ui.auth.onGoogleSignInClicked
import com.example.ui.auth.performSignOut
import com.example.ui.auth.showCompactGooglePopup
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            AppRoot()
        }
    }
}

@Composable
private fun AppRoot() {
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

