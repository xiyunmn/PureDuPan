package com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.home25

import com.xiyunmn.puredupan.hook.config.runtime.HookSettings
import com.xiyunmn.puredupan.hook.core.HookState
import com.xiyunmn.puredupan.hook.core.XposedCompat
import com.xiyunmn.puredupan.hook.feature.baidu.shared.runtime.BaiduFeatureRuntime
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeHostViewAccess.errorSummary
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeRecentItemLimitDexKitResolver
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeRecentScrollRangeResolver
import com.xiyunmn.puredupan.hook.runtime.ModuleLifetime
import java.lang.ref.WeakReference
import java.lang.reflect.Method
import java.util.ArrayList
import java.util.WeakHashMap

/** 管理最近列表的来源、裁剪与尺寸调整。 */
internal object Home25Recent {
    private const val EXPECT_KT_CLASS = "com.mars.united.core.architecture.ExpectKt"
    private const val EXPECT_SUCCESS_METHOD = "success"
    private const val RECENT_METHODS_TARGET = "home:recent-methods-v1"
    const val RECENT_STATE_TARGET = "home:recent-state-v1"

    private val recentItemLimitHookState = HookState()
    private val recentScrollRangeHookState = HookState()
    private val recentLimitForCall = ThreadLocal<List<*>?>()
    @Volatile
    private var recentMethodSets = emptyList<HomeRecentItemLimitDexKitResolver.ResolvedMethods>()
    private val recentSources = WeakHashMap<Any, ArrayList<Any?>>()

    fun hookSize(cl: ClassLoader): Int =
        hookRecentCardItemLimit(cl) + hookRecentScrollRange(cl)

    fun exportState(targets: MutableList<Array<Any?>>) {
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

    fun restoreSource(model: Any, source: List<*>) {
        synchronized(recentSources) { recentSources[model] = ArrayList(source) }
        if (HookSettings.isHomeRecentSectionHidden) return
        val methods = recentMethodSets.firstOrNull { it.source.declaringClass.isInstance(model) } ?: return
        // 热重载后即使关闭条数自定义或改回默认 3 条，也以有效上限回写还原旧代 UI 状态。
        rewriteRecentItems(model, methods, source.take(effectiveRecentLimit()))
    }

    fun disposeForReload() {
        recentLimitForCall.remove()
        synchronized(recentSources) { recentSources.clear() }
        recentMethodSets = emptyList()
    }

    fun hookRecentCardDataUseCase(cl: ClassLoader): Int {
        if (!HookSettings.isHomeRecentSectionHidden) return 0
        val mod = XposedCompat.module ?: return 0
        val classNames = BaiduFeatureRuntime.currentHomeCustomizeHookPoints().recentCardDataUseCaseClassNames.distinct()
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

    private fun isRecentCardDataUseCaseInvokeMethod(method: Method): Boolean =
        method.returnType == Any::class.java &&
            method.parameterTypes.size == 2 &&
            ArrayList::class.java.isAssignableFrom(method.parameterTypes[0]) &&
            method.parameterTypes[1].name == "kotlin.coroutines.Continuation"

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
                    val limited = source?.take(effectiveRecentLimit())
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
                    "limit=${effectiveRecentLimit()}",
            )
            methodSets.size * 3
        } catch (t: Throwable) {
            recentItemLimitHookState.reset()
            XposedCompat.logW("[HomeCustomizeHook] recent item limit hook failed: ${errorSummary(t)}")
            0
        }
    }

    private fun rewriteRecentItems(
        model: Any?,
        methods: HomeRecentItemLimitDexKitResolver.ResolvedMethods,
        items: List<*>,
    ) {
        runCatching { methods.cacheWriter.invoke(model, items) }.onFailure { error ->
            XposedCompat.logW("[HomeCustomizeHook] recent cache rewrite failed: ${errorSummary(error)}")
        }
        runCatching { methods.stateWriter.invoke(model, items) }.onFailure { error ->
            XposedCompat.logW("[HomeCustomizeHook] recent state rewrite failed: ${errorSummary(error)}")
        }
    }

    private fun hookRecentScrollRange(cl: ClassLoader): Int {
        if (!isRecentScrollRangeAdjustmentEnabled()) return 0
        if (!BaiduFeatureRuntime.currentHomeCustomizeHookPoints().supportsRecentScrollRangeAdjustment) return 0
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
                    XposedCompat.logD("[HomeCustomizeHook] recent scroll range updated: topHeight=$height")
                    Unit
                }.getOrElse { error ->
                    XposedCompat.logW("[HomeCustomizeHook] recent scroll range update failed: ${errorSummary(error)}")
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
            XposedCompat.logW("[HomeCustomizeHook] recent scroll range hook failed: ${errorSummary(t)}")
            0
        }
    }
}
