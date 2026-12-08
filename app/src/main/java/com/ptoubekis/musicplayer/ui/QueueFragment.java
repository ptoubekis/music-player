package com.ptoubekis.musicplayer.ui;

import android.annotation.SuppressLint;
import android.content.Context;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.ItemTouchHelper;

import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.ptoubekis.musicplayer.R;
import com.ptoubekis.musicplayer.data.QueueItem;
import com.ptoubekis.musicplayer.Utils;
import com.ptoubekis.musicplayer.viewmodels.MusicViewModel;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BiFunction;

public class QueueFragment extends Fragment {

    private RecyclerView recyclerView;
    private QueueAdapter adapter;
    private ItemTouchHelper touchHelper;
    private TextView emptyText;
    private MusicViewModel musicViewModel;
    private AddToPlaylistController addToPlaylist;
    private AlertDialog queueItemDialog;
    private final ArrayList<QueueItem> queueItems = new ArrayList<>();
    private static final String TAG = "QueueFragment";

    public static QueueFragment newInstance() {
        return new QueueFragment();
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        // Get context
        Context context = requireContext();
        View view = inflater.inflate(R.layout.fragment_queue, container, false);

        // Keep in sync with the view model
        musicViewModel = new ViewModelProvider(requireActivity(), MusicViewModel.FACTORY).get(MusicViewModel.class);
        musicViewModel.getQueueItems().observe(getViewLifecycleOwner(), this::notifyQueueChanged);

        addToPlaylist = AddToPlaylistController.attach(this);

        // Recycler View & Adapter
        QueueAdapter.Callbacks adapterCallbacks = new QueueAdapter.Callbacks() {
            @Override
            public QueueItem getItemAt(int index) {
                return queueItems.get(index);
            }

            @Override
            public int getItemCount() {
                return queueItems.size();
            }

            @Override
            public void onItemClick(int index) {
                showQueueItemDialog(index);
            }

            @Override
            public void moveTrack(int from, int to) {
                Utils.moveItem(queueItems, from, to);
                musicViewModel.moveTrack(from, to);
            }

            @Override
            public void startDrag(QueueAdapter.ViewHolder viewHolder) {
                touchHelper.startDrag(viewHolder);
            }
        };
        adapter = new QueueAdapter(context, adapterCallbacks);
        recyclerView = view.findViewById(R.id.recycler_view);
        recyclerView.setHasFixedSize(true);
        recyclerView.setLayoutManager(new LinearLayoutManager(context));
        recyclerView.setAdapter(adapter);
        emptyText = view.findViewById(R.id.text_empty);
        // Item Touch Helper
        ItemTouchHelper.Callback callback = new SimpleItemTouchHelperCallback(adapter);
        touchHelper = new ItemTouchHelper(callback);
        touchHelper.attachToRecyclerView(recyclerView);
        return view;
    }

    private void showQueueItemDialog(int index) {
        // ignore repeated clicks while the dialog is already shown
        if (queueItemDialog != null && queueItemDialog.isShowing()) {
            return;
        }
        QueueItem item = queueItems.get(index);
        String[] choices = {
                getString(R.string.play),
                getString(R.string.remove_from_queue),
                getString(R.string.add_to_playlist),
        };
        // The actions refer to the item by its index, so the dialog is dismissed when the queue
        // changes, see notifyQueueChanged()
        queueItemDialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(item.getTitle())
                .setNegativeButton(R.string.cancel, null)
                .setItems(choices, (dialog, which) -> {
                    if (which == 0) { // play
                        musicViewModel.playTrackAt(index);
                    } else if (which == 1) { // remove
                        musicViewModel.removeTrackAt(index);
                    } else { // add to playlist
                        addToPlaylist.addQueueItem(item);
                    }
                })
                .setOnDismissListener(dialog -> {
                    if (queueItemDialog == dialog) {
                        queueItemDialog = null;
                    }
                })
                .show();
    }

    private void dismissQueueItemDialog() {
        if (queueItemDialog != null) {
            queueItemDialog.dismiss();
            queueItemDialog = null;
        }
    }

    /**
     * Checks if list {@code b} occurs after removing exactly one item from list {@code a}.
     * Comparison is based on the equals() method.
     *
     * @param a       the list from which to check if one item has been removed
     * @param b       the list to check if it occurs after removing one item from {@code a}
     * @param areSame a function that returns true if two items are consider the same
     * @param <T>     any class
     * @return the index of the item that was removed from {@code a} to get {@code b} or -1 if
     * {@code b} does not occur after removing one item from {@code a}
     */
    private static <T> int checkItemRemoved(List<T> a, List<T> b, BiFunction<T, T, Boolean> areSame) {
        if (a.size() != b.size() + 1) {
            return -1;
        }
        int i;
        for (i = 0; i < b.size(); i++) {
            if (!areSame.apply(a.get(i), b.get(i))) {
                break;
            }
        }
        int firstDifferent = i;
        for (; i < b.size(); i++) {
            if (!areSame.apply(a.get(i + 1), b.get(i))) {
                return -1;
            }
        }
        return firstDifferent;
    }

    private static boolean areSame(QueueItem a, QueueItem b) {
        return Objects.equals(a.getTitle(), b.getTitle())
                && Objects.equals(a.getArtist(), b.getArtist());
    }

    private static boolean areEqual(QueueItem a, QueueItem b) {
        return Objects.equals(a.getTitle(), b.getTitle())
                && Objects.equals(a.getArtist(), b.getArtist())
                && a.getDuration() == b.getDuration()
                && Objects.equals(a.getAlbumArtUri(), b.getAlbumArtUri())
                && a.isActive() == b.isActive();
    }

    private static boolean areSame(List<QueueItem> a, List<QueueItem> b) {
        if (a.size() != b.size()) {
            return false;
        }
        for (int i = 0; i < a.size(); i++) {
            if (!areSame(a.get(i), b.get(i))) {
                return false;
            }
        }
        return true;
    }

    private void checkForActiveChanged(List<QueueItem> oldItems) {
        if (oldItems.size() != queueItems.size()) {
            Log.w(TAG, "The two lists do not have the same size");
            return;
        }
        // Check if active item has changed
        int n = queueItems.size();
        for (int i = 0; i < n; i++) {
            if (!areEqual(oldItems.get(i), queueItems.get(i))) {
                adapter.notifyItemChanged(i);
            }
        }
    }

    @SuppressLint("NotifyDataSetChanged")
    private void notifyChanges(List<QueueItem> oldItems) {
        if (adapter != null) {
            int res = checkItemRemoved(oldItems, queueItems, QueueFragment::areSame);
            if (res == -1) {
                boolean isSame = areSame(oldItems, queueItems);
                if (!isSame) {
                    adapter.notifyDataSetChanged();
                } else {
                    checkForActiveChanged(oldItems);
                }
            } else {
                adapter.notifyItemRemoved(res);
                // check if active item has changed
                oldItems.remove(res);
                checkForActiveChanged(oldItems);
            }
        }
    }

    private void notifyQueueChanged(List<QueueItem> items) {
        List<QueueItem> oldItems = new ArrayList<>(queueItems);
        queueItems.clear();
        queueItems.addAll(items);
        // a change of the active item doesn't move items, so the dialog's index is still valid
        if (!areSame(oldItems, queueItems)) {
            dismissQueueItemDialog();
        }
        notifyChanges(oldItems);
        if (items.isEmpty()) {
            emptyText.setVisibility(View.VISIBLE);
            recyclerView.setVisibility(View.GONE);
        } else {
            emptyText.setVisibility(View.GONE);
            recyclerView.setVisibility(View.VISIBLE);
        }
    }

    @Override
    public void onDestroyView() {
        dismissQueueItemDialog();
        super.onDestroyView();
    }

}
