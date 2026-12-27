package com.xiyunmn.puredupan.hook.config.runtime

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import com.xiyunmn.puredupan.hook.config.ConfigManager
import com.xiyunmn.puredupan.hook.config.SettingsSnapshot
import com.xiyunmn.puredupan.hook.config.StartupTabCache
import com.xiyunmn.puredupan.hook.config.model.StartupTab
import com.xiyunmn.puredupan.hook.config.model.FeatureKeys
import com.xiyunmn.puredupan.hook.config.model.MarketingPopup

internal object HookSettings {
    fun isMarketingPopupBlocked(option: MarketingPopup): Boolean =
        option in ConfigManager.snapshot().blockedMarketingPopups

    val isPopupBlockEnabled: Boolean
        get() = ConfigManager.isPopupBlockEnabled

    data class ContentPositionCache(
        val signature: String,
        val offsetPx: Int,
    )

    @Volatile private var contentPositionMemoryCache: ContentPositionCache? = null

    data class AboutMeOptions(
        val isMyPageCustomizeEnabled: Boolean,
        val isAboutMeBannerRemoved: Boolean,
        val isMyServiceRemoved: Boolean,
        val isAboutMeCoinCenterBubbleHidden: Boolean,
        val isAboutMeSignInDotHidden: Boolean,
        val isAboutMeAiCoinAssetHidden: Boolean,
        val isAboutMeManageSpaceTextHidden: Boolean,
        val isAboutMeRewardTextHidden: Boolean,
        val isAboutMeAccountExitTextHidden: Boolean,
        val isAboutMeStarSkinTextHidden: Boolean,
    )

    fun initialize(context: Context) {
        ConfigManager.init(context)
    }

    fun refreshFeatureAvailability(context: Context) {
        ConfigManager.applyFeatureAvailability(
            context = context,
            featureStatusMap = ConfigHostRuntime.featureStatusMapFor(context),
            refreshRuntime = true,
        )
    }

    fun appContext(): Context? = ConfigManager.getAppContext()

    fun settingsSnapshot(): SettingsSnapshot {
        return ConfigManager.snapshot()
    }

    fun aboutMeOptions(): AboutMeOptions {
        val snapshot = ConfigManager.snapshot()
        return AboutMeOptions(
            isMyPageCustomizeEnabled = snapshot.isMyPageCustomizeEnabled,
            isAboutMeBannerRemoved = snapshot.isAboutMeBannerRemoved,
            isMyServiceRemoved = snapshot.isMyServiceRemoved,
            isAboutMeCoinCenterBubbleHidden = snapshot.isAboutMeCoinCenterBubbleHidden,
            isAboutMeSignInDotHidden = snapshot.isAboutMeSignInDotHidden,
            isAboutMeAiCoinAssetHidden = snapshot.isAboutMeAiCoinAssetHidden,
            isAboutMeManageSpaceTextHidden = snapshot.isAboutMeManageSpaceTextHidden,
            isAboutMeRewardTextHidden = snapshot.isAboutMeRewardTextHidden,
            isAboutMeAccountExitTextHidden = snapshot.isAboutMeAccountExitTextHidden,
            isAboutMeStarSkinTextHidden = snapshot.isAboutMeStarSkinTextHidden,
        )
    }

    fun memberCardSnapshot(): SettingsSnapshot {
        return ConfigManager.snapshot()
    }

    fun getModuleStatePrefs(context: Context): SharedPreferences {
        return ConfigManager.getModuleStatePrefs(context)
    }

    fun cacheStartupTabs(context: Context, tabs: List<StartupTab>) {
        StartupTabCache.write(context, ConfigManager.getModuleStatePrefs(context), tabs)
    }

    fun hasRecordedMemberCardDefaultSize(context: Context): Boolean {
        val prefs = ConfigManager.getModuleStatePrefs(context)
        return prefs.getInt(ConfigManager.KEY_MEMBER_CARD_DEFAULT_WIDTH_PX, 0) > 0 &&
            prefs.getInt(ConfigManager.KEY_MEMBER_CARD_DEFAULT_HEIGHT_PX, 0) > 0 &&
            prefs.getString(ConfigManager.KEY_MEMBER_CARD_DEFAULT_SIZE_SIGNATURE, null) ==
            memberCardDefaultSizeSignature(context)
    }

    fun recordMemberCardDefaultSize(context: Context, width: Int, height: Int) {
        ConfigManager.getModuleStatePrefs(context)
            .edit()
            .putInt(ConfigManager.KEY_MEMBER_CARD_DEFAULT_WIDTH_PX, width)
            .putInt(ConfigManager.KEY_MEMBER_CARD_DEFAULT_HEIGHT_PX, height)
            .putString(
                ConfigManager.KEY_MEMBER_CARD_DEFAULT_SIZE_SIGNATURE,
                memberCardDefaultSizeSignature(context),
            )
            .apply()
    }

    fun recordedMemberCardDefaultHeightPx(context: Context): Int {
        return ConfigManager.getModuleStatePrefs(context)
            .getInt(ConfigManager.KEY_MEMBER_CARD_DEFAULT_HEIGHT_PX, 0)
            .coerceAtLeast(0)
    }

    private fun memberCardDefaultSizeSignature(context: Context): String {
        val metrics = context.resources.displayMetrics
        val hostVersionCode = runCatching {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                info.versionCode.toLong()
            }
        }.getOrDefault(0L)
        return listOf(
            context.packageName,
            hostVersionCode,
            metrics.density.toBits(),
            metrics.widthPixels,
        ).joinToString(":")
    }

    fun contentPositionCache(context: Context, signature: String): ContentPositionCache? {
        contentPositionMemoryCache?.takeIf { it.signature == signature }?.let { return it }
        val prefs = ConfigManager.getModuleStatePrefs(context)
        if (prefs.getString(ConfigManager.KEY_MY_PAGE_CONTENT_POSITION_CACHE_SIGNATURE, null) != signature) {
            return null
        }
        if (!prefs.contains(ConfigManager.KEY_MY_PAGE_CONTENT_POSITION_CACHE_OFFSET_PX)) return null
        return ContentPositionCache(
            signature = signature,
            offsetPx = prefs.getInt(ConfigManager.KEY_MY_PAGE_CONTENT_POSITION_CACHE_OFFSET_PX, 0),
        ).also { contentPositionMemoryCache = it }
    }

    fun clearContentPositionMemoryCache() {
        contentPositionMemoryCache = null
    }

    fun recordContentPositionCache(context: Context, cache: ContentPositionCache) {
        contentPositionMemoryCache = cache
        ConfigManager.getModuleStatePrefs(context)
            .edit()
            .putString(ConfigManager.KEY_MY_PAGE_CONTENT_POSITION_CACHE_SIGNATURE, cache.signature)
            .putInt(ConfigManager.KEY_MY_PAGE_CONTENT_POSITION_CACHE_OFFSET_PX, cache.offsetPx)
            .apply()
    }

    val isDexKitSupported: Boolean
        get() = ConfigManager.isDexKitSupported

    val isSplashInterstitialBlockEnabled: Boolean
        get() = ConfigManager.isSplashInterstitialBlockEnabled

    val isHotStartSplashRemoveEnabled: Boolean
        get() = ConfigManager.isHotStartSplashRemoveEnabled

    val isInAppDialogBlocked: Boolean
        get() = ConfigManager.isInAppDialogBlocked

    val isUpdateDialogBlocked: Boolean
        get() = ConfigManager.isUpdateDialogBlocked

    val isFullScreenBackupBlocked: Boolean
        get() = ConfigManager.isFullScreenBackupBlocked

    val isSharePushGuideBlocked: Boolean
        get() = ConfigManager.isSharePushGuideBlocked

    val isShareGroupFeatureGuideBlocked: Boolean
        get() = ConfigManager.isShareGroupFeatureGuideBlocked

    val isAppStoreReviewBlocked: Boolean
        get() = ConfigManager.isAppStoreReviewBlocked

    val isNonWifiDownloadDialogBlocked: Boolean
        get() = ConfigManager.isNonWifiDownloadDialogBlocked

    val isNotificationPromptBlocked: Boolean
        get() = ConfigManager.isNotificationPromptBlocked

    val isIntlSplashStartupAccelerateEnabled: Boolean
        get() = ConfigManager.isIntlSplashStartupAccelerateEnabled

    val isBottomAiReplaced: Boolean
        get() = ConfigManager.isBottomAiReplaced

    val isTransferSvipCardBlocked: Boolean
        get() = ConfigManager.isTransferSvipCardBlocked

    val isMyPageCustomizeEnabled: Boolean
        get() = ConfigManager.isMyPageCustomizeEnabled

    val isGameCenterRemoved: Boolean
        get() = ConfigManager.isGameCenterRemoved

    val isHomeFabRemoved: Boolean
        get() = ConfigManager.isHomeFabRemoved

    val isRenewButtonHidden: Boolean
        get() = ConfigManager.isRenewButtonHidden

    val isBottomBarBadgeBlocked: Boolean
        get() = ConfigManager.isBottomBarBadgeBlocked

    val isAlbumBackupBarBlocked: Boolean
        get() = ConfigManager.isAlbumBackupBarBlocked


    val isFollowSystemNightModeEnabled: Boolean
        get() = ConfigManager.isFollowSystemNightModeEnabled

    val isAutoDailySignInEnabled: Boolean
        get() = ConfigManager.isAutoDailySignInEnabled

    val isVideoSpeedUnlockEnabled: Boolean
        get() = ConfigManager.isVideoSpeedUnlockEnabled

    val isVideoQualityUnlockEnabled: Boolean
        get() = ConfigManager.isVideoQualityUnlockEnabled

    val isVideoSoundEffectUnlockEnabled: Boolean
        get() = ConfigManager.isVideoSoundEffectUnlockEnabled

    /** 只在拖动结束、确认颜色或选用宿主预设时保存。零值表示交回宿主。 */
    fun saveSubtitleStyle(context: Context, sizeTenths: Int? = null, color: Int? = null) {
        val editor = ConfigManager.getPrefs(context).edit()
        fun update(key: String, value: Int) {
            if (value == 0) editor.remove(key) else editor.putInt(key, value)
        }
        sizeTenths?.let { update(FeatureKeys.KEY_VIDEO_SUBTITLE_SIZE_TENTHS, it) }
        color?.let { update(FeatureKeys.KEY_VIDEO_SUBTITLE_TEXT_COLOR, it) }
        editor.apply()
    }

    val isBottomBarCustomEnabled: Boolean
        get() = ConfigManager.isBottomBarCustomEnabled

    val isBottomBarTabFileHidden: Boolean
        get() = ConfigManager.isBottomBarTabFileHidden

    val isBottomBarTabShareHidden: Boolean
        get() = ConfigManager.isBottomBarTabShareHidden

    val isBottomBarTabVipHidden: Boolean
        get() = ConfigManager.isBottomBarTabVipHidden

    val isBottomBarTabAigcHidden: Boolean
        get() = ConfigManager.isBottomBarTabAigcHidden

    val isBottomBarTabHomeHidden: Boolean
        get() = ConfigManager.isBottomBarTabHomeHidden

    val isBottomBarTabMineHidden: Boolean
        get() = ConfigManager.isBottomBarTabMineHidden

    val isHomeCustomizeEnabled: Boolean
        get() = ConfigManager.isHomeCustomizeEnabled

    val isFilePageCustomizeEnabled: Boolean
        get() = ConfigManager.isFilePageCustomizeEnabled

    val isFolderSizeShown: Boolean
        get() = ConfigManager.isFolderSizeShown

    val isFolderFollowingFileSort: Boolean
        get() = ConfigManager.isFolderFollowingFileSort

    val isFilePageIconFixEnabled: Boolean
        get() = ConfigManager.isFilePageIconFixEnabled

    val isFilePageBottomSafetyTipHidden: Boolean
        get() = ConfigManager.isFilePageBottomSafetyTipHidden

    val isDownloadPageCustomizeEnabled: Boolean
        get() = ConfigManager.isDownloadPageCustomizeEnabled

    val isDownloadPageGameGuideHidden: Boolean
        get() = ConfigManager.isDownloadPageGameGuideHidden

    val isDownloadPagePromotionAdHidden: Boolean
        get() = ConfigManager.isDownloadPagePromotionAdHidden

    val isDownloadPageMemberPromotionHidden: Boolean
        get() = ConfigManager.isDownloadPageMemberPromotionHidden

    val isSearchPageCustomizeEnabled: Boolean
        get() = ConfigManager.isSearchPageCustomizeEnabled

    val isSearchPageAiEntryHidden: Boolean
        get() = ConfigManager.isSearchPageAiEntryHidden

    val isSearchPagePlaceholderHidden: Boolean
        get() = ConfigManager.isSearchPagePlaceholderHidden

    val isSearchPageHistoryHidden: Boolean
        get() = ConfigManager.isSearchPageHistoryHidden

    val isSearchPageRecommendHidden: Boolean
        get() = ConfigManager.isSearchPageRecommendHidden

    val isIntlSearchPageSvipBannerHidden: Boolean
        get() = ConfigManager.isIntlSearchPageSvipBannerHidden

    val isSearchPageVoiceSearchHidden: Boolean
        get() = ConfigManager.isSearchPageVoiceSearchHidden

    val isStorageRedirectEnabled: Boolean
        get() = ConfigManager.isStorageRedirectEnabled

    val isStorageDownloadRedirectEnabled: Boolean
        get() = ConfigManager.isStorageDownloadRedirectEnabled

    val storageDownloadTreeUri: String?
        get() = ConfigManager.storageDownloadTreeUri

    val isStorageRemoveOuterPathEnabled: Boolean
        get() = ConfigManager.isStorageRemoveOuterPathEnabled

    val isStorageRootGuardEnabled: Boolean
        get() = ConfigManager.isStorageRootGuardEnabled

    val isStorageWechatBackupRedirectEnabled: Boolean
        get() = ConfigManager.isStorageWechatBackupRedirectEnabled

    val isStorageReaderSdkRedirectEnabled: Boolean
        get() = ConfigManager.isStorageReaderSdkRedirectEnabled

    val isHomeTopPromotionHidden: Boolean
        get() = ConfigManager.isHomeTopPromotionHidden

    val isHomeSearchPlaceholderHidden: Boolean
        get() = ConfigManager.isHomeSearchPlaceholderHidden

    val isHomeSearchAigcIconHidden: Boolean
        get() = ConfigManager.isHomeSearchAigcIconHidden

    val isHomeToolbarHidden: Boolean
        get() = ConfigManager.isHomeToolbarHidden

    val isHomeTopBarLockEnabled: Boolean
        get() = ConfigManager.isHomeTopBarLockEnabled

    val homeTopBarLockMode: String
        get() = ConfigManager.homeTopBarLockMode

    val isHomeTopBarLockedCompact: Boolean
        get() = isHomeTopBarLockEnabled && homeTopBarLockMode == ConfigManager.HOME_TOP_BAR_LOCK_MODE_COMPACT

    val isHomeTopBarLockedExpanded: Boolean
        get() = isHomeTopBarLockEnabled && homeTopBarLockMode == ConfigManager.HOME_TOP_BAR_LOCK_MODE_EXPANDED

    val isHomeRecommendSectionHidden: Boolean
        get() = ConfigManager.isHomeRecommendSectionHidden

    val isHomeMemoriesSectionHidden: Boolean
        get() = ConfigManager.isHomeMemoriesSectionHidden

    val isHomeSaveSectionHidden: Boolean
        get() = ConfigManager.isHomeSaveSectionHidden

    val isHomeRecentSectionHidden: Boolean
        get() = ConfigManager.isHomeRecentSectionHidden

    val isHomeRecentSaveCardHidden: Boolean
        get() = ConfigManager.isHomeRecentSaveCardHidden

    val isHomeInspirationSectionHidden: Boolean
        get() = ConfigManager.isHomeInspirationSectionHidden

    val isHomePullUpKukuaiDisabled: Boolean
        get() = ConfigManager.isHomePullUpKukuaiDisabled

    val isHomePullDownRefreshDisabled: Boolean
        get() = ConfigManager.isHomePullDownRefreshDisabled

    val isHomeRecentItemLimitEnabled: Boolean
        get() = ConfigManager.isHomeRecentItemLimitEnabled

    val homeRecentItemLimit: Int
        get() = ConfigManager.homeRecentItemLimit

    val isHomeSaveVerticalLayoutEnabled: Boolean
        get() = ConfigManager.isHomeSaveVerticalLayoutEnabled

    val isHomeSaveItemLimitEnabled: Boolean
        get() = ConfigManager.isHomeSaveItemLimitEnabled

    val homeSaveItemLimit: Int
        get() = ConfigManager.homeSaveItemLimit

    val isHomeLinkItemLimitEnabled: Boolean
        get() = ConfigManager.isHomeLinkItemLimitEnabled

    val homeLinkItemLimit: Int
        get() = ConfigManager.homeLinkItemLimit

    val isPerformanceOptimizeEnabled: Boolean
        get() = ConfigManager.isPerformanceOptimizeEnabled

    val isGarbageCleanServiceRegisterDisabled: Boolean
        get() = ConfigManager.isGarbageCleanServiceRegisterDisabled

    val isDatapackSocketRegisterDisabled: Boolean
        get() = ConfigManager.isDatapackSocketRegisterDisabled

    val isAigcBackgroundComponentDisabled: Boolean
        get() = ConfigManager.isAigcBackgroundComponentDisabled

    val isDynamicPluginAutoDownloadDisabled: Boolean
        get() = ConfigManager.isDynamicPluginAutoDownloadDisabled

    val isOemPushServiceDisabled: Boolean
        get() = ConfigManager.isOemPushServiceDisabled

    val isVideoAdPreloadDisabled: Boolean
        get() = ConfigManager.isVideoAdPreloadDisabled

    val isAdSdkInitDisabled: Boolean
        get() = ConfigManager.isAdSdkInitDisabled

    val isSwanPreloadDisabled: Boolean
        get() = ConfigManager.isSwanPreloadDisabled

    val isThumbnailOperatorServiceDisabled: Boolean
        get() = ConfigManager.isThumbnailOperatorServiceDisabled

    val isIncentiveBusinessServiceDisabled: Boolean
        get() = ConfigManager.isIncentiveBusinessServiceDisabled

    val isMediaBrowserServiceAutostartDisabled: Boolean
        get() = ConfigManager.isMediaBrowserServiceAutostartDisabled

    val isIconResourceDownloadDisabled: Boolean
        get() = ConfigManager.isIconResourceDownloadDisabled

    val isB2fGuidancePrefetchDisabled: Boolean
        get() = ConfigManager.isB2fGuidancePrefetchDisabled

    val isIntlOfflinePackageInitBlocked: Boolean
        get() = ConfigManager.isIntlOfflinePackageInitBlocked

    val isIntlFeedPreloadDelayed: Boolean
        get() = ConfigManager.isIntlFeedPreloadDelayed

    val isIntlTaskScoreRefreshDelayed: Boolean
        get() = ConfigManager.isIntlTaskScoreRefreshDelayed

    val isIntlStoryDouyinInitBlocked: Boolean
        get() = ConfigManager.isIntlStoryDouyinInitBlocked

    val isIntlNonCoreDiffSocketDelayed: Boolean
        get() = ConfigManager.isIntlNonCoreDiffSocketDelayed

    val isIntlFloatViewStartupDelayed: Boolean
        get() = ConfigManager.isIntlFloatViewStartupDelayed

    val isIntlAudioCircleStartupShowBlocked: Boolean
        get() = ConfigManager.isIntlAudioCircleStartupShowBlocked

    val isIntlAigcWidgetBackgroundBlocked: Boolean
        get() = ConfigManager.isIntlAigcWidgetBackgroundBlocked

    val isIntlAlbumAiInitBlocked: Boolean
        get() = ConfigManager.isIntlAlbumAiInitBlocked
}
