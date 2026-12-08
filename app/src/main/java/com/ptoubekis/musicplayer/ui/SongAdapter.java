package com.ptoubekis.musicplayer.ui;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.ptoubekis.musicplayer.R;
import com.ptoubekis.musicplayer.data.Song;

public class SongAdapter extends RecyclerView.Adapter<SongAdapter.ViewHolder> implements ItemTouchHelperAdapter {

    private final boolean selectionModeSupported;
    private boolean selectionMode;
    private final String untitledText;
    private final String unknownText;
    private final Callbacks callbacks;
    private boolean durationAsSubtitle;

    public SongAdapter(Context context, Callbacks callbacks) {
        this(context, false, callbacks);
    }

    public SongAdapter(Context context, boolean selectionModeSupported, Callbacks callbacks) {
        this.callbacks = callbacks;
        this.selectionMode = false;
        this.selectionModeSupported = selectionModeSupported;
        untitledText = context.getString(R.string.untitled);
        unknownText = context.getString(R.string.unknown);
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup viewGroup, int i) {
        View v = LayoutInflater.from(viewGroup.getContext())
                .inflate(R.layout.item_song, viewGroup, false);
        return new ViewHolder(v);
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public void onBindViewHolder(@NonNull final SongAdapter.ViewHolder viewHolder, int i) {
        Song song = callbacks.getItemAt(i);
        String title = song.getTitle();
        viewHolder.textViewTitle.setText(title == null || title.isBlank() ? untitledText : title);
        if (durationAsSubtitle) {
            viewHolder.textViewSubtitle.setText(Song.millisToString(song.getDuration()));
        } else {
            String artist = song.getArtist();
            viewHolder.textViewSubtitle.setText(artist == null || artist.isBlank() ? unknownText
                    : artist);
        }

        // Load album art
        AlbumArt.load(viewHolder.albumArtImageView, song.getAlbumId());

        viewHolder.setItemClickListener((view, position, isLongClick) -> {
            if (selectionMode) {
                if (!isLongClick) { // long click is used for reordering
                    callbacks.onItemSelectionFlipped(position);
                    notifyItemChanged(position);
                }
            } else {
                if (isLongClick && selectionModeSupported) {
                    callbacks.onLongClick(position);
                } else {
                    callbacks.onItemClick(position);
                }
            }
        });

        // Selection & Drag icon
        if (selectionMode) {
            viewHolder.selectionImageView.setVisibility(View.VISIBLE);
            viewHolder.selectionImageView.setSelected(callbacks.isSelected(i));
            viewHolder.dragImageView.setVisibility(View.VISIBLE);
            viewHolder.dragImageView.setOnTouchListener((v, event) -> {
                if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    callbacks.startDrag(viewHolder);
                }
                return true;
            });
        } else {
            viewHolder.selectionImageView.setVisibility(View.GONE);
            viewHolder.dragImageView.setVisibility(View.GONE);
        }
    }

    @Override
    public int getItemCount() {
        return callbacks.getItemsCount();
    }

    /**
     * Sets whether the subtitle of each song shows its duration instead of its artist. Must be
     * called before the songs are bound.
     */
    public void setDurationAsSubtitle(boolean durationAsSubtitle) {
        this.durationAsSubtitle = durationAsSubtitle;
    }

    public boolean getSelectionMode() {
        return this.selectionMode;
    }

    public void setSelectionMode(boolean selectionMode) {
        this.selectionMode = selectionMode;
    }

    @Override
    public void onItemMove(int fromPosition, int toPosition) {
        notifyItemMoved(fromPosition, toPosition);
        callbacks.onItemMove(fromPosition, toPosition);
    }

    public static class ViewHolder extends RecyclerView.ViewHolder
            implements View.OnClickListener, View.OnLongClickListener, DraggableViewHolder {
        public final ImageView selectionImageView;
        public final ImageView albumArtImageView;
        public final ImageView dragImageView;
        public final TextView textViewTitle;
        public final TextView textViewSubtitle;
        private final Drawable defaultBackground;
        private ItemClickListener itemClickListener;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            selectionImageView = itemView.findViewById(R.id.image_selection);
            albumArtImageView = itemView.findViewById(R.id.image_album);
            dragImageView = itemView.findViewById(R.id.drag_icon);
            textViewTitle = itemView.findViewById(R.id.text_title);
            textViewSubtitle = itemView.findViewById(R.id.text_subtitle);
            defaultBackground = itemView.getBackground();
            itemView.setOnClickListener(this);
            itemView.setOnLongClickListener(this);
        }

        @Override
        public void onDragStarted() {
            itemView.setBackgroundResource(R.drawable.background_item_dragged);
        }

        @Override
        public void onDragEnded() {
            itemView.setBackground(defaultBackground);
        }

        public void setItemClickListener(ItemClickListener itemClickListener) {
            this.itemClickListener = itemClickListener;
        }

        @Override
        public void onClick(View v) {
            // the position is NO_POSITION while the item is being removed or the adapter is
            // pending a layout pass, e.g. right after an item has been moved
            int position = getBindingAdapterPosition();
            if (itemClickListener != null && position != RecyclerView.NO_POSITION) {
                itemClickListener.onClick(v, position, false);
            }
        }

        @Override
        public boolean onLongClick(View v) {
            int position = getBindingAdapterPosition();
            if (itemClickListener != null && position != RecyclerView.NO_POSITION) {
                itemClickListener.onClick(v, position, true);
                return true;
            }
            return false;
        }
    }

    public interface Callbacks {

        int getItemsCount();

        Song getItemAt(int index);

        default boolean isSelected(int index) {
            return false;
        }

        /**
         * Called when an item is clicked outside selection mode.
         */
        void onItemClick(int index);

        default void onLongClick(int index) {
        }

        default void startDrag(RecyclerView.ViewHolder viewHolder) {
        }

        default void onItemMove(int fromPosition, int toPosition) {
        }

        default void onItemSelectionFlipped(int index) {
        }
    }
}
