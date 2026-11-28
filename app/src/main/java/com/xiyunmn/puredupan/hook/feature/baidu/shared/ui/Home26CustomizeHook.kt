package com.xiyunmn.puredupan.hook.feature.baidu.shared.ui

import com.xiyunmn.puredupan.hook.core.HookState
import com.xiyunmn.puredupan.hook.core.XposedCompat
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.home26.HOME26_TAG
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.home26.Home26Feed
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.home26.Home26Recent
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.home26.Home26SaveCardData
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.home26.Home26SaveCardRendering
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.home26.Home26TopBar
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.home26.hasHome26EnabledOption
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.home26.isRecentSaveCardHidden
import com.xiyunmn.puredupan.hook.runtime.HotReloadFailures
import com.xiyunmn.puredupan.hook.runtime.ModuleLifetime
import java.util.ArrayList

/** 百度网盘 Home26（home26ai）首页定制入口。 */
internal object Home26CustomizeHook {
    private val hookState = HookState()

    /** 仅交接宿主视图与源列表，不跨代持有旧代回调对象。 */
    fun exportState(): ArrayList<Array<Any?>> = arrayListOf<Array<Any?>>().also { targets ->
        Home26Feed.exportState(targets)
        Home26SaveCardRendering.exportState(targets)
        Home26Recent.exportState(targets)
    }

    fun restoreState(targets: List<Array<Any?>>, cl: ClassLoader) {
        if (ModuleLifetime.isRetiring) return
        for (target in targets) {
            when (target.firstOrNull()) {
                Home26Feed.FEED_ROOT_TARGET,
                Home26Feed.REFRESH_LAYOUT_TARGET -> Home26Feed.restoreState(target)
                Home26Recent.RECENT_STATE_TARGET -> Home26Recent.restoreState(target)
                Home26SaveCardRendering.SAVE_CARD_TARGET -> {
                    Home26SaveCardRendering.restoreState(target)?.let(Home26Recent::restorePageHeight)
                }
            }
        }
    }

    fun disposeForReload(failures: HotReloadFailures) {
        // 先拆除宿主视图与绑定，再释放各子模块内存与线程状态。
        Home26SaveCardRendering.disposeForReload(failures)
        Home26Feed.disposeForReload(failures)
        Home26TopBar.disposeForReload()
        Home26Recent.disposeForReload()
        Home26SaveCardData.disposeForReload()
    }

    fun hook(cl: ClassLoader) {
        if (!hasHome26EnabledOption()) {
            XposedCompat.log("[$HOME26_TAG] skipped: config disabled")
            return
        }
        if (!hookState.markInstalled()) return

        try {
            var count = 0
            count += Home26TopBar.hook(cl)
            count += Home26Feed.hook(cl)
            count += Home26Recent.hook(cl, Home26SaveCardRendering::recordRecentTarget)
            count += hookSaveAndLinkCard(cl)

            if (count == 0) {
                XposedCompat.log("[$HOME26_TAG] no hooks installed")
                hookState.reset()
                return
            }
            XposedCompat.log("[$HOME26_TAG] hooks INSTALLED: count=$count")
        } catch (t: Throwable) {
            hookState.reset()
            XposedCompat.logW("[$HOME26_TAG] FAILED: ${t.message}")
            XposedCompat.log(t)
        }
    }

    private fun hookSaveAndLinkCard(cl: ClassLoader): Int {
        if (isRecentSaveCardHidden()) return 0
        val mod = XposedCompat.module ?: return 0
        return Home26SaveCardRendering.hook(mod, cl) + Home26SaveCardData.hook(mod, cl)
    }
}
