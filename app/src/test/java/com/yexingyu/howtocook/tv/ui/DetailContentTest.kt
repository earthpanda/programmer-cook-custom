package com.yexingyu.howtocook.tv.ui

import com.yexingyu.howtocook.tv.data.CoverImage
import com.yexingyu.howtocook.tv.data.CoverInfo
import com.yexingyu.howtocook.tv.data.Recipe
import com.yexingyu.howtocook.tv.data.Tip
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 详情页（0.4.0 · 03-detail）纯文案 / 小技巧挑选 / 来源与许可数据的断言。 */
class DetailContentTest {

    private fun recipe(
        id: String = "meat_dish/宫保鸡丁/宫保鸡丁",
        name: String = "宫保鸡丁",
        categoryName: String = "荤菜",
        minutes: Int? = 90,
        difficulty: Int = 4,
        calories: Int = 1790,
        summary: String = "鸡丁滑嫩、花生酥香。",
        tipsRefs: List<String> = emptyList(),
    ): Recipe = Recipe(
        id = id,
        name = name,
        categoryName = categoryName,
        estimatedMinutes = minutes,
        difficulty = difficulty,
        calories = calories,
        summary = summary,
        tipsRefs = tipsRefs,
    )

    private fun tip(id: String, title: String = id, summary: String = "摘要 $id"): Tip =
        Tip(id = id, title = title, summary = summary)

    @Test
    fun crumbIsCategoryThenDishName() {
        assertEquals("荤菜 › 宫保鸡丁", DetailContent.crumb(recipe()))
        assertEquals("宫保鸡丁", DetailContent.crumb(recipe(categoryName = "")))
    }

    @Test
    fun metaLineFollowsDesignOrderAndEstimateMarkers() {
        // 顺序同 03-detail：分类 · 时长 · 难度 · 卡路里（估算）；时长文案沿用 RecipeMeta（≥60 分钟拆小时）
        assertEquals(
            "荤菜 · 约 1 小时 30 分钟 · 难度 ★★★★ · 约 1790 大卡（估算）",
            DetailContent.metaLine(recipe()),
        )
        assertEquals(
            "荤菜 · 约 40 分钟 · 难度 ★★★★ · 约 1790 大卡（估算）",
            DetailContent.metaLine(recipe(minutes = 40)),
        )
        // 无时长 → 时长未知；无卡路里 → 省略卡路里段
        assertEquals(
            "素菜 · 时长未知 · 难度 ★★",
            DetailContent.metaLine(recipe(categoryName = "素菜", minutes = null, difficulty = 2, calories = 0)),
        )
    }

    @Test
    fun cleanInlineRemovesMarkdownAndCodeMarks() {
        assertEquals("先焯水再炒", DetailContent.cleanInline("先`焯水`再**炒**"))
        assertEquals("看宫保鸡丁", DetailContent.cleanInline("看[宫保鸡丁](../../x.md)"))
        assertEquals("标题", DetailContent.cleanInline("### 标题"))
        assertEquals("", DetailContent.summary(recipe(summary = "   ")))
    }

    @Test
    fun tipLineAndSummaryArePlainText() {
        val t = tip("learn/学习焯水", title = "焯水", summary = "焯水是做饭的一道工序。")
        assertEquals("小技巧：焯水 ›", DetailContent.tipLine(t))
        assertEquals("焯水是做饭的一道工序。", DetailContent.tipSummary(t))
        // 摘要为空时退回正文第一段，仍清洗为纯文本
        val noSummary = Tip(
            id = "x",
            title = "x",
            summary = "",
            blocks = listOf(com.yexingyu.howtocook.tv.data.TipBlock(type = "p", text = "**先**`热锅`")),
        )
        assertEquals("先热锅", DetailContent.tipSummary(noSummary))
    }

    @Test
    fun tonightAndFavoriteLabels() {
        assertEquals("加入今晚菜单", DetailContent.tonightLabel(false))
        assertTrue(DetailContent.tonightLabel(true).startsWith("✓"))
        assertEquals("收藏", DetailContent.favoriteLabel(false))
        assertEquals("已收藏", DetailContent.favoriteLabel(true))
    }

    @Test
    fun tipPickerPrefersRecipeRefsThenExistingTechniqueTips() {
        val tips = listOf(
            tip("厨房准备"),
            tip("learn/学习焯水"),
            tip("advanced/油温判断技巧"),
            tip("如何洗碗"),
        )
        // 有关联篇目 → 取关联的
        val linked = DetailTipPicker.pick(recipe(tipsRefs = listOf("learn/学习焯水")), tips)
        assertEquals("learn/学习焯水", linked?.id)
        // 关联 id 不在 tips.json 里 → 退回现有手法篇目
        val missing = DetailTipPicker.pick(recipe(tipsRefs = listOf("learn/不存在")), tips)
        assertNotNull(missing)
        assertTrue(missing!!.id.startsWith("learn/") || missing.id.startsWith("advanced/"))
        // 无关联 → 手法篇目池内确定性挑选（同一道菜稳定）
        val a = DetailTipPicker.pick(recipe(), tips)
        val b = DetailTipPicker.pick(recipe(), tips)
        assertEquals(a?.id, b?.id)
        assertTrue(a!!.id in listOf("learn/学习焯水", "advanced/油温判断技巧"))
        // tips 为空（外部数据包不带技巧）→ null（调用方隐藏该块）
        assertNull(DetailTipPicker.pick(recipe(), emptyList()))
    }

    @Test
    fun sourceInfoCoversRecipeCoverAndEstimate() {
        val withCover = recipe().copy(
            sourceUrl = "https://github.com/Anduin2017/HowToCook/blob/abc/dishes/meat_dish/宫保鸡丁/宫保鸡丁.md",
            sourceRepo = "Anduin2017/HowToCook",
            sourceAuthor = "HowToCook contributors",
            license = "Unlicense",
            licenseName = "The Unlicense（公有领域）",
            licenseUrl = "https://unlicense.org/",
            cover = CoverInfo(
                file = "covers/a.webp",
                fullFile = "covers/full/a.webp",
                images = listOf(
                    CoverImage(
                        author = "HowToCook contributors",
                        license = "Unlicense",
                        licenseUrl = "https://example.com/LICENSE",
                        sourcePageUrl = "https://github.com/Anduin2017/HowToCook/blob/abc/a.jpg",
                    ),
                ),
            ),
        )
        val sections = DetailSourceInfo.sections(withCover)
        assertEquals(listOf("菜谱", "封面", "估算与说明"), sections.map { it.title })

        val recipeRows = sections[0].rows.associate { it.label to it.value }
        assertEquals("HowToCook · Anduin2017/HowToCook", recipeRows["来源"])
        assertEquals("HowToCook contributors", recipeRows["作者"])
        assertEquals("The Unlicense（公有领域）", recipeRows["许可"])
        assertTrue(recipeRows["原文链接"]!!.startsWith("https://github.com/Anduin2017/HowToCook"))

        val coverRows = sections[1].rows.associate { it.label to it.value }
        assertEquals("HowToCook contributors", coverRows["作者"])
        assertEquals("Unlicense", coverRows["许可"])
        assertTrue(coverRows["来源页"]!!.startsWith("https://github.com/Anduin2017/HowToCook"))

        val notice = sections[2].rows.associate { it.label to it.value }
        assertTrue(notice["估算声明"]!!.contains("估算"))
        assertTrue(notice["免责说明"]!!.isNotBlank())
    }

    @Test
    fun sourceInfoHandlesWebUnknownCoverAndMissingCover() {
        val webCover = recipe().copy(
            cover = CoverInfo(
                images = listOf(CoverImage(author = "", license = "unknown (web)", sourcePageUrl = "https://example.com/page")),
            ),
        )
        val webRows = DetailSourceInfo.sections(webCover)[1].rows.associate { it.label to it.value }
        assertEquals("未署名", webRows["作者"])
        assertEquals("网络检索图片 · 许可未标注（仅作菜品示意图）", webRows["许可"])
        assertFalse(webRows.containsKey("许可全文"))

        val noCover = DetailSourceInfo.sections(recipe())[1].rows
        assertEquals(listOf(SourceRow("封面", "占位封面（无图片署名）")), noCover)
    }
}
