package com.example.core.model

import androidx.annotation.Keep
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
    FREE("free", 25L, 5L),
    PRO("pro", 250L, 40L),
    ENTERPRISE("enterprise", 2000L, 250L);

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
    val dailyChatLimit: Long = 25L,
    val dailyImageLimit: Long = 5L,
    val totalRequests: Long = 0L,
    val lastUsageDate: String = "",
    val language: String = "ar",
    val themeMode: String = "dark",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun isAdminUser(): Boolean =
        role == "admin" || email.equals("mr7853026@gmail.com", ignoreCase = true)

    fun isSuspended(): Boolean = accountStatus == "suspended"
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

sealed interface UiState<out T> {
    data object Idle : UiState<Nothing>
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
