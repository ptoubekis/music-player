package com.ptoubekis.musicplayer.viewmodels

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ptoubekis.musicplayer.data.TrackMetadata
import com.ptoubekis.musicplayer.repositories.MediaStoreRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Loads the metadata of the library track with the given media id, once.
 */
class TrackDetailsViewModel(
    private val mediaStoreRepository: MediaStoreRepository,
    private val ioDispatcher: CoroutineDispatcher,
    private val mediaId: Long
) : ViewModel() {

    companion object {
        @JvmStatic
        fun factory(mediaId: Long): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = appContainer
                TrackDetailsViewModel(container.mediaStoreRepository, container.dispatchers.io, mediaId)
            }
        }
    }

    private val _state = MutableLiveData<TrackDetailsState>(TrackDetailsState.Loading)
    val state: LiveData<TrackDetailsState> = _state

    init {
        viewModelScope.launch {
            val metadata = withContext(ioDispatcher) { mediaStoreRepository.querySongFromSystem(mediaId) }
            _state.value = if (metadata != null) {
                TrackDetailsState.Loaded(metadata)
            } else {
                TrackDetailsState.NotFound
            }
        }
    }
}

sealed interface TrackDetailsState {
    data object Loading : TrackDetailsState
    data class Loaded(val metadata: TrackMetadata) : TrackDetailsState

    /** The track does not exist, or the library cannot be read. */
    data object NotFound : TrackDetailsState
}
