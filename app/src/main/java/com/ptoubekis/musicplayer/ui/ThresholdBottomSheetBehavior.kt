package com.ptoubekis.musicplayer.ui

import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import androidx.coordinatorlayout.widget.CoordinatorLayout
import com.google.android.material.bottomsheet.BottomSheetBehavior

/**
 * A [BottomSheetBehavior] that collapses a dragged sheet only if it was dragged a significant
 * distance. BottomSheetBehavior collapses the sheet on any downwards movement when it is released,
 * however small. Here, if the sheet is released closer to its expanded position than
 * [collapseThreshold], it settles back to expanded.
 */
class ThresholdBottomSheetBehavior<V : View>(context: Context, attrs: AttributeSet?) :
    BottomSheetBehavior<V>(context, attrs) {

    /** Fraction of the distance between the expanded and the collapsed position */
    var collapseThreshold: Float = 0.05f

    override fun onTouchEvent(parent: CoordinatorLayout, child: V, event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_UP && isReleasedNearExpanded(parent, child)) {
            // A cancelled drag settles the sheet to its closest state, which is the expanded one
            val cancelEvent = MotionEvent.obtain(event)
            cancelEvent.action = MotionEvent.ACTION_CANCEL
            val handled = super.onTouchEvent(parent, child, cancelEvent)
            cancelEvent.recycle()
            return handled
        }
        return super.onTouchEvent(parent, child, event)
    }

    override fun onStopNestedScroll(
        coordinatorLayout: CoordinatorLayout,
        child: V,
        target: View,
        type: Int
    ) {
        // Dragged through a scrolling child, like the queue list
        if (isReleasedNearExpanded(coordinatorLayout, child)) {
            state = STATE_EXPANDED
            return
        }
        super.onStopNestedScroll(coordinatorLayout, child, target, type)
    }

    private fun isReleasedNearExpanded(parent: CoordinatorLayout, child: V): Boolean {
        if (state != STATE_DRAGGING) return false
        val expandedTop = expandedOffset
        val collapsedTop = parent.height - peekHeight
        if (collapsedTop <= expandedTop) return false
        val offset = child.top - expandedTop
        return offset >= 0 && offset < (collapsedTop - expandedTop) * collapseThreshold
    }
}
