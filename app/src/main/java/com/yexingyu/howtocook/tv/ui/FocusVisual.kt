package com.yexingyu.howtocook.tv.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.graphics.drawable.StateListDrawable
import com.yexingyu.howtocook.tv.R

/**
 * UI-003 焦点视觉尺度档位：按控件尺度分层，保持暖橙/朱砂「宋韵食帖」气质，不放大（scale = 1.0）。
 */
enum class FocusTier {
    /** 小控件：键帽、迷你按钮、返回胶囊、顶栏齿轮。 */
    SMALL,

    /** 按钮：主/次/危险/弹窗按钮、顶栏 tab。 */
    BUTTON,

    /** 标签/筛选：筛选 chip、热搜词、搜索候选。 */
    CHIP,

    /** 中大卡片/行：菜谱网格卡、首页行卡/一桌菜卡/小技巧卡、搜索结果行。 */
    CARD,

    /** 大磁贴/整栏：分类左列磁贴、搜索落地分类卡/最近大卡、详情两栏。 */
    LARGE_TILE,
}

/**
 * UI-003 焦点视觉 Token 表：所有尺寸（设计 dp）与层级参数集中在此，颜色全走 `R.color.*`。
 */
object FocusTokens {
    /** 环宽（设计 dp）按尺度微调：卡片略克制，小控件与大磁贴清晰利落。 */
    fun ringWidthDp(tier: FocusTier): Float = when (tier) {
        FocusTier.SMALL -> 1.5f
        FocusTier.BUTTON -> 1.5f
        FocusTier.CHIP -> 1.5f
        FocusTier.CARD -> 1.35f
        FocusTier.LARGE_TILE -> 1.5f
    }

    /** 暖色柔晕宽度（设计 dp）：内侧轻晕，柔化机械硬边框。 */
    fun haloWidthDp(tier: FocusTier): Float = when (tier) {
        FocusTier.SMALL -> 1.5f
        FocusTier.BUTTON -> 2.0f
        FocusTier.CHIP -> 1.5f
        FocusTier.CARD -> 3.0f
        FocusTier.LARGE_TILE -> 2.5f
    }

    fun ringPx(tier: FocusTier): Int = UiScale.dp(ringWidthDp(tier)).coerceAtLeast(3)

    fun haloPx(tier: FocusTier): Float = UiScale.dpf(haloWidthDp(tier)).coerceAtLeast(2f)
}

/**
 * UI-003 公共焦点视觉工厂：为小控件 / 按钮 / chip / 卡片 / 大磁贴提供带圆角贴合、
 * 暖杏淡底与柔晕呼吸感的 StateListDrawable 与自定义 Drawable（draw 内零对象分配）。
 */
object FocusVisual {

    /**
     * 实底按钮（主按钮墨底 / 危险按钮朱砂底）：未聚焦保持实底 + 1px 边；
     * 聚焦/按下保持实底，叠加柔和暖晕与圆角贴合的 3px 暖橙环。
     */
    fun solidButtonStates(
        context: Context,
        fillColor: Int,
        lineColor: Int,
        radiusDesign: Float = TvRadii.BTN_DP,
        tier: FocusTier = FocusTier.BUTTON,
    ): StateListDrawable {
        val radius = UiScale.dpf(radiusDesign)
        val normal = Shapes.roundRect(fillColor, radius, lineColor, TvRadii.hairlinePx())
        val focused = FocusRingDrawable(
            context = context,
            tier = tier,
            radiusPx = radius,
            fillColor = fillColor,
            washColor = Color.TRANSPARENT,
        )
        return Shapes.stateList(
            Shapes.STATE_PRESSED to focused,
            Shapes.STATE_FOCUSED to focused,
            Shapes.STATE_DEFAULT to normal,
        )
    }

    /**
     * 纸面/描边按钮或输入条（次按钮 / 迷你按钮 / 齿轮 / 搜索输入条 / 键帽）：
     * 聚焦时叠加暖杏淡底（`focus_wash_apricot`）+ 暖晕 + 圆角贴合 3px 暖橙环。
     */
    fun buttonStates(
        context: Context,
        tier: FocusTier = FocusTier.BUTTON,
        radiusDesign: Float = TvRadii.BTN_DP,
        normalBg: Int = Color.TRANSPARENT,
        normalStroke: Int = context.color(R.color.btn_ghost_line),
        focusedBg: Int = context.color(R.color.paper_frame),
    ): StateListDrawable {
        val radius = UiScale.dpf(radiusDesign)
        val normal = Shapes.roundRect(normalBg, radius, normalStroke, TvRadii.hairlinePx())
        val focused = FocusRingDrawable(
            context = context,
            tier = tier,
            radiusPx = radius,
            fillColor = focusedBg,
            washColor = context.color(R.color.focus_wash_apricot),
        )
        return Shapes.stateList(
            Shapes.STATE_PRESSED to focused,
            Shapes.STATE_FOCUSED to focused,
            Shapes.STATE_DEFAULT to normal,
        )
    }

    /**
     * vc42 搜索细输入条专用焦点态（与菜品卡 3px 焦点环明确区分，避免输入栏和大卡同时像两个选中框）：
     * - 未聚焦：纸白底 `paper_card` + 1px `rule_main` 普通细边；
     * - 聚焦：纸白底 `paper_card` + 1 设计 dp 轻暖描边 `ring`（无 3px 粗环、无柔晕、无暖杏淡底），
     *   再配合输入条内的朱砂软光标，用户一眼看出唯一焦点在输入栏。
     * 不构造 [FocusRingDrawable]，不参与「卡片焦点环」视觉语言。
     */
    fun inputBarStates(
        context: Context,
        radiusDesign: Float,
        normalBg: Int = context.color(R.color.paper_card),
        normalStroke: Int = context.color(R.color.rule_main),
        focusedBg: Int = context.color(R.color.paper_card),
        focusedStroke: Int = context.color(R.color.ring),
    ): StateListDrawable {
        val radius = UiScale.dpf(radiusDesign)
        val normal = Shapes.roundRect(normalBg, radius, normalStroke, TvRadii.hairlinePx())
        val focused = Shapes.roundRect(focusedBg, radius, focusedStroke, UiScale.dp(1f).coerceAtLeast(1))
        return Shapes.stateList(
            Shapes.STATE_FOCUSED to focused,
            Shapes.STATE_PRESSED to focused,
            Shapes.STATE_DEFAULT to normal,
        )
    }

    /**
     * 筛选 / 热词 / 候选 chip：支持未选中、选中（朱砂细框）、聚焦（暖杏淡底 + 柔晕 + 3px 环）、选中+聚焦。
     */
    fun chipStates(
        context: Context,
        radiusDesign: Float = TvRadii.TAG_DP,
        normalBg: Int = context.color(R.color.paper_card),
        normalStroke: Int = context.color(R.color.rule_card),
        selectedStroke: Int = context.color(R.color.cinnabar_soft),
        focusedBg: Int = context.color(R.color.paper_frame),
    ): StateListDrawable {
        val radius = UiScale.dpf(radiusDesign)
        val linePx = TvRadii.hairlinePx()
        val wash = context.color(R.color.focus_wash_apricot)
        val selectedFocused = FocusRingDrawable(
            context = context,
            tier = FocusTier.CHIP,
            radiusPx = radius,
            fillColor = focusedBg,
            washColor = wash,
            innerStrokeColor = selectedStroke,
            innerStrokePx = linePx,
        )
        val selected = Shapes.roundRect(normalBg, radius, selectedStroke, linePx)
        val focused = FocusRingDrawable(
            context = context,
            tier = FocusTier.CHIP,
            radiusPx = radius,
            fillColor = focusedBg,
            washColor = wash,
        )
        val normal = Shapes.roundRect(normalBg, radius, normalStroke, linePx)
        return Shapes.stateList(
            Shapes.STATE_SELECTED_FOCUSED to selectedFocused,
            Shapes.STATE_SELECTED to selected,
            Shapes.STATE_PRESSED to focused,
            Shapes.STATE_FOCUSED to focused,
            Shapes.STATE_DEFAULT to normal,
        )
    }

    /**
     * 分类左列大磁贴：
     * - 未选中：透明；
     * - 选中（未聚焦）：暖杏圆角底 `tile_selected_bg` + 细朱砂边 `tile_selected_line`（不再是大块生硬橙框）；
     * - 聚焦：暖杏圆角底 + 柔晕 + 贴合圆角的 3px 暖橙环。
     */
    fun catalogTileStates(
        context: Context,
        radiusDesign: Float,
    ): StateListDrawable {
        val radius = UiScale.dpf(radiusDesign)
        val selectedBg = context.color(R.color.tile_selected_bg)
        val selectedLine = context.color(R.color.tile_selected_line)
        val linePx = TvRadii.hairlinePx()
        val selectedFocused = FocusRingDrawable(
            context = context,
            tier = FocusTier.LARGE_TILE,
            radiusPx = radius,
            fillColor = selectedBg,
            washColor = Color.TRANSPARENT,
            innerStrokeColor = selectedLine,
            innerStrokePx = linePx,
        )
        val selected = Shapes.roundRect(selectedBg, radius, selectedLine, linePx)
        val focused = FocusRingDrawable(
            context = context,
            tier = FocusTier.LARGE_TILE,
            radiusPx = radius,
            fillColor = selectedBg,
            washColor = Color.TRANSPARENT,
        )
        val normal = Shapes.roundRect(Color.TRANSPARENT, radius)
        return Shapes.stateList(
            Shapes.STATE_SELECTED_FOCUSED to selectedFocused,
            Shapes.STATE_SELECTED to selected,
            Shapes.STATE_PRESSED to focused,
            Shapes.STATE_FOCUSED to focused,
            Shapes.STATE_DEFAULT to normal,
        )
    }

    /** 纯前景焦点环（详情两栏 overlayFocusRing 等无底色场景）：柔晕 + 圆角贴合 3px 暖橙环。 */
    fun ringDrawable(
        context: Context,
        tier: FocusTier,
        radiusDesign: Float,
    ): Drawable = FocusRingDrawable(
        context = context,
        tier = tier,
        radiusPx = UiScale.dpf(radiusDesign),
        fillColor = Color.TRANSPARENT,
        washColor = Color.TRANSPARENT,
    )
}

/**
 * 圆角贴合焦点环 Drawable（`Paint.Join.ROUND` + 柔晕内探 + 可选底色与暖杏淡底）。
 */
private class FocusRingDrawable(
    context: Context,
    tier: FocusTier,
    private val radiusPx: Float,
    private val fillColor: Int,
    private val washColor: Int,
    private val innerStrokeColor: Int = Color.TRANSPARENT,
    private val innerStrokePx: Int = 0,
) : Drawable() {

    private val ringPx: Float = FocusTokens.ringPx(tier).toFloat()
    private val haloPx: Float = FocusTokens.haloPx(tier)
    private val haloColor: Int = context.color(R.color.focus_halo)
    private val haloSoftColor: Int = context.color(R.color.focus_halo_soft)
    private val ringColor: Int = context.color(R.color.ring)

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
        color = ringColor
        strokeWidth = ringPx
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.isEmpty) return
        val l = b.left.toFloat()
        val t = b.top.toFloat()
        val r = b.right.toFloat()
        val bt = b.bottom.toFloat()
        val w = r - l
        val h = bt - t

        if (Color.alpha(fillColor) > 0) {
            fillPaint.color = fillColor
            canvas.drawRoundRect(l, t, r, bt, radiusPx, radiusPx, fillPaint)
        }
        if (Color.alpha(washColor) > 0) {
            fillPaint.color = washColor
            canvas.drawRoundRect(l, t, r, bt, radiusPx, radiusPx, fillPaint)
        }
        if (Color.alpha(innerStrokeColor) > 0 && innerStrokePx > 0) {
            haloPaint.color = innerStrokeColor
            haloPaint.strokeWidth = innerStrokePx.toFloat()
            val inset = innerStrokePx / 2f
            if (w > inset * 2 && h > inset * 2) {
                val rr = (radiusPx - inset).coerceAtLeast(0f)
                canvas.drawRoundRect(l + inset, t + inset, r - inset, bt - inset, rr, rr, haloPaint)
            }
        }
        if (haloPx > 0f) {
            haloPaint.color = haloSoftColor
            haloPaint.strokeWidth = haloPx * 1.4f
            val softInset = ringPx + haloPx * 0.7f
            if (w > softInset * 2 && h > softInset * 2) {
                val rr = (radiusPx - softInset * 0.4f).coerceAtLeast(0f)
                canvas.drawRoundRect(l + softInset, t + softInset, r - softInset, bt - softInset, rr, rr, haloPaint)
            }
            haloPaint.color = haloColor
            haloPaint.strokeWidth = haloPx
            val haloInset = ringPx + haloPx * 0.35f
            if (w > haloInset * 2 && h > haloInset * 2) {
                val rr = (radiusPx - haloInset * 0.3f).coerceAtLeast(0f)
                canvas.drawRoundRect(l + haloInset, t + haloInset, r - haloInset, bt - haloInset, rr, rr, haloPaint)
            }
        }
        val ringInset = ringPx / 2f
        if (w > ringInset * 2 && h > ringInset * 2) {
            val rr = (radiusPx - ringInset * 0.25f).coerceAtLeast(0f)
            canvas.drawRoundRect(l + ringInset, t + ringInset, r - ringInset, bt - ringInset, rr, rr, ringPaint)
        }
    }

    override fun setAlpha(alpha: Int) {
        fillPaint.alpha = alpha.coerceIn(0, 255)
        haloPaint.alpha = alpha.coerceIn(0, 255)
        ringPaint.alpha = alpha.coerceIn(0, 255)
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        fillPaint.colorFilter = colorFilter
        haloPaint.colorFilter = colorFilter
        ringPaint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
