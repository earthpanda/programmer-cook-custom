package com.yexingyu.howtocook.tv.ui

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.yexingyu.howtocook.tv.R
import com.yexingyu.howtocook.tv.data.Recipe
import com.yexingyu.howtocook.tv.data.SourceIds
import com.yexingyu.howtocook.tv.logic.LicenseSummary
import com.yexingyu.howtocook.tv.logic.RecipeMeta

/** 来源与许可弹层的一条「标签 → 值」；值里的长 URL 允许在弹层内自动换行。 */
data class SourceRow(val label: String, val value: String)

/** 来源与许可弹层的一个分组（菜谱 / 封面 / 估算与说明）。 */
data class SourceSection(val title: String, val rows: List<SourceRow>)

/**
 * 详情页「来源与许可」弹层的数据组装（纯 Kotlin，无 Android 依赖，JVM 单测可直接跑）：
 * - 菜谱：来源（HowToCook · 仓库） / 作者 / 许可 / 许可全文链接 / 原文链接；
 * - 封面：取 `cover.images[0]`（主封面）的作者 / 许可 / 来源页 / 许可全文；无主封面时标注占位封面；
 *   网页检索图（`unknown (web)`）不编造许可，沿用 [LicenseSummary] 的「许可未标注（仅作菜品示意图）」口径；
 * - 估算与说明：[RecipeMeta.ESTIMATE_NOTE]（卡路里与时长均为估算）+ [LicenseSummary.DISCLAIMER]。
 *
 * 页面上不再铺长 URL，全部收进这一弹层。
 */
object DetailSourceInfo {

    const val TITLE = "来源与许可"
    const val SUBTITLE = "菜谱与封面的出处、许可，以及估算说明"

    private const val CATEGORY_UNKNOWN_WEB = "unknownWeb"

    fun sections(recipe: Recipe): List<SourceSection> = listOf(
        SourceSection("菜谱", recipeRows(recipe)),
        SourceSection("封面", coverRows(recipe)),
        SourceSection("估算与说明", noticeRows()),
    )

    private fun recipeRows(recipe: Recipe): List<SourceRow> {
        val rows = ArrayList<SourceRow>(5)
        rows += SourceRow("来源", sourceText(recipe))
        rows += SourceRow("作者", recipe.effectiveSourceAuthor.trim().ifEmpty { "未署名" })
        val license = licenseText(recipe.effectiveLicenseName, recipe.effectiveLicense)
        if (license.isNotEmpty()) rows += SourceRow("许可", license)
        val licenseUrl = recipe.effectiveLicenseUrl.trim()
        if (licenseUrl.isNotEmpty()) rows += SourceRow("许可全文", licenseUrl)
        val sourceUrl = recipe.effectiveSourceUrl.trim()
        if (sourceUrl.isNotEmpty()) rows += SourceRow("原文链接", sourceUrl)
        return rows
    }

    private fun coverRows(recipe: Recipe): List<SourceRow> {
        val img = recipe.mainCoverImage ?: return listOf(SourceRow("封面", "占位封面（无图片署名）"))
        val rows = ArrayList<SourceRow>(4)
        rows += SourceRow("作者", img.author?.trim().orEmpty().ifEmpty { "未署名" })
        val license = if (LicenseSummary.categoryOf(img.license) == CATEGORY_UNKNOWN_WEB) {
            "网络检索图片 · 许可未标注（仅作菜品示意图）"
        } else {
            img.license?.trim().orEmpty().ifEmpty { "许可未标注" }
        }
        rows += SourceRow("许可", license)
        val pageUrl = img.sourcePageUrl?.trim().orEmpty()
        if (pageUrl.isNotEmpty()) rows += SourceRow("来源页", pageUrl)
        val licenseUrl = img.licenseUrl?.trim().orEmpty()
        if (licenseUrl.isNotEmpty()) rows += SourceRow("许可全文", licenseUrl)
        return rows
    }

    private fun noticeRows(): List<SourceRow> = listOf(
        SourceRow("估算声明", RecipeMeta.ESTIMATE_NOTE),
        SourceRow("免责说明", LicenseSummary.DISCLAIMER),
    )

    /** 来源名称：默认源 `HowToCook · Anduin2017/HowToCook`；其它源显示 sourceId（有 repo 再拼上）。 */
    fun sourceText(recipe: Recipe): String {
        val isDefault = recipe.normalizedSourceId == SourceIds.DEFAULT
        val name = if (isDefault) SourceIds.DEFAULT_NAME else recipe.normalizedSourceId
        val defaultRepo = SourceIds.DEFAULT_URL.removePrefix("https://github.com/").trimEnd('/')
        val repo = recipe.sourceRepo.trim().ifEmpty { if (isDefault) defaultRepo else "" }
        return if (repo.isEmpty()) name else "$name · $repo"
    }

    /** 许可文案：显示名与标识不重复时才拼接（`The Unlicense（公有领域）` 或 `CC-BY-4.0 · CC BY 4.0`）。 */
    fun licenseText(name: String, code: String): String {
        val n = name.trim()
        val c = code.trim()
        return when {
            n.isEmpty() -> c
            c.isEmpty() -> n
            n.contains(c, ignoreCase = true) -> n
            else -> "$n · $c"
        }
    }
}

/**
 * 详情页「来源与许可」弹层：半透明遮罩 + 居中面板（圆角卡片），内容可 D-pad 上下滚动，
 * 底部「关闭」按钮；BACK 关闭；关闭后焦点还给打开它的「来源与许可 ›」链接。
 */
class DetailSourceDialog(
    context: Context,
    recipe: Recipe,
) : Dialog(context) {

    /** 打开弹层前的焦点控件：关闭后把焦点还回去（不要跳回顶部首个按钮）。 */
    private val openerFocus: View? = (context as? Activity)?.currentFocus
    private val scroll: FocusableScrollView
    private val closeButton: TextView

    init {
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        // 遮罩：取主文字 token（深褐）调成半透明，换肤只改 token，不写死黑色字面量
        val scrim = context.color(R.color.t_1)
        val root = FrameLayout(context).apply {
            setBackgroundColor(
                Color.argb(SCRIM_ALPHA, Color.red(scrim), Color.green(scrim), Color.blue(scrim)),
            )
        }

        val panel = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            // 弹层面板：与详情两栏同一语言——白卡 + 1px line_1 细线 + 圆角 TvRadii.CARD_DP（走公共主题 API）
            background = TvSurfaces.card(context, TvRadii.CARD_DP)
            setDesignPadding(22f, 18f, 22f, 16f)
            clipChildren = false
        }
        panel.addView(
            context.textView(DetailSourceInfo.TITLE, 16f, context.color(R.color.t_1), bold = true),
            linearParams(),
        )
        panel.addView(
            context.textView(DetailSourceInfo.SUBTITLE, 10.5f, context.color(R.color.t_3)),
            linearParams(top = 3f),
        )

        scroll = FocusableScrollView(context).apply {
            id = View.generateViewId()
            scrollKeysEnabled = true
            clipChildren = true
            clipToPadding = true
            isVerticalScrollBarEnabled = false
            isScrollbarFadingEnabled = false
            setDesignPadding(2f, 2f, 8f, 2f)
        }
        val content = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
        }
        DetailSourceInfo.sections(recipe).forEachIndexed { index, section ->
            content.addView(
                context.textView(section.title, 13.5f, context.color(R.color.t_1), bold = true),
                linearParams(top = if (index == 0) 2f else 10f, bottom = 2f),
            )
            section.rows.forEach { row ->
                content.addView(
                    context.textView(row.label, 10.5f, context.color(R.color.t_3)),
                    linearParams(top = 4f),
                )
                content.addView(
                    context.textView(row.value, 12.5f, context.color(R.color.t_1)).apply {
                        setLineSpacing(0f, 1.4f)
                    },
                    linearParams(top = 1f),
                )
            }
        }
        scroll.addView(
            content,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT),
        )
        panel.addView(
            scroll,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f).apply { topMargin = UiScale.dp(8f) },
        )

        val bottomRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
        }
        closeButton = Widgets.ghostPill(context, "关闭", 12.5f).apply {
            id = View.generateViewId()
            // 焦点环与文字内边距 ≥ 6 设计 dp（§11.6 焦点框不压字）
            setDesignPadding(14f, 6f, 14f, 6f)
            setOnClickListener { dismiss() }
        }
        bottomRow.addView(
            closeButton,
            linearParams(
                width = ViewGroup.LayoutParams.WRAP_CONTENT,
                height = UiScale.dp(26f),
            ),
        )
        panel.addView(bottomRow, linearParams(top = 10f))

        root.addView(
            panel,
            FrameLayout.LayoutParams(UiScale.dp(640f), UiScale.dp(420f), Gravity.CENTER),
        )
        setContentView(root)
        window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            attributes = attributes?.apply { dimAmount = 0.6f }
        }
        setCanceledOnTouchOutside(false)

        // 焦点：打开时落在可滚动的正文（↑↓ 阅读），滚到底再按 ↓ 到「关闭」；关闭按钮 ↑ 回到正文
        scroll.nextFocusDownId = closeButton.id
        closeButton.nextFocusUpId = scroll.id
        setOnShowListener { scroll.requestFocus() }
        setOnDismissListener { restoreOpenerFocus() }
    }

    /** 关闭（关闭按钮 / BACK）后把焦点还原到打开前的控件（若它还在窗口里）。 */
    private fun restoreOpenerFocus() {
        val opener = openerFocus ?: return
        opener.post {
            if (opener.isAttachedToWindow && opener.isShown && !opener.isFocused) {
                opener.requestFocus()
            }
        }
    }

    companion object {
        /** 遮罩透明度（0–255）：取 `t_1` 深褐 token 压暗底层，浅色主题下也保持温暖色调。 */
        private const val SCRIM_ALPHA = 153
    }
}
