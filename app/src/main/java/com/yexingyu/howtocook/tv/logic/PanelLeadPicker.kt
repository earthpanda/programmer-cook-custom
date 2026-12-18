package com.yexingyu.howtocook.tv.logic

import com.yexingyu.howtocook.tv.data.Recipe
import kotlin.random.Random

/**
 * 0.4.0（方案 §10）GenTV 面板 lead「今晚吃什么」选菜策略（纯 Kotlin，无 Android 依赖，可直接单测）。
 *
 * 分层候选池（按优先级取第一层非空；每层内优先有封面 `has-cover`，同层再有封面才用占位菜）：
 * 1. `category == staple` 且有封面 —— 主食优先（数据现状 59 道主食全部有封面）；
 * 2. `category == staple`（主食都没有封面时才退回占位主食，主食优先于其它分类）；
 * 3. 非饮品正餐分类且有封面：`meat_dish` / `vegetable_dish` / `aquatic` / `soup` / `breakfast`；
 * 4. 非饮品正餐分类（无封面）；
 * 5. 极端兜底：非排除分类（数据里没有的新分类）有封面 → 无封面；
 * 6. 极端兜底：任何非 `drink` 分类有封面 → 无封面（只剩饮料 / 甜点时尽量避开饮料）；
 * 7. 全部菜谱（只剩 `drink` 时才可能返回 `drink`，不崩）。
 *
 * 其它约定：
 * - 始终排除 `drink` / `dessert` / `condiment` / `semi-finished`（直到前面各层都空才放开）；
 * - 继续排除今日推荐 `daily`（按 `Recipe.uid` 比较），避免与 lead 同一道菜；只剩 `daily` 这一道时仍返回它（不返回 null）；
 * - 用 `yyyyMMdd` 的 [dateKey] 做种子（同一天同一道，跨天变化自然）。
 */
object PanelLeadPicker {

    const val CATEGORY_STAPLE = "staple"
    const val CATEGORY_DRINK = "drink"

    /** 非饮品「正餐」分类（主食优先，其次这些）。 */
    val DINNER_CATEGORIES: List<String> = listOf(
        CATEGORY_STAPLE,
        "meat_dish",
        "vegetable_dish",
        "aquatic",
        "soup",
        "breakfast",
    )

    /** 正餐回退时排除的分类（饮品 / 甜点 / 调料 / 半成品）。 */
    val EXCLUDED_CATEGORIES: Set<String> = linkedSetOf(
        CATEGORY_DRINK,
        "dessert",
        "condiment",
        "semi-finished",
    )

    /**
     * 挑一道 lead：
     *
     * @param recipes 全部菜谱（空列表返回 null；空 id 跳过）
     * @param dateKey `yyyyMMdd` 日期键（种子，同一天结果稳定）
     * @param daily 今日推荐（排除它，避免 lead 与今日推荐同一道；null 不排除）
     */
    fun pick(recipes: List<Recipe>, dateKey: Int, daily: Recipe? = null): Recipe? {
        val pool = recipes.filter { it.id.isNotBlank() }
        if (pool.isEmpty()) return null
        val dailyUid = daily?.uid
        val usable = if (dailyUid == null) pool else pool.filter { it.uid != dailyUid }.ifEmpty { pool }
        val candidates = pickPool(usable)
        if (candidates.isEmpty()) return null
        return candidates[Random(seedFor(dateKey)).nextInt(candidates.size)]
    }

    /** 按分层策略返回第一层非空候选池（空输入返回空列表）。 */
    fun pickPool(recipes: List<Recipe>): List<Recipe> {
        if (recipes.isEmpty()) return emptyList()
        val staple = recipes.filter { it.category == CATEGORY_STAPLE }
        val dinner = recipes.filter { it.category in DINNER_CATEGORIES }
        val notExcluded = recipes.filter { it.category !in EXCLUDED_CATEGORIES }
        val notDrink = recipes.filter { it.category != CATEGORY_DRINK }
        val tiers: List<List<Recipe>> = listOf(
            staple.filter { hasCoverHint(it) },
            staple,
            dinner.filter { hasCoverHint(it) },
            dinner,
            notExcluded.filter { hasCoverHint(it) },
            notExcluded,
            notDrink.filter { hasCoverHint(it) },
            notDrink,
            recipes,
        )
        return tiers.firstOrNull { it.isNotEmpty() } ?: emptyList()
    }

    /** `yyyyMMdd` → 随机种子（沿用旧 pickTonight 的种子公式，保证既有日期的 lead 风格稳定）。 */
    fun seedFor(dateKey: Int): Long = dateKey.toLong() * 97L + 41L

    private fun hasCoverHint(recipe: Recipe): Boolean =
        recipe.hasCover || recipe.coverStatus == Recipe.COVER_STATUS_HAS_COVER
}
