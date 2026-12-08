package com.ptoubekis.musicplayer.viewmodels

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ptoubekis.musicplayer.DispatcherProvider
import com.ptoubekis.musicplayer.UiText
import com.ptoubekis.musicplayer.data.Event
import com.ptoubekis.musicplayer.data.PlaylistItem
import com.ptoubekis.musicplayer.repositories.PlaylistRepository
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

class ExternalItemFormViewModel(
    private val repository: PlaylistRepository,
    private val playlistId: Long,
    private val dispatchers: DispatcherProvider,
) : ViewModel() {

    companion object {
        @JvmStatic
        fun factory(playlistId: Long): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = appContainer
                ExternalItemFormViewModel(container.playlistRepository, playlistId, container.dispatchers)
            }
        }
    }

    private val _formErrors = MutableLiveData<Map<String, UiText>>(emptyMap())
    val formErrors: LiveData<Map<String, UiText>> = _formErrors

    private val _saveState = MutableLiveData<SaveItemState>(SaveItemState.Idle)
    val saveState: LiveData<SaveItemState> = _saveState

    private val _saveEvent = MutableLiveData<Event<SaveItemEvent>>()
    val saveEvent: LiveData<Event<SaveItemEvent>> = _saveEvent

    fun setFormErrors(errors: Map<String, UiText>) {
        _formErrors.value = errors
    }

    fun editPlaylistItem(item: PlaylistItem) {
        save("Failed to edit the playlist item") { repository.editPlaylistItem(item) }
    }

    fun addItemToPlaylist(item: PlaylistItem) {
        save("Failed to add the item to playlist") {
            repository.addItemToPlaylist(playlistId, item)
        }
    }

    /**
     * Runs [write] on the IO dispatcher, unless a save is already in progress. [write] returns
     * whether it succeeded, otherwise the error has [failureMessage].
     */
    private fun save(failureMessage: String, write: suspend () -> Boolean) {
        if (_saveState.value is SaveItemState.InProgress) return
        _saveState.value = SaveItemState.InProgress
        viewModelScope.launch {
            val event = try {
                if (withContext(dispatchers.io) { write() }) {
                    SaveItemEvent.Success
                } else {
                    SaveItemEvent.Error(Exception(failureMessage))
                }
            } catch (e: IOException) {
                SaveItemEvent.Error(e)
            }
            _saveState.value = SaveItemState.Idle
            _saveEvent.value = Event(event)
        }
    }
}

sealed interface SaveItemState {
    data object Idle : SaveItemState
    data object InProgress : SaveItemState
}

sealed interface SaveItemEvent {
    data object Success : SaveItemEvent
    data class Error(val exception: Throwable) : SaveItemEvent
}
