package com.xiyunmn.puredupan.hook.dexkit.baidu.intl

import com.xiyunmn.puredupan.hook.config.SettingsSnapshot
import com.xiyunmn.puredupan.hook.config.model.FeatureKeys
import com.xiyunmn.puredupan.hook.dexkit.DexKitHostContext
import com.xiyunmn.puredupan.hook.dexkit.DexKitTargetDescriptor
import com.xiyunmn.puredupan.hook.dexkit.DexKitTargetRegistry
import com.xiyunmn.puredupan.hook.dexkit.DexKitWarmUpTask
import com.xiyunmn.puredupan.hook.feature.baidu.intl.automation.IntlCookieByBdussDexKitResolver
import com.xiyunmn.puredupan.hook.feature.baidu.intl.performance.IntlAlbumAiInitBlockHook
import com.xiyunmn.puredupan.hook.feature.baidu.intl.performance.IntlNonCoreDiffSocketDelayHook
import com.xiyunmn.puredupan.hook.feature.baidu.intl.performance.IntlOfflinePackageClientDexKitResolver
import com.xiyunmn.puredupan.hook.feature.baidu.intl.performance.IntlStoryDouyinInitBlockHook
import com.xiyunmn.puredupan.hook.feature.baidu.intl.startup.hotstart.IntlHotStartSplashDexKitResolver
import com.xiyunmn.puredupan.hook.feature.baidu.intl.startup.IntlColdStartSplashDexKitResolver
import com.xiyunmn.puredupan.hook.feature.baidu.intl.ui.IntlAlbumBackupBarFactoryDexKitResolver
import com.xiyunmn.puredupan.hook.feature.baidu.intl.ui.membercard.IntlAboutMeTopFragmentDexKitResolver
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeRecentItemLimitDexKitResolver
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.DownloadOpenWithBindingsResolver
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.folder.FolderSizeIndexResolver
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.aboutme.AboutMeMiddleViewHolderDexKitResolver
import com.xiyunmn.puredupan.hook.feature.baidu.shared.video.BaiduVideoQualityUnlockDexKitResolver
import com.xiyunmn.puredupan.hook.feature.baidu.shared.video.BaiduVideoSpeedUnlockDexKitResolver

import com.xiyunmn.puredupan.hook.host.runtime.baidu.IntlDeviceFingerprintDexKitResolver
import com.xiyunmn.puredupan.hook.feature.baidu.shared.storage.IntlStorageBindingsResolver

internal object BaiduIntlDexKitTargetRegistry : DexKitTargetRegistry {
    override val descriptors = listOf(
        DexKitTargetDescriptor(
            id = FolderSizeIndexResolver.CACHE_ID,
            target = "cloud file index sync status",
            feature = "文件夹大小与排序",
            featureKey = FeatureKeys.KEY_FILE_PAGE_CUSTOMIZE,
        ),
        DexKitTargetDescriptor(
            id = IntlDeviceFingerprintDexKitResolver.CACHE_ID,
            target = "intl OAID fields and personal config bindings",
            feature = "设备指纹",
            featureKey = FeatureKeys.KEY_SHOW_DEVICE_FINGERPRINT,
        ),
        DexKitTargetDescriptor(
            id = IntlStorageBindingsResolver.CACHE_ID,
            target = "intl storage download and path bindings",
            feature = "下载存储重定向",
            featureKey = FeatureKeys.KEY_STORAGE_DOWNLOAD_REDIRECT_ENABLED,
        ),
        DexKitTargetDescriptor(
            id = DownloadOpenWithBindingsResolver.CACHE_ID,
            target = "current download page edit model bindings",
            feature = "下载页用其它应用打开",
            featureKey = FeatureKeys.KEY_DOWNLOAD_OPEN_WITH,
        ),
        DexKitTargetDescriptor(
            id = IntlColdStartSplashDexKitResolver.CACHE_ID,
            target = "intl Navigate cold splash decision",
            featureKey = FeatureKeys.KEY_ACCELERATE_INTL_SPLASH_STARTUP,
            feature = "加速开屏启动",
        ),
        DexKitTargetDescriptor(
            id = IntlHotStartSplashDexKitResolver.CACHE_ID,
            target = "intl hot-start splash resolver",
            featureKey = FeatureKeys.KEY_REMOVE_HOT_START_SPLASH,
            feature = "移除切屏加载",
        ),
        DexKitTargetDescriptor(
            id = IntlStoryDouyinInitBlockHook.STORY_INIT_CACHE_ID,
            target = "intl story init method",
            featureKey = FeatureKeys.KEY_BLOCK_INTL_STORY_DOUYIN_INIT,
            feature = "阻止 Story/DouYin 初始化",
        ),
        DexKitTargetDescriptor(
            id = IntlNonCoreDiffSocketDelayHook.SOCKET_REGISTER_CACHE_ID,
            target = "intl diff socket register method",
            featureKey = FeatureKeys.KEY_DELAY_INTL_NON_CORE_DIFF_SOCKET,
            feature = "延后非核心 diff socket 注册",
        ),
        DexKitTargetDescriptor(
            id = IntlAlbumAiInitBlockHook.DIRECT_ALBUM_AI_INIT_CACHE_ID,
            target = "intl album init method",
            featureKey = FeatureKeys.KEY_BLOCK_INTL_ALBUM_AI_INIT,
            feature = "阻止相册 AI 初始化",
        ),
        DexKitTargetDescriptor(
            id = IntlOfflinePackageClientDexKitResolver.CACHE_ID,
            target = "intl offline package WebView client constructors",
            featureKey = FeatureKeys.KEY_BLOCK_INTL_OFFLINE_PACKAGE_INIT,
            feature = "延后 H5 离线包初始化",
        ),
        DexKitTargetDescriptor(
            id = IntlCookieByBdussDexKitResolver.CACHE_ID,
            target = "intl cookie by BDUSS method",
            featureKey = FeatureKeys.KEY_AUTO_DAILY_SIGN_IN,
            feature = "自动签到",
        ),
        DexKitTargetDescriptor(
            id = IntlAlbumBackupBarFactoryDexKitResolver.CACHE_ID,
            target = "intl album backup bar floating factory render method",
            featureKey = FeatureKeys.KEY_BLOCK_ALBUM_BACKUP_BAR,
            feature = "屏蔽相册备份栏",
        ),
        DexKitTargetDescriptor(
            id = IntlAboutMeTopFragmentDexKitResolver.CACHE_ID,
            target = "intl about me top fragment member card setCardUi",
            featureKey = FeatureKeys.KEY_MEMBER_CARD_CUSTOMIZE,
            feature = "会员卡定制",
        ),
        DexKitTargetDescriptor(
            id = AboutMeMiddleViewHolderDexKitResolver.CACHE_ID,
            target = "intl about me middle row bind method",
            featureKey = FeatureKeys.KEY_MY_PAGE_CUSTOMIZE,
            feature = "我的页定制",
        ),
        DexKitTargetDescriptor(
            id = BaiduVideoSpeedUnlockDexKitResolver.ONLINE_ENABLE_CACHE_ID,
            target = "intl video speed online enable method",
            featureKey = FeatureKeys.KEY_UNLOCK_VIDEO_SPEED,
            feature = "解锁视频倍速",
        ),
        DexKitTargetDescriptor(
            id = BaiduVideoSpeedUnlockDexKitResolver.HAS_PRIVILEGE_CACHE_ID,
            target = "intl video speed privilege method",
            featureKey = FeatureKeys.KEY_UNLOCK_VIDEO_SPEED,
            feature = "解锁视频倍速",
        ),
        DexKitTargetDescriptor(
            id = BaiduVideoSpeedUnlockDexKitResolver.VIDEO_PRIVILEGE_ONLINE_CACHE_ID,
            target = "intl video privilege online speed enable method",
            featureKey = FeatureKeys.KEY_UNLOCK_VIDEO_SPEED,
            feature = "解锁视频倍速",
        ),
        DexKitTargetDescriptor(
            id = BaiduVideoSpeedUnlockDexKitResolver.VIDEO_PRIVILEGE_PANEL_CACHE_ID,
            target = "intl video privilege panel speed enable method",
            featureKey = FeatureKeys.KEY_UNLOCK_VIDEO_SPEED,
            feature = "解锁视频倍速",
        ),
        DexKitTargetDescriptor(
            id = BaiduVideoQualityUnlockDexKitResolver.VIDEO_PRIVILEGE_OWNER_CACHE_ID,
            target = "intl video quality privilege owner class",
            featureKey = FeatureKeys.KEY_UNLOCK_VIDEO_QUALITY,
            feature = "解锁视频画质",
        ),
        DexKitTargetDescriptor(
            id = BaiduVideoQualityUnlockDexKitResolver.VIDEO_PRIVILEGE_QUALITY_METHODS_CACHE_ID,
            target = "intl video quality privilege methods",
            featureKey = FeatureKeys.KEY_UNLOCK_VIDEO_QUALITY,
            feature = "解锁视频画质",
        ),
    ) + listOf(
        DexKitTargetDescriptor(
            id = HomeRecentItemLimitDexKitResolver.STATUS_CACHE_ID,
            target = "home recent item limit method group",
            featureKey = FeatureKeys.KEY_HOME_RECENT_ITEM_LIMIT,
            feature = "首页最近栏数量",
        ),
    )

    override fun buildTasks(
        host: DexKitHostContext,
        settings: SettingsSnapshot,
        classLoader: ClassLoader,
    ): List<DexKitWarmUpTask> {
        val tasks = mutableListOf<DexKitWarmUpTask>()
        fun available(featureKey: String): Boolean = host.isFeatureAvailable(featureKey)

        if (available(FeatureKeys.KEY_FILE_PAGE_CUSTOMIZE)) {
            tasks += DexKitWarmUpTask(FolderSizeIndexResolver.CACHE_ID, FolderSizeIndexResolver.cacheIds) {
                FolderSizeIndexResolver.resolve(classLoader) != null
            }
        }
        if (available(FeatureKeys.KEY_SHOW_DEVICE_FINGERPRINT)) {
            tasks += DexKitWarmUpTask(IntlDeviceFingerprintDexKitResolver.CACHE_ID) {
                IntlDeviceFingerprintDexKitResolver.resolve(classLoader) != null
            }
        }

        if (available(FeatureKeys.KEY_STORAGE_DOWNLOAD_REDIRECT_ENABLED) &&
            settings.isStorageRedirectEnabled && settings.isStorageDownloadRedirectEnabled
        ) {
            tasks += DexKitWarmUpTask(IntlStorageBindingsResolver.CACHE_ID, IntlStorageBindingsResolver.cacheIds) {
                IntlStorageBindingsResolver.resolve(classLoader).complete
            }
        }

        if (available(FeatureKeys.KEY_DOWNLOAD_OPEN_WITH)) {
            tasks += DexKitWarmUpTask(DownloadOpenWithBindingsResolver.CACHE_ID, DownloadOpenWithBindingsResolver.cacheIds) {
                DownloadOpenWithBindingsResolver.resolve(classLoader) != null
            }
        }

        if (available(FeatureKeys.KEY_ACCELERATE_INTL_SPLASH_STARTUP)) {
            tasks += DexKitWarmUpTask(IntlColdStartSplashDexKitResolver.CACHE_ID) {
                IntlColdStartSplashDexKitResolver.resolve(classLoader) != null
            }
        }
        if (available(FeatureKeys.KEY_REMOVE_HOT_START_SPLASH)) {
            tasks += DexKitWarmUpTask(IntlHotStartSplashDexKitResolver.CACHE_ID) {
                IntlHotStartSplashDexKitResolver.resolve(classLoader) != null
            }
        }
        if (available(FeatureKeys.KEY_BLOCK_INTL_STORY_DOUYIN_INIT)) {
            tasks += DexKitWarmUpTask(IntlStoryDouyinInitBlockHook.STORY_INIT_CACHE_ID) {
                IntlStoryDouyinInitBlockHook.warmUpDexKitCache(classLoader)
            }
        }
        if (available(FeatureKeys.KEY_DELAY_INTL_NON_CORE_DIFF_SOCKET)) {
            tasks += DexKitWarmUpTask(IntlNonCoreDiffSocketDelayHook.SOCKET_REGISTER_CACHE_ID) {
                IntlNonCoreDiffSocketDelayHook.warmUpDexKitCache(classLoader)
            }
        }
        if (available(FeatureKeys.KEY_BLOCK_INTL_ALBUM_AI_INIT)) {
            tasks += DexKitWarmUpTask(IntlAlbumAiInitBlockHook.DIRECT_ALBUM_AI_INIT_CACHE_ID) {
                IntlAlbumAiInitBlockHook.warmUpDexKitCache(classLoader)
            }
        }
        if (available(FeatureKeys.KEY_BLOCK_INTL_OFFLINE_PACKAGE_INIT) &&
            settings.isPerformanceOptimizeEnabled && settings.isIntlOfflinePackageInitBlocked
        ) {
            tasks += DexKitWarmUpTask(IntlOfflinePackageClientDexKitResolver.CACHE_ID) {
                IntlOfflinePackageClientDexKitResolver.resolve(classLoader) != null
            }
        }
        if (available(FeatureKeys.KEY_AUTO_DAILY_SIGN_IN)) {
            tasks += DexKitWarmUpTask(IntlCookieByBdussDexKitResolver.CACHE_ID) {
                IntlCookieByBdussDexKitResolver.warmUpDexKitCache(classLoader)
            }
        }
        if (available(FeatureKeys.KEY_BLOCK_ALBUM_BACKUP_BAR)) {
            tasks += DexKitWarmUpTask(IntlAlbumBackupBarFactoryDexKitResolver.CACHE_ID) {
                IntlAlbumBackupBarFactoryDexKitResolver.warmUpDexKitCache(classLoader)
            }
        }
        // 国际版通过列表 footer 隐藏安全提示，跳过 UseCase 预热。
        if (available(FeatureKeys.KEY_HOME_RECENT_ITEM_LIMIT)) {
            tasks += DexKitWarmUpTask(
                id = HomeRecentItemLimitDexKitResolver.STATUS_CACHE_ID,
                cacheIds = HomeRecentItemLimitDexKitResolver.cacheIds +
                    HomeRecentItemLimitDexKitResolver.STATUS_CACHE_ID,
            ) {
                HomeRecentItemLimitDexKitResolver.warmUpDexKitCache(classLoader)
            }
        }
        // 国际版通过 initYouaGuideView 拦截推广区域，跳过 YouaGuide 预热。
        if (available(FeatureKeys.KEY_MEMBER_CARD_CUSTOMIZE)) {
            tasks += DexKitWarmUpTask(IntlAboutMeTopFragmentDexKitResolver.CACHE_ID) {
                IntlAboutMeTopFragmentDexKitResolver.warmUpDexKitCache(classLoader)
            }
        }
        if (available(FeatureKeys.KEY_MY_PAGE_CUSTOMIZE)) {
            // 国际版通过 Activity 渲染入口隐藏签到红点；中部条目仍需预热定位。
            tasks += DexKitWarmUpTask(AboutMeMiddleViewHolderDexKitResolver.CACHE_ID) {
                AboutMeMiddleViewHolderDexKitResolver.warmUpDexKitCache(classLoader)
            }
        }
        if (available(FeatureKeys.KEY_UNLOCK_VIDEO_SPEED)) {
            tasks += DexKitWarmUpTask(BaiduVideoSpeedUnlockDexKitResolver.ONLINE_ENABLE_CACHE_ID) {
                BaiduVideoSpeedUnlockDexKitResolver.resolveIsSpeedUpOnlineEnable(classLoader) != null
            }
            tasks += DexKitWarmUpTask(BaiduVideoSpeedUnlockDexKitResolver.HAS_PRIVILEGE_CACHE_ID) {
                BaiduVideoSpeedUnlockDexKitResolver.resolveHasSpeedPrivilege(classLoader) != null
            }
            tasks += DexKitWarmUpTask(BaiduVideoSpeedUnlockDexKitResolver.VIDEO_PRIVILEGE_ONLINE_CACHE_ID) {
                BaiduVideoSpeedUnlockDexKitResolver.resolveVideoPrivilegeOnlineSpeedEnable(classLoader) != null
            }
            tasks += DexKitWarmUpTask(BaiduVideoSpeedUnlockDexKitResolver.VIDEO_PRIVILEGE_PANEL_CACHE_ID) {
                BaiduVideoSpeedUnlockDexKitResolver.resolveVideoPrivilegeSpeedEnable(classLoader) != null
            }
        }
        if (available(FeatureKeys.KEY_UNLOCK_VIDEO_QUALITY)) {
            tasks += DexKitWarmUpTask(BaiduVideoQualityUnlockDexKitResolver.VIDEO_PRIVILEGE_OWNER_CACHE_ID) {
                BaiduVideoQualityUnlockDexKitResolver.resolveVideoPrivilegeOwner(classLoader) != null
            }
            tasks += DexKitWarmUpTask(BaiduVideoQualityUnlockDexKitResolver.VIDEO_PRIVILEGE_QUALITY_METHODS_CACHE_ID) {
                BaiduVideoQualityUnlockDexKitResolver.resolveVideoPrivilegeQualityMethods(classLoader).isNotEmpty()
            }
        }
        return tasks
    }
}
