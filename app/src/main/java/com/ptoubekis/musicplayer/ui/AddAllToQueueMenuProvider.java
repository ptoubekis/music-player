package com.ptoubekis.musicplayer.ui;

import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;

import androidx.annotation.NonNull;
import androidx.core.view.MenuProvider;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Lifecycle;

import com.ptoubekis.musicplayer.R;

/**
 * Menu with the action to add all the items of a list to the queue. It adds its item to the menu
 * without clearing it, so it must be added after the fragment's other menu providers, which clear
 * the menu.
 */
public final class AddAllToQueueMenuProvider implements MenuProvider {

    private final Runnable addAllToQueue;

    private AddAllToQueueMenuProvider(@NonNull Runnable addAllToQueue) {
        this.addAllToQueue = addAllToQueue;
    }

    /**
     * Adds the menu to the activity while the fragment's view is resumed.
     *
     * @param addAllToQueue adds all the items of the fragment's list to the queue
     */
    public static void addTo(@NonNull Fragment fragment, @NonNull Runnable addAllToQueue) {
        fragment.requireActivity().addMenuProvider(new AddAllToQueueMenuProvider(addAllToQueue),
                fragment.getViewLifecycleOwner(), Lifecycle.State.RESUMED);
    }

    @Override
    public void onCreateMenu(@NonNull Menu menu, @NonNull MenuInflater menuInflater) {
        menuInflater.inflate(R.menu.add_all_to_queue, menu);
    }

    @Override
    public boolean onMenuItemSelected(@NonNull MenuItem menuItem) {
        if (menuItem.getItemId() == R.id.action_add_all_to_queue) {
            addAllToQueue.run();
            return true;
        }
        return false;
    }
}
