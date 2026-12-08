package com.ptoubekis.musicplayer.data;

import java.util.ArrayList;
import java.util.List;

public class QueueInfo {

    private List<Song> queue;
    private int currentSong;
    private int currentPosition; // in milliseconds
    private RepeatMode repeatMode;
    private boolean shuffleModeEnabled;

    public QueueInfo() {
        queue = new ArrayList<>();
        currentSong = -1;
    }

    public int getCurrentSong() {
        return currentSong;
    }

    public int getCurrentPosition() {
        return currentPosition;
    }

    public RepeatMode getRepeatMode() {
        return repeatMode;
    }

    public boolean getShuffleMode() {
        return shuffleModeEnabled;
    }

    public int getSize() {
        return this.queue.size();
    }

    public Song getSongAt(int index) {
        return this.queue.get(index);
    }

    public List<Song> getQueue() {
        return new ArrayList<>(queue);
    }

    public static class Builder {
        private final List<Song> queue;
        private int currentSong;
        private int currentPosition; // in milliseconds
        private RepeatMode repeatMode;
        private boolean shuffleModeEnabled;
        private boolean hasBuilt = false;

        public Builder() {
            queue = new ArrayList<>();
            currentSong = -1;
        }

        private void checkHasBuilt() {
            if (hasBuilt) {
                throw new IllegalStateException("Cannot use the builder once an object has been built");
            }
        }

        public void setCurrentSong(int currentSong) {
            checkHasBuilt();
            this.currentSong = currentSong;
        }

        public void setCurrentPosition(int currentPosition) {
            checkHasBuilt();
            this.currentPosition = currentPosition;
        }

        public void setRepeatMode(RepeatMode repeatMode) {
            checkHasBuilt();
            this.repeatMode = repeatMode;
        }

        public void setShuffleModeEnabled(boolean shuffleModeEnabled) {
            checkHasBuilt();
            this.shuffleModeEnabled = shuffleModeEnabled;
        }

        public void addSong(Song song) {
            checkHasBuilt();
            this.queue.add(song);
        }

        public QueueInfo build() {
            checkHasBuilt();
            QueueInfo queueInfo = new QueueInfo();
            queueInfo.queue = queue;
            queueInfo.currentSong = currentSong;
            queueInfo.currentPosition = currentPosition;
            queueInfo.repeatMode = repeatMode;
            queueInfo.shuffleModeEnabled = shuffleModeEnabled;
            hasBuilt = true;
            return queueInfo;
        }
    }
}
