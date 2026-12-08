package com.ptoubekis.musicplayer.ui;

import android.annotation.SuppressLint;
import android.content.Context;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.MenuProvider;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.DividerItemDecoration;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.snackbar.Snackbar;
import com.ptoubekis.musicplayer.R;
import com.ptoubekis.musicplayer.data.PlaylistItem;
import com.ptoubekis.musicplayer.viewmodels.MusicViewModel;

import java.util.Collections;
import java.util.Map;

public class PlaylistSearchResultsFragment extends BaseSearchResultsFragment {

    private PlaylistItemMenu itemMenu;
    private Map<Long, String> playlistNames = Collections.emptyMap();

    public static PlaylistSearchResultsFragment newInstance() {
        return new PlaylistSearchResultsFragment();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        itemMenu = new PlaylistItemMenu(this, AddToPlaylistController.attach(this),
                R.id.action_playlistResultsFragment_to_playlistViewerFragment);
        // Recycler view item decoration
        Context context = requireContext();
        RecyclerView.ItemDecoration itemDecoration = new DividerItemDecoration(context, DividerItemDecoration.VERTICAL);
        recyclerView.addItemDecoration(itemDecoration);
        // Playlist names shown in the items
        searchViewModel.getPlaylistNames().observe(getViewLifecycleOwner(), names -> {
            playlistNames = names;
            updateAdapter();
        });
        // Handle results from external item form
        OuterNavigation.<String>observeResult(this, ExternalItemFormFragment.FORM_RESULT, message -> {
            if (!message.isEmpty()) {
                Snackbar.make(view, message, Snackbar.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    protected void setupAdapter() {
        PlaylistItemAdapter adapter = new PlaylistItemAdapter(getPlaylistAdapterCallbacks());
        recyclerView.setAdapter(adapter);
    }

    @SuppressLint("NotifyDataSetChanged")
    @Override
    protected void updateAdapter() {
        PlaylistItemAdapter adapter = (PlaylistItemAdapter) recyclerView.getAdapter();
        if (adapter != null) {
            adapter.notifyDataSetChanged();
        }
    }

    @Override
    protected int getActionBarTitleResId() {
        return R.string.playlist_items;
    }

    @Override
    protected MenuProvider getMenuProvider() {
        return new MenuProvider() {
            @Override
            public void onCreateMenu(@NonNull Menu menu, @NonNull MenuInflater menuInflater) {
                menu.clear();
                menuInflater.inflate(R.menu.menu_song_list, menu);
            }

            @Override
            public boolean onMenuItemSelected(@NonNull MenuItem item) {
                if (item.getItemId() == R.id.action_add_all_to_queue) {
                    if (results != null) {
                        new ViewModelProvider(requireActivity(), MusicViewModel.FACTORY)
                                .get(MusicViewModel.class)
                                .addPlaylistItemsToQueue(results.getPlaylistResults());
                    }
                    return true;
                }
                return false;
            }
        };
    }

    @NonNull
    private PlaylistItemAdapter.Callbacks getPlaylistAdapterCallbacks() {
        return new PlaylistItemAdapter.Callbacks() {
            @Override
            public int getItemsCount() {
                return results == null ? 0 : results.getPlaylistResults().size();
            }

            @Override
            public PlaylistItem getItemAt(int index) {
                return results.getPlaylistResults().get(index);
            }

            @Nullable
            @Override
            public String getPlaylistName(PlaylistItem item) {
                return playlistNames.get(item.getPlaylistId());
            }

            @Override
            public void onItemClick(PlaylistItem item) {
                itemMenu.show(item);
            }
        };
    }

}
