package com.xiyunmn.puredupan.hook.config

import android.content.Context
import android.content.SharedPreferences
import com.xiyunmn.puredupan.hook.BuildConfig
import com.xiyunmn.puredupan.hook.config.model.FeatureAvailabilityStatus
import com.xiyunmn.puredupan.hook.config.model.FeatureKeys
import com.xiyunmn.puredupan.hook.config.model.MarketingPopup
import com.xiyunmn.puredupan.hook.config.runtime.ConfigHostRuntime
import com.xiyunmn.puredupan.hook.config.runtime.DexKitSettingsRuntime
import com.xiyunmn.puredupan.hook.config.runtime.FeatureAvailabilityRuntime
import com.xiyunmn.puredupan.hook.core.XposedCompat

object ConfigManager {
    const val USER_SETTINGS_PREFS_NAME = "wangpan_user_settings"
    const val MODULE_STATE_PREFS_NAME = "wangpan_module_state"
    const val PREFS_NAME = USER_SETTINGS_PREFS_NAME
    private const val KEY_USER_SETTINGS_VERSION_CODE = "user_settings_version_code"
    private val CONTENT_POSITION_CACHE_INVALIDATION_KEYS = setOf(
        FeatureKeys.KEY_MY_PAGE_CUSTOMIZE,
        FeatureKeys.KEY_MY_PAGE_CONTENT_AUTO_FOLLOW_MEMBER_CARD,
        FeatureKeys.KEY_MY_PAGE_CONTENT_MANUAL_OFFSET,
        FeatureKeys.KEY_MY_PAGE_CONTENT_OFFSET_Y_DP,
        FeatureKeys.KEY_MEMBER_CARD_SIZE_ADJUST,
        FeatureKeys.KEY_MEMBER_CARD_SIZE_HEIGHT_DP,
    )

    const val KEY_ENABLE_DETAILED_LOGGING = FeatureKeys.KEY_ENABLE_DETAILED_LOGGING
    const val KEY_DEXKIT_STATUS = FeatureKeys.KEY_DEXKIT_STATUS
    const val KEY_SHOW_DEVICE_FINGERPRINT = FeatureKeys.KEY_SHOW_DEVICE_FINGERPRINT
    const val KEY_BLOCK_SPLASH_INTERSTITIAL = FeatureKeys.KEY_BLOCK_SPLASH_INTERSTITIAL
    const val KEY_REMOVE_HOT_START_SPLASH = FeatureKeys.KEY_REMOVE_HOT_START_SPLASH
    const val KEY_BLOCK_IN_APP_DIALOG = FeatureKeys.KEY_BLOCK_IN_APP_DIALOG
    const val KEY_POPUP_BLOCK = FeatureKeys.KEY_POPUP_BLOCK
    const val KEY_BLOCK_POPUP_OPERATION_ANIMATION = FeatureKeys.KEY_BLOCK_POPUP_OPERATION_ANIMATION
    const val KEY_BLOCK_POPUP_OPERATION_AFX = FeatureKeys.KEY_BLOCK_POPUP_OPERATION_AFX
    const val KEY_BLOCK_POPUP_NEW_USER_OFFER = FeatureKeys.KEY_BLOCK_POPUP_NEW_USER_OFFER
    const val KEY_BLOCK_POPUP_NEW_USER_REWARD = FeatureKeys.KEY_BLOCK_POPUP_NEW_USER_REWARD
    const val KEY_BLOCK_POPUP_NEW_USER_REWARD_V2 = FeatureKeys.KEY_BLOCK_POPUP_NEW_USER_REWARD_V2
    const val KEY_BLOCK_POPUP_COIN_PROMOTION = FeatureKeys.KEY_BLOCK_POPUP_COIN_PROMOTION
    const val KEY_BLOCK_POPUP_COUPON_GIFT_V3 = FeatureKeys.KEY_BLOCK_POPUP_COUPON_GIFT_V3
    const val KEY_BLOCK_POPUP_COUPON_GIFT_V2 = FeatureKeys.KEY_BLOCK_POPUP_COUPON_GIFT_V2
    const val KEY_BLOCK_POPUP_LIFE_COUPON = FeatureKeys.KEY_BLOCK_POPUP_LIFE_COUPON
    const val KEY_BLOCK_POPUP_LIFE_PRODUCT = FeatureKeys.KEY_BLOCK_POPUP_LIFE_PRODUCT
    const val KEY_BLOCK_POPUP_LIFE_PRODUCT_V3 = FeatureKeys.KEY_BLOCK_POPUP_LIFE_PRODUCT_V3
    const val KEY_BLOCK_POPUP_LIFE_V10 = FeatureKeys.KEY_BLOCK_POPUP_LIFE_V10
    const val KEY_BLOCK_POPUP_LIFE_V10_REPURCHASE = FeatureKeys.KEY_BLOCK_POPUP_LIFE_V10_REPURCHASE
    const val KEY_BLOCK_POPUP_LIFE_COMBO = FeatureKeys.KEY_BLOCK_POPUP_LIFE_COMBO
    const val KEY_BLOCK_POPUP_LIFE_LIMITED = FeatureKeys.KEY_BLOCK_POPUP_LIFE_LIMITED
    const val KEY_BLOCK_POPUP_LIFE_RETENTION = FeatureKeys.KEY_BLOCK_POPUP_LIFE_RETENTION
    const val KEY_BLOCK_POPUP_LIFE_PRICE_UPGRADE = FeatureKeys.KEY_BLOCK_POPUP_LIFE_PRICE_UPGRADE
    const val KEY_BLOCK_POPUP_OVERDUE_UNION = FeatureKeys.KEY_BLOCK_POPUP_OVERDUE_UNION
    const val KEY_BLOCK_POPUP_OVERDUE_COUPON = FeatureKeys.KEY_BLOCK_POPUP_OVERDUE_COUPON
    const val KEY_BLOCK_POPUP_OVERDUE_PRODUCT = FeatureKeys.KEY_BLOCK_POPUP_OVERDUE_PRODUCT
    const val KEY_BLOCK_POPUP_MY_PAGE_OFFER = FeatureKeys.KEY_BLOCK_POPUP_MY_PAGE_OFFER
    const val KEY_BLOCK_POPUP_INCENTIVE_ENTRANCE = FeatureKeys.KEY_BLOCK_POPUP_INCENTIVE_ENTRANCE
    const val KEY_BLOCK_POPUP_INCENTIVE_GUIDE = FeatureKeys.KEY_BLOCK_POPUP_INCENTIVE_GUIDE
    const val KEY_BLOCK_POPUP_INCENTIVE_NEXT = FeatureKeys.KEY_BLOCK_POPUP_INCENTIVE_NEXT
    const val KEY_BLOCK_POPUP_FREE_MODE = FeatureKeys.KEY_BLOCK_POPUP_FREE_MODE
    const val KEY_BLOCK_POPUP_FREE_MODE_NEW = FeatureKeys.KEY_BLOCK_POPUP_FREE_MODE_NEW
    const val KEY_BLOCK_POPUP_FREE_MODE_FLOAT = FeatureKeys.KEY_BLOCK_POPUP_FREE_MODE_FLOAT
    const val KEY_BLOCK_POPUP_MIGHTY_MARKETING = FeatureKeys.KEY_BLOCK_POPUP_MIGHTY_MARKETING
    const val KEY_BLOCK_POPUP_MODERATE_MARKETING = FeatureKeys.KEY_BLOCK_POPUP_MODERATE_MARKETING
    const val KEY_BLOCK_POPUP_SEARCH_WIDGET = FeatureKeys.KEY_BLOCK_POPUP_SEARCH_WIDGET
    const val KEY_BLOCK_POPUP_NOVEL_WIDGET = FeatureKeys.KEY_BLOCK_POPUP_NOVEL_WIDGET
    const val KEY_BLOCK_POPUP_RECENT_WIDGET = FeatureKeys.KEY_BLOCK_POPUP_RECENT_WIDGET
    const val KEY_BLOCK_POPUP_SHARE_WIDGET = FeatureKeys.KEY_BLOCK_POPUP_SHARE_WIDGET
    const val KEY_BLOCK_POPUP_AIGC_WIDGET = FeatureKeys.KEY_BLOCK_POPUP_AIGC_WIDGET
    const val KEY_BLOCK_POPUP_STORY_WIDGET = FeatureKeys.KEY_BLOCK_POPUP_STORY_WIDGET
    const val KEY_BLOCK_POPUP_LISTEN_NOTE_WIDGET = FeatureKeys.KEY_BLOCK_POPUP_LISTEN_NOTE_WIDGET
    const val KEY_BLOCK_POPUP_SEARCH_MEMBERSHIP = FeatureKeys.KEY_BLOCK_POPUP_SEARCH_MEMBERSHIP
    const val KEY_BLOCK_POPUP_TRANSFER_COUPON = FeatureKeys.KEY_BLOCK_POPUP_TRANSFER_COUPON
    const val KEY_BLOCK_POPUP_TRANSFER_LIMIT = FeatureKeys.KEY_BLOCK_POPUP_TRANSFER_LIMIT
    const val KEY_BLOCK_POPUP_TRANSFER_SPACE = FeatureKeys.KEY_BLOCK_POPUP_TRANSFER_SPACE
    const val KEY_BLOCK_UPDATE_DIALOG = FeatureKeys.KEY_BLOCK_UPDATE_DIALOG
    const val KEY_BLOCK_FULL_SCREEN_BACKUP = FeatureKeys.KEY_BLOCK_FULL_SCREEN_BACKUP
    const val KEY_BLOCK_SHARE_PUSH_GUIDE = FeatureKeys.KEY_BLOCK_SHARE_PUSH_GUIDE
    const val KEY_BLOCK_APP_STORE_REVIEW = FeatureKeys.KEY_BLOCK_APP_STORE_REVIEW
    const val KEY_BLOCK_NON_WIFI_DOWNLOAD_DIALOG = FeatureKeys.KEY_BLOCK_NON_WIFI_DOWNLOAD_DIALOG
    const val KEY_BLOCK_NOTIFICATION_PROMPT = FeatureKeys.KEY_BLOCK_NOTIFICATION_PROMPT
    const val KEY_REPLACE_BOTTOM_AI = FeatureKeys.KEY_REPLACE_BOTTOM_AI
    const val KEY_HOME_CUSTOMIZE = FeatureKeys.KEY_HOME_CUSTOMIZE
    const val KEY_HIDE_HOME_TOP_PROMOTION = FeatureKeys.KEY_HIDE_HOME_TOP_PROMOTION
    const val KEY_HIDE_HOME_SEARCH_PLACEHOLDER = FeatureKeys.KEY_HIDE_HOME_SEARCH_PLACEHOLDER
    const val KEY_HIDE_HOME_SEARCH_AIGC_ICON = FeatureKeys.KEY_HIDE_HOME_SEARCH_AIGC_ICON
    const val KEY_HIDE_HOME_TOOLBAR = FeatureKeys.KEY_HIDE_HOME_TOOLBAR
    const val KEY_HOME_TOP_BAR_LOCK_ENABLED = FeatureKeys.KEY_HOME_TOP_BAR_LOCK_ENABLED
    const val KEY_HOME_TOP_BAR_LOCK_MODE = FeatureKeys.KEY_HOME_TOP_BAR_LOCK_MODE
    const val HOME_TOP_BAR_LOCK_MODE_COMPACT = FeatureKeys.HOME_TOP_BAR_LOCK_MODE_COMPACT
    const val HOME_TOP_BAR_LOCK_MODE_EXPANDED = FeatureKeys.HOME_TOP_BAR_LOCK_MODE_EXPANDED
    const val KEY_HIDE_HOME_RECOMMEND_SECTION = FeatureKeys.KEY_HIDE_HOME_RECOMMEND_SECTION
    const val KEY_HIDE_HOME_MEMORIES_SECTION = FeatureKeys.KEY_HIDE_HOME_MEMORIES_SECTION
    const val KEY_HIDE_HOME_SAVE_SECTION = FeatureKeys.KEY_HIDE_HOME_SAVE_SECTION
    const val KEY_HIDE_HOME_RECENT_SECTION = FeatureKeys.KEY_HIDE_HOME_RECENT_SECTION
    const val KEY_HIDE_HOME_RECENT_SAVE_CARD = FeatureKeys.KEY_HIDE_HOME_RECENT_SAVE_CARD
    const val KEY_HIDE_HOME_INSPIRATION_SECTION = FeatureKeys.KEY_HIDE_HOME_INSPIRATION_SECTION
    const val KEY_DISABLE_HOME_PULL_UP_KUKUAI = FeatureKeys.KEY_DISABLE_HOME_PULL_UP_KUKUAI
    const val KEY_DISABLE_HOME_PULL_DOWN_REFRESH = FeatureKeys.KEY_DISABLE_HOME_PULL_DOWN_REFRESH
    const val KEY_HOME_RECENT_ITEM_LIMIT_ENABLED = FeatureKeys.KEY_HOME_RECENT_ITEM_LIMIT_ENABLED
    const val KEY_HOME_RECENT_ITEM_LIMIT = FeatureKeys.KEY_HOME_RECENT_ITEM_LIMIT
    const val KEY_HOME_SAVE_VERTICAL_LAYOUT = FeatureKeys.KEY_HOME_SAVE_VERTICAL_LAYOUT
    const val KEY_HOME_SAVE_ITEM_LIMIT_ENABLED = FeatureKeys.KEY_HOME_SAVE_ITEM_LIMIT_ENABLED
    const val KEY_HOME_SAVE_ITEM_LIMIT = FeatureKeys.KEY_HOME_SAVE_ITEM_LIMIT
    const val KEY_HOME_LINK_ITEM_LIMIT_ENABLED = FeatureKeys.KEY_HOME_LINK_ITEM_LIMIT_ENABLED
    const val KEY_HOME_LINK_ITEM_LIMIT = FeatureKeys.KEY_HOME_LINK_ITEM_LIMIT
    const val KEY_FILE_PAGE_CUSTOMIZE = FeatureKeys.KEY_FILE_PAGE_CUSTOMIZE
    const val KEY_HIDE_FILE_PAGE_BOTTOM_SAFETY_TIP = FeatureKeys.KEY_HIDE_FILE_PAGE_BOTTOM_SAFETY_TIP
    const val KEY_DOWNLOAD_PAGE_CUSTOMIZE = FeatureKeys.KEY_DOWNLOAD_PAGE_CUSTOMIZE
    const val KEY_HIDE_DOWNLOAD_PAGE_GAME_GUIDE = FeatureKeys.KEY_HIDE_DOWNLOAD_PAGE_GAME_GUIDE
    const val KEY_HIDE_DOWNLOAD_PAGE_PROMOTION_AD = FeatureKeys.KEY_HIDE_DOWNLOAD_PAGE_PROMOTION_AD
    const val KEY_HIDE_DOWNLOAD_PAGE_MEMBER_PROMOTION = FeatureKeys.KEY_HIDE_DOWNLOAD_PAGE_MEMBER_PROMOTION
    const val KEY_SEARCH_PAGE_CUSTOMIZE = FeatureKeys.KEY_SEARCH_PAGE_CUSTOMIZE
    const val KEY_HIDE_SEARCH_PAGE_AI_ENTRY = FeatureKeys.KEY_HIDE_SEARCH_PAGE_AI_ENTRY
    const val KEY_HIDE_SEARCH_PAGE_PLACEHOLDER = FeatureKeys.KEY_HIDE_SEARCH_PAGE_PLACEHOLDER
    const val KEY_HIDE_SEARCH_PAGE_HISTORY = FeatureKeys.KEY_HIDE_SEARCH_PAGE_HISTORY
    const val KEY_HIDE_SEARCH_PAGE_RECOMMEND = FeatureKeys.KEY_HIDE_SEARCH_PAGE_RECOMMEND
    const val KEY_HIDE_INTL_SEARCH_PAGE_SVIP_BANNER = FeatureKeys.KEY_HIDE_INTL_SEARCH_PAGE_SVIP_BANNER
    const val KEY_HIDE_SEARCH_PAGE_VOICE_SEARCH = FeatureKeys.KEY_HIDE_SEARCH_PAGE_VOICE_SEARCH
    const val KEY_STORAGE_REDIRECT_ENABLED = FeatureKeys.KEY_STORAGE_REDIRECT_ENABLED
    const val KEY_STORAGE_DOWNLOAD_REDIRECT_ENABLED = FeatureKeys.KEY_STORAGE_DOWNLOAD_REDIRECT_ENABLED
    const val KEY_STORAGE_DOWNLOAD_TREE_URI = FeatureKeys.KEY_STORAGE_DOWNLOAD_TREE_URI
    const val KEY_STORAGE_REMOVE_OUTER_PATH = FeatureKeys.KEY_STORAGE_REMOVE_OUTER_PATH
    const val KEY_STORAGE_ROOT_GUARD_ENABLED = FeatureKeys.KEY_STORAGE_ROOT_GUARD_ENABLED
    const val KEY_STORAGE_WECHAT_BACKUP_REDIRECT_ENABLED = FeatureKeys.KEY_STORAGE_WECHAT_BACKUP_REDIRECT_ENABLED
    const val KEY_STORAGE_READER_SDK_REDIRECT_ENABLED = FeatureKeys.KEY_STORAGE_READER_SDK_REDIRECT_ENABLED
    const val KEY_BLOCK_TRANSFER_SVIP_CARD = FeatureKeys.KEY_BLOCK_TRANSFER_SVIP_CARD
    const val KEY_MY_PAGE_CUSTOMIZE = FeatureKeys.KEY_MY_PAGE_CUSTOMIZE
    const val KEY_MY_PAGE_CONTENT_AUTO_FOLLOW_MEMBER_CARD =
        FeatureKeys.KEY_MY_PAGE_CONTENT_AUTO_FOLLOW_MEMBER_CARD
    const val KEY_MY_PAGE_CONTENT_MANUAL_OFFSET =
        FeatureKeys.KEY_MY_PAGE_CONTENT_MANUAL_OFFSET
    const val KEY_MY_PAGE_CONTENT_OFFSET_Y_DP = FeatureKeys.KEY_MY_PAGE_CONTENT_OFFSET_Y_DP
    const val KEY_MY_PAGE_CONTENT_POSITION_CACHE_SIGNATURE =
        FeatureKeys.KEY_MY_PAGE_CONTENT_POSITION_CACHE_SIGNATURE
    const val KEY_MY_PAGE_CONTENT_POSITION_CACHE_OFFSET_PX =
        FeatureKeys.KEY_MY_PAGE_CONTENT_POSITION_CACHE_OFFSET_PX
    const val KEY_REMOVE_GAME_CENTER = FeatureKeys.KEY_REMOVE_GAME_CENTER
    const val KEY_REMOVE_ABOUT_ME_BANNER = FeatureKeys.KEY_REMOVE_ABOUT_ME_BANNER
    const val KEY_REMOVE_MY_SERVICE = FeatureKeys.KEY_REMOVE_MY_SERVICE
    const val KEY_HIDE_ABOUT_ME_COIN_CENTER_BUBBLE = FeatureKeys.KEY_HIDE_ABOUT_ME_COIN_CENTER_BUBBLE
    const val KEY_HIDE_ABOUT_ME_SIGN_IN_DOT = FeatureKeys.KEY_HIDE_ABOUT_ME_SIGN_IN_DOT
    const val KEY_HIDE_ABOUT_ME_MANAGE_SPACE_TEXT = FeatureKeys.KEY_HIDE_ABOUT_ME_MANAGE_SPACE_TEXT
    const val KEY_HIDE_ABOUT_ME_REWARD_TEXT = FeatureKeys.KEY_HIDE_ABOUT_ME_REWARD_TEXT
    const val KEY_HIDE_ABOUT_ME_ACCOUNT_EXIT_TEXT = FeatureKeys.KEY_HIDE_ABOUT_ME_ACCOUNT_EXIT_TEXT
    const val KEY_HIDE_ABOUT_ME_STAR_SKIN_TEXT = FeatureKeys.KEY_HIDE_ABOUT_ME_STAR_SKIN_TEXT
    const val KEY_REMOVE_HOME_FAB = FeatureKeys.KEY_REMOVE_HOME_FAB
    const val KEY_HIDE_RENEW_BUTTON = FeatureKeys.KEY_HIDE_RENEW_BUTTON
    const val KEY_BLOCK_BOTTOM_BADGE = FeatureKeys.KEY_BLOCK_BOTTOM_BADGE
    const val KEY_BLOCK_ALBUM_BACKUP_BAR = FeatureKeys.KEY_BLOCK_ALBUM_BACKUP_BAR
    const val KEY_HIDE_ABOUT_ME_AI_COIN_ASSET = FeatureKeys.KEY_HIDE_ABOUT_ME_AI_COIN_ASSET
    const val KEY_MEMBER_CARD_CUSTOMIZE = FeatureKeys.KEY_MEMBER_CARD_CUSTOMIZE
    const val KEY_REPLACE_MEMBER_CARD_BACKGROUND = FeatureKeys.KEY_REPLACE_MEMBER_CARD_BACKGROUND
    const val KEY_MEMBER_CARD_BACKGROUND_URI = FeatureKeys.KEY_MEMBER_CARD_BACKGROUND_URI
    const val KEY_MEMBER_CARD_BACKGROUND_BLUR_RADIUS = FeatureKeys.KEY_MEMBER_CARD_BACKGROUND_BLUR_RADIUS
    const val KEY_MEMBER_CARD_BACKGROUND_DIM_LIGHT_PERCENT = FeatureKeys.KEY_MEMBER_CARD_BACKGROUND_DIM_LIGHT_PERCENT
    const val KEY_MEMBER_CARD_BACKGROUND_DIM_DARK_PERCENT = FeatureKeys.KEY_MEMBER_CARD_BACKGROUND_DIM_DARK_PERCENT
    const val KEY_MEMBER_CARD_BACKGROUND_SCALE_PERCENT = FeatureKeys.KEY_MEMBER_CARD_BACKGROUND_SCALE_PERCENT
    const val KEY_MEMBER_CARD_BACKGROUND_ROTATION_DEGREES = FeatureKeys.KEY_MEMBER_CARD_BACKGROUND_ROTATION_DEGREES
    const val KEY_MEMBER_CARD_BACKGROUND_MIRROR = FeatureKeys.KEY_MEMBER_CARD_BACKGROUND_MIRROR
    const val KEY_MEMBER_CARD_BACKGROUND_OFFSET_X_PERMILLE = FeatureKeys.KEY_MEMBER_CARD_BACKGROUND_OFFSET_X_PERMILLE
    const val KEY_MEMBER_CARD_BACKGROUND_OFFSET_Y_PERMILLE = FeatureKeys.KEY_MEMBER_CARD_BACKGROUND_OFFSET_Y_PERMILLE
    const val KEY_MEMBER_CARD_SIZE_ADJUST = FeatureKeys.KEY_MEMBER_CARD_SIZE_ADJUST
    const val KEY_MEMBER_CARD_SIZE_WIDTH_DP = FeatureKeys.KEY_MEMBER_CARD_SIZE_WIDTH_DP
    const val KEY_MEMBER_CARD_SIZE_HEIGHT_DP = FeatureKeys.KEY_MEMBER_CARD_SIZE_HEIGHT_DP
    const val KEY_MEMBER_CARD_DEFAULT_WIDTH_PX = FeatureKeys.KEY_MEMBER_CARD_DEFAULT_WIDTH_PX
    const val KEY_MEMBER_CARD_DEFAULT_HEIGHT_PX = FeatureKeys.KEY_MEMBER_CARD_DEFAULT_HEIGHT_PX
    const val KEY_MEMBER_CARD_DEFAULT_SIZE_SIGNATURE = FeatureKeys.KEY_MEMBER_CARD_DEFAULT_SIZE_SIGNATURE
    const val KEY_HIDE_MEMBER_CARD_OPERATION = FeatureKeys.KEY_HIDE_MEMBER_CARD_OPERATION
    const val KEY_HIDE_MEMBER_CARD_BENEFIT = FeatureKeys.KEY_HIDE_MEMBER_CARD_BENEFIT
    const val KEY_HIDE_MEMBER_CARD_FIRST_BENEFIT = FeatureKeys.KEY_HIDE_MEMBER_CARD_FIRST_BENEFIT
    const val KEY_HIDE_MEMBER_CARD_SECOND_BENEFIT = FeatureKeys.KEY_HIDE_MEMBER_CARD_SECOND_BENEFIT
    const val KEY_HIDE_MEMBER_CARD_THIRD_BENEFIT = FeatureKeys.KEY_HIDE_MEMBER_CARD_THIRD_BENEFIT
    const val KEY_HIDE_MEMBER_CARD_BENEFIT_BAR = FeatureKeys.KEY_HIDE_MEMBER_CARD_BENEFIT_BAR
    const val KEY_HIDE_MEMBER_CARD_SVIP_LEVEL = FeatureKeys.KEY_HIDE_MEMBER_CARD_SVIP_LEVEL
    const val KEY_HIDE_MEMBER_CARD_SVIP_STATUS = FeatureKeys.KEY_HIDE_MEMBER_CARD_SVIP_STATUS
    const val KEY_HIDE_MEMBER_CARD_RENEW_BUTTON = FeatureKeys.KEY_HIDE_MEMBER_CARD_RENEW_BUTTON
    const val KEY_HIDE_INTL_MEMBER_CARD_SVIP_LEVEL = FeatureKeys.KEY_HIDE_INTL_MEMBER_CARD_SVIP_LEVEL
    const val KEY_HIDE_INTL_MEMBER_CARD_UPGRADE_BUTTON = FeatureKeys.KEY_HIDE_INTL_MEMBER_CARD_UPGRADE_BUTTON
    const val KEY_REMOVE_MEMBER_CARD_CLICK = FeatureKeys.KEY_REMOVE_MEMBER_CARD_CLICK
    const val KEY_VIEW_MEMBER_CARD_BACKGROUND_ON_CLICK = FeatureKeys.KEY_VIEW_MEMBER_CARD_BACKGROUND_ON_CLICK
    const val KEY_FOLLOW_SYSTEM_NIGHT_MODE = FeatureKeys.KEY_FOLLOW_SYSTEM_NIGHT_MODE
    const val KEY_ADAPTIVE_STARTUP_SPLASH = FeatureKeys.KEY_ADAPTIVE_STARTUP_SPLASH
    const val KEY_DEFAULT_STARTUP_TAB_ENABLED = FeatureKeys.KEY_DEFAULT_STARTUP_TAB_ENABLED
    const val KEY_DEFAULT_STARTUP_TAB = FeatureKeys.KEY_DEFAULT_STARTUP_TAB
    const val KEY_DOWNLOAD_OPEN_WITH = FeatureKeys.KEY_DOWNLOAD_OPEN_WITH
    const val KEY_AUTO_DAILY_SIGN_IN = FeatureKeys.KEY_AUTO_DAILY_SIGN_IN
    const val KEY_UNLOCK_VIDEO_SPEED = FeatureKeys.KEY_UNLOCK_VIDEO_SPEED
    const val KEY_UNLOCK_VIDEO_QUALITY = FeatureKeys.KEY_UNLOCK_VIDEO_QUALITY
    const val KEY_ACCELERATE_INTL_SPLASH_STARTUP = FeatureKeys.KEY_ACCELERATE_INTL_SPLASH_STARTUP
    const val KEY_DISABLE_GARBAGE_CLEAN_SERVICE_REGISTER = FeatureKeys.KEY_DISABLE_GARBAGE_CLEAN_SERVICE_REGISTER
    const val KEY_DISABLE_DATAPACK_SOCKET_REGISTER = FeatureKeys.KEY_DISABLE_DATAPACK_SOCKET_REGISTER
    const val KEY_DISABLE_AIGC_BACKGROUND_COMPONENT = FeatureKeys.KEY_DISABLE_AIGC_BACKGROUND_COMPONENT
    const val KEY_DISABLE_DYNAMIC_PLUGIN_AUTO_DOWNLOAD = FeatureKeys.KEY_DISABLE_DYNAMIC_PLUGIN_AUTO_DOWNLOAD
    const val KEY_DISABLE_OEM_PUSH_SERVICE = FeatureKeys.KEY_DISABLE_OEM_PUSH_SERVICE
    const val KEY_DISABLE_VIDEO_AD_PRELOAD = FeatureKeys.KEY_DISABLE_VIDEO_AD_PRELOAD
    const val KEY_DISABLE_AD_SDK_INIT = FeatureKeys.KEY_DISABLE_AD_SDK_INIT
    const val KEY_DISABLE_SWAN_PRELOAD = FeatureKeys.KEY_DISABLE_SWAN_PRELOAD
    const val KEY_DISABLE_THUMBNAIL_OPERATOR_SERVICE = FeatureKeys.KEY_DISABLE_THUMBNAIL_OPERATOR_SERVICE
    const val KEY_DISABLE_INCENTIVE_BUSINESS_SERVICE = FeatureKeys.KEY_DISABLE_INCENTIVE_BUSINESS_SERVICE
    const val KEY_DISABLE_MEDIA_BROWSER_SERVICE_AUTOSTART = FeatureKeys.KEY_DISABLE_MEDIA_BROWSER_SERVICE_AUTOSTART
    const val KEY_DISABLE_ICON_RESOURCE_DOWNLOAD = FeatureKeys.KEY_DISABLE_ICON_RESOURCE_DOWNLOAD
    const val KEY_DISABLE_B2F_GUIDANCE_PREFETCH = FeatureKeys.KEY_DISABLE_B2F_GUIDANCE_PREFETCH
    const val KEY_BLOCK_INTL_OFFLINE_PACKAGE_INIT = FeatureKeys.KEY_BLOCK_INTL_OFFLINE_PACKAGE_INIT
    const val KEY_DELAY_INTL_FEED_PRELOAD = FeatureKeys.KEY_DELAY_INTL_FEED_PRELOAD
    const val KEY_DELAY_INTL_TASK_SCORE_REFRESH = FeatureKeys.KEY_DELAY_INTL_TASK_SCORE_REFRESH
    const val KEY_BLOCK_INTL_STORY_DOUYIN_INIT = FeatureKeys.KEY_BLOCK_INTL_STORY_DOUYIN_INIT
    const val KEY_DELAY_INTL_NON_CORE_DIFF_SOCKET = FeatureKeys.KEY_DELAY_INTL_NON_CORE_DIFF_SOCKET
    const val KEY_DELAY_INTL_FLOAT_VIEW_STARTUP = FeatureKeys.KEY_DELAY_INTL_FLOAT_VIEW_STARTUP
    const val KEY_BLOCK_INTL_AUDIO_CIRCLE_STARTUP_SHOW = FeatureKeys.KEY_BLOCK_INTL_AUDIO_CIRCLE_STARTUP_SHOW
    const val KEY_BLOCK_INTL_AIGC_WIDGET_BACKGROUND = FeatureKeys.KEY_BLOCK_INTL_AIGC_WIDGET_BACKGROUND
    const val KEY_BLOCK_INTL_ALBUM_AI_INIT = FeatureKeys.KEY_BLOCK_INTL_ALBUM_AI_INIT
    const val KEY_PERFORMANCE_OPTIMIZE = FeatureKeys.KEY_PERFORMANCE_OPTIMIZE
    const val KEY_RESTRICTED_FEATURES_UNLOCKED = "restricted_features_unlocked"
    const val KEY_DISCLAIMER_ACCEPTED = "disclaimer_accepted"

    @Volatile private var prefs: SharedPreferences? = null
    @Volatile private var appContext: Context? = null
    @Volatile private var activePrefsName: String? = null
    @Volatile private var activeModuleStatePrefsName: String? = null
    @Volatile private var settingsSnapshot: SettingsSnapshot = SettingsSnapshot()
    @Volatile private var lastLoggedSettingsSnapshotHash: Int? = null
    @Volatile private var prefsListener: SharedPreferences.OnSharedPreferenceChangeListener? = null

    val isDetailedLoggingEnabled: Boolean get() = settingsSnapshot.isDetailedLoggingEnabled
    val isDexKitSupported: Boolean get() = settingsSnapshot.isDexKitSupported
    val isSplashInterstitialBlockEnabled: Boolean get() = settingsSnapshot.isSplashInterstitialBlockEnabled
    val isHotStartSplashRemoveEnabled: Boolean get() = settingsSnapshot.isHotStartSplashRemoveEnabled
    val isInAppDialogBlocked: Boolean get() = settingsSnapshot.isInAppDialogBlocked
    val isPopupBlockEnabled: Boolean get() = settingsSnapshot.isPopupBlockEnabled
    val isUpdateDialogBlocked: Boolean get() = settingsSnapshot.isUpdateDialogBlocked
    val isFullScreenBackupBlocked: Boolean get() = settingsSnapshot.isFullScreenBackupBlocked
    val isSharePushGuideBlocked: Boolean get() = settingsSnapshot.isSharePushGuideBlocked
    val isAppStoreReviewBlocked: Boolean get() = settingsSnapshot.isAppStoreReviewBlocked
    val isNonWifiDownloadDialogBlocked: Boolean
        get() = settingsSnapshot.isNonWifiDownloadDialogBlocked
    val isNotificationPromptBlocked: Boolean
        get() = settingsSnapshot.isNotificationPromptBlocked
    val isBottomAiReplaced: Boolean get() = settingsSnapshot.isBottomAiReplaced
    val isHomeCustomizeEnabled: Boolean get() = settingsSnapshot.isHomeCustomizeEnabled
    val isHomeTopPromotionHidden: Boolean get() = settingsSnapshot.isHomeTopPromotionHidden
    val isHomeSearchPlaceholderHidden: Boolean get() = settingsSnapshot.isHomeSearchPlaceholderHidden
    val isHomeSearchAigcIconHidden: Boolean get() = settingsSnapshot.isHomeSearchAigcIconHidden
    val isHomeToolbarHidden: Boolean get() = settingsSnapshot.isHomeToolbarHidden
    val isHomeTopBarLockEnabled: Boolean get() = settingsSnapshot.isHomeTopBarLockEnabled
    val homeTopBarLockMode: String get() = settingsSnapshot.homeTopBarLockMode
    val isHomeRecommendSectionHidden: Boolean get() = settingsSnapshot.isHomeRecommendSectionHidden
    val isHomeMemoriesSectionHidden: Boolean get() = settingsSnapshot.isHomeMemoriesSectionHidden
    val isHomeSaveSectionHidden: Boolean get() = settingsSnapshot.isHomeSaveSectionHidden
    val isHomeRecentSectionHidden: Boolean get() = settingsSnapshot.isHomeRecentSectionHidden
    val isHomeRecentSaveCardHidden: Boolean get() = settingsSnapshot.isHomeRecentSaveCardHidden
    val isHomeInspirationSectionHidden: Boolean get() = settingsSnapshot.isHomeInspirationSectionHidden
    val isHomePullUpKukuaiDisabled: Boolean get() = settingsSnapshot.isHomePullUpKukuaiDisabled
    val isHomePullDownRefreshDisabled: Boolean get() = settingsSnapshot.isHomePullDownRefreshDisabled
    val isHomeRecentItemLimitEnabled: Boolean get() = settingsSnapshot.isHomeRecentItemLimitEnabled
    val homeRecentItemLimit: Int get() = settingsSnapshot.homeRecentItemLimit
    val isHomeSaveVerticalLayoutEnabled: Boolean
        get() = settingsSnapshot.isHomeSaveVerticalLayoutEnabled
    val isHomeSaveItemLimitEnabled: Boolean get() = settingsSnapshot.isHomeSaveItemLimitEnabled
    val homeSaveItemLimit: Int get() = settingsSnapshot.homeSaveItemLimit
    val isHomeLinkItemLimitEnabled: Boolean get() = settingsSnapshot.isHomeLinkItemLimitEnabled
    val homeLinkItemLimit: Int get() = settingsSnapshot.homeLinkItemLimit
    val isFilePageCustomizeEnabled: Boolean get() = settingsSnapshot.isFilePageCustomizeEnabled
    val isFilePageBottomSafetyTipHidden: Boolean get() = settingsSnapshot.isFilePageBottomSafetyTipHidden
    val isDownloadPageCustomizeEnabled: Boolean get() = settingsSnapshot.isDownloadPageCustomizeEnabled
    val isDownloadPageGameGuideHidden: Boolean get() = settingsSnapshot.isDownloadPageGameGuideHidden
    val isDownloadPagePromotionAdHidden: Boolean get() = settingsSnapshot.isDownloadPagePromotionAdHidden
    val isDownloadPageMemberPromotionHidden: Boolean get() = settingsSnapshot.isDownloadPageMemberPromotionHidden
    val isSearchPageCustomizeEnabled: Boolean get() = settingsSnapshot.isSearchPageCustomizeEnabled
    val isSearchPageAiEntryHidden: Boolean get() = settingsSnapshot.isSearchPageAiEntryHidden
    val isSearchPagePlaceholderHidden: Boolean get() = settingsSnapshot.isSearchPagePlaceholderHidden
    val isSearchPageHistoryHidden: Boolean get() = settingsSnapshot.isSearchPageHistoryHidden
    val isSearchPageRecommendHidden: Boolean get() = settingsSnapshot.isSearchPageRecommendHidden
    val isIntlSearchPageSvipBannerHidden: Boolean get() = settingsSnapshot.isIntlSearchPageSvipBannerHidden
    val isSearchPageVoiceSearchHidden: Boolean get() = settingsSnapshot.isSearchPageVoiceSearchHidden
    val isStorageRedirectEnabled: Boolean get() = settingsSnapshot.isStorageRedirectEnabled
    val isStorageDownloadRedirectEnabled: Boolean get() = settingsSnapshot.isStorageDownloadRedirectEnabled
    val storageDownloadTreeUri: String? get() = settingsSnapshot.storageDownloadTreeUri
    val isStorageRemoveOuterPathEnabled: Boolean get() = settingsSnapshot.isStorageRemoveOuterPathEnabled
    val isStorageRootGuardEnabled: Boolean get() = settingsSnapshot.isStorageRootGuardEnabled
    val isStorageWechatBackupRedirectEnabled: Boolean get() = settingsSnapshot.isStorageWechatBackupRedirectEnabled
    val isStorageReaderSdkRedirectEnabled: Boolean get() = settingsSnapshot.isStorageReaderSdkRedirectEnabled
    val isTransferSvipCardBlocked: Boolean get() = settingsSnapshot.isTransferSvipCardBlocked
    val isMyPageCustomizeEnabled: Boolean get() = settingsSnapshot.isMyPageCustomizeEnabled
    val isGameCenterRemoved: Boolean get() = settingsSnapshot.isGameCenterRemoved
    val isAboutMeBannerRemoved: Boolean get() = settingsSnapshot.isAboutMeBannerRemoved
    val isMyServiceRemoved: Boolean get() = settingsSnapshot.isMyServiceRemoved
    val isAboutMeCoinCenterBubbleHidden: Boolean get() = settingsSnapshot.isAboutMeCoinCenterBubbleHidden
    val isAboutMeSignInDotHidden: Boolean get() = settingsSnapshot.isAboutMeSignInDotHidden
    val isAboutMeManageSpaceTextHidden: Boolean get() = settingsSnapshot.isAboutMeManageSpaceTextHidden
    val isAboutMeRewardTextHidden: Boolean get() = settingsSnapshot.isAboutMeRewardTextHidden
    val isAboutMeAccountExitTextHidden: Boolean get() = settingsSnapshot.isAboutMeAccountExitTextHidden
    val isAboutMeStarSkinTextHidden: Boolean get() = settingsSnapshot.isAboutMeStarSkinTextHidden
    val isHomeFabRemoved: Boolean get() = settingsSnapshot.isHomeFabRemoved
    val isRenewButtonHidden: Boolean get() = settingsSnapshot.isRenewButtonHidden
    val isBottomBarBadgeBlocked: Boolean get() = settingsSnapshot.isBottomBarBadgeBlocked
    val isAlbumBackupBarBlocked: Boolean get() = settingsSnapshot.isAlbumBackupBarBlocked
    val isAboutMeAiCoinAssetHidden: Boolean get() = settingsSnapshot.isAboutMeAiCoinAssetHidden
    val isMemberCardCustomizeEnabled: Boolean get() = settingsSnapshot.isMemberCardCustomizeEnabled
    val isMemberCardBackgroundReplaced: Boolean get() = settingsSnapshot.isMemberCardBackgroundReplaced
    val memberCardBackgroundUri: String? get() = settingsSnapshot.memberCardBackgroundUri
    val memberCardBackgroundBlurRadius: Int get() = settingsSnapshot.memberCardBackgroundBlurRadius
    val memberCardBackgroundDimLightPercent: Int get() = settingsSnapshot.memberCardBackgroundDimLightPercent
    val memberCardBackgroundDimDarkPercent: Int get() = settingsSnapshot.memberCardBackgroundDimDarkPercent
    val memberCardBackgroundScalePercent: Int get() = settingsSnapshot.memberCardBackgroundScalePercent
    val memberCardBackgroundRotationDegrees: Int get() = settingsSnapshot.memberCardBackgroundRotationDegrees
    val memberCardBackgroundMirror: Boolean get() = settingsSnapshot.memberCardBackgroundMirror
    val memberCardBackgroundOffsetXPermille: Int get() = settingsSnapshot.memberCardBackgroundOffsetXPermille
    val memberCardBackgroundOffsetYPermille: Int get() = settingsSnapshot.memberCardBackgroundOffsetYPermille
    val isMemberCardSizeAdjusted: Boolean get() = settingsSnapshot.isMemberCardSizeAdjusted
    val memberCardWidthDp: Int get() = settingsSnapshot.memberCardWidthDp
    val memberCardHeightDp: Int get() = settingsSnapshot.memberCardHeightDp
    val isMemberCardOperationHidden: Boolean get() = settingsSnapshot.isMemberCardOperationHidden
    val isMemberCardBenefitHidden: Boolean get() = settingsSnapshot.isMemberCardBenefitHidden
    val isMemberCardFirstBenefitHidden: Boolean get() = settingsSnapshot.isMemberCardFirstBenefitHidden
    val isMemberCardSecondBenefitHidden: Boolean get() = settingsSnapshot.isMemberCardSecondBenefitHidden
    val isMemberCardThirdBenefitHidden: Boolean get() = settingsSnapshot.isMemberCardThirdBenefitHidden
    val isMemberCardBenefitBarHidden: Boolean get() = settingsSnapshot.isMemberCardBenefitBarHidden
    val isMemberCardSvipLevelHidden: Boolean get() = settingsSnapshot.isMemberCardSvipLevelHidden
    val isMemberCardSvipStatusHidden: Boolean get() = settingsSnapshot.isMemberCardSvipStatusHidden
    val isMemberCardRenewButtonHidden: Boolean get() = settingsSnapshot.isMemberCardRenewButtonHidden
    val isIntlMemberCardSvipLevelHidden: Boolean get() = settingsSnapshot.isIntlMemberCardSvipLevelHidden
    val isIntlMemberCardUpgradeButtonHidden: Boolean get() = settingsSnapshot.isIntlMemberCardUpgradeButtonHidden
    val isMemberCardClickRemoved: Boolean get() = settingsSnapshot.isMemberCardClickRemoved
    val isMemberCardBackgroundViewedOnClick: Boolean get() = settingsSnapshot.isMemberCardBackgroundViewedOnClick
    val isFollowSystemNightModeEnabled: Boolean get() = settingsSnapshot.isFollowSystemNightModeEnabled
    val isPerformanceOptimizeEnabled: Boolean
        get() = settingsSnapshot.isPerformanceOptimizeEnabled
    val isIntlSplashStartupAccelerateEnabled: Boolean
        get() = settingsSnapshot.isIntlSplashStartupAccelerateEnabled
    val isGarbageCleanServiceRegisterDisabled: Boolean
        get() = settingsSnapshot.isGarbageCleanServiceRegisterDisabled
    val isDatapackSocketRegisterDisabled: Boolean
        get() = settingsSnapshot.isDatapackSocketRegisterDisabled
    val isAigcBackgroundComponentDisabled: Boolean
        get() = settingsSnapshot.isAigcBackgroundComponentDisabled
    val isDynamicPluginAutoDownloadDisabled: Boolean
        get() = settingsSnapshot.isDynamicPluginAutoDownloadDisabled
    val isOemPushServiceDisabled: Boolean
        get() = settingsSnapshot.isOemPushServiceDisabled
    val isVideoAdPreloadDisabled: Boolean
        get() = settingsSnapshot.isVideoAdPreloadDisabled
    val isAdSdkInitDisabled: Boolean
        get() = settingsSnapshot.isAdSdkInitDisabled
    val isSwanPreloadDisabled: Boolean
        get() = settingsSnapshot.isSwanPreloadDisabled
    val isThumbnailOperatorServiceDisabled: Boolean
        get() = settingsSnapshot.isThumbnailOperatorServiceDisabled
    val isIncentiveBusinessServiceDisabled: Boolean
        get() = settingsSnapshot.isIncentiveBusinessServiceDisabled
    val isMediaBrowserServiceAutostartDisabled: Boolean
        get() = settingsSnapshot.isMediaBrowserServiceAutostartDisabled
    val isIconResourceDownloadDisabled: Boolean
        get() = settingsSnapshot.isIconResourceDownloadDisabled
    val isB2fGuidancePrefetchDisabled: Boolean
        get() = settingsSnapshot.isB2fGuidancePrefetchDisabled
    val isIntlOfflinePackageInitBlocked: Boolean
        get() = settingsSnapshot.isIntlOfflinePackageInitBlocked
    val isIntlFeedPreloadDelayed: Boolean
        get() = settingsSnapshot.isIntlFeedPreloadDelayed
    val isIntlTaskScoreRefreshDelayed: Boolean
        get() = settingsSnapshot.isIntlTaskScoreRefreshDelayed
    val isIntlStoryDouyinInitBlocked: Boolean
        get() = settingsSnapshot.isIntlStoryDouyinInitBlocked
    val isIntlNonCoreDiffSocketDelayed: Boolean
        get() = settingsSnapshot.isIntlNonCoreDiffSocketDelayed
    val isIntlFloatViewStartupDelayed: Boolean
        get() = settingsSnapshot.isIntlFloatViewStartupDelayed
    val isIntlAudioCircleStartupShowBlocked: Boolean
        get() = settingsSnapshot.isIntlAudioCircleStartupShowBlocked
    val isIntlAigcWidgetBackgroundBlocked: Boolean
        get() = settingsSnapshot.isIntlAigcWidgetBackgroundBlocked
    val isIntlAlbumAiInitBlocked: Boolean
        get() = settingsSnapshot.isIntlAlbumAiInitBlocked
    val isAutoDailySignInEnabled: Boolean
        get() = settingsSnapshot.isAutoDailySignInEnabled
    val isVideoSpeedUnlockEnabled: Boolean
        get() = settingsSnapshot.isVideoSpeedUnlockEnabled
    val isVideoQualityUnlockEnabled: Boolean
        get() = settingsSnapshot.isVideoQualityUnlockEnabled
    val areRestrictedFeaturesUnlocked: Boolean
        get() = settingsSnapshot.areRestrictedFeaturesUnlocked

    fun init(context: Context) {
        val appCtx = context.applicationContext ?: context
        val targetPrefsName = namespacedUserSettingsPrefsName(appCtx.packageName)
        if (prefs != null && activePrefsName == targetPrefsName) return
        synchronized(this) {
            if (prefs != null && activePrefsName == targetPrefsName) return
            prefsListener?.let { listener ->
                prefs?.unregisterOnSharedPreferenceChangeListener(listener)
            }
            prefsListener = null
            val p = appCtx.getSharedPreferences(targetPrefsName, Context.MODE_PRIVATE)
            appContext = appCtx
            prefs = p
            activePrefsName = targetPrefsName
            activeModuleStatePrefsName = namespacedModuleStatePrefsName(appCtx.packageName)
            XposedCompat.setDetailedLoggingProvider { shouldOutputDetailedLogs() }
            DexKitSettingsRuntime.bindRuntimeProvider(
                appContextProvider = { getAppContext() },
                moduleStatePrefsProvider = { context -> getModuleStatePrefs(context) },
            )
            applyFeatureAvailabilityInternal(
                ConfigHostRuntime.featureStatusMapFor(appCtx),
            )
            ensureUserSettingsVersion(p)

            val snapshot = refreshUserSettingsSnapshot(p)
            StartupSplashSettingsSync.publish(appCtx, snapshot.isAdaptiveStartupSplashEnabled)
            if (snapshot.isDetailedLoggingEnabled) {
                XposedCompat.initializeFileLogging(appCtx)
            }
            logSettingsSnapshot("init", snapshot)
            ensurePrefsListener(p)
        }
    }

    fun disposeForReload() {
        synchronized(this) {
            prefsListener?.let { prefs?.unregisterOnSharedPreferenceChangeListener(it) }
            prefsListener = null
        }
    }

    fun snapshot(): SettingsSnapshot = settingsSnapshot

    fun readHomeTopPromotionHidden(p: SharedPreferences): Boolean {
        return p.getBoolean(KEY_HIDE_HOME_TOP_PROMOTION, false)
    }

    fun normalizeHomeTopBarLockMode(value: String?): String = when (value) {
        HOME_TOP_BAR_LOCK_MODE_EXPANDED -> HOME_TOP_BAR_LOCK_MODE_EXPANDED
        else -> HOME_TOP_BAR_LOCK_MODE_COMPACT
    }

    private fun replaceSettingsSnapshot(snapshot: SettingsSnapshot) {
        settingsSnapshot = snapshot
        com.xiyunmn.puredupan.hook.feature.baidu.shared.startup.StartupSplashDrawable.updateLevels()
    }

    private fun ensurePrefsListener(p: SharedPreferences) {
        if (prefsListener != null) return
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { sharedPrefs, key ->
            synchronized(this@ConfigManager) {
                if (com.xiyunmn.puredupan.hook.runtime.ModuleLifetime.isRetiring) return@OnSharedPreferenceChangeListener
                if (prefs !== sharedPrefs) return@OnSharedPreferenceChangeListener
                if (key in CONTENT_POSITION_CACHE_INVALIDATION_KEYS) {
                    invalidateContentPositionCache(appContext)
                }
                val previousSnapshot = settingsSnapshot
                val snapshot = refreshUserSettingsSnapshot(sharedPrefs)
                if (key == KEY_ADAPTIVE_STARTUP_SPLASH || key == null) {
                    appContext?.let { StartupSplashSettingsSync.publish(it, snapshot.isAdaptiveStartupSplashEnabled) }
                }
                if (
                    snapshot.isDexKitSupported &&
                    snapshot.enablesDexKitTargetComparedTo(previousSnapshot)
                ) {
                    DexKitSettingsRuntime.markFullScanPendingFromConfigListener()
                }
                if (snapshot.isDetailedLoggingEnabled) {
                    appContext?.let { XposedCompat.initializeFileLogging(it) }
                }
                logSettingsSnapshot("prefsChanged", snapshot)
            }
        }
        prefsListener = listener
        p.registerOnSharedPreferenceChangeListener(listener)
    }

    private fun invalidateContentPositionCache(context: Context?) {
        val appCtx = context ?: return
        getModuleStatePrefs(appCtx).edit()
            .remove(KEY_MY_PAGE_CONTENT_POSITION_CACHE_SIGNATURE)
            .remove(KEY_MY_PAGE_CONTENT_POSITION_CACHE_OFFSET_PX)
            .apply()
        XposedCompat.logD("[ConfigManager] content position cache invalidated")
    }

    private fun ensureUserSettingsVersion(p: SharedPreferences) {
        val currentVersion = BuildConfig.VERSION_CODE
        val minSupportedVersion = BuildConfig.MIN_SUPPORTED_USER_SETTINGS_VERSION_CODE
            .coerceAtMost(currentVersion)
        val storedVersion = p.getInt(KEY_USER_SETTINGS_VERSION_CODE, 0)

        if (storedVersion < minSupportedVersion) {
            p.edit()
                .clear()
                .putInt(KEY_USER_SETTINGS_VERSION_CODE, currentVersion)
                .apply()
            XposedCompat.log(
                "[ConfigManager] user settings reset: " +
                    "storedVersion=$storedVersion, minSupportedVersion=$minSupportedVersion, " +
                    "currentVersion=$currentVersion"
            )
            return
        }

        if (storedVersion != currentVersion) {
            p.edit()
                .putInt(KEY_USER_SETTINGS_VERSION_CODE, currentVersion)
                .apply()
        }
    }

    fun getPrefs(context: Context): SharedPreferences {
        prefs?.let { return it }
        init(context)
        prefs?.let { return it }
        val appCtx = context.applicationContext ?: context
        val prefsName = namespacedUserSettingsPrefsName(appCtx.packageName)
        return appCtx.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
    }

    fun getModuleStatePrefs(context: Context): SharedPreferences {
        val appCtx = context.applicationContext ?: context
        return appCtx.getSharedPreferences(
            namespacedModuleStatePrefsName(appCtx.packageName),
            Context.MODE_PRIVATE,
        )
    }

    fun getAppContext(): Context? = appContext

    fun resetRuntimeAfterUserDataClear(context: Context) {
        synchronized(this) {
            prefsListener?.let { listener ->
                prefs?.unregisterOnSharedPreferenceChangeListener(listener)
            }
            prefsListener = null
            prefs = null
            appContext = null
            activePrefsName = null
            activeModuleStatePrefsName = null
            settingsSnapshot = SettingsSnapshot()
        }
        init(context.applicationContext ?: context)
    }

    fun shouldOutputDetailedLogs(): Boolean {
        return settingsSnapshot.isDetailedLoggingEnabled
    }

    private fun refreshUserSettingsSnapshot(p: SharedPreferences): SettingsSnapshot {
        val snapshot = buildSettingsSnapshot(p)
        replaceSettingsSnapshot(snapshot)
        return snapshot
    }

    private fun logSettingsSnapshot(reason: String, snapshot: SettingsSnapshot) {
        if (!snapshot.isDetailedLoggingEnabled) return
        val sanitizedSnapshot = snapshot.copy(
            memberCardBackgroundUri = snapshot.memberCardBackgroundUri?.let { "<set>" },
            storageDownloadTreeUri = snapshot.storageDownloadTreeUri?.let { "<set>" },
        )
        val snapshotHash = sanitizedSnapshot.hashCode()
        val previousHash = lastLoggedSettingsSnapshotHash
        if (previousHash == snapshotHash) return
        lastLoggedSettingsSnapshotHash = snapshotHash
        XposedCompat.logD(
            "[ConfigManager] settings snapshot($reason): " +
                "hash=${snapshotHash.toUInt().toString(16)}, " +
                "previous=${previousHash?.toUInt()?.toString(16) ?: "none"}, " +
                "dexkit=${snapshot.isDexKitSupported}, detailed=${snapshot.isDetailedLoggingEnabled}",
        )
    }

    private fun buildSettingsSnapshot(p: SharedPreferences): SettingsSnapshot {
        fun featureBoolean(key: String, defaultValue: Boolean = false): Boolean {
            return p.getBoolean(key, defaultValue) && isFeatureAvailable(key)
        }
        fun featureInt(key: String, defaultValue: Int): Int {
            return if (isFeatureAvailable(key)) p.getInt(key, defaultValue) else defaultValue
        }
        val selectedMarketingPopups = MarketingPopup.entries.filterTo(linkedSetOf()) { option ->
            isFeatureAvailable(option.key) && MarketingPopup.savedValue(
                option.key, p::contains,
            ) { key -> p.getBoolean(key, false) }
        }
        val hasPopupOptionEnabled = selectedMarketingPopups.isNotEmpty() || featureBoolean(KEY_BLOCK_IN_APP_DIALOG) ||
            featureBoolean(KEY_BLOCK_UPDATE_DIALOG) || featureBoolean(KEY_BLOCK_FULL_SCREEN_BACKUP) ||
            featureBoolean(KEY_BLOCK_SHARE_PUSH_GUIDE) || featureBoolean(KEY_BLOCK_APP_STORE_REVIEW) ||
            featureBoolean(KEY_BLOCK_NON_WIFI_DOWNLOAD_DIALOG) || featureBoolean(KEY_BLOCK_NOTIFICATION_PROMPT) ||
            featureBoolean(KEY_REMOVE_HOME_FAB)
        val popupBlockEnabled = featureBoolean(KEY_POPUP_BLOCK, hasPopupOptionEnabled)
        fun popupBoolean(key: String): Boolean = popupBlockEnabled && featureBoolean(key)
        val homeRecentItemLimitEnabled = featureBoolean(KEY_HOME_RECENT_ITEM_LIMIT_ENABLED, false)
        val homeRecentItemLimit = featureInt(KEY_HOME_RECENT_ITEM_LIMIT, 3).coerceIn(1, 10)
        val homeSaveItemLimitEnabled = featureBoolean(KEY_HOME_SAVE_ITEM_LIMIT_ENABLED, false)
        val homeSaveItemLimit = featureInt(KEY_HOME_SAVE_ITEM_LIMIT, 3).coerceIn(1, 10)
        val homeLinkItemLimitEnabled = featureBoolean(KEY_HOME_LINK_ITEM_LIMIT_ENABLED, false)
        val homeLinkItemLimit = (
            if (isFeatureAvailable(KEY_HOME_LINK_ITEM_LIMIT)) {
                if (p.contains(KEY_HOME_LINK_ITEM_LIMIT)) {
                    p.getInt(KEY_HOME_LINK_ITEM_LIMIT, 3)
                } else {
                    p.getInt(KEY_HOME_SAVE_ITEM_LIMIT, 3)
                }
            } else {
                3
            }
            ).coerceIn(1, 10)
        val memberCardBackgroundReplaced = featureBoolean(KEY_REPLACE_MEMBER_CARD_BACKGROUND)
        val memberCardBackgroundDimLightPercent =
            featureInt(KEY_MEMBER_CARD_BACKGROUND_DIM_LIGHT_PERCENT, 0).coerceIn(0, 100)
        val memberCardBackgroundDimDarkPercent =
            featureInt(KEY_MEMBER_CARD_BACKGROUND_DIM_DARK_PERCENT, 0).coerceIn(0, 100)
        val memberCardBackgroundUri = p.getString(KEY_MEMBER_CARD_BACKGROUND_URI, null)
        val memberCardClickRemoved = featureBoolean(KEY_REMOVE_MEMBER_CARD_CLICK, false)
        val memberCardBackgroundViewedOnClick =
            memberCardBackgroundReplaced &&
                !memberCardBackgroundUri.isNullOrBlank() &&
                featureBoolean(KEY_VIEW_MEMBER_CARD_BACKGROUND_ON_CLICK, false)
        val hasMemberCardOptionEnabled =
            memberCardBackgroundReplaced ||
                memberCardBackgroundDimLightPercent > 0 ||
                memberCardBackgroundDimDarkPercent > 0 ||
                featureBoolean(KEY_MEMBER_CARD_SIZE_ADJUST, false) ||
                featureBoolean(KEY_HIDE_MEMBER_CARD_OPERATION, false) ||
                featureBoolean(KEY_HIDE_MEMBER_CARD_BENEFIT, false) ||
                featureBoolean(KEY_HIDE_MEMBER_CARD_FIRST_BENEFIT, false) ||
                featureBoolean(KEY_HIDE_MEMBER_CARD_SECOND_BENEFIT, false) ||
                featureBoolean(KEY_HIDE_MEMBER_CARD_THIRD_BENEFIT, false) ||
                featureBoolean(KEY_HIDE_MEMBER_CARD_BENEFIT_BAR, false) ||
                featureBoolean(KEY_HIDE_MEMBER_CARD_SVIP_LEVEL, false) ||
                featureBoolean(KEY_HIDE_MEMBER_CARD_SVIP_STATUS, false) ||
                featureBoolean(KEY_HIDE_MEMBER_CARD_RENEW_BUTTON, false) ||
                featureBoolean(KEY_HIDE_INTL_MEMBER_CARD_SVIP_LEVEL, false) ||
                featureBoolean(KEY_HIDE_INTL_MEMBER_CARD_UPGRADE_BUTTON, false) ||
                memberCardClickRemoved ||
                memberCardBackgroundViewedOnClick
        val hasHomeCustomizeOptionEnabled =
            featureBoolean(KEY_HIDE_HOME_TOP_PROMOTION, readHomeTopPromotionHidden(p)) ||
                featureBoolean(KEY_HIDE_HOME_SEARCH_PLACEHOLDER, false) ||
                featureBoolean(KEY_HIDE_HOME_SEARCH_AIGC_ICON, false) ||
                featureBoolean(KEY_HIDE_HOME_TOOLBAR, false) ||
                featureBoolean(KEY_HOME_TOP_BAR_LOCK_ENABLED, false) ||
                featureBoolean(KEY_HIDE_HOME_RECOMMEND_SECTION, false) ||
                featureBoolean(KEY_HIDE_HOME_MEMORIES_SECTION, false) ||
                featureBoolean(KEY_HIDE_HOME_SAVE_SECTION, false) ||
                featureBoolean(KEY_HIDE_HOME_RECENT_SECTION, false) ||
                featureBoolean(KEY_HIDE_HOME_RECENT_SAVE_CARD, false) ||
                featureBoolean(KEY_HIDE_HOME_INSPIRATION_SECTION, false) ||
                featureBoolean(KEY_DISABLE_HOME_PULL_UP_KUKUAI, false) ||
                featureBoolean(KEY_DISABLE_HOME_PULL_DOWN_REFRESH, false) ||
                homeRecentItemLimitEnabled ||
                featureBoolean(KEY_HOME_SAVE_VERTICAL_LAYOUT, false) ||
                homeSaveItemLimitEnabled ||
                homeLinkItemLimitEnabled
        val hasFilePageOptionEnabled =
            featureBoolean(KEY_HIDE_FILE_PAGE_BOTTOM_SAFETY_TIP, false) ||
                featureBoolean(KEY_BLOCK_ALBUM_BACKUP_BAR, false) ||
                featureBoolean(KEY_BLOCK_TRANSFER_SVIP_CARD, false)
        val hasDownloadPageOptionEnabled =
            featureBoolean(KEY_HIDE_DOWNLOAD_PAGE_GAME_GUIDE, false) ||
                featureBoolean(KEY_HIDE_DOWNLOAD_PAGE_PROMOTION_AD, false) ||
                featureBoolean(KEY_HIDE_DOWNLOAD_PAGE_MEMBER_PROMOTION, false)
        val hasSearchPageOptionEnabled =
            featureBoolean(KEY_HIDE_SEARCH_PAGE_AI_ENTRY, false) ||
                featureBoolean(KEY_HIDE_SEARCH_PAGE_PLACEHOLDER, false) ||
                featureBoolean(KEY_HIDE_SEARCH_PAGE_HISTORY, false) ||
                featureBoolean(KEY_HIDE_SEARCH_PAGE_RECOMMEND, false) ||
                featureBoolean(KEY_HIDE_INTL_SEARCH_PAGE_SVIP_BANNER, false) ||
                featureBoolean(KEY_HIDE_SEARCH_PAGE_VOICE_SEARCH, false)
        val myPageContentAutoFollowMemberCard =
            featureBoolean(KEY_MY_PAGE_CONTENT_AUTO_FOLLOW_MEMBER_CARD, false)
        val myPageContentManualOffset =
            !myPageContentAutoFollowMemberCard &&
                featureBoolean(KEY_MY_PAGE_CONTENT_MANUAL_OFFSET, false)
        val hasMyPageOptionEnabled =
            myPageContentAutoFollowMemberCard ||
                myPageContentManualOffset ||
                featureBoolean(KEY_HIDE_RENEW_BUTTON, false) ||
                featureBoolean(KEY_REMOVE_GAME_CENTER, false) ||
                featureBoolean(KEY_REMOVE_ABOUT_ME_BANNER, false) ||
                featureBoolean(KEY_REMOVE_MY_SERVICE, false) ||
                featureBoolean(KEY_HIDE_ABOUT_ME_COIN_CENTER_BUBBLE, false) ||
                featureBoolean(KEY_HIDE_ABOUT_ME_SIGN_IN_DOT, false) ||
                featureBoolean(KEY_HIDE_ABOUT_ME_AI_COIN_ASSET, false) ||
                featureBoolean(KEY_HIDE_ABOUT_ME_MANAGE_SPACE_TEXT, false) ||
                featureBoolean(KEY_HIDE_ABOUT_ME_REWARD_TEXT, false) ||
                featureBoolean(KEY_HIDE_ABOUT_ME_ACCOUNT_EXIT_TEXT, false) ||
                featureBoolean(KEY_HIDE_ABOUT_ME_STAR_SKIN_TEXT, false)
        val hasBottomBarOptionEnabled =
            featureBoolean(KEY_REPLACE_BOTTOM_AI, false) ||
                featureBoolean(KEY_BLOCK_BOTTOM_BADGE, false) ||
                featureBoolean(KEY_HIDE_TAB_FILE, false) ||
                featureBoolean(KEY_HIDE_TAB_SHARE, false) ||
                featureBoolean(KEY_HIDE_TAB_VIP, false) ||
                featureBoolean(KEY_HIDE_TAB_AIGC, false) ||
                featureBoolean(KEY_HIDE_TAB_HOME, false) ||
                featureBoolean(KEY_HIDE_TAB_MINE, false)
        val hasPerformanceOptionEnabled =
            featureBoolean(KEY_DISABLE_GARBAGE_CLEAN_SERVICE_REGISTER, false) ||
                featureBoolean(KEY_DISABLE_DATAPACK_SOCKET_REGISTER, false) ||
                featureBoolean(KEY_DISABLE_AIGC_BACKGROUND_COMPONENT, false) ||
                featureBoolean(KEY_DISABLE_DYNAMIC_PLUGIN_AUTO_DOWNLOAD, false) ||
                featureBoolean(KEY_DISABLE_OEM_PUSH_SERVICE, false) ||
                featureBoolean(KEY_DISABLE_VIDEO_AD_PRELOAD, false) ||
                featureBoolean(KEY_DISABLE_AD_SDK_INIT, false) ||
                featureBoolean(KEY_DISABLE_SWAN_PRELOAD, false) ||
                featureBoolean(KEY_DISABLE_THUMBNAIL_OPERATOR_SERVICE, false) ||
                featureBoolean(KEY_DISABLE_INCENTIVE_BUSINESS_SERVICE, false) ||
                featureBoolean(KEY_DISABLE_MEDIA_BROWSER_SERVICE_AUTOSTART, false) ||
                featureBoolean(KEY_DISABLE_ICON_RESOURCE_DOWNLOAD, false) ||
                featureBoolean(KEY_DISABLE_B2F_GUIDANCE_PREFETCH, false) ||
                featureBoolean(KEY_BLOCK_INTL_OFFLINE_PACKAGE_INIT, false) ||
                featureBoolean(KEY_DELAY_INTL_FEED_PRELOAD, false) ||
                featureBoolean(KEY_DELAY_INTL_TASK_SCORE_REFRESH, false) ||
                featureBoolean(KEY_BLOCK_INTL_STORY_DOUYIN_INIT, false) ||
                featureBoolean(KEY_DELAY_INTL_NON_CORE_DIFF_SOCKET, false) ||
                featureBoolean(KEY_DELAY_INTL_FLOAT_VIEW_STARTUP, false) ||
                featureBoolean(KEY_BLOCK_INTL_AUDIO_CIRCLE_STARTUP_SHOW, false) ||
                featureBoolean(KEY_BLOCK_INTL_AIGC_WIDGET_BACKGROUND, false) ||
                featureBoolean(KEY_BLOCK_INTL_ALBUM_AI_INIT, false)
        val followSystemNightModeEnabled =
            featureBoolean(KEY_FOLLOW_SYSTEM_NIGHT_MODE, false)

        return SettingsSnapshot(
            isDetailedLoggingEnabled = p.getBoolean(KEY_ENABLE_DETAILED_LOGGING, false),
            isDexKitSupported = doesCurrentHostSupportDexKit(),
            isSplashInterstitialBlockEnabled = featureBoolean(KEY_BLOCK_SPLASH_INTERSTITIAL, false),
            isHotStartSplashRemoveEnabled = featureBoolean(KEY_REMOVE_HOT_START_SPLASH, false),
            isPopupBlockEnabled = popupBlockEnabled,
            blockedMarketingPopups = if (popupBlockEnabled) selectedMarketingPopups.toSet() else emptySet(),
            isInAppDialogBlocked = popupBoolean(KEY_BLOCK_IN_APP_DIALOG),
            isUpdateDialogBlocked = popupBoolean(KEY_BLOCK_UPDATE_DIALOG),
            isFullScreenBackupBlocked = popupBoolean(KEY_BLOCK_FULL_SCREEN_BACKUP),
            isSharePushGuideBlocked = popupBoolean(KEY_BLOCK_SHARE_PUSH_GUIDE),
            isAppStoreReviewBlocked = popupBoolean(KEY_BLOCK_APP_STORE_REVIEW),
            isNonWifiDownloadDialogBlocked = popupBoolean(KEY_BLOCK_NON_WIFI_DOWNLOAD_DIALOG),
            isNotificationPromptBlocked = popupBoolean(KEY_BLOCK_NOTIFICATION_PROMPT),
            isBottomAiReplaced = featureBoolean(KEY_REPLACE_BOTTOM_AI, false),
            isHomeCustomizeEnabled = featureBoolean(KEY_HOME_CUSTOMIZE, hasHomeCustomizeOptionEnabled),
            isHomeTopPromotionHidden = featureBoolean(KEY_HIDE_HOME_TOP_PROMOTION, readHomeTopPromotionHidden(p)),
            isHomeSearchPlaceholderHidden = featureBoolean(KEY_HIDE_HOME_SEARCH_PLACEHOLDER, false),
            isHomeSearchAigcIconHidden = featureBoolean(KEY_HIDE_HOME_SEARCH_AIGC_ICON, false),
            isHomeToolbarHidden = featureBoolean(KEY_HIDE_HOME_TOOLBAR, false),
            isHomeTopBarLockEnabled = featureBoolean(KEY_HOME_TOP_BAR_LOCK_ENABLED, false),
            homeTopBarLockMode = normalizeHomeTopBarLockMode(
                if (isFeatureAvailable(KEY_HOME_TOP_BAR_LOCK_MODE)) {
                    p.getString(KEY_HOME_TOP_BAR_LOCK_MODE, HOME_TOP_BAR_LOCK_MODE_COMPACT)
                } else {
                    HOME_TOP_BAR_LOCK_MODE_COMPACT
                },
            ),
            isHomeRecommendSectionHidden = featureBoolean(KEY_HIDE_HOME_RECOMMEND_SECTION, false),
            isHomeMemoriesSectionHidden = featureBoolean(KEY_HIDE_HOME_MEMORIES_SECTION, false),
            isHomeSaveSectionHidden = featureBoolean(KEY_HIDE_HOME_SAVE_SECTION, false),
            isHomeRecentSectionHidden = featureBoolean(KEY_HIDE_HOME_RECENT_SECTION, false),
            isHomeRecentSaveCardHidden = featureBoolean(KEY_HIDE_HOME_RECENT_SAVE_CARD, false),
            isHomeInspirationSectionHidden = featureBoolean(KEY_HIDE_HOME_INSPIRATION_SECTION, false),
            isHomePullUpKukuaiDisabled = featureBoolean(KEY_DISABLE_HOME_PULL_UP_KUKUAI, false),
            isHomePullDownRefreshDisabled = featureBoolean(KEY_DISABLE_HOME_PULL_DOWN_REFRESH, false),
            isHomeRecentItemLimitEnabled = homeRecentItemLimitEnabled,
            homeRecentItemLimit = homeRecentItemLimit,
            isHomeSaveVerticalLayoutEnabled = featureBoolean(KEY_HOME_SAVE_VERTICAL_LAYOUT, false),
            isHomeSaveItemLimitEnabled = homeSaveItemLimitEnabled,
            homeSaveItemLimit = homeSaveItemLimit,
            isHomeLinkItemLimitEnabled = homeLinkItemLimitEnabled,
            homeLinkItemLimit = homeLinkItemLimit,
            isFilePageCustomizeEnabled = featureBoolean(KEY_FILE_PAGE_CUSTOMIZE, hasFilePageOptionEnabled),
            isFilePageBottomSafetyTipHidden = featureBoolean(KEY_HIDE_FILE_PAGE_BOTTOM_SAFETY_TIP, false),
            isDownloadPageCustomizeEnabled = featureBoolean(KEY_DOWNLOAD_PAGE_CUSTOMIZE, hasDownloadPageOptionEnabled),
            isDownloadPageGameGuideHidden = featureBoolean(KEY_HIDE_DOWNLOAD_PAGE_GAME_GUIDE, false),
            isDownloadPagePromotionAdHidden = featureBoolean(KEY_HIDE_DOWNLOAD_PAGE_PROMOTION_AD, false),
            isDownloadPageMemberPromotionHidden = featureBoolean(KEY_HIDE_DOWNLOAD_PAGE_MEMBER_PROMOTION, false),
            isSearchPageCustomizeEnabled = featureBoolean(KEY_SEARCH_PAGE_CUSTOMIZE, hasSearchPageOptionEnabled),
            isSearchPageAiEntryHidden = featureBoolean(KEY_HIDE_SEARCH_PAGE_AI_ENTRY, false),
            isSearchPagePlaceholderHidden = featureBoolean(KEY_HIDE_SEARCH_PAGE_PLACEHOLDER, false),
            isSearchPageHistoryHidden = featureBoolean(KEY_HIDE_SEARCH_PAGE_HISTORY, false),
            isSearchPageRecommendHidden = featureBoolean(KEY_HIDE_SEARCH_PAGE_RECOMMEND, false),
            isIntlSearchPageSvipBannerHidden = featureBoolean(KEY_HIDE_INTL_SEARCH_PAGE_SVIP_BANNER, false),
            isSearchPageVoiceSearchHidden = featureBoolean(KEY_HIDE_SEARCH_PAGE_VOICE_SEARCH, false),
            isStorageRedirectEnabled = featureBoolean(KEY_STORAGE_REDIRECT_ENABLED, false),
            isStorageDownloadRedirectEnabled = featureBoolean(KEY_STORAGE_DOWNLOAD_REDIRECT_ENABLED, false),
            storageDownloadTreeUri = p.getString(KEY_STORAGE_DOWNLOAD_TREE_URI, null),
            isStorageRemoveOuterPathEnabled = featureBoolean(KEY_STORAGE_REMOVE_OUTER_PATH, false),
            isStorageRootGuardEnabled = featureBoolean(KEY_STORAGE_ROOT_GUARD_ENABLED, false),
            isStorageWechatBackupRedirectEnabled = featureBoolean(KEY_STORAGE_WECHAT_BACKUP_REDIRECT_ENABLED, false),
            isStorageReaderSdkRedirectEnabled = featureBoolean(KEY_STORAGE_READER_SDK_REDIRECT_ENABLED, false),
            isTransferSvipCardBlocked = featureBoolean(KEY_BLOCK_TRANSFER_SVIP_CARD, false),
            isMyPageCustomizeEnabled = featureBoolean(KEY_MY_PAGE_CUSTOMIZE, hasMyPageOptionEnabled),
            isMyPageContentAutoFollowMemberCardEnabled = myPageContentAutoFollowMemberCard,
            isMyPageContentManualOffsetEnabled = myPageContentManualOffset,
            myPageContentOffsetYDp = if (isFeatureAvailable(KEY_MY_PAGE_CONTENT_OFFSET_Y_DP)) {
                p.getInt(KEY_MY_PAGE_CONTENT_OFFSET_Y_DP, 0).coerceIn(-160, 160)
            } else {
                0
            },
            isGameCenterRemoved = featureBoolean(KEY_REMOVE_GAME_CENTER, false),
            isAboutMeBannerRemoved = featureBoolean(KEY_REMOVE_ABOUT_ME_BANNER, false),
            isMyServiceRemoved = featureBoolean(KEY_REMOVE_MY_SERVICE, false),
            isAboutMeCoinCenterBubbleHidden = featureBoolean(KEY_HIDE_ABOUT_ME_COIN_CENTER_BUBBLE, false),
            isAboutMeSignInDotHidden = featureBoolean(KEY_HIDE_ABOUT_ME_SIGN_IN_DOT, false),
            isAboutMeManageSpaceTextHidden = featureBoolean(KEY_HIDE_ABOUT_ME_MANAGE_SPACE_TEXT, false),
            isAboutMeRewardTextHidden = featureBoolean(KEY_HIDE_ABOUT_ME_REWARD_TEXT, false),
            isAboutMeAccountExitTextHidden = featureBoolean(KEY_HIDE_ABOUT_ME_ACCOUNT_EXIT_TEXT, false),
            isAboutMeStarSkinTextHidden = featureBoolean(KEY_HIDE_ABOUT_ME_STAR_SKIN_TEXT, false),
            isHomeFabRemoved = popupBoolean(KEY_REMOVE_HOME_FAB),
            isRenewButtonHidden = featureBoolean(KEY_HIDE_RENEW_BUTTON, false),
            isBottomBarBadgeBlocked = featureBoolean(KEY_BLOCK_BOTTOM_BADGE, false),
            isAlbumBackupBarBlocked = featureBoolean(KEY_BLOCK_ALBUM_BACKUP_BAR, false),
            isAboutMeAiCoinAssetHidden = featureBoolean(KEY_HIDE_ABOUT_ME_AI_COIN_ASSET, false),
            isMemberCardCustomizeEnabled = featureBoolean(KEY_MEMBER_CARD_CUSTOMIZE, hasMemberCardOptionEnabled),
            isMemberCardBackgroundReplaced = memberCardBackgroundReplaced,
            memberCardBackgroundUri = memberCardBackgroundUri,
            memberCardBackgroundBlurRadius = if (isFeatureAvailable(KEY_MEMBER_CARD_BACKGROUND_BLUR_RADIUS)) {
                p.getInt(KEY_MEMBER_CARD_BACKGROUND_BLUR_RADIUS, 0)
            } else {
                0
            },
            memberCardBackgroundDimLightPercent = memberCardBackgroundDimLightPercent,
            memberCardBackgroundDimDarkPercent = memberCardBackgroundDimDarkPercent,
            memberCardBackgroundScalePercent = p.getInt(KEY_MEMBER_CARD_BACKGROUND_SCALE_PERCENT, 100)
                .coerceIn(100, 300),
            memberCardBackgroundRotationDegrees = p.getInt(KEY_MEMBER_CARD_BACKGROUND_ROTATION_DEGREES, 0)
                .floorMod360(),
            memberCardBackgroundMirror = p.getBoolean(KEY_MEMBER_CARD_BACKGROUND_MIRROR, false),
            memberCardBackgroundOffsetXPermille = p.getInt(KEY_MEMBER_CARD_BACKGROUND_OFFSET_X_PERMILLE, 0)
                .coerceIn(-1000, 1000),
            memberCardBackgroundOffsetYPermille = p.getInt(KEY_MEMBER_CARD_BACKGROUND_OFFSET_Y_PERMILLE, 0)
                .coerceIn(-1000, 1000),
            isMemberCardSizeAdjusted = featureBoolean(KEY_MEMBER_CARD_SIZE_ADJUST, false),
            memberCardWidthDp = if (isFeatureAvailable(KEY_MEMBER_CARD_SIZE_WIDTH_DP)) {
                p.getInt(KEY_MEMBER_CARD_SIZE_WIDTH_DP, 0)
            } else {
                0
            },
            memberCardHeightDp = if (isFeatureAvailable(KEY_MEMBER_CARD_SIZE_HEIGHT_DP)) {
                p.getInt(KEY_MEMBER_CARD_SIZE_HEIGHT_DP, 0).coerceIn(0, 560)
            } else {
                0
            },
            isMemberCardOperationHidden = featureBoolean(KEY_HIDE_MEMBER_CARD_OPERATION, false),
            isMemberCardBenefitHidden = featureBoolean(KEY_HIDE_MEMBER_CARD_BENEFIT, false),
            isMemberCardFirstBenefitHidden = featureBoolean(KEY_HIDE_MEMBER_CARD_FIRST_BENEFIT, false),
            isMemberCardSecondBenefitHidden = featureBoolean(KEY_HIDE_MEMBER_CARD_SECOND_BENEFIT, false),
            isMemberCardThirdBenefitHidden = featureBoolean(KEY_HIDE_MEMBER_CARD_THIRD_BENEFIT, false),
            isMemberCardBenefitBarHidden = featureBoolean(KEY_HIDE_MEMBER_CARD_BENEFIT_BAR, false),
            isMemberCardSvipLevelHidden = featureBoolean(KEY_HIDE_MEMBER_CARD_SVIP_LEVEL, false),
            isMemberCardSvipStatusHidden = featureBoolean(KEY_HIDE_MEMBER_CARD_SVIP_STATUS, false),
            isMemberCardRenewButtonHidden = featureBoolean(KEY_HIDE_MEMBER_CARD_RENEW_BUTTON, false),
            isIntlMemberCardSvipLevelHidden = featureBoolean(KEY_HIDE_INTL_MEMBER_CARD_SVIP_LEVEL, false),
            isIntlMemberCardUpgradeButtonHidden = featureBoolean(
                KEY_HIDE_INTL_MEMBER_CARD_UPGRADE_BUTTON,
                false,
            ),
            isMemberCardClickRemoved = memberCardClickRemoved,
            isMemberCardBackgroundViewedOnClick = memberCardBackgroundViewedOnClick,
            isFollowSystemNightModeEnabled = followSystemNightModeEnabled,
            isAdaptiveStartupSplashEnabled = featureBoolean(KEY_ADAPTIVE_STARTUP_SPLASH),
            isDefaultStartupTabEnabled = featureBoolean(KEY_DEFAULT_STARTUP_TAB_ENABLED),
            defaultStartupTab = if (isFeatureAvailable(KEY_DEFAULT_STARTUP_TAB)) {
                p.getString(KEY_DEFAULT_STARTUP_TAB, null)
            } else null,
            isDownloadOpenWithEnabled = featureBoolean(KEY_DOWNLOAD_OPEN_WITH),
            isAutoDailySignInEnabled = featureBoolean(KEY_AUTO_DAILY_SIGN_IN, false),
            isVideoSpeedUnlockEnabled = featureBoolean(KEY_UNLOCK_VIDEO_SPEED, false),
            isVideoQualityUnlockEnabled = featureBoolean(KEY_UNLOCK_VIDEO_QUALITY, false),
            isPerformanceOptimizeEnabled = featureBoolean(KEY_PERFORMANCE_OPTIMIZE, hasPerformanceOptionEnabled),
            isIntlSplashStartupAccelerateEnabled = featureBoolean(
                KEY_ACCELERATE_INTL_SPLASH_STARTUP,
                false,
            ),
            isGarbageCleanServiceRegisterDisabled = featureBoolean(
                KEY_DISABLE_GARBAGE_CLEAN_SERVICE_REGISTER,
                false,
            ),
            isDatapackSocketRegisterDisabled = featureBoolean(
                KEY_DISABLE_DATAPACK_SOCKET_REGISTER,
                false,
            ),
            isAigcBackgroundComponentDisabled = featureBoolean(
                KEY_DISABLE_AIGC_BACKGROUND_COMPONENT,
                false,
            ),
            isDynamicPluginAutoDownloadDisabled = featureBoolean(
                KEY_DISABLE_DYNAMIC_PLUGIN_AUTO_DOWNLOAD,
                false,
            ),
            isOemPushServiceDisabled = featureBoolean(
                KEY_DISABLE_OEM_PUSH_SERVICE,
                false,
            ),
            isVideoAdPreloadDisabled = featureBoolean(
                KEY_DISABLE_VIDEO_AD_PRELOAD,
                false,
            ),
            isAdSdkInitDisabled = featureBoolean(
                KEY_DISABLE_AD_SDK_INIT,
                false,
            ),
            isSwanPreloadDisabled = featureBoolean(
                KEY_DISABLE_SWAN_PRELOAD,
                false,
            ),
            isThumbnailOperatorServiceDisabled = featureBoolean(
                KEY_DISABLE_THUMBNAIL_OPERATOR_SERVICE,
                false,
            ),
            isIncentiveBusinessServiceDisabled = featureBoolean(
                KEY_DISABLE_INCENTIVE_BUSINESS_SERVICE,
                false,
            ),
            isMediaBrowserServiceAutostartDisabled = featureBoolean(
                KEY_DISABLE_MEDIA_BROWSER_SERVICE_AUTOSTART,
                false,
            ),
            isIconResourceDownloadDisabled = featureBoolean(
                KEY_DISABLE_ICON_RESOURCE_DOWNLOAD,
                false,
            ),
            isB2fGuidancePrefetchDisabled = featureBoolean(
                KEY_DISABLE_B2F_GUIDANCE_PREFETCH,
                false,
            ),
            isIntlOfflinePackageInitBlocked = featureBoolean(
                KEY_BLOCK_INTL_OFFLINE_PACKAGE_INIT,
                false,
            ),
            isIntlFeedPreloadDelayed = featureBoolean(
                KEY_DELAY_INTL_FEED_PRELOAD,
                false,
            ),
            isIntlTaskScoreRefreshDelayed = featureBoolean(
                KEY_DELAY_INTL_TASK_SCORE_REFRESH,
                false,
            ),
            isIntlStoryDouyinInitBlocked = featureBoolean(
                KEY_BLOCK_INTL_STORY_DOUYIN_INIT,
                false,
            ),
            isIntlNonCoreDiffSocketDelayed = featureBoolean(
                KEY_DELAY_INTL_NON_CORE_DIFF_SOCKET,
                false,
            ),
            isIntlFloatViewStartupDelayed = featureBoolean(
                KEY_DELAY_INTL_FLOAT_VIEW_STARTUP,
                false,
            ),
            isIntlAudioCircleStartupShowBlocked = featureBoolean(
                KEY_BLOCK_INTL_AUDIO_CIRCLE_STARTUP_SHOW,
                false,
            ),
            isIntlAigcWidgetBackgroundBlocked = featureBoolean(
                KEY_BLOCK_INTL_AIGC_WIDGET_BACKGROUND,
                false,
            ),
            isIntlAlbumAiInitBlocked = featureBoolean(
                KEY_BLOCK_INTL_ALBUM_AI_INIT,
                false,
            ),
            isBottomBarCustomEnabled = featureBoolean(KEY_CUSTOM_BOTTOM_BAR, hasBottomBarOptionEnabled),
            isBottomBarTabFileHidden = featureBoolean(KEY_HIDE_TAB_FILE, false),
            isBottomBarTabShareHidden = featureBoolean(KEY_HIDE_TAB_SHARE, false),
            isBottomBarTabVipHidden = featureBoolean(KEY_HIDE_TAB_VIP, false),
            isBottomBarTabAigcHidden = featureBoolean(KEY_HIDE_TAB_AIGC, false),
            isBottomBarTabHomeHidden = featureBoolean(KEY_HIDE_TAB_HOME, false),
            isBottomBarTabMineHidden = featureBoolean(KEY_HIDE_TAB_MINE, false),
            areRestrictedFeaturesUnlocked = p.getBoolean(KEY_RESTRICTED_FEATURES_UNLOCKED, false),
        )
    }

    private fun doesCurrentHostSupportDexKit(): Boolean {
        val packageName = appContext?.packageName ?: XposedCompat.currentPackageName() ?: return false
        return ConfigHostRuntime.supportsDexKit(packageName)
    }

    private fun Int.floorMod360(): Int {
        return ((this % 360) + 360) % 360
    }

    fun isFeatureAvailable(featureKey: String): Boolean {
        return FeatureAvailabilityRuntime.isAvailable(featureKey)
    }

    fun applyFeatureAvailability(
        context: Context,
        featureStatusMap: Map<String, FeatureAvailabilityStatus>,
        refreshRuntime: Boolean = false,
    ) {
        applyFeatureAvailabilityInternal(featureStatusMap)

        if (refreshRuntime) {
            val snapshot = refreshUserSettingsSnapshot(getPrefs(context))
            logSettingsSnapshot("featureAvailability", snapshot)
        }
    }

    private fun applyFeatureAvailabilityInternal(
        featureStatusMap: Map<String, FeatureAvailabilityStatus>,
    ) {
        FeatureAvailabilityRuntime.apply(featureStatusMap)
    }

    // 底栏定制

    const val KEY_CUSTOM_BOTTOM_BAR = FeatureKeys.KEY_CUSTOM_BOTTOM_BAR
    const val KEY_HIDE_TAB_FILE = FeatureKeys.KEY_HIDE_TAB_FILE
    const val KEY_HIDE_TAB_SHARE = FeatureKeys.KEY_HIDE_TAB_SHARE
    const val KEY_HIDE_TAB_VIP = FeatureKeys.KEY_HIDE_TAB_VIP
    const val KEY_HIDE_TAB_AIGC = FeatureKeys.KEY_HIDE_TAB_AIGC
    const val KEY_HIDE_TAB_HOME = FeatureKeys.KEY_HIDE_TAB_HOME
    const val KEY_HIDE_TAB_MINE = FeatureKeys.KEY_HIDE_TAB_MINE

    val isBottomBarCustomEnabled: Boolean get() = settingsSnapshot.isBottomBarCustomEnabled
    val isBottomBarTabFileHidden: Boolean get() = settingsSnapshot.isBottomBarTabFileHidden
    val isBottomBarTabShareHidden: Boolean get() = settingsSnapshot.isBottomBarTabShareHidden
    val isBottomBarTabVipHidden: Boolean get() = settingsSnapshot.isBottomBarTabVipHidden
    val isBottomBarTabAigcHidden: Boolean get() = settingsSnapshot.isBottomBarTabAigcHidden
    val isBottomBarTabHomeHidden: Boolean get() = settingsSnapshot.isBottomBarTabHomeHidden
    val isBottomBarTabMineHidden: Boolean get() = settingsSnapshot.isBottomBarTabMineHidden

    data class BottomBarTabSelection(
        val hideFile: Boolean = false,
        val hideShare: Boolean = false,
        val hideVip: Boolean = false,
        val hideAigc: Boolean = false,
        val hideHome: Boolean = false,
        val hideMine: Boolean = false,
    ) {
        /** 计算可见标签数量，至少保留一个。 */
        val visibleCount: Int get() = 6 - listOf(hideFile, hideShare, hideVip, hideAigc, hideHome, hideMine).count { it }

        fun hasVisibleTab(): Boolean = visibleCount >= 1
    }

    fun normalizeBottomBarSelection(selection: BottomBarTabSelection): BottomBarTabSelection {
        if (selection.hasVisibleTab()) return selection
        // 全部隐藏时保留首页。
        return BottomBarTabSelection(
            hideFile = true, hideShare = true, hideVip = true, hideAigc = true,
            hideHome = false, hideMine = true,
        )
    }

    fun isDisclaimerAccepted(context: Context): Boolean {
        return getPrefs(context).getBoolean(KEY_DISCLAIMER_ACCEPTED, false)
    }

    fun setDisclaimerAccepted(context: Context) {
        val p = getPrefs(context)
        if (p.edit().putBoolean(KEY_DISCLAIMER_ACCEPTED, true).commit()) {
            refreshUserSettingsSnapshot(p)
        }
    }

    fun setRestrictedFeaturesUnlocked(context: Context, unlocked: Boolean) {
        val p = getPrefs(context)
        if (p.edit().putBoolean(KEY_RESTRICTED_FEATURES_UNLOCKED, unlocked).commit()) {
            refreshUserSettingsSnapshot(p)
        }
    }

    fun resetUserSettings(context: Context): Boolean {
        val p = getPrefs(context)
        val success = p.edit()
            .clear()
            .putInt(KEY_USER_SETTINGS_VERSION_CODE, BuildConfig.VERSION_CODE)
            .commit()
        if (success) {
            val snapshot = refreshUserSettingsSnapshot(p)
            logSettingsSnapshot("resetUserSettings", snapshot)
        }
        return success
    }

    fun userSettingsPrefsNameFor(packageName: String): String {
        return namespacedUserSettingsPrefsName(packageName)
    }

    fun moduleStatePrefsNameFor(packageName: String): String {
        return namespacedModuleStatePrefsName(packageName)
    }

    private fun namespacedUserSettingsPrefsName(packageName: String): String {
        return "${USER_SETTINGS_PREFS_NAME}_${sanitizePackageName(packageName)}"
    }

    private fun namespacedModuleStatePrefsName(packageName: String): String {
        return "${MODULE_STATE_PREFS_NAME}_${sanitizePackageName(packageName)}"
    }

    private fun sanitizePackageName(packageName: String): String {
        val fallbackPackageName = ConfigHostRuntime.canonicalPackageNameOrSelf(packageName)
        val effectivePackageName = packageName.ifBlank { fallbackPackageName.ifBlank { "unknown" } }
        return effectivePackageName
            .replace(':', '_')
            .replace('.', '_')
    }

}
