package com.ptoubekis.musicplayer.data

import androidx.appcompat.app.AppCompatDelegate

/**
 * The theme of the app.
 *
 * @property key identifies the theme in the stored settings
 * @property nightMode the respective night mode of [AppCompatDelegate]
 */
enum class ThemeMode(val key: String, @param:AppCompatDelegate.NightMode val nightMode: Int) {
    SYSTEM("system", AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM),
    LIGHT("light", AppCompatDelegate.MODE_NIGHT_NO),
    DARK("dark", AppCompatDelegate.MODE_NIGHT_YES);

    companion object {
        /** The theme with the given key, or [SYSTEM] if there is none. */
        fun fromKey(key: String?): ThemeMode = entries.find { it.key == key } ?: SYSTEM
    }
}
