package com.fridgepet.app.data.local

import android.content.Context
import com.fridgepet.app.BuildConfig

/**
 * Manages Google Gemini API Key storage locally on the device.
 * Priority:
 * 1. User-entered key in App Settings (stored in private app SharedPreferences)
 * 2. Key defined in local.properties (BuildConfig.GEMINI_API_KEY)
 */
object ApiKeyStorage {
    private const val PREFS_NAME = "fridge_pet_ai_config"
    private const val KEY_GEMINI_API_KEY = "gemini_api_key"

    fun getApiKey(context: Context): String {
        val stored = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_GEMINI_API_KEY, null)
        if (!stored.isNullOrBlank()) {
            return stored.trim()
        }
        return runCatching { BuildConfig.GEMINI_API_KEY.trim() }.getOrDefault("")
    }

    fun saveApiKey(context: Context, key: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_GEMINI_API_KEY, key.trim())
            .apply()
    }

    fun clearApiKey(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_GEMINI_API_KEY)
            .apply()
    }

    fun isKeyValid(key: String): Boolean {
        val trimmed = key.trim()
        return (trimmed.startsWith("AIza") || trimmed.startsWith("AQ.")) && trimmed.length >= 30
    }

    fun isKeyConfigured(context: Context): Boolean {
        return isKeyValid(getApiKey(context))
    }
}
