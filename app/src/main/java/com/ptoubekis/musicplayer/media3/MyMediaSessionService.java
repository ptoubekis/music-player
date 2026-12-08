package com.ptoubekis.musicplayer.media3;

import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.KeyEvent;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.OptIn;
import androidx.annotation.VisibleForTesting;
import androidx.core.app.NotificationChannelCompat;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.app.ServiceCompat;
import androidx.core.content.IntentCompat;
import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.Timeline;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.session.DefaultMediaNotificationProvider;
import androidx.media3.session.MediaNotification;
import androidx.media3.session.MediaSession;
import androidx.media3.session.MediaSessionService;

import com.google.common.collect.ImmutableList;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import com.ptoubekis.musicplayer.R;
import com.ptoubekis.musicplayer.data.QueueInfo;
import com.ptoubekis.musicplayer.data.RepeatMode;
import com.ptoubekis.musicplayer.data.Song;
import com.ptoubekis.musicplayer.repositories.MediaStoreRepository;
import com.ptoubekis.musicplayer.repositories.QueueRepository;
import com.ptoubekis.musicplayer.ui.MainActivity;

import org.json.JSONException;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

@OptIn(markerClass = UnstableApi.class)
public class MyMediaSessionService extends MediaSessionService {

    private MediaSession mediaSession;
    // The player wrapped by the session. The queue is saved from it, not from the session's
    // player, because the wrapper updates its state only after the listeners added before it.
    private ExoPlayer exoPlayer;
    private QueueRepository queueRepository;
    // Number of items that failed in a row, to stop when none of the queue can be played
    private int consecutiveErrorCount = 0;
    private static final String TAG = "MyMediaSessionService";
    /**
     * Key of the session extras holding the media IDs (as a string array list) of the queue items
     * that failed to play.
     */
    public static final String EXTRA_ERROR_MEDIA_IDS = "errorMediaIds";
    // Media IDs of the queue items that failed to play
    private final Set<String> errorMediaIds = new HashSet<>();
    private static final int NOTIFICATION_ID = 1;
    // The placeholder notification of meetForegroundStartRequirement, removed at once. Not the
    // media notification's ID, so that removing it leaves the media notification alone.
    private static final int PLACEHOLDER_NOTIFICATION_ID = 2;
    // How long the system gives a service started in the foreground to call startForeground
    private static final long FOREGROUND_START_TIMEOUT_MS = 10_000;
    private static final String CHANNEL_ID = "my_channel";
    // Shown in the icons and the descriptions of the seek back and seek forward buttons
    private static final long SEEK_INCREMENT_MS = 5000;
    // Delay before saving the queue after a change, so that a burst of changes is saved once
    private static final long SAVE_QUEUE_DELAY_MS = 1000;
    // Maximum time onDestroy waits for the pending saves to finish
    private static final long SAVE_QUEUE_TIMEOUT_MS = 2000;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    // Writes the queue file, one save at a time and in the order they were requested
    private ExecutorService saveQueueExecutor;
    private final Runnable saveQueueRunnable = this::saveQueue;
    // Until this time (SystemClock.elapsedRealtime), a media button start may still require a
    // call to startForeground. 0 when none is pending.
    private long foregroundStartDeadlineMs = 0;

    /**
     * Saves the queue while the service runs, as the system can kill the process without calling
     * onDestroy. It is saved at once when playback pauses, and after a delay when the queue, the
     * current item, or the repeat or shuffle mode changes, or on a seek while paused. While
     * playing, the position changes constantly anyway, and the save on pause covers it.
     */
    private final Player.Listener saveQueueListener = new Player.Listener() {
        @Override
        public void onEvents(@NonNull Player player, @NonNull Player.Events events) {
            if (events.contains(Player.EVENT_PLAY_WHEN_READY_CHANGED) && !player.getPlayWhenReady()) {
                saveQueueNow();
            } else if (events.containsAny(Player.EVENT_TIMELINE_CHANGED,
                    Player.EVENT_MEDIA_ITEM_TRANSITION, Player.EVENT_REPEAT_MODE_CHANGED,
                    Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED)
                    || (events.contains(Player.EVENT_POSITION_DISCONTINUITY)
                    && !player.getPlayWhenReady())) {
                mainHandler.removeCallbacks(saveQueueRunnable);
                mainHandler.postDelayed(saveQueueRunnable, SAVE_QUEUE_DELAY_MS);
            }
        }
    };

    @Nullable
    @Override
    public MediaSession onGetSession(@NonNull MediaSession.ControllerInfo controllerInfo) {
        return mediaSession;
    }

    @Override
    public int onStartCommand(@Nullable Intent intent, int flags, int startId) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && intent != null
                && Intent.ACTION_MEDIA_BUTTON.equals(intent.getAction())) {
            KeyEvent keyEvent = IntentCompat.getParcelableExtra(
                    intent, Intent.EXTRA_KEY_EVENT, KeyEvent.class);
            if (keyEvent != null && isForegroundStartKey(keyEvent.getKeyCode())) {
                foregroundStartDeadlineMs =
                        SystemClock.elapsedRealtime() + FOREGROUND_START_TIMEOUT_MS;
            }
        }
        // Handles the media button intent, which stops the player for a dismissal
        int result = super.onStartCommand(intent, flags, startId);
        if (intent != null && intent.getBooleanExtra(
                MediaNotification.NOTIFICATION_DISMISSED_EVENT_KEY, false)) {
            // The notification was swiped away: end the service instead of leaving it running
            // without a notification. Posted so that it runs after the stop command, which the
            // session also posts to the main thread.
            mainHandler.post(this::pauseAllPlayersAndStopSelf);
        }
        return result;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        queueRepository = new QueueRepository(this);
        saveQueueExecutor = Executors.newSingleThreadExecutor(r -> new Thread(r, "SaveQueue"));
        // Build player
        ExoPlayer.Builder playerBuilder = new ExoPlayer.Builder(this);
        playerBuilder.setAudioAttributes(AudioAttributes.DEFAULT, true);
        playerBuilder.setHandleAudioBecomingNoisy(true);
        playerBuilder.setMaxSeekToPreviousPositionMs(5000);
        playerBuilder.setSeekBackIncrementMs(SEEK_INCREMENT_MS);
        playerBuilder.setSeekForwardIncrementMs(SEEK_INCREMENT_MS);
        ExoPlayer player = playerBuilder.build();
        exoPlayer = player;
        player.addListener(new Player.Listener() {
            @Override
            public void onPlayerError(@NonNull PlaybackException error) {
                Log.w(TAG, "Player error: " + error.getErrorCodeName(), error);
                MediaItem currentItem = player.getCurrentMediaItem();
                if (currentItem != null && errorMediaIds.add(currentItem.mediaId)) {
                    publishErrorMediaIds();
                }
                // The player is also prepared when the service starts, so an error
                // must not change the current song unless the user wants playback
                if (player.getPlayWhenReady()) {
                    skipFailedItem(player);
                    if (!player.getPlayWhenReady()) {
                        // Playback gave up, possibly before Media3 started the foreground
                        meetForegroundStartRequirement();
                    }
                }
            }

            @Override
            public void onTimelineChanged(@NonNull Timeline timeline, int reason) {
                if (reason == Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED) {
                    consecutiveErrorCount = 0;
                    removeErrorsOfRemovedItems(player);
                }
                // A queue emptied while playing must not start playing the next track added
                if (timeline.isEmpty() && player.getPlayWhenReady()) {
                    player.setPlayWhenReady(false);
                }
            }

            @Override
            public void onPlaybackStateChanged(int state) {
                if (state == Player.STATE_READY) {
                    consecutiveErrorCount = 0;
                    // The current item plays again successfully
                    MediaItem currentItem = player.getCurrentMediaItem();
                    if (currentItem != null && errorMediaIds.remove(currentItem.mediaId)) {
                        publishErrorMediaIds();
                    }
                }
                // When the last track finishes (with repeat mode off), pause at the beginning
                // of the first track in play order, which with shuffle is not the first item
                if (state == Player.STATE_ENDED) {
                    Timeline timeline = player.getCurrentTimeline();
                    if (!timeline.isEmpty()) {
                        player.seekToDefaultPosition(
                                timeline.getFirstWindowIndex(player.getShuffleModeEnabled()));
                        player.setPlayWhenReady(false);
                    }
                }
            }
        });
        // Load playlist
        player.addListener(saveQueueListener);
        loadPlaylist(player);
        player.prepare();

        // Build session
        MediaSession.Builder sessionBuilder = new MediaSession.Builder(this, new WrapAroundPlayer(player));
        sessionBuilder.setSessionActivity(createSessionActivityPendingIntent());
        sessionBuilder.setCallback(new MediaSession.Callback() {
            @NonNull
            @Override
            public ListenableFuture<MediaSession.MediaItemsWithStartPosition> onPlaybackResumption(
                    @NonNull MediaSession mediaSession,
                    @NonNull MediaSession.ControllerInfo controller,
                    boolean isForPlayback
            ) {
                // The saved queue is already loaded in onCreate, so an empty player here
                // means that the queue was emptied and it must not be restored from the file.
                return Futures.immediateFuture(new MediaSession.MediaItemsWithStartPosition(
                        ImmutableList.of(), C.INDEX_UNSET, C.TIME_UNSET));
            }
        });
        mediaSession = sessionBuilder.build();
        // Notification provider
        DefaultMediaNotificationProvider.Builder providerBuilder = new DefaultMediaNotificationProvider.Builder(this);
        providerBuilder.setChannelId(CHANNEL_ID);
        providerBuilder.setNotificationId(NOTIFICATION_ID);
        providerBuilder.setChannelName(R.string.now_playing);
        setMediaNotificationProvider(providerBuilder.build());
    }

    /**
     * Returns whether a media button with this key code can start the service in the foreground.
     * Media3's MediaButtonReceiver starts it in the foreground only for these keys, and the media
     * notification's play button sends KEYCODE_MEDIA_PLAY_PAUSE.
     */
    @VisibleForTesting
    static boolean isForegroundStartKey(int keyCode) {
        return keyCode == KeyEvent.KEYCODE_MEDIA_PLAY
                || keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
                || keyCode == KeyEvent.KEYCODE_HEADSETHOOK;
    }

    /**
     * Calls startForeground, then stops the foreground and the service, when a media button
     * started the service in the foreground and playback failed before Media3 did so.
     * <p>
     * Media3 calls startForeground only once its notification controller has seen playback
     * start. When the service starts from a media button, that controller connects
     * asynchronously, so a song that fails within milliseconds (a corrupt file, an unsupported
     * format) can make playback give up before it is ever seen playing. Without a call to
     * startForeground, the system then crashes the app. Media3's MediaSessionService does the same
     * when it can't handle a start intent (stopSelfSafely).
     */
    @SuppressLint("InlinedApi") // ServiceCompat ignores the service type before API 29
    private void meetForegroundStartRequirement() {
        long deadline = foregroundStartDeadlineMs;
        foregroundStartDeadlineMs = 0;
        // isPlaybackOngoing tells whether Media3 has called startForeground
        if (SystemClock.elapsedRealtime() >= deadline || isPlaybackOngoing()) {
            return;
        }
        Log.w(TAG, "Playback failed before the service went to the foreground, stopping it");
        try {
            NotificationManagerCompat notificationManager = NotificationManagerCompat.from(this);
            // The media notification's channel, which Media3 may not have created yet
            notificationManager.createNotificationChannel(new NotificationChannelCompat.Builder(
                    CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_LOW)
                    .setName(getString(R.string.now_playing))
                    .build());
            Notification notification = new NotificationCompat.Builder(this, CHANNEL_ID)
                    .setSmallIcon(androidx.media3.session.R.drawable.media3_notification_small_icon)
                    .setVisibility(NotificationCompat.VISIBILITY_SECRET)
                    .setOnlyAlertOnce(true)
                    .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_DEFERRED)
                    .build();
            ServiceCompat.startForeground(this, PLACEHOLDER_NOTIFICATION_ID, notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE);
        } catch (IllegalStateException e) {
            // ForegroundServiceStartNotAllowedException: the start didn't allow the foreground
            Log.w(TAG, "Could not start the foreground", e);
        }
        stopSelf();
    }

    /**
     * Continues with the next item after the current one failed. At the end of the play order,
     * it pauses at the first item when repeat is off, as when the last item ends normally, and
     * otherwise wraps to the first item and keeps playing. Stops playback when every item of the
     * queue has failed in a row.
     */
    private void skipFailedItem(Player player) {
        consecutiveErrorCount++;
        if (consecutiveErrorCount >= player.getMediaItemCount()) {
            consecutiveErrorCount = 0;
            player.setPlayWhenReady(false);
            return;
        }
        int nextIndex = player.getNextMediaItemIndex();
        if (nextIndex == C.INDEX_UNSET) {
            nextIndex = player.getCurrentTimeline().getFirstWindowIndex(player.getShuffleModeEnabled());
            if (player.getRepeatMode() == Player.REPEAT_MODE_OFF) {
                consecutiveErrorCount = 0;
                player.setPlayWhenReady(false);
            }
        }
        player.seekToDefaultPosition(nextIndex);
        player.prepare();
    }

    /**
     * Forgets the errors of the items that are no longer in the queue.
     */
    private void removeErrorsOfRemovedItems(Player player) {
        if (errorMediaIds.isEmpty()) {
            return;
        }
        int count = player.getMediaItemCount();
        Set<String> queueMediaIds = new HashSet<>(count);
        for (int i = 0; i < count; i++) {
            queueMediaIds.add(player.getMediaItemAt(i).mediaId);
        }
        if (errorMediaIds.retainAll(queueMediaIds)) {
            publishErrorMediaIds();
        }
    }

    /**
     * Sends the media IDs of the failed items to the controllers through the session extras.
     */
    private void publishErrorMediaIds() {
        if (mediaSession == null) {
            return;
        }
        Bundle extras = new Bundle();
        extras.putStringArrayList(EXTRA_ERROR_MEDIA_IDS, new ArrayList<>(errorMediaIds));
        mediaSession.setSessionExtras(extras);
    }

    private void loadPlaylist(Player player) {
        // Read queue from file
        try {
            // Only the songs of the queue are read from the library, so that starting the
            // service stays fast with a large library
            QueueInfo queueInfo = queueRepository.readQueueFromFile(new MediaStoreRepository(this));
            int size = queueInfo.getSize();
            final List<MediaItem> newQueue = new ArrayList<>(size);
            for (int i = 0; i < size; i++) {
                Song s = queueInfo.getSongAt(i);
                MediaItem mediaItem = ViewConnector.getMediaItemFromSong(s);
                newQueue.add(mediaItem);
            }
            player.setMediaItems(newQueue);
            int currentIndex = queueInfo.getCurrentSong();
            if (0 <= currentIndex && currentIndex < player.getMediaItemCount()) {
                player.seekTo(currentIndex, queueInfo.getCurrentPosition());
            }
            player.setRepeatMode(ViewConnector.getNewApiRepeatMode(queueInfo.getRepeatMode()));
            player.setShuffleModeEnabled(queueInfo.getShuffleMode());
        } catch (FileNotFoundException ignored) {
        } catch (JSONException | IOException e) {
            Log.d(TAG, "Could not read queue from file", e);
        }
    }

    private Song getSongFromMediaItem(MediaItem mediaItem) {
        MediaMetadata metadata = mediaItem.mediaMetadata;
        Bundle extras = metadata.extras;
        Long durationMs = metadata.durationMs;
        int duration = (durationMs == null) ? Song.DURATION_UNKNOWN : durationMs.intValue();
        long mediaId = Song.MEDIA_ID_UNKNOWN;
        if (extras != null) {
            mediaId = extras.getLong(ViewConnector.EXTRA_MEDIA_ID, Song.MEDIA_ID_UNKNOWN);
        }
        String title = metadata.title == null ? null : String.valueOf(metadata.title);
        String artist = metadata.artist == null ? null : String.valueOf(metadata.artist);
        MediaItem.LocalConfiguration localConfiguration = mediaItem.localConfiguration;
        Uri uri = null;
        if (localConfiguration != null) {
            uri = localConfiguration.uri;
        }
        long albumId = Song.ALBUM_ID_UNKNOWN;
        if (extras != null) {
            albumId = extras.getLong(ViewConnector.EXTRA_ALBUM_ID, Song.ALBUM_ID_UNKNOWN);
        }
        return new Song(-1, "", duration, mediaId, uri, title, artist, albumId);
    }

    /**
     * Saves the queue now, replacing a delayed save.
     */
    private void saveQueueNow() {
        mainHandler.removeCallbacks(saveQueueRunnable);
        saveQueue();
    }

    /**
     * Takes the state of the queue from the player, on the main thread, and writes it to the file
     * on the save executor.
     */
    private void saveQueue() {
        if (exoPlayer == null || saveQueueExecutor == null) {
            return;
        }
        // ExoPlayer's getters return the new state as soon as a call returns, so the save made
        // from saveQueueListener sees the changes of the events it is handling
        ExoPlayer player = exoPlayer;
        int queueSize = player.getMediaItemCount();
        List<Song> songList = new ArrayList<>(queueSize);
        for (int i = 0; i < queueSize; i++) {
            songList.add(getSongFromMediaItem(player.getMediaItemAt(i)));
        }
        int currentIndex = player.getCurrentMediaItemIndex();
        int currentPosition = (int) player.getCurrentPosition();
        RepeatMode repeatMode = ViewConnector.getRepeatModeFromNewApi(player.getRepeatMode());
        boolean shuffleModeEnabled = player.getShuffleModeEnabled();
        QueueRepository repository = queueRepository;
        saveQueueExecutor.execute(() -> {
            try {
                repository.writeQueueToFile(songList, currentIndex, currentPosition, repeatMode,
                        shuffleModeEnabled);
            } catch (IOException | JSONException e) {
                Log.w(TAG, "Could not save queue", e);
            }
        });
    }

    @Override
    public void onTaskRemoved(@Nullable Intent rootIntent) {
        // The process may be killed soon after the app is removed from the recent apps
        saveQueueNow();
        super.onTaskRemoved(rootIntent);
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (mediaSession != null) {
            saveQueueNow();
            // Release player and media session
            mediaSession.getPlayer().release();
            mediaSession.release();
            mediaSession = null;
            exoPlayer = null;
        }
        mainHandler.removeCallbacks(saveQueueRunnable);
        if (saveQueueExecutor != null) {
            // Wait for the last save, as the process may end once the service is destroyed
            saveQueueExecutor.shutdown();
            try {
                if (!saveQueueExecutor.awaitTermination(SAVE_QUEUE_TIMEOUT_MS, TimeUnit.MILLISECONDS)) {
                    Log.w(TAG, "Saving the queue did not finish in time");
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            saveQueueExecutor = null;
        }
    }

    private PendingIntent createSessionActivityPendingIntent() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        int flag = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getActivity(this, 0, intent, flag);
    }
}
