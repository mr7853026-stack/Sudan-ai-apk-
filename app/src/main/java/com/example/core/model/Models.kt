package com.example.core.model

import androidx.annotation.Keep
import com.example.core.config.Constants
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AppLanguage(val code: String) {
    AR("ar"),
    EN("en");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: AR
    }
}

enum class AppThemeMode(val value: String) {
    DARK("dark"),
    LIGHT("light");

    companion object {
        fun fromValue(value: String?): AppThemeMode =
            entries.firstOrNull { it.value == value } ?: DARK
    }
}

enum class SubscriptionPlan(
    val key: String,
    val dailyChatLimit: Long,
    val dailyImageLimit: Long
) {
    FREE("free", Constants.FREE_DAILY_CHAT_LIMIT, Constants.FREE_DAILY_IMAGE_LIMIT),
    PRO("pro", Constants.VIP_DAILY_CHAT_LIMIT, Constants.VIP_DAILY_IMAGE_LIMIT),
    ENTERPRISE("enterprise", Constants.VIP_DAILY_CHAT_LIMIT, 250L);

    companion object {
        fun fromKey(key: String?): SubscriptionPlan =
            entries.firstOrNull { it.key == key } ?: FREE
    }
}

enum class ChatMode(val key: String) {
    CHAT("chat"),
    CODE("code"),
    REASONING("reasoning"),
    TRANSLATE("translate");

    companion object {
        fun fromKey(key: String?): ChatMode =
            entries.firstOrNull { it.key == key } ?: CHAT
    }
}

enum class NotificationCategory(
    val key: String,
    val channelId: String,
    val defaultTargetTab: Int
) {
    WELCOME("welcome", "sudan_ai_welcome", 0),
    DAILY_RESET("daily_reset", "sudan_ai_daily_reset", 0),
    VIP_ACTIVATION("vip_activation", "sudan_ai_vip", 4),
    APP_UPDATE("app_update", "sudan_ai_updates", 4),
    AI_ASSISTANT("ai_assistant", "sudan_ai_assistant", 1);

    companion object {
        fun fromKey(key: String?): NotificationCategory =
            entries.firstOrNull { it.key == key } ?: AI_ASSISTANT
    }
}

data class NotificationPreferences(
    val welcomeEnabled: Boolean = true,
    val dailyResetEnabled: Boolean = true,
    val vipActivationEnabled: Boolean = true,
    val appUpdatesEnabled: Boolean = true,
    val aiAssistantEnabled: Boolean = true,
    val batteryEfficientSchedule: Boolean = true
) {
    fun isCategoryEnabled(category: NotificationCategory): Boolean = when (category) {
        NotificationCategory.WELCOME -> welcomeEnabled
        NotificationCategory.DAILY_RESET -> dailyResetEnabled
        NotificationCategory.VIP_ACTIVATION -> vipActivationEnabled
        NotificationCategory.APP_UPDATE -> appUpdatesEnabled
        NotificationCategory.AI_ASSISTANT -> aiAssistantEnabled
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val photoUrl: String? = null,
    val plan: String = "free",
    val role: String = "user",
    val accountStatus: String = "active",
    val dailyChatCount: Long = 0L,
    val dailyImageCount: Long = 0L,
    val dailyChatLimit: Long = Constants.FREE_DAILY_CHAT_LIMIT,
    val dailyImageLimit: Long = Constants.FREE_DAILY_IMAGE_LIMIT,
    val bonusChatMessages: Long = 0L,
    val vipActivationCode: String? = null,
    val totalRequests: Long = 0L,
    val lastUsageDate: String = "",
    val language: String = "ar",
    val themeMode: String = "dark",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun isAdminUser(): Boolean =
        role == "admin" || email.equals("mr7853026@gmail.com", ignoreCase = true)

    fun isVip(): Boolean = plan == "pro" || plan == "enterprise"

    fun isSuspended(): Boolean = accountStatus == "suspended"

    fun effectiveDailyChatLimit(): Long =
        if (isVip()) Long.MAX_VALUE else dailyChatLimit + bonusChatMessages

    fun remainingDailyChats(): Long =
        if (isVip()) Long.MAX_VALUE else (effectiveDailyChatLimit() - dailyChatCount).coerceAtLeast(0L)
}

@Keep
@IgnoreExtraProperties
data class ChatSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val mode: String = "chat",
    val lastMessagePreview: String = "",
    val messageCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sessionId: String = "",
    val sender: String = "user",
    val text: String = "",
    val hasImage: Boolean = false,
    val attachmentName: String? = null,
    val modelUsed: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudioCreation(
    @DocumentId val id: String = "",
    val userId: String = "",
    val studioType: String = "image",
    val title: String = "",
    val prompt: String = "",
    val outputText: String = "",
    val style: String = "",
    val status: String = "completed",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ServiceIntegration(
    @DocumentId val id: String = "",
    val serviceKey: String = "",
    val displayNameEn: String = "",
    val displayNameAr: String = "",
    val provider: String = "",
    val connected: Boolean = false,
    val enabled: Boolean = true,
    val endpointNote: String = "",
    val updatedBy: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = "ai_assistant",
    val title: String = "",
    val body: String = "",
    val promoNote: String = "",
    val isVipAdFree: Boolean = false,
    val isRead: Boolean = false,
    val targetTab: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppAnnouncement(
    @DocumentId val id: String = "",
    val announcementId: String = "",
    val category: String = "app_update",
    val titleEn: String = "",
    val titleAr: String = "",
    val bodyEn: String = "",
    val bodyAr: String = "",
    val versionTag: String = "",
    val promoNote: String = "",
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Idle : UiState<Nothing>
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
