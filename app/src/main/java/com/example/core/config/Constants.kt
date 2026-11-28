package com.example.core.config

/**
 * Central Sudan AI Configuration, Official Developer Credits, VIP System & AdMob IDs.
 *
 * Easily customize your production AdMob IDs, Bankak account, WhatsApp number,
 * and VIP activation codes here before building a release APK/AAB.
 */
object Constants {

    // =========================================================================
    // 1. APP IDENTITY & DEVELOPER CREDITS
    // =========================================================================
    const val APP_NAME = "Sudan AI"
    const val RELEASE_DATE = "2026/11/28"

    const val DEVELOPER_CREDIT_BADGE =
        "تم تطويره وصناعته على يد المطور: جمال علم الهدى محمد البشير | تاريخ الإصدار: 2026/11/28"

    const val DEVELOPER_BIOGRAPHY_AR =
        "أنا تطبيق Sudan AI، تم تطويري وصناعتي على يد المطور جمال علم الهدى محمد البشير من جمهورية السودان العربية. وُلد المطور في المملكة العربية السعودية بتاريخ 2002/9/9، ونشأ وعاش في مدينة جدة لمدة 20 سنة، ثم عاد إلى السودان بتاريخ 2016/4/12. تم تطوير وصناعة هذا التطبيق بتاريخ 2026/11/28."

    // =========================================================================
    // 2. DAILY MESSAGE LIMITS & VIP SUBSCRIPTION SYSTEM
    // =========================================================================
    const val FREE_DAILY_CHAT_LIMIT = 10L
    const val FREE_DAILY_IMAGE_LIMIT = 5L
    const val VIP_DAILY_CHAT_LIMIT = 100_000L // Treated as Unlimited for VIP accounts
    const val VIP_DAILY_IMAGE_LIMIT = 40L
    const val REWARDED_AD_BONUS_MESSAGES = 5L

    /**
     * Secret VIP activation codes that permanently unlock VIP status for a user's account.
     * Keep in sync with firestore.rules validation list.
     */
    val VIP_ACTIVATION_CODES: Set<String> = setOf(
        "JAMAL-VIP-2026",
        "SUDAN-AI-PRO",
        "ALHUDA-GOLD-77"
    )

    // =========================================================================
    // 3. PAYMENT & DEVELOPER CONTACT PLACEHOLDERS (EDIT BEFORE RELEASE)
    // =========================================================================
    // TODO: Replace with your real Bankak (بنكك) account number & recipient name
    const val BANKAK_ACCOUNT_NUMBER = "1234567 (بنك الخرطوم - بنكك)"
    const val BANKAK_ACCOUNT_NAME = "جمال علم الهدى محمد البشير"

    // TODO: Replace with your real WhatsApp number (international format without + for wa.me links)
    const val DEVELOPER_WHATSAPP_DISPLAY = "+249 90 000 0000"
    const val DEVELOPER_WHATSAPP_WA_ME = "249900000000"

    // =========================================================================
    // 4. GOOGLE ADMOB TEST IDS (REPLACE WITH REAL IDS BEFORE RELEASE)
    // =========================================================================
    /**
     * Official Google AdMob Test App ID.
     * IMPORTANT: Also update <string name="admob_app_id"> in app/src/main/res/values/strings.xml
     * when switching to your production AdMob App ID.
     */
    const val ADMOB_APP_ID = "ca-app-pub-3940256099942544~3347511713"

    /**
     * Official Google AdMob Test Banner Ad Unit ID.
     * TODO: Paste your real Banner Ad Unit ID below before publishing.
     */
    const val ADMOB_BANNER_AD_UNIT_ID = "ca-app-pub-3940256099942544/6300978111"

    /**
     * Official Google AdMob Test Rewarded Video Ad Unit ID.
     * TODO: Paste your real Rewarded Ad Unit ID below before publishing.
     */
    const val ADMOB_REWARDED_AD_UNIT_ID = "ca-app-pub-3940256099942544/5224354917"

    // =========================================================================
    // 5. HUGGING FACE INFERENCE API (VIDEO GENERATION)
    // =========================================================================
    const val HUGGING_FACE_HUB_URL = "https://huggingface.co"
    const val HUGGING_FACE_INFERENCE_BASE_URL = "https://router.huggingface.co/hf-inference/models"
    const val HUGGING_FACE_VIDEO_MODEL = "Wan-AI/Wan2.1-T2V-1.3B"
}
