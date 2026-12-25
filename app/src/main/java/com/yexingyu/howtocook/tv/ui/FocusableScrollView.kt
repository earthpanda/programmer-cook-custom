package com.yexingyu.howtocook.tv.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.widget.ScrollView

/** overlay 细滚动条 thumb 的几何（相对滚动容器视口顶部）：`top` 起始 y、`height` 高度（px）。 */
data class ScrollbarThumb(val top: Float, val height: Float)

/**
 * 可聚焦的纵向滚动容器（详情页两栏等）：
 * - **自身拥有焦点（[isFocused]）时** ▲▼ 滚动内容（每次 [SCROLL_STEP_DP] = 35 设计 dp）；
 * - 已经滚到顶 / 底时返回 false，把 ▲▼ 交还给焦点系统去移动到别的区域（不设焦点陷阱）；
 * - **子 View 持有焦点时**（如详情右栏里的步骤锚点）不消费方向键，直接 `super.onKeyDown`，
 *   让焦点系统按 nextFocus 移动（注意不能用 `hasFocus()`——它在「子 View 有焦点」时同样为 true，必须用 `isFocused()`）；
 * - **`descendantFocusability = FOCUS_BEFORE_DESCENDANTS`**（覆盖 `ScrollView` 构造里写死的 AFTER_DESCENDANTS）。
 * - **overlay 细滚动条（vc20d，自绘在 [dispatchDraw] 里）**：不占布局、不新增子 View、不拦截触摸 / 焦点、不压正文；
 *   宽 [overlayScrollbarWidthDp] 设计 dp、圆角，颜色由调用方传 token 解出来的 int（不写死十六进制）；
 *   thumb 高按 可视/内容 比例、y 按 scrollY 比例（纯函数 [scrollbarThumb] 可单测），内容不足一屏自动隐藏。
 * - **vc20e（滚动后环/卡片错位修复）**：
 *   1) [dispatchDraw] 显式把子内容 `clipRect` 到「可视区」（用 `scrollX/scrollY` 换算回内容坐标）——部分机型 /
 *      硬件加速下 `clipChildren=true` 对滚动容器不生效，滚动内容会画到栏外（压到 hero / 环外）；
 *   2) 栏焦点环改由 [overlayFocusRing] 在**视口坐标**绘制（`canvas.translate(scrollX, scrollY)` 抵消滚动偏移），
 *      不再用 `View.foreground`——`foreground` 画在滚动后的画布上，会随 scrollY 上移、只包住半栏；
 *   3) overlay 细滚动条同样在视口坐标绘制（不随内容偏移）、不占位、不压字。
 */
class FocusableScrollView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : ScrollView(context, attrs) {

    /** 为 true 时不把 ▲▼ 用于滚动（交给 OnKeyListener / 焦点搜索）。 */
    var scrollKeysEnabled: Boolean = true

    /** 是否在右侧绘制 overlay 细滚动条（详情两栏开启；其它页面默认关，不受影响）。 */
    var overlayScrollbarEnabled: Boolean = false

    /** overlay 细滚动条宽度（设计 dp，2–3 区间；圆角 = 宽度一半 → 胶囊）。 */
    var overlayScrollbarWidthDp: Float = 2.5f

    /** overlay 细滚动条颜色（调用方用 `R.color.*` token 调 alpha 后传入；0 = 不绘制）。 */
    var overlayScrollbarColor: Int = 0

    /**
     * 栏整栏焦点环（overlay，画在**视口坐标**：从栏顶到栏底固定不动，不随 scrollY 上移、不占布局、不压字）。
     * 由详情页 [com.yexingyu.howtocook.tv.DetailActivity.bindColumnFocus] 按焦点设置 / 置空。
     */
    var overlayFocusRing: Drawable? = null

    /**
     * vc29（QA-VC28-02）：视口底部渐隐遮罩高度（设计 dp；0 = 关闭，其它页面默认关）。
     * 详情两栏设 16 设计 dp（vc32 G-06 10 → 16）：中段行被视口裁切时向纸底渐隐，不再硬切「半行」；滚到底时遮罩只盖住底部安全留白。
     */
    var viewportFadeHeightDp: Float = 0f

    /**
     * vc32 G-06：视口顶部渐隐遮罩高度（设计 dp；0 = 关闭）。详情两栏设 8 设计 dp：
     * 固定栏头下方的内容滚动到顶部裁切线时向纸底渐隐（同底部 fade 机制，滚动视口坐标绘制）。
     */
    var viewportTopFadeHeightDp: Float = 0f

    /** 视口底部渐隐目标色（纸底 token，如 `bg_0`；0 = 不绘制）。 */
    var viewportFadeColor: Int = 0

    private val scrollbarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val fadePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private var fadeShader: LinearGradient? = null
    private var fadeShaderTop = -1
    private var fadeShaderColor = 0
    private var topFadeShader: LinearGradient? = null
    private var topFadeStart = -1
    private var topFadeEnd = -1
    private var topFadeShaderColor = 0

    /**
     * vc42：上一次视口 overlay 是否把「本容器内聚焦卡片的焦点环」画进了本视图自己的 display list。
     * 硬件加速下，子卡片失焦只会 invalidate 卡片自己，滚动容器自身不会重录 overlay；
     * 焦点离开本容器（如大卡 → 顶栏 / 输入栏）时据此至少再 invalidate 一次，清掉残留旧环。
     */
    private var overlayFocusedCardDrawn = false

    /** vc42：挂在窗口 ViewTreeObserver 上的全局焦点监听（attach 注册 / detach 注销）。 */
    private var attachedObserver: ViewTreeObserver? = null

    /**
     * vc42：本容器内 / 外任何焦点变化都同步视口 overlay。
     * 焦点从容器内的结果大卡移到容器外的输入栏 / 顶栏时，`requestChildFocus`（只走新焦点祖先链）与
     * `clearChildFocus`（焦点交接不走显式 clearFocus）都不会落到本容器上，必须靠全局监听 invalidate，
     * 否则上一次记录的「渐隐之上复绘聚焦卡片环」会一直留在屏幕（看起来像两个选中框）。
     */
    private val globalFocusListener = ViewTreeObserver.OnGlobalFocusChangeListener { oldFocus, newFocus ->
        val oldInside = isFocusInside(oldFocus)
        val newInside = isFocusInside(newFocus)
        if (oldInside || newInside || overlayFocusedCardDrawn) {
            overlayFocusedCardDrawn = false
            invalidate()
        }
    }

    init {
        isFocusable = true
        isFocusableInTouchMode = false
        // 覆盖 ScrollView 构造里写死的 FOCUS_AFTER_DESCENDANTS：容器自身优先拿焦点（子 View 仍可按 id / nextFocus 聚焦）
        descendantFocusability = ViewGroup.FOCUS_BEFORE_DESCENDANTS
        isVerticalScrollBarEnabled = true
        clipToPadding = false
        clipChildren = false
        overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        val observer = viewTreeObserver
        attachedObserver = observer
        observer.addOnGlobalFocusChangeListener(globalFocusListener)
    }

    override fun onDetachedFromWindow() {
        attachedObserver?.removeOnGlobalFocusChangeListener(globalFocusListener)
        attachedObserver = null
        super.onDetachedFromWindow()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        // 只有滚动容器**自身**是当前焦点时才用 ↑/↓ 滚动；子 View 聚焦时交还焦点系统（不抢键、不设陷阱）
        if (scrollKeysEnabled && isFocused()) {
            when (keyCode) {
                KeyEvent.KEYCODE_DPAD_DOWN -> {
                    if (canScrollVertically(1)) {
                        smoothScrollBy(0, UiScale.dp(SCROLL_STEP_DP))
                        return true
                    }
                    return false
                }
                KeyEvent.KEYCODE_DPAD_UP -> {
                    if (canScrollVertically(-1)) {
                        smoothScrollBy(0, -UiScale.dp(SCROLL_STEP_DP))
                        return true
                    }
                    return false
                }
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    /** 滚动时重绘 overlay 环 / 滚动条（不触发重新布局）。 */
    override fun onScrollChanged(l: Int, t: Int, oldl: Int, oldt: Int) {
        super.onScrollChanged(l, t, oldl, oldt)
        if (overlayScrollbarEnabled || overlayFocusRing != null) invalidate()
    }

    override fun dispatchDraw(canvas: Canvas) {
        val sx = scrollX
        val sy = scrollY
        // 1) 显式把子内容裁剪在滚动容器可视区（内容坐标 = 视口坐标 + scrollX/scrollY）：
        //    View.draw 已把画布平移了 (-scrollX, -scrollY)，所以在本地坐标里 clip 到 (scrollX, scrollY)..(scrollX+w, scrollY+h)
        //    才是「不随滚动移动的可见窗口」。硬件加速 / 部分机型上 clipChildren=true 不生效时靠这里兜底，
        //    保证滚动后的步骤文字仍被裁在栏边界内（不画到栏外 / 环外 / hero 上）。
        val clipLeft = if (clipToPadding) sx + paddingLeft else sx
        val clipTop = if (clipToPadding) sy + paddingTop else sy
        val clipRight = if (clipToPadding) sx + width - paddingRight else sx + width
        val clipBottom = if (clipToPadding) sy + height - paddingBottom else sy + height
        val save = canvas.save()
        canvas.clipRect(clipLeft, clipTop, clipRight, clipBottom)
        super.dispatchDraw(canvas)
        canvas.restoreToCount(save)
        // 2) overlay（栏焦点环 / 细滚动条）在**视口坐标**画：抵消滚动偏移，环与滚动条固定在栏可视区不动
        drawViewportOverlay(canvas)
    }

    /** 视口坐标 overlay：顶部 / 底部渐隐遮罩 + 栏焦点环（整栏固定，不随 scrollY 移动）+ 右侧细滚动条；都不占位、不压字。 */
    private fun drawViewportOverlay(canvas: Canvas) {
        val ring = overlayFocusRing
        val drawScrollbar = overlayScrollbarEnabled && overlayScrollbarColor != 0
        val fadePx = if (viewportFadeHeightDp > 0f && viewportFadeColor != 0) {
            UiScale.dpf(viewportFadeHeightDp).coerceAtMost(height.toFloat())
        } else {
            0f
        }
        val topFadePx = if (viewportTopFadeHeightDp > 0f && viewportFadeColor != 0) {
            UiScale.dpf(viewportTopFadeHeightDp).coerceAtMost((height - paddingTop).coerceAtLeast(0).toFloat())
        } else {
            0f
        }
        if (ring == null && !drawScrollbar && fadePx <= 0f && topFadePx <= 0f) return
        val save = canvas.save()
        // 画布当前已按 (-scrollX, -scrollY) 平移 → 再平移 (+scrollX, +scrollY) 回到视口坐标系
        canvas.translate(scrollX.toFloat(), scrollY.toFloat())
        canvas.clipRect(0, 0, width, height)
        if (fadePx > 0f) drawBottomFade(canvas, fadePx)
        if (topFadePx > 0f) drawTopFade(canvas, topFadePx)
        // vc38（L-01）：渐隐之后再复绘当前聚焦卡片的焦点环（环底边 / 底部圆角不被纸底渐隐洗淡）
        if (fadePx > 0f || topFadePx > 0f) drawFocusedCardRingAboveFade(canvas)
        if (ring != null) {
            ring.setBounds(0, 0, width, height)
            ring.draw(canvas)
        }
        if (drawScrollbar) drawOverlayScrollbar(canvas)
        canvas.restoreToCount(save)
    }

    /**
     * vc38（L-01）：在视口渐隐绘制之后，按卡片在视口内的位置重绘当前聚焦卡片的焦点环。
     * 卡片自身的 dispatchDraw 先于视口 overlay（渐隐）执行，落在底部渐隐带内的环底边 / 底部圆角会被
     * 纸底渐隐洗淡；这里把同一焦点环复绘到渐隐之上（四边 + 四圆角完整），渐隐本身表现不变。
     */
    private fun drawFocusedCardRingAboveFade(canvas: Canvas) {
        val ringCard = focusedCardForOverlay()
        if (ringCard == null) {
            overlayFocusedCardDrawn = false
            return
        }
        var offsetX = 0
        var offsetY = 0
        var current: View? = ringCard
        while (current != null && current !== this) {
            offsetX += current.left
            offsetY += current.top
            current = current.parent as? View
        }
        if (current !== this) return
        val save = canvas.save()
        canvas.translate((offsetX - scrollX).toFloat(), (offsetY - scrollY).toFloat())
        ringCard.drawFocusRingOverlay(canvas)
        canvas.restoreToCount(save)
        overlayFocusedCardDrawn = true
    }

    /**
     * vc42：找出真正应被 overlay 复绘焦点环的卡片。
     * 仅当焦点**确实**落在本滚动容器内部、且目标卡片自身 `isFocused`（并开启环绘制）时才返回；
     * 焦点移到输入栏 / 顶栏等容器外视图、或卡片刚失焦时返回 null —— 绝不按旧引用 / 旧标志复绘。
     */
    private fun focusedCardForOverlay(): FocusableCardView? {
        val focused = findFocus() ?: return null
        val focusInScroll = isFocusInside(focused)
        if (!focusInScroll) return null
        var card: View? = focused
        while (card != null && card !is FocusableCardView) card = card.parent as? View
        val ringCard = card ?: return null
        if (!isFocusInside(ringCard)) return null
        if (!shouldDrawFocusedCardRingOverlay(
                focusInScroll = focusInScroll,
                cardIsFocused = ringCard.isFocused,
                drawFocusRingEnabled = ringCard.focusRingEnabled,
            )
        ) {
            return null
        }
        return ringCard
    }

    /** 某 View 是否位于本滚动容器（含自身）的子树内；null / 已脱树返回 false。 */
    private fun isFocusInside(view: View?): Boolean {
        var current = view
        while (current != null) {
            if (current === this) return true
            current = current.parent as? View
        }
        return false
    }

    /** vc38（L-01）：子 View 焦点变化时重绘视口 overlay（渐隐之上的焦点环跟随当前焦点）。 */
    override fun requestChildFocus(child: View?, focused: View?) {
        super.requestChildFocus(child, focused)
        if (viewportFadeHeightDp > 0f || viewportTopFadeHeightDp > 0f) invalidate()
    }

    /** vc38（L-01）：子 View 失焦时重绘视口 overlay，避免残留上一张卡的环。 */
    override fun clearChildFocus(child: View?) {
        super.clearChildFocus(child)
        if (viewportFadeHeightDp > 0f || viewportTopFadeHeightDp > 0f) invalidate()
    }

    /** 视口底部渐隐：从透明到纸底色的竖向线性渐变（缓存 shader，滚动重绘不重复分配）。 */
    private fun drawBottomFade(canvas: Canvas, fadePx: Float) {
        val top = (height - fadePx).toInt()
        if (top < 0 || fadePx <= 0f) return
        if (fadeShader == null || fadeShaderTop != top || fadeShaderColor != viewportFadeColor) {
            fadeShader = LinearGradient(
                0f,
                top.toFloat(),
                0f,
                height.toFloat(),
                intArrayOf(Color.TRANSPARENT, viewportFadeColor),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP,
            )
            fadeShaderTop = top
            fadeShaderColor = viewportFadeColor
        }
        fadePaint.shader = fadeShader
        canvas.drawRect(0f, top.toFloat(), width.toFloat(), height.toFloat(), fadePaint)
    }

    /**
     * vc32 G-06：视口顶部渐隐（固定栏头下方的内容视口顶边）：从纸底 [viewportFadeColor] 渐到透明。
     * 起始 y = paddingTop（详情两栏为固定栏头高度，内容区从栏头下方开始）；缓存 shader，滚动重绘不重复分配。
     */
    private fun drawTopFade(canvas: Canvas, fadePx: Float) {
        val top = paddingTop
        val bottom = top + fadePx.toInt()
        if (fadePx <= 0f || bottom <= top) return
        val end = bottom.coerceAtMost(height)
        if (topFadeShader == null || topFadeStart != top || topFadeEnd != end || topFadeShaderColor != viewportFadeColor) {
            topFadeShader = LinearGradient(
                0f,
                top.toFloat(),
                0f,
                end.toFloat(),
                intArrayOf(viewportFadeColor, Color.TRANSPARENT),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP,
            )
            topFadeStart = top
            topFadeEnd = end
            topFadeShaderColor = viewportFadeColor
        }
        fadePaint.shader = topFadeShader
        canvas.drawRect(0f, top.toFloat(), width.toFloat(), end.toFloat(), fadePaint)
    }

    /** 在内容之上画 overlay 细滚动条（视口坐标）：贴右边缘、不占位、不压字；内容不足一屏不画。 */
    private fun drawOverlayScrollbar(canvas: Canvas) {
        if (!overlayScrollbarEnabled || overlayScrollbarColor == 0) return
        val child = getChildAt(0) ?: return
        val viewport = height - paddingTop - paddingBottom
        val metrics = scrollbarThumb(
            viewport = viewport,
            content = child.height,
            scrollY = scrollY,
            minThumb = UiScale.dp(SCROLLBAR_MIN_THUMB_DP),
        ) ?: return
        val barWidth = UiScale.dpf(overlayScrollbarWidthDp).coerceAtLeast(2f)
        val inset = UiScale.dpf(SCROLLBAR_INSET_DP)
        val right = width - paddingRight - inset
        val left = right - barWidth
        if (left < paddingLeft) return
        val top = paddingTop + metrics.top
        scrollbarPaint.color = overlayScrollbarColor
        val radius = barWidth / 2f
        canvas.drawRoundRect(left, top, right, top + metrics.height, radius, radius, scrollbarPaint)
    }

    companion object {
        /** 每次 ▲▼ 滚动步长（设计 dp）；详情页「步骤区」锚点按键滚动同档。 */
        const val SCROLL_STEP_DP = 35f

        /** overlay 细滚动条最短 thumb 高（设计 dp）。 */
        const val SCROLLBAR_MIN_THUMB_DP = 18f

        /** overlay 细滚动条距右缘内缩（设计 dp，vc32 G-15f 2 → 3）：在栏内侧右缘，与中缝竖双线留出 ≥2 设计 dp。 */
        const val SCROLLBAR_INSET_DP = 3f

        /**
         * vc42：视口 overlay 是否复绘聚焦卡片焦点环（纯函数，可单测）。
         * 三个条件缺一不可：焦点确实在本滚动容器内部（[focusInScroll]）、目标卡片自身 `isFocused`、
         * 卡片开启焦点环绘制。焦点移到输入栏 / 顶栏后即使屏幕上还留着上一帧像素也不会通过判定。
         */
        fun shouldDrawFocusedCardRingOverlay(
            focusInScroll: Boolean,
            cardIsFocused: Boolean,
            drawFocusRingEnabled: Boolean,
        ): Boolean = focusInScroll && cardIsFocused && drawFocusRingEnabled

        /**
         * overlay 滚动条 thumb 几何（纯函数，可单测）：
         * - `content <= viewport`（内容不足一屏）→ null（隐藏）；
         * - 高 = viewport × viewport / content（可视 / 内容比例），不小于 `minThumb`、不超过 viewport；
         * - top = (scrollY / (content - viewport)) × (viewport - thumbH)（按 scrollY 比例，滚到底贴底）。
         * 单位与入参一致（px）。
         */
        fun scrollbarThumb(viewport: Int, content: Int, scrollY: Int, minThumb: Int): ScrollbarThumb? {
            if (viewport <= 0 || content <= viewport) return null
            val range = content - viewport
            val ratioHeight = viewport.toFloat() * viewport.toFloat() / content.toFloat()
            val minH = minThumb.coerceIn(1, viewport).toFloat()
            val thumbHeight = maxOf(ratioHeight, minH).coerceAtMost(viewport.toFloat())
            val maxTop = viewport - thumbHeight
            val clampedY = scrollY.coerceIn(0, range)
            val top = maxTop * clampedY.toFloat() / range.toFloat()
            return ScrollbarThumb(top, thumbHeight)
        }
    }
}
