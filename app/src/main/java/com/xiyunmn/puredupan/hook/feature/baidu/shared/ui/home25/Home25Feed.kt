package com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.home25

import android.content.Context
import android.os.Bundle
import android.view.View
import android.widget.FrameLayout
import com.xiyunmn.puredupan.hook.config.runtime.HookSettings
import com.xiyunmn.puredupan.hook.core.XposedCompat
import com.xiyunmn.puredupan.hook.feature.baidu.shared.runtime.BaiduFeatureRuntime
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeFeedScrollCompat
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeHostViewAccess.collapseView
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeHostViewAccess.createCollapsedFrameLayout
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeHostViewAccess.fragmentContext
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeHostViewAccess.invokeNoArg
import com.xiyunmn.puredupan.hook.runtime.HotReloadFailures
import com.xiyunmn.puredupan.hook.runtime.ModuleLifetime
import com.xiyunmn.puredupan.hook.symbols.baidu.shared.BaiduHomeCardHookPoints
import io.github.libxposed.api.XposedModule
import java.lang.reflect.Method

/** 控制 Feed 卡片展示与原生滚动范围，管理已接管的 Feed 根视图。 */
internal object Home25Feed {
    const val FEED_ROOT_TARGET = "home:feed-root"

    private val scrollCompats = mutableListOf<HomeFeedScrollCompat>()

    fun hook(cl: ClassLoader): Int {
        return hookNativeFeedScrollRange(cl) +
            hookHomeStoryCardRenderEntry(cl) +
            hookHomeHeaderCardRenderEntries(cl)
    }

    fun exportState(targets: MutableList<Array<Any?>>) {
        scrollCompats.flatMap { it.exportRoots() }.distinct().forEach { root ->
            targets += arrayOf<Any?>(FEED_ROOT_TARGET, root)
        }
    }

    fun restoreRoot(root: View) {
        scrollCompats.forEach { it.attach(root) }
    }

    fun disposeForReload(failures: HotReloadFailures) {
        scrollCompats.forEach { compat -> failures.run("home: feed scroll") { compat.disposeForReload() } }
        scrollCompats.clear()
    }

    private fun hookNativeFeedScrollRange(cl: ClassLoader): Int {
        if (!isRecentScrollRangeAdjustmentEnabled() && !isSavedHistoryExpansionEnabled() &&
            !HookSettings.isHomeRecommendSectionHidden
        ) return 0
        if (!BaiduFeatureRuntime.currentHomeCustomizeHookPoints().supportsRecentScrollRangeAdjustment) return 0
        val mod = XposedCompat.module ?: return 0
        val compat = HomeFeedScrollCompat.install(cl) ?: return 0
        scrollCompats += compat
        var count = 1
        if (BaiduFeatureRuntime.isCurrentIntlHost()) count += compat.hookHeadOnlyScrollRange()
        BaiduFeatureRuntime.currentHomeCustomizeHookPoints().feedFragmentClassNames.distinct().forEach { className ->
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
                    val fragmentView = runCatching { invokeNoArg(chain.thisObject, "getView") as? View }.getOrNull()
                        ?: return@intercept result
                    compat.attach(fragmentView)
                    result
                }
                count++
            }
        }
        if (count > 0) {
            XposedCompat.log("[HomeCustomizeHook] native feed scroll range hooks installed: count=$count")
        }
        return count
    }

    private fun hookHomeStoryCardRenderEntry(cl: ClassLoader): Int {
        if (!HookSettings.isHomeMemoriesSectionHidden) return 0
        val mod = XposedCompat.module ?: return 0
        val points = BaiduFeatureRuntime.currentHomeCustomizeHookPoints()
        val className = points.storyCardRenderContextClassName
        val methodName = points.storyCardRenderMethodName
        if (className == null || methodName == null) {
            XposedCompat.log("[HomeCustomizeHook] story card render host capability missing")
            return 0
        }
        val clazz = XposedCompat.findClassOrNull(className, cl) ?: return 0
        val methods = clazz.declaredMethods.filter { method ->
            method.name == methodName && isHomeStoryCardRenderMethod(method)
        }
        if (methods.isEmpty()) return 0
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

    private fun isHomeStoryCardRenderMethod(method: Method): Boolean =
        FrameLayout::class.java.isAssignableFrom(method.returnType) &&
            method.parameterTypes.any { Context::class.java.isAssignableFrom(it) }

    private fun hookHomeHeaderCardRenderEntries(cl: ClassLoader): Int {
        val mod = XposedCompat.module ?: return 0
        val points = BaiduFeatureRuntime.currentHomeCustomizeHookPoints()
        val feedFragmentClasses = points.feedFragmentClassNames.distinct()
        if (feedFragmentClasses.isEmpty()) return 0

        var count = 0
        feedFragmentClasses.forEach { className ->
            val clazz = XposedCompat.findClassOrNull(className, cl) ?: return@forEach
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
        mod: XposedModule,
        clazz: Class<*>,
        methodName: String?,
        enabled: () -> Boolean,
        label: String,
        blockBeforeCreate: Boolean,
    ): Int {
        if (methodName == null || !enabled()) return 0
        val methods = clazz.declaredMethods.filter { method ->
            method.name == methodName && View::class.java.isAssignableFrom(method.returnType)
        }
        if (methods.isEmpty()) return 0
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
}
