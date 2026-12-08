package com.ptoubekis.musicplayer.ui;

import android.content.Context;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.RecyclerView;

import com.ptoubekis.musicplayer.R;
import com.ptoubekis.musicplayer.data.Album;
import com.ptoubekis.musicplayer.viewmodels.LibraryViewModel;

import java.util.List;

/**
 * Shows the albums of the library, most recently played first. Clicking an album opens its page.
 */
public class AlbumsFragment extends LibraryListFragment<Album> {

    private AlbumAdapter adapter;

    @NonNull
    @Override
    protected RecyclerView.Adapter<?> createAdapter(@NonNull Context context) {
        adapter = new AlbumAdapter(context, this::openAlbum);
        return adapter;
    }

    @Override
    protected void showItems(@NonNull List<Album> items) {
        adapter.submitList(items);
    }

    @NonNull
    @Override
    protected LiveData<List<Album>> getItems(@NonNull LibraryViewModel libraryViewModel) {
        return libraryViewModel.getAlbums();
    }

    private void openAlbum(@NonNull Album album) {
        Bundle args = new Bundle();
        args.putLong(AlbumFragment.ALBUM_ID_KEY, album.getId());
        NavHostFragment.findNavController(this)
                .navigate(R.id.action_libraryFragment_to_albumFragment, args);
    }
}
