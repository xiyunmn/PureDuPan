package com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.floatingbar

import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.MarginLayoutParams
import android.webkit.WebView
import android.widget.AbsListView
import android.widget.FrameLayout
import android.widget.RelativeLayout
import android.widget.ScrollView
import android.widget.Space
import com.xiyunmn.puredupan.hook.core.XposedCompat
import com.xiyunmn.puredupan.hook.symbols.baidu.shared.BaiduBottomBarHookPoints
import com.xiyunmn.puredupan.hook.symbols.baidu.shared.BaiduFilePageHookPoints
import java.util.ArrayDeque

/** 页面铺到窗口底部。只在列表末尾补足避让空间，切页时不改变子窗口尺寸。 */
internal class FloatingPageInsets(
    private val parent: FrameLayout,
    private val setSource: (View?) -> Unit,
) : AutoCloseable {
    private fun id(name: String) = parent.resources.getIdentifier(name, "id", parent.context.packageName)
        .takeIf { it != 0 } ?: Int.MIN_VALUE

    // 列表子类可能被重命名，按宿主加载的 AndroidX 基类识别。
    private val recycler = XposedCompat.findClassOrNull(BaiduBottomBarHookPoints.RECYCLER_VIEW, parent.context.classLoader)
    private val nestedScroll = XposedCompat.findClassOrNull(BaiduBottomBarHookPoints.NESTED_SCROLL_VIEW, parent.context.classLoader)
    private val panelId = id("home_page_panel")
    private val stickyId = id("sticky_nested_layout")
    private val headId = id("stickyHeadView")
    private val contentId = id("stickyContentView")
    private val appBarId = id("app_bar_layout")
    private val fileRootId = id("listview_root")
    private val fileSpaceId = id("bottom_empty_view")
    private val uploadId = id("add_new_upload")
    private val fileListId = id("list_recycler_view")
    private val fileBackgroundId = id("list_view_bg_layout")
    private val selectionId = id("bottom_selection_view_container")
    private val bottomToolsId = id("bottom_bar_layout")
    private val manageId = id("manage_group")
    private val addButtonId = id("add_button_layout")
    private val modeSwitchId = id("image_mode_switch_layout")
    private val myScrollId = id("scroll_view")
    private val myBottomId = id("about_me_bottom")
    private val imprintId = id("pager_tab_strip_layout")
    private val imprintSpaceId = id("bottom_area")
    private val vipId = id("web_view_title_bar")
    private val vipSpaceId = id("bottom_bar")
    private val webRootId = id("rootContainer")
    private val webContentId = id("web_content")
    private val shareLists = setOf(id("share_listview"), id("conversation_listview"))
    private val listIds = shareLists + id("listview") + fileListId
    private val clearance = (8 * parent.resources.displayMetrics.density).toInt()

    private val location = IntArray(2)
    private val branches = mutableListOf<Branch>()
    private val queue = ArrayDeque<ViewGroup>()
    private val targets = linkedMapOf<View, Target>()
    private var page: ViewGroup? = null
    private var barTop = 0
    private var pending = false
    private var nativeListsOnly = false
    private val continueDiscovery = Runnable {
        pending = false
        discover()
        applyInsets()
    }

    private class Branch(val group: ViewGroup) {
        private val children = Array(group.childCount) { group.getChildAt(it) }
        private val visibility = group.visibility
        fun changed() = group.childCount != children.size || group.visibility != visibility ||
            children.indices.any { group.getChildAt(it) !== children[it] }
    }

    private enum class Kind { PANEL, SPACER, SELECTION, HEAD, LIST, UPLOAD, WEB, WEB_SPACE }

    private inner class Target(val view: View, val kind: Kind, val anchor: View? = null) : AutoCloseable {
        var found = true
        private val value = when (kind) {
            Kind.PANEL, Kind.UPLOAD -> OwnedProperty(
                { (view.layoutParams as MarginLayoutParams).bottomMargin },
                { value -> view.layoutParams = (view.layoutParams as MarginLayoutParams).apply { bottomMargin = value } },
            )
            Kind.SPACER, Kind.WEB_SPACE -> OwnedProperty(
                { view.layoutParams.height },
                { value -> view.layoutParams = view.layoutParams.apply { height = value } },
            )
            Kind.SELECTION -> OwnedProperty({ view.minimumHeight }, { view.minimumHeight = it })
            Kind.HEAD, Kind.LIST, Kind.WEB -> OwnedProperty(
                { view.paddingBottom },
                { value -> view.setPadding(view.paddingLeft, view.paddingTop, view.paddingRight, value) },
            )
        }
        // 旧文件列表可直接挂在 listview_root，也可嵌在刷新布局的背景层中。
        private val clipListPadding = view is AbsListView && when ((view.parent as? View)?.id) {
            fileRootId, fileBackgroundId -> false
            else -> true
        }
        private val clipping = if (kind == Kind.LIST && view is ViewGroup) {
            OwnedProperty({ view.clipToPadding }, { view.clipToPadding = it })
        } else null

        fun apply(space: Int) {
            when (kind) {
                Kind.PANEL, Kind.SPACER -> value.update { if (it > 0) 0 else it }
                Kind.SELECTION -> {
                    // 宿主隐藏多选按钮时仍保留可见的零高外层。只有实际占位时才恢复最小高度。
                    val group = view as ViewGroup
                    val hasControls = (0 until group.childCount).any { index ->
                        val child = group.getChildAt(index)
                        child.visibility == View.VISIBLE && child.height > 0
                    }
                    if (hasControls) value.close() else value.set(0)
                }
                Kind.HEAD -> if (anchor?.visibility != View.VISIBLE) value.update { maxOf(it, space) } else value.close()
                Kind.UPLOAD, Kind.WEB, Kind.WEB_SPACE -> value.update { maxOf(it, space) }
                Kind.LIST -> {
                    value.update { maxOf(it, space) }
                    // 文件页用内边距停靠最后一行，滚动中的行仍可绘制到列表底边。
                    if (space > 0) clipping?.set(clipListPadding) else clipping?.close()
                }
            }
        }

        override fun close() {
            value.close()
            clipping?.close()
        }
    }

    fun update(content: ViewGroup?, top: Int, webTab: Boolean) {
        barTop = top
        if (content !== page) {
            close()
            page = content
        }
        if (content == null) return
        // 切换标签和交换子窗口异步发生。旧页面在真正离开前一直沿用更严格的采样范围。
        if (webTab) nativeListsOnly = true
        if (!pending && (branches.isEmpty() || branches.any { it.changed() })) {
            targets.values.forEach { it.found = false }
            branches.clear()
            queue.add(content)
            discover()
        }
        applyInsets()
    }

    private fun bind(view: View, kind: Kind, anchor: View? = null) {
        val previous = targets[view]
        if (previous != null && previous.kind == kind && previous.anchor === anchor) {
            previous.found = true
            return
        }
        previous?.close()
        targets[view] = Target(view, kind, anchor)
    }

    private fun ViewGroup.directChild(id: Int): View? {
        for (index in 0 until childCount) {
            val child = getChildAt(index)
            if (child.id == id) return child
        }
        return null
    }

    /** child_fragment_file_list 多一层背景容器，fragment_file_list 则直接锚定多选区。 */
    private fun bindFileList(list: ViewGroup) {
        val container = (list.parent as? ViewGroup)?.takeIf { it.id == fileBackgroundId } ?: list
        val root = container.parent as? RelativeLayout
        val params = container.layoutParams as? RelativeLayout.LayoutParams
        if (root == null || params?.getRule(RelativeLayout.ABOVE) != selectionId) {
            bind(list, Kind.LIST)
            return
        }
        val selection = root.directChild(selectionId) as? ViewGroup
        if (selection != null) bind(selection, Kind.SELECTION)
        val tools = root.directChild(bottomToolsId)
        val manage = root.directChild(manageId) as? ViewGroup
        val upload = manage?.directChild(addButtonId)
        if (upload != null) bind(manage, Kind.UPLOAD, tools)
        root.directChild(modeSwitchId)?.let { bind(it, Kind.UPLOAD, tools) }
        bind(list, Kind.LIST, upload)
    }

    private fun bindLegacyFiles(view: ViewGroup) {
        val root = view.parent as? ViewGroup ?: return
        root.directChild(fileSpaceId)?.let { bind(it, Kind.SPACER) }
        val upload = view.findViewById<View>(uploadId)?.parent as? View ?: return
        if (upload.parent === view && upload.layoutParams is MarginLayoutParams) bind(upload, Kind.UPLOAD)
    }

    // 懒加载分支变化时复用仍有效的目标。列表尺寸在应用阶段判断，兼容首次测量为零的情况。
    private fun discover() {
        var budget = 96
        while (queue.isNotEmpty() && budget-- > 0) {
            val view = queue.removeFirst()
            if (view is WebView) {
                nativeListsOnly = true
                continue
            }
            if (view.visibility == View.GONE) {
                branches += Branch(view)
                continue
            }
            when (view.id) {
                panelId -> if (view.layoutParams is FrameLayout.LayoutParams) bind(view, Kind.PANEL)
                stickyId -> {
                    val head = view.directChild(headId)
                    if (head != null) bind(head, Kind.HEAD, view.findViewById(contentId))
                }
                fileRootId -> bindLegacyFiles(view)
                imprintId -> (view.parent as? ViewGroup)?.directChild(imprintSpaceId)?.let { bind(it, Kind.SPACER) }
                webRootId -> if (view.directChild(webContentId) != null) {
                    nativeListsOnly = true
                    bind(view, Kind.WEB)
                }
                vipId -> (view.parent as? View)?.findViewById<View>(vipSpaceId)?.let {
                    if (it is Space) {
                        nativeListsOnly = true
                        bind(it, Kind.WEB_SPACE)
                    }
                }
            }
            if (view.id == fileListId || view.javaClass.name == BaiduFilePageHookPoints.FILE_LIST_RECYCLER_VIEW) {
                bindFileList(view)
                continue
            }
            val mine = view.id == myScrollId && view.findViewById<View>(myBottomId) != null
            if (mine) {
                val coordinator = view.parent as? ViewGroup
                if (coordinator != null && coordinator.parent === page && coordinator.layoutParams is MarginLayoutParams) {
                    bind(coordinator, Kind.PANEL)
                }
            }
            if (mine || view.id in listIds || view is AbsListView || view is ScrollView ||
                nestedScroll?.isInstance(view) == true || recycler?.isInstance(view) == true
            ) {
                bind(view, Kind.LIST)
                continue
            }
            branches += Branch(view)
            for (index in 0 until view.childCount) {
                val child = view.getChildAt(index) as? ViewGroup ?: continue
                if (child.id != headId && child.id != appBarId) queue.add(child)
            }
        }
        if (queue.isNotEmpty()) {
            pending = parent.post(continueDiscovery)
        } else {
            val iterator = targets.values.iterator()
            while (iterator.hasNext()) {
                val target = iterator.next()
                if (!target.found) {
                    target.close()
                    iterator.remove()
                }
            }
        }
    }

    private fun windowTop(view: View): Int {
        view.getLocationInWindow(location)
        return location[1]
    }

    // 子目录入场时新旧列表会同时挂在同一页面。分批检查新分支期间，只采样
    // 仍在底栏下方的原生文件列表，避免把尚未检查的整页交给离屏渲染。
    private fun visibleFileList(top: Int): View? {
        parent.getLocationInWindow(location)
        val center = location[0] + parent.width / 2
        for (target in targets.values) {
            if (target.kind != Kind.LIST) continue
            val view = target.view
            val files = view.id == fileListId || view.javaClass.name == BaiduFilePageHookPoints.FILE_LIST_RECYCLER_VIEW ||
                view is AbsListView && (view.parent as? View)?.id.let { it == fileRootId || it == fileBackgroundId }
            if (!files || !view.isAttachedToWindow || !view.isShown || view.alpha <= 0f) continue
            val y = windowTop(view)
            if (location[0] < center && location[0] + view.width > center &&
                y <= top && y + view.height > top + clearance
            ) return view
        }
        return null
    }

    private fun applyInsets() {
        val content = page ?: return
        val extent = (parent.height - barTop).coerceAtLeast(0)
        val top = windowTop(parent) + barTop - clearance
        var nativeList: View? = null
        for (target in targets.values) {
            val view = target.view
            if (!target.found || !view.isAttachedToWindow) continue
            when (target.kind) {
                Kind.LIST -> {
                    if (view.height <= 0 || !view.isShown) continue
                    if (view.id !in listIds && view.id != myScrollId &&
                        (view.width < parent.width * 0.75f || view.height < parent.height * 0.4f)
                    ) {
                        target.close()
                        continue
                    }
                    val bottom = windowTop(view) + view.height
                    if (nativeListsOnly && view.id in shareLists && view is AbsListView &&
                        location[0] < parent.width / 2 && location[0] + view.width > parent.width / 2
                    ) nativeList = view
                    val button = target.anchor
                    val end = if (button != null && button.isShown && button.height > 0) {
                        minOf(top, windowTop(button) - clearance)
                    } else top
                    val overlap = (bottom - end).coerceAtLeast(0)
                    // 折叠头展开时 NestedScrollView 的下沿会暂时超出窗口。
                    val space = if (view.id == myScrollId) minOf(overlap, extent + clearance) else overlap
                    target.apply(space.coerceAtMost((view.height - clearance).coerceAtLeast(0)))
                }
                Kind.UPLOAD -> {
                    val group = view.parent as? ViewGroup ?: continue
                    val anchor = target.anchor?.takeIf { it.visibility != View.GONE && it.parent === group }
                    val baseline = windowTop(group) + (anchor?.top ?: (group.height - group.paddingBottom))
                    target.apply((baseline - top).coerceAtLeast(0))
                }
                Kind.WEB -> target.apply((windowTop(view) + view.height - top).coerceAtLeast(0))
                else -> target.apply(extent + clearance)
            }
        }
        // 共享页面会预加载相邻 WebView。只允许采样当前可见的原生会话列表。
        setSource(when {
            pending && nativeListsOnly -> null
            pending -> visibleFileList(top)
            nativeListsOnly -> nativeList
            else -> content
        })
    }

    override fun close() {
        parent.removeCallbacks(continueDiscovery)
        pending = false
        nativeListsOnly = false
        queue.clear()
        branches.clear()
        targets.values.forEach { it.close() }
        targets.clear()
        page = null
        setSource(null)
    }
}
