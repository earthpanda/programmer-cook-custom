package com.yexingyu.howtocook.tv.logic

/**
 * 连续浏览的分批加载窗口（分类 / 收藏 / 最近观看 4 列网格共用，纯 Kotlin 可单测）：
 * - 首屏只加载 [batchSize] 项（默认 24 = 6 行 × 4 列）；
 * - 焦点落到已加载的最后一行（再往前 [prefetchRows] 行预取）时追加下一批；
 * - 追加到 [total] 为止，到底后不再追加、没有页码 / 分页边界。
 */
data class BatchWindow(
    val total: Int,
    val loaded: Int,
    val batchSize: Int = DEFAULT_BATCH,
) {
    /** 实际已加载项数（0..total）。 */
    val loadedCount: Int get() = loaded.coerceIn(0, total.coerceAtLeast(0))

    val hasMore: Boolean get() = loadedCount < total

    /**
     * 焦点在 [focusedIndex] 时是否应该先追加下一批：
     * 触发线 = loadedCount - columns × prefetchRows（默认最后一行）；到底后恒为 false。
     */
    fun shouldLoadMore(
        focusedIndex: Int,
        columns: Int = COLUMNS,
        prefetchRows: Int = 1,
    ): Boolean {
        if (!hasMore) return false
        val triggerFrom = loadedCount - columns.coerceAtLeast(1) * prefetchRows.coerceAtLeast(0)
        return focusedIndex >= triggerFrom
    }

    /** 追加一批（不超过 total）；到底后原样返回。 */
    fun next(): BatchWindow {
        if (!hasMore) return this
        val target = (loadedCount + batchSize.coerceAtLeast(1)).coerceAtMost(total)
        return copy(loaded = target)
    }

    /** 确保至少加载到 [requiredCount] 项（按批向上取整，不超过 total）——恢复深层焦点时用。 */
    fun ensure(requiredCount: Int): BatchWindow {
        val need = requiredCount.coerceAtLeast(0)
        if (need <= loadedCount) return this
        val batch = batchSize.coerceAtLeast(1)
        val steps = (need + batch - 1) / batch
        val target = (steps * batch).coerceAtMost(total)
        return copy(loaded = target)
    }

    companion object {
        const val DEFAULT_BATCH = 24
        const val COLUMNS = 4

        fun initial(total: Int, batchSize: Int = DEFAULT_BATCH): BatchWindow {
            val safeTotal = total.coerceAtLeast(0)
            val batch = batchSize.coerceAtLeast(1)
            return BatchWindow(total = safeTotal, loaded = safeTotal.coerceAtMost(batch), batchSize = batch)
        }
    }
}
