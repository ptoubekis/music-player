package com.ptoubekis.musicplayer.ui;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;

import com.ptoubekis.musicplayer.data.PlaybackState;

/**
 * Periodically reports the extrapolated playback position on the main thread while playing.
 * <p>
 * Updates only run while the attached lifecycle is at least STARTED: they pause in onStop, resume
 * in onStart, and the handler detaches itself when the lifecycle is destroyed. Without an attached
 * lifecycle, no periodic updates are made.
 */
public class PlaybackProgressTicker implements DefaultLifecycleObserver {

    private static final int UPDATE_INTERVAL = 500;

    private final UpdateCallback callback;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = this::tick;
    @Nullable
    private Lifecycle lifecycle;

    private boolean hasState;
    private int position;
    private long timestamp;
    private boolean playing;

    public PlaybackProgressTicker(@NonNull UpdateCallback callback) {
        this.callback = callback;
    }

    public PlaybackProgressTicker(@NonNull LifecycleOwner owner, @NonNull UpdateCallback callback) {
        this(callback);
        attach(owner);
    }

    /**
     * Attaches to the lifecycle of {@code owner}, detaching from any previous one.
     */
    public void attach(@NonNull LifecycleOwner owner) {
        detach();
        lifecycle = owner.getLifecycle();
        // Dispatches onStart right away if the lifecycle is already started
        lifecycle.addObserver(this);
    }

    /**
     * Detaches from the current lifecycle, if any, and stops the updates.
     */
    public void detach() {
        if (lifecycle != null) {
            lifecycle.removeObserver(this);
            lifecycle = null;
        }
        handler.removeCallbacks(tick);
    }

    /**
     * Sets the playback state and reports the current position right away.
     */
    public void setState(@Nullable PlaybackState state) {
        if (state == null) {
            setState(0, SystemClock.elapsedRealtime(), false);
        } else {
            setState(state.currentPosition, state.timestamp, state.playing);
        }
    }

    /**
     * Sets the playback state and reports the current position right away.
     *
     * @param positionMillis  the position at {@code timestampMillis}, or a negative value if unknown
     * @param timestampMillis the {@link SystemClock#elapsedRealtime()} at which the position was read
     * @param playing         whether the position is advancing
     */
    public void setState(int positionMillis, long timestampMillis, boolean playing) {
        this.position = positionMillis;
        this.timestamp = timestampMillis;
        this.playing = playing;
        this.hasState = true;
        handler.removeCallbacks(tick);
        tick();
    }

    /**
     * Reports the current position right away, if a state has been set. Should be called when
     * something that the display of the position depends on changes, such as the duration.
     */
    public void refresh() {
        if (hasState) {
            handler.removeCallbacks(tick);
            tick();
        }
    }

    private int getCurrentPosition() {
        if (position < 0) {
            return 0;
        }
        if (!playing) {
            return position;
        }
        long elapsed = Math.max(0, SystemClock.elapsedRealtime() - timestamp);
        return (int) Math.min(Integer.MAX_VALUE, position + elapsed);
    }

    private boolean isActive() {
        return lifecycle != null && lifecycle.getCurrentState().isAtLeast(Lifecycle.State.STARTED);
    }

    private void tick() {
        callback.update(getCurrentPosition());
        if (playing && isActive()) {
            handler.postDelayed(tick, UPDATE_INTERVAL);
        }
    }

    @Override
    public void onStart(@NonNull LifecycleOwner owner) {
        refresh();
    }

    @Override
    public void onStop(@NonNull LifecycleOwner owner) {
        handler.removeCallbacks(tick);
    }

    @Override
    public void onDestroy(@NonNull LifecycleOwner owner) {
        detach();
    }

    public interface UpdateCallback {
        void update(int currentPosition);
    }
}
