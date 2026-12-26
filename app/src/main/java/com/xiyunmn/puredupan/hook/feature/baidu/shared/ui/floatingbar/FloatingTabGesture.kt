package com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.floatingbar

import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.LinearLayout
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.floatingbar.glass.GlassBackdropView
import kotlin.math.abs

/** 只观察底栏区域。点击由宿主处理，拾取胶囊并超过拖动阈值后才取消原点击。 */
internal class FloatingTabGesture(
    private val tabs: LinearLayout,
    private val button: Class<*>,
    private val glass: GlassBackdropView,
) : View(tabs.context), AutoCloseable {
    private val motion = glass.motion
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private val hysteresis = 4 * resources.displayMetrics.density
    private val haptics = GlassHaptics(tabs)
    private var selected: View? = null
    private var preview: View? = null
    private var downX = 0f
    private var nativeDown: MotionEvent? = null
    private var dragging = false
    private var closed = false
    private var scaled: View? = null
    private var previousScaleX = 1f
    private var previousScaleY = 1f

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        if (glass.foreground == null) glass.onInteractionProgress = ::scaleNative
    }

    fun enableHaptics(enabled: Boolean) {
        haptics.enabled = enabled
    }

    fun select(current: View?) {
        if (closed) return
        if (selected !== current && preview != null) cancel()
        selected = current
        if (current == null || current.visibility != VISIBLE || current.width <= 0) {
            if (!motion.selectionDragActive) motion.clearSelection()
            return
        }
        var first = Float.POSITIVE_INFINITY
        var last = Float.NEGATIVE_INFINITY
        for (index in 0 until tabs.childCount) {
            val child = tabs.getChildAt(index)
            if (!canSelect(child)) continue
            val center = center(child)
            first = minOf(first, center)
            last = maxOf(last, center)
        }
        motion.setSelectionTravelRange(first, last)
        val x = current.x - tabs.scrollX
        motion.setSelection(x, 0f, x + current.width, tabs.height.toFloat())
        if (glass.foreground == null) scaleNative(motion.progress)
    }

    private fun canSelect(view: View) = button.isInstance(view) && view.visibility == VISIBLE &&
        view.isEnabled && view.isClickable && view.width > 0

    private fun center(view: View) = view.x - tabs.scrollX + view.width * 0.5f

    private fun nearest(x: Float): View? {
        var candidate: View? = null
        var best = Float.MAX_VALUE
        for (i in 0 until tabs.childCount) {
            val tab = tabs.getChildAt(i)
            if (!canSelect(tab)) continue
            val distance = abs(x - center(tab))
            if (distance < best) {
                candidate = tab
                best = distance
            }
        }
        return candidate
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (closed) return false
        val action = event.actionMasked
        val x = event.x - tabs.x
        val y = event.y - tabs.y
        if (action == MotionEvent.ACTION_DOWN) {
            cancel()
            if (!tabs.isShown || tabs.alpha == 0f || selected == null) return false
            val target = nearest(x) ?: return false
            if (abs(x - center(target)) > target.width * 0.5f) return false
            downX = x
            if (motion.hitSelection(x, y) && motion.beginSelectionDrag(x, event.eventTime)) {
                preview = selected
            }
            motion.observeTouch(action, x, y)
            nativeDown = MotionEvent.obtain(event)
            dispatchNative(event)
            return true
        }
        if (nativeDown == null && !dragging) return true
        if (event.pointerCount != 1 || action == MotionEvent.ACTION_CANCEL || !tabs.isShown ||
            selected?.parent !== tabs || selected?.let(::canSelect) != true ||
            preview != null && !motion.selectionDragActive
        ) {
            cancel()
            return true
        }
        if (!dragging && preview != null && action == MotionEvent.ACTION_MOVE && abs(x - downX) > slop) {
            dragging = true
            cancelNative()
            if (closed || !dragging) return true
        }
        if (dragging) {
            motion.moveSelectionDrag(x, event.eventTime)
            val center = motion.selectionCenterX ?: return true
            val target = nearest(center)
            if (action == MotionEvent.ACTION_UP) drop(target)
            else if (target != null && target !== preview) movePreview(target, center)
        } else {
            if (action == MotionEvent.ACTION_UP) {
                nativeDown?.recycle()
                nativeDown = null
                preview = null
            }
            dispatchNative(event)
            if (action == MotionEvent.ACTION_UP) motion.releaseSelectionDrag(dropped = false)
        }
        if (!closed) motion.observeTouch(action, x, y)
        return true
    }

    private fun movePreview(target: View, x: Float) {
        val previous = preview ?: return
        if (abs(x - center(target)) + hysteresis >= abs(x - center(previous))) return
        preview = target
        if (glass.foreground == null) scaleNative(motion.progress)
        haptics.tick()
    }

    private fun drop(target: View?) {
        dragging = false
        preview = null
        if (target != null && target !== selected) target.performClick()
        if (closed || !motion.selectionDragActive) return
        // MainActivity.onClick 会忽略过快的连点，按宿主实际写回的 mChildId 落位。
        val accepted = target != null && target === selected
        motion.releaseSelectionDrag(dropped = accepted)
        if (accepted) haptics.confirm()
    }

    private fun dispatchNative(event: MotionEvent) {
        val dx = -tabs.x
        val dy = -tabs.y
        event.offsetLocation(dx, dy)
        try {
            tabs.dispatchTouchEvent(event)
        } finally {
            event.offsetLocation(-dx, -dy)
        }
    }

    private fun cancelNative() {
        val down = nativeDown ?: return
        nativeDown = null
        try {
            down.action = MotionEvent.ACTION_CANCEL
            dispatchNative(down)
        } finally {
            down.recycle()
        }
    }

    private fun scaleNative(progress: Float) {
        val target = preview ?: selected
        if (target !== scaled || progress <= 0f) {
            scaled?.let {
                it.scaleX = previousScaleX
                it.scaleY = previousScaleY
            }
            scaled = null
        }
        if (progress <= 0f || target == null) return
        if (scaled == null) {
            previousScaleX = target.scaleX
            previousScaleY = target.scaleY
            scaled = target
        }
        target.scaleX = previousScaleX * (1f + 0.2f * progress)
        target.scaleY = previousScaleY * (1f + 0.2f * progress)
    }

    fun cancel() {
        preview = null
        dragging = false
        cancelNative()
        motion.cancelSelectionDrag()
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        if (!hasWindowFocus) cancel()
    }

    override fun onDetachedFromWindow() {
        cancel()
        super.onDetachedFromWindow()
    }

    override fun close() {
        closed = true
        cancel()
        glass.onInteractionProgress = null
        scaleNative(0f)
    }
}
