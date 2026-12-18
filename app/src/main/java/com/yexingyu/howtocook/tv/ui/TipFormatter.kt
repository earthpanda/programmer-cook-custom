package com.yexingyu.howtocook.tv.ui

import com.yexingyu.howtocook.tv.data.Tip
import com.yexingyu.howtocook.tv.logic.StepHighlighter

/** 技巧正文的一行样式（TipActivity 只读渲染用）。 */
enum class TipLineStyle { HEADING, SUBHEADING, BODY, BULLET, CODE, TABLE }

/** 技巧正文的一行：纯文本 + 样式（文本已清洗，不含 Markdown 符号 / HTML 实体）。 */
data class TipLine(val text: String, val style: TipLineStyle)

/**
 * 厨房技巧（`tips.json` 19 篇）正文与摘要的清洗纯函数（无 Android 依赖，JVM 单测可直接跑）：
 * - 复用 [StepHighlighter.stripMarkdown] 去掉 `[文字](链接)` / `**强调**`，再去掉反引号 `` ` ``；
 * - **HTML 实体解码**（0.4.0 修复：`&deg;` 原样显示成「120&deg;C」）：`&deg;` → `°`、`&nbsp;` → 空格、
 *   `&amp;` `&lt;` `&gt;` `&quot;` `&#39;` 等常见命名实体 + `&#123;` / `&#x1F600;` 数字实体单趟解码；
 *   不认识的实体与合法的裸 `&`（如「A & B」「5/9 *(F - 32)」）原样保留，不做二次解码（`&amp;lt;` → `&lt;`）；
 * - Markdown 引用块前缀 `> `（含多级 `>>`）、GitHub 提示标记 `[!Note]` / `[!Warning]`（→ 提示： / 注意：）、
 *   脚注引用 `[^1]` 与脚注定义 `^1:` 前缀一并清掉，避免原始 Markdown 符号出现在界面上；
 * - Markdown 表格（`table` 块）逐行拆成「单元格 · 单元格」，丢弃 `:---:` 分隔行与空行；
 * - `ul` / `ol` 列表逐条成行（有序列表带 `1.` 前缀）；`img` 块不做图片渲染，直接跳过。
 */
object TipFormatter {

    /** 形如 `&deg;` / `&#176;` / `&#x6E29;` 的实体（裸 `&` 不匹配，不会误伤）。 */
    private val ENTITY_REGEX = Regex("&(#[xX][0-9a-fA-F]{1,6}|#[0-9]{1,7}|[a-zA-Z][a-zA-Z0-9]{1,31});")

    /** 常见命名实体 → 字符（小写键；未知实体原样保留）。 */
    private val NAMED_ENTITIES: Map<String, String> = mapOf(
        "amp" to "&",
        "lt" to "<",
        "gt" to ">",
        "quot" to "\"",
        "apos" to "'",
        "nbsp" to " ",
        "deg" to "°",
        "hellip" to "…",
        "mdash" to "—",
        "ndash" to "–",
        "lsquo" to "‘",
        "rsquo" to "’",
        "ldquo" to "“",
        "rdquo" to "”",
        "middot" to "·",
        "bull" to "•",
        "times" to "×",
        "divide" to "÷",
        "plusmn" to "±",
        "minus" to "−",
        "copy" to "©",
        "reg" to "®",
        "trade" to "™",
        "laquo" to "«",
        "raquo" to "»",
        "sup2" to "²",
        "sup3" to "³",
        "frac12" to "½",
        "ensp" to " ",
        "emsp" to " ",
        "thinsp" to " ",
        "zwnj" to "",
        "zwj" to "",
        "shy" to "",
    )

    private val QUOTE_PREFIX_REGEX = Regex("^>+\\s*")
    private val ALERT_NOTE_REGEX = Regex("\\[!(?i:note|tip|important)\\]")
    private val ALERT_WARN_REGEX = Regex("\\[!(?i:warning|caution)\\]")
    private val FOOTNOTE_REF_REGEX = Regex("\\[\\^[^\\]\\s]+\\]")
    private val FOOTNOTE_DEF_REGEX = Regex("^\\^\\d+:\\s*")

    /** 把一篇技巧的 blocks 转成可直接渲染的行列表（标题 / 小标题 / 正文 / 列表 / 代码块 / 表格行）。 */
    fun lines(tip: Tip): List<TipLine> {
        val out = ArrayList<TipLine>()
        tip.blocks.forEach { block ->
            when (block.type) {
                "h2" -> block.text?.let { out += TipLine(cleanInline(it), TipLineStyle.HEADING) }
                "h3" -> block.text?.let { out += TipLine(cleanInline(it), TipLineStyle.SUBHEADING) }
                "ul" -> block.items.forEach { item ->
                    val text = cleanInline(item)
                    if (text.isNotEmpty()) out += TipLine("· $text", TipLineStyle.BULLET)
                }
                "ol" -> block.items.forEachIndexed { index, item ->
                    val text = cleanInline(item)
                    if (text.isNotEmpty()) out += TipLine("${index + 1}. $text", TipLineStyle.BULLET)
                }
                "code" -> block.text?.let { text ->
                    val cleaned = cleanInline(text)
                    if (cleaned.isNotEmpty()) out += TipLine(cleaned, TipLineStyle.CODE)
                }
                "table" -> tableLines(block.text).forEach { out += TipLine(it, TipLineStyle.TABLE) }
                "img" -> Unit
                else -> block.text?.let { text ->
                    val cleaned = cleanInline(text)
                    if (cleaned.isNotEmpty()) out += TipLine(cleaned, TipLineStyle.BODY)
                }
            }
        }
        return out
    }

    /**
     * 行内清洗：去反引号 + Markdown 链接 / 强调 / 引用块前缀 / 提示标记 / 脚注 + **HTML 实体解码** + 折叠空白与换行。
     * 摘要（首页「今日小技巧」卡）、标题、正文（TipActivity）都走这一条路径，保证不会再把 `&deg;` 直接显示出来。
     */
    fun cleanInline(raw: String): String {
        if (raw.isEmpty()) return ""
        val noCode = raw.replace("`", "")
        val stripped = StepHighlighter.stripMarkdown(noCode)
        val decoded = decodeHtmlEntities(stripped)
        val sb = StringBuilder(decoded.length)
        decoded.lineSequence().forEach { line ->
            var t = line.trim()
            // Markdown 引用块 `>` / `>>` 前缀与 GitHub 提示标记（[!Note] → 提示： / [!Warning] → 注意：）
            t = t.replace(QUOTE_PREFIX_REGEX, "")
            t = t.replace(ALERT_NOTE_REGEX, "提示：")
            t = t.replace(ALERT_WARN_REGEX, "注意：")
            // 脚注引用 [^1] 与脚注定义前缀 `^1:`
            t = t.replace(FOOTNOTE_REF_REGEX, "")
            t = t.replace(FOOTNOTE_DEF_REGEX, "")
            t = t.trim()
            if (t.isEmpty()) return@forEach
            if (sb.isNotEmpty()) sb.append(' ')
            sb.append(t)
        }
        return sb.toString().replace(Regex("[ \\t]+"), " ").trim()
    }

    /**
     * HTML 实体单趟解码（纯 Kotlin，不依赖 `Html.fromHtml`，不会把标签 / 换行吃掉）：
     * - 命名实体（`&deg;` `&nbsp;` `&amp;` `&lt;` `&gt;` `&quot;` `&apos;` `&#39;` …）→ 对应字符；
     * - 数字实体 `&#176;` / `&#x6E29;` → 码点字符（非法码点 / 代理区原样保留）；
     * - 不认识的 `&xxx;` 与合法的裸 `&` 原样保留（只替换一次，`&amp;lt;` → `&lt;`）。
     */
    fun decodeHtmlEntities(text: String): String {
        if (!text.contains('&')) return text
        return ENTITY_REGEX.replace(text) { match ->
            val body = match.groupValues[1]
            when {
                body.startsWith("#x", ignoreCase = true) ->
                    codePointToString(body.substring(2).toIntOrNull(16)) ?: match.value
                body.startsWith("#") ->
                    codePointToString(body.substring(1).toIntOrNull()) ?: match.value
                else -> NAMED_ENTITIES[body.lowercase()] ?: match.value
            }
        }
    }

    private fun codePointToString(codePoint: Int?): String? {
        if (codePoint == null) return null
        if (codePoint <= 0 || codePoint > 0x10FFFF) return null
        if (codePoint in 0xD800..0xDFFF) return null
        return String(Character.toChars(codePoint))
    }

    /** Markdown 表格 → 每行一条「单元格 · 单元格」；分隔行（`---` / `:---:`）与空行丢弃。 */
    fun tableLines(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        val sepRegex = Regex("^:?-{2,}:?$")
        val rows = ArrayList<List<String>>()
        raw.lineSequence().forEach { line ->
            val trimmed = line.trim()
            if (!trimmed.contains('|')) return@forEach
            val cells = trimmed.trim('|').split('|').map { cleanInline(it) }
            if (cells.all { it.isEmpty() }) return@forEach
            if (cells.all { it.isEmpty() || sepRegex.matches(it) }) return@forEach
            rows += cells
        }
        return rows.map { it.joinToString(" · ") }
    }

    /** 清洗后正文的纯文本（单测 / 摘要用）：各行用换行连接。 */
    fun plainText(tip: Tip): String = lines(tip).joinToString("\n") { it.text }
}
