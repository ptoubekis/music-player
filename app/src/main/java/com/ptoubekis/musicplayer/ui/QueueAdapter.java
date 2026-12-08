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
import com.ptoubekis.musicplayer.data.QueueItem;
import com.ptoubekis.musicplayer.data.Song;

public class QueueAdapter extends RecyclerView.Adapter<QueueAdapter.ViewHolder> implements ItemTouchHelperAdapter {

    private final Callbacks callbacks;
    private final String untitledText;
    private final String unknownText;

    public QueueAdapter(Context context, Callbacks callbacks) {
        this.callbacks = callbacks;
        untitledText = context.getString(R.string.untitled);
        unknownText = context.getString(R.string.unknown);
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup viewGroup, int i) {
        View v = LayoutInflater.from(viewGroup.getContext())
                .inflate(R.layout.item_queue, viewGroup, false);
        return new ViewHolder(v);
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public void onBindViewHolder(@NonNull final QueueAdapter.ViewHolder viewHolder, int i) {
        QueueItem data = callbacks.getItemAt(i);
        AlbumArt.load(viewHolder.albumArtImageView, data.getAlbumArtUri());
        String title = data.getTitle();
        viewHolder.titleTextView.setText(title == null || title.isBlank() ? untitledText : title);
        String artist = data.getArtist();
        viewHolder.artistTextView.setText((artist == null || artist.isBlank()) ? unknownText
                : artist);
        if (data.hasError()) {
            viewHolder.durationTextView.setVisibility(View.GONE);
            viewHolder.errorIcon.setVisibility(View.VISIBLE);
        } else {
            viewHolder.durationTextView.setText(Song.millisToString(data.getDuration()));
            viewHolder.durationTextView.setVisibility(View.VISIBLE);
            viewHolder.errorIcon.setVisibility(View.GONE);
        }
        viewHolder.dragIcon.setOnTouchListener((v, event) -> {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                callbacks.startDrag(viewHolder);
            }
            return true;
        });
        viewHolder.setItemClickListener((view, position, isLongClick) -> callbacks.onItemClick(position));
        int titleStyleResourceId;
        int subtitleStyleResourceId;
        if (data.isActive()) {
            titleStyleResourceId = R.style.TextAppearance_QueueItemTitle_Selected;
            subtitleStyleResourceId = R.style.TextAppearance_QueueItemSubtitle_Selected;
        } else {
            titleStyleResourceId = R.style.TextAppearance_QueueItemTitle;
            subtitleStyleResourceId = R.style.TextAppearance_QueueItemSubtitle;
        }
        viewHolder.titleTextView.setTextAppearance(titleStyleResourceId);
        viewHolder.artistTextView.setTextAppearance(subtitleStyleResourceId);
    }

    @Override
    public int getItemCount() {
        return callbacks.getItemCount();
    }

    @Override
    public void onItemMove(int fromPosition, int toPosition) {
        if (fromPosition != toPosition) {
            notifyItemMoved(fromPosition, toPosition);
            callbacks.moveTrack(fromPosition, toPosition);
        }
    }

    public static class ViewHolder extends RecyclerView.ViewHolder
            implements View.OnClickListener, DraggableViewHolder {
        public final ImageView albumArtImageView;
        public final TextView titleTextView;
        public final TextView artistTextView;
        public final TextView durationTextView;
        public final ImageView errorIcon;
        public final ImageView dragIcon;
        private final Drawable defaultBackground;
        private ItemClickListener itemClickListener;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            albumArtImageView = itemView.findViewById(R.id.image_album);
            titleTextView = itemView.findViewById(R.id.text_title);
            artistTextView = itemView.findViewById(R.id.text_artist);
            durationTextView = itemView.findViewById(R.id.text_duration);
            errorIcon = itemView.findViewById(R.id.icon_error);
            dragIcon = itemView.findViewById(R.id.drag_icon);
            defaultBackground = itemView.getBackground();
            itemView.setOnClickListener(this);
        }

        @Override
        public void onDragStarted() {
            itemView.setBackgroundResource(R.drawable.background_item_dragged);
        }

        @Override
        public void onDragEnded() {
            itemView.setBackground(defaultBackground);
        }

        private void setItemClickListener(ItemClickListener itemClickListener) {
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
    }

    public interface Callbacks {

        QueueItem getItemAt(int index);

        int getItemCount();

        void onItemClick(int index);

        void moveTrack(int from, int to);

        void startDrag(ViewHolder viewHolder);
    }

}
