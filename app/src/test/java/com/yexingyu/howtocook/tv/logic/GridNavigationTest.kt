package com.yexingyu.howtocook.tv.logic

import org.junit.Assert.assertEquals
import org.junit.Test

/** 4 列连续网格方向键目标位置单测（0.2.3 主盒复验：↓ 跳侧栏 / → 跳搜索 chip 的修复）。 */
class GridNavigationTest {

    @Test
    fun verticalTargetMovesWholeRow() {
        // 374 条：从第 1 行任一列 ↓ 到下一行同列
        assertEquals(4, GridNavigation.verticalTarget(0, 374, +1))
        assertEquals(7, GridNavigation.verticalTarget(3, 374, +1))
        // 从第 2 行 ↑ 回第 1 行
        assertEquals(0, GridNavigation.verticalTarget(4, 374, -1))
        assertEquals(3, GridNavigation.verticalTarget(7, 374, -1))
        // 连续 ↓ 20 次始终落在同列（不跳列 / 不跳区）
        var pos = 0
        repeat(20) {
            pos = GridNavigation.verticalTarget(pos, 374, +1)
            assertEquals(0, pos % 4)
        }
        assertEquals(80, pos)
    }

    @Test
    fun verticalTargetReturnsNoneAtTopAndBottom() {
        // 第 1 行再 ↑ → 无目标（调用方交给筛选 chip）
        for (i in 0..3) assertEquals(GridNavigation.NONE, GridNavigation.verticalTarget(i, 374, -1))
        // 最后一行（索引 372、373）再 ↓ → 无目标（原地停住，不再跳到侧栏）
        assertEquals(GridNavigation.NONE, GridNavigation.verticalTarget(372, 374, +1))
        assertEquals(GridNavigation.NONE, GridNavigation.verticalTarget(373, 374, +1))
        // 倒数第 2 行（368..371）↓ → 最后一行同列（372..373 两格；371 列 3 越界）
        assertEquals(372, GridNavigation.verticalTarget(368, 374, +1))
        assertEquals(373, GridNavigation.verticalTarget(369, 374, +1))
        assertEquals(GridNavigation.NONE, GridNavigation.verticalTarget(371, 374, +1))
        assertEquals(368, GridNavigation.verticalTarget(372, 374, -1))
        // 只有 2 项（1 行）时上下都没有目标
        assertEquals(GridNavigation.NONE, GridNavigation.verticalTarget(0, 2, +1))
        assertEquals(GridNavigation.NONE, GridNavigation.verticalTarget(1, 2, -1))
        // 空列表 / 非法输入
        assertEquals(GridNavigation.NONE, GridNavigation.verticalTarget(0, 0, +1))
        assertEquals(GridNavigation.NONE, GridNavigation.verticalTarget(0, 374, 0))
        assertEquals(GridNavigation.NONE, GridNavigation.verticalTarget(-1, 374, +1))
        assertEquals(GridNavigation.NONE, GridNavigation.verticalTarget(374, 374, +1))
    }

    @Test
    fun horizontalTargetStaysInsideRow() {
        // 行内右移 / 左移
        assertEquals(1, GridNavigation.horizontalTarget(0, 374, +1))
        assertEquals(2, GridNavigation.horizontalTarget(3, 374, -1))
        // 行尾再 → → 无目标（不再跳到右上「搜索」chip）
        assertEquals(GridNavigation.NONE, GridNavigation.horizontalTarget(3, 374, +1))
        assertEquals(GridNavigation.NONE, GridNavigation.horizontalTarget(7, 374, +1))
        // 行首再 ← → 无目标（可回侧栏）
        assertEquals(GridNavigation.NONE, GridNavigation.horizontalTarget(4, 374, -1))
        assertEquals(GridNavigation.NONE, GridNavigation.horizontalTarget(0, 374, -1))
        // 末行不足 4 项：374 % 4 = 2 → 索引 372（列 0）、373（列 1）
        assertEquals(373, GridNavigation.horizontalTarget(372, 374, +1))
        assertEquals(GridNavigation.NONE, GridNavigation.horizontalTarget(373, 374, +1))
        assertEquals(372, GridNavigation.horizontalTarget(373, 374, -1))
        // 单列 / 空列表
        assertEquals(GridNavigation.NONE, GridNavigation.horizontalTarget(0, 1, +1))
        assertEquals(GridNavigation.NONE, GridNavigation.horizontalTarget(0, 0, +1))
    }

    @Test
    fun columnOfWorks() {
        assertEquals(0, GridNavigation.columnOf(0))
        assertEquals(3, GridNavigation.columnOf(3))
        assertEquals(0, GridNavigation.columnOf(4))
        assertEquals(1, GridNavigation.columnOf(373))
        assertEquals(0, GridNavigation.columnOf(0, columns = 3))
        assertEquals(2, GridNavigation.columnOf(8, columns = 3))
    }
}
