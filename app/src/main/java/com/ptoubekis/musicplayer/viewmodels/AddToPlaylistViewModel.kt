package com.ptoubekis.musicplayer.viewmodels

import android.util.Log
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ptoubekis.musicplayer.DispatcherProvider
import com.ptoubekis.musicplayer.QuantityStringResource
import com.ptoubekis.musicplayer.R
import com.ptoubekis.musicplayer.StringResource
import com.ptoubekis.musicplayer.UiText
import com.ptoubekis.musicplayer.data.DataConverters
import com.ptoubekis.musicplayer.data.Event
import com.ptoubekis.musicplayer.data.PlaylistInfo
import com.ptoubekis.musicplayer.data.PlaylistItem
import com.ptoubekis.musicplayer.data.PlaylistItemsMove
import com.ptoubekis.musicplayer.data.QueueItem
import com.ptoubekis.musicplayer.data.Song
import com.ptoubekis.musicplayer.repositories.PlaylistRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Drives the "add to playlist" flow: the user picks an existing playlist for an item, or names a
 * new playlist that is created with the item. The same flow also moves items of a playlist to
 * another one.
 *
 * The pending item, or move, and the step of the flow are kept in the [SavedStateHandle], so the flow
 * survives configuration changes and process death. A write that was in progress when the process
 * died is not resumed.
 */
class AddToPlaylistViewModel(
    private val repository: PlaylistRepository,
    private val savedStateHandle: SavedStateHandle,
    private val dispatchers: DispatcherProvider,
) : ViewModel() {

    companion object {
        private const val TAG = "AddToPlaylistViewModel"
        private const val KEY_ITEM = "item"
        private const val KEY_IS_SONG = "is_song"
        private const val KEY_MOVE = "move"
        private const val KEY_STEP = "step"
        private const val KEY_NAME = "name"
        private const val STEP_SELECTION = "selection"
        private const val STEP_NEW_NAME = "new_name"

        @JvmField
        val FACTORY: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = appContainer
                AddToPlaylistViewModel(
                    container.playlistRepository,
                    createSavedStateHandle(),
                    container.dispatchers
                )
            }
        }

        private fun toPlaylistItem(song: Song): PlaylistItem {
            val now = TimeUnit.MILLISECONDS.toSeconds(System.currentTimeMillis())
            return PlaylistItem.Builder()
                .setTitle(song.title)
                .setArtist(song.artist)
                .setUri(song.uri)
                .setMediaId(song.mediaId)
                .setDuration(song.duration)
                .setAlbumId(song.albumId)
                .setCreationTime(now)
                .setLastModifiedTime(now)
                .setType(PlaylistItem.TYPE_LOCAL)
                .build()
        }
    }

    /** What is written to the playlist that the user picks or creates. */
    private sealed interface Request {
        data class Add(val item: PlaylistItem, val isSong: Boolean) : Request
        data class Move(val move: PlaylistItemsMove) : Request
    }

    private val _state = MutableLiveData<AddToPlaylistState>(AddToPlaylistState.Idle)
    val state: LiveData<AddToPlaylistState> = _state

    private val _events = MutableLiveData<Event<AddToPlaylistEvent>>()
    val events: LiveData<Event<AddToPlaylistEvent>> = _events

    /** Whether items are being moved to a playlist. */
    val isMoving: Boolean
        get() = pendingRequest() is Request.Move
                && (_state.value is AddToPlaylistState.InProgress
                || _state.value is AddToPlaylistState.Creating)

    private var loadJob: Job? = null

    init {
        restore()
    }

    /** Starts the flow for [song]. Does nothing while another flow is in progress. */
    fun addSong(song: Song) = start(toPlaylistItem(song), isSong = true)

    /**
     * Starts the flow for the local track of [queueItem]. Does nothing while another flow is in
     * progress.
     */
    fun addQueueItem(queueItem: QueueItem) =
        start(DataConverters.getPlaylistItemFrom(queueItem), isSong = true)

    /** Starts the flow for [item]. Does nothing while another flow is in progress. */
    fun addItem(item: PlaylistItem) = start(item, isSong = false)

    /**
     * Starts the flow to move items to another playlist. Does nothing while another flow is in
     * progress.
     */
    fun moveItems(move: PlaylistItemsMove) {
        if (_state.value != AddToPlaylistState.Idle) return
        savedStateHandle[KEY_MOVE] = move
        loadPlaylists()
    }

    /**
     * Adds the pending item, or moves the pending items, to [playlist], one of the playlists
     * offered for selection.
     */
    fun selectPlaylist(playlist: PlaylistInfo) {
        if (_state.value !is AddToPlaylistState.PendingSelection) return
        val request = pendingRequest() ?: return reset()
        _state.value = AddToPlaylistState.InProgress
        savedStateHandle.remove<String>(KEY_STEP)
        viewModelScope.launch {
            val success = try {
                withContext(dispatchers.io) { write(request, playlist) }
            } catch (e: IOException) {
                Log.w(TAG, "Failed to write to playlist", e)
                null
            }
            reset()
            _events.value = Event(
                success
                    ?: AddToPlaylistEvent.Error(StringResource(R.string.error_save_playlist))
            )
        }
    }

    /** Goes from the playlist selection to naming a new playlist. */
    fun chooseNewPlaylist() {
        if (_state.value !is AddToPlaylistState.PendingSelection) return
        savedStateHandle[KEY_STEP] = STEP_NEW_NAME
        savedStateHandle[KEY_NAME] = ""
        _state.value = AddToPlaylistState.PendingNewName(CreatePlaylistFormState())
    }

    fun onNameChanged(name: String) {
        when (val state = _state.value) {
            is AddToPlaylistState.PendingNewName -> {
                savedStateHandle[KEY_NAME] = name
                _state.value =
                    AddToPlaylistState.PendingNewName(validatedForm(state.formState, name))
            }
            // Keep edits made while creating, so they aren't lost if it fails
            is AddToPlaylistState.Creating ->
                _state.value = AddToPlaylistState.Creating(validatedForm(state.formState, name))

            else -> {}
        }
    }

    /** Creates a playlist with the name in the form, containing the pending item or items. */
    fun submitNewPlaylist() {
        val state = _state.value as? AddToPlaylistState.PendingNewName ?: return
        val request = pendingRequest() ?: return reset()
        val name = state.formState.name
        val nameError = validateName(name)
        if (nameError != null) {
            _state.value = AddToPlaylistState.PendingNewName(
                state.formState.copy(nameError = nameError, formError = null)
            )
            return
        }
        _state.value = AddToPlaylistState.Creating(
            state.formState.copy(nameError = null, formError = null)
        )
        viewModelScope.launch {
            val result: Result<AddToPlaylistEvent?> = try {
                withContext(dispatchers.io) {
                    if (repository.existsPlaylist(name)) {
                        Result.success(null)
                    } else {
                        val info = PlaylistInfo(0, name, System.currentTimeMillis())
                        Result.success(writeToNew(request, info))
                    }
                }
            } catch (e: IOException) {
                Log.w(TAG, "Failed to create playlist", e)
                Result.failure(e)
            }
            val success = result.getOrNull()
            if (success != null) {
                reset()
                _events.value = Event(success)
            } else {
                val form = (_state.value as? AddToPlaylistState.Creating)?.formState
                    ?: state.formState
                savedStateHandle[KEY_NAME] = form.name
                _state.value = AddToPlaylistState.PendingNewName(
                    if (result.isFailure) {
                        form.copy(formError = StringResource(R.string.error_create_playlist))
                    } else {
                        form.copy(nameError = StringResource(R.string.error_playlist_exists))
                    }
                )
            }
        }
    }

    /**
     * Ends the flow while it waits for the user. While a write is in progress this does nothing,
     * as its result is reported anyway.
     */
    fun cancel() {
        when (_state.value) {
            AddToPlaylistState.LoadingPlaylists,
            is AddToPlaylistState.PendingSelection,
            is AddToPlaylistState.PendingNewName -> reset()

            else -> {}
        }
    }

    private fun start(item: PlaylistItem, isSong: Boolean) {
        if (_state.value != AddToPlaylistState.Idle) return
        savedStateHandle[KEY_ITEM] = item
        savedStateHandle[KEY_IS_SONG] = isSong
        loadPlaylists()
    }

    private fun loadPlaylists() {
        savedStateHandle[KEY_STEP] = STEP_SELECTION
        _state.value = AddToPlaylistState.LoadingPlaylists
        val move = (pendingRequest() as? Request.Move)?.move
        loadJob = viewModelScope.launch {
            try {
                val playlists = withContext(dispatchers.io) { repository.getPlaylists() }
                    // The items are already in the playlist they are moved from
                    .filter { it.id != move?.playlistId }
                    .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
                _state.value =
                    AddToPlaylistState.PendingSelection(playlists, isMove = move != null)
            } catch (e: IOException) {
                Log.w(TAG, "Failed to read playlists", e)
                reset()
                _events.value =
                    Event(AddToPlaylistEvent.Error(StringResource(R.string.error_reading_playlists)))
            }
        }
    }

    private fun restore() {
        if (pendingRequest() == null) return
        when (savedStateHandle.get<String>(KEY_STEP)) {
            STEP_SELECTION -> loadPlaylists()
            STEP_NEW_NAME -> {
                val name = savedStateHandle.get<String>(KEY_NAME).orEmpty()
                _state.value = AddToPlaylistState.PendingNewName(CreatePlaylistFormState(name))
            }

            else -> reset()
        }
    }

    private fun reset() {
        loadJob?.cancel()
        loadJob = null
        savedStateHandle.remove<PlaylistItem>(KEY_ITEM)
        savedStateHandle.remove<Boolean>(KEY_IS_SONG)
        savedStateHandle.remove<PlaylistItemsMove>(KEY_MOVE)
        savedStateHandle.remove<String>(KEY_STEP)
        savedStateHandle.remove<String>(KEY_NAME)
        _state.value = AddToPlaylistState.Idle
    }

    private fun pendingRequest(): Request? {
        val move: PlaylistItemsMove? = savedStateHandle[KEY_MOVE]
        if (move != null) return Request.Move(move)
        val item: PlaylistItem = savedStateHandle[KEY_ITEM] ?: return null
        return Request.Add(item, savedStateHandle.get<Boolean>(KEY_IS_SONG) == true)
    }

    /** Returns the event to send on success, or `null` if the playlist does not exist. */
    private suspend fun write(request: Request, playlist: PlaylistInfo): AddToPlaylistEvent? =
        when (request) {
            is Request.Add ->
                if (repository.addItemToPlaylist(playlist.id, request.item)) {
                    AddToPlaylistEvent.Added(addedMessage(playlist.name, request.isSong))
                } else {
                    null
                }

            is Request.Move ->
                repository.moveItems(request.move, playlist.id)
                    ?.let { count -> movedEvent(request.move, count) }
        }

    /** Creates a playlist and returns the event to send. */
    private suspend fun writeToNew(request: Request, info: PlaylistInfo): AddToPlaylistEvent =
        when (request) {
            is Request.Add -> {
                val created = repository.addPlaylist(info, listOf(request.item))
                AddToPlaylistEvent.Added(addedMessage(created.name, request.isSong))
            }

            is Request.Move ->
                movedEvent(request.move, repository.moveItemsToNewPlaylist(request.move, info))
        }

    private fun validateName(name: String): StringResource? =
        if (name.isBlank()) StringResource(R.string.error_empty_field) else null

    private fun validatedForm(form: CreatePlaylistFormState, name: String) =
        form.copy(name = name, nameError = validateName(name), formError = null)

    private fun addedMessage(playlistName: String, isSong: Boolean): UiText = StringResource(
        if (isSong) R.string.song_added_to_playlist else R.string.item_added_to_playlist,
        playlistName
    )

    private fun movedEvent(move: PlaylistItemsMove, count: Int) = AddToPlaylistEvent.Moved(
        QuantityStringResource(R.plurals.count_moved_items, count, count),
        move
    )
}

sealed interface AddToPlaylistState {
    data object Idle : AddToPlaylistState
    data object LoadingPlaylists : AddToPlaylistState

    /** The playlists to choose from, sorted by name, to add an item or, if [isMove], move items. */
    data class PendingSelection(
        val playlists: List<PlaylistInfo>,
        val isMove: Boolean = false,
    ) : AddToPlaylistState

    /** Writing to a selected playlist. */
    data object InProgress : AddToPlaylistState
    data class PendingNewName(val formState: CreatePlaylistFormState) : AddToPlaylistState
    data class Creating(val formState: CreatePlaylistFormState) : AddToPlaylistState
}

sealed interface AddToPlaylistEvent {
    val message: UiText

    data class Added(override val message: UiText) : AddToPlaylistEvent
    data class Moved(
        override val message: UiText,
        val move: PlaylistItemsMove,
    ) : AddToPlaylistEvent

    data class Error(override val message: UiText) : AddToPlaylistEvent
}
