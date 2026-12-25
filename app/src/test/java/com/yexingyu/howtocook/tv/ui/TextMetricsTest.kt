package com.yexingyu.howtocook.tv.ui

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * vc36 UI-004 标题/文字竖向截断回归测试：
 * - 验证 [TextMetrics] 安全高度 ≥ 宋体实际字形行盒（1.475 × 字号）+ ≥2dp 余量；
 * - 验证全站关键标题高度常量（首页区块头、详情栏头、网格卡 2 行菜名）不小于安全高度；
 * - 源码守卫：确认 `MainActivity` / `SearchActivity` / `DetailSections` 不再对宋体大标题设置过紧固定高度或 `includeFontPadding = false`。
 */
class TextMetricsTest {

    @Test
    fun safeSerifHeightExceedsGlyphBoxPlusTwoDpMargin() {
        val notoMeasuredRatio = 1.475f // NotoSerifSC Bold/SemiBold 59px / 40px
        for (sp in listOf(15f, 16f, 17f, 18f, 20f, 22f, 52f, 70f)) {
            val safe = TextMetrics.safeSerifHeightDp(sp)
            val minRequired = sp * notoMeasuredRatio + TextMetrics.TITLE_SAFE_MARGIN_DP
            assertTrue("字号 ${sp}sp 安全高 $safe 应 ≥ 字形高+2dp ($minRequired)", safe >= minRequired)
        }
        assertEquals(32f, TextMetrics.safeSerifHeightDp(20f), 0.01f)
        assertEquals(29f, TextMetrics.safeSerifHeightDp(18f), 0.01f)
        assertEquals(47f, TextMetrics.safeMultiLineSerifHeightDp(15f, 2), 0.01f)
    }

    @Test
    fun uiHeaderAndCardConstantsMeetSafeSerifHeights() {
        assertTrue(
            "首页区块头安全高应 ≥ 20sp 宋体安全高",
            HomeContent.SECTION_HEAD_HEIGHT_DP >= TextMetrics.safeSerifHeightDp(HomeContent.SECTION_TITLE_SP),
        )
        assertTrue(
            "详情页栏头安全高应 ≥ 18sp 宋体安全高",
            DetailSections.HEAD_ROW_HEIGHT_DP >= TextMetrics.safeSerifHeightDp(DetailSections.HEAD_SP),
        )
        assertTrue(
            "网格卡 2 行菜名区应 ≥ 15sp×2 安全高",
            RecipeCardView.NAME_AREA_DP >= TextMetrics.safeMultiLineSerifHeightDp(RecipeCardView.NAME_SP, RecipeCardView.NAME_LINES),
        )
    }

    @Test
    fun sourceGuardsPreventTightSectionHeightAndFontPaddingClip() {
        val srcRoot = locateMainSrc()
        val mainActivity = File(srcRoot, "MainActivity.kt").readText()
        val searchActivity = File(srcRoot, "SearchActivity.kt").readText()
        val detailSections = File(srcRoot, "ui/DetailSections.kt").readText()

        assertFalse(
            "MainActivity 不再对 sectionHead 使用固定 height = dp(HomeContent.SECTION_HEAD_HEIGHT_DP)",
            mainActivity.contains("linearParams(height = dp(HomeContent.SECTION_HEAD_HEIGHT_DP))"),
        )
        assertFalse(
            "SearchActivity 不再对 sectionHead 使用固定 height = dp(HomeContent.SECTION_HEAD_HEIGHT_DP)",
            searchActivity.contains("height = dp(HomeContent.SECTION_HEAD_HEIGHT_DP)"),
        )
        assertFalse(
            "DetailSections 不再对 columnHead 使用固定 height = UiScale.dp(HEAD_ROW_HEIGHT_DP)",
            detailSections.contains("height = UiScale.dp(HEAD_ROW_HEIGHT_DP)"),
        )
        assertFalse(
            "DetailSections 栏头不再关闭 includeFontPadding",
            detailSections.contains("includeFontPadding = false"),
        )
        assertTrue(
            "MainActivity 区块头应调用 TextMetrics.applySafeTitle",
            mainActivity.contains("TextMetrics.applySafeTitle"),
        )
        assertTrue(
            "DetailActivity Hero 大标题应调用 TextMetrics.applyCompactSafeTitle",
            File(srcRoot, "DetailActivity.kt").readText().contains("TextMetrics.applyCompactSafeTitle"),
        )
    }

    private fun locateMainSrc(): File {
        val candidates = listOf(
            File("app/src/main/java/com/yexingyu/howtocook/tv"),
            File("src/main/java/com/yexingyu/howtocook/tv"),
        )
        return candidates.first { it.isDirectory }
    }
}
