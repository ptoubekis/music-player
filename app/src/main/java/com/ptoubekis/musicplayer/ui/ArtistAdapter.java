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
import com.ptoubekis.musicplayer.data.Artist;

import java.util.Objects;

/**
 * Shows the artists of the library, each with the album art of one of its albums, its name and
 * its number of tracks.
 */
public class ArtistAdapter extends ListAdapter<Artist, ArtistAdapter.ViewHolder> {

    /** Listener of the clicks on the artists. */
    public interface OnArtistClickListener {
        void onArtistClick(@NonNull Artist artist);
    }

    private static final DiffUtil.ItemCallback<Artist> DIFF_CALLBACK = new DiffUtil.ItemCallback<>() {
        @Override
        public boolean areItemsTheSame(@NonNull Artist oldItem, @NonNull Artist newItem) {
            return Objects.equals(oldItem.getName(), newItem.getName());
        }

        @Override
        public boolean areContentsTheSame(@NonNull Artist oldItem, @NonNull Artist newItem) {
            return oldItem.equals(newItem);
        }
    };

    private final Context context;
    private final String unknownText;
    private final OnArtistClickListener listener;

    public ArtistAdapter(@NonNull Context context, @NonNull OnArtistClickListener listener) {
        super(DIFF_CALLBACK);
        this.context = context;
        this.unknownText = context.getString(R.string.unknown);
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_artist, parent, false);
        ViewHolder holder = new ViewHolder(v);
        v.setOnClickListener(view -> {
            int position = holder.getBindingAdapterPosition();
            if (position != RecyclerView.NO_POSITION) {
                listener.onArtistClick(getItem(position));
            }
        });
        return holder;
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Artist artist = getItem(position);
        String name = artist.getName();
        holder.textViewTitle.setText(name == null ? unknownText : name);
        int count = artist.getTrackCount();
        holder.textViewSubtitle.setText(
                context.getResources().getQuantityString(R.plurals.count_tracks, count, count));

        // Load album art
        AlbumArt.load(holder.albumArtImageView, artist.getAlbumArtAlbumId());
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
