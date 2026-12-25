package com.yexingyu.howtocook.tv

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.lifecycle.lifecycleScope
import com.yexingyu.howtocook.tv.data.PlaceholderPaletteMap
import com.yexingyu.howtocook.tv.data.Recipe
import com.yexingyu.howtocook.tv.ui.CategoryScene
import com.yexingyu.howtocook.tv.ui.DetailContent
import com.yexingyu.howtocook.tv.ui.DetailFocusArea
import com.yexingyu.howtocook.tv.ui.DetailSections
import com.yexingyu.howtocook.tv.ui.FocusTier
import com.yexingyu.howtocook.tv.ui.FocusVisual
import com.yexingyu.howtocook.tv.ui.FocusableScrollView
import com.yexingyu.howtocook.tv.ui.Fonts
import com.yexingyu.howtocook.tv.ui.HintBarView
import com.yexingyu.howtocook.tv.ui.RecipeCoverView
import com.yexingyu.howtocook.tv.ui.Shapes
import com.yexingyu.howtocook.tv.ui.StepRowHolder
import com.yexingyu.howtocook.tv.ui.TextMetrics
import com.yexingyu.howtocook.tv.ui.TvActivity
import com.yexingyu.howtocook.tv.ui.TvRadii
import com.yexingyu.howtocook.tv.ui.TvSurfaces
import com.yexingyu.howtocook.tv.ui.UiScale
import com.yexingyu.howtocook.tv.ui.color
import com.yexingyu.howtocook.tv.ui.designTextSize
import com.yexingyu.howtocook.tv.ui.frameParams
import com.yexingyu.howtocook.tv.ui.linearParams
import com.yexingyu.howtocook.tv.ui.setDesignPadding
import com.yexingyu.howtocook.tv.ui.textView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 菜谱详情页（0.5.0-dev「精简」手测必修 §11.5–§11.7 落地）：
 * - 屏底：`newRoot()` 挂的 [com.yexingyu.howtocook.tv.ui.EmberBackdrop]（`bg_1 → bg_0` 渐层 + 右上主光 + 左下环境光 + 暗角），
 *   本页不再覆盖不透明底；
 * - 顶栏：`‹ 返回` 药丸（12 设计 sp / 24 设计 dp 高）+ 面包屑 `分类 › 菜名`（12 设计 sp `t_3`）；
 * - Hero（v0.5.1 §3）：左**成品大图** 300×169 设计 dp（600×338px，16:9，圆角 14 设计 dp）套一圈暖晕
 *   （[TvSurfaces.photoGlow]）+ 1px `line_2` 描边（全页唯一描边）；右菜名 29 设计 sp（58px）800 / 1.1 →
 *   元信息一行（`图标 + 数值`：时间 / 难度 / 份量 / 热量，见 [DetailContent.metaItems]；时间只用现有
 *   `estimatedMinutes`，**无时长数据时整项隐藏、不写「时长未知」**）→ 简介 12.5 设计 sp（25px）× 2 行 → 动作行高 26 设计 dp（52px）：
 *   `加入今晚菜单`（主按钮，默认焦点；已加入显示 `✓ 已在今晚菜单`）· `收藏`（ghost）—— vc25 起动作行只剩这两个按钮
 *   （旧的来源链接 UI 入口已删，数据层 attribution / 许可文本未动）；
 *   按钮 / 链接内边距 ≥ 6 设计 dp，焦点环不压字；**没有任何做饭入口**；
 * - 焦点顺序（vc20d：底部「小技巧」行已整行删除）：默认焦点 = `加入今晚菜单` → ↓ 落右栏内容顶部的「步骤区」焦点锚点
 *   `stepsAnchor`（普通 focusable View，1 设计 dp 高、透明；获焦时整栏 3px ring + `card_2` 淡底、提示条 `方向键 滚动步骤`，
 *   ↑↓ 由锚点按键驱动 [rightScroll] 滚动步骤区）→ 步骤区滚到底 ↓ **原地停住**（不再跳任何行）→ 滚到顶 ↑ 回动作行
 *   → 动作行 ↑ 回 `‹ 返回`；左栏「必备原料」（`leftScroll`，同样整栏焦点环）与步骤栏经 ◀▶ 互换
 *   （`leftScroll.nextFocusRightId = stepsAnchor.id`、`stepsAnchor.nextFocusLeftId = leftScroll.id`），各自滚动（overlay 细滚动条）；
 * - 底部提示条（§11.6）：随焦点切换文案（[DetailActivity.refreshHints] + [DetailContent.hintsFor]）——
 *   `OK 加入今晚菜单`（已加入 → `OK 移出今晚菜单`）/ `OK 收藏` / `方向键 滚动步骤` / `方向键 滚动原料`，
 *   右端固定 `菜谱详情 · 离线`；
 * - 两栏（vc26 等高：`columns` 占满剩余高度，`leftScroll` / `rightScroll` 都 `MATCH_PARENT` 高、等宽规则不变，
 *   卡片内层 root 用 `isFillViewport = true` 撑满视口 → 两卡 top/bottom 完全对齐、短内容左卡也撑到同高；
 *   内容长时各自在栏内滚动）：左「必备原料」（两列对齐 + 极淡细线分隔 + 份量写标题旁）
 *   与右「操作步骤」（标题 `操作步骤 · 共 N 步` + `附注 M 条`、全局连续编号 20 设计 dp 列、步骤正文 12.5 设计 sp /
 *   行距 1.45、时间 / 火力 / 状态词加粗、数字 / 单位词 amber_accent 小面积着色、不截断不折叠、**当前步骤整块高亮
 *   （amber_soft 淡底 + 左侧 amber_accent 小竖条，随阅读区滚动更新，不是焦点环）**）+ 附加内容（菜谱原文提示 / 小贴士保留）；
 * - 栏焦点外观（vc20d + vc20e）：焦点在原料栏 / 步骤栏 → 整栏 3px `ring` 焦点环（滚动容器 **视口坐标 overlay**
 *   `overlayFocusRing`，固定覆盖栏顶→栏底、不随滚动移动）+ `card_2` 淡底（内容经视口裁剪，覆盖整栏可视区），
 *   全屏同时只有一个环；两栏各自右侧 overlay 细滚动条（视口坐标自绘、暖棕 `t_3` 低对比、宽 2.5 设计 dp、圆角、
 *   不占位不压字、内容不足一屏隐藏）；
 * - 视觉（v0.5.1 方案 B「晨光暖纸」浅色）：颜色全部取 `R.color.*` token、卡片与圆角走 [TvSurfaces] / [TvRadii]，
 *   本页不写十六进制色值——屏底 `bg_0` / `bg_1`（[EmberBackdrop]）、两栏白卡 `card_0` + 1px `line_1`（[TvSurfaces.card]）、
 *   主文 `t_1`、次文 `t_2`、弱文 `t_3`、暖橙 `amber_accent`（只染步骤内数字 / 单位词与当前步骤左竖条）、
 *   焦点环 `ring` 3px（[TvRadii.ringPx]）；一屏只有一个焦点环、不出现原始 Markdown 与内部设计标签。
 */
class DetailActivity : TvActivity() {

    private lateinit var root: FrameLayout
    private lateinit var loadingView: TextView
    private lateinit var tonightBtn: TextView
    private lateinit var favBtn: TextView
    private lateinit var leftScroll: FocusableScrollView
    private lateinit var rightScroll: FocusableScrollView
    private lateinit var leftCard: FrameLayout
    private lateinit var rightCard: FrameLayout
    private var stepsAnchor: View? = null
    private var stepRows: List<StepRowHolder> = emptyList()
    private var activeStep: Int = -1
    private var stepsFocused: Boolean = false
    private var hintBar: HintBarView? = null
    private var focusArea: DetailFocusArea = DetailFocusArea.TONIGHT

    private var recipe: Recipe? = null
    private var palettes: PlaceholderPaletteMap? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        root = newRoot()
        setContentView(root)
        loadingView = textView(getString(R.string.main_status_loading), 14f, color(R.color.t_2)).apply {
            // TextView 自身 gravity 默认 START/TOP：width = MATCH_PARENT 时文字会靠左上 → 显式水平 + 垂直居中
            gravity = Gravity.CENTER
        }
        // frameParams 第 1 个位置参数是 width（Int），居中必须用命名参数 gravity，否则宽度被当成 Gravity 值 → 变窄竖排
        root.addView(loadingView, frameParams(gravity = Gravity.CENTER))
        loadRecipe()
    }

    override fun onResume() {
        super.onResume()
        if (recipe != null) {
            // updateStateButtons 末尾会 refreshHints()：让提示条与当前焦点 / 按钮状态保持一致
            updateStateButtons()
            root.post {
                if (currentFocus == null && ::tonightBtn.isInitialized) tonightBtn.requestFocus()
            }
        }
    }

    private fun loadRecipe() {
        val recipeId = intent.getStringExtra(EXTRA_RECIPE_ID)
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    // vc29 冷启动提速：宋体 600/700 + ZCOOL 在 IO 线程预热解析（Fonts 内部 @Volatile 缓存），
                    // 主线程 buildContent 首次 serifBold/serifSemiBold/tagline 直接命中缓存，不在主线程解析字体
                    val app = applicationContext
                    Fonts.serifBold(app)
                    Fonts.serifSemiBold(app)
                    Fonts.tagline(app)
                    val catalog = repo.preload()
                    Pair(catalog.palettes, recipeId?.let { repo.recipeById(it) })
                }
            }
            result.fold(
                onSuccess = { (paletteMap, found) ->
                    palettes = paletteMap
                    if (found == null) {
                        loadingView.text = "找不到这道菜谱 · 按 BACK 返回"
                        return@fold
                    }
                    recipe = found
                    store.markViewed(found.uid)
                    buildContent(found)
                    tonightBtn.post { if (!tonightBtn.isFocused) tonightBtn.requestFocus() }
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
        // 屏底交回 newRoot() 挂的 EmberBackdrop（root.background 不会被 removeAllViews 清掉）：本页不再覆盖不透明底

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setDesignPadding(TvActivity.SAFE_SIDE_DP, TvActivity.SAFE_TOP_DP, TvActivity.SAFE_SIDE_DP, 0f)
            clipChildren = false
        }
        // 必须显式 MATCH_PARENT：content 里有 weight=1 的两栏，父容器若 WRAP_CONTENT 会把两栏压成 0 高；
        // vc29 底部安全区：在共用 CONTENT_BOTTOM_MARGIN_DP 之上再留 DETAIL_BOTTOM_INSET_DP（视口底距提示条 18 设计 dp），
        // 配合两栏内容底部 COLUMN_BOTTOM_SAFE_DP，滚到底时最后一条完整显示在裁切线 / 提示条之上
        root.addView(
            content,
            frameParams(
                height = ViewGroup.LayoutParams.MATCH_PARENT,
                bottom = TvActivity.CONTENT_BOTTOM_MARGIN_DP + DETAIL_BOTTOM_INSET_DP,
            ),
        )

        // ---- 帖头（vc28「宋韵食帖 A」）：左 封面纸相框 + 图注；右 返回/面包屑/帖号 + 标题行（菜名 + 印章 + 分类水彩小景）
        //      + 事实条 + 摘要 + 动作行 ----
        val heroRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.TOP
            clipChildren = false
        }

        // 左：封面纸相框（纸白内衬 5 设计 dp + 1px rule_main + 圆角 3 设计 dp + 轻阴影）+ 图注
        val photoCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
        }
        val frame = FrameLayout(this).apply {
            // 相框走公共主题 helper：paper_frame + 1px rule_main + 圆角 3 设计 dp + 10% 轻阴影
            background = TvSurfaces.frame(this@DetailActivity, TvRadii.FRAME_DP)
            setDesignPadding(PHOTO_FRAME_PAD_DP, PHOTO_FRAME_PAD_DP, PHOTO_FRAME_PAD_DP, PHOTO_FRAME_PAD_DP)
            clipChildren = false
        }
        val cover = RecipeCoverView(this, cornerRadiusDesign = PHOTO_INNER_RADIUS_DP)
        cover.bind(recipe, paletteMap, full = true)
        frame.addView(cover, FrameLayout.LayoutParams(dp(COVER_WIDTH_DP), dp(COVER_HEIGHT_DP)))
        val frameW = dp(COVER_WIDTH_DP + PHOTO_FRAME_PAD_DP * 2f)
        val frameH = dp(COVER_HEIGHT_DP + PHOTO_FRAME_PAD_DP * 2f)
        photoCol.addView(frame, LinearLayout.LayoutParams(frameW, frameH))
        val captionRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
        }
        captionRow.addView(
            textView(DetailContent.photoCaptionLeft(recipe), CAPTION_SP, color(R.color.t_3)).apply {
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            },
            linearParams(width = 0).apply { weight = 1f },
        )
        val captionRight = DetailContent.photoCaptionRight(recipe)
        if (captionRight.isNotEmpty()) {
            captionRow.addView(
                textView(captionRight, CAPTION_SP, color(R.color.t_3)).apply { maxLines = 1 },
                linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, left = 6f),
            )
        }
        photoCol.addView(
            captionRow,
            LinearLayout.LayoutParams(frameW, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(3f) },
        )
        heroRow.addView(
            photoCol,
            LinearLayout.LayoutParams(frameW, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = dp(HERO_GAP_DP)
            },
        )

        val heroRight = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.TOP
            clipChildren = false
        }

        // 面包屑行：‹ 返回 ghost 小胶囊（1px rule_strong 圆角 4 设计 dp）+ 面包屑（分类 · 菜名）+ 右端 ZCOOL 帖号
        val crumbRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
        }
        val backBtn = buildBackPill().apply {
            id = View.generateViewId()
            setOnClickListener { finish() }
        }
        crumbRow.addView(
            backBtn,
            linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(BACK_PILL_HEIGHT_DP)),
        )
        val crumb = textView(DetailContent.crumb(recipe), CRUMB_SP, color(R.color.t_3)).apply {
            gravity = Gravity.CENTER_VERTICAL
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            letterSpacing = 0.03f
        }
        crumbRow.addView(crumb, linearParams(width = 0, left = 8f).apply { weight = 1f })
        val folio = textView(DetailContent.folioText(recipe), FOLIO_SP, color(R.color.t_3)).apply {
            typeface = Fonts.tagline(this@DetailActivity)
            gravity = Gravity.CENTER_VERTICAL
            maxLines = 1
            letterSpacing = 0.1f
        }
        crumbRow.addView(folio, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, left = 8f))
        heroRight.addView(
            crumbRow,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(CRUMB_ROW_HEIGHT_DP)),
        )

        // 标题行：菜名 serifBold 52 设计 sp（字距 ≈3 设计 dp）+ 25 设计 dp seal_shi + 右端 52 设计 dp 分类水彩小景
        heroRight.addView(buildTitleRow(recipe), linearParams(top = HERO_TITLE_TOP_DP))

        // 事实条：约 X 分钟 ｜ 难度 ★★★★ ｜ 570 大卡 · 估算（无时长数据时隐藏时间项，不写「时长未知」）
        buildFactsRow(recipe)?.let { heroRight.addView(it, linearParams(top = 4f)) }

        // 摘要（sans 12 设计 sp / 行高 1.55，≤2 行截断）
        val summaryText = DetailContent.summary(recipe)
        if (summaryText.isNotEmpty()) {
            val summary = textView(summaryText, BODY_SP, color(R.color.t_2)).apply {
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
                setLineSpacing(0f, 1.55f)
                maxWidth = dp(SUMMARY_MAX_WIDTH_DP)
            }
            heroRight.addView(summary, linearParams(top = 5f))
        }

        // 动作行：加入今晚菜单（墨底主按钮 28 设计 dp / 圆角 4 设计 dp）+ 收藏（ghost 1px rule_strong）
        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
        }
        tonightBtn = buildActionPill(DetailContent.tonightLabel(false), primary = true).apply {
            id = View.generateViewId()
            setOnClickListener {
                val inMenu = store.toggleTonightMenu(recipe.uid)
                toast(if (inMenu) "已加入今晚菜单：${recipe.name}" else "已移出今晚菜单：${recipe.name}")
                updateStateButtons()
            }
        }
        actions.addView(
            tonightBtn,
            linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(ACTION_HEIGHT_DP)),
        )
        favBtn = buildActionPill(DetailContent.favoriteLabel(false), primary = false).apply {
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
        // vc25：动作行只剩「加入今晚菜单」「收藏」（旧来源链接 UI 入口已删；数据层 attribution / 许可未动）
        heroRight.addView(actions, linearParams(top = 6f))

        heroRow.addView(heroRight, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        content.addView(heroRow, linearParams())

        // ---- 书页两栏（vc28）：等高 top/bottom 对齐、竖双线分隔、各自内部滚动 ----
        val columns = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.TOP
            clipChildren = false
        }
        content.addView(
            columns,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f).apply {
                topMargin = dp(SECTION_GAP_DP)
            },
        )

        // vc32 G-06：两栏栏头固定在各自 ScrollView 之外的顶部（只滚内容）——
        // 栏卡 = 非滚动外壳（焦点淡底挂这里）；ScrollView 撑满栏卡 + paddingTop = 栏头高（内容从栏头下方开始、被裁剪在栏头下）；
        // 固定栏头叠在滚动容器上方（FrameLayout 后加 → 画在最上层）。
        val left = DetailSections.leftColumn(this, recipe)
        leftCard = buildColumnShell()
        leftScroll = buildColumnScroll()
        leftScroll.setPadding(0, left.headerHeightPx, 0, 0)
        leftScroll.addView(
            left.root,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT),
        )
        leftCard.addView(
            leftScroll,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT),
        )
        leftCard.addView(
            left.header,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, left.headerHeightPx, Gravity.TOP),
        )
        // vc26 两栏等高保留：columns 占满剩余高度，左右栏卡 / 滚动容器都 MATCH_PARENT 高 + isFillViewport=true
        columns.addView(leftCard, LinearLayout.LayoutParams(dp(LEFT_COLUMN_WIDTH_DP), ViewGroup.LayoutParams.MATCH_PARENT))

        // 两栏之间竖双线（rule_strong + rule_weak，宽 3 设计 dp，左右各 11 设计 dp 间距）
        columns.addView(
            DetailSections.verticalDoubleRule(this),
            LinearLayout.LayoutParams(dp(DOUBLE_DIVIDER_WIDTH_DP), ViewGroup.LayoutParams.MATCH_PARENT).apply {
                leftMargin = dp(COLUMN_GAP_DP)
                rightMargin = dp(COLUMN_GAP_DP)
            },
        )

        val right = DetailSections.rightColumn(this, recipe)
        rightCard = buildColumnShell()
        rightScroll = buildColumnScroll()
        rightScroll.setPadding(0, right.headerHeightPx, 0, 0)
        rightScroll.addView(
            right.root,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT),
        )
        rightCard.addView(
            rightScroll,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT),
        )
        rightCard.addView(
            right.header,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, right.headerHeightPx, Gravity.TOP),
        )
        stepsAnchor = right.stepsAnchor
        columns.addView(rightCard, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))
        // 当前步骤整块高亮（淡底 card_2 + 左侧小竖条）：阅读区滚动时高亮最靠顶的步骤，不是焦点环
        stepRows = right.stepRows
        if (stepRows.isNotEmpty()) {
            rightScroll.setOnScrollChangeListener { _, _, scrollY, _, _ -> updateActiveStep(scrollY) }
            rightScroll.post { updateActiveStep(rightScroll.scrollY) }
        }

        wireFocus(backBtn)
        // 两栏聚焦外观（vc20d）：焦点落原料栏（leftScroll）/ 步骤栏（stepsAnchor）→ 整栏 3px ring + card_2 淡底；
        // 先挂栏外观，再由 bindHints 包装（两者串在 onFocusChangeListener 链上，互不覆盖）
        bindColumnFocus(leftScroll, leftCard, leftScroll)
        stepsAnchor?.let { anchor -> bindColumnFocus(anchor, rightCard, rightScroll) }
        // 底部提示条随焦点变化（§11.6）：默认在主操作「加入今晚菜单」→ 只写 OK 的真实动作
        bindHints(backBtn, DetailFocusArea.BACK)
        bindHints(tonightBtn, DetailFocusArea.TONIGHT)
        bindHints(favBtn, DetailFocusArea.FAVORITE)
        bindHints(leftScroll, DetailFocusArea.INGREDIENTS)
        bindHints(rightScroll, DetailFocusArea.STEPS)
        stepsAnchor?.let { bindHints(it, DetailFocusArea.STEPS) }
        // vc32 G-01：步骤栏焦点态（未聚焦步骤栏不显示当前步高亮；stepsAnchor / 步骤浏览中才启用）
        bindStepsFocusState(rightScroll)
        stepsAnchor?.let { bindStepsFocusState(it) }
        hintBar = addHintBar(
            root,
            DetailContent.hintsFor(DetailFocusArea.TONIGHT),
            rightText = "",
        )
        updateStateButtons()
    }

    /**
     * 栏焦点外观（vc20d + vc20e 修复）：焦点落在原料栏（`leftScroll`）/ 步骤栏（`stepsAnchor`）时——
     * - 该栏卡片底换成 `card_2` 淡底亮起（[DetailSections.columnFocusedBackground]），失焦回白卡
     *   （[DetailSections.columnNormalBackground]）；
     * - 对应滚动容器的 **`overlayFocusRing`**（视口坐标 overlay，不随 scrollY 移动）画整栏 3px 暖橙焦点环
     *   （[DetailSections.columnFocusRing]，`ring` token），失焦置空 → 全屏同时只有一个环；
     *   注意**不能用 `View.foreground`**：滚动容器的 foreground 画在滚动后的画布上，滚到底会随内容上移、只包住半栏
     *   （vc20d 主盒复检 `vc20d-detail-steps-bottom.png` 的根因）。
     */
    private fun bindColumnFocus(focusView: View, card: View, scroll: FocusableScrollView) {
        val normal = DetailSections.columnNormalBackground(this)
        val focused = DetailSections.columnFocusedBackground(this)
        val ring = DetailSections.columnFocusRing(this)
        focusView.onFocusChangeListener = View.OnFocusChangeListener { _, hasFocus ->
            card.background = if (hasFocus) focused else normal
            scroll.overlayFocusRing = if (hasFocus) ring else null
            scroll.invalidate()
        }
    }

    /**
     * vc32 G-06：栏卡外壳（非滚动，栏焦点淡底 / 整栏等高挂在它上面）；栏头与 ScrollView 叠放在同一外壳里，
     * 栏头固定在 ScrollView 之外顶部，滚动只发生在栏头下方的内容区。
     */
    private fun buildColumnShell(): FrameLayout = FrameLayout(this).apply {
        clipChildren = false
        background = DetailSections.columnNormalBackground(this@DetailActivity)
    }

    /**
     * 两栏阅读容器：**透明**（卡片底与内边距挂在内层 root，见 [DetailSections]），默认严格裁剪（内容不画出栏边界）。
     * - vc26 两栏等高：容器高 `MATCH_PARENT`（= columns 剩余高度，左右完全一致）+ `isFillViewport = true` →
     *   内容短的栏（如原料很少）卡片底也被撑满到栏底（两卡 top/bottom 对齐），内容长时各自在栏内滚动；
     * - **vc20e 裁剪 / 环位置修复**：FocusableScrollView 在 `dispatchDraw` 里显式 `clipRect` 把子内容裁在可视区
     *   （内容坐标 `scrollX/scrollY` 换算），保证滚动后步骤文字不画出栏外；栏焦点环画在**视口坐标 overlay**
     *   （`overlayFocusRing`，`canvas.translate(scrollX, scrollY)` 抵消滚动偏移），整栏从顶到底固定、不随 scrollY 上移；
     *   卡片 `card_2` 淡底铺满内容、经视口裁剪后覆盖整栏可视区；
     * - **overlay 细滚动条**（vc20d，自绘在视口坐标 overlay 里，不占布局）：暖棕 `t_3` 低对比、宽
     *   [SCROLLBAR_WIDTH_DP] 设计 dp、圆角，随滚动位置移动，内容不足一屏时隐藏（thumb 比例按各自 content/viewport）；
     *   与环一起在视口坐标绘制，不随内容偏移、不压字。
     */
    private fun buildColumnScroll(): FocusableScrollView = FocusableScrollView(this).apply {
        id = View.generateViewId()
        // 两栏等高：卡片（内层 root）小于视口时撑满到栏底（top/bottom 对齐），内容长则保持内容高度内部滚动
        isFillViewport = true
        // vc20 复检方案 B：主盒实测 ScrollView 自身聚焦不可靠 → 右栏焦点改走内容顶部的 stepsAnchor 锚点（见 DetailSections），
        // rightScroll 只负责被锚点按键驱动滚动；这里保留容器优先设置作为兜底加固
        isFocusable = true
        descendantFocusability = ViewGroup.FOCUS_BEFORE_DESCENDANTS
        clipChildren = true
        clipToPadding = true
        foreground = null
        isVerticalScrollBarEnabled = false
        isScrollbarFadingEnabled = false
        // overlay 细滚动条（自绘，不占位不压字）：颜色取 t_3 token 调 alpha（暖棕低对比），宽 2.5 设计 dp
        overlayScrollbarEnabled = true
        overlayScrollbarWidthDp = SCROLLBAR_WIDTH_DP
        overlayScrollbarColor = withAlpha(color(R.color.t_3), SCROLLBAR_ALPHA)
        // vc29（QA-VC28-02）+ vc32 G-06：视口底 16 设计 dp 纸底渐隐——中段行被裁切时渐变收尾（不再硬切半行）；
        // 滚到底时渐隐只盖住底部 32dp 安全留白里的最下 16dp，最后一步仍完整清晰
        viewportFadeHeightDp = VERTICAL_BOTTOM_FADE_DP
        // vc32 G-06：视口顶 8 设计 dp 纸底渐隐（固定栏头下方内容被裁切时柔化；同底部 fade 机制）
        viewportTopFadeHeightDp = VERTICAL_TOP_FADE_DP
        viewportFadeColor = color(R.color.bg_0)
    }

    /** 给 token 色套 alpha（不写十六进制色值）：`Color.argb(alpha, r, g, b)`。 */
    private fun withAlpha(tokenColor: Int, alpha: Int): Int =
        Color.argb(alpha, Color.red(tokenColor), Color.green(tokenColor), Color.blue(tokenColor))

    /**
     * 焦点链路（vc25：动作行只剩「加入今晚菜单 / 收藏」，旧来源入口已删；无小技巧行）：
     * 顶栏「‹ 返回」→ 动作行（加入今晚菜单 ↔ 收藏；↑ 回返回）→ **↓ 一律进「操作步骤」栏**（`stepsAnchor` 锚点，
     * 整栏 3px ring + card_2 淡底；↑↓ 滚步骤区，滚到底停住不再跳任何行）→ 滚到顶 ↑ 回动作行 → ↑ 回「‹ 返回」；
     * 原料栏（`leftScroll`，同样整栏焦点环）与步骤栏经 ◀▶ 互通；左栏 ↑ 回返回、**底部 ↓ 原地停住**（不跳步骤栏）、各自滚动。
     */
    private fun wireFocus(backBtn: TextView) {
        backBtn.nextFocusDownId = tonightBtn.id
        backBtn.nextFocusRightId = tonightBtn.id
        // 动作行：加入今晚菜单 ↔ 收藏（收藏为行尾，→ 原地停住）
        tonightBtn.nextFocusRightId = favBtn.id
        favBtn.nextFocusLeftId = tonightBtn.id
        favBtn.nextFocusRightId = favBtn.id
        // 动作行 ↑ 一律回顶栏「‹ 返回」（显式接线，不靠几何搜索）
        tonightBtn.nextFocusUpId = backBtn.id
        favBtn.nextFocusUpId = backBtn.id
        // 步骤栏焦点目标 = 右栏顶部焦点锚点 stepsAnchor（方案 B；不再依赖 ScrollView 自身聚焦）
        val anchor = stepsAnchor
        if (anchor != null) {
            tonightBtn.nextFocusDownId = anchor.id
            favBtn.nextFocusDownId = anchor.id
            anchor.nextFocusUpId = tonightBtn.id
            anchor.nextFocusLeftId = leftScroll.id
            anchor.nextFocusRightId = anchor.id
            // 无小技巧行：步骤区滚到底 ↓ 原地停住（不跳任何行）
            anchor.nextFocusDownId = anchor.id
            leftScroll.nextFocusRightId = anchor.id
            wireAnchorKeys(anchor)
        } else {
            // 兜底（理论上 anchor 恒存在）：沿用旧的 rightScroll 目标
            tonightBtn.nextFocusDownId = rightScroll.id
            favBtn.nextFocusDownId = rightScroll.id
            leftScroll.nextFocusRightId = rightScroll.id
        }
        // 原料栏（leftScroll）自身聚焦（vc20f）：←/→ 两栏互换、↑ 回返回；
        // **底部 ↓ 原地停住**（不跳步骤栏——只有 ←/→ 才在两栏间切换，沿用 nextFocusDownId 指向自身）
        leftScroll.nextFocusUpId = backBtn.id
        leftScroll.nextFocusRightId = anchor?.id ?: rightScroll.id
        leftScroll.nextFocusLeftId = leftScroll.id
        leftScroll.nextFocusDownId = leftScroll.id
    }

    /**
     * 「步骤区」栏焦点锚点按键（vc20 复检方案 B + vc20d 去小技巧行）：
     * - ↓ → 步骤区还能往下滚就滚一档（[FocusableScrollView.SCROLL_STEP_DP] = 35 设计 dp）并消费；
     *   已滚到底则返回 false，`anchor.nextFocusDownId = anchor.id` → 焦点原地停住（不再跳任何行）；
     * - ↑ → 还能往上滚就滚一档；已滚到顶则返回 false → 系统按 `anchor.nextFocusUpId = tonightBtn.id` 回动作行；
     * - ← → 走 `anchor.nextFocusLeftId = leftScroll.id` 去原料栏（两栏互换）；→ 原地停住。
     * 提示条随焦点（bindHints STEPS）显示 `方向键 滚动步骤`；当前步骤高亮由 rightScroll 的滚动监听更新。
     */
    private fun wireAnchorKeys(anchor: View) {
        anchor.setOnKeyListener { _, keyCode, event ->
            when (keyCode) {
                KeyEvent.KEYCODE_DPAD_DOWN -> handleAnchorScrollKey(event, forward = true)
                KeyEvent.KEYCODE_DPAD_UP -> handleAnchorScrollKey(event, forward = false)
                else -> false
            }
        }
    }

    /** 锚点上的一次 ↑/↓：按下时能滚就滚一档并消费；滚不动返回 false 交给 nextFocus（到底停住 / 到顶回动作行）。 */
    private fun handleAnchorScrollKey(event: KeyEvent, forward: Boolean): Boolean {
        if (event.action != KeyEvent.ACTION_DOWN) return true
        val canScroll = rightScroll.canScrollVertically(if (forward) 1 else -1)
        if (!canScroll) return false
        val step = UiScale.dp(FocusableScrollView.SCROLL_STEP_DP).toFloat()
        rightScroll.smoothScrollBy(0, (if (forward) step else -step).toInt())
        return true
    }

    /** 焦点变化时联动底部提示条：保留控件原有的焦点动效监听（放大 / 变色），不覆盖。 */
    private fun bindHints(view: View, area: DetailFocusArea) {
        val previous = view.onFocusChangeListener
        view.onFocusChangeListener = View.OnFocusChangeListener { v, hasFocus ->
            previous?.onFocusChange(v, hasFocus)
            if (hasFocus) refreshHints(area)
        }
    }

    /**
     * vc32 G-01：步骤栏焦点态 —— 只有焦点进入步骤栏（stepsAnchor 获焦 / 步骤浏览中）才启用当前步高亮；
     * 失焦即清掉高亮（首屏默认焦点在「加入今晚菜单」时不再罩住步骤 1）。
     */
    private fun bindStepsFocusState(view: View) {
        val previous = view.onFocusChangeListener
        view.onFocusChangeListener = View.OnFocusChangeListener { v, hasFocus ->
            previous?.onFocusChange(v, hasFocus)
            stepsFocused = hasFocus
            updateActiveStep(rightScroll.scrollY)
        }
    }

    /** 按当前焦点区域（+ 今晚菜单 / 收藏状态）刷新底部提示条文案。 */
    private fun refreshHints(area: DetailFocusArea = focusArea) {
        focusArea = area
        val bar = hintBar ?: return
        val r = recipe
        bar.setHints(
            DetailContent.hintsFor(
                area,
                inTonightMenu = r != null && store.isInTonightMenu(r.uid),
                favorite = r != null && store.isFavorite(r.uid),
            ),
            rightText = "",
        )
    }

    /**
     * 帖头「‹ 返回」ghost 小胶囊（vc28）：sans bold 11 设计 sp、高 18 设计 dp、1px `rule_strong` 描边 + 圆角 4 设计 dp，
     * 聚焦 = 3px `ring` 焦点环（不放大、不改字重）；点击返回。
     */
    private fun buildBackPill(): TextView {
        val radius = UiScale.dpf(4f)
        val v = textView(DetailContent.BACK_LABEL, CRUMB_SP, color(R.color.t_1), bold = true).apply {
            gravity = Gravity.CENTER
            maxLines = 1
            setDesignPadding(8f, 0f, 8f, 0f)
            isClickable = true
            isFocusable = true
            isFocusableInTouchMode = false
        }
        v.background = FocusVisual.buttonStates(
            context = this,
            tier = FocusTier.SMALL,
            radiusDesign = TvRadii.BTN_DP,
            normalBg = Color.TRANSPARENT,
            normalStroke = color(R.color.btn_ghost_line),
            focusedBg = color(R.color.btn_ghost_bg),
        )
        return v
    }

    /**
     * 标题行（vc28 + vc30 QA-VC28-11）：菜名 `Fonts.serifBold` 基准 52 设计 sp（字距 0.06 em）——8+ 字中文长名按可用宽
     * [TITLE_MAX_WIDTH_DP] 自适应缩号（[DetailContent.titleSpFor]：52 → 34 设计 sp，步长 0.5；缩到下限仍放不下才 END），
     * 保证 374 道菜名单行完整不省略；+ 25 设计 dp `seal_shi` 印章（非焦点装饰）+ 右端 52 设计 dp 分类水彩小景
     * （`ic_cat_*`，非焦点装饰）。
     */
    private fun buildTitleRow(recipe: Recipe): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.TOP
            clipChildren = false
        }
        val nameGroup = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.TOP
            clipChildren = false
        }
        val titleSp = DetailContent.titleSpFor(recipe.name, TITLE_MAX_WIDTH_DP)
        val title = textView(recipe.name, TITLE_SP, color(R.color.ink), bold = true).apply {
            typeface = Fonts.serifBold(this@DetailActivity)
            // vc30：8+ 字长菜名自适应缩号（52 → 34 设计 sp，下限才 END）——原固定 52 会把「澳门湿版免治牛肉饭」截成「…」
            designTextSize(titleSp)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            letterSpacing = DetailContent.TITLE_LETTER_SPACING
            setLineSpacing(0f, 1.1f)
            maxWidth = dp(TITLE_MAX_WIDTH_DP)
            TextMetrics.applyCompactSafeTitle(this)
        }
        nameGroup.addView(title, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT))
        val seal = decorativeImage(R.drawable.seal_shi, "食")
        nameGroup.addView(
            seal,
            LinearLayout.LayoutParams(dp(SEAL_SIZE_DP), dp(SEAL_SIZE_DP)).apply {
                marginStart = dp(SEAL_GAP_DP)
                topMargin = dp(SEAL_TOP_MARGIN_DP)
            },
        )
        row.addView(nameGroup, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT))
        // 弹簧必须显式给极小高度：裸 View 的 onMeasure 在 AT_MOST 下会把 wrap_content 高度取成整段可用高度，
        // 曾使标题行被量成 ~900px，把事实条 / 摘要 / 动作行 / 两栏全顶出屏（vc28 主盒 P0）
        row.addView(View(this), linearParams(width = 0, height = dp(1f)).apply { weight = 1f })
        val scene = decorativeImage(sceneIconRes(DetailContent.categoryScene(recipe)), null)
        row.addView(
            scene,
            LinearLayout.LayoutParams(dp(CHAPTER_ICON_DP), dp(CHAPTER_ICON_DP)).apply { topMargin = dp(2f) },
        )
        return row
    }

    /** 纯装饰图片（印章 / 分类水彩小景）：不可聚焦、不可点、不进焦点链、无障碍忽略、无 id。 */
    private fun decorativeImage(resId: Int, desc: String?): ImageView = ImageView(this).apply {
        setImageResource(resId)
        scaleType = ImageView.ScaleType.FIT_CENTER
        isFocusable = false
        isFocusableInTouchMode = false
        isClickable = false
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        contentDescription = desc
    }

    /** 分类水彩小景映射：`res/drawable-nodpi/ic_cat_<key>.png`。 */
    private fun sceneIconRes(scene: CategoryScene): Int = when (scene) {
        CategoryScene.HUNCAI -> R.drawable.ic_cat_huncai
        CategoryScene.SUCAI -> R.drawable.ic_cat_sucai
        CategoryScene.TANGZHOU -> R.drawable.ic_cat_tangzhou
        CategoryScene.ZAOCAN -> R.drawable.ic_cat_zaocan
        CategoryScene.ZHUSHI -> R.drawable.ic_cat_zhushi
        CategoryScene.SHUICHAN -> R.drawable.ic_cat_shuichan
        CategoryScene.TIANPIN -> R.drawable.ic_cat_tianpin
        CategoryScene.YINLIAO -> R.drawable.ic_cat_yinliao
        CategoryScene.JIANGLIAO -> R.drawable.ic_cat_jiangliao
        CategoryScene.BANJIAYOU -> R.drawable.ic_cat_banjiayou
    }

    /**
     * 事实条（vc28）：`约 X 分钟 ｜ 难度 ★★★★ ｜ 570 大卡 · 估算`（竖线 1px rule_main）——
     * 星标朱砂（cinnabar），大卡数字 16 设计 sp 粗体墨色；无时长数据时隐藏时间项（不写「时长未知」），
     * 三项都没有时整行不占位（返回 null）。
     */
    private fun buildFactsRow(recipe: Recipe): LinearLayout? {
        val facts = DetailContent.facts(recipe)
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
        }
        var count = 0
        fun sep() {
            if (count == 0) return
            row.addView(
                View(this).apply { setBackgroundColor(color(R.color.rule_main)) },
                LinearLayout.LayoutParams(dp(1f).coerceAtLeast(1), dp(11f)).apply {
                    leftMargin = dp(8f)
                    rightMargin = dp(8f)
                },
            )
        }
        facts.time?.let { time ->
            sep()
            row.addView(
                textView(time, FACT_SP, color(R.color.t_3)).apply { gravity = Gravity.CENTER_VERTICAL; maxLines = 1 },
                linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT),
            )
            count++
        }
        facts.stars?.let { stars ->
            sep()
            row.addView(
                textView("难度", FACT_SP, color(R.color.t_3)).apply { gravity = Gravity.CENTER_VERTICAL; maxLines = 1 },
                linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT),
            )
            row.addView(
                textView(stars, FACT_SP, color(R.color.cinnabar), bold = true).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    letterSpacing = 0.12f
                    maxLines = 1
                },
                linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, left = 4f),
            )
            count++
        }
        facts.calories?.let { kcal ->
            sep()
            row.addView(
                textView(kcal.toString(), FACT_NUM_SP, color(R.color.t_1), bold = true).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    maxLines = 1
                },
                linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT),
            )
            row.addView(
                textView("大卡 · 估算", FACT_SP, color(R.color.t_3)).apply { gravity = Gravity.CENTER_VERTICAL; maxLines = 1 },
                linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, left = 3f),
            )
            count++
        }
        return if (count == 0) null else row
    }

    /**
     * 动作按钮（vc28）：主按钮 = 墨底（`ink`）+ 奶白字（`on_primary`）圆角 4 设计 dp；次按钮 = 透明纸白（`paper_frame`）
     * + 1px `rule_strong` 描边 + `t_1` 字；聚焦 = 3px `ring` 焦点环（不放大、不改字重）；字 sans bold 13 设计 sp。
     */
    private fun buildActionPill(text: CharSequence, primary: Boolean): TextView {
        val radius = UiScale.dpf(4f)
        val v = textView(
            text,
            ACTION_SP,
            color(if (primary) R.color.on_primary else R.color.t_1),
            bold = true,
        ).apply {
            gravity = Gravity.CENTER
            maxLines = 1
            letterSpacing = 0.02f
            setDesignPadding(PILL_CONTENT_PAD_H_DP, 0f, PILL_CONTENT_PAD_H_DP, 0f)
            isClickable = true
            isFocusable = true
            isFocusableInTouchMode = false
        }
        if (primary) {
            // 主按钮：公共 helper —— 墨底 btn_primary_bg + 1px line，聚焦 / 按下叠 3px ring（不放大）
            v.background = TvSurfaces.primaryButtonStates(this, TvRadii.BTN_DP)
        } else {
            // 次按钮：公共 helper —— 透明底 + 1px btn_ghost_line token 圆角 4 设计 dp，聚焦叠暖杏淡底 + 柔晕 + 3px ring
            v.background = FocusVisual.buttonStates(
                context = this,
                tier = FocusTier.BUTTON,
                radiusDesign = TvRadii.BTN_DP,
                normalBg = Color.TRANSPARENT,
                normalStroke = color(R.color.btn_ghost_line),
                focusedBg = color(R.color.btn_ghost_bg),
            )
        }
        return v
    }

    /**
     * 当前步骤高亮（0.5.0 收敛 P0-3 + vc32 G-01）：按各步骤行顶边 + 阅读区滚动量（纯函数
     * [DetailContent.highlightedStepIndex]）取最靠顶的步骤——**仅步骤栏获焦时启用**（未聚焦 → -1 全清），
     * 给那一行铺极淡朱砂底 + 左侧小竖条（不是焦点环）；只在游标变化时刷一遍。
     */
    private fun updateActiveStep(scrollY: Int) {
        val rows = stepRows
        if (rows.isEmpty()) return
        val index = DetailContent.highlightedStepIndex(rows.map { it.row.top }, scrollY, stepsFocused)
        if (index == activeStep) return
        activeStep = index
        rows.forEachIndexed { i, holder -> holder.setActive(i == index) }
    }

    // ------------------------------------------------------------ 状态与交互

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
        // 焦点在动作行时，按钮文案变了（加入 / 移出今晚菜单、收藏 / 取消收藏）→ 提示条同步刷新
        refreshHints()
    }

    companion object {
        private const val EXTRA_RECIPE_ID = "recipe_id"

        /** 两栏 overlay 细滚动条（保留）：宽 2.5 设计 dp、颜色 = `t_3` token 调 alpha（低对比）。 */
        const val SCROLLBAR_WIDTH_DP = 2.5f
        const val SCROLLBAR_ALPHA = 120

        /**
         * vc29（QA-VC28-02）+ vc32 G-06：两栏视口底部纸底渐隐高度（设计 dp，10 → 16）。
         * 中段行被视口裁切时柔化收尾（不再硬切半行）；滚到底时只覆盖底部安全留白的最下 16dp。
         */
        const val VERTICAL_BOTTOM_FADE_DP = 16f

        /** vc32 G-06：两栏视口顶部纸底渐隐高度（设计 dp，6–10 区间取 8）：固定栏头下方内容裁切柔化。 */
        const val VERTICAL_TOP_FADE_DP = 8f

        /**
         * vc28「宋韵食帖 A」帖头参数：
         * - 封面：图 290×161 设计 dp（16:9 近似）+ 纸白内衬 5 设计 dp + 1px `rule_main` + 圆角 3 设计 dp（内图 1.5 设计 dp）；
         * - 「‹ 返回」ghost 胶囊：高 18 设计 dp / 1px `rule_strong` / 圆角 4 设计 dp；面包屑行高 18 设计 dp。
         */
        const val COVER_WIDTH_DP = 290f
        const val COVER_HEIGHT_DP = 161f
        const val PHOTO_FRAME_PAD_DP = 5f
        const val PHOTO_FRAME_RADIUS_DP = 3f
        const val PHOTO_INNER_RADIUS_DP = 1.5f
        const val HERO_GAP_DP = 20f
        const val HERO_TITLE_TOP_DP = 4f
        const val SECTION_GAP_DP = 8f
        const val CRUMB_ROW_HEIGHT_DP = 18f
        const val BACK_PILL_HEIGHT_DP = 18f

        /** 字号（设计 sp）：菜名 52 serifBold / 面包屑·帖号 11 / 图注 10 / 事实条 11（数字 16 粗体）/ 摘要 12 / 按钮 13。 */
        const val TITLE_SP = 52f
        const val TITLE_MAX_WIDTH_DP = 430f
        const val CRUMB_SP = 11f
        const val FOLIO_SP = 11f
        const val CAPTION_SP = 10f
        const val FACT_SP = 11f
        const val FACT_NUM_SP = 16f
        const val BODY_SP = 12f
        const val ACTION_SP = 13f

        /** 标题行：25 设计 dp `seal_shi` 印章（距菜名 10 设计 dp、上偏移 6 设计 dp）+ 52 设计 dp 分类水彩小景。 */
        const val SEAL_SIZE_DP = 25f
        const val SEAL_GAP_DP = 10f
        const val SEAL_TOP_MARGIN_DP = 6f
        const val CHAPTER_ICON_DP = 52f

        /** 简介最大行宽与动作行高度（28 设计 dp 圆角 4 设计 dp）；按钮横向内边距 12 设计 dp（环不压字）。 */
        const val SUMMARY_MAX_WIDTH_DP = 540f
        const val ACTION_HEIGHT_DP = 28f
        const val PILL_CONTENT_PAD_H_DP = 12f
        const val PILL_CONTENT_PAD_V_DP = 6f

        /** 书页两栏：左栏宽 264 设计 dp / 两栏竖双线宽 3 设计 dp / 竖双线左右各 11 设计 dp 间距。 */
        const val LEFT_COLUMN_WIDTH_DP = 264f
        const val DOUBLE_DIVIDER_WIDTH_DP = 3f
        const val COLUMN_GAP_DP = 11f
        const val CARD_RADIUS_DP = DetailSections.COLUMN_RADIUS_DP

        /**
         * vc29 详情底部额外 inset（设计 dp）：叠在共用 [TvActivity.CONTENT_BOTTOM_MARGIN_DP]（38）之上 →
         * 内容 / 滚动视口底边 = 屏底 46 设计 dp，提示条高 28 设计 dp → 视口底与提示条顶留 18 设计 dp（≈48px），
         * 不再「紧贴底部提示条」；两栏内容底部另有 [DetailSections.COLUMN_BOTTOM_SAFE_DP]（16）。
         */
        const val DETAIL_BOTTOM_INSET_DP = 8f

        fun intent(context: Context, recipeId: String): Intent =
            Intent(context, DetailActivity::class.java).putExtra(EXTRA_RECIPE_ID, recipeId)
    }
}
