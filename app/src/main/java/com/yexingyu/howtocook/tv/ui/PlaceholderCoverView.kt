package com.yexingyu.howtocook.tv.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.util.AttributeSet
import android.util.TypedValue
import android.view.View
import com.yexingyu.howtocook.tv.data.PlaceholderGlyph
import com.yexingyu.howtocook.tv.data.PlaceholderPalette
import com.yexingyu.howtocook.tv.data.PlaceholderPaletteMap
import com.yexingyu.howtocook.tv.data.PlaceholderPalettes
import com.yexingyu.howtocook.tv.data.Recipe
import kotlin.math.max

/**
 * 占位封面（缺图卡片）：按 placeholder.json 的分类配色 + 图形 + 首字水印 + 右上角标绘制。
 *
 * 图层顺序对齐 placeholder.json 的 layers：
 * 1) 135° 分类渐变 → 2) 45° 细斜纹 → 3) 左上分类图标（h×0.14）
 * → 4) 右下首字水印（0.62h、26% 透明）→ 5) 底部 4px 分类色条 → 6) 右上分类角标。
 *
 * 设计画布固定 480×270（1080p 下的 16:9 卡片），所有尺寸按 h/270 等比缩放；
 * 角标字号下限取 12sp（tv-design-rules #7/#45 的最小字号）。
 */
class PlaceholderCoverView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : View(context, attrs, defStyleAttr) {

    var palette: PlaceholderPalette = PlaceholderPalettes.DEFAULT_FALLBACK
        set(value) {
            field = value
            invalidate()
        }

    var glyph: String = DEFAULT_GLYPH
        set(value) {
            field = value.ifEmpty { DEFAULT_GLYPH }
            invalidate()
        }

    var badgeText: String = ""
        set(value) {
            field = value
            invalidate()
        }

    var showBadge: Boolean = true
        set(value) {
            field = value
            invalidate()
        }

    private val contentPath = Path()
    private val contentRect = RectF()
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val stripePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0x09FFFFFF
    }
    private val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val glyphPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        flags = flags or Paint.SUBPIXEL_TEXT_FLAG
    }
    private val badgeBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0x800A0705.toInt()
    }
    private val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        flags = flags or Paint.SUBPIXEL_TEXT_FLAG
    }

    private val minBadgeTextPx: Float
        get() = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP,
            MIN_BADGE_SP,
            resources.displayMetrics,
        )

    /** 绑定一条菜谱：取分类配色 + 首字 + 角标文本。 */
    fun bind(recipe: Recipe, palettes: PlaceholderPaletteMap) {
        val resolved = palettes.forCategory(recipe.category)
        palette = resolved
        glyph = recipe.placeholderGlyph
        badgeText = recipe.categoryName.ifEmpty { resolved.nameZh }
        contentDescription = "${recipe.name} 占位封面"
    }

    /** 绑定一条菜谱：直接给已解析好的配色。 */
    fun bind(recipe: Recipe, palette: PlaceholderPalette) {
        this.palette = palette
        glyph = recipe.placeholderGlyph
        badgeText = recipe.categoryName.ifEmpty { palette.nameZh }
        contentDescription = "${recipe.name} 占位封面"
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val scale = h / DESIGN_HEIGHT
        val corner = DESIGN_CORNER_RADIUS * scale

        contentPath.reset()
        contentRect.set(0f, 0f, w, h)
        contentPath.addRoundRect(contentRect, corner, corner, Path.Direction.CW)

        canvas.save()
        canvas.clipPath(contentPath)

        // 1) 分类渐变（135°：左上 → 右下）
        fillPaint.shader = LinearGradient(
            0f, 0f, w, h,
            intArrayOf(palette.topColor, palette.bottomColor),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, w, h, fillPaint)
        fillPaint.shader = null

        // 2) 45° 细斜纹（2px，间距 14px，白色 3.5%）
        stripePaint.strokeWidth = STRIPE_WIDTH * scale
        val step = STRIPE_SPACING * scale
        var x = -h
        while (x < w + h) {
            canvas.drawLine(x, h, x + h, 0f, stripePaint)
            x += step
        }

        // 3) 左上角分类图标（(18,16)，尺寸 = 卡高 × 0.14）
        iconPaint.color = palette.tint
        PlaceholderIconArt.draw(
            canvas = canvas,
            slug = palette.iconSlug,
            left = ICON_LEFT * scale,
            top = ICON_TOP * scale,
            size = h * ICON_SIZE_RATIO,
            paint = iconPaint,
        )

        // 4) 右下角首字水印（0.62h，tint 26%）
        drawGlyph(canvas, w, h, scale)

        // 5) 底部 4px 分类色条
        fillPaint.color = palette.accent
        canvas.drawRect(0f, h - BOTTOM_BAR_HEIGHT * scale, w, h, fillPaint)

        // 6) 右上角分类角标
        if (showBadge) drawBadge(canvas, w, scale)

        canvas.restore()
    }

    private fun drawGlyph(canvas: Canvas, w: Float, h: Float, scale: Float) {
        val text = glyph
        glyphPaint.textSize = h * GLYPH_SIZE_RATIO
        glyphPaint.color = (palette.tint and 0x00FFFFFF) or (GLYPH_ALPHA shl 24)
        val metrics = glyphPaint.fontMetrics
        val baseline = h - BOTTOM_BAR_HEIGHT * scale - metrics.descent
        val left = w - GLYPH_RIGHT_PADDING * scale - glyphPaint.measureText(text)
        canvas.drawText(text, left, baseline, glyphPaint)
    }

    private fun drawBadge(canvas: Canvas, w: Float, scale: Float) {
        val text = badgeText
        if (text.isEmpty()) return
        badgeTextPaint.textSize = max(BADGE_TEXT_SIZE * scale, minBadgeTextPx)
        badgeTextPaint.color = palette.tint
        val metrics = badgeTextPaint.fontMetrics
        val textWidth = badgeTextPaint.measureText(text)
        val padH = BADGE_PAD_H * scale
        val padV = BADGE_PAD_V * scale
        val height = metrics.descent - metrics.ascent + padV * 2f
        val right = w - BADGE_MARGIN * scale
        val left = right - (textWidth + padH * 2f)
        val top = BADGE_MARGIN * scale
        val radius = height / 2f
        canvas.drawRoundRect(left, top, right, top + height, radius, radius, badgeBgPaint)
        canvas.drawText(text, left + padH, top + padV - metrics.ascent, badgeTextPaint)
    }

    private companion object {
        const val DESIGN_HEIGHT = 270f
        const val DESIGN_CORNER_RADIUS = 16f
        const val STRIPE_WIDTH = 2f
        const val STRIPE_SPACING = 14f
        const val ICON_LEFT = 18f
        const val ICON_TOP = 16f
        const val ICON_SIZE_RATIO = 0.14f
        const val GLYPH_SIZE_RATIO = 0.62f
        const val GLYPH_ALPHA = 0x42 // 26%
        const val GLYPH_RIGHT_PADDING = 10f
        const val BOTTOM_BAR_HEIGHT = 4f
        const val BADGE_TEXT_SIZE = 15f
        const val BADGE_PAD_H = 11f
        const val BADGE_PAD_V = 3f
        const val BADGE_MARGIN = 12f
        const val MIN_BADGE_SP = 12f
        const val DEFAULT_GLYPH = "菜"
    }
}
