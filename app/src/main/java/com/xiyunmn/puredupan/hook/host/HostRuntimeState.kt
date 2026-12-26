package com.xiyunmn.puredupan.hook.host

import android.content.Context
import com.xiyunmn.puredupan.hook.config.model.FeatureAvailabilityStatus
import com.xiyunmn.puredupan.hook.config.model.MemberCardLayoutMode
import com.xiyunmn.puredupan.hook.core.XposedCompat
import com.xiyunmn.puredupan.hook.host.features.HostFeatureAvailabilityRegistry

internal object HostRuntimeState {
    fun supportedPackageNames(): Set<String> {
        return HostRegistry.supportedPackageNames
    }

    fun profileForPackage(packageName: String): HostProfile? {
        return HostRegistry.resolveByPackageName(packageName)
    }

    fun hostIdForPackage(packageName: String): String? {
        return profileForPackage(packageName)?.id
    }

    fun isSupportedPackage(packageName: String): Boolean {
        return profileForPackage(packageName) != null
    }

    fun isSamsungPackage(packageName: String): Boolean {
        return hostIdForPackage(packageName)?.endsWith("samsung") == true
    }

    fun featureStatusMapFor(context: Context): Map<String, FeatureAvailabilityStatus> {
        val mode = HomeUiModeRuntime.currentMode(context, context.classLoader)
        return HostFeatureAvailabilityRegistry.featureStatusMapFor(context.packageName, mode, context.classLoader)
    }

    fun featureStatusMapForPackage(packageName: String): Map<String, FeatureAvailabilityStatus> {
        return HostFeatureAvailabilityRegistry.featureStatusMapFor(packageName)
    }

    private fun capabilitiesFor(context: Context): HostCapabilities {
        return capabilitiesForPackage(context.packageName)
    }

    private fun capabilitiesForPackage(packageName: String): HostCapabilities {
        return HostRegistry.resolveByPackageName(packageName)?.capabilities ?: HostCapabilities()
    }

    private fun currentUiHookPoints(): HostUiHookPoints {
        return XposedCompat.currentPackageName()
            ?.let(::capabilitiesForPackage)
            ?.uiHookPoints
            ?: HostUiHookPoints()
    }

    private fun currentStartupHookPoints(): HostStartupHookPoints {
        return XposedCompat.currentPackageName()
            ?.let(::capabilitiesForPackage)
            ?.startupHookPoints
            ?: HostStartupHookPoints()
    }

    fun currentMainActivityClassName(): String? {
        return currentUiHookPoints().mainActivityClassName
    }

    fun currentMainActivityPresenterClassName(): String? {
        return currentUiHookPoints().mainActivityPresenterClassName
    }

    fun currentAboutMeActivityClassName(): String? {
        return currentUiHookPoints().aboutMeActivityClassName
    }

    fun currentAboutMeActivityClassNames(): List<String> {
        val hookPoints = currentUiHookPoints()
        return listOfNotNull(
            hookPoints.aboutMeActivityClassName,
            hookPoints.newAboutMeActivityClassName,
        ).distinct()
    }

    fun currentPopupResponseClassName(): String? {
        return currentUiHookPoints().popupResponseClassName
    }

    fun currentNewHomeFabFragmentClassName(): String? {
        return currentUiHookPoints().newHomeFabFragmentClassName
    }

    fun currentSettingsImageResultHostActivityClassNames(): List<String> {
        return currentUiHookPoints().settingsImageResultHostActivityClassNames
    }

    fun currentStableActivityClassNames(): List<String> {
        return XposedCompat.currentPackageName()
            ?.let(::capabilitiesForPackage)
            ?.dexKit
            ?.stableActivityClassNames
            .orEmpty()
    }

    fun currentHomeCustomizeHookPoints(): HomeCustomizeHookPoints {
        return currentUiHookPoints().homeCustomize
    }

    fun currentHotStartSplashLifecycleManagerClassName(): String? {
        return currentStartupHookPoints().hotStartSplashLifecycleManagerClassName
    }

    fun currentHotStartSplashBackgroundResumeAdStartMethodName(): String? {
        return currentStartupHookPoints().hotStartSplashBackgroundResumeAdStartMethodName
    }

    fun supportsDexKit(packageName: String): Boolean {
        return !capabilitiesForPackage(packageName).dexKit.targetRegistryId.isNullOrBlank()
    }

    fun dexKitRuntimeInfoForPackage(packageName: String): HostDexKitRuntimeInfo? {
        return HostRegistry.resolveByPackageName(packageName)?.let(HostDexKitRuntimeInfo::from)
    }

    fun showDexKitStatusInSettings(context: Context): Boolean {
        return capabilitiesFor(context).dexKit.showStatusInSettings
    }

    fun memberCardLayoutModeFor(context: Context): MemberCardLayoutMode {
        return capabilitiesFor(context).settings.memberCardLayoutMode
    }

    fun primarySplashAdFeatureKeyFor(context: Context): String? {
        return primarySplashAdFeatureKeyForPackage(context.packageName)
    }

    fun primarySplashAdFeatureKeyForPackage(packageName: String): String? {
        return capabilitiesForPackage(packageName).settings.primarySplashAdFeatureKey
    }

    fun skinConfigClassNameFor(context: Context): String? {
        return capabilitiesFor(context).uiHookPoints.skinConfigClassName
    }

    fun deviceFingerprintFor(context: Context): Map<String, Any?> {
        return capabilitiesFor(context)
            .diagnostics
            .deviceFingerprintCollector
            ?.collect(context)
            .orEmpty()
    }

    fun canonicalPackageNameOrSelf(packageName: String): String {
        return HostRegistry.resolveByPackageName(packageName)?.packageName ?: packageName
    }
}
