package com.xiyunmn.puredupan.hook.feature.baidu.shared.ui

import android.os.Handler
import android.os.Looper
import android.os.Process
import com.xiyunmn.puredupan.hook.config.runtime.HookSettings
import com.xiyunmn.puredupan.hook.core.XposedCompat
import com.xiyunmn.puredupan.hook.runtime.ModuleLifetime
import com.xiyunmn.puredupan.hook.symbols.baidu.shared.BaiduHomeCardHookPoints
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import java.security.MessageDigest
import java.util.concurrent.Executors
import org.json.JSONObject

/** 按账号永久缓存转存与订阅快照，所有磁盘读写与 JSON 编解码均在后台线程完成。 */
internal object HomeSavedHistoryCache {
    private const val SAVE_KEY = "home_saved_history_snapshot_v1"
    private const val LINK_KEY = "home_link_update_snapshot_v1"
    private const val MAX_JSON_CHARS = 128 * 1024

    private val mainHandler = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor { task ->
        Thread(task, "PureDuPan-home-cache").apply {
            isDaemon = true
            contextClassLoader = HookSettings.appContext()?.classLoader ?: ClassLoader.getSystemClassLoader()
        }
    }
    private val codecs = mutableMapOf<ClassLoader, JsonCodec>()
    private val identityFields = mutableMapOf<Class<*>, Pair<Field, Field?>>()
    private val memoryCache = mutableMapOf<String, List<Any>>()
    private val keyGenerations = mutableMapOf<String, Long>()

    private class JsonCodec(cl: ClassLoader) {
        private val type = requireNotNull(XposedCompat.findClassOrNull(BaiduHomeCardHookPoints.GSON, cl))
        private val gson = type.getDeclaredConstructor().newInstance()
        private val toJson: Method = type.getMethod("toJson", Any::class.java)
        private val fromJson: Method = type.getMethod("fromJson", String::class.java, Class::class.java)

        fun encode(value: Any): String = toJson.invoke(gson, value) as String
        fun decode(json: String, target: Class<*>): Any? = fromJson.invoke(gson, json, target)
    }

    private fun codec(type: Class<*>): JsonCodec = synchronized(codecs) {
        val cl = requireNotNull(type.classLoader)
        codecs.getOrPut(cl) { JsonCodec(cl) }
    }

    fun disposeForReload() {
        mainHandler.removeCallbacksAndMessages(null)
        worker.shutdown()
        synchronized(codecs) { codecs.clear() }
        synchronized(identityFields) { identityFields.clear() }
        synchronized(memoryCache) {
            memoryCache.clear()
            keyGenerations.clear()
        }
    }

    fun convert(source: Any, target: Class<*>): Any? = runCatching {
        val json = codec(target)
        json.decode(json.encode(source), target)
    }.getOrNull()

    fun readMemory(uid: String, itemClass: Class<*>): List<Any>? =
        synchronized(memoryCache) { memoryCache[memoryKey(SAVE_KEY, uid, itemClass)] }

    fun readSubscriptionsMemory(uid: String, itemClass: Class<*>): List<Any>? =
        synchronized(memoryCache) { memoryCache[memoryKey(LINK_KEY, uid, itemClass)] }

    fun readAsync(uid: String, itemClass: Class<*>, onLoaded: (List<Any>?) -> Unit) {
        if (ModuleLifetime.isRetiring) return
        val cacheKey = memoryKey(SAVE_KEY, uid, itemClass)
        val (cached, generation) = synchronized(memoryCache) {
            memoryCache[cacheKey] to (keyGenerations[cacheKey] ?: 0L)
        }
        if (cached != null) {
            dispatchMainIfActive { onLoaded(cached) }
            return
        }
        submitBackground {
            val loaded = readFromDisk(SAVE_KEY, uid, itemClass, cacheKey, generation, validateSavedIdentity = true)
            postMainIfActive {
                val stillCurrent = synchronized(memoryCache) { (keyGenerations[cacheKey] ?: 0L) == generation }
                onLoaded(if (stillCurrent) loaded else null)
            }
        }
    }

    fun readSubscriptionsAsync(uid: String, itemClass: Class<*>, onLoaded: (List<Any>?) -> Unit) {
        if (ModuleLifetime.isRetiring) return
        val cacheKey = memoryKey(LINK_KEY, uid, itemClass)
        val (cached, generation) = synchronized(memoryCache) {
            memoryCache[cacheKey] to (keyGenerations[cacheKey] ?: 0L)
        }
        if (cached != null) {
            dispatchMainIfActive { onLoaded(cached) }
            return
        }
        submitBackground {
            val loaded = readFromDisk(LINK_KEY, uid, itemClass, cacheKey, generation, validateSavedIdentity = false)
            postMainIfActive {
                val stillCurrent = synchronized(memoryCache) { (keyGenerations[cacheKey] ?: 0L) == generation }
                onLoaded(if (stillCurrent) loaded else null)
            }
        }
    }

    fun write(uid: String, itemClass: Class<*>, items: List<Any>) {
        writeSnapshot(SAVE_KEY, uid, itemClass, items)
    }

    fun writeSubscriptions(uid: String, itemClass: Class<*>, items: List<Any>) {
        writeSnapshot(LINK_KEY, uid, itemClass, items)
    }

    fun clear(uid: String, itemClass: Class<*>) {
        clearSnapshot(SAVE_KEY, uid, itemClass)
    }

    fun clearSubscriptions(uid: String, itemClass: Class<*>) {
        clearSnapshot(LINK_KEY, uid, itemClass)
    }

    fun extend(nativeItems: List<Any>, snapshot: List<Any>, limit: Int): List<Any>? =
        runCatching { SavedHistorySnapshotRules.extend(nativeItems, snapshot, limit, ::identity) }.getOrNull()

    fun refreshed(
        nativeItems: List<Any>, fresh: List<Any>, limit: Int, nativeUnchanged: Boolean,
    ): List<Any>? = runCatching {
        SavedHistorySnapshotRules.refreshed(nativeItems, fresh, limit, nativeUnchanged, ::identity)
    }.getOrNull()

    private fun readFromDisk(
        prefKey: String,
        uid: String,
        itemClass: Class<*>,
        cacheKey: String,
        expectedGeneration: Long,
        validateSavedIdentity: Boolean,
    ): List<Any>? = runCatching {
        val context = HookSettings.appContext() ?: return null
        val raw = HookSettings.getModuleStatePrefs(context).getString(prefKey, null) ?: return null
        if (raw.length > MAX_JSON_CHARS) return null
        val snapshot = JSONObject(raw)
        if (snapshot.optString("owner") != ownerKey(uid) ||
            snapshot.optString("itemClass") != itemClass.name ||
            snapshot.optLong("hostVersion") != hostVersion() ||
            !SavedHistorySnapshotRules.isFresh(snapshot.optLong("writtenAt"), System.currentTimeMillis())
        ) return null
        val arrayClass = java.lang.reflect.Array.newInstance(itemClass, 0).javaClass
        val items = codec(itemClass).decode(snapshot.getString("items"), arrayClass) as? Array<*>
            ?: return null
        if (items.size !in 1..SavedHistorySnapshotRules.MAX_ITEMS || items.any { !itemClass.isInstance(it) }) {
            return null
        }
        val list = items.filterNotNull()
        val validated = if (validateSavedIdentity) {
            list.takeIf { SavedHistorySnapshotRules.extend(it, it, SavedHistorySnapshotRules.MAX_ITEMS, ::identity) != null }
        } else {
            list
        }
        if (validated != null) {
            synchronized(memoryCache) {
                if ((keyGenerations[cacheKey] ?: 0L) != expectedGeneration) return null
                memoryCache[cacheKey] = validated
            }
        }
        validated
    }.getOrNull()

    private fun writeSnapshot(prefKey: String, uid: String, itemClass: Class<*>, items: List<Any>) {
        val context = HookSettings.appContext() ?: return
        val prefs = HookSettings.getModuleStatePrefs(context)
        val version = hostVersion()
        val snapshot = items.take(SavedHistorySnapshotRules.MAX_ITEMS)
        if (snapshot.isEmpty()) return
        val cacheKey = memoryKey(prefKey, uid, itemClass)
        synchronized(memoryCache) {
            keyGenerations[cacheKey] = (keyGenerations[cacheKey] ?: 0L) + 1L
            memoryCache[cacheKey] = snapshot
        }
        submitBackground {
            runCatching {
                val raw = JSONObject()
                    .put("owner", ownerKey(uid))
                    .put("itemClass", itemClass.name)
                    .put("hostVersion", version)
                    .put("writtenAt", System.currentTimeMillis())
                    .put("items", codec(itemClass).encode(snapshot))
                    .toString()
                if (raw.length <= MAX_JSON_CHARS) prefs.edit().putString(prefKey, raw).apply()
            }
        }
    }

    private fun clearSnapshot(prefKey: String, uid: String, itemClass: Class<*>) {
        val cacheKey = memoryKey(prefKey, uid, itemClass)
        synchronized(memoryCache) {
            keyGenerations[cacheKey] = (keyGenerations[cacheKey] ?: 0L) + 1L
            memoryCache.remove(cacheKey)
        }
        val context = HookSettings.appContext() ?: return
        val prefs = HookSettings.getModuleStatePrefs(context)
        val expectedOwner = ownerKey(uid)
        submitBackground {
            runCatching {
                val raw = prefs.getString(prefKey, null) ?: return@runCatching
                val snapshot = JSONObject(raw)
                if (snapshot.optString("owner") == expectedOwner &&
                    snapshot.optString("itemClass") == itemClass.name
                ) {
                    prefs.edit().remove(prefKey).apply()
                }
            }
        }
    }

    private fun dispatchMainIfActive(block: () -> Unit) {
        if (ModuleLifetime.isRetiring) return
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            postMainIfActive(block)
        }
    }

    private fun submitBackground(task: () -> Unit) {
        if (!ModuleLifetime.beginTask()) return
        try {
            worker.execute {
                try {
                    Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
                    task()
                } finally {
                    ModuleLifetime.finishTask()
                }
            }
        } catch (_: java.util.concurrent.RejectedExecutionException) {
            ModuleLifetime.finishTask()
        }
    }

    private fun postMainIfActive(block: () -> Unit) {
        if (ModuleLifetime.isRetiring) return
        mainHandler.post {
            if (!ModuleLifetime.isRetiring) block()
        }
    }

    private fun memoryKey(prefKey: String, uid: String, itemClass: Class<*>): String =
        "$prefKey|${ownerKey(uid)}|${itemClass.name}"

    private fun identity(item: Any): Pair<Long, Long?>? {
        val fields = synchronized(identityFields) {
            identityFields.getOrPut(item.javaClass) {
                val named = item.javaClass.declaredFields.filter { !Modifier.isStatic(it.modifiers) }
                    .mapNotNull { field ->
                        val name = field.declaredAnnotations.firstNotNullOfOrNull { annotation ->
                            annotation.takeIf { it.annotationClass.java.name.endsWith(".SerializedName") }
                                ?.let { it.annotationClass.java.getMethod("value").invoke(it) as? String }
                        }
                        name?.let { it to field.apply { isAccessible = true } }
                    }.toMap()
                requireNotNull(named["fs_id"]) to named["transfer_time"]
            }
        }
        val id = (fields.first.get(item) as? Number)?.toLong()?.takeIf { it > 0 } ?: return null
        return id to (fields.second?.get(item) as? Number)?.toLong()
    }

    private fun ownerKey(uid: String): String = MessageDigest.getInstance("SHA-256")
        .digest(uid.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }

    @Suppress("DEPRECATION")
    private fun hostVersion(): Long {
        val context = HookSettings.appContext() ?: return -1
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        return if (android.os.Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()
    }
}
