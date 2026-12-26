package com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.floatingbar

import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.ShapeDrawable
import android.graphics.drawable.shapes.PathShape
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.roundToInt

/** AI 是独立操作。保留宿主按钮和监听，单独绘制与页面标签等宽的静态图文。 */
internal class FloatingAiSlot private constructor(
    private val root: FrameLayout,
    private val slot: LinearLayout,
    private val original: View,
    private val area: View?,
    title: TextView?,
    private val kuku: Drawable?,
) {
    private val slotParams = slot.layoutParams
    private val originalParams = original.layoutParams
    private val originalAlpha = original.alpha
    private val areaParams = area?.layoutParams
    private val areaDescription = area?.contentDescription
    private val areaOffset = area?.let { view ->
        OwnedProperty({ view.translationX }, { view.translationX = it })
    }
    private val density = root.resources.displayMetrics.density
    private val icon = kuku?.let {
        // 黑白 K 的透明边缘占画布约三成。
        InsetDrawable(it, (-3 * density).roundToInt())
    } ?: outlineIcon(robot = area == null)
    private val label = TextView(root.context).apply {
        text = title?.text?.takeIf { it.isNotBlank() } ?: "AI"
        setTextSize(TypedValue.COMPLEX_UNIT_PX, title?.textSize ?: 11 * density)
        typeface = title?.typeface
        gravity = Gravity.CENTER
        includeFontPadding = false
        setSingleLine()
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        val size = (28 * density).roundToInt()
        icon.setBounds(0, 0, size, size)
        setCompoundDrawables(null, icon, null, null)
    }

    fun attach() {
        slot.layoutParams = LinearLayout.LayoutParams(0, MATCH_PARENT, 1f)
        original.layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT)
        original.alpha = 0f
        if (area != null && areaDescription.isNullOrBlank()) area.contentDescription = label.text
        root.addView(label, FrameLayout.LayoutParams(WRAP_CONTENT, MATCH_PARENT, Gravity.LEFT))
    }

    fun tint(night: Boolean) {
        val color = if (night) 0xffeeeeef.toInt() else 0xff101421.toInt()
        label.setTextColor(color)
        if (kuku == null) icon.setTint(color)
    }

    fun shift(offset: Float) {
        areaOffset?.update { it + offset }
    }

    fun align(tabs: LinearLayout) {
        val left = tabs.left + slot.left
        label.translationX = left + (slot.width - label.width) * 0.5f
        // 新版点击区独立挂在 content_view 下，隐藏其他标签后 AI 可能偏离屏幕中心。
        if (area == null || slot.width <= 0) return
        val params = area.layoutParams as FrameLayout.LayoutParams
        val margin = root.left + left - (root.parent as View).paddingLeft
        val gap = (root.layoutParams as FrameLayout.LayoutParams).bottomMargin
        if (params.width == slot.width && params.height == root.height && params.leftMargin == margin &&
            params.bottomMargin == gap && params.gravity == (Gravity.LEFT or Gravity.BOTTOM)
        ) return
        area.layoutParams = FrameLayout.LayoutParams(slot.width, root.height, Gravity.LEFT or Gravity.BOTTOM).apply {
            leftMargin = margin
            bottomMargin = gap
        }
    }

    fun close() {
        areaOffset?.close()
        root.removeView(label)
        original.alpha = originalAlpha
        original.layoutParams = originalParams
        slot.layoutParams = slotParams
        if (area != null) {
            area.layoutParams = areaParams
            area.contentDescription = areaDescription
        }
    }

    private fun outlineIcon(robot: Boolean): Drawable {
        val path = Path().apply {
            if (robot) {
                moveTo(7f, 22f)
                quadTo(3f, 21f, 3f, 16f)
                quadTo(3f, 12f, 6f, 10f)
                quadTo(7f, 4f, 14f, 4f)
                quadTo(21f, 4f, 22f, 10f)
                quadTo(25f, 12f, 25f, 16f)
                quadTo(25f, 22f, 19f, 22f)
                close()
                for (x in intArrayOf(11, 17)) {
                    moveTo(x.toFloat(), 13f)
                    rLineTo(0f, 2f)
                }
                moveTo(12f, 22f)
                lineTo(11f, 25f)
                moveTo(16f, 22f)
                lineTo(17f, 25f)
            } else {
                addCircle(14f, 14f, 10.5f, Path.Direction.CW)
                moveTo(13f, 11f)
                rLineTo(0.3f, 2f)
                moveTo(19f, 10f)
                rLineTo(0.3f, 2f)
                moveTo(15f, 16f)
                quadTo(16.5f, 17f, 18f, 15.6f)
            }
        }
        return ShapeDrawable(PathShape(path, 28f, 28f)).apply {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2f
            paint.strokeJoin = Paint.Join.ROUND
            paint.strokeCap = Paint.Cap.ROUND
        }
    }

    companion object {
        fun resolve(parent: FrameLayout, root: FrameLayout, tabs: LinearLayout): FloatingAiSlot? {
            val cloud = root.namedChild("aigc_cloud") ?: return null
            val slot = cloud.parent as? LinearLayout ?: return null
            if (slot.parent !== tabs || slot.visibility != View.VISIBLE) return null
            if (cloud.visibility == View.VISIBLE && cloud.isClickable) {
                return FloatingAiSlot(root, slot, cloud, null, null, null)
            }
            val afx = slot.namedChild("aigc_afx") ?: return null
            val area = parent.namedChild("aigc_afx_click_area") ?: return null
            if (afx.visibility != View.VISIBLE || area.parent !== parent || !area.isClickable ||
                area.layoutParams !is FrameLayout.LayoutParams
            ) return null
            val title = afx.namedChild("tab_text") as? TextView ?: return null
            val source = (afx.namedChild("iv_aigc_icon") as? ImageView)?.drawable ?: return null
            // 13.34.9 已使用库库AI文案，但仍是圆球。按宿主实际加载的图判断。
            val id = root.resources.getIdentifier("aigc_sidebar_kuku", "drawable", root.context.packageName)
            val reference = if (id != 0) root.context.getDrawable(id) else null
            val isKuku = reference != null && (source.constantState === reference.constantState ||
                (source is BitmapDrawable && reference is BitmapDrawable && source.bitmap === reference.bitmap))
            return FloatingAiSlot(root, slot, afx, area, title, reference.takeIf { isKuku })
        }
    }
}

internal fun View.namedChild(name: String): View? {
    val id = resources.getIdentifier(name, "id", context.packageName)
    return if (id != 0) findViewById(id) else null
}
