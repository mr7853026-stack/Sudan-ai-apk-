package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.model.AppLanguage
import com.example.core.model.AppThemeMode
import com.example.core.model.ServiceIntegration
import com.example.core.model.UiState
import com.example.core.model.UserProfile
import com.example.data.repository.FirestoreRepository
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(
    private val firestoreRepo: FirestoreRepository,
    private val currentUserId: String,
    private val firebaseUser: FirebaseUser
) : ViewModel() {

    private val _bootstrapError = MutableStateFlow<String?>(null)
    val bootstrapError: StateFlow<String?> = _bootstrapError.asStateFlow()

    val userProfileState: StateFlow<UiState<UserProfile>> = firestoreRepo.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile>> { profile ->
            if (profile != null) UiState.Success(profile) else UiState.Loading
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error((firestoreError ?: error).localizedMessage ?: "Failed to load profile"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val integrationsState: StateFlow<List<ServiceIntegration>> = firestoreRepo.observeServiceIntegrations()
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

    init {
        ensureProfile()
    }

    fun ensureProfile() {
        viewModelScope.launch {
            _bootstrapError.value = null
            firestoreRepo.ensureUserProfile(firebaseUser).onFailure { err ->
                _bootstrapError.value = err.localizedMessage ?: "Unable to sync user profile."
            }
        }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            firestoreRepo.updatePreferences(currentUserId, language = language)
        }
    }

    fun setThemeMode(themeMode: AppThemeMode) {
        viewModelScope.launch {
            firestoreRepo.updatePreferences(currentUserId, themeMode = themeMode)
        }
    }

    companion object {
        fun provideFactory(
            firestoreRepo: FirestoreRepository,
            currentUserId: String,
            firebaseUser: FirebaseUser
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                MainViewModel(firestoreRepo, currentUserId, firebaseUser)
            }
        }
    }
}
