package com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.floatingbar

import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.xiyunmn.puredupan.hook.config.SettingsSnapshot
import com.xiyunmn.puredupan.hook.config.runtime.HookSettings
import com.xiyunmn.puredupan.hook.feature.baidu.shared.runtime.BaiduFeatureRuntime
import com.xiyunmn.puredupan.hook.symbols.baidu.shared.BaiduBottomBarHookPoints
import com.xiyunmn.puredupan.hook.ui.UiStyle
import kotlin.math.roundToInt

/** 玻璃两层和原生标签行共用 rg_tabs_root，随宿主一起显隐、淡出和调整层级。 */
internal class FloatingBarSession(
    private val parent: FrameLayout,
    private val root: FrameLayout,
    val tabs: LinearLayout,
    private val button: Class<*>,
    settings: SettingsSnapshot,
) : AutoCloseable {
    private val density = root.resources.displayMetrics.density
    private val bounds = FloatingBarBounds(parent, root, settings.floatingBarStyle)
    private val background = OwnedProperty({ root.background }, { root.background = it })
    private val clipping = listOf(parent, root, tabs).flatMap { group ->
        listOf(
            OwnedProperty({ group.clipChildren }, { group.clipChildren = it }),
            OwnedProperty({ group.clipToPadding }, { group.clipToPadding = it }),
            OwnedProperty({ group.clipToOutline }, { group.clipToOutline = it }),
        )
    }
    private val decorations = listOfNotNull(
        root.namedChild("rg_tabs_bg"), root.namedChild("main_tab_raised_bg"), root.namedChild("aigc_hi_lottie"),
    ).map { view -> OwnedProperty({ view.alpha }, { view.alpha = it }) }
    private val ai = FloatingAiSlot.resolve(parent, root, tabs)
    val hasAiSlot get() = ai != null
    private val strip = FloatingBarStrip(root, tabs, button, settings.floatingBarStyle)
    private val glass get() = strip.glass
    private val insets = FloatingPageInsets(parent, glass::setSource)
    private val share = if (BaiduFeatureRuntime.isDomesticFamilyHost(root.context)) {
        tabs.namedChild(BaiduBottomBarHookPoints.SHARE_TAB_ID_NAME)
    } else null
    private val find = tabs.namedChild(BaiduBottomBarHookPoints.FIND_TAB_ID_NAME)
    private var webTab = false
    private val home = tabs.namedChild(BaiduBottomBarHookPoints.HOME_TAB_ID_NAME)
    var selectedHome: View? = null
        private set
    private var firstChild: View? = null
    private var page: ViewGroup? = null
    private var closed = false
    private val layout = View.OnLayoutChangeListener { _, l, t, r, b, oldL, oldT, oldR, oldB ->
        if (closed) return@OnLayoutChangeListener
        if (l != oldL || t != oldT || r != oldR || b != oldB) sizeBar()
        syncLayout()
    }

    fun attach(index: Int) {
        bounds.attach()
        clipping.forEach { it.set(false) }
        strip.attach { offset -> ai?.shift(offset) }
        ai?.attach()
        glass.onFocusRegained = ::refreshStyle
        glass.onBarVisibility = {
            if (root.visibility != View.VISIBLE) strip.cancelTouch()
            updateInsets()
        }
        glass.setOnApplyWindowInsetsListener { _, applied ->
            sizeBar()
            applied
        }
        UiStyle.bindTheme(glass) { tokens -> applyTheme(tokens) }
        parent.addOnLayoutChangeListener(layout)
        refreshSkin()
        select(index)
        if (parent.isLaidOut) syncLayout()
    }

    private fun refreshStyle() {
        val current = HookSettings.settingsSnapshot()
        if (!current.isBottomBarCustomEnabled || !current.isFloatingBottomBarEnabled ||
            current.floatingBarStyle == bounds.style
        ) return
        bounds.style = current.floatingBarStyle
        sizeBar()
        strip.applyStyle(current.floatingBarStyle)
    }

    fun refreshSkin() {
        background.set(null)
        bounds.skinChanged()
        decorations.forEach { it.set(0f) }
        applyTheme(UiStyle.tokens(root.context))
        sizeBar()
    }

    private fun applyTheme(tokens: UiStyle.Tokens) {
        ai?.tint(tokens.night)
        strip.applyTheme(tokens)
    }

    private fun sizeBar() {
        var count = if (ai == null) 0 else 1
        for (index in 0 until tabs.childCount) {
            val tab = tabs.getChildAt(index)
            if (tab.visibility == View.VISIBLE && button.isInstance(tab)) count++
        }
        bounds.update((count * 48 * density).roundToInt())
    }

    fun select(index: Int) {
        val selected = tabs.getChildAt(index)?.takeIf { button.isInstance(it) }
        selectedHome = selected?.takeIf { it === home }
        webTab = selected != null && (selected === share || selected === find)
        if (webTab) glass.setSource(null)
        strip.select(selected)
    }

    private fun syncLayout() {
        // SwitchTabHandler 在第 0 位交换子窗口。只取它的 content，避开系统栏和玻璃自身。
        val first = parent.getChildAt(0)
        if (first !== firstChild) {
            firstChild = first
            page = first?.takeIf { it !== root }?.findViewById(android.R.id.content)
            glass.setSource(null)
        }
        if (tabs.width <= 0 || tabs.height <= 0) return
        ai?.align(tabs)
        updateInsets()
    }

    private fun updateInsets() {
        if (closed || !root.isLaidOut) return
        insets.update(page?.takeIf { root.visibility == View.VISIBLE }, root.top, webTab)
    }

    override fun close() {
        if (closed) return
        closed = true
        parent.removeOnLayoutChangeListener(layout)
        glass.setOnApplyWindowInsetsListener(null)
        strip.close()
        insets.close()
        ai?.close()
        decorations.forEach { it.close() }
        background.close()
        clipping.forEach { it.close() }
        bounds.close()
    }
}
