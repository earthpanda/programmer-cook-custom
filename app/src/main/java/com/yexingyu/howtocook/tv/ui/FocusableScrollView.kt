package com.yexingyu.howtocook.tv.ui

import android.content.Context
import android.util.AttributeSet
import android.view.KeyEvent
import android.view.View
import android.widget.ScrollView

/**
 * 可聚焦的纵向滚动容器（详情页两栏、做饭模式长步骤、清单等）：
 * - 获得焦点后 ▲▼ 滚动内容（每次约 35 设计 dp）；
 * - 已经滚到顶 / 底时返回 false，把 ▲▼ 交还给焦点系统去移动到别的区域（不设焦点陷阱）。
 */
class FocusableScrollView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : ScrollView(context, attrs) {

    /** 为 true 时不把 ▲▼ 用于滚动（交给 OnKeyListener / 焦点搜索）。 */
    var scrollKeysEnabled: Boolean = true

    init {
        isFocusable = true
        isFocusableInTouchMode = false
        isVerticalScrollBarEnabled = true
        clipToPadding = false
        clipChildren = false
        overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (scrollKeysEnabled) {
            when (keyCode) {
                KeyEvent.KEYCODE_DPAD_DOWN -> {
                    if (canScrollVertically(1)) {
                        smoothScrollBy(0, UiScale.dp(35f))
                        return true
                    }
                    return false
                }
                KeyEvent.KEYCODE_DPAD_UP -> {
                    if (canScrollVertically(-1)) {
                        smoothScrollBy(0, -UiScale.dp(35f))
                        return true
                    }
                    return false
                }
            }
        }
        return super.onKeyDown(keyCode, event)
    }
}
