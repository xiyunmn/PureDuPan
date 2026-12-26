package com.xiyunmn.puredupan.hook.host.features

import com.xiyunmn.puredupan.hook.config.model.FeatureAvailabilityState
import com.xiyunmn.puredupan.hook.config.model.FeatureAvailabilityStatus
import com.xiyunmn.puredupan.hook.config.model.FeatureKeys
import com.xiyunmn.puredupan.hook.host.HomeFeaturePolicy
import com.xiyunmn.puredupan.hook.host.HomeUiMode
import com.xiyunmn.puredupan.hook.host.HostRegistry
import com.xiyunmn.puredupan.hook.symbols.baidu.domestic.BaiduDomesticHookPoints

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
        classLoader: ClassLoader? = null,
    ): Map<String, FeatureAvailabilityStatus> {
        val availableKeys = HostRegistry.resolveByPackageName(packageName)
            ?.capabilities
            ?.features
            ?.availableKeys
            .orEmpty()
        return HostRegistry.supportedFeatureKeys.associateWith { featureKey ->
            val allowedByHost = featureKey in availableKeys
            val allowedByHomeUi = homeUiMode == null ||
                HomeFeaturePolicy.isAllowed(featureKey, homeUiMode)
            // 包级迁移和跨宿主备份保留配置，运行时只对具备群聊引导入口的版本开放。
            when {
                !allowedByHost || !allowedByHomeUi -> disabledStatus
                featureKey == FeatureKeys.KEY_BLOCK_SHARE_GROUP_FEATURE_GUIDE && classLoader != null &&
                    BaiduDomesticHookPoints.shareGroupGuideDecision(classLoader) == null -> disabledStatus
                else -> fullStatus
            }
        }
    }
}
