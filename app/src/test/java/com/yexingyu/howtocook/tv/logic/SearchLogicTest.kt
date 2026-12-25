package com.yexingyu.howtocook.tv.logic

import com.yexingyu.howtocook.tv.data.DirectoryAssetSource
import com.yexingyu.howtocook.tv.data.MatchField
import com.yexingyu.howtocook.tv.data.RecipeRepository
import com.yexingyu.howtocook.tv.data.RecipeRepositoryTest
import com.yexingyu.howtocook.tv.TILE_NAME_SINGLE_LINE_MAX_CHARS
import com.yexingyu.howtocook.tv.inputCursorVisible
import com.yexingyu.howtocook.tv.noResultOverlayTopMarginPx
import com.yexingyu.howtocook.tv.recentCardDescription
import com.yexingyu.howtocook.tv.searchLandingFirstScreenHeightDp
import com.yexingyu.howtocook.tv.searchLandingViewportHeightDp
import com.yexingyu.howtocook.tv.searchTileLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

/**
 * vc28 搜索单测（方向 A「宋韵食帖」+ 方向 4 结果优先/浮层键盘 + 方向 2 候选行，去掉扫码）：
 * - 纯函数：26 键 QWERTY 布局 / 方向键、输入缓冲、高亮区间、候选词、换词建议、精确命中（evaluate/exactRecipeMatch）、
 *   提示条与 BACK 逐级策略、查询排序与命中标签；
 * - 源码护栏：落地三态（分类/热词/最近）、浮层键盘（3 行 26 键 + 空格/删除/清空/收起）、候选行、精确命中大图卡、
 *   模糊行卡、无结果换词建议、焦点/提示条/BACK/裁剪隔离、无扫码、键盘 ↑ 逐行（vc21c）、默认焦点顶栏搜索 tab（vc22）。
 */
class SearchLogicTest {

    private lateinit var repo: RecipeRepository

    @Before
    fun setUp() {
        repo = RecipeRepository(DirectoryAssetSource(RecipeRepositoryTest.assetsRoot()))
    }

    private fun searchSource(): String =
        File(File(appMainDir(), "java"), "com/yexingyu/howtocook/tv/SearchActivity.kt").readText(Charsets.UTF_8)

    // ------------------------------------------------------------ 键盘布局 / 导航（纯函数）

    @Test
    fun qwertyKeyboardHasAllLettersAndFunctionKeys() {
        // 4 行：10 + 9 + 7 个字母键 + 功能行 [空格][删除][清空]
        assertEquals(4, QwertyKeyboard.rows.size)
        assertEquals(listOf(10, 9, 7, 3), QwertyKeyboard.rows.map { it.size })
        assertEquals("QWERTYUIOP", QwertyKeyboard.rows[0].joinToString("") { it.label })
        assertEquals("ASDFGHJKL", QwertyKeyboard.rows[1].joinToString("") { it.label })
        assertEquals("ZXCVBNM", QwertyKeyboard.rows[2].joinToString("") { it.label })

        // 字母键：A–Z 每个恰好一次，且都是 LETTER
        assertEquals(26, QwertyKeyboard.letters.size)
        assertEquals(('A'..'Z').toList().toSet(), QwertyKeyboard.letters.toSet())
        assertEquals(26, QwertyKeyboard.letters.distinct().size)
        assertTrue(QwertyKeyboard.letterKeys.all { it.kind == QwertyKeyKind.LETTER && it.letter != null })

        // 功能行：空格 / 删除 / 清空
        assertEquals(
            listOf(QwertyKeyKind.SPACE, QwertyKeyKind.DELETE, QwertyKeyKind.CLEAR),
            QwertyKeyboard.functionKeys.map { it.kind },
        )
        assertEquals(listOf("空格", "删除", "清空"), QwertyKeyboard.functionKeys.map { it.label })
        assertEquals(29, QwertyKeyboard.allKeys.size)

        // 初始焦点 = 左上角 Q；布局里没有数字键（数字键盘输入已移除）
        assertEquals(QwertyKeyboard.rows[0][0], QwertyKeyboard.initialKey)
        assertEquals("Q", QwertyKeyboard.initialKey.label)
        assertTrue(QwertyKeyboard.allKeys.none { it.kind == QwertyKeyKind.LETTER && it.letter!!.isDigit() })
        assertEquals(
            setOf(QwertyKeyKind.LETTER, QwertyKeyKind.SPACE, QwertyKeyKind.DELETE, QwertyKeyKind.CLEAR),
            QwertyKeyboard.allKeys.map { it.kind }.toSet(),
        )
    }

    @Test
    fun qwertyKeyboardDirectionTargetsCoverAllEdges() {
        fun key(label: String): QwertyKey = QwertyKeyboard.allKeys.first { it.label == label }

        assertEquals(0 to 0, QwertyKeyboard.positionOf(key("Q")))
        assertEquals(0 to 9, QwertyKeyboard.positionOf(key("P")))
        assertEquals(1 to 0, QwertyKeyboard.positionOf(key("A")))
        assertEquals(2 to 6, QwertyKeyboard.positionOf(key("M")))
        assertEquals(3 to 0, QwertyKeyboard.positionOf(key("空格")))
        assertEquals(3 to 2, QwertyKeyboard.positionOf(key("清空")))
        assertEquals(key("M"), QwertyKeyboard.keyAt(2, 6))
        assertEquals(key("空格"), QwertyKeyboard.keyAt(3, 0))
        assertEquals(null, QwertyKeyboard.keyAt(9, 0))

        // ↑：最上行返回 null（→ 候选行）；逐行同列上移（vc21c 保持：S↑→W、Z↑→A）
        assertEquals(null, QwertyKeyboard.upTarget(key("Q")))
        assertEquals(null, QwertyKeyboard.upTarget(key("P")))
        assertEquals(key("Q"), QwertyKeyboard.upTarget(key("A")))
        assertEquals(key("W"), QwertyKeyboard.upTarget(key("S")))
        assertEquals(key("O"), QwertyKeyboard.upTarget(key("L")))
        assertEquals(key("A"), QwertyKeyboard.upTarget(key("Z")))
        assertEquals(key("J"), QwertyKeyboard.upTarget(key("M")))
        assertEquals(key("Z"), QwertyKeyboard.upTarget(key("空格")))
        assertEquals(key("X"), QwertyKeyboard.upTarget(key("删除")))
        assertEquals(key("C"), QwertyKeyboard.upTarget(key("清空")))

        // ↓：逐行同列；第三行按列落到功能行（Z/X/C → 空格，V/B/N → 删除，M → 清空）；功能行返回 null
        assertEquals(key("A"), QwertyKeyboard.downTarget(key("Q")))
        assertEquals(key("L"), QwertyKeyboard.downTarget(key("P")))
        assertEquals(key("Z"), QwertyKeyboard.downTarget(key("A")))
        assertEquals(key("M"), QwertyKeyboard.downTarget(key("L")))
        assertEquals(key("空格"), QwertyKeyboard.downTarget(key("Z")))
        assertEquals(key("空格"), QwertyKeyboard.downTarget(key("X")))
        assertEquals(key("空格"), QwertyKeyboard.downTarget(key("C")))
        assertEquals(key("删除"), QwertyKeyboard.downTarget(key("V")))
        assertEquals(key("删除"), QwertyKeyboard.downTarget(key("B")))
        assertEquals(key("删除"), QwertyKeyboard.downTarget(key("N")))
        assertEquals(key("清空"), QwertyKeyboard.downTarget(key("M")))
        assertEquals(null, QwertyKeyboard.downTarget(key("空格")))
        assertEquals(null, QwertyKeyboard.downTarget(key("清空")))
        assertEquals(key("空格"), QwertyKeyboard.functionForColumn(0))
        assertEquals(key("空格"), QwertyKeyboard.functionForColumn(2))
        assertEquals(key("删除"), QwertyKeyboard.functionForColumn(3))
        assertEquals(key("删除"), QwertyKeyboard.functionForColumn(5))
        assertEquals(key("清空"), QwertyKeyboard.functionForColumn(6))

        // ← / →：行内移动；行首 / 行尾返回 null
        assertEquals(null, QwertyKeyboard.leftTarget(key("Q")))
        assertEquals(key("Q"), QwertyKeyboard.leftTarget(key("W")))
        assertEquals(null, QwertyKeyboard.leftTarget(key("空格")))
        assertEquals(key("空格"), QwertyKeyboard.leftTarget(key("删除")))
        assertEquals(key("删除"), QwertyKeyboard.leftTarget(key("清空")))
        assertEquals(null, QwertyKeyboard.rightTarget(key("P")))
        assertEquals(key("W"), QwertyKeyboard.rightTarget(key("Q")))
        assertEquals(null, QwertyKeyboard.rightTarget(key("M")))
        assertEquals(null, QwertyKeyboard.rightTarget(key("清空")))
        assertEquals(key("清空"), QwertyKeyboard.rightTarget(key("删除")))
    }

    /** QwertyLayout 纯函数保持（阶梯对称居中几何；vc28 浮层键盘按 A mockup 60×32dp 重排，键位关系仍用 QwertyKeyboard）。 */
    @Test
    fun qwertyKeyboardRowsAreCenteredSymmetricStaircase() {
        assertEquals(listOf(10, 9, 7, 3), QwertyLayout.ROW_KEY_COUNTS)
        assertEquals(10, QwertyLayout.MAX_LETTER_KEYS)
        assertEquals(66f, QwertyLayout.KEY_WIDTH_DP)
        assertEquals(5f, QwertyLayout.KEY_GAP_DP)
        assertEquals(46f, QwertyLayout.KEY_HEIGHT_DP)
        assertEquals(705f, QwertyLayout.rowWidthDp(0), 0.01f)
        assertEquals(705f, QwertyLayout.maxRowWidthDp(), 0.01f)
        assertEquals(0f, QwertyLayout.rowLeftInsetDp(0), 0.01f)
        assertEquals(35.5f, QwertyLayout.rowLeftInsetDp(1), 0.01f)
        assertEquals(106.5f, QwertyLayout.rowLeftInsetDp(2), 0.01f)
        assertEquals(137.5f, QwertyLayout.rowLeftInsetDp(3), 0.01f)
        for (r in 0..3) {
            assertEquals("第 ${r + 1} 行应在屏幕中心线", 480f, QwertyLayout.rowCenterOnScreenDp(r), 0.01f)
        }
        assertEquals(66f, QwertyLayout.keyWidthDp(QwertyKeyboard.rows[0][0], 0), 0.01f)
        assertEquals(210f, QwertyLayout.keyWidthDp(QwertyKeyboard.functionKeys[0], 3), 0.01f)
    }

    @Test
    fun searchInputBufferEditsLikeKeyboard() {
        val input = SearchInput()
        assertTrue(input.isEmpty)
        assertTrue(input.isBlank)

        input.appendLetter('h')
        input.appendLetter('s')
        input.appendLetter('r')
        assertEquals("HSR", input.value)

        input.delete()
        assertEquals("HS", input.value)

        // 空格：非空且末尾不是空格才追加
        input.appendSpace()
        input.appendSpace()
        assertEquals("HS ", input.value)
        input.appendLetter('a')
        assertEquals("HS A", input.value)

        // 非字母忽略
        input.appendLetter('1')
        input.appendLetter(' ')
        assertEquals("HS A", input.value)

        // 清空
        input.clear()
        assertTrue(input.isEmpty)
        input.appendSpace()
        assertEquals("", input.value)

        // 热门词（含非 ASCII）直接 set；之后按字母键先清空再输入
        input.set(" 酸梅汤 ")
        assertEquals("酸梅汤", input.value)
        input.appendLetter('x')
        assertEquals("X", input.value)

        // 删除到底 / 清空空串不报错
        input.delete()
        input.delete()
        input.clear()
        input.clear()
        assertEquals("", input.value)
    }

    // ------------------------------------------------------------ 高亮 / 精确命中 / 候选 / 换词建议（纯函数）

    @Test
    fun searchHighlightMarksMatchedPrefixInDishName() {
        val fish = SearchQueries.search(repo, "hs").first { it.entry.name == "红烧鱼" }
        assertEquals(listOf(HighlightRange(0, 2)), SearchQueries.highlightRanges("hs", fish))
        assertEquals(listOf(HighlightRange(0, 2)), SearchQueries.highlightRanges("HS", fish))
        val huipai = SearchQueries.search(repo, "hsr").first { it.entry.name == "徽派红烧肉" }
        assertEquals(listOf(HighlightRange(2, 5)), SearchQueries.highlightRanges("hsr", huipai))
        val tomatoEgg = SearchQueries.search(repo, "scjd").first { it.entry.name == "西红柿炒鸡蛋" }
        assertEquals(listOf(HighlightRange(2, 6)), SearchQueries.highlightRanges("scjd", tomatoEgg))
        val hongshaoFish = SearchQueries.search(repo, "hongshao").first { it.entry.name == "红烧鱼" }
        assertEquals(listOf(HighlightRange(0, 2)), SearchQueries.highlightRanges("hongshao", hongshaoFish))
        assertEquals(listOf(HighlightRange(0, 1)), SearchQueries.highlightRanges("hong", hongshaoFish))
        val jianyi = SearchQueries.search(repo, "hongshaorou").first { it.entry.name == "简易红烧肉" }
        assertEquals(listOf(HighlightRange(2, 5)), SearchQueries.highlightRanges("hongshaorou", jianyi))
        val chinese = SearchQueries.search(repo, "红烧").first { it.entry.name == "红烧鱼" }
        assertEquals(listOf(HighlightRange(0, 2)), SearchQueries.highlightRanges("红烧", chinese))
        val mala = SearchQueries.search(repo, "mala").first { it.entry.name == "麻辣香锅" }
        assertEquals(listOf(HighlightRange(0, 2)), SearchQueries.highlightRanges("mala", mala))
        val mojito = SearchQueries.search(repo, "mojito").first { it.entry.name == "Mojito莫吉托" }
        assertEquals(listOf(HighlightRange(0, 6)), SearchQueries.highlightRanges("mojito", mojito))
        val multi = SearchQueries.search(repo, "hong shao rou").first { it.entry.name == "徽派红烧肉" }
        assertEquals(listOf(HighlightRange(2, 5)), SearchQueries.highlightRanges("hong shao rou", multi))
        val ingredientOnly = SearchQueries.search(repo, "鸡蛋").first {
            MatchField.INGREDIENT in it.matchedOn && MatchField.NAME !in it.matchedOn && it.entry.name == "炒滑蛋"
        }
        assertTrue("原料命中不应高亮菜名", SearchQueries.highlightRanges("鸡蛋", ingredientOnly).isEmpty())
        assertTrue(SearchQueries.highlightRanges("", fish).isEmpty())
        assertTrue(SearchQueries.highlightRanges("   ", fish).isEmpty())
    }

    @Test
    fun searchInputHighlightCoversMatchedTokens() {
        assertEquals(listOf(HighlightRange(0, 2)), SearchQueries.inputHighlightRanges("hs", hasHits = true))
        assertEquals(
            listOf(HighlightRange(0, 4), HighlightRange(5, 9)),
            SearchQueries.inputHighlightRanges("hong shao", hasHits = true),
        )
        assertTrue("无命中时输入不高亮", SearchQueries.inputHighlightRanges("hs", hasHits = false).isEmpty())
        assertTrue("空白输入不高亮", SearchQueries.inputHighlightRanges("   ", hasHits = true).isEmpty())
        assertEquals(
            "tokenRanges 跳过空白并给出原串下标",
            listOf(HighlightRange(2, 4), HighlightRange(5, 6)),
            SearchQueries.tokenRanges("  红烧 肉 "),
        )
    }

    /**
     * vc26/vc28 精确 / 唯一命中判定：全名精确（归一化菜名 == query）、唯一菜名命中（全拼 / 首字母）、
     * 多命中不弹、空输入 null、仅原料命中不弹；evaluate 保留模糊结果列表。
     */
    @Test
    fun exactRecipeMatchDetectsFullNameOrUniqueNameHit() {
        val fishHits = SearchQueries.search(repo, "红烧鱼")
        assertTrue(fishHits.size > 1)
        assertEquals("红烧鱼", SearchQueries.exactRecipeMatch("红烧鱼", fishHits)?.entry?.name)
        assertEquals("红烧鱼", SearchQueries.exactRecipeMatch("  红烧鱼 ", fishHits)?.entry?.name)
        val potatoHits = SearchQueries.search(repo, "拔丝土豆")
        assertEquals("拔丝土豆", SearchQueries.exactRecipeMatch("拔丝土豆", potatoHits)?.entry?.name)
        val mojitoHits = SearchQueries.search(repo, "Mojito莫吉托")
        assertEquals("Mojito莫吉托", SearchQueries.exactRecipeMatch("mojito莫吉托", mojitoHits)?.entry?.name)

        val fullPinyinHits = SearchQueries.search(repo, "basitudou")
        assertEquals(1, fullPinyinHits.size)
        assertEquals("拔丝土豆", SearchQueries.exactRecipeMatch("basitudou", fullPinyinHits)?.entry?.name)
        val initialsHits = SearchQueries.search(repo, "bstd")
        assertEquals(1, initialsHits.size)
        assertEquals("拔丝土豆", SearchQueries.exactRecipeMatch("bstd", initialsHits)?.entry?.name)

        // 多命中不弹大图卡（红烧 11 道 / 鸡蛋 79 道 / hongshao 11 道；短查询 x 同样不弹）
        val hongshaoHits = SearchQueries.search(repo, "红烧")
        assertTrue(hongshaoHits.size > 1)
        assertNull("多命中不弹大图卡", SearchQueries.exactRecipeMatch("红烧", hongshaoHits))
        val eggHits = SearchQueries.search(repo, "鸡蛋")
        assertTrue(eggHits.size > 1)
        assertNull(SearchQueries.exactRecipeMatch("鸡蛋", eggHits))
        val xHits = SearchQueries.search(repo, "x")
        assertNull("短查询 x 保持列表不升格", SearchQueries.exactRecipeMatch("x", xHits))

        // 空输入 / 空白 / 空结果 → null
        assertNull(SearchQueries.exactRecipeMatch("", hongshaoHits))
        assertNull(SearchQueries.exactRecipeMatch("   ", hongshaoHits))
        assertNull(SearchQueries.exactRecipeMatch("红烧", emptyList()))

        // 唯一命中但非菜名匹配（仅原料命中）不弹；同一命中带菜名匹配才弹
        val realHit = fishHits.first()
        val ingredientOnly = realHit.copy(matchedOn = setOf(MatchField.INGREDIENT))
        assertNull("仅原料命中（唯一）不弹大图卡", SearchQueries.exactRecipeMatch("某原料词", listOf(ingredientOnly)))
        val nameMatch = realHit.copy(matchedOn = setOf(MatchField.NAME))
        assertEquals(realHit.entry.name, SearchQueries.exactRecipeMatch("某菜名词", listOf(nameMatch))?.entry?.name)

        // evaluate()：exact + 原样保留模糊结果列表
        val outcome = SearchQueries.evaluate(repo, "红烧鱼")
        assertEquals("红烧鱼", outcome.exact?.entry?.name)
        assertEquals(fishHits.map { it.entry.uid }, outcome.hits.map { it.entry.uid })
        assertTrue("大图卡出现时模糊结果列表仍完整（≥2 条）", outcome.hits.size > 1)
        val multiOutcome = SearchQueries.evaluate("红烧", hongshaoHits)
        assertNull(multiOutcome.exact)
        assertEquals(hongshaoHits, multiOutcome.hits)
        val emptyOutcome = SearchQueries.evaluate("   ", emptyList())
        assertNull(emptyOutcome.exact)
        assertTrue(emptyOutcome.hits.isEmpty())
    }

    /** vc28 候选行纯函数：最多 5 条、前缀差值高亮（中文 / 首字母 / 全拼）、去重、空输入 / 无命中为空。 */
    @Test
    fun candidatesGivePrefixHighlightedSuggestionsUpToFive() {
        val hongshaoHits = SearchQueries.search(repo, "红烧")
        val cands = SearchQueries.candidates("红烧", hongshaoHits)
        assertEquals(5, cands.size)
        assertEquals(hongshaoHits.first().entry.name, cands.first().word)
        assertEquals(HighlightRange(0, 2), cands.first().highlight)
        val fishCand = cands.firstOrNull { it.word == "红烧鱼" } ?: error("候选应含 红烧鱼")
        assertEquals("红烧鱼 前缀「红烧」高亮", HighlightRange(0, 2), fishCand.highlight)
        assertEquals("候选去重", cands.size, cands.map { it.word }.toSet().size)
        assertTrue("候选都来自命中菜名", cands.all { c -> hongshaoHits.any { it.entry.name == c.word } })

        // 首字母命中 → 差值高亮区间（hs → 红烧鱼 的「红烧」）
        val hsHits = SearchQueries.search(repo, "hs")
        val hsCands = SearchQueries.candidates("hs", hsHits)
        val hsFish = hsCands.firstOrNull { it.word == "红烧鱼" } ?: error("hs 候选应含 红烧鱼")
        assertEquals(HighlightRange(0, 2), hsFish.highlight)

        // limit 生效；空输入 / 空白 / 无命中 → 空
        assertEquals(3, SearchQueries.candidates("红烧", hongshaoHits, limit = 3).size)
        assertTrue(SearchQueries.candidates("", hongshaoHits).isEmpty())
        assertTrue(SearchQueries.candidates("   ", hongshaoHits).isEmpty())
        assertTrue(SearchQueries.candidates("红烧", emptyList()).isEmpty())
    }

    /** vc28 无结果换词建议纯函数：同首字热词排前、排除与 query 相同的词、去重、英文回退热词、空热词为空。 */
    @Test
    fun noResultSuggestionsPreferRelatedHotWords() {
        val hot = repo.hotKeywords().map { it.keyword }
        assertTrue(hot.isNotEmpty())
        val related = SearchQueries.noResultSuggestions("红烧xx", hot, limit = 6)
        assertEquals(6, related.size)
        assertTrue("同首字热词排前（含「红」）", related.first().contains("红"))
        assertEquals("建议去重", related.size, related.distinct().size)
        assertTrue("建议都来自热词", related.all { it in hot })

        val same = SearchQueries.noResultSuggestions(hot.first(), hot, limit = 6)
        assertFalse("排除与 query 相同的词", same.contains(hot.first()))

        val fallback = SearchQueries.noResultSuggestions("zzzz", hot, limit = 4)
        assertEquals(4, fallback.size)
        assertTrue(SearchQueries.noResultSuggestions("x", emptyList()).isEmpty())
    }

    // ------------------------------------------------------------ 提示条 / BACK 策略（纯函数 + 活动侧）

    @Test
    fun searchHintPolicyCoversVc28States() {
        assertEquals(SearchFocusTarget.KEYBOARD, SearchHintPolicy.targetOf(isInput = false, inKeyboard = true))
        assertEquals(SearchFocusTarget.CANDIDATE, SearchHintPolicy.targetOf(inCandidate = true, inKeyboard = true))
        assertEquals(SearchFocusTarget.BIG_CARD, SearchHintPolicy.targetOf(inBigCard = true))
        assertEquals(SearchFocusTarget.RESULT, SearchHintPolicy.targetOf(inResult = true))
        assertEquals(SearchFocusTarget.HOT, SearchHintPolicy.targetOf(inHot = true))
        assertEquals(SearchFocusTarget.LANDING, SearchHintPolicy.targetOf(inLanding = true))
        assertEquals(SearchFocusTarget.SUGGESTION, SearchHintPolicy.targetOf(inSuggestion = true))
        assertEquals(SearchFocusTarget.INPUT, SearchHintPolicy.targetOf(isInput = true))
        assertEquals(SearchFocusTarget.NAV, SearchHintPolicy.targetOf(inNav = true))
        assertEquals(SearchFocusTarget.NO_RESULT, SearchHintPolicy.targetOf(isInput = true, noResult = true))
        assertEquals(SearchFocusTarget.NONE, SearchHintPolicy.targetOf())

        assertEquals("方向键 停留切换 · ↓ 进入输入框 · BACK 返回", SearchHintPolicy.hintLine(SearchFocusTarget.NAV))
        assertEquals("OK 输入 · ↓ 内容 · BACK 返回", SearchHintPolicy.hintLine(SearchFocusTarget.INPUT))
        assertTrue(SearchHintPolicy.hintLine(SearchFocusTarget.KEYBOARD).contains("上排 ↑ 候选"))
        assertTrue(SearchHintPolicy.hintLine(SearchFocusTarget.KEYBOARD).contains("底行 ↓ 收起"))
        // vc32（G-10 ①）：键盘态无候选行（空输入 / 无结果）不写「上排 ↑ 候选」，固定显示「底行 ↓ 收起」
        val keyboardNoCand = SearchHintPolicy.hintLine(SearchFocusTarget.KEYBOARD, hasCandidates = false)
        assertFalse("无候选行不写「上排 ↑ 候选」", keyboardNoCand.contains("上排 ↑ 候选"))
        assertTrue("无候选行仍固定显示「底行 ↓ 收起」", keyboardNoCand.contains("底行 ↓ 收起"))
        // vc32（G-10 ②）：候选行聚焦时补「←→ 切换」与「BACK 收起」
        val candidateLine = SearchHintPolicy.hintLine(SearchFocusTarget.CANDIDATE)
        assertTrue(candidateLine.contains("←→ 切换"))
        assertTrue(candidateLine.contains("BACK 收起"))
        assertTrue(SearchHintPolicy.hintLine(SearchFocusTarget.CANDIDATE).startsWith("OK 采用"))
        assertTrue(SearchHintPolicy.hintLine(SearchFocusTarget.LANDING).startsWith("OK 打开"))
        assertTrue(SearchHintPolicy.hintLine(SearchFocusTarget.HOT).startsWith("OK 搜索"))
        assertTrue(SearchHintPolicy.hintLine(SearchFocusTarget.BIG_CARD).startsWith("OK 看做法"))
        assertTrue(SearchHintPolicy.hintLine(SearchFocusTarget.RESULT).startsWith("OK 打开"))
        assertTrue(SearchHintPolicy.hintLine(SearchFocusTarget.SUGGESTION).startsWith("OK 换词"))
        assertTrue(SearchHintPolicy.hintLine(SearchFocusTarget.NO_RESULT).startsWith("无匹配"))
        val lines = SearchFocusTarget.values().map { SearchHintPolicy.hintLine(it) }
        assertEquals("每个焦点落点一套互不相同的文案", lines.size, lines.distinct().size)
        assertEquals("", SearchHintPolicy.RIGHT_TEXT)

        val search = searchSource()
        assertTrue(
            "提示条文案走 SearchHintPolicy",
            search.contains("hintBar.setHints(SearchHintPolicy.hints(target, hasCandidates), SearchHintPolicy.RIGHT_TEXT)"),
        )
        assertTrue("vc32 G-10：候选行是否存在按实际可见候选行判定", search.contains("private fun candidatesAvailable()"))
        assertTrue("vc32 G-10：提示条刷新带 hasCandidates", search.contains("val hasCandidates = candidatesAvailable()"))
        assertTrue("监听全局焦点变化", search.contains("addOnGlobalFocusChangeListener"))
        assertTrue("焦点变化刷新提示条", search.contains("updateHintBar(newFocus)"))
        assertTrue("按焦点落点判定文案", search.contains("focusTargetOf("))
        assertTrue("活动侧传 noResult（有输入 0 命中）", search.contains("noResult = input.value.isNotBlank() && currentHits.isEmpty()"))
        assertTrue("结果行带区域标记", search.contains("tag = TAG_RESULT"))
        assertTrue("大图卡带区域标记", search.contains("tag = TAG_BIG_CARD"))
        assertTrue("热词带区域标记", search.contains("TAG_HOT"))
        assertTrue("顶栏焦点也进提示条分支", search.contains("inNav = topNav?.let { bar -> isInside(view, bar) } ?: false"))
        assertFalse("旧通用提示条已移除", search.contains("\"方向键\" to \"键盘 / 结果之间移动\""))
    }

    /** vc28 BACK 逐级：浮层 → 收浮层；输入条 / 内容 → 顶栏搜索 tab；顶栏 / 其它 → 退出搜索页。 */
    @Test
    fun searchBackPolicyIsStepwise() {
        assertEquals(SearchFocusZone.OVERLAY, SearchBackPolicy.zoneFor(hasFocus = true, inOverlay = true))
        assertEquals(SearchBackAction.CLOSE_OVERLAY, SearchBackPolicy.onBack(SearchFocusZone.OVERLAY))
        assertEquals(SearchFocusZone.INPUT, SearchBackPolicy.zoneFor(hasFocus = true, inOverlay = false, inInput = true))
        assertEquals(SearchBackAction.FOCUS_NAV, SearchBackPolicy.onBack(SearchFocusZone.INPUT))
        assertEquals(SearchFocusZone.CONTENT, SearchBackPolicy.zoneFor(hasFocus = true, inOverlay = false, inContent = true))
        assertEquals(SearchBackAction.FOCUS_NAV, SearchBackPolicy.onBack(SearchFocusZone.CONTENT))
        assertEquals(SearchFocusZone.NAV, SearchBackPolicy.zoneFor(hasFocus = true, inOverlay = false, inNav = true))
        assertEquals(SearchBackAction.EXIT_SEARCH, SearchBackPolicy.onBack(SearchFocusZone.NAV))
        assertEquals(SearchFocusZone.OTHER, SearchBackPolicy.zoneFor(hasFocus = false, inOverlay = true, inInput = true, inContent = true))
        assertEquals(SearchBackAction.EXIT_SEARCH, SearchBackPolicy.onBack(SearchFocusZone.OTHER))

        val search = searchSource()
        assertTrue(search.contains("SearchBackPolicy.zoneFor("))
        assertTrue(search.contains("SearchBackPolicy.onBack(zoneOf(currentFocus))"))
        assertTrue("关浮层走 closeOverlay", search.contains("SearchBackAction.CLOSE_OVERLAY -> closeOverlay(focusContent = false)"))
        assertTrue("回顶栏搜索 tab", search.contains("SearchBackAction.FOCUS_NAV -> focusTopNav()"))
        assertTrue("退出搜索页", search.contains("SearchBackAction.EXIT_SEARCH -> finish()"))
    }

    // ------------------------------------------------------------ 初始焦点 / 导航（vc22 保留 + vc28 三态）

    @Test
    fun searchLoadingStateCentersText() {
        val search = searchSource()
        assertTrue("loadingView 用命名参数 gravity = Gravity.CENTER", search.contains("frameParams(gravity = Gravity.CENTER)"))
        assertFalse("不再把 Gravity.CENTER 误当 width（frameParams(Gravity.CENTER)）", search.contains("frameParams(Gravity.CENTER)"))
        val loadingStart = search.indexOf("loadingView = textView(")
        val loadingEnd = search.indexOf("prefillQuery = intent", loadingStart)
        assertTrue(loadingStart in 0 until loadingEnd)
        val loadingBlock = search.substring(loadingStart, loadingEnd)
        assertTrue("loadingView 文本自身居中", loadingBlock.contains("gravity = Gravity.CENTER"))
        assertTrue("loadingView 用命名参数添加到 root", loadingBlock.contains("frameParams(gravity = Gravity.CENTER)"))
    }

    @Test
    fun searchInitialFocusLandsOnCurrentNavTabThenDownToInputBar() {
        // 纯函数：无论是否预填，进入搜索一律先落顶栏当前「搜索」tab（不自动聚焦键盘字母区）
        assertEquals(SearchInitialFocus.NAV_TAB, SearchHintPolicy.initialFocus(hasPrefill = false, hasHits = false))
        assertEquals(SearchInitialFocus.NAV_TAB, SearchHintPolicy.initialFocus(hasPrefill = false, hasHits = true))
        assertEquals(SearchInitialFocus.NAV_TAB, SearchHintPolicy.initialFocus(hasPrefill = true, hasHits = false))
        assertEquals(SearchInitialFocus.NAV_TAB, SearchHintPolicy.initialFocus(hasPrefill = true, hasHits = true))

        val search = searchSource()
        assertTrue("默认焦点走 SearchHintPolicy.initialFocus", search.contains("SearchHintPolicy.initialFocus("))
        assertTrue("顶栏自动聚焦当前 tab（autoFocusCurrentTab = true）", search.contains("autoFocusCurrentTab = true"))
        assertTrue(
            "默认焦点落顶栏「搜索」tab",
            search.contains("SearchInitialFocus.NAV_TAB ->") && search.contains("topNav?.focusTab(TopNavTab.SEARCH)"),
        )
        assertTrue("挂载后显式套用默认焦点", search.contains("root.post { applyInitialFocus(initialFocus) }"))
        assertFalse("不得再用 currentFocus == null 守卫挡住默认焦点", search.contains("if (currentFocus == null) firstKeyView?.requestFocus()"))

        // applyInitialFocus：NAV_TAB 分支先 focusTab；顶栏缺失兜底细输入条（在键盘之前；不直接 firstKeyView）
        val applyStart = search.indexOf("private fun applyInitialFocus(")
        val applyEnd = search.indexOf("// ---------------------------------------------------------------- 布局骨架")
        assertTrue(applyStart in 0 until applyEnd)
        val applyBlock = search.substring(applyStart, applyEnd)
        val navIdx = applyBlock.indexOf("SearchInitialFocus.NAV_TAB ->")
        val keyIdx = applyBlock.indexOf("SearchInitialFocus.KEYBOARD ->")
        assertTrue(navIdx >= 0 && keyIdx > navIdx)
        val navBranch = applyBlock.substring(navIdx, keyIdx)
        assertTrue("NAV_TAB：顶栏 focusTab 优先", navBranch.contains("topNav?.focusTab(TopNavTab.SEARCH)"))
        assertTrue(
            "NAV_TAB 兜底输入条在键盘之前",
            navBranch.indexOf("inputBar.requestFocus()") in 0 until navBranch.indexOf("focusKeyboardFirst()"),
        )
        assertFalse("NAV_TAB 分支不直接给键盘字母区", navBranch.contains("firstKeyView"))

        // 顶栏 ↓ → 细输入条；输入条 OK 开浮层；输入条 ↓（浮层关）→ 内容首项；↑ / ← → 顶栏
        assertTrue("顶栏 tab / 齿轮 ↓ 落到细输入条", search.contains("nextFocusDownId = inputBar.id"))
        val inputStart = search.indexOf("inputBar = LinearLayout(this).apply {")
        val inputEnd = search.indexOf("inputBar.installFocusScale(INPUT_FOCUS_SCALE)")
        assertTrue(inputStart in 0 until inputEnd)
        val inputBlock = search.substring(inputStart, inputEnd)
        assertTrue("输入条 OK 打开输入浮层", inputBlock.contains("if (overlayOpen) focusFirstOverlayTarget() else openOverlay()"))
        assertTrue("输入条 ↓ 落内容 / 浮层首项", inputBlock.contains("KeyEvent.KEYCODE_DPAD_DOWN ->") &&
            inputBlock.contains("if (overlayOpen) focusFirstOverlayTarget() else focusContentFirst()"))
        assertTrue("输入条 ↑ / ← 回顶栏搜索 tab", inputBlock.contains("KeyEvent.KEYCODE_DPAD_UP ->") && inputBlock.contains("focusTopNav()"))
        assertTrue("输入条不放大", search.contains("const val INPUT_FOCUS_SCALE = 1f") && search.contains("inputBar.installFocusScale(INPUT_FOCUS_SCALE)"))

        // 建议（热词）点击后落第一条结果 / 细输入条，不聚焦键盘字母区
        val kwStart = search.indexOf("private fun applyKeyword(")
        val kwEnd = search.indexOf("private fun openDetail(")
        assertTrue(kwStart in 0 until kwEnd)
        val kwBlock = search.substring(kwStart, kwEnd)
        assertTrue(
            "建议点击后落第一条结果 / 输入条",
            kwBlock.contains("firstFocusableIn(resultsColumn)") && kwBlock.contains("focusInputBar()"),
        )
        assertFalse("建议点击兜底不聚焦键盘字母区", kwBlock.contains("focusKeyboard"))
    }

    @Test
    fun searchPageAttachesTopNavBarAndKeepsFocusChain() {
        val search = searchSource()
        assertTrue("接入 TopNavBar：attachTopNav", search.contains("attachTopNav("))
        assertTrue("当前 tab = 搜索", search.contains("currentTab = TopNavTab.SEARCH"))
        assertTrue("vc22：顶栏自动聚焦当前 tab", search.contains("autoFocusCurrentTab = true"))
        assertTrue("搜索 = 当前页（不跳转）", search.contains("TopNavTab.SEARCH -> Unit"))
        assertTrue(
            "其余 tab 停留 / OK 切页（走 openNavTab 防堆栈）",
            search.contains("TopNavTab.CATALOG -> openNavTab(CatalogActivity.intent(this, null))") &&
                search.contains("TopNavTab.FAVORITES -> openNavTab(CollectionActivity.intent(this, CollectionActivity.MODE_FAVORITES))") &&
                search.contains("TopNavTab.RECENT -> openNavTab(CollectionActivity.intent(this, CollectionActivity.MODE_RECENT))"),
        )
        assertTrue(
            "回首页带 EXTRA_FOCUS_NAV_TAB=true",
            search.contains("TopNavTab.RECOMMEND -> openNavTab(") &&
                search.contains("Intent(this, MainActivity::class.java).putExtra(MainActivity.EXTRA_FOCUS_NAV_TAB, true)"),
        )
        assertTrue("齿轮设置进 SettingsActivity", search.contains("onSettings = { startActivity(Intent(this, SettingsActivity::class.java)) }"))
        assertFalse("顶栏已去掉离线状态 setOfflineCount", search.contains("setOfflineCount("))
        assertTrue("时间 · 问候走 HomeContent.clockLine", search.contains("HomeContent.clockLine("))
        assertTrue("内容从顶栏下方 CONTENT_TOP_DP 起", search.contains("TopNavBar.CONTENT_TOP_DP") && search.contains("top = contentTopInsetDp()"))
        assertTrue("顶栏缺失时回退 SAFE_TOP_DP", search.contains("TopNavBar.CONTENT_TOP_DP else TvActivity.SAFE_TOP_DP"))
        assertTrue("左右边距与顶栏对齐 SIDE_INSET_DP", search.contains("left = TopNavBar.SIDE_INSET_DP"))
        assertTrue("提示条内边距与顶栏对齐", search.contains("hintBar.setContentInset(TopNavBar.SIDE_INSET_DP, TopNavBar.SIDE_INSET_DP)"))
        assertTrue("返回 / 输入条 ↑ 回顶栏搜索 tab", search.contains("focusTopNav()") && search.contains("topNav?.focusTab(TopNavTab.SEARCH)"))
    }

    @Test
    fun searchNavTabSwitchClearsStackAndFinishes() {
        val search = searchSource()
        val start = search.indexOf("private fun onNavTabSelected(")
        val end = search.indexOf("private fun refreshNavClock()")
        assertTrue(start in 0 until end)
        val block = search.substring(start, end)
        assertTrue("SEARCH = 当前页不跳转", block.contains("TopNavTab.SEARCH -> Unit"))
        assertTrue(
            "推荐走 openNavTab + EXTRA_FOCUS_NAV_TAB",
            block.contains("TopNavTab.RECOMMEND -> openNavTab(") &&
                block.contains("Intent(this, MainActivity::class.java).putExtra(MainActivity.EXTRA_FOCUS_NAV_TAB, true)"),
        )
        assertTrue("分类走 openNavTab", block.contains("TopNavTab.CATALOG -> openNavTab(CatalogActivity.intent(this, null))"))
        assertTrue("收藏走 openNavTab", block.contains("TopNavTab.FAVORITES -> openNavTab(CollectionActivity.intent(this, CollectionActivity.MODE_FAVORITES))"))
        assertTrue("最近走 openNavTab", block.contains("TopNavTab.RECENT -> openNavTab(CollectionActivity.intent(this, CollectionActivity.MODE_RECENT))"))

        val openStart = search.indexOf("private fun openNavTab(")
        assertTrue(openStart in 0 until end)
        val openBlock = search.substring(openStart, end)
        assertTrue(
            "CLEAR_TOP | SINGLE_TOP 防堆栈",
            openBlock.contains("intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)"),
        )
        assertTrue("startActivity(intent)", openBlock.contains("startActivity(intent)"))
        assertTrue("finish() 当前搜索页", openBlock.contains("finish()"))
    }

    // ------------------------------------------------------------ 落地态 / 结果态 / 输入浮层（源码级护栏）

    @Test
    fun searchLandingStateHasCategoriesHotWordsAndRecent() {
        val search = searchSource()
        assertTrue("落地态构建 buildLanding", search.contains("private fun buildLanding()"))
        assertTrue("细输入条占位「按 OK 输入菜名或拼音首字母」", search.contains("private const val PLACEHOLDER_INPUT = \"按 OK 输入菜名或拼音首字母\""))
        assertTrue("细输入条高 30 设计 dp", search.contains("height = dp(INPUT_BAR_HEIGHT_DP)") && search.contains("const val INPUT_BAR_HEIGHT_DP = 30f"))
        assertTrue("细输入条圆角 2 设计 dp", search.contains("const val INPUT_CORNER_DP = 2f"))
        assertTrue("输入条纸白 paper_card + 1px rule_main", search.contains("color(R.color.paper_card)") && search.contains("color(R.color.rule_main)"))
        assertTrue(
            "vc42：输入条聚焦走 FocusVisual.inputBarStates（轻暖 1dp 描边，不与菜品卡 3px 焦点环混淆）",
            search.contains("FocusVisual.inputBarStates(") && search.contains("radiusDesign = INPUT_CORNER_DP"),
        )

        // 三段章节头：壹 分类 / 贰 热门搜索 / 叁 最近在看
        for (token in listOf("sectionHead(\"壹\", \"分类\"", "sectionHead(\"贰\", \"热门搜索\"", "sectionHead(\"叁\", \"最近在看\"")) {
            assertTrue("落地态章节头 $token", search.contains(token))
        }
        assertTrue("分类磁贴走 repo.categories()", search.contains("val categories = repo.categories()"))
        for (cat in listOf("sucai", "huncai", "shuichan", "zaocan", "zhushi", "banjiayou", "tangzhou", "yinliao", "jiangliao", "tianpin")) {
            assertTrue("分类水彩图标 ic_cat_$cat", search.contains("R.drawable.ic_cat_$cat"))
        }
        // vc29：磁贴名称允许两行折行（「酱料和其它材料」不再被省略号截断），磁贴高 90 容纳图标 38 + 两行名称 32 + 件数 13 + padding；
        // vc31（P-002）：名称块与件数块之间再加 TILE_COUNT_TOP_DP = 2 设计 dp 间距，总预算仍 90。
        fun numConst(name: String): Float =
            Regex("const val $name = ([0-9.]+)f").find(search)?.groupValues?.get(1)?.toFloatOrNull()
                ?: error("缺少常量 $name")
        val tileHeight = numConst("TILE_HEIGHT_DP")
        val iconH = numConst("TILE_ICON_DP")
        val nameH = numConst("TILE_NAME_HEIGHT_DP")
        val nameTop = numConst("TILE_NAME_TOP_DP")
        val countTop = numConst("TILE_COUNT_TOP_DP")
        val countH = numConst("TILE_COUNT_HEIGHT_DP")
        val padTop = numConst("TILE_PAD_TOP_DP")
        val padBottom = numConst("TILE_PAD_BOTTOM_DP")
        val nameSp = numConst("TILE_NAME_SP")
        val countSp = numConst("TILE_COUNT_SP")
        assertEquals("图标 28 设计 dp（vc32 G-02：磁贴回到 78）", 28f, iconH)
        assertTrue(
            "磁贴高 $tileHeight ≥ 各块合计 ${padTop + iconH + nameTop + nameH + countTop + countH + padBottom}",
            tileHeight >= padTop + iconH + nameTop + nameH + countTop + countH + padBottom,
        )
        assertTrue("名称与件数间距 $countTop 设计 dp ≥ 2（4px @2px/设计dp）", countTop >= 2f)
        assertTrue("件数行高 $countH 设计 dp（主盒 26px ≥ 20px，不再被裁）", countH >= 10f)
        assertTrue("件数字号 $countSp 设计 sp（主盒 20px 字形）", countSp >= 10f)
        assertEquals("名称字号 12 设计 sp（两行折行后仍 ≥ 12sp 下限）", 12f, nameSp)
        assertTrue(
            "名称两行定高 32（2 行 × ~15 设计 dp 可容纳）",
            nameH >= 30f,
        )
        // 截断根因：10 列磁贴内宽 = (880 − 9×8)/10 − 2×2 = 76.8 设计 dp；最长分类名「酱料和其它材料」7 字 × 12 = 84 > 76.8 → 必须两行
        val innerWidth = (880f - 9f * 8f) / 10f - 2f * 2f
        val longestCategory = repo.categories().maxByOrNull { it.nameZh.length }?.nameZh ?: error("无分类数据")
        assertEquals("酱料和其它材料", longestCategory)
        assertTrue(
            "最长分类名 ${longestCategory.length} 字（${longestCategory.length * nameSp}dp）超出磁贴内宽 ${innerWidth}dp → 需两行",
            longestCategory.length * nameSp > innerWidth,
        )
        // 源码：磁贴名称 maxLines = 2 且不再 ellipsize；件数仍单行；vc30 起名称走 searchTileLabel 手动折行
        val tileNameStart = search.indexOf("textView(searchTileLabel(cat.nameZh), TILE_NAME_SP")
        val tileCountStart = search.indexOf("textView(\"${'$'}{cat.count} 道\"", tileNameStart)
        assertTrue(tileNameStart in 0 until tileCountStart)
        val tileNameBlock = search.substring(tileNameStart, tileCountStart)
        assertTrue("磁贴名称允许两行", tileNameBlock.contains("maxLines = 2"))
        assertFalse("磁贴名称不再 ellipsize 截断", tileNameBlock.contains("ellipsize"))
        assertTrue("磁贴名称行距压缩以容纳两行", tileNameBlock.contains("setLineSpacing(0f, TILE_NAME_LINE_SPACING)"))
        assertTrue("磁贴名称 serifSemiBold 居中", tileNameBlock.contains("Fonts.serifSemiBold(this@SearchActivity)") && tileNameBlock.contains("gravity = Gravity.CENTER"))
        assertTrue(
            "名称 / 件数用固定行高（不靠 wrap_content 撑出磁贴）；件数行带 TILE_COUNT_TOP_DP 间距",
            search.contains("linearParams(height = dp(TILE_NAME_HEIGHT_DP), top = TILE_NAME_TOP_DP)") &&
                search.contains("linearParams(height = dp(TILE_COUNT_HEIGHT_DP), top = TILE_COUNT_TOP_DP)"),
        )
        assertTrue(
            "磁贴 padding 走 TILE_PAD_*",
            search.contains("setDesignPadding(TILE_PAD_H_DP, TILE_PAD_TOP_DP, TILE_PAD_H_DP, TILE_PAD_BOTTOM_DP)"),
        )
        assertTrue(
            "磁贴行高走 dp(TILE_HEIGHT_DP)",
            search.contains("LinearLayout.LayoutParams(0, dp(TILE_HEIGHT_DP), 1f)"),
        )
        assertTrue("选分类进对应分类页", search.contains("CatalogActivity.intent(this@SearchActivity, cat.key)"))
        // vc32（G-02）：栏头「10 个热词」= 实际渲染 / 可聚焦 chip 数（单行 10 个，数据里确有 ≥10 个热词）
        val hotKeywords = repo.hotKeywords().map { it.keyword }.filter { it.isNotBlank() }.distinct()
        assertTrue("仓库热词至少 10 个（单行 10 个热词）", hotKeywords.size >= 10)
        assertEquals("栏头数字 == 可聚焦 chip 数（单行 10）", 10, minOf(hotKeywords.size, 10))
        assertTrue(
            "热词常量 10×1=10（vc32 G-02 单行）",
            search.contains("const val HOT_PER_ROW = 10") &&
                search.contains("const val HOT_ROWS = 1") &&
                search.contains("const val HOT_KEYWORD_COUNT = HOT_PER_ROW * HOT_ROWS"),
        )
        assertTrue("热词列表统一 take(HOT_KEYWORD_COUNT)", search.contains(".take(HOT_KEYWORD_COUNT)"))
        assertTrue("栏头计数取实际渲染列表 hotWords.size", search.contains("sectionHead(\"贰\", \"热门搜索\", \"大家都在找 · 点一下直接搜\", \"\${hotWords.size} 个热词\")"))
        assertTrue("栏头与渲染列表同源（buildHotRows(hotWords)），无二次截断", search.contains("buildHotRows(hotWords)") && !search.contains("hotWords.take("))
        assertTrue("热词按 HOT_PER_ROW 分块渲染（单行 10 个）", search.contains("words.chunked(HOT_PER_ROW)") && search.contains("const val HOT_ROW_GAP_DP = 6f"))
        assertTrue("每个热词 chip 都进 landingChips 可聚焦", search.contains("chips += chip") && search.contains("landingChips = chips"))
        assertTrue(
            "热词焦点导航（行内左右 / 上下跨行覆盖全部 10 个）",
            search.contains("chip.nextFocusRightId = if (index < rowEnd) landingChips[index + 1].id else chip.id") &&
                search.contains("chip.nextFocusUpId = if (index >= HOT_PER_ROW)") &&
                search.contains("chip.nextFocusDownId = if (index + HOT_PER_ROW < landingChips.size)"),
        )
        assertTrue("热词 chip 高 27 / 圆角 3", search.contains("const val HOT_CHIP_HEIGHT_DP = 27f") && search.contains("const val HOT_CHIP_CORNER_DP = 3f"))
        assertTrue("最近在看读 store.recents()", search.contains("store.recents().firstOrNull()?.let { repo.recipeByUid(it.uid) }"))
        assertTrue("最近在看大卡 buildRecentCard", search.contains("private fun buildRecentCard(") && search.contains("RECENT_CARD_HEIGHT_DP"))
        assertTrue("无最近观看时空态提示", search.contains("还没有最近在看 · 去分类里挑一道试试"))
        assertTrue("卡内宋体菜名/序号走 Fonts", search.contains("Fonts.serifBold(this@SearchActivity)") && search.contains("Fonts.serifSemiBold(this@SearchActivity)"))
        assertTrue("最近大卡封面 280×157.5", search.contains("const val RECENT_COVER_WIDTH_DP = 280f") && search.contains("const val RECENT_COVER_HEIGHT_DP = 157.5f"))
        assertTrue("最近大卡整卡可点进详情（无独立看做法/收藏按钮）", search.contains("setOnClickListener { openDetail(recipe) }"))
        assertTrue("最近大卡封面 full 真图", search.contains("full = true"))
    }

    @Test
    fun searchResultStateRowsAndExactBigCardFollowVc28A() {
        val search = searchSource()
        // 结果行（A：56dp 高、12/6 内边距、70×40 缩略图、宋体 600 菜名 + 前缀朱砂高亮、标签、cardSubtitle、›）
        assertTrue(search.contains("const val RESULT_ROW_HEIGHT_DP = 56f"))
        assertTrue(search.contains("const val RESULT_ROW_PAD_H_DP = 12f"))
        assertTrue(search.contains("const val RESULT_ROW_PAD_V_DP = 6f"))
        assertTrue(search.contains("const val RESULT_COVER_WIDTH_DP = 70f"))
        assertTrue(search.contains("const val RESULT_COVER_HEIGHT_DP = 40f"))
        assertTrue(search.contains("const val TAG_HEIGHT_DP = 14f"))
        assertTrue(search.contains("const val TAG_CORNER_DP = 1.5f"))
        assertTrue(search.contains("const val TAG_GAP_DP = 5f"))
        val rowStart = search.indexOf("private fun resultRow(")
        val rowEnd = search.indexOf("private fun bindGridNav(")
        assertTrue(rowStart in 0 until rowEnd)
        val rowBody = search.substring(rowStart, rowEnd)
        assertTrue("结果行 12/6 内边距", rowBody.contains("setDesignPadding(RESULT_ROW_PAD_H_DP, RESULT_ROW_PAD_V_DP, RESULT_ROW_PAD_H_DP, RESULT_ROW_PAD_V_DP)"))
        assertTrue("结果行纸卡", rowBody.contains("TvSurfaces.card(this@SearchActivity, TvRadii.ROW_DP)"))
        assertTrue("结果行不放大走 TvRadii.FOCUS_SCALE", rowBody.contains("focusedScale = TvRadii.FOCUS_SCALE"))
        assertTrue("菜名宋体 15sp", rowBody.contains("Fonts.serifSemiBold(this@SearchActivity)") && rowBody.contains("textView(hit.entry.name, 15f, color(R.color.t_1), bold = true)"))
        assertTrue("菜名前缀高亮走 SearchQueries.highlightRanges", rowBody.contains("text = highlightedName(hit, query)"))
        assertEquals("行卡只渲染一个命中标签", 1, Regex("SearchQueries\\.matchLabel\\(").findAll(rowBody).count())
        assertTrue("副信息走 RecipeFilters.cardSubtitle", search.contains("RecipeFilters.cardSubtitle(hit.recipe)") && rowBody.contains("metaLine(hit)"))
        assertTrue("行卡右端 ›", rowBody.contains("textView(\"›\""))

        // 精确命中：复用 evaluate / exactRecipeMatch → 大图卡 + 壹·其他相关 3 列网格
        assertTrue("refreshResults 复用 SearchQueries.evaluate", search.contains("val outcome = SearchQueries.evaluate(query, currentHits)"))
        assertTrue("精确命中分支 buildExactResult", search.contains("outcome.exact != null -> buildExactResult(query, outcome.exact, currentHits)"))
        assertTrue("多命中 / 短查询保持列表 buildFuzzyResults", search.contains("else -> buildFuzzyResults(query, currentHits)"))
        assertTrue("buildExactResult", search.contains("private fun buildExactResult(") && search.contains("private fun bigCard("))
        assertTrue("大图卡 214 高 / 封面 316×178 / 相框内衬 5", search.contains("const val BIG_CARD_HEIGHT_DP = 214f") &&
            search.contains("const val BIG_COVER_WIDTH_DP = 316f") && search.contains("const val BIG_COVER_HEIGHT_DP = 178f") &&
            search.contains("const val BIG_FRAME_PAD_DP = 5f"))
        assertTrue("大图卡菜名 serifBold 50 / 食印 25", search.contains("const val BIG_NAME_SP = 50f") && search.contains("const val BIG_SEAL_DP = 25f"))
        assertTrue("大图卡印章 seal_shi", search.contains("R.drawable.seal_shi"))
        assertTrue("大图卡 kicker 精确命中", search.contains("\"精确命中"))
        assertTrue("大图卡事实条走 DetailContent.facts", search.contains("DetailContent.facts(recipe)"))
        assertTrue("大图卡摘要 2 行截断", search.contains("DetailContent.summary(recipe)") && search.contains("maxLines = 2"))
        assertTrue("大图卡墨底主按钮 看做法", search.contains("primaryLabel(\"看做法\")") && search.contains("color(R.color.btn_primary_bg)"))
        assertTrue("大图卡区域标记", search.contains("tag = TAG_BIG_CARD"))
        assertTrue("精确命中下方「其他相关」章节", search.contains("sectionHead(\"壹\", \"其他相关\"") && search.contains("\"共 \${rest.size} 道\""))
        assertTrue("其他相关 3 列网格", search.contains("const val GRID_COLUMNS = 3") && search.contains("rest.chunked(GRID_COLUMNS)"))
        assertTrue("还有 N 道提示", search.contains("还有 \${rest.size - GRID_COLUMNS * 2} 道 · 按下 ↓ 继续浏览"))
        assertTrue("网格焦点接线 bindGridNav", search.contains("bindGridNav(cards, big)"))

        // vc29（QA-VC28-10）：无结果空态 = 居中整块（seal 48 + serif 标题 + ZCOOL 引文 + 换词建议 chips），不再大片空白
        val noResStart = search.indexOf("private fun buildNoResult(")
        val noResEnd = search.indexOf("private fun resultRow(")
        assertTrue(noResStart in 0 until noResEnd)
        val noResBlock = search.substring(noResStart, noResEnd)
        assertTrue("无结果标题「没有找到「X」」", noResBlock.contains("textView(\"没有找到「\${query.trim()}」\", NO_RESULT_TITLE_SP"))
        assertTrue("无结果空态垂直居中（fillViewport 撑满内容区）", noResBlock.contains("resultsColumn.gravity = Gravity.CENTER_VERTICAL"))
        assertTrue("48 设计 dp 印章 seal_shi", search.contains("const val NO_RESULT_SEAL_DP = 48f") && noResBlock.contains("setImageResource(R.drawable.seal_shi)"))
        assertTrue("印章内缩 2 设计 dp 不贴边", search.contains("const val NO_RESULT_SEAL_INSET_DP = 2f") &&
            noResBlock.contains("setDesignPadding(NO_RESULT_SEAL_INSET_DP, NO_RESULT_SEAL_INSET_DP, NO_RESULT_SEAL_INSET_DP, NO_RESULT_SEAL_INSET_DP)"))
        assertTrue("标题 serifSemiBold 18 设计 sp", search.contains("const val NO_RESULT_TITLE_SP = 18f") && noResBlock.contains("Fonts.serifSemiBold(this@SearchActivity)"))
        // vc32（G-07）：空态副文案改系统无衬线（t_2 / 13 设计 sp），不再用 ZCOOL `Fonts.tagline`（「菜」形近「蒂」）
        assertTrue("无结果副文案「没找到这道菜…」仍保留，改 13 设计 sp / t_2", noResBlock.contains("textView(\"没找到这道菜，换个菜名或首字母再试试\", NO_RESULT_SUB_SP, color(R.color.t_2)") &&
            search.contains("const val NO_RESULT_SUB_SP = 13f"))
        assertFalse("空态副文案不用 ZCOOL tagline", noResBlock.contains("typeface = Fonts.tagline("))
        assertTrue("宋体标题 + 印章 + 换词建议保留", noResBlock.contains("Fonts.serifSemiBold(this@SearchActivity)") &&
            noResBlock.contains("R.drawable.seal_shi") && noResBlock.contains("换词建议"))
        assertTrue("换词建议入口文案与 tag", noResBlock.contains("textView(\"换词建议\", NO_RESULT_HINT_SP") && noResBlock.contains("TAG_SUGGESTION"))
        assertTrue("换词建议仍走 SearchQueries.noResultSuggestions", noResBlock.contains("SearchQueries.noResultSuggestions("))
        assertTrue("换词 chips 行水平居中", noResBlock.contains("gravity = Gravity.CENTER_HORIZONTAL") && noResBlock.contains("orientation = LinearLayout.HORIZONTAL"))
        assertTrue("换词 chips 焦点首项接细输入条", noResBlock.contains("chip.nextFocusLeftId") && noResBlock.contains("chip.nextFocusUpId = inputBar.id"))
        assertTrue("空态块整宽加入结果列（居中）", noResBlock.contains("ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT"))
        // 右上计数文案保留：共 N 道 / 命中 N 道 / 精确命中 1 道
        assertTrue("共 N 道", search.contains("\"共 \${repo.recipeCount} 道\""))
        assertTrue("命中 N 道", search.contains("\"命中 \${currentHits.size} 道\""))
        assertTrue("精确命中 1 道", search.contains("\"精确命中 1 道\""))
    }

    @Test
    fun searchOverlayKeyboardAndCandidatesFollowVc28A() {
        val search = searchSource()
        // 浮层：高 178 设计 dp ≈ 33% 屏；候选行最多 5 条；3 行 26 键 60×32dp + 功能行（空格/删除/清空/收起）
        assertTrue("浮层高 178 设计 dp（≈33% 屏）", search.contains("const val OVERLAY_HEIGHT_DP = 178f"))
        assertTrue("浮层贴底（bottomMargin = CONTENT_BOTTOM_MARGIN_DP）", search.contains("bottomMargin = dp(TvActivity.CONTENT_BOTTOM_MARGIN_DP)"))
        assertTrue(search.contains("const val OVERLAY_KEY_WIDTH_DP = 60f") && search.contains("const val OVERLAY_KEY_HEIGHT_DP = 32f"))
        assertTrue(search.contains("const val OVERLAY_KEY_GAP_DP = 5f") && search.contains("const val KEY_TEXT_SP = 15f"))
        assertTrue(search.contains("const val OVERLAY_SPACE_WIDTH_DP = 300f") && search.contains("const val OVERLAY_DELETE_WIDTH_DP = 120f"))
        assertTrue(search.contains("const val OVERLAY_CLEAR_WIDTH_DP = 95f") && search.contains("const val OVERLAY_COLLAPSE_WIDTH_DP = 95f"))
        assertTrue(search.contains("const val CANDIDATE_MAX = 5") && search.contains("const val CANDIDATE_HEIGHT_DP = 27f"))
        assertTrue("候选行 前缀亮 + 补全灰（t_1/t_3 + BOLD）", search.contains("ForegroundColorSpan(color(R.color.t_1))") &&
            search.contains("StyleSpan(android.graphics.Typeface.BOLD)") && search.contains("ForegroundColorSpan(color(R.color.t_3))"))
        assertTrue("候选来自 SearchQueries.candidates", search.contains("SearchQueries.candidates(query, currentHits, CANDIDATE_MAX)"))
        assertTrue("候选 OK 采用", search.contains("adoptCandidate(index)") && search.contains("input.set(cand.word)"))
        assertTrue(
            "vc39：候选采用后收浮层并把焦点落结果卡（不再留原列）",
            search.contains("closeOverlay(focusContent = false, focusInput = false)") &&
                search.contains("focusFirstResultAfterAdopt()") &&
                !search.contains("candidateRow.getChildAt(index.coerceIn(0, count - 1)).requestFocus()"),
        )

        // 键盘：沿用 QwertyKeyboard 3 行字母 + 功能键；收起键；纸白键帽 1px key_stroke 圆角 2.5dp
        val kbStart = search.indexOf("private fun buildOverlayKeyboard()")
        val kbEnd = search.indexOf("private fun keycapBackground()")
        assertTrue(kbStart in 0 until kbEnd)
        val kbBlock = search.substring(kbStart, kbEnd)
        assertTrue("3 行字母键", kbBlock.contains("for (rowIndex in 0..2)") && kbBlock.contains("QwertyKeyboard.rows[rowIndex]"))
        assertTrue("功能键走 QwertyKeyboard.functionKeys", kbBlock.contains("QwertyKeyboard.functionKeys"))
        assertTrue("收起键 buildCollapseKey", kbBlock.contains("buildCollapseKey()"))
        val keycapStart = search.indexOf("private fun keycapBackground()")
        val keycapEnd = search.indexOf("private fun buildOverlayLetterKey(")
        assertTrue(keycapStart in 0 until keycapEnd)
        val keycapBlock = search.substring(keycapStart, keycapEnd)
        assertTrue("键帽纸白 paper_frame + 1px key_stroke", keycapBlock.contains("color(R.color.paper_frame)") && keycapBlock.contains("color(R.color.key_stroke)"))
        assertTrue("键帽圆角 TvRadii.KEYCAP_DP", keycapBlock.contains("TvRadii.KEYCAP_DP"))
        assertTrue("键帽聚焦走 FocusVisual.buttonStates（FocusTier.SMALL）", keycapBlock.contains("FocusVisual.buttonStates(") && keycapBlock.contains("FocusTier.SMALL"))
        assertTrue("收起键文案", search.contains("private fun buildCollapseKey(): View = textView(\"收起\""))

        // 打开 / 关闭浮层：可见性 + 焦点陷阱（背景结果 FOCUS_BLOCK_DESCENDANTS）+ 恢复焦点
        assertTrue("openOverlay 显示浮层", search.contains("overlayHost.visibility = View.VISIBLE"))
        assertTrue("浮层开时背景不可聚焦（焦点陷阱）", search.contains("resultsScroll.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS"))
        assertTrue("closeOverlay 隐藏浮层", search.contains("overlayHost.visibility = View.GONE"))
        assertTrue("关浮层恢复背景可聚焦", search.contains("resultsScroll.descendantFocusability = ViewGroup.FOCUS_BEFORE_DESCENDANTS"))
        assertTrue(
            "关浮层回细输入条 / 内容首项（默认 focusInput = true；采用路径显式不抢输入条）",
            search.contains("private fun closeOverlay(focusContent: Boolean, focusInput: Boolean = true)") &&
                search.contains("if (focusContent) {\n            focusContentFirst()\n        } else if (focusInput) {\n            focusInputBar()\n        }"),
        )

        // 无扫码 / 无二维码 / 无 QR
        assertFalse("不实现扫码输入", search.contains("扫码"))
        assertFalse("不实现二维码", search.contains("二维码"))
        assertFalse("无 qr 控件", search.contains("qr_") || search.contains("QR"))
    }

    /**
     * vc21c 键盘 ↑ 逐行上移保留（vc28 浮层键盘）：
     * 3/2 行 ↑ 先逐行上移（S↑→W、Z↑→A），仅顶行 ↑ → 候选行；候选 ↓ 回键盘顶行同列；候选 ↑ → 细输入条；
     * 功能行 / 收起 ↓ → 收浮层回内容；收起 / BACK / 收起键 → 收浮层回细输入条。
     */
    @Test
    fun searchKeyboardUpMovesWithinRowsThenReachesCandidates() {
        val s = QwertyKeyboard.allKeys.first { it.label == "S" }
        val z = QwertyKeyboard.allKeys.first { it.label == "Z" }
        val a = QwertyKeyboard.allKeys.first { it.label == "A" }
        val w = QwertyKeyboard.allKeys.first { it.label == "W" }
        val q = QwertyKeyboard.allKeys.first { it.label == "Q" }
        assertEquals("S ↑ → W（键盘内上移，不跳候选）", w, QwertyKeyboard.upTarget(s))
        assertEquals("Z ↑ → A", a, QwertyKeyboard.upTarget(z))
        assertNull("第一行 Q ↑ 无键盘内目标 → 才到候选行", QwertyKeyboard.upTarget(q))
        for (label in listOf("Q", "W", "E", "R", "T", "Y", "U", "I", "O", "P")) {
            val key = QwertyKeyboard.allKeys.first { it.label == label }
            assertNull("第一行 $label ↑ 应为 null（→ 候选行）", QwertyKeyboard.upTarget(key))
        }

        val search = searchSource()
        val navStart = search.indexOf("private fun handleLetterKeyNav(")
        val navEnd = search.indexOf("private fun handleFnKeyNav(")
        assertTrue(navStart in 0 until navEnd)
        val letterNav = search.substring(navStart, navEnd)
        assertTrue("字母键 ↑ 逐行上移，仅顶行到候选", letterNav.contains("if (rowIndex == 0) focusCandidate(colIndex) else moveKeyFocus(rowIndex - 1, colIndex)"))
        assertTrue("字母键 ↓ 逐行下移，第三行到功能行", letterNav.contains("if (rowIndex == 2) focusFunctionForColumn(colIndex) else moveKeyFocus(rowIndex + 1, colIndex)"))
        assertTrue("字母键 ←→ 行内移动", letterNav.contains("if (colIndex > 0) moveKeyFocus(rowIndex, colIndex - 1)") &&
            letterNav.contains("if (colIndex < QwertyKeyboard.rows[rowIndex].lastIndex) moveKeyFocus(rowIndex, colIndex + 1)"))

        val candStart = search.indexOf("private fun handleCandidateKeyNav(")
        val candEnd = search.indexOf("private fun focusCandidate(")
        assertTrue(candStart in 0 until candEnd)
        val candNav = search.substring(candStart, candEnd)
        assertTrue("候选 ↓ 回键盘顶行同列", candNav.contains("moveKeyFocus(0, index.coerceIn(0, QwertyKeyboard.rows[0].lastIndex))"))
        assertTrue("候选 ↑ 回细输入条", candNav.contains("focusInputBar()"))
        assertTrue("候选 OK 采用", candNav.contains("adoptCandidate(index)"))
        assertTrue("候选 ←→ 换条", candNav.contains("candidateRow.getChildAt(index - 1)") && candNav.contains("candidateRow.getChildAt(index + 1)"))

        val fnStart = search.indexOf("private fun handleFnKeyNav(")
        val fnEnd = search.indexOf("private fun handleCollapseKeyNav(")
        assertTrue(fnStart in 0 until fnEnd)
        val fnNav = search.substring(fnStart, fnEnd)
        assertTrue("功能行 ↓ → 收浮层回内容", fnNav.contains("closeOverlay(focusContent = true)"))
        assertTrue("功能行 ↑ 回第三行对应键", fnNav.contains("moveKeyFocus(2,"))
        assertTrue("功能行 → 到收起键", fnNav.contains("collapseKeyView?.requestFocus()"))

        val colStart = search.indexOf("private fun handleCollapseKeyNav(")
        val colEnd = search.indexOf("private fun moveKeyFocus(")
        assertTrue(colStart in 0 until colEnd)
        val colNav = search.substring(colStart, colEnd)
        assertTrue("收起键 ↓ → 收浮层", colNav.contains("closeOverlay(focusContent = true)"))
        assertTrue("收起键 ↑ 回 M", colNav.contains("moveKeyFocus(2, 6)"))
        assertTrue("收起键点击 → 收浮层回细输入条", search.contains("setOnClickListener { closeOverlay(focusContent = false) }"))
    }

    // ------------------------------------------------------------ 裁剪隔离 / 主题 / 无缩放（源码级）

    @Test
    fun searchFocusedItemIsNeverClippedAndOuterClipContainerKept() {
        val search = searchSource()
        val scrollApply = Regex(
            "resultsScroll = FocusableScrollView\\(this\\)\\.apply \\{[^}]*clipChildren = true\\s+clipToPadding = false[^}]*setDesignPadding\\(2f, RESULT_TOP_PAD_DP, 2f, RESULT_BOTTOM_GAP_DP\\)",
        )
        assertTrue(
            "resultsScroll：clipChildren=true + clipToPadding=false + 左右 2 / 顶 2 / 底 31 设计 dp",
            scrollApply.containsMatchIn(search),
        )
        assertFalse(
            "resultsScroll 不再 clipToPadding = true",
            Regex("resultsScroll = FocusableScrollView\\(this\\)\\.apply \\{[^}]*clipToPadding = true").containsMatchIn(search),
        )
        assertTrue("结果区底部 31 设计 dp 常量保留", search.contains("const val RESULT_BOTTOM_GAP_DP = 31f"))
        assertTrue("顶部留白常量 RESULT_TOP_PAD_DP = 0f", search.contains("const val RESULT_TOP_PAD_DP = 0f"))
        assertFalse("无 RESULT_SIDE_PAD_DP 放大 halo", search.contains("RESULT_SIDE_PAD_DP"))
        assertTrue("余量常量 FOCUS_SCROLL_MARGIN_DP = 4", search.contains("const val FOCUS_SCROLL_MARGIN_DP = 4f"))
        assertTrue("热门行内缩常量 HOT_ROW_INSET_DP = 0", search.contains("const val HOT_ROW_INSET_DP = 0f"))
        assertTrue("键盘停靠区不透明底 kb_bg", search.contains("setBackgroundColor(color(R.color.kb_bg))"))
        assertTrue("浮层顶部分隔线含 line_1", search.contains("View(this).apply { setBackgroundColor(color(R.color.line_1)) }"))
        assertTrue("键盘面板包在键盘停靠区里", search.contains("keyboardDock.addView(") && search.contains("keyboardPanel"))
        assertTrue("内容区 weight=1", search.contains("apply { weight = 1f }"))

        // ensureResultRowVisible：按 resultsColumn 坐标系累加（网格卡也正确）+ margin 4 + 夹在可滚范围
        val ensureStart = search.indexOf("private fun ensureResultRowVisible(")
        val ensureEnd = search.indexOf("private fun firstFocusableIn(")
        assertTrue(ensureStart in 0 until ensureEnd)
        val ensureBlock = search.substring(ensureStart, ensureEnd)
        assertTrue("以 resultsScroll.height 为可视高", ensureBlock.contains("resultsScroll.height"))
        assertTrue("上下各留 margin", ensureBlock.contains("visualTop < margin") && ensureBlock.contains("visualBottom > resultsScroll.height - margin"))
        assertTrue("行坐标按 resultsColumn 坐标系累加", ensureBlock.contains("offset += current.top") && ensureBlock.contains("padTop + offset - scrollY") &&
            ensureBlock.contains("padTop + offset + row.height - scrollY"))
        assertTrue("滚动范围含顶部 / 底部 padding", ensureBlock.contains("resultsScroll.paddingTop") && ensureBlock.contains("resultsScroll.paddingBottom"))
        assertTrue("滚动夹在 [0, maxScroll]", ensureBlock.contains("coerceIn(0, maxScroll)"))
        assertTrue("行 / 大图卡聚焦后 post 校正滚动", search.contains("row.post { ensureResultRowVisible(row) }") && search.contains("card.post { ensureResultRowVisible(card) }"))

        // 外层裁剪容器 ResultClipLayout
        assertTrue(
            "外层 ResultClipLayout 存在（FrameLayout + 显式 clipRect）",
            search.contains("private class ResultClipLayout(context: Context) : FrameLayout(context)"),
        )
        val clipClass = search.substring(search.indexOf("private class ResultClipLayout("))
        assertTrue("ResultClipLayout 显式 clipRect 到自身 bounds", clipClass.contains("canvas.clipRect(0, 0, width, height)"))
        assertTrue("clipRect 在 super.dispatchDraw 之前", clipClass.indexOf("canvas.clipRect(") < clipClass.indexOf("super.dispatchDraw(canvas)"))
        assertTrue("clipRect 有 save / restore", clipClass.contains("val save = canvas.save()") && clipClass.contains("canvas.restoreToCount(save)"))
        assertTrue("ResultClipLayout 自身 clipChildren/clipToPadding", clipClass.contains("clipChildren = true") && clipClass.contains("clipToPadding = true"))
        assertTrue("创建 resultsClip 外层容器", search.contains("val resultsClip = ResultClipLayout(this)"))
        assertTrue("resultsScroll 填满 resultsClip", search.contains("resultsClip.addView(") &&
            search.contains("FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)"))
        assertFalse("resultsScroll 不再直接加进 main", search.contains("main.addView(\n            resultsScroll,"))
    }

    @Test
    fun searchPageUsesOnlySongyunTokensAndNoFocusScale() {
        val search = searchSource()
        // A 主题 token 集中：不写十六进制颜色字面量
        for (token in listOf(
            "paper_card", "paper_frame", "rule_main", "rule_card", "rule_soft", "cinnabar", "cinnabar_soft",
            "t_1", "t_2", "t_3", "ink", "kb_bg", "nav_bar_bg", "key_stroke",
            "btn_primary_bg", "on_primary", "btn_ghost_bg", "btn_ghost_line",
        )) {
            assertTrue("SearchActivity 应使用 A token $token", search.contains("R.color.$token"))
        }
        assertNull("SearchActivity 不写十六进制颜色字面量", Regex("0x[0-9A-Fa-f]{6,8}").find(search))
        assertFalse("不复用旧 line_2", search.contains("R.color.line_2"))
        assertFalse("不复用旧 outline", search.contains("R.color.outline"))
        assertFalse("不覆盖根背景 EmberBackdrop", search.contains("root.background =") || search.contains("root.background="))
        assertTrue("焦点环走 FocusVisual（3px 暖橙环 + 柔晕）", search.contains("FocusVisual."))
        assertTrue("纸卡走 TvSurfaces", search.contains("TvSurfaces.card(this@SearchActivity") && search.contains("TvSurfaces.doubleRuleH(this@SearchActivity)"))
        assertTrue("圆角 / 细线走 TvRadii", search.contains("TvRadii.KEYCAP_DP") && search.contains("TvRadii.hairlinePx()") && search.contains("TvRadii.ROW_DP"))
        assertFalse("不自写 1.04 / 1.03 / 1.05 缩放", Regex("installFocusScale\\(1\\.0[345]|focusedScale = 1\\.0[345]").containsMatchIn(search))
        assertTrue("一律走 TvRadii.FOCUS_SCALE（=1.0）", search.contains("TvRadii.FOCUS_SCALE"))
        assertFalse("不新增 Button 控件", search.contains("Button("))
        assertFalse("不新增 EditText 控件", search.contains("EditText("))
        // 高亮：Spannable + 朱砂色（菜名 / 候选 / 光标）
        assertTrue("SpannableString + ForegroundColorSpan", search.contains("SpannableString(") && search.contains("ForegroundColorSpan("))
        assertTrue("菜名高亮走 SearchQueries.highlightRanges", search.contains("SearchQueries.highlightRanges(query, hit)"))
        assertTrue("高亮朱砂色 cinnabar", search.contains("ForegroundColorSpan(color(R.color.cinnabar))"))
        assertTrue("输入条光标朱砂（▏ + cinnabar）", search.contains("\"▏\$PLACEHOLDER_INPUT\"") && search.contains("query + \"▏\""))
        val nameStart = search.indexOf("private fun highlightedName(")
        val nameEnd = search.indexOf("private fun metaLine(")
        assertTrue(nameStart in 0 until nameEnd)
        assertTrue("无区间时原样返回菜名", search.substring(nameStart, nameEnd).contains("if (ranges.isEmpty()) return name"))
    }

    // ------------------------------------------------------------ 搜索命中与排序（纯逻辑保持）

    @Test
    fun initialsSearchHitsHongShaoRouSeries() {
        val hits = repo.search("hsr")
        assertEquals(4, hits.size)
        assertTrue(hits.all { MatchField.INITIALS in it.matchedOn })
        assertTrue(hits.all { it.entry.name.endsWith("红烧肉") })
        assertEquals(
            setOf("简易红烧肉", "南派红烧肉", "徽派红烧肉", "湖南家常红烧肉"),
            hits.map { it.entry.name }.toSet(),
        )
        assertTrue(hits.all { SearchQueries.matchLabel(it) == "首字母" })
        assertEquals("湖南家常红烧肉", hits.last().entry.name)

        val bstd = repo.search("bstd")
        assertEquals("拔丝土豆", bstd.first().entry.name)
        assertEquals("首字母", SearchQueries.matchLabel(bstd.first()))
        assertEquals("鱼香肉丝", repo.search("yxrs").first().entry.name)
        assertEquals("西红柿炒鸡蛋", repo.search("scjd").first().entry.name)
        assertEquals(hits.map { it.entry.name }, repo.search("HSR").map { it.entry.name })
    }

    @Test
    fun exactFullPinyinAndFullNameRankFirst() {
        val pinyinHits = repo.search("hongshaorou")
        assertEquals(4, pinyinHits.size)
        assertTrue(pinyinHits.all { MatchField.EXACT in it.matchedOn })
        assertTrue(pinyinHits.all { MatchField.PINYIN in it.matchedOn })
        assertTrue(pinyinHits.all { SearchQueries.matchLabel(it) == "精确" })

        val nameHits = repo.search("红烧肉")
        assertEquals(4, nameHits.size)
        assertTrue(nameHits.all { MatchField.EXACT in it.matchedOn && MatchField.NAME in it.matchedOn })

        val dish = repo.search("拔丝土豆")
        assertEquals(1, dish.size)
        assertEquals("拔丝土豆", dish.first().entry.name)
        assertEquals("精确", SearchQueries.matchLabel(dish.first()))

        val fullPinyin = repo.search("basitudou")
        assertEquals("拔丝土豆", fullPinyin.first().entry.name)
        assertTrue(MatchField.EXACT in fullPinyin.first().matchedOn)
        val tomatoEgg = repo.search("xihongshichaojidan")
        assertEquals("西红柿炒鸡蛋", tomatoEgg.first().entry.name)
        assertTrue(MatchField.EXACT in tomatoEgg.first().matchedOn)

        val fish = repo.search("红烧鱼")
        assertEquals("红烧鱼", fish.first().entry.name)
        assertTrue(MatchField.EXACT in fish.first().matchedOn)
        assertTrue(fish.any { it.entry.name == "红烧鱼头" && MatchField.NAME in it.matchedOn && MatchField.EXACT !in it.matchedOn })
        assertTrue(fish.indexOfFirst { it.entry.name == "红烧鱼" } < fish.indexOfFirst { it.entry.name == "红烧鱼头" })
    }

    @Test
    fun fullPinyinPrefixAndEnglishQueries() {
        val hongshao = repo.search("hongshao")
        assertTrue(hongshao.isNotEmpty())
        assertTrue(hongshao.all { it.entry.name.contains("红烧") })
        assertTrue(hongshao.any { MatchField.PINYIN in it.matchedOn })
        assertTrue(hongshao.all { SearchQueries.matchLabel(it) == "全拼" })
        assertEquals("红烧鱼", hongshao.first().entry.name)

        val mala = repo.search("mala")
        assertEquals("麻辣香锅", mala.first().entry.name)
        assertTrue(mala.all { MatchField.PINYIN in it.matchedOn })
        assertEquals("麻婆豆腐", repo.search("mapo").first().entry.name)

        val mojito = repo.search("Mojito")
        assertEquals(1, mojito.size)
        assertEquals("Mojito莫吉托", mojito.first().entry.name)
        assertTrue(MatchField.NAME in mojito.first().matchedOn)
        assertEquals("菜名", SearchQueries.matchLabel(mojito.first()))
        assertEquals("Mojito莫吉托", repo.search("mojito").first().entry.name)
        val exactMojito = repo.search("Mojito莫吉托")
        assertTrue(MatchField.EXACT in exactMojito.first().matchedOn)
        assertEquals("精确", SearchQueries.matchLabel(exactMojito.first()))
    }

    @Test
    fun searchCoversNameAndIngredientWithoutDigitsShortcut() {
        val byName = repo.search("红烧")
        val nameHits = byName.filter { MatchField.NAME in it.matchedOn }
        assertEquals(11, nameHits.size)
        assertTrue(byName.take(11).all { MatchField.NAME in it.matchedOn })
        assertTrue(byName.all { it.entry.name.contains("红烧") })

        val byIngredient = repo.search("鸡蛋")
        assertTrue(byIngredient.any { MatchField.INGREDIENT in it.matchedOn })
        assertTrue(byIngredient.any { it.entry.name == "西红柿炒鸡蛋" })
        assertEquals(79, repo.recipesByIngredient("鸡蛋").size)

        val digits = repo.search("2783")
        assertTrue(digits.all { it.matchedOn == setOf(MatchField.SEARCH_TEXT) })
        assertTrue(repo.search("474").all { it.matchedOn == setOf(MatchField.SEARCH_TEXT) })
        assertTrue(repo.search("47477").none { MatchField.INITIALS in it.matchedOn || MatchField.PINYIN in it.matchedOn || MatchField.EXACT in it.matchedOn })
    }

    @Test
    fun searchQueriesHandlesMultiTokenCaseAndEmpty() {
        assertTrue(SearchQueries.search(repo, "").isEmpty())
        assertTrue(SearchQueries.search(repo, "   ").isEmpty())

        val single = SearchQueries.search(repo, "hsr")
        assertTrue(single.any { it.entry.name == "徽派红烧肉" })

        val multi = SearchQueries.search(repo, "hong shao rou")
        assertEquals(4, multi.size)
        assertTrue(multi.all { it.entry.name.endsWith("红烧肉") })
        assertEquals(
            multi.map { it.entry.name }.toSet(),
            SearchQueries.search(repo, "HONG SHAO ROU").map { it.entry.name }.toSet(),
        )
        val chineseMulti = SearchQueries.search(repo, "红烧 肉")
        assertTrue(chineseMulti.isNotEmpty())
        assertTrue(chineseMulti.all { it.entry.name.contains("红烧") && it.entry.name.contains("肉") })
    }

    @Test
    fun matchLabelReflectsMatchedField() {
        assertEquals("精确", SearchQueries.matchLabel(repo.search("hongshaorou").first()))
        assertEquals("精确", SearchQueries.matchLabel(repo.search("红烧肉").first()))
        assertEquals("精确", SearchQueries.matchLabel(repo.search("拔丝土豆").first()))
        val initialsHit = repo.search("hsr").first { it.entry.name == "徽派红烧肉" }
        assertEquals("首字母", SearchQueries.matchLabel(initialsHit))
        assertEquals("全拼", SearchQueries.matchLabel(repo.search("hongshao").first()))
        assertEquals("菜名", SearchQueries.matchLabel(repo.search("红烧").first()))
        val ingredientHit = repo.search("鸡蛋")
            .first { MatchField.INGREDIENT in it.matchedOn && MatchField.NAME !in it.matchedOn }
        assertEquals("原料", SearchQueries.matchLabel(ingredientHit))
        val allowed = setOf("精确", "首字母", "全拼", "菜名", "别名", "原料", "厨具", "标签", "内容")
        assertFalse("结果小标不应出现食材字样", allowed.any { it.contains("食材") })
        for (q in listOf("hsr", "hongshaorou", "hongshao", "红烧", "鸡蛋", "mala", "Mojito", "bstd")) {
            for (hit in repo.search(q)) {
                val label = SearchQueries.matchLabel(hit)
                assertTrue("$q 的命中方式小标异常：$label", label in allowed)
            }
        }
        assertFalse(MatchField.values().isEmpty())
    }

    /** vc29 长文本检查：大图卡 / 最近卡长菜名自适应字号不省略；结果行 / 网格 / 热词 / 候选均容纳 10 字菜名。 */
    @Test
    fun titleSpForFitsLongDishNamesInBigAndRecentCards() {
        val search = searchSource()
        fun num(name: String): Float =
            Regex("const val $name = ([0-9.]+)f").find(search)?.groupValues?.get(1)?.toFloatOrNull()
                ?: error("缺少常量 $name")
        val bigBase = num("BIG_NAME_SP")
        val bigMaxW = num("BIG_TITLE_MAX_WIDTH_DP")
        val recentBase = num("RECENT_NAME_SP")
        val recentMaxW = num("RECENT_TITLE_MAX_WIDTH_DP")
        val longest = repo.allRecipes().maxByOrNull { it.name.length }?.name ?: error("无菜谱")
        assertEquals("数据集最长菜名 10 字", 10, longest.length)
        val bigFit = SearchQueries.titleSpFor(longest, bigBase, bigMaxW)
        assertTrue("大图卡 10 字菜名缩字号（$bigFit < $bigBase）", bigFit < bigBase && bigFit >= 34f)
        assertTrue(
            "大图卡缩后宽 ${longest.length * bigFit * 1.04f} ≤ 可用宽 $bigMaxW",
            longest.length * bigFit * 1.04f <= bigMaxW + 0.5f,
        )
        val recentFit = SearchQueries.titleSpFor(longest, recentBase, recentMaxW)
        assertTrue(
            "最近卡宽 ${longest.length * recentFit * 1.04f} ≤ 可用宽 $recentMaxW",
            longest.length * recentFit * 1.04f <= recentMaxW + 0.5f,
        )
        assertEquals("短名保持基础字号", bigBase, SearchQueries.titleSpFor("红烧鱼", bigBase, bigMaxW))
        assertEquals("空名保持基础字号", bigBase, SearchQueries.titleSpFor("", bigBase, bigMaxW))
        assertEquals(483f, bigMaxW)
        assertEquals(523f, recentMaxW)

        assertTrue(search.contains("val fitSp = SearchQueries.titleSpFor(name, nameSp, maxTextWidthDp)"))
        assertTrue(search.contains("titleWithSeal(recipe.name, RECENT_NAME_SP, RECENT_TITLE_MAX_WIDTH_DP, R.drawable.seal_wei, RECENT_SEAL_DP)"))
        assertTrue(search.contains("titleWithSeal(recipe.name, BIG_NAME_SP, BIG_TITLE_MAX_WIDTH_DP, R.drawable.seal_shi, BIG_SEAL_DP)"))
        // 行卡 / 网格：网格文本列宽 186dp，10 字 ×15sp = 150 ≤ 186 不截断
        val gridTextWidth = (880f - 2f * 8f) / 3f - 2f * 12f - 70f - 8f
        assertTrue("网格菜名 10 字 ≤ 文本列宽 ${gridTextWidth}dp", longest.length * 15f <= gridTextWidth)
        // 热词 / 候选 chip 均 wrap_content（不 ellipsize，最长 6 字词条完整）
        assertTrue("热词 chip wrap_content", search.contains("LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(HOT_CHIP_HEIGHT_DP))"))
        assertTrue("候选 chip wrap_content", search.contains("LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(CANDIDATE_HEIGHT_DP))"))
        assertTrue("热门词最长 6 字可容纳 6×12dp=72dp 且同排 6 个 ≤ 880", repo.hotKeywords().maxOf { it.keyword.length } <= 6)
    }

    /** vc29 首开提速：onCreate 只搭骨架（顶栏+输入条+加载提示）；repo/store/fonts/键盘/候选全部后台或延迟。 */
    @Test
    fun searchFirstOpenShowsShellBeforeBackgroundPreload() {
        val search = searchSource()
        // 1) onCreate 不碰 repo / store / Fonts / 键盘：先 buildShell → 挂 loadingView → loadData
        val createStart = search.indexOf("override fun onCreate(")
        val createEnd = search.indexOf("override fun onResume()")
        assertTrue(createStart in 0 until createEnd)
        val createBlock = search.substring(createStart, createEnd)
        assertFalse("onCreate 不直接访问 repo", createBlock.contains("repo."))
        assertFalse("onCreate 不直接访问 store", createBlock.contains("store."))
        assertFalse("onCreate 不解析字体", createBlock.contains("Fonts."))
        assertFalse("onCreate 不构建键盘", createBlock.contains("buildOverlayKeyboard()"))
        assertTrue("onCreate 先搭空骨架 buildShell()", createBlock.contains("buildShell()"))
        assertTrue("骨架后立刻挂居中「正在加载…」", createBlock.contains("root.addView(loadingView, frameParams(gravity = Gravity.CENTER))"))
        assertTrue("onCreate 最后才 loadData()", createBlock.indexOf("buildShell()") < createBlock.indexOf("loadData()"))

        // 2) buildShell 只搭骨架，不读 repo/store（不触发首帧懒加载）
        val shellStart = search.indexOf("private fun buildShell()")
        val shellEnd = search.indexOf("// ---------------------------------------------------------------- 输入浮层")
        assertTrue(shellStart in 0 until shellEnd)
        val shellBlock = search.substring(shellStart, shellEnd)
        assertFalse("buildShell 不读 repo", shellBlock.contains("repo."))
        assertFalse("buildShell 不读 store", shellBlock.contains("store."))
        assertTrue("buildShell 含顶栏 + 细输入条", shellBlock.contains("attachTopNav(") && shellBlock.contains("inputBar = LinearLayout(this).apply {"))
        assertTrue("骨架阶段显示输入条占位（计数等加载后填）", shellBlock.contains("updateInputBarDisplay()"))
        assertTrue("未加载时计数不读 repo", search.contains("hitCountText.text = if (loaded) \"共 \${repo.recipeCount} 道\" else \"\""))

        // 3) 重活全部在 IO：preload + 分类/热词/全量/最近观看/字体；完成后才撤 loading 并填内容
        val loadStart = search.indexOf("private fun loadData()")
        val loadEnd = search.indexOf("private fun applyInitialFocus(")
        assertTrue(loadStart in 0 until loadEnd)
        val loadBlock = search.substring(loadStart, loadEnd)
        assertTrue("preload 在 withContext(Dispatchers.IO)", loadBlock.contains("withContext(Dispatchers.IO)"))
        for (call in listOf(
            "repo.preload()",
            "repo.allRecipes()",
            "repo.categories()",
            "repo.hotKeywords()",
            "store.recents()",
            "Fonts.serifBold(applicationContext)",
            "Fonts.serifSemiBold(applicationContext)",
            "Fonts.tagline(applicationContext)",
        )) {
            assertTrue("IO 预热含 $call", loadBlock.contains(call))
        }
        assertTrue("回主线程填内容 refreshResults()", loadBlock.contains("refreshResults()"))
        assertTrue("内容就绪后再移除 loading 覆盖层", loadBlock.contains("root.removeView(loadingView)"))
        assertTrue("失败保留错误文案", loadBlock.contains("loadingView.text = getString("))
        assertTrue("loading 覆盖层不抢焦点", search.contains("frameParams(gravity = Gravity.CENTER)"))

        // 4) 延迟构建：浮层键盘首次打开才 buildOverlayKeyboard；候选只在浮层打开时算
        assertTrue("键盘懒构建标记", search.contains("private var keyboardBuilt = false"))
        val hostStart = search.indexOf("private fun buildOverlayHost()")
        val hostEnd = search.indexOf("private fun buildOverlayKeyboard()")
        assertTrue(hostStart in 0 until hostEnd)
        assertFalse("buildOverlayHost 首帧不建键盘", search.substring(hostStart, hostEnd).contains("buildOverlayKeyboard()"))
        val openStart = search.indexOf("private fun openOverlay()")
        val openEnd = search.indexOf("private fun closeOverlay(")
        assertTrue(openStart in 0 until openEnd)
        val openBlock = search.substring(openStart, openEnd)
        assertTrue("openOverlay 首次才建键盘", openBlock.contains("if (!keyboardBuilt)") && openBlock.contains("buildOverlayKeyboard()"))
        assertTrue("openOverlay 才计算候选", openBlock.contains("SearchQueries.candidates(input.value, currentHits, CANDIDATE_MAX)"))
        assertTrue(
            "关闭态不算候选",
            search.contains("currentCandidates = if (overlayOpen) SearchQueries.candidates(query, currentHits, CANDIDATE_MAX) else emptyList()"),
        )

        // 5) 最近卡封面按显示尺寸异步解码（Glide override），不在主线程解大图
        assertTrue(
            "最近卡封面带目标尺寸（异步按尺寸解码）",
            search.contains("targetWidthPx = dp(RECENT_COVER_WIDTH_DP)") && search.contains("targetHeightPx = dp(RECENT_COVER_HEIGHT_DP)"),
        )
    }

    /**
     * vc30（QA-VC28-12）：落地磁贴「酱料和其它材料」按 QA 手动断点折两行（「酱料和 / 其它材料」，3+4 均衡，
     * 不再自动折成 6+1）；其余 9 枚原样单行，10 枚完整、件数对齐、行高一致；vc32 G-02 磁贴回到 78（设计 ~72）。
     */
    @Test
    fun searchCategoryTileWrapsCondimentLabelFourThree() {
        val search = searchSource()
        fun numConst(name: String): Float =
            Regex("const val $name = ([0-9.]+)f").find(search)?.groupValues?.get(1)?.toFloatOrNull()
                ?: error("缺少常量 $name")
        val nameSp = numConst("TILE_NAME_SP")
        val tileHeight = numConst("TILE_HEIGHT_DP")
        val innerWidth = (880f - 9f * 8f) / 10f - 2f * 2f // 76.8 设计 dp
        assertEquals("磁贴高 78（vc32 G-02：回到设计 ~72 的合适值）", 78f, tileHeight)
        assertEquals("名称字号仍 12 设计 sp（不缩字号、不改磁贴宽高）", 12f, nameSp)
        assertEquals("单行上限 6 字（6×12=72 ≤ 76.8）", 6, TILE_NAME_SINGLE_LINE_MAX_CHARS)

        val condiment = "酱料和其它材料"
        assertEquals("酱料和其它材料按手动断点「酱料和 / 其它材料」折行", "酱料和\n其它材料", searchTileLabel(condiment))
        val condimentLines = searchTileLabel(condiment).split("\n")
        assertEquals("两行 3+4 行字数（均衡两行，不再是 6+1）", listOf(3, 4), condimentLines.map { it.length })
        assertEquals("两行均 ≤ 4 字（视觉近似 4+3 均衡）", listOf("酱料和", "其它材料"), condimentLines)
        assertTrue("最长行 4 字 ≤ 6（不触发自动 6+1 折行）", condimentLines.maxOf { it.length } <= TILE_NAME_SINGLE_LINE_MAX_CHARS)
        assertTrue("拼接还原完整分类名", condimentLines.joinToString("") == condiment)
        // 旧自动折行根因：6 字 ×12sp = 72 ≤ 76.8 放得下，第 7 字「料」掉到第二行 → 6+1 参差
        assertTrue("旧自动折行为 6+1（根因）", 6 * nameSp <= innerWidth && 7 * nameSp > innerWidth)
        // 兜底：其它超长名按均分拆两行（7 字 → 4+3）
        assertEquals("其它超长名均分兜底", "一二三四\n五六七", searchTileLabel("一二三四五六七"))
        for (line in condimentLines) {
            assertTrue(
                "折行后每行 ${line.length} 字（${line.length * nameSp}dp）≤ 内宽 ${innerWidth}dp",
                line.length * nameSp <= innerWidth,
            )
        }

        // 全部 10 枚：短名原样单行、长名 4+3、每行不超内宽、拼回原名
        val categories = repo.categories()
        assertEquals("10 个分类磁贴", 10, categories.size)
        for (cat in categories) {
            val lines = searchTileLabel(cat.nameZh).split("\n")
            if (cat.nameZh == condiment) {
                assertEquals("酱料和其它材料「酱料和 / 其它材料」", listOf("酱料和", "其它材料"), lines)
            } else {
                assertTrue("${cat.nameZh} ≤ 6 字单行不折", cat.nameZh.length <= TILE_NAME_SINGLE_LINE_MAX_CHARS)
                assertEquals("${cat.nameZh} 单行原样", listOf(cat.nameZh), lines)
            }
            assertTrue("${cat.nameZh} 每行 ≤ 内宽", lines.all { it.length * nameSp <= innerWidth })
            assertEquals("${cat.nameZh} 拼回原名", lines.joinToString(""), cat.nameZh)
        }

        // 源码护栏：磁贴名称走 searchTileLabel；maxLines=2、无 ellipsize、磁贴行高 90 / 件数 13 不变
        assertTrue("磁贴名称走 searchTileLabel(cat.nameZh)", search.contains("textView(searchTileLabel(cat.nameZh), TILE_NAME_SP"))
        val tileNameStart = search.indexOf("textView(searchTileLabel(cat.nameZh), TILE_NAME_SP")
        val tileCountStart = search.indexOf("textView(\"${'$'}{cat.count} 道\"", tileNameStart)
        assertTrue(tileNameStart in 0 until tileCountStart)
        val tileNameBlock = search.substring(tileNameStart, tileCountStart)
        assertTrue("仍允许两行", tileNameBlock.contains("maxLines = 2"))
        assertFalse("不靠省略号截断", tileNameBlock.contains("ellipsize"))
        assertTrue("均分断点纯函数", search.contains("val breakAt = (name.length + 1) / 2"))
        assertTrue("手动断点表（酱料和 / 其它材料）", search.contains("\"酱料和其它材料\" to \"酱料和\\n其它材料\""))
        assertTrue("单行上限常量", search.contains("const val TILE_NAME_SINGLE_LINE_MAX_CHARS = 6"))
        assertTrue("磁贴行高走 dp(TILE_HEIGHT_DP)", search.contains("LinearLayout.LayoutParams(0, dp(TILE_HEIGHT_DP), 1f)"))
        assertTrue("件数行固定 13 设计 dp", search.contains("const val TILE_COUNT_HEIGHT_DP = 13f"))
    }

    /**
     * vc31（P-002）：落地 10 枚分类磁贴「名称块 ↔ 件数块」间距 ≥ 2 设计 dp（4px @2px/设计dp）——
     * 件数行加 top margin TILE_COUNT_TOP_DP，10 枚在同一循环里统一套用；磁贴 90 预算不变
     * （padding 2/2 + 图标 38 + 名称顶距 1 + 名称 32 + 间距 2 + 件数 13 = 90），两行名 32 定高不挤、件数 13 不裁。
     */
    @Test
    fun searchCategoryTilesNameCountGapAtLeast2Dp() {
        val search = searchSource()
        fun numConst(name: String): Float =
            Regex("const val $name = ([0-9.]+)f").find(search)?.groupValues?.get(1)?.toFloatOrNull()
                ?: error("缺少常量 $name")
        val tileHeight = numConst("TILE_HEIGHT_DP")
        val iconH = numConst("TILE_ICON_DP")
        val nameH = numConst("TILE_NAME_HEIGHT_DP")
        val nameTop = numConst("TILE_NAME_TOP_DP")
        val countTop = numConst("TILE_COUNT_TOP_DP")
        val countH = numConst("TILE_COUNT_HEIGHT_DP")
        val padTop = numConst("TILE_PAD_TOP_DP")
        val padBottom = numConst("TILE_PAD_BOTTOM_DP")
        assertEquals("磁贴高 78（vc32 G-02：像素预算 2+28+1+30+2+13+2=78）", 78f, tileHeight)
        assertEquals("名称 / 件数行高（vc32 G-02：名称 30 / 件数 13）", listOf(30f, 13f), listOf(nameH, countH))
        assertTrue("名称/件数间距常量 $countTop 设计 dp ≥ 2", countTop >= 2f)
        assertTrue("2 设计 dp 间距在主盒 2px/设计dp 下 = ${countTop * 2}px ≥ 4px", countTop * 2f >= 4f)
        val sum = padTop + iconH + nameTop + nameH + countTop + countH + padBottom
        assertTrue("各块合计 $sum ≤ 磁贴高 $tileHeight（名称 / 件数完整不裁）", sum <= tileHeight)
        assertTrue("两行名称定高 $nameH ≥ 30（两行不挤）", nameH >= 30f)

        // 纵向结构：名称块底 = padTop + icon + nameTop + nameH；件数块顶 = 名称块底 + countTop → 间距 ≥ 2dp
        val nameBlockBottomDp = padTop + iconH + nameTop + nameH
        val countBlockTopDp = nameBlockBottomDp + countTop
        assertTrue(
            "名称块底 ${nameBlockBottomDp}dp → 件数块顶 ${countBlockTopDp}dp，间距 ${countBlockTopDp - nameBlockBottomDp}dp ≥ 2dp",
            countBlockTopDp - nameBlockBottomDp >= 2f,
        )

        // 源码护栏：10 枚磁贴同一循环（categories.forEachIndexed）内构建，件数行挂 TILE_COUNT_TOP_DP
        val buildStart = search.indexOf("private fun buildCategoryTiles(")
        val buildEnd = search.indexOf("private fun categoryIconRes(")
        assertTrue(buildStart in 0 until buildEnd)
        val buildBlock = search.substring(buildStart, buildEnd)
        assertTrue("10 枚磁贴统一循环构建", buildBlock.contains("categories.forEachIndexed { index, cat ->"))
        val nameStart = buildBlock.indexOf("textView(searchTileLabel(cat.nameZh), TILE_NAME_SP")
        val countStart = buildBlock.indexOf("textView(\"${'$'}{cat.count} 道\"", nameStart)
        val rowAddStart = buildBlock.indexOf("row.addView(", countStart)
        assertTrue(nameStart in 0 until countStart && countStart < rowAddStart)
        val nameBlock = buildBlock.substring(nameStart, countStart)
        val countBlock = buildBlock.substring(countStart, rowAddStart)
        assertTrue(
            "名称块仍为 2 行定高 + 顶距",
            nameBlock.contains("linearParams(height = dp(TILE_NAME_HEIGHT_DP), top = TILE_NAME_TOP_DP)"),
        )
        assertTrue(
            "件数块 linearParams 带 top = TILE_COUNT_TOP_DP",
            countBlock.contains("linearParams(height = dp(TILE_COUNT_HEIGHT_DP), top = TILE_COUNT_TOP_DP)"),
        )
        assertTrue("件数块单行不裁", countBlock.contains("maxLines = 1"))
        assertTrue("件数文案完整「N 道」", countBlock.contains("textView(\"${'$'}{cat.count} 道\""))
        assertEquals("10 个分类磁贴统一间距", 10, repo.categories().size)
    }

    /**
     * vc30（QA-VC28-11）：浮层键盘打开时无结果空态整块上移避让 ——
     * 按浮层高度计算可用高度，把「换词建议」标题抬到浮层上沿之上 ≥12 设计 dp（不再半行硬裁）；
     * 关浮层后空态恢复 resultsColumn 垂直居中；chips 焦点接线保留。
     */
    @Test
    fun searchNoResultShiftsAboveOverlayKeyboardWhenOpen() {
        val search = searchSource()
        assertTrue("避让余量常量 = 12 设计 dp", search.contains("const val NO_RESULT_OVERLAY_CLEARANCE_DP = 12f"))
        assertTrue(
            "无结果块 / 标题引用字段",
            search.contains("private var noResultBlock: View? = null") && search.contains("private var noResultHint: View? = null"),
        )

        val noResStart = search.indexOf("private fun buildNoResult(")
        val noResEnd = search.indexOf("private fun refreshNoResultAvoidance()")
        assertTrue(noResStart in 0 until noResEnd)
        val noResBlock = search.substring(noResStart, noResEnd)
        val refreshStart = noResEnd
        val refreshEnd = search.indexOf("private fun applyNoResultAvoidance()")
        assertTrue(refreshStart in 0 until refreshEnd)
        val avoidStart = refreshEnd
        val avoidEnd = search.indexOf("private fun resultRow(")
        assertTrue(avoidStart in 0 until avoidEnd)
        val avoidBlock = search.substring(avoidStart, avoidEnd)

        assertTrue("buildNoResult 记录块 / 标题引用", noResBlock.contains("noResultBlock = block") && noResBlock.contains("noResultHint = hint"))
        assertTrue("buildNoResult 应用避让并 post 重算", noResBlock.contains("applyNoResultAvoidance()") && noResBlock.contains("block.post { applyNoResultAvoidance() }"))
        assertTrue("chips 焦点接线保留", noResBlock.contains("chip.nextFocusLeftId") && noResBlock.contains("chip.nextFocusUpId = inputBar.id") && noResBlock.contains("TAG_SUGGESTION"))
        assertTrue("刷新避让走 refreshNoResultAvoidance", search.substring(refreshStart, refreshEnd).contains("applyNoResultAvoidance()") &&
            search.substring(refreshStart, refreshEnd).contains("noResultBlock?.post { applyNoResultAvoidance() }"))

        assertTrue("浮层态顶对齐避让", avoidBlock.contains("resultsColumn.gravity = Gravity.TOP"))
        assertTrue("关浮层恢复垂直居中", avoidBlock.contains("resultsColumn.gravity = Gravity.CENTER_VERTICAL"))
        assertTrue("关浮层 topMargin 归 0（恢复居中）", avoidBlock.contains("lp.topMargin = 0"))
        assertTrue("按浮层高度与结果区高度算可用高度", avoidBlock.contains("dp(OVERLAY_HEIGHT_DP)") && avoidBlock.contains("resultsScroll.height"))
        assertTrue("整块顶偏移走纯函数", avoidBlock.contains("noResultOverlayTopMarginPx("))
        assertTrue("超高块隐藏「换词建议」标题兜底（chips 保留）", avoidBlock.contains("hint.visibility = View.GONE"))
        assertTrue("关浮层恢复标题可见", avoidBlock.contains("hint?.visibility = View.VISIBLE"))

        val openBlock = search.substring(search.indexOf("private fun openOverlay()"), search.indexOf("private fun closeOverlay("))
        assertTrue("打开浮层刷新避让", openBlock.contains("refreshNoResultAvoidance()"))
        val closeBlock = search.substring(search.indexOf("private fun closeOverlay("), search.indexOf("private fun rebuildCandidates("))
        assertTrue("关闭浮层刷新避让（恢复居中）", closeBlock.contains("refreshNoResultAvoidance()"))

        // 纯函数：主盒 2x 设计几何（结果视口 405.5 设计 dp = 811px / 浮层 178dp = 356px / 余量 12dp = 24px / 顶 padding 2dp = 4px）
        val viewportPx = ((540f - 52f - 6.5f - 30f - 8f - 38f) * 2f).toInt()
        assertEquals("结果区视口 405.5 设计 dp = 811px", 811, viewportPx)
        val overlayPx = (178f * 2f).toInt()
        val clearancePx = (12f * 2f).toInt()
        val padTopPx = 2 * 2
        val overlayTopPx = viewportPx - overlayPx
        for (blockPx in listOf(340, 360, 380, 400, 420)) {
            val margin = noResultOverlayTopMarginPx(viewportPx, overlayPx, clearancePx, padTopPx, blockPx)
            assertTrue("块高 $blockPx 时顶偏移 > 0（整体上移）", margin > 0)
            assertTrue(
                "块底 + 12dp 余量 ≤ 浮层上沿（块高 $blockPx / margin $margin）",
                padTopPx + margin + blockPx + clearancePx <= overlayTopPx,
            )
        }
        val margin = noResultOverlayTopMarginPx(viewportPx, overlayPx, clearancePx, padTopPx, 380)
        assertTrue("典型块高 380px → 顶偏移 $margin px > 0", margin > 0)
        // 「换词建议」标题位于块底上方（chips 行 54 + 间距 16 = 70px），故远在浮层上沿之上 ≥12 设计 dp
        val hintBottomPx = padTopPx + margin + (380 - 70)
        assertTrue(
            "「换词建议」标题底 $hintBottomPx ≤ 浮层上沿 $overlayTopPx − 余量 $clearancePx",
            hintBottomPx <= overlayTopPx - clearancePx,
        )
        // 未测量 / 超高块：回 0（顶对齐，不产生负边距）
        assertEquals(0, noResultOverlayTopMarginPx(viewportPx, overlayPx, clearancePx, padTopPx, 0))
        assertEquals(0, noResultOverlayTopMarginPx(viewportPx, overlayPx, clearancePx, padTopPx, 500))
    }

    /**
     * vc32（G-02）：搜索落地首屏模型 —— 热词收成单行 10 个（按 880 宽放得下）、磁贴 78 设计 dp（两行名完整），
     * 首屏未滚动时「叁 最近在看」大图卡（含摘要 2 行 + 看做法 / 收藏）完整显示在底部提示条之上。
     */
    @Test
    fun searchLandingFirstScreenFitsRecentCardAboveHintBar() {
        val viewport = searchLandingViewportHeightDp()
        val firstScreen = searchLandingFirstScreenHeightDp()
        assertEquals("可用视口 405.5 设计 dp（540−52−6.5−30−8−38）", 405.5f, viewport, 0.01f)
        assertTrue("落地首屏内容底 $firstScreen ≤ 可用视口 $viewport", firstScreen <= viewport)
        assertTrue("大图卡底距内容区底留 ≥ 2 设计 dp（实际 ${viewport - firstScreen}）", viewport - firstScreen >= 2f)
        assertEquals("首屏模型常量合计 390 设计 dp", 390f, firstScreen, 0.01f)

        // 单行 10 个热词按 880 设计 dp 宽放得下（12sp 字宽按 12dp/字 + 左右 11dp padding + 8dp 间距估算）
        val hotWords = repo.hotKeywords().map { it.keyword }.filter { it.isNotBlank() }.distinct().take(10)
        assertEquals("首屏单行 10 个热词", 10, hotWords.size)
        val totalWidth = hotWords.sumOf { (it.length * 12f + 22f).toDouble() }.toFloat() + (hotWords.size - 1) * 8f
        assertTrue("10 个热词 chip 单行宽 $totalWidth ≤ 880 设计 dp", totalWidth <= 880f)

        val search = searchSource()
        assertTrue(
            "热词单行常量 10×1",
            search.contains("const val HOT_PER_ROW = 10") && search.contains("const val HOT_ROWS = 1") &&
                search.contains("const val HOT_KEYWORD_COUNT = HOT_PER_ROW * HOT_ROWS"),
        )
        assertTrue("栏头计数 = 实际渲染 hotWords.size", search.contains("sectionHead(\"贰\", \"热门搜索\", \"大家都在找 · 点一下直接搜\", \"\${hotWords.size} 个热词\")"))
        // 磁贴预算精确等于 78（两行名称 30 仍完整不裁；vc31 的件数间距 2 保留）
        assertTrue(
            "磁贴预算 2+28+1+30+2+13+2 = 78",
            search.contains("const val TILE_HEIGHT_DP = 78f") && search.contains("const val TILE_ICON_DP = 28f") &&
                search.contains("const val TILE_NAME_HEIGHT_DP = 30f") && search.contains("const val TILE_COUNT_TOP_DP = 2f"),
        )
        // 落地布局与模型同源（区块间距走 LANDING_* 常量，最近大卡 top = LANDING_BLOCK_TOP_GAP_DP）
        assertTrue(
            "磁贴块 / 热词块 / 最近大卡走统一 LANDING_* 间距",
            search.contains("linearParams(top = LANDING_BLOCK_TOP_GAP_DP, bottom = LANDING_BLOCK_BOTTOM_GAP_DP)") &&
                search.contains("linearParams(height = dp(RECENT_CARD_HEIGHT_DP), top = LANDING_BLOCK_TOP_GAP_DP)") &&
                search.contains("top = LANDING_SECTION_HEAD_TOP_DP"),
        )
        // 大图卡内含摘要 2 行，去掉独立按钮，整卡直接 OK 进详情
        val recentStart = search.indexOf("private fun buildRecentCard(")
        val recentEnd = search.indexOf("private fun buildExactResult(")
        assertTrue(recentStart in 0 until recentEnd)
        val recentBlock = search.substring(recentStart, recentEnd)
        assertTrue("最近大卡摘要 2 行", recentBlock.contains("maxLines = 2") && recentBlock.contains("DetailContent.summary(recipe)"))
        assertFalse("最近大卡不再含看做法/收藏独立按钮", recentBlock.contains("primaryLabel(\"看做法\")") || recentBlock.contains("ghostLabel(favText)"))
        assertTrue("最近大卡整卡点击进详情", recentBlock.contains("setOnClickListener { openDetail(recipe) }"))
        assertTrue("最近大卡高 184 设计 dp", search.contains("const val RECENT_CARD_HEIGHT_DP = 184f"))
    }

    /**
     * vc32（G-08）：精确命中（红烧鱼）下方「其他相关」按查询前 2 字字头检索除精确项外的其它菜，
     * 副标「同一字头『红烧』的其它做法」与列表语义一致；拼音 / 英文无字头退回完整查询语义。
     */
    @Test
    fun searchExactRelatedUsesHeadQueryAndSemanticSubtitle() {
        assertEquals("红烧", SearchQueries.relatedHead("红烧鱼"))
        assertEquals("拔丝", SearchQueries.relatedHead("  拔丝土豆 "))
        assertNull("纯 ASCII / 拼音查询不取字头", SearchQueries.relatedHead("Mojito莫吉托"))
        assertNull("不足 2 字不取字头", SearchQueries.relatedHead("x"))

        val fishHits = SearchQueries.search(repo, "红烧鱼")
        val exact = SearchQueries.exactRecipeMatch("红烧鱼", fishHits)
        assertEquals("红烧鱼", exact?.entry?.name)
        val related = SearchQueries.relatedHits(repo, "红烧鱼", exact!!, fishHits)
        assertEquals("红烧字头其它做法 10 道（11 道红烧 − 精确项）", 10, related.size)
        assertTrue("排除精确项本身", related.none { it.entry.uid == exact.entry.uid })
        assertTrue("列表全部为红烧字头其它菜", related.all { it.entry.name.contains("红烧") })
        assertTrue(
            "含红烧鲤鱼 / 红烧鸡翅 / 红烧猪蹄 / 红烧茄子 / 红烧冬瓜",
            listOf("红烧鲤鱼", "红烧鸡翅", "红烧猪蹄", "红烧茄子", "红烧冬瓜").all { name ->
                related.any { it.entry.name == name }
            } && related.any { it.entry.name == "红烧鱼头" },
        )
        assertEquals("副标与列表同源", "同一字头「红烧」的其它做法", SearchQueries.relatedSubtitle("红烧鱼"))

        // 无字头（英文 / 拼音）：保留完整查询语义，排除精确项后为空 → 不显示「其他相关」
        val mojitoHits = SearchQueries.search(repo, "Mojito莫吉托")
        val mojitoExact = SearchQueries.exactRecipeMatch("Mojito莫吉托", mojitoHits)
        assertEquals("Mojito莫吉托", mojitoExact?.entry?.name)
        assertTrue(
            "唯一命中的英文菜无其他相关",
            SearchQueries.relatedHits(repo, "Mojito莫吉托", mojitoExact!!, mojitoHits).isEmpty(),
        )
        assertEquals("名称含「Mojito莫吉托」的其它做法", SearchQueries.relatedSubtitle("Mojito莫吉托"))

        val search = searchSource()
        assertTrue("buildExactResult 走 SearchQueries.relatedHits", search.contains("val rest = SearchQueries.relatedHits(repo, query, exact, hits)"))
        assertTrue("副标走 SearchQueries.relatedSubtitle", search.contains("sectionHead(\"壹\", \"其他相关\", SearchQueries.relatedSubtitle(query), \"共 \${rest.size} 道\")"))
        assertTrue("仍为 3 列网格 + ↓ 继续浏览", search.contains("rest.chunked(GRID_COLUMNS)") && search.contains("按下 ↓ 继续浏览"))
    }

    /** vc32（G-07）：无结果空态副文案系统无衬线（t_2 13 设计 sp），不再用 ZCOOL；标题宋体 + 印章 + chips 保留。 */
    @Test
    fun searchNoResultSubtitleUsesSystemSansNotTagline() {
        val search = searchSource()
        val start = search.indexOf("private fun buildNoResult(")
        val end = search.indexOf("private fun refreshNoResultAvoidance()")
        assertTrue(start in 0 until end)
        val block = search.substring(start, end)
        assertTrue("副文案 13 设计 sp / t_2", search.contains("const val NO_RESULT_SUB_SP = 13f") &&
            block.contains("textView(\"没找到这道菜，换个菜名或首字母再试试\", NO_RESULT_SUB_SP, color(R.color.t_2)"))
        assertFalse("空态不再用 Fonts.tagline（ZCOOL）", block.contains("typeface = Fonts.tagline("))
        assertFalse("空态不再出现 Fonts.tagline 调用", search.contains("textView(\"没找到这道菜，换个菜名或首字母再试试\", NO_RESULT_SUB_SP, color(R.color.t_2), minSp = 11f).apply {\n                typeface"))
        assertTrue("宋体标题保留", block.contains("textView(\"没有找到「\${query.trim()}」\", NO_RESULT_TITLE_SP") &&
            block.contains("Fonts.serifSemiBold(this@SearchActivity)"))
        assertTrue("印章 + 换词 chips 保留", block.contains("R.drawable.seal_shi") && block.contains("TAG_SUGGESTION") &&
            block.contains("SearchQueries.noResultSuggestions("))
    }

    /** vc32（G-15d）：放大镜常显、光标仅可输入 / 聚焦时显示、候选双色 Spannable、结果区底部 10 设计 dp 纸底渐隐。 */
    @Test
    fun searchDetailsCoverMagnifierCursorDualColorAndBottomFade() {
        val search = searchSource()
        // ① 放大镜图标（未聚焦也显示）+ 光标门控
        assertTrue("输入条放大镜常显", search.contains("setImageResource(R.drawable.ic_nav_search)"))
        assertFalse("未聚焦 / 未输入不显示光标", inputCursorVisible(overlayOpen = false, inputFocused = false))
        assertTrue("聚焦输入条显示光标", inputCursorVisible(overlayOpen = false, inputFocused = true))
        assertTrue("浮层打字显示光标", inputCursorVisible(overlayOpen = true, inputFocused = false))
        assertTrue("活动侧光标判定走 inputCursorVisible", search.contains("val cursor = inputCursorVisible(overlayOpen, focused != null && isInside(focused, inputBar))"))
        assertTrue("光标显示受 inputCursorVisible 字段控制", search.contains("private var inputCursorVisible = false") &&
            search.contains("if (inputCursorVisible) \"▏\$PLACEHOLDER_INPUT\" else PLACEHOLDER_INPUT") &&
            search.contains("if (inputCursorVisible) query + \"▏\" else query"))
        // ② 候选行双色 Spannable：前缀 t_1 + 粗体，补全 t_3
        val candStart = search.indexOf("private fun buildCandidateChip(")
        val candEnd = search.indexOf("private fun adoptCandidate(")
        assertTrue(candStart in 0 until candEnd)
        val candBlock = search.substring(candStart, candEnd)
        assertTrue("前缀 t_1 + StyleSpan BOLD", candBlock.contains("ForegroundColorSpan(color(R.color.t_1))") &&
            candBlock.contains("StyleSpan(android.graphics.Typeface.BOLD)"))
        assertTrue("补全灰 t_3", candBlock.contains("ForegroundColorSpan(color(R.color.t_3))"))
        // ③ 结果列表底部 10 设计 dp 纸底渐隐（复用 FocusableScrollView viewportFade）
        assertTrue("渐隐常量 10 设计 dp", search.contains("const val RESULT_BOTTOM_FADE_DP = 10f"))
        assertTrue("resultsScroll 开启 viewportFade 10dp + bg_0 纸底", search.contains("viewportFadeHeightDp = RESULT_BOTTOM_FADE_DP") &&
            search.contains("viewportFadeColor = color(R.color.bg_0)"))
    }

    /**
     * vc38 修复（vc37 自检 M-01 / L-01 / L-02）：
     * - M-01：搜索落地「最近在看」整卡 ←/→ 原地（显式 nextFocusLeftId / RightId 指向自身，不跳顶栏「设置」齿轮）；
     * - L-01：滚动容器在视口底部渐隐之上复绘聚焦卡片焦点环（环底边 / 底部圆角不被纸底渐隐洗淡）；
     * - L-02：最近卡整卡 contentDescription「最近在看，{菜名}，约 X 分钟，按 OK 打开」。
     */
    @Test
    fun vc38SearchRecentCardFocusClipAndAccessibilityFixes() {
        val search = searchSource()
        // M-01：wireLandingFocus 给最近卡补 left / right 自指（同 up / down 写法）
        val wireStart = search.indexOf("private fun wireLandingFocus(")
        val wireEnd = search.indexOf("private fun kickerRow(")
        assertTrue(wireStart in 0 until wireEnd)
        val wire = search.substring(wireStart, wireEnd)
        assertTrue(
            "M-01：最近卡 ←/→ 原地（nextFocusLeftId / nextFocusRightId 指向自身，不跳顶栏设置齿轮）",
            wire.contains("card.nextFocusLeftId = card.id") && wire.contains("card.nextFocusRightId = card.id"),
        )
        assertTrue(
            "M-01：↑ 回热词 / ↓ 原地保留",
            wire.contains("card.nextFocusUpId = landingChips.firstOrNull()") && wire.contains("card.nextFocusDownId = card.id"),
        )
        // L-02：整卡 contentDescription 走纯函数（菜名 + 时长 + 按 OK 打开；缺时长省略该段）
        assertEquals("最近在看，小龙虾，约 45 分钟，按 OK 打开", recentCardDescription("小龙虾", "约 45 分钟"))
        assertEquals("最近在看，红烧鱼，按 OK 打开", recentCardDescription(" 红烧鱼 ", null))
        assertEquals("最近在看，红烧鱼，按 OK 打开", recentCardDescription("红烧鱼", "  "))
        val recentStart = search.indexOf("private fun buildRecentCard(")
        val recentEnd = search.indexOf("private fun buildExactResult(")
        assertTrue(recentStart in 0 until recentEnd)
        val recentBlock = search.substring(recentStart, recentEnd)
        assertTrue(
            "L-02：最近卡设 contentDescription（菜名 + 时长由 DetailContent.facts 取）",
            recentBlock.contains("contentDescription = recentCardDescription(recipe.name, DetailContent.facts(recipe).time)"),
        )
        // L-01：渐隐之上复绘聚焦卡片焦点环（环底边 / 底部圆角不被洗淡）
        val uiDir = File(File(appMainDir(), "java"), "com/yexingyu/howtocook/tv/ui")
        val scroll = File(uiDir, "FocusableScrollView.kt").readText(Charsets.UTF_8)
        val cardView = File(uiDir, "FocusableCardView.kt").readText(Charsets.UTF_8)
        assertTrue("L-01：卡片提供焦点环 overlay 复绘入口", cardView.contains("fun drawFocusRingOverlay(canvas: Canvas)"))
        assertTrue(
            "L-01：渐隐之后复绘聚焦卡片环（drawFocusedCardRingAboveFade + ringCard.drawFocusRingOverlay）",
            scroll.contains("if (fadePx > 0f || topFadePx > 0f) drawFocusedCardRingAboveFade(canvas)") &&
                scroll.contains("private fun drawFocusedCardRingAboveFade(canvas: Canvas)") &&
                scroll.contains("ringCard.drawFocusRingOverlay(canvas)"),
        )
        assertTrue(
            "L-01：子 View 焦点变化重绘 overlay（requestChildFocus / clearChildFocus）",
            scroll.contains("override fun requestChildFocus(") && scroll.contains("override fun clearChildFocus("),
        )
        assertTrue(
            "L-01：结果列表底渐隐开关保持（不改结果列表表现）",
            search.contains("viewportFadeHeightDp = RESULT_BOTTOM_FADE_DP") &&
                search.contains("const val RESULT_BOTTOM_FADE_DP = 10f"),
        )
    }

    /**
     * vc39 修复（搜索候选选中后：收起键盘 + 焦点移到中间对应菜品卡）：
     * - 候选 OK / 触摸采用 → 写入候选词并刷新精确搜索 → 立即收浮层（overlayOpen=false / overlayHost GONE /
     *   结果区恢复可聚焦），且采用路径不把焦点抢回细输入条（focusInput = false）；
     * - 焦点自动落中间结果区：精确命中大卡（resultPrimaryView）优先，其次第一条模糊 / 相关行卡（resultViews），
     *   最后空态换词建议等可聚焦项（firstFocusableIn）；立即请求一次 + post 到布局完成后兜底校正焦点 / 滚动，
     *   并用 requestFocusFromTouch 让触控路径也回到 TV 焦点模型且焦点环可见；
     * - hint 随真实焦点切回结果区（BIG_CARD / RESULT），不再停在候选「OK 采用」；
     * - 回归：输入条 OK / 点击才再次开浮层；↑/↓/BACK 在结果区不重开键盘；候选随输入实时更新后仍可选。
     */
    @Test
    fun vc39CandidateAdoptClosesOverlayAndFocusesResultCard() {
        val search = searchSource()
        val adoptStart = search.indexOf("private fun adoptCandidate(")
        val adoptEnd = search.indexOf("private fun focusFirstResultAfterAdopt(")
        assertTrue(adoptStart in 0 until adoptEnd)
        val adopt = search.substring(adoptStart, adoptEnd)
        assertTrue("候选采用先把候选词写入输入框", adopt.contains("input.set(cand.word)"))
        assertTrue(
            "采用后先收浮层且不抢回细输入条（focusInput = false）",
            adopt.contains("if (overlayOpen) {\n            closeOverlay(focusContent = false, focusInput = false)\n        }"),
        )
        assertTrue("采用后触发精确搜索 refreshResults()", adopt.contains("refreshResults()"))
        assertTrue("采用后焦点落中间结果区首项", adopt.contains("focusFirstResultAfterAdopt()"))
        assertFalse(
            "采用后焦点不再留在已隐藏的候选 chip 列",
            adopt.contains("candidateRow.getChildAt(") || adopt.contains("focusInputBar()"),
        )
        assertTrue("候选 OK（D-pad）与触摸点击共用 adoptCandidate", search.contains("setOnClickListener { adoptCandidate(index) }") &&
            search.contains("adoptCandidate(index)"))

        // closeOverlay：状态同步（overlayOpen / overlayHost / 结果区可聚焦）+ 默认路径不变
        val closeStart = search.indexOf("private fun closeOverlay(")
        val closeEnd = search.indexOf("private fun rebuildCandidates(")
        assertTrue(closeStart in 0 until closeEnd)
        val close = search.substring(closeStart, closeEnd)
        assertTrue(
            "关浮层同步键盘态：overlayOpen=false / overlayHost GONE / 结果区恢复可聚焦",
            close.contains("overlayOpen = false") && close.contains("overlayHost.visibility = View.GONE") &&
                close.contains("resultsScroll.descendantFocusability = ViewGroup.FOCUS_BEFORE_DESCENDANTS"),
        )
        assertTrue(
            "默认 focusInput = true：BACK / 收起键 / 底行 ↓ 仍回细输入条 / 内容首项",
            close.contains("private fun closeOverlay(focusContent: Boolean, focusInput: Boolean = true)") &&
                close.contains("if (focusContent) {\n            focusContentFirst()\n        } else if (focusInput) {\n            focusInputBar()\n        }"),
        )
        assertTrue("关浮层恢复空态避让（结果区完整高度不被键盘遮挡）", close.contains("refreshNoResultAvoidance()"))
        assertTrue("关浮层后 hint 按当前焦点同步", close.contains("updateHintBar(currentFocus)"))

        // focusFirstResultAfterAdopt：立即请求 + post 布局完成兜底 + ensure 可见 + hint 同步
        val focusStart = search.indexOf("private fun focusFirstResultAfterAdopt(")
        val focusEnd = search.indexOf("private fun firstResultFocusTarget(")
        assertTrue(focusStart in 0 until focusEnd)
        val focus = search.substring(focusStart, focusEnd)
        assertTrue("立即请求一次结果首项焦点（requestFocusFromTouch：触控路径同样落 TV 焦点）",
            focus.contains("immediate.requestFocusFromTouch()"))
        assertTrue(
            "post 到布局完成后兜底请求焦点（防浮层收起 / 新卡 attach 期间丢焦点）",
            focus.contains("root.post {") && focus.contains("firstResultFocusTarget()?.requestFocusFromTouch()"),
        )
        assertTrue("落焦后按真实可视区校正滚动", focus.contains("ensureResultRowVisible(target)"))
        assertTrue("同步结果区 hint", focus.contains("updateHintBar(currentFocus)"))
        assertTrue("浮层若被重新打开则不抢焦点", focus.contains("if (overlayOpen) return@post"))
        assertTrue("无结果可聚焦项时兜底回细输入条", focus.contains("focusInputBar()"))

        // firstResultFocusTarget：精确大卡 → 模糊 / 相关首行卡 → 空态换词建议
        val targetEnd = search.indexOf("// ---------------------------------------------------------------- 搜索状态 / 结果")
        assertTrue(focusEnd in 0 until targetEnd)
        val target = search.substring(focusEnd, targetEnd)
        assertTrue("精确命中大图卡优先（resultPrimaryView）", target.contains("resultPrimaryView"))
        assertTrue("其次第一条模糊 / 相关行卡（resultViews）", target.contains("resultViews.firstOrNull"))
        assertTrue("最后空态换词建议等可聚焦项", target.contains("firstFocusableIn(resultsColumn)"))

        // 结果态记录 / 重置主焦点项
        assertTrue("buildExactResult 记录精确命中大卡为 resultPrimaryView", search.contains("resultPrimaryView = big"))
        assertTrue(
            "落地 / 模糊 / 无结果态重置 resultPrimaryView",
            Regex("resultPrimaryView = null").findAll(search).count() >= 3,
        )
        assertTrue("字段声明 resultPrimaryView", search.contains("private var resultPrimaryView: View? = null"))

        // hint 切回结果区：大卡 / 行卡提示不含「OK 采用」
        assertTrue(SearchHintPolicy.hintLine(SearchFocusTarget.BIG_CARD).startsWith("OK 看做法"))
        assertTrue(SearchHintPolicy.hintLine(SearchFocusTarget.BIG_CARD).contains("BACK 返回"))
        assertTrue(SearchHintPolicy.hintLine(SearchFocusTarget.RESULT).startsWith("OK 打开"))
        assertFalse("大卡 hint 不再出现「采用」", SearchHintPolicy.hintLine(SearchFocusTarget.BIG_CARD).contains("采用"))
        assertFalse("行卡 hint 不再出现「采用」", SearchHintPolicy.hintLine(SearchFocusTarget.RESULT).contains("采用"))
        assertTrue("hint 随真实焦点变化刷新（全局焦点监听）", search.contains("updateHintBar(newFocus)"))
        assertTrue("浮层关闭时 focusTargetOf 按 overlayOpen 判定，隐藏候选不再算 CANDIDATE",
            search.contains("val inOverlay = overlayOpen && isInside(view, overlayHost)") &&
                search.contains("val inCandidate = inOverlay && isInside(view, candidateRow)"))

        // 回归：输入条 OK / 点击才再次开浮层；结果区 ↑/↓/BACK 不重开键盘；候选实时更新仍可选
        assertTrue("输入条 OK / 点击才再次开浮层",
            search.contains("if (overlayOpen) focusFirstOverlayTarget() else openOverlay()") &&
                search.contains("setOnClickListener { openOverlay() }"))
        assertTrue("结果卡 OK 进详情（onClick 未改）", search.contains("setOnClickListener { openDetail(recipe) }") ||
            search.contains("setOnClickListener { openDetail(hit.recipe) }"))
        assertTrue("结果区 BACK 走 SearchBackPolicy（非重开键盘）", search.contains("SearchBackPolicy.onBack(zoneOf(currentFocus))"))
        assertTrue("候选随输入实时更新仍可选择（handleKey → refreshResults → rebuildCandidates）",
            search.contains("private fun handleKey(key: QwertyKey)") && search.contains("if (overlayOpen) rebuildCandidates()"))
        val handleStart = search.indexOf("private fun handleKey(key: QwertyKey)")
        val handleEnd = search.indexOf("private fun handleLetterKeyNav(")
        assertTrue(handleStart in 0 until handleEnd)
        val handle = search.substring(handleStart, handleEnd)
        assertTrue("输入字母 / 删除 / 清空后刷新结果与候选", handle.contains("refreshResults()"))
    }

    private fun appMainDir(): File {
        val candidates = listOf(
            File("src/main"),
            File("app/src/main"),
            File(System.getProperty("user.dir") ?: ".", "src/main"),
            File(System.getProperty("user.dir") ?: ".", "app/src/main"),
        )
        return candidates.firstOrNull { File(it, "AndroidManifest.xml").isFile }
            ?: error("找不到 app/src/main（cwd=${System.getProperty("user.dir")}）")
    }
}
