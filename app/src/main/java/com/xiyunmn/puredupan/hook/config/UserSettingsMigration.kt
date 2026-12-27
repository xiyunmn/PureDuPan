package com.xiyunmn.puredupan.hook.config

import android.content.SharedPreferences
import com.xiyunmn.puredupan.hook.config.model.FeatureKeys
import com.xiyunmn.puredupan.hook.config.model.MarketingPopup

/** 将旧设置转换为当前键值；运行时快照不再推导历史缺省值。 */
internal object UserSettingsMigration {
    const val VERSION = 2
    const val VERSION_KEY = "user_settings_schema_version"

    private val masterChildren = linkedMapOf(
        FeatureKeys.KEY_POPUP_BLOCK to listOf(
            FeatureKeys.KEY_BLOCK_IN_APP_DIALOG,
            FeatureKeys.KEY_BLOCK_UPDATE_DIALOG,
            FeatureKeys.KEY_BLOCK_FULL_SCREEN_BACKUP,
            FeatureKeys.KEY_BLOCK_SHARE_PUSH_GUIDE,
            FeatureKeys.KEY_BLOCK_SHARE_GROUP_FEATURE_GUIDE,
            FeatureKeys.KEY_BLOCK_APP_STORE_REVIEW,
            FeatureKeys.KEY_BLOCK_NON_WIFI_DOWNLOAD_DIALOG,
            FeatureKeys.KEY_BLOCK_NOTIFICATION_PROMPT,
            FeatureKeys.KEY_REMOVE_HOME_FAB,
        ) + MarketingPopup.entries.map { it.key },
        FeatureKeys.KEY_MEMBER_CARD_CUSTOMIZE to listOf(
            FeatureKeys.KEY_REPLACE_MEMBER_CARD_BACKGROUND,
            FeatureKeys.KEY_REMOVE_MEMBER_CARD_CLICK,
            FeatureKeys.KEY_VIEW_MEMBER_CARD_BACKGROUND_ON_CLICK,
            FeatureKeys.KEY_MEMBER_CARD_SIZE_ADJUST,
            FeatureKeys.KEY_HIDE_MEMBER_CARD_OPERATION,
            FeatureKeys.KEY_HIDE_MEMBER_CARD_BENEFIT,
            FeatureKeys.KEY_HIDE_MEMBER_CARD_FIRST_BENEFIT,
            FeatureKeys.KEY_HIDE_MEMBER_CARD_SECOND_BENEFIT,
            FeatureKeys.KEY_HIDE_MEMBER_CARD_THIRD_BENEFIT,
            FeatureKeys.KEY_HIDE_MEMBER_CARD_BENEFIT_BAR,
            FeatureKeys.KEY_HIDE_MEMBER_CARD_SVIP_LEVEL,
            FeatureKeys.KEY_HIDE_MEMBER_CARD_SVIP_STATUS,
            FeatureKeys.KEY_HIDE_MEMBER_CARD_RENEW_BUTTON,
            FeatureKeys.KEY_HIDE_INTL_MEMBER_CARD_SVIP_LEVEL,
            FeatureKeys.KEY_HIDE_INTL_MEMBER_CARD_UPGRADE_BUTTON,
        ),
        FeatureKeys.KEY_HOME_CUSTOMIZE to listOf(
            FeatureKeys.KEY_HIDE_HOME_TOP_PROMOTION,
            FeatureKeys.KEY_HIDE_HOME_SEARCH_PLACEHOLDER,
            FeatureKeys.KEY_HIDE_HOME_SEARCH_AIGC_ICON,
            FeatureKeys.KEY_HIDE_HOME_TOOLBAR,
            FeatureKeys.KEY_HOME_TOP_BAR_LOCK_ENABLED,
            FeatureKeys.KEY_HIDE_HOME_RECOMMEND_SECTION,
            FeatureKeys.KEY_HIDE_HOME_MEMORIES_SECTION,
            FeatureKeys.KEY_HIDE_HOME_SAVE_SECTION,
            FeatureKeys.KEY_HIDE_HOME_RECENT_SECTION,
            FeatureKeys.KEY_HIDE_HOME_RECENT_SAVE_CARD,
            FeatureKeys.KEY_HIDE_HOME_INSPIRATION_SECTION,
            FeatureKeys.KEY_DISABLE_HOME_PULL_UP_KUKUAI,
            FeatureKeys.KEY_DISABLE_HOME_PULL_DOWN_REFRESH,
            FeatureKeys.KEY_HOME_SAVE_VERTICAL_LAYOUT,
            FeatureKeys.KEY_HOME_RECENT_ITEM_LIMIT_ENABLED,
            FeatureKeys.KEY_HOME_SAVE_ITEM_LIMIT_ENABLED,
            FeatureKeys.KEY_HOME_LINK_ITEM_LIMIT_ENABLED,
        ),
        FeatureKeys.KEY_FILE_PAGE_CUSTOMIZE to listOf(
            FeatureKeys.KEY_SHOW_FOLDER_SIZE,
            FeatureKeys.KEY_FOLDER_FOLLOW_FILE_SORT,
            FeatureKeys.KEY_FIX_FILE_PAGE_ICONS,
            FeatureKeys.KEY_HIDE_FILE_PAGE_BOTTOM_SAFETY_TIP,
            FeatureKeys.KEY_BLOCK_ALBUM_BACKUP_BAR,
            FeatureKeys.KEY_BLOCK_TRANSFER_SVIP_CARD,
        ),
        FeatureKeys.KEY_DOWNLOAD_PAGE_CUSTOMIZE to listOf(
            FeatureKeys.KEY_HIDE_DOWNLOAD_PAGE_GAME_GUIDE,
            FeatureKeys.KEY_HIDE_DOWNLOAD_PAGE_PROMOTION_AD,
            FeatureKeys.KEY_HIDE_DOWNLOAD_PAGE_MEMBER_PROMOTION,
        ),
        FeatureKeys.KEY_SEARCH_PAGE_CUSTOMIZE to listOf(
            FeatureKeys.KEY_HIDE_SEARCH_PAGE_AI_ENTRY,
            FeatureKeys.KEY_HIDE_SEARCH_PAGE_PLACEHOLDER,
            FeatureKeys.KEY_HIDE_SEARCH_PAGE_HISTORY,
            FeatureKeys.KEY_HIDE_SEARCH_PAGE_RECOMMEND,
            FeatureKeys.KEY_HIDE_INTL_SEARCH_PAGE_SVIP_BANNER,
            FeatureKeys.KEY_HIDE_SEARCH_PAGE_VOICE_SEARCH,
        ),
        FeatureKeys.KEY_MY_PAGE_CUSTOMIZE to listOf(
            FeatureKeys.KEY_MY_PAGE_CONTENT_AUTO_FOLLOW_MEMBER_CARD,
            FeatureKeys.KEY_MY_PAGE_CONTENT_MANUAL_OFFSET,
            FeatureKeys.KEY_HIDE_RENEW_BUTTON,
            FeatureKeys.KEY_REMOVE_GAME_CENTER,
            FeatureKeys.KEY_REMOVE_ABOUT_ME_BANNER,
            FeatureKeys.KEY_REMOVE_MY_SERVICE,
            FeatureKeys.KEY_HIDE_ABOUT_ME_COIN_CENTER_BUBBLE,
            FeatureKeys.KEY_HIDE_ABOUT_ME_SIGN_IN_DOT,
            FeatureKeys.KEY_HIDE_ABOUT_ME_AI_COIN_ASSET,
            FeatureKeys.KEY_HIDE_ABOUT_ME_MANAGE_SPACE_TEXT,
            FeatureKeys.KEY_HIDE_ABOUT_ME_REWARD_TEXT,
            FeatureKeys.KEY_HIDE_ABOUT_ME_ACCOUNT_EXIT_TEXT,
            FeatureKeys.KEY_HIDE_ABOUT_ME_STAR_SKIN_TEXT,
        ),
        FeatureKeys.KEY_CUSTOM_BOTTOM_BAR to listOf(
            FeatureKeys.KEY_REPLACE_BOTTOM_AI,
            FeatureKeys.KEY_FLOATING_BOTTOM_BAR,
            FeatureKeys.KEY_BLOCK_BOTTOM_BADGE,
            FeatureKeys.KEY_HIDE_TAB_FILE,
            FeatureKeys.KEY_HIDE_TAB_SHARE,
            FeatureKeys.KEY_HIDE_TAB_VIP,
            FeatureKeys.KEY_HIDE_TAB_AIGC,
            FeatureKeys.KEY_HIDE_TAB_HOME,
            FeatureKeys.KEY_HIDE_TAB_MINE,
        ),
        FeatureKeys.KEY_UNLOCK_VIDEO_RESTRICTIONS to listOf(
            FeatureKeys.KEY_UNLOCK_VIDEO_SPEED,
            FeatureKeys.KEY_UNLOCK_VIDEO_QUALITY,
            FeatureKeys.KEY_UNLOCK_VIDEO_SOUND_EFFECT,
            FeatureKeys.KEY_VIDEO_SUBTITLE_SIZE,
            FeatureKeys.KEY_VIDEO_SUBTITLE_COLOR,
        ),
        FeatureKeys.KEY_PERFORMANCE_OPTIMIZE to listOf(
            FeatureKeys.KEY_DISABLE_GARBAGE_CLEAN_SERVICE_REGISTER,
            FeatureKeys.KEY_DISABLE_DATAPACK_SOCKET_REGISTER,
            FeatureKeys.KEY_DISABLE_AIGC_BACKGROUND_COMPONENT,
            FeatureKeys.KEY_DISABLE_DYNAMIC_PLUGIN_AUTO_DOWNLOAD,
            FeatureKeys.KEY_DISABLE_OEM_PUSH_SERVICE,
            FeatureKeys.KEY_DISABLE_VIDEO_AD_PRELOAD,
            FeatureKeys.KEY_DISABLE_AD_SDK_INIT,
            FeatureKeys.KEY_DISABLE_SWAN_PRELOAD,
            FeatureKeys.KEY_DISABLE_THUMBNAIL_OPERATOR_SERVICE,
            FeatureKeys.KEY_DISABLE_INCENTIVE_BUSINESS_SERVICE,
            FeatureKeys.KEY_DISABLE_MEDIA_BROWSER_SERVICE_AUTOSTART,
            FeatureKeys.KEY_DISABLE_ICON_RESOURCE_DOWNLOAD,
            FeatureKeys.KEY_DISABLE_B2F_GUIDANCE_PREFETCH,
            FeatureKeys.KEY_BLOCK_INTL_OFFLINE_PACKAGE_INIT,
            FeatureKeys.KEY_DELAY_INTL_FEED_PRELOAD,
            FeatureKeys.KEY_DELAY_INTL_TASK_SCORE_REFRESH,
            FeatureKeys.KEY_BLOCK_INTL_STORY_DOUYIN_INIT,
            FeatureKeys.KEY_DELAY_INTL_NON_CORE_DIFF_SOCKET,
            FeatureKeys.KEY_DELAY_INTL_FLOAT_VIEW_STARTUP,
            FeatureKeys.KEY_BLOCK_INTL_AUDIO_CIRCLE_STARTUP_SHOW,
            FeatureKeys.KEY_BLOCK_INTL_AIGC_WIDGET_BACKGROUND,
            FeatureKeys.KEY_BLOCK_INTL_ALBUM_AI_INIT,
        ),
    )

    fun normalize(saved: Map<String, *>, supportedKeys: Set<String>): Map<String, Any> {
        val values = saved.filterValues { it != null }.mapValues { it.value!! }.toMutableMap()
        fun enabled(key: String): Boolean = key in supportedKeys && values[key] == true
        if (FeatureKeys.KEY_BLOCK_POPUP_COUPON_GIFT_V3 in supportedKeys &&
            !values.containsKey(FeatureKeys.KEY_BLOCK_POPUP_COUPON_GIFT_V3)
        ) {
            values[FeatureKeys.KEY_BLOCK_POPUP_COUPON_GIFT_V3] = enabled(FeatureKeys.KEY_BLOCK_IN_APP_DIALOG)
        }
        if (FeatureKeys.KEY_HOME_LINK_ITEM_LIMIT in supportedKeys &&
            !values.containsKey(FeatureKeys.KEY_HOME_LINK_ITEM_LIMIT)
        ) {
            values[FeatureKeys.KEY_HOME_LINK_ITEM_LIMIT] =
                ((values[FeatureKeys.KEY_HOME_SAVE_ITEM_LIMIT] as? Int) ?: 3).coerceIn(1, 10)
        }
        masterChildren.forEach { (master, children) ->
            if (master in supportedKeys && !values.containsKey(master)) {
                val dimmed = master == FeatureKeys.KEY_MEMBER_CARD_CUSTOMIZE && listOf(
                    FeatureKeys.KEY_MEMBER_CARD_BACKGROUND_DIM_LIGHT_PERCENT,
                    FeatureKeys.KEY_MEMBER_CARD_BACKGROUND_DIM_DARK_PERCENT,
                ).any { it in supportedKeys && ((values[it] as? Int) ?: 0).coerceIn(0, 100) > 0 }
                values[master] = dimmed || children.any { key ->
                    if (key == FeatureKeys.KEY_VIEW_MEMBER_CARD_BACKGROUND_ON_CLICK) {
                        enabled(key) && enabled(FeatureKeys.KEY_REPLACE_MEMBER_CARD_BACKGROUND) &&
                            !(values[FeatureKeys.KEY_MEMBER_CARD_BACKGROUND_URI] as? String).isNullOrBlank()
                    } else enabled(key)
                }
            }
        }
        return values
    }

    fun ensure(prefs: SharedPreferences, supportedKeys: Set<String>) {
        val previousVersion = prefs.getInt(VERSION_KEY, 0)
        if (previousVersion >= VERSION) return
        val saved = prefs.all
        val normalized = normalize(saved, supportedKeys)
        val editor = prefs.edit()
        normalized.forEach { (key, value) ->
            // 已完成 v1 迁移的宿主只补视频总开关，保留其他组后来清除的键。
            if (previousVersion == 1 && key != FeatureKeys.KEY_UNLOCK_VIDEO_RESTRICTIONS) return@forEach
            if (!saved.containsKey(key)) {
                when (value) {
                    is Boolean -> editor.putBoolean(key, value)
                    is Int -> editor.putInt(key, value)
                }
            }
        }
        // 与回填值一起异步落盘，避免在宿主冷启动主线程同步阻塞磁盘 I/O。
        editor.putInt(VERSION_KEY, VERSION).apply()
    }
}
