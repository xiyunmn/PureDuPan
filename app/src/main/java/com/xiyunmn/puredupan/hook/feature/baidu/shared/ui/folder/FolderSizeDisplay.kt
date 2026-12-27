package com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.folder

import android.database.Cursor
import android.database.CursorWrapper
import android.net.Uri
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import android.os.MessageQueue
import android.os.OperationCanceledException
import android.os.Process
import android.os.SystemClock
import android.view.View
import android.widget.TextView
import com.xiyunmn.puredupan.hook.config.runtime.HookSettings
import com.xiyunmn.puredupan.hook.core.HookFileLogger
import com.xiyunmn.puredupan.hook.core.XposedCompat
import com.xiyunmn.puredupan.hook.runtime.ModuleLifetime
import java.lang.ref.WeakReference
import java.text.DecimalFormat
import java.util.Collections
import java.util.WeakHashMap
import java.util.concurrent.Executors

/** 主线程只读当前行及内存结果。后台使用独立查询，不移动列表正在使用的游标。 */
internal object FolderSizeDisplay {
    private const val BATCH_SIZE = 12
    private val pages = Collections.synchronizedMap(WeakHashMap<Cursor, Page>())
    private val rows = WeakHashMap<View, Row>()
    private val main = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor { task ->
        Thread({
            Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
            task.run()
        }, "WPH-FolderSize").apply {
            isDaemon = true
            contextClassLoader = ModuleLifetime.hostClassLoader
        }
    }
    private var active: Page? = null
    private var running: Batch? = null
    private var scheduled = false
    private val flush = Runnable {
        scheduled = false
        launchBatch(ahead = false)
    }
    private var idleScheduled = false
    private val idle = MessageQueue.IdleHandler {
        idleScheduled = false
        if (!scheduled) launchBatch(ahead = true)
        false
    }
    private val attached = object : View.OnAttachStateChangeListener {
        override fun onViewAttachedToWindow(view: View) {
            val row = rows[view] ?: return
            if (!enabled() || !row.page.live) return
            activate(row.page)
            if (!row.page.sorted && HookSettings.isFolderSizeShown) schedule()
        }

        override fun onViewDetachedFromWindow(view: View) = Unit
    }
    private val decimal = DecimalFormat("0.00")
    private val units = arrayOf("B", "KB", "MB", "GB", "TB", "PB", "EB")
    private var sizeId = 0
    private var gridId = 0
    private var tagId = 0

    private class Page(
        cursor: Cursor,
        val uri: Uri,
        val scope: FolderSizeCache.Scope,
        val started: Long,
        val hostMs: Long,
        val cacheMs: Long,
        val sorted: Boolean,
    ) {
        val owner = WeakReference(cursor)
        val live get() = owner.get()?.isClosed == false
        val directory get() = scope.directory
        var firstFrameMs = -1L
        var batchMs = -1L
        var batchCount = 0
        var reported = false
        @Volatile var restoreMs = 0L
        val checked = HashMap<String, FolderSizeCache.Entry>()
    }

    private class Row(val page: Page, val id: String, val modified: Long, val position: Int) {
        var rendered: CharSequence? = null
        var bytes: Long? = null
        var attempted = false
    }

    private class Batch(val page: Page, val ids: Map<String, Long>, val ahead: Boolean) {
        val signal = CancellationSignal()
    }

    fun initialize() {
        val context = HookSettings.appContext() ?: return
        fun id(name: String) = context.resources.getIdentifier(name, "id", context.packageName)
        sizeId = id("filesize")
        gridId = id("card_layout")
        tagId = id("tag")
    }

    fun track(
        cursor: Cursor, uri: Uri, scope: FolderSizeCache.Scope,
        start: Long, middle: Long, sorted: Boolean = false,
    ) {
        val first = middle - start
        val second = SystemClock.elapsedRealtime() - middle
        val page = Page(cursor, uri, scope, start,
            if (sorted) second else first, if (sorted) first else second, sorted)
        pages[cursor] = page
        if (!sorted && !scope.directory.restored) {
            submit {
                if (page.live && enabled()) {
                    val begin = SystemClock.elapsedRealtime()
                    scope.directory.restore(scope.revision)
                    page.restoreMs = SystemClock.elapsedRealtime() - begin
                }
            }
        }
    }

    private fun pageFor(cursor: Cursor): Page? {
        var current = cursor
        while (true) {
            pages[current]?.let { return it }
            current = (current as? CursorWrapper)?.wrappedCursor ?: return null
        }
    }

    private fun activate(page: Page) {
        if (active !== page) {
            active = page
            running?.takeIf { it.page !== page }?.signal?.cancel()
        }
    }

    fun bind(root: View, cursor: Cursor) {
        if (rows.remove(root) != null) root.removeOnAttachStateChangeListener(attached)
        if (sizeId == 0) return
        val page = pageFor(cursor) ?: return
        if (active == null || root.isAttachedToWindow || active?.live != true) activate(page)
        if (page.firstFrameMs < 0 && XposedCompat.shouldOutputDetailedLogs()) {
            page.firstFrameMs = 0
            root.postOnAnimation {
                if (!page.live || !enabled()) return@postOnAnimation
                page.firstFrameMs = SystemClock.elapsedRealtime() - page.started
                report(page)
            }
        }
        val dir = cursor.getColumnIndex("isdir")
        if (dir < 0 || cursor.getInt(dir) != 1) return
        val state = cursor.getColumnIndex("state")
        if (state >= 0 && cursor.getInt(state) == 1) return
        val id = cursor.getString(cursor.getColumnIndexOrThrow("fid")) ?: return
        val modified = cursor.getLong(cursor.getColumnIndexOrThrow("server_mtime"))
        val path = cursor.getColumnIndex("server_path")
        if (path >= 0) cursor.getString(path)?.let { page.directory.noteChild(it, id) }
        val row = Row(page, id, modified, cursor.position)
        rows[root] = row
        root.addOnAttachStateChangeListener(attached)
        if (page.sorted) {
            val column = cursor.getColumnIndex(FolderSizeQuery.COLUMN)
            if (column < 0 || cursor.isNull(column)) return
            val bytes = cursor.getLong(column)
            page.directory.remember(id, FolderSizeCache.Entry(modified, bytes, page.scope.revision))
            if (HookSettings.isFolderSizeShown) show(root, row, bytes)
            persistLater(page.directory)
            return
        }
        if (!HookSettings.isFolderSizeShown) return
        val entry = current(page, id, modified)
        entry?.let { show(root, row, it.bytes) }
        if (!verified(page, id, entry)) {
            running?.takeIf { it.ahead && id !in it.ids }?.signal?.cancel()
            schedule()
        }
    }

    private fun current(page: Page, id: String, modified: Long): FolderSizeCache.Entry? =
        page.directory.lookup(id, modified) ?: page.checked[id]?.takeIf { it.modified == modified }

    private fun verified(page: Page, id: String, entry: FolderSizeCache.Entry?): Boolean =
        entry != null && (page.checked[id] === entry ||
            page.scope.revision != null && page.scope.revision == entry.revision)

    private fun enabled() = !ModuleLifetime.isRetiring && HookSettings.isFilePageCustomizeEnabled &&
        (HookSettings.isFolderSizeShown || HookSettings.isFolderFollowingFileSort)

    private fun schedule() {
        if (scheduled || running != null || !enabled()) return
        scheduled = main.post(flush)
    }

    private fun launchBatch(ahead: Boolean) {
        val page = active ?: return
        if (!enabled() || !page.live || running != null) return
        if (page.sorted || !HookSettings.isFolderSizeShown) return
        val ids = LinkedHashMap<String, Long>()
        var first = Int.MAX_VALUE
        var last = -1
        if (ahead) {
            for ((root, row) in rows) {
                if (row.page !== page || !root.isAttachedToWindow) continue
                first = minOf(first, row.position)
                last = maxOf(last, row.position)
            }
            if (last < 0) return
        }
        // 预取只消费 RecyclerView 已预绑定的邻行，绝不挪动主列表的游标。
        val limit = if (ahead) 4 else BATCH_SIZE
        for ((root, row) in rows) {
            if (row.page !== page || row.attempted || root.isAttachedToWindow == ahead) continue
            if (ahead && row.position !in first - 4..last + 4) continue
            val entry = current(page, row.id, row.modified)
            if (entry != null) show(root, row, entry.bytes)
            if (!verified(page, row.id, entry)) ids[row.id] = row.modified
            if (ids.size == limit) break
        }
        if (ids.isEmpty()) {
            if (!ahead) prefetchWhenIdle()
            return
        }
        val batch = Batch(page, ids, ahead)
        running = batch
        if (!submit { execute(batch) }) running = null
    }

    private fun prefetchWhenIdle() {
        if (!idleScheduled) {
            idleScheduled = true
            Looper.getMainLooper().queue.addIdleHandler(idle)
        }
    }

    private fun execute(batch: Batch) {
        val page = batch.page
        val start = SystemClock.elapsedRealtime()
        var values = emptyMap<String, FolderSizeCache.Entry>()
        try {
            if (page.live && enabled() && HookSettings.isFolderSizeShown && !batch.signal.isCanceled) {
                val need = batch.ids.filter { (id, time) ->
                    val entry = page.directory.lookup(id, time)
                    entry == null || entry.revision == null || entry.revision != page.scope.revision
                }
                values = FolderSizeQuery.read(page.uri, need.keys, page.scope.revision, batch.signal)
                batch.signal.throwIfCanceled()
            }
        } catch (_: OperationCanceledException) {
            // 已经切换目录。
        } catch (error: Exception) {
            if (XposedCompat.shouldOutputDetailedLogs()) {
                HookFileLogger.write(android.util.Log.DEBUG, "WangPanHook",
                    "[FolderSize] query: " + error.javaClass.simpleName)
            }
        } finally {
            val duration = SystemClock.elapsedRealtime() - start
            ModuleLifetime.postResult(main) {
                if (!batch.signal.isCanceled && page.batchMs < 0) {
                    page.batchMs = duration
                    page.batchCount = values.size
                    report(page)
                }
                finish(batch, values)
            }
        }
    }

    private fun report(page: Page) {
        if (page.reported || page.firstFrameMs <= 0 || !XposedCompat.shouldOutputDetailedLogs()) return
        if (!page.sorted && running?.page === page && page.batchMs < 0) return
        page.reported = true
        submit {
            HookFileLogger.write(android.util.Log.DEBUG, "WangPanHook",
                "[FolderSize] sorted=" + page.sorted + " loaderMs=" + page.hostMs +
                    " cacheMs=" + page.cacheMs + " restoreMs=" + page.restoreMs +
                    " firstFrameMs=" + page.firstFrameMs +
                    " batchMs=" + page.batchMs.coerceAtLeast(0) + " computed=" + page.batchCount)
        }
    }

    private fun finish(batch: Batch, values: Map<String, FolderSizeCache.Entry>) {
        running = null
        if (!enabled()) return
        val page = batch.page
        if (active !== page || batch.signal.isCanceled || !page.live) {
            schedule()
            return
        }
        if (!HookSettings.isFolderSizeShown) return
        for ((id, value) in values) {
            if (value.modified != batch.ids[id]) continue
            page.checked[id] = value
            page.directory.remember(id, value)
        }
        if (values.isNotEmpty()) persistLater(page.directory)
        var remaining = false
        for ((root, row) in rows) {
            if (row.page !== page) continue
            val entry = current(page, row.id, row.modified)
            if (entry != null) show(root, row, entry.bytes)
            if (row.modified == batch.ids[row.id]) row.attempted = !verified(page, row.id, entry)
            if (root.isAttachedToWindow && !row.attempted && !verified(page, row.id, entry)) remaining = true
        }
        if (remaining) schedule() else if (!batch.ahead) prefetchWhenIdle()
    }

    private val dirty = LinkedHashSet<FolderSizeCache.Directory>()
    private val save = Runnable {
        val directories = dirty.toList()
        dirty.clear()
        submit { directories.forEach(FolderSizeCache::persist) }
    }

    private fun persistLater(directory: FolderSizeCache.Directory) {
        if (directory.key == null) return
        if (dirty.isEmpty()) main.postDelayed(save, 500L)
        dirty.add(directory)
    }

    private fun submit(task: () -> Unit): Boolean {
        if (ModuleLifetime.isRetiring) return false
        return try {
            worker.execute {
                if (!ModuleLifetime.beginTask()) return@execute
                try {
                    task()
                } catch (error: Exception) {
                    if (XposedCompat.shouldOutputDetailedLogs()) {
                        HookFileLogger.write(android.util.Log.DEBUG, "WangPanHook",
                            "[FolderSize] worker: " + error.javaClass.simpleName)
                    }
                } finally {
                    ModuleLifetime.finishTask()
                }
            }
            true
        } catch (_: java.util.concurrent.RejectedExecutionException) {
            false
        }
    }

    fun disposeForReload() {
        main.removeCallbacks(flush)
        main.removeCallbacks(save)
        dirty.clear()
        if (idleScheduled) Looper.getMainLooper().queue.removeIdleHandler(idle)
        running?.signal?.cancel()
        worker.shutdownNow()
        rows.keys.toList().forEach { it.removeOnAttachStateChangeListener(attached) }
        rows.clear()
        pages.clear()
        active = null
        FolderSizeCache.clear()
    }

    private fun show(root: View, row: Row, bytes: Long) {
        if (row.bytes == bytes || rows[root] !== row) return
        try {
            updateLabel(root, row, bytes)
        } catch (_: RuntimeException) {
            // 宿主正在回收或重建条目，下一次绑定会重新读取缓存。
        }
    }

    private fun updateLabel(root: View, row: Row, bytes: Long) {
        val label = root.findViewById<View>(sizeId) as? TextView
        val text = label ?: if (gridId != 0 && tagId != 0 && root.findViewById<View>(gridId) != null) {
            root.findViewById<View>(tagId) as? TextView
        } else null
        if (text == null) return
        if (row.rendered != null) {
            if (text.text !== row.rendered) return
        } else if (label != null && text.text.isNotEmpty() || label == null && text.visibility != View.GONE) {
            return
        }
        val value = format(bytes)
        if (text.text.toString() != value) text.text = value
        if (text.visibility != View.VISIBLE) text.visibility = View.VISIBLE
        row.rendered = text.text
        row.bytes = bytes
    }

    private fun format(bytes: Long): String {
        if (bytes < 1024) return bytes.toString() + "B"
        var value = bytes.toDouble()
        var unit = 0
        while (value >= 1024 && unit < units.lastIndex) {
            value /= 1024
            unit++
        }
        return decimal.format(value) + units[unit]
    }
}
