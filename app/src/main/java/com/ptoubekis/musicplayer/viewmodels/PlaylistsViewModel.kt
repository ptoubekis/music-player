package com.ptoubekis.musicplayer.viewmodels

import android.net.Uri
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
import com.ptoubekis.musicplayer.R
import com.ptoubekis.musicplayer.StringResource
import com.ptoubekis.musicplayer.UiText
import com.ptoubekis.musicplayer.data.Event
import com.ptoubekis.musicplayer.data.PlaylistInfo
import com.ptoubekis.musicplayer.data.PlaylistItem
import com.ptoubekis.musicplayer.data.PlaylistWrapper
import com.ptoubekis.musicplayer.repositories.PlaylistImportExportRepository
import com.ptoubekis.musicplayer.repositories.PlaylistRepository
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

class PlaylistsViewModel(
    private val repository: PlaylistRepository,
    private val importExportRepository: PlaylistImportExportRepository,
    private val savedStateHandle: SavedStateHandle,
    private val dispatchers: DispatcherProvider
) : ViewModel() {
    companion object {
        private const val TAG = "PlaylistsViewModel"
        private const val KEY_PLAYLISTS_TO_EXPORT = "playlists_to_export"
        private const val KEY_SELECTED_IDS = "selected_ids"

        @JvmField
        val FACTORY: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = appContainer
                PlaylistsViewModel(
                    container.playlistRepository,
                    container.playlistImportExportRepository,
                    createSavedStateHandle(),
                    container.dispatchers
                )
            }
        }
    }

    val playlists: LiveData<List<PlaylistInfo>> = repository.getPlaylistsWithTrackCountObservable()

    // Restored from the saved state, so the selection survives process death
    private val _selectedIds = MutableLiveData(
        savedStateHandle.get<LongArray>(KEY_SELECTED_IDS)?.toSet() ?: emptySet()
    )
    val selectedIds: LiveData<Set<Long>> = _selectedIds

    private val _deleteState = MutableLiveData<DeleteState>(DeleteState.Idle)
    val deleteState: LiveData<DeleteState> = _deleteState

    private val _deleteEvent = MutableLiveData<Event<DeleteEvent>>()
    val deleteEvent: LiveData<Event<DeleteEvent>> = _deleteEvent

    private val _renameState = MutableLiveData<RenameState>(RenameState.Idle)
    val renameState: LiveData<RenameState> = _renameState

    private val _renameEvent = MutableLiveData<Event<RenameEvent>>()
    val renameEvent: LiveData<Event<RenameEvent>> = _renameEvent
    private var pendingRenameCancellation = false

    private val _exportState = MutableLiveData<ExportState>(ExportState.Idle)
    val exportState: LiveData<ExportState> = _exportState

    private val _exportEvent = MutableLiveData<Event<ExportEvent>>()
    val exportEvent: LiveData<Event<ExportEvent>> = _exportEvent

    private val _importState = MutableLiveData<ImportState>(ImportState.Idle)
    val importState: LiveData<ImportState> = _importState

    private val _importEvent = MutableLiveData<Event<ImportEvent>>()
    val importEvent: LiveData<Event<ImportEvent>> = _importEvent

    private val _createPlaylistState =
        MutableLiveData<CreatePlaylistState>(CreatePlaylistState.Idle)
    val createPlaylistState: LiveData<CreatePlaylistState> = _createPlaylistState
    private var pendingCreateCancellation = false
    private val _createPlaylistEvent = MutableLiveData<Event<CreatePlaylistEvent>>()
    val createPlaylistEvent: LiveData<Event<CreatePlaylistEvent>> = _createPlaylistEvent

    fun hasPendingOperations(): Boolean {
        return deleteState.value is DeleteState.InProgress ||
                renameState.value is RenameState.InProgress ||
                exportState.value is ExportState.InProgress ||
                importState.value is ImportState.InProgress ||
                importState.value is ImportState.InProgress2 ||
                createPlaylistState.value is CreatePlaylistState.InProgress
    }

    fun goToPendingRename(playlistId: Long, oldName: String) {
        if (_renameState.value is RenameState.Idle) {
            _renameState.value =
                RenameState.PendingName(RenameFormState(playlistId, oldName, oldName))
        }
    }

    fun onRenameFormNameChanged(name: String) {
        when (val state = _renameState.value) {
            is RenameState.PendingName ->
                _renameState.value = RenameState.PendingName(validatedRenameForm(state.formState, name))
            // Keep edits made while renaming, so they aren't lost if it fails
            is RenameState.InProgress ->
                _renameState.value = RenameState.InProgress(validatedRenameForm(state.formState, name))
            else -> {}
        }
    }

    private fun validateRenameName(name: String, oldName: String): StringResource? = when {
        name.isBlank() -> StringResource(R.string.error_empty_field)
        name == oldName -> StringResource(R.string.error_playlist_same_name)
        else -> null
    }

    private fun validatedRenameForm(form: RenameFormState, name: String): RenameFormState =
        form.copy(name = name, nameError = validateRenameName(name, form.oldName), formError = null)

    fun cancelRename() {
        when (_renameState.value) {
            is RenameState.PendingName -> _renameState.value = RenameState.Idle
            is RenameState.InProgress -> pendingRenameCancellation = true
            else -> {}
        }
    }

    fun submitRename() {
        val state = _renameState.value
        if (state !is RenameState.PendingName) return
        val form = state.formState
        val newName = form.name
        // Validate
        val nameError = validateRenameName(newName, form.oldName)
        if (nameError != null) {
            _renameState.value =
                RenameState.PendingName(form.copy(nameError = nameError, formError = null))
            return
        }
        val submittedForm = form.copy(nameError = null, formError = null)
        _renameState.value = RenameState.InProgress(submittedForm)
        viewModelScope.launch {
            var exists = false
            var success = false
            try {
                exists = withContext(dispatchers.io) {
                    repository.existsPlaylist(newName)
                }
                if (!exists) {
                    success = withContext(dispatchers.io) {
                        repository.renamePlaylist(form.playlistId, newName)
                    }
                }
            } catch (e: IOException) {
                Log.w(TAG, "Rename failed", e)
            }
            val cancelled = pendingRenameCancellation
            pendingRenameCancellation = false
            // The form may have been edited while renaming
            val currentForm =
                (_renameState.value as? RenameState.InProgress)?.formState ?: submittedForm
            when {
                success -> {
                    _renameState.value = RenameState.Idle
                    _renameEvent.value = Event(RenameEvent.Success(form.playlistId))
                }
                cancelled -> {
                    // The dialog is gone, so report the failure as a message
                    val message = if (exists) {
                        StringResource(R.string.error_playlist_exists)
                    } else {
                        StringResource(R.string.rename_playlist_failed)
                    }
                    _renameState.value = RenameState.Idle
                    _renameEvent.value = Event(RenameEvent.Error(message))
                }
                exists -> {
                    _renameState.value = RenameState.PendingName(
                        currentForm.copy(nameError = StringResource(R.string.error_playlist_exists))
                    )
                }
                else -> {
                    _renameState.value = RenameState.PendingName(
                        currentForm.copy(formError = StringResource(R.string.rename_playlist_failed))
                    )
                }
            }
        }
    }

    fun toggleSelection(id: Long) {
        val current = _selectedIds.value ?: emptySet()
        val next = current.toMutableSet()
        if (!next.add(id)) {
            next.remove(id)
        }
        updateSelectedIds(next)
    }

    fun setSelectedIds(ids: Collection<Long>) {
        updateSelectedIds(ids.toSet())
    }

    fun clearSelection() {
        updateSelectedIds(emptySet())
    }

    private fun updateSelectedIds(ids: Set<Long>) {
        savedStateHandle[KEY_SELECTED_IDS] = ids.toLongArray()
        _selectedIds.value = ids
    }

    fun deletePlaylists(ids: Collection<Long>) {
        if (ids.isEmpty()) return

        val idsToDelete = ids.toList()

        _deleteState.value = DeleteState.InProgress
        viewModelScope.launch {
            val event = try {
                val deletedCount = withContext(dispatchers.io) {
                    repository.deletePlaylists(idsToDelete)
                }
                DeleteEvent.Success(
                    deletedCount = deletedCount
                )
            } catch (e: IOException) {
                Log.w(TAG, "Delete failed", e)
                DeleteEvent.Error
            }
            _deleteState.value = DeleteState.Idle
            _deleteEvent.value = Event(event)
        }
    }

    /** Kept in the saved state, so the selection survives process death while the file picker is open. */
    fun setPlaylistsToExport(ids: Collection<Long>) {
        savedStateHandle[KEY_PLAYLISTS_TO_EXPORT] = ids.toLongArray()
    }

    fun cancelExport() {
        savedStateHandle.remove<LongArray>(KEY_PLAYLISTS_TO_EXPORT)
    }

    fun exportPlaylists(uri: Uri) {
        if (_exportState.value is ExportState.InProgress) {
            // The picker has already created the file
            viewModelScope.launch(dispatchers.io) { importExportRepository.deleteFile(uri) }
            return
        }
        val playlistIds = savedStateHandle.get<LongArray>(KEY_PLAYLISTS_TO_EXPORT)?.toList().orEmpty()
        savedStateHandle.remove<LongArray>(KEY_PLAYLISTS_TO_EXPORT)
        _exportState.value = ExportState.InProgress
        viewModelScope.launch {
            val event = try {
                withContext(dispatchers.io) {
                    // Load from the repository, as the observable list may not be loaded yet
                    // after process death
                    val playlistsToExport = playlistIds.mapNotNull { repository.findById(it) }
                    if (playlistsToExport.isEmpty()) {
                        // The picker has already created the file, so don't leave it behind empty
                        importExportRepository.deleteFile(uri)
                        throw IOException("No playlists to export")
                    }
                    val itemsMap = HashMap<Long, List<PlaylistItem>>()
                    for (playlist in playlistsToExport) {
                        val id = playlist.id
                        itemsMap[id] = repository.getItemsOfPlaylist(id)
                    }
                    importExportRepository.exportPlaylists(playlistsToExport, itemsMap, uri)
                    ExportEvent.Success(playlistsToExport.size)
                }
            } catch (e: IOException) {
                Log.w(TAG, "Export failed", e)
                ExportEvent.Error
            }
            _exportState.value = ExportState.Idle
            _exportEvent.value = Event(event)
        }
    }

    fun importPlaylists(uri: Uri) {
        val currentState = _importState.value
        if (currentState is ImportState.InProgress || currentState is ImportState.InProgress2) return
        _importState.value = ImportState.InProgress
        viewModelScope.launch {
            try {
                val wrapper = withContext(dispatchers.io) {
                    importExportRepository.importPlaylists(uri)
                }

                val existingPlaylistsWrapper = PlaylistWrapper()
                val nonExistingPlaylists = mutableListOf<Int>()
                // The names of nonExistingPlaylists. A repeat of one of them in the file is
                // handled like an existing playlist, so that it gets a suffix too.
                val newNames = mutableSetOf<String>()
                for (i in 0 until wrapper.playlistsCount) {
                    val playlistInfo = wrapper.getPlaylistAt(i)
                    val exists = playlistInfo.name in newNames || withContext(dispatchers.io) {
                        repository.existsPlaylist(playlistInfo.name)
                    }
                    if (exists) {
                        existingPlaylistsWrapper.add(
                            wrapper.getPlaylistAt(i),
                            wrapper.getItemsOfPlaylist(i)
                        )
                    } else {
                        nonExistingPlaylists.add(i)
                        newNames.add(playlistInfo.name)
                    }
                }

                var countFailed = 0
                for (i in nonExistingPlaylists) {
                    val playlistInfo = wrapper.getPlaylistAt(i)
                    val items = wrapper.getItemsOfPlaylist(i)
                    try {
                        withContext(dispatchers.io) {
                            repository.addPlaylist(playlistInfo, items)
                        }
                    } catch (e: IOException) {
                        Log.w(TAG, e)
                        countFailed++
                    }
                }

                val countImported = nonExistingPlaylists.size - countFailed
                if (!existingPlaylistsWrapper.isEmpty) {
                    // The result is reported once the user confirms or cancels
                    _importState.value = ImportState.PendingConfirmation(
                        existingPlaylistsWrapper, countImported, countFailed
                    )
                } else {
                    _importState.value = ImportState.Idle
                    emitImportResult(countImported, countFailed)
                }
            } catch (e: IOException) {
                Log.w(TAG, "Import failed", e)
                _importState.value = ImportState.Idle
                _importEvent.value =
                    Event(ImportEvent.Error(StringResource(R.string.error_import_playlists)))
            }
        }
    }

    fun confirmImportPlaylists() {
        val state = _importState.value
        if (state !is ImportState.PendingConfirmation) return
        _importState.value = ImportState.InProgress2
        viewModelScope.launch {
            try {
                val wrapper = state.existingPlaylists
                var countFailed = 0
                var countImported = 0
                for (index in 0 until wrapper.playlistsCount) {
                    val playlistInfo = wrapper.getPlaylistAt(index)
                    val originalName = playlistInfo.name
                    var newName: String? = null
                    try {
                        withContext(dispatchers.io) {
                            for (i in 1..50) {
                                val name = "$originalName-$i"
                                val exists = repository.existsPlaylist(name)
                                if (!exists) {
                                    newName = name
                                    break
                                }
                            }
                        }
                    } catch (e: IOException) {
                        Log.w(TAG, e)
                    }
                    var imported = false
                    if (newName != null) {
                        val items = wrapper.getItemsOfPlaylist(index)
                        val newPlaylist = PlaylistInfo(0, newName, playlistInfo.creationTime)
                        try {
                            withContext(dispatchers.io) {
                                repository.addPlaylist(newPlaylist, items)
                            }
                            imported = true
                        } catch (e: IOException) {
                            Log.w(TAG, e)
                        }
                    }
                    if (imported) {
                        countImported++
                    } else {
                        countFailed++
                    }
                }
                _importState.value = ImportState.Idle
                emitImportResult(
                    state.importedCount + countImported,
                    state.failedCount + countFailed
                )
            } catch (e: IOException) {
                Log.w(TAG, "Import existing failed", e)
                _importState.value = ImportState.Idle
                _importEvent.value =
                    Event(ImportEvent.Error(StringResource(R.string.error_import_playlists)))
            }
        }
    }

    fun cancelImportPlaylists() {
        val state = _importState.value
        if (state is ImportState.PendingConfirmation) {
            _importState.value = ImportState.Idle
            // Report what was imported before asking for confirmation
            if (state.importedCount > 0 || state.failedCount > 0) {
                emitImportResult(state.importedCount, state.failedCount)
            }
        }
    }

    private fun emitImportResult(importedCount: Int, failedCount: Int) {
        _importEvent.value = if (failedCount > 0) {
            Event(ImportEvent.StoreError(importedCount, failedCount))
        } else {
            Event(ImportEvent.Success(importedCount))
        }
    }

    fun goToPendingCreatePlaylist() {
        if (_createPlaylistState.value is CreatePlaylistState.Idle) {
            _createPlaylistState.value =
                CreatePlaylistState.PendingPlaylistName(CreatePlaylistFormState())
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

    fun onCreateFormNameChanged(name: String) {
        when (val prevState = _createPlaylistState.value) {
            is CreatePlaylistState.PendingPlaylistName -> _createPlaylistState.value =
                CreatePlaylistState.PendingPlaylistName(validatedCreateForm(prevState.formState, name))
            // Keep edits made while saving, so they aren't lost if it fails
            is CreatePlaylistState.InProgress -> _createPlaylistState.value =
                CreatePlaylistState.InProgress(validatedCreateForm(prevState.formState, name))
            else -> {}
        }
    }

    private fun validateCreateName(name: String): StringResource? =
        if (name.isBlank()) StringResource(R.string.error_empty_field) else null

    private fun validatedCreateForm(form: CreatePlaylistFormState, name: String): CreatePlaylistFormState =
        form.copy(name = name, nameError = validateCreateName(name), formError = null)

    /** The name currently in the form, which may have been edited while saving. */
    private fun currentCreateFormName(submittedName: String): String =
        (_createPlaylistState.value as? CreatePlaylistState.InProgress)?.formState?.name
            ?: submittedName

    fun submitCreatePlaylist() {
        val state = _createPlaylistState.value
        if (state !is CreatePlaylistState.PendingPlaylistName) return
        // Validate
        val name = state.formState.name
        val nameError = validateCreateName(name)
        if (nameError != null) {
            _createPlaylistState.value =
                CreatePlaylistState.PendingPlaylistName(CreatePlaylistFormState(name, nameError, null))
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
                    if (exists) {
                        val errorText = StringResource(R.string.error_playlist_exists)
                        if (pendingCreateCancellation) {
                            pendingCreateCancellation = false
                            _createPlaylistState.value = CreatePlaylistState.Idle
                            _createPlaylistEvent.value = Event(CreatePlaylistEvent.Error(
                                errorText
                            ))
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
                        createPlaylist(name)
                    }
                } catch (e: IOException) {
                    Log.w(TAG, e)
                    pendingCreateCancellation = false
                    _createPlaylistState.value = CreatePlaylistState.Idle
                    _createPlaylistEvent.value = Event(CreatePlaylistEvent.Error(
                        StringResource(R.string.error_create_playlist)
                    ))
                }
            }
        }
    }

    private suspend fun createPlaylist(name: String) {
        val time = System.currentTimeMillis()
        try {
            withContext(dispatchers.io) {
                repository.createPlaylist(name, time)
            }
            pendingCreateCancellation = false
            _createPlaylistState.value = CreatePlaylistState.Idle
            _createPlaylistEvent.value = Event(CreatePlaylistEvent.Success(name))
        } catch (e: IOException) {
            Log.w(TAG, e)
            val errorText = StringResource(R.string.error_fail_save_playlist)
            if (pendingCreateCancellation) {
                pendingCreateCancellation = false
                _createPlaylistState.value = CreatePlaylistState.Idle
                _createPlaylistEvent.value = Event(CreatePlaylistEvent.Error(errorText))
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
}

sealed interface DeleteState {
    data object Idle : DeleteState
    data object InProgress : DeleteState
}

sealed interface DeleteEvent {
    data class Success(
        val deletedCount: Int
    ) : DeleteEvent

    data object Error : DeleteEvent
}

data class RenameFormState(
    val playlistId: Long,
    val oldName: String,
    val name: String,
    val nameError: UiText? = null,
    val formError: UiText? = null,
)

sealed interface RenameState {
    data object Idle : RenameState
    data class PendingName(val formState: RenameFormState) : RenameState
    data class InProgress(val formState: RenameFormState) : RenameState
}

sealed interface RenameEvent {
    data class Success(
        val playlistId: Long
    ) : RenameEvent

    data class Error(val message: UiText) : RenameEvent
}

sealed interface ExportState {
    data object Idle : ExportState
    data object InProgress : ExportState
}

sealed interface ExportEvent {
    data class Success(
        val count: Int
    ) : ExportEvent

    data object Error : ExportEvent
}

sealed interface CreatePlaylistEvent {
    data class Success(val name: String) : CreatePlaylistEvent
    data class Error(val message: UiText) : CreatePlaylistEvent
}

sealed interface ImportState {
    data object Idle : ImportState
    data object InProgress : ImportState
    data class PendingConfirmation(
        val existingPlaylists: PlaylistWrapper,
        val importedCount: Int = 0,
        val failedCount: Int = 0
    ) : ImportState {
        fun getExistingPlaylistsCount(): Int {
            return existingPlaylists.playlistsCount
        }
    }

    data object InProgress2 : ImportState
}

sealed interface ImportEvent {
    data class Success(val count: Int) : ImportEvent
    data class StoreError(val importedCount: Int, val failedCount: Int) : ImportEvent
    data class Error(val message: UiText) : ImportEvent
}