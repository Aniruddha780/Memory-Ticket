package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.DashedLineHorizontal
import com.example.ui.components.PaperGrainOverlay
import com.example.ui.components.VintagePrimaryButton
import kotlinx.coroutines.delay

enum class LegalDocumentType(val title: String) {
    PRIVACY_POLICY("Privacy Policy"),
    TERMS_AND_CONDITIONS("Terms & Conditions")
}

private data class LegalSection(
    val heading: String,
    val body: String
)

private val PrivacyPolicySections = listOf(
    LegalSection(
        heading = "Your Memories Stay With You",
        body = "Ticket Memories stores your saved tickets, photographs, and voice messages locally on your device by default. We do not sell, rent, or trade your personal memories or contact information."
    ),
    LegalSection(
        heading = "Photos & Voice Recordings",
        body = "Photos you upload or capture and voice messages you record are kept inside the app's private storage so they remain linked to your tickets. Microphone access is only requested when you tap Record, and no audio is ever recorded in the background."
    ),
    LegalSection(
        heading = "Automatic Photo Verification",
        body = "When you add a photo to a ticket, the image and available camera metadata (such as date, time, or approximate location tags) may be processed securely to suggest the ticket title and verify the moment's details."
    ),
    LegalSection(
        heading = "Optional Google Sign-In",
        body = "Signing in with Google is optional and only used to display your profile picture, name, and sync basic app preferences like your display name and theme. You can sign out at any time from your Profile screen."
    ),
    LegalSection(
        heading = "Your Control & Deletion",
        body = "You may delete individual tickets, remove attached voice notes, or clear all saved memories on your device at any time from inside the app."
    )
)

private val TermsSections = listOf(
    LegalSection(
        heading = "Using Ticket Memories",
        body = "By accepting these terms, you agree to use Ticket Memories to create, customize, store, and share personal keepsake tickets in a lawful and respectful manner."
    ),
    LegalSection(
        heading = "Your Content",
        body = "You retain full ownership of every photograph, title, note, and voice message you add to Ticket Memories. You are responsible for ensuring you have permission to use and share any photos or recordings you import."
    ),
    LegalSection(
        heading = "Local Storage Responsibility",
        body = "Because tickets and voice clips are stored on your device, uninstalling the app, clearing app storage, or switching devices may permanently remove unsaved or local-only memories unless you have exported or downloaded copies."
    ),
    LegalSection(
        heading = "Ticket Verification & Sharing",
        body = "Generated tickets are artistic keepsakes and are not valid passes for transit, concerts, venues, or official identification. Always review shared tickets before sending them through other apps."
    ),
    LegalSection(
        heading = "Updates to These Terms",
        body = "We may update this Privacy Policy and these Terms & Conditions as the app evolves. Continued use of Ticket Memories indicates your acceptance of the latest version."
    )
)

@Composable
fun WelcomeTermsScreen(
    onAccepted: () -> Unit,
    modifier: Modifier = Modifier
) {
    var iconVisible by remember { mutableStateOf(false) }
    var activeDocument by remember { mutableStateOf<LegalDocumentType?>(null) }

    LaunchedEffect(Unit) {
        delay(60)
        iconVisible = true
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        PaperGrainOverlay(
            modifier = Modifier.fillMaxSize(),
            dotColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.03f)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 28.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.weight(1f))

            // Centered app icon & title
            AnimatedVisibility(
                visible = iconVisible,
                enter = fadeIn(tween(380, easing = FastOutSlowInEasing)) +
                    scaleIn(
                        initialScale = 0.86f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessLow
                        )
                    )
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(
                        shape = RoundedCornerShape(30.dp),
                        color = Color(0xFFFDF8F1),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                        shadowElevation = 8.dp,
                        modifier = Modifier
                            .size(116.dp)
                            .testTag("welcome_app_icon")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Image(
                                painter = painterResource(id = R.drawable.img_icon_camera),
                                contentDescription = stringResource(R.string.app_name),
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .size(84.dp)
                                    .padding(4.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(22.dp))

                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Turn every moment into a keepsake ticket",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(Modifier.weight(1.15f))

            // Bottom Get Started button (acts as agree & continue) + legal links
            VintagePrimaryButton(
                text = "Get Started",
                onClick = onAccepted,
                testTag = "welcome_get_started_button",
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(14.dp))

            LegalLinksText(
                prefix = "By tapping Get Started, you agree to our ",
                onOpenDocument = { doc -> activeDocument = doc },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
            )
        }

        // Readable Privacy Policy / Terms & Conditions full-page view
        AnimatedVisibility(
            visible = activeDocument != null,
            enter = slideInHorizontally(
                initialOffsetX = { it / 4 },
                animationSpec = tween(240, easing = FastOutSlowInEasing)
            ) + fadeIn(tween(220)),
            exit = slideOutHorizontally(
                targetOffsetX = { it / 4 },
                animationSpec = tween(190, easing = FastOutSlowInEasing)
            ) + fadeOut(tween(180))
        ) {
            activeDocument?.let { document ->
                LegalDocumentPage(
                    document = document,
                    onBack = { activeDocument = null }
                )
            }
        }
    }
}

@Composable
private fun LegalLinksText(
    prefix: String,
    suffix: String = ".",
    onOpenDocument: (LegalDocumentType) -> Unit,
    modifier: Modifier = Modifier
) {
    val linkStyle = TextLinkStyles(
        style = SpanStyle(
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
            textDecoration = TextDecoration.Underline
        )
    )
    val annotated = buildAnnotatedString {
        append(prefix)
        withLink(
            LinkAnnotation.Clickable(
                tag = "privacy_policy",
                styles = linkStyle,
                linkInteractionListener = { onOpenDocument(LegalDocumentType.PRIVACY_POLICY) }
            )
        ) {
            append("Privacy Policy")
        }
        append(" and ")
        withLink(
            LinkAnnotation.Clickable(
                tag = "terms_and_conditions",
                styles = linkStyle,
                linkInteractionListener = { onOpenDocument(LegalDocumentType.TERMS_AND_CONDITIONS) }
            )
        ) {
            append("Terms & Conditions")
        }
        append(suffix)
    }

    Text(
        text = annotated,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = modifier
    )
}

@Composable
private fun LegalDocumentPage(
    document: LegalDocumentType,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val sections = when (document) {
        LegalDocumentType.PRIVACY_POLICY -> PrivacyPolicySections
        LegalDocumentType.TERMS_AND_CONDITIONS -> TermsSections
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("legal_document_page")
    ) {
        PaperGrainOverlay(
            modifier = Modifier.fillMaxSize(),
            dotColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.025f)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("legal_document_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Text(
                    text = document.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            DashedLineHorizontal(
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(horizontal = 20.dp)
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Effective December 2026 · Ticket Memories",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )

                sections.forEach { section ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = section.heading,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = section.body,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
            }
        }
    }
}
