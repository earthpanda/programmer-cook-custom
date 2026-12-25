package com.yexingyu.howtocook.tv.ui

import android.content.Context
import android.graphics.Color
import android.text.TextUtils
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import com.yexingyu.howtocook.tv.R

/**
 * vc28 方向 A「宋韵食帖」按钮 / chip / 侧栏工厂（颜色全部取 `R.color.*` + [TvRadii] 统一圆角）：
 * - 主按钮 [primaryPill]：墨 `btn_primary_bg #2A1C12` 实底 + `on_primary #FCF6EA` 字 + 圆角 [TvRadii.BTN_DP] 4dp + 焦点 ring 3px；
 * - 次按钮 [ghostPill]：透明底 + 1px `btn_ghost_line #C6B292` + 圆角 4dp + `t_1` 字；聚焦 / 按下 = `paper_frame` 底 + ring 3px；
 * - 筛选 chip [chip]：朱砂细框（选中 = 1px `cinnabar_soft` + `cinnabar` 字 + 圆角 [TvRadii.TAG_DP] 1.5dp；
 *   未选中 = `paper_card` 底 + 1px `rule_card` + `t_2` 字）；聚焦 = `paper_card` + ring 3px；
 * - 聚焦：ring `#D9741F` 3px 外环（[TvRadii.ringPx]），**不做放大**（vc21 全站取消焦点放大，[TvRadii.FOCUS_SCALE] = 1.0）；
 * - 字号默认 12.5 设计 sp（25px @主盒 = 正文档下限），不再出现 9–9.5 设计 sp；
 * - 装饰：本文件不出现任何英文 kicker / 装饰性小标签文案（「‹ 返回」是唯一内置文案）；
 *   不依赖任何「左侧导航栏」结构（左栏已由 [TopNavBar] 顶栏取代，侧栏胶囊仅保留给分类页可选使用）。
 */
object Widgets {

    /** 统一「‹ 返回」胶囊字号（导航档 12 设计 sp = 24px）。 */
    const val BACK_PILL_SP = 12f

    /** 统一「‹ 返回」胶囊高度（24 设计 dp = 48px，≥ 44dp 可点区）。 */
    const val BACK_PILL_HEIGHT_DP = 24f

    /** 主按钮（看做法 / 加入今晚菜单 / 更新 / 确认 …）：墨 `btn_primary_bg` 实底 + `on_primary` 字 + 圆角 4dp；聚焦 ring 3px。 */
    fun primaryPill(context: Context, text: CharSequence, designSp: Float = 12.5f): TextView {
        val v = pillBase(context, text, designSp)
        v.background = TvSurfaces.primaryButtonStates(context)
        v.setTextColor(context.color(R.color.on_primary))
        return v
    }

    /**
     * 危险确认主按钮（vc32 G-13：清空收藏 / 清空最近观看 / 回滚到内置数据包）：
     * 朱砂 `cinnabar` 实底 + `on_primary` 奶白字 + 圆角 4dp；聚焦 ring 3px（不放大）。
     */
    fun dangerPill(context: Context, text: CharSequence, designSp: Float = 12.5f): TextView {
        val v = pillBase(context, text, designSp)
        v.background = TvSurfaces.dangerButtonStates(context)
        v.setTextColor(context.color(R.color.on_primary))
        return v
    }

    /** 次按钮：透明底 + 1px `btn_ghost_line #C6B292` + 圆角 4dp + `t_1` 字；聚焦 / 按下 = `paper_frame` 暖杏淡底 + 柔晕 + ring 3px。 */
    fun ghostPill(context: Context, text: CharSequence, designSp: Float = 12.5f): TextView {
        val v = pillBase(context, text, designSp)
        v.background = FocusVisual.buttonStates(
            context = context,
            tier = FocusTier.BUTTON,
            radiusDesign = TvRadii.BTN_DP,
            normalBg = Color.TRANSPARENT,
            normalStroke = context.color(R.color.btn_ghost_line),
            focusedBg = context.color(R.color.paper_frame),
        )
        v.setTextColor(context.color(R.color.t_1))
        return v
    }

    /** 统一的「‹ 返回」胶囊（各子页共用同一规格：12 设计 sp / 24 设计 dp 高）。 */
    fun backPill(context: Context, text: CharSequence = "‹ 返回"): TextView = ghostPill(context, text, BACK_PILL_SP)

    /**
     * 筛选 chip / Tab（vc28 宋韵食帖）：朱砂细框标签口径 ——
     * 未选中 = `paper_card` 底 + 1px `rule_card` + `t_2` 字；选中 = 1px `cinnabar_soft` 朱砂细框 + `cinnabar` 字
     * （圆角 [TvRadii.TAG_DP] 1.5dp）；聚焦 = `paper_card` 底 + ring 3px + `t_1`（同一屏只有它带焦点环）。
     */
    fun chip(context: Context, text: CharSequence, designSp: Float = 12.5f): TextView {
        val v = context.textView(text, designSp, context.color(R.color.t_2), bold = true)
        v.gravity = Gravity.CENTER
        v.maxLines = 1
        v.ellipsize = TextUtils.TruncateAt.END
        v.setDesignPadding(11f, 4.5f, 11f, 4.5f)
        v.installFocusScale(TvRadii.FOCUS_SCALE)
        v.isClickable = true
        val cinnabar = context.color(R.color.cinnabar)
        v.background = FocusVisual.chipStates(
            context = context,
            radiusDesign = TvRadii.TAG_DP,
            normalBg = context.color(R.color.paper_card),
            normalStroke = context.color(R.color.rule_card),
            selectedStroke = context.color(R.color.cinnabar_soft),
            focusedBg = context.color(R.color.paper_card),
        )
        // 文字层级：未选中 t_2；选中朱砂；聚焦 t_1
        v.setTextColor(
            Shapes.colorStateList(
                Shapes.STATE_SELECTED_FOCUSED to cinnabar,
                Shapes.STATE_SELECTED to cinnabar,
                Shapes.STATE_PRESSED to context.color(R.color.t_1),
                Shapes.STATE_FOCUSED to context.color(R.color.t_1),
                Shapes.STATE_DEFAULT to context.color(R.color.t_2),
            ),
        )
        return v
    }

    /** 侧栏条目：紧凑胶囊（12 设计 sp 名称 + 10.5 设计 sp 计数），返回可直接加入 LinearLayout 的胶囊视图。 */
    fun sidebarItem(
        context: Context,
        text: String,
        countText: String? = null,
        onClick: () -> Unit,
    ): SidebarItemView = SidebarItemView(context, text, countText, onClick)

    private fun pillBase(context: Context, text: CharSequence, designSp: Float): TextView {
        val v = context.textView(text, designSp, context.color(R.color.t_1), bold = true)
        v.gravity = Gravity.CENTER
        v.maxLines = 1
        v.ellipsize = TextUtils.TruncateAt.END
        // 上下 4.5 设计 dp：25px 字行盒 + 18px 内边距 ≈ 47px ≤ 48px（24 设计 dp）高，不裁字
        v.setDesignPadding(13f, 4.5f, 13f, 4.5f)
        v.installFocusScale(TvRadii.FOCUS_SCALE)
        v.isClickable = true
        return v
    }
}

/**
 * 侧栏条目（分类页左侧栏，紧凑胶囊口径与顶栏 tab 一致；左栏已由 [TopNavBar] 取代，本组件仅供分类页可选用）：
 * 名称 12 设计 sp + 计数 10.5 设计 sp，贴内容的胶囊（左右 9 / 上下 6 设计 dp，圆角 [TvRadii.PILL_MIN_DP] = 12 设计 dp = 24px）；
 * 选中 = `nav_selected_bg` 浅卡其底 + 1px `line_2` 细线 + `t_1` 深褐字；聚焦 = `card_2` + ring 3px 外环（vc21 不放大）；
 * 未选中 = 透明底 + `t_3` 字；不截断（宽度按内容 wrap，父级固定左缘）。
 */
class SidebarItemView(
    context: Context,
    text: String,
    countText: String?,
    onClick: () -> Unit,
) : LinearLayout(context) {
    private val nameView: TextView
    private val countView: TextView

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        isClickable = true
        isFocusableInTouchMode = false
        clipChildren = false
        setOnClickListener { onClick() }
        background = FocusVisual.chipStates(
            context = context,
            radiusDesign = TvRadii.PILL_MIN_DP,
            normalBg = Color.TRANSPARENT,
            normalStroke = Color.TRANSPARENT,
            selectedStroke = context.color(R.color.line_2),
            focusedBg = context.color(R.color.card_2),
        )
        // 紧凑胶囊内边距：左右 9 / 上下 6 设计 dp（贴内容，不拉满整栏）
        setDesignPadding(PAD_H_DP, PAD_V_DP, PAD_H_DP, PAD_V_DP)

        nameView = context.textView(text, NAME_SP, context.color(R.color.t_3), bold = true).apply {
            maxLines = 1
        }
        addView(nameView, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))

        countView = context.textView(countText.orEmpty(), COUNT_SP, context.color(R.color.t_3), bold = true).apply {
            maxLines = 1
        }
        addView(
            countView,
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                marginStart = UiScale.dp(2f)
            },
        )

        installFocusScale(TvRadii.FOCUS_SCALE) { refreshState() }
        refreshState()
    }

    fun setCount(text: String?) {
        countView.text = text.orEmpty()
    }

    fun setLabel(text: String) {
        nameView.text = text
    }

    private fun refreshState() {
        val focused = isFocused
        // vc28：选中项名称转朱砂（A 视觉），聚焦 / 选中文字 t_1；计数 t_2
        nameView.setTextColor(context.color(if (isSelected) R.color.cinnabar else if (focused) R.color.t_1 else R.color.t_3))
        countView.setTextColor(context.color(if (focused || isSelected) R.color.t_2 else R.color.t_3))
    }

    override fun setSelected(selected: Boolean) {
        super.setSelected(selected)
        refreshState()
    }

    companion object {
        /** 侧栏项名称（导航档 12 设计 sp = 24px）。 */
        const val NAME_SP = 12f

        /** 侧栏项计数（辅助档 10.5 设计 sp = 21px）。 */
        const val COUNT_SP = 10.5f

        /** 胶囊左右内边距（设计 dp）。 */
        const val PAD_H_DP = 9f

        /** 胶囊上下内边距（设计 dp）。 */
        const val PAD_V_DP = 6f
    }
}
