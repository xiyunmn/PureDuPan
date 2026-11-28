package com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.home26

import com.xiyunmn.puredupan.hook.config.runtime.HookSettings

internal const val HOME26_TAG = "Home26CustomizeHook"
internal const val NATIVE_RECENT_ITEM_LIMIT = 3
internal const val NATIVE_SAVE_ITEM_LIMIT = 3
internal const val NATIVE_LINK_ITEM_LIMIT = 1

internal fun effectiveRecentLimit(): Int =
    if (isRecentItemLimitCustomized()) HookSettings.homeRecentItemLimit.coerceIn(1, 10) else NATIVE_RECENT_ITEM_LIMIT

internal fun effectiveSaveLimit(): Int =
    if (isSaveItemLimitCustomized()) HookSettings.homeSaveItemLimit.coerceIn(1, 10) else NATIVE_SAVE_ITEM_LIMIT

internal fun effectiveLinkLimit(): Int =
    if (isLinkItemLimitCustomized()) HookSettings.homeLinkItemLimit.coerceIn(1, 10) else NATIVE_LINK_ITEM_LIMIT

internal fun isTopPromotionHidden(): Boolean =
    HookSettings.isHomeCustomizeEnabled && HookSettings.isHomeTopPromotionHidden

internal fun isSearchPlaceholderHidden(): Boolean =
    HookSettings.isHomeCustomizeEnabled && HookSettings.isHomeSearchPlaceholderHidden

internal fun isTopBarLockEnabled(): Boolean =
    HookSettings.isHomeCustomizeEnabled && HookSettings.isHomeTopBarLockEnabled

internal fun isHomeToolbarHidden(): Boolean =
    HookSettings.isHomeCustomizeEnabled && HookSettings.isHomeToolbarHidden

internal fun isMemoriesSectionHidden(): Boolean =
    HookSettings.isHomeCustomizeEnabled && HookSettings.isHomeMemoriesSectionHidden

internal fun isRecentSaveCardHidden(): Boolean =
    HookSettings.isHomeCustomizeEnabled && HookSettings.isHomeRecentSaveCardHidden

internal fun isInspirationSectionHidden(): Boolean =
    HookSettings.isHomeCustomizeEnabled && HookSettings.isHomeInspirationSectionHidden

internal fun isPullUpKukuaiDisabled(): Boolean =
    HookSettings.isHomeCustomizeEnabled && HookSettings.isHomePullUpKukuaiDisabled

internal fun isPullDownRefreshDisabled(): Boolean =
    HookSettings.isHomeCustomizeEnabled && HookSettings.isHomePullDownRefreshDisabled

internal fun isRecentItemLimitCustomized(): Boolean =
    HookSettings.isHomeCustomizeEnabled && HookSettings.isHomeRecentItemLimitEnabled

internal fun isSaveItemLimitCustomized(): Boolean =
    HookSettings.isHomeCustomizeEnabled && HookSettings.isHomeSaveItemLimitEnabled

internal fun isLinkItemLimitCustomized(): Boolean =
    HookSettings.isHomeCustomizeEnabled && HookSettings.isHomeLinkItemLimitEnabled

internal fun hasHome26EnabledOption(): Boolean =
    HookSettings.isHomeCustomizeEnabled && (
        HookSettings.isHomeTopPromotionHidden ||
            HookSettings.isHomeSearchPlaceholderHidden ||
            HookSettings.isHomeToolbarHidden ||
            HookSettings.isHomeTopBarLockEnabled ||
            HookSettings.isHomeMemoriesSectionHidden ||
            HookSettings.isHomeRecentSaveCardHidden ||
            HookSettings.isHomeInspirationSectionHidden ||
            HookSettings.isHomePullUpKukuaiDisabled ||
            HookSettings.isHomePullDownRefreshDisabled ||
            HookSettings.isHomeRecentItemLimitEnabled ||
            HookSettings.isHomeSaveItemLimitEnabled ||
            HookSettings.isHomeLinkItemLimitEnabled
        )
