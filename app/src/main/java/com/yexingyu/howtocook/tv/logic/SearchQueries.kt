package com.yexingyu.howtocook.tv.logic

import com.yexingyu.howtocook.tv.data.MatchField
import com.yexingyu.howtocook.tv.data.RecipeRepository
import com.yexingyu.howtocook.tv.data.SearchHit

/**
 * 搜索页的查询执行（0.2.7 起 26 键 QWERTY 键盘，自动识别查询类型，无需切换模式）：
 * - 输入串按空格拆成多个词，各词 AND 求交（如 `hong shao`、`红烧 肉`）；
 * - 单词交给 [RecipeRepository.search]：精确（完整菜名 / 完整全拼 / 整词结尾）> 菜名 / 别名 >
 *   首字母（`hsr` → 红烧肉系列）> 全拼（前缀 / 中段）> 食材 / 厨具 / 标签 / 正文兜底。
 */
object SearchQueries {
    const val DEFAULT_LIMIT = 60

    fun search(repo: RecipeRepository, rawQuery: String, limit: Int = DEFAULT_LIMIT): List<SearchHit> {
        val tokens = rawQuery.trim().split(Regex("\\s+")).map { it.trim() }.filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return emptyList()
        var hits = repo.search(tokens[0], limit)
        for (token in tokens.drop(1)) {
            val nextIds = repo.search(token, limit).map { it.recipe.id }.toSet()
            hits = hits.filter { it.recipe.id in nextIds }
        }
        return hits
    }

    /**
     * 命中方式小标（结果行右侧显示；0.3.0 口径：只标搜索方式，原料 / 厨具 / 标签用中性说法）：
     * 「精确」/「首字母」/「全拼」/「菜名」/「别名」/「原料」/「厨具」/「标签」/「内容」。
     */
    fun matchLabel(hit: SearchHit): String {
        val fields = hit.matchedOn
        return when {
            MatchField.EXACT in fields -> "精确"
            MatchField.NAME in fields -> "菜名"
            MatchField.ALIAS in fields -> "别名"
            MatchField.INITIALS in fields -> "首字母"
            MatchField.PINYIN in fields -> "全拼"
            MatchField.INGREDIENT in fields -> "原料"
            MatchField.TOOLS in fields -> "厨具"
            MatchField.TAG in fields -> "标签"
            else -> "内容"
        }
    }
}

/** 搜索页焦点区域（BACK 语义判定用，纯枚举）。 */
enum class SearchFocusZone {
    /** 上半屏结果列表 / 热门词 chips。 */
    RESULT_OR_HOT,

    /** 下半屏 26 键键盘（只含按键；v0.3.1 起不放任何词卡）。 */
    KEYBOARD,

    /** 其它（顶栏 / 输入显示等）。 */
    OTHER,
}

/** 搜索页按 BACK 时的动作。 */
enum class SearchBackAction {
    /** 结果 / 热门区 → 焦点回键盘。 */
    FOCUS_KEYBOARD,

    /** 键盘（或其它区域）→ 退出搜索页（返回上一级）。 */
    EXIT_SEARCH,
}

/** 搜索页 BACK 语义（纯函数，可单测）：结果区 BACK → 回键盘聚焦；键盘 BACK → 上一级。 */
object SearchBackPolicy {
    fun onBack(zone: SearchFocusZone): SearchBackAction =
        if (zone == SearchFocusZone.RESULT_OR_HOT) SearchBackAction.FOCUS_KEYBOARD else SearchBackAction.EXIT_SEARCH

    /**
     * 焦点区域判定（按 0.2.9 W4-15：上半屏的输入条也归「结果区」，BACK 先回键盘；返回按钮 / 其它 → 退出）：
     * - 聚焦在键盘面板（字母键 / 功能键）→ [SearchFocusZone.KEYBOARD]；
     * - 聚焦在上半屏结果列表 / 热门词 / 输入条 → [SearchFocusZone.RESULT_OR_HOT]（BACK → 回键盘）；
     * - 返回按钮、无焦点 → [SearchFocusZone.OTHER]（BACK → 退出搜索页）。
     */
    fun zoneFor(hasFocus: Boolean, inKeyboard: Boolean, inContentOrInput: Boolean): SearchFocusZone = when {
        !hasFocus -> SearchFocusZone.OTHER
        inKeyboard -> SearchFocusZone.KEYBOARD
        inContentOrInput -> SearchFocusZone.RESULT_OR_HOT
        else -> SearchFocusZone.OTHER
    }
}
