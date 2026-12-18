package com.yexingyu.howtocook.tv.logic

import com.yexingyu.howtocook.tv.data.Recipe
import kotlin.random.Random

/**
 * 「一桌菜」的菜位：荤 / 素 / 汤。
 * [category] 是数据层的 category key（`meat_dish` / `vegetable_dish` / `soup`），[label] 是界面显示用的单字标签。
 */
enum class TableCourse(val category: String, val label: String) {
    MEAT("meat_dish", "荤"),
    VEGETABLE("vegetable_dish", "素"),
    SOUP("soup", "汤"),
    ;

    companion object {
        /** 补齐菜（不属于荤 / 素 / 汤三类）在 [selectionLabel] 缺失时的兜底标签。 */
        const val FILL_LABEL = "加菜"

        fun ofCategory(category: String): TableCourse? = entries.firstOrNull { it.category == category }
    }
}

/** 一桌菜里的一道：菜谱 + 菜位（不属于荤/素/汤三类时为 null）+ 显示用标签（荤 / 素 / 汤 / 分类名 / 加菜）。 */
data class TableDish(
    val recipe: Recipe,
    val course: TableCourse?,
    val label: String,
)

/**
 * 一桌菜的挑选结果（最多 [TableComboPicker.TABLE_SIZE] 道，顺序：荤 → 素 → 汤 → 补齐）。
 * 不重复：同一 [Recipe.uid] 最多出现一次；数据不足时 [dishes] 少于 3 道而不是硬凑或崩溃。
 */
data class TableCombo(val dishes: List<TableDish>) {
    val recipes: List<Recipe> get() = dishes.map { it.recipe }

    val uids: List<String> get() = dishes.map { it.recipe.uid }

    val labels: List<String> get() = dishes.map { it.label }

    val size: Int get() = dishes.size

    val isEmpty: Boolean get() = dishes.isEmpty()

    val isComplete: Boolean get() = dishes.size >= TableComboPicker.TABLE_SIZE

    /** 两道菜是否「同一桌」：按 uid 集合比较，与排列顺序无关（[previous] 重取判断用）。 */
    fun sameDishesAs(other: TableCombo?): Boolean {
        if (other == null) return false
        return uids.sorted() == other.uids.sorted()
    }

    companion object {
        val EMPTY: TableCombo = TableCombo(emptyList())
    }
}

/**
 * 0.4.0「今晚菜单 / 一桌菜」纯逻辑挑选器（无 Android 依赖，JVM 单测可直接跑）：
 * 1. 从 `meat_dish` / `vegetable_dish` / `soup` 各取 1 道，组成「荤 / 素 / 汤」一桌；
 * 2. [excludeUid] 排除当前 Hero（已经在大卡展示的那道），不参与挑选；
 * 3. 同分类内优先有封面（`has-cover`）；同分类全是占位封面时才退回占位菜；
 * 4. 某分类没数据（或被排除后为空）时用剩余分类补齐到 3 道：先补荤/素/汤里剩下的，再放开到其余分类；
 * 5. 任何情况下不重复（按 [Recipe.uid]），数据不足就少给几道，不崩；
 * 6. 若新搭配与 [previous] 完全相同（按 uid 集合），用同一个 [random] 重取一次；只有唯一搭配时重取结果仍相同。
 */
object TableComboPicker {

    /** 一桌菜的菜数。 */
    const val TABLE_SIZE = 3

    /**
     * 挑一桌菜。
     *
     * @param recipes 全部菜谱（顺序不限；重复 uid 会被去重，空 id 会被跳过）
     * @param excludeUid 要排除的菜谱 uid（当前 Hero 的 `Recipe.uid`），null / 空白表示不排除
     * @param previous 上一次的搭配；新搭配与它完全相同则重取一次（null = 首次挑选，不比较）
     * @param random 随机源（单测传 `Random(seed)` 固定结果）
     */
    fun pick(
        recipes: List<Recipe>,
        excludeUid: String? = null,
        previous: TableCombo? = null,
        random: Random = Random.Default,
    ): TableCombo {
        val pool = candidates(recipes, excludeUid)
        if (pool.isEmpty()) return TableCombo.EMPTY
        val first = pickOnce(pool, random)
        if (previous == null || previous.isEmpty || !first.sameDishesAs(previous)) return first
        // 与上次完全相同 → 重取一次。池子太小（凑不出别的搭配）时允许仍与上次相同，绝不死循环。
        return pickOnce(pool, random)
    }

    /** 可用候选池：跳过空 id、应用 [excludeUid]、按 uid 去重（保持输入顺序）。 */
    fun candidates(recipes: List<Recipe>, excludeUid: String? = null): List<Recipe> {
        val excluded = excludeUid?.trim().orEmpty()
        val seen = HashSet<String>(recipes.size)
        val out = ArrayList<Recipe>(recipes.size)
        for (recipe in recipes) {
            if (recipe.id.isBlank()) continue
            val uid = recipe.uid
            if (excluded.isNotEmpty() && uid == excluded) continue
            if (!seen.add(uid)) continue
            out += recipe
        }
        return out
    }

    private fun pickOnce(pool: List<Recipe>, random: Random): TableCombo {
        val used = HashSet<String>(TABLE_SIZE)
        val dishes = ArrayList<TableDish>(TABLE_SIZE)

        // 1) 荤 / 素 / 汤 各取 1 道（某类没数据就跳过，留给后面补齐）
        for (course in TableCourse.entries) {
            val candidates = pool.filter { it.uid !in used && it.category == course.category }
            val picked = choose(candidates, random) ?: continue
            used += picked.uid
            dishes += TableDish(recipe = picked, course = course, label = course.label)
        }

        // 2) 补齐：先从荤/素/汤三类里还没挑过的菜里补（某分类缺数据时可能出现同一类两道）
        if (dishes.size < TABLE_SIZE) {
            val mainLeft = pool.filter { it.uid !in used && TableCourse.ofCategory(it.category) != null }
            fill(dishes, used, mainLeft, random)
        }

        // 3) 还不够就放开到其余分类（水产 / 主食 / 早餐 / 甜品 …）
        if (dishes.size < TABLE_SIZE) {
            val otherLeft = pool.filter { it.uid !in used && TableCourse.ofCategory(it.category) == null }
            fill(dishes, used, otherLeft, random)
        }
        return TableCombo(dishes)
    }

    /** 从 [candidates] 里不放回地取，直到凑满 [TABLE_SIZE] 或取完；标签取菜位单字或分类名。 */
    private fun fill(
        dishes: MutableList<TableDish>,
        used: MutableSet<String>,
        candidates: List<Recipe>,
        random: Random,
    ) {
        val remaining = candidates.toMutableList()
        while (dishes.size < TABLE_SIZE && remaining.isNotEmpty()) {
            val picked = choose(remaining, random) ?: break
            remaining.removeAll { it.uid == picked.uid }
            used += picked.uid
            val course = TableCourse.ofCategory(picked.category)
            val label = course?.label ?: picked.categoryName.ifBlank { TableCourse.FILL_LABEL }
            dishes += TableDish(recipe = picked, course = course, label = label)
        }
    }

    /** 同类内优先有封面；同类全无封面时退回占位菜；空候选返回 null。 */
    private fun choose(candidates: List<Recipe>, random: Random): Recipe? {
        if (candidates.isEmpty()) return null
        val withCover = candidates.filter { hasCoverHint(it) }
        val from = if (withCover.isNotEmpty()) withCover else candidates
        return from[random.nextInt(from.size)]
    }

    private fun hasCoverHint(recipe: Recipe): Boolean =
        recipe.hasCover || recipe.coverStatus == Recipe.COVER_STATUS_HAS_COVER
}
