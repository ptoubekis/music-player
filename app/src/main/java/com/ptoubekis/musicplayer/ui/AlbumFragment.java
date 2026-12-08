package com.ptoubekis.musicplayer.ui;

import android.annotation.SuppressLint;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.ptoubekis.musicplayer.R;
import com.ptoubekis.musicplayer.data.Album;
import com.ptoubekis.musicplayer.data.Song;
import com.ptoubekis.musicplayer.viewmodels.LibraryViewModel;
import com.ptoubekis.musicplayer.viewmodels.MusicViewModel;

import java.util.ArrayList;
import java.util.List;

/**
 * Shows an album of the library: a heading with its album art, its name and its artist, and the
 * list of its tracks. In landscape, the heading is on the left of the tracks.
 */
public class AlbumFragment extends Fragment {

    /**
     * Argument with the id of the album.
     */
    public static final String ALBUM_ID_KEY = "albumId";

    private final List<Song> songs = new ArrayList<>();
    private MusicViewModel musicViewModel;
    private LibraryViewModel libraryViewModel;
    private AddToPlaylistController addToPlaylist;
    private SongMenu songMenu;
    private ImageView albumArtImageView;
    private TextView albumNameText;
    private TextView artistNameText;
    private RecyclerView recyclerView;
    private TextView infoText;
    private LibraryAdapter adapter;
    private long albumId;
    // The id of the album whose art is shown in the current view, to load it once per view
    private long shownAlbumArtId = -1;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_album, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        addToPlaylist = AddToPlaylistController.attach(this);
        songMenu = new SongMenu(this, addToPlaylist);

        // Menu
        SearchMenuProvider.addTo(this, R.id.action_albumFragment_to_searchFragment);
        // Adds all the album's tracks to the queue and moves the album to the top of the library
        AddAllToQueueMenuProvider.addTo(this, () -> {
            musicViewModel.addSongsToQueue(new ArrayList<>(songs));
            musicViewModel.promoteAlbum(albumId);
        });

        albumId = requireArguments().getLong(ALBUM_ID_KEY);
        // The fragment outlives its view when it is on the back stack, so the new image view has
        // no album art yet
        shownAlbumArtId = -1;

        // The album's name is shown in the heading. The destination's empty label leaves the
        // main fragment's toolbar without a title.

        // UI components
        albumArtImageView = view.findViewById(R.id.image_album);
        albumNameText = view.findViewById(R.id.text_album_name);
        artistNameText = view.findViewById(R.id.text_artist_name);
        recyclerView = view.findViewById(R.id.recycler_view);
        infoText = view.findViewById(R.id.text_info);

        // Data
        musicViewModel = new ViewModelProvider(requireActivity(), MusicViewModel.FACTORY).get(MusicViewModel.class);
        libraryViewModel = new ViewModelProvider(requireActivity(), LibraryViewModel.FACTORY).get(LibraryViewModel.class);

        // Recycler View & Adapter
        recyclerView.setHasFixedSize(true);
        recyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        adapter = new LibraryAdapter(requireContext(), getLibraryAdapterCallbacks());
        recyclerView.setAdapter(adapter);

        libraryViewModel.getAlbums().observe(getViewLifecycleOwner(), this::showAlbum);
    }

    private void showAlbum(@Nullable List<Album> albums) {
        Album album = null;
        if (albums != null) {
            for (Album a : albums) {
                if (a.getId() == albumId) {
                    album = a;
                    break;
                }
            }
        }
        if (album == null) {
            // Not loaded yet (the repository starts with an empty list), or no longer in the
            // library
            infoText.setText(albums == null || albums.isEmpty() ? R.string.library_not_loaded
                    : R.string.album_not_found);
            infoText.setVisibility(View.VISIBLE);
            recyclerView.setVisibility(View.GONE);
            setSongs(new ArrayList<>());
            return;
        }

        // Heading
        String name = album.getName();
        albumNameText.setText(name == null || name.isBlank() ? getString(R.string.untitled)
                : name);
        String artist = album.getArtist();
        artistNameText.setText(artist == null || artist.isBlank() ? getString(R.string.unknown)
                : artist);
        if (shownAlbumArtId != album.getId()) {
            shownAlbumArtId = album.getId();
            AlbumArt.load(albumArtImageView, album.getId());
        }

        // Tracks
        infoText.setText(null);
        infoText.setVisibility(View.GONE);
        recyclerView.setVisibility(View.VISIBLE);
        setSongs(album.getSongList());
    }

    @SuppressLint("NotifyDataSetChanged")
    private void setSongs(@NonNull List<Song> newSongs) {
        if (!newSongs.equals(songs)) {
            songs.clear();
            songs.addAll(newSongs);
            adapter.notifyDataSetChanged();
        }
    }

    private LibraryAdapter.Callbacks getLibraryAdapterCallbacks() {
        return new LibraryAdapter.Callbacks() {
            @Override
            public int getItemsCount() {
                return songs.size();
            }

            @Override
            public Song getItemAt(int index) {
                return songs.get(index);
            }

            @Override
            public void onItemClick(int index, boolean isLongClick) {
                songMenu.show(songs.get(index));
            }
        };
    }
}
