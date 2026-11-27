package com.example.ui.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.model.StudioCreation
import com.example.core.model.UiState
import com.example.core.model.UserProfile
import com.example.data.repository.AiRepository
import com.example.data.repository.FirestoreRepository
import com.example.data.repository.ImageAspectOption
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "ImageStudioVM"

class ImageStudioViewModel(
    private val aiRepo: AiRepository,
    private val firestoreRepo: FirestoreRepository,
    private val currentUserId: String,
    private val onImageGenerated: (String) -> Unit = {}
) : ViewModel() {

    private val _uiState = MutableStateFlow<UiState<Bitmap>>(UiState.Idle)
    val uiState: StateFlow<UiState<Bitmap>> = _uiState.asStateFlow()

    private val _referenceBitmap = MutableStateFlow<Bitmap?>(null)
    val referenceBitmap: StateFlow<Bitmap?> = _referenceBitmap.asStateFlow()

    val imageHistory: StateFlow<List<StudioCreation>> = firestoreRepo.observeCreations(currentUserId)
        .map { list -> list.filter { it.studioType == "image" } }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    fun setReferenceBitmap(bitmap: Bitmap?) {
        _referenceBitmap.value = bitmap
    }

    fun generateImage(
        prompt: String,
        style: String,
        aspectOption: ImageAspectOption,
        userProfile: UserProfile?,
        quotaExceededMessage: String
    ) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty()) return

        if (userProfile != null && userProfile.dailyImageCount >= userProfile.dailyImageLimit) {
            _uiState.value = UiState.Error(quotaExceededMessage)
            return
        }

        val ref = _referenceBitmap.value
        viewModelScope.launch {
            _uiState.value = UiState.Loading
            try {
                val bitmap = aiRepo.generateOrEditImage(
                    prompt = cleanPrompt,
                    style = style,
                    aspectOption = aspectOption,
                    referenceBitmap = ref
                )
                _uiState.value = UiState.Success(bitmap)
                firestoreRepo.recordUsageIncrement(currentUserId, isImageRequest = true)
                firestoreRepo.saveStudioCreation(
                    userId = currentUserId,
                    studioType = "image",
                    title = cleanPrompt.take(80),
                    prompt = cleanPrompt,
                    outputText = "Generated ${aspectOption.label} (${bitmap.width}x${bitmap.height})",
                    style = style,
                    status = "completed"
                )
                onImageGenerated(cleanPrompt)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Image generation timed out", e)
                _uiState.value = UiState.Error("Image generation timed out after 60 seconds.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Image generation failed", e)
                _uiState.value = UiState.Error(e.localizedMessage ?: "Image generation failed.")
            }
        }
    }

    companion object {
        fun provideFactory(
            aiRepo: AiRepository,
            firestoreRepo: FirestoreRepository,
            currentUserId: String,
            onImageGenerated: (String) -> Unit = {}
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                ImageStudioViewModel(aiRepo, firestoreRepo, currentUserId, onImageGenerated)
            }
        }
    }
}
