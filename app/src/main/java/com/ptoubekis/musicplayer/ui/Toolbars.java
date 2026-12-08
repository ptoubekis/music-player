package com.ptoubekis.musicplayer.ui;

import android.view.ViewGroup;

import androidx.annotation.IdRes;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.navigation.NavController;
import androidx.navigation.ui.AppBarConfiguration;
import androidx.navigation.ui.NavigationUI;

/**
 * Sets up the toolbars that destinations provide in their own layouts.
 */
public final class Toolbars {

    private Toolbars() {
    }

    /**
     * Makes the toolbar the activity's action bar, so that menu providers added to the activity
     * populate it, and lets the navigation controller update its title and up button. The up
     * button performs a back navigation.
     *
     * @param topLevelDestinationIds the destinations that do not display an up button
     */
    public static void setUp(@NonNull Fragment fragment, @NonNull Toolbar toolbar,
                             @NonNull NavController navController,
                             @NonNull @IdRes int... topLevelDestinationIds) {
        FragmentActivity activity = fragment.requireActivity();
        // The views of the destinations are recreated when navigating back to them, so the
        // last created toolbar is the one that is visible
        ((AppCompatActivity) activity).setSupportActionBar(toolbar);
        AppBarConfiguration appBarConfiguration =
                new AppBarConfiguration.Builder(topLevelDestinationIds).build();
        NavigationUI.setupWithNavController(toolbar, navController, appBarConfiguration);
        // Replaces the listener set by the navigation UI, so that the up button goes through
        // the back press callbacks
        toolbar.setNavigationOnClickListener(v ->
                activity.getOnBackPressedDispatcher().onBackPressed());

        final int insetsMask = WindowInsetsCompat.Type.systemBars()
                | WindowInsetsCompat.Type.displayCutout();
        ViewCompat.setOnApplyWindowInsetsListener(toolbar, (v, windowInsets) -> {
            Insets insets = windowInsets.getInsets(insetsMask);
            ViewGroup.MarginLayoutParams mlp = (ViewGroup.MarginLayoutParams) v.getLayoutParams();
            mlp.topMargin = insets.top;
            mlp.leftMargin = insets.left;
            mlp.rightMargin = insets.right;
            v.setLayoutParams(mlp);
            return windowInsets.inset(insets.left, insets.top, insets.right, 0);
        });
    }
}
