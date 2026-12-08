package com.ptoubekis.musicplayer.ui;

import android.annotation.SuppressLint;
import android.graphics.drawable.Drawable;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.RecyclerView;

import com.ptoubekis.musicplayer.R;
import com.ptoubekis.musicplayer.data.PlaylistItem;

public class PlaylistItemAdapter extends RecyclerView.Adapter<PlaylistItemAdapter.ViewHolder> implements ItemTouchHelperAdapter {

    private final boolean selectionModeSupported;
    private boolean selectionMode;
    private final Callbacks callbacks;

    public PlaylistItemAdapter(Callbacks callbacks) {
        this(false, callbacks);
    }

    public PlaylistItemAdapter(boolean selectionModeSupported, Callbacks callbacks) {
        this.callbacks = callbacks;
        this.selectionMode = false;
        this.selectionModeSupported = selectionModeSupported;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup viewGroup, int i) {
        View v = LayoutInflater.from(viewGroup.getContext())
                .inflate(R.layout.item_playlist, viewGroup, false);
        return new ViewHolder(v);
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public void onBindViewHolder(@NonNull final ViewHolder viewHolder, int i) {
        PlaylistItem item = callbacks.getItemAt(i);
        int imageResId;
        int descriptionResId;
        int type = item.getType();
        if (type == PlaylistItem.TYPE_LOCAL) {
            imageResId = R.drawable.round_music_note_24;
            descriptionResId = R.string.type_local;
        } else { // TYPE_EXTERNAL
            imageResId = R.drawable.round_language_24;
            descriptionResId = R.string.type_external;
        }
        // The icon shows the item's type, so it is described by the type
        viewHolder.typeIcon.setImageResource(imageResId);
        viewHolder.typeIcon.setContentDescription(
                viewHolder.typeIcon.getContext().getString(descriptionResId));
        viewHolder.textViewTitle.setText(item.getTitle());
        viewHolder.artistText.setText(item.getArtist());
        String playlistName = callbacks.getPlaylistName(item);
        if (playlistName != null && !playlistName.isEmpty()) {
            viewHolder.notesText.setVisibility(View.VISIBLE);
            viewHolder.notesText.setText(playlistName);
        } else {
            viewHolder.notesText.setVisibility(View.GONE);
            viewHolder.notesText.setText(null);
        }
        viewHolder.availableIcon.setVisibility(item.hasUrl() ? View.VISIBLE : View.GONE);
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
                    callbacks.onItemClick(callbacks.getItemAt(position));
                }
            }
        });
        boolean isMissing = (type == PlaylistItem.TYPE_LOCAL && !item.hasUri());
        viewHolder.missingIcon.setVisibility(isMissing ? View.VISIBLE : View.GONE);
        // Selection & Drag icon. The selection icon slides in/out through the start edge and the
        // drag icon through the end edge, only when their visibility changes, so that rebinding
        // an item, e.g. when it is selected, doesn't start a transition
        int visibility = selectionMode ? View.VISIBLE : View.GONE;
        if (viewHolder.selectionImageView.getVisibility() != visibility
                || viewHolder.dragImageView.getVisibility() != visibility) {
            ItemSelectionTransition.begin(viewHolder.itemView, (ViewGroup) viewHolder.itemView,
                    new View[]{viewHolder.selectionImageView},
                    new View[]{viewHolder.dragImageView});
            viewHolder.selectionImageView.setVisibility(visibility);
            viewHolder.dragImageView.setVisibility(visibility);
        }
        if (selectionMode) {
            viewHolder.selectionImageView.setSelected(callbacks.isSelected(i));
            viewHolder.dragImageView.setOnTouchListener((v, event) -> {
                if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    callbacks.startDrag(viewHolder);
                }
                return true;
            });
        }
    }

    @Override
    public int getItemCount() {
        return callbacks.getItemsCount();
    }

    public boolean getSelectionMode() {
        return this.selectionMode;
    }

    public void setSelectionMode(boolean selectionMode) {
        this.selectionMode = selectionMode;
        notifyItemRangeChanged(0, getItemCount());
    }

    @Override
    public void onItemMove(int fromPosition, int toPosition) {
        notifyItemMoved(fromPosition, toPosition);
        callbacks.onItemMove(fromPosition, toPosition);
    }

    public static class ViewHolder extends RecyclerView.ViewHolder
            implements View.OnClickListener, View.OnLongClickListener, DraggableViewHolder {
        public final ImageView selectionImageView;
        public final ImageView dragImageView;
        public final ImageView typeIcon;
        public final TextView textViewTitle;
        public final TextView artistText;
        public final TextView notesText;
        public final ImageView missingIcon;
        public final ImageView availableIcon;
        private final Drawable defaultBackground;
        private ItemClickListener itemClickListener;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            selectionImageView = itemView.findViewById(R.id.image_selection);
            dragImageView = itemView.findViewById(R.id.drag_icon);
            typeIcon = itemView.findViewById(R.id.img_type);
            textViewTitle = itemView.findViewById(R.id.text_title);
            artistText = itemView.findViewById(R.id.text_artist);
            notesText = itemView.findViewById(R.id.text_notes);
            missingIcon = itemView.findViewById(R.id.icon_missing);
            availableIcon = itemView.findViewById(R.id.icon_play_available);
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

        PlaylistItem getItemAt(int index);

        /**
         * @return the name of the item's playlist to show in the extended layout or {@code null} to
         * not show it
         */
        @Nullable
        default String getPlaylistName(PlaylistItem item) {
            return null;
        }

        default boolean isSelected(int index) {
            return false;
        }

        void onItemClick(PlaylistItem item);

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
