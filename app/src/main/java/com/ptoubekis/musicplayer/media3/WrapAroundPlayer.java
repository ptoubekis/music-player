package com.ptoubekis.musicplayer.media3;

import androidx.annotation.NonNull;
import androidx.annotation.OptIn;
import androidx.media3.common.ForwardingSimpleBasePlayer;
import androidx.media3.common.Player;
import androidx.media3.common.Timeline;
import androidx.media3.common.util.UnstableApi;

import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;

/**
 * Player that wraps "seek to next" from the last item to the first one.
 * The seek to next commands are available only when there is more than one item.
 * <p>
 * {@link ForwardingSimpleBasePlayer} computes the state again after every event of the wrapped
 * player and tells the listeners about any difference, so a change of the commands caused only by
 * a change of the number of items is also reported.
 */
@OptIn(markerClass = UnstableApi.class)
public class WrapAroundPlayer extends ForwardingSimpleBasePlayer {

    public WrapAroundPlayer(Player player) {
        super(player);
    }

    @NonNull
    @Override
    protected State getState() {
        State state = super.getState();
        Commands.Builder builder = state.availableCommands.buildUpon();
        if (state.timeline.getWindowCount() > 1) {
            builder.addAll(COMMAND_SEEK_TO_NEXT, COMMAND_SEEK_TO_NEXT_MEDIA_ITEM);
        } else {
            builder.removeAll(COMMAND_SEEK_TO_NEXT, COMMAND_SEEK_TO_NEXT_MEDIA_ITEM);
        }
        return state.buildUpon().setAvailableCommands(builder.build()).build();
    }

    /**
     * Ignores a request to play while the queue is empty. Otherwise the player would wait to play,
     * and the first track added to the queue would start playing. All play requests go through
     * the session's player: the app's buttons, the notification, and the media buttons of
     * headsets, Bluetooth devices and other controllers.
     */
    @NonNull
    @Override
    protected ListenableFuture<?> handleSetPlayWhenReady(boolean playWhenReady) {
        if (playWhenReady && getPlayer().getCurrentTimeline().isEmpty()) {
            return Futures.immediateVoidFuture();
        }
        return super.handleSetPlayWhenReady(playWhenReady);
    }

    @NonNull
    @Override
    protected ListenableFuture<?> handleSeek(int mediaItemIndex, long positionMs, int seekCommand) {
        if ((seekCommand == COMMAND_SEEK_TO_NEXT || seekCommand == COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                && seekToFirstIfLast()) {
            return Futures.immediateVoidFuture();
        }
        return super.handleSeek(mediaItemIndex, positionMs, seekCommand);
    }

    /**
     * Seek the wrapped player to the first item when the current item is the last one
     *
     * @return true if the seek was performed
     */
    private boolean seekToFirstIfLast() {
        Player player = getPlayer();
        if (player.getMediaItemCount() > 1 && !player.hasNextMediaItem()) {
            Timeline timeline = player.getCurrentTimeline();
            player.seekToDefaultPosition(timeline.getFirstWindowIndex(player.getShuffleModeEnabled()));
            return true;
        }
        return false;
    }
}
