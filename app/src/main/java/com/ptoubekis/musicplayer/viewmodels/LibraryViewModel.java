package com.ptoubekis.musicplayer.viewmodels;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import androidx.lifecycle.viewmodel.CreationExtras;

import com.ptoubekis.musicplayer.AppContainer;
import com.ptoubekis.musicplayer.data.Album;
import com.ptoubekis.musicplayer.data.Artist;
import com.ptoubekis.musicplayer.data.Event;
import com.ptoubekis.musicplayer.data.PlaylistItem;
import com.ptoubekis.musicplayer.repositories.LibraryRepository;

import java.util.List;

public class LibraryViewModel extends ViewModel {

    public static final ViewModelProvider.Factory FACTORY = new ViewModelProvider.Factory() {
        @NonNull
        @Override
        @SuppressWarnings("unchecked")
        public <T extends ViewModel> T create(@NonNull Class<T> modelClass,
                                              @NonNull CreationExtras extras) {
            AppContainer container = ViewModelExtras.getAppContainer(extras);
            return (T) new LibraryViewModel(container.getLibraryRepository());
        }
    };

    private final LibraryRepository libraryRepository;
    private final LiveData<List<Album>> albums;
    private final LiveData<List<Artist>> artists;
    private final MutableLiveData<Boolean> permissionGranted = new MutableLiveData<>();
    private final MutableLiveData<Event<LibraryAction>> libraryAction = new MutableLiveData<>();

    public LibraryViewModel(@NonNull LibraryRepository libraryRepository) {
        this.libraryRepository = libraryRepository;
        albums = LiveDataUtils.mirrorAsLiveData(this, libraryRepository.getAlbums());
        artists = Transformations.map(albums, Artist::groupArtists);
    }

    public LiveData<List<Album>> getAlbums() {
        return albums;
    }

    /** The artists of the library's tracks, derived from the albums. */
    public LiveData<List<Artist>> getArtists() {
        return artists;
    }

    /**
     * Reads the albums from the device's media store in the background. Does not request the
     * permission to read them.
     */
    public void refresh() {
        libraryRepository.refresh();
    }

    public LiveData<Boolean> getPermissionGranted() {
        return permissionGranted;
    }

    public void setPermissionGranted(boolean granted) {
        Boolean currentValue = permissionGranted.getValue();
        if (currentValue == null || currentValue != granted) {
            permissionGranted.setValue(granted);
        }
    }

    public LiveData<Event<LibraryAction>> getLibraryAction() {
        return libraryAction;
    }

    public void performAction(LibraryAction action) {
        libraryAction.setValue(new Event<>(action));
    }

    @NonNull
    public List<PlaylistItem> fillSongInfoForPlaylistItems(List<PlaylistItem> playlistItemsList) {
        return libraryRepository.fillSongInfo(playlistItemsList);
    }
}
