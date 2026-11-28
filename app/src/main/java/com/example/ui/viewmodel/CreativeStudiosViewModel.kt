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
import com.example.data.repository.AiRepository
import com.example.data.repository.FirestoreRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

import kotlinx.coroutines.withTimeoutOrNull
import java.io.File

private const val TAG = "CreativeStudiosVM"

class CreativeStudiosViewModel(
    private val aiRepo: AiRepository,
    private val firestoreRepo: FirestoreRepository?,
    private val currentUserId: String,
    private val cacheDir: File? = null
) : ViewModel() {

    private val _codeState = MutableStateFlow<UiState<String>>(UiState.Idle)
    val codeState: StateFlow<UiState<String>> = _codeState.asStateFlow()

    private val _videoState = MutableStateFlow<UiState<String>>(UiState.Idle)
    val videoState: StateFlow<UiState<String>> = _videoState.asStateFlow()

    private val _videoGenerationState = MutableStateFlow<UiState<File>>(UiState.Idle)
    val videoGenerationState: StateFlow<UiState<File>> = _videoGenerationState.asStateFlow()

    private val _videoStatusNote = MutableStateFlow<String?>(null)
    val videoStatusNote: StateFlow<String?> = _videoStatusNote.asStateFlow()

    private val _videoReferenceBitmap = MutableStateFlow<Bitmap?>(null)
    val videoReferenceBitmap: StateFlow<Bitmap?> = _videoReferenceBitmap.asStateFlow()

    private val _musicState = MutableStateFlow<UiState<String>>(UiState.Idle)
    val musicState: StateFlow<UiState<String>> = _musicState.asStateFlow()

    val creationsHistory: StateFlow<List<StudioCreation>> =
        (firestoreRepo?.observeCreations(currentUserId) ?: emptyFlow())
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

    fun setVideoReferenceBitmap(bitmap: Bitmap?) {
        _videoReferenceBitmap.value = bitmap
    }

    fun runCodeAssistant(
        action: String,
        languageStack: String,
        input: String,
        useAdvancedModel: Boolean,
        uiLangCode: String
    ) {
        val cleanInput = input.trim()
        if (cleanInput.isEmpty()) return

        viewModelScope.launch {
            _codeState.value = UiState.Loading
            try {
                val langNote = if (uiLangCode == "ar") {
                    "Explain clearly in Arabic while keeping all code identifiers and syntax in standard code blocks."
                } else {
                    "Respond clearly in English with production-ready code blocks."
                }
                val prompt = """
                    $langNote
                    Role: Sudan AI Programming Assistant.
                    Task: $action
                    Target Language / Stack: $languageStack
                    Input / Specification:
                    $cleanInput
                """.trimIndent()

                val reply = aiRepo.generateSingleReply(prompt, useAdvancedModel = useAdvancedModel)
                _codeState.value = UiState.Success(reply)
                firestoreRepo?.recordUsageIncrement(currentUserId, isImageRequest = false)
                firestoreRepo?.saveStudioCreation(
                    userId = currentUserId,
                    studioType = "code",
                    title = "$action • $languageStack",
                    prompt = cleanInput,
                    outputText = reply,
                    style = languageStack,
                    status = "completed"
                )
            } catch (e: TimeoutCancellationException) {
                _codeState.value = UiState.Error("Request timed out after 60 seconds.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Code assistant failed", e)
                _codeState.value = UiState.Error(e.localizedMessage ?: "Code assistant failed.")
            }
        }
    }

    fun generateHuggingFaceVideo(prompt: String) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty()) return

        viewModelScope.launch {
            _videoGenerationState.value = UiState.Loading
            _videoStatusNote.value = null
            try {
                val baseDir = cacheDir ?: File(System.getProperty("java.io.tmpdir") ?: "/tmp")
                val videoDir = File(baseDir, "sudan_ai_videos").apply { mkdirs() }
                val outputFile = File(videoDir, "wan21_${System.currentTimeMillis()}.mp4")
                val generatedFile = aiRepo.generateHuggingFaceVideo(
                    prompt = cleanPrompt,
                    outputFile = outputFile,
                    onStatus = { statusText -> _videoStatusNote.value = statusText }
                )
                _videoGenerationState.value = UiState.Success(generatedFile)
                _videoStatusNote.value = null
                withTimeoutOrNull(4_000L) {
                    firestoreRepo?.recordUsageIncrement(currentUserId, isImageRequest = false)
                    firestoreRepo?.saveStudioCreation(
                        userId = currentUserId,
                        studioType = "video",
                        title = cleanPrompt.take(80),
                        prompt = cleanPrompt,
                        outputText = "MP4 generated via Wan-AI/Wan2.1-T2V-1.3B (${generatedFile.length() / 1024} KB)",
                        style = "Wan-AI/Wan2.1-T2V-1.3B",
                        status = "completed"
                    )
                }
            } catch (e: TimeoutCancellationException) {
                _videoStatusNote.value = null
                _videoGenerationState.value = UiState.Error("انتهت مهلة توليد الفيديو عبر Hugging Face (180 ثانية).")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Hugging Face video generation failed", e)
                _videoStatusNote.value = null
                _videoGenerationState.value = UiState.Error(
                    e.localizedMessage ?: "فشل إنشاء الفيديو عبر Hugging Face."
                )
            }
        }
    }

    fun generateVideoStoryboard(
        prompt: String,
        mode: String,
        uiLangCode: String
    ) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty()) return

        val ref = _videoReferenceBitmap.value
        viewModelScope.launch {
            _videoState.value = UiState.Loading
            try {
                val result = aiRepo.generateVideoStoryboard(
                    prompt = cleanPrompt,
                    mode = mode,
                    referenceBitmap = ref,
                    languageCode = uiLangCode
                )
                _videoState.value = UiState.Success(result)
                withTimeoutOrNull(4_000L) {
                    firestoreRepo?.recordUsageIncrement(currentUserId, isImageRequest = false)
                    firestoreRepo?.saveStudioCreation(
                        userId = currentUserId,
                        studioType = "video",
                        title = cleanPrompt.take(80),
                        prompt = cleanPrompt,
                        outputText = result,
                        style = mode,
                        status = "completed"
                    )
                }
            } catch (e: TimeoutCancellationException) {
                _videoState.value = UiState.Error("Storyboard generation timed out.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Video storyboard failed", e)
                _videoState.value = UiState.Error(e.localizedMessage ?: "Storyboard generation failed.")
            }
        }
    }

    fun generateMusicLyricsAndPrompt(
        prompt: String,
        style: String,
        uiLangCode: String
    ) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty()) return

        viewModelScope.launch {
            _musicState.value = UiState.Loading
            try {
                val result = aiRepo.generateMusicLyricsAndPrompt(
                    prompt = cleanPrompt,
                    style = style,
                    languageCode = uiLangCode
                )
                _musicState.value = UiState.Success(result)
                firestoreRepo?.recordUsageIncrement(currentUserId, isImageRequest = false)
                firestoreRepo?.saveStudioCreation(
                    userId = currentUserId,
                    studioType = "music",
                    title = cleanPrompt.take(80),
                    prompt = cleanPrompt,
                    outputText = result,
                    style = style,
                    status = "completed"
                )
            } catch (e: TimeoutCancellationException) {
                _musicState.value = UiState.Error("Music generation timed out.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Music generation failed", e)
                _musicState.value = UiState.Error(e.localizedMessage ?: "Music generation failed.")
            }
        }
    }

    companion object {
        fun provideFactory(
            aiRepo: AiRepository,
            firestoreRepo: FirestoreRepository,
            currentUserId: String,
            cacheDir: File? = null
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                CreativeStudiosViewModel(aiRepo, firestoreRepo, currentUserId, cacheDir)
            }
        }
    }
}
