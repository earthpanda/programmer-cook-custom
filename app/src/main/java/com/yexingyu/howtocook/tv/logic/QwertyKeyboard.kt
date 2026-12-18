package com.yexingyu.howtocook.tv.logic

/** 26 键键盘按键类型：字母键 / 空格 / 删除 / 清空。 */
enum class QwertyKeyKind { LETTER, SPACE, DELETE, CLEAR }

/** 一个按键：字母键带 [letter]（大写 A–Z）；功能键（空格 / 删除 / 清空）[letter] = null。 */
data class QwertyKey(
    val label: String,
    val kind: QwertyKeyKind,
    val letter: Char? = null,
)

/**
 * 搜索页 26 键 QWERTY 字母键盘（纯 Kotlin，可单测）：
 * - 三行字母：QWERTYUIOP / ASDFGHJKL / ZXCVBNM；
 * - 功能行：[空格] [删除] [清空]；
 * - A–Z 每个字母恰好出现一次（[letters]），共 26 + 3 = 29 个键；
 * - 方向键目标用纯函数给出，Activity 只负责把目标键映射成 View：
 *   [upTarget] 返回 null = 已在最上行（焦点交给上方结果 / 热门区）；
 *   [downTarget] 返回 null = 已在功能行（原地停住）；
 *   [leftTarget] / [rightTarget] 返回 null = 行首 / 行尾（Activity 在行尾接热门词 chip 或原地停住）。
 */
object QwertyKeyboard {
    val rows: List<List<QwertyKey>> = listOf(
        "QWERTYUIOP".map { letterKey(it) },
        "ASDFGHJKL".map { letterKey(it) },
        "ZXCVBNM".map { letterKey(it) },
        listOf(
            QwertyKey("空格", QwertyKeyKind.SPACE),
            QwertyKey("删除", QwertyKeyKind.DELETE),
            QwertyKey("清空", QwertyKeyKind.CLEAR),
        ),
    )

    val allKeys: List<QwertyKey> = rows.flatten()
    val letterKeys: List<QwertyKey> = rows.take(3).flatten()
    val functionKeys: List<QwertyKey> = rows[3]

    /** 26 个字母（键盘顺序：Q W E R T Y U I O P A S D F G H J K L Z X C V B N M）。 */
    val letters: List<Char> = letterKeys.map { it.letter!! }

    /** 初始焦点键：左上角 Q。 */
    val initialKey: QwertyKey get() = rows[0][0]

    fun letterKey(ch: Char): QwertyKey {
        val upper = ch.uppercaseChar()
        return QwertyKey(upper.toString(), QwertyKeyKind.LETTER, upper)
    }

    /** 键在布局里的位置 (行, 列)，未知键返回 null。 */
    fun positionOf(key: QwertyKey): Pair<Int, Int>? {
        rows.forEachIndexed { r, row ->
            val c = row.indexOf(key)
            if (c >= 0) return r to c
        }
        return null
    }

    fun keyAt(row: Int, col: Int): QwertyKey? = rows.getOrNull(row)?.getOrNull(col)

    /** ↑：同列对齐到上一行；最上行（Q 行）返回 null → 焦点去上方结果 / 热门区。 */
    fun upTarget(key: QwertyKey): QwertyKey? {
        val (r, c) = positionOf(key) ?: return null
        if (r == 0) return null
        val prev = rows[r - 1]
        return prev[c.coerceAtMost(prev.lastIndex)]
    }

    /**
     * ↓：同列对齐到下一行；第三行（ZXCVBNM，7 列）按列区间落到功能行
     * （Z/X/C → 空格，V/B/N → 删除，M → 清空）；功能行返回 null → 原地停住。
     */
    fun downTarget(key: QwertyKey): QwertyKey? {
        val (r, c) = positionOf(key) ?: return null
        return when (r) {
            0 -> rows[1][c.coerceAtMost(rows[1].lastIndex)]
            1 -> rows[2][c.coerceAtMost(rows[2].lastIndex)]
            2 -> functionForColumn(c)
            3 -> null
            else -> null
        }
    }

    /** 第三行（ZXCVBNM）列号 → 功能行按键：Z/X/C → 空格，V/B/N → 删除，M → 清空。 */
    fun functionForColumn(col: Int): QwertyKey = when (col) {
        in 0..2 -> functionKeys[0]
        in 3..5 -> functionKeys[1]
        else -> functionKeys[2]
    }

    /** ←：行内左移；行首返回 null（原地停住）。 */
    fun leftTarget(key: QwertyKey): QwertyKey? {
        val (r, c) = positionOf(key) ?: return null
        return if (c == 0) null else rows[r][c - 1]
    }

    /** →：行内右移；行尾返回 null（Activity 接该行行尾的热门词 chip，没有则原地停住）。 */
    fun rightTarget(key: QwertyKey): QwertyKey? {
        val (r, c) = positionOf(key) ?: return null
        val row = rows[r]
        return if (c >= row.lastIndex) null else row[c + 1]
    }
}
