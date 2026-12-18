package com.yexingyu.howtocook.tv.logic

/**
 * 一段文本 + 是否需要高亮（时间 / 火候关键词）+ 是否来自 markdown 强调（`**x**` / `*x*`）。
 * 强调段在 UI 上渲染为加粗 + 橙色，且**不包含**原 markdown 星号。
 */
data class StepSpan(
    val text: String,
    val highlight: Boolean,
    val emphasis: Boolean = false,
)

/**
 * 步骤关键词高亮（时间 / 火候）与 markdown 清洗 / 强调处理，纯 Kotlin 便于单测：
 * - 时间表达（「10 分钟」「5-7 分钟」「30 分钟」「30 秒」「1 小时」「两分钟」）与火候词（「中火」「大火收汁」「关火」…）→ highlight；
 * - markdown 链接 `[文字](链接)` / 图片 `![说明](路径)` → 清洗为可读文本（见 [cleanLinks]；不改原始数据）；
 * - markdown 强调 `**加粗**` 或 `*强调*` → 去掉星号并标记 emphasis（`*` 两侧紧贴非空白才当成强调，
 *   像「份数 * 5」「1cm * 1cm」这类乘法星号原样保留）；
 * - [spans] 拼接 == [stripMarkdown]（去掉链接 / 图片 markdown 与强调标记后的文本）。
 */
object StepHighlighter {
    private val KEYWORD_REGEX = Regex(
        listOf(
            """\d+(?:\.\d+)?(?:\s*[-–—~～到至]\s*\d+(?:\.\d+)?)?\s*个?\s*(?:小时|分钟|秒钟?|秒)""",
            """[零一二两三四五六七八九十半几]+个?\s*(?:小时|分钟|秒钟?|秒)""",
            """转大火|转小火|开大火|开小火|大火收汁|中大火|中小火|中火|大火|小火|文火|微火|关火""",
        ).joinToString("|"),
    )

    /** `**强调**`（内容非空白开头/结尾）或 `*强调*`（星号后不能是空白，避免误伤「份数 * 5」这类乘法）。 */
    private val EMPHASIS_REGEX = Regex("""\*\*(?=\S)(.+?)(?<=\S)\*\*|\*(?!\s)([^*\n]+?)(?<!\s)\*""")

    /** markdown 链接 `[文字](链接)` 或图片 `![说明](路径)`；文字里允许一层嵌套的 `[...]`（如 `[菜 [作者]](url)`）。 */
    private val LINK_OR_IMAGE_REGEX = Regex("""(!?)\[((?:[^\[\]\n]|\[[^\]\n]*\])*)\]\(([^)\n]*)\)""")

    fun spans(text: String): List<StepSpan> {
        val cleaned = cleanLinks(text)
        if (cleaned.isEmpty()) return emptyList()
        val out = ArrayList<StepSpan>()
        var cursor = 0
        for (match in EMPHASIS_REGEX.findAll(cleaned)) {
            if (match.range.first > cursor) {
                out += keywordSpans(cleaned.substring(cursor, match.range.first), emphasis = false)
            }
            val inner = match.groupValues[1].ifEmpty { match.groupValues[2] }
            out += keywordSpans(inner, emphasis = true)
            cursor = match.range.last + 1
        }
        if (cursor < cleaned.length) {
            out += keywordSpans(cleaned.substring(cursor), emphasis = false)
        }
        return out.ifEmpty { listOf(StepSpan(cleaned, highlight = false)) }
    }

    private fun keywordSpans(text: String, emphasis: Boolean): List<StepSpan> {
        if (text.isEmpty()) return emptyList()
        val out = ArrayList<StepSpan>()
        var cursor = 0
        for (match in KEYWORD_REGEX.findAll(text)) {
            if (match.range.first > cursor) {
                out += StepSpan(text.substring(cursor, match.range.first), highlight = false, emphasis = emphasis)
            }
            out += StepSpan(match.value, highlight = true, emphasis = emphasis)
            cursor = match.range.last + 1
        }
        if (cursor < text.length) {
            out += StepSpan(text.substring(cursor), highlight = false, emphasis = emphasis)
        }
        return out
    }

    /** 命中的时间 / 火候关键词（去掉 markdown 标记后的文本）。 */
    fun keywords(text: String): List<String> = spans(text).filter { it.highlight }.map { it.text }

    /**
     * markdown 链接 / 图片清洗（上游数据里有 `[温泉蛋](../../breakfast/温泉蛋/温泉蛋.md)`、
     * `![虎皮青椒](./虎皮青椒.jpg)` 这类原文，App 没有对应的链接 / 图片能力，渲染前降级成纯文本）：
     * - 链接 `[文字](链接)` → 只保留「文字」（如 `[温泉蛋](...md)` → `温泉蛋`）；
     * - 图片 `![说明](路径)` → 说明已出现在前文（如 `泡发好的海参![海参](./海参.jpeg)`、`鲜面条（扯面尤佳）![扯面](./x.png)`）
     *   或说明为空时整段去掉，否则用「说明」代替（如整行 `![虎皮青椒](./虎皮青椒.jpg)` → `虎皮青椒`）。
     * 不改原始数据。
     */
    fun cleanLinks(text: String): String {
        if (!text.contains("](")) return text
        return LINK_OR_IMAGE_REGEX.replace(text) { match ->
            val isImage = match.groupValues[1] == "!"
            val label = match.groupValues[2].trim()
            if (!isImage) {
                label
            } else {
                val before = text.substring(0, match.range.first)
                if (label.isEmpty() || before.contains(label)) "" else label
            }
        }
    }

    /** 去掉 markdown 链接 / 图片与强调标记后的纯文本（`[文字](链接)` → `文字`；`**x**` / `*x*` → `x`；乘法 `*` 保留）。 */
    fun stripMarkdown(text: String): String {
        val cleaned = cleanLinks(text)
        return EMPHASIS_REGEX.replace(cleaned) { match -> match.groupValues[1].ifEmpty { match.groupValues[2] } }
    }
}
