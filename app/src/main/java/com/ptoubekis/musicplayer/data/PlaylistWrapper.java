package com.ptoubekis.musicplayer.data;

import java.util.ArrayList;
import java.util.List;

public class PlaylistWrapper {

    private final List<PlaylistInfo> playlists;
    private final List<List<PlaylistItem>> items;

    public PlaylistWrapper() {
        this.playlists = new ArrayList<>();
        items = new ArrayList<>();
    }

    public List<PlaylistInfo> getPlaylistNames() {
        return playlists;
    }

    public PlaylistInfo getPlaylistAt(int index) {
        return playlists.get(index);
    }

    public List<PlaylistItem> getItemsOfPlaylist(int index) {
        return items.get(index);
    }

    public int getPlaylistsCount() {
        return playlists.size();
    }

    public boolean isEmpty() {
        return playlists.isEmpty();
    }

    public void add(PlaylistInfo playlist, List<PlaylistItem> playlistItems) {
        this.playlists.add(playlist);
        this.items.add(playlistItems);
    }

}