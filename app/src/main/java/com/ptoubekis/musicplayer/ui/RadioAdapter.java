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
import androidx.recyclerview.widget.RecyclerView;

import com.ptoubekis.musicplayer.R;
import com.ptoubekis.musicplayer.data.RadioStation;


public class RadioAdapter extends RecyclerView.Adapter<RadioAdapter.ViewHolder> implements ItemTouchHelperAdapter {

    private final Callbacks callbacks;

    public RadioAdapter(@NonNull Callbacks callbacks) {
        this.callbacks = callbacks;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup viewGroup, int i) {
        View v = LayoutInflater.from(viewGroup.getContext())
                .inflate(R.layout.item_radio, viewGroup, false);
        return new ViewHolder(v);
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public void onBindViewHolder(@NonNull final RadioAdapter.ViewHolder viewHolder, int i) {
        RadioStation radioStation = callbacks.getItemAt(i);
        viewHolder.textViewTitle.setText(radioStation.getName());
        boolean isSelected = callbacks.isSelected(i);
        viewHolder.itemView.setSelected(isSelected);
        boolean selectionMode = callbacks.isSelectionMode();
        // The selection icon slides in/out through the start edge and the drag icon through the
        // end edge, only when their visibility changes, so that rebinding an item, e.g. when it
        // is selected, doesn't start a transition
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
            viewHolder.selectionImageView.setSelected(isSelected);
            viewHolder.dragImageView.setOnTouchListener((v, event) -> {
                if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    callbacks.startDrag(viewHolder);
                }
                return true;
            });
        }
        viewHolder.setItemClickListener((view, position, isLongClick) -> {
            if (isLongClick) {
                // in selection mode long click is used for reordering
                if (!callbacks.isSelectionMode()) {
                    callbacks.onItemLongClick(position);
                }
            } else {
                callbacks.onItemClick(position);
            }
        });
    }

    @Override
    public void onItemMove(int fromPosition, int toPosition) {
        notifyItemMoved(fromPosition, toPosition);
        callbacks.onItemMove(fromPosition, toPosition);
    }

    @Override
    public int getItemCount() {
        return callbacks.getItemsCount();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder
            implements View.OnClickListener, View.OnLongClickListener, DraggableViewHolder {
        public final TextView textViewTitle;
        public final ImageView selectionImageView;
        public final ImageView dragImageView;
        private final Drawable defaultBackground;
        private ItemClickListener itemClickListener;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            textViewTitle = itemView.findViewById(R.id.text_title);
            selectionImageView = itemView.findViewById(R.id.image_selection);
            dragImageView = itemView.findViewById(R.id.drag_icon);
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

        RadioStation getItemAt(int i);

        void onItemClick(int position);

        void onItemLongClick(int position);

        boolean isSelected(int position);

        boolean isSelectionMode();

        void startDrag(RecyclerView.ViewHolder viewHolder);

        void onItemMove(int fromPosition, int toPosition);
    }
}
