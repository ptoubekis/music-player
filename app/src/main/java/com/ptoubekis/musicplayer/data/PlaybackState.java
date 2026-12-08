package com.ptoubekis.musicplayer.data;

public class PlaybackState {
    /** The position when the state was read, or {@link #POSITION_UNKNOWN}. */
    public int currentPosition;
    /** The {@code SystemClock.elapsedRealtime()} at which {@link #currentPosition} was read. */
    public long timestamp;
    public boolean playing;
    public boolean isToPlay;
    public boolean playEnabled;
    public boolean skipToPreviousEnabled;
    public boolean skipToNextEnabled;
    public boolean seekBackEnabled;
    public boolean seekForwardEnabled;

    public static final int POSITION_UNKNOWN = -1;
}
