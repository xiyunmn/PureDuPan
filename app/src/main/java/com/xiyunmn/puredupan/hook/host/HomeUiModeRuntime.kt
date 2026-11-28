package com.xiyunmn.puredupan.hook.host

import android.content.Context
import android.os.Build
import com.xiyunmn.puredupan.hook.config.model.FeatureKeys
import com.xiyunmn.puredupan.hook.config.runtime.HookSettings
import com.xiyunmn.puredupan.hook.core.XposedCompat
import com.xiyunmn.puredupan.hook.symbols.baidu.shared.BaiduHome26HookPoints

/** 探测当前宿主进程实际使用的首页 UI 版本（Home26 与旧版 Home25）。 */
internal enum class HomeUiMode {
    LEGACY_HOME25,
    HOME26,
}

internal object HomeUiModeRuntime {
    private const val TAG = "HomeUiModeRuntime"
    private const val AB_TEST_CONFIG_CLASS = "com.baidu.netdisk.abtest.ABTestConfigKt"
    private const val HOME_AB_EXPERIMENT_CLASS = "com.baidu.netdisk.homepage.HomeAbExperiment"
    private const val PUBLIC_REPOSITORY_CLASS =
        "com.netdisk.library.objectpersistence.PublicRepository"
    private const val HOME_AB_SNAPSHOT_KEY = "home_ab_snapshot_v1"
    private const val MODULE_STATE_MODE_KEY = "home_ui_mode_v1"

    private val home26OnlyFeatureKeys = setOf(
        FeatureKeys.KEY_HOME_TOP_BAR_LOCK_ENABLED,
        FeatureKeys.KEY_HOME_TOP_BAR_LOCK_MODE,
        FeatureKeys.KEY_HIDE_HOME_INSPIRATION_SECTION,
        FeatureKeys.KEY_DISABLE_HOME_PULL_UP_KUKUAI,
        FeatureKeys.KEY_DISABLE_HOME_PULL_DOWN_REFRESH,
        FeatureKeys.KEY_HIDE_HOME_RECENT_SAVE_CARD,
        FeatureKeys.KEY_HOME_SAVE_ITEM_LIMIT_ENABLED,
        FeatureKeys.KEY_HOME_LINK_ITEM_LIMIT_ENABLED,
    )

    private val legacyHome25OnlyFeatureKeys = setOf(
        FeatureKeys.KEY_HIDE_HOME_SEARCH_AIGC_ICON,
        FeatureKeys.KEY_HIDE_HOME_RECOMMEND_SECTION,
        FeatureKeys.KEY_HIDE_HOME_RECENT_SECTION,
        FeatureKeys.KEY_HIDE_HOME_SAVE_SECTION,
        FeatureKeys.KEY_HOME_SAVE_VERTICAL_LAYOUT,
    )

    @Volatile
    private var cachedMode: HomeUiMode? = null

    @Volatile
    private var cachedPackage: String? = null

    @Volatile
    private var cachedConfirmed: Boolean = false

    fun currentMode(context: Context? = null, classLoader: ClassLoader? = null): HomeUiMode {
        val packageName = context?.packageName ?: XposedCompat.currentPackageName()
        if (packageName != null && cachedPackage == packageName && cachedConfirmed) {
            cachedMode?.let { return it }
        }
        val cl = classLoader ?: context?.classLoader ?: return HomeUiMode.LEGACY_HOME25
        val (detected, confirmed) = detect(context, cl)
        if (packageName != null) {
            cachedPackage = packageName
            cachedMode = detected
            cachedConfirmed = confirmed
        }
        XposedCompat.log("[$TAG] detected home ui mode=$detected, confirmed=$confirmed, pkg=$packageName")
        return detected
    }

    fun markObservedMode(mode: HomeUiMode, packageName: String? = XposedCompat.currentPackageName()) {
        val previous = cachedMode
        if (packageName != null) {
            cachedPackage = packageName
        }
        cachedMode = mode
        cachedConfirmed = true
        if (previous != mode) {
            XposedCompat.log("[$TAG] observed home ui mode=$mode, previous=$previous")
        }
    }

    /** 在 HomeActivity 切换首页前按实时 AB 状态确认首页模式，返回是否发生模式变化。 */
    fun observeFromHomeActivity(activity: Context, cl: ClassLoader): Boolean {
        val packageName = activity.packageName
        if (cachedPackage == packageName && cachedConfirmed) return false
        val isHome26 = invokeBooleanProbe(AB_TEST_CONFIG_CLASS, "isHome26Ai", cl, activity)
            ?: invokeBooleanProbe(HOME_AB_EXPERIMENT_CLASS, "isNewHome", cl, activity)
            ?: return false
        val observed = if (isHome26) HomeUiMode.HOME26 else HomeUiMode.LEGACY_HOME25
        val previous = cachedMode
        markObservedMode(observed, packageName)
        writeModuleStateMode(activity, observed)
        return previous != observed
    }

    fun hasHome26Support(cl: ClassLoader): Boolean =
        XposedCompat.findClassOrNull(BaiduHome26HookPoints.HOME26_FRAGMENT, cl) != null

    fun isHome26(context: Context? = null, classLoader: ClassLoader? = null): Boolean =
        currentMode(context, classLoader) == HomeUiMode.HOME26

    fun isFeatureAllowedForMode(featureKey: String, mode: HomeUiMode): Boolean = when (mode) {
        HomeUiMode.HOME26 -> featureKey !in legacyHome25OnlyFeatureKeys
        HomeUiMode.LEGACY_HOME25 -> featureKey !in home26OnlyFeatureKeys
    }

    fun disposeForReload() {
        cachedMode = null
        cachedPackage = null
        cachedConfirmed = false
    }

    private fun detect(context: Context?, cl: ClassLoader): Pair<HomeUiMode, Boolean> {
        // 先确认宿主包内存在 home26ai 核心 Fragment，国际版或旧版本直接回退 legacy。
        if (XposedCompat.findClassOrNull(BaiduHome26HookPoints.HOME26_FRAGMENT, cl) == null) {
            return HomeUiMode.LEGACY_HOME25 to true
        }
        val appContext = context?.applicationContext ?: context
        // 优先直接从宿主 PublicRepository 读取已持久化的 AB 快照，不依赖 BaseApplication.mContext。
        if (appContext != null) {
            readPersistedSnapshot(appContext, cl)?.let { isHome26 ->
                val mode = if (isHome26) HomeUiMode.HOME26 else HomeUiMode.LEGACY_HOME25
                writeModuleStateMode(appContext, mode)
                return mode to true
            }
        }
        // 若宿主 AB 实验已就绪，读取实时判定；否则回退模块持久化模式并待 HomeActivity 二次核验。
        val isReady = invokeNoArgBooleanProbe(HOME_AB_EXPERIMENT_CLASS, "isReady", cl) == true
        if (isReady && appContext != null) {
            invokeBooleanProbe(AB_TEST_CONFIG_CLASS, "isHome26Ai", cl, appContext)?.let { isHome26 ->
                val mode = if (isHome26) HomeUiMode.HOME26 else HomeUiMode.LEGACY_HOME25
                writeModuleStateMode(appContext, mode)
                return mode to true
            }
            invokeBooleanProbe(HOME_AB_EXPERIMENT_CLASS, "isNewHome", cl, appContext)?.let { isHome26 ->
                val mode = if (isHome26) HomeUiMode.HOME26 else HomeUiMode.LEGACY_HOME25
                writeModuleStateMode(appContext, mode)
                return mode to true
            }
        }
        if (appContext != null) {
            readModuleStateMode(appContext)?.let { persisted ->
                return persisted to false
            }
        }
        return HomeUiMode.LEGACY_HOME25 to false
    }

    private fun readModuleStateMode(context: Context): HomeUiMode? {
        return runCatching {
            val raw = HookSettings.getModuleStatePrefs(context).getString(MODULE_STATE_MODE_KEY, null)
                ?: return null
            val parts = raw.split('|')
            if (parts.size != 2 || parts[1].toLongOrNull() != hostVersionCode(context)) return null
            HomeUiMode.entries.firstOrNull { it.name == parts[0] }
        }.getOrNull()
    }

    private fun writeModuleStateMode(context: Context, mode: HomeUiMode) {
        runCatching {
            val version = hostVersionCode(context)
            if (version <= 0L) return
            HookSettings.getModuleStatePrefs(context).edit()
                .putString(MODULE_STATE_MODE_KEY, "${mode.name}|$version")
                .apply()
        }
    }

    @Suppress("DEPRECATION")
    private fun hostVersionCode(context: Context): Long {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        return if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()
    }

    private fun readPersistedSnapshot(context: Context, cl: ClassLoader): Boolean? {
        return runCatching {
            val repoClass = XposedCompat.findClassOrNull(PUBLIC_REPOSITORY_CLASS, cl) ?: return null
            val ctor = repoClass.getConstructor(Context::class.java)
            val repo = ctor.newInstance(context)
            val getMethod = repoClass.getMethod("get", String::class.java, Class::class.java)
            val raw = getMethod.invoke(repo, HOME_AB_SNAPSHOT_KEY, String::class.java) as? String
                ?: return null
            val group = raw.substringBefore(',').trim().toIntOrNull() ?: return null
            group > 0
        }.onFailure { error ->
            XposedCompat.logD("[$TAG] read persisted snapshot failed: ${error.message}")
        }.getOrNull()
    }

    private fun invokeBooleanProbe(
        className: String,
        methodName: String,
        cl: ClassLoader,
        context: Context,
    ): Boolean? {
        return runCatching {
            val clazz = XposedCompat.findClassOrNull(className, cl) ?: return null
            val method = XposedCompat.findMethodOrNull(clazz, methodName, Context::class.java)
                ?: return null
            method.invoke(null, context) as? Boolean
        }.onFailure { error ->
            XposedCompat.logD("[$TAG] probe $className.$methodName(Context) failed: ${error.message}")
        }.getOrNull()
    }

    private fun invokeNoArgBooleanProbe(
        className: String,
        methodName: String,
        cl: ClassLoader,
    ): Boolean? {
        return runCatching {
            val clazz = XposedCompat.findClassOrNull(className, cl) ?: return null
            val method = XposedCompat.findMethodOrNull(clazz, methodName) ?: return null
            method.invoke(null) as? Boolean
        }.onFailure { error ->
            XposedCompat.logD("[$TAG] probe $className.$methodName() failed: ${error.message}")
        }.getOrNull()
    }
}
