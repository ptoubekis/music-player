package com.ptoubekis.musicplayer.media3

import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.FutureCallback
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.ptoubekis.musicplayer.data.MediaMetadata
import com.ptoubekis.musicplayer.data.PlaybackState
import com.ptoubekis.musicplayer.data.PlaylistItem
import com.ptoubekis.musicplayer.data.QueueItem
import com.ptoubekis.musicplayer.data.RepeatMode
import com.ptoubekis.musicplayer.data.Song
import com.ptoubekis.musicplayer.playback.PlaybackController
import com.ptoubekis.musicplayer.playback.PlaybackUnavailableException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * [com.ptoubekis.musicplayer.playback.PlaybackController] backed by a Media3 [MediaController] connected to [MyMediaSessionService].
 *
 * Register it as an observer of the process lifecycle: it connects when the app comes to the
 * foreground and releases the controller when the app goes to the background.
 */
class Media3PlaybackController(context: Context) : PlaybackController, DefaultLifecycleObserver {

    companion object {
        private const val TAG = "Media3PlaybackController"
        private const val PENDING_COMMANDS_TIMEOUT_MS = 10_000L
        // Shorter than PENDING_COMMANDS_TIMEOUT_MS, so pending commands can still run after a retry
        private const val RETRY_CONNECT_DELAY_MS = 1_000L
    }

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    // Implements the commands; it has a media controller only while connected
    private val connector = ViewConnector()
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null

    // Whether the app is in the foreground, so it should stay connected
    private var started = false
    // Whether a failed connection was already retried since the app came to the foreground or
    // since the last successful connection
    private var connectRetried = false
    private val retryConnectRunnable = Runnable { connect() }

    private val pendingCommands = ArrayDeque<PendingCommand>()
    private val dropPendingCommandsRunnable = Runnable { dropPendingCommands() }

    private val _connectedFlow = MutableStateFlow(false)
    override val connectedFlow: StateFlow<Boolean> = _connectedFlow.asStateFlow()

    private val _queueFlow = MutableStateFlow<List<QueueItem>?>(null)
    override val queueFlow: StateFlow<List<QueueItem>?> = _queueFlow.asStateFlow()

    private val _playbackStateFlow = MutableStateFlow<PlaybackState?>(null)
    override val playbackStateFlow: StateFlow<PlaybackState?> = _playbackStateFlow.asStateFlow()

    private val _mediaMetadataFlow = MutableStateFlow<MediaMetadata?>(null)
    override val mediaMetadataFlow: StateFlow<MediaMetadata?> = _mediaMetadataFlow.asStateFlow()

    private val _repeatModeFlow = MutableStateFlow<RepeatMode?>(null)
    override val repeatModeFlow: StateFlow<RepeatMode?> = _repeatModeFlow.asStateFlow()

    private val _shuffleModeEnabledFlow = MutableStateFlow<Boolean?>(null)
    override val shuffleModeEnabledFlow: StateFlow<Boolean?> =
        _shuffleModeEnabledFlow.asStateFlow()

    // Publishes each kind of state at most once per batch of player events
    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            val controller = mediaController ?: return
            if (events.containsAny(
                    Player.EVENT_TIMELINE_CHANGED,
                    Player.EVENT_MEDIA_ITEM_TRANSITION
                )
            ) {
                publishQueue(controller)
            }
            if (events.containsAny(
                    Player.EVENT_MEDIA_METADATA_CHANGED,
                    // The duration falls back to the player's, which is known only once the
                    // timeline is updated after preparation
                    Player.EVENT_TIMELINE_CHANGED
                )
            ) {
                publishMetadata()
            }
            if (events.containsAny(
                    // The playback state includes the enabled state of the buttons
                    Player.EVENT_AVAILABLE_COMMANDS_CHANGED,
                    Player.EVENT_PLAYBACK_STATE_CHANGED,
                    // isToPlay depends on playWhenReady, which can change while isPlaying
                    // stays false: when playback is suppressed or while buffering
                    Player.EVENT_PLAY_WHEN_READY_CHANGED,
                    Player.EVENT_PLAYBACK_SUPPRESSION_REASON_CHANGED,
                    Player.EVENT_IS_PLAYING_CHANGED,
                    Player.EVENT_POSITION_DISCONTINUITY,
                    Player.EVENT_MEDIA_ITEM_TRANSITION,
                    Player.EVENT_IS_LOADING_CHANGED
                )
            ) {
                publishPlaybackState()
            }
            if (events.contains(Player.EVENT_REPEAT_MODE_CHANGED)) {
                _repeatModeFlow.value = ViewConnector.getRepeatModeFromNewApi(controller.repeatMode)
            }
            if (events.contains(Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED)) {
                _shuffleModeEnabledFlow.value = controller.shuffleModeEnabled
            }
        }
    }

    private val controllerListener = object : MediaController.Listener {
        override fun onExtrasChanged(controller: MediaController, extras: Bundle) {
            if (controller === mediaController) {
                publishQueue(controller)
            }
        }

        // Also called when this class releases the controller, but mediaController is already
        // null then
        override fun onDisconnected(controller: MediaController) {
            if (controller === mediaController) {
                Log.d(TAG, "Disconnected from media service")
                release()
                if (started) {
                    connect()
                }
            }
        }
    }

    // Connection

    override fun onStart(owner: LifecycleOwner) {
        started = true
        connectRetried = false
        mainHandler.removeCallbacks(retryConnectRunnable)
        connect()
    }

    override fun onStop(owner: LifecycleOwner) {
        started = false
        mainHandler.removeCallbacks(retryConnectRunnable)
        release()
    }

    @OptIn(markerClass = [UnstableApi::class])
    private fun connect() {
        if (controllerFuture != null) return
        val sessionToken = SessionToken(
            appContext,
            ComponentName(appContext, MyMediaSessionService::class.java)
        )
        val future = MediaController.Builder(appContext, sessionToken)
            .setListener(controllerListener)
            .buildAsync()
        controllerFuture = future
        Futures.addCallback(future, object : FutureCallback<MediaController> {
            override fun onSuccess(result: MediaController) {
                // Ignore a connection that was released before it completed
                if (controllerFuture === future) {
                    onConnected(result)
                }
            }

            override fun onFailure(t: Throwable) {
                if (controllerFuture === future) {
                    Log.d(TAG, "Failed to connect to media service", t)
                    controllerFuture = null
                    if (started && !connectRetried) {
                        // Pending commands wait for the retry, within their timeout
                        connectRetried = true
                        mainHandler.postDelayed(retryConnectRunnable, RETRY_CONNECT_DELAY_MS)
                    } else {
                        dropPendingCommands()
                    }
                }
            }
        }, ContextCompat.getMainExecutor(appContext))
    }

    private fun onConnected(controller: MediaController) {
        mediaController = controller
        connectRetried = false
        connector.setMediaController(controller)
        controller.addListener(playerListener)
        publishQueue(controller)
        publishMetadata()
        publishPlaybackState()
        _shuffleModeEnabledFlow.value = controller.shuffleModeEnabled
        _repeatModeFlow.value = ViewConnector.getRepeatModeFromNewApi(controller.repeatMode)
        _connectedFlow.value = true
        runPendingCommands()
    }

    private fun release() {
        val future = controllerFuture ?: return
        controllerFuture = null
        mediaController?.removeListener(playerListener)
        mediaController = null
        connector.setMediaController(null)
        _connectedFlow.value = false
        MediaController.releaseFuture(future)
    }

    // State

    private fun publishQueue(controller: MediaController) {
        val currentIndex = controller.currentMediaItemIndex
        val errorMediaIds = controller.sessionExtras
            .getStringArrayList(MyMediaSessionService.EXTRA_ERROR_MEDIA_IDS)
            ?.toHashSet()
            ?: emptySet()
        _queueFlow.value = List(controller.mediaItemCount) { i ->
            val item = controller.getMediaItemAt(i)
            getQueueItemFromMediaItem(item, i == currentIndex, item.mediaId in errorMediaIds)
        }
    }

    private fun publishMetadata() {
        _mediaMetadataFlow.value = connector.getMediaMetadata()
    }

    private fun publishPlaybackState() {
        _playbackStateFlow.value = connector.getPlaybackState()
    }

    private fun getQueueItemFromMediaItem(
        item: MediaItem,
        isActive: Boolean,
        hasError: Boolean
    ): QueueItem {
        val metadata = item.mediaMetadata
        val duration = metadata.durationMs?.toInt() ?: QueueItem.DURATION_UNKNOWN
        val mediaId = metadata.extras?.getLong(ViewConnector.EXTRA_MEDIA_ID, QueueItem.MEDIA_ID_UNKNOWN)
            ?: QueueItem.MEDIA_ID_UNKNOWN
        return QueueItem(
            metadata.title?.toString(),
            metadata.artist?.toString(),
            duration,
            mediaId,
            metadata.artworkUri,
            isActive,
            hasError
        )
    }

    // Pending commands

    private class PendingCommand(val command: () -> Unit, val onDropped: () -> Unit)

    /**
     * Runs [command] now if connected, otherwise when the connection is established. If that does
     * not happen in time, the command is dropped and [onDropped] is called.
     */
    private fun runWhenConnected(onDropped: () -> Unit = {}, command: () -> Unit) {
        check(Looper.myLooper() == Looper.getMainLooper()) {
            "PlaybackController must be used on the main thread"
        }
        if (mediaController != null) {
            command()
        } else {
            if (pendingCommands.isEmpty()) {
                mainHandler.postDelayed(dropPendingCommandsRunnable, PENDING_COMMANDS_TIMEOUT_MS)
            }
            pendingCommands.addLast(PendingCommand(command, onDropped))
        }
    }

    private fun runPendingCommands() {
        mainHandler.removeCallbacks(dropPendingCommandsRunnable)
        while (pendingCommands.isNotEmpty()) {
            pendingCommands.removeFirst().command()
        }
    }

    private fun dropPendingCommands() {
        mainHandler.removeCallbacks(dropPendingCommandsRunnable)
        if (pendingCommands.isNotEmpty()) {
            Log.w(TAG, "Dropped ${pendingCommands.size} command(s): not connected to media service")
        }
        while (pendingCommands.isNotEmpty()) {
            pendingCommands.removeFirst().onDropped()
        }
    }

    // PlaybackController

    override suspend fun replaceQueue(songs: List<Song>) {
        val songsCopy = songs.toList()
        withContext(Dispatchers.Main.immediate) {
            suspendCancellableCoroutine { continuation ->
                runWhenConnected(
                    onDropped = {
                        if (continuation.isActive) {
                            continuation.resumeWithException(
                                PlaybackUnavailableException("Not connected to media service")
                            )
                        }
                    }
                ) {
                    if (continuation.isActive) {
                        connector.clearAndAddAll(songsCopy)
                        continuation.resume(Unit)
                    }
                }
            }
        }
    }

    // Commands

    override fun playPause() = runWhenConnected { connector.playPause() }

    override fun skipToPrevious() = runWhenConnected { connector.skipToPrevious() }

    override fun skipToNext() = runWhenConnected { connector.skipToNext() }

    override fun seekBack() = runWhenConnected { connector.seekBack() }

    override fun seekForward() = runWhenConnected { connector.seekForward() }

    override fun setCurrentPosition(position: Int) =
        runWhenConnected { connector.setCurrentPosition(position) }

    override fun addToQueue(song: Song) = runWhenConnected { connector.addToQueue(song) }

    fun addToQueue(playlistItem: PlaylistItem) =
        runWhenConnected { connector.addToQueue(playlistItem) }

    override fun addSongsToQueue(songs: List<Song>) {
        val songsCopy = songs.toList()
        runWhenConnected { connector.addSongsToQueue(songsCopy) }
    }

    fun addToQueue(songs: List<PlaylistItem>) {
        val itemsCopy = songs.toList()
        runWhenConnected { connector.addToQueue(itemsCopy) }
    }

    override fun addNext(song: Song) = runWhenConnected { connector.addNext(song) }

    fun addNext(item: PlaylistItem) = runWhenConnected { connector.addNext(item) }

    override fun playOneTrack(song: Song) = runWhenConnected { connector.playOneTrack(song) }

    override fun playTrackAt(index: Int) = runWhenConnected { connector.playTrackAt(index) }

    override fun clearAndAddAll(songs: List<Song>) {
        val songsCopy = songs.toList()
        runWhenConnected { connector.clearAndAddAll(songsCopy) }
    }

    override fun removeTrackAt(index: Int) = runWhenConnected { connector.removeTrackAt(index) }

    override fun moveTrack(from: Int, to: Int) = runWhenConnected { connector.moveTrack(from, to) }

    override fun switchRepeatMode() = runWhenConnected { connector.switchRepeatMode() }

    override fun switchShuffleMode() = runWhenConnected { connector.switchShuffleMode() }

    override fun clearQueue() = runWhenConnected { connector.clearQueue() }
}
