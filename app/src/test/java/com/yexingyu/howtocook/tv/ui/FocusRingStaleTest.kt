package com.yexingyu.howtocook.tv.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * vc42 修复：搜索页出现两个选中框（焦点从结果大卡移回输入栏后，大卡橙框不消失）—— 源码级 / 纯函数护栏：
 *
 * 根因（vc38 L-01 + vc39 adopt 组合）：
 * 1) `FocusableScrollView.drawFocusedCardRingAboveFade` 在滚动容器自己的 `dispatchDraw`（视口 overlay）里
 *    复绘聚焦卡片焦点环，该绘制被录进 ScrollView 自身的 display list；焦点从容器内的大卡移到容器外的
 *    输入栏 / 顶栏时，只 invalidate 卡片自身，`requestChildFocus`（只走新焦点祖先链）与 `clearChildFocus`
 *    （焦点交接不走显式 clearFocus）都不会落到 ScrollView 上 → 旧环一直留在屏幕（硬件加速下不重录）；
 * 2) 输入条此前复用 `FocusVisual.buttonStates`，聚焦态与菜品卡是同款 3px 环 + 柔晕，看起来像第二个选中框。
 *
 * 修复：
 * - FocusableScrollView 挂窗口级 `OnGlobalFocusChangeListener`：焦点进/出本容器子树（或上一次画过覆盖环）
 *   时 invalidate 视口 overlay；复绘前必须通过纯函数 [FocusableScrollView.shouldDrawFocusedCardRingOverlay]
 *   （焦点在容器内 + 卡片自身 isFocused + 开启环绘制）；
 * - FocusableCardView 暴露 showsFocusRing / focusRingEnabled，overlay 入口同样门控；失焦清 pressed；
 * - 输入条改用 `FocusVisual.inputBarStates`（纸白底 + 1dp 轻暖描边，无 3px 环 / 无柔晕），失焦恢复普通边框；
 * - adopt 后的 post 兜底不再从输入栏 / 顶栏抢回焦点（尊重用户主动 ↑）。
 */
class FocusRingStaleTest {

    @Test
    fun overlayRingOnlyDrawsWhenFocusIsInsideScrollAndCardIsFocused() {
        assertTrue(
            "焦点确实在本容器内的卡片上 → 允许渐隐之上复绘环",
            FocusableScrollView.shouldDrawFocusedCardRingOverlay(
                focusInScroll = true,
                cardIsFocused = true,
                drawFocusRingEnabled = true,
            ),
        )
        assertFalse(
            "焦点移到输入栏 / 顶栏（容器外）→ 绝不复绘旧环",
            FocusableScrollView.shouldDrawFocusedCardRingOverlay(
                focusInScroll = false,
                cardIsFocused = true,
                drawFocusRingEnabled = true,
            ),
        )
        assertFalse(
            "卡片自身已失焦 → 不画环",
            FocusableScrollView.shouldDrawFocusedCardRingOverlay(
                focusInScroll = true,
                cardIsFocused = false,
                drawFocusRingEnabled = true,
            ),
        )
        assertFalse(
            "关闭环绘制（drawFocusRing=false）→ 不画环",
            FocusableScrollView.shouldDrawFocusedCardRingOverlay(
                focusInScroll = true,
                cardIsFocused = true,
                drawFocusRingEnabled = false,
            ),
        )
        assertFalse(
            "三者皆否 → 不画环",
            FocusableScrollView.shouldDrawFocusedCardRingOverlay(
                focusInScroll = false,
                cardIsFocused = false,
                drawFocusRingEnabled = false,
            ),
        )
    }

    @Test
    fun scrollViewInvalidatesOverlayOnGlobalFocusChangeAndGatesByRealFocus() {
        val scroll = src("ui/FocusableScrollView.kt")
        assertTrue(
            "在窗口 ViewTreeObserver 上注册 / 注销全局焦点监听（attach / detach 成对）",
            scroll.contains("OnGlobalFocusChangeListener") &&
                scroll.contains("override fun onAttachedToWindow()") &&
                scroll.contains("override fun onDetachedFromWindow()") &&
                scroll.contains("addOnGlobalFocusChangeListener(globalFocusListener)") &&
                scroll.contains("removeOnGlobalFocusChangeListener(globalFocusListener)"),
        )
        val listenerStart = scroll.indexOf("private val globalFocusListener")
        val listenerEnd = scroll.indexOf("override fun dispatchDraw", listenerStart)
        assertTrue("应能定位 globalFocusListener", listenerStart >= 0 && listenerEnd > listenerStart)
        val listener = scroll.substring(listenerStart, listenerEnd)
        assertTrue(
            "焦点进 / 出本容器子树都要 invalidate（焦点移到输入栏时 ScrollView 自身收不到 requestChildFocus）",
            listener.contains("isFocusInside(oldFocus)") &&
                listener.contains("isFocusInside(newFocus)") &&
                listener.contains("invalidate()"),
        )
        assertTrue(
            "overlay 复绘前判定焦点在容器内 + 卡片 isFocused + 开启环",
            scroll.contains("focusedCardForOverlay()") &&
                scroll.contains("isFocusInside(focused)") &&
                scroll.contains("shouldDrawFocusedCardRingOverlay(") &&
                scroll.contains("cardIsFocused = ringCard.isFocused"),
        )
        val drawStart = scroll.indexOf("private fun drawFocusedCardRingAboveFade(")
        val drawEnd = scroll.indexOf("private fun focusedCardForOverlay(", drawStart)
        assertTrue(drawStart >= 0 && drawEnd > drawStart)
        val drawBlock = scroll.substring(drawStart, drawEnd)
        assertTrue("复绘入口走 focusedCardForOverlay()，不再直接 findFocus() 拿旧引用就画",
            drawBlock.contains("val ringCard = focusedCardForOverlay()"))
        assertTrue("仍通过 FocusableCardView.drawFocusRingOverlay 复绘", drawBlock.contains("ringCard.drawFocusRingOverlay(canvas)"))

        val card = src("ui/FocusableCardView.kt")
        assertTrue("焦点环只在 isFocused 时绘制（保留原判定）", card.contains("if (!drawFocusRing || !isFocused) return"))
        assertTrue("showsFocusRing = drawFocusRing && isFocused",
            card.contains("val showsFocusRing: Boolean get() = drawFocusRing && isFocused"))
        assertTrue("focusRingEnabled 只读暴露给 overlay 判定",
            card.contains("val focusRingEnabled: Boolean get() = drawFocusRing"))
        val overlayStart = card.indexOf("fun drawFocusRingOverlay(canvas: Canvas) {")
        val overlayEnd = card.indexOf("private fun paintFocusRing", overlayStart)
        assertTrue(overlayStart >= 0 && overlayEnd > overlayStart)
        val overlayFn = card.substring(overlayStart, overlayEnd)
        assertTrue("overlay 复绘入口先过 showsFocusRing 门控",
            overlayFn.contains("if (!showsFocusRing) return") && overlayFn.contains("paintFocusRing(canvas)"))
        assertTrue("失焦同时清理 pressed 态", card.contains("if (!hasFocus) isPressed = false"))
    }

    @Test
    fun inputBarHasDistinctSubtleFocusFeedbackNotCardRing() {
        val search = src("SearchActivity.kt")
        val inputStart = search.indexOf("inputBar = LinearLayout(this).apply {")
        val inputEnd = search.indexOf("inputBar.installFocusScale(INPUT_FOCUS_SCALE)")
        assertTrue(inputStart >= 0 && inputEnd > inputStart)
        val inputBlock = search.substring(inputStart, inputEnd)
        assertTrue("输入条走专用轻暖描边状态 FocusVisual.inputBarStates",
            inputBlock.contains("FocusVisual.inputBarStates("))
        assertFalse("输入条不再复用卡片同款 FocusVisual.buttonStates（3px 环 + 柔晕）",
            inputBlock.contains("FocusVisual.buttonStates("))

        val focusVisual = src("ui/FocusVisual.kt")
        val fnStart = focusVisual.indexOf("fun inputBarStates(")
        val fnEnd = focusVisual.indexOf("fun chipStates(", fnStart)
        assertTrue(fnStart >= 0 && fnEnd > fnStart)
        val fn = focusVisual.substring(fnStart, fnEnd)
        assertTrue("未聚焦 = 纸白底 + normal 细边；聚焦 = 纸白底 + 1dp ring 轻暖描边",
            fn.contains("R.color.paper_card") &&
                fn.contains("R.color.ring") &&
                fn.contains("Shapes.STATE_FOCUSED to focused") &&
                fn.contains("Shapes.STATE_DEFAULT to normal"),
        )
        assertTrue("聚焦描边 1 设计 dp（比卡片 3px 环细且无柔晕）", fn.contains("UiScale.dp(1f)"))
        assertFalse("输入条聚焦不构造卡片焦点环 Drawable（无柔晕 / 无 3px 环）",
            fn.contains("FocusRingDrawable"))
    }

    @Test
    fun adoptFallbackPostDoesNotStealFocusFromInputBarOrTopNav() {
        val search = src("SearchActivity.kt")
        val start = search.indexOf("private fun focusFirstResultAfterAdopt(")
        val end = search.indexOf("private fun firstResultFocusTarget(")
        assertTrue(start >= 0 && end > start)
        val block = search.substring(start, end)
        assertTrue("vc39 立即请求结果首项焦点保留（requestFocusFromTouch）",
            block.contains("immediate.requestFocusFromTouch()"))
        assertTrue("vc39 post 布局完成兜底保留",
            block.contains("root.post {") && block.contains("firstResultFocusTarget()?.requestFocusFromTouch()"))
        assertTrue("vc42：用户已把焦点移到输入栏 / 顶栏时不抢回大卡",
            block.contains("val userMovedAway =") &&
                block.contains("isInside(focused, inputBar)") &&
                block.contains("if (!stillInResults && !userMovedAway)"))
        assertTrue("vc39 结果区落焦后仍按可视区校正滚动 + 同步 hint",
            block.contains("ensureResultRowVisible(target)") && block.contains("updateHintBar(currentFocus)"))
    }

    private fun src(name: String): String = File(tvRoot(), name).readText(Charsets.UTF_8)

    private fun tvRoot(): File {
        val candidates = listOf(
            File("src/main"),
            File("app/src/main"),
            File(System.getProperty("user.dir") ?: ".", "src/main"),
            File(System.getProperty("user.dir") ?: ".", "app/src/main"),
        )
        val appMain = candidates.firstOrNull { File(it, "AndroidManifest.xml").isFile }
            ?: error("找不到 app/src/main（cwd=${System.getProperty("user.dir")}）")
        return File(appMain, "java/com/yexingyu/howtocook/tv")
    }
}
