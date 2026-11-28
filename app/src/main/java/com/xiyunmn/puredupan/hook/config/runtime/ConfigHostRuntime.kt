package com.xiyunmn.puredupan.hook.config.runtime

import android.content.Context
import com.xiyunmn.puredupan.hook.config.model.FeatureAvailabilityStatus
import com.xiyunmn.puredupan.hook.host.HostRuntimeState

internal object ConfigHostRuntime {
    private const val HOST_ID_SUFFIX_INTL = "_intl"

    fun supportedPackageNames(): Set<String> {
        return HostRuntimeState.supportedPackageNames()
    }

    fun featureStatusMapFor(context: Context): Map<String, FeatureAvailabilityStatus> {
        return HostRuntimeState.featureStatusMapFor(context)
    }

    fun featureStatusMapForPackage(packageName: String): Map<String, FeatureAvailabilityStatus> {
        return HostRuntimeState.featureStatusMapForPackage(packageName)
    }

    fun supportsDexKit(packageName: String): Boolean {
        return HostRuntimeState.supportsDexKit(packageName)
    }

    fun canonicalPackageNameOrSelf(packageName: String): String {
        return HostRuntimeState.canonicalPackageNameOrSelf(packageName)
    }

    fun isIntlHost(packageName: String): Boolean {
        return HostRuntimeState.hostIdForPackage(packageName)?.endsWith(HOST_ID_SUFFIX_INTL) == true
    }
}
