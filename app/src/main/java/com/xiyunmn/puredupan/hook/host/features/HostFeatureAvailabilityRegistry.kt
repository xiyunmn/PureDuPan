package com.xiyunmn.puredupan.hook.host.features

import com.xiyunmn.puredupan.hook.config.model.FeatureAvailabilityState
import com.xiyunmn.puredupan.hook.config.model.FeatureAvailabilityStatus
import com.xiyunmn.puredupan.hook.host.HostRegistry
import com.xiyunmn.puredupan.hook.host.HomeUiMode
import com.xiyunmn.puredupan.hook.host.HomeUiModeRuntime

internal object HostFeatureAvailabilityRegistry {
    private val fullStatus = FeatureAvailabilityStatus(
        state = FeatureAvailabilityState.FULL,
    )

    private val disabledStatus = FeatureAvailabilityStatus(
        state = FeatureAvailabilityState.DISABLED,
    )

    fun featureStatusMapFor(
        packageName: String,
        homeUiMode: HomeUiMode? = null,
    ): Map<String, FeatureAvailabilityStatus> {
        val availableKeys = HostRegistry.resolveByPackageName(packageName)
            ?.capabilities
            ?.features
            ?.availableKeys
            .orEmpty()
        return HostRegistry.supportedFeatureKeys.associateWith { featureKey ->
            val allowedByHost = featureKey in availableKeys
            val allowedByHomeUi = homeUiMode == null ||
                HomeUiModeRuntime.isFeatureAllowedForMode(featureKey, homeUiMode)
            if (allowedByHost && allowedByHomeUi) fullStatus else disabledStatus
        }
    }
}
