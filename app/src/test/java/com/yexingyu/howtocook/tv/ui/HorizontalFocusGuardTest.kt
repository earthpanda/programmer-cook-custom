package com.yexingyu.howtocook.tv.ui

import com.yexingyu.howtocook.tv.ui.HorizontalFocusGuard.BandRect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** vc64（HTC-20261229-FOCUS-HORIZONTAL）：水平带判定与同行邻居查找纯函数单测。 */
class HorizontalFocusGuardTest {

    @Test
    fun sameHorizontalBandRequiresAtLeastHalfHeightOverlap() {
        // 完全同行
        assertTrue(HorizontalFocusGuard.isSameHorizontalBand(100, 200, 100, 200))
        // 轻微高低差但重叠 >= 50%
        assertTrue(HorizontalFocusGuard.isSameHorizontalBand(100, 200, 140, 240))
        // 小按钮嵌套在高卡片的同一水平带内（较矮控件高度 48，重叠 48 >= 24）
        assertTrue(HorizontalFocusGuard.isSameHorizontalBand(100, 300, 160, 208))
        // 相邻上下两行（无重叠）
        assertFalse(HorizontalFocusGuard.isSameHorizontalBand(100, 200, 210, 310))
        // 仅擦边重叠 20px < 50px（较矮控件高 100）
        assertFalse(HorizontalFocusGuard.isSameHorizontalBand(100, 200, 180, 280))
        // 零高保护
        assertFalse(HorizontalFocusGuard.isSameHorizontalBand(100, 100, 100, 200))
    }

    @Test
    fun findSameRowNeighborIgnoresOtherRowsAndStopsAtBoundary() {
        val row1Col0 = BandRect(80, 100, 300, 200)
        val row1Col1 = BandRect(320, 100, 540, 200)
        val row2Col0 = BandRect(80, 240, 300, 340)
        val row2Col2 = BandRect(560, 240, 780, 340)
        val all = listOf(row1Col0, row1Col1, row2Col0, row2Col2)

        // 第 1 行第 0 列向右 → 第 1 行第 1 列
        assertEquals(1, HorizontalFocusGuard.findSameRowNeighborIndex(row1Col0, all, moveRight = true))
        // 第 1 行第 1 列向右 → 无同行邻居（绝不跳到第 2 行第 2 列）
        assertNull(HorizontalFocusGuard.findSameRowNeighborIndex(row1Col1, all, moveRight = true))
        // 第 1 行第 0 列向左 → 无同行邻居（绝不回绕/跳行）
        assertNull(HorizontalFocusGuard.findSameRowNeighborIndex(row1Col0, all, moveRight = false))
        // 第 2 行第 2 列向左 → 第 2 行第 0 列
        assertEquals(2, HorizontalFocusGuard.findSameRowNeighborIndex(row2Col2, all, moveRight = false))
    }
}
