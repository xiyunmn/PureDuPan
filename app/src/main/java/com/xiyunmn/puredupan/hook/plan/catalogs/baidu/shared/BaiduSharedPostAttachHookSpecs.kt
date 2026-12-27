package com.xiyunmn.puredupan.hook.plan.catalogs.baidu.shared

import com.xiyunmn.puredupan.hook.config.model.FeatureKeys
import com.xiyunmn.puredupan.hook.host.HostIds
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ad.TransferSvipCardGuideBlockHook
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ad.MarketingDialogBlockHook
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ad.MarketingGuidanceBlockHook
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ad.MarketingSearchTransferBlockHook
import com.xiyunmn.puredupan.hook.feature.baidu.shared.startup.SplashBypassCore
import com.xiyunmn.puredupan.hook.feature.baidu.shared.startup.AdaptiveStartupSplashHook
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.aboutme.AboutMeBannerHideHook
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.aboutme.AboutMeBottomContentPositionHook
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.aboutme.AboutMeCoinCenterBubbleHideHook
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.aboutme.AboutMeServiceAndSignDotHideHook
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.aboutme.AboutMeTextEntryHideHook
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.AlbumBackupBarBlockHook
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.BottomBarBadgeBlockHook
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.BottomBarStaticTabHideHook
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.floatingbar.FloatingBottomBarHook
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.DefaultStartupTabHook
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.DownloadOpenWithHook
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.FilePageCustomizeHook
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.FilePageRowsHook
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.folder.FolderSizeHook
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.Home26CustomizeHook
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeCustomizeHook
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.NewHomeFabRemoveHook
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.SettingsImagePickerResultHook
import com.xiyunmn.puredupan.hook.feature.baidu.shared.storage.StorageRedirectHook
import com.xiyunmn.puredupan.hook.feature.baidu.shared.video.BaiduVideoSoundEffectUnlockHook
import com.xiyunmn.puredupan.hook.feature.baidu.shared.video.subtitle.VideoSubtitleHook
import com.xiyunmn.puredupan.hook.plan.HookSpec

internal object BaiduSharedPostAttachHookSpecs {
    val preAd = listOf(
        HookSpec("AdaptiveStartupSplashHook", { context, settings, _ ->
            context.isMain && settings.isAdaptiveStartupSplashEnabled
        }, featureKey = FeatureKeys.KEY_ADAPTIVE_STARTUP_SPLASH) { cl -> AdaptiveStartupSplashHook.hook(cl) },
        HookSpec("MarketingDialogBlockHook", { context, settings, _ ->
            context.isMain && settings.blockedMarketingPopups.isNotEmpty()
        }, featureKey = FeatureKeys.KEY_POPUP_BLOCK) { cl -> MarketingDialogBlockHook.hook(cl) },
        HookSpec("MarketingGuidanceBlockHook", { context, settings, _ ->
            context.isMain && settings.blockedMarketingPopups.isNotEmpty()
        }, featureKey = FeatureKeys.KEY_POPUP_BLOCK) { cl -> MarketingGuidanceBlockHook.hook(cl) },
        HookSpec("MarketingSearchTransferBlockHook", { context, settings, _ ->
            context.isMain && settings.blockedMarketingPopups.isNotEmpty()
        }, featureKey = FeatureKeys.KEY_POPUP_BLOCK) { cl -> MarketingSearchTransferBlockHook.hook(cl) },
        HookSpec("SettingsImagePickerResultHook", { context, _, _ ->
            context.isMain
        }, featureKey = FeatureKeys.KEY_MEMBER_CARD_CUSTOMIZE) { cl -> SettingsImagePickerResultHook.hook(cl) },
        HookSpec("StorageRedirectHook", { context, settings, _ ->
            context.isMain &&
                (settings.isStorageRedirectEnabled || settings.isStorageRootGuardEnabled)
        }) { cl -> StorageRedirectHook.hook(cl) },
    )

    val splashBypass = listOf(
        HookSpec("SplashBypassCore", { context, settings, _ ->
            context.isMain && settings.isSplashInterstitialBlockEnabled
        }, featureKey = FeatureKeys.KEY_BLOCK_SPLASH_INTERSTITIAL) { cl -> SplashBypassCore.hook(cl) },
    )

    val middle = listOf(
        HookSpec("DefaultStartupTabHook", { context, _, _ ->
            context.isMain
        }, featureKey = FeatureKeys.KEY_DEFAULT_STARTUP_TAB_ENABLED) { cl -> DefaultStartupTabHook.hook(cl) },
        HookSpec("DownloadOpenWithHook", { context, settings, _ ->
            context.isMain && settings.isDownloadOpenWithEnabled
        }, featureKey = FeatureKeys.KEY_DOWNLOAD_OPEN_WITH) { cl -> DownloadOpenWithHook.hook(cl) },
        HookSpec("BottomBarStaticTabHideHook", { context, settings, _ ->
            fun enabled(featureKey: String, value: Boolean): Boolean {
                return context.isFeatureAvailable(featureKey) && value
            }
            val canUseStaticAigcHide =
                context.hostId == HostIds.BAIDU_CN || context.hostId == HostIds.BAIDU_SAMSUNG

            context.isMain &&
                settings.isBottomBarCustomEnabled &&
                (
                    enabled(FeatureKeys.KEY_HIDE_TAB_HOME, settings.isBottomBarTabHomeHidden) ||
                        enabled(FeatureKeys.KEY_HIDE_TAB_FILE, settings.isBottomBarTabFileHidden) ||
                        enabled(FeatureKeys.KEY_HIDE_TAB_SHARE, settings.isBottomBarTabShareHidden) ||
                        enabled(FeatureKeys.KEY_HIDE_TAB_VIP, settings.isBottomBarTabVipHidden) ||
                        enabled(FeatureKeys.KEY_HIDE_TAB_MINE, settings.isBottomBarTabMineHidden) ||
                        (
                            canUseStaticAigcHide &&
                                enabled(FeatureKeys.KEY_HIDE_TAB_AIGC, settings.isBottomBarTabAigcHidden)
                            )
                    )
        }, featureKey = FeatureKeys.KEY_CUSTOM_BOTTOM_BAR) { cl -> BottomBarStaticTabHideHook.hook(cl) },
        HookSpec("FloatingBottomBarHook", { context, settings, _ ->
            context.isMain && settings.isBottomBarCustomEnabled && settings.isFloatingBottomBarEnabled
        }, featureKey = FeatureKeys.KEY_FLOATING_BOTTOM_BAR) { cl -> FloatingBottomBarHook.hook(cl) },
        HookSpec("BottomBarBadgeBlockHook", { context, settings, _ ->
            context.isMain &&
                settings.isBottomBarCustomEnabled &&
                settings.isBottomBarBadgeBlocked
        }, featureKey = FeatureKeys.KEY_BLOCK_BOTTOM_BADGE) { cl -> BottomBarBadgeBlockHook.hook(cl) },
        HookSpec("HomeCustomizeHook", { context, settings, derived ->
            context.isMain &&
                !context.isHome26 &&
                settings.isHomeCustomizeEnabled &&
                derived.hasHomeCustomizeOption
        }, featureKey = FeatureKeys.KEY_HOME_CUSTOMIZE) { cl -> HomeCustomizeHook.hook(cl) },
        HookSpec("Home26CustomizeHook", { context, settings, derived ->
            context.isMain &&
                context.isHome26 &&
                settings.isHomeCustomizeEnabled &&
                derived.hasHomeCustomizeOption
        }, featureKey = FeatureKeys.KEY_HOME_CUSTOMIZE) { cl -> Home26CustomizeHook.hook(cl) },
        HookSpec("FilePageCustomizeHook", { context, settings, derived ->
            context.isMain &&
                settings.isFilePageCustomizeEnabled &&
                derived.hasFilePageCustomizeOption
        }, featureKey = FeatureKeys.KEY_FILE_PAGE_CUSTOMIZE) { cl -> FilePageCustomizeHook.hook(cl) },
        HookSpec("FolderSizeHook", { context, settings, _ ->
            context.isMain && settings.isFilePageCustomizeEnabled &&
                (settings.isFolderSizeShown || settings.isFolderFollowingFileSort)
        }, featureKey = FeatureKeys.KEY_FILE_PAGE_CUSTOMIZE) { cl -> FolderSizeHook.hook(cl) },
        HookSpec("FilePageRowsHook", { context, settings, _ ->
            context.isMain && settings.isFilePageCustomizeEnabled &&
                (settings.isFolderSizeShown || settings.isFolderFollowingFileSort || settings.isFilePageIconFixEnabled)
        }, featureKey = FeatureKeys.KEY_FILE_PAGE_CUSTOMIZE) { cl -> FilePageRowsHook.hook(cl) },
    )

    val myPage = listOf(
        HookSpec("AboutMeBottomContentPositionHook", { context, settings, _ ->
            context.isMain &&
                settings.isMyPageCustomizeEnabled &&
                (
                    settings.isMyPageContentAutoFollowMemberCardEnabled ||
                        settings.isMyPageContentManualOffsetEnabled
                    )
        }, featureKey = FeatureKeys.KEY_MY_PAGE_CUSTOMIZE) { cl ->
            AboutMeBottomContentPositionHook.hook(cl)
        },
        HookSpec("AboutMeCoinCenterBubbleHideHook", { context, settings, _ ->
            context.isMain &&
                settings.isMyPageCustomizeEnabled &&
                settings.isAboutMeCoinCenterBubbleHidden
        }, featureKey = FeatureKeys.KEY_HIDE_ABOUT_ME_COIN_CENTER_BUBBLE) { cl ->
            AboutMeCoinCenterBubbleHideHook.hook(cl)
        },
        HookSpec("AboutMeBannerHideHook", { context, settings, _ ->
            context.isMain &&
                settings.isMyPageCustomizeEnabled &&
                settings.isAboutMeBannerRemoved
        }, featureKey = FeatureKeys.KEY_REMOVE_ABOUT_ME_BANNER) { cl ->
            AboutMeBannerHideHook.hook(cl)
        },
        HookSpec("AboutMeServiceAndSignDotHideHook", { context, settings, _ ->
            context.isMain &&
                settings.isMyPageCustomizeEnabled &&
                (
                    settings.isMyServiceRemoved ||
                        settings.isAboutMeSignInDotHidden
                )
        }, featureKey = FeatureKeys.KEY_MY_PAGE_CUSTOMIZE) { cl ->
            AboutMeServiceAndSignDotHideHook.hook(cl)
        },
        HookSpec("AboutMeTextEntryHideHook", { context, settings, _ ->
            fun enabled(featureKey: String, value: Boolean): Boolean {
                return context.isFeatureAvailable(featureKey) && value
            }

            context.isMain &&
                settings.isMyPageCustomizeEnabled &&
                (
                    enabled(FeatureKeys.KEY_HIDE_ABOUT_ME_MANAGE_SPACE_TEXT, settings.isAboutMeManageSpaceTextHidden) ||
                        enabled(FeatureKeys.KEY_HIDE_ABOUT_ME_REWARD_TEXT, settings.isAboutMeRewardTextHidden) ||
                        enabled(FeatureKeys.KEY_HIDE_ABOUT_ME_ACCOUNT_EXIT_TEXT, settings.isAboutMeAccountExitTextHidden) ||
                        enabled(FeatureKeys.KEY_HIDE_ABOUT_ME_STAR_SKIN_TEXT, settings.isAboutMeStarSkinTextHidden)
                    )
        }, featureKey = FeatureKeys.KEY_MY_PAGE_CUSTOMIZE) { cl ->
            AboutMeTextEntryHideHook.hook(cl)
        },
    )

    val postMemberLead = listOf(
        // 国内系使用 AddUseCase 数据入口，国际版由独立渲染 Hook 处理。
        HookSpec("AlbumBackupBarBlockHook", { context, settings, _ ->
            context.isMain &&
                context.hostId != HostIds.BAIDU_INTL &&
                settings.isAlbumBackupBarBlocked
        }, featureKey = FeatureKeys.KEY_BLOCK_ALBUM_BACKUP_BAR) { cl -> AlbumBackupBarBlockHook.hook(cl) },
        HookSpec("NewHomeFabRemoveHook", { context, settings, _ ->
            context.isMain &&
                settings.isHomeFabRemoved
        }, featureKey = FeatureKeys.KEY_REMOVE_HOME_FAB) { cl -> NewHomeFabRemoveHook.hook(cl) },
        HookSpec("TransferSvipCardGuideBlockHook", { context, settings, _ ->
            context.isMain &&
                settings.isFilePageCustomizeEnabled &&
                settings.isTransferSvipCardBlocked
        }, featureKey = FeatureKeys.KEY_BLOCK_TRANSFER_SVIP_CARD) { cl ->
            TransferSvipCardGuideBlockHook.hook(cl)
        },
    )

    val postMemberTail = listOf(
        HookSpec("BaiduVideoSoundEffectUnlockHook", { context, settings, _ ->
            context.isMain && settings.isVideoSoundEffectUnlockEnabled
        }, featureKey = FeatureKeys.KEY_UNLOCK_VIDEO_SOUND_EFFECT) { cl ->
            BaiduVideoSoundEffectUnlockHook.hook(cl)
        },
        HookSpec("VideoSubtitleHook", { context, settings, _ ->
            context.isMain && (settings.isVideoSubtitleSizeEnabled || settings.isVideoSubtitleColorEnabled)
        }) { cl -> VideoSubtitleHook.hook(cl) },
    )

}
