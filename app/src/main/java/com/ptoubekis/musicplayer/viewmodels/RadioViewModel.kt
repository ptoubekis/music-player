package com.ptoubekis.musicplayer.viewmodels

import android.net.Uri
import android.util.Log
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ptoubekis.musicplayer.DispatcherProvider
import com.ptoubekis.musicplayer.data.RadioStation
import com.ptoubekis.musicplayer.repositories.RadioRepository
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONException
import java.io.IOException
import java.util.Collections
import java.util.IdentityHashMap
import java.util.function.UnaryOperator

/**
 * A request of the radio list to [RadioViewModel], whose result the list handles, see
 * [RadioViewModel.takeResults]. Holds only data, never UI objects, as it outlives the view that
 * made the request.
 */
sealed interface RadioRequest {

    /** Reads the saved stations, when the view model is created. */
    data object Read : RadioRequest

    /** Adds the stations of a file to the saved ones. */
    data object Import : RadioRequest

    /** Writes the stations to a file. */
    data object Export : RadioRequest

    /** Saves the order of the stations, then ends the selection mode. */
    data object SaveOrder : RadioRequest

    /** Saves the order of the stations, then opens the editor for [station]. */
    data class SaveOrderAndEdit(val station: RadioStation) : RadioRequest

    /** Deletes the [count] selected stations. */
    data class DeleteSelected(val count: Int) : RadioRequest

    /** Saves the order that the user restored with undo. */
    data object UndoDiscardedOrder : RadioRequest

    /** Saves a station from the editor, replacing [original], or adding it if `null`. */
    data class SaveEditedStation(val original: RadioStation?) : RadioRequest
}

/** Why a [RadioRequest] failed. */
enum class RadioError {
    /** The file is not valid JSON of radio stations. */
    INVALID_FORMAT,

    /** Reading or writing a file failed. */
    IO,
}

/** The result of a [RadioRequest]. */
class RadioResult(
    val request: RadioRequest,
    /** Why the request failed, or `null` if it succeeded. */
    val error: RadioError?,
    /** The number of imported stations, for a successful [RadioRequest.Import]. */
    val importedCount: Int = 0,
) {
    val success: Boolean
        get() = error == null
}

/**
 * Holds the saved radio stations, and reads, saves, imports and exports them off the main thread.
 * The outcome of each request is posted as a [RadioResult], for the list to show a message and
 * run its follow-up actions.
 *
 * The saves are serialized, and each one applies its change to the stations saved by the previous
 * one, so that a change requested while another one is in progress, such as during a slow import,
 * is not lost.
 */
class RadioViewModel(
    private val repository: RadioRepository,
    private val dispatchers: DispatcherProvider,
) : ViewModel() {

    companion object {
        private const val TAG = "RadioViewModel"

        @JvmField
        val FACTORY: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = appContainer
                RadioViewModel(container.radioRepository, container.dispatchers)
            }
        }

        /**
         * Returns [stations] in the order of the same stations in [order], followed by the ones
         * that are not in [order]. The stations are compared by identity, and the ones of [order]
         * that are not in [stations] are left out.
         */
        @JvmStatic
        fun withOrder(
            stations: List<RadioStation>,
            order: List<RadioStation>
        ): MutableList<RadioStation> {
            val remaining = Collections.newSetFromMap(IdentityHashMap<RadioStation, Boolean>())
            remaining.addAll(stations)
            val result = order.filterTo(ArrayList(stations.size)) { remaining.remove(it) }
            stations.filterTo(result) { it in remaining }
            return result
        }
    }

    private val _stations = MutableLiveData<List<RadioStation>?>(null)

    /** The saved stations, or `null` until they are read. */
    val stations: LiveData<List<RadioStation>?> = _stations

    private val pendingResults = ArrayList<RadioResult>()
    private val _resultsAvailable = MutableLiveData<Unit>()

    /**
     * Emits when there are results of requests to take with [takeResults]. They are queued rather
     * than held by an event, so that none is lost when several complete while no view observes
     * them, e.g. during a rotation.
     */
    val resultsAvailable: LiveData<Unit> = _resultsAvailable

    /** Returns the results of the requests that have not been taken yet, oldest first. */
    fun takeResults(): List<RadioResult> {
        val results = ArrayList(pendingResults)
        pendingResults.clear()
        return results
    }

    private fun postResult(result: RadioResult) {
        pendingResults.add(result)
        _resultsAvailable.value = Unit
    }

    /** Serializes the reading and the saves of the stations. */
    private val mutex = Mutex()

    init {
        viewModelScope.launch(dispatchers.main) {
            mutex.withLock {
                val stations = ArrayList<RadioStation>()
                val error = runCatchingFileErrors {
                    withContext(dispatchers.io) { repository.readFromFile(stations) }
                }
                if (error != null) {
                    // As before, the list is shown empty, and a later save replaces the file
                    stations.clear()
                    postResult(RadioResult(RadioRequest.Read, error))
                }
                _stations.value = stations
            }
        }
    }

    /**
     * Runs [block], and returns the error of a [JSONException] or an [IOException] that it
     * throws, or `null` if it completes.
     */
    private inline fun runCatchingFileErrors(block: () -> Unit): RadioError? {
        return try {
            block()
            null
        } catch (e: JSONException) {
            Log.w(TAG, e)
            RadioError.INVALID_FORMAT
        } catch (e: IOException) {
            Log.w(TAG, e)
            RadioError.IO
        }
    }

    /**
     * Saves the stations that [transform] returns for the saved ones, and posts the result for
     * [request] after [stations] is updated. [transform] runs on the main thread, once the
     * previous saves are done, and must return a new list. It is held until the save runs, so it
     * must not refer to UI objects.
     */
    fun update(transform: UnaryOperator<List<RadioStation>>, request: RadioRequest) {
        viewModelScope.launch(dispatchers.main) {
            postResult(RadioResult(request, save(transform)))
        }
    }

    /**
     * Saves the stations that [transform] returns for the saved ones, once the previous saves are
     * done, and updates [stations].
     *
     * @return why the save failed, or `null` if it succeeded
     */
    private suspend fun save(transform: UnaryOperator<List<RadioStation>>): RadioError? {
        return mutex.withLock {
            // Never null, as the stations are read first, while holding the lock
            val current = _stations.value ?: return@withLock RadioError.IO
            val updated = transform.apply(current)
            // A JSONException while writing is an error of the device rather than of a file
            val error = runCatchingFileErrors {
                withContext(dispatchers.io) { repository.saveToFile(updated) }
            }?.let { RadioError.IO }
            if (error == null) {
                _stations.value = updated
            }
            error
        }
    }

    /** Adds the stations of the JSON file at [uri] to the saved ones. */
    fun importStations(uri: Uri) {
        viewModelScope.launch(dispatchers.main) {
            // Read before taking the lock, as a provider may take long to fetch the file
            val imported = ArrayList<RadioStation>()
            val error = runCatchingFileErrors {
                withContext(dispatchers.io) { repository.importFromFile(uri, imported) }
            } ?: save { current -> current + imported }
            postResult(RadioResult(RadioRequest.Import, error, imported.size))
        }
    }

    /** Writes [stations] to the JSON file at [uri]. */
    fun exportStations(uri: Uri, stations: List<RadioStation>) {
        val copy = ArrayList(stations)
        viewModelScope.launch(dispatchers.main) {
            val error = runCatchingFileErrors {
                withContext(dispatchers.io) { repository.exportToFile(uri, copy) }
            }
            postResult(RadioResult(RadioRequest.Export, error))
        }
    }
}
