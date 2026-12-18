package com.yexingyu.howtocook.tv

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.lifecycle.lifecycleScope
import com.yexingyu.howtocook.tv.data.PlaceholderPaletteMap
import com.yexingyu.howtocook.tv.data.Recipe
import com.yexingyu.howtocook.tv.logic.LicenseSummary
import com.yexingyu.howtocook.tv.logic.RecipeMeta
import com.yexingyu.howtocook.tv.logic.StepCopy
import com.yexingyu.howtocook.tv.logic.StepHighlighter
import com.yexingyu.howtocook.tv.ui.FocusableScrollView
import com.yexingyu.howtocook.tv.ui.RecipeCoverView
import com.yexingyu.howtocook.tv.ui.Shapes
import com.yexingyu.howtocook.tv.ui.StepSpans
import com.yexingyu.howtocook.tv.ui.TvActivity
import com.yexingyu.howtocook.tv.ui.UiScale
import com.yexingyu.howtocook.tv.ui.Widgets
import com.yexingyu.howtocook.tv.ui.color
import com.yexingyu.howtocook.tv.ui.frameParams
import com.yexingyu.howtocook.tv.ui.linearParams
import com.yexingyu.howtocook.tv.ui.setDesignPadding
import com.yexingyu.howtocook.tv.ui.textView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 菜谱详情页：Hero 封面（960×540 大图或占位）+ 菜名 + 元信息（含「约」/「估算」标注）+ 
 * 主按钮 [▶ 开始做饭] + [收藏/已收藏]；下方两栏（左 320dp：简介 / 原料 / 工具 / 计算，
 * 右 512dp：操作步骤（`阶段 S · 标题` + 全局编号步骤）→ 附加内容 → 来源与许可），两栏均可 D-pad 上下滚动。
 */
class DetailActivity : TvActivity() {

    private lateinit var root: FrameLayout
    private lateinit var loadingView: TextView
    private lateinit var startBtn: TextView
    private lateinit var favBtn: TextView
    private lateinit var leftScroll: FocusableScrollView
    private lateinit var rightScroll: FocusableScrollView

    private var recipe: Recipe? = null
    private var palettes: PlaceholderPaletteMap? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        root = newRoot()
        setContentView(root)
        loadingView = textView(getString(R.string.main_status_loading), 14f, color(R.color.on_surface_variant))
        root.addView(loadingView, frameParams(Gravity.CENTER))
        loadRecipe()
    }

    override fun onResume() {
        super.onResume()
        if (recipe != null) {
            updateFavoriteButton()
            root.post {
                if (currentFocus == null && ::startBtn.isInitialized) startBtn.requestFocus()
            }
        }
    }

    private fun loadRecipe() {
        val recipeId = intent.getStringExtra(EXTRA_RECIPE_ID)
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val catalog = repo.preload()
                    catalog to recipeId?.let { repo.recipeById(it) }
                }
            }
            result.fold(
                onSuccess = { (catalog, found) ->
                    palettes = catalog.palettes
                    if (found == null) {
                        loadingView.text = "找不到这道菜谱 · 按 BACK 返回"
                        return@fold
                    }
                    recipe = found
                    store.markViewed(found.uid)
                    buildContent(found)
                    updateFavoriteButton()
                    startBtn.post { if (!startBtn.isFocused) startBtn.requestFocus() }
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

    private fun buildContent(recipe: Recipe) {
        val paletteMap = palettes ?: return
        root.removeAllViews()

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setDesignPadding(TvActivity.SAFE_SIDE_DP, TvActivity.SAFE_TOP_DP, TvActivity.SAFE_SIDE_DP, 0f)
            clipChildren = false
        }
        // 必须显式 MATCH_PARENT：content 里有 weight=1 的 columns，父容器若 WRAP_CONTENT 会把两栏压成 0 高
        root.addView(
            content,
            frameParams(height = ViewGroup.LayoutParams.MATCH_PARENT, bottom = TvActivity.CONTENT_BOTTOM_MARGIN_DP),
        )

        // 顶部：返回 + 面包屑
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val back = Widgets.ghostPill(this, "‹ 返回", 9.5f)
        back.setOnClickListener { finish() }
        topBar.addView(back, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(19f)))
        val crumb = textView(
            "${recipe.categoryName} › ${recipe.name}",
            10f,
            color(R.color.on_surface_variant),
        ).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END }
        topBar.addView(crumb, linearParams(width = 0, left = 8f).apply { weight = 1f })
        content.addView(topBar, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(20f)))

        // Hero：封面 + 菜名 + 元信息 + 按钮
        val heroRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
        }
        val cover = RecipeCoverView(this)
        cover.bind(recipe, paletteMap, full = true)
        heroRow.addView(cover, LinearLayout.LayoutParams(dp(178f), dp(100f)).apply { marginEnd = dp(14f) })

        val heroRight = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val title = textView(recipe.name, 24f, color(R.color.on_surface), bold = true).apply {
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            setLineSpacing(0f, 1.15f)
        }
        heroRight.addView(title, linearParams())
        val meta = textView(RecipeMeta.detailMetaLine(recipe), 11f, color(R.color.on_surface)).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        heroRight.addView(meta, linearParams(top = 2f))
        if (recipe.summary.isNotBlank()) {
            // 兜底旧外部数据包：展示前统一 stripMarkdown（内置数据 0.3.0 已清洗为纯文本）
            val summary = textView(StepHighlighter.stripMarkdown(recipe.summary), 10.5f, color(R.color.on_surface_variant)).apply {
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            }
            heroRight.addView(summary)
        }

        val buttonRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        startBtn = Widgets.primaryPill(this, "▶ 开始做饭", 12f)
        startBtn.setOnClickListener {
            val r = recipe ?: return@setOnClickListener
            startActivity(CookActivity.intent(this, r.id))
        }
        favBtn = Widgets.ghostPill(this, "收藏", 12f)
        favBtn.setOnClickListener {
            val r = recipe ?: return@setOnClickListener
            val nowFavorite = store.toggleFavorite(r.uid)
            toast(if (nowFavorite) "已收藏：${r.name}" else "已取消收藏：${r.name}")
            updateFavoriteButton()
        }
        buttonRow.addView(startBtn, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(27f)))
        buttonRow.addView(favBtn, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(27f), left = 10f))
        heroRight.addView(buttonRow, linearParams(top = 6f))
        heroRow.addView(heroRight, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        content.addView(heroRow, linearParams(height = dp(116f), top = 4f))

        // 两栏
        val columns = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            clipChildren = false
        }
        content.addView(columns, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f).apply {
            topMargin = dp(4f)
        })

        leftScroll = FocusableScrollView(this).apply {
            isFillViewport = true
            clipToPadding = true
        }
        styleColumn(leftScroll)
        leftScroll.addView(buildLeftColumn(recipe))
        columns.addView(leftScroll, LinearLayout.LayoutParams(dp(320f), ViewGroup.LayoutParams.MATCH_PARENT))

        columns.addView(View(this), LinearLayout.LayoutParams(dp(32f), 1))

        rightScroll = FocusableScrollView(this).apply {
            isFillViewport = true
            clipToPadding = true
        }
        styleColumn(rightScroll)
        rightScroll.addView(buildRightColumn(recipe))
        columns.addView(rightScroll, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))

        // 焦点链路
        startBtn.id = View.generateViewId()
        favBtn.id = View.generateViewId()
        leftScroll.id = View.generateViewId()
        rightScroll.id = View.generateViewId()
        startBtn.nextFocusRightId = favBtn.id
        favBtn.nextFocusLeftId = startBtn.id
        startBtn.nextFocusDownId = rightScroll.id
        favBtn.nextFocusDownId = rightScroll.id
        rightScroll.nextFocusUpId = startBtn.id
        leftScroll.nextFocusUpId = startBtn.id
        leftScroll.nextFocusRightId = rightScroll.id
        rightScroll.nextFocusLeftId = leftScroll.id

        addHintBar(
            root,
            listOf(
                "▲▼" to "滚动",
                "◀▶" to "切换栏 / 按钮",
                "OK" to "开始做饭 · 收藏",
                "BACK" to "返回",
            ),
            rightText = "菜谱详情 · 离线",
        )
    }

    private fun styleColumn(scroll: FocusableScrollView) {
        scroll.setDesignPadding(10f, 6f, 10f, 6f)
        val radius = UiScale.dpf(8f)
        val normal = Shapes.roundRect(0x14FFFFFF, radius, color(R.color.outline), dp(0.6f).coerceAtLeast(1))
        val focused = Shapes.roundRect(color(R.color.surface), radius, color(R.color.ring), dp(1.5f).coerceAtLeast(2))
        scroll.background = normal
        scroll.setOnFocusChangeListener { _, hasFocus ->
            scroll.background = if (hasFocus) focused else normal
        }
        scroll.isScrollbarFadingEnabled = false
    }

    // ------------------------------------------------------------ 左栏

    private fun buildLeftColumn(recipe: Recipe): LinearLayout {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setDesignPadding(2f, 0f, 4f, 12f)
        }
        addSection(col, "必备原料", first = true)
        // 上游数据里 118 道菜谱的 ingredients[] 已含 type=="tool" 的工具组，且内容与 tools[] 完全一致；
        // 这里把工具组从原料里剔除，工具只在下面「工具」段渲染一次（0.2.2 主盒复验：工具渲染两次）。
        val groups = recipe.ingredients.filter { it.type != "tool" }
        val toolGroupItems = recipe.ingredients.filter { it.type == "tool" }.flatMap { it.items }
        val tools = if (toolGroupItems.isNotEmpty()) toolGroupItems else recipe.tools
        if (groups.isEmpty()) {
            addLine(col, "（数据里没有原料列表）", muted = true)
        } else {
            groups.forEachIndexed { index, group ->
                val title = group.title?.trim().orEmpty()
                if (groups.size > 1 && title.isNotEmpty() && title != "必备原料和工具") {
                    col.addView(
                        textView(title, 11.5f, color(R.color.on_surface), bold = true),
                        linearParams(top = if (index == 0) 2f else 6f, bottom = 1f),
                    )
                }
                group.items.forEach { item -> addBullet(col, item) }
            }
        }

        if (tools.isNotEmpty()) {
            addSection(col, "工具")
            tools.forEach { tool -> addBullet(col, tool) }
        }

        if (recipe.calculation.rawLines.isNotEmpty()) {
            addSection(col, "计算")
            recipe.calculation.rawLines.forEach { line ->
                if (line.isBlank()) return@forEach
                val isHeading = line.trimEnd().endsWith("：") || line.trimEnd().endsWith(":")
                col.addView(
                    textView(
                        StepHighlighter.stripMarkdown(line),
                        11.5f,
                        if (isHeading) color(R.color.on_surface) else color(R.color.on_surface_variant),
                        bold = isHeading,
                    ),
                    linearParams(top = 1.5f),
                )
            }
        }
        return col
    }

    // 右栏：操作步骤 + 附加内容

    // ------------------------------------------------------------ 右栏

    private fun buildRightColumn(recipe: Recipe): LinearLayout {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setDesignPadding(2f, 0f, 4f, 12f)
        }
        addSection(col, "操作步骤", first = true)

        // 阶段标题行（WP4.2 R-5）：多阶段 → `阶段 S · 标题`；单阶段（6 篇）只显示标题，不写「阶段 1」；
        // 步骤行编号仍是全局 `${index + 1}.`（段内不重启，R-1）
        val sectionCount = recipe.steps.sections.size.takeIf { it > 0 }
            ?: recipe.steps.flat.map { it.sectionIndex }.distinct().size
        var lastSectionIndex = -1
        recipe.steps.flat.forEach { step ->
            val title = step.sectionTitle?.trim()?.takeIf { it.isNotEmpty() }
            if (title != null && step.sectionIndex != lastSectionIndex) {
                val headingText = StepCopy.sectionHeading(step.sectionIndex, sectionCount, title) ?: title
                val heading = textView(headingText, 12f, color(R.color.on_surface), bold = true)
                col.addView(heading, linearParams(top = 7f, bottom = 2f))
            }
            lastSectionIndex = step.sectionIndex

            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.TOP
            }
            val number = textView("${step.index + 1}.", 11.5f, color(R.color.on_surface), bold = true)
            number.minWidth = dp(20f)
            row.addView(number, LinearLayout.LayoutParams(dp(20f), ViewGroup.LayoutParams.WRAP_CONTENT))
            // 步骤正文同样处理 markdown 强调（去星号 + 加粗橙色）与时间 / 火候关键词
            val text = textView("", 11.5f, color(R.color.on_surface)).apply {
                setLineSpacing(0f, 1.3f)
                text = StepSpans.build(
                    text = step.text,
                    keywordColor = color(R.color.on_surface),
                    emphasisColor = color(R.color.on_surface),
                    keywordBold = true,
                )
            }
            row.addView(text, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            col.addView(row, linearParams(top = 2.5f))
        }

        if (recipe.additional.hasContent && recipe.additional.items.isNotEmpty()) {
            addSection(col, "附加内容")
            recipe.additional.items.forEach { item -> addBullet(col, item) }
        }

        // 来源与许可（WP4.4）：菜谱来源 / 原文链接 / 封面署名与许可 / 估算声明 / 逐图署名清单（可读文本，随右栏滚动）
        addSection(col, "来源与许可")
        LicenseSummary.detailLines(recipe).forEach { line -> addLicenseLine(col, line) }
        return col
    }

    /** 来源与许可行：原样展示（不过 stripMarkdown，避免 URL 被清洗规则误改），次级色小字。 */
    private fun addLicenseLine(col: LinearLayout, text: String) {
        val tv = textView(text, 10.5f, color(R.color.text_tertiary))
        tv.setLineSpacing(0f, 1.25f)
        col.addView(tv, linearParams(top = 1.5f))
    }

    private fun addSection(col: LinearLayout, title: String, first: Boolean = false) {
        col.addView(
            textView(title, 15f, color(R.color.on_surface), bold = true),
            linearParams(top = if (first) 0f else 9f, bottom = 3f),
        )
    }

    private fun addBullet(col: LinearLayout, text: String) {
        addLine(col, "· ${StepHighlighter.stripMarkdown(text)}", muted = false)
    }

    private fun addLine(col: LinearLayout, text: String, muted: Boolean) {
        val tv = textView(
            StepHighlighter.stripMarkdown(text),
            if (muted) 11f else 11.5f,
            if (muted) color(R.color.text_tertiary) else color(R.color.on_surface),
        )
        tv.setLineSpacing(0f, 1.25f)
        col.addView(tv, linearParams(top = 1.5f))
    }

    private fun updateFavoriteButton() {
        val r = recipe ?: return
        if (!::favBtn.isInitialized) return
        val favorite = store.isFavorite(r.uid)
        favBtn.text = if (favorite) "已收藏" else "收藏"
        favBtn.setTextColor(color(R.color.on_surface))
        favBtn.contentDescription = if (favorite) "已收藏，按 OK 取消收藏" else "收藏这道菜"
    }

    companion object {
        private const val EXTRA_RECIPE_ID = "recipe_id"

        fun intent(context: Context, recipeId: String): Intent =
            Intent(context, DetailActivity::class.java).putExtra(EXTRA_RECIPE_ID, recipeId)
    }
}
