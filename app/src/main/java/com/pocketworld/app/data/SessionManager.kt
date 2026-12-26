package com.pocketworld.app.data

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.edit

/** Logged-in user and settings (SharedPreferences). */
class SessionManager(context: Context) {

    private val prefs = context.getSharedPreferences("pocketworld_session", Context.MODE_PRIVATE)

    /** -1 = not logged in */
    var userId: Long
        get() = prefs.getLong(KEY_USER_ID, NO_USER)
        set(value) = prefs.edit { putLong(KEY_USER_ID, value) }

    val isLoggedIn: Boolean get() = userId != NO_USER

    fun logout() = prefs.edit { remove(KEY_USER_ID) }

    /** One of the AppCompatDelegate.MODE_NIGHT_ values */
    var themeMode: Int
        get() = prefs.getInt(KEY_THEME, AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        set(value) = prefs.edit { putInt(KEY_THEME, value) }

    var locationRationaleShown: Boolean
        get() = prefs.getBoolean(KEY_LOC_RATIONALE, false)
        set(value) = prefs.edit { putBoolean(KEY_LOC_RATIONALE, value) }

    companion object {
        const val NO_USER = -1L
        private const val KEY_USER_ID = "user_id"
        private const val KEY_THEME = "theme_mode"
        private const val KEY_LOC_RATIONALE = "loc_rationale"
    }
}
