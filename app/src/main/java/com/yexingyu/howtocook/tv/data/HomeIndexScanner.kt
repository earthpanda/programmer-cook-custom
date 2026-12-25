package com.yexingyu.howtocook.tv.data

import com.yexingyu.howtocook.tv.logic.RecipeFilters

/**
 * vc31：首页轻量扫描器（纯 Kotlin，无 Android / kotlinx 依赖）。
 *
 * ### 背景（vc30 外部数据包冷启动慢）
 * 随包内置包带 `data/home-index.json`（~235KB，只含首页字段），首屏 `preloadHome()` 解析很快；
 * 但**外部数据包**（`filesDir/packs/<packId>-v<n>/`，主盒当前生效的就是 `menu-pack-cn` v5）通常没有这个索引，
 * vc30 的 `preloadHome()` 会回退完整 `catalog` 解析（kotlinx 反序列化 3MB recipes.json + steps/ingredients，
 * 主盒实测 ~1.5s）→ 首屏内容帧落在 3.3–3.4s。
 *
 * 本扫描器一次顺序扫过 recipes.json 文本，只抽取首页字段（与 `tools/gen_home_index.py` 完全同口径，
 * 产出与 `HomeIndexFile` 同构，后续复用 `RecipeRepository` 的轻量映射 `toHomeRecipes`）：
 * - id / name / category / categoryName / summary / difficulty / calories / estimatedMinutes / coverStatus /
 *   cover.file / cover.fullFile / tags / tools / sourceId（逐条保留多源来源）；
 * - 「空气炸锅」命中：tools / ingredientsRaw / ingredientsNormalized / ingredients[].items /
 *   steps.flat[].text / steps.sections[].steps[].text / searchText 任一含关键字（口径同
 *   `RecipeFilters.mentionsAirFryer` / gen_home_index.py）。
 * steps / ingredients 等大字段只做跳过扫描，不构造对象；不触发 kotlinx.serialization 类加载。
 *
 * 容错：结构异常（缺括号 / 坏转义 / 非字符串）抛 [IllegalArgumentException]，由调用方回退完整目录。
 */
class HomeIndexScanner(
    private val text: String,
    private val keyword: String = RecipeFilters.AIR_FRYER_KEYWORD,
) {

    private var pos = 0
    private val n = text.length

    /** 扫描整份 recipes.json，返回与 home-index.json 同结构的索引（schemaVersion=1）。 */
    fun scan(): HomeIndexFile {
        pos = 0
        expect('{')
        var sourceId = SourceIds.DEFAULT
        var recipes: List<HomeRecipeIndex> = emptyList()
        ws()
        if (peek() == '}') {
            pos++
        } else {
            while (true) {
                val key = readString()
                expect(':')
                when (key) {
                    "sourceId" -> sourceId = readStringOrEmpty().ifBlank { SourceIds.DEFAULT }
                    "recipes" -> recipes = readRecipes()
                    else -> skipValue()
                }
                ws()
                val c = text[pos]
                if (c == ',') {
                    pos++
                    continue
                }
                if (c == '}') {
                    pos++
                    break
                }
                fail("expected ',' or '}' at top level")
            }
        }
        return HomeIndexFile(
            schemaVersion = 1,
            sourceId = sourceId,
            recipeCount = recipes.size,
            recipes = recipes,
        )
    }

    // ---------------------------------------------------------------- 结构遍历

    private fun readRecipes(): List<HomeRecipeIndex> {
        expect('[')
        val out = ArrayList<HomeRecipeIndex>(384)
        ws()
        if (peek() == ']') {
            pos++
            return out
        }
        while (true) {
            ws()
            if (peek() == '{') out.add(readRecipe()) else skipValue()
            ws()
            val c = text[pos]
            if (c == ',') {
                pos++
                continue
            }
            if (c == ']') {
                pos++
                break
            }
            fail("expected ',' or ']' in recipes")
        }
        return out
    }

    private fun readRecipe(): HomeRecipeIndex {
        expect('{')
        var id = ""
        var name = ""
        var category = ""
        var categoryName = ""
        var summary = ""
        var difficulty = 0
        var calories = 0
        var minutes: Int? = null
        var coverStatus = ""
        var coverFile: String? = null
        var fullCoverFile: String? = null
        var tags: List<String> = emptyList()
        var tools: List<String> = emptyList()
        var recipeSourceId = ""
        var airFryer = false
        ws()
        if (peek() == '}') {
            pos++
        } else {
            while (true) {
                val key = readString()
                expect(':')
                when (key) {
                    "id" -> id = readStringOrEmpty()
                    "name" -> name = readStringOrEmpty()
                    "category" -> category = readStringOrEmpty()
                    "categoryName" -> categoryName = readStringOrEmpty()
                    "summary" -> summary = readStringOrEmpty()
                    "difficulty" -> difficulty = readIntOrDefault(0)
                    "calories" -> calories = readIntOrDefault(0)
                    "estimatedMinutes" -> minutes = readNullableInt()
                    "coverStatus" -> coverStatus = readStringOrEmpty()
                    "sourceId" -> recipeSourceId = readStringOrEmpty()
                    "cover" -> {
                        ws()
                        if (consumeNull()) {
                            // cover: null → 两个路径都保持 null
                        } else {
                            expect('{')
                            ws()
                            if (peek() == '}') {
                                pos++
                            } else {
                                while (true) {
                                    val ck = readString()
                                    expect(':')
                                    when (ck) {
                                        "file" -> coverFile = readNullableString()
                                        "fullFile" -> fullCoverFile = readNullableString()
                                        else -> skipValue()
                                    }
                                    ws()
                                    val c = text[pos]
                                    if (c == ',') {
                                        pos++
                                        continue
                                    }
                                    if (c == '}') {
                                        pos++
                                        break
                                    }
                                    fail("expected ',' or '}' in cover")
                                }
                            }
                        }
                    }
                    "tags" -> tags = readStringList(needValues = true).values
                    "tools" -> {
                        val r = readStringList(needValues = true)
                        tools = r.values
                        if (r.keywordHit) airFryer = true
                    }
                    "ingredientsRaw", "ingredientsNormalized" -> if (readStringList(needValues = false).keywordHit) airFryer = true
                    "ingredients" -> if (scanIngredients()) airFryer = true
                    "steps" -> if (scanSteps()) airFryer = true
                    "searchText" -> if (readStringKeyword()) airFryer = true
                    else -> skipValue()
                }
                ws()
                val c = text[pos]
                if (c == ',') {
                    pos++
                    continue
                }
                if (c == '}') {
                    pos++
                    break
                }
                fail("expected ',' or '}' in recipe")
            }
        }
        return HomeRecipeIndex(
            id = id,
            name = name,
            category = category,
            categoryName = categoryName,
            summary = summary,
            difficulty = difficulty,
            calories = calories,
            estimatedMinutes = minutes,
            coverStatus = coverStatus,
            coverFile = coverFile,
            fullCoverFile = fullCoverFile,
            tags = tags,
            tools = tools,
            airFryer = airFryer,
            sourceId = recipeSourceId,
        )
    }

    /** `ingredients: [ { items: [...] }, ... ]`：只读各分组的 `items` 字符串数组，命中关键字返回 true。 */
    private fun scanIngredients(): Boolean {
        expect('[')
        var hit = false
        ws()
        if (peek() == ']') {
            pos++
            return false
        }
        while (true) {
            ws()
            if (peek() == '{') {
                expect('{')
                ws()
                if (peek() == '}') {
                    pos++
                } else {
                    while (true) {
                        val key = readString()
                        expect(':')
                        if (key == "items") {
                            if (readStringList(needValues = false).keywordHit) hit = true
                        } else {
                            skipValue()
                        }
                        ws()
                        val c = text[pos]
                        if (c == ',') {
                            pos++
                            continue
                        }
                        if (c == '}') {
                            pos++
                            break
                        }
                        fail("expected ',' or '}' in ingredient group")
                    }
                }
            } else {
                skipValue()
            }
            ws()
            val c = text[pos]
            if (c == ',') {
                pos++
                continue
            }
            if (c == ']') {
                pos++
                break
            }
            fail("expected ',' or ']' in ingredients")
        }
        return hit
    }

    /** `steps: { flat: [ { text } ], sections: [ { steps: [ { text } ] } ] }`：只查 `text` 是否含关键字。 */
    private fun scanSteps(): Boolean {
        ws()
        if (consumeNull()) return false
        expect('{')
        var hit = false
        ws()
        if (peek() == '}') {
            pos++
            return false
        }
        while (true) {
            val key = readString()
            expect(':')
            when (key) {
                "flat" -> if (scanStepArrayText()) hit = true
                "sections" -> if (scanSections()) hit = true
                else -> skipValue()
            }
            ws()
            val c = text[pos]
            if (c == ',') {
                pos++
                continue
            }
            if (c == '}') {
                pos++
                break
            }
            fail("expected ',' or '}' in steps")
        }
        return hit
    }

    /** `[ { text: "..." }, ... ]` 步骤数组（flat[] 与 sections[].steps[] 共用）。 */
    private fun scanStepArrayText(): Boolean {
        expect('[')
        var hit = false
        ws()
        if (peek() == ']') {
            pos++
            return false
        }
        while (true) {
            ws()
            if (peek() == '{') {
                expect('{')
                ws()
                if (peek() == '}') {
                    pos++
                } else {
                    while (true) {
                        val key = readString()
                        expect(':')
                        if (key == "text") {
                            if (readStringKeyword()) hit = true
                        } else {
                            skipValue()
                        }
                        ws()
                        val c = text[pos]
                        if (c == ',') {
                            pos++
                            continue
                        }
                        if (c == '}') {
                            pos++
                            break
                        }
                        fail("expected ',' or '}' in step")
                    }
                }
            } else {
                skipValue()
            }
            ws()
            val c = text[pos]
            if (c == ',') {
                pos++
                continue
            }
            if (c == ']') {
                pos++
                break
            }
            fail("expected ',' or ']' in steps array")
        }
        return hit
    }

    /** `sections: [ { steps: [ { text } ] }, ... ]`。 */
    private fun scanSections(): Boolean {
        expect('[')
        var hit = false
        ws()
        if (peek() == ']') {
            pos++
            return false
        }
        while (true) {
            ws()
            if (peek() == '{') {
                expect('{')
                ws()
                if (peek() == '}') {
                    pos++
                } else {
                    while (true) {
                        val key = readString()
                        expect(':')
                        if (key == "steps") {
                            if (scanStepArrayText()) hit = true
                        } else {
                            skipValue()
                        }
                        ws()
                        val c = text[pos]
                        if (c == ',') {
                            pos++
                            continue
                        }
                        if (c == '}') {
                            pos++
                            break
                        }
                        fail("expected ',' or '}' in step section")
                    }
                }
            } else {
                skipValue()
            }
            ws()
            val c = text[pos]
            if (c == ',') {
                pos++
                continue
            }
            if (c == ']') {
                pos++
                break
            }
            fail("expected ',' or ']' in sections")
        }
        return hit
    }

    // ---------------------------------------------------------------- 基础读取

    private data class StringListResult(val values: List<String>, val keywordHit: Boolean)

    private fun readStringList(needValues: Boolean): StringListResult {
        expect('[')
        ws()
        if (peek() == ']') {
            pos++
            return EMPTY_STRING_LIST
        }
        val out = ArrayList<String>(4)
        var hit = false
        while (true) {
            ws()
            val c0 = if (pos < n) text[pos] else fail("unexpected EOF in string list")
            if (c0 == '"') {
                if (needValues) {
                    val s = readString()
                    out.add(s)
                    if (!hit && s.contains(keyword)) hit = true
                } else {
                    if (readStringKeyword()) hit = true
                }
            } else {
                skipValue()
            }
            ws()
            val c = text[pos]
            if (c == ',') {
                pos++
                continue
            }
            if (c == ']') {
                pos++
                break
            }
            fail("expected ',' or ']' in string list")
        }
        return StringListResult(out, hit)
    }

    /** 读一个 JSON 字符串并只判断是否含关键字：无转义时直接在原串区间比较（不分配 String）。 */
    private fun readStringKeyword(): Boolean {
        ws()
        if (pos >= n || text[pos] != '"') fail("expected string")
        val start = pos + 1
        val q = findStringEnd(start)
        pos = q + 1
        val k = keyword.length
        if (k == 0) return true
        val limit = q - k
        var i = start
        var escaped = false
        while (i < q) {
            val c = text[i]
            if (c == '\\') escaped = true
            if (i <= limit && c == keyword[0] && text.regionMatches(i, keyword, 0, k)) return true
            i++
        }
        // 有转义序列时（罕见）退回解码后再查
        if (escaped) return decodeEscapes(text.substring(start, q)).contains(keyword)
        return false
    }

    private fun readStringOrEmpty(): String {
        ws()
        if (pos >= n) fail("unexpected EOF")
        if (text[pos] == '"') return readString()
        skipValue()
        return ""
    }

    private fun readNullableString(): String? {
        ws()
        if (consumeNull()) return null
        if (pos >= n || text[pos] != '"') {
            skipValue()
            return null
        }
        return readString()
    }

    private fun readIntOrDefault(default: Int): Int {
        ws()
        if (pos >= n) fail("unexpected EOF")
        if (text[pos] == '"') {
            val s = readString().trim()
            return s.toIntOrNull() ?: default
        }
        if (consumeNull()) return default
        val tok = readNumberToken()
        return tok.toIntOrNull() ?: default
    }

    private fun readNullableInt(): Int? {
        ws()
        if (pos >= n) fail("unexpected EOF")
        if (text[pos] == '"') {
            val s = readString().trim()
            return if (s.isEmpty()) null else s.toIntOrNull()
        }
        if (consumeNull()) return null
        val tok = readNumberToken()
        return tok.toIntOrNull()
    }

    private fun readNumberToken(): String {
        val start = pos
        while (pos < n) {
            val c = text[pos]
            if (c in '0'..'9' || c == '-' || c == '+' || c == '.' || c == 'e' || c == 'E') pos++ else break
        }
        return text.substring(start, pos)
    }

    private fun consumeNull(): Boolean {
        if (pos + 4 <= n && text.regionMatches(pos, "null", 0, 4)) {
            pos += 4
            return true
        }
        return false
    }

    /**
     * 找字符串的结束引号下标（[start] = 开引号后一位）：引号前若有奇数个反斜杠则被转义，继续找下一个引号。
     * 用 `String.indexOf(Char)` 快扫 + 只在引号前数反斜杠（不会 O(n) 扫全文）。
     */
    private fun findStringEnd(start: Int): Int {
        var from = start
        while (true) {
            val q = text.indexOf('"', from)
            if (q < 0) fail("unterminated string")
            var bs = 0
            var k = q - 1
            while (k >= start && text[k] == '\\') {
                bs++
                k--
            }
            if ((bs and 1) == 0) return q
            from = q + 1
        }
    }

    /** 读 JSON 字符串（处理转义）；无转义走 `substring` 快路径。 */
    private fun readString(): String {
        ws()
        if (pos >= n || text[pos] != '"') fail("expected string")
        val start = pos + 1
        val q = findStringEnd(start)
        pos = q + 1
        val raw = text.substring(start, q)
        if (raw.indexOf('\\') < 0) return raw
        return decodeEscapes(raw)
    }

    /** 解码 JSON 字符串体里的转义序列（仅含 `\` 的字符串走这里）。 */
    private fun decodeEscapes(raw: String): String {
        val sb = StringBuilder(raw.length)
        val m = raw.length
        var i = 0
        while (i < m) {
            val c = raw[i]
            if (c != '\\') {
                sb.append(c)
                i++
                continue
            }
            i++
            if (i >= m) {
                sb.append('\\')
                break
            }
            when (raw[i]) {
                '"' -> { sb.append('"'); i++ }
                '\\' -> { sb.append('\\'); i++ }
                '/' -> { sb.append('/'); i++ }
                'b' -> { sb.append('\b'); i++ }
                'f' -> { sb.append('\u000C'); i++ }
                'n' -> { sb.append('\n'); i++ }
                'r' -> { sb.append('\r'); i++ }
                't' -> { sb.append('\t'); i++ }
                'u' -> {
                    if (i + 4 >= m) fail("bad \\u escape")
                    val v = raw.substring(i + 1, i + 5).toIntOrNull(16) ?: fail("bad \\u escape")
                    sb.append(v.toChar())
                    i += 5
                }
                else -> fail("bad escape")
            }
        }
        return sb.toString()
    }

    private fun skipString() {
        if (pos >= n || text[pos] != '"') fail("expected string")
        val q = findStringEnd(pos + 1)
        pos = q + 1
    }

    private fun skipValue() {
        ws()
        if (pos >= n) fail("unexpected EOF")
        when (text[pos]) {
            '"' -> skipString()
            '{', '[' -> skipComposite()
            else -> {
                while (pos < n) {
                    val c = text[pos]
                    if (c == ',' || c == '}' || c == ']' || c == ' ' || c == '\n' || c == '\r' || c == '\t') break
                    pos++
                }
            }
        }
    }

    /** 跳过完整对象 / 数组（按括号深度，跳过字符串内的括号）。 */
    private fun skipComposite() {
        var depth = 0
        while (pos < n) {
            val idx = text.indexOfAny(STRUCT_STOP, pos)
            if (idx < 0) break
            pos = idx
            when (text[idx]) {
                '"' -> skipString()
                '{', '[' -> {
                    depth++
                    pos++
                }
                '}', ']' -> {
                    depth--
                    pos++
                    if (depth <= 0) return
                }
                else -> pos++
            }
        }
        fail("unterminated composite")
    }

    private fun ws() {
        while (pos < n) {
            val c = text[pos]
            if (c == ' ' || c == '\n' || c == '\r' || c == '\t') pos++ else break
        }
    }

    private fun peek(): Char {
        ws()
        return if (pos < n) text[pos] else '\u0000'
    }

    private fun expect(c: Char) {
        ws()
        if (pos >= n || text[pos] != c) fail("expected '$c'")
        pos++
    }

    private fun fail(msg: String): Nothing = throw IllegalArgumentException("home-index-scan: $msg @$pos")

    private companion object {
        val EMPTY_STRING_LIST = StringListResult(emptyList(), false)
        val STRUCT_STOP = charArrayOf('"', '{', '[', '}', ']')
    }
}

/**
 * vc31：外部数据包首页索引（[HomeIndexScanner] 结果 / 扫描缓存）的本地缓存编解码（纯 Kotlin，无依赖）。
 *
 * 格式（UTF-8 文本，逐行）：
 * ```
 * HTCHOME1\t<sourceId>\t<recipeCount>
 * <id>\t<name>\t<category>\t<categoryName>\t<summary>\t<difficulty>\t<calories>\t<minutes|"">\t<coverStatus>\t
 *   <cf: "~"=null / "="+值>\t<ff: "~"=null / "="+值>\t<tags \u0001 连接>\t<tools \u0001 连接>\t<af 0/1>\t<sourceId>
 * ```
 * 字段内 `\` `\t` `\n` `\r` `\u0001` 转义；解析只做字符串切分（不触发 kotlinx 类加载），供冷启动快速读回。
 */
internal object HomeIndexCache {

    private const val MAGIC = "HTCHOME1"
    private const val LIST_SEP = '\u0001'
    private const val NULL_MARK = '~'
    private const val VALUE_MARK = '='

    fun encode(index: HomeIndexFile): String {
        val sb = StringBuilder(256 * 1024)
        sb.append(MAGIC).append('\t').append(encodeField(index.sourceId)).append('\t').append(index.recipes.size).append('\n')
        for (r in index.recipes) {
            sb.append(encodeField(r.id)).append('\t')
            sb.append(encodeField(r.name)).append('\t')
            sb.append(encodeField(r.category)).append('\t')
            sb.append(encodeField(r.categoryName)).append('\t')
            sb.append(encodeField(r.summary)).append('\t')
            sb.append(r.difficulty).append('\t')
            sb.append(r.calories).append('\t')
            sb.append(r.estimatedMinutes?.toString() ?: "").append('\t')
            sb.append(encodeField(r.coverStatus)).append('\t')
            sb.append(encodeNullable(r.coverFile)).append('\t')
            sb.append(encodeNullable(r.fullCoverFile)).append('\t')
            sb.append(encodeList(r.tags)).append('\t')
            sb.append(encodeList(r.tools)).append('\t')
            sb.append(if (r.airFryer) '1' else '0').append('\t')
            sb.append(encodeField(r.sourceId)).append('\n')
        }
        return sb.toString()
    }

    /** 解析失败 / 行数或字段数不符 → 返回 null（调用方重新扫描）。 */
    fun decode(text: String): HomeIndexFile? {
        val lines = text.split('\n')
        if (lines.isEmpty()) return null
        val header = lines[0].split('\t')
        if (header.size != 3 || header[0] != MAGIC) return null
        val sourceId = decodeField(header[1])
        val count = header[2].toIntOrNull() ?: return null
        if (count < 0) return null
        val out = ArrayList<HomeRecipeIndex>(count)
        var i = 1
        while (i < lines.size) {
            val line = lines[i]
            i++
            if (line.isEmpty()) continue
            val f = line.split('\t')
            if (f.size != 15) return null
            val minutes = if (f[7].isEmpty()) null else (f[7].toIntOrNull() ?: return null)
            out.add(
                HomeRecipeIndex(
                    id = decodeField(f[0]),
                    name = decodeField(f[1]),
                    category = decodeField(f[2]),
                    categoryName = decodeField(f[3]),
                    summary = decodeField(f[4]),
                    difficulty = f[5].toIntOrNull() ?: return null,
                    calories = f[6].toIntOrNull() ?: return null,
                    estimatedMinutes = minutes,
                    coverStatus = decodeField(f[8]),
                    coverFile = decodeNullableField(f[9]),
                    fullCoverFile = decodeNullableField(f[10]),
                    tags = decodeList(f[11]),
                    tools = decodeList(f[12]),
                    airFryer = f[13] == "1",
                    sourceId = decodeField(f[14]),
                ),
            )
        }
        if (out.size != count) return null
        return HomeIndexFile(
            schemaVersion = 1,
            sourceId = sourceId,
            recipeCount = count,
            recipes = out,
        )
    }

    private fun encodeNullable(s: String?): String =
        if (s == null) NULL_MARK.toString() else VALUE_MARK + encodeField(s)

    private fun decodeNullableField(s: String): String? =
        if (s.isNotEmpty() && s[0] == VALUE_MARK) decodeField(s.substring(1)) else null

    private fun encodeList(values: List<String>): String {
        if (values.isEmpty()) return ""
        val sb = StringBuilder(values.size * 8)
        for ((idx, v) in values.withIndex()) {
            if (idx > 0) sb.append(LIST_SEP)
            sb.append(encodeField(v))
        }
        return sb.toString()
    }

    private fun decodeList(s: String): List<String> {
        if (s.isEmpty()) return emptyList()
        val out = ArrayList<String>(4)
        var start = 0
        for (i in 0 until s.length) {
            if (s[i] == LIST_SEP) {
                out.add(decodeField(s.substring(start, i)))
                start = i + 1
            }
        }
        out.add(decodeField(s.substring(start)))
        return out
    }

    private fun encodeField(s: String): String {
        var needs = false
        for (c in s) {
            if (c == '\\' || c == '\t' || c == '\n' || c == '\r' || c == LIST_SEP) {
                needs = true
                break
            }
        }
        if (!needs) return s
        val sb = StringBuilder(s.length + 8)
        for (c in s) {
            when (c) {
                '\\' -> sb.append("\\\\")
                '\t' -> sb.append("\\t")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                LIST_SEP -> sb.append("\\u0001")
                else -> sb.append(c)
            }
        }
        return sb.toString()
    }

    private fun decodeField(s: String): String {
        if (s.indexOf('\\') < 0) return s
        val sb = StringBuilder(s.length)
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c != '\\') {
                sb.append(c)
                i++
                continue
            }
            if (i + 1 >= s.length) return s
            when (s[i + 1]) {
                '\\' -> { sb.append('\\'); i += 2 }
                't' -> { sb.append('\t'); i += 2 }
                'n' -> { sb.append('\n'); i += 2 }
                'r' -> { sb.append('\r'); i += 2 }
                'u' -> {
                    if (i + 6 <= s.length && s.substring(i + 2, i + 6) == "0001") {
                        sb.append(LIST_SEP)
                        i += 6
                    } else {
                        sb.append(s[i + 1])
                        i += 2
                    }
                }
                else -> { sb.append(s[i + 1]); i += 2 }
            }
        }
        return sb.toString()
    }
}
