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
 *   [leftTarget] / [rightTarget] 返回 null = 行首 / 行尾（原地停住；键盘区只含按键，热门搜索只在未输入时显示在上半屏）。
 * - 布局几何（[QwertyLayout]）：字母三行每行以屏幕中心线为轴水平居中（阶梯对称式），功能行居中；整块键盘居中置底。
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

    /** →：行内右移；行尾返回 null（Activity 原地停住）。 */
    fun rightTarget(key: QwertyKey): QwertyKey? {
        val (r, c) = positionOf(key) ?: return null
        val row = rows[r]
        return if (c >= row.lastIndex) null else row[c + 1]
    }
}

/**
 * 键盘几何（v0.3.1「阶梯对称式」居中置底，纯函数可单测；Activity 按这些数值布局）：
 * - 字母三行 QWERTYUIOP(10) / ASDFGHJKL(9) / ZXCVBNM(7)：每行以屏幕中心线（960 设计 dp 宽时 x=480）为轴水平居中，
 *   等价于传统 QWERTY 阶梯缩进：
 *   行左缩进 = (maxRowKeys - rowKeys) / 2 × (keyW + gap) → 第 1 行 0、第 2 行 35.5、第 3 行 106.5 设计 dp
 *   （第 2 行相对第 1 行缩进半键、第 3 行再向内 1 键）；左右对称、整体居中，不靠左；
 * - 功能行（空格 210 / 删除 105 / 清空 105 + 两个 5 间隙 = 430 设计 dp）同样居中：缩进 (705 − 430) / 2 = 137.5；
 * - 键宽 66 / 键距 5 / 键高 46 / 行距 5 与旧版一致；最宽行 705 ≤ 有效内容宽（960 − 2×48 安全边距 = 864），
 *   行两侧留有 ≥ 79.5 设计 dp 空余，焦点环（外扩 2–3dp）与放大 1.05× 不会被屏幕边缘或容器裁切；
 * - 整块键盘在页面底部（结果区 weight=1 撑满上方，键盘跟在后面贴底）水平居中。
 */
object QwertyLayout {
    const val KEY_WIDTH_DP = 66f
    const val KEY_GAP_DP = 5f
    const val KEY_HEIGHT_DP = 46f
    const val ROW_GAP_DP = 5f
    const val SPACE_KEY_WIDTH_DP = 210f
    const val FUNCTION_KEY_WIDTH_DP = 105f

    /** 设计画布宽（960 设计 dp；屏幕中心线 x = 480）。 */
    const val DESIGN_SCREEN_WIDTH_DP = 960f

    /** 最宽行键数（第 1 行 10 键）——阶梯缩进与整体居中的基准。 */
    val MAX_LETTER_KEYS: Int = QwertyKeyboard.rows.take(3).maxOf { it.size }

    /** 各行键数：[10, 9, 7, 3]（三行字母 + 功能行）。 */
    val ROW_KEY_COUNTS: List<Int> get() = QwertyKeyboard.rows.map { it.size }

    /** 单键宽（设计 dp）：字母键 66；功能行空格 210、删除/清空 105。 */
    fun keyWidthDp(key: QwertyKey, rowIndex: Int): Float = if (rowIndex < 3) {
        KEY_WIDTH_DP
    } else if (key.kind == QwertyKeyKind.SPACE) {
        SPACE_KEY_WIDTH_DP
    } else {
        FUNCTION_KEY_WIDTH_DP
    }

    /** 行总宽（设计 dp）：Σ键宽 + (n−1)×键距。 */
    fun rowWidthDp(rowIndex: Int): Float {
        val keys = QwertyKeyboard.rows.getOrNull(rowIndex) ?: return 0f
        if (keys.isEmpty()) return 0f
        return keys.sumOf { keyWidthDp(it, rowIndex).toDouble() }.toFloat() + KEY_GAP_DP * (keys.size - 1)
    }

    /** 最宽行宽（第 1 行 10 键 = 705 设计 dp）：整块键盘的居中宽度基准。 */
    fun maxRowWidthDp(): Float = rowWidthDp(0)

    /**
     * 行左缩进（设计 dp，相对整块键盘左缘）= (最宽行宽 − 本行宽) / 2；
     * 字母行等价于 (maxRowKeys − rowKeys) / 2 × (keyW + gap)：0 / 35.5 / 106.5；功能行 137.5。
     */
    fun rowLeftInsetDp(rowIndex: Int): Float = (maxRowWidthDp() - rowWidthDp(rowIndex)) / 2f

    /** 字母行阶梯缩进公式（供单测对照）。 */
    fun letterRowInsetFormulaDp(rowIndex: Int): Float {
        val keys = QwertyKeyboard.rows[rowIndex].size
        return (MAX_LETTER_KEYS - keys) / 2f * (KEY_WIDTH_DP + KEY_GAP_DP)
    }

    /** 整块键盘左缘在屏幕上的 x（设计 dp）：(960 − 705) / 2 = 127.5（水平居中）。 */
    fun keyboardLeftOnScreenDp(): Float = (DESIGN_SCREEN_WIDTH_DP - maxRowWidthDp()) / 2f

    /** 某行左缘在屏幕上的 x（设计 dp）。 */
    fun rowLeftOnScreenDp(rowIndex: Int): Float = keyboardLeftOnScreenDp() + rowLeftInsetDp(rowIndex)

    /** 某行右缘在屏幕上的 x（设计 dp）。 */
    fun rowRightOnScreenDp(rowIndex: Int): Float = rowLeftOnScreenDp(rowIndex) + rowWidthDp(rowIndex)

    /** 某行中点在屏幕上的 x（设计 dp）——所有行都应等于屏幕中心 480。 */
    fun rowCenterOnScreenDp(rowIndex: Int): Float = (rowLeftOnScreenDp(rowIndex) + rowRightOnScreenDp(rowIndex)) / 2f

    /** 某键中心在屏幕上的 x（设计 dp）。 */
    fun keyCenterOnScreenDp(rowIndex: Int, colIndex: Int): Float {
        val keys = QwertyKeyboard.rows.getOrNull(rowIndex) ?: return 0f
        val key = keys.getOrNull(colIndex) ?: return 0f
        var left = rowLeftOnScreenDp(rowIndex)
        for (i in 0 until colIndex) left += keyWidthDp(keys[i], rowIndex) + KEY_GAP_DP
        return left + keyWidthDp(key, rowIndex) / 2f
    }
}
