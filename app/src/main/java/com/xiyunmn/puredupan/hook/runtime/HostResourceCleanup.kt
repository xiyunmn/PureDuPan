package com.xiyunmn.puredupan.hook.runtime

import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.Home26CustomizeHook
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeCustomizeHook
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.floatingbar.FloatingBottomBarHook
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.folder.FolderSizeDisplay
import com.xiyunmn.puredupan.hook.feature.baidu.shared.video.subtitle.VideoSubtitleHook
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeSaveCardBindingResolver
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeSavedHistoryCache
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeSavedHistoryClient
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.membercard.MemberCardBackgroundViewer
import com.xiyunmn.puredupan.hook.feature.baidu.domestic.ui.membercard.DomesticMemberCardCustomizeHook
import com.xiyunmn.puredupan.hook.feature.baidu.intl.ui.membercard.IntlMemberCardCustomizeHook
import com.xiyunmn.puredupan.hook.host.HomeUiModeRuntime
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.DownloadOpenWithHook
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.aboutme.AboutMeBottomContentPositionHook
import com.xiyunmn.puredupan.hook.feature.baidu.shared.automation.AutoDailySignInScheduler
import com.xiyunmn.puredupan.hook.feature.baidu.shared.automation.DomesticAutoDailySignInHook
import com.xiyunmn.puredupan.hook.feature.baidu.intl.automation.IntlAutoDailySignInHook
import com.xiyunmn.puredupan.hook.feature.baidu.domestic.ad.DomesticSharePushGuideBlockHook
import com.xiyunmn.puredupan.hook.feature.baidu.domestic.ad.DomesticNotificationPromptBlockHook
import com.xiyunmn.puredupan.hook.feature.baidu.intl.performance.IntlHomeStableRestoreSignal
import com.xiyunmn.puredupan.hook.feature.baidu.intl.performance.IntlAlbumAiInitBlockHook
import com.xiyunmn.puredupan.hook.feature.baidu.intl.performance.IntlStoryDouyinInitBlockHook
import com.xiyunmn.puredupan.hook.feature.baidu.intl.performance.IntlOfflinePackageInitBlockHook
import com.xiyunmn.puredupan.hook.feature.baidu.intl.performance.IntlFeedPreloadDelayHook
import com.xiyunmn.puredupan.hook.feature.baidu.intl.performance.IntlTaskScoreRefreshDelayHook
import com.xiyunmn.puredupan.hook.feature.baidu.intl.performance.IntlFloatViewStartupDelayHook
import com.xiyunmn.puredupan.hook.feature.baidu.intl.performance.IntlNonCoreDiffSocketDelayHook

/** 在主线程、退役获准后释放本代拥有的宿主资源。 */
internal object HostResourceCleanup {
    fun exportState(): ArrayList<Array<Any?>> = arrayListOf<Array<Any?>>().apply {
        addAll(HomeCustomizeHook.exportState())
        addAll(Home26CustomizeHook.exportState())
        addAll(FloatingBottomBarHook.exportState())
        addAll(VideoSubtitleHook.exportState())
    }

    fun prepareState(targets: List<Array<Any?>>, cl: ClassLoader) {
        HomeCustomizeHook.prepareState(targets, cl)
    }

    fun restoreState(targets: List<Array<Any?>>, cl: ClassLoader) {
        HomeCustomizeHook.restoreState(targets, cl)
        Home26CustomizeHook.restoreState(targets, cl)
        FloatingBottomBarHook.restoreState(targets)
        VideoSubtitleHook.restoreState(targets)
    }

    fun disposeForReload(failures: HotReloadFailures) {
        failures.run("MarketingSearchTransferBlockHook") { com.xiyunmn.puredupan.hook.feature.baidu.shared.ad.MarketingSearchTransferBlockHook.disposeForReload() }
        failures.run("AutoDailySignInRuntime") { AutoDailySignInRuntime.disposeForReload() }
        failures.run("AutoDailySignInScheduler") { AutoDailySignInScheduler.disposeForReload() }
        failures.run("DomesticAutoDailySignInHook") { DomesticAutoDailySignInHook.disposeForReload() }
        failures.run("IntlAutoDailySignInHook") { IntlAutoDailySignInHook.disposeForReload() }
        failures.run("HomeSavedHistoryClient") { HomeSavedHistoryClient.disposeForReload(failures) }
        failures.run("HomeCustomizeHook") { HomeCustomizeHook.disposeForReload(failures) }
        failures.run("Home26CustomizeHook") { Home26CustomizeHook.disposeForReload(failures) }
        failures.run("HomeSaveCardBindingResolver") { HomeSaveCardBindingResolver.disposeForReload() }
        failures.run("FloatingBottomBarHook") { FloatingBottomBarHook.disposeForReload(failures) }
        failures.run("FolderSizeDisplay") { FolderSizeDisplay.disposeForReload() }
        failures.run("VideoSubtitleHook") { VideoSubtitleHook.disposeForReload(failures) }
        failures.run("HomeUiModeRuntime") { HomeUiModeRuntime.disposeForReload() }
        failures.run("HomeSavedHistoryCache") { HomeSavedHistoryCache.disposeForReload() }
        failures.run("DomesticMemberCardCustomizeHook") { DomesticMemberCardCustomizeHook.disposeForReload() }
        failures.run("IntlMemberCardCustomizeHook") { IntlMemberCardCustomizeHook.disposeForReload() }
        failures.run("MemberCardBackgroundViewer") { MemberCardBackgroundViewer.disposeForReload() }
        failures.run("DownloadOpenWithHook") { DownloadOpenWithHook.disposeForReload() }
        failures.run("AboutMeBottomContentPositionHook") { AboutMeBottomContentPositionHook.disposeForReload() }
        failures.run("DomesticSharePushGuideBlockHook") { DomesticSharePushGuideBlockHook.disposeForReload() }
        failures.run("DomesticNotificationPromptBlockHook") { DomesticNotificationPromptBlockHook.disposeForReload() }
        failures.run("IntlAlbumAiInitBlockHook") { IntlAlbumAiInitBlockHook.disposeForReload() }
        failures.run("IntlStoryDouyinInitBlockHook") { IntlStoryDouyinInitBlockHook.disposeForReload() }
        failures.run("IntlOfflinePackageInitBlockHook") { IntlOfflinePackageInitBlockHook.disposeForReload() }
        failures.run("IntlFeedPreloadDelayHook") { IntlFeedPreloadDelayHook.disposeForReload() }
        failures.run("IntlTaskScoreRefreshDelayHook") { IntlTaskScoreRefreshDelayHook.disposeForReload() }
        failures.run("IntlFloatViewStartupDelayHook") { IntlFloatViewStartupDelayHook.disposeForReload() }
        failures.run("IntlNonCoreDiffSocketDelayHook") { IntlNonCoreDiffSocketDelayHook.disposeForReload() }
        failures.run("IntlHomeStableRestoreSignal") { IntlHomeStableRestoreSignal.disposeForReload() }
    }
}
