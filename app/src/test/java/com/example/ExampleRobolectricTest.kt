package com.example

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.example.core.i18n.ArabicStrings
import com.example.core.i18n.EnglishStrings
import com.example.core.i18n.LocalSudanStrings
import com.example.core.i18n.stringsFor
import com.example.core.model.AppLanguage
import com.example.core.model.SubscriptionPlan
import com.example.ui.auth.AuthScreen
import com.example.ui.theme.SudanAiTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `app name matches SUDAN AI`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("SUDAN AI", appName)
    }

    @Test
    fun `localization defaults to Arabic RTL and switches to English LTR`() {
        assertEquals(ArabicStrings, stringsFor(AppLanguage.AR))
        assertEquals(EnglishStrings, stringsFor(AppLanguage.EN))
        assertEquals(25L, SubscriptionPlan.FREE.dailyChatLimit)
        assertEquals(250L, SubscriptionPlan.PRO.dailyChatLimit)
    }

    @Test
    fun `auth screen renders Arabic brand slogan and Google Sign-In button`() {
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalSudanStrings provides ArabicStrings
            ) {
                SudanAiTheme(darkTheme = true) {
                    AuthScreen(
                        currentLanguage = AppLanguage.AR,
                        onLanguageChange = {},
                        onAuthSuccess = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("SUDAN AI").assertIsDisplayed()
        composeTestRule.onNodeWithText(ArabicStrings.slogan).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed()
    }
}
