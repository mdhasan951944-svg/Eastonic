package com.eastonic.ai
import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/** Keystore-backed encrypted storage for API keys and preferences. */
class SettingsManager(ctx: Context) {
    private val prefs = EncryptedSharedPreferences.create(
        ctx, "eastonic_secure",
        MasterKey.Builder(ctx).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM)
    var geminiKey: String
        get() = prefs.getString("gemini", "") ?: ""
        set(v) = prefs.edit().putString("gemini", v.trim()).apply()
    var elevenKey: String
        get() = prefs.getString("eleven", "") ?: ""
        set(v) = prefs.edit().putString("eleven", v.trim()).apply()
    var elevenVoice: String
        get() = prefs.getString("elevenVoice", "") ?: ""
        set(v) = prefs.edit().putString("elevenVoice", v.trim()).apply()
    var speed: Float
        get() = prefs.getFloat("speed", 1f)
        set(v) = prefs.edit().putFloat("speed", v).apply()
    var lang: String
        get() = prefs.getString("lang", "auto") ?: "auto"
        set(v) = prefs.edit().putString("lang", v).apply()
    var characterUri: String
        get() = prefs.getString("char", "") ?: ""
        set(v) = prefs.edit().putString("char", v).apply()
    var model: String
        get() = prefs.getString("model", "gemini-2.5-flash") ?: "gemini-2.5-flash"
        set(v) = prefs.edit().putString("model", v.trim()).apply()
}
