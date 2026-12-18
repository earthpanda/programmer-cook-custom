package com.yexingyu.howtocook.tv.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import com.yexingyu.howtocook.tv.R

/**
 * 细进度条（首页「继续做饭」卡：5px 轨道 + 暖白进度条，圆角）。
 * 只做展示，不接收焦点；进度值 0..100。
 */
class TvProgressBar @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    private var percent = 0
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.color(R.color.progress_track)
        style = Paint.Style.FILL
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.color(R.color.progress_fill)
        style = Paint.Style.FILL
    }

    fun setPercent(value: Int) {
        val clamped = value.coerceIn(0, 100)
        if (clamped == percent) return
        percent = clamped
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val h = height.toFloat()
        if (w() <= 0f || h <= 0f) return
        val r = h / 2f
        canvas.drawRoundRect(0f, 0f, w(), h, r, r, trackPaint)
        if (percent > 0) {
            val fillWidth = (w() * percent / 100f).coerceAtLeast(h)
            canvas.drawRoundRect(0f, 0f, fillWidth, h, r, r, fillPaint)
        }
    }

    private fun w(): Float = width.toFloat()
}
