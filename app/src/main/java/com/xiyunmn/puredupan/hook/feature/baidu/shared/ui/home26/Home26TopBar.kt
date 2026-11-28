package com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.home26

import android.app.Application
import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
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

internal object Home26TopBar {
    private const val SET_SEARCH_TEXT_METHOD = "setSearchText"

    private val applyingTopBarLock = ThreadLocal<Boolean>()
    private val mainHandler = Handler(Looper.getMainLooper())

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
                        if (collapse != null) applyTopBarLockState(collapse)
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
                        (chain.args.firstOrNull() as? ViewGroup)?.let(::applyTopBarLockState)
                    }
                    result
                }
                count++
            }

            XposedCompat.findMethodOrNull(collapseClass, "setLayoutMaxHeight")?.let { method ->
                mod.hook(method).setId("$HOME26_TAG:collapseSearchbox:setLayoutMaxHeight").intercept { chain ->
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
                                applyTopBarLockState(view)
                            }
                        }
                    }
                    result
                }
                count++
            }
        }

        val home26Class = XposedCompat.findClassOrNull(BaiduHome26HookPoints.HOME26_FRAGMENT, cl)
        home26Class?.let { XposedCompat.findMethodOrNull(it, "setFeedContentTranslationY", View::class.java) }?.let { method ->
            mod.hook(method).setId("$HOME26_TAG:home26Fragment:setFeedContentTranslationY").intercept { chain ->
                if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                val result = chain.proceed()
                if (isTopBarLockEnabled() && HookSettings.isHomeTopBarLockedCompact) {
                    val contentView = chain.args.firstOrNull() as? View
                    if (contentView != null) {
                        val root = contentView.parent as? ViewGroup
                        val collapse = root?.let { findHostView<ViewGroup>(it, "home26ai_searchbox_layout") }
                        val targetY = collapse?.let {
                            runCatching { invokeNoArg(it, "getCollapseMinHeight") as? Int }.getOrNull()
                        } ?: fallbackCompactTopBarHeightPx(contentView.context)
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
