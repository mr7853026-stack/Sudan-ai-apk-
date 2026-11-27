package com.example.core.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.core.i18n.stringsFor
import com.example.core.model.AppLanguage
import com.example.core.model.NotificationCategory
import java.util.concurrent.TimeUnit

object SudanNotificationHelper {
    const val EXTRA_OPEN_NOTIFICATIONS = "extra_open_notifications"
    const val EXTRA_TARGET_TAB = "extra_target_tab"
    const val EXTRA_NOTIFICATION_CATEGORY = "extra_notification_category"

    private const val JOB_ID_DAILY_RESET = 9024
    private const val BRAND_EMERALD_INT = 0xFF00C853.toInt()

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun ensureNotificationChannels(context: Context, language: AppLanguage = AppLanguage.AR) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val strings = stringsFor(language)

        val channels = listOf(
            NotificationChannel(
                NotificationCategory.WELCOME.channelId,
                strings.notifCatWelcome,
                NotificationManager.IMPORTANCE_DEFAULT
            ),
            NotificationChannel(
                NotificationCategory.DAILY_RESET.channelId,
                strings.notifCatDailyReset,
                NotificationManager.IMPORTANCE_LOW
            ),
            NotificationChannel(
                NotificationCategory.VIP_ACTIVATION.channelId,
                strings.notifCatVip,
                NotificationManager.IMPORTANCE_HIGH
            ),
            NotificationChannel(
                NotificationCategory.APP_UPDATE.channelId,
                strings.notifCatUpdate,
                NotificationManager.IMPORTANCE_DEFAULT
            ),
            NotificationChannel(
                NotificationCategory.AI_ASSISTANT.channelId,
                strings.notifCatAssistant,
                NotificationManager.IMPORTANCE_DEFAULT
            )
        ).onEach { channel ->
            channel.enableLights(true)
            channel.lightColor = BRAND_EMERALD_INT
            channel.setShowBadge(true)
            channel.description = "Sudan AI • ${channel.name}"
        }

        manager.createNotificationChannels(channels)
    }

    fun showBrandedNotification(
        context: Context,
        category: NotificationCategory,
        title: String,
        body: String,
        isVip: Boolean,
        language: AppLanguage,
        promoNote: String = "",
        targetTab: Int = category.defaultTargetTab,
        openNotificationsCenter: Boolean = false
    ) {
        if (!hasNotificationPermission(context)) return

        val store = NotificationPreferencesStore(context)
        if (!store.current().isCategoryEnabled(category)) return

        ensureNotificationChannels(context, language)

        val strings = stringsFor(language)
        // VIP users strictly never receive promotional/advertisement text
        val effectivePromo = if (isVip) "" else promoNote.trim()
        val badgeText = if (isVip) {
            strings.vipAdFreeBadge
        } else {
            strings.categoryLabel(category)
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_NOTIFICATIONS, openNotificationsCenter)
            putExtra(EXTRA_TARGET_TAB, targetTab)
            putExtra(EXTRA_NOTIFICATION_CATEGORY, category.key)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            category.ordinal + 500,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val collapsedView = RemoteViews(context.packageName, R.layout.notification_sudan_ai_collapsed).apply {
            setImageViewResource(R.id.notif_brand_logo, R.drawable.ic_sudan_ai_monogram)
            setTextViewText(R.id.notif_title, title)
            setTextViewText(R.id.notif_badge, if (isVip) "VIP • Ad-Free" else "S – Sudan AI")
            setTextViewText(R.id.notif_body, body)
        }

        val expandedView = RemoteViews(context.packageName, R.layout.notification_sudan_ai_expanded).apply {
            setImageViewResource(R.id.notif_brand_logo, R.drawable.ic_sudan_ai_monogram)
            setTextViewText(R.id.notif_brand_caption, "S – Sudan AI")
            setTextViewText(R.id.notif_badge, badgeText)
            setTextViewText(R.id.notif_title, title)
            setTextViewText(R.id.notif_body, body)
            if (effectivePromo.isNotEmpty()) {
                setViewVisibility(R.id.notif_promo_footer, View.VISIBLE)
                setTextViewText(R.id.notif_promo_footer, effectivePromo)
            } else {
                setViewVisibility(R.id.notif_promo_footer, View.GONE)
            }
        }

        val fullText = if (effectivePromo.isNotEmpty()) "$body\n\n$effectivePromo" else body

        val priority = when (category) {
            NotificationCategory.VIP_ACTIVATION -> NotificationCompat.PRIORITY_HIGH
            NotificationCategory.DAILY_RESET -> NotificationCompat.PRIORITY_LOW
            else -> NotificationCompat.PRIORITY_DEFAULT
        }

        val builder = NotificationCompat.Builder(context, category.channelId)
            .setSmallIcon(R.drawable.ic_notification_sudan_ai)
            .setLargeIcon(SudanAiNotificationBitmap.getBrandLogoBitmap())
            .setContentTitle(title)
            .setContentText(body)
            .setSubText(if (isVip) "S – Sudan AI • VIP Ad-Free" else "S – Sudan AI")
            .setColor(BRAND_EMERALD_INT)
            .setColorized(true)
            .setAutoCancel(true)
            .setOnlyAlertOnce(category == NotificationCategory.DAILY_RESET)
            .setPriority(priority)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setLights(BRAND_EMERALD_INT, 500, 2000)
            .setContentIntent(pendingIntent)
            .setCustomContentView(collapsedView)
            .setCustomBigContentView(expandedView)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
            builder.setStyle(NotificationCompat.BigTextStyle().bigText(fullText))
        }

        try {
            NotificationManagerCompat.from(context).notify(
                notificationIdFor(category),
                builder.build()
            )
        } catch (_: SecurityException) {
            // Permission revoked at runtime; fail gracefully without crashing.
        }
    }

    fun syncDailyResetSchedule(context: Context, enabled: Boolean) {
        val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
        if (!enabled) {
            scheduler.cancel(JOB_ID_DAILY_RESET)
            return
        }
        val existing = scheduler.getPendingJob(JOB_ID_DAILY_RESET)
        if (existing != null) return

        val component = ComponentName(context, DailyResetJobService::class.java)
        val jobInfo = JobInfo.Builder(JOB_ID_DAILY_RESET, component)
            .setPeriodic(TimeUnit.HOURS.toMillis(24), TimeUnit.HOURS.toMillis(2))
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_NONE)
            .setRequiresBatteryNotLow(true)
            .build()
        scheduler.schedule(jobInfo)
    }

    private fun notificationIdFor(category: NotificationCategory): Int = 4100 + category.ordinal
}
