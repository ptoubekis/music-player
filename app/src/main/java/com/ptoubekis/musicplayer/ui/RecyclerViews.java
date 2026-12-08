package com.ptoubekis.musicplayer.ui;

import android.view.View;

import androidx.annotation.NonNull;
import androidx.core.view.OneShotPreDrawListener;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

/**
 * Utility methods for recycler views whose items are reordered or deleted in a selection mode.
 */
public final class RecyclerViews {

    private RecyclerViews() {
    }

    /**
     * Runs {@code action} once the item animations of the notified adapter updates are done. It is
     * not run if the recycler view is detached before it has processed the updates.
     */
    public static void runAfterItemAnimations(@NonNull RecyclerView recyclerView,
                                              @NonNull Runnable action) {
        // At the next pre-draw the recycler view has processed the updates, so the item animator
        // has their animations pending
        OneShotPreDrawListener.add(recyclerView, () -> {
            if (recyclerView.getVisibility() == View.GONE) {
                // Not laid out, so it does not process the updates and nothing animates
                action.run();
                return;
            }
            if (recyclerView.hasPendingAdapterUpdates()) {
                runAfterItemAnimations(recyclerView, action);
                return;
            }
            RecyclerView.ItemAnimator itemAnimator = recyclerView.getItemAnimator();
            if (itemAnimator == null) {
                action.run();
            } else {
                // Called right away if no animations are pending or running
                itemAnimator.isRunning(action::run);
            }
        });
    }

    /**
     * Dispatches the updates of a reordering to the recycler view's adapter, without scrolling.
     * Otherwise, the list would scroll along with its first visible item, if that is moved.
     */
    public static void dispatchReordering(@NonNull RecyclerView recyclerView,
                                          @NonNull DiffUtil.DiffResult diffResult) {
        RecyclerView.Adapter<?> adapter = recyclerView.getAdapter();
        LinearLayoutManager layoutManager = (LinearLayoutManager) recyclerView.getLayoutManager();
        if (adapter == null || layoutManager == null) {
            return;
        }
        int position = layoutManager.findFirstVisibleItemPosition();
        View firstView = position == RecyclerView.NO_POSITION
                ? null : layoutManager.findViewByPosition(position);
        diffResult.dispatchUpdatesTo(adapter);
        if (firstView != null) {
            int offset = layoutManager.getDecoratedTop(firstView) - recyclerView.getPaddingTop();
            layoutManager.scrollToPositionWithOffset(position, offset);
        }
    }
}
