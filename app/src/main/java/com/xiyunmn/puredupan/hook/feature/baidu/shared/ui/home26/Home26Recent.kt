package com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.home26

import android.view.ViewGroup
import com.xiyunmn.puredupan.hook.core.XposedCompat
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeHostViewAccess.errorSummary
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeHostViewAccess.findFieldInHierarchy
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeHostViewAccess.invokeNoArg
import com.xiyunmn.puredupan.hook.runtime.ModuleLifetime
import com.xiyunmn.puredupan.hook.symbols.baidu.shared.BaiduHome26HookPoints
import java.lang.ref.WeakReference
import java.lang.reflect.Modifier
import java.util.ArrayList
import java.util.WeakHashMap

internal object Home26Recent {
    const val RECENT_STATE_TARGET = "home26:recent-state-v1"

    private val recentLimitForCall = ThreadLocal<List<*>?>()
    private val recentRewriting = ThreadLocal<Boolean>()
    private val recentSources = WeakHashMap<Any, ArrayList<Any?>>()

    fun exportState(targets: MutableList<Array<Any?>>) {
        synchronized(recentSources) {
            recentSources.forEach { (model, source) ->
                targets += arrayOf<Any?>(RECENT_STATE_TARGET, WeakReference(model), ArrayList(source))
            }
        }
    }

    fun restoreState(target: Array<Any?>) {
        val model = (target.getOrNull(1) as? WeakReference<*>)?.get() ?: return
        val source = target.getOrNull(2) as? List<*> ?: return
        synchronized(recentSources) { recentSources[model] = ArrayList(source) }
        if (isRecentSaveCardHidden()) return
        // 热重载后即使关闭了条数自定义，也按原生 3 条回写以还原旧代状态。
        rewriteRecentItems(model, source.take(effectiveRecentLimit()))
    }

    fun restorePageHeight(card: ViewGroup) {
        if (!isRecentSaveCardHidden()) syncRecentPageHeight(card)
    }

    fun disposeForReload() {
        recentLimitForCall.remove()
        recentRewriting.remove()
        synchronized(recentSources) { recentSources.clear() }
    }

    fun hook(cl: ClassLoader, recordCardTarget: (ViewGroup) -> Unit): Int {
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
                val limit = effectiveRecentLimit()
                val limited = source.take(limit)
                val previous = recentLimitForCall.get()
                recentLimitForCall.set(limited)
                return try {
                    val result = proceed()
                    // 防止 ART 内联私有方法导致截断参数拦截落空，结束后显式回写完整条数。
                    if (model != null && previous == null) {
                        rewriteRecentItems(model, limited)
                        XposedCompat.logD {
                            "[$HOME26_TAG] recent rewrite: source=${source.size}, limited=${limited.size}, limit=$limit"
                        }
                    }
                    result
                } finally {
                    if (previous == null) recentLimitForCall.remove() else recentLimitForCall.set(previous)
                }
            }

            if (onRequestSuccess != null) {
                mod.hook(onRequestSuccess).setId("$HOME26_TAG:recentVm:onRequestSuccess").intercept { chain ->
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
                mod.hook(lambdaMethod).setId("$HOME26_TAG:recentVm:${lambdaMethod.name}").intercept { chain ->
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
                mod.hook(method).setId("$HOME26_TAG:recentVm:$label").intercept { chain ->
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

        val cardClass = XposedCompat.findClassOrNull(BaiduHome26HookPoints.HOME26_SAVE_CARD_VIEW, cl)
        cardClass?.let { XposedCompat.findMethodOrNull(it, "applyRecentState") }?.let { applyRecent ->
            mod.hook(applyRecent).setId("$HOME26_TAG:saveCard:applyRecentState").intercept { chain ->
                if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                val result = chain.proceed()
                if (isRecentItemLimitCustomized() && !isRecentSaveCardHidden()) {
                    (chain.thisObject as? ViewGroup)?.let { card ->
                        recordCardTarget(card)
                        syncRecentPageHeight(card)
                    }
                }
                result
            }
            count++
        }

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
            mod.hook(emitMethod).setId("$HOME26_TAG:saveCard:recentObserverEmit").intercept { chain ->
                if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                val result = chain.proceed()
                if (isRecentItemLimitCustomized() && !isRecentSaveCardHidden()) {
                    val card = runCatching { ownerField.get(chain.thisObject) as? ViewGroup }.getOrNull()
                    val state = chain.args.firstOrNull()
                    if (card != null && state != null) {
                        val size = runCatching { (invokeNoArg(state, "getRecentList") as? List<*>)?.size ?: 0 }
                            .getOrDefault(0)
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
            }.onFailure { XposedCompat.logW("[$HOME26_TAG] rewrite recent cache failed: ${errorSummary(it)}") }
            runCatching {
                XposedCompat.findMethodOrNull(model.javaClass, "updateNewStateByData", List::class.java)
                    ?.invoke(model, items)
            }.onFailure { XposedCompat.logW("[$HOME26_TAG] rewrite recent state failed: ${errorSummary(it)}") }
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
            val limit = effectiveRecentLimit()
            val itemHeight = Home26SaveCardRendering.itemHeightPx(card)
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
            Home26SaveCardRendering.applyCustomPageItemsHeight(card, page = 0, count = clamped, limit = limit)
        }.onFailure { XposedCompat.logD("[$HOME26_TAG] sync recent page height failed: ${errorSummary(it)}") }
    }
}
