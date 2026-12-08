package com.ptoubekis.musicplayer.viewmodels

import android.util.Log
import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.lifecycle.MutableLiveData
import com.ptoubekis.musicplayer.TestDispatcherProvider
import com.ptoubekis.musicplayer.data.Album
import com.ptoubekis.musicplayer.data.PlaylistInfo
import com.ptoubekis.musicplayer.data.PlaylistItem
import com.ptoubekis.musicplayer.data.Song
import com.ptoubekis.musicplayer.data.SongMatcher
import com.ptoubekis.musicplayer.repositories.LibraryRepository
import com.ptoubekis.musicplayer.repositories.PlaylistRepository
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.mockito.MockedStatic
import org.mockito.Mockito.mock
import org.mockito.Mockito.mockStatic
import org.mockito.kotlin.whenever
import java.io.IOException

class SearchViewModelTest {

    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    private lateinit var logMock: MockedStatic<Log>
    private lateinit var libraryRepository: LibraryRepository
    private lateinit var playlistRepository: PlaylistRepository
    private lateinit var viewModel: SearchViewModel

    private val dispatcherProvider = TestDispatcherProvider()
    private val scheduler = dispatcherProvider.testDispatcher.scheduler

    @Before
    fun setUp() {
        logMock = mockStatic(Log::class.java)
        libraryRepository = mock(LibraryRepository::class.java)
        playlistRepository = mock(PlaylistRepository::class.java)
        whenever(libraryRepository.currentAlbums).thenReturn(emptyList())
        // Leave the playlist items unchanged, as if no local item matches a song in the library
        // No song in the library, so the search leaves the playlist items unchanged
        whenever(libraryRepository.songMatcher).thenReturn(SongMatcher(emptyList()))
        viewModel = SearchViewModel(playlistRepository, libraryRepository, dispatcherProvider)
    }

    @After
    fun tearDown() {
        logMock.close()
    }

    private fun albumOf(song: Song): Album {
        val album = Album(song.albumId, song.artist, "Test Album")
        album.addSong(song)
        return album
    }

    @Test
    fun initialState_isIdleAndNullResults() {
        assertNull(viewModel.searchResults.value)
        assertEquals(SearchViewModel.SearchState.Idle, viewModel.searchState.value)
    }

    @Test
    fun search_matchingLibrarySong_updatesResultsAndSuccessState() = runTest {
        val song = Song(1, "Test Song", 2000, 1L, null, "Test Song", "Test Artist", 1L)
        whenever(libraryRepository.currentAlbums).thenReturn(listOf(albumOf(song)))
        whenever(playlistRepository.getAllPlaylistItems()).thenReturn(mutableListOf())

        viewModel.search("Test")
        scheduler.advanceUntilIdle()

        assertEquals(SearchViewModel.SearchState.Success, viewModel.searchState.value)
        val results = viewModel.searchResults.value
        assertNotNull(results)
        assertEquals(1, results?.libraryResults?.size)
        assertEquals("Test Song", results?.libraryResults?.get(0)?.title)
    }

    @Test
    fun search_matchingPlaylistItem_updatesResultsAndSuccessState() = runTest {
        val playlistItem = PlaylistItem.Builder()
            .setId(1L)
            .setTitle("Playlist Song")
            .setArtist("Playlist Artist")
            .setType(PlaylistItem.TYPE_EXTERNAL)
            .build()

        whenever(playlistRepository.getAllPlaylistItems()).thenReturn(mutableListOf(playlistItem))
        whenever(playlistRepository.observeAllPlaylistItems()).thenReturn(
            flowOf(
                listOf(
                    playlistItem
                )
            )
        )

        viewModel.search("Playlist")
        scheduler.advanceUntilIdle()

        assertEquals(SearchViewModel.SearchState.Success, viewModel.searchState.value)
        val results = viewModel.searchResults.value
        assertNotNull(results)
        assertEquals(1, results?.playlistResults?.size)
        assertEquals("Playlist Song", results?.playlistResults?.get(0)?.title)
    }

    @Test
    fun search_matchingPlaylistItem_databaseUpdate_updatesResultsAndSuccessState() = runTest {
        val playlistItem = PlaylistItem.Builder()
            .setId(1L)
            .setTitle("Playlist Song")
            .setArtist("Playlist Artist")
            .setType(PlaylistItem.TYPE_EXTERNAL)
            .build()

        val playlistItem2 = PlaylistItem.Builder()
            .setId(1L)
            .setTitle("Song")
            .setArtist("Artist")
            .setType(PlaylistItem.TYPE_EXTERNAL)
            .build()

        whenever(playlistRepository.getAllPlaylistItems()).thenReturn(mutableListOf(playlistItem))
        whenever(playlistRepository.observeAllPlaylistItems()).thenReturn(
            flowOf(
                listOf(
                    playlistItem2
                )
            )
        )

        viewModel.search("Playlist")
        scheduler.advanceUntilIdle()

        assertEquals(SearchViewModel.SearchState.Success, viewModel.searchState.value)
        val results = viewModel.searchResults.value
        assertNotNull(results)
        assertEquals(1, results?.playlistResults?.size)
        assertEquals(playlistItem2.title, results?.playlistResults?.get(0)?.title)
    }

    @Test
    fun search_playlistRepositoryIOException_handlesGracefully() = runTest {
        whenever(playlistRepository.getAllPlaylistItems()).thenThrow(IOException("Database error"))

        viewModel.search("error")
        scheduler.advanceUntilIdle()

        assertEquals(SearchViewModel.SearchState.Success, viewModel.searchState.value)
        val results = viewModel.searchResults.value
        assertNotNull(results)
        assertEquals(0, results?.playlistResults?.size)
    }

    @Test
    fun clearSearch_resetsResults() = runTest {
        val song = Song(1, "Test Song", 2000, 1L, null, "Test Song", "Test Artist", 1L)
        whenever(libraryRepository.currentAlbums).thenReturn(listOf(albumOf(song)))
        whenever(playlistRepository.getAllPlaylistItems()).thenReturn(mutableListOf())

        viewModel.search("Test")
        scheduler.advanceUntilIdle()
        assertNotNull(viewModel.searchResults.value)

        viewModel.clearSearch()
        scheduler.advanceUntilIdle()
        assertNull(viewModel.searchResults.value)
    }

    @Test
    fun search_multipleRequests_getResultsForLatestQuery() = runTest {
        val playlistItem = PlaylistItem.Builder()
            .setId(1L)
            .setTitle("Playlist Song")
            .setArtist("Playlist Artist")
            .setType(PlaylistItem.TYPE_EXTERNAL)
            .build()

        whenever(playlistRepository.getAllPlaylistItems()).thenReturn(mutableListOf(playlistItem))
        whenever(playlistRepository.observeAllPlaylistItems()).thenReturn(
            flowOf(
                listOf(
                    playlistItem
                )
            )
        )

        viewModel.search("First Search")
        viewModel.search("Playlist")
        scheduler.advanceUntilIdle()

        assertEquals(SearchViewModel.SearchState.Success, viewModel.searchState.value)
        val results = viewModel.searchResults.value
        assertNotNull(results)
        assertEquals(1, results?.playlistResults?.size)
        assertEquals(playlistItem.title, results?.playlistResults?.get(0)?.title)
    }

    private fun playlistItem(
        id: Long,
        title: String,
        type: Int = PlaylistItem.TYPE_EXTERNAL,
        playlistId: Long = 1L
    ): PlaylistItem = PlaylistItem.Builder()
        .setId(id)
        .setTitle(title)
        .setArtist("Artist")
        .setType(type)
        .setPlaylistId(playlistId)
        .build()

    @Test
    fun search_databaseUpdate_ignoresItemsNotInResults() = runTest {
        val match = playlistItem(1L, "Playlist Song")
        val other = playlistItem(2L, "Other")
        whenever(playlistRepository.getAllPlaylistItems()).thenReturn(mutableListOf(match, other))
        whenever(playlistRepository.observeAllPlaylistItems()).thenReturn(
            flowOf(listOf(match, other))
        )

        viewModel.search("Playlist")
        scheduler.advanceUntilIdle()

        assertEquals(listOf(1L), viewModel.searchResults.value?.playlistResults?.map { it.id })
    }

    @Test
    fun search_databaseUpdate_movedLocalItemTakesNewPlaylist() = runTest {
        val item = playlistItem(1L, "Playlist Song", PlaylistItem.TYPE_LOCAL, playlistId = 1L)
        val moved = playlistItem(1L, "Playlist Song", PlaylistItem.TYPE_LOCAL, playlistId = 2L)
        whenever(playlistRepository.getAllPlaylistItems()).thenReturn(mutableListOf(item))
        whenever(playlistRepository.observeAllPlaylistItems()).thenReturn(flowOf(listOf(moved)))

        viewModel.search("Playlist")
        scheduler.advanceUntilIdle()

        assertEquals(2L, viewModel.searchResults.value?.playlistResults?.get(0)?.playlistId)
    }

    @Test
    fun search_databaseUpdate_removesDeletedItems() = runTest {
        val kept = playlistItem(1L, "Playlist Song")
        val deleted = playlistItem(2L, "Playlist Other")
        whenever(playlistRepository.getAllPlaylistItems()).thenReturn(mutableListOf(kept, deleted))
        whenever(playlistRepository.observeAllPlaylistItems()).thenReturn(flowOf(listOf(kept)))

        viewModel.search("Playlist")
        scheduler.advanceUntilIdle()

        assertEquals(listOf(1L), viewModel.searchResults.value?.playlistResults?.map { it.id })
    }

    @Test
    fun search_databaseUpdateIOException_keepsResults() = runTest {
        val item = playlistItem(1L, "Playlist Song")
        whenever(playlistRepository.getAllPlaylistItems()).thenReturn(mutableListOf(item))
        whenever(playlistRepository.observeAllPlaylistItems()).thenReturn(
            flow { throw IOException("Database error") }
        )

        viewModel.search("Playlist")
        scheduler.advanceUntilIdle()

        assertEquals(SearchViewModel.SearchState.Success, viewModel.searchState.value)
        assertEquals(listOf(1L), viewModel.searchResults.value?.playlistResults?.map { it.id })
    }

    @Test
    fun search_localPlaylistItem_takesInfoOfMatchingSong() = runTest {
        val song = Song(1, "01 Song Full", 2000, 7L, null, "Library Title", "Library Artist", 1L)
        val albums = listOf(albumOf(song))
        whenever(libraryRepository.currentAlbums).thenReturn(albums)
        whenever(libraryRepository.songMatcher).thenReturn(SongMatcher(albums))
        val item = PlaylistItem.Builder()
            .setId(1L)
            .setTitle("Old title")
            .setArtist("Old artist")
            .setMediaId(7L)
            .setType(PlaylistItem.TYPE_LOCAL)
            .build()
        whenever(playlistRepository.getAllPlaylistItems()).thenReturn(mutableListOf(item))
        whenever(playlistRepository.observeAllPlaylistItems()).thenReturn(flowOf(listOf(item)))

        // Matches the song's title, which the item takes, rather than the item's own title
        viewModel.search("library")
        scheduler.advanceUntilIdle()

        val result = viewModel.searchResults.value?.playlistResults?.single()
        assertEquals("Library Title", result?.title)
        assertEquals("Library Artist", result?.artist)
    }

    @Test
    fun playlistNames_mapsPlaylistIdsToNames() {
        val playlists = MutableLiveData(listOf(PlaylistInfo(1L, "Rock", 0L), PlaylistInfo(2L, "Jazz", 0L)))
        whenever(playlistRepository.getPlaylistsObservable()).thenReturn(playlists)

        val names = viewModel.playlistNames
        names.observeForever { }

        assertEquals(mapOf(1L to "Rock", 2L to "Jazz"), names.value)
    }
}
