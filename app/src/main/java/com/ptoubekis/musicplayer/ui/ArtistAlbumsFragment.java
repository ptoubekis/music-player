package com.ptoubekis.musicplayer.ui;

import android.content.Context;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Transformations;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.RecyclerView;

import com.ptoubekis.musicplayer.R;
import com.ptoubekis.musicplayer.data.Artist;
import com.ptoubekis.musicplayer.data.Album;
import com.ptoubekis.musicplayer.viewmodels.LibraryViewModel;

import java.util.List;

/**
 * Shows the albums that contain tracks of the artist of the parent {@link ArtistFragment}.
 */
public class ArtistAlbumsFragment extends LibraryListFragment<Album> {

    private AlbumAdapter adapter;
    private LiveData<List<Album>> items;

    @Override
    protected boolean hasLibraryMenu() {
        return false;
    }

    @NonNull
    @Override
    protected RecyclerView.Adapter<?> createAdapter(@NonNull Context context) {
        adapter = new AlbumAdapter(context, false, this::openAlbum);
        return adapter;
    }

    @Override
    protected void showItems(@NonNull List<Album> items) {
        adapter.submitList(items);
    }

    @NonNull
    @Override
    protected LiveData<List<Album>> getItems(@NonNull LibraryViewModel libraryViewModel) {
        if (items == null) {
            String name = ((ArtistFragment) requireParentFragment()).getArtistName();
            items = Transformations.map(libraryViewModel.getAlbums(),
                    albums -> Artist.albumsOf(albums, name));
        }
        return items;
    }

    private void openAlbum(@NonNull Album album) {
        Bundle args = new Bundle();
        args.putLong(AlbumFragment.ALBUM_ID_KEY, album.getId());
        NavHostFragment.findNavController(this)
                .navigate(R.id.action_artistFragment_to_albumFragment, args);
    }
}
