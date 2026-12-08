package com.ptoubekis.musicplayer.ui;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;

import androidx.annotation.NonNull;
import androidx.transition.ChangeBounds;
import androidx.transition.TransitionManager;
import androidx.transition.TransitionSet;

import com.ptoubekis.musicplayer.R;

/**
 * The transition of a list item when the selection mode starts or finishes, i.e. when views at
 * the edges of the item, like a selection or a drag icon, are shown or hidden.
 */
public final class ItemSelectionTransition {

    private ItemSelectionTransition() {
    }

    /**
     * Begins a transition for showing or hiding views at the edges of a list item. The start
     * views slide in/out through the start edge and the end views through the end edge, while
     * the row's other children slide sideways to make space for them or to take their space. To
     * be called right before the views' visibility is changed.
     *
     * @param itemView The view holder's item view.
     * @param row      The view group that contains the views, which can be the item view.
     */
    public static void begin(@NonNull View itemView, @NonNull ViewGroup row,
                             @NonNull View[] startViews, @NonNull View[] endViews) {
        // The set is targeted too, so that it captures only the row's descendants. Its targets
        // are added before its transitions, as they are passed on to the transitions already in
        // the set. Nested views are targeted too, as a view group's children are laid out in
        // their final bounds right away, so a nested view that moves inside its parent, e.g. one
        // aligned to the end of a group that is resized, would jump instead of animating. As
        // all the bounds animations share the same duration and interpolator, nested views move
        // smoothly along with their parents, and they are not clipped by a parent that already
        // has its final size.
        TransitionSet transition = new TransitionSet();
        addTargets(transition, row);
        ChangeBounds changeBounds = new ChangeBounds();
        if (startViews.length > 0) {
            SlideOut slideStart = new SlideOut(Gravity.START);
            for (View view : startViews) {
                slideStart.addTarget(view);
                changeBounds.excludeTarget(view, true);
            }
            transition.addTransition(slideStart);
        }
        if (endViews.length > 0) {
            SlideOut slideEnd = new SlideOut(Gravity.END);
            for (View view : endViews) {
                slideEnd.addTarget(view);
                changeBounds.excludeTarget(view, true);
            }
            transition.addTransition(slideEnd);
        }
        transition.addTransition(changeBounds)
                .setDuration(row.getResources()
                        .getInteger(R.integer.action_mode_transition_duration))
                .setInterpolator(new DecelerateInterpolator());
        // The item view is the scene root, as the transition is skipped if the scene root is not
        // laid out since it was attached to the window. The recycler view lays out the item view
        // directly, so it is laid out whenever it is attached and shown, while a descendant that
        // didn't change may not be laid out again after the item is reattached.
        TransitionManager.beginDelayedTransition((ViewGroup) itemView, transition);
    }

    /**
     * Adds all the descendants of a view group, but not the group itself, as targets.
     */
    private static void addTargets(@NonNull TransitionSet transition, @NonNull ViewGroup group) {
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            transition.addTarget(child);
            if (child instanceof ViewGroup) {
                addTargets(transition, (ViewGroup) child);
            }
        }
    }
}
