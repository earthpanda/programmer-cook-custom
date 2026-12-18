package com.yexingyu.howtocook.tv.logic

import com.yexingyu.howtocook.tv.data.Recipe

/** 分类页顶部筛选 chip（全部为数据驱动派生，可叠加在分类之上）。 */
enum class RecipeFilter(val key: String, val label: String) {
    ALL("all", "全部"),
    WITHIN_30("within30", "30 分钟内"),
    DIFFICULTY_LE_2("easy", "难度 ≤2"),
    WITHIN_15("within15", "15 分钟内"),
    BEGINNER("beginner", "新手友好"),
    /** 0.4.0：厨具 / 原料 / 步骤 / 检索文本里提到「空气炸锅」的菜谱（数据现状 10 道）。 */
    AIR_FRYER("airfryer", "空气炸锅"),
    ;

    fun matches(recipe: Recipe): Boolean = when (this) {
        ALL -> true
        WITHIN_30 -> recipe.estimatedMinutes?.let { it <= 30 } == true
        DIFFICULTY_LE_2 -> recipe.difficulty in 1..2
        WITHIN_15 -> recipe.estimatedMinutes?.let { it <= 15 } == true
        BEGINNER -> recipe.tags.any { it == TAG_BEGINNER }
        AIR_FRYER -> RecipeFilters.mentionsAirFryer(recipe)
    }

    companion object {
        const val TAG_BEGINNER = "新手友好"

        fun fromKey(key: String?): RecipeFilter = entries.firstOrNull { it.key == key } ?: ALL
    }
}

object RecipeFilters {
    /** 「空气炸锅」筛选关键字（与导出数据的用词一致）。 */
    const val AIR_FRYER_KEYWORD = "空气炸锅"

    fun apply(recipes: List<Recipe>, filter: RecipeFilter): List<Recipe> =
        if (filter == RecipeFilter.ALL) recipes else recipes.filter { filter.matches(it) }

    fun count(recipes: List<Recipe>, filter: RecipeFilter): Int =
        if (filter == RecipeFilter.ALL) recipes.size else recipes.count { filter.matches(it) }

    /**
     * 是否提到「空气炸锅」：tools / 原料（含 raw、normalized、分组 items）/ 步骤正文 / searchText 任一命中即算。
     * 任一列表为空、recipe 没有任何字段时安全返回 false（不会因为 steps / cover 缺失炸掉）。
     */
    fun mentionsAirFryer(recipe: Recipe, keyword: String = AIR_FRYER_KEYWORD): Boolean {
        if (keyword.isBlank()) return false
        if (recipe.tools.any { it.contains(keyword) }) return true
        if (recipe.ingredientsRaw.any { it.contains(keyword) }) return true
        if (recipe.ingredientsNormalized.any { it.contains(keyword) }) return true
        if (recipe.ingredients.any { group -> group.items.any { it.contains(keyword) } }) return true
        if (recipe.steps.flat.any { it.text.contains(keyword) }) return true
        if (recipe.steps.sections.any { section -> section.steps.any { it.text.contains(keyword) } }) return true
        return recipe.searchText.contains(keyword)
    }

    /**
     * 标准卡片副信息（全应用统一，卡片 / 搜索行 / 收藏 / 首页行 共用）：
     * - 有预计时间：`约 15 分钟 · 难度 ★★`（≥60 分钟按 `约 1 小时` / `约 1 小时 30 分钟`；时长是估算值，带「约」）；
     * - **无预计时间（`estimatedMinutes == null`，数据 75/374 道）：省略时长，仅 `难度 ★★`**（不写「时长未知」，难度永不丢；
     *   Hero / 详情 / 做饭顶栏则明示「时长未知」，见 [RecipeMeta.durationText]）。
     *
     * 进度 / 最近类卡片使用各自更窄的格式（优先级：做饭进度 > 最近看过时间 > 常规元信息）：
     * - 有做饭进度：`步骤 x / y · p%`（不叠加难度 / 时间）；
     * - 最近看过无进度：`看过 · 刚刚 / N 分钟前 / N 小时前 / N 天前`。
     * 标题与副信息各自独立成行（`maxLines=1` + `END` 省略），标题过长不会挤掉难度。
     */
    fun cardSubtitle(recipe: Recipe): String {
        val stars = "★".repeat(recipe.difficulty.coerceIn(1, 5))
        val minutes = recipe.estimatedMinutes
        val time = if (minutes != null && minutes > 0) RecipeMeta.durationShort(minutes) else null
        return if (time != null) "$time · 难度 $stars" else "难度 $stars"
    }
}
