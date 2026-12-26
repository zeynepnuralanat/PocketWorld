package com.pocketworld.app.util

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

/** App language (Turkish / English / system) with the AppCompat locale API. */
object LanguageManager {

    const val TURKISH = 0
    const val ENGLISH = 1
    const val SYSTEM = 2

    fun currentIndex(): Int {
        val tags = AppCompatDelegate.getApplicationLocales().toLanguageTags()
        return when {
            tags.startsWith("tr") -> TURKISH
            tags.startsWith("en") -> ENGLISH
            else -> SYSTEM
        }
    }

    /** Ignores a second change while the screen is still being recreated */
    private var lastSwitchAt = 0L

    fun apply(index: Int) {
        if (index == currentIndex()) return
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastSwitchAt < 1_000) return
        lastSwitchAt = now
        val locales = when (index) {
            TURKISH -> LocaleListCompat.forLanguageTags("tr")
            ENGLISH -> LocaleListCompat.forLanguageTags("en")
            else -> LocaleListCompat.getEmptyLocaleList()
        }
        AppCompatDelegate.setApplicationLocales(locales)
    }
}
