package com.yexingyu.howtocook.tv.ui

import android.content.Context
import android.graphics.Typeface
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import com.yexingyu.howtocook.tv.R

/**
 * 全局底部提示条（高 28 设计 dp）：键帽 + 说明，右端是当前屏标注。
 * 每条屏都要调用 [setHints] 给出当前可用按键。
 */
class HintBarView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : LinearLayout(context, attrs) {

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        background = Shapes.roundRect(
            context.color(R.color.hint_bar_bg),
            0f,
            context.color(R.color.outline),
            UiScale.dp(0.5f).coerceAtLeast(1),
        )
        setPadding(UiScale.dp(20f), 0, UiScale.dp(20f), 0)
        isFocusable = false
    }

    fun setHints(hints: List<Pair<String, String>>, rightText: String? = null) {
        removeAllViews()
        hints.forEachIndexed { index, (keyText, label) ->
            if (index > 0) {
                addView(android.view.View(context), LayoutParams(UiScale.dp(9f), 1))
            }
            addView(keyCap(keyText))
            val labelView = context.textView(label, 9.5f, context.color(R.color.on_surface))
            labelView.maxLines = 1
            addView(labelView, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                marginStart = UiScale.dp(4f)
            })
        }
        if (!rightText.isNullOrBlank()) {
            addView(android.view.View(context), LayoutParams(0, 1, 1f))
            val right = context.textView(rightText, 9f, context.color(R.color.on_surface_variant))
            right.maxLines = 1
            addView(right, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        }
    }

    private fun keyCap(text: String): TextView {
        val cap = context.textView(text, 8f, context.color(R.color.on_surface), bold = true)
        cap.typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        cap.setPadding(UiScale.dp(4.5f), UiScale.dp(1f), UiScale.dp(4.5f), UiScale.dp(1f))
        cap.background = Shapes.roundRect(
            0xFF2A211B.toInt(),
            UiScale.dpf(4f),
            0xFF4A382C.toInt(),
            UiScale.dp(0.8f).coerceAtLeast(1),
        )
        cap.maxLines = 1
        cap.gravity = Gravity.CENTER
        cap.setTextSize(TypedValue.COMPLEX_UNIT_SP, UiScale.sp(8f, 12f))
        return cap
    }
}
