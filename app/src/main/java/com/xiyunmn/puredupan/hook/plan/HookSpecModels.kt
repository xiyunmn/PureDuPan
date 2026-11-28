package com.xiyunmn.puredupan.hook.plan

import com.xiyunmn.puredupan.hook.config.SettingsSnapshot

internal data class DerivedSettings(
    val hasMemberCardCustomizeOption: Boolean,
    val hasHomeCustomizeOption: Boolean,
    val hasFilePageCustomizeOption: Boolean,
    val hasDownloadPageCustomizeOption: Boolean,
    val hasSearchPageCustomizeOption: Boolean,
    val hasMyPageCustomizeOption: Boolean,
)

internal data class HookSpec(
    val id: String,
    val enabled: (PlanContext, SettingsSnapshot, DerivedSettings) -> Boolean,
    val featureKey: String? = null,
    val install: (ClassLoader) -> Unit,
) {
    fun isFeatureAvailableFor(context: PlanContext): Boolean {
        val key = featureKey ?: return true
        return context.isFeatureAvailable(key)
    }
}

internal class PlanContext(
    private val host: HookPlanHostContext,
) {
    val hostId: String = host.hostId
    val isMain: Boolean = host.isMain
    val isPushService: Boolean = host.isPushService
    val supportsOemPushHook: Boolean = host.supportsOemPushHook
    val isHome26: Boolean = host.homeUiMode == com.xiyunmn.puredupan.hook.host.HomeUiMode.HOME26

    fun isFeatureAvailable(featureKey: String): Boolean {
        return host.isFeatureAvailable(featureKey)
    }
}
