package com.yexingyu.howtocook.tv.logic

import com.yexingyu.howtocook.tv.data.CoverInfo
import com.yexingyu.howtocook.tv.data.DirectoryAssetSource
import com.yexingyu.howtocook.tv.data.Recipe
import com.yexingyu.howtocook.tv.data.RecipeRepository
import com.yexingyu.howtocook.tv.data.RecipeRepositoryTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlin.random.Random

/** 0.4.0「一桌菜」挑选器单测：荤/素/汤各 1、排除 Hero、优先有封面、缺分类补齐、不重复、同上次重取。 */
class TableComboPickerTest {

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
    fun realDataComboIsOneMeatOneVegetableOneSoup() {
        val all = repo.allRecipes()
        val realUids = all.map { it.uid }.toSet()
        for (seed in 1..40) {
            val combo = TableComboPicker.pick(all, random = Random(seed))
            assertEquals(3, combo.size)
            assertTrue(combo.isComplete)
            assertEquals("一桌菜不能重复", 3, combo.uids.distinct().size)
            assertEquals(listOf("荤", "素", "汤"), combo.labels)
            assertEquals(listOf("meat_dish", "vegetable_dish", "soup"), combo.recipes.map { it.category })
            assertTrue(combo.recipes.all { it.hasCover })
            assertTrue(combo.uids.all { it in realUids })
            assertEquals(TableCourse.MEAT, combo.dishes[0].course)
            assertEquals(TableCourse.VEGETABLE, combo.dishes[1].course)
            assertEquals(TableCourse.SOUP, combo.dishes[2].course)
        }
    }

    @Test
    fun excludesHeroUid() {
        val all = repo.allRecipes()
        val heroes = listOf(
            all.first { it.category == "meat_dish" },
            all.first { it.category == "vegetable_dish" },
            all.first { it.category == "soup" },
        )
        for (hero in heroes) {
            for (seed in 1..30) {
                val combo = TableComboPicker.pick(all, excludeUid = hero.uid, random = Random(seed))
                assertFalse("不能把 Hero 再挑进一桌菜", combo.uids.contains(hero.uid))
                assertEquals(3, combo.size)
                assertEquals(3, combo.uids.distinct().size)
                assertEquals(listOf("荤", "素", "汤"), combo.labels)
            }
        }
    }

    @Test
    fun prefersCoverRecipesWithinCategory() {
        val pool = listOf(
            recipe("m-cover", "meat_dish", hasCover = true),
            recipe("m-ph1", "meat_dish", hasCover = false),
            recipe("m-ph2", "meat_dish", hasCover = false),
            recipe("v-cover", "vegetable_dish", hasCover = true),
            recipe("v-ph", "vegetable_dish", hasCover = false),
            // 汤只有占位封面 → 允许退回占位菜
            recipe("s-ph", "soup", hasCover = false),
        )
        for (seed in 1..20) {
            val combo = TableComboPicker.pick(pool, random = Random(seed))
            assertEquals(
                listOf("howtocook:m-cover", "howtocook:v-cover", "howtocook:s-ph"),
                combo.uids,
            )
        }
    }

    @Test
    fun missingCategoryIsFilledFromRemainingWithoutCrashOrDuplicates() {
        val noSoup = listOf(
            recipe("m1", "meat_dish"),
            recipe("m2", "meat_dish"),
            recipe("v1", "vegetable_dish"),
            recipe("v2", "vegetable_dish"),
        )
        for (seed in 1..30) {
            val combo = TableComboPicker.pick(noSoup, random = Random(seed))
            assertEquals("缺汤也要补齐 3 道", 3, combo.size)
            assertEquals(3, combo.uids.distinct().size)
            assertTrue(combo.recipes.all { it.category in setOf("meat_dish", "vegetable_dish") })
            assertTrue(combo.dishes.all { it.label in setOf("荤", "素") })
        }

        // 荤 / 素 / 汤全都没有时，用其余分类（水产 / 主食 …）补齐，标签退回分类名
        val others = listOf(
            recipe("a1", "aquatic", categoryName = "水产"),
            recipe("s1", "staple", categoryName = "主食"),
            recipe("d1", "dessert", categoryName = "甜品"),
            recipe("r1", "drink", categoryName = "饮品"),
        )
        for (seed in 1..15) {
            val combo = TableComboPicker.pick(others, random = Random(seed))
            assertEquals(3, combo.size)
            assertEquals(3, combo.uids.distinct().size)
            assertTrue(combo.recipes.all { TableCourse.ofCategory(it.category) == null })
            assertTrue(combo.dishes.all { it.course == null })
            assertTrue(combo.labels.all { it in setOf("水产", "主食", "甜品", "饮品") })
        }
    }

    @Test
    fun excludedSoupFallsBackToSubstitute() {
        val pool = listOf(
            recipe("m1", "meat_dish"),
            recipe("v1", "vegetable_dish"),
            recipe("v2", "vegetable_dish"),
            recipe("s1", "soup"),
        )
        val combo = TableComboPicker.pick(pool, excludeUid = "howtocook:s1", random = Random(5))
        assertEquals(3, combo.size)
        assertEquals(3, combo.uids.distinct().size)
        assertFalse(combo.uids.contains("howtocook:s1"))
        assertFalse(combo.recipes.any { it.category == "soup" })
    }

    @Test
    fun neverDuplicatesAndHandlesTinyOrEmptyPools() {
        assertTrue(TableComboPicker.pick(emptyList(), random = Random(1)).isEmpty)
        assertEquals(TableCombo.EMPTY, TableComboPicker.pick(emptyList()))

        // 重复 uid 去重；空 id 跳过
        val dupes = listOf(
            recipe("m1", "meat_dish"),
            recipe("m1", "meat_dish"),
            recipe("", "soup"),
            recipe("s1", "soup"),
        )
        val combo = TableComboPicker.pick(dupes, random = Random(2))
        assertEquals(listOf("howtocook:m1", "howtocook:s1"), combo.uids)
        assertEquals(2, combo.size)
        assertFalse(combo.isComplete)

        // 只有一道
        val single = TableComboPicker.pick(listOf(recipe("m1", "meat_dish")), random = Random(2))
        assertEquals(1, single.size)
        assertEquals(listOf("荤"), single.labels)
    }

    @Test
    fun repicksOnceWhenComboEqualsPrevious() {
        val pool = listOf(
            recipe("m1", "meat_dish"), recipe("m2", "meat_dish"), recipe("m3", "meat_dish"),
            recipe("v1", "vegetable_dish"), recipe("v2", "vegetable_dish"), recipe("v3", "vegetable_dish"),
            recipe("s1", "soup"), recipe("s2", "soup"), recipe("s3", "soup"),
        )
        val first = TableComboPicker.pick(pool, random = Random(42))
        val second = TableComboPicker.pick(pool, previous = first, random = Random(42))
        assertFalse("与上次完全相同时应重取一次", first.sameDishesAs(second))
        assertEquals(3, second.size)
        assertEquals(3, second.uids.distinct().size)
        assertTrue(first.sameDishesAs(first))

        // previous = null（首次挑选）不做重取比较
        val again = TableComboPicker.pick(pool, previous = null, random = Random(42))
        assertTrue(first.sameDishesAs(again))

        // previous 不同时保持原搭配（不额外消耗随机数）
        val third = TableComboPicker.pick(pool, previous = second, random = Random(42))
        assertTrue(first.sameDishesAs(third))
    }

    @Test
    fun repickStopsWhenOnlyOneComboExists() {
        val pool = listOf(
            recipe("m1", "meat_dish"),
            recipe("v1", "vegetable_dish"),
            recipe("s1", "soup"),
        )
        val first = TableComboPicker.pick(pool, random = Random(1))
        val second = TableComboPicker.pick(pool, previous = first, random = Random(1))
        assertTrue(first.sameDishesAs(second))
        assertEquals(first.uids, second.uids)
        assertEquals(listOf("荤", "素", "汤"), second.labels)
    }
}
