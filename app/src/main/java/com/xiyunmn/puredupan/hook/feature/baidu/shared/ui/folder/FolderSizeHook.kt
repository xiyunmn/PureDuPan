package com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.folder

import android.database.Cursor
import android.database.sqlite.SQLiteException
import android.net.Uri
import android.os.Looper
import android.os.SystemClock
import com.xiyunmn.puredupan.hook.config.runtime.HookSettings
import com.xiyunmn.puredupan.hook.core.XposedCompat
import com.xiyunmn.puredupan.hook.runtime.ModuleLifetime
import com.xiyunmn.puredupan.hook.symbols.baidu.shared.BaiduFolderSizeHookPoints as Points
import java.util.Collections
import java.util.WeakHashMap
import java.util.concurrent.atomic.AtomicBoolean

internal object FolderSizeHook {
    private const val TAG = "FolderSizeHook"
    private val legacyLoaders = Collections.synchronizedSet(Collections.newSetFromMap(WeakHashMap<Any, Boolean>()))
    private val warned = AtomicBoolean()
    private var installed = false
    private var legacyInstalled = false
    @Volatile private var index: FolderSizeIndexResolver.Index? = null

    @Synchronized
    fun hook(cl: ClassLoader) {
        if (installed && index?.revision != null) return
        val module = XposedCompat.module ?: return
        index = FolderSizeIndexResolver.resolve(cl) ?: return
        if (installed) return
        val points = Points.loader(cl) ?: return warn("file list loader unavailable")
        val legacy = Points.legacy(cl)
        if (!legacyInstalled && legacy != null) {
            // 旧版使用通用加载器，只登记来自个人文件页的实例。
            module.hook(legacy.createLoader).setId("$TAG:legacyLoader").intercept { chain ->
                val loader = chain.proceed()
                if (!ModuleLifetime.isRetiring && loader != null && legacy.fragment.isInstance(chain.thisObject)) {
                    legacyLoaders.add(loader)
                }
                loader
            }
            legacyInstalled = true
        }
        module.hook(points.load).setId("$TAG:load").intercept { chain ->
            val loader = chain.thisObject ?: return@intercept chain.proceed()
            if (ModuleLifetime.isRetiring || !HookSettings.isFilePageCustomizeEnabled ||
                Looper.myLooper() == Looper.getMainLooper() ||
                (!points.fileList.isInstance(loader) && loader !in legacyLoaders)
            ) return@intercept chain.proceed()

            val query = try {
                prepareQuery(points, loader)
            } catch (error: ReflectiveOperationException) {
                warn("file index unavailable: " + error.javaClass.simpleName)
                null
            } ?: return@intercept chain.proceed()

            val start = SystemClock.elapsedRealtime()
            // 普通排序只关联游标和本地缓存。文件夹统计不参与列表的交付。
            if (query.order == query.originalOrder) {
                val result = chain.proceed()
                val loaded = SystemClock.elapsedRealtime()
                if (result is Cursor && !result.isClosed && result.count > 0) {
                    try {
                        val scope = FolderSizeCache.open(query.uri, index?.revision)
                        FolderSizeDisplay.track(result, query.uri, scope, start, loaded)
                    } catch (error: Exception) {
                        warn("folder size lookup failed: " + error.javaClass.simpleName)
                    }
                }
                return@intercept result
            }

            // 按大小排序需要整页的统计结果，保留宿主原有的选择、定位和次级排序。
            @Suppress("UNCHECKED_CAST")
            val original = points.getProjection.invoke(loader) as? Array<String>
            val columns = when {
                !original.isNullOrEmpty() -> original
                query.uri.getBooleanQueryParameter("IS_QUERY_PERMISSION", false) ->
                    arrayOf("permissions_code", "file_permissions.owner_uk", "v_cachefilelist.*")
                else -> arrayOf("v_cachefilelist.*")
            }
            val scope = runCatching {
                FolderSizeCache.open(query.uri, index?.revision).also { it.directory.restore(it.revision) }
            }.getOrNull()
            val projection = if (scope == null) {
                FolderSizeQuery.PROJECTION
            } else {
                FolderSizeQuery.sortProjection(scope.directory.forSort(scope.revision))
            }
            val loaded = SystemClock.elapsedRealtime()
            val cursor = try {
                points.setProjection.invoke(loader, columns + projection)
                points.setSortOrder.invoke(loader, query.order)
                chain.proceed()
            } catch (_: SQLiteException) {
                null
            } finally {
                points.setProjection.invoke(loader, original)
                points.setSortOrder.invoke(loader, query.originalOrder)
            }
            if (cursor == null) {
                warn("folder size query unavailable, using original file list")
                chain.proceed()
            } else {
                if (cursor is Cursor && scope != null) {
                    FolderSizeDisplay.track(cursor, query.uri, scope, start, loaded, sorted = true)
                }
                cursor
            }
        }
        installed = true
        XposedCompat.logD("[$TAG] hook INSTALLED: " + points.load.declaringClass.name + "." + points.load.name)
    }

    private class Query(val uri: Uri, val originalOrder: String?, val order: String?)

    private fun prepareQuery(points: Points.Loader, loader: Any): Query? {
        val uri = points.getUri.invoke(loader) as? Uri ?: return null
        val path = uri.pathSegments
        if (path.size != 5 || path[0] != "cloudfiles" || path[1] != "files" ||
            path[2] != "directory" || path[4] != "files"
        ) return null
        val original = points.getSortOrder.invoke(loader) as? String
        val order = if (HookSettings.isFolderFollowingFileSort) FolderSizeQuery.sortOrder(original) else original
        if (order == original && !HookSettings.isFolderSizeShown) return null
        if (index?.ready?.invoke(null) != true) return null
        return Query(uri, original, order)
    }

    private fun warn(message: String) {
        if (warned.compareAndSet(false, true)) XposedCompat.logW("[$TAG] $message")
    }
}
