package com.pocketworld.app.ui.add

import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.widget.FrameLayout

/**
 * Lets the map be moved inside the NestedScrollView.
 * Normally the ScrollView takes the vertical touches and the page scrolls instead of the map.
 */
class TouchableWrapper @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {

    var onDragStateChanged: ((dragging: Boolean) -> Unit)? = null

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                onDragStateChanged?.invoke(true)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                onDragStateChanged?.invoke(false)
            }
        }
        return super.dispatchTouchEvent(ev)
    }
}
