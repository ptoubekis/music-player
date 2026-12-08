package com.ptoubekis.musicplayer.playback

import com.ptoubekis.musicplayer.data.MediaMetadata
import com.ptoubekis.musicplayer.data.PlaybackState
import com.ptoubekis.musicplayer.data.QueueItem
import com.ptoubekis.musicplayer.data.RepeatMode
import com.ptoubekis.musicplayer.data.Song
import kotlinx.coroutines.flow.StateFlow
import java.io.IOException

/**
 * App-scoped owner of the connection to the media session and of all playback commands.
 *
 * It must be used on the main thread. A command issued while not connected is held until the
 * connection is established, and dropped if that does not happen within a timeout.
 */
interface PlaybackController {

    val connectedFlow: StateFlow<Boolean>

    /** The current queue, or null before the first connection. */
    val queueFlow: StateFlow<List<QueueItem>?>

    /** The current playback state, or null before the first connection. */
    val playbackStateFlow: StateFlow<PlaybackState?>

    /** The metadata of the current item, or null before the first connection. */
    val mediaMetadataFlow: StateFlow<MediaMetadata?>

    /** The current repeat mode, or null before the first connection. */
    val repeatModeFlow: StateFlow<RepeatMode?>

    /** Whether shuffle mode is enabled, or null before the first connection. */
    val shuffleModeEnabledFlow: StateFlow<Boolean?>

    /**
     * Replaces the queue with [songs] without starting playback. Suspends until connected.
     *
     * @throws PlaybackUnavailableException if the connection is not established in time
     */
    @Throws(PlaybackUnavailableException::class)
    suspend fun replaceQueue(songs: List<Song>)

    // Playback

    fun playPause()

    fun skipToPrevious()

    fun skipToNext()

    /** Seeks back in the current item by a fixed increment. */
    fun seekBack()

    /** Seeks forward in the current item by a fixed increment. */
    fun seekForward()

    /** Seeks to [position] milliseconds in the current item. */
    fun setCurrentPosition(position: Int)

    fun switchRepeatMode()

    fun switchShuffleMode()

    // Queue

    fun addToQueue(song: Song)

    fun addSongsToQueue(songs: List<Song>)

    /** Adds [song] after the current item. */
    fun addNext(song: Song)

    fun playOneTrack(song: Song)

    /** Plays the item at [index] in the queue. */
    fun playTrackAt(index: Int)

    fun clearAndAddAll(songs: List<Song>)

    fun removeTrackAt(index: Int)

    fun moveTrack(from: Int, to: Int)

    fun clearQueue()
}

class PlaybackUnavailableException(message: String) : IOException(message)
