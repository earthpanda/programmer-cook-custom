package com.yexingyu.howtocook.tv.data

import com.yexingyu.howtocook.tv.logic.SearchQueries
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * vc61（SEARCH-FAST-BACK S1）：首字母预计算索引 [SearchFastIndex] 与 `RecipeRepository.search` 快路径的单测。
 * 核心断言：**快路径（候选倒排 + 预小写字段 + 备忘）与旧的全量扫描结果逐条一致**（含分数 / matchedOn / 顺序），
 * 以及失效重建、回退、limit 截断、多词 AND、非首字母查询不受影响。
 */
class SearchFastIndexTest {

    private fun repo(): RecipeRepository = RecipeRepository(DirectoryAssetSource(RecipeRepositoryTest.assetsRoot()))

    @Test
    fun initialsQueryShape() {
        assertTrue(SearchFastIndex.isInitialsQuery("h"))
        assertTrue(SearchFastIndex.isInitialsQuery("hsr"))
        assertTrue(SearchFastIndex.isInitialsQuery("bstd"))
        assertTrue("4 位仍算首字母查询", SearchFastIndex.isInitialsQuery("hsrx"))
        assertFalse("长度 > 4 不走索引", SearchFastIndex.isInitialsQuery("hsrxy"))
        assertFalse("大写不算（normalizeQuery 之后才判定）", SearchFastIndex.isInitialsQuery("HS"))
        assertFalse("带数字不算", SearchFastIndex.isInitialsQuery("h1"))
        assertFalse("中文不算", SearchFastIndex.isInitialsQuery("鸡"))
        assertFalse(SearchFastIndex.isInitialsQuery(""))
    }

    /** 全量穷举：374 条菜谱的所有 initials 前缀（1..4）+ 26 个单字母 + 一批 2/3/4 位串 → 与旧全量扫描逐条一致。 */
    @Test
    fun fastPathMatchesFullScanExhaustively() {
        val r = repo()
        r.preload()
        assertTrue("preload 后首字母索引应已就绪", r.isSearchFastIndexReady)

        val queries = LinkedHashSet<String>()
        for (e in r.searchIndex().entries) {
            val ini = e.initials.lowercase()
            for (len in 1..minOf(SearchFastIndex.MAX_PREFIX_LEN, ini.length)) queries.add(ini.substring(0, len))
        }
        for (c in 'a'..'z') queries.add(c.toString())
        queries.addAll(listOf("hs", "hsr", "bstd", "zz", "zzzz", "x", "q", "j", "abc", "bdd", "hsm", "m", "mo", "mor", "hsr", "xhscd"))
        val initialsQueries = queries.filter { SearchFastIndex.isInitialsQuery(it) }
        assertTrue("穷举查询数应 ≥ 300（实际 ${initialsQueries.size}）", initialsQueries.size >= 300)

        var compared = 0
        for (q in initialsQueries) {
            val fast = r.search(q, 1000)
            val slow = r.searchFullScanForTest(q, 1000)
            assertEquals("query=$q（limit=1000）结果应与全量扫描逐条一致", slow, fast)
            // limit 截断（备忘存的是完整列表，截断按 limit）
            assertEquals("query=$q（limit=7）", r.searchFullScanForTest(q, 7), r.search(q, 7))
            assertEquals("query=$q（limit=1）", r.searchFullScanForTest(q, 1), r.search(q, 1))
            compared++
        }
        assertTrue(compared >= 300)
        // 大小写 / 空白：normalizeQuery 之后走同一条路径
        assertEquals(r.searchFullScanForTest("hsr", 60), r.search("  HSR ", 60))
    }

    @Test
    fun searchQueriesSingleTokenMatchesFullScanAndLegacy() {
        val r = repo()
        r.preload()
        for (q in listOf("h", "hs", "hsr", "b", "bs", "bstd", "m", "zz", "鸡", "红烧", "西红柿炒鸡蛋", "hongshao")) {
            assertEquals("SearchQueries.search($q) 应与全量扫描一致", r.searchFullScanForTest(q, 1000), SearchQueries.search(r, q, 1000))
        }
    }

    @Test
    fun multiTokenAndMixedQueriesMatchLegacyCombination() {
        val r = repo()
        r.preload()
        fun legacy(rawQuery: String, limit: Int): List<SearchHit> {
            val tokens = rawQuery.trim().split(Regex("\\s+")).map { it.trim() }.filter { it.isNotEmpty() }
            if (tokens.isEmpty()) return emptyList()
            var hits = r.searchFullScanForTest(tokens[0], limit)
            for (t in tokens.drop(1)) {
                val ids = r.searchFullScanForTest(t, limit).map { it.recipe.id }.toSet()
                hits = hits.filter { it.recipe.id in ids }
            }
            return hits
        }
        for (q in listOf("红烧 肉", "hsr 肉", "h 鸡", "bstd", "hong shao", "红烧  肉")) {
            assertEquals("query=“$q”", legacy(q, 200), SearchQueries.search(r, q, 200))
        }
    }

    @Test
    fun invalidateDropsIndexAndRebuildsWithSameResults() {
        val r = repo()
        r.preload()
        val before = r.search("hsr", 60)
        r.invalidateSearchFastIndex()
        assertFalse("invalidate 后索引未就绪", r.isSearchFastIndexReady)
        // 未就绪时 search 仍正确（会自动重建索引；重建前/后结果一致）
        val after = r.search("hsr", 60)
        assertEquals(before, after)
        assertTrue("首次首字母查询会自动构建索引", r.isSearchFastIndexReady)
        assertEquals(r.searchFullScanForTest("hsr", 60), r.search("hsr", 60))
    }

    @Test
    fun memoIsBoundedAndLimitIndependent() {
        val r = repo()
        r.preload()
        // 连续大量不同的首字母查询（超过备忘上限）后结果仍正确
        val keys = ArrayList<String>()
        for (c in 'a'..'z') for (c2 in 'a'..'z') keys.add("$c$c2")
        for (q in keys.take(SearchFastIndex.Companion.MAX_PREFIX_LEN * 20)) {
            assertEquals("query=$q", r.searchFullScanForTest(q, 30), r.search(q, 30))
        }
        // 同一查询：先大 limit 后小 limit，截断正确（备忘存完整列表）
        val full = r.search("h", 1000)
        assertEquals(full.take(5), r.search("h", 5))
        assertEquals(full, r.search("h", 1000))
    }

    @Test
    fun candidatesAreExactSupersetOfHitsAndEmptyCandidateMeansNoHits() {
        val r = repo()
        r.preload()
        val index = SearchFastIndex.build(r.searchIndex().entries, r.allRecipes().associateBy { it.id })
        // 随便挑几个真实前缀：快路径命中的每一条都必须出现在候选集里
        for (q in listOf("h", "hs", "hsr", "b", "bs", "bstd", "m", "q", "zz", "j")) {
            val cand = index.candidateIndicesOrNull(q)
            val hits = r.search(q, 1000)
            assertTrue("query=$q 有命中就必须有候选", cand != null)
            val candIds = cand!!.map { index.entries[it].entry.id }.toSet()
            assertTrue("query=$q 命中的条目都应来自候选集", hits.all { it.entry.id in candIds })
        }
        // 数据里不可能出现的串 → 无候选 → 无命中（与全量扫描一致）
        val none = index.candidateIndicesOrNull("qqqz")
        assertTrue("不应有候选", none == null)
        assertEquals(emptyList<SearchHit>(), r.search("qqqz", 60))
        assertEquals(r.searchFullScanForTest("qqqz", 60), r.search("qqqz", 60))
    }
}
