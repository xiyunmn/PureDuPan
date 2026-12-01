package com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.home26

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.xiyunmn.puredupan.hook.core.XposedCompat
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeHostViewAccess.errorSummary
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeHostViewAccess.findFieldInHierarchy
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeHostViewAccess.findHostView
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeHostViewAccess.invokeNoArg
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeSaveCardBindingResolver
import com.xiyunmn.puredupan.hook.runtime.HotReloadFailures
import com.xiyunmn.puredupan.hook.runtime.ModuleLifetime
import com.xiyunmn.puredupan.hook.symbols.baidu.shared.BaiduHome26HookPoints
import io.github.libxposed.api.XposedModule
import java.lang.ref.WeakReference
import java.lang.reflect.Method
import java.util.WeakHashMap
import org.xmlpull.v1.XmlPullParser

internal object Home26SaveCardRendering {
    const val SAVE_CARD_TARGET = "home26:save-card"

    // 弱映射的值仅以 WeakReference 持有子视图，彻底避免经 View.mParent 强引用键造成视图树泄漏。
    private val extraSaveRows = WeakHashMap<ViewGroup, MutableList<ExtraRowHolder>>()
    private val extraLinkRows = WeakHashMap<ViewGroup, MutableList<ExtraRowHolder>>()
    private val hiddenNativeRows = mutableListOf<WeakReference<View>>()
    private val saveCardTargets = mutableListOf<SaveCardTarget>()
    private val recentItemDataMethods = mutableMapOf<Pair<Class<*>, Class<*>>, Method?>()
    private val filePreviewMethods = mutableMapOf<Class<*>, Method?>()
    private val updateFilePreviewMethods = mutableMapOf<Class<*>, Method?>()
    private val updateFileTransferMethods = mutableMapOf<Class<*>, Method?>()

    private class SaveCardTarget(card: ViewGroup) {
        val card = WeakReference(card)
        var lastSaveState: WeakReference<Any>? = null
        var lastLinkState: WeakReference<Any>? = null
    }

    private class ExtraRowHolder(view: View) {
        val viewRef = WeakReference(view)
        var item: Any? = null
        var itemHash: Int = 0
        var subscriptionBindingRef: WeakReference<Any>? = null
    }

    fun exportState(targets: MutableList<Array<Any?>>) {
        saveCardTargets.forEach { target ->
            target.card.get()?.let { card ->
                targets += arrayOf<Any?>(
                    SAVE_CARD_TARGET,
                    card,
                    target.lastSaveState?.get(),
                    target.lastLinkState?.get(),
                )
            }
        }
    }

    fun restoreState(target: Array<Any?>): ViewGroup? {
        if (isRecentSaveCardHidden()) return null
        val card = target.getOrNull(1) as? ViewGroup ?: return null
        val saveState = target.getOrNull(2)
        val linkState = target.getOrNull(3)
        // 无条件重新登记目标，确保连续多次 API 102 热重载不丢状态。
        recordSaveCardTarget(card, saveState = saveState, linkState = linkState)
        if (saveState != null) {
            renderExtraSaveRows(card, saveState)
        }
        if (linkState != null) {
            renderExtraLinkRows(card, linkState)
        }
        return card
    }

    fun recordRecentTarget(card: ViewGroup) {
        recordSaveCardTarget(card)
    }

    fun disposeForReload(failures: HotReloadFailures) {
        disposeExtraRows(extraSaveRows, "home26: save extra rows", failures)
        disposeExtraRows(extraLinkRows, "home26: link extra rows", failures)
        hiddenNativeRows.toList().forEach { ref ->
            val row = ref.get() ?: return@forEach
            failures.run("home26: restore native save row") { row.visibility = View.VISIBLE }
        }
        hiddenNativeRows.clear()
        saveCardTargets.clear()
        recentItemDataMethods.clear()
        filePreviewMethods.clear()
        updateFilePreviewMethods.clear()
        updateFileTransferMethods.clear()
    }

    fun hook(mod: XposedModule, cl: ClassLoader): Int {
        var count = 0

        val cardClass = XposedCompat.findClassOrNull(BaiduHome26HookPoints.HOME26_SAVE_CARD_VIEW, cl)
        if (cardClass != null) {
            val setPageItemsHeight = XposedCompat.findMethodOrNull(
                cardClass, "setPageItemsHeight", Int::class.javaPrimitiveType!!, Int::class.javaPrimitiveType!!,
            )
            if (setPageItemsHeight != null) {
                mod.hook(setPageItemsHeight).setId("$HOME26_TAG:saveCard:setPageItemsHeight").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    if (isRecentSaveCardHidden()) return@intercept chain.proceed()
                    val page = chain.args.getOrNull(0) as? Int ?: return@intercept chain.proceed()
                    val rawCount = chain.args.getOrNull(1) as? Int ?: return@intercept chain.proceed()
                    val limit = when {
                        page == 0 && isRecentItemLimitCustomized() -> effectiveRecentLimit()
                        page == 1 && isSaveItemLimitCustomized() -> effectiveSaveLimit()
                        else -> null
                    } ?: return@intercept chain.proceed()
                    val card = chain.thisObject as? ViewGroup ?: return@intercept chain.proceed()
                    if (applyCustomPageItemsHeight(card, page, rawCount, limit)) null else chain.proceed()
                }
                count++
            }

            val stateClass = XposedCompat.findClassOrNull(BaiduHome26HookPoints.HOME26_SAVE_CARD_UI_STATE, cl)
            if (stateClass != null) {
                if (isSaveItemLimitCustomized()) {
                    XposedCompat.findMethodOrNull(cardClass, "dataInfoState", stateClass)?.let { method ->
                        mod.hook(method).setId("$HOME26_TAG:saveCard:dataInfoState").intercept { chain ->
                            if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                            val result = chain.proceed()
                            if (isSaveItemLimitCustomized() && !isRecentSaveCardHidden()) {
                                val card = chain.thisObject as? ViewGroup
                                val state = chain.args.firstOrNull()
                                if (card != null && state != null) {
                                    recordSaveCardTarget(card, saveState = state)
                                    renderExtraSaveRows(card, state)
                                }
                            }
                            result
                        }
                        count++
                    }
                }

                if (isLinkItemLimitCustomized()) {
                    XposedCompat.findMethodOrNull(cardClass, "linkUpdateState", stateClass)?.let { method ->
                        mod.hook(method).setId("$HOME26_TAG:saveCard:linkUpdateState").intercept { chain ->
                            if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                            val result = chain.proceed()
                            if (isLinkItemLimitCustomized() && !isRecentSaveCardHidden()) {
                                val card = chain.thisObject as? ViewGroup
                                val state = chain.args.firstOrNull()
                                if (card != null && state != null) {
                                    recordSaveCardTarget(card, linkState = state)
                                    renderExtraLinkRows(card, state)
                                }
                            }
                            result
                        }
                        count++
                    }
                }
            }
        }
        return count
    }

    fun applyCustomPageItemsHeight(card: ViewGroup, page: Int, count: Int, limit: Int): Boolean {
        return runCatching {
            val itemHeight = itemHeightPx(card)
            if (itemHeight <= 0) return false
            val pager = saveCardPagerView(card) ?: return false
            val clamped = count.coerceIn(1, limit)
            val setPageHeight = XposedCompat.findMethodOrNull(
                pager.javaClass, "setPageHeight", Int::class.javaPrimitiveType!!, Int::class.javaPrimitiveType!!,
            ) ?: return false
            setPageHeight.invoke(pager, page, itemHeight * clamped)
            true
        }.getOrDefault(false)
    }

    fun itemHeightPx(view: View): Int {
        val id = view.resources.getIdentifier("home26ai_save_card_item_height", "dimen", view.context.packageName)
        return if (id != 0) view.resources.getDimensionPixelSize(id) else 0
    }

    private fun saveCardPagerView(card: ViewGroup): Any? {
        val mBinding = invokeNoArg(card, "getMBinding") ?: return null
        return findFieldInHierarchy(mBinding.javaClass) { it.name == "saveCardPagerView" }?.get(mBinding)
    }

    private fun renderExtraSaveRows(card: ViewGroup, uiState: Any) {
        runCatching {
            val saveList = (invokeNoArg(uiState, "getSaveList") as? List<*>)?.filterNotNull() ?: return
            val savePageBinding = invokeNoArg(card, "getSavePageBinding") ?: return
            val saveContent = findFieldInHierarchy(savePageBinding.javaClass) { it.name == "saveContent" }
                ?.get(savePageBinding) as? ViewGroup ?: return

            val limit = effectiveSaveLimit()
            val visibleCount = minOf(limit, saveList.size)

            listOf("rootOneLayout", "rootTwoLayout", "rootThreeLayout").forEachIndexed { idx, fieldName ->
                val nativeRow = findFieldInHierarchy(savePageBinding.javaClass) { it.name == fieldName }
                    ?.get(savePageBinding) as? View
                if (nativeRow != null) {
                    val targetVis = if (idx < visibleCount) View.VISIBLE else View.GONE
                    if (targetVis == View.GONE && idx < saveList.size) {
                        recordHiddenNativeRow(nativeRow)
                    }
                    nativeRow.visibility = targetVis
                }
            }

            val holders = extraSaveRows.getOrPut(saveContent) { mutableListOf() }
            holders.removeAll { it.viewRef.get() == null }
            for (index in 3 until visibleCount) {
                val item = saveList[index]
                val holder = obtainExtraSaveRow(card, saveContent, holders, index) ?: break
                val view = holder.viewRef.get() ?: continue
                val hash = item.hashCode()
                if (holder.item !== item || holder.itemHash != hash) {
                    if (!bindExtraSaveRow(card, view, item, index)) {
                        view.visibility = View.GONE
                        holder.item = null
                        holder.itemHash = 0
                        continue
                    }
                    holder.item = item
                    holder.itemHash = hash
                }
                view.visibility = View.VISIBLE
            }
            holders.drop((visibleCount - 3).coerceAtLeast(0)).forEach { holder ->
                holder.viewRef.get()?.visibility = View.GONE
                holder.item = null
                holder.itemHash = 0
            }

            if (visibleCount > 0) {
                applyCustomPageItemsHeight(card, page = 1, count = visibleCount, limit = limit)
            }
        }.onFailure { error ->
            XposedCompat.logW("[$HOME26_TAG] render extra save rows failed: ${errorSummary(error)}")
        }
    }

    private fun obtainExtraSaveRow(
        card: ViewGroup,
        saveContent: ViewGroup,
        holders: MutableList<ExtraRowHolder>,
        index: Int,
    ): ExtraRowHolder? {
        val offset = index - 3
        holders.getOrNull(offset)?.takeIf { it.viewRef.get() != null }?.let { return it }
        if (holders.size != offset) return null
        val row = inflateHostChild(
            contextView = card,
            container = saveContent,
            layoutName = "home26ai_save_card_save_page",
            parentIdName = "save_content",
            childIdName = "root_one_layout",
        ) ?: return null
        row.id = View.NO_ID
        row.tag = index.toString()
        row.visibility = View.GONE
        attachHostLongClickWithCoordinate(row, card)
        findHostView<View>(row, "fh_cl_one")?.setOnClickListener {
            invokeFilePreview(card, index)
        }
        saveContent.addView(row)
        return ExtraRowHolder(row).also { holders.add(it) }
    }

    private fun bindExtraSaveRow(card: ViewGroup, row: View, item: Any, index: Int): Boolean {
        val method = recentItemDataMethods.getOrPut(card.javaClass to item.javaClass) {
            card.javaClass.declaredMethods.firstOrNull { candidate ->
                candidate.name == "setRecentItemData" &&
                    candidate.returnType == Void.TYPE &&
                    candidate.parameterTypes.size == 8 &&
                    candidate.parameterTypes[6].isInstance(item) &&
                    candidate.parameterTypes[7] == Int::class.javaPrimitiveType
            }?.apply { isAccessible = true }
        } ?: return false
        val constraint = findHostView<View>(row, "fh_cl_one") ?: return false
        val img = findHostView<View>(row, "fh_one_img") ?: return false
        val play = findHostView<View>(row, "fh_one_play") ?: return false
        val title = findHostView<View>(row, "fh_one_title") ?: return false
        val time = findHostView<View>(row, "fh_one_time") ?: return false
        val toPath = findHostView<View>(row, "fh_one_to_path") ?: return false
        return runCatching {
            method.invoke(card, constraint, img, play, title, time, toPath, item, index)
            row.tag = index.toString()
            constraint.setOnClickListener { invokeFilePreview(card, index) }
            true
        }.getOrElse { error ->
            XposedCompat.logW("[$HOME26_TAG] bind extra save row failed: ${errorSummary(error)}")
            false
        }
    }

    private fun invokeFilePreview(card: ViewGroup, index: Int) {
        runCatching {
            val method = filePreviewMethods.getOrPut(card.javaClass) {
                XposedCompat.findMethodOrNull(card.javaClass, "filePreview", Int::class.javaPrimitiveType!!)
            }
            method?.invoke(card, index)
        }.onFailure { error ->
            XposedCompat.logW("[$HOME26_TAG] invoke filePreview($index) failed: ${errorSummary(error)}")
        }
    }

    private fun renderExtraLinkRows(card: ViewGroup, uiState: Any) {
        runCatching {
            val updateList = (invokeNoArg(uiState, "getUpdateList") as? List<*>)?.filterNotNull() ?: return
            val linkPageBinding = invokeNoArg(card, "getLinkPageBinding") ?: return
            val linkContent = findFieldInHierarchy(linkPageBinding.javaClass) { it.name == "linkContent" }
                ?.get(linkPageBinding) as? ViewGroup ?: return

            val limit = effectiveLinkLimit()
            val visibleCount = minOf(limit, updateList.size)
            val holders = extraLinkRows.getOrPut(linkContent) { mutableListOf() }
            holders.removeAll { it.viewRef.get() == null }

            if (visibleCount <= 0) {
                holders.forEach {
                    it.viewRef.get()?.visibility = View.GONE
                    it.item = null
                    it.itemHash = 0
                }
                return
            }

            for (index in 1 until visibleCount) {
                val item = updateList[index]
                val holder = obtainExtraLinkRow(card, linkContent, holders, index) ?: break
                val view = holder.viewRef.get() ?: continue
                val hash = item.hashCode()
                if (holder.item !== item || holder.itemHash != hash) {
                    if (!bindExtraLinkRow(card, holder, view, item, index)) {
                        view.visibility = View.GONE
                        holder.item = null
                        holder.itemHash = 0
                        continue
                    }
                    holder.item = item
                    holder.itemHash = hash
                }
                view.visibility = View.VISIBLE
            }
            holders.drop((visibleCount - 1).coerceAtLeast(0)).forEach { holder ->
                holder.viewRef.get()?.visibility = View.GONE
                holder.item = null
                holder.itemHash = 0
            }

            updateLinkPageHeight(card, linkPageBinding, updateList.take(visibleCount))
        }.onFailure { error ->
            XposedCompat.logW("[$HOME26_TAG] render extra link rows failed: ${errorSummary(error)}")
        }
    }

    private fun obtainExtraLinkRow(
        card: ViewGroup,
        linkContent: ViewGroup,
        holders: MutableList<ExtraRowHolder>,
        index: Int,
    ): ExtraRowHolder? {
        val offset = index - 1
        holders.getOrNull(offset)?.takeIf { it.viewRef.get() != null }?.let { return it }
        if (holders.size != offset) return null
        val row = inflateHostChild(
            contextView = card,
            container = linkContent,
            layoutName = "home26ai_save_card_link_page",
            parentIdName = "link_content",
            childIdName = "link_root_one_layout",
        ) ?: return null
        row.id = View.NO_ID
        row.tag = index.toString()
        row.visibility = View.GONE
        attachHostLongClickWithCoordinate(row, card)
        (card as? View.OnClickListener)?.let(row::setOnClickListener)
        linkContent.addView(row)
        return ExtraRowHolder(row).also { holders.add(it) }
    }

    private fun bindExtraLinkRow(
        card: ViewGroup,
        holder: ExtraRowHolder,
        row: View,
        item: Any,
        cardIndex: Int,
    ): Boolean {
        val methods = HomeSaveCardBindingResolver.subscriptionBinder(
            card.javaClass, item.javaClass, View::class.java,
        ) ?: return false
        val updateRoot = findHostView<View>(row, "update_root") ?: return false
        return runCatching {
            val binding = holder.subscriptionBindingRef?.get() ?: methods.second.invoke(null, updateRoot).also {
                holder.subscriptionBindingRef = WeakReference(it)
            }
            methods.first.invoke(card, binding, item)
            row.tag = cardIndex.toString()
            (card as? View.OnClickListener)?.let(row::setOnClickListener)
            bindExtraLinkFileActions(card, binding, cardIndex)
            true
        }.getOrElse { error ->
            XposedCompat.logW("[$HOME26_TAG] bind extra link row failed: ${errorSummary(error)}")
            false
        }
    }

    private fun bindExtraLinkFileActions(card: ViewGroup, binding: Any, cardIndex: Int) {
        val previewMethod = updateFilePreviewMethods.getOrPut(card.javaClass) {
            XposedCompat.findMethodOrNull(
                card.javaClass, "updateFilePreview", Int::class.javaPrimitiveType!!, Int::class.javaPrimitiveType!!,
            )
        }
        val transferMethod = updateFileTransferMethods.getOrPut(card.javaClass) {
            XposedCompat.findMethodOrNull(
                card.javaClass, "updateFileTransfer", Int::class.javaPrimitiveType!!, Int::class.javaPrimitiveType!!,
            )
        }
        listOf("updateFileOne" to 0, "updateFileTwo" to 1).forEach { (fieldName, fileIndex) ->
            val fileBinding = findFieldInHierarchy(binding.javaClass) { it.name == fieldName }
                ?.get(binding) ?: return@forEach
            val fileRoot = findFieldInHierarchy(fileBinding.javaClass) { it.name == "updateFileRoot" }
                ?.get(fileBinding) as? View
            val toSave = findFieldInHierarchy(fileBinding.javaClass) { it.name == "toSave" }
                ?.get(fileBinding) as? View
            fileRoot?.setOnClickListener {
                runCatching { previewMethod?.invoke(card, cardIndex, fileIndex) }
            }
            toSave?.setOnClickListener {
                runCatching { transferMethod?.invoke(card, cardIndex, fileIndex) }
            }
        }
    }

    private fun updateLinkPageHeight(card: ViewGroup, linkPageBinding: Any, visibleItems: List<*>) {
        val itemHeight = itemHeightPx(card)
        val headHeight = linkHeadHeightPx(card)
        if (itemHeight <= 0 || headHeight <= 0) return
        val pager = saveCardPagerView(card) ?: return
        val firstRow = findFieldInHierarchy(linkPageBinding.javaClass) { it.name == "linkRootOneLayout" }
            ?.get(linkPageBinding) as? View
        val verticalMargins = (firstRow?.layoutParams as? ViewGroup.MarginLayoutParams)
            ?.let { it.topMargin + it.bottomMargin } ?: 0
        var totalHeight = 0
        visibleItems.forEach { item ->
            val files = item?.let { invokeNoArg(it, "getUpdateList") as? List<*> }
            val fileRows = (files?.size ?: 0).coerceIn(1, 2)
            totalHeight += headHeight + itemHeight * fileRows + verticalMargins
        }
        if (totalHeight <= 0) return
        XposedCompat.findMethodOrNull(
            pager.javaClass, "setPageHeight", Int::class.javaPrimitiveType!!, Int::class.javaPrimitiveType!!,
        )?.invoke(pager, 2, totalHeight)
    }

    private fun recordSaveCardTarget(card: ViewGroup, saveState: Any? = null, linkState: Any? = null) {
        saveCardTargets.removeAll { it.card.get() == null }
        val target = saveCardTargets.firstOrNull { it.card.get() === card }
            ?: SaveCardTarget(card).also { saveCardTargets += it }
        if (saveState != null) target.lastSaveState = WeakReference(saveState)
        if (linkState != null) target.lastLinkState = WeakReference(linkState)
    }

    private fun recordHiddenNativeRow(row: View) {
        hiddenNativeRows.removeAll { it.get() == null }
        if (hiddenNativeRows.none { it.get() === row }) {
            hiddenNativeRows += WeakReference(row)
        }
    }

    private fun linkHeadHeightPx(view: View): Int {
        val id = view.resources.getIdentifier("home26ai_save_card_link_head_height", "dimen", view.context.packageName)
        return if (id != 0) view.resources.getDimensionPixelSize(id) else 0
    }

    private fun attachHostLongClickWithCoordinate(row: View, listener: Any) {
        runCatching {
            val setter = row.javaClass.methods.firstOrNull {
                it.name == "setOnLongClickWithCoordinate" && it.parameterTypes.size == 1 &&
                    it.parameterTypes[0].isInstance(listener)
            }
            setter?.invoke(row, listener)
        }.onFailure { XposedCompat.logD("[$HOME26_TAG] setOnLongClickWithCoordinate failed: ${errorSummary(it)}") }
    }

    private fun inflateHostChild(
        contextView: View,
        container: ViewGroup,
        layoutName: String,
        parentIdName: String,
        childIdName: String,
    ): View? {
        val res = contextView.resources
        val pkg = contextView.context.packageName
        val layoutId = res.getIdentifier(layoutName, "layout", pkg)
        val parentId = res.getIdentifier(parentIdName, "id", pkg)
        val childId = res.getIdentifier(childIdName, "id", pkg)
        if (layoutId == 0 || parentId == 0 || childId == 0) return null
        return runCatching {
            res.getLayout(layoutId).use { parser ->
                while (parser.next() != XmlPullParser.END_DOCUMENT) {
                    if (parser.eventType != XmlPullParser.START_TAG ||
                        parser.getAttributeResourceValue("http://schemas.android.com/apk/res/android", "id", 0) != parentId
                    ) continue
                    val inflated = LayoutInflater.from(contextView.context).inflate(parser, container, false)
                    return@use inflated.takeIf { it.id == childId }
                }
                null
            }
        }.getOrElse {
            XposedCompat.logW("[$HOME26_TAG] inflate $layoutName/$childIdName failed: ${errorSummary(it)}")
            null
        }
    }

    private fun disposeExtraRows(
        map: WeakHashMap<ViewGroup, MutableList<ExtraRowHolder>>,
        stage: String,
        failures: HotReloadFailures,
    ) {
        map.values.toList().forEach { holders ->
            holders.toList().forEach { holder ->
                val view = holder.viewRef.get() ?: return@forEach
                failures.run(stage) {
                    clearRowListeners(view)
                    (view.parent as? ViewGroup)?.removeView(view)
                }
            }
            holders.clear()
        }
        map.clear()
    }

    private fun clearRowListeners(row: View) {
        row.setOnClickListener(null)
        runCatching {
            val setter = row.javaClass.methods.firstOrNull {
                it.name == "setOnLongClickWithCoordinate" && it.parameterTypes.size == 1
            }
            setter?.invoke(row, null)
        }
        findHostView<View>(row, "fh_cl_one")?.setOnClickListener(null)
        findHostView<View>(row, "update_file_one")?.let { item ->
            findHostView<View>(item, "update_file_root")?.setOnClickListener(null)
            findHostView<View>(item, "to_save")?.setOnClickListener(null)
        }
        findHostView<View>(row, "update_file_two")?.let { item ->
            findHostView<View>(item, "update_file_root")?.setOnClickListener(null)
            findHostView<View>(item, "to_save")?.setOnClickListener(null)
        }
    }
}
