package com.ptoubekis.musicplayer.ui;

import android.content.Context;
import android.content.res.Configuration;
import android.media.AudioManager;
import android.os.Bundle;
import android.view.MenuItem;
import android.view.Window;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.NavDestination;
import androidx.navigation.Navigation;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.ptoubekis.musicplayer.R;
import com.ptoubekis.musicplayer.repositories.MediaStoreRepository;
import com.ptoubekis.musicplayer.viewmodels.LibraryAction;
import com.ptoubekis.musicplayer.viewmodels.LibraryViewModel;

import java.util.Objects;

public class MainActivity extends AppCompatActivity {

    private LibraryViewModel libraryViewModel;
    /** The dialog explaining why the permission is needed, while it is shown. */
    private AlertDialog permissionRationaleDialog;

    // Activity result handlers
    private final ActivityResultLauncher<String> requestPermissionLauncher = getRequestPermissionLauncher();

    /**
     * @noinspection unused
     */
    private static final String TAG = "MainActivity";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        // The destinations set up their own toolbars as the action bar (see Toolbars)
        // Enable edge-to-edge
        Window window = getWindow();
        WindowCompat.enableEdgeToEdge(window);
        // Make system bar icons dark in light mode and light in dark mode. Set in both modes: when
        // the theme is changed in the settings, the activity is recreated and the light appearance
        // of the previous theme must not be kept.
        WindowInsetsControllerCompat insetsController = WindowCompat.getInsetsController(window, window.getDecorView());
        boolean lightBars = !isInDarkMode(this);
        insetsController.setAppearanceLightStatusBars(lightBars);
        insetsController.setAppearanceLightNavigationBars(lightBars);

        libraryViewModel = new ViewModelProvider(this, LibraryViewModel.FACTORY).get(LibraryViewModel.class);
        // Read music from system
        // Only ask for the permission on the first creation, not again on every rotation. The view
        // model keeps the library across rotations, and onResume loads it when the permission is
        // granted in the system's settings.
        if (savedInstanceState == null) {
            getAlbumListFromSystem();
        } else if (libraryViewModel.getPermissionGranted().getValue() == null) {
            // Recreated after the process was killed: the view model is new, so load the library
            // without asking for the permission again
            loadAlbumsIfPermitted();
        }

        libraryViewModel.getLibraryAction().observe(this, event -> {
            LibraryAction action = event.getContentIfNotHandled();
            if (action != null) {
                handleLibraryAction(action);
            }
        });
    }

    /**
     * @noinspection BooleanMethodIsAlwaysInverted
     */
    public static boolean isInDarkMode(Context context) {
        int nightModeFlags =
                context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return nightModeFlags == Configuration.UI_MODE_NIGHT_YES;
        // Configuration.UI_MODE_NIGHT_NO, Configuration.UI_MODE_NIGHT_UNDEFINED
    }

    private void handleLibraryAction(LibraryAction action) {
        if (Objects.requireNonNull(action.getType()) == LibraryAction.Type.REFRESH_ALBUM_LIST) {
            getAlbumListFromSystem();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        loadAlbumsIfPermissionWasGranted();
    }

    /** Loads the albums if the permission was granted outside the app, in the system's settings. */
    private void loadAlbumsIfPermissionWasGranted() {
        if (Boolean.FALSE.equals(libraryViewModel.getPermissionGranted().getValue())
                && MediaStoreRepository.hasPermissionToReadAlbums(this)) {
            getAlbumListFromSystem();
        }
    }

    private void getAlbumListFromSystem() {
        boolean hasPermission = MediaStoreRepository.hasPermissionToReadAlbums(this);
        libraryViewModel.setPermissionGranted(hasPermission);
        if (hasPermission) {
            libraryViewModel.refresh();
        } else {
            requestPermission();
        }
    }

    /** Loads the albums if the permission is granted, without asking for it. */
    private void loadAlbumsIfPermitted() {
        boolean hasPermission = MediaStoreRepository.hasPermissionToReadAlbums(this);
        libraryViewModel.setPermissionGranted(hasPermission);
        if (hasPermission) {
            libraryViewModel.refresh();
        }
    }

    private ActivityResultLauncher<String> getRequestPermissionLauncher() {
        return registerForActivityResult(new ActivityResultContracts.RequestPermission(), (isGranted) -> {
            if (isGranted) {
                getAlbumListFromSystem();
            }
        });
    }

    private void requestPermission() {
        String permission = MediaStoreRepository.getRequiredPermission();
        if (shouldShowRequestPermissionRationale(permission)) {
            if (permissionRationaleDialog != null && permissionRationaleDialog.isShowing()) {
                return;
            }
            // Explain to the user why we need to have the permission
            // Keep the dialog to dismiss it in onDestroy, so that it does not leak its window
            permissionRationaleDialog = new MaterialAlertDialogBuilder(this)
                    .setTitle(R.string.permission_required)
                    .setMessage(R.string.storage_permission_rationale)
                    .setPositiveButton(android.R.string.ok, (dialog, which) ->
                            requestPermissionLauncher.launch(permission)
                    )
                    .setNegativeButton(android.R.string.cancel, null)
                    .show();
        } else {
            requestPermissionLauncher.launch(permission);
        }
    }

    @Override
    protected void onDestroy() {
        if (permissionRationaleDialog != null) {
            permissionRationaleDialog.dismiss();
            permissionRationaleDialog = null;
        }
        super.onDestroy();
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        // Handle action bar item clicks here. The action bar will
        // automatically handle clicks on the Home/Up button, so long
        // as you specify a parent activity in AndroidManifest.xml.
        int id = item.getItemId();
        if (id == R.id.action_settings) {
            openSettings();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void openSettings() {
        NavController navController = Navigation.findNavController(this, R.id.fragment_container);
        // Ignore a repeated click while the settings are opening
        NavDestination destination = navController.getCurrentDestination();
        if (destination != null && destination.getId() == R.id.mainFragment) {
            navController.navigate(R.id.action_mainFragment_to_settingsFragment);
        }
    }

}
