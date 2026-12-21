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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.TicketMemoriesApp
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

    var hasPromptedProfilePopup by rememberSaveable { mutableStateOf(false) }
    var isAuthInProgress by remember { mutableStateOf(false) }
    var authErrorMessage by remember { mutableStateOf<String?>(null) }

    val launchInteractiveGooglePopup: () -> Unit = {
        if (!isAuthInProgress) {
            isAuthInProgress = true
            onGoogleSignInClicked(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    isAuthInProgress = false
                    authErrorMessage = null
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

    val launchCompactGooglePopupIfSignedOut: () -> Unit = {
        if (auth.currentUser == null && !isAuthInProgress) {
            isAuthInProgress = true
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    isAuthInProgress = false
                },
                onUnauthenticated = {
                    if (auth.currentUser == null) {
                        showCompactGooglePopup(
                            context = context,
                            credentialManager = credentialManager,
                            onAuthSuccess = {
                                isAuthInProgress = false
                                authErrorMessage = null
                            },
                            onDismissed = {
                                isAuthInProgress = false
                            },
                            scope = scope
                        )
                    } else {
                        isAuthInProgress = false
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
        isAuthInProgress = isAuthInProgress,
        authErrorMessage = authErrorMessage,
        onClearAuthError = { authErrorMessage = null },
        onProfileOpened = {
            if (auth.currentUser == null && !hasPromptedProfilePopup) {
                hasPromptedProfilePopup = true
                launchCompactGooglePopupIfSignedOut()
            }
        },
        onSignInWithGoogle = {
            hasPromptedProfilePopup = true
            launchInteractiveGooglePopup()
        },
        onSignOut = {
            hasPromptedProfilePopup = true
            isAuthInProgress = false
            performSignOut(
                credentialManager = credentialManager,
                scope = scope
            )
        }
    )
}

