package com.xiyunmn.puredupan.hook.feature.baidu.shared.ui

/** 永久快照用于秒开展示与补齐同一有序历史列表的尾部，过时内容由空闲网络刷新替换。 */
internal object SavedHistorySnapshotRules {
    const val MAX_ITEMS = 10

    fun isFresh(writtenAt: Long, now: Long): Boolean = writtenAt > 0 && now >= 0

    fun <T> extend(
        nativeItems: List<T>,
        snapshot: List<T>,
        limit: Int,
        identity: (T) -> Any?,
    ): List<T>? {
        val clampedLimit = limit.coerceIn(1, MAX_ITEMS)
        if (snapshot.isEmpty() || snapshot.size > MAX_ITEMS) return null
        val keys = snapshot.map { identity(it) ?: return null }
        if (keys.distinct().size != keys.size) return null
        if (nativeItems.isEmpty()) {
            return snapshot.take(clampedLimit)
        }
        if (snapshot.size < nativeItems.size) return null
        if (nativeItems.indices.any { identity(nativeItems[it]) != keys[it] }) return null
        // 首段保留宿主最新条目，避免缓存覆盖名称、路径和删除状态。
        return (nativeItems + snapshot.drop(nativeItems.size)).take(clampedLimit)
    }

    fun <T> refreshed(
        nativeItems: List<T>, fresh: List<T>, limit: Int, nativeUnchanged: Boolean, identity: (T) -> Any?,
    ): List<T>? {
        val clampedLimit = limit.coerceIn(1, MAX_ITEMS)
        if (fresh.isEmpty()) {
            // 服务端确认返回空列表且原生未变时，回退至当前原生数据（原生也为空则清空过时缓存展示）。
            return if (nativeUnchanged) nativeItems.take(clampedLimit) else null
        }
        extend(nativeItems, fresh, limit, identity)?.let { return it }
        // 请求期间原生数据已变化时，丢弃旧网络结果。
        return if (nativeUnchanged) extend(fresh, fresh, limit, identity) else null
    }
}
