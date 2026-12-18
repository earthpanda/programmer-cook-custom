package com.yexingyu.howtocook.tv

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.lifecycle.lifecycleScope
import com.yexingyu.howtocook.tv.data.Tip
import com.yexingyu.howtocook.tv.ui.FocusableScrollView
import com.yexingyu.howtocook.tv.ui.HomeContent
import com.yexingyu.howtocook.tv.ui.Shapes
import com.yexingyu.howtocook.tv.ui.TipFormatter
import com.yexingyu.howtocook.tv.ui.TipLineStyle
import com.yexingyu.howtocook.tv.ui.TvActivity
import com.yexingyu.howtocook.tv.ui.UiScale
import com.yexingyu.howtocook.tv.ui.Widgets
import com.yexingyu.howtocook.tv.ui.color
import com.yexingyu.howtocook.tv.ui.frameParams
import com.yexingyu.howtocook.tv.ui.linearParams
import com.yexingyu.howtocook.tv.ui.setDesignPadding
import com.yexingyu.howtocook.tv.ui.textView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 厨房技巧阅读页（0.4.0 新增，首页「今日小技巧」卡与详情页「小技巧」链接的落点）：
 * - 顶部：`‹ 返回` + 技巧标题 + 阅读时长（`今日小技巧 · N 分钟`）；
 * - 正文：清洗后的只读文本（[TipFormatter] 去掉 Markdown 链接 / 强调 / 反引号 / 表格竖线，字号 ≥ 24px 等效），
 *   放在可聚焦滚动容器里：方向键上下滚动，滚到顶再按 ↑ 回到返回按钮；
 * - 没有上一篇 / 下一篇，没有交互按钮；BACK 直接返回上一页。
 */
class TipActivity : TvActivity() {

    private lateinit var root: FrameLayout
    private lateinit var loadingView: TextView
    private lateinit var backBtn: TextView
    private lateinit var titleView: TextView
    private lateinit var metaView: TextView
    private lateinit var scroll: FocusableScrollView
    private lateinit var content: LinearLayout
    private var tipId: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        root = newRoot()
        setContentView(root)
        loadingView = textView(getString(R.string.main_status_loading), 14f, color(R.color.on_surface_variant))
        root.addView(loadingView, frameParams(Gravity.CENTER))
        tipId = intent?.getStringExtra(EXTRA_TIP_ID)
        loadData()
    }

    private fun loadData() {
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { repo.preload() } }
            result.fold(
                onSuccess = { catalog ->
                    buildContent()
                    val tip = tipId?.let { id -> catalog.tips.firstOrNull { it.id == id } }
                    bindTip(tip)
                },
                onFailure = { error ->
                    loadingView.text = getString(
                        R.string.main_status_failed,
                        error.message ?: error.javaClass.simpleName,
                    )
                },
            )
        }
    }

    private fun buildContent() {
        root.removeAllViews()
        val main = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setDesignPadding(TvActivity.SAFE_SIDE_DP, TvActivity.SAFE_TOP_DP, TvActivity.SAFE_SIDE_DP, 0f)
            clipChildren = false
        }
        root.addView(
            main,
            frameParams(height = ViewGroup.LayoutParams.MATCH_PARENT, bottom = TvActivity.CONTENT_BOTTOM_MARGIN_DP),
        )

        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
        }
        backBtn = Widgets.ghostPill(this, "‹ 返回", 9.5f).apply { id = View.generateViewId() }
        backBtn.setOnClickListener { finish() }
        top.addView(backBtn, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(24f)))

        titleView = textView("", 18f, color(R.color.on_surface), bold = true).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.CENTER_VERTICAL
        }
        top.addView(titleView, linearParams(width = 0, height = dp(26f), left = 10f).apply { weight = 1f })

        metaView = textView("", 10.5f, color(R.color.on_surface_variant)).apply { maxLines = 1 }
        top.addView(metaView, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, left = 10f))
        main.addView(top, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(30f)))

        scroll = FocusableScrollView(this).apply {
            id = View.generateViewId()
            isFillViewport = false
            scrollKeysEnabled = true
            clipChildren = true
            clipToPadding = true
            setDesignPadding(2f, 6f, 2f, 14f)
            isFocusable = true
            isFocusableInTouchMode = false
        }
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
        }
        scroll.addView(
            content,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT),
        )
        main.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f).apply {
            topMargin = dp(6f)
        })
        // 返回按钮 ↓ 进入正文；正文滚到顶再按 ↑ 回到返回按钮（FocusableScrollView 到顶返回 false，交还焦点系统）
        backBtn.nextFocusDownId = scroll.id
        backBtn.setOnKeyListener { _, keyCode, event ->
            if (event.action == KeyEvent.ACTION_DOWN && keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                scroll.requestFocus()
                true
            } else {
                false
            }
        }

        addHintBar(
            root,
            listOf(
                "方向键" to "滚动阅读",
                "BACK" to "返回",
            ),
            rightText = "厨房技巧 · 离线",
        )
    }

    private fun bindTip(tip: Tip?) {
        content.removeAllViews()
        if (tip == null) {
            titleView.text = "找不到这条技巧"
            metaView.text = ""
            content.addView(textView("找不到这条技巧 · 按 BACK 返回", 13f, color(R.color.on_surface_variant)))
            backBtn.post { backBtn.requestFocus() }
            return
        }
        titleView.text = TipFormatter.cleanInline(tip.title)
        metaView.text = HomeContent.tipKicker(tip.readMinutes)
        val lines = TipFormatter.lines(tip)
        if (lines.isEmpty()) {
            content.addView(textView(TipFormatter.cleanInline(tip.title), 13f, color(R.color.on_surface_variant)))
        } else {
            lines.forEach { line -> content.addView(renderLine(line.text, line.style)) }
        }
        scroll.scrollTo(0, 0)
        backBtn.post { if (currentFocus == null) backBtn.requestFocus() }
    }

    private fun renderLine(text: String, style: TipLineStyle): TextView = when (style) {
        TipLineStyle.HEADING -> textView(text, 17f, color(R.color.on_surface), bold = true).apply {
            setLineSpacing(dp(2f).toFloat(), 1.3f)
        }
        TipLineStyle.SUBHEADING -> textView(text, 14.5f, color(R.color.on_surface), bold = true).apply {
            setLineSpacing(dp(2f).toFloat(), 1.3f)
        }
        TipLineStyle.BODY -> textView(text, 13f, color(R.color.on_surface)).apply {
            setLineSpacing(dp(2f).toFloat(), 1.5f)
        }
        TipLineStyle.BULLET -> textView(text, 12.5f, color(R.color.on_surface_variant)).apply {
            setLineSpacing(dp(1f).toFloat(), 1.45f)
        }
        TipLineStyle.CODE -> textView(text, 12f, color(R.color.on_surface)).apply {
            setLineSpacing(dp(1.5f).toFloat(), 1.45f)
            setDesignPadding(9f, 6f, 9f, 6f)
            background = Shapes.roundRect(
                color(R.color.surface),
                UiScale.dpf(7f),
                color(R.color.card_line),
                dp(0.5f).coerceAtLeast(1),
            )
        }
        TipLineStyle.TABLE -> textView(text, 12f, color(R.color.on_surface_variant)).apply {
            setLineSpacing(dp(1f).toFloat(), 1.4f)
        }
    }.apply {
        // 行间距：标题类上方留白更大（用顶部 margin 区分层级）
        val topDesign = when (style) {
            TipLineStyle.HEADING -> 12f
            TipLineStyle.SUBHEADING -> 9f
            TipLineStyle.BODY -> 5f
            TipLineStyle.BULLET -> 3f
            TipLineStyle.CODE -> 6f
            TipLineStyle.TABLE -> 2f
        }
        layoutParams = linearParams(top = topDesign)
    }

    companion object {
        private const val EXTRA_TIP_ID = "tip_id"

        /** 技巧阅读页入口：按 `tips.json` 的 tip id 打开。 */
        fun intent(context: Context, tipId: String): Intent =
            Intent(context, TipActivity::class.java).putExtra(EXTRA_TIP_ID, tipId)
    }
}
