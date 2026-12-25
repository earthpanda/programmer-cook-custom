package com.yexingyu.howtocook.tv.logic

import com.yexingyu.howtocook.tv.data.DirectoryAssetSource
import com.yexingyu.howtocook.tv.data.RecipeRepository
import com.yexingyu.howtocook.tv.data.RecipeRepositoryTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 0.5.0 整改①（删除整套逐步引导模式）后保留的详情页步骤展示规则单测：
 * - `StepCopy.sectionHeading`：多阶段 → `阶段 S · 标题`；单阶段 → 只显示标题；无标题 → null（详情页不留空行）；
 * - 全量 374 道：详情页展示的 `steps.flat` 非空、全局编号连续、阶段标题行都能取到规范文案（不截断不折叠）。
 */
class StepCopyTest {

    private val repo = RecipeRepository(DirectoryAssetSource(RecipeRepositoryTest.assetsRoot()))

    private fun recipeByName(name: String) = repo.allRecipes().first { it.name == name }

    @Test
    fun sectionHeadingFollowsDetailDisplayRules() {
        // 多阶段：阶段号 + 标题（R-5）
        assertEquals("阶段 2 · 烧煮过程", StepCopy.sectionHeading(1, 3, "烧煮过程"))
        assertEquals("阶段 1 · 准备食材", StepCopy.sectionHeading(0, 2, " 准备食材 "))
        // 单阶段：只显示标题，不写「阶段 1」
        assertEquals("开始制作", StepCopy.sectionHeading(0, 1, "开始制作"))
        // 无标题 / 空白 / null → null（详情页不留空行）
        assertNull(StepCopy.sectionHeading(0, 3, null))
        assertNull(StepCopy.sectionHeading(0, 3, "   "))
        assertNull(StepCopy.sectionHeading(2, 4, ""))
    }

    @Test
    fun multiSectionRecipeHeadingsUseStageNumber() {
        // 日式肥牛丼饭：多阶段菜谱
        val beef = recipeByName("日式肥牛丼饭")
        val sectionCount = beef.steps.sections.size.takeIf { it > 0 }
            ?: beef.steps.flat.map { it.sectionIndex }.distinct().size
        assertTrue("日式肥牛丼饭应为多阶段", sectionCount > 1)
        val titled = beef.steps.flat.first { !it.sectionTitle.isNullOrBlank() && it.sectionIndex > 0 }
        val heading = StepCopy.sectionHeading(titled.sectionIndex, sectionCount, titled.sectionTitle)
        assertNotNull(heading)
        assertTrue("多阶段标题应带阶段号：$heading", heading!!.startsWith("阶段 ${titled.sectionIndex + 1} · "))
    }

    @Test
    fun allRecipesShowFullStepsWithGlobalNumberingAndHeadings() {
        assertEquals(374, repo.allRecipes().size)
        for (recipe in repo.allRecipes()) {
            val flat = recipe.steps.flat
            assertTrue("${recipe.name} 详情页应有操作步骤", flat.isNotEmpty())
            // 全局连续编号：详情页步骤行用 `${index + 1}.`，数据里 index 与位置一致
            flat.forEachIndexed { position, step ->
                assertEquals("${recipe.name} 第 ${position + 1} 步 index 不连续", position, step.index)
            }
            val sectionCount = recipe.steps.sections.size.takeIf { it > 0 }
                ?: flat.map { it.sectionIndex }.distinct().size
            val titled = flat.filter { !it.sectionTitle.isNullOrBlank() }
            for (step in titled) {
                val heading = StepCopy.sectionHeading(step.sectionIndex, sectionCount, step.sectionTitle)
                assertNotNull("${recipe.name} 阶段标题缺失", heading)
                assertTrue("${recipe.name} 阶段标题不应为空", heading!!.isNotBlank())
                if (sectionCount > 1) {
                    assertTrue("${recipe.name} 多阶段标题应带阶段号：$heading", heading.startsWith("阶段 "))
                } else {
                    assertTrue("${recipe.name} 单阶段不写阶段号：$heading", !heading.startsWith("阶段 "))
                }
            }
        }
    }
}
