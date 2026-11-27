package com.example.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.BuildConfig
import com.example.core.i18n.stringsFor
import com.example.core.model.AppAnnouncement
import com.example.core.model.AppLanguage
import com.example.core.model.AppThemeMode
import com.example.core.model.NotificationCategory
import com.example.core.model.NotificationPreferences
import com.example.core.model.ServiceIntegration
import com.example.core.model.UiState
import com.example.core.model.UserNotification
import com.example.core.model.UserProfile
import com.example.core.notifications.NotificationPreferencesStore
import com.example.core.notifications.SudanNotificationHelper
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class MainViewModel(
    appContext: Context,
    private val firestoreRepo: FirestoreRepository,
    private val currentUserId: String,
    private val firebaseUser: FirebaseUser
) : ViewModel() {

    private val context = appContext.applicationContext
    private val prefsStore = NotificationPreferencesStore(context)

    private val _bootstrapError = MutableStateFlow<String?>(null)
    val bootstrapError: StateFlow<String?> = _bootstrapError.asStateFlow()

    val notificationPrefs: StateFlow<NotificationPreferences> = prefsStore.preferences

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

    val notificationsState: StateFlow<List<UserNotification>> = firestoreRepo.observeNotifications(currentUserId)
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

    val unreadNotificationCount: StateFlow<Int> = notificationsState
        .map { list -> list.count { !it.isRead } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = 0
        )

    private val announcementsFlow: StateFlow<List<AppAnnouncement>> = firestoreRepo.observeAnnouncements()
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
        observeProfileTransitions()
        observeGlobalAnnouncements()
    }

    fun ensureProfile() {
        viewModelScope.launch {
            _bootstrapError.value = null
            firestoreRepo.ensureUserProfileWithOutcome(firebaseUser)
                .onSuccess { outcome ->
                    val profile = outcome.profile
                    val language = AppLanguage.fromCode(profile.language)
                    val isVip = profile.isVip()

                    prefsStore.cacheUserSnapshot(currentUserId, isVip, language)
                    SudanNotificationHelper.ensureNotificationChannels(context, language)
                    SudanNotificationHelper.syncDailyResetSchedule(
                        context,
                        prefsStore.current().batteryEfficientSchedule
                    )

                    // 1. Welcome to Sudan AI (sent once per user account)
                    if (!prefsStore.hasWelcomeSent(currentUserId)) {
                        prefsStore.markWelcomeSent(currentUserId)
                        prefsStore.markDailyResetDate(currentUserId, outcome.currentUtcDate)
                        prefsStore.setLastKnownPlan(currentUserId, profile.plan)
                        dispatchCategoryNotification(
                            profile = profile,
                            category = NotificationCategory.WELCOME,
                            documentId = "welcome_$currentUserId"
                        )
                    } else if (outcome.dailyResetOccurred &&
                        prefsStore.getLastDailyResetDate(currentUserId) != outcome.currentUtcDate
                    ) {
                        // 2. Daily Free Messages Reset (triggered on UTC day rollover)
                        prefsStore.markDailyResetDate(currentUserId, outcome.currentUtcDate)
                        dispatchCategoryNotification(
                            profile = profile,
                            category = NotificationCategory.DAILY_RESET,
                            documentId = "daily_reset_${outcome.currentUtcDate}"
                        )
                    }

                    // 4. New App Update notification when VERSION_CODE advances
                    val lastVersion = prefsStore.getLastNotifiedVersionCode()
                    if (lastVersion != -1 && lastVersion < BuildConfig.VERSION_CODE) {
                        prefsStore.setLastNotifiedVersionCode(BuildConfig.VERSION_CODE)
                        dispatchCategoryNotification(
                            profile = profile,
                            category = NotificationCategory.APP_UPDATE,
                            documentId = "app_update_v${BuildConfig.VERSION_CODE}"
                        )
                    } else if (lastVersion == -1) {
                        prefsStore.setLastNotifiedVersionCode(BuildConfig.VERSION_CODE)
                    }
                }
                .onFailure { err ->
                    _bootstrapError.value = err.localizedMessage ?: "Unable to sync user profile."
                }
        }
    }

    private fun observeProfileTransitions() {
        viewModelScope.launch {
            userProfileState.collect { state ->
                val profile = (state as? UiState.Success)?.data ?: return@collect
                val language = AppLanguage.fromCode(profile.language)
                val isVip = profile.isVip()

                prefsStore.cacheUserSnapshot(currentUserId, isVip, language)

                // 3. VIP Activation Confirmation when plan upgrades from free -> pro / enterprise
                val prevPlan = prefsStore.getLastKnownPlan(currentUserId)
                if (prevPlan != null && prevPlan == "free" && isVip) {
                    val today = currentUtcDateString()
                    dispatchCategoryNotification(
                        profile = profile,
                        category = NotificationCategory.VIP_ACTIVATION,
                        documentId = "vip_${profile.plan}_$today"
                    )
                }
                prefsStore.setLastKnownPlan(currentUserId, profile.plan)
            }
        }
    }

    private fun observeGlobalAnnouncements() {
        viewModelScope.launch {
            announcementsFlow.collect { announcements ->
                val profile = (userProfileState.value as? UiState.Success)?.data ?: return@collect
                val language = AppLanguage.fromCode(profile.language)
                val isVip = profile.isVip()

                announcements.forEach { ann ->
                    if (ann.announcementId.isNotBlank() && !prefsStore.isAnnouncementSeen(ann.announcementId)) {
                        prefsStore.markAnnouncementSeen(ann.announcementId)
                        val category = NotificationCategory.fromKey(ann.category)
                        val title = if (language == AppLanguage.AR) ann.titleAr else ann.titleEn
                        val body = if (language == AppLanguage.AR) ann.bodyAr else ann.bodyEn
                        val safePromo = if (isVip) "" else ann.promoNote

                        if (prefsStore.current().isCategoryEnabled(category)) {
                            firestoreRepo.createUserNotification(
                                userId = currentUserId,
                                category = category,
                                title = title,
                                body = body,
                                promoNote = safePromo,
                                isVipAdFree = isVip,
                                targetTab = category.defaultTargetTab,
                                documentId = "ann_${ann.announcementId}"
                            )
                            SudanNotificationHelper.showBrandedNotification(
                                context = context,
                                category = category,
                                title = title,
                                body = body,
                                isVip = isVip,
                                language = language,
                                promoNote = safePromo,
                                targetTab = category.defaultTargetTab,
                                openNotificationsCenter = true
                            )
                        }
                    }
                }
            }
        }
    }

    fun notifyAiAssistantImageReady(prompt: String) {
        val profile = (userProfileState.value as? UiState.Success)?.data ?: return
        val language = AppLanguage.fromCode(profile.language)
        val strings = stringsFor(language)
        val preview = prompt.trim().take(60)
        val body = "${strings.notifAssistantImageDoneBody} ($preview)"

        viewModelScope.launch {
            dispatchCustomNotification(
                profile = profile,
                category = NotificationCategory.AI_ASSISTANT,
                title = strings.notifAssistantImageDoneTitle,
                body = body,
                targetTab = 1,
                openNotifications = false
            )
        }
    }

    fun triggerSampleNotification(category: NotificationCategory) {
        val profile = (userProfileState.value as? UiState.Success)?.data ?: UserProfile(userId = currentUserId)
        viewModelScope.launch {
            dispatchCategoryNotification(
                profile = profile,
                category = category,
                documentId = null,
                openNotifications = true
            )
        }
    }

    private suspend fun dispatchCategoryNotification(
        profile: UserProfile,
        category: NotificationCategory,
        documentId: String?,
        openNotifications: Boolean = true
    ) {
        val language = AppLanguage.fromCode(profile.language)
        val strings = stringsFor(language)
        val isVip = profile.isVip() || category == NotificationCategory.VIP_ACTIVATION

        val (title, body) = when (category) {
            NotificationCategory.WELCOME ->
                strings.notifWelcomeTitle to strings.notifWelcomeBody
            NotificationCategory.DAILY_RESET ->
                strings.notifDailyResetTitle to if (isVip) strings.notifDailyResetBodyVip else strings.notifDailyResetBodyFree
            NotificationCategory.VIP_ACTIVATION ->
                strings.notifVipTitle to strings.notifVipBody
            NotificationCategory.APP_UPDATE ->
                strings.notifUpdateTitle to strings.notifUpdateBody
            NotificationCategory.AI_ASSISTANT ->
                strings.notifAssistantAlertTitle to strings.notifAssistantAlertBody
        }

        val promo = if (isVip) "" else strings.notifFreePromoNote
        dispatchCustomNotification(
            profile = profile,
            category = category,
            title = title,
            body = body,
            promoNote = promo,
            isVipOverride = isVip,
            targetTab = category.defaultTargetTab,
            openNotifications = openNotifications,
            documentId = documentId
        )
    }

    private suspend fun dispatchCustomNotification(
        profile: UserProfile,
        category: NotificationCategory,
        title: String,
        body: String,
        promoNote: String = "",
        isVipOverride: Boolean? = null,
        targetTab: Int = category.defaultTargetTab,
        openNotifications: Boolean = true,
        documentId: String? = null
    ) {
        if (!prefsStore.current().isCategoryEnabled(category)) return
        val language = AppLanguage.fromCode(profile.language)
        val isVip = isVipOverride ?: profile.isVip()
        val effectivePromo = if (isVip) "" else promoNote

        firestoreRepo.createUserNotification(
            userId = currentUserId,
            category = category,
            title = title,
            body = body,
            promoNote = effectivePromo,
            isVipAdFree = isVip,
            targetTab = targetTab,
            documentId = documentId
        )
        SudanNotificationHelper.showBrandedNotification(
            context = context,
            category = category,
            title = title,
            body = body,
            isVip = isVip,
            language = language,
            promoNote = effectivePromo,
            targetTab = targetTab,
            openNotificationsCenter = openNotifications
        )
    }

    fun setNotificationCategoryEnabled(category: NotificationCategory, enabled: Boolean) {
        prefsStore.setCategoryEnabled(category, enabled)
    }

    fun setBatteryScheduleEnabled(enabled: Boolean) {
        prefsStore.setBatteryEfficientSchedule(enabled)
        SudanNotificationHelper.syncDailyResetSchedule(context, enabled)
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            firestoreRepo.markNotificationRead(currentUserId, notificationId)
        }
    }

    fun markAllNotificationsRead() {
        val unreadIds = notificationsState.value.filter { !it.isRead }.map { it.id }
        if (unreadIds.isEmpty()) return
        viewModelScope.launch {
            firestoreRepo.markAllNotificationsRead(currentUserId, unreadIds)
        }
    }

    fun deleteNotification(notificationId: String) {
        viewModelScope.launch {
            firestoreRepo.deleteNotification(currentUserId, notificationId)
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

    fun redeemVipCode(
        rawCode: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            firestoreRepo.redeemVipActivationCode(currentUserId, rawCode)
                .onSuccess {
                    onSuccess()
                }
                .onFailure { err ->
                    val msg = err.message ?: "Unable to activate VIP code."
                    onError(msg)
                }
        }
    }

    fun grantRewardedBonusMessages(
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            firestoreRepo.grantRewardedBonusMessages(currentUserId)
                .onSuccess { onSuccess() }
                .onFailure { err ->
                    onError(err.localizedMessage ?: "Could not apply ad reward.")
                }
        }
    }

    private fun currentUtcDateString(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date())
    }

    companion object {
        fun provideFactory(
            appContext: Context,
            firestoreRepo: FirestoreRepository,
            currentUserId: String,
            firebaseUser: FirebaseUser
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                MainViewModel(appContext, firestoreRepo, currentUserId, firebaseUser)
            }
        }
    }
}
