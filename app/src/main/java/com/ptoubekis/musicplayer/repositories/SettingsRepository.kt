package com.ptoubekis.musicplayer.repositories

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.edit
import com.ptoubekis.musicplayer.data.ThemeMode

/**
 * The settings that the user changes in the settings screen.
 */
class SettingsRepository(context: Context) {

    companion object {
        private const val PREFERENCES_NAME = "settings"
        private const val THEME_KEY = "theme"
    }

    private val preferences = context.applicationContext
        .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    /** The theme of the app. A new theme is stored and applied, which recreates the activity. */
    var themeMode: ThemeMode
        get() = ThemeMode.fromKey(preferences.getString(THEME_KEY, null))
        set(value) {
            preferences.edit { putString(THEME_KEY, value.key) }
            applyTheme()
        }

    /** Applies the stored theme. Must be called on the main thread. */
    fun applyTheme() {
        AppCompatDelegate.setDefaultNightMode(themeMode.nightMode)
    }
}
