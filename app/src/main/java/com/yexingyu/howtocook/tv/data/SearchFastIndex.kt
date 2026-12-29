package com.yexingyu.howtocook.tv.data

/**
 * vc61（HTC-20261229-SEARCH-FAST-BACK S1）：**首字母预计算索引**（纯 Kotlin / JVM 可测）。
 *
 * 解决的问题：`RecipeRepository.search` 旧实现每次查询都要对 374 条 × 全部字段（name / pinyin / initials /
 * aliases / ingredients / tools / tags / searchText）**现场 `lowercase()` + `contains()`**；首字母查询（`h` / `hs` /
 * `hsr` / `bstd` …）是搜索页最高频输入，每次敲键都要全量重算。
 *
 * 本索引做两件事（都只影响「纯首字母」查询：**小写 a–z、长度 1–4**）：
 * 1. **预小写字段**：每条菜谱的参与匹配的字段一次性 lowercase 好（[IndexedRecipe]），搜索时不再分配临时字符串；
 * 2. **ascii 子串倒排**：把每个字段小写串里所有「1–4 位纯 a–z 子串」→ 条目下标登记进 [candidates]。
 *    旧实现里能得分的判定（`==` / `startsWith` / `endsWith` / `contains`）全部蕴含「q 是某个字段小写串的子串」，
 *    所以拿 `candidates[q]` 当候选集**不会漏掉任何一条会命中的菜谱**；候选之外不可能得分 ⇒
 *    **结果集、分数、`matchedOn`、排序与旧全量扫描逐条一致**（有穷举单测 `SearchFastIndexTest`）。
 *
 * 键 / 失效：
 * - 索引挂在 [RecipeRepository] 实例上；实例本身按 `packId + packVersion + 内置/外部 root` 由 `ActivePackCache` 缓存，
 *   所以数据包升级 / 切换 / 回滚 → 新仓库实例 → 新索引（旧索引随旧实例丢弃）；
 * - 需要显式重建可调 `RecipeRepository.invalidateSearchFastIndex()`；
 * - 索引未构建 / 构建失败 / 查询不是纯首字母 → 调用方回退旧的全量扫描路径（结果一致）。
 */
class SearchFastIndex internal constructor(
    val entries: List<IndexedRecipe>,
    private val candidates: Map<String, IntArray>,
) {
    /** 一条菜谱的预小写字段（与 `SearchEntry` 字段一一对应，顺序同 `searchIndex.entries`）。 */
    class IndexedRecipe(
        val entry: SearchEntry,
        val recipe: Recipe,
        val nameLower: String,
        val pinyinLower: String,
        val initialsLower: String,
        val aliasesLower: List<String>,
        val ingredientsLower: List<String>,
        val toolsLower: List<String>,
        val tagsLower: List<String>,
        val searchTextLower: String,
    )

    /** 某个 ascii 子串（1–4 位小写 a–z）的候选 entry 下标（升序）；没有任何条目包含它 → null。 */
    fun candidateIndicesOrNull(q: String): IntArray? = candidates[q]

    /** 索引里登记的候选键数量（诊断/单测用）。 */
    val candidateKeyCount: Int get() = candidates.size

    companion object {
        /** 首字母查询最大长度（与 `EXACT_SUFFIX_MIN`/`bstd` 这档一致：1..4 位）。 */
        const val MAX_PREFIX_LEN = 4

        /** 是否「纯首字母查询」：小写 a–z、长度 1–[MAX_PREFIX_LEN]。 */
        fun isInitialsQuery(q: String): Boolean =
            q.isNotEmpty() && q.length <= MAX_PREFIX_LEN && q.all { it in 'a'..'z' }

        fun build(entries: List<SearchEntry>, recipeById: Map<String, Recipe>): SearchFastIndex {
            val indexed = ArrayList<IndexedRecipe>(entries.size)
            val map = HashMap<String, MutableList<Int>>(4096)
            for (entry in entries) {
                val recipe = recipeById[entry.id] ?: continue
                val item = IndexedRecipe(
                    entry = entry,
                    recipe = recipe,
                    nameLower = entry.name.lowercase(),
                    pinyinLower = entry.pinyin.lowercase(),
                    initialsLower = entry.initials.lowercase(),
                    aliasesLower = entry.aliases.map { it.lowercase() },
                    ingredientsLower = entry.ingredients.map { it.lowercase() },
                    toolsLower = entry.tools.map { it.lowercase() },
                    tagsLower = entry.tags.map { it.lowercase() },
                    searchTextLower = recipe.searchText.lowercase(),
                )
                val idx = indexed.size
                indexed.add(item)
                addAsciiSubstrings(map, idx, item.nameLower)
                addAsciiSubstrings(map, idx, item.pinyinLower)
                addAsciiSubstrings(map, idx, item.initialsLower)
                item.aliasesLower.forEach { addAsciiSubstrings(map, idx, it) }
                item.ingredientsLower.forEach { addAsciiSubstrings(map, idx, it) }
                item.toolsLower.forEach { addAsciiSubstrings(map, idx, it) }
                item.tagsLower.forEach { addAsciiSubstrings(map, idx, it) }
                addAsciiSubstrings(map, idx, item.searchTextLower)
            }
            val out = HashMap<String, IntArray>(map.size)
            for ((key, list) in map) {
                // 同一条目可能在多个字段/多个位置命中同一子串 → 去重 + 升序（与 entries 顺序一致）
                val arr = list.toIntArray().also { a ->
                    java.util.Arrays.sort(a)
                }
                var w = 0
                for (i in arr.indices) {
                    if (i == 0 || arr[i] != arr[i - 1]) {
                        arr[w++] = arr[i]
                    }
                }
                out[key] = if (w == arr.size) arr else arr.copyOf(w)
            }
            return SearchFastIndex(indexed, out)
        }

        /**
         * 把 [text] 里所有连续 a–z 段中、长度 1..[MAX_PREFIX_LEN] 的子串登记给条目 [idx]。
         * 非 a–z 字符（中文、空格、数字）直接跳过（纯首字母查询不会跨过它们）。
         */
        private fun addAsciiSubstrings(out: MutableMap<String, MutableList<Int>>, idx: Int, text: String) {
            if (text.isEmpty()) return
            val n = text.length
            var i = 0
            while (i < n) {
                if (!isAsciiLetter(text[i])) {
                    i++
                    continue
                }
                var j = i
                while (j < n && isAsciiLetter(text[j])) j++
                // 连续 a–z 段 [i, j)
                for (start in i until j) {
                    val maxLen = minOf(MAX_PREFIX_LEN, j - start)
                    for (len in 1..maxLen) {
                        val key = text.substring(start, start + len)
                        out.getOrPut(key) { ArrayList() }.add(idx)
                    }
                }
                i = j
            }
        }

        private fun isAsciiLetter(c: Char): Boolean = c in 'a'..'z'
    }
}
