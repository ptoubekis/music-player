package com.ptoubekis.musicplayer.viewmodels

import android.util.Log
import androidx.fragment.app.Fragment
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.map
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.fragment.NavHostFragment
import com.ptoubekis.musicplayer.DispatcherProvider
import com.ptoubekis.musicplayer.R
import com.ptoubekis.musicplayer.SearchUtils
import com.ptoubekis.musicplayer.data.PlaylistItem
import com.ptoubekis.musicplayer.data.SearchResults
import com.ptoubekis.musicplayer.repositories.LibraryRepository
import com.ptoubekis.musicplayer.repositories.PlaylistRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

class SearchViewModel(
    private val playlistRepository: PlaylistRepository,
    private val libraryRepository: LibraryRepository,
    dispatcherProvider: DispatcherProvider,
) : ViewModel() {

    private val _searchResults = MutableLiveData<SearchResults?>()
    val searchResults: LiveData<SearchResults?> = _searchResults
    private val _searchState = MutableLiveData<SearchState>(SearchState.Idle)
    val searchState: LiveData<SearchState> = _searchState

    /** The names of all playlists by id, for showing the playlist of each playlist result. */
    val playlistNames: LiveData<Map<Long, String>> by lazy {
        playlistRepository.getPlaylistsObservable().map { playlists ->
            playlists.associate { it.id to it.name }
        }
    }

    private val queries = MutableStateFlow<String?>(null)
    private var databaseListenerJob: Job? = null

    private var mainDispatcher = dispatcherProvider.main
    private var ioDispatcher = dispatcherProvider.io
    private var defaultDispatcher = dispatcherProvider.default

    companion object {
        const val TAG: String = "SearchViewModel"

        val FACTORY: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = appContainer
                SearchViewModel(
                    container.playlistRepository,
                    container.libraryRepository,
                    container.dispatchers
                )
            }
        }

        /**
         * Returns the view model scoped to the search destination's back stack entry, which is
         * shared by the search fragment and the results fragments above it. A new search starts
         * with a new view model, while navigating back to the search keeps its state.
         *
         * @param fragment the search fragment, or a fragment above it in the back stack
         */
        @JvmStatic
        fun forSearchDestination(fragment: Fragment): SearchViewModel {
            val searchEntry = NavHostFragment.findNavController(fragment)
                .getBackStackEntry(R.id.searchFragment)
            return ViewModelProvider(searchEntry, FACTORY)[SearchViewModel::class.java]
        }
    }

    init {
        viewModelScope.launch(mainDispatcher) {
            queries.collectLatest { query ->
                if (query != null) {
                    performSearch(query)
                } else {
                    databaseListenerJob?.cancelAndJoin()
                    _searchResults.value = null
                }
            }
        }
    }

    private suspend fun performSearch(query: String) {
        _searchState.value = SearchState.Pending
        databaseListenerJob?.cancelAndJoin()

        val searchResults = SearchResults(query)
        val query = SearchUtils.normalize(query)
        val tokens = query.split(" ".toRegex()).dropLastWhile { it.isEmpty() }
        // Search in library (songs in the device)
        val albums = libraryRepository.currentAlbums
        // Taken on the main thread, as the repository requires, and used in the background
        val songMatcher = libraryRepository.songMatcher
        // Off the main thread, as it normalizes the title and artist of every song
        withContext(defaultDispatcher) {
            for (album in albums) {
                // Stops early when a newer query cancels this search
                ensureActive()
                for (song in album.songList) {
                    var foundAll = true
                    val title: String? = SearchUtils.normalize(song.title)
                    val artist: String? = SearchUtils.normalize(song.artist)
                    for (t in tokens) {
                        if (!contains(title, t) && !contains(artist, t)) {
                            foundAll = false
                            break
                        }
                    }
                    if (foundAll) {
                        searchResults.addLibraryResult(song)
                    }
                }
            }
        }
        // Search in playlists
        val playlistItemList: List<PlaylistItem>? = try {
            withContext(ioDispatcher) {
                playlistRepository.getAllPlaylistItems()
            }
        } catch (e: IOException) {
            Log.w(TAG, e)
            null
        }
        if (playlistItemList != null) {
            // Off the main thread, as it matches and normalizes every playlist item
            withContext(defaultDispatcher) {
                val items = songMatcher.fillSongInfo(playlistItemList)
                ensureActive()
                for (item in items) {
                    val title = SearchUtils.normalize(item.title)
                    val artist = SearchUtils.normalize(item.artist)
                    val notes = SearchUtils.normalize(item.notes)
                    var foundAll = true
                    for (t in tokens) {
                        if (!(contains(title, t) || contains(artist, t) || contains(notes, t))) {
                            foundAll = false
                            break
                        }
                    }
                    if (foundAll) {
                        searchResults.addPlaylistResult(item)
                    }
                }
            }
        }
        _searchResults.value = searchResults
        val playlistResults = searchResults.playlistResults
        if (playlistResults.isNotEmpty()) {
            val ids = playlistResults.map { it.id }
            launchDatabaseListenerJob(ids)
        }
        _searchState.value = SearchState.Success
    }

    /**
     * Keeps the playlist results with the given [ids] up to date with the database. Observes all
     * playlist items and keeps those of the results, because a query with the ids as SQL variables
     * fails on Android 11 and below when there are more than 999 of them.
     */
    private fun launchDatabaseListenerJob(ids: List<Long>) {
        val idSet = ids.toHashSet()
        databaseListenerJob = viewModelScope.launch(mainDispatcher) {
            playlistRepository.observeAllPlaylistItems()
                .map { items -> items.filter { it.id in idSet } }
                .catch { e ->
                    // Stop updating, but keep the results that are already shown
                    if (e is IOException) Log.w(TAG, e) else throw e
                }
                .collectLatest { updatePlaylistItems(it) }
        }
    }

    fun search(query: String) {
        queries.value = query
    }

    /**
     * Replaces each playlist result with its row in [playlistItems], whatever its type, so that
     * edited and moved items are up to date, and removes the results that are not in
     * [playlistItems], which have been deleted.
     */
    private fun updatePlaylistItems(playlistItems: List<PlaylistItem>) {
        val searchResults = _searchResults.value ?: return
        // Local items take the song's information, as in the search
        // Constant time per item, so it stays on the main thread
        val updatedItems = libraryRepository.songMatcher.fillSongInfo(playlistItems)
            .associateBy { it.id }
        val iterator = searchResults.playlistResults.listIterator()
        while (iterator.hasNext()) {
            val updatedItem = updatedItems[iterator.next().id]
            if (updatedItem == null) {
                iterator.remove()
            } else {
                iterator.set(updatedItem)
            }
        }
        _searchResults.value = searchResults
    }

    private fun contains(text: String?, search: String): Boolean {
        return text != null && text.contains(search)
    }

    fun clearSearch() {
        queries.value = null
    }

    sealed interface SearchState {
        object Idle : SearchState
        object Success : SearchState
        object Pending : SearchState
    }
}
