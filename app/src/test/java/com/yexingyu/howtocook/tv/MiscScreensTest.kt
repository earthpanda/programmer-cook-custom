package com.yexingyu.howtocook.tv

import com.yexingyu.howtocook.tv.data.DirectoryAssetSource
import com.yexingyu.howtocook.tv.data.RecipeRepository
import com.yexingyu.howtocook.tv.data.RecipeRepositoryTest
import com.yexingyu.howtocook.tv.logic.RecipeFilter
import com.yexingyu.howtocook.tv.logic.RecipeFilters
import com.yexingyu.howtocook.tv.ui.CardSubtitle
import com.yexingyu.howtocook.tv.ui.ContinuousRecipeGrid
import com.yexingyu.howtocook.tv.ui.DetailContent
import com.yexingyu.howtocook.tv.ui.DetailFocusArea
import com.yexingyu.howtocook.tv.ui.FocusableCardView
import com.yexingyu.howtocook.tv.ui.HintBarSpec
import com.yexingyu.howtocook.tv.ui.HomeContent
import com.yexingyu.howtocook.tv.ui.RecipeCardView
import com.yexingyu.howtocook.tv.ui.TopNavBar
import com.yexingyu.howtocook.tv.ui.TopNavTab
import com.yexingyu.howtocook.tv.ui.TvActivity
import com.yexingyu.howtocook.tv.ui.TvConfirmDialog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

/**
 * v0.5.1 布局改版 · 分类 / 收藏 / 最近 / 设置（Worker WE）单测：
 * 1) §5 分类页：分类 chip 带真实数量（CatalogChips.label / orderIndex）、筛选 chip 带当前分类命中数、
 *    数量 0 的 chip 置灰并跳过焦点（focusOrder）、空结果文案、chips 一行放得下（rowWidthDp ≤ 内容宽 880）；
 * 2) §1 / §7 顶栏导航：分类 / 收藏 / 最近 / 设置四页确实 `attachTopNav(...)`（当前 tab 各自对应 / 设置不高亮）；
 * 3) 提示条随焦点区域（顶栏 / 分类 chip / 筛选 chip / 清空 / 空态 / 网格）；
 * 4) 收藏 / 最近「列表刷新不闪骨架」：uid + 副信息签名一致 → 不重复提交（保留旧内容 / 滚动 / 焦点）；
 * 5) 源码级护栏：去掉左侧大分类栏、焦点链几何邻接、无旧侧栏残留、无深色死色。
 */
class MiscScreensTest {

    private lateinit var repo: RecipeRepository

    @Before
    fun setUp() {
        repo = RecipeRepository(DirectoryAssetSource(RecipeRepositoryTest.assetsRoot()))
    }

    // ------------------------------------------------------------ §5 分类 chips 数量 / 一行放得下

    @Test
    fun catalogChipsCarryRealCounts() {
        val all = repo.allRecipes()
        val counts = CatalogChips.counts(all)
        assertEquals(RecipeFilter.entries.size, counts.size)
        assertEquals(all.size, counts[RecipeFilter.ALL])
        // 报告示例：30 分钟内 156（全部分类）
        assertEquals(156, counts[RecipeFilter.WITHIN_30])
        assertEquals("30 分钟内 156", CatalogChips.label(RecipeFilter.WITHIN_30, 156))
        assertEquals("全部 374", CatalogChips.label("全部", 374))
        assertEquals("荤菜 111", CatalogChips.label("荤菜", 111))
        assertEquals("空气炸锅 0", CatalogChips.label(RecipeFilter.AIR_FRYER, 0))
        // §10（vc18 P1-3）：筛选行首 chip 改名「全部筛选」（保留计数），与分类行首「全部 374」不再同名
        assertEquals("全部筛选", CatalogChips.ALL_FILTER_LABEL)
        assertEquals("全部筛选", CatalogChips.filterLabel(RecipeFilter.ALL))
        assertEquals("全部筛选 374", CatalogChips.label(RecipeFilter.ALL, 374))
        assertEquals("30 分钟内", CatalogChips.filterLabel(RecipeFilter.WITHIN_30))
        assertTrue(
            "分类行首「全部 374」与筛选行首「全部筛选 374」必须不同名",
            CatalogChips.label(CatalogActivity.ALL_LABEL, 374) != CatalogChips.label(RecipeFilter.ALL, 374),
        )
        RecipeFilter.entries.forEach { f ->
            assertEquals("计数应与 RecipeFilters.count 一致：${f.key}", RecipeFilters.count(all, f), counts[f])
        }
        // 每个分类：全部 = 分类总数，其余筛选命中数都不超过分类总数
        for (cat in repo.categories()) {
            val base = repo.recipesByCategory(cat.key)
            val perCategory = CatalogChips.counts(base)
            assertEquals("分类 ${cat.key} 的「全部」命中数 = 分类总数", cat.count, perCategory[RecipeFilter.ALL])
            assertTrue("分类名称不为空", cat.nameZh.isNotBlank())
            RecipeFilter.entries.filter { it != RecipeFilter.ALL }.forEach { f ->
                val n = perCategory[f] ?: 0
                assertTrue("分类 ${cat.key} 的 ${f.key} 命中数 $n 不应超过分类总数 ${base.size}", n in 0..base.size)
            }
        }
        // 真实数据里确实存在「某个分类 × 某个筛选」0 命中 → 无结果 chip 置灰 / 跳过焦点路径会真的出现
        val hasZeroCell = repo.categories().any { cat ->
            CatalogChips.counts(repo.recipesByCategory(cat.key)).any { (f, n) -> f != RecipeFilter.ALL && n == 0 }
        }
        assertTrue("数据里应有 0 命中的分类 × 筛选组合（无结果 chip 置灰并跳过焦点）", hasZeroCell)
    }

    @Test
    fun catalogCategoryChipsOrderAndSingleRowFit() {
        // vc28 分类磁贴顺序（notes ⑥ 图标表序）：荤菜 / 素菜 / 水产 / 早餐 / 主食 / 半成品加工 / 汤与粥 / 饮料 / 酱料和其它材料 / 甜品
        val ordered = repo.categories().sortedBy { CatalogChips.orderIndex(it.nameZh) }
        assertEquals("分类磁贴应排成 10 类且顺序固定", 10, ordered.size)
        assertEquals(
            listOf("荤菜", "素菜", "水产", "早餐", "主食", "半成品加工", "汤与粥", "饮料", "酱料和其它材料", "甜品"),
            ordered.map { it.nameZh },
        )
        assertTrue("未列出的分类排到最后", CatalogChips.orderIndex("未知分类") == CatalogChips.CATEGORY_ORDER.size)
        // 10 个分类名 ↔ 10 张水彩图标 ic_cat_*（一一对应）
        assertEquals("10 类都要有图标映射", 10, CatalogTiles.ICONS.size)
        ordered.forEach { cat ->
            assertTrue("分类「${cat.nameZh}」要有水彩图标", CatalogTiles.ICONS.containsKey(cat.nameZh))
        }
        assertEquals(
            listOf(R.drawable.ic_cat_huncai, R.drawable.ic_cat_sucai, R.drawable.ic_cat_shuichan),
            listOf("荤菜", "素菜", "水产").map { CatalogTiles.iconRes(it) },
        )
        assertEquals("件数文案 = 「N 道」", "111 道", CatalogTiles.countLabel(111))
        // 磁贴上下邻居：跳过件数 0 的置灰磁贴；越界返回 null（调用方：↑ → 顶栏 / ↓ 原地停住）
        val totals = ordered.associate { it.key to it.count }
        val keys = ordered.map { it.key }
        assertEquals(keys[1], CatalogTiles.neighbor(keys, keys[0], +1, totals))
        assertEquals(keys[1], CatalogTiles.neighbor(keys, keys[2], -1, totals))
        assertNull(CatalogTiles.neighbor(keys, keys.first(), -1, totals))
        assertNull(CatalogTiles.neighbor(keys, keys.last(), +1, totals))
        val holey = totals + (keys[1] to 0)
        assertEquals("件数 0 的磁贴被跳过", keys[2], CatalogTiles.neighbor(keys, keys[0], +1, holey))

        // 左列 136 设计 dp + 间距 12 → 右列宽 732 设计 dp：筛选 chips + 「共 N 道」仍放得下
        val rightColumnWidth = HomeContent.CONTENT_WIDTH_DP - CatalogActivity.TILE_COLUMN_WIDTH_DP - CatalogActivity.TILE_COLUMN_GAP_DP
        val all = repo.allRecipes()
        val perAll = CatalogChips.counts(all)
        val filterLabels = RecipeFilter.entries.map { CatalogChips.label(it, perAll[it] ?: 0) }
        val filterRowWidth = CatalogChips.rowWidthDp(
            filterLabels,
            sp = CatalogActivity.CHIP_SP,
            padH = CatalogActivity.CHIP_PAD_H_DP,
            gap = CatalogActivity.CHIP_GAP_DP,
        )
        val countTextWidth = CatalogChips.textWidthDp("共 ${all.size} 道", CatalogActivity.COUNT_SP)
        assertTrue(
            "右列宽 $rightColumnWidth 应 ≥ 筛选 chips($filterRowWidth) + 共 N 道($countTextWidth)",
            filterRowWidth + countTextWidth <= rightColumnWidth,
        )
    }

    @Test
    fun catalogFilterChipsSkipUnavailableFocusTargets() {
        assertTrue(CatalogChips.isAvailable(1))
        assertFalse(CatalogChips.isAvailable(0))
        val counts = mapOf(
            RecipeFilter.ALL to 12,
            RecipeFilter.WITHIN_30 to 0,
            RecipeFilter.DIFFICULTY_LE_2 to 7,
            RecipeFilter.WITHIN_15 to 0,
            RecipeFilter.BEGINNER to 4,
            RecipeFilter.AIR_FRYER to 0,
        )
        // 当前选中可用 → 它就是第一落点
        assertEquals(
            listOf(RecipeFilter.ALL, RecipeFilter.DIFFICULTY_LE_2, RecipeFilter.BEGINNER),
            CatalogChips.focusOrder(RecipeFilter.ALL, counts),
        )
        // 当前选中「30 分钟内」无结果（已置灰）→ 跳过它，先往后找最近的可用 chip，再往前
        assertEquals(
            listOf(RecipeFilter.DIFFICULTY_LE_2, RecipeFilter.BEGINNER, RecipeFilter.ALL),
            CatalogChips.focusOrder(RecipeFilter.WITHIN_30, counts),
        )
        // 当前「15 分钟内」无结果 → 先往后（新手友好），再往前（难度 ≤2、全部）
        assertEquals(
            listOf(RecipeFilter.BEGINNER, RecipeFilter.DIFFICULTY_LE_2, RecipeFilter.ALL),
            CatalogChips.focusOrder(RecipeFilter.WITHIN_15, counts),
        )
        assertEquals(RecipeFilter.ALL, CatalogChips.firstAvailable(counts))
        assertEquals(RecipeFilter.BEGINNER, CatalogChips.lastAvailable(counts))
        // 全部置灰 → 没有可落点（调用方回分类 chip）
        val zeros = RecipeFilter.entries.associateWith { 0 }
        assertTrue(CatalogChips.focusOrder(RecipeFilter.ALL, zeros).isEmpty())
        assertNull(CatalogChips.firstAvailable(zeros))
        assertNull(CatalogChips.lastAvailable(zeros))
        // 空结果文案：分类本身为空 vs 当前筛选把结果筛空
        assertEquals("这个分类暂时没有菜谱", CatalogChips.emptyText(RecipeFilter.ALL, 0))
        assertEquals("这个分类暂时没有菜谱", CatalogChips.emptyText(RecipeFilter.ALL, 65))
        assertEquals(
            "「空气炸锅」在本分类没有匹配的菜 · 换个筛选或分类",
            CatalogChips.emptyText(RecipeFilter.AIR_FRYER, 65),
        )

        // 筛选 chips + 「共 N 道」一行放得下（全部分类下计数最大、宽度最长的情况）
        val all = repo.allRecipes()
        val perAll = CatalogChips.counts(all)
        val filterLabels = RecipeFilter.entries.map { CatalogChips.label(it, perAll[it] ?: 0) }
        val filterRowWidth = CatalogChips.rowWidthDp(
            filterLabels,
            sp = CatalogActivity.CHIP_SP,
            padH = CatalogActivity.CHIP_PAD_H_DP,
            gap = CatalogActivity.CHIP_GAP_DP,
        )
        val countTextWidth = CatalogChips.textWidthDp("共 ${all.size} 道", CatalogActivity.COUNT_SP)
        val rightColumnWidth = HomeContent.CONTENT_WIDTH_DP - CatalogActivity.TILE_COLUMN_WIDTH_DP - CatalogActivity.TILE_COLUMN_GAP_DP
        assertTrue(
            "筛选 chips($filterRowWidth) + 共 N 道($countTextWidth) 应 ≤ 右列宽 $rightColumnWidth",
            filterRowWidth + countTextWidth <= rightColumnWidth,
        )
    }

    // ------------------------------------------------------------ 提示条随焦点区域

    @Test
    fun hintBarsFollowFocusZone() {
        // 分类页：网格默认区
        val gridMore = CatalogHints.hints(CatalogHints.ZONE_GRID, hasMore = true)
        assertEquals("查看详情", gridMore.first { it.first == "OK" }.second)
        assertTrue("还有未加载条目时才有「▼ 到底继续加载」", gridMore.any { it.first == "▼" })
        assertFalse(
            "到底后不再提示继续加载",
            CatalogHints.hints(CatalogHints.ZONE_GRID, hasMore = false).any { it.first == "▼" },
        )
        // 顶栏 / 分类 chip / 筛选 chip：三套文案各不相同，OK 语义随区域变
        // vc32（G-10）：顶栏焦点统一「方向键 停留切换 · ↓ 看分类 · BACK 返回」，不再写「OK 切换页面」
        assertEquals(HintBarSpec.navHints("看分类"), CatalogHints.hints(CatalogHints.ZONE_NAV, true))
        assertTrue("顶栏提示不再有「OK 切换页面」", CatalogHints.hints(CatalogHints.ZONE_NAV, true).none { it.first == "OK" })
        assertEquals("切换分类", CatalogHints.hints(CatalogHints.ZONE_CATEGORY, true).first { it.first == "OK" }.second)
        assertEquals("应用筛选", CatalogHints.hints(CatalogHints.ZONE_FILTER, true).first { it.first == "OK" }.second)
        val catalogZones = listOf(
            CatalogHints.ZONE_GRID,
            CatalogHints.ZONE_NAV,
            CatalogHints.ZONE_CATEGORY,
            CatalogHints.ZONE_FILTER,
        )
        for (zone in catalogZones) {
            val hints = CatalogHints.hints(zone, true)
            assertTrue("区域 $zone 至少一条提示", hints.isNotEmpty())
            assertTrue("区域 $zone 的键 / 文案都不为空", hints.all { it.first.isNotBlank() && it.second.isNotBlank() })
        }

        // 收藏 / 最近：长按语义随模式变；顶栏 / 清空 / 空态各有文案
        val favGrid = CollectionHints.hints(CollectionHints.ZONE_GRID, hasMore = true, favorites = true)
        assertEquals("取消收藏", favGrid.first { it.first == "长按 OK" }.second)
        assertTrue(favGrid.any { it.first == "▼" })
        val recentGrid = CollectionHints.hints(CollectionHints.ZONE_GRID, hasMore = false, favorites = false)
        assertEquals("收藏 / 取消收藏", recentGrid.first { it.first == "长按 OK" }.second)
        assertFalse(recentGrid.any { it.first == "▼" })
        // vc32（G-10）：收藏 / 最近顶栏焦点统一「方向键 停留切换 · ↓ 看菜品 · BACK 返回」
        assertEquals(
            HintBarSpec.navHints("看菜品"),
            CollectionHints.hints(CollectionHints.ZONE_NAV, true, favorites = true),
        )
        assertEquals(
            HintBarSpec.navHints("看菜品"),
            CollectionHints.hints(CollectionHints.ZONE_NAV, true, favorites = false),
        )
        assertEquals(
            "回推荐",
            CollectionHints.hints(CollectionHints.ZONE_EMPTY, true, favorites = false).first { it.first == "OK" }.second,
        )

        // 设置：设置项 OK 说明跟着焦点按钮走；顶栏导航区单独一套
        assertEquals(
            listOf("方向键" to "选择", "OK" to "检查菜单更新", "BACK" to "返回"),
            SettingsHints.hints("检查菜单更新"),
        )
        assertEquals("确定", SettingsHints.hints("  ").first { it.first == "OK" }.second)
        // vc32（G-10）：设置页顶栏焦点统一「方向键 停留切换 · ↓ 设置项 · BACK 返回」
        assertEquals(
            HintBarSpec.navHints("设置项"),
            SettingsHints.hints(SettingsHints.OK_DEFAULT, SettingsHints.ZONE_NAV),
        )
        // 首页顶栏焦点同样走统一规范（除搜索页外全站一致）
        assertEquals(HintBarSpec.navHints("看菜品"), HomeContent.hintHints(HomeContent.navTag("catalog")))

        // 技巧：正文只提示滚动阅读；焦点在「‹ 返回」时补 OK 说明
        assertTrue(TipHints.hints(TipHints.ZONE_BODY).none { it.first == "OK" })
        assertEquals("返回上一页", TipHints.hints(TipHints.ZONE_BACK).first { it.first == "OK" }.second)
    }

    // ------------------------------------------------------------ 收藏 / 最近 刷新不闪骨架

    // ------------------------------------------------------------ vc30：清空收藏文案 / 空态提示条不残留卡片键位

    @Test
    fun vc30ClearFavoritesCopyIsSingularFriendly() {
        // QA-VC28-12：N == 1 不说「全部 1 道」，与「清空最近观看」弹窗同句式「将删除 …，操作不可撤销。」
        assertEquals("将删除 1 道收藏，操作不可撤销。", SettingsActivity.clearFavoritesMessage(1))
        assertEquals("将删除全部 3 道收藏，操作不可撤销。", SettingsActivity.clearFavoritesMessage(3))
        assertEquals("将删除全部 12 道收藏，操作不可撤销。", SettingsActivity.clearFavoritesMessage(12))
        for (n in listOf(1, 2, 12)) {
            val msg = SettingsActivity.clearFavoritesMessage(n)
            assertFalse("N=$n 不应出现「全部 1 道」", msg.contains("全部 1 道"))
            assertTrue("N=$n 正文以「操作不可撤销。」收尾", msg.endsWith("操作不可撤销。"))
            if (n == 1) assertFalse("N=1 不说「全部」", msg.contains("全部"))
            if (n > 1) assertTrue("N>1 用「全部 N 道收藏」", msg.contains("全部 $n 道收藏"))
        }
        val settings = src("SettingsActivity.kt")
        assertTrue("设置页清空收藏弹窗走单复数友好文案", settings.contains("message = clearFavoritesMessage(store.favoriteCount())"))
        assertFalse("设置页不再硬编码「将删除全部 ${'$'}{store.favoriteCount()} 道收藏」", settings.contains("将删除全部 \${store.favoriteCount()} 道收藏"))
        // 标题 / 按钮 / 默认焦点「取消」/ 关闭回触发按钮 均不变
        assertTrue(
            settings.contains("title = \"清空收藏？\"") && settings.contains("confirmText = \"清空\"") &&
                settings.contains("cancelText = \"取消\""),
        )
        assertTrue(
            "清空最近观看弹窗句式保持（vc32 G-14：将删除 N 道…，量词统一「道」）",
            settings.contains("message = \"将删除 \${store.recentCount()} 道最近观看记录，操作不可撤销。\""),
        )
        val dialog = src("ui/TvConfirmDialog.kt")
        assertTrue("弹窗默认焦点仍在「取消」", dialog.contains("setOnShowListener { (if (focusConfirm) confirmButton else cancelButton).requestFocus() }"))
        assertTrue("弹窗关闭后焦点回触发按钮", dialog.contains("setOnDismissListener { restoreOpenerFocus() }") && dialog.contains("opener.requestFocus()"))

        // 收藏 / 最近页的清空弹窗同规则（N == 1 / N > 1 两例）
        assertEquals("将删除 1 道收藏，操作不可撤销。", CollectionActivity.clearFavoritesMessage(1))
        assertEquals("将删除全部 5 道收藏，操作不可撤销。", CollectionActivity.clearFavoritesMessage(5))
        assertEquals("将删除 1 道最近观看记录，操作不可撤销。", CollectionActivity.clearRecentMessage(1))
        assertEquals("将删除全部 5 道最近观看记录，操作不可撤销。", CollectionActivity.clearRecentMessage(5))
        val collection = src("CollectionActivity.kt")
        assertTrue(
            "收藏 / 最近页清空弹窗走单复数友好文案",
            collection.contains("message = clearFavoritesMessage(store.favoriteCount())") &&
                collection.contains("message = clearRecentMessage(store.recentCount())"),
        )
        assertFalse(collection.contains("将删除全部 \${store.favoriteCount()} 道收藏"))
        assertFalse(collection.contains("将删除全部 \${store.recentCount()} 条最近观看记录"))
    }

    @Test
    fun vc30EmptyCollectionHintsDropCardKeys() {
        // QA-VC28-13：空态（收藏 / 最近）提示条不得残留卡片键位（长按 OK / OK 查看详情 / ▼ 继续加载）
        // 非空列表：区域原样保留（网格 = 卡片键位、空态按钮 = 回推荐、顶栏 = 导航）
        assertEquals(CollectionHints.ZONE_GRID, CollectionHints.effectiveZone(CollectionHints.ZONE_GRID, listEmpty = false))
        assertEquals(CollectionHints.ZONE_EMPTY, CollectionHints.effectiveZone(CollectionHints.ZONE_EMPTY, listEmpty = false))
        assertEquals(CollectionHints.ZONE_NAV, CollectionHints.effectiveZone(CollectionHints.ZONE_NAV, listEmpty = false))

        // 空态：网格 / 顶栏（vc31 P-001：空列表没有菜品，「↓ 看菜品」误导）
        // 一律折算成空态提示，不含卡片键位
        for (raw in listOf(CollectionHints.ZONE_GRID, CollectionHints.ZONE_NAV)) {
            val zone = CollectionHints.effectiveZone(raw, listEmpty = true)
            assertEquals("空态时区域 $raw 折算成 ZONE_EMPTY", CollectionHints.ZONE_EMPTY, zone)
            for (favorites in listOf(true, false)) {
                for (hasMore in listOf(true, false)) {
                    val hints = CollectionHints.hints(zone, hasMore, favorites)
                    assertTrue("空态提示非空", hints.isNotEmpty())
                    assertTrue("空态键 / 文案都不为空", hints.all { it.first.isNotBlank() && it.second.isNotBlank() })
                    assertEquals("空态 OK = 回推荐", "回推荐", hints.first { it.first == "OK" }.second)
                    assertEquals("空态提示只剩两条（OK 回推荐 / BACK 返回）", 2, hints.size)
                    assertFalse("空态不得残留「长按 OK」", hints.any { it.first == "长按 OK" })
                    assertFalse("空态不得残留「▼ 继续加载」", hints.any { it.first == "▼" })
                    assertFalse("空态不得出现「查看详情」/「收藏」卡片语义", hints.any { it.second.contains("查看详情") || it.second.contains("收藏") })
                }
            }
        }
        // 非空列表的顶栏区走 vc32（G-10）统一导航文案（方向键 停留切换 / ↓ 看菜品 / BACK 返回）
        assertEquals(
            HintBarSpec.navHints("看菜品"),
            CollectionHints.hints(CollectionHints.ZONE_NAV, hasMore = true, favorites = true),
        )
        // 满态网格才出现卡片键位
        val favFull = CollectionHints.hints(
            CollectionHints.effectiveZone(CollectionHints.ZONE_GRID, listEmpty = false),
            hasMore = true,
            favorites = true,
        )
        assertEquals("方向键" to "浏览 / 选择", favFull.first { it.first == "方向键" })
        assertEquals("OK" to "查看详情", favFull.first { it.first == "OK" })
        assertEquals("长按 OK" to "取消收藏", favFull.first { it.first == "长按 OK" })
        assertTrue(favFull.any { it.first == "▼" })

        // 源码级：焦点区域 / 提示条刷新都先折算空态，列表变空 / 变满后 refresh 同步一次
        val collection = src("CollectionActivity.kt")
        assertTrue(
            "zoneOf 经 effectiveZone 折算，空列表按空态判定",
            collection.contains("private fun isListEmpty(): Boolean") &&
                collection.contains("private fun zoneOf(view: View?): Int = CollectionHints.effectiveZone(") &&
                collection.contains("isListEmpty(),"),
        )
        assertTrue(
            "提示条刷新按真实焦点区折算（空态不残留卡片键位）",
            collection.contains("val zone = zoneOverride ?: zoneOf(currentFocus)") &&
                collection.contains("CollectionHints.hints(zone, hasMore, isFavorites)"),
        )
        assertTrue(
            "空 ↔ 满切换后 refresh 按真实焦点区刷新提示条",
            collection.contains("updateHintBar()") &&
                collection.contains("private fun zoneOf(view: View?): Int = CollectionHints.effectiveZone("),
        )
        assertTrue("空态主按钮映射 ZONE_EMPTY", collection.contains("view === emptyAction -> CollectionHints.ZONE_EMPTY"))
        assertTrue(
            "换模式重建内容时区域绑定真实布局（顶栏在 → NAV，不写死 ZONE_GRID）",
            collection.contains("hintZone = CollectionHints.initialZone(hasNav = nav != null, listEmpty = false)"),
        )
    }

    @Test
    fun vc31EmptyFavoritesHintsOnNavTabMatchRecentEmptyHints() {
        // P-001：收藏页空态、焦点在顶栏「收藏」tab 时，提示条不得再含卡片键位「↓ 看菜品」，
        // 且与同条件下的最近页空态提示一致（OK 回推荐 / BACK 返回）
        assertEquals(
            "空态顶栏焦点折算成 ZONE_EMPTY",
            CollectionHints.ZONE_EMPTY,
            CollectionHints.effectiveZone(CollectionHints.ZONE_NAV, listEmpty = true),
        )
        val allZones = listOf(
            CollectionHints.ZONE_GRID,
            CollectionHints.ZONE_NAV,
            CollectionHints.ZONE_EMPTY,
        )
        for (zone in allZones) {
            val effective = CollectionHints.effectiveZone(zone, listEmpty = true)
            assertEquals("空态时区域 $zone 折算成 ZONE_EMPTY", CollectionHints.ZONE_EMPTY, effective)
            for (favorites in listOf(true, false)) {
                for (hasMore in listOf(true, false)) {
                    val hints = CollectionHints.hints(effective, hasMore, favorites)
                    assertFalse("收藏=$favorites 空态不得出现卡片键位「看菜品」", hints.any { it.second.contains("看菜品") })
                    assertFalse("收藏=$favorites 空态不得出现「↓」键", hints.any { it.first == "↓" })
                    assertFalse("收藏=$favorites 空态不得出现「收藏」卡片键位", hints.any { it.second.contains("收藏") })
                    assertFalse("收藏=$favorites 空态不得出现「查看详情」卡片键位", hints.any { it.second.contains("查看详情") })
                    assertFalse("收藏=$favorites 空态不得出现「清空列表」栏头键位", hints.any { it.second.contains("清空列表") })
                    assertEquals(
                        "空态提示 = OK 回推荐 / BACK 返回",
                        listOf("OK" to "回推荐", "BACK" to "返回"),
                        hints,
                    )
                }
            }
        }
        // 收藏空态与最近空态（同为顶栏焦点）文案完全一致
        val favEmpty = CollectionHints.hints(
            CollectionHints.effectiveZone(CollectionHints.ZONE_NAV, listEmpty = true),
            hasMore = true,
            favorites = true,
        )
        val recentEmpty = CollectionHints.hints(
            CollectionHints.effectiveZone(CollectionHints.ZONE_NAV, listEmpty = true),
            hasMore = true,
            favorites = false,
        )
        assertEquals(favEmpty, recentEmpty)
        // 源码级：空态折算不再对顶栏导航区豁免
        val collection = src("CollectionActivity.kt")
        assertTrue(
            "effectiveZone 空态统一折算成 ZONE_EMPTY（含顶栏导航区）",
            collection.contains("if (listEmpty) ZONE_EMPTY else zone"),
        )
        assertFalse("effectiveZone 不再对 ZONE_NAV 豁免空态折算", collection.contains("listEmpty && zone != ZONE_NAV"))
    }

    @Test
    fun collectionListDiffSkipsUnchangedResubmit() {
        val recipes = repo.allRecipes().take(3)
        val subs = recipes.mapIndexed { index, recipe -> recipe.uid to CardSubtitle("副 $index") }.toMap()
        val keys = CollectionListDiff.keys(recipes, subs)
        assertEquals(3, keys.size)
        assertTrue("同样输入 → 同样签名", CollectionListDiff.isUnchanged(keys, CollectionListDiff.keys(recipes, subs)))
        assertFalse("顺序变化 → 视为变化", CollectionListDiff.isUnchanged(keys, keys.reversed()))
        // 副信息变了（如「看过 · 刚刚」→「看过 · 3 分钟前」）→ 视为变化
        val changedSubs = subs.toMutableMap().apply { put(recipes[0].uid, CardSubtitle("看过 · 3 分钟前")) }
        assertFalse(CollectionListDiff.isUnchanged(keys, CollectionListDiff.keys(recipes, changedSubs)))
        // 少了一项（取消收藏）→ 视为变化
        assertFalse(CollectionListDiff.isUnchanged(keys, CollectionListDiff.keys(recipes.drop(1), subs)))
        // 空 → 空：一致（不重复提交空列表）
        assertTrue(CollectionListDiff.isUnchanged(emptyList(), CollectionListDiff.keys(emptyList(), emptyMap())))
        // 缺副信息也能生成稳定签名
        assertEquals(
            CollectionListDiff.key(recipes[0].uid, ""),
            CollectionListDiff.keys(listOf(recipes[0]), emptyMap())[0],
        )
    }

    // ------------------------------------------------------------ §1 / §5 / §6 源码级护栏

    @Test
    fun catalogPageUsesTopNavAndCategoryChips() {
        // 顶栏导航契约（WA 的 TopNavBar）：内容从 52 设计 dp 起，5 个 tab 各对应一页
        assertEquals(52f, TopNavBar.CONTENT_TOP_DP)
        assertEquals(TopNavTab.CATALOG, TopNavTab.fromKey("catalog"))
        val catalog = src("CatalogActivity.kt")
        // 去左侧大分类栏 → 公共顶栏（当前 tab = 分类）
        assertTrue("分类页接公共顶栏（当前 tab = 分类）", catalog.contains("attachTopNav(") && catalog.contains("currentTab = TopNavTab.CATALOG"))
        assertTrue("顶栏 5 个 tab 都有路由", catalog.contains("TopNavTab.RECOMMEND ->") && catalog.contains("TopNavTab.FAVORITES ->") &&
            catalog.contains("TopNavTab.RECENT ->") && catalog.contains("TopNavTab.SEARCH ->"))
        assertFalse("不再有左侧分类侧栏（sidebarItem）", catalog.contains("Widgets.sidebarItem("))
        assertFalse("不再有侧栏分区标题 sectionLabel", catalog.contains("sectionLabel("))
        assertFalse("不再有侧栏宽度常量", catalog.contains("SIDEBAR_WIDTH_DP"))
        // 内容从顶栏下方起、左右 40 设计 dp
        assertTrue("内容顶距跟顶栏（CONTENT_TOP_DP，缺失退 SAFE_TOP_DP）", catalog.contains("TopNavBar.CONTENT_TOP_DP else TvActivity.SAFE_TOP_DP"))
        assertTrue("内容左右 40 设计 dp 安全边距", catalog.contains("setDesignPadding(TopNavBar.SIDE_INSET_DP, 0f, TopNavBar.SIDE_INSET_DP, 0f)"))
        // vc28 左列 10 个分类磁贴（84 设计 dp 水彩图标 + 宋体 600 16 设计 sp 名称 + 黑体 11 设计 sp 件数）
        assertTrue("左列 10 个分类磁贴（CategoryTileView + buildCategoryTiles）", catalog.contains("CategoryTileView(this, cat.key)") && catalog.contains("buildCategoryTiles()"))
        assertTrue("磁贴列宽 136 设计 dp / 列间距 12 设计 dp", CatalogActivity.TILE_COLUMN_WIDTH_DP == 136f && CatalogActivity.TILE_COLUMN_GAP_DP == 12f)
        assertTrue(
            "磁贴 = 84 设计 dp 图标 + 宋体 600 16 名称 + 黑体 11 件数",
            catalog.contains("ICON_DP = 84f") && catalog.contains("Fonts.serifSemiBold(context)") &&
                catalog.contains("NAME_SP = 16f") && catalog.contains("COUNT_SP = 11f"),
        )
        assertTrue(
            "vc29 图标完整不切边：FIT_CENTER + 84 框内四周 4 设计 dp 内边距（ICON_INSET_DP）",
            catalog.contains("scaleType = ImageView.ScaleType.FIT_CENTER") &&
                catalog.contains("ICON_INSET_DP = 4f") &&
                catalog.contains("setDesignPadding(ICON_INSET_DP, ICON_INSET_DP, ICON_INSET_DP, ICON_INSET_DP)"),
        )
        assertTrue(
            "当前分类 = 1 设计 dp 朱砂竖杠 + 名称转朱砂",
            catalog.contains("R.color.cinnabar") &&
                catalog.contains("bar.visibility = if (selected) View.VISIBLE else View.INVISIBLE") &&
                catalog.contains("if (selected) R.color.cinnabar else R.color.t_1"),
        )
        assertTrue(
            "磁贴 ↑↓ 走 10 类（跳过置灰）；最上 ↑ → 顶栏；→ 进网格；OK = 切换分类",
            catalog.contains("onTileKey(") && catalog.contains("CatalogTiles.neighbor(order, key, -1, categoryTotals)") &&
                catalog.contains("CatalogTiles.neighbor(order, key, +1, categoryTotals)") &&
                catalog.contains("topNav?.focusTab(TopNavTab.CATALOG) ?: true") &&
                catalog.contains("tile.setOnClickListener") && catalog.contains("selectCategory(cat.key)"),
        )
        assertTrue(
            "10 类 ↔ ic_cat_* 水彩图标映射（CatalogTiles）",
            catalog.contains("R.drawable.ic_cat_huncai") && catalog.contains("R.drawable.ic_cat_tianpin") &&
                catalog.contains("CatalogTiles.iconRes(name)"),
        )
        assertTrue("分类按 CATEGORY_ORDER（vc28 磁贴序）排", catalog.contains("sortedBy { CatalogChips.orderIndex(it.nameZh) }"))
        // 右列：筛选 chips（纸白底 + 1px rule_card 圆角 4 设计 dp；选中 = 朱砂细框 + 朱砂字）+ 3 列网格
        assertTrue(
            "筛选 chip vc28 样式（paper_frame + rule_card + 圆角 4 + 选中朱砂，走 FocusVisual.chipStates）",
            catalog.contains("R.color.paper_frame") && catalog.contains("R.color.rule_card") &&
                catalog.contains("CHIP_RADIUS_DP = 4f") &&
                catalog.contains("FocusVisual.chipStates("),
        )
        assertTrue("网格 3 列（vc28 大卡）", ContinuousRecipeGrid.COLUMNS == 3 && src("ui/ContinuousRecipeGrid.kt").contains("const val COLUMNS = 3"))
        // 筛选 chips：带命中数 + 无结果置灰 / 不可聚焦 / 跳过焦点
        assertTrue("每个分类都重新算 chip 命中数", catalog.contains("chipCounts = CatalogChips.counts(base)"))
        assertTrue("chip 文案 = 标签 + 命中数", catalog.contains("val label = CatalogChips.label(f, count)"))
        assertTrue("无结果 chip 不可点", catalog.contains("chip.isEnabled = available"))
        assertTrue("无结果 chip 不可聚焦（方向键跳过）", catalog.contains("chip.isFocusable = available"))
        assertTrue("无结果 chip 置灰", catalog.contains("chip.alpha = if (available) 1f else CHIP_DISABLED_ALPHA"))
        assertTrue("chip 行边界按可用项判定", catalog.contains("CatalogChips.firstAvailable(chipCounts)") && catalog.contains("CatalogChips.lastAvailable(chipCounts)"))
        assertTrue("无结果时焦点跳过置灰 chip", catalog.contains("CatalogChips.focusOrder(filter, chipCounts)"))
        assertTrue("无结果提示文案说明是筛选把结果筛空", catalog.contains("emptyText.text = CatalogChips.emptyText(filter, base.size)"))
        // 几何邻接：顶栏 ↓ 当前分类磁贴；磁贴 ↑↓ 走 10 类 / → 网格；筛选 chip ↑ 磁贴 / ↓ 网格；网格 ↑ 筛选 chip / ← 磁贴
        assertTrue(
            "顶栏 tab 监听方向键，↓ → 当前分类磁贴",
            catalog.contains("nav?.tabViews()?.forEach") && catalog.contains("tab.setOnKeyListener") &&
                catalog.contains("if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) return focusSelectedCategoryTile()"),
        )
        assertTrue("筛选 chip ↑ → 当前分类磁贴", catalog.contains("KeyEvent.KEYCODE_DPAD_UP -> focusSelectedCategoryTile()"))
        assertTrue("网格首行 ↑ → 当前筛选 chip", catalog.contains("grid.onUpFromFirstRow = { focusSelectedChip() }"))
        assertTrue("网格行首 ← → 当前分类磁贴", catalog.contains("grid.onLeftEdge = { focusSelectedCategoryTile() }"))
        assertTrue("磁贴列可纵向滚动 + 焦点磁贴滚动入视口带余量", catalog.contains("categoryScroll = object : ScrollView(this)") && catalog.contains("TILE_SCROLL_PAD_DP"))
        assertTrue(
            "vc29/vc32（G-04）磁贴列常显极细滚动指示（2 设计 dp 浅褐 rule_main 滑块，不淡出）+ 底部 ≥8 设计 dp 留白 + 右侧 8 设计 dp 间隙",
            catalog.contains("isScrollbarFadingEnabled = false") &&
                catalog.contains("setScrollBarStyle(View.SCROLLBARS_INSIDE_OVERLAY)") &&
                catalog.contains("setScrollBarSize(dp(TILE_SCROLLBAR_SIZE_DP).coerceAtLeast(2))") &&
                catalog.contains("setVerticalScrollbarThumbDrawable(Shapes.roundRect(color(R.color.rule_main)") &&
                catalog.contains("TILE_SCROLLBAR_SIZE_DP = 2f") &&
                catalog.contains("TILE_LIST_BOTTOM_PAD_DP = 10f") &&
                catalog.contains("TILE_SCROLLBAR_GAP_DP = 8f") &&
                catalog.contains("rightMargin = dp(TILE_SCROLLBAR_GAP_DP)") &&
                catalog.contains("setPadding(0, dp(TILE_ROW_PAD_V_DP), 0, dp(TILE_LIST_BOTTOM_PAD_DP))"),
        )
        // 提示条 / 页名 / 深链入口保持不变
        assertTrue(
            "提示条随焦点区域切换（vc32：按真实焦点区计算）",
            catalog.contains("addOnGlobalFocusChangeListener") && catalog.contains("CatalogHints.hints(zone, hasMore)"),
        )
        assertTrue("右侧页名已去掉离线字样", catalog.contains("HINT_RIGHT = \"\""))
        assertTrue("深链 / 首页场景初始筛选入口保留", catalog.contains("fun intent(context: Context, categoryKey: String? = null, filter: RecipeFilter? = null)") &&
            catalog.contains("EXTRA_FILTER") && catalog.contains("RecipeFilter.fromKey(reqFilter)"))

        // §9 小配套：顶栏停留即切换（TopNavBar 去抖）+ 回首页把焦点交给「推荐」tab + 用默认 autoFocusCurrentTab（不额外调 focus）
        assertEquals("WB 的 MainActivity.EXTRA_FOCUS_NAV_TAB 常量名", "focus_nav_tab", MainActivity.EXTRA_FOCUS_NAV_TAB)
        assertTrue(
            "分类页切回「推荐」带 EXTRA_FOCUS_NAV_TAB（首页焦点停在顶栏 tab）",
            catalog.contains("putExtra(MainActivity.EXTRA_FOCUS_NAV_TAB, true)"),
        )
        assertTrue("attachTopNav 用默认 autoFocusCurrentTab（页面不额外调 focus）", !catalog.contains("autoFocusCurrentTab"))
        // §10（vc18 P1-1）：从顶栏停留切换进入后焦点留在当前 tab（分类），不自动聚焦首卡；↓ 再进内容（分类 chips / 筛选 / 网格）
        assertTrue("首次进入焦点留当前 tab（TopNavBar.focusTab(CATALOG)）", catalog.contains("topNav?.focusTab(TopNavTab.CATALOG) ?: false"))
        assertTrue("数据加载后走 focusCurrentNavTabOrGrid()", catalog.contains("focusCurrentNavTabOrGrid()"))
        val catalogLoadPath = catalog.substring(catalog.indexOf("buildContent()"), catalog.indexOf("onFailure"))
        assertTrue(
            "首次加载后不再自动聚焦首卡（改落顶栏当前 tab）",
            catalogLoadPath.contains("focusCurrentNavTabOrGrid()") && !catalogLoadPath.contains("focusFirstCardOrChip()"),
        )
        assertTrue("顶栏 tab 按 ↓ 仍可达分类磁贴 / 筛选 / 网格", catalog.contains("if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) return focusSelectedCategoryTile()"))
        // 透明顶栏不透字（§9-1）：内容整体从顶栏下方 CONTENT_TOP_DP 起，网格只在自己的裁剪区内滚动
        assertTrue("内容顶距跟顶栏起（top = contentTopInsetDp()）", catalog.contains("top = contentTopInsetDp()"))
        val topNavSrc = src("ui/TopNavBar.kt")
        assertTrue("顶栏默认 autoFocusCurrentTab = true（WA 契约）", topNavSrc.contains("autoFocusCurrentTab: Boolean = true"))
        assertTrue("顶栏实底遮挡（§9-1）", topNavSrc.contains("NavBarSolidDrawable") && topNavSrc.contains("elevation = UiScale.dpf(BAR_ELEVATION_DP)"))
        assertTrue(
            "vc26：顶栏去掉 dwell，焦点进入 tab 立即切页（无 postDelayed / SWITCH_DELAY_MS = 0）",
            topNavSrc.contains("const val SWITCH_DELAY_MS = 0L") && !topNavSrc.contains("postDelayed("),
        )
        assertTrue(
            "网格裁剪到自身边界（滚动不盖 chips / 不进入顶栏区域）",
            src("ui/ContinuousRecipeGrid.kt").contains("recyclerView.clipChildren = true"),
        )
    }

    @Test
    fun collectionAndSettingsPagesUseTopNav() {
        val collection = src("CollectionActivity.kt")
        assertTrue("收藏 / 最近页接公共顶栏，当前 tab 随模式", collection.contains("attachTopNav(") && collection.contains("currentTab = navTab"))
        assertTrue("收藏页 tab = FAVORITES / 最近页 tab = RECENT", collection.contains("if (isFavorites) TopNavTab.FAVORITES else TopNavTab.RECENT"))
        assertTrue("去掉了返回胶囊（顶栏已取代）", !collection.contains("Widgets.backPill("))
        assertTrue(
            "vc28/vc32/vc44 栏头「已收藏 · N 道」/「最近观看 · N 道」+ MENU 清空提示文本（无清空按钮）",
            collection.contains("titleView") && collection.contains("clearHintView") &&
                !collection.contains("clearBtn") &&
                collection.contains("CollectionHeader.title(isFavorites, items.size)") &&
                collection.contains("Fonts.serifSemiBold(this)") &&
                CollectionHeader.title(true, 7) == "已收藏 · 7 道" &&
                CollectionHeader.title(false, 7) == "最近观看 · 7 道",
        )
        assertTrue(
            "vc28/vc32 栏头细双线（WA 的 TvSurfaces.doubleRuleH）+ 朱砂序号「壹」（去掉孤立竖杠）",
            collection.contains("TvSurfaces.doubleRuleH(this@CollectionActivity)") && collection.contains("R.color.cinnabar"),
        )
        assertTrue(
            "vc32（G-14）栏头 = 朱砂序号「壹」（宋体 700）+ 宋体标题，去掉孤立竖杠 headBar",
            CollectionHeader.ORDINAL == "壹" &&
                collection.contains("textView(CollectionHeader.ORDINAL, HEAD_ORDINAL_SP, color(R.color.cinnabar))") &&
                collection.contains("headOrdinal.typeface = Fonts.serifBold(this)") &&
                collection.contains("HEAD_ORDINAL_SP = 18f") &&
                !collection.contains("headBar"),
        )
        assertTrue(
            "vc28/vc32 空态 = 48 设计 dp 印章 + 系统无衬线副文案（t_2 / 13 设计 sp，G-07 不用 ZCOOL）+ 墨底主按钮「回推荐」",
            collection.contains("R.drawable.seal_shi") && collection.contains("emptySeal") &&
                collection.contains("EMPTY_SEAL_DP = 48f") &&
                !collection.contains("Fonts.tagline(this@CollectionActivity)") &&
                collection.contains("emptySub = textView(\"\", EMPTY_SUB_SP, color(R.color.t_2))") &&
                collection.contains("EMPTY_SUB_SP = 13f") &&
                collection.contains("EMPTY_ACTION_LABEL"),
        )
        assertTrue(
            "vc29 空态印章完整不贴边：FIT_CENTER + 2 设计 dp 内边距（EMPTY_SEAL_INSET_DP）",
            collection.contains("scaleType = ImageView.ScaleType.FIT_CENTER") &&
                collection.contains("EMPTY_SEAL_INSET_DP = 2f") &&
                collection.contains("setDesignPadding(EMPTY_SEAL_INSET_DP, EMPTY_SEAL_INSET_DP, EMPTY_SEAL_INSET_DP, EMPTY_SEAL_INSET_DP)"),
        )
        assertTrue("内容顶距跟顶栏", collection.contains("TopNavBar.CONTENT_TOP_DP else TvActivity.SAFE_TOP_DP"))
        assertTrue("内容左右 40 设计 dp", collection.contains("setDesignPadding(TopNavBar.SIDE_INSET_DP, 0f, TopNavBar.SIDE_INSET_DP, 0f)"))
        assertTrue("清空 / 顶栏 ↓ 回内容（记忆卡片 / 空态按钮）", collection.contains("focusGridOrEmpty()"))
        assertTrue("网格首行 ↑ 回顶栏当前 tab", collection.contains("grid.onUpFromFirstRow = { topNav?.focusTab(navTab) ?: false }"))
        assertTrue("内容没变就不重复提交（不闪骨架）", collection.contains("if (!CollectionListDiff.isUnchanged(submittedKeys, keys))"))
        assertTrue("提交签名 = uid + 副信息", collection.contains("CollectionListDiff.keys(items, subs)"))
        assertTrue(
            "提示条随焦点区域切换（vc32：按真实焦点区折算，不残留卡片键位）",
            collection.contains("addOnGlobalFocusChangeListener") &&
                collection.contains("private fun zoneOf(view: View?): Int = CollectionHints.effectiveZone(") &&
                collection.contains("CollectionHints.hints(zone, hasMore, isFavorites)"),
        )
        assertTrue("取消收藏后焦点落在原位置", collection.contains("restoreFocusOrEmpty(indexBefore)"))
        assertTrue("空列表时隐藏栏头 MENU 提示文本", collection.contains("CollectionMenuClear.shouldShowHint(hasItems)"))
        assertTrue("右侧页名仍走 hintRightText()", collection.contains("hintRightText()"))
        // §9 小配套：顶栏切回「推荐」带 EXTRA_FOCUS_NAV_TAB；空态「去逛逛」回首页走默认焦点；用默认 autoFocusCurrentTab
        assertTrue("顶栏切回首页走 goHome(focusNavTab = true)", collection.contains("TopNavTab.RECOMMEND -> goHome(focusNavTab = true)"))
        assertTrue("goHome 带 MainActivity.EXTRA_FOCUS_NAV_TAB", collection.contains("if (focusNavTab) target.putExtra(MainActivity.EXTRA_FOCUS_NAV_TAB, true)"))
        assertTrue("空态「去逛逛」回首页不带 extra（默认焦点＝看做法）", collection.contains("emptyAction.setOnClickListener { goHome(focusNavTab = false) }"))
        assertTrue("收藏 / 最近页 attachTopNav 用默认 autoFocusCurrentTab", !collection.contains("autoFocusCurrentTab"))
        // §10（vc18 P1-1）：从顶栏停留切换进入后焦点留在当前 tab（收藏 / 最近），不自动聚焦首卡；↓ 再进内容
        assertTrue("首次进入焦点留当前 tab（TopNavBar.focusTab(navTab)）", collection.contains("topNav?.focusTab(navTab) ?: false"))
        assertTrue("默认焦点先落顶栏当前 tab", collection.contains("if (focusCurrentNavTab()) return"))
        assertTrue("顶栏 tab 按 ↓ 仍可达内容（网格 / 空态按钮）", collection.contains("if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) return focusGridOrEmpty()"))
        assertTrue("清空后聚焦空态「去逛逛」", collection.contains("focusAfterClear()"))
        // vc32（G-05 / G-14）：4 列紧凑网格 + 空态收起 gridHost（真正垂直居中）+ 空态隐藏「清空」
        assertTrue(
            "vc32（G-05）收藏 / 最近网格 4 列紧凑（v0.5.1 §6）",
            CollectionActivity.GRID_COLUMNS == 4 &&
                collection.contains("columns = GRID_COLUMNS") &&
                ContinuousRecipeGrid.COLUMNS == 3,
        )
        assertTrue(
            "vc32（G-14）空态把网格容器一起收起（不再与空态同权重各占一半、重心沉到下半屏）",
            collection.contains("gridHost.visibility = View.GONE") && collection.contains("gridHost.visibility = View.VISIBLE"),
        )
        assertTrue(
            "vc32/vc44 空态隐藏右上 MENU 清空提示文本（无清空按钮）",
            collection.contains("clearHintView.visibility = if (CollectionMenuClear.shouldShowHint(hasItems)) View.VISIBLE else View.GONE") &&
                !collection.contains("clearBtn"),
        )

        val settings = src("SettingsActivity.kt")
        // P0-3（vc18）：设置页顶栏 currentTab = null（WA 的 TopNavBar 可空）→ 5 tab 无高亮、无 tab 焦点环、不自动聚焦任何 tab
        assertTrue("设置页接公共顶栏且无当前 tab（currentTab = null）", settings.contains("attachTopNav(") && settings.contains("currentTab = null"))
        assertTrue("设置页不再把任何 tab 手工标成选中", !settings.contains("isSelected = false"))
        assertTrue("设置页顶栏契约：currentTab 可空 + clearCurrentTab", src("ui/TopNavBar.kt").contains("fun setCurrentTab(tab: TopNavTab?)"))
        assertTrue("可空 currentTab 不参与自动聚焦", src("ui/TopNavBar.kt").contains("autoFocusCurrentTab && initialTab != null"))
        assertTrue("设置页不再放返回胶囊", !settings.contains("Widgets.backPill("))
        assertTrue("顶栏第 5 项 tab 路由齐全", settings.contains("TopNavTab.RECOMMEND ->") && settings.contains("TopNavTab.SEARCH ->"))
        assertTrue("内容顶距跟顶栏", settings.contains("TopNavBar.CONTENT_TOP_DP else TvActivity.SAFE_TOP_DP"))
        assertTrue("设置提示条随焦点区域 / 按钮更新", settings.contains("SettingsHints.hints(okLabelFor(null))") &&
            settings.contains("SettingsHints.hints(okLabelFor(view), zone)") && settings.contains("updateHintBarFor(newFocus)"))
        assertTrue("顶栏 ↔ 设置项焦点链（顶栏 ↓ 内容首项 / 首项 ↑ 顶栏锚点）", settings.contains("wireNavFocus(first)") && settings.contains("first.nextFocusUpId = upId"))
        assertTrue("初始焦点仍落在检查菜单更新", settings.contains("checkUpdateBtn.post { if (currentFocus == null) checkUpdateBtn.requestFocus() }"))
        assertTrue("设置页切回「推荐」带 EXTRA_FOCUS_NAV_TAB", settings.contains("putExtra(MainActivity.EXTRA_FOCUS_NAV_TAB, true)"))
        assertTrue("设置页 attachTopNav 用默认 autoFocusCurrentTab", !settings.contains("autoFocusCurrentTab"))

        val tip = src("TipActivity.kt")
        assertTrue("技巧提示条随焦点切换", tip.contains("TipHints.hints(hintZone)") && tip.contains("addOnGlobalFocusChangeListener"))
        assertTrue("技巧页仍用统一返回胶囊", tip.contains("Widgets.backPill(this)"))

        val hint = src("ui/HintBarView.kt")
        assertTrue("提示条文案不变时不重建子 View", hint.contains("if (signature == lastSignature) return"))
    }

    @Test
    fun loadingViewIsCenteredNotVertical() {
        // P0-2（vc18）：三页 + 技巧页的加载文字必须居中完整显示 —— 不再把 Gravity.CENTER(=17) 当 width 传进 frameParams
        for (name in listOf("CatalogActivity.kt", "CollectionActivity.kt", "SettingsActivity.kt", "TipActivity.kt")) {
            val text = src(name)
            assertTrue(
                "$name 加载页用 frameParams(gravity = Gravity.CENTER)",
                text.contains("root.addView(loadingView, frameParams(gravity = Gravity.CENTER))"),
            )
            assertFalse("$name 不应再写 frameParams(Gravity.CENTER)（把 gravity 当 width → 竖排被裁）", text.contains("frameParams(Gravity.CENTER)"))
            assertTrue(
                "$name loadingView 自身居中 + 左右安全边距（MATCH_PARENT 宽不贴边）",
                text.contains("loadingView") && text.contains("setDesignPadding(TvActivity.SAFE_SIDE_DP, 0f, TvActivity.SAFE_SIDE_DP, 0f)"),
            )
        }
        // 失败文案（main_status_failed）也走同一个居中 TextView：不再被窄宽度压成竖排
        val catalog = src("CatalogActivity.kt")
        assertTrue(
            "加载 / 失败文案共用居中 loadingView",
            catalog.contains("loadingView = textView(getString(R.string.main_status_loading), 14f, color(R.color.t_3)).apply {") &&
                catalog.contains("loadingView.text = getString("),
        )
    }

    @Test
    fun focusHasNoScaleAndGridUsesNormalSpacing() {
        // vc21/vc28：全站取消焦点放大 —— 域内焦点只留 3px 橙环 + 轻底，不再 scale；网格回到正常间距（列 / 行 12 设计 dp）
        val catalog = src("CatalogActivity.kt")
        assertTrue(
            "分类磁贴聚焦只留 ring + 暖杏圆角底（installFocusScale(1f)，走 FocusVisual.catalogTileStates，无 scale）",
            catalog.contains("installFocusScale(1f)") && codeOnly(catalog).contains("FocusVisual.catalogTileStates("),
        )
        assertFalse("分类页代码不再引用 TvRadii.FOCUS_SCALE", codeOnly(catalog).contains("TvRadii.FOCUS_SCALE"))
        for (name in listOf("CatalogActivity.kt", "CollectionActivity.kt", "SettingsActivity.kt", "TipActivity.kt")) {
            val code = codeOnly(src(name))
            assertFalse("$name 代码里不应有 scaleX / scaleY（vc21 取消焦点放大）", code.contains("scaleX") || code.contains("scaleY"))
            assertFalse("$name 代码里不应有 focusedScale =", code.contains("focusedScale ="))
            assertFalse("$name 代码里不应再出现 1.04", code.contains("1.04"))
        }
        // WA 公共层契约（vc21）：TvRadii.FOCUS_SCALE = 1.0、installFocusScale 不再缩放、FocusableCardView 默认 1.0
        assertTrue("TvRadii.FOCUS_SCALE = 1.0", src("ui/TvSurfaces.kt").contains("const val FOCUS_SCALE = 1.0f"))
        val ui = codeOnly(src("ui/Ui.kt"))
        assertTrue("installFocusScale 不再缩放（恒 scaleX = 1f）", ui.contains("scaleX = 1f") && !ui.contains(".scaleX(if (hasFocus)"))
        assertTrue("FocusableCardView 默认 focusedScale = 1.0f", src("ui/FocusableCardView.kt").contains("private val focusedScale: Float = 1.0f"))
        assertTrue("FocusableCardView 焦点缩放常量 = 1.0", FocusableCardView.FOCUS_SCALE == 1.0f)
        // 网格回到正常网格间距：列 / 行 12 设计 dp（8–16 区间），不再有「对称半列距 / halo」补偿
        assertEquals("网格行距 12 设计 dp", 12f, ContinuousRecipeGrid.ROW_GAP)
        assertEquals("网格列距 12 设计 dp", 12f, ContinuousRecipeGrid.COLUMN_GAP)
        assertTrue("列距 / 行距落在正常区间 8–16 设计 dp", ContinuousRecipeGrid.COLUMN_GAP in 8f..16f && ContinuousRecipeGrid.ROW_GAP in 8f..16f)
        assertEquals("网格顶部不再为放大留 padding", 0f, ContinuousRecipeGrid.GRID_PAD_TOP_DP)
        val grid = src("ui/ContinuousRecipeGrid.kt")
        assertFalse("不再有对称半列距 half 补偿", grid.contains("val half = UiScale.dp(COLUMN_GAP / 2f)") || grid.contains("outRect.set(half"))
        assertTrue(
            "列偏移按 1/4 gap 递增（等宽列 + 首末列贴内容边；vc32 G-05 按实例列数 cols 算）",
            grid.contains("val cols = columns") &&
                grid.contains("val left = gap * col / cols") && grid.contains("val right = gap * (cols - 1 - col) / cols"),
        )
        assertTrue("行距走 outRect 底部", grid.contains("outRect.set(left, 0, right, UiScale.dp(ROW_GAP))"))
        assertTrue("网格裁剪到自身边界（滚动不盖 chips）", grid.contains("recyclerView.clipChildren = true"))
        // 内容左右 40 设计 dp 安全边距不变（分类 / 收藏）
        assertTrue(
            "分类 / 收藏内容左右 40 设计 dp 安全边距不变",
            catalog.contains("setDesignPadding(TopNavBar.SIDE_INSET_DP, 0f, TopNavBar.SIDE_INSET_DP, 0f)") &&
                src("CollectionActivity.kt").contains("setDesignPadding(TopNavBar.SIDE_INSET_DP, 0f, TopNavBar.SIDE_INSET_DP, 0f)"),
        )
    }

    @Test
    fun settingsNeverAutoJumpsAndTabSwitchDoesNotStack() {
        // ---- vc22 P0（audit-1223 04-settings-700ms）：设置页打开后不得自己切回「推荐」 ----
        val settings = src("SettingsActivity.kt")
        // 1) 初始焦点稳落设置内容第一项「检查菜单更新」：同帧 post + 首帧布局后再校验拉回
        assertTrue(
            "初始焦点落检查菜单更新（post）",
            settings.contains("checkUpdateBtn.post { if (currentFocus == null) checkUpdateBtn.requestFocus() }"),
        )
        assertTrue(
            "首帧布局后再兜底：焦点为 null / 落在顶栏视图 → 拉回内容",
            settings.contains("pullFocusToContentOnFirstLayout()") &&
                settings.contains("OnGlobalLayoutListener") &&
                settings.contains("if (cur != null && !isNavView(cur))") &&
                settings.contains("if (checkUpdateBtn.requestFocus() && checkUpdateBtn.isFocused)"),
        )
        assertTrue("onResume 丢失焦点时也拉回内容", settings.contains("root.post { if (currentFocus == null) checkUpdateBtn.requestFocus() }"))
        // 2) 设置页任何代码都不把焦点送上 tab（不调 focusTab / focusSettings / requestFocus 到 tab）
        assertFalse("设置页不调 focusTab", codeOnly(settings).contains("focusTab("))
        assertFalse("设置页不调 focusSettings", settings.contains("focusSettings("))
        // 3) onNavTabSelected 只在 onSelect 回调里跑（没有程序化触发 / post 触发）
        assertTrue("顶栏回调只挂在 onSelect", settings.contains("onSelect = { tab -> onNavTabSelected(tab) }"))
        assertFalse("没有程序化调用 onNavTabSelected(TopNavTab.…)", settings.contains("onNavTabSelected(TopNavTab."))
        assertFalse("没有反射/直接调 onSelect", settings.contains("onSelect?.invoke") || settings.contains(".onSelect("))
        // 4) WA 侧门控契约：无真实用户方向键不触发 dwell；currentTab = null 不参与自动聚焦
        val nav = src("ui/TopNavBar.kt")
        assertTrue(
            "dwell 需最近真实用户方向键（USER_KEY_WINDOW_MS 门控）",
            nav.contains("USER_KEY_WINDOW_MS") && nav.contains("if (!hasRecentUserKey()) return"),
        )
        assertTrue("可空 currentTab 不参与自动聚焦", nav.contains("autoFocusCurrentTab && initialTab != null"))

        // ---- vc22 切页防堆栈：统一 TopNavBar.switchTab（CLEAR_TOP | SINGLE_TOP + startActivity + finish）----
        assertTrue(
            "switchTab 契约：CLEAR_TOP | SINGLE_TOP + startActivity + finish",
            nav.contains("FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP") &&
                nav.contains("activity.startActivity(target)") &&
                nav.contains("activity.finish()"),
        )
        val catalog = src("CatalogActivity.kt")
        assertTrue("分类页全部切页走 TopNavBar.switchTab", catalog.contains("TopNavTab.RECOMMEND -> TopNavBar.switchTab("))
        assertTrue(
            "分类页切收藏 / 最近 / 搜索走 switchTab + finish",
            catalog.contains("TopNavTab.FAVORITES -> TopNavBar.switchTab(this, CollectionActivity.intent(this, CollectionActivity.MODE_FAVORITES))") &&
                catalog.contains("TopNavTab.RECENT -> TopNavBar.switchTab(this, CollectionActivity.intent(this, CollectionActivity.MODE_RECENT))") &&
                catalog.contains("TopNavTab.SEARCH -> TopNavBar.switchTab(this, SearchActivity.intent(this, query = null))"),
        )
        assertTrue("分类页当前 tab no-op", catalog.contains("TopNavTab.CATALOG -> Unit"))
        assertTrue(
            "分类页回首页仍带 EXTRA_FOCUS_NAV_TAB",
            catalog.contains("Intent(this, MainActivity::class.java).putExtra(MainActivity.EXTRA_FOCUS_NAV_TAB, true)"),
        )
        assertFalse("分类页切页不再裸 startActivity", catalog.contains("startActivity(CollectionActivity.intent") || catalog.contains("startActivity(SearchActivity.intent"))

        assertTrue("设置页切页全部走 TopNavBar.switchTab", settings.contains("TopNavTab.RECOMMEND -> TopNavBar.switchTab(") &&
            settings.contains("TopNavTab.CATALOG -> TopNavBar.switchTab(this, CatalogActivity.intent(this, null))") &&
            settings.contains("TopNavTab.FAVORITES -> TopNavBar.switchTab(this, CollectionActivity.intent(this, CollectionActivity.MODE_FAVORITES))") &&
            settings.contains("TopNavTab.RECENT -> TopNavBar.switchTab(this, CollectionActivity.intent(this, CollectionActivity.MODE_RECENT))") &&
            settings.contains("TopNavTab.SEARCH -> TopNavBar.switchTab(this, SearchActivity.intent(this, query = null))"))
        assertFalse("设置页切页不再裸 startActivity（齿轮 / 设置入口除外）", settings.contains("startActivity(CatalogActivity.intent") || settings.contains("startActivity(SearchActivity.intent"))

        val collection = src("CollectionActivity.kt")
        assertTrue("收藏 / 最近切到分类、搜索走 switchTab", collection.contains("TopNavTab.CATALOG -> TopNavBar.switchTab(this, CatalogActivity.intent(this, null))") &&
            collection.contains("TopNavTab.SEARCH -> TopNavBar.switchTab(this, SearchActivity.intent(this, query = null))"))
        assertTrue("goHome 走 switchTab（回首页 = CLEAR_TOP|SINGLE_TOP + finish 本页）", collection.contains("private fun goHome(focusNavTab: Boolean)") &&
            collection.contains("TopNavBar.switchTab(this, target)"))
        assertTrue(
            "收藏 ↔ 最近：CLEAR_TOP | SINGLE_TOP 复用本实例 + onNewIntent 原地换模式（不叠栈）",
            collection.contains("override fun onNewIntent(intent: Intent)") &&
                collection.contains("intent(this, newMode).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)"),
        )
        assertTrue("空态主按钮「回推荐」= 墨底 primaryPill + goHome(focusNavTab = false)", collection.contains("emptyAction = Widgets.primaryPill(this, EMPTY_ACTION_LABEL, 12.5f)") && collection.contains("EMPTY_ACTION_LABEL = \"回推荐\""))
    }

    @Test
    fun settingsVc25DropsAboutCardAndKeepsVc24FocusOrder() {
        val settings = src("SettingsActivity.kt")
        val code = codeOnly(settings)
        // ---- A（vc25）：整张「关于与许可」卡片已删除（只删 UI；assets/attribution.json、LicenseSummary.kt、数据不动） ----
        for (group in listOf("应用信息", "数据包", "更新", "存储")) {
            assertTrue("保留分组「$group」", settings.contains("panel(\"$group\")"))
        }
        assertFalse("代码里不再有 panel(\"关于与许可\")", code.contains("panel(\"关于与许可\")") || code.contains("关于与许可"))
        assertFalse("不再引用 LicenseSummary / aboutRows", code.contains("LicenseSummary") || code.contains("aboutRows"))
        for (banned in listOf("菜谱内容", "封面许可", "网页图说明", "逐图署名", "估算声明", "免责说明", "更新说明")) {
            assertFalse("「$banned」文字行已删", code.contains(banned))
        }
        assertFalse("设置页没有「来源与许可」入口残留", code.contains("来源与许可"))

        // ---- B：焦点顺序按屏幕从上到下（vc24 修复保持不变）：回滚 → 检查菜单更新 → 检查应用更新 → 清空最近观看 → 清空收藏 ----
        // ↓ 链
        assertTrue("回滚 ↓ → 检查菜单更新", settings.contains("rollback.nextFocusDownId = checkUpdateBtn.id"))
        assertTrue("检查菜单更新 ↓ → 检查应用更新", settings.contains("checkUpdateBtn.nextFocusDownId = appCheckBtn.id"))
        assertTrue("检查应用更新 ↓ → 清空最近观看", settings.contains("appCheckBtn.nextFocusDownId = clearRecentBtn.id"))
        assertTrue("清空最近观看 ↓ → 清空收藏", settings.contains("clearRecentBtn.nextFocusDownId = clearFavoritesBtn.id"))
        assertTrue("清空收藏 ↓ 自停", settings.contains("clearFavoritesBtn.nextFocusDownId = clearFavoritesBtn.id"))
        // ↑ 链反向
        assertTrue("清空收藏 ↑ → 清空最近观看", settings.contains("clearFavoritesBtn.nextFocusUpId = clearRecentBtn.id"))
        assertTrue("清空最近观看 ↑ → 检查应用更新", settings.contains("clearRecentBtn.nextFocusUpId = appCheckBtn.id"))
        assertTrue("检查应用更新 ↑ → 检查菜单更新", settings.contains("appCheckBtn.nextFocusUpId = checkUpdateBtn.id"))
        assertTrue("检查菜单更新 ↑ → 回滚（有回滚时）", settings.contains("checkUpdateBtn.nextFocusUpId = if (rollback != null) rollback.id else upId"))
        assertTrue("回滚 ↑ → 顶栏锚点", settings.contains("rollback.nextFocusUpId = upId"))
        // 旧错乱关系已清除（vc23：检查应用更新↓→回滚跳回上 / 清空最近↑→回滚跳两项 / 清空最近↓ 卡住）
        assertFalse("不再 检查应用更新 ↓ → 回滚", settings.contains("appCheckBtn.nextFocusDownId = rollback.id"))
        assertFalse("不再 清空最近观看 ↑ → 回滚", settings.contains("clearRecentBtn.nextFocusUpId = rollback.id"))
        assertFalse("不再 清空收藏 ↑ → 回滚", settings.contains("clearFavoritesBtn.nextFocusUpId = rollback.id"))
        assertFalse("不再 回滚 ↓ → 清空最近观看（跨两级）", settings.contains("rollback.nextFocusDownId = clearRecentBtn.id"))
        // 同一行左右互通
        assertTrue("清空最近观看 → 清空收藏（同一行）", settings.contains("clearRecentBtn.nextFocusRightId = clearFavoritesBtn.id"))
        assertTrue("清空收藏 ← 清空最近观看", settings.contains("clearFavoritesBtn.nextFocusLeftId = clearRecentBtn.id"))
        assertTrue(
            "取消下载 ← 检查应用更新 / ↑ 检查菜单更新 / ↓ 清空最近观看（下载中同行右侧）",
            settings.contains("appCancelBtn.nextFocusLeftId = appCheckBtn.id") &&
                settings.contains("appCancelBtn.nextFocusUpId = checkUpdateBtn.id") &&
                settings.contains("appCancelBtn.nextFocusDownId = clearRecentBtn.id"),
        )
        // 首项 ↑ 顶栏 / 顶栏 ↓ 首项
        assertTrue("内容首项 = 有回滚则回滚，否则检查菜单更新", settings.contains("val first: View = rollback ?: checkUpdateBtn"))
        assertTrue("首项 ↑ → 顶栏锚点", settings.contains("first.nextFocusUpId = upId"))
        assertTrue(
            "顶栏 tab / 齿轮 ↓ → 内容首项",
            settings.contains("val upId = wireNavFocus(first)") &&
                settings.contains("nav.tabViews().forEach { view -> view.nextFocusDownId = firstContent.id }") &&
                settings.contains("nav.settingsView().nextFocusDownId = firstContent.id"),
        )
        // 行首 ← / 行尾 → 原地停住（不让系统焦点搜索跨区乱跳）
        assertTrue(
            "行首 ← / 行尾 → 原地停住",
            settings.contains("private fun stayOnEdge(") && settings.contains("clearRecentBtn.setOnKeyListener") &&
                settings.contains("clearFavoritesBtn.setOnKeyListener"),
        )

        // ---- C：滚动后焦点控件完整可见（顶栏 52dp / 底部提示条不遮、不裁） + 确认弹窗焦点 ----
        assertTrue(
            "ScrollView 滚动到焦点时上下留 SCROLL_FOCUS_PAD_DP 余量",
            settings.contains("override fun requestChildRectangleOnScreen(child: View, rectangle: Rect, immediate: Boolean): Boolean") &&
                settings.contains("rectangle.top -= pad") && settings.contains("rectangle.bottom += pad") &&
                settings.contains("SCROLL_FOCUS_PAD_DP = 8f"),
        )
        assertTrue(
            "滚动视口在顶栏下 / 提示条上（top = contentTopInsetDp() / bottom = CONTENT_BOTTOM_MARGIN_DP）",
            settings.contains("top = contentTopInsetDp()") && settings.contains("bottom = TvActivity.CONTENT_BOTTOM_MARGIN_DP"),
        )
        assertTrue(
            "回滚 / 清空 确认弹窗仍走 TvConfirmDialog",
            settings.contains("TvConfirmDialog(") && settings.contains("confirmRollback()") &&
                settings.contains("confirmClearRecent()") && settings.contains("confirmClearFavorites()"),
        )
        val dialog = src("ui/TvConfirmDialog.kt")
        assertTrue("弹窗默认焦点在「取消」（防误触，OK/Cancel 左右切换正常）", dialog.contains("setOnShowListener { (if (focusConfirm) confirmButton else cancelButton).requestFocus() }"))
        assertTrue("弹窗关闭后焦点回到触发按钮", dialog.contains("setOnDismissListener { restoreOpenerFocus() }") && dialog.contains("opener.requestFocus()"))
    }

    @Test
    fun vc26ClipRestoredAndVc27FontRolesAreSans() {
        // ---- A（#3 快速连按 ↓ 重叠）：网格 / 滚动容器恢复「视口裁剪」（旧 clipChildren=false + clipToPadding=false 不裁）----
        val grid = src("ui/ContinuousRecipeGrid.kt")
        assertTrue(
            "RecyclerView 恢复视口裁剪：clipChildren = true + clipToPadding = true（不再是 false）",
            grid.contains("recyclerView.clipChildren = true") && grid.contains("recyclerView.clipToPadding = true") &&
                !grid.contains("recyclerView.clipToPadding = false"),
        )
        assertTrue(
            "新增 GridClipLayout：dispatchDraw 显式 clipRect 把网格裁在视口内（与 Search 的 ResultClipLayout 同款）",
            grid.contains("class GridClipLayout") && grid.contains("canvas.clipRect(0, 0, w, h)") &&
                grid.contains("override fun dispatchDraw(canvas: android.graphics.Canvas)") &&
                grid.contains("canvas.restoreToCount(save)"),
        )
        val catalog = src("CatalogActivity.kt")
        assertTrue("分类页 gridHost 用 GridClipLayout", catalog.contains("gridHost = GridClipLayout(this)"))
        assertTrue(
            "分类页内容区恢复裁剪（clipChildren = true + clipToPadding = true）",
            Regex("val content = LinearLayout\\(this\\)\\.apply \\{[\\s\\S]{0,600}?clipChildren = true[\\s\\S]{0,120}?clipToPadding = true").containsMatchIn(catalog),
        )
        assertTrue(
            "分类磁贴列 ScrollView 裁剪（vc32 G-04：clipChildren = true 裁到视口 + clipToPadding = false 让焦点环进 padding 区）",
            Regex("isVerticalScrollBarEnabled = true[\\s\\S]{0,800}?clipChildren = true[\\s\\S]{0,300}?clipToPadding = false").containsMatchIn(catalog),
        )
        assertTrue("分类页顶栏在内容之后再次置顶（z 序：顶栏压住一切内容）", catalog.contains("topNav?.bringToFront()"))
        val collection = src("CollectionActivity.kt")
        assertTrue("收藏 / 最近 gridHost 用 GridClipLayout", collection.contains("gridHost = GridClipLayout(this)"))
        assertTrue(
            "收藏 / 最近主容器恢复裁剪",
            Regex("val main = LinearLayout\\(this\\)\\.apply \\{[\\s\\S]{0,600}?clipChildren = true[\\s\\S]{0,120}?clipToPadding = true").containsMatchIn(collection),
        )
        assertTrue("收藏 / 最近顶栏再次置顶", collection.contains("topNav?.bringToFront()"))
        val settings = src("SettingsActivity.kt")
        assertTrue(
            "设置页 ScrollView 恢复视口裁剪（clipChildren / clipToPadding = true）",
            Regex("val scroll = object : ScrollView\\(this\\) \\{[\\s\\S]{0,1200}?clipChildren = true[\\s\\S]{0,120}?clipToPadding = true").containsMatchIn(settings),
        )
        assertTrue("设置页顶栏再次置顶", settings.contains("topNav?.bringToFront()"))

        // ---- B（vc28 宋韵食帖字体）：宋体只做标题 / 卡名（serifBold / serifSemiBold），黑体做正文 / meta / 按钮 ----
        val card = src("ui/RecipeCardView.kt")
        assertTrue(
            "网格卡菜名 = 宋体 600 15 设计 sp（Fonts.serifSemiBold，2 行不截断）",
            card.contains("nameView.typeface = Fonts.serifSemiBold(context)") &&
                card.contains("NAME_SP = 15f") && card.contains("nameView.maxLines = NAME_LINES") &&
                card.contains("NAME_LINES = 2"),
        )
        assertTrue("菜名颜色 t_1（主文字）", card.contains("nameView = context.textView(\"\", nameDesignSp, context.color(R.color.t_1))"))
        assertTrue(
            "网格卡 meta = 黑体 10 设计 sp（t_3，不换宋体）",
            card.contains("SUB_SP = 10f") &&
                card.contains("subView = context.textView(\"\", subDesignSp, context.color(R.color.t_3))") &&
                !card.contains("subView.typeface"),
        )
        assertTrue(
            "网格卡封面：3 设计 dp 圆角 + 1px rule_card + 轻阴影（paper_shadow）",
            card.contains("COVER_RADIUS_DP = 3f") && card.contains("R.color.rule_card") &&
                card.contains("R.color.paper_shadow"),
        )
        assertTrue(
            "收藏 / 最近页标题 = 宋体 600 18 设计 sp（Fonts.serifSemiBold）",
            collection.contains("titleView.typeface = Fonts.serifSemiBold(this)") && collection.contains("TITLE_SP = 18f"),
        )
        assertTrue(
            "设置页「设置」标题 = 宋体 700 22 设计 sp（Fonts.serifBold）",
            settings.contains("val titleView = textView(\"设置\", PAGE_TITLE_SP, color(R.color.t_1))") &&
                settings.contains("titleView.typeface = Fonts.serifBold(this)") && settings.contains("PAGE_TITLE_SP = 22f"),
        )
        assertTrue(
            "设置页分组标题 = 宋体 600 15 设计 sp（panel() 内 Fonts.serifSemiBold）",
            settings.contains("val titleView = textView(title, PANEL_TITLE_SP, color(R.color.t_1))") &&
                settings.contains("titleView.typeface = Fonts.serifSemiBold(this@SettingsActivity)") &&
                settings.contains("PANEL_TITLE_SP = 15f"),
        )
        assertTrue(
            "分类磁贴名称 = 宋体 600 16 设计 sp（CategoryTileView 内 Fonts.serifSemiBold）",
            catalog.contains("typeface = Fonts.serifSemiBold(context)") && catalog.contains("NAME_SP = 16f"),
        )
        val fonts = src("ui/Fonts.kt")
        assertTrue(
            "公共层 Fonts：tagline（ZCOOL 只留标语 / 引文 / 页脚）+ serifBold / serifSemiBold（Noto Serif SC 700/600）；无 MaShanZheng",
            fonts.contains("fun tagline(context: Context): Typeface") &&
                fonts.contains("fun serifBold(context: Context): Typeface") &&
                fonts.contains("fun serifSemiBold(context: Context): Typeface") &&
                fonts.contains("NotoSerifSC-Bold.otf") && fonts.contains("NotoSerifSC-SemiBold.otf") &&
                !fonts.contains("MaShanZheng"),
        )
    }

    @Test
    fun settingsAndTipKeepFontFloorTokensPanelsAndUpdateBehaviour() {
        val settings = src("SettingsActivity.kt")
        // vc25：4 分组（「关于与许可」整张卡片已删除）
        for (group in listOf("应用信息", "数据包", "更新", "存储")) {
            assertTrue("设置页应保留分组「$group」", settings.contains("panel(\"$group\")"))
        }
        assertFalse("「关于与许可」卡片已删（代码里 0 处）", codeOnly(settings).contains("关于与许可"))
        // vc28/vc29 字号 / 行高：页标题 22（宋体 700）/ 分组标题 15 / label 11 / 值 12 / 行高 36（vc29 收紧，原 56）/ 按钮 28
        assertTrue(settings.contains("PAGE_TITLE_SP = 22f"))
        assertTrue(settings.contains("PANEL_TITLE_SP = 15f"))
        assertTrue(settings.contains("LABEL_SP = 11f"))
        assertTrue(settings.contains("VALUE_SP = 12f"))
        assertTrue(settings.contains("ROW_HEIGHT_DP = 36f"))
        assertTrue(settings.contains("BUTTON_SP = 12.5f"))
        assertTrue(settings.contains("BUTTON_HEIGHT_DP = 28f"))
        // vc29 间距收紧：页标题行 30 / 分组间距 10 / 双线与分组名间距 6
        assertTrue(settings.contains("PAGE_TITLE_HEIGHT_DP = 30f"))
        assertTrue(settings.contains("PANEL_TOP_DP = 10f"))
        assertTrue(settings.contains("RULE_TITLE_TOP_DP = 6f"))
        // vc28 版式：细双线分组头（WA 的 TvSurfaces.doubleRuleH）取代旧纸卡底；页脚一句 ZCOOL 小字
        assertTrue("设置分组走 TvSurfaces.doubleRuleH 细双线", settings.contains("TvSurfaces.doubleRuleH(this@SettingsActivity)"))
        assertFalse("设置面板不再用旧纸卡 TvSurfaces.card(this@SettingsActivity, 13f)", settings.contains("TvSurfaces.card(this@SettingsActivity, 13f)"))
        assertTrue("页脚 ZCOOL 小字（Fonts.tagline）", settings.contains("typeface = Fonts.tagline(this@SettingsActivity)"))
        // 行高 36 设计 dp：valueRow 给行设固定高
        assertTrue(
            "行高 36 设计 dp（valueRow 设 row.layoutParams）",
            settings.contains("row.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ROW_HEIGHT_DP))"),
        )
        // vc29 进入设置页停在页首：滚动位置显式归零（不再被初始焦点带到中段），初始焦点行保持原样
        assertTrue("滚动容器存到字段 contentScroll（初始焦点仍「检查菜单更新」）", settings.contains("contentScroll = scroll") && settings.contains("private lateinit var contentScroll: ScrollView"))
        assertTrue(
            "首次进入滚动归零（页首可见「设置」/「应用信息」；此后方向键照常滚动 8 设计 dp 余量）",
            settings.contains("contentScroll.post { if (contentScroll.scrollY != 0) contentScroll.scrollTo(0, 0) }") &&
                settings.contains("contentScroll.scrollTo(0, 0)"),
        )
        assertTrue(
            "初始焦点仍在「检查菜单更新」+ 首帧布局兜底（vc22 P0 保留）",
            settings.contains("checkUpdateBtn.post { if (currentFocus == null) checkUpdateBtn.requestFocus() }") &&
                settings.contains("pullFocusToContentOnFirstLayout()"),
        )
        // 更新检查行为不变：spinner / 禁用 / 重试 / 回滚 / 清空
        assertTrue(settings.contains("ProgressBar(this)"))
        assertTrue(
            "vc32（G-11）检查更新进行中保持焦点在原按钮（置灰 + 不可点，不设 isEnabled=false 把焦点弹到回滚）",
            settings.contains("checkUpdateBtn.isClickable = !packBusy") &&
                settings.contains("checkUpdateBtn.isFocusable = true") &&
                !settings.contains("checkUpdateBtn.isEnabled = !packBusy"),
        )
        assertTrue(settings.contains("\"重试\"") && settings.contains("checkManually(") && settings.contains("rollbackToBuiltinPack()"))
        assertTrue(settings.contains("清空最近观看") && settings.contains("清空收藏"))
        assertTrue(settings.contains("rightText = \"\""))

        val tip = src("TipActivity.kt")
        assertTrue("技巧标题 16 设计 sp", tip.contains("TITLE_SP = 16f"))
        assertTrue("技巧正文 13 设计 sp（≥ 12.5）", tip.contains("BODY_SP = 13f"))
        assertTrue("技巧正文仍走 TipFormatter 清洗", tip.contains("TipFormatter.lines(tip)"))
        assertTrue("技巧提示条右侧留空（去掉离线字样）", tip.contains("rightText = \"\""))

        // 写作用域 7 个文件：不引用旧 / 兼容 token 名，不写 A 深色死色，不出现 < 10.5 设计 sp 的常量
        val mine = listOf(
            "CatalogActivity.kt",
            "CollectionActivity.kt",
            "SettingsActivity.kt",
            "TipActivity.kt",
            "ui/ContinuousRecipeGrid.kt",
            "ui/FocusableCardView.kt",
            "ui/HintBarView.kt",
        )
        val bannedTokens = listOf(
            "R.color.primary",
            "R.color.amber)",
            "R.color.semantic_",
            "R.color.on_primary",
            "R.color.pill_bg",
            "R.color.outline",
            "R.color.btn_",
            "R.color.surface_focus",
            "R.color.card_line)",
            "R.color.key_cap",
        )
        val deadColors = listOf("#100D0B", "#1D1714", "#2D211A", "#FFB37A", "#F09A4C", "#FFF4E8")
        for (name in mine) {
            val text = src(name)
            for (token in bannedTokens) {
                assertFalse("$name 不应再引用旧 token $token", text.contains(token))
            }
            for (dead in deadColors) {
                assertFalse("$name 不应残留 A 深色死色 $dead", text.contains(dead, ignoreCase = true))
            }
            assertFalse("$name 不应出现低于 10.5 的辅助字号常量（9.5 / 9 / 8.5）", text.contains("SP = 9f") || text.contains("SP = 8.5f") || text.contains("SP = 9.5f"))
        }
    }

    // ------------------------------------------------------------ vc32（Gemini 审阅 G-04 / G-05 / G-07 / G-10 / G-11 / G-13 / G-14）

    @Test
    fun vc32CatalogLeftColumnClipFadeAndScrollbar() {
        val catalog = src("CatalogActivity.kt")
        // G-04：左列 ScrollView clipToPadding=false + 底部 padding ≥ 8 设计 dp（焦点四边橙环完整不硬切）
        assertTrue("左列 ScrollView clipToPadding = false（焦点环可画进 padding 区）", catalog.contains("clipToPadding = false"))
        assertTrue("分类磁贴列底部留白 ≥ 8 设计 dp", CatalogActivity.TILE_LIST_BOTTOM_PAD_DP >= 8f)
        assertTrue("分类磁贴列顶部留白 ≥ 8 设计 dp", CatalogActivity.TILE_ROW_PAD_V_DP >= 8f)
        assertTrue(
            "滚动到焦点余量 > 渐隐带（焦点磁贴不落进渐隐区）",
            CatalogActivity.TILE_SCROLL_PAD_DP > CatalogActivity.TILE_FADE_DP,
        )
        // 顶部 / 底部纸底渐隐（≥ 8 设计 dp）
        assertTrue("分类磁贴列上下沿纸底渐隐 ≥ 8 设计 dp", CatalogActivity.TILE_FADE_DP >= 8f)
        assertTrue(
            "ScrollView dispatchDraw 绘制上下纸底渐隐（LinearGradient）",
            catalog.contains("override fun dispatchDraw(canvas: Canvas)") &&
                catalog.contains("LinearGradient(") &&
                catalog.contains("canvas.drawRect(0f, 0f, width.toFloat(), fade.toFloat(), paint)") &&
                catalog.contains("canvas.drawRect(0f, (height - fade).toFloat(), width.toFloat(), height.toFloat(), paint)"),
        )
        // 滚动条改浅褐 rule_main（#D9C9AE），不再用朱砂；右移留 ≥ 6 设计 dp 间隙，不压焦点环
        assertTrue(
            "滚动条改浅褐 rule_main（不再被误认成选中朱砂竖杠）",
            catalog.contains("setVerticalScrollbarThumbDrawable(Shapes.roundRect(color(R.color.rule_main)") &&
                !catalog.contains("setVerticalScrollbarThumbDrawable(Shapes.roundRect(color(R.color.cinnabar_soft)"),
        )
        assertTrue("滚动条与磁贴 / 焦点环右侧间隙 ≥ 6 设计 dp", CatalogActivity.TILE_SCROLLBAR_GAP_DP >= 6f)
        assertTrue(
            "滚动条仍为 2 设计 dp 常显不淡出",
            CatalogActivity.TILE_SCROLLBAR_SIZE_DP == 2f && catalog.contains("isScrollbarFadingEnabled = false"),
        )
        assertTrue(
            "左列子列右侧留滚动条间隙（rightMargin = TILE_SCROLLBAR_GAP_DP）+ 上下 padding",
            catalog.contains("rightMargin = dp(TILE_SCROLLBAR_GAP_DP)") &&
                catalog.contains("setPadding(0, dp(TILE_ROW_PAD_V_DP), 0, dp(TILE_LIST_BOTTOM_PAD_DP))"),
        )
        // 选中分类仍 = 1dp 朱砂竖杠 + 名称朱砂（清楚区别于滚动条）
        assertTrue(
            "选中分类仍用 1 设计 dp 朱砂竖杠 + 名称朱砂",
            catalog.contains("if (selected) R.color.cinnabar else R.color.t_1") &&
                catalog.contains("bar.visibility = if (selected) View.VISIBLE else View.INVISIBLE"),
        )
    }

    @Test
    fun vc32CollectionCompactGridAndHintZoneBinding() {
        val collection = src("CollectionActivity.kt")
        // G-05：收藏 / 最近 4 列紧凑网格：首屏两行封面 + 菜名 + meta 完整可见，不压提示条
        assertEquals("收藏 / 最近网格 = 4 列", 4, CollectionActivity.GRID_COLUMNS)
        assertTrue(collection.contains("columns = GRID_COLUMNS"))
        fun cardHeight(cardWidth: Float): Float {
            val inner = cardWidth - 2f * RecipeCardView.CARD_PAD_H_DP
            return RecipeCardView.CARD_PAD_TOP_DP + inner * 9f / 16f + RecipeCardView.NAME_TOP_DP +
                RecipeCardView.NAME_AREA_DP + RecipeCardView.SUB_AREA_DP + RecipeCardView.CARD_PAD_BOTTOM_DP
        }
        val contentWidth = HomeContent.CONTENT_WIDTH_DP
        val cols = CollectionActivity.GRID_COLUMNS.toFloat()
        val compactCard = cardHeight((contentWidth - (cols - 1) * ContinuousRecipeGrid.COLUMN_GAP) / cols)
        val bigCard = cardHeight((contentWidth - 2 * ContinuousRecipeGrid.COLUMN_GAP) / 3f)
        // 网格可用高 = 主盒设计高 540 − 顶栏 52 − 底部让出提示条 38 − 栏头（标题行 30 + 双线 3 + 上距 6）+ 网格上距 8
        val gridHeight = 540f - TopNavBar.CONTENT_TOP_DP - TvActivity.CONTENT_BOTTOM_MARGIN_DP - (30f + 3f + 6f + 8f)
        assertTrue(
            "4 列时首屏两行（${compactCard * 2 + ContinuousRecipeGrid.ROW_GAP}）应 ≤ 网格高 $gridHeight（第二行菜名 / meta 完整、不压提示条）",
            compactCard * 2 + ContinuousRecipeGrid.ROW_GAP <= gridHeight,
        )
        assertTrue("3 列大卡两行放不下（G-05 根因）", bigCard * 2 + ContinuousRecipeGrid.ROW_GAP > gridHeight)

        // G-05：hintZone 初始绑定真实焦点区（顶栏 → NAV，内容 → GRID；空态 → EMPTY）
        assertEquals(CollectionHints.ZONE_NAV, CollectionHints.initialZone(hasNav = true, listEmpty = false))
        assertEquals(CollectionHints.ZONE_GRID, CollectionHints.initialZone(hasNav = false, listEmpty = false))
        assertEquals(CollectionHints.ZONE_EMPTY, CollectionHints.initialZone(hasNav = true, listEmpty = true))
        assertTrue(
            "提示条每轮按真实焦点区计算（顶栏 → NAV，不再残留卡片键位）",
            collection.contains("hintZone = CollectionHints.initialZone(hasNav = nav != null, listEmpty = false)") &&
                collection.contains("val zone = zoneOverride ?: zoneOf(currentFocus)") &&
                collection.contains("view == null -> if (topNav != null) CollectionHints.ZONE_NAV else CollectionHints.ZONE_GRID") &&
                collection.contains("onTabFocused = { tab ->"),
        )
        val navHints = CollectionHints.hints(CollectionHints.ZONE_NAV, hasMore = true, favorites = false)
        assertFalse(
            "顶栏焦点提示不得出现卡片键位",
            navHints.any { it.first == "长按 OK" || it.second == "查看详情" || it.second.contains("看菜品") && it.first == "OK" },
        )
        assertEquals("顶栏焦点提示统一走 HintBarSpec", HintBarSpec.navHints("看菜品"), navHints)
    }

    @Test
    fun vc32EmptyStateCenteringHeaderAndQuantifier() {
        val collection = src("CollectionActivity.kt")
        // G-14：空态整块视觉居中（gridHost 收起，不再与空态同权重各占一半）
        assertTrue(collection.contains("gridHost.visibility = View.GONE"))
        assertTrue(collection.contains("gravity = Gravity.CENTER"))
        // 空态隐藏右上 MENU 清空提示
        assertTrue(collection.contains("clearHintView.visibility = if (CollectionMenuClear.shouldShowHint(hasItems)) View.VISIBLE else View.GONE"))
        // 栏头 = 朱砂「壹」+ 纯宋体标题 + 双线；无孤立深褐竖杠
        assertEquals("壹", CollectionHeader.ORDINAL)
        assertFalse("栏头不再有孤立竖杠 headBar", collection.contains("headBar"))
        assertTrue("栏头朱砂序号走 serifBold", collection.contains("headOrdinal.typeface = Fonts.serifBold(this)"))
        assertTrue("栏头双线仍在", collection.contains("TvSurfaces.doubleRuleH(this@CollectionActivity)"))
        // G-14：全站菜谱计数统一量词「道」（最近观看 / 设置页 / 清空弹窗）
        assertEquals("已收藏 · 3 道", CollectionHeader.title(true, 3))
        assertEquals("最近观看 · 3 道", CollectionHeader.title(false, 3))
        assertEquals("将删除 1 道最近观看记录，操作不可撤销。", CollectionActivity.clearRecentMessage(1))
        val settings = src("SettingsActivity.kt")
        assertTrue("设置页存储行量词统一「道」", settings.contains("收藏 \$favorites 道 · 最近观看 \$recent 道"))
        assertFalse("收藏页不再出现「最近观看 · N 条」", collection.contains("最近观看 · \$count 条"))
        assertFalse("设置页不再出现「条最近观看记录」", settings.contains("条最近观看记录"))
        // G-07：空态副文案改系统无衬线（t_2，13 设计 sp），不用 Fonts.tagline
        assertEquals(13f, CollectionActivity.EMPTY_SUB_SP)
        assertFalse("空态副文案不用 ZCOOL 小楷", collection.contains("typeface = Fonts.tagline(this@CollectionActivity)"))
        assertTrue(
            "空态副文案 = 系统无衬线 t_2 / 13 设计 sp",
            collection.contains("emptySub = textView(\"\", EMPTY_SUB_SP, color(R.color.t_2))"),
        )
    }

    @Test
    fun vc44CollectionMenuClearReplacesClearButton() {
        // UI-010：栏头不再有清空按钮，改为纯提示文本 + Activity 级 KEYCODE_MENU 清空
        assertEquals("按 MENU 键清空", CollectionMenuClear.HINT_TEXT)
        assertEquals(12.5f, CollectionMenuClear.HINT_SP)
        assertEquals("按 MENU 键清空", CollectionMenuClear.hintText(hasItems = true))
        assertEquals("", CollectionMenuClear.hintText(hasItems = false))
        assertTrue(CollectionMenuClear.shouldShowHint(hasItems = true))
        assertFalse(CollectionMenuClear.shouldShowHint(hasItems = false))

        // MENU 键触发条件：仅 loaded && hasItems && !dialogShowing && KEY_MENU && ACTION_DOWN && repeatCount == 0
        assertTrue(
            "非空列表按下 MENU 应触发清空确认",
            CollectionMenuClear.shouldTrigger(
                keyCode = CollectionMenuClear.KEY_MENU,
                action = CollectionMenuClear.ACTION_DOWN,
                repeatCount = 0,
                loaded = true,
                hasItems = true,
                dialogShowing = false,
            ),
        )
        assertFalse(
            "空列表按 MENU 不触发",
            CollectionMenuClear.shouldTrigger(
                keyCode = CollectionMenuClear.KEY_MENU,
                action = CollectionMenuClear.ACTION_DOWN,
                repeatCount = 0,
                loaded = true,
                hasItems = false,
                dialogShowing = false,
            ),
        )
        assertFalse(
            "repeatCount > 0 不重复触发",
            CollectionMenuClear.shouldTrigger(
                keyCode = CollectionMenuClear.KEY_MENU,
                action = CollectionMenuClear.ACTION_DOWN,
                repeatCount = 1,
                loaded = true,
                hasItems = true,
                dialogShowing = false,
            ),
        )
        assertFalse(
            "ACTION_UP 不触发",
            CollectionMenuClear.shouldTrigger(
                keyCode = CollectionMenuClear.KEY_MENU,
                action = 1,
                repeatCount = 0,
                loaded = true,
                hasItems = true,
                dialogShowing = false,
            ),
        )
        assertFalse(
            "确认框已开时不叠加第二个",
            CollectionMenuClear.shouldTrigger(
                keyCode = CollectionMenuClear.KEY_MENU,
                action = CollectionMenuClear.ACTION_DOWN,
                repeatCount = 0,
                loaded = true,
                hasItems = true,
                dialogShowing = true,
            ),
        )
        assertFalse(
            "未加载完成时不触发",
            CollectionMenuClear.shouldTrigger(
                keyCode = CollectionMenuClear.KEY_MENU,
                action = CollectionMenuClear.ACTION_DOWN,
                repeatCount = 0,
                loaded = false,
                hasItems = true,
                dialogShowing = false,
            ),
        )
        assertFalse(
            "非 MENU 键不触发",
            CollectionMenuClear.shouldTrigger(
                keyCode = 23, // KEYCODE_DPAD_CENTER
                action = CollectionMenuClear.ACTION_DOWN,
                repeatCount = 0,
                loaded = true,
                hasItems = true,
                dialogShowing = false,
            ),
        )

        val collection = src("CollectionActivity.kt")
        assertFalse("清空按钮及其焦点逻辑已完全移除", collection.contains("clearBtn") || collection.contains("ZONE_HEADER"))
        assertTrue("栏头提示文本不可聚焦、不可点击、无胶囊背景", collection.contains("isFocusable = false") && collection.contains("isClickable = false") && collection.contains("background = null"))
        assertTrue("Activity 级 dispatchKeyEvent 接住 MENU 键", collection.contains("override fun dispatchKeyEvent(event: KeyEvent): Boolean") && collection.contains("CollectionMenuClear.shouldTrigger("))
    }

    @Test
    fun vc32HintBarUnifiedAcrossPages() {
        // G-10：顶栏焦点统一「方向键 停留切换 · ↓ <去本页内容> · BACK 返回」
        val base = HintBarSpec.navHints("看分类")
        assertEquals(
            listOf("方向键" to "停留切换", "↓" to "看分类", "BACK" to "返回"),
            base,
        )
        assertTrue(HintBarSpec.isNavHints(base))
        assertFalse("统一顶栏提示不再写「OK 切换页面」", base.any { it.first == "OK" || it.second == "切换页面" })
        // 分类 / 收藏 / 最近 / 设置 / 首页顶栏：同一键序与说明（搜索页走 SearchHintPolicy，不在本规范内）
        val navPages = listOf(
            CatalogHints.hints(CatalogHints.ZONE_NAV, true),
            CollectionHints.hints(CollectionHints.ZONE_NAV, true, favorites = true),
            CollectionHints.hints(CollectionHints.ZONE_NAV, true, favorites = false),
            SettingsHints.hints(SettingsHints.OK_DEFAULT, SettingsHints.ZONE_NAV),
            HomeContent.hintHints(HomeContent.navTag("favorites")),
        )
        navPages.forEachIndexed { index, hints ->
            assertTrue("第 $index 套顶栏提示应为统一规范：$hints", HintBarSpec.isNavHints(hints))
            assertEquals("方向键说明统一「停留切换」", "停留切换", hints[0].second)
            assertEquals("BACK 说明统一「返回」", "返回", hints[2].second)
            assertFalse("不得出现「OK 切换页面」", hints.any { it.second.contains("切换页面") || it.first == "OK" })
        }
        // 收藏 / 最近顶栏焦点文案完全一致
        assertEquals(
            CollectionHints.hints(CollectionHints.ZONE_NAV, true, favorites = true),
            CollectionHints.hints(CollectionHints.ZONE_NAV, true, favorites = false),
        )
        // 空态不用卡片键位（收藏 / 最近两页一致）
        for (favorites in listOf(true, false)) {
            val empty = CollectionHints.hints(
                CollectionHints.initialZone(hasNav = true, listEmpty = true),
                hasMore = true,
                favorites = favorites,
            )
            assertEquals(listOf("OK" to "回推荐", "BACK" to "返回"), empty)
        }
        // 源码：分类 / 收藏 / 最近 / 设置 / 首页顶栏提示都走 HintBarSpec（不再手写导航文案）
        for (name in listOf("CatalogActivity.kt", "CollectionActivity.kt", "SettingsActivity.kt")) {
            assertTrue("$name 顶栏提示走 HintBarSpec.navHints", src(name).contains("HintBarSpec.navHints("))
        }
        assertTrue("ui/HomeContent.kt 顶栏提示走 HintBarSpec.navHints", src("ui/HomeContent.kt").contains("HintBarSpec.navHints(HINT_NAV_DOWN)"))
        // 详情 / 技巧键位不冲突、保持原样
        assertTrue(DetailContent.hintsFor(DetailFocusArea.STEPS).contains("方向键" to "滚动步骤"))
        assertEquals(listOf("方向键" to "滚动阅读", "BACK" to "返回"), TipHints.hints(TipHints.ZONE_BODY))
    }

    @Test
    fun vc32SettingsKeepsFocusWhileCheckingAndDisablesEmptyClearButtons() {
        val settings = src("SettingsActivity.kt")
        // G-11 ①：检查更新加载时保持焦点在原按钮，绝不跳「回滚到内置数据包」
        assertTrue(
            "检查菜单更新进行中：置灰 + 不可点 + 保留焦点（不设 isEnabled=false）",
            settings.contains("checkUpdateBtn.isClickable = !packBusy") &&
                settings.contains("checkUpdateBtn.isFocusable = true") &&
                settings.contains("val hadFocus = checkUpdateBtn.isFocused") &&
                settings.contains("if (hadFocus && !checkUpdateBtn.isFocused) checkUpdateBtn.requestFocus()") &&
                !settings.contains("checkUpdateBtn.isEnabled = !packBusy"),
        )
        assertTrue(
            "检查应用更新进行中同样保留焦点",
            settings.contains("appCheckBtn.isClickable = !appBusy") &&
                settings.contains("appCheckBtn.isFocusable = true") &&
                settings.contains("if (appHadFocus && !appCheckBtn.isFocused) appCheckBtn.requestFocus()"),
        )
        assertFalse(
            "检查更新流程不请求焦点到回滚按钮",
            codeOnly(settings).contains("rollback.requestFocus") || codeOnly(settings).contains("rollbackBtn?.requestFocus"),
        )
        // G-11 ②：0 条时「清空收藏 / 清空最近观看」置灰 0.45 + 不可聚焦 / 不可点
        assertEquals(0.45f, SettingsActivity.CLEAR_DISABLED_ALPHA)
        assertTrue(
            "清空按钮按条数置灰 / 不可聚焦 / 不可点（alpha 0.45）",
            settings.contains("refreshStorageButtons(favorites, recent)") &&
                settings.contains("bindClearButton(clearRecentBtn, recentOn)") &&
                settings.contains("bindClearButton(clearFavoritesBtn, favoritesOn)") &&
                settings.contains("button.isFocusable = enabled") &&
                settings.contains("button.isClickable = enabled") &&
                settings.contains("button.alpha = if (enabled) 1f else CLEAR_DISABLED_ALPHA"),
        )
        assertTrue(
            "0 条判定 = store 收藏 / 最近数量",
            settings.contains("val recentOn = recent > 0") && settings.contains("val favoritesOn = favorites > 0") &&
                settings.contains("wireStorageFocus(store.recentCount() > 0, store.favoriteCount() > 0)"),
        )
        assertTrue(
            "焦点链按可用态跳过置灰清空按钮",
            settings.contains("private fun wireStorageFocus(recentOn: Boolean, favoritesOn: Boolean)") &&
                settings.contains("clearFavoritesBtn.nextFocusUpId = if (recentOn) clearRecentBtn.id else appCheckBtn.id") &&
                settings.contains("clearRecentBtn.nextFocusRightId = if (favoritesOn) clearFavoritesBtn.id else clearRecentBtn.id"),
        )
    }

    @Test
    fun vc32ConfirmDialogTypographyAndDangerButton() {
        val dialog = src("ui/TvConfirmDialog.kt")
        // G-13：标题 = Noto Serif SC 700（Fonts.serifBold）
        assertTrue("弹窗标题 = 宋体 700（Fonts.serifBold）", dialog.contains("titleView.typeface = Fonts.serifBold(context)"))
        // 圆角收 4 设计 dp + 1px rule_main 描边
        assertEquals(4f, TvConfirmDialog.CORNER_RADIUS_DP)
        assertTrue(
            "弹窗面板圆角 4 设计 dp + 1px rule_main 描边",
            dialog.contains("UiScale.dpf(CORNER_RADIUS_DP)") && dialog.contains("context.color(R.color.rule_main)") &&
                dialog.contains("UiScale.dp(1f).coerceAtLeast(1)"),
        )
        // 英文半角 ? → 全角 ？
        assertEquals("清空收藏？", TvConfirmDialog.fullWidthTitle("清空收藏?"))
        assertEquals("清空最近观看？", TvConfirmDialog.fullWidthTitle("清空最近观看?"))
        assertEquals("回滚到内置数据包？", TvConfirmDialog.fullWidthTitle("回滚到内置数据包?"))
        assertTrue("标题经 fullWidthTitle 归一", dialog.contains("fullWidthTitle(title)"))
        // 危险确认按钮朱砂色（danger = true → Widgets.dangerPill）
        assertTrue("危险确认按钮走朱砂 dangerPill", dialog.contains("Widgets.dangerPill(") && dialog.contains("if (danger)"))
        val widgets = src("ui/Widgets.kt")
        assertTrue(
            "Widgets.dangerPill 朱砂底 + on_primary 字",
            widgets.contains("fun dangerPill(") && widgets.contains("TvSurfaces.dangerButtonStates(context)") &&
                widgets.contains("R.color.on_primary"),
        )
        val surfaces = src("ui/TvSurfaces.kt")
        assertTrue(
            "TvSurfaces.dangerButtonStates 走 cinnabar 与 FocusVisual.solidButtonStates",
            surfaces.contains("fun dangerButtonStates(") && surfaces.contains("R.color.cinnabar") &&
                surfaces.contains("FocusVisual.solidButtonStates("),
        )
        // 保留默认焦点「取消」/ RIGHT → 确认 / 关闭回触发按钮
        assertTrue(
            "默认焦点「取消」+ 关闭回触发按钮",
            dialog.contains("setOnShowListener { (if (focusConfirm) confirmButton else cancelButton).requestFocus() }") &&
                dialog.contains("setOnDismissListener { restoreOpenerFocus() }"),
        )
        assertTrue(
            "→ 明确落到确认按钮（← 回取消）",
            dialog.contains("cancelButton.nextFocusRightId = confirmButton.id") &&
                dialog.contains("confirmButton.nextFocusLeftId = cancelButton.id"),
        )
        // 调用点：收藏 / 最近 / 设置页清空与回滚弹窗都传 danger = true
        val collection = src("CollectionActivity.kt")
        val settings = src("SettingsActivity.kt")
        assertTrue(
            "收藏 / 最近清空弹窗传 danger = true",
            Regex("TvConfirmDialog\\([\\s\\S]{0,400}?danger = true").findAll(collection).count() >= 2,
        )
        assertTrue(
            "设置页清空 / 回滚弹窗传 danger = true",
            Regex("TvConfirmDialog\\([\\s\\S]{0,400}?danger = true").findAll(settings).count() >= 3,
        )
        // 标题全角 ？（源码锁定 3 个弹窗标题，无半角 ?）
        for (t in listOf("清空收藏？", "清空最近观看？", "回滚到内置数据包？")) {
            assertTrue("弹窗标题使用全角问号：$t", collection.contains(t) || settings.contains(t))
            assertFalse("弹窗标题不得使用半角问号：$t", collection.contains(t.replace('？', '?')) || settings.contains(t.replace('？', '?')))
        }
    }

    @Test
    fun vc32MetaStarsHelperExistsForGridStarTinting() {
        // G-03 前置：WB 网格卡星标全染共用此 helper（WE 先落，避免重复实现）
        val meta = src("ui/MetaStars.kt")
        assertTrue(
            "MetaStars helper 提供星串生成 + ★ 统一染色（朱砂）",
            meta.contains("object MetaStars") && meta.contains("fun stars(difficulty: Int)") &&
                meta.contains("fun tintStars(") && meta.contains("R.color.cinnabar"),
        )
    }

    /**
     * vc38 修复（vc37 自检 M-02）：设置页首屏「更新」分组头被切半 + 初始焦点「检查菜单更新」落在首屏之外 ——
     * vc36 applySafeTitle 把标题行盒撑大（页标题 65.5 / 分组名 45.5 设计 dp，vc37 实测 131px / 91px），
     * vc38 用负竖向 margin 回收不可见上下 font padding（保留 applySafeTitle 完整行盒 → 不裁字），
     * 首屏重新完整容纳 设置→应用信息→数据包→回滚→更新→检查菜单更新（带焦点环）。
     */
    @Test
    fun vc38SettingsFirstScreenFitsCheckMenuUpdateAfterTitleTrim() {
        val viewport = SettingsActivity.settingsFirstScreenViewportHeightDp()
        assertEquals("设置页首屏可视高 450 设计 dp（540−52−38）", 450f, viewport, 0.01f)
        // vc37 原布局（trim 传 0，实测行盒 65.5 / 45.5）：内容底 551 设计 dp，超出首屏 101 设计 dp（= 202px），复现 M-02
        val before = SettingsActivity.settingsFirstScreenContentBottomDp(
            hasRollback = true,
            pageTitleTrimTopDp = 0f,
            pageTitleTrimBottomDp = 0f,
            panelTitleTrimTopDp = 0f,
            panelTitleTrimBottomDp = 0f,
        )
        assertEquals("vc37 布局模型 = 实测 551 设计 dp（对应屏内 y=1206px）", 551f, before, 0.01f)
        assertTrue("vc37 首屏溢出（M-02 根因：检查菜单更新落在首屏之外）", before > viewport)
        // vc38：有回滚（最坏情况）时「检查菜单更新」完整落在首屏，距视口底留 ≥ 8 设计 dp（焦点环不贴底不被裁）
        val after = SettingsActivity.settingsFirstScreenContentBottomDp(hasRollback = true)
        assertTrue("vc38 首屏内容底 $after ≤ 首屏高 $viewport", after <= viewport)
        assertTrue("检查菜单更新底部距视口底 ${viewport - after} 设计 dp ≥ 8", viewport - after >= 8f)
        assertEquals("vc38 模型 437.5 设计 dp（对应屏内 y=979px，视口底 1004px）", 437.5f, after, 0.01f)
        assertTrue(
            "无回滚（内容首项即检查菜单更新）同样完整在首屏",
            SettingsActivity.settingsFirstScreenContentBottomDp(hasRollback = false) <= viewport,
        )
        // trim 常量只回收不可见 font padding：页标题 18/20、分组名 12/14，保留 ≥2 设计 dp 字形余量
        assertEquals(18f, SettingsActivity.PAGE_TITLE_TRIM_TOP_DP)
        assertEquals(20f, SettingsActivity.PAGE_TITLE_TRIM_BOTTOM_DP)
        assertEquals(12f, SettingsActivity.PANEL_TITLE_TRIM_TOP_DP)
        assertEquals(14f, SettingsActivity.PANEL_TITLE_TRIM_BOTTOM_DP)
        assertEquals(65.5f, SettingsActivity.PAGE_TITLE_BOX_DP, 0.01f)
        assertEquals(45.5f, SettingsActivity.PANEL_TITLE_BOX_DP, 0.01f)
        // 源码：页标题 / 分组名负竖向 margin；applySafeTitle 安全高仍在（不裁字）；间距常量未改
        val settings = src("SettingsActivity.kt")
        assertTrue(
            "页标题回收不可见 font padding（负竖向 margin）",
            settings.contains("topMargin = -dp(PAGE_TITLE_TRIM_TOP_DP)") &&
                settings.contains("bottomMargin = -dp(PAGE_TITLE_TRIM_BOTTOM_DP)"),
        )
        assertTrue(
            "分组名回收不可见 font padding（负竖向 margin）",
            settings.contains("topMargin -= dp(PANEL_TITLE_TRIM_TOP_DP)") &&
                settings.contains("bottomMargin = -dp(PANEL_TITLE_TRIM_BOTTOM_DP)"),
        )
        assertTrue(
            "applySafeTitle 安全高保留（不裁字）",
            settings.contains("TextMetrics.applySafeTitle(titleView)"),
        )
        assertTrue(
            "既有间距 / 行高常量不变（PANEL_TOP_DP 10 / ROW_HEIGHT_DP 36 / RULE_TITLE_TOP_DP 6 / PAGE_TITLE_HEIGHT_DP 30）",
            settings.contains("PANEL_TOP_DP = 10f") && settings.contains("ROW_HEIGHT_DP = 36f") &&
                settings.contains("RULE_TITLE_TOP_DP = 6f") && settings.contains("PAGE_TITLE_HEIGHT_DP = 30f"),
        )
        // 初始焦点仍落「检查菜单更新」+ 页首滚动归零（焦点落在首屏内可见按钮上）
        assertTrue(
            "初始焦点仍在「检查菜单更新」+ 页首归零",
            settings.contains("checkUpdateBtn.post { if (currentFocus == null) checkUpdateBtn.requestFocus() }") &&
                settings.contains("contentScroll.post { if (contentScroll.scrollY != 0) contentScroll.scrollTo(0, 0) }"),
        )
    }

    // ------------------------------------------------------------ helpers

    /** 去掉 KDoc / 行注释后的源码（只看真正的代码行，避免注释里提到旧值造成误判）。 */
    private fun codeOnly(src: String): String = src.lines()
        .filterNot {
            val t = it.trimStart()
            t.startsWith("*") || t.startsWith("//") || t.startsWith("/*")
        }
        .joinToString("\n")

    private fun src(name: String): String = File(File(appMainDir(), "java/com/yexingyu/howtocook/tv"), name).readText(Charsets.UTF_8)

    private fun appMainDir(): File {
        val candidates = listOf(
            File("src/main"),
            File("app/src/main"),
            File(System.getProperty("user.dir") ?: ".", "src/main"),
            File(System.getProperty("user.dir") ?: ".", "app/src/main"),
        )
        return candidates.firstOrNull { File(it, "AndroidManifest.xml").isFile }
            ?: error("找不到 app/src/main（cwd=${System.getProperty("user.dir")}）")
    }
}
