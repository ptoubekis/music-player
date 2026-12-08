package com.ptoubekis.musicplayer.ui;

import android.content.Context;
import android.content.DialogInterface;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.ptoubekis.musicplayer.R;
import com.ptoubekis.musicplayer.UiText;
import com.ptoubekis.musicplayer.data.PlaylistInfo;
import com.ptoubekis.musicplayer.data.PlaylistItem;
import com.ptoubekis.musicplayer.data.PlaylistItemsMove;
import com.ptoubekis.musicplayer.data.QueueItem;
import com.ptoubekis.musicplayer.data.Song;
import com.ptoubekis.musicplayer.viewmodels.AddToPlaylistEvent;
import com.ptoubekis.musicplayer.viewmodels.AddToPlaylistState;
import com.ptoubekis.musicplayer.viewmodels.AddToPlaylistViewModel;
import com.ptoubekis.musicplayer.viewmodels.CreatePlaylistFormState;

import java.util.List;

/**
 * Shows the "add to playlist" dialogs of a fragment, following the state of its
 * {@link AddToPlaylistViewModel}, and reports the results in toasts. The same dialogs are used to
 * move items to another playlist, see {@link #moveItems}.
 * <p>
 * Attach it once per view, in {@code onViewCreated}. The dialogs are dismissed with the view and
 * shown again for the new view, so the flow survives configuration changes.
 */
public final class AddToPlaylistController implements DefaultLifecycleObserver {

    public interface MoveListener {
        /**
         * Called when items have been moved, instead of reporting it in a toast.
         */
        void onItemsMoved(@NonNull PlaylistItemsMove move, @NonNull UiText message);
    }

    private final Fragment fragment;
    private final AddToPlaylistViewModel viewModel;

    @Nullable
    private MoveListener moveListener;
    @Nullable
    private AlertDialog selectionDialog;
    @Nullable
    private PlaylistNameDialog nameDialog;

    private AddToPlaylistController(@NonNull Fragment fragment) {
        this.fragment = fragment;
        viewModel = new ViewModelProvider(fragment, AddToPlaylistViewModel.FACTORY)
                .get(AddToPlaylistViewModel.class);
        LifecycleOwner owner = fragment.getViewLifecycleOwner();
        owner.getLifecycle().addObserver(this);
        viewModel.getState().observe(owner, this::render);
        viewModel.getEvents().observe(owner, event -> {
            AddToPlaylistEvent content = event.getContentIfNotHandled();
            if (content != null) {
                showResult(content);
            }
        });
    }

    /**
     * Attaches a controller to the current view of {@code fragment}.
     */
    @NonNull
    public static AddToPlaylistController attach(@NonNull Fragment fragment) {
        return new AddToPlaylistController(fragment);
    }

    public void addSong(@NonNull Song song) {
        viewModel.addSong(song);
    }

    public void addItem(@NonNull PlaylistItem item) {
        viewModel.addItem(item);
    }

    public void addQueueItem(@NonNull QueueItem queueItem) {
        viewModel.addQueueItem(queueItem);
    }

    /**
     * Moves items to a playlist that the user selects or creates.
     */
    public void moveItems(@NonNull PlaylistItemsMove move) {
        viewModel.moveItems(move);
    }

    /**
     * Whether items are being moved, after the user has selected or named the playlist.
     */
    public boolean isMoving() {
        return viewModel.isMoving();
    }

    /**
     * To be set when the controller is attached, so that the result of a move that ends while the
     * view is recreated is not missed.
     */
    public void setMoveListener(@Nullable MoveListener moveListener) {
        this.moveListener = moveListener;
    }

    @Override
    public void onDestroy(@NonNull LifecycleOwner owner) {
        // The view is going away; keep the flow so the next view shows the dialogs again
        dismissSelectionDialog();
        dismissNameDialog();
    }

    private void render(@NonNull AddToPlaylistState state) {
        if (state instanceof AddToPlaylistState.PendingSelection pendingSelection) {
            dismissNameDialog();
            showSelectionDialog(pendingSelection.getPlaylists(), pendingSelection.isMove()
                    ? R.string.move_to_playlist : R.string.add_to_playlist);
        } else if (state instanceof AddToPlaylistState.PendingNewName) {
            dismissSelectionDialog();
            showNameDialog(((AddToPlaylistState.PendingNewName) state).getFormState(), false);
        } else if (state instanceof AddToPlaylistState.Creating) {
            dismissSelectionDialog();
            showNameDialog(((AddToPlaylistState.Creating) state).getFormState(), true);
        } else {
            // Idle, loading the playlists, or adding to a selected playlist
            dismissSelectionDialog();
            dismissNameDialog();
        }
    }

    private void showSelectionDialog(@NonNull List<PlaylistInfo> playlists,
                                     @StringRes int title) {
        if (selectionDialog != null) {
            return;
        }
        Context context = fragment.requireContext();
        int size = playlists.size();
        String[] names = new String[size + 1];
        for (int i = 0; i < size; i++) {
            names[i] = playlists.get(i).getName();
        }
        names[size] = context.getString(R.string.create_new_playlist);
        AlertDialog dialog = new MaterialAlertDialogBuilder(context)
                .setTitle(title)
                .setItems(names, (d, which) -> {
                    // Picking an item dismisses the dialog, which must not cancel the flow
                    selectionDialog = null;
                    if (which < size) {
                        viewModel.selectPlaylist(playlists.get(which));
                    } else {
                        viewModel.chooseNewPlaylist();
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .create();
        dialog.setOnDismissListener(d -> {
            if (selectionDialog == d) {
                selectionDialog = null;
                viewModel.cancel();
            }
        });
        selectionDialog = dialog;
        dialog.show();
    }

    private void showNameDialog(@NonNull CreatePlaylistFormState formState, boolean inProgress) {
        Context context = fragment.requireContext();
        if (nameDialog == null) {
            PlaylistNameDialog dialog = new PlaylistNameDialogBuilder(context)
                    .setTitle(R.string.create_playlist)
                    .setPositiveButtonTextId(R.string.create)
                    .setDefaultText(formState.getName())
                    .setCallbacks(new PlaylistNameDialog.Callbacks() {
                        @Override
                        public void onPositiveButtonClicked(@NonNull PlaylistNameDialog dialog,
                                                            @NonNull String name) {
                            viewModel.submitNewPlaylist();
                        }

                        @Override
                        public void onTextChanged(@NonNull PlaylistNameDialog dialog,
                                                  @NonNull String name) {
                            viewModel.onNameChanged(name);
                        }
                    })
                    .build();
            dialog.setOnDismissListener(d -> {
                if (nameDialog == d) {
                    nameDialog = null;
                    viewModel.cancel();
                }
            });
            nameDialog = dialog;
            dialog.show();
        }
        nameDialog.setPositiveButtonEnabled(!inProgress);
        nameDialog.setNameError(asString(formState.getNameError(), context));
        nameDialog.setFormError(asString(formState.getFormError(), context));
    }

    /**
     * Dismisses the selection dialog without cancelling the flow.
     */
    private void dismissSelectionDialog() {
        DialogInterface dialog = selectionDialog;
        selectionDialog = null;
        if (dialog != null) {
            dialog.dismiss();
        }
    }

    /**
     * Dismisses the name dialog without cancelling the flow.
     */
    private void dismissNameDialog() {
        DialogInterface dialog = nameDialog;
        nameDialog = null;
        if (dialog != null) {
            dialog.dismiss();
        }
    }

    private void showResult(@NonNull AddToPlaylistEvent event) {
        UiText message = event.getMessage();
        if (event instanceof AddToPlaylistEvent.Moved moved && moveListener != null) {
            moveListener.onItemsMoved(moved.getMove(), message);
            return;
        }
        Context context = fragment.getContext();
        if (context != null) {
            Toast.makeText(context, message.asString(context), Toast.LENGTH_LONG).show();
        }
    }

    @Nullable
    private static String asString(@Nullable UiText text, @NonNull Context context) {
        return text != null ? text.asString(context) : null;
    }
}
