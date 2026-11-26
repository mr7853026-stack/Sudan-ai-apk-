package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.repository.AiRepository
import com.example.data.repository.FirestoreRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val TAG = "VoiceAssistantVM"

enum class VoiceSessionPhase {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING,
    ERROR
}

class VoiceAssistantViewModel(
    private val aiRepo: AiRepository,
    private val firestoreRepo: FirestoreRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _phase = MutableStateFlow(VoiceSessionPhase.IDLE)
    val phase: StateFlow<VoiceSessionPhase> = _phase.asStateFlow()

    private val _spokenTranscript = MutableStateFlow("")
    val spokenTranscript: StateFlow<String> = _spokenTranscript.asStateFlow()

    private val _aiResponse = MutableStateFlow("")
    val aiResponse: StateFlow<String> = _aiResponse.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    fun onListeningStarted() {
        _errorMessage.value = null
        _phase.value = VoiceSessionPhase.LISTENING
    }

    fun onListeningError(message: String) {
        _errorMessage.value = message
        _phase.value = VoiceSessionPhase.ERROR
    }

    fun onSpeakingFinished() {
        if (_phase.value == VoiceSessionPhase.SPEAKING) {
            _phase.value = VoiceSessionPhase.IDLE
        }
    }

    fun resetToIdle() {
        _phase.value = VoiceSessionPhase.IDLE
    }

    fun processVoiceTranscript(
        transcript: String,
        voiceLangTag: String,
        onSpeakResponse: (String) -> Unit
    ) {
        val clean = transcript.trim()
        if (clean.isEmpty()) {
            _phase.value = VoiceSessionPhase.IDLE
            return
        }
        _spokenTranscript.value = clean
        _phase.value = VoiceSessionPhase.THINKING
        _errorMessage.value = null

        viewModelScope.launch {
            try {
                val langHint = if (voiceLangTag.startsWith("ar")) {
                    "Respond concisely and conversationally in natural Arabic suitable for voice playback (avoid markdown symbols like asterisks or backticks)."
                } else {
                    "Respond concisely and conversationally in natural English suitable for voice playback (avoid markdown symbols)."
                }
                val reply = aiRepo.generateSingleReply("$langHint\nUser said: $clean")
                _aiResponse.value = reply
                _phase.value = VoiceSessionPhase.SPEAKING
                firestoreRepo.recordUsageIncrement(currentUserId, isImageRequest = false)
                onSpeakResponse(reply)
            } catch (e: TimeoutCancellationException) {
                _errorMessage.value = "Voice request timed out."
                _phase.value = VoiceSessionPhase.ERROR
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Voice AI call failed", e)
                _errorMessage.value = e.localizedMessage ?: "Voice assistant failed."
                _phase.value = VoiceSessionPhase.ERROR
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
                VoiceAssistantViewModel(aiRepo, firestoreRepo, currentUserId)
            }
        }
    }
}
