package com.ptoubekis.musicplayer.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.TimeInterpolator;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateDecelerateInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.transition.TransitionValues;
import androidx.transition.Visibility;

/**
 * Slides a view in or out through an edge of the scene root. Unlike
 * {@link androidx.transition.Slide}, which moves the view by the size of the scene root, the view
 * is moved only as far as needed to be completely out of the scene root, so that it is visible
 * for the whole animation.
 */
public class SlideOut extends Visibility {

    private static final String PROPNAME_SCREEN_POSITION = "musicplayer:slideOut:screenPosition";

    private static final TimeInterpolator APPEAR_INTERPOLATOR = new AccelerateDecelerateInterpolator();
    private static final TimeInterpolator DISAPPEAR_INTERPOLATOR = new AccelerateDecelerateInterpolator();

    private final int edge;

    /**
     * @param edge The edge of the scene root to slide through: one of {@link Gravity#LEFT},
     *             {@link Gravity#TOP}, {@link Gravity#RIGHT}, {@link Gravity#BOTTOM},
     *             {@link Gravity#START} or {@link Gravity#END}.
     */
    public SlideOut(int edge) {
        if (edge != Gravity.LEFT && edge != Gravity.TOP && edge != Gravity.RIGHT
                && edge != Gravity.BOTTOM && edge != Gravity.START && edge != Gravity.END) {
            throw new IllegalArgumentException("Invalid slide edge: " + edge);
        }
        this.edge = edge;
    }

    @Override
    public void captureStartValues(@NonNull TransitionValues transitionValues) {
        super.captureStartValues(transitionValues);
        captureValues(transitionValues);
    }

    @Override
    public void captureEndValues(@NonNull TransitionValues transitionValues) {
        super.captureEndValues(transitionValues);
        captureValues(transitionValues);
    }

    private void captureValues(TransitionValues transitionValues) {
        int[] location = new int[2];
        transitionValues.view.getLocationOnScreen(location);
        transitionValues.values.put(PROPNAME_SCREEN_POSITION, location);
    }

    @Nullable
    @Override
    public Animator onAppear(@NonNull ViewGroup sceneRoot, @NonNull View view,
                             @Nullable TransitionValues startValues,
                             @Nullable TransitionValues endValues) {
        if (endValues == null) {
            return null;
        }
        float[] offset = getOffsetOutOfRoot(sceneRoot, endValues);
        float terminalX = view.getTranslationX();
        float terminalY = view.getTranslationY();
        return createAnimator(view, terminalX + offset[0], terminalY + offset[1],
                terminalX, terminalY, terminalX, terminalY, APPEAR_INTERPOLATOR);
    }

    @Nullable
    @Override
    public Animator onDisappear(@NonNull ViewGroup sceneRoot, @NonNull View view,
                                @Nullable TransitionValues startValues,
                                @Nullable TransitionValues endValues) {
        if (startValues == null) {
            return null;
        }
        float[] offset = getOffsetOutOfRoot(sceneRoot, startValues);
        float terminalX = view.getTranslationX();
        float terminalY = view.getTranslationY();
        return createAnimator(view, terminalX, terminalY,
                terminalX + offset[0], terminalY + offset[1], terminalX, terminalY,
                DISAPPEAR_INTERPOLATOR);
    }

    /**
     * Returns the translation from the position of the view, when it is in the scene, that
     * places it right outside the edge of the scene root.
     */
    private float[] getOffsetOutOfRoot(ViewGroup sceneRoot, TransitionValues values) {
        int[] rootLocation = new int[2];
        sceneRoot.getLocationOnScreen(rootLocation);
        int[] viewLocation = (int[]) values.values.get(PROPNAME_SCREEN_POSITION);
        View view = values.view;
        boolean isRtl = sceneRoot.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
        int absoluteEdge = edge;
        if (edge == Gravity.START) {
            absoluteEdge = isRtl ? Gravity.RIGHT : Gravity.LEFT;
        } else if (edge == Gravity.END) {
            absoluteEdge = isRtl ? Gravity.LEFT : Gravity.RIGHT;
        }
        switch (absoluteEdge) {
            case Gravity.LEFT:
                return new float[]{
                        Math.min(0, rootLocation[0] - (viewLocation[0] + view.getWidth())), 0};
            case Gravity.RIGHT:
                return new float[]{
                        Math.max(0, rootLocation[0] + sceneRoot.getWidth() - viewLocation[0]), 0};
            case Gravity.TOP:
                return new float[]{
                        0, Math.min(0, rootLocation[1] - (viewLocation[1] + view.getHeight()))};
            default:
                return new float[]{
                        0, Math.max(0, rootLocation[1] + sceneRoot.getHeight() - viewLocation[1])};
        }
    }

    @Nullable
    private static Animator createAnimator(View view, float startX, float startY,
                                           float endX, float endY,
                                           float terminalX, float terminalY,
                                           TimeInterpolator interpolator) {
        if (startX == endX && startY == endY) {
            return null;
        }
        view.setTranslationX(startX);
        view.setTranslationY(startY);
        ObjectAnimator animator = ObjectAnimator.ofPropertyValuesHolder(view,
                PropertyValuesHolder.ofFloat(View.TRANSLATION_X, startX, endX),
                PropertyValuesHolder.ofFloat(View.TRANSLATION_Y, startY, endY));
        // Overridden by the transition's interpolator, if it has one
        animator.setInterpolator(interpolator);
        // Also when canceled, so that a disappeared view does not keep its translation
        animator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                view.setTranslationX(terminalX);
                view.setTranslationY(terminalY);
            }
        });
        return animator;
    }
}
