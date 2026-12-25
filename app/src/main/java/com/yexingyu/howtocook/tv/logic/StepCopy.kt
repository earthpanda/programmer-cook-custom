package com.yexingyu.howtocook.tv.logic

/**
 * 详情页步骤编号 / 阶段标题文案规范（WP4.2，`out/segment-display-rules.md` R-1…R-10，纯函数可单测）。
 *
 * 0.5.0 整改①（删除整套做饭模式）后，这里只保留**详情页操作步骤展示**需要的规则：
 * - R-1 全局连续编号：详情页步骤行编号 `${index + 1}.` = 全局步骤号（1..总计），段内不重启；
 * - R-2 阶段号单独给：仅多阶段且有标题时写 `阶段 S`；单阶段（6 篇）只显示标题，不写「阶段 1」；
 * - R-3 段标题不自带序号（清洗层已去掉 `2. 烧煮过程` 的序号，渲染层不再拼接）；
 * - R-5 详情页阶段标题行：`阶段 S · 标题`（多阶段）/ `标题`（单阶段）；步骤行编号仍为全局编号。
 *
 * 原逐步引导模式专用的步骤展平 / 逐屏编号 / 分钟数解析（`CookStep`、`CookingSteps`、`CookingTimers`、
 * `stepTag` / `resumeToast` / `sectionProgress`）已随该模式一起删除。
 */
object StepCopy {

    /** 详情页阶段标题行：「阶段 2 · 烧煮过程」（多阶段）或「烧煮过程」（单阶段 / 无阶段号）；无标题返回 null。 */
    fun sectionHeading(sectionIndex: Int, sectionCount: Int, title: String?): String? {
        val text = title?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return if (sectionCount > 1) "阶段 ${sectionIndex + 1} · $text" else text
    }
}
