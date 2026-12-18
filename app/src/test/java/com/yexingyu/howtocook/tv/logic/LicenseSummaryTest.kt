package com.yexingyu.howtocook.tv.logic

import com.yexingyu.howtocook.tv.data.CoverImage
import com.yexingyu.howtocook.tv.data.CoverInfo
import com.yexingyu.howtocook.tv.data.DirectoryAssetSource
import com.yexingyu.howtocook.tv.data.Recipe
import com.yexingyu.howtocook.tv.data.RecipeRepository
import com.yexingyu.howtocook.tv.data.RecipeRepositoryTest
import com.yexingyu.howtocook.tv.data.SourceIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** v0.3.0 WP4.4：来源与许可汇总 / 文案单测（纯 Kotlin；数据取 assets 374 道）。 */
class LicenseSummaryTest {

    private lateinit var repo: RecipeRepository

    @Before
    fun setUp() {
        repo = RecipeRepository(DirectoryAssetSource(RecipeRepositoryTest.assetsRoot()))
    }

    @Test
    fun licenseCategoryMapping() {
        assertEquals("unlicense", LicenseSummary.categoryOf("Unlicense"))
        assertEquals("ccBySa", LicenseSummary.categoryOf("CC BY-SA 4.0"))
        assertEquals("ccBySa", LicenseSummary.categoryOf("CC BY-SA 2.0"))
        assertEquals("ccBy", LicenseSummary.categoryOf("CC BY 2.0"))
        assertEquals("ccBy", LicenseSummary.categoryOf("CC BY 4.0"))
        assertEquals("cc0", LicenseSummary.categoryOf("CC0"))
        assertEquals("publicDomain", LicenseSummary.categoryOf("Public domain"))
        assertEquals("unknownWeb", LicenseSummary.categoryOf("unknown (web)"))
        assertEquals("other", LicenseSummary.categoryOf(""))
        assertEquals("other", LicenseSummary.categoryOf(null))
        assertEquals("other", LicenseSummary.categoryOf("All rights reserved"))
    }

    @Test
    fun statsMatchDataSnapshot() {
        val stats = LicenseSummary.stats(repo.allRecipes())
        // 主封面 374 张（v0.3.0 封面成品图替换 41 道后口径）：Unlicense 148 / CC BY-SA 88 / CC BY 48 / CC0 23 / 公有领域 4 / unknown (web) 63
        //（替换前：Unlicense 180 / CC BY-SA 88 / CC BY 50 / CC0 27 / 公有领域 4 / unknown (web) 25；41 道主封面 origin=web-fix → unknown (web)）
        assertEquals(374, stats.mainTotal)
        assertEquals(546, stats.allImages)
        assertEquals(148, stats.unlicense)
        assertEquals(88, stats.ccBySa)
        assertEquals(48, stats.ccBy)
        assertEquals(23, stats.cc0)
        assertEquals(4, stats.publicDomain)
        assertEquals(63, stats.unknownWeb)
        assertEquals(0, stats.other)
        assertEquals(
            374,
            stats.unlicense + stats.ccBySa + stats.ccBy + stats.cc0 + stats.publicDomain + stats.unknownWeb + stats.other,
        )
        val line = LicenseSummary.summaryLine(stats)
        assertEquals(
            "主封面 374 张：Unlicense 148 · CC BY-SA 88 · CC BY 48 · CC0 23 · 公有领域 4 · 网页来源未标注 63",
            line,
        )
        assertFalse("汇总文案不得出现食材字样", line.contains("食材"))
    }

    @Test
    fun coverLinesAndDetailLinesCoverAllAttributionBuckets() {
        val all = repo.allRecipes()
        // 1) Unlicense（仓库自带图）：HowToCook contributors · Unlicense · 来源页 github.com
        val repoDish = all.first { it.mainCoverImage?.license == "Unlicense" }
        val repoLine = LicenseSummary.coverLine(repoDish)
        assertTrue(repoLine, repoLine.contains("封面来源：HowToCook contributors · Unlicense"))
        assertTrue(repoLine, repoLine.contains("来源页 github.com"))
        // 2) unknown (web) 63 张（原 25 + 封面成品图替换 41）：不编造作者 / 许可，明示「网络检索图片 · 许可未标注（仅作菜品示意图）」
        val unknownDish = all.first { it.mainCoverImage?.license == "unknown (web)" }
        val unknownLine = LicenseSummary.coverLine(unknownDish)
        assertTrue(unknownLine, unknownLine.contains("网络检索图片 · 许可未标注（仅作菜品示意图）"))
        assertFalse(unknownLine.contains("©"))
        assertEquals("网页来源未署名", unknownDish.mainCoverImage?.author)
        assertEquals("unknown (web)", unknownDish.mainCoverImage?.license)
        // 3) CC BY / CC BY-SA：必须带作者 + 许可（CC BY-SA 另标「同许可共享」）
        val ccByDish = all.first { LicenseSummary.categoryOf(it.mainCoverImage?.license) == "ccBy" }
        val ccByLine = LicenseSummary.coverLine(ccByDish)
        assertTrue(ccByLine, ccByLine.contains("©"))
        assertTrue(ccByLine, ccByLine.contains(ccByDish.mainCoverImage!!.license!!))
        val ccBySaDish = all.first { LicenseSummary.categoryOf(it.mainCoverImage?.license) == "ccBySa" }
        assertTrue(LicenseSummary.coverLine(ccBySaDish).contains("同许可共享"))
        // 4) CC0 / Public domain：仍需标注来源页
        val cc0Dish = all.first { it.mainCoverImage?.license == "CC0" }
        assertTrue(LicenseSummary.coverLine(cc0Dish).contains("CC0"))
        // 5) 详情页「来源与许可」逐行
        val potato = all.first { it.name == "拔丝土豆" }
        val lines = LicenseSummary.detailLines(potato)
        assertEquals("菜谱来源：HowToCook（Anduin2017/HowToCook）· The Unlicense（公有领域）", lines[0])
        assertTrue(lines[1].startsWith("原文：https://github.com/Anduin2017/HowToCook/blob/d9766cbec47531dd500a3b4585a2d89115606c2e/dishes/"))
        assertTrue(lines[2].startsWith("封面来源："))
        assertTrue(lines[3].contains("卡路里与制作时长为估算值"))
        assertTrue(lines[4].contains("assets/data/attribution.json"))
    }

    @Test
    fun aboutRowsAndHostParsing() {
        val rows = LicenseSummary.aboutRows(repo.allRecipes())
        val labels = rows.map { it.first }
        assertEquals(listOf("菜谱内容", "封面许可", "网页图说明", "逐图署名", "估算声明", "免责说明"), labels)
        val values = rows.map { it.second }
        assertTrue(values[0].contains("Unlicense"))
        assertTrue(values[1].contains("Unlicense 148"))
        assertTrue(values[1].contains("网页来源未标注 63"))
        assertTrue(values[2].startsWith("63 张主封面来自网页检索"))
        assertTrue(values[3].contains("546 张") && values[3].contains("attribution.json"))
        assertTrue(values[4].contains("估算"))
        assertTrue(values[5].contains("无隶属关系"))

        assertEquals("github.com", LicenseSummary.hostOf("https://github.com/Anduin2017/HowToCook"))
        assertEquals("zhihu.com", LicenseSummary.hostOf("http://www.zhihu.com/zvideo/123?utm_id=1"))
        assertEquals("commons.wikimedia.org", LicenseSummary.hostOf("https://commons.wikimedia.org/wiki/File:X.jpg"))
        assertEquals("", LicenseSummary.hostOf(null))
        assertEquals("", LicenseSummary.hostOf("  "))
    }

    @Test
    fun syntheticRecipesCountAsOtherWhenLicenseUnknown() {
        val r = Recipe(
            id = "x/1",
            name = "测试",
            sourceId = SourceIds.DEFAULT,
            cover = CoverInfo(
                file = "covers/x.webp",
                images = listOf(
                    CoverImage(file = "covers/x.webp", license = "Proprietary"),
                    CoverImage(file = "covers/x-2.webp", license = "CC0"),
                ),
            ),
        )
        val stats = LicenseSummary.stats(listOf(r))
        assertEquals(1, stats.mainTotal)
        assertEquals(2, stats.allImages)
        assertEquals(1, stats.other)
        assertTrue(LicenseSummary.summaryLine(stats).contains("其它 1"))
    }
}
