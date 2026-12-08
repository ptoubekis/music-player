package com.ptoubekis.musicplayer.viewmodels

import android.util.Log
import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.lifecycle.SavedStateHandle
import com.ptoubekis.musicplayer.QuantityStringResource
import com.ptoubekis.musicplayer.R
import com.ptoubekis.musicplayer.StringResource
import com.ptoubekis.musicplayer.TestDispatcherProvider
import com.ptoubekis.musicplayer.UiText
import com.ptoubekis.musicplayer.data.PlaylistInfo
import com.ptoubekis.musicplayer.data.PlaylistItem
import com.ptoubekis.musicplayer.data.PlaylistItemsMove
import com.ptoubekis.musicplayer.data.QueueItem
import com.ptoubekis.musicplayer.data.Song
import com.ptoubekis.musicplayer.repositories.PlaylistRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
class AddToPlaylistViewModelTest {

    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    private lateinit var logMock: MockedStatic<Log>
    private lateinit var repository: PlaylistRepository
    private lateinit var savedStateHandle: SavedStateHandle
    private lateinit var viewModel: AddToPlaylistViewModel

    private val dispatcherProvider = TestDispatcherProvider()
    private val scheduler = dispatcherProvider.testDispatcher.scheduler

    private val rock = PlaylistInfo(1L, "rock", 0L)
    private val jazz = PlaylistInfo(2L, "Jazz", 0L)
    private val item = PlaylistItem.Builder()
        .setTitle("Video")
        .setUrl("https://www.youtube.com/watch?v=x")
        .setType(PlaylistItem.TYPE_EXTERNAL)
        .build()
    private val song = Song(1, "Song", 2000, 7L, null, "Song", "Artist", 3L)

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcherProvider.testDispatcher)
        logMock = mockStatic(Log::class.java)
        repository = mock()
        savedStateHandle = SavedStateHandle()
        viewModel = createViewModel()
    }

    @After
    fun tearDown() {
        logMock.close()
        Dispatchers.resetMain()
    }

    private val move = PlaylistItemsMove(rock.id, listOf(12L, 10L, 11L), listOf(10L, 12L))

    private fun createViewModel() =
        AddToPlaylistViewModel(repository, savedStateHandle, dispatcherProvider)

    private fun assertMessage(expectedResId: Int, message: UiText) {
        assertEquals(expectedResId, (message as StringResource).resId)
    }

    private fun lastEvent(): AddToPlaylistEvent =
        viewModel.events.value!!.getContentIfNotHandled()!!

    private suspend fun startWithPlaylists(vararg playlists: PlaylistInfo) {
        whenever(repository.getPlaylists()).thenReturn(playlists.toList())
        viewModel.addItem(item)
        scheduler.advanceUntilIdle()
    }

    private suspend fun goToNewName(name: String) {
        startWithPlaylists(rock)
        viewModel.chooseNewPlaylist()
        viewModel.onNameChanged(name)
    }

    // Selection

    @Test
    fun addItem_offersPlaylistsSortedByNameIgnoringCase() = runTest {
        startWithPlaylists(rock, jazz)

        assertEquals(
            AddToPlaylistState.PendingSelection(listOf(jazz, rock)),
            viewModel.state.value
        )
    }

    @Test
    fun addItem_whileFlowInProgress_isIgnored() = runTest {
        startWithPlaylists(rock)

        viewModel.addSong(song)

        assertEquals(item, savedStateHandle.get<PlaylistItem>("item"))
        assertTrue(viewModel.state.value is AddToPlaylistState.PendingSelection)
    }

    @Test
    fun addItem_readFails_sendsErrorAndGoesIdle() = runTest {
        whenever(repository.getPlaylists()).thenAnswer { throw IOException("read failed") }

        viewModel.addItem(item)
        scheduler.advanceUntilIdle()

        assertEquals(AddToPlaylistState.Idle, viewModel.state.value)
        val event = lastEvent() as AddToPlaylistEvent.Error
        assertMessage(R.string.error_reading_playlists, event.message)
    }

    @Test
    fun selectPlaylist_addsItemAndReportsIt() = runTest {
        whenever(repository.addItemToPlaylist(rock.id, item)).thenReturn(true)
        startWithPlaylists(rock)

        viewModel.selectPlaylist(rock)
        assertEquals(AddToPlaylistState.InProgress, viewModel.state.value)
        scheduler.advanceUntilIdle()

        assertEquals(AddToPlaylistState.Idle, viewModel.state.value)
        val event = lastEvent() as AddToPlaylistEvent.Added
        assertMessage(R.string.item_added_to_playlist, event.message)
        assertNull(savedStateHandle.get<PlaylistItem>("item"))
    }

    @Test
    fun addSong_convertsSongToLocalItem() = runTest {
        whenever(repository.getPlaylists()).thenReturn(listOf(rock))
        whenever(repository.addItemToPlaylist(eq(rock.id), any())).thenReturn(true)
        viewModel.addSong(song)
        scheduler.advanceUntilIdle()

        viewModel.selectPlaylist(rock)
        scheduler.advanceUntilIdle()

        val captor = argumentCaptor<PlaylistItem>()
        verifyBlocking(repository) { addItemToPlaylist(eq(rock.id), captor.capture()) }
        val added = captor.firstValue
        assertEquals(PlaylistItem.TYPE_LOCAL, added.type)
        assertEquals("Song", added.title)
        assertEquals("Artist", added.artist)
        assertEquals(song.mediaId, added.mediaId)
        assertEquals(song.albumId, added.albumId)
        assertMessage(
            R.string.song_added_to_playlist,
            (lastEvent() as AddToPlaylistEvent.Added).message
        )
    }

    @Test
    fun addQueueItem_convertsQueueItemToLocalItem() = runTest {
        val queueItem = QueueItem("Track", "Band", 3000, 9L, null, false)
        whenever(repository.getPlaylists()).thenReturn(listOf(rock))
        whenever(repository.addItemToPlaylist(eq(rock.id), any())).thenReturn(true)
        viewModel.addQueueItem(queueItem)
        scheduler.advanceUntilIdle()

        viewModel.selectPlaylist(rock)
        scheduler.advanceUntilIdle()

        val captor = argumentCaptor<PlaylistItem>()
        verifyBlocking(repository) { addItemToPlaylist(eq(rock.id), captor.capture()) }
        val added = captor.firstValue
        assertEquals(PlaylistItem.TYPE_LOCAL, added.type)
        assertEquals("Track", added.title)
        assertEquals("Band", added.artist)
        assertEquals(9L, added.mediaId)
        assertEquals(3000, added.durationMillis)
        assertMessage(
            R.string.song_added_to_playlist,
            (lastEvent() as AddToPlaylistEvent.Added).message
        )
    }

    @Test
    fun selectPlaylist_addFails_sendsError() = runTest {
        whenever(repository.addItemToPlaylist(rock.id, item))
            .thenAnswer { throw IOException("write failed") }
        startWithPlaylists(rock)

        viewModel.selectPlaylist(rock)
        scheduler.advanceUntilIdle()

        assertEquals(AddToPlaylistState.Idle, viewModel.state.value)
        assertMessage(
            R.string.error_save_playlist,
            (lastEvent() as AddToPlaylistEvent.Error).message
        )
    }

    @Test
    fun cancel_whilePendingSelection_goesIdle() = runTest {
        startWithPlaylists(rock)

        viewModel.cancel()

        assertEquals(AddToPlaylistState.Idle, viewModel.state.value)
        assertNull(savedStateHandle.get<PlaylistItem>("item"))
    }

    // New playlist

    @Test
    fun submitNewPlaylist_blankName_setsNameErrorWithoutWriting() = runTest {
        goToNewName("  ")

        viewModel.submitNewPlaylist()
        scheduler.advanceUntilIdle()

        val state = viewModel.state.value as AddToPlaylistState.PendingNewName
        assertMessage(R.string.error_empty_field, state.formState.nameError!!)
        verifyBlocking(repository, never()) { existsPlaylist(any()) }
    }

    @Test
    fun submitNewPlaylist_existingName_setsNameError() = runTest {
        whenever(repository.existsPlaylist("rock")).thenReturn(true)
        goToNewName("rock")

        viewModel.submitNewPlaylist()
        scheduler.advanceUntilIdle()

        val state = viewModel.state.value as AddToPlaylistState.PendingNewName
        assertEquals("rock", state.formState.name)
        assertMessage(R.string.error_playlist_exists, state.formState.nameError!!)
        verifyBlocking(repository, never()) { addPlaylist(any(), any()) }
    }

    @Test
    fun submitNewPlaylist_writeFails_setsFormError() = runTest {
        whenever(repository.existsPlaylist("New")).thenReturn(false)
        whenever(repository.addPlaylist(any(), any()))
            .thenAnswer { throw IOException("write failed") }
        goToNewName("New")

        viewModel.submitNewPlaylist()
        scheduler.advanceUntilIdle()

        val state = viewModel.state.value as AddToPlaylistState.PendingNewName
        assertMessage(R.string.error_create_playlist, state.formState.formError!!)
    }

    @Test
    fun submitNewPlaylist_createsPlaylistWithItem() = runTest {
        val created = PlaylistInfo(5L, "New", 0L)
        whenever(repository.existsPlaylist("New")).thenReturn(false)
        whenever(repository.addPlaylist(any(), any())).thenReturn(created)
        goToNewName("New")

        viewModel.submitNewPlaylist()
        assertTrue(viewModel.state.value is AddToPlaylistState.Creating)
        scheduler.advanceUntilIdle()

        val infoCaptor = argumentCaptor<PlaylistInfo>()
        val itemsCaptor = argumentCaptor<List<PlaylistItem>>()
        verifyBlocking(repository) { addPlaylist(infoCaptor.capture(), itemsCaptor.capture()) }
        assertEquals("New", infoCaptor.firstValue.name)
        assertEquals(listOf(item), itemsCaptor.firstValue)
        assertEquals(AddToPlaylistState.Idle, viewModel.state.value)
        assertMessage(
            R.string.item_added_to_playlist,
            (lastEvent() as AddToPlaylistEvent.Added).message
        )
    }

    // Move

    private suspend fun startMove(vararg playlists: PlaylistInfo) {
        whenever(repository.getPlaylists()).thenReturn(playlists.toList())
        viewModel.moveItems(move)
        scheduler.advanceUntilIdle()
    }

    private fun assertMoved(count: Int, event: AddToPlaylistEvent) {
        val moved = event as AddToPlaylistEvent.Moved
        val message = moved.message as QuantityStringResource
        assertEquals(move, moved.move)
        assertEquals(R.plurals.count_moved_items, message.resId)
        assertEquals(count, message.quantity)
        assertEquals(listOf(count), message.args.toList())
    }

    @Test
    fun moveItems_offersOtherPlaylists() = runTest {
        startMove(rock, jazz)

        assertEquals(
            AddToPlaylistState.PendingSelection(listOf(jazz), isMove = true),
            viewModel.state.value
        )
        assertFalse(viewModel.isMoving)
    }

    @Test
    fun moveItems_selectPlaylist_movesItemsAndReportsCount() = runTest {
        whenever(repository.moveItems(move, jazz.id)).thenReturn(2)
        startMove(rock, jazz)

        viewModel.selectPlaylist(jazz)
        assertTrue(viewModel.isMoving)
        scheduler.advanceUntilIdle()

        assertFalse(viewModel.isMoving)
        assertEquals(AddToPlaylistState.Idle, viewModel.state.value)
        assertMoved(2, lastEvent())
        assertNull(savedStateHandle.get<PlaylistItemsMove>("move"))
    }

    @Test
    fun moveItems_playlistDeleted_sendsError() = runTest {
        whenever(repository.moveItems(move, jazz.id)).thenReturn(null)
        startMove(rock, jazz)

        viewModel.selectPlaylist(jazz)
        scheduler.advanceUntilIdle()

        assertMessage(
            R.string.error_save_playlist,
            (lastEvent() as AddToPlaylistEvent.Error).message
        )
    }

    @Test
    fun moveItems_writeFails_sendsError() = runTest {
        whenever(repository.moveItems(move, jazz.id))
            .thenAnswer { throw IOException("write failed") }
        startMove(rock, jazz)

        viewModel.selectPlaylist(jazz)
        scheduler.advanceUntilIdle()

        assertEquals(AddToPlaylistState.Idle, viewModel.state.value)
        assertMessage(
            R.string.error_save_playlist,
            (lastEvent() as AddToPlaylistEvent.Error).message
        )
    }

    @Test
    fun moveItems_newPlaylist_createsPlaylistWithItems() = runTest {
        whenever(repository.existsPlaylist("New")).thenReturn(false)
        whenever(repository.moveItemsToNewPlaylist(eq(move), any())).thenReturn(2)
        startMove(rock)
        viewModel.chooseNewPlaylist()
        viewModel.onNameChanged("New")

        viewModel.submitNewPlaylist()
        assertTrue(viewModel.isMoving)
        scheduler.advanceUntilIdle()

        val captor = argumentCaptor<PlaylistInfo>()
        verifyBlocking(repository) { moveItemsToNewPlaylist(eq(move), captor.capture()) }
        assertEquals("New", captor.firstValue.name)
        assertMoved(2, lastEvent())
    }

    @Test
    fun moveItems_cancelled_goesIdleAndCanAddItem() = runTest {
        startMove(rock, jazz)
        viewModel.cancel()

        startWithPlaylists(rock, jazz)

        assertEquals(
            AddToPlaylistState.PendingSelection(listOf(jazz, rock)),
            viewModel.state.value
        )
    }

    // Saved state

    @Test
    fun recreated_duringMoveSelection_offersOtherPlaylists() = runTest {
        startMove(rock, jazz)

        viewModel = createViewModel()
        scheduler.advanceUntilIdle()

        assertEquals(
            AddToPlaylistState.PendingSelection(listOf(jazz), isMove = true),
            viewModel.state.value
        )
    }

    @Test
    fun recreated_duringSelection_reloadsPlaylists() = runTest {
        startWithPlaylists(rock)
        whenever(repository.getPlaylists()).thenReturn(listOf(rock, jazz))

        viewModel = createViewModel()
        scheduler.advanceUntilIdle()

        assertEquals(
            AddToPlaylistState.PendingSelection(listOf(jazz, rock)),
            viewModel.state.value
        )
    }

    @Test
    fun recreated_duringNewName_restoresName() = runTest {
        goToNewName("Half typed")

        viewModel = createViewModel()

        assertEquals(
            AddToPlaylistState.PendingNewName(CreatePlaylistFormState("Half typed")),
            viewModel.state.value
        )
    }

    @Test
    fun recreated_duringWrite_goesIdle() = runTest {
        startWithPlaylists(rock)
        whenever(repository.addItemToPlaylist(rock.id, item)).thenReturn(true)
        viewModel.selectPlaylist(rock)

        viewModel = createViewModel()

        assertEquals(AddToPlaylistState.Idle, viewModel.state.value)
    }
}
