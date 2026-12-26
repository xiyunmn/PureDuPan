package com.xiyunmn.puredupan.hook.settings.registry

import android.content.Context
import android.content.SharedPreferences
import com.xiyunmn.puredupan.hook.config.ConfigManager
import com.xiyunmn.puredupan.hook.config.StartupTabCache
import com.xiyunmn.puredupan.hook.config.model.StartupTab
import com.xiyunmn.puredupan.hook.config.model.FeatureAvailabilityStatus

internal object SettingsUserState {
    fun popupBoolean(prefs: SharedPreferences, key: String): Boolean =
        prefs.getBoolean(key, false)

    const val KEY_ENABLE_DETAILED_LOGGING = ConfigManager.KEY_ENABLE_DETAILED_LOGGING
    const val KEY_DEXKIT_STATUS = ConfigManager.KEY_DEXKIT_STATUS
    const val KEY_SHOW_DEVICE_FINGERPRINT = ConfigManager.KEY_SHOW_DEVICE_FINGERPRINT
    const val KEY_BLOCK_SPLASH_INTERSTITIAL = ConfigManager.KEY_BLOCK_SPLASH_INTERSTITIAL
    const val KEY_REMOVE_HOT_START_SPLASH = ConfigManager.KEY_REMOVE_HOT_START_SPLASH
    const val KEY_BLOCK_IN_APP_DIALOG = ConfigManager.KEY_BLOCK_IN_APP_DIALOG
    const val KEY_POPUP_BLOCK = ConfigManager.KEY_POPUP_BLOCK
    const val KEY_BLOCK_POPUP_OPERATION_ANIMATION = ConfigManager.KEY_BLOCK_POPUP_OPERATION_ANIMATION
    const val KEY_BLOCK_POPUP_OPERATION_AFX = ConfigManager.KEY_BLOCK_POPUP_OPERATION_AFX
    const val KEY_BLOCK_POPUP_NEW_USER_OFFER = ConfigManager.KEY_BLOCK_POPUP_NEW_USER_OFFER
    const val KEY_BLOCK_POPUP_NEW_USER_REWARD = ConfigManager.KEY_BLOCK_POPUP_NEW_USER_REWARD
    const val KEY_BLOCK_POPUP_NEW_USER_REWARD_V2 = ConfigManager.KEY_BLOCK_POPUP_NEW_USER_REWARD_V2
    const val KEY_BLOCK_POPUP_COIN_PROMOTION = ConfigManager.KEY_BLOCK_POPUP_COIN_PROMOTION
    const val KEY_BLOCK_POPUP_COUPON_GIFT_V3 = ConfigManager.KEY_BLOCK_POPUP_COUPON_GIFT_V3
    const val KEY_BLOCK_POPUP_COUPON_GIFT_V2 = ConfigManager.KEY_BLOCK_POPUP_COUPON_GIFT_V2
    const val KEY_BLOCK_POPUP_LIFE_COUPON = ConfigManager.KEY_BLOCK_POPUP_LIFE_COUPON
    const val KEY_BLOCK_POPUP_LIFE_PRODUCT = ConfigManager.KEY_BLOCK_POPUP_LIFE_PRODUCT
    const val KEY_BLOCK_POPUP_LIFE_PRODUCT_V3 = ConfigManager.KEY_BLOCK_POPUP_LIFE_PRODUCT_V3
    const val KEY_BLOCK_POPUP_LIFE_V10 = ConfigManager.KEY_BLOCK_POPUP_LIFE_V10
    const val KEY_BLOCK_POPUP_LIFE_V10_REPURCHASE = ConfigManager.KEY_BLOCK_POPUP_LIFE_V10_REPURCHASE
    const val KEY_BLOCK_POPUP_LIFE_COMBO = ConfigManager.KEY_BLOCK_POPUP_LIFE_COMBO
    const val KEY_BLOCK_POPUP_LIFE_LIMITED = ConfigManager.KEY_BLOCK_POPUP_LIFE_LIMITED
    const val KEY_BLOCK_POPUP_LIFE_RETENTION = ConfigManager.KEY_BLOCK_POPUP_LIFE_RETENTION
    const val KEY_BLOCK_POPUP_LIFE_PRICE_UPGRADE = ConfigManager.KEY_BLOCK_POPUP_LIFE_PRICE_UPGRADE
    const val KEY_BLOCK_POPUP_OVERDUE_UNION = ConfigManager.KEY_BLOCK_POPUP_OVERDUE_UNION
    const val KEY_BLOCK_POPUP_OVERDUE_COUPON = ConfigManager.KEY_BLOCK_POPUP_OVERDUE_COUPON
    const val KEY_BLOCK_POPUP_OVERDUE_PRODUCT = ConfigManager.KEY_BLOCK_POPUP_OVERDUE_PRODUCT
    const val KEY_BLOCK_POPUP_MY_PAGE_OFFER = ConfigManager.KEY_BLOCK_POPUP_MY_PAGE_OFFER
    const val KEY_BLOCK_POPUP_INCENTIVE_ENTRANCE = ConfigManager.KEY_BLOCK_POPUP_INCENTIVE_ENTRANCE
    const val KEY_BLOCK_POPUP_INCENTIVE_GUIDE = ConfigManager.KEY_BLOCK_POPUP_INCENTIVE_GUIDE
    const val KEY_BLOCK_POPUP_INCENTIVE_NEXT = ConfigManager.KEY_BLOCK_POPUP_INCENTIVE_NEXT
    const val KEY_BLOCK_POPUP_FREE_MODE = ConfigManager.KEY_BLOCK_POPUP_FREE_MODE
    const val KEY_BLOCK_POPUP_FREE_MODE_NEW = ConfigManager.KEY_BLOCK_POPUP_FREE_MODE_NEW
    const val KEY_BLOCK_POPUP_FREE_MODE_FLOAT = ConfigManager.KEY_BLOCK_POPUP_FREE_MODE_FLOAT
    const val KEY_BLOCK_POPUP_MIGHTY_MARKETING = ConfigManager.KEY_BLOCK_POPUP_MIGHTY_MARKETING
    const val KEY_BLOCK_POPUP_MODERATE_MARKETING = ConfigManager.KEY_BLOCK_POPUP_MODERATE_MARKETING
    const val KEY_BLOCK_POPUP_SEARCH_WIDGET = ConfigManager.KEY_BLOCK_POPUP_SEARCH_WIDGET
    const val KEY_BLOCK_POPUP_NOVEL_WIDGET = ConfigManager.KEY_BLOCK_POPUP_NOVEL_WIDGET
    const val KEY_BLOCK_POPUP_RECENT_WIDGET = ConfigManager.KEY_BLOCK_POPUP_RECENT_WIDGET
    const val KEY_BLOCK_POPUP_SHARE_WIDGET = ConfigManager.KEY_BLOCK_POPUP_SHARE_WIDGET
    const val KEY_BLOCK_POPUP_AIGC_WIDGET = ConfigManager.KEY_BLOCK_POPUP_AIGC_WIDGET
    const val KEY_BLOCK_POPUP_STORY_WIDGET = ConfigManager.KEY_BLOCK_POPUP_STORY_WIDGET
    const val KEY_BLOCK_POPUP_LISTEN_NOTE_WIDGET = ConfigManager.KEY_BLOCK_POPUP_LISTEN_NOTE_WIDGET
    const val KEY_BLOCK_POPUP_SEARCH_MEMBERSHIP = ConfigManager.KEY_BLOCK_POPUP_SEARCH_MEMBERSHIP
    const val KEY_BLOCK_POPUP_TRANSFER_COUPON = ConfigManager.KEY_BLOCK_POPUP_TRANSFER_COUPON
    const val KEY_BLOCK_POPUP_TRANSFER_LIMIT = ConfigManager.KEY_BLOCK_POPUP_TRANSFER_LIMIT
    const val KEY_BLOCK_POPUP_TRANSFER_SPACE = ConfigManager.KEY_BLOCK_POPUP_TRANSFER_SPACE
    const val KEY_BLOCK_UPDATE_DIALOG = ConfigManager.KEY_BLOCK_UPDATE_DIALOG
    const val KEY_BLOCK_FULL_SCREEN_BACKUP = ConfigManager.KEY_BLOCK_FULL_SCREEN_BACKUP
    const val KEY_BLOCK_SHARE_PUSH_GUIDE = ConfigManager.KEY_BLOCK_SHARE_PUSH_GUIDE
    const val KEY_BLOCK_APP_STORE_REVIEW = ConfigManager.KEY_BLOCK_APP_STORE_REVIEW
    const val KEY_BLOCK_NON_WIFI_DOWNLOAD_DIALOG =
        ConfigManager.KEY_BLOCK_NON_WIFI_DOWNLOAD_DIALOG
    const val KEY_BLOCK_NOTIFICATION_PROMPT = ConfigManager.KEY_BLOCK_NOTIFICATION_PROMPT
    const val KEY_REPLACE_BOTTOM_AI = ConfigManager.KEY_REPLACE_BOTTOM_AI
    const val KEY_HOME_CUSTOMIZE = ConfigManager.KEY_HOME_CUSTOMIZE
    const val KEY_HIDE_HOME_TOP_PROMOTION = ConfigManager.KEY_HIDE_HOME_TOP_PROMOTION
    const val KEY_HIDE_HOME_SEARCH_PLACEHOLDER = ConfigManager.KEY_HIDE_HOME_SEARCH_PLACEHOLDER
    const val KEY_HIDE_HOME_SEARCH_AIGC_ICON = ConfigManager.KEY_HIDE_HOME_SEARCH_AIGC_ICON
    const val KEY_HIDE_HOME_TOOLBAR = ConfigManager.KEY_HIDE_HOME_TOOLBAR
    const val KEY_HOME_TOP_BAR_LOCK_ENABLED = ConfigManager.KEY_HOME_TOP_BAR_LOCK_ENABLED
    const val KEY_HOME_TOP_BAR_LOCK_MODE = ConfigManager.KEY_HOME_TOP_BAR_LOCK_MODE
    const val HOME_TOP_BAR_LOCK_MODE_COMPACT = ConfigManager.HOME_TOP_BAR_LOCK_MODE_COMPACT
    const val HOME_TOP_BAR_LOCK_MODE_EXPANDED = ConfigManager.HOME_TOP_BAR_LOCK_MODE_EXPANDED
    const val KEY_HIDE_HOME_RECOMMEND_SECTION = ConfigManager.KEY_HIDE_HOME_RECOMMEND_SECTION
    const val KEY_HIDE_HOME_MEMORIES_SECTION = ConfigManager.KEY_HIDE_HOME_MEMORIES_SECTION
    const val KEY_HIDE_HOME_SAVE_SECTION = ConfigManager.KEY_HIDE_HOME_SAVE_SECTION
    const val KEY_HIDE_HOME_RECENT_SECTION = ConfigManager.KEY_HIDE_HOME_RECENT_SECTION
    const val KEY_HIDE_HOME_RECENT_SAVE_CARD = ConfigManager.KEY_HIDE_HOME_RECENT_SAVE_CARD
    const val KEY_HIDE_HOME_INSPIRATION_SECTION = ConfigManager.KEY_HIDE_HOME_INSPIRATION_SECTION
    const val KEY_DISABLE_HOME_PULL_UP_KUKUAI = ConfigManager.KEY_DISABLE_HOME_PULL_UP_KUKUAI
    const val KEY_DISABLE_HOME_PULL_DOWN_REFRESH = ConfigManager.KEY_DISABLE_HOME_PULL_DOWN_REFRESH
    const val KEY_HOME_RECENT_ITEM_LIMIT_ENABLED = ConfigManager.KEY_HOME_RECENT_ITEM_LIMIT_ENABLED
    const val KEY_HOME_RECENT_ITEM_LIMIT = ConfigManager.KEY_HOME_RECENT_ITEM_LIMIT
    const val KEY_HOME_SAVE_VERTICAL_LAYOUT = ConfigManager.KEY_HOME_SAVE_VERTICAL_LAYOUT
    const val KEY_HOME_SAVE_ITEM_LIMIT_ENABLED = ConfigManager.KEY_HOME_SAVE_ITEM_LIMIT_ENABLED
    const val KEY_HOME_SAVE_ITEM_LIMIT = ConfigManager.KEY_HOME_SAVE_ITEM_LIMIT
    const val KEY_HOME_LINK_ITEM_LIMIT_ENABLED = ConfigManager.KEY_HOME_LINK_ITEM_LIMIT_ENABLED
    const val KEY_HOME_LINK_ITEM_LIMIT = ConfigManager.KEY_HOME_LINK_ITEM_LIMIT
    const val HOME_RECENT_ITEM_LIMIT_MIN = 1
    const val HOME_RECENT_ITEM_LIMIT_MAX = 10
    const val HOME_RECENT_ITEM_LIMIT_DEFAULT = 3
    const val HOME_SAVE_ITEM_LIMIT_MIN = 1
    const val HOME_SAVE_ITEM_LIMIT_MAX = 10
    const val HOME_SAVE_ITEM_LIMIT_DEFAULT = 3
    const val HOME_LINK_ITEM_LIMIT_MIN = 1
    const val HOME_LINK_ITEM_LIMIT_MAX = 10
    const val HOME_LINK_ITEM_LIMIT_DEFAULT = 3
    const val KEY_FILE_PAGE_CUSTOMIZE = ConfigManager.KEY_FILE_PAGE_CUSTOMIZE
    const val KEY_HIDE_FILE_PAGE_BOTTOM_SAFETY_TIP =
        ConfigManager.KEY_HIDE_FILE_PAGE_BOTTOM_SAFETY_TIP
    const val KEY_DOWNLOAD_PAGE_CUSTOMIZE = ConfigManager.KEY_DOWNLOAD_PAGE_CUSTOMIZE
    const val KEY_HIDE_DOWNLOAD_PAGE_GAME_GUIDE =
        ConfigManager.KEY_HIDE_DOWNLOAD_PAGE_GAME_GUIDE
    const val KEY_HIDE_DOWNLOAD_PAGE_PROMOTION_AD =
        ConfigManager.KEY_HIDE_DOWNLOAD_PAGE_PROMOTION_AD
    const val KEY_HIDE_DOWNLOAD_PAGE_MEMBER_PROMOTION =
        ConfigManager.KEY_HIDE_DOWNLOAD_PAGE_MEMBER_PROMOTION
    const val KEY_SEARCH_PAGE_CUSTOMIZE = ConfigManager.KEY_SEARCH_PAGE_CUSTOMIZE
    const val KEY_HIDE_SEARCH_PAGE_AI_ENTRY = ConfigManager.KEY_HIDE_SEARCH_PAGE_AI_ENTRY
    const val KEY_HIDE_SEARCH_PAGE_PLACEHOLDER = ConfigManager.KEY_HIDE_SEARCH_PAGE_PLACEHOLDER
    const val KEY_HIDE_SEARCH_PAGE_HISTORY = ConfigManager.KEY_HIDE_SEARCH_PAGE_HISTORY
    const val KEY_HIDE_SEARCH_PAGE_RECOMMEND = ConfigManager.KEY_HIDE_SEARCH_PAGE_RECOMMEND
    const val KEY_HIDE_INTL_SEARCH_PAGE_SVIP_BANNER = ConfigManager.KEY_HIDE_INTL_SEARCH_PAGE_SVIP_BANNER
    const val KEY_HIDE_SEARCH_PAGE_VOICE_SEARCH = ConfigManager.KEY_HIDE_SEARCH_PAGE_VOICE_SEARCH
    const val KEY_STORAGE_REDIRECT_ENABLED = ConfigManager.KEY_STORAGE_REDIRECT_ENABLED
    const val KEY_STORAGE_DOWNLOAD_REDIRECT_ENABLED = ConfigManager.KEY_STORAGE_DOWNLOAD_REDIRECT_ENABLED
    const val KEY_STORAGE_DOWNLOAD_TREE_URI = ConfigManager.KEY_STORAGE_DOWNLOAD_TREE_URI
    const val KEY_STORAGE_REMOVE_OUTER_PATH = ConfigManager.KEY_STORAGE_REMOVE_OUTER_PATH
    const val KEY_STORAGE_ROOT_GUARD_ENABLED = ConfigManager.KEY_STORAGE_ROOT_GUARD_ENABLED
    const val KEY_STORAGE_WECHAT_BACKUP_REDIRECT_ENABLED = ConfigManager.KEY_STORAGE_WECHAT_BACKUP_REDIRECT_ENABLED
    const val KEY_STORAGE_READER_SDK_REDIRECT_ENABLED = ConfigManager.KEY_STORAGE_READER_SDK_REDIRECT_ENABLED
    const val KEY_BLOCK_TRANSFER_SVIP_CARD = ConfigManager.KEY_BLOCK_TRANSFER_SVIP_CARD
    const val KEY_MY_PAGE_CUSTOMIZE = ConfigManager.KEY_MY_PAGE_CUSTOMIZE
    const val KEY_MY_PAGE_CONTENT_AUTO_FOLLOW_MEMBER_CARD =
        ConfigManager.KEY_MY_PAGE_CONTENT_AUTO_FOLLOW_MEMBER_CARD
    const val KEY_MY_PAGE_CONTENT_MANUAL_OFFSET =
        ConfigManager.KEY_MY_PAGE_CONTENT_MANUAL_OFFSET
    const val KEY_MY_PAGE_CONTENT_OFFSET_Y_DP = ConfigManager.KEY_MY_PAGE_CONTENT_OFFSET_Y_DP
    const val KEY_MY_PAGE_CONTENT_POSITION_CACHE_SIGNATURE =
        ConfigManager.KEY_MY_PAGE_CONTENT_POSITION_CACHE_SIGNATURE
    const val KEY_MY_PAGE_CONTENT_POSITION_CACHE_OFFSET_PX =
        ConfigManager.KEY_MY_PAGE_CONTENT_POSITION_CACHE_OFFSET_PX
    const val KEY_REMOVE_GAME_CENTER = ConfigManager.KEY_REMOVE_GAME_CENTER
    const val KEY_REMOVE_ABOUT_ME_BANNER = ConfigManager.KEY_REMOVE_ABOUT_ME_BANNER
    const val KEY_REMOVE_MY_SERVICE = ConfigManager.KEY_REMOVE_MY_SERVICE
    const val KEY_HIDE_ABOUT_ME_COIN_CENTER_BUBBLE = ConfigManager.KEY_HIDE_ABOUT_ME_COIN_CENTER_BUBBLE
    const val KEY_HIDE_ABOUT_ME_SIGN_IN_DOT = ConfigManager.KEY_HIDE_ABOUT_ME_SIGN_IN_DOT
    const val KEY_HIDE_ABOUT_ME_MANAGE_SPACE_TEXT = ConfigManager.KEY_HIDE_ABOUT_ME_MANAGE_SPACE_TEXT
    const val KEY_HIDE_ABOUT_ME_REWARD_TEXT = ConfigManager.KEY_HIDE_ABOUT_ME_REWARD_TEXT
    const val KEY_HIDE_ABOUT_ME_ACCOUNT_EXIT_TEXT = ConfigManager.KEY_HIDE_ABOUT_ME_ACCOUNT_EXIT_TEXT
    const val KEY_HIDE_ABOUT_ME_STAR_SKIN_TEXT = ConfigManager.KEY_HIDE_ABOUT_ME_STAR_SKIN_TEXT
    const val KEY_REMOVE_HOME_FAB = ConfigManager.KEY_REMOVE_HOME_FAB
    const val KEY_HIDE_RENEW_BUTTON = ConfigManager.KEY_HIDE_RENEW_BUTTON
    const val KEY_BLOCK_BOTTOM_BADGE = ConfigManager.KEY_BLOCK_BOTTOM_BADGE
    const val KEY_BLOCK_ALBUM_BACKUP_BAR = ConfigManager.KEY_BLOCK_ALBUM_BACKUP_BAR
    const val KEY_HIDE_ABOUT_ME_AI_COIN_ASSET = ConfigManager.KEY_HIDE_ABOUT_ME_AI_COIN_ASSET
    const val KEY_MEMBER_CARD_CUSTOMIZE = ConfigManager.KEY_MEMBER_CARD_CUSTOMIZE
    const val KEY_REPLACE_MEMBER_CARD_BACKGROUND = ConfigManager.KEY_REPLACE_MEMBER_CARD_BACKGROUND
    const val KEY_MEMBER_CARD_BACKGROUND_URI = ConfigManager.KEY_MEMBER_CARD_BACKGROUND_URI
    const val KEY_MEMBER_CARD_BACKGROUND_BLUR_RADIUS = ConfigManager.KEY_MEMBER_CARD_BACKGROUND_BLUR_RADIUS
    const val KEY_MEMBER_CARD_BACKGROUND_DIM_LIGHT_PERCENT = ConfigManager.KEY_MEMBER_CARD_BACKGROUND_DIM_LIGHT_PERCENT
    const val KEY_MEMBER_CARD_BACKGROUND_DIM_DARK_PERCENT = ConfigManager.KEY_MEMBER_CARD_BACKGROUND_DIM_DARK_PERCENT
    const val KEY_MEMBER_CARD_BACKGROUND_SCALE_PERCENT = ConfigManager.KEY_MEMBER_CARD_BACKGROUND_SCALE_PERCENT
    const val KEY_MEMBER_CARD_BACKGROUND_ROTATION_DEGREES = ConfigManager.KEY_MEMBER_CARD_BACKGROUND_ROTATION_DEGREES
    const val KEY_MEMBER_CARD_BACKGROUND_MIRROR = ConfigManager.KEY_MEMBER_CARD_BACKGROUND_MIRROR
    const val KEY_MEMBER_CARD_BACKGROUND_OFFSET_X_PERMILLE = ConfigManager.KEY_MEMBER_CARD_BACKGROUND_OFFSET_X_PERMILLE
    const val KEY_MEMBER_CARD_BACKGROUND_OFFSET_Y_PERMILLE = ConfigManager.KEY_MEMBER_CARD_BACKGROUND_OFFSET_Y_PERMILLE
    const val KEY_MEMBER_CARD_SIZE_ADJUST = ConfigManager.KEY_MEMBER_CARD_SIZE_ADJUST
    const val KEY_MEMBER_CARD_SIZE_WIDTH_DP = ConfigManager.KEY_MEMBER_CARD_SIZE_WIDTH_DP
    const val KEY_MEMBER_CARD_SIZE_HEIGHT_DP = ConfigManager.KEY_MEMBER_CARD_SIZE_HEIGHT_DP
    const val KEY_MEMBER_CARD_DEFAULT_WIDTH_PX = ConfigManager.KEY_MEMBER_CARD_DEFAULT_WIDTH_PX
    const val KEY_MEMBER_CARD_DEFAULT_HEIGHT_PX = ConfigManager.KEY_MEMBER_CARD_DEFAULT_HEIGHT_PX
    const val KEY_MEMBER_CARD_DEFAULT_SIZE_SIGNATURE =
        ConfigManager.KEY_MEMBER_CARD_DEFAULT_SIZE_SIGNATURE
    const val KEY_HIDE_MEMBER_CARD_OPERATION = ConfigManager.KEY_HIDE_MEMBER_CARD_OPERATION
    const val KEY_HIDE_MEMBER_CARD_BENEFIT = ConfigManager.KEY_HIDE_MEMBER_CARD_BENEFIT
    const val KEY_HIDE_MEMBER_CARD_FIRST_BENEFIT = ConfigManager.KEY_HIDE_MEMBER_CARD_FIRST_BENEFIT
    const val KEY_HIDE_MEMBER_CARD_SECOND_BENEFIT = ConfigManager.KEY_HIDE_MEMBER_CARD_SECOND_BENEFIT
    const val KEY_HIDE_MEMBER_CARD_THIRD_BENEFIT = ConfigManager.KEY_HIDE_MEMBER_CARD_THIRD_BENEFIT
    const val KEY_HIDE_MEMBER_CARD_BENEFIT_BAR = ConfigManager.KEY_HIDE_MEMBER_CARD_BENEFIT_BAR
    const val KEY_HIDE_MEMBER_CARD_SVIP_LEVEL = ConfigManager.KEY_HIDE_MEMBER_CARD_SVIP_LEVEL
    const val KEY_HIDE_MEMBER_CARD_SVIP_STATUS = ConfigManager.KEY_HIDE_MEMBER_CARD_SVIP_STATUS
    const val KEY_HIDE_MEMBER_CARD_RENEW_BUTTON = ConfigManager.KEY_HIDE_MEMBER_CARD_RENEW_BUTTON
    const val KEY_HIDE_INTL_MEMBER_CARD_SVIP_LEVEL = ConfigManager.KEY_HIDE_INTL_MEMBER_CARD_SVIP_LEVEL
    const val KEY_HIDE_INTL_MEMBER_CARD_UPGRADE_BUTTON = ConfigManager.KEY_HIDE_INTL_MEMBER_CARD_UPGRADE_BUTTON
    const val KEY_REMOVE_MEMBER_CARD_CLICK = ConfigManager.KEY_REMOVE_MEMBER_CARD_CLICK
    const val KEY_VIEW_MEMBER_CARD_BACKGROUND_ON_CLICK = ConfigManager.KEY_VIEW_MEMBER_CARD_BACKGROUND_ON_CLICK
    const val KEY_FOLLOW_SYSTEM_NIGHT_MODE = ConfigManager.KEY_FOLLOW_SYSTEM_NIGHT_MODE
    const val KEY_ADAPTIVE_STARTUP_SPLASH = ConfigManager.KEY_ADAPTIVE_STARTUP_SPLASH
    const val KEY_DEFAULT_STARTUP_TAB_ENABLED = ConfigManager.KEY_DEFAULT_STARTUP_TAB_ENABLED
    const val KEY_DEFAULT_STARTUP_TAB = ConfigManager.KEY_DEFAULT_STARTUP_TAB
    const val KEY_DOWNLOAD_OPEN_WITH = ConfigManager.KEY_DOWNLOAD_OPEN_WITH
    const val KEY_AUTO_DAILY_SIGN_IN = ConfigManager.KEY_AUTO_DAILY_SIGN_IN
    const val KEY_UNLOCK_VIDEO_RESTRICTIONS = ConfigManager.KEY_UNLOCK_VIDEO_RESTRICTIONS
    const val KEY_UNLOCK_VIDEO_SPEED = ConfigManager.KEY_UNLOCK_VIDEO_SPEED
    const val KEY_UNLOCK_VIDEO_QUALITY = ConfigManager.KEY_UNLOCK_VIDEO_QUALITY
    const val KEY_UNLOCK_VIDEO_SOUND_EFFECT = ConfigManager.KEY_UNLOCK_VIDEO_SOUND_EFFECT
    const val KEY_VIDEO_SUBTITLE_SIZE = ConfigManager.KEY_VIDEO_SUBTITLE_SIZE
    const val KEY_VIDEO_SUBTITLE_COLOR = ConfigManager.KEY_VIDEO_SUBTITLE_COLOR
    const val KEY_ACCELERATE_INTL_SPLASH_STARTUP = ConfigManager.KEY_ACCELERATE_INTL_SPLASH_STARTUP
    const val KEY_DISABLE_GARBAGE_CLEAN_SERVICE_REGISTER =
        ConfigManager.KEY_DISABLE_GARBAGE_CLEAN_SERVICE_REGISTER
    const val KEY_DISABLE_DATAPACK_SOCKET_REGISTER = ConfigManager.KEY_DISABLE_DATAPACK_SOCKET_REGISTER
    const val KEY_DISABLE_AIGC_BACKGROUND_COMPONENT = ConfigManager.KEY_DISABLE_AIGC_BACKGROUND_COMPONENT
    const val KEY_DISABLE_DYNAMIC_PLUGIN_AUTO_DOWNLOAD = ConfigManager.KEY_DISABLE_DYNAMIC_PLUGIN_AUTO_DOWNLOAD
    const val KEY_DISABLE_OEM_PUSH_SERVICE = ConfigManager.KEY_DISABLE_OEM_PUSH_SERVICE
    const val KEY_DISABLE_VIDEO_AD_PRELOAD = ConfigManager.KEY_DISABLE_VIDEO_AD_PRELOAD
    const val KEY_DISABLE_AD_SDK_INIT = ConfigManager.KEY_DISABLE_AD_SDK_INIT
    const val KEY_DISABLE_SWAN_PRELOAD = ConfigManager.KEY_DISABLE_SWAN_PRELOAD
    const val KEY_DISABLE_THUMBNAIL_OPERATOR_SERVICE = ConfigManager.KEY_DISABLE_THUMBNAIL_OPERATOR_SERVICE
    const val KEY_DISABLE_INCENTIVE_BUSINESS_SERVICE = ConfigManager.KEY_DISABLE_INCENTIVE_BUSINESS_SERVICE
    const val KEY_DISABLE_MEDIA_BROWSER_SERVICE_AUTOSTART =
        ConfigManager.KEY_DISABLE_MEDIA_BROWSER_SERVICE_AUTOSTART
    const val KEY_DISABLE_ICON_RESOURCE_DOWNLOAD = ConfigManager.KEY_DISABLE_ICON_RESOURCE_DOWNLOAD
    const val KEY_DISABLE_B2F_GUIDANCE_PREFETCH = ConfigManager.KEY_DISABLE_B2F_GUIDANCE_PREFETCH
    const val KEY_BLOCK_INTL_OFFLINE_PACKAGE_INIT = ConfigManager.KEY_BLOCK_INTL_OFFLINE_PACKAGE_INIT
    const val KEY_DELAY_INTL_FEED_PRELOAD = ConfigManager.KEY_DELAY_INTL_FEED_PRELOAD
    const val KEY_DELAY_INTL_TASK_SCORE_REFRESH = ConfigManager.KEY_DELAY_INTL_TASK_SCORE_REFRESH
    const val KEY_BLOCK_INTL_STORY_DOUYIN_INIT = ConfigManager.KEY_BLOCK_INTL_STORY_DOUYIN_INIT
    const val KEY_DELAY_INTL_NON_CORE_DIFF_SOCKET = ConfigManager.KEY_DELAY_INTL_NON_CORE_DIFF_SOCKET
    const val KEY_DELAY_INTL_FLOAT_VIEW_STARTUP = ConfigManager.KEY_DELAY_INTL_FLOAT_VIEW_STARTUP
    const val KEY_BLOCK_INTL_AUDIO_CIRCLE_STARTUP_SHOW =
        ConfigManager.KEY_BLOCK_INTL_AUDIO_CIRCLE_STARTUP_SHOW
    const val KEY_BLOCK_INTL_AIGC_WIDGET_BACKGROUND = ConfigManager.KEY_BLOCK_INTL_AIGC_WIDGET_BACKGROUND
    const val KEY_BLOCK_INTL_ALBUM_AI_INIT = ConfigManager.KEY_BLOCK_INTL_ALBUM_AI_INIT
    const val KEY_PERFORMANCE_OPTIMIZE = ConfigManager.KEY_PERFORMANCE_OPTIMIZE
    const val KEY_CUSTOM_BOTTOM_BAR = ConfigManager.KEY_CUSTOM_BOTTOM_BAR
    const val KEY_FLOATING_BOTTOM_BAR = ConfigManager.KEY_FLOATING_BOTTOM_BAR
    fun readFloatingBarStyle(prefs: SharedPreferences) = ConfigManager.readFloatingBarStyle(prefs)
    const val KEY_HIDE_TAB_FILE = ConfigManager.KEY_HIDE_TAB_FILE
    const val KEY_HIDE_TAB_SHARE = ConfigManager.KEY_HIDE_TAB_SHARE
    const val KEY_HIDE_TAB_VIP = ConfigManager.KEY_HIDE_TAB_VIP
    const val KEY_HIDE_TAB_AIGC = ConfigManager.KEY_HIDE_TAB_AIGC
    const val KEY_HIDE_TAB_HOME = ConfigManager.KEY_HIDE_TAB_HOME
    const val KEY_HIDE_TAB_MINE = ConfigManager.KEY_HIDE_TAB_MINE

    val areRestrictedFeaturesUnlocked: Boolean
        get() = ConfigManager.areRestrictedFeaturesUnlocked

    data class BottomBarTabSelection(
        val hideFile: Boolean = false,
        val hideShare: Boolean = false,
        val hideVip: Boolean = false,
        val hideAigc: Boolean = false,
        val hideHome: Boolean = false,
        val hideMine: Boolean = false,
    ) {
        val visibleCount: Int
            get() = 6 - listOf(hideFile, hideShare, hideVip, hideAigc, hideHome, hideMine).count { it }

        fun hasVisibleTab(): Boolean = visibleCount >= 1
    }

    fun getPrefs(context: Context): SharedPreferences {
        return ConfigManager.getPrefs(context)
    }

    fun getModuleStatePrefs(context: Context): SharedPreferences {
        return ConfigManager.getModuleStatePrefs(context)
    }

    fun startupTabs(context: Context): List<StartupTab> = StartupTabCache.read(context, getModuleStatePrefs(context))

    fun applyFeatureAvailability(
        context: Context,
        featureStatusMap: Map<String, FeatureAvailabilityStatus>,
        refreshRuntime: Boolean = false,
    ) {
        ConfigManager.applyFeatureAvailability(
            context = context,
            featureStatusMap = featureStatusMap,
            refreshRuntime = refreshRuntime,
        )
    }

    fun isDisclaimerAccepted(context: Context): Boolean {
        return ConfigManager.isDisclaimerAccepted(context)
    }

    fun setDisclaimerAccepted(context: Context) {
        ConfigManager.setDisclaimerAccepted(context)
    }

    fun setRestrictedFeaturesUnlocked(context: Context, unlocked: Boolean) {
        ConfigManager.setRestrictedFeaturesUnlocked(context, unlocked)
    }

    fun readHomeTopPromotionHidden(prefs: SharedPreferences): Boolean {
        return ConfigManager.readHomeTopPromotionHidden(prefs)
    }

    fun readHomeTopBarLockMode(prefs: SharedPreferences): String {
        return ConfigManager.normalizeHomeTopBarLockMode(
            prefs.getString(KEY_HOME_TOP_BAR_LOCK_MODE, HOME_TOP_BAR_LOCK_MODE_COMPACT),
        )
    }

    fun readHomeRecentItemLimit(prefs: SharedPreferences): Int {
        return prefs.getInt(KEY_HOME_RECENT_ITEM_LIMIT, HOME_RECENT_ITEM_LIMIT_DEFAULT)
            .coerceIn(HOME_RECENT_ITEM_LIMIT_MIN, HOME_RECENT_ITEM_LIMIT_MAX)
    }

    fun readHomeSaveItemLimit(prefs: SharedPreferences): Int {
        return prefs.getInt(KEY_HOME_SAVE_ITEM_LIMIT, HOME_SAVE_ITEM_LIMIT_DEFAULT)
            .coerceIn(HOME_SAVE_ITEM_LIMIT_MIN, HOME_SAVE_ITEM_LIMIT_MAX)
    }

    fun readHomeLinkItemLimit(prefs: SharedPreferences): Int {
        return prefs.getInt(KEY_HOME_LINK_ITEM_LIMIT, HOME_LINK_ITEM_LIMIT_DEFAULT)
            .coerceIn(HOME_LINK_ITEM_LIMIT_MIN, HOME_LINK_ITEM_LIMIT_MAX)
    }

    fun normalizeBottomBarSelection(selection: BottomBarTabSelection): BottomBarTabSelection {
        if (selection.hasVisibleTab()) return selection
        return BottomBarTabSelection(
            hideFile = true,
            hideShare = true,
            hideVip = true,
            hideAigc = true,
            hideHome = false,
            hideMine = true,
        )
    }

    fun resetUserSettings(context: Context): Boolean {
        return ConfigManager.resetUserSettings(context)
    }
}
