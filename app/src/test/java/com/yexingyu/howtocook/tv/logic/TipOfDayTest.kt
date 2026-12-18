package com.yexingyu.howtocook.tv.logic

import com.yexingyu.howtocook.tv.data.DirectoryAssetSource
import com.yexingyu.howtocook.tv.data.RecipeRepository
import com.yexingyu.howtocook.tv.data.RecipeRepositoryTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/** 0.4.0「每日小贴士」单测：同日期同结果、不同日期变化合理、空列表安全。 */
class TipOfDayTest {

    private lateinit var repo: RecipeRepository

    @Before
    fun setUp() {
        repo = RecipeRepository(DirectoryAssetSource(RecipeRepositoryTest.assetsRoot()))
    }

    @Test
    fun pickIsDeterministicForSameDate() {
        val tips = repo.tips()
        assertEquals(19, tips.size)
        val date = LocalDate.of(2026, 1, 15)
        val a = TipOfDay.pick(tips, date)
        assertNotNull(a)
        assertEquals(a, TipOfDay.pick(tips, date))
        assertEquals(a, TipOfDay.pick(tips, 2026, 1, 15))
        assertEquals(a, TipOfDay.pickByKey(tips, 20260115))
        assertEquals(a, TipOfDay.pickByKey(tips, 20260115))
        assertTrue("挑出来的必须是 tips 列表里的那篇", a in tips)
    }

    @Test
    fun variesAcrossDatesAndCoversListReasonable() {
        val tips = repo.tips()
        val start = LocalDate.of(2026, 1, 1)
        val picks = (0 until 30).map { TipOfDay.pick(tips, start.plusDays(it.toLong()))!! }
        assertTrue(picks.all { it in tips })
        val distinct30 = picks.map { it.id }.distinct().size
        assertTrue("30 天内应换过不少篇：$distinct30", distinct30 >= 5)
        assertTrue("相邻两天不能完全不变", (0 until 29).any { picks[it].id != picks[it + 1].id })
        val distinct60 = (0 until 60).map { TipOfDay.pick(tips, start.plusDays(it.toLong()))!!.id }.distinct().size
        assertTrue("60 天内应覆盖大半 tips：$distinct60", distinct60 >= 10)
    }

    @Test
    fun indexStaysInBounds() {
        val tips = repo.tips()
        for (key in listOf(19700101, 20260101, 20260228, 20261231, 99991231)) {
            val index = TipOfDay.indexFor(tips.size, key)
            assertTrue("index 越界：$key → $index", index in tips.indices)
            assertTrue(TipOfDay.pickByKey(tips, key) in tips)
        }
        assertEquals(0, TipOfDay.indexFor(0, 20260101))
    }

    @Test
    fun emptyTipsAreSafe() {
        assertNull(TipOfDay.pick(emptyList(), LocalDate.of(2026, 1, 1)))
        assertNull(TipOfDay.pick(emptyList(), 2026, 1, 1))
        assertNull(TipOfDay.pickByKey(emptyList(), 20260101))
        assertNull(TipOfDay.pickToday(emptyList()))
    }

    @Test
    fun dateKeyFormatAndPickToday() {
        assertEquals(20260115, TipOfDay.dateKey(LocalDate.of(2026, 1, 15)))
        assertEquals(20260115, TipOfDay.dateKey(2026, 1, 15))
        assertEquals(20261231, TipOfDay.dateKey(LocalDate.of(2026, 12, 31)))

        val tips = repo.tips()
        val date = LocalDate.of(2026, 1, 15)
        val millis = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() + 3_600_000L
        assertEquals(TipOfDay.pick(tips, date), TipOfDay.pickToday(tips, clock = { millis }))
        // pickToday 默认时钟也能跑（不崩、结果在 tips 里）
        assertTrue(TipOfDay.pickToday(tips) in tips)
    }
}
