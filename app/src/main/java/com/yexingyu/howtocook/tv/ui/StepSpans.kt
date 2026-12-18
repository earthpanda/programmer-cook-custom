package com.yexingyu.howtocook.tv.ui

import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import com.yexingyu.howtocook.tv.logic.StepHighlighter

/**
 * 把步骤原文（含 markdown 强调与时间 / 火候关键词）转成带样式的 CharSequence：
 * - markdown 强调 `**x**` / `*x*`：去掉星号，加粗 + 强调色（做饭模式橙色）；
 * - 时间 / 火候关键词：关键词色（可叠加加粗）。
 */
object StepSpans {
    fun build(
        text: String,
        keywordColor: Int,
        emphasisColor: Int,
        keywordBold: Boolean = false,
    ): CharSequence {
        val spans = StepHighlighter.spans(text)
        if (spans.none { it.highlight || it.emphasis }) {
            return StepHighlighter.stripMarkdown(text)
        }
        val sb = SpannableStringBuilder()
        for (span in spans) {
            val start = sb.length
            sb.append(span.text)
            val end = sb.length
            if (end <= start) continue
            if (span.emphasis) {
                sb.setSpan(StyleSpan(Typeface.BOLD), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                sb.setSpan(ForegroundColorSpan(emphasisColor), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            } else if (span.highlight) {
                sb.setSpan(ForegroundColorSpan(keywordColor), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                if (keywordBold) {
                    sb.setSpan(StyleSpan(Typeface.BOLD), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }
        }
        return sb
    }
}
