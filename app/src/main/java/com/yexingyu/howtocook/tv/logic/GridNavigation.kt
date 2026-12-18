package com.yexingyu.howtocook.tv.logic

/**
 * 4 列连续网格（分类 / 收藏 / 最近）方向键目标位置计算（纯 Kotlin，可单测）：
 * - 上下键整行移动（±[columns]）；到达已加载/全部数据的第一行或最后一行时返回 [NONE]，
 *   由调用方决定（第一行 ↑ 交给筛选 chip；最后一行 ↓ 原地停住，不再被系统焦点搜索带到侧栏）；
 * - 左右键只做行内移动；行首 / 行尾返回 [NONE]（行首 ← 可交回侧栏；行尾 → 原地停住，不跨区跳到右上搜索 chip）。
 *
 * 返回的是「在完整列表 [total] 中的目标索引」；调用方（ContinuousRecipeGrid）负责在目标超出已加载窗口时
 * 先追加数据再聚焦。
 */
object GridNavigation {

    /** 没有可移动目标（边界）。 */
    const val NONE = -1

    /** 第几列（0 起）。 */
    fun columnOf(index: Int, columns: Int = BatchWindow.COLUMNS): Int =
        if (columns <= 0 || index < 0) 0 else index % columns

    /**
     * 上下移动：delta = +1 下一行 / -1 上一行。
     * 越界（第一行再 ↑ / 最后一行再 ↓）返回 [NONE]。
     */
    fun verticalTarget(
        current: Int,
        total: Int,
        delta: Int,
        columns: Int = BatchWindow.COLUMNS,
    ): Int {
        if (total <= 0 || columns <= 0 || delta == 0) return NONE
        if (current !in 0 until total) return NONE
        val target = current + delta * columns
        return if (target in 0 until total) target else NONE
    }

    /**
     * 左右移动：delta = +1 右 / -1 左。
     * 不跨行：行尾再 → / 行首再 ←（以及末行不足 4 项时最后一格的 →）返回 [NONE]。
     */
    fun horizontalTarget(
        current: Int,
        total: Int,
        delta: Int,
        columns: Int = BatchWindow.COLUMNS,
    ): Int {
        if (total <= 0 || columns <= 0 || delta == 0) return NONE
        if (current !in 0 until total) return NONE
        if (delta > 0) {
            if (columnOf(current, columns) == columns - 1) return NONE
            val target = current + 1
            return if (target in 0 until total) target else NONE
        }
        if (columnOf(current, columns) == 0) return NONE
        return current - 1
    }
}
