package com.yexingyu.howtocook.tv

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextUtils
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.lifecycle.lifecycleScope
import com.yexingyu.howtocook.tv.data.PlaceholderPaletteMap
import com.yexingyu.howtocook.tv.data.Recipe
import com.yexingyu.howtocook.tv.data.StepTimer
import com.yexingyu.howtocook.tv.logic.CookStep
import com.yexingyu.howtocook.tv.logic.CookingSteps
import com.yexingyu.howtocook.tv.logic.StepCopy
import com.yexingyu.howtocook.tv.logic.CookingTimers
import com.yexingyu.howtocook.tv.logic.RecipeMeta
import com.yexingyu.howtocook.tv.logic.StepHighlighter
import com.yexingyu.howtocook.tv.ui.FocusableRowView
import com.yexingyu.howtocook.tv.ui.FocusableScrollView
import com.yexingyu.howtocook.tv.ui.HintBarView
import com.yexingyu.howtocook.tv.ui.Shapes
import com.yexingyu.howtocook.tv.ui.StepSpans
import com.yexingyu.howtocook.tv.ui.TvActivity
import com.yexingyu.howtocook.tv.ui.TvConfirmDialog
import com.yexingyu.howtocook.tv.ui.UiScale
import com.yexingyu.howtocook.tv.ui.Widgets
import com.yexingyu.howtocook.tv.ui.color
import com.yexingyu.howtocook.tv.ui.designTextSize
import com.yexingyu.howtocook.tv.ui.frameParams
import com.yexingyu.howtocook.tv.ui.linearParams
import com.yexingyu.howtocook.tv.ui.setDesignPadding
import com.yexingyu.howtocook.tv.ui.textView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 做饭模式：
 * 备料页（原料清单勾选）→ 一屏一步（大字步骤 + 关键词高亮 + 计时器）→ 完成页。
 *
 * - 屏幕常亮：进入即 [WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON]，退出清除；
 * - 计时器来自 `steps[].flat[].timers`，OK 开始 / 暂停，+1 分钟 / 重置，
 *   计时结束只提示、不自动切换步骤，支持多个计时并行；
 * - 每步进度写本地（[com.yexingyu.howtocook.tv.data.UserStore.updateProgress]），退出 / 重进可恢复；
 * - Back 与顶部「退出做饭」都需要确认（防误触丢进度）。
 */
class CookActivity : TvActivity() {

    private enum class Phase { PREP, STEPS, DONE }

    private class ActiveTimer(
        val stepIndex: Int,
        val timerIndex: Int,
        val spec: StepTimer,
    ) {
        var totalSeconds: Int = spec.seconds
        var remaining: Int = spec.seconds
        var running: Boolean = false
        var finished: Boolean = false
        var endAtElapsed: Long = 0L
    }

    private data class PrepItem(val section: String, val text: String)

    private lateinit var root: FrameLayout
    private lateinit var loadingView: TextView
    private lateinit var contentHost: FrameLayout
    private lateinit var crumbTitle: TextView
    private lateinit var crumbSub: TextView
    private lateinit var exitBtn: TextView
    private lateinit var progressRow: LinearLayout
    private lateinit var progressText: TextView
    private lateinit var timerStatusText: TextView
    private lateinit var hintBar: HintBarView

    private var recipe: Recipe? = null
    private var palettes: PlaceholderPaletteMap? = null
    private var steps: List<CookStep> = emptyList()
    private var phase: Phase = Phase.PREP
    private var stepIndex = 0
    private var activeTimerIndex = 0
    private var sessionStartElapsed = 0L
    private val timers = LinkedHashMap<String, ActiveTimer>()

    // 步骤页控件
    private var stepTag: TextView? = null
    /** 阶段标题第二行（独立 TextView；无阶段时隐藏，不与阶段号 / 步数同行混排，WP4.2 R-4）。 */
    private var stepSectionTag: TextView? = null
    private var timerEndBanner: TextView? = null
    private var stepScroll: FocusableScrollView? = null
    private var stepText: TextView? = null
    private var timerPanel: LinearLayout? = null
    private var noTimerHint: TextView? = null
    private var timerDisplay: TextView? = null
    private var timerDetail: TextView? = null
    private var timerChipsRow: LinearLayout? = null
    private var timerToggleBtn: TextView? = null
    private var timerResetBtn: TextView? = null
    private var timerPlusBtn: TextView? = null
    private var prevBtn: TextView? = null
    private var nextBtn: TextView? = null

    private val handler = Handler(Looper.getMainLooper())
    private val ticker = object : Runnable {
        override fun run() {
            tickTimers()
            if (timers.values.any { it.running }) handler.postDelayed(this, 250L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 做饭模式全程屏幕常亮
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        root = newRoot()
        setContentView(root)
        loadingView = textView(getString(R.string.main_status_loading), 14f, color(R.color.on_surface_variant))
        root.addView(loadingView, frameParams(Gravity.CENTER))

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when (phase) {
                    Phase.PREP -> finish()
                    Phase.STEPS -> confirmExit()
                    Phase.DONE -> goHome()
                }
            }
        })
        loadRecipe(savedInstanceState?.getInt(KEY_STEP_INDEX, -1) ?: -1)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (phase == Phase.STEPS) outState.putInt(KEY_STEP_INDEX, stepIndex)
    }

    override fun onDestroy() {
        handler.removeCallbacks(ticker)
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        super.onDestroy()
    }

    private fun loadRecipe(savedStep: Int) {
        val recipeId = intent.getStringExtra(EXTRA_RECIPE_ID)
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val catalog = repo.preload()
                    catalog to recipeId?.let { repo.recipeById(it) }
                }
            }
            result.fold(
                onSuccess = { (catalog, found) ->
                    if (found == null) {
                        loadingView.text = "找不到这道菜谱"
                        return@fold
                    }
                    palettes = catalog.palettes
                    recipe = found
                    steps = CookingSteps.build(found)
                    buildShell()
                    val savedProgress = store.progressOf(found.uid)
                    val resumeIndex = when {
                        savedStep >= 0 -> savedStep
                        savedProgress != null -> savedProgress.stepIndex ?: 0
                        else -> -1
                    }
                    if (resumeIndex >= 0 && steps.isNotEmpty()) {
                        sessionStartElapsed = SystemClock.elapsedRealtime()
                        stepIndex = resumeIndex.coerceIn(0, steps.lastIndex)
                        phase = Phase.STEPS
                        showStepsPage(initial = true)
                        if (savedProgress != null) {
                            toast(StepCopy.resumeToast(steps[stepIndex], steps.size))
                        }
                    } else {
                        showPrepPage()
                    }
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

    // ---------------------------------------------------------------- 外壳

    private fun buildShell() {
        root.removeAllViews()
        val main = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setDesignPadding(TvActivity.SAFE_SIDE_DP, TvActivity.SAFE_TOP_DP, TvActivity.SAFE_SIDE_DP, 0f)
            clipChildren = false
        }
        root.addView(main, frameParams(height = ViewGroup.LayoutParams.MATCH_PARENT, bottom = TvActivity.CONTENT_BOTTOM_MARGIN_DP))

        // 顶部条
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        exitBtn = Widgets.ghostPill(this, "退出做饭", 10f)
        exitBtn.setOnClickListener {
            when (phase) {
                Phase.PREP -> finish()
                Phase.STEPS -> confirmExit()
                Phase.DONE -> goHome()
            }
        }
        top.addView(exitBtn, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(25f)))

        val crumb = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        crumbTitle = textView("", 13.5f, color(R.color.on_surface), bold = true)
        crumbSub = textView("", 9.5f, color(R.color.on_surface_variant))
        crumbTitle.maxLines = 1
        crumbTitle.ellipsize = TextUtils.TruncateAt.END
        crumbSub.maxLines = 1
        crumbSub.ellipsize = TextUtils.TruncateAt.END
        crumb.addView(crumbTitle, linearParams())
        crumb.addView(crumbSub, linearParams())
        top.addView(crumb, linearParams(width = 0, left = 10f).apply { weight = 1f })

        timerStatusText = textView("", 9.5f, color(R.color.on_surface), bold = true)
        timerStatusText.maxLines = 1
        timerStatusText.visibility = View.GONE
        top.addView(timerStatusText, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, right = 8f))

        val keepOn = Widgets.statusPill(this, "● 屏幕常亮", active = true, designSp = 9f)
        top.addView(keepOn, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, right = 6f))
        val offline = Widgets.statusPill(this, "离线", active = false, designSp = 9f)
        top.addView(offline, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT))
        main.addView(top, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(36f)))

        // 进度行
        val progressLine = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        progressRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        progressLine.addView(progressRow, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT))
        progressText = textView("", 9.5f, color(R.color.on_surface_variant), bold = true)
        progressLine.addView(progressText, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, left = 8f))
        main.addView(progressLine, linearParams(height = dp(12f), top = 3f))

        // 内容区
        contentHost = FrameLayout(this).apply { clipChildren = false }
        main.addView(contentHost, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        hintBar = addHintBar(root, emptyList(), rightText = HINT_RIGHT)
    }

    private fun updateHeader() {
        val r = recipe ?: return
        crumbTitle.text = r.name
        crumbSub.text = buildString {
            append(r.categoryName)
            append(" · ").append(steps.size).append(" 步")
            // WP4.5 估算标注：时长带「约」/ 缺失写「时长未知」；卡路里带「约 …（估算）」
            append(" · ").append(RecipeMeta.durationText(r.estimatedMinutes))
            val calories = RecipeMeta.caloriesText(r.calories)
            if (calories.isNotEmpty()) append(" · ").append(calories)
        }
    }

    private fun updateHintBar() {
        val hints = when (phase) {
            Phase.PREP -> listOf(
                "▲▼" to "在备料清单中移动",
                "OK" to "勾选 / 开始烹饪",
                "BACK" to "返回详情",
            )
            Phase.STEPS -> listOf(
                "◀▶" to "切换步骤（步骤区）",
                "OK" to "步骤区下一步 · 计时器 开始/暂停",
                "▲▼" to "滚动长步骤 / 切换到计时器与下一步按钮",
                "BACK" to "退出（需确认）",
            )
            Phase.DONE -> listOf(
                "方向键" to "选择",
                "OK" to "确定",
                "BACK" to "返回首页",
            )
        }
        hintBar.setHints(hints, HINT_RIGHT)
    }

    // ---------------------------------------------------------------- 备料页

    private fun showPrepPage() {
        phase = Phase.PREP
        updateHeader()
        updateHintBar()
        progressRow.visibility = View.INVISIBLE
        progressText.text = ""
        timerStatusText.visibility = View.GONE
        contentHost.removeAllViews()

        val r = recipe ?: return
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
        }
        page.addView(textView("备料清单", 22f, color(R.color.on_surface), bold = true))
        val prepItems = collectPrepItems(r)
        page.addView(
            textView("${r.name} · 共 ${prepItems.size} 项 · 按 OK 勾选，准备好后开始烹饪", 11f, color(R.color.on_surface_variant)),
            linearParams(top = 2f, bottom = 5f),
        )

        val scroll = FocusableScrollView(this).apply {
            isFillViewport = false
            clipToPadding = true
            setDesignPadding(4f, 2f, 4f, 2f)
            background = Shapes.roundRect(
                0x14FFFFFF,
                UiScale.dpf(8f),
                color(R.color.outline),
                dp(0.6f).coerceAtLeast(1),
            )
            // 清单行自己可聚焦：滚动容器不接收焦点，D-pad 直接落在清单行上
            isFocusable = false
            isFocusableInTouchMode = false
        }
        val list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
        }
        var lastSection = ""
        prepItems.forEach { item ->
            if (item.section != lastSection) {
                lastSection = item.section
                list.addView(
                    textView(item.section, 11.5f, color(R.color.on_surface), bold = true),
                    linearParams(top = 6f, bottom = 2f, left = 4f),
                )
            }
            val row = CheckRowView(this, item.text)
            list.addView(
                row,
                linearParams(height = dp(24f)).apply { topMargin = dp(1f) },
            )
        }
        scroll.addView(list, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        page.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f).apply { topMargin = dp(2f) })

        val bottomRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val startBtn = Widgets.primaryPill(this, "开始烹饪 ▶", 12f)
        startBtn.setOnClickListener { startCooking() }
        bottomRow.addView(startBtn, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(27f)))
        val tip = textView("清单只在本页勾选，不改动菜谱原文", 10f, color(R.color.text_tertiary))
        bottomRow.addView(tip, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, left = 12f))
        page.addView(bottomRow, linearParams(top = 6f))

        contentHost.addView(page, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        startBtn.post { startBtn.requestFocus() }
    }

    private fun collectPrepItems(recipe: Recipe): List<PrepItem> {
        val items = ArrayList<PrepItem>()
        recipe.ingredients.forEach { group ->
            val section = group.title?.trim()?.takeIf { it.isNotEmpty() } ?: "必备原料"
            group.items.forEach { item -> items += PrepItem(section, com.yexingyu.howtocook.tv.logic.StepHighlighter.stripMarkdown(item)) }
        }
        recipe.tools.forEach { tool -> items += PrepItem("工具", com.yexingyu.howtocook.tv.logic.StepHighlighter.stripMarkdown(tool)) }
        recipe.calculation.rawLines.filter { it.isNotBlank() }.forEach { line ->
            items += PrepItem("用量（每份）", com.yexingyu.howtocook.tv.logic.StepHighlighter.stripMarkdown(line))
        }
        return items
    }

    private fun startCooking() {
        sessionStartElapsed = SystemClock.elapsedRealtime()
        stepIndex = 0
        phase = Phase.STEPS
        showStepsPage(initial = true)
    }

    // ---------------------------------------------------------------- 步骤页

    private fun showStepsPage(initial: Boolean) {
        phase = Phase.STEPS
        updateHeader()
        updateHintBar()
        progressRow.visibility = View.VISIBLE
        contentHost.removeAllViews()

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
        }
        // 顶栏文案（WP4.2 R-4）：阶段 S · 第 N 步 / 共 T 步（无阶段只有 第 N 步 / 共 T 步）；阶段标题独立第二行
        stepTag = textView("", 12f, color(R.color.on_surface), bold = true)
        page.addView(stepTag, linearParams(height = dp(16f)))
        stepSectionTag = textView("", 10f, color(R.color.on_surface_variant)).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            visibility = View.GONE
        }
        page.addView(stepSectionTag, linearParams(height = dp(13f)))

        timerEndBanner = textView("", 10f, color(R.color.on_surface), bold = true).apply {
            visibility = View.GONE
            setDesignPadding(8f, 3f, 8f, 3f)
            background = Shapes.roundRect(color(R.color.surface), UiScale.dpf(6f), color(R.color.outline), dp(1f).coerceAtLeast(1))
        }
        page.addView(timerEndBanner, linearParams(top = 1f, bottom = 1f))

        stepScroll = FocusableScrollView(this).apply {
            // fillViewport + 垂直居中容器：短步骤在步骤区垂直居中，避免中部大片空白（0.2.1 复验第 3 项）
            isFillViewport = true
            clipToPadding = false
            setDesignPadding(0f, 4f, 6f, 4f)
            scrollKeysEnabled = true
            id = View.generateViewId()
        }
        stepText = textView("", 43f, color(R.color.on_surface), bold = false).apply {
            setLineSpacing(0f, 1.08f)
        }
        val stepContent = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
        }
        stepContent.addView(stepText, linearParams())
        stepScroll!!.addView(
            stepContent,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT),
        )
        stepScroll!!.setOnKeyListener { _, keyCode, event ->
            when (keyCode) {
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER,
                -> {
                    if (event.action == KeyEvent.ACTION_DOWN) {
                        when (keyCode) {
                            KeyEvent.KEYCODE_DPAD_LEFT -> if (stepIndex > 0) gotoStep(stepIndex - 1, focusStep = true)
                            KeyEvent.KEYCODE_DPAD_RIGHT -> advanceStep(focusStep = true)
                            else -> if (event.repeatCount == 0) advanceStep(focusStep = true)
                        }
                    }
                    true
                }
                else -> false
            }
        }
        page.addView(stepScroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        // 计时器面板
        timerPanel = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
            setDesignPadding(0f, 2f, 0f, 2f)
        }
        val displayCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val display = textView("", 32f, color(R.color.on_surface), bold = true)
        val detail = textView("", 9.5f, color(R.color.on_surface_variant)).apply {
            // 允许 2 行：118 设计 dp 列宽下「建议 03:30–05:00 · 计时中」不再被截断（C4）
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            setLineSpacing(0f, 1.15f)
        }
        timerDisplay = display
        timerDetail = detail
        displayCol.addView(display, linearParams())
        displayCol.addView(detail, linearParams())
        timerPanel!!.addView(displayCol, LinearLayout.LayoutParams(dp(118f), ViewGroup.LayoutParams.WRAP_CONTENT))

        val timerRight = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        timerChipsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
        }
        timerRight.addView(timerChipsRow, linearParams())
        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        timerToggleBtn = Widgets.primaryPill(this, "开始计时", 11f)
        timerToggleBtn!!.id = View.generateViewId()
        timerToggleBtn!!.setOnClickListener { toggleActiveTimer() }
        timerResetBtn = Widgets.ghostPill(this, "重置", 10.5f)
        timerResetBtn!!.id = View.generateViewId()
        timerResetBtn!!.setOnClickListener { resetActiveTimer() }
        timerPlusBtn = Widgets.ghostPill(this, "+1 分钟", 10.5f)
        timerPlusBtn!!.id = View.generateViewId()
        timerPlusBtn!!.setOnClickListener { plusOneMinute() }
        controls.addView(timerToggleBtn, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(25f)))
        controls.addView(timerResetBtn, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(25f), left = 6f))
        controls.addView(timerPlusBtn, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(25f), left = 6f))
        timerRight.addView(controls, linearParams(top = 4f))
        timerPanel!!.addView(timerRight, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        page.addView(timerPanel, linearParams(top = 2f))

        noTimerHint = textView("本步没有可识别的计时 · 按 OK 或「下一步」继续", 10f, color(R.color.text_tertiary)).apply {
            visibility = View.GONE
        }
        page.addView(noTimerHint, linearParams(height = dp(12f), top = 2f))

        // 上一步 / 下一步按钮（带相邻步骤摘要；左右方向键在步骤区也能切步）
        val navRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
        }
        prevBtn = Widgets.ghostPill(this, "‹ 上一步", 11f)
        prevBtn!!.id = View.generateViewId()
        nextBtn = Widgets.primaryPill(this, "下一步 ›", 11f)
        nextBtn!!.id = View.generateViewId()
        listOf(prevBtn!!, nextBtn!!).forEach { btn ->
            btn.maxLines = 1
            btn.ellipsize = TextUtils.TruncateAt.END
            btn.maxWidth = dp(300f)
        }
        prevBtn!!.setOnClickListener {
            if (stepIndex > 0) {
                gotoStep(stepIndex - 1, focusStep = false)
                prevBtn?.requestFocus()
            }
        }
        nextBtn!!.setOnClickListener {
            if (stepIndex < steps.lastIndex) {
                gotoStep(stepIndex + 1, focusStep = false)
                nextBtn?.requestFocus()
            } else {
                finishSteps()
            }
        }
        navRow.addView(prevBtn, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(25f)))
        navRow.addView(nextBtn, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(25f), left = 8f))
        navRow.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        val sideHint = textView("计时结束只提示 · 不自动切步", 9.5f, color(R.color.text_tertiary))
        navRow.addView(sideHint, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT))
        page.addView(navRow, linearParams(top = 4f))

        contentHost.addView(page, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        renderStep(focusStep = initial)
    }

    private fun renderStep(focusStep: Boolean) {
        val step = steps.getOrNull(stepIndex) ?: return
        stepTag?.text = StepCopy.stepTag(step, steps.size)
        stepSectionTag?.let { view ->
            val title = StepCopy.sectionLine(step)
            view.text = title.orEmpty()
            view.visibility = if (title != null) View.VISIBLE else View.GONE
        }
        stepText?.let { view ->
            // 43 / 36 / 28 设计 sp 三档（45–120 字降一档，避免 5 行时把计时面板挤下去，C5）
            view.designTextSize(step.fontSizeDesignSp)
            view.text = buildHighlighted(step.text)
        }
        stepScroll?.scrollTo(0, 0)

        rebuildTimerPanel(step)
        wireStepFocus(step)

        prevBtn?.let { btn ->
            val enabled = stepIndex > 0
            btn.isEnabled = enabled
            btn.alpha = if (enabled) 1f else 0.35f
            btn.text = if (enabled) {
                "‹ 上一步 · ${CookingSteps.summary(steps[stepIndex - 1].text)}"
            } else {
                "‹ 上一步"
            }
        }
        nextBtn?.let { btn ->
            val hasNext = stepIndex < steps.lastIndex
            btn.text = if (hasNext) {
                "下一步 · ${CookingSteps.summary(steps[stepIndex + 1].text)} ›"
            } else {
                "完成做饭 ›"
            }
        }
        updateProgressRow()
        recipe?.let { store.updateProgress(it.uid, stepIndex, steps.size) }
        if (focusStep) {
            stepScroll?.post { stepScroll?.requestFocus() }
        }
    }

    /**
     * 焦点链路（C1）：步骤区 DOWN 落到主按钮「开始计时 / 暂停计时」（本步无计时器时落到上一步 / 下一步按钮）；
     * 计时主按钮 / 步骤切换按钮 UP 回到步骤区。
     */
    private fun wireStepFocus(step: CookStep) {
        val scroll = stepScroll ?: return
        val hasTimers = step.timers.any { it.seconds > 0 }
        scroll.nextFocusDownId = when {
            hasTimers -> timerToggleBtn?.id ?: 0
            stepIndex > 0 -> prevBtn?.id ?: 0
            else -> nextBtn?.id ?: 0
        }
        timerToggleBtn?.nextFocusUpId = scroll.id
        prevBtn?.nextFocusUpId = scroll.id
        nextBtn?.nextFocusUpId = scroll.id
    }

    private fun advanceStep(focusStep: Boolean) {
        if (stepIndex < steps.lastIndex) {
            gotoStep(stepIndex + 1, focusStep)
        } else {
            finishSteps()
        }
    }

    private fun gotoStep(index: Int, focusStep: Boolean) {
        if (index !in steps.indices) return
        stepIndex = index
        activeTimerIndex = 0
        renderStep(focusStep)
    }

    private fun buildHighlighted(text: String): CharSequence {
        // 文字一律暖白 #FFF3E6；关键词与 markdown 强调（*x* / **x**）靠加粗区分（不再用橙色文字）
        val white = color(R.color.on_surface)
        return StepSpans.build(
            text = text,
            keywordColor = white,
            emphasisColor = white,
            keywordBold = true,
        )
    }

    private fun updateProgressRow() {
        val row = progressRow
        row.removeAllViews()
        val total = steps.size
        if (total <= 0) return
        val gap = 2f
        val available = 360f
        val segWidth = ((available - gap * (total - 1)) / total).coerceIn(2.5f, 9f)
        // 进度条：已完成为暗暖灰、当前步为暖白、未做为深灰（橙色不再用于进度条，只留给焦点环）
        val doneColor = 0xFF5A4C40.toInt()
        val futureColor = 0xFF33261E.toInt()
        for (i in 0 until total) {
            val seg = View(this)
            val fill = when {
                i < stepIndex -> doneColor
                i == stepIndex -> color(R.color.on_surface)
                else -> futureColor
            }
            seg.background = Shapes.roundRect(fill, UiScale.dpf(1.5f).coerceAtLeast(2f))
            val w = if (i == stepIndex) segWidth + 5f else segWidth
            row.addView(
                seg,
                LinearLayout.LayoutParams(dp(w), dp(3f)).apply { marginEnd = dp(gap) },
            )
        }
        progressText.text = "步骤 ${stepIndex + 1} / $total"
    }

    // ---------------------------------------------------------------- 计时器

    private fun stepTimerEntries(step: CookStep): List<Pair<Int, StepTimer>> {
        val out = ArrayList<Pair<Int, StepTimer>>()
        step.timers.forEachIndexed { index, timer ->
            if (timer.seconds > 0) out += index to timer
        }
        return out
    }

    private fun activeTimerFor(stepIdx: Int, timerIdx: Int, spec: StepTimer): ActiveTimer =
        timers.getOrPut("$stepIdx:$timerIdx") { ActiveTimer(stepIdx, timerIdx, spec) }

    private fun currentActiveTimer(): ActiveTimer? {
        val step = steps.getOrNull(stepIndex) ?: return null
        val entries = stepTimerEntries(step)
        if (entries.isEmpty()) return null
        val (timerIdx, spec) = entries[activeTimerIndex.coerceIn(0, entries.lastIndex)]
        return activeTimerFor(stepIndex, timerIdx, spec)
    }

    private fun rebuildTimerPanel(step: CookStep) {
        val panel = timerPanel ?: return
        val chipsRow = timerChipsRow ?: return
        val entries = stepTimerEntries(step)
        val chipHadFocus = chipsRow.findFocus() != null
        chipsRow.removeAllViews()
        if (entries.isEmpty()) {
            panel.visibility = View.GONE
            noTimerHint?.visibility = View.VISIBLE
            return
        }
        panel.visibility = View.VISIBLE
        noTimerHint?.visibility = View.GONE
        if (activeTimerIndex > entries.lastIndex) activeTimerIndex = 0
        entries.forEachIndexed { i, (timerIdx, spec) ->
            val chip = Widgets.chip(this, CookingTimers.label(spec), 9.5f)
            chip.isSelected = i == activeTimerIndex
            chip.maxLines = 1
            chip.setOnClickListener {
                if (i != activeTimerIndex) {
                    activeTimerIndex = i
                    refreshTimerUi()
                } else {
                    toggleActiveTimer()
                }
                refreshTimerUi()
            }
            chip.tag = "timer:$i"
            chipsRow.addView(
                chip,
                linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, left = if (i == 0) 0f else 5f),
            )
            activeTimerFor(stepIndex, timerIdx, spec)
        }
        if (chipHadFocus) {
            (chipsRow.getChildAt(activeTimerIndex.coerceIn(0, entries.lastIndex)) as? View)?.let { chip ->
                chip.post { if (!chip.isFocused) chip.requestFocus() }
            }
        }
        refreshTimerUi()
    }

    private fun refreshTimerUi() {
        if (phase != Phase.STEPS) return
        val step = steps.getOrNull(stepIndex) ?: return
        val entries = stepTimerEntries(step)
        if (entries.isEmpty()) return
        val index = activeTimerIndex.coerceIn(0, entries.lastIndex)
        val (timerIdx, spec) = entries[index]
        val timer = activeTimerFor(stepIndex, timerIdx, spec)

        timerDisplay?.text = CookingTimers.format(timer.remaining)
        // 计时数字统一暖白（状态靠文案「计时中 / 到点」与按钮文字表达，不用橙/琥珀色文字）
        timerDisplay?.setTextColor(color(R.color.on_surface))
        timerDetail?.text = buildString {
            append(CookingTimers.detail(spec))
            when {
                timer.finished -> append(" · 到点")
                timer.running -> append(" · 计时中")
            }
        }
        timerToggleBtn?.text = when {
            timer.running -> "暂停计时"
            timer.finished -> "重新开始"
            else -> "开始计时"
        }
        val chipsRow = timerChipsRow
        if (chipsRow != null) {
            entries.forEachIndexed { i, (idx, specI) ->
                val chip = chipsRow.getChildAt(i) as? TextView ?: return@forEachIndexed
                chip.isSelected = i == index
                val t = activeTimerFor(stepIndex, idx, specI)
                chip.text = buildString {
                    append(CookingTimers.label(specI))
                    if (t.finished) {
                        append(" · 到点")
                    } else if (t.running) {
                        append(" · ").append(CookingTimers.format(t.remaining))
                    }
                }
            }
        }
        updateTimerStatus()
    }

    private fun updateTimerStatus() {
        if (!::timerStatusText.isInitialized) return
        val running = timers.values.filter { it.running }
        if (running.isEmpty()) {
            timerStatusText.visibility = View.GONE
            return
        }
        val soonest = running.minOf { it.remaining }
        timerStatusText.visibility = View.VISIBLE
        timerStatusText.text = "计时中 ${running.size} 个 · 最快 ${CookingTimers.format(soonest)}"
    }

    private fun toggleActiveTimer() {
        val timer = currentActiveTimer() ?: return
        if (timer.finished) {
            timer.finished = false
            timer.remaining = timer.totalSeconds
        }
        if (timer.running) {
            timer.running = false
        } else {
            if (timer.remaining <= 0) timer.remaining = timer.totalSeconds
            timer.endAtElapsed = SystemClock.elapsedRealtime() + timer.remaining * 1000L
            timer.running = true
            handler.removeCallbacks(ticker)
            handler.postDelayed(ticker, 250L)
        }
        refreshTimerUi()
    }

    private fun resetActiveTimer() {
        val timer = currentActiveTimer() ?: return
        timer.running = false
        timer.finished = false
        timer.remaining = timer.totalSeconds
        refreshTimerUi()
    }

    private fun plusOneMinute() {
        val timer = currentActiveTimer() ?: return
        timer.finished = false
        timer.totalSeconds += 60
        timer.remaining += 60
        if (timer.running) timer.endAtElapsed += 60_000L
        refreshTimerUi()
    }

    private fun tickTimers() {
        val now = SystemClock.elapsedRealtime()
        var changed = false
        for (timer in timers.values) {
            if (!timer.running) continue
            val remain = ((timer.endAtElapsed - now + 999L) / 1000L).toInt().coerceAtLeast(0)
            if (remain != timer.remaining) {
                timer.remaining = remain
                changed = true
            }
            if (timer.remaining <= 0) {
                timer.running = false
                timer.finished = true
                timer.remaining = 0
                onTimerFinished(timer)
                changed = true
            }
        }
        if (changed) {
            refreshTimerUi()
            updateTimerStatus()
        }
    }

    private fun onTimerFinished(timer: ActiveTimer) {
        val label = CookingTimers.label(timer.spec)
        toast("计时结束：$label")
        val banner = timerEndBanner ?: return
        banner.text = "计时结束 · $label（不会自动切换步骤，请手动按下一步）"
        banner.visibility = View.VISIBLE
        handler.postDelayed({
            if (banner === timerEndBanner) banner.visibility = View.GONE
        }, 8000L)
    }

    // ---------------------------------------------------------------- 完成页

    private fun finishSteps() {
        val r = recipe ?: return
        val elapsed = ((SystemClock.elapsedRealtime() - sessionStartElapsed) / 1000L).toInt().coerceAtLeast(0)
        store.clearProgress(r.uid)
        store.markViewed(r.uid)
        handler.removeCallbacks(ticker)
        phase = Phase.DONE
        updateHintBar()
        contentHost.removeAllViews()

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            clipChildren = false
        }
        val title = textView("开饭啦！", 26f, color(R.color.on_surface), bold = true)
        title.gravity = Gravity.CENTER
        page.addView(title, linearParams())
        val name = textView(r.name, 17f, color(R.color.on_surface), bold = true).apply { gravity = Gravity.CENTER }
        page.addView(name, linearParams(top = 4f))
        val stats = textView(
            "共 ${steps.size} 步 · 用时 ${RecipeMeta.formatDuration(elapsed)}",
            11.5f,
            color(R.color.on_surface_variant),
        ).apply { gravity = Gravity.CENTER }
        page.addView(stats, linearParams(top = 3f))

        val buttons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            clipChildren = false
        }
        val homeBtn = Widgets.primaryPill(this, "返回首页", 12f)
        homeBtn.setOnClickListener { goHome() }
        val againBtn = Widgets.ghostPill(this, "再做一个", 12f)
        againBtn.setOnClickListener {
            startActivity(
                Intent(this, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    .putExtra(MainActivity.EXTRA_SHUFFLE, true),
            )
            finish()
        }
        val favLabel = if (store.isFavorite(r.uid)) "已收藏" else "收藏这道菜"
        val favBtn = Widgets.ghostPill(this, favLabel, 12f)
        favBtn.setOnClickListener {
            val nowFavorite = store.toggleFavorite(r.uid)
            favBtn.text = if (nowFavorite) "已收藏" else "收藏这道菜"
            toast(if (nowFavorite) "已收藏：${r.name}" else "已取消收藏：${r.name}")
        }
        buttons.addView(homeBtn, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(28f)))
        buttons.addView(againBtn, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(28f), left = 10f))
        buttons.addView(favBtn, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(28f), left = 10f))
        page.addView(buttons, linearParams(top = 12f))

        contentHost.addView(page, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        homeBtn.post { homeBtn.requestFocus() }
    }

    private fun confirmExit() {
        if (phase == Phase.PREP) {
            finish()
            return
        }
        TvConfirmDialog(
            context = this,
            title = "退出做饭？",
            message = "进度已保存到首页「继续做饭」，随时可以接着做。",
            confirmText = "退出",
            cancelText = "继续做饭",
            onConfirm = { finish() },
        ).show()
    }

    private fun goHome() {
        startActivity(
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        )
        finish()
    }

    companion object {
        private const val HINT_RIGHT = "做饭模式 · 离线"
        private const val EXTRA_RECIPE_ID = "recipe_id"
        private const val EXTRA_RESUME = "resume"
        private const val KEY_STEP_INDEX = "cook_step_index"

        fun intent(context: Context, recipeId: String, resume: Boolean = false): Intent =
            Intent(context, CookActivity::class.java)
                .putExtra(EXTRA_RECIPE_ID, recipeId)
                .putExtra(EXTRA_RESUME, resume)
    }
}

/** 备料清单行：可聚焦 + OK 勾选（左侧方框切换）。 */
private class CheckRowView(context: Context, text: String) : FocusableRowView(context, cornerRadiusDesign = 6f, focusedScale = 1.0f) {

    private val box: View
    private val label: TextView
    var checked: Boolean = false
        set(value) {
            field = value
            updateBox()
        }

    init {
        orientation = android.widget.LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        isClickable = true
        setDesignPadding(6f, 0f, 6f, 0f)
        box = View(context)
        addView(box, android.widget.LinearLayout.LayoutParams(UiScale.dp(8f), UiScale.dp(8f)).apply {
            marginEnd = UiScale.dp(6f)
        })
        label = context.textView(text, 11.5f, context.color(R.color.on_surface))
        label.maxLines = 1
        label.ellipsize = TextUtils.TruncateAt.END
        addView(label, android.widget.LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        updateBox()
        setOnClickListener { checked = !checked }
    }

    private fun updateBox() {
        val radius = UiScale.dpf(2f)
        box.background = if (checked) {
            Shapes.roundRect(context.color(R.color.on_surface), radius)
        } else {
            Shapes.roundRect(0x00000000, radius, context.color(R.color.outline), UiScale.dp(1.2f).coerceAtLeast(2))
        }
        documentLabel()
    }

    private fun documentLabel() {
        label.setTextColor(context.color(if (checked) R.color.text_tertiary else R.color.on_surface))
        label.paintFlags = if (checked) label.paintFlags or android.graphics.Paint.STRIKE_THRU_TEXT_FLAG
        else label.paintFlags and android.graphics.Paint.STRIKE_THRU_TEXT_FLAG.inv()
    }
}
