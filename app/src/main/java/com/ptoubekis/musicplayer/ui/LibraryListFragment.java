package com.ptoubekis.musicplayer.ui;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.MenuProvider;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.ptoubekis.musicplayer.R;
import com.ptoubekis.musicplayer.viewmodels.LibraryAction;
import com.ptoubekis.musicplayer.viewmodels.LibraryViewModel;

import java.util.List;

/**
 * Shows a vertical list of items derived from the library, or a message when the library cannot
 * be read or has not been loaded yet.
 *
 * @param <T> the type of the list's items
 */
public abstract class LibraryListFragment<T> extends Fragment {

    private LibraryViewModel libraryViewModel;
    private RecyclerView recyclerView;
    private TextView infoText;
    private View permissionButtons;

    /** Creates the adapter that shows the items. */
    @NonNull
    protected abstract RecyclerView.Adapter<?> createAdapter(@NonNull Context context);

    /** Shows the items in the adapter created by {@link #createAdapter}. */
    protected abstract void showItems(@NonNull List<T> items);

    /** Returns the items to show, or a LiveData with a null value while they are not loaded. */
    @NonNull
    protected abstract LiveData<List<T>> getItems(@NonNull LibraryViewModel libraryViewModel);

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_library_list, container, false);
    }

    /**
     * Whether the library's menu (search and refresh) is shown. Only the destinations of the
     * inner navigation graph can show it, as its search action belongs to that graph.
     */
    protected boolean hasLibraryMenu() {
        return true;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // UI components
        recyclerView = view.findViewById(R.id.recycler_view);
        infoText = view.findViewById(R.id.text_info);
        permissionButtons = view.findViewById(R.id.layout_permission_buttons);
        // Menu
        if (hasLibraryMenu()) {
            requireActivity().addMenuProvider(getMenuProvider(), getViewLifecycleOwner(),
                    Lifecycle.State.RESUMED);
        }
        // Recycler View & Adapter
        recyclerView.setHasFixedSize(true);
        recyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        recyclerView.setAdapter(createAdapter(requireContext()));
        // Buttons shown when the permission is not granted
        view.findViewById(R.id.button_open_settings).setOnClickListener(v -> openAppSettings());
        view.findViewById(R.id.button_refresh).setOnClickListener(v -> refresh());
        // Data
        libraryViewModel = new ViewModelProvider(requireActivity(), LibraryViewModel.FACTORY).get(LibraryViewModel.class);
        LifecycleOwner viewLifecycleOwner = getViewLifecycleOwner();
        libraryViewModel.getPermissionGranted().observe(viewLifecycleOwner, granted -> updateUi());
        getItems(libraryViewModel).observe(viewLifecycleOwner, items -> updateUi());
        // Initial state
        updateUi();
    }

    private void updateUi() {
        Boolean hasPermission = libraryViewModel.getPermissionGranted().getValue();
        if (hasPermission != null && hasPermission) {
            List<T> items = getItems(libraryViewModel).getValue();
            if (items == null) {
                infoText.setText(R.string.library_not_loaded);
                infoText.setVisibility(View.VISIBLE);
                permissionButtons.setVisibility(View.GONE);
                recyclerView.setVisibility(View.GONE);
            } else {
                showItems(items);
                infoText.setText(null);
                infoText.setVisibility(View.GONE);
                permissionButtons.setVisibility(View.GONE);
                recyclerView.setVisibility(View.VISIBLE);
            }
        } else {
            infoText.setText(R.string.error_permission_read_albums);
            infoText.setVisibility(View.VISIBLE);
            permissionButtons.setVisibility(View.VISIBLE);
            recyclerView.setVisibility(View.GONE);
        }
    }

    private void refresh() {
        libraryViewModel.performAction(new LibraryAction(LibraryAction.Type.REFRESH_ALBUM_LIST));
    }

    /** Opens the system's settings of the app, where the user can grant the permission. */
    private void openAppSettings() {
        Context context = requireContext();
        Uri uri = Uri.fromParts("package", context.getPackageName(), null);
        try {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, uri));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(context, R.string.error_open_settings, Toast.LENGTH_LONG).show();
        }
    }

    private MenuProvider getMenuProvider() {
        return new MenuProvider() {
            @Override
            public void onCreateMenu(@NonNull Menu menu, @NonNull MenuInflater menuInflater) {
                menu.clear();
                menuInflater.inflate(R.menu.library, menu);
            }

            @Override
            public boolean onMenuItemSelected(@NonNull MenuItem menuItem) {
                int itemId = menuItem.getItemId();
                if (itemId == R.id.action_search) {
                    Navigation.findNavController(recyclerView)
                            .navigate(R.id.action_libraryFragment_to_searchFragment);
                    return true;
                } else if (itemId == R.id.action_refresh) {
                    refresh();
                    return true;
                }
                return false;
            }
        };
    }
}
