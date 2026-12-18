package com.yexingyu.howtocook.tv

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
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
import com.yexingyu.howtocook.tv.data.Tip
import com.yexingyu.howtocook.tv.ui.DetailContent
import com.yexingyu.howtocook.tv.ui.DetailSections
import com.yexingyu.howtocook.tv.ui.DetailSourceDialog
import com.yexingyu.howtocook.tv.ui.DetailTipPicker
import com.yexingyu.howtocook.tv.ui.FocusableScrollView
import com.yexingyu.howtocook.tv.ui.RecipeCoverView
import com.yexingyu.howtocook.tv.ui.Shapes
import com.yexingyu.howtocook.tv.ui.TvActivity
import com.yexingyu.howtocook.tv.ui.TvSurfaces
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
 * 菜谱详情页（0.4.0 四模块 · 按 03-detail 视觉重排）：
 * - 顶部：`‹ 返回` + 面包屑 `分类 › 菜名`；
 * - Hero：左 250×140.5 设计 dp（16:9）封面（960 大图等比），右菜名（29sp ≈ 58px）+ 元信息行
 *   （分类 · 时长 / 时长未知 · 难度 ★ · 约 N 大卡（估算））+ 2 行简介 + 按钮组：
 *   `▶ 开始做饭`（主按钮，默认焦点）· `加入今晚菜单`（切换，已加入显示白字 + 小对勾，与首页今晚菜单同一份数据）
 *   · `收藏`（沿用原收藏逻辑）· `来源与许可 ›`（链接样式，打开弹层）；
 * - 两栏：左「必备原料」（+ 工具 / 计算）+ 一条「小技巧」（关联篇目 → TipActivity；无关联时用 tips.json 现有手法篇目），
 *   右「操作步骤」（清洗后文本，分段标题 `阶段 S · 标题`，全局编号）；两栏均可 D-pad 上下滚动；
 * - 视觉 token：bg #14100D、卡 #1F1813、主文 #FFF3E6、次文 #C9B6A4、弱文 #9A8979、焦点环 #FFB37A；
 *   未聚焦按钮无橙底、一屏只有一个焦点环（当前焦点所在控件）、不出现原始 Markdown 与内部设计标签。
 */
class DetailActivity : TvActivity() {

    private lateinit var root: FrameLayout
    private lateinit var loadingView: TextView
    private lateinit var startBtn: TextView
    private lateinit var tonightBtn: TextView
    private lateinit var favBtn: TextView
    private lateinit var sourceLink: TextView
    private lateinit var leftScroll: FocusableScrollView
    private lateinit var rightScroll: FocusableScrollView
    private var tipBtn: TextView? = null

    private var recipe: Recipe? = null
    private var palettes: PlaceholderPaletteMap? = null
    private var tips: List<Tip> = emptyList()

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
            updateStateButtons()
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
                    Triple(catalog.palettes, catalog.tips, recipeId?.let { repo.recipeById(it) })
                }
            }
            result.fold(
                onSuccess = { (paletteMap, tipList, found) ->
                    palettes = paletteMap
                    tips = tipList
                    if (found == null) {
                        loadingView.text = "找不到这道菜谱 · 按 BACK 返回"
                        return@fold
                    }
                    recipe = found
                    store.markViewed(found.uid)
                    buildContent(found)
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

    // ------------------------------------------------------------ 页面骨架

    private fun buildContent(recipe: Recipe) {
        val paletteMap = palettes ?: return
        root.removeAllViews()
        root.background = pageBackground()

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setDesignPadding(TvActivity.SAFE_SIDE_DP, TvActivity.SAFE_TOP_DP, TvActivity.SAFE_SIDE_DP, 0f)
            clipChildren = false
        }
        // 必须显式 MATCH_PARENT：content 里有 weight=1 的两栏，父容器若 WRAP_CONTENT 会把两栏压成 0 高
        root.addView(
            content,
            frameParams(height = ViewGroup.LayoutParams.MATCH_PARENT, bottom = TvActivity.CONTENT_BOTTOM_MARGIN_DP),
        )

        // ---- 顶栏：‹ 返回 + 面包屑（分类 › 菜名）----
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
        }
        val backBtn = Widgets.ghostPill(this, DetailContent.BACK_LABEL, 11f).apply {
            id = View.generateViewId()
            setOnClickListener { finish() }
        }
        topBar.addView(
            backBtn,
            linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(TOP_BAR_HEIGHT_DP)),
        )
        val crumb = textView(DetailContent.crumb(recipe), 12f, color(R.color.on_surface_variant)).apply {
            gravity = Gravity.CENTER_VERTICAL
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            letterSpacing = 0.04f
        }
        topBar.addView(crumb, linearParams(width = 0, left = 9f).apply { weight = 1f })
        content.addView(
            topBar,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(TOP_BAR_HEIGHT_DP)),
        )

        // ---- Hero：左封面 + 右信息 / 按钮 ----
        val heroRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
        }
        val cover = RecipeCoverView(this, cornerRadiusDesign = 11.5f)
        cover.bind(recipe, paletteMap, full = true)
        heroRow.addView(
            cover,
            LinearLayout.LayoutParams(dp(COVER_WIDTH_DP), dp(COVER_HEIGHT_DP)).apply {
                marginEnd = dp(HERO_GAP_DP)
            },
        )

        val heroRight = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
        }
        val title = textView(recipe.name, 29f, color(R.color.on_surface), bold = true).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            letterSpacing = 0.02f
        }
        heroRight.addView(title, linearParams())
        val meta = textView(DetailContent.metaLine(recipe), 11.5f, color(R.color.on_surface_variant)).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        heroRight.addView(meta, linearParams(top = 6.5f))
        val summaryText = DetailContent.summary(recipe)
        if (summaryText.isNotEmpty()) {
            val summary = textView(summaryText, 12.5f, color(R.color.text_desc)).apply {
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
                setLineSpacing(0f, 1.45f)
                maxWidth = dp(SUMMARY_MAX_WIDTH_DP)
            }
            heroRight.addView(summary, linearParams(top = 6.5f))
        }

        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
        }
        startBtn = Widgets.primaryPill(this, DetailContent.START_LABEL, 12f).apply {
            id = View.generateViewId()
            setOnClickListener {
                startActivity(CookActivity.intent(this@DetailActivity, recipe.id))
            }
        }
        actions.addView(
            startBtn,
            linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(ACTION_HEIGHT_DP)),
        )
        tonightBtn = Widgets.ghostPill(this, DetailContent.tonightLabel(false), 12f).apply {
            id = View.generateViewId()
            setOnClickListener {
                val inMenu = store.toggleTonightMenu(recipe.uid)
                toast(if (inMenu) "已加入今晚菜单：${recipe.name}" else "已移出今晚菜单：${recipe.name}")
                updateStateButtons()
            }
        }
        actions.addView(
            tonightBtn,
            linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(ACTION_HEIGHT_DP), left = 7f),
        )
        favBtn = Widgets.ghostPill(this, DetailContent.favoriteLabel(false), 12f).apply {
            id = View.generateViewId()
            setOnClickListener {
                val nowFavorite = store.toggleFavorite(recipe.uid)
                toast(if (nowFavorite) "已收藏：${recipe.name}" else "已取消收藏：${recipe.name}")
                updateStateButtons()
            }
        }
        actions.addView(
            favBtn,
            linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(ACTION_HEIGHT_DP), left = 7f),
        )
        sourceLink = buildSourceLink().apply {
            id = View.generateViewId()
            setOnClickListener { showSourceDialog() }
        }
        actions.addView(
            sourceLink,
            linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, left = 12f),
        )
        heroRight.addView(actions, linearParams(top = 6.5f))

        heroRow.addView(heroRight, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        content.addView(heroRow, linearParams(height = dp(HERO_HEIGHT_DP), top = SECTION_GAP_DP))

        // ---- 两栏：左 必备原料 / 计算 / 小技巧；右 操作步骤 ----
        val columns = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            clipChildren = false
        }
        content.addView(
            columns,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f).apply {
                topMargin = dp(SECTION_GAP_DP)
            },
        )

        val tip = DetailTipPicker.pick(recipe, tips)
        leftScroll = buildColumnScroll()
        styleColumn(leftScroll)
        val left = DetailSections.leftColumn(this, recipe, tip) { openTip(tip) }
        leftScroll.addView(
            left.root,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT),
        )
        tipBtn = left.tipView
        columns.addView(leftScroll, LinearLayout.LayoutParams(dp(LEFT_COLUMN_WIDTH_DP), ViewGroup.LayoutParams.MATCH_PARENT))

        columns.addView(View(this), LinearLayout.LayoutParams(dp(COLUMN_GAP_DP), 1))

        rightScroll = buildColumnScroll()
        styleColumn(rightScroll)
        rightScroll.addView(
            DetailSections.rightColumn(this, recipe),
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT),
        )
        columns.addView(rightScroll, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))

        wireFocus(backBtn)
        updateStateButtons()

        addHintBar(
            root,
            listOf(
                "方向键" to "滚动",
                "◀▶" to "切换按钮 / 两栏",
                "OK" to "开始做饭 · 收藏",
                "BACK" to "返回",
            ),
            rightText = "菜谱详情 · 离线",
        )
    }

    /** 两栏滚动容器：卡底由 [styleColumn] 设，默认严格裁剪（内容不画出卡片圆角外）。 */
    private fun buildColumnScroll(): FocusableScrollView = FocusableScrollView(this).apply {
        id = View.generateViewId()
        isFillViewport = true
        clipChildren = true
        clipToPadding = true
        isVerticalScrollBarEnabled = false
        isScrollbarFadingEnabled = false
        setDesignPadding(DetailSections.COLUMN_PAD_H, DetailSections.COLUMN_PAD_V, DetailSections.COLUMN_PAD_H, DetailSections.COLUMN_PAD_V)
    }

    /**
     * 卡片背景（#1FF1813 玻璃渐变 + 圆角 26px）与聚焦态：聚焦时整卡描一圈焦点环（#FFB37A），
     * 不放大，避免两栏互相压边；同一时刻只有获得焦点的那一栏有环。
     */
    private fun styleColumn(scroll: FocusableScrollView) {
        val radius = UiScale.dpf(CARD_RADIUS_DP)
        fun normal() = TvSurfaces.card(this, CARD_RADIUS_DP)
        fun focused() = Shapes.layer(
            TvSurfaces.card(this, CARD_RADIUS_DP),
            Shapes.roundRect(Color.TRANSPARENT, radius, color(R.color.ring), UiScale.dp(1.5f).coerceAtLeast(2)),
        )
        val normalBg = normal()
        scroll.background = normalBg
        scroll.setOnFocusChangeListener { v, hasFocus ->
            scroll.background = if (hasFocus) focused() else normal()
            v.translationZ = if (hasFocus) 1f else 0f
        }
    }

    /** 焦点链路：顶栏 → 按钮组 → 两栏（左右互通；左栏滚到底可进「小技巧」）。 */
    private fun wireFocus(backBtn: TextView) {
        backBtn.nextFocusDownId = startBtn.id
        startBtn.nextFocusRightId = tonightBtn.id
        tonightBtn.nextFocusRightId = favBtn.id
        favBtn.nextFocusRightId = sourceLink.id
        tonightBtn.nextFocusLeftId = startBtn.id
        favBtn.nextFocusLeftId = tonightBtn.id
        sourceLink.nextFocusLeftId = favBtn.id
        startBtn.nextFocusDownId = rightScroll.id
        tonightBtn.nextFocusDownId = rightScroll.id
        favBtn.nextFocusDownId = rightScroll.id
        sourceLink.nextFocusDownId = rightScroll.id
        rightScroll.nextFocusUpId = startBtn.id
        rightScroll.nextFocusLeftId = leftScroll.id
        leftScroll.nextFocusRightId = rightScroll.id
        leftScroll.nextFocusUpId = backBtn.id
        val tipView = tipBtn
        if (tipView != null) {
            leftScroll.nextFocusDownId = tipView.id
            tipView.nextFocusRightId = rightScroll.id
            tipView.nextFocusUpId = leftScroll.id
        }
    }

    /** 「来源与许可 ›」：链接样式（弱文字色），聚焦时变白字 + 焦点环，不参与主操作。 */
    private fun buildSourceLink(): TextView {
        val v = textView(DetailContent.SOURCE_LINK_LABEL, 10f, color(R.color.text_tertiary)).apply {
            gravity = Gravity.CENTER_VERTICAL
            maxLines = 1
            setDesignPadding(7f, 4f, 7f, 4f)
            isClickable = true
            isFocusable = true
            isFocusableInTouchMode = false
        }
        val radius = UiScale.dpf(999f)
        val normal = Shapes.roundRect(Color.TRANSPARENT, radius)
        val focused = Shapes.layer(
            Shapes.roundRect(color(R.color.surface_focus), radius),
            Shapes.roundRect(Color.TRANSPARENT, radius, color(R.color.ring), UiScale.dp(1.5f).coerceAtLeast(2)),
        )
        v.background = Shapes.stateList(
            Shapes.STATE_FOCUSED to focused,
            Shapes.STATE_PRESSED to focused,
            Shapes.STATE_DEFAULT to normal,
        )
        v.onFocusChangeListener = View.OnFocusChangeListener { view, hasFocus ->
            v.setTextColor(color(if (hasFocus) R.color.on_surface else R.color.text_tertiary))
            view.animate()
                .scaleX(if (hasFocus) 1.03f else 1f)
                .scaleY(if (hasFocus) 1.03f else 1f)
                .setDuration(if (hasFocus) 110L else 80L)
                .start()
            view.translationZ = if (hasFocus) 1f else 0f
        }
        return v
    }

    /** 页面底：深暖底 + 右上极轻暖色径向光（不做大面积橙色填充）。 */
    private fun pageBackground(): LayerDrawable {
        val base = Shapes.gradient(
            intArrayOf(0xFF19130F.toInt(), 0xFF120E0B.toInt()),
            GradientDrawable.Orientation.TOP_BOTTOM,
            0f,
        )
        val glow = GradientDrawable().apply {
            setGradientType(GradientDrawable.RADIAL_GRADIENT)
            colors = intArrayOf(0x22FF7A2F, 0x00FF7A2F)
            gradientRadius = UiScale.dpf(300f).coerceAtLeast(1f)
        }
        return LayerDrawable(arrayOf(base, glow)).apply {
            setLayerGravity(1, Gravity.END or Gravity.TOP)
            setLayerWidth(1, dp(GLOW_WIDTH_DP))
            setLayerHeight(1, dp(GLOW_HEIGHT_DP))
        }
    }

    // ------------------------------------------------------------ 状态与交互

    private fun openTip(tip: Tip?) {
        if (tip == null) return
        startActivity(TipActivity.intent(this, tip.id))
    }

    private fun showSourceDialog() {
        val r = recipe ?: return
        DetailSourceDialog(this, r).show()
    }

    private fun updateStateButtons() {
        val r = recipe ?: return
        if (::tonightBtn.isInitialized) {
            val inMenu = store.isInTonightMenu(r.uid)
            tonightBtn.text = DetailContent.tonightLabel(inMenu)
            tonightBtn.contentDescription = if (inMenu) "已在今晚菜单，按 OK 移出" else "加入今晚菜单"
        }
        if (::favBtn.isInitialized) {
            val favorite = store.isFavorite(r.uid)
            favBtn.text = DetailContent.favoriteLabel(favorite)
            favBtn.contentDescription = if (favorite) "已收藏，按 OK 取消收藏" else "收藏这道菜"
        }
    }

    companion object {
        private const val EXTRA_RECIPE_ID = "recipe_id"

        /** 顶栏（‹ 返回 + 面包屑）高度。 */
        const val TOP_BAR_HEIGHT_DP = 23f

        /** Hero 区高度与封面尺寸（16:9：250 × 140.5）。 */
        const val HERO_HEIGHT_DP = 147f
        const val COVER_WIDTH_DP = 250f
        const val COVER_HEIGHT_DP = 140.5f

        /** Hero 封面与右侧信息之间、以及各区块之间的间距。 */
        const val HERO_GAP_DP = 16f
        const val SECTION_GAP_DP = 8f

        /** 简介最大行宽与按钮高度。 */
        const val SUMMARY_MAX_WIDTH_DP = 525f
        const val ACTION_HEIGHT_DP = 27f

        /** 两栏：左栏宽 / 栏间距 / 卡片圆角（26px）。 */
        const val LEFT_COLUMN_WIDTH_DP = 250f
        const val COLUMN_GAP_DP = 12f
        const val CARD_RADIUS_DP = 13f

        /** 背景右上暖色径向光尺寸。 */
        const val GLOW_WIDTH_DP = 560f
        const val GLOW_HEIGHT_DP = 320f

        fun intent(context: Context, recipeId: String): Intent =
            Intent(context, DetailActivity::class.java).putExtra(EXTRA_RECIPE_ID, recipeId)
    }
}
