package com.yexingyu.howtocook.tv.ui

import android.content.Context
import android.graphics.Color
import android.os.Build
import android.text.TextUtils
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import com.yexingyu.howtocook.tv.R
import com.yexingyu.howtocook.tv.data.PlaceholderPaletteMap
import com.yexingyu.howtocook.tv.data.Recipe

/**
 * 菜谱网格卡（vc28「宋韵食帖」A 方案 / vc59 4 列紧凑化）：**16:9 封面（圆角 3 设计 dp + 1px rule_card + 轻阴影）+ 下方无卡底直排文字**
 * —— 宋体 600 菜名（[NAME_SP] 14 设计 sp = 28px，t_1，2 行安全）+ 黑体 meta（[SUB_SP] 10 设计 sp = 20px，t_3）。
 * 卡片本身**不设底色 / 不设描边 / 不叠纹理**（纹理只在底层 backdrop）；纸卡只留给覆盖层（首页一桌菜 / 设置）。
 * - 焦点环画在内容之外：卡片外层（FocusableCardView 的绘制边界）四周留内边距
 *   [CARD_PAD_H_DP]（9）/ [CARD_PAD_TOP_DP]（6）/ [CARD_PAD_BOTTOM_DP]（9），
 *   焦点环（1.5 设计 dp = 3px）+ 外发光内探 ≤ [RING_INTRUDE_DP]（5 设计 dp），只落在内边距里，不压封面 / 菜名 / meta；
 * - vc21 起全站取消焦点放大（`focusedScale = 1.0f`），焦点只有 3px 橙环（`ring` #D9741F，全屏唯一橙）；
 * - 卡片宽跟随父布局给的列宽（网格里是 MATCH_PARENT）：[onMeasure] 按实测宽换算 16:9 封面高；
 * - 菜名可 2 行不截断（[NAME_LINES] = 2，固定两行文字区高度 [NAME_AREA_DP] + 垂直居中）→ 网格行高 / 焦点框尺寸统一；
 * - 圆角 / 描边一律走 [TvRadii] 与 `R.color.rule_card`（封面 1px 边），阴影走 `R.color.paper_shadow`（7% 暖棕）。
 */
class RecipeCardView @JvmOverloads constructor(
    context: Context,
    cardWidthDesign: Float = 170f,
    nameDesignSp: Float = NAME_SP,
    subDesignSp: Float = SUB_SP,
    private val showSub: Boolean = true,
    private val coverRadiusDesign: Float = COVER_RADIUS_DP,
) : FocusableCardView(context, cornerRadiusDesign = TvRadii.CARD_DP, focusedScale = 1.0f) {

    private val cover: RecipeCoverView
    private val nameView: TextView
    private val subView: TextView

    /** 未测量到宽度时的封面高兜底（按设计卡宽 16:9 计算）。 */
    private val fallbackWidthDesign: Float = cardWidthDesign

    var recipe: Recipe? = null
        private set

    init {
        orientation = VERTICAL
        gravity = Gravity.TOP
        // 内容四周内边距（设计 dp）：焦点环 + 外发光只落在这圈内边距里，不压封面 / 菜名 / meta（§11.5）
        setDesignPadding(CARD_PAD_H_DP, CARD_PAD_TOP_DP, CARD_PAD_H_DP, CARD_PAD_BOTTOM_DP)
        val coverHeight = cardWidthDesign * 9f / 16f
        // vc28：封面圆角默认 3 设计 dp（分类页可传入 10dp）+ 1px rule_card 边 + 轻阴影（7% 暖棕）
        cover = RecipeCoverView(context, cornerRadiusDesign = coverRadiusDesign)
        cover.foreground = Shapes.roundRect(
            Color.TRANSPARENT,
            UiScale.dpf(coverRadiusDesign),
            context.color(R.color.rule_card),
            TvRadii.hairlinePx(),
        )
        cover.elevation = UiScale.dpf(COVER_ELEVATION_DP)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            cover.outlineAmbientShadowColor = context.color(R.color.paper_shadow)
            cover.outlineSpotShadowColor = context.color(R.color.paper_shadow)
        }
        addView(cover, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, UiScale.dp(coverHeight)))
        // HTC-20261229-CARD-RHYTHM：菜名（WRAP_CONTENT + TOP 对齐）与 meta 紧跟封面下方成组排布，
        // 消除单行菜名在 2 行固定高内垂直居中产生的上下 ~30px 割裂空白；外层 textGroup 保留统一最小高度保证同行卡等高。
        val textGroup = LinearLayout(context).apply {
            orientation = VERTICAL
            gravity = Gravity.TOP
            minimumHeight = UiScale.dp(TEXT_BLOCK_MIN_HEIGHT_DP)
        }
        nameView = context.textView("", nameDesignSp, context.color(R.color.t_1))
        nameView.typeface = Fonts.serifSemiBold(context)
        nameView.maxLines = NAME_LINES
        nameView.gravity = Gravity.TOP
        TextMetrics.applyCompactSafeTitle(nameView)
        textGroup.addView(
            nameView,
            linearParams(
                height = LayoutParams.WRAP_CONTENT,
                top = NAME_TOP_DP,
            ),
        )
        subView = context.textView("", subDesignSp, context.color(R.color.t_3))
        subView.maxLines = 1
        subView.ellipsize = TextUtils.TruncateAt.END
        subView.gravity = Gravity.CENTER_VERTICAL
        textGroup.addView(subView, linearParams(height = UiScale.dp(SUB_AREA_DP), top = SUB_TOP_DP))
        if (!showSub) subView.visibility = GONE
        addView(textGroup, linearParams(height = LayoutParams.WRAP_CONTENT))
    }

    /** 卡片宽跟随列宽：按实测宽（扣除左右内边距）重算封面 16:9 高度（网格 3 列自适应）。 */
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val mode = MeasureSpec.getMode(widthMeasureSpec)
        val measured = MeasureSpec.getSize(widthMeasureSpec)
        val inner = when (mode) {
            MeasureSpec.UNSPECIFIED -> UiScale.dp(fallbackWidthDesign) - paddingLeft - paddingRight
            else -> measured - paddingLeft - paddingRight
        }
        if (inner > 0) {
            val targetHeight = (inner * 9f / 16f + 0.5f).toInt()
            val lp = cover.layoutParams
            if (lp != null && lp.height != targetHeight) {
                lp.height = targetHeight
                cover.layoutParams = lp
            }
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    fun bind(
        recipe: Recipe,
        palettes: PlaceholderPaletteMap,
        subtitle: String,
        fullCover: Boolean = false,
    ) {
        this.recipe = recipe
        cover.bind(recipe, palettes, fullCover)
        nameView.text = recipe.name
        subView.text = MetaStars.tintStars(context, subtitle)
        subView.visibility = if (subtitle.isBlank() || !showSub) GONE else VISIBLE
        contentDescription = if (subtitle.isBlank()) recipe.name else "${recipe.name}，$subtitle"
    }

    companion object {
        /** 菜名最多占用的行数（不省略号截断）。 */
        const val NAME_LINES = 2

        /**
         * 菜名文字区高度（设计 dp）：14 设计 sp 宋体 600 × [NAME_LINES] 2 行 + 安全余量 = 44（防 2 行底边被裁）。
         */
        val NAME_AREA_DP = TextMetrics.safeMultiLineSerifHeightDp(NAME_SP, NAME_LINES)

        /** meta 文字区高度（设计 dp）：10 设计 sp（20px，行盒约 15 设计 dp）+ 1 留白。 */
        const val SUB_AREA_DP = 16f

        /** 菜名字号（设计 sp）：14 = 28px（4 列 156dp 文宽下 10 字菜名两行不截断，宋体 600）。 */
        const val NAME_SP = 14f

        /** meta 字号（设计 sp）：10 = 20px（vc28 辅助信息档，黑体 400）。 */
        const val SUB_SP = 10f

        /** 封面圆角（设计 dp）：3 = 6px（vc28 网格卡封面档，配 1px rule_card 边）。 */
        const val COVER_RADIUS_DP = 3f

        /** 封面轻阴影抬升（设计 dp）：≈ 1.5 设计 dp（7% 暖棕 paper_shadow，不重）。 */
        const val COVER_ELEVATION_DP = 1.5f

        /**
         * 卡片内容左右内边距（设计 dp）：≥ 9 = 焦点环内探 [RING_INTRUDE_DP] 5 + 留白 4，网格卡文字左右不贴环。
         */
        const val CARD_PAD_H_DP = 9f

        /** 卡片内容上内边距（设计 dp）：封面顶边与卡片边界 / 焦点环之间留 6 设计 dp（≥ 内探 5）。 */
        const val CARD_PAD_TOP_DP = 6f

        /** 卡片内容下内边距（设计 dp）：≥ 9 = 环内探 5 + 留白 4，meta 底边不贴环。 */
        const val CARD_PAD_BOTTOM_DP = 9f

        /** 封面与菜名之间的间距（设计 dp）：5（10px，紧凑但不贴边）。 */
        const val NAME_TOP_DP = 5f

        /** 菜名与 meta 描述之间的间距（设计 dp）：3（6px，与菜名成组，不割裂且不贴边）。 */
        const val SUB_TOP_DP = 3f

        /** 文字区（菜名+meta）统一最小高度（设计 dp）：56（单行/两行菜名同行等高，且避免多余底空）。 */
        const val TEXT_BLOCK_MIN_HEIGHT_DP = 56f

        /**
         * 焦点环 + 外发光从卡片边界向内探的最大距离（设计 dp）：
         * 外发光 3.5（中心内缩 3.5/2 + ring 1.5 → 外沿 5.0）+ 焦点环 1.5。
         * 卡片内容内边距（6 / 9 设计 dp）大于该值 → 焦点环永远落在内边距里，不会压到封面与文字。
         */
        const val RING_INTRUDE_DP = 5f
    }
}
