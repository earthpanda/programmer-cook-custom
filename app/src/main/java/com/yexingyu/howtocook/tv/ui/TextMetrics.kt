package com.yexingyu.howtocook.tv.ui

import android.graphics.Paint
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView

/**
 * 宋体 / 衬线与装饰字体（Noto Serif SC / ZCOOL XiaoWei）竖向安全度量助手（vc36 UI-004）。
 *
 * 根因：
 * 1) Noto Serif SC 的 `ascent + descent` 约等于字号的 1.475 倍（20 设计 sp → 29.5 设计 dp = 59px @主盒），
 *    而 ZCOOL XiaoWei 的 `winAscent + winDescent` 也达到 1.21 倍；
 * 2) `includeFontPadding = false` 会按 `ascent..descent` 裁剪行盒，且若父容器写了过紧的固定高度
 *    （如原 `SECTION_HEAD_HEIGHT_DP = 22f` = 44px）并带 `clipChildren = true`，就会把「口/日/目/皿/菜/单/内」
 *    等字的底部横画水平切平。
 *
 * 全站规则：
 * - 所有宋体大标题 / 区块头 / 栏头 / 页标题 / 弹窗标题 / 菜名 / ZCOOL 标语与引文统一调用 [applySafeTitle]：
 *   开启 `includeFontPadding = true` 并以 `Paint.FontMetricsInt`（含 `top..bottom`）+ ≥2 设计 dp 余量设 `minimumHeight`；
 * - 标题容器一律使用 `WRAP_CONTENT` + 安全 `minimumHeight`，禁止用小于 [safeSerifHeightDp] 的固定高度裁剪子 View。
 */
object TextMetrics {
    /** Noto Serif SC 700/600 实测行盒比（59px / 40px = 1.475 → 取 1.50 作为纯函数安全上界）。 */
    const val SERIF_LINE_HEIGHT_RATIO = 1.50f

    /** 标题上下安全余量（设计 dp）：≥ 2 设计 dp，防 1px 级抗锯齿/字形下探贴边。 */
    const val TITLE_SAFE_MARGIN_DP = 2f

    /** 紧凑安全标题上下内边距（设计 dp）：3 设计 dp（6px @主盒），配合 `descent - ascent` 保证 0 裁切且不撑高行盒。 */
    const val TITLE_COMPACT_PAD_V_DP = 3f

    /** 单行宋体标题安全高度（设计 dp）：`designSp * ratio + marginDp`（例：20sp → 32dp）。 */
    fun safeSerifHeightDp(
        designSp: Float,
        ratio: Float = SERIF_LINE_HEIGHT_RATIO,
        marginDp: Float = TITLE_SAFE_MARGIN_DP,
    ): Float = designSp * ratio + marginDp

    /** 多行宋体标题安全高度（设计 dp）：`designSp * ratio * lines + marginDp`（例：15sp × 2 行 → 47dp）。 */
    fun safeMultiLineSerifHeightDp(
        designSp: Float,
        lines: Int,
        ratio: Float = SERIF_LINE_HEIGHT_RATIO,
        marginDp: Float = TITLE_SAFE_MARGIN_DP,
    ): Float = designSp * ratio * lines.coerceAtLeast(1) + marginDp

    /** 基于当前 [Paint.FontMetricsInt] 计算单行安全像素高度（取 `bottom - top` 与 `descent - ascent` 较大值 + 余量）。 */
    fun measureSafeHeightPx(paint: Paint, marginDp: Float = TITLE_SAFE_MARGIN_DP): Int {
        val fm = paint.fontMetricsInt
        val fontBoxPx = (fm.bottom - fm.top).coerceAtLeast(fm.descent - fm.ascent)
        return fontBoxPx + UiScale.dp(marginDp)
    }

    /**
     * 基于 `descent - ascent` 计算紧凑单行安全像素高度（不含 `top..ascent` / `descent..bottom` 虚高 font padding）：
     * Noto Serif SC 52sp 在 `includeFontPadding = true` 下 `bottom - top ≈ 301px`，而实际字形 `descent - ascent ≈ 153px`。
     */
    fun measureCompactSafeHeightPx(paint: Paint, padVerticalDp: Float = TITLE_COMPACT_PAD_V_DP): Int {
        val fm = paint.fontMetricsInt
        return (fm.descent - fm.ascent) + UiScale.dp(padVerticalDp * 2f)
    }

    /** 为标题 [TextView] 开启完整 font padding 并保证最小高度不低于字形全高 + 余量。 */
    fun applySafeTitle(view: TextView, marginDp: Float = TITLE_SAFE_MARGIN_DP): TextView {
        view.includeFontPadding = true
        val safePx = measureSafeHeightPx(view.paint, marginDp)
        if (view.minimumHeight < safePx) {
            view.minimumHeight = safePx
        }
        return view
    }

    /**
     * 为 Hero 大标题等 34–52sp 宋体大字关闭虚高 font padding，改以 `descent - ascent` + 上下各 [padVerticalDp] 余量
     * 保底 `minimumHeight` 与竖向 padding（配合父容器 `clipChildren = false` 保证字形上下笔画 0 裁切且版式紧凑）。
     */
    fun applyCompactSafeTitle(view: TextView, padVerticalDp: Float = TITLE_COMPACT_PAD_V_DP): TextView {
        view.includeFontPadding = false
        val padPx = UiScale.dp(padVerticalDp)
        view.setPadding(view.paddingLeft, padPx, view.paddingRight, padPx)
        val safePx = measureCompactSafeHeightPx(view.paint, padVerticalDp)
        if (view.minimumHeight < safePx) {
            view.minimumHeight = safePx
        }
        return view
    }

    /** 应用 [applySafeTitle] 并返回 `WRAP_CONTENT` 高度的 [LinearLayout.LayoutParams]（不写死过紧高度）。 */
    fun titleParams(
        view: TextView,
        width: Int = ViewGroup.LayoutParams.WRAP_CONTENT,
        left: Float = 0f,
        top: Float = 0f,
        right: Float = 0f,
        bottom: Float = 0f,
        marginDp: Float = TITLE_SAFE_MARGIN_DP,
    ): LinearLayout.LayoutParams {
        applySafeTitle(view, marginDp)
        return linearParams(
            width = width,
            height = ViewGroup.LayoutParams.WRAP_CONTENT,
            left = left,
            top = top,
            right = right,
            bottom = bottom,
        )
    }
}
