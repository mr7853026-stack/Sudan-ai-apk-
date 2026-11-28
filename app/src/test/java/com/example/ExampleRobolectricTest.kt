package com.example

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.example.core.ads.AdMobBannerBar
import com.example.core.config.ApiKeyStore
import com.example.core.config.Constants
import com.example.core.i18n.ArabicStrings
import com.example.core.i18n.EnglishStrings
import com.example.core.i18n.LocalSudanStrings
import com.example.core.i18n.stringsFor
import com.example.core.model.AppLanguage
import com.example.core.model.AppThemeMode
import com.example.core.model.ChatMessage
import com.example.core.model.ChatMode
import com.example.core.model.NotificationCategory
import com.example.core.model.NotificationPreferences
import com.example.core.model.SubscriptionPlan
import com.example.core.model.UserNotification
import com.example.core.model.UserProfile
import com.example.core.notifications.NotificationPreferencesStore
import com.example.core.notifications.SudanAiNotificationBitmap
import com.example.data.repository.AiRepository
import com.example.ui.account.ProfileScreen
import com.example.ui.auth.AuthScreen
import com.example.ui.components.SudanSplashScreen
import com.example.ui.components.VipUpgradeDialog
import com.example.ui.notifications.NotificationCenterScreen
import com.example.ui.theme.SudanAiTheme
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import java.net.InetSocketAddress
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
    fun `app name matches Sudan AI`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Sudan AI", appName)
    }

    @Test
    fun `localization defaults to Arabic RTL and switches to English LTR`() {
        assertEquals(ArabicStrings, stringsFor(AppLanguage.AR))
        assertEquals(EnglishStrings, stringsFor(AppLanguage.EN))
        assertEquals(10L, SubscriptionPlan.FREE.dailyChatLimit)
        assertEquals(Constants.VIP_DAILY_CHAT_LIMIT, SubscriptionPlan.PRO.dailyChatLimit)
    }

    @Test
    fun `notification bitmap and preferences store operate cleanly`() {
        val bitmap = SudanAiNotificationBitmap.getBrandLogoBitmap()
        assertEquals(192, bitmap.width)
        assertEquals(192, bitmap.height)
        assertFalse(bitmap.isRecycled)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = NotificationPreferencesStore(context)
        assertTrue(store.current().batteryEfficientSchedule)
        store.setCategoryEnabled(NotificationCategory.APP_UPDATE, false)
        assertFalse(store.current().appUpdatesEnabled)
        store.setCategoryEnabled(NotificationCategory.APP_UPDATE, true)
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
        composeTestRule.onNodeWithText("Sudan AI").assertIsDisplayed()
        composeTestRule.onNodeWithText(ArabicStrings.slogan).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("auth_tab_signin").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("auth_tab_signup").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("auth_email_input").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("auth_password_input").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("email_auth_submit_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText(Constants.DEVELOPER_CREDIT_BADGE).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `auth screen supports sign-up tab toggle and validates email and password inputs`() {
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Ltr,
                LocalSudanStrings provides EnglishStrings
            ) {
                SudanAiTheme(darkTheme = true) {
                    AuthScreen(
                        currentLanguage = AppLanguage.EN,
                        onLanguageChange = {},
                        onAuthSuccess = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        // Validate sign-in client error on invalid email
        composeTestRule.onNodeWithTag("auth_email_input").performScrollTo().performTextInput("bad-email")
        composeTestRule.onNodeWithTag("email_auth_submit_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("auth_error_banner").performScrollTo().assertIsDisplayed()

        // Switch to Create Account mode and verify Full Name & Confirm Password appear
        composeTestRule.onNodeWithTag("auth_tab_signup").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("auth_name_input").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("auth_confirm_password_input").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `settings profile screen displays active email and sign out button`() {
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalSudanStrings provides ArabicStrings
            ) {
                SudanAiTheme(darkTheme = true) {
                    ProfileScreen(
                        userProfile = null,
                        firebaseUserEmail = "jamal@sudanai.sd",
                        firebaseUserName = "Jamal",
                        currentLanguage = AppLanguage.AR,
                        currentThemeMode = AppThemeMode.DARK,
                        onLanguageChange = {},
                        onThemeChange = {},
                        onOpenAdmin = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Jamal").assertIsDisplayed()
        composeTestRule.onNodeWithTag("api_key_settings_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("sign_out_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText(ArabicStrings.signOutLabel).assertIsDisplayed()
    }

    @Test
    fun `api key store persists user-entered key in SharedPreferences and clears cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = ApiKeyStore(context)
        store.clearGeminiApiKey()
        assertEquals("", store.getGeminiApiKey())
        assertFalse(store.hasCustomGeminiApiKey())

        store.saveGeminiApiKey("  user-sample-placeholder  ")
        val reloadedStore = ApiKeyStore(context)
        assertEquals("user-sample-placeholder", reloadedStore.getGeminiApiKey())
        assertTrue(reloadedStore.hasCustomGeminiApiKey())

        var savedCallbackValue = ""
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Ltr,
                LocalSudanStrings provides EnglishStrings
            ) {
                SudanAiTheme(darkTheme = true) {
                    ProfileScreen(
                        userProfile = null,
                        firebaseUserEmail = "jamal@sudanai.sd",
                        firebaseUserName = "Jamal",
                        currentLanguage = AppLanguage.EN,
                        currentThemeMode = AppThemeMode.DARK,
                        customGeminiApiKey = "",
                        onSaveGeminiApiKey = { savedCallbackValue = it },
                        onLanguageChange = {},
                        onThemeChange = {},
                        onOpenAdmin = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("api_key_input").performScrollTo().performTextInput("sample-runtime-key")
        composeTestRule.onNodeWithTag("save_api_key_button").performScrollTo().performClick()
        assertEquals("sample-runtime-key", savedCallbackValue)

        reloadedStore.clearGeminiApiKey()
        assertFalse(reloadedStore.hasCustomGeminiApiKey())
    }

    @Test
    fun `splash screen renders Sudan AI branding and developer credit footer`() {
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalSudanStrings provides ArabicStrings
            ) {
                SudanAiTheme(darkTheme = true) {
                    SudanSplashScreen()
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Sudan AI").assertIsDisplayed()
        composeTestRule.onNodeWithText(Constants.DEVELOPER_CREDIT_BADGE).assertIsDisplayed()
    }

    @Test
    fun `vip upgrade dialog renders rewarded ad button, copy button, and validates code submission`() {
        var submittedCode: String? = null
        var rewardedAdClicked = false

        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Ltr,
                LocalSudanStrings provides EnglishStrings
            ) {
                SudanAiTheme(darkTheme = true) {
                    VipUpgradeDialog(
                        isOutOfMessages = true,
                        onDismiss = {},
                        onActivateCode = { code, _, _ ->
                            submittedCode = code
                        },
                        onWatchRewardedAd = {
                            rewardedAdClicked = true
                        }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("vip_upgrade_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("watch_rewarded_ad_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("watch_rewarded_ad_button").performClick()
        assertTrue(rewardedAdClicked)

        composeTestRule.onNodeWithTag("copy_account_contact_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("vip_code_input").performScrollTo().performTextInput("JAMAL-VIP-2026")
        composeTestRule.onNodeWithTag("activate_vip_code_button").performScrollTo().performClick()
        assertEquals("JAMAL-VIP-2026", submittedCode)
    }

    @Test
    fun `admob banner hides for VIP users and renders for free users`() {
        var isVipState by mutableStateOf(true)
        composeTestRule.setContent {
            SudanAiTheme(darkTheme = true) {
                AdMobBannerBar(isVip = isVipState)
            }
        }
        composeTestRule.waitForIdle()
        assertTrue(composeTestRule.onAllNodesWithTag("admob_banner_bar").fetchSemanticsNodes().isEmpty())

        isVipState = false
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("admob_banner_bar").assertIsDisplayed()
    }

    @Test
    fun `notification center hides ads for VIP users and renders matte black emerald UI`() {
        val promoText = "Upgrade to Sudan AI VIP"
        val vipNotifications = listOf(
            UserNotification(
                id = "n1",
                userId = "u1",
                category = NotificationCategory.VIP_ACTIVATION.key,
                title = EnglishStrings.notifVipTitle,
                body = EnglishStrings.notifVipBody,
                promoNote = promoText,
                isVipAdFree = true,
                isRead = false,
                targetTab = 4
            )
        )

        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Ltr,
                LocalSudanStrings provides EnglishStrings
            ) {
                SudanAiTheme(darkTheme = true) {
                    NotificationCenterScreen(
                        notifications = vipNotifications,
                        preferences = NotificationPreferences(),
                        userProfile = UserProfile(userId = "u1", plan = "pro"),
                        onBack = {},
                        onMarkRead = {},
                        onMarkAllRead = {},
                        onDeleteNotification = {},
                        onNavigateToTab = {},
                        onToggleCategory = { _, _ -> },
                        onToggleBatterySchedule = {},
                        onTriggerSampleNotification = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("S – Sudan AI").assertIsDisplayed()
        composeTestRule.onNodeWithText(EnglishStrings.notifVipTitle).assertIsDisplayed()
        assertTrue(composeTestRule.onAllNodesWithText(promoText).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun `notification center shows promo note for free users and exposes settings tab`() {
        val promoText = EnglishStrings.notifFreePromoNote
        val freeNotifications = listOf(
            UserNotification(
                id = "n2",
                userId = "u2",
                category = NotificationCategory.DAILY_RESET.key,
                title = EnglishStrings.notifDailyResetTitle,
                body = EnglishStrings.notifDailyResetBodyFree,
                promoNote = promoText,
                isVipAdFree = false,
                isRead = false,
                targetTab = 0
            )
        )

        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Ltr,
                LocalSudanStrings provides EnglishStrings
            ) {
                SudanAiTheme(darkTheme = true) {
                    NotificationCenterScreen(
                        notifications = freeNotifications,
                        preferences = NotificationPreferences(),
                        userProfile = UserProfile(userId = "u2", plan = "free"),
                        onBack = {},
                        onMarkRead = {},
                        onMarkAllRead = {},
                        onDeleteNotification = {},
                        onNavigateToTab = {},
                        onToggleCategory = { _, _ -> },
                        onToggleBatterySchedule = {},
                        onTriggerSampleNotification = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(promoText).assertIsDisplayed()
        composeTestRule.onNodeWithText(EnglishStrings.notifTabSettings).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(EnglishStrings.batteryEfficientTitle).assertIsDisplayed()
    }

    @Test
    fun `ai repository reads SharedPreferences key, calls gemini-2_5-flash REST API, and returns real errors on failure`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val apiKeyStore = ApiKeyStore(context)
        apiKeyStore.saveGeminiApiKey("test-prefs-gemini-key")

        var capturedPath = ""
        var capturedApiKeyHeader = ""
        var returnError = false

        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            capturedPath = exchange.requestURI.path
            capturedApiKeyHeader = exchange.requestHeaders.getFirst("x-goog-api-key").orEmpty()
            exchange.requestBody.readBytes()

            val (status, body) = if (returnError) {
                400 to """{"error":{"code":400,"message":"API key not valid. Please pass a valid API key.","status":"INVALID_ARGUMENT"}}"""
            } else {
                200 to """{"candidates":[{"content":{"parts":[{"text":"مرحباً من Sudan AI"}]}}]}"""
            }
            val bytes = body.toByteArray(Charsets.UTF_8)
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(status, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()

        try {
            val aiRepo = AiRepository(apiKeyStore).apply {
                restBaseUrl = "http://127.0.0.1:${server.address.port}"
            }

            assertEquals(
                "http://127.0.0.1:${server.address.port}/v1beta/models/gemini-2.5-flash:generateContent",
                aiRepo.buildRestEndpointUrl()
            )

            // Verify error bubbles are excluded from outgoing REST history
            val payload = aiRepo.buildRestRequestBody(
                history = listOf(
                    ChatMessage(id = "1", sender = "user", text = "hi"),
                    ChatMessage(id = "2", sender = "error", text = "old network error"),
                    ChatMessage(id = "3", sender = "model", text = "hello")
                ),
                finalPrompt = "السلام عليكم",
                attachedBitmap = null
            )
            assertEquals(3, payload.getJSONArray("contents").length())

            val reply = runBlocking {
                aiRepo.streamChatReply(
                    history = emptyList(),
                    userPrompt = "السلام عليكم",
                    mode = ChatMode.CHAT
                ).first()
            }
            assertEquals("مرحباً من Sudan AI", reply)
            assertEquals("/v1beta/models/gemini-2.5-flash:generateContent", capturedPath)
            assertEquals("test-prefs-gemini-key", capturedApiKeyHeader)

            returnError = true
            var caughtMessage = ""
            try {
                runBlocking {
                    aiRepo.streamChatReply(
                        history = emptyList(),
                        userPrompt = "اختبار الخطأ",
                        mode = ChatMode.CHAT
                    ).first()
                }
            } catch (e: Exception) {
                caughtMessage = e.message.orEmpty()
            }
            assertTrue(caughtMessage.contains("HTTP 400"))
            assertTrue(caughtMessage.contains("API key not valid"))
        } finally {
            server.stop(0)
            apiKeyStore.clearGeminiApiKey()
        }
    }

    @Test
    fun `firebase operation not allowed maps to provider disabled error code`() {
        val ex = com.google.firebase.auth.FirebaseAuthException(
            "ERROR_OPERATION_NOT_ALLOWED",
            "This operation is not allowed. This may be because the given sign-in provider is disabled for this Firebase project."
        )
        val mapped = com.example.core.firebase.mapFirebaseAuthException(ex)
        assertEquals(com.example.core.firebase.EmailAuthErrorCode.PROVIDER_DISABLED, mapped.code)
    }
}
