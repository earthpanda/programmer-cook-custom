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
