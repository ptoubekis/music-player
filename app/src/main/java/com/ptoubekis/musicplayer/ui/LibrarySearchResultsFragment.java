package com.ptoubekis.musicplayer.ui;

import android.annotation.SuppressLint;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;

import com.ptoubekis.musicplayer.R;
import com.ptoubekis.musicplayer.data.Song;
import com.ptoubekis.musicplayer.viewmodels.MusicViewModel;

public class LibrarySearchResultsFragment extends BaseSearchResultsFragment {

    private MusicViewModel musicViewModel;
    private AddToPlaylistController addToPlaylist;
    private SongMenu songMenu;

    public static LibrarySearchResultsFragment newInstance() {
        return new LibrarySearchResultsFragment();
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        musicViewModel = new ViewModelProvider(requireActivity(), MusicViewModel.FACTORY).get(MusicViewModel.class);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        addToPlaylist = AddToPlaylistController.attach(this);
        songMenu = new SongMenu(this, addToPlaylist);
        AddAllToQueueMenuProvider.addTo(this, () -> {
            if (results != null) {
                musicViewModel.addSongsToQueue(results.getLibraryResults());
            }
        });
    }

    @Override
    protected void setupAdapter() {
        SongAdapter adapter = new SongAdapter(getContext(), getSongAdapterCallbacks());
        recyclerView.setAdapter(adapter);
    }

    @Override
    @SuppressLint("NotifyDataSetChanged")
    protected void updateAdapter() {
        SongAdapter adapter = (SongAdapter) recyclerView.getAdapter();
        if (adapter != null) {
            adapter.notifyDataSetChanged();
        }
    }

    @Override
    protected int getActionBarTitleResId() {
        return R.string.library;
    }

    @NonNull
    private SongAdapter.Callbacks getSongAdapterCallbacks() {
        return new SongAdapter.Callbacks() {
            @Override
            public int getItemsCount() {
                return results == null ? 0 : results.getLibraryResults().size();
            }

            @Override
            public Song getItemAt(int index) {
                return results.getLibraryResults().get(index);
            }

            @Override
            public void onItemClick(int index) {
                songMenu.show(getItemAt(index));
            }
        };
    }

}
