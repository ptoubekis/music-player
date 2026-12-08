package com.ptoubekis.musicplayer.viewmodels

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ptoubekis.musicplayer.DispatcherProvider
import com.ptoubekis.musicplayer.data.Event
import com.ptoubekis.musicplayer.data.PlaylistInfo
import com.ptoubekis.musicplayer.data.PlaylistItem
import com.ptoubekis.musicplayer.repositories.PlaylistRepository
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

class PlaylistViewModel(
    private val repository: PlaylistRepository,
    private val playlistId: Long,
    private val dispatchers: DispatcherProvider,
) : ViewModel() {

    companion object {
        @JvmStatic
        fun factory(playlistId: Long): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = appContainer
                PlaylistViewModel(container.playlistRepository, playlistId, container.dispatchers)
            }
        }
    }

    val playlistItems: LiveData<List<PlaylistItem>> =
        repository.getItemsOfPlaylistObservable(playlistId)

    val playlist: LiveData<PlaylistInfo?> =
        repository.getPlaylistWithTrackCountObservable(playlistId)

    private val _updateState = MutableLiveData(Event(UpdateRequest(UpdateState.Idle)))
    val updateState: LiveData<Event<UpdateRequest>> = _updateState

    @JvmOverloads
    fun updatePlaylistItems(items: List<PlaylistItem>, isDeletion: Boolean = false) {
        viewModelScope.launch {
            _updateState.value = Event(UpdateRequest(UpdateState.InProgress, isDeletion))
            try {
                val updateResult = withContext(dispatchers.io) {
                    repository.updatePlaylistItems(playlistId, items.toMutableList())
                }
                if (updateResult.success) {
                    _updateState.value = Event(
                        UpdateRequest(
                            UpdateState.Success(updateResult.countDeleted),
                            isDeletion
                        )
                    )
                } else {
                    _updateState.value =
                        Event(
                            UpdateRequest(
                                UpdateState.Error(Exception("Failed to update playlist items")),
                                isDeletion
                            )
                        )
                }
            } catch (e: IOException) {
                _updateState.value = Event(UpdateRequest(UpdateState.Error(e), isDeletion))
            }
        }
    }
}

class UpdateRequest(val state: UpdateState, val isDeletion: Boolean = false)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object InProgress : UpdateState
    data class Success(val deletedCount: Int = 0) : UpdateState
    data class Error(val exception: Throwable) : UpdateState
}
