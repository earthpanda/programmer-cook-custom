package com.yexingyu.howtocook.tv.logic

import com.yexingyu.howtocook.tv.data.DirectoryAssetSource
import com.yexingyu.howtocook.tv.data.RecipeRepository
import com.yexingyu.howtocook.tv.data.RecipeRepositoryTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** 做饭模式数据单测：步骤展平保留 sectionTitle + 连续编号；计时器抽取与格式化。 */
class CookingStepsTest {

    private lateinit var repo: RecipeRepository

    @Before
    fun setUp() {
        repo = RecipeRepository(DirectoryAssetSource(RecipeRepositoryTest.assetsRoot()))
    }

    @Test
    fun flattenKeepsSectionTitlesAndContinuousNumbering() {
        val diSanXian = repo.allRecipes().first { it.name == "地三鲜" }
        val steps = CookingSteps.build(diSanXian)
        assertEquals(21, steps.size)
        assertEquals((1..21).toList(), steps.map { it.number })
        assertEquals("准备原料", steps[0].sectionTitle)
        assertEquals("初步煎炸", steps[7].sectionTitle)
        assertEquals("最终煎炸", steps[14].sectionTitle)

        assertTrue(steps[0].sectionStart)
        assertFalse(steps[1].sectionStart)
        assertTrue(steps[7].sectionStart)
        assertTrue(steps[14].sectionStart)
        assertEquals(3, steps.count { it.sectionStart })

        assertEquals(diSanXian.steps.flat[7].text.trim(), steps[7].text)
        assertTrue(steps.all { it.text.isNotBlank() })
    }

    @Test
    fun everyRecipeFlattensToSameSizeWithValidSectionStarts() {
        var sectioned = 0
        var total = 0
        for (recipe in repo.allRecipes()) {
            val steps = CookingSteps.build(recipe)
            assertEquals(recipe.name, recipe.steps.flat.size, steps.size)
            assertEquals(recipe.name, (1..steps.size).toList(), steps.map { it.number })
            val distinctTitles = steps.mapNotNull { it.sectionTitle }.distinct().size
            assertEquals(recipe.name, distinctTitles, steps.count { it.sectionStart })
            if (steps.any { it.sectionTitle != null }) sectioned++
            total += steps.size
        }
        assertEquals(66, sectioned)
        assertTrue(total > 3000)
    }

    @Test
    fun timersAreExtractedFromSteps() {
        val potato = repo.allRecipes().first { it.name == "拔丝土豆" }
        val steps = CookingSteps.build(potato)
        val step2 = steps[1]
        assertEquals(2, step2.number)
        val timers = CookingTimers.ofStep(step2)
        assertEquals(1, timers.size)
        assertEquals(300, timers[0].seconds)
        assertEquals(420, timers[0].secondsMax)
        assertEquals("炸", timers[0].action)
        assertTrue(CookingTimers.label(timers[0]).contains("5-7 分钟"))
        assertTrue(CookingTimers.detail(timers[0]).contains("05:00"))
        assertTrue(CookingTimers.detail(timers[0]).contains("07:00"))

        val all = CookingTimers.all(potato)
        assertTrue(all.any { it.stepIndex == 1 && it.timer.seconds == 300 })
        assertTrue(all.all { it.timer.seconds > 0 })

        // 红烧茄子第 9 步（0 基 8）有 3 个计时器
        val eggplant = repo.allRecipes().first { it.name == "红烧茄子" }
        val eggplantTimers = CookingTimers.all(eggplant)
        assertEquals(3, eggplantTimers.count { it.stepIndex == 8 })
        assertTrue(eggplantTimers.any { it.stepIndex == 8 && it.timerIndex == 2 })

        // 全量：307 道菜带计时器
        val withTimers = repo.allRecipes().count { CookingTimers.all(it).isNotEmpty() }
        assertEquals(307, withTimers)
    }

    @Test
    fun timerFormatting() {
        assertEquals("05:00", CookingTimers.format(300))
        assertEquals("10:00", CookingTimers.format(600))
        assertEquals("01:30", CookingTimers.format(90))
        assertEquals("00:59", CookingTimers.format(59))
        assertEquals("1:00:00", CookingTimers.format(3600))
        assertEquals("00:00", CookingTimers.format(-5))
        assertEquals("1 分钟", CookingTimers.label(com.yexingyu.howtocook.tv.data.StepTimer(raw = "1 分钟", seconds = 60)))
        assertEquals("中火 · 1 分钟", CookingTimers.label(com.yexingyu.howtocook.tv.data.StepTimer(raw = "1 分钟", seconds = 60, fire = "中火")))
    }

    @Test
    fun longStepsFlaggedAbove120Chars() {
        val shangzhi = repo.allRecipes().first { it.name == "商芝肉" }
        val steps = CookingSteps.build(shangzhi)
        assertTrue(steps.any { it.isLong })
        assertTrue(steps.filter { it.isLong }.all { it.chars > CookStep.LONG_STEP_CHARS })
        assertEquals(198, steps.maxOf { it.chars })
    }

    @Test
    fun stepFontTiersByLength() {
        // 43 / 36 / 28 设计 sp 三档（C5：主盒实测 5 行步骤压住计时面板）
        val short = CookStep(1, null, false, "短", emptyList(), 20)
        assertEquals(CookStep.FONT_LARGE_SP, short.fontSizeDesignSp, 0.001f)
        assertEquals(43f, short.fontSizeDesignSp, 0.001f)

        val medium = CookStep(2, null, false, "中", emptyList(), 45)
        assertEquals(36f, medium.fontSizeDesignSp, 0.001f)
        assertEquals(36f, CookStep(3, null, false, "中", emptyList(), 120).fontSizeDesignSp, 0.001f)

        val long = CookStep(4, null, false, "长", emptyList(), 121)
        assertEquals(28f, long.fontSizeDesignSp, 0.001f)

        val shangzhi = repo.allRecipes().first { it.name == "商芝肉" }
        val longSteps = CookingSteps.build(shangzhi).filter { it.isLong }
        assertTrue(longSteps.isNotEmpty())
        assertTrue(longSteps.all { it.fontSizeDesignSp == 28f })
        // 主盒实测的 5 行步骤（微波葱姜黑鳕鱼第 5 步附近）应落在 36sp 档
        val fish = repo.allRecipes().first { it.name == "微波葱姜黑鳕鱼" }
        val fishSteps = CookingSteps.build(fish)
        val midSteps = fishSteps.filter { it.chars in 45..120 }
        assertTrue(midSteps.isNotEmpty())
        assertTrue(midSteps.all { it.fontSizeDesignSp == 36f })
    }

    @Test
    fun summaryTruncatesToMaxChars() {
        assertEquals("短步骤", CookingSteps.summary("短步骤"))
        assertEquals("一二三四五六七八九十…", CookingSteps.summary("一二三四五六七八九十甲乙丙丁", 10))
        assertEquals("", CookingSteps.summary("   "))
        // v0.3.0：摘要先过 stripMarkdown —— 兜底旧外部数据包，上一步 / 下一步预览不再出现原始 markdown
        // （W5 冒烟在 0.2.9 的 continue 页见过 `[米饭](.…`：内置数据已清洗，这里再做一层防御）
        assertEquals("米饭 一碗", CookingSteps.summary("[米饭](../../staple/米饭/米饭.md) 一碗", 20))
        assertEquals("米饭 一碗", CookingSteps.summary("**米饭** 一碗", 20))
        assertEquals("另起锅炒糖色，注意：…", CookingSteps.summary("另起锅炒[糖色](./x.md)，注意：**在此菜谱中**", 10))
        assertFalse(CookingSteps.summary("[温泉蛋](../../breakfast/温泉蛋/温泉蛋.md)", 12).contains("]("))
    }

    // ------------------------------------------------------------ WP4.2 分段编号展示规范

    @Test
    fun sectionNumberAndStepCopyFollowSegmentDisplayRules() {
        // 例 1：日式肥牛丼饭 14 步 / 3 阶段（食材准备 1–5、烧煮过程 6–12、冷藏后加热 13–14）
        val beef = CookingSteps.build(repo.allRecipes().first { it.name == "日式肥牛丼饭" })
        assertEquals(14, beef.size)
        val s11 = beef[10]
        assertEquals(11, s11.number)
        assertEquals(2, s11.sectionNumber)
        assertEquals("烧煮过程", s11.sectionTitle)
        assertEquals(7, s11.sectionTotal)
        assertEquals(6, s11.sectionPosition)
        assertEquals("阶段 2 · 第 11 步 / 共 14 步", StepCopy.stepTag(s11, beef.size))
        assertEquals("烧煮过程", StepCopy.sectionLine(s11))
        assertEquals("本段 6/7", StepCopy.sectionProgress(s11))
        assertEquals("阶段 2 · 烧煮过程", StepCopy.sectionHeading(1, 3, s11.sectionTitle))
        assertEquals("阶段 1 · 第 1 步 / 共 14 步", StepCopy.stepTag(beef[0], beef.size))
        assertEquals("阶段 3 · 第 13 步 / 共 14 步", StepCopy.stepTag(beef[12], beef.size))

        // 例 2：地三鲜 21 步 / 3 阶段，每段 7 步（第 8 步 = 第 2 阶段首步）
        val diSanXian = CookingSteps.build(repo.allRecipes().first { it.name == "地三鲜" })
        val s8 = diSanXian[7]
        assertEquals(8, s8.number)
        assertEquals(2, s8.sectionNumber)
        assertEquals(1, s8.sectionPosition)
        assertEquals(7, s8.sectionTotal)
        assertTrue(s8.sectionStart)
        assertEquals("阶段 2 · 第 8 步 / 共 21 步", StepCopy.stepTag(s8, diSanXian.size))

        // 例 3：虎皮肘子 31 步 / 6 阶段（第 4 段「炒糖色」只有 1 步，不省略阶段号）
        val elbow = CookingSteps.build(repo.allRecipes().first { it.name == "虎皮肘子" })
        val s17 = elbow[16]
        assertEquals(17, s17.number)
        assertEquals(4, s17.sectionNumber)
        assertEquals(1, s17.sectionTotal)
        assertEquals(1, s17.sectionPosition)
        assertEquals("炒糖色", s17.sectionTitle)
        assertEquals("阶段 4 · 第 17 步 / 共 31 步", StepCopy.stepTag(s17, elbow.size))

        // 例 4：戚风蛋糕 37 步 / 7 阶段（第 6 阶段首步 = 全局第 29 步；长阶段标题不塞进顶栏）
        val chiffon = CookingSteps.build(repo.allRecipes().first { it.name == "戚风蛋糕" })
        assertEquals(37, chiffon.size)
        val s29 = chiffon[28]
        assertEquals(29, s29.number)
        assertEquals(6, s29.sectionNumber)
        assertEquals("阶段 6 · 第 29 步 / 共 37 步", StepCopy.stepTag(s29, chiffon.size))
        assertEquals("空气炸锅特别操作指南（以 6 寸为例）", StepCopy.sectionLine(s29))

        // 例 5：广式萝卜牛腩 9 步 / 1 个带标题阶段 → 不写「阶段 1」，顶栏只有 第 3 步 / 共 9 步，第二行显示标题
        val brisket = CookingSteps.build(repo.allRecipes().first { it.name == "广式萝卜牛腩" })
        val s3 = brisket[2]
        assertEquals(3, s3.number)
        assertEquals(null, s3.sectionNumber)
        assertEquals("开始制作", s3.sectionTitle)
        assertEquals("第 3 步 / 共 9 步", StepCopy.stepTag(s3, brisket.size))
        assertEquals("开始制作", StepCopy.sectionLine(s3))
        assertEquals("开始制作", StepCopy.sectionHeading(0, 1, "开始制作"))
        // R-9 恢复进度 toast：全局步数 + 可选阶段号
        assertEquals("已恢复上次进度：第 3 / 9 步", StepCopy.resumeToast(s3, brisket.size))
        assertEquals("已恢复上次进度：第 11 / 14 步 · 阶段 2", StepCopy.resumeToast(s11, 14))
        // 无阶段菜谱：第二行 / 详情标题行均为 null，不出现空分隔符
        val potato = CookingSteps.build(repo.allRecipes().first { it.name == "拔丝土豆" })
        assertEquals(null, StepCopy.sectionLine(potato[0]))
        assertEquals(null, StepCopy.sectionHeading(0, 1, null))
        assertEquals(null, StepCopy.sectionHeading(0, 1, "  "))
        assertEquals("第 1 步 / 共 ${potato.size} 步", StepCopy.stepTag(potato[0], potato.size))
    }

    @Test
    fun stepTagFormatHoldsForAll374Recipes() {
        val numbered = Regex("^阶段 \\d+ · 第 \\d+ 步 / 共 \\d+ 步$")
        val plain = Regex("^第 \\d+ 步 / 共 \\d+ 步$")
        val ordinal = Regex("^\\s*\\d+\\s*[.、)）]")
        var multiTitle = 0
        var singleTitled = 0
        var noTitle = 0
        for (recipe in repo.allRecipes()) {
            val steps = CookingSteps.build(recipe)
            val sections = recipe.steps.sections
            val multi = sections.size > 1
            val titled = steps.mapNotNull { it.sectionTitle }.distinct()
            // R-1 全局连续编号，段内不重启
            assertEquals(recipe.name, (1..steps.size).toList(), steps.map { it.number })
            for (step in steps) {
                val tag = StepCopy.stepTag(step, steps.size)
                if (multi && step.sectionTitle != null) {
                    assertTrue("${recipe.name} #${step.number} 顶栏格式：$tag", numbered.matches(tag))
                    assertEquals("阶段 ${step.sectionNumber} · 第 ${step.number} 步 / 共 ${steps.size} 步", tag)
                    assertTrue("${recipe.name} #${step.number} 缺段内进度", step.sectionTotal > 0 && step.sectionPosition in 1..step.sectionTotal)
                    assertEquals("阶段 ${step.sectionNumber} · ${step.sectionTitle}", StepCopy.sectionHeading(step.sectionNumber!! - 1, sections.size, step.sectionTitle))
                } else {
                    assertTrue("${recipe.name} #${step.number} 顶栏格式：$tag", plain.matches(tag))
                    assertEquals(null, step.sectionNumber)
                    assertFalse("${recipe.name} 不应出现「阶段」：$tag", tag.contains("阶段"))
                    // 无标题步骤 / 单阶段篇：详情页阶段标题行不写「阶段 N」
                    if (step.sectionTitle != null) {
                        assertEquals(step.sectionTitle, StepCopy.sectionHeading(0, 1, step.sectionTitle))
                    }
                }
            }
            if (multi) multiTitle++ else if (titled.isNotEmpty()) singleTitled++ else noTitle++
            // R-3 清洗后的段标题不含行首序号
            for (title in titled) assertFalse("${recipe.name} 段标题自带序号：$title", ordinal.containsMatchIn(title))
        }
        assertEquals("多阶段菜谱应为 60 篇", 60, multiTitle)
        assertEquals("只有 1 个带标题阶段的菜谱应为 6 篇", 6, singleTitled)
        assertEquals("无阶段标题应为 308 篇", 308, noTitle)
    }
}
