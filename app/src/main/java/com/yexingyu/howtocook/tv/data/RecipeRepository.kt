package com.yexingyu.howtocook.tv.data

import kotlinx.serialization.KSerializer
import kotlin.random.Random

/** 一次加载完成的离线数据集（recipes + search-index + placeholder + tips）。 */
data class RecipeCatalog(
    val recipesFile: RecipesFile,
    val searchIndex: SearchIndexFile,
    val placeholder: PlaceholderFile,
    val tips: List<Tip>,
    val palettes: PlaceholderPaletteMap,
)

data class CategorySummary(
    val key: String,
    val nameZh: String,
    val icon: String,
    val order: Int,
    /** 按真实菜谱统计。 */
    val count: Int,
    /** recipes.json 里声明的 count。 */
    val declaredCount: Int,
)

enum class MatchField {
    /** 精确：完整菜名 / 完整全拼 / 菜名整词结尾 / 全拼整词结尾（0.2.7 起）。 */
    EXACT,
    NAME,
    ALIAS,
    INGREDIENT,
    TOOLS,
    PINYIN,
    INITIALS,
    TAG,
    SEARCH_TEXT,
}

data class SearchHit(
    val recipe: Recipe,
    val entry: SearchEntry,
    val score: Int,
    val matchedOn: Set<MatchField>,
)

/**
 * 离线菜谱仓库：全部数据来自一个菜单数据包（内置 assets 或外部目录，见 [MenuPackRepository]），
 * 无网络、无数据库。
 *
 * 数据只在首次访问时解析一次（lazy，线程安全），之后都是内存查询。
 * [files] 为数据包内的相对路径（默认 `data/` 目录下的四个 JSON），[defaultSourceId] 为包级默认来源
 * （数据里缺 `sourceId` 时用它归一，内置包传 `howtocook`）。
 */
class RecipeRepository(
    private val source: AssetSource,
    private val random: Random = Random.Default,
    private val files: MenuPackFiles = MenuPackFiles(),
    private val defaultSourceId: String = SourceIds.DEFAULT,
) {
    private val catalogHolder: Lazy<RecipeCatalog> =
        lazy(LazyThreadSafetyMode.SYNCHRONIZED) { loadCatalog() }

    private val recipesHolder: Lazy<List<Recipe>> =
        lazy(LazyThreadSafetyMode.SYNCHRONIZED) { catalog.recipesFile.recipes }

    private val recipeByIdHolder: Lazy<Map<String, Recipe>> =
        lazy(LazyThreadSafetyMode.SYNCHRONIZED) { recipes.associateBy { it.id } }

    private val recipeByUidHolder: Lazy<Map<String, Recipe>> =
        lazy(LazyThreadSafetyMode.SYNCHRONIZED) { recipes.associateBy { it.uid } }

    private val entryByIdHolder: Lazy<Map<String, SearchEntry>> =
        lazy(LazyThreadSafetyMode.SYNCHRONIZED) { catalog.searchIndex.entries.associateBy { it.id } }

    private val categoryCountHolder: Lazy<Map<String, Int>> =
        lazy(LazyThreadSafetyMode.SYNCHRONIZED) { recipes.groupingBy { it.category }.eachCount() }

    private val catalog: RecipeCatalog get() = catalogHolder.value
    private val recipes: List<Recipe> get() = recipesHolder.value
    private val recipeById: Map<String, Recipe> get() = recipeByIdHolder.value
    private val recipeByUidMap: Map<String, Recipe> get() = recipeByUidHolder.value
    private val entryById: Map<String, SearchEntry> get() = entryByIdHolder.value

    /** 触发一次完整加载（可在后台线程预热；重复调用只解析一次）。 */
    fun preload(): RecipeCatalog = catalog

    fun catalog(): RecipeCatalog = catalog

    fun allRecipes(): List<Recipe> = recipes

    val recipeCount: Int get() = recipes.size

    fun recipeById(id: String): Recipe? = recipeById[id]

    /** 按全局键 uid（`sourceId:id`）取菜谱（收藏 / 最近观看 / 进度都用 uid 作键）。 */
    fun recipeByUid(uid: String): Recipe? = recipeByUidMap[uid]

    /** 按给定 uid 顺序取菜谱，未知 uid 自动跳过（收藏 / 最近观看用）。 */
    fun recipesByUids(uids: List<String>): List<Recipe> = uids.mapNotNull { recipeByUidMap[it] }

    /** 按给定 id 顺序取菜谱，未知 id 自动跳过（兼容旧调用）。 */
    fun recipesByIds(ids: List<String>): List<Recipe> = ids.mapNotNull { recipeById[it] }

    /** 多源预留：按来源筛选（null / 空白 = 全部）。 */
    fun recipesBySource(sourceId: String?): List<Recipe> =
        if (sourceId.isNullOrBlank()) recipes else recipes.filter { it.sourceId == sourceId }

    /** 多源预留：当前仓库出现过的来源 id（首次出现顺序）。 */
    fun sourceIds(): List<String> = recipes.map { it.sourceId }.distinct()

    /** 数据包内的相对路径（如 `covers/xxx.webp`）按数据包根解析成图片加载器 URI。 */
    fun packFileUri(relativePath: String): String? = source.uri(relativePath)

    /** 封面 URI：内置包为 `file:///android_asset/<rel>`，外部数据包为 `file://<包根>/<rel>`；占位封面返回 null。 */
    fun coverUri(recipe: Recipe, full: Boolean = false): String? {
        val path = if (full) {
            recipe.fullCoverAssetPath ?: recipe.coverAssetPath
        } else {
            recipe.coverAssetPath
        }
        if (!recipe.hasCover || path.isNullOrBlank()) return null
        return source.uri(path)
    }

    fun recipeByAsciiId(asciiId: String): Recipe? =
        recipes.firstOrNull { it.asciiId.equals(asciiId, ignoreCase = true) }

    /**
     * 按分类取菜谱；[categoryKey] 为空或 [ALL_CATEGORIES] 时返回全部。
     * 结果保持 recipes.json 的原始顺序（即 README 索引顺序）。
     */
    fun recipesByCategory(categoryKey: String?): List<Recipe> {
        if (categoryKey.isNullOrBlank() || categoryKey == ALL_CATEGORIES) return recipes
        return recipes.filter { it.category == categoryKey }
    }

    fun categories(): List<CategorySummary> {
        val declared = catalog.recipesFile.categories
        val actual = categoryCountHolder.value
        val summaries = declared
            .sortedBy { it.order }
            .map { info ->
                CategorySummary(
                    key = info.key,
                    nameZh = info.nameZh,
                    icon = info.icon,
                    order = info.order,
                    count = actual[info.key] ?: 0,
                    declaredCount = info.count,
                )
            }
            .toMutableList()
        // 声明里没有、数据里出现的分类也要露出来（当前数据为 0 条，留作防御）。
        declared.map { it.key }.toSet().let { known ->
            actual.filterKeys { it !in known }.forEach { (key, count) ->
                summaries += CategorySummary(
                    key = key,
                    nameZh = key,
                    icon = "",
                    order = Int.MAX_VALUE,
                    count = count,
                    declaredCount = 0,
                )
            }
        }
        return summaries
    }

    fun coverStatusCounts(): Map<String, Int> = recipes.groupingBy { it.coverStatus }.eachCount()

    fun hasCoverRecipes(): List<Recipe> = recipes.filter { it.hasCover }

    fun placeholderRecipes(): List<Recipe> = recipes.filter { !it.hasCover }

    fun tips(): List<Tip> = catalog.tips

    fun placeholderPalette(categoryKey: String?): PlaceholderPalette =
        catalog.palettes.forCategory(categoryKey)

    fun searchIndex(): SearchIndexFile = catalog.searchIndex

    fun hotKeywords(): List<HotKeyword> = catalog.searchIndex.hotKeywords

    fun ingredientFacets(): List<IngredientFacet> = catalog.searchIndex.ingredientFacets

    /**
     * 搜索（0.2.7 起 26 键 QWERTY 键盘：自动识别首字母 / 全拼 / 精确，无需切换模式）：
     * - 精确 [MatchField.EXACT]（排最前）：完整菜名（`拔丝土豆`）、完整全拼（`basitudou`）、
     *   菜名整词结尾（`红烧肉` → 简易 / 南派 / 徽派 / 湖南家常红烧肉）、全拼整词结尾（`hongshaorou` → 同 4 道）；
     *   整词结尾要求查询长度 ≥ [EXACT_SUFFIX_MIN]，避免两字查询过宽；
     * - 菜名 / 别名子串（`红烧`、`酸梅汤`）；
     * - 首字母 [MatchField.INITIALS]：`hsr` → 红烧肉系列、`bstd` → 拔丝土豆（全等 > 前缀 > 整词结尾 > 中段）；
     * - 全拼 [MatchField.PINYIN]：前缀（`hongshao` / `mala` / `mapo`）> 中段（`hongshao` 也能命中简易红烧肉）；
     * - 原料 / 厨具 / 标签 / 正文兜底（数据层保留原料匹配字段；搜索页不再展示原料推荐区块）。
     * 结果按权重降序（同分按菜名长度、菜名）。
     */
    fun search(query: String, limit: Int = DEFAULT_SEARCH_LIMIT): List<SearchHit> {
        val q = normalizeQuery(query)
        if (q.isEmpty() || limit <= 0) return emptyList()
        val asciiQuery = q.all { it.code < 0x80 }

        val hits = ArrayList<SearchHit>()
        for (entry in catalog.searchIndex.entries) {
            val recipe = recipeById[entry.id] ?: continue
            val matched = LinkedHashSet<MatchField>()
            var score = 0
            val name = entry.name.lowercase()
            val pinyin = entry.pinyin.lowercase()
            val initials = entry.initials.lowercase()

            // 1) 精确：完整菜名 / 完整全拼 / 菜名整词结尾 / 全拼整词结尾
            when {
                name == q -> {
                    score += 1000
                    matched += MatchField.EXACT
                    matched += MatchField.NAME
                }
                asciiQuery && pinyin.isNotEmpty() && pinyin == q -> {
                    score += 960
                    matched += MatchField.EXACT
                    matched += MatchField.PINYIN
                }
                q.length >= EXACT_SUFFIX_MIN && name.endsWith(q) -> {
                    score += 900
                    matched += MatchField.EXACT
                    matched += MatchField.NAME
                }
                q.length >= EXACT_SUFFIX_MIN && asciiQuery && pinyin.endsWith(q) -> {
                    score += 860
                    matched += MatchField.EXACT
                    matched += MatchField.PINYIN
                }
                name.startsWith(q) -> {
                    score += 720
                    matched += MatchField.NAME
                }
                name.contains(q) -> {
                    score += 520
                    matched += MatchField.NAME
                }
            }

            entry.aliases.forEach { alias ->
                val a = alias.lowercase()
                if (a.isNotEmpty() && a.contains(q)) {
                    score += if (a == q) 460 else 430
                    matched += MatchField.ALIAS
                }
            }

            entry.ingredients.forEach { ingredient ->
                val text = ingredient.lowercase()
                if (text.isNotEmpty() && text.contains(q)) {
                    score += if (text == q) 300 else 240
                    matched += MatchField.INGREDIENT
                }
            }

            if (entry.tools.any { it.lowercase().contains(q) }) {
                score += 180
                matched += MatchField.TOOLS
            }

            if (entry.tags.any { it.lowercase().contains(q) }) {
                score += 140
                matched += MatchField.TAG
            }

            if (asciiQuery) {
                // 2) 首字母：全等 > 前缀 > 整词结尾 > 中段（hsr → 简易 / 南派 / 徽派 / 湖南家常红烧肉）
                when {
                    initials == q -> {
                        score += 460
                        matched += MatchField.INITIALS
                    }
                    initials.startsWith(q) -> {
                        score += 380
                        matched += MatchField.INITIALS
                    }
                    q.length >= EXACT_SUFFIX_MIN && initials.endsWith(q) -> {
                        score += 340
                        matched += MatchField.INITIALS
                    }
                    initials.isNotEmpty() && initials.contains(q) -> {
                        score += 260
                        matched += MatchField.INITIALS
                    }
                }
                // 3) 全拼：前缀（hongshao / mala / mapo）> 中段（hongshao → 简易红烧肉）；已精确命中全拼的不重复计分
                if (MatchField.EXACT !in matched && pinyin.isNotEmpty()) {
                    when {
                        pinyin.startsWith(q) -> {
                            score += 340
                            matched += MatchField.PINYIN
                        }
                        q.length >= EXACT_SUFFIX_MIN && pinyin.contains(q) -> {
                            score += 240
                            matched += MatchField.PINYIN
                        }
                    }
                }
            }

            if (score == 0) {
                val searchText = recipe.searchText.lowercase()
                if (searchText.contains(q)) {
                    score += 60
                    matched += MatchField.SEARCH_TEXT
                }
            }

            if (matched.isNotEmpty()) {
                hits += SearchHit(recipe, entry, score, matched)
            }
        }

        hits.sortWith(
            compareByDescending<SearchHit> { it.score }
                .thenBy { it.entry.name.length }
                .thenBy { it.entry.name },
        )
        return if (hits.size <= limit) hits else hits.subList(0, limit).toList()
    }

    /** 数据层按原料名精确反查（保留给数据层 / 单测；搜索页 0.2.7 起不再展示原料推荐区块）。 */
    fun recipesByIngredient(ingredient: String): List<Recipe> {
        val key = ingredient.trim()
        if (key.isEmpty()) return emptyList()
        return catalog.searchIndex.entries
            .filter { entry -> entry.ingredients.any { it == key } }
            .mapNotNull { recipeById[it.id] }
    }

    /** 「今晚吃什么」：在真实菜谱里随机挑一道，可排除刚看过的那道。 */
    fun randomRecipe(excludeId: String? = null): Recipe? {
        val pool = if (excludeId == null) {
            recipes
        } else {
            recipes.filter { it.id != excludeId }.ifEmpty { recipes }
        }
        if (pool.isEmpty()) return null
        return pool[random.nextInt(pool.size)]
    }

    private fun normalizeQuery(raw: String): String =
        raw.trim().lowercase().replace(Regex("\\s+"), "")

    private fun loadCatalog(): RecipeCatalog {
        val rawRecipesFile = readJson(files.recipes, RecipesFile.serializer())
        val packSourceId = when {
            rawRecipesFile.sourceId.isNotBlank() && rawRecipesFile.sourceId != SourceIds.DEFAULT ->
                rawRecipesFile.sourceId
            defaultSourceId.isNotBlank() -> defaultSourceId
            else -> SourceIds.DEFAULT
        }
        val recipesFile = if (packSourceId == SourceIds.DEFAULT) {
            rawRecipesFile
        } else {
            rawRecipesFile.copy(
                sourceId = packSourceId,
                recipes = rawRecipesFile.recipes.map { recipe ->
                    if (recipe.sourceId == SourceIds.DEFAULT) recipe.copy(sourceId = packSourceId) else recipe
                },
            )
        }

        val rawSearchIndex = readJson(files.searchIndex, SearchIndexFile.serializer())
        val searchIndex = if (packSourceId == SourceIds.DEFAULT) {
            rawSearchIndex
        } else {
            rawSearchIndex.copy(
                entries = rawSearchIndex.entries.map { entry ->
                    if (entry.sourceId == SourceIds.DEFAULT) entry.copy(sourceId = packSourceId) else entry
                },
            )
        }
        val placeholder = readJson(files.placeholder, PlaceholderFile.serializer())
        // 外部数据包可能不带 tips（正式数据包 zip 只要求 menu-pack / recipes / search-index / placeholder / covers）；
        // 缺省时 tips 为空列表，内置包仍读 assets/data/tips.json（19 篇）。
        val tipsFile = if (files.tips.isBlank() || !source.exists(files.tips)) {
            TipsFile()
        } else {
            readJson(files.tips, TipsFile.serializer())
        }
        return RecipeCatalog(
            recipesFile = recipesFile,
            searchIndex = searchIndex,
            placeholder = placeholder,
            tips = tipsFile.tips,
            palettes = PlaceholderPalettes.from(placeholder),
        )
    }

    private fun <T> readJson(path: String, serializer: KSerializer<T>): T {
        require(source.exists(path)) { "assets 缺少 $path" }
        val text = source.open(path).use { stream -> stream.readBytes().toString(Charsets.UTF_8) }
        return HowToCookJson.decodeFromString(serializer, text)
    }

    companion object {
        const val ALL_CATEGORIES = "all"
        const val DEFAULT_SEARCH_LIMIT = 60

        /** 精确「整词结尾」匹配的最短查询长度（`红烧肉` / `hongshaorou` 都 ≥3；两字查询不做结尾精确）。 */
        const val EXACT_SUFFIX_MIN = 3
    }
}
