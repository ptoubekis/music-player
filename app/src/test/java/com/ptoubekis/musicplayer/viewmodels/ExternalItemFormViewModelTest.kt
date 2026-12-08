package com.ptoubekis.musicplayer.viewmodels

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import com.ptoubekis.musicplayer.TestDispatcherProvider
import com.ptoubekis.musicplayer.data.PlaylistItem
import com.ptoubekis.musicplayer.repositories.PlaylistRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.times
import org.mockito.kotlin.verifyBlocking
import org.mockito.kotlin.whenever
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class ExternalItemFormViewModelTest {

    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    private lateinit var repository: PlaylistRepository
    private lateinit var viewModel: ExternalItemFormViewModel

    private val dispatcherProvider = TestDispatcherProvider()
    private val scheduler = dispatcherProvider.testDispatcher.scheduler

    private val playlistId = 5L
    private val item = PlaylistItem.Builder()
        .setTitle("Video")
        .setUrl("https://www.youtube.com/watch?v=x")
        .setType(PlaylistItem.TYPE_EXTERNAL)
        .build()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcherProvider.testDispatcher)
        repository = mock()
        viewModel = ExternalItemFormViewModel(repository, playlistId, dispatcherProvider)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun add_inProgressIsStateAndResultIsEvent() = runTest {
        whenever(repository.addItemToPlaylist(eq(playlistId), any())).thenReturn(true)
        assertEquals(SaveItemState.Idle, viewModel.saveState.value)
        assertNull(viewModel.saveEvent.value)

        viewModel.addItemToPlaylist(item)

        // Seen by every observer, also after the event of an earlier save was handled
        assertEquals(SaveItemState.InProgress, viewModel.saveState.value)
        assertNull(viewModel.saveEvent.value)

        scheduler.advanceUntilIdle()

        assertEquals(SaveItemState.Idle, viewModel.saveState.value)
        val event = viewModel.saveEvent.value!!
        assertEquals(SaveItemEvent.Success, event.getContentIfNotHandled())
        // Handled once
        assertNull(event.getContentIfNotHandled())
    }

    @Test
    fun add_whileInProgress_isIgnored() = runTest {
        whenever(repository.addItemToPlaylist(eq(playlistId), any())).thenReturn(true)

        viewModel.addItemToPlaylist(item)
        viewModel.addItemToPlaylist(item)
        scheduler.advanceUntilIdle()

        verifyBlocking(repository, times(1)) { addItemToPlaylist(eq(playlistId), any()) }
    }

    @Test
    fun add_notAdded_emitsError() = runTest {
        whenever(repository.addItemToPlaylist(eq(playlistId), any())).thenReturn(false)

        viewModel.addItemToPlaylist(item)
        scheduler.advanceUntilIdle()

        assertEquals(SaveItemState.Idle, viewModel.saveState.value)
        assertTrue(viewModel.saveEvent.value!!.getContentIfNotHandled() is SaveItemEvent.Error)
    }

    @Test
    fun edit_ioException_emitsErrorAndAllowsRetry() = runTest {
        whenever(repository.editPlaylistItem(any())).thenThrow(IOException("disk"))

        viewModel.editPlaylistItem(item)
        scheduler.advanceUntilIdle()

        assertEquals(SaveItemState.Idle, viewModel.saveState.value)
        val error = viewModel.saveEvent.value!!.getContentIfNotHandled()
        assertTrue(error is SaveItemEvent.Error && error.exception is IOException)

        whenever(repository.editPlaylistItem(any())).thenReturn(true)
        viewModel.editPlaylistItem(item)
        scheduler.advanceUntilIdle()

        assertEquals(SaveItemEvent.Success, viewModel.saveEvent.value!!.getContentIfNotHandled())
    }
}
