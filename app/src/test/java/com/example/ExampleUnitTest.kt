package com.example

import com.example.core.i18n.ArabicStrings
import com.example.core.i18n.EnglishStrings
import com.example.core.i18n.stringsFor
import com.example.core.model.AppLanguage
import com.example.core.model.AppThemeMode
import com.example.core.model.ChatMode
import com.example.core.model.SubscriptionPlan
import com.example.core.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun `brand localization defaults to Arabic RTL and provides English LTR`() {
        assertEquals("SUDAN AI", ArabicStrings.brandName)
        assertEquals("سودان AI", ArabicStrings.brandArabic)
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
    }

    @Test
    fun `admin role detection and suspension checks work accurately`() {
        val adminByEmail = UserProfile(email = "mr7853026@gmail.com", role = "user")
        assertTrue(adminByEmail.isAdminUser())

        val regularUser = UserProfile(email = "user@example.com", role = "user")
        assertFalse(regularUser.isAdminUser())

        val suspendedUser = UserProfile(accountStatus = "suspended")
        assertTrue(suspendedUser.isSuspended())
    }
}
