package com.yexingyu.howtocook.tv.logic

import java.net.URLDecoder
import java.util.Calendar
import java.util.TimeZone

/**
 * `howtocooktv://` 深链路由（0.2.8 起，对应 GenTV GHCP 面板 9 卡与 IA §1.3 路由表；纯 Kotlin 可单测）：
 * - `howtocooktv://home` → 首页；`daily` → 今日推荐（yyyyMMdd 同种子）；`tonight` → 今晚吃什么；
 *   `continue` → **0.5.0 起仅解析层兼容**（不再有做饭页），路由落首页（聚焦 Hero「看做法」）；
 * - `category/{categoryKey}`（别名 `category?c={key}`，`breakfast` → 早餐分类）→ 分类页选中该分类；非法 key → 分类全部；
 * - `catalog` → 分类页「全部菜谱」视图（面板快捷卡「全部菜谱」；0.3.0 起面板不再暴露食材推荐入口）；
 * - `recipe?id={urlencodedId}` → 详情；`cook?id={urlencodedId}&portion=2` → **0.5.0 起仅解析层兼容**
 *   （不再有做饭页），路由改落对应菜谱详情页（id 不存在 → 留首页不崩溃）；
 * - `search?q={kw}` → 搜索页预填关键词（解析层兼容旧的 `mode=ingredient`，`mode=favorites|recent` 作别名落收藏 / 最近观看，
 *   但面板 / 应用内均不再展示任何食材推荐入口）；
 * - `favorites` / `recent` / `settings` → 对应频道；
 * - 未知路由 / 坏参数（缺 id、错误 scheme、空串等）→ [DeepLinkRoute.Unknown]，调用方回首页不崩溃。
 */
sealed class DeepLinkRoute {
    /** 首页（`home` 或空 host）。 */
    object Home : DeepLinkRoute()

    /** 今日推荐（与首页 Hero 同 `yyyyMMdd` 种子）。 */
    object Daily : DeepLinkRoute()

    /** 今晚吃什么（首页 Hero 的「今晚吃什么」随机 / 当天菜）。 */
    object Tonight : DeepLinkRoute()

    /** 旧 `continue` 路由（原逐步引导入口）：0.5.0 起只在解析层保留兼容，路由落首页（不崩、无旧页面）。 */
    object Continue : DeepLinkRoute()

    /** 分类页并选中 [key]（null = 全部 / 非法 key 兜底）。 */
    data class Category(val key: String?) : DeepLinkRoute()

    /** 分类页「全部菜谱」视图（面板快捷卡「全部菜谱」：`howtocooktv://catalog`）。 */
    object Catalog : DeepLinkRoute()

    /** 菜谱详情。 */
    data class Recipe(val id: String) : DeepLinkRoute()

    /** 旧「进做饭模式」路由（可选份数 [portion]）：0.5.0 起只在解析层保留兼容，路由改落对应菜谱详情页。 */
    data class Cook(val id: String, val portion: Int? = null) : DeepLinkRoute()

    /** 搜索页（[query] = 预填关键词；[mode] = ingredient / favorites / recent 等）。 */
    data class Search(val query: String? = null, val mode: String? = null) : DeepLinkRoute()

    object Favorites : DeepLinkRoute()
    object Recent : DeepLinkRoute()
    object Settings : DeepLinkRoute()

    /** 未知路由 / 坏参数：调用方回首页，不崩溃。 */
    object Unknown : DeepLinkRoute()
}

object DeepLinks {
    const val SCHEME = "howtocooktv"
    const val PREFIX = "howtocooktv://"
    /**
     * 宿主（GenTV 3.7.37）对 `action.actionId` 的字符串上限：超限宿主整包拒收 / 不派发 action；
     * 与 [PanelLayout.MAX_ACTION_ID] 共用同一常量（vc51）。
     */
    const val MAX_ACTION_ID = 80

    private const val RECIPE_ACTION_PREFIX = "howtocooktv://recipe?id="

    // 面板 / 深链用到的固定 actionId（与 GHCP 快照里的 item.actionId 一致）
    const val ACTION_HOME = "howtocooktv://home"
    const val ACTION_DAILY = "howtocooktv://daily"
    const val ACTION_TONIGHT = "howtocooktv://tonight"
    /** 旧 `continue` actionId：0.5.0 起面板不再下发，仅保留常量与解析兼容（路由落首页）。 */
    const val ACTION_CONTINUE = "howtocooktv://continue"
    const val ACTION_CATALOG = "howtocooktv://catalog"
    const val ACTION_FAVORITES = "howtocooktv://favorites"
    const val ACTION_RECENT = "howtocooktv://recent"
    const val ACTION_SETTINGS = "howtocooktv://settings"

    fun categoryAction(categoryKey: String): String = "howtocooktv://category/$categoryKey"

    fun recipeAction(recipeId: String): String = RECIPE_ACTION_PREFIX + actionComponent(recipeId)

    /**
     * 紧凑菜谱详情深链（vc51）：`howtocooktv://recipe?id=` + 原样 id（不做百分号编码）。
     * 仅当 id 非空、不含会破坏查询解析 / 回读不一致的字符（`&` `#` `?` `%` `+` 与空白 / 控制符），
     * 且整串长度 ≤ [MAX_ACTION_ID]（80）时返回；否则返回 null，由调用方退回 [recipeAction]（只转义必要字符）
     * 或固定路由。
     *
     * 真实 `recipes.json` 374 道 id（7–31 字符，均不含上述非法字符）→ 整串 31–55 字符，恒 ≤ 80；
     * [parse] 的 `parseQuery` 只按 `&` 切分查询并取第一个 `=`，`URLDecoder.decode` 对不含 `%`/`+`
     * 的原文原样返回 → 原始 id（含中文与 `/`）可原样解析回 [DeepLinkRoute.Recipe]。
     */
    fun recipeActionCompact(recipeId: String): String? {
        if (recipeId.isEmpty()) return null
        for (ch in recipeId) {
            val illegal = ch == '&' || ch == '#' || ch == '?' || ch == '%' || ch == '+' ||
                ch.isWhitespace() || Character.isISOControl(ch)
            if (illegal) return null
        }
        val actionId = RECIPE_ACTION_PREFIX + recipeId
        return if (actionId.length <= MAX_ACTION_ID) actionId else null
    }

    fun cookAction(recipeId: String): String = "howtocooktv://cook?id=${encodeComponent(recipeId)}"

    /**
     * 面板 actionId 查询值编码（vc50）：宿主把 actionId 当不透明字符串 extra 透传（上限 80 字符，超限整包拒绝），
     * 菜谱 id 形如 `分类/中文菜名`，若按 [encodeComponent] 全量 `%XX`（中文 3 字节 → 9 字符），
     * 374 道里有 243 道超过 80 字符；这里只转义会破坏查询解析的字符（`% & = + # ?` 与空白 / 控制符），
     * 其余（含 `/` 与中文）原样保留，[parse] 仍能原样回读为同一 id。
     */
    fun actionComponent(raw: String): String {
        val out = StringBuilder(raw.length)
        for (ch in raw) {
            val mustEscape = ch == '%' || ch == '&' || ch == '=' || ch == '+' || ch == '#' || ch == '?' ||
                ch == ' ' || ch.isWhitespace() || Character.isISOControl(ch)
            if (!mustEscape) {
                out.append(ch)
                continue
            }
            for (byte in ch.toString().toByteArray(Charsets.UTF_8)) {
                val value = byte.toInt() and 0xFF
                out.append('%')
                out.append("0123456789ABCDEF"[value ushr 4])
                out.append("0123456789ABCDEF"[value and 0x0F])
            }
        }
        return out.toString()
    }

    /** 解析深链（也接受面板点击传来的 `com.gentv.tv.home.ACTION_ID` 字符串）。 */
    fun parse(raw: String?): DeepLinkRoute {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return DeepLinkRoute.Unknown
        val schemeEnd = text.indexOf("://")
        if (schemeEnd <= 0) return DeepLinkRoute.Unknown
        if (!text.substring(0, schemeEnd).equals(SCHEME, ignoreCase = true)) return DeepLinkRoute.Unknown

        var rest = text.substring(schemeEnd + 3)
        val hashIndex = rest.indexOf('#')
        if (hashIndex >= 0) rest = rest.substring(0, hashIndex)
        val queryIndex = rest.indexOf('?')
        val pathPart = if (queryIndex >= 0) rest.substring(0, queryIndex) else rest
        val queryPart = if (queryIndex >= 0) rest.substring(queryIndex + 1) else ""

        val segments = pathPart.split('/').filter { it.isNotEmpty() }.map { decode(it) ?: it }
        val host = segments.firstOrNull()?.trim()?.lowercase().orEmpty()
        val tail = segments.drop(1)
        val params = parseQuery(queryPart)

        return when (host) {
            "", "home" -> DeepLinkRoute.Home
            "daily" -> DeepLinkRoute.Daily
            "tonight" -> DeepLinkRoute.Tonight
            "continue" -> DeepLinkRoute.Continue
            "category" -> {
                val key = tail.firstOrNull()?.takeIf { it.isNotBlank() }
                    ?: params["c"]?.takeIf { it.isNotBlank() }
                    ?: params["category"]?.takeIf { it.isNotBlank() }
                DeepLinkRoute.Category(key?.trim())
            }
            "catalog" -> DeepLinkRoute.Catalog
            "recipe" -> params["id"]?.trim()?.takeIf { it.isNotEmpty() }
                ?.let { DeepLinkRoute.Recipe(it) } ?: DeepLinkRoute.Unknown
            "cook" -> params["id"]?.trim()?.takeIf { it.isNotEmpty() }
                ?.let { DeepLinkRoute.Cook(it, params["portion"]?.trim()?.toIntOrNull()) } ?: DeepLinkRoute.Unknown
            "search" -> DeepLinkRoute.Search(
                query = params["q"]?.takeIf { it.isNotBlank() }?.trim(),
                mode = params["mode"]?.trim()?.lowercase()?.takeIf { it.isNotEmpty() },
            )
            "favorites" -> DeepLinkRoute.Favorites
            "recent" -> DeepLinkRoute.Recent
            "settings" -> DeepLinkRoute.Settings
            else -> DeepLinkRoute.Unknown
        }
    }

    /** `yyyyMMdd` 日期种子（与首页 Hero 的 `picker.pickForDate(dateKey)` 同源；按给定时区取日期）。 */
    fun dateKey(epochMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): Int {
        val calendar = Calendar.getInstance(timeZone)
        calendar.timeInMillis = epochMillis
        return calendar.get(Calendar.YEAR) * 10000 +
            (calendar.get(Calendar.MONTH) + 1) * 100 +
            calendar.get(Calendar.DAY_OF_MONTH)
    }

    /** 取 `howtocooktv://` 的路径段：返回路径部分的第 [index] 段（URL 解码后），没有则 null。 */
    fun pathSegment(raw: String, index: Int): String? {
        val text = raw.trim()
        val schemeEnd = text.indexOf("://")
        if (schemeEnd <= 0) return null
        var rest = text.substring(schemeEnd + 3)
        val hashIndex = rest.indexOf('#')
        if (hashIndex >= 0) rest = rest.substring(0, hashIndex)
        val queryIndex = rest.indexOf('?')
        val pathPart = if (queryIndex >= 0) rest.substring(0, queryIndex) else rest
        val segments = pathPart.split('/').filter { it.isNotEmpty() }
        return segments.getOrNull(index)?.let { decode(it) ?: it }
    }

    private fun parseQuery(query: String): Map<String, String> {
        if (query.isBlank()) return emptyMap()
        val out = LinkedHashMap<String, String>()
        for (part in query.split('&')) {
            if (part.isEmpty()) continue
            val eq = part.indexOf('=')
            val rawKey = if (eq >= 0) part.substring(0, eq) else part
            val rawValue = if (eq >= 0) part.substring(eq + 1) else ""
            val key = (decode(rawKey) ?: rawKey).lowercase()
            val value = decode(rawValue) ?: rawValue
            if (key.isNotEmpty() && key !in out) out[key] = value
        }
        return out
    }

    private fun decode(raw: String): String? = runCatching { URLDecoder.decode(raw, "UTF-8") }.getOrNull()

    /** 百分号编码单个路径 / 查询片段（UTF-8，保留 `A-Za-z0-9-_.~`，其余 `%XX`）。 */
    fun encodeComponent(raw: String): String {
        val bytes = raw.toByteArray(Charsets.UTF_8)
        val out = StringBuilder(bytes.size * 3)
        for (byte in bytes) {
            val value = byte.toInt() and 0xFF
            val ch = value.toChar()
            if (ch in 'A'..'Z' || ch in 'a'..'z' || ch in '0'..'9' || ch == '-' || ch == '_' || ch == '.' || ch == '~') {
                out.append(ch)
            } else {
                out.append('%')
                val hex = "0123456789ABCDEF"
                out.append(hex[value ushr 4]).append(hex[value and 0x0F])
            }
        }
        return out.toString()
    }
}
