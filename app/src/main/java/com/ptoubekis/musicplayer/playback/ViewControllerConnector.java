package com.ptoubekis.musicplayer.playback;

import com.ptoubekis.musicplayer.data.PlaylistItem;
import com.ptoubekis.musicplayer.data.Song;

import java.util.List;

public interface ViewControllerConnector {

    void playPause();

    void skipToPrevious();

    void skipToNext();

    void seekBack();

    void seekForward();

    void setCurrentPosition(int position);

    void addToQueue(Song song);

    void addToQueue(PlaylistItem playlistItem);

    void addSongsToQueue(List<Song> songs);

    void addToQueue(List<PlaylistItem> songs);

    void addNext(Song song);

    void addNext(PlaylistItem item);

    void playOneTrack(Song song);

    void playTrackAt(int index);

    void clearAndAddAll(List<Song> songs);

    void removeTrackAt(int index);

    void moveTrack(int from, int to);

    void switchRepeatMode();

    void switchShuffleMode();

    void clearQueue();
}
