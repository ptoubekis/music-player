package com.ptoubekis.musicplayer.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.ptoubekis.musicplayer.R;
import com.ptoubekis.musicplayer.data.Album;

import java.util.Objects;

/**
 * Shows the albums of the library, each with its album art, its name, its artist and its number
 * of tracks.
 */
public class AlbumAdapter extends ListAdapter<Album, AlbumAdapter.ViewHolder> {

    /** Listener of the clicks on the albums. */
    public interface OnAlbumClickListener {
        void onAlbumClick(@NonNull Album album);
    }

    // Album has no equals(), and a refresh creates new Album objects, so the albums are compared
    // by their id and the fields that are shown.
    private static final DiffUtil.ItemCallback<Album> DIFF_CALLBACK = new DiffUtil.ItemCallback<>() {
        @Override
        public boolean areItemsTheSame(@NonNull Album oldItem, @NonNull Album newItem) {
            return oldItem.getId() == newItem.getId();
        }

        @Override
        public boolean areContentsTheSame(@NonNull Album oldItem, @NonNull Album newItem) {
            return Objects.equals(oldItem.getName(), newItem.getName())
                    && Objects.equals(oldItem.getArtist(), newItem.getArtist())
                    && oldItem.getSongList().size() == newItem.getSongList().size();
        }
    };

    private final Context context;
    private final String untitledText;
    private final String unknownText;
    private final boolean showArtist;
    private final OnAlbumClickListener listener;

    public AlbumAdapter(@NonNull Context context, @NonNull OnAlbumClickListener listener) {
        this(context, true, listener);
    }

    /**
     * @param showArtist whether the subtitle of each album shows its artist before its number of
     *                   tracks
     */
    public AlbumAdapter(@NonNull Context context, boolean showArtist,
                        @NonNull OnAlbumClickListener listener) {
        super(DIFF_CALLBACK);
        this.listener = listener;
        this.context = context;
        this.untitledText = context.getString(R.string.untitled);
        this.unknownText = context.getString(R.string.unknown);
        this.showArtist = showArtist;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_album, parent, false);
        ViewHolder holder = new ViewHolder(v);
        v.setOnClickListener(view -> {
            int position = holder.getBindingAdapterPosition();
            if (position != RecyclerView.NO_POSITION) {
                listener.onAlbumClick(getItem(position));
            }
        });
        return holder;
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Album album = getItem(position);
        String name = album.getName();
        holder.textViewTitle.setText(name == null || name.isBlank() ? untitledText : name);
        int count = album.getSongList().size();
        String tracks = context.getResources().getQuantityString(R.plurals.count_tracks, count,
                count);
        if (showArtist) {
            String artist = album.getArtist();
            holder.textViewSubtitle.setText(context.getString(R.string.album_subtitle,
                    artist == null || artist.isBlank() ? unknownText : artist, tracks));
        } else {
            holder.textViewSubtitle.setText(tracks);
        }

        // Load album art
        AlbumArt.load(holder.albumArtImageView, album.getId());
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        public final ImageView albumArtImageView;
        public final TextView textViewTitle;
        public final TextView textViewSubtitle;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            albumArtImageView = itemView.findViewById(R.id.image_album);
            textViewTitle = itemView.findViewById(R.id.text_title);
            textViewSubtitle = itemView.findViewById(R.id.text_subtitle);
        }
    }
}
