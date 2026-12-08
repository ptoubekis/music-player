package com.ptoubekis.musicplayer.ui;

import android.content.Context;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.ActionMode;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.view.MenuProvider;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.SimpleItemAnimator;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.ptoubekis.musicplayer.R;
import com.ptoubekis.musicplayer.Utils;
import com.ptoubekis.musicplayer.data.RadioStation;
import com.ptoubekis.musicplayer.data.Song;
import com.ptoubekis.musicplayer.viewmodels.MusicViewModel;
import com.ptoubekis.musicplayer.viewmodels.RadioRequest;
import com.ptoubekis.musicplayer.viewmodels.RadioError;
import com.ptoubekis.musicplayer.viewmodels.RadioResult;
import com.ptoubekis.musicplayer.viewmodels.RadioViewModel;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A simple {@link Fragment} subclass.
 * Use the {@link RadioListFragment#newInstance} factory method to create an instance of this
 * fragment.
 */
public class RadioListFragment extends Fragment {

    // The stations as arranged by the user, and as they are saved
    private List<RadioStation> radioEntries;
    private List<RadioStation> savedEntries;
    private MusicViewModel musicViewModel;
    // Reads and saves the stations off the main thread
    private RadioViewModel radioViewModel;
    /**
     * Whether the stations have been read and shown in the current view.
     */
    private boolean stationsLoaded = false;
    /**
     * The saved stations of the view model that {@link #savedEntries} was last synced with.
     */
    @Nullable
    private List<RadioStation> syncedStations;
    /**
     * The stations replaced by an edit that has not been synced yet, mapped to their replacements,
     * so that the list shows the edit as a change of the item rather than a removal and insertion.
     * The stations are compared by identity.
     */
    private final Map<RadioStation, RadioStation> pendingReplacements = new HashMap<>();
    private HashSet<Integer> selectedPositions = new HashSet<>();
    private boolean selectionMode = false;

    private RecyclerView recyclerView;
    private RadioAdapter radioAdapter;
    private ItemTouchHelper touchHelper;
    /**
     * Indicates whether the user has changed the order of the stations in the selection mode and
     * has not saved it.
     */
    private boolean radioListChanged = false;
    /**
     * The unsaved order of a restored selection mode, see {@link #getUnsavedOrder()}, until it is
     * applied to the stations, or null if none.
     */
    @Nullable
    private int[] restoredOrder;
    /**
     * Whether the stations animate to their saved order after the action mode, in which case they
     * are still shown in selection mode.
     */
    private boolean discardingOrder = false;
    private ActivityResultLauncher<String[]> importLauncher;
    private ActivityResultLauncher<String> exportLauncher;
    private TextView emptyText;
    private ActionMode actionMode;
    private AlertDialog radioStationDialog;
    private AlertDialog deleteDialog;
    // The close button of the action mode, which selects or deselects all the stations
    @Nullable
    private SelectAllButton selectAllButton;
    // The action of the action mode that saves the order of the stations
    @Nullable
    private MenuItem saveMenuItem;
    // Offers to undo the discarding of the order of the stations
    @Nullable
    private Snackbar undoSnackbar;
    private View listContainer;
    private DockedToolbarController dockedToolbar;
    private View editButton;
    private View deleteButton;

    private static final String STATE_SELECTED_POSITIONS = "selected_positions";
    private static final String STATE_SELECTION_MODE = "selection_mode";
    private static final String STATE_UNSAVED_ORDER = "unsaved_order";

    public RadioListFragment() {
    }

    /**
     * Use this factory method to create a new instance of this fragment.
     *
     * @return A new instance of fragment RadioListFragment.
     */
    public static RadioListFragment newInstance() {
        return new RadioListFragment();
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        radioViewModel = new ViewModelProvider(this, RadioViewModel.FACTORY).get(RadioViewModel.class);
        musicViewModel = new ViewModelProvider(requireActivity(), MusicViewModel.FACTORY).get(MusicViewModel.class);
        ActivityResultContracts.OpenDocument importContract = new ActivityResultContracts.OpenDocument();
        importLauncher = registerForActivityResult(importContract, getImportResultCallback());
        ActivityResultContracts.CreateDocument exportContract = new ActivityResultContracts.CreateDocument("application/json");
        exportLauncher = registerForActivityResult(exportContract, getExportResultCallback());

        if (savedInstanceState != null) {
            selectionMode = savedInstanceState.getBoolean(STATE_SELECTION_MODE, false);
            restoredOrder = savedInstanceState.getIntArray(STATE_UNSAVED_ORDER);
            List<Integer> selectedList = savedInstanceState.getIntegerArrayList(STATE_SELECTED_POSITIONS);
            if (selectedList != null) {
                selectedPositions = new HashSet<>(selectedList);
            } else {
                selectedPositions = new HashSet<>();
            }
        }
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        // Inflate the layout for this fragment
        View view = inflater.inflate(R.layout.fragment_radio_list, container, false);
        // Provide a menu for this fragment
        FragmentActivity activity = requireActivity();
        activity.addMenuProvider(getMenuProvider(), getViewLifecycleOwner(), Lifecycle.State.RESUMED);

        // Initialize UI components
        recyclerView = view.findViewById(R.id.recycler_view);
        recyclerView.setHasFixedSize(true);
        Context context = getContext();
        recyclerView.setLayoutManager(new LinearLayoutManager(context));
        // No cross-fade between the old and new views of a changed item, so that an item keeps its
        // view when the selection mode changes, and the view animates its own layout change
        RecyclerView.ItemAnimator itemAnimator = recyclerView.getItemAnimator();
        if (itemAnimator instanceof SimpleItemAnimator) {
            ((SimpleItemAnimator) itemAnimator).setSupportsChangeAnimations(false);
        }
        emptyText = view.findViewById(R.id.text_empty);
        // Docked toolbar
        listContainer = view.findViewById(R.id.list_container);
        dockedToolbar = new DockedToolbarController(this, view, listContainer,
                R.menu.radio_contextual, this::onSelectionActionClicked);
        editButton = dockedToolbar.addActionButton(R.id.button_edit, R.id.action_edit);
        deleteButton = dockedToolbar.addActionButton(R.id.button_delete, R.id.action_delete);
        // The bottom inset is only passed on while the host lets the content extend behind the
        // navigation bar, i.e. during the action mode. The docked toolbar, while it is shown, or
        // else a margin below the list keeps the content above the bar.
        ViewCompat.setOnApplyWindowInsetsListener(view, (v, windowInsets) -> {
            dockedToolbar.setBottomInset(windowInsets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout()).bottom);
            return windowInsets;
        });

        RadioAdapter.Callbacks callbacks = getRadioAdapterCallbacks();
        // Empty until the view model has read the stations, see onStationsLoaded
        radioEntries = new ArrayList<>();
        savedEntries = new ArrayList<>();
        stationsLoaded = false;
        syncedStations = null;
        pendingReplacements.clear();
        radioListChanged = false;
        discardingOrder = false;
        radioAdapter = new RadioAdapter(callbacks);
        recyclerView.setAdapter(radioAdapter);

        ItemTouchHelper.Callback callback = new SimpleItemTouchHelperCallback(radioAdapter);
        touchHelper = new ItemTouchHelper(callback);

        List<RadioStation> stations = radioViewModel.getStations().getValue();
        if (stations != null) {
            // Already read, e.g. after a rotation: shown at once, so that the list keeps its
            // scroll position
            onStationsLoaded(stations);
        } else {
            updateUi();
        }
        radioViewModel.getStations().observe(getViewLifecycleOwner(), this::onStationsChanged);
        // After the stations, so that a result is handled once its stations are shown
        radioViewModel.getResultsAvailable().observe(getViewLifecycleOwner(), unused -> {
            for (RadioResult result : radioViewModel.takeResults()) {
                onResult(result);
            }
        });

        return view;
    }

    /**
     * Shows the stations once they have been read, and restores the selection state of the view.
     */
    private void onStationsLoaded(@NonNull List<RadioStation> stations) {
        stationsLoaded = true;
        syncedStations = stations;
        radioEntries = new ArrayList<>(stations);
        savedEntries = new ArrayList<>(stations);
        radioListChanged = false;
        if (selectionMode) {
            restoreUnsavedOrder();
        }
        restoredOrder = null;
        // The adapter was empty until now
        radioAdapter.notifyItemRangeInserted(0, radioEntries.size());

        updateUi();

        // Restore selection state, once the views it uses are set up
        if (selectionMode) {
            startActionMode();
            if (actionMode == null) {
                selectionMode = false;
                selectedPositions.clear();
                radioEntries = new ArrayList<>(savedEntries);
                radioListChanged = false;
                // Back to the saved order
                radioAdapter.notifyItemRangeChanged(0, radioEntries.size());
            }
        }

        // Applied after the entries are loaded, as the result is delivered once the view starts
        OuterNavigation.observeResult(this, EditRadioStationFragment.RESULT_KEY, this::onRadioStationSaved);
    }

    private void onStationsChanged(@Nullable List<RadioStation> stations) {
        if (stations == null || stations == syncedStations) {
            return;
        }
        if (!stationsLoaded) {
            onStationsLoaded(stations);
        } else {
            syncWithSaved(stations);
        }
    }

    /**
     * Shows the stations that the view model has saved. An unsaved order of the selection mode is
     * kept, with the new stations at its end.
     */
    private void syncWithSaved(@NonNull List<RadioStation> stations) {
        syncedStations = stations;
        savedEntries = new ArrayList<>(stations);
        List<RadioStation> newEntries = radioListChanged
                ? RadioViewModel.withOrder(stations, radioEntries)
                : new ArrayList<>(stations);
        List<RadioStation> oldEntries = radioEntries;
        radioEntries = newEntries;
        // Not RecyclerViews.dispatchReordering, as the first visible item may be removed
        diffEntries(oldEntries, newEntries).dispatchUpdatesTo(radioAdapter);
        pendingReplacements.clear();
        radioListChanged = !radioEntries.equals(savedEntries);
        updateSaveMenuItem();
        if (actionMode == null) {
            // Otherwise when the action mode ends, so that the last deleted stations are seen
            // while they animate
            updateUi();
        }
    }

    /**
     * Returns the updates from {@code oldEntries} to {@code newEntries}, comparing the stations
     * by identity, except that an edited station is the same item as its replacement.
     */
    @NonNull
    private DiffUtil.DiffResult diffEntries(@NonNull List<RadioStation> oldEntries,
                                            @NonNull List<RadioStation> newEntries) {
        return DiffUtil.calculateDiff(new DiffUtil.Callback() {
            @Override
            public int getOldListSize() {
                return oldEntries.size();
            }

            @Override
            public int getNewListSize() {
                return newEntries.size();
            }

            @Override
            public boolean areItemsTheSame(int oldItemPosition, int newItemPosition) {
                RadioStation oldStation = oldEntries.get(oldItemPosition);
                RadioStation newStation = newEntries.get(newItemPosition);
                return oldStation == newStation || pendingReplacements.get(oldStation) == newStation;
            }

            @Override
            public boolean areContentsTheSame(int oldItemPosition, int newItemPosition) {
                return oldEntries.get(oldItemPosition) == newEntries.get(newItemPosition);
            }
        });
    }

    /**
     * Handles the result of a request of this fragment, possibly from an earlier view, e.g. before
     * a rotation: shows its message and runs its follow-up action. The stations are already
     * synced, see {@link #syncWithSaved}.
     */
    private void onResult(@NonNull RadioResult result) {
        showResultMessage(result);
        RadioRequest request = result.getRequest();
        ActionMode mode = actionMode;
        if (request instanceof RadioRequest.SaveOrder) {
            if (result.getSuccess() && mode != null) {
                mode.finish();
            }
        } else if (request instanceof RadioRequest.SaveOrderAndEdit) {
            if (result.getSuccess() && mode != null) {
                openEditorAndFinish(((RadioRequest.SaveOrderAndEdit) request).getStation(), mode);
            }
        } else if (request instanceof RadioRequest.DeleteSelected) {
            if (mode == null) {
                return;
            }
            if (result.getSuccess()) {
                // Nothing is selected while the items animate. The selection mode ends once the
                // items' animations are done, so that the icons don't slide out while the items
                // move.
                selectedPositions.clear();
                updateActionModeTitle(mode);
                onSelectedItemsChanged(mode);
                finishActionModeAfterItemAnimations(mode);
            } else {
                mode.finish();
            }
        } else if (request instanceof RadioRequest.UndoDiscardedOrder) {
            if (!result.getSuccess() && !selectionMode) {
                // Back to the saved order
                radioListChanged = false;
                setReorderedEntries(new ArrayList<>(savedEntries));
            }
        } else if (request instanceof RadioRequest.SaveEditedStation) {
            if (!result.getSuccess()) {
                pendingReplacements.remove(((RadioRequest.SaveEditedStation) request).getOriginal());
            }
        }
    }

    /**
     * Shows the message for the result of a request, if it has one.
     */
    private void showResultMessage(@NonNull RadioResult result) {
        RadioRequest request = result.getRequest();
        boolean success = result.getSuccess();
        String message = null;
        if (request instanceof RadioRequest.Read) {
            if (!success) {
                message = getString(R.string.error_import_radio_failed);
            }
        } else if (request instanceof RadioRequest.Import) {
            if (success) {
                int count = result.getImportedCount();
                message = getResources().getQuantityString(R.plurals.radio_stations_imported, count, count);
            } else if (result.getError() == RadioError.INVALID_FORMAT) {
                message = getString(R.string.error_invalid_json);
            } else {
                message = getString(R.string.error_import_radio_failed);
            }
        } else if (request instanceof RadioRequest.Export) {
            message = getString(success
                    ? R.string.radio_stations_exported
                    : R.string.error_export_radio_failed);
        } else if (request instanceof RadioRequest.DeleteSelected) {
            if (success) {
                int count = ((RadioRequest.DeleteSelected) request).getCount();
                message = getResources().getQuantityString(R.plurals.count_deleted_items, count, count);
            } else {
                message = getString(R.string.error_delete_radio_failed);
            }
        } else if (!success) {
            // The order or an edited station
            message = getString(R.string.error_save_radio_failed);
        }
        if (message != null) {
            Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();
        }
    }

    /**
     * Opens the editor for {@code station} at its position in the saved order, and finishes
     * {@code mode}.
     */
    private void openEditorAndFinish(@NonNull RadioStation station, @NonNull ActionMode mode) {
        int position = savedEntries.indexOf(station);
        if (position != -1) {
            Bundle args = new Bundle();
            args.putParcelable(EditRadioStationFragment.RADIO_STATION_KEY, station);
            args.putInt(EditRadioStationFragment.POSITION_KEY, position);
            openRadioStationEditor(args);
        }
        mode.finish();
    }

    private void updateUi() {
        if (!stationsLoaded) {
            // Neither the empty text nor the list, until the stations are read
            emptyText.setVisibility(View.GONE);
            recyclerView.setVisibility(View.GONE);
            return;
        }
        boolean empty = radioEntries.isEmpty();
        boolean emptyChanged = empty != (emptyText.getVisibility() == View.VISIBLE);
        if (empty) {
            emptyText.setVisibility(View.VISIBLE);
            recyclerView.setVisibility(View.GONE);
        } else {
            emptyText.setVisibility(View.GONE);
            recyclerView.setVisibility(View.VISIBLE);
        }
        FragmentActivity activity = getActivity();
        if (emptyChanged && activity != null) {
            // The export action depends on whether there are stations
            activity.invalidateMenu();
        }
    }

    @NonNull
    private ActivityResultCallback<Uri> getImportResultCallback() {
        return uri -> {
            if (uri != null) {
                dismissUndoSnackbar();
                // The list shows the imported stations once they are saved, see syncWithSaved,
                // and the message once the result is handled, see onResult
                radioViewModel.importStations(uri);
            }
        };
    }

    private void onRadioStationSaved(@NonNull Bundle result) {
        RadioStation station;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            station = result.getParcelable(EditRadioStationFragment.RADIO_STATION_KEY, RadioStation.class);
        } else {
            //noinspection deprecation
            station = result.getParcelable(EditRadioStationFragment.RADIO_STATION_KEY);
        }
        int position = result.getInt(EditRadioStationFragment.POSITION_KEY, -1);
        if (station != null) {
            dismissUndoSnackbar();
            // The edited station, found by identity when the save runs, as the saved stations
            // may have changed meanwhile
            RadioStation original;
            if (position == -1) {
                original = null;
            } else if (position >= 0 && position < savedEntries.size()) {
                original = savedEntries.get(position);
                pendingReplacements.put(original, station);
            } else {
                return;
            }
            // The lambda only holds the stations, as the view model holds it until the save runs
            radioViewModel.update(current -> {
                List<RadioStation> newEntries = new ArrayList<>(current);
                int index = original == null ? -1 : newEntries.indexOf(original);
                if (index != -1) {
                    newEntries.set(index, station);
                } else {
                    newEntries.add(station);
                }
                return newEntries;
            }, new RadioRequest.SaveEditedStation(original));
        }
    }

    private void openRadioStationEditor(@NonNull Bundle args) {
        OuterNavigation.getOuterNavController(this)
                .navigate(R.id.action_mainFragment_to_editRadioStationFragment, args);
    }

    private ActivityResultCallback<Uri> getExportResultCallback() {
        return uri -> {
            if (uri != null) {
                radioViewModel.exportStations(uri, radioEntries);
            }
        };
    }

    private RadioAdapter.Callbacks getRadioAdapterCallbacks() {
        return new RadioAdapter.Callbacks() {
            @Override
            public int getItemsCount() {
                return radioEntries.size();
            }

            @Override
            public RadioStation getItemAt(int i) {
                return radioEntries.get(i);
            }

            @Override
            public void onItemClick(int position) {
                if (discardingOrder) {
                    return;
                }
                if (selectionMode) {
                    toggleSelection(position);
                } else {
                    showStationDialog(radioEntries.get(position));
                }
            }

            @Override
            public void onItemLongClick(int position) {
                // in selection mode long click is used for reordering
                if (!selectionMode && !discardingOrder) {
                    selectionMode = true;
                    selectedPositions.add(position);
                    startActionMode();
                }
            }

            @Override
            public boolean isSelected(int position) {
                return selectedPositions.contains(position);
            }

            @Override
            public boolean isSelectionMode() {
                return selectionMode || discardingOrder;
            }

            @Override
            public void startDrag(RecyclerView.ViewHolder viewHolder) {
                // The drag icons are still shown while the stations of a discarded order animate
                if (selectionMode) {
                    touchHelper.startDrag(viewHolder);
                }
            }

            @Override
            public void onItemMove(int fromPosition, int toPosition) {
                Utils.moveItem(radioEntries, fromPosition, toPosition);
                HashSet<Integer> newSelectedPositions = new HashSet<>();
                for (Integer position : selectedPositions) {
                    if (position == fromPosition) {
                        newSelectedPositions.add(toPosition);
                    } else if (fromPosition < toPosition && fromPosition < position && position <= toPosition) {
                        newSelectedPositions.add(position - 1);
                    } else if (toPosition < fromPosition && toPosition <= position && position < fromPosition) {
                        newSelectedPositions.add(position + 1);
                    } else {
                        newSelectedPositions.add(position);
                    }
                }
                selectedPositions = newSelectedPositions;
                // The stations are compared by identity
                radioListChanged = !radioEntries.equals(savedEntries);
                updateSaveMenuItem();
            }
        };
    }

    private void toggleSelection(int position) {
        if (selectedPositions.contains(position)) {
            selectedPositions.remove(position);
        } else {
            selectedPositions.add(position);
        }
        radioAdapter.notifyItemChanged(position);
        updateActionModeTitle(actionMode);
        onSelectedItemsChanged(actionMode);
    }

    private void updateActionModeTitle(ActionMode mode) {
        if (mode != null) {
            int count = selectedPositions.size();
            if (count > 0) {
                mode.setTitle(getResources().getQuantityString(R.plurals.count_selected_items, count, count));
            } else {
                mode.setTitle(R.string.items_selection);
            }
        }
    }

    private void onSelectedItemsChanged(ActionMode mode) {
        if (mode == null) return;
        int count = selectedPositions.size();
        boolean hasSelected = (count > 0);
        boolean editEnabled = (count == 1);
        // Disabled rather than hidden, so that the buttons keep their positions
        deleteButton.setEnabled(hasSelected);
        editButton.setEnabled(editEnabled);
        if (selectAllButton != null) {
            selectAllButton.setState(count, radioEntries.size());
        }
    }

    private void startActionMode() {
        actionMode = requireActivity().startActionMode(actionModeCallback);
        if (actionMode != null) {
            // Once the mode is shown, as the bar then sets the close button's listener
            selectAllButton = SelectAllButton.attach(requireActivity(), this::toggleSelectAll);
            onSelectedItemsChanged(actionMode);
        }
    }

    private void toggleSelectAll() {
        ActionMode mode = actionMode;
        if (mode == null || selectAllButton == null) return;
        if (selectAllButton.isAllSelected()) {
            deselectAll(mode);
        } else {
            selectAll(mode);
        }
    }

    private final ActionMode.Callback actionModeCallback = new ActionMode.Callback() {
        @Override
        public boolean onCreateActionMode(ActionMode mode, Menu menu) {
            // Only saves the order: the actions of the selection are in the docked toolbar
            mode.getMenuInflater().inflate(R.menu.selection_save, menu);
            saveMenuItem = menu.findItem(R.id.action_save);
            updateSaveMenuItem();
            dismissUndoSnackbar();
            selectionMode = true;
            dockedToolbar.onActionModeStarted();
            updateActionModeTitle(mode);
            if (radioAdapter != null) {
                radioAdapter.notifyItemRangeChanged(0, radioAdapter.getItemCount());
            }
            touchHelper.attachToRecyclerView(recyclerView);
            onSelectedItemsChanged(mode);
            return true;
        }

        @Override
        public boolean onPrepareActionMode(ActionMode mode, Menu menu) {
            return false;
        }

        @Override
        public boolean onActionItemClicked(ActionMode mode, MenuItem item) {
            if (item.getItemId() == R.id.action_save) {
                // Finished once the order is saved, see onResult
                if (!saveOrder(RadioRequest.SaveOrder.INSTANCE)) {
                    mode.finish();
                }
                return true;
            }
            return false;
        }

        @Override
        public void onDestroyActionMode(ActionMode mode) {
            // First, as it ends a drag
            touchHelper.attachToRecyclerView(null);
            selectionMode = false;
            selectedPositions.clear();
            restoredOrder = null;
            actionMode = null;
            selectAllButton = null;
            saveMenuItem = null;
            if (radioListChanged && getView() != null) {
                discardOrder();
            } else {
                radioAdapter.notifyItemRangeChanged(0, radioAdapter.getItemCount());
            }
            // Also when finished during the animations of deleted stations, before the empty
            // text was updated
            updateUi();
            // Last, as the hosts may settle before it returns
            dockedToolbar.onActionModeDestroyed();
        }
    };

    /**
     * Handles a click on an action of the selection, from the docked toolbar.
     */
    private boolean onSelectionActionClicked(int itemId) {
        ActionMode mode = actionMode;
        if (mode == null) {
            return false;
        }
        if (itemId == R.id.action_edit) {
            if (selectedPositions.size() != 1) {
                return true;
            }
            // The editor saves the station at its position, so the order is saved first
            RadioStation station = radioEntries.get(selectedPositions.iterator().next());
            // Opened once the order is saved, see onResult
            if (!saveOrder(new RadioRequest.SaveOrderAndEdit(station))) {
                openEditorAndFinish(station, mode);
            }
            return true;
        } else if (itemId == R.id.action_delete) {
            askForDelete(mode);
            return true;
        }
        return false;
    }

    private void selectAll(ActionMode mode) {
        for (int position = 0; position < radioEntries.size(); position++) {
            selectedPositions.add(position);
        }
        radioAdapter.notifyItemRangeChanged(0, radioAdapter.getItemCount());
        updateActionModeTitle(mode);
        onSelectedItemsChanged(mode);
    }

    private void deselectAll(ActionMode mode) {
        selectedPositions.clear();
        radioAdapter.notifyItemRangeChanged(0, radioAdapter.getItemCount());
        updateActionModeTitle(mode);
        onSelectedItemsChanged(mode);
    }

    private void askForDelete(ActionMode mode) {
        int count = selectedPositions.size();
        if (count == 0) {
            mode.finish();
            return;
        }
        String message;
        if (count == 1) {
            int position = selectedPositions.iterator().next();
            String name = radioEntries.get(position).getName();
            message = getString(R.string.delete_one_item_verification, name == null ? "" : name);
        } else {
            message = getString(R.string.delete_radio_verification, count);
        }

        deleteDialog = new MaterialAlertDialogBuilder(requireContext())
                .setIcon(R.drawable.round_warning_24)
                .setTitle(R.string.delete)
                .setMessage(message)
                // The selection mode ends once the stations are deleted, see onResult
                .setPositiveButton(R.string.delete, (dialog, which) -> performDeleteSelected())
                .setNegativeButton(R.string.cancel, null)
                .setOnDismissListener(dialog -> {
                    if (deleteDialog == dialog) {
                        deleteDialog = null;
                    }
                })
                .show();
    }

    /**
     * Finishes {@code mode} once the item animations of the notified adapter updates are done,
     * unless it has been finished meanwhile.
     */
    private void finishActionModeAfterItemAnimations(ActionMode mode) {
        RecyclerViews.runAfterItemAnimations(recyclerView, () -> {
            if (getView() == null || actionMode != mode) {
                return;
            }
            // Not before, so that the last items are seen while they animate
            updateUi();
            mode.finish();
        });
    }

    /**
     * Saves the order of the stations, if it has been changed. The list is updated once the order
     * is saved, see {@link #syncWithSaved}, and the result of {@code request} is handled by
     * {@link #onResult}.
     *
     * @return whether the order is being saved, false if it has not been changed
     */
    private boolean saveOrder(@NonNull RadioRequest request) {
        if (!radioListChanged) {
            return false;
        }
        List<RadioStation> order = new ArrayList<>(radioEntries);
        radioViewModel.update(current -> RadioViewModel.withOrder(current, order), request);
        return true;
    }

    /**
     * Resets the stations to their saved order, at the end of the action mode, and offers to undo
     * it.
     */
    private void discardOrder() {
        List<RadioStation> discardedEntries = radioEntries;
        radioListChanged = false;
        setReorderedEntries(new ArrayList<>(savedEntries));
        // The selection mode of the items ends once their animations are done, so that the icons
        // don't slide out while the items move
        discardingOrder = true;
        RecyclerViews.runAfterItemAnimations(recyclerView, () -> {
            discardingOrder = false;
            radioAdapter.notifyItemRangeChanged(0, radioAdapter.getItemCount());
        });
        undoSnackbar = Snackbar.make(listContainer, R.string.changes_discarded, Snackbar.LENGTH_LONG)
                .setAction(R.string.undo, v -> {
                    if (getView() == null || selectionMode) {
                        return;
                    }
                    setReorderedEntries(new ArrayList<>(discardedEntries));
                    radioListChanged = true;
                    // Shown in the restored order while it is saved, and back in the saved order if
                    // the save fails, see onResult
                    saveOrder(RadioRequest.UndoDiscardedOrder.INSTANCE);
                });
        // Replaces the snackbar's own listener, which would add the bottom inset of the action
        // mode to its margin, while the list is already above the navigation bar
        ViewCompat.setOnApplyWindowInsetsListener(undoSnackbar.getView(),
                (v, windowInsets) -> windowInsets);
        undoSnackbar.show();
    }

    private void dismissUndoSnackbar() {
        if (undoSnackbar != null) {
            undoSnackbar.dismiss();
            undoSnackbar = null;
        }
    }

    /**
     * Sets the stations to the same ones in a different order.
     */
    private void setReorderedEntries(List<RadioStation> newEntries) {
        List<RadioStation> oldEntries = radioEntries;
        radioEntries = newEntries;
        DiffUtil.DiffResult diffResult = DiffUtil.calculateDiff(new DiffUtil.Callback() {
            @Override
            public int getOldListSize() {
                return oldEntries.size();
            }

            @Override
            public int getNewListSize() {
                return newEntries.size();
            }

            @Override
            public boolean areItemsTheSame(int oldItemPosition, int newItemPosition) {
                return oldEntries.get(oldItemPosition) == newEntries.get(newItemPosition);
            }

            @Override
            public boolean areContentsTheSame(int oldItemPosition, int newItemPosition) {
                return true;
            }
        });
        RecyclerViews.dispatchReordering(recyclerView, diffResult);
    }

    /**
     * Returns the positions of the stations in the saved order, in the order that has not been
     * saved, or null if there are no changes to the order.
     */
    @Nullable
    private int[] getUnsavedOrder() {
        if (!radioListChanged) {
            return restoredOrder;
        }
        int[] order = new int[radioEntries.size()];
        for (int i = 0; i < order.length; i++) {
            order[i] = savedEntries.indexOf(radioEntries.get(i));
        }
        return order;
    }

    private void restoreUnsavedOrder() {
        if (restoredOrder == null || restoredOrder.length != savedEntries.size()) {
            return;
        }
        for (int i = 0; i < restoredOrder.length; i++) {
            radioEntries.set(i, savedEntries.get(restoredOrder[i]));
        }
        radioListChanged = !radioEntries.equals(savedEntries);
    }

    private void updateSaveMenuItem() {
        if (saveMenuItem != null) {
            // Disabled rather than hidden, as the buttons of the docked toolbar
            saveMenuItem.setEnabled(radioListChanged);
        }
    }

    /**
     * Deletes the selected stations, also saving an unsaved order. The list is updated once they
     * are deleted, see {@link #syncWithSaved}, and the empty text when the action mode ends, so
     * that the last stations are seen while they animate. The result is handled by
     * {@link #onResult}.
     */
    private void performDeleteSelected() {
        List<RadioStation> order = new ArrayList<>(radioEntries);
        // The stations are compared by identity
        Set<RadioStation> toDelete = new HashSet<>();
        for (int position : selectedPositions) {
            toDelete.add(radioEntries.get(position));
        }
        radioViewModel.update(current -> {
            List<RadioStation> newEntries = RadioViewModel.withOrder(current, order);
            newEntries.removeIf(toDelete::contains);
            return newEntries;
        }, new RadioRequest.DeleteSelected(toDelete.size()));
    }

    private NavController getInnerNavController() {
        return Navigation.findNavController(recyclerView);
    }

    @NonNull
    private MenuProvider getMenuProvider() {
        return new MenuProvider() {
            @Override
            public void onCreateMenu(@NonNull Menu menu, @NonNull MenuInflater menuInflater) {
                menu.clear();
                menuInflater.inflate(R.menu.radio, menu);
            }

            @Override
            public void onPrepareMenu(@NonNull Menu menu) {
                MenuItem exportItem = menu.findItem(R.id.action_export);
                if (exportItem != null) {
                    exportItem.setEnabled(!radioEntries.isEmpty());
                }
            }

            @Override
            public boolean onMenuItemSelected(@NonNull MenuItem menuItem) {
                int menuItemId = menuItem.getItemId();
                if (menuItemId == R.id.action_search) {
                    getInnerNavController().navigate(R.id.action_libraryFragment_to_searchFragment);
                    return true;
                } else if (menuItemId == R.id.action_import) {
                    importLauncher.launch(new String[]{"application/json"});
                    return true;
                } else if (menuItemId == R.id.action_add) {
                    openRadioStationEditor(new Bundle());
                    return true;
                } else if (menuItemId == R.id.action_export) {
                    exportLauncher.launch("radio_stations.json");
                    return true;
                }
                return false;
            }
        };
    }

    private void showStationDialog(RadioStation radioStation) {
        // ignore repeated clicks while the dialog is already shown
        if (radioStationDialog != null && radioStationDialog.isShowing()) {
            return;
        }
        String[] choices = musicViewModel.isAddNextAvailable()
                ? new String[]{getString(R.string.add_to_queue), getString(R.string.add_next)}
                : new String[]{getString(R.string.add_to_queue)};
        radioStationDialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(radioStation.getName())
                .setNegativeButton(R.string.cancel, null)
                .setItems(choices, (dialog, which) -> {
                    Song song = getSongFromRadioStation(radioStation);
                    if (which == 0) { // add to queue
                        musicViewModel.addToQueue(song);
                    } else if (which == 1) { // add next
                        musicViewModel.addNext(song);
                    }
                })
                .setOnDismissListener(dialog -> {
                    if (radioStationDialog == dialog) {
                        radioStationDialog = null;
                    }
                })
                .show();
    }

    private static Song getSongFromRadioStation(RadioStation radioStation) {
        String name = radioStation.getName();
        return new Song(-1,
                name,
                Song.DURATION_UNKNOWN,
                0,
                radioStation.getUri(),
                name,
                null,
                Song.ALBUM_ID_UNKNOWN
        );
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(STATE_SELECTION_MODE, selectionMode);
        outState.putIntegerArrayList(STATE_SELECTED_POSITIONS, new ArrayList<>(selectedPositions));
        outState.putIntArray(STATE_UNSAVED_ORDER, getUnsavedOrder());
    }

    @Override
    public void onDestroyView() {
        if (radioStationDialog != null) {
            radioStationDialog.dismiss();
            radioStationDialog = null;
        }
        if (deleteDialog != null) {
            deleteDialog.dismiss();
            deleteDialog = null;
        }
        dismissUndoSnackbar();
        // The stations are read again when the view is created
        restoredOrder = getUnsavedOrder();
        dockedToolbar.onDestroyView();
        super.onDestroyView();
    }
}
