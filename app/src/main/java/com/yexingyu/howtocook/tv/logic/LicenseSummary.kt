package com.yexingyu.howtocook.tv.logic

import com.yexingyu.howtocook.tv.data.CoverImage
import com.yexingyu.howtocook.tv.data.Recipe

/** 封面许可统计（主封面 374 张 + 全部图片 546 张；v0.3.0 WP4.4）。 */
data class LicenseStats(
    val mainTotal: Int,
    val allImages: Int,
    val unlicense: Int,
    val ccBySa: Int,
    val ccBy: Int,
    val cc0: Int,
    val publicDomain: Int,
    val unknownWeb: Int,
    val other: Int,
)

/**
 * 来源与许可的纯 Kotlin 汇总 / 文案（详情页「来源与许可」+ 设置页「关于与许可」+ 单测）：
 * - 菜谱内容：HowToCook（Anduin2017/HowToCook）· The Unlicense（公有领域）；
 * - 封面图：逐图 author / license / licenseUrl / sourcePageUrl（`cover.images[]`），汇总统计按主封面口径；
 * - `unknown (web)` 25 张：网页检索图，原页面未标注许可——不编造作者与许可链接，文案明示「网络检索图片 · 许可未标注（仅作菜品示意图）」，来源页可追溯；
 * - 逐图署名清单：`assets/data/attribution.json`（546 张，随应用提供）。
 */
object LicenseSummary {
    const val UNKNOWN_WEB = "unknown (web)"
    const val ATTRIBUTION_ASSET = "assets/data/attribution.json"
    const val CONTENT_LINE = "HowToCook（Anduin2017/HowToCook）· The Unlicense（公有领域）"
    const val CONTENT_URL = "https://github.com/Anduin2017/HowToCook"
    const val DISCLAIMER = "本应用与 HowToCook 原作者无隶属关系；菜谱按「原样提供」，不构成烹饪或食品安全建议"

    /** 许可分组：unlicense / ccBySa / ccBy / cc0 / publicDomain / unknownWeb / other。 */
    fun categoryOf(license: String?): String {
        val text = license?.trim()?.lowercase().orEmpty()
        return when {
            text.isEmpty() -> "other"
            text == "unlicense" -> "unlicense"
            text.startsWith("cc by-sa") -> "ccBySa"
            text.startsWith("cc-by-sa") -> "ccBySa"
            text.startsWith("cc by") -> "ccBy"
            text.startsWith("cc-by") -> "ccBy"
            text == "cc0" || text.startsWith("cc0") -> "cc0"
            text == "public domain" || text == "pd" -> "publicDomain"
            text.startsWith("unknown") -> "unknownWeb"
            else -> "other"
        }
    }

    /** 按主封面（`cover.images[0]`）统计许可分布，同时给出全部封面图张数。 */
    fun stats(recipes: List<Recipe>): LicenseStats {
        var unlicense = 0
        var ccBySa = 0
        var ccBy = 0
        var cc0 = 0
        var pd = 0
        var unknown = 0
        var other = 0
        var all = 0
        var main = 0
        for (recipe in recipes) {
            all += recipe.cover.images.size
            val img = recipe.mainCoverImage ?: continue
            main++
            when (categoryOf(img.license)) {
                "unlicense" -> unlicense++
                "ccBySa" -> ccBySa++
                "ccBy" -> ccBy++
                "cc0" -> cc0++
                "publicDomain" -> pd++
                "unknownWeb" -> unknown++
                else -> other++
            }
        }
        return LicenseStats(
            mainTotal = main,
            allImages = all,
            unlicense = unlicense,
            ccBySa = ccBySa,
            ccBy = ccBy,
            cc0 = cc0,
            publicDomain = pd,
            unknownWeb = unknown,
            other = other,
        )
    }

    /** 设置页一行汇总：「主封面 374 张：Unlicense 180 · CC BY-SA 88 · CC BY 50 · CC0 27 · 公有领域 4 · 网页来源未标注 25」。 */
    fun summaryLine(stats: LicenseStats): String = buildString {
        append("主封面 ").append(stats.mainTotal).append(" 张：")
        append("Unlicense ").append(stats.unlicense)
        append(" · CC BY-SA ").append(stats.ccBySa)
        append(" · CC BY ").append(stats.ccBy)
        append(" · CC0 ").append(stats.cc0)
        append(" · 公有领域 ").append(stats.publicDomain)
        append(" · 网页来源未标注 ").append(stats.unknownWeb)
        if (stats.other > 0) append(" · 其它 ").append(stats.other)
    }

    /** 单道菜的封面署名摘要（详情页一行，可读文本）。 */
    fun coverLine(recipe: Recipe): String {
        val img = recipe.mainCoverImage ?: return "封面：占位封面（无图片署名）"
        return coverLine(img)
    }

    fun coverLine(img: CoverImage): String {
        val author = img.author?.trim().orEmpty().ifEmpty { "未署名" }
        val license = img.license?.trim().orEmpty().ifEmpty { "许可未标注" }
        val host = hostOf(img.sourcePageUrl)
        val hostPart = if (host.isNotEmpty()) " · 来源页 $host" else ""
        return when (categoryOf(img.license)) {
            "unknownWeb" -> "封面来源：网络检索图片 · 许可未标注（仅作菜品示意图）$hostPart"
            "unlicense" -> "封面来源：$author · Unlicense$hostPart"
            "ccBySa" -> "封面来源：© $author · $license（同许可共享）$hostPart"
            "ccBy" -> "封面来源：© $author · $license$hostPart"
            "cc0", "publicDomain" -> "封面来源：$author · $license$hostPart"
            else -> "封面来源：$author · $license$hostPart"
        }
    }

    /** 详情页「来源与许可」逐行文案（菜谱来源 / 原文 / 封面署名 / 估算声明 / 逐图署名）。 */
    fun detailLines(recipe: Recipe): List<String> {
        val lines = ArrayList<String>(5)
        lines += "菜谱来源：$CONTENT_LINE"
        val url = recipe.effectiveSourceUrl
        if (url.isNotBlank()) lines += "原文：$url"
        lines += coverLine(recipe)
        lines += "营养与时长：${RecipeMeta.ESTIMATE_NOTE}"
        lines += "逐图署名清单：$ATTRIBUTION_ASSET"
        return lines
    }

    /** 设置页「关于与许可」逐行（标签 to 值）：许可 / 统计 / 网页图说明 / 逐图署名 / 估算声明 / 免责。 */
    fun aboutRows(recipes: List<Recipe>): List<Pair<String, String>> {
        val stats = stats(recipes)
        return listOf(
            "菜谱内容" to CONTENT_LINE,
            "封面许可" to summaryLine(stats),
            "网页图说明" to "${stats.unknownWeb} 张主封面来自网页检索，原页面未标注许可，仅作菜品示意图；来源页可在各菜详情页查看",
            "逐图署名" to "共 ${stats.allImages} 张封面图的作者与许可清单见 $ATTRIBUTION_ASSET（随应用提供）",
            "估算声明" to RecipeMeta.ESTIMATE_NOTE,
            "免责说明" to DISCLAIMER,
        )
    }

    /** 从 URL 取主机名（去 scheme / 路径 / 前导 www.）；空或非法返回 ""。 */
    fun hostOf(url: String?): String {
        val text = url?.trim().orEmpty()
        if (text.isEmpty()) return ""
        var rest = text
        val schemeIndex = rest.indexOf("://")
        if (schemeIndex >= 0) rest = rest.substring(schemeIndex + 3)
        val slash = rest.indexOf('/')
        if (slash >= 0) rest = rest.substring(0, slash)
        val query = rest.indexOf('?')
        if (query >= 0) rest = rest.substring(0, query)
        rest = rest.trim().lowercase().removePrefix("www.")
        return rest
    }
}
