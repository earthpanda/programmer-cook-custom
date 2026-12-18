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
 * TV 确认弹层（退出做饭 / 清空收藏 / 清空最近观看）：
 * 半透明遮罩 + 居中面板 + [取消] [确定]，默认焦点在「取消」防误触，BACK 等同取消。
 */
class TvConfirmDialog(
    context: Context,
    title: String,
    message: String? = null,
    confirmText: String = "确定",
    cancelText: String = "取消",
    focusConfirm: Boolean = false,
    private val onConfirm: () -> Unit = {},
    private val onCancel: () -> Unit = {},
) : Dialog(context) {

    private val cancelButton: TextView
    private val confirmButton: TextView

    /** 打开弹层前的焦点控件：关闭弹层后把焦点还给它（C2：不要跳回顶部「退出做饭」/ 首个按钮）。 */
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
                UiScale.dpf(12f),
                context.color(R.color.outline),
                UiScale.dp(1f).coerceAtLeast(1),
            )
            setDesignPadding(22f, 18f, 22f, 16f)
        }
        val titleView = context.textView(title, 16f, context.color(R.color.on_surface), bold = true)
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
        cancelButton = Widgets.ghostPill(context, cancelText, 11.5f)
        confirmButton = Widgets.primaryPill(context, confirmText, 11.5f)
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
}
