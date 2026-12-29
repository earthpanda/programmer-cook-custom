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
/** 文本高亮区间（字符下标 `[start, end)`，前缀 / 差值高亮用；纯数据可单测）。 */
data class HighlightRange(val start: Int, val end: Int)

/**
 * vc26 搜索命中判定结果（供后续「软键盘 + 精确命中大图卡」复用，不改当前列表 UI）：
 * - [exact] 精确 / 唯一命中（`null` = 不弹大图卡，走普通列表）；
 * - [hits] 原始（模糊）结果列表，保持 `SearchQueries.search` 的顺序与内容，大图卡出现时列表仍可完整渲染。
 */
data class SearchOutcome(val exact: SearchHit?, val hits: List<SearchHit>)

/**
 * vc28 候选词（方向 4 + 2）：候选行「前缀亮 + 补全灰」的一条。
 * [word] = 完整菜名；[highlight] = 应高亮的字符区间（来自菜名高亮规则；null = 不高亮只补全）。
 */
data class CandidateWord(val word: String, val highlight: HighlightRange?)

object SearchQueries {
    const val DEFAULT_LIMIT = 60

    fun search(repo: RecipeRepository, rawQuery: String, limit: Int = DEFAULT_LIMIT): List<SearchHit> {
        val tokens = rawQuery.trim().split(Regex("\\s+")).map { it.trim() }.filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return emptyList()
        // vc61（SEARCH-FAST-BACK S1）：单 token 纯首字母（a–z、1–4 位）走仓库的**首字母预计算索引**快路径
        // （`repo.search` 内部识别：候选倒排 + 预小写字段 + 结果备忘）；不是纯首字母 / 索引未就绪 → 旧全量扫描。
        // 公开签名与返回（List<SearchHit> 的顺序 / 分数 / matchedOn）不变。
        if (tokens.size == 1) return repo.search(tokens[0], limit)
        var hits = repo.search(tokens[0], limit)
        for (token in tokens.drop(1)) {
            val nextIds = repo.search(token, limit).map { it.recipe.id }.toSet()
            hits = hits.filter { it.recipe.id in nextIds }
        }
        return hits
    }

    /**
     * 命中方式标签（结果行每行**只保留一个**，0.5.0 搜索页规范：不堆叠多标签；
     * 优先级：精确 > 菜名 > 别名 > 首字母 > 全拼 > 原料 > 厨具 > 标签 > 内容）：
     * 「精确」/「首字母」/「全拼」/「菜名」/「别名」/「原料」/「厨具」/「标签」/「内容」。
     * 说明：`hsr` → 首字母、`hongshao` → 全拼、`hongshaorou` / 完整菜名 → 精确；原料 / 厨具 / 标签用中性说法。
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

    // ------------------------------------------------------------ 精确 / 唯一命中判定（vc26，供大图卡复用）

    /** 命中来自菜名本身的 MatchField（菜名 / 精确 / 全拼 / 首字母）；原料 / 厨具 / 标签 / 正文不算。 */
    private val NAME_MATCH_FIELDS = setOf(
        MatchField.EXACT,
        MatchField.NAME,
        MatchField.PINYIN,
        MatchField.INITIALS,
    )

    /**
     * vc26：判断是否「精确 / 唯一命中」（纯函数，不改 [search] 结果）：
     * 1) 全名精确：归一化菜名与归一化 query 全等（如 `红烧鱼`、`拔丝土豆`、`Mojito莫吉托`，忽略大小写 / 空白差异）；
     * 2) 唯一命中且为菜名匹配：`hits.size == 1` 且该条 `matchedOn` 含菜名类字段（菜名 / 精确 / 全拼 / 首字母）
     *    （如 `basitudou` 完整全拼、`bstd` 首字母唯一命中）；
     * 其余（多命中 / 仅原料等非菜名命中 / 空输入 / 空结果）返回 `null` → 不弹大图卡。
     */
    fun exactRecipeMatch(rawQuery: String, hits: List<SearchHit>): SearchHit? {
        val query = normalizeForMatch(rawQuery)
        if (query.isEmpty() || hits.isEmpty()) return null
        // 1) 全名精确
        hits.firstOrNull { normalizeForMatch(it.entry.name) == query }?.let { return it }
        // 2) 唯一命中且为菜名匹配
        if (hits.size == 1) {
            val only = hits.single()
            if (only.matchedOn.any { it in NAME_MATCH_FIELDS }) return only
        }
        return null
    }

    /** 对已有命中列表判定精确 / 唯一命中，并原样保留模糊结果列表（大图卡 + 列表共用）。 */
    fun evaluate(rawQuery: String, hits: List<SearchHit>): SearchOutcome =
        SearchOutcome(exact = exactRecipeMatch(rawQuery, hits), hits = hits)

    /** 一步执行搜索并返回精确 / 唯一命中 + 模糊结果列表，供后续大图卡 UI 直接消费。 */
    fun evaluate(repo: RecipeRepository, rawQuery: String, limit: Int = DEFAULT_LIMIT): SearchOutcome =
        evaluate(rawQuery, search(repo, rawQuery, limit))

    // ------------------------------------------------------------ 精确命中下方「其他相关」（vc32 G-08）

    /**
     * vc32（G-08）：精确命中下方「其他相关」的检索字头 —— 查询前 2 字（如 `红烧鱼` → `红烧`），
     * 让副标「同一字头『红烧』的其它做法」与列表语义一致；不足 2 字 / 纯 ASCII 查询（拼音 / 英文）
     * 返回 `null`（退回「名称含完整查询词的其它做法」，避免 `mo` 之类误关联）。
     */
    fun relatedHead(rawQuery: String): String? {
        val query = rawQuery.trim().replace(Regex("\\s+"), "")
        if (query.length < 2) return null
        val head = query.take(2)
        return if (head.any { it.code >= 0x80 }) head else null
    }

    /**
     * vc32（G-08）：精确命中大图卡下方「其他相关」列表（排除精确项本身）：
     * - 有字头（[relatedHead] 非空）→ 按字头重新检索（`红烧鱼` → 红烧鲤鱼 / 鸡翅 / 猪蹄 / 茄子 / 冬瓜…），
     *   副标「同一字头『红烧』的其它做法」与列表一致；
     * - 无字头（拼音 / 英文 / 短查询）→ 保留当前模糊命中里除精确项外的其它菜，
     *   副标「名称含『…』的其它做法」。
     */
    fun relatedHits(
        repo: RecipeRepository,
        rawQuery: String,
        exact: SearchHit,
        hits: List<SearchHit>,
        limit: Int = DEFAULT_LIMIT,
    ): List<SearchHit> {
        val exactUid = exact.entry.uid
        val head = relatedHead(rawQuery)
        if (head != null) {
            return search(repo, head, limit).filter { it.entry.uid != exactUid }
        }
        return hits.filter { it.entry.uid != exactUid }
    }

    /** vc32（G-08）：「其他相关」副标（与 [relatedHits] 的列表来源保持同一语义）。 */
    fun relatedSubtitle(rawQuery: String): String {
        val head = relatedHead(rawQuery)
        return if (head != null) "同一字头「$head」的其它做法" else "名称含「${rawQuery.trim()}」的其它做法"
    }

    /** 精确比较用归一化：去首尾空白、转小写、去掉全部空白（与仓库查询归一化口径一致）。 */
    private fun normalizeForMatch(text: String): String =
        text.trim().lowercase().replace(Regex("\\s+"), "")

    // ------------------------------------------------------------ 候选行 / 无结果建议（vc28 方向 4+2）

    /**
     * vc28 候选词（最多 [limit] 条，默认 5）：从当前命中里取菜名，按原顺序去重；
     * 高亮区间复用 [highlightRanges]（中文前缀 / 首字母 / 全拼差值高亮），渲染为「前缀亮（t_1 粗）+ 补全灰」。
     * 空输入 / 无命中 → 空列表（候选行隐藏）。
     */
    fun candidates(rawQuery: String, hits: List<SearchHit>, limit: Int = 5): List<CandidateWord> {
        if (rawQuery.isBlank() || hits.isEmpty() || limit <= 0) return emptyList()
        val out = ArrayList<CandidateWord>()
        val seen = HashSet<String>()
        for (hit in hits) {
            val name = hit.entry.name.trim()
            if (name.isEmpty() || !seen.add(name)) continue
            val range = highlightRanges(rawQuery, hit).firstOrNull()
            out += CandidateWord(word = name, highlight = range)
            if (out.size >= limit) break
        }
        return out
    }

    /**
     * vc29 长菜名自适应字号（纯函数，单行 serif 标题防截断）：
     * 按 [baseSp] 排一行时若字数超过 [maxWidthDp] 能容纳的长度，按 `maxWidthDp / (len × (1 + letterSpacing))`
     * 等比缩小（不低于 [minSp]），让最长 10 字菜名 + 食印完整显示、不出现省略号。
     */
    fun titleSpFor(
        name: String,
        baseSp: Float,
        maxWidthDp: Float,
        letterSpacing: Float = 0.04f,
        minSp: Float = 34f,
    ): Float {
        val len = name.trim().length
        if (len <= 0 || maxWidthDp <= 0f) return baseSp
        val fit = maxWidthDp / (len * (1f + letterSpacing))
        return if (fit >= baseSp) baseSp else fit.coerceAtLeast(minSp)
    }

    /**
     * vc28 无结果换词建议（纯函数）：优先与 query 首字相同的热词，再补足其余热词；排除与 query 相同的词，去重后最多 [limit] 条。
     */
    fun noResultSuggestions(rawQuery: String, hotKeywords: List<String>, limit: Int = 6): List<String> {
        val q = normalizeForMatch(rawQuery)
        val hot = hotKeywords.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            .filter { normalizeForMatch(it) != q }
        if (hot.isEmpty() || limit <= 0) return emptyList()
        val first = q.firstOrNull()?.toString().orEmpty()
        val related = if (first.isEmpty()) emptyList() else hot.filter { it.contains(first) }
        return (related + hot).distinct().take(limit)
    }

    // ------------------------------------------------------------ 前缀 / 差值高亮（香哈式）

    /**
     * 查询串按空白拆词，返回各词在原串中的字符下标区间（与 [search] 的 `\\s+` 拆词同规则，空格不入区间）。
     * 例：`"hong shao"` → `[(0,4), (5,9)]`；空白串 / 空串 → `[]`。
     */
    fun tokenRanges(rawQuery: String): List<HighlightRange> {
        val ranges = ArrayList<HighlightRange>()
        var index = 0
        while (index < rawQuery.length) {
            if (rawQuery[index].isWhitespace()) {
                index++
                continue
            }
            val start = index
            while (index < rawQuery.length && !rawQuery[index].isWhitespace()) index++
            ranges += HighlightRange(start, index)
        }
        return ranges
    }

    /**
     * 输入条上应高亮的区间（与结果菜名高亮同色）：
     * - 有命中 → 参与命中的各个词（空格不亮；整串输入通常就是词的拼接）；
     * - 无命中 / 空白 → 空（整串照常显示，不误导为命中）。
     */
    fun inputHighlightRanges(rawQuery: String, hasHits: Boolean): List<HighlightRange> =
        if (hasHits) tokenRanges(rawQuery) else emptyList()

    /**
     * 结果菜名中应高亮的片段（香哈式差值高亮：把输入串「差」回菜名的命中前缀）：
     * 1. 菜名（含英文 / 数字）直接包含查询词 → 命中子串首次出现区间（`红烧` → `红烧鱼` 的「红烧」；
     *    `mojito` → `Mojito莫吉托` 的「Mojito」）；
     * 2. 纯 ASCII 词命中首字母 → 首字母下标映射回菜名字符（`hs` → `红烧鱼` 的「红烧」；
     *    `hsr` → `徽派红烧肉` 的「红烧肉」；`scjd` → `西红柿炒鸡蛋` 的「炒鸡蛋」）；
     * 3. 纯 ASCII 词命中全拼 → 用首字母把拼音切成音节，再把拼音下标映射回菜名字符
     *    （`hongshao` → 红烧鱼 的「红烧」；`hongshaorou` → 简易红烧肉 的「红烧肉」）；
     * 4. 仅原料 / 厨具 / 标签 / 正文命中（菜名本身不包含查询）→ 返回空，不高亮菜名。
     */
    fun highlightRanges(rawQuery: String, hit: SearchHit): List<HighlightRange> =
        highlightRanges(rawQuery, hit.entry.name, hit.entry.pinyin, hit.entry.initials)

    /** [highlightRanges] 的纯字符串形态（菜名 / 全拼 / 首字母），便于单测与候选复用。 */
    fun highlightRanges(rawQuery: String, name: String, pinyin: String, initials: String): List<HighlightRange> {
        if (name.isEmpty()) return emptyList()
        val tokens = tokenRanges(rawQuery).map { rawQuery.substring(it.start, it.end).lowercase() }
        if (tokens.isEmpty()) return emptyList()
        val lowerName = name.lowercase()
        val positions = initialCharPositions(name)
        val raw = ArrayList<HighlightRange>()
        for (token in tokens) {
            highlightToken(
                token = token,
                lowerName = lowerName,
                lowerPinyin = pinyin.lowercase(),
                lowerInitials = initials.lowercase(),
                positions = positions,
            )?.let { raw += it }
        }
        return mergeRanges(raw, name.length)
    }

    private fun highlightToken(
        token: String,
        lowerName: String,
        lowerPinyin: String,
        lowerInitials: String,
        positions: List<Int>,
    ): HighlightRange? {
        if (token.isEmpty()) return null
        // 1) 菜名直接包含（中文菜名 / 英文数字菜名）
        val nameIndex = lowerName.indexOf(token)
        if (nameIndex >= 0) {
            return HighlightRange(nameIndex, (nameIndex + token.length).coerceAtMost(lowerName.length))
        }
        // 非 ASCII 词不走拼音映射（中文词不在菜名里就是原料 / 标签等命中）
        if (token.any { it.code >= 0x80 } || positions.isEmpty()) return null
        // 2) 首字母命中 → 菜名字符下标
        val initialsIndex = lowerInitials.indexOf(token)
        if (initialsIndex >= 0) {
            val startPos = positions.getOrNull(initialsIndex)
            val endPos = positions.getOrNull((initialsIndex + token.length - 1).coerceAtMost(positions.lastIndex))
            if (startPos != null && endPos != null) return HighlightRange(startPos, endPos + 1)
        }
        // 3) 全拼命中 → 按首字母切音节 → 菜名字符下标
        val pinyinIndex = lowerPinyin.indexOf(token)
        if (pinyinIndex >= 0) {
            val starts = pinyinSyllableStarts(lowerPinyin, lowerInitials) ?: return null
            val startSyllable = syllableIndexAt(starts, pinyinIndex)
            val endSyllable = syllableIndexAt(starts, pinyinIndex + token.length - 1)
            val startPos = positions.getOrNull(startSyllable) ?: return null
            val endPos = positions.getOrNull(endSyllable) ?: positions.lastOrNull() ?: return null
            return HighlightRange(startPos, endPos + 1)
        }
        return null
    }

    /** 菜名中可对应一个拼音首字母的字符下标（跳过全角括号等标点；`酸梅汤（半成品加工）` → 8 个）。 */
    private fun initialCharPositions(name: String): List<Int> {
        val positions = ArrayList<Int>(name.length)
        for (index in name.indices) {
            if (name[index].isLetterOrDigit()) positions += index
        }
        return positions
    }

    /** 以首字母在拼音中的位置近似切出每个字的音节起点（贪心、单调递增；解析失败返回 null）。 */
    private fun pinyinSyllableStarts(pinyin: String, initials: String): IntArray? {
        if (pinyin.isEmpty() || initials.isEmpty()) return null
        val starts = IntArray(initials.length)
        var from = 0
        for (index in initials.indices) {
            val found = pinyin.indexOf(initials[index], from)
            if (found < 0) return null
            starts[index] = found
            from = found + 1
        }
        return starts
    }

    /** 拼音下标 → 音节（字）下标：最后一个起点 ≤ 该下标。 */
    private fun syllableIndexAt(starts: IntArray, pinyinIndex: Int): Int {
        var result = 0
        for (index in starts.indices) {
            if (starts[index] <= pinyinIndex) result = index else break
        }
        return result
    }

    /** 多词命中同一段菜名时合并重叠 / 相邻区间（`hong shao rou` → 红烧肉 一整段）。 */
    private fun mergeRanges(ranges: List<HighlightRange>, maxLength: Int): List<HighlightRange> {
        if (ranges.isEmpty()) return emptyList()
        val sorted = ranges
            .map { HighlightRange(it.start.coerceIn(0, maxLength), it.end.coerceIn(0, maxLength)) }
            .filter { it.start < it.end }
            .sortedBy { it.start }
        if (sorted.isEmpty()) return emptyList()
        val merged = ArrayList<HighlightRange>()
        var current = sorted.first()
        for (index in 1 until sorted.size) {
            val next = sorted[index]
            if (next.start <= current.end) {
                current = HighlightRange(current.start, maxOf(current.end, next.end))
            } else {
                merged += current
                current = next
            }
        }
        merged += current
        return merged
    }
}

/**
 * vc28 搜索页焦点区域（BACK 逐级判定用，纯枚举）：
 * OVERLAY = 输入浮层（键盘 / 候选行）；INPUT = 细输入条；CONTENT = 落地/结果内容区；NAV = 顶栏；OTHER = 其它。
 */
enum class SearchFocusZone {
    /** 浮层（候选行 / 浮层键盘）。 */
    OVERLAY,

    /** 细输入条。 */
    INPUT,

    /** 落地 / 结果内容区（分类磁贴 / 热词 / 最近卡 / 大图卡 / 行卡 / 换词建议）。 */
    CONTENT,

    /** 全站顶栏导航。 */
    NAV,

    /** 其它 / 无焦点。 */
    OTHER,
}

/** 搜索页按 BACK 时的动作（vc61 S2：浮层/输入条有词 → 删末字并保焦；浮层无词 → 收浮层；内容/输入条无词 → 顶栏搜索 tab；顶栏/其它 → 退出搜索页）。 */
enum class SearchBackAction {
    /** 浮层或细输入条已有查询词 → 删除查询串最后一个字符（保持当前浮层/输入条焦点）。 */
    BACKSPACE_QUERY,

    /** 输入浮层开且无查询词 → 收起浮层（焦点回细输入条）。 */
    CLOSE_OVERLAY,

    /** 内容区 / 细输入条（无查询词）→ 焦点回顶栏「搜索」tab。 */
    FOCUS_NAV,

    /** 顶栏 / 其它 → 退出搜索页（返回上一级）。 */
    EXIT_SEARCH,
}

/** 搜索页 BACK 语义（纯函数，可单测）。 */
object SearchBackPolicy {
    fun onBack(zone: SearchFocusZone, hasQuery: Boolean = false): SearchBackAction = when {
        hasQuery && (zone == SearchFocusZone.OVERLAY || zone == SearchFocusZone.INPUT) ->
            SearchBackAction.BACKSPACE_QUERY
        zone == SearchFocusZone.OVERLAY -> SearchBackAction.CLOSE_OVERLAY
        zone == SearchFocusZone.INPUT || zone == SearchFocusZone.CONTENT -> SearchBackAction.FOCUS_NAV
        else -> SearchBackAction.EXIT_SEARCH
    }

    /**
     * 焦点区域判定：不依赖具体控件，由 Activity 传入三个布尔（浮层开且在浮层内 / 在输入条 / 在内容区）。
     */
    fun zoneFor(
        hasFocus: Boolean,
        inOverlay: Boolean,
        inInput: Boolean = false,
        inNav: Boolean = false,
        inContent: Boolean = false,
    ): SearchFocusZone = when {
        !hasFocus -> SearchFocusZone.OTHER
        inOverlay -> SearchFocusZone.OVERLAY
        inNav -> SearchFocusZone.NAV
        inInput -> SearchFocusZone.INPUT
        inContent -> SearchFocusZone.CONTENT
        else -> SearchFocusZone.OTHER
    }
}

/** 搜索页当前焦点落点（底部提示条文案判定用，纯枚举）。 */
enum class SearchFocusTarget {
    /** 旧版返回胶囊（vc28 A 版改用顶栏/系统 BACK，保留兼容）。 */
    BACK,

    /** 细输入条（显示当前串 / 占位「按 OK 输入…」；OK 开浮层）。 */
    INPUT,

    /** 浮层键盘任意按键（含功能行 / 收起）。 */
    KEYBOARD,

    /** 浮层候选行 chip（前缀亮 + 补全灰）。 */
    CANDIDATE,

    /** 落地态热门搜索词 chip。 */
    HOT,

    /** 落地态分类磁贴 / 最近在看大卡。 */
    LANDING,

    /** 结果列表行卡 / 相关卡。 */
    RESULT,

    /** 精确命中大图卡（16:9 封面 + 菜名 + 食印 + 事实条 + 看做法）。 */
    BIG_CARD,

    /** 无结果换词建议 chip。 */
    SUGGESTION,

    /** 全站顶栏导航（TopNavBar 的 tab / 齿轮）：停留 250ms 即切换，↓ 进本页。 */
    NAV,

    /** 无匹配空态（已输入但 0 命中）：提示条显示「无匹配」。 */
    NO_RESULT,

    /** 无焦点（加载中 / 正在重建列表）。 */
    NONE,
}

/**
 * 进入搜索页时默认焦点落在哪（vc22）：
 * 统一落全站顶栏当前「搜索」tab（`TopNavBar` autoFocusCurrentTab / `focusTab`；聚焦当前 tab 不触发停留切换），
 * 用户按 ↓ → 输入框，再 ↓ → 键盘；任何入口（顶栏停留切换 / 深链 `q=` / 建议）都不自动聚焦键盘字母区。
 * [INPUT] / [KEYBOARD] 仅作无顶栏时的兜底。
 */
enum class SearchInitialFocus {
    /** 顶栏当前 tab「搜索」（默认；↓ → 输入框 → ↓ → 键盘）。 */
    NAV_TAB,

    /** 兜底：输入框（顶栏缺失时，仍不聚焦键盘字母区）。 */
    INPUT,

    /** 兜底：键盘首键 Q（仅在顶栏与输入框都拿不到焦点时）。 */
    KEYBOARD,
}
