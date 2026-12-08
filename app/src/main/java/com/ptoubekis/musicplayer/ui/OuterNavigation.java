package com.ptoubekis.musicplayer.ui;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Observer;
import androidx.lifecycle.SavedStateHandle;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;

import com.ptoubekis.musicplayer.R;

/**
 * Helpers for fragments of the inner navigation graph that open destinations of the outer
 * (activity-level) graph.
 */
public final class OuterNavigation {

    private OuterNavigation() {
    }

    @NonNull
    public static NavController getOuterNavController(@NonNull Fragment fragment) {
        NavHostFragment outerHost = (NavHostFragment) fragment.requireActivity()
                .getSupportFragmentManager()
                .findFragmentById(R.id.fragment_container);
        if (outerHost == null) {
            throw new IllegalStateException("Outer host fragment was not found.");
        }
        return outerHost.getNavController();
    }

    /**
     * Observes a result that an outer destination opened from {@link MainFragment} sets on its
     * previous back stack entry, i.e. the main fragment's entry. The observer is bound to the
     * fragment's view lifecycle and each result is delivered once.
     */
    public static <T> void observeResult(@NonNull Fragment fragment, @NonNull String key,
                                         @NonNull Observer<T> observer) {
        SavedStateHandle savedStateHandle = getOuterNavController(fragment)
                .getBackStackEntry(R.id.mainFragment)
                .getSavedStateHandle();
        savedStateHandle.<T>getLiveData(key).observe(fragment.getViewLifecycleOwner(), result -> {
            if (result != null) {
                // Clear the value instead of removing the key, so that the live data stays
                // attached to the handle and receives later results
                savedStateHandle.set(key, null);
                observer.onChanged(result);
            }
        });
    }
}
