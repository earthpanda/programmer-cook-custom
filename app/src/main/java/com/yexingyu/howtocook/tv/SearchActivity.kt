package com.yexingyu.howtocook.tv

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.lifecycle.lifecycleScope
import com.yexingyu.howtocook.tv.data.PlaceholderPaletteMap
import com.yexingyu.howtocook.tv.data.SearchHit
import com.yexingyu.howtocook.tv.logic.QwertyKey
import com.yexingyu.howtocook.tv.logic.RecipeFilters
import com.yexingyu.howtocook.tv.logic.QwertyKeyKind
import com.yexingyu.howtocook.tv.logic.QwertyKeyboard
import com.yexingyu.howtocook.tv.logic.SearchBackAction
import com.yexingyu.howtocook.tv.logic.SearchBackPolicy
import com.yexingyu.howtocook.tv.logic.SearchFocusZone
import com.yexingyu.howtocook.tv.logic.SearchInput
import com.yexingyu.howtocook.tv.logic.SearchQueries
import com.yexingyu.howtocook.tv.ui.FocusableRowView
import com.yexingyu.howtocook.tv.ui.FocusableScrollView
import com.yexingyu.howtocook.tv.ui.RecipeCoverView
import com.yexingyu.howtocook.tv.ui.Shapes
import com.yexingyu.howtocook.tv.ui.TvActivity
import com.yexingyu.howtocook.tv.ui.UiScale
import com.yexingyu.howtocook.tv.ui.Widgets
import com.yexingyu.howtocook.tv.ui.color
import com.yexingyu.howtocook.tv.ui.frameParams
import com.yexingyu.howtocook.tv.ui.installFocusScale
import com.yexingyu.howtocook.tv.ui.linearParams
import com.yexingyu.howtocook.tv.ui.setDesignPadding
import com.yexingyu.howtocook.tv.ui.textView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 搜索页（0.2.7 起 26 键 QWERTY 字母键盘；旧的数字键盘搜索已整体移除）：
 * - 布局固定上下两区（互不遮挡）：
 *   上半屏（weight=1）= 顶栏（返回 + 大字输入显示 + 命中数）+ 候选行 + 结果列表 / 热门搜索；
 *   下半屏 = 26 键键盘（QWERTYUIOP / ASDFGHJKL / ZXCVBNM + 功能行 [空格][删除][清空]），
 *   每行右侧空位放热门搜索词 chips（12 个热门词铺进 4 行行尾）；
 * - 搜索自动识别、无需切模式：首字母（`hsr` → 红烧肉系列）、全拼（`mala` / `hongshao` / 完整 `hongshaorou`）、
 *   完整菜名（`红烧肉` / `拔丝土豆`）；结果行右侧小标「精确 / 首字母 / 全拼 / 菜名 / 别名 / 原料 / 厨具 / 标签」；
 * - 不再展示食材推荐区块；无输入时上半屏显示热门搜索（热门词 chips）+ 用法提示；
 * - 焦点：D-pad 在键盘 ↔ 上方结果 / 热门词之间移动，键盘最上行 ↑ → 上方结果 / 热门词，
 *   结果最上行 ↑ → 输入区，结果最后一行 / 热门词最后一行 ↓ → 回键盘；
 * - BACK：结果 / 热门区按 BACK → 回键盘聚焦；键盘上按 BACK → 退出搜索页（返回上一级）。
 */
class SearchActivity : TvActivity() {

    private lateinit var root: FrameLayout
    private lateinit var loadingView: TextView
    private lateinit var backBtn: TextView
    private lateinit var inputDisplay: TextView
    private lateinit var candidateText: TextView
    private lateinit var hitCountText: TextView
    private lateinit var resultsScroll: FocusableScrollView
    private lateinit var resultsColumn: LinearLayout
    private lateinit var keyboardPanel: LinearLayout

    private var palettes: PlaceholderPaletteMap? = null
    private var loaded = false
    private val input = SearchInput()
    private var currentHits: List<SearchHit> = emptyList()

    /** 键盘键 → View / id；键盘每行行尾热门词 chips（行尾空位利用）。 */
    private val keyViews = HashMap<QwertyKey, View>()
    private val tailChipRows = ArrayList<List<View>>()
    private var firstKeyView: View? = null
    private var lastKeyView: View? = null
    private var lastResultView: View? = null
    /** 深链 `howtocooktv://search?q=...` 预填的关键词（数据加载完成后填入并搜索）。 */
    private var prefillQuery: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        root = newRoot()
        setContentView(root)
        loadingView = textView(getString(R.string.main_status_loading), 14f, color(R.color.on_surface_variant))
        root.addView(loadingView, frameParams(Gravity.CENTER))
        prefillQuery = intent?.getStringExtra(EXTRA_QUERY)?.trim()?.takeIf { it.isNotEmpty() }
        // 0.2.7 BACK 语义：结果区 → 回键盘聚焦；键盘上 → 退出搜索页
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when (SearchBackPolicy.onBack(zoneOf(currentFocus))) {
                    SearchBackAction.FOCUS_KEYBOARD -> focusKeyboard()
                    SearchBackAction.EXIT_SEARCH -> finish()
                }
            }
        })
        loadData()
    }

    private fun loadData() {
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { repo.preload() } }
            result.fold(
                onSuccess = { catalog ->
                    palettes = catalog.palettes
                    loaded = true
                    buildContent()
                    val prefill = prefillQuery
                    prefillQuery = null
                    if (prefill != null) {
                        // 深链带入关键词：直接搜索并把焦点放到结果（无结果时回键盘）
                        input.set(prefill)
                        refreshResults()
                        root.post { if (currentFocus == null) focusContentTop() }
                    } else {
                        refreshResults()
                        firstKeyView?.post { if (currentFocus == null) firstKeyView?.requestFocus() }
                    }
                },
                onFailure = { error ->
                    loadingView.text = getString(
                        R.string.main_status_failed,
                        error.message ?: error.javaClass.simpleName,
                    )
                },
            )
        }
    }

    // ---------------------------------------------------------------- 布局骨架

    private fun buildContent() {
        root.removeAllViews()
        val main = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setDesignPadding(TvActivity.SAFE_SIDE_DP, TvActivity.SAFE_TOP_DP, TvActivity.SAFE_SIDE_DP, 0f)
            clipChildren = false
        }
        root.addView(main, frameParams(height = ViewGroup.LayoutParams.MATCH_PARENT, bottom = TvActivity.CONTENT_BOTTOM_MARGIN_DP))

        // ---- 顶栏：返回 + 大字输入显示 + 命中数
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
        }
        backBtn = Widgets.ghostPill(this, "‹ 返回", 9.5f).apply { id = View.generateViewId() }
        backBtn.setOnClickListener { finish() }
        top.addView(backBtn, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(24f)))

        inputDisplay = textView("", 17f, color(R.color.on_surface), bold = true).apply {
            id = View.generateViewId()
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.CENTER_VERTICAL
            setDesignPadding(12f, 0f, 12f, 0f)
            background = Shapes.stateList(
                Shapes.STATE_FOCUSED to Shapes.layer(
                    Shapes.roundRect(color(R.color.surface_focus), UiScale.dpf(8f)),
                    Shapes.roundRect(android.graphics.Color.TRANSPARENT, UiScale.dpf(8f), color(R.color.ring), dp(2f).coerceAtLeast(2)),
                ),
                Shapes.STATE_DEFAULT to Shapes.roundRect(
                    color(R.color.surface),
                    UiScale.dpf(8f),
                    color(R.color.outline),
                    dp(1f).coerceAtLeast(1),
                ),
            )
            setOnClickListener { focusKeyboard() }
            setOnKeyListener { _, keyCode, event ->
                if (event.action != KeyEvent.ACTION_DOWN) return@setOnKeyListener false
                when (keyCode) {
                    KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        focusContentTop()
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_LEFT -> {
                        backBtn.requestFocus()
                        true
                    }
                    else -> false
                }
            }
        }
        inputDisplay.installFocusScale(1.01f)
        top.addView(inputDisplay, linearParams(width = 0, height = dp(30f), left = 10f).apply { weight = 1f })

        hitCountText = textView("", 11f, color(R.color.on_surface_variant), bold = true)
        hitCountText.maxLines = 1
        top.addView(hitCountText, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, left = 10f))
        main.addView(top, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(30f)))

        candidateText = textView("", 10.5f, color(R.color.on_surface_variant))
        candidateText.maxLines = 1
        candidateText.ellipsize = TextUtils.TruncateAt.END
        main.addView(candidateText, linearParams(height = dp(17f), top = 3f))

        // ---- 上半屏（weight=1）：结果列表 / 热门搜索（键盘固定在下半屏，互不遮挡）
        resultsScroll = FocusableScrollView(this).apply {
            isFillViewport = false
            scrollKeysEnabled = false
            clipToPadding = false
            setDesignPadding(2f, 2f, 2f, 2f)
            // 滚动容器本身不接收焦点：焦点落在结果行 / 热门词 chip 上
            isFocusable = false
            isFocusableInTouchMode = false
        }
        resultsColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
        }
        resultsScroll.addView(
            resultsColumn,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT),
        )
        main.addView(resultsScroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f).apply {
            topMargin = dp(4f)
        })

        // ---- 下半屏：26 键 QWERTY 键盘（4 行，行尾空位放热门搜索词）
        keyboardPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
        }
        buildKeyboard()
        main.addView(keyboardPanel, linearParams(top = 6f))

        addHintBar(
            root,
            listOf(
                "方向键" to "键盘 / 结果之间移动",
                "OK" to "输入 · 打开详情",
                "BACK" to "结果→键盘，键盘→返回",
            ),
            rightText = "搜索 · 离线",
        )
    }

    private fun buildKeyboard() {
        keyViews.clear()
        tailChipRows.clear()
        keyboardPanel.removeAllViews()
        firstKeyView = null

        val hotKeywords = repo.hotKeywords().map { it.keyword }
        // 每行行尾空位放热门词 chips（QWERTY 行 2 + ASDF 行 3 + ZXCV 行 4 + 功能行 3 = 12 个热门词全部铺上）
        val tailCounts = listOf(2, 3, 4, 3)
        var hotCursor = 0

        QwertyKeyboard.rows.forEachIndexed { rowIndex, keysInRow ->
            val isFunctionRow = rowIndex == QwertyKeyboard.rows.lastIndex
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                clipChildren = false
            }
            keysInRow.forEachIndexed { colIndex, key ->
                val view = buildKeyView(key, isFunctionRow)
                val width = if (isFunctionRow) dp(functionKeyWidth(key)) else dp(KEY_WIDTH)
                row.addView(
                    view,
                    LinearLayout.LayoutParams(width, dp(KEY_HEIGHT)).apply {
                        marginStart = if (colIndex == 0) 0 else dp(KEY_GAP)
                    },
                )
                keyViews[key] = view
                if (key == QwertyKeyboard.initialKey) firstKeyView = view
            }

            val chipsHolder = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                // 行尾空位足够放下这些热门词（热门词总宽 < 可用宽），不裁剪 → 焦点 chip 放大 1.05 的外环不会被切
                clipChildren = false
                clipToPadding = false
            }
            val rowChips = ArrayList<View>()
            repeat(tailCounts.getOrElse(rowIndex) { 0 }) {
                if (hotCursor >= hotKeywords.size) return@repeat
                val keyword = hotKeywords[hotCursor++]
                val chip = buildTailChip(keyword, rowIndex, rowChips.size)
                chipsHolder.addView(
                    chip,
                    LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        marginStart = if (rowChips.isEmpty()) 0 else dp(4f)
                    },
                )
                rowChips.add(chip)
            }
            tailChipRows.add(rowChips)
            row.addView(
                chipsHolder,
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply {
                    marginStart = dp(KEY_GAP + 2f)
                },
            )
            keyboardPanel.addView(
                row,
                linearParams(height = dp(KEY_HEIGHT), top = if (rowIndex == 0) 0f else ROW_GAP),
            )
        }
        lastKeyView = firstKeyView
    }

    private fun functionKeyWidth(key: QwertyKey): Float = when (key.kind) {
        QwertyKeyKind.SPACE -> SPACE_KEY_WIDTH
        else -> FUNCTION_KEY_WIDTH
    }

    private fun buildKeyView(key: QwertyKey, functionRow: Boolean): View {
        val radius = UiScale.dpf(8f)
        val surfaceFocus = color(R.color.surface_focus)
        val ring = color(R.color.ring)
        val outline = color(R.color.outline)
        val view = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            isClickable = true
            id = View.generateViewId()
            background = Shapes.stateList(
                Shapes.STATE_PRESSED to Shapes.roundRect(surfaceFocus, radius, ring, dp(1f).coerceAtLeast(1)),
                Shapes.STATE_FOCUSED to Shapes.roundRect(surfaceFocus, radius, ring, dp(1.5f).coerceAtLeast(2)),
                Shapes.STATE_DEFAULT to Shapes.roundRect(0xFF1D1814.toInt(), radius, outline, dp(1f).coerceAtLeast(1)),
            )
            setOnClickListener { handleKey(key) }
            setOnKeyListener { _, keyCode, event -> handleKeyNav(key, keyCode, event) }
        }
        view.installFocusScale(1.05f) { focused -> if (focused) lastKeyView = view }
        val label = when (key.kind) {
            QwertyKeyKind.LETTER -> textView(
                key.label,
                if (functionRow) 12.5f else 15.5f,
                color(R.color.on_surface),
                bold = true,
            )
            QwertyKeyKind.SPACE -> textView("空格", 10.5f, color(R.color.on_surface), bold = true)
            QwertyKeyKind.DELETE -> textView("⌫ 删除", 10.5f, color(R.color.on_surface), bold = true)
            QwertyKeyKind.CLEAR -> textView("清空", 10.5f, color(R.color.on_surface), bold = true)
        }.apply { gravity = Gravity.CENTER }
        view.addView(label, linearParams())
        view.contentDescription = when (key.kind) {
            QwertyKeyKind.LETTER -> "字母 ${key.label}"
            QwertyKeyKind.SPACE -> "空格"
            QwertyKeyKind.DELETE -> "删除"
            QwertyKeyKind.CLEAR -> "清空"
        }
        return view
    }

    /** 键盘行尾空位里的热门搜索词 chip（紧凑样式；点 OK 直接搜索该词；最长 96 设计 dp，超出省略号）。 */
    private fun buildTailChip(keyword: String, rowIndex: Int, indexInRow: Int): TextView {
        val chip = Widgets.chip(this, keyword, 8.5f)
        chip.setDesignPadding(7f, 3f, 7f, 3f)
        chip.id = View.generateViewId()
        chip.maxLines = 1
        chip.maxWidth = dp(96f)
        chip.ellipsize = TextUtils.TruncateAt.END
        chip.contentDescription = "热门搜索：$keyword"
        chip.setOnClickListener { applyKeyword(keyword) }
        chip.setOnKeyListener { _, keyCode, event ->
            if (event.action != KeyEvent.ACTION_DOWN) return@setOnKeyListener false
            val rowChips = tailChipRows.getOrNull(rowIndex).orEmpty()
            val rowKeys = QwertyKeyboard.rows[rowIndex]
            when (keyCode) {
                KeyEvent.KEYCODE_DPAD_LEFT -> {
                    if (indexInRow == 0) {
                        keyViews[rowKeys.last()]?.requestFocus()
                    } else {
                        rowChips.getOrNull(indexInRow - 1)?.requestFocus()
                    }
                    true
                }
                KeyEvent.KEYCODE_DPAD_RIGHT -> {
                    if (indexInRow < rowChips.lastIndex) rowChips.getOrNull(indexInRow + 1)?.requestFocus()
                    true
                }
                KeyEvent.KEYCODE_DPAD_UP -> {
                    if (rowIndex == 0) {
                        focusContentFromKeyboard()
                    } else {
                        // 按列索引对齐上一行行尾 chip；上一行没有 chip 时原地不动
                        val above = tailChipRows.getOrNull(rowIndex - 1).orEmpty()
                        above.getOrNull(indexInRow.coerceAtMost(above.lastIndex))?.requestFocus()
                    }
                    true
                }
                KeyEvent.KEYCODE_DPAD_DOWN -> {
                    // 按列索引对齐下一行行尾 chip；已到末行 / 下一行无 chip 时原地停住
                    val below = tailChipRows.getOrNull(rowIndex + 1).orEmpty()
                    below.getOrNull(indexInRow.coerceAtMost(below.lastIndex))?.requestFocus()
                    true
                }
                else -> false
            }
        }
        return chip
    }

    // ---------------------------------------------------------------- 键盘输入与方向键

    private fun handleKey(key: QwertyKey) {
        when (key.kind) {
            QwertyKeyKind.LETTER -> input.appendLetter(key.letter ?: return)
            QwertyKeyKind.SPACE -> input.appendSpace()
            QwertyKeyKind.DELETE -> input.delete()
            QwertyKeyKind.CLEAR -> input.clear()
        }
        refreshResults()
    }

    private fun handleKeyNav(key: QwertyKey, keyCode: Int, event: KeyEvent): Boolean {
        if (event.action != KeyEvent.ACTION_DOWN) return false
        return when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> {
                val target = QwertyKeyboard.upTarget(key)
                if (target != null) focusKey(target) else focusContentFromKeyboard()
                true
            }
            KeyEvent.KEYCODE_DPAD_DOWN -> {
                QwertyKeyboard.downTarget(key)?.let { focusKey(it) }
                true // 功能行到底：原地停住
            }
            KeyEvent.KEYCODE_DPAD_LEFT -> {
                QwertyKeyboard.leftTarget(key)?.let { focusKey(it) }
                true // 行首：原地停住
            }
            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                val target = QwertyKeyboard.rightTarget(key)
                if (target != null) {
                    focusKey(target)
                } else {
                    val row = QwertyKeyboard.positionOf(key)?.first ?: 0
                    tailChipRows.getOrNull(row)?.firstOrNull()?.let { it.requestFocus() }
                }
                true // 行尾且无热门词：原地停住
            }
            else -> false
        }
    }

    private fun focusKey(key: QwertyKey) {
        keyViews[key]?.requestFocus()
    }

    // ---------------------------------------------------------------- 输入 / 结果

    /** 热门词 chip 直接填入输入框并搜索。 */
    private fun applyKeyword(keyword: String) {
        input.set(keyword)
        refreshResults()
        // chip 若在热词列表里（重建后被移除）会丢焦点 → 交给第一条结果 / 键盘
        root.post {
            if (currentFocus == null) {
                val target = firstFocusableIn(resultsColumn)
                if (target != null) target.requestFocus() else focusKeyboard()
            }
        }
    }

    private fun refreshResults() {
        if (!loaded) return
        if (input.isBlank) {
            inputDisplay.text = PLACEHOLDER_INPUT
            inputDisplay.setTextColor(color(R.color.text_tertiary))
            candidateText.text = "还没输入 · 用下方键盘输入菜名 / 拼音首字母，或选一个热门搜索"
            hitCountText.text = ""
            currentHits = emptyList()
            buildSuggestions()
        } else {
            inputDisplay.text = "${input.value}▏"
            inputDisplay.setTextColor(color(R.color.on_surface))
            currentHits = SearchQueries.search(repo, input.value, DEFAULT_LIMIT)
            hitCountText.text = "命中 ${currentHits.size} 道"
            candidateText.text = buildCandidateLine()
            buildResultList()
        }
        resultsScroll.scrollTo(0, 0)
    }

    private fun buildCandidateLine(): String {
        // 无命中时结果区已有「没有找到 + 试试」两行提示，候选行留空避免重复
        if (currentHits.isEmpty()) return ""
        val top = currentHits.take(4).joinToString(" · ") { "${it.entry.name}（${SearchQueries.matchLabel(it)}）" }
        return "候选：$top"
    }

    /** 无输入时上半屏：热门搜索 chips + 用法提示（不含原料推荐区块）。 */
    private fun buildSuggestions() {
        lastResultView = null
        resultsColumn.removeAllViews()
        resultsColumn.addView(textView("热门搜索", 13f, color(R.color.on_surface), bold = true))
        addChipsFlow(resultsColumn, repo.hotKeywords().map { it.keyword }, perRow = 5) { keyword ->
            applyKeyword(keyword)
        }
        val tip = textView(
            "用下方 26 键键盘输入：菜名（红烧肉）、拼音首字母（hsr）或全拼（hongshaorou）；输入越长越精确",
            10f,
            color(R.color.text_tertiary),
        )
        tip.setLineSpacing(0f, 1.3f)
        resultsColumn.addView(tip, linearParams(top = 8f))
    }

    private fun buildResultList() {
        val paletteMap = palettes ?: return
        lastResultView = null
        resultsColumn.removeAllViews()
        if (currentHits.isEmpty()) {
            resultsColumn.addView(
                textView("没有找到「${input.value.trim()}」", 14f, color(R.color.on_surface), bold = true),
            )
            resultsColumn.addView(
                textView("试试：拼音首字母（hsr → 红烧肉）、全拼（hongshaorou）或完整菜名（红烧肉）", 10f, color(R.color.on_surface_variant)),
                linearParams(top = 4f, bottom = 6f),
            )
            addChipsFlow(resultsColumn, repo.hotKeywords().map { it.keyword }, perRow = 5) { keyword ->
                applyKeyword(keyword)
            }
            return
        }
        val lastIndex = currentHits.lastIndex
        currentHits.forEachIndexed { index, hit ->
            // 行高 46 设计 dp：封面 29 + 文字区（菜名行 20 + 副标题 14）留足字形余量，不裁切
            resultsColumn.addView(
                resultRow(hit, paletteMap, index, lastIndex),
                linearParams(height = dp(46f), bottom = 4f),
            )
        }
        if (currentHits.size >= DEFAULT_LIMIT) {
            resultsColumn.addView(
                textView("只显示前 $DEFAULT_LIMIT 道 · 继续输入缩小范围", 9.5f, color(R.color.text_tertiary)),
                linearParams(top = 2f, bottom = 6f),
            )
        }
    }

    private fun resultRow(hit: SearchHit, paletteMap: PlaceholderPaletteMap, index: Int, lastIndex: Int): View {
        val row = FocusableRowView(this, cornerRadiusDesign = 6f, focusedScale = 1.01f).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            isClickable = true
            setDesignPadding(5f, 3f, 8f, 3f)
            background = Shapes.roundRect(
                color(R.color.surface),
                UiScale.dpf(6f),
                color(R.color.outline),
                dp(0.6f).coerceAtLeast(1),
            )
        }
        val cover = RecipeCoverView(this)
        cover.bind(hit.recipe, paletteMap)
        row.addView(cover, LinearLayout.LayoutParams(dp(52f), dp(29f)).apply { marginEnd = dp(8f) })

        val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val nameLine = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val name = textView(hit.entry.name, 12.5f, color(R.color.on_surface), bold = true).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.CENTER_VERTICAL
        }
        nameLine.addView(name, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        // 命中方式小标：「精确」/「首字母」/「全拼」/「菜名」/「别名」/「原料」/「厨具」/「标签」
        // 视觉规范：暖白字 + 深底细描边（非交互标签，不做橙色填充）
        val tag = textView(SearchQueries.matchLabel(hit), 9f, color(R.color.on_surface), bold = true).apply {
            gravity = Gravity.CENTER
            maxLines = 1
            setDesignPadding(5f, 1f, 5f, 1f)
            background = Shapes.roundRect(
                0xFF2A1F18.toInt(),
                UiScale.dpf(4f),
                color(R.color.outline),
                dp(1f).coerceAtLeast(1),
            )
        }
        nameLine.addView(
            tag,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginStart = dp(6f)
            },
        )

        // 副标题与全应用卡片统一：约 X 分钟 · 难度 ★★（无时长省略时长，保留难度；分类不再重复，命中方式在小标里）
        val sub = textView(RecipeFilters.cardSubtitle(hit.recipe), 9.5f, color(R.color.on_surface_variant)).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.CENTER_VERTICAL
        }
        texts.addView(nameLine, linearParams(height = dp(20f)))
        texts.addView(sub, linearParams(height = dp(14f)))
        row.addView(texts, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        row.onFocusChanged = { focused -> if (focused) lastResultView = row }
        row.setOnClickListener { startActivity(DetailActivity.intent(this, hit.recipe.id)) }
        row.setOnLongClickListener {
            val nowFavorite = store.toggleFavorite(hit.recipe.uid)
            toast(if (nowFavorite) "已收藏：${hit.entry.name}" else "已取消收藏：${hit.entry.name}")
            true
        }
        row.setOnKeyListener { _, keyCode, event ->
            if (event.action != KeyEvent.ACTION_DOWN) return@setOnKeyListener false
            when (keyCode) {
                KeyEvent.KEYCODE_DPAD_UP -> {
                    if (index == 0) {
                        focusInputDisplay()
                        true
                    } else {
                        false
                    }
                }
                KeyEvent.KEYCODE_DPAD_DOWN -> {
                    if (index == lastIndex) {
                        // 结果区最后一行 ↓ → 回键盘
                        focusKeyboard()
                        true
                    } else {
                        false
                    }
                }
                // 结果行左右不跨区（避免系统焦点搜索跳到顶栏 / 键盘）
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT -> true
                else -> false
            }
        }
        return row
    }

    private fun addChipsFlow(
        container: LinearLayout,
        items: List<String>,
        perRow: Int,
        onClick: (String) -> Unit,
    ) {
        if (items.isEmpty()) return
        val lastRow = (items.size - 1) / perRow
        var row: LinearLayout? = null
        items.forEachIndexed { index, text ->
            val rowIndex = index / perRow
            val col = index % perRow
            if (col == 0) {
                row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    clipChildren = false
                }
                container.addView(row, linearParams(top = 4f))
            }
            val chip = Widgets.chip(this, text, 10f)
            chip.setOnClickListener { onClick(text) }
            val isFirstRow = rowIndex == 0
            val isLastRow = rowIndex == lastRow
            val isRowStart = col == 0
            val isRowEnd = col == perRow - 1 || index == items.lastIndex
            chip.setOnKeyListener { _, keyCode, event ->
                handleContentChipKey(keyCode, event, isFirstRow, isLastRow, isRowStart, isRowEnd)
            }
            row!!.addView(
                chip,
                linearParams(
                    width = ViewGroup.LayoutParams.WRAP_CONTENT,
                    height = ViewGroup.LayoutParams.WRAP_CONTENT,
                    left = if (col == 0) 0f else 6f,
                ),
            )
        }
    }

    /** 上半屏热门词 chip 的方向键边界：第一行 ↑ → 输入区；最后一行 ↓ → 键盘；行首 ← / 行尾 → 原地停住。 */
    private fun handleContentChipKey(
        keyCode: Int,
        event: KeyEvent,
        isFirstRow: Boolean,
        isLastRow: Boolean,
        isRowStart: Boolean,
        isRowEnd: Boolean,
    ): Boolean {
        if (event.action != KeyEvent.ACTION_DOWN) return false
        return when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> if (isFirstRow) {
                focusInputDisplay()
                true
            } else {
                false
            }
            KeyEvent.KEYCODE_DPAD_DOWN -> if (isLastRow) {
                focusKeyboard()
                true
            } else {
                false
            }
            KeyEvent.KEYCODE_DPAD_LEFT -> isRowStart
            KeyEvent.KEYCODE_DPAD_RIGHT -> isRowEnd
            else -> false
        }
    }

    // ---------------------------------------------------------------- 焦点与 BACK 区域

    /**
     * 焦点所在区域（BACK 语义，按 update-20 / W4-15：结果 → 键盘 → 上一级）：
     * 键盘面板（含行尾热门词 chip）→ KEYBOARD；上半屏结果列表 / 热门词 / 输入条 → RESULT_OR_HOT（BACK 先回键盘）；
     * 返回按钮 / 无焦点 → OTHER（BACK 退出搜索页）。
     */
    private fun zoneOf(focused: View?): SearchFocusZone {
        val view = focused ?: return SearchBackPolicy.zoneFor(hasFocus = false, inKeyboard = false, inContentOrInput = false)
        return SearchBackPolicy.zoneFor(
            hasFocus = true,
            inKeyboard = isInside(view, keyboardPanel),
            inContentOrInput = isInside(view, resultsScroll) || (::inputDisplay.isInitialized && view === inputDisplay),
        )
    }

    private fun isInside(view: View, container: View?): Boolean {
        if (container == null) return false
        var current: Any? = view
        while (current is View) {
            if (current === container) return true
            current = current.parent
        }
        return false
    }

    private fun focusInputDisplay() {
        if (::inputDisplay.isInitialized) inputDisplay.requestFocus()
    }

    /** 从键盘最上行 ↑ → 上方结果 / 热门词（记住上次聚焦的那一项，否则第一条）。 */
    private fun focusContentFromKeyboard() {
        val remembered = lastResultView?.takeIf { it.isAttachedToWindow && it.isShown && it.isFocusable }
        val target = remembered ?: firstFocusableIn(resultsColumn)
        if (target != null) target.requestFocus() else focusInputDisplay()
    }

    /** 从输入区 ↓ / → → 上半屏第一条结果 / 第一个热门词。 */
    private fun focusContentTop() {
        val target = firstFocusableIn(resultsColumn)
        if (target != null) target.requestFocus() else focusKeyboard()
    }

    private fun focusKeyboard() {
        val target = lastKeyView?.takeIf { it.isAttachedToWindow } ?: firstKeyView
        target?.requestFocus()
    }

    private fun firstFocusableIn(group: ViewGroup): View? {
        for (i in 0 until group.childCount) {
            val child = group.getChildAt(i)
            if (child.visibility != View.VISIBLE) continue
            if (child.isFocusable) return child
            if (child is ViewGroup) {
                firstFocusableIn(child)?.let { return it }
            }
        }
        return null
    }

    companion object {
        private const val DEFAULT_LIMIT = 60
        private const val KEY_WIDTH = 66f
        private const val KEY_GAP = 5f
        private const val KEY_HEIGHT = 46f
        private const val ROW_GAP = 5f
        private const val SPACE_KEY_WIDTH = 210f
        private const val FUNCTION_KEY_WIDTH = 105f
        private const val PLACEHOLDER_INPUT = "输入菜名 / 拼音首字母 / 全拼（hsr → 红烧肉）"
        private const val EXTRA_QUERY = "query"

        /** 搜索页入口（0.2.8 深链 `howtocooktv://search?q=...` 用）：[query] 非空则预填并直接搜索。 */
        fun intent(context: Context, query: String? = null): Intent =
            Intent(context, SearchActivity::class.java).apply {
                if (!query.isNullOrBlank()) putExtra(EXTRA_QUERY, query.trim())
            }
    }
}
