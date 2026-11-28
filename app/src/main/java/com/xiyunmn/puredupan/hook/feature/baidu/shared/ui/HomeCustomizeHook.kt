package com.xiyunmn.puredupan.hook.feature.baidu.shared.ui

import android.view.View
import android.view.ViewGroup
import com.xiyunmn.puredupan.hook.config.runtime.HookSettings
import com.xiyunmn.puredupan.hook.core.HookState
import com.xiyunmn.puredupan.hook.core.XposedCompat
import com.xiyunmn.puredupan.hook.feature.baidu.shared.runtime.BaiduFeatureRuntime
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.home25.Home25Feed
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.home25.Home25Recent
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.home25.Home25SaveCardData
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.home25.Home25SaveCardRendering
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.home25.Home25TopBar
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.home25.hasHome25EnabledOption
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.home25.isSaveCardVerticalLayoutEnabled
import com.xiyunmn.puredupan.hook.runtime.HotReloadFailures
import com.xiyunmn.puredupan.hook.runtime.ModuleLifetime
import java.lang.ref.WeakReference
import java.util.ArrayList

/** 协调 Home25 及国际版首页定制的安装与热重载。 */
object HomeCustomizeHook {
    private val hookState = HookState()

    /** 只交接宿主对象和 JDK 类型，包装容器由新代重新创建。 */
    fun exportState(): ArrayList<Array<Any?>> = arrayListOf<Array<Any?>>().also { targets ->
        Home25Feed.exportState(targets)
        Home25SaveCardRendering.exportState(targets)
        Home25Recent.exportState(targets)
    }

    fun prepareState(targets: List<Array<Any?>>, cl: ClassLoader) {
        Home25Recent.prepareState(targets, cl)
    }

    fun restoreState(targets: List<Array<Any?>>, cl: ClassLoader) {
        if (ModuleLifetime.isRetiring) return
        val mod = XposedCompat.module ?: return
        for (target in targets) {
            when (target.firstOrNull()) {
                Home25Recent.RECENT_STATE_TARGET -> {
                    val model = (target.getOrNull(1) as? WeakReference<*>)?.get() ?: continue
                    val source = target.getOrNull(2) as? List<*> ?: continue
                    Home25Recent.restoreSource(model, source)
                }
                Home25Feed.FEED_ROOT_TARGET -> {
                    val root = target.getOrNull(1) as? View ?: continue
                    Home25Feed.restoreRoot(root)
                }
                Home25SaveCardRendering.SAVE_CARD_TARGET -> {
                    Home25SaveCardRendering.restoreCard(
                        mod, cl, target.getOrNull(1) as? ViewGroup, target.getOrNull(2),
                    )
                }
            }
        }
    }

    internal fun disposeForReload(failures: HotReloadFailures) {
        Home25TopBar.disposeForReload()
        Home25SaveCardRendering.disposeForReload(failures)
        Home25Feed.disposeForReload(failures)
        Home25Recent.disposeForReload()
        Home25SaveCardData.disposeForReload()
        HomeRecommendSectionHideHook.disposeForReload()
    }

    internal fun hook(cl: ClassLoader) {
        if (!hasHome25EnabledOption()) {
            XposedCompat.log("[HomeCustomizeHook] skipped: config disabled")
            return
        }
        val independentHookCount = Home25Recent.hookSize(cl) +
            HomeRecommendSectionHideHook.hook(cl) + Home25TopBar.hookTopPromotionRequests(cl)
        if (!hookState.markInstalled()) return

        try {
            var installedCount = independentHookCount
            installedCount += Home25TopBar.hook(cl)
            installedCount += Home25Recent.hookRecentCardDataUseCase(cl)
            installedCount += Home25SaveCardData.hookSaveCardViewModel(cl)
            installedCount += hookSaveCardVerticalLayout(cl)
            installedCount += Home25Feed.hook(cl)
            installedCount += Home25TopBar.hookStartupHomeBannerPreload(cl)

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

    private fun hookSaveCardVerticalLayout(cl: ClassLoader): Int {
        if (!isSaveCardVerticalLayoutEnabled() || HookSettings.isHomeSaveSectionHidden) return 0
        val mod = XposedCompat.module ?: return 0
        val points = BaiduFeatureRuntime.currentHomeCustomizeHookPoints()
        val viewHooks = Home25SaveCardRendering.hookCardViews(mod, cl, points.saveCardViewClassNames)
        val dataHookCount = Home25SaveCardData.hookExpansion(mod, cl, points.saveCardViewModelClassNames)
        val count = viewHooks.count + dataHookCount +
            Home25SaveCardRendering.hookHorizontalTouch(mod, cl, viewHooks.horizontalGroupClassNames)
        if (count > 0) {
            XposedCompat.log("[HomeCustomizeHook] save card vertical layout hooks installed: count=$count")
        }
        return count
    }
}
