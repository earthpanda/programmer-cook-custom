package com.yexingyu.howtocook.tv.ui

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import com.yexingyu.howtocook.tv.R

/**
 * 药丸按钮 / chip / Tab 的统一工厂（0.2.2「焦点与橙色用法规范」+「文字全白」）：
 * - 文字一律暖白 `#FFF3E6`（不再用橙色 / 琥珀色文字）；
 * - 未聚焦：深色底 + 细描边，**不用橙色填充底**；
 * - 聚焦：ring 外环（#FFB37A，2dp）+ surface_focus 亮底 + 轻微放大（1.05），同一屏只有它呈现焦点形态；
 * - 选中（chip / Tab）：低调深色底（#2E231C）+ 细线（#6B5645）+ 暖白粗体，无外环；选中且聚焦时仍是完整焦点外环 + 放大。
 */
object Widgets {

    /** 主按钮（开始做饭 / 开始计时 / 确认 …）：未聚焦 = 深色底 + 细描边 + 暖白字；聚焦 = ring 外环 + surface_focus + 放大。 */
    fun primaryPill(context: Context, text: CharSequence, designSp: Float = 11.5f): TextView {
        val v = pillBase(context, text, designSp)
        val radius = UiScale.dpf(999f)
        val outline = context.color(R.color.outline)
        val surfaceFocus = context.color(R.color.surface_focus)
        val ring = context.color(R.color.ring)
        val normalFill = 0xFF2A1F18.toInt()
        v.background = Shapes.stateList(
            Shapes.STATE_PRESSED to Shapes.roundRect(surfaceFocus, radius, ring, UiScale.dp(1.2f).coerceAtLeast(2)),
            Shapes.STATE_FOCUSED to Shapes.layer(
                Shapes.roundRect(surfaceFocus, radius),
                Shapes.roundRect(Color.TRANSPARENT, radius, ring, UiScale.dp(2f).coerceAtLeast(2)),
            ),
            Shapes.STATE_DEFAULT to Shapes.roundRect(normalFill, radius, outline, UiScale.dp(1.2f).coerceAtLeast(1)),
        )
        v.setTextColor(context.color(R.color.on_surface))
        return v
    }

    /** 次按钮：深底细描边；聚焦加 ring 描边。 */
    fun ghostPill(context: Context, text: CharSequence, designSp: Float = 11.5f): TextView {
        val v = pillBase(context, text, designSp)
        val radius = UiScale.dpf(999f)
        val outline = context.color(R.color.outline)
        val ghostFill = 0x14FFFFFF
        val focusedFill = context.color(R.color.surface_focus)
        val ring = context.color(R.color.ring)
        v.background = Shapes.stateList(
            Shapes.STATE_PRESSED to Shapes.roundRect(focusedFill, radius, ring, UiScale.dp(1f).coerceAtLeast(1)),
            Shapes.STATE_FOCUSED to Shapes.roundRect(focusedFill, radius, ring, UiScale.dp(2f).coerceAtLeast(2)),
            Shapes.STATE_DEFAULT to Shapes.roundRect(ghostFill, radius, outline, UiScale.dp(1.2f).coerceAtLeast(1)),
        )
        v.setTextColor(context.color(R.color.on_surface))
        return v
    }

    /** 筛选 chip / Tab：可选中（isSelected）+ 可聚焦；文字一律暖白，选中 = 低调深色底 + 细线（无外环），聚焦 = ring 外环 + 放大。 */
    fun chip(context: Context, text: CharSequence, designSp: Float = 9.5f): TextView {
        val v = context.textView(text, designSp, context.color(R.color.on_surface), bold = true)
        v.gravity = Gravity.CENTER
        v.maxLines = 1
        v.setDesignPadding(10f, 4.5f, 10f, 4.5f)
        v.installFocusScale(1.05f)
        v.isClickable = true
        val radius = UiScale.dpf(999f)
        val outline = context.color(R.color.outline)
        val surfaceFocus = context.color(R.color.surface_focus)
        val ring = context.color(R.color.ring)
        val selectedFill = 0xFF2E231C.toInt()
        val selectedStroke = 0xFF6B5645.toInt()
        v.background = Shapes.stateList(
            // 选中 + 聚焦：完整焦点外环（ring 2dp）+ surface_focus 亮底 + 放大（与单纯选中一眼可分）
            Shapes.STATE_SELECTED_FOCUSED to Shapes.layer(
                Shapes.roundRect(surfaceFocus, radius),
                Shapes.roundRect(Color.TRANSPARENT, radius, ring, UiScale.dp(2f).coerceAtLeast(2)),
            ),
            // 选中（未聚焦）：低调深色底 + 细线，无外环
            Shapes.STATE_SELECTED to Shapes.roundRect(selectedFill, radius, selectedStroke, UiScale.dp(1.2f).coerceAtLeast(1)),
            Shapes.STATE_PRESSED to Shapes.roundRect(surfaceFocus, radius, ring, UiScale.dp(1.2f).coerceAtLeast(2)),
            Shapes.STATE_FOCUSED to Shapes.layer(
                Shapes.roundRect(surfaceFocus, radius),
                Shapes.roundRect(Color.TRANSPARENT, radius, ring, UiScale.dp(2f).coerceAtLeast(2)),
            ),
            Shapes.STATE_DEFAULT to Shapes.roundRect(0xFF1D1814.toInt(), radius, outline, UiScale.dp(1f).coerceAtLeast(1)),
        )
        v.setTextColor(context.color(R.color.on_surface))
        return v
    }

    /** 左栏 / 侧栏条目：文字 + 计数 + 选中左侧橙条。返回可直接加入 LinearLayout 的容器。 */
    fun sidebarItem(
        context: Context,
        text: String,
        countText: String? = null,
        onClick: () -> Unit,
    ): SidebarItemView = SidebarItemView(context, text, countText, onClick)

    /** 只读小角标（例如「● 屏幕常亮」pill）。 */
    fun statusPill(context: Context, text: CharSequence, active: Boolean, designSp: Float = 9.5f): TextView {
        val v = context.textView(
            text,
            designSp,
            if (active) context.color(R.color.on_surface) else context.color(R.color.on_surface_variant),
            bold = true,
        )
        v.gravity = Gravity.CENTER
        v.maxLines = 1
        v.setDesignPadding(8f, 4f, 8f, 4f)
        val radius = UiScale.dpf(999f)
        // 非交互状态 pill：深色底 + 细描边；激活只用橙色文字 / 小圆点（如「● 屏幕常亮」），不用橙色填充底
        val bg = 0xFF1F1814.toInt()
        val stroke = if (active) 0xFF5A4334.toInt() else context.color(R.color.outline)
        v.background = Shapes.roundRect(bg, radius, stroke, UiScale.dp(1f).coerceAtLeast(1))
        v.isFocusable = false
        return v
    }

    private fun pillBase(context: Context, text: CharSequence, designSp: Float): TextView {
        val v = context.textView(text, designSp, context.color(R.color.on_surface), bold = true)
        v.gravity = Gravity.CENTER
        v.maxLines = 1
        v.setDesignPadding(13f, 5f, 13f, 5f)
        v.installFocusScale(1.05f)
        v.isClickable = true
        return v
    }
}

/** 侧栏条目（分类页左侧栏）：左侧 2dp 橙色选中条 + 名称 + 计数。 */
class SidebarItemView(
    context: Context,
    text: String,
    countText: String?,
    onClick: () -> Unit,
) : LinearLayout(context) {
    private val indicator: android.view.View
    private val nameView: TextView
    private val countView: TextView

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        isClickable = true
        isFocusable = true
        isFocusableInTouchMode = false
        setOnClickListener { onClick() }
        val radius = UiScale.dpf(6f)
        val surfaceFocus = context.color(R.color.surface_focus)
        val ring = context.color(R.color.ring)
        // 选中 = 低调深色底（#2E231C）+ 左侧 2dp 暖白细线；聚焦 = surface_focus 亮底 + ring 外环 + 放大（两者一眼可分）
        val selectedBg = 0xFF2E231C.toInt()
        val selectedStroke = 0xFF6B5645.toInt()
        background = Shapes.stateList(
            Shapes.STATE_SELECTED_FOCUSED to Shapes.layer(
                Shapes.roundRect(surfaceFocus, radius),
                Shapes.roundRect(Color.TRANSPARENT, radius, ring, UiScale.dp(2f).coerceAtLeast(2)),
            ),
            Shapes.STATE_SELECTED to Shapes.roundRect(selectedBg, radius, selectedStroke, UiScale.dp(1f).coerceAtLeast(1)),
            Shapes.STATE_PRESSED to Shapes.roundRect(surfaceFocus, radius, ring, UiScale.dp(1.2f).coerceAtLeast(2)),
            Shapes.STATE_FOCUSED to Shapes.layer(
                Shapes.roundRect(surfaceFocus, radius),
                Shapes.roundRect(Color.TRANSPARENT, radius, ring, UiScale.dp(2f).coerceAtLeast(2)),
            ),
            Shapes.STATE_DEFAULT to Shapes.roundRect(Color.TRANSPARENT, radius),
        )
        setDesignPadding(2f, 0f, 6f, 0f)

        indicator = android.view.View(context).apply {
            background = Shapes.roundRect(context.color(R.color.on_surface), UiScale.dpf(2f))
        }
        addView(indicator, LayoutParams(UiScale.dp(2f), UiScale.dp(13f)))

        nameView = context.textView(text, 10.5f, context.color(R.color.on_surface), bold = true)
        nameView.maxLines = 1
        nameView.ellipsize = android.text.TextUtils.TruncateAt.END
        addView(nameView, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = UiScale.dp(5f) })

        countView = context.textView(countText.orEmpty(), 8.5f, context.color(R.color.text_tertiary), bold = true)
        countView.maxLines = 1
        addView(countView, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))

        onFocusChangeListener = android.view.View.OnFocusChangeListener { v, hasFocus ->
            v.animate().scaleX(if (hasFocus) 1.03f else 1f).scaleY(if (hasFocus) 1.03f else 1f)
                .setDuration(if (hasFocus) 100L else 80L).start()
            v.translationZ = if (hasFocus) 1f else 0f
            refreshState()
        }
        refreshState()
    }

    fun setCount(text: String?) {
        countView.text = text.orEmpty()
    }

    fun setLabel(text: String) {
        nameView.text = text
    }

    private fun refreshState() {
        indicator.visibility = if (isSelected) VISIBLE else INVISIBLE
        val focused = isFocused
        nameView.setTextColor(
            when {
                focused || isSelected -> context.color(R.color.on_surface)
                else -> context.color(R.color.on_surface_variant)
            },
        )
        countView.setTextColor(
            if (isSelected) context.color(R.color.on_surface) else context.color(R.color.text_tertiary),
        )
    }

    override fun setSelected(selected: Boolean) {
        super.setSelected(selected)
        refreshState()
    }
}
