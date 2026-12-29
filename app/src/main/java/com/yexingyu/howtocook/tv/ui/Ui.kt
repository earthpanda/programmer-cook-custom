package com.yexingyu.howtocook.tv.ui

import android.content.Context
import android.graphics.Typeface
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.ColorRes
import com.yexingyu.howtocook.tv.R

fun Context.color(@ColorRes id: Int): Int = getColor(id)

/** 以设计 dp 生成 LinearLayout 尺寸与四边距。 */
fun linearParams(
    width: Int = ViewGroup.LayoutParams.MATCH_PARENT,
    height: Int = ViewGroup.LayoutParams.WRAP_CONTENT,
    left: Float = 0f,
    top: Float = 0f,
    right: Float = 0f,
    bottom: Float = 0f,
): LinearLayout.LayoutParams = LinearLayout.LayoutParams(width, height).apply {
    setMargins(UiScale.dp(left), UiScale.dp(top), UiScale.dp(right), UiScale.dp(bottom))
}

fun frameParams(
    width: Int = ViewGroup.LayoutParams.MATCH_PARENT,
    height: Int = ViewGroup.LayoutParams.WRAP_CONTENT,
    left: Float = 0f,
    top: Float = 0f,
    right: Float = 0f,
    bottom: Float = 0f,
    gravity: Int = -1,
): FrameLayout.LayoutParams = FrameLayout.LayoutParams(width, height, gravity).apply {
    setMargins(UiScale.dp(left), UiScale.dp(top), UiScale.dp(right), UiScale.dp(bottom))
}

/** 设计字号的 TextView 工厂：默认字号下限 12sp（tv-design-rules #7 / #45）。 */
fun Context.textView(
    text: CharSequence = "",
    designSp: Float = 13.5f,
    color: Int = color(R.color.on_surface),
    bold: Boolean = false,
    minSp: Float = 12f,
): TextView = TextView(this).apply {
    this.text = text
    setTextSize(TypedValue.COMPLEX_UNIT_SP, UiScale.sp(designSp, minSp))
    setTextColor(color)
    typeface = if (bold) Typeface.create("sans-serif", Typeface.BOLD) else Typeface.create("sans-serif-medium", Typeface.NORMAL)
    includeFontPadding = false
}

fun TextView.designTextSize(designSp: Float, minSp: Float = 12f) {
    setTextSize(TypedValue.COMPLEX_UNIT_SP, UiScale.sp(designSp, minSp))
}

fun View.setDesignPadding(left: Float, top: Float, right: Float, bottom: Float) {
    setPadding(UiScale.dp(left), UiScale.dp(top), UiScale.dp(right), UiScale.dp(bottom))
}

/**
 * 可聚焦控件通用焦点反馈（vc21 全站取消焦点放大；vc26b 也不再抬 z 序）：
 * **不做任何 scale 动画 / 变化**（scale 恒为 1.0）、**不设 translationZ / elevation（固定 0）**；
 * 焦点反馈只保留 3px 暖橙环（由 selector 背景或 FocusableCardView 绘制）+ 焦点回调 [onChanged]。
 * `focusedScale` 参数已废弃，仅为调用方（Widgets / TopNavBar / 各 Activity）源码兼容保留，传任何值都会被忽略。
 */
@Suppress("UNUSED_PARAMETER")
fun View.installFocusScale(focusedScale: Float = 1.0f, onChanged: ((Boolean) -> Unit)? = null) {
    isFocusable = true
    isFocusableInTouchMode = false
    scaleX = 1f
    scaleY = 1f
    onFocusChangeListener = View.OnFocusChangeListener { v, hasFocus ->
        v.scaleX = 1f
        v.scaleY = 1f
        onChanged?.invoke(hasFocus)
    }
}
