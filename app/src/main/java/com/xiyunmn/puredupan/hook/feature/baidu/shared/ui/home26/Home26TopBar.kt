package com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.home26

import android.app.Application
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.widget.FrameLayout
import com.xiyunmn.puredupan.hook.config.runtime.HookSettings
import com.xiyunmn.puredupan.hook.core.XposedCompat
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeHostViewAccess.collapseView
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeHostViewAccess.errorSummary
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeHostViewAccess.findFieldInHierarchy
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeHostViewAccess.findHostView
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeHostViewAccess.hideSearchPlaceholderBindingView
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeHostViewAccess.invokeNoArg
import com.xiyunmn.puredupan.hook.runtime.ModuleLifetime
import com.xiyunmn.puredupan.hook.symbols.baidu.shared.BaiduHome26HookPoints
import java.lang.ref.WeakReference
import java.lang.reflect.Modifier
import java.util.WeakHashMap

internal object Home26TopBar {
    private const val SET_SEARCH_TEXT_METHOD = "setSearchText"
    private const val PREF_METRICS_SIGNATURE = "home26_topbar_metrics_sig_v1"
    private const val PREF_METRICS_MIN_WIDTH = "home26_topbar_min_width_v1"
    private const val PREF_METRICS_MAX_WIDTH = "home26_topbar_max_width_v1"

    private data class CachedMetrics(val signature: String, val minWidth: Int, val maxWidth: Int)

    private val applyingTopBarLock = ThreadLocal<Boolean>()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val preDrawGuards = WeakHashMap<View, Pair<WeakReference<ViewTreeObserver>, ViewTreeObserver.OnPreDrawListener>>()
    @Volatile
    private var memoryMetrics: CachedMetrics? = null

    fun hook(cl: ClassLoader): Int {
        var count = 0
        count += hookTopPromotion(cl)
        count += hookTopBarMorphologyLock(cl)
        count += hookSearchPlaceholder(cl)
        return count
    }

    fun disposeForReload() {
        mainHandler.removeCallbacksAndMessages(null)
        applyingTopBarLock.remove()
        synchronized(preDrawGuards) {
            preDrawGuards.values.toList().forEach { (observerRef, listener) ->
                runCatching {
                    observerRef.get()?.takeIf { it.isAlive }?.removeOnPreDrawListener(listener)
                }
            }
            preDrawGuards.clear()
        }
        memoryMetrics = null
    }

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
                mod.hook(method).setId("$HOME26_TAG:topBannerHelper:$name").intercept { chain ->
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
            mod.hook(initBanner).setId("$HOME26_TAG:searchbox:initBanner").intercept { chain ->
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
            mod.hook(method).setId("$HOME26_TAG:topImgView:${method.name}").intercept { chain ->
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
            mod.hook(loadHomeBanner).setId("$HOME26_TAG:context:loadHomeBanner").intercept { chain ->
                if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                val ctx = chain.args.firstOrNull() as? Context
                if (isTopPromotionHidden() && ctx is Application) null else chain.proceed()
            }
            count++
        }
        return count
    }

    private fun hookTopBarMorphologyLock(cl: ClassLoader): Int {
        if (!isTopBarLockEnabled()) return 0
        val mod = XposedCompat.module ?: return 0
        var count = 0

        val comboClass = XposedCompat.findClassOrNull(BaiduHome26HookPoints.HOME26_COMBO_SCROLL_LAYOUT, cl)
        if (comboClass != null) {
            comboClass.declaredMethods.firstOrNull { method ->
                method.name == "onNestedPreScroll" &&
                    !Modifier.isStatic(method.modifiers) &&
                    method.parameterTypes.size == 5
            }?.apply { isAccessible = true }?.let { method ->
                mod.hook(method).setId("$HOME26_TAG:comboScroll:onNestedPreScroll").intercept { chain ->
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
                mod.hook(method).setId("$HOME26_TAG:comboScroll:startSnap").intercept { chain ->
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
                mod.hook(method).setId("$HOME26_TAG:comboScroll:onFinishInflateLambda").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    val result = chain.proceed()
                    if (isTopBarLockEnabled()) {
                        val combo = chain.args.firstOrNull() as? ViewGroup
                        val collapse = combo?.let { findHostView<ViewGroup>(it, "home26ai_searchbox_layout") }
                        if (collapse != null) {
                            syncMeasuredMetrics(collapse)
                            applyTopBarLockState(collapse)
                        }
                    }
                    result
                }
                count++
            }
        }

        val collapseClass = XposedCompat.findClassOrNull(BaiduHome26HookPoints.HOME26_COLLAPSE_SEARCHBOX_LAYOUT, cl)
        if (collapseClass != null) {
            collapseClass.declaredMethods.firstOrNull { method ->
                Modifier.isStatic(method.modifiers) &&
                    method.name.startsWith("onFinishInflate\$lambda") &&
                    method.parameterTypes.size == 1 &&
                    method.parameterTypes[0] == collapseClass
            }?.apply { isAccessible = true }?.let { method ->
                mod.hook(method).setId("$HOME26_TAG:collapseSearchbox:onFinishInflateLambda").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    val result = chain.proceed()
                    if (isTopBarLockEnabled()) {
                        (chain.args.firstOrNull() as? ViewGroup)?.let { collapse ->
                            // 宿主 onFinishInflate$lambda 读取 searchboxLayout.width 可能受提前锁定影响，用容器宽减边距纠正并缓存。
                            syncMeasuredMetrics(collapse)
                            applyTopBarLockState(collapse)
                        }
                    }
                    result
                }
                count++
            }

            XposedCompat.findMethodOrNull(collapseClass, "setLayoutMaxHeight")?.let { method ->
                mod.hook(method).setId("$HOME26_TAG:collapseSearchbox:setLayoutMaxHeight").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    if (!isTopBarLockEnabled()) return@intercept chain.proceed()
                    val collapse = chain.thisObject as? ViewGroup
                    if (HookSettings.isHomeTopBarLockedCompact) {
                        collapse?.let {
                            primeCachedMetrics(it)
                            applyTopBarLockState(it)
                            installFirstFramePreDrawGuard(it)
                        }
                        null
                    } else {
                        val result = chain.proceed()
                        collapse?.let {
                            primeCachedMetrics(it)
                            applyTopBarLockState(it)
                            installFirstFramePreDrawGuard(it)
                        }
                        result
                    }
                }
                count++
            }

            XposedCompat.findMethodOrNull(collapseClass, "setCollapseHeight", Int::class.javaPrimitiveType!!)?.let { method ->
                mod.hook(method).setId("$HOME26_TAG:collapseSearchbox:setCollapseHeight").intercept { chain ->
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
                mod.hook(method).setId("$HOME26_TAG:collapseSearchbox:onScroll").intercept { chain ->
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
                mod.hook(method).setId("$HOME26_TAG:collapseSearchbox:bizAnimationCollapseHeight").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    if (isTopBarLockEnabled()) null else chain.proceed()
                }
                count++
            }

            XposedCompat.findMethodOrNull(collapseClass, "configurationChange")?.let { method ->
                mod.hook(method).setId("$HOME26_TAG:collapseSearchbox:configurationChange").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    val result = chain.proceed()
                    if (isTopBarLockEnabled()) {
                        val viewRef = WeakReference(chain.thisObject as? ViewGroup)
                        mainHandler.post {
                            val view = viewRef.get() ?: return@post
                            if (!ModuleLifetime.isRetiring && isTopBarLockEnabled()) {
                                syncMeasuredMetrics(view)
                                applyTopBarLockState(view)
                            }
                        }
                    }
                    result
                }
                count++
            }
        }

        // 在 HomeSearchboxFragment.onViewCreated（progressChangeListener 注册完毕后、首帧绘制前）同步一次，确保内部控件缩放立即就位。
        val searchboxFragmentClass = XposedCompat.findClassOrNull(BaiduHome26HookPoints.HOME26_SEARCHBOX_FRAGMENT, cl)
        searchboxFragmentClass?.let {
            XposedCompat.findMethodOrNull(it, "onViewCreated", View::class.java, Bundle::class.java)
        }?.let { onViewCreated ->
            mod.hook(onViewCreated).setId("$HOME26_TAG:searchbox:onViewCreatedTopBarLock").intercept { chain ->
                if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                val result = chain.proceed()
                if (isTopBarLockEnabled()) {
                    val root = chain.args.firstOrNull() as? ViewGroup
                    val collapse = root?.let { view ->
                        if (view.javaClass.name == BaiduHome26HookPoints.HOME26_COLLAPSE_SEARCHBOX_LAYOUT) view
                        else findHostView<ViewGroup>(view, "home26ai_searchbox_layout")
                    }
                    collapse?.let {
                        primeCachedMetrics(it)
                        applyTopBarLockState(it)
                        installFirstFramePreDrawGuard(it)
                    }
                }
                result
            }
            count++
        }

        val home26Class = XposedCompat.findClassOrNull(BaiduHome26HookPoints.HOME26_FRAGMENT, cl)
        home26Class?.let { XposedCompat.findMethodOrNull(it, "setFeedContentTranslationY", View::class.java) }?.let { method ->
            mod.hook(method).setId("$HOME26_TAG:home26Fragment:setFeedContentTranslationY").intercept { chain ->
                if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                val result = chain.proceed()
                if (isTopBarLockEnabled()) {
                    val contentView = chain.args.firstOrNull() as? View
                    if (contentView != null) {
                        val root = contentView.parent as? ViewGroup
                        val collapse = root?.let { findHostView<ViewGroup>(it, "home26ai_searchbox_layout") }
                        val targetY = if (HookSettings.isHomeTopBarLockedCompact) {
                            collapse?.let {
                                runCatching { invokeNoArg(it, "getCollapseMinHeight") as? Int }.getOrNull()
                            } ?: fallbackCompactTopBarHeightPx(contentView.context)
                        } else {
                            collapse?.let {
                                runCatching { invokeNoArg(it, "getCollapseMaxHeight") as? Int }.getOrNull()
                            } ?: 0
                        }
                        if (targetY > 0 && contentView.translationY != targetY.toFloat()) {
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

    /** 首次无缓存或屏幕尺寸变化时，在首帧绘制前拦截一次并完成真实尺寸测量与重排，避免先闪现错位帧。 */
    private fun installFirstFramePreDrawGuard(collapseLayout: ViewGroup) {
        if (ModuleLifetime.isRetiring) return
        val observer = collapseLayout.viewTreeObserver?.takeIf { it.isAlive } ?: return
        val collapseRef = WeakReference(collapseLayout)
        val listener = object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                val view = collapseRef.get()
                removePreDrawGuard(view, this)
                if (ModuleLifetime.isRetiring || view == null || !isTopBarLockEnabled()) return true
                val changed = syncMeasuredMetrics(view)
                val layoutAdjusted = applyTopBarLockState(view)
                // 若刚刚修正了尺寸/宽度，跳过本次未对齐帧，让下一次布局直接绘制正确形态。
                return !(changed || layoutAdjusted)
            }
        }
        synchronized(preDrawGuards) {
            preDrawGuards.remove(collapseLayout)?.let { (oldRef, oldListener) ->
                runCatching { oldRef.get()?.takeIf { it.isAlive }?.removeOnPreDrawListener(oldListener) }
            }
            preDrawGuards[collapseLayout] = WeakReference(observer) to listener
        }
        observer.addOnPreDrawListener(listener)
    }

    private fun removePreDrawGuard(view: View?, listener: ViewTreeObserver.OnPreDrawListener) {
        synchronized(preDrawGuards) {
            val entry = if (view != null) preDrawGuards.remove(view) else null
            entry?.first?.get()?.takeIf { it.isAlive }?.removeOnPreDrawListener(entry.second)
            runCatching { view?.viewTreeObserver?.takeIf { it.isAlive }?.removeOnPreDrawListener(listener) }
        }
    }

    /** 命中与当前屏幕签名一致的记忆尺寸时，在 onCreateView 阶段直接预填 mMinWidth/mMaxWidth，实现首帧零延迟。 */
    private fun primeCachedMetrics(collapseLayout: ViewGroup): Boolean {
        return runCatching {
            val metrics = readCachedMetrics(collapseLayout.context ?: return false) ?: return false
            applyMetricsToCollapse(collapseLayout, metrics.minWidth, metrics.maxWidth)
        }.getOrDefault(false)
    }

    /** 基于布局真实宽度（collapse.width - margins）独立计算展开宽度，防止提前锁定单行时反向污染 mMaxWidth。 */
    private fun syncMeasuredMetrics(collapseLayout: ViewGroup): Boolean {
        return runCatching {
            val totalWidth = collapseLayout.width
            if (totalWidth <= 0) return false
            val spaceView = invokeNoArg(collapseLayout, "getMSearchboxMinSpace") as? View ?: return false
            val searchboxLayout = invokeNoArg(collapseLayout, "getMSearchboxLayout") as? View ?: return false
            val minW = spaceView.width
            val margins = (searchboxLayout.layoutParams as? ViewGroup.MarginLayoutParams)
                ?.let { it.leftMargin + it.rightMargin } ?: 0
            val maxW = totalWidth - collapseLayout.paddingLeft - collapseLayout.paddingRight - margins
            if (minW <= 0 || maxW <= 0 || maxW < minW) return false
            saveCachedMetrics(collapseLayout.context, minW, maxW)
            applyMetricsToCollapse(collapseLayout, minW, maxW)
        }.getOrDefault(false)
    }

    private fun applyMetricsToCollapse(collapseLayout: ViewGroup, minW: Int, maxW: Int): Boolean {
        val searchboxLayout = invokeNoArg(collapseLayout, "getMSearchboxLayout") as? View ?: return false
        val prevMin = findFieldInHierarchy(searchboxLayout.javaClass) { it.name == "mMinWidth" }
            ?.getInt(searchboxLayout) ?: 0
        val prevMax = findFieldInHierarchy(searchboxLayout.javaClass) { it.name == "mMaxWidth" }
            ?.getInt(searchboxLayout) ?: 0
        findFieldInHierarchy(collapseLayout.javaClass) { it.name == "mCollapseMinWidth" }
            ?.setInt(collapseLayout, minW)
        findFieldInHierarchy(collapseLayout.javaClass) { it.name == "mCollapseMaxWidth" }
            ?.setInt(collapseLayout, maxW)
        if (prevMin != minW || prevMax != maxW) {
            XposedCompat.findMethodOrNull(
                searchboxLayout.javaClass,
                "setCollapseDistance",
                Int::class.javaPrimitiveType!!,
                Int::class.javaPrimitiveType!!,
            )?.invoke(searchboxLayout, minW, maxW)
            return true
        }
        return false
    }

    private fun applyTopBarLockState(collapseLayout: ViewGroup): Boolean {
        if (applyingTopBarLock.get() == true) return false
        applyingTopBarLock.set(true)
        var layoutChanged = false
        try {
            runCatching {
                val compact = HookSettings.isHomeTopBarLockedCompact
                val minH = invokeNoArg(collapseLayout, "getCollapseMinHeight") as? Int ?: return false
                val maxH = invokeNoArg(collapseLayout, "getCollapseMaxHeight") as? Int ?: return false
                val targetHeight = if (compact) minH else maxH
                val targetProgress = if (compact) 0f else 1f

                val lp = collapseLayout.layoutParams
                if (lp == null) {
                    collapseLayout.layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        targetHeight,
                    )
                    layoutChanged = true
                } else if (lp.height != targetHeight) {
                    lp.height = targetHeight
                    collapseLayout.layoutParams = lp
                    layoutChanged = true
                }
                findFieldInHierarchy(collapseLayout.javaClass) { it.name == "mProgressVal" }
                    ?.setFloat(collapseLayout, targetProgress)
                findFieldInHierarchy(collapseLayout.javaClass) { it.name == "mLastHeight" }
                    ?.setInt(collapseLayout, targetHeight)
                findFieldInHierarchy(collapseLayout.javaClass) { it.name == "currentOffset" }
                    ?.set(collapseLayout, targetHeight)

                val searchboxLayout = invokeNoArg(collapseLayout, "getMSearchboxLayout") as? View
                if (searchboxLayout != null) {
                    var minW = findFieldInHierarchy(searchboxLayout.javaClass) { it.name == "mMinWidth" }
                        ?.getInt(searchboxLayout) ?: 0
                    var maxW = findFieldInHierarchy(searchboxLayout.javaClass) { it.name == "mMaxWidth" }
                        ?.getInt(searchboxLayout) ?: 0
                    if ((minW <= 0 || maxW <= 0) && primeCachedMetrics(collapseLayout)) {
                        minW = findFieldInHierarchy(searchboxLayout.javaClass) { it.name == "mMinWidth" }
                            ?.getInt(searchboxLayout) ?: 0
                        maxW = findFieldInHierarchy(searchboxLayout.javaClass) { it.name == "mMaxWidth" }
                            ?.getInt(searchboxLayout) ?: 0
                    }
                    // 仅在具备有效宽高区间（实测或同签名缓存命中）时调用 disposeProgress，避免把宽度写成 0px。
                    if (minW > 0 && maxW > 0) {
                        val beforeW = searchboxLayout.layoutParams?.width
                        val beforeH = searchboxLayout.layoutParams?.height
                        XposedCompat.findMethodOrNull(
                            searchboxLayout.javaClass, "disposeProgress", Float::class.javaPrimitiveType!!,
                        )?.invoke(searchboxLayout, targetProgress)
                        val afterW = searchboxLayout.layoutParams?.width
                        val afterH = searchboxLayout.layoutParams?.height
                        if (beforeW != afterW || beforeH != afterH) {
                            layoutChanged = true
                        }
                    } else if (!compact) {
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
                XposedCompat.logD("[$HOME26_TAG] apply top bar lock state failed: ${errorSummary(error)}")
            }
        } finally {
            applyingTopBarLock.remove()
        }
        return layoutChanged
    }

    private fun readCachedMetrics(context: Context): CachedMetrics? {
        val signature = metricsSignature(context) ?: return null
        memoryMetrics?.takeIf { it.signature == signature }?.let { return it }
        val appCtx = HookSettings.appContext() ?: context.applicationContext ?: context
        val prefs = HookSettings.getModuleStatePrefs(appCtx)
        if (prefs.getString(PREF_METRICS_SIGNATURE, null) != signature) return null
        val minW = prefs.getInt(PREF_METRICS_MIN_WIDTH, 0)
        val maxW = prefs.getInt(PREF_METRICS_MAX_WIDTH, 0)
        if (minW <= 0 || maxW <= 0 || maxW < minW) return null
        return CachedMetrics(signature, minW, maxW).also { memoryMetrics = it }
    }

    private fun saveCachedMetrics(context: Context?, minW: Int, maxW: Int) {
        if (context == null || minW <= 0 || maxW <= 0 || maxW < minW) return
        val signature = metricsSignature(context) ?: return
        val current = memoryMetrics
        if (current != null && current.signature == signature &&
            current.minWidth == minW && current.maxWidth == maxW
        ) return
        memoryMetrics = CachedMetrics(signature, minW, maxW)
        val appCtx = HookSettings.appContext() ?: context.applicationContext ?: context
        HookSettings.getModuleStatePrefs(appCtx).edit()
            .putString(PREF_METRICS_SIGNATURE, signature)
            .putInt(PREF_METRICS_MIN_WIDTH, minW)
            .putInt(PREF_METRICS_MAX_WIDTH, maxW)
            .apply()
        XposedCompat.logD("[$HOME26_TAG] top bar metrics cached: minW=$minW, maxW=$maxW, sig=$signature")
    }

    @Suppress("DEPRECATION")
    private fun metricsSignature(context: Context): String? {
        val res = context.resources ?: return null
        val dm = res.displayMetrics ?: return null
        val cfg = res.configuration ?: return null
        val appCtx = HookSettings.appContext() ?: context.applicationContext ?: context
        val versionCode = runCatching {
            val info = appCtx.packageManager.getPackageInfo(appCtx.packageName, 0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode else info.versionCode.toLong()
        }.getOrDefault(-1L)
        return "$versionCode|${dm.widthPixels}|${dm.densityDpi}|${cfg.orientation}"
    }

    private fun fallbackCompactTopBarHeightPx(context: Context): Int {
        val statusBarId = context.resources.getIdentifier("status_bar_height", "dimen", "android")
        val statusBarHeight = if (statusBarId != 0) context.resources.getDimensionPixelSize(statusBarId) else 0
        val compactPx = (50f * context.resources.displayMetrics.density + 0.5f).toInt()
        return compactPx + statusBarHeight
    }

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
            mod.hook(getWords).setId("$HOME26_TAG:titleVm:getSearchWordsContent").intercept { chain ->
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
                mod.hook(setSearchText).setId("$HOME26_TAG:searchbox:setSearchText").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    if (isSearchPlaceholderHidden()) null else chain.proceed()
                }
                count++
            }
            XposedCompat.findMethodOrNull(
                searchboxClass, "onViewCreated", View::class.java, Bundle::class.java,
            )?.let { onViewCreated ->
                mod.hook(onViewCreated).setId("$HOME26_TAG:searchbox:onViewCreatedPlaceholder").intercept { chain ->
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
}
