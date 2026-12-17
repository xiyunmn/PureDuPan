package com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.home26

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import com.xiyunmn.puredupan.hook.core.XposedCompat
import com.xiyunmn.puredupan.hook.feature.baidu.shared.runtime.BaiduFeatureRuntime
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeFeedScrollCompat
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeHostViewAccess.collapseView
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeHostViewAccess.createCollapsedFrameLayout
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeHostViewAccess.errorSummary
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeHostViewAccess.findFieldInHierarchy
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeHostViewAccess.findHostView
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeHostViewAccess.fragmentContext
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeHostViewAccess.invokeNoArg
import com.xiyunmn.puredupan.hook.runtime.HotReloadFailures
import com.xiyunmn.puredupan.hook.runtime.ModuleLifetime
import com.xiyunmn.puredupan.hook.symbols.baidu.shared.BaiduHome26HookPoints
import com.xiyunmn.puredupan.hook.symbols.baidu.shared.BaiduHomeCardHookPoints
import java.lang.ref.WeakReference
import java.lang.reflect.Modifier
import java.util.Collections
import java.util.WeakHashMap

internal object Home26Feed {
    private const val HEADER_TYPE_RECENT = "newhome_header_type_recent"
    private const val HEADER_TYPE_SAVE = "newhome_header_type_save"
    private const val HEADER_TYPE_STORY = "newhome_header_type_story"
    private const val HEADER_TYPE_INSPIRATION = "newhome_header_type_inspiration"
    const val FEED_ROOT_TARGET = "home26:feed-root"
    const val REFRESH_LAYOUT_TARGET = "home26:refresh-layout"

    private val scrollCompats = mutableListOf<HomeFeedScrollCompat>()
    private val disabledRefreshLayouts = Collections.synchronizedMap(WeakHashMap<View, Boolean>())

    fun hook(cl: ClassLoader): Int {
        var count = 0
        count += hookToolbar(cl)
        count += hookMemoriesSection(cl)
        count += hookRecentSaveCardHidden(cl)
        count += hookInspirationSection(cl)
        count += hookPullUpKukuaiDisabled(cl)
        count += hookPullDownRefreshDisabled(cl)
        count += hookFeedHeadShowGuard(cl)
        count += hookNativeFeedScrollRange(cl)
        return count
    }

    fun exportState(targets: MutableList<Array<Any?>>) {
        scrollCompats.flatMap { it.exportRoots() }.distinct().forEach { root ->
            targets += arrayOf<Any?>(FEED_ROOT_TARGET, root)
        }
        synchronized(disabledRefreshLayouts) {
            disabledRefreshLayouts.keys.toList().forEach { layout ->
                targets += arrayOf<Any?>(REFRESH_LAYOUT_TARGET, WeakReference(layout))
            }
        }
    }

    fun restoreState(target: Array<Any?>) {
        when (target.firstOrNull()) {
            FEED_ROOT_TARGET -> {
                val root = target.getOrNull(1) as? View ?: return
                scrollCompats.forEach { it.attach(root) }
            }
            REFRESH_LAYOUT_TARGET -> {
                val layout = (target.getOrNull(1) as? WeakReference<*>)?.get() as? View ?: return
                if (isPullDownRefreshDisabled()) {
                    disabledRefreshLayouts[layout] = true
                    runCatching { setRefreshLayoutEnabled(layout, false) }
                        .onFailure { XposedCompat.logD("[$HOME26_TAG] restore refresh layout failed: ${errorSummary(it)}") }
                }
            }
        }
    }

    fun disposeForReload(failures: HotReloadFailures) {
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
    }

    private fun hookToolbar(cl: ClassLoader): Int {
        if (!isHomeToolbarHidden()) return 0
        val mod = XposedCompat.module ?: return 0
        var count = 0

        val kingKongClass = XposedCompat.findClassOrNull(BaiduHome26HookPoints.HOME26_KINGKONG_FRAGMENT, cl)
        if (kingKongClass != null) {
            XposedCompat.findMethodOrNull(
                kingKongClass, "onCreateView", LayoutInflater::class.java, ViewGroup::class.java, Bundle::class.java,
            )?.let { method ->
                mod.hook(method).setId("$HOME26_TAG:kingKong:onCreateView").intercept { chain ->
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
                mod.hook(method).setId("$HOME26_TAG:kingKong:onViewCreated").intercept { chain ->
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
            mod.hook(onViewCreated).setId("$HOME26_TAG:feed:onViewCreatedToolbar").intercept { chain ->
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
                    mod.hook(method).setId("$HOME26_TAG:storyContext:$storyMethodName").intercept { chain ->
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
            mod.hook(method).setId("$HOME26_TAG:feed:initStoryCardView").intercept { chain ->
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
            mod.hook(method).setId("$HOME26_TAG:feed:initSaveCardView").intercept { chain ->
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
                mod.hook(method).setId("$HOME26_TAG:saveVm:block:${method.name}").intercept { chain ->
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
                mod.hook(method).setId("$HOME26_TAG:recentVm:block:${method.name}").intercept { chain ->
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
            mod.hook(method).setId("$HOME26_TAG:feed:initInspirationCardView").intercept { chain ->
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
            mod.hook(fetchMethod).setId("$HOME26_TAG:inspirationVm:fetchInspiration").intercept { chain ->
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
                mod.hook(method).setId("$HOME26_TAG:feed:pullUp:${method.name}").intercept { chain ->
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
            mod.hook(method).setId("$HOME26_TAG:inspirationCard:enterKukuaiByPullUp").intercept { chain ->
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
            mod.hook(method).setId("$HOME26_TAG:pullUpController:${method.name}").intercept { chain ->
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
            mod.hook(initView).setId("$HOME26_TAG:feed:pullDownRefresh:initView").intercept { chain ->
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
                mod.hook(method).setId("$HOME26_TAG:refreshLayout:setRefreshEnabled").intercept { chain ->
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
                mod.hook(method).setId("$HOME26_TAG:refreshLayout:setRefreshing").intercept { chain ->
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
                mod.hook(method).setId("$HOME26_TAG:refreshLayout:isRefreshEnabled").intercept { chain ->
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
        }.onFailure { XposedCompat.logD("[$HOME26_TAG] disable refresh layout failed: ${errorSummary(it)}") }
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
        mod.hook(showMethod).setId("$HOME26_TAG:feed:showFeedHeadFragment").intercept { chain ->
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
            !Modifier.isStatic(method.modifiers) && method.returnType == Void.TYPE && when (method.name) {
                BaiduHomeCardHookPoints.HIDE_FEED_LIST_METHOD -> {
                    // 国内 13.39.7 去掉了 ListLoadStatus，三星 13.39.2 仍保留该参数。
                    val types = method.parameterTypes
                    types.firstOrNull() == Boolean::class.javaPrimitiveType &&
                        (types.size == 1 || types.size == 2 && types[1].isEnum)
                }
                "onViewCreated" -> method.parameterTypes.contentEquals(arrayOf(View::class.java, Bundle::class.java))
                else -> false
            }
        }.forEach { method ->
            method.isAccessible = true
            mod.hook(method).setId("$HOME26_TAG:feed:scrollCompat:${method.name}").intercept { chain ->
                if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                val result = chain.proceed()
                val fragmentView = runCatching { invokeNoArg(chain.thisObject, "getView") as? View }.getOrNull()
                    ?: return@intercept result
                compat.attach(fragmentView)
                result
            }
            count++
        }
        return count
    }
}
