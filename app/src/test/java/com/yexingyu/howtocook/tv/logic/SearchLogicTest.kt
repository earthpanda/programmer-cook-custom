package com.yexingyu.howtocook.tv.logic

import com.yexingyu.howtocook.tv.data.DirectoryAssetSource
import com.yexingyu.howtocook.tv.data.MatchField
import com.yexingyu.howtocook.tv.data.RecipeRepository
import com.yexingyu.howtocook.tv.data.RecipeRepositoryTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

/**
 * 0.2.7 搜索单测：26 键 QWERTY 键盘布局 / 方向键目标、输入缓冲、BACK 焦点语义，
 * 以及「首字母 / 全拼 / 精确」自动识别的搜索命中与排序（`hsr` → 红烧肉系列、`hongshaorou` 精确排最前、
 * 完整菜名精确、全拼前缀 `hongshao`、英文查询 `mala` / `Mojito`）。
 */
class SearchLogicTest {

    private lateinit var repo: RecipeRepository

    @Before
    fun setUp() {
        repo = RecipeRepository(DirectoryAssetSource(RecipeRepositoryTest.assetsRoot()))
    }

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
        assertEquals(setOf(QwertyKeyKind.LETTER, QwertyKeyKind.SPACE, QwertyKeyKind.DELETE, QwertyKeyKind.CLEAR), QwertyKeyboard.allKeys.map { it.kind }.toSet())
    }

    @Test
    fun qwertyKeyboardDirectionTargetsCoverAllEdges() {
        fun key(label: String): QwertyKey = QwertyKeyboard.allKeys.first { it.label == label }

        // 位置
        assertEquals(0 to 0, QwertyKeyboard.positionOf(key("Q")))
        assertEquals(0 to 9, QwertyKeyboard.positionOf(key("P")))
        assertEquals(1 to 0, QwertyKeyboard.positionOf(key("A")))
        assertEquals(2 to 6, QwertyKeyboard.positionOf(key("M")))
        assertEquals(3 to 0, QwertyKeyboard.positionOf(key("空格")))
        assertEquals(3 to 2, QwertyKeyboard.positionOf(key("清空")))
        assertEquals(key("M"), QwertyKeyboard.keyAt(2, 6))
        assertEquals(key("空格"), QwertyKeyboard.keyAt(3, 0))
        assertEquals(null, QwertyKeyboard.keyAt(9, 0))

        // ↑：最上行返回 null（去上方结果 / 热门区）；功能行 → 第三行同列（空格→Z、删除→X、清空→C）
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

        // ← / →：行内移动；行首 / 行尾返回 null（Activity 原地停住；v0.3.1 起键盘区无行尾热门词 chip）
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

    /**
     * v0.3.1 键盘「阶梯对称式」居中置底（QwertyLayout 纯函数）：
     * 字母三行 10/9/7 每行以屏幕中心线（x=480 设计 dp）为轴水平居中，等价传统 QWERTY 阶梯缩进
     * （第 2 行 35.5、第 3 行 106.5 = (maxRowKeys - rowKeys)/2 × (keyW + gap)）；功能行同样居中；
     * 整块键盘居中于屏幕底部（左缘 127.5、右缘 832.5），两侧留白远大于焦点环外扩 + 1.05× 放大需求。
     */
    @Test
    fun qwertyKeyboardRowsAreCenteredSymmetricStaircase() {
        assertEquals(listOf(10, 9, 7, 3), QwertyLayout.ROW_KEY_COUNTS)
        assertEquals(10, QwertyLayout.MAX_LETTER_KEYS)
        // 键宽 / 键距 / 键高 / 行距 / 功能键宽与旧版一致
        assertEquals(66f, QwertyLayout.KEY_WIDTH_DP)
        assertEquals(5f, QwertyLayout.KEY_GAP_DP)
        assertEquals(46f, QwertyLayout.KEY_HEIGHT_DP)
        assertEquals(5f, QwertyLayout.ROW_GAP_DP)
        assertEquals(210f, QwertyLayout.SPACE_KEY_WIDTH_DP)
        assertEquals(105f, QwertyLayout.FUNCTION_KEY_WIDTH_DP)
        // 行宽：705 / 634 / 492 / 430；最宽行 705（10 键）→ 整块键盘居中左缘 (960 − 705) / 2 = 127.5
        assertEquals(705f, QwertyLayout.rowWidthDp(0), 0.01f)
        assertEquals(9 * 66f + 8 * 5f, QwertyLayout.rowWidthDp(1), 0.01f)
        assertEquals(7 * 66f + 6 * 5f, QwertyLayout.rowWidthDp(2), 0.01f)
        assertEquals(210f + 105f + 105f + 2 * 5f, QwertyLayout.rowWidthDp(3), 0.01f)
        assertEquals(705f, QwertyLayout.maxRowWidthDp(), 0.01f)
        assertEquals(127.5f, QwertyLayout.keyboardLeftOnScreenDp(), 0.01f)
        // 阶梯缩进：第 1 行 0、第 2 行 35.5（半键）、第 3 行 106.5（再向内 1 键）；功能行居中缩进 137.5
        assertEquals(0f, QwertyLayout.rowLeftInsetDp(0), 0.01f)
        assertEquals(35.5f, QwertyLayout.rowLeftInsetDp(1), 0.01f)
        assertEquals(106.5f, QwertyLayout.rowLeftInsetDp(2), 0.01f)
        assertEquals(137.5f, QwertyLayout.rowLeftInsetDp(3), 0.01f)
        // 阶梯公式对照：(maxRowKeys − rowKeys) / 2 × (keyW + gap)
        for (r in 0..2) {
            val formula = (10 - QwertyLayout.ROW_KEY_COUNTS[r]) / 2f * (QwertyLayout.KEY_WIDTH_DP + QwertyLayout.KEY_GAP_DP)
            assertEquals("第 ${r + 1} 行缩进应等于半键阶梯公式", formula, QwertyLayout.letterRowInsetFormulaDp(r), 0.01f)
            assertEquals("第 ${r + 1} 行缩进应等于 (最宽行宽 − 本行宽)/2", formula, QwertyLayout.rowLeftInsetDp(r), 0.01f)
        }
        // 四行中点全部落在屏幕中心线 x = 480（左右对称、整体居中、不靠左）
        for (r in 0..3) {
            val width = QwertyLayout.rowWidthDp(r)
            assertEquals("第 ${r + 1} 行应在屏幕中心线", 480f, QwertyLayout.rowCenterOnScreenDp(r), 0.01f)
            assertEquals("第 ${r + 1} 行左缘", 480f - width / 2f, QwertyLayout.rowLeftOnScreenDp(r), 0.01f)
            assertEquals("第 ${r + 1} 行右缘", 480f + width / 2f, QwertyLayout.rowRightOnScreenDp(r), 0.01f)
        }
        // 字母三行等宽键 → 首末键中心也关于屏幕中心线对称（x' = 960 − x）；功能行键宽不等，只保证行盒居中
        for (r in 0..2) {
            val n = QwertyLayout.ROW_KEY_COUNTS[r]
            assertEquals(
                "第 ${r + 1} 行首末键中心应关于屏幕中心对称（x' = 960 − x）",
                QwertyLayout.DESIGN_SCREEN_WIDTH_DP - QwertyLayout.keyCenterOnScreenDp(r, 0),
                QwertyLayout.keyCenterOnScreenDp(r, n - 1),
                0.02f,
            )
        }
        // 第 1 行 Q 中心 160.5、P 中心 799.5；第 2 行 A 相对 Q 右移 35.5；第 3 行 Z 相对 Q 右移 106.5
        assertEquals(160.5f, QwertyLayout.keyCenterOnScreenDp(0, 0), 0.01f)
        assertEquals(799.5f, QwertyLayout.keyCenterOnScreenDp(0, 9), 0.01f)
        assertEquals(196f, QwertyLayout.keyCenterOnScreenDp(1, 0), 0.01f)
        assertEquals(267f, QwertyLayout.keyCenterOnScreenDp(2, 0), 0.01f)
        // 功能行（空格 210 / 删除 105 / 清空 105）居中：左缘 265、右缘 695
        assertEquals(265f, QwertyLayout.rowLeftOnScreenDp(3), 0.01f)
        assertEquals(695f, QwertyLayout.rowRightOnScreenDp(3), 0.01f)
        assertEquals(210f, QwertyLayout.keyWidthDp(QwertyKeyboard.functionKeys[0], 3), 0.01f)
        assertEquals(105f, QwertyLayout.keyWidthDp(QwertyKeyboard.functionKeys[1], 3), 0.01f)
        assertEquals(105f, QwertyLayout.keyWidthDp(QwertyKeyboard.functionKeys[2], 3), 0.01f)
        assertEquals(66f, QwertyLayout.keyWidthDp(QwertyKeyboard.rows[0][0], 0), 0.01f)
        // 焦点环余量：最宽行 705 ≤ 内容宽 864（960 − 2×48 安全边距）；键盘左缘 127.5 设计 dp 距屏幕边 ≥ 焦点环外扩(3)+放大(1.65)+余量
        val contentWidth = QwertyLayout.DESIGN_SCREEN_WIDTH_DP - 2 * 48f
        assertTrue("最宽行需在内容区内", QwertyLayout.maxRowWidthDp() <= contentWidth)
        assertTrue("键盘两侧需留 ≥ 8 设计 dp 焦点环余量", QwertyLayout.keyboardLeftOnScreenDp() >= 8f)
    }

    /** v0.3.1：键盘行尾热门词 chip 彻底删除（源码 0 残留）；热门搜索只在未输入（或无命中空态）时于上半屏显示。 */
    @Test
    fun keyboardHasNoTailChipsAndHotKeywordsOnlyInUpperHalf() {
        val tvRoot = File(File(appMainDir(), "java"), "com/yexingyu/howtocook/tv")
        val search = File(tvRoot, "SearchActivity.kt").readText(Charsets.UTF_8)
        val keyboard = File(File(tvRoot, "logic"), "QwertyKeyboard.kt").readText(Charsets.UTF_8)
        val queries = File(File(tvRoot, "logic"), "SearchQueries.kt").readText(Charsets.UTF_8)
        for (token in listOf("tailChip", "TailChip", "tailCounts", "chipsHolder", "hotCursor", "行尾热门词", "行尾空位", "行尾 chip")) {
            assertFalse("SearchActivity 不应再包含「$token」", search.contains(token))
            assertFalse("QwertyKeyboard 不应再包含「$token」", keyboard.contains(token))
        }
        assertFalse("SearchQueries 不应再提行尾热门词", queries.contains("行尾热门词") || queries.contains("行尾 chip") || queries.contains("tailChip"))

        // 键盘区只有按键：buildKeyboard 不得出现热门搜索 / chip
        val start = search.indexOf("private fun buildKeyboard()")
        val end = search.indexOf("private fun buildKeyView(")
        assertTrue("buildKeyboard 方法应存在", start in 0 until end)
        val buildKeyboardBody = search.substring(start, end)
        assertFalse("buildKeyboard 不得引用热门搜索", buildKeyboardBody.contains("hotKeywords"))
        assertFalse("buildKeyboard 不得创建 chip（Widgets.chip）", buildKeyboardBody.contains("Widgets.chip"))
        assertFalse("buildKeyboard 不得创建任何 chip 视图", buildKeyboardBody.contains(".chip("))
        assertTrue("每行宽 WRAP_CONTENT 交给外层居中", buildKeyboardBody.contains("ViewGroup.LayoutParams.WRAP_CONTENT"))
        assertTrue("键盘容器水平居中", search.contains("gravity = Gravity.CENTER_HORIZONTAL"))
        assertTrue("键盘几何走 QwertyLayout 纯函数", search.contains("QwertyLayout.keyWidthDp(key, rowIndex)"))
        assertTrue(search.contains("QwertyLayout.KEY_HEIGHT_DP") && search.contains("QwertyLayout.KEY_GAP_DP"))
        assertFalse("SearchActivity 不再自带旧键盘尺寸常量", search.contains("private const val KEY_WIDTH"))

        // 热门搜索只在上半屏：无输入（buildSuggestions）与无命中空态（buildResultList）各一处，互斥分支
        val suggestionsIdx = search.indexOf("private fun buildSuggestions()")
        val resultRowIdx = search.indexOf("private fun resultRow(")
        assertTrue(suggestionsIdx in 0 until resultRowIdx)
        val upperBuilders = search.substring(suggestionsIdx, resultRowIdx)
        assertEquals(
            "上半屏恰两处热门词渲染（无输入时 12 词 / 无命中空态 12 词）",
            2,
            Regex("addChipsFlow\\(resultsColumn, repo\\.hotKeywords\\(\\)").findAll(upperBuilders).count(),
        )
        assertEquals("热门搜索标题只出现一次（无输入时）", 1, Regex("textView\\(\"热门搜索\"").findAll(search).count())
        assertFalse("键盘构建（上半屏构建之前）不得引用热门搜索", search.substring(0, suggestionsIdx).contains("hotKeywords"))
        assertFalse("结果行之后不得再引用热门搜索", search.substring(resultRowIdx).contains("hotKeywords"))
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

    @Test
    fun searchInputBufferEditsLikeKeyboard() {
        val input = SearchInput()
        assertTrue(input.isEmpty)
        assertTrue(input.isBlank)

        // 字母键：大写追加
        input.appendLetter('h')
        input.appendLetter('s')
        input.appendLetter('r')
        assertEquals("HSR", input.value)

        // 删除
        input.delete()
        assertEquals("HS", input.value)

        // 空格：非空且末尾不是空格才追加（不产生开头 / 连续空格）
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
        assertEquals("", input.value) // 空串不追加开头空格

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

    @Test
    fun searchBackPolicyFocusZones() {
        assertEquals(SearchBackAction.FOCUS_KEYBOARD, SearchBackPolicy.onBack(SearchFocusZone.RESULT_OR_HOT))
        assertEquals(SearchBackAction.EXIT_SEARCH, SearchBackPolicy.onBack(SearchFocusZone.KEYBOARD))
        assertEquals(SearchBackAction.EXIT_SEARCH, SearchBackPolicy.onBack(SearchFocusZone.OTHER))
        // W4-15（update-20）：上半屏输入条归「结果区」→ BACK 先回键盘；返回按钮 / 无焦点 → 退出；键盘 → 退出
        assertEquals(
            SearchFocusZone.RESULT_OR_HOT,
            SearchBackPolicy.zoneFor(hasFocus = true, inKeyboard = false, inContentOrInput = true),
        )
        assertEquals(
            SearchBackAction.FOCUS_KEYBOARD,
            SearchBackPolicy.onBack(SearchBackPolicy.zoneFor(hasFocus = true, inKeyboard = false, inContentOrInput = true)),
        )
        assertEquals(
            SearchFocusZone.KEYBOARD,
            SearchBackPolicy.zoneFor(hasFocus = true, inKeyboard = true, inContentOrInput = false),
        )
        assertEquals(
            SearchFocusZone.OTHER,
            SearchBackPolicy.zoneFor(hasFocus = true, inKeyboard = false, inContentOrInput = false),
        )
        assertEquals(
            SearchBackAction.EXIT_SEARCH,
            SearchBackPolicy.onBack(SearchBackPolicy.zoneFor(hasFocus = true, inKeyboard = false, inContentOrInput = false)),
        )
        assertEquals(
            SearchFocusZone.OTHER,
            SearchBackPolicy.zoneFor(hasFocus = false, inKeyboard = true, inContentOrInput = true),
        )
    }

    // ------------------------------------------------------------ 搜索命中与排序

    @Test
    fun initialsSearchHitsHongShaoRouSeries() {
        // 首字母 hsr → 4 道红烧肉（菜名带前缀，首字母以 hsr 结尾），按命中质量 + 菜名长度排序
        val hits = repo.search("hsr")
        assertEquals(4, hits.size)
        assertTrue(hits.all { MatchField.INITIALS in it.matchedOn })
        assertTrue(hits.all { it.entry.name.endsWith("红烧肉") })
        assertEquals(
            setOf("简易红烧肉", "南派红烧肉", "徽派红烧肉", "湖南家常红烧肉"),
            hits.map { it.entry.name }.toSet(),
        )
        assertTrue(hits.all { SearchQueries.matchLabel(it) == "首字母" })
        // 同分按菜名长度：5 字的 3 道排在 7 字的「湖南家常红烧肉」前面
        assertEquals("湖南家常红烧肉", hits.last().entry.name)

        // 首字母全等 / 前缀 / 词尾 / 中段
        val bstd = repo.search("bstd")
        assertEquals("拔丝土豆", bstd.first().entry.name)
        assertEquals("首字母", SearchQueries.matchLabel(bstd.first()))
        assertEquals("鱼香肉丝", repo.search("yxrs").first().entry.name)
        assertEquals("西红柿炒鸡蛋", repo.search("scjd").first().entry.name) // 首字母词尾（xhscjd）

        // 大小写不敏感
        assertEquals(
            hits.map { it.entry.name },
            repo.search("HSR").map { it.entry.name },
        )
    }

    @Test
    fun exactFullPinyinAndFullNameRankFirst() {
        // 完整全拼 hongshaorou → 4 道红烧肉精确命中，排最前、标注「精确」
        val pinyinHits = repo.search("hongshaorou")
        assertEquals(4, pinyinHits.size)
        assertTrue(pinyinHits.all { MatchField.EXACT in it.matchedOn })
        assertTrue(pinyinHits.all { MatchField.PINYIN in it.matchedOn })
        assertTrue(pinyinHits.all { it.entry.name.endsWith("红烧肉") })
        assertTrue(pinyinHits.all { SearchQueries.matchLabel(it) == "精确" })

        // 完整菜名 红烧肉 → 同样 4 道精确命中
        val nameHits = repo.search("红烧肉")
        assertEquals(4, nameHits.size)
        assertTrue(nameHits.all { MatchField.EXACT in it.matchedOn && MatchField.NAME in it.matchedOn })
        assertTrue(nameHits.all { it.entry.name.endsWith("红烧肉") })
        assertTrue(nameHits.all { SearchQueries.matchLabel(it) == "精确" })

        // 完整菜名 = 某道菜本身 → 排第一且唯一
        val dish = repo.search("拔丝土豆")
        assertEquals(1, dish.size)
        assertEquals("拔丝土豆", dish.first().entry.name)
        assertEquals("精确", SearchQueries.matchLabel(dish.first()))

        // 完整全拼 = 某道菜本身（basitudou / xihongshichaojidan）
        val fullPinyin = repo.search("basitudou")
        assertEquals("拔丝土豆", fullPinyin.first().entry.name)
        assertTrue(MatchField.EXACT in fullPinyin.first().matchedOn)
        assertEquals("精确", SearchQueries.matchLabel(fullPinyin.first()))
        val tomatoEgg = repo.search("xihongshichaojidan")
        assertEquals("西红柿炒鸡蛋", tomatoEgg.first().entry.name)
        assertTrue(MatchField.EXACT in tomatoEgg.first().matchedOn)

        // 完整菜名（前缀包含）精确项排在普通菜名包含项之前：红烧鱼（精确）> 红烧鱼头（菜名）
        val fish = repo.search("红烧鱼")
        assertEquals("红烧鱼", fish.first().entry.name)
        assertTrue(MatchField.EXACT in fish.first().matchedOn)
        assertTrue(fish.any { it.entry.name == "红烧鱼头" && MatchField.NAME in it.matchedOn && MatchField.EXACT !in it.matchedOn })
        assertTrue(fish.indexOfFirst { it.entry.name == "红烧鱼" } < fish.indexOfFirst { it.entry.name == "红烧鱼头" })
    }

    @Test
    fun fullPinyinPrefixAndEnglishQueries() {
        // 全拼前缀 hongshao：11 道红烧 * 全部命中（前缀全拼 + 中段全拼），标注「全拼」
        val hongshao = repo.search("hongshao")
        assertTrue(hongshao.isNotEmpty())
        assertTrue(hongshao.all { it.entry.name.contains("红烧") })
        assertTrue(hongshao.any { MatchField.PINYIN in it.matchedOn })
        assertTrue(hongshao.all { SearchQueries.matchLabel(it) == "全拼" })
        assertEquals("红烧鱼", hongshao.first().entry.name) // pinyin 前缀（hongshaoyu）排在 简易红烧肉（中段）前

        // 英文拼音前缀：mala → 麻辣香锅 / 麻辣减脂荞麦面；mapo → 麻婆豆腐
        val mala = repo.search("mala")
        assertEquals("麻辣香锅", mala.first().entry.name)
        assertTrue(mala.all { MatchField.PINYIN in it.matchedOn })
        assertTrue(mala.all { SearchQueries.matchLabel(it) == "全拼" })
        assertEquals("麻婆豆腐", repo.search("mapo").first().entry.name)

        // 菜名里带英文：Mojito（大小写等价）→ Mojito莫吉托，标注「菜名」
        val mojito = repo.search("Mojito")
        assertEquals(1, mojito.size)
        assertEquals("Mojito莫吉托", mojito.first().entry.name)
        assertTrue(MatchField.NAME in mojito.first().matchedOn)
        assertEquals("菜名", SearchQueries.matchLabel(mojito.first()))
        assertEquals("Mojito莫吉托", repo.search("mojito").first().entry.name)
        // 完整菜名（含中文）→ 精确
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

        // 纯数字查询不再有旧数字键盘的特殊匹配：只可能走正文兜底（内容命中）
        val digits = repo.search("2783")
        assertTrue(digits.all { it.matchedOn == setOf(MatchField.SEARCH_TEXT) })
        assertTrue(repo.search("474").all { it.matchedOn == setOf(MatchField.SEARCH_TEXT) })
        // 纯数字绝不会命中首字母 / 全拼 / 精确这类拼音字段
        assertTrue(repo.search("47477").none { MatchField.INITIALS in it.matchedOn || MatchField.PINYIN in it.matchedOn || MatchField.EXACT in it.matchedOn })
    }

    @Test
    fun searchQueriesHandlesMultiTokenCaseAndEmpty() {
        assertTrue(SearchQueries.search(repo, "").isEmpty())
        assertTrue(SearchQueries.search(repo, "   ").isEmpty())

        val single = SearchQueries.search(repo, "hsr")
        assertTrue(single.any { it.entry.name == "徽派红烧肉" })

        // 多词按空格 AND 求交：hong shao rou → 4 道红烧肉；大小写等价
        val multi = SearchQueries.search(repo, "hong shao rou")
        assertEquals(4, multi.size)
        assertTrue(multi.all { it.entry.name.endsWith("红烧肉") })
        assertEquals(
            multi.map { it.entry.name }.toSet(),
            SearchQueries.search(repo, "HONG SHAO ROU").map { it.entry.name }.toSet(),
        )
        // 中文多词同样 AND：红烧 肉
        val chineseMulti = SearchQueries.search(repo, "红烧 肉")
        assertTrue(chineseMulti.isNotEmpty())
        assertTrue(chineseMulti.all { it.entry.name.contains("红烧") && it.entry.name.contains("肉") })
    }

    @Test
    fun matchLabelReflectsMatchedField() {
        // 「精确」：完整全拼 / 完整菜名 / 整词结尾
        assertEquals("精确", SearchQueries.matchLabel(repo.search("hongshaorou").first()))
        assertEquals("精确", SearchQueries.matchLabel(repo.search("红烧肉").first()))
        assertEquals("精确", SearchQueries.matchLabel(repo.search("拔丝土豆").first()))
        // 「首字母」
        val initialsHit = repo.search("hsr").first { it.entry.name == "徽派红烧肉" }
        assertEquals("首字母", SearchQueries.matchLabel(initialsHit))
        // 「全拼」
        assertEquals("全拼", SearchQueries.matchLabel(repo.search("hongshao").first()))
        // 「菜名」/「原料」（0.2.9 W4-16：小标不再出现「食材」字样）
        assertEquals("菜名", SearchQueries.matchLabel(repo.search("红烧").first()))
        val ingredientHit = repo.search("鸡蛋")
            .first { MatchField.INGREDIENT in it.matchedOn && MatchField.NAME !in it.matchedOn }
        assertEquals("原料", SearchQueries.matchLabel(ingredientHit))
        // 所有搜索页结果小标都落在约定集合里（只标搜索方式 / 原料 / 厨具 / 标签 / 内容，无「食材」）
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
}
