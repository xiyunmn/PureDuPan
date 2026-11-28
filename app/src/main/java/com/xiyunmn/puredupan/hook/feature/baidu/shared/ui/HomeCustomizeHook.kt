package com.xiyunmn.puredupan.hook.feature.baidu.shared.ui

import com.xiyunmn.puredupan.hook.runtime.ModuleLifetime
import com.xiyunmn.puredupan.hook.runtime.HotReloadFailures
import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.MessageQueue
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.xiyunmn.puredupan.hook.config.runtime.HookSettings
import com.xiyunmn.puredupan.hook.core.XposedCompat
import com.xiyunmn.puredupan.hook.core.HookState
import com.xiyunmn.puredupan.hook.feature.baidu.shared.runtime.BaiduFeatureRuntime
import com.xiyunmn.puredupan.hook.symbols.baidu.shared.BaiduHomeCardHookPoints
import java.lang.reflect.Field
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import java.lang.reflect.Proxy
import java.lang.ref.WeakReference
import java.util.ArrayList
import java.util.Collections
import java.util.WeakHashMap
import org.xmlpull.v1.XmlPullParser

/** 按首页定制设置处理顶部控件、内容板块及列表布局。 */
object HomeCustomizeHook {
    private const val SET_SEARCH_TEXT_METHOD = "setSearchText"
    private const val SEARCH_PLACEHOLDER_BINDING_FIELD = "titleBarSearchPlaceHolderText"
    private const val TEXT_FLIPPER_CLASS_TOKEN = "TextFlipper"
    private const val HOME25_TOP_CONTAINER_ID = "home25ai_v1"
    private const val HOME25_CONTENT_ID = "home25ai_content"
    private const val HOME25_SEARCHBOX_CONTENT_ID = "searchbox_content"
    private const val EXPECT_KT_CLASS = "com.mars.united.core.architecture.ExpectKt"
    private const val EXPECT_SUCCESS_METHOD = "success"
    private const val NATIVE_RECENT_ITEM_LIMIT = 3

    private val hookState = HookState()
    private val recentItemLimitHookState = HookState()
    private val recentScrollRangeHookState = HookState()
    private val topPromotionRequestHooks = mutableSetOf<Method>()
    private val recentLimitForCall = ThreadLocal<List<*>?>()
    private var recentMethodSets = emptyList<HomeRecentItemLimitDexKitResolver.ResolvedMethods>()
    private val recentSources = WeakHashMap<Any, ArrayList<Any?>>()
    private val verticalSaveGroups = Collections.synchronizedMap(WeakHashMap<ViewGroup, Boolean>())
    private val verticalSaveHeightGuards = Collections.synchronizedMap(WeakHashMap<View, View.OnLayoutChangeListener>())
    private val subscriptionItemsForCall = ThreadLocal<Pair<Class<*>, List<*>>?>()
    private val publishingSavedHistory = ThreadLocal<Any?>()
    private val savedRowBinders = mutableMapOf<Class<*>, Method?>()
    private val subscriptionRowBinders = mutableMapOf<Class<*>, Pair<Method, Method>?>()
    private val saveTabListenerFields = mutableMapOf<Class<*>, Field?>()
    private val saveTabSelectionHooks = mutableSetOf<Method>()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val idleHandlers = mutableSetOf<MessageQueue.IdleHandler>()
    private val scrollCompats = mutableListOf<HomeFeedScrollCompat>()
    private val wrappers = WeakHashMap<VerticalSaveRows, Boolean>()
    private val originalRowTags = WeakHashMap<View, Any?>()
    private val originalHeights = WeakHashMap<View, Int>()
    private val observers = mutableMapOf<Any, Pair<Any, Method>>()
    private const val FEED_ROOT_TARGET = "home:feed-root"
    private const val SAVE_CARD_TARGET = "home:save-card"
    private const val RECENT_METHODS_TARGET = "home:recent-methods-v1"
    private const val RECENT_STATE_TARGET = "home:recent-state-v1"
    private class SaveCardTarget(card: ViewGroup) {
        val card = WeakReference(card)
        var state: WeakReference<Any>? = null
    }
    private val saveCardTargets = mutableListOf<SaveCardTarget>()

    /** 只交接宿主视图和状态，包装容器由新代重新创建。 */
    fun exportState(): ArrayList<Array<Any?>> = arrayListOf<Array<Any?>>().also { targets ->
        scrollCompats.flatMap { it.exportRoots() }.distinct().forEach { root ->
            targets += arrayOf<Any?>(FEED_ROOT_TARGET, root)
        }
        saveCardTargets.forEach { target ->
            target.card.get()?.let { card ->
                targets += arrayOf<Any?>(SAVE_CARD_TARGET, card, target.state?.get())
            }
        }
        recentMethodSets.forEach { methods ->
            targets += arrayOf<Any?>(RECENT_METHODS_TARGET, methods.source, methods.cacheWriter, methods.stateWriter)
        }
        synchronized(recentSources) {
            recentSources.forEach { (model, source) ->
                targets += arrayOf<Any?>(RECENT_STATE_TARGET, WeakReference(model), ArrayList(source))
            }
        }
    }

    fun prepareState(targets: List<Array<Any?>>, cl: ClassLoader) {
        recentMethodSets = targets.mapNotNull { target ->
            if (target.firstOrNull() != RECENT_METHODS_TARGET) return@mapNotNull null
            val source = target.getOrNull(1) as? Method ?: return@mapNotNull null
            val cacheWriter = target.getOrNull(2) as? Method ?: return@mapNotNull null
            val stateWriter = target.getOrNull(3) as? Method ?: return@mapNotNull null
            HomeRecentItemLimitDexKitResolver.fromReloadedMethods(source, cacheWriter, stateWriter, cl)
        }
    }

    fun restoreState(targets: List<Array<Any?>>, cl: ClassLoader) {
        if (ModuleLifetime.isRetiring) return
        val mod = XposedCompat.module ?: return
        for (target in targets) {
            when (target.firstOrNull()) {
                RECENT_STATE_TARGET -> {
                    val model = (target.getOrNull(1) as? WeakReference<*>)?.get() ?: continue
                    val source = target.getOrNull(2) as? List<*> ?: continue
                    synchronized(recentSources) { recentSources[model] = ArrayList(source) }
                    if (!isRecentItemLimitCustomized() || HookSettings.isHomeRecentSectionHidden) continue
                    val methods = recentMethodSets.firstOrNull { it.source.declaringClass.isInstance(model) } ?: continue
                    rewriteRecentItems(model, methods, source.take(HookSettings.homeRecentItemLimit))
                }
                FEED_ROOT_TARGET -> {
                    val root = target.getOrNull(1) as? View ?: continue
                    scrollCompats.forEach { it.attach(root) }
                }
                SAVE_CARD_TARGET -> {
                    if (!isSaveCardVerticalLayoutEnabled() || HookSettings.isHomeSaveSectionHidden) continue
                    val card = target.getOrNull(1) as? ViewGroup ?: continue
                    val cardClass = XposedCompat.findClassOrNull(card.javaClass.name, cl) ?: continue
                    applySaveCardVerticalLayout(card, target.getOrNull(2))
                    prepareVerticalSaveRows(card)
                    hookSaveCardTabSelection(mod, card, cardClass)
                }
            }
        }
    }

    internal fun disposeForReload(failures: HotReloadFailures) {
        mainHandler.removeCallbacksAndMessages(null)
        synchronized(idleHandlers) {
            idleHandlers.toList().forEach { handler ->
                failures.run("home: remove idle handler") { Looper.getMainLooper().queue.removeIdleHandler(handler) }
            }
            idleHandlers.clear()
        }
        observers.toMap().forEach { (observer, owner) ->
            failures.run("home: remove observer ${owner.second.declaringClass.name}") {
                owner.second.invoke(owner.first, observer)
                observers.remove(observer)
            }
        }
        verticalSaveHeightGuards.toMap().forEach { (view, listener) ->
            failures.run("home: height listener") { view.removeOnLayoutChangeListener(listener) }
        }
        verticalSaveHeightGuards.clear()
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
        scrollCompats.forEach { compat -> failures.run("home: feed scroll") { compat.disposeForReload() } }
        scrollCompats.clear()
        verticalSaveGroups.clear()
        saveHistorySessions.clear()
        saveCardTargets.clear()
        recentLimitForCall.remove()
        synchronized(recentSources) { recentSources.clear() }
        recentMethodSets = emptyList()
        subscriptionItemsForCall.remove()
        publishingSavedHistory.remove()
    }

    private val saveHistorySessions =
        Collections.synchronizedMap(WeakHashMap<Any, SavedHistorySession>())

    private class SavedHistorySession(val uid: String, val itemClass: Class<*>) {
        var request = SavedHistoryRetryState()
        var items: List<Any>? = HomeSavedHistoryCache.readMemory(uid, itemClass)
        var diskLoadStarted = items != null
        var nativeItems: List<Any> = emptyList()
        var nativeRevision = 0
        var needsSnapshot = false
        var lastRefreshAtMs = 0L
    }

    internal fun hook(cl: ClassLoader) {
        if (!hasEnabledOption()) {
            XposedCompat.log("[HomeCustomizeHook] skipped: config disabled")
            return
        }
        val independentHookCount = hookRecentCardItemLimit(cl) + hookRecentScrollRange(cl) +
            HomeRecommendSectionHideHook.hook(cl) + hookTopPromotionRequests(cl)
        if (!hookState.markInstalled()) return

        try {
            var installedCount = independentHookCount
            installedCount += hookTopBannerView(cl)
            installedCount += hookHomeSearchPlaceholderText(cl)
            installedCount += hookSearchWordsSource(cl)
            installedCount += hookHomeToolbarRenderEntry(cl)
            installedCount += hookHomeToolbarRootLayout(cl)
            installedCount += hookSearchboxAigcAnimation(cl)
            installedCount += hookRecentCardDataUseCase(cl)
            installedCount += hookSaveCardViewModel(cl)
            installedCount += hookSaveCardVerticalLayout(cl)
            installedCount += hookNativeFeedScrollRange(cl)
            installedCount += hookHomeStoryCardRenderEntry(cl)
            installedCount += hookHomeHeaderCardRenderEntries(cl)
            installedCount += hookStartupHomeBannerPreload(cl)

            if (installedCount == 0) {
                XposedCompat.log("[HomeCustomizeHook] no hooks installed")
                hookState.reset()
                return
            }
            XposedCompat.log("[HomeCustomizeHook] hooks INSTALLED: count=$installedCount")
        } catch (e: Exception) {
            hookState.reset()
            XposedCompat.log("[HomeCustomizeHook] FAILED: ${e.message}")
            XposedCompat.log(e)
        }
    }

    private fun hookTopPromotionRequests(cl: ClassLoader): Int {
        if (!isTopPromotionHidden()) return 0
        val mod = XposedCompat.module ?: return 0
        return runCatching {
            val resolved = HomeTopPromotionBindingsResolver.resolve(cl)
            if (resolved.isEmpty()) {
                XposedCompat.log("[HomeCustomizeHook] top promotion request bindings NOT FOUND")
                return 0
            }
            var count = 0
            for (bindings in resolved) {
                for (method in bindings.requests) {
                    if (method in topPromotionRequestHooks) continue
                    mod.hook(method).setId("HomeCustomizeHook:hookTopPromotionRequests:method").intercept { chain ->
                        if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                        if (isTopPromotionHidden()) {
                            // 发送一次空值，让宿主合并为空列表并结束加载。
                            // 每次创建独立 LiveData，避免重复绑定同一数据源。
                            bindings.emptySource.newInstance(*arrayOfNulls<Any>(1))
                        } else {
                            chain.proceed()
                        }
                    }
                    topPromotionRequestHooks += method
                    count += 1
                }
            }
            if (count > 0) XposedCompat.log("[HomeCustomizeHook] top promotion requests blocked: $count")
            count
        }.getOrElse {
            XposedCompat.log("[HomeCustomizeHook] top promotion request hooks FAILED: ${it.message}")
            0
        }
    }

    private fun hookTopBannerView(cl: ClassLoader): Int {
        if (!isTopPromotionHidden()) return 0
        val mod = XposedCompat.module ?: return 0
        val searchboxFragmentClassName = homeCustomizeHookPoints().searchboxFragmentClassName
        if (searchboxFragmentClassName == null) {
            XposedCompat.log("[HomeCustomizeHook] HomeSearchboxFragment host capability missing")
            return 0
        }
        val clazz = XposedCompat.findClassOrNull(
            searchboxFragmentClassName,
            cl,
        ) ?: run {
            XposedCompat.log("[HomeCustomizeHook] HomeSearchboxFragment class NOT FOUND")
            return 0
        }
        val method = XposedCompat.findMethodOrNull(clazz, "initBanner")
            ?: run {
                XposedCompat.log("[HomeCustomizeHook] initBanner NOT FOUND")
                return 0
            }
        mod.hook(method).setId("HomeCustomizeHook:hookTopBannerView:method").intercept { chain ->
            if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
            if (isTopPromotionHidden()) {
                XposedCompat.logD("[HomeCustomizeHook] HomeSearchboxFragment.initBanner blocked")
                null
            } else {
                chain.proceed()
            }
        }
        return 1
    }

    private fun hookHomeSearchPlaceholderText(cl: ClassLoader): Int {
        if (!isSearchPlaceholderHidden()) return 0
        val mod = XposedCompat.module ?: return 0
        val points = homeCustomizeHookPoints()
        val fragmentClasses = (
            points.searchTextFragmentClassNames.ifEmpty {
                listOfNotNull(points.searchboxFragmentClassName)
            }
            ).distinct()
        if (fragmentClasses.isEmpty()) {
            XposedCompat.log("[HomeCustomizeHook] search text fragment host capabilities missing")
            return 0
        }

        var count = 0
        fragmentClasses.forEach { className ->
            val clazz = XposedCompat.findClassOrNull(className, cl) ?: run {
                XposedCompat.logD("[HomeCustomizeHook] $className not found for search placeholder hook")
                return@forEach
            }
            val method = findSearchTextMethod(clazz) ?: run {
                XposedCompat.logD("[HomeCustomizeHook] $className.$SET_SEARCH_TEXT_METHOD not found")
                return@forEach
            }
            mod.hook(method).setId("HomeCustomizeHook:hookHomeSearchPlaceholderText:method").intercept { chain ->
                if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                if (isSearchPlaceholderHidden()) {
                    // 阻止 TextFlipper 写入提示词和右侧图标。
                    // 布局中的默认提示词在 onViewCreated 中统一隐藏。
                    null
                } else {
                    chain.proceed()
                }
            }
            count += 1

            val onViewCreated = XposedCompat.findMethodOrNull(
                clazz,
                "onViewCreated",
                View::class.java,
                Bundle::class.java,
            )
            if (onViewCreated != null) {
                mod.hook(onViewCreated).setId("HomeCustomizeHook:hookHomeSearchPlaceholderText:onViewCreated").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    val result = chain.proceed()
                    if (isSearchPlaceholderHidden() && hideSearchPlaceholderBindingView(chain.thisObject)) {
                        XposedCompat.logD(
                            "[HomeCustomizeHook] $className.onViewCreated placeholder collapsed",
                        )
                    }
                    result
                }
                count += 1
            }
        }
        return count
    }

    private fun hookSearchWordsSource(cl: ClassLoader): Int {
        if (!isSearchPlaceholderHidden()) return 0
        val mod = XposedCompat.module ?: return 0
        val method = HomeSearchWordsResolver.resolve(cl) ?: run {
            XposedCompat.logD("[HomeCustomizeHook] search words source unavailable; text interception retained")
            return 0
        }
        mod.hook(method).setId("HomeCustomizeHook:hookSearchWordsSource:method").intercept { chain ->
            if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
            // 隐藏提示词时不注册轮播观察者，也不发起推荐词请求。
            if (isSearchPlaceholderHidden()) null else chain.proceed()
        }
        XposedCompat.log("[HomeCustomizeHook] search words source installed: ${method.declaringClass.name}.${method.name}")
        return 1
    }

    private fun hookHomeToolbarRenderEntry(cl: ClassLoader): Int {
        if (!isHomeToolbarHidden()) return 0
        val mod = XposedCompat.module ?: return 0
        val toolbarFragmentClasses = homeCustomizeHookPoints().toolbarFragmentClassNames.distinct()
        if (toolbarFragmentClasses.isEmpty()) {
            XposedCompat.log("[HomeCustomizeHook] home toolbar fragment host capabilities missing")
            return 0
        }

        var count = 0
        toolbarFragmentClasses.forEach { className ->
            val clazz = XposedCompat.findClassOrNull(className, cl) ?: run {
                XposedCompat.logD("[HomeCustomizeHook] $className not found for toolbar render hook")
                return@forEach
            }

            val onCreateView = XposedCompat.findMethodOrNull(
                clazz,
                "onCreateView",
                LayoutInflater::class.java,
                ViewGroup::class.java,
                Bundle::class.java,
            )
            if (onCreateView != null) {
                mod.hook(onCreateView).setId("HomeCustomizeHook:hookHomeToolbarRenderEntry:onCreateView").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    val result = chain.proceed()
                    if (isHomeToolbarHidden()) {
                        collapseView(result as? View)
                        XposedCompat.logD("[HomeCustomizeHook] $className.onCreateView result collapsed")
                    }
                    result
                }
                count += 1
            } else {
                XposedCompat.logD("[HomeCustomizeHook] $className.onCreateView not found for toolbar render hook")
            }

            val onViewCreated = XposedCompat.findMethodOrNull(
                clazz,
                "onViewCreated",
                View::class.java,
                Bundle::class.java,
            )
            if (onViewCreated != null) {
                mod.hook(onViewCreated).setId("HomeCustomizeHook:hookHomeToolbarRenderEntry:onViewCreated").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    val result = chain.proceed()
                    if (isHomeToolbarHidden()) {
                        collapseView(chain.args.firstOrNull() as? View)
                        XposedCompat.logD("[HomeCustomizeHook] $className.onViewCreated root collapsed")
                    }
                    result
                }
                count += 1
            } else {
                XposedCompat.logD("[HomeCustomizeHook] $className.onViewCreated not found for toolbar render hook")
            }

        }
        return count
    }

    private fun hookHomeToolbarRootLayout(cl: ClassLoader): Int {
        if (!isHomeToolbarHidden()) return 0
        val mod = XposedCompat.module ?: return 0
        val rootFragmentClasses = homeCustomizeHookPoints().homeRootFragmentClassNames.distinct()
        if (rootFragmentClasses.isEmpty()) {
            XposedCompat.log("[HomeCustomizeHook] home root fragment host capabilities missing")
            return 0
        }

        var count = 0
        rootFragmentClasses.forEach { className ->
            val clazz = XposedCompat.findClassOrNull(className, cl) ?: run {
                XposedCompat.logD("[HomeCustomizeHook] $className not found for toolbar root layout hook")
                return@forEach
            }

            val onCreateView = XposedCompat.findMethodOrNull(
                clazz,
                "onCreateView",
                LayoutInflater::class.java,
                ViewGroup::class.java,
                Bundle::class.java,
            )
            if (onCreateView != null) {
                mod.hook(onCreateView).setId("HomeCustomizeHook:hookHomeToolbarRootLayout:onCreateView").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    val result = chain.proceed()
                    adjustHomeToolbarRootLayout(result as? View)
                    result
                }
                count += 1
            } else {
                XposedCompat.logD("[HomeCustomizeHook] $className.onCreateView not found for toolbar root layout hook")
            }

            val onViewCreated = XposedCompat.findMethodOrNull(
                clazz,
                "onViewCreated",
                View::class.java,
                Bundle::class.java,
            )
            if (onViewCreated != null) {
                mod.hook(onViewCreated).setId("HomeCustomizeHook:hookHomeToolbarRootLayout:onViewCreated").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    val result = chain.proceed()
                    adjustHomeToolbarRootLayout(chain.args.firstOrNull() as? View)
                    result
                }
                count += 1
            } else {
                XposedCompat.logD("[HomeCustomizeHook] $className.onViewCreated not found for toolbar root layout hook")
            }
        }
        return count
    }

    private fun findSearchTextMethod(clazz: Class<*>): Method? {
        val methods = clazz.declaredMethods.filter { method ->
            method.name == SET_SEARCH_TEXT_METHOD &&
                method.returnType == Void.TYPE &&
                method.parameterTypes.size == 1
        }
        return (
            methods.firstOrNull { method -> isSearchWordType(method.parameterTypes[0]) }
                ?: methods.singleOrNull()
            )?.apply { isAccessible = true }
    }

    private fun isSearchWordType(type: Class<*>): Boolean {
        val typeName = type.name
        return typeName.contains("FHHomeTitleViewModel\$SearchWord") ||
            (
                typeName.endsWith("\$SearchWord") &&
                    typeName.contains("FHHomeTitleViewModel")
                )
    }

    private fun createCollapsedView(inflaterArg: Any?, containerArg: Any?): View? {
        val context = (inflaterArg as? LayoutInflater)?.context
            ?: (containerArg as? View)?.context
            ?: return null
        return createCollapsedFrameLayout(context)
    }

    private fun createCollapsedFrameLayout(context: Context): FrameLayout {
        return FrameLayout(context).apply {
            visibility = View.GONE
            alpha = 0f
            isEnabled = false
            isClickable = false
            minimumHeight = 0
            setPadding(0, 0, 0, 0)
            layoutParams = ViewGroup.LayoutParams(0, 0)
        }
    }

    private fun hookSearchboxAigcAnimation(cl: ClassLoader): Int {
        if (!HookSettings.isHomeSearchAigcIconHidden) return 0
        val mod = XposedCompat.module ?: return 0
        var count = 0
        val searchboxFragmentClassName = homeCustomizeHookPoints().searchboxFragmentClassName
        if (searchboxFragmentClassName == null) {
            XposedCompat.log("[HomeCustomizeHook] HomeSearchboxFragment host capability missing for AIGC animation")
            return 0
        }
        val clazz = XposedCompat.findClassOrNull(
            searchboxFragmentClassName,
            cl,
        ) ?: run {
            XposedCompat.log("[HomeCustomizeHook] HomeSearchboxFragment class NOT FOUND for AIGC animation")
            return 0
        }
        val method = XposedCompat.findMethodOrNull(clazz, "startSearchBoxAnim")
            ?: run {
                XposedCompat.logD("[HomeCustomizeHook] startSearchBoxAnim not found")
                return 0
            }
        mod.hook(method).setId("HomeCustomizeHook:hookSearchboxAigcAnimation:method").intercept { chain ->
            if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
            if (!HookSettings.isHomeCustomizeEnabled || !HookSettings.isHomeSearchAigcIconHidden) {
                chain.proceed()
            } else {
                // 拦截动画入口，阻止视频加载及边框、图标动画。
                // 布局中的默认 AIGC 图标在 onViewCreated 中隐藏。
                XposedCompat.logD("[HomeCustomizeHook] HomeSearchboxFragment.startSearchBoxAnim blocked")
                getBindingObject(chain.thisObject)
            }
        }
        count += 1

        val onViewCreated = XposedCompat.findMethodOrNull(
            clazz,
            "onViewCreated",
            View::class.java,
            Bundle::class.java,
        )
        if (onViewCreated != null) {
            mod.hook(onViewCreated).setId("HomeCustomizeHook:hookSearchboxAigcAnimation:onViewCreated").intercept { chain ->
                if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                val result = chain.proceed()
                if (HookSettings.isHomeCustomizeEnabled && HookSettings.isHomeSearchAigcIconHidden) {
                    hideSearchboxAigcBindingViews(chain.thisObject)
                    XposedCompat.logD(
                        "[HomeCustomizeHook] HomeSearchboxFragment.onViewCreated aigc views collapsed",
                    )
                }
                result
            }
            count += 1
        }
        return count
    }

    private fun hookRecentCardDataUseCase(cl: ClassLoader): Int {
        if (!HookSettings.isHomeRecentSectionHidden) return 0
        val mod = XposedCompat.module ?: return 0
        val classNames = homeCustomizeHookPoints().recentCardDataUseCaseClassNames.distinct()
        if (classNames.isEmpty()) {
            XposedCompat.log("[HomeCustomizeHook] recent card data use case host capability missing")
            return 0
        }
        val successMethod = XposedCompat.findClassOrNull(EXPECT_KT_CLASS, cl)
            ?.let { XposedCompat.findMethodOrNull(it, EXPECT_SUCCESS_METHOD, Any::class.java) }
            ?: run {
                XposedCompat.log("[HomeCustomizeHook] ExpectKt.success(Object) NOT FOUND")
                return 0
            }

        var count = 0
        classNames.forEach { className ->
            val clazz = XposedCompat.findClassOrNull(className, cl) ?: run {
                XposedCompat.logD("[HomeCustomizeHook] $className not found for recent data hook")
                return@forEach
            }
            val methods = clazz.declaredMethods.filter(::isRecentCardDataUseCaseInvokeMethod)
            if (methods.isEmpty()) {
                XposedCompat.logD("[HomeCustomizeHook] recent data invoke not found: $className")
                return@forEach
            }
            methods.forEach { method ->
                method.isAccessible = true
                mod.hook(method).setId("HomeCustomizeHook:hookRecentCardDataUseCase:method").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    if (HookSettings.isHomeCustomizeEnabled && HookSettings.isHomeRecentSectionHidden) {
                        XposedCompat.logD("[HomeCustomizeHook] recent card data blocked: ${clazz.name}.${method.name}")
                        successMethod.invoke(null, emptyList<Any>())
                    } else {
                        chain.proceed()
                    }
                }
            }
            count += methods.size
        }
        if (count == 0) {
            XposedCompat.log("[HomeCustomizeHook] recent card data use case invoke method NOT FOUND")
        }
        return count
    }

    private fun isRecentCardDataUseCaseInvokeMethod(method: Method): Boolean {
        return method.returnType == Any::class.java &&
            method.parameterTypes.size == 2 &&
            ArrayList::class.java.isAssignableFrom(method.parameterTypes[0]) &&
            method.parameterTypes[1].name == "kotlin.coroutines.Continuation"
    }

    private fun hookSaveCardViewModel(cl: ClassLoader): Int {
        if (!HookSettings.isHomeSaveSectionHidden) return 0
        val mod = XposedCompat.module ?: return 0
        val points = homeCustomizeHookPoints()
        val classNames = points.saveCardViewModelClassNames.distinct()
        if (classNames.isEmpty()) {
            XposedCompat.log("[HomeCustomizeHook] save card view model host capability missing")
            return 0
        }

        var count = 0
        classNames.forEach { className ->
            val clazz = XposedCompat.findClassOrNull(className, cl) ?: run {
                XposedCompat.logD("[HomeCustomizeHook] $className not found for save card hook")
                return@forEach
            }
            val hookedMethods = mutableSetOf<Method>()
            count += hookSaveCardViewModelMethods(
                mod = mod,
                clazz = clazz,
                methodNames = points.saveCardNoArgBlockedMethodNames,
                label = "save card no-arg data method",
                hookedMethods = hookedMethods,
                matcher = ::isSaveCardNoArgVoidMethod,
            )
            count += hookSaveCardViewModelMethods(
                mod = mod,
                clazz = clazz,
                methodNames = listOfNotNull(HomeSaveCardBindingResolver.listWriter(clazz)?.name),
                label = "save card set list method",
                hookedMethods = hookedMethods,
                matcher = ::isSaveCardSetListMethod,
            )
            count += hookSaveCardViewModelMethods(
                mod = mod,
                clazz = clazz,
                methodNames = listOfNotNull(
                    clazz.declaredMethods.singleOrNull(::isSaveCardSetRecommendMethod)?.name,
                ),
                label = "save card recommend method",
                hookedMethods = hookedMethods,
                matcher = ::isSaveCardSetRecommendMethod,
            )
            count += hookSaveCardViewModelMethods(
                mod = mod,
                clazz = clazz,
                methodNames = points.saveCardRedPotMethodNames,
                label = "save card red pot method",
                hookedMethods = hookedMethods,
                matcher = ::isSaveCardRedPotMethod,
            )
        }
        if (count == 0) {
            XposedCompat.log("[HomeCustomizeHook] save card view model methods NOT FOUND")
        }
        return count
    }

    private fun hookSaveCardViewModelMethods(
        mod: io.github.libxposed.api.XposedModule,
        clazz: Class<*>,
        methodNames: List<String>,
        label: String,
        hookedMethods: MutableSet<Method>,
        matcher: (Method) -> Boolean,
    ): Int {
        var count = 0
        methodNames.forEach { methodName ->
            val methods = clazz.declaredMethods.filter { method ->
                method.name == methodName && matcher(method)
            }
            if (methods.isEmpty()) {
                XposedCompat.logD("[HomeCustomizeHook] $label not found: ${clazz.name}.$methodName")
                return@forEach
            }
            methods.forEach { method ->
                if (!hookedMethods.add(method)) return@forEach
                method.isAccessible = true
                mod.hook(method).setId("HomeCustomizeHook:hookSaveCardViewModelMethods:method").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    if (HookSettings.isHomeCustomizeEnabled && HookSettings.isHomeSaveSectionHidden) {
                        XposedCompat.logD("[HomeCustomizeHook] $label blocked: ${clazz.name}.${method.name}")
                        null
                    } else {
                        chain.proceed()
                    }
                }
                count += 1
            }
        }
        return count
    }

    private fun isSaveCardNoArgVoidMethod(method: Method): Boolean {
        return method.returnType == Void.TYPE && method.parameterTypes.isEmpty()
    }

    private fun isSaveCardSetListMethod(method: Method): Boolean {
        return method.returnType == Void.TYPE &&
            method.parameterTypes.size == 2 &&
            method.parameterTypes[0] == Boolean::class.javaPrimitiveType &&
            java.util.List::class.java.isAssignableFrom(method.parameterTypes[1])
    }

    private fun isSaveCardSetRecommendMethod(method: Method): Boolean {
        return method.returnType == Void.TYPE &&
            method.parameterTypes.size == 2 &&
            method.parameterTypes[0] == Boolean::class.javaPrimitiveType &&
            method.parameterTypes[1].name.endsWith(".SaveCardState")
    }

    private fun isSaveCardRedPotMethod(method: Method): Boolean {
        return method.returnType == Void.TYPE &&
            method.parameterTypes.size == 1 &&
            method.parameterTypes[0] == Boolean::class.javaPrimitiveType
    }

    private fun hookRecentCardItemLimit(cl: ClassLoader): Int {
        if (!isRecentItemLimitCustomized() || HookSettings.isHomeRecentSectionHidden) return 0
        val mod = XposedCompat.module ?: return 0
        val methodSets = recentMethodSets.ifEmpty { HomeRecentItemLimitDexKitResolver.resolve(cl) }
        if (methodSets.isEmpty()) {
            XposedCompat.logD("[HomeCustomizeHook] recent item limit methods not resolved")
            return 0
        }
        if (!recentItemLimitHookState.markInstalled()) return 0

        return try {
            methodSets.forEach { methods ->
                mod.hook(methods.source).setId("HomeCustomizeHook:hookRecentCardItemLimit:methods-source").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    val source = chain.args.firstOrNull() as? List<*>
                    chain.thisObject?.let { model ->
                        synchronized(recentSources) {
                            if (source == null) recentSources.remove(model)
                            else recentSources[model] = ArrayList(source)
                        }
                    }
                    if (!isRecentItemLimitCustomized() || HookSettings.isHomeRecentSectionHidden) {
                        return@intercept chain.proceed()
                    }
                    val limited = source?.take(HookSettings.homeRecentItemLimit)
                    recentLimitForCall.set(limited)
                    XposedCompat.logD {
                        "[HomeCustomizeHook] recent source: ${methods.source.declaringClass.name}, " +
                            "source=${source?.size}, limited=${limited?.size}"
                    }
                    try {
                        val result = chain.proceed()
                        if (limited != null) {
                            rewriteRecentItems(chain.thisObject, methods, limited)
                            XposedCompat.logD {
                                "[HomeCustomizeHook] recent final rewrite: " +
                                    "${methods.source.declaringClass.name}, size=${limited.size}"
                            }
                        }
                        result
                    } finally {
                        recentLimitForCall.remove()
                    }
                }
                listOf(methods.cacheWriter, methods.stateWriter).forEach { method ->
                    mod.hook(method).setId("HomeCustomizeHook:hookRecentCardItemLimit:method").intercept { chain ->
                        if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                        val limited = recentLimitForCall.get()
                        val rewrittenArgs = if (
                            limited != null &&
                            isRecentItemLimitCustomized() &&
                            !HookSettings.isHomeRecentSectionHidden
                        ) {
                            val args = chain.args.toTypedArray()
                            args[0] = limited
                            args
                        } else {
                            null
                        }
                        XposedCompat.logD {
                            "[HomeCustomizeHook] recent writer: " +
                                "${method.declaringClass.name}.${method.name}, " +
                                "input=${(chain.args.firstOrNull() as? List<*>)?.size}, " +
                                "activeLimit=${limited?.size}"
                        }
                        if (rewrittenArgs != null) chain.proceed(rewrittenArgs) else chain.proceed()
                    }
                }
            }
            recentMethodSets = methodSets
            XposedCompat.log(
                "[HomeCustomizeHook] recent item limit hooks installed: " +
                    "${methodSets.joinToString { it.source.declaringClass.name }}, " +
                    "limit=${HookSettings.homeRecentItemLimit}",
            )
            methodSets.size * 3
        } catch (t: Throwable) {
            recentItemLimitHookState.reset()
            XposedCompat.logW("[HomeCustomizeHook] recent item limit hook failed: ${t.message}")
            0
        }
    }

    private fun rewriteRecentItems(
        model: Any?,
        methods: HomeRecentItemLimitDexKitResolver.ResolvedMethods,
        items: List<*>,
    ) {
        runCatching { methods.cacheWriter.invoke(model, items) }.onFailure { error ->
            XposedCompat.logW("[HomeCustomizeHook] recent cache rewrite failed: ${error.message}")
        }
        runCatching { methods.stateWriter.invoke(model, items) }.onFailure { error ->
            XposedCompat.logW("[HomeCustomizeHook] recent state rewrite failed: ${error.message}")
        }
    }

    private fun hookRecentScrollRange(cl: ClassLoader): Int {
        if (!isRecentScrollRangeAdjustmentEnabled()) return 0
        if (!homeCustomizeHookPoints().supportsRecentScrollRangeAdjustment) return 0
        val mod = XposedCompat.module ?: return 0
        val methods = HomeRecentScrollRangeResolver.resolve(cl) ?: run {
            XposedCompat.logD("[HomeCustomizeHook] recent scroll range methods not resolved")
            return 0
        }
        if (!recentScrollRangeHookState.markInstalled()) return 0

        return try {
            mod.hook(methods.callback).setId("HomeCustomizeHook:hookRecentScrollRange:methods-callback").intercept { chain ->
                if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                if (!isRecentScrollRangeAdjustmentEnabled()) {
                    return@intercept chain.proceed()
                }
                val fragment = chain.args.getOrNull(0) ?: return@intercept chain.proceed()
                val height = chain.args.getOrNull(2) as? Int ?: return@intercept chain.proceed()
                runCatching {
                    methods.updateSize.invoke(fragment, height)
                    XposedCompat.logD(
                        "[HomeCustomizeHook] recent scroll range updated: topHeight=$height",
                    )
                    Unit
                }.getOrElse { error ->
                    XposedCompat.logW(
                        "[HomeCustomizeHook] recent scroll range update failed: ${error.message}",
                    )
                    chain.proceed()
                }
            }
            XposedCompat.log(
                "[HomeCustomizeHook] recent scroll range hook installed: " +
                    "${methods.callback.declaringClass.name}.${methods.callback.name}",
            )
            1
        } catch (t: Throwable) {
            recentScrollRangeHookState.reset()
            XposedCompat.logW("[HomeCustomizeHook] recent scroll range hook failed: ${t.message}")
            0
        }
    }

    private fun hookSaveCardVerticalLayout(cl: ClassLoader): Int {
        if (!isSaveCardVerticalLayoutEnabled() || HookSettings.isHomeSaveSectionHidden) return 0
        val mod = XposedCompat.module ?: return 0
        var count = 0
        val groupClasses = linkedSetOf<String>()
        val points = homeCustomizeHookPoints()

        points.saveCardViewClassNames.distinct().forEach { className ->
            val clazz = XposedCompat.findClassOrNull(className, cl) ?: return@forEach
            val initView = clazz.declaredMethods.firstOrNull { method ->
                method.name == "initView" &&
                    method.returnType == Void.TYPE &&
                    method.parameterTypes.isEmpty()
            }?.apply { isAccessible = true } ?: return@forEach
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
            // 构造器会执行视图和观察者初始化，完成后再次应用纵向布局。
            // 此入口补充可能被优化的私有 initView 调用。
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
            groupClasses += className.replace(
                ".ui.view.fragment.NewHomeSaveCardView",
                ".ui.view.view.HorizontalScrollViewGroup",
            )
            count++
        }

        count += hookSaveCardUpdateObservers(
            mod = mod,
            cl = cl,
            viewModelClassNames = points.saveCardViewModelClassNames,
        )
        count += hookSavedHistoryLoading(mod, cl, points.saveCardViewModelClassNames)

        groupClasses.forEach { className ->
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
        if (count > 0) {
            XposedCompat.log("[HomeCustomizeHook] save card vertical layout hooks installed: count=$count")
        }
        return count
    }

    private fun hookSaveCardStateRendering(
        mod: io.github.libxposed.api.XposedModule,
        cl: ClassLoader,
        cardClass: Class<*>,
    ): Int {
        // 在同一次状态回调中绑定原生行和扩展行，兼容 emit 方法名混淆。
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
        // collector 定位失败时使用已验证的状态渲染入口。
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
        mod: io.github.libxposed.api.XposedModule,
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
            // TabLayout 逆序通知监听器，需在宿主回调后恢复高度。
            // 匹配卡片实际注册的回调，避免长期持有视图。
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
            XposedCompat.logW("[HomeCustomizeHook] save tab callback hook failed: ${it.message}")
        }
    }

    private fun hookNativeFeedScrollRange(cl: ClassLoader): Int {
        val saveEnabled = isSaveCardVerticalLayoutEnabled() && !HookSettings.isHomeSaveSectionHidden
        if (!isRecentScrollRangeAdjustmentEnabled() && !saveEnabled &&
            !HookSettings.isHomeRecommendSectionHidden) return 0
        if (!homeCustomizeHookPoints().supportsRecentScrollRangeAdjustment) return 0
        val mod = XposedCompat.module ?: return 0
        val compat = HomeFeedScrollCompat.install(cl) ?: return 0
        scrollCompats += compat
        var count = 1
        homeCustomizeHookPoints().feedFragmentClassNames.distinct().forEach { className ->
            val clazz = XposedCompat.findClassOrNull(className, cl) ?: return@forEach
            val methods = clazz.declaredMethods.filter { method ->
                method.returnType == Void.TYPE && (
                    method.name == BaiduHomeCardHookPoints.HIDE_FEED_LIST_METHOD &&
                        method.parameterTypes.size == 2 &&
                        method.parameterTypes[0] == Boolean::class.javaPrimitiveType ||
                    method.name == "onViewCreated" &&
                        method.parameterTypes.contentEquals(arrayOf(View::class.java, Bundle::class.java))
                    )
            }
            methods.forEach { method ->
                method.isAccessible = true
                mod.hook(method).setId("HomeCustomizeHook:hookNativeFeedScrollRange:method").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    val result = chain.proceed()
                    val fragmentView = invokeNoArg(chain.thisObject, "getView") as? View
                        ?: return@intercept result
                    compat.attach(fragmentView)
                    result
                }
                count++
            }
        }
        if (count > 0) {
            XposedCompat.log(
                "[HomeCustomizeHook] native feed scroll range hooks installed: count=$count",
            )
        }
        return count
    }

    private fun isSaveCardStateRenderMethod(method: Method): Boolean {
        return method.returnType == Void.TYPE &&
            method.parameterTypes.size == 1 &&
            HomeSaveCardBindingResolver.isUiState(method.parameterTypes[0])
    }

    private fun hookSaveCardUpdateObservers(
        mod: io.github.libxposed.api.XposedModule,
        cl: ClassLoader,
        viewModelClassNames: List<String>,
    ): Int {
        var count = 0
        viewModelClassNames.distinct().forEach { viewModelClassName ->
            val cardName = viewModelClassName.replace(
                ".viewmodels.NewHomeSaveCardViewModel", ".view.fragment.NewHomeSaveCardView",
            )
            val cardClass = XposedCompat.findClassOrNull(cardName, cl) ?: return@forEach
            val stateClass = cardClass.declaredMethods.filter(::isSaveCardStateRenderMethod)
                .map { it.parameterTypes[0] }.distinct().singleOrNull() ?: return@forEach
            val copy = stateClass.declaredMethods.singleOrNull { method ->
                !Modifier.isStatic(method.modifiers) && method.returnType == stateClass &&
                    method.parameterTypes.size == 5 && method.parameterTypes[0].isEnum &&
                    List::class.java.isAssignableFrom(method.parameterTypes[1]) &&
                    List::class.java.isAssignableFrom(method.parameterTypes[2]) &&
                    method.parameterTypes[3] == Boolean::class.javaPrimitiveType
            }?.apply { isAccessible = true } ?: return@forEach
            mod.hook(copy).setId("HomeCustomizeHook:hookSaveCardUpdateObservers:copy").intercept { chain ->
                if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                val batch = subscriptionItemsForCall.get()
                val state = chain.args[0] as? Enum<*>
                // 扩展当前订阅响应的 LINK_UPDATE_DATA，保留其它状态处理。
                if (batch?.first == stateClass && state?.name == "LINK_UPDATE_DATA") {
                    val args = chain.args.toTypedArray()
                    args[2] = batch.second
                    chain.proceed(args)
                } else {
                    chain.proceed()
                }
            }
            count++
            val observerClassName =
                "$viewModelClassName\$updateCardInfo\$\$inlined\$observerOnlyOnce\$1"
            val observerClass = XposedCompat.findClassOrNull(observerClassName, cl) ?: run {
                XposedCompat.logD(
                    "[HomeCustomizeHook] save update observer not found: $observerClassName",
                )
                return@forEach
            }
            observerClass.declaredMethods.filter { method ->
                method.name == "onChanged" &&
                    !method.isBridge &&
                    method.returnType == Void.TYPE &&
                    method.parameterTypes.size == 1
            }.forEach { method ->
                method.isAccessible = true
                mod.hook(method).setId("HomeCustomizeHook:hookSaveCardUpdateObservers:method").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    val previous = subscriptionItemsForCall.get()
                    val items = if (isSaveCardVerticalLayoutEnabled() && !HookSettings.isHomeSaveSectionHidden) {
                        readSubscriptionResponse(chain.args.firstOrNull())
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
        }
        return count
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
            val limit = if (subscription) {
                HookSettings.homeLinkItemLimit.coerceIn(1, 10)
            } else {
                HookSettings.homeSaveItemLimit.coerceIn(1, 10)
            }
            val group = findHostView<ViewGroup>(
                card, if (subscription) "linkHorizontalScrollView" else "horizontalScrollView",
            ) ?: continue
            val wrapper = group.getChildAt(0) as? VerticalSaveRows ?: continue
            // 在首次状态收集前预建额外行，隐藏行无需占用高度。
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
        if (!originalRowTags.containsKey(row)) originalRowTags[row] = row.tag
        row.tag = index.toString()
        row.visibility = View.GONE
        row.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            HomeCardLayoutRules.rowHeight(row.layoutParams.height, wrapper.rowHeight),
        )
        return SaveRow(row).also {
            wrapper.addView(row)
            wrapper.extraRows.add(it)
            HomeSaveCardLongPressCompat.bind(card, row, index, subscription)
        }
    }

    private class VerticalSaveRows(context: Context, val rowHeight: Int) : LinearLayout(context) {
        data class OriginalRow(val view: View, val parent: ViewGroup, val index: Int,
            val params: ViewGroup.LayoutParams, val visibility: Int)
        var group: ViewGroup? = null
        val originalChildren = mutableListOf<Pair<View, ViewGroup.LayoutParams>>()
        val originalRows = mutableListOf<OriginalRow>()
        val innerWidths = mutableListOf<Pair<View, Int>>()
        fun restore() {
            val owner = group ?: return
            originalRows.forEach { (view, _, _, _, _) -> (view.parent as? ViewGroup)?.removeView(view) }
            if (parent === owner) owner.removeView(this)
            originalChildren.forEachIndexed { index, (view, params) ->
                if (view.parent == null) owner.addView(view, index.coerceAtMost(owner.childCount), params)
            }
            originalRows.sortedBy { it.index }.forEach { row ->
                if (row.view.parent == null) row.parent.addView(row.view, row.index.coerceAtMost(row.parent.childCount), row.params)
                row.view.layoutParams = row.params
                row.view.visibility = row.visibility
            }
            innerWidths.forEach { (view, width) -> view.layoutParams = view.layoutParams.apply { this.width = width } }
            extraRows.forEach { it.view.setOnClickListener(null) }
            removeAllViews()
            group = null
        }
        val extraRows = mutableListOf<SaveRow>()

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

        val limit = if (isSubscription) {
            HookSettings.homeLinkItemLimit.coerceIn(1, 10)
        } else {
            HookSettings.homeSaveItemLimit.coerceIn(1, 10)
        }
        val visibleCount = minOf(limit, items.size)
        for (index in 0 until minOf(3, wrapper.childCount)) {
            wrapper.getChildAt(index).visibility = if (index < visibleCount) View.VISIBLE else View.GONE
        }

        // 额外行由 wrapper 管理，列表缩短时隐藏以便复用。
        // 弱映射的值避免持有子视图，防止经 parent 强引用键对象。
        for (index in 3 until visibleCount) {
            val item = items[index] ?: continue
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
        val layoutId = cardView.resources.getIdentifier(
            layoutName,
            "layout",
            cardView.context.packageName,
        )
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
                    // 将解析器停在横向容器起点，从下一标签加载首个原生行。
                    // 订阅行中的 include 由 LayoutInflater 处理。
                    val row = LayoutInflater.from(cardView.context).inflate(parser, wrapper, false)
                    return@use row.takeIf { it.id == rowId }
                }
                null
            }
        }.getOrElse {
            XposedCompat.logW("[HomeCustomizeHook] inflate native save row failed: ${it.message}")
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
        val args = arrayOf(
            constraint,
            findHostView<View>(row, "fh_one_img"),
            findHostView<View>(row, "fh_one_play"),
            findHostView<View>(row, "fh_one_title"),
            findHostView<View>(row, "fh_one_time"),
            findHostView<View>(row, "fh_one_to_path"),
            item,
        )
        return runCatching {
            method.invoke(cardView, *args)
            constraint.setOnClickListener { openSavedItem(cardView, item) }
            if (constraint.layoutParams.width != ViewGroup.LayoutParams.MATCH_PARENT) {
                constraint.layoutParams = constraint.layoutParams.apply {
                    width = ViewGroup.LayoutParams.MATCH_PARENT
                }
            }
            true
        }.getOrElse { error ->
            XposedCompat.logW("[HomeCustomizeHook] bind extra saved row failed: ${error.message}")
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
            if (updateRoot.layoutParams.width != ViewGroup.LayoutParams.MATCH_PARENT) {
                updateRoot.layoutParams = updateRoot.layoutParams.apply {
                    width = ViewGroup.LayoutParams.MATCH_PARENT
                }
            }
            true
        }.getOrElse { error ->
            XposedCompat.logW(
                "[HomeCustomizeHook] bind extra subscription row failed: ${error.message}",
            )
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
            XposedCompat.logW("[HomeCustomizeHook] open extra saved item failed: ${error.message}")
        }
    }

    private tailrec fun findActivity(context: Context?): Activity? {
        return when (context) {
            is Activity -> context
            is ContextWrapper -> findActivity(context.baseContext)
            else -> null
        }
    }

    private fun readSaveCardStateList(state: Any, itemClassSuffix: String): List<*> {
        val fields = state.javaClass.declaredFields.filter { field ->
            !Modifier.isStatic(field.modifiers) &&
                List::class.java.isAssignableFrom(field.type)
        }
        val field = fields.firstOrNull { it.genericType.toString().contains(itemClassSuffix) }
            ?: fields.firstOrNull { candidate ->
                candidate.isAccessible = true
                val values = candidate.get(state) as? List<*>
                values?.firstOrNull()?.javaClass?.name?.endsWith(itemClassSuffix) == true
            }
        field ?: return emptyList<Any>()
        field.isAccessible = true
        return field.get(state) as? List<*> ?: emptyList<Any>()
    }

    private fun readSubscriptionResponse(result: Any?): List<*>? {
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
                val cl = valid.first().javaClass.classLoader
                if (cl != null) {
                    runCatching {
                        val uid = resolveAccountCredentials(cl).uid
                        HomeSavedHistoryCache.writeSubscriptions(uid, valid.first().javaClass, valid)
                    }
                }
            }
            valid.take(HookSettings.homeLinkItemLimit.coerceIn(1, 10))
        }.getOrNull()
    }

    private fun hookSavedHistoryLoading(
        mod: io.github.libxposed.api.XposedModule,
        cl: ClassLoader,
        viewModelClassNames: List<String>,
    ): Int {
        var count = 0
        viewModelClassNames.distinct().forEach { name ->
            val clazz = XposedCompat.findClassOrNull(name, cl) ?: return@forEach
            val setList = HomeSaveCardBindingResolver.listWriter(clazz) ?: return@forEach
            mod.hook(setList).setId("HomeCustomizeHook:hookSavedHistoryLoading:setList").intercept { chain ->
                if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                val viewModel = chain.thisObject ?: return@intercept chain.proceed()
                if (publishingSavedHistory.get() === viewModel) return@intercept chain.proceed()
                val nativeItems = chain.args[1] as? List<*> ?: return@intercept chain.proceed()
                val expanded = if (isSavedHistoryExpansionEnabled()) {
                    runCatching { prepareSavedList(viewModel, cl, nativeItems) }.getOrNull()
                } else null
                val result = if (expanded != null) {
                    chain.proceed(chain.args.toTypedArray().apply { this[1] = expanded })
                } else chain.proceed()
                startSavedHistory(viewModel, cl)
                result
            }
            count++
            // cacheHomeSaveCard 在首次状态收集前提供缓存入口。
            // homeSaveCardInfo 在账号或首页数据稍后就绪时补充加载。
            listOf("cacheHomeSaveCard", "homeSaveCardInfo", "updateCardInfo").forEach { methodName ->
                val method = XposedCompat.findMethodOrNull(clazz, methodName) ?: return@forEach
                mod.hook(method).setId("HomeCustomizeHook:hookSavedHistoryLoading:$methodName").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    val result = chain.proceed()
                    chain.thisObject?.let { vm ->
                        if (methodName == "updateCardInfo" || methodName == "cacheHomeSaveCard") {
                            preloadSubscriptionCache(vm, cl)
                        }
                        if (methodName != "updateCardInfo") {
                            startSavedHistory(vm, cl, methodName == "homeSaveCardInfo")
                        }
                    }
                    result
                }
                count++
            }
        }
        return count
    }

    private fun isSavedHistoryExpansionEnabled(): Boolean =
        isSaveCardVerticalLayoutEnabled() && !HookSettings.isHomeSaveSectionHidden

    private fun preloadSubscriptionCache(viewModel: Any, cl: ClassLoader) {
        if (!isSavedHistoryExpansionEnabled()) return
        runCatching {
            val uid = resolveAccountCredentials(cl).uid
            val itemClass = XposedCompat.findClassOrNull(
                viewModel.javaClass.name.replace(
                    ".ui.viewmodels.NewHomeSaveCardViewModel", ".logic.model.UpdatedDataInfo",
                ), cl,
            ) ?: return
            val vmRef = WeakReference(viewModel)
            HomeSavedHistoryCache.readSubscriptionsAsync(uid, itemClass) { cached ->
                val vm = vmRef.get() ?: return@readSubscriptionsAsync
                if (cached.isNullOrEmpty() || !isSavedHistoryExpansionEnabled()) return@readSubscriptionsAsync
                publishCachedSubscriptions(vm, cached.take(HookSettings.homeLinkItemLimit.coerceIn(1, 10)))
            }
        }
    }

    private fun publishCachedSubscriptions(viewModel: Any, items: List<Any>) {
        runCatching {
            val stateFlow = findSaveCardStateFlow(viewModel) ?: return
            val current = invokeNoArg(stateFlow, "getValue") ?: return
            if (!HomeSaveCardBindingResolver.isUiState(current.javaClass)) return
            val existing = readSaveCardStateList(current, ".UpdatedDataInfo")
            if (existing.isNotEmpty()) return
            val copy = current.javaClass.declaredMethods.singleOrNull { method ->
                !Modifier.isStatic(method.modifiers) && method.returnType == current.javaClass &&
                    method.parameterTypes.size == 5 && method.parameterTypes[0].isEnum &&
                    List::class.java.isAssignableFrom(method.parameterTypes[1]) &&
                    List::class.java.isAssignableFrom(method.parameterTypes[2]) &&
                    method.parameterTypes[3] == Boolean::class.javaPrimitiveType
            }?.apply { isAccessible = true } ?: return
            val linkState = copy.parameterTypes[0].enumConstants
                ?.firstOrNull { (it as? Enum<*>)?.name == "LINK_UPDATE_DATA" } ?: return
            val fields = current.javaClass.declaredFields.filter { !Modifier.isStatic(it.modifiers) }
            val saveList = readSaveCardStateList(current, ".SavedDataInfo")
            val hasMore = fields.singleOrNull { it.type == Boolean::class.javaPrimitiveType }
                ?.apply { isAccessible = true }?.getBoolean(current) ?: false
            val extra = fields.firstOrNull { it.type == copy.parameterTypes[4] }
                ?.apply { isAccessible = true }?.get(current)
            val nextState = copy.invoke(current, linkState, saveList, items, hasMore, extra) ?: return
            val setValue = stateFlow.javaClass.methods.firstOrNull {
                it.name == "setValue" && it.parameterTypes.size == 1
            } ?: return
            setValue.invoke(stateFlow, nextState)
        }
    }

    private fun savedHistorySession(viewModel: Any, cl: ClassLoader): SavedHistorySession {
        val uid = resolveAccountCredentials(cl).uid
        return synchronized(saveHistorySessions) {
            saveHistorySessions[viewModel]?.takeIf { it.uid == uid } ?: run {
                val itemClass = XposedCompat.findClassOrNull(
                    viewModel.javaClass.name.replace(
                        ".ui.viewmodels.NewHomeSaveCardViewModel", ".logic.model.SavedDataInfo",
                    ), cl,
                ) ?: throw SavedHistoryNotReadyException("saved item class unavailable")
                SavedHistorySession(uid, itemClass).also { saveHistorySessions[viewModel] = it }
            }
        }
    }

    private fun prepareSavedList(viewModel: Any, cl: ClassLoader, source: List<*>): List<Any>? {
        val session = savedHistorySession(viewModel, cl)
        if (source.any { !session.itemClass.isInstance(it) }) return null
        val native = source.filterNotNull().take(10)
        if (session.nativeItems != native) session.nativeRevision++
        session.nativeItems = native
        val expanded = session.items?.let {
            HomeSavedHistoryCache.extend(session.nativeItems, it, HookSettings.homeSaveItemLimit)
        }
        if (expanded != null) {
            saveHistorySnapshot(session, expanded)
        } else if (session.request.phase == SavedHistoryRetryState.Phase.COMPLETE) {
            // 原生记录前缀变化后，允许下次刷新重新获取完整列表。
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
        if (!isSavedHistoryExpansionEnabled()) return
        runCatching {
            val session = savedHistorySession(viewModel, cl)
            ensureSavedCachePreloaded(viewModel, session)
            val now = System.currentTimeMillis()
            if (refresh && now - session.lastRefreshAtMs >= 30_000L && (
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
            // 账号未就绪时等待后续原生加载入口重试。
            XposedCompat.logD(
                "[HomeCustomizeHook] early saved history unavailable: ${it.javaClass.simpleName}",
            )
        }
    }

    private fun ensureSavedCachePreloaded(viewModel: Any, session: SavedHistorySession) {
        if (session.diskLoadStarted) {
            val cached = session.items
            if (!cached.isNullOrEmpty() && session.nativeItems.isEmpty()) {
                publishSavedHistory(viewModel, cached.take(HookSettings.homeSaveItemLimit.coerceIn(1, 10)))
            }
            return
        }
        session.diskLoadStarted = true
        val vmRef = WeakReference(viewModel)
        HomeSavedHistoryCache.readAsync(session.uid, session.itemClass) { loaded ->
            val vm = vmRef.get() ?: return@readAsync
            if (loaded.isNullOrEmpty() || !isSavedHistoryExpansionEnabled() || saveHistorySessions[vm] !== session) {
                return@readAsync
            }
            if (session.items == null) session.items = loaded
            val limit = HookSettings.homeSaveItemLimit.coerceIn(1, 10)
            val expanded = HomeSavedHistoryCache.extend(session.nativeItems, loaded, limit)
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
            if (ModuleLifetime.isRetiring || !isSavedHistoryExpansionEnabled() ||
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
        // 首次网络刷新让位于主线程首屏绘制，在空闲时执行并保留 6s 兜底。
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
        mainHandler.postDelayed(fallback, 6_000L)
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
            val limit = HookSettings.homeSaveItemLimit.coerceIn(1, 10)
            val credentials = resolveAccountCredentials(cl)
            if (credentials.uid != session.uid) {
                synchronized(requestState) { requestState.markTerminal() }
                return
            }
            val context = HookSettings.appContext()?.applicationContext
                ?: throw SavedHistoryNotReadyException("host application context unavailable")
            val evidenceClass = XposedCompat.findClassOrNull(
                BaiduHomeCardHookPoints.EVIDENCE,
                cl,
            ) ?: error("Evidence unavailable")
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
                    limit = limit,
                    requestState = requestState,
                )
            ) {
                error("saved history observer unavailable")
            }
            XposedCompat.logD(
                "[HomeCustomizeHook] full saved history requested: " +
                    "limit=$limit, attempt=${requestState.attemptCount}",
            )
        }.onFailure { error ->
            if (error is SavedHistoryNotReadyException) {
                val retryDelay = synchronized(requestState) { requestState.markRetryableFailure() }
                if (retryDelay != null) {
                    XposedCompat.logD(
                        "[HomeCustomizeHook] saved history not ready: ${error.message}; " +
                            "retry=${requestState.attemptCount + 1}",
                    )
                    postSavedHistoryAttempt(viewModel, cl, session, requestState, retryDelay)
                } else {
                    synchronized(requestState) { requestState.markTerminal() }
                    XposedCompat.logW(
                        "[HomeCustomizeHook] saved history readiness retries exhausted: ${error.message}",
                    )
                }
            } else {
                synchronized(requestState) { requestState.markTerminal() }
                XposedCompat.logW(
                    "[HomeCustomizeHook] full saved history request failed: ${error.message}",
                )
            }
        }
    }

    private fun observeSavedHistory(
        liveData: Any,
        cl: ClassLoader,
        viewModel: Any,
        session: SavedHistorySession,
        nativeRevision: Int,
        limit: Int,
        requestState: SavedHistoryRetryState,
    ): Boolean {
        val observerClass = XposedCompat.findClassOrNull(BaiduHomeCardHookPoints.ANDROIDX_OBSERVER, cl)
            ?: return false
        val observeForever = liveData.javaClass.methods.firstOrNull { method ->
            method.name == "observeForever" &&
                method.parameterTypes.contentEquals(arrayOf(observerClass))
        } ?: return false
        val removeObserver = liveData.javaClass.methods.firstOrNull { method ->
            method.name == "removeObserver" &&
                method.parameterTypes.contentEquals(arrayOf(observerClass))
        } ?: return false
        val reference = WeakReference(viewModel)
        lateinit var observer: Any
        val timeout = Runnable {
            runCatching {
                removeObserver.invoke(liveData, observer)
                observers.remove(observer)
            }.onFailure { XposedCompat.logW("[HomeCustomizeHook] saved history observer removal failed: ${it.message}") }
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
                    if (ModuleLifetime.isRetiring || !isSavedHistoryExpansionEnabled() || model == null ||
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
                            XposedCompat.logW(
                                "[HomeCustomizeHook] full saved history failed: state=$resultName",
                            )
                        }
                        return@InvocationHandler null
                    }
                    detach()
                    runCatching {
                        val source = history.take(SavedHistorySnapshotRules.MAX_ITEMS)
                        val mapped = source.mapNotNull { item ->
                            item?.let { mapSavedHistoryItem(it, session.itemClass) }
                        }
                        // 拒绝部分映射结果和旧账号回调，保持列表与账号状态一致。
                        if (mapped.size != source.size) return@runCatching
                        session.items = mapped
                        session.needsSnapshot = true
                        saveHistorySnapshot(session, mapped)
                        val expanded = HomeSavedHistoryCache.refreshed(
                            session.nativeItems, mapped, limit, session.nativeRevision == nativeRevision,
                        )
                        if (expanded != null) {
                            publishSavedHistory(model, expanded)
                        }
                    }.onFailure {
                        XposedCompat.logW(
                            "[HomeCustomizeHook] saved history apply failed: ${it.javaClass.simpleName}",
                        )
                    }
                    synchronized(requestState) { requestState.markComplete() }
                    null
                }
                "equals" -> proxy === args?.firstOrNull()
                "hashCode" -> System.identityHashCode(proxy)
                "toString" -> "PureDuPanSavedHistoryObserver"
                else -> null
            }
        }
        observer = Proxy.newProxyInstance(
            observerClass.classLoader,
            arrayOf(observerClass),
            handler,
        )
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

    private fun mapSavedHistoryItem(source: Any, targetClass: Class<*>): Any? {
        HomeSavedHistoryCache.convert(source, targetClass)?.let { return it }
        return mapSavedHistoryBySerializedFields(source, targetClass)
    }

    private data class AccountCredentials(val uid: String, val bduss: String)

    private class SavedHistoryNotReadyException(message: String) : IllegalStateException(message)

    private fun resolveAccountCredentials(cl: ClassLoader): AccountCredentials {
        val accountClass = XposedCompat.findClassOrNull(
            BaiduHomeCardHookPoints.EXTERNAL_ACCOUNT_UTILS,
            cl,
        ) ?: error("AccountUtils unavailable")
        val account = accountClass.getDeclaredConstructor().newInstance()
        fun namedValue(name: String, predicate: (String) -> Boolean): String? {
            val getter = XposedCompat.findMethodOrNull(accountClass, name) ?: return null
            if (Modifier.isStatic(getter.modifiers) || getter.returnType != String::class.java) return null
            return runCatching { getter.invoke(account) as? String }.getOrNull()?.takeIf(predicate)
        }
        val uidPredicate: (String) -> Boolean = { value ->
            value.isNotEmpty() && value.all(Char::isDigit)
        }
        val bdussPredicate: (String) -> Boolean = { value -> value.length >= 32 }
        val uid = namedValue("getUid", uidPredicate)
            ?: throw SavedHistoryNotReadyException("uid unavailable")
        val bduss = namedValue("getBduss", bdussPredicate)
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
        val managerClass = XposedCompat.findClassOrNull(
            BaiduHomeCardHookPoints.TRANSFER_SAVED_MANAGER,
            cl,
        ) ?: error("TransferSavedManager unavailable")
        val constructor = managerClass.declaredConstructors.firstOrNull { constructor ->
            constructor.parameterTypes.size == 2 &&
                Context::class.java.isAssignableFrom(constructor.parameterTypes[0])
        }?.apply { isAccessible = true } ?: error("transfer saved constructor unavailable")
        val executorType = constructor.parameterTypes[1]
        val handlableClass = XposedCompat.findClassOrNull(
            BaiduHomeCardHookPoints.HANDLABLE_MANAGER,
            cl,
        ) ?: error("HandlableManager unavailable")
        val executor = handlableClass.declaredMethods.firstNotNullOfOrNull { method ->
            if (!Modifier.isStatic(method.modifiers) || method.parameterTypes.isNotEmpty() ||
                !executorType.isAssignableFrom(method.returnType)
            ) {
                return@firstNotNullOfOrNull null
            }
            method.isAccessible = true
            runCatching { method.invoke(null) }.getOrNull()
        } ?: error("transfer saved executor unavailable")
        return constructor.newInstance(context, executor)
            ?: error("transfer saved service unavailable")
    }

    private fun mapSavedHistoryBySerializedFields(source: Any, targetClass: Class<*>): Any? {
        val names = listOf(
            "category",
            "dlink",
            "fs_id",
            "isdir",
            "local_ctime",
            "local_mtime",
            "md5",
            "parent_path",
            "path",
            "server_ctime",
            "server_filename",
            "server_mtime",
            "size",
            "transfer_time",
            "isdelete",
            "thumbs",
            "extent_int8",
        )
        val constructor = targetClass.declaredConstructors.firstOrNull { constructor ->
            constructor.parameterTypes.size == names.size ||
                constructor.parameterTypes.size == names.size - 1
        }?.apply { isAccessible = true } ?: return null
        val argumentNames = if (constructor.parameterTypes.size == names.size) names else names.dropLast(1)
        val sourceFields = generateSequence(source.javaClass) { it.superclass }
            .flatMap { it.declaredFields.asSequence() }
            .filter { !Modifier.isStatic(it.modifiers) }
            .mapNotNull { field -> serializedFieldName(field)?.let { name -> name to field } }
            .toMap()
        val arguments = argumentNames.mapIndexed { index, name ->
            val value = sourceFields[name]?.let { field ->
                field.isAccessible = true
                runCatching { field.get(source) }.getOrNull()
            }
            coerceSavedHistoryValue(value, constructor.parameterTypes[index])
        }.toTypedArray()
        return runCatching { constructor.newInstance(*arguments) }.getOrNull()
    }

    private fun serializedFieldName(field: Field): String? {
        return field.declaredAnnotations.firstNotNullOfOrNull { annotation ->
            if (!annotation.annotationClass.java.name.endsWith(".SerializedName")) {
                return@firstNotNullOfOrNull null
            }
            runCatching {
                annotation.annotationClass.java.getMethod("value").invoke(annotation) as? String
            }.getOrNull()
        }
    }

    private fun coerceSavedHistoryValue(value: Any?, targetType: Class<*>): Any? {
        if (value != null && targetType.isInstance(value)) return value
        if (targetType == String::class.java) return value?.toString() ?: ""
        if (targetType == Int::class.javaPrimitiveType || targetType == Int::class.javaObjectType) {
            return when (value) {
                is Number -> value.toInt()
                is String -> value.toIntOrNull()
                else -> null
            } ?: 0
        }
        if (targetType == Long::class.javaPrimitiveType || targetType == Long::class.javaObjectType) {
            return when (value) {
                is Number -> value.toLong()
                is String -> value.toLongOrNull()
                else -> null
            } ?: 0L
        }
        if (targetType == Boolean::class.javaPrimitiveType || targetType == Boolean::class.javaObjectType) {
            return value as? Boolean ?: false
        }
        return null
    }

    private fun publishSavedHistory(viewModel: Any, saveList: List<Any>) {
        runCatching {
            val stateFlow = findSaveCardStateFlow(viewModel) ?: return
            val current = invokeNoArg(stateFlow, "getValue") ?: return
            if (!HomeSaveCardBindingResolver.isUiState(current.javaClass)) return
            val currentSaveList = readSaveCardStateList(current, ".SavedDataInfo")
            if (currentSaveList == saveList) return
            val hasMore = current.javaClass.declaredFields.singleOrNull {
                !Modifier.isStatic(it.modifiers) && it.type == Boolean::class.javaPrimitiveType
            }?.apply { isAccessible = true }?.getBoolean(current) ?: return
            val setList = HomeSaveCardBindingResolver.listWriter(viewModel.javaClass) ?: return
            // 通过宿主 DATA 状态及去重逻辑发布，让原生前三行同步绑定新数据。
            val previous = publishingSavedHistory.get()
            publishingSavedHistory.set(viewModel)
            try {
                setList.invoke(viewModel, hasMore, saveList)
            } finally {
                if (previous == null) publishingSavedHistory.remove()
                else publishingSavedHistory.set(previous)
            }
        }.onFailure { error ->
            XposedCompat.logW(
                "[HomeCustomizeHook] update full saved history state failed: ${error.message}",
            )
        }
    }

    private fun findSaveCardStateFlow(viewModel: Any): Any? {
        return viewModel.javaClass.declaredFields.firstNotNullOfOrNull { field ->
            field.isAccessible = true
            val value = field.get(viewModel) ?: return@firstNotNullOfOrNull null
            val current = invokeNoArg(value, "getValue") ?: return@firstNotNullOfOrNull null
            value.takeIf { HomeSaveCardBindingResolver.isUiState(current.javaClass) }
        }
    }

    private fun invokeNoArg(instance: Any, methodName: String): Any? {
        val method = (instance.javaClass.methods.asSequence() +
            instance.javaClass.declaredMethods.asSequence()).firstOrNull { candidate ->
            candidate.name == methodName && candidate.parameterTypes.isEmpty()
        } ?: return null
        method.isAccessible = true
        return method.invoke(instance)
    }

    private fun verticalizeSaveGroup(
        group: ViewGroup?,
        rowIdNames: List<String>,
        innerIdNames: List<String>,
    ) {
        if (group == null) return
        if (verticalSaveGroups.containsKey(group)) {
            // 原生重新绑定或切换标签后，恢复前三行宽度和容器自然高度。
            for (rowId in rowIdNames) {
                val row = findHostView<View>(group, rowId) ?: continue
                for (innerId in innerIdNames) {
                    val inner = findHostView<View>(row, innerId) ?: continue
                    if (inner.layoutParams.width != ViewGroup.LayoutParams.MATCH_PARENT) {
                        inner.layoutParams = inner.layoutParams.apply {
                            width = ViewGroup.LayoutParams.MATCH_PARENT
                        }
                    }
                }
            }
            enforceWrapContentHeight(group)
            return
        }
        val rows = rowIdNames.mapNotNull { idName -> findHostView<View>(group, idName) }
        if (rows.isEmpty()) return
        // 新布局保留 WRAP_CONTENT，旧 MATCH_PARENT 行沿用原容器高度。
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
            wrapper.originalRows += VerticalSaveRows.OriginalRow(row, parent, parent.indexOfChild(row), row.layoutParams, row.visibility)
            innerIdNames.forEach { name -> findHostView<View>(row, name)?.let { wrapper.innerWidths += it to it.layoutParams.width } }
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
                    inner.layoutParams = inner.layoutParams.apply {
                        width = ViewGroup.LayoutParams.MATCH_PARENT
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
        if (contentArea == null || verticalSaveHeightGuards.containsKey(contentArea)) return
        val saveReference = WeakReference(saveGroup)
        val subscribeReference = WeakReference(subscribeGroup)
        // 监听固定容器的布局变化，修正异步写回的高度。
        val listener = View.OnLayoutChangeListener { view, _, _, _, _, _, _, _, _ ->
                if (!isSaveCardVerticalLayoutEnabled() || HookSettings.isHomeSaveSectionHidden) {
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
        verticalSaveHeightGuards[contentArea] = listener
        contentArea.addOnLayoutChangeListener(listener)
    }

    private fun enforceWrapContentHeight(view: View?): Boolean {
        val params = view?.layoutParams ?: return false
        if (params.height == ViewGroup.LayoutParams.WRAP_CONTENT) return false
        if (!originalHeights.containsKey(view)) originalHeights[view] = params.height
        params.height = ViewGroup.LayoutParams.WRAP_CONTENT
        view.layoutParams = params
        return true
    }

    private inline fun <reified T : View> findHostView(root: View, idName: String): T? {
        val id = root.resources.getIdentifier(idName, "id", root.context.packageName)
        if (id == 0) return null
        return root.findViewById(id) as? T
    }

    private fun hookHomeStoryCardRenderEntry(cl: ClassLoader): Int {
        if (!HookSettings.isHomeMemoriesSectionHidden) return 0
        val mod = XposedCompat.module ?: return 0
        val points = homeCustomizeHookPoints()
        val className = points.storyCardRenderContextClassName
        val methodName = points.storyCardRenderMethodName
        if (className == null || methodName == null) {
            XposedCompat.log("[HomeCustomizeHook] story card render host capability missing")
            return 0
        }
        val clazz = XposedCompat.findClassOrNull(className, cl) ?: run {
            XposedCompat.log("[HomeCustomizeHook] story card render context class NOT FOUND")
            return 0
        }
        val methods = clazz.declaredMethods.filter { method ->
            method.name == methodName && isHomeStoryCardRenderMethod(method)
        }
        if (methods.isEmpty()) {
            XposedCompat.log("[HomeCustomizeHook] story card render method NOT FOUND")
            return 0
        }
        methods.forEach { method ->
            method.isAccessible = true
            mod.hook(method).setId("HomeCustomizeHook:hookHomeStoryCardRenderEntry:method").intercept { chain ->
                if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                if (HookSettings.isHomeCustomizeEnabled && HookSettings.isHomeMemoriesSectionHidden) {
                    XposedCompat.logD("[HomeCustomizeHook] story card render blocked: ${clazz.name}.${method.name}")
                    val context = chain.args.firstOrNull { it is Context } as? Context
                    context?.let(::createCollapsedFrameLayout) ?: chain.proceed()
                } else {
                    chain.proceed()
                }
            }
        }
        return methods.size
    }

    private fun isHomeStoryCardRenderMethod(method: Method): Boolean {
        return FrameLayout::class.java.isAssignableFrom(method.returnType) &&
            method.parameterTypes.any { Context::class.java.isAssignableFrom(it) }
    }

    private fun hookHomeHeaderCardRenderEntries(cl: ClassLoader): Int {
        val mod = XposedCompat.module ?: return 0
        val points = homeCustomizeHookPoints()
        val feedFragmentClasses = points.feedFragmentClassNames.distinct()
        if (feedFragmentClasses.isEmpty()) return 0

        var count = 0
        feedFragmentClasses.forEach { className ->
            val clazz = XposedCompat.findClassOrNull(className, cl) ?: run {
                XposedCompat.logD("[HomeCustomizeHook] $className not found for header card render hook")
                return@forEach
            }
            count += hookHomeHeaderCardRenderEntry(
                mod = mod,
                clazz = clazz,
                methodName = points.feedRecentCardRenderMethodName,
                enabled = { HookSettings.isHomeCustomizeEnabled && HookSettings.isHomeRecentSectionHidden },
                label = "recent card render",
                blockBeforeCreate = false,
            )
            count += hookHomeHeaderCardRenderEntry(
                mod = mod,
                clazz = clazz,
                methodName = points.feedSaveCardRenderMethodName,
                enabled = { HookSettings.isHomeCustomizeEnabled && HookSettings.isHomeSaveSectionHidden },
                label = "save card render",
                blockBeforeCreate = false,
            )
            count += hookHomeHeaderCardRenderEntry(
                mod = mod,
                clazz = clazz,
                methodName = points.feedStoryCardRenderMethodName,
                enabled = { HookSettings.isHomeCustomizeEnabled && HookSettings.isHomeMemoriesSectionHidden },
                label = "story card render",
                blockBeforeCreate = true,
            )
        }
        return count
    }

    private fun hookHomeHeaderCardRenderEntry(
        mod: io.github.libxposed.api.XposedModule,
        clazz: Class<*>,
        methodName: String?,
        enabled: () -> Boolean,
        label: String,
        blockBeforeCreate: Boolean,
    ): Int {
        if (methodName == null || !enabled()) return 0
        val methods = clazz.declaredMethods.filter { method ->
            method.name == methodName &&
                View::class.java.isAssignableFrom(method.returnType)
        }
        if (methods.isEmpty()) {
            XposedCompat.logD("[HomeCustomizeHook] $label not found: ${clazz.name}.$methodName")
            return 0
        }
        methods.forEach { method ->
            method.isAccessible = true
            mod.hook(method).setId("HomeCustomizeHook:hookHomeHeaderCardRenderEntry:method").intercept { chain ->
                if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                if (!enabled()) return@intercept chain.proceed()
                if (blockBeforeCreate && FrameLayout::class.java.isAssignableFrom(method.returnType)) {
                    val context = fragmentContext(chain.thisObject)
                    if (context != null) {
                        XposedCompat.logD("[HomeCustomizeHook] $label blocked: ${clazz.name}.${method.name}")
                        return@intercept createCollapsedFrameLayout(context)
                    }
                }
                val result = chain.proceed()
                if (collapseView(result as? View)) {
                    XposedCompat.logD("[HomeCustomizeHook] $label collapsed: ${clazz.name}.${method.name}")
                }
                result
            }
        }
        return methods.size
    }

    private fun fragmentContext(fragment: Any?): Context? {
        if (fragment == null) return null
        return runCatching {
            XposedCompat.findMethodOrNull(fragment.javaClass, "requireContext")?.invoke(fragment) as? Context
                ?: XposedCompat.findMethodOrNull(fragment.javaClass, "getContext")?.invoke(fragment) as? Context
        }.getOrNull()
    }

    /** 隐藏首页工具栏后重新计算内容偏移，并在布局队列中补充调整。 */
    private fun adjustHomeToolbarRootLayout(root: View?) {
        if (!isHomeToolbarHidden() || root == null) return
        adjustHomeToolbarRootLayoutNow(root)
        mainHandler.post { runCatching { adjustHomeToolbarRootLayoutNow(root) } }
    }

    private fun adjustHomeToolbarRootLayoutNow(root: View) {
        if (!isHomeToolbarHidden()) return
        val resources = root.resources ?: return
        val packageName = root.context?.packageName ?: return

        homeCustomizeHookPoints().toolbarViewIdNames.forEach { idName ->
            val id = resources.getIdentifier(idName, "id", packageName)
            if (id == 0) return@forEach
            val view = root.findViewById<View>(id) ?: return@forEach
            if (collapseView(view)) {
                XposedCompat.logD("[HomeCustomizeHook] home toolbar container collapsed: $idName")
            }
        }
        adjustHome25ContentOffset(root, resources, packageName)
    }

    private fun hideSearchboxAigcBindingViews(fragment: Any?) {
        val binding = getBindingObject(fragment) ?: return
        hideBindingView(binding, "searchboxAigcIcon")
        hideBindingView(binding, "searchboxAigcVideo")
        hideBindingView(binding, "searchboxBorderAnimView")
    }

    private fun hideSearchPlaceholderBindingView(fragment: Any?): Boolean {
        val binding = getBindingObject(fragment) ?: return false
        return hideBindingView(binding, SEARCH_PLACEHOLDER_BINDING_FIELD) ||
            hideFirstBindingViewByType(binding, TEXT_FLIPPER_CLASS_TOKEN)
    }

    private fun getBindingObject(fragment: Any?): Any? {
        if (fragment == null) return null
        return runCatching {
            findFieldInHierarchy(fragment.javaClass) { it.name == "binding" }?.get(fragment)
        }.getOrNull()
    }

    private fun hideBindingView(binding: Any, fieldName: String): Boolean {
        return runCatching {
            val field = findFieldInHierarchy(binding.javaClass) { it.name == fieldName } ?: return false
            val view = field.get(binding) as? View ?: return false
            collapseView(view)
        }.getOrDefault(false)
    }

    private fun hideFirstBindingViewByType(binding: Any, classNameToken: String): Boolean {
        return runCatching {
            val field = findFieldInHierarchy(binding.javaClass) { field ->
                View::class.java.isAssignableFrom(field.type) &&
                    field.type.name.contains(classNameToken)
            } ?: return false
            val view = field.get(binding) as? View ?: return false
            collapseView(view)
        }.getOrDefault(false)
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

    private fun hideView(view: View?): Boolean {
        if (view == null) return false
        if (view.visibility == View.GONE && view.alpha == 0f && !view.isEnabled && !view.isClickable) return false
        view.animate()?.cancel()
        view.visibility = View.GONE
        view.alpha = 0f
        view.isEnabled = false
        view.isClickable = false
        (view.parent as? ViewGroup)?.requestLayout()
        return true
    }

    private fun collapseView(view: View?): Boolean {
        if (view == null) return false
        var changed = hideView(view)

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
            if (params is ViewGroup.MarginLayoutParams) {
                if (
                    params.leftMargin != 0 ||
                    params.topMargin != 0 ||
                    params.rightMargin != 0 ||
                    params.bottomMargin != 0
                ) {
                    params.setMargins(0, 0, 0, 0)
                    changed = true
                }
            }
            if (changed) {
                view.layoutParams = params
            }
        }

        if (changed) {
            view.requestLayout()
            (view.parent as? ViewGroup)?.requestLayout()
        }
        return changed
    }

    private fun adjustHome25ContentOffset(
        root: View,
        resources: android.content.res.Resources,
        packageName: String,
    ) {
        val contentId = resources.getIdentifier(HOME25_CONTENT_ID, "id", packageName)
        val topContainerId = resources.getIdentifier(HOME25_TOP_CONTAINER_ID, "id", packageName)
        val searchboxId = resources.getIdentifier(HOME25_SEARCHBOX_CONTENT_ID, "id", packageName)
        if (contentId == 0 || topContainerId == 0 || searchboxId == 0) return

        val content = root.findViewById<View>(contentId) ?: return
        val topContainer = root.findViewById<View>(topContainerId) ?: return
        val searchbox = root.findViewById<View>(searchboxId) ?: return

        fun adjustContentOffset() {
            val targetTranslationY = searchbox.bottom + topContainer.paddingBottom
            if (targetTranslationY <= 0) return
            if (content.translationY != targetTranslationY.toFloat()) {
                content.translationY = targetTranslationY.toFloat()
                content.requestLayout()
                (content.parent as? ViewGroup)?.requestLayout()
                XposedCompat.logD("[HomeCustomizeHook] home content offset collapsed: $targetTranslationY")
            }
        }

        topContainer.requestLayout()
        adjustContentOffset()
        mainHandler.post { adjustContentOffset() }
    }

    private fun hookStartupHomeBannerPreload(cl: ClassLoader): Int {
        if (!isTopPromotionHidden()) return 0
        val mod = XposedCompat.module ?: return 0
        val points = homeCustomizeHookPoints()
        val home25aiContextCompanionClassName = points.home25aiContextCompanionClassName
        val loadHomeBannerMethodName = points.loadHomeBannerMethodName
        if (home25aiContextCompanionClassName == null || loadHomeBannerMethodName == null) {
            XposedCompat.log("[HomeCustomizeHook] Home25ai banner preload host capabilities missing")
            return 0
        }
        val clazz = XposedCompat.findClassOrNull(
            home25aiContextCompanionClassName,
            cl,
        ) ?: run {
            XposedCompat.log("[HomeCustomizeHook] Home25aiContext.Companion class NOT FOUND")
            return 0
        }
        val method = XposedCompat.findMethodOrNull(
            clazz,
            loadHomeBannerMethodName,
            Context::class.java,
        ) ?: run {
            XposedCompat.log("[HomeCustomizeHook] Home25aiContext.loadHomeBanner(Context) NOT FOUND")
            return 0
        }
        mod.hook(method).setId("HomeCustomizeHook:hookStartupHomeBannerPreload:method").intercept { chain ->
            if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
            val context = chain.args.getOrNull(0) as? Context
            if (isTopPromotionHidden() && context is Application) {
                XposedCompat.logD("[HomeCustomizeHook] Home25aiContext.loadHomeBanner startup preload blocked")
                null
            } else {
                chain.proceed()
            }
        }
        return 1
    }

    private fun hasEnabledOption(): Boolean {
        return HookSettings.isHomeCustomizeEnabled &&
            (
                HookSettings.isHomeTopPromotionHidden ||
                    HookSettings.isHomeSearchPlaceholderHidden ||
                    HookSettings.isHomeSearchAigcIconHidden ||
                    HookSettings.isHomeToolbarHidden ||
                    HookSettings.isHomeMemoriesSectionHidden ||
                    HookSettings.isHomeSaveSectionHidden ||
                    HookSettings.isHomeRecentSectionHidden ||
                    isRecentItemLimitEnabled() ||
                    HookSettings.isHomeSaveVerticalLayoutEnabled ||
                    HookSettings.isHomeRecommendSectionHidden
            )
    }

    private fun isTopPromotionHidden(): Boolean {
        return HookSettings.isHomeCustomizeEnabled && HookSettings.isHomeTopPromotionHidden
    }

    private fun isSearchPlaceholderHidden(): Boolean {
        return HookSettings.isHomeCustomizeEnabled && HookSettings.isHomeSearchPlaceholderHidden
    }

    private fun isHomeToolbarHidden(): Boolean {
        return HookSettings.isHomeCustomizeEnabled && HookSettings.isHomeToolbarHidden
    }

    private fun isRecentItemLimitCustomized(): Boolean {
        return isRecentItemLimitEnabled() &&
            HookSettings.homeRecentItemLimit != NATIVE_RECENT_ITEM_LIMIT
    }

    private fun isRecentItemLimitEnabled(): Boolean {
        return HookSettings.isHomeCustomizeEnabled && HookSettings.isHomeRecentItemLimitEnabled
    }

    private fun isRecentScrollRangeAdjustmentEnabled(): Boolean {
        return isRecentItemLimitEnabled() && !HookSettings.isHomeRecentSectionHidden
    }

    private fun isSaveCardVerticalLayoutEnabled(): Boolean {
        return HookSettings.isHomeCustomizeEnabled && HookSettings.isHomeSaveVerticalLayoutEnabled
    }

    private fun homeCustomizeHookPoints() =
        BaiduFeatureRuntime.currentHomeCustomizeHookPoints()

}
