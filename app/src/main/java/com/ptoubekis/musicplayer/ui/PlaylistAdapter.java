package com.ptoubekis.musicplayer.ui;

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
import com.ptoubekis.musicplayer.data.SelectionItem;
import com.ptoubekis.musicplayer.data.PlaylistInfo;

public class PlaylistAdapter extends ListAdapter<SelectionItem<PlaylistInfo>, PlaylistAdapter.ViewHolder> {

    private final Callbacks callbacks;
    private static final DiffUtil.ItemCallback<SelectionItem<PlaylistInfo>> DIFF_CALLBACK = getItemCallback();

    public PlaylistAdapter(@NonNull Callbacks callbacks) {
        super(DIFF_CALLBACK);
        this.callbacks = callbacks;
    }

    @NonNull
    @Override
    public PlaylistAdapter.ViewHolder onCreateViewHolder(@NonNull ViewGroup viewGroup, int i) {
        View v = LayoutInflater.from(viewGroup.getContext())
                .inflate(R.layout.item_playlist_info, viewGroup, false);
        return new PlaylistAdapter.ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull final PlaylistAdapter.ViewHolder viewHolder, int i) {
        SelectionItem<PlaylistInfo> selectionItem = getItem(i);
        PlaylistInfo playlist = selectionItem.getItem();
        boolean selectionMode = selectionItem.getSelectionMode();
        viewHolder.titleTextView.setText(playlist.getName());
        int trackCount = playlist.getTrackCount();
        viewHolder.infoTextView.setText(viewHolder.itemView.getResources()
                .getQuantityString(R.plurals.count_tracks, trackCount, trackCount));
        viewHolder.setItemClickListener((view, position, isLongClick) -> {
            if (isLongClick) {
                callbacks.onLongClick(position);
            } else {
                callbacks.onClick(position);
            }
        });
        // Selection
        ImageView selectionImageView = viewHolder.selectionImageView;
        if (selectionMode) {
            if (selectionImageView.getVisibility() != View.VISIBLE) {
                viewHolder.toggle(true);
            }
            selectionImageView.setSelected(selectionItem.isSelected());
        } else {
            if (selectionImageView.getVisibility() != View.GONE) {
                viewHolder.toggle(false);
            }
        }
    }

    private static DiffUtil.ItemCallback<SelectionItem<PlaylistInfo>> getItemCallback() {
        return new DiffUtil.ItemCallback<>() {
            @Override
            public boolean areItemsTheSame(
                    @NonNull SelectionItem<PlaylistInfo> oldItem, @NonNull SelectionItem<PlaylistInfo> newItem) {
                // Playlist properties may have changed if reloaded from the DB, but ID is fixed
                return oldItem.getItem().getId() == newItem.getItem().getId();
            }

            @Override
            public boolean areContentsTheSame(
                    @NonNull SelectionItem<PlaylistInfo> oldItem, @NonNull SelectionItem<PlaylistInfo> newItem) {
                return oldItem.equals(newItem);
            }
        };
    }

    public static class ViewHolder extends RecyclerView.ViewHolder implements View.OnClickListener, View.OnLongClickListener {
        public final ViewGroup rootLayout;
        public final ImageView selectionImageView;
        // public ImageView albumImageView;
        public final TextView titleTextView;
        public final TextView infoTextView;
        private ItemClickListener itemClickListener;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            selectionImageView = itemView.findViewById(R.id.image_selection);
            // albumImageView = itemView.findViewById(R.id.image_album);
            titleTextView = itemView.findViewById(R.id.text_title);
            infoTextView = itemView.findViewById(R.id.text_info);
            rootLayout = (ViewGroup) itemView;
            itemView.setOnClickListener(this);
            itemView.setOnLongClickListener(this);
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

        /**
         * Shows or hides the selection view of an item. The selection view slides in/out through the
         * start edge, while the item's other views slide sideways to make space for it or to take its
         * space. Both move by the same distance, the selection view's width plus its margin, so that
         * they move together.
         */
        protected void toggle(boolean show) {
            ItemSelectionTransition.begin(itemView, rootLayout, new View[]{selectionImageView},
                    new View[0]);
            selectionImageView.setVisibility(show ? View.VISIBLE : View.GONE);
        }
    }

    public interface Callbacks {

        void onClick(int index);

        void onLongClick(int index);
    }
}
