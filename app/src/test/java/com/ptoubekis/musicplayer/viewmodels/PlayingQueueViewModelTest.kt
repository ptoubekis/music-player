package com.ptoubekis.musicplayer.viewmodels

import android.util.Log
import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import com.ptoubekis.musicplayer.R
import com.ptoubekis.musicplayer.StringResource
import com.ptoubekis.musicplayer.TestDispatcherProvider
import com.ptoubekis.musicplayer.UiText
import com.ptoubekis.musicplayer.data.PlaylistInfo
import com.ptoubekis.musicplayer.data.PlaylistItem
import com.ptoubekis.musicplayer.data.QueueItem
import com.ptoubekis.musicplayer.data.Song
import com.ptoubekis.musicplayer.playback.PlaybackController
import com.ptoubekis.musicplayer.playback.PlaybackUnavailableException
import com.ptoubekis.musicplayer.repositories.LibraryRepository
import com.ptoubekis.musicplayer.repositories.PlaylistRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.mockito.MockedStatic
import org.mockito.Mockito.mockStatic
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verifyBlocking
import org.mockito.kotlin.whenever
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class PlayingQueueViewModelTest {

    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    private lateinit var logMock: MockedStatic<Log>
    private lateinit var playlistRepository: PlaylistRepository
    private lateinit var libraryRepository: LibraryRepository
    private lateinit var playbackController: PlaybackController
    private lateinit var viewModel: PlayingQueueViewModel

    private val dispatcherProvider = TestDispatcherProvider()
    private val scheduler = dispatcherProvider.testDispatcher.scheduler
    private val queueFlow = MutableStateFlow<List<QueueItem>?>(null)

    private val playlist = PlaylistInfo(1L, "My Playlist", 0L)
    private val playlistItem = PlaylistItem.Builder()
        .setId(10L)
        .setTitle("Song")
        .setArtist("Artist")
        .setType(PlaylistItem.TYPE_LOCAL)
        .build()
    private val song = Song(1, "Song", 2000, 1L, null, "Song", "Artist", 1L)

    @Before
    fun setUp() {
        // viewModelScope runs on the main dispatcher
        Dispatchers.setMain(dispatcherProvider.testDispatcher)
        logMock = mockStatic(Log::class.java)
        playlistRepository = mock()
        libraryRepository = mock()
        playbackController = mock()
        whenever(playbackController.queueFlow).thenReturn(queueFlow)
        viewModel = PlayingQueueViewModel(
            playlistRepository,
            libraryRepository,
            playbackController,
            dispatcherProvider
        )
    }

    @After
    fun tearDown() {
        logMock.close()
        Dispatchers.resetMain()
    }

    private fun goToPendingConfirmation() {
        whenever { playlistRepository.getPlaylists() }.thenReturn(listOf(playlist))
        viewModel.goToPendingLoadPlaylistSelection()
        scheduler.advanceUntilIdle()
        viewModel.selectPlaylistToLoad(playlist)
    }

    private fun assertMessage(expectedResId: Int, message: UiText) {
        assertEquals(expectedResId, (message as StringResource).resId)
    }

    // Load playlist

    @Test
    fun loadPlaylist_goesThroughSelectionAndConfirmation() = runTest {
        whenever { playlistRepository.getPlaylists() }.thenReturn(listOf(playlist))

        viewModel.goToPendingLoadPlaylistSelection()
        scheduler.advanceUntilIdle()
        assertEquals(
            LoadPlaylistState.PendingSelection(listOf(playlist)),
            viewModel.loadPlaylistState.value
        )

        viewModel.selectPlaylistToLoad(playlist)
        assertEquals(
            LoadPlaylistState.PendingConfirmation(playlist),
            viewModel.loadPlaylistState.value
        )
    }

    @Test
    fun confirmLoadPlaylist_replacesQueueWithResolvedSongs() = runTest {
        val items = mutableListOf(playlistItem)
        whenever { playlistRepository.getItemsOfPlaylist(playlist.id) }.thenReturn(items)
        whenever(libraryRepository.resolveSongs(items)).thenReturn(listOf(song))
        goToPendingConfirmation()

        viewModel.confirmLoadPlaylist(playlist)
        scheduler.advanceUntilIdle()

        verifyBlocking(playbackController) { replaceQueue(listOf(song)) }
        assertEquals(LoadPlaylistState.Idle, viewModel.loadPlaylistState.value)
    }

    @Test
    fun confirmLoadPlaylist_readFails_sendsErrorAndDoesNotReplaceQueue() = runTest {
        whenever { playlistRepository.getItemsOfPlaylist(playlist.id) }
            .thenAnswer { throw IOException("read failed") }
        goToPendingConfirmation()

        viewModel.confirmLoadPlaylist(playlist)
        scheduler.advanceUntilIdle()

        verifyBlocking(playbackController, never()) { replaceQueue(any()) }
        assertEquals(LoadPlaylistState.Idle, viewModel.loadPlaylistState.value)
        val event = viewModel.loadPlaylistEvent.first()
        assertTrue(event is LoadPlaylistEvent.Error)
        assertMessage(R.string.error_reading_playlist, (event as LoadPlaylistEvent.Error).message)
    }

    @Test
    fun confirmLoadPlaylist_playbackUnavailable_sendsError() = runTest {
        val items = mutableListOf(playlistItem)
        whenever { playlistRepository.getItemsOfPlaylist(playlist.id) }.thenReturn(items)
        whenever(libraryRepository.resolveSongs(items)).thenReturn(listOf(song))
        whenever { playbackController.replaceQueue(any()) }
            .thenAnswer { throw PlaybackUnavailableException("not connected") }
        goToPendingConfirmation()

        viewModel.confirmLoadPlaylist(playlist)
        scheduler.advanceUntilIdle()

        assertEquals(LoadPlaylistState.Idle, viewModel.loadPlaylistState.value)
        val event = viewModel.loadPlaylistEvent.first()
        assertTrue(event is LoadPlaylistEvent.Error)
        assertMessage(
            R.string.error_load_playlist_to_queue,
            (event as LoadPlaylistEvent.Error).message
        )
    }

    @Test
    fun cancelLoadPlaylist_atSelection_goesToIdle() = runTest {
        whenever { playlistRepository.getPlaylists() }.thenReturn(listOf(playlist))
        viewModel.goToPendingLoadPlaylistSelection()
        scheduler.advanceUntilIdle()

        viewModel.cancelLoadPlaylist()

        assertEquals(LoadPlaylistState.Idle, viewModel.loadPlaylistState.value)
    }

    @Test
    fun cancelLoadPlaylist_atConfirmation_goesToIdleAndDoesNotLoad() = runTest {
        goToPendingConfirmation()

        viewModel.cancelLoadPlaylist()
        viewModel.confirmLoadPlaylist(playlist)
        scheduler.advanceUntilIdle()

        assertEquals(LoadPlaylistState.Idle, viewModel.loadPlaylistState.value)
        verifyBlocking(playlistRepository, never()) { getItemsOfPlaylist(any()) }
        verifyBlocking(playbackController, never()) { replaceQueue(any()) }
    }

    // Save playlist

    @Test
    fun submitCreatePlaylist_savesQueueFromController() = runTest {
        queueFlow.value = listOf(QueueItem("Song", "Artist", 2000, 1L, null, true))
        whenever { playlistRepository.existsPlaylist("New") }.thenReturn(false)
        whenever { playlistRepository.addPlaylist(any(), any()) }.thenReturn(playlist)

        viewModel.goToPendingCreatePlaylist()
        viewModel.onNameChanged("New")
        viewModel.submitCreatePlaylist()
        scheduler.advanceUntilIdle()

        val itemsCaptor = argumentCaptor<List<PlaylistItem>>()
        verifyBlocking(playlistRepository) { addPlaylist(any(), itemsCaptor.capture()) }
        assertEquals(1, itemsCaptor.firstValue.size)
        assertEquals("Song", itemsCaptor.firstValue[0].title)
        assertEquals(CreatePlaylistState.Idle, viewModel.createPlaylistState.value)
        val event = viewModel.savePlaylistFlow.first()
        assertEquals("New", (event as SavePlaylistEvent.CreateSuccess).name)
    }

    @Test
    fun submitCreatePlaylist_noQueue_sendsErrorAndGoesToIdle() = runTest {
        viewModel.goToPendingCreatePlaylist()
        viewModel.onNameChanged("New")
        viewModel.submitCreatePlaylist()
        scheduler.advanceUntilIdle()

        verifyBlocking(playlistRepository, never()) { addPlaylist(any(), any()) }
        assertEquals(CreatePlaylistState.Idle, viewModel.createPlaylistState.value)
        val event = viewModel.savePlaylistFlow.first()
        assertMessage(
            R.string.error_fail_save_playlist,
            (event as SavePlaylistEvent.CreateError).message
        )
    }

    @Test
    fun submitOverwritePlaylist_savesQueueFromController() = runTest {
        queueFlow.value = listOf(QueueItem("Song", "Artist", 2000, 1L, null, true))
        whenever { playlistRepository.getPlaylists() }.thenReturn(listOf(playlist))
        whenever { playlistRepository.updatePlaylistItems(any(), any()) }
            .thenReturn(PlaylistRepository.UpdateResult(true))

        viewModel.goToPendingOverwritePlaylistSelection()
        scheduler.advanceUntilIdle()
        viewModel.submitOverwritePlaylist(playlist)
        scheduler.advanceUntilIdle()

        val itemsCaptor = argumentCaptor<List<PlaylistItem>>()
        verifyBlocking(playlistRepository) {
            updatePlaylistItems(eq(playlist.id), itemsCaptor.capture())
        }
        assertEquals("Song", itemsCaptor.firstValue[0].title)
        assertEquals(OverwritePlaylistState.Idle, viewModel.overwritePlaylistState.value)
        val event = viewModel.savePlaylistFlow.first()
        assertEquals(playlist.name, (event as SavePlaylistEvent.OverwriteSuccess).name)
    }
}
