package com.xiyunmn.puredupan.hook.ui.settings

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.xiyunmn.puredupan.hook.config.model.BarSlider
import com.xiyunmn.puredupan.hook.config.model.FloatingBarStyle
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.floatingbar.FloatingBarStrip
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.floatingbar.glass.GlassBarMotion
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.floatingbar.glass.GlassEffectsSpec
import com.xiyunmn.puredupan.hook.ui.UiStyle
import com.xiyunmn.puredupan.hook.ui.UiText.Settings as Text
import kotlin.math.roundToInt

/** 使用宿主图标副本和独立的演示内容，预览手势只在本窗口内切换。 */
internal class FloatingBarPreview(context: Context, initial: FloatingBarStyle) :
    FrameLayout(context), AutoCloseable {
    private val density = resources.displayMetrics.density
    private fun dp(value: Int) = (value * density).roundToInt()
    private fun scaledDp(value: Int) = (value * density * 0.8f).roundToInt()
    private val previewHeight = dp(96)
    private val sideRoom = dp(12)
    private val visibleArea = Rect()
    private val sample = Sample(context)
    private val bar = FrameLayout(context).apply {
        clipChildren = false
        clipToPadding = false
    }
    private val tabs = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        clipChildren = false
        clipToPadding = false
    }
    private val strip: FloatingBarStrip
    private var style = initial
    private var pending = false
    private var handlingTouch = false
    private val redraw = Runnable(::renderStyle)

    private fun renderStyle() {
        pending = false
        sizeBar()
        strip.applyStyle(style)
    }

    init {
        layoutParams = LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, previewHeight).apply {
            topMargin = dp(3)
            bottomMargin = dp(2)
        }
        // 允许子层绘制到栏外，最外层的圆角窗口负责裁剪阴影。
        clipChildren = false
        clipToPadding = false
        clipToOutline = true
        addView(sample, LayoutParams(-1, -1))
        addView(bar, LayoutParams(-1, scaledDp(initial[BarSlider.HEIGHT]), Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL))
        bar.addView(tabs, LayoutParams(-1, -1))
        addTab(Text.BOTTOM_BAR_HIDE_TAB_HOME_LABEL, "bottombar_icon_home_nor")
        addTab(Text.BOTTOM_BAR_HIDE_TAB_FILE_LABEL, "bottombar_icon_file_nor")
        addTab(Text.BOTTOM_BAR_HIDE_TAB_SHARE_LABEL, "bottombar_icon_shared_nor")
        addTab(Text.BOTTOM_BAR_HIDE_TAB_MINE_LABEL, "bottombar_icon_mine_nor")
        strip = FloatingBarStrip(bar, tabs, TextView::class.java, initial)
        strip.attach()
        strip.glass.setSource(sample)
        select(tabs.getChildAt(0))
        UiStyle.bindTheme(this) { tokens ->
            background = GradientDrawable().apply {
                setColor(tokens.surfaceRaised)
                cornerRadius = 10 * density
            }
            sample.tint(tokens)
            strip.applyTheme(tokens)
        }
    }

    private fun addTab(label: String, drawable: String) {
        val tab = TextView(context).apply {
            text = label.removeSurrounding("「", "」")
            textSize = 9.5f
            compoundDrawablePadding = dp(1)
            typeface = Typeface.DEFAULT_BOLD
            includeFontPadding = false
            gravity = Gravity.CENTER
            val id = resources.getIdentifier(drawable, "drawable", context.packageName)
            if (id != 0) {
                val icon = context.getDrawable(id)?.mutate()
                icon?.setBounds(0, 0, dp(22), dp(22))
                setCompoundDrawables(null, icon, null, null)
            }
            UiStyle.bindTheme(this) { tokens ->
                setTextColor(tokens.textPrimary)
                compoundDrawables[1]?.setTint(tokens.textPrimary)
            }
            setOnClickListener(::select)
        }
        tabs.addView(tab, LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
    }

    private fun select(tab: View) {
        for (index in 0 until tabs.childCount) tabs.getChildAt(index).isSelected = tabs.getChildAt(index) === tab
        strip.select(tab)
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        val handled = super.dispatchTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> if (handled) {
                handlingTouch = true
                parent?.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> releaseTouch()
        }
        return handled
    }

    private fun releaseTouch() {
        if (!handlingTouch) return
        handlingTouch = false
        parent?.requestDisallowInterceptTouchEvent(false)
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        if (!hasWindowFocus) releaseTouch()
    }

    fun update(next: FloatingBarStyle) {
        style = next
        if (pending) return
        pending = true
        postOnAnimation(redraw)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        sizeBar()
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        updateViewport()
    }

    /** 预览滚出弹窗后暂停采样、弹簧和传感器。 */
    fun updateViewport() {
        strip.glass.setActive(bar.getLocalVisibleRect(visibleArea))
    }

    private fun sizeBar() {
        if (width <= 0) return
        val targetWidth = (width - 2 * sideRoom).coerceAtLeast(1) * style[BarSlider.WIDTH] / 100
        val targetHeight = scaledDp(style[BarSlider.HEIGHT])
        // 按最大形变为胶囊上下留边，将完整底距范围映射到剩余行程。
        val inset = GlassEffectsSpec.capsuleInset(targetHeight.toFloat(), density, style[BarSlider.CAPSULE] / 100f)
        val lifted = (targetHeight - 2 * inset) * GlassBarMotion.MAX_SCALE_Y
        val room = maxOf(dp(8), ((lifted - targetHeight) / 2).roundToInt() + dp(1))
        val travel = (previewHeight - targetHeight - 2 * room).coerceAtLeast(0)
        val gap = room + (travel * style[BarSlider.GAP].toFloat() / BarSlider.GAP.range.last).roundToInt()
        val params = bar.layoutParams as LayoutParams
        if (params.width == targetWidth && params.height == targetHeight && params.bottomMargin == gap) return
        if (params.height != targetHeight || params.width < 0) {
            for (index in 0 until tabs.childCount) {
                val tab = tabs.getChildAt(index) as TextView
                val metrics = tab.paint.fontMetricsInt
                val iconHeight = tab.compoundDrawables[1]?.bounds?.height() ?: 0
                val contentHeight = iconHeight + tab.compoundDrawablePadding + metrics.descent - metrics.ascent
                val vertical = ((targetHeight - contentHeight) / 2).coerceAtLeast(0)
                tab.setPadding(0, vertical, 0, vertical)
            }
        }
        params.width = targetWidth
        params.height = targetHeight
        params.bottomMargin = gap
        bar.layoutParams = params
    }

    override fun close() {
        releaseTouch()
        removeCallbacks(redraw)
        strip.close()
    }

    private class Sample(context: Context) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val density = resources.displayMetrics.density * 0.8f
        private var title = 0
        private var subtitle = 0

        fun tint(tokens: UiStyle.Tokens) {
            setBackgroundColor(tokens.surfaceRaised)
            title = tokens.textMuted
            subtitle = tokens.divider
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            val save = canvas.save()
            canvas.scale(density, density)
            canvas.translate(18f, 10f)
            repeat(3) { index ->
                paint.color = when (index) {
                    0 -> 0xffffbf46.toInt()
                    1 -> 0xff69aaff.toInt()
                    else -> 0xff61c9ac.toInt()
                }
                canvas.drawRoundRect(0f, 4f, 29f, 24f, 4f, 4f, paint)
                canvas.drawRoundRect(0f, 1f, 14f, 10f, 3f, 3f, paint)
                paint.color = title
                val end = (width / density - 60f) * if (index == 1) 0.82f else 0.62f
                canvas.drawRoundRect(44f, 5f, 44f + end, 12f, 3f, 3f, paint)
                paint.color = subtitle
                canvas.drawRoundRect(44f, 19f, 44f + end * 0.65f, 25f, 3f, 3f, paint)
                canvas.translate(0f, 38f)
            }
            canvas.restoreToCount(save)
        }
    }
}
