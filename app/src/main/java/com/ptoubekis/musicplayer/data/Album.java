package com.ptoubekis.musicplayer.data;

import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Objects;

public class Album {

    private final long id;
    private final String artist;
    private final String name;
    private final ArrayList<Song> songs;

    public Album(long id, String artist, String name) {
        this.id = id;
        this.artist = artist;
        this.name = name;
        this.songs = new ArrayList<>();
    }

    public void addSong(Song s) {
        songs.add(s);
    }

    public ArrayList<Song> getSongList() {
        return songs;
    }

    public long getId() {
        return this.id;
    }

    @Nullable
    public String getName() {
        return name;
    }

    @Nullable
    public String getArtist() {
        return artist;
    }

    /** Max dimension (px) of bitmaps returned by {@link #getBitmapFromUri}. */
    private static final int MAX_BITMAP_SIZE = 512;

    /**
     * Synchronously decodes the image at {@code uri}, downsampled so that neither dimension is
     * much larger than {@link #MAX_BITMAP_SIZE}. Must not be called on the main thread; UI code
     * should use {@code com.ptoubekis.musicplayer.ui.AlbumArt} instead.
     */
    @Nullable
    public static Bitmap getBitmapFromUri(Context context, Uri uri) {
        ContentResolver resolver = context.getContentResolver();
        try {
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            try (InputStream in = resolver.openInputStream(uri)) {
                BitmapFactory.decodeStream(in, null, options);
            }
            if (options.outWidth <= 0 || options.outHeight <= 0) {
                return null;
            }
            int sampleSize = 1;
            while (Math.max(options.outWidth, options.outHeight) / (sampleSize * 2) >= MAX_BITMAP_SIZE) {
                sampleSize *= 2;
            }
            options = new BitmapFactory.Options();
            options.inSampleSize = sampleSize;
            try (InputStream in = resolver.openInputStream(uri)) {
                return BitmapFactory.decodeStream(in, null, options);
            }
        } catch (IOException | SecurityException e) {
            return null;
        }
    }

    public static Uri getAlbumArtUri(long albumId) {
        if (albumId <= 0) return null;
        Uri sArtworkUri = Uri.parse("content://media/external/audio/albumart");
        return ContentUris.withAppendedId(sArtworkUri, albumId);
    }

    public boolean equalsAlbum(Album a) {
        return Objects.equals(getArtist(), a.getArtist()) && Objects.equals(getName(), a.getName());
    }

    @NonNull
    @Override
    public String toString() {
        String nameStr = getName() == null ? "?" : getName();
        if (getArtist() == null) {
            return nameStr;
        }
        return getArtist() + " - " + nameStr;
    }
}
