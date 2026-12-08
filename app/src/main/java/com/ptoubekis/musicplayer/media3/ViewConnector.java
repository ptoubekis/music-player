package com.ptoubekis.musicplayer.media3;

import android.os.Bundle;
import android.os.SystemClock;
import android.util.Log;

import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.Player;
import androidx.media3.session.MediaController;

import com.ptoubekis.musicplayer.data.Album;
import com.ptoubekis.musicplayer.data.PlaybackState;
import com.ptoubekis.musicplayer.data.PlaylistItem;
import com.ptoubekis.musicplayer.data.RepeatMode;
import com.ptoubekis.musicplayer.data.Song;
import com.ptoubekis.musicplayer.playback.ViewControllerConnector;

import java.util.ArrayList;
import java.util.List;

public class ViewConnector implements ViewControllerConnector {

    private MediaController mediaController;
    private static final String TAG = "ViewConnector";
    /**
     * Key of the media metadata extras holding the MediaStore media ID of an item (a long).
     */
    public static final String EXTRA_MEDIA_ID = "mediaId";
    /**
     * Key of the media metadata extras holding the MediaStore album ID of an item (a long).
     */
    public static final String EXTRA_ALBUM_ID = "albumId";

    public ViewConnector() {
    }

    public void setMediaController(MediaController mediaController) {
        this.mediaController = mediaController;
    }

    /**
     * Returns whether there is a media controller and all the {@code commands} are available,
     * logging a warning when a command is not available.
     *
     * @param operation the description of the operation for the warning, such as "Adding items
     *                  to queue"
     */
    private boolean canSend(String operation, @Player.Command int... commands) {
        if (mediaController == null) {
            return false;
        }
        for (int command : commands) {
            if (!mediaController.isCommandAvailable(command)) {
                Log.w(TAG, operation + " is not allowed");
                return false;
            }
        }
        return true;
    }

    /**
     * Prepares the player if the command is available. Playing also prepares an idle player, so
     * this is not required.
     */
    private void prepareIfAvailable() {
        if (mediaController.isCommandAvailable(Player.COMMAND_PREPARE)) {
            mediaController.prepare();
        }
    }

    public PlaybackState getPlaybackState() {
        PlaybackState info = new PlaybackState();
        if (mediaController != null) {
            Player.Commands commands = mediaController.getAvailableCommands();
            int playbackState = mediaController.getPlaybackState();
            if (commands.contains(Player.COMMAND_GET_CURRENT_MEDIA_ITEM)
                    && mediaController.getCurrentMediaItem() != null) {
                info.currentPosition = (int) mediaController.getCurrentPosition();
            } else {
                info.currentPosition = PlaybackState.POSITION_UNKNOWN;
            }
            info.timestamp = SystemClock.elapsedRealtime();
            info.playing = mediaController.isPlaying();
            info.isToPlay = mediaController.getPlayWhenReady() && playbackState != Player.STATE_ENDED && playbackState != Player.STATE_IDLE;
            info.playEnabled = commands.contains(Player.COMMAND_PLAY_PAUSE);
            info.skipToPreviousEnabled = commands.contains(Player.COMMAND_SEEK_TO_PREVIOUS);
            info.skipToNextEnabled = commands.contains(Player.COMMAND_SEEK_TO_NEXT);
            info.seekBackEnabled = commands.contains(Player.COMMAND_SEEK_BACK);
            info.seekForwardEnabled = commands.contains(Player.COMMAND_SEEK_FORWARD);
        }
        return info;
    }

    public com.ptoubekis.musicplayer.data.MediaMetadata getMediaMetadata() {
        if (mediaController != null) {
            if (mediaController.getCurrentMediaItem() == null) {
                return null;
            }
            com.ptoubekis.musicplayer.data.MediaMetadata info =
                    new com.ptoubekis.musicplayer.data.MediaMetadata();
            MediaMetadata metadata = mediaController.getMediaMetadata();
            info.title = metadata.title == null ? null : metadata.title.toString();
            info.artist = metadata.artist == null ? null : metadata.artist.toString();
            Long durationMs = metadata.durationMs;
            if (durationMs == null) {
                long controllerDuration = mediaController.getDuration();
                info.duration = (controllerDuration == C.TIME_UNSET) ? com.ptoubekis.musicplayer.data.MediaMetadata.DURATION_UNKNOWN : (int) controllerDuration;
            } else {
                info.duration = durationMs.intValue();
            }
            info.albumArtUri = metadata.artworkUri;
            return info;
        }
        return null;
    }

    @Override
    public void playPause() {
        if (!canSend("Playing or pausing", Player.COMMAND_PLAY_PAUSE)) {
            return;
        }
        int playbackState = mediaController.getPlaybackState();
        boolean isToPlay = mediaController.getPlayWhenReady() && playbackState != Player.STATE_ENDED && playbackState != Player.STATE_IDLE;
        if (isToPlay) {
            mediaController.pause();
        } else {
            prepareIfAvailable();
            mediaController.play();
        }
    }

    @Override
    public void skipToPrevious() {
        if (canSend("Skipping to previous", Player.COMMAND_SEEK_TO_PREVIOUS)) {
            mediaController.seekToPrevious();
        }
    }

    @Override
    public void skipToNext() {
        if (canSend("Skipping to next", Player.COMMAND_SEEK_TO_NEXT)) {
            mediaController.seekToNext();
        }
    }

    @Override
    public void seekBack() {
        if (canSend("Seeking back", Player.COMMAND_SEEK_BACK)) {
            mediaController.seekBack();
        }
    }

    @Override
    public void seekForward() {
        if (canSend("Seeking forward", Player.COMMAND_SEEK_FORWARD)) {
            mediaController.seekForward();
        }
    }

    @Override
    public void setCurrentPosition(int position) {
        if (canSend("Seeking", Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM)) {
            mediaController.seekTo(position);
        }
    }

    private static int counter = 0;

    public static MediaItem getMediaItemFromSong(Song song) {
        MediaMetadata.Builder metadataBuilder = new MediaMetadata.Builder();
        Bundle extras = new Bundle();
        metadataBuilder.setTitle(song.getTitle());
        metadataBuilder.setArtist(song.getArtist());
        int duration = song.getDuration();
        if (duration >= 0) {
            metadataBuilder.setDurationMs((long) duration);
        }
        long albumId = song.getAlbumId();
        if (albumId != Song.ALBUM_ID_UNKNOWN) {
            metadataBuilder.setArtworkUri(Album.getAlbumArtUri(albumId));
            extras.putLong(EXTRA_ALBUM_ID, albumId);
        }
        long mediaId = song.getMediaId();
        if (mediaId != Song.MEDIA_ID_UNKNOWN) {
            extras.putLong(EXTRA_MEDIA_ID, mediaId);
        }
        MediaItem.Builder builder = new MediaItem.Builder();
        builder.setMediaId((counter++) + "");
        builder.setUri(song.getUri());
        metadataBuilder.setExtras(extras);
        builder.setMediaMetadata(metadataBuilder.build());
        return builder.build();
    }

    public static MediaItem getMediaItemFromPlaylistItem(PlaylistItem playlistItem) {
        MediaMetadata.Builder metadataBuilder = new MediaMetadata.Builder();
        Bundle extras = new Bundle();
        metadataBuilder.setTitle(playlistItem.getTitle());
        metadataBuilder.setArtist(playlistItem.getArtist());
        int duration = playlistItem.getDurationMillis();
        if (duration >= 0) {
            metadataBuilder.setDurationMs((long) duration);
        }
        long albumId = playlistItem.getAlbumId();
        if (albumId != PlaylistItem.ALBUM_ID_UNKNOWN) {
            metadataBuilder.setArtworkUri(Album.getAlbumArtUri(albumId));
            extras.putLong(EXTRA_ALBUM_ID, albumId);
        }
        long mediaId = playlistItem.getMediaId();
        if (mediaId != PlaylistItem.MEDIA_ID_UNKNOWN) {
            extras.putLong(EXTRA_MEDIA_ID, mediaId);
        }
        metadataBuilder.setExtras(extras);
        MediaItem.Builder builder = new MediaItem.Builder();
        builder.setMediaId((counter++) + "");
        builder.setUri(playlistItem.getUri());
        builder.setMediaMetadata(metadataBuilder.build());
        return builder.build();
    }

    private static boolean hasUri(Song song) {
        if (song.getUri() == null) {
            Log.w(TAG, "Song has no URI, operation cancelled: " + song.getTitle());
            return false;
        }
        return true;
    }

    private static boolean hasUri(PlaylistItem playlistItem) {
        if (!playlistItem.hasUri()) {
            Log.w(TAG, "Playlist item has no URI, operation cancelled: " + playlistItem.getTitle());
            return false;
        }
        return true;
    }

    private static boolean allSongsHaveUri(List<Song> songs) {
        for (Song song : songs) {
            if (!hasUri(song)) {
                return false;
            }
        }
        return true;
    }

    @Override
    public void addToQueue(Song song) {
        if (!canSend("Adding items to queue", Player.COMMAND_CHANGE_MEDIA_ITEMS)) {
            return;
        }
        if (!hasUri(song)) {
            return;
        }
        mediaController.addMediaItem(getMediaItemFromSong(song));
    }

    @Override
    public void addToQueue(PlaylistItem playlistItem) {
        if (!canSend("Adding items to queue", Player.COMMAND_CHANGE_MEDIA_ITEMS)) {
            return;
        }
        if (playlistItem.getType() == PlaylistItem.TYPE_LOCAL && hasUri(playlistItem)) {
            mediaController.addMediaItem(getMediaItemFromPlaylistItem(playlistItem));
        }
    }

    @Override
    public void addSongsToQueue(List<Song> songs) {
        if (!canSend("Adding items to queue", Player.COMMAND_CHANGE_MEDIA_ITEMS)) {
            return;
        }
        if (!allSongsHaveUri(songs)) {
            return;
        }
        List<MediaItem> mediaItems = new ArrayList<>(songs.size());
        for (Song song : songs) {
            mediaItems.add(getMediaItemFromSong(song));
        }
        mediaController.addMediaItems(mediaItems);
    }

    @Override
    public void addToQueue(List<PlaylistItem> items) {
        if (!canSend("Adding items to queue", Player.COMMAND_CHANGE_MEDIA_ITEMS)) {
            return;
        }
        List<MediaItem> mediaItems = new ArrayList<>(items.size());
        for (PlaylistItem item : items) {
            if (item.getType() == PlaylistItem.TYPE_LOCAL) {
                if (!hasUri(item)) {
                    return;
                }
                mediaItems.add(getMediaItemFromPlaylistItem(item));
            }
        }
        mediaController.addMediaItems(mediaItems);
    }

    @Override
    public void addNext(Song song) {
        if (!canSend("Adding items to queue", Player.COMMAND_CHANGE_MEDIA_ITEMS)) {
            return;
        }
        if (!hasUri(song)) {
            return;
        }
        MediaItem mediaItem = getMediaItemFromSong(song);
        mediaController.addMediaItem(mediaController.getCurrentMediaItemIndex() + 1, mediaItem);
    }

    @Override
    public void addNext(PlaylistItem item) {
        if (!canSend("Adding items to queue", Player.COMMAND_CHANGE_MEDIA_ITEMS)) {
            return;
        }
        if (item.getType() == PlaylistItem.TYPE_LOCAL && hasUri(item)) {
            MediaItem mediaItem = getMediaItemFromPlaylistItem(item);
            mediaController.addMediaItem(mediaController.getCurrentMediaItemIndex() + 1, mediaItem);
        }
    }

    @Override
    public void playOneTrack(Song song) {
        if (!canSend("Playing one track", Player.COMMAND_SET_MEDIA_ITEM,
                Player.COMMAND_PLAY_PAUSE)) {
            return;
        }
        if (!hasUri(song)) {
            return;
        }
        mediaController.setMediaItem(getMediaItemFromSong(song));
        prepareIfAvailable();
        mediaController.play();
    }

    @Override
    public void playTrackAt(int index) {
        if (canSend("Playing a track of the queue", Player.COMMAND_SEEK_TO_MEDIA_ITEM,
                Player.COMMAND_PLAY_PAUSE)) {
            mediaController.seekToDefaultPosition(index);
            mediaController.play();
        }
    }

    @Override
    public void clearAndAddAll(List<Song> songs) {
        if (!canSend("Replacing the queue", Player.COMMAND_PLAY_PAUSE,
                Player.COMMAND_CHANGE_MEDIA_ITEMS)) {
            return;
        }
        if (!allSongsHaveUri(songs)) {
            return;
        }
        mediaController.setPlayWhenReady(false);
        List<MediaItem> mediaItems = new ArrayList<>(songs.size());
        for (Song song : songs) {
            mediaItems.add(getMediaItemFromSong(song));
        }
        mediaController.setMediaItems(mediaItems);
    }

    @Override
    public void removeTrackAt(int index) {
        if (!canSend("Removing items", Player.COMMAND_CHANGE_MEDIA_ITEMS,
                Player.COMMAND_PLAY_PAUSE)) {
            return;
        }
        if (mediaController.getMediaItemCount() == 1) {
            mediaController.setPlayWhenReady(false);
        }
        mediaController.removeMediaItem(index);
    }

    @Override
    public void moveTrack(int from, int to) {
        if (!canSend("Moving items", Player.COMMAND_CHANGE_MEDIA_ITEMS)) {
            return;
        }
        mediaController.moveMediaItem(from, to);
    }

    public static RepeatMode getRepeatModeFromNewApi(int repeatMode) {
        RepeatMode repeatModeEnum;
        if (repeatMode == Player.REPEAT_MODE_OFF) {
            repeatModeEnum = RepeatMode.REPEAT_NONE;
        } else if (repeatMode == Player.REPEAT_MODE_ONE) {
            repeatModeEnum = RepeatMode.REPEAT_ONE;
        } else if (repeatMode == Player.REPEAT_MODE_ALL) {
            repeatModeEnum = RepeatMode.REPEAT_ALL;
        } else {
            repeatModeEnum = RepeatMode.REPEAT_NONE;
        }
        return repeatModeEnum;
    }

    public static int getNewApiRepeatMode(RepeatMode repeatMode) {
        int value;
        if (repeatMode == RepeatMode.REPEAT_NONE) {
            value = Player.REPEAT_MODE_OFF;
        } else if (repeatMode == RepeatMode.REPEAT_ONE) {
            value = Player.REPEAT_MODE_ONE;
        } else if (repeatMode == RepeatMode.REPEAT_ALL) {
            value = Player.REPEAT_MODE_ALL;
        } else {
            value = Player.REPEAT_MODE_OFF;
        }
        return value;
    }

    @Override
    public void switchRepeatMode() {
        if (canSend("Changing the repeat mode", Player.COMMAND_SET_REPEAT_MODE)) {
            int repeatMode = mediaController.getRepeatMode();
            int newRepeatMode;
            if (repeatMode == Player.REPEAT_MODE_OFF) {
                newRepeatMode = Player.REPEAT_MODE_ONE;
            } else if (repeatMode == Player.REPEAT_MODE_ONE) {
                newRepeatMode = Player.REPEAT_MODE_ALL;
            } else {
                newRepeatMode = Player.REPEAT_MODE_OFF;
            }
            mediaController.setRepeatMode(newRepeatMode);
        }
    }

    @Override
    public void switchShuffleMode() {
        if (canSend("Changing the shuffle mode", Player.COMMAND_SET_SHUFFLE_MODE)) {
            boolean shuffleModeEnabled = mediaController.getShuffleModeEnabled();
            mediaController.setShuffleModeEnabled(!shuffleModeEnabled);
        }
    }

    @Override
    public void clearQueue() {
        if (!canSend("Clearing the queue", Player.COMMAND_CHANGE_MEDIA_ITEMS,
                Player.COMMAND_PLAY_PAUSE)) {
            return;
        }
        mediaController.setPlayWhenReady(false);
        mediaController.clearMediaItems();
    }
}
