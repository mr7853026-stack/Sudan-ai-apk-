package com.example.core.notifications

import android.app.job.JobParameters
import android.app.job.JobService
import com.example.core.i18n.stringsFor
import com.example.core.model.NotificationCategory
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Lightweight, battery-efficient Android JobService for daily free message quota reset notifications.
 * Executes inside Android Doze maintenance windows without waking the network radio.
 */
class DailyResetJobService : JobService() {
    override fun onStartJob(params: JobParameters?): Boolean {
        val store = NotificationPreferencesStore(applicationContext)
        val prefs = store.current()
        val uid = store.cachedUserId()

        if (!uid.isNullOrBlank() && prefs.batteryEfficientSchedule && prefs.dailyResetEnabled) {
            val todayUtc = currentUtcDate()
            val lastReset = store.getLastDailyResetDate(uid)
            if (lastReset != todayUtc) {
                val isVip = store.cachedIsVip()
                val language = store.cachedLanguage()
                val strings = stringsFor(language)

                SudanNotificationHelper.showBrandedNotification(
                    context = applicationContext,
                    category = NotificationCategory.DAILY_RESET,
                    title = strings.notifDailyResetTitle,
                    body = if (isVip) strings.notifDailyResetBodyVip else strings.notifDailyResetBodyFree,
                    isVip = isVip,
                    language = language,
                    promoNote = if (isVip) "" else strings.notifFreePromoNote,
                    targetTab = 0,
                    openNotificationsCenter = false
                )
                store.markDailyResetDate(uid, todayUtc)
            }
        }

        jobFinished(params, false)
        return false
    }

    override fun onStopJob(params: JobParameters?): Boolean = false

    private fun currentUtcDate(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date())
    }
}
