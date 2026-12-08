package com.ptoubekis.musicplayer.viewmodels

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.palette.graphics.Palette
import com.ptoubekis.musicplayer.DefaultDispatcherProvider
import com.ptoubekis.musicplayer.DispatcherProvider
import com.ptoubekis.musicplayer.R
import com.ptoubekis.musicplayer.StringResource
import com.ptoubekis.musicplayer.UiText
import com.ptoubekis.musicplayer.data.DataConverters
import com.ptoubekis.musicplayer.data.PlaylistInfo
import com.ptoubekis.musicplayer.data.PlaylistItem
import com.ptoubekis.musicplayer.data.QueueItem
import com.ptoubekis.musicplayer.playback.PlaybackController
import com.ptoubekis.musicplayer.playback.PlaybackUnavailableException
import com.ptoubekis.musicplayer.repositories.LibraryRepository
import com.ptoubekis.musicplayer.repositories.PlaylistRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

class PlayingQueueViewModel(
    private val repository: PlaylistRepository,
    private val libraryRepository: LibraryRepository,
    private val playbackController: PlaybackController,
    private val dispatchers: DispatcherProvider = DefaultDispatcherProvider()
) : ViewModel() {

    companion object {
        private const val TAG = "PlayingQueueViewModel"

        val FACTORY: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = appContainer
                PlayingQueueViewModel(
                    container.playlistRepository,
                    container.libraryRepository,
                    container.playbackController,
                    container.dispatchers
                )
            }
        }
    }

    private val _createPlaylistState =
        MutableLiveData<CreatePlaylistState>(CreatePlaylistState.Idle)
    val createPlaylistState: LiveData<CreatePlaylistState> = _createPlaylistState
    private var pendingCreateCancellation = false

    private val _overwritePlaylistState =
        MutableLiveData<OverwritePlaylistState>(OverwritePlaylistState.Idle)
    val overwritePlaylistState: LiveData<OverwritePlaylistState> = _overwritePlaylistState

    // A channel keeps the events until they are collected
    private val _savePlaylistFlow = Channel<SavePlaylistEvent>(Channel.BUFFERED)
    val savePlaylistFlow: Flow<SavePlaylistEvent> = _savePlaylistFlow.receiveAsFlow()

    private val _loadPlaylistState = MutableStateFlow<LoadPlaylistState>(LoadPlaylistState.Idle)
    val loadPlaylistState: StateFlow<LoadPlaylistState> = _loadPlaylistState.asStateFlow()

    private val _loadPlaylistEvent = Channel<LoadPlaylistEvent>(Channel.BUFFERED)
    val loadPlaylistEvent: Flow<LoadPlaylistEvent> = _loadPlaylistEvent.receiveAsFlow()

    private val albumArtFlow = MutableStateFlow<Bitmap?>(null)
    private val _palette = MutableLiveData<Palette?>(null)
    val palette: LiveData<Palette?> = _palette

    init {
        viewModelScope.launch {
            albumArtFlow.collectLatest { albumArt ->
                // palette generation is CPU-bound, keep it off the main thread; collectLatest
                // cancels it when the album art changes before it completes
                _palette.value = albumArt?.let {
                    withContext(dispatchers.default) { Palette.from(it).generate() }
                }
            }
        }
    }

    fun goToPendingLoadPlaylistSelection() {
        if (_loadPlaylistState.value is LoadPlaylistState.Idle) {
            viewModelScope.launch {
                try {
                    val playlists = withContext(dispatchers.io) {
                        repository.getPlaylists()
                    }.sortedBy { it.name.lowercase() }
                    _loadPlaylistState.value = LoadPlaylistState.PendingSelection(playlists)
                } catch (e: IOException) {
                    Log.w(TAG, e)
                    _loadPlaylistEvent.send(
                        LoadPlaylistEvent.Error(StringResource(R.string.error_reading_playlists))
                    )
                }
            }
        }
    }

    fun selectPlaylistToLoad(playlist: PlaylistInfo) {
        if (_loadPlaylistState.value is LoadPlaylistState.PendingSelection) {
            _loadPlaylistState.value = LoadPlaylistState.PendingConfirmation(playlist)
        }
    }

    fun cancelLoadPlaylist() {
        val currentState = _loadPlaylistState.value
        if (currentState is LoadPlaylistState.PendingSelection || currentState is LoadPlaylistState.PendingConfirmation) {
            _loadPlaylistState.value = LoadPlaylistState.Idle
        }
    }

    fun confirmLoadPlaylist(playlist: PlaylistInfo) {
        if (_loadPlaylistState.value is LoadPlaylistState.PendingConfirmation) {
            loadPlaylistFromRepository(playlist)
        }
    }

    private fun loadPlaylistFromRepository(playlist: PlaylistInfo) {
        viewModelScope.launch {
            _loadPlaylistState.value = LoadPlaylistState.InProgress
            var items: List<PlaylistItem>? = null
            try {
                items = withContext(dispatchers.io) {
                    repository.getItemsOfPlaylist(playlist.id)
                }
            } catch (e: IOException) {
                Log.w(TAG, e)
            }
            if (items != null) {
                try {
                    playbackController.replaceQueue(libraryRepository.resolveSongs(items))
                    _loadPlaylistEvent.send(
                        LoadPlaylistEvent.Success(playlist.name)
                    )
                } catch (e: PlaybackUnavailableException) {
                    Log.w(TAG, e)
                    _loadPlaylistEvent.send(
                        LoadPlaylistEvent.Error(StringResource(R.string.error_load_playlist_to_queue))
                    )
                }
            } else {
                _loadPlaylistEvent.send(
                    LoadPlaylistEvent.Error(StringResource(R.string.error_reading_playlist))
                )
            }
            _loadPlaylistState.value = LoadPlaylistState.Idle
        }
    }

    fun goToPendingCreatePlaylist() {
        if (_createPlaylistState.value is CreatePlaylistState.Idle) {
            _createPlaylistState.value =
                CreatePlaylistState.PendingPlaylistName(CreatePlaylistFormState())
        }
    }

    fun goToPendingOverwritePlaylistSelection() {
        if (_overwritePlaylistState.value is OverwritePlaylistState.Idle) {
            viewModelScope.launch {
                try {
                    val playlists = withContext(dispatchers.io) {
                        repository.getPlaylists()
                    }
                    _overwritePlaylistState.value =
                        OverwritePlaylistState.PendingSelection(playlists)
                } catch (e: IOException) {
                    Log.w(TAG, e)
                    _savePlaylistFlow.send(
                        SavePlaylistEvent.OverwriteError(StringResource(R.string.error_reading_playlists))
                    )
                }
            }
        }
    }

    fun cancelOverwritePlaylist() {
        val currentState = _overwritePlaylistState.value
        // While in progress, the result is reported as an event anyway
        if (currentState is OverwritePlaylistState.PendingSelection) {
            _overwritePlaylistState.value = OverwritePlaylistState.Idle
        }
    }

    fun submitOverwritePlaylist(playlist: PlaylistInfo) {
        if (_overwritePlaylistState.value is OverwritePlaylistState.PendingSelection) {
            val queueItems = playbackController.queueFlow.value
            if (queueItems == null) {
                _overwritePlaylistState.value = OverwritePlaylistState.Idle
                _savePlaylistFlow.trySend(
                    SavePlaylistEvent.OverwriteError(StringResource(R.string.error_fail_save_playlist))
                )
            } else {
                saveQueueOverwritePlaylist(playlist, queueItems)
            }
        }
    }

    fun cancelCreatePlaylist() {
        val currentState = _createPlaylistState.value
        if (currentState is CreatePlaylistState.PendingPlaylistName) {
            _createPlaylistState.value = CreatePlaylistState.Idle
        } else if (currentState is CreatePlaylistState.InProgress) {
            pendingCreateCancellation = true
        }
    }

    fun onNameChanged(name: String) {
        when (val prevState = _createPlaylistState.value) {
            is CreatePlaylistState.PendingPlaylistName -> _createPlaylistState.value =
                CreatePlaylistState.PendingPlaylistName(
                    validatedCreateForm(
                        prevState.formState,
                        name
                    )
                )
            // Keep edits made while saving, so they aren't lost if it fails
            is CreatePlaylistState.InProgress -> _createPlaylistState.value =
                CreatePlaylistState.InProgress(validatedCreateForm(prevState.formState, name))

            else -> {}
        }
    }

    private fun validateCreateName(name: String): StringResource? =
        if (name.isBlank()) StringResource(R.string.error_empty_field) else null

    private fun validatedCreateForm(
        form: CreatePlaylistFormState,
        name: String
    ): CreatePlaylistFormState =
        form.copy(name = name, nameError = validateCreateName(name), formError = null)

    /** The name currently in the form, which may have been edited while saving. */
    private fun currentCreateFormName(submittedName: String): String =
        (_createPlaylistState.value as? CreatePlaylistState.InProgress)?.formState?.name
            ?: submittedName

    fun submitCreatePlaylist() {
        val state = _createPlaylistState.value
        if (state !is CreatePlaylistState.PendingPlaylistName) return
        val queueItems = playbackController.queueFlow.value
        if (queueItems == null) {
            _createPlaylistState.value = CreatePlaylistState.Idle
            _savePlaylistFlow.trySend(
                SavePlaylistEvent.CreateError(StringResource(R.string.error_fail_save_playlist))
            )
            return
        }
        // Validate
        val name = state.formState.name
        val nameError = validateCreateName(name)
        if (nameError != null) {
            _createPlaylistState.value =
                CreatePlaylistState.PendingPlaylistName(
                    CreatePlaylistFormState(
                        name,
                        nameError,
                        null
                    )
                )
        } else {
            _createPlaylistState.value = CreatePlaylistState.InProgress(
                state.formState.copy(nameError = null, formError = null)
            )
            viewModelScope.launch {
                val exists: Boolean
                try {
                    exists = withContext(dispatchers.io) {
                        repository.existsPlaylist(name)
                    }
                } catch (e: IOException) {
                    Log.w(TAG, e)
                    val errorText = StringResource(R.string.error_fail_save_playlist)
                    if (pendingCreateCancellation) {
                        pendingCreateCancellation = false
                        _createPlaylistState.value = CreatePlaylistState.Idle
                        _savePlaylistFlow.send(SavePlaylistEvent.CreateError(errorText))
                    } else {
                        _createPlaylistState.value =
                            CreatePlaylistState.PendingPlaylistName(
                                CreatePlaylistFormState(
                                    currentCreateFormName(name),
                                    null,
                                    errorText
                                )
                            )
                    }
                    return@launch
                }
                if (exists) {
                    val errorText = StringResource(R.string.error_playlist_exists)
                    if (pendingCreateCancellation) {
                        pendingCreateCancellation = false
                        _createPlaylistState.value = CreatePlaylistState.Idle
                        _savePlaylistFlow.send(SavePlaylistEvent.CreateError(errorText))
                    } else {
                        _createPlaylistState.value =
                            CreatePlaylistState.PendingPlaylistName(
                                CreatePlaylistFormState(
                                    currentCreateFormName(name),
                                    errorText,
                                    null
                                )
                            )
                    }
                } else {
                    saveQueueCreatePlaylist(name, queueItems)
                }
            }
        }
    }

    private suspend fun saveQueueCreatePlaylist(name: String, currentQueue: List<QueueItem>) {
        val playlistItems = currentQueue.map { DataConverters.getPlaylistItemFrom(it) }
        val time = System.currentTimeMillis()
        val playlistInfo = PlaylistInfo(0, name, time)
        try {
            withContext(dispatchers.io) {
                repository.addPlaylist(playlistInfo, playlistItems)
            }
            pendingCreateCancellation = false
            _createPlaylistState.value = CreatePlaylistState.Idle
            _savePlaylistFlow.send(SavePlaylistEvent.CreateSuccess(name))
        } catch (e: IOException) {
            Log.w(TAG, e)
            val errorText = StringResource(R.string.error_fail_save_playlist)
            if (pendingCreateCancellation) {
                pendingCreateCancellation = false
                _createPlaylistState.value = CreatePlaylistState.Idle
                _savePlaylistFlow.send(SavePlaylistEvent.CreateError(errorText))
            } else {
                _createPlaylistState.value =
                    CreatePlaylistState.PendingPlaylistName(
                        CreatePlaylistFormState(
                            currentCreateFormName(name),
                            null,
                            errorText
                        )
                    )
            }
        }
    }

    private fun saveQueueOverwritePlaylist(playlist: PlaylistInfo, currentQueue: List<QueueItem>) {
        viewModelScope.launch {
            _overwritePlaylistState.value = OverwritePlaylistState.InProgress
            val playlistItems = currentQueue.map { DataConverters.getPlaylistItemFrom(it) }
            var success: Boolean
            try {
                success = withContext(dispatchers.io) {
                    repository.updatePlaylistItems(playlist.id, playlistItems).success
                }
            } catch (e: IOException) {
                Log.w(TAG, e)
                success = false
            }
            if (success) {
                _savePlaylistFlow.send(SavePlaylistEvent.OverwriteSuccess(playlist.name))
            } else {
                _savePlaylistFlow.send(
                    SavePlaylistEvent.OverwriteError(StringResource(R.string.error_fail_save_playlist))
                )
            }
            _overwritePlaylistState.value = OverwritePlaylistState.Idle
        }
    }

    fun updateAlbumArt(bitmap: Bitmap?) {
        albumArtFlow.value = bitmap
    }
}

data class CreatePlaylistFormState(
    val name: String = "",
    val nameError: UiText? = null,
    val formError: UiText? = null,
)

sealed interface CreatePlaylistState {
    data object Idle : CreatePlaylistState
    data class PendingPlaylistName(val formState: CreatePlaylistFormState) : CreatePlaylistState
    data class InProgress(val formState: CreatePlaylistFormState) : CreatePlaylistState
}

sealed interface OverwritePlaylistState {
    data object Idle : OverwritePlaylistState
    data class PendingSelection(val playlists: List<PlaylistInfo>) : OverwritePlaylistState
    data object InProgress : OverwritePlaylistState
}

sealed interface LoadPlaylistState {
    data object Idle : LoadPlaylistState
    data class PendingSelection(val playlists: List<PlaylistInfo>) : LoadPlaylistState
    data class PendingConfirmation(val playlist: PlaylistInfo) : LoadPlaylistState
    data object InProgress : LoadPlaylistState
}

sealed interface LoadPlaylistEvent {
    data class Success(val playlistName: String) : LoadPlaylistEvent
    data class Error(val message: UiText) : LoadPlaylistEvent
}

sealed interface SavePlaylistEvent {
    data class CreateSuccess(val name: String) : SavePlaylistEvent
    data class CreateError(val message: UiText) : SavePlaylistEvent
    data class OverwriteSuccess(val name: String) : SavePlaylistEvent
    data class OverwriteError(val message: UiText) : SavePlaylistEvent
}