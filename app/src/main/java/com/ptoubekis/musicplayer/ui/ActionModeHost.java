package com.ptoubekis.musicplayer.ui;

import androidx.annotation.NonNull;

public interface ActionModeHost {
    /**
     * @param hasBottomBar whether the fragment shows its own bottom bar, with the same background
     *                     as the host's, in place of the host's bottom content
     */
    void onActionModeStarted(boolean hasBottomBar);

    /**
     * @param bottomBarExitDuration the time in ms the fragment's own bottom bar takes to leave. A
     *                              host that shows content in its place waits for it first.
     * @param onSettled             to be run once, when the host has finished its changes for the
     *                              end of the action mode. A host that gives back space it took
     *                              from the fragment runs it right before doing so, so that the
     *                              fragment can release that space in the same layout pass.
     */
    void onActionModeDestroyed(long bottomBarExitDuration, @NonNull Runnable onSettled);
}
