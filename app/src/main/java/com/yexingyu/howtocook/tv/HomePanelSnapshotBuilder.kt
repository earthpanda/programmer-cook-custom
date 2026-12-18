package com.yexingyu.howtocook.tv

import com.yexingyu.howtocook.tv.data.Recipe
import com.yexingyu.howtocook.tv.data.RecipeRepository
import com.yexingyu.howtocook.tv.logic.DeepLinks
import com.yexingyu.howtocook.tv.logic.PanelCategoryInput
import com.yexingyu.howtocook.tv.logic.PanelCoverUris
import com.yexingyu.howtocook.tv.logic.PanelDish
import com.yexingyu.howtocook.tv.logic.PanelInputs
import com.yexingyu.howtocook.tv.logic.PanelLeadPicker
import com.yexingyu.howtocook.tv.logic.PanelProtocol
import com.yexingyu.howtocook.tv.logic.PanelSnapshotBuilder
import com.yexingyu.howtocook.tv.logic.TonightPicker

/**
 * 组装 GenTV GHCP `media_grid` 9 卡快照（v2 映射：今晚吃什么 lead + 今日推荐 / 继续做饭叠卡 +
 * 分类（荤菜 / 素菜 / 汤与粥）+ 快捷入口（全部菜谱 / 我的收藏 / 最近观看；0.2.8 口径不再有食材推荐卡））。
 * 每次请求按当前数据包 + 本地状态（收藏 / 最近 / 做饭进度）实时构建，收藏 / 最近变化后下次请求即反映。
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
        val dailyRecipe = TonightPicker(repo).pickForDate(dateKey)
        val tonightRecipe = pickTonight(repo, dateKey, dailyRecipe)

        val store = app.userStore
        val progressEntry = store.inProgressRecents().firstOrNull()
        val progressRecipe = progressEntry?.let { repo.recipeByUid(it.uid) }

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
            continueDish = panelDish(pkg, progressRecipe),
            continueStep = progressEntry?.stepNumber ?: 0,
            continueTotal = progressEntry?.stepTotal ?: 0,
            continuePercent = progressEntry?.percent ?: 0,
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

    /** 构建异常时的兜底快照（不依赖数据包，静态 9 卡）。 */
    fun buildFallback(mediaGridSupported: Boolean, nowMillis: Long = System.currentTimeMillis()): String =
        PanelSnapshotBuilder.fallback(DeepLinks.dateKey(nowMillis), activityComponent(), mediaGridSupported)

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
            else -> null
        }
        preferred?.let { name ->
            repo.allRecipes().firstOrNull { it.name == name && it.category == key && it.hasCover }
        }?.let { return it }
        return repo.recipesByCategory(key).firstOrNull { it.hasCover } ?: repo.recipesByCategory(key).firstOrNull()
    }
}
