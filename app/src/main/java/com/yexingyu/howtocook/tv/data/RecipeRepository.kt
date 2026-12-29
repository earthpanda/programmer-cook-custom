package com.yexingyu.howtocook.tv.data

import com.yexingyu.howtocook.tv.StartupTrace
import com.yexingyu.howtocook.tv.logic.RecipeFilters
import kotlinx.serialization.KSerializer
import java.io.File
import java.util.Collections
import kotlin.random.Random

/** 一次加载完成的离线数据集（recipes + search-index + placeholder + tips）。 */
data class RecipeCatalog(
    val recipesFile: RecipesFile,
    val searchIndex: SearchIndexFile,
    val placeholder: PlaceholderFile,
    val tips: List<Tip>,
    val palettes: PlaceholderPaletteMap,
)

/**
 * vc30：首页首屏快速数据（[preloadHome] 的结果）。
 * - [recipes]：与全量菜谱同序同 id，但只保证首页渲染字段（菜名 / 分类 / 简介 / 时长 / 难度 / 热量 / 封面 / 标签 / 工具）
 *   以及「空气炸锅」场景筛选结果；steps / ingredients / 搜索索引 / tips 等仍需 [RecipeRepository.preload] 全量解析；
 * - [complete]：true = 没有首页索引（外部数据包）已回退全量解析，[recipes] 即完整菜谱；
 *   false = 轻量索引，全量数据由后台补齐。
 */
data class HomeCatalog(
    val recipes: List<Recipe>,
    val palettes: PlaceholderPaletteMap,
    val complete: Boolean,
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
    /** vc31：外部数据包首页索引扫描缓存的目录（null = 不缓存；单测默认不落盘）。 */
    private val homeCacheDir: File? = null,
    /** vc31：缓存键（`<packId>-v<packVersion>`；空 = 不缓存）。 */
    private val homeCacheKey: String = "",
) {
    private val catalogHolder: Lazy<RecipeCatalog> =
        lazy(LazyThreadSafetyMode.SYNCHRONIZED) { loadCatalog() }

    /** vc30：首页快速索引（有 `data/home-index.json` 时只解析首页字段；否则回退完整目录）。 */
    private val homeHolder: Lazy<HomeCatalog> =
        lazy(LazyThreadSafetyMode.SYNCHRONIZED) { loadHomeCatalog() }

    private val homeByIdHolder: Lazy<Map<String, Recipe>> =
        lazy(LazyThreadSafetyMode.SYNCHRONIZED) { homeRecipes().associateBy { it.id } }

    private val homeByUidHolder: Lazy<Map<String, Recipe>> =
        lazy(LazyThreadSafetyMode.SYNCHRONIZED) { homeRecipes().associateBy { it.uid } }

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

    /** vc61（SEARCH-FAST-BACK S1）：首字母预计算索引（首次首字母查询时按当前目录构建；null = 未就绪 → 全量扫描）。 */
    private val fastIndexRef = java.util.concurrent.atomic.AtomicReference<SearchFastIndex?>(null)

    /** vc61：纯首字母查询结果备忘（完整列表，不含 limit 截断；上限 [INITIALS_MEMO_CAP] 条）。 */
    private val initialsMemo = java.util.LinkedHashMap<String, List<SearchHit>>()

    /** 首字母预计算索引是否已就绪（未就绪时 [search] 走全量扫描，结果一致）。 */
    val isSearchFastIndexReady: Boolean get() = fastIndexRef.get() != null

    /** 丢弃首字母预计算索引与结果备忘（下次搜索按当前目录重建；换数据包本身会换新仓库实例）。 */
    fun invalidateSearchFastIndex() {
        fastIndexRef.set(null)
        synchronized(initialsMemo) { initialsMemo.clear() }
    }

    /** 预热首字母索引（可放后台线程）；返回是否就绪。失败/异常 → false（调用方继续走全量扫描）。 */
    fun warmSearchFastIndex(): Boolean = fastIndexOrNull() != null

    private fun fastIndexOrNull(): SearchFastIndex? {
        fastIndexRef.get()?.let { return it }
        return try {
            val built = SearchFastIndex.build(catalog.searchIndex.entries, recipeById)
            fastIndexRef.compareAndSet(null, built)
            fastIndexRef.get()
        } catch (t: Throwable) {
            null
        }
    }

    /**
     * 触发一次完整加载（可在后台线程预热；重复调用只解析一次）。
     * vc29：除 catalog（4 个 JSON）外，把页面首帧会读到的派生缓存（recipes 列表 / id 与 uid 索引 / 分类计数）
     * 也一并在调用线程（Dispatchers.IO 或进程启动预热线程）算好，避免首次 `recipeCount` / `categories()` /
     * `recipeById` 落到主线程上做 map 构建。
     */
    /**
     * CATALOG-UX P2（vc60）：全量目录是否**已经解析完成**（缓存/后台预热命中判定，**不触发解析**）。
     *
     * 为 true 时 [preload] / [catalog] / [allRecipes] 等都直接读内存里的已解析结果，
     * 页面可据此跳过 `Dispatchers.IO` 那一跳与「正在加载菜谱…」占位帧（热切换走同步快路径）。
     */
    val isCatalogLoaded: Boolean get() = catalogHolder.isInitialized()

    fun preload(): RecipeCatalog {
        val loaded = catalog
        recipesHolder.value
        recipeByIdHolder.value
        recipeByUidHolder.value
        categoryCountHolder.value
        // vc61：后台预热首字母预计算索引（放在 IO 线程的 preload 里，首字母查询第一次就不冷；失败不影响）
        runCatching { fastIndexOrNull() }
        return loaded
    }

    /**
     * vc30：首页首屏快速加载（可在后台线程提前预热；重复调用只解析一次）。
     * - 随包存在 `data/home-index.json` → 只解析首页字段（~235KB，冷启动 ~50ms 级），
     *   与全量菜谱同序同 id，可直接驱动 Hero / 一桌菜 / 5 个场景行；
     * - 外部数据包 / 索引缺失 / 索引异常 → 回退完整目录 [catalog]（complete = true）。
     * 全量数据（steps / 搜索索引 / tips）仍由 [preload] 解析；首页只读 [homeRecipes] / [homeRecipeById] 等轻量接口。
     */
    fun preloadHome(): HomeCatalog = homeHolder.value

    /** 首页渲染用菜谱列表（轻量索引或全量回退；同序同 id）。 */
    fun homeRecipes(): List<Recipe> = homeHolder.value.recipes

    /** 首页侧栏离线数（= 首页菜谱条数；不触发全量解析）。 */
    val homeRecipeCount: Int get() = homeHolder.value.recipes.size

    fun homePalettes(): PlaceholderPaletteMap = homeHolder.value.palettes

    /** 首页用的 id 查询（只保证首页字段）；其它页面仍走全量 [recipeById]。 */
    fun homeRecipeById(id: String): Recipe? = homeByIdHolder.value[id]

    /** 首页用的 uid 顺序查询（今晚菜单 / 一桌菜）。 */
    fun homeRecipesByUids(uids: List<String>): List<Recipe> = uids.mapNotNull { homeByUidHolder.value[it] }

    fun catalog(): RecipeCatalog = catalog

    fun allRecipes(): List<Recipe> = recipes

    /** 菜谱总数：首页走轻量索引即可得（不触发 3MB recipes.json 全量解析）。 */
    val recipeCount: Int get() = homeRecipeCount

    fun recipeById(id: String): Recipe? = recipeById[id]

    /** 按全局键 uid（`sourceId:id`）取菜谱（收藏 / 最近观看 / 今晚菜单都用 uid 作键）。 */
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
        // vc61（SEARCH-FAST-BACK S1）：纯首字母查询（a–z、1–4 位）走预计算索引——候选倒排 + 预小写字段；
        // 重复查询走备忘；索引未就绪 / 构建失败 → 回退全量扫描（两边共用 scoreEntry，结果逐条一致）。
        if (SearchFastIndex.isInitialsQuery(q)) {
            val index = fastIndexOrNull()
            if (index != null) {
                synchronized(initialsMemo) {
                    initialsMemo[q]?.let { return sliceHits(it, limit) }
                }
                val cand = index.candidateIndicesOrNull(q)
                val all = Collections.unmodifiableList(
                    if (cand == null) emptyList() else collectHits(q, asciiQuery, Int.MAX_VALUE, index, cand),
                )
                synchronized(initialsMemo) {
                    if (initialsMemo.size >= INITIALS_MEMO_CAP) initialsMemo.clear()
                    initialsMemo[q] = all
                }
                return sliceHits(all, limit)
            }
        }
        return collectHits(q, asciiQuery, limit, null, null)
    }

    /**
     * 测试 / 对照用：强制走「全量扫描 + 现场 lowercase」的旧路径（不打首字母索引、不读备忘）。
     * 语义与改造前的 `search` 完全相同；[SearchFastIndexTest] 用它做 374 全量穷举比对。
     */
    internal fun searchFullScanForTest(query: String, limit: Int = DEFAULT_SEARCH_LIMIT): List<SearchHit> {
        val q = normalizeQuery(query)
        if (q.isEmpty() || limit <= 0) return emptyList()
        return collectHits(q, q.all { it.code < 0x80 }, limit, null, null)
    }

    private fun sliceHits(hits: List<SearchHit>, limit: Int): List<SearchHit> =
        if (hits.size <= limit) hits else hits.subList(0, limit).toList()

    /** 打分 + 排序（[fastIndex] / [candidates] 非空 = 只扫候选；否则扫全量，字段现场 lowercase）。 */
    private fun collectHits(
        q: String,
        asciiQuery: Boolean,
        limit: Int,
        fastIndex: SearchFastIndex?,
        candidates: IntArray?,
    ): List<SearchHit> {
        val hits = ArrayList<SearchHit>()
        if (fastIndex != null && candidates != null) {
            for (i in candidates) {
                val e = fastIndex.entries[i]
                scoreEntry(
                    e.entry, e.recipe, q, asciiQuery,
                    e.nameLower, e.pinyinLower, e.initialsLower,
                    e.aliasesLower, e.ingredientsLower, e.toolsLower, e.tagsLower, e.searchTextLower,
                )?.let { hits += it }
            }
        } else {
            for (entry in catalog.searchIndex.entries) {
                val recipe = recipeById[entry.id] ?: continue
                scoreEntry(
                    entry, recipe, q, asciiQuery,
                    entry.name.lowercase(), entry.pinyin.lowercase(), entry.initials.lowercase(),
                    entry.aliases.map { it.lowercase() }, entry.ingredients.map { it.lowercase() },
                    entry.tools.map { it.lowercase() }, entry.tags.map { it.lowercase() },
                    recipe.searchText.lowercase(),
                )?.let { hits += it }
            }
        }

        hits.sortWith(
            compareByDescending<SearchHit> { it.score }
                .thenBy { it.entry.name.length }
                .thenBy { it.entry.name },
        )
        return if (hits.size <= limit) hits else hits.subList(0, limit).toList()
    }

    /**
     * vc61：单条打分（旧 `search` 的循环体原样抽出来）——**全量扫描与索引快路径共用本函数**，
     * 所以两条路径的结果集 / 分数 / matchedOn / 排序一致（`SearchFastIndexTest` 有 374 全量穷举比对）。
     */
    private fun scoreEntry(
        entry: SearchEntry,
        recipe: Recipe,
        q: String,
        asciiQuery: Boolean,
        name: String,
        pinyin: String,
        initials: String,
        aliasesLower: List<String>,
        ingredientsLower: List<String>,
        toolsLower: List<String>,
        tagsLower: List<String>,
        searchTextLower: String,
    ): SearchHit? {
        val matched = LinkedHashSet<MatchField>()
        var score = 0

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

        aliasesLower.forEach { a ->
            if (a.isNotEmpty() && a.contains(q)) {
                score += if (a == q) 460 else 430
                matched += MatchField.ALIAS
            }
        }

        ingredientsLower.forEach { text ->
            if (text.isNotEmpty() && text.contains(q)) {
                score += if (text == q) 300 else 240
                matched += MatchField.INGREDIENT
            }
        }

        if (toolsLower.any { it.contains(q) }) {
            score += 180
            matched += MatchField.TOOLS
        }

        if (tagsLower.any { it.contains(q) }) {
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
            // 3) 全拼：前缀 > 中段；已精确命中全拼的不重复计分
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

        if (score == 0 && searchTextLower.contains(q)) {
            score += 60
            matched += MatchField.SEARCH_TEXT
        }

        if (matched.isEmpty()) return null
        return SearchHit(recipe, entry, score, matched)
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
        // vc29：4 个 JSON 互不依赖 → 两个线程并发解析（3MB recipes.json 与 search-index / placeholder / tips 重叠，
        // 实测 ~1.95s → ~1.58s）。任一解析失败在 join 后按原异常抛出，语义与串行一致。
        val lock = Any()
        var rawRecipesFile: RecipesFile? = null
        var others: Triple<SearchIndexFile, PlaceholderFile, TipsFile>? = null
        var failure: Throwable? = null
        fun fail(t: Throwable) {
            synchronized(lock) { if (failure == null) failure = t }
        }

        val tipsPath = files.tips
        val hasTips = tipsPath.isNotBlank() && source.exists(tipsPath)
        val recipesThread = Thread({
            runCatching { readJson(files.recipes, RecipesFile.serializer()) }
                .onSuccess { synchronized(lock) { rawRecipesFile = it } }
                .onFailure { fail(it) }
        }, "howtocook-json-recipes")
        val othersThread = Thread({
            runCatching {
                val si = readJson(files.searchIndex, SearchIndexFile.serializer())
                val ph = readJson(files.placeholder, PlaceholderFile.serializer())
                val tp = if (!hasTips) TipsFile() else readJson(tipsPath, TipsFile.serializer())
                synchronized(lock) { others = Triple(si, ph, tp) }
            }.onFailure { fail(it) }
        }, "howtocook-json-others")
        recipesThread.start()
        othersThread.start()
        recipesThread.join()
        othersThread.join()
        failure?.let { throw it }
        val rawRecipes = rawRecipesFile ?: error("assets 缺少 ${files.recipes}")
        val (rawSearchIndex, placeholder, tipsFile) = others ?: error("assets 缺少 ${files.searchIndex}")

        val packSourceId = when {
            rawRecipes.sourceId.isNotBlank() && rawRecipes.sourceId != SourceIds.DEFAULT ->
                rawRecipes.sourceId
            defaultSourceId.isNotBlank() -> defaultSourceId
            else -> SourceIds.DEFAULT
        }
        val recipesFile = if (packSourceId == SourceIds.DEFAULT) {
            rawRecipes
        } else {
            rawRecipes.copy(
                sourceId = packSourceId,
                recipes = rawRecipes.recipes.map { recipe ->
                    if (recipe.sourceId == SourceIds.DEFAULT) recipe.copy(sourceId = packSourceId) else recipe
                },
            )
        }
        val searchIndex = if (packSourceId == SourceIds.DEFAULT) {
            rawSearchIndex
        } else {
            rawSearchIndex.copy(
                entries = rawSearchIndex.entries.map { entry ->
                    if (entry.sourceId == SourceIds.DEFAULT) entry.copy(sourceId = packSourceId) else entry
                },
            )
        }
        return RecipeCatalog(
            recipesFile = recipesFile,
            searchIndex = searchIndex,
            placeholder = placeholder,
            tips = tipsFile.tips,
            palettes = PlaceholderPalettes.from(placeholder),
        )
    }

    /**
     * vc30/vc31：首页快速加载 ——
     * 1) 随包存在 `data/home-index.json` → 只解析首页字段（内置包，~235KB）；
     * 2) 外部数据包（通常没有 home-index）→ 优先读本地上次扫描缓存 [homeCacheDir]，否则
     *    [HomeIndexScanner] 轻量扫一遍 recipes.json（只抽首页字段、不解析 steps/ingredients）并回写缓存；
     *    结果与 home-index 同构（`complete = false`，全量数据仍由首帧后后台 `preload()` 补齐）；
     * 3) 扫描失败（recipes.json 缺失 / 结构异常）→ 回退完整目录（旧语义，`complete = true`）。
     */
    private fun loadHomeCatalog(): HomeCatalog {
        val t0 = StartupTrace.nowMs()
        val index = runCatching { readHomeIndex() }.getOrNull()
        val tIndex = StartupTrace.nowMs()
        if (index != null && index.recipes.isNotEmpty()) {
            val placeholder = readJson(files.placeholder, PlaceholderFile.serializer())
            val tPlaceholder = StartupTrace.nowMs()
            val catalog = HomeCatalog(
                recipes = index.toHomeRecipes(defaultSourceId),
                palettes = PlaceholderPalettes.from(placeholder),
                complete = false,
            )
            StartupTrace.markExtra(
                "repo_home_index_done",
                "index=${tIndex - t0}ms placeholder=${tPlaceholder - tIndex}ms map=${StartupTrace.nowMs() - tPlaceholder}ms total=${StartupTrace.nowMs() - t0}ms thread=${Thread.currentThread().name}",
            )
            return catalog
        }
        // vc31：外部数据包（无 home-index）：先读扫描缓存，没有再轻量扫描 recipes.json（只抽首页字段）
        val tPack = StartupTrace.nowMs()
        val cached = runCatching { readCachedHomeIndex() }.getOrNull()
        val tCache = StartupTrace.nowMs()
        val scanned = cached ?: runCatching { scanHomeIndex() }.getOrNull()
        val tScan = StartupTrace.nowMs()
        if (scanned != null && scanned.recipes.isNotEmpty()) {
            val placeholder = readJson(files.placeholder, PlaceholderFile.serializer())
            val tPlaceholder = StartupTrace.nowMs()
            val catalog = HomeCatalog(
                recipes = scanned.toHomeRecipes(defaultSourceId),
                palettes = PlaceholderPalettes.from(placeholder),
                complete = false,
            )
            StartupTrace.markExtra(
                "repo_home_scan_done",
                "cacheHit=${cached != null} cache=${tCache - tPack}ms scan=${tScan - tCache}ms placeholder=${tPlaceholder - tScan}ms map=${StartupTrace.nowMs() - tPlaceholder}ms total=${StartupTrace.nowMs() - t0}ms thread=${Thread.currentThread().name}",
            )
            return catalog
        }
        val loaded = catalog
        StartupTrace.markExtra(
            "repo_home_full_fallback_done",
            "dur=${StartupTrace.nowMs() - t0}ms thread=${Thread.currentThread().name}",
        )
        return HomeCatalog(
            recipes = loaded.recipesFile.recipes,
            palettes = loaded.palettes,
            complete = true,
        )
    }

    // ---------------------------------------------------------------- vc31：外部数据包首页扫描 + 缓存

    private fun homeCacheFile(): File? {
        val dir = homeCacheDir ?: return null
        val key = homeCacheKey
        if (key.isBlank()) return null
        val safe = StringBuilder(key.length)
        for (c in key) safe.append(if (c.isLetterOrDigit() || c == '.' || c == '_' || c == '-') c else '_')
        return File(dir, "home-index-$safe.txt")
    }

    private fun readCachedHomeIndex(): HomeIndexFile? {
        val file = homeCacheFile() ?: return null
        if (!file.isFile) return null
        val text = runCatching { file.readText(Charsets.UTF_8) }.getOrNull() ?: return null
        return HomeIndexCache.decode(text)
    }

    /** 轻量扫描当前数据包 recipes.json 抽首页字段（不解析 steps / ingredients 对象），成功则回写缓存。 */
    private fun scanHomeIndex(): HomeIndexFile? {
        if (!source.exists(files.recipes)) return null
        val text = source.open(files.recipes).use { it.readBytes().toString(Charsets.UTF_8) }
        val scanned = HomeIndexScanner(text).scan()
        val file = homeCacheFile()
        if (file != null) {
            runCatching {
                file.parentFile?.mkdirs()
                val tmp = File(file.parentFile, file.name + ".tmp")
                tmp.writeText(HomeIndexCache.encode(scanned), Charsets.UTF_8)
                if (file.exists()) file.delete()
                if (!tmp.renameTo(file)) {
                    tmp.copyTo(file, overwrite = true)
                    tmp.delete()
                }
            }
        }
        return scanned
    }

    private fun readHomeIndex(): HomeIndexFile? {
        if (!source.exists(HOME_INDEX_PATH)) return null
        val index = readJson(HOME_INDEX_PATH, HomeIndexFile.serializer())
        if (index.recipes.isEmpty()) return null
        if (index.recipeCount > 0 && index.recipes.size != index.recipeCount) return null
        return index
    }

    /**
     * 首页索引 → 轻量 [Recipe]：只填首页字段（封面 / 时长 / 难度 / 热量 / 分类 / 标签 / 工具 / 简介）。
     * 首页「空气炸锅」行筛选走 [RecipeFilters.mentionsAirFryer]，它依次检查 tools / ingredients / steps / searchText：
     * 轻量索引不解析 steps / ingredients，把生成时算好的命中结果记在 `searchText`（首页不展示该字段），
     * 使 `mentionsAirFryer` 在轻量菜谱上与原全量菜谱完全同结果。
     */
    private fun HomeIndexFile.toHomeRecipes(defaultSourceId: String): List<Recipe> {
            val packSourceId = when {
                sourceId.isNotBlank() && sourceId != SourceIds.DEFAULT -> sourceId
                defaultSourceId.isNotBlank() -> defaultSourceId
                else -> SourceIds.DEFAULT
            }
            return recipes.map { r ->
                Recipe(
                    id = r.id,
                    name = r.name,
                    category = r.category,
                    categoryName = r.categoryName,
                    // vc31：逐条来源（外部包多源）；缺省 / 默认来源 → 归一为主来源
                    sourceId = if (r.sourceId.isNotBlank() && r.sourceId != SourceIds.DEFAULT) r.sourceId else packSourceId,
                    summary = r.summary,
                difficulty = r.difficulty,
                calories = r.calories,
                estimatedMinutes = r.estimatedMinutes,
                coverStatus = r.coverStatus,
                cover = CoverInfo(file = r.coverFile, fullFile = r.fullCoverFile),
                tools = r.tools,
                tags = r.tags,
                searchText = if (r.airFryer) RecipeFilters.AIR_FRYER_KEYWORD else "",
            )
        }
    }

    private fun <T> readJson(path: String, serializer: KSerializer<T>): T {
        require(source.exists(path)) { "assets 缺少 $path" }
        val text = source.open(path).use { stream -> stream.readBytes().toString(Charsets.UTF_8) }
        return HowToCookJson.decodeFromString(serializer, text)
    }

    companion object {
        const val ALL_CATEGORIES = "all"
        const val DEFAULT_SEARCH_LIMIT = 60

        /** vc30：首页快速索引资产路径（相对数据包根；由 tools/gen_home_index.py 生成）。 */
        const val HOME_INDEX_PATH = "data/home-index.json"

        /** 精确「整词结尾」匹配的最短查询长度（`红烧肉` / `hongshaorou` 都 ≥3；两字查询不做结尾精确）。 */
        const val EXACT_SUFFIX_MIN = 3

        /** vc61：首字母查询结果备忘条数上限（超出清空重来）。 */
        const val INITIALS_MEMO_CAP = 64
    }
}
