package com.yexingyu.howtocook.tv.ui

import android.graphics.Rect
import android.view.KeyEvent
import android.view.View

/**
 * vc64（HTC-20261229-FOCUS-HORIZONTAL）：全站 D-pad 左右方向键水平带守卫。
 *
 * 规则：
 * - LEFT / RIGHT 只允许在当前同一水平带（垂直投影重叠至少达较矮控件高度的一半）内移动；
 * - 无同水平邻居时原地停住并消费按键，绝不垂直跳行/跳列、不回绕、不跳顶栏、不触发纵向滚动；
 * - UP / DOWN 语义不变。
 */
object HorizontalFocusGuard {

    /** 候选矩形（纯 Kotlin 数据结构，便于单测）。 */
    data class BandRect(
        val left: Int,
        val top: Int,
        val right: Int,
        val bottom: Int,
    ) {
        val centerX: Int get() = (left + right) / 2
        val centerY: Int get() = (top + bottom) / 2
    }

    fun isHorizontalKey(keyCode: Int): Boolean =
        keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT

    /**
     * 判定两个控件是否处于同一水平带：垂直重叠高度 >= 较矮控件高度的 50%。
     */
    fun isSameHorizontalBand(fromTop: Int, fromBottom: Int, toTop: Int, toBottom: Int): Boolean {
        val fromH = fromBottom - fromTop
        val toH = toBottom - toTop
        val minH = minOf(fromH, toH)
        if (minH <= 0) return false
        val overlap = minOf(fromBottom, toBottom) - maxOf(fromTop, toTop)
        return overlap * 2 >= minH
    }

    /**
     * 纯函数：在候选列表中寻找同一水平带内最近的左/右邻居索引，无则返回 null（原地停住）。
     */
    fun findSameRowNeighborIndex(from: BandRect, candidates: List<BandRect>, moveRight: Boolean): Int? {
        var bestIdx: Int? = null
        var bestDx = Int.MAX_VALUE
        var bestDy = Int.MAX_VALUE
        candidates.forEachIndexed { index, rect ->
            if (!isSameHorizontalBand(from.top, from.bottom, rect.top, rect.bottom)) return@forEachIndexed
            val inDirection = if (moveRight) {
                rect.centerX > from.centerX && rect.left >= from.left
            } else {
                rect.centerX < from.centerX && rect.right <= from.right
            }
            if (!inDirection) return@forEachIndexed
            val dx = if (moveRight) {
                (rect.left - from.right).coerceAtLeast(0)
            } else {
                (from.left - rect.right).coerceAtLeast(0)
            }
            val dy = kotlin.math.abs(rect.centerY - from.centerY)
            if (dx < bestDx || (dx == bestDx && dy < bestDy)) {
                bestDx = dx
                bestDy = dy
                bestIdx = index
            }
        }
        return bestIdx
    }

    /** 判定两个已布局的 Android View 是否在同一水平带（按窗口坐标）。 */
    fun isSameHorizontalBand(from: View, to: View): Boolean {
        val a = windowRect(from) ?: return false
        val b = windowRect(to) ?: return false
        return isSameHorizontalBand(a.top, a.bottom, b.top, b.bottom)
    }

    /** 为同一水平行的可见可聚焦控件写入严格左右链，首尾钳位到自身。 */
    fun wireHorizontalRow(views: List<View>) {
        val focusable = views.filter { it.visibility == View.VISIBLE && it.isFocusable }
        focusable.forEach { v ->
            if (v.id == View.NO_ID) v.id = View.generateViewId()
        }
        focusable.forEachIndexed { index, v ->
            v.nextFocusLeftId = if (index > 0) focusable[index - 1].id else v.id
            v.nextFocusRightId = if (index < focusable.lastIndex) focusable[index + 1].id else v.id
        }
    }

    /** 单项独占一行时锁定左右到自身（无同水平邻居原地停住）。 */
    fun lockHorizontalSelf(view: View) {
        if (view.id == View.NO_ID) view.id = View.generateViewId()
        view.nextFocusLeftId = view.id
        view.nextFocusRightId = view.id
    }

    /**
     * 兜底拦截未被控件 OnKeyListener 消费的 LEFT/RIGHT：
     * 仅当 focusSearch 结果与当前焦点在同一水平带时才移动焦点，否则原地停住并消费按键（return true）。
     */
    fun handleUnconsumedHorizontalKey(currentFocus: View?, keyCode: Int): Boolean {
        if (!isHorizontalKey(keyCode)) return false
        val current = currentFocus ?: return false
        val direction = if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) View.FOCUS_LEFT else View.FOCUS_RIGHT
        val next = current.focusSearch(direction)
        if (next != null && next !== current && isSameHorizontalBand(current, next)) {
            next.requestFocus()
        }
        return true
    }

    private fun windowRect(view: View): Rect? {
        if (!view.isAttachedToWindow || view.width <= 0 || view.height <= 0) return null
        val loc = IntArray(2)
        view.getLocationInWindow(loc)
        return Rect(loc[0], loc[1], loc[0] + view.width, loc[1] + view.height)
    }
}
