package de.gymmane.scanner.data

import android.content.Context
import android.content.res.Resources

interface AutoSendSettings { var autoSend: Boolean }

class ScannerSettings(context: Context) : AutoSendSettings {
    private val preferences = context.applicationContext.getSharedPreferences("scanner-settings", Context.MODE_PRIVATE)
    var language: String
        get() = resolveScannerLanguage(preferences.getString("language", null))
        set(value) { require(value in listOf("de", "en")); preferences.edit().putString("language", value).apply() }
    var onboardingComplete: Boolean
        get() = preferences.getBoolean("onboarding-complete", false)
        set(value) { preferences.edit().putBoolean("onboarding-complete", value).apply() }
    override var autoSend: Boolean
        get() = preferences.getBoolean("auto-send-gymmane", false)
        set(value) { preferences.edit().putBoolean("auto-send-gymmane", value).apply() }
}

internal fun resolveScannerLanguage(
    savedLanguage: String?,
    systemLanguage: String = Resources.getSystem().configuration.locales[0].language,
): String = when (savedLanguage) {
    "de", "en" -> savedLanguage
    else -> if (systemLanguage == "de") "de" else "en"
}
