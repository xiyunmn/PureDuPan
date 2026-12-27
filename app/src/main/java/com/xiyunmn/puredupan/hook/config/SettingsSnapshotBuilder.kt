package com.xiyunmn.puredupan.hook.config

import android.content.SharedPreferences
import com.xiyunmn.puredupan.hook.config.model.FeatureKeys
import com.xiyunmn.puredupan.hook.config.model.FloatingBarStyle
import com.xiyunmn.puredupan.hook.config.model.MarketingPopup
import com.xiyunmn.puredupan.hook.config.model.SubtitleStyle

/** 将已迁移的偏好按当前宿主能力构建为只读快照。 */
internal object SettingsSnapshotBuilder {
    fun build(
        p: SharedPreferences,
        supportsDexKit: Boolean,
        isFeatureAvailable: (String) -> Boolean,
    ): SettingsSnapshot {
        fun featureBoolean(key: String, defaultValue: Boolean = false): Boolean {
            return p.getBoolean(key, defaultValue) && isFeatureAvailable(key)
        }
        fun featureInt(key: String, defaultValue: Int): Int {
            return if (isFeatureAvailable(key)) p.getInt(key, defaultValue) else defaultValue
        }
        val floatingEnabled = featureBoolean(FeatureKeys.KEY_FLOATING_BOTTOM_BAR)
        val videoEnabled = featureBoolean(FeatureKeys.KEY_UNLOCK_VIDEO_RESTRICTIONS)
        val subtitleSize = videoEnabled && featureBoolean(FeatureKeys.KEY_VIDEO_SUBTITLE_SIZE)
        val subtitleColor = videoEnabled && featureBoolean(FeatureKeys.KEY_VIDEO_SUBTITLE_COLOR)
        val selectedMarketingPopups = MarketingPopup.entries.filterTo(linkedSetOf()) { option ->
            isFeatureAvailable(option.key) && p.getBoolean(option.key, false)
        }
        val popupBlockEnabled = featureBoolean(FeatureKeys.KEY_POPUP_BLOCK, false)
        fun popupBoolean(key: String): Boolean = popupBlockEnabled && featureBoolean(key)
        val homeRecentItemLimitEnabled = featureBoolean(FeatureKeys.KEY_HOME_RECENT_ITEM_LIMIT_ENABLED, false)
        val homeRecentItemLimit = featureInt(FeatureKeys.KEY_HOME_RECENT_ITEM_LIMIT, 3).coerceIn(1, 10)
        val homeSaveItemLimitEnabled = featureBoolean(FeatureKeys.KEY_HOME_SAVE_ITEM_LIMIT_ENABLED, false)
        val homeSaveItemLimit = featureInt(FeatureKeys.KEY_HOME_SAVE_ITEM_LIMIT, 3).coerceIn(1, 10)
        val homeLinkItemLimitEnabled = featureBoolean(FeatureKeys.KEY_HOME_LINK_ITEM_LIMIT_ENABLED, false)
        val homeLinkItemLimit = featureInt(FeatureKeys.KEY_HOME_LINK_ITEM_LIMIT, 3).coerceIn(1, 10)
        val memberCardBackgroundReplaced = featureBoolean(FeatureKeys.KEY_REPLACE_MEMBER_CARD_BACKGROUND)
        val memberCardBackgroundDimLightPercent =
            featureInt(FeatureKeys.KEY_MEMBER_CARD_BACKGROUND_DIM_LIGHT_PERCENT, 0).coerceIn(0, 100)
        val memberCardBackgroundDimDarkPercent =
            featureInt(FeatureKeys.KEY_MEMBER_CARD_BACKGROUND_DIM_DARK_PERCENT, 0).coerceIn(0, 100)
        val memberCardBackgroundUri = p.getString(FeatureKeys.KEY_MEMBER_CARD_BACKGROUND_URI, null)
        val memberCardClickRemoved = featureBoolean(FeatureKeys.KEY_REMOVE_MEMBER_CARD_CLICK, false)
        val memberCardBackgroundViewedOnClick =
            memberCardBackgroundReplaced &&
                !memberCardBackgroundUri.isNullOrBlank() &&
                featureBoolean(FeatureKeys.KEY_VIEW_MEMBER_CARD_BACKGROUND_ON_CLICK, false)
        val myPageContentAutoFollowMemberCard =
            featureBoolean(FeatureKeys.KEY_MY_PAGE_CONTENT_AUTO_FOLLOW_MEMBER_CARD, false)
        val myPageContentManualOffset =
            !myPageContentAutoFollowMemberCard &&
                featureBoolean(FeatureKeys.KEY_MY_PAGE_CONTENT_MANUAL_OFFSET, false)
        val followSystemNightModeEnabled =
            featureBoolean(FeatureKeys.KEY_FOLLOW_SYSTEM_NIGHT_MODE, false)

        return SettingsSnapshot(
            isDetailedLoggingEnabled = p.getBoolean(FeatureKeys.KEY_ENABLE_DETAILED_LOGGING, false),
            isDexKitSupported = supportsDexKit,
            isSplashInterstitialBlockEnabled = featureBoolean(FeatureKeys.KEY_BLOCK_SPLASH_INTERSTITIAL, false),
            isHotStartSplashRemoveEnabled = featureBoolean(FeatureKeys.KEY_REMOVE_HOT_START_SPLASH, false),
            isPopupBlockEnabled = popupBlockEnabled,
            blockedMarketingPopups = if (popupBlockEnabled) selectedMarketingPopups.toSet() else emptySet(),
            isInAppDialogBlocked = popupBoolean(FeatureKeys.KEY_BLOCK_IN_APP_DIALOG),
            isUpdateDialogBlocked = popupBoolean(FeatureKeys.KEY_BLOCK_UPDATE_DIALOG),
            isFullScreenBackupBlocked = popupBoolean(FeatureKeys.KEY_BLOCK_FULL_SCREEN_BACKUP),
            isSharePushGuideBlocked = popupBoolean(FeatureKeys.KEY_BLOCK_SHARE_PUSH_GUIDE),
            isShareGroupFeatureGuideBlocked = popupBoolean(FeatureKeys.KEY_BLOCK_SHARE_GROUP_FEATURE_GUIDE),
            isAppStoreReviewBlocked = popupBoolean(FeatureKeys.KEY_BLOCK_APP_STORE_REVIEW),
            isNonWifiDownloadDialogBlocked = popupBoolean(FeatureKeys.KEY_BLOCK_NON_WIFI_DOWNLOAD_DIALOG),
            isNotificationPromptBlocked = popupBoolean(FeatureKeys.KEY_BLOCK_NOTIFICATION_PROMPT),
            isBottomAiReplaced = featureBoolean(FeatureKeys.KEY_REPLACE_BOTTOM_AI, false),
            isHomeCustomizeEnabled = featureBoolean(FeatureKeys.KEY_HOME_CUSTOMIZE, false),
            isHomeTopPromotionHidden = featureBoolean(FeatureKeys.KEY_HIDE_HOME_TOP_PROMOTION, false),
            isHomeSearchPlaceholderHidden = featureBoolean(FeatureKeys.KEY_HIDE_HOME_SEARCH_PLACEHOLDER, false),
            isHomeSearchAigcIconHidden = featureBoolean(FeatureKeys.KEY_HIDE_HOME_SEARCH_AIGC_ICON, false),
            isHomeToolbarHidden = featureBoolean(FeatureKeys.KEY_HIDE_HOME_TOOLBAR, false),
            isHomeTopBarLockEnabled = featureBoolean(FeatureKeys.KEY_HOME_TOP_BAR_LOCK_ENABLED, false),
            homeTopBarLockMode = ConfigManager.normalizeHomeTopBarLockMode(
                if (isFeatureAvailable(FeatureKeys.KEY_HOME_TOP_BAR_LOCK_MODE)) {
                    p.getString(FeatureKeys.KEY_HOME_TOP_BAR_LOCK_MODE, FeatureKeys.HOME_TOP_BAR_LOCK_MODE_COMPACT)
                } else {
                    FeatureKeys.HOME_TOP_BAR_LOCK_MODE_COMPACT
                },
            ),
            isHomeRecommendSectionHidden = featureBoolean(FeatureKeys.KEY_HIDE_HOME_RECOMMEND_SECTION, false),
            isHomeMemoriesSectionHidden = featureBoolean(FeatureKeys.KEY_HIDE_HOME_MEMORIES_SECTION, false),
            isHomeSaveSectionHidden = featureBoolean(FeatureKeys.KEY_HIDE_HOME_SAVE_SECTION, false),
            isHomeRecentSectionHidden = featureBoolean(FeatureKeys.KEY_HIDE_HOME_RECENT_SECTION, false),
            isHomeRecentSaveCardHidden = featureBoolean(FeatureKeys.KEY_HIDE_HOME_RECENT_SAVE_CARD, false),
            isHomeInspirationSectionHidden = featureBoolean(FeatureKeys.KEY_HIDE_HOME_INSPIRATION_SECTION, false),
            isHomePullUpKukuaiDisabled = featureBoolean(FeatureKeys.KEY_DISABLE_HOME_PULL_UP_KUKUAI, false),
            isHomePullDownRefreshDisabled = featureBoolean(FeatureKeys.KEY_DISABLE_HOME_PULL_DOWN_REFRESH, false),
            isHomeRecentItemLimitEnabled = homeRecentItemLimitEnabled,
            homeRecentItemLimit = homeRecentItemLimit,
            isHomeSaveVerticalLayoutEnabled = featureBoolean(FeatureKeys.KEY_HOME_SAVE_VERTICAL_LAYOUT, false),
            isHomeSaveItemLimitEnabled = homeSaveItemLimitEnabled,
            homeSaveItemLimit = homeSaveItemLimit,
            isHomeLinkItemLimitEnabled = homeLinkItemLimitEnabled,
            homeLinkItemLimit = homeLinkItemLimit,
            isFilePageCustomizeEnabled = featureBoolean(FeatureKeys.KEY_FILE_PAGE_CUSTOMIZE, false),
            isFolderSizeShown = featureBoolean(FeatureKeys.KEY_SHOW_FOLDER_SIZE),
            isFolderFollowingFileSort = featureBoolean(FeatureKeys.KEY_FOLDER_FOLLOW_FILE_SORT),
            isFilePageIconFixEnabled = featureBoolean(FeatureKeys.KEY_FIX_FILE_PAGE_ICONS),
            isFilePageBottomSafetyTipHidden = featureBoolean(FeatureKeys.KEY_HIDE_FILE_PAGE_BOTTOM_SAFETY_TIP, false),
            isDownloadPageCustomizeEnabled = featureBoolean(FeatureKeys.KEY_DOWNLOAD_PAGE_CUSTOMIZE, false),
            isDownloadPageGameGuideHidden = featureBoolean(FeatureKeys.KEY_HIDE_DOWNLOAD_PAGE_GAME_GUIDE, false),
            isDownloadPagePromotionAdHidden = featureBoolean(FeatureKeys.KEY_HIDE_DOWNLOAD_PAGE_PROMOTION_AD, false),
            isDownloadPageMemberPromotionHidden = featureBoolean(FeatureKeys.KEY_HIDE_DOWNLOAD_PAGE_MEMBER_PROMOTION, false),
            isSearchPageCustomizeEnabled = featureBoolean(FeatureKeys.KEY_SEARCH_PAGE_CUSTOMIZE, false),
            isSearchPageAiEntryHidden = featureBoolean(FeatureKeys.KEY_HIDE_SEARCH_PAGE_AI_ENTRY, false),
            isSearchPagePlaceholderHidden = featureBoolean(FeatureKeys.KEY_HIDE_SEARCH_PAGE_PLACEHOLDER, false),
            isSearchPageHistoryHidden = featureBoolean(FeatureKeys.KEY_HIDE_SEARCH_PAGE_HISTORY, false),
            isSearchPageRecommendHidden = featureBoolean(FeatureKeys.KEY_HIDE_SEARCH_PAGE_RECOMMEND, false),
            isIntlSearchPageSvipBannerHidden = featureBoolean(FeatureKeys.KEY_HIDE_INTL_SEARCH_PAGE_SVIP_BANNER, false),
            isSearchPageVoiceSearchHidden = featureBoolean(FeatureKeys.KEY_HIDE_SEARCH_PAGE_VOICE_SEARCH, false),
            isStorageRedirectEnabled = featureBoolean(FeatureKeys.KEY_STORAGE_REDIRECT_ENABLED, false),
            isStorageDownloadRedirectEnabled = featureBoolean(FeatureKeys.KEY_STORAGE_DOWNLOAD_REDIRECT_ENABLED, false),
            storageDownloadTreeUri = p.getString(FeatureKeys.KEY_STORAGE_DOWNLOAD_TREE_URI, null),
            isStorageRemoveOuterPathEnabled = featureBoolean(FeatureKeys.KEY_STORAGE_REMOVE_OUTER_PATH, false),
            isStorageRootGuardEnabled = featureBoolean(FeatureKeys.KEY_STORAGE_ROOT_GUARD_ENABLED, false),
            isStorageWechatBackupRedirectEnabled = featureBoolean(FeatureKeys.KEY_STORAGE_WECHAT_BACKUP_REDIRECT_ENABLED, false),
            isStorageReaderSdkRedirectEnabled = featureBoolean(FeatureKeys.KEY_STORAGE_READER_SDK_REDIRECT_ENABLED, false),
            isTransferSvipCardBlocked = featureBoolean(FeatureKeys.KEY_BLOCK_TRANSFER_SVIP_CARD, false),
            isMyPageCustomizeEnabled = featureBoolean(FeatureKeys.KEY_MY_PAGE_CUSTOMIZE, false),
            isMyPageContentAutoFollowMemberCardEnabled = myPageContentAutoFollowMemberCard,
            isMyPageContentManualOffsetEnabled = myPageContentManualOffset,
            myPageContentOffsetYDp = if (isFeatureAvailable(FeatureKeys.KEY_MY_PAGE_CONTENT_OFFSET_Y_DP)) {
                p.getInt(FeatureKeys.KEY_MY_PAGE_CONTENT_OFFSET_Y_DP, 0).coerceIn(-160, 160)
            } else {
                0
            },
            isGameCenterRemoved = featureBoolean(FeatureKeys.KEY_REMOVE_GAME_CENTER, false),
            isAboutMeBannerRemoved = featureBoolean(FeatureKeys.KEY_REMOVE_ABOUT_ME_BANNER, false),
            isMyServiceRemoved = featureBoolean(FeatureKeys.KEY_REMOVE_MY_SERVICE, false),
            isAboutMeCoinCenterBubbleHidden = featureBoolean(FeatureKeys.KEY_HIDE_ABOUT_ME_COIN_CENTER_BUBBLE, false),
            isAboutMeSignInDotHidden = featureBoolean(FeatureKeys.KEY_HIDE_ABOUT_ME_SIGN_IN_DOT, false),
            isAboutMeManageSpaceTextHidden = featureBoolean(FeatureKeys.KEY_HIDE_ABOUT_ME_MANAGE_SPACE_TEXT, false),
            isAboutMeRewardTextHidden = featureBoolean(FeatureKeys.KEY_HIDE_ABOUT_ME_REWARD_TEXT, false),
            isAboutMeAccountExitTextHidden = featureBoolean(FeatureKeys.KEY_HIDE_ABOUT_ME_ACCOUNT_EXIT_TEXT, false),
            isAboutMeStarSkinTextHidden = featureBoolean(FeatureKeys.KEY_HIDE_ABOUT_ME_STAR_SKIN_TEXT, false),
            isHomeFabRemoved = popupBoolean(FeatureKeys.KEY_REMOVE_HOME_FAB),
            isRenewButtonHidden = featureBoolean(FeatureKeys.KEY_HIDE_RENEW_BUTTON, false),
            isBottomBarBadgeBlocked = featureBoolean(FeatureKeys.KEY_BLOCK_BOTTOM_BADGE, false),
            isAlbumBackupBarBlocked = featureBoolean(FeatureKeys.KEY_BLOCK_ALBUM_BACKUP_BAR, false),
            isAboutMeAiCoinAssetHidden = featureBoolean(FeatureKeys.KEY_HIDE_ABOUT_ME_AI_COIN_ASSET, false),
            isMemberCardCustomizeEnabled = featureBoolean(FeatureKeys.KEY_MEMBER_CARD_CUSTOMIZE, false),
            isMemberCardBackgroundReplaced = memberCardBackgroundReplaced,
            memberCardBackgroundUri = memberCardBackgroundUri,
            memberCardBackgroundBlurRadius = if (isFeatureAvailable(FeatureKeys.KEY_MEMBER_CARD_BACKGROUND_BLUR_RADIUS)) {
                p.getInt(FeatureKeys.KEY_MEMBER_CARD_BACKGROUND_BLUR_RADIUS, 0)
            } else {
                0
            },
            memberCardBackgroundDimLightPercent = memberCardBackgroundDimLightPercent,
            memberCardBackgroundDimDarkPercent = memberCardBackgroundDimDarkPercent,
            memberCardBackgroundScalePercent = p.getInt(FeatureKeys.KEY_MEMBER_CARD_BACKGROUND_SCALE_PERCENT, 100)
                .coerceIn(100, 300),
            memberCardBackgroundRotationDegrees = p.getInt(FeatureKeys.KEY_MEMBER_CARD_BACKGROUND_ROTATION_DEGREES, 0)
                .floorMod360(),
            memberCardBackgroundMirror = p.getBoolean(FeatureKeys.KEY_MEMBER_CARD_BACKGROUND_MIRROR, false),
            memberCardBackgroundOffsetXPermille = p.getInt(FeatureKeys.KEY_MEMBER_CARD_BACKGROUND_OFFSET_X_PERMILLE, 0)
                .coerceIn(-1000, 1000),
            memberCardBackgroundOffsetYPermille = p.getInt(FeatureKeys.KEY_MEMBER_CARD_BACKGROUND_OFFSET_Y_PERMILLE, 0)
                .coerceIn(-1000, 1000),
            isMemberCardSizeAdjusted = featureBoolean(FeatureKeys.KEY_MEMBER_CARD_SIZE_ADJUST, false),
            memberCardWidthDp = if (isFeatureAvailable(FeatureKeys.KEY_MEMBER_CARD_SIZE_WIDTH_DP)) {
                p.getInt(FeatureKeys.KEY_MEMBER_CARD_SIZE_WIDTH_DP, 0)
            } else {
                0
            },
            memberCardHeightDp = if (isFeatureAvailable(FeatureKeys.KEY_MEMBER_CARD_SIZE_HEIGHT_DP)) {
                p.getInt(FeatureKeys.KEY_MEMBER_CARD_SIZE_HEIGHT_DP, 0).coerceIn(0, 560)
            } else {
                0
            },
            isMemberCardOperationHidden = featureBoolean(FeatureKeys.KEY_HIDE_MEMBER_CARD_OPERATION, false),
            isMemberCardBenefitHidden = featureBoolean(FeatureKeys.KEY_HIDE_MEMBER_CARD_BENEFIT, false),
            isMemberCardFirstBenefitHidden = featureBoolean(FeatureKeys.KEY_HIDE_MEMBER_CARD_FIRST_BENEFIT, false),
            isMemberCardSecondBenefitHidden = featureBoolean(FeatureKeys.KEY_HIDE_MEMBER_CARD_SECOND_BENEFIT, false),
            isMemberCardThirdBenefitHidden = featureBoolean(FeatureKeys.KEY_HIDE_MEMBER_CARD_THIRD_BENEFIT, false),
            isMemberCardBenefitBarHidden = featureBoolean(FeatureKeys.KEY_HIDE_MEMBER_CARD_BENEFIT_BAR, false),
            isMemberCardSvipLevelHidden = featureBoolean(FeatureKeys.KEY_HIDE_MEMBER_CARD_SVIP_LEVEL, false),
            isMemberCardSvipStatusHidden = featureBoolean(FeatureKeys.KEY_HIDE_MEMBER_CARD_SVIP_STATUS, false),
            isMemberCardRenewButtonHidden = featureBoolean(FeatureKeys.KEY_HIDE_MEMBER_CARD_RENEW_BUTTON, false),
            isIntlMemberCardSvipLevelHidden = featureBoolean(FeatureKeys.KEY_HIDE_INTL_MEMBER_CARD_SVIP_LEVEL, false),
            isIntlMemberCardUpgradeButtonHidden = featureBoolean(
                FeatureKeys.KEY_HIDE_INTL_MEMBER_CARD_UPGRADE_BUTTON,
                false,
            ),
            isMemberCardClickRemoved = memberCardClickRemoved,
            isMemberCardBackgroundViewedOnClick = memberCardBackgroundViewedOnClick,
            isFollowSystemNightModeEnabled = followSystemNightModeEnabled,
            isAdaptiveStartupSplashEnabled = featureBoolean(FeatureKeys.KEY_ADAPTIVE_STARTUP_SPLASH),
            isDefaultStartupTabEnabled = featureBoolean(FeatureKeys.KEY_DEFAULT_STARTUP_TAB_ENABLED),
            defaultStartupTab = if (isFeatureAvailable(FeatureKeys.KEY_DEFAULT_STARTUP_TAB)) {
                p.getString(FeatureKeys.KEY_DEFAULT_STARTUP_TAB, null)
            } else null,
            isDownloadOpenWithEnabled = featureBoolean(FeatureKeys.KEY_DOWNLOAD_OPEN_WITH),
            isAutoDailySignInEnabled = featureBoolean(FeatureKeys.KEY_AUTO_DAILY_SIGN_IN, false),
            isVideoSpeedUnlockEnabled = videoEnabled && featureBoolean(FeatureKeys.KEY_UNLOCK_VIDEO_SPEED),
            isVideoQualityUnlockEnabled = videoEnabled && featureBoolean(FeatureKeys.KEY_UNLOCK_VIDEO_QUALITY),
            isVideoSoundEffectUnlockEnabled = videoEnabled && featureBoolean(FeatureKeys.KEY_UNLOCK_VIDEO_SOUND_EFFECT),
            isVideoSubtitleSizeEnabled = subtitleSize,
            isVideoSubtitleColorEnabled = subtitleColor,
            subtitleSizeTenths = if (subtitleSize) {
                featureInt(FeatureKeys.KEY_VIDEO_SUBTITLE_SIZE_TENTHS, 0)
                    .takeIf { it in SubtitleStyle.SIZE_RANGE } ?: 0
            } else 0,
            subtitleTextColor = if (subtitleColor) {
                featureInt(FeatureKeys.KEY_VIDEO_SUBTITLE_TEXT_COLOR, 0).takeIf { it ushr 24 == 255 } ?: 0
            } else 0,
            isPerformanceOptimizeEnabled = featureBoolean(FeatureKeys.KEY_PERFORMANCE_OPTIMIZE, false),
            isIntlSplashStartupAccelerateEnabled = featureBoolean(
                FeatureKeys.KEY_ACCELERATE_INTL_SPLASH_STARTUP,
                false,
            ),
            isGarbageCleanServiceRegisterDisabled = featureBoolean(
                FeatureKeys.KEY_DISABLE_GARBAGE_CLEAN_SERVICE_REGISTER,
                false,
            ),
            isDatapackSocketRegisterDisabled = featureBoolean(
                FeatureKeys.KEY_DISABLE_DATAPACK_SOCKET_REGISTER,
                false,
            ),
            isAigcBackgroundComponentDisabled = featureBoolean(
                FeatureKeys.KEY_DISABLE_AIGC_BACKGROUND_COMPONENT,
                false,
            ),
            isDynamicPluginAutoDownloadDisabled = featureBoolean(
                FeatureKeys.KEY_DISABLE_DYNAMIC_PLUGIN_AUTO_DOWNLOAD,
                false,
            ),
            isOemPushServiceDisabled = featureBoolean(
                FeatureKeys.KEY_DISABLE_OEM_PUSH_SERVICE,
                false,
            ),
            isVideoAdPreloadDisabled = featureBoolean(
                FeatureKeys.KEY_DISABLE_VIDEO_AD_PRELOAD,
                false,
            ),
            isAdSdkInitDisabled = featureBoolean(
                FeatureKeys.KEY_DISABLE_AD_SDK_INIT,
                false,
            ),
            isSwanPreloadDisabled = featureBoolean(
                FeatureKeys.KEY_DISABLE_SWAN_PRELOAD,
                false,
            ),
            isThumbnailOperatorServiceDisabled = featureBoolean(
                FeatureKeys.KEY_DISABLE_THUMBNAIL_OPERATOR_SERVICE,
                false,
            ),
            isIncentiveBusinessServiceDisabled = featureBoolean(
                FeatureKeys.KEY_DISABLE_INCENTIVE_BUSINESS_SERVICE,
                false,
            ),
            isMediaBrowserServiceAutostartDisabled = featureBoolean(
                FeatureKeys.KEY_DISABLE_MEDIA_BROWSER_SERVICE_AUTOSTART,
                false,
            ),
            isIconResourceDownloadDisabled = featureBoolean(
                FeatureKeys.KEY_DISABLE_ICON_RESOURCE_DOWNLOAD,
                false,
            ),
            isB2fGuidancePrefetchDisabled = featureBoolean(
                FeatureKeys.KEY_DISABLE_B2F_GUIDANCE_PREFETCH,
                false,
            ),
            isIntlOfflinePackageInitBlocked = featureBoolean(
                FeatureKeys.KEY_BLOCK_INTL_OFFLINE_PACKAGE_INIT,
                false,
            ),
            isIntlFeedPreloadDelayed = featureBoolean(
                FeatureKeys.KEY_DELAY_INTL_FEED_PRELOAD,
                false,
            ),
            isIntlTaskScoreRefreshDelayed = featureBoolean(
                FeatureKeys.KEY_DELAY_INTL_TASK_SCORE_REFRESH,
                false,
            ),
            isIntlStoryDouyinInitBlocked = featureBoolean(
                FeatureKeys.KEY_BLOCK_INTL_STORY_DOUYIN_INIT,
                false,
            ),
            isIntlNonCoreDiffSocketDelayed = featureBoolean(
                FeatureKeys.KEY_DELAY_INTL_NON_CORE_DIFF_SOCKET,
                false,
            ),
            isIntlFloatViewStartupDelayed = featureBoolean(
                FeatureKeys.KEY_DELAY_INTL_FLOAT_VIEW_STARTUP,
                false,
            ),
            isIntlAudioCircleStartupShowBlocked = featureBoolean(
                FeatureKeys.KEY_BLOCK_INTL_AUDIO_CIRCLE_STARTUP_SHOW,
                false,
            ),
            isIntlAigcWidgetBackgroundBlocked = featureBoolean(
                FeatureKeys.KEY_BLOCK_INTL_AIGC_WIDGET_BACKGROUND,
                false,
            ),
            isIntlAlbumAiInitBlocked = featureBoolean(
                FeatureKeys.KEY_BLOCK_INTL_ALBUM_AI_INIT,
                false,
            ),
            isBottomBarCustomEnabled = featureBoolean(FeatureKeys.KEY_CUSTOM_BOTTOM_BAR, false),
            isFloatingBottomBarEnabled = floatingEnabled,
            floatingBarStyle = if (floatingEnabled) {
                FloatingBarStyle.read(p, isFeatureAvailable)
            } else FloatingBarStyle.defaults,
            isBottomBarTabFileHidden = featureBoolean(FeatureKeys.KEY_HIDE_TAB_FILE, false),
            isBottomBarTabShareHidden = featureBoolean(FeatureKeys.KEY_HIDE_TAB_SHARE, false),
            isBottomBarTabVipHidden = featureBoolean(FeatureKeys.KEY_HIDE_TAB_VIP, false),
            isBottomBarTabAigcHidden = featureBoolean(FeatureKeys.KEY_HIDE_TAB_AIGC, false),
            isBottomBarTabHomeHidden = featureBoolean(FeatureKeys.KEY_HIDE_TAB_HOME, false),
            isBottomBarTabMineHidden = featureBoolean(FeatureKeys.KEY_HIDE_TAB_MINE, false),
            areRestrictedFeaturesUnlocked = p.getBoolean(ConfigManager.KEY_RESTRICTED_FEATURES_UNLOCKED, false),
        )
    }

    private fun Int.floorMod360(): Int = ((this % 360) + 360) % 360
}
