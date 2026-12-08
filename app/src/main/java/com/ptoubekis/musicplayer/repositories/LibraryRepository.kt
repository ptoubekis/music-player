package com.ptoubekis.musicplayer.repositories

import android.content.Context
import android.util.Log
import androidx.core.util.AtomicFile
import com.ptoubekis.musicplayer.DispatcherProvider
import com.ptoubekis.musicplayer.data.Album
import com.ptoubekis.musicplayer.data.PlaylistItem
import com.ptoubekis.musicplayer.data.Song
import com.ptoubekis.musicplayer.data.SongMatcher
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.util.Collections

/**
 * App-scoped owner of the albums and songs in the device's library, kept in the order of the
 * most recently played albums.
 *
 * Its methods must be called on the main thread.
 */
class LibraryRepository(context: Context, private val dispatchers: DispatcherProvider) {

    companion object {
        // The ids of the albums, in the order of the most recently played
        private const val ALBUMS_FILENAME = "albums.dat"
        private const val TAG = "LibraryRepository"
    }

    private val appContext = context.applicationContext
    private val mediaStoreRepository = MediaStoreRepository(appContext)
    // Logs unexpected errors, e.g. from the media store, instead of crashing the app
    private val scope = CoroutineScope(
        SupervisorJob() + dispatchers.main + CoroutineExceptionHandler { _, e ->
            Log.e(TAG, "Unexpected error in the library", e)
        }
    )

    // Album.equals() ignores the songs, so a StateFlow would not emit a refreshed list whose
    // albums are equal to the previous ones. A SharedFlow emits every new list.
    private val _albums = MutableSharedFlow<List<Album>>(
        replay = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    ).apply { tryEmit(emptyList()) }

    /** The albums, emitting a new list whenever they are refreshed or reordered. */
    val albums: SharedFlow<List<Album>> = _albums.asSharedFlow()

    /** The current albums. */
    val currentAlbums: List<Album>
        get() = _albums.replayCache.firstOrNull() ?: emptyList()

    // The matcher of the last album list it was requested for
    private var lastSongMatcher: SongMatcher? = null

    /**
     * Matches playlist items with the songs of [currentAlbums]. The same matcher is returned until
     * the albums change, so that its index is built once per album list. It can be used on any
     * thread, e.g. to match many items in the background.
     */
    val songMatcher: SongMatcher
        get() {
            val albums = currentAlbums
            lastSongMatcher?.let { if (it.albums === albums) return it }
            return SongMatcher(albums).also { lastSongMatcher = it }
        }

    // Serializes the access to the file with the order of the albums
    private val albumsFileMutex = Mutex()
    private var refreshJob: Job? = null

    // Albums promoted while a refresh is in progress, to be promoted again in its result
    private val albumsPromotedDuringRefresh = mutableListOf<Long>()

    /**
     * Reads the albums from the device's media store in the background, and publishes them in
     * [albums]. If the permission to read them is not granted, publishes an empty list.
     */
    fun refresh() {
        // The albums promoted during a cancelled refresh are kept for the new one
        refreshJob?.cancel()
        refreshJob = scope.launch {
            val albumList = albumsFileMutex.withLock {
                withContext(dispatchers.io) { queryAlbums() }
            }
            var promoted = false
            for (albumId in albumsPromotedDuringRefresh) {
                promoted = moveAlbumToTop(albumList, albumId) || promoted
            }
            albumsPromotedDuringRefresh.clear()
            _albums.tryEmit(albumList)
            // The saved order does not include the albums promoted during the refresh
            if (promoted) {
                saveAlbumOrder(albumList.toList())
            }
        }
    }

    /** Moves the album of [song] to the top of the list, and saves the new order. */
    fun promoteAlbumOf(song: Song) {
        promoteAlbum(song.albumId)
    }

    /** Moves the album with [albumId] to the top of the list, and saves the new order. */
    fun promoteAlbum(albumId: Long) {
        // Recorded even if the album is not in the current list, which is empty until the first
        // refresh completes, so that the refresh result promotes it
        if (refreshJob?.isActive == true) {
            albumsPromotedDuringRefresh.add(albumId)
        }
        val albumList = currentAlbums.toMutableList()
        if (!moveAlbumToTop(albumList, albumId)) return
        _albums.tryEmit(albumList)
        scope.launch { saveAlbumOrder(albumList.toList()) }
    }

    private suspend fun saveAlbumOrder(albumList: List<Album>) {
        albumsFileMutex.withLock {
            withContext(dispatchers.io) {
                try {
                    writeAlbumsToFile(albumList)
                } catch (e: IOException) {
                    Log.w(TAG, "Could not save album list to file", e)
                }
            }
        }
    }

    /**
     * Returns the songs in the library that match the local [items], in the order of the items.
     * Items that are not local or that match no song in the library are skipped.
     */
    fun resolveSongs(items: List<PlaylistItem>): List<Song> {
        return songMatcher.resolveSongs(items)
    }

    /**
     * Returns a copy of [items] where each local item that matches a song in the library takes
     * the song's information.
     */
    fun fillSongInfo(items: List<PlaylistItem>): List<PlaylistItem> {
        // Constant time per item, with the index of the current albums
        return songMatcher.fillSongInfo(items)
    }

    private fun queryAlbums(): MutableList<Album> {
        val albumList: MutableList<Album> = mediaStoreRepository.queryAlbumsAndSongsFromSystem()
        sortAlbums(albumList)
        for (album in albumList) {
            Collections.sort(album.songList)
        }
        return albumList
    }

    private fun sortAlbums(albumList: MutableList<Album>) {
        val savedOrder = try {
            readAlbumsFromFile()
        } catch (e: IOException) {
            Log.w(TAG, "Could not read album list from file", e)
            return
        }
        for (albumId in savedOrder.asReversed()) {
            moveAlbumToTop(albumList, albumId)
        }
    }

    private fun moveAlbumToTop(albumList: MutableList<Album>, albumId: Long): Boolean {
        val index = albumList.indexOfFirst { it.id == albumId }
        if (index < 0) return false
        albumList.add(0, albumList.removeAt(index))
        return true
    }

    @Throws(IOException::class)
    fun readAlbumsFromFile(): MutableList<Long> {
        val list: MutableList<Long> = ArrayList()
        try {
            DataInputStream(getAlbumsFile().openRead()).use { dis ->
                while (true) {
                    try {
                        list.add(dis.readLong())
                    } catch (_: EOFException) { // when end of file has been reached
                        break
                    }
                }
            }
        } catch (_: FileNotFoundException) {
        }
        return list
    }

    @Throws(IOException::class)
    private fun writeAlbumsToFile(albumList: List<Album>) {
        val bytes = ByteArrayOutputStream(albumList.size * Long.SIZE_BYTES)
        DataOutputStream(bytes).use { dos ->
            for (a in albumList) {
                dos.writeLong(a.id)
            }
        }
        // Written to a temporary file that replaces the saved order only when the write succeeds
        val file = getAlbumsFile()
        val out = file.startWrite()
        try {
            out.write(bytes.toByteArray())
            file.finishWrite(out)
        } catch (e: IOException) {
            file.failWrite(out)
            throw e
        }
    }

    private fun getAlbumsFile() = AtomicFile(File(appContext.filesDir, ALBUMS_FILENAME))
}
