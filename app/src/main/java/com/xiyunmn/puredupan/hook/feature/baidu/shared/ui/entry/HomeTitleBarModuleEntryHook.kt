package com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.entry

import com.xiyunmn.puredupan.hook.config.runtime.HookSettings
import com.xiyunmn.puredupan.hook.core.XposedCompat
import com.xiyunmn.puredupan.hook.feature.baidu.shared.runtime.BaiduFeatureRuntime
import com.xiyunmn.puredupan.hook.host.HomeUiModeRuntime
import com.xiyunmn.puredupan.hook.symbols.baidu.shared.BaiduHome26HookPoints

internal object HomeTitleBarModuleEntryHook {
    private const val TAG = "HomeTitleBarModuleEntryHook"
    private const val HOME26_TAG = "HomeTitleBarModuleEntryHook:home26"

    fun hook(cl: ClassLoader) {
        val isHome26 = HomeUiModeRuntime.isHome26(HookSettings.appContext(), cl)
        val fragmentClassName = if (isHome26) {
            BaiduHome26HookPoints.HOME26_SEARCHBOX_FRAGMENT
        } else {
            BaiduFeatureRuntime
                .currentHomeCustomizeHookPoints()
                .searchboxFragmentClassName
        }
        if (fragmentClassName == null) {
            XposedCompat.log("[$TAG] HomeSearchboxFragment host capability missing")
            return
        }
        val tag = if (isHome26) HOME26_TAG else TAG
        SharedHomeTitleBarModuleEntryInstaller.hook(cl, tag, fragmentClassName)
    }
}
