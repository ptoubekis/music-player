package com.ptoubekis.musicplayer.ui;

/**
 * A view holder that changes its own appearance while it is being dragged by an ItemTouchHelper
 * using {@link SimpleItemTouchHelperCallback}.
 */
public interface DraggableViewHolder {
    void onDragStarted();

    void onDragEnded();
}
