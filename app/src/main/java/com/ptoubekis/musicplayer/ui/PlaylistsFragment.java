package com.ptoubekis.musicplayer.ui;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.ActionMode;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.ptoubekis.musicplayer.R;
import com.ptoubekis.musicplayer.UiText;
import com.ptoubekis.musicplayer.data.Event;
import com.ptoubekis.musicplayer.data.SelectionItem;
import com.ptoubekis.musicplayer.data.PlaylistInfo;
import com.ptoubekis.musicplayer.viewmodels.CreatePlaylistEvent;
import com.ptoubekis.musicplayer.viewmodels.CreatePlaylistFormState;
import com.ptoubekis.musicplayer.viewmodels.CreatePlaylistState;
import com.ptoubekis.musicplayer.viewmodels.DeleteEvent;
import com.ptoubekis.musicplayer.viewmodels.DeleteState;
import com.ptoubekis.musicplayer.viewmodels.ExportEvent;
import com.ptoubekis.musicplayer.viewmodels.ExportState;
import com.ptoubekis.musicplayer.viewmodels.ImportEvent;
import com.ptoubekis.musicplayer.viewmodels.ImportState;
import com.ptoubekis.musicplayer.viewmodels.PlaylistsViewModel;
import com.ptoubekis.musicplayer.viewmodels.RenameEvent;
import com.ptoubekis.musicplayer.viewmodels.RenameFormState;
import com.ptoubekis.musicplayer.viewmodels.RenameState;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import androidx.activity.result.ActivityResult;
import androidx.activity.result.ActivityResultCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.MenuProvider;
import androidx.core.view.OneShotPreDrawListener;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.SimpleItemAnimator;

public class PlaylistsFragment extends Fragment {

    private static final int INSETS_TYPES = WindowInsetsCompat.Type.systemBars()
            | WindowInsetsCompat.Type.displayCutout();

    private FragmentActivity activity;
    private View rootView;
    private RecyclerView recyclerView;
    private PlaylistAdapter adapter;
    private TextView emptyTextView;
    // False until the view model delivers the playlists, so that the empty text isn't shown while
    // they are read
    private boolean playlistsLoaded;
    private DockedToolbarController dockedToolbar;
    private View renameButton;
    private View deleteButton;
    private View exportButton;
    private ActionMode actionMode;
    // The close button of the action mode, which selects or deselects all the playlists
    @Nullable
    private SelectAllButton selectAllButton;
    // Playlists
    private List<PlaylistInfo> playlists;
    private Set<Long> selectedIds;
    private boolean selectionMode;
    private PlaylistsViewModel playlistsViewModel;
    private ActivityResultLauncher<Intent> exportPlaylistsLauncher;
    private ActivityResultLauncher<Intent> importPlaylistsLauncher;
    private PlaylistNameDialog activeRenameDialog;
    private PlaylistNameDialog activeCreateDialog;
    private AlertDialog activeImportDialog;
    private AlertDialog activeDeleteDialog;
    private AlertDialog activeDetailsDialog;
    // The state the menus were last updated with; null until the first update
    private Boolean menusHavePendingOperations;
    private Boolean menusHaveEmptyPlaylists;
    // Run once the list submitted to the adapter has been dispatched, see updateAdapter()
    @Nullable
    private Runnable pendingCommitCallback;

    public PlaylistsFragment() {
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Register launchers
        exportPlaylistsLauncher = getExportPlaylistsLauncher();
        importPlaylistsLauncher = getImportPlaylistsLauncher();
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_playlist_list, container, false);
        playlists = new ArrayList<>();
        playlistsLoaded = false;
        selectionMode = false;
        menusHavePendingOperations = null;
        menusHaveEmptyPlaylists = null;
        pendingCommitCallback = null;
        // Get activity
        activity = requireActivity();
        // Menu
        LifecycleOwner viewLifecycleOwner = getViewLifecycleOwner();
        activity.addMenuProvider(getMenuProvider(), viewLifecycleOwner, Lifecycle.State.RESUMED);
        Context context = getContext();
        // Recycler View & Adapter
        rootView = view;
        recyclerView = view.findViewById(R.id.recycler_view);
        recyclerView.setHasFixedSize(true);
        recyclerView.setLayoutManager(new LinearLayoutManager(context));
        // No cross-fade between the old and new views of a changed item, so that an item keeps its
        // view when the selection mode changes, and the view animates its own layout change
        RecyclerView.ItemAnimator itemAnimator = recyclerView.getItemAnimator();
        if (itemAnimator instanceof SimpleItemAnimator) {
            ((SimpleItemAnimator) itemAnimator).setSupportsChangeAnimations(false);
        }
        // Empty text view
        emptyTextView = view.findViewById(R.id.empty_textview);
        // Docked toolbar
        dockedToolbar = new DockedToolbarController(this, view, recyclerView,
                R.menu.playlist_edit, new DockedToolbarController.Callbacks() {
            @Override
            public boolean onActionClicked(int actionId) {
                return onSelectionActionClicked(actionId);
            }

            @Override
            public void onPrepareMoreMenu(@NonNull Menu menu) {
                updateMoreMenuItems(menu);
            }
        });
        renameButton = dockedToolbar.addActionButton(R.id.button_rename, R.id.action_rename);
        deleteButton = dockedToolbar.addActionButton(R.id.button_delete, R.id.action_delete);
        exportButton = dockedToolbar.addActionButton(R.id.button_export, R.id.action_export);
        // Insets. Not consumed, so that the snackbars also keep above the navigation bar.
        ViewCompat.setOnApplyWindowInsetsListener(view, (v, windowInsets) -> {
            dockedToolbar.setBottomInset(windowInsets.getInsets(INSETS_TYPES).bottom);
            return windowInsets;
        });
        // View models
        playlistsViewModel = new ViewModelProvider(this, PlaylistsViewModel.FACTORY)
                .get(PlaylistsViewModel.class);
        // Take the selection now, as the restored action mode is created before the observer
        // delivers it
        Set<Long> currentSelectedIds = playlistsViewModel.getSelectedIds().getValue();
        selectedIds = currentSelectedIds != null ? currentSelectedIds : new HashSet<>();
        playlistsViewModel.getPlaylists().observe(viewLifecycleOwner, this::onPlaylistListChanged);
        playlistsViewModel.getDeleteState().observe(viewLifecycleOwner, this::onDeleteStateChanged);
        playlistsViewModel.getDeleteEvent().observe(viewLifecycleOwner, this::onDeleteEvent);
        playlistsViewModel.getRenameState().observe(viewLifecycleOwner, this::onRenameStateChanged);
        playlistsViewModel.getRenameEvent().observe(viewLifecycleOwner, this::onRenameEvent);
        playlistsViewModel.getExportState().observe(viewLifecycleOwner, this::onExportStateChanged);
        playlistsViewModel.getExportEvent().observe(viewLifecycleOwner, this::onExportEvent);
        playlistsViewModel.getImportState().observe(viewLifecycleOwner, this::handleImportState);
        playlistsViewModel.getImportEvent().observe(viewLifecycleOwner, this::onImportEventChanged);
        playlistsViewModel.getCreatePlaylistState().observe(viewLifecycleOwner, this::handleCreatePlaylistState);
        playlistsViewModel.getCreatePlaylistEvent().observe(viewLifecycleOwner, this::handleCreatePlaylistEvent);
        playlistsViewModel.getSelectedIds().observe(viewLifecycleOwner, ids -> {
            selectedIds = ids;
            updateAdapter();
            updateActionModeItems(actionMode);
        });

        adapter = new PlaylistAdapter(getAdapterCallbacks());
        recyclerView.setAdapter(adapter);
        checkIfEmpty();

        return view;
    }

    private void checkIfEmpty() {
        if (!playlistsLoaded) {
            // Neither the empty text nor the list, until the playlists are read. Not gone, so that
            // it keeps the docked toolbar at the bottom.
            recyclerView.setVisibility(View.INVISIBLE);
            emptyTextView.setVisibility(View.GONE);
        } else if (playlists.isEmpty()) {
            // Not gone, so that it keeps the docked toolbar at the bottom
            recyclerView.setVisibility(View.INVISIBLE);
            emptyTextView.setVisibility(View.VISIBLE);
        } else {
            recyclerView.setVisibility(View.VISIBLE);
            emptyTextView.setVisibility(View.GONE);
        }
    }

    private void goToSelectionMode() {
        ActionMode.Callback callback = new ActionMode.Callback() {
            @Override
            public boolean onCreateActionMode(ActionMode actionMode, Menu menu) {
                // No menu: the actions are in the docked toolbar
                setSelectionMode(true);
                dockedToolbar.onActionModeStarted();
                updateActionModeItems(actionMode);
                return true;
            }

            @Override
            public boolean onPrepareActionMode(ActionMode actionMode, Menu menu) {
                return false;
            }

            @Override
            public boolean onActionItemClicked(ActionMode actionMode, MenuItem menuItem) {
                return false;
            }

            @Override
            public void onDestroyActionMode(ActionMode actionMode) {
                // Keep the selection when the activity is recreated, so the action mode can
                // be restored with it
                if (!activity.isChangingConfigurations()) {
                    playlistsViewModel.clearSelection();
                }
                setSelectionMode(false);
                PlaylistsFragment.this.actionMode = null;
                selectAllButton = null;
                // Last, as the hosts may settle before it returns
                dockedToolbar.onActionModeDestroyed();
            }
        };
        actionMode = activity.startActionMode(callback);
        if (actionMode != null) {
            // Once the mode is shown, as the bar then sets the close button's listener
            selectAllButton = SelectAllButton.attach(activity, this::toggleSelectAll);
            updateActionModeItems(actionMode);
        }
    }

    private void toggleSelectAll() {
        if (actionMode == null || selectAllButton == null) return;
        if (selectAllButton.isAllSelected()) {
            // The selection observer updates the list and the actions
            playlistsViewModel.setSelectedIds(new ArrayList<>());
        } else {
            selectAll();
        }
    }

    private void selectAll() {
        List<Long> ids = new ArrayList<>(playlists.size());
        for (PlaylistInfo playlist : playlists) {
            ids.add(playlist.getId());
        }
        // The selection observer updates the list and the actions
        playlistsViewModel.setSelectedIds(ids);
    }

    /**
     * Handles a click on an action of the selection, from the docked toolbar.
     */
    private boolean onSelectionActionClicked(int menuItemId) {
        // Captured, as the action mode may have finished when the delete dialog is confirmed
        ActionMode actionMode = this.actionMode;
        if (actionMode == null) return false;
        if (menuItemId == R.id.action_delete) {
            int selectedCount = selectedIds.size();
            if (selectedCount == 0) {
                actionMode.finish();
                return true;
            }
            String message;
            if (selectedCount == 1) {
                PlaylistInfo selectedPlaylist = null;
                long firstSelectedId = selectedIds.iterator().next();
                for (PlaylistInfo playlist : playlists) {
                    if (playlist.getId() == firstSelectedId) {
                        selectedPlaylist = playlist;
                        break;
                    }
                }
                message = getString(R.string.delete_one_item_verification,
                        selectedPlaylist != null ? selectedPlaylist.getName() : "");
            } else {
                message = getString(R.string.delete_playlists_verification, selectedCount);
            }
            Context context = requireContext();
            activeDeleteDialog = new MaterialAlertDialogBuilder(context)
                    .setIcon(R.drawable.round_warning_24)
                    .setTitle(R.string.delete)
                    .setMessage(message)
                    .setPositiveButton(R.string.delete, (dialog, which) -> {
                        Set<Long> idsToDelete = new HashSet<>(selectedIds);
                        playlistsViewModel.deletePlaylists(idsToDelete);
                        // Removed right away, rather than when the database emits the new
                        // playlists, which are then the same, or, on an error, restore the
                        // removed playlists. The selection mode ends once the items'
                        // animations are done, so that the icons don't slide out while the
                        // items move.
                        playlists.removeIf(playlist -> idsToDelete.contains(playlist.getId()));
                        // Nothing is selected while the items animate. The selection observer
                        // updates the list and the actions.
                        playlistsViewModel.clearSelection();
                        // Replaces the observer's submission, which is still being diffed, so
                        // that the callback runs once the removal has been dispatched
                        updateAdapter(() -> finishActionModeAfterItemAnimations(actionMode));
                    })
                    .setNegativeButton(R.string.cancel, null)
                    .setOnDismissListener(dialog -> {
                        if (activeDeleteDialog == dialog) {
                            activeDeleteDialog = null;
                        }
                    })
                    .show();
            return true;
        } else if (menuItemId == R.id.action_rename) {
            if (selectedIds.size() == 1) {
                long firstSelectedId = selectedIds.iterator().next();
                for (PlaylistInfo playlist : playlists) {
                    if (playlist.getId() == firstSelectedId) {
                        playlistsViewModel.goToPendingRename(playlist.getId(), playlist.getName());
                        break;
                    }
                }
            }
            return true;
        } else if (menuItemId == R.id.action_playlist_details) {
            if (selectedIds.size() == 1) {
                long firstSelectedId = selectedIds.iterator().next();
                for (PlaylistInfo playlist : playlists) {
                    if (playlist.getId() == firstSelectedId) {
                        activeDetailsDialog = PlaylistDetailsDialog.show(requireContext(), playlist);
                        break;
                    }
                }
            }
            return true;
        } else if (menuItemId == R.id.action_export) {
            // Save selected playlists
            playlistsViewModel.setPlaylistsToExport(selectedIds);
            launchExportIntent();
            actionMode.finish();
            return true;
        }
        return false;
    }

    /**
     * Finishes {@code mode} once the item animations of the dispatched adapter updates are done,
     * unless it has been finished meanwhile.
     */
    private void finishActionModeAfterItemAnimations(ActionMode mode) {
        if (getView() == null || actionMode != mode) {
            return;
        }
        // At the next pre-draw the recycler view has processed the updates, so the item animator
        // has their animations pending
        OneShotPreDrawListener.add(recyclerView, () -> {
            if (getView() == null || actionMode != mode) {
                return;
            }
            if (recyclerView.hasPendingAdapterUpdates()) {
                finishActionModeAfterItemAnimations(mode);
                return;
            }
            Runnable finish = () -> {
                if (getView() == null || actionMode != mode) {
                    return;
                }
                // Not before, so that the last items are seen while they animate
                checkIfEmpty();
                updateMenus();
                mode.finish();
            };
            RecyclerView.ItemAnimator itemAnimator = recyclerView.getItemAnimator();
            if (itemAnimator == null) {
                finish.run();
            } else {
                // Called right away if no animations are pending or running
                itemAnimator.isRunning(finish::run);
            }
        });
    }

    /**
     * Updates the overflow actions, in the docked toolbar's popup.
     */
    private void updateMoreMenuItems(Menu menu) {
        // Read-only, so not affected by the pending operations
        MenuItem detailsItem = menu.findItem(R.id.action_playlist_details);
        if (detailsItem != null) {
            detailsItem.setVisible(selectedIds.size() == 1);
        }
    }

    private void setSelectionMode(boolean selectionMode) {
        this.selectionMode = selectionMode;
        updateAdapter();
    }

    private ActivityResultLauncher<Intent> getExportPlaylistsLauncher() {
        ActivityResultCallback<ActivityResult> activityResultCallback = (ActivityResult result) -> {
            if (result.getResultCode() == Activity.RESULT_OK) {
                Intent intent = result.getData();
                if (intent != null) {
                    Uri uri = intent.getData();
                    if (uri != null) {
                        playlistsViewModel.exportPlaylists(uri);
                        return;
                    }
                }
            }
            playlistsViewModel.cancelExport();
        };
        return registerForActivityResult(new ActivityResultContracts.StartActivityForResult(),
                activityResultCallback);
    }

    private ActivityResultLauncher<Intent> getImportPlaylistsLauncher() {
        ActivityResultCallback<ActivityResult> activityResultCallback = (ActivityResult result) -> {
            if (result.getResultCode() == Activity.RESULT_OK) {
                Intent intent = result.getData();
                if (intent != null) {
                    Uri uri = intent.getData();
                    if (uri != null) {
                        int flags = intent.getFlags() & Intent.FLAG_GRANT_READ_URI_PERMISSION;
                        if (flags != 0) { // can read file
                            playlistsViewModel.importPlaylists(uri);
                        } else {
                            Snackbar.make(rootView,
                                    R.string.error_permission_read_not_granted, Snackbar.LENGTH_LONG).show();
                        }
                    }
                }
            }
        };
        return registerForActivityResult(new ActivityResultContracts.StartActivityForResult(),
                activityResultCallback);
    }

    private void handleImportState(ImportState state) {
        Context context = getContext();
        if (context == null) return;
        if (state instanceof ImportState.Idle) {
            if (activeImportDialog != null) {
                if (activeImportDialog.isShowing()) {
                    activeImportDialog.dismiss();
                }
                activeImportDialog = null;
            }
        } else if (state instanceof ImportState.PendingConfirmation pendingState) {
            if (activeImportDialog == null) {
                int countExisting = pendingState.getExistingPlaylistsCount();
                String message = countExisting == 1 ?
                        getString(
                                R.string.playlist_import_overwrite_one,
                                pendingState.getExistingPlaylists().getPlaylistAt(0).getName()
                        )
                        : getString(R.string.playlist_import_overwrite_multiple);
                activeImportDialog = new MaterialAlertDialogBuilder(context)
                        .setIcon(R.drawable.round_warning_24)
                        .setTitle(R.string.import_playlists)
                        .setMessage(message)
                        .setPositiveButton(R.string._import, (d, w) -> playlistsViewModel.confirmImportPlaylists())
                        .setNegativeButton(R.string.cancel, (d, w) -> playlistsViewModel.cancelImportPlaylists())
                        .setOnCancelListener(d -> playlistsViewModel.cancelImportPlaylists())
                        .show();
            }
        }
        updateMenus();
    }

    private void onImportEventChanged(Event<ImportEvent> eventEvent) {
        ImportEvent event = eventEvent.getContentIfNotHandled();
        if (event == null) return;
        Context context = getContext();
        if (context == null) return;
        if (event instanceof ImportEvent.Error errorEvent) {
            Snackbar.make(rootView, errorEvent.getMessage().asString(context), Snackbar.LENGTH_LONG).show();
        } else if (event instanceof ImportEvent.Success successEvent) {
            int countImported = successEvent.getCount();
            String text = context.getResources().getQuantityString(
                    R.plurals.count_imported_playlists, countImported, countImported);
            Snackbar.make(rootView, text, Snackbar.LENGTH_LONG).show();
        } else if (event instanceof ImportEvent.StoreError storeErrorEvent) {
            int countImported = storeErrorEvent.getImportedCount();
            int countFailed = storeErrorEvent.getFailedCount();
            String failedText = context.getResources().getQuantityString(
                    R.plurals.count_failed_imported_playlists, countFailed, countFailed);
            String text;
            if (countImported > 0) {
                String importedText = context.getResources().getQuantityString(
                        R.plurals.count_imported_playlists, countImported, countImported);
                text = getString(R.string.import_playlists_partial_result, importedText, failedText);
            } else {
                text = failedText;
            }
            Snackbar.make(rootView, text, Snackbar.LENGTH_LONG).show();
        }
    }

    private void onExportStateChanged(ExportState state) {
        updateMenus();
    }

    private void onExportEvent(Event<ExportEvent> exportEvent) {
        ExportEvent event = exportEvent.getContentIfNotHandled();
        if (event == null) return;
        Context context = getContext();
        if (context == null) return;
        if (event instanceof ExportEvent.Success successEvent) {
            int countPlaylists = successEvent.getCount();
            String text = context.getResources().getQuantityString(R.plurals.count_exported_playlists, countPlaylists, countPlaylists);
            Snackbar.make(rootView, text, Snackbar.LENGTH_LONG).show();
        } else if (event instanceof ExportEvent.Error) {
            Snackbar.make(rootView, R.string.error_export_playlists, Snackbar.LENGTH_LONG).show();
        }
    }

    /**
     * Updates the selection's actions and the toolbar menu, if the pending operations or the emptiness of
     * the playlist list have changed since the last update. The selection is handled separately.
     */
    private void updateMenus() {
        boolean hasPendingOperations = playlistsViewModel.hasPendingOperations();
        boolean emptyPlaylists = playlists.isEmpty();
        if (Boolean.valueOf(hasPendingOperations).equals(menusHavePendingOperations)
                && Boolean.valueOf(emptyPlaylists).equals(menusHaveEmptyPlaylists)) {
            return;
        }
        menusHavePendingOperations = hasPendingOperations;
        menusHaveEmptyPlaylists = emptyPlaylists;
        updateActionModeItems(actionMode);
        activity.invalidateMenu();
    }

    private void updateActionModeItems(ActionMode actionMode) {
        if (actionMode == null) return;
        int countSelected = selectedIds.size();
        // Set title
        actionMode.setTitle(getResources().getQuantityString(R.plurals.count_selected_items, countSelected, countSelected));
        // Enable/disable the actions of the docked toolbar. Disabled rather than hidden, so that
        // the buttons keep their positions.
        boolean hasPendingOperations = playlistsViewModel.hasPendingOperations();
        renameButton.setEnabled(countSelected == 1 && !hasPendingOperations);
        deleteButton.setEnabled(countSelected > 0 && !hasPendingOperations);
        exportButton.setEnabled(countSelected > 0 && !hasPendingOperations);
        if (selectAllButton != null) {
            selectAllButton.setState(countSelected, playlists.size());
        }
        dockedToolbar.invalidateMoreMenu();
    }

    private void onPlaylistListChanged(@NonNull List<PlaylistInfo> newList) {
        playlists = new ArrayList<>(newList);
        playlistsLoaded = true;
        playlists.sort((i1, i2) -> i1.getName().compareToIgnoreCase(i2.getName()));

        // From selected ids, keep only those which are present in the new playlist list
        Set<Long> currentSelected = playlistsViewModel.getSelectedIds().getValue();
        if (currentSelected != null && !currentSelected.isEmpty()) {
            List<Long> newSelected = new ArrayList<>();
            boolean changed = false;
            for (Long id : currentSelected) {
                boolean found = false;
                for (PlaylistInfo playlist : playlists) {
                    if (playlist.getId() == id) {
                        found = true;
                        break;
                    }
                }
                if (found) {
                    newSelected.add(id);
                } else {
                    changed = true;
                }
            }
            if (changed) {
                playlistsViewModel.setSelectedIds(newSelected);
            }
        }

        updateAdapter();
        checkIfEmpty();
        updateMenus();
    }

    private void onDeleteStateChanged(DeleteState state) {
        updateMenus();
    }

    private void onDeleteEvent(Event<DeleteEvent> deleteEvent) {
        DeleteEvent event = deleteEvent.getContentIfNotHandled();
        if (event == null) return;
        if (event instanceof DeleteEvent.Success successEvent) {
            String text = getResources().getQuantityString(R.plurals.count_deleted_items,
                    successEvent.getDeletedCount(), successEvent.getDeletedCount());
            Snackbar.make(rootView, text, Snackbar.LENGTH_LONG).show();
        } else if (event instanceof DeleteEvent.Error) {
            Snackbar.make(rootView, R.string.error_deleting_playlists, Snackbar.LENGTH_LONG).show();
            // Restore the playlists that were removed from the list before deleting them
            List<PlaylistInfo> currentPlaylists = playlistsViewModel.getPlaylists().getValue();
            if (currentPlaylists != null) {
                onPlaylistListChanged(currentPlaylists);
            }
        }
    }

    private void onRenameStateChanged(RenameState state) {
        if (state instanceof RenameState.Idle) {
            if (activeRenameDialog != null) {
                PlaylistNameDialog dialog = activeRenameDialog;
                activeRenameDialog = null;
                if (dialog.isShowing()) {
                    dialog.dismiss();
                }
            }
        } else {
            boolean inProgress = state instanceof RenameState.InProgress;
            RenameFormState formState = inProgress
                    ? ((RenameState.InProgress) state).getFormState()
                    : ((RenameState.PendingName) state).getFormState();
            Context context = requireContext();
            if (activeRenameDialog == null) {
                PlaylistNameDialog dialog = new PlaylistNameDialogBuilder(context)
                        .setTitle(R.string.rename_playlist)
                        .setPositiveButtonTextId(R.string.rename)
                        .setMessage(getString(R.string.message_rename_playlist))
                        .setDefaultText(formState.getName())
                        .setCallbacks(getRenameDialogCallbacks())
                        .build();
                dialog.setOnDismissListener(d -> {
                    if (activeRenameDialog == d) {
                        activeRenameDialog = null;
                        playlistsViewModel.cancelRename();
                    }
                });
                dialog.show();
                activeRenameDialog = dialog;
            }
            String name = formState.getName();
            boolean isValid = !name.isBlank() && !name.equals(formState.getOldName());
            activeRenameDialog.setPositiveButtonEnabled(!inProgress && isValid);
            UiText nameError = formState.getNameError();
            activeRenameDialog.setNameError(nameError != null ? nameError.asString(context) : null);
            UiText formError = formState.getFormError();
            activeRenameDialog.setFormError(formError != null ? formError.asString(context) : null);
        }
        updateMenus();
    }

    private PlaylistNameDialog.Callbacks getRenameDialogCallbacks() {
        return new PlaylistNameDialog.Callbacks() {
            @Override
            public void onPositiveButtonClicked(@NonNull PlaylistNameDialog dialog, @NonNull String newName) {
                playlistsViewModel.submitRename();
            }

            @Override
            public void onTextChanged(@NonNull PlaylistNameDialog dialog, @NonNull String name) {
                playlistsViewModel.onRenameFormNameChanged(name);
            }
        };
    }

    private void onRenameEvent(Event<RenameEvent> renameEvent) {
        RenameEvent event = renameEvent.getContentIfNotHandled();
        if (event == null) return;
        if (event instanceof RenameEvent.Success successEvent) {
            // The dialog may have been dismissed while renaming, so only finish the action mode
            // if the user hasn't changed the selection since
            Set<Long> currentSelected = playlistsViewModel.getSelectedIds().getValue();
            if (actionMode != null && currentSelected != null && currentSelected.size() == 1
                    && currentSelected.contains(successEvent.getPlaylistId())) {
                actionMode.finish();
            }
            // Show snackbar
            Snackbar.make(rootView, R.string.playlist_renamed_success, Snackbar.LENGTH_LONG).show();
        } else if (event instanceof RenameEvent.Error errorEvent) {
            Context context = getContext();
            if (context == null) return;
            Snackbar.make(rootView, errorEvent.getMessage().asString(context), Snackbar.LENGTH_LONG).show();
        }
    }

    private void handleCreatePlaylistState(CreatePlaylistState state) {
        if (state instanceof CreatePlaylistState.Idle) {
            if (activeCreateDialog != null) {
                if (activeCreateDialog.isShowing()) {
                    activeCreateDialog.dismiss();
                }
                activeCreateDialog = null;
            }
        } else {
            boolean inProgress = state instanceof CreatePlaylistState.InProgress;
            CreatePlaylistFormState formState = inProgress
                    ? ((CreatePlaylistState.InProgress) state).getFormState()
                    : ((CreatePlaylistState.PendingPlaylistName) state).getFormState();
            Context context = requireContext();
            if (activeCreateDialog == null) {
                PlaylistNameDialog dialog = new PlaylistNameDialogBuilder(context)
                        .setTitle(R.string.create_playlist)
                        .setMessage(getString(R.string.choose_a_name_for_playlist))
                        .setPositiveButtonTextId(R.string.save)
                        .setCallbacks(getCreatePlaylistDialogCallbacks())
                        .setDefaultText(formState.getName())
                        .build();
                dialog.setOnDismissListener(dialog1 -> {
                    if (activeCreateDialog == dialog1) {
                        activeCreateDialog = null;
                        playlistsViewModel.cancelCreatePlaylist();
                    }
                });
                dialog.show();
                activeCreateDialog = dialog;
            }
            activeCreateDialog.setPositiveButtonEnabled(!inProgress);
            UiText nameError = formState.getNameError();
            activeCreateDialog.setNameError(nameError != null ? nameError.asString(context) : null);
            UiText formError = formState.getFormError();
            activeCreateDialog.setFormError(formError != null ? formError.asString(context) : null);
        }
        updateMenus();
    }

    private PlaylistNameDialog.Callbacks getCreatePlaylistDialogCallbacks() {
        return new PlaylistNameDialog.Callbacks() {

            @Override
            public void onPositiveButtonClicked(@NonNull PlaylistNameDialog dialog, @NonNull String name) {
                playlistsViewModel.submitCreatePlaylist();
            }

            @Override
            public void onTextChanged(@NonNull PlaylistNameDialog dialog, @NonNull String name) {
                playlistsViewModel.onCreateFormNameChanged(name);
            }
        };
    }

    private void handleCreatePlaylistEvent(Event<CreatePlaylistEvent> createPlaylistEvent) {
        CreatePlaylistEvent event = createPlaylistEvent.getContentIfNotHandled();
        if (event == null) return;
        Context context = getContext();
        if (context == null) return;
        if (event instanceof CreatePlaylistEvent.Success successEvent) {
            String text = getString(R.string.success_playlist_created, successEvent.getName());
            Snackbar.make(rootView, text, Snackbar.LENGTH_LONG).show();
        } else if (event instanceof CreatePlaylistEvent.Error errorEvent) {
            Snackbar.make(rootView, errorEvent.getMessage().asString(context), Snackbar.LENGTH_LONG).show();
        }
    }

    private void toggleSelection(int index) {
        long id = playlists.get(index).getId();
        playlistsViewModel.toggleSelection(id);
    }

    private void updateAdapter() {
        updateAdapter(null);
    }

    /**
     * @param commitCallback run once the list has been dispatched to the adapter, see
     *                       {@link androidx.recyclerview.widget.ListAdapter#submitList(List, Runnable)}.
     *                       It stays pending if a later list replaces this one before it is
     *                       dispatched, and runs once that list is.
     */
    private void updateAdapter(@Nullable Runnable commitCallback) {
        if (adapter != null) {
            if (commitCallback != null) {
                pendingCommitCallback = commitCallback;
            }
            List<SelectionItem<PlaylistInfo>> selectionItems = new ArrayList<>(playlists.size());
            for (PlaylistInfo playlist : playlists) {
                selectionItems.add(new SelectionItem<>(playlist,
                        selectedIds.contains(playlist.getId()), selectionMode));
            }
            Runnable callback = pendingCommitCallback;
            adapter.submitList(selectionItems, callback == null ? null : () -> {
                if (pendingCommitCallback == callback) {
                    pendingCommitCallback = null;
                    callback.run();
                }
            });
        }
    }

    private PlaylistAdapter.Callbacks getAdapterCallbacks() {
        return new PlaylistAdapter.Callbacks() {
            @Override
            public void onClick(int index) {
                if (selectionMode) {
                    toggleSelection(index);
                } else {
                    PlaylistInfo playlist = playlists.get(index);
                    Bundle args = new Bundle();
                    args.putLong(PlaylistViewerFragment.ARG_PLAYLIST_ID, playlist.getId());
                    Navigation.findNavController(rootView).navigate(
                            R.id.action_libraryFragment_to_playlistViewerFragment, args);
                }
            }

            @Override
            public void onLongClick(int index) {
                if (selectionMode) {
                    toggleSelection(index);
                } else {
                    long id = playlists.get(index).getId();
                    playlistsViewModel.toggleSelection(id);
                    goToSelectionMode();
                }
            }
        };
    }

    private MenuProvider getMenuProvider() {
        return new MenuProvider() {
            @Override
            public void onCreateMenu(@NonNull Menu menu, @NonNull MenuInflater menuInflater) {
                menu.clear();
                menuInflater.inflate(R.menu.playlists, menu);
            }

            @Override
            public void onPrepareMenu(@NonNull Menu menu) {
                boolean hasPendingOperations = playlistsViewModel.hasPendingOperations();
                MenuItem exportItem = menu.findItem(R.id.action_export_playlists);
                if (exportItem != null) {
                    exportItem.setEnabled(!playlists.isEmpty() && !hasPendingOperations);
                }
                MenuItem importItem = menu.findItem(R.id.action_import_playlists);
                if (importItem != null) {
                    importItem.setEnabled(!hasPendingOperations);
                }
            }

            @Override
            public boolean onMenuItemSelected(@org.jspecify.annotations.NonNull MenuItem menuItem) {
                int id = menuItem.getItemId();
                if (id == R.id.action_search) {
                    getInnerNavController().navigate(R.id.action_libraryFragment_to_searchFragment);
                    return true;
                } else if (id == R.id.action_create_playlist) {
                    playlistsViewModel.goToPendingCreatePlaylist();
                    return true;
                } else if (id == R.id.action_export_playlists) {
                    List<Long> ids = new ArrayList<>(playlists.size());
                    for (PlaylistInfo playlist : playlists) {
                        ids.add(playlist.getId());
                    }
                    playlistsViewModel.setPlaylistsToExport(ids);
                    launchExportIntent();
                    return true;
                } else if (id == R.id.action_import_playlists) {
                    Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                    intent.setType("*/*");
                    intent.addCategory(Intent.CATEGORY_OPENABLE);
                    try {
                        importPlaylistsLauncher.launch(intent);
                    } catch (ActivityNotFoundException e) {
                        Snackbar.make(rootView, R.string.no_suitable_file_manager_was_found,
                                Snackbar.LENGTH_LONG).show();
                    }
                    return true;
                }
                return false;
            }
        };
    }

    private void launchExportIntent() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        try {
            exportPlaylistsLauncher.launch(intent);
        } catch (ActivityNotFoundException e) {
            Snackbar.make(rootView, R.string.no_suitable_file_manager_was_found,
                    Snackbar.LENGTH_LONG).show();
            playlistsViewModel.cancelExport();
        }
    }

    private NavController getInnerNavController() {
        return Navigation.findNavController(rootView);
    }

    @Override
    public void onDestroyView() {
        // Close the dialogs without cancelling their flows; the view model state
        // recreates them along with the view.
        if (activeRenameDialog != null) {
            activeRenameDialog.setOnDismissListener(null);
            activeRenameDialog.dismiss();
            activeRenameDialog = null;
        }
        if (activeCreateDialog != null) {
            activeCreateDialog.setOnDismissListener(null);
            activeCreateDialog.dismiss();
            activeCreateDialog = null;
        }
        if (activeImportDialog != null) {
            // dismiss() does not trigger the cancel listener
            activeImportDialog.dismiss();
            activeImportDialog = null;
        }
        if (activeDeleteDialog != null) {
            activeDeleteDialog.dismiss();
            activeDeleteDialog = null;
        }
        if (activeDetailsDialog != null) {
            activeDetailsDialog.dismiss();
            activeDetailsDialog = null;
        }
        dockedToolbar.onDestroyView();
        super.onDestroyView();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean("selection_mode", selectionMode);
    }

    @Override
    public void onViewStateRestored(@Nullable Bundle savedInstanceState) {
        super.onViewStateRestored(savedInstanceState);
        if (savedInstanceState != null) {
            boolean selectionMode = savedInstanceState.getBoolean("selection_mode", false);
            if (selectionMode) {
                goToSelectionMode();
            }
        }
    }

}
