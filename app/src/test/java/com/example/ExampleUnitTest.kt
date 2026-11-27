package com.example

import com.example.core.config.Constants
import com.example.core.firebase.PendingAuthProfile
import com.example.core.firebase.isValidEmailAddress
import com.example.core.i18n.ArabicStrings
import com.example.core.i18n.EnglishStrings
import com.example.core.i18n.stringsFor
import com.example.core.model.AppLanguage
import com.example.core.model.AppThemeMode
import com.example.core.model.ChatMode
import com.example.core.model.NotificationCategory
import com.example.core.model.NotificationPreferences
import com.example.core.model.SubscriptionPlan
import com.example.core.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun `brand localization defaults to Arabic RTL and provides English LTR`() {
        assertEquals("Sudan AI", ArabicStrings.brandName)
        assertEquals("سودان AI", ArabicStrings.brandArabic)
        assertEquals("S – Sudan AI", ArabicStrings.brandLogoTagline)
        assertEquals("الذكاء يصنع المستقبل", ArabicStrings.slogan)
        assertEquals("Intelligence Creates the Future.", EnglishStrings.slogan)
        assertEquals(ArabicStrings, stringsFor(AppLanguage.AR))
        assertEquals(EnglishStrings, stringsFor(AppLanguage.EN))
    }

    @Test
    fun `safe enum fallbacks handle unknown Firestore values gracefully`() {
        assertEquals(AppLanguage.AR, AppLanguage.fromCode("unknown"))
        assertEquals(AppThemeMode.DARK, AppThemeMode.fromValue("unknown"))
        assertEquals(SubscriptionPlan.FREE, SubscriptionPlan.fromKey("unknown"))
        assertEquals(ChatMode.CHAT, ChatMode.fromKey("unknown"))
        assertEquals(NotificationCategory.AI_ASSISTANT, NotificationCategory.fromKey("unknown"))
    }

    @Test
    fun `admin role detection, VIP tiers, and suspension checks work accurately`() {
        val adminByEmail = UserProfile(email = "mr7853026@gmail.com", role = "user")
        assertTrue(adminByEmail.isAdminUser())

        val regularUser = UserProfile(email = "user@example.com", role = "user", plan = "free")
        assertFalse(regularUser.isAdminUser())
        assertFalse(regularUser.isVip())

        val proUser = UserProfile(plan = "pro")
        assertTrue(proUser.isVip())

        val enterpriseUser = UserProfile(plan = "enterprise")
        assertTrue(enterpriseUser.isVip())

        val suspendedUser = UserProfile(accountStatus = "suspended")
        assertTrue(suspendedUser.isSuspended())
    }

    @Test
    fun `daily free limit, rewarded bonus messages, VIP codes, and developer credits are configured`() {
        assertEquals(10L, Constants.FREE_DAILY_CHAT_LIMIT)
        assertEquals(5L, Constants.REWARDED_AD_BONUS_MESSAGES)
        assertTrue(Constants.VIP_ACTIVATION_CODES.contains("JAMAL-VIP-2026"))
        assertTrue(Constants.VIP_ACTIVATION_CODES.contains("SUDAN-AI-PRO"))
        assertTrue(Constants.VIP_ACTIVATION_CODES.contains("ALHUDA-GOLD-77"))
        assertEquals(
            "تم تطويره وصناعته على يد المطور: جمال علم الهدى محمد البشير | تاريخ الإصدار: 2026/11/28",
            Constants.DEVELOPER_CREDIT_BADGE
        )
        assertTrue(Constants.DEVELOPER_BIOGRAPHY_AR.contains("2002/9/9"))
        assertTrue(Constants.DEVELOPER_BIOGRAPHY_AR.contains("2016/4/12"))
        assertTrue(Constants.DEVELOPER_BIOGRAPHY_AR.contains("2026/11/28"))

        val freeUser = UserProfile(plan = "free", dailyChatLimit = 10L, dailyChatCount = 7L, bonusChatMessages = 0L)
        assertEquals(10L, freeUser.effectiveDailyChatLimit())
        assertEquals(3L, freeUser.remainingDailyChats())

        val rewardedUser = freeUser.copy(dailyChatCount = 10L, bonusChatMessages = 5L)
        assertEquals(15L, rewardedUser.effectiveDailyChatLimit())
        assertEquals(5L, rewardedUser.remainingDailyChats())

        val vipUser = UserProfile(plan = "pro", dailyChatCount = 999L)
        assertEquals(Long.MAX_VALUE, vipUser.effectiveDailyChatLimit())
        assertEquals(Long.MAX_VALUE, vipUser.remainingDailyChats())
    }

    @Test
    fun `notification categories map cleanly to channel ids and preferences`() {
        assertEquals(NotificationCategory.WELCOME, NotificationCategory.fromKey("welcome"))
        assertEquals(NotificationCategory.DAILY_RESET, NotificationCategory.fromKey("daily_reset"))
        assertEquals(NotificationCategory.VIP_ACTIVATION, NotificationCategory.fromKey("vip_activation"))
        assertEquals(NotificationCategory.APP_UPDATE, NotificationCategory.fromKey("app_update"))
        assertEquals(NotificationCategory.AI_ASSISTANT, NotificationCategory.fromKey("ai_assistant"))

        val prefs = NotificationPreferences(
            welcomeEnabled = true,
            dailyResetEnabled = false,
            vipActivationEnabled = true,
            appUpdatesEnabled = false,
            aiAssistantEnabled = true
        )
        assertTrue(prefs.isCategoryEnabled(NotificationCategory.WELCOME))
        assertFalse(prefs.isCategoryEnabled(NotificationCategory.DAILY_RESET))
        assertFalse(prefs.isCategoryEnabled(NotificationCategory.APP_UPDATE))
    }

    @Test
    fun `email validation and pending sign-up displayName handoff behave correctly`() {
        assertTrue(isValidEmailAddress("user@sudanai.sd"))
        assertTrue(isValidEmailAddress("  jamal.dev+1@example.com  "))
        assertFalse(isValidEmailAddress(""))
        assertFalse(isValidEmailAddress("invalid-email"))
        assertFalse(isValidEmailAddress("user@domain"))

        PendingAuthProfile.setPendingDisplayName("Jamal@Example.com", "Jamal Al-Huda")
        assertEquals(null, PendingAuthProfile.consumePendingDisplayName("other@example.com"))
        assertEquals("Jamal Al-Huda", PendingAuthProfile.consumePendingDisplayName("jamal@example.com"))
        assertEquals(null, PendingAuthProfile.consumePendingDisplayName("jamal@example.com"))
    }
}
