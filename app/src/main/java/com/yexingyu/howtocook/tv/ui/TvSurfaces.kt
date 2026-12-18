package com.yexingyu.howtocook.tv.ui

import android.content.Context
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import com.yexingyu.howtocook.tv.R

/**
 * 0.4.0 四模块视觉 token 的卡片 / 面板背景工厂（方案 §1）：
 * - 卡片 `#1F1813 → #211812` 深色玻璃 + 1px 暖白 10% 描边 + 圆角 22–26（= 11–13 设计 dp）；
 * - 暖色径向光只做「极轻的角落光晕」（alpha 0.10–0.20），不做大面积橙色填充；
 * - 圆角 / 描边一律走 [UiScale]，不在代码里写死 px。
 *
 * 所有 drawable 每次 new 一份（View 各自持有，避免共享状态互相影响）。
 */
object TvSurfaces {

    /** 普通卡片：纵向深色玻璃渐变 + 1px 暖白 10% 描边。 */
    fun card(context: Context, radiusDesign: Float = 13f): Drawable {
        val radius = UiScale.dpf(radiusDesign)
        return Shapes.gradient(
            intArrayOf(0xFF211812.toInt(), 0xFF1A1310.toInt()),
            GradientDrawable.Orientation.TOP_BOTTOM,
            radius,
            context.color(R.color.card_line),
            UiScale.dp(0.5f).coerceAtLeast(1),
        )
    }

    /** Hero 大卡：左上→右下暖色渐变 + 右侧轻暖光晕。 */
    fun hero(context: Context, radiusDesign: Float = 13f): Drawable {
        val radius = UiScale.dpf(radiusDesign)
        val base = Shapes.gradient(
            intArrayOf(0xFF2B1D15.toInt(), 0xFF1B1410.toInt()),
            GradientDrawable.Orientation.TL_BR,
            radius,
            context.color(R.color.card_line),
            UiScale.dp(0.5f).coerceAtLeast(1),
        )
        return Shapes.layer(base, glow(radius, 0x33FF7A2F, UiScale.dpf(230f)))
    }

    /** 今日小技巧卡：深暖渐变 + 右上轻暖光晕。 */
    fun tip(context: Context, radiusDesign: Float = 13f): Drawable {
        val radius = UiScale.dpf(radiusDesign)
        val base = Shapes.gradient(
            intArrayOf(0xFF241A14.toInt(), 0xFF1B1410.toInt()),
            GradientDrawable.Orientation.TL_BR,
            radius,
            context.color(R.color.card_line),
            UiScale.dp(0.5f).coerceAtLeast(1),
        )
        return Shapes.layer(base, glow(radius, 0x24FF7A2F, UiScale.dpf(200f)))
    }

    /** 场景卡 / 轻卡片：深色渐变 + 极淡描边（无声光，聚焦时由焦点环体现）。 */
    fun soft(context: Context, radiusDesign: Float = 9.5f): Drawable {
        val radius = UiScale.dpf(radiusDesign)
        return Shapes.gradient(
            intArrayOf(0xFF201813.toInt(), 0xFF19130F.toInt()),
            GradientDrawable.Orientation.TL_BR,
            radius,
            context.color(R.color.card_line_soft),
            UiScale.dp(0.5f).coerceAtLeast(1),
        )
    }

    /** 小的描边药丸（「换一桌」「清空」「换一道」未聚焦态）：深底 + 细描边。 */
    fun pill(context: Context, fill: Int, stroke: Int, radiusDesign: Float = 999f, strokeDp: Float = 1f): Drawable =
        Shapes.roundRect(fill, UiScale.dpf(radiusDesign), stroke, UiScale.dp(strokeDp).coerceAtLeast(1))

    /** 轻暖色径向光（中心 alpha 由 [centerColor] 控制，边缘透明）；显式给定半径，避免半径为 0 导致异常。 */
    private fun glow(radiusPx: Float, centerColor: Int, glowRadiusPx: Float): GradientDrawable =
        GradientDrawable().apply {
            setGradientType(GradientDrawable.RADIAL_GRADIENT)
            colors = intArrayOf(centerColor, centerColor and 0x00FFFFFF)
            cornerRadius = radiusPx
            gradientRadius = glowRadiusPx.coerceAtLeast(1f)
        }
}
