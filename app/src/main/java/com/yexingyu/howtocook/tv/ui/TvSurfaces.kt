package com.yexingyu.howtocook.tv.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import com.yexingyu.howtocook.tv.R

/**
 * vc28 方向 A「宋韵食帖」圆角 / 描边 / 焦点常量表：
 * 一桌菜横卡 / 纸卡 圆角 **4dp**；相框 / 小按钮 **3dp**；封面图 **1.5dp**；缩略图 **2.5dp**；标签 **1.5dp**；
 * 描边只做 **1px 细线**（rule_strong / rule_main / rule_card / rule_weak 四档暖褐线）；
 * 焦点环 **3px（1.5 设计 dp）ring #D9741F**（全屏唯一橙）；**不放大**（FOCUS_SCALE = 1.0）。
 *
 * 以「效果图 px / 2 = 设计 dp」换算（主盒 1 设计 dp = 2.6667px → 0.5 设计 dp ≈ 1.33px，取整为 1px = 1px 细线）。
 * 新代码一律引用这里的常量，不在各文件里再写魔法数字；[TvSurfaces] / [Widgets] / [TopNavBar] / [RecipeCardView] /
 * [RecipeCoverView] 已统一走本表。
 */
object TvRadii {
    /** 纸卡 / 横卡圆角（设计 dp）：4 = 8px。 */
    const val CARD_DP = 4f

    /** 相框（Hero / 详情封面）圆角（设计 dp）：3 = 6px。 */
    const val FRAME_DP = 3f

    /** 相框内封面图圆角（设计 dp）：1.5 = 3px。 */
    const val FRAME_IMAGE_DP = 1.5f

    /** 照片 / 缩略图圆角下限（设计 dp）：2.5 = 5px。 */
    const val PHOTO_MIN_DP = 2.5f

    /** 照片 / 封面圆角上限（设计 dp）：3 = 6px。 */
    const val PHOTO_MAX_DP = 3f

    /** 标签（朱砂细框 chipTag）圆角（设计 dp）：1.5 = 3px。 */
    const val TAG_DP = 1.5f

    /** 按钮圆角（设计 dp）：4 = 8px（主 / 次按钮）。 */
    const val BTN_DP = 4f

    /** 小按钮圆角（设计 dp）：3 = 6px。 */
    const val SMALL_BTN_DP = 3f

    /** 胶囊 / 药丸圆角下限（设计 dp）：3 = 6px（兼容旧调用）。 */
    const val PILL_MIN_DP = 3f

    /** 胶囊 / 药丸全圆角（设计 dp）：999 → 任意高度都呈胶囊形（仅旧 API 兼容，A 页面用 4dp 纸卡按钮）。 */
    const val PILL_DP = 999f

    /** 键帽圆角（设计 dp）：2.5 = 5px（A：键帽 1px #CDBA9F、圆角 2.5dp）。 */
    const val KEYCAP_DP = 2.5f

    /** 行 / 结果行圆角（设计 dp）：4 = 8px。 */
    const val ROW_DP = 4f

    /** 描边宽度（设计 dp）：0.5 → 1px 细线（唯一的描边宽度）。 */
    const val HAIRLINE_DP = 0.5f

    /** 焦点环宽度（设计 dp）：1.5 = 3px @主盒。 */
    const val RING_DP = 1.5f

    /** 焦点缩放常量（全站取消焦点放大：= 1.0，只保留 3px 焦点环）。 */
    const val FOCUS_SCALE = 1.0f

    /** 顶栏品牌印章/小图标圆角（设计 dp）：3 = 6px。 */
    const val BADGE_DP = 3f

    /** 1px 细线实际像素（任何密度下至少 1px，避免 hairline 消失）。 */
    fun hairlinePx(): Int = UiScale.dp(HAIRLINE_DP).coerceAtLeast(1)

    /** 焦点环实际像素（主盒 3px；小分辨率至少 3px，焦点始终看得见）。 */
    fun ringPx(): Int = UiScale.dp(RING_DP).coerceAtLeast(3)
}

/**
 * vc28 方向 A「宋韵食帖」公共表面工厂（全部颜色取 `R.color.*` token，不写十六进制字面量）：
 * - [card]：纸卡 = `paper_card` 不透明底 + 1px `rule_card` + 圆角 4dp + 轻阴影（2px 6px 7% 暖棕 `paper_shadow`）；
 * - [frame]：相框（Hero / 详情封面）= `paper_frame` + 1px `rule_main` + 圆角 3dp + 阴影 `shadow_frame`（10%）；
 * - [hero]：同相框规格；[tip]：纸卡规格；[soft]：轻卡（`paper_frame` + 1px `rule_card` + 轻阴影）；
 * - [primaryButton] / [primaryButtonStates]：主按钮 = 墨 `btn_primary_bg #2A1C12` 实底 + 1px `btn_primary_line` +
 *   圆角 4dp（文字 `on_primary #FCF6EA` 由调用方设）；聚焦 / 按下 = 墨底 + ring 3px；
 * - [ghostButton]：次按钮 = 透明底 + 1px `btn_ghost_line #C6B292` + 圆角 4dp；
 * - [smallButton]：小按钮 = 半透明纸白 `btn_small_bg` + 1px `btn_small_line #D3C1A6` + 圆角 3dp；
 * - [chipTag]：朱砂细框标签 = 1px `cinnabar_soft` + 圆角 1.5dp（朱砂字由调用方 `cinnabar` 设）；
 * - [doubleRuleH] / [doubleRuleV]：细双线（1px `rule_strong` + 4px gap + 1px `rule_soft`，全稿唯一线型）；
 * - [pill] / [photoGlow] 兼容保留（旧调用不破）。
 * 卡片一律不透明、不叠纹理（纹理只在底层 backdrop），不用 blur / 滤镜 / 渐变遮罩；焦点环/文字色等 token 统一。
 */
object TvSurfaces {

    /** 照片暖晕：设计 dp 半径（30 设计 dp = 60px 效果图）—— 兼容保留（A 视觉已减弱）。 */
    const val PHOTO_GLOW_SPREAD_DP = 30f

    /** 照片暖晕峰值 alpha 参考值（实际以 colors.xml 的 `photo_glow` token alpha 为准）。 */
    const val PHOTO_GLOW_ALPHA = 0.20f

    /** 纸卡阴影：外扩（blur 半径）设计 dp = 3（6px），下移 1dp（2px），2 层，7% 暖棕。 */
    const val CARD_SHADOW_SPREAD_DP = 3f
    const val CARD_SHADOW_DY_DP = 1f
    const val CARD_SHADOW_LAYERS = 2

    /** 相框阴影：外扩设计 dp = 8（16px），下移 3dp（6px），3 层，10% 暖棕。 */
    const val FRAME_SHADOW_SPREAD_DP = 8f
    const val FRAME_SHADOW_DY_DP = 3f
    const val FRAME_SHADOW_LAYERS = 3

    /** 细双线：线宽 1px（0.5 设计 dp）×2 + 间隙 2 设计 dp（4px）；总厚 3 设计 dp。 */
    const val DOUBLE_RULE_GAP_DP = 2f

    /** 纸卡：`paper_card` 不透明底 + 1px `rule_card` + 圆角 4dp + 轻阴影（2px 6px 7% 暖棕）。 */
    fun card(context: Context, radiusDesign: Float = 4f): Drawable {
        val radius = UiScale.dpf(radiusDesign)
        val fill = Shapes.roundRect(
            context.color(R.color.paper_card),
            radius,
            context.color(R.color.rule_card),
            TvRadii.hairlinePx(),
        )
        return Shapes.layer(cardShadow(context, radius), fill)
    }

    /** 相框（Hero / 详情封面）：`paper_frame` 纸白内衬 + 1px `rule_main` + 圆角 3dp + 阴影 10%。 */
    fun frame(context: Context, radiusDesign: Float = 3f): Drawable {
        val radius = UiScale.dpf(radiusDesign)
        val fill = Shapes.roundRect(
            context.color(R.color.paper_frame),
            radius,
            context.color(R.color.rule_main),
            TvRadii.hairlinePx(),
        )
        return Shapes.layer(frameShadow(context, radius), fill)
    }

    /** Hero 相框：同 [frame] 规格（纸白内衬 5dp 由布局 padding 提供，封面图圆角 [TvRadii.FRAME_IMAGE_DP]）。 */
    fun hero(context: Context, radiusDesign: Float = 3f): Drawable = frame(context, radiusDesign)

    /** 今日小技巧 / 提示卡：纸卡规格（`paper_card` + 1px `rule_card` + 圆角 4dp + 轻阴影）。 */
    fun tip(context: Context, radiusDesign: Float = 4f): Drawable = card(context, radiusDesign)

    /** 轻卡（小按钮底 / 场景行 / 弹层）：`paper_frame` + 1px `rule_card` + 轻阴影。 */
    fun soft(context: Context, radiusDesign: Float = 4f): Drawable {
        val radius = UiScale.dpf(radiusDesign)
        val fill = Shapes.roundRect(
            context.color(R.color.paper_frame),
            radius,
            context.color(R.color.rule_card),
            TvRadii.hairlinePx(),
        )
        return Shapes.layer(cardShadow(context, radius), fill)
    }

    /** 次按钮（透明底 + 1px `btn_ghost_line #C6B292` + 圆角 4dp）。 */
    fun ghostButton(context: Context, radiusDesign: Float = TvRadii.BTN_DP): Drawable =
        Shapes.roundRect(
            Color.TRANSPARENT,
            UiScale.dpf(radiusDesign),
            context.color(R.color.btn_ghost_line),
            TvRadii.hairlinePx(),
        )

    /** 小按钮（换一桌 / 全部 N 道）：半透明纸白 `btn_small_bg` + 1px `btn_small_line #D3C1A6` + 圆角 3dp。 */
    fun smallButton(context: Context, radiusDesign: Float = TvRadii.SMALL_BTN_DP): Drawable =
        Shapes.roundRect(
            context.color(R.color.btn_small_bg),
            UiScale.dpf(radiusDesign),
            context.color(R.color.btn_small_line),
            TvRadii.hairlinePx(),
        )

    /** 朱砂细框标签（荤/素/汤）：透明底 + 1px `cinnabar_soft` + 圆角 1.5dp（文字用 `cinnabar`）。 */
    fun chipTag(context: Context, radiusDesign: Float = TvRadii.TAG_DP): Drawable =
        Shapes.roundRect(
            Color.TRANSPARENT,
            UiScale.dpf(radiusDesign),
            context.color(R.color.cinnabar_soft),
            TvRadii.hairlinePx(),
        )

    /** 细双线（横）：1px `rule_strong` + 4px gap + 1px `rule_soft`（总厚 3 设计 dp = 6px）。 */
    fun doubleRuleH(context: Context): Drawable = DoubleRuleDrawable(context, horizontal = true)

    /** 细双线（竖）：同上，竖向（宽 3 设计 dp = 6px，用于详情两栏之间）。 */
    fun doubleRuleV(context: Context): Drawable = DoubleRuleDrawable(context, horizontal = false)

    /** 小的描边药丸（旧 API 兼容）：fill + 1px stroke + 指定圆角。 */
    fun pill(context: Context, fill: Int, stroke: Int, radiusDesign: Float = TvRadii.PILL_DP, strokeDp: Float = TvRadii.HAIRLINE_DP): Drawable =
        Shapes.roundRect(fill, UiScale.dpf(radiusDesign), stroke, UiScale.dp(strokeDp).coerceAtLeast(1))

    /**
     * 照片暖晕（颜色取 colors.xml 的 `photo_glow` token）：由外向内叠若干层暖橙 alpha。
     * A 视觉不用发光，DetailActivity 保留调用只作极淡过渡（已减弱到 20%）。
     */
    fun photoGlow(
        context: Context,
        radiusDesign: Float = TvRadii.CARD_DP,
        spreadDesign: Float = PHOTO_GLOW_SPREAD_DP,
    ): Drawable {
        val token = context.color(R.color.photo_glow)
        val peak = (Color.alpha(token) / 255f).takeIf { it > 0f } ?: PHOTO_GLOW_ALPHA
        return PhotoGlowDrawable(
            radiusPx = UiScale.dpf(radiusDesign),
            spreadPx = UiScale.dpf(spreadDesign),
            peakAlpha = peak,
            color = token,
        )
    }

    /** 主按钮底：墨 `btn_primary_bg #2A1C12` 实底 + 1px `btn_primary_line` + 圆角 4dp（文字 `on_primary #FCF6EA`）。 */
    fun primaryButton(context: Context, radiusDesign: Float = TvRadii.BTN_DP): Drawable {
        val radius = UiScale.dpf(radiusDesign)
        return Shapes.roundRect(
            context.color(R.color.btn_primary_bg),
            radius,
            context.color(R.color.btn_primary_line),
            TvRadii.hairlinePx(),
        )
    }

    /**
     * 主按钮全状态：未聚焦 = 墨底 + 1px line；聚焦 / 按下 = 墨底 + 柔晕 + ring `#D9741F` 焦点环（3px @主盒）。
     */
    fun primaryButtonStates(context: Context, radiusDesign: Float = TvRadii.BTN_DP): StateListDrawable =
        FocusVisual.solidButtonStates(
            context = context,
            fillColor = context.color(R.color.btn_primary_bg),
            lineColor = context.color(R.color.btn_primary_line),
            radiusDesign = radiusDesign,
            tier = FocusTier.BUTTON,
        )

    /**
     * 危险确认按钮全状态（vc32 G-13：清空 / 回滚等不可撤销操作的确认键）：
     * 未聚焦 = 朱砂 `cinnabar` 实底 + 1px `cinnabar` 边；聚焦 / 按下 = 朱砂底 + 柔晕 + ring `#D9741F` 焦点环（3px）。
     * 文字用 `on_primary`（奶白），与墨底主按钮同规格、仅底色换朱砂。
     */
    fun dangerButtonStates(context: Context, radiusDesign: Float = TvRadii.BTN_DP): StateListDrawable =
        FocusVisual.solidButtonStates(
            context = context,
            fillColor = context.color(R.color.cinnabar),
            lineColor = context.color(R.color.cinnabar),
            radiusDesign = radiusDesign,
            tier = FocusTier.BUTTON,
        )

    /** 纸卡轻阴影（`paper_shadow` 7% 暖棕：2px 下移 + 6px blur ≈ 1dp / 3dp，2 层）。 */
    private fun cardShadow(context: Context, radiusPx: Float): Drawable = PaperShadowDrawable(
        radiusPx = radiusPx,
        spreadPx = UiScale.dpf(CARD_SHADOW_SPREAD_DP),
        dyPx = UiScale.dpf(CARD_SHADOW_DY_DP),
        layers = CARD_SHADOW_LAYERS,
        color = context.color(R.color.paper_shadow),
    )

    /** 相框阴影（`shadow_frame` 10% 暖棕：6px 下移 + 16px blur ≈ 3dp / 8dp，3 层）。 */
    private fun frameShadow(context: Context, radiusPx: Float): Drawable = PaperShadowDrawable(
        radiusPx = radiusPx,
        spreadPx = UiScale.dpf(FRAME_SHADOW_SPREAD_DP),
        dyPx = UiScale.dpf(FRAME_SHADOW_DY_DP),
        layers = FRAME_SHADOW_LAYERS,
        color = context.color(R.color.shadow_frame),
    )
}

/**
 * 纸卡 / 相框柔和暖棕阴影（颜色取 `paper_shadow` / `shadow_frame` token）：
 * 由外向内叠 [layers] 层圆角矩形，每层自卡片边界**向外扩** `spreadPx * f` 并整体下移 [dyPx]，
 * 外层 alpha 更低（base/layers → base），视觉是轻软投影，无硬黑边；draw 内零对象分配。
 */
private class PaperShadowDrawable(
    private val radiusPx: Float,
    private val spreadPx: Float,
    private val dyPx: Float,
    private val layers: Int,
    color: Int,
) : Drawable() {

    private val baseAlpha: Int = Color.alpha(color)

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        this.color = color
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.isEmpty || spreadPx <= 0f || layers <= 0) return
        val l = b.left.toFloat()
        val t = b.top.toFloat()
        val r = b.right.toFloat()
        val bt = b.bottom.toFloat()
        // 由外（最大、最淡）向内（最小、最实）绘制
        for (k in layers - 1 downTo 0) {
            val f = (k + 1) / layers.toFloat()
            val out = spreadPx * f
            val alphaScale = 1f - k / layers.toFloat()
            paint.alpha = (baseAlpha * alphaScale + 0.5f).toInt().coerceIn(0, 255)
            val rr = radiusPx + out
            canvas.drawRoundRect(l - out, t - out + dyPx, r + out, bt + out + dyPx, rr, rr, paint)
        }
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha.coerceIn(0, 255)
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

/**
 * 细双线 drawable（A 视觉全稿唯一线型）：1px `rule_strong #CBB794` + 4px gap（2 设计 dp）+ 1px `rule_soft #DDCDB2`。
 * 横向：总高 3 设计 dp；竖向：总宽 3 设计 dp。颜色全部取 token，不写十六进制。
 */
private class DoubleRuleDrawable(
    context: Context,
    private val horizontal: Boolean,
) : Drawable() {

    private val strongColor: Int = context.color(R.color.rule_strong)
    private val softColor: Int = context.color(R.color.rule_soft)
    private val linePx: Float = TvRadii.hairlinePx().toFloat()
    private val gapPx: Float = UiScale.dpf(TvSurfaces.DOUBLE_RULE_GAP_DP)

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.isEmpty) return
        val l = b.left.toFloat()
        val t = b.top.toFloat()
        val r = b.right.toFloat()
        val bt = b.bottom.toFloat()
        paint.color = strongColor
        if (horizontal) {
            canvas.drawRect(l, t, r, t + linePx, paint)
            paint.color = softColor
            val y2 = t + linePx + gapPx
            canvas.drawRect(l, y2, r, (y2 + linePx).coerceAtMost(bt), paint)
        } else {
            canvas.drawRect(l, t, l + linePx, bt, paint)
            paint.color = softColor
            val x2 = l + linePx + gapPx
            canvas.drawRect(x2, t, (x2 + linePx).coerceAtMost(r), bt, paint)
        }
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha.coerceIn(0, 255)
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

/**
 * 照片暖晕 drawable（颜色取 `photo_glow` token 的 RGB，峰值 alpha 取 token 的 alpha）：由外向内叠 [STEPS] 层
 * 圆角矩形，alpha 0 → [peakAlpha] 递增，最外层落在 view 边界、最内层内缩 [spreadPx]。
 * 无 shader、无 Bitmap，draw 内只改 Paint 标量，不分配对象。
 */
private class PhotoGlowDrawable(
    private val radiusPx: Float,
    private val spreadPx: Float,
    private val peakAlpha: Float,
    color: Int,
) : Drawable() {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        this.color = color
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.isEmpty || spreadPx <= 0f) return
        val l = b.left.toFloat()
        val t = b.top.toFloat()
        val r = b.right.toFloat()
        val bt = b.bottom.toFloat()
        for (i in 0 until STEPS) {
            val f = (i + 1) / STEPS.toFloat()
            val inset = spreadPx * (1f - f)
            paint.alpha = (peakAlpha * f * 255f + 0.5f).toInt().coerceIn(0, 255)
            val rr = (radiusPx + inset).coerceAtLeast(0f)
            canvas.drawRoundRect(l + inset, t + inset, r - inset, bt - inset, rr, rr, paint)
        }
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha.coerceIn(0, 255)
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    private companion object {
        const val STEPS = 10
    }
}
