package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import com.example.ui.screens.PersonalInfoStorage
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AlbumRepository
import com.example.data.PhotoExifMetadata
import com.example.data.PhotoMetadataExtractor
import com.example.data.TicketRepository
import com.example.data.ai.PhotoAiAnalyzer
import com.example.data.ai.PhotoAiResult
import com.example.data.ai.PhotoAiState
import com.example.data.local.PreferencesRepository
import com.example.data.local.UserPreferences
import com.example.data.remote.GiftEnvelopeRepository
import com.example.data.remote.ScannedTicketRecord
import com.example.data.remote.SharedAlbumRepository
import com.example.data.remote.SyncedAlbumRecord
import com.example.data.remote.SyncedTicketRecord
import com.example.data.remote.TicketCodeRegistryRepository
import com.example.data.remote.TicketSyncRepository
import com.example.data.remote.UserProfileRepository
import com.example.model.AlbumAccentInk
import com.example.model.AppThemeMode
import com.example.model.ExportFormat
import com.example.model.ScrapbookAlbum
import com.example.model.TicketDraft
import com.example.model.TicketTemplateType
import com.example.ui.security.MemoriesLockHelper
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed class TicketSyncState {
    data object Idle : TicketSyncState()
    data object Syncing : TicketSyncState()
    data class Synced(val count: Int, val lastSyncedAt: Long) : TicketSyncState()
    data class Error(val message: String) : TicketSyncState()
}

class TicketMemoriesViewModel(
    private val repository: TicketRepository,
    private val preferencesRepository: PreferencesRepository,
    private val userProfileRepository: UserProfileRepository,
    private val albumRepository: AlbumRepository? = null,
    private val ticketSyncRepository: TicketSyncRepository? = null,
    private val sharedAlbumRepository: SharedAlbumRepository? = null,
    private val giftEnvelopeRepository: GiftEnvelopeRepository? = null,
    private val ticketCodeRegistryRepository: TicketCodeRegistryRepository? = null,
    private val metadataExtractor: PhotoMetadataExtractor? = null,
    private val photoAiAnalyzer: PhotoAiAnalyzer = PhotoAiAnalyzer(),
    private val onWidgetRefresh: () -> Unit = {}
) : ViewModel() {

    private data class AuthSession(val userId: String?, val displayName: String)

    private val _authSession = MutableStateFlow(AuthSession(userId = null, displayName = ""))

    private val _syncState = MutableStateFlow<TicketSyncState>(TicketSyncState.Idle)
    val syncState: StateFlow<TicketSyncState> = _syncState.asStateFlow()

    val savedTickets: StateFlow<List<TicketDraft>> = repository.tickets
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val archivedTickets: StateFlow<List<TicketDraft>> = repository.archivedTickets
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val recycledTickets: StateFlow<List<TicketDraft>> = repository.recycledTickets
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val albums: StateFlow<List<ScrapbookAlbum>> = (albumRepository?.albums
        ?: kotlinx.coroutines.flow.flowOf(emptyList()))
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _hasAcceptedTerms = MutableStateFlow(preferencesRepository.hasAcceptedTermsSync())
    val hasAcceptedTerms: StateFlow<Boolean> = _hasAcceptedTerms.asStateFlow()

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferences
        .onEach { prefs ->
            if (prefs.hasAcceptedTerms && !_hasAcceptedTerms.value) {
                _hasAcceptedTerms.value = true
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = UserPreferences(
                displayName = "Memory Keeper",
                hasAcceptedTerms = _hasAcceptedTerms.value
            )
        )

    private val _currentDraft = MutableStateFlow(TicketDraft.fromTemplate(TicketTemplateType.CINEMA))
    val currentDraft: StateFlow<TicketDraft> = _currentDraft.asStateFlow()

    private val _editingOriginalDraft = MutableStateFlow<TicketDraft?>(null)
    val isEditingSavedTicket: StateFlow<Boolean> = _currentDraft
        .map { it.id != 0L }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = false
        )

    private val _pendingPhotoPath = MutableStateFlow<String?>(null)
    val pendingPhotoPath: StateFlow<String?> = _pendingPhotoPath.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _photoAiState = MutableStateFlow<PhotoAiState>(PhotoAiState.Idle)
    val photoAiState: StateFlow<PhotoAiState> = _photoAiState.asStateFlow()

    private var lastAnalyzedPhotoPath: String? = null
    private var lastExtractedMetadata: PhotoExifMetadata = PhotoExifMetadata()
    private var lastAiResult: PhotoAiResult? = null
    private var aiJob: Job? = null
    private var applyPendingAiToDraft: Boolean = false

    init {
        viewModelScope.launch {
            purgeExpiredRecycleBinInternal()
        }
        viewModelScope.launch {
            _authSession.collectLatest { session ->
                val uid = session.userId
                if (uid == null) {
                    _syncState.value = TicketSyncState.Idle
                    return@collectLatest
                }
                val prefs = preferences.value
                userProfileRepository.ensureProfileExists(
                    suggestedDisplayName = session.displayName.ifBlank { prefs.displayName },
                    themeMode = prefs.themeMode,
                    defaultExportFormat = prefs.defaultExportFormat
                )
                launch {
                    userProfileRepository.observeProfile(uid)
                        .catch { error ->
                            val firestoreError = generateSequence(error) { it.cause }
                                .filterIsInstance<FirebaseFirestoreException>()
                                .firstOrNull()
                            if (firestoreError == null && error is CancellationException) throw error
                            Log.w("ProfileSync", "Could not observe remote profile", firestoreError ?: error)
                        }
                        .collect { remote ->
                            if (remote != null) {
                                preferencesRepository.updateDisplayName(remote.displayName)
                                AppThemeMode.entries.firstOrNull { it.name == remote.themeMode }?.let {
                                    preferencesRepository.updateThemeMode(it)
                                }
                                ExportFormat.entries.firstOrNull { it.name == remote.defaultExportFormat }?.let {
                                    preferencesRepository.updateDefaultExportFormat(it)
                                }
                            }
                        }
                }
                if (ticketSyncRepository != null) {
                    launch {
                        ticketSyncRepository.observeAlbums(uid)
                            .catch { error ->
                                val firestoreError = generateSequence(error) { it.cause }
                                    .filterIsInstance<FirebaseFirestoreException>()
                                    .firstOrNull()
                                if (firestoreError == null && error is CancellationException) throw error
                                Log.w("AlbumSync", "Could not observe remote albums", firestoreError ?: error)
                            }
                            .collect { remoteAlbums ->
                                mergeRemoteAlbums(remoteAlbums)
                            }
                    }
                    launch {
                        ticketSyncRepository.observeTickets(uid)
                            .catch { error ->
                                val firestoreError = generateSequence(error) { it.cause }
                                    .filterIsInstance<FirebaseFirestoreException>()
                                    .firstOrNull()
                                if (firestoreError == null && error is CancellationException) throw error
                                Log.w("TicketSync", "Could not observe remote tickets", firestoreError ?: error)
                                _syncState.value = TicketSyncState.Error("Cloud sync paused")
                            }
                            .collect { remoteTickets ->
                                mergeRemoteTickets(remoteTickets)
                            }
                    }
                }
            }
        }
    }

    private suspend fun mergeRemoteAlbums(remoteAlbums: List<SyncedAlbumRecord>) {
        val repo = albumRepository ?: return
        for (remote in remoteAlbums) {
            val local = repo.getByRemoteId(remote.remoteId)
            if (local == null) {
                repo.saveAlbum(remote.toNewLocalAlbum())
            } else if (remote.updatedAtMs > local.updatedAt + 1000L) {
                repo.saveAlbum(
                    local.copy(
                        name = remote.name,
                        subtitle = remote.subtitle,
                        accentInk = remote.accentInk,
                        iconKey = remote.iconKey,
                        updatedAt = remote.updatedAtMs
                    )
                )
            }
        }
    }

    private suspend fun mergeRemoteTickets(remoteTickets: List<SyncedTicketRecord>) {
        var changed = false
        for (remote in remoteTickets) {
            val resolvedAlbumId = remote.albumRemoteId?.let { albumRepository?.getByRemoteId(it)?.id }
            val localByRemote = repository.getByRemoteId(remote.remoteId)
            val local = localByRemote ?: repository.getBySerialNumber(remote.serialNumber)
            if (local == null) {
                repository.saveTicket(remote.toNewLocalDraft(resolvedAlbumId = resolvedAlbumId))
                changed = true
            } else if (local.isInRecycleBin) {
                // Keep soft-deleted tickets inside Recycle Bin until restored or expired
                continue
            } else if (remote.updatedAtMs > local.updatedAt + 1000L || local.remoteId.isNullOrBlank()) {
                val merged = local.copy(
                    templateType = remote.templateType,
                    title = remote.title,
                    names = remote.names,
                    location = remote.location,
                    extraDetail = remote.extraDetail,
                    dateText = remote.dateText,
                    timeText = remote.timeText,
                    message = remote.message,
                    backSideNote = remote.backSideNote,
                    serialNumber = remote.serialNumber,
                    fontStyle = remote.fontStyle,
                    textAlign = remote.textAlign,
                    colorTheme = remote.colorTheme,
                    monochrome = remote.monochrome,
                    showBarcode = remote.showBarcode,
                    showQrCode = remote.showQrCode,
                    isFavorite = remote.isFavorite,
                    stamps = remote.stamps,
                    voiceNoteDurationMs = if (local.voiceNotePath != null) local.voiceNoteDurationMs else remote.voiceNoteDurationMs,
                    remoteId = remote.remoteId,
                    lastSyncedAt = System.currentTimeMillis(),
                    updatedAt = maxOf(local.updatedAt, remote.updatedAtMs),
                    albumId = resolvedAlbumId ?: local.albumId,
                    isUpcomingEvent = remote.isUpcomingEvent,
                    eventDateEpochMs = remote.eventDateEpochMs,
                    photoFilter = remote.photoFilter,
                    paperTexture = remote.paperTexture,
                    edgeStyle = remote.edgeStyle,
                    washiConfig = remote.washiConfig,
                    moodTag = remote.moodTag,
                    waxSeal = remote.waxSeal,
                    waxEmblem = remote.waxEmblem,
                    foilBorder = remote.foilBorder,
                    doodlesSerialized = remote.doodlesSerialized
                )
                repository.saveTicket(merged)
                changed = true
            }
        }
        _syncState.value = TicketSyncState.Synced(
            count = remoteTickets.size,
            lastSyncedAt = System.currentTimeMillis()
        )
        if (changed) onWidgetRefresh()
    }

    fun syncNow() {
        val uid = _authSession.value.userId
        val syncRepo = ticketSyncRepository
        if (uid == null || syncRepo == null) {
            _toastMessage.value = "Sign In Required | Sign in with Google to sync your tickets across devices."
            return
        }
        viewModelScope.launch {
            _syncState.value = TicketSyncState.Syncing
            val allLocal = repository.getAllTicketsOnce()
            var pushed = 0
            for (ticket in allLocal) {
                val result = syncRepo.upsertTicket(ticket)
                result.onSuccess { remoteId ->
                    repository.markSynced(ticket.id, remoteId, System.currentTimeMillis())
                    pushed++
                }
            }
            val remoteResult = syncRepo.fetchAllTicketsOnce()
            remoteResult.onSuccess { records ->
                mergeRemoteTickets(records)
                _toastMessage.value = "Cloud Synced | $pushed ticket${if (pushed == 1) "" else "s"} backed up to your Google account."
            }.onFailure { err ->
                _syncState.value = TicketSyncState.Error(err.localizedMessage ?: "Sync failed")
                _toastMessage.value = "Sync Failed | Could not finish syncing right now. Please try again."
            }
        }
    }

    fun onAuthUserChanged(userId: String?, displayName: String) {
        val current = _authSession.value
        if (current.userId != userId || current.displayName != displayName) {
            _authSession.value = AuthSession(userId = userId, displayName = displayName)
        }
    }

    fun startNewFromTemplate(template: TicketTemplateType, usePendingPhoto: Boolean = true) {
        val pendingPhoto = _pendingPhotoPath.value
        val photos = if (usePendingPhoto && pendingPhoto != null) {
            listOf(pendingPhoto)
        } else {
            emptyList()
        }
        _editingOriginalDraft.value = null
        var draft = TicketDraft.fromTemplate(template, photos).copy(message = "")

        if (usePendingPhoto && pendingPhoto != null) {
            val cached = lastAiResult?.takeIf { lastAnalyzedPhotoPath == pendingPhoto }
            if (cached != null) {
                draft = applyAiResultToDraft(draft, cached)
                _photoAiState.value = PhotoAiState.Verified(cached)
                applyPendingAiToDraft = false
            } else {
                // Immediately apply EXIF date/time/location if available while AI runs.
                draft = applyExifHintToDraft(draft, lastExtractedMetadata)
                applyPendingAiToDraft = true
                if (aiJob?.isActive != true && lastAnalyzedPhotoPath != pendingPhoto) {
                    triggerAiVerification(pendingPhoto, lastExtractedMetadata, applyToDraft = true)
                }
            }
        } else {
            applyPendingAiToDraft = false
            _photoAiState.value = PhotoAiState.Idle
        }
        _currentDraft.value = draft
    }

    fun editExistingTicket(ticket: TicketDraft) {
        _pendingPhotoPath.value = ticket.primaryPhotoPath
        _editingOriginalDraft.value = ticket
        _currentDraft.value = ticket
        applyPendingAiToDraft = false
        val photo = ticket.primaryPhotoPath
        val cached = lastAiResult?.takeIf { photo != null && lastAnalyzedPhotoPath == photo }
        _photoAiState.value = if (cached != null) PhotoAiState.Verified(cached) else PhotoAiState.Idle
    }

    fun setPendingPhotoFromUri(uri: Uri, onReady: (String?) -> Unit) {
        viewModelScope.launch {
            val metadata = metadataExtractor?.extract(uri) ?: PhotoExifMetadata()
            val savedPath = repository.persistPhotoUri(uri)
            if (savedPath != null) {
                _pendingPhotoPath.value = savedPath
                lastExtractedMetadata = metadata
                lastAiResult = null
                lastAnalyzedPhotoPath = savedPath
                applyPendingAiToDraft = false
                triggerAiVerification(savedPath, metadata, applyToDraft = false)
            } else {
                _toastMessage.value = "Photo Unsupported | Please choose a JPG, PNG, or WEBP image and try again."
            }
            onReady(savedPath)
        }
    }

    fun setPendingPhotoFromBitmap(bitmap: Bitmap, onReady: (String?) -> Unit) {
        viewModelScope.launch {
            val savedPath = repository.savePhotoFile(bitmap)
            if (savedPath != null) {
                _pendingPhotoPath.value = savedPath
                lastExtractedMetadata = PhotoExifMetadata()
                lastAiResult = null
                lastAnalyzedPhotoPath = savedPath
                applyPendingAiToDraft = false
                triggerAiVerification(savedPath, lastExtractedMetadata, applyToDraft = false)
            } else {
                _toastMessage.value = "Capture Failed | Could not save the captured photo. Please try again."
            }
            onReady(savedPath)
        }
    }

    fun setDraftPhotoFromUri(
        uri: Uri,
        slotIndex: Int = 0,
        runAiVerification: Boolean = true,
        onLoaded: ((String?) -> Unit)? = null
    ) {
        viewModelScope.launch {
            val metadata = if (runAiVerification && preferences.value.useExifLocation) {
                metadataExtractor?.extract(uri) ?: PhotoExifMetadata()
            } else {
                PhotoExifMetadata()
            }
            val savedPath = repository.persistPhotoUri(uri)
            if (savedPath == null) {
                _toastMessage.value = "Photo Unsupported | Unable to load this image due to format or storage error."
                onLoaded?.invoke(null)
                return@launch
            }
            val current = _currentDraft.value
            val updatedList = current.photoPaths.toMutableList()
            if (current.templateType == TicketTemplateType.PHOTO_BOOTH && slotIndex in 0..3) {
                while (updatedList.size <= slotIndex) {
                    updatedList.add(savedPath)
                }
                updatedList[slotIndex] = savedPath
            } else {
                if (updatedList.isEmpty()) updatedList.add(savedPath) else updatedList[0] = savedPath
            }

            if (runAiVerification) {
                _pendingPhotoPath.value = savedPath
                lastExtractedMetadata = metadata
                lastAiResult = null
                lastAnalyzedPhotoPath = savedPath
                applyPendingAiToDraft = true
            }

            val baseDraft = current.copy(
                photoPaths = updatedList,
                photoScale = if (runAiVerification) 1f else current.photoScale,
                photoOffsetX = if (runAiVerification) 0f else current.photoOffsetX,
                photoOffsetY = if (runAiVerification) 0f else current.photoOffsetY
            )
            val updatedDraft = if (runAiVerification) {
                applyExifHintToDraft(baseDraft, metadata)
            } else {
                baseDraft
            }
            _currentDraft.value = updatedDraft
            if (runAiVerification) {
                triggerAiVerification(savedPath, metadata, applyToDraft = true)
            }
            onLoaded?.invoke(savedPath)
        }
    }

    fun setDraftPhotosFromUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val current = _currentDraft.value
            val maxAllowed = current.templateType.maxPhotos
            val trimmed = uris.take(maxAllowed)
            val primaryMetadata = if (preferences.value.useExifLocation) {
                metadataExtractor?.extract(trimmed.first()) ?: PhotoExifMetadata()
            } else {
                PhotoExifMetadata()
            }
            val savedPaths = trimmed.mapNotNull { repository.persistPhotoUri(it) }
            if (savedPaths.isEmpty()) {
                _toastMessage.value = "Photo Unsupported | Unable to load the selected images. Please try again."
                return@launch
            }
            val primaryPath = savedPaths.first()
            _pendingPhotoPath.value = primaryPath
            lastExtractedMetadata = primaryMetadata
            lastAiResult = null
            lastAnalyzedPhotoPath = primaryPath
            applyPendingAiToDraft = true

            val updatedDraft = applyExifHintToDraft(
                current.copy(
                    photoPaths = savedPaths,
                    photoScale = 1f,
                    photoOffsetX = 0f,
                    photoOffsetY = 0f
                ),
                primaryMetadata
            )
            _currentDraft.value = updatedDraft
            triggerAiVerification(primaryPath, primaryMetadata, applyToDraft = true)
        }
    }

    fun retryPhotoVerification() {
        val targetPath = _currentDraft.value.primaryPhotoPath ?: _pendingPhotoPath.value ?: return
        val metadata = if (targetPath == lastAnalyzedPhotoPath) lastExtractedMetadata else PhotoExifMetadata()
        triggerAiVerification(targetPath, metadata, applyToDraft = true)
    }

    private fun triggerAiVerification(
        photoPath: String,
        metadata: PhotoExifMetadata,
        applyToDraft: Boolean
    ) {
        aiJob?.cancel()
        if (!preferences.value.aiPhotoAnalysisEnabled) {
            _photoAiState.value = PhotoAiState.Idle
            return
        }
        lastAnalyzedPhotoPath = photoPath
        if (applyToDraft) applyPendingAiToDraft = true
        _photoAiState.value = PhotoAiState.Analyzing

        aiJob = viewModelScope.launch {
            try {
                val result = photoAiAnalyzer.analyzePhoto(photoPath, metadata)
                if (lastAnalyzedPhotoPath != photoPath) return@launch
                lastAiResult = result
                _photoAiState.value = PhotoAiState.Verified(result)
                if (applyPendingAiToDraft || _currentDraft.value.primaryPhotoPath == photoPath) {
                    _currentDraft.value = applyAiResultToDraft(_currentDraft.value, result)
                    applyPendingAiToDraft = false
                }
            } catch (e: TimeoutCancellationException) {
                Log.e("PhotoAiVerify", "AI photo verification timed out", e)
                if (lastAnalyzedPhotoPath == photoPath) {
                    _photoAiState.value = PhotoAiState.Error("AI verification timed out. Tap retry to analyze again.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("PhotoAiVerify", "AI photo verification failed", e)
                if (lastAnalyzedPhotoPath == photoPath) {
                    _photoAiState.value = PhotoAiState.Error(
                        e.localizedMessage ?: "AI could not verify this photo right now."
                    )
                }
            }
        }
    }

    private fun applyExifHintToDraft(draft: TicketDraft, metadata: PhotoExifMetadata): TicketDraft {
        return draft.copy(
            location = metadata.locationHint?.takeIf { it.isNotBlank() } ?: draft.location,
            dateText = metadata.dateText?.takeIf { it.isNotBlank() } ?: draft.dateText,
            timeText = metadata.timeText?.takeIf { it.isNotBlank() } ?: draft.timeText
        )
    }

    private fun applyAiResultToDraft(draft: TicketDraft, result: PhotoAiResult): TicketDraft {
        return draft.copy(
            title = result.title.ifBlank { draft.title },
            location = result.location.ifBlank { draft.location },
            dateText = result.dateText.ifBlank { draft.dateText },
            timeText = result.timeText.ifBlank { draft.timeText }
        )
    }

    fun updateDraft(transform: (TicketDraft) -> TicketDraft) {
        _currentDraft.value = transform(_currentDraft.value)
    }

    private suspend fun allocateLocallyUniqueCode(
        preferred: String? = null,
        excludingTicketId: Long = 0L,
        extraUsed: MutableSet<String>? = null
    ): String {
        val existingSerials = repository.getAllSerialNumbers()
            .map { it.trim().uppercase(java.util.Locale.US) }
            .toMutableSet()
        if (excludingTicketId != 0L) {
            val current = repository.getTicket(excludingTicketId)?.serialNumber?.trim()?.uppercase(java.util.Locale.US)
            if (current != null) existingSerials.remove(current)
        }
        if (extraUsed != null) existingSerials.addAll(extraUsed)
        val cleanPreferred = preferred?.trim()?.uppercase(java.util.Locale.US)
        if (cleanPreferred != null &&
            TicketDraft.isValidUniqueCode(cleanPreferred) &&
            cleanPreferred !in existingSerials
        ) {
            extraUsed?.add(cleanPreferred)
            return cleanPreferred
        }
        repeat(32) {
            val candidate = TicketDraft.generateUniqueCode()
            if (candidate !in existingSerials) {
                extraUsed?.add(candidate)
                return candidate
            }
        }
        val fallback = TicketDraft.generateUniqueCode()
        extraUsed?.add(fallback)
        return fallback
    }

    fun saveCurrentDraft(onSaved: (Long) -> Unit = {}) {
        if (_isSaving.value) return
        val draft = _currentDraft.value
        val original = _editingOriginalDraft.value
        if (draft.id != 0L && original != null && draft.hasSameContentAs(original)) {
            _toastMessage.value = "No Changes Made | Your ticket details are already saved and up to date."
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            runCatching {
                val uniqueSerial = allocateLocallyUniqueCode(
                    preferred = draft.serialNumber,
                    excludingTicketId = draft.id
                )
                val normalizedDraft = draft.copy(serialNumber = uniqueSerial)
                val id = repository.saveTicket(normalizedDraft)
                val savedDraft = normalizedDraft.copy(id = id)
                _currentDraft.value = savedDraft
                _editingOriginalDraft.value = savedDraft
                onWidgetRefresh()
                pushTicketToCloudAsync(savedDraft)
                _toastMessage.value = if (draft.id != 0L) {
                    "Changes Saved | Updated \"${savedDraft.title}\" in your Memories."
                } else {
                    "Ticket Saved | Added \"${savedDraft.title}\" to your Memories."
                }
                onSaved(id)
            }.onFailure {
                _toastMessage.value = "Save Failed | Could not save your ticket right now. Please retry."
            }
            _isSaving.value = false
        }
    }

    private fun pushTicketToCloudAsync(ticket: TicketDraft) {
        if (preferences.value.keepLocalOnly) return
        val syncRepo = ticketSyncRepository ?: return
        val uid = _authSession.value.userId ?: return
        viewModelScope.launch {
            var ticketToSync = ticket
            val registry = ticketCodeRegistryRepository
            if (registry != null && uid.isNotBlank()) {
                val ownerName = _authSession.value.displayName
                    .ifBlank { preferences.value.displayName }
                    .ifBlank { "Memory Keeper" }
                registry.claimOrUpdateCode(ticketToSync, ownerName).onSuccess { claimedCode ->
                    if (claimedCode != ticketToSync.serialNumber) {
                        ticketToSync = ticketToSync.copy(serialNumber = claimedCode)
                        repository.updateSerialNumber(ticket.id, claimedCode)
                        if (_currentDraft.value.id == ticket.id) {
                            _currentDraft.value = _currentDraft.value.copy(serialNumber = claimedCode)
                        }
                    }
                }
            }
            val albumRemoteId = ticketToSync.albumId?.let { albumRepository?.getById(it)?.remoteId }
            syncRepo.upsertTicket(ticketToSync, albumRemoteId = albumRemoteId).onSuccess { remoteId ->
                repository.markSynced(ticketToSync.id, remoteId, System.currentTimeMillis())
                if (_currentDraft.value.id == ticketToSync.id) {
                    _currentDraft.value = _currentDraft.value.copy(
                        remoteId = remoteId,
                        lastSyncedAt = System.currentTimeMillis()
                    )
                }
            }
        }
    }

    private fun TicketDraft.hasSameContentAs(other: TicketDraft): Boolean {
        return id == other.id &&
            templateType == other.templateType &&
            title == other.title &&
            names == other.names &&
            location == other.location &&
            extraDetail == other.extraDetail &&
            dateText == other.dateText &&
            timeText == other.timeText &&
            message == other.message &&
            backSideNote == other.backSideNote &&
            stamps == other.stamps &&
            serialNumber == other.serialNumber &&
            photoPaths == other.photoPaths &&
            fontStyle == other.fontStyle &&
            textAlign == other.textAlign &&
            colorTheme == other.colorTheme &&
            photoScale == other.photoScale &&
            photoOffsetX == other.photoOffsetX &&
            photoOffsetY == other.photoOffsetY &&
            monochrome == other.monochrome &&
            showBarcode == other.showBarcode &&
            showQrCode == other.showQrCode &&
            voiceNotePath == other.voiceNotePath &&
            voiceNoteDurationMs == other.voiceNoteDurationMs &&
            albumId == other.albumId &&
            isUpcomingEvent == other.isUpcomingEvent &&
            eventDateEpochMs == other.eventDateEpochMs &&
            effectivePhotoFilter == other.effectivePhotoFilter &&
            paperTexture == other.paperTexture &&
            edgeStyle == other.edgeStyle &&
            washiConfig == other.washiConfig &&
            moodTag == other.moodTag &&
            waxSeal == other.waxSeal &&
            waxEmblem == other.waxEmblem &&
            foilBorder == other.foilBorder &&
            doodlesSerialized == other.doodlesSerialized
    }

    fun updateBackSideNote(note: String, persistImmediately: Boolean = false) {
        val current = _currentDraft.value
        val updated = current.copy(backSideNote = note)
        _currentDraft.value = updated
        if (persistImmediately && current.id != 0L) {
            viewModelScope.launch {
                repository.updateBackSideNote(current.id, note)
                _editingOriginalDraft.value = updated
                pushTicketToCloudAsync(updated)
            }
            _toastMessage.value = "Note Saved | Updated the back-side journal note on \"${current.title}\"."
        }
    }

    fun attachVoiceNote(filePath: String, durationMs: Long, persistImmediately: Boolean = false) {
        val current = _currentDraft.value
        val previousPath = current.voiceNotePath
        val updated = current.copy(
            voiceNotePath = filePath,
            voiceNoteDurationMs = durationMs
        )
        _currentDraft.value = updated

        if (persistImmediately && current.id != 0L) {
            viewModelScope.launch {
                repository.updateVoiceNote(current.id, filePath, durationMs)
                _editingOriginalDraft.value = updated
                pushTicketToCloudAsync(updated)
                if (!previousPath.isNullOrBlank() && previousPath != filePath) {
                    repository.deleteVoiceNoteFile(previousPath)
                }
            }
            _toastMessage.value = "Voice Memory Saved | Attached and saved with \"${current.title}\"."
        } else {
            _toastMessage.value = "Voice Memory Attached | Save your ticket to keep this recording."
        }
    }

    fun removeVoiceNote(persistImmediately: Boolean = false) {
        val current = _currentDraft.value
        val previousPath = current.voiceNotePath
        if (previousPath.isNullOrBlank()) return
        val updated = current.copy(
            voiceNotePath = null,
            voiceNoteDurationMs = 0L
        )
        _currentDraft.value = updated

        if (persistImmediately && current.id != 0L) {
            viewModelScope.launch {
                repository.updateVoiceNote(current.id, null, 0L)
                _editingOriginalDraft.value = updated
                pushTicketToCloudAsync(updated)
                repository.deleteVoiceNoteFile(previousPath)
            }
            _toastMessage.value = "Voice Memory Removed | Deleted the recording from \"${current.title}\"."
        } else {
            viewModelScope.launch {
                if (previousPath != _editingOriginalDraft.value?.voiceNotePath) {
                    repository.deleteVoiceNoteFile(previousPath)
                }
            }
            _toastMessage.value = "Voice Memory Removed | Recording detached from this draft."
        }
    }

    fun toggleFavorite(ticket: TicketDraft) {
        viewModelScope.launch {
            val next = !ticket.isFavorite
            repository.setFavorite(ticket.id, next)
            val updated = ticket.copy(isFavorite = next)
            if (_currentDraft.value.id == ticket.id) {
                _currentDraft.value = _currentDraft.value.copy(isFavorite = next)
            }
            onWidgetRefresh()
            pushTicketToCloudAsync(updated)
        }
    }

    private suspend fun purgeExpiredRecycleBinInternal() {
        val expired = repository.purgeExpiredRecycleBin()
        if (_authSession.value.userId != null) {
            expired.forEach { ticket ->
                if (!ticket.remoteId.isNullOrBlank()) {
                    ticketSyncRepository?.deleteTicket(ticket.remoteId)
                }
            }
        }
    }

    fun purgeExpiredRecycleBin() {
        viewModelScope.launch { purgeExpiredRecycleBinInternal() }
    }

    fun deleteTicket(id: Long) {
        viewModelScope.launch {
            repository.moveToRecycleBin(id)
            onWidgetRefresh()
            if (_currentDraft.value.id == id) {
                _editingOriginalDraft.value = null
                _currentDraft.value = _currentDraft.value.copy(id = 0L, isFavorite = false)
            }
            _toastMessage.value = "Moved to Recycle Bin | Kept for 30 days in Profile → Recycle Bin."
        }
    }

    fun deleteTicketsBatch(ids: Set<Long>) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            ids.forEach { id ->
                repository.moveToRecycleBin(id)
                if (_currentDraft.value.id == id) {
                    _editingOriginalDraft.value = null
                    _currentDraft.value = _currentDraft.value.copy(id = 0L, isFavorite = false)
                }
            }
            onWidgetRefresh()
            _toastMessage.value = if (ids.size == 1) {
                "Moved to Recycle Bin | Kept for 30 days in Profile → Recycle Bin."
            } else {
                "Moved to Recycle Bin | ${ids.size} tickets kept for 30 days in Profile → Recycle Bin."
            }
        }
    }

    fun archiveTickets(ids: Set<Long>) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            ids.forEach { id ->
                repository.setArchived(id, archived = true)
            }
            onWidgetRefresh()
            _toastMessage.value = if (ids.size == 1) {
                "Archived | Moved 1 ticket to Profile → Archived Tickets."
            } else {
                "Archived | Moved ${ids.size} tickets to Profile → Archived Tickets."
            }
        }
    }

    fun unarchiveTicket(id: Long) {
        viewModelScope.launch {
            repository.setArchived(id, archived = false)
            onWidgetRefresh()
            _toastMessage.value = "Unarchived | Ticket returned to your Memories rail."
        }
    }

    fun restoreFromRecycleBin(id: Long) {
        viewModelScope.launch {
            repository.restoreTicket(id)
            onWidgetRefresh()
            val restored = repository.getTicket(id)
            if (restored != null) {
                pushTicketToCloudAsync(restored)
            }
            _toastMessage.value = "Ticket Restored | Returned to your saved Memories collection."
        }
    }

    fun permanentlyDeleteTicket(id: Long) {
        viewModelScope.launch {
            val existing = repository.getTicket(id)
            repository.deleteTicket(id)
            onWidgetRefresh()
            if (_authSession.value.userId != null) {
                if (!existing?.remoteId.isNullOrBlank()) {
                    ticketSyncRepository?.deleteTicket(existing!!.remoteId!!)
                }
                existing?.serialNumber?.let { ticketCodeRegistryRepository?.releaseCode(it) }
            }
            _toastMessage.value = "Deleted Forever | Ticket permanently removed."
        }
    }

    fun emptyRecycleBin() {
        viewModelScope.launch {
            val removed = repository.emptyRecycleBin()
            if (_authSession.value.userId != null) {
                removed.forEach { ticket ->
                    if (!ticket.remoteId.isNullOrBlank()) {
                        ticketSyncRepository?.deleteTicket(ticket.remoteId)
                    }
                    ticketCodeRegistryRepository?.releaseCode(ticket.serialNumber)
                }
            }
            _toastMessage.value = "Recycle Bin Emptied | All deleted tickets were permanently removed."
        }
    }

    fun clearAllTickets() {
        viewModelScope.launch {
            repository.clearAll()
            onWidgetRefresh()
            _pendingPhotoPath.value = null
            _editingOriginalDraft.value = null
            if (_currentDraft.value.id != 0L) {
                _currentDraft.value = _currentDraft.value.copy(id = 0L, isFavorite = false)
            }
            _toastMessage.value = "Memories Cleared | All saved tickets were removed from this device."
        }
    }

    fun setMemoriesPin(pin: String) {
        val validationError = MemoriesLockHelper.passwordValidationMessage(pin)
        if (validationError != null) {
            _toastMessage.value = "Weak Password | $validationError"
            return
        }
        val salt = MemoriesLockHelper.generateSalt()
        val hash = MemoriesLockHelper.hashPin(pin, salt)
        viewModelScope.launch {
            preferencesRepository.setMemoriesPin(salt, hash, enableLock = true)
            _toastMessage.value = "App Password Saved | Your Memories lock is now protected with your app password."
        }
    }

    fun updateMemoriesLockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.updateMemoriesLockEnabled(enabled)
            _toastMessage.value = if (enabled) {
                "Privacy Lock Enabled | Memories will require unlocking."
            } else {
                "Privacy Lock Paused | Memories tab is unlocked."
            }
        }
    }

    fun updateMemoriesUseBiometrics(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.updateMemoriesUseBiometrics(enabled) }
    }

    fun clearMemoriesLock() {
        viewModelScope.launch {
            preferencesRepository.clearMemoriesLock()
            _toastMessage.value = "Privacy Lock Removed | PIN and biometric lock were cleared."
        }
    }

    fun updateDisplayName(name: String) {
        val current = preferences.value
        val isSignedIn = _authSession.value.userId != null
        viewModelScope.launch {
            preferencesRepository.updateDisplayName(name)
            if (isSignedIn) {
                userProfileRepository.updateProfilePreferences(name, current.themeMode, current.defaultExportFormat)
            }
        }
    }

    fun updateThemeMode(mode: AppThemeMode) {
        val current = preferences.value
        val isSignedIn = _authSession.value.userId != null
        viewModelScope.launch {
            preferencesRepository.updateThemeMode(mode)
            if (isSignedIn) {
                userProfileRepository.updateProfilePreferences(current.displayName, mode, current.defaultExportFormat)
            }
        }
    }

    fun updateDefaultExportFormat(format: ExportFormat) {
        val current = preferences.value
        val isSignedIn = _authSession.value.userId != null
        viewModelScope.launch {
            preferencesRepository.updateDefaultExportFormat(format)
            if (isSignedIn) {
                userProfileRepository.updateProfilePreferences(current.displayName, current.themeMode, format)
            }
        }
    }

    fun updateKeepLocalOnly(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.updateKeepLocalOnly(enabled) }
    }

    fun updateStripMetadata(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.updateStripMetadata(enabled) }
    }

    fun updateUseExifLocation(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.updateUseExifLocation(enabled) }
    }

    fun updateReadReceiptsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.updateReadReceiptsEnabled(enabled) }
    }

    fun updateAiPhotoAnalysisEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.updateAiPhotoAnalysisEnabled(enabled)
            if (!enabled) {
                aiJob?.cancel()
                _photoAiState.value = PhotoAiState.Idle
            }
        }
    }

    fun exportUserDataJson(
        context: Context,
        userEmail: String?,
        isSignedIn: Boolean,
        onComplete: (File?) -> Unit
    ) {
        viewModelScope.launch {
            val file = withContext(Dispatchers.IO) {
                runCatching {
                    val prefs = preferences.value
                    val stripLocation = prefs.stripMetadataOnExport
                    val personal = PersonalInfoStorage.load(context)
                    val tickets = repository.getAllTicketsOnce()

                    val root = JSONObject().apply {
                        put("exportedAt", SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date()))
                        put("app", "Ticket Memories")
                        put("account", JSONObject().apply {
                            put("displayName", prefs.displayName)
                            put("signedIn", isSignedIn)
                            if (isSignedIn && !userEmail.isNullOrBlank()) put("email", userEmail)
                        })
                        put("personalInformation", JSONObject().apply {
                            put("dateOfBirth", personal.formattedDateOfBirth)
                            put("gender", personal.formattedGender)
                            put("countryRegion", personal.countryDisplayName)
                            put("language", Locale.getDefault().toLanguageTag())
                        })
                        put("privacySettings", JSONObject().apply {
                            put("keepMemoriesOnDevice", prefs.keepLocalOnly)
                            put("stripPhotoLocationOnExport", prefs.stripMetadataOnExport)
                            put("usePhotoExifLocation", prefs.useExifLocation)
                            put("readReceiptsEnabled", prefs.readReceiptsEnabled)
                            put("aiPhotoVerificationEnabled", prefs.aiPhotoAnalysisEnabled)
                            put("soundEffectsEnabled", prefs.soundEffectsEnabled)
                            put("anniversaryRemindersEnabled", prefs.anniversaryRemindersEnabled)
                        })
                        val ticketsArray = JSONArray()
                        tickets.forEach { t ->
                            ticketsArray.put(JSONObject().apply {
                                put("id", t.id)
                                put("serialNumber", t.serialNumber)
                                put("title", t.title)
                                put("names", t.names)
                                put("extraDetail", t.extraDetail)
                                put("templateType", t.templateType.name)
                                put("dateText", t.dateText)
                                put("timeText", t.timeText)
                                if (!stripLocation) {
                                    put("location", t.location)
                                    t.latitude?.let { put("latitude", it) }
                                    t.longitude?.let { put("longitude", it) }
                                }
                                put("message", t.message)
                                put("isFavorite", t.isFavorite)
                                put("isArchived", t.isArchived)
                                put("isInRecycleBin", t.deletedAtEpochMs != null)
                                put("hasVoiceNote", !t.voiceNotePath.isNullOrBlank())
                                put("voiceNoteDurationMs", t.voiceNoteDurationMs)
                            })
                        }
                        put("ticketCount", tickets.size)
                        put("tickets", ticketsArray)
                    }

                    val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
                    val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                    val outFile = File(exportsDir, "ticket_memories_data_$stamp.json")
                    outFile.writeText(root.toString(2))
                    outFile
                }.getOrNull()
            }
            onComplete(file)
        }
    }

    fun acceptTerms() {
        preferencesRepository.markTermsAcceptedSync()
        _hasAcceptedTerms.value = true
        viewModelScope.launch { preferencesRepository.acceptTerms() }
    }

    fun saveAlbum(
        name: String,
        subtitle: String,
        accent: AlbumAccentInk,
        iconKey: String,
        existingId: Long = 0L,
        onSaved: (Long) -> Unit = {}
    ) {
        val repo = albumRepository ?: return
        viewModelScope.launch {
            val existing = if (existingId != 0L) repo.getById(existingId) else null
            val draftAlbum = (existing ?: ScrapbookAlbum(name = name)).copy(
                name = name.trim(),
                subtitle = subtitle.trim(),
                accentInk = accent,
                iconKey = iconKey,
                updatedAt = System.currentTimeMillis()
            )
            val savedId = repo.saveAlbum(draftAlbum)
            val saved = draftAlbum.copy(id = savedId)
            if (_authSession.value.userId != null) {
                ticketSyncRepository?.upsertAlbum(saved)?.onSuccess { remoteId ->
                    repo.markSynced(savedId, remoteId)
                }
            }
            _toastMessage.value = if (existingId != 0L) {
                "Album Updated | Saved changes to \"${saved.name}\"."
            } else {
                "Album Created | Added \"${saved.name}\" to your Memories."
            }
            onSaved(savedId)
        }
    }

    fun deleteAlbum(album: ScrapbookAlbum) {
        val repo = albumRepository ?: return
        viewModelScope.launch {
            repository.clearAlbumFromTickets(album.id)
            repo.deleteAlbum(album.id)
            if (_currentDraft.value.albumId == album.id) {
                _currentDraft.value = _currentDraft.value.copy(albumId = null)
            }
            if (_authSession.value.userId != null && !album.remoteId.isNullOrBlank()) {
                ticketSyncRepository?.deleteAlbum(album.remoteId)
            }
            _toastMessage.value = "Album Removed | Tickets from \"${album.name}\" stayed safe in All Memories."
        }
    }

    fun importTicketsToAlbum(ticketIds: Set<Long>, albumId: Long) {
        if (ticketIds.isEmpty()) return
        viewModelScope.launch {
            val ticketsById = savedTickets.value.associateBy { it.id }
            var count = 0
            ticketIds.forEach { id ->
                repository.updateAlbumId(id, albumId)
                val existing = ticketsById[id]
                if (existing != null) {
                    val updated = existing.copy(albumId = albumId, updatedAt = System.currentTimeMillis())
                    pushTicketToCloudAsync(updated)
                }
                if (_currentDraft.value.id == id) {
                    _currentDraft.value = _currentDraft.value.copy(albumId = albumId)
                }
                count++
            }
            val albumName = albumRepository?.getById(albumId)?.name ?: "album"
            _toastMessage.value = "Imported | Added $count ticket${if (count == 1) "" else "s"} to \"$albumName\"."
        }
    }

    fun moveTicketsToAlbum(ticketIds: Set<Long>, albumId: Long?) {
        if (ticketIds.isEmpty()) return
        viewModelScope.launch {
            val ticketsById = savedTickets.value.associateBy { it.id }
            ticketIds.forEach { id ->
                repository.updateAlbumId(id, albumId)
                val existing = ticketsById[id]
                if (existing != null) {
                    pushTicketToCloudAsync(
                        existing.copy(albumId = albumId, updatedAt = System.currentTimeMillis())
                    )
                }
                if (_currentDraft.value.id == id) {
                    _currentDraft.value = _currentDraft.value.copy(albumId = albumId)
                }
            }
            val destination = albumId?.let { id -> albumRepository?.getById(id)?.name }
            _toastMessage.value = if (destination != null) {
                if (ticketIds.size == 1) {
                    "Moved to Album | Added ticket to \"$destination\"."
                } else {
                    "Moved to Album | Added ${ticketIds.size} tickets to \"$destination\"."
                }
            } else {
                if (ticketIds.size == 1) {
                    "Removed from Album | Ticket kept in All Memories."
                } else {
                    "Removed from Album | ${ticketIds.size} tickets kept in All Memories."
                }
            }
        }
    }

    fun duplicateTickets(ticketIds: Set<Long>) {
        if (ticketIds.isEmpty()) return
        viewModelScope.launch {
            val ticketsById = savedTickets.value.associateBy { it.id }
            val now = System.currentTimeMillis()
            var count = 0
            val usedCodes = mutableSetOf<String>()
            ticketIds.forEach { id ->
                val original = ticketsById[id] ?: repository.getTicket(id) ?: return@forEach
                val baseTitle = original.title.ifBlank { original.templateType.shortName }
                val copyTitle = if (baseTitle.endsWith(" (Copy)")) baseTitle else "$baseTitle (Copy)"
                val uniqueCode = allocateLocallyUniqueCode(extraUsed = usedCodes)
                val duplicate = original.copy(
                    id = 0L,
                    title = copyTitle,
                    serialNumber = uniqueCode,
                    remoteId = null,
                    lastSyncedAt = 0L,
                    createdAt = now + count,
                    updatedAt = now + count,
                    deletedAtEpochMs = null,
                    isArchived = false
                )
                val savedId = repository.saveTicket(duplicate)
                pushTicketToCloudAsync(duplicate.copy(id = savedId))
                count++
            }
            onWidgetRefresh()
            if (count > 0) {
                _toastMessage.value = if (count == 1) {
                    "Duplicated | Created a copy of your ticket."
                } else {
                    "Duplicated | Created copies of $count tickets."
                }
            }
        }
    }

    fun duplicateAlbum(album: ScrapbookAlbum) {
        val repo = albumRepository ?: return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val baseName = album.name.trim()
            val copyName = (if (baseName.endsWith(" (Copy)")) baseName else "$baseName (Copy)").take(40)
            val copyAlbum = ScrapbookAlbum(
                name = copyName,
                subtitle = album.subtitle,
                accentInk = album.accentInk,
                iconKey = album.iconKey,
                createdAt = now,
                updatedAt = now
            )
            val savedId = repo.saveAlbum(copyAlbum)
            val saved = copyAlbum.copy(id = savedId)
            if (_authSession.value.userId != null) {
                ticketSyncRepository?.upsertAlbum(saved)?.onSuccess { remoteId ->
                    repo.markSynced(savedId, remoteId)
                }
            }
            _toastMessage.value = "Album Duplicated | Created \"$copyName\"."
        }
    }

    fun markEventCompleted(ticket: TicketDraft) {
        viewModelScope.launch {
            repository.markEventCompleted(ticket.id)
            val updated = ticket.copy(isUpcomingEvent = false)
            if (_currentDraft.value.id == ticket.id) {
                _currentDraft.value = _currentDraft.value.copy(isUpcomingEvent = false)
            }
            onWidgetRefresh()
            pushTicketToCloudAsync(updated)
            _toastMessage.value = "Memory Sealed | \"${ticket.title}\" is now saved in your main timeline."
        }
    }

    fun updateTicketDoodles(serializedDoodles: String, persistImmediately: Boolean = false) {
        val current = _currentDraft.value
        val updated = current.copy(doodlesSerialized = serializedDoodles)
        _currentDraft.value = updated
        if (persistImmediately && current.id != 0L) {
            viewModelScope.launch {
                repository.updateDoodles(current.id, serializedDoodles)
                _editingOriginalDraft.value = updated
                pushTicketToCloudAsync(updated)
            }
            _toastMessage.value = "Ink Doodle Saved | Added your hand-drawn notes to the ticket back."
        }
    }

    fun cacheTicketCoordinates(ticketId: Long, lat: Double, lon: Double) {
        if (ticketId <= 0L) return
        viewModelScope.launch {
            repository.updateCoordinates(ticketId, lat, lon)
        }
    }

    fun publishSharedAlbum(
        album: ScrapbookAlbum,
        onResult: (ScrapbookAlbum?) -> Unit
    ) {
        val sharedRepo = sharedAlbumRepository
        val localAlbumRepo = albumRepository
        if (sharedRepo == null || localAlbumRepo == null) {
            onResult(null)
            return
        }
        viewModelScope.launch {
            val albumTickets = repository.getAllTicketsOnce().filter { it.albumId == album.id && !it.isInRecycleBin }
            val authorName = preferences.value.displayName.ifBlank { _authSession.value.displayName.ifBlank { "Friend" } }
            val res = sharedRepo.publishAlbum(album, albumTickets, authorName)
            res.onSuccess { (sharedId, inviteCode) ->
                localAlbumRepo.updateSharedMeta(album.id, sharedId, inviteCode, isOwner = true, memberCount = album.memberCount.coerceAtLeast(1))
                val updated = localAlbumRepo.getById(album.id)
                _toastMessage.value = "Album Shared | Invite code $inviteCode is ready for friends."
                onResult(updated)
            }.onFailure { err ->
                _toastMessage.value = "Share Failed | ${err.localizedMessage ?: "Please sign in and try again."}"
                onResult(null)
            }
        }
    }

    fun joinSharedAlbumByCode(
        code: String,
        onResult: (ScrapbookAlbum?) -> Unit
    ) {
        val sharedRepo = sharedAlbumRepository
        val localAlbumRepo = albumRepository
        if (sharedRepo == null || localAlbumRepo == null) {
            onResult(null)
            return
        }
        viewModelScope.launch {
            val res = sharedRepo.joinByCode(code)
            res.onSuccess { joined ->
                val existing = localAlbumRepo.getBySharedAlbumId(joined.sharedAlbumId)
                val localAlbumId = if (existing != null) {
                    localAlbumRepo.updateSharedMeta(
                        id = existing.id,
                        sharedAlbumId = joined.sharedAlbumId,
                        inviteCode = joined.inviteCode,
                        isOwner = joined.isOwner,
                        memberCount = joined.memberCount
                    )
                    existing.id
                } else {
                    localAlbumRepo.saveAlbum(
                        ScrapbookAlbum(
                            name = joined.name,
                            subtitle = joined.subtitle,
                            accentInk = joined.accentInk,
                            iconKey = joined.iconKey,
                            sharedAlbumId = joined.sharedAlbumId,
                            inviteCode = joined.inviteCode,
                            isSharedOwner = joined.isOwner,
                            memberCount = joined.memberCount
                        )
                    )
                }
                var imported = 0
                joined.tickets.forEach { t ->
                    val dup = repository.getBySerialNumber(t.serialNumber)
                    if (dup == null) {
                        repository.saveTicket(t.copy(albumId = localAlbumId))
                        imported++
                    }
                }
                onWidgetRefresh()
                val album = localAlbumRepo.getById(localAlbumId)
                _toastMessage.value = "Joined Album | \"${joined.name}\" synced ($imported new stub${if (imported == 1) "" else "s"})."
                onResult(album)
            }.onFailure { err ->
                _toastMessage.value = "Join Failed | ${err.localizedMessage ?: "Could not find that invite code."}"
                onResult(null)
            }
        }
    }

    fun updateSoundEffectsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.updateSoundEffectsEnabled(enabled) }
    }

    fun updateAnniversaryReminders(enabled: Boolean, hour: Int? = null, minute: Int? = null) {
        viewModelScope.launch { preferencesRepository.updateAnniversaryReminders(enabled, hour, minute) }
    }

    fun publishGiftLink(
        draft: TicketDraft,
        onResult: (String?) -> Unit
    ) {
        val repo = giftEnvelopeRepository
        if (repo == null) {
            _toastMessage.value = "Share Unavailable | Gift link sharing isn't ready right now."
            onResult(null)
            return
        }
        viewModelScope.launch {
            val senderName = preferences.value.displayName
                .ifBlank { _authSession.value.displayName.ifBlank { "A Friend" } }
            val result = repo.publishGift(draft, senderName)
            result.onSuccess { giftId ->
                onResult(GiftEnvelopeRepository.buildDeepLink(giftId))
            }.onFailure { err ->
                _toastMessage.value = "Could Not Create Link | ${err.localizedMessage ?: "Please sign in and try again."}"
                onResult(null)
            }
        }
    }

    fun fetchGiftEnvelope(
        giftId: String,
        onResult: (Pair<String, TicketDraft>?) -> Unit
    ) {
        val repo = giftEnvelopeRepository
        if (repo == null) {
            _toastMessage.value = "Open Failed | Gift link couldn't be loaded right now."
            onResult(null)
            return
        }
        viewModelScope.launch {
            val result = repo.fetchGift(giftId)
            result.onSuccess { pair ->
                onResult(pair)
            }.onFailure { err ->
                _toastMessage.value = "Gift Link Invalid | ${err.localizedMessage ?: "This gift envelope could not be found."}"
                onResult(null)
            }
        }
    }

    fun saveReceivedGiftTicket(
        draft: TicketDraft,
        onSaved: (Long) -> Unit = {}
    ) {
        viewModelScope.launch {
            runCatching {
                val uniqueCode = allocateLocallyUniqueCode()
                val cleanDraft = draft.copy(
                    id = 0L,
                    serialNumber = uniqueCode,
                    remoteId = null,
                    lastSyncedAt = 0L,
                    updatedAt = System.currentTimeMillis(),
                    deletedAtEpochMs = null
                )
                val savedId = repository.saveTicket(cleanDraft)
                val saved = cleanDraft.copy(id = savedId)
                _currentDraft.value = saved
                _editingOriginalDraft.value = saved
                onWidgetRefresh()
                pushTicketToCloudAsync(saved)
                _toastMessage.value = "Gift Saved | Added \"${saved.title}\" to your Memories."
                onSaved(savedId)
            }.onFailure {
                _toastMessage.value = "Save Failed | Could not save this gift ticket right now."
            }
        }
    }

    fun lookupScannedTicket(
        rawCode: String,
        onResult: (ScannedTicketRecord?) -> Unit
    ) {
        val registry = ticketCodeRegistryRepository
        if (registry == null) {
            _toastMessage.value = "Lookup Unavailable | Cloud lookup is not available right now."
            onResult(null)
            return
        }
        viewModelScope.launch {
            registry.lookupCode(rawCode).onSuccess { record ->
                if (record == null) {
                    _toastMessage.value = "No Match Found | No ticket exists for code \"$rawCode\"."
                }
                onResult(record)
            }.onFailure { err ->
                _toastMessage.value = "Lookup Failed | ${err.localizedMessage ?: "Could not check this ticket code."}"
                onResult(null)
            }
        }
    }

    fun saveScannedTicketCopy(
        record: ScannedTicketRecord,
        onSaved: (Long) -> Unit = {}
    ) {
        viewModelScope.launch {
            runCatching {
                val uniqueCode = allocateLocallyUniqueCode()
                val cleanDraft = record.draft.copy(
                    id = 0L,
                    serialNumber = uniqueCode,
                    remoteId = null,
                    lastSyncedAt = 0L,
                    createdAt = System.currentTimeMillis(),
                    updatedAt = System.currentTimeMillis(),
                    deletedAtEpochMs = null,
                    isArchived = false
                )
                val savedId = repository.saveTicket(cleanDraft)
                val saved = cleanDraft.copy(id = savedId)
                _currentDraft.value = saved
                _editingOriginalDraft.value = saved
                onWidgetRefresh()
                pushTicketToCloudAsync(saved)
                _toastMessage.value = "Ticket Saved | Saved a copy with your own unique ID $uniqueCode."
                onSaved(savedId)
            }.onFailure {
                _toastMessage.value = "Save Failed | Could not save this scanned ticket."
            }
        }
    }

    fun showToast(message: String) {
        _toastMessage.value = message
    }

    fun clearToast() {
        _toastMessage.value = null
    }
}
