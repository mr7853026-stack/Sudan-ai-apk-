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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private const val TAG = "ChatViewModel"
private const val LOCAL_SESSION_PREFIX = "local_"
private const val FIRESTORE_WRITE_TIMEOUT_MS = 4_000L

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

    private val _localFallbackMessages = MutableStateFlow<Map<String, List<ChatMessage>>>(emptyMap())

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
    private val remoteMessagesFlow: Flow<UiState<List<ChatMessage>>> = _activeSessionId
        .flatMapLatest { sessionId ->
            if (sessionId.isNullOrBlank() || sessionId.startsWith(LOCAL_SESSION_PREFIX)) {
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

    val messagesState: StateFlow<UiState<List<ChatMessage>>> = combine(
        remoteMessagesFlow,
        _activeSessionId,
        _localFallbackMessages
    ) { remoteState, sessionId, localMap ->
        val localForSession = if (sessionId.isNullOrBlank()) {
            emptyList()
        } else {
            localMap[sessionId].orEmpty()
        }
        when (remoteState) {
            is UiState.Success -> UiState.Success(remoteState.data + localForSession)
            is UiState.Error -> if (localForSession.isNotEmpty()) UiState.Success(localForSession) else remoteState
            UiState.Loading -> if (localForSession.isNotEmpty()) UiState.Success(localForSession) else UiState.Loading
            UiState.Idle -> UiState.Idle
        }
    }.stateIn(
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
        _localFallbackMessages.update { it - sessionId }
        if (sessionId.startsWith(LOCAL_SESSION_PREFIX)) {
            if (_activeSessionId.value == sessionId) {
                _activeSessionId.value = null
            }
            return
        }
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

        val currentMessages = (messagesState.value as? UiState.Success)?.data
            .orEmpty()
            .filter { it.sender == "user" || it.sender == "model" }
        val mode = _selectedMode.value
        val advanced = _useAdvancedModel.value
        val modelId = if (aiRepo.hasCustomApiKey()) {
            AiRepository.REST_FLASH_MODEL
        } else if (advanced) {
            "gemini-4-argon"
        } else {
            "gemini-3.8-flash"
        }

        viewModelScope.launch {
            _isStreaming.value = true
            _streamingText.value = ""
            _errorMessage.value = null

            var activeId = _activeSessionId.value
            try {
                if (activeId.isNullOrBlank()) {
                    val title = trimmed.ifBlank { file?.first ?: "Image Analysis" }.take(48)
                    val remoteId = try {
                        withTimeoutOrNull(FIRESTORE_WRITE_TIMEOUT_MS) {
                            firestoreRepo.createSession(currentUserId, title, mode).getOrNull()
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w(TAG, "Firestore createSession unavailable; using local session", e)
                        null
                    }
                    activeId = (remoteId ?: "$LOCAL_SESSION_PREFIX${System.currentTimeMillis()}").also {
                        _activeSessionId.value = it
                    }
                }

                val resolvedSessionId = activeId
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

                val savedUserToFirestore = if (!resolvedSessionId.startsWith(LOCAL_SESSION_PREFIX)) {
                    try {
                        withTimeoutOrNull(FIRESTORE_WRITE_TIMEOUT_MS) {
                            firestoreRepo.addChatMessage(
                                userId = currentUserId,
                                sessionId = resolvedSessionId,
                                sender = "user",
                                text = displayUserText,
                                hasImage = bitmap != null,
                                attachmentName = file?.first,
                                newSessionTitleIfFirst = if (currentMessages.isEmpty()) displayUserText.take(48) else null,
                                mode = mode
                            ).isSuccess
                        } ?: false
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w(TAG, "Firestore user message write failed; showing locally", e)
                        false
                    }
                } else {
                    false
                }

                if (!savedUserToFirestore) {
                    appendLocalMessage(
                        resolvedSessionId,
                        ChatMessage(
                            id = "local_user_${System.nanoTime()}",
                            userId = currentUserId,
                            sessionId = resolvedSessionId,
                            sender = "user",
                            text = displayUserText,
                            hasImage = bitmap != null,
                            attachmentName = file?.first
                        )
                    )
                }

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

                val savedReplyToFirestore = if (!resolvedSessionId.startsWith(LOCAL_SESSION_PREFIX)) {
                    try {
                        withTimeoutOrNull(FIRESTORE_WRITE_TIMEOUT_MS) {
                            firestoreRepo.addChatMessage(
                                userId = currentUserId,
                                sessionId = resolvedSessionId,
                                sender = "model",
                                text = finalReply,
                                hasImage = false,
                                modelUsed = modelId
                            ).isSuccess
                        } ?: false
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w(TAG, "Firestore model reply write failed; showing locally", e)
                        false
                    }
                } else {
                    false
                }

                if (!savedReplyToFirestore) {
                    appendLocalMessage(
                        resolvedSessionId,
                        ChatMessage(
                            id = "local_model_${System.nanoTime()}",
                            userId = currentUserId,
                            sessionId = resolvedSessionId,
                            sender = "model",
                            text = finalReply,
                            hasImage = false,
                            modelUsed = modelId
                        )
                    )
                }

                runCatching {
                    withTimeoutOrNull(FIRESTORE_WRITE_TIMEOUT_MS) {
                        firestoreRepo.recordUsageIncrement(currentUserId, isImageRequest = false)
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Chat request timed out", e)
                val realError = e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Request timed out while contacting Gemini API. Please check your connection and retry."
                _errorMessage.value = realError
                val errSessionId = activeId ?: "$LOCAL_SESSION_PREFIX${System.currentTimeMillis()}".also {
                    _activeSessionId.value = it
                }
                appendLocalMessage(
                    errSessionId,
                    ChatMessage(
                        id = "local_err_${System.nanoTime()}",
                        userId = currentUserId,
                        sessionId = errSessionId,
                        sender = "error",
                        text = realError,
                        modelUsed = modelId
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chat request failed", e)
                val realError = e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: e.message?.takeIf { it.isNotBlank() }
                    ?: e::class.java.simpleName
                _errorMessage.value = realError
                val errSessionId = activeId ?: "$LOCAL_SESSION_PREFIX${System.currentTimeMillis()}".also {
                    _activeSessionId.value = it
                }
                appendLocalMessage(
                    errSessionId,
                    ChatMessage(
                        id = "local_err_${System.nanoTime()}",
                        userId = currentUserId,
                        sessionId = errSessionId,
                        sender = "error",
                        text = realError,
                        modelUsed = modelId
                    )
                )
            } finally {
                _isStreaming.value = false
                _streamingText.value = ""
            }
        }
    }

    private fun appendLocalMessage(sessionId: String, message: ChatMessage) {
        _localFallbackMessages.update { current ->
            val updatedList = current[sessionId].orEmpty() + message
            current + (sessionId to updatedList)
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
