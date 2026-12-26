package com.xiyunmn.puredupan.hook.feature.baidu.shared.video

import com.xiyunmn.puredupan.hook.config.runtime.HookSettings
import com.xiyunmn.puredupan.hook.core.XposedCompat
import com.xiyunmn.puredupan.hook.feature.baidu.shared.runtime.BaiduFeatureRuntime
import com.xiyunmn.puredupan.hook.symbols.baidu.shared.BaiduVideoSoundEffectHookPoints as Points
import io.github.libxposed.api.XposedModule

/** 横竖屏面板与播放进度观察者共用试听判断，音效参数仍由宿主播放器应用。 */
internal object BaiduVideoSoundEffectUnlockHook {
    private const val TAG = "BaiduVideoSoundEffectUnlockHook"
    private var trialInstalled = false
    private var restoreInstalled = false

    @Synchronized
    fun hook(cl: ClassLoader) {
        if (!HookSettings.isVideoSoundEffectUnlockEnabled) return
        val module = XposedCompat.module ?: return
        if (!trialInstalled) {
            val trial = Points.trialCheck(cl)
            if (trial == null) {
                XposedCompat.logW("[$TAG] sound effect trial check missing or ambiguous")
                return
            }
            module.hook(trial).setId("$TAG:trial").intercept { chain ->
                if (HookSettings.isVideoSoundEffectUnlockEnabled) false else chain.proceed()
            }
            trialInstalled = true
            XposedCompat.logD("[$TAG] hook INSTALLED: ${trial.declaringClass.name}.${trial.name}")
        }
        if (!restoreInstalled && !BaiduFeatureRuntime.isCurrentIntlHost()) {
            restoreInstalled = installSavedEffect(module, cl)
        }
    }

    /** 新版国内系在换片时会重置为普通音效。沿用宿主的功能开关、当前账号偏好与枚举转换。 */
    private fun installSavedEffect(module: XposedModule, cl: ClassLoader): Boolean {
        val saved = Points.savedEffect(cl) ?: return false
        module.hook(saved.last).setId("$TAG:restore").intercept { chain ->
            if (!HookSettings.isVideoSoundEffectUnlockEnabled) return@intercept chain.proceed()
            runCatching { saved.readCurrent() }.getOrNull() ?: chain.proceed()
        }
        XposedCompat.logD("[$TAG] hook INSTALLED: ${saved.last.declaringClass.name}.${saved.last.name}")
        return true
    }
}
