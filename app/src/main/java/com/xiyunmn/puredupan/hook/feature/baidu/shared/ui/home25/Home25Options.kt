package com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.home25

import com.xiyunmn.puredupan.hook.config.runtime.HookSettings

internal const val NATIVE_RECENT_ITEM_LIMIT = 3

internal fun isTopPromotionHidden(): Boolean =
    HookSettings.isHomeCustomizeEnabled && HookSettings.isHomeTopPromotionHidden

internal fun isSearchPlaceholderHidden(): Boolean =
    HookSettings.isHomeCustomizeEnabled && HookSettings.isHomeSearchPlaceholderHidden

internal fun isHomeToolbarHidden(): Boolean =
    HookSettings.isHomeCustomizeEnabled && HookSettings.isHomeToolbarHidden

internal fun isSaveCardVerticalLayoutEnabled(): Boolean =
    HookSettings.isHomeCustomizeEnabled && HookSettings.isHomeSaveVerticalLayoutEnabled

internal fun isSavedHistoryExpansionEnabled(): Boolean =
    isSaveCardVerticalLayoutEnabled() && !HookSettings.isHomeSaveSectionHidden

internal fun isRecentItemLimitEnabled(): Boolean =
    HookSettings.isHomeCustomizeEnabled && HookSettings.isHomeRecentItemLimitEnabled

internal fun isRecentItemLimitCustomized(): Boolean =
    isRecentItemLimitEnabled() && HookSettings.homeRecentItemLimit.coerceIn(1, 10) != NATIVE_RECENT_ITEM_LIMIT

internal fun isRecentScrollRangeAdjustmentEnabled(): Boolean =
    isRecentItemLimitEnabled() && !HookSettings.isHomeRecentSectionHidden

internal fun effectiveRecentLimit(): Int =
    if (isRecentItemLimitEnabled()) HookSettings.homeRecentItemLimit.coerceIn(1, 10) else NATIVE_RECENT_ITEM_LIMIT

internal fun effectiveSaveLimit(): Int = HookSettings.homeSaveItemLimit.coerceIn(1, 10)

internal fun effectiveLinkLimit(): Int = HookSettings.homeLinkItemLimit.coerceIn(1, 10)

internal fun hasHome25EnabledOption(): Boolean =
    HookSettings.isHomeCustomizeEnabled && (
        HookSettings.isHomeTopPromotionHidden ||
            HookSettings.isHomeSearchPlaceholderHidden ||
            HookSettings.isHomeSearchAigcIconHidden ||
            HookSettings.isHomeToolbarHidden ||
            HookSettings.isHomeMemoriesSectionHidden ||
            HookSettings.isHomeSaveSectionHidden ||
            HookSettings.isHomeRecentSectionHidden ||
            isRecentItemLimitEnabled() ||
            HookSettings.isHomeSaveVerticalLayoutEnabled ||
            HookSettings.isHomeRecommendSectionHidden
        )
