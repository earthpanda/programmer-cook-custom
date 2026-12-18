package com.yexingyu.howtocook.tv.logic

import com.yexingyu.howtocook.tv.data.Recipe
import com.yexingyu.howtocook.tv.data.StepItem
import com.yexingyu.howtocook.tv.data.StepTimer
import kotlin.math.max

/** 做饭模式的一步：连续编号（1 基）+ 阶段标题（### 分段）+ 原文 + 计时器。 */
data class CookStep(
    val number: Int,
    val sectionTitle: String?,
    /** 是否是该分段的第一个步骤（用来画阶段小标题）。 */
    val sectionStart: Boolean,
    val text: String,
    val timers: List<StepTimer>,
    val chars: Int,
    /** 阶段号（1 基）：仅当菜谱分多个阶段且本步有阶段标题时非空（单阶段不写「阶段 1」，无阶段为 null）。 */
    val sectionNumber: Int? = null,
    /** 本阶段步骤总数。 */
    val sectionTotal: Int = 0,
    /** 本阶段内序号（1 基）。 */
    val sectionPosition: Int = 0,
) {
    /** >120 字的长步骤需要降字号并允许滚动（最长 198 字）。 */
    val isLong: Boolean get() = chars > LONG_STEP_CHARS

    /**
     * 做饭模式步骤大字字号（设计 sp）：
     * ≤44 字 43sp；45–120 字 36sp（避免 4–5 行把计时面板挤到下半屏）；>120 字 28sp（可滚动兜底）。
     */
    val fontSizeDesignSp: Float
        get() = when {
            chars > LONG_STEP_CHARS -> FONT_SMALL_SP
            chars > MEDIUM_STEP_CHARS -> FONT_MEDIUM_SP
            else -> FONT_LARGE_SP
        }

    companion object {
        const val LONG_STEP_CHARS = 120
        const val MEDIUM_STEP_CHARS = 44
        const val FONT_LARGE_SP = 43f
        const val FONT_MEDIUM_SP = 36f
        const val FONT_SMALL_SP = 28f
    }
}

object CookingSteps {
    /**
     * 把 `steps.sections` / `steps.flat` 展平成连续编号的步骤列表，保留每个分段的 `###` 阶段标题。
     * 数据里 `flat` 已经连续编号；这里以 `flat` 为主口径，缺失时从 `sections` 兜底重建。
     */
    fun build(recipe: Recipe): List<CookStep> {
        val flat = recipe.steps.flat
        val rawSteps: List<StepItem> = if (flat.isNotEmpty()) {
            flat
        } else {
            recipe.steps.sections.flatMap { section ->
                section.steps.map { step ->
                    if (step.sectionTitle.isNullOrBlank()) step.copy(sectionTitle = section.title) else step
                }
            }
        }
        // 阶段口径（WP4.2）：阶段号 = sectionIndex + 1，仅多阶段且有标题时展示；阶段内进度按 sectionIndex 分组统计
        val sectionCount = recipe.steps.sections.size.takeIf { it > 0 }
            ?: rawSteps.map { it.sectionIndex }.distinct().size
        val multiSection = sectionCount > 1
        val perSectionTotal = rawSteps.groupingBy { it.sectionIndex }.eachCount()
        var previousTitle: String? = null
        return rawSteps.mapIndexed { index, step ->
            val title = step.sectionTitle?.trim()?.takeIf { it.isNotEmpty() }
            val sectionStart = title != null && title != previousTitle
            previousTitle = title
            CookStep(
                number = index + 1,
                sectionTitle = title,
                sectionStart = sectionStart,
                text = step.text.trim(),
                timers = step.timers,
                chars = max(step.chars, step.text.trim().length),
                sectionNumber = if (multiSection && title != null) step.sectionIndex + 1 else null,
                sectionTotal = perSectionTotal[step.sectionIndex] ?: 0,
                sectionPosition = step.rawIndexInSection + 1,
            )
        }
    }

    /**
     * 相邻步骤按钮上的摘要（截断到 [maxChars] 个字符）。
     * 0.3.0：先过 `StepHighlighter.stripMarkdown`——清洗后的内置数据已是纯文本，这里再兜底旧外部数据包
     * （避免「上一步预览」出现 `[米饭](../../staple/米饭.md)` / `**…**` 这类原始 Markdown）。
     */
    fun summary(text: String, maxChars: Int = 12): String {
        val clean = StepHighlighter.stripMarkdown(text).replace(Regex("\\s+"), " ").trim()
        if (clean.isEmpty()) return ""
        return if (clean.length <= maxChars) clean else clean.take(maxChars) + "…"
    }
}

/**
 * 步骤编号 / 阶段文案规范（WP4.2，`out/segment-display-rules.md` R-1…R-10，纯函数可单测）：
 * - R-1 全局连续编号：`第 N 步` 的 N = 全局步骤号（1..总计），段内不重启；
 * - R-2 阶段号单独给：仅多阶段且有标题时写 `阶段 S`；单阶段（6 篇）只显示标题，不写「阶段 1」；
 * - R-3 段标题不自带序号（清洗层已去掉 `2. 烧煮过程` 的序号，渲染层不再拼接）；
 * - R-4 做饭模式顶栏：有阶段 → `阶段 S · 第 N 步 / 共 T 步`；无阶段 → `第 N 步 / 共 T 步`；阶段标题独立第二行；
 * - R-5 详情页阶段标题行：`阶段 S · 标题`（多阶段）/ `标题`（单阶段）；步骤行编号 `${index + 1}.` 仍为全局编号；
 * - R-6 段内进度只作次要文案：`本段 i/m`；
 * - R-9 恢复进度 toast：沿用全局 `第 N / T 步`，可附 `· 阶段 S`。
 */
object StepCopy {
    /** 做饭模式顶栏主文案：「阶段 2 · 第 11 步 / 共 14 步」或「第 11 步 / 共 14 步」。 */
    fun stepTag(step: CookStep, totalSteps: Int): String = buildString {
        step.sectionNumber?.let { append("阶段 ").append(it).append(" · ") }
        append("第 ").append(step.number).append(" 步 / 共 ").append(totalSteps).append(" 步")
    }

    /** 详情页阶段标题行：「阶段 2 · 烧煮过程」（多阶段）或「烧煮过程」（单阶段 / 无阶段号）；无标题返回 null。 */
    fun sectionHeading(sectionIndex: Int, sectionCount: Int, title: String?): String? {
        val text = title?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return if (sectionCount > 1) "阶段 ${sectionIndex + 1} · $text" else text
    }

    /** 做饭模式第二行（阶段标题，独立 TextView；无标题返回 null → 隐藏不留空行）。 */
    fun sectionLine(step: CookStep): String? = step.sectionTitle?.trim()?.takeIf { it.isNotEmpty() }

    /** 恢复进度 toast：全局步数 + 可选阶段号（R-9）。 */
    fun resumeToast(step: CookStep, totalSteps: Int): String = buildString {
        append("已恢复上次进度：第 ").append(step.number).append(" / ").append(totalSteps).append(" 步")
        step.sectionNumber?.let { append(" · 阶段 ").append(it) }
    }

    /** 段内进度次要文案：「本段 1/7」（缺阶段计数返回 null）。 */
    fun sectionProgress(step: CookStep): String? =
        if (step.sectionTotal > 0 && step.sectionPosition > 0) "本段 ${step.sectionPosition}/${step.sectionTotal}" else null
}

/** 做饭模式计时器的数据抽取与格式化（数据源：`steps[].flat[].timers`）。 */
object CookingTimers {
    data class TimerRef(val stepIndex: Int, val timerIndex: Int, val timer: StepTimer)

    /** 抽出整份菜谱所有步骤里的计时器（步骤下标 0 基）。 */
    fun all(recipe: Recipe): List<TimerRef> {
        val refs = ArrayList<TimerRef>()
        recipe.steps.flat.forEachIndexed { stepIndex, step ->
            step.timers.forEachIndexed { timerIndex, timer ->
                if (timer.seconds > 0) refs += TimerRef(stepIndex, timerIndex, timer)
            }
        }
        return refs
    }

    /** 单个步骤的计时器（过滤掉 0 秒的脏数据）。 */
    fun ofStep(step: CookStep): List<StepTimer> = step.timers.filter { it.seconds > 0 }

    /** mm:ss（满 1 小时显示 h:mm:ss）。 */
    fun format(totalSeconds: Int): String {
        val s = totalSeconds.coerceAtLeast(0)
        val h = s / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        return if (h > 0) String.format("%d:%02d:%02d", h, m, sec) else String.format("%02d:%02d", m, sec)
    }

    /** 计时器 chip 文案：「中火 · 1 分钟」/「炸 · 5-7 分钟」；缺 raw 时退回格式化秒数。 */
    fun label(timer: StepTimer): String {
        val raw = timer.raw?.trim().orEmpty().ifEmpty { format(timer.seconds) }
        val head = timer.fire?.takeIf { it.isNotBlank() } ?: timer.action?.takeIf { it.isNotBlank() }
        return if (head != null) "$head · $raw" else raw
    }

    /** 面板副标题：说明时间来源与区间（文案精简，118 设计 dp 列宽下不截断，C4）。 */
    fun detail(timer: StepTimer): String {
        val range = timer.secondsMax?.takeIf { it > timer.seconds }
        return when {
            range != null -> "建议 ${format(timer.seconds)}–${format(range)}"
            else -> "建议计时 · 来自步骤"
        }
    }
}
