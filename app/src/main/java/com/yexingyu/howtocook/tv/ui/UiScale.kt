package com.yexingyu.howtocook.tv.ui

import android.content.Context

/**
 * 以 960×540 设计 dp（效果图基准画布，1 设计 dp = 2px @主盒）为设计基准的尺寸换算：
 * 效果图 px → 设计 dp = px / 2；实际像素 = 设计 dp × factor × density。
 *
 * 主盒（1080p @ 240dpi → 逻辑屏 1280×720dp）factor = 1280 / 960 = 1.3333：
 * - 设计 48dp 安全边距 → 64dp → 96px（占屏宽 5%）；
 * - 效果图 62px 标题 → 31 设计 dp → 41.3sp（≈ 62px）；
 * - 效果图 86px 步骤字 → 43 设计 dp → 57.3sp（≈ 86px）。
 * 其他密度（xhdpi 960×540dp、mdpi 640×360dp…）同样按屏宽比例缩放，不写死 px。
 */
object UiScale {
    const val DESIGN_WIDTH_DP = 960f
    const val DESIGN_HEIGHT_DP = 540f

    private var factor = 1f
    private var density = 1f

    fun init(context: Context) {
        val dm = context.resources.displayMetrics
        density = if (dm.density > 0f) dm.density else 1f
        val widthDp = dm.widthPixels / density
        val heightDp = dm.heightPixels / density
        factor = minOf(widthDp / DESIGN_WIDTH_DP, heightDp / DESIGN_HEIGHT_DP).coerceIn(0.5f, 3f)
    }

    fun factor(): Float = factor

    fun density(): Float = density

    /** 设计 dp → 实际 px。 */
    fun dp(designDp: Float): Int = (designDp * factor * density + 0.5f).toInt().coerceAtLeast(0)

    /** 设计 dp → 实际 px（浮点）。 */
    fun dpf(designDp: Float): Float = designDp * factor * density

    /** 设计 sp → 实际 sp 值（交给 setTextSize(COMPLEX_UNIT_SP, ...)）。小于 [minSp] 时取 [minSp]。 */
    fun sp(designSp: Float, minSp: Float = 0f): Float = (designSp * factor).coerceAtLeast(minSp)

    /** 效果图 1920 宽下的 px → 实际 px。 */
    fun mockPx(px1920: Float): Int = dp(px1920 / 2f)
}
