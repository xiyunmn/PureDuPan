package com.xiyunmn.puredupan.hook.feature.baidu.shared.ui

import android.content.Context
import android.database.Cursor
import android.os.Looper
import android.view.View
import android.widget.ImageView
import com.xiyunmn.puredupan.hook.config.runtime.HookSettings
import com.xiyunmn.puredupan.hook.core.XposedCompat
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.folder.FolderSizeDisplay
import com.xiyunmn.puredupan.hook.runtime.ModuleLifetime
import com.xiyunmn.puredupan.hook.symbols.baidu.shared.BaiduFilePageHookPoints
import com.xiyunmn.puredupan.hook.symbols.baidu.shared.BaiduFolderSizeHookPoints
import java.lang.reflect.Method
import java.util.WeakHashMap

/** 文件页的两种列表共用一次绑定回调。图标修复独立于目录索引和排序。 */
internal object FilePageRowsHook {
    private const val TAG = "FilePageRowsHook"
    private var rowsInstalled = false
    private var legacyInstalled = false
    private var icons: FileIcons? = null
    private var warned = false

    @Synchronized
    fun hook(cl: ClassLoader) {
        val module = XposedCompat.module ?: return
        val context = HookSettings.appContext() ?: return
        if (HookSettings.isFolderSizeShown || HookSettings.isFolderFollowingFileSort) FolderSizeDisplay.initialize()
        if (HookSettings.isFilePageIconFixEnabled && icons == null) {
            val bindings = BaiduFilePageHookPoints.icons(cl)
            if (bindings != null) icons = FileIcons(context, bindings)
            else XposedCompat.logW("[$TAG] file type icon bindings unavailable")
        }
        if (!rowsInstalled) {
            val rows = BaiduFolderSizeHookPoints.rows(cl)
            if (rows != null) {
                module.hook(rows.bind).setId("$TAG:row").intercept { chain ->
                    bind(chain.args[1] as? Cursor, { rows.itemView.get(chain.args[0]) as? View }) {
                        chain.proceed()
                    }
                }
                rowsInstalled = true
            }
        }
        if (!legacyInstalled) {
            val legacy = BaiduFolderSizeHookPoints.legacy(cl)
            if (legacy != null) {
                module.hook(legacy.bind).setId("$TAG:legacyRow").intercept { chain ->
                    bind(chain.args[2] as? Cursor, { chain.args[0] as? View }) { chain.proceed() }
                }
                legacyInstalled = true
            }
        }
        XposedCompat.logD("[$TAG] installed recycler=$rowsInstalled legacy=$legacyInstalled icons=" + (icons != null))
    }

    private inline fun bind(cursor: Cursor?, item: () -> View?, proceed: () -> Any?): Any? {
        if (ModuleLifetime.isRetiring || !HookSettings.isFilePageCustomizeEnabled ||
            cursor == null || cursor.isClosed || Looper.myLooper() != Looper.getMainLooper()
        ) return proceed()
        val root = try {
            item()
        } catch (error: ReflectiveOperationException) {
            warn(error)
            null
        } ?: return proceed()
        val fix = icons?.takeIf { HookSettings.isFilePageIconFixEnabled }
        val changed = try {
            fix?.beforeBind(root, cursor)
        } catch (error: Exception) {
            warn(error)
            null
        }
        val result = proceed()
        if (changed != null) {
            try {
                fix?.afterBind(changed, cursor)
            } catch (error: Exception) {
                warn(error)
            }
        }
        if (HookSettings.isFolderSizeShown || HookSettings.isFolderFollowingFileSort) {
            try {
                FolderSizeDisplay.bind(root, cursor)
            } catch (error: Exception) {
                warn(error)
            }
        }
        return result
    }

    private fun warn(error: Exception) {
        if (warned) return
        warned = true
        XposedCompat.logW("[$TAG] row binding unavailable: " + error.javaClass.simpleName)
    }

    private class FileIcons(private val context: Context, private val points: BaiduFilePageHookPoints.Icons) {
        private fun id(name: String) = context.resources.getIdentifier(name, "id", context.packageName)
        private val listIcon = id("image1")
        private val gridIcon = id("file_icon")
        private val requestTag = id("time_line_image_tag_request")
        private val boundPaths = WeakHashMap<ImageView, String>()
        private val manager by lazy(LazyThreadSafetyMode.NONE) { points.glide.invoke(null, context) }
        private var cancel: Method? = null

        fun beforeBind(root: View, cursor: Cursor): ImageView? {
            val column = cursor.getColumnIndex("server_path")
            if (column < 0) return null
            val path = cursor.getString(column) ?: return null
            val image = (root.findViewById<View>(listIcon) ?: root.findViewById<View>(gridIcon)) as? ImageView
                ?: return null
            val previous = boundPaths.put(image, path)
            if (previous == path && image.drawable != null) return null
            // 媒体缩略图在交给 Glide 之前还可能排在宿主的后台队列里。
            val task = if (requestTag != 0) image.getTag(requestTag) as? Runnable else null
            if (task != null) {
                if (cancel?.declaringClass != task.javaClass) {
                    cancel = BaiduFilePageHookPoints.cancelThumbnail(task.javaClass)
                }
                cancel?.invoke(task)
            }
            if (previous != null || task != null) points.clear.invoke(manager, image)
            return image
        }

        fun afterBind(image: ImageView, cursor: Cursor) {
            // 滑动时宿主暂停 Glide。同步补上当前行的类型图标，恢复后缩略图仍由宿主接管。
            if (image.drawable != null && points.paused.invoke(manager) != true) return
            val name = cursor.getString(cursor.getColumnIndexOrThrow("file_name")) ?: return
            val directory = cursor.getInt(cursor.getColumnIndexOrThrow("isdir")) == 1
            val icon = points.typeIcon.invoke(null, name, directory) as Int
            if (icon != 0) image.setImageResource(icon)
        }
    }
}
