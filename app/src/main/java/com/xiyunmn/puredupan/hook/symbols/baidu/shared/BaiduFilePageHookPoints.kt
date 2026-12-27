package com.xiyunmn.puredupan.hook.symbols.baidu.shared

import android.content.Context
import android.view.View
import com.xiyunmn.puredupan.hook.core.XposedCompat
import java.lang.reflect.Method
import java.lang.reflect.Modifier

internal object BaiduFilePageHookPoints {
    private const val FILE_TYPE = "com.baidu.netdisk.base.utils.FileType"
    private const val GLIDE = "com.netdisk.glide.Glide"
    private const val REQUEST_MANAGER = "com.netdisk.glide.RequestManager"

    class Icons(val typeIcon: Method, val glide: Method, val clear: Method, val paused: Method)

    fun icons(cl: ClassLoader): Icons? {
        val type = XposedCompat.findMethodOrNull(FILE_TYPE, cl, "getTsBgType", String::class.java, Boolean::class.javaPrimitiveType!!)
            ?.takeIf { Modifier.isStatic(it.modifiers) && it.returnType == Integer.TYPE } ?: return null
        val glide = XposedCompat.findMethodOrNull(GLIDE, cl, "with", Context::class.java)
            ?.takeIf { Modifier.isStatic(it.modifiers) && it.returnType.name == REQUEST_MANAGER } ?: return null
        val clear = XposedCompat.findMethodOrNull(glide.returnType, "clear", View::class.java)
            ?.takeIf { !Modifier.isStatic(it.modifiers) && it.returnType == Void.TYPE } ?: return null
        val paused = XposedCompat.findMethodOrNull(glide.returnType, "isPaused")
            ?.takeIf { !Modifier.isStatic(it.modifiers) && it.returnType == java.lang.Boolean.TYPE } ?: return null
        return Icons(type, glide, clear, paused)
    }

    fun cancelThumbnail(type: Class<*>): Method? =
        XposedCompat.findMethodOrNull(type, "cancel")?.takeIf {
            !Modifier.isStatic(it.modifiers) && it.returnType == Void.TYPE
        }

    const val CLOUD_FILE = "com.baidu.netdisk.cloudfile.io.model.CloudFile"
    const val CLOUD_FILE_DIFF_CONFIG = "com.baidu.netdisk.cloudfile.storage.config.CloudFileDiffConfig"
    const val BASE_NETDISK_FRAGMENT = "com.baidu.netdisk.ui.cloudfile.BaseNetdiskFragment"
    const val MY_NETDISK_ADAPTER = "com.baidu.netdisk.ui.cloudfile.MyNetdiskAdapter"
    const val OBJECT_CURSOR_LOADER = "com.baidu.netdisk.db.cursor.ObjectCursorLoader"
    const val FILE_LIST_LOADER = "com.baidu.netdisk.filelist.repository.CloudFileListLoader"
    const val FILE_LIST_ADAPTER = "com.baidu.netdisk.filelist.view.FileListAdapter"
    const val RECYCLER_VIEW_HOLDER = "androidx.recyclerview.widget.RecyclerView\$ViewHolder"

    const val FILE_LIST_TOOLBAR_HEADER =
        "com.baidu.netdisk.allfiles.listfragment.extraview.header.FileListToolBarHeader"
    const val FILE_LIST_TOOLBAR_HEADER_VIEW =
        "com.baidu.netdisk.allfiles.listfragment.extraview.header.FileListToolBarHeaderView"
    const val FILTER_TYPE_TAG_ADAPTER =
        "com.baidu.netdisk.allfiles.listfragment.extraview.header.FilterTypeTagSelectAdapter"
    const val RECYCLER_VIEW_ADAPTER = "androidx.recyclerview.widget.RecyclerView\$Adapter"

    /** 旧 ListView 文件页的安全提示初始化入口。分类页依赖其对象，隐藏时需保留 footer 及原始尺寸。 */
    const val MY_NETDISK_FRAGMENT =
        "com.baidu.netdisk.ui.cloudfile.MyNetdiskFragment"

    const val INIT_SAFETY_BOTTOM_VIEW_METHOD = "initSafetyBottomView"
    const val BOTTOM_SAFETY_FIELD = "mBottomSafety"

    /** RecyclerView 文件页通过独立入口添加安全提示 footer。 */
    const val FILE_LIST_RECYCLER_VIEW =
        "com.baidu.netdisk.filelist.view.FileListRecyclerView"

    const val ADD_FOOTER_VIEW_METHOD = "addFooterView"
    const val SAFETY_INSTRUCTIONS_VIEW = "com.baidu.netdisk.ui.SafetyInstructionsView"
    const val SAFETY_ABILITY_VIEW_ID = "safe_ability_layout"
}
