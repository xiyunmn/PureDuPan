package com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.home25

import android.app.Application
import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.xiyunmn.puredupan.hook.config.runtime.HookSettings
import com.xiyunmn.puredupan.hook.core.XposedCompat
import com.xiyunmn.puredupan.hook.feature.baidu.shared.runtime.BaiduFeatureRuntime
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeHostViewAccess.collapseView
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeHostViewAccess.findFieldInHierarchy
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeHostViewAccess.hideSearchPlaceholderBindingView
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeSearchWordsResolver
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeTopPromotionBindingsResolver
import com.xiyunmn.puredupan.hook.runtime.ModuleLifetime
import java.lang.ref.WeakReference
import java.lang.reflect.Method

/** 控制顶部推广、搜索框和工具栏。 */
internal object Home25TopBar {
    private const val SET_SEARCH_TEXT_METHOD = "setSearchText"
    private const val HOME25_TOP_CONTAINER_ID = "home25ai_v1"
    private const val HOME25_CONTENT_ID = "home25ai_content"
    private const val HOME25_SEARCHBOX_CONTENT_ID = "searchbox_content"

    private val topPromotionRequestHooks = mutableSetOf<Method>()
    private val mainHandler = Handler(Looper.getMainLooper())

    fun hook(cl: ClassLoader): Int {
        return hookTopBannerView(cl) +
            hookHomeSearchPlaceholderText(cl) +
            hookSearchWordsSource(cl) +
            hookHomeToolbarRenderEntry(cl) +
            hookHomeToolbarRootLayout(cl) +
            hookSearchboxAigcAnimation(cl)
    }

    @Synchronized
    fun disposeForReload() {
        mainHandler.removeCallbacksAndMessages(null)
        topPromotionRequestHooks.clear()
    }

    @Synchronized
    fun hookTopPromotionRequests(cl: ClassLoader): Int {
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
        val searchboxFragmentClassName = BaiduFeatureRuntime.currentHomeCustomizeHookPoints().searchboxFragmentClassName
        if (searchboxFragmentClassName == null) {
            XposedCompat.log("[HomeCustomizeHook] HomeSearchboxFragment host capability missing")
            return 0
        }
        val clazz = XposedCompat.findClassOrNull(searchboxFragmentClassName, cl) ?: run {
            XposedCompat.log("[HomeCustomizeHook] HomeSearchboxFragment class NOT FOUND")
            return 0
        }
        val method = XposedCompat.findMethodOrNull(clazz, "initBanner") ?: run {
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
        val points = BaiduFeatureRuntime.currentHomeCustomizeHookPoints()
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
                if (isSearchPlaceholderHidden()) null else chain.proceed()
            }
            count += 1

            val onViewCreated = XposedCompat.findMethodOrNull(
                clazz, "onViewCreated", View::class.java, Bundle::class.java,
            )
            if (onViewCreated != null) {
                mod.hook(onViewCreated).setId("HomeCustomizeHook:hookHomeSearchPlaceholderText:onViewCreated").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    val result = chain.proceed()
                    if (isSearchPlaceholderHidden() && hideSearchPlaceholderBindingView(chain.thisObject)) {
                        XposedCompat.logD("[HomeCustomizeHook] $className.onViewCreated placeholder collapsed")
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
            if (isSearchPlaceholderHidden()) null else chain.proceed()
        }
        XposedCompat.log("[HomeCustomizeHook] search words source installed: ${method.declaringClass.name}.${method.name}")
        return 1
    }

    private fun hookHomeToolbarRenderEntry(cl: ClassLoader): Int {
        if (!isHomeToolbarHidden()) return 0
        val mod = XposedCompat.module ?: return 0
        val toolbarFragmentClasses = BaiduFeatureRuntime.currentHomeCustomizeHookPoints().toolbarFragmentClassNames.distinct()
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

            XposedCompat.findMethodOrNull(
                clazz, "onCreateView", LayoutInflater::class.java, ViewGroup::class.java, Bundle::class.java,
            )?.let { onCreateView ->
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
            }

            XposedCompat.findMethodOrNull(
                clazz, "onViewCreated", View::class.java, Bundle::class.java,
            )?.let { onViewCreated ->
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
            }
        }
        return count
    }

    private fun hookHomeToolbarRootLayout(cl: ClassLoader): Int {
        if (!isHomeToolbarHidden()) return 0
        val mod = XposedCompat.module ?: return 0
        val rootFragmentClasses = BaiduFeatureRuntime.currentHomeCustomizeHookPoints().homeRootFragmentClassNames.distinct()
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

            XposedCompat.findMethodOrNull(
                clazz, "onCreateView", LayoutInflater::class.java, ViewGroup::class.java, Bundle::class.java,
            )?.let { onCreateView ->
                mod.hook(onCreateView).setId("HomeCustomizeHook:hookHomeToolbarRootLayout:onCreateView").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    val result = chain.proceed()
                    adjustHomeToolbarRootLayout(result as? View)
                    result
                }
                count += 1
            }

            XposedCompat.findMethodOrNull(
                clazz, "onViewCreated", View::class.java, Bundle::class.java,
            )?.let { onViewCreated ->
                mod.hook(onViewCreated).setId("HomeCustomizeHook:hookHomeToolbarRootLayout:onViewCreated").intercept { chain ->
                    if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                    val result = chain.proceed()
                    adjustHomeToolbarRootLayout(chain.args.firstOrNull() as? View)
                    result
                }
                count += 1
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
            (typeName.endsWith("\$SearchWord") && typeName.contains("FHHomeTitleViewModel"))
    }

    private fun hookSearchboxAigcAnimation(cl: ClassLoader): Int {
        if (!HookSettings.isHomeSearchAigcIconHidden) return 0
        val mod = XposedCompat.module ?: return 0
        var count = 0
        val searchboxFragmentClassName = BaiduFeatureRuntime.currentHomeCustomizeHookPoints().searchboxFragmentClassName
            ?: return 0
        val clazz = XposedCompat.findClassOrNull(searchboxFragmentClassName, cl) ?: return 0
        val method = XposedCompat.findMethodOrNull(clazz, "startSearchBoxAnim") ?: return 0
        mod.hook(method).setId("HomeCustomizeHook:hookSearchboxAigcAnimation:method").intercept { chain ->
            if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
            if (!HookSettings.isHomeCustomizeEnabled || !HookSettings.isHomeSearchAigcIconHidden) {
                chain.proceed()
            } else {
                XposedCompat.logD("[HomeCustomizeHook] HomeSearchboxFragment.startSearchBoxAnim blocked")
                getBindingObject(chain.thisObject)
            }
        }
        count += 1

        XposedCompat.findMethodOrNull(clazz, "onViewCreated", View::class.java, Bundle::class.java)?.let { onViewCreated ->
            mod.hook(onViewCreated).setId("HomeCustomizeHook:hookSearchboxAigcAnimation:onViewCreated").intercept { chain ->
                if (ModuleLifetime.isRetiring) return@intercept chain.proceed()
                val result = chain.proceed()
                if (HookSettings.isHomeCustomizeEnabled && HookSettings.isHomeSearchAigcIconHidden) {
                    hideSearchboxAigcBindingViews(chain.thisObject)
                    XposedCompat.logD("[HomeCustomizeHook] HomeSearchboxFragment.onViewCreated aigc views collapsed")
                }
                result
            }
            count += 1
        }
        return count
    }

    /** 隐藏首页工具栏后同步调整并仅追加一次主线程布局后校准，避免多层嵌套 post。 */
    private fun adjustHomeToolbarRootLayout(root: View?) {
        if (ModuleLifetime.isRetiring || !isHomeToolbarHidden() || root == null) return
        adjustHomeToolbarRootLayoutNow(root)
        val rootRef = WeakReference(root)
        mainHandler.post {
            if (ModuleLifetime.isRetiring || !isHomeToolbarHidden()) return@post
            val view = rootRef.get() ?: return@post
            runCatching { adjustHomeToolbarRootLayoutNow(view) }
        }
    }

    private fun adjustHomeToolbarRootLayoutNow(root: View) {
        if (!isHomeToolbarHidden()) return
        val resources = root.resources ?: return
        val packageName = root.context?.packageName ?: return

        BaiduFeatureRuntime.currentHomeCustomizeHookPoints().toolbarViewIdNames.forEach { idName ->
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

        topContainer.requestLayout()
        val targetTranslationY = searchbox.bottom + topContainer.paddingBottom
        if (targetTranslationY <= 0) return
        if (content.translationY != targetTranslationY.toFloat()) {
            content.translationY = targetTranslationY.toFloat()
            content.requestLayout()
            (content.parent as? ViewGroup)?.requestLayout()
            XposedCompat.logD("[HomeCustomizeHook] home content offset collapsed: $targetTranslationY")
        }
    }

    fun hookStartupHomeBannerPreload(cl: ClassLoader): Int {
        if (!isTopPromotionHidden()) return 0
        val mod = XposedCompat.module ?: return 0
        val points = BaiduFeatureRuntime.currentHomeCustomizeHookPoints()
        val home25aiContextCompanionClassName = points.home25aiContextCompanionClassName
        val loadHomeBannerMethodName = points.loadHomeBannerMethodName
        if (home25aiContextCompanionClassName == null || loadHomeBannerMethodName == null) {
            XposedCompat.log("[HomeCustomizeHook] Home25ai banner preload host capabilities missing")
            return 0
        }
        val clazz = XposedCompat.findClassOrNull(home25aiContextCompanionClassName, cl) ?: return 0
        val method = XposedCompat.findMethodOrNull(clazz, loadHomeBannerMethodName, Context::class.java) ?: return 0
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
}
