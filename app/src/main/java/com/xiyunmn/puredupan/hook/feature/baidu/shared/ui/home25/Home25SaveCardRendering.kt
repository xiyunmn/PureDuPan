package com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.home25

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import com.xiyunmn.puredupan.hook.config.runtime.HookSettings
import com.xiyunmn.puredupan.hook.core.XposedCompat
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeCardLayoutRules
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeHostViewAccess.errorSummary
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeHostViewAccess.findHostView
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeSaveCardBindingResolver
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeSaveCardLongPressCompat
import com.xiyunmn.puredupan.hook.runtime.HotReloadFailures
import com.xiyunmn.puredupan.hook.runtime.ModuleLifetime
import com.xiyunmn.puredupan.hook.symbols.baidu.shared.BaiduHomeCardHookPoints
import io.github.libxposed.api.XposedModule
import java.lang.ref.WeakReference
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.util.Collections
import java.util.WeakHashMap
import org.xmlpull.v1.XmlPullParser

/** 管理转存及订阅的纵向容器、原生行绑定与视图恢复。 */
internal object Home25SaveCardRendering {
    const val SAVE_CARD_TARGET = "home:save-card"

    private val verticalSaveGroups = Collections.synchronizedMap(WeakHashMap<ViewGroup, Boolean>())
    private val verticalSaveHeightGuards = Collections.synchronizedMap(WeakHashMap<View, View.OnLayoutChangeListener>())
    private val savedRowBinders = mutableMapOf<Class<*>, Method?>()
    private val subscriptionRowBinders = mutableMapOf<Class<*>, Pair<Method, Method>?>()
    private val saveTabListenerFields = mutableMapOf<Class<*>, Field?>()
    private val saveTabSelectionHooks = mutableSetOf<Method>()
    private val wrappers = WeakHashMap<VerticalSaveRows, Boolean>()
    private val originalRowTags = WeakHashMap<View, Any?>()
    private val originalHeights = WeakHashMap<View, Int>()
    private val saveCardTargets = mutableListOf<SaveCardTarget>()

    private class SaveCardTarget(card: ViewGroup) {
        val card = WeakReference(card)
        var state: WeakReference<Any>? = null
    }

    data class ViewHooks(val count: Int, val horizontalGroupClassNames: List<String>)

    fun exportState(targets: MutableList<Array<Any?>>) {
        saveCardTargets.forEach { target ->
            target.card.get()?.let { card ->
                targets += arrayOf<Any?>(SAVE_CARD_TARGET, card, target.state?.get())
            }
        }
    }

    fun restoreCard(mod: XposedModule, cl: ClassLoader, card: ViewGroup?, state: Any?) {
        if (!isSaveCardVerticalLayoutEnabled() || HookSettings.isHomeSaveSectionHidden || card == null) return
        val cardClass = XposedCompat.findClassOrNull(card.javaClass.name, cl) ?: return
        applySaveCardVerticalLayout(card, state)
        prepareVerticalSaveRows(card)
        hookSaveCardTabSelection(mod, card, cardClass)
    }

    fun disposeForReload(failures: HotReloadFailures) {
        val guardsSnapshot = synchronized(verticalSaveHeightGuards) {
            verticalSaveHeightGuards.toMap().also { verticalSaveHeightGuards.clear() }
        }
        guardsSnapshot.forEach { (view, listener) ->
            failures.run("home: height listener") { view.removeOnLayoutChangeListener(listener) }
        }
        failures.run("HomeSaveCardLongPressCompat") { HomeSaveCardLongPressCompat.disposeForReload(failures) }
        originalRowTags.toMap().forEach { (view, tag) -> failures.run("home: row tag") { view.tag = tag } }
        originalRowTags.clear()
        wrappers.keys.toList().forEach { wrapper -> failures.run("home: vertical rows") { wrapper.restore() } }
        wrappers.clear()
        originalHeights.toMap().forEach { (view, height) ->
            failures.run("home: original height") {
                view.layoutParams?.let { it.height = height; view.layoutParams = it }
            }
        }
        originalHeights.clear()
        verticalSaveGroups.clear()
        saveCardTargets.clear()
        savedRowBinders.clear()
        subscriptionRowBinders.clear()
        saveTabListenerFields.clear()
        saveTabSelectionHooks.clear()
    }

    fun hookCardViews(mod: XposedModule, cl: ClassLoader, cardViewClassNames: List<String>): ViewHooks {
        var count = 0
        val groupClasses = linkedSetOf<String>()

        cardViewClassNames.distinct().forEach { className ->
            val clazz = XposedCompat.findClassOrNull(className, cl) ?: return@forEach
            // 私有 initView 可能被 R8/ART 内联，未找到时仍需安装构造器、状态渲染与横向触摸 Hook。
            clazz.declaredMethods.firstOrNull { method ->
                method.name == "initView" &&
                    method.returnType == Void.TYPE &&
                    method.parameterTypes.isEmpty()
            }?.apply { isAccessible = true }?.let { initView ->
                mod.hook(initView).setId("HomeCustomizeHook:hookSaveCardVerticalLayout:initView").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    val result = chain.proceed()
                    if (isSaveCardVerticalLayoutEnabled() && !HookSettings.isHomeSaveSectionHidden) {
                        val card = chain.thisObject as? ViewGroup
                        applySaveCardVerticalLayout(card)
                        if (card != null) {
                            prepareVerticalSaveRows(card)
                            hookSaveCardTabSelection(mod, card, clazz)
                        }
                    }
                    result
                }
                count++
            }
            clazz.declaredConstructors.firstOrNull { constructor ->
                constructor.parameterTypes.contentEquals(
                    arrayOf(Context::class.java, android.util.AttributeSet::class.java),
                )
            }?.let { constructor ->
                mod.hook(constructor).setId("HomeCustomizeHook:hookSaveCardVerticalLayout:constructor").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    val result = chain.proceed()
                    if (isSaveCardVerticalLayoutEnabled() && !HookSettings.isHomeSaveSectionHidden) {
                        (chain.thisObject as? ViewGroup)?.let { card ->
                            applySaveCardVerticalLayout(card)
                            prepareVerticalSaveRows(card)
                            hookSaveCardTabSelection(mod, card, clazz)
                        }
                    }
                    result
                }
                count++
            }
            count += hookSaveCardStateRendering(mod, cl, clazz)
            if (className.contains(".ui.view.fragment.NewHomeSaveCardView")) {
                groupClasses += className.replace(
                    ".ui.view.fragment.NewHomeSaveCardView",
                    ".ui.view.view.HorizontalScrollViewGroup",
                )
            }
        }
        return ViewHooks(count, groupClasses.toList())
    }

    fun hookHorizontalTouch(mod: XposedModule, cl: ClassLoader, groupClassNames: List<String>): Int {
        var count = 0
        groupClassNames.forEach { className ->
            val clazz = XposedCompat.findClassOrNull(className, cl) ?: return@forEach
            listOf("onInterceptTouchEvent", "onTouchEvent").forEach { methodName ->
                val method = XposedCompat.findMethodOrNull(clazz, methodName, MotionEvent::class.java)
                    ?: return@forEach
                mod.hook(method).setId("HomeCustomizeHook:hookSaveCardVerticalLayout:method").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    val group = chain.thisObject as? ViewGroup
                    if (group != null && verticalSaveGroups.containsKey(group)) {
                        false
                    } else {
                        chain.proceed()
                    }
                }
                count++
            }
        }
        return count
    }

    private fun hookSaveCardStateRendering(
        mod: XposedModule,
        cl: ClassLoader,
        cardClass: Class<*>,
    ): Int {
        for (suffix in BaiduHomeCardHookPoints.SAVE_STATE_COLLECTOR_SUFFIXES) {
            val collector = XposedCompat.findClassOrNull(cardClass.name + suffix, cl) ?: continue
            val callback = HomeSaveCardBindingResolver.stateCollector(collector, cardClass) ?: continue
            mod.hook(callback.method).setId("HomeCustomizeHook:hookSaveCardStateRendering:callback-method").intercept { chain ->
                if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                val result = chain.proceed()
                if (isSaveCardVerticalLayoutEnabled() && !HookSettings.isHomeSaveSectionHidden) {
                    applySaveCardVerticalLayout(callback.owner.get(chain.thisObject) as? View, chain.args[0])
                }
                result
            }
            return 1
        }
        val methods = cardClass.declaredMethods.filter(::isSaveCardStateRenderMethod)
        methods.forEach { method ->
            method.isAccessible = true
            mod.hook(method).setId("HomeCustomizeHook:hookSaveCardStateRendering:method").intercept { chain ->
                if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                val result = chain.proceed()
                if (isSaveCardVerticalLayoutEnabled() && !HookSettings.isHomeSaveSectionHidden) {
                    applySaveCardVerticalLayout(chain.thisObject as? View, chain.args[0])
                }
                result
            }
        }
        return methods.size
    }

    private fun hookSaveCardTabSelection(
        mod: XposedModule,
        card: ViewGroup,
        cardClass: Class<*>,
    ) {
        val tabs = findHostView<View>(card, "save_card_tab") ?: return
        runCatching {
            val listenersField = saveTabListenerFields.getOrPut(tabs.javaClass) {
                generateSequence(tabs.javaClass as Class<*>?) { it.superclass }
                    .firstOrNull { it.name == "com.google.android.material.tabs.TabLayout" }
                    ?.getDeclaredField("selectedListeners")
                    ?.takeIf { List::class.java.isAssignableFrom(it.type) }
                    ?.apply { isAccessible = true }
            } ?: return
            val tabClass = XposedCompat.findClassOrNull(
                "com.google.android.material.tabs.TabLayout\$Tab", cardClass.classLoader ?: return,
            ) ?: return
            val listeners = listenersField.get(tabs) as? List<*> ?: return
            listeners.filterNotNull().forEach { listener ->
                val callback = HomeSaveCardBindingResolver.tabSelectionCallback(
                    listener.javaClass, cardClass, tabClass,
                ) ?: return@forEach
                if (callback.owner.get(listener) !== card || callback.method in saveTabSelectionHooks) {
                    return@forEach
                }
                mod.hook(callback.method).setId("HomeCustomizeHook:hookSaveCardTabSelection:callback-method").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    val result = chain.proceed()
                    if (isSaveCardVerticalLayoutEnabled() && !HookSettings.isHomeSaveSectionHidden) {
                        applySaveCardVerticalLayout(callback.owner.get(chain.thisObject) as? View)
                    }
                    result
                }
                saveTabSelectionHooks.add(callback.method)
            }
        }.onFailure {
            XposedCompat.logW("[HomeCustomizeHook] save tab callback hook failed: ${errorSummary(it)}")
        }
    }

    private fun applySaveCardVerticalLayout(cardView: View?, state: Any? = null) {
        if (cardView !is ViewGroup) return
        saveCardTargets.removeAll { it.card.get() == null }
        val target = saveCardTargets.firstOrNull { it.card.get() === cardView }
            ?: SaveCardTarget(cardView).also { saveCardTargets += it }
        if (state != null) target.state = WeakReference(state)
        if (state != null) HomeSaveCardLongPressCompat.dismiss(cardView)
        val saveGroup = findHostView<ViewGroup>(cardView, "horizontalScrollView")
        val subscribeGroup = findHostView<ViewGroup>(cardView, "linkHorizontalScrollView")
        val contentArea = findHostView<View>(cardView, "fh_save_date_area")

        verticalizeSaveGroup(
            group = saveGroup,
            rowIdNames = listOf("root_one_layout", "root_two_layout", "root_three_layout"),
            innerIdNames = listOf("fh_cl_one", "fh_cl_two", "fh_cl_three"),
        )
        verticalizeSaveGroup(
            group = subscribeGroup,
            rowIdNames = listOf("link_root_one_layout", "link_root_two_layout", "link_root_three_layout"),
            innerIdNames = listOf("update_root"),
        )
        for ((group, subscription) in listOf(saveGroup to false, subscribeGroup to true)) {
            val wrapper = group?.getChildAt(0) as? VerticalSaveRows ?: continue
            for (index in 0 until minOf(3, wrapper.childCount)) {
                HomeSaveCardLongPressCompat.bind(cardView, wrapper.getChildAt(index), index, subscription)
            }
        }
        if (state != null) {
            val subscriptionItems = readSaveCardStateList(state, ".UpdatedDataInfo")
            updateVerticalSaveRows(
                cardView = cardView,
                group = saveGroup,
                items = readSaveCardStateList(state, ".SavedDataInfo"),
                isSubscription = false,
            )
            updateVerticalSaveRows(
                cardView = cardView,
                group = subscribeGroup,
                items = subscriptionItems,
                isSubscription = true,
            )
        }
        enforceWrapContentHeight(contentArea)
        installSaveCardHeightGuard(contentArea, saveGroup, subscribeGroup)
    }

    private fun prepareVerticalSaveRows(card: ViewGroup) {
        for (subscription in listOf(false, true)) {
            val limit = if (subscription) effectiveLinkLimit() else effectiveSaveLimit()
            val group = findHostView<ViewGroup>(
                card, if (subscription) "linkHorizontalScrollView" else "horizontalScrollView",
            ) ?: continue
            val wrapper = group.getChildAt(0) as? VerticalSaveRows ?: continue
            for (index in 3 until limit) {
                if (obtainExtraSaveRow(card, wrapper, index, subscription) == null) break
            }
        }
    }

    private fun obtainExtraSaveRow(
        card: ViewGroup, wrapper: VerticalSaveRows, index: Int, subscription: Boolean,
    ): SaveRow? {
        wrapper.extraRows.getOrNull(index - 3)?.let { return it }
        if (wrapper.extraRows.size != index - 3) return null
        val row = inflateSaveCardRow(card, wrapper, subscription) ?: return null
        row.id = View.NO_ID
        val originalTag = row.tag
        if (!originalRowTags.containsKey(row)) originalRowTags[row] = originalTag
        row.visibility = View.GONE
        row.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            HomeCardLayoutRules.rowHeight(
                row.layoutParams?.height ?: ViewGroup.LayoutParams.WRAP_CONTENT,
                wrapper.rowHeight,
            ),
        )
        return SaveRow(row).also {
            wrapper.addView(row)
            wrapper.extraRows.add(it)
            // 先绑定长按（记录真实原始 tag），再写入索引 tag。
            HomeSaveCardLongPressCompat.bind(card, row, index, subscription)
            row.tag = index.toString()
        }
    }

    private class VerticalSaveRows(context: Context, val rowHeight: Int) : LinearLayout(context) {
        data class OriginalRow(
            val view: View,
            val parent: ViewGroup,
            val index: Int,
            val params: ViewGroup.LayoutParams,
            val visibility: Int,
        )
        var group: ViewGroup? = null
        val originalChildren = mutableListOf<Pair<View, ViewGroup.LayoutParams>>()
        val originalRows = mutableListOf<OriginalRow>()
        val innerWidths = mutableListOf<Pair<View, Int>>()
        val extraRows = mutableListOf<SaveRow>()

        fun restore() {
            val owner = group ?: return
            originalRows.forEach { (view, _, _, _, _) -> (view.parent as? ViewGroup)?.removeView(view) }
            if (parent === owner) owner.removeView(this)
            originalChildren.forEachIndexed { index, (view, params) ->
                if (view.parent == null) owner.addView(view, index.coerceAtMost(owner.childCount), params)
            }
            originalRows.sortedBy { it.index }.forEach { row ->
                if (row.view.parent == null) {
                    row.parent.addView(row.view, row.index.coerceAtMost(row.parent.childCount), row.params)
                }
                row.view.layoutParams = row.params
                row.view.visibility = row.visibility
            }
            innerWidths.forEach { (view, width) ->
                view.layoutParams?.let { params ->
                    params.width = width
                    view.layoutParams = params
                }
            }
            extraRows.forEach { holder ->
                holder.view.setOnClickListener(null)
                findHostView<View>(holder.view, "fh_cl_one")?.setOnClickListener(null)
            }
            removeAllViews()
            group = null
        }

        init {
            orientation = VERTICAL
        }
    }

    private class SaveRow(val view: View) {
        var item: Any? = null
        var itemHash: Int = 0
        var subscriptionBinding: Any? = null
    }

    private fun updateVerticalSaveRows(
        cardView: ViewGroup,
        group: ViewGroup?,
        items: List<*>,
        isSubscription: Boolean,
    ) {
        if (group == null || !verticalSaveGroups.containsKey(group)) return
        val wrapper = group.getChildAt(0) as? VerticalSaveRows ?: return

        val validItems = items.filterNotNull()
        val limit = if (isSubscription) effectiveLinkLimit() else effectiveSaveLimit()
        val visibleCount = minOf(limit, validItems.size)
        for (index in 0 until minOf(3, wrapper.childCount)) {
            wrapper.getChildAt(index).visibility = if (index < visibleCount) View.VISIBLE else View.GONE
        }

        for (index in 3 until visibleCount) {
            val item = validItems[index]
            val holder = obtainExtraSaveRow(cardView, wrapper, index, isSubscription) ?: return
            val hash = item.hashCode()
            if (holder.item !== item || holder.itemHash != hash) {
                val bound = if (isSubscription) {
                    bindSubscriptionRow(cardView, holder, item)
                } else {
                    bindSavedRow(cardView, holder.view, item)
                }
                if (!bound) {
                    holder.view.visibility = View.GONE
                    holder.item = null
                    holder.itemHash = 0
                    continue
                }
                holder.item = item
                holder.itemHash = hash
            }
            holder.view.visibility = View.VISIBLE
        }
        wrapper.extraRows.drop((visibleCount - 3).coerceAtLeast(0)).forEach { holder ->
            holder.view.visibility = View.GONE
            holder.item = null
            holder.itemHash = 0
        }
    }

    private fun inflateSaveCardRow(
        cardView: ViewGroup,
        wrapper: ViewGroup,
        isSubscription: Boolean,
    ): View? {
        val layoutName = when {
            cardView.javaClass.name.contains(".guest25ai.") -> "guest_home25ai_fragment_feed_save"
            cardView.javaClass.name.contains(".home25ai.") -> "home25ai_fragment_feed_save"
            else -> "new_fh_fragment_save"
        }
        val layoutId = cardView.resources.getIdentifier(layoutName, "layout", cardView.context.packageName)
        if (layoutId == 0) return null
        val groupName = if (isSubscription) "linkHorizontalScrollView" else "horizontalScrollView"
        val rowName = if (isSubscription) "link_root_one_layout" else "root_one_layout"
        val groupId = cardView.resources.getIdentifier(groupName, "id", cardView.context.packageName)
        val rowId = cardView.resources.getIdentifier(rowName, "id", cardView.context.packageName)
        if (groupId == 0 || rowId == 0) return null
        return runCatching {
            cardView.resources.getLayout(layoutId).use { parser ->
                while (parser.next() != XmlPullParser.END_DOCUMENT) {
                    if (parser.eventType != XmlPullParser.START_TAG ||
                        parser.getAttributeResourceValue("http://schemas.android.com/apk/res/android", "id", 0) != groupId
                    ) continue
                    val row = LayoutInflater.from(cardView.context).inflate(parser, wrapper, false)
                    return@use row.takeIf { it.id == rowId }
                }
                null
            }
        }.getOrElse {
            XposedCompat.logW("[HomeCustomizeHook] inflate native save row failed: ${errorSummary(it)}")
            null
        }
    }

    private fun bindSavedRow(cardView: ViewGroup, row: View, item: Any): Boolean {
        val method = savedRowBinders.getOrPut(cardView.javaClass) {
            cardView.javaClass.declaredMethods.firstOrNull { candidate ->
                candidate.returnType == Void.TYPE &&
                    candidate.parameterTypes.size == 7 &&
                    candidate.parameterTypes[0].name.endsWith(".UIConstraintLayout") &&
                    candidate.parameterTypes[6].isInstance(item)
            }?.apply { isAccessible = true }
        } ?: return false
        val constraint = findHostView<View>(row, "fh_cl_one") ?: return false
        val img = findHostView<View>(row, "fh_one_img") ?: return false
        val play = findHostView<View>(row, "fh_one_play") ?: return false
        val title = findHostView<View>(row, "fh_one_title") ?: return false
        val time = findHostView<View>(row, "fh_one_time") ?: return false
        val toPath = findHostView<View>(row, "fh_one_to_path") ?: return false
        return runCatching {
            method.invoke(cardView, constraint, img, play, title, time, toPath, item)
            constraint.setOnClickListener { openSavedItem(cardView, item) }
            constraint.layoutParams?.let { params ->
                if (params.width != ViewGroup.LayoutParams.MATCH_PARENT) {
                    params.width = ViewGroup.LayoutParams.MATCH_PARENT
                    constraint.layoutParams = params
                }
            }
            true
        }.getOrElse { error ->
            XposedCompat.logW("[HomeCustomizeHook] bind extra saved row failed: ${errorSummary(error)}")
            false
        }
    }

    private fun bindSubscriptionRow(cardView: ViewGroup, holder: SaveRow, item: Any): Boolean {
        val methods = subscriptionRowBinders.getOrPut(cardView.javaClass) {
            HomeSaveCardBindingResolver.subscriptionBinder(cardView.javaClass, item.javaClass, View::class.java)
        } ?: return false
        val row = holder.view
        val updateRoot = findHostView<View>(row, "update_root") ?: return false
        return runCatching {
            val binding = holder.subscriptionBinding ?: methods.second.invoke(null, updateRoot).also {
                holder.subscriptionBinding = it
            }
            methods.first.invoke(cardView, binding, item)
            (cardView as? View.OnClickListener)?.let(row::setOnClickListener)
            updateRoot.layoutParams?.let { params ->
                if (params.width != ViewGroup.LayoutParams.MATCH_PARENT) {
                    params.width = ViewGroup.LayoutParams.MATCH_PARENT
                    updateRoot.layoutParams = params
                }
            }
            true
        }.getOrElse { error ->
            XposedCompat.logW("[HomeCustomizeHook] bind extra subscription row failed: ${errorSummary(error)}")
            false
        }
    }

    private fun openSavedItem(cardView: ViewGroup, item: Any) {
        runCatching {
            val viewModelGetter = cardView.javaClass.declaredMethods.firstOrNull { method ->
                method.parameterTypes.isEmpty() &&
                    method.returnType.name.endsWith(".NewHomeSaveCardViewModel")
            }?.apply { isAccessible = true } ?: return
            val viewModel = viewModelGetter.invoke(cardView) ?: return
            val activity = findActivity(cardView.context) ?: return
            val previewMethod = viewModel.javaClass.declaredMethods.firstOrNull { method ->
                method.returnType == Void.TYPE &&
                    method.parameterTypes.size == 2 &&
                    Activity::class.java.isAssignableFrom(method.parameterTypes[0]) &&
                    method.parameterTypes[1].isInstance(item)
            }?.apply { isAccessible = true } ?: return
            previewMethod.invoke(viewModel, activity, item)
        }.onFailure { error ->
            XposedCompat.logW("[HomeCustomizeHook] open extra saved item failed: ${errorSummary(error)}")
        }
    }

    private tailrec fun findActivity(context: Context?): Activity? = when (context) {
        is Activity -> context
        is ContextWrapper -> findActivity(context.baseContext)
        else -> null
    }

    private fun verticalizeSaveGroup(
        group: ViewGroup?,
        rowIdNames: List<String>,
        innerIdNames: List<String>,
    ) {
        if (group == null) return
        if (verticalSaveGroups.containsKey(group)) {
            for (rowId in rowIdNames) {
                val row = findHostView<View>(group, rowId) ?: continue
                for (innerId in innerIdNames) {
                    val inner = findHostView<View>(row, innerId) ?: continue
                    inner.layoutParams?.let { params ->
                        if (params.width != ViewGroup.LayoutParams.MATCH_PARENT) {
                            params.width = ViewGroup.LayoutParams.MATCH_PARENT
                            inner.layoutParams = params
                        }
                    }
                }
            }
            enforceWrapContentHeight(group)
            return
        }
        val rows = rowIdNames.mapNotNull { idName -> findHostView<View>(group, idName) }
        if (rows.isEmpty()) return
        val originalGroupHeight = group.layoutParams?.height ?: ViewGroup.LayoutParams.WRAP_CONTENT
        val wrapper = VerticalSaveRows(group.context, originalGroupHeight)
        wrapper.group = group
        wrappers[wrapper] = true
        for (index in 0 until group.childCount) {
            val child = group.getChildAt(index)
            wrapper.originalChildren += child to child.layoutParams
        }
        rows.forEach { row ->
            val parent = row.parent as? ViewGroup ?: return@forEach
            wrapper.originalRows += VerticalSaveRows.OriginalRow(
                row, parent, parent.indexOfChild(row), row.layoutParams, row.visibility,
            )
            innerIdNames.forEach { name ->
                findHostView<View>(row, name)?.let { inner ->
                    inner.layoutParams?.let { params -> wrapper.innerWidths += inner to params.width }
                }
            }
        }

        rows.forEach { row ->
            val height = HomeCardLayoutRules.rowHeight(
                row.layoutParams?.height ?: ViewGroup.LayoutParams.WRAP_CONTENT,
                originalGroupHeight,
            )
            (row.parent as? ViewGroup)?.removeView(row)
            row.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, height)
            innerIdNames.forEach { idName ->
                findHostView<View>(row, idName)?.let { inner ->
                    inner.layoutParams?.let { params ->
                        params.width = ViewGroup.LayoutParams.MATCH_PARENT
                        inner.layoutParams = params
                    }
                }
            }
            wrapper.addView(row)
        }
        group.removeAllViews()
        group.addView(
            wrapper,
            ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT),
        )
        enforceWrapContentHeight(group)
        verticalSaveGroups[group] = true
        group.scrollTo(0, 0)
        group.requestLayout()
    }

    private fun installSaveCardHeightGuard(
        contentArea: View?,
        saveGroup: ViewGroup?,
        subscribeGroup: ViewGroup?,
    ) {
        if (contentArea == null) return
        val saveReference = WeakReference(saveGroup)
        val subscribeReference = WeakReference(subscribeGroup)
        val listener = View.OnLayoutChangeListener { view, _, _, _, _, _, _, _, _ ->
            if (ModuleLifetime.isRetiring || !isSaveCardVerticalLayoutEnabled() || HookSettings.isHomeSaveSectionHidden) {
                return@OnLayoutChangeListener
            }
            val changed = enforceWrapContentHeight(view) or
                enforceWrapContentHeight(saveReference.get()) or
                enforceWrapContentHeight(subscribeReference.get())
            if (changed) {
                XposedCompat.logD(
                    "[HomeCustomizeHook] save card natural height restored after host layout change",
                )
            }
        }
        val added = synchronized(verticalSaveHeightGuards) {
            if (verticalSaveHeightGuards.containsKey(contentArea)) {
                false
            } else {
                verticalSaveHeightGuards[contentArea] = listener
                true
            }
        }
        if (added) contentArea.addOnLayoutChangeListener(listener)
    }

    private fun enforceWrapContentHeight(view: View?): Boolean {
        val params = view?.layoutParams ?: return false
        if (params.height == ViewGroup.LayoutParams.WRAP_CONTENT) return false
        if (!originalHeights.containsKey(view)) originalHeights[view] = params.height
        params.height = ViewGroup.LayoutParams.WRAP_CONTENT
        view.layoutParams = params
        return true
    }
}
