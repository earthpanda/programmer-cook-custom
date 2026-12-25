package com.yexingyu.howtocook.tv.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerialName
import kotlinx.serialization.json.Json

/**
 * assets/data 目录下各 JSON 的 kotlinx.serialization 模型。
 *
 * 设计约定：
 * - 全部字段带默认值，缺字段 / 多字段都不炸（Json 侧同时打开 ignoreUnknownKeys）；
 * - 只在数据可能为 null 的位置使用可空类型（estimatedMinutes、placeholder、cover.file 等）；
 * - 模型只描述数据，不做 Android 依赖，便于 JVM 单测直接跑。
 */
internal val HowToCookJson: Json = Json {
    ignoreUnknownKeys = true
    isLenient = true
    coerceInputValues = true
    explicitNulls = false
}

@Serializable
data class RecipesFile(
    val schemaVersion: Int = 1,
    /** 多源预留：本文件里菜谱的默认来源（缺字段时默认 howtocook）。 */
    val sourceId: String = SourceIds.DEFAULT,
    val generatedAt: String? = null,
    val source: RecipeSource? = null,
    val categories: List<CategoryInfo> = emptyList(),
    val recipes: List<Recipe> = emptyList(),
)

/**
 * vc30：首页快速索引（`data/home-index.json`，随包生成，~235KB，由 `tools/gen_home_index.py` 从 recipes.json 抽取）。
 *
 * 首页首屏只需要菜名 / 分类 / 简介 / 时长 / 难度 / 热量 / 封面路径 / 标签 / 工具 / 空气炸锅命中；
 * 完整 recipes.json 3MB 里 60%+ 是 steps / ingredients / calculation，首屏不需要：
 * 冷启动先解析本索引（~50ms）渲染首屏，全量数据由 `RecipeRepository.preload()` 在首帧后后台补齐。
 * 单测 `HomeIndexTest` 逐条校验索引与 recipes.json 一致（改数据后重新运行生成脚本即可）。
 */
@Serializable
data class HomeIndexFile(
    val schemaVersion: Int = 1,
    val sourceId: String = SourceIds.DEFAULT,
    val recipeCount: Int = 0,
    val recipes: List<HomeRecipeIndex> = emptyList(),
)

/** 首页快速索引里的一条菜谱（短键名压缩体积；字段语义同 [Recipe] 同名属性）。 */
@Serializable
data class HomeRecipeIndex(
    @SerialName("i") val id: String = "",
    @SerialName("n") val name: String = "",
    @SerialName("c") val category: String = "",
    @SerialName("cn") val categoryName: String = "",
    @SerialName("s") val summary: String = "",
    @SerialName("d") val difficulty: Int = 0,
    @SerialName("k") val calories: Int = 0,
    @SerialName("m") val estimatedMinutes: Int? = null,
    @SerialName("cs") val coverStatus: String = "",
    @SerialName("cf") val coverFile: String? = null,
    @SerialName("ff") val fullCoverFile: String? = null,
    @SerialName("t") val tags: List<String> = emptyList(),
    @SerialName("tl") val tools: List<String> = emptyList(),
    /** 是否命中「空气炸锅」场景筛选（口径同 `RecipeFilters.mentionsAirFryer`）。 */
    @SerialName("af") val airFryer: Boolean = false,
    /**
     * vc31：逐条来源 id（外部数据包扫描结果保留多源 `sourceId`；随包 home-index.json 无此字段 → 空，
     * 由 [RecipeRepository] 统一归一为主来源 = packSourceId）。
     */
    @SerialName("sid") val sourceId: String = "",
)

@Serializable
data class RecipeSource(
    val repo: String? = null,
    val commit: String? = null,
    val recipeCount: Int? = null,
    val generator: String? = null,
    val generatorVersion: String? = null,
)

@Serializable
data class CategoryInfo(
    val key: String = "",
    val nameZh: String = "",
    val icon: String = "",
    val order: Int = 0,
    val count: Int = 0,
)

@Serializable
data class Recipe(
    val id: String = "",
    val slug: String = "",
    val asciiId: String = "",
    val name: String = "",
    val h1Title: String = "",
    val category: String = "",
    val categoryName: String = "",
    val sourcePath: String = "",
    // ---- 多源预留字段（JSON 缺字段时全部取默认值，不报错）----
    /** 数据来源 id，现有 HowToCook 数据默认 howtocook。 */
    val sourceId: String = SourceIds.DEFAULT,
    /** 来源页面 / 仓库地址。 */
    val sourceUrl: String = "",
    /** 来源作者 / 维护者。 */
    val sourceAuthor: String = "",
    /** 许可标识（如 Unlicense / CC-BY-4.0）。 */
    val license: String = "",
    /** 许可显示名（如 The Unlicense）。 */
    val licenseName: String = "",
    /** 许可全文链接。 */
    val licenseUrl: String = "",
    /** 来源仓库（如 Anduin2017/HowToCook；v0.3.0 起写入）。 */
    val sourceRepo: String = "",
    /** 来源 commit（离线包与上游对齐用；v0.3.0 起写入）。 */
    val sourceCommit: String = "",
    /** 来源类型（repo / web / ...）。 */
    val sourceOrigin: String = "",
    val readmeOrder: Int = 0,
    val summary: String = "",
    val difficulty: Int = 0,
    val difficultyRaw: String = "",
    val calories: Int = 0,
    val caloriesRaw: String = "",
    val estimatedMinutes: Int? = null,
    val estimatedTimeSource: String = "",
    val coverStatus: String = "",
    val cover: CoverInfo = CoverInfo(),
    val ingredients: List<IngredientGroup> = emptyList(),
    val ingredientsRaw: List<String> = emptyList(),
    val tools: List<String> = emptyList(),
    val ingredientsNormalized: List<String> = emptyList(),
    val calculation: Calculation = Calculation(),
    val steps: Steps = Steps(),
    val additional: Additional = Additional(),
    val tipsRefs: List<String> = emptyList(),
    val search: SearchFields = SearchFields(),
    val searchText: String = "",
    val aliases: List<String> = emptyList(),
    val variantGroup: String? = null,
    val tags: List<String> = emptyList(),
) {
    /** 卡片/详情页要用的封面资产路径（无真实封面时为 null）。 */
    val coverAssetPath: String? get() = cover.file

    /** 详情页大图资产路径（无真实封面时为 null）。 */
    val fullCoverAssetPath: String? get() = cover.fullFile

    val hasCover: Boolean get() = coverStatus == COVER_STATUS_HAS_COVER && cover.file != null

    /** 主封面图（cover.images[0]：作者 / 许可 / 来源页；用于详情页与关于页的署名）。 */
    val mainCoverImage: CoverImage? get() = cover.images.firstOrNull()

    /** 占位封面首字：优先用导出脚本按 glyphRule 算好的值，否则按菜名兜底。 */
    val placeholderGlyph: String
        get() = cover.placeholder?.glyph?.takeIf { it.isNotEmpty() } ?: PlaceholderGlyph.firstChar(name)

    /**
     * 多源全局键：`sourceId + ':' + id`（例如 `howtocook:vegetable_dish/拔丝土豆/拔丝土豆`）。
     * 收藏 / 最近观看 / 做饭进度 / 合并去重都用它，未来多源同 id 不冲突。
     */
    val uid: String get() = SourceIds.uidOf(sourceId, id)

    /** 来源信息的生效值（默认源 howtocook 缺字段时补 HowToCook 的默认元数据）。 */
    val effectiveSourceUrl: String
        get() = sourceUrl.ifBlank { if (normalizedSourceId == SourceIds.DEFAULT) SourceIds.DEFAULT_URL else "" }

    val effectiveSourceAuthor: String
        get() = sourceAuthor.ifBlank { if (normalizedSourceId == SourceIds.DEFAULT) SourceIds.DEFAULT_AUTHOR else "" }

    val effectiveLicense: String
        get() = license.ifBlank { if (normalizedSourceId == SourceIds.DEFAULT) SourceIds.DEFAULT_LICENSE else "" }

    val effectiveLicenseName: String
        get() = licenseName.ifBlank { if (normalizedSourceId == SourceIds.DEFAULT) SourceIds.DEFAULT_LICENSE_NAME else "" }

    val effectiveLicenseUrl: String
        get() = licenseUrl.ifBlank { if (normalizedSourceId == SourceIds.DEFAULT) SourceIds.DEFAULT_LICENSE_URL else "" }

    val normalizedSourceId: String
        get() = sourceId.ifBlank { SourceIds.DEFAULT }

    companion object {
        const val COVER_STATUS_HAS_COVER = "has-cover"
        const val COVER_STATUS_PLACEHOLDER = "placeholder"
    }
}

@Serializable
data class CoverInfo(
    val file: String? = null,
    val fullFile: String? = null,
    val width: Int? = null,
    val height: Int? = null,
    val sourcePath: String? = null,
    val images: List<CoverImage> = emptyList(),
    val placeholder: PlaceholderHint? = null,
    val candidateFiles: List<String> = emptyList(),
)

@Serializable
data class CoverImage(
    val file: String? = null,
    val origin: String? = null,
    val sourcePath: String? = null,
    val sourcePageUrl: String? = null,
    val directImageUrl: String? = null,
    val author: String? = null,
    val license: String? = null,
    val licenseUrl: String? = null,
    val downloadedAt: String? = null,
    val sourceStatus: String? = null,
    val width: Int? = null,
    val height: Int? = null,
    val bytes: Int? = null,
    val alt: String? = null,
)

@Serializable
data class PlaceholderHint(
    val style: String? = null,
    val category: String? = null,
    val icon: String? = null,
    val gradient: List<String> = emptyList(),
    val glyph: String? = null,
    val reason: String? = null,
)

@Serializable
data class IngredientGroup(
    val title: String? = null,
    val type: String? = null,
    val items: List<String> = emptyList(),
)

@Serializable
data class Calculation(
    val rawLines: List<String> = emptyList(),
    val servingHint: String? = null,
    val scalable: Boolean = false,
    val baseServings: Int? = null,
)

@Serializable
data class Steps(
    val sections: List<StepSection> = emptyList(),
    val flat: List<StepItem> = emptyList(),
)

@Serializable
data class StepSection(
    val title: String? = null,
    val steps: List<StepItem> = emptyList(),
)

@Serializable
data class StepItem(
    val index: Int = 0,
    val sectionIndex: Int = 0,
    val rawIndexInSection: Int = 0,
    val sectionTitle: String? = null,
    val text: String = "",
    val chars: Int = 0,
    val images: List<StepImage> = emptyList(),
    val timers: List<StepTimer> = emptyList(),
    val hasRefWords: Boolean = false,
)

@Serializable
data class StepImage(
    val alt: String? = null,
    val url: String? = null,
    val file: String? = null,
)

@Serializable
data class StepTimer(
    val raw: String? = null,
    val seconds: Int = 0,
    val secondsMax: Int? = null,
    val unit: String? = null,
    val fire: String? = null,
    val action: String? = null,
)

@Serializable
data class Additional(
    val items: List<String> = emptyList(),
    val hasContent: Boolean = false,
)

/** 菜谱内嵌的拼音检索字段（完整拼音 / 拼音首字母）。 */
@Serializable
data class SearchFields(
    val pinyin: String = "",
    val initials: String = "",
)

/**
 * 搜索索引（`data/search-index.json`）。
 * 0.2.7 起搜索页改 26 键字母键盘：只用 `pinyin`（全拼）与 `initials`（首字母）字段；
 * 数据文件里原有的数字键盘映射字段不读（`HowToCookJson` 忽略未知字段），数据文件本身不改。
 */
@Serializable
data class SearchIndexFile(
    val schemaVersion: Int = 1,
    val generatedAt: String? = null,
    val count: Int = 0,
    val matching: String? = null,
    val entries: List<SearchEntry> = emptyList(),
    val ingredientFacets: List<IngredientFacet> = emptyList(),
    val hotKeywords: List<HotKeyword> = emptyList(),
)

@Serializable
data class SearchEntry(
    val id: String = "",
    /** 多源预留：来源 id（默认 howtocook）。 */
    val sourceId: String = SourceIds.DEFAULT,
    val name: String = "",
    val asciiId: String = "",
    val aliases: List<String> = emptyList(),
    /** 完整拼音（小写，如 `hongshaorou`）。 */
    val pinyin: String = "",
    /** 拼音首字母（小写，如 `hsr`）。 */
    val initials: String = "",
    val category: String = "",
    val categoryName: String = "",
    val ingredients: List<String> = emptyList(),
    val tools: List<String> = emptyList(),
    val difficulty: Int = 0,
    val calories: Int = 0,
    val estimatedMinutes: Int? = null,
    val hasCover: Boolean = false,
    val tags: List<String> = emptyList(),
) {
    /** 多源全局键（与 [Recipe.uid] 同规则）。 */
    val uid: String get() = SourceIds.uidOf(sourceId, id)
}

@Serializable
data class IngredientFacet(
    val key: String = "",
    val count: Int = 0,
)

@Serializable
data class HotKeyword(
    val keyword: String = "",
    val hits: Int = 0,
    val ids: List<String> = emptyList(),
)

@Serializable
data class TipsFile(
    val schemaVersion: Int = 1,
    val generatedAt: String? = null,
    val source: RecipeSource? = null,
    val note: String? = null,
    val tips: List<Tip> = emptyList(),
)

@Serializable
data class Tip(
    val id: String = "",
    val title: String = "",
    val group: String = "",
    val groupName: String = "",
    val order: Int = 0,
    val sourcePath: String = "",
    val summary: String = "",
    val coverStatus: String = "",
    val blocks: List<TipBlock> = emptyList(),
    val images: List<TipImage> = emptyList(),
    val wordCount: Int = 0,
    val readMinutes: Int = 0,
)

@Serializable
data class TipImage(
    val file: String? = null,
    val alt: String? = null,
    val exists: Boolean = false,
)

@Serializable
data class TipBlock(
    val type: String = "",
    val text: String? = null,
    val level: Int? = null,
    val items: List<String> = emptyList(),
    val rows: Int? = null,
    val src: String? = null,
    val alt: String? = null,
)

@Serializable
data class PlaceholderFile(
    val schemaVersion: Int = 1,
    val generatedAt: String? = null,
    val source: String? = null,
    val style: String = "",
    val canvas: PlaceholderCanvas = PlaceholderCanvas(),
    val tokens: Map<String, String> = emptyMap(),
    val layers: List<PlaceholderLayer> = emptyList(),
    val glyphRule: PlaceholderGlyphRule = PlaceholderGlyphRule(),
    val categories: List<PlaceholderCategory> = emptyList(),
    val fallback: PlaceholderCategory? = null,
    val notes: List<String> = emptyList(),
)

@Serializable
data class PlaceholderCanvas(
    val aspectRatio: String = "16:9",
    val cardSizePx: List<Int> = listOf(480, 270),
    val cornerRadiusPxAt1080p: Int = 16,
    val pageBg: String = "#17120F",
    val cardSurface: String = "#241C17",
    val cardSurfaceFocus: String = "#33261E",
    val outline: String = "#3B2D24",
)

@Serializable
data class PlaceholderLayer(
    val order: Int = 0,
    val name: String = "",
    val spec: String = "",
)

@Serializable
data class PlaceholderGlyphRule(
    val description: String = "",
    val examples: List<GlyphExample> = emptyList(),
)

@Serializable
data class GlyphExample(
    val name: String = "",
    val glyph: String = "",
)

@Serializable
data class PlaceholderCategory(
    val category: String? = null,
    val nameZh: String = "",
    val gradient: List<String> = emptyList(),
    val accent: String = "",
    val tint: String = "",
    val icon: PlaceholderIcon = PlaceholderIcon(),
    val contrast: Map<String, String> = emptyMap(),
    val proposalPlaceholder: PlaceholderProposal? = null,
)

@Serializable
data class PlaceholderIcon(
    val name: String = "",
    val slug: String = "",
    val description: String = "",
)

@Serializable
data class PlaceholderProposal(
    val icon: String = "",
    val gradient: List<String> = emptyList(),
    val iconColor: String = "",
)
