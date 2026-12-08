package com.ptoubekis.musicplayer.viewmodels

import android.net.Uri
import android.util.Log
import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import com.ptoubekis.musicplayer.TestDispatcherProvider
import com.ptoubekis.musicplayer.data.RadioStation
import com.ptoubekis.musicplayer.repositories.RadioRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.json.JSONException
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.mockito.MockedStatic
import org.mockito.Mockito.mockStatic
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class RadioViewModelTest {

    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    private lateinit var logMock: MockedStatic<Log>
    private val dispatcherProvider = TestDispatcherProvider()
    private val scheduler = dispatcherProvider.testDispatcher.scheduler

    private val a = RadioStation("A", mock<Uri>())
    private val b = RadioStation("B", mock<Uri>())
    private val c = RadioStation("C", mock<Uri>())

    @Before
    fun setUp() {
        logMock = mockStatic(Log::class.java)
        Dispatchers.setMain(dispatcherProvider.testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        logMock.close()
    }

    /** A repository whose file holds [stations]. */
    private fun repositoryWith(vararg stations: RadioStation): RadioRepository = mock {
        on { readFromFile(any()) } doAnswer {
            it.getArgument<MutableList<RadioStation>>(0).addAll(stations)
            Unit
        }
    }

    private fun createViewModel(repository: RadioRepository): RadioViewModel {
        val viewModel = RadioViewModel(repository, dispatcherProvider)
        scheduler.advanceUntilIdle()
        return viewModel
    }

    @Test
    fun init_readsStationsWithoutResult() {
        val viewModel = createViewModel(repositoryWith(a, b))

        assertEquals(listOf(a, b), viewModel.stations.value)
        assertTrue(viewModel.takeResults().isEmpty())
    }

    @Test
    fun init_readFails_showsEmptyListAndPostsError() {
        val repository = mock<RadioRepository> {
            on { readFromFile(any()) } doThrow JSONException("bad")
        }

        val viewModel = createViewModel(repository)

        assertEquals(emptyList<RadioStation>(), viewModel.stations.value)
        val result = viewModel.takeResults().single()
        assertEquals(RadioRequest.Read, result.request)
        assertEquals(RadioError.INVALID_FORMAT, result.error)
    }

    @Test
    fun update_savesAndUpdatesStations() {
        val repository = repositoryWith(a)
        val viewModel = createViewModel(repository)

        viewModel.update({ it + b }, RadioRequest.SaveOrder)
        scheduler.advanceUntilIdle()

        verify(repository).saveToFile(eq(listOf(a, b)))
        assertEquals(listOf(a, b), viewModel.stations.value)
        val result = viewModel.takeResults().single()
        assertEquals(RadioRequest.SaveOrder, result.request)
        assertTrue(result.success)
    }

    @Test
    fun update_saveFails_keepsStationsAndPostsError() {
        val repository = repositoryWith(a)
        whenever(repository.saveToFile(any())).thenThrow(IOException("full"))
        val viewModel = createViewModel(repository)
        val before = viewModel.stations.value
        val request = RadioRequest.DeleteSelected(1)

        viewModel.update({ it + b }, request)
        scheduler.advanceUntilIdle()

        assertSame(before, viewModel.stations.value)
        val result = viewModel.takeResults().single()
        assertEquals(request, result.request)
        assertFalse(result.success)
        assertEquals(RadioError.IO, result.error)
    }

    @Test
    fun update_appliesEachChangeToThePreviousResult() {
        val viewModel = createViewModel(repositoryWith(a))

        // Both requested before either runs
        viewModel.update({ it + b }, RadioRequest.SaveOrder)
        viewModel.update({ it + c }, RadioRequest.SaveOrder)
        scheduler.advanceUntilIdle()

        assertEquals(listOf(a, b, c), viewModel.stations.value)
    }

    @Test
    fun takeResults_queuesEveryResultInOrderUntilTaken() {
        val viewModel = createViewModel(repositoryWith(a))
        val edit = RadioRequest.SaveEditedStation(a)

        // Both complete before the results are taken, as while no view observes them
        viewModel.update({ it + b }, edit)
        viewModel.update({ it }, RadioRequest.SaveOrder)
        scheduler.advanceUntilIdle()

        assertEquals(listOf(edit, RadioRequest.SaveOrder), viewModel.takeResults().map { it.request })
        assertTrue(viewModel.takeResults().isEmpty())
    }

    @Test
    fun importStations_appendsToSavedStations() {
        val uri = mock<Uri>()
        val repository = repositoryWith(a)
        whenever(repository.importFromFile(eq(uri), any())).doAnswer {
            it.getArgument<MutableList<RadioStation>>(1).addAll(listOf(b, c))
            Unit
        }
        val viewModel = createViewModel(repository)

        viewModel.importStations(uri)
        scheduler.advanceUntilIdle()

        assertEquals(listOf(a, b, c), viewModel.stations.value)
        verify(repository).saveToFile(eq(listOf(a, b, c)))
        val result = viewModel.takeResults().single()
        assertEquals(RadioRequest.Import, result.request)
        assertTrue(result.success)
        assertEquals(2, result.importedCount)
    }

    @Test
    fun importStations_invalidJson_postsErrorAndDoesNotSave() {
        val uri = mock<Uri>()
        val repository = repositoryWith(a)
        whenever(repository.importFromFile(eq(uri), any()))
            .thenThrow(JSONException("bad"))
        val viewModel = createViewModel(repository)

        viewModel.importStations(uri)
        scheduler.advanceUntilIdle()

        assertEquals(listOf(a), viewModel.stations.value)
        verify(repository, never()).saveToFile(any())
        val result = viewModel.takeResults().single()
        assertEquals(RadioRequest.Import, result.request)
        assertEquals(RadioError.INVALID_FORMAT, result.error)
    }

    @Test
    fun importStations_saveFails_postsIoError() {
        val uri = mock<Uri>()
        val repository = repositoryWith(a)
        whenever(repository.saveToFile(any())).thenThrow(JSONException("bad"))
        val viewModel = createViewModel(repository)

        viewModel.importStations(uri)
        scheduler.advanceUntilIdle()

        assertEquals(listOf(a), viewModel.stations.value)
        // Not reported as an invalid file, as the imported file was read
        assertEquals(RadioError.IO, viewModel.takeResults().single().error)
    }

    @Test
    fun exportStations_writesStationsAndPostsResult() {
        val uri = mock<Uri>()
        val repository = repositoryWith(a)
        val viewModel = createViewModel(repository)

        viewModel.exportStations(uri, listOf(a, b))
        scheduler.advanceUntilIdle()

        verify(repository).exportToFile(eq(uri), eq(listOf(a, b)))
        val result = viewModel.takeResults().single()
        assertEquals(RadioRequest.Export, result.request)
        assertTrue(result.success)
    }

    @Test
    fun exportStations_fails_postsError() {
        val uri = mock<Uri>()
        val repository = repositoryWith(a)
        whenever(repository.exportToFile(eq(uri), any())).thenThrow(IOException("denied"))
        val viewModel = createViewModel(repository)

        viewModel.exportStations(uri, listOf(a))
        scheduler.advanceUntilIdle()

        assertEquals(RadioError.IO, viewModel.takeResults().single().error)
    }

    @Test
    fun withOrder_ordersByIdentityAndAppendsTheRest() {
        // c is not in the order, and the copy of a is a different station
        val copyOfA = RadioStation("A", a.uri)

        val result = RadioViewModel.withOrder(listOf(a, b, c), listOf(b, copyOfA, a))

        assertEquals(listOf(b, a, c), result)
    }
}
