package com.ptoubekis.musicplayer.ui;

import android.content.res.Resources;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateDecelerateInterpolator;

import androidx.annotation.IdRes;
import androidx.annotation.MenuRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.PopupMenu;
import androidx.core.view.ViewCompat;
import androidx.fragment.app.Fragment;

import com.ptoubekis.musicplayer.R;

/**
 * Shows a docked toolbar with the actions of a fragment's action mode, in place of the collapsed
 * playback controls of the host, which hides them during the action mode.
 * <p>
 * The fragment's layout has a {@code docked_toolbar} below the content, holding a
 * {@code docked_toolbar_content} with a button for each action of the menu that has an icon, see
 * {@link #addActionButton}, and, if the menu has actions without an icon, a {@code button_more}
 * that shows them in a popup menu.
 * <p>
 * The toolbar has the height of the collapsed controls, so that the content keeps its size. Only
 * the contents of the toolbar and the controls fade, one after the other, as their backgrounds are
 * the same: the controls fade out before the toolbar's content fades in, and fade in after it has
 * faded out. The host's sheet covers the toolbar while it shows the controls.
 */
public final class DockedToolbarController {

    public interface Callbacks {
        /**
         * Called when an action is clicked, from a button of the toolbar or its overflow menu.
         */
        boolean onActionClicked(@IdRes int actionId);

        /**
         * Called to update the overflow menu, when it is shown and on
         * {@link #invalidateMoreMenu()}.
         */
        default void onPrepareMoreMenu(@NonNull Menu menu) {
        }
    }

    private final Fragment fragment;
    private final View contentView;
    private final View toolbar;
    private final View toolbarContent;
    @Nullable
    private final View moreButton;
    @MenuRes
    private final int menuRes;
    private final Callbacks callbacks;
    private final Resources resources;
    // The bottom inset the fragment's content handles; zero while the host keeps it above the
    // navigation bar
    private int bottomInset;
    // Whether the action mode is active
    private boolean active;
    // Whether the fragment's view has been destroyed
    private boolean released;
    // The overflow menu of the toolbar, while it is shown
    @Nullable
    private PopupMenu activeMorePopup;

    /**
     * To be created with the fragment's view.
     *
     * @param root        the fragment's view, which contains the toolbar
     * @param contentView the view above the toolbar, which takes the bottom inset while the toolbar
     *                    is hidden
     * @param menuRes     the menu of the action mode
     */
    public DockedToolbarController(@NonNull Fragment fragment, @NonNull View root,
                                   @NonNull View contentView, @MenuRes int menuRes,
                                   @NonNull Callbacks callbacks) {
        this.fragment = fragment;
        this.contentView = contentView;
        this.menuRes = menuRes;
        this.callbacks = callbacks;
        resources = root.getResources();
        toolbar = root.findViewById(R.id.docked_toolbar);
        toolbarContent = root.findViewById(R.id.docked_toolbar_content);
        // Replaces the toolbar's own listener, which would reset the padding set for the inset
        ViewCompat.setOnApplyWindowInsetsListener(toolbar, (v, windowInsets) -> windowInsets);
        moreButton = root.findViewById(R.id.button_more);
        if (moreButton != null) {
            moreButton.setOnClickListener(v -> showMorePopup());
        }
    }

    /**
     * Makes the button {@code buttonId} of the toolbar trigger the action {@code actionId}.
     *
     * @return the button
     */
    @NonNull
    public View addActionButton(@IdRes int buttonId, @IdRes int actionId) {
        View button = toolbar.findViewById(buttonId);
        button.setOnClickListener(v -> callbacks.onActionClicked(actionId));
        return button;
    }

    /**
     * Sets the bottom inset that the fragment's content handles, e.g. the navigation bar's.
     */
    public void setBottomInset(int bottomInset) {
        this.bottomInset = bottomInset;
        applyBottomInset();
    }

    /**
     * To be called from {@link android.view.ActionMode.Callback#onCreateActionMode}. Notifies the
     * hosts and shows the toolbar.
     */
    public void onActionModeStarted() {
        active = true;
        ActionModeHosts.notifyStarted(fragment, true);
        show();
    }

    /**
     * To be called last from {@link android.view.ActionMode.Callback#onDestroyActionMode}, as the
     * hosts may settle before this returns. Hides the toolbar and notifies the hosts.
     */
    public void onActionModeDestroyed() {
        active = false;
        dismissMorePopup();
        fadeOutContent();
        // The toolbar is only hidden if the action mode has not been started again
        ActionModeHosts.notifyDestroyed(fragment,
                resources.getInteger(R.integer.action_mode_transition_duration), () -> {
            if (!active && !released) {
                hide();
            }
        });
    }

    /**
     * Updates the overflow menu, if it is shown, see {@link Callbacks#onPrepareMoreMenu}.
     */
    public void invalidateMoreMenu() {
        if (activeMorePopup != null) {
            callbacks.onPrepareMoreMenu(activeMorePopup.getMenu());
        }
    }

    /**
     * To be called from {@link Fragment#onDestroyView()}.
     */
    public void onDestroyView() {
        released = true;
        dismissMorePopup();
        toolbarContent.animate().cancel();
    }

    /**
     * Shows the actions of the action mode without an icon, which are not buttons of the toolbar,
     * in a popup menu.
     */
    private void showMorePopup() {
        dismissMorePopup();
        if (moreButton == null) return;
        PopupMenu popup = new PopupMenu(moreButton.getContext(), moreButton);
        popup.inflate(menuRes);
        Menu menu = popup.getMenu();
        for (int i = 0; i < menu.size(); i++) {
            MenuItem item = menu.getItem(i);
            if (item.getIcon() != null) {
                item.setVisible(false);
            }
        }
        callbacks.onPrepareMoreMenu(menu);
        popup.setOnMenuItemClickListener(item -> callbacks.onActionClicked(item.getItemId()));
        popup.setOnDismissListener(p -> {
            if (activeMorePopup == p) {
                activeMorePopup = null;
            }
        });
        popup.show();
        activeMorePopup = popup;
    }

    private void dismissMorePopup() {
        if (activeMorePopup != null) {
            PopupMenu popup = activeMorePopup;
            activeMorePopup = null;
            popup.dismiss();
        }
    }

    /**
     * Shows the toolbar right away, under the host's sheet, and fades its content in once the
     * controls have faded out.
     */
    private void show() {
        toolbar.setVisibility(View.VISIBLE);
        toolbar.setAlpha(1f);
        applyBottomInset();
        toolbarContent.animate().cancel();
        if (!contentView.isLaidOut()) {
            // Restored along with the view, when the controls are not shown either
            toolbarContent.setAlpha(1f);
            return;
        }
        int duration = resources.getInteger(R.integer.action_mode_transition_duration);
        // Not from the current alpha if the content is still fading out, as the controls fade in
        // and out again before it fades in
        toolbarContent.setAlpha(0f);
        toolbarContent.animate()
                .alpha(1f)
                .setStartDelay(duration)
                .setDuration(duration)
                .setInterpolator(new AccelerateDecelerateInterpolator());
    }

    /**
     * Fades the toolbar's content out before the controls fade in. The toolbar stays until the
     * host's sheet covers it, see {@link #hide()}.
     */
    private void fadeOutContent() {
        toolbarContent.animate()
                .alpha(0f)
                .setStartDelay(0)
                .setDuration(resources.getInteger(R.integer.action_mode_transition_duration))
                .setInterpolator(new AccelerateDecelerateInterpolator());
    }

    /**
     * Removes the toolbar, once the controls have faded in. Called in the same layout pass in
     * which the host takes back their space, so that the content keeps its size.
     */
    private void hide() {
        toolbarContent.animate().cancel();
        toolbarContent.setAlpha(0f);
        toolbar.setVisibility(View.GONE);
        applyBottomInset();
    }

    /**
     * Keeps the content above the navigation bar: a margin below the content view, or, while the
     * toolbar is shown, padding at the bottom of the toolbar, which extends behind the bar.
     */
    private void applyBottomInset() {
        boolean toolbarShown = toolbar.getVisibility() == View.VISIBLE;
        ViewGroup.LayoutParams toolbarParams = toolbar.getLayoutParams();
        int toolbarHeight = resources.getDimensionPixelSize(R.dimen.bottomBarHeight)
                + bottomInset;
        if (toolbarParams.height != toolbarHeight) {
            toolbarParams.height = toolbarHeight;
            toolbar.setLayoutParams(toolbarParams);
        }
        toolbar.setPadding(toolbar.getPaddingLeft(), toolbar.getPaddingTop(),
                toolbar.getPaddingRight(), bottomInset);
        ViewGroup.MarginLayoutParams contentParams =
                (ViewGroup.MarginLayoutParams) contentView.getLayoutParams();
        int contentMargin = toolbarShown ? 0 : bottomInset;
        if (contentParams.bottomMargin != contentMargin) {
            contentParams.bottomMargin = contentMargin;
            contentView.setLayoutParams(contentParams);
        }
    }
}
