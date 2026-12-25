package com.yexingyu.howtocook.tv.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.widget.LinearLayout
import com.yexingyu.howtocook.tv.R

/**
 * 可聚焦卡片 / 行的基类（LinearLayout）：vc21 起**全站取消焦点放大**（操作者：处理不好就别做选中放大，挂个边框就好）——
 * 聚焦时不做任何 scale 动画 / 变化（scale 恒为 1.0）、**也不设 translationZ / elevation（固定 0，避免快滚时子 View 抬升 z 层异常）**，
 * 只 `invalidate()` + 在**自身边界**绘制焦点环：
 * 「ring 描边（取 `R.color.ring` token，3px @主盒，贴边内探 1.5 设计 dp）+ 同色 20% 暖光外发光（内探至 5 设计 dp）」
 * —— 全屏只有当前焦点这一处出现焦点环（tv-design-rules #15 / #16 / #43）。
 *
 * 焦点环不压字（§11.5）：环与光晕只落在 [0, 5] 设计 dp 这一圈边界上（[RING_WIDTH_DP] 1.5 + [GLOW_WIDTH_DP] 3.5
 * = [RING_INTRUDE_DP] 5 设计 dp）；内容子 View 仍照旧留 ≥ 6 设计 dp 内边距（RecipeCardView 的 CARD_PAD_*），
 * 环永远落在内边距里，不会压到封面 / 菜名 / 副信息。
 * 父容器需设置 clipChildren=false 才能看到暖光外发光（不再有放大溢出，但光晕仍会探出 5 设计 dp）。
 * 环宽 / 焦点缩放与 `TvRadii.RING_DP` / `TvRadii.FOCUS_SCALE`（vc21 = 1.0，不放大）同口径，色值一律走 token
 * → 视觉底座换主题时卡片焦点自动跟随。
 */
open class FocusableCardView @JvmOverloads constructor(
    context: Context,
    private val cornerRadiusDesign: Float = 8f,
    /**
     * 焦点缩放：vc21 全站取消焦点放大，**一律 1.0**（不再做 scale 动画）。
     * 参数仅为调用方（MainActivity / SearchActivity / RecipeCardView …）源码兼容保留，传任何值都不会放大。
     */
    @Suppress("UNUSED_PARAMETER")
    private val focusedScale: Float = 1.0f,
    private val drawFocusRing: Boolean = true,
) : LinearLayout(context) {

    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
        color = context.color(R.color.ring)
    }

    /** 焦点暖光：与焦点环同色的 20% alpha（[GLOW_ALPHA]），深浅主题都随 `ring` token 自动适配。 */
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
        color = (context.color(R.color.ring) and 0x00FFFFFF) or (GLOW_ALPHA shl 24)
    }

    /** UI-003 卡片聚焦暖杏淡底（画在内容之下，轻柔抬升不抢内容）。 */
    private val washPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = context.color(R.color.focus_wash_card)
    }

    /** 外部监听焦点变化（焦点环 / 轻抬仍由本类维护）。 */
    var onFocusChanged: ((Boolean) -> Unit)? = null

    /** vc42：是否开启焦点环绘制（只读暴露，供父滚动容器 overlay 复绘前判定）。 */
    val focusRingEnabled: Boolean get() = drawFocusRing

    /**
     * vc42：当前是否真正处于「应显示焦点环」状态（已聚焦且开启环绘制）。
     * 失焦后立即为 false；父容器 overlay 复绘前必须过这一关，避免按旧引用复绘出第二个焦点框。
     */
    val showsFocusRing: Boolean get() = drawFocusRing && isFocused

    // 焦点环 1.5 设计 dp（3px @主盒）+ 外发光 3.5 设计 dp（7px）：唯一来源 [RING_WIDTH_DP] / [GLOW_WIDTH_DP]
    private val ringWidth: Float get() = UiScale.dpf(RING_WIDTH_DP).coerceAtLeast(2f)
    private val glowWidth: Float get() = UiScale.dpf(GLOW_WIDTH_DP).coerceAtLeast(3f)

    init {
        orientation = VERTICAL
        isFocusable = true
        isFocusableInTouchMode = false
        clipChildren = false
        setWillNotDraw(false)
        scaleX = 1f
        scaleY = 1f
        setOnFocusChangeListener { _, hasFocus ->
            // vc21：不再做 scale 动画；vc26b：也不设 translationZ / elevation（固定 0，避免快滚时子 View 抬升 z 层异常）
            // 焦点反馈只保留 3px 焦点环（+ 暖光外发光 + 轻柔暖杏淡底）
            scaleX = 1f
            scaleY = 1f
            // vc42：失焦同时清掉可能残留的 pressed 态，避免旧卡/旧行保留高亮
            if (!hasFocus) isPressed = false
            invalidate()
            onFocusChanged?.invoke(hasFocus)
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (!drawFocusRing || !isFocused) return
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val radius = UiScale.dpf(cornerRadiusDesign)
        val inset = ringWidth / 2f
        canvas.drawRoundRect(inset, inset, w - inset, h - inset, radius, radius, washPaint)
    }

    override fun dispatchDraw(canvas: Canvas) {
        super.dispatchDraw(canvas)
        paintFocusRing(canvas)
    }

    /**
     * vc38（L-01）：按卡片自身坐标重绘当前焦点环（暖光 + 3px 环）。
     * 供滚动容器在视口底部渐隐等 overlay 之后复绘 —— 让焦点环压在渐隐之上（底边 / 底部圆角不被洗淡）；
     * 未聚焦 / 关闭环时不画，不改变卡片自身 dispatchDraw 的绘制内容。
     */
    fun drawFocusRingOverlay(canvas: Canvas) {
        if (!showsFocusRing) return
        paintFocusRing(canvas)
    }

    /** 焦点环绘制本体：只有 isFocused 且 [drawFocusRing] 开启时才画（全屏唯一焦点环）。 */
    private fun paintFocusRing(canvas: Canvas) {
        if (!drawFocusRing || !isFocused) return
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val radius = UiScale.dpf(cornerRadiusDesign)

        // 两层柔和暖光：外层轻晕 + 内层暖晕，柔化机械硬边框
        glowPaint.strokeWidth = glowWidth
        glowPaint.alpha = GLOW_ALPHA / 2
        val outerGlowInset = glowWidth / 2f + ringWidth
        if (w > outerGlowInset * 2 && h > outerGlowInset * 2) {
            canvas.drawRoundRect(outerGlowInset, outerGlowInset, w - outerGlowInset, h - outerGlowInset, radius, radius, glowPaint)
        }
        glowPaint.strokeWidth = glowWidth * 0.55f
        glowPaint.alpha = GLOW_ALPHA
        val innerGlowInset = glowWidth * 0.275f + ringWidth
        if (w > innerGlowInset * 2 && h > innerGlowInset * 2) {
            canvas.drawRoundRect(innerGlowInset, innerGlowInset, w - innerGlowInset, h - innerGlowInset, radius, radius, glowPaint)
        }
        ringPaint.strokeWidth = ringWidth
        val ringInset = ringWidth / 2f
        canvas.drawRoundRect(ringInset, ringInset, w - ringInset, h - ringInset, radius, radius, ringPaint)
    }

    companion object {
        /** 焦点环宽度（设计 dp）：1.5 = 3px @主盒，色取 `R.color.ring` token。 */
        const val RING_WIDTH_DP = 1.5f

        /** 焦点暖光外发光宽度（设计 dp）：3.5 = 7px @主盒，色为焦点环同色 20%。 */
        const val GLOW_WIDTH_DP = 3.5f

        /** 焦点暖光 alpha（0x33 = 20%）：与焦点环同色，叠在环内侧。 */
        const val GLOW_ALPHA = 0x33

        /** 焦点缩放常量（vc21 全站取消焦点放大：= 1.0，不做任何 scale 动画；与 `TvRadii.FOCUS_SCALE` 同口径）。 */
        const val FOCUS_SCALE = 1.0f

        /**
         * 焦点环 + 外发光从卡片边界向内探的最大距离（设计 dp）= 1.5 + 3.5 = 5。
         * 与 `RecipeCardView.RING_INTRUDE_DP` 同源；卡片内容内边距必须 > 该值（≥ 6 设计 dp）才不压字。
         */
        const val RING_INTRUDE_DP = RING_WIDTH_DP + GLOW_WIDTH_DP
    }
}

/** 行式可聚焦项（搜索结果行等）：小圆角 + 只画焦点环（vc21 取消放大，focusedScale 恒 1.0）。 */
open class FocusableRowView @JvmOverloads constructor(
    context: Context,
    cornerRadiusDesign: Float = 6f,
    focusedScale: Float = 1.0f,
) : FocusableCardView(context, cornerRadiusDesign, focusedScale)
