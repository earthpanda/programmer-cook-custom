package com.yexingyu.howtocook.tv.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextUtils
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.yexingyu.howtocook.tv.R
import com.yexingyu.howtocook.tv.data.Recipe
import com.yexingyu.howtocook.tv.logic.StepCopy

/**
 * 操作步骤行的高亮控制器（vc28「宋韵食帖」当前步：浅朱砂底 + 朱砂左条）：
 * 阅读区滚动时由 [com.yexingyu.howtocook.tv.DetailActivity] 按「最靠顶步骤」调用 [setActive]，
 * 高亮 = `cinnabar_soft` 淡底 + 左侧 2 设计 dp 朱砂竖条（[ActiveStepDrawable]）——**不是焦点环**，不抢全屏唯一焦点。
 */
class StepRowHolder internal constructor(
    val row: LinearLayout,
    private val activeBackground: Drawable,
) {
    /** true = 当前步骤（浅朱砂底 + 朱砂左条）；false = 普通正文行（无底）。 */
    fun setActive(active: Boolean) {
        row.background = if (active) activeBackground else null
    }
}

/** 右栏构建结果：滚动内容根 + 固定在 ScrollView 外的栏头 + 步骤行（当前步高亮用）+ 步骤区焦点锚点。 */
data class DetailRightColumn(
    val root: LinearLayout,
    val header: LinearLayout,
    val headerHeightPx: Int,
    val stepRows: List<StepRowHolder> = emptyList(),
    val stepsAnchor: View? = null,
)

/** 左栏构建结果：滚动内容根 + 固定在 ScrollView 外的栏头（vc32 G-06）。 */
data class DetailIngredientsColumn(
    val root: LinearLayout,
    val header: LinearLayout,
    val headerHeightPx: Int,
)

/**
 * 详情页两栏内容（vc28「宋韵食帖 A」：书页两栏 · 宋体只做标题/序号/栏名，黑体做正文/数值，朱砂只点序号/印章/星/步骤号）：
 * - 两栏无纸卡盒子：直接排在纸底上，栏头 = 朱砂序号（壹/贰 serifBold 18）+ 朱砂竖杠 + serifSemiBold 18 标题 + 右侧 sans 辅助；
 *   栏头下细双线；**vc32 G-06：栏头固定在各自 ScrollView 之外顶部（只滚内容）**；两栏之间竖双线（[verticalDoubleRule]）；
 *   等高 top/bottom 对齐由 DetailActivity 保证（各自内部滚动）；
 * - 原料行：名称 sans bold 12 设计 sp + 用量 sans 11.5 设计 sp 右对齐，行底点线（[DottedRuleView]）；「可额外」cinnabar 标签 +
 *   可选食材（cinnabar 名称 / t_3 用量）；无用量右列留空；
 * - 阶段小标题：朱砂方点 4 设计 dp + serifSemiBold 14 设计 sp；步骤：朱砂序号 sans bold（独立 20 设计 dp 列）+ 正文 12 设计 sp
 *   （时间 / 火力 / 状态词加粗，数字 / 单位词用 `cinnabar` 小面积着色，沿用 [StepSpans]）；当前步浅朱砂底 + 朱砂左条；
 * - 左栏底部引文：2 设计 dp 朱砂竖条 + ZCOOL 小楷引文（[Fonts.tagline]）+ 17 设计 dp `seal_wei` 印章（非焦点装饰）；
 * - 栏焦点外观：焦点落某栏 → 整栏 3px `ring` 焦点环（焦点橙 token 不变）+ `paper_frame` 轻底（[columnFocusedBackground]），
 *   全屏同时只有一个环；未聚焦透明；overlay 环 / 细滚动条由 [FocusableScrollView] 视口坐标绘制。
 * - 保留：无小技巧行、无来源入口、无焦点放大、`stepsAnchor` 锚点、附加内容（菜谱原文提示）保留。
 */
object DetailSections {

    /** 栏内左右内边距（设计 dp，vc32 G-06：≥8，焦点橙环不贴正文；父容器整体宽度不变）。 */
    const val COLUMN_PAD_H = 8f

    /** 固定栏头顶部内边距（设计 dp）。 */
    const val COLUMN_PAD_V = 4f

    /** 栏头下细双线的上下留白（设计 dp）。 */
    const val HEADER_RULE_GAP_TOP_DP = 2f
    const val HEADER_RULE_GAP_BOTTOM_DP = 3f

    /**
     * vc29 底部安全留白（设计 dp）：两栏滚动内容底部统一 **32 设计 dp**（≈85px @主盒）——
     * 满足 QA-VC28-02「≥ 一整行高度差值」：单行步骤行高 ≈ 5+18.6+5 ≈ 29 设计 dp，32dp 保证滚到底时最后一条
     * 完整显示在视口裁切线 / 底部提示条之上（不半行、不贴条），首屏中段被切的行由视口底部 10dp 渐隐遮罩柔化；
     * 左栏（原料）用同一常量（底部收尾尾注钉在同一基线，见 [DetailContent.ingredientsTail]）。
     */
    const val COLUMN_BOTTOM_SAFE_DP = 32f

    /** 栏焦点环圆角（设计 dp）：A 稿统一 4 设计 dp。 */
    const val COLUMN_RADIUS_DP = 4f

    /** 栏头行最小安全高度（设计 dp）：18sp 宋体 600 → 29dp（vc36 UI-004，原 22dp 切底）。 */
    val HEAD_ROW_HEIGHT_DP = TextMetrics.safeSerifHeightDp(HEAD_SP)

    /** 步骤编号列宽 / 编号与正文间距（设计 dp）：20 编号列 + 5 间距（两位数不换行）。 */
    const val STEP_NUM_WIDTH_DP = 20f
    const val STEP_NUM_GAP_DP = 5f

    /** 步骤行内边距（设计 dp）。 */
    const val STEP_ROW_PAD_H_DP = 4f
    const val STEP_ROW_PAD_V_DP = 5f

    /** 当前步骤高亮的左侧朱砂竖条宽度（设计 dp）与淡底圆角（设计 dp）。 */
    const val STEP_BAR_WIDTH_DP = 2f
    const val STEP_HIGHLIGHT_RADIUS_DP = 2f

    /** 原料两列：名称列 weight=1（左列内自然折行），用量列 wrap_content 右对齐；上限 150 设计 dp 防挤没名称列。 */
    const val INGREDIENT_NAME_WEIGHT = 1f
    const val INGREDIENT_COL_GAP_DP = 6f
    const val INGREDIENT_AMOUNT_MAX_WIDTH_DP = 150f

    /** 右栏「步骤区」焦点锚点（vc20 复检方案 B，保留）：普通 focusable View，1 设计 dp 高、宽 match_parent、透明不绘制。 */
    const val STEPS_ANCHOR_HEIGHT_DP = 1f
    const val STEPS_ANCHOR_DESCRIPTION = "步骤区"

    /** 阶段小标题朱砂方点（设计 dp）与引文朱砂竖条宽度（设计 dp）、引文印章尺寸（设计 dp）。 */
    const val STAGE_DOT_DP = 4f
    const val QUOTE_BAR_WIDTH_DP = 2f
    const val QUOTE_SEAL_DP = 17f

    /** 栏焦点外观（vc28）：未聚焦透明（书页直接排纸底）/ 聚焦 `paper_frame` 轻底 + 3px `ring` 环。 */
    fun columnNormalBackground(context: Context): Drawable =
        Shapes.roundRect(Color.TRANSPARENT, UiScale.dpf(COLUMN_RADIUS_DP))

    /** 聚焦栏的轻底亮起：`paper_frame` 纸白（圆角 [COLUMN_RADIUS_DP]）。 */
    fun columnFocusedBackground(context: Context): Drawable =
        Shapes.roundRect(context.color(R.color.paper_frame), UiScale.dpf(COLUMN_RADIUS_DP))

    /** 聚焦栏整栏焦点环：3px `ring` token + 柔晕圆角描边（画在滚动容器视口坐标 overlay）。 */
    fun columnFocusRing(context: Context): Drawable =
        FocusVisual.ringDrawable(context, FocusTier.LARGE_TILE, COLUMN_RADIUS_DP)

    /** 两栏之间的竖双线（公共主题 helper [TvSurfaces.doubleRuleV]：rule_strong + rule_soft，1px + 2dp gap + 1px）。 */
    fun verticalDoubleRule(context: Context): View = View(context).apply {
        background = TvSurfaces.doubleRuleV(context)
    }

    /** 栏头 / 阶段 / 步骤 / 原料 / 辅助字阶（设计 sp）。 */
    private const val ORDINAL_SP = 18f
    const val HEAD_SP = 18f
    private const val STAGE_SP = 14f
    private const val STEP_NUM_SP = 13f
    private const val STEP_SP = 12f
    private const val ING_NAME_SP = 12f
    private const val ING_AMOUNT_SP = 11.5f
    private const val QUOTE_SP = 11f
    private const val AUX_SP = 10f
    private const val EMPTY_SP = 12f

    /** 行距：步骤 1.55（37px/24px）、原料 1.4、摘要同类。 */
    private const val STEP_LINE_SPACING = 1.55f
    private const val ROW_LINE_SPACING = 1.4f

    /**
     * 固定栏头高度（px，vc32 G-06）：栏头顶部内边距 +（右栏锚点 1dp）+ 栏头行 22dp + 细双线上下留白 + 细双线高。
     * DetailActivity 用它同时设「栏头视图高度」与滚动容器 `paddingTop`（内容从栏头下方开始、滚动态栏头不滚走）。
     */
    fun leftHeaderHeightPx(): Int = columnHeaderHeightPx(includeAnchor = false)

    fun rightHeaderHeightPx(): Int = columnHeaderHeightPx(includeAnchor = true)

    private fun columnHeaderHeightPx(includeAnchor: Boolean): Int {
        val anchor = if (includeAnchor) UiScale.dp(STEPS_ANCHOR_HEIGHT_DP).coerceAtLeast(1) else 0
        return UiScale.dp(COLUMN_PAD_V) + anchor + UiScale.dp(HEAD_ROW_HEIGHT_DP) +
            doubleRuleTotalPx() + UiScale.dp(HEADER_RULE_GAP_TOP_DP) + UiScale.dp(HEADER_RULE_GAP_BOTTOM_DP)
    }

    /**
     * 固定栏头（vc32 G-06）：栏头行 + 下方细双线，放在 ScrollView 之外的顶部（DetailActivity 叠加在滚动容器上方），
     * 滚动只发生在栏头下方的内容区。
     */
    private fun fixedHeader(context: Context, headRow: View, anchor: View?): LinearLayout {
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
            setDesignPadding(COLUMN_PAD_H, COLUMN_PAD_V, COLUMN_PAD_H, 0f)
        }
        if (anchor != null) {
            header.addView(anchor, linearParams(height = UiScale.dp(STEPS_ANCHOR_HEIGHT_DP).coerceAtLeast(1)))
        }
        header.addView(headRow, linearParams(height = ViewGroup.LayoutParams.WRAP_CONTENT))
        header.addView(
            horizontalDoubleRule(context),
            linearParams(
                height = doubleRuleTotalPx(),
                top = HEADER_RULE_GAP_TOP_DP,
                bottom = HEADER_RULE_GAP_BOTTOM_DP,
            ),
        )
        return header
    }

    /**
     * 左栏「壹｜必备原料　共 N 项」→ 细双线（固定栏头，ScrollView 外）→ 原料行（点线分隔；可选食材归「可额外」）
     * → 工具 → 引文（如有）。
     */
    fun leftColumn(context: Context, recipe: Recipe): DetailIngredientsColumn {
        // 固定栏头：朱砂序号 壹 + 竖杠 + 宋体 600 「必备原料」+ 右侧 sans 「共 N 项」（vc32 G-06：不进滚动内容）
        val header = fixedHeader(
            context,
            columnHead(context, DetailContent.ORDINAL_ONE, "必备原料", DetailContent.ingredientsAux(recipe)),
            anchor = null,
        )
        val col = columnRoot(context)

        val rows = DetailContent.mergedIngredientRows(recipe, DetailContent.amountEntries(recipe))
        val optionalNames = DetailContent.optionalIngredientNames(recipe)
        val quote = DetailContent.quoteText(recipe)
        if (rows.isEmpty()) {
            col.addView(
                context.textView("（数据里没有原料列表）", EMPTY_SP, context.color(R.color.t_3)),
                linearParams(top = 2f),
            )
        }
        var optionalHeaderAdded = false
        rows.forEach { entry ->
            when (entry.kind) {
                AmountKind.ITEM -> {
                    val optional = DetailContent.isOptionalIngredient(entry.text, optionalNames)
                    if (optional && !optionalHeaderAdded) {
                        col.addView(optionalHeader(context, DetailContent.OPTIONAL_LABEL), linearParams(top = 3f, bottom = 1f))
                        optionalHeaderAdded = true
                    }
                    col.addView(ingredientRow(context, entry.text, optional))
                    col.addView(dottedRule(context), linearParams(height = UiScale.dp(1f).coerceAtLeast(1)))
                }
                AmountKind.GROUP -> {
                    val text = entry.text.trim()
                    // 「必备原料和工具」这类通用组名不再重复显示（栏头已是必备原料）；其余组名作为低权重小标
                    if (text.isNotEmpty() && !text.contains("必备原料") && !text.contains("额外")) {
                        col.addView(
                            context.textView(text, AUX_SP, context.color(R.color.t_3)).apply { setLineSpacing(0f, 1.35f) },
                            linearParams(top = 3f),
                        )
                    }
                }
                AmountKind.NOTE -> {
                    // 第一条说明性 NOTE 已作为左栏底部「引文」呈现，不重复平铺；其余 NOTE 低权重显示
                    if (!quote.isNullOrEmpty() && DetailContent.normalizeQuote(entry.text) == quote) return@forEach
                    col.addView(
                        context.textView(entry.text, AUX_SP, context.color(R.color.t_3)).apply {
                            setLineSpacing(0f, ROW_LINE_SPACING)
                        },
                        linearParams(top = 3f),
                    )
                }
            }
        }

        // 工具：低权重一行（没有工具就不占行）
        val toolLine = DetailContent.toolLine(recipe)
        if (toolLine.isNotEmpty()) {
            col.addView(
                context.textView(toolLine, AUX_SP, context.color(R.color.t_3)).apply {
                    setLineSpacing(0f, ROW_LINE_SPACING)
                },
                linearParams(top = 4f),
            )
        }

        // 左栏底部引文（如有）：2 设计 dp 朱砂竖条 + ZCOOL 小楷引文 + 17 设计 dp seal_wei（非焦点装饰）
        quote?.takeIf { it.isNotBlank() }?.let { q ->
            col.addView(quoteRow(context, q), linearParams(top = 6f))
        }

        // vc29 QA-VC28-03：短原料菜底部大片空白 → 末尾放 weight 弹簧（高 0、权重 1；内容长时高度为 0，
        // 短内容被 isFillViewport 撑到视口高时吃满余量）+ 底部尾注（细线 + 「共 N 项 · 按人数换算」），
        // 钉在栏底、与右栏最后一步滚到底的 32dp 安全线同一基线；裸 View 显式 height=0 防 AT_MOST 量满（vc28b P0 教训）
        col.addView(
            View(context),
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f),
        )
        col.addView(tailRow(context, DetailContent.ingredientsTail(recipe)))
        return DetailIngredientsColumn(root = col, header = header, headerHeightPx = leftHeaderHeightPx())
    }

    /** 左栏底部尾注（vc29）：1px `rule_weak` 细线（weight=1）+ sans 10 设计 sp `t_3` 尾注文案。 */
    private fun tailRow(context: Context, text: String): LinearLayout {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
        }
        row.addView(
            View(context).apply { setBackgroundColor(context.color(R.color.rule_weak)) },
            LinearLayout.LayoutParams(0, TvRadii.hairlinePx(), 1f),
        )
        row.addView(
            context.textView(text, AUX_SP, context.color(R.color.t_3)).apply {
                maxLines = 1
                letterSpacing = 0.02f
            },
            linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, left = 6f),
        )
        return row
    }

    /** 右栏「贰｜操作步骤　共 N 步」→ 细双线 → 阶段（朱砂方点 + 宋体 600 14）+ 步骤（朱砂序号 + 12 设计 sp 正文）+ 附加内容。 */
    fun rightColumn(
        context: Context,
        recipe: Recipe,
    ): DetailRightColumn {
        // 步骤栏焦点锚点（vc20 方案 B 保留）：固定在右栏栏头最上方（ScrollView 外），普通 focusable View（1 设计 dp 高、透明、不可点）
        val stepsAnchor = buildStepsAnchor(context)
        // 固定栏头：朱砂序号 贰 + 竖杠 + 宋体 600 「操作步骤」+ 右侧 sans 「共 N 步 · 附注 M 条」（vc32 G-06：不进滚动内容）
        val header = fixedHeader(
            context,
            columnHead(context, DetailContent.ORDINAL_TWO, "操作步骤", DetailContent.stepsAux(recipe)),
            anchor = stepsAnchor,
        )
        val col = columnRoot(context)

        // 阶段标题行（多阶段 → `阶段 S · 标题`；单阶段只显示标题）；步骤号全局 `${index + 1}`
        val sectionCount = recipe.steps.sections.size.takeIf { it > 0 }
            ?: recipe.steps.flat.map { it.sectionIndex }.distinct().size
        var lastSectionIndex = -1
        val stepRows = ArrayList<StepRowHolder>(recipe.steps.flat.size)
        val activeBg = activeStepBackground(context)
        val flat = recipe.steps.flat
        var flatIndex = 0
        recipe.steps.flat.forEach { step ->
            val rawTitle = step.sectionTitle?.trim().orEmpty()
            if (rawTitle.isNotEmpty() && step.sectionIndex != lastSectionIndex) {
                val cleanTitle = DetailContent.cleanInline(rawTitle)
                val headingText = StepCopy.sectionHeading(step.sectionIndex, sectionCount, cleanTitle) ?: cleanTitle
                col.addView(stageRow(context, headingText), linearParams(top = if (lastSectionIndex == -1) 1f else 6f, bottom = 1.5f))
            }
            lastSectionIndex = step.sectionIndex

            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.TOP
                clipChildren = false
            }
            row.setDesignPadding(STEP_ROW_PAD_H_DP, STEP_ROW_PAD_V_DP, STEP_ROW_PAD_H_DP, STEP_ROW_PAD_V_DP)
            // 朱砂序号（sans bold，独立 20 设计 dp 列，右对齐，两位数不换行）
            val number = context.textView("${step.index + 1}", STEP_NUM_SP, context.color(R.color.cinnabar), bold = true).apply {
                gravity = Gravity.END or Gravity.TOP
                maxLines = 1
                setLineSpacing(0f, STEP_LINE_SPACING)
            }
            row.addView(
                number,
                LinearLayout.LayoutParams(UiScale.dp(STEP_NUM_WIDTH_DP), ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = UiScale.dp(STEP_NUM_GAP_DP)
                },
            )
            // 步骤正文 12 设计 sp / 行距 1.55：时间 / 火力 / 状态词加粗；数字 / 单位词朱砂小面积着色
            val body = context.textView("", STEP_SP, context.color(R.color.t_1)).apply {
                setLineSpacing(0f, STEP_LINE_SPACING)
                text = StepSpans.build(
                    text = DetailContent.cleanInline(step.text),
                    keywordColor = context.color(R.color.t_1),
                    emphasisColor = context.color(R.color.t_1),
                    keywordBold = true,
                    numberColor = context.color(R.color.cinnabar),
                )
            }
            row.addView(body, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            col.addView(row, linearParams())
            stepRows += StepRowHolder(row, activeBg)
            // 步骤间 1px rule_weak 细线（最后一步后不加）
            if (flatIndex < flat.size - 1) {
                col.addView(solidRule(context), linearParams(height = TvRadii.hairlinePx()))
            }
            flatIndex++
        }
        if (flat.isEmpty()) {
            col.addView(
                context.textView("（数据里没有操作步骤）", EMPTY_SP, context.color(R.color.t_3)),
                linearParams(top = 2f),
            )
        }

        // 附加内容（菜谱原文提示 / 小贴士保留）：朱砂方点 + 宋体 600 14 小标题 + 低权重 sans 条目
        val notes = DetailContent.noteItems(recipe)
        if (notes.isNotEmpty()) {
            col.addView(subHead(context, "附加内容"), linearParams(top = 8f, bottom = 1.5f))
            notes.forEach { note ->
                col.addView(
                    context.textView("· $note", AUX_SP, context.color(R.color.t_2)).apply {
                        setLineSpacing(0f, ROW_LINE_SPACING)
                    },
                    linearParams(top = 2f),
                )
            }
        }
        return DetailRightColumn(
            root = col,
            header = header,
            headerHeightPx = rightHeaderHeightPx(),
            stepRows = stepRows,
            stepsAnchor = stepsAnchor,
        )
    }

    /**
     * 右栏「步骤区」焦点锚点（vc20 复检方案 B）：普通 `View`（不是 ViewGroup / ScrollView）——
     * `isFocusable = true`、`isFocusableInTouchMode = false`、透明不绘制、无障碍名「步骤区」。
     */
    private fun buildStepsAnchor(context: Context): View = View(context).apply {
        id = View.generateViewId()
        isFocusable = true
        isFocusableInTouchMode = false
        isClickable = false
        setWillNotDraw(true)
        contentDescription = STEPS_ANCHOR_DESCRIPTION
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
    }

    // ------------------------------------------------------------ 小部件

    /**
     * 书页栏根：透明（纸底直接透出），内边距挂在内层 root；焦点背景 / 环由 DetailActivity 按焦点切换。
     * vc32 G-06：左右内边距 [COLUMN_PAD_H]（≥8 设计 dp，焦点橙环不贴正文；只缩内容区、不改栏整体宽度）；
     * 顶部不再留 pad（栏头在 ScrollView 外固定，滚动内容从栏头下方开始）；
     * 底部统一 [COLUMN_BOTTOM_SAFE_DP] 安全留白（左栏 / 右栏同值）：滚到底时最后一条完整显示在视口裁切线之上。
     */
    private fun columnRoot(context: Context): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        clipChildren = false
        setDesignPadding(COLUMN_PAD_H, 0f, COLUMN_PAD_H, COLUMN_BOTTOM_SAFE_DP)
        background = columnNormalBackground(context)
    }

    /** 栏头：朱砂序号（serifBold 18）+ 朱砂竖杠（cinnabar_soft 1×14 设计 dp）+ 标题（serifSemiBold 18）+ 右侧 sans 辅助。 */
    private fun columnHead(context: Context, ordinal: String, title: String, aux: String?): LinearLayout {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
            minimumHeight = UiScale.dp(HEAD_ROW_HEIGHT_DP)
        }
        val ord = context.textView(ordinal, ORDINAL_SP, context.color(R.color.cinnabar)).apply {
            typeface = Fonts.serifBold(context)
            maxLines = 1
            TextMetrics.applySafeTitle(this)
        }
        row.addView(ord, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT))
        // 朱砂竖杠 1 设计 dp × 14 设计 dp（cinnabar_soft）
        val bar = View(context).apply {
            setBackgroundColor(context.color(R.color.cinnabar_soft))
        }
        row.addView(
            bar,
            LinearLayout.LayoutParams(UiScale.dp(1f).coerceAtLeast(1), UiScale.dp(14f)).apply {
                leftMargin = UiScale.dp(4f)
                rightMargin = UiScale.dp(5f)
            },
        )
        val headTitle = context.textView(DetailContent.cleanInline(title), HEAD_SP, context.color(R.color.t_1)).apply {
            typeface = Fonts.serifSemiBold(context)
            maxLines = 1
            letterSpacing = 0.04f
            TextMetrics.applySafeTitle(this)
        }
        row.addView(headTitle, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT))
        if (!aux.isNullOrEmpty()) {
            row.addView(
                context.textView(aux, AUX_SP, context.color(R.color.t_3)).apply {
                    gravity = Gravity.END or Gravity.CENTER_VERTICAL
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                },
                linearParams(width = 0, left = 6f).apply { weight = 1f },
            )
        }
        return row
    }

    /** 小标题（阶段 / 附加内容）：与阶段同款 —— 朱砂方点 4 设计 dp + serifSemiBold 14 设计 sp。 */
    private fun subHead(context: Context, text: String): LinearLayout = stageRow(context, text)

    /** 阶段 / 附加内容小标题：朱砂方点 4 设计 dp + serifSemiBold 14 设计 sp。 */
    private fun stageRow(context: Context, text: String): LinearLayout {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
        }
        val dot = View(context).apply { setBackgroundColor(context.color(R.color.cinnabar)) }
        row.addView(dot, LinearLayout.LayoutParams(UiScale.dp(STAGE_DOT_DP), UiScale.dp(STAGE_DOT_DP)))
        row.addView(
            context.textView(text, STAGE_SP, context.color(R.color.t_1)).apply {
                typeface = Fonts.serifSemiBold(context)
                setLineSpacing(0f, 1.25f)
                TextMetrics.applySafeTitle(this)
            },
            linearParams(width = 0, left = 5f).apply { weight = 1f },
        )
        return row
    }

    /** 「可额外」小标：朱砂 sans 11 设计 sp。 */
    private fun optionalHeader(context: Context, text: String): TextView =
        context.textView(text, ING_AMOUNT_SP, context.color(R.color.cinnabar)).apply {
            setLineSpacing(0f, 1.3f)
        }

    /**
     * 原料行（书页表）：名称 sans bold 12 设计 sp（左列，weight=1，可换行不截断）/ 用量 sans 11.5 设计 sp 右对齐（wrap_content，
     * 与名称第一行对齐）；可选食材名称用 cinnabar 常规字重、用量 t_3；行底点线由调用方追加。
     */
    private fun ingredientRow(context: Context, text: String, optional: Boolean): LinearLayout {
        val cols = DetailContent.ingredientColumns(text)
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.TOP
            clipChildren = false
            setDesignPadding(0f, 2.5f, 0f, 2.5f)
        }
        val nameColor = if (optional) context.color(R.color.cinnabar) else context.color(R.color.t_1)
        val nameView = context.textView(cols.name, ING_NAME_SP, nameColor, bold = !optional).apply {
            setLineSpacing(0f, ROW_LINE_SPACING)
            letterSpacing = 0.03f
        }
        if (cols.amount.isEmpty()) {
            row.addView(nameView, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            return row
        }
        row.addView(
            nameView,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, INGREDIENT_NAME_WEIGHT),
        )
        val amountView = context.textView(cols.amount, ING_AMOUNT_SP, context.color(if (optional) R.color.t_3 else R.color.t_2)).apply {
            gravity = Gravity.TOP or Gravity.END
            setLineSpacing(0f, ROW_LINE_SPACING)
            maxWidth = UiScale.dp(INGREDIENT_AMOUNT_MAX_WIDTH_DP)
        }
        row.addView(
            amountView,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply {
                marginStart = UiScale.dp(INGREDIENT_COL_GAP_DP)
            },
        )
        return row
    }

    /**
     * 左栏底部引文：2 设计 dp 朱砂竖条 + ZCOOL 小楷引文（11 设计 sp / t_2，最多 2 行）+ 17 设计 dp `seal_wei` 印章
     * （非焦点装饰：不可点 / 不可聚焦 / 无障碍忽略 / 不进焦点链）。
     */
    private fun quoteRow(context: Context, text: String): LinearLayout {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.TOP
            clipChildren = false
        }
        val bar = View(context).apply { setBackgroundColor(context.color(R.color.cinnabar)) }
        row.addView(
            bar,
            LinearLayout.LayoutParams(UiScale.dp(QUOTE_BAR_WIDTH_DP), UiScale.dp(17f)).apply { topMargin = UiScale.dp(1f) },
        )
        val quote = context.textView(text, QUOTE_SP, context.color(R.color.t_2)).apply {
            typeface = Fonts.tagline(context)
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            setLineSpacing(0f, 1.45f)
            TextMetrics.applySafeTitle(this)
        }
        row.addView(
            quote,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = UiScale.dp(5f) },
        )
        val seal = ImageView(context).apply {
            setImageResource(R.drawable.seal_wei)
            scaleType = ImageView.ScaleType.FIT_CENTER
            alpha = 0.9f
            isFocusable = false
            isFocusableInTouchMode = false
            isClickable = false
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            contentDescription = null
        }
        row.addView(
            seal,
            LinearLayout.LayoutParams(UiScale.dp(QUOTE_SEAL_DP), UiScale.dp(QUOTE_SEAL_DP)).apply {
                marginStart = UiScale.dp(5f)
            },
        )
        return row
    }

    /**
     * 当前步骤高亮的底（vc32 G-01）：`cinnabar_wash` 极淡朱砂底（8% 朱砂，alpha 0x14）+ 左侧 2 设计 dp
     * `cinnabar` 竖条（不是焦点环；不再用 cinnabar_soft 浓砖红，红字/序号叠上去对比度 ≥4:1）。
     */
    private fun activeStepBackground(context: Context): Drawable =
        ActiveStepDrawable(
            fillColor = context.color(R.color.cinnabar_wash),
            barColor = context.color(R.color.cinnabar),
            radiusPx = UiScale.dpf(STEP_HIGHLIGHT_RADIUS_DP),
            barWidthPx = UiScale.dpf(STEP_BAR_WIDTH_DP),
        )

    /** 横细双线（栏头下）：公共主题 helper [TvSurfaces.doubleRuleH]（rule_strong + rule_soft，1px + 2dp gap + 1px）。 */
    private fun horizontalDoubleRule(context: Context): View = View(context).apply {
        background = TvSurfaces.doubleRuleH(context)
    }

    private fun doubleRuleTotalPx(): Int =
        (TvRadii.hairlinePx() * 2 + UiScale.dp(TvSurfaces.DOUBLE_RULE_GAP_DP)).coerceAtLeast(3)

    /** 点线（原料行底）：1px 虚线圆点感，颜色 `rule_card`。 */
    private fun dottedRule(context: Context): View = DottedRuleView(context)

    /** 步骤间 1px 细线：`rule_weak`。 */
    private fun solidRule(context: Context): View = View(context).apply {
        setBackgroundColor(context.color(R.color.rule_weak))
    }
}

/** 点线 View（原料行底）：1px 短划线（点线感），颜色 `rule_card`。 */
private class DottedRuleView(context: Context) : View(context) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = context.color(R.color.rule_card)
        strokeWidth = TvRadii.hairlinePx().toFloat()
        pathEffect = DashPathEffect(floatArrayOf(UiScale.dpf(0.9f), UiScale.dpf(1.8f)), 0f)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val y = height / 2f
        canvas.drawLine(0f, y, width.toFloat(), y, paint)
    }
}

/**
 * 当前步骤高亮 drawable：浅朱砂底（`cinnabar_soft`，圆角）整块铺满 + 左侧 2 设计 dp 朱砂竖条（`cinnabar`）。
 * 只做「淡底 + 小竖条」，不描边、不画环（不是焦点环，不抢全屏唯一焦点）。draw 内不分配对象。
 */
private class ActiveStepDrawable(
    fillColor: Int,
    barColor: Int,
    private val radiusPx: Float,
    private val barWidthPx: Float,
) : Drawable() {

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = fillColor
    }
    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = barColor
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.isEmpty) return
        val l = b.left.toFloat()
        val t = b.top.toFloat()
        val r = b.right.toFloat()
        val bt = b.bottom.toFloat()
        if (radiusPx > 0f) {
            canvas.drawRoundRect(l, t, r, bt, radiusPx, radiusPx, fillPaint)
        } else {
            canvas.drawRect(l, t, r, bt, fillPaint)
        }
        if (barWidthPx > 0f) {
            canvas.drawRoundRect(l, t, l + barWidthPx, bt, barWidthPx / 2f, barWidthPx / 2f, barPaint)
        }
    }

    override fun setAlpha(alpha: Int) {
        fillPaint.alpha = alpha.coerceIn(0, 255)
        barPaint.alpha = alpha.coerceIn(0, 255)
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        fillPaint.colorFilter = colorFilter
        barPaint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
