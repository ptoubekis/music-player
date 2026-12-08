package com.ptoubekis.musicplayer.ui;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Lays out its children in a row, all with the same width: the width of the widest child, so
 * that the content of every child is fully visible, or, if the row would not fit, the width that
 * makes it fit. The children are centered vertically. Their layout width is ignored, and their
 * margins are kept.
 * <p>
 * Unlike a {@link android.widget.LinearLayout} with {@code measureWithLargestChild}, the children
 * shrink when there is not enough space, instead of overflowing.
 */
public class EqualWidthLayout extends ViewGroup {

    public EqualWidthLayout(@NonNull Context context) {
        super(context);
    }

    public EqualWidthLayout(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
    }

    public EqualWidthLayout(@NonNull Context context, @Nullable AttributeSet attrs,
                            int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int horizontalPadding = getPaddingLeft() + getPaddingRight();
        int verticalPadding = getPaddingTop() + getPaddingBottom();
        // The natural width of the widest child, and the total horizontal margins
        int visibleCount = 0;
        int largestWidth = 0;
        int totalMargins = 0;
        int unspecified = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            MarginLayoutParams lp = (MarginLayoutParams) child.getLayoutParams();
            child.measure(unspecified, getChildMeasureSpec(heightMeasureSpec,
                    verticalPadding + lp.topMargin + lp.bottomMargin, lp.height));
            largestWidth = Math.max(largestWidth, child.getMeasuredWidth());
            totalMargins += lp.leftMargin + lp.rightMargin;
            visibleCount++;
        }
        // Shrunk to fit the available width, if needed
        int childWidth = largestWidth;
        if (visibleCount > 0 && MeasureSpec.getMode(widthMeasureSpec) != MeasureSpec.UNSPECIFIED) {
            int available = MeasureSpec.getSize(widthMeasureSpec) - horizontalPadding
                    - totalMargins;
            childWidth = Math.max(0, Math.min(largestWidth, available / visibleCount));
        }
        // Measure all the children with that width
        int exactWidth = MeasureSpec.makeMeasureSpec(childWidth, MeasureSpec.EXACTLY);
        int contentHeight = 0;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            MarginLayoutParams lp = (MarginLayoutParams) child.getLayoutParams();
            child.measure(exactWidth, getChildMeasureSpec(heightMeasureSpec,
                    verticalPadding + lp.topMargin + lp.bottomMargin, lp.height));
            contentHeight = Math.max(contentHeight,
                    child.getMeasuredHeight() + lp.topMargin + lp.bottomMargin);
        }
        int width = Math.max(childWidth * visibleCount + totalMargins + horizontalPadding,
                getSuggestedMinimumWidth());
        int height = Math.max(contentHeight + verticalPadding, getSuggestedMinimumHeight());
        setMeasuredDimension(resolveSize(width, widthMeasureSpec),
                resolveSize(height, heightMeasureSpec));
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        boolean isRtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
        int top = getPaddingTop();
        int contentHeight = getHeight() - top - getPaddingBottom();
        // From the start edge
        int x = isRtl ? getWidth() - getPaddingRight() : getPaddingLeft();
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            MarginLayoutParams lp = (MarginLayoutParams) child.getLayoutParams();
            int width = child.getMeasuredWidth();
            int height = child.getMeasuredHeight();
            int childTop = top + lp.topMargin
                    + (contentHeight - lp.topMargin - lp.bottomMargin - height) / 2;
            int left;
            if (isRtl) {
                x -= lp.getMarginStart();
                left = x - width;
                x = left - lp.getMarginEnd();
            } else {
                x += lp.getMarginStart();
                left = x;
                x = left + width + lp.getMarginEnd();
            }
            child.layout(left, childTop, left + width, childTop + height);
        }
    }

    @Override
    public LayoutParams generateLayoutParams(AttributeSet attrs) {
        return new MarginLayoutParams(getContext(), attrs);
    }

    @Override
    protected LayoutParams generateDefaultLayoutParams() {
        return new MarginLayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
    }

    @Override
    protected LayoutParams generateLayoutParams(LayoutParams p) {
        return p instanceof MarginLayoutParams
                ? new MarginLayoutParams((MarginLayoutParams) p)
                : new MarginLayoutParams(p);
    }

    @Override
    protected boolean checkLayoutParams(LayoutParams p) {
        return p instanceof MarginLayoutParams;
    }
}
