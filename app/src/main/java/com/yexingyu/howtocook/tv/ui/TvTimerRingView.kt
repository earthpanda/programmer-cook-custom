package com.yexingyu.howtocook.tv.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.util.AttributeSet
import android.util.TypedValue
import android.view.View
import com.yexingyu.howtocook.tv.logic.CookingTimers

/**
 * 做饭模式计时卡的自绘圆环（0.4.0）：
 * - 环形进度 = 剩余秒数 / 总秒数，从 12 点方向顺时针（12 点起，Rounded 端头）；
 * - 中心大数字为 `mm:ss`（满 1 小时 `h:mm:ss`），文本过宽时按内圈宽度自动缩小；
 * - 底环 `#3D2D22`、进度 `#FF9A52`、内圈底 `#1C1410`、数字 `#FFF3E6`；
 * - 只负责绘制，不含任何计时逻辑与定时器：调用方设置 [totalSeconds] / [remainingSeconds]
 *   （或一次调用 [setTime]）即可，内部自动 invalidate。
 */
class TvTimerRingView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = UiScale.dpf(STROKE_DESIGN_DP)
        color = TRACK_COLOR
    }

    private val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = UiScale.dpf(STROKE_DESIGN_DP)
        color = PROGRESS_COLOR
    }

    private val innerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = INNER_COLOR
    }

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = TEXT_COLOR
        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }

    private val arcRect = RectF()

    /** 总秒数（≤0 时视为无进度）。 */
    var totalSeconds: Int = 0
        set(value) {
            val next = value.coerceAtLeast(0)
            if (field == next) return
            field = next
            invalidate()
        }

    /** 剩余秒数（超过总秒数按满环绘制）。 */
    var remainingSeconds: Int = 0
        set(value) {
            val next = value.coerceAtLeast(0)
            if (field == next) return
            field = next
            invalidate()
        }

    /** 一次设置剩余 / 总秒数（用于每次 tick 刷新）。 */
    fun setTime(remainingSeconds: Int, totalSeconds: Int) {
        val total = totalSeconds.coerceAtLeast(0)
        val remaining = remainingSeconds.coerceIn(0, total)
        if (this.totalSeconds == total && this.remainingSeconds == remaining) return
        this.totalSeconds = total
        this.remainingSeconds = remaining
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val desired = UiScale.dp(DESIGN_SIZE_DP)
        val w = resolveSize(desired, widthMeasureSpec)
        val h = resolveSize(desired, heightMeasureSpec)
        val side = minOf(w, h)
        setMeasuredDimension(side, side)
    }

    override fun onDraw(canvas: Canvas) {
        val size = minOf(width, height).toFloat()
        if (size <= 0f) return
        val stroke = progressPaint.strokeWidth.coerceAtMost(size / 3f)
        val cx = width / 2f
        val cy = height / 2f
        val radius = ((size - stroke) / 2f).coerceAtLeast(0f)
        if (radius <= 0f) return

        // 内圈深底
        val innerRadius = (radius - stroke / 2f).coerceAtLeast(0f)
        canvas.drawCircle(cx, cy, innerRadius, innerPaint)

        // 底环
        trackPaint.strokeWidth = stroke
        canvas.drawCircle(cx, cy, radius, trackPaint)

        // 进度环：剩余 / 总秒数
        val fraction = if (totalSeconds > 0) {
            (remainingSeconds.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
        if (fraction > 0f) {
            progressPaint.strokeWidth = stroke
            arcRect.set(cx - radius, cy - radius, cx + radius, cy + radius)
            canvas.drawArc(arcRect, START_ANGLE, SWEEP_ANGLE * fraction, false, progressPaint)
        }

        // 中心数字（mm:ss；过宽则缩小放进内圈）
        val text = CookingTimers.format(remainingSeconds)
        val basePx = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP,
            UiScale.sp(TEXT_DESIGN_SP, 12f),
            resources.displayMetrics,
        )
        textPaint.textSize = basePx
        val measured = textPaint.measureText(text)
        val maxWidth = innerRadius * 2f * 0.9f
        if (measured > maxWidth && measured > 0f) {
            textPaint.textSize = (basePx * (maxWidth / measured)).coerceAtLeast(1f)
        }
        val fm = textPaint.fontMetrics
        val baseline = cy - (fm.ascent + fm.descent) / 2f
        canvas.drawText(text, cx, baseline, textPaint)
    }

    companion object {
        /** 圆环设计尺寸（设计 dp）。 */
        const val DESIGN_SIZE_DP = 110f
        /** 环宽（设计 dp）。 */
        const val STROKE_DESIGN_DP = 8f
        /** 中心数字字号（设计 sp）。 */
        const val TEXT_DESIGN_SP = 26f

        private const val START_ANGLE = -90f
        private const val SWEEP_ANGLE = 360f

        /** 底环 #3D2D22。 */
        val TRACK_COLOR = 0xFF3D2D22.toInt()
        /** 进度暖橙 #FF9A52。 */
        val PROGRESS_COLOR = 0xFFFF9A52.toInt()
        /** 内圈深底 #1C1410。 */
        val INNER_COLOR = 0xFF1C1410.toInt()
        /** 中心数字 #FFF3E6。 */
        val TEXT_COLOR = 0xFFFFF3E6.toInt()
    }
}
