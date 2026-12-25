package com.yexingyu.howtocook.tv.ui

import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import com.yexingyu.howtocook.tv.logic.StepHighlighter

/**
 * 把步骤原文（含 markdown 强调与时间 / 火候关键词）转成带样式的 CharSequence（0.5.0 收敛 · 详情步骤）：
 * - markdown 强调 `**x**` / `*x*`：去掉星号，加粗 + 强调色；
 * - 时间 / 火候关键词（[StepHighlighter]）：关键词色（`keywordBold` 时可叠加加粗）——「时间 / 火力」加粗；
 * - 状态词（[STATUS_REGEX]：变色 / 断生 / 金黄 / 收汁 / 浓稠 …）：`statusBold` 时加粗——「状态判断」加粗；
 * - 步骤内数字 / 单位词（[NUMBER_REGEX]：`10 分钟`、`180℃`、`5g`、`10 ～ 12 只`）：`numberColor`（详情页传 amber
 *   小面积着色，只染数字 / 单位词本身，不做色块）。
 *
 * [numberRanges] / [statusRanges] 是纯 Kotlin 区间计算（不引用 Android span 类），JVM 单测可直接断言。
 */
object StepSpans {

    /** 步骤里需要加粗的「状态词」（判断熟没熟 / 上没上色），不动原始文本。 */
    private val STATUS_REGEX = Regex(
        "断生|变色|金黄|焦黄|微黄|变软|变硬|焦香|上色|出水|冒泡|起泡|小泡|沸腾|微沸|收汁|浓稠|粘稠|透明|熟透|软烂|定型|浮沫|浮起",
    )

    /**
     * 步骤内数字 / 单位词：数字（可带小数）可接区间（`5-7`、`10~12`、`10～12`、`10 到 12`），后接可选单位词
     * （`℃` / `°C` / `%` / `分钟` / `小时` / `秒` / `克` / `毫升` / `g` / `ml` / `cm` … 以及 `个 / 只 / 片 …` 等量词）。
     * 只染命中的数字 + 单位词本身，不染前后正文。
     */
    private val NUMBER_REGEX = Regex(
        """\d+(?:\.\d+)?(?:\s*[-–—~～到至]\s*\d+(?:\.\d+)?)?""" +
            """\s*(?:℃|°C|%|千克|厘米|毫米|分钟|小时|秒钟|毫升|kg|ml|cm|mm|克|升|秒|个|根|颗|瓣|片|只|支|条|块|勺|把|杯|斤|两|张|段|粒|滴|份|度|g|L)?""",
    )

    /** 数字 / 单位词在文本里的区间（纯 Kotlin，供单测）。 */
    fun numberRanges(text: String): List<IntRange> =
        NUMBER_REGEX.findAll(text).map { it.range }.filter { !it.isEmpty() }.toList()

    /** 状态词在文本里的区间（纯 Kotlin，供单测）。 */
    fun statusRanges(text: String): List<IntRange> =
        STATUS_REGEX.findAll(text).map { it.range }.filter { !it.isEmpty() }.toList()

    fun build(
        text: String,
        keywordColor: Int,
        emphasisColor: Int,
        keywordBold: Boolean = false,
        numberColor: Int? = null,
        statusBold: Boolean = true,
    ): CharSequence {
        val spans = StepHighlighter.spans(text)
        val sb = SpannableStringBuilder()
        for (span in spans) {
            val start = sb.length
            sb.append(span.text)
            val end = sb.length
            if (end <= start) continue
            val alreadyBold = span.emphasis || (span.highlight && keywordBold)
            if (span.emphasis) {
                sb.setSpan(StyleSpan(Typeface.BOLD), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                sb.setSpan(ForegroundColorSpan(emphasisColor), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            } else if (span.highlight) {
                sb.setSpan(ForegroundColorSpan(keywordColor), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                if (keywordBold) {
                    sb.setSpan(StyleSpan(Typeface.BOLD), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }
            // 数字 / 单位词着色（后加的 ForegroundColorSpan 覆盖该段的 keywordColor）
            if (numberColor != null) {
                for (range in numberRanges(span.text)) {
                    sb.setSpan(
                        ForegroundColorSpan(numberColor),
                        start + range.first,
                        start + range.last + 1,
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
                    )
                }
            }
            // 状态词加粗（已被强调 / 高亮加粗的段不重复加）
            if (statusBold && !alreadyBold) {
                for (range in statusRanges(span.text)) {
                    sb.setSpan(
                        StyleSpan(Typeface.BOLD),
                        start + range.first,
                        start + range.last + 1,
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
                    )
                }
            }
        }
        return if (sb.isEmpty()) StepHighlighter.stripMarkdown(text) else sb
    }
}
