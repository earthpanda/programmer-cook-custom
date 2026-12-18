package com.yexingyu.howtocook.tv.logic

import com.yexingyu.howtocook.tv.data.CoverInfo
import com.yexingyu.howtocook.tv.data.DirectoryAssetSource
import com.yexingyu.howtocook.tv.data.Recipe
import com.yexingyu.howtocook.tv.data.RecipeRepository
import com.yexingyu.howtocook.tv.data.RecipeRepositoryTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * 0.4.0（方案 §10）GenTV 面板 lead「今晚吃什么」策略单测：
 * 主食优先 / 正常情况永不 drink / 无主食回退非饮品正餐 / 极端兜底不崩 / 同日稳定 / 排除今日推荐 / 有封面优先。
 */
class PanelLeadPickerTest {

    private lateinit var repo: RecipeRepository

    @Before
    fun setUp() {
        repo = RecipeRepository(DirectoryAssetSource(RecipeRepositoryTest.assetsRoot()))
    }

    private fun recipe(
        id: String,
        category: String,
        hasCover: Boolean = true,
        categoryName: String = "",
        name: String = id,
    ): Recipe = Recipe(
        id = id,
        name = name,
        category = category,
        categoryName = categoryName,
        coverStatus = if (hasCover) Recipe.COVER_STATUS_HAS_COVER else Recipe.COVER_STATUS_PLACEHOLDER,
        cover = if (hasCover) CoverInfo(file = "covers/$id.webp") else CoverInfo(),
    )

    @Test
    fun realDataLeadIsAlwaysCoveredStapleAndNeverDrink() {
        val all = repo.allRecipes()
        assertEquals(59, all.count { it.category == "staple" })
        assertTrue("数据现状：主食全部有封面", all.filter { it.category == "staple" }.all { it.hasCover })

        for (offset in 0 until 366) {
            val dateKey = 20260101 + offset
            val daily = TonightPicker(repo).pickForDate(dateKey)
            val lead = PanelLeadPicker.pick(all, dateKey, daily)
            assertNotNull(lead)
            assertEquals("有主食时 lead 必须是主食（dateKey=$dateKey）", "staple", lead!!.category)
            assertTrue("lead 应有封面（dateKey=$dateKey）", lead.hasCover)
            assertNotEquals("lead 不得与今日推荐同一道（dateKey=$dateKey）", daily?.id, lead.id)
            assertNotEquals("lead 永不 drink", "drink", lead.category)
            assertFalse(lead.category in PanelLeadPicker.EXCLUDED_CATEGORIES)
        }
    }

    @Test
    fun sameDaySameLeadAndVariesAcrossDays() {
        val all = repo.allRecipes()
        assertEquals(
            PanelLeadPicker.pick(all, 20261218)!!.id,
            PanelLeadPicker.pick(all, 20261218)!!.id,
        )
        val ids = (0 until 30).map { offset ->
            PanelLeadPicker.pick(all, 20260101 + offset)!!.id
        }
        assertTrue("30 天内应换过不少主食：${ids.toSet().size}", ids.toSet().size >= 5)
        assertTrue("相邻两天不能完全不变", ids.zipWithNext().any { (a, b) -> a != b })
    }

    @Test
    fun withoutStapleFallsBackToNonDrinkDinnerCategories() {
        val pool = listOf(
            recipe("drink1", "drink"),
            recipe("drink2", "drink"),
            recipe("dessert1", "dessert"),
            recipe("semi1", "semi-finished"),
            recipe("cond1", "condiment"),
            recipe("meat1", "meat_dish"),
            recipe("veg1", "vegetable_dish"),
            recipe("aqua1", "aquatic"),
            recipe("soup1", "soup"),
            recipe("bf1", "breakfast"),
        )
        val allowed = setOf("meat_dish", "vegetable_dish", "aquatic", "soup", "breakfast")
        val picks = (0 until 80).map { offset -> PanelLeadPicker.pick(pool, 20260101 + offset)!! }
        assertTrue("无主食时应回退到非饮品正餐分类：${picks.map { it.category }.distinct()}", picks.all { it.category in allowed })
        assertTrue("永不 drink", picks.none { it.category == "drink" })
        assertTrue("永不用 dessert / condiment / semi-finished", picks.none { it.category in PanelLeadPicker.EXCLUDED_CATEGORIES })
        assertTrue("应能从多个正餐分类里挑出来", picks.map { it.id }.distinct().size >= 3)
    }

    @Test
    fun stapleWinsOverOtherDinnerCategoriesEvenIfPlaceholder() {
        // 有主食（哪怕占位封面）→ 仍是主食优先；主食有多道时优先有封面的那道
        val pool = listOf(
            recipe("meat-cover", "meat_dish", hasCover = true),
            recipe("staple-ph", "staple", hasCover = false),
        )
        for (offset in 0 until 20) {
            val lead = PanelLeadPicker.pick(pool, 20260101 + offset)!!
            assertEquals("有主食就优先主食", "howtocook:staple-ph", lead.uid)
        }

        val withCover = pool + recipe("staple-cover", "staple", hasCover = true)
        for (offset in 0 until 20) {
            val lead = PanelLeadPicker.pick(withCover, 20260101 + offset)!!
            assertEquals("同为主食时优先有封面", "howtocook:staple-cover", lead.uid)
        }
    }

    @Test
    fun prefersCoverWithinFallbackTier() {
        val pool = listOf(
            recipe("meat-ph", "meat_dish", hasCover = false),
            recipe("meat-cover", "meat_dish", hasCover = true),
            recipe("soup-ph", "soup", hasCover = false),
        )
        for (offset in 0 until 20) {
            val lead = PanelLeadPicker.pick(pool, 20260101 + offset)!!
            assertEquals("howtocook:meat-cover", lead.uid)
        }
    }

    @Test
    fun extremeFallbackAvoidsDrinkAndNeverCrashes() {
        assertNull("空菜谱返回 null", PanelLeadPicker.pick(emptyList(), 20260101))
        assertTrue(PanelLeadPicker.pickPool(emptyList()).isEmpty())

        // 只剩饮料 + 甜点 → 尽量避开 drink，用甜点
        val drinksAndDessert = listOf(
            recipe("drink1", "drink", hasCover = true),
            recipe("drink2", "drink", hasCover = true),
            recipe("dessert1", "dessert", hasCover = false),
        )
        for (offset in 0 until 20) {
            val lead = PanelLeadPicker.pick(drinksAndDessert, 20260101 + offset)!!
            assertEquals("只剩饮料 + 甜点时优先非 drink", "dessert", lead.category)
        }

        // 只剩饮料 → 极端兜底仍返回（不崩），但这是唯一可能出现 drink 的情况
        val onlyDrinks = listOf(recipe("drink1", "drink"), recipe("drink2", "drink"))
        val drinkLead = PanelLeadPicker.pick(onlyDrinks, 20260101)
        assertNotNull(drinkLead)
        assertEquals("drink", drinkLead!!.category)
        assertTrue(drinkLead.id in setOf("drink1", "drink2"))

        // 未知新分类（不在正餐也不在排除名单）也能在兜底里被挑中
        val unknown = listOf(recipe("x1", "future_category"))
        assertEquals("howtocook:x1", PanelLeadPicker.pick(unknown, 20260101)!!.uid)

        // 空 id 菜谱被跳过
        assertNull(PanelLeadPicker.pick(listOf(Recipe(name = "无名")), 20260101))
    }

    @Test
    fun excludesDailyRecipeByUid() {
        val pool = listOf(recipe("st1", "staple"), recipe("st2", "staple"))
        for (offset in 0 until 20) {
            val dateKey = 20260101 + offset
            val first = PanelLeadPicker.pick(pool, dateKey)!!
            val lead = PanelLeadPicker.pick(pool, dateKey, daily = first)!!
            assertNotEquals("lead 不得等于今日推荐", first.uid, lead.uid)
            val other = pool.first { it.uid != first.uid }
            assertEquals("排除今日推荐后只剩另一道主食", other.uid, lead.uid)
        }

        // daily 不是主食时不影响主食优先
        val all = repo.allRecipes()
        val nonStapleDaily = all.first { it.category == "meat_dish" }
        assertEquals("staple", PanelLeadPicker.pick(all, 20261218, nonStapleDaily)!!.category)

        // 只有今日推荐这一道时仍返回它（不返回 null、不崩）
        val onlyDaily = listOf(recipe("st1", "staple"))
        assertEquals("howtocook:st1", PanelLeadPicker.pick(onlyDaily, 20260101, onlyDaily[0])!!.uid)
    }
}
