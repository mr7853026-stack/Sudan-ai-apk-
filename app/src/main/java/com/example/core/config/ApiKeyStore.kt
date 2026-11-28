package com.example.core.config

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Stores an optional user-supplied Gemini API key locally in device SharedPreferences.
 * Defaults to empty ("") so keyless Firebase AI Logic is used unless the user explicitly saves a key.
 */
class ApiKeyStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    private val _customGeminiApiKey = MutableStateFlow(readStoredKey())
    val customGeminiApiKey: StateFlow<String> = _customGeminiApiKey.asStateFlow()

    private fun readStoredKey(): String =
        prefs.getString(KEY_CUSTOM_GEMINI_API, "")?.trim().orEmpty()

    fun getGeminiApiKey(): String = readStoredKey()

    fun hasCustomGeminiApiKey(): Boolean = getGeminiApiKey().isNotBlank()

    fun saveGeminiApiKey(rawKey: String) {
        val cleaned = rawKey.trim()
        if (cleaned.isEmpty()) {
            clearGeminiApiKey()
            return
        }
        prefs.edit().putString(KEY_CUSTOM_GEMINI_API, cleaned).apply()
        _customGeminiApiKey.value = cleaned
    }

    fun clearGeminiApiKey() {
        prefs.edit().remove(KEY_CUSTOM_GEMINI_API).apply()
        _customGeminiApiKey.value = ""
    }

    companion object {
        private const val PREFS_NAME = "sudan_ai_api_settings"
        private const val KEY_CUSTOM_GEMINI_API = "custom_gemini_api_key"
    }
}
