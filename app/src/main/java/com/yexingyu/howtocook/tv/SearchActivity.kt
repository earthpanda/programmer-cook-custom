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
import com.yexingyu.howtocook.tv.logic.QwertyLayout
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
 * - 页面纵向三段、彼此硬隔离：
 *   ① 顶栏（固定）= 返回 + 大字输入显示 + 右侧「命中 N 道」；
 *   ② 结果 / 热门区（weight=1，**本页单独严格裁剪**：clipChildren=true + clipToPadding=true，底部留 14 设计 dp）
 *      = 结果列表 / 热门搜索；多于一屏时只在本区内滚动，结果行绝不画到键盘上（v0.4.0 修复「结果与键盘重合」）；
 *   ③ 键盘停靠区（贴底、wrap_content、水平居中）= 不透明底色 + 顶部细分隔线 + 26 键键盘，**只含按键**
 *      （QWERTYUIOP / ASDFGHJKL / ZXCVBNM + 功能行 [空格][删除][清空]）——
 *   v0.3.1 起键盘区不再放任何词卡：热门搜索只在未输入时于上半屏显示一次（不重复、不粘键盘）；
 *   v0.4.0 起删除顶部候选摘要行（与下方结果列表重复、又挤占结果区高度），命中数仍在顶栏右侧；
 * - 键盘「阶梯对称式」居中：字母三行每行以屏幕中心线为轴水平居中（第 2 行相对第 1 行缩进 35.5、第 3 行再向内 71 设计 dp），
 *   功能行同样居中，整块键盘居中于屏幕底部；几何见 `logic/QwertyKeyboard.kt` 的 `QwertyLayout`；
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
    private lateinit var hitCountText: TextView
    private lateinit var resultsScroll: FocusableScrollView
    private lateinit var resultsColumn: LinearLayout
    private lateinit var keyboardPanel: LinearLayout

    private var palettes: PlaceholderPaletteMap? = null
    private var loaded = false
    private val input = SearchInput()
    private var currentHits: List<SearchHit> = emptyList()

    /** 键盘键 → View；键盘区只有按键（v0.3.1 起不再放任何词卡）。 */
    private val keyViews = HashMap<QwertyKey, View>()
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
        // 页面三段纵向排布：顶栏（固定）→ 结果 / 热门区（weight=1，本页严格裁剪）→ 键盘停靠区（wrap_content 贴底）。
        // 外层不带左右内边距：顶栏 / 结果区各自留 SAFE_SIDE_DP，键盘停靠区通栏（不透明底 + 分隔线通栏），视觉彻底分层。
        val main = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
        }
        root.addView(main, frameParams(height = ViewGroup.LayoutParams.MATCH_PARENT, bottom = TvActivity.CONTENT_BOTTOM_MARGIN_DP))

        // ---- 顶栏（固定）：返回 + 大字输入显示 + 命中数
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
        main.addView(
            top,
            linearParams(
                height = dp(30f),
                left = TvActivity.SAFE_SIDE_DP,
                top = TvActivity.SAFE_TOP_DP,
                right = TvActivity.SAFE_SIDE_DP,
            ),
        )

        // v0.4.0：顶部候选摘要行已删除（与下方结果列表重复，且挤占结果区高度）；命中数仍在顶栏右侧。

        // ---- 结果 / 热门区（weight=1）：本页单独开启严格裁剪 → 结果行只在本区内滚动，绝不画到键盘上
        // 注意：FocusableScrollView 全局默认 clipChildren=false / clipToPadding=false（详情 / 做饭页靠它让焦点放大不被裁），
        // 这里只在本页覆盖，不改全局。底部留 RESULT_BOTTOM_GAP_DP（14 设计 dp，12–16 区间）→ 最后一条结果停在键盘上方。
        resultsScroll = FocusableScrollView(this).apply {
            isFillViewport = false
            scrollKeysEnabled = false
            clipChildren = true
            clipToPadding = true
            setDesignPadding(2f, 0f, 2f, RESULT_BOTTOM_GAP_DP)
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
        main.addView(
            resultsScroll,
            linearParams(
                height = 0,
                left = TvActivity.SAFE_SIDE_DP,
                top = 4f,
                right = TvActivity.SAFE_SIDE_DP,
            ).apply { weight = 1f },
        )

        // ---- 键盘停靠区（贴底、wrap_content）：通栏不透明底色 + 顶部细分隔线 → 与上方结果区视觉彻底分层
        // 停靠区本身完全包住键盘（键盘焦点环 / 1.05× 放大仍在停靠区内绘制，不被裁切）。
        val keyboardDock = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
            clipToPadding = false
            setBackgroundColor(color(R.color.bg_sunken))
        }
        keyboardDock.addView(
            View(this).apply { setBackgroundColor(color(R.color.outline)) },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1f).coerceAtLeast(1)),
        )
        // 26 键 QWERTY 键盘（阶梯对称式居中置底；只含按键）：容器宽度撑满、gravity=CENTER_HORIZONTAL；
        // 每行 wrap_content → 每行以屏幕中心线为轴水平居中。
        // 上下各留 6 / 4 设计 dp、左右由行自身居中留出 ≥79.5 设计 dp：焦点环（外扩 2–3dp）与放大 1.05× 不会被裁切。
        keyboardPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            clipChildren = false
            clipToPadding = false
            setDesignPadding(4f, 6f, 4f, 4f)
        }
        buildKeyboard()
        keyboardDock.addView(
            keyboardPanel,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT),
        )
        main.addView(
            keyboardDock,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT),
        )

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

    /**
     * 构建 26 键键盘：每行只有按键，行宽 wrap_content 交给 keyboardPanel 的
     * gravity=CENTER_HORIZONTAL 居中 → 字母三行/功能行中点全部落在屏幕中心线（QwertyLayout 纯函数给出几何）。
     * 键宽 / 键距 / 键高 / 行距与旧版一致（QwertyLayout.KEY_WIDTH_DP 等）。
     */
    private fun buildKeyboard() {
        keyViews.clear()
        keyboardPanel.removeAllViews()
        firstKeyView = null

        QwertyKeyboard.rows.forEachIndexed { rowIndex, keysInRow ->
            val isFunctionRow = rowIndex == QwertyKeyboard.rows.lastIndex
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                clipChildren = false
                clipToPadding = false
            }
            keysInRow.forEachIndexed { colIndex, key ->
                val view = buildKeyView(key, isFunctionRow)
                val width = dp(QwertyLayout.keyWidthDp(key, rowIndex))
                row.addView(
                    view,
                    LinearLayout.LayoutParams(width, dp(QwertyLayout.KEY_HEIGHT_DP)).apply {
                        marginStart = if (colIndex == 0) 0 else dp(QwertyLayout.KEY_GAP_DP)
                    },
                )
                keyViews[key] = view
                if (key == QwertyKeyboard.initialKey) firstKeyView = view
            }
            keyboardPanel.addView(
                row,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    dp(QwertyLayout.KEY_HEIGHT_DP),
                ).apply {
                    topMargin = dp(if (rowIndex == 0) 0f else QwertyLayout.ROW_GAP_DP)
                },
            )
        }
        lastKeyView = firstKeyView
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
                QwertyKeyboard.rightTarget(key)?.let { focusKey(it) }
                true // 行尾：原地停住（键盘区只有按键）
            }
            else -> false
        }
    }

    private fun focusKey(key: QwertyKey) {
        keyViews[key]?.requestFocus()
    }

    // ---------------------------------------------------------------- 输入 / 结果

    /** 上半屏热门搜索词 chip 直接填入输入框并搜索。 */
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
            hitCountText.text = ""
            currentHits = emptyList()
            buildSuggestions()
        } else {
            inputDisplay.text = "${input.value}▏"
            inputDisplay.setTextColor(color(R.color.on_surface))
            currentHits = SearchQueries.search(repo, input.value, DEFAULT_LIMIT)
            hitCountText.text = "命中 ${currentHits.size} 道"
            buildResultList()
        }
        resultsScroll.scrollTo(0, 0)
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
     * 键盘面板（字母键 / 功能键）→ KEYBOARD；上半屏结果列表 / 热门词 / 输入条 → RESULT_OR_HOT（BACK 先回键盘）；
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
        // 键盘几何常量（键宽 / 键距 / 键高 / 行距 / 功能键宽）统一在 logic/QwertyKeyboard.kt 的 QwertyLayout（纯函数可单测）
        private const val PLACEHOLDER_INPUT = "输入菜名 / 拼音首字母 / 全拼（hsr → 红烧肉）"
        private const val EXTRA_QUERY = "query"

        /** 结果区底部内边距（设计 dp）= 14（介于 12–16）：最后一条结果与键盘停靠区之间留白，不贴分隔线。 */
        const val RESULT_BOTTOM_GAP_DP = 14f

        /** 搜索页入口（0.2.8 深链 `howtocooktv://search?q=...` 用）：[query] 非空则预填并直接搜索。 */
        fun intent(context: Context, query: String? = null): Intent =
            Intent(context, SearchActivity::class.java).apply {
                if (!query.isNullOrBlank()) putExtra(EXTRA_QUERY, query.trim())
            }
    }
}
