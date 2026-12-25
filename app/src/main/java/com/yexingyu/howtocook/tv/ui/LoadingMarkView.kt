package com.yexingyu.howtocook.tv.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.Gravity
import android.view.View
import android.view.animation.LinearInterpolator
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.yexingyu.howtocook.tv.R
import kotlin.math.PI
import kotlin.math.cos

/**
 * vc33（G-15 + P-004）「宋韵食帖」冷启动加载标记：
 * 纸底上居中 `seal_shi`（56 设计 dp，非焦点）＋ 一行文案（「正在翻开菜谱…」，无衬线不阻塞主线程字体解析）＋
 * 轻量自绘三点脉动进度指示（[PulseDotsView]，Canvas + ValueAnimator，不引入依赖、不阻塞主线程）。
 */
class LoadingMarkView(
    context: Context,
    initialMessage: CharSequence,
) : LinearLayout(context) {

    private val sealView: ImageView
    private val statusText: TextView
    private val dotsView: PulseDotsView

    init {
        orientation = VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        isFocusable = false
        isFocusableInTouchMode = false
        clipChildren = false

        val sealSize = UiScale.dp(SEAL_SIZE_DP)
        sealView = ImageView(context).apply {
            setImageResource(R.drawable.seal_shi)
            scaleType = ImageView.ScaleType.FIT_CENTER
            isFocusable = false
            isClickable = false
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        addView(sealView, LayoutParams(sealSize, sealSize))

        statusText = context.textView(initialMessage, TEXT_SP, context.color(R.color.t_2)).apply {
            gravity = Gravity.CENTER
            maxLines = 2
            setDesignPadding(TvActivity.SAFE_SIDE_DP, 0f, TvActivity.SAFE_SIDE_DP, 0f)
        }
        addView(statusText, linearParams(width = LayoutParams.WRAP_CONTENT, top = TEXT_TOP_DP))

        dotsView = PulseDotsView(context)
        addView(dotsView, linearParams(width = UiScale.dp(DOTS_WIDTH_DP), height = UiScale.dp(DOTS_HEIGHT_DP), top = DOTS_TOP_DP))
    }

    /** 加载失败时切换为错误提示并隐藏脉动进度点。 */
    fun showError(message: CharSequence) {
        statusText.text = message
        dotsView.stop()
        dotsView.visibility = GONE
    }

    private class PulseDotsView(context: Context) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = context.color(R.color.cinnabar)
        }
        private var phase = 0f
        private var animator: ValueAnimator? = null

        init {
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
            isFocusable = false
        }

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            if (visibility == VISIBLE) start()
        }

        override fun onDetachedFromWindow() {
            stop()
            super.onDetachedFromWindow()
        }

        fun start() {
            if (animator != null) return
            animator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = ANIM_DURATION_MS
                repeatCount = ValueAnimator.INFINITE
                interpolator = LinearInterpolator()
                addUpdateListener { anim ->
                    phase = anim.animatedValue as Float
                    invalidate()
                }
                start()
            }
        }

        fun stop() {
            animator?.cancel()
            animator = null
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cy = height / 2f
            val centerX = width / 2f
            val step = UiScale.dpf(DOT_STEP_DP)
            val baseR = UiScale.dpf(DOT_RADIUS_DP)
            for (i in 0 until DOT_COUNT) {
                val offset = (phase - i * 0.22f) * 2f * PI.toFloat()
                val wave = (cos(offset) + 1f) * 0.5f
                paint.alpha = ((0.26f + 0.74f * wave) * 255f).toInt().coerceIn(0, 255)
                val r = baseR * (0.82f + 0.26f * wave)
                val cx = centerX + (i - 1) * step
                canvas.drawCircle(cx, cy, r, paint)
            }
        }
    }

    companion object {
        private const val SEAL_SIZE_DP = 56f
        private const val TEXT_SP = 14f
        private const val TEXT_TOP_DP = 14f
        private const val DOTS_TOP_DP = 12f
        private const val DOTS_WIDTH_DP = 44f
        private const val DOTS_HEIGHT_DP = 12f
        private const val DOT_COUNT = 3
        private const val DOT_RADIUS_DP = 2.6f
        private const val DOT_STEP_DP = 11f
        private const val ANIM_DURATION_MS = 1200L
    }
}
