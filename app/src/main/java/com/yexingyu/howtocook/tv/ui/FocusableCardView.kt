package com.yexingyu.howtocook.tv.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.widget.LinearLayout
import com.yexingyu.howtocook.tv.R

/**
 * 可聚焦卡片 / 行的基类（LinearLayout）：聚焦时缩放（默认 1.05）、抬升 z 序，
 * 并在内容之上绘制「ring 描边（#FFB37A）+ 外发光（#FF7A2F 20%）」（tv-design-rules #15 / #16 / #43）。
 * 父容器需设置 clipChildren=false 才能看到放大与光晕。
 */
open class FocusableCardView @JvmOverloads constructor(
    context: Context,
    private val cornerRadiusDesign: Float = 8f,
    private val focusedScale: Float = 1.05f,
    private val drawFocusRing: Boolean = true,
) : LinearLayout(context) {

    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = context.color(R.color.ring)
    }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0x33FF7A2F
    }

    /** 外部监听焦点变化（缩放 / 描边仍由本类维护）。 */
    var onFocusChanged: ((Boolean) -> Unit)? = null

    private val ringWidth: Float get() = UiScale.dpf(1.5f).coerceAtLeast(2f)
    private val glowWidth: Float get() = UiScale.dpf(3.5f).coerceAtLeast(3f)

    init {
        orientation = VERTICAL
        isFocusable = true
        isFocusableInTouchMode = false
        clipChildren = false
        setWillNotDraw(false)
        setOnFocusChangeListener { _, hasFocus ->
            animate()
                .scaleX(if (hasFocus) focusedScale else 1f)
                .scaleY(if (hasFocus) focusedScale else 1f)
                .setDuration(if (hasFocus) 110L else 80L)
                .start()
            translationZ = if (hasFocus) 2f else 0f
            invalidate()
            onFocusChanged?.invoke(hasFocus)
        }
    }

    override fun dispatchDraw(canvas: Canvas) {
        super.dispatchDraw(canvas)
        if (!drawFocusRing || !isFocused) return
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val radius = UiScale.dpf(cornerRadiusDesign)

        glowPaint.strokeWidth = glowWidth
        val glowInset = glowWidth / 2f + ringWidth
        if (w > glowInset * 2 && h > glowInset * 2) {
            canvas.drawRoundRect(glowInset, glowInset, w - glowInset, h - glowInset, radius, radius, glowPaint)
        }
        ringPaint.strokeWidth = ringWidth
        val ringInset = ringWidth / 2f
        canvas.drawRoundRect(ringInset, ringInset, w - ringInset, h - ringInset, radius, radius, ringPaint)
    }
}

/** 行式可聚焦项（备料清单行、搜索结果行）：小圆角 + 轻微缩放。 */
open class FocusableRowView @JvmOverloads constructor(
    context: Context,
    cornerRadiusDesign: Float = 6f,
    focusedScale: Float = 1.015f,
) : FocusableCardView(context, cornerRadiusDesign, focusedScale)
