package com.example.ui.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.model.ChatMessage
import com.example.core.model.ChatMode
import com.example.core.model.ChatSession
import com.example.core.model.UiState
import com.example.core.model.UserProfile
import com.example.data.repository.AiRepository
import com.example.data.repository.FirestoreRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "ChatViewModel"

class ChatViewModel(
    private val aiRepo: AiRepository,
    private val firestoreRepo: FirestoreRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _activeSessionId = MutableStateFlow<String?>(null)
    val activeSessionId: StateFlow<String?> = _activeSessionId.asStateFlow()

    private val _selectedMode = MutableStateFlow(ChatMode.CHAT)
    val selectedMode: StateFlow<ChatMode> = _selectedMode.asStateFlow()

    private val _useAdvancedModel = MutableStateFlow(false)
    val useAdvancedModel: StateFlow<Boolean> = _useAdvancedModel.asStateFlow()

    private val _isStreaming = MutableStateFlow(false)
    val isStreaming: StateFlow<Boolean> = _isStreaming.asStateFlow()

    private val _streamingText = MutableStateFlow("")
    val streamingText: StateFlow<String> = _streamingText.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _attachedBitmap = MutableStateFlow<Bitmap?>(null)
    val attachedBitmap: StateFlow<Bitmap?> = _attachedBitmap.asStateFlow()

    private val _attachedFile = MutableStateFlow<Pair<String, String>?>(null)
    val attachedFile: StateFlow<Pair<String, String>?> = _attachedFile.asStateFlow()

    private val _showVipUpgradeDialog = MutableStateFlow(false)
    val showVipUpgradeDialog: StateFlow<Boolean> = _showVipUpgradeDialog.asStateFlow()

    val sessionsState: StateFlow<UiState<List<ChatSession>>> = firestoreRepo.observeSessions(currentUserId)
        .map<List<ChatSession>, UiState<List<ChatSession>>> { sessions ->
            if (_activeSessionId.value == null && sessions.isNotEmpty()) {
                _activeSessionId.value = sessions.first().id
            }
            UiState.Success(sessions)
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error((firestoreError ?: error).localizedMessage ?: "Failed to load sessions"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val messagesState: StateFlow<UiState<List<ChatMessage>>> = _activeSessionId
        .flatMapLatest { sessionId ->
            if (sessionId.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                firestoreRepo.observeMessages(currentUserId, sessionId)
                    .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        emit(UiState.Error((firestoreError ?: error).localizedMessage ?: "Failed to load messages"))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    fun selectMode(mode: ChatMode) {
        _selectedMode.value = mode
    }

    fun toggleAdvancedModel(enabled: Boolean) {
        _useAdvancedModel.value = enabled
    }

    fun selectSession(sessionId: String) {
        _activeSessionId.value = sessionId
        _errorMessage.value = null
    }

    fun startNewSession() {
        _activeSessionId.value = null
        _errorMessage.value = null
        _streamingText.value = ""
    }

    fun attachBitmap(bitmap: Bitmap?) {
        _attachedBitmap.value = bitmap
    }

    fun attachFile(name: String, content: String) {
        _attachedFile.value = name to content
    }

    fun clearAttachments() {
        _attachedBitmap.value = null
        _attachedFile.value = null
    }

    fun clearError() {
        _errorMessage.value = null
    }

    fun openVipUpgradeDialog() {
        _showVipUpgradeDialog.value = true
    }

    fun dismissVipUpgradeDialog() {
        _showVipUpgradeDialog.value = false
    }

    fun deleteSession(sessionId: String) {
        viewModelScope.launch {
            firestoreRepo.deleteSession(currentUserId, sessionId).onSuccess {
                if (_activeSessionId.value == sessionId) {
                    _activeSessionId.value = null
                }
            }.onFailure { err ->
                _errorMessage.value = err.localizedMessage ?: "Could not delete chat."
            }
        }
    }

    fun sendMessage(
        prompt: String,
        userProfile: UserProfile?,
        quotaExceededMessage: String
    ) {
        val trimmed = prompt.trim()
        val bitmap = _attachedBitmap.value
        val file = _attachedFile.value
        if (trimmed.isEmpty() && bitmap == null && file == null) return
        if (_isStreaming.value) return

        if (userProfile != null &&
            !userProfile.isVip() &&
            userProfile.dailyChatCount >= userProfile.effectiveDailyChatLimit()
        ) {
            _errorMessage.value = quotaExceededMessage
            _showVipUpgradeDialog.value = true
            return
        }

        val currentMessages = (messagesState.value as? UiState.Success)?.data.orEmpty()
        val mode = _selectedMode.value
        val advanced = _useAdvancedModel.value
        val modelId = if (advanced) "gemini-4-argon" else "gemini-3.8-flash"

        viewModelScope.launch {
            _isStreaming.value = true
            _streamingText.value = ""
            _errorMessage.value = null

            try {
                val isNewSession = _activeSessionId.value.isNullOrBlank()
                val sessionId = if (isNewSession) {
                    val title = trimmed.ifBlank { file?.first ?: "Image Analysis" }.take(48)
                    val created = firestoreRepo.createSession(currentUserId, title, mode)
                    created.getOrThrow().also { _activeSessionId.value = it }
                } else {
                    _activeSessionId.value!!
                }

                val displayUserText = buildString {
                    if (trimmed.isNotEmpty()) append(trimmed)
                    if (file != null) {
                        if (isNotEmpty()) append("\n")
                        append("[File: ${file.first}]")
                    }
                    if (bitmap != null && trimmed.isEmpty()) {
                        append("[Image attached]")
                    }
                }

                firestoreRepo.addChatMessage(
                    userId = currentUserId,
                    sessionId = sessionId,
                    sender = "user",
                    text = displayUserText,
                    hasImage = bitmap != null,
                    attachmentName = file?.first,
                    newSessionTitleIfFirst = if (currentMessages.isEmpty()) displayUserText.take(48) else null,
                    mode = mode
                ).getOrThrow()

                clearAttachments()

                var finalReply = ""
                aiRepo.streamChatReply(
                    history = currentMessages,
                    userPrompt = trimmed.ifBlank { "Analyze the attached content." },
                    mode = mode,
                    attachedBitmap = bitmap,
                    attachedFileName = file?.first,
                    attachedFileText = file?.second,
                    useAdvancedModel = advanced
                ).collect { partial ->
                    finalReply = partial
                    _streamingText.value = partial
                }

                firestoreRepo.addChatMessage(
                    userId = currentUserId,
                    sessionId = sessionId,
                    sender = "model",
                    text = finalReply,
                    hasImage = false,
                    modelUsed = modelId
                )
                firestoreRepo.recordUsageIncrement(currentUserId, isImageRequest = false)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Chat streaming timed out", e)
                _errorMessage.value = "Request timed out after 60 seconds. Please retry."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chat streaming failed", e)
                _errorMessage.value = e.localizedMessage ?: "AI generation failed."
            } finally {
                _isStreaming.value = false
                _streamingText.value = ""
            }
        }
    }

    companion object {
        fun provideFactory(
            aiRepo: AiRepository,
            firestoreRepo: FirestoreRepository,
            currentUserId: String
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                ChatViewModel(aiRepo, firestoreRepo, currentUserId)
            }
        }
    }
}
