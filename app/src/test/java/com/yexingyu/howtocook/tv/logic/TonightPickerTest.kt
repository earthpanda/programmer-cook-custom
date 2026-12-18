package com.yexingyu.howtocook.tv.logic

import com.yexingyu.howtocook.tv.data.DirectoryAssetSource
import com.yexingyu.howtocook.tv.data.Recipe
import com.yexingyu.howtocook.tv.data.RecipeRepository
import com.yexingyu.howtocook.tv.data.RecipeRepositoryTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlin.random.Random

/** 「今晚吃什么 / 今日推荐」挑选器单测：日期确定性 + 换一道不重复当前。 */
class TonightPickerTest {

    private lateinit var repo: RecipeRepository

    @Before
    fun setUp() {
        repo = RecipeRepository(DirectoryAssetSource(RecipeRepositoryTest.assetsRoot()))
    }

    @Test
    fun pickForDateIsDeterministicPerDay() {
        val a = TonightPicker(repo)
        val b = TonightPicker(repo)
        val first = a.pickForDate(20261217)
        assertNotNull(first)
        assertEquals(first!!.id, b.pickForDate(20261217)!!.id)
        assertEquals(first.id, a.pickForDate(20261217)!!.id)

        val ids = (1..30).map { a.pickForDate(20261200 + it)!!.id }.toSet()
        assertTrue("不同日期应能挑出多道菜", ids.size > 1)
        assertTrue("挑出来的必须是真实菜谱", ids.all { repo.recipeById(it) != null })
    }

    @Test
    fun nextNeverRepeatsCurrent() {
        val picker = TonightPicker(repo, Random(42))
        var current = picker.pickForDate(20261217)!!
        repeat(60) {
            val next = picker.next(current.id)!!
            assertNotEquals("换一道不能重复当前", current.id, next.id)
            assertNotNull(repo.recipeById(next.id))
            assertTrue(next.name.isNotBlank())
            current = next
        }
    }

    @Test
    fun nextAvoidsRecentlyShownRecipes() {
        val picker = TonightPicker(repo, Random(7))
        val seen = ArrayList<String>()
        var current: Recipe? = null
        repeat(TonightPicker.HISTORY_LIMIT) {
            val next = picker.next(current?.id)!!
            seen += next.id
            current = next
        }
        assertEquals("最近换过的菜不应重复", seen.size, seen.toSet().size)
    }

    @Test
    fun nextWithNullCurrentStillReturnsRecipe() {
        val picker = TonightPicker(repo, Random(1))
        val r = picker.next(null)
        assertNotNull(r)
        assertNotNull(repo.recipeById(r!!.id))
    }
}
