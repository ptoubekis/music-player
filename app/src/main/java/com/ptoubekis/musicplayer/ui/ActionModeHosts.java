package com.ptoubekis.musicplayer.ui;

import android.app.Activity;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;

import java.util.ArrayList;
import java.util.List;

/**
 * Notifies the {@link ActionModeHost}s that contain a fragment, i.e. its ancestor fragments and
 * its activity, when the fragment starts or destroys an action mode.
 */
public final class ActionModeHosts {

    private ActionModeHosts() {
    }

    /**
     * To be called from {@link android.view.ActionMode.Callback#onCreateActionMode}.
     */
    public static void notifyStarted(@NonNull Fragment fragment) {
        notifyStarted(fragment, false);
    }

    /**
     * To be called from {@link android.view.ActionMode.Callback#onCreateActionMode}.
     *
     * @param hasBottomBar whether the fragment shows its own bottom bar, with the same background
     *                     as the hosts', in place of the hosts' bottom content
     */
    public static void notifyStarted(@NonNull Fragment fragment, boolean hasBottomBar) {
        for (ActionModeHost host : getHosts(fragment)) {
            host.onActionModeStarted(hasBottomBar);
        }
    }

    /**
     * To be called from {@link android.view.ActionMode.Callback#onDestroyActionMode}.
     */
    public static void notifyDestroyed(@NonNull Fragment fragment) {
        notifyDestroyed(fragment, 0, () -> {
        });
    }

    /**
     * To be called from {@link android.view.ActionMode.Callback#onDestroyActionMode}.
     *
     * @param bottomBarExitDuration the time in ms the fragment's own bottom bar takes to leave,
     *                              which the hosts wait for before showing content in its place
     * @param onSettled             run once all the hosts have finished their changes for the end
     *                              of the action mode, possibly before this method returns
     */
    public static void notifyDestroyed(@NonNull Fragment fragment, long bottomBarExitDuration,
                                       @NonNull Runnable onSettled) {
        List<ActionModeHost> hosts = getHosts(fragment);
        if (hosts.isEmpty()) {
            onSettled.run();
            return;
        }
        int[] remaining = {hosts.size()};
        for (ActionModeHost host : hosts) {
            boolean[] settled = {false};
            host.onActionModeDestroyed(bottomBarExitDuration, () -> {
                // Each host counts once, even if it runs its callback more than once
                if (settled[0]) return;
                settled[0] = true;
                if (--remaining[0] == 0) {
                    onSettled.run();
                }
            });
        }
    }

    @NonNull
    private static List<ActionModeHost> getHosts(@NonNull Fragment fragment) {
        List<ActionModeHost> hosts = new ArrayList<>();
        Fragment current = fragment.getParentFragment();
        while (current != null) {
            if (current instanceof ActionModeHost) {
                hosts.add((ActionModeHost) current);
            }
            current = current.getParentFragment();
        }
        // The action mode may be destroyed after the fragment has been detached
        Activity activity = fragment.getActivity();
        if (activity instanceof ActionModeHost) {
            hosts.add((ActionModeHost) activity);
        }
        return hosts;
    }
}
