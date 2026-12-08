package com.ptoubekis.musicplayer.ui;

import android.annotation.SuppressLint;
import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.content.res.Configuration;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewPropertyAnimator;
import android.view.animation.AccelerateDecelerateInterpolator;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.Toolbar;
import androidx.coordinatorlayout.widget.CoordinatorLayout;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.fragment.app.FragmentContainerView;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import androidx.transition.Fade;
import androidx.transition.Transition;
import androidx.transition.TransitionListenerAdapter;
import androidx.transition.TransitionManager;

import com.google.android.material.appbar.AppBarLayout;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.ptoubekis.musicplayer.R;
import com.ptoubekis.musicplayer.viewmodels.MusicViewModel;

public class MainFragment extends Fragment implements ActionModeHost, AppBarHost {

    private ViewGroup rootView;
    private FragmentContainerView fragmentContainer;
    private AppBarLayout appBarLayout;
    private View statusBarScrim;
    // Whether the app bar is kept from scrolling away, during an action mode
    private boolean appBarLocked;
    private View bottomSheetLayout;
    private View queueContainer;
    private BottomSheetBehavior<View> bottomSheetBehavior;
    private PlaybackControls playbackControls;
    private OnBackPressedCallback onBackPressedCallback;
    // Whether the inner container leaves space at the bottom for the collapsed sheet
    private boolean reserveSheetSpace = true;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_main, container, false);
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // UI Components
        rootView = view.findViewById(R.id.layout_fragment_root);
        fragmentContainer = view.findViewById(R.id.fragment_container_inner);
        bottomSheetLayout = view.findViewById(R.id.layout_bottom_sheet);
        playbackControls = view.findViewById(R.id.playback_controls);
        queueContainer = view.findViewById(R.id.fragment_container_playing_queue);
        appBarLayout = view.findViewById(R.id.layout_appbar);
        statusBarScrim = view.findViewById(R.id.status_bar_scrim);
        if (isAppBarHidingEnabled()) {
            setUpAppBarHiding();
        }

        // Set initial (null) state for playback controls
        playbackControls.setMediaMetadata(null);
        playbackControls.setPlaybackState(null);

        // Touches on areas of the sheet's content that don't handle them are consumed, so that they
        // are not passed to the views below it. Not made clickable instead, as a clickable view
        // passes its pressed state to its children that are not clickable, like the seek bar.
        // Dragging is not affected, as the behavior intercepts the touches before the sheet.
        bottomSheetLayout.setOnTouchListener((v, event) -> true);
        bottomSheetBehavior = BottomSheetBehavior.from(bottomSheetLayout);
        bottomSheetBehavior.setFitToContents(true);
        bottomSheetBehavior.setState(BottomSheetBehavior.STATE_COLLAPSED);

        // Initial alpha and visibility
        playbackControls.setVisibility(View.VISIBLE);
        playbackControls.setAlpha(1.0f);
        queueContainer.setVisibility(View.INVISIBLE);
        queueContainer.setAlpha(0.0f);

        bottomSheetBehavior.addBottomSheetCallback(new BottomSheetBehavior.BottomSheetCallback() {
            @Override
            public void onStateChanged(@NonNull View bottomSheet, int newState) {
                updateSheetContent(newState);
            }

            @Override
            public void onSlide(@NonNull View bottomSheet, float slideOffset) {
                if (playbackControls.getVisibility() != View.VISIBLE) {
                    playbackControls.setVisibility(View.VISIBLE);
                }
                if (queueContainer.getVisibility() != View.VISIBLE) {
                    queueContainer.setVisibility(View.VISIBLE);
                }
                playbackControls.setAlpha(Math.max(1.0f - slideOffset * 2, 0f));
                queueContainer.setAlpha(Math.max(slideOffset * 2 - 1f, 0f));
                // Keep the controls at their collapsed position on screen while the sheet moves up
                int parentHeight = ((View) bottomSheet.getParent()).getHeight();
                int collapsedTop = parentHeight - bottomSheetBehavior.getPeekHeight();
                playbackControls.setTranslationY(Math.max(0, collapsedTop - bottomSheet.getTop()));
            }
        });

        // Added to the dispatcher in onResume()
        onBackPressedCallback = new OnBackPressedCallback(false) {
            @Override
            public void handleOnBackPressed() {
                if (bottomSheetBehavior.getState() != BottomSheetBehavior.STATE_EXPANDED) return;
                // From the queue page go back to the playing page. Only from the playing page
                // collapse the sheet.
                Fragment playingQueue = getChildFragmentManager()
                        .findFragmentById(R.id.fragment_container_playing_queue);
                if (playingQueue instanceof PlayingQueueFragment
                        && ((PlayingQueueFragment) playingQueue).handleBackPressed()) {
                    return;
                }
                bottomSheetBehavior.setState(BottomSheetBehavior.STATE_COLLAPSED);
            }
        };
        FragmentActivity activity = requireActivity();

        // Insets
        final int insetsMask = WindowInsetsCompat.Type.systemBars()
                | WindowInsetsCompat.Type.displayCutout();
        ViewCompat.setOnApplyWindowInsetsListener(view, (v, windowInsets) -> {
            Insets insets = windowInsets.getInsets(insetsMask);
            // The sheet spans the area behind the navigation bar. The peek height includes the
            // inset so that the collapsed controls sit right above the bar. The bottom inset is
            // left to the sheet's content, so that the expanded queue draws its own background
            // behind the bar and pads its content above it.
            int controlsHeight = playbackControls.getLayoutParams().height;
            int peekHeight = controlsHeight + insets.bottom;
            playbackControls.setPadding(insets.left, 0, insets.right, 0);
            ViewGroup.LayoutParams scrimParams = statusBarScrim.getLayoutParams();
            scrimParams.height = insets.top;
            statusBarScrim.setLayoutParams(scrimParams);
            bottomSheetBehavior.setPeekHeight(peekHeight);

            ViewGroup.MarginLayoutParams mlp = (ViewGroup.MarginLayoutParams) fragmentContainer.getLayoutParams();
            mlp.leftMargin = insets.left;
            mlp.rightMargin = insets.right;
            fragmentContainer.setLayoutParams(mlp);
            // Padding rather than margin, as the app bar scrolls away only if the content's height,
            // which includes its padding but not its margins, is close to the parent's
            fragmentContainer.setPadding(0, 0, 0, reserveSheetSpace ? peekHeight : 0);
            return windowInsets;
        });
        // The inner container is laid out below the app bar, and horizontal margin is added to
        // handle the side insets. While the sheet's space is reserved, its bottom padding keeps its
        // content above the navigation bar. Otherwise it extends behind the bar, and the bottom
        // inset is left to its content.
        ViewCompat.setOnApplyWindowInsetsListener(fragmentContainer, (v, windowInsets) -> {
            Insets insets = windowInsets.getInsets(insetsMask);
            int bottom = reserveSheetSpace ? insets.bottom : 0;
            return windowInsets.inset(insets.left, insets.top, insets.right, bottom);
        });

        // View models
        MusicViewModel musicViewModel = new ViewModelProvider(activity, MusicViewModel.FACTORY).get(MusicViewModel.class);
        // Nav controller
        NavHostFragment navHostFragment = (NavHostFragment) getChildFragmentManager()
                .findFragmentById(R.id.fragment_container_inner);
        if (navHostFragment == null) {
            throw new IllegalStateException("NavHostFragment not found");
        }
        NavController innerNavController = navHostFragment.getNavController();
        Toolbar toolbar = view.findViewById(R.id.toolbar);
        Toolbars.setUp(this, toolbar, innerNavController, R.id.libraryFragment);
        // A destination's content may not be scrollable, so the app bar is shown again for it
        innerNavController.addOnDestinationChangedListener((controller, destination, arguments) ->
                expandAppBar());

        // Playback controls
        playbackControls.setOnClickListener(e -> {
            if (bottomSheetBehavior.getState() == BottomSheetBehavior.STATE_COLLAPSED) {
                bottomSheetBehavior.setState(BottomSheetBehavior.STATE_EXPANDED);
            }
        });
        playbackControls.setOnPreviousClickListener(e -> musicViewModel.skipToPrevious());
        playbackControls.setOnPlayPauseClickListener(e -> musicViewModel.playPause());
        playbackControls.setOnNextClickListener(e -> musicViewModel.skipToNext());
        LifecycleOwner viewLifecycleOwner = getViewLifecycleOwner();
        musicViewModel.getMediaMetadata().observe(viewLifecycleOwner, metadata ->
                playbackControls.setMediaMetadata(metadata));
        musicViewModel.getPlaybackState().observe(viewLifecycleOwner, state ->
                playbackControls.setPlaybackState(state));
    }

    @Override
    public void onViewStateRestored(@Nullable Bundle savedInstanceState) {
        super.onViewStateRestored(savedInstanceState);
        // The sheet's behavior restores its state along with the view hierarchy, without
        // notifying its callbacks
        updateSheetContent(bottomSheetBehavior.getState());
    }

    /**
     * Updates the sheet's content and the back press handling for a new state of the sheet.
     * During dragging and settling the content is updated as the sheet slides.
     */
    private void updateSheetContent(int state) {
        boolean isExpanded = state == BottomSheetBehavior.STATE_EXPANDED;
        onBackPressedCallback.setEnabled(isExpanded);
        if (isExpanded) {
            playbackControls.setVisibility(View.GONE);
            playbackControls.setAlpha(0.0f);
            queueContainer.setVisibility(View.VISIBLE);
            queueContainer.setAlpha(1.0f);
        } else if (state == BottomSheetBehavior.STATE_COLLAPSED) {
            playbackControls.setVisibility(View.VISIBLE);
            playbackControls.setAlpha(1.0f);
            playbackControls.setTranslationY(0.0f);
            queueContainer.setVisibility(View.INVISIBLE);
            queueContainer.setAlpha(0.0f);
        }
    }

    /**
     * @param exitDelay when showing the sheet, the time in ms to wait for the fragment's own
     *                  bottom bar to leave
     * @param onSettled when showing the sheet, run once the sheet has been shown, right before
     *                  its space is reserved again
     */
    private void setEnabledNavigationView(boolean enabled, boolean hasBottomBar, long exitDelay,
                                          @Nullable Runnable onSettled) {
        // The transition is skipped if the root has not been laid out yet
        boolean animate = rootView.isLaidOut();
        // Stops a fade of the sheet's content, see fadeSheetContent()
        playbackControls.animate().cancel();
        if (hasBottomBar && animate) {
            fadeSheetContent(enabled, exitDelay, onSettled);
            return;
        }
        playbackControls.setAlpha(1f);

        // The sheet fades out/in. The inner container is not animated, as its content is laid
        // out at the final size. Instead, its space for the sheet is removed right away when the
        // sheet hides, and added back after the sheet has faded in, when the opaque sheet hides
        // the bottom of the content. Only the sheet is targeted, so that the transitions of nested
        // fragments are not affected. A fragment's docked toolbar, which takes the place of the
        // collapsed sheet, fades in after the sheet has faded out, and the sheet fades in after it
        // has faded out.
        Transition transition = new Fade(enabled ? Fade.IN : Fade.OUT)
                .addTarget(bottomSheetLayout)
                .setDuration(getResources().getInteger(R.integer.action_mode_transition_duration))
                .setInterpolator(new AccelerateDecelerateInterpolator());
        if (enabled) {
            // The sheet is made transparent when the animator is created, so it stays hidden
            // during the delay
            transition.setStartDelay(exitDelay);
            transition.addListener(new TransitionListenerAdapter() {
                @Override
                public void onTransitionEnd(@NonNull Transition transition) {
                    if (onSettled != null) {
                        onSettled.run();
                    }
                    // Not if the sheet was hidden again during the transition
                    if (bottomSheetLayout.getVisibility() == View.VISIBLE) {
                        setReserveSheetSpace(true);
                    }
                }
            });
        }

        TransitionManager.beginDelayedTransition(rootView, transition);
        bottomSheetLayout.setVisibility(enabled ? View.VISIBLE : View.GONE);
        if (!enabled || !animate) {
            if (enabled && onSettled != null) {
                onSettled.run();
            }
            setReserveSheetSpace(enabled);
        }
    }

    /**
     * Fades only the sheet's content, the playback controls, when the fragment shows its own
     * bottom bar in place of the collapsed sheet, with the same background: the background stays
     * fixed, as the sheet is hidden once its content has faded out, uncovering the fragment's bar,
     * and shown again over the bar once the bar's content has faded out. When the sheet is hidden,
     * the controls are left opaque, as the sheet's callbacks expect them for the collapsed state.
     */
    private void fadeSheetContent(boolean enabled, long exitDelay, @Nullable Runnable onSettled) {
        int duration = getResources().getInteger(R.integer.action_mode_transition_duration);
        ViewPropertyAnimator animator = playbackControls.animate()
                .setDuration(duration)
                .setInterpolator(new AccelerateDecelerateInterpolator());
        if (enabled) {
            // Not from the current alpha if the sheet is hidden, as the controls are then opaque
            if (bottomSheetLayout.getVisibility() != View.VISIBLE) {
                playbackControls.setAlpha(0f);
            }
            animator.alpha(1f)
                    .setStartDelay(exitDelay)
                    .withStartAction(() -> bottomSheetLayout.setVisibility(View.VISIBLE))
                    .setListener(new AnimatorListenerAdapter() {
                        // Also when canceled, as the fragment waits for it to settle
                        @Override
                        public void onAnimationEnd(Animator animation) {
                            animator.setListener(null);
                            if (onSettled != null) {
                                onSettled.run();
                            }
                            // Not if the sheet was hidden again during the delay
                            if (bottomSheetLayout.getVisibility() == View.VISIBLE) {
                                setReserveSheetSpace(true);
                            }
                        }
                    });
        } else {
            // The opaque sheet covers the content while it loses its space
            setReserveSheetSpace(false);
            animator.alpha(0f)
                    .setStartDelay(0)
                    .setListener(new AnimatorListenerAdapter() {
                        private boolean canceled;

                        @Override
                        public void onAnimationCancel(Animator animation) {
                            canceled = true;
                        }

                        @Override
                        public void onAnimationEnd(Animator animation) {
                            animator.setListener(null);
                            if (!canceled) {
                                bottomSheetLayout.setVisibility(View.GONE);
                                playbackControls.setAlpha(1f);
                            }
                        }
                    });
        }
    }

    private boolean isAppBarHidingEnabled() {
        return getResources().getBoolean(R.bool.hideAppBarOnScroll)
                && getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;
    }

    /**
     * Makes the toolbar scroll away when the content scrolls down and come back when it scrolls
     * up. The app bar stops below the status bar, so that the content is never behind it.
     */
    private void setUpAppBarHiding() {
        Toolbar toolbar = appBarLayout.findViewById(R.id.toolbar);
        // The app bar pads itself for the status bar, in place of the toolbar's top margin (see
        // Toolbars.setUp()), as its scroll range covers the toolbar along with its margins but not
        // its own padding. When the toolbar has scrolled away, the bottom of the app bar is then
        // right below the status bar, and so is the content. The toolbar's part that is still in
        // view behind the status bar is covered by the scrim.
        final int insetsMask = WindowInsetsCompat.Type.systemBars()
                | WindowInsetsCompat.Type.displayCutout();
        ViewCompat.setOnApplyWindowInsetsListener(appBarLayout, (v, windowInsets) -> {
            int top = windowInsets.getInsets(insetsMask).top;
            v.setPadding(v.getPaddingLeft(), top, v.getPaddingRight(), v.getPaddingBottom());
            return windowInsets.inset(0, top, 0, 0);
        });
        AppBarLayout.LayoutParams toolbarParams =
                (AppBarLayout.LayoutParams) toolbar.getLayoutParams();
        toolbarParams.setScrollFlags(AppBarLayout.LayoutParams.SCROLL_FLAG_SCROLL
                | AppBarLayout.LayoutParams.SCROLL_FLAG_ENTER_ALWAYS
                | AppBarLayout.LayoutParams.SCROLL_FLAG_SNAP);
        toolbar.setLayoutParams(toolbarParams);
        // Only the scrolling of the content moves the app bar, not the one of the sheet's queue,
        // and not during an action mode, whose bar takes the place of the toolbar
        ((CoordinatorLayout.LayoutParams) appBarLayout.getLayoutParams()).setBehavior(
                new AppBarLayout.Behavior() {
                    @Override
                    public boolean onStartNestedScroll(@NonNull CoordinatorLayout parent,
                                                       @NonNull AppBarLayout child,
                                                       @NonNull View directTargetChild,
                                                       View target, int nestedScrollAxes,
                                                       int type) {
                        return !appBarLocked && directTargetChild == fragmentContainer
                                && super.onStartNestedScroll(parent, child, directTargetChild,
                                target, nestedScrollAxes, type);
                    }
                });
        appBarLayout.addOnOffsetChangedListener((appBar, verticalOffset) ->
                statusBarScrim.setVisibility(verticalOffset < 0 ? View.VISIBLE : View.GONE));
    }

    @Override
    public void expandAppBar() {
        appBarLayout.setExpanded(true);
    }

    @NonNull
    @Override
    public AppBarLayout getAppBarLayout() {
        return appBarLayout;
    }

    private void setReserveSheetSpace(boolean reserve) {
        reserveSheetSpace = reserve;
        ViewCompat.requestApplyInsets(rootView);
    }

    @Override
    public void onActionModeStarted(boolean hasBottomBar) {
        // The action mode's bar takes the place of the toolbar, so that the content stays below it
        appBarLocked = true;
        expandAppBar();
        setEnabledNavigationView(false, hasBottomBar, 0, null);
    }

    @Override
    public void onActionModeDestroyed(long bottomBarExitDuration, @NonNull Runnable onSettled) {
        appBarLocked = false;
        setEnabledNavigationView(true, bottomBarExitDuration > 0, bottomBarExitDuration,
                onSettled);
    }

    @Override
    public void onResume() {
        super.onResume();
        // The dispatcher gives priority to the most recently added callbacks. The children, like
        // the inner navigation host, add their callbacks when they start, which happens before
        // this fragment resumes, so the sheet's callback takes priority over theirs.
        requireActivity().getOnBackPressedDispatcher().addCallback(onBackPressedCallback);
    }

    @Override
    public void onPause() {
        super.onPause();
        onBackPressedCallback.remove();
    }

}
