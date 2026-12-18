package com.yexingyu.howtocook.tv.data

/**
 * 多源合并 / 去重预留（本轮不接 UI、不做跨包合并）：
 * 全局键为 [Recipe.uid] = `sourceId + ':' + id`，同一 id 在不同来源下互不冲突。
 * 将来「分类 / 搜索支持 全部 / HowToCook / 新源 筛选」时直接用 [bySource] / [sourceIds]。
 */
object SourceMerge {

    /** 多个来源列表合并 + 按 uid 去重（先出现者优先）。 */
    fun merge(vararg lists: List<Recipe>): List<Recipe> = dedupe(lists.flatMap { it })

    fun dedupe(recipes: List<Recipe>): List<Recipe> {
        val seen = HashSet<String>()
        return recipes.filter { seen.add(it.uid) }
    }

    /** sourceId 为 null / 空白时返回全部（= 「全部」筛选）。 */
    fun bySource(recipes: List<Recipe>, sourceId: String?): List<Recipe> =
        if (sourceId.isNullOrBlank()) recipes else recipes.filter { it.sourceId == sourceId }

    /** 结果里出现过的来源（保持首次出现顺序）。 */
    fun sourceIds(recipes: List<Recipe>): List<String> =
        recipes.map { it.sourceId.ifBlank { SourceIds.DEFAULT } }.distinct()

    /** 纯函数形式的 uid 规则，方便单测直接断言。 */
    fun uidOf(sourceId: String?, id: String): String = SourceIds.uidOf(sourceId, id)
}
