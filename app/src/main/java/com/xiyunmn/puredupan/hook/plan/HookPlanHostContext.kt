package com.xiyunmn.puredupan.hook.plan

import com.xiyunmn.puredupan.hook.host.HomeUiMode
import com.xiyunmn.puredupan.hook.host.HomeUiModeRuntime
import com.xiyunmn.puredupan.hook.host.HostProfile

internal data class HookPlanHostContext(
    val hostId: String,
    val catalogId: String?,
    val isMain: Boolean,
    val isPushService: Boolean,
    val homeUiMode: HomeUiMode,
    private val supportsOemPushHookForHost: Boolean,
    private val availableFeatureKeys: Set<String>,
) {
    val supportsOemPushHook: Boolean =
        supportsOemPushHookForHost && (isMain || isPushService)

    fun isFeatureAvailable(featureKey: String): Boolean {
        return featureKey in availableFeatureKeys &&
            HomeUiModeRuntime.isFeatureAllowedForMode(featureKey, homeUiMode)
    }

    companion object {
        fun from(
            host: HostProfile,
            processName: String,
            homeUiMode: HomeUiMode = HomeUiMode.LEGACY_HOME25,
        ): HookPlanHostContext {
            return HookPlanHostContext(
                hostId = host.id,
                catalogId = host.capabilities.hooks.catalogId,
                isMain = host.isMainProcess(processName),
                isPushService = host.isPushServiceProcess(processName),
                homeUiMode = homeUiMode,
                supportsOemPushHookForHost = host.capabilities.hooks.supportsOemPushHook,
                availableFeatureKeys = host.capabilities.features.availableKeys,
            )
        }
    }
}
