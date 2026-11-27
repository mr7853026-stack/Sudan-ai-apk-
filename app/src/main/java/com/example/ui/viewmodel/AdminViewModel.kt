package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.model.NotificationCategory
import com.example.core.model.ServiceIntegration
import com.example.core.model.SubscriptionPlan
import com.example.core.model.UiState
import com.example.core.model.UserProfile
import com.example.data.repository.FirestoreRepository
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

class AdminViewModel(
    private val firestoreRepo: FirestoreRepository
) : ViewModel() {

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    val usersState: StateFlow<UiState<List<UserProfile>>> = firestoreRepo.observeAllUsersAdmin()
        .map<List<UserProfile>, UiState<List<UserProfile>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error((firestoreError ?: error).localizedMessage ?: "Admin access error"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val integrationsState: StateFlow<UiState<List<ServiceIntegration>>> = firestoreRepo.observeServiceIntegrations()
        .map<List<ServiceIntegration>, UiState<List<ServiceIntegration>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error((firestoreError ?: error).localizedMessage ?: "Failed to load integrations"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    fun clearMessage() {
        _actionMessage.value = null
    }

    fun updateUserPlanAndStatus(
        targetUserId: String,
        plan: SubscriptionPlan,
        accountStatus: String
    ) {
        viewModelScope.launch {
            firestoreRepo.adminUpdateUserPlanAndStatus(targetUserId, plan, accountStatus)
                .onFailure { err ->
                    _actionMessage.value = err.localizedMessage ?: "Failed to update user."
                }
        }
    }

    fun updateIntegration(
        serviceKey: String,
        connected: Boolean,
        enabled: Boolean,
        endpointNote: String
    ) {
        viewModelScope.launch {
            firestoreRepo.adminUpdateServiceIntegration(serviceKey, connected, enabled, endpointNote)
                .onFailure { err ->
                    _actionMessage.value = err.localizedMessage ?: "Failed to update service."
                }
        }
    }

    fun publishAnnouncement(
        category: NotificationCategory,
        titleEn: String,
        titleAr: String,
        bodyEn: String,
        bodyAr: String,
        versionTag: String,
        promoNote: String,
        successMessage: String
    ) {
        viewModelScope.launch {
            firestoreRepo.adminPublishAnnouncement(
                category = category,
                titleEn = titleEn,
                titleAr = titleAr,
                bodyEn = bodyEn,
                bodyAr = bodyAr,
                versionTag = versionTag,
                promoNote = promoNote
            ).onSuccess {
                _actionMessage.value = successMessage
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to publish announcement."
            }
        }
    }

    companion object {
        fun provideFactory(firestoreRepo: FirestoreRepository): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { AdminViewModel(firestoreRepo) }
            }
    }
}
