package com.ptoubekis.musicplayer

import android.content.Context
import androidx.lifecycle.ProcessLifecycleOwner
import com.ptoubekis.musicplayer.media3.Media3PlaybackController
import com.ptoubekis.musicplayer.playback.PlaybackController
import com.ptoubekis.musicplayer.repositories.LibraryRepository
import com.ptoubekis.musicplayer.repositories.MediaStoreRepository
import com.ptoubekis.musicplayer.repositories.PlaylistImportExportRepository
import com.ptoubekis.musicplayer.repositories.PlaylistRepository
import com.ptoubekis.musicplayer.repositories.RadioRepository
import com.ptoubekis.musicplayer.repositories.SettingsRepository

/**
 * Holds the app-scoped dependencies. Access it with [AppContainer.from].
 */
class AppContainer(context: Context) {

    companion object {
        @JvmStatic
        fun from(context: Context): AppContainer =
            (context.applicationContext as MusicApplication).container
    }

    private val appContext = context.applicationContext

    val dispatchers: DispatcherProvider = DefaultDispatcherProvider()

    val settingsRepository: SettingsRepository by lazy { SettingsRepository(appContext) }

    val playlistRepository: PlaylistRepository by lazy { PlaylistRepository(appContext) }

    val playlistImportExportRepository: PlaylistImportExportRepository by lazy {
        PlaylistImportExportRepository(appContext)
    }

    val mediaStoreRepository: MediaStoreRepository by lazy { MediaStoreRepository(appContext) }

    val radioRepository: RadioRepository by lazy { RadioRepository(appContext) }

    /** Must be first accessed on the main thread. */
    val libraryRepository: LibraryRepository by lazy { LibraryRepository(appContext, dispatchers) }

    /** Must be first accessed on the main thread. */
    val playbackController: PlaybackController by lazy {
        Media3PlaybackController(appContext).also {
            ProcessLifecycleOwner.get().lifecycle.addObserver(it)
        }
    }
}
