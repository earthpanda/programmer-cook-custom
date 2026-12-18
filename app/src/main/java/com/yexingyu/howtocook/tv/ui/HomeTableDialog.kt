package com.yexingyu.howtocook.tv.ui

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.yexingyu.howtocook.tv.R
import com.yexingyu.howtocook.tv.data.PlaceholderPaletteMap
import com.yexingyu.howtocook.tv.data.Recipe
import com.yexingyu.howtocook.tv.logic.TableDish

/**
 * 首页「一桌菜」场景卡打开的搭配弹层（不新增频道，只复用 [com.yexingyu.howtocook.tv.logic.TableComboPicker] 的结果）：
 * - 自动搭配模式：标题「一桌菜 · 今晚搭配」，3 张菜卡 + [换一桌] [关闭]；
 * - 今晚菜单模式：标题「今晚菜单 · 我选的菜」，已选前 3 道 + 溢出提示 + [清空] [关闭]；
 * - 每道菜可聚焦，OK 进详情；BACK / 关闭 → 回到打开弹层前的焦点控件。
 */
class HomeTableDialog(
    context: Context,
    private var dishes: List<TableDish>,
    private val tonightMode: Boolean,
    private val totalSelected: Int,
    private val palettes: PlaceholderPaletteMap,
    private val onReplace: (() -> List<TableDish>)? = null,
    private val onClear: (() -> Unit)? = null,
    private val onOpen: (Recipe) -> Unit,
) : Dialog(context) {

    private val openerFocus: View? = (context as? Activity)?.currentFocus
    private val gridHost: LinearLayout
    private val footText: TextView
    private var firstCard: View? = null

    init {
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        val paletteMap = palettes
        val root = FrameLayout(context).apply { setBackgroundColor(0x99000000.toInt()) }
        val panel = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = TvSurfaces.card(context, 16f)
            clipChildren = false
            setDesignPadding(22f, 18f, 22f, 16f)
        }

        val head = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val modeFlag = if (tonightMode) 1 else 0
        head.addView(context.textView(HomeContent.tableTitle(modeFlag), 17f, context.color(R.color.on_surface), bold = true))
        head.addView(
            context.textView(HomeContent.tableSubtitle(modeFlag), 11f, context.color(R.color.on_surface_variant)),
            linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, left = 7f),
        )
        panel.addView(head, linearParams())

        gridHost = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            clipChildren = false
        }
        panel.addView(gridHost, linearParams(top = 12f))

        footText = context.textView("", 10.5f, context.color(R.color.text_tertiary))
        footText.maxLines = 1
        footText.ellipsize = TextUtils.TruncateAt.END
        panel.addView(footText, linearParams(top = 10f))

        val buttons = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
        }
        if (!tonightMode && onReplace != null) {
            val replaceBtn = Widgets.primaryPill(context, HomeContent.TABLE_REPLACE_LABEL, 11f).apply {
                id = View.generateViewId()
            }
            replaceBtn.setOnClickListener {
                val next = onReplace.invoke()
                dishes = next
                renderGrid(paletteMap)
                footText.text = footLabel(paletteMap)
                replaceBtn.requestFocus()
            }
            buttons.addView(replaceBtn, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = UiScale.dp(26f), right = 10f))
        }
        if (tonightMode && onClear != null) {
            val clearBtn = Widgets.ghostPill(context, "清空今晚菜单", 11f).apply {
                id = View.generateViewId()
            }
            clearBtn.setOnClickListener {
                dismiss()
                onClear.invoke()
            }
            buttons.addView(clearBtn, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = UiScale.dp(26f), right = 10f))
        }
        val closeBtn = Widgets.ghostPill(context, "关闭", 11f).apply { id = View.generateViewId() }
        closeBtn.setOnClickListener { dismiss() }
        buttons.addView(closeBtn, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = UiScale.dp(26f)))
        panel.addView(buttons, linearParams(top = 12f))

        root.addView(
            panel,
            FrameLayout.LayoutParams(UiScale.dp(600f), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER),
        )
        setContentView(root)
        window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            attributes = attributes?.apply { dimAmount = 0.55f }
        }
        setCanceledOnTouchOutside(false)
        renderGrid(paletteMap)
        footText.text = footLabel(paletteMap)
        setOnShowListener { firstCard?.requestFocus() }
        setOnDismissListener { restoreOpenerFocus() }
    }

    private fun footLabel(paletteMap: PlaceholderPaletteMap): String = if (tonightMode) {
        HomeContent.tonightFoot(totalSelected)
    } else {
        HomeContent.tableFoot(dishes.map { it.label })
    }

    private fun renderGrid(paletteMap: PlaceholderPaletteMap) {
        gridHost.removeAllViews()
        firstCard = null
        val shown = dishes.take(HomeContent.TONIGHT_MENU_VISIBLE)
        if (shown.isEmpty()) {
            gridHost.addView(
                context.textView(HomeContent.TABLE_EMPTY_TEXT, 12f, context.color(R.color.on_surface_variant)),
            )
            return
        }
        shown.forEachIndexed { index, dish ->
            val card = FocusableCardView(context, cornerRadiusDesign = 10f, focusedScale = 1.03f).apply {
                background = Shapes.roundRect(Color.TRANSPARENT, UiScale.dpf(10f))
                orientation = LinearLayout.VERTICAL
                setDesignPadding(2f, 2f, 2f, 2f)
                setOnClickListener {
                    dismiss()
                    onOpen(dish.recipe)
                }
            }
            card.contentDescription = "${dish.recipe.name}，${HomeContent.tableItemSub(dish.label, dish.recipe.estimatedMinutes)}"
            val cover = RecipeCoverView(context).apply {
                bind(dish.recipe, paletteMap, full = false)
            }
            card.addView(cover, linearParams(height = UiScale.dp(94f)))
            val name = context.textView(dish.recipe.name, 13f, context.color(R.color.on_surface), bold = true).apply {
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                gravity = Gravity.CENTER_VERTICAL
            }
            card.addView(name, linearParams(height = UiScale.dp(18f), top = 6f))
            val sub = context.textView(
                HomeContent.tableItemSub(dish.label, dish.recipe.estimatedMinutes),
                10.5f,
                context.color(R.color.on_surface_variant),
            ).apply {
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                gravity = Gravity.CENTER_VERTICAL
            }
            card.addView(sub, linearParams(height = UiScale.dp(15f), top = 1f))
            gridHost.addView(
                card,
                linearParams(
                    width = 0,
                    height = ViewGroup.LayoutParams.WRAP_CONTENT,
                    left = if (index == 0) 0f else 6f,
                ).apply { weight = 1f },
            )
            if (index == 0) firstCard = card
        }
    }

    private fun restoreOpenerFocus() {
        val opener = openerFocus ?: return
        opener.post {
            if (opener.isAttachedToWindow && opener.isShown && !opener.isFocused) {
                opener.requestFocus()
            }
        }
    }
}
