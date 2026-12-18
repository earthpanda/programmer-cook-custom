package com.yexingyu.howtocook.tv.ui

import android.content.Context
import android.graphics.Color
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import com.yexingyu.howtocook.tv.R
import com.yexingyu.howtocook.tv.data.Recipe
import com.yexingyu.howtocook.tv.data.Tip
import com.yexingyu.howtocook.tv.logic.StepCopy

/** 左栏构建结果：根容器 + 可聚焦的「小技巧」行（没有小技巧时为 null）。 */
data class DetailLeftColumn(val root: LinearLayout, val tipView: TextView?)

/**
 * 详情页两栏内容（0.4.0 · 03-detail 视觉）：
 * - 左栏「必备原料」(+ 工具 / 计算) + 一条「小技巧」（可聚焦，点进 [com.yexingyu.howtocook.tv.TipActivity]）；
 * - 右栏「操作步骤」（清洗后文本，分段标题按 W2 规范 `阶段 S · 标题`；编号仍是全局 `${index + 1}.`）+ 附加内容；
 * - 字号 / 间距 / 颜色按样式图折成设计 dp（效果图像素 ÷ 2）：节标题 16sp、小节标题 13.5sp、
 *   原料与步骤 11.5sp、计算 10sp、小技巧 10.5sp；正文一律去 Markdown 标记（链接 / 强调 / 反引号 / 标题井号）。
 * - 「来源与许可」不再随栏滚动，改由 Hero 的链接打开弹层（见 [DetailSourceDialog]）。
 */
object DetailSections {

    const val COLUMN_PAD_H = 14f
    const val COLUMN_PAD_V = 12f

    private const val HEAD_SP = 16f
    private const val SUBHEAD_SP = 13.5f
    private const val BODY_SP = 11.5f
    private const val CALC_SP = 10f
    private const val TIP_SP = 10.5f
    private const val EMPTY_SP = 11f

    /** 左栏：必备原料（含工具）→ 计算 → 小技巧。 */
    fun leftColumn(
        context: Context,
        recipe: Recipe,
        tip: Tip?,
        onTipClick: () -> Unit,
    ): DetailLeftColumn {
        val col = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
        }
        col.addView(head(context, "必备原料"), linearParams())

        // 上游数据里 118 道菜的 ingredients[] 已含 type=="tool" 的工具组（内容与 tools[] 一致），
        // 这里把工具组从原料里剔除，工具只在下面「工具」小节渲染一次。
        val groups = recipe.ingredients.filter { it.type != "tool" }
        val toolGroupItems = recipe.ingredients.filter { it.type == "tool" }.flatMap { it.items }
        val tools = if (toolGroupItems.isNotEmpty()) toolGroupItems else recipe.tools
        if (groups.isEmpty()) {
            col.addView(
                context.textView("（数据里没有原料列表）", EMPTY_SP, context.color(R.color.text_tertiary)),
                linearParams(top = 2f),
            )
        }
        groups.forEachIndexed { index, group ->
            val title = DetailContent.cleanInline(group.title.orEmpty())
            if (groups.size > 1 && title.isNotEmpty() && title != "必备原料和工具") {
                col.addView(subHead(context, title), linearParams(top = if (index == 0) 3f else 8f, bottom = 1.5f))
            }
            group.items.forEach { item -> addBullet(col, context, item) }
        }
        if (tools.isNotEmpty()) {
            col.addView(subHead(context, "工具"), linearParams(top = 9f, bottom = 1.5f))
            tools.forEach { tool -> addBullet(col, context, tool) }
        }

        val calcLines = recipe.calculation.rawLines.filter { it.isNotBlank() }
        if (calcLines.isNotEmpty()) {
            col.addView(subHead(context, "计算"), linearParams(top = 9f, bottom = 1.5f))
            calcLines.forEach { line ->
                val clean = DetailContent.cleanInline(line)
                if (clean.isEmpty()) return@forEach
                val trimmed = clean.trimEnd()
                val heading = trimmed.endsWith("：") || trimmed.endsWith(":")
                col.addView(
                    context.textView(
                        clean,
                        CALC_SP,
                        context.color(if (heading) R.color.on_surface else R.color.on_surface_variant),
                        bold = heading,
                    ).apply { setLineSpacing(0f, 1.45f) },
                    linearParams(top = 1.5f),
                )
            }
        }

        var tipView: TextView? = null
        if (tip != null) {
            // 卡片高度大于内容时把「小技巧」压到左栏底部（样式图 .dTip { margin-top: auto }）；
            // 内容超出一屏时 spacer 收为 0，小技巧紧跟「计算」并随左栏一起滚动。
            col.addView(View(context), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
            col.addView(
                divider(context),
                linearParams(height = UiScale.dp(0.5f).coerceAtLeast(1), top = 10f, bottom = 2f),
            )
            tipView = context.textView(DetailContent.tipLine(tip), TIP_SP, context.color(R.color.text_tertiary)).apply {
                id = View.generateViewId()
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
                setLineSpacing(0f, 1.35f)
                setDesignPadding(4f, 4f, 4f, 4f)
                isClickable = true
                isFocusable = true
                isFocusableInTouchMode = false
                val radius = UiScale.dpf(5f)
                val normal = Shapes.roundRect(Color.TRANSPARENT, radius)
                val focused = Shapes.layer(
                    Shapes.roundRect(context.color(R.color.surface_focus), radius),
                    Shapes.roundRect(Color.TRANSPARENT, radius, context.color(R.color.ring), UiScale.dp(1.5f).coerceAtLeast(2)),
                )
                background = Shapes.stateList(
                    Shapes.STATE_FOCUSED to focused,
                    Shapes.STATE_PRESSED to focused,
                    Shapes.STATE_DEFAULT to normal,
                )
                onFocusChangeListener = View.OnFocusChangeListener { v, hasFocus ->
                    setTextColor(context.color(if (hasFocus) R.color.on_surface else R.color.text_tertiary))
                    v.translationZ = if (hasFocus) 1f else 0f
                }
                setOnClickListener { onTipClick() }
            }
            col.addView(tipView, linearParams(top = 2f))
            val summary = DetailContent.tipSummary(tip)
            if (summary.isNotEmpty()) {
                col.addView(
                    context.textView(summary, CALC_SP, context.color(R.color.text_tertiary)).apply {
                        maxLines = 2
                        ellipsize = TextUtils.TruncateAt.END
                        setLineSpacing(0f, 1.4f)
                    },
                    linearParams(top = 1.5f),
                )
            }
        }
        return DetailLeftColumn(col, tipView)
    }

    /** 右栏：操作步骤（阶段标题 + 全局编号步骤）→ 附加内容。 */
    fun rightColumn(context: Context, recipe: Recipe): LinearLayout {
        val col = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
        }
        col.addView(head(context, "操作步骤"), linearParams())

        // 阶段标题行（W2 规范 R-5）：多阶段 → `阶段 S · 标题`；单阶段只显示标题；步骤号仍是全局 `${index + 1}.`
        val sectionCount = recipe.steps.sections.size.takeIf { it > 0 }
            ?: recipe.steps.flat.map { it.sectionIndex }.distinct().size
        var lastSectionIndex = -1
        recipe.steps.flat.forEach { step ->
            val rawTitle = step.sectionTitle?.trim().orEmpty()
            if (rawTitle.isNotEmpty() && step.sectionIndex != lastSectionIndex) {
                val cleanTitle = DetailContent.cleanInline(rawTitle)
                val headingText = StepCopy.sectionHeading(step.sectionIndex, sectionCount, cleanTitle) ?: cleanTitle
                col.addView(subHead(context, headingText), linearParams(top = 9f, bottom = 4f))
            }
            lastSectionIndex = step.sectionIndex

            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.TOP
                clipChildren = false
            }
            val number = context.textView("${step.index + 1}.", BODY_SP, context.color(R.color.text_desc), bold = true)
            row.addView(
                number,
                LinearLayout.LayoutParams(UiScale.dp(16f), ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = UiScale.dp(6f)
                },
            )
            // 步骤正文先做整段清洗（反引号 / 标题井号 / Markdown 链接与强调），再交给 StepSpans 标时间 / 火候关键词
            val body = context.textView("", BODY_SP, context.color(R.color.on_surface)).apply {
                setLineSpacing(0f, 1.45f)
                text = StepSpans.build(
                    text = DetailContent.cleanInline(step.text),
                    keywordColor = context.color(R.color.on_surface),
                    emphasisColor = context.color(R.color.on_surface),
                    keywordBold = true,
                )
            }
            row.addView(body, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            col.addView(row, linearParams(top = 1f, bottom = 4f))
        }
        if (recipe.steps.flat.isEmpty()) {
            col.addView(
                context.textView("（数据里没有操作步骤）", EMPTY_SP, context.color(R.color.text_tertiary)),
                linearParams(top = 2f),
            )
        }

        if (recipe.additional.hasContent && recipe.additional.items.isNotEmpty()) {
            col.addView(subHead(context, "附加内容"), linearParams(top = 9f, bottom = 1.5f))
            recipe.additional.items.forEach { item -> addBullet(col, context, item) }
        }
        return col
    }

    // ------------------------------------------------------------ 小部件

    private fun head(context: Context, text: String): TextView =
        context.textView(DetailContent.cleanInline(text), HEAD_SP, context.color(R.color.on_surface), bold = true)

    private fun subHead(context: Context, text: String): TextView =
        context.textView(text, SUBHEAD_SP, context.color(R.color.on_surface), bold = true)

    private fun addBullet(col: LinearLayout, context: Context, raw: String) {
        val clean = DetailContent.cleanInline(raw)
        if (clean.isEmpty()) return
        col.addView(
            context.textView("· $clean", BODY_SP, context.color(R.color.on_surface)).apply {
                setLineSpacing(0f, 1.35f)
            },
            linearParams(top = 1.5f),
        )
    }

    private fun divider(context: Context): View = View(context).apply {
        setBackgroundColor(context.color(R.color.card_line_soft))
    }
}
