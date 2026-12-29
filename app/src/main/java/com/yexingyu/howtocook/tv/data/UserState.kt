package com.yexingyu.howtocook.tv.data

import kotlinx.serialization.Serializable

/**
 * 本地用户状态（收藏 / 最近观看 / 今晚菜单）。
 * 整体序列化成单个 JSON 文件，由 [UserStore] 原子写入，运行期不需要数据库、不联网。
 *
 * 多源约定：收藏 / 最近观看一律用全局键 `uid = sourceId + ':' + id`
 * （见 [SourceIds.uidOf]），避免将来多源出现同名 id 时冲突。
 *
 * 0.5.0 整改①（删除整套做饭模式）：移除了旧状态里的做饭进度字段（`stepIndex` / `stepTotal` /
 * `percent`）与 `settings`（`keepScreenOn` / `speakEnabled`）。旧 JSON 里这些字段会被
 * [HowToCookJson]（`ignoreUnknownKeys = true`）静默忽略，反序列化不崩、收藏 / 最近 / 今晚菜单不丢。
 */
@Serializable
data class UserState(
    val schemaVersion: Int = 1,
    val favorites: List<FavoriteEntry> = emptyList(),
    val recents: List<RecentEntry> = emptyList(),
    /**
     * 0.4.0「今晚菜单」：用户加进来的菜谱全局键（uid）列表，顺序 = 加入顺序，不含重复。
     * 旧状态文件没有该字段时默认空列表（[UserStore] 解码即兼容，不影响 favorites / recents）。
     */
    val tonightMenu: List<String> = emptyList(),
    /**
     * CATALOG-UX P0（已按 Builder 接入需求对齐）：页面焦点记忆，按 screenKey（见 [FocusScreens]）存一条 [FocusMemory]。
     * 旧状态文件没有该字段时默认空 map；空 map 不写盘（[HowToCookJson] 不写默认值）。
     * 与收藏 / 最近 / 今晚菜单互相独立：清空收藏 / 清空最近不影响它。
     */
    val focusMemory: Map<String, FocusMemory> = emptyMap(),
)

@Serializable
data class FavoriteEntry(
    /** 全局键 `sourceId:id`。 */
    val uid: String = "",
    val addedAt: Long = 0L,
    /** 0.2.0 及以前的旧字段（只读兼容）：uid 为空时由 [UserStore] 迁移成 `howtocook:<recipeId>`。 */
    val recipeId: String = "",
)

/** 最近观看记录：菜谱全局键 + 最近一次打开详情的时间（epoch ms）。 */
@Serializable
data class RecentEntry(
    /** 全局键 `sourceId:id`。 */
    val uid: String = "",
    /** 最近一次打开详情的时间（epoch ms）。 */
    val viewedAt: Long = 0L,
    /** 0.2.0 及以前的旧字段（只读兼容）。 */
    val recipeId: String = "",
)


/**
 * CATALOG-UX P0（按 Builder 接入需求对齐）：单个页面的「上次真实焦点」记忆（[UserStore.focusMemory] 读出、
 * [UserStore.saveFocusMemory] 写入）。所有字段可空 —— 用不到就留 null。
 *
 * - [focusTag]：最近聚焦项的业务 tag（如首页 `hero:detail` / `table:0` / `dish:<uid>`；搜索 `result:2` / `input`）；
 * - [recipeUid]：最近聚焦的菜谱全局键（`Recipe.uid`，多源安全）；
 * - [itemIndex]：列表 / 网格里的项下标（0 起；横向滚动行可用它 + [scrollX] 复原）；
 * - [scrollY] / [scrollX]：焦点项所在容器的滚动偏移（像素；用于把焦点项滚回可见）；
 * - [context]：进入该焦点时的上下文快照（分类 key / 筛选 key / 搜索词，见 [FocusMemoryContext]）；
 * - [updatedAt]：写入时间（epoch ms，由 [UserStore] 的 clock 填，调用方传的值会被覆盖）。
 *
 * 语义：`focusMemory(screenKey)` 返回 null = 「该页没有记录 / 首次进入」→ 走默认焦点；
 * 全字段都为 null 的记忆视为无效，[UserStore.saveFocusMemory] 会拒绝（返回 false，不写盘）。
 */
@Serializable
data class FocusMemory(
    val focusTag: String? = null,
    val recipeUid: String? = null,
    val itemIndex: Int? = null,
    val scrollY: Int? = null,
    val scrollX: Int? = null,
    val context: FocusMemoryContext? = null,
    val updatedAt: Long = 0L,
) {
    /** 是否一条有效记忆（至少一个字段非空）。 */
    val hasContent: Boolean
        get() = !focusTag.isNullOrBlank() || !recipeUid.isNullOrBlank() || itemIndex != null ||
            scrollX != null || scrollY != null || (context != null && context.hasContent)
}

/**
 * 焦点记忆的上下文快照（[FocusMemory.context]）：分类页 = `categoryKey` + `filterKey`；
 * 搜索页 = `query`；收藏 / 最近 / 首页可只用 recipeUid / focusTag。
 */
@Serializable
data class FocusMemoryContext(
    val categoryKey: String? = null,
    val filterKey: String? = null,
    val query: String? = null,
) {
    val hasContent: Boolean
        get() = !categoryKey.isNullOrBlank() || !filterKey.isNullOrBlank() || !query.isNullOrBlank()
}

/**
 * 焦点记忆的 screenKey 常量（写进 JSON 的 [UserState.focusMemory] 键，字符串值不要改）：
 * `recommend` / `catalog` / `favorites` / `recent` / `search`。
 * 新页面（设置 / 详情 / 面板…）直接用新 screenKey 即可，[UserStore] 只做归一（trim + 小写）与条数上限。
 */
object FocusScreens {
    const val RECOMMEND = "recommend"
    const val CATALOG = "catalog"
    const val FAVORITES = "favorites"
    const val RECENT = "recent"
    const val SEARCH = "search"
    val ALL: List<String> = listOf(RECOMMEND, CATALOG, FAVORITES, RECENT, SEARCH)
}
