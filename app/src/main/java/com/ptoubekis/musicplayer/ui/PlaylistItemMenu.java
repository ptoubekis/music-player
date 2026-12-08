package com.ptoubekis.musicplayer.ui;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;

import androidx.annotation.IdRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.ptoubekis.musicplayer.R;
import com.ptoubekis.musicplayer.YoutubeQueryBuilder;
import com.ptoubekis.musicplayer.data.PlaylistItem;
import com.ptoubekis.musicplayer.viewmodels.MusicViewModel;

import java.net.MalformedURLException;
import java.net.URISyntaxException;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

/**
 * The dialog with the actions available for a playlist item, and the handling of these actions.
 * It must be created when the fragment is attached to its activity. The dialog is dismissed with
 * the view it was shown from, so it never outlives it.
 */
public final class PlaylistItemMenu {

    private static final int NO_ACTION = 0;

    private record Option(@StringRes int label, Runnable action) {
    }

    private final Fragment fragment;
    private final AddToPlaylistController addToPlaylist;
    @IdRes
    private final int showInPlaylistActionId;
    private final MusicViewModel musicViewModel;
    private boolean editOptionShown = true;
    @Nullable
    private AlertDialog dialog;
    // Dismisses the dialog when the view it was shown from is destroyed
    private final DefaultLifecycleObserver viewObserver = new DefaultLifecycleObserver() {
        @Override
        public void onDestroy(@NonNull LifecycleOwner owner) {
            dismissDialog();
        }
    };
    @Nullable
    private Lifecycle observedLifecycle;

    /**
     * Creates a menu without the option to show an item in its playlist.
     *
     * @param addToPlaylist handles the option to add an item to a playlist
     */
    public PlaylistItemMenu(@NonNull Fragment fragment,
                            @NonNull AddToPlaylistController addToPlaylist) {
        this(fragment, addToPlaylist, NO_ACTION);
    }

    /**
     * @param addToPlaylist          handles the option to add an item to a playlist
     * @param showInPlaylistActionId the navigation action from the fragment's destination to
     *                               {@link PlaylistViewerFragment}
     */
    public PlaylistItemMenu(@NonNull Fragment fragment,
                            @NonNull AddToPlaylistController addToPlaylist,
                            @IdRes int showInPlaylistActionId) {
        this.fragment = fragment;
        this.addToPlaylist = addToPlaylist;
        this.showInPlaylistActionId = showInPlaylistActionId;
        this.musicViewModel =
                new ViewModelProvider(fragment.requireActivity(), MusicViewModel.FACTORY).get(MusicViewModel.class);
        // Set on every creation, so that a details dialog restored after a configuration change
        // reaches the new menu
        PlaylistItemDetailsDialog.setOnEditListener(fragment, this::edit);
    }

    /**
     * Sets whether the dialog has the option to edit an item, for a fragment that offers it
     * elsewhere, see {@link #edit}. Shown by default.
     */
    public void setEditOptionShown(boolean shown) {
        editOptionShown = shown;
    }

    /**
     * Whether {@link #edit} can be applied to the item, i.e. it is an external item.
     */
    public static boolean canEdit(@NonNull PlaylistItem item) {
        return item.getType() == PlaylistItem.TYPE_EXTERNAL;
    }

    /**
     * Shows the dialog for {@code item}. Must be called while the fragment has a view.
     */
    public void show(@NonNull PlaylistItem item) {
        // ignore repeated clicks while the dialog is already shown
        if (dialog != null && dialog.isShowing()) {
            return;
        }
        Context context = fragment.requireContext();
        List<Option> options = item.getType() == PlaylistItem.TYPE_LOCAL
                ? getLocalOptions(item) : getExternalOptions(item);
        if (showInPlaylistActionId != NO_ACTION) {
            options.add(new Option(R.string.show_in_playlist, () -> showInPlaylist(item)));
        }
        options.add(new Option(R.string.details, () -> showDetails(item)));
        String[] labels = new String[options.size()];
        for (int i = 0; i < labels.length; i++) {
            labels[i] = context.getString(options.get(i).label());
        }
        dialog = new MaterialAlertDialogBuilder(context)
                .setCancelable(true)
                .setTitle(item.getTitle())
                .setNegativeButton(R.string.cancel, null)
                .setItems(labels, (d, which) -> options.get(which).action().run())
                .setOnDismissListener(d -> {
                    if (dialog == d) {
                        dialog = null;
                        stopObservingView();
                    }
                })
                .show();
        stopObservingView();
        observedLifecycle = fragment.getViewLifecycleOwner().getLifecycle();
        observedLifecycle.addObserver(viewObserver);
    }

    private void dismissDialog() {
        stopObservingView();
        if (dialog != null) {
            AlertDialog shown = dialog;
            dialog = null;
            shown.dismiss();
        }
    }

    private void stopObservingView() {
        if (observedLifecycle != null) {
            observedLifecycle.removeObserver(viewObserver);
            observedLifecycle = null;
        }
    }

    @NonNull
    private List<Option> getLocalOptions(@NonNull PlaylistItem item) {
        List<Option> options = new ArrayList<>();
        if (item.hasUri()) {
            options.add(new Option(R.string.add_to_queue, () -> musicViewModel.addToQueue(item)));
            if (musicViewModel.isAddNextAvailable()) {
                options.add(new Option(R.string.add_next, () -> musicViewModel.addNext(item)));
            }
        }
        options.add(new Option(R.string.add_to_playlist, () -> addToPlaylist(item)));
        return options;
    }

    @NonNull
    private List<Option> getExternalOptions(@NonNull PlaylistItem item) {
        List<Option> options = new ArrayList<>();
        options.add(new Option(R.string.add_to_playlist, () -> addToPlaylist(item)));
        String url = item.getUrl();
        if (url != null && !url.isEmpty()) {
            options.add(new Option(R.string.open_url, () -> openUrl(url)));
        }
        options.add(new Option(R.string.search_in_youtube, () -> searchInYoutube(item)));
        if (editOptionShown) {
            options.add(new Option(R.string.edit, () -> edit(item)));
        }
        return options;
    }

    private void addToPlaylist(@NonNull PlaylistItem item) {
        addToPlaylist.addItem(item);
    }

    private void openUrl(@NonNull String url) {
        Context context = fragment.requireContext();
        try {
            // Validate url
            new URL(url).toURI();
            // Launch intent
            try {
                context.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
            } catch (ActivityNotFoundException e) {
                Toast.makeText(context, R.string.no_app_to_open_url, Toast.LENGTH_LONG).show();
            }
        } catch (MalformedURLException | URISyntaxException e) {
            Toast.makeText(context, R.string.invalid_url, Toast.LENGTH_LONG).show();
        }
    }

    private void searchInYoutube(@NonNull PlaylistItem item) {
        String queryUrl = YoutubeQueryBuilder.getQueryUrlFromPlaylistItem(item);
        Context context = fragment.requireContext();
        try {
            context.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(queryUrl)));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(context, R.string.no_app_to_open_url, Toast.LENGTH_LONG).show();
        }
    }

    /**
     * Opens the form to edit the item, which must be editable, see {@link #canEdit}.
     */
    public void edit(@NonNull PlaylistItem item) {
        Bundle args = new Bundle();
        args.putLong(ExternalItemFormFragment.PLAYLIST_ID_KEY, item.getPlaylistId());
        args.putParcelable(ExternalItemFormFragment.INITIAL_DATA_KEY, item);
        OuterNavigation.getOuterNavController(fragment).navigate(
                R.id.action_mainFragment_to_externalItemFormFragment, args);
    }

    private void showDetails(@NonNull PlaylistItem item) {
        // The dialog shows its edit button only for external items, which are the editable ones.
        // Its presses reach edit() through the listener set in the constructor.
        PlaylistItemDetailsDialog.show(fragment, item, true);
    }

    private void showInPlaylist(@NonNull PlaylistItem item) {
        long playlistId = item.getPlaylistId();
        if (playlistId == PlaylistItem.PLAYLIST_ID_NONE) {
            return;
        }
        Bundle args = new Bundle();
        args.putLong(PlaylistViewerFragment.ARG_PLAYLIST_ID, playlistId);
        args.putLong(PlaylistViewerFragment.ARG_HIGHLIGHT_ITEM_ID, item.getId());
        NavHostFragment.findNavController(fragment).navigate(showInPlaylistActionId, args);
    }
}
