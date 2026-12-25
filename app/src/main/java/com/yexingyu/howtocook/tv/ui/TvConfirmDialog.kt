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

/**
 * TV 确认弹层（清空收藏 / 清空最近观看 / 回滚 / 退出确认）：
 * - vc32（G-13）：标题 = 宋体 700（[Fonts.serifBold]，Noto Serif SC Bold）；标题里的英文半角 `?` 统一归一成
 *   全角 `？`（「清空收藏？」「清空最近观看？」「回滚到内置数据包？」）；面板圆角收 4 设计 dp + 1px `rule_main` 描边；
 * - 危险确认按钮（[danger] = true：清空 / 回滚）走朱砂 `cinnabar` 实底（[Widgets.dangerPill]），普通确认仍墨底；
 * - 半透明遮罩 + 居中面板 + [取消] [确定]：默认焦点在「取消」防误触，→ 显式移到确认键，BACK 等同取消；
 *   关闭（取消 / 确定 / BACK）后焦点还原到触发按钮。
 */
class TvConfirmDialog(
    context: Context,
    title: String,
    message: String? = null,
    confirmText: String = "确定",
    cancelText: String = "取消",
    focusConfirm: Boolean = false,
    /** 危险确认（清空收藏 / 清空最近观看 / 回滚）：确认按钮用朱砂色。 */
    private val danger: Boolean = false,
    private val onConfirm: () -> Unit = {},
    private val onCancel: () -> Unit = {},
) : Dialog(context) {

    private val cancelButton: TextView
    private val confirmButton: TextView

    /** 打开弹层前的焦点控件：关闭弹层后把焦点还给它（C2：不要跳回顶部首个按钮）。 */
    private val openerFocus: View? = (context as? Activity)?.currentFocus

    init {
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        val root = FrameLayout(context).apply {
            setBackgroundColor(0x99000000.toInt())
        }
        val panel = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = Shapes.roundRect(
                context.color(R.color.surface),
                UiScale.dpf(CORNER_RADIUS_DP),
                context.color(R.color.rule_main),
                UiScale.dp(1f).coerceAtLeast(1),
            )
            setDesignPadding(22f, 18f, 22f, 16f)
        }
        // vc32（G-13）：标题宋体 700；标题里的英文半角 ? 一律归一成中文全角 ？
        val titleView = context.textView(fullWidthTitle(title), TITLE_SP, context.color(R.color.on_surface), bold = true)
        titleView.typeface = Fonts.serifBold(context)
        TextMetrics.applySafeTitle(titleView)
        panel.addView(titleView, linearParams())

        if (!message.isNullOrBlank()) {
            val messageView = context.textView(message, 11f, context.color(R.color.on_surface_variant))
            messageView.setLineSpacing(0f, 1.3f)
            panel.addView(messageView, linearParams(top = 7f))
        }

        val buttonRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
        }
        cancelButton = Widgets.ghostPill(context, cancelText, 11.5f).apply { id = View.generateViewId() }
        confirmButton = (if (danger) Widgets.dangerPill(context, confirmText, 11.5f) else Widgets.primaryPill(context, confirmText, 11.5f))
            .apply { id = View.generateViewId() }
        // 默认焦点「取消」；→ 明确落到确认键（← 回取消），关闭后焦点回触发按钮
        cancelButton.nextFocusRightId = confirmButton.id
        confirmButton.nextFocusLeftId = cancelButton.id
        buttonRow.addView(cancelButton, linearParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT, right = 10f))
        buttonRow.addView(confirmButton, linearParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        panel.addView(buttonRow, linearParams(top = 14f))

        root.addView(
            panel,
            FrameLayout.LayoutParams(UiScale.dp(360f), FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER),
        )
        setContentView(root)
        window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            attributes = attributes?.apply { dimAmount = 0.55f }
        }
        setCanceledOnTouchOutside(false)
        cancelButton.setOnClickListener { dismiss(); onCancel() }
        confirmButton.setOnClickListener { dismiss(); onConfirm() }
        setOnCancelListener { onCancel() }
        setOnShowListener { (if (focusConfirm) confirmButton else cancelButton).requestFocus() }
        setOnDismissListener { restoreOpenerFocus() }
    }

    /** 关闭（取消 / 确定 / BACK）后把焦点还原到打开前的控件（若它还在窗口里）。 */
    private fun restoreOpenerFocus() {
        val opener = openerFocus ?: return
        opener.post {
            if (opener.isAttachedToWindow && opener.isShown && !opener.isFocused) {
                opener.requestFocus()
            }
        }
    }

    companion object {
        /** 面板圆角（设计 dp）：vc32 从 12 收到 4 + 1px `rule_main` 描边。 */
        const val CORNER_RADIUS_DP = 4f

        /** 弹窗标题字号（设计 sp）：16（宋体 700）。 */
        const val TITLE_SP = 16f

        /** 标题文案归一：英文半角 `?` → 中文全角 `？`（「清空收藏？」「清空最近观看？」「回滚到内置数据包？」）。 */
        fun fullWidthTitle(title: String): String = title.replace('?', '？')
    }
}
