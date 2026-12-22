package com.example.ui

import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.PhotoExifMetadata
import com.example.data.PhotoMetadataExtractor
import com.example.data.TicketRepository
import com.example.data.ai.PhotoAiAnalyzer
import com.example.data.ai.PhotoAiResult
import com.example.data.ai.PhotoAiState
import com.example.data.local.PreferencesRepository
import com.example.data.local.UserPreferences
import com.example.data.remote.UserProfileRepository
import com.example.model.AppThemeMode
import com.example.model.ExportFormat
import com.example.model.TicketDraft
import com.example.model.TicketTemplateType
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

class TicketMemoriesViewModel(
    private val repository: TicketRepository,
    private val preferencesRepository: PreferencesRepository,
    private val userProfileRepository: UserProfileRepository,
    private val metadataExtractor: PhotoMetadataExtractor? = null,
    private val photoAiAnalyzer: PhotoAiAnalyzer = PhotoAiAnalyzer()
) : ViewModel() {

    private data class AuthSession(val userId: String?, val displayName: String)

    private val _authSession = MutableStateFlow(AuthSession(userId = null, displayName = ""))

    val savedTickets: StateFlow<List<TicketDraft>> = repository.tickets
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
            _authSession.collectLatest { session ->
                val uid = session.userId ?: return@collectLatest
                val prefs = preferences.value
                userProfileRepository.ensureProfileExists(
                    suggestedDisplayName = session.displayName.ifBlank { prefs.displayName },
                    themeMode = prefs.themeMode,
                    defaultExportFormat = prefs.defaultExportFormat
                )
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
            val metadata = if (runAiVerification) {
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
            val primaryMetadata = metadataExtractor?.extract(trimmed.first()) ?: PhotoExifMetadata()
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
                val id = repository.saveTicket(draft)
                val savedDraft = draft.copy(id = id)
                _currentDraft.value = savedDraft
                _editingOriginalDraft.value = savedDraft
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
            voiceNoteDurationMs == other.voiceNoteDurationMs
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
            if (_currentDraft.value.id == ticket.id) {
                _currentDraft.value = _currentDraft.value.copy(isFavorite = next)
            }
        }
    }

    fun deleteTicket(id: Long) {
        viewModelScope.launch {
            repository.deleteTicket(id)
            if (_currentDraft.value.id == id) {
                _editingOriginalDraft.value = null
                _currentDraft.value = _currentDraft.value.copy(id = 0L, isFavorite = false)
            }
            _toastMessage.value = "Ticket Deleted | Removed from your saved Memories collection."
        }
    }

    fun clearAllTickets() {
        viewModelScope.launch {
            repository.clearAll()
            _pendingPhotoPath.value = null
            _editingOriginalDraft.value = null
            if (_currentDraft.value.id != 0L) {
                _currentDraft.value = _currentDraft.value.copy(id = 0L, isFavorite = false)
            }
            _toastMessage.value = "Memories Cleared | All saved tickets were removed from this device."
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

    fun acceptTerms() {
        preferencesRepository.markTermsAcceptedSync()
        _hasAcceptedTerms.value = true
        viewModelScope.launch { preferencesRepository.acceptTerms() }
    }

    fun showToast(message: String) {
        _toastMessage.value = message
    }

    fun clearToast() {
        _toastMessage.value = null
    }
}
