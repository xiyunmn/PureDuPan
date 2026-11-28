package com.xiyunmn.puredupan.hook.feature.baidu.shared.ui

import android.app.Application
import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.MessageQueue
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import com.xiyunmn.puredupan.hook.config.runtime.HookSettings
import com.xiyunmn.puredupan.hook.core.HookState
import com.xiyunmn.puredupan.hook.core.XposedCompat
import com.xiyunmn.puredupan.hook.feature.baidu.shared.runtime.BaiduFeatureRuntime
import com.xiyunmn.puredupan.hook.runtime.HotReloadFailures
import com.xiyunmn.puredupan.hook.runtime.ModuleLifetime
import com.xiyunmn.puredupan.hook.symbols.baidu.shared.BaiduHome26HookPoints
import com.xiyunmn.puredupan.hook.symbols.baidu.shared.BaiduHomeCardHookPoints
import java.lang.ref.WeakReference
import java.lang.reflect.Field
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import java.lang.reflect.Proxy
import java.util.ArrayList
import java.util.Collections
import java.util.WeakHashMap
import org.xmlpull.v1.XmlPullParser

/** 百度网盘 Home26（home26ai）独立首页定制实现，不与旧版 Home25 混用。 */
internal object Home26CustomizeHook {
    private const val TAG = "Home26CustomizeHook"
    private const val SET_SEARCH_TEXT_METHOD = "setSearchText"
    private const val SEARCH_PLACEHOLDER_BINDING_FIELD = "titleBarSearchPlaceHolderText"
    private const val TEXT_FLIPPER_CLASS_TOKEN = "TextFlipper"
    private const val HEADER_TYPE_RECENT = "newhome_header_type_recent"
    private const val HEADER_TYPE_SAVE = "newhome_header_type_save"
    private const val HEADER_TYPE_STORY = "newhome_header_type_story"
    private const val HEADER_TYPE_INSPIRATION = "newhome_header_type_inspiration"
    private const val FEED_ROOT_TARGET = "home26:feed-root"
    private const val SAVE_CARD_TARGET = "home26:save-card"
    private const val RECENT_STATE_TARGET = "home26:recent-state-v1"
    private const val NATIVE_SAVE_ITEM_LIMIT = 3
    private const val NATIVE_LINK_ITEM_LIMIT = 1
    private const val IDLE_FALLBACK_DELAY_MS = 6_000L
    private const val IDLE_REFRESH_COOLDOWN_MS = 30_000L

    private val hookState = HookState()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val idleHandlers = mutableSetOf<MessageQueue.IdleHandler>()
    private val scrollCompats = mutableListOf<HomeFeedScrollCompat>()
    private val recentLimitForCall = ThreadLocal<List<*>?>()
    private val recentRewriting = ThreadLocal<Boolean>()
    private val applyingTopBarLock = ThreadLocal<Boolean>()
    private val recentSources = WeakHashMap<Any, ArrayList<Any?>>()
    private val subscriptionItemsForCall = ThreadLocal<Pair<Class<*>, List<*>>?>()
    private val publishingSavedHistory = ThreadLocal<Any?>()
    private val saveHistorySessions = Collections.synchronizedMap(WeakHashMap<Any, SavedHistorySession>())
    private val observers = mutableMapOf<Any, Pair<Any, Method>>()
    private val disabledRefreshLayouts = Collections.synchronizedMap(WeakHashMap<View, Boolean>())
    private val extraSaveRows = WeakHashMap<ViewGroup, MutableList<ExtraRowHolder>>()
    private val extraLinkRows = WeakHashMap<ViewGroup, MutableList<ExtraRowHolder>>()
    private val saveCardTargets = mutableListOf<SaveCardTarget>()

    private class SaveCardTarget(card: ViewGroup) {
        val card = WeakReference(card)
        var lastSaveState: WeakReference<Any>? = null
        var lastLinkState: WeakReference<Any>? = null
    }

    private class ExtraRowHolder(val container: ViewGroup, val view: View) {
        var item: Any? = null
        var itemHash: Int = 0
        var subscriptionBinding: Any? = null
    }

    private class SavedHistorySession(val uid: String, val itemClass: Class<*>) {
        var request = SavedHistoryRetryState()
        var items: List<Any>? = HomeSavedHistoryCache.readMemory(uid, itemClass)
        var diskLoadStarted = items != null
        var linkDiskLoadStarted = false
        var nativeItems: List<Any> = emptyList()
        var nativeRevision = 0
        var needsSnapshot = false
        var lastRefreshAtMs = 0L
    }

    private data class AccountCredentials(val uid: String, val bduss: String)
    private class SavedHistoryNotReadyException(message: String) : IllegalStateException(message)

    /** 仅交接宿主视图与源列表，不跨代持有旧代回调对象。 */
    fun exportState(): ArrayList<Array<Any?>> = arrayListOf<Array<Any?>>().also { targets ->
        scrollCompats.flatMap { it.exportRoots() }.distinct().forEach { root ->
            targets += arrayOf<Any?>(FEED_ROOT_TARGET, root)
        }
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
        synchronized(recentSources) {
            recentSources.forEach { (model, source) ->
                targets += arrayOf<Any?>(RECENT_STATE_TARGET, WeakReference(model), ArrayList(source))
            }
        }
    }

    fun restoreState(targets: List<Array<Any?>>, cl: ClassLoader) {
        if (ModuleLifetime.isRetiring) return
        for (target in targets) {
            when (target.firstOrNull()) {
                FEED_ROOT_TARGET -> {
                    val root = target.getOrNull(1) as? View ?: continue
                    scrollCompats.forEach { it.attach(root) }
                }
                RECENT_STATE_TARGET -> {
                    val model = (target.getOrNull(1) as? WeakReference<*>)?.get() ?: continue
                    val source = target.getOrNull(2) as? List<*> ?: continue
                    synchronized(recentSources) { recentSources[model] = ArrayList(source) }
                    if (!isRecentItemLimitCustomized() || isRecentSaveCardHidden()) continue
                    rewriteRecentItems(model, source.take(HookSettings.homeRecentItemLimit.coerceIn(1, 10)))
                }
                SAVE_CARD_TARGET -> {
                    if (isRecentSaveCardHidden()) continue
                    val card = target.getOrNull(1) as? ViewGroup ?: continue
                    if (isSaveItemLimitCustomized()) {
                        target.getOrNull(2)?.let { saveState -> renderExtraSaveRows(card, saveState) }
                    }
                    if (isLinkItemLimitCustomized()) {
                        target.getOrNull(3)?.let { linkState -> renderExtraLinkRows(card, linkState) }
                    }
                    if (isRecentItemLimitCustomized()) {
                        syncRecentPageHeight(card)
                    }
                }
            }
        }
    }

    fun disposeForReload(failures: HotReloadFailures) {
        mainHandler.removeCallbacksAndMessages(null)
        synchronized(idleHandlers) {
            idleHandlers.toList().forEach { handler ->
                failures.run("home26: remove idle handler") { Looper.getMainLooper().queue.removeIdleHandler(handler) }
            }
            idleHandlers.clear()
        }
        observers.toMap().forEach { (observer, owner) ->
            failures.run("home26: remove observer ${owner.second.declaringClass.name}") {
                owner.second.invoke(owner.first, observer)
                observers.remove(observer)
            }
        }
        disposeExtraRows(extraSaveRows, "home26: save extra rows", failures)
        disposeExtraRows(extraLinkRows, "home26: link extra rows", failures)
        synchronized(disabledRefreshLayouts) {
            disabledRefreshLayouts.keys.toList().forEach { layout ->
                failures.run("home26: restore refresh layout") {
                    setRefreshLayoutEnabled(layout, true)
                }
            }
            disabledRefreshLayouts.clear()
        }
        scrollCompats.forEach { compat ->
            failures.run("home26: feed scroll") { compat.disposeForReload() }
        }
        scrollCompats.clear()
        saveHistorySessions.clear()
        saveCardTargets.clear()
        recentLimitForCall.remove()
        recentRewriting.remove()
        applyingTopBarLock.remove()
        synchronized(recentSources) { recentSources.clear() }
        subscriptionItemsForCall.remove()
        publishingSavedHistory.remove()
    }

    private fun disposeExtraRows(
        map: WeakHashMap<ViewGroup, MutableList<ExtraRowHolder>>,
        stage: String,
        failures: HotReloadFailures,
    ) {
        map.values.toList().forEach { holders ->
            holders.toList().forEach { holder ->
                failures.run(stage) {
                    clearRowListeners(holder.view)
                    (holder.view.parent as? ViewGroup)?.removeView(holder.view)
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

    fun hook(cl: ClassLoader) {
        if (!hasEnabledOption()) {
            XposedCompat.log("[$TAG] skipped: config disabled")
            return
        }
        if (!hookState.markInstalled()) return

        try {
            var count = 0
            count += hookTopPromotion(cl)
            count += hookTopBarMorphologyLock(cl)
            count += hookSearchPlaceholder(cl)
            count += hookToolbar(cl)
            count += hookMemoriesSection(cl)
            count += hookRecentSaveCardHidden(cl)
            count += hookInspirationSection(cl)
            count += hookPullUpKukuaiDisabled(cl)
            count += hookPullDownRefreshDisabled(cl)
            count += hookFeedHeadShowGuard(cl)
            count += hookRecentItemLimit(cl)
            count += hookSaveAndLinkCard(cl)
            count += hookNativeFeedScrollRange(cl)

            if (count == 0) {
                XposedCompat.log("[$TAG] no hooks installed")
                hookState.reset()
                return
            }
            XposedCompat.log("[$TAG] hooks INSTALLED: count=$count")
        } catch (t: Throwable) {
            hookState.reset()
            XposedCompat.logW("[$TAG] FAILED: ${t.message}")
            XposedCompat.log(t)
        }
    }

    // region 顶部动态推广（保持原生两行/折叠形态，不锁定单行）

    private fun hookTopPromotion(cl: ClassLoader): Int {
        if (!isTopPromotionHidden()) return 0
        val mod = XposedCompat.module ?: return 0
        var count = 0

        val helperClass = XposedCompat.findClassOrNull(BaiduHome26HookPoints.HOME26_TOP_BANNER_HELPER, cl)
        val liveDataClass = XposedCompat.findClassOrNull("androidx.lifecycle.LiveData", cl)
        val emptyLiveDataCtor = XposedCompat.findClassOrNull("androidx.lifecycle.MutableLiveData", cl)
            ?.let { runCatching { it.getDeclaredConstructor(Any::class.java) }.getOrNull() }
            ?.apply { isAccessible = true }
        if (helperClass != null && liveDataClass != null && emptyLiveDataCtor != null) {
            listOf("loadHomeOpBanner", "loadBusinessTopBanner").forEach { name ->
                val method = helperClass.declaredMethods.firstOrNull {
                    it.name == name &&
                        !Modifier.isStatic(it.modifiers) &&
                        it.parameterTypes.isEmpty() &&
                        liveDataClass.isAssignableFrom(it.returnType)
                }?.apply { isAccessible = true } ?: return@forEach
                mod.hook(method).setId("$TAG:topBannerHelper:$name").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    if (isTopPromotionHidden()) {
                        emptyLiveDataCtor.newInstance(*arrayOfNulls<Any>(1))
                    } else {
                        chain.proceed()
                    }
                }
                count++
            }
        }

        val searchboxClass = XposedCompat.findClassOrNull(BaiduHome26HookPoints.HOME26_SEARCHBOX_FRAGMENT, cl)
        val initBanner = searchboxClass?.let { XposedCompat.findMethodOrNull(it, "initBanner") }
        if (initBanner != null) {
            mod.hook(initBanner).setId("$TAG:searchbox:initBanner").intercept { chain ->
                if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                if (isTopPromotionHidden()) null else chain.proceed()
            }
            count++
        }

        val topImgClass = XposedCompat.findClassOrNull(BaiduHome26HookPoints.HOME26_TOP_IMG_VIEW, cl)
        topImgClass?.declaredMethods?.filter { method ->
            !Modifier.isStatic(method.modifiers) &&
                method.returnType == Void.TYPE &&
                method.parameterTypes.size == 1 &&
                method.name.startsWith("initialize")
        }?.forEach { method ->
            method.isAccessible = true
            mod.hook(method).setId("$TAG:topImgView:${method.name}").intercept { chain ->
                if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                if (isTopPromotionHidden()) {
                    collapseView(chain.thisObject as? View)
                    null
                } else {
                    chain.proceed()
                }
            }
            count++
        }

        val contextCompanion = XposedCompat.findClassOrNull(BaiduHome26HookPoints.HOME26AI_CONTEXT_COMPANION, cl)
        val loadHomeBanner = contextCompanion?.let {
            XposedCompat.findMethodOrNull(it, BaiduHome26HookPoints.HOME26AI_LOAD_HOME_BANNER_METHOD, Context::class.java)
        }
        if (loadHomeBanner != null) {
            mod.hook(loadHomeBanner).setId("$TAG:context:loadHomeBanner").intercept { chain ->
                if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                val ctx = chain.args.firstOrNull() as? Context
                if (isTopPromotionHidden() && ctx is Application) null else chain.proceed()
            }
            count++
        }
        return count
    }

    // endregion

    // region 顶栏形态锁定（单行紧凑 / 搜索框展开）

    private fun hookTopBarMorphologyLock(cl: ClassLoader): Int {
        if (!isTopBarLockEnabled()) return 0
        val mod = XposedCompat.module ?: return 0
        var count = 0

        // 1. 阻断 ComboScrollLayout 滚动折叠/展开触发与回弹动画，让滚动事件直接透传内容区。
        val comboClass = XposedCompat.findClassOrNull(BaiduHome26HookPoints.HOME26_COMBO_SCROLL_LAYOUT, cl)
        if (comboClass != null) {
            comboClass.declaredMethods.firstOrNull { method ->
                method.name == "onNestedPreScroll" &&
                    !Modifier.isStatic(method.modifiers) &&
                    method.parameterTypes.size == 5
            }?.apply { isAccessible = true }?.let { method ->
                mod.hook(method).setId("$TAG:comboScroll:onNestedPreScroll").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    if (isTopBarLockEnabled()) null else chain.proceed()
                }
                count++
            }
            comboClass.declaredMethods.firstOrNull { method ->
                method.name == "startSnap" &&
                    !Modifier.isStatic(method.modifiers) &&
                    method.parameterTypes.size == 3
            }?.apply { isAccessible = true }?.let { method ->
                mod.hook(method).setId("$TAG:comboScroll:startSnap").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    if (isTopBarLockEnabled()) null else chain.proceed()
                }
                count++
            }
            comboClass.declaredMethods.firstOrNull { method ->
                Modifier.isStatic(method.modifiers) &&
                    method.name.startsWith("onFinishInflate\$lambda") &&
                    method.parameterTypes.size == 1 &&
                    method.parameterTypes[0] == comboClass
            }?.apply { isAccessible = true }?.let { method ->
                mod.hook(method).setId("$TAG:comboScroll:onFinishInflateLambda").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    val result = chain.proceed()
                    if (isTopBarLockEnabled()) {
                        val combo = chain.args.firstOrNull() as? ViewGroup
                        val collapse = combo?.let { findHostView<ViewGroup>(it, "home26ai_searchbox_layout") }
                        if (collapse != null) applyTopBarLockState(collapse)
                    }
                    result
                }
                count++
            }
        }

        // 2. 在 CollapseSearchboxLayout 测完搜索框收缩区间及高度变更入口处强制保持目标形态。
        val collapseClass = XposedCompat.findClassOrNull(BaiduHome26HookPoints.HOME26_COLLAPSE_SEARCHBOX_LAYOUT, cl)
        if (collapseClass != null) {
            collapseClass.declaredMethods.firstOrNull { method ->
                Modifier.isStatic(method.modifiers) &&
                    method.name.startsWith("onFinishInflate\$lambda") &&
                    method.parameterTypes.size == 1 &&
                    method.parameterTypes[0] == collapseClass
            }?.apply { isAccessible = true }?.let { method ->
                mod.hook(method).setId("$TAG:collapseSearchbox:onFinishInflateLambda").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    val result = chain.proceed()
                    if (isTopBarLockEnabled()) {
                        (chain.args.firstOrNull() as? ViewGroup)?.let(::applyTopBarLockState)
                    }
                    result
                }
                count++
            }

            XposedCompat.findMethodOrNull(collapseClass, "setLayoutMaxHeight")?.let { method ->
                mod.hook(method).setId("$TAG:collapseSearchbox:setLayoutMaxHeight").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    if (!isTopBarLockEnabled()) return@intercept chain.proceed()
                    if (HookSettings.isHomeTopBarLockedCompact) {
                        (chain.thisObject as? ViewGroup)?.let(::applyTopBarLockState)
                        null
                    } else {
                        val result = chain.proceed()
                        (chain.thisObject as? ViewGroup)?.let(::applyTopBarLockState)
                        result
                    }
                }
                count++
            }

            XposedCompat.findMethodOrNull(collapseClass, "setCollapseHeight", Int::class.javaPrimitiveType!!)?.let { method ->
                mod.hook(method).setId("$TAG:collapseSearchbox:setCollapseHeight").intercept { chain ->
                    if (ModuleLifetime.isRetiring || applyingTopBarLock.get() == true) {
                        return@intercept chain.proceed()
                    }
                    if (!isTopBarLockEnabled()) return@intercept chain.proceed()
                    (chain.thisObject as? ViewGroup)?.let(::applyTopBarLockState)
                    null
                }
                count++
            }

            XposedCompat.findMethodOrNull(collapseClass, "onScroll", Int::class.javaPrimitiveType!!)?.let { method ->
                mod.hook(method).setId("$TAG:collapseSearchbox:onScroll").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    if (!isTopBarLockEnabled()) return@intercept chain.proceed()
                    (chain.thisObject as? ViewGroup)?.let(::applyTopBarLockState)
                    false
                }
                count++
            }

            XposedCompat.findMethodOrNull(
                collapseClass, "bizAnimationCollapseHeight", Int::class.javaPrimitiveType!!, Float::class.javaPrimitiveType!!,
            )?.let { method ->
                mod.hook(method).setId("$TAG:collapseSearchbox:bizAnimationCollapseHeight").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    if (isTopBarLockEnabled()) null else chain.proceed()
                }
                count++
            }

            XposedCompat.findMethodOrNull(collapseClass, "configurationChange")?.let { method ->
                mod.hook(method).setId("$TAG:collapseSearchbox:configurationChange").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    val result = chain.proceed()
                    if (isTopBarLockEnabled()) {
                        val view = chain.thisObject as? ViewGroup
                        view?.post {
                            if (!ModuleLifetime.isRetiring && isTopBarLockEnabled()) {
                                applyTopBarLockState(view)
                            }
                        }
                    }
                    result
                }
                count++
            }
        }

        // 3. 同步 Home26Fragment 初始内容偏移，锁定单行紧凑时从 50dp + statusBarHeight 起排布。
        val home26Class = XposedCompat.findClassOrNull(BaiduHome26HookPoints.HOME26_FRAGMENT, cl)
        home26Class?.let { XposedCompat.findMethodOrNull(it, "setFeedContentTranslationY", View::class.java) }?.let { method ->
            mod.hook(method).setId("$TAG:home26Fragment:setFeedContentTranslationY").intercept { chain ->
                if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                val result = chain.proceed()
                if (isTopBarLockEnabled() && HookSettings.isHomeTopBarLockedCompact) {
                    val contentView = chain.args.firstOrNull() as? View
                    if (contentView != null) {
                        val root = contentView.parent as? ViewGroup
                        val collapse = root?.let { findHostView<ViewGroup>(it, "home26ai_searchbox_layout") }
                        val targetY = collapse?.let { invokeNoArg(it, "getCollapseMinHeight") as? Int }
                            ?: fallbackCompactTopBarHeightPx(contentView.context)
                        if (targetY > 0) {
                            contentView.translationY = targetY.toFloat()
                        }
                    }
                }
                result
            }
            count++
        }

        return count
    }

    private fun applyTopBarLockState(collapseLayout: ViewGroup) {
        if (applyingTopBarLock.get() == true) return
        applyingTopBarLock.set(true)
        try {
            runCatching {
                val compact = HookSettings.isHomeTopBarLockedCompact
                val minH = invokeNoArg(collapseLayout, "getCollapseMinHeight") as? Int ?: return
                val maxH = invokeNoArg(collapseLayout, "getCollapseMaxHeight") as? Int ?: return
                val targetHeight = if (compact) minH else maxH
                val targetProgress = if (compact) 0f else 1f

                val lp = collapseLayout.layoutParams
                if (lp != null && lp.height != targetHeight) {
                    lp.height = targetHeight
                    collapseLayout.layoutParams = lp
                }
                findFieldInHierarchy(collapseLayout.javaClass) { it.name == "mProgressVal" }
                    ?.setFloat(collapseLayout, targetProgress)
                findFieldInHierarchy(collapseLayout.javaClass) { it.name == "mLastHeight" }
                    ?.setInt(collapseLayout, targetHeight)
                findFieldInHierarchy(collapseLayout.javaClass) { it.name == "currentOffset" }
                    ?.set(collapseLayout, targetHeight)

                val searchboxLayout = invokeNoArg(collapseLayout, "getMSearchboxLayout") as? View
                if (searchboxLayout != null) {
                    val minW = findFieldInHierarchy(searchboxLayout.javaClass) { it.name == "mMinWidth" }
                        ?.getInt(searchboxLayout) ?: 0
                    val maxW = findFieldInHierarchy(searchboxLayout.javaClass) { it.name == "mMaxWidth" }
                        ?.getInt(searchboxLayout) ?: 0
                    // 仅在宿主完成宽度测量（mMinWidth/mMaxWidth > 0）后才调用 disposeProgress，避免把宽度写成 0px。
                    if (minW > 0 && maxW > 0) {
                        XposedCompat.findMethodOrNull(
                            searchboxLayout.javaClass, "disposeProgress", Float::class.javaPrimitiveType!!,
                        )?.invoke(searchboxLayout, targetProgress)
                    } else if (!compact) {
                        // 搜索框展开态在测量前保留原生宽度，避免误改 MATCH_PARENT。
                        searchboxLayout.translationY = 0f
                    }
                }

                val bannerView = invokeNoArg(collapseLayout, "getMBannerView") as? View
                if (bannerView != null) {
                    if (compact) {
                        bannerView.alpha = 0f
                        bannerView.visibility = View.GONE
                    } else if (!isTopPromotionHidden()) {
                        bannerView.alpha = 1f
                        bannerView.visibility = View.VISIBLE
                    }
                }

                val comboParent = invokeNoArg(collapseLayout, "getScrollComboParent")
                if (comboParent != null) {
                    val contentView = invokeNoArg(comboParent, "getMContentView") as? View
                    if (contentView != null && contentView.translationY != targetHeight.toFloat()) {
                        contentView.translationY = targetHeight.toFloat()
                    }
                    XposedCompat.findMethodOrNull(
                        comboParent.javaClass,
                        "onSearchboxCollapseChanged",
                        Int::class.javaPrimitiveType!!,
                        Float::class.javaPrimitiveType!!,
                    )?.invoke(comboParent, targetHeight, targetProgress)
                }
            }.onFailure { error ->
                XposedCompat.logD("[$TAG] apply top bar lock state failed: ${error.message}")
            }
        } finally {
            applyingTopBarLock.remove()
        }
    }

    private fun fallbackCompactTopBarHeightPx(context: Context): Int {
        val statusBarId = context.resources.getIdentifier("status_bar_height", "dimen", "android")
        val statusBarHeight = if (statusBarId != 0) context.resources.getDimensionPixelSize(statusBarId) else 0
        val compactPx = (50f * context.resources.displayMetrics.density + 0.5f).toInt()
        return compactPx + statusBarHeight
    }

    // endregion

    // region 搜索框提示词

    private fun hookSearchPlaceholder(cl: ClassLoader): Int {
        if (!isSearchPlaceholderHidden()) return 0
        val mod = XposedCompat.module ?: return 0
        var count = 0

        val titleVmClass = XposedCompat.findClassOrNull(BaiduHome26HookPoints.HOME26_TITLE_VIEW_MODEL, cl)
        val lifecycleClass = XposedCompat.findClassOrNull("androidx.lifecycle.Lifecycle", cl)
        val getWords = if (titleVmClass != null && lifecycleClass != null) {
            XposedCompat.findMethodOrNull(titleVmClass, "getSearchWordsContent", Context::class.java, lifecycleClass)
        } else null
        if (getWords != null) {
            mod.hook(getWords).setId("$TAG:titleVm:getSearchWordsContent").intercept { chain ->
                if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                if (isSearchPlaceholderHidden()) null else chain.proceed()
            }
            count++
        }

        val searchboxClass = XposedCompat.findClassOrNull(BaiduHome26HookPoints.HOME26_SEARCHBOX_FRAGMENT, cl)
        if (searchboxClass != null) {
            val setSearchText = searchboxClass.declaredMethods.firstOrNull { method ->
                method.name == SET_SEARCH_TEXT_METHOD &&
                    method.returnType == Void.TYPE &&
                    method.parameterTypes.size == 1
            }?.apply { isAccessible = true }
            if (setSearchText != null) {
                mod.hook(setSearchText).setId("$TAG:searchbox:setSearchText").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    if (isSearchPlaceholderHidden()) null else chain.proceed()
                }
                count++
            }
            XposedCompat.findMethodOrNull(
                searchboxClass, "onViewCreated", View::class.java, Bundle::class.java,
            )?.let { onViewCreated ->
                mod.hook(onViewCreated).setId("$TAG:searchbox:onViewCreatedPlaceholder").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    val result = chain.proceed()
                    if (isSearchPlaceholderHidden()) hideSearchPlaceholderBindingView(chain.thisObject)
                    result
                }
                count++
            }
        }
        return count
    }

    // endregion

    // region 工具栏（金刚区位于 FHFeedFragment 滚动头内，无需改 translationY）

    private fun hookToolbar(cl: ClassLoader): Int {
        if (!isHomeToolbarHidden()) return 0
        val mod = XposedCompat.module ?: return 0
        var count = 0

        val kingKongClass = XposedCompat.findClassOrNull(BaiduHome26HookPoints.HOME26_KINGKONG_FRAGMENT, cl)
        if (kingKongClass != null) {
            XposedCompat.findMethodOrNull(
                kingKongClass, "onCreateView", LayoutInflater::class.java, ViewGroup::class.java, Bundle::class.java,
            )?.let { method ->
                mod.hook(method).setId("$TAG:kingKong:onCreateView").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    val result = chain.proceed()
                    if (isHomeToolbarHidden()) collapseView(result as? View)
                    result
                }
                count++
            }
            XposedCompat.findMethodOrNull(
                kingKongClass, "onViewCreated", View::class.java, Bundle::class.java,
            )?.let { method ->
                mod.hook(method).setId("$TAG:kingKong:onViewCreated").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    val result = chain.proceed()
                    if (isHomeToolbarHidden()) collapseView(chain.args.firstOrNull() as? View)
                    result
                }
                count++
            }
        }

        val feedClass = XposedCompat.findClassOrNull(BaiduHome26HookPoints.HOME26_FEED_FRAGMENT, cl)
        feedClass?.let {
            XposedCompat.findMethodOrNull(it, "onViewCreated", View::class.java, Bundle::class.java)
        }?.let { onViewCreated ->
            mod.hook(onViewCreated).setId("$TAG:feed:onViewCreatedToolbar").intercept { chain ->
                if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                val result = chain.proceed()
                if (isHomeToolbarHidden()) {
                    val root = chain.args.firstOrNull() as? View
                    root?.let { view ->
                        collapseView(findHostView<View>(view, BaiduHome26HookPoints.HOME26_KINGKONG_CONTENT_LAYOUT_ID))
                    }
                }
                result
            }
            count++
        }
        return count
    }

    // endregion

    // region 回忆、最近/转存/订阅整卡、灵感与上滑进入库库 AI

    private fun hookMemoriesSection(cl: ClassLoader): Int {
        if (!isMemoriesSectionHidden()) return 0
        val mod = XposedCompat.module ?: return 0
        var count = 0

        val points = BaiduFeatureRuntime.currentHomeCustomizeHookPoints()
        val storyCtxName = points.storyCardRenderContextClassName
        val storyMethodName = points.storyCardRenderMethodName
        if (storyCtxName != null && storyMethodName != null) {
            XposedCompat.findClassOrNull(storyCtxName, cl)?.declaredMethods
                ?.filter { method ->
                    method.name == storyMethodName &&
                        FrameLayout::class.java.isAssignableFrom(method.returnType) &&
                        method.parameterTypes.any { Context::class.java.isAssignableFrom(it) }
                }?.forEach { method ->
                    method.isAccessible = true
                    mod.hook(method).setId("$TAG:storyContext:$storyMethodName").intercept { chain ->
                        if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                        if (isMemoriesSectionHidden()) {
                            val ctx = chain.args.firstOrNull { it is Context } as? Context
                            ctx?.let(::createCollapsedFrameLayout) ?: chain.proceed()
                        } else {
                            chain.proceed()
                        }
                    }
                    count++
                }
        }

        val feedClass = XposedCompat.findClassOrNull(BaiduHome26HookPoints.HOME26_FEED_FRAGMENT, cl)
        feedClass?.declaredMethods?.filter { method ->
            method.name == "initStoryCardView" && FrameLayout::class.java.isAssignableFrom(method.returnType)
        }?.forEach { method ->
            method.isAccessible = true
            mod.hook(method).setId("$TAG:feed:initStoryCardView").intercept { chain ->
                if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                if (isMemoriesSectionHidden()) {
                    val ctx = fragmentContext(chain.thisObject)
                    if (ctx != null) return@intercept createCollapsedFrameLayout(ctx)
                }
                val result = chain.proceed()
                if (isMemoriesSectionHidden()) collapseView(result as? View)
                result
            }
            count++
        }
        return count
    }

    private fun hookRecentSaveCardHidden(cl: ClassLoader): Int {
        if (!isRecentSaveCardHidden()) return 0
        val mod = XposedCompat.module ?: return 0
        var count = 0

        val feedClass = XposedCompat.findClassOrNull(BaiduHome26HookPoints.HOME26_FEED_FRAGMENT, cl)
        feedClass?.declaredMethods?.filter { method ->
            method.name == "initSaveCardView" && View::class.java.isAssignableFrom(method.returnType)
        }?.forEach { method ->
            method.isAccessible = true
            mod.hook(method).setId("$TAG:feed:initSaveCardView").intercept { chain ->
                if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                val result = chain.proceed()
                if (isRecentSaveCardHidden()) collapseView(result as? View)
                result
            }
            count++
        }

        val saveVmClass = XposedCompat.findClassOrNull(BaiduHome26HookPoints.HOME26_SAVE_CARD_VIEW_MODEL, cl)
        if (saveVmClass != null) {
            saveVmClass.declaredMethods.filter { method ->
                !Modifier.isStatic(method.modifiers) && method.returnType == Void.TYPE && when (method.name) {
                    "cacheHomeSaveCard", "homeSaveCardInfo", "updateCardInfo" -> method.parameterTypes.isEmpty()
                    "setListData" -> method.parameterTypes.size == 2 &&
                        method.parameterTypes[0] == Boolean::class.javaPrimitiveType &&
                        List::class.java.isAssignableFrom(method.parameterTypes[1])
                    "setRecommendLink" -> method.parameterTypes.size == 2 &&
                        method.parameterTypes[0] == Boolean::class.javaPrimitiveType &&
                        method.parameterTypes[1].name.endsWith(".SaveCardState")
                    "saveRedPot" -> method.parameterTypes.size == 1 &&
                        method.parameterTypes[0] == Boolean::class.javaPrimitiveType
                    else -> false
                }
            }.forEach { method ->
                method.isAccessible = true
                mod.hook(method).setId("$TAG:saveVm:block:${method.name}").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    if (isRecentSaveCardHidden()) null else chain.proceed()
                }
                count++
            }
        }

        val recentVmClass = XposedCompat.findClassOrNull(BaiduHome26HookPoints.HOME26_RECENT_CARD_VIEW_MODEL, cl)
        if (recentVmClass != null) {
            recentVmClass.declaredMethods.filter { method ->
                !Modifier.isStatic(method.modifiers) && method.returnType == Void.TYPE && when (method.name) {
                    "initData", "preload" -> method.parameterTypes.size == 1
                    "queryRecentList" -> method.parameterTypes.size == 2 &&
                        method.parameterTypes[1] == Boolean::class.javaPrimitiveType
                    else -> false
                }
            }.forEach { method ->
                method.isAccessible = true
                mod.hook(method).setId("$TAG:recentVm:block:${method.name}").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    if (isRecentSaveCardHidden()) null else chain.proceed()
                }
                count++
            }
        }
        return count
    }

    private fun hookInspirationSection(cl: ClassLoader): Int {
        if (!isInspirationSectionHidden()) return 0
        val mod = XposedCompat.module ?: return 0
        var count = 0

        val feedClass = XposedCompat.findClassOrNull(BaiduHome26HookPoints.HOME26_FEED_FRAGMENT, cl)
        feedClass?.declaredMethods?.filter { method ->
            method.name == "initInspirationCardView" && View::class.java.isAssignableFrom(method.returnType)
        }?.forEach { method ->
            method.isAccessible = true
            mod.hook(method).setId("$TAG:feed:initInspirationCardView").intercept { chain ->
                if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                val result = chain.proceed()
                if (isInspirationSectionHidden()) collapseView(result as? View)
                result
            }
            count++
        }

        val vmClass = XposedCompat.findClassOrNull(BaiduHome26HookPoints.HOME26_INSPIRATION_VIEW_MODEL, cl)
        vmClass?.declaredMethods?.firstOrNull { method ->
            method.name == "fetchInspiration" &&
                !Modifier.isStatic(method.modifiers) &&
                method.returnType == Boolean::class.javaPrimitiveType &&
                method.parameterTypes.contentEquals(
                    arrayOf(Boolean::class.javaPrimitiveType, Boolean::class.javaPrimitiveType),
                )
        }?.apply { isAccessible = true }?.let { fetchMethod ->
            mod.hook(fetchMethod).setId("$TAG:inspirationVm:fetchInspiration").intercept { chain ->
                if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                if (isInspirationSectionHidden()) false else chain.proceed()
            }
            count++
        }
        return count
    }

    private fun hookPullUpKukuaiDisabled(cl: ClassLoader): Int {
        if (!isPullUpKukuaiDisabled()) return 0
        val mod = XposedCompat.module ?: return 0
        var count = 0

        val feedClass = XposedCompat.findClassOrNull(BaiduHome26HookPoints.HOME26_FEED_FRAGMENT, cl)
        if (feedClass != null) {
            val pullUpEnabledField = runCatching { feedClass.getDeclaredField("pullUpEnabled") }.getOrNull()
                ?.takeIf { it.type == Boolean::class.javaPrimitiveType }
                ?.apply { isAccessible = true }
            val headerMoreGuideField = runCatching { feedClass.getDeclaredField("headerMoreGuide") }.getOrNull()
                ?.takeIf { View::class.java.isAssignableFrom(it.type) }
                ?.apply { isAccessible = true }

            fun enforceDisabled(fragment: Any?) {
                if (fragment == null) return
                runCatching { pullUpEnabledField?.setBoolean(fragment, false) }
                runCatching { collapseView(headerMoreGuideField?.get(fragment) as? View) }
            }

            feedClass.declaredMethods.filter { method ->
                !Modifier.isStatic(method.modifiers) && when (method.name) {
                    "initPullUpMoreGuide" -> method.parameterTypes.isEmpty() && View::class.java.isAssignableFrom(method.returnType)
                    "refreshPullUpByInspirationAb", "initView" ->
                        method.parameterTypes.isEmpty() && method.returnType == Void.TYPE
                    else -> false
                }
            }.forEach { method ->
                method.isAccessible = true
                mod.hook(method).setId("$TAG:feed:pullUp:${method.name}").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    val result = chain.proceed()
                    if (isPullUpKukuaiDisabled()) {
                        if (method.name == "initPullUpMoreGuide") collapseView(result as? View)
                        enforceDisabled(chain.thisObject)
                    }
                    result
                }
                count++
            }
        }

        val inspirationCardClass = XposedCompat.findClassOrNull(BaiduHome26HookPoints.HOME26_INSPIRATION_CARD_VIEW, cl)
        inspirationCardClass?.declaredMethods?.firstOrNull { method ->
            method.name == "enterKukuaiByPullUp" &&
                !Modifier.isStatic(method.modifiers) &&
                method.parameterTypes.isEmpty()
        }?.let { method ->
            method.isAccessible = true
            mod.hook(method).setId("$TAG:inspirationCard:enterKukuaiByPullUp").intercept { chain ->
                if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                if (isPullUpKukuaiDisabled()) null else chain.proceed()
            }
            count++
        }

        val controllerClass = XposedCompat.findClassOrNull(BaiduHome26HookPoints.HOME26_PULL_UP_CONTROLLER, cl)
        controllerClass?.declaredMethods?.filter { method ->
            !Modifier.isStatic(method.modifiers) && method.returnType == Void.TYPE && when (method.name) {
                "onProgress" -> method.parameterTypes.contentEquals(arrayOf(Int::class.javaPrimitiveType))
                "onEnter" -> method.parameterTypes.isEmpty()
                "onBottomBounce" -> method.parameterTypes.contentEquals(arrayOf(Float::class.javaPrimitiveType))
                else -> false
            }
        }?.forEach { method ->
            method.isAccessible = true
            mod.hook(method).setId("$TAG:pullUpController:${method.name}").intercept { chain ->
                if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                if (isPullUpKukuaiDisabled()) null else chain.proceed()
            }
            count++
        }

        return count
    }

    private fun hookPullDownRefreshDisabled(cl: ClassLoader): Int {
        if (!isPullDownRefreshDisabled()) return 0
        val mod = XposedCompat.module ?: return 0
        var count = 0

        val feedClass = XposedCompat.findClassOrNull(BaiduHome26HookPoints.HOME26_FEED_FRAGMENT, cl)
        feedClass?.declaredMethods?.firstOrNull { method ->
            method.name == "initView" &&
                !Modifier.isStatic(method.modifiers) &&
                method.parameterTypes.isEmpty() &&
                method.returnType == Void.TYPE
        }?.apply { isAccessible = true }?.let { initView ->
            mod.hook(initView).setId("$TAG:feed:pullDownRefresh:initView").intercept { chain ->
                if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                val result = chain.proceed()
                if (isPullDownRefreshDisabled()) {
                    disableFeedRefreshLayout(chain.thisObject)
                }
                result
            }
            count++
        }

        val homeRefreshClass = XposedCompat.findClassOrNull(BaiduHome26HookPoints.HOME26_REFRESH_LAYOUT, cl)
        val nestedRefreshClass = XposedCompat.findClassOrNull(BaiduHome26HookPoints.NESTED_REFRESH_LOAD_MORE_LAYOUT, cl)
        if (homeRefreshClass != null && nestedRefreshClass != null) {
            XposedCompat.findMethodOrNull(
                nestedRefreshClass, "setRefreshEnabled", Boolean::class.javaPrimitiveType!!,
            )?.let { method ->
                mod.hook(method).setId("$TAG:refreshLayout:setRefreshEnabled").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    val target = chain.thisObject
                    if (isPullDownRefreshDisabled() && target != null && homeRefreshClass.isInstance(target)) {
                        (target as? View)?.let { disabledRefreshLayouts[it] = true }
                        val args = chain.args.toTypedArray()
                        args[0] = false
                        chain.proceed(args)
                    } else {
                        chain.proceed()
                    }
                }
                count++
            }
            XposedCompat.findMethodOrNull(
                nestedRefreshClass, "setRefreshing", Boolean::class.javaPrimitiveType!!,
            )?.let { method ->
                mod.hook(method).setId("$TAG:refreshLayout:setRefreshing").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    val target = chain.thisObject
                    val refreshing = chain.args.firstOrNull() as? Boolean ?: false
                    if (isPullDownRefreshDisabled() && refreshing && target != null && homeRefreshClass.isInstance(target)) {
                        null
                    } else {
                        chain.proceed()
                    }
                }
                count++
            }
            XposedCompat.findMethodOrNull(nestedRefreshClass, "isRefreshEnabled")?.let { method ->
                mod.hook(method).setId("$TAG:refreshLayout:isRefreshEnabled").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    val target = chain.thisObject
                    if (isPullDownRefreshDisabled() && target != null && homeRefreshClass.isInstance(target)) {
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

    private fun disableFeedRefreshLayout(fragment: Any?) {
        if (fragment == null) return
        runCatching {
            val binding = invokeNoArg(fragment, "getBinding") ?: return
            val refreshLayout = findFieldInHierarchy(binding.javaClass) { it.name == "refreshLayout" }
                ?.get(binding) as? View ?: return
            disabledRefreshLayouts[refreshLayout] = true
            setRefreshLayoutEnabled(refreshLayout, false)
        }.onFailure { XposedCompat.logD("[$TAG] disable refresh layout failed: ${it.message}") }
    }

    private fun setRefreshLayoutEnabled(layout: View, enabled: Boolean) {
        val method = generateSequence(layout.javaClass as Class<*>?) { it.superclass }
            .firstNotNullOfOrNull { cls ->
                XposedCompat.findMethodOrNull(cls, "setRefreshEnabled", Boolean::class.javaPrimitiveType!!)
            } ?: return
        method.invoke(layout, enabled)
    }

    private fun hookFeedHeadShowGuard(cl: ClassLoader): Int {
        if (!isMemoriesSectionHidden() && !isRecentSaveCardHidden() && !isInspirationSectionHidden()) return 0
        val mod = XposedCompat.module ?: return 0
        val feedClass = XposedCompat.findClassOrNull(BaiduHome26HookPoints.HOME26_FEED_FRAGMENT, cl) ?: return 0
        val showMethod = XposedCompat.findMethodOrNull(feedClass, "showFeedHeadFragment", String::class.java)
            ?: return 0
        mod.hook(showMethod).setId("$TAG:feed:showFeedHeadFragment").intercept { chain ->
            if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
            val moduleName = chain.args.firstOrNull() as? String
            val shouldBlock = when (moduleName) {
                HEADER_TYPE_STORY -> isMemoriesSectionHidden()
                HEADER_TYPE_SAVE, HEADER_TYPE_RECENT -> isRecentSaveCardHidden()
                HEADER_TYPE_INSPIRATION -> isInspirationSectionHidden()
                else -> false
            }
            if (shouldBlock) null else chain.proceed()
        }
        return 1
    }

    // endregion

    // region 自定义条数：最近（1–10，兼容 ART 内联与 HeightPagerView 高度刷新）

    private fun hookRecentItemLimit(cl: ClassLoader): Int {
        if (!isRecentItemLimitCustomized() || isRecentSaveCardHidden()) return 0
        val mod = XposedCompat.module ?: return 0
        var count = 0

        val recentVmClass = XposedCompat.findClassOrNull(BaiduHome26HookPoints.HOME26_RECENT_CARD_VIEW_MODEL, cl)
        if (recentVmClass != null) {
            val onRequestSuccess = XposedCompat.findMethodOrNull(recentVmClass, "onRequestSuccess", List::class.java)
            val saveByPersonConfig = XposedCompat.findMethodOrNull(recentVmClass, "saveByPersonConfig", List::class.java)
            val updateNewState = XposedCompat.findMethodOrNull(recentVmClass, "updateNewStateByData", List::class.java)

            fun handleRecentSource(model: Any?, source: List<*>?, proceed: () -> Any?): Any? {
                if (model != null) {
                    synchronized(recentSources) {
                        if (source == null) recentSources.remove(model)
                        else recentSources[model] = ArrayList(source)
                    }
                }
                if (!isRecentItemLimitCustomized() || isRecentSaveCardHidden() || source == null) {
                    return proceed()
                }
                val limit = HookSettings.homeRecentItemLimit.coerceIn(1, 10)
                val limited = source.take(limit)
                val previous = recentLimitForCall.get()
                recentLimitForCall.set(limited)
                return try {
                    val result = proceed()
                    // 防止 ART 内联私有方法导致截断参数拦截落空，结束后显式回写完整条数。
                    if (model != null && previous == null) {
                        rewriteRecentItems(model, limited)
                        XposedCompat.logD {
                            "[$TAG] recent rewrite: source=${source.size}, limited=${limited.size}, limit=$limit"
                        }
                    }
                    result
                } finally {
                    if (previous == null) recentLimitForCall.remove() else recentLimitForCall.set(previous)
                }
            }

            if (onRequestSuccess != null) {
                mod.hook(onRequestSuccess).setId("$TAG:recentVm:onRequestSuccess").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    handleRecentSource(chain.thisObject, chain.args.firstOrNull() as? List<*>) { chain.proceed() }
                }
                count++
            }

            // 同步拦截静态回调入口 requestRecentAndDirectlyUse$lambda$7，避免外层直接内联 onRequestSuccess。
            recentVmClass.declaredMethods.filter { method ->
                Modifier.isStatic(method.modifiers) &&
                    method.name.startsWith("requestRecentAndDirectlyUse\$lambda") &&
                    method.parameterTypes.size == 2 &&
                    method.parameterTypes[0] == recentVmClass &&
                    List::class.java.isAssignableFrom(method.parameterTypes[1])
            }.forEach { lambdaMethod ->
                lambdaMethod.isAccessible = true
                mod.hook(lambdaMethod).setId("$TAG:recentVm:${lambdaMethod.name}").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    handleRecentSource(chain.args.getOrNull(0), chain.args.getOrNull(1) as? List<*>) {
                        chain.proceed()
                    }
                }
                count++
            }

            listOfNotNull(
                saveByPersonConfig?.let { it to "saveByPersonConfig" },
                updateNewState?.let { it to "updateNewStateByData" },
            ).forEach { (method, label) ->
                mod.hook(method).setId("$TAG:recentVm:$label").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    val limited = recentLimitForCall.get()
                    if (limited != null && recentRewriting.get() != true &&
                        isRecentItemLimitCustomized() && !isRecentSaveCardHidden()
                    ) {
                        val args = chain.args.toTypedArray()
                        args[0] = limited
                        chain.proceed(args)
                    } else {
                        chain.proceed()
                    }
                }
                count++
            }
        }

        // 1. 直接 Hook public final applyRecentState()（防止 private setPageItemsHeight 被内联导致页高锁死在 3 行）。
        val cardClass = XposedCompat.findClassOrNull(BaiduHome26HookPoints.HOME26_SAVE_CARD_VIEW, cl)
        cardClass?.let { XposedCompat.findMethodOrNull(it, "applyRecentState") }?.let { applyRecent ->
            mod.hook(applyRecent).setId("$TAG:saveCard:applyRecentState").intercept { chain ->
                if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                val result = chain.proceed()
                if (isRecentItemLimitCustomized() && !isRecentSaveCardHidden()) {
                    (chain.thisObject as? ViewGroup)?.let { card ->
                        recordSaveCardTarget(card)
                        syncRecentPageHeight(card)
                    }
                }
                result
            }
            count++
        }

        // 2. 放开最近页 FlowCollector 中的 HintSwipeView 与页高上限。
        val collectorClass = XposedCompat.findClassOrNull(
            "${BaiduHome26HookPoints.HOME26_SAVE_CARD_VIEW}\$initObserver\$6\$1", cl,
        )
        val emitMethod = collectorClass?.declaredMethods?.firstOrNull { method ->
            method.name == "emit" &&
                !method.isBridge &&
                method.parameterTypes.size == 2 &&
                method.parameterTypes[0].name.endsWith(".FHRecentUiState")
        }?.apply { isAccessible = true }
        val ownerField = collectorClass?.declaredFields?.firstOrNull { field ->
            !Modifier.isStatic(field.modifiers) &&
                field.type.name == BaiduHome26HookPoints.HOME26_SAVE_CARD_VIEW
        }?.apply { isAccessible = true }
        if (emitMethod != null && ownerField != null) {
            mod.hook(emitMethod).setId("$TAG:saveCard:recentObserverEmit").intercept { chain ->
                if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                val result = chain.proceed()
                if (isRecentItemLimitCustomized() && !isRecentSaveCardHidden()) {
                    val card = runCatching { ownerField.get(chain.thisObject) as? ViewGroup }.getOrNull()
                    val state = chain.args.firstOrNull()
                    if (card != null && state != null) {
                        val size = (invokeNoArg(state, "getRecentList") as? List<*>)?.size ?: 0
                        syncRecentPageHeight(card, size)
                    }
                }
                result
            }
            count++
        }

        return count
    }

    private fun rewriteRecentItems(model: Any, items: List<*>) {
        if (recentRewriting.get() == true) return
        recentRewriting.set(true)
        try {
            runCatching {
                XposedCompat.findMethodOrNull(model.javaClass, "saveByPersonConfig", List::class.java)
                    ?.invoke(model, items)
            }.onFailure { XposedCompat.logW("[$TAG] rewrite recent cache failed: ${it.message}") }
            runCatching {
                XposedCompat.findMethodOrNull(model.javaClass, "updateNewStateByData", List::class.java)
                    ?.invoke(model, items)
            }.onFailure { XposedCompat.logW("[$TAG] rewrite recent state failed: ${it.message}") }
        } finally {
            recentRewriting.remove()
        }
    }

    private fun syncRecentPageHeight(card: ViewGroup, knownSize: Int? = null) {
        runCatching {
            val size = knownSize ?: run {
                val recentVm = invokeNoArg(card, "getRecentCardViewModel") ?: return
                val uiState = invokeNoArg(recentVm, "getUiState") ?: return
                val value = invokeNoArg(uiState, "getValue") ?: return
                (invokeNoArg(value, "getRecentList") as? List<*>)?.size ?: 0
            }
            if (size <= 0) return
            val limit = HookSettings.homeRecentItemLimit.coerceIn(1, 10)
            val itemHeight = itemHeightPx(card)
            if (itemHeight <= 0) return
            val clamped = size.coerceIn(1, limit)
            val targetHeight = itemHeight * clamped

            val recentPageBinding = invokeNoArg(card, "getRecentPageBinding")
            val hintScroll = recentPageBinding?.let { binding ->
                findFieldInHierarchy(binding.javaClass) { it.name == "hintScroll" }?.get(binding)
            }
            if (hintScroll != null) {
                XposedCompat.findMethodOrNull(hintScroll.javaClass, "setHintHeight", Int::class.javaPrimitiveType!!)
                    ?.invoke(hintScroll, targetHeight)
            }
            applyCustomPageItemsHeight(card, page = 0, count = clamped, limit = limit)
        }.onFailure { XposedCompat.logD("[$TAG] sync recent page height failed: ${it.message}") }
    }

    // endregion

    // region 转存 & 订阅：独立行数控制 + 永久缓存秒开 + 空闲网络刷新

    private fun hookSaveAndLinkCard(cl: ClassLoader): Int {
        if (isRecentSaveCardHidden()) return 0
        val mod = XposedCompat.module ?: return 0
        var count = 0

        val cardClass = XposedCompat.findClassOrNull(BaiduHome26HookPoints.HOME26_SAVE_CARD_VIEW, cl)
        if (cardClass != null) {
            val setPageItemsHeight = XposedCompat.findMethodOrNull(
                cardClass, "setPageItemsHeight", Int::class.javaPrimitiveType!!, Int::class.javaPrimitiveType!!,
            )
            if (setPageItemsHeight != null) {
                mod.hook(setPageItemsHeight).setId("$TAG:saveCard:setPageItemsHeight").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    if (isRecentSaveCardHidden()) return@intercept chain.proceed()
                    val page = chain.args.getOrNull(0) as? Int ?: return@intercept chain.proceed()
                    val rawCount = chain.args.getOrNull(1) as? Int ?: return@intercept chain.proceed()
                    val limit = when {
                        page == 0 && isRecentItemLimitCustomized() -> HookSettings.homeRecentItemLimit.coerceIn(1, 10)
                        page == 1 && isSaveItemLimitCustomized() -> HookSettings.homeSaveItemLimit.coerceIn(1, 10)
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
                        mod.hook(method).setId("$TAG:saveCard:dataInfoState").intercept { chain ->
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
                        mod.hook(method).setId("$TAG:saveCard:linkUpdateState").intercept { chain ->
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

        // 未隐藏卡片时，始终启用转存与订阅的永久缓存秒开 + 空闲刷新；未开启条数自定义时严守宿主原生行数。
        count += hookSubscriptionCacheAndLimit(mod, cl)
        count += hookSavedHistoryCacheAndIdleRefresh(mod, cl)
        return count
    }

    private fun applyCustomPageItemsHeight(card: ViewGroup, page: Int, count: Int, limit: Int): Boolean {
        return runCatching {
            val itemHeight = itemHeightPx(card)
            if (itemHeight <= 0) return false
            val pager = saveCardPagerView(card) ?: return false
            val clamped = count.coerceIn(1, limit)
            XposedCompat.findMethodOrNull(
                pager.javaClass, "setPageHeight", Int::class.javaPrimitiveType!!, Int::class.javaPrimitiveType!!,
            )?.invoke(pager, page, itemHeight * clamped) ?: return false
            true
        }.getOrDefault(false)
    }

    private fun renderExtraSaveRows(card: ViewGroup, uiState: Any) {
        runCatching {
            val saveList = invokeNoArg(uiState, "getSaveList") as? List<*> ?: return
            val savePageBinding = invokeNoArg(card, "getSavePageBinding") ?: return
            val saveContent = findFieldInHierarchy(savePageBinding.javaClass) { it.name == "saveContent" }
                ?.get(savePageBinding) as? ViewGroup ?: return

            val limit = effectiveSaveLimit()
            val visibleCount = minOf(limit, saveList.size)

            listOf("rootOneLayout", "rootTwoLayout", "rootThreeLayout").forEachIndexed { idx, fieldName ->
                val nativeRow = findFieldInHierarchy(savePageBinding.javaClass) { it.name == fieldName }
                    ?.get(savePageBinding) as? View
                if (nativeRow != null) {
                    nativeRow.visibility = if (idx < visibleCount) View.VISIBLE else View.GONE
                }
            }

            val holders = extraSaveRows.getOrPut(saveContent) { mutableListOf() }
            for (index in 3 until visibleCount) {
                val item = saveList[index] ?: continue
                val holder = obtainExtraSaveRow(card, saveContent, holders, index) ?: break
                val hash = item.hashCode()
                if (holder.item !== item || holder.itemHash != hash) {
                    if (!bindExtraSaveRow(card, holder.view, item, index)) {
                        holder.view.visibility = View.GONE
                        continue
                    }
                    holder.item = item
                    holder.itemHash = hash
                }
                holder.view.visibility = View.VISIBLE
            }
            holders.drop((visibleCount - 3).coerceAtLeast(0)).forEach { holder ->
                holder.view.visibility = View.GONE
                holder.item = null
            }

            if (visibleCount > 0) {
                applyCustomPageItemsHeight(card, page = 1, count = visibleCount, limit = limit)
            }
        }.onFailure { error ->
            XposedCompat.logW("[$TAG] render extra save rows failed: ${error.message}")
        }
    }

    private fun obtainExtraSaveRow(
        card: ViewGroup,
        saveContent: ViewGroup,
        holders: MutableList<ExtraRowHolder>,
        index: Int,
    ): ExtraRowHolder? {
        val offset = index - 3
        holders.getOrNull(offset)?.let { return it }
        if (holders.size != offset) return null
        val row = inflateHostChild(
            contextView = card,
            container = saveContent,
            layoutName = "home26ai_save_card_save_page",
            parentIdName = "save_content",
            childIdName = "root_one_layout",
        ) ?: return null
        row.tag = index.toString()
        row.visibility = View.GONE
        attachHostLongClickWithCoordinate(row, card)
        findHostView<View>(row, "fh_cl_one")?.setOnClickListener {
            invokeFilePreview(card, index)
        }
        saveContent.addView(row)
        return ExtraRowHolder(saveContent, row).also { holders.add(it) }
    }

    private fun bindExtraSaveRow(card: ViewGroup, row: View, item: Any, index: Int): Boolean {
        val method = card.javaClass.declaredMethods.firstOrNull { candidate ->
            candidate.name == "setRecentItemData" &&
                candidate.returnType == Void.TYPE &&
                candidate.parameterTypes.size == 8 &&
                candidate.parameterTypes[6].isInstance(item) &&
                candidate.parameterTypes[7] == Int::class.javaPrimitiveType
        }?.apply { isAccessible = true } ?: return false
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
            XposedCompat.logW("[$TAG] bind extra save row failed: ${error.message}")
            false
        }
    }

    private fun invokeFilePreview(card: ViewGroup, index: Int) {
        runCatching {
            XposedCompat.findMethodOrNull(card.javaClass, "filePreview", Int::class.javaPrimitiveType!!)
                ?.invoke(card, index)
        }.onFailure { error ->
            XposedCompat.logW("[$TAG] invoke filePreview($index) failed: ${error.message}")
        }
    }

    private fun renderExtraLinkRows(card: ViewGroup, uiState: Any) {
        runCatching {
            val updateList = invokeNoArg(uiState, "getUpdateList") as? List<*> ?: return
            val linkPageBinding = invokeNoArg(card, "getLinkPageBinding") ?: return
            val linkContent = findFieldInHierarchy(linkPageBinding.javaClass) { it.name == "linkContent" }
                ?.get(linkPageBinding) as? ViewGroup ?: return

            val limit = effectiveLinkLimit()
            val visibleCount = minOf(limit, updateList.size)
            val holders = extraLinkRows.getOrPut(linkContent) { mutableListOf() }

            if (visibleCount <= 0) {
                holders.forEach { it.view.visibility = View.GONE; it.item = null }
                return
            }

            for (index in 1 until visibleCount) {
                val item = updateList[index] ?: continue
                val holder = obtainExtraLinkRow(card, linkContent, holders, index) ?: break
                val hash = item.hashCode()
                if (holder.item !== item || holder.itemHash != hash) {
                    if (!bindExtraLinkRow(card, holder, item, index)) {
                        holder.view.visibility = View.GONE
                        continue
                    }
                    holder.item = item
                    holder.itemHash = hash
                }
                holder.view.visibility = View.VISIBLE
            }
            holders.drop((visibleCount - 1).coerceAtLeast(0)).forEach { holder ->
                holder.view.visibility = View.GONE
                holder.item = null
            }

            updateLinkPageHeight(card, linkPageBinding, updateList.take(visibleCount))
        }.onFailure { error ->
            XposedCompat.logW("[$TAG] render extra link rows failed: ${error.message}")
        }
    }

    private fun obtainExtraLinkRow(
        card: ViewGroup,
        linkContent: ViewGroup,
        holders: MutableList<ExtraRowHolder>,
        index: Int,
    ): ExtraRowHolder? {
        val offset = index - 1
        holders.getOrNull(offset)?.let { return it }
        if (holders.size != offset) return null
        val row = inflateHostChild(
            contextView = card,
            container = linkContent,
            layoutName = "home26ai_save_card_link_page",
            parentIdName = "link_content",
            childIdName = "link_root_one_layout",
        ) ?: return null
        row.tag = index.toString()
        row.visibility = View.GONE
        attachHostLongClickWithCoordinate(row, card)
        (card as? View.OnClickListener)?.let(row::setOnClickListener)
        linkContent.addView(row)
        return ExtraRowHolder(linkContent, row).also { holders.add(it) }
    }

    private fun bindExtraLinkRow(
        card: ViewGroup,
        holder: ExtraRowHolder,
        item: Any,
        cardIndex: Int,
    ): Boolean {
        val methods = HomeSaveCardBindingResolver.subscriptionBinder(
            card.javaClass, item.javaClass, View::class.java,
        ) ?: return false
        val updateRoot = findHostView<View>(holder.view, "update_root") ?: return false
        return runCatching {
            val binding = holder.subscriptionBinding ?: methods.second.invoke(null, updateRoot).also {
                holder.subscriptionBinding = it
            }
            methods.first.invoke(card, binding, item)
            holder.view.tag = cardIndex.toString()
            (card as? View.OnClickListener)?.let(holder.view::setOnClickListener)
            bindExtraLinkFileActions(card, binding, cardIndex)
            true
        }.getOrElse { error ->
            XposedCompat.logW("[$TAG] bind extra link row failed: ${error.message}")
            false
        }
    }

    private fun bindExtraLinkFileActions(card: ViewGroup, binding: Any, cardIndex: Int) {
        val previewMethod = XposedCompat.findMethodOrNull(
            card.javaClass, "updateFilePreview", Int::class.javaPrimitiveType!!, Int::class.javaPrimitiveType!!,
        )
        val transferMethod = XposedCompat.findMethodOrNull(
            card.javaClass, "updateFileTransfer", Int::class.javaPrimitiveType!!, Int::class.javaPrimitiveType!!,
        )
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

    private fun hookSubscriptionCacheAndLimit(
        mod: io.github.libxposed.api.XposedModule,
        cl: ClassLoader,
    ): Int {
        var count = 0
        val stateClass = XposedCompat.findClassOrNull(BaiduHome26HookPoints.HOME26_SAVE_CARD_UI_STATE, cl)
            ?: return 0
        val copyMethod = findHome26UiStateCopyMethod(stateClass) ?: return 0

        mod.hook(copyMethod).setId("$TAG:saveUiState:copy").intercept { chain ->
            if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
            val args = chain.args.toTypedArray()
            var modified = false
            val batch = subscriptionItemsForCall.get()
            val state = args.firstOrNull() as? Enum<*>
            if (batch?.first == stateClass && state?.name == "LINK_UPDATE_DATA") {
                args[2] = batch.second
                modified = true
            }
            // 只要已有转存或订阅缓存数据，立即标记对应 Finished=true，避免宿主 showPagePending 白等网络返回。
            if (!isRecentSaveCardHidden()) {
                val saveList = args.getOrNull(1) as? List<*>
                if (!saveList.isNullOrEmpty()) {
                    if (args[5] != true) {
                        args[5] = true
                        modified = true
                    }
                    if (args[7] != false) {
                        args[7] = false
                        modified = true
                    }
                }
                val updateList = args.getOrNull(2) as? List<*>
                if (!updateList.isNullOrEmpty()) {
                    if (args[6] != true) {
                        args[6] = true
                        modified = true
                    }
                    if (args[8] != false) {
                        args[8] = false
                        modified = true
                    }
                }
            }
            if (modified) chain.proceed(args) else chain.proceed()
        }
        count++

        val observerClassName =
            "${BaiduHome26HookPoints.HOME26_SAVE_CARD_VIEW_MODEL}\$updateCardInfo\$\$inlined\$observerOnlyOnce\$1"
        val observerClass = XposedCompat.findClassOrNull(observerClassName, cl) ?: return count
        observerClass.declaredMethods.filter { method ->
            method.name == "onChanged" &&
                !method.isBridge &&
                method.returnType == Void.TYPE &&
                method.parameterTypes.size == 1
        }.forEach { method ->
            method.isAccessible = true
            mod.hook(method).setId("$TAG:saveVm:updateCardInfoObserver").intercept { chain ->
                if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                val previous = subscriptionItemsForCall.get()
                val items = if (!isRecentSaveCardHidden()) {
                    readAndPersistSubscriptionResponse(chain.args.firstOrNull(), cl)
                } else null
                subscriptionItemsForCall.set(items?.let { stateClass to it })
                try {
                    chain.proceed()
                } finally {
                    if (previous == null) subscriptionItemsForCall.remove()
                    else subscriptionItemsForCall.set(previous)
                }
            }
            count++
        }
        return count
    }

    private fun readAndPersistSubscriptionResponse(result: Any?, cl: ClassLoader): List<*>? {
        if (result == null) return null
        return runCatching {
            val response = invokeNoArg(result, "getData") ?: return null
            val info = invokeNoArg(response, "getData") ?: return null
            val source = invokeNoArg(info, "getData") as? List<*> ?: return null
            val valid = source.filterNotNull().filter { item ->
                val status = invokeNoArg(item, "getStatus") as? Number
                status?.toInt() == 0
            }.take(SavedHistorySnapshotRules.MAX_ITEMS)
            if (valid.isNotEmpty()) {
                runCatching {
                    val uid = resolveAccountCredentials(cl).uid
                    HomeSavedHistoryCache.writeSubscriptions(uid, valid.first().javaClass, valid)
                }
            }
            valid.take(effectiveLinkLimit())
        }.getOrNull()
    }

    private fun hookSavedHistoryCacheAndIdleRefresh(
        mod: io.github.libxposed.api.XposedModule,
        cl: ClassLoader,
    ): Int {
        var count = 0
        val vmClass = XposedCompat.findClassOrNull(BaiduHome26HookPoints.HOME26_SAVE_CARD_VIEW_MODEL, cl)
            ?: return 0
        // ViewModel 创建时第一时间在后台预读转存与订阅两份永久缓存，零主线程 IO 阻塞。
        runCatching { vmClass.getDeclaredConstructor().apply { isAccessible = true } }.getOrNull()?.let { ctor ->
            mod.hook(ctor).setId("$TAG:saveVm:ctorPreload").intercept { chain ->
                val result = chain.proceed()
                val vm = chain.thisObject
                if (!ModuleLifetime.isRetiring && vm != null && !isRecentSaveCardHidden()) {
                    runCatching {
                        val session = savedHistorySession(vm, cl)
                        ensureSavedCachePreloaded(vm, session)
                        preloadSubscriptionCache(vm, cl)
                    }
                }
                result
            }
            count++
        }
        val setList = HomeSaveCardBindingResolver.listWriter(vmClass) ?: return count
        mod.hook(setList).setId("$TAG:saveVm:setListData").intercept { chain ->
            if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
            val viewModel = chain.thisObject ?: return@intercept chain.proceed()
            if (publishingSavedHistory.get() === viewModel) return@intercept chain.proceed()
            val nativeItems = chain.args.getOrNull(1) as? List<*> ?: return@intercept chain.proceed()
            val expanded = if (!isRecentSaveCardHidden()) {
                runCatching { prepareSavedList(viewModel, cl, nativeItems) }.getOrNull()
            } else null
            val result = if (expanded != null) {
                chain.proceed(chain.args.toTypedArray().apply { this[1] = expanded })
            } else {
                chain.proceed()
            }
            startSavedHistory(viewModel, cl)
            result
        }
        count++

        listOf("cacheHomeSaveCard", "homeSaveCardInfo", "updateCardInfo").forEach { methodName ->
            val method = XposedCompat.findMethodOrNull(vmClass, methodName) ?: return@forEach
            mod.hook(method).setId("$TAG:saveVm:$methodName").intercept { chain ->
                if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                val result = chain.proceed()
                val vm = chain.thisObject
                if (vm != null && !isRecentSaveCardHidden()) {
                    if (methodName == "cacheHomeSaveCard" || methodName == "updateCardInfo") {
                        preloadSubscriptionCache(vm, cl)
                    }
                    if (methodName != "updateCardInfo") {
                        startSavedHistory(vm, cl, refresh = methodName == "homeSaveCardInfo")
                    }
                }
                result
            }
            count++
        }
        return count
    }

    private fun preloadSubscriptionCache(viewModel: Any, cl: ClassLoader) {
        runCatching {
            val session = savedHistorySession(viewModel, cl)
            val linkItemClass = XposedCompat.findClassOrNull(BaiduHome26HookPoints.HOME26_UPDATED_DATA_INFO, cl)
                ?: return
            val mem = HomeSavedHistoryCache.readSubscriptionsMemory(session.uid, linkItemClass)
            if (!mem.isNullOrEmpty()) {
                publishCachedSubscriptions(viewModel, mem.take(effectiveLinkLimit()))
                return
            }
            if (session.linkDiskLoadStarted) return
            session.linkDiskLoadStarted = true
            val vmRef = WeakReference(viewModel)
            HomeSavedHistoryCache.readSubscriptionsAsync(session.uid, linkItemClass) { loaded ->
                val vm = vmRef.get() ?: return@readSubscriptionsAsync
                if (loaded.isNullOrEmpty() || isRecentSaveCardHidden() || saveHistorySessions[vm] !== session) {
                    return@readSubscriptionsAsync
                }
                publishCachedSubscriptions(vm, loaded.take(effectiveLinkLimit()))
            }
        }.onFailure {
            XposedCompat.logD("[$TAG] early subscription cache unavailable: ${it.javaClass.simpleName}")
        }
    }

    private fun publishCachedSubscriptions(viewModel: Any, items: List<Any>) {
        if (items.isEmpty()) return
        runCatching {
            val stateFlow = findFieldInHierarchy(viewModel.javaClass) { it.name == "_uiState" }?.get(viewModel)
                ?: return
            val current = invokeNoArg(stateFlow, "getValue") ?: return
            val existing = invokeNoArg(current, "getUpdateList") as? List<*>
            if (!existing.isNullOrEmpty()) return
            val copy = findHome26UiStateCopyMethod(current.javaClass) ?: return
            val linkState = copy.parameterTypes[0].enumConstants
                ?.firstOrNull { (it as? Enum<*>)?.name == "LINK_UPDATE_DATA" } ?: return
            val saveList = invokeNoArg(current, "getSaveList") as? List<*> ?: emptyList<Any>()
            val hasMore = invokeNoArg(current, "getHasMore") as? Boolean ?: false
            val extra = invokeNoArg(current, "getExtraInfoOfShareLink")
            val saveFinished = saveList.isNotEmpty() || (invokeNoArg(current, "getSaveListFinished") as? Boolean ?: false)
            val saveNoNet = if (saveList.isNotEmpty()) false else (invokeNoArg(current, "getSaveListNoNet") as? Boolean ?: false)
            // 立即将 linkListFinished 置为 true，让 renderLinkPage 秒显缓存卡片而无需等待网络回调。
            val nextState = copy.invoke(
                current, linkState, saveList, items, hasMore, extra,
                saveFinished, true, saveNoNet, false,
            ) ?: return
            val setValue = stateFlow.javaClass.methods.firstOrNull {
                it.name == "setValue" && it.parameterTypes.size == 1
            } ?: return
            setValue.invoke(stateFlow, nextState)
        }.onFailure { error ->
            XposedCompat.logD("[$TAG] publish cached subscriptions failed: ${error.message}")
        }
    }

    private fun findHome26UiStateCopyMethod(stateClass: Class<*>): Method? =
        stateClass.declaredMethods.singleOrNull { method ->
            !Modifier.isStatic(method.modifiers) &&
                method.name == "copy" &&
                method.returnType == stateClass &&
                method.parameterTypes.size == 9 &&
                method.parameterTypes[0].isEnum &&
                List::class.java.isAssignableFrom(method.parameterTypes[1]) &&
                List::class.java.isAssignableFrom(method.parameterTypes[2])
        }?.apply { isAccessible = true }

    private fun savedHistorySession(viewModel: Any, cl: ClassLoader): SavedHistorySession {
        val uid = resolveAccountCredentials(cl).uid
        return synchronized(saveHistorySessions) {
            saveHistorySessions[viewModel]?.takeIf { it.uid == uid } ?: run {
                val itemClass = XposedCompat.findClassOrNull(BaiduHome26HookPoints.HOME26_SAVED_DATA_INFO, cl)
                    ?: throw SavedHistoryNotReadyException("saved item class unavailable")
                SavedHistorySession(uid, itemClass).also { saveHistorySessions[viewModel] = it }
            }
        }
    }

    private fun prepareSavedList(viewModel: Any, cl: ClassLoader, source: List<*>): List<Any>? {
        val session = savedHistorySession(viewModel, cl)
        if (source.any { !session.itemClass.isInstance(it) }) return null
        val native = source.filterNotNull().take(SavedHistorySnapshotRules.MAX_ITEMS)
        if (session.nativeItems != native) session.nativeRevision++
        session.nativeItems = native
        val limit = effectiveSaveLimit()
        val expanded = session.items?.let {
            HomeSavedHistoryCache.extend(session.nativeItems, it, limit)
        }
        if (expanded != null) {
            saveHistorySnapshot(session, session.items ?: expanded)
        } else if (session.request.phase == SavedHistoryRetryState.Phase.COMPLETE) {
            session.request = SavedHistoryRetryState()
        }
        return expanded
    }

    private fun saveHistorySnapshot(session: SavedHistorySession, items: List<Any>) {
        if (!session.needsSnapshot) return
        session.needsSnapshot = false
        HomeSavedHistoryCache.write(session.uid, session.itemClass, items)
    }

    private fun startSavedHistory(viewModel: Any, cl: ClassLoader, refresh: Boolean = false) {
        if (isRecentSaveCardHidden()) return
        runCatching {
            val session = savedHistorySession(viewModel, cl)
            ensureSavedCachePreloaded(viewModel, session)
            val now = System.currentTimeMillis()
            if (refresh && now - session.lastRefreshAtMs >= IDLE_REFRESH_COOLDOWN_MS && (
                    session.request.phase == SavedHistoryRetryState.Phase.COMPLETE ||
                        session.request.phase == SavedHistoryRetryState.Phase.TERMINAL
                    )
            ) {
                session.request = SavedHistoryRetryState()
            }
            val requestState = session.request
            val delayMillis = synchronized(requestState) { requestState.scheduleNext() } ?: return
            postSavedHistoryAttempt(viewModel, cl, session, requestState, delayMillis)
        }.onFailure {
            XposedCompat.logD("[$TAG] early saved history unavailable: ${it.javaClass.simpleName}")
        }
    }

    private fun ensureSavedCachePreloaded(viewModel: Any, session: SavedHistorySession) {
        if (session.diskLoadStarted) {
            val cached = session.items
            if (!cached.isNullOrEmpty() && session.nativeItems.isEmpty()) {
                publishSavedHistory(viewModel, cached.take(effectiveSaveLimit()))
            }
            return
        }
        session.diskLoadStarted = true
        val vmRef = WeakReference(viewModel)
        HomeSavedHistoryCache.readAsync(session.uid, session.itemClass) { loaded ->
            val vm = vmRef.get() ?: return@readAsync
            if (loaded.isNullOrEmpty() || isRecentSaveCardHidden() || saveHistorySessions[vm] !== session) {
                return@readAsync
            }
            if (session.items == null) session.items = loaded
            val expanded = HomeSavedHistoryCache.extend(session.nativeItems, loaded, effectiveSaveLimit())
            if (expanded != null) publishSavedHistory(vm, expanded)
        }
    }

    private fun postSavedHistoryAttempt(
        viewModel: Any,
        cl: ClassLoader,
        session: SavedHistorySession,
        requestState: SavedHistoryRetryState,
        delayMillis: Long,
    ) {
        val reference = WeakReference(viewModel)
        val trigger = Runnable {
            val model = reference.get() ?: return@Runnable
            if (ModuleLifetime.isRetiring || isRecentSaveCardHidden() ||
                saveHistorySessions[model] !== session || session.request !== requestState
            ) return@Runnable
            if (!synchronized(requestState) { requestState.beginScheduledAttempt() }) return@Runnable
            session.lastRefreshAtMs = System.currentTimeMillis()
            requestSavedHistory(model, cl, session, requestState)
        }
        if (delayMillis > 0L) {
            mainHandler.postDelayed(trigger, delayMillis)
            return
        }
        // 首屏阶段让位给主线程渲染，在主线程空闲后发起后台刷新，保留 6s 兜底。
        var fired = false
        lateinit var idleHandler: MessageQueue.IdleHandler
        val fallback = Runnable {
            if (fired) return@Runnable
            fired = true
            unregisterIdleHandler(idleHandler)
            trigger.run()
        }
        idleHandler = MessageQueue.IdleHandler {
            synchronized(idleHandlers) { idleHandlers.remove(idleHandler) }
            if (!fired) {
                fired = true
                mainHandler.removeCallbacks(fallback)
                trigger.run()
            }
            false
        }
        synchronized(idleHandlers) { idleHandlers += idleHandler }
        Looper.getMainLooper().queue.addIdleHandler(idleHandler)
        mainHandler.postDelayed(fallback, IDLE_FALLBACK_DELAY_MS)
    }

    private fun unregisterIdleHandler(handler: MessageQueue.IdleHandler) {
        synchronized(idleHandlers) { idleHandlers.remove(handler) }
        runCatching { Looper.getMainLooper().queue.removeIdleHandler(handler) }
    }

    private fun requestSavedHistory(
        viewModel: Any,
        cl: ClassLoader,
        session: SavedHistorySession,
        requestState: SavedHistoryRetryState,
    ) {
        runCatching {
            val credentials = resolveAccountCredentials(cl)
            if (credentials.uid != session.uid) {
                synchronized(requestState) { requestState.markTerminal() }
                return
            }
            val context = HookSettings.appContext()?.applicationContext
                ?: throw SavedHistoryNotReadyException("host application context unavailable")
            val evidenceClass = XposedCompat.findClassOrNull(BaiduHomeCardHookPoints.EVIDENCE, cl)
                ?: error("Evidence unavailable")
            val evidence = evidenceClass.getDeclaredConstructor(String::class.java, String::class.java)
                .newInstance(credentials.uid, credentials.bduss)
            val service = createTransferSavedService(context, cl)
            val fetchMethod = (service.javaClass.methods.asSequence() +
                service.javaClass.declaredMethods.asSequence()).firstOrNull { method ->
                method.parameterTypes.size == 4 &&
                    method.parameterTypes[0] == evidenceClass &&
                    method.parameterTypes.drop(1).all { it == Int::class.javaPrimitiveType }
            }?.apply { isAccessible = true } ?: error("fetchSavedList unavailable")
            val liveData = fetchMethod.invoke(service, evidence, 1, SavedHistorySnapshotRules.MAX_ITEMS, 0)
                ?: error("saved history LiveData unavailable")
            synchronized(requestState) { requestState.markObserving() }
            if (!observeSavedHistory(
                    liveData = liveData,
                    cl = cl,
                    viewModel = viewModel,
                    session = session,
                    nativeRevision = session.nativeRevision,
                    requestState = requestState,
                )
            ) {
                error("saved history observer unavailable")
            }
            XposedCompat.logD("[$TAG] idle saved history requested: attempt=${requestState.attemptCount}")
        }.onFailure { error ->
            if (error is SavedHistoryNotReadyException) {
                val retryDelay = synchronized(requestState) { requestState.markRetryableFailure() }
                if (retryDelay != null) {
                    postSavedHistoryAttempt(viewModel, cl, session, requestState, retryDelay)
                } else {
                    synchronized(requestState) { requestState.markTerminal() }
                }
            } else {
                synchronized(requestState) { requestState.markTerminal() }
                XposedCompat.logW("[$TAG] idle saved history request failed: ${error.message}")
            }
        }
    }

    private fun observeSavedHistory(
        liveData: Any,
        cl: ClassLoader,
        viewModel: Any,
        session: SavedHistorySession,
        nativeRevision: Int,
        requestState: SavedHistoryRetryState,
    ): Boolean {
        val observerClass = XposedCompat.findClassOrNull(BaiduHomeCardHookPoints.ANDROIDX_OBSERVER, cl)
            ?: return false
        val observeForever = liveData.javaClass.methods.firstOrNull {
            it.name == "observeForever" && it.parameterTypes.contentEquals(arrayOf(observerClass))
        } ?: return false
        val removeObserver = liveData.javaClass.methods.firstOrNull {
            it.name == "removeObserver" && it.parameterTypes.contentEquals(arrayOf(observerClass))
        } ?: return false
        val reference = WeakReference(viewModel)
        lateinit var observer: Any
        val timeout = Runnable {
            runCatching {
                removeObserver.invoke(liveData, observer)
                observers.remove(observer)
            }
            synchronized(requestState) { requestState.markTerminal() }
        }
        fun detach() {
            mainHandler.removeCallbacks(timeout)
            removeObserver.invoke(liveData, observer)
            observers.remove(observer)
        }
        val handler = InvocationHandler { proxy, method, args ->
            when (method.name) {
                "onChanged" -> {
                    val model = reference.get()
                    val currentAccount = runCatching { resolveAccountCredentials(cl).uid }.getOrNull()
                    if (ModuleLifetime.isRetiring || isRecentSaveCardHidden() || model == null ||
                        saveHistorySessions[model] !== session || session.request !== requestState ||
                        currentAccount != session.uid
                    ) {
                        detach()
                        synchronized(requestState) { requestState.markTerminal() }
                        return@InvocationHandler null
                    }
                    val result = args?.firstOrNull()
                    val response = result?.let { invokeNoArg(it, "getData") }
                    val info = response?.let { invokeNoArg(it, "getData") }
                    val history = info?.let { invokeNoArg(it, "getTransferList") } as? List<*>
                    if (history == null) {
                        val resultName = result?.javaClass?.simpleName.orEmpty()
                        if (resultName != "Operating" && resultName.isNotEmpty()) {
                            detach()
                            synchronized(requestState) { requestState.markTerminal() }
                        }
                        return@InvocationHandler null
                    }
                    detach()
                    runCatching {
                        val source = history.take(SavedHistorySnapshotRules.MAX_ITEMS)
                        val mapped = source.mapNotNull { item ->
                            item?.let { HomeSavedHistoryCache.convert(it, session.itemClass) }
                        }
                        if (mapped.size != source.size) return@runCatching
                        session.items = mapped
                        session.needsSnapshot = true
                        saveHistorySnapshot(session, mapped)
                        val expanded = HomeSavedHistoryCache.refreshed(
                            session.nativeItems, mapped, effectiveSaveLimit(), session.nativeRevision == nativeRevision,
                        )
                        if (expanded != null) {
                            publishSavedHistory(model, expanded)
                        }
                    }.onFailure {
                        XposedCompat.logW("[$TAG] saved history apply failed: ${it.javaClass.simpleName}")
                    }
                    synchronized(requestState) { requestState.markComplete() }
                    null
                }
                "equals" -> proxy === args?.firstOrNull()
                "hashCode" -> System.identityHashCode(proxy)
                "toString" -> "PureDuPanHome26SavedHistoryObserver"
                else -> null
            }
        }
        observer = Proxy.newProxyInstance(observerClass.classLoader, arrayOf(observerClass), handler)
        observers[observer] = liveData to removeObserver
        mainHandler.postDelayed(timeout, 15_000L)
        try {
            observeForever.invoke(liveData, observer)
        } catch (error: Throwable) {
            detach()
            throw error
        }
        return true
    }

    private fun publishSavedHistory(viewModel: Any, saveList: List<Any>) {
        if (saveList.isEmpty()) return
        runCatching {
            val stateFlow = invokeNoArg(viewModel, "getUiState") ?: return
            val current = invokeNoArg(stateFlow, "getValue") ?: return
            val currentSaveList = invokeNoArg(current, "getSaveList") as? List<*>
            if (currentSaveList == saveList) return
            val hasMore = invokeNoArg(current, "getHasMore") as? Boolean ?: false
            val setList = HomeSaveCardBindingResolver.listWriter(viewModel.javaClass) ?: return
            val previous = publishingSavedHistory.get()
            publishingSavedHistory.set(viewModel)
            try {
                setList.invoke(viewModel, hasMore, saveList)
            } finally {
                if (previous == null) publishingSavedHistory.remove()
                else publishingSavedHistory.set(previous)
            }
        }.onFailure { error ->
            XposedCompat.logW("[$TAG] publish saved history failed: ${error.message}")
        }
    }

    private fun resolveAccountCredentials(cl: ClassLoader): AccountCredentials {
        val accountClass = XposedCompat.findClassOrNull(BaiduHomeCardHookPoints.EXTERNAL_ACCOUNT_UTILS, cl)
            ?: error("AccountUtils unavailable")
        val account = accountClass.getDeclaredConstructor().newInstance()
        fun namedValue(name: String, predicate: (String) -> Boolean): String? {
            val getter = XposedCompat.findMethodOrNull(accountClass, name) ?: return null
            if (Modifier.isStatic(getter.modifiers) || getter.returnType != String::class.java) return null
            return runCatching { getter.invoke(account) as? String }.getOrNull()?.takeIf(predicate)
        }
        val uid = namedValue("getUid") { it.isNotEmpty() && it.all(Char::isDigit) }
            ?: throw SavedHistoryNotReadyException("uid unavailable")
        val bduss = namedValue("getBduss") { it.length >= 32 }
            ?: throw SavedHistoryNotReadyException("bduss unavailable")
        return AccountCredentials(uid, bduss)
    }

    private fun createTransferSavedService(context: Context, cl: ClassLoader): Any {
        XposedCompat.findClassOrNull(BaiduHomeCardHookPoints.TRANSFER_SAVED_SERVICE_KT, cl)
            ?.declaredMethods
            ?.firstOrNull { method ->
                Modifier.isStatic(method.modifiers) &&
                    method.parameterTypes.size == 1 &&
                    Context::class.java.isAssignableFrom(method.parameterTypes[0])
            }
            ?.let { factory ->
                factory.isAccessible = true
                factory.invoke(null, context)?.let { return it }
            }
        val managerClass = XposedCompat.findClassOrNull(BaiduHomeCardHookPoints.TRANSFER_SAVED_MANAGER, cl)
            ?: error("TransferSavedManager unavailable")
        val constructor = managerClass.declaredConstructors.firstOrNull { constructor ->
            constructor.parameterTypes.size == 2 &&
                Context::class.java.isAssignableFrom(constructor.parameterTypes[0])
        }?.apply { isAccessible = true } ?: error("transfer saved constructor unavailable")
        val executorType = constructor.parameterTypes[1]
        val handlableClass = XposedCompat.findClassOrNull(BaiduHomeCardHookPoints.HANDLABLE_MANAGER, cl)
            ?: error("HandlableManager unavailable")
        val executor = handlableClass.declaredMethods.firstNotNullOfOrNull { method ->
            if (!Modifier.isStatic(method.modifiers) || method.parameterTypes.isNotEmpty() ||
                !executorType.isAssignableFrom(method.returnType)
            ) return@firstNotNullOfOrNull null
            method.isAccessible = true
            runCatching { method.invoke(null) }.getOrNull()
        } ?: error("transfer saved executor unavailable")
        return constructor.newInstance(context, executor)
            ?: error("transfer saved service unavailable")
    }

    // endregion

    // region 滚动范围兼容

    private fun hookNativeFeedScrollRange(cl: ClassLoader): Int {
        val needsCompat = isRecentItemLimitCustomized() || isSaveItemLimitCustomized() ||
            isLinkItemLimitCustomized()
        if (!needsCompat) return 0
        val mod = XposedCompat.module ?: return 0
        val compat = HomeFeedScrollCompat.install(cl) ?: return 0
        scrollCompats += compat
        var count = 1
        val feedClass = XposedCompat.findClassOrNull(BaiduHome26HookPoints.HOME26_FEED_FRAGMENT, cl)
            ?: return count
        feedClass.declaredMethods.filter { method ->
            method.returnType == Void.TYPE && (
                (method.name == BaiduHomeCardHookPoints.HIDE_FEED_LIST_METHOD &&
                    method.parameterTypes.size == 2 &&
                    method.parameterTypes[0] == Boolean::class.javaPrimitiveType) ||
                    (method.name == "onViewCreated" &&
                        method.parameterTypes.contentEquals(arrayOf(View::class.java, Bundle::class.java)))
                )
        }.forEach { method ->
            method.isAccessible = true
            mod.hook(method).setId("$TAG:feed:scrollCompat:${method.name}").intercept { chain ->
                if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                val result = chain.proceed()
                val fragmentView = invokeNoArg(chain.thisObject, "getView") as? View
                    ?: return@intercept result
                compat.attach(fragmentView)
                result
            }
            count++
        }
        return count
    }

    // endregion

    // region 工具与状态辅助

    private fun recordSaveCardTarget(card: ViewGroup, saveState: Any? = null, linkState: Any? = null) {
        saveCardTargets.removeAll { it.card.get() == null }
        val target = saveCardTargets.firstOrNull { it.card.get() === card }
            ?: SaveCardTarget(card).also { saveCardTargets += it }
        if (saveState != null) target.lastSaveState = WeakReference(saveState)
        if (linkState != null) target.lastLinkState = WeakReference(linkState)
    }

    private fun saveCardPagerView(card: ViewGroup): Any? {
        val mBinding = invokeNoArg(card, "getMBinding") ?: return null
        return findFieldInHierarchy(mBinding.javaClass) { it.name == "saveCardPagerView" }?.get(mBinding)
    }

    private fun itemHeightPx(view: View): Int {
        val id = view.resources.getIdentifier("home26ai_save_card_item_height", "dimen", view.context.packageName)
        return if (id != 0) view.resources.getDimensionPixelSize(id) else 0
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
        }.onFailure { XposedCompat.logD("[$TAG] setOnLongClickWithCoordinate failed: ${it.message}") }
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
            XposedCompat.logW("[$TAG] inflate $layoutName/$childIdName failed: ${it.message}")
            null
        }
    }

    private fun hideSearchPlaceholderBindingView(fragment: Any?) {
        val binding = fragment?.let {
            runCatching { findFieldInHierarchy(it.javaClass) { f -> f.name == "binding" }?.get(it) }.getOrNull()
        } ?: return
        val hidden = runCatching {
            val field = findFieldInHierarchy(binding.javaClass) { it.name == SEARCH_PLACEHOLDER_BINDING_FIELD }
                ?: return@runCatching false
            collapseView(field.get(binding) as? View)
        }.getOrDefault(false)
        if (!hidden) {
            runCatching {
                val field = findFieldInHierarchy(binding.javaClass) { f ->
                    View::class.java.isAssignableFrom(f.type) && f.type.name.contains(TEXT_FLIPPER_CLASS_TOKEN)
                } ?: return
                collapseView(field.get(binding) as? View)
            }
        }
    }

    private fun fragmentContext(fragment: Any?): Context? {
        if (fragment == null) return null
        return runCatching {
            XposedCompat.findMethodOrNull(fragment.javaClass, "requireContext")?.invoke(fragment) as? Context
                ?: XposedCompat.findMethodOrNull(fragment.javaClass, "getContext")?.invoke(fragment) as? Context
        }.getOrNull()
    }

    private fun createCollapsedFrameLayout(context: Context): FrameLayout = FrameLayout(context).apply {
        visibility = View.GONE
        alpha = 0f
        isEnabled = false
        isClickable = false
        minimumHeight = 0
        setPadding(0, 0, 0, 0)
        layoutParams = ViewGroup.LayoutParams(0, 0)
    }

    private fun collapseView(view: View?): Boolean {
        if (view == null) return false
        var changed = false
        if (view.visibility != View.GONE || view.alpha != 0f || view.isEnabled || view.isClickable) {
            view.animate()?.cancel()
            view.visibility = View.GONE
            view.alpha = 0f
            view.isEnabled = false
            view.isClickable = false
            changed = true
        }
        if (view.minimumHeight != 0) {
            view.minimumHeight = 0
            changed = true
        }
        if (view.paddingLeft != 0 || view.paddingTop != 0 || view.paddingRight != 0 || view.paddingBottom != 0) {
            view.setPadding(0, 0, 0, 0)
            changed = true
        }
        val params = view.layoutParams
        if (params != null) {
            if (params.height != 0) {
                params.height = 0
                changed = true
            }
            if (params is ViewGroup.MarginLayoutParams &&
                (params.leftMargin != 0 || params.topMargin != 0 || params.rightMargin != 0 || params.bottomMargin != 0)
            ) {
                params.setMargins(0, 0, 0, 0)
                changed = true
            }
            if (changed) view.layoutParams = params
        }
        if (changed) {
            view.requestLayout()
            (view.parent as? ViewGroup)?.requestLayout()
        }
        return changed
    }

    private inline fun <reified T : View> findHostView(root: View, idName: String): T? {
        val id = root.resources.getIdentifier(idName, "id", root.context.packageName)
        if (id == 0) return null
        return root.findViewById(id) as? T
    }

    private fun findFieldInHierarchy(clazz: Class<*>, predicate: (Field) -> Boolean): Field? {
        var current: Class<*>? = clazz
        while (current != null) {
            current.declaredFields.firstOrNull(predicate)?.let { field ->
                field.isAccessible = true
                return field
            }
            current = current.superclass
        }
        return null
    }

    private fun invokeNoArg(instance: Any, methodName: String): Any? {
        val method = (instance.javaClass.methods.asSequence() +
            instance.javaClass.declaredMethods.asSequence()).firstOrNull { candidate ->
            candidate.name == methodName && candidate.parameterTypes.isEmpty()
        } ?: return null
        method.isAccessible = true
        return method.invoke(instance)
    }

    private fun hasEnabledOption(): Boolean =
        HookSettings.isHomeCustomizeEnabled && (
            HookSettings.isHomeTopPromotionHidden ||
                HookSettings.isHomeSearchPlaceholderHidden ||
                HookSettings.isHomeToolbarHidden ||
                HookSettings.isHomeTopBarLockEnabled ||
                HookSettings.isHomeMemoriesSectionHidden ||
                HookSettings.isHomeRecentSaveCardHidden ||
                HookSettings.isHomeInspirationSectionHidden ||
                HookSettings.isHomePullUpKukuaiDisabled ||
                HookSettings.isHomePullDownRefreshDisabled ||
                HookSettings.isHomeRecentItemLimitEnabled ||
                HookSettings.isHomeSaveItemLimitEnabled ||
                HookSettings.isHomeLinkItemLimitEnabled
            )

    private fun effectiveSaveLimit(): Int =
        if (isSaveItemLimitCustomized()) HookSettings.homeSaveItemLimit.coerceIn(1, 10) else NATIVE_SAVE_ITEM_LIMIT

    private fun effectiveLinkLimit(): Int =
        if (isLinkItemLimitCustomized()) HookSettings.homeLinkItemLimit.coerceIn(1, 10) else NATIVE_LINK_ITEM_LIMIT

    private fun isTopPromotionHidden(): Boolean =
        HookSettings.isHomeCustomizeEnabled && HookSettings.isHomeTopPromotionHidden

    private fun isSearchPlaceholderHidden(): Boolean =
        HookSettings.isHomeCustomizeEnabled && HookSettings.isHomeSearchPlaceholderHidden

    private fun isHomeToolbarHidden(): Boolean =
        HookSettings.isHomeCustomizeEnabled && HookSettings.isHomeToolbarHidden

    private fun isTopBarLockEnabled(): Boolean =
        HookSettings.isHomeCustomizeEnabled && HookSettings.isHomeTopBarLockEnabled

    private fun isMemoriesSectionHidden(): Boolean =
        HookSettings.isHomeCustomizeEnabled && HookSettings.isHomeMemoriesSectionHidden

    private fun isRecentSaveCardHidden(): Boolean =
        HookSettings.isHomeCustomizeEnabled && HookSettings.isHomeRecentSaveCardHidden

    private fun isInspirationSectionHidden(): Boolean =
        HookSettings.isHomeCustomizeEnabled && HookSettings.isHomeInspirationSectionHidden

    private fun isPullUpKukuaiDisabled(): Boolean =
        HookSettings.isHomeCustomizeEnabled && HookSettings.isHomePullUpKukuaiDisabled

    private fun isPullDownRefreshDisabled(): Boolean =
        HookSettings.isHomeCustomizeEnabled && HookSettings.isHomePullDownRefreshDisabled

    private fun isRecentItemLimitCustomized(): Boolean =
        HookSettings.isHomeCustomizeEnabled && HookSettings.isHomeRecentItemLimitEnabled

    private fun isSaveItemLimitCustomized(): Boolean =
        HookSettings.isHomeCustomizeEnabled && HookSettings.isHomeSaveItemLimitEnabled

    private fun isLinkItemLimitCustomized(): Boolean =
        HookSettings.isHomeCustomizeEnabled && HookSettings.isHomeLinkItemLimitEnabled

    // endregion
}
