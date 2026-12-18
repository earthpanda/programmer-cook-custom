package com.yexingyu.howtocook.tv.ui

import com.yexingyu.howtocook.tv.data.Recipe
import com.yexingyu.howtocook.tv.data.Tip
import com.yexingyu.howtocook.tv.logic.RecipeFilter
import com.yexingyu.howtocook.tv.logic.TableCourse
import com.yexingyu.howtocook.tv.logic.TableDish

/** 首页「按场景找」的一张场景卡（纯数据，便于单测）。 */
data class HomeScene(
    val key: String,
    val title: String,
    val subtitle: String,
    /** 进分类页时预选的分类 key（null = 全部分类）。 */
    val categoryKey: String? = null,
    /** 进分类页时预选的筛选（null = 全部）。 */
    val filter: RecipeFilter? = null,
    /** true = 打开「一桌菜」搭配弹层（不是新频道）。 */
    val opensTableDialog: Boolean = false,
)

/**
 * 首页（0.4.0，01-home）的纯文案 / 纯数据助手（无 Android 依赖，JVM 单测可直接跑）：
 * - 顶栏本机时间 + 问候（早饭 / 午饭 / 晚饭 / 夜宵时间）；
 * - 「一桌菜」卡与「今晚菜单」卡的标题、副标题、条目标签、底部说明；
 * - 「按场景找」6 个场景卡定义；
 * - 「今日小技巧」卡的 kicker / 摘要清洗。
 */
object HomeContent {

    // ---- 顶栏：HH:mm · 问候语 ----

    const val GREETING_BREAKFAST = "早饭时间"
    const val GREETING_LUNCH = "午饭时间"
    const val GREETING_DINNER = "晚饭时间"
    const val GREETING_NIGHT = "夜宵时间"

    /** 按本机小时（0–23）给问候语：5–9 早饭 / 10–13 午饭 / 14–20 晚饭 / 其余夜宵。 */
    fun greeting(hour: Int): String {
        val h = ((hour % 24) + 24) % 24
        return when (h) {
            in 5..9 -> GREETING_BREAKFAST
            in 10..13 -> GREETING_LUNCH
            in 14..20 -> GREETING_DINNER
            else -> GREETING_NIGHT
        }
    }

    /** 顶栏时间行：`18:30 · 晚饭时间`。 */
    fun clockLine(hour: Int, minute: Int): String =
        "%02d:%02d · %s".format(((hour % 24) + 24) % 24, ((minute % 60) + 60) % 60, greeting(hour))

    // ---- 一桌菜 / 今晚菜单 ----

    const val TABLE_TITLE = "一桌菜"
    const val TABLE_SUBTITLE = "今晚搭配"
    const val TONIGHT_MENU_TITLE = "今晚菜单"
    const val TONIGHT_MENU_SUBTITLE = "我选的菜"
    /** 今晚菜单模式下卡片里最多显示的菜数（超过只提示「还有 N 道」）。 */
    const val TONIGHT_MENU_VISIBLE = 3
    const val TABLE_REPLACE_LABEL = "换一桌"
    const val TONIGHT_CLEAR_LABEL = "清空"
    const val TABLE_EMPTY_TEXT = "暂无搭配 · 先在分类页挑几道菜"

    /** 卡片标题：无今晚菜单 → 「一桌菜」；有 → 「今晚菜单」。 */
    fun tableTitle(tonightCount: Int): String = if (tonightCount > 0) TONIGHT_MENU_TITLE else TABLE_TITLE

    /** 卡片副标题：无今晚菜单 → 「今晚搭配」；有 → 「我选的菜」。 */
    fun tableSubtitle(tonightCount: Int): String =
        if (tonightCount > 0) TONIGHT_MENU_SUBTITLE else TABLE_SUBTITLE

    /** 一桌菜底部说明：`1 荤 · 1 素 · 1 汤，今晚不用再纠结`（按菜位标签计数，顺序固定 荤 → 素 → 汤 → 其它）。 */
    fun tableFoot(labels: List<String>): String {
        if (labels.isEmpty()) return TABLE_EMPTY_TEXT
        val order = TableCourse.entries.map { it.label } + TableCourse.FILL_LABEL
        val counts = LinkedHashMap<String, Int>()
        labels.forEach { label -> counts[label] = (counts[label] ?: 0) + 1 }
        val ordered = counts.keys.sortedWith(compareBy({ order.indexOf(it).let { i -> if (i < 0) Int.MAX_VALUE else i } }, { it }))
        val body = ordered.joinToString(" · ") { "${counts[it]} $it" }
        return "$body，今晚不用再纠结"
    }

    /** 今晚菜单底部说明：超过 3 道 → `还有 N 道`；否则 → `今晚就吃这几道`。 */
    fun tonightFoot(totalSelected: Int): String {
        val extra = totalSelected - TONIGHT_MENU_VISIBLE
        return if (extra > 0) "还有 $extra 道" else "今晚就吃这几道"
    }

    /** 卡内一道菜的小标：`荤 · 40 分钟` / `素 · 10 分钟` / `汤 · 时长未知`。 */
    fun tableItemSub(label: String, minutes: Int?): String = "$label · ${shortDuration(minutes)}"

    /** 短时长（不带「约」）：`40 分钟` / `1 小时 30 分钟` / `时长未知`。 */
    fun shortDuration(minutes: Int?): String {
        if (minutes == null || minutes <= 0) return "时长未知"
        if (minutes < 60) return "$minutes 分钟"
        val hours = minutes / 60
        val rest = minutes % 60
        return if (rest == 0) "$hours 小时" else "$hours 小时 $rest 分钟"
    }

    /** 今晚菜单（uid 顺序 → 菜谱）：给每道菜补上菜位与显示标签（荤 / 素 / 汤 / 分类名 / 加菜）。 */
    fun tonightDishes(recipes: List<Recipe>): List<TableDish> = recipes.map { recipe ->
        val course = TableCourse.ofCategory(recipe.category)
        val label = course?.label ?: recipe.categoryName.ifBlank { TableCourse.FILL_LABEL }
        TableDish(recipe = recipe, course = course, label = label)
    }

    // ---- 今日小技巧 ----

    /** 小技巧卡 kicker：`今日小技巧 · 2 分钟`（读取时长缺省按 2 分钟）。 */
    fun tipKicker(readMinutes: Int): String = "今日小技巧 · ${if (readMinutes > 0) readMinutes else 2} 分钟"

    /**
     * 小技巧卡摘要：与 TipActivity 正文走同一条清洗路径 [TipFormatter.cleanInline]
     * （去 Markdown 链接 / 强调 / 引用块 / 脚注 + **HTML 实体解码**，`120&deg;C` → `120°C`），压成单段后按字数截断。
     */
    fun tipSummary(tip: Tip, maxChars: Int = 120): String {
        val cleaned = TipFormatter.cleanInline(tip.summary)
        val text = cleaned.ifEmpty { TipFormatter.cleanInline(tip.title) }
        return if (text.length <= maxChars) text else text.take(maxChars) + "…"
    }

    // ---- 按场景找（6 张，顺序即效果图顺序）----

    const val SCENE_WITHIN_30 = "scene_within30"
    const val SCENE_BEGINNER = "scene_beginner"
    const val SCENE_AIR_FRYER = "scene_airfryer"
    const val SCENE_BREAKFAST = "scene_breakfast"
    const val SCENE_SOUP = "scene_soup"
    const val SCENE_TABLE = "scene_table"

    fun scenes(): List<HomeScene> = listOf(
        HomeScene(SCENE_WITHIN_30, "30 分钟内", "下班快速上桌", filter = RecipeFilter.WITHIN_30),
        HomeScene(SCENE_BEGINNER, "新手友好", "跟着做不翻车", filter = RecipeFilter.BEGINNER),
        HomeScene(SCENE_AIR_FRYER, "空气炸锅", "少洗一个锅", filter = RecipeFilter.AIR_FRYER),
        HomeScene(SCENE_BREAKFAST, "早餐", "元气开场", categoryKey = "breakfast"),
        HomeScene(SCENE_SOUP, "汤与粥", "暖胃一碗", categoryKey = "soup"),
        HomeScene(SCENE_TABLE, "一桌菜", "帮你配好", opensTableDialog = true),
    )
}
