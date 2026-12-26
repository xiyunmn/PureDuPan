package com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.floatingbar

import android.graphics.Rect
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.FrameLayout
import com.xiyunmn.puredupan.hook.config.model.BarSlider
import com.xiyunmn.puredupan.hook.config.model.FloatingBarStyle
import kotlin.math.roundToInt

/** 窗口、页面和导航安全区统一用屏幕坐标。宿主已避开的部分只扣一次。 */
internal class FloatingBarBounds(
    private val parent: FrameLayout,
    private val bar: FrameLayout,
    var style: FloatingBarStyle,
) {
    private val original = bar.layoutParams as FrameLayout.LayoutParams
    private val density = bar.resources.displayMetrics.density
    private val height get() = (style[BarSlider.HEIGHT] * density).roundToInt()
    private var appliedHeight = original.height
    private val position = IntArray(2)
    private val window = Rect()
    private val decor = Rect()
    private val visible = Rect()
    private val safe = Rect()

    fun attach() {
        bar.layoutParams = FrameLayout.LayoutParams(original).apply {
            gravity = Gravity.LEFT or Gravity.BOTTOM
        }
    }

    fun skinChanged() {
        val nativeHeight = bar.layoutParams.height
        if (nativeHeight > 0 && nativeHeight != appliedHeight) original.height = nativeHeight
    }

    fun update(minimumWidth: Int) {
        val root = parent.rootView
        val insets = root.rootWindowInsets
        root.getLocationOnScreen(position)
        val x = position[0]
        val y = position[1]
        if (decor.left != x || decor.top != y || decor.width() != root.width || decor.height() != root.height) {
            decor.set(x, y, x + root.width, y + root.height)
            val bounds = if (Build.VERSION.SDK_INT >= 30) {
                root.context.getSystemService(WindowManager::class.java)?.currentWindowMetrics?.bounds
            } else null
            window.set(bounds ?: decor)
        }
        val viewportBottom = updateSafeArea(root, insets)
        parent.getLocationOnScreen(position)
        val parentLeft = position[0] + parent.paddingLeft
        val parentRight = position[0] + parent.width - parent.paddingRight
        val parentBottom = position[1] + parent.height - parent.paddingBottom
        val left = maxOf(parentLeft, window.left + safe.left)
        val right = minOf(parentRight, window.right - safe.right)
        val available = right - left
        if (available <= 0 || parent.height == 0) return
        val width = maxOf(available * style[BarSlider.WIDTH] / 100, minimumWidth).coerceAtMost(available)
        val gap = (style[BarSlider.GAP] * density).roundToInt()
        val start = left - parentLeft + (available - width) / 2
        val bottom = maxOf(original.bottomMargin, parentBottom - viewportBottom) + gap
        // 普通栏最小触控高度 48dp，皮肤大图沿用宿主所需的额外空间。
        val targetHeight = if (original.height > 68 * density) original.height else height
        appliedHeight = targetHeight
        val params = bar.layoutParams as FrameLayout.LayoutParams
        if (params.width == width && params.height == targetHeight &&
            params.leftMargin == start && params.bottomMargin == bottom
        ) return
        params.width = width
        params.height = targetHeight
        params.leftMargin = start
        params.bottomMargin = bottom
        bar.layoutParams = params
    }

    @Suppress("DEPRECATION")
    private fun updateSafeArea(root: View, insets: WindowInsets?): Int {
        var bottom = decor.bottom
        if (Build.VERSION.SDK_INT >= 30) {
            val bars = insets?.getInsetsIgnoringVisibility(
                WindowInsets.Type.navigationBars() or WindowInsets.Type.displayCutout(),
            )
            // 底距以导航栏和切口的边界为基准。系统上滑手势的识别范围可以覆盖应用内容。
            safe.set(bars?.left ?: 0, 0, bars?.right ?: 0, bars?.bottom ?: 0)
            val ime = insets?.getInsets(WindowInsets.Type.ime())?.bottom ?: 0
            bottom = minOf(bottom, window.bottom - ime)
        } else {
            val cutout = if (Build.VERSION.SDK_INT >= 28) insets?.displayCutout else null
            safe.set(
                maxOf(insets?.stableInsetLeft ?: 0, cutout?.safeInsetLeft ?: 0), 0,
                maxOf(insets?.stableInsetRight ?: 0, cutout?.safeInsetRight ?: 0),
                maxOf(insets?.stableInsetBottom ?: 0, cutout?.safeInsetBottom ?: 0),
            )
            root.getWindowVisibleDisplayFrame(visible)
            if (visible.bottom > decor.top) bottom = minOf(bottom, visible.bottom)
        }
        return minOf(bottom, window.bottom - safe.bottom)
    }

    fun close() {
        bar.layoutParams = original
    }
}
