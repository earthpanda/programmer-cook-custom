package com.yexingyu.howtocook.tv.ui

import android.content.Context
import android.text.TextUtils
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import com.yexingyu.howtocook.tv.R
import com.yexingyu.howtocook.tv.data.PlaceholderPaletteMap
import com.yexingyu.howtocook.tv.data.Recipe

/**
 * 菜谱卡片：16:9 封面 + 菜名（1 行省略）+ 副信息（1 行省略）。
 * 网格卡（170dp 宽）与首页横滚行卡共用本类，宽度由父布局给的 LayoutParams 决定。
 */
class RecipeCardView @JvmOverloads constructor(
    context: Context,
    cardWidthDesign: Float = 170f,
    nameDesignSp: Float = 12.5f,
    subDesignSp: Float = 9f,
    private val showSub: Boolean = true,
) : FocusableCardView(context, cornerRadiusDesign = 8f, focusedScale = 1.05f) {

    private val cover: RecipeCoverView
    private val nameView: TextView
    private val subView: TextView

    var recipe: Recipe? = null
        private set

    init {
        orientation = VERTICAL
        gravity = Gravity.TOP
        // 底部留 4 设计 dp（8px）：副标题底边与卡片下边框/焦点 ring 之间留出余量（0.2.1 复验反馈余量 0）
        setPadding(0, 0, 0, UiScale.dp(4f))
        val coverHeight = cardWidthDesign * 9f / 16f
        cover = RecipeCoverView(context)
        addView(cover, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, UiScale.dp(coverHeight)))
        // 菜名 / 副标题用固定高度 + 垂直居中：CJK 粗体字形不会被 TextView 自身边界裁掉（主盒 2b 实测）
        nameView = context.textView("", nameDesignSp, context.color(R.color.on_surface), bold = true)
        nameView.maxLines = 1
        nameView.ellipsize = TextUtils.TruncateAt.END
        nameView.gravity = Gravity.CENTER_VERTICAL
        addView(nameView, linearParams(height = UiScale.dp(NAME_AREA_DP), top = 3f))
        // 次要信息统一用次文字色（on_surface_variant），与主标题（on_surface）拉开层级
        subView = context.textView("", subDesignSp, context.color(R.color.on_surface_variant))
        subView.maxLines = 1
        subView.ellipsize = TextUtils.TruncateAt.END
        subView.gravity = Gravity.CENTER_VERTICAL
        addView(subView, linearParams(height = UiScale.dp(SUB_AREA_DP)))
        if (!showSub) subView.visibility = GONE
    }

    fun bind(
        recipe: Recipe,
        palettes: PlaceholderPaletteMap,
        subtitle: String,
        progressPercent: Int? = null,
        fullCover: Boolean = false,
    ) {
        this.recipe = recipe
        cover.bind(recipe, palettes, fullCover)
        cover.setProgress(progressPercent)
        nameView.text = recipe.name
        subView.text = subtitle
        subView.visibility = if (subtitle.isBlank() || !showSub) GONE else VISIBLE
        contentDescription = if (subtitle.isBlank()) recipe.name else "${recipe.name}，$subtitle"
    }

    companion object {
        /** 菜名文字区高度（设计 dp）：12.5 设计 sp 粗体字形 + 上下余量。 */
        const val NAME_AREA_DP = 20f
        /** 副标题文字区高度（设计 dp）：字号下限 12sp + 上下余量（17 → 34px，字形完整不贴边）。 */
        const val SUB_AREA_DP = 17f
    }
}
