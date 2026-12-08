package com.ptoubekis.musicplayer.data;

import java.util.Objects;

public class SelectionItem<T> {

    private final T item;
    private final boolean selected;
    private final boolean selectionMode;

    public SelectionItem(T item, boolean selected, boolean selectionMode) {
        this.item = item;
        this.selected = selected;
        this.selectionMode = selectionMode;
    }

    public T getItem() {
        return this.item;
    }

    public boolean isSelected() {
        return this.selected;
    }

    public boolean getSelectionMode() {
        return selectionMode;
    }

    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) return false;
        SelectionItem<?> that = (SelectionItem<?>) o;
        return selectionMode == that.selectionMode
                && selected == that.selected
                && Objects.equals(item, that.item);
    }

    @Override
    public int hashCode() {
        return Objects.hash(item, selected, selectionMode);
    }

}
