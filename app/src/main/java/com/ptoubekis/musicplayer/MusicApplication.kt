package com.ptoubekis.musicplayer

import android.app.Application

class MusicApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // Before any activity is created
        container.settingsRepository.applyTheme()
    }
}
