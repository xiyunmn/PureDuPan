package com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.folder

import android.content.SharedPreferences
import android.net.Uri
import android.util.Base64
import com.xiyunmn.puredupan.hook.config.runtime.HookSettings
import com.xiyunmn.puredupan.hook.runtime.ModuleLifetime
import java.lang.reflect.Method
import java.security.MessageDigest
import org.json.JSONArray

/** 同步版本只决定是否复核，目录身份与同步版本分开保存。 */
internal object FolderSizeCache {
    private const val LEGACY_ROOT = "folder_size_root_v1"
    private const val PREFIX = "folder_sizes_v2_"
    private const val INDEX = PREFIX + "recent"
    private const val DISK_PAGES = 8
    private const val DISK_ROWS = 256
    private const val MEMORY_PAGES = 12
    private const val SORT_ROWS = 64

    data class Entry(val modified: Long, val bytes: Long, val revision: String?)

    class Directory(val key: String?, val root: Boolean) {
        private val entries = LinkedHashMap<String, Entry>(32, 0.75f, true)
        private val children = LinkedHashMap<String, String>()
        private var dirty = false
        @Volatile var restored = key == null
            private set

        @Synchronized
        fun lookup(id: String, modified: Long): Entry? =
            entries[id]?.takeIf { it.modified == modified }

        @Synchronized
        fun remember(id: String, entry: Entry) {
            if (entries.put(id, entry) != entry) dirty = true
            if (entries.size > 4096) entries.remove(entries.keys.first())
        }

        @Synchronized
        fun noteChild(path: String, id: String) {
            children[path.trimEnd('/')] = id
            if (children.size > 4096) children.remove(children.keys.first())
        }

        // 进入下级目录后，上级对应的这一行可能发生变化。保留已显示的数值供返回时先用。
        @Synchronized
        fun invalidateChild(path: String) {
            val id = children[path] ?: return
            val old = entries[id] ?: return
            entries[id] = old.copy(revision = null)
            dirty = true
        }

        @Synchronized
        fun forSort(revision: String?): Map<String, Entry> {
            if (revision == null) return emptyMap()
            val result = LinkedHashMap<String, Entry>()
            for ((id, entry) in entries) {
                if (entry.revision != revision) continue
                result[id] = entry
                if (result.size == SORT_ROWS) break
            }
            return result
        }

        /** 旧根目录缓存须匹配原有的账号和同步版本摘要。 */
        fun restore(revision: String?) {
            if (restored) return
            val context = HookSettings.appContext() ?: return
            try {
                val prefs = HookSettings.getModuleStatePrefs(context)
                val raw = prefs.getString(PREFIX + key, null)
                val legacy = raw == null && root
                val encoded = if (legacy) prefs.getString(LEGACY_ROOT, null) else raw
                val values = JSONArray(encoded ?: return)
                val savedRevision = values.getString(0).ifEmpty { null }
                if (legacy && revision != savedRevision) return
                val stride = if (legacy) 3 else 4
                if ((values.length() - 1) % stride != 0) return
                val parsed = LinkedHashMap<String, Entry>()
                for (i in 1 until values.length() step stride) {
                    val id = values.getString(i)
                    val bytes = values.getLong(i + 2)
                    val verified = legacy || values.getBoolean(i + 3)
                    if (bytes >= 0) parsed[id] = Entry(values.getLong(i + 1), bytes, savedRevision.takeIf { verified })
                }
                synchronized(this) {
                    for ((id, entry) in parsed) entries.putIfAbsent(id, entry)
                    if (legacy) dirty = true
                }
            } catch (_: Exception) {
                // 失效的缓存由下次统计替换。
            } finally {
                restored = true
            }
        }

        @Synchronized
        fun snapshot(): List<Pair<String, Entry>> {
            if (!dirty || entries.isEmpty()) return emptyList()
            dirty = false
            return entries.entries.asSequence().drop((entries.size - DISK_ROWS).coerceAtLeast(0))
                .map { it.key to it.value }.toList()
        }
    }

    private val recent = LinkedHashMap<String, Directory>(16, 0.75f, true)

    private fun digest(value: String): String = Base64.encodeToString(
        MessageDigest.getInstance("SHA-256").digest(value.toByteArray()), Base64.NO_WRAP,
    )

    class Scope(val directory: Directory, val revision: String?)

    // 文件页加载器只查内存，首次访问的目录由统计队列异步恢复。
    fun open(uri: Uri, revisionMethod: Method?): Scope {
        val path = Uri.decode(uri.pathSegments[3])
        val root = path == "/"
        val account = uri.getQueryParameter("bduss")
        if (account.isNullOrEmpty()) return Scope(Directory(null, root), null)
        val accountKey = digest(uri.authority + "\u0000" + account)
        val key = digest(accountKey + path)
        val current = runCatching { revisionMethod?.invoke(null) as? String }.getOrNull()
        val revision = current?.takeIf { it.isNotBlank() && it != "0" }?.let { digest("$uri\u0000$it") }
        // 逐级标记实际经过的父项，其他分支继续使用有效缓存。
        var prefix = path.trimEnd('/')
        while (prefix.isNotEmpty()) {
            val child = prefix
            prefix = prefix.substringBeforeLast('/', "")
            val parent = digest(accountKey + prefix + "/")
            synchronized(recent) { recent[parent] }?.invalidateChild(child)
        }
        synchronized(recent) {
            val shared = recent.getOrPut(key) { Directory(key, root) }
            if (recent.size > MEMORY_PAGES) recent.remove(recent.keys.first())
            return Scope(shared, revision)
        }
    }

    // 写入由同一后台队列串行执行。只保存 ID、修改时间、字节数和摘要。
    fun persist(directory: Directory) {
        val key = directory.key ?: return
        if (ModuleLifetime.isRetiring || synchronized(recent) { recent[key] !== directory }) return
        val context = HookSettings.appContext() ?: return
        val rows = directory.snapshot()
        if (rows.isEmpty()) return
        val newest = rows.last().second.revision
        val data = JSONArray().put(newest.orEmpty())
        for ((id, entry) in rows) {
            data.put(id).put(entry.modified).put(entry.bytes).put(entry.revision == newest)
        }
        val prefs = HookSettings.getModuleStatePrefs(context)
        val keys = storedKeys(prefs)
        val edit = prefs.edit()
        keys.remove(key)
        keys.add(key)
        while (keys.size > DISK_PAGES) edit.remove(PREFIX + keys.removeAt(0))
        if (directory.root) edit.remove(LEGACY_ROOT)
        edit.putString(INDEX, JSONArray(keys).toString()).putString(PREFIX + key, data.toString()).apply()
    }

    private fun storedKeys(prefs: SharedPreferences): MutableList<String> = runCatching {
        val data = JSONArray(prefs.getString(INDEX, "[]"))
        MutableList(data.length()) { data.getString(it) }
    }.getOrElse { mutableListOf() }

    fun clear() = synchronized(recent) { recent.clear() }
}
