package com.ptoubekis.musicplayer.ui;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatTextView;

/**
 * The view of the {@link SelectAllButton}: a label with an icon above it, whose ripple starts from
 * the icon's center wherever the view is touched, as the ripple is a square around the icon.
 */
public class SelectAllButtonView extends AppCompatTextView {

    public SelectAllButtonView(@NonNull Context context) {
        super(context);
    }

    public SelectAllButtonView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
    }

    public SelectAllButtonView(@NonNull Context context, @Nullable AttributeSet attrs,
                               int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    @Override
    public void drawableHotspotChanged(float x, float y) {
        // The icon is the top compound drawable, centered horizontally below the top padding
        Drawable icon = getCompoundDrawablesRelative()[1];
        float iconHeight = icon != null ? icon.getBounds().height() : 0f;
        float iconCenterX = (getPaddingLeft() + getWidth() - getPaddingRight()) / 2f;
        super.drawableHotspotChanged(iconCenterX, getPaddingTop() + iconHeight / 2f);
    }
}
