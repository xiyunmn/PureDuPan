package com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.folder

import android.net.Uri
import android.os.CancellationSignal
import com.xiyunmn.puredupan.hook.config.runtime.HookSettings

/** 个人网盘的列表查询。只追加计算列，文件操作仍读取宿主原始的 file_size。 */
internal object FolderSizeQuery {
    const val COLUMN = "puredupan_folder_bytes"

    // 宿主还有低区分度的 FILE_IS_DIRECTORY 索引。将类型判断放进 CASE，
    // 使外层按当前目录查找，子查询按 [目录/, 目录0) 的 NOCASE 范围统计。
    const val FOLDERS = "CASE WHEN v_cachefilelist.isdir=1 THEN v_cachefilelist.state<>1 ELSE 0 END"
    private const val SUM =
        "(SELECT COALESCE(SUM(CASE WHEN child.isdir=0 THEN child.file_size END), 0) " +
            "FROM cachefilelist AS child " +
            "WHERE child.parent_path COLLATE NOCASE >= rtrim(v_cachefilelist.server_path, '/') || '/' " +
            "AND child.parent_path COLLATE NOCASE < rtrim(v_cachefilelist.server_path, '/') || '0' " +
            "AND child.state <> 1)"
    const val PROJECTION = "CASE WHEN ($FOLDERS) THEN $SUM END AS $COLUMN"
    val metadata = arrayOf("v_cachefilelist.fid", "v_cachefilelist.server_mtime")
    val totals = metadata + PROJECTION

    fun read(
        uri: Uri,
        ids: Collection<String>,
        revision: String?,
        signal: CancellationSignal,
    ): Map<String, FolderSizeCache.Entry> {
        if (ids.isEmpty()) return emptyMap()
        val resolver = HookSettings.appContext()?.contentResolver ?: return emptyMap()
        val result = HashMap<String, FolderSizeCache.Entry>()
        val selection = "($FOLDERS) AND " + idSelection(ids.size)
        resolver.query(uri, totals, selection, ids.toTypedArray(), null, signal)?.use { rows ->
            while (rows.moveToNext()) {
                signal.throwIfCanceled()
                val id = rows.getString(0) ?: continue
                if (!rows.isNull(2)) result[id] = FolderSizeCache.Entry(rows.getLong(1), rows.getLong(2), revision)
            }
        }
        return result
    }

    // 排序查询只复用本轮同步已确认的数值。限制表达式长度，未命中仍在同一查询内求和。
    fun sortProjection(cached: Map<String, FolderSizeCache.Entry>): String {
        if (cached.isEmpty()) return PROJECTION
        val cases = StringBuilder()
        for ((id, value) in cached) {
            val number = id.toLongOrNull() ?: continue
            if (number.toString() != id) continue
            cases.append(" WHEN '").append(number).append("' THEN CASE WHEN v_cachefilelist.server_mtime=")
                .append(value.modified).append(" THEN ").append(value.bytes).append(" END")
        }
        if (cases.isEmpty()) return PROJECTION
        return "CASE WHEN ($FOLDERS) THEN COALESCE(CASE v_cachefilelist.fid$cases END, $SUM) END AS $COLUMN"
    }

    fun idSelection(count: Int): String {
        val placeholders = List(count) { "?" }.joinToString(",")
        return "v_cachefilelist.fid IN ($placeholders)"
    }

    private val sizeOrder = Regex(
        """^\s*isdir\s+DESC\s*,\s*file_size\s+(ASC|DESC)(?=\s*,|\s*$)""",
        RegexOption.IGNORE_CASE,
    )

    fun sortOrder(original: String?): String? {
        val match = sizeOrder.find(original ?: return null) ?: return original
        val direction = match.groupValues[1]
        // 文件夹在前，普通文件及同大小条目沿用原有的次序。
        return "isdir DESC, $COLUMN $direction, file_size $direction" +
            original.substring(match.range.last + 1)
    }
}
