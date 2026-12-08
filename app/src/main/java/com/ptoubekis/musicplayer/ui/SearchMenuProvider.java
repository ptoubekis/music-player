package com.ptoubekis.musicplayer.ui;

import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;

import androidx.annotation.IdRes;
import androidx.annotation.NonNull;
import androidx.core.view.MenuProvider;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Lifecycle;
import androidx.navigation.fragment.NavHostFragment;

import com.ptoubekis.musicplayer.R;

/**
 * Menu with a search action that navigates to the search fragment, for the library's detail
 * destinations of the inner navigation graph.
 */
public final class SearchMenuProvider implements MenuProvider {

    private final Fragment fragment;
    @IdRes
    private final int searchActionId;

    private SearchMenuProvider(@NonNull Fragment fragment, @IdRes int searchActionId) {
        this.fragment = fragment;
        this.searchActionId = searchActionId;
    }

    /**
     * Adds the menu to the activity while the fragment's view is resumed.
     *
     * @param searchActionId the navigation action from the fragment's destination to the search
     *                       fragment
     */
    public static void addTo(@NonNull Fragment fragment, @IdRes int searchActionId) {
        fragment.requireActivity().addMenuProvider(
                new SearchMenuProvider(fragment, searchActionId),
                fragment.getViewLifecycleOwner(), Lifecycle.State.RESUMED);
    }

    @Override
    public void onCreateMenu(@NonNull Menu menu, @NonNull MenuInflater menuInflater) {
        menu.clear();
        menuInflater.inflate(R.menu.library_details, menu);
    }

    @Override
    public boolean onMenuItemSelected(@NonNull MenuItem menuItem) {
        if (menuItem.getItemId() == R.id.action_search) {
            NavHostFragment.findNavController(fragment).navigate(searchActionId);
            return true;
        }
        return false;
    }
}
