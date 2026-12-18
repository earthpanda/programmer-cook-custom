package com.yexingyu.howtocook.tv.ui

import com.yexingyu.howtocook.tv.data.DirectoryAssetSource
import com.yexingyu.howtocook.tv.data.Recipe
import com.yexingyu.howtocook.tv.data.RecipeRepository
import com.yexingyu.howtocook.tv.data.RecipeRepositoryTest
import com.yexingyu.howtocook.tv.data.Tip
import com.yexingyu.howtocook.tv.data.TipBlock
import com.yexingyu.howtocook.tv.logic.RecipeFilter
import com.yexingyu.howtocook.tv.logic.TableComboPicker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 0.4.0（B1）首页纯函数单测（无 Android 依赖）：
 * 顶栏时间问候、一桌菜 / 今晚菜单文案、时长格式、今晚菜单菜位标签、6 个场景卡、今日小技巧摘要，
 * 以及 TipActivity 正文清洗 [TipFormatter]（19 篇内置 tips 全部无 Markdown 残留：`**` / 反引号 / 链接 / 表格竖线）。
 */
class HomeContentTest {

    @Test
    fun greetingFollowsLocalHour() {
        assertEquals("早饭时间", HomeContent.greeting(5))
        assertEquals("早饭时间", HomeContent.greeting(9))
        assertEquals("午饭时间", HomeContent.greeting(10))
        assertEquals("午饭时间", HomeContent.greeting(13))
        assertEquals("晚饭时间", HomeContent.greeting(14))
        assertEquals("晚饭时间", HomeContent.greeting(20))
        assertEquals("夜宵时间", HomeContent.greeting(21))
        assertEquals("夜宵时间", HomeContent.greeting(4))
        assertEquals("夜宵时间", HomeContent.greeting(0))
        assertEquals("18:30 · 晚饭时间", HomeContent.clockLine(18, 30))
        assertEquals("07:05 · 早饭时间", HomeContent.clockLine(7, 5))
    }

    @Test
    fun tableCardCopySwitchesWithTonightMenu() {
        assertEquals("一桌菜", HomeContent.tableTitle(0))
        assertEquals("今晚搭配", HomeContent.tableSubtitle(0))
        assertEquals("今晚菜单", HomeContent.tableTitle(2))
        assertEquals("我选的菜", HomeContent.tableSubtitle(2))
        assertEquals("1 荤 · 1 素 · 1 汤，今晚不用再纠结", HomeContent.tableFoot(listOf("汤", "荤", "素")))
        assertEquals("2 荤 · 1 汤，今晚不用再纠结", HomeContent.tableFoot(listOf("荤", "荤", "汤")))
        assertEquals(HomeContent.TABLE_EMPTY_TEXT, HomeContent.tableFoot(emptyList()))
    }

    @Test
    fun tonightMenuOverflowShowsRemainingCount() {
        assertEquals("今晚就吃这几道", HomeContent.tonightFoot(1))
        assertEquals("今晚就吃这几道", HomeContent.tonightFoot(3))
        assertEquals("还有 1 道", HomeContent.tonightFoot(4))
        assertEquals("还有 3 道", HomeContent.tonightFoot(6))
        assertEquals(3, HomeContent.TONIGHT_MENU_VISIBLE)
        assertEquals(3, HomeContent.TONIGHT_MENU_VISIBLE)
    }

    @Test
    fun tableItemSubAndDuration() {
        assertEquals("荤 · 40 分钟", HomeContent.tableItemSub("荤", 40))
        assertEquals("汤 · 时长未知", HomeContent.tableItemSub("汤", null))
        assertEquals("1 小时 30 分钟", HomeContent.shortDuration(90))
        assertEquals("2 小时", HomeContent.shortDuration(120))
        assertEquals("时长未知", HomeContent.shortDuration(0))
    }

    @Test
    fun tonightDishesLabelCourses() {
        val dishes = HomeContent.tonightDishes(
            listOf(
                Recipe(id = "a", name = "可乐鸡翅", category = "meat_dish", categoryName = "荤菜"),
                Recipe(id = "b", name = "炒青菜", category = "vegetable_dish", categoryName = "素菜"),
                Recipe(id = "c", name = "西红柿鸡蛋汤", category = "soup", categoryName = "汤羹"),
                Recipe(id = "d", name = "米饭", category = "staple", categoryName = "主食"),
            ),
        )
        assertEquals(listOf("荤", "素", "汤", "主食"), dishes.map { it.label })
    }

    @Test
    fun scenesMatchDesignOrderAndTargets() {
        val scenes = HomeContent.scenes()
        assertEquals(6, scenes.size)
        assertEquals(listOf("30 分钟内", "新手友好", "空气炸锅", "早餐", "汤与粥", "一桌菜"), scenes.map { it.title })
        assertEquals(RecipeFilter.WITHIN_30, scenes[0].filter)
        assertEquals(RecipeFilter.BEGINNER, scenes[1].filter)
        assertEquals(RecipeFilter.AIR_FRYER, scenes[2].filter)
        assertEquals("breakfast", scenes[3].categoryKey)
        assertEquals("soup", scenes[4].categoryKey)
        assertTrue(scenes[5].opensTableDialog)
        assertTrue("只有「一桌菜」开弹层", scenes.take(5).none { it.opensTableDialog })
        assertTrue("其余 5 个场景都有明确落点", scenes.take(5).all { it.filter != null || it.categoryKey != null })
    }

    @Test
    fun tipKickerAndSummaryCleaning() {
        assertEquals("今日小技巧 · 2 分钟", HomeContent.tipKicker(0))
        assertEquals("今日小技巧 · 9 分钟", HomeContent.tipKicker(9))
        val tip = Tip(id = "x", title = "热锅凉油", summary = "先把锅烧热，**再放油**，见 [说明](a.md)。")
        val summary = HomeContent.tipSummary(tip)
        assertFalse(summary.contains("**"))
        assertFalse(summary.contains("]("))
        assertTrue(summary.startsWith("先把锅烧热"))
    }

    @Test
    fun tipFormatterCleansMarkdownFromAllBuiltInTips() {
        val repo = RecipeRepository(DirectoryAssetSource(RecipeRepositoryTest.assetsRoot()))
        val tips = repo.tips()
        assertTrue("内置 tips 应有 19 篇，实际=${tips.size}", tips.size >= 19)
        val entityRegex = Regex("&[a-zA-Z][a-zA-Z0-9]{1,31};|&#[0-9]{1,7};|&#[xX][0-9a-fA-F]{1,6};")
        for (tip in tips) {
            val lines = TipFormatter.lines(tip)
            assertTrue("${tip.id} 清洗后不应为空", lines.isNotEmpty())
            for (line in lines) {
                assertFalse("${tip.id} 不应残留 ** 强调：${line.text.take(60)}", line.text.contains("**"))
                assertFalse("${tip.id} 不应残留反引号：${line.text.take(60)}", line.text.contains("`"))
                assertFalse("${tip.id} 不应残留 markdown 链接：${line.text.take(60)}", line.text.contains("]("))
                assertFalse("${tip.id} 表格行不应残留竖线：${line.text.take(60)}", line.text.contains("|"))
                assertFalse("${tip.id} 表格分隔行不应残留：${line.text.take(60)}", line.text.startsWith(":"))
                assertFalse("${tip.id} 不应残留 HTML 实体：${line.text.take(80)}", entityRegex.containsMatchIn(line.text))
                assertFalse("${tip.id} 不应残留引用块前缀：${line.text.take(60)}", line.text.trimStart().startsWith(">"))
                assertFalse("${tip.id} 不应残留提示标记 [!Note]：${line.text.take(60)}", line.text.contains("[!"))
                assertFalse("${tip.id} 不应残留脚注引用 [^1]：${line.text.take(60)}", line.text.contains("[^"))
            }
            // 首页「今日小技巧」卡摘要与 TipActivity 正文同一条清洗路径：同样 0 个实体残留
            val summary = HomeContent.tipSummary(tip)
            assertTrue("${tip.id} 摘要不应为空", summary.isNotBlank())
            assertFalse("${tip.id} 摘要不应残留 HTML 实体：${summary.take(80)}", entityRegex.containsMatchIn(summary))
            assertFalse("${tip.id} 摘要不应残留 markdown 链接", summary.contains("]("))
            assertFalse("${tip.id} 摘要不应残留 ** 强调", summary.contains("**"))
        }
    }

    /**
     * 0.4.0 修复：`tips.json` 原文带 HTML 实体（本次为 14 处 `&deg;`，如「油温在 120&deg;C-140&deg;C 之间」），
     * 首页小技巧卡与 TipActivity 正文都要解码成 `°`，且不误伤合法的裸 `&` / 未知实体。
     */
    @Test
    fun htmlEntitiesAreDecodedInTipsAndInlineText() {
        // 操作者反馈的原始用例
        assertEquals("油温在 120°C-140°C 之间", TipFormatter.cleanInline("油温在 120&deg;C-140&deg;C 之间"))
        val degTip = Tip(
            id = "advanced/油温判断技巧",
            title = "油温判断技巧",
            summary = "油温在 120&deg;C-140&deg;C 之间：适合软炸、滑炒",
        )
        assertEquals("油温在 120°C-140°C 之间：适合软炸、滑炒", HomeContent.tipSummary(degTip))

        // 常见命名实体
        assertEquals("A & B < C > D \"q\" 'a' 空格 保留", TipFormatter.cleanInline("A &amp; B &lt; C &gt; D &quot;q&quot; &#39;a&#39; 空格&nbsp;保留"))
        assertEquals("° · … — – ± × ÷ ©", TipFormatter.cleanInline("&deg; &middot; &hellip; &mdash; &ndash; &plusmn; &times; &divide; &copy;"))
        // 数字实体（十进制 / 十六进制）
        assertEquals("温度 99°C", TipFormatter.cleanInline("&#x6E29;度 99&#176;C"))
        // 合法的裸 `&` 不误伤 / 未知实体原样保留 / 只解一趟（不二次解码）
        assertEquals("A & B 合法 & 不误伤", TipFormatter.cleanInline("A & B 合法 & 不误伤"))
        assertEquals("未知 &foo; 保留", TipFormatter.cleanInline("未知 &foo; 保留"))
        assertEquals("5/9 *(F - 32)", TipFormatter.cleanInline("5/9 *(F - 32)"))
        assertEquals("&lt; 不二次解码", TipFormatter.cleanInline("&amp;lt; 不二次解码"))
        // 非法码点原样保留，不崩
        assertEquals("&#0; &#xD800;", TipFormatter.cleanInline("&#0; &#xD800;"))

        // 真实数据：内置 19 篇里含 &deg; 的「油温判断技巧」摘要与正文都解成 °
        val repo = RecipeRepository(DirectoryAssetSource(RecipeRepositoryTest.assetsRoot()))
        val hot = repo.tips().first { it.id.startsWith("advanced/油温判断技巧") }
        val summary = HomeContent.tipSummary(hot)
        assertTrue("真实摘要应含 120°C-140°C，实际=${summary.take(40)}", summary.contains("120°C-140°C"))
        val body = TipFormatter.plainText(hot)
        assertTrue("正文应含 120°C-140°C", body.contains("120°C-140°C"))
        assertFalse("摘要不应残留 &deg;", summary.contains("&deg;"))
        assertFalse("正文不应残留 &deg;", body.contains("&deg;"))
        // 引用块 `> ...` 与 GitHub 提示标记清洗（正文不出现原始 `>` / `[!Warning]`）
        assertFalse("正文不应残留 [!Warning] / [!Note]", body.contains("[!") || body.contains("&nbsp;"))
        // 脚注定义 `^1:` 与引用 `[^1]` 清洗
        assertFalse("正文不应残留脚注引用 [^", body.contains("[^"))
    }

    @Test
    fun tipFormatterTableAndBlocks() {
        val tip = Tip(
            id = "t",
            title = "标题",
            blocks = listOf(
                TipBlock(type = "h2", text = "选购油", level = 2),
                TipBlock(type = "p", text = "先看 **表格** 和 `说明`，见 [原文](x.md)。"),
                TipBlock(type = "ul", items = listOf("芥花油", "`花生油`")),
                TipBlock(type = "ol", items = listOf("第一步", "第二步")),
                TipBlock(
                    type = "table",
                    text = "| 油品 | 饱和 |\n| :---: | :---: |\n| 芥花油 | 7% |\n| 椰子油 | 91% |",
                    rows = 4,
                ),
                TipBlock(type = "img", alt = "配图"),
                TipBlock(type = "code", text = "大葱，生姜"),
            ),
        )
        val lines = TipFormatter.lines(tip)
        assertEquals(TipLineStyle.HEADING, lines[0].style)
        assertEquals("选购油", lines[0].text)
        assertEquals("先看 表格 和 说明，见 原文。", lines.first { it.style == TipLineStyle.BODY }.text)
        assertEquals(
            listOf("· 芥花油", "· 花生油"),
            lines.filter { it.style == TipLineStyle.BULLET }.take(2).map { it.text },
        )
        assertEquals(
            listOf("1. 第一步", "2. 第二步"),
            lines.filter { it.style == TipLineStyle.BULLET }.drop(2).map { it.text },
        )
        assertEquals(
            listOf("油品 · 饱和", "芥花油 · 7%", "椰子油 · 91%"),
            lines.filter { it.style == TipLineStyle.TABLE }.map { it.text },
        )
        assertEquals("大葱，生姜", lines.last().text)
        assertEquals(TipLineStyle.CODE, lines.last().style)
        assertTrue("img 块不渲染", lines.none { it.text.contains("配图") })
    }

    @Test
    fun tableComboWorksWithHomeDishes() {
        val repo = RecipeRepository(DirectoryAssetSource(RecipeRepositoryTest.assetsRoot()))
        val hero = repo.allRecipes().first()
        val combo = TableComboPicker.pick(repo.allRecipes(), excludeUid = hero.uid)
        assertEquals(TableComboPicker.TABLE_SIZE, combo.size)
        assertFalse("一桌菜排除当前 Hero", combo.uids.contains(hero.uid))
        combo.dishes.forEach { dish ->
            val sub = HomeContent.tableItemSub(dish.label, dish.recipe.estimatedMinutes)
            assertTrue("$sub 应以「${dish.label} · 」开头", sub.startsWith("${dish.label} · "))
        }
    }
}
