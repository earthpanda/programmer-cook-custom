package com.yexingyu.howtocook.tv.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 连续浏览的分批窗口单测（分类 / 收藏 / 最近观看 4 列网格共用）。 */
class BatchWindowTest {

    @Test
    fun initialLoadsOnlyFirstBatch() {
        val w = BatchWindow.initial(374)
        assertEquals(374, w.total)
        assertEquals(24, w.loadedCount)
        assertTrue(w.hasMore)
        assertEquals(24, BatchWindow.DEFAULT_BATCH)
        assertEquals(4, BatchWindow.COLUMNS)

        // 总量不足一批时全部加载、直接到底
        val small = BatchWindow.initial(10)
        assertEquals(10, small.loadedCount)
        assertFalse(small.hasMore)
        assertEquals(0, BatchWindow.initial(0).loadedCount)
        assertFalse(BatchWindow.initial(0).hasMore)
    }

    @Test
    fun nextAppendsBatchUntilTotalThenStops() {
        var w = BatchWindow.initial(374)
        val counts = mutableListOf(w.loadedCount)
        repeat(20) {
            w = w.next()
            counts += w.loadedCount
        }
        assertEquals(
            listOf(24, 48, 72, 96, 120, 144, 168, 192, 216, 240, 264, 288, 312, 336, 360, 374),
            counts.take(16),
        )
        assertEquals(374, w.loadedCount)
        assertFalse(w.hasMore)
        // 到底后不再追加、不会超过 total
        assertEquals(w, w.next())
        assertEquals(374, w.next().loadedCount)
        assertTrue(counts.all { it <= 374 })
    }

    @Test
    fun shouldLoadMoreTriggersOnLastLoadedRow() {
        val w = BatchWindow.initial(374) // loaded 24 = 6 行（0..23）
        assertFalse(w.shouldLoadMore(0))
        assertFalse("倒数第二行（index 19）不预取", w.shouldLoadMore(19))
        assertTrue("最后一行（index 20..23）触发追加", w.shouldLoadMore(20))
        assertTrue(w.shouldLoadMore(23))

        // 预先多缓冲 1 行：倒数第二行也触发
        assertTrue(w.shouldLoadMore(16, prefetchRows = 2))
        assertFalse(w.shouldLoadMore(15, prefetchRows = 2))

        // 到底后永不追加
        val done = BatchWindow(374, 374)
        assertFalse(done.shouldLoadMore(373))
        assertFalse(done.shouldLoadMore(0))

        // 不预取（prefetchRows = 0）：只有越过已加载末尾才判定为 true
        assertFalse(w.shouldLoadMore(23, prefetchRows = 0))
        assertTrue(w.shouldLoadMore(24, prefetchRows = 0))
    }

    @Test
    fun ensureGrowsWindowToCoverRestoredFocus() {
        val w = BatchWindow.initial(374)
        assertEquals(24, w.ensure(1).loadedCount)
        assertEquals(24, w.ensure(24).loadedCount)
        // 按批向上取整：25 → 48，200 → 216
        assertEquals(48, w.ensure(25).loadedCount)
        assertEquals(216, w.ensure(200).loadedCount)
        // 不超过 total
        assertEquals(374, w.ensure(374).loadedCount)
        assertEquals(374, w.ensure(999).loadedCount)
        // 小集合
        val small = BatchWindow.initial(10)
        assertEquals(10, small.ensure(10).loadedCount)
        assertEquals(10, small.ensure(50).loadedCount)
    }
}
