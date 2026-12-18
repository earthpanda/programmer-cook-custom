package com.yexingyu.howtocook.tv.logic

import com.yexingyu.howtocook.tv.data.DirectoryAssetSource
import com.yexingyu.howtocook.tv.data.Recipe
import com.yexingyu.howtocook.tv.data.RecipeRepository
import com.yexingyu.howtocook.tv.data.RecipeRepositoryTest
import com.yexingyu.howtocook.tv.data.StepItem
import com.yexingyu.howtocook.tv.data.Steps
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** 分类页筛选 chip 与展示文案单测。 */
class RecipeFiltersTest {

    private lateinit var repo: RecipeRepository

    @Before
    fun setUp() {
        repo = RecipeRepository(DirectoryAssetSource(RecipeRepositoryTest.assetsRoot()))
    }

    @Test
    fun filterCountsMatchData() {
        val all = repo.allRecipes()
        assertEquals(374, RecipeFilters.apply(all, RecipeFilter.ALL).size)
        assertEquals(156, RecipeFilters.count(all, RecipeFilter.WITHIN_30))
        assertEquals(134, RecipeFilters.count(all, RecipeFilter.DIFFICULTY_LE_2))
        assertEquals(79, RecipeFilters.count(all, RecipeFilter.WITHIN_15))
        val beginner = all.count { RecipeFilter.TAG_BEGINNER in it.tags }
        assertEquals(beginner, RecipeFilters.count(all, RecipeFilter.BEGINNER))
        assertTrue("数据里应有足够多的「新手友好」菜谱", beginner > 50)
    }

    @Test
    fun filterPredicatesRespectUnknownTime() {
        val all = repo.allRecipes()
        assertTrue(RecipeFilters.apply(all, RecipeFilter.WITHIN_30).all { (it.estimatedMinutes ?: 999) <= 30 })
        assertTrue(RecipeFilters.apply(all, RecipeFilter.DIFFICULTY_LE_2).all { it.difficulty in 1..2 })
        assertTrue(RecipeFilters.apply(all, RecipeFilter.WITHIN_15).all { (it.estimatedMinutes ?: 999) <= 15 })
        assertTrue(RecipeFilters.apply(all, RecipeFilter.BEGINNER).all { RecipeFilter.TAG_BEGINNER in it.tags })

        val unknownTime = all.first { it.estimatedMinutes == null }
        assertFalse(RecipeFilter.WITHIN_30.matches(unknownTime))
        assertFalse(RecipeFilter.WITHIN_15.matches(unknownTime))
    }

    @Test
    fun filterFromKeyAndCardSubtitle() {
        assertEquals(RecipeFilter.ALL, RecipeFilter.fromKey(null))
        assertEquals(RecipeFilter.ALL, RecipeFilter.fromKey("nope"))
        assertEquals(RecipeFilter.WITHIN_15, RecipeFilter.fromKey("within15"))

        val potato = repo.allRecipes().first { it.name == "拔丝土豆" }
        assertEquals("约 30 分钟 · 难度 ★★★", RecipeFilters.cardSubtitle(potato))
        val unknown = repo.allRecipes().first { it.estimatedMinutes == null }
        assertEquals("难度 ${"★".repeat(unknown.difficulty)}", RecipeFilters.cardSubtitle(unknown))
    }

    @Test
    fun airFryerFilterMatchesRealData() {
        val all = repo.allRecipes()
        val hits = RecipeFilters.apply(all, RecipeFilter.AIR_FRYER)
        assertEquals(10, hits.size)
        assertEquals(10, RecipeFilters.count(all, RecipeFilter.AIR_FRYER))
        assertTrue("命中项都必须提到空气炸锅", hits.all { RecipeFilters.mentionsAirFryer(it) })
        assertTrue("应包含工具写空气炸锅的菜", hits.any { r -> r.tools.any { it.contains("空气炸锅") } })
        assertTrue(
            "应包含只在原料 / 步骤 / searchText 里提到空气炸锅的菜",
            hits.any { r -> r.tools.none { it.contains("空气炸锅") } },
        )
        assertTrue(hits.any { r -> r.steps.flat.any { it.text.contains("空气炸锅") } || r.searchText.contains("空气炸锅") })
        assertTrue("拔丝土豆不该命中", RecipeFilters.apply(all, RecipeFilter.AIR_FRYER).none { it.name == "拔丝土豆" })
        assertTrue(RecipeFilter.AIR_FRYER.matches(all.first { it.name == "空气炸锅脆皮现腌炸鸡" }))

        // 枚举 key / label / fromKey
        assertEquals("airfryer", RecipeFilter.AIR_FRYER.key)
        assertEquals("空气炸锅", RecipeFilter.AIR_FRYER.label)
        assertEquals(RecipeFilter.AIR_FRYER, RecipeFilter.fromKey("airfryer"))
        // 既有筛选不受影响
        assertEquals(156, RecipeFilters.count(all, RecipeFilter.WITHIN_30))
        assertEquals(134, RecipeFilters.count(all, RecipeFilter.DIFFICULTY_LE_2))
        assertEquals(79, RecipeFilters.count(all, RecipeFilter.WITHIN_15))
    }

    @Test
    fun airFryerFilterIsSafeOnEmptyAndSyntheticInput() {
        assertTrue(RecipeFilters.apply(emptyList(), RecipeFilter.AIR_FRYER).isEmpty())
        assertEquals(0, RecipeFilters.count(emptyList(), RecipeFilter.AIR_FRYER))
        // 空菜谱（没有任何字段）安全返回 false
        assertFalse(RecipeFilter.AIR_FRYER.matches(Recipe()))
        // tools / 原料 / 步骤 / searchText 任一命中即算
        assertTrue(RecipeFilter.AIR_FRYER.matches(Recipe(id = "x", name = "x", tools = listOf("空气炸锅"))))
        assertTrue(RecipeFilter.AIR_FRYER.matches(Recipe(id = "x", name = "x", ingredientsRaw = listOf("空气炸锅纸 1 张"))))
        assertTrue(
            RecipeFilter.AIR_FRYER.matches(
                Recipe(id = "x", name = "x", steps = Steps(flat = listOf(StepItem(text = "放入空气炸锅 180 度 10 分钟")))),
            ),
        )
        assertTrue(RecipeFilter.AIR_FRYER.matches(Recipe(id = "x", name = "x", searchText = "鸡翅 空气炸锅 快手")))
        assertFalse(RecipeFilter.AIR_FRYER.matches(Recipe(id = "x", name = "x", tools = listOf("烤箱"), searchText = "烤箱 蛋糕")))
        // 空白关键字不当命中
        assertFalse(RecipeFilters.mentionsAirFryer(Recipe(tools = listOf("空气炸锅")), keyword = "  "))
    }

    @Test
    fun cardSubtitleNoDurationRuleIsUniformAcrossAllRecipes() {
        // W4-08 固化规则：有预计时间 →「约 X 分钟 · 难度 ★★」；无时长 → 省略时长、只留「难度 ★★」
        // （不写「时长未知」；难度星数在 374 道里永不丢失）
        for (recipe in repo.allRecipes()) {
            val sub = RecipeFilters.cardSubtitle(recipe)
            val stars = "★".repeat(recipe.difficulty.coerceIn(1, 5))
            assertTrue("副信息必须以难度结尾：${recipe.name} → $sub", sub.endsWith("难度 $stars"))
            assertEquals("有/无时长前缀应与数据一致：${recipe.name} → $sub", recipe.estimatedMinutes != null, sub.startsWith("约 "))
            assertFalse("不写时长未知：${recipe.name} → $sub", sub.contains("未知"))
        }
        val unknown = repo.allRecipes().first { it.estimatedMinutes == null }
        val unknownSub = RecipeFilters.cardSubtitle(unknown)
        assertFalse(unknownSub.contains("分钟"))
        val withTime = repo.allRecipes().first { it.estimatedMinutes != null }
        // 时长带「约」；≥60 分钟按小时（约 1 小时 / 约 1 小时 30 分钟），与 RecipeMeta.durationText 一致
        assertTrue(
            RecipeFilters.cardSubtitle(withTime).startsWith(RecipeMeta.durationText(withTime.estimatedMinutes) + " · 难度 "),
        )
        val hourRecipe = repo.allRecipes().first { it.estimatedMinutes == 60 }
        assertEquals("约 1 小时 · 难度 ${"★".repeat(hourRecipe.difficulty.coerceIn(1, 5))}", RecipeFilters.cardSubtitle(hourRecipe))
        val longRecipe = repo.allRecipes().first { r ->
            val m = r.estimatedMinutes
            m != null && m >= 60 && m % 60 != 0
        }
        assertTrue(RecipeFilters.cardSubtitle(longRecipe).startsWith("约 ") && RecipeFilters.cardSubtitle(longRecipe).contains(" 小时 "))
    }
}
