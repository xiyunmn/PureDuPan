package com.xiyunmn.puredupan.hook.feature.baidu.shared.ui

import com.xiyunmn.puredupan.hook.core.XposedCompat
import com.xiyunmn.puredupan.hook.dexkit.DexKitCompat
import com.xiyunmn.puredupan.hook.feature.baidu.shared.runtime.BaiduFeatureRuntime
import com.xiyunmn.puredupan.hook.symbols.baidu.shared.BaiduHomeCardHookPoints
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import java.util.List as JavaList
import org.luckypray.dexkit.query.FindMethod
import org.luckypray.dexkit.query.matchers.MethodMatcher
import org.luckypray.dexkit.result.MethodData

internal object HomeRecentItemLimitDexKitResolver {
    const val STATUS_CACHE_ID = "shared_home_recent_limit_methods_v3"

    val sourceCacheIds = (0..2).map { index -> "shared_home_recent_limit_source_v2_$index" }
    val cacheWriterCacheIds = (0..2).map { index -> "shared_home_recent_limit_cache_writer_v2_$index" }
    val stateWriterCacheIds = (0..2).map { index -> "shared_home_recent_limit_state_writer_v2_$index" }
    val cacheIds = sourceCacheIds + cacheWriterCacheIds + stateWriterCacheIds

    private const val TAG = "HomeRecentItemLimitDexKitResolver"
    private const val SOURCE_LOG_ANCHOR =
        "NewHomeRecentCardViewModel onRequestSuccess 更新数据 all data = "

    data class ResolvedMethods(
        val source: Method,
        val cacheWriter: Method,
        val stateWriter: Method,
    )

    private data class MethodRefs(
        val source: DexKitCompat.MethodRef,
        val cacheWriter: DexKitCompat.MethodRef,
        val stateWriter: DexKitCompat.MethodRef,
    )

    /** 复用同一宿主进程中已解析的方法，包装对象由新代重新创建。 */
    fun fromReloadedMethods(source: Method, cacheWriter: Method, stateWriter: Method, cl: ClassLoader): ResolvedMethods? {
        val owner = source.declaringClass
        if (cacheWriter.declaringClass != owner || stateWriter.declaringClass != owner ||
            XposedCompat.findClassOrNull(owner.name, cl) !== owner ||
            listOf(source, cacheWriter, stateWriter).any { !isListVoidInstanceMethod(it) }
        ) return null
        return ResolvedMethods(source, cacheWriter, stateWriter)
    }

    fun warmUpDexKitCache(cl: ClassLoader): Boolean {
        return resolve(cl).isNotEmpty()
    }

    fun resolve(cl: ClassLoader): List<ResolvedMethods> {
        if (!BaiduFeatureRuntime.isCurrentIntlHost()) {
            val direct = resolveStableFallback(cl, requireComplete = true)
            if (direct.isNotEmpty()) {
                markResolution("direct", direct)
                return direct
            }
        }
        val cached = readCached(cl)
        if (cached.isNotEmpty()) {
            markResolution("cache", cached)
            return cached
        }

        val refs = scan(cl)
        refs.forEachIndexed(::cacheRefs)
        val scanned = readCached(cl)
        if (scanned.isNotEmpty()) {
            markResolution("dexkit", scanned)
            return scanned
        }

        if (DexKitCompat.isTargetResolutionPersistenceAllowed()) {
            DexKitCompat.markTargetScanMiss(
                TAG,
                STATUS_CACHE_ID,
                "candidateGroupCount=0",
            )
        }
        return resolveStableFallback(cl, requireComplete = !BaiduFeatureRuntime.isCurrentIntlHost()).also { fallback ->
            if (fallback.isNotEmpty()) markResolution("fallback", fallback)
        }
    }

    private fun readCached(cl: ClassLoader): List<ResolvedMethods> {
        val methods = sourceCacheIds.indices.mapNotNull { index ->
            val source = cachedMethod(cl, sourceCacheIds[index]) ?: return@mapNotNull null
            val cacheWriter = cachedMethod(cl, cacheWriterCacheIds[index]) ?: return@mapNotNull null
            val stateWriter = cachedMethod(cl, stateWriterCacheIds[index]) ?: return@mapNotNull null
            if (
                source.declaringClass != cacheWriter.declaringClass ||
                source.declaringClass != stateWriter.declaringClass
            ) {
                return@mapNotNull null
            }
            ResolvedMethods(source, cacheWriter, stateWriter)
        }
        if (BaiduFeatureRuntime.isCurrentIntlHost()) return methods
        val owners = recentViewModelClassNames()
            .mapNotNull { XposedCompat.findClassOrNull(it, cl) }.toSet()
        return methods.takeIf { resolved ->
            resolved.mapTo(mutableSetOf()) { it.source.declaringClass } == owners
        }.orEmpty()
    }

    private fun cachedMethod(cl: ClassLoader, id: String): Method? {
        return when (val cached = DexKitCompat.getCachedMethod(TAG, id) { ref -> validateRef(cl, ref) }) {
            is DexKitCompat.CachedResult.Found -> cached.value
            DexKitCompat.CachedResult.Miss,
            DexKitCompat.CachedResult.NotFound -> null
        }
    }

    private fun scan(cl: ClassLoader): List<MethodRefs> {
        val refs = DexKitCompat.withBridge(TAG, resolverId = STATUS_CACHE_ID, cl = cl) {
            bridge ->
            bridge.setThreadNum(1)
            val sources = recentViewModelClassNames()
                .distinct()
                .flatMap { className ->
                    bridge.findMethod(
                        FindMethod.create().matcher(
                            MethodMatcher.create()
                                .declaredClass(className)
                                .usingStrings(SOURCE_LOG_ANCHOR),
                        ),
                    )
                }
            sources.mapNotNull(::classifySource)
                .distinctBy { refs -> refs.source.className }
                .sortedBy { refs -> refs.source.className }
                .take(sourceCacheIds.size)
        }.orEmpty()
        if (refs.isEmpty() && DexKitCompat.isTargetResolutionPersistenceAllowed()) {
            XposedCompat.logD("[$TAG] DexKit scan miss; checking stable fallback")
        }
        return refs
    }

    private fun classifySource(source: MethodData): MethodRefs? {
        if (!isListVoidInstanceMethod(source)) return null
        val consumers = source.invokes.filter { invoked ->
            invoked.className == source.className && isListVoidInstanceMethod(invoked)
        }
        val cacheWriter = consumers.firstOrNull(::isCacheWriter) ?: return null
        val stateWriter = consumers.firstOrNull(::isStateWriter) ?: return null
        return MethodRefs(
            source = source.toRef(),
            cacheWriter = cacheWriter.toRef(),
            stateWriter = stateWriter.toRef(),
        )
    }

    private fun isCacheWriter(method: MethodData): Boolean {
        return method.invokes.any { invoked ->
            invoked.className == "androidx.lifecycle.ViewModelKt" ||
                invoked.className.startsWith("kotlinx.coroutines.BuildersKt")
        }
    }

    private fun isStateWriter(method: MethodData): Boolean {
        return method.invokes.any { invoked ->
            invoked.className.contains("MutableStateFlow") && invoked.name == "compareAndSet"
        }
    }

    private fun isListVoidInstanceMethod(method: MethodData): Boolean {
        return method.isMethod &&
            !Modifier.isStatic(method.modifiers) &&
            method.returnTypeName == "void" &&
            method.paramTypeNames == listOf(JavaList::class.java.name)
    }

    private fun MethodData.toRef(): DexKitCompat.MethodRef {
        return DexKitCompat.MethodRef(className, name)
    }

    private fun cacheRefs(index: Int, refs: MethodRefs) {
        if (index !in sourceCacheIds.indices) return
        DexKitCompat.putCachedMethod(TAG, sourceCacheIds[index], refs.source)
        DexKitCompat.putCachedMethod(TAG, cacheWriterCacheIds[index], refs.cacheWriter)
        DexKitCompat.putCachedMethod(TAG, stateWriterCacheIds[index], refs.stateWriter)
    }

    private fun markResolution(source: String, methods: List<ResolvedMethods>) {
        if (!DexKitCompat.isTargetResolutionPersistenceAllowed()) return
        val members = methods.joinToString { resolved ->
            val owner = resolved.source.declaringClass.name
            "$owner.${resolved.source.name}/${resolved.cacheWriter.name}/${resolved.stateWriter.name}"
        }
        DexKitCompat.markTargetSuccess(TAG, STATUS_CACHE_ID, "$source:$members")
    }

    private fun resolveStableFallback(
        cl: ClassLoader,
        requireComplete: Boolean = false,
    ): List<ResolvedMethods> {
        val classNames = recentViewModelClassNames()
            .distinct()
        return classNames.mapNotNull { className ->
            val clazz = XposedCompat.findClassOrNull(className, cl) ?: return@mapNotNull null
            val source = findNamedListMethod(clazz, "onRequestSuccess") ?: run {
                if (requireComplete) return emptyList()
                return@mapNotNull null
            }
            val cacheWriter = findNamedListMethod(clazz, "saveByPersonConfig") ?: run {
                if (requireComplete) return emptyList()
                return@mapNotNull null
            }
            val stateWriter = findNamedListMethod(clazz, "updateNewStateByData") ?: run {
                if (requireComplete) return emptyList()
                return@mapNotNull null
            }
            ResolvedMethods(source, cacheWriter, stateWriter)
        }.also { methods ->
            methods.forEachIndexed { index, resolved ->
                cacheRefs(
                    index,
                    MethodRefs(
                        resolved.source.toRef(),
                        resolved.cacheWriter.toRef(),
                        resolved.stateWriter.toRef(),
                    ),
                )
            }
        }
    }

    private fun findNamedListMethod(clazz: Class<*>, name: String): Method? {
        return clazz.declaredMethods.firstOrNull { method ->
            method.name == name && isListVoidInstanceMethod(method)
        }?.apply { isAccessible = true }
    }

    private fun validateRef(cl: ClassLoader, ref: DexKitCompat.MethodRef): Method? {
        val clazz = XposedCompat.findClassOrNull(ref.className, cl) ?: return null
        return clazz.declaredMethods.firstOrNull { method ->
            method.name == ref.methodName && isListVoidInstanceMethod(method)
        }?.apply { isAccessible = true }
    }

    private fun isListVoidInstanceMethod(method: Method): Boolean {
        return !Modifier.isStatic(method.modifiers) &&
            method.returnType == Void.TYPE &&
            method.parameterTypes.size == 1 &&
            JavaList::class.java.isAssignableFrom(method.parameterTypes[0])
    }

    private fun Method.toRef(): DexKitCompat.MethodRef {
        return DexKitCompat.MethodRef(declaringClass.name, name)
    }

    private fun recentViewModelClassNames(): List<String> {
        return BaiduFeatureRuntime.currentHomeCustomizeHookPoints().recentCardViewModelClassNames
            .ifEmpty { BaiduHomeCardHookPoints.RECENT_CARD_VIEW_MODELS }
    }
}
