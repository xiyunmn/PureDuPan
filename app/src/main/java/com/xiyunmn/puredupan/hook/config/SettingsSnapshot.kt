package com.xiyunmn.puredupan.hook.config

import com.xiyunmn.puredupan.hook.config.model.FloatingBarStyle
import com.xiyunmn.puredupan.hook.config.model.FeatureKeys
import com.xiyunmn.puredupan.hook.config.model.MarketingPopup

data class SettingsSnapshot(
    // 日志
    val isDetailedLoggingEnabled: Boolean = false,
    val isDexKitSupported: Boolean = false,

    // 开屏广告与弹窗屏蔽
    val isSplashInterstitialBlockEnabled: Boolean = false,
    val isHotStartSplashRemoveEnabled: Boolean = false,
    val isPopupBlockEnabled: Boolean = false,
    val blockedMarketingPopups: Set<MarketingPopup> = emptySet(),
    val isInAppDialogBlocked: Boolean = false,
    val isUpdateDialogBlocked: Boolean = false,
    val isFullScreenBackupBlocked: Boolean = false,
    val isSharePushGuideBlocked: Boolean = false,
    val isShareGroupFeatureGuideBlocked: Boolean = false,
    val isAppStoreReviewBlocked: Boolean = false,
    val isNonWifiDownloadDialogBlocked: Boolean = false,
    val isNotificationPromptBlocked: Boolean = false,

    // 宿主界面定制
    val isBottomAiReplaced: Boolean = false,
    val isHomeCustomizeEnabled: Boolean = false,
    val isHomeTopPromotionHidden: Boolean = false,
    val isHomeSearchPlaceholderHidden: Boolean = false,
    val isHomeSearchAigcIconHidden: Boolean = false,
    val isHomeToolbarHidden: Boolean = false,
    val isHomeTopBarLockEnabled: Boolean = false,
    val homeTopBarLockMode: String = com.xiyunmn.puredupan.hook.config.model.FeatureKeys.HOME_TOP_BAR_LOCK_MODE_COMPACT,
    val isHomeRecommendSectionHidden: Boolean = false,
    val isHomeMemoriesSectionHidden: Boolean = false,
    val isHomeSaveSectionHidden: Boolean = false,
    val isHomeRecentSectionHidden: Boolean = false,
    val isHomeRecentSaveCardHidden: Boolean = false,
    val isHomeInspirationSectionHidden: Boolean = false,
    val isHomePullUpKukuaiDisabled: Boolean = false,
    val isHomePullDownRefreshDisabled: Boolean = false,
    val isHomeRecentItemLimitEnabled: Boolean = false,
    val homeRecentItemLimit: Int = 3,
    val isHomeSaveVerticalLayoutEnabled: Boolean = false,
    val isHomeSaveItemLimitEnabled: Boolean = false,
    val homeSaveItemLimit: Int = 3,
    val isHomeLinkItemLimitEnabled: Boolean = false,
    val homeLinkItemLimit: Int = 3,
    val isFilePageCustomizeEnabled: Boolean = false,
    val isFolderSizeShown: Boolean = false,
    val isFolderFollowingFileSort: Boolean = false,
    val isFilePageIconFixEnabled: Boolean = false,
    val isFilePageBottomSafetyTipHidden: Boolean = false,
    val isDownloadPageCustomizeEnabled: Boolean = false,
    val isDownloadPageGameGuideHidden: Boolean = false,
    val isDownloadPagePromotionAdHidden: Boolean = false,
    val isDownloadPageMemberPromotionHidden: Boolean = false,
    val isSearchPageCustomizeEnabled: Boolean = false,
    val isSearchPageAiEntryHidden: Boolean = false,
    val isSearchPagePlaceholderHidden: Boolean = false,
    val isSearchPageHistoryHidden: Boolean = false,
    val isSearchPageRecommendHidden: Boolean = false,
    val isIntlSearchPageSvipBannerHidden: Boolean = false,
    val isSearchPageVoiceSearchHidden: Boolean = false,
    // 存储重定向，默认关闭
    val isStorageRedirectEnabled: Boolean = false,
    val isStorageDownloadRedirectEnabled: Boolean = false,
    val storageDownloadTreeUri: String? = null,
    val isStorageRemoveOuterPathEnabled: Boolean = false,
    val isStorageRootGuardEnabled: Boolean = false,
    val isStorageWechatBackupRedirectEnabled: Boolean = false,
    val isStorageReaderSdkRedirectEnabled: Boolean = false,
    val isTransferSvipCardBlocked: Boolean = false,
    val isMyPageCustomizeEnabled: Boolean = false,
    val isMyPageContentAutoFollowMemberCardEnabled: Boolean = false,
    val isMyPageContentManualOffsetEnabled: Boolean = false,
    val myPageContentOffsetYDp: Int = 0,
    val isGameCenterRemoved: Boolean = false,
    val isAboutMeBannerRemoved: Boolean = false,
    val isMyServiceRemoved: Boolean = false,
    val isAboutMeCoinCenterBubbleHidden: Boolean = false,
    val isAboutMeSignInDotHidden: Boolean = false,
    val isAboutMeManageSpaceTextHidden: Boolean = false,
    val isAboutMeRewardTextHidden: Boolean = false,
    val isAboutMeAccountExitTextHidden: Boolean = false,
    val isAboutMeStarSkinTextHidden: Boolean = false,
    val isHomeFabRemoved: Boolean = false,
    val isRenewButtonHidden: Boolean = false,
    val isBottomBarBadgeBlocked: Boolean = false,
    val isAlbumBackupBarBlocked: Boolean = false,
    val isAboutMeAiCoinAssetHidden: Boolean = false,
    val isMemberCardCustomizeEnabled: Boolean = false,
    val isMemberCardBackgroundReplaced: Boolean = false,
    val memberCardBackgroundUri: String? = null,
    val memberCardBackgroundBlurRadius: Int = 0,
    val memberCardBackgroundDimLightPercent: Int = 0,
    val memberCardBackgroundDimDarkPercent: Int = 0,
    val memberCardBackgroundScalePercent: Int = 100,
    val memberCardBackgroundRotationDegrees: Int = 0,
    val memberCardBackgroundMirror: Boolean = false,
    val memberCardBackgroundOffsetXPermille: Int = 0,
    val memberCardBackgroundOffsetYPermille: Int = 0,
    val isMemberCardSizeAdjusted: Boolean = false,
    val memberCardWidthDp: Int = 0,
    val memberCardHeightDp: Int = 0,
    val isMemberCardOperationHidden: Boolean = false,
    val isMemberCardBenefitHidden: Boolean = false,
    val isMemberCardFirstBenefitHidden: Boolean = false,
    val isMemberCardSecondBenefitHidden: Boolean = false,
    val isMemberCardThirdBenefitHidden: Boolean = false,
    val isMemberCardBenefitBarHidden: Boolean = false,
    val isMemberCardSvipLevelHidden: Boolean = false,
    val isMemberCardSvipStatusHidden: Boolean = false,
    val isMemberCardRenewButtonHidden: Boolean = false,
    val isIntlMemberCardSvipLevelHidden: Boolean = false,
    val isIntlMemberCardUpgradeButtonHidden: Boolean = false,
    val isMemberCardClickRemoved: Boolean = false,
    val isMemberCardBackgroundViewedOnClick: Boolean = false,
    val isFollowSystemNightModeEnabled: Boolean = false,
    val isAdaptiveStartupSplashEnabled: Boolean = false,
    val isDefaultStartupTabEnabled: Boolean = false,
    val defaultStartupTab: String? = null,
    val isDownloadOpenWithEnabled: Boolean = false,
    val isAutoDailySignInEnabled: Boolean = false,
    val isVideoSpeedUnlockEnabled: Boolean = false,
    val isVideoQualityUnlockEnabled: Boolean = false,
    val isVideoSoundEffectUnlockEnabled: Boolean = false,
    val isVideoSubtitleSizeEnabled: Boolean = false,
    val isVideoSubtitleColorEnabled: Boolean = false,
    val subtitleSizeTenths: Int = 0,
    val subtitleTextColor: Int = 0,

    // 性能优化
    val isPerformanceOptimizeEnabled: Boolean = false,
    val isIntlSplashStartupAccelerateEnabled: Boolean = false,
    val isGarbageCleanServiceRegisterDisabled: Boolean = false,
    val isDatapackSocketRegisterDisabled: Boolean = false,
    val isAigcBackgroundComponentDisabled: Boolean = false,
    val isDynamicPluginAutoDownloadDisabled: Boolean = false,
    val isOemPushServiceDisabled: Boolean = false,
    val isVideoAdPreloadDisabled: Boolean = false,
    val isAdSdkInitDisabled: Boolean = false,
    val isSwanPreloadDisabled: Boolean = false,
    val isThumbnailOperatorServiceDisabled: Boolean = false,
    val isIncentiveBusinessServiceDisabled: Boolean = false,
    val isMediaBrowserServiceAutostartDisabled: Boolean = false,
    val isIconResourceDownloadDisabled: Boolean = false,
    val isB2fGuidancePrefetchDisabled: Boolean = false,
    val isIntlOfflinePackageInitBlocked: Boolean = false,
    val isIntlFeedPreloadDelayed: Boolean = false,
    val isIntlTaskScoreRefreshDelayed: Boolean = false,
    val isIntlStoryDouyinInitBlocked: Boolean = false,
    val isIntlNonCoreDiffSocketDelayed: Boolean = false,
    val isIntlFloatViewStartupDelayed: Boolean = false,
    val isIntlAudioCircleStartupShowBlocked: Boolean = false,
    val isIntlAigcWidgetBackgroundBlocked: Boolean = false,
    val isIntlAlbumAiInitBlocked: Boolean = false,

    // 底栏定制
    val isBottomBarCustomEnabled: Boolean = false,
    val isFloatingBottomBarEnabled: Boolean = false,
    val floatingBarStyle: FloatingBarStyle = FloatingBarStyle.defaults,
    val isBottomBarTabFileHidden: Boolean = false,
    val isBottomBarTabShareHidden: Boolean = false,
    val isBottomBarTabVipHidden: Boolean = false,
    val isBottomBarTabAigcHidden: Boolean = false,
    val isBottomBarTabHomeHidden: Boolean = false,
    val isBottomBarTabMineHidden: Boolean = false,

    // 高级功能
    val areRestrictedFeaturesUnlocked: Boolean = false,
) {
    fun isDexKitTargetFeatureEnabled(featureKey: String?): Boolean {
        return when (featureKey) {
            null -> true
            FeatureKeys.KEY_BLOCK_SPLASH_INTERSTITIAL -> isSplashInterstitialBlockEnabled
            FeatureKeys.KEY_REMOVE_HOT_START_SPLASH -> isHotStartSplashRemoveEnabled
            FeatureKeys.KEY_ACCELERATE_INTL_SPLASH_STARTUP -> isIntlSplashStartupAccelerateEnabled
            FeatureKeys.KEY_BLOCK_UPDATE_DIALOG -> isUpdateDialogBlocked
            FeatureKeys.KEY_REPLACE_BOTTOM_AI -> isBottomAiReplaced
            FeatureKeys.KEY_HIDE_TAB_AIGC -> isBottomBarTabAigcHidden
            FeatureKeys.KEY_DISABLE_THUMBNAIL_OPERATOR_SERVICE -> isThumbnailOperatorServiceDisabled
            FeatureKeys.KEY_DISABLE_MEDIA_BROWSER_SERVICE_AUTOSTART -> isMediaBrowserServiceAutostartDisabled
            FeatureKeys.KEY_DISABLE_VIDEO_AD_PRELOAD -> isVideoAdPreloadDisabled
            FeatureKeys.KEY_DISABLE_SWAN_PRELOAD -> isSwanPreloadDisabled
            FeatureKeys.KEY_DISABLE_ICON_RESOURCE_DOWNLOAD -> isIconResourceDownloadDisabled
            FeatureKeys.KEY_AUTO_DAILY_SIGN_IN -> isAutoDailySignInEnabled
            FeatureKeys.KEY_UNLOCK_VIDEO_SPEED -> isVideoSpeedUnlockEnabled
            FeatureKeys.KEY_UNLOCK_VIDEO_QUALITY -> isVideoQualityUnlockEnabled
            FeatureKeys.KEY_DISABLE_DYNAMIC_PLUGIN_AUTO_DOWNLOAD -> isDynamicPluginAutoDownloadDisabled
            FeatureKeys.KEY_BLOCK_INTL_STORY_DOUYIN_INIT -> isIntlStoryDouyinInitBlocked
            FeatureKeys.KEY_DELAY_INTL_NON_CORE_DIFF_SOCKET -> isIntlNonCoreDiffSocketDelayed
            FeatureKeys.KEY_BLOCK_INTL_ALBUM_AI_INIT -> isIntlAlbumAiInitBlocked
            FeatureKeys.KEY_FOLLOW_SYSTEM_NIGHT_MODE -> isFollowSystemNightModeEnabled
            FeatureKeys.KEY_DOWNLOAD_OPEN_WITH -> isDownloadOpenWithEnabled
            FeatureKeys.KEY_HOME_RECENT_ITEM_LIMIT_ENABLED -> isHomeRecentItemLimitEnabled
            FeatureKeys.KEY_HOME_RECENT_ITEM_LIMIT ->
                isHomeRecentItemLimitEnabled && homeRecentItemLimit != 3
            else -> false
        }
    }

    fun enablesDexKitTargetComparedTo(previous: SettingsSnapshot): Boolean {
        return DEXKIT_TARGET_FEATURE_KEYS.any { featureKey ->
            !previous.isDexKitTargetFeatureEnabled(featureKey) &&
                isDexKitTargetFeatureEnabled(featureKey)
        }
    }

    companion object {
        val DEXKIT_TARGET_FEATURE_KEYS = setOf(
            FeatureKeys.KEY_BLOCK_SPLASH_INTERSTITIAL,
            FeatureKeys.KEY_REMOVE_HOT_START_SPLASH,
            FeatureKeys.KEY_ACCELERATE_INTL_SPLASH_STARTUP,
            FeatureKeys.KEY_BLOCK_UPDATE_DIALOG,
            FeatureKeys.KEY_REPLACE_BOTTOM_AI,
            FeatureKeys.KEY_HIDE_TAB_AIGC,
            FeatureKeys.KEY_DISABLE_THUMBNAIL_OPERATOR_SERVICE,
            FeatureKeys.KEY_DISABLE_MEDIA_BROWSER_SERVICE_AUTOSTART,
            FeatureKeys.KEY_DISABLE_VIDEO_AD_PRELOAD,
            FeatureKeys.KEY_DISABLE_SWAN_PRELOAD,
            FeatureKeys.KEY_DISABLE_ICON_RESOURCE_DOWNLOAD,
            FeatureKeys.KEY_AUTO_DAILY_SIGN_IN,
            FeatureKeys.KEY_UNLOCK_VIDEO_SPEED,
            FeatureKeys.KEY_UNLOCK_VIDEO_QUALITY,
            FeatureKeys.KEY_DISABLE_DYNAMIC_PLUGIN_AUTO_DOWNLOAD,
            FeatureKeys.KEY_BLOCK_INTL_STORY_DOUYIN_INIT,
            FeatureKeys.KEY_DELAY_INTL_NON_CORE_DIFF_SOCKET,
            FeatureKeys.KEY_BLOCK_INTL_ALBUM_AI_INIT,
            FeatureKeys.KEY_FOLLOW_SYSTEM_NIGHT_MODE,
            FeatureKeys.KEY_DOWNLOAD_OPEN_WITH,
            FeatureKeys.KEY_HOME_RECENT_ITEM_LIMIT_ENABLED,
            FeatureKeys.KEY_HOME_RECENT_ITEM_LIMIT,
        )
    }
}
