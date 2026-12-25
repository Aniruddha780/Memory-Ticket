# Ticket Memories

> **Little Moments, Forever Memories.**  
> Transform your favorite photos, moments, and spoken notes into collectible vintage keepsake tickets on Android.

![Platform](https://img.shields.io/badge/Platform-Android%207.0%2B%20(API%2024%2B)-4B372B?style=flat-square&logo=android&logoColor=white)
![Target SDK](https://img.shields.io/badge/Target%20SDK-37-7A5B47?style=flat-square)
![Kotlin](https://img.shields.io/badge/Kotlin-2.4.21-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose%20%2B%20Material%203-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)
![Version](https://img.shields.io/badge/Version-1.0-B54A3A?style=flat-square)
![Releases](https://img.shields.io/badge/Downloads-GitHub%20Releases%20APK-2EA043?style=flat-square&logo=github&logoColor=white)

---

## Table of Contents

- [Overview](#overview)
- [Download Latest APK](#download-latest-apk)
- [Key Features](#key-features)
- [Voice Memories](#voice-memories)
- [Photo Booth Multi-Shot Experience](#photo-booth-multi-shot-experience)
- [End-to-End Encrypted Chat (Signal Protocol)](#end-to-end-encrypted-chat-signal-protocol)
- [Automatic AI Photo Verification](#automatic-ai-photo-verification)
- [First-Launch Welcome & Legal Notice](#first-launch-welcome--legal-notice)
- [Design & Aesthetic](#design--aesthetic)
- [Tech Stack & Versions](#tech-stack--versions)
- [Project Architecture](#project-architecture)
- [Permissions & Privacy](#permissions--privacy)
- [Automated APK Releases](#automated-apk-releases)
- [Building from Source](#building-from-source)
- [Changelog](#changelog)
- [License & Notice](#license--notice)

---

## Overview

**Ticket Memories** (`com.aistudio.ticketmemories.vkmrqp`) is a native Android app crafted with **Kotlin**, **Jetpack Compose**, and **Material Design 3**. Built around a warm, tactile **Warm Kraft** paper theme, it turns everyday photos—concerts, trips, coffee runs, birthdays, friendships, and late-night walks—into personalized vintage tickets complete with unique **Code 39 barcodes**, optional QR stamps, verified date/time/location metadata, and **animated voice messages**.

Every ticket, photo, and voice recording stays privately inside your device by default, while optional **Google Sign-In** lets you personalize your profile with your Google account photo and sync preferences.

---

## Download Latest APK

Every change pushed to this repository automatically builds a fresh installable Android APK and publishes it under **Releases** so users can download and install any version directly.

1. Open the **[Releases](../../releases)** tab on GitHub.
2. Pick the **Latest** release (or any earlier build/version from the list).
3. Under **Assets**, download the **`.apk`** file (for example, `TicketMemories-v1.0.11.apk` or `TicketMemories-v1.0.10.apk`).
4. On your Android device (`Android 7.0 / API 24` or newer), tap the downloaded APK file.
5. If prompted, allow **Install unknown apps** for your browser or file manager, then tap **Install**.

> **Note:** Upgrading from an older build keeps your saved tickets, photos, and voice notes intact (Room database migration v1 → v2 is non-destructive).

---

## Key Features

### Ticket Creation & Customization
- **15 Hand-Crafted Vintage Templates** organized across classic collections (*All, Trending, Cinema, Travel, Love, Friends, Music, Photo Booth, Minimal, Vintage*).
- **Free-Page Ticket Canvas** in both the **Editor** and **Preview** screens so every ticket sits cleanly on open Warm Kraft paper without heavy outer boxes.
- **Zero-Permission Photo Upload** via the native Android Photo Picker (`JPG`, `PNG`, `WEBP`).
- **Native Camera Capture** using Android `FileProvider` (no extra camera permission required).
- **Center `+` Creation Menu** offering two clear choices: **Upload Picture** or **Click Picture**.
- **Full Typography & Styling Controls**: font style selector, text alignment, paper color themes, monochrome film filter, decorative Code 39 barcode toggle, and optional decorative QR stamp toggle.
- **Empty Personal Message by Default** across all templates so you only add a note when you want one.
- **Smart Save Changes**: saved tickets display **Save Changes** in the editor and notify you cleanly if no edits were made.
- **Unique Serial Codes**: every ticket gets a permanently assigned unique 12-character ID encoded into its barcode and QR code (read-only in the editor; cannot be regenerated or refreshed).

### Explore, Memories & Navigation
- **Smooth Liquid Glass Bottom Navigation Bar** with Home, Explore, centered Create (`+`), Memories, and Profile.
- **Card-less 2-Column Classic Grids** in both **Explore** and **Memories** for clean visual scanning.
- **Rounded Pill Search Bars** to filter templates and saved tickets by title, names, location, note, or serial code.
- **Category Filter Chips** including *All*, *Favourites*, and individual ticket styles.
- **Audio Indicator Badges**: saved tickets with attached voice messages display a subtle waveform icon in the Memories grid.
- **Instant Local Storage Warning**: first-time unsigned users get a compact notice explaining that tickets live locally until backed up or exported.

### Sharing, Downloading & Notifications
- **Instagram-Style Share Sheet & Native Sharing**: tapping **Share** on a ticket preview or in **Memories** opens an Instagram-style sheet showing your **invited friends and chat contacts first** (horizontal avatar row with multi-select and encrypted ticket sending), followed by quick actions underneath (**Copy**, **Share**, **Download**, **Chat**, and **Invite**). Shares **both** the high-resolution rendered ticket image (with safe `ClipData` and `FLAG_GRANT_READ_URI_PERMISSION`) **and** rich formatted text containing the ticket title, names/venue, date & time, location, extra details, personal message, voice memory duration (if attached), and ticket serial code.
- **External App Sharing (`ACTION_SEND`)**: share text, Reels links, or URLs directly from other apps into Ticket Memories to send them via encrypted chat or copy/re-share.
- **One-Tap Local Download**: saved ticket previews include a **Download** button that writes high-resolution prints directly to `Gallery/Ticket Memories` (PNG/JPEG) or `Documents/Ticket Memories` (PDF).
- **Minimal Modern Notification Banners**: every in-app alert uses a sleek rounded banner with a clear title, detailed message, matching contextual icon, smooth slide/scale motion, and tap-to-dismiss support.

### Optional Google Account Profile
- **Google Sign-In via Jetpack Credential Manager** (no anonymous sign-in required to browse or create tickets).
- **Instant Profile Redirect**: tapping Profile when signed out prompts Google Sign-In and opens your Profile immediately once signed in (and never redirects unexpectedly if cancelled).
- **Google Account Avatar**: displays your real Google profile picture right in your Profile header.
- **Cloud Preference Sync**: syncs display name and preferences to Cloud Firestore under authenticated per-user access rules.
- **Data Control**: edit your display name, inspect saved ticket counts, delete individual memories, clear all local memories, or sign out cleanly.

---

## Voice Memories

Attach spoken notes directly to any ticket so your memories sound the way they felt:

- **Positioned Right in the Flow**: located right after the **Upload Photo / Camera** buttons and before **Ticket Details** in the Editor, and also accessible directly beneath the ticket on the **Preview** screen.
- **On-Demand Microphone Permission**: `RECORD_AUDIO` is requested only when you tap **Record** (never on app launch or in the background).
- **Animated Recording State**:
  - Multi-layer pulsing warm halo ring responding live to microphone loudness.
  - Blinking `REC` indicator and tabular elapsed timer (up to `2:00` per clip).
  - Live 28-bar scrolling audio waveform driven by real-time amplitude.
  - Tactile **Cancel** and **Attach** controls.
- **Animated Playback State**:
  - Play/Pause button with a softly expanding halo ring during playback.
  - Deterministic 28-bar waveform signature unique to each recording.
  - Smooth wave animation around the playhead while playing.
  - **Tap anywhere on the waveform to seek** to any point in the audio.
  - Re-record and delete controls directly inside the player strip.
- **Reliable On-Device Storage**:
  - Recorded as compact AAC audio inside MPEG-4 (`.m4a`, 44.1 kHz, 96 kbps) in app-private storage (`filesDir/voice_notes/`).
  - Automatically cleaned up when a voice note is replaced/removed, a ticket is deleted, or all memories are cleared.
  - Directly auto-saved when recording on an already-saved ticket from the Preview screen.
  - Properly releases `MediaRecorder` and `MediaPlayer` on screen exit.

---

## Photo Booth Multi-Shot Experience

For the **Photo Booth Strip** (`4` frames), Ticket Memories removes all cluttered frame-by-frame controls and streamlines capture into two clean buttons:

- **Select Photos**: pick up to 4 images at once from your device gallery using Android's multi-select Photo Picker.
- **Camera / Next Shot**: takes photos sequentially one after another—capturing a shot, loading it straight into the live strip, displaying a clean progress notification (e.g., `Photo Booth (1/4)`), and automatically opening the camera for the next shot until all 4 are filled.
- **Pause Anytime**: pressing Back inside the camera stops the sequence cleanly and keeps every shot you already captured.
- **Continue Where You Left Off**: if you already added 1–3 photos, tapping **Next Shot** resumes from the next open frame; if all 4 are filled, tapping **Camera** starts a fresh 4-shot retake.
- **Smart AI Handling**: automatic AI verification runs on the primary frame so follow-up shots load quickly without restarting analysis.

---

## End-to-End Encrypted Chat (Signal Protocol)

Ticket Memories includes an integrated **one-to-one and group messaging system** styled in the app's vintage creamy white (`#FAF8F5`) and warm dark brown (`#65432F`) aesthetic, built on the official **Signal Protocol (`libsignal-android`)**:

- **Real Cryptography**: PQXDH (`Kyber-1024` + X3DH) authenticated key exchange with one-time prekeys, Double Ratchet for forward secrecy and post-compromise security, and Signal Sender Keys for group chats.
- **On-Device Key Storage**: Private identity keys, prekeys, session records, and sender keys stay strictly on your device in Room wrapped with **AndroidKeyStore AES-256-GCM** encryption — never uploaded to Firebase.
- **Offline-First WhatsApp-Style Delivery**: Messages encrypt locally, upload as ciphertext to Firestore, wait when the recipient is offline, decrypt locally upon reconnect, send encrypted delivery/read acknowledgements, and delete the server copy only after confirmed local save.
- **Encrypted Media & Ticket Sharing**: Images are compressed and encrypted client-side with **AES-256-GCM + SHA-256 integrity checks** (temporary server copies clean up once recipients acknowledge download). Memory Tickets and incoming phone shares (`ACTION_SEND` text/Reels/links) travel inside encrypted payloads.
- **Pinterest-Style People Chat**: clean **Messages** inbox focused on direct 1:1 conversations with people (no group chat creation, no `Letters & Chat` header, and no reconnecting/syncing status banner). Use the **New Message** picker to search friends, or tap **Invite** to share a working clickable HTTPS invite link or paste a friend's link/code to join right away.
- **Full Chat Experience**: Replies, reactions, edit & delete for everyone, Instagram-style **typing** bubble and header indicators, **Seen** / **Delivered** / **Sent** read receipts, online/last-seen presence, unread counts, local history search, block & report, optional disappearing messages, 60-digit safety-number verification with key-change alerts, and scheduled prekey rotation.
- **Rich In-App & OS Notifications with Inline Reply**: incoming encrypted messages decrypt on-device and appear in both a floating in-app banner and an Android `MessagingStyle` heads-up notification showing the **sender's name**, **circular profile picture**, **decrypted message preview**, and an **inline writing bar + Send button** to reply without opening the app (while keeping Firestore ciphertext-only and locked screens generic via `VISIBILITY_PRIVATE`).
- **Reference Backend Config**: Includes `firestore.rules`, `firestore.test.js`, `storage.rules`, and reference `functions/index.js` (for background FCM push and scheduled expired-queue cleanup when deployed on Firebase Blaze).

---

## Automatic AI Photo Verification

Whenever you upload or capture a ticket photo, Ticket Memories automatically reads available EXIF metadata (date, time, and approximate GPS location) and runs AI verification via **Firebase AI Logic** (protected by **Firebase App Check**) to:

- Identify a fitting **Ticket Title**.
- Verify and fill the **Location** (locked read-only in the editor).
- Verify and fill the **Date & Time** (locked read-only chips in the editor).
- Display a clean status banner showing *Analyzing*, *Verified*, or *Retry* on transient errors.

---

## First-Launch Welcome & Legal Notice

On a brand-new installation or after clearing app storage, Ticket Memories displays a dedicated **Welcome** screen:

- **Warm Kraft Surface** with subtle paper grain overlay.
- **Centered App Icon** matching the adaptive launcher icon inside a rounded squircle frame.
- **Single-Tap Get Started Button**: tapping **Get Started** acts as agreement and enters the app immediately with no extra popup step.
- **Clickable Legal Links**: underlined **Privacy Policy** and **Terms & Conditions** links sit cleanly beneath the button and open readable full-page documents with back navigation.
- **Zero-Flash Synchronous Persistence**: acceptance is committed synchronously to private `SharedPreferences` and mirrored to DataStore, and existing installations with saved photos or voice notes skip the screen automatically. Clearing app storage resets it just like any standard Android app.

---

## Design & Aesthetic

- **Default Theme**: **Warm Kraft** (`#F4ECE1` nostalgic linen paper surface, espresso ink `#3D2D23`, terracotta recording accent `#B54A3A`, and subtle paper grain texture).
- **Edge-to-Edge Layout**: `enableEdgeToEdge()` with safe `WindowInsets` handling across status and navigation bars.
- **Accessibility**: meaningful `contentDescription` labels, `testTag` hooks on primary interactive elements, and minimum `48.dp` interactive touch targets.
- **Tactile Motion**: spring-animated ticket reveal in Preview, smooth tab transitions, live waveform recording/playback animations, and floating slide-in notifications.

---

## Tech Stack & Versions

| Category | Technology | Version |
|---|---|---|
| Language | Kotlin | `2.4.21` |
| Android Gradle Plugin | AGP | `9.1.1` |
| Compile / Target SDK | Android API | `37` |
| Minimum SDK | Android API | `24` (Android 7.0) |
| UI Framework | Jetpack Compose BOM + Material 3 | `2026.06.01` |
| Activity Compose | `androidx.activity:activity-compose` | `1.10.1` |
| Navigation | Navigation Compose | `2.8.9` |
| Lifecycle & State | ViewModel + StateFlow + `collectAsStateWithLifecycle` | `2.8.7` |
| Local Database | Room (KSP `2.3.14`) | `2.7.0` (Schema v2) |
| Preferences | Jetpack DataStore + SharedPreferences | `1.1.7` |
| Image Loading | Coil Compose | `2.7.0` |
| Coroutines | `kotlinx-coroutines-android` / `core` | `1.10.2` |
| Cloud & AI | Firebase BOM (Firestore, Auth, AI Logic, App Check) | `35.1.0` |
| Sign-In | Jetpack Credential Manager + Google ID | `1.5.0` / `1.1.1` |
| Audio | Android `MediaRecorder` & `MediaPlayer` (AAC `.m4a`) | Platform SDK |
| Testing | JUnit `4.13.2`, Robolectric `4.16.1`, Compose UI Test | — |

---

## Project Architecture

```text
.
├── .github/
│   └── workflows/
│       └── release-apk.yml          # Builds & attaches APK on every release/push
├── app/
│   ├── build.gradle.kts             # App config, signingConfigs, dependencies
│   └── src/main/
│       ├── AndroidManifest.xml      # Permissions (RECORD_AUDIO), FileProvider
│       ├── res/                     # Adaptive launcher icons, sample images, strings
│       └── java/com/example/
│           ├── MainActivity.kt      # Edge-to-edge host, App Check, Google Auth
│           ├── model/
│           │   └── TicketModels.kt  # TicketTemplateType (15), TicketDraft, themes
│           ├── data/
│           │   ├── TicketRepository.kt
│           │   ├── PhotoMetadataExtractor.kt
│           │   ├── ai/              # PhotoAiAnalyzer (Firebase AI Logic)
│           │   ├── audio/           # VoiceNoteRecorder, VoiceNotePlayer, waveforms
│           │   ├── export/          # TicketExporter (PNG/JPEG/PDF + Share Sheet)
│           │   ├── local/           # Room DB (v2 + MIGRATION_1_2), DataStore prefs
│           │   └── remote/          # UserProfileRepository (Firestore)
│           └── ui/
│               ├── TicketMemoriesApp.kt
│               ├── TicketMemoriesViewModel.kt
│               ├── ai/              # AppCheckInit
│               ├── auth/            # Credential Manager Google Sign-In
│               ├── theme/           # Material 3 Warm Kraft color/type/shape system
│               ├── components/      # Ticket renderers, LiquidGlassBottomBar, VoiceNoteCard
│               └── screens/
│                   ├── WelcomeTermsScreen.kt
│                   ├── HomeScreen.kt
│                   ├── ExploreScreen.kt
│                   ├── CreateHubScreen.kt
│                   ├── MemoriesScreen.kt
│                   ├── ProfileScreen.kt
│                   ├── TicketEditorScreen.kt
│                   └── TicketPreviewScreen.kt
├── firebase.json
├── firestore.rules
├── gradle/libs.versions.toml
└── README.md
```

---

## Permissions & Privacy

| Permission / Mechanism | Type | When Requested | Purpose |
|---|---|---|---|
| `RECORD_AUDIO` | Runtime (dangerous) | Only when tapping **Record** | Recording voice messages attached to tickets |
| `READ_CONTACTS` | Runtime (dangerous) | Only when tapping **Allow Contacts** in New Message | Suggesting friends from your contacts locally (never uploaded) |
| Android Photo Picker | Zero-permission system UI | When uploading photos | Selecting JPG/PNG/WEBP images without broad storage access |
| Device Camera (`FileProvider`) | System intent | When tapping **Camera** / **Click Picture** | Capturing photos without requesting `CAMERA` permission |
| MediaStore Export | Scoped storage | When tapping **Download** | Saving PNG/JPEG to Gallery or PDF to Documents |

- No broad storage permissions (`READ_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`) are declared or requested.
- No background audio recording or hidden tracking occurs.
- No API keys are hardcoded in source code; Firebase AI Logic uses App Check.

---

## Automated APK Releases

This repository includes [`.github/workflows/release-apk.yml`](.github/workflows/release-apk.yml), which guarantees **every change and version tag publishes a downloadable `.apk` directly on GitHub Releases**:

- **Push to `main`**: automatically checks existing `v1.0.*` tags and increments to the next version starting from **`v1.0.11`** (continuing after `v1.0.1`–`v1.0.10`), builds `TicketMemories-v1.0.X.apk`, creates a GitHub Release named `Ticket Memories v1.0.X` with auto-generated release notes, marks it as **Latest**, and attaches the `.apk`.
- **Push a version tag (e.g., `git tag v1.0.11 && git push origin v1.0.11`)**: builds `TicketMemories-v1.0.11.apk` and attaches it directly to the `v1.0.11` GitHub Release.
- **Manual Run (`workflow_dispatch`)**: trigger a fresh build anytime from the **Actions** tab.
- **Optional Signed Release APK**: if you add these secrets in **GitHub → Settings → Secrets and variables → Actions**, the workflow will also build and attach a signed release APK alongside the debug APK:
  - `KEYSTORE_BASE64` — Base64-encoded upload keystore (`.jks`)
  - `STORE_PASSWORD` — Keystore password
  - `KEY_PASSWORD` — Key password for alias `upload`

> **Default Zero-Config Signing:** Even without any extra GitHub secrets, the workflow safely decodes the repository's `debug.keystore.base64` file so every push immediately produces a valid, installable `.apk` in **Releases** and **Artifacts**.

---

## Building from Source

### Prerequisites
- **Android Studio** (latest stable supporting AGP `9.1.1`)
- **JDK 21** (or compatible JDK 11+ bytecode target)
- **Android SDK 37**

### Steps

1. Clone the repository:
   ```bash
   git clone <your-repository-url>
   cd <repository-folder>
   ```
2. Ensure `debug.keystore` exists (if building locally without Android Studio auto-generating it):
   ```bash
   base64 -d debug.keystore.base64 > debug.keystore
   ```
3. Build the installable debug APK:
   ```bash
   ./gradlew :app:assembleDebug
   ```
   Output APK: `app/build/outputs/apk/debug/app-debug.apk`
4. Run local JVM unit tests:
   ```bash
   ./gradlew :app:testDebugUnitTest
   ```

> **Note:** Never commit `.env` or private keystores (`*.jks`, `debug.keystore`) to source control. Manage any custom third-party secrets via environment variables or repository secrets.

---

## Changelog

Every release entry corresponds to a downloadable APK under **[GitHub Releases](../../releases)**.

### `v1.0` — Complete Keepsake Suite
- **First-Launch Welcome & Legal Flow**
  - Added Warm Kraft welcome screen featuring the centered app icon.
  - Made **Get Started** act as direct agreement to open the app right away.
  - Added clickable **Privacy Policy** and **Terms & Conditions** links opening full-page readable legal documents.
  - Persisted acceptance synchronously in private `SharedPreferences` (and DataStore) so the screen appears strictly on a brand-new install or after clearing app storage, never flashing on returning launches.
- **Animated Voice Messages (New Feature)**
  - Added on-demand microphone recording (`RECORD_AUDIO`) saving AAC `.m4a` clips in app-private storage.
  - Added live recording animation with pulsing amplitude halo, blinking `REC` badge, timer (max `2:00`), and scrolling 28-bar waveform.
  - Added interactive playback with glowing play halo, deterministic waveform signature per clip, wave animation while playing, and tap-to-seek scrubbing.
  - Placed the **Voice Message** box right after the **Upload Photo / Camera** buttons and before **Ticket Details** in the Editor, and directly below the ticket in **Preview**.
  - Added non-destructive Room migration (`v1 → v2`) so existing saved tickets are preserved.
  - Added subtle waveform badges on saved tickets with voice memories in the **Memories** grid and included voice duration metadata in shared text.
- **Photo Booth Sequential Capture**
  - Removed the `F1–F4` frame selector chips and the extra Upload/Camera buttons beneath them.
  - Added sequential multi-shot camera capture: takes one photo, loads it immediately into the strip, then opens the camera for the next shot until all 4 frames are filled (or pauses cleanly if cancelled).
  - Kept multi-select gallery picking strictly for the 4-frame Photo Booth Strip template.
- **Editor, Preview, Share & Notifications Polish**
  - Removed the Zoom bar and Template Layout chip row from the Editor.
  - Removed top-right Camera and Gallery buttons from the Templates selection screen.
  - Upgraded **Share** to use Android's native share sheet with **both** the high-res ticket image and rich detailed text.
  - Replaced the Preview **Update** button (for saved tickets) with a **Download** button that saves prints directly to local device storage.
  - Redesigned all in-app notifications into minimal modern banners with titles, detailed messages, matching icons, and tap-to-dismiss.
- **Automatic AI Photo Verification**
  - Integrated Firebase AI Logic with Firebase App Check and EXIF extraction to auto-identify ticket title, location, date, and time.
  - Locked verified Location, Date, and Time fields in the editor and left Personal Message empty by default across all templates.
- **Core UI & Profile Refinements**
  - Standardized Warm Kraft theme, rounded pill search bars, smooth bottom navigation transitions, card-less 2-column Explore & Memories grids, and free-page ticket viewing.
  - Added Google Sign-In via Credential Manager with instant post-login Profile navigation and Google account avatar display.
  - Added **Save Changes** feedback in the editor when no edits were made.
- **Automated Releases**
  - Added GitHub Actions workflow to build and attach a downloadable `.apk` file to every GitHub Release automatically.

### `v1.1` — End-to-End Encrypted Chat & Privacy Updates
- **End-to-End Encrypted Messaging (Signal Protocol)**
  - Added 1:1 private chat and group chats using PQXDH (`Kyber-1024` + X3DH), Double Ratchet, and Sender Keys (`libsignal-android`).
  - Stored keys and message history locally in Room with AndroidKeyStore AES-256-GCM wrapping for key material.
  - Added offline retry outbox, replay/duplicate protection, delivery-ack-before-server-delete cleanup, and automatic pending-envelope sync on reconnect.
  - Added encrypted photo sharing (compression + AES-256-GCM + SHA-256 check + post-delivery cleanup), encrypted Memory Ticket sharing, replies, reactions, edit/delete, typing/presence indicators, local search, disappearing messages, safety-number verification, key-change warnings, prekey rotation, block/report, and passphrase-encrypted key backup/restore.
- **Notification Privacy & Protocol Fixes**
  - Updated chat notifications and inline reply confirmations to use strictly generic text without exposing plaintext message content, captions, or ticket titles.
  - Fixed `GROUP_SENDER_KEY` and control message handling so group edits, deletions, reactions, and sender-key distributions decrypt cleanly over both new and established sessions.
  - Moved temporary encrypted attachment cleanup strictly after confirmed local Room commit.
  - Added reference `storage.rules` and `functions/index.js` for optional Firebase Storage and background FCM push/cleanup deployment.

### `v1.2` — Rich Chat Notifications & Instagram-Style Share Sheet
- **Instagram & WhatsApp-Style Chat Notifications**
  - Updated in-app floating banners and Android OS `MessagingStyle` heads-up notifications to show the **sender's name**, **circular profile picture**, and **on-device decrypted message preview** (text, photo caption, or shared ticket title).
  - Added an **inline reply bar + Send button** directly inside both the in-app banner and the phone notification (`RemoteInput`) so users can reply without opening the chat screen, whether in the app or backgrounded while online.
  - Preserved strict end-to-end encryption (Firestore stays ciphertext-only) and kept locked-screen privacy via `VISIBILITY_PRIVATE` generic fallback text.
  - Updated inline reply confirmation notifications to reflect the sender's name, avatar, and `"You replied: …"`.
- **Instagram-Style Share Sheet (Preview & Memories)**
  - Upgraded the share sheet triggered from both **Ticket Preview** and **Memories** to show your **invited friends / chat contacts first** in a horizontal avatar row with online dots, multi-select checkmarks, and a direct encrypted **Send** button.
  - Placed action buttons underneath (**Copy**, **Share**, **Download**, **Chat**, and **Invite**), keeping external app sharing (`ACTION_SEND` for text, Reels links, and URLs) and native multi-app sharing seamlessly accessible.
- **Seen & Typing Indicators**
  - Verified Instagram-style animated 3-dot typing bubble, live `"typing…"` header status, and sticky **Seen** / **Delivered** / **Sent** read-receipt state directly beneath outgoing messages.

### `v1.0.11` — Messages Cleanup, People Chat & Working Invite Links
- **Release Tag Automation**
  - Updated `.github/workflows/release-apk.yml` so automatic GitHub Releases pick the first unused `v1.0.*` tag starting at **`v1.0.11`** (continuing after `v1.0.1`–`v1.0.10`), rather than using the workflow run number or jumping past stray higher tags.
- **Cleaner Messages Header & Menu**
  - Replaced `"Letters & Chat"` with a clean **`Messages`** header and removed the `"Reconnected · syncing…"` status subtitle beneath it.
  - Removed **`New encrypted group`** and **`Encryption keys & backup`** from the 3-dots overflow menu (keeping **`Blocked users`**).
- **Pinterest-Style People Chat**
  - Replaced group chat creation UI and empty-state buttons with a direct **People chat** flow featuring a **New Message** picker to search friends, start 1:1 chats, paste an invite link/code, or share your personal link.
- **Working Clickable Invite Links**
  - Upgraded chat invite links from custom-only schemes to clickable **`https://.../chat/{code}`** links with matching Android `<intent-filter>` deep-link handling (while remaining backwards compatible with `ticketmemories://chat/{code}` and `ACTION_SEND` shared links).
  - Added an **Invite People** dialog showing your link with **Copy**, **Share**, and a **Paste link or code** field to join inside the app.
  - Fixed invite link join flow to notify the inviter (`CHAT_JOINED`) and display clear error/sign-in feedback when invalid, expired, or signed out.
- **Profile Page Fix**
  - Removed the signed-out redirect block so tapping **Profile** always opens immediately (showing Guest Mode with a **Sign in with Google** card when signed out, or your full profile when signed in).
- **New Message Compose Sheet & Contact Suggestions**
  - Added a **pencil-on-a-line** compose button in the top right of **Messages** that opens a unified **New Message** sheet to **search users**, **start a 1:1 message**, **copy/send your invitation link** (or paste a friend's link/code), and **find friends from phone contacts** (via on-demand `READ_CONTACTS`).
- **Privacy-Safe Contact Invites**
  - Removed the manual phone-number setup prompt and **"Add your phone number so friends can find you"** button.
  - Kept on-demand **`READ_CONTACTS`** support inside **New message** so you can easily **Invite contacts** with your personal link.
- **Pinterest-Style Inbox & New Message Redesign**
  - Redesigned **Inbox** with a centered normal-weight sans-serif title, a crisp custom pencil-in-square compose icon (**no 3-dots menu**), **Activity** friend suggestions, **Messages** with an always-ready **Invite your friends** row, and recent **Updates**.
  - Redesigned **New message** with a Back / centered title / **Next** header, rounded **Search for people** bar, and minimal `@handle` **Add** rows.
  - Simplified **Chat** by removing the 3-dots menu and internal technical banners/labels (tapping the person's name/avatar opens Disappearing messages, Block, and Report options).
- **Pinterest-Style Invite Your Friends Sheet**
  - Upgraded **Invite your friends** to a rounded bottom sheet featuring a **full-width brown dotted arched profile card** (zero side margins, no ticket notches or link text on the card) with your circular profile picture on the left and your name and email on the right.
  - Added a quick **Share invite link** row of friends plus a **Search** button that opens a dedicated minimal popup containing only the **Search contacts** bar and your contacts list (direct **WhatsApp** invites and **Chat** for matched friends).
  - Added a scrollable bottom row of direct-share app buttons (**Copy link**, **Telegram**, **WhatsApp**, **Messages**, **Messenger**, **Instagram**, **Gmail**, **Facebook**, and **More (`...`)** opening Android's full share sheet), with graceful fallback if an app isn't installed.
- **Instant Unique Per-User Invite Links**
  - Each user now gets a **permanent, globally unique personal invite link** computed instantaneously from their account UID (zero waiting or re-generating every time), registered once in Firestore automatically.
- **Faster & More Reliable Messaging**
  - Switched chat Firestore timestamps to `FieldValue.serverTimestamp()` (fixing silent `PERMISSION_DENIED` errors on devices with skewed clocks) and removed N+1 directory lookup reads so people load much faster.
  - Started real-time chat listeners immediately on sign-in so messages and conversations appear right away.
- **Locked Ticket Unique ID**
  - Removed the refresh/regenerate button next to the ticket's unique 12-character ID in the editor and made the field strictly read-only so each ticket's code stays permanently assigned (device-security lock/unlock to view it remains available).
- **Home Header & Modern Back Icon Polish**
  - Moved the **Home** hero headline (*"Little Moments, Forever Memories."*), subtitle, and notification bell higher together into a single balanced top header.
  - Replaced standard back arrows across the app with a sleek, modern slightly wider **`<`** chevron icon (with RTL mirroring and accessibility labels).
- **Direct WhatsApp Contact Invites & Paste-Link Chat**
  - Tapping **Invite** on any phone contact inside **New message** now opens their **WhatsApp** chat directly with your pre-filled invite message (with WhatsApp Business, SMS, and share-sheet fallbacks).
  - Switched personal invite links to direct **`ticketmemories://chat/{code}`** app links (plus a standalone code in the message) so tapping the link opens Ticket Memories directly instead of opening Chrome, while remaining backwards compatible with pasted `https://.../chat/{code}` links.
  - Added `singleTop` launch mode so opening an invite link while the app is already running jumps right to the chat invite prompt.
  - Made the **Paste a friend's link to chat** box always visible in both **Invite your friends** and **New message** with a one-tap **Paste** clipboard button and a **Chat** button.
  - Improved link parsing so pasted links work with or without `https://`, inside full shared messages, or as bare invite codes, and ensured each signed-in user's personal invite link is registered right on sign-in.
- **Home Screen Widget Cleanup**
  - Removed the secondary home-screen widgets (**Quick Actions**, **On This Day**, and **Event Countdown**) and their unused assets and **Profile** entries, keeping only the app's main **Favorite Ticket** widget.
- **3D HD Share App Icons**
  - Upgraded all direct-share app buttons (**Copy link**, **Telegram**, **WhatsApp**, **Messages**, **Messenger**, **Instagram**, **Gmail**, **Facebook**, and **More**) inside **Invite your friends** to crisp, high-resolution 3D glossy latest app logos with uniform `56.dp` sizing, soft drop shadows, and single-line labels.
- **Direct Clickable Invite Links & Cleaner Sheets**
  - Switched shared invite messages to clean clickable **`https://.../chat/{code}`** app links (with `android:autoVerify="true"` and fallback support for `ticketmemories://chat/{code}` and Android Share Sheet `ACTION_SEND`).
  - Opening an invite link now immediately starts and opens the 1:1 chat directly once signed in, replacing the confirmation dialog and eliminating the need to paste codes.
  - Removed the **Paste a friend's link to chat** input bar from both **Invite your friends** and **New message** for a cleaner look.
- **Minimal Text-Only Profile Page (`Your account`)**
  - Redesigned the **Profile** screen into a clean flat text-only **Your account** layout with no cards, no borders, and no leading icons—featuring your profile row (`View profile`), **Settings**, **Login**, and **Support** text rows with trailing `>` chevrons, with every option opening its real in-app controls or legal pages.
- **Full-Page `Account management` Screen**
  - Updated **Account management** to a matching flat text-only page (no cards) with **Personal information**, **Email address** (with green **Confirmed** badge), **Password** (manages the 4-digit Memories lock PIN), **Phone number** (linked from Google when present), **App sounds** toggle, **Deactivate account**, and **Delete your data and account**—excluding **Convert to a business account** and **App theme**.
- **`Personal information` Screen & Sub-Pages**
  - Added a matching flat text-only **Personal information** page inside **Account management** with **Date of birth**, **Gender**, **Country/region**, and **Language** rows.
  - Added working **Date of birth** (native date picker, centered underlined date, **Update** button, and birthday greeting), **Gender** (**Male**, **Female**, and **Custom** input with radio buttons), and **Country/region** (alphabetical world country list with native names and selection checkmark) sub-pages saved privately on-device.
  - Connected **Language** directly to Android's system language settings with a graceful fallback notice.
- **Full-Page `Privacy and data` Screen & Real-Time Privacy Controls**
  - Upgraded **Privacy and data** to a flat text-only page matching the **Your account** layout with inline underlined **Learn more** dialogs.
  - Wired every toggle to real-time behavior: **Keep memories on-device** (immediately pauses/resumes background cloud backup), **Strip photo location on export**, **Use photo EXIF location** (immediately enables/disables EXIF GPS/date reading when picking photos), **Read receipts in chat** (immediately controls outgoing **Seen** acknowledgements in encrypted chat), and **Use AI photo verification** (under **GenAI**, immediately stops/starts AI photo analysis).
  - Added a full-page **Delete your account** confirmation screen (wipes local tickets, photos, voice notes, personal info, and cache, and signs out), **Request your data** (exports a live JSON archive of your profile, settings, and tickets via Android's share sheet), **Location → Update** (opens system App Info settings), **Cloud backup** (**Sync now** with live status), and **Clear app cache** (shows live cache size, displays a **Loading…** indicator while clearing, and refreshes size to `0 B`).
- **`Account management` Sub-Pages & Verification Flows**
  - Added full-page **Email address** verification (shows **Confirmed** badge when verified, or sends a 6-digit verification code accepting master OTP `123456` for testing when changing/confirming an email).
  - Added full-page **Password** editor with visibility toggle and top-right **Done** pill button mapped to the app's 4-digit Memories lock PIN (plus option to remove an existing PIN).
  - Added full-page **Phone number** flow with both **Add your number** (country dial-code picker, 6-digit OTP verification using master OTP `123456`, clickable **more** and **Privacy Policy** links) and **Confirmed** (**Delete number** with confirmation) states.
  - Added full-page **Deactivate your account** and reused the full-page **Delete your account** confirmation screens with avatar, name, email, and **Continue** actions.
- **Full-Page `Security` & Real-Time `Connected devices` Screens**
  - Upgraded **Security** to a flat text-only Warm Kraft page featuring inline **Learn more** dialogs, **Two-factor authentication** (6-digit OTP verification with master OTP `123456`), live **Log in with Google** toggle, **Connected devices**, and the existing **Memories vault lock** (4-digit PIN & biometrics).
  - Added real-time **Connected devices** backed by owner-only Firestore rules (`/users/{uid}/loginSessions/{deviceId}`), automatically recording each device's **Last accessed** timestamp, approximate **Location** + **IP address**, and **Device type** (Android version), displaying **Current session** for this device and **Revoke access** for other devices signed into the same account.
- **Profile & Form UI Polish**
  - Updated **Continue** buttons on **Deactivate your account** and **Delete your account** pages to use the default app primary theme color (`MaterialTheme.colorScheme.primary` / `onPrimary`).
  - Removed the top-left `<` back chevron from the main **Profile (`Your account`)** screen (keeping back chevrons on all sub-pages).
  - Introduced `UniformOutlinedTextField` so text field borders keep a consistent, balanced `1.25.dp` width when focused instead of thickening.
- **Full App Password (Replaces 4-Digit PIN)**
  - Replaced the 4-digit PIN lock with a full **app password** across **Account management → Password**, **Security**, and the **Memories Locked** screen.
  - Enforces strong password requirements: **at least 8 characters**, **1 uppercase letter**, **1 number**, and **1 special character**—with a live checklist and clear error messages explaining exactly which rules are missing when not met.
  - Upgraded new password hashing to salted **PBKDF2WithHmacSHA256** while keeping backwards compatibility for any previously saved lock hash.
- **Full-Page `Two-factor authentication` Hub**
  - Turning on or tapping **Two-factor authentication** inside **Security** now opens a dedicated flat Warm Kraft page containing **Email**, **Phone number**, **Passkey**, and **Google Authenticator**.
  - **Email & Phone number**: toggle 2FA codes and security notifications on/off, add or change via the same OTP (`123456`) verification pages used in **Account management**, or remove with confirmation.
  - **Passkey**: create and manage device-bound passkeys backed by **AndroidKeyStore EC P-256** keys verified through your phone's screen lock, fingerprint, or face.
  - **Google Authenticator (TOTP)**: added a 4-step setup wizard that opens/links Google Authenticator, generates a unique Base32 key with a **real scannable ZXing QR code**, copyable setup key, and direct `otpauth://` launch button, and verifies the live 6-digit **RFC 6238 TOTP** code.
- **Post-Creation Navigation & Profile Grouping**
  - After successfully saving a brand-new ticket, pressing the top-left `<` button or system Back on its preview now takes you directly to **Home** instead of returning to the editor (existing tickets opened from Memories or elsewhere still go back to the previous page).
  - Separated **Archived tickets** and **Recycle bin** into their own **Archive & bin** group on the **Profile (`Your account`)** screen alongside **Settings**, **Login**, and **Support**.
- **Minimal Two-Factor UI & Email-First Flow**
  - On the **Two-factor authentication** screen, **Phone number**, **Passkey**, and **Google Authenticator** now unlock and appear once **Email** verification is turned on.
  - Replaced `"On · "` / `"Off · "` text prefixes with clean subtitles (just your email, phone, or setup status) paired with a minimal soft-green dot **`Active`** pill.
- **Dotted Profile Pages, Cleaner Password Errors & Memories Lock Removal**
  - Applied the subtle Wrapped-style dotted paper pattern (`PaperGrainOverlay`) across the **Profile (`Your account`)** screen and all of its sub-pages (**Account management**, **Personal information**, **Privacy and data**, **Security**, **Two-factor authentication**, **Google Authenticator**, **Connected devices**, **Email**, **Password**, **Phone number**, **Deactivate**, and **Delete account**).
  - Removed the always-visible password requirements checklist from the **Password** page and dialog; criteria now appear cleanly in the error message (*"Password must include …"*) only when the submitted password does not meet them.
  - Removed the **Memories vault lock** section from **Security** and disabled lock gating on the **Memories** tab so saved tickets open directly.
- **Two-Factor Navigation & Passkey Polish**
  - On **Security**, once **Two-factor authentication** is turned on, the row now displays a **`>`** chevron instead of an off toggle so you manage or disable it inside the 2FA page.
  - Always displays all four **Two-factor authentication** options (**Email**, **Phone number**, **Passkey**, and **Google Authenticator**) regardless of Email 2FA state.
  - Inside **Email**, the email input / OTP box, **Change email**, and **Remove email** controls now appear only when the **Email notifications & codes** toggle is turned on.
  - Creating a **Passkey** now automatically uses your phone's device name with no typing dialog required.
- **Latest Flat Share App Icons**
  - Replaced all 3D glossy share icons inside **Invite your friends** with crisp, flat vector drawables matching the latest official app logos: **Telegram**, **WhatsApp**, **Google Messages** (updated layered blue-to-violet gradient bubble), **Meta Messenger** (solid Facebook Blue bubble), **Instagram**, **Gmail**, and **Facebook** (solid Meta Blue), plus clean Warm Kraft flat **Copy link** and **More** icons.
  - Removed the unused 3D JPEG share icon assets and drop shadows for sharper rendering at all screen densities and a smaller APK.
- **Phone 2FA Toggle Parity, Contact Photos & Feature Cleanup**
  - Updated **Two-factor authentication → Phone number** to match **Email**: the country code selector, phone input, 6-digit OTP verification (`123456`), green **Confirmed** badge, **Change number**, and **Remove number** controls now appear only when **Phone notifications & codes** is turned on (backing out without verifying turns it back off).
  - Updated contacts across **New message** and **Invite contacts** search to load contact profile pictures from both Google/app profiles and device `ContactsContract` (`PHOTO_URI` / `PHOTO_THUMBNAIL_URI`), and removed `"WhatsApp"` labels so each contact displays strictly their **name** and **phone number**.
  - Removed the home-screen **Favorite Ticket** widget (provider, receiver, layouts, XML config, unused widget drawables/strings, and **Profile** menu row) while keeping notification ticket-opening intact.
  - Removed **Yearly Ticket Wrapped** (`TicketWrappedDialog`, **Profile** row, **View profile** button, and unused callbacks).


---

## License & Notice

Ticket Memories generates artistic digital keepsakes and collectible stubs. Generated tickets are **not** valid passes for transit, concerts, venues, events, or official identification.

All sample images bundled in the app are static UI artwork. Users retain ownership of all photos, text, and voice messages they create or import.
