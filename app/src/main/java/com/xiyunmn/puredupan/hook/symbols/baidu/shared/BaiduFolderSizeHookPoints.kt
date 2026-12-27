package com.xiyunmn.puredupan.hook.symbols.baidu.shared

import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.view.View
import com.xiyunmn.puredupan.hook.core.XposedCompat
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.lang.reflect.Modifier

internal object BaiduFolderSizeHookPoints {
    class Loader(
        val fileList: Class<*>,
        val load: Method,
        val getUri: Method,
        val getProjection: Method,
        val setProjection: Method,
        val getSortOrder: Method,
        val setSortOrder: Method,
    )

    class Rows(val bind: Method, val itemView: Field)
    class Legacy(val fragment: Class<*>, val createLoader: Method, val bind: Method)

    fun loader(cl: ClassLoader): Loader? {
        val base = XposedCompat.findClassOrNull(BaiduFilePageHookPoints.OBJECT_CURSOR_LOADER, cl) ?: return null
        val files = XposedCompat.findClassOrNull(BaiduFilePageHookPoints.FILE_LIST_LOADER, cl) ?: return null
        if (!base.isAssignableFrom(files)) return null
        // 国际版重命名了具体实现，排除返回 Object 的桥接入口。
        val load = base.declaredMethods.singleOrNull {
            !Modifier.isStatic(it.modifiers) && !it.isBridge && it.parameterCount == 0 &&
                Cursor::class.java.isAssignableFrom(it.returnType)
        } ?: return null
        val columns = Array<String>::class.java
        fun accessor(name: String, result: Class<*>, vararg params: Class<*>) =
            XposedCompat.findMethodOrNull(base, name, *params)?.takeIf {
                it.returnType == result && !Modifier.isStatic(it.modifiers)
            }
        return Loader(
            files, load,
            accessor("getUri", Uri::class.java) ?: return null,
            accessor("getProjection", columns) ?: return null,
            accessor("setProjection", Void.TYPE, columns) ?: return null,
            accessor("getSortOrder", String::class.java) ?: return null,
            accessor("setSortOrder", Void.TYPE, String::class.java) ?: return null,
        )
    }

    fun rows(cl: ClassLoader): Rows? {
        val adapter = XposedCompat.findClassOrNull(BaiduFilePageHookPoints.FILE_LIST_ADAPTER, cl) ?: return null
        val holder = XposedCompat.findClassOrNull(BaiduFilePageHookPoints.RECYCLER_VIEW_HOLDER, cl) ?: return null
        val bind = adapter.declaredMethods.singleOrNull {
            !Modifier.isStatic(it.modifiers) && it.returnType == Void.TYPE &&
                it.parameterTypes.contentEquals(arrayOf(holder, Cursor::class.java))
        } ?: return null
        val item = holder.declaredFields.singleOrNull {
            !Modifier.isStatic(it.modifiers) && it.name == "itemView" && it.type == View::class.java
        } ?: return null
        return Rows(bind, item.apply { isAccessible = true })
    }

    fun legacy(cl: ClassLoader): Legacy? {
        val fragment = XposedCompat.findClassOrNull(BaiduFilePageHookPoints.MY_NETDISK_FRAGMENT, cl) ?: return null
        val create = XposedCompat.findMethodOrNull(
            BaiduFilePageHookPoints.BASE_NETDISK_FRAGMENT, cl, "onCreateLoader", Integer.TYPE, Bundle::class.java,
        ) ?: return null
        val bind = XposedCompat.findMethodOrNull(
            BaiduFilePageHookPoints.MY_NETDISK_ADAPTER, cl, "bindView",
            View::class.java, Context::class.java, Cursor::class.java,
        ) ?: return null
        if (!create.declaringClass.isAssignableFrom(fragment) || create.returnType.isPrimitive ||
            Modifier.isStatic(create.modifiers) || Modifier.isStatic(bind.modifiers) || bind.returnType != Void.TYPE
        ) return null
        return Legacy(fragment, create, bind)
    }
}
