package com.yexingyu.howtocook.tv.logic

import com.yexingyu.howtocook.tv.data.DirectoryAssetSource
import com.yexingyu.howtocook.tv.data.RecipeRepository
import com.yexingyu.howtocook.tv.data.RecipeRepositoryTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** 展示文案小工具单测（Hero 元信息、简介首句、相对时间、用时格式）。 */
class RecipeMetaTest {

    private lateinit var repo: RecipeRepository

    @Before
    fun setUp() {
        repo = RecipeRepository(DirectoryAssetSource(RecipeRepositoryTest.assetsRoot()))
    }

    @Test
    fun metaLinesForKnownRecipe() {
        val potato = repo.allRecipes().first { it.name == "拔丝土豆" }
        assertEquals("★".repeat(3), RecipeMeta.stars(3))
        // WP4.5 估算标注：时长带「约」、卡路里带「约 …（估算）」
        assertEquals("约 30 分钟 · 难度 ★★★ · 约 1158 大卡（估算）", RecipeMeta.metaLine(potato))
        assertEquals("难度 ★★★ · 约 1158 大卡（估算） · 约 30 分钟 · 素菜", RecipeMeta.detailMetaLine(potato))

        // 无预计时间（75 道）：Hero / 详情明示「时长未知」（卡片副信息省略时长，见 RecipeFilters 测试）
        val unknownTime = repo.allRecipes().first { it.estimatedMinutes == null }
        val hero = RecipeMeta.metaLine(unknownTime)
        assertTrue("无时长 Hero 应写「时长未知」：$hero", hero.startsWith("时长未知 · 难度 "))
        assertFalse(hero.contains("分钟"))
        val detail = RecipeMeta.detailMetaLine(unknownTime)
        assertTrue("无时长详情应写「时长未知」：$detail", detail.contains("时长未知"))
        assertTrue(detail.contains("约 ${unknownTime.calories} 大卡（估算）"))
    }

    @Test
    fun estimateLabelsForDurationAndCalories() {
        // 时长文案：<60 分钟按分钟；≥60 按小时（整点不带 0 分钟）；缺失 / 0 → 时长未知
        assertEquals("约 15 分钟", RecipeMeta.durationText(15))
        assertEquals("约 30 分钟", RecipeMeta.durationText(30))
        assertEquals("约 1 小时", RecipeMeta.durationText(60))
        assertEquals("约 1 小时 30 分钟", RecipeMeta.durationText(90))
        assertEquals("约 2 小时", RecipeMeta.durationText(120))
        assertEquals("时长未知", RecipeMeta.durationText(null))
        assertEquals("时长未知", RecipeMeta.durationText(0))
        assertEquals(RecipeMeta.DURATION_UNKNOWN, RecipeMeta.durationText(-5))
        // 卡路里：带「约 …（估算）」；0 / 负数不显示
        assertEquals("约 252 大卡（估算）", RecipeMeta.caloriesText(252))
        assertEquals("", RecipeMeta.caloriesText(0))
        assertEquals("", RecipeMeta.caloriesText(-1))
        // 全量 374 道：时长段要么「约 …」要么「时长未知」；卡路里全部 > 0 → 必须带「（估算）」
        for (recipe in repo.allRecipes()) {
            val hero = RecipeMeta.metaLine(recipe)
            assertTrue("${recipe.name} Hero 缺估算标注：$hero", hero.contains("约 ${recipe.calories} 大卡（估算）"))
            val minutes = recipe.estimatedMinutes
            if (minutes != null && minutes > 0) {
                assertTrue("${recipe.name} 时长应带「约」：$hero", hero.startsWith("约 "))
                assertTrue(
                    "${recipe.name} 60 分钟以上应按小时：$hero",
                    minutes < 60 || (hero.startsWith("约 ") && hero.contains("小时")),
                )
            } else {
                assertTrue("${recipe.name} 无时长应写「时长未知」：$hero", hero.startsWith("时长未知"))
            }
        }
        assertFalse(RecipeMeta.ESTIMATE_NOTE.isBlank())
    }

    @Test
    fun shortIntroTakesFirstClause() {
        val potato = repo.allRecipes().first { it.name == "拔丝土豆" }
        val intro = RecipeMeta.shortIntro(potato)
        assertTrue(intro.isNotEmpty())
        assertTrue(intro.length <= 15)
        assertTrue(!intro.contains("，"))
        // 空白简介退回分类名
        val noSummary = repo.allRecipes().first { it.summary.isBlank() }
        assertEquals(noSummary.categoryName, RecipeMeta.shortIntro(noSummary))
    }

    @Test
    fun relativeTimeBuckets() {
        val now = 10_000_000_000L
        assertEquals("刚刚", RecipeMeta.relativeTime(now, now - 5_000))
        assertEquals("3 分钟前", RecipeMeta.relativeTime(now, now - 3 * 60_000))
        assertEquals("2 小时前", RecipeMeta.relativeTime(now, now - 2 * 3_600_000))
        assertEquals("3 天前", RecipeMeta.relativeTime(now, now - 3 * 86_400_000))
        assertEquals("", RecipeMeta.relativeTime(now, 0))
    }

    @Test
    fun durationFormat() {
        assertEquals("00:00", RecipeMeta.formatDuration(0))
        assertEquals("01:05", RecipeMeta.formatDuration(65))
        assertEquals("12:34", RecipeMeta.formatDuration(754))
    }
}
