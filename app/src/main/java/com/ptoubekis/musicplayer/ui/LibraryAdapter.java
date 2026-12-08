package com.ptoubekis.musicplayer.ui;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.drawable.Drawable;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import com.ptoubekis.musicplayer.R;
import com.ptoubekis.musicplayer.data.Song;

public class LibraryAdapter extends RecyclerView.Adapter<LibraryAdapter.ViewHolder> implements ItemTouchHelperAdapter {

    private boolean selectionMode;
    private final String untitledText;
    private final Callbacks callbacks;

    public LibraryAdapter(Context context, Callbacks callbacks) {
        this.callbacks = callbacks;
        this.selectionMode = false;
        this.untitledText = context.getString(R.string.untitled);
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup viewGroup, int i) {
        View v = LayoutInflater.from(viewGroup.getContext())
                .inflate(R.layout.item_library, viewGroup, false);
        return new ViewHolder(v);
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public void onBindViewHolder(@NonNull final LibraryAdapter.ViewHolder viewHolder, int i) {
        Song song = callbacks.getItemAt(i);
        int diskTrackNumber = song.getDiskTrackNumber();
        String numberString = diskTrackNumber <= 0 ? "-" : String.valueOf(diskTrackNumber % 1000);
        viewHolder.textViewNumber.setText(numberString);
        String title = song.getTitle();
        viewHolder.textViewTitle.setText(title == null || title.isBlank() ? untitledText : title);
        viewHolder.textViewDuration.setText(Song.millisToString(song.getDuration()));
        viewHolder.setItemClickListener((view, position, isLongClick) -> {
            if (selectionMode) {
                if (!isLongClick) { // long click is used for reordering
                    callbacks.onItemSelectionFlipped(position);
                    notifyItemChanged(position);
                }
            } else {
                callbacks.onItemClick(position, isLongClick);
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
        public final ImageView dragImageView;
        public final TextView textViewNumber;
        public final TextView textViewTitle;
        public final TextView textViewDuration;
        private final Drawable defaultBackground;
        private ItemClickListener itemClickListener;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            selectionImageView = itemView.findViewById(R.id.image_selection);
            dragImageView = itemView.findViewById(R.id.drag_icon);
            textViewNumber = itemView.findViewById(R.id.text_number);
            textViewTitle = itemView.findViewById(R.id.text_title);
            textViewDuration = itemView.findViewById(R.id.text_duration);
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
            if (position != RecyclerView.NO_POSITION) {
                itemClickListener.onClick(v, position, false);
            }
        }

        @Override
        public boolean onLongClick(View v) {
            int position = getBindingAdapterPosition();
            if (position != RecyclerView.NO_POSITION) {
                itemClickListener.onClick(v, position, true);
            }
            return true;
        }
    }

    public interface Callbacks {

        int getItemsCount();

        Song getItemAt(int index);

        default boolean isSelected(int index) {
            return false;
        }

        /**
         * Called when an item is clicked.
         */
        void onItemClick(int index, boolean isLongClick);

        default void startDrag(RecyclerView.ViewHolder viewHolder) {
        }

        default void onItemMove(int fromPosition, int toPosition) {
        }

        default void onItemSelectionFlipped(int index) {
        }
    }
}
