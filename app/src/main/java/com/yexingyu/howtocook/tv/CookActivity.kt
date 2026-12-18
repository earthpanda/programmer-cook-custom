package com.yexingyu.howtocook.tv

import android.content.Context
import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.TextUtils
import android.view.Gravity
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
import com.yexingyu.howtocook.tv.logic.CookSpeech
import com.yexingyu.howtocook.tv.logic.CookSpeechState
import com.yexingyu.howtocook.tv.logic.CookStep
import com.yexingyu.howtocook.tv.logic.CookingSteps
import com.yexingyu.howtocook.tv.logic.CookingTimers
import com.yexingyu.howtocook.tv.logic.RecipeMeta
import com.yexingyu.howtocook.tv.logic.StepCopy
import com.yexingyu.howtocook.tv.logic.StepHighlighter
import com.yexingyu.howtocook.tv.ui.FocusableRowView
import com.yexingyu.howtocook.tv.ui.FocusableScrollView
import com.yexingyu.howtocook.tv.ui.HintBarView
import com.yexingyu.howtocook.tv.ui.Shapes
import com.yexingyu.howtocook.tv.ui.StepSpans
import com.yexingyu.howtocook.tv.ui.TvActivity
import com.yexingyu.howtocook.tv.ui.TvConfirmDialog
import com.yexingyu.howtocook.tv.ui.TvTimerRingView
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
 * 做饭模式（0.4.0 按 04-cook 样式）：备料页（原料清单勾选）→ 一屏一步 → 完成页。
 *
 * 步骤页结构：
 * - 顶栏：`退出做饭` 小按钮 + 菜名 / `分类 · 时长 · 难度 · 热量（估算）` + 右侧 `语音朗读 开/关`、`屏幕常亮`；
 * - 主体左侧：细进度条 + `第 N 步 / 共 T 步 · 阶段 S · 标题` + 大字步骤（78px 等效，超长降字号，只读不参与焦点）；
 * - 主体右侧：计时卡（[TvTimerRingView] 圆环 + `本步计时` + `中火 · 8 分钟` + 主按钮 + `长按 OK 手动计时`），
 *   多个计时器时卡片内下方列出可切换的计时 chip（并行计时全部保留，不因圆环删减）；
 * - 底部：`‹ 上一步` / `下一步 ›`（最后一步为 `完成做饭 ›`）；
 * - 计时结束只提示 +（朗读开时）语音播报「计时结束，请进行下一步」，**不自动跳步**。
 *
 * 语音朗读（[CookSpeech]）：
 * - 开关持久化在 [com.yexingyu.howtocook.tv.data.UserStore.speakEnabled]，默认关；
 * - 开启后进入一步 / 切步朗读当前步骤（[CookSpeech.speak] 内部走清洗）；
 * - 引擎不可用（无中文 TTS / 初始化失败）→ pill 显示「语音朗读 不可用」+ toast「本机未安装中文语音引擎」，
 *   自动关掉开关，静默降级不崩；
 * - 不新增权限、不接网络 TTS；onDestroy 调 [CookSpeech.shutdown]。
 *
 * 保留：屏幕常亮、退出确认（BACK 防误退）、进度持久化（恢复「继续做饭」）、备料页、完成页、
 * 长按 OK 手动计时、步骤由底部「上一步 / 下一步」切换。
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

    /** 一步里的一个计时器槽位（来自数据：timerIndex ≥ 0；长按 OK 手动创建：-1）。 */
    private data class TimerEntry(val timerIndex: Int, val spec: StepTimer)

    // ---- 外壳 ----
    private lateinit var root: FrameLayout
    private lateinit var loadingView: TextView
    private lateinit var contentHost: FrameLayout
    private lateinit var crumbTitle: TextView
    private lateinit var crumbSub: TextView
    private lateinit var exitBtn: TextView
    private lateinit var speakPill: TextView
    private lateinit var keepOnPill: TextView
    private lateinit var timerStatusText: TextView
    private lateinit var hintBar: HintBarView

    // ---- 状态 ----
    private var recipe: Recipe? = null
    private var palettes: PlaceholderPaletteMap? = null
    private var steps: List<CookStep> = emptyList()
    private var phase: Phase = Phase.PREP
    private var stepIndex = 0
    private var activeTimerIndex = 0
    private var sessionStartElapsed = 0L
    private val timers = LinkedHashMap<String, ActiveTimer>()

    /** 长按 OK 在无识别计时步骤上创建的手动计时（key = 步骤下标）。 */
    private val manualTimers = LinkedHashMap<Int, ActiveTimer>()

    // ---- 步骤页控件 ----
    private var progressFill: View? = null
    private var progressRest: View? = null
    private var stepTag: TextView? = null
    private var timerEndBanner: TextView? = null
    private var stepScroll: FocusableScrollView? = null
    private var stepText: TextView? = null
    private var noTimerHint: TextView? = null
    private var timerColumn: LinearLayout? = null
    private var timerCard: LinearLayout? = null
    private var timerRing: TvTimerRingView? = null
    private var timerSubText: TextView? = null
    private var timerChipsRow: LinearLayout? = null
    private var timerToggleBtn: TextView? = null
    private var timerResetBtn: TextView? = null
    private var timerPlusBtn: TextView? = null
    private var prevBtn: TextView? = null
    private var nextBtn: TextView? = null

    // ---- 语音朗读 ----
    private var speech: CookSpeech? = null
    private var speakOn: Boolean = false
    private var speechUnavailable: Boolean = false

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
        loadingView = textView(getString(R.string.main_status_loading), 14f, color(R.color.on_surface_variant)).apply {
            gravity = Gravity.CENTER
        }
        root.addView(loadingView, frameParams(Gravity.CENTER))

        speakOn = store.speakEnabled()
        if (speakOn) ensureSpeech()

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

    override fun onPause() {
        // 离开做饭页：停止播报（不改变朗读开关）
        speech?.stop()
        super.onPause()
    }

    override fun onDestroy() {
        handler.removeCallbacks(ticker)
        handler.removeCallbacksAndMessages(null)
        speech?.shutdown()
        speech = null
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

    // ---------------------------------------------------------------- 外壳（顶栏 + 内容区 + 提示条）

    private fun buildShell() {
        root.removeAllViews()
        val main = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setDesignPadding(TvActivity.SAFE_SIDE_DP, TvActivity.SAFE_TOP_DP, TvActivity.SAFE_SIDE_DP, 0f)
            clipChildren = false
        }
        root.addView(main, frameParams(height = ViewGroup.LayoutParams.MATCH_PARENT, bottom = TvActivity.CONTENT_BOTTOM_MARGIN_DP))

        // 顶栏：退出做饭 + 菜名/元信息 + 语音朗读 pill + 屏幕常亮 pill
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
        }
        exitBtn = Widgets.ghostPill(this, "退出做饭", 11f)
        exitBtn.id = View.generateViewId()
        exitBtn.setDesignPadding(11f, 3.5f, 11f, 3.5f)
        exitBtn.setOnClickListener { handleExit() }
        top.addView(exitBtn, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(24f)))

        val crumb = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        crumbTitle = textView("", 16f, color(R.color.on_surface), bold = true)
        crumbSub = textView("", 10.5f, color(R.color.on_surface_variant))
        crumbTitle.maxLines = 1
        crumbTitle.ellipsize = TextUtils.TruncateAt.END
        crumbSub.maxLines = 1
        crumbSub.ellipsize = TextUtils.TruncateAt.END
        crumb.addView(crumbTitle, linearParams())
        crumb.addView(crumbSub, linearParams(top = 1f))
        top.addView(crumb, linearParams(width = 0, left = 11f).apply { weight = 1f })

        timerStatusText = textView("", 9.5f, color(R.color.on_surface_variant), bold = true)
        timerStatusText.maxLines = 1
        timerStatusText.visibility = View.GONE
        top.addView(timerStatusText, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, right = 8f))

        speakPill = Widgets.chip(this, SPEAK_OFF_LABEL, 10f).apply {
            id = View.generateViewId()
            setDesignPadding(11f, 4f, 11f, 4f)
            setOnClickListener { toggleSpeak() }
        }
        top.addView(speakPill, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, right = 6f))

        keepOnPill = Widgets.statusPill(this, "屏幕常亮", active = false, designSp = 10f)
        keepOnPill.setDesignPadding(11f, 4f, 11f, 4f)
        top.addView(keepOnPill, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT))

        main.addView(top, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(34f)))

        // 内容区
        contentHost = FrameLayout(this).apply { clipChildren = false }
        main.addView(contentHost, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        hintBar = addHintBar(root, emptyList(), rightText = HINT_RIGHT)
        refreshSpeakPill()
    }

    private fun updateHeader() {
        val r = recipe ?: return
        crumbTitle.text = r.name
        crumbSub.text = buildString {
            if (r.categoryName.isNotBlank()) append(r.categoryName).append(" · ")
            // 估算标注：时长缺失写「时长未知」；卡路里带「约 …（估算）」
            append(RecipeMeta.durationText(r.estimatedMinutes))
            append(" · 难度 ").append(RecipeMeta.stars(r.difficulty))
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
                "方向键" to "移动焦点",
                "OK" to "下一步 / 计时（长按手动计时）",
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

    private fun handleExit() {
        when (phase) {
            Phase.PREP -> finish()
            Phase.STEPS -> confirmExit()
            Phase.DONE -> goHome()
        }
    }

    // ---------------------------------------------------------------- 语音朗读（TTS）

    private fun ensureSpeech(): CookSpeech {
        speech?.let { return it }
        val created = CookSpeech(applicationContext) { state ->
            handler.post { if (!isFinishing && !isDestroyed) onSpeechStateChanged(state) }
        }
        speech = created
        return created
    }

    private fun onSpeechStateChanged(state: CookSpeechState) {
        when (state) {
            CookSpeechState.UNAVAILABLE -> {
                speechUnavailable = true
                if (speakOn) {
                    speakOn = false
                    store.setSpeakEnabled(false)
                    toast(SPEECH_UNAVAILABLE_TOAST)
                }
                refreshSpeakPill()
            }
            CookSpeechState.READY -> {
                speechUnavailable = false
                refreshSpeakPill()
            }
            else -> refreshSpeakPill()
        }
    }

    private fun refreshSpeakPill() {
        val pill = if (::speakPill.isInitialized) speakPill else return
        val label = when {
            speechUnavailable -> SPEAK_UNAVAILABLE_LABEL
            speakOn -> SPEAK_ON_LABEL
            else -> SPEAK_OFF_LABEL
        }
        if (pill.text.toString() != label) pill.text = label
        pill.isSelected = speakOn && !speechUnavailable
        pill.alpha = if (speechUnavailable) 0.55f else 1f
    }

    private fun toggleSpeak() {
        if (speechUnavailable) {
            toast(SPEECH_UNAVAILABLE_TOAST)
            return
        }
        speakOn = !speakOn
        store.setSpeakEnabled(speakOn)
        refreshSpeakPill()
        if (speakOn) {
            ensureSpeech()
            speakCurrentStep()
        } else {
            speech?.stop()
        }
    }

    /** 朗读当前步骤（[CookSpeech.speak] 内部先走 sanitize 清洗；空文本不播）。 */
    private fun speakCurrentStep() {
        if (!speakOn || phase != Phase.STEPS) return
        val step = steps.getOrNull(stepIndex) ?: return
        ensureSpeech().speak(step.text)
    }

    // ---------------------------------------------------------------- 备料页

    private fun showPrepPage() {
        phase = Phase.PREP
        updateHeader()
        updateHintBar()
        updateTimerStatus()
        contentHost.removeAllViews()

        val r = recipe ?: return
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
            setDesignPadding(0f, 4f, 0f, 0f)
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
            group.items.forEach { item -> items += PrepItem(section, StepHighlighter.stripMarkdown(item)) }
        }
        recipe.tools.forEach { tool -> items += PrepItem("工具", StepHighlighter.stripMarkdown(tool)) }
        recipe.calculation.rawLines.filter { it.isNotBlank() }.forEach { line ->
            items += PrepItem("用量（每份）", StepHighlighter.stripMarkdown(line))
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
        contentHost.removeAllViews()

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
        }

        // 主体：左大字步骤 + 右计时卡（按 04-cook 样式：78px 大字 / 181 设计 dp 宽计时卡）
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
        }

        val leftCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
            setDesignPadding(0f, 0f, 0f, 20f)
        }
        leftCol.addView(View(this), LinearLayout.LayoutParams(1, 0, 1f))

        // 细进度条：已走 = 暖白 #E9D7C4，未走 = 浅暖灰 track；整条 215 设计 dp 宽、3 高
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            clipChildren = true
            background = Shapes.roundRect(color(R.color.progress_track), UiScale.dpf(1.5f).coerceAtLeast(1f))
        }
        val fill = View(this).apply {
            background = Shapes.roundRect(color(R.color.progress_fill), UiScale.dpf(1.5f).coerceAtLeast(1f))
        }
        val rest = View(this)
        progressFill = fill
        progressRest = rest
        bar.addView(fill, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT).apply { weight = 1f })
        bar.addView(rest, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT).apply { weight = 1f })
        leftCol.addView(bar, LinearLayout.LayoutParams(dp(215f), dp(3f)))

        // 步骤编号行：暖橙小横线 + `第 N 步 / 共 T 步 · 阶段 S · 标题`（单阶段无阶段号后缀）
        val tagRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val dash = View(this).apply {
            background = Shapes.roundRect(color(R.color.ring), UiScale.dpf(1f).coerceAtLeast(1f))
            alpha = 0.8f
        }
        tagRow.addView(dash, LinearLayout.LayoutParams(dp(23f), dp(2f)).apply { marginEnd = dp(7f) })
        stepTag = textView("", 12.5f, color(R.color.on_surface_variant)).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setLetterSpacing(0.02f)
        }
        tagRow.addView(stepTag, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        leftCol.addView(tagRow, linearParams(width = ViewGroup.LayoutParams.MATCH_PARENT, top = 10f, bottom = 11f))

        // 步骤大字（清洗后文本；超长降字号兜底）——只作阅读内容，不参与焦点
        // 焦点只在可操作控件上流转（默认落在「开始计时」/「下一步」），避免文字区出现选中框。
        stepScroll = FocusableScrollView(this).apply {
            isFillViewport = false
            clipToPadding = false
            setDesignPadding(0f, 0f, 6f, 0f)
            scrollKeysEnabled = false
            id = View.generateViewId()
            isFocusable = false
            isFocusableInTouchMode = false
        }
        stepText = textView("", STEP_FONT_LARGE_SP, color(R.color.on_surface), bold = true).apply {
            setLineSpacing(0f, 1.3f)
            maxWidth = dp(618f)
        }
        val stepContent = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
        }
        stepContent.addView(stepText, linearParams())
        stepScroll!!.addView(
            stepContent,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT),
        )
        leftCol.addView(stepScroll, linearParams(width = ViewGroup.LayoutParams.MATCH_PARENT, height = ViewGroup.LayoutParams.WRAP_CONTENT))

        noTimerHint = textView(NO_TIMER_HINT, 9.5f, color(R.color.text_tertiary)).apply {
            visibility = View.GONE
        }
        leftCol.addView(noTimerHint, linearParams(width = ViewGroup.LayoutParams.MATCH_PARENT, top = 8f))

        leftCol.addView(View(this), LinearLayout.LayoutParams(1, 0, 1f))
        body.addView(leftCol, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply { marginEnd = dp(20f) })

        // 右侧计时卡（仅当本步有识别计时器时显示）
        timerColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
        }
        timerCard = buildTimerCard()
        timerColumn!!.addView(timerCard, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        body.addView(timerColumn, LinearLayout.LayoutParams(dp(181f), ViewGroup.LayoutParams.WRAP_CONTENT))

        page.addView(body, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        // 底部导航：‹ 上一步 / 下一步 ›
        val navRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
        }
        prevBtn = Widgets.ghostPill(this, "‹ 上一步", 12f)
        prevBtn!!.id = View.generateViewId()
        nextBtn = Widgets.primaryPill(this, "下一步 ›", 12f)
        nextBtn!!.id = View.generateViewId()
        listOf(prevBtn!!, nextBtn!!).forEach { btn ->
            btn.maxLines = 1
            btn.ellipsize = TextUtils.TruncateAt.END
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
        // 文字区不再拿焦点后，长按 OK 手动计时挂在「下一步 / 完成」上：
        // 有计时本步 = 当前计时 +1 分钟；无计时本步 = 新建并开始 1 分钟手动计时。
        nextBtn!!.setOnLongClickListener {
            manualTimer()
            true
        }
        navRow.addView(prevBtn, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(27f)))
        navRow.addView(nextBtn, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(27f), left = 7f))
        navRow.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        val sideHint = textView("计时结束只提示 · 不自动切步", 9.5f, color(R.color.text_tertiary))
        navRow.addView(sideHint, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT))
        page.addView(navRow, linearParams(top = 6f, bottom = 4f))

        contentHost.addView(page, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        // 计时结束提示条（浮层，不挤动布局；8 秒后自动隐藏）
        timerEndBanner = textView("", 10f, color(R.color.on_surface), bold = true).apply {
            visibility = View.GONE
            setDesignPadding(9f, 4f, 9f, 4f)
            background = Shapes.roundRect(
                color(R.color.surface),
                UiScale.dpf(999f),
                color(R.color.outline),
                dp(1f).coerceAtLeast(1),
            )
        }
        contentHost.addView(
            timerEndBanner,
            frameParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL, top = 2f),
        )

        renderStep(focusStep = initial)
    }

    /** 右侧计时卡：`本步计时` + 圆环 + `中火 · 8 分钟` + 主按钮 + `长按 OK 手动计时` + 多计时切换 / 重置 / +1 分钟。 */
    private fun buildTimerCard(): LinearLayout {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            clipChildren = false
            setDesignPadding(12f, 12f, 12f, 11f)
            background = Shapes.gradient(
                intArrayOf(0xFF211812.toInt(), 0xFF1A1310.toInt()),
                GradientDrawable.Orientation.TOP_BOTTOM,
                UiScale.dpf(14f),
                color(R.color.card_line),
                dp(0.6f).coerceAtLeast(1),
            )
        }

        val label = textView("本步计时", 10.5f, color(R.color.on_surface_variant)).apply {
            gravity = Gravity.CENTER
            setLetterSpacing(0.04f)
        }
        card.addView(label, linearParams(width = ViewGroup.LayoutParams.MATCH_PARENT))

        timerRing = TvTimerRingView(this).apply { id = View.generateViewId() }
        card.addView(timerRing, linearParams(width = dp(TvTimerRingView.DESIGN_SIZE_DP), height = dp(TvTimerRingView.DESIGN_SIZE_DP), top = 5f, bottom = 3f))

        timerSubText = textView("", 10.5f, color(R.color.on_surface_variant)).apply {
            gravity = Gravity.CENTER
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        card.addView(timerSubText, linearParams(width = ViewGroup.LayoutParams.MATCH_PARENT))

        timerToggleBtn = Widgets.primaryPill(this, TIMER_START_LABEL, 13f).apply {
            id = View.generateViewId()
            setDesignPadding(8f, 4f, 8f, 4f)
            setOnClickListener { toggleActiveTimer() }
            setOnLongClickListener {
                manualTimer()
                true
            }
        }
        card.addView(timerToggleBtn, linearParams(width = ViewGroup.LayoutParams.MATCH_PARENT, height = dp(28f), top = 5f))

        val tiny = textView("长按 OK 手动计时", 9.5f, color(R.color.text_tertiary)).apply {
            gravity = Gravity.CENTER
        }
        card.addView(tiny, linearParams(width = ViewGroup.LayoutParams.MATCH_PARENT, top = 3f))

        // 多个计时器：主环显示当前选中，下方列出可切换的芯片（并行计时全部保留）
        timerChipsRow = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
            visibility = View.GONE
        }
        card.addView(timerChipsRow, linearParams(width = ViewGroup.LayoutParams.MATCH_PARENT, top = 5f))

        // 重置 / +1 分钟（保留既有能力，做成低调小按钮，不做橙底）
        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            clipChildren = false
        }
        timerResetBtn = Widgets.ghostPill(this, "重置", 9.5f).apply {
            id = View.generateViewId()
            setDesignPadding(8f, 4f, 8f, 4f)
            setOnClickListener { resetActiveTimer() }
        }
        timerPlusBtn = Widgets.ghostPill(this, "+1 分钟", 9.5f).apply {
            id = View.generateViewId()
            setDesignPadding(8f, 4f, 8f, 4f)
            setOnClickListener { plusOneMinute() }
        }
        actions.addView(timerResetBtn, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(21f)))
        actions.addView(timerPlusBtn, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(21f), left = 5f))
        card.addView(actions, linearParams(top = 5f))

        return card
    }

    private fun renderStep(focusStep: Boolean) {
        val step = steps.getOrNull(stepIndex) ?: return
        stepTag?.text = progressCaption(step, steps.size)
        stepText?.let { view ->
            // 78px 等效大字（39 设计 sp）；中等步骤 32、超长步骤 25
            view.designTextSize(stepFontDesignSp(step))
            view.text = buildHighlighted(step.text)
        }
        stepScroll?.scrollTo(0, 0)

        rebuildTimerPanel(step)
        wireStepFocus(step)
        updateProgressBar()

        prevBtn?.let { btn ->
            val enabled = stepIndex > 0
            btn.isEnabled = enabled
            btn.alpha = if (enabled) 1f else 0.35f
        }
        nextBtn?.let { btn ->
            btn.text = if (stepIndex < steps.lastIndex) "下一步 ›" else "完成做饭 ›"
        }
        recipe?.let { store.updateProgress(it.uid, stepIndex, steps.size) }
        if (focusStep) {
            // 步骤文字只阅读，不拿焦点；进入一步时焦点直接落在主操作上：
            // 有计时 → 「开始计时」；无计时 → 「下一步」（最后一步为「完成做饭」）。
            val target = if (stepTimerEntries(stepIndex, step).isNotEmpty()) timerToggleBtn else nextBtn
            target?.post { if (!target.hasFocus()) target.requestFocus() }
        }
        speakCurrentStep()
    }

    /** 进度行文案：`第 N 步 / 共 T 步 · 阶段 S · 标题`（单阶段不写「阶段 1」，无标题不追加）。 */
    private fun progressCaption(step: CookStep, total: Int): String = buildString {
        append("第 ").append(step.number).append(" 步 / 共 ").append(total).append(" 步")
        step.sectionNumber?.let { append("  ·  阶段 ").append(it) }
        StepCopy.sectionLine(step)?.let { append(" · ").append(it) }
    }

    /** 步骤大字三档：≤44 字 39；45–120 字 32；>120 字 25。 */
    private fun stepFontDesignSp(step: CookStep): Float = when {
        step.chars > CookStep.LONG_STEP_CHARS -> STEP_FONT_SMALL_SP
        step.chars > CookStep.MEDIUM_STEP_CHARS -> STEP_FONT_MEDIUM_SP
        else -> STEP_FONT_LARGE_SP
    }

    /**
     * 焦点只在操作控件之间流转，步骤文字不参与：
     * - 有计时本步：主焦点「开始计时」，顶栏 DOWN 直达它；UP 回顶栏「语音朗读」；
     * - 无计时的本步：主焦点「下一步」，顶栏 DOWN 直达它；UP 回顶栏。
     */
    private fun wireStepFocus(step: CookStep) {
        val hasTimers = stepTimerEntries(stepIndex, step).isNotEmpty()
        val primary = if (hasTimers) timerToggleBtn else nextBtn
        val primaryId = primary?.id ?: 0
        speakPill.nextFocusDownId = primaryId
        exitBtn.nextFocusDownId = primaryId
        if (hasTimers) {
            timerToggleBtn?.nextFocusUpId = speakPill.id
            prevBtn?.nextFocusUpId = timerToggleBtn?.id ?: speakPill.id
            nextBtn?.nextFocusUpId = timerToggleBtn?.id ?: speakPill.id
        } else {
            prevBtn?.nextFocusUpId = speakPill.id
            nextBtn?.nextFocusUpId = speakPill.id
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

    private fun updateProgressBar() {
        val total = steps.size
        if (total <= 0) return
        val fraction = ((stepIndex + 1).toFloat() / total.toFloat()).coerceIn(0f, 1f)
        val fillLp = progressFill?.layoutParams as? LinearLayout.LayoutParams
        if (fillLp != null) {
            fillLp.weight = fraction.coerceAtLeast(0.0001f)
            progressFill?.layoutParams = fillLp
        }
        val restLp = progressRest?.layoutParams as? LinearLayout.LayoutParams
        if (restLp != null) {
            restLp.weight = (1f - fraction).coerceAtLeast(0f)
            progressRest?.layoutParams = restLp
        }
    }

    // ---------------------------------------------------------------- 计时器

    private fun stepTimerEntries(stepIdx: Int, step: CookStep): List<TimerEntry> {
        val out = ArrayList<TimerEntry>()
        step.timers.forEachIndexed { index, timer ->
            if (timer.seconds > 0) out += TimerEntry(index, timer)
        }
        manualTimers[stepIdx]?.let { out += TimerEntry(MANUAL_TIMER_INDEX, it.spec) }
        return out
    }

    private fun activeTimerFor(stepIdx: Int, timerIdx: Int, spec: StepTimer): ActiveTimer =
        timers.getOrPut("$stepIdx:$timerIdx") { ActiveTimer(stepIdx, timerIdx, spec) }

    private fun currentActiveTimer(): ActiveTimer? {
        val step = steps.getOrNull(stepIndex) ?: return null
        val entries = stepTimerEntries(stepIndex, step)
        if (entries.isEmpty()) return null
        val entry = entries[activeTimerIndex.coerceIn(0, entries.lastIndex)]
        return activeTimerFor(stepIndex, entry.timerIndex, entry.spec)
    }

    /** 计时标签：数据计时器走 `CookingTimers.label`（`中火 · 8 分钟`）；手动计时显示 `手动 · N 分钟`。 */
    private fun timerLabelOf(entry: TimerEntry, timer: ActiveTimer?): String {
        if (entry.timerIndex == MANUAL_TIMER_INDEX) {
            val secs = (timer?.totalSeconds ?: entry.spec.seconds).coerceAtLeast(0)
            val text = if (secs > 0 && secs % 60 == 0) "${secs / 60} 分钟" else CookingTimers.format(secs)
            return "手动 · $text"
        }
        return CookingTimers.label(entry.spec)
    }

    private fun rebuildTimerPanel(step: CookStep) {
        val column = timerColumn ?: return
        val chips = timerChipsRow ?: return
        val entries = stepTimerEntries(stepIndex, step)
        val chipHadFocus = chips.findFocus() != null
        chips.removeAllViews()
        if (entries.isEmpty()) {
            chips.visibility = View.GONE
            column.visibility = View.GONE
            noTimerHint?.visibility = View.VISIBLE
            updateTimerStatus()
            return
        }
        column.visibility = View.VISIBLE
        noTimerHint?.visibility = View.GONE
        if (activeTimerIndex > entries.lastIndex) activeTimerIndex = 0
        val multiple = entries.size > 1
        chips.visibility = if (multiple) View.VISIBLE else View.GONE
        if (multiple) {
            entries.forEachIndexed { i, entry ->
                val timer = activeTimerFor(stepIndex, entry.timerIndex, entry.spec)
                val chip = Widgets.chip(this, timerLabelOf(entry, timer), 9.5f)
                chip.isSelected = i == activeTimerIndex
                chip.maxLines = 1
                chip.ellipsize = TextUtils.TruncateAt.END
                chip.setOnClickListener {
                    if (i != activeTimerIndex) {
                        activeTimerIndex = i
                        refreshTimerUi()
                    } else {
                        toggleActiveTimer()
                    }
                }
                chip.tag = "timer:$i"
                chips.addView(
                    chip,
                    linearParams(width = ViewGroup.LayoutParams.MATCH_PARENT, top = if (i == 0) 0f else 4f),
                )
            }
        }
        if (chipHadFocus) {
            chips.getChildAt(activeTimerIndex.coerceIn(0, entries.lastIndex))?.let { chip ->
                chip.post { if (!chip.isFocused) chip.requestFocus() }
            }
        }
        refreshTimerUi()
    }

    private fun refreshTimerUi() {
        if (phase != Phase.STEPS) return
        val step = steps.getOrNull(stepIndex) ?: return
        val entries = stepTimerEntries(stepIndex, step)
        if (entries.isEmpty()) return
        val index = activeTimerIndex.coerceIn(0, entries.lastIndex)
        val entry = entries[index]
        val timer = activeTimerFor(stepIndex, entry.timerIndex, entry.spec)

        timerRing?.setTime(timer.remaining, timer.totalSeconds.coerceAtLeast(1))
        val sub = buildString {
            append(timerLabelOf(entry, timer))
            if (timer.finished) append(" · 到点")
        }
        timerSubText?.let { if (it.text.toString() != sub) it.text = sub }
        val toggleLabel = when {
            timer.running -> "暂停"
            timer.finished -> "重新开始"
            timer.remaining < timer.totalSeconds -> "继续"
            else -> TIMER_START_LABEL
        }
        timerToggleBtn?.let { if (it.text.toString() != toggleLabel) it.text = toggleLabel }

        val chips = timerChipsRow
        if (chips != null && entries.size > 1) {
            entries.forEachIndexed { i, e ->
                val chip = chips.getChildAt(i) as? TextView ?: return@forEachIndexed
                chip.isSelected = i == index
                val t = activeTimerFor(stepIndex, e.timerIndex, e.spec)
                val label = buildString {
                    append(timerLabelOf(e, t))
                    if (t.finished) append(" · 到点")
                }
                if (chip.text.toString() != label) chip.text = label
            }
        }
        updateTimerStatus()
    }

    private fun updateTimerStatus() {
        if (!::timerStatusText.isInitialized) return
        val running = timers.values.filter { it.running }
        if (running.isEmpty()) {
            if (timerStatusText.visibility != View.GONE) timerStatusText.visibility = View.GONE
            return
        }
        val soonest = running.minOf { it.remaining }
        timerStatusText.visibility = View.VISIBLE
        val text = "计时中 ${running.size} 个 · 最快 ${CookingTimers.format(soonest)}"
        if (timerStatusText.text.toString() != text) timerStatusText.text = text
    }

    private fun startTimer(timer: ActiveTimer) {
        if (timer.remaining <= 0) timer.remaining = timer.totalSeconds
        timer.finished = false
        timer.endAtElapsed = SystemClock.elapsedRealtime() + timer.remaining * 1000L
        timer.running = true
        handler.removeCallbacks(ticker)
        handler.postDelayed(ticker, 250L)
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
            startTimer(timer)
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

    /**
     * 长按 OK 手动计时：
     * - 本步已有计时 → 当前计时 +1 分钟（未运行则同时开始）；
     * - 本步没有可识别计时 → 新建 1 分钟手动计时并开始（计时卡随之出现）。
     */
    private fun manualTimer() {
        if (phase != Phase.STEPS) return
        val step = steps.getOrNull(stepIndex) ?: return
        val entries = stepTimerEntries(stepIndex, step)
        if (entries.isEmpty()) {
            val manual = ActiveTimer(stepIndex, MANUAL_TIMER_INDEX, StepTimer(raw = "1 分钟", seconds = 60))
            manualTimers[stepIndex] = manual
            timers["$stepIndex:$MANUAL_TIMER_INDEX"] = manual
            activeTimerIndex = 0
            startTimer(manual)
            rebuildTimerPanel(step)
            wireStepFocus(step)
            toast("已开始手动计时：1 分钟")
            return
        }
        val timer = currentActiveTimer() ?: return
        timer.finished = false
        timer.totalSeconds += 60
        timer.remaining += 60
        if (timer.running) {
            timer.endAtElapsed += 60_000L
        } else {
            startTimer(timer)
        }
        refreshTimerUi()
        toast("手动计时 +1 分钟")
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

    /** 计时结束：只提示 +（朗读开时）播报，**不自动跳步**。 */
    private fun onTimerFinished(timer: ActiveTimer) {
        val label = if (timer.timerIndex == MANUAL_TIMER_INDEX) "手动计时" else CookingTimers.label(timer.spec)
        toast("计时结束：$label")
        val banner = timerEndBanner
        if (banner != null) {
            banner.text = "计时结束 · $label（不会自动切换步骤，请手动按下一步）"
            banner.visibility = View.VISIBLE
            handler.postDelayed({
                if (timerEndBanner === banner) banner.visibility = View.GONE
            }, 8000L)
        }
        if (speakOn) ensureSpeech().speak(TIMER_FINISH_SPEECH)
    }

    // ---------------------------------------------------------------- 完成页

    private fun finishSteps() {
        val r = recipe ?: return
        val elapsed = ((SystemClock.elapsedRealtime() - sessionStartElapsed) / 1000L).toInt().coerceAtLeast(0)
        store.clearProgress(r.uid)
        store.markViewed(r.uid)
        handler.removeCallbacks(ticker)
        // 完成页不再跑计时：全部计时停止（保留在 tabs 里供回看，不再 tick）
        timers.values.forEach { it.running = false }
        speech?.stop()
        phase = Phase.DONE
        updateHintBar()
        updateTimerStatus()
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
            onConfirm = {
                speech?.stop()
                finish()
            },
        ).show()
    }

    private fun goHome() {
        speech?.stop()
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

        /** 长按 OK 手动计时的手动计时槽位下标（数据计时器为 0..n）。 */
        private const val MANUAL_TIMER_INDEX = -1

        private const val STEP_FONT_LARGE_SP = 39f
        private const val STEP_FONT_MEDIUM_SP = 32f
        private const val STEP_FONT_SMALL_SP = 25f

        private const val NO_TIMER_HINT = "本步没有可识别的计时 · 按 OK 或「下一步」继续 · 长按 OK 手动计时"
        private const val TIMER_START_LABEL = "▶ 开始计时"
        private const val TIMER_FINISH_SPEECH = "计时结束，请进行下一步"

        private const val SPEAK_ON_LABEL = "◉ 语音朗读 开"
        private const val SPEAK_OFF_LABEL = "○ 语音朗读 关"
        private const val SPEAK_UNAVAILABLE_LABEL = "○ 语音朗读 不可用"
        private const val SPEECH_UNAVAILABLE_TOAST = "本机未安装中文语音引擎"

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
