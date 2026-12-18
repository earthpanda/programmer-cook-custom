package com.yexingyu.howtocook.tv.logic

import com.yexingyu.howtocook.tv.data.Recipe

/**
 * 菜谱展示文案的纯 Kotlin 小工具（卡片副信息、Hero 元信息、相对时间等）。
 *
 * 估算标注规则（v0.3.0 WP4.5，全应用统一）：
 * - 时长（`estimatedMinutes`，来自简介抽取，是估算值）：有值 →「约 X 分钟」/「约 H 小时」/「约 H 小时 M 分钟」；
 *   缺失（75/374 道）→ **卡片副信息省略时长只留难度（W4-08）**，Hero / 详情 / 做饭顶栏明示「时长未知」；
 * - 卡路里（`calories`，估算值）：有值 →「约 C 大卡（估算）」；0 → 不显示；
 * - 免责声明见 [ESTIMATE_NOTE]（详情页「来源与许可」与设置页「关于与许可」展示）。
 */
object RecipeMeta {
    const val DURATION_UNKNOWN = "时长未知"
    const val ESTIMATE_NOTE = "卡路里与制作时长为估算值，仅供参考，不构成营养或健康建议"

    fun stars(difficulty: Int): String = "★".repeat(difficulty.coerceIn(1, 5))

    /** 时长文案：「约 30 分钟」/「约 1 小时」/「约 1 小时 30 分钟」；缺失或非正数 →「时长未知」。 */
    fun durationText(minutes: Int?): String {
        if (minutes == null || minutes <= 0) return DURATION_UNKNOWN
        if (minutes < 60) return "约 $minutes 分钟"
        val hours = minutes / 60
        val rest = minutes % 60
        return if (rest == 0) "约 $hours 小时" else "约 $hours 小时 $rest 分钟"
    }

    /** 卡片 / 列表用的短时长（有值同 [durationText]）。 */
    fun durationShort(minutes: Int?): String = durationText(minutes)

    /** 卡路里估算文案：「约 252 大卡（估算）」；无值返回空串（不显示）。 */
    fun caloriesText(calories: Int): String = if (calories > 0) "约 $calories 大卡（估算）" else ""

    /** 简介首句（截到第一个标点，最多 [maxChars] 字）；为空时退回分类名。 */
    fun shortIntro(recipe: Recipe, maxChars: Int = 14): String {
        val summary = recipe.summary.trim()
        if (summary.isEmpty()) return recipe.categoryName
        val cut = summary.indexOfFirst { it in "，。；、！？,;!?" }
        val clause = (if (cut > 0) summary.substring(0, cut) else summary).trim()
        val text = clause.ifEmpty { summary }
        return if (text.length <= maxChars) text else text.take(maxChars) + "…"
    }

    /** Hero 元信息：「约 15 分钟 · 难度 ★★ · 约 252 大卡（估算）」；无时长 →「时长未知 · 难度 ★★ · …」。 */
    fun metaLine(recipe: Recipe): String = buildString {
        append(durationText(recipe.estimatedMinutes))
        append(" · 难度 ").append(stars(recipe.difficulty))
        val calories = caloriesText(recipe.calories)
        if (calories.isNotEmpty()) append(" · ").append(calories)
    }

    /** 详情页元信息：「难度 ★★ · 约 252 大卡（估算） · 约 15 分钟 · 素菜」（无时长 → 时长段显示「时长未知」）。 */
    fun detailMetaLine(recipe: Recipe): String = buildString {
        append("难度 ").append(stars(recipe.difficulty))
        val calories = caloriesText(recipe.calories)
        if (calories.isNotEmpty()) append(" · ").append(calories)
        append(" · ").append(durationText(recipe.estimatedMinutes))
        if (recipe.categoryName.isNotBlank()) append(" · ").append(recipe.categoryName)
    }

    /** 相对时间：刚刚 / N 分钟前 / N 小时前 / N 天前。 */
    fun relativeTime(now: Long, then: Long): String {
        if (then <= 0L) return ""
        val diff = now - then
        if (diff < 60_000L) return "刚刚"
        val minutes = diff / 60_000L
        if (minutes < 60L) return "$minutes 分钟前"
        val hours = minutes / 60L
        if (hours < 24L) return "$hours 小时前"
        return "${hours / 24L} 天前"
    }

    /** 用时 mm:ss（做饭完成页）。 */
    fun formatDuration(totalSeconds: Int): String {
        val s = totalSeconds.coerceAtLeast(0)
        val minutes = s / 60
        val seconds = s % 60
        return String.format("%02d:%02d", minutes, seconds)
    }
}
