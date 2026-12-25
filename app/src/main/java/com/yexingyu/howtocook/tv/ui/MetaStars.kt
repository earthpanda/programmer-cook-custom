package com.yexingyu.howtocook.tv.ui

import android.content.Context
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import com.yexingyu.howtocook.tv.R

/**
 * vc32（G-03）星标统一染色 helper（WE 域先落，供 WB 的网格卡星标 / 全站 ★ 共用，避免各页重复写染色逻辑）：
 * - [STAR]：星标字符 `★`；
 * - [stars]：按难度值生成 1..5 颗 `★`；
 * - [tintStars]：把文本里的全部 `★` 染成指定 token 色（默认 `cinnabar` 朱砂），其余字符保持原色；
 *   没有 `★` 时原样返回（不分配 Span）。
 *
 * 用法：`textView.text = MetaStars.tintStars(context, metaText)`；分类 / 收藏 / 最近网格卡与本 helper 同源。
 */
object MetaStars {

    /** 星标字符（实心五角星）。 */
    const val STAR = '★'

    /** 难度星串：`1..5` 颗 ★（越界收敛到 1..5）。 */
    fun stars(difficulty: Int): String = "★".repeat(difficulty.coerceIn(1, 5))

    /** 把文本里所有 `★` 染成 [colorRes]（默认 `R.color.cinnabar`）；无 `★` 原样返回。 */
    fun tintStars(
        context: Context,
        text: CharSequence,
        colorRes: Int = R.color.cinnabar,
    ): CharSequence {
        val raw = text.toString()
        if (raw.indexOf(STAR) < 0) return text
        val color = context.getColor(colorRes)
        val out = SpannableString(raw)
        raw.forEachIndexed { index, ch ->
            if (ch == STAR) {
                out.setSpan(ForegroundColorSpan(color), index, index + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
        return out
    }
}
