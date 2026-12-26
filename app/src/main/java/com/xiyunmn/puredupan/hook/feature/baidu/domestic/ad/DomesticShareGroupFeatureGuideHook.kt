package com.xiyunmn.puredupan.hook.feature.baidu.domestic.ad

import com.xiyunmn.puredupan.hook.config.runtime.HookSettings
import com.xiyunmn.puredupan.hook.core.XposedCompat
import com.xiyunmn.puredupan.hook.runtime.ModuleLifetime
import com.xiyunmn.puredupan.hook.symbols.baidu.domestic.BaiduDomesticHookPoints

/** 仅跳过群聊功能介绍，后续提示仍由 ShareListActivity 按原有顺序处理。 */
internal object DomesticShareGroupFeatureGuideHook {
    private var installed = false

    @Synchronized
    fun hook(cl: ClassLoader) {
        if (installed || !HookSettings.isShareGroupFeatureGuideBlocked) return
        val module = XposedCompat.module ?: return
        val decision = BaiduDomesticHookPoints.shareGroupGuideDecision(cl) ?: return
        module.hook(decision).setId("DomesticShareGroupFeatureGuideHook:decision").intercept { chain ->
            if (!ModuleLifetime.isRetiring && HookSettings.isShareGroupFeatureGuideBlocked) false
            else chain.proceed()
        }
        installed = true
        XposedCompat.logD("[DomesticShareGroupFeatureGuideHook] hook INSTALLED: ${decision.name}")
    }
}
