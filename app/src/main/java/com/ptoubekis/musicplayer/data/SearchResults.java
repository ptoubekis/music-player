package com.ptoubekis.musicplayer.data;

import android.os.Parcel;
import android.os.Parcelable;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.List;

public class SearchResults implements Parcelable {

    private final String query;
    private final List<Song> libraryResults;
    private final List<PlaylistItem> playlistResults;

    public SearchResults(String query) {
        this.query = query;
        this.libraryResults = new ArrayList<>();
        this.playlistResults = new ArrayList<>();
    }

    protected SearchResults(Parcel in) {
        query = in.readString();
        libraryResults = in.createTypedArrayList(Song.CREATOR);
        playlistResults = in.createTypedArrayList(PlaylistItem.CREATOR);
    }

    public static final Creator<SearchResults> CREATOR = new Creator<>() {
        @Override
        public SearchResults createFromParcel(Parcel in) {
            return new SearchResults(in);
        }

        @Override
        public SearchResults[] newArray(int size) {
            return new SearchResults[size];
        }
    };

    public void addLibraryResult(Song song) {
        this.libraryResults.add(song);
    }

    public void addPlaylistResult(PlaylistItem playlistItem) {
        this.playlistResults.add(playlistItem);
    }

    public String getQuery() {
        return query;
    }

    public List<Song> getLibraryResults() {
        return libraryResults;
    }

    public List<PlaylistItem> getPlaylistResults() {
        return playlistResults;
    }

    public int size() {
        return libraryResults.size() + playlistResults.size();
    }

    @Override
    public int describeContents() {
        return 0;
    }

    @Override
    public void writeToParcel(@NonNull Parcel dest, int flags) {
        dest.writeString(query);
        dest.writeTypedList(libraryResults);
        dest.writeTypedList(playlistResults);
    }
}
