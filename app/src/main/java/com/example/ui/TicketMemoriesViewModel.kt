package com.example.ui

import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.TicketRepository
import com.example.data.local.PreferencesRepository
import com.example.data.local.UserPreferences
import com.example.data.remote.UserProfileRepository
import com.example.model.AppThemeMode
import com.example.model.ExportFormat
import com.example.model.TicketDraft
import com.example.model.TicketTemplateType
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TicketMemoriesViewModel(
    private val repository: TicketRepository,
    private val preferencesRepository: PreferencesRepository,
    private val userProfileRepository: UserProfileRepository
) : ViewModel() {

    private data class AuthSession(val userId: String?, val displayName: String)

    private val _authSession = MutableStateFlow(AuthSession(userId = null, displayName = ""))

    val savedTickets: StateFlow<List<TicketDraft>> = repository.tickets
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferences
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = UserPreferences(displayName = "Memory Keeper")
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
        _currentDraft.value = TicketDraft.fromTemplate(template, photos)
    }

    fun editExistingTicket(ticket: TicketDraft) {
        _pendingPhotoPath.value = ticket.primaryPhotoPath
        _editingOriginalDraft.value = ticket
        _currentDraft.value = ticket
    }

    fun setPendingPhotoFromUri(uri: Uri, onReady: (String?) -> Unit) {
        viewModelScope.launch {
            val savedPath = repository.persistPhotoUri(uri)
            if (savedPath != null) {
                _pendingPhotoPath.value = savedPath
            } else {
                _toastMessage.value = "Could not load that image format. Try JPG, PNG, or WEBP."
            }
            onReady(savedPath)
        }
    }

    fun setPendingPhotoFromBitmap(bitmap: Bitmap, onReady: (String?) -> Unit) {
        viewModelScope.launch {
            val savedPath = repository.savePhotoFile(bitmap)
            if (savedPath != null) {
                _pendingPhotoPath.value = savedPath
            } else {
                _toastMessage.value = "Could not save captured photo. Please retry."
            }
            onReady(savedPath)
        }
    }

    fun setDraftPhotoFromUri(uri: Uri, slotIndex: Int = 0) {
        viewModelScope.launch {
            val savedPath = repository.persistPhotoUri(uri)
            if (savedPath == null) {
                _toastMessage.value = "Unsupported image or storage error."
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
            _pendingPhotoPath.value = savedPath
            _currentDraft.value = current.copy(
                photoPaths = updatedList,
                photoScale = 1f,
                photoOffsetX = 0f,
                photoOffsetY = 0f
            )
        }
    }

    fun updateDraft(transform: (TicketDraft) -> TicketDraft) {
        _currentDraft.value = transform(_currentDraft.value)
    }

    fun saveCurrentDraft(onSaved: (Long) -> Unit = {}) {
        if (_isSaving.value) return
        val draft = _currentDraft.value
        val original = _editingOriginalDraft.value
        if (draft.id != 0L && original != null && draft.hasSameContentAs(original)) {
            _toastMessage.value = "No changes made — your ticket is already up to date."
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
                    "Changes saved to your memory."
                } else {
                    "One more memory, forever saved."
                }
                onSaved(id)
            }.onFailure {
                _toastMessage.value = "Could not save your ticket right now."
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
            showQrCode == other.showQrCode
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
            _toastMessage.value = "Ticket removed from your box."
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
            _toastMessage.value = "All saved memories cleared."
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

    fun showToast(message: String) {
        _toastMessage.value = message
    }

    fun clearToast() {
        _toastMessage.value = null
    }
}
