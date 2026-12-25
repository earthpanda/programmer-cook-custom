package com.yexingyu.howtocook.tv

import com.yexingyu.howtocook.tv.data.Recipe
import com.yexingyu.howtocook.tv.data.RecipeRepository
import com.yexingyu.howtocook.tv.logic.DeepLinks
import com.yexingyu.howtocook.tv.logic.PanelCategoryInput
import com.yexingyu.howtocook.tv.logic.PanelCoverUris
import com.yexingyu.howtocook.tv.logic.PanelDish
import com.yexingyu.howtocook.tv.logic.PanelInputs
import com.yexingyu.howtocook.tv.logic.PanelLayout
import com.yexingyu.howtocook.tv.logic.PanelLayoutDish
import com.yexingyu.howtocook.tv.logic.PanelLayoutInputs
import com.yexingyu.howtocook.tv.logic.PanelLayoutResourceIds
import com.yexingyu.howtocook.tv.logic.PanelLeadPicker
import com.yexingyu.howtocook.tv.logic.PanelProtocol
import com.yexingyu.howtocook.tv.logic.PanelSnapshotBuilder
import com.yexingyu.howtocook.tv.logic.TonightPicker

/**
 * 组装 GenTV GHCP `media_grid` 9 卡快照（v2 映射：今晚吃什么 lead + 今日推荐 / 早餐叠卡 +
 * 分类（荤菜 / 素菜 / 汤与粥）+ 快捷入口（全部菜谱 / 我的收藏 / 最近观看；0.2.8 口径不再有食材推荐卡））。
 * 0.5.0 整改①：第 3 张叠卡改为「早餐」分类卡（真实计数 + 早餐代表封面 +
 * `howtocooktv://category/breakfast`）；9 卡数量 / 布局 / 协议（protocolMajor=1、只校验协议不校验 UID、
 * 快照 ≤ 65,536 B、ttl 60）不变。
 * 每次请求按当前数据包 + 本地状态（收藏 / 最近）实时构建，收藏 / 最近变化后下次请求即反映。
 */
class HomePanelSnapshotBuilder(private val app: HowToCookApplication) {

    fun activityComponent(): String =
        PanelProtocol.flattenShort(app.packageName, MainActivity::class.java.name)

    fun build(mediaGridSupported: Boolean, nowMillis: Long = System.currentTimeMillis()): String {
        val repo = app.repository
        repo.preload()
        val dateKey = DeepLinks.dateKey(nowMillis)
        val pkg = app.packageName

        // 今日推荐 = 首页 Hero 同源同种子（yyyyMMdd）；今晚吃什么 = 当天另一条种子（排除今日推荐，随机/当天菜）
        // 0.4.0（方案 §10）：面板 lead 走 PanelLeadPicker —— 主食优先、正常情况下永不 drink（策略见该对象 KDoc）
        val (dailyRecipe, tonightRecipe) = pickDailyAndTonight(repo, dateKey)

        val store = app.userStore
        val breakfastCount = repo.categories().firstOrNull { it.key == BREAKFAST_KEY }?.count
            ?: repo.recipesByCategory(BREAKFAST_KEY).size
        val breakfastRepresentative = categoryRepresentative(repo, BREAKFAST_KEY)

        val favoriteUids = store.favoriteUids()
        val favoriteFirst = repo.recipesByUids(favoriteUids.take(1)).firstOrNull()
        val recents = store.recents()
        val recentFirst = recents.firstOrNull()?.let { repo.recipeByUid(it.uid) }

        val fallbackRecipe = pickByName(repo, "拔丝土豆")
            ?: repo.allRecipes().firstOrNull { it.hasCover }
            ?: repo.allRecipes().firstOrNull()

        val categoryInputs = PanelSnapshotBuilder.CATEGORY_SLOTS.map { (key, nameZh) ->
            val count = repo.categories().firstOrNull { it.key == key }?.count ?: repo.recipesByCategory(key).size
            PanelCategoryInput(
                key = key,
                nameZh = nameZh,
                count = count,
                coverCardUri = coverCard(pkg, categoryRepresentative(repo, key)),
            )
        }
        val catalogRecipe = repo.allRecipes().firstOrNull { it.hasCover } ?: fallbackRecipe

        val inputs = PanelInputs(
            dateKey = dateKey,
            activityComponent = activityComponent(),
            daily = panelDish(pkg, dailyRecipe),
            tonight = panelDish(pkg, tonightRecipe),
            breakfastCount = breakfastCount,
            breakfastCoverUri = coverCard(pkg, breakfastRepresentative),
            categories = categoryInputs,
            catalogCount = repo.recipeCount,
            catalogCoverUri = coverCard(pkg, catalogRecipe),
            favoriteCount = favoriteUids.size,
            favoriteCoverUri = coverCard(pkg, favoriteFirst),
            recentCount = recents.size,
            recentCoverUri = coverCard(pkg, recentFirst),
            fallbackCoverUri = coverCard(pkg, fallbackRecipe),
        )
        return PanelSnapshotBuilder.build(inputs, mediaGridSupported)
    }

    private companion object {
        const val BREAKFAST_KEY = "breakfast"
    }

    /** 构建异常时的兜底快照（不依赖数据包，静态 9 卡）。 */
    fun buildFallback(mediaGridSupported: Boolean, nowMillis: Long = System.currentTimeMillis()): String =
        PanelSnapshotBuilder.fallback(DeepLinks.dateKey(nowMillis), activityComponent(), mediaGridSupported)

    /**
     * 构建 GenTV GHCP 1 声明式 `layout` 快照（vc48 A「墨瓷深夜食堂 · 暖暮胡桃」色调优化版；仅当 REQUEST 带 `layout >= 1` 时由服务调用）。
     * 动态数据全部取真实值：tonight / daily 与 `media_grid` 同一套挑选逻辑（同 yyyyMMdd 种子）、
     * recent 取 `UserStore.recents()` 首条、收藏数取 `favoriteUids().size`、全部菜谱数取 `recipeCount`、
     * 右栏 4 个分类（荤菜 / 素菜 / 汤与粥 / 早餐）道数取 `recipes.json` 分类真实统计（111 / 65 / 24 / 25）；
     * 封面继续走现行 `PanelCoverProvider` 的 `content://` 约定，
     * 整屏背景 / 印章 / 入口图 / 分类图标走 `res/drawable-nodpi/` 新资源的十进制 resource id。
     * `layoutWidthDp` / `layoutHeightDp` 为 REQUEST 带来的真实画布（dp），由 [PanelLayout] 按 1148×420 设计基等比缩放
     * （真机 1148×420 → k = 1）；任一 ≤ 0 时回退设计基（k = 1）。
     * 构建失败（数据异常 / 自检不通过）时抛异常，由 `HowToCookHomeContentService` 回退 `media_grid` / `media_row`。
     */
    fun buildLayout(
        layoutWidthDp: Int = 0,
        layoutHeightDp: Int = 0,
        nowMillis: Long = System.currentTimeMillis(),
    ): String {
        val repo = app.repository
        repo.preload()
        val dateKey = DeepLinks.dateKey(nowMillis)
        val pkg = app.packageName
        val (dailyRecipe, tonightRecipe) = pickDailyAndTonight(repo, dateKey)
        val store = app.userStore
        val favoriteUids = store.favoriteUids()
        val recentFirst = store.recents().firstOrNull()?.let { repo.recipeByUid(it.uid) }
        val categories = repo.categories()
        val inputs = PanelLayoutInputs(
            dateKey = dateKey,
            activityComponent = activityComponent(),
            packageName = pkg,
            hero = layoutDish(pkg, tonightRecipe),
            daily = layoutDish(pkg, dailyRecipe),
            recent = layoutDish(pkg, recentFirst),
            favoriteCount = favoriteUids.size,
            catalogCount = repo.recipeCount,
            categoryCounts = PanelLayout.CATEGORY_ROWS.associate { row ->
                row.key to (categories.firstOrNull { it.key == row.key }?.count ?: repo.recipesByCategory(row.key).size)
            },
            layoutWidthDp = layoutWidthDp,
            layoutHeightDp = layoutHeightDp,
        )
        return PanelLayout.build(inputs, layoutResources())
    }

    /** layout 构建异常时的兜底快照（无数据：静态文案 + `panel_*` 兜底图，仍是合法 layout）。 */
    fun buildLayoutFallback(
        layoutWidthDp: Int = 0,
        layoutHeightDp: Int = 0,
        nowMillis: Long = System.currentTimeMillis(),
    ): String = PanelLayout.fallback(
        DeepLinks.dateKey(nowMillis),
        activityComponent(),
        app.packageName,
        layoutResources(),
        layoutWidthDp = layoutWidthDp,
        layoutHeightDp = layoutHeightDp,
    )

    private fun layoutResources(): PanelLayoutResourceIds = PanelLayoutResourceIds.of(
        PanelLayout.RES_BG to R.drawable.panel_bg_midnight_ceramic_warm,
        PanelLayout.RES_SEAL to R.drawable.seal_a_gold,
        PanelLayout.RES_ENTRY_FAV to R.drawable.panel_entry_fav_a,
        PanelLayout.RES_ENTRY_CATALOG to R.drawable.panel_entry_catalog_a,
        PanelLayout.RES_ENTRY_SEARCH to R.drawable.panel_entry_search_a,
        PanelLayout.RES_HERO_FALLBACK to R.drawable.panel_hero_tonight,
        PanelLayout.RES_DAILY_FALLBACK to R.drawable.panel_entry_daily,
        PanelLayout.RES_RECENT_FALLBACK to R.drawable.panel_entry_recent,
        "ic_cat_huncai" to R.drawable.ic_cat_huncai,
        "ic_cat_sucai" to R.drawable.ic_cat_sucai,
        "ic_cat_tangzhou" to R.drawable.ic_cat_tangzhou,
        "ic_cat_zaocan" to R.drawable.ic_cat_zaocan,
    )

    private fun layoutDish(pkg: String, recipe: Recipe?): PanelLayoutDish? {
        if (recipe == null) return null
        return PanelLayoutDish(
            id = recipe.id,
            name = recipe.name,
            difficulty = recipe.difficulty,
            calories = recipe.calories,
            estimatedMinutes = recipe.estimatedMinutes,
            summary = recipe.summary,
            coverCardUri = coverCard(pkg, recipe),
            coverFullUri = recipe.takeIf { it.hasCover }?.let {
                PanelCoverUris.fullUri(pkg, it.fullCoverAssetPath ?: it.coverAssetPath)
            },
        )
    }

    /** 今日推荐（首页 Hero 同 yyyyMMdd 种子）+ 今晚主推（[PanelLeadPicker]，排除今日推荐）。 */
    private fun pickDailyAndTonight(repo: RecipeRepository, dateKey: Int): Pair<Recipe?, Recipe?> {
        val daily = TonightPicker(repo).pickForDate(dateKey)
        val tonight = pickTonight(repo, dateKey, daily)
        return daily to tonight
    }

    private fun panelDish(pkg: String, recipe: Recipe?): PanelDish? {
        if (recipe == null) return null
        return PanelDish(
            name = recipe.name,
            difficulty = recipe.difficulty,
            calories = recipe.calories,
            coverCardUri = coverCard(pkg, recipe),
            coverFullUri = PanelCoverUris.fullUri(pkg, recipe.fullCoverAssetPath ?: recipe.coverAssetPath),
        )
    }

    private fun coverCard(pkg: String, recipe: Recipe?): String? =
        recipe?.takeIf { it.hasCover }?.let { PanelCoverUris.cardUri(pkg, it.coverAssetPath) }

    /**
     * 面板 lead「今晚吃什么」：委托给纯逻辑 [PanelLeadPicker]（主食优先、非饮品正餐回退、极端兜底不崩、
     * `yyyyMMdd` 种子确定性、排除 [daily]）。本方法只负责取数据包全量菜谱。
     */
    private fun pickTonight(repo: RecipeRepository, dateKey: Int, daily: Recipe?): Recipe? =
        PanelLeadPicker.pick(repo.allRecipes(), dateKey, daily)

    private fun pickByName(repo: RecipeRepository, name: String): Recipe? =
        repo.allRecipes().firstOrNull { it.name == name && it.hasCover }

    private fun categoryRepresentative(repo: RecipeRepository, key: String): Recipe? {
        val preferred = when (key) {
            "meat_dish" -> "宫保鸡丁"
            "vegetable_dish" -> "酸辣土豆丝"
            "soup" -> "紫菜蛋花汤"
            "breakfast" -> "手抓饼"
            else -> null
        }
        preferred?.let { name ->
            repo.allRecipes().firstOrNull { it.name == name && it.category == key && it.hasCover }
        }?.let { return it }
        return repo.recipesByCategory(key).firstOrNull { it.hasCover } ?: repo.recipesByCategory(key).firstOrNull()
    }
}
