package com.xiyunmn.puredupan.hook.host

import com.xiyunmn.puredupan.hook.config.model.FeatureKeys

/** 首页模式对功能的限制；安装计划和设置界面使用同一规则。 */
internal object HomeFeaturePolicy {
    private val home26OnlyFeatureKeys = setOf(
        FeatureKeys.KEY_HOME_TOP_BAR_LOCK_ENABLED,
        FeatureKeys.KEY_HOME_TOP_BAR_LOCK_MODE,
        FeatureKeys.KEY_HIDE_HOME_INSPIRATION_SECTION,
        FeatureKeys.KEY_DISABLE_HOME_PULL_UP_KUKUAI,
        FeatureKeys.KEY_DISABLE_HOME_PULL_DOWN_REFRESH,
        FeatureKeys.KEY_HIDE_HOME_RECENT_SAVE_CARD,
        FeatureKeys.KEY_HOME_SAVE_ITEM_LIMIT_ENABLED,
        FeatureKeys.KEY_HOME_LINK_ITEM_LIMIT_ENABLED,
    )

    private val legacyHome25OnlyFeatureKeys = setOf(
        FeatureKeys.KEY_HIDE_HOME_SEARCH_AIGC_ICON,
        FeatureKeys.KEY_HIDE_HOME_RECOMMEND_SECTION,
        FeatureKeys.KEY_HIDE_HOME_RECENT_SECTION,
        FeatureKeys.KEY_HIDE_HOME_SAVE_SECTION,
        FeatureKeys.KEY_HOME_SAVE_VERTICAL_LAYOUT,
    )

    fun isAllowed(featureKey: String, mode: HomeUiMode): Boolean = when (mode) {
        HomeUiMode.HOME26 -> featureKey !in legacyHome25OnlyFeatureKeys
        HomeUiMode.LEGACY_HOME25 -> featureKey !in home26OnlyFeatureKeys
    }

}
