package com.ptoubekis.musicplayer.ui;

import android.content.Context;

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
import com.ptoubekis.musicplayer.data.Song;
import com.ptoubekis.musicplayer.viewmodels.MusicViewModel;

import java.util.ArrayList;
import java.util.List;

/**
 * The dialog with the actions available for a song, and the handling of these actions.
 * <p>
 * Create it once per view, in {@code onViewCreated}. The dialog is dismissed with the view, so it
 * never outlives it.
 */
public final class SongMenu implements DefaultLifecycleObserver {

    private record Option(@StringRes int label, Runnable action) {
    }

    private final Fragment fragment;
    private final AddToPlaylistController addToPlaylist;
    private final MusicViewModel musicViewModel;
    @Nullable
    private AlertDialog dialog;

    /**
     * @param addToPlaylist handles the option to add a song to a playlist
     */
    public SongMenu(@NonNull Fragment fragment, @NonNull AddToPlaylistController addToPlaylist) {
        this.fragment = fragment;
        this.addToPlaylist = addToPlaylist;
        musicViewModel = new ViewModelProvider(fragment.requireActivity(), MusicViewModel.FACTORY)
                .get(MusicViewModel.class);
        fragment.getViewLifecycleOwner().getLifecycle().addObserver(this);
    }

    public void show(@NonNull Song song) {
        // ignore repeated clicks while the dialog is already shown
        if (dialog != null && dialog.isShowing()) {
            return;
        }
        Context context = fragment.requireContext();
        List<Option> options = new ArrayList<>();
        options.add(new Option(R.string.add_to_queue, () -> musicViewModel.addToQueue(song)));
        if (musicViewModel.isAddNextAvailable()) {
            options.add(new Option(R.string.add_next, () -> musicViewModel.addNext(song)));
        }
        options.add(new Option(R.string.add_to_playlist, () -> addToPlaylist.addSong(song)));
        // The details are read from the library, so they need the track's media id
        if (song.getMediaId() != Song.MEDIA_ID_UNKNOWN) {
            options.add(new Option(R.string.details,
                    () -> TrackDetailsFragment.open(fragment, song.getMediaId())));
        }
        String[] labels = new String[options.size()];
        for (int i = 0; i < labels.length; i++) {
            labels[i] = context.getString(options.get(i).label());
        }
        dialog = new MaterialAlertDialogBuilder(context)
                .setTitle(song.getTitle())
                .setNegativeButton(R.string.cancel, null)
                .setItems(labels, (d, which) -> options.get(which).action().run())
                .setOnDismissListener(d -> {
                    if (dialog == d) {
                        dialog = null;
                    }
                })
                .show();
    }

    @Override
    public void onDestroy(@NonNull LifecycleOwner owner) {
        if (dialog != null) {
            dialog.dismiss();
            dialog = null;
        }
    }
}
