package com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.folder

import com.xiyunmn.puredupan.hook.core.XposedCompat
import com.xiyunmn.puredupan.hook.dexkit.DexKitCompat
import com.xiyunmn.puredupan.hook.symbols.baidu.shared.BaiduFilePageHookPoints
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import org.luckypray.dexkit.query.FindMethod
import org.luckypray.dexkit.query.matchers.MethodMatcher

/** 首次同步完成前，目录没有子记录也可能只是索引尚未就绪。 */
internal object FolderSizeIndexResolver {
    const val CACHE_ID = "shared_file_index_v2"
    private const val READY_ID = "shared_file_index_ready_v1"
    private const val REVISION_ID = "shared_file_index_revision_v1"
    val cacheIds = listOf(CACHE_ID, READY_ID, REVISION_ID)
    private const val TAG = "FolderSizeIndexResolver"

    class Index(val ready: Method, val revision: Method?)

    fun resolve(cl: ClassLoader): Index? {
        val ready = resolveReady(cl) ?: return null
        return Index(ready, resolveRevision(cl, ready.declaringClass))
    }

    private fun resolveRevision(cl: ClassLoader, config: Class<*>): Method? {
        fun validate(ref: DexKitCompat.MethodRef): Method? {
            if (ref.className != config.name) return null
            return XposedCompat.findMethodOrNull(config, ref.methodName)?.takeIf {
                Modifier.isStatic(it.modifiers) && Modifier.isPublic(it.modifiers) &&
                    it.returnType == String::class.java
            }
        }
        val direct = DexKitCompat.MethodRef(config.name, "getCursor")
        validate(direct)?.let {
            DexKitCompat.putCachedMethod(TAG, REVISION_ID, direct, successDetail = "direct:CloudFileDiffConfig.getCursor")
            return it
        }
        when (val cached = DexKitCompat.getCachedMethod(TAG, REVISION_ID, ::validate)) {
            is DexKitCompat.CachedResult.Found -> return cached.value
            DexKitCompat.CachedResult.NotFound -> return null
            DexKitCompat.CachedResult.Miss -> Unit
        }
        val refs = DexKitCompat.withBridge(TAG, cl, resolverId = CACHE_ID) { bridge ->
            bridge.setThreadNum(1)
            bridge.findMethod(FindMethod.create().matcher(
                MethodMatcher.create().declaredClass(config.name).modifiers(Modifier.STATIC)
                    .paramCount(0).returnType(String::class.java.name).usingStrings("diff_cursor"),
            )).filter { method ->
                "diff_cursor" in method.usingStrings &&
                    method.invokes.any { it.descriptor.endsWith("(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;") }
            }.map { DexKitCompat.MethodRef(it.className, it.name) }
        } ?: return null
        val ref = refs.singleOrNull()?.takeIf { validate(it) != null }
        DexKitCompat.putCachedMethod(TAG, REVISION_ID, ref)
        return ref?.let(::validate)
    }

    private fun resolveReady(cl: ClassLoader): Method? {
        fun validate(ref: DexKitCompat.MethodRef): Method? =
            XposedCompat.findMethodOrNull(ref.className, cl, ref.methodName)?.takeIf {
                Modifier.isStatic(it.modifiers) && Modifier.isPublic(it.modifiers) &&
                    it.returnType == Boolean::class.javaPrimitiveType
            }

        val direct = DexKitCompat.MethodRef(BaiduFilePageHookPoints.CLOUD_FILE_DIFF_CONFIG, "isSuccessful")
        validate(direct)?.let {
            DexKitCompat.putCachedMethod(TAG, READY_ID, direct, successDetail = "direct:CloudFileDiffConfig.isSuccessful")
            return it
        }
        when (val cached = DexKitCompat.getCachedMethod(TAG, READY_ID, ::validate)) {
            is DexKitCompat.CachedResult.Found -> return cached.value
            DexKitCompat.CachedResult.NotFound -> return null
            DexKitCompat.CachedResult.Miss -> Unit
        }

        // 从个人网盘的完成判断向下找，排除企业空间和共享目录的独立同步状态。
        val candidates = DexKitCompat.withBridge(TAG, cl, resolverId = CACHE_ID) { bridge ->
            bridge.setThreadNum(1)
            val entry = bridge.findMethod(FindMethod.create().matcher(
                MethodMatcher.create().declaredClass(BaiduFilePageHookPoints.BASE_NETDISK_FRAGMENT)
                    .name("isDiffFinish").paramTypes(BaiduFilePageHookPoints.CLOUD_FILE).returnType("boolean"),
            )).singleOrNull()
            entry?.invokes.orEmpty().filter { method ->
                method.paramTypeNames.isEmpty() && method.returnTypeName == "boolean" &&
                    "diff_result" in method.usingStrings &&
                    method.invokes.any { it.descriptor.endsWith("(Ljava/lang/String;Z)Z") }
            }.map { DexKitCompat.MethodRef(it.className, it.name) }
        } ?: return null
        val method = candidates.singleOrNull()?.let(::validate)
        DexKitCompat.putCachedMethod(TAG, READY_ID, method?.let {
            DexKitCompat.MethodRef(it.declaringClass.name, it.name)
        })
        return method
    }
}
