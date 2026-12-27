package com.xiyunmn.puredupan.hook.ui.settings

import com.xiyunmn.puredupan.hook.settings.registry.SettingsUserState
import com.xiyunmn.puredupan.hook.ui.UiText

internal data class SettingsText(
    val label: String,
    val description: String?,
)

internal class SettingsTextResolver internal constructor(
    private val textsByKey: Map<String, SettingsText>,
) {
    operator fun get(key: String): SettingsText = textsByKey.getValue(key)

    fun text(key: String, fallbackLabel: String, fallbackDescription: String?): SettingsText {
        return textsByKey[key] ?: SettingsText(
            label = fallbackLabel,
            description = fallbackDescription,
        )
    }
}

internal object SettingsHostTextCatalog {
    private const val HOST_SUFFIX_CN = "_cn"
    private const val HOST_SUFFIX_INTL = "_intl"
    private const val HOST_SUFFIX_SAMSUNG = "_samsung"

    fun forHostId(hostId: String?): SettingsTextResolver {
        val texts = when {
            hostId?.endsWith(HOST_SUFFIX_CN) == true -> baiduCnTexts()
            hostId?.endsWith(HOST_SUFFIX_INTL) == true -> baiduIntlTexts()
            hostId?.endsWith(HOST_SUFFIX_SAMSUNG) == true -> baiduSamsungTexts()
            else -> commonTexts()
        }
        return SettingsTextResolver(texts)
    }

    private fun baiduCnTexts(): Map<String, SettingsText> = commonTexts()

    private fun baiduIntlTexts(): Map<String, SettingsText> {
        return commonTexts().apply {
            this[SettingsUserState.KEY_HIDE_RENEW_BUTTON] = text(
                UiText.Settings.HIDE_RENEW_BUTTON_LABEL,
                "隐藏「我的」页右上角的去升级/去解锁按钮",
            )
            this[SettingsUserState.KEY_MEMBER_CARD_CUSTOMIZE] = text(
                "会员卡片定制",
                "调整会员卡片背景、尺寸和点击行为，隐藏指定内容",
            )
            this[SettingsUserState.KEY_AUTO_DAILY_SIGN_IN] = text(
                UiText.Settings.AUTO_DAILY_SIGN_IN_LABEL,
                UiText.Settings.AUTO_DAILY_SIGN_IN_INTL_DESC,
            )
        }
    }

    private fun baiduSamsungTexts(): Map<String, SettingsText> {
        return commonTexts().apply {
            this[SettingsUserState.KEY_BLOCK_SPLASH_INTERSTITIAL] = text(
                "移除开屏、热重载广告",
                UiText.Settings.BLOCK_SPLASH_INTERSTITIAL_DESC,
            )
            this[SettingsUserState.KEY_BLOCK_IN_APP_DIALOG] = text(
                UiText.Settings.BLOCK_IN_APP_DIALOG_LABEL,
                UiText.Settings.BLOCK_IN_APP_DIALOG_DESC,
            )
            this[SettingsUserState.KEY_BLOCK_NON_WIFI_DOWNLOAD_DIALOG] = text(
                UiText.Settings.BLOCK_NON_WIFI_DOWNLOAD_DIALOG_LABEL,
                UiText.Settings.BLOCK_NON_WIFI_DOWNLOAD_DIALOG_DESC,
            )
            this[SettingsUserState.KEY_BLOCK_NOTIFICATION_PROMPT] = text(
                "移除消息通知弹窗",
                "拦截应用内消息通知引导弹窗",
            )
            this[SettingsUserState.KEY_HIDE_HOME_RECOMMEND_SECTION] = text(
                UiText.Settings.HIDE_HOME_RECOMMEND_SECTION_LABEL,
                UiText.Settings.HIDE_HOME_RECOMMEND_SECTION_DESC,
            )
            this[SettingsUserState.KEY_HIDE_HOME_MEMORIES_SECTION] = text(
                "回忆",
                "隐藏「首页」信息流头部的回忆板块",
            )
            this[SettingsUserState.KEY_HIDE_HOME_SAVE_SECTION] = text(
                "转存",
                "隐藏「首页」信息流头部的转存板块",
            )
            this[SettingsUserState.KEY_HIDE_HOME_RECENT_SECTION] = text(
                "最近",
                "隐藏「首页」信息流头部的最近板块",
            )
            this[SettingsUserState.KEY_REMOVE_ABOUT_ME_BANNER] = text(
                "横幅广告",
                "隐藏「我的」页底部横幅推广区域",
            )
            this[SettingsUserState.KEY_REMOVE_MY_SERVICE] = text(
                "服务入口",
                "隐藏「我的」页服务入口",
            )
            this[SettingsUserState.KEY_REMOVE_GAME_CENTER] = text(
                "游戏中心",
                "隐藏「我的」页游戏中心入口",
            )
            this[SettingsUserState.KEY_HIDE_ABOUT_ME_COIN_CENTER_BUBBLE] = text(
                "任务卡片悬浮球和推广文本",
                "隐藏「我的」页任务卡片悬浮球和推广文本",
            )
            this[SettingsUserState.KEY_HIDE_ABOUT_ME_SIGN_IN_DOT] = text(
                "签到小红点",
                "隐藏「我的」页右上角签到入口旁的小红点",
            )
            this[SettingsUserState.KEY_MEMBER_CARD_CUSTOMIZE] = text(
                "会员卡片定制",
                "调整会员卡片背景、尺寸和点击行为，隐藏指定内容",
            )
            this[SettingsUserState.KEY_HIDE_INTL_MEMBER_CARD_SVIP_LEVEL] = text(
                "SVIP 等级",
                "隐藏会员卡片顶部的 SVIP 等级徽标",
            )
            this[SettingsUserState.KEY_HIDE_INTL_MEMBER_CARD_UPGRADE_BUTTON] = text(
                "升级按钮",
                "隐藏会员卡片右上角的升级按钮",
            )
            this[SettingsUserState.KEY_HIDE_MEMBER_CARD_FIRST_BENEFIT] = text(
                "等级福利卡片 1",
                "隐藏会员卡片第一张等级福利卡片",
            )
            this[SettingsUserState.KEY_HIDE_MEMBER_CARD_SECOND_BENEFIT] = text(
                "等级福利卡片 2",
                "隐藏会员卡片第二张等级福利卡片",
            )
            this[SettingsUserState.KEY_HIDE_MEMBER_CARD_THIRD_BENEFIT] = text(
                "专属权益",
                "隐藏会员卡片第三张专属权益卡片；当等级福利与专属权益同时隐藏时，会一并隐藏分隔线",
            )
            this[SettingsUserState.KEY_PERFORMANCE_OPTIMIZE] = text(
                UiText.Settings.PERFORMANCE_OPTIMIZE_LABEL,
                UiText.Settings.PERFORMANCE_OPTIMIZE_DESC,
            )
            this[SettingsUserState.KEY_DISABLE_B2F_GUIDANCE_PREFETCH] = text(
                UiText.Settings.DISABLE_B2F_GUIDANCE_PREFETCH_LABEL,
                UiText.Settings.DISABLE_B2F_GUIDANCE_PREFETCH_DESC,
            )
            this[SettingsUserState.KEY_DISABLE_MEDIA_BROWSER_SERVICE_AUTOSTART] = text(
                UiText.Settings.DISABLE_MEDIA_BROWSER_SERVICE_AUTOSTART_LABEL,
                UiText.Settings.DISABLE_MEDIA_BROWSER_SERVICE_AUTOSTART_DESC,
            )
            this[SettingsUserState.KEY_DISABLE_OEM_PUSH_SERVICE] = text(
                UiText.Settings.DISABLE_OEM_PUSH_SERVICE_LABEL,
                UiText.Settings.DISABLE_OEM_PUSH_SERVICE_DESC,
            )
            this[SettingsUserState.KEY_DISABLE_SWAN_PRELOAD] = text(
                UiText.Settings.DISABLE_SWAN_PRELOAD_LABEL,
                UiText.Settings.DISABLE_SWAN_PRELOAD_DESC,
            )
            this[SettingsUserState.KEY_DISABLE_AD_SDK_INIT] = text(
                UiText.Settings.DISABLE_AD_SDK_INIT_LABEL,
                UiText.Settings.DISABLE_AD_SDK_INIT_DESC,
            )
            this[SettingsUserState.KEY_DISABLE_GARBAGE_CLEAN_SERVICE_REGISTER] = text(
                UiText.Settings.DISABLE_GARBAGE_CLEAN_SERVICE_REGISTER_LABEL,
                UiText.Settings.DISABLE_GARBAGE_CLEAN_SERVICE_REGISTER_DESC,
            )
            this[SettingsUserState.KEY_DISABLE_DATAPACK_SOCKET_REGISTER] = text(
                UiText.Settings.DISABLE_DATAPACK_SOCKET_REGISTER_LABEL,
                UiText.Settings.DISABLE_DATAPACK_SOCKET_REGISTER_DESC,
            )
            this[SettingsUserState.KEY_DISABLE_DYNAMIC_PLUGIN_AUTO_DOWNLOAD] = text(
                UiText.Settings.DISABLE_DYNAMIC_PLUGIN_AUTO_DOWNLOAD_LABEL,
                UiText.Settings.DISABLE_DYNAMIC_PLUGIN_AUTO_DOWNLOAD_DESC,
            )
            this[SettingsUserState.KEY_DISABLE_AIGC_BACKGROUND_COMPONENT] = text(
                UiText.Settings.DISABLE_AIGC_BACKGROUND_COMPONENT_LABEL,
                UiText.Settings.DISABLE_AIGC_BACKGROUND_COMPONENT_DESC,
            )
            this[SettingsUserState.KEY_DISABLE_INCENTIVE_BUSINESS_SERVICE] = text(
                UiText.Settings.DISABLE_INCENTIVE_BUSINESS_SERVICE_LABEL,
                UiText.Settings.DISABLE_INCENTIVE_BUSINESS_SERVICE_DESC,
            )
            this[SettingsUserState.KEY_DISABLE_THUMBNAIL_OPERATOR_SERVICE] = text(
                UiText.Settings.DISABLE_THUMBNAIL_OPERATOR_SERVICE_LABEL,
                UiText.Settings.DISABLE_THUMBNAIL_OPERATOR_SERVICE_DESC,
            )
            this[SettingsUserState.KEY_DISABLE_VIDEO_AD_PRELOAD] = text(
                UiText.Settings.DISABLE_VIDEO_AD_PRELOAD_LABEL,
                UiText.Settings.DISABLE_VIDEO_AD_PRELOAD_DESC,
            )
        }
    }

    private fun commonTexts(): LinkedHashMap<String, SettingsText> {
        return linkedMapOf(
            SettingsUserState.KEY_BLOCK_SPLASH_INTERSTITIAL to text(
                UiText.Settings.BLOCK_SPLASH_INTERSTITIAL_LABEL,
                UiText.Settings.BLOCK_SPLASH_INTERSTITIAL_DESC,
            ),
            SettingsUserState.KEY_REMOVE_HOT_START_SPLASH to text(
                UiText.Settings.REMOVE_HOT_START_SPLASH_LABEL,
                UiText.Settings.REMOVE_HOT_START_SPLASH_DESC,
            ),
            SettingsUserState.KEY_BLOCK_IN_APP_DIALOG to text(
                UiText.Settings.BLOCK_IN_APP_DIALOG_LABEL,
                UiText.Settings.BLOCK_IN_APP_DIALOG_DESC,
            ),
            SettingsUserState.KEY_BLOCK_UPDATE_DIALOG to text(
                UiText.Settings.BLOCK_UPDATE_DIALOG_LABEL,
                UiText.Settings.BLOCK_UPDATE_DIALOG_DESC,
            ),
            SettingsUserState.KEY_BLOCK_FULL_SCREEN_BACKUP to text(
                UiText.Settings.BLOCK_FULL_SCREEN_BACKUP_LABEL,
                UiText.Settings.BLOCK_FULL_SCREEN_BACKUP_DESC,
            ),
            SettingsUserState.KEY_BLOCK_SHARE_PUSH_GUIDE to text(
                UiText.Settings.BLOCK_SHARE_PUSH_GUIDE_LABEL,
                UiText.Settings.BLOCK_SHARE_PUSH_GUIDE_DESC,
            ),
            SettingsUserState.KEY_BLOCK_SHARE_GROUP_FEATURE_GUIDE to text(
                UiText.Settings.BLOCK_SHARE_GROUP_FEATURE_GUIDE_LABEL,
                UiText.Settings.BLOCK_SHARE_GROUP_FEATURE_GUIDE_DESC,
            ),
            SettingsUserState.KEY_BLOCK_APP_STORE_REVIEW to text(
                UiText.Settings.BLOCK_APP_STORE_REVIEW_LABEL,
                UiText.Settings.BLOCK_APP_STORE_REVIEW_DESC,
            ),
            SettingsUserState.KEY_BLOCK_NON_WIFI_DOWNLOAD_DIALOG to text(
                UiText.Settings.BLOCK_NON_WIFI_DOWNLOAD_DIALOG_LABEL,
                UiText.Settings.BLOCK_NON_WIFI_DOWNLOAD_DIALOG_DESC,
            ),
            SettingsUserState.KEY_BLOCK_NOTIFICATION_PROMPT to text(
                UiText.Settings.BLOCK_NOTIFICATION_PROMPT_LABEL,
                UiText.Settings.BLOCK_NOTIFICATION_PROMPT_DESC,
            ),
            SettingsUserState.KEY_HOME_CUSTOMIZE to text(
                UiText.Settings.HOME_CUSTOMIZE_LABEL,
                UiText.Settings.HOME_CUSTOMIZE_DESC,
            ),
            SettingsUserState.KEY_HIDE_HOME_TOP_PROMOTION to text(
                UiText.Settings.HIDE_HOME_TOP_PROMOTION_LABEL,
                UiText.Settings.HIDE_HOME_TOP_PROMOTION_DESC,
            ),
            SettingsUserState.KEY_HIDE_HOME_SEARCH_PLACEHOLDER to text(
                UiText.Settings.HIDE_HOME_SEARCH_PLACEHOLDER_LABEL,
                UiText.Settings.HIDE_HOME_SEARCH_PLACEHOLDER_DESC,
            ),
            SettingsUserState.KEY_HIDE_HOME_SEARCH_AIGC_ICON to text(
                UiText.Settings.HIDE_HOME_SEARCH_AIGC_ICON_LABEL,
                UiText.Settings.HIDE_HOME_SEARCH_AIGC_ICON_DESC,
            ),
            SettingsUserState.KEY_HIDE_HOME_TOOLBAR to text(
                UiText.Settings.HIDE_HOME_TOOLBAR_LABEL,
                UiText.Settings.HIDE_HOME_TOOLBAR_DESC,
            ),
            SettingsUserState.KEY_HOME_TOP_BAR_LOCK_ENABLED to text(
                UiText.Settings.HOME_TOP_BAR_LOCK_LABEL,
                UiText.Settings.HOME_TOP_BAR_LOCK_DESC,
            ),
            SettingsUserState.KEY_HIDE_HOME_RECOMMEND_SECTION to text(
                UiText.Settings.HIDE_HOME_RECOMMEND_SECTION_LABEL,
                UiText.Settings.HIDE_HOME_RECOMMEND_SECTION_DESC,
            ),
            SettingsUserState.KEY_HIDE_HOME_MEMORIES_SECTION to text(
                UiText.Settings.HIDE_HOME_MEMORIES_SECTION_LABEL,
                UiText.Settings.HIDE_HOME_MEMORIES_SECTION_DESC,
            ),
            SettingsUserState.KEY_HIDE_HOME_SAVE_SECTION to text(
                UiText.Settings.HIDE_HOME_SAVE_SECTION_LABEL,
                UiText.Settings.HIDE_HOME_SAVE_SECTION_DESC,
            ),
            SettingsUserState.KEY_HIDE_HOME_RECENT_SECTION to text(
                UiText.Settings.HIDE_HOME_RECENT_SECTION_LABEL,
                UiText.Settings.HIDE_HOME_RECENT_SECTION_DESC,
            ),
            SettingsUserState.KEY_HIDE_HOME_RECENT_SAVE_CARD to text(
                UiText.Settings.HIDE_HOME_RECENT_SAVE_CARD_LABEL,
                UiText.Settings.HIDE_HOME_RECENT_SAVE_CARD_DESC,
            ),
            SettingsUserState.KEY_HIDE_HOME_INSPIRATION_SECTION to text(
                UiText.Settings.HIDE_HOME_INSPIRATION_SECTION_LABEL,
                UiText.Settings.HIDE_HOME_INSPIRATION_SECTION_DESC,
            ),
            SettingsUserState.KEY_DISABLE_HOME_PULL_UP_KUKUAI to text(
                UiText.Settings.DISABLE_HOME_PULL_UP_KUKUAI_LABEL,
                UiText.Settings.DISABLE_HOME_PULL_UP_KUKUAI_DESC,
            ),
            SettingsUserState.KEY_DISABLE_HOME_PULL_DOWN_REFRESH to text(
                UiText.Settings.DISABLE_HOME_PULL_DOWN_REFRESH_LABEL,
                UiText.Settings.DISABLE_HOME_PULL_DOWN_REFRESH_DESC,
            ),
            SettingsUserState.KEY_HOME_RECENT_ITEM_LIMIT to text(
                UiText.Settings.HOME_RECENT_ITEM_LIMIT_LABEL,
                UiText.Settings.HOME_RECENT_ITEM_LIMIT_DESC,
            ),
            SettingsUserState.KEY_HOME_RECENT_ITEM_LIMIT_ENABLED to text(
                UiText.Settings.HOME_RECENT_ITEM_LIMIT_LABEL,
                UiText.Settings.HOME_RECENT_ITEM_LIMIT_DESC,
            ),
            SettingsUserState.KEY_HOME_SAVE_VERTICAL_LAYOUT to text(
                UiText.Settings.HOME_SAVE_VERTICAL_LAYOUT_LABEL,
                UiText.Settings.HOME_SAVE_VERTICAL_LAYOUT_DESC,
            ),
            SettingsUserState.KEY_HOME_SAVE_ITEM_LIMIT_ENABLED to text(
                UiText.Settings.HOME_SAVE_ITEM_LIMIT_ENABLED_LABEL,
                UiText.Settings.HOME_SAVE_ITEM_LIMIT_ENABLED_DESC,
            ),
            SettingsUserState.KEY_HOME_SAVE_ITEM_LIMIT to text(
                UiText.Settings.HOME_SAVE_ITEM_LIMIT_LABEL,
                UiText.Settings.HOME_SAVE_ITEM_LIMIT_DESC,
            ),
            SettingsUserState.KEY_HOME_LINK_ITEM_LIMIT_ENABLED to text(
                UiText.Settings.HOME_LINK_ITEM_LIMIT_ENABLED_LABEL,
                UiText.Settings.HOME_LINK_ITEM_LIMIT_ENABLED_DESC,
            ),
            SettingsUserState.KEY_HOME_LINK_ITEM_LIMIT to text(
                UiText.Settings.HOME_LINK_ITEM_LIMIT_LABEL,
                UiText.Settings.HOME_LINK_ITEM_LIMIT_DESC,
            ),
            SettingsUserState.KEY_FILE_PAGE_CUSTOMIZE to text(
                UiText.Settings.FILE_PAGE_CUSTOMIZE_LABEL,
                UiText.Settings.FILE_PAGE_CUSTOMIZE_DESC,
            ),
            SettingsUserState.KEY_SHOW_FOLDER_SIZE to text(
                UiText.Settings.SHOW_FOLDER_SIZE_LABEL,
                UiText.Settings.SHOW_FOLDER_SIZE_DESC,
            ),
            SettingsUserState.KEY_FOLDER_FOLLOW_FILE_SORT to text(
                UiText.Settings.FOLDER_FOLLOW_FILE_SORT_LABEL,
                UiText.Settings.FOLDER_FOLLOW_FILE_SORT_DESC,
            ),
            SettingsUserState.KEY_FIX_FILE_PAGE_ICONS to text(
                UiText.Settings.FIX_FILE_PAGE_ICONS_LABEL,
                UiText.Settings.FIX_FILE_PAGE_ICONS_DESC,
            ),
            SettingsUserState.KEY_HIDE_FILE_PAGE_BOTTOM_SAFETY_TIP to text(
                UiText.Settings.HIDE_FILE_PAGE_BOTTOM_SAFETY_TIP_LABEL,
                UiText.Settings.HIDE_FILE_PAGE_BOTTOM_SAFETY_TIP_DESC,
            ),
            SettingsUserState.KEY_DOWNLOAD_PAGE_CUSTOMIZE to text(
                UiText.Settings.DOWNLOAD_PAGE_CUSTOMIZE_LABEL,
                UiText.Settings.DOWNLOAD_PAGE_CUSTOMIZE_DESC,
            ),
            SettingsUserState.KEY_HIDE_DOWNLOAD_PAGE_GAME_GUIDE to text(
                UiText.Settings.HIDE_DOWNLOAD_PAGE_GAME_GUIDE_LABEL,
                UiText.Settings.HIDE_DOWNLOAD_PAGE_GAME_GUIDE_DESC,
            ),
            SettingsUserState.KEY_HIDE_DOWNLOAD_PAGE_PROMOTION_AD to text(
                UiText.Settings.HIDE_DOWNLOAD_PAGE_PROMOTION_AD_LABEL,
                UiText.Settings.HIDE_DOWNLOAD_PAGE_PROMOTION_AD_DESC,
            ),
            SettingsUserState.KEY_HIDE_DOWNLOAD_PAGE_MEMBER_PROMOTION to text(
                UiText.Settings.HIDE_DOWNLOAD_PAGE_MEMBER_PROMOTION_LABEL,
                UiText.Settings.HIDE_DOWNLOAD_PAGE_MEMBER_PROMOTION_DESC,
            ),
            SettingsUserState.KEY_SEARCH_PAGE_CUSTOMIZE to text(
                UiText.Settings.SEARCH_PAGE_CUSTOMIZE_LABEL,
                UiText.Settings.SEARCH_PAGE_CUSTOMIZE_DESC,
            ),
            SettingsUserState.KEY_HIDE_SEARCH_PAGE_AI_ENTRY to text(
                UiText.Settings.HIDE_SEARCH_PAGE_AI_ENTRY_LABEL,
                UiText.Settings.HIDE_SEARCH_PAGE_AI_ENTRY_DESC,
            ),
            SettingsUserState.KEY_HIDE_SEARCH_PAGE_PLACEHOLDER to text(
                UiText.Settings.HIDE_SEARCH_PAGE_PLACEHOLDER_LABEL,
                UiText.Settings.HIDE_SEARCH_PAGE_PLACEHOLDER_DESC,
            ),
            SettingsUserState.KEY_HIDE_SEARCH_PAGE_HISTORY to text(
                UiText.Settings.HIDE_SEARCH_PAGE_HISTORY_LABEL,
                UiText.Settings.HIDE_SEARCH_PAGE_HISTORY_DESC,
            ),
            SettingsUserState.KEY_HIDE_SEARCH_PAGE_RECOMMEND to text(
                UiText.Settings.HIDE_SEARCH_PAGE_RECOMMEND_LABEL,
                UiText.Settings.HIDE_SEARCH_PAGE_RECOMMEND_DESC,
            ),
            SettingsUserState.KEY_HIDE_INTL_SEARCH_PAGE_SVIP_BANNER to text(
                UiText.Settings.HIDE_INTL_SEARCH_PAGE_SVIP_BANNER_LABEL,
                UiText.Settings.HIDE_INTL_SEARCH_PAGE_SVIP_BANNER_DESC,
            ),
            SettingsUserState.KEY_HIDE_SEARCH_PAGE_VOICE_SEARCH to text(
                UiText.Settings.HIDE_SEARCH_PAGE_VOICE_SEARCH_LABEL,
                UiText.Settings.HIDE_SEARCH_PAGE_VOICE_SEARCH_DESC,
            ),
            SettingsUserState.KEY_REMOVE_HOME_FAB to text(
                UiText.Settings.REMOVE_HOME_FAB_LABEL,
                UiText.Settings.REMOVE_HOME_FAB_DESC,
            ),
            SettingsUserState.KEY_BLOCK_TRANSFER_SVIP_CARD to text(
                UiText.Settings.BLOCK_TRANSFER_SVIP_CARD_LABEL,
                UiText.Settings.BLOCK_TRANSFER_SVIP_CARD_DESC,
            ),
            SettingsUserState.KEY_MY_PAGE_CUSTOMIZE to text(
                UiText.Settings.MY_PAGE_CUSTOMIZE_LABEL,
                UiText.Settings.MY_PAGE_CUSTOMIZE_DESC,
            ),
            SettingsUserState.KEY_HIDE_RENEW_BUTTON to text(
                UiText.Settings.HIDE_RENEW_BUTTON_LABEL,
                UiText.Settings.HIDE_RENEW_BUTTON_DESC,
            ),
            SettingsUserState.KEY_REMOVE_GAME_CENTER to text(
                UiText.Settings.REMOVE_GAME_CENTER_LABEL,
                UiText.Settings.REMOVE_GAME_CENTER_DESC,
            ),
            SettingsUserState.KEY_REMOVE_ABOUT_ME_BANNER to text(
                UiText.Settings.REMOVE_ABOUT_ME_BANNER_LABEL,
                UiText.Settings.REMOVE_ABOUT_ME_BANNER_DESC,
            ),
            SettingsUserState.KEY_REMOVE_MY_SERVICE to text(
                UiText.Settings.REMOVE_MY_SERVICE_LABEL,
                UiText.Settings.REMOVE_MY_SERVICE_DESC,
            ),
            SettingsUserState.KEY_HIDE_ABOUT_ME_COIN_CENTER_BUBBLE to text(
                UiText.Settings.HIDE_ABOUT_ME_COIN_CENTER_BUBBLE_LABEL,
                UiText.Settings.HIDE_ABOUT_ME_COIN_CENTER_BUBBLE_DESC,
            ),
            SettingsUserState.KEY_HIDE_ABOUT_ME_SIGN_IN_DOT to text(
                UiText.Settings.HIDE_ABOUT_ME_SIGN_IN_DOT_LABEL,
                UiText.Settings.HIDE_ABOUT_ME_SIGN_IN_DOT_DESC,
            ),
            SettingsUserState.KEY_HIDE_ABOUT_ME_AI_COIN_ASSET to text(
                UiText.Settings.HIDE_ABOUT_ME_AI_COIN_ASSET_LABEL,
                UiText.Settings.HIDE_ABOUT_ME_AI_COIN_ASSET_DESC,
            ),
            SettingsUserState.KEY_HIDE_ABOUT_ME_MANAGE_SPACE_TEXT to text(
                UiText.Settings.HIDE_ABOUT_ME_MANAGE_SPACE_TEXT_LABEL,
                UiText.Settings.HIDE_ABOUT_ME_MANAGE_SPACE_TEXT_DESC,
            ),
            SettingsUserState.KEY_HIDE_ABOUT_ME_REWARD_TEXT to text(
                UiText.Settings.HIDE_ABOUT_ME_REWARD_TEXT_LABEL,
                UiText.Settings.HIDE_ABOUT_ME_REWARD_TEXT_DESC,
            ),
            SettingsUserState.KEY_HIDE_ABOUT_ME_ACCOUNT_EXIT_TEXT to text(
                UiText.Settings.HIDE_ABOUT_ME_ACCOUNT_EXIT_TEXT_LABEL,
                UiText.Settings.HIDE_ABOUT_ME_ACCOUNT_EXIT_TEXT_DESC,
            ),
            SettingsUserState.KEY_HIDE_ABOUT_ME_STAR_SKIN_TEXT to text(
                UiText.Settings.HIDE_ABOUT_ME_STAR_SKIN_TEXT_LABEL,
                UiText.Settings.HIDE_ABOUT_ME_STAR_SKIN_TEXT_DESC,
            ),
            SettingsUserState.KEY_BLOCK_ALBUM_BACKUP_BAR to text(
                UiText.Settings.BLOCK_ALBUM_BACKUP_BAR_LABEL,
                UiText.Settings.BLOCK_ALBUM_BACKUP_BAR_DESC,
            ),
            SettingsUserState.KEY_MEMBER_CARD_CUSTOMIZE to text(
                UiText.Settings.MEMBER_CARD_CUSTOMIZE_LABEL,
                UiText.Settings.MEMBER_CARD_CUSTOMIZE_DESC,
            ),
            SettingsUserState.KEY_REPLACE_MEMBER_CARD_BACKGROUND to text(
                UiText.Settings.REPLACE_MEMBER_CARD_BACKGROUND_LABEL,
                UiText.Settings.REPLACE_MEMBER_CARD_BACKGROUND_DESC,
            ),
            SettingsUserState.KEY_MEMBER_CARD_BACKGROUND_BLUR_RADIUS to text(
                UiText.Settings.MEMBER_CARD_BACKGROUND_BLUR_LABEL,
                UiText.Settings.MEMBER_CARD_BACKGROUND_BLUR_DESC,
            ),
            SettingsUserState.KEY_MEMBER_CARD_BACKGROUND_DIM_LIGHT_PERCENT to text(
                UiText.Settings.MEMBER_CARD_BACKGROUND_DIM_LIGHT_LABEL,
                UiText.Settings.MEMBER_CARD_BACKGROUND_DIM_DESC,
            ),
            SettingsUserState.KEY_MEMBER_CARD_BACKGROUND_DIM_DARK_PERCENT to text(
                UiText.Settings.MEMBER_CARD_BACKGROUND_DIM_DARK_LABEL,
                UiText.Settings.MEMBER_CARD_BACKGROUND_DIM_DESC,
            ),
            SettingsUserState.KEY_MEMBER_CARD_SIZE_ADJUST to text(
                UiText.Settings.MEMBER_CARD_SIZE_ADJUST_LABEL,
                UiText.Settings.MEMBER_CARD_SIZE_ADJUST_DESC,
            ),
            SettingsUserState.KEY_MEMBER_CARD_SIZE_WIDTH_DP to text(
                UiText.Settings.MEMBER_CARD_WIDTH_LABEL,
                UiText.Settings.MEMBER_CARD_SIZE_ADJUST_DESC,
            ),
            SettingsUserState.KEY_MEMBER_CARD_SIZE_HEIGHT_DP to text(
                UiText.Settings.MEMBER_CARD_SIZE_HEIGHT_LABEL,
                UiText.Settings.MEMBER_CARD_SIZE_ADJUST_DESC,
            ),
            SettingsUserState.KEY_HIDE_MEMBER_CARD_OPERATION to text(
                UiText.Settings.HIDE_MEMBER_CARD_OPERATION_LABEL,
                UiText.Settings.HIDE_MEMBER_CARD_OPERATION_DESC,
            ),
            SettingsUserState.KEY_HIDE_MEMBER_CARD_BENEFIT to text(
                UiText.Settings.HIDE_MEMBER_CARD_BENEFIT_LABEL,
                UiText.Settings.HIDE_MEMBER_CARD_BENEFIT_DESC,
            ),
            SettingsUserState.KEY_HIDE_MEMBER_CARD_FIRST_BENEFIT to text(
                UiText.Settings.HIDE_MEMBER_CARD_FIRST_BENEFIT_LABEL,
                UiText.Settings.HIDE_MEMBER_CARD_FIRST_BENEFIT_DESC,
            ),
            SettingsUserState.KEY_HIDE_MEMBER_CARD_SECOND_BENEFIT to text(
                UiText.Settings.HIDE_MEMBER_CARD_SECOND_BENEFIT_LABEL,
                UiText.Settings.HIDE_MEMBER_CARD_SECOND_BENEFIT_DESC,
            ),
            SettingsUserState.KEY_HIDE_MEMBER_CARD_THIRD_BENEFIT to text(
                UiText.Settings.HIDE_MEMBER_CARD_THIRD_BENEFIT_LABEL,
                UiText.Settings.HIDE_MEMBER_CARD_THIRD_BENEFIT_DESC,
            ),
            SettingsUserState.KEY_HIDE_MEMBER_CARD_BENEFIT_BAR to text(
                UiText.Settings.HIDE_MEMBER_CARD_BENEFIT_BAR_LABEL,
                UiText.Settings.HIDE_MEMBER_CARD_BENEFIT_BAR_DESC,
            ),
            SettingsUserState.KEY_HIDE_MEMBER_CARD_SVIP_LEVEL to text(
                UiText.Settings.HIDE_MEMBER_CARD_SVIP_LEVEL_LABEL,
                UiText.Settings.HIDE_MEMBER_CARD_SVIP_LEVEL_DESC,
            ),
            SettingsUserState.KEY_HIDE_MEMBER_CARD_SVIP_STATUS to text(
                UiText.Settings.HIDE_MEMBER_CARD_SVIP_STATUS_LABEL,
                UiText.Settings.HIDE_MEMBER_CARD_SVIP_STATUS_DESC,
            ),
            SettingsUserState.KEY_HIDE_MEMBER_CARD_RENEW_BUTTON to text(
                UiText.Settings.HIDE_MEMBER_CARD_RENEW_BUTTON_LABEL,
                UiText.Settings.HIDE_MEMBER_CARD_RENEW_BUTTON_DESC,
            ),
            SettingsUserState.KEY_HIDE_INTL_MEMBER_CARD_SVIP_LEVEL to text(
                UiText.Settings.HIDE_INTL_MEMBER_CARD_SVIP_LEVEL_LABEL,
                UiText.Settings.HIDE_INTL_MEMBER_CARD_SVIP_LEVEL_DESC,
            ),
            SettingsUserState.KEY_HIDE_INTL_MEMBER_CARD_UPGRADE_BUTTON to text(
                UiText.Settings.HIDE_INTL_MEMBER_CARD_UPGRADE_BUTTON_LABEL,
                UiText.Settings.HIDE_INTL_MEMBER_CARD_UPGRADE_BUTTON_DESC,
            ),
            SettingsUserState.KEY_REMOVE_MEMBER_CARD_CLICK to text(
                UiText.Settings.REMOVE_MEMBER_CARD_CLICK_LABEL,
                UiText.Settings.REMOVE_MEMBER_CARD_CLICK_DESC,
            ),
            SettingsUserState.KEY_VIEW_MEMBER_CARD_BACKGROUND_ON_CLICK to text(
                UiText.Settings.VIEW_MEMBER_CARD_BACKGROUND_ON_CLICK_LABEL,
                UiText.Settings.VIEW_MEMBER_CARD_BACKGROUND_ON_CLICK_DESC,
            ),
            SettingsUserState.KEY_CUSTOM_BOTTOM_BAR to text(
                UiText.Settings.CUSTOM_BOTTOM_BAR_LABEL,
                UiText.Settings.CUSTOM_BOTTOM_BAR_DESC,
            ),
            SettingsUserState.KEY_FLOATING_BOTTOM_BAR to text(
                UiText.Settings.FLOATING_BOTTOM_BAR_LABEL,
                UiText.Settings.FLOATING_BOTTOM_BAR_DESC,
            ),
            SettingsUserState.KEY_REPLACE_BOTTOM_AI to text(
                UiText.Settings.REPLACE_BOTTOM_AI_LABEL,
                null,
            ),
            SettingsUserState.KEY_BLOCK_BOTTOM_BADGE to text(
                UiText.Settings.BLOCK_BOTTOM_BADGE_LABEL,
                null,
            ),
            SettingsUserState.KEY_HIDE_TAB_HOME to text(
                UiText.Settings.BOTTOM_BAR_HIDE_TAB_HOME_LABEL,
                null,
            ),
            SettingsUserState.KEY_HIDE_TAB_FILE to text(
                UiText.Settings.BOTTOM_BAR_HIDE_TAB_FILE_LABEL,
                null,
            ),
            SettingsUserState.KEY_HIDE_TAB_SHARE to text(
                UiText.Settings.BOTTOM_BAR_HIDE_TAB_SHARE_LABEL,
                null,
            ),
            SettingsUserState.KEY_HIDE_TAB_VIP to text(
                UiText.Settings.BOTTOM_BAR_HIDE_TAB_VIP_LABEL,
                null,
            ),
            SettingsUserState.KEY_HIDE_TAB_AIGC to text(
                UiText.Settings.BOTTOM_BAR_HIDE_TAB_AIGC_LABEL,
                null,
            ),
            SettingsUserState.KEY_HIDE_TAB_MINE to text(
                UiText.Settings.BOTTOM_BAR_HIDE_TAB_MINE_LABEL,
                null,
            ),
            SettingsUserState.KEY_AUTO_DAILY_SIGN_IN to text(
                UiText.Settings.AUTO_DAILY_SIGN_IN_LABEL,
                UiText.Settings.AUTO_DAILY_SIGN_IN_DESC,
            ),
            SettingsUserState.KEY_UNLOCK_VIDEO_RESTRICTIONS to text(
                UiText.Settings.VIDEO_OPTIONS,
                UiText.Settings.VIDEO_OPTIONS_DESC,
            ),
            SettingsUserState.KEY_UNLOCK_VIDEO_SPEED to text(
                UiText.Settings.UNLOCK_VIDEO_SPEED_LABEL,
                UiText.Settings.UNLOCK_VIDEO_SPEED_DESC,
            ),
            SettingsUserState.KEY_UNLOCK_VIDEO_QUALITY to text(
                UiText.Settings.UNLOCK_VIDEO_QUALITY_LABEL,
                UiText.Settings.UNLOCK_VIDEO_QUALITY_DESC,
            ),
            SettingsUserState.KEY_UNLOCK_VIDEO_SOUND_EFFECT to text(
                UiText.Settings.UNLOCK_VIDEO_SOUND_EFFECT_LABEL,
                UiText.Settings.UNLOCK_VIDEO_SOUND_EFFECT_DESC,
            ),
            SettingsUserState.KEY_VIDEO_SUBTITLE_SIZE to text(
                UiText.Settings.VIDEO_SUBTITLE_SIZE,
                UiText.Settings.VIDEO_SUBTITLE_SIZE_DESC,
            ),
            SettingsUserState.KEY_VIDEO_SUBTITLE_COLOR to text(
                UiText.Settings.VIDEO_SUBTITLE_COLOR,
                UiText.Settings.VIDEO_SUBTITLE_COLOR_DESC,
            ),
            SettingsUserState.KEY_PERFORMANCE_OPTIMIZE to text(
                UiText.Settings.PERFORMANCE_OPTIMIZE_LABEL,
                UiText.Settings.PERFORMANCE_OPTIMIZE_DESC,
            ),
            SettingsUserState.KEY_DISABLE_GARBAGE_CLEAN_SERVICE_REGISTER to text(
                UiText.Settings.DISABLE_GARBAGE_CLEAN_SERVICE_REGISTER_LABEL,
                UiText.Settings.DISABLE_GARBAGE_CLEAN_SERVICE_REGISTER_DESC,
            ),
            SettingsUserState.KEY_DISABLE_DATAPACK_SOCKET_REGISTER to text(
                UiText.Settings.DISABLE_DATAPACK_SOCKET_REGISTER_LABEL,
                UiText.Settings.DISABLE_DATAPACK_SOCKET_REGISTER_DESC,
            ),
            SettingsUserState.KEY_DISABLE_AIGC_BACKGROUND_COMPONENT to text(
                UiText.Settings.DISABLE_AIGC_BACKGROUND_COMPONENT_LABEL,
                UiText.Settings.DISABLE_AIGC_BACKGROUND_COMPONENT_DESC,
            ),
            SettingsUserState.KEY_DISABLE_DYNAMIC_PLUGIN_AUTO_DOWNLOAD to text(
                UiText.Settings.DISABLE_DYNAMIC_PLUGIN_AUTO_DOWNLOAD_LABEL,
                UiText.Settings.DISABLE_DYNAMIC_PLUGIN_AUTO_DOWNLOAD_DESC,
            ),
            SettingsUserState.KEY_DISABLE_OEM_PUSH_SERVICE to text(
                UiText.Settings.DISABLE_OEM_PUSH_SERVICE_LABEL,
                UiText.Settings.DISABLE_OEM_PUSH_SERVICE_DESC,
            ),
            SettingsUserState.KEY_DISABLE_VIDEO_AD_PRELOAD to text(
                UiText.Settings.DISABLE_VIDEO_AD_PRELOAD_LABEL,
                UiText.Settings.DISABLE_VIDEO_AD_PRELOAD_DESC,
            ),
            SettingsUserState.KEY_DISABLE_AD_SDK_INIT to text(
                UiText.Settings.DISABLE_AD_SDK_INIT_LABEL,
                UiText.Settings.DISABLE_AD_SDK_INIT_DESC,
            ),
            SettingsUserState.KEY_DISABLE_SWAN_PRELOAD to text(
                UiText.Settings.DISABLE_SWAN_PRELOAD_LABEL,
                UiText.Settings.DISABLE_SWAN_PRELOAD_DESC,
            ),
            SettingsUserState.KEY_DISABLE_THUMBNAIL_OPERATOR_SERVICE to text(
                UiText.Settings.DISABLE_THUMBNAIL_OPERATOR_SERVICE_LABEL,
                UiText.Settings.DISABLE_THUMBNAIL_OPERATOR_SERVICE_DESC,
            ),
            SettingsUserState.KEY_DISABLE_INCENTIVE_BUSINESS_SERVICE to text(
                UiText.Settings.DISABLE_INCENTIVE_BUSINESS_SERVICE_LABEL,
                UiText.Settings.DISABLE_INCENTIVE_BUSINESS_SERVICE_DESC,
            ),
            SettingsUserState.KEY_DISABLE_MEDIA_BROWSER_SERVICE_AUTOSTART to text(
                UiText.Settings.DISABLE_MEDIA_BROWSER_SERVICE_AUTOSTART_LABEL,
                UiText.Settings.DISABLE_MEDIA_BROWSER_SERVICE_AUTOSTART_DESC,
            ),
            SettingsUserState.KEY_DISABLE_ICON_RESOURCE_DOWNLOAD to text(
                UiText.Settings.DISABLE_ICON_RESOURCE_DOWNLOAD_LABEL,
                UiText.Settings.DISABLE_ICON_RESOURCE_DOWNLOAD_DESC,
            ),
            SettingsUserState.KEY_DISABLE_B2F_GUIDANCE_PREFETCH to text(
                UiText.Settings.DISABLE_B2F_GUIDANCE_PREFETCH_LABEL,
                UiText.Settings.DISABLE_B2F_GUIDANCE_PREFETCH_DESC,
            ),
            SettingsUserState.KEY_BLOCK_INTL_OFFLINE_PACKAGE_INIT to text(
                UiText.Settings.BLOCK_INTL_OFFLINE_PACKAGE_INIT_LABEL,
                UiText.Settings.BLOCK_INTL_OFFLINE_PACKAGE_INIT_DESC,
            ),
            SettingsUserState.KEY_DELAY_INTL_FEED_PRELOAD to text(
                UiText.Settings.DELAY_INTL_FEED_PRELOAD_LABEL,
                UiText.Settings.DELAY_INTL_FEED_PRELOAD_DESC,
            ),
            SettingsUserState.KEY_DELAY_INTL_TASK_SCORE_REFRESH to text(
                UiText.Settings.DELAY_INTL_TASK_SCORE_REFRESH_LABEL,
                UiText.Settings.DELAY_INTL_TASK_SCORE_REFRESH_DESC,
            ),
            SettingsUserState.KEY_BLOCK_INTL_STORY_DOUYIN_INIT to text(
                UiText.Settings.BLOCK_INTL_STORY_DOUYIN_INIT_LABEL,
                UiText.Settings.BLOCK_INTL_STORY_DOUYIN_INIT_DESC,
            ),
            SettingsUserState.KEY_DELAY_INTL_NON_CORE_DIFF_SOCKET to text(
                UiText.Settings.DELAY_INTL_NON_CORE_DIFF_SOCKET_LABEL,
                UiText.Settings.DELAY_INTL_NON_CORE_DIFF_SOCKET_DESC,
            ),
            SettingsUserState.KEY_DELAY_INTL_FLOAT_VIEW_STARTUP to text(
                UiText.Settings.DELAY_INTL_FLOAT_VIEW_STARTUP_LABEL,
                UiText.Settings.DELAY_INTL_FLOAT_VIEW_STARTUP_DESC,
            ),
            SettingsUserState.KEY_BLOCK_INTL_AUDIO_CIRCLE_STARTUP_SHOW to text(
                UiText.Settings.BLOCK_INTL_AUDIO_CIRCLE_STARTUP_SHOW_LABEL,
                UiText.Settings.BLOCK_INTL_AUDIO_CIRCLE_STARTUP_SHOW_DESC,
            ),
            SettingsUserState.KEY_BLOCK_INTL_AIGC_WIDGET_BACKGROUND to text(
                UiText.Settings.BLOCK_INTL_AIGC_WIDGET_BACKGROUND_LABEL,
                UiText.Settings.BLOCK_INTL_AIGC_WIDGET_BACKGROUND_DESC,
            ),
            SettingsUserState.KEY_BLOCK_INTL_ALBUM_AI_INIT to text(
                UiText.Settings.BLOCK_INTL_ALBUM_AI_INIT_LABEL,
                UiText.Settings.BLOCK_INTL_ALBUM_AI_INIT_DESC,
            ),
            SettingsUserState.KEY_DEXKIT_STATUS to text(
                UiText.Settings.DEXKIT_STATUS_LABEL,
                UiText.Settings.DEXKIT_STATUS_DESC,
            ),
        )
    }

    private fun text(label: String, description: String?): SettingsText {
        return SettingsText(label = label, description = description)
    }
}
