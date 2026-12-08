package com.ptoubekis.musicplayer.ui;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.appbar.AppBarLayout;

/**
 * A fragment that shows an app bar for the fragments it contains, which may scroll away with their
 * content.
 */
public interface AppBarHost {

    /**
     * Shows the app bar if it has scrolled away, e.g. when the content changes to one that may
     * not be scrollable.
     */
    void expandAppBar();

    /**
     * The app bar. While it can scroll away, the content is laid out at the height it has when
     * the app bar is hidden, so while the app bar is shown the bottom of the content is out of
     * view, by the app bar's total scroll range plus its offset.
     */
    @NonNull
    AppBarLayout getAppBarLayout();

    /**
     * The closest ancestor of the fragment that hosts an app bar, if any.
     */
    @Nullable
    static AppBarHost find(@NonNull Fragment fragment) {
        Fragment current = fragment.getParentFragment();
        while (current != null) {
            if (current instanceof AppBarHost) {
                return (AppBarHost) current;
            }
            current = current.getParentFragment();
        }
        return null;
    }

    /**
     * Expands the app bar of the closest ancestor of the fragment that hosts one, if any.
     */
    static void expandAppBar(@NonNull Fragment fragment) {
        AppBarHost host = find(fragment);
        if (host != null) {
            host.expandAppBar();
        }
    }
}
