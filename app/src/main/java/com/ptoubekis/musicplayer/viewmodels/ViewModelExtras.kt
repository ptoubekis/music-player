@file:JvmName("ViewModelExtras")

package com.ptoubekis.musicplayer.viewmodels

import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.CreationExtras
import com.ptoubekis.musicplayer.AppContainer

/** The app's dependency container, for use in view model factories. */
internal val CreationExtras.appContainer: AppContainer
    get() = AppContainer.from(
        checkNotNull(this[APPLICATION_KEY]) { "CreationExtras has no Application" }
    )
