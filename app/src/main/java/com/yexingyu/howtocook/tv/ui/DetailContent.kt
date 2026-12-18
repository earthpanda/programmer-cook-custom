package com.yexingyu.howtocook.tv.ui

import com.yexingyu.howtocook.tv.data.Recipe
import com.yexingyu.howtocook.tv.data.Tip
import com.yexingyu.howtocook.tv.logic.RecipeMeta
import com.yexingyu.howtocook.tv.logic.StepHighlighter

/**
 * 详情页（0.4.0 四模块 · 03-detail）的纯文案 / 清洗助手（无 Android 依赖，JVM 单测可直接跑）：
 * - 面包屑 `荤菜 › 宫保鸡丁`；
 * - Hero 元信息行 `荤菜 · 约 90 分钟 · 难度 ★★★★ · 约 1790 大卡（估算）`（分类 / 时长（缺失 → 时长未知）/ 难度 / 卡路里（估算）），
 *   分项取值全部沿用 [RecipeMeta]，全应用估算标注口径一致；
 * - 2 行简介 / 原料 / 步骤等展示文本统一走 [cleanInline]（去反引号、标题井号、Markdown 链接与强调），不出现原始 Markdown；
 * - 按钮文案（今晚菜单切换 / 收藏切换）与小技巧行文案。
 */
object DetailContent {

    const val BACK_LABEL = "‹ 返回"
    const val START_LABEL = "▶ 开始做饭"
    const val SOURCE_LINK_LABEL = "来源与许可 ›"
    const val TONIGHT_ADD = "加入今晚菜单"
    const val TONIGHT_ADDED = "✓ 已在今晚菜单"
    const val FAVORITE_ADD = "收藏"
    const val FAVORITE_ADDED = "已收藏"
    const val TIP_PREFIX = "小技巧："

    /** 面包屑：`分类名 › 菜名`（分类名缺失时只显示菜名）。 */
    fun crumb(recipe: Recipe): String {
        val category = recipe.categoryName.trim()
        val name = recipe.name.trim()
        return if (category.isEmpty()) name else "$category › $name"
    }

    /** Hero 元信息行：`分类 · 时长 · 难度 ★★ · 约 N 大卡（估算）`（缺失项自动省略，时长缺失写「时长未知」）。 */
    fun metaLine(recipe: Recipe): String {
        val parts = ArrayList<String>(4)
        val category = recipe.categoryName.trim()
        if (category.isNotEmpty()) parts += category
        parts += RecipeMeta.durationText(recipe.estimatedMinutes)
        if (recipe.difficulty > 0) parts += "难度 ${RecipeMeta.stars(recipe.difficulty)}"
        val calories = RecipeMeta.caloriesText(recipe.calories)
        if (calories.isNotEmpty()) parts += calories
        return parts.joinToString(" · ")
    }

    /** Hero 简介（压成单段，交给 TextView 限 2 行省略）。 */
    fun summary(recipe: Recipe): String = collapse(StepHighlighter.stripMarkdown(stripCodeMarks(recipe.summary)))

    /** 小技巧块标题行：`小技巧：{tip 标题} ›`。 */
    fun tipLine(tip: Tip): String = TIP_PREFIX + cleanInline(tip.title) + " ›"

    /** 小技巧块一句摘要：优先 `summary`，缺省取正文第一段（都清洗为纯文本）。 */
    fun tipSummary(tip: Tip): String {
        val summary = cleanInline(tip.summary)
        if (summary.isNotEmpty()) return summary
        val firstBlock = tip.blocks.firstOrNull { !it.text.isNullOrBlank() }?.text.orEmpty()
        return cleanInline(firstBlock)
    }

    /** 「加入今晚菜单」切换按钮文案：已加入 → 白字 + 小对勾。 */
    fun tonightLabel(inMenu: Boolean): String = if (inMenu) TONIGHT_ADDED else TONIGHT_ADD

    /** 收藏切换按钮文案。 */
    fun favoriteLabel(favorite: Boolean): String = if (favorite) FAVORITE_ADDED else FAVORITE_ADD

    /** 去行内代码反引号（保留其余原文，强调 / 链接交给 [StepHighlighter] / [StepSpans]）。 */
    fun stripCodeMarks(raw: String): String = raw.replace("`", "")

    /** 单段纯文本清洗：去反引号 / 标题井号 / Markdown 链接与强调，折叠空白与换行。 */
    fun cleanInline(raw: String): String = collapse(
        StepHighlighter.stripMarkdown(
            stripCodeMarks(raw).replace(Regex("(?m)^\\s*#{1,6}\\s*"), ""),
        ),
    )

    private fun collapse(text: String): String = text.replace(Regex("\\s+"), " ").trim()
}
