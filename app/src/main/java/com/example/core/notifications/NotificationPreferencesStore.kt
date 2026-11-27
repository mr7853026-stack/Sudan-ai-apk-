package com.example.core.notifications

import android.content.Context
import android.content.SharedPreferences
import com.example.core.model.AppLanguage
import com.example.core.model.NotificationCategory
import com.example.core.model.NotificationPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class NotificationPreferencesStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _preferences = MutableStateFlow(readPreferences())
    val preferences: StateFlow<NotificationPreferences> = _preferences.asStateFlow()

    private fun readPreferences(): NotificationPreferences = NotificationPreferences(
        welcomeEnabled = prefs.getBoolean(KEY_WELCOME, true),
        dailyResetEnabled = prefs.getBoolean(KEY_DAILY_RESET, true),
        vipActivationEnabled = prefs.getBoolean(KEY_VIP, true),
        appUpdatesEnabled = prefs.getBoolean(KEY_UPDATES, true),
        aiAssistantEnabled = prefs.getBoolean(KEY_ASSISTANT, true),
        batteryEfficientSchedule = prefs.getBoolean(KEY_BATTERY_SCHEDULE, true)
    )

    fun current(): NotificationPreferences = _preferences.value

    fun setCategoryEnabled(category: NotificationCategory, enabled: Boolean) {
        val key = when (category) {
            NotificationCategory.WELCOME -> KEY_WELCOME
            NotificationCategory.DAILY_RESET -> KEY_DAILY_RESET
            NotificationCategory.VIP_ACTIVATION -> KEY_VIP
            NotificationCategory.APP_UPDATE -> KEY_UPDATES
            NotificationCategory.AI_ASSISTANT -> KEY_ASSISTANT
        }
        prefs.edit().putBoolean(key, enabled).apply()
        _preferences.value = readPreferences()
    }

    fun setBatteryEfficientSchedule(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BATTERY_SCHEDULE, enabled).apply()
        _preferences.value = readPreferences()
    }

    fun cacheUserSnapshot(userId: String, isVip: Boolean, language: AppLanguage) {
        prefs.edit()
            .putString(KEY_CACHED_UID, userId)
            .putBoolean(KEY_CACHED_IS_VIP, isVip)
            .putString(KEY_CACHED_LANG, language.code)
            .apply()
    }

    fun cachedUserId(): String? = prefs.getString(KEY_CACHED_UID, null)

    fun cachedIsVip(): Boolean = prefs.getBoolean(KEY_CACHED_IS_VIP, false)

    fun cachedLanguage(): AppLanguage = AppLanguage.fromCode(prefs.getString(KEY_CACHED_LANG, AppLanguage.AR.code))

    fun hasWelcomeSent(userId: String): Boolean = prefs.getBoolean("welcome_sent_$userId", false)

    fun markWelcomeSent(userId: String) {
        prefs.edit().putBoolean("welcome_sent_$userId", true).apply()
    }

    fun getLastKnownPlan(userId: String): String? = prefs.getString("last_plan_$userId", null)

    fun setLastKnownPlan(userId: String, plan: String) {
        prefs.edit().putString("last_plan_$userId", plan).apply()
    }

    fun getLastDailyResetDate(userId: String): String? =
        prefs.getString("last_daily_reset_$userId", null)

    fun markDailyResetDate(userId: String, utcDate: String) {
        prefs.edit().putString("last_daily_reset_$userId", utcDate).apply()
    }

    fun getLastNotifiedVersionCode(): Int = prefs.getInt(KEY_LAST_VERSION_CODE, -1)

    fun setLastNotifiedVersionCode(versionCode: Int) {
        prefs.edit().putInt(KEY_LAST_VERSION_CODE, versionCode).apply()
    }

    fun isAnnouncementSeen(announcementId: String): Boolean {
        val seen = prefs.getStringSet(KEY_SEEN_ANNOUNCEMENTS, emptySet()).orEmpty()
        return seen.contains(announcementId)
    }

    fun markAnnouncementSeen(announcementId: String) {
        val next = prefs.getStringSet(KEY_SEEN_ANNOUNCEMENTS, emptySet()).orEmpty().toMutableSet()
        next.add(announcementId)
        prefs.edit().putStringSet(KEY_SEEN_ANNOUNCEMENTS, next).apply()
    }

    companion object {
        private const val PREFS_NAME = "sudan_ai_notif_prefs"
        private const val KEY_WELCOME = "cat_welcome"
        private const val KEY_DAILY_RESET = "cat_daily_reset"
        private const val KEY_VIP = "cat_vip"
        private const val KEY_UPDATES = "cat_updates"
        private const val KEY_ASSISTANT = "cat_assistant"
        private const val KEY_BATTERY_SCHEDULE = "battery_schedule"
        private const val KEY_CACHED_UID = "cached_uid"
        private const val KEY_CACHED_IS_VIP = "cached_is_vip"
        private const val KEY_CACHED_LANG = "cached_lang"
        private const val KEY_LAST_VERSION_CODE = "last_version_code"
        private const val KEY_SEEN_ANNOUNCEMENTS = "seen_announcements"
    }
}
