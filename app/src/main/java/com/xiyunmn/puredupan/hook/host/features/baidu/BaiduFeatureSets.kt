package com.xiyunmn.puredupan.hook.host.features.baidu

import com.xiyunmn.puredupan.hook.config.model.BarSlider
import com.xiyunmn.puredupan.hook.config.model.BarToggle
import com.xiyunmn.puredupan.hook.config.model.FeatureKeys
import com.xiyunmn.puredupan.hook.config.model.MarketingPopup

internal object BaiduFeatureSets {
    val baiduCnAvailableKeys: Set<String>
        get() = mergeKeys(
            baiduSharedDiagnostics,
            baiduSharedStartup,
            baiduSharedContentBlock,
            baiduSharedHomeCustomize,
            baiduSharedFilePageCustomize,
            baiduDomesticDownloadPageCustomize,
            baiduSharedMyPageCustomize,
            baiduSharedMemberCardCustomize,
            baiduSharedBottomBarCustomize,
            baiduSharedPerformanceCustomize,
            baiduSharedStorageCustomize,
            baiduDomesticStartup,
            baiduDomesticHomeCustomize,
            baiduDomesticSearchPageCustomize,
            baiduDomesticMyPageCustomize,
            baiduDomesticMemberCardCustomize,
            baiduDomesticBottomBarCustomize,
            baiduDomesticPerformanceCustomize,
            baiduDomesticThemeCustomize,
            baiduDomesticAutomation,
            baiduDomesticDexKit,
        )

    val baiduIntlAvailableKeys: Set<String>
        get() = mergeKeys(
            baiduSharedDiagnostics,
            baiduSharedStartup,
            baiduSharedContentBlock,
            baiduSharedHomeCustomize,
            baiduSharedFilePageCustomize,
            baiduIntlDownloadPageCustomize,
            baiduSharedMyPageCustomize,
            baiduSharedMemberCardCustomize,
            baiduSharedBottomBarCustomize,
            baiduSharedPerformanceCustomize,
            baiduSharedStorageCustomize,
            baiduIntlStartup,
            baiduIntlSearchPageCustomize,
            listOf(FeatureKeys.KEY_HIDE_ABOUT_ME_STAR_SKIN_TEXT),
            baiduIntlMemberCardCustomize,
            baiduIntlThemeCustomize,
            baiduIntlPerformanceCustomize,
            baiduIntlAutomation,
            baiduIntlDexKit,
        )

    val baiduSamsungAvailableKeys: Set<String>
        get() = mergeKeys(
            baiduSharedDiagnostics,
            baiduSharedStartup,
            baiduSharedContentBlock,
            baiduSharedHomeCustomize,
            baiduSharedFilePageCustomize,
            baiduDomesticDownloadPageCustomize,
            baiduSharedMyPageCustomize,
            baiduSharedMemberCardCustomize,
            baiduSharedBottomBarCustomize,
            baiduSharedPerformanceCustomize,
            baiduSharedStorageCustomize,
            baiduDomesticStartup,
            baiduDomesticHomeCustomize,
            baiduDomesticSearchPageCustomize,
            baiduDomesticMyPageCustomize,
            baiduDomesticMemberCardCustomize,
            baiduDomesticBottomBarCustomize,
            baiduDomesticPerformanceCustomize,
            baiduDomesticThemeCustomize,
            baiduDomesticAutomation,
            baiduDomesticDexKit,
        )

    private val baiduSharedDiagnostics = listOf(
        FeatureKeys.KEY_ENABLE_DETAILED_LOGGING,
        FeatureKeys.KEY_SHOW_DEVICE_FINGERPRINT,
    )

    private val baiduSharedStartup = listOf(
        FeatureKeys.KEY_BLOCK_SPLASH_INTERSTITIAL,
        FeatureKeys.KEY_ADAPTIVE_STARTUP_SPLASH,
        FeatureKeys.KEY_DEFAULT_STARTUP_TAB_ENABLED,
        FeatureKeys.KEY_DEFAULT_STARTUP_TAB,
        FeatureKeys.KEY_DOWNLOAD_OPEN_WITH,
    )

    private val domesticSharedMarketingPopups = listOf(
        MarketingPopup.OPERATION_ANIMATION,
        MarketingPopup.OPERATION_AFX,
        MarketingPopup.NEW_USER_OFFER,
        MarketingPopup.NEW_USER_REWARD,
        MarketingPopup.COIN_PROMOTION,
        MarketingPopup.MIGHTY_MARKETING,
        MarketingPopup.MODERATE_MARKETING,
        MarketingPopup.SEARCH_WIDGET,
        MarketingPopup.NOVEL_WIDGET,
        MarketingPopup.RECENT_WIDGET,
        MarketingPopup.SHARE_WIDGET,
        MarketingPopup.AIGC_WIDGET,
        MarketingPopup.STORY_WIDGET,
        MarketingPopup.LISTEN_NOTE_WIDGET,
        MarketingPopup.SEARCH_MEMBERSHIP,
        MarketingPopup.TRANSFER_COUPON,
        MarketingPopup.TRANSFER_LIMIT,
        MarketingPopup.TRANSFER_SPACE,
    ).map { it.key }

    private val domesticMarketingPopups = listOf(
        MarketingPopup.NEW_USER_REWARD_V2,
        MarketingPopup.COUPON_GIFT_V3,
        MarketingPopup.COUPON_GIFT_V2,
        MarketingPopup.LIFE_COUPON,
        MarketingPopup.LIFE_PRODUCT,
        MarketingPopup.LIFE_PRODUCT_V3,
        MarketingPopup.LIFE_V10,
        MarketingPopup.LIFE_V10_REPURCHASE,
        MarketingPopup.LIFE_COMBO,
        MarketingPopup.LIFE_LIMITED,
        MarketingPopup.LIFE_RETENTION,
        MarketingPopup.LIFE_PRICE_UPGRADE,
        MarketingPopup.OVERDUE_UNION,
        MarketingPopup.OVERDUE_COUPON,
        MarketingPopup.OVERDUE_PRODUCT,
        MarketingPopup.MY_PAGE_OFFER,
        MarketingPopup.INCENTIVE_ENTRANCE,
        MarketingPopup.INCENTIVE_GUIDE,
        MarketingPopup.INCENTIVE_NEXT,
        MarketingPopup.FREE_MODE,
        MarketingPopup.FREE_MODE_NEW,
        MarketingPopup.FREE_MODE_FLOAT,
    ).map { it.key }

    private val baiduSharedContentBlock = listOf(
        FeatureKeys.KEY_POPUP_BLOCK,
        FeatureKeys.KEY_BLOCK_APP_STORE_REVIEW,
        FeatureKeys.KEY_BLOCK_FULL_SCREEN_BACKUP,
        FeatureKeys.KEY_BLOCK_NON_WIFI_DOWNLOAD_DIALOG,
        FeatureKeys.KEY_REMOVE_HOME_FAB,
    )

    private val baiduSharedHomeCustomize = listOf(
        FeatureKeys.KEY_HOME_CUSTOMIZE,
        FeatureKeys.KEY_HIDE_HOME_SEARCH_PLACEHOLDER,
        FeatureKeys.KEY_HIDE_HOME_MEMORIES_SECTION,
        FeatureKeys.KEY_HIDE_HOME_RECENT_SECTION,
        FeatureKeys.KEY_HIDE_HOME_SAVE_SECTION,
        FeatureKeys.KEY_HOME_RECENT_ITEM_LIMIT_ENABLED,
        FeatureKeys.KEY_HOME_RECENT_ITEM_LIMIT,
        FeatureKeys.KEY_HOME_SAVE_VERTICAL_LAYOUT,
        FeatureKeys.KEY_HOME_SAVE_ITEM_LIMIT,
        FeatureKeys.KEY_HOME_LINK_ITEM_LIMIT,
        FeatureKeys.KEY_HIDE_HOME_TOOLBAR,
    )

    private val baiduSharedFilePageCustomize = listOf(
        FeatureKeys.KEY_FILE_PAGE_CUSTOMIZE,
        FeatureKeys.KEY_SHOW_FOLDER_SIZE,
        FeatureKeys.KEY_FOLDER_FOLLOW_FILE_SORT,
        FeatureKeys.KEY_FIX_FILE_PAGE_ICONS,
        FeatureKeys.KEY_BLOCK_ALBUM_BACKUP_BAR,
        FeatureKeys.KEY_HIDE_FILE_PAGE_BOTTOM_SAFETY_TIP,
        FeatureKeys.KEY_BLOCK_TRANSFER_SVIP_CARD,
    )

    private val baiduDomesticDownloadPageCustomize = listOf(
        FeatureKeys.KEY_DOWNLOAD_PAGE_CUSTOMIZE,
        FeatureKeys.KEY_HIDE_DOWNLOAD_PAGE_GAME_GUIDE,
        FeatureKeys.KEY_HIDE_DOWNLOAD_PAGE_PROMOTION_AD,
        FeatureKeys.KEY_HIDE_DOWNLOAD_PAGE_MEMBER_PROMOTION,
    )

    private val baiduIntlDownloadPageCustomize = listOf(
        FeatureKeys.KEY_DOWNLOAD_PAGE_CUSTOMIZE,
        FeatureKeys.KEY_HIDE_DOWNLOAD_PAGE_PROMOTION_AD,
        FeatureKeys.KEY_HIDE_DOWNLOAD_PAGE_MEMBER_PROMOTION,
    )

    private val baiduSharedMyPageCustomize = listOf(
        FeatureKeys.KEY_HIDE_RENEW_BUTTON,
        FeatureKeys.KEY_MY_PAGE_CUSTOMIZE,
        FeatureKeys.KEY_MY_PAGE_CONTENT_AUTO_FOLLOW_MEMBER_CARD,
        FeatureKeys.KEY_MY_PAGE_CONTENT_MANUAL_OFFSET,
        FeatureKeys.KEY_MY_PAGE_CONTENT_OFFSET_Y_DP,
        FeatureKeys.KEY_HIDE_ABOUT_ME_ACCOUNT_EXIT_TEXT,
        FeatureKeys.KEY_HIDE_ABOUT_ME_COIN_CENTER_BUBBLE,
        FeatureKeys.KEY_HIDE_ABOUT_ME_MANAGE_SPACE_TEXT,
        FeatureKeys.KEY_HIDE_ABOUT_ME_REWARD_TEXT,
        FeatureKeys.KEY_HIDE_ABOUT_ME_SIGN_IN_DOT,
        FeatureKeys.KEY_REMOVE_ABOUT_ME_BANNER,
    )

    private val baiduSharedMemberCardCustomize = listOf(
        FeatureKeys.KEY_MEMBER_CARD_CUSTOMIZE,
        FeatureKeys.KEY_REPLACE_MEMBER_CARD_BACKGROUND,
        FeatureKeys.KEY_MEMBER_CARD_BACKGROUND_URI,
        FeatureKeys.KEY_MEMBER_CARD_BACKGROUND_BLUR_RADIUS,
        FeatureKeys.KEY_MEMBER_CARD_BACKGROUND_DIM_LIGHT_PERCENT,
        FeatureKeys.KEY_MEMBER_CARD_BACKGROUND_DIM_DARK_PERCENT,
        FeatureKeys.KEY_MEMBER_CARD_BACKGROUND_SCALE_PERCENT,
        FeatureKeys.KEY_MEMBER_CARD_BACKGROUND_ROTATION_DEGREES,
        FeatureKeys.KEY_MEMBER_CARD_BACKGROUND_MIRROR,
        FeatureKeys.KEY_MEMBER_CARD_BACKGROUND_OFFSET_X_PERMILLE,
        FeatureKeys.KEY_MEMBER_CARD_BACKGROUND_OFFSET_Y_PERMILLE,
        FeatureKeys.KEY_MEMBER_CARD_SIZE_ADJUST,
        FeatureKeys.KEY_MEMBER_CARD_SIZE_WIDTH_DP,
        FeatureKeys.KEY_MEMBER_CARD_SIZE_HEIGHT_DP,
        FeatureKeys.KEY_MEMBER_CARD_DEFAULT_WIDTH_PX,
        FeatureKeys.KEY_MEMBER_CARD_DEFAULT_HEIGHT_PX,
        FeatureKeys.KEY_MEMBER_CARD_DEFAULT_SIZE_SIGNATURE,
        FeatureKeys.KEY_REMOVE_MEMBER_CARD_CLICK,
        FeatureKeys.KEY_VIEW_MEMBER_CARD_BACKGROUND_ON_CLICK,
    )

    private val baiduSharedBottomBarCustomize = listOf(
        FeatureKeys.KEY_BLOCK_BOTTOM_BADGE,
        FeatureKeys.KEY_CUSTOM_BOTTOM_BAR,
        FeatureKeys.KEY_FLOATING_BOTTOM_BAR,
        FeatureKeys.KEY_HIDE_TAB_HOME,
        FeatureKeys.KEY_HIDE_TAB_FILE,
        FeatureKeys.KEY_HIDE_TAB_SHARE,
        FeatureKeys.KEY_HIDE_TAB_MINE,
    ) + BarSlider.entries.map { it.key } + BarToggle.entries.map { it.key }

    private val baiduSharedPerformanceCustomize = listOf(
        FeatureKeys.KEY_PERFORMANCE_OPTIMIZE,
    )

    private val baiduSharedStorageCustomize = listOf(
        FeatureKeys.KEY_STORAGE_REDIRECT_ENABLED,
        FeatureKeys.KEY_STORAGE_DOWNLOAD_REDIRECT_ENABLED,
        FeatureKeys.KEY_STORAGE_DOWNLOAD_TREE_URI,
        FeatureKeys.KEY_STORAGE_REMOVE_OUTER_PATH,
        FeatureKeys.KEY_STORAGE_ROOT_GUARD_ENABLED,
        FeatureKeys.KEY_STORAGE_READER_SDK_REDIRECT_ENABLED,
    )

    private val baiduDomesticStartup = listOf(
        FeatureKeys.KEY_BLOCK_IN_APP_DIALOG,
        FeatureKeys.KEY_BLOCK_NOTIFICATION_PROMPT,
        FeatureKeys.KEY_BLOCK_SHARE_PUSH_GUIDE,
        FeatureKeys.KEY_BLOCK_SHARE_GROUP_FEATURE_GUIDE,
        FeatureKeys.KEY_BLOCK_UPDATE_DIALOG,
    ) + domesticSharedMarketingPopups + domesticMarketingPopups

    private val baiduDomesticSearchPageCustomize = listOf(
        FeatureKeys.KEY_SEARCH_PAGE_CUSTOMIZE,
        FeatureKeys.KEY_HIDE_SEARCH_PAGE_AI_ENTRY,
        FeatureKeys.KEY_HIDE_SEARCH_PAGE_PLACEHOLDER,
        FeatureKeys.KEY_HIDE_SEARCH_PAGE_RECOMMEND,
        FeatureKeys.KEY_HIDE_SEARCH_PAGE_VOICE_SEARCH,
    )

    private val baiduDomesticMyPageCustomize = listOf(
        FeatureKeys.KEY_REMOVE_MY_SERVICE,
        FeatureKeys.KEY_HIDE_ABOUT_ME_AI_COIN_ASSET,
        FeatureKeys.KEY_HIDE_ABOUT_ME_STAR_SKIN_TEXT,
        FeatureKeys.KEY_REMOVE_GAME_CENTER,
    )

    private val baiduDomesticMemberCardCustomize = listOf(
        FeatureKeys.KEY_HIDE_MEMBER_CARD_BENEFIT,
        FeatureKeys.KEY_HIDE_MEMBER_CARD_BENEFIT_BAR,
        FeatureKeys.KEY_HIDE_MEMBER_CARD_OPERATION,
        FeatureKeys.KEY_HIDE_MEMBER_CARD_RENEW_BUTTON,
        FeatureKeys.KEY_HIDE_MEMBER_CARD_SVIP_LEVEL,
        FeatureKeys.KEY_HIDE_MEMBER_CARD_SVIP_STATUS,
    )

    private val baiduDomesticBottomBarCustomize = listOf(
        FeatureKeys.KEY_HIDE_TAB_VIP,
        FeatureKeys.KEY_HIDE_TAB_AIGC,
        FeatureKeys.KEY_REPLACE_BOTTOM_AI,
    )

    private val baiduDomesticPerformanceCustomize = listOf(
        FeatureKeys.KEY_DISABLE_AD_SDK_INIT,
        FeatureKeys.KEY_DISABLE_AIGC_BACKGROUND_COMPONENT,
        FeatureKeys.KEY_DISABLE_B2F_GUIDANCE_PREFETCH,
        FeatureKeys.KEY_DISABLE_DATAPACK_SOCKET_REGISTER,
        FeatureKeys.KEY_DISABLE_DYNAMIC_PLUGIN_AUTO_DOWNLOAD,
        FeatureKeys.KEY_DISABLE_GARBAGE_CLEAN_SERVICE_REGISTER,
        FeatureKeys.KEY_DISABLE_ICON_RESOURCE_DOWNLOAD,
        FeatureKeys.KEY_DISABLE_INCENTIVE_BUSINESS_SERVICE,
        FeatureKeys.KEY_DISABLE_MEDIA_BROWSER_SERVICE_AUTOSTART,
        FeatureKeys.KEY_DISABLE_OEM_PUSH_SERVICE,
        FeatureKeys.KEY_DISABLE_SWAN_PRELOAD,
        FeatureKeys.KEY_DISABLE_THUMBNAIL_OPERATOR_SERVICE,
        FeatureKeys.KEY_DISABLE_VIDEO_AD_PRELOAD,
    )

    private val videoOptions = listOf(
        FeatureKeys.KEY_UNLOCK_VIDEO_RESTRICTIONS,
        FeatureKeys.KEY_UNLOCK_VIDEO_SPEED,
        FeatureKeys.KEY_UNLOCK_VIDEO_QUALITY,
        FeatureKeys.KEY_UNLOCK_VIDEO_SOUND_EFFECT,
        FeatureKeys.KEY_VIDEO_SUBTITLE_SIZE,
        FeatureKeys.KEY_VIDEO_SUBTITLE_COLOR,
        FeatureKeys.KEY_VIDEO_SUBTITLE_SIZE_TENTHS,
        FeatureKeys.KEY_VIDEO_SUBTITLE_TEXT_COLOR,
    )

    private val baiduDomesticThemeCustomize = listOf(FeatureKeys.KEY_FOLLOW_SYSTEM_NIGHT_MODE) + videoOptions

    private val baiduDomesticAutomation = listOf(
        FeatureKeys.KEY_AUTO_DAILY_SIGN_IN,
    )

    private val baiduDomesticDexKit = listOf(
        FeatureKeys.KEY_DEXKIT_STATUS,
    )

    private val baiduIntlStartup = listOf(
        FeatureKeys.KEY_ACCELERATE_INTL_SPLASH_STARTUP,
        FeatureKeys.KEY_REMOVE_HOT_START_SPLASH,
    )

    private val baiduDomesticHomeCustomize = listOf(
        FeatureKeys.KEY_HIDE_HOME_TOP_PROMOTION,
        FeatureKeys.KEY_HIDE_HOME_RECOMMEND_SECTION,
        FeatureKeys.KEY_HIDE_HOME_SEARCH_AIGC_ICON,
        FeatureKeys.KEY_HOME_TOP_BAR_LOCK_ENABLED,
        FeatureKeys.KEY_HOME_TOP_BAR_LOCK_MODE,
        FeatureKeys.KEY_HIDE_HOME_RECENT_SAVE_CARD,
        FeatureKeys.KEY_HIDE_HOME_INSPIRATION_SECTION,
        FeatureKeys.KEY_DISABLE_HOME_PULL_UP_KUKUAI,
        FeatureKeys.KEY_DISABLE_HOME_PULL_DOWN_REFRESH,
        FeatureKeys.KEY_HOME_SAVE_ITEM_LIMIT_ENABLED,
        FeatureKeys.KEY_HOME_LINK_ITEM_LIMIT_ENABLED,
    )

    private val baiduIntlSearchPageCustomize = listOf(
        FeatureKeys.KEY_SEARCH_PAGE_CUSTOMIZE,
        FeatureKeys.KEY_HIDE_SEARCH_PAGE_PLACEHOLDER,
        FeatureKeys.KEY_HIDE_SEARCH_PAGE_HISTORY,
        FeatureKeys.KEY_HIDE_SEARCH_PAGE_RECOMMEND,
        FeatureKeys.KEY_HIDE_INTL_SEARCH_PAGE_SVIP_BANNER,
    )

    private val baiduIntlMemberCardCustomize = listOf(
        FeatureKeys.KEY_HIDE_INTL_MEMBER_CARD_SVIP_LEVEL,
        FeatureKeys.KEY_HIDE_INTL_MEMBER_CARD_UPGRADE_BUTTON,
        FeatureKeys.KEY_HIDE_MEMBER_CARD_FIRST_BENEFIT,
        FeatureKeys.KEY_HIDE_MEMBER_CARD_SECOND_BENEFIT,
        FeatureKeys.KEY_HIDE_MEMBER_CARD_THIRD_BENEFIT,
    )

    private val baiduIntlThemeCustomize = videoOptions

    private val baiduIntlPerformanceCustomize = listOf(
        FeatureKeys.KEY_BLOCK_INTL_AIGC_WIDGET_BACKGROUND,
        FeatureKeys.KEY_BLOCK_INTL_ALBUM_AI_INIT,
        FeatureKeys.KEY_BLOCK_INTL_AUDIO_CIRCLE_STARTUP_SHOW,
        FeatureKeys.KEY_BLOCK_INTL_OFFLINE_PACKAGE_INIT,
        FeatureKeys.KEY_BLOCK_INTL_STORY_DOUYIN_INIT,
        FeatureKeys.KEY_DELAY_INTL_FEED_PRELOAD,
        FeatureKeys.KEY_DELAY_INTL_FLOAT_VIEW_STARTUP,
        FeatureKeys.KEY_DELAY_INTL_NON_CORE_DIFF_SOCKET,
        FeatureKeys.KEY_DELAY_INTL_TASK_SCORE_REFRESH,
    )

    private val baiduIntlAutomation = listOf(
        FeatureKeys.KEY_AUTO_DAILY_SIGN_IN,
    )

    private val baiduIntlDexKit = listOf(
        FeatureKeys.KEY_DEXKIT_STATUS,
    )

    private fun mergeKeys(vararg groups: Iterable<String>): Set<String> {
        return groups.flatMapTo(linkedSetOf()) { it }
    }
}
