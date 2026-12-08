package com.ptoubekis.musicplayer.ui;

import android.annotation.SuppressLint;
import android.content.Context;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Transformations;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.RecyclerView;

import com.ptoubekis.musicplayer.data.Artist;
import com.ptoubekis.musicplayer.data.Song;
import com.ptoubekis.musicplayer.viewmodels.LibraryViewModel;
import com.ptoubekis.musicplayer.viewmodels.MusicViewModel;

import java.util.ArrayList;
import java.util.List;

/**
 * Shows the tracks of the artist of the parent {@link ArtistFragment}.
 */
public class ArtistTracksFragment extends LibraryListFragment<Song> {

    private final List<Song> songs = new ArrayList<>();
    private SongAdapter adapter;
    private LiveData<List<Song>> items;
    private AddToPlaylistController addToPlaylist;
    private SongMenu songMenu;

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        addToPlaylist = AddToPlaylistController.attach(this);
        songMenu = new SongMenu(this, addToPlaylist);
        super.onViewCreated(view, savedInstanceState);
        // Added after the parent's menu, which clears the menu. While its tab is not selected, the
        // fragment is not resumed, so the menu is not shown.
        MusicViewModel musicViewModel =
                new ViewModelProvider(requireActivity(), MusicViewModel.FACTORY).get(MusicViewModel.class);
        AddAllToQueueMenuProvider.addTo(this,
                () -> musicViewModel.addSongsToQueue(new ArrayList<>(songs)));
    }

    @Override
    protected boolean hasLibraryMenu() {
        return false;
    }

    @NonNull
    @Override
    protected RecyclerView.Adapter<?> createAdapter(@NonNull Context context) {
        MusicViewModel musicViewModel =
                new ViewModelProvider(requireActivity(), MusicViewModel.FACTORY).get(MusicViewModel.class);
        adapter = new SongAdapter(context, new SongAdapter.Callbacks() {
            @Override
            public int getItemsCount() {
                return songs.size();
            }

            @Override
            public Song getItemAt(int index) {
                return songs.get(index);
            }

            @Override
            public void onItemClick(int index) {
                songMenu.show(getItemAt(index));
            }
        });
        adapter.setDurationAsSubtitle(true);
        return adapter;
    }

    @SuppressLint("NotifyDataSetChanged")
    @Override
    protected void showItems(@NonNull List<Song> items) {
        if (!items.equals(songs)) {
            songs.clear();
            songs.addAll(items);
            adapter.notifyDataSetChanged();
        }
    }

    @NonNull
    @Override
    protected LiveData<List<Song>> getItems(@NonNull LibraryViewModel libraryViewModel) {
        if (items == null) {
            String name = ((ArtistFragment) requireParentFragment()).getArtistName();
            items = Transformations.map(libraryViewModel.getAlbums(),
                    albums -> Artist.songsOf(albums, name));
        }
        return items;
    }
}
