package com.yexingyu.howtocook.tv.ui

import android.content.Context
import android.graphics.Typeface
import android.text.TextUtils
import android.util.AttributeSet
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import com.yexingyu.howtocook.tv.R

/**
 * 全局底部提示条（高沿用 28 设计 dp）：键帽 + 说明（10.5 设计 sp = 21px）+ 右端当前屏标注（10.5 设计 sp = 21px）。
 * - 键帽 10.5 设计 sp = 21px、高 16 设计 dp = 32px（card_1 底 + 1px line_1 细线，不用橙底）；
 * - 左 / 右内边距可对齐页面主内容：[setContentInset]（有左栏的页传左栏宽 + 12 设计 dp，其余页传 48 设计 dp）；
 * - 每条屏都要调用 [setHints] 给出当前可用按键；所有单行文本带 END 省略兜底；
 * - [setHints] 可随焦点区域反复调用：文案与右端页名都没变时直接返回（不 removeAllViews → 不重建、不闪）。
 */
class HintBarView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : LinearLayout(context, attrs) {

    private var leftInsetDesign = DEFAULT_INSET_DP
    private var rightInsetDesign = DEFAULT_INSET_DP

    /** 上一次渲染的提示签名：相同就不重建子 View（焦点在同一区域内移动时零重建、不闪）。 */
    private var lastSignature: String? = null

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        background = Shapes.roundRect(
            context.color(R.color.hint_bar_bg),
            0f,
            context.color(R.color.card_line_soft),
            UiScale.dp(0.5f).coerceAtLeast(1),
        )
        applyInset()
        isFocusable = false
    }

    /** 左缘对齐页面主内容（设计 dp）；右缘默认同左内边距，可单独给（如 48）。 */
    fun setContentInset(leftDesignDp: Float, rightDesignDp: Float = leftDesignDp) {
        leftInsetDesign = leftDesignDp
        rightInsetDesign = rightDesignDp
        applyInset()
    }

    private fun applyInset() {
        setPadding(UiScale.dp(leftInsetDesign), 0, UiScale.dp(rightInsetDesign), 0)
    }

    fun setHints(hints: List<Pair<String, String>>, rightText: String? = null) {
        val signature = buildString {
            hints.forEach { (keyText, label) ->
                append(keyText).append('\u0001').append(label).append('\u0002')
            }
            append('\u0003').append(rightText.orEmpty())
        }
        if (signature == lastSignature) return
        lastSignature = signature
        removeAllViews()
        hints.forEachIndexed { index, (keyText, label) ->
            if (index > 0) {
                addView(android.view.View(context), LayoutParams(UiScale.dp(9f), 1))
            }
            addView(keyCap(keyText))
            val labelView = context.textView(label, LABEL_SP, context.color(R.color.t_1))
            labelView.maxLines = 1
            labelView.ellipsize = TextUtils.TruncateAt.END
            addView(labelView, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                marginStart = UiScale.dp(4f)
            })
        }
        if (!rightText.isNullOrBlank()) {
            addView(android.view.View(context), LayoutParams(0, 1, 1f))
            val right = context.textView(rightText, LABEL_SP, context.color(R.color.t_2))
            right.maxLines = 1
            right.ellipsize = TextUtils.TruncateAt.END
            addView(right, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        }
    }

    private fun keyCap(text: String): TextView {
        val cap = context.textView(text, LABEL_SP, context.color(R.color.t_1), bold = true)
        cap.typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        cap.gravity = Gravity.CENTER
        cap.includeFontPadding = false
        // 键帽高 32px（16 设计 dp）：21px 字行盒 24px 在 32px 内垂直居中，上下不裁字
        cap.minimumHeight = UiScale.dp(KEY_CAP_HEIGHT_DP)
        cap.setPadding(UiScale.dp(4.5f), 0, UiScale.dp(4.5f), 0)
        cap.background = Shapes.roundRect(
            context.color(R.color.card_1),
            UiScale.dpf(4f),
            context.color(R.color.line_1),
            UiScale.dp(0.5f).coerceAtLeast(1),
        )
        cap.maxLines = 1
        return cap
    }

    companion object {
        /** 说明 / 页名 / 键帽字号（辅助档 10.5 设计 sp = 21px @主盒）。 */
        const val LABEL_SP = 10.5f

        /** 键帽高度（设计 dp）：16 = 32px @主盒。 */
        const val KEY_CAP_HEIGHT_DP = 16f

        /** 默认左 / 右内边距（设计 dp，保持旧行为）。 */
        private const val DEFAULT_INSET_DP = 20f
    }
}
