package com.yexingyu.howtocook.tv.logic

import com.yexingyu.howtocook.tv.data.DirectoryAssetSource
import com.yexingyu.howtocook.tv.data.RecipeRepository
import com.yexingyu.howtocook.tv.data.RecipeRepositoryTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 步骤关键词高亮（时间 / 火候）单测。 */
class StepHighlighterTest {

    @Test
    fun highlightsTimeAndFireWords() {
        val spans = StepHighlighter.spans("转中火，等待大约 10 分钟")
        assertEquals(listOf("中火", "10 分钟"), spans.filter { it.highlight }.map { it.text })
        assertEquals("转中火，等待大约 10 分钟", spans.joinToString("") { it.text })
    }

    @Test
    fun highlightsRangesSecondsHoursAndChineseNumerals() {
        assertEquals(listOf("5-7 分钟"), StepHighlighter.keywords("煎炸 5-7 分钟 ，直至金黄"))
        assertEquals(listOf("30 秒"), StepHighlighter.keywords("翻炒 30 秒后出锅"))
        assertEquals(listOf("1 小时"), StepHighlighter.keywords("腌制 1 小时"))
        assertEquals(listOf("大火收汁"), StepHighlighter.keywords("最后用大火收汁"))
        assertEquals(listOf("中小火"), StepHighlighter.keywords("中小火慢炖"))
        assertEquals(listOf("两分钟"), StepHighlighter.keywords("静置两分钟"))
        assertEquals(listOf("转大火"), StepHighlighter.keywords("最后转大火"))
    }

    @Test
    fun plainTextStaysSingleSpan() {
        val spans = StepHighlighter.spans("土豆去皮，切均匀的小块")
        assertEquals(1, spans.size)
        assertFalse(spans[0].highlight)
        assertTrue(StepHighlighter.spans("").isEmpty())
    }

    @Test
    fun markdownEmphasisIsStrippedAndMarked() {
        // 主盒实测案例：*不透明且容易散开*（单星号强调）
        val fish = "封好密封袋，放入微波炉中，中火（800 瓦）微波至*不透明且容易散开*时（约 3.5-5 分钟），从袋中取出鱼片。"
        val spans = StepHighlighter.spans(fish)
        val plain = spans.joinToString("") { it.text }
        assertEquals(StepHighlighter.stripMarkdown(fish), plain)
        assertFalse("星号应被去掉", plain.contains("*"))
        assertTrue(plain.contains("微波至不透明且容易散开时"))
        val emphasis = spans.filter { it.emphasis }
        assertEquals(listOf("不透明且容易散开"), emphasis.map { it.text })
        // 强调段里的关键词仍被标出来
        assertTrue(spans.any { it.highlight && it.text == "中火" && !it.emphasis })
        assertTrue(spans.any { it.highlight && it.emphasis && it.text == "3.5-5 分钟" } ||
            spans.any { it.highlight && it.text == "3.5-5 分钟" })

        // 双星号 **加粗**
        val bold = StepHighlighter.spans("菜心洗净，**去除根部**后切段")
        assertEquals("菜心洗净，去除根部后切段", bold.joinToString("") { it.text })
        assertEquals(listOf("去除根部"), bold.filter { it.emphasis }.map { it.text })
        // 强调里套关键词：**10 分钟**
        val boldKeyword = StepHighlighter.spans("开**中火**蒸**10 分钟**")
        assertEquals("开中火蒸10 分钟", boldKeyword.joinToString("") { it.text })
        assertTrue(boldKeyword.any { it.emphasis && it.highlight && it.text == "10 分钟" })
        assertEquals(listOf("中火", "10 分钟"), boldKeyword.filter { it.highlight }.map { it.text })

        // 乘法星号保留（星号后有空白 / 无成对强调）
        assertEquals("加入（份数 * 5）g 的油", StepHighlighter.stripMarkdown("加入（份数 * 5）g 的油"))
        assertEquals("切成 1cm * 1cm 状", StepHighlighter.stripMarkdown("切成 1cm * 1cm 状"))
        assertEquals("加入（份数 * 5）g 的油", StepHighlighter.spans("加入（份数 * 5）g 的油").joinToString("") { it.text })
    }

    @Test
    fun markdownLinksAndImagesRenderAsPlainText() {
        // 0.2.4 主盒复验：备料清单里出现 [温泉蛋](./../breakfast/温泉蛋/温泉蛋.md) 原文
        assertEquals("温泉蛋", StepHighlighter.stripMarkdown("[温泉蛋](../../breakfast/温泉蛋/温泉蛋.md)"))
        assertEquals("温泉蛋", StepHighlighter.stripMarkdown("[温泉蛋](./../breakfast/温泉蛋/温泉蛋.md)"))
        assertEquals("煎蛋或太阳蛋", StepHighlighter.stripMarkdown("煎蛋或[太阳蛋](../../breakfast/太阳蛋.md)"))
        assertEquals("蔗糖糖浆（可选）", StepHighlighter.stripMarkdown("[蔗糖糖浆](../../condiment/蔗糖糖浆/蔗糖糖浆.md)（可选）"))
        assertEquals("参考: b站视频", StepHighlighter.stripMarkdown("参考: [b站视频](https://www.bilibili.com/video/BV1oF411F7wD?spm_id_from=333.337)"))
        assertEquals("焯水", StepHighlighter.stripMarkdown("[焯水](x.md)"))

        // 图片 markdown：说明已在前文 → 只去掉图片；整行图片 → 用说明代替；说明为空 → 去掉
        assertEquals("泡发好的海参", StepHighlighter.stripMarkdown("泡发好的海参![海参](./海参.jpeg)"))
        assertEquals("鲜面条（扯面尤佳）", StepHighlighter.stripMarkdown("鲜面条（扯面尤佳）![扯面](./chemian.png)"))
        assertEquals("虎皮青椒", StepHighlighter.stripMarkdown("![虎皮青椒](./虎皮青椒.jpg)"))
        assertEquals("上汤娃娃菜", StepHighlighter.stripMarkdown("![上汤娃娃菜](./上汤娃娃菜.png)"))
        assertEquals("", StepHighlighter.stripMarkdown("![](./x.png)"))

        // 纯文本 / 非 markdown 方括号不受影响
        assertEquals("【提示】正常文本（括号）", StepHighlighter.stripMarkdown("【提示】正常文本（括号）"))
        assertEquals("[未闭合 文本", StepHighlighter.stripMarkdown("[未闭合 文本"))

        // 链接 + 强调 + 关键词：spans 拼接 == stripMarkdown，链接文字里的关键词仍被高亮
        val step = "另起锅炒[糖色](./../../condiment/简易版炒糖色.md)，注意：**在此菜谱中，请采用其中提到的操作 2**，中火炒 10 分钟"
        val spans = StepHighlighter.spans(step)
        val plain = spans.joinToString("") { it.text }
        assertEquals(StepHighlighter.stripMarkdown(step), plain)
        assertFalse("不应残留链接语法", plain.contains("]("))
        assertFalse("不应残留星号", plain.contains("*"))
        assertTrue(plain.contains("另起锅炒糖色，注意：在此菜谱中"))
        assertTrue(spans.any { it.highlight && it.text == "中火" })
        assertTrue(spans.any { it.highlight && it.text == "10 分钟" })

        // 无强调 / 无关键词的纯链接文本同样清洗（StepSpans 走 spans 路径）
        assertEquals("温泉蛋", StepHighlighter.spans("[温泉蛋](../../breakfast/温泉蛋/温泉蛋.md)").joinToString("") { it.text })
        assertEquals("一锅出", StepHighlighter.spans("一锅出").joinToString("") { it.text })
    }

    @Test
    fun noMarkdownLinkOrImageSyntaxLeftInAnyRecipeText() {
        val repo = RecipeRepository(DirectoryAssetSource(RecipeRepositoryTest.assetsRoot()))
        var rawWithLinks = 0
        for (recipe in repo.allRecipes()) {
            val texts = ArrayList<String>()
            recipe.ingredients.forEach { group -> texts += group.items }
            texts += recipe.tools
            texts += recipe.calculation.rawLines
            recipe.steps.flat.forEach { texts += it.text }
            texts += recipe.additional.items
            for (raw in texts) {
                if (raw.contains("](")) rawWithLinks++
                val cleaned = StepHighlighter.stripMarkdown(raw)
                assertFalse("${recipe.name} 仍残留 markdown 链接/图片：$cleaned", cleaned.contains("]("))
                assertFalse("${recipe.name} 仍残留图片 / 链接语法：$cleaned", cleaned.contains("!["))
            }
            for (step in recipe.steps.flat) {
                val plain = StepHighlighter.spans(step.text.trim()).joinToString("") { it.text }
                assertFalse("${recipe.name} 步骤仍残留链接语法：$plain", plain.contains("]("))
            }
        }
        // v0.3.0（W2 清洗合入）：数据层已无 markdown 链接 / 图片语法（清洗在数据侧完成，渲染层 stripMarkdown 仍作兜底）
        assertEquals("清洗后的数据不应再有 markdown 链接 / 图片语法", 0, rawWithLinks)

        // 主盒实测案例（清洗后）：日式肥牛丼饭「副食材」第一条已从 [温泉蛋](…) 清为纯文本
        val beef = repo.allRecipes().first { it.name == "日式肥牛丼饭" }
        val eggItem = beef.ingredients.flatMap { it.items }.first { it.contains("温泉蛋") }
        assertEquals("温泉蛋", eggItem)
        assertFalse("数据层应已清洗（不再含链接语法）", eggItem.contains("]("))
        assertEquals("温泉蛋", StepHighlighter.stripMarkdown(eggItem))
        // 含图片 markdown 的原料同样已清洗：泡发好的海参![海参](./海参.jpeg) → 泡发好的海参
        val seaCucumber = repo.allRecipes().first { it.name == "葱烧海参" }
        val item = seaCucumber.ingredients.flatMap { it.items }.first { it.contains("海参") }
        assertEquals("泡发好的海参", item)
        assertEquals("泡发好的海参", StepHighlighter.stripMarkdown(item))
    }

    @Test
    fun spansAlwaysRebuildOriginalTextAcrossAllRecipes() {
        val repo = RecipeRepository(DirectoryAssetSource(RecipeRepositoryTest.assetsRoot()))
        var checked = 0
        var withKeyword = 0
        var withEmphasis = 0
        for (recipe in repo.allRecipes()) {
            for (step in recipe.steps.flat) {
                val text = step.text.trim()
                val spans = StepHighlighter.spans(text)
                val plain = spans.joinToString("") { it.text }
                // 拼接结果 == 去掉 markdown 强调标记后的原文（星号强调被去掉，乘法 * 保留）
                assertEquals("${recipe.name} 第${step.index + 1}步", StepHighlighter.stripMarkdown(text), plain)
                if (spans.any { it.highlight }) withKeyword++
                if (spans.any { it.emphasis }) withEmphasis++
                checked++
            }
        }
        assertTrue("应覆盖全部步骤", checked > 3000)
        // 实测 3548 步里 1134 步含可识别的时间 / 火候关键词（约 32%）
        assertTrue("应覆盖足够多的步骤关键词", withKeyword > checked / 4)
        // v0.3.0：清洗后数据是纯文本（无 ** / * 强调标记）→ 数据里 emphasis 跨度为 0；
        // 渲染层对旧外部包的 markdown 强调兜底仍由 markdownEmphasisIsStrippedAndMarked（合成样本）覆盖
        assertEquals("清洗后的数据不应再有 markdown 强调步骤", 0, withEmphasis)
    }
}
