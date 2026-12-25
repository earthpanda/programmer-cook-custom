package com.yexingyu.howtocook.tv.ui

/**
 * vc32（G-10）全站底部提示条统一口径（搜索页沿用 `SearchHintPolicy`，不在此处）：
 *
 * **顶栏焦点**（tab / 齿轮设置）一律同一套文案：
 * `方向键 停留切换 · ↓ <去本页内容> · BACK 返回` —— 不再出现「OK 切换页面」。
 * 各页只在 `↓` 的说明上体现本页内容：
 * - 首页：`看菜品`；分类：`看分类`；收藏 / 最近：`看菜品`；设置：`设置项`。
 *
 * 其余区域（分类磁贴 / 筛选 chip / 网格卡片 / 清空 / 空态 / 设置项 / 详情 / 技巧）保留各自页面的已有文案。
 */
object HintBarSpec {

    /** 方向键键帽文案。 */
    const val KEY_DIRECTIONS = "方向键"

    /** 顶栏焦点的方向键说明（统一：停留切换，不写「切换页面」）。 */
    const val LABEL_NAV_SWITCH = "停留切换"

    /** OK 键帽文案。 */
    const val KEY_OK = "OK"

    /** ↓ 键帽文案。 */
    const val KEY_DOWN = "↓"

    /** BACK 键帽文案。 */
    const val KEY_BACK = "BACK"

    /** BACK 说明（统一）。 */
    const val LABEL_BACK = "返回"

    /**
     * 顶栏导航焦点提示（分类 / 收藏 / 最近 / 设置 / 首页顶栏共用同一键序与说明）：
     * `方向键 停留切换` · `↓ <downLabel>` · `BACK 返回`。
     */
    fun navHints(downLabel: String): List<Pair<String, String>> = listOf(
        KEY_DIRECTIONS to LABEL_NAV_SWITCH,
        KEY_DOWN to downLabel,
        KEY_BACK to LABEL_BACK,
    )

    /** 是否为本规范生成的顶栏提示（测试 / 页面自检用）。 */
    fun isNavHints(hints: List<Pair<String, String>>): Boolean =
        hints.size == 3 &&
            hints[0] == (KEY_DIRECTIONS to LABEL_NAV_SWITCH) &&
            hints[1].first == KEY_DOWN &&
            hints[2] == (KEY_BACK to LABEL_BACK)
}
