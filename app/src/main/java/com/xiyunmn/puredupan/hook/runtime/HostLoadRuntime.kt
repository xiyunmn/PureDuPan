package com.xiyunmn.puredupan.hook.runtime

import com.xiyunmn.puredupan.hook.config.SettingsSnapshot
import com.xiyunmn.puredupan.hook.core.XposedCompat
import com.xiyunmn.puredupan.hook.feature.baidu.shared.startup.SystemStartupSplashHook
import com.xiyunmn.puredupan.hook.dexkit.DexKitCacheWarmUp
import com.xiyunmn.puredupan.hook.dexkit.DexKitHostContext
import com.xiyunmn.puredupan.hook.host.HomeUiMode
import com.xiyunmn.puredupan.hook.host.HostDexKitRuntimeInfo
import com.xiyunmn.puredupan.hook.host.HostProfile
import com.xiyunmn.puredupan.hook.host.HostPackages
import com.xiyunmn.puredupan.hook.host.HostRuntimeState
import com.xiyunmn.puredupan.hook.host.HostRegistry
import com.xiyunmn.puredupan.hook.plan.HookInstallPlan
import com.xiyunmn.puredupan.hook.plan.HookInstallPlanner

internal class HostLoadSession(
    private val host: HostProfile,
) {
    val hostId: String get() = host.id
    val packageName: String get() = host.packageName

    fun shouldHandleProcess(processName: String): Boolean =
        HookInstallPlanner.shouldHandleProcess(host, processName)

    fun shouldInstallAttachHook(processName: String): Boolean =
        HookInstallPlanner.shouldInstallAttachHook(host, processName)

    fun postAttachPlan(
        processName: String,
        settings: SettingsSnapshot,
        homeUiMode: HomeUiMode = HomeUiMode.LEGACY_HOME25,
    ): HookInstallPlan =
        HookInstallPlanner.postAttachPlan(
            host = host,
            processName = processName,
            settings = settings,
            homeUiMode = homeUiMode,
        )

    fun startDexKitWarmUp(
        processName: String,
        settings: SettingsSnapshot,
        classLoader: ClassLoader,
        onWarmUpFinished: (() -> Unit)? = null,
        immediate: Boolean = false,
    ) {
        DexKitCacheWarmUp.startIfNeeded(
            host = DexKitHostContext.from(HostDexKitRuntimeInfo.from(host)),
            settings = settings,
            processName = processName,
            classLoader = classLoader,
            onWarmUpFinished = onWarmUpFinished,
            immediate = immediate,
        )
    }
}

internal object HostLoadRuntime {
    fun handlesProcess(processName: String): Boolean =
        (processName == HostPackages.SYSTEM_UI && android.os.Build.VERSION.SDK_INT >= 31) ||
        HostRegistry.supportedPackageNames.any { packageName ->
            HostRegistry.resolveByPackageName(packageName)?.shouldHandleProcess(processName) == true
        }

    fun installSystemUiIfTarget(
        packageName: String,
        processName: String,
        cl: ClassLoader,
        application: android.app.Application? = null,
        onApplicationReady: ((android.app.Application) -> Unit)? = null,
    ): Boolean {
        if (packageName != HostPackages.SYSTEM_UI || processName != HostPackages.SYSTEM_UI) return false
        XposedCompat.setCurrentPackageName(packageName)
        SystemStartupSplashHook.hook(cl, application, onApplicationReady)
        return true
    }

    fun resolve(packageName: String): HostLoadSession? {
        return HostRuntimeState.profileForPackage(packageName)?.let(::HostLoadSession)
    }
}
