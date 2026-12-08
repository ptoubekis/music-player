package com.ptoubekis.musicplayer.ui;

import android.os.Bundle;
import android.view.ActionMode;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;

import android.animation.ValueAnimator;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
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
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.SimpleItemAnimator;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.snackbar.Snackbar;
import com.ptoubekis.musicplayer.R;
import com.ptoubekis.musicplayer.data.Event;
import com.ptoubekis.musicplayer.data.PlaylistInfo;
import com.ptoubekis.musicplayer.data.PlaylistItem;
import com.ptoubekis.musicplayer.data.PlaylistItemsMove;
import com.ptoubekis.musicplayer.UiText;
import com.ptoubekis.musicplayer.Utils;
import com.ptoubekis.musicplayer.viewmodels.LibraryViewModel;
import com.ptoubekis.musicplayer.viewmodels.MusicViewModel;
import com.ptoubekis.musicplayer.viewmodels.PlaylistViewModel;
import com.ptoubekis.musicplayer.viewmodels.UpdateRequest;
import com.ptoubekis.musicplayer.viewmodels.UpdateState;

import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

public class PlaylistViewerFragment extends Fragment {

    private RecyclerView recyclerView;
    private LinearLayoutManager layoutManager;
    private PlaylistItemAdapter adapter;
    private TextView emptyTextView;
    // False until the view model delivers the playlist's items, so that the empty text isn't shown
    // while they are read
    private boolean itemsLoaded;
    private ItemTouchHelper touchHelper;
    private ActionMode actionMode;
    // The close button of the action mode, which selects or deselects all the items
    @Nullable
    private SelectAllButton selectAllButton;
    // The action of the action mode that saves the order of the items
    @Nullable
    private MenuItem saveMenuItem;
    // Offers to undo the discarding of the order of the items
    @Nullable
    private Snackbar undoSnackbar;
    private View listContainer;
    private DockedToolbarController dockedToolbar;
    private View editButton;
    private View moveButton;
    private View deleteButton;
    private final MenuProvider menuProvider = getMenuProvider();
    // Data
    /**
     * Indicates whether the user has changed the order of the playlist items in the selection mode
     * and has not saved it. {@code playlistItems} stores the playlist items as arranged by the
     * user, and {@code savedItems} as they are saved.
     */
    private boolean playlistChanged;
    /**
     * The ids of the items in the unsaved order of a restored selection mode, until the items are
     * received, or null if none.
     */
    @Nullable
    private long[] restoredOrder;
    private long playlistId;
    /**
     * Whether the playlist has been loaded from the database at least once, so that a missing
     * playlist afterwards means it was deleted.
     */
    private boolean playlistLoaded;
    /**
     * The playlist's info, or null while it has not been loaded.
     */
    @Nullable
    private PlaylistInfo playlist;
    @Nullable
    private AlertDialog detailsDialog;
    @Nullable
    private AlertDialog deleteDialog;
    private List<PlaylistItem> playlistItems;
    private List<PlaylistItem> savedItems;
    private HashSet<Long> selectedIds;
    private PlaylistViewModel viewModel;
    private LibraryViewModel libraryViewModel;
    private AddToPlaylistController addToPlaylist;
    private PlaylistItemMenu itemMenu;

    // UI elements
    private FloatingActionButton addButton;
    private FloatingActionButton scrollBottomButton;
    // Bottom margin of the scroll to bottom button from the layout, which places it above the add button
    private int scrollBottomButtonMargin;
    // Moves the scroll to bottom button when the add button is shown or hidden
    @Nullable
    private ValueAnimator scrollBottomButtonAnimator;
    private final Runnable checkScrollBottomButtonRunnable = this::checkScrollBottomButtonVisibility;

    public static final String ARG_PLAYLIST_ID = "playlistId";
    /**
     * Optional id of an item to scroll to and highlight once the playlist is loaded.
     */
    public static final String ARG_HIGHLIGHT_ITEM_ID = "highlightItemId";
    private static final String STATE_UNSAVED_ORDER = "unsaved_order";
    private static final String STATE_PENDING_HIGHLIGHT_ITEM_ID = "pending_highlight_item_id";
    private static final long HIGHLIGHT_PRESS_DURATION_MS = 600;
    private static final long DEFAULT_ADD_ANIMATION_DURATION_MS = 300;

    /**
     * The id of the item to highlight when the playlist items are received, or 0 if none.
     */
    private long pendingHighlightItemId;
    @Nullable
    private Runnable highlightRunnable;
    @Nullable
    private Runnable unpressRunnable;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Read once per fragment instance, so that the highlight is not repeated when the view is
        // recreated (e.g. when navigating back to this fragment)
        if (savedInstanceState != null) {
            pendingHighlightItemId = savedInstanceState.getLong(STATE_PENDING_HIGHLIGHT_ITEM_ID, 0L);
        } else {
            Bundle args = getArguments();
            pendingHighlightItemId = args != null ? args.getLong(ARG_HIGHLIGHT_ITEM_ID, 0L) : 0L;
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_playlist_viewer, container, false);

        // Main content
        View contentView = view.findViewById(R.id.view_content);
        listContainer = view.findViewById(R.id.list_container);
        // Docked toolbar
        dockedToolbar = new DockedToolbarController(this, view, listContainer, R.menu.song_edit,
                this::onSelectionActionClicked);
        editButton = dockedToolbar.addActionButton(R.id.button_edit, R.id.action_edit);
        moveButton = dockedToolbar.addActionButton(R.id.button_move, R.id.action_move);
        deleteButton = dockedToolbar.addActionButton(R.id.button_delete, R.id.action_delete);
        final int insetsMask = WindowInsetsCompat.Type.systemBars()
                | WindowInsetsCompat.Type.displayCutout();
        ViewCompat.setOnApplyWindowInsetsListener(contentView, (v, windowInsets) -> {
            Insets insets = windowInsets.getInsets(insetsMask);
            ViewGroup.MarginLayoutParams mlp = (ViewGroup.MarginLayoutParams) v.getLayoutParams();
            mlp.leftMargin = insets.left;
            mlp.rightMargin = insets.right;
            v.setLayoutParams(mlp);
            // The bottom inset is taken by the docked toolbar while it is shown, or else by the list
            dockedToolbar.setBottomInset(insets.bottom);
            return WindowInsetsCompat.CONSUMED;
        });
        // Data
        Bundle args = getArguments();
        if (args != null) {
            playlistId = args.getLong(ARG_PLAYLIST_ID, 0L);
        }
        playlistChanged = false;
        restoredOrder = null;
        playlistItems = Collections.emptyList();
        savedItems = Collections.emptyList();
        itemsLoaded = false;
        selectedIds = new HashSet<>();
        // Provide a menu for this fragment
        FragmentActivity activity = requireActivity();
        LifecycleOwner viewLifecycleOwner = getViewLifecycleOwner();
        activity.addMenuProvider(menuProvider, viewLifecycleOwner, Lifecycle.State.RESUMED);
        // View models
        viewModel = new ViewModelProvider(this, PlaylistViewModel.factory(playlistId))
                .get(PlaylistViewModel.class);
        viewModel.getPlaylistItems().observe(viewLifecycleOwner, this::updatePlaylistItems);
        viewModel.getUpdateState().observe(viewLifecycleOwner, this::onUpdateStateChanged);
        viewModel.getPlaylist().observe(viewLifecycleOwner, this::onPlaylistChanged);

        libraryViewModel = new ViewModelProvider(activity, LibraryViewModel.FACTORY).get(LibraryViewModel.class);
        addToPlaylist = AddToPlaylistController.attach(this);
        addToPlaylist.setMoveListener(this::onItemsMoved);
        itemMenu = new PlaylistItemMenu(this, addToPlaylist);
        // Offered by the selection's actions instead
        itemMenu.setEditOptionShown(false);

        libraryViewModel.getAlbums().observe(viewLifecycleOwner, albums -> {
            List<@NotNull PlaylistItem> playlistItems = viewModel.getPlaylistItems().getValue();
            if (playlistItems != null) {
                updatePlaylistItems(playlistItems);
            }
        });
        // UI Components
        recyclerView = view.findViewById(R.id.recycler_view);
        recyclerView.setHasFixedSize(true);
        layoutManager = new LinearLayoutManager(requireContext());
        recyclerView.setLayoutManager(layoutManager);
        // No cross-fade between the old and new views of a changed item, so that an item keeps its
        // view when the selection mode changes, and the view animates its own layout change
        RecyclerView.ItemAnimator itemAnimator = recyclerView.getItemAnimator();
        if (itemAnimator instanceof SimpleItemAnimator) {
            ((SimpleItemAnimator) itemAnimator).setSupportsChangeAnimations(false);
        }
        emptyTextView = view.findViewById(R.id.empty_textview);
        addButton = view.findViewById(R.id.button_add);
        scrollBottomButton = view.findViewById(R.id.button_scroll_bottom);
        scrollBottomButtonMargin =
                ((ViewGroup.MarginLayoutParams) scrollBottomButton.getLayoutParams()).bottomMargin;
        scrollBottomButton.setOnClickListener(v -> {
            if (adapter != null) {
                int itemCount = adapter.getItemCount();
                if (itemCount > 0) {
                    recyclerView.scrollToPosition(itemCount - 1);
                }
            }
        });
        recyclerView.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                super.onScrolled(recyclerView, dx, dy);
                // onScrolled is also dispatched from inside a layout pass, when showing a GONE FAB
                // would leave it unmeasured, with a size of 0x0
                if (recyclerView.isInLayout()) {
                    recyclerView.post(checkScrollBottomButtonRunnable);
                } else {
                    checkScrollBottomButtonVisibility();
                }
            }
        });
        addButton.setOnClickListener(v -> {
            NavController navController = OuterNavigation.getOuterNavController(this);
            Bundle formArgs = new Bundle();
            formArgs.putLong(ExternalItemFormFragment.PLAYLIST_ID_KEY, playlistId);
            navController.navigate(R.id.action_mainFragment_to_externalItemFormFragment,
                    formArgs);
        });

        OuterNavigation.<String>observeResult(this, ExternalItemFormFragment.FORM_RESULT, message -> {
            if (!message.isEmpty()) {
                Snackbar.make(listContainer, message, Snackbar.LENGTH_SHORT).show();
            }
        });
        PlaylistItemAdapter.Callbacks callbacks = getPlaylistAdapterCallbacks();
        adapter = new PlaylistItemAdapter(true, callbacks);
        recyclerView.setAdapter(adapter);
        checkIfEmpty();
        checkScrollBottomButtonVisibility();
        // Item Touch Helper
        ItemTouchHelper.Callback callback = new SimpleItemTouchHelperCallback(adapter);
        touchHelper = new ItemTouchHelper(callback);

        return view;
    }

    private void dispatchUpdates(List<PlaylistItem> oldItems, List<PlaylistItem> newItems) {
        if (adapter == null) {
            return;
        }
        calculateDiff(oldItems, newItems).dispatchUpdatesTo(adapter);
        checkScrollBottomButtonVisibility();
    }

    private DiffUtil.DiffResult calculateDiff(List<PlaylistItem> oldItems,
                                              List<PlaylistItem> newItems) {
        return DiffUtil.calculateDiff(new DiffUtil.Callback() {
            @Override
            public int getOldListSize() {
                return oldItems.size();
            }

            @Override
            public int getNewListSize() {
                return newItems.size();
            }

            @Override
            public boolean areItemsTheSame(int oldItemPosition, int newItemPosition) {
                return oldItems.get(oldItemPosition).getId() == newItems.get(newItemPosition).getId();
            }

            @Override
            public boolean areContentsTheSame(int oldItemPosition, int newItemPosition) {
                return areSame(oldItems.get(oldItemPosition), newItems.get(newItemPosition));
            }
        });
    }

    private void dispatchUpdates(List<PlaylistItem> oldItems, List<PlaylistItem> newItems,
                                 Set<Long> oldSelectedIds, Set<Long> newSelectedIds) {
        if (adapter == null) {
            return;
        }
        DiffUtil.Callback callback = new DiffUtil.Callback() {
            @Override
            public int getOldListSize() {
                return oldItems.size();
            }

            @Override
            public int getNewListSize() {
                return newItems.size();
            }

            @Override
            public boolean areItemsTheSame(int oldItemPosition, int newItemPosition) {
                return oldItems.get(oldItemPosition).getId() == newItems.get(newItemPosition).getId();
            }

            @Override
            public boolean areContentsTheSame(int oldItemPosition, int newItemPosition) {
                PlaylistItem oldItem = oldItems.get(oldItemPosition);
                PlaylistItem newItem = newItems.get(newItemPosition);
                return areSame(oldItem, newItem)
                        && oldSelectedIds.contains(oldItem.getId()) == newSelectedIds.contains(newItem.getId());
            }
        };
        DiffUtil.DiffResult diffResult = DiffUtil.calculateDiff(callback);
        diffResult.dispatchUpdatesTo(adapter);
        checkScrollBottomButtonVisibility();
    }

    private boolean areSame(PlaylistItem oldItem, PlaylistItem newItem) {
        return oldItem.getId() == newItem.getId()
                && Objects.equals(oldItem.getTitle(), newItem.getTitle())
                && Objects.equals(oldItem.getArtist(), newItem.getArtist())
                && Objects.equals(oldItem.getUrl(), newItem.getUrl())
                && Objects.equals(oldItem.getUri(), newItem.getUri())
                && Objects.equals(oldItem.getNotes(), newItem.getNotes())
                && oldItem.getCreationTime() == newItem.getCreationTime()
                && oldItem.getType() == newItem.getType();
    }

    /**
     * Shows or hides the add button. The scroll to bottom button, which sits above it, moves down
     * to take its place while it is hidden, and back up while it is shown.
     */
    private void setAddButtonVisible(boolean visible) {
        if (addButton == null || scrollBottomButton == null) return;
        int bottomMargin = visible
                ? scrollBottomButtonMargin
                : ((ViewGroup.MarginLayoutParams) addButton.getLayoutParams()).bottomMargin;
        // The margin is animated rather than the bounds with a ChangeBounds transition, which
        // would suppress the layout of the button's parent, and so of the list, while it runs
        if (scrollBottomButtonAnimator != null) {
            scrollBottomButtonAnimator.cancel();
        }
        ViewGroup.MarginLayoutParams scrollParams =
                (ViewGroup.MarginLayoutParams) scrollBottomButton.getLayoutParams();
        ValueAnimator animator = ValueAnimator.ofInt(scrollParams.bottomMargin, bottomMargin);
        animator.setDuration(getResources().getInteger(R.integer.action_mode_transition_duration));
        animator.addUpdateListener(animation -> {
            ViewGroup.MarginLayoutParams params =
                    (ViewGroup.MarginLayoutParams) scrollBottomButton.getLayoutParams();
            params.bottomMargin = (int) animation.getAnimatedValue();
            scrollBottomButton.setLayoutParams(params);
        });
        scrollBottomButtonAnimator = animator;
        animator.start();
        if (visible) {
            addButton.show();
        } else {
            addButton.hide();
        }
    }

    private void checkScrollBottomButtonVisibility() {
        int lastVisibleItemPosition = layoutManager.findLastVisibleItemPosition();
        if (adapter != null && lastVisibleItemPosition < adapter.getItemCount() - 1) {
            scrollBottomButton.show();
        } else {
            scrollBottomButton.hide();
        }
    }

    private PlaylistItemAdapter.Callbacks getPlaylistAdapterCallbacks() {
        return new PlaylistItemAdapter.Callbacks() {

            @Override
            public int getItemsCount() {
                return playlistItems.size();
            }

            @Override
            public PlaylistItem getItemAt(int index) {
                return playlistItems.get(index);
            }

            @Override
            public boolean isSelected(int index) {
                return selectedIds.contains(playlistItems.get(index).getId());
            }

            @Override
            public void onItemClick(PlaylistItem item) {
                itemMenu.show(item);
            }

            @Override
            public void onLongClick(int index) {
                selectedIds.clear();
                selectedIds.add(playlistItems.get(index).getId());
                goToSelectionMode();
            }

            @Override
            public void startDrag(RecyclerView.ViewHolder viewHolder) {
                // The drag icons are still shown while the items of a discarded order animate
                if (actionMode != null) {
                    touchHelper.startDrag(viewHolder);
                }
            }

            @Override
            public void onItemMove(int fromPosition, int toPosition) {
                Utils.moveItem(playlistItems, fromPosition, toPosition);
                playlistChanged = !hasSameOrder(playlistItems, savedItems);
                updateSaveMenuItem();
                checkScrollBottomButtonVisibility();
            }

            @Override
            public void onItemSelectionFlipped(int index) {
                long playlistItemId = playlistItems.get(index).getId();
                if (!selectedIds.add(playlistItemId)) {
                    selectedIds.remove(playlistItemId);
                }
                if (adapter != null) {
                    adapter.notifyItemChanged(index);
                }
                onItemSelected(actionMode);
            }
        };
    }

    private void checkIfEmpty() {
        if (!itemsLoaded) {
            // Neither the empty text nor the list, until the items are read
            recyclerView.setVisibility(View.GONE);
            emptyTextView.setVisibility(View.GONE);
        } else if (!playlistItems.isEmpty()) {
            recyclerView.setVisibility(View.VISIBLE);
            emptyTextView.setVisibility(View.GONE);
        } else {
            recyclerView.setVisibility(View.GONE);
            emptyTextView.setVisibility(View.VISIBLE);
        }
    }

    private void updatePlaylistItems(List<PlaylistItem> newItems) {
        itemsLoaded = true;
        List<PlaylistItem> oldPlaylistItems = new ArrayList<>(playlistItems);
        savedItems = new ArrayList<>(libraryViewModel.fillSongInfoForPlaylistItems(newItems));
        // Keep the unsaved order, if any
        long[] unsavedOrder = getUnsavedOrder();
        restoredOrder = null;
        playlistItems = unsavedOrder != null
                ? getItemsInOrder(savedItems, unsavedOrder) : new ArrayList<>(savedItems);
        playlistChanged = !hasSameOrder(playlistItems, savedItems);
        // Restore selected items
        List<Long> newSelectedIds = new ArrayList<>();
        for (PlaylistItem playlistItem : playlistItems) {
            long playlistItemId = playlistItem.getId();
            if (selectedIds.contains(playlistItemId)) {
                newSelectedIds.add(playlistItemId);
            }
        }
        selectedIds.clear();
        selectedIds.addAll(newSelectedIds);
        dispatchUpdates(oldPlaylistItems, playlistItems);
        checkIfEmpty();
        // The selection, or the selected items, may have changed
        onItemSelected(actionMode);
        highlightPendingItem();
    }

    /**
     * Scrolls to the pending item to highlight, if any, and then highlights it with a ripple. It
     * is attempted only once, with the first received playlist items.
     */
    private void highlightPendingItem() {
        if (pendingHighlightItemId == 0L) {
            return;
        }
        long itemId = pendingHighlightItemId;
        pendingHighlightItemId = 0L;
        int index = -1;
        for (int i = 0; i < playlistItems.size(); i++) {
            if (playlistItems.get(i).getId() == itemId) {
                index = i;
                break;
            }
        }
        if (index < 0) {
            return;
        }
        final int position = index;
        // The height is needed to place the item near the upper third of the list
        Runnable scroll = () -> {
            layoutManager.scrollToPositionWithOffset(position, recyclerView.getHeight() / 3);
            // Wait for the insert animations of the new items before highlighting
            RecyclerView.ItemAnimator itemAnimator = recyclerView.getItemAnimator();
            long delay = itemAnimator != null
                    ? itemAnimator.getAddDuration() : DEFAULT_ADD_ANIMATION_DURATION_MS;
            highlightRunnable = () -> highlightPosition(position);
            recyclerView.postDelayed(highlightRunnable, delay);
        };
        if (recyclerView.isLaidOut() && recyclerView.getHeight() > 0) {
            scroll.run();
        } else {
            OneShotPreDrawListener.add(recyclerView, scroll);
        }
    }

    /**
     * Plays the ripple of the item at {@code position}, as if it was pressed and released.
     */
    private void highlightPosition(int position) {
        highlightRunnable = null;
        if (getView() == null) {
            return;
        }
        RecyclerView.ViewHolder viewHolder = recyclerView.findViewHolderForAdapterPosition(position);
        if (viewHolder == null) {
            return;
        }
        View itemView = viewHolder.itemView;
        itemView.drawableHotspotChanged(itemView.getWidth() / 2f, itemView.getHeight() / 2f);
        itemView.setPressed(true);
        unpressRunnable = () -> {
            unpressRunnable = null;
            itemView.setPressed(false);
        };
        recyclerView.postDelayed(unpressRunnable, HIGHLIGHT_PRESS_DURATION_MS);
    }

    private void onPlaylistChanged(@Nullable PlaylistInfo playlist) {
        this.playlist = playlist;
        requireActivity().invalidateMenu();
        if (playlist != null) {
            playlistLoaded = true;
            // The navigation destination has an empty label, so that the title is set here
            ActionBar actionBar = ((AppCompatActivity) requireActivity()).getSupportActionBar();
            if (actionBar != null) {
                actionBar.setTitle(playlist.getName());
            }
        } else if (playlistLoaded) {
            // The playlist was deleted
            playlistLoaded = false;
            NavHostFragment.findNavController(this).popBackStack();
        }
    }

    private void onUpdateStateChanged(Event<UpdateRequest> event) {
        UpdateRequest request = event.getContentIfNotHandled();
        if (request == null) return;
        UpdateState state = request.getState();

        if (state instanceof UpdateState.Success successState) {
            if (request.isDeletion()) {
                // Show verification message
                int countDeletedItems = successState.getDeletedCount();
                String text = getResources().getQuantityString(R.plurals.count_deleted_items, countDeletedItems, countDeletedItems);
                Snackbar.make(recyclerView, text, Snackbar.LENGTH_LONG).show();
            }
        }
        if (state instanceof UpdateState.Error) {
            Snackbar.make(recyclerView, R.string.error_save_playlist, Snackbar.LENGTH_LONG).show();
            // Reset playlist items
            List<@NotNull PlaylistItem> newItems = viewModel.getPlaylistItems().getValue();
            if (newItems != null) {
                updatePlaylistItems(newItems);
            }
        }
    }

    private void goToSelectionMode() {
        if (actionMode != null) {
            return;
        }
        ActionMode.Callback callback = new ActionMode.Callback() {
            @Override
            public boolean onCreateActionMode(ActionMode actionMode, Menu menu) {
                // Only saves the order: the actions of the selection are in the docked toolbar
                actionMode.getMenuInflater().inflate(R.menu.selection_save, menu);
                saveMenuItem = menu.findItem(R.id.action_save);
                if (undoSnackbar != null) {
                    undoSnackbar.dismiss();
                }
                PlaylistItemAdapter adapter = (PlaylistItemAdapter) recyclerView.getAdapter();
                if (adapter != null) {
                    adapter.setSelectionMode(true);
                }
                touchHelper.attachToRecyclerView(recyclerView);
                dockedToolbar.onActionModeStarted();
                onItemSelected(actionMode);
                setAddButtonVisible(false);
                return true;
            }

            @Override
            public boolean onPrepareActionMode(ActionMode actionMode, Menu menu) {
                return false;
            }

            @Override
            public boolean onActionItemClicked(ActionMode actionMode, MenuItem menuItem) {
                if (menuItem.getItemId() == R.id.action_save) {
                    if (addToPlaylist.isMoving()) {
                        // Saving the items would bring back the moved ones
                        return true;
                    }
                    saveOrder();
                    actionMode.finish();
                    return true;
                }
                return false;
            }

            @Override
            public void onDestroyActionMode(ActionMode actionMode) {
                // First, as it ends a drag
                touchHelper.attachToRecyclerView(null);
                PlaylistViewerFragment.this.actionMode = null;
                selectAllButton = null;
                saveMenuItem = null;
                restoredOrder = null;
                if (playlistChanged && getView() != null) {
                    discardOrder();
                } else if (adapter != null) {
                    adapter.setSelectionMode(false);
                }
                setAddButtonVisible(true);
                // Last, as the hosts may settle before it returns
                dockedToolbar.onActionModeDestroyed();
            }
        };
        actionMode = requireActivity().startActionMode(callback);
        if (actionMode != null) {
            // Once the mode is shown, as the bar then sets the close button's listener
            selectAllButton = SelectAllButton.attach(requireActivity(), this::toggleSelectAll);
            onItemSelected(actionMode);
        }
    }

    private void toggleSelectAll() {
        if (actionMode == null || selectAllButton == null) return;
        if (selectAllButton.isAllSelected()) {
            deselectAll(actionMode);
        } else {
            selectAll(actionMode);
        }
    }

    /**
     * Handles a click on an action of the selection, from the docked toolbar.
     */
    private boolean onSelectionActionClicked(int itemId) {
        if (actionMode == null) {
            return false;
        }
        if (addToPlaylist.isMoving()) {
            // Saving the items would bring back the moved ones
            return true;
        }
        if (itemId == R.id.action_edit) {
            PlaylistItem item = getSingleSelectedItem();
            if (item != null && PlaylistItemMenu.canEdit(item)) {
                saveOrder();
                // Before leaving, so that the action mode does not stay over the form
                actionMode.finish();
                itemMenu.edit(item);
            }
            return true;
        } else if (itemId == R.id.action_move) {
            moveSelectedItems();
            return true;
        } else if (itemId == R.id.action_delete) {
            askForDelete(actionMode);
            return true;
        }
        return false;
    }

    /**
     * Asks for the playlist to move the selected items to. The selection mode ends when they have
     * been moved, see {@link #onItemsMoved}.
     */
    private void moveSelectedItems() {
        if (selectedIds.isEmpty()) {
            return;
        }
        // An unsaved order is saved too
        List<Long> order = Arrays.stream(getIds(playlistItems)).boxed()
                .collect(Collectors.toList());
        addToPlaylist.moveItems(
                new PlaylistItemsMove(playlistId, order, new ArrayList<>(selectedIds)));
    }

    private void onItemsMoved(@NonNull PlaylistItemsMove move, @NonNull UiText message) {
        Set<Long> movedIds = new HashSet<>(move.getItemIds());
        long[] savedOrder = move.getOrder().stream().mapToLong(Long::longValue).toArray();
        // The database emits the same items, before or after this
        savedItems = getItemsInOrder(getItemsWithout(savedItems, movedIds), savedOrder);
        List<PlaylistItem> oldItems = playlistItems;
        playlistItems = actionMode != null
                ? getItemsWithout(playlistItems, movedIds) : new ArrayList<>(savedItems);
        playlistChanged = !hasSameOrder(playlistItems, savedItems);
        selectedIds.removeAll(movedIds);
        dispatchUpdates(oldItems, playlistItems);
        if (actionMode != null) {
            onItemSelected(actionMode);
            finishActionModeAfterItemAnimations(actionMode);
        } else {
            checkIfEmpty();
        }
        Snackbar.make(listContainer, message.asString(requireContext()), Snackbar.LENGTH_LONG)
                .show();
    }

    private void askForDelete(ActionMode actionMode) {
        if (selectedIds.isEmpty()) {
            actionMode.finish();
            return;
        }
        String message;
        int selectedCount = selectedIds.size();
        if (selectedCount == 1) {
            PlaylistItem selectedItem = getSingleSelectedItem();
            String title = selectedItem == null ? null : selectedItem.getTitle();
            message = getString(R.string.delete_one_item_verification, title == null ? "" : title);
        } else {
            message = getString(R.string.delete_playlist_items_verification, selectedCount);
        }
        deleteDialog = new MaterialAlertDialogBuilder(requireContext())
                .setIcon(R.drawable.round_warning_24)
                .setTitle(R.string.delete)
                .setMessage(message)
                .setPositiveButton(R.string.delete, (dialog, which) -> {
                    // Find new (non-deleted) items
                    List<PlaylistItem> newItems = getItemsWithout(playlistItems, selectedIds);
                    int oldItemsCount = playlistItems.size();
                    int newItemsCount = newItems.size();
                    boolean changed = (newItemsCount != oldItemsCount);
                    selectedIds.clear();
                    if (changed) {
                        // Removed right away, rather than when the database emits the new
                        // items, which are then the same, or, on an error, restore the removed
                        // items. The selection mode ends once the items' animations are done,
                        // so that the icons don't slide out while the items move
                        List<PlaylistItem> oldItems = playlistItems;
                        playlistItems = newItems;
                        // An unsaved order is saved too
                        savedItems = new ArrayList<>(newItems);
                        dispatchUpdates(oldItems, newItems);
                        viewModel.updatePlaylistItems(savedItems, true);
                        playlistChanged = false;
                        // Nothing is selected while the items animate
                        onItemSelected(actionMode);
                        finishActionModeAfterItemAnimations(actionMode);
                    } else {
                        actionMode.finish();
                    }
                    // The selection mode of the adapter ends in the action mode destroy callback
                })
                .setNegativeButton(R.string.cancel, null)
                .setOnDismissListener(dialog -> {
                    if (deleteDialog == dialog) {
                        deleteDialog = null;
                    }
                })
                .show();
    }

    /**
     * Finishes {@code mode} once the item animations of the pending adapter updates are done,
     * unless it has been finished meanwhile.
     */
    private void finishActionModeAfterItemAnimations(ActionMode mode) {
        RecyclerViews.runAfterItemAnimations(recyclerView, () -> {
            if (getView() == null || actionMode != mode) {
                return;
            }
            // Not before, so that the last items are seen while they animate
            checkIfEmpty();
            mode.finish();
        });
    }

    /**
     * Saves the order of the items, if it has been changed.
     */
    private void saveOrder() {
        if (!playlistChanged) {
            return;
        }
        playlistChanged = false;
        savedItems = new ArrayList<>(playlistItems);
        viewModel.updatePlaylistItems(savedItems);
    }

    /**
     * Resets the items to their saved order, at the end of the action mode, and offers to undo it.
     */
    private void discardOrder() {
        long[] discardedOrder = getIds(playlistItems);
        playlistChanged = false;
        setReorderedItems(new ArrayList<>(savedItems));
        // The selection mode of the adapter ends once the items' animations are done, so that the
        // icons don't slide out while the items move
        RecyclerViews.runAfterItemAnimations(recyclerView, () -> {
            if (getView() != null && actionMode == null) {
                adapter.setSelectionMode(false);
            }
        });
        undoSnackbar = Snackbar.make(listContainer, R.string.changes_discarded, Snackbar.LENGTH_LONG)
                .setAction(R.string.undo, v -> {
                    if (getView() == null || actionMode != null) {
                        return;
                    }
                    setReorderedItems(getItemsInOrder(playlistItems, discardedOrder));
                    playlistChanged = !hasSameOrder(playlistItems, savedItems);
                    saveOrder();
                });
        undoSnackbar.show();
    }

    private void setReorderedItems(List<PlaylistItem> newItems) {
        List<PlaylistItem> oldItems = playlistItems;
        playlistItems = newItems;
        RecyclerViews.dispatchReordering(recyclerView, calculateDiff(oldItems, newItems));
        checkScrollBottomButtonVisibility();
    }

    /**
     * Returns the ids of the items in the order that has not been saved, or null if there are no
     * changes to the order.
     */
    @Nullable
    private long[] getUnsavedOrder() {
        return playlistChanged ? getIds(playlistItems) : restoredOrder;
    }

    private static long[] getIds(List<PlaylistItem> items) {
        long[] ids = new long[items.size()];
        for (int i = 0; i < ids.length; i++) {
            ids[i] = items.get(i).getId();
        }
        return ids;
    }

    /**
     * Returns the items whose id is not in {@code ids}.
     */
    private static List<PlaylistItem> getItemsWithout(List<PlaylistItem> items, Set<Long> ids) {
        List<PlaylistItem> otherItems = new ArrayList<>();
        for (PlaylistItem item : items) {
            if (!ids.contains(item.getId())) {
                otherItems.add(item);
            }
        }
        return otherItems;
    }

    /**
     * Returns the items in the order of {@code ids}, followed by the items that are not in it.
     */
    private static List<PlaylistItem> getItemsInOrder(List<PlaylistItem> items, long[] ids) {
        Map<Long, Integer> positions = new HashMap<>();
        for (int i = 0; i < ids.length; i++) {
            positions.put(ids[i], i);
        }
        List<PlaylistItem> orderedItems = new ArrayList<>(items);
        orderedItems.sort(Comparator.comparingInt(item -> {
            Integer position = positions.get(item.getId());
            return position != null ? position : Integer.MAX_VALUE;
        }));
        return orderedItems;
    }

    private static boolean hasSameOrder(List<PlaylistItem> items1, List<PlaylistItem> items2) {
        return Arrays.equals(getIds(items1), getIds(items2));
    }

    private void updateSaveMenuItem() {
        if (saveMenuItem != null) {
            // Disabled rather than hidden, as the buttons of the docked toolbar
            saveMenuItem.setEnabled(playlistChanged);
        }
    }

    /**
     * Returns the selected item, if exactly one item is selected, or null otherwise.
     */
    @Nullable
    private PlaylistItem getSingleSelectedItem() {
        if (selectedIds.size() != 1) {
            return null;
        }
        long selectedItemId = selectedIds.iterator().next();
        for (PlaylistItem playlistItem : playlistItems) {
            if (playlistItem.getId() == selectedItemId) {
                return playlistItem;
            }
        }
        return null;
    }

    private void selectAll(ActionMode actionMode) {
        for (PlaylistItem playlistItem : playlistItems) {
            selectedIds.add(playlistItem.getId());
        }
        if (adapter != null) {
            adapter.notifyItemRangeChanged(0, playlistItems.size());
        }
        onItemSelected(actionMode);
    }

    private void deselectAll(ActionMode actionMode) {
        selectedIds.clear();
        if (adapter != null) {
            adapter.notifyItemRangeChanged(0, playlistItems.size());
        }
        onItemSelected(actionMode);
    }

    private void onItemSelected(ActionMode actionMode) {
        if (actionMode == null) return;
        int countSelected = selectedIds.size();
        updateSaveMenuItem();
        // Set title
        actionMode.setTitle(getResources().getQuantityString(R.plurals.count_selected_items, countSelected, countSelected));
        // Disabled rather than hidden, so that the buttons keep their positions
        PlaylistItem singleSelectedItem = getSingleSelectedItem();
        boolean editEnabled = singleSelectedItem != null
                && PlaylistItemMenu.canEdit(singleSelectedItem);
        if (editButton != null) {
            editButton.setEnabled(editEnabled);
        }
        boolean hasSelection = (countSelected > 0);
        if (moveButton != null) {
            moveButton.setEnabled(hasSelection);
        }
        if (deleteButton != null) {
            deleteButton.setEnabled(hasSelection);
        }
        if (selectAllButton != null) {
            selectAllButton.setState(countSelected, playlistItems.size());
        }
    }

    @NonNull
    private MenuProvider getMenuProvider() {
        return new MenuProvider() {
            @Override
            public void onCreateMenu(@NonNull Menu menu, @NonNull MenuInflater menuInflater) {
                menu.clear();
                menuInflater.inflate(R.menu.menu_song_list, menu);
            }

            @Override
            public void onPrepareMenu(@NonNull Menu menu) {
                MenuItem detailsItem = menu.findItem(R.id.action_playlist_details);
                if (detailsItem != null) {
                    detailsItem.setEnabled(playlist != null);
                }
            }

            @Override
            public boolean onMenuItemSelected(@NonNull MenuItem menuItem) {
                int menuItemId = menuItem.getItemId();
                if (menuItemId == R.id.action_playlist_details) {
                    if (playlist != null) {
                        detailsDialog = PlaylistDetailsDialog.show(requireContext(), playlist);
                    }
                    return true;
                } else if (menuItemId == R.id.action_add_all_to_queue) {
                    new ViewModelProvider(requireActivity(), MusicViewModel.FACTORY)
                            .get(MusicViewModel.class)
                            .addPlaylistItemsToQueue(new ArrayList<>(playlistItems));
                    return true;
                }
                return false;
            }
        };
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        PlaylistItemAdapter adapter = recyclerView != null ? (PlaylistItemAdapter) recyclerView.getAdapter() : null;
        // The adapter leaves its selection mode after the action mode, if an order is discarded
        boolean selectionMode =
                (adapter != null && adapter.getSelectionMode() && actionMode != null);
        outState.putBoolean("selection_mode", selectionMode);
        outState.putLong(STATE_PENDING_HIGHLIGHT_ITEM_ID, pendingHighlightItemId);
        if (selectionMode) {
            long[] selectedArray = new long[selectedIds.size()];
            int i = 0;
            for (long selectedId : selectedIds) {
                selectedArray[i++] = selectedId;
            }
            outState.putLongArray("selected_ids", selectedArray);
            outState.putLongArray(STATE_UNSAVED_ORDER, getUnsavedOrder());
        }
    }

    @Override
    public void onViewStateRestored(@Nullable Bundle savedInstanceState) {
        super.onViewStateRestored(savedInstanceState);
        if (savedInstanceState != null) {
            boolean selectionMode = savedInstanceState.getBoolean("selection_mode", false);
            if (selectionMode) {
                long[] selectedIdsArray = savedInstanceState.getLongArray("selected_ids");
                if (selectedIdsArray != null) {
                    selectedIds.clear();
                    for (long id : selectedIdsArray) {
                        selectedIds.add(id);
                    }
                    goToSelectionMode();
                    if (actionMode != null) {
                        restoredOrder = savedInstanceState.getLongArray(STATE_UNSAVED_ORDER);
                    }
                }
            }
        }
    }

    @Override
    public void onDestroyView() {
        if (detailsDialog != null) {
            detailsDialog.dismiss();
            detailsDialog = null;
        }
        if (deleteDialog != null) {
            deleteDialog.dismiss();
            deleteDialog = null;
        }
        if (undoSnackbar != null) {
            undoSnackbar.dismiss();
            undoSnackbar = null;
        }
        dockedToolbar.onDestroyView();
        if (scrollBottomButtonAnimator != null) {
            scrollBottomButtonAnimator.cancel();
            scrollBottomButtonAnimator = null;
        }
        recyclerView.removeCallbacks(checkScrollBottomButtonRunnable);
        if (highlightRunnable != null) {
            recyclerView.removeCallbacks(highlightRunnable);
            highlightRunnable = null;
        }
        if (unpressRunnable != null) {
            recyclerView.removeCallbacks(unpressRunnable);
            unpressRunnable.run();
        }
        super.onDestroyView();
    }

}
