package com.yexingyu.howtocook.tv.data

import kotlinx.serialization.Serializable

/**
 * 本地用户状态（收藏 / 最近观看 / 做饭进度 / 设置）。
 * 整体序列化成单个 JSON 文件，由 [UserStore] 原子写入，运行期不需要数据库、不联网。
 *
 * 多源约定：收藏 / 最近观看 / 做饭进度一律用全局键 `uid = sourceId + ':' + id`
 * （见 [SourceIds.uidOf]），避免将来多源出现同名 id 时冲突。
 */
@Serializable
data class UserState(
    val schemaVersion: Int = 1,
    val favorites: List<FavoriteEntry> = emptyList(),
    val recents: List<RecentEntry> = emptyList(),
    val settings: UserSettings = UserSettings(),
    /**
     * 0.4.0「今晚菜单」：用户加进来的菜谱全局键（uid）列表，顺序 = 加入顺序，不含重复。
     * 旧状态文件没有该字段时默认空列表（[UserStore] 解码即兼容，不影响 favorites / recents / 做饭进度）。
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

/**
 * 最近观看记录：时间 + 做饭进度（步骤 x/y + 进度百分比）。
 * [stepIndex] 为 0 基下标；无未完成做饭进度时三个进度字段均为 null。
 */
@Serializable
data class RecentEntry(
    /** 全局键 `sourceId:id`。 */
    val uid: String = "",
    /** 最近一次打开详情或推进做饭步骤的时间（epoch ms）。 */
    val viewedAt: Long = 0L,
    /** 做饭进度：当前步骤下标（0 基）。 */
    val stepIndex: Int? = null,
    /** 做饭进度：总步数。 */
    val stepTotal: Int? = null,
    /** 做饭进度：完成百分比 0..100。 */
    val percent: Int? = null,
    /** 0.2.0 及以前的旧字段（只读兼容）。 */
    val recipeId: String = "",
) {
    val hasProgress: Boolean
        get() = stepIndex != null && stepTotal != null && stepTotal > 0

    /** 当前步骤的 1 基编号（无进度时为 0）。 */
    val stepNumber: Int
        get() = if (hasProgress) (stepIndex ?: 0) + 1 else 0
}

@Serializable
data class UserSettings(
    val keepScreenOn: Boolean = true,
    /** 0.4.0 做法语音播报开关（默认关；顶部 pill 读写，见 [UserStore.speakEnabled]）。 */
    val speakEnabled: Boolean = false,
)
