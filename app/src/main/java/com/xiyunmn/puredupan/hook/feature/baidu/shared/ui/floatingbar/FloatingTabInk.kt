package com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.floatingbar

import android.annotation.TargetApi
import android.graphics.RectF
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.floatingbar.glass.GlassTabContent

/** 在原生标签行内区分图标、文字和角标。头像、会员标识和红点保留原色。 */
@TargetApi(33)
internal class FloatingTabInk(private val row: ViewGroup, button: Class<*>) {
    private val slots = (0 until row.childCount).mapNotNull { index ->
        val tab = row.getChildAt(index)
        if (button.isInstance(tab)) Slot(tab) else null
    }
    private val origin = IntArray(2)
    private val location = IntArray(2)

    private class Slot(val tab: View) {
        val title = if (tab is TextView) tab else tab.namedChild("tab_text")
        val icon = tab.namedChild("lottieAnimationView")
        private val badgeStub = tab.namedChild("red_dot_stub")
        private val circleStub = tab.namedChild("circle_view_stub")
        private var badgesLoaded = false
        private var circleLoaded = false
        val badges = mutableListOf<View>()

        fun resolveDecorations() {
            if (!badgesLoaded && badgeStub?.parent == null) {
                badgesLoaded = true
                tab.namedChild("tab_indicator")?.let(badges::add)
                tab.namedChild("tab_text_indicator")?.let(badges::add)
            }
            if (!circleLoaded && circleStub?.parent == null) {
                circleLoaded = true
                tab.namedChild("circleView")?.let(badges::add)
                tab.namedChild("circleView_sub")?.let(badges::add)
            }
        }
    }

    private fun bounds(view: View): RectF {
        view.getLocationInWindow(location)
        val x = (location[0] - origin[0]).toFloat()
        val y = (location[1] - origin[1]).toFloat()
        return RectF(x, y, x + view.width, y + view.height)
    }

    fun read(selected: View, night: Boolean, accent: Int): GlassTabContent? {
        row.getLocationInWindow(origin)
        val tabs = ArrayList<RectF>(slots.size)
        val labels = ArrayList<RectF>(slots.size)
        val icons = ArrayList<RectF>(slots.size)
        val badges = ArrayList<RectF>()
        var current: RectF? = null
        for (slot in slots) {
            val tab = slot.tab
            if (tab.parent !== row || tab.visibility != View.VISIBLE || tab.width <= 0) continue
            val rect = bounds(tab)
            tabs += rect
            if (tab === selected) current = rect
            slot.resolveDecorations()
            slot.title?.takeIf { it.visibility == View.VISIBLE }?.let { labels += bounds(it) }
            slot.icon?.takeIf { it.visibility == View.VISIBLE }?.let { icons += bounds(it) }
            for (badge in slot.badges) {
                if (badge.isShown && badge.width > 0) badges += bounds(badge)
            }
        }
        if (labels.isEmpty() && icons.isEmpty()) return null
        return GlassTabContent(
            tabs = tabs, tintAreas = labels, protectedAreas = badges, iconAreas = icons,
            neutralColor = if (night) 0xffe5e5e8.toInt() else 0xff202124.toInt(),
            accentColor = accent, selectedTab = current ?: return null, night = night,
        )
    }
}
