package com.ptoubekis.musicplayer.ui;

import android.app.Activity;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.TooltipCompat;
import androidx.core.widget.TextViewCompat;

import com.ptoubekis.musicplayer.R;

/**
 * Turns the close button of the contextual action bar into a button that selects all the items,
 * or deselects them all when they are all selected. The action mode is then left with back.
 * <p>
 * The button is the {@code action_mode_select_all} layout, an "All" label with the icon above it,
 * which the action mode style sets as the bar's close item layout. Its ripple is limited to a square
 * around the icon, see {@link SelectAllButtonView}.
 * <p>
 * The bar sets the button's click listener when it shows a mode, after
 * {@link android.view.ActionMode.Callback#onCreateActionMode}, so {@link #attach} is to be called
 * once {@link Activity#startActionMode} has returned.
 */
public final class SelectAllButton {

    private final TextView button;
    private boolean allSelected;

    private SelectAllButton(@NonNull TextView button) {
        this.button = button;
    }

    /**
     * @param onToggle called when the button is clicked; to select all the items, or deselect them
     *                 all if {@link #isAllSelected()}
     * @return the button, or null if the bar does not use the select all layout, in which case its
     *         close button keeps closing the mode
     */
    @Nullable
    public static SelectAllButton attach(@NonNull Activity activity, @NonNull Runnable onToggle) {
        View view = activity.getWindow().getDecorView()
                .findViewById(androidx.appcompat.R.id.action_mode_close_button);
        if (!(view instanceof TextView)) {
            return null;
        }
        SelectAllButton selectAllButton = new SelectAllButton((TextView) view);
        view.setOnClickListener(v -> onToggle.run());
        return selectAllButton;
    }

    /**
     * Shows whether none, some or all of the {@code total} items are selected.
     */
    public void setState(int selected, int total) {
        allSelected = total > 0 && selected >= total;
        int iconRes;
        if (allSelected) {
            iconRes = R.drawable.ic_round_check_box_24;
        } else if (selected > 0) {
            iconRes = R.drawable.ic_round_indeterminate_check_box_24;
        } else {
            iconRes = R.drawable.ic_round_check_box_outline_blank_24;
        }
        TextViewCompat.setCompoundDrawablesRelativeWithIntrinsicBounds(button, 0, iconRes, 0, 0);
        CharSequence description = button.getResources().getString(
                allSelected ? R.string.deselect_all : R.string.select_all);
        button.setContentDescription(description);
        TooltipCompat.setTooltipText(button, description);
    }

    /**
     * Whether all the items were selected at the last {@link #setState}.
     */
    public boolean isAllSelected() {
        return allSelected;
    }
}
