package com.yexingyu.howtocook.tv.logic

/**
 * 搜索页输入缓冲（26 键键盘用，纯 Kotlin 可单测）：
 * - 字母键：追加大写字母；若当前是热门词等含非 ASCII 的文本，先清空再输入（避免「酸梅汤a」这种无效串）；
 * - 空格：非空且末尾不是空格才追加（不产生开头 / 连续空格；空格分隔多个词，查询按 AND 求交）；
 * - 删除：删最后一个字符；清空：清空；[set] 用于热门词 chip 直接填入。
 */
class SearchInput {
    private val buffer = StringBuilder()

    val value: String get() = buffer.toString()
    val isEmpty: Boolean get() = buffer.isEmpty()
    val isBlank: Boolean get() = value.isBlank()

    fun appendLetter(ch: Char) {
        if (!ch.isLetter()) return
        if (buffer.any { it.code >= 0x80 }) buffer.clear()
        buffer.append(ch.uppercaseChar())
    }

    fun appendSpace() {
        if (buffer.isNotEmpty() && buffer.last() != ' ') buffer.append(' ')
    }

    fun delete() {
        if (buffer.isNotEmpty()) buffer.deleteCharAt(buffer.length - 1)
    }

    fun clear() {
        buffer.clear()
    }

    fun set(value: String) {
        buffer.clear()
        buffer.append(value.trim())
    }
}
