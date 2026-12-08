package com.ptoubekis.musicplayer.viewmodels;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import androidx.lifecycle.viewmodel.CreationExtras;

import com.ptoubekis.musicplayer.AppContainer;
import com.ptoubekis.musicplayer.data.MediaMetadata;
import com.ptoubekis.musicplayer.data.PlaybackState;
import com.ptoubekis.musicplayer.data.PlaylistItem;
import com.ptoubekis.musicplayer.data.QueueItem;
import com.ptoubekis.musicplayer.data.RepeatMode;
import com.ptoubekis.musicplayer.data.Song;
import com.ptoubekis.musicplayer.playback.PlaybackController;
import com.ptoubekis.musicplayer.repositories.LibraryRepository;

import java.util.Collections;
import java.util.List;

public class MusicViewModel extends ViewModel {

    public static final ViewModelProvider.Factory FACTORY = new ViewModelProvider.Factory() {
        @NonNull
        @Override
        @SuppressWarnings("unchecked")
        public <T extends ViewModel> T create(@NonNull Class<T> modelClass,
                                              @NonNull CreationExtras extras) {
            AppContainer container = ViewModelExtras.getAppContainer(extras);
            return (T) new MusicViewModel(
                    container.getPlaybackController(), container.getLibraryRepository());
        }
    };

    private final LiveData<List<QueueItem>> queueItems;
    private final LiveData<PlaybackState> playbackState;
    private final LiveData<MediaMetadata> mediaMetadata;
    private final LiveData<RepeatMode> repeatMode;
    private final LiveData<Boolean> shuffleModeEnabled;

    private final PlaybackController playbackController;
    private final LibraryRepository libraryRepository;

    public MusicViewModel(@NonNull PlaybackController playbackController,
                          @NonNull LibraryRepository libraryRepository) {
        this.playbackController = playbackController;
        this.libraryRepository = libraryRepository;
        queueItems = LiveDataUtils.mirrorAsLiveData(this, playbackController.getQueueFlow());
        playbackState = LiveDataUtils.mirrorAsLiveData(this, playbackController.getPlaybackStateFlow());
        mediaMetadata = LiveDataUtils.mirrorAsLiveDataWithNulls(this, playbackController.getMediaMetadataFlow());
        repeatMode = LiveDataUtils.mirrorAsLiveData(this, playbackController.getRepeatModeFlow());
        shuffleModeEnabled = LiveDataUtils.mirrorAsLiveData(this,
                playbackController.getShuffleModeEnabledFlow());
    }

    public LiveData<List<QueueItem>> getQueueItems() {
        return queueItems;
    }

    public LiveData<PlaybackState> getPlaybackState() {
        return playbackState;
    }

    public LiveData<MediaMetadata> getMediaMetadata() {
        return mediaMetadata;
    }

    public LiveData<RepeatMode> getRepeatMode() {
        return repeatMode;
    }

    public LiveData<Boolean> getShuffleModeEnabled() {
        return shuffleModeEnabled;
    }

    // Playback

    public void playPause() {
        playbackController.playPause();
    }

    public void skipToPrevious() {
        playbackController.skipToPrevious();
    }

    public void skipToNext() {
        playbackController.skipToNext();
    }

    public void seekBack() {
        playbackController.seekBack();
    }

    public void seekForward() {
        playbackController.seekForward();
    }

    public void seekTo(int position) {
        playbackController.setCurrentPosition(position);
    }

    public void switchRepeatMode() {
        playbackController.switchRepeatMode();
    }

    public void switchShuffleMode() {
        playbackController.switchShuffleMode();
    }

    // Queue

    /**
     * Adds {@code song} to the end of the queue, and moves its album to the top of the library.
     */
    public void addToQueue(@NonNull Song song) {
        playbackController.addToQueue(song);
        libraryRepository.promoteAlbumOf(song);
    }

    /**
     * Adds {@code songs} to the end of the queue, without moving any album in the library.
     */
    public void addSongsToQueue(@NonNull List<Song> songs) {
        playbackController.addSongsToQueue(songs);
    }

    /**
     * Whether "Add next" can be offered. With shuffle mode enabled, an item added after the
     * current one is placed at a random position in the play order, so it would not play next.
     */
    public boolean isAddNextAvailable() {
        return !Boolean.TRUE.equals(playbackController.getShuffleModeEnabledFlow().getValue());
    }

    /**
     * Adds {@code song} after the current item, and moves its album to the top of the library.
     */
    public void addNext(@NonNull Song song) {
        playbackController.addNext(song);
        libraryRepository.promoteAlbumOf(song);
    }

    /**
     * Adds {@code item} to the end of the queue if it is local, using the matching song in the
     * library when possible.
     */
    public void addToQueue(@NonNull PlaylistItem item) {
        for (Song song : libraryRepository.resolveSongs(Collections.singletonList(item))) {
            playbackController.addToQueue(song);
        }
    }

    /**
     * Adds the local {@code items} to the end of the queue, using the matching songs in the library
     * when possible, as loading a playlist does.
     */
    public void addPlaylistItemsToQueue(@NonNull List<PlaylistItem> items) {
        playbackController.addSongsToQueue(libraryRepository.resolveSongs(items));
    }

    /**
     * Adds {@code item} after the current item if it is local, using the matching song in the
     * library when possible.
     */
    public void addNext(@NonNull PlaylistItem item) {
        for (Song song : libraryRepository.resolveSongs(Collections.singletonList(item))) {
            playbackController.addNext(song);
        }
    }

    public void playTrackAt(int index) {
        playbackController.playTrackAt(index);
    }

    public void removeTrackAt(int index) {
        playbackController.removeTrackAt(index);
    }

    public void moveTrack(int from, int to) {
        playbackController.moveTrack(from, to);
    }

    public void clearQueue() {
        playbackController.clearQueue();
    }

    // Library

    /**
     * Moves the album with {@code albumId} to the top of the library.
     */
    public void promoteAlbum(long albumId) {
        libraryRepository.promoteAlbum(albumId);
    }

}
