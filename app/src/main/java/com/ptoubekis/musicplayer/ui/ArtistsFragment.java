package com.ptoubekis.musicplayer.ui;

import android.content.Context;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.RecyclerView;

import com.ptoubekis.musicplayer.R;
import com.ptoubekis.musicplayer.data.Artist;
import com.ptoubekis.musicplayer.viewmodels.LibraryViewModel;

import java.util.List;

/**
 * Shows the artists of the library's tracks. Clicking an artist opens its page.
 */
public class ArtistsFragment extends LibraryListFragment<Artist> {

    private ArtistAdapter adapter;

    @NonNull
    @Override
    protected RecyclerView.Adapter<?> createAdapter(@NonNull Context context) {
        adapter = new ArtistAdapter(context, this::openArtist);
        return adapter;
    }

    @Override
    protected void showItems(@NonNull List<Artist> items) {
        adapter.submitList(items);
    }

    @NonNull
    @Override
    protected LiveData<List<Artist>> getItems(@NonNull LibraryViewModel libraryViewModel) {
        return libraryViewModel.getArtists();
    }

    private void openArtist(@NonNull Artist artist) {
        Bundle args = new Bundle();
        args.putString(ArtistFragment.ARTIST_NAME_KEY, artist.getName());
        NavHostFragment.findNavController(this)
                .navigate(R.id.action_libraryFragment_to_artistFragment, args);
    }
}
