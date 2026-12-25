package com.yexingyu.howtocook.tv

import android.content.Context
import android.content.Intent
import android.graphics.Typeface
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
import com.yexingyu.howtocook.tv.ui.HintBarView
import com.yexingyu.howtocook.tv.ui.HomeContent
import com.yexingyu.howtocook.tv.ui.Shapes
import com.yexingyu.howtocook.tv.ui.TextMetrics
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
    private lateinit var hintBar: HintBarView
    private var tipId: String? = null

    /** 当前焦点区域：正文阅读区 / 返回胶囊（底部提示条文案随它切换，§11.6）。 */
    private var hintZone: Int = TipHints.ZONE_BODY

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        root = newRoot()
        setContentView(root)
        // P0-2（vc18）：加载文字居中完整显示（旧写法把 Gravity.CENTER=17 当成 width 传给 frameParams → 竖排被裁）
        loadingView = textView(getString(R.string.main_status_loading), 14f, color(R.color.t_2)).apply {
            gravity = Gravity.CENTER
            setDesignPadding(TvActivity.SAFE_SIDE_DP, 0f, TvActivity.SAFE_SIDE_DP, 0f)
        }
        root.addView(loadingView, frameParams(gravity = Gravity.CENTER))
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
        backBtn = Widgets.backPill(this).apply { id = View.generateViewId() }
        backBtn.setOnClickListener { finish() }
        top.addView(backBtn, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(Widgets.BACK_PILL_HEIGHT_DP)))

        // 标题 32px（16 设计 sp）/ 800 字重（sans-serif-black，缺失时回退系统默认，不崩）
        titleView = textView("", TITLE_SP, color(R.color.t_1), bold = true).apply {
            typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.CENTER_VERTICAL
            TextMetrics.applySafeTitle(this)
        }
        top.minimumHeight = dp(30f)
        top.addView(titleView, linearParams(width = 0, left = 10f).apply { weight = 1f })

        metaView = textView("", 10.5f, color(R.color.t_3)).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        top.addView(metaView, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, left = 10f))
        main.addView(top, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        // 顶栏下一条极淡 hairline：正文区与标题行分开，不再用卡片边框
        main.addView(
            View(this).apply { background = Shapes.roundRect(color(R.color.card_line_soft), 0f) },
            linearParams(height = dp(0.5f).coerceAtLeast(1), top = 4f),
        )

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

        hintBar = addHintBar(
            root,
            TipHints.hints(hintZone),
            rightText = "",
        )
        hintBar.setContentInset(TvActivity.SAFE_SIDE_DP, TvActivity.SAFE_SIDE_DP)
        // 提示条随焦点区域切换：焦点在「‹ 返回」胶囊时给出 OK 说明；回到正文则只留滚动阅读（§11.6）
        root.viewTreeObserver.addOnGlobalFocusChangeListener { _, newFocus -> onFocusZoneChanged(newFocus) }
    }

    private fun onFocusZoneChanged(newFocus: View?) {
        val zone = if (newFocus === backBtn) TipHints.ZONE_BACK else TipHints.ZONE_BODY
        if (zone == hintZone) return
        hintZone = zone
        updateHintBar()
    }

    private fun updateHintBar() {
        if (!::hintBar.isInitialized) return
        hintBar.setHints(TipHints.hints(hintZone), rightText = "")
    }

    private fun bindTip(tip: Tip?) {
        content.removeAllViews()
        if (tip == null) {
            titleView.text = "找不到这条技巧"
            metaView.text = ""
            content.addView(textView("找不到这条技巧 · 按 BACK 返回", BODY_SP, color(R.color.t_2)))
            backBtn.post { backBtn.requestFocus() }
            return
        }
        titleView.text = TipFormatter.cleanInline(tip.title)
        metaView.text = HomeContent.tipKicker(tip.readMinutes)
        val lines = TipFormatter.lines(tip)
        if (lines.isEmpty()) {
            content.addView(textView(TipFormatter.cleanInline(tip.title), BODY_SP, color(R.color.t_2)))
        } else {
            lines.forEach { line -> content.addView(renderLine(line.text, line.style)) }
        }
        scroll.scrollTo(0, 0)
        backBtn.post { if (currentFocus == null) backBtn.requestFocus() }
    }

    private fun renderLine(text: String, style: TipLineStyle): TextView = when (style) {
        TipLineStyle.HEADING -> textView(text, 17f, color(R.color.t_1), bold = true).apply {
            setLineSpacing(dp(2f).toFloat(), 1.3f)
        }
        TipLineStyle.SUBHEADING -> textView(text, 14.5f, color(R.color.t_1), bold = true).apply {
            setLineSpacing(dp(2f).toFloat(), 1.3f)
        }
        // 正文 13 设计 sp = 26px（≥ 正文档 25px），行距 1.5，可滚动阅读
        TipLineStyle.BODY -> textView(text, BODY_SP, color(R.color.t_1)).apply {
            setLineSpacing(dp(2f).toFloat(), 1.5f)
        }
        TipLineStyle.BULLET -> textView(text, 12.5f, color(R.color.t_2)).apply {
            setLineSpacing(dp(1f).toFloat(), 1.45f)
        }
        TipLineStyle.CODE -> textView(text, 12.5f, color(R.color.t_1)).apply {
            setLineSpacing(dp(1.5f).toFloat(), 1.45f)
            setDesignPadding(9f, 6f, 9f, 6f)
            background = Shapes.roundRect(
                color(R.color.card_0),
                UiScale.dpf(7f),
                color(R.color.line_1),
                dp(0.5f).coerceAtLeast(1),
            )
        }
        TipLineStyle.TABLE -> textView(text, 12.5f, color(R.color.t_2)).apply {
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

        /** 标题字号（设计 sp）：16 = 32px @主盒（800 字重）。 */
        const val TITLE_SP = 16f

        /** 正文字号（设计 sp）：13 = 26px @主盒（≥ 正文档 25px）。 */
        const val BODY_SP = 13f

        /** 技巧阅读页入口：按 `tips.json` 的 tip id 打开。 */
        fun intent(context: Context, tipId: String): Intent =
            Intent(context, TipActivity::class.java).putExtra(EXTRA_TIP_ID, tipId)
    }
}

/**
 * P1-7 技巧阅读页底部提示条文案（纯逻辑，可单测）：焦点在正文 → 只提示滚动阅读；
 * 焦点在「‹ 返回」胶囊 → 补一行 OK 说明（提示条与当前焦点一致）。
 */
object TipHints {

    /** 焦点在正文阅读区（滚动容器）。 */
    const val ZONE_BODY = 0

    /** 焦点在顶部「‹ 返回」胶囊（或找不到技巧时的兜底焦点）。 */
    const val ZONE_BACK = 1

    fun hints(zone: Int): List<Pair<String, String>> = when (zone) {
        ZONE_BACK -> listOf(
            "OK" to "返回上一页",
            "↓" to "滚动阅读",
            "BACK" to "返回",
        )
        else -> listOf(
            "方向键" to "滚动阅读",
            "BACK" to "返回",
        )
    }
}
