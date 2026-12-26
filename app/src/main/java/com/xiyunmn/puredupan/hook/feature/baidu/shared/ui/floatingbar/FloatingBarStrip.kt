package com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.floatingbar

import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.xiyunmn.puredupan.hook.config.model.BarToggle
import com.xiyunmn.puredupan.hook.config.model.FloatingBarStyle
import com.xiyunmn.puredupan.hook.core.XposedCompat
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.floatingbar.glass.GlassBackdropView
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.floatingbar.glass.glassEffects
import com.xiyunmn.puredupan.hook.ui.UiStyle

/** 设置预览和宿主底栏共用绘制、拾取、拖动与触感。 */
internal class FloatingBarStrip(
    private val root: FrameLayout,
    private val tabs: LinearLayout,
    button: Class<*>,
    initial: FloatingBarStyle,
) : AutoCloseable {
    val glass = GlassBackdropView(root.context, tabs) { error ->
        XposedCompat.logW("[FloatingBottomBar] glass: ${error.message}")
    }
    private val gesture = FloatingTabGesture(tabs, button, glass)
    private val ink = if (Build.VERSION.SDK_INT >= 33) FloatingTabInk(tabs, button) else null
    private val translation = OwnedProperty({ root.translationX }, { root.translationX = it })
    private val edge = 4 * root.resources.displayMetrics.density
    private var effects = initial.glassEffects()
    private var night = false
    private var accent = 0
    private var selected: View? = null
    private var closed = false
    private val tabLayout = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> configure() }

    init {
        gesture.enableHaptics(initial[BarToggle.HAPTICS])
    }

    fun attach(onShift: ((Float) -> Unit)? = null) {
        root.addView(glass, 0, layerParams())
        glass.foreground?.let { root.addView(it, layerParams()) }
        root.addView(gesture, FrameLayout.LayoutParams(-1, -1))
        glass.motion.onInteractionOffset = { offset ->
            translation.update { it + offset }
            onShift?.invoke(offset)
        }
        tabs.addOnLayoutChangeListener(tabLayout)
    }

    private fun layerParams() = FrameLayout.LayoutParams(-1, -1, Gravity.TOP or Gravity.LEFT)

    fun applyTheme(tokens: UiStyle.Tokens) {
        night = tokens.night
        accent = tokens.accent
        configure()
    }

    fun applyStyle(style: FloatingBarStyle) {
        gesture.enableHaptics(style[BarToggle.HAPTICS])
        effects = style.glassEffects()
        configure()
    }

    fun cancelTouch() = gesture.cancel()

    fun select(tab: View?) {
        selected = tab
        updateSelection()
    }

    private fun updateSelection() {
        val current = selected?.takeIf { it.parent === tabs && it.visibility == View.VISIBLE && it.width > 0 }
        gesture.select(current)
        if (Build.VERSION.SDK_INT >= 33 && ink != null) {
            glass.setTabContent(current?.let { ink.read(it, night, accent) })
        }
    }

    private fun configure() {
        if (closed || tabs.width <= 0 || tabs.height <= 0) return
        val parent = root.parent as? ViewGroup ?: return
        glass.configure(tabs.width, tabs.height, effects, night)
        glass.motion.setSelectionViewport(parent.paddingLeft - root.left + edge,
            parent.width - parent.paddingRight - root.left - edge)
        alignLayer(glass)
        glass.foreground?.let(::alignLayer)
        updateSelection()
    }

    private fun alignLayer(layer: View) {
        val params = layer.layoutParams as FrameLayout.LayoutParams
        val margin = -glass.halo
        if (params.leftMargin == margin) return
        params.setMargins(margin, margin, margin, margin)
        layer.layoutParams = params
    }

    override fun close() {
        if (closed) return
        closed = true
        tabs.removeOnLayoutChangeListener(tabLayout)
        gesture.close()
        glass.close()
        root.removeView(gesture)
        glass.foreground?.let(root::removeView)
        root.removeView(glass)
        translation.close()
    }
}
