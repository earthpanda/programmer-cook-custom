package com.yexingyu.howtocook.tv.ui

import com.yexingyu.howtocook.tv.data.Recipe
import com.yexingyu.howtocook.tv.data.Tip
import com.yexingyu.howtocook.tv.logic.RecipeFilter
import com.yexingyu.howtocook.tv.logic.RecipeFilters
import com.yexingyu.howtocook.tv.logic.RecipeMeta
import com.yexingyu.howtocook.tv.logic.TableCourse
import com.yexingyu.howtocook.tv.logic.TableDish
import kotlin.math.roundToInt

/** 首页「按场景找」的一个内容行（纯数据，便于单测）：筛选（filter）或分类（categoryKey）二选一。 */
data class HomeScene(
    val key: String,
    val title: String,
    /** 标题旁的温暖副文案（渲染为 `· <blurb>`，如「下班回家，半小时就能开饭」；§9 话术）。 */
    val blurb: String,
    /** 进分类页时预选的筛选（null = 按分类取）。 */
    val filter: RecipeFilter? = null,
    /** 进分类页时预选的分类 key（null = 全部分类）。 */
    val categoryKey: String? = null,
)

/**
 * 首页（0.5.1 布局改版 v3 · 方案 B「晨光暖纸」浅色）的纯文案 / 纯数据 / 纯几何助手（无 Android 依赖，JVM 单测可直接跑）：
 * - 顶栏本机时间 + 问候（`18:30 · 晚饭时间`）；
 * - Hero：成品图 360×178 设计 dp（720×356px，右出血 + 左侧 28% 渐隐）、菜名 37 设计 sp（最小 26，自适应不截断）、
 *   事实条一行（`约 90 分钟 ｜ ★★★★ 难度 ｜ 1790 大卡 · 估算`，时长 / 热量数字暖橙，星级与单位深褐 / 弱文字）、简介 2 行；
 * - 一桌菜：一排 3 张横向白卡（图 103×58 设计 dp + 菜名 + `荤 · 40 分钟`），保留自动搭配 / 今晚菜单 / 换一桌 / 清空；
 * - 按场景找：5 个菜谱内容行（30 分钟内 / 新手友好 / 空气炸锅 / 早餐 / 汤与粥），每行一串菜品卡（图高 86 设计 dp，
 *   一屏等宽铺满 5 张，行内左右滚动）——数量与卡片的取数都走 [RecipeFilters] / 分类 key，纯函数可测；
 *   vc32 G-09：5 行取数走 [sceneRowRecipes]（跨行去重 + 按日期确定性轮换），同屏不重复；
 * - 今日小技巧：一条入口（kicker + 宋体标题 + 1 行摘要，vc32 G-15c 回到 serifSemiBold 17 设计 sp）；
 * - 时段文案（vc32 G-15a）：Hero kicker 与一桌菜副标按 [mealSlot]（早 / 午 / 晚，与顶栏 [greeting] 同一时间源）切换；
 * - 首页焦点几何邻接 [FocusRect] + [focusBelow] / [focusUp] / [focusRight] / [focusLeft]、默认焦点「看做法」、
 *   返回首页焦点同步与动态提示条（纯逻辑可单测）；`focusBelow` / `focusUp` 先排除同排（垂直重叠 ≥ 50%），
 *   同排卡片绝不互相抢焦点（§9 实测「汤与粥行 ↓ 在两张卡之间来回跳」修复）；
 * - §9 温暖话术（`HERO_KICKER` / `HERO_KICKER_SUB` / `TABLE_SUBTITLE` / 5 个内容行 `blurb`）与背景小插图常量
 *   （蒸汽锅 / 蒜头 / 辣椒 / 碗：尺寸、Hero 局部位置、透明度，按 home-v4.png 量取）。
 *
 * 尺寸口径：效果图 1920×1080 的 px ÷ 2 = 设计 dp（主盒 1080p @ 240dpi：1 设计 dp = 2px）。
 */
object HomeContent {

    // ---- 首页几何（设计 dp）----

    /** 内容左右安全边距 40 设计 dp（80px；与顶栏 [TopNavBar.SIDE_INSET_DP] 对齐）。 */
    const val CONTENT_SIDE_PAD_DP = 40f

    /** 内容可用宽 960 − 40×2 = 880 设计 dp（1760px）。 */
    const val CONTENT_WIDTH_DP = 960f - CONTENT_SIDE_PAD_DP * 2f

    /** vc28「宋韵食帖」A：顶栏下到 Hero 的间距（vc36：让位给安全区块头高度 32dp，不压缩首屏节奏）。 */
    const val CONTENT_TOP_GAP_DP = 0f

    /** vc28：区块之间的竖向节奏 = 区块头 margin-top（vc36 UI-005：区块头内自带上下字形留白，外间距收至 0dp）。 */
    const val SECTION_GAP_DP = 1.5f

    /**
     * vc36 UI-005：Noto Serif SC 20sp 在 `applySafeTitle`（includeFontPadding=true）下实测行盒约 55dp
     * （含上下各 ~11.5dp 不可见 font padding），用负竖向 margin 收回不可见留白，保留 32dp 字形安全高而不挤出首屏。
     */
    const val SECTION_HEAD_TRIM_V_DP = 16f

    // ---- vc28 区块头（宋韵食帖 ⑤）：朱砂序号 壹/贰… + 1dp 竖杠 + 宋体 600 标题 + 无衬线副标题 + 细双线拉通 + 右侧小按钮 ----
    const val SECTION_ORD_SP = 16f
    /** 序号后 1px 竖杠（cinnabar_soft 55%）：宽 0.5 设计 dp（1px）× 高 14 设计 dp，左 6 / 右 7 设计 dp。 */
    const val SECTION_ORD_BAR_W_DP = 0.5f
    const val SECTION_ORD_BAR_H_DP = 14f
    const val SECTION_ORD_BAR_LEFT_DP = 6f
    const val SECTION_ORD_BAR_RIGHT_DP = 7f
    /** 区块标题：Noto Serif SC 600 20 设计 dp（40px），字距 1 设计 dp（0.05 em）。 */
    const val SECTION_TITLE_SP = 20f
    const val SECTION_TITLE_LETTER_SPACING = 0.05f
    /** 区块副标题：无衬线 10.5 设计 dp，左距 9 设计 dp。 */
    const val SECTION_SUB_SP = 10.5f
    const val SECTION_SUB_GAP_DP = 9f
    /** 细双线（`TvSurfaces.doubleRuleH`，总厚 3 设计 dp）：左右各留 11 设计 dp。 */
    const val SECTION_RULE_H_DP = 3f
    const val SECTION_RULE_SIDE_DP = 11f
    /** 区块头最小安全高度（设计 dp）：20sp 宋体 600 行盒 29.5dp + ≥2dp 余量 = 32dp（vc36 UI-004 根因修复，原 22dp 切底）；右侧小按钮高 22 设计 dp。 */
    val SECTION_HEAD_HEIGHT_DP = TextMetrics.safeSerifHeightDp(SECTION_TITLE_SP)
    const val SECTION_MINI_HEIGHT_DP = 22f
    const val SECTION_MINI_PAD_H_DP = 11f
    const val SECTION_MINI_RADIUS_DP = 3f
    const val SECTION_MINI_SP = 11f
    /** 区块序号：壹 / 贰 / 叁 / 肆 / 伍 / 陆 / 柒（一桌菜 / 5 个内容行 / 今日小技巧）。 */
    val SECTION_ORDS = listOf("壹", "贰", "叁", "肆", "伍", "陆", "柒")
    fun sectionOrdinal(index: Int): String = SECTION_ORDS.getOrElse(index) { "·" }

    /** 旧名兼容（vc28 前的橙色竖条常量，值保留 2.5×12 / 6 供旧测试引用）。 */
    const val SECTION_BAR_WIDTH_DP = 2.5f
    const val SECTION_BAR_HEIGHT_DP = 12f
    const val SECTION_BAR_GAP_DP = 6f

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

    /**
     * vc32 G-15a：首页时段（与顶栏 [greeting] 同一小时口径）—— 早 5–9 / 午 10–13 / 晚（14–4，含夜宵，沿用「今晚」原文）。
     * 顶栏显示「午饭时间」时 Hero kicker 与一桌菜副标必须同一时段（不出现顶栏午 / 内容晚 的打架）。
     */
    enum class MealSlot { MORNING, NOON, EVENING }

    fun mealSlot(hour: Int): MealSlot {
        val h = ((hour % 24) + 24) % 24
        return when (h) {
            in 5..9 -> MealSlot.MORNING
            in 10..13 -> MealSlot.NOON
            else -> MealSlot.EVENING
        }
    }

    // ---- 一桌菜 / 今晚菜单 ----

    const val TABLE_TITLE = "一桌菜"
    const val TABLE_SUBTITLE = "今晚搭配 · 一荤一素一汤，刚刚好"
    const val TABLE_SUBTITLE_MORNING = "早饭搭配 · 一荤一素一汤，刚刚好"
    const val TABLE_SUBTITLE_NOON = "午饭搭配 · 一荤一素一汤，刚刚好"
    const val TONIGHT_MENU_TITLE = "今晚菜单"
    const val TONIGHT_MENU_SUBTITLE = "我选的菜"
    /** 今晚菜单模式下卡片里最多显示的菜数（超过只提示「还有 N 道」）。 */
    const val TONIGHT_MENU_VISIBLE = 3
    const val TABLE_REPLACE_LABEL = "换一桌"
    const val TONIGHT_CLEAR_LABEL = "清空"
    const val TABLE_EMPTY_TEXT = "暂无搭配 · 先在分类页挑几道菜"

    /** 卡片标题：无今晚菜单 → 「一桌菜」；有 → 「今晚菜单」。 */
    fun tableTitle(tonightCount: Int): String = if (tonightCount > 0) TONIGHT_MENU_TITLE else TABLE_TITLE

    /** 卡片副标题：有今晚菜单 → 「我选的菜」；无 → 按 [hour] 对应时段取「早饭 / 午饭 / 今晚 搭配」（纯函数，[hour] 由调用方注入）。 */
    fun tableSubtitle(tonightCount: Int, hour: Int): String =
        if (tonightCount > 0) TONIGHT_MENU_SUBTITLE else tableSubtitleForSlot(mealSlot(hour))

    /** 某个时段的一桌菜副标：早「早饭搭配…」/ 午「午饭搭配…」/ 晚「今晚搭配…」（原文）。 */
    fun tableSubtitleForSlot(slot: MealSlot): String = when (slot) {
        MealSlot.MORNING -> TABLE_SUBTITLE_MORNING
        MealSlot.NOON -> TABLE_SUBTITLE_NOON
        MealSlot.EVENING -> TABLE_SUBTITLE
    }

    /** 今晚菜单底部说明：超过 3 道 → `还有 N 道`；否则 → `今晚就吃这几道`。 */
    fun tonightFoot(totalSelected: Int): String {
        val extra = totalSelected - TONIGHT_MENU_VISIBLE
        return if (extra > 0) "还有 $extra 道" else "今晚就吃这几道"
    }

    /**
     * 一桌菜卡内一道菜的副信息（P1-3：无时长不暴露「时长未知」）：
     * - 有估算时长：`荤 · 40 分钟` / `素 · 10 分钟`；
     * - 无时长（null / ≤0）：只显示分类 `素` / `汤`（不出现「时长未知」）。
     */
    fun tableItemSub(label: String, minutes: Int?): String {
        if (minutes == null || minutes <= 0) return label
        return "$label · ${shortDuration(minutes)}"
    }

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

    // ---- 一桌菜（布局常量：一排 3 张横向白卡，设计 dp）----

    /** vc28 区块标题（宋韵食帖）：标题 20 / 副标题 10.5 / 小按钮 11 设计 sp、高 22 设计 dp（对齐区块头）。 */
    const val TABLE_TITLE_SP = SECTION_TITLE_SP
    const val TABLE_SUBTITLE_SP = SECTION_SUB_SP
    const val TABLE_ACTION_SP = SECTION_MINI_SP
    const val TABLE_ACTION_HEIGHT_DP = SECTION_MINI_HEIGHT_DP

    /** 区块头到卡片行的间距 4 设计 dp（8px）；三张卡间距 14 设计 dp（28px）。 */
    const val TABLE_ROW_TOP_DP = 0f
    const val TABLE_ROW_GAP_DP = 14f

    /** 一桌菜横向卡（vc28）：缩略图 70 × 40 设计 dp（140 × 80px，圆角 2.5 设计 dp + 1px rule_weak），图与文字间距 9 设计 dp。 */
    const val TABLE_COVER_WIDTH_DP = 70f
    const val TABLE_COVER_HEIGHT_DP = 40f
    const val TABLE_COVER_RADIUS_DP = 2.5f
    const val TABLE_COVER_GAP_DP = 9f

    /** 纸卡：圆角 4 设计 dp、纸白 paper_card + 1px rule_card + 轻阴影、内边距左右 9 / 上下 6 设计 dp、高 52 设计 dp（104px）。 */
    const val TABLE_CARD_RADIUS_DP = 4f
    const val TABLE_CARD_PAD_H_DP = 9f
    const val TABLE_CARD_PAD_V_DP = 6f
    const val TABLE_CARD_PAD_DP = TABLE_CARD_PAD_V_DP
    const val TABLE_CARD_WIDTH_DP = (CONTENT_WIDTH_DP - TABLE_ROW_GAP_DP * 2f) / 3f
    const val TABLE_CARD_HEIGHT_DP = 52f

    /** 菜名 Noto Serif SC 600 15 设计 sp（30px，字距 0.5 设计 dp，单行截断）；朱砂细框标签 9 设计 sp；时间 10 设计 sp。 */
    const val TABLE_NAME_SP = 15f
    const val TABLE_NAME_LETTER_SPACING = 0.0333f
    const val TABLE_SUB_SP = 10f
    const val TABLE_TAG_SP = 9f
    const val TABLE_TAG_PAD_H_DP = 4f
    const val TABLE_TAG_PAD_V_DP = 2f
    const val TABLE_TAG_HEIGHT_DP = 12f
    const val TABLE_TAG_GAP_DP = 6f
    const val TABLE_NAME_LINES = 1
    const val TABLE_NAME_TOP_DP = 2f
    /** 右端水彩分类图标 42 设计 dp（84px；荤 = ic_cat_huncai / 素 = ic_cat_sucai / 汤 = ic_cat_tangzhou）。 */
    const val TABLE_ICON_SIZE_DP = 42f
    /** 一桌菜卡内时间文案（不带「约」）：`2 小时` / `30 分钟`；无时长返回空串（不显示「时长未知」）。 */
    fun tableTimeLabel(minutes: Int?): String = if (minutes == null || minutes <= 0) "" else shortDuration(minutes)
    /**
     * vc29：卡片菜名（单行）自适应字号 —— 基准 15 设计 sp（Noto Serif SC 600）起，放不进 [widthDp] 时逐 0.5 缩到 [minSp]。
     * 目的：9–10 字长菜名（如「空气炸锅脆皮现腌炸鸡」154.5 > 147.2）不出现「…」截断；仍放不下才由 `maxLines=1 + ellipsize END` 兜底。
     * 宽度口径按 Android TextView 实际排版保守计算：`letterSpacing` 在每个字形后都会附加（含行尾最后一个字），
     * 因此按 `name.length` 个间距计（而非 n−1）——「炒土豆和胡萝卜蒸菜」在 139 宽下 15sp 估算 138.996 虽 ≤ 139，
     * 但真实排版（9 个字距）为 139.4955 会出「…」，按 n 计则缩到 14.5sp（134.85）完整显示。
     */
    fun cardNameSp(
        name: String,
        widthDp: Float,
        baseSp: Float = 15f,
        minSp: Float = 12f,
        letterSpacingEm: Float = 0.0333f,
    ): Float {
        var sp = baseSp
        fun w(s: Float) = textWidthDp(name, s) + name.length * letterSpacingEm * s
        while (sp > minSp && w(sp) > widthDp) sp -= 0.5f
        return sp.coerceAtLeast(minSp)
    }

    /** 一桌菜卡名可用宽（设计 dp）：卡宽 284 − 左右内边距 9×2 − 缩略图 70 − 图距 9 −（有水彩图标时 间距 6 + 图标 42）= 139（无图标 187）。 */
    fun tableNameWidthDp(hasIcon: Boolean = true): Float =
        TABLE_CARD_WIDTH_DP - TABLE_CARD_PAD_H_DP * 2f - TABLE_COVER_WIDTH_DP - TABLE_COVER_GAP_DP -
            (if (hasIcon) TABLE_TAG_GAP_DP + TABLE_ICON_SIZE_DP else 0f)

    /** 分类标签 → 水彩图标 key（荤 → huncai / 素 → sucai / 汤 → tangzhou；其它返回空串 = 不显示图标）。 */
    fun tableIconKey(label: String): String = when (label) {
        "荤" -> "huncai"
        "素" -> "sucai"
        "汤" -> "tangzhou"
        else -> ""
    }

    /**
     * 0.5.0 旧常量名兼容（同包 `UiComplianceTest` 仍引用，编译不破）：
     * 0.5.1 起一桌菜改「一排 3 张横向白卡」——旧「三列列宽」= 现在的卡宽（285.33 设计 dp），
     * 旧「文字内边距」= 现在的卡片内边距（5 设计 dp）；语义已变，新增断言请直接用 TABLE_CARD_* / TABLE_COVER_*。
     */
    const val TABLE_COL_WIDTH_DP = TABLE_CARD_WIDTH_DP
    const val TABLE_TEXT_INSET_DP = TABLE_CARD_PAD_DP

    // ---- Hero（布局 / 字号常量：左文右大图，设计 dp / 设计 sp）----

    /** vc28 Hero kicker（宋韵食帖）：朱砂圆点 3.5 设计 dp + 「{时段}吃什么 · 已经替你想好了」无衬线 11 设计 sp（t_2）。 */
    const val HERO_KICKER = "今晚吃什么"
    const val HERO_KICKER_MORNING = "早饭吃什么"
    const val HERO_KICKER_NOON = "午饭吃什么"
    const val HERO_KICKER_SUB = "· 已经替你想好了"
    const val HERO_KICKER_SP = 11f
    const val HERO_KICKER_SUB_SP = 11f
    const val HERO_KICKER_GAP_DP = 5f
    const val HERO_KICKER_DOT_DP = 3.5f
    const val HERO_KICKER_HEIGHT_DP = 12f

    /** vc32 G-15a：Hero kicker 按 [hour] 时段切换（早「早饭吃什么」/ 午「午饭吃什么」/ 晚「今晚吃什么」保持原文）。 */
    fun heroKicker(hour: Int): String = when (mealSlot(hour)) {
        MealSlot.MORNING -> HERO_KICKER_MORNING
        MealSlot.NOON -> HERO_KICKER_NOON
        MealSlot.EVENING -> HERO_KICKER
    }

    /** Hero 高 195 设计 dp（390px）；左文列宽 500 设计 dp（1000px）；文字列上内边距 3 设计 dp。 */
    const val HERO_HEIGHT_DP = 195f
    const val HERO_TEXT_WIDTH_DP = 500f
    const val HERO_TEXT_TOP_PAD_DP = 0f

    /** 右图：成品图 320 × 180 设计 dp（640 × 360px），纸相框内衬 5 设计 dp（父容器内边距）+ 1px rule_main + 圆角 3 设计 dp + 阴影 10%。 */
    const val HERO_COVER_WIDTH_DP = 320f
    const val HERO_COVER_HEIGHT_DP = 180f
    const val HERO_FRAME_PAD_DP = 5f
    const val HERO_FRAME_RADIUS_DP = 3f
    const val HERO_COVER_RADIUS_DP = 1.5f
    /** 相框外尺寸 = 图 320/180 + 上下左右各 5 设计 dp 内衬 → 330 × 190 设计 dp；右缘对齐内容右缘 920（不再出血屏外）。 */
    const val HERO_FRAME_WIDTH_DP = HERO_COVER_WIDTH_DP + HERO_FRAME_PAD_DP * 2f
    const val HERO_FRAME_HEIGHT_DP = HERO_COVER_HEIGHT_DP + HERO_FRAME_PAD_DP * 2f

    /** 旧名兼容（vc25/vc26 出血 & 渐隐常量，vc28 起 = 0：不出血、不渐隐）。 */
    const val HERO_COVER_OFFSCREEN_DP = 0f
    const val HERO_COVER_FADE_RATIO = 0f

    /** Hero 菜名：Noto Serif SC 700 **70 设计 dp（140px）**、字距 ≈5 设计 dp（0.0714 em）、t_1；长名自适应缩到最小 26 设计 sp（不省略）。 */
    const val HERO_TITLE_SP = 70f
    const val HERO_TITLE_MIN_SP = 26f
    const val HERO_TITLE_LETTER_SPACING = 5f / 70f
    const val HERO_TITLE_TOP_DP = 0f

    /** Hero 菜名右上的朱砂印章 seal_shi：**27 设计 dp**（54px）见方、与菜名间距 11 设计 dp（22px）、上偏移 13 设计 dp（26px）。 */
    const val HERO_SEAL_SIZE_DP = 27f
    const val HERO_SEAL_GAP_DP = 11f
    const val HERO_SEAL_TOP_DP = 13f

    /** Hero 菜名可用宽度（设计 dp）= 文字列 500 − 印章 27 − 间距 11 = **462**（自适应缩号按此宽，给印章留固定位置）。 */
    const val HERO_TITLE_WIDTH_DP = HERO_TEXT_WIDTH_DP - HERO_SEAL_SIZE_DP - HERO_SEAL_GAP_DP

    /**
     * 事实条（宋韵食帖）：`难度 ★★★★ ｜ 1185 大卡 · 估算 ｜ 约 1 小时` ——
     * 「难度」/ 单位 / 时长 = 无衬线 11 设计 sp（t_3）；数字（大卡）16 设计 sp 粗体 t_1；难度星朱砂（字距 1.5 设计 dp）；
     * 分隔线 1px × 11 设计 dp（rule_main），左右各 9 设计 dp；无时长 / 无热量项整段省略（不写「时长未知」）。
     */
    const val HERO_FACT_TEXT_SP = 11f
    const val HERO_FACT_NUM_SP = 16f
    const val HERO_FACT_GAP_DP = 4f
    const val HERO_FACT_DIVIDER_SIDE_DP = 9f
    const val HERO_FACT_DIVIDER_H_DP = 11f
    const val HERO_FACT_DIVIDER_DP = HERO_FACT_DIVIDER_SIDE_DP * 2f + 0.5f
    const val HERO_FACT_TOP_DP = 3f
    const val HERO_STARS_SP = 11f
    const val HERO_STARS_LETTER_SPACING = 1.5f / 11f

    /** 简介 12 设计 sp（24px）≤ 2 行截断，行高 1.6（CJK 字形 1.3 em → 倍率 1.23），上距 5 设计 dp（10px）。 */
    const val HERO_SUMMARY_SP = 12f
    const val HERO_SUMMARY_TOP_DP = 4f
    const val HERO_SUMMARY_LINE_FACTOR = 1.15f

    /** 按钮行：主按钮「看做法」= 墨 #2A1C12 实底 + #FCF6EA 字、次按钮「换一道」= 透明 + 1px #C6B292；高 28 设计 dp、圆角 4 设计 dp、字 13 设计 sp 粗体。 */
    const val HERO_ACTIONS_TOP_DP = 4f
    const val HERO_BUTTON_HEIGHT_DP = 28f
    const val HERO_BUTTON_GAP_DP = 10f
    const val HERO_BUTTON_SP = 13f
    const val HERO_BUTTON_PAD_H_DP = 20f
    const val HERO_BUTTON_LETTER_SPACING = 1f / 13f

    /** Hero 事实条数据（vc28 宋韵食帖）：难度星（朱砂）+ 大卡数值/单位 + 时长（无则 null，整段省略）。 */
    data class HeroFacts(
        val stars: String,
        val calories: String? = null,
        val caloriesUnit: String = "大卡 · 估算",
        val duration: String? = null,
    )

    /** 由 菜谱 / 原始字段构造 Hero 事实条；**无时长（null / ≤0）→ duration = null（不显示「时长未知」）**，无热量 → calories = null。 */
    fun heroFacts(recipe: Recipe): HeroFacts =
        heroFacts(recipe.estimatedMinutes, recipe.difficulty, recipe.calories)

    fun heroFacts(minutes: Int?, difficulty: Int, calories: Int): HeroFacts = HeroFacts(
        stars = RecipeMeta.stars(difficulty),
        calories = if (calories > 0) calories.toString() else null,
        duration = heroDuration(minutes),
    )

    /** Hero 时长文案：`约 1 小时` / `约 30 分钟` / `约 1 小时 30 分钟`；无时长（null / ≤0）→ null（整段省略）。 */
    fun heroDuration(minutes: Int?): String? =
        if (minutes == null || minutes <= 0) null else "约 ${shortDuration(minutes)}"

    /** 难度星预估宽（设计 dp）：每星 0.95 em + 字距 1.5 设计 dp。 */
    fun heroStarsWidthDp(stars: String): Float =
        if (stars.isEmpty()) 0f else stars.length * 0.95f * HERO_STARS_SP + (stars.length - 1) * 1.5f

    /** 事实条粗估总宽（设计 dp）：`难度 ★★★★ ｜ 1185 大卡 · 估算 ｜ 约 1 小时`（用于校验放得进 500 设计 dp 文字列）。 */
    fun heroFactsWidthDp(facts: HeroFacts): Float {
        var w = textWidthDp("难度", HERO_FACT_TEXT_SP) + HERO_FACT_GAP_DP + heroStarsWidthDp(facts.stars)
        facts.calories?.let { c ->
            w += HERO_FACT_DIVIDER_DP + textWidthDp(c, HERO_FACT_NUM_SP) + 3f + textWidthDp(facts.caloriesUnit, HERO_FACT_TEXT_SP)
        }
        facts.duration?.let { d ->
            w += HERO_FACT_DIVIDER_DP + textWidthDp(d, HERO_FACT_TEXT_SP)
        }
        return w
    }

    /** 粗估文本宽度（设计 dp）：全角 1.0em、`★` 0.95em、数字 / 字母 0.55em、空格 0.28em、`·` 0.4em、其余 0.6em。 */
    fun textWidthDp(text: String, sp: Float): Float {
        var em = 0f
        for (ch in text) {
            em += when {
                ch == ' ' -> 0.28f
                ch == '·' -> 0.4f
                ch == '★' -> 0.95f
                ch in '0'..'9' || ch in 'a'..'z' || ch in 'A'..'Z' -> 0.55f
                ch.code >= 0x2E80 -> 1f
                else -> 0.6f
            }
        }
        return em * sp
    }

    /** Hero 菜名（含字距）在给定字号下的预估宽度（设计 dp）。 */
    fun heroTitleWidthDp(name: String, sp: Float): Float =
        textWidthDp(name, sp) + (name.length - 1).coerceAtLeast(0) * HERO_TITLE_LETTER_SPACING * sp

    /**
     * Hero 菜名自适应字号：70 设计 sp 起逐 0.5 缩，放得进 [HERO_TITLE_WIDTH_DP]（462 = 文字列 500 − 印章 27 − 间距 11）
     * 即停；最小 26 设计 sp（长名不省略、不截断，印章仍留在右侧）。
     */
    fun heroTitleSp(name: String, widthDesignDp: Float = HERO_TITLE_WIDTH_DP): Float {
        var sp = HERO_TITLE_SP
        while (sp > HERO_TITLE_MIN_SP && heroTitleWidthDp(name, sp) > widthDesignDp) sp -= 0.5f
        return sp.coerceAtLeast(HERO_TITLE_MIN_SP)
    }
    // ---- 今日小技巧（一条入口：kicker + 宋体标题 + 1 行摘要）----

    /**
     * 小技巧入口（vc28 / vc32 G-15c）：纸卡高 62 设计 dp（kicker 10.5 + 宋体标题 17 + 1 行摘要 10.5 + 行距，垂直居中）、
     * 圆角 4 设计 dp；右侧「查看技巧 ›」小按钮高 22 设计 dp。通栏卡补摘要后不再大面积留白。
     * 小技巧行排在 5 个内容行之后（第四区），不参与首屏垂直节奏模型（[firstScreenMetaBottomDp] 不变），不压提示条。
     */
    const val TIP_ROW_HEIGHT_DP = 62f
    const val TIP_ACTION_HEIGHT_DP = SECTION_MINI_HEIGHT_DP
    const val TIP_KICKER_SP = 10.5f
    /** vc32 G-15c：小技巧标题回到宋体 600，17 设计 sp（16–18 区间）。 */
    const val TIP_TITLE_SP = 17f
    const val TIP_SUMMARY_SP = 10.5f
    const val TIP_SUMMARY_TOP_DP = 1f
    const val TIP_ACTION_SP = SECTION_MINI_SP
    const val TIP_PAD_H_DP = 12f

    /** 小技巧入口行 kicker：`今日小技巧 · 2 分钟`（读取时长缺省按 2 分钟）。 */
    fun tipKicker(readMinutes: Int): String = "今日小技巧 · ${if (readMinutes > 0) readMinutes else 2} 分钟"

    /**
     * vc32 G-15c：小技巧卡内 1 行摘要 —— 优先 `tip.summary`（tips 副信息），缺省取 blocks 第一段正文；
     * 统一走 [TipFormatter.cleanInline]（去 Markdown / HTML 实体并折叠为单行）；单行截断由 TextView `maxLines=1 + END` 负责。
     */
    fun tipSummary(tip: Tip): String {
        val raw = tip.summary.ifBlank {
            tip.blocks.firstOrNull { !it.text.isNullOrBlank() }?.text.orEmpty()
        }
        return TipFormatter.cleanInline(raw)
    }

    // ---- 按场景找：5 个菜谱内容行（顺序即效果图顺序）----

    const val SCENE_WITHIN_30 = "scene_within30"
    const val SCENE_BEGINNER = "scene_beginner"
    const val SCENE_AIR_FRYER = "scene_airfryer"
    const val SCENE_BREAKFAST = "scene_breakfast"
    const val SCENE_SOUP = "scene_soup"

    fun scenes(): List<HomeScene> = listOf(
        HomeScene(SCENE_WITHIN_30, "30 分钟内", "下班回家，半小时就能开饭", filter = RecipeFilter.WITHIN_30),
        HomeScene(SCENE_BEGINNER, "新手友好", "照着做，第一次也不翻车", filter = RecipeFilter.BEGINNER),
        HomeScene(SCENE_AIR_FRYER, "空气炸锅", "少洗一个锅，省心", filter = RecipeFilter.AIR_FRYER),
        HomeScene(SCENE_BREAKFAST, "早餐", "早起十分钟，吃口热的", categoryKey = "breakfast"),
        HomeScene(SCENE_SOUP, "汤与粥", "慢慢煲一锅，暖胃暖心", categoryKey = "soup"),
    )

    /** 内容行标题旁的副文案（前缀 `· `，接在「N 道」计数后面）：`· 下班回家，半小时就能开饭`。 */
    fun sceneBlurb(blurb: String): String = "· $blurb"

    /** 某个内容行命中的全部菜谱（顺序沿用仓库顺序；筛选 / 分类口径与分类页一致，真实计数）。 */
    fun sceneRecipes(all: List<Recipe>, scene: HomeScene): List<Recipe> = when {
        scene.filter != null -> RecipeFilters.apply(all, scene.filter)
        scene.categoryKey != null -> all.filter { it.category == scene.categoryKey }
        else -> emptyList()
    }

    /** 内容行标题右侧的真实数量文案：`156 道`。 */
    fun sceneCountLabel(count: Int): String = "$count 道"

    /** 菜品卡副信息（走全站统一口径）：`约 25 分钟 · 难度 ★★★`（无时长则只留 `难度 ★★`）。 */
    fun dishSubtitle(recipe: Recipe): String = RecipeFilters.cardSubtitle(recipe)

    /**
     * vc29：网格卡 meta 的**紧凑式**（默认同 [dishSubtitle]；仅当 10 设计 sp 放不进 [DISH_TEXT_WIDTH_DP] 时，
     * 长时长改总分钟写法「约 150 分钟 · 难度 ★★★」）—— 如「约 2 小时 30 分钟 · 难度 ★★★」原宽 ≈157.6 > 147.2 会被「…」截。
     */
    fun dishMeta(recipe: Recipe): String {
        val full = dishSubtitle(recipe)
        if (textWidthDp(full, DISH_SUB_SP) <= DISH_TEXT_WIDTH_DP) return full
        val m = recipe.estimatedMinutes
        if (m == null || m <= 0) return full
        return "约 $m 分钟 · 难度 ${RecipeMeta.stars(recipe.difficulty)}"
    }

    // ---- vc32 G-09：5 个场景行的跨行去重 + 按日期确定性轮换 ----

    /**
     * 日期键 `yyyyMMdd` → 单调递增的日序（1 月 1 日 → 下一天恒 ≥ +1；跨月 / 跨年不回退）：
     * 每月按 31 天进位，保证「次日」偏移一定变化（纯算术，不依赖系统时区 / java.time）。
     */
    fun sceneDayNumber(dateKey: Int): Int {
        val y = dateKey / 10_000
        val m = (dateKey / 100) % 100
        val d = dateKey % 100
        return y * 372 + m * 31 + d
    }

    /**
     * 某场景行的日期轮换起点（`0 until size`）：同一天幂等、次日变化（size > 1 时偏移 +1 mod size 循环）。
     * 起点 = (场景 key 散列 + 日序) mod size —— 纯函数，不用随机源，避免「每次进首页都不一样」。
     */
    fun sceneRowOffset(size: Int, sceneKey: String, dateKey: Int): Int {
        if (size <= 1) return 0
        val base = sceneKey.hashCode() and 0x7fffffff
        val day = sceneDayNumber(dateKey)
        return ((base % size) + (day % size)) % size
    }

    /** 把一行的候选按日期起点循环右移（循环轮换，不改相对顺序、不打乱观感）。 */
    fun rotateSceneRow(pool: List<Recipe>, sceneKey: String, dateKey: Int): List<Recipe> {
        if (pool.size <= 1) return pool
        val offset = sceneRowOffset(pool.size, sceneKey, dateKey)
        if (offset == 0) return pool
        return pool.drop(offset) + pool.take(offset)
    }

    /**
     * 首页 5 个场景行实际展示的菜（vc32 G-09 修复「30 分钟内」与「新手友好」首屏 4/5 重复）：
     * - **跨行去重**：前面行已选过的菜（按 `id`）在后续行顺延跳过，同一屏 5 行不重复；
     * - **每行取满** [perRow]（最多 10 张），去重后仍保证 ≥ [minVisible]（一屏 5 张不空卡）；
     * - **日期确定性轮换**：第 2–5 行的起点按 [dateKey] 轮换（同日期幂等、次日变化）；
     *   第 1 行保持仓库顺序起点（拔丝土豆 起），保住 A 稿首屏观感；
     * - 兜底：小数据包某行去重后不足 [minVisible] 时，先补「不在上一行出现」的本行候选，再补其余（尽量少重复）。
     */
    fun sceneRowRecipes(
        all: List<Recipe>,
        dateKey: Int,
        scenes: List<HomeScene> = scenes(),
        perRow: Int = DISH_ROW_MAX_ITEMS,
        minVisible: Int = DISH_ROW_VISIBLE,
    ): List<List<Recipe>> {
        val used = HashSet<String>()
        val out = ArrayList<List<Recipe>>(scenes.size)
        var prevIds: Set<String> = emptySet()
        scenes.forEachIndexed { index, scene ->
            val pool = sceneRecipes(all, scene)
            val ordered = if (index == 0) pool else rotateSceneRow(pool, scene.key, dateKey)
            val picked = ArrayList<Recipe>(perRow)
            val pickedIds = HashSet<String>()
            for (r in ordered) {
                if (picked.size >= perRow) break
                if (r.id in used || !pickedIds.add(r.id)) continue
                picked.add(r)
            }
            if (picked.size < minVisible) {
                // 小数据包兜底：去重后不够一屏 → 第一轮补「不在上一行」的，第二轮补其余
                for (pass in 0 until 2) {
                    for (r in ordered) {
                        if (picked.size >= minVisible) break
                        if (r.id in pickedIds) continue
                        if (pass == 0 && r.id in prevIds) continue
                        pickedIds.add(r.id)
                        picked.add(r)
                    }
                }
            }
            used.addAll(pickedIds)
            prevIds = pickedIds
            out.add(picked)
        }
        return out
    }

    /** 内容行布局（设计 dp）：标题行 19 高（14 设计 sp 行盒 18.2 不裁字）；一屏等宽铺满 5 张卡，卡间距 9（18px）；每行最多 10 张卡。 */
    val ROW_HEAD_HEIGHT_DP = SECTION_HEAD_HEIGHT_DP
    const val ROW_TITLE_SP = SECTION_TITLE_SP
    const val ROW_COUNT_SP = SECTION_SUB_SP
    const val DISH_ROW_TOP_DP = 0f

    /**
     * 内容行 HorizontalScrollView 的上下留白（各 3 设计 dp，正常边距，**已无 scale 补偿**）：
     * vc21 起全站取消焦点放大（[TvRadii.FOCUS_SCALE] = 1.0），不再需要为 1.04 外扩加 halo / 负 margin；
     * 配合 `clipToPadding = false`，焦点环 / 暖光不被行容器裁掉。
     */
    const val DISH_ROW_PAD_V_DP = 2f

    /**
     * 菜品卡文字（菜名 / 副信息）左右内边距（设计 dp）= **12**（vc21b 取消放大后的正常内边距）：
     * FocusableCardView 焦点环 + 暖光仍从卡片边界向内探 [CARD_RING_INTRUDE_DP] = 5 设计 dp，
     * 12 设计 dp 留白让文字距环内缘 ≥ 7 设计 dp（≥ [CARD_TEXT_RING_GAP_DP] 4）——
     * vc21 实测原 2 设计 dp 时「拔丝土豆」文字起点 x≈77 紧贴环内缘 x≈76，像跑出卡片。
     */
    const val DISH_TEXT_PAD_H_DP = 9f

    /** 菜品卡底部内边距（设计 dp）= **9**（≥ 8，vc21b 正常内边距）：副信息文字底到卡片边界 9 → 距环内缘（5）留 4 设计 dp。 */
    const val DISH_CARD_BOTTOM_PAD_DP = 9f

    /** 卡片文字与焦点环内缘之间的最小留白（设计 dp）：环内探 5 + 留白 4 = 文字内边距下限 9。 */
    const val CARD_TEXT_RING_GAP_DP = 4f

    /** 焦点环 + 暖光向卡片边界内探的最大距离（设计 dp）= FocusableCardView.RING_INTRUDE_DP（1.5 环 + 3.5 暖光）。 */
    const val CARD_RING_INTRUDE_DP = 5f

    /** 卡片文字（菜名 / 副信息）相对焦点环内探的安全内边距下限（设计 dp）= 5 + 4 = 9。 */
    const val CARD_TEXT_SAFE_INSET_DP = CARD_RING_INTRUDE_DP + CARD_TEXT_RING_GAP_DP

    /**
     * 聚焦后单侧外扩（设计 dp）= 尺寸 × (focusScale − 1) / 2。
     * **vc21b 起全站取消焦点放大**（[TvRadii.FOCUS_SCALE] = 1.0）→ 该值恒为 **0**；函数保留供 [focusedVisualRect] 统一口径。
     */
    fun focusOverflowDp(sizeDp: Float, focusScale: Float = TvRadii.FOCUS_SCALE): Float =
        sizeDp * (focusScale - 1f) / 2f

    /**
     * 聚焦元素完整露出的安全余量（设计 dp）：聚焦块（3px 焦点环 + 外发光内探；vc21b 取消放大后无 scale 外扩）与
     * 顶栏下缘 / 提示条上缘 / 滚动容器裁剪边之间至少留 4 设计 dp。
     */
    const val FOCUS_VISIBLE_MARGIN_DP = 4f

    /**
     * 聚焦可见安全带（设计 dp，纯函数）：`[顶栏下缘 / 滚动容器上缘取大 + 余量, min(滚动容器下缘, 底部裁剪界) − 余量]`。
     *
     * 首页实际值：顶栏下缘 = [TopNavBar] CONTENT_TOP_DP 52、滚动容器上缘 = 52、滚动容器下缘 = 540 − 27 = 513
     * → 安全带 = [56, 509] → 聚焦卡底边最多落到 509，不会被滚动裁剪切掉。
     */
    fun focusSafeBandDp(
        scrollTop: Float,
        scrollBottom: Float,
        topBarBottom: Float,
        bottomClipDp: Float = scrollBottom,
        margin: Float = FOCUS_VISIBLE_MARGIN_DP,
    ): Pair<Float, Float> {
        val safeTop = maxOf(scrollTop, topBarBottom) + margin
        val safeBottom = minOf(scrollBottom, bottomClipDp) - margin
        return safeTop to safeBottom
    }

    /**
     * 计算把焦点元素居中放进滚动视口所需的目标滚动偏移（单位由调用方统一：px 或设计 dp）。
     *
     * - [itemStart]: 元素在内容坐标系中的起点（纵向为相对内容顶部的 top，横向为相对内容左边的 left）。
     * - [itemSize]: 元素自身尺寸（height 或 width）。
     * - [viewportSize]: 滚动容器可见视口尺寸（height 或 width）。
     * - [contentSize]: 滚动容器内唯一子视图的总尺寸（`child.height` 或 `child.width`）。
     *
     * 目标偏移 = `itemStart + itemSize / 2f - viewportSize / 2f`，并自然钳位到
     * `[0, maxOf(0f, contentSize - viewportSize)]`。内容未超出视口（`maxScroll == 0`）或尺寸非正时返回 `0`。
     */
    fun centeredScrollOffset(
        itemStart: Float,
        itemSize: Float,
        viewportSize: Float,
        contentSize: Float,
    ): Int {
        if (viewportSize <= 0f || itemSize <= 0f || contentSize <= viewportSize) return 0
        val maxScroll = (contentSize - viewportSize).coerceAtLeast(0f)
        val raw = itemStart + itemSize / 2f - viewportSize / 2f
        return raw.coerceIn(0f, maxScroll).roundToInt()
    }

    /** 内容行菜品卡的估算高度（设计 dp）：图 86 + 4 + 菜名行 ≈ 14.3 + 1 + 副信息行 ≈ 11.7 + 底内边距 9 ≈ 126。 */
    /** 网格卡（vc28）：封面 16:9 高 84 设计 dp + 圆角 3 + 1px rule_card + 轻阴影；下方无卡底：菜名 Noto Serif SC 600 15 + meta 无衬线 10。 */
    const val DISH_CARD_HEIGHT_ESTIMATE_DP = 119f
    const val DISH_ROW_VISIBLE = 5
    const val DISH_ROW_GAP_DP = 13.5f
    const val DISH_ROW_MAX_ITEMS = 10
    const val DISH_CARD_WIDTH_DP =
        (CONTENT_WIDTH_DP - DISH_ROW_GAP_DP * (DISH_ROW_VISIBLE - 1)) / DISH_ROW_VISIBLE
    const val DISH_COVER_HEIGHT_DP = 74f
    const val DISH_COVER_RADIUS_DP = 3f
    const val DISH_CARD_RADIUS_DP = 4f
    const val DISH_NAME_SP = 15f
    const val DISH_NAME_LETTER_SPACING = 0.0333f
    const val DISH_SUB_SP = 10f
    const val DISH_NAME_TOP_DP = -8f
    const val DISH_SUB_TOP_DP = -8f

    /** 菜品卡底部内边距（设计 dp）= [DISH_CARD_BOTTOM_PAD_DP] 9（≥ 8，vc21b 正常内边距）。 */
    const val DISH_CARD_PAD_BOTTOM_DP = DISH_CARD_BOTTOM_PAD_DP

    /** 菜品卡文字可用宽度（设计 dp）= 卡宽 168.8 − 左右文字内边距 12×2 = 144.8（5 卡仍等宽铺满一行）。 */
    const val DISH_TEXT_WIDTH_DP = DISH_CARD_WIDTH_DP - DISH_TEXT_PAD_H_DP * 2f

    // ---- vc28b / vc28c：首屏垂直节奏（主盒实机校准，verify/vc28b-home.png）----
    // vc28b 实机量取（px ÷ 2 = 设计 dp）：Hero 顶部 55、Hero 底 ≈ 269（左文列被 70sp Noto Serif 行盒撑到 **214** 设计 dp，
    // 而 minimumHeight 只有 195）；一桌菜头 278..300、桌菜卡 300.5..352.5、行二头 ≈ 361.5..384、封面 top 390、封面底 470.5、
    // 菜名 475..≈496.5、meta 框 ≈ 497.5..512（字形 498.5..505~506）→ 被提示条（501 设计 dp / 1002px 起）截半行。
    // 校准后的分量（设计 dp）：Hero 菜名行实测行盒 102.5（Noto Serif 70sp 上下留白大，不能压 multiplier 否则裁字）；
    // 事实行 18.5；摘要 2 行 ≈ 36（12sp × 1.3 × 1.15）；网格卡内：封面 + nameTop + 菜名行盒 21.5 + subTop + meta 行盒 14.5 + 底内边距 9。

    /** 实机校准：Hero 菜名行（Noto Serif SC 700 70 设计 dp）行盒高（设计 dp）。 */
    const val HERO_TITLE_ROW_HEIGHT_DP = 102.5f

    /** 实机校准：Hero 事实条行高（16 设计 dp 数字行盒，设计 dp）。 */
    const val HERO_FACT_ROW_HEIGHT_DP = 18.5f

    /** 实机校准：Hero 摘要 2 行高（12 设计 sp × 行高 1.6 实际 ≈ 36，设计 dp）。 */
    const val HERO_SUMMARY_HEIGHT_DP = 36f

    /** Hero 实际高度估算（设计 dp）：max(设计最小高 195, 相框 190, 左文列各分量之和) —— vc28c 常量下 = 206（与实机一致）。 */
    fun heroHeightEstimateDp(): Float = maxOf(
        HERO_HEIGHT_DP,
        HERO_FRAME_HEIGHT_DP,
        HERO_TEXT_TOP_PAD_DP + HERO_KICKER_HEIGHT_DP + HERO_TITLE_TOP_DP + HERO_TITLE_ROW_HEIGHT_DP +
            HERO_FACT_TOP_DP + HERO_FACT_ROW_HEIGHT_DP + HERO_SUMMARY_TOP_DP + HERO_SUMMARY_HEIGHT_DP +
            HERO_ACTIONS_TOP_DP + HERO_BUTTON_HEIGHT_DP,
    )

    /** 实机校准：区块头 LinearLayout 含 Noto Serif 20sp 上下不可见留白后的实测高度 48 设计 dp（96px）。 */
    const val SECTION_HEAD_REAL_HEIGHT_DP = 48f

    /** 实机校准：首排菜品卡顶缘到 meta 行盒底的实测距离 115.5 设计 dp（231px）。 */
    const val DISH_CARD_META_HEIGHT_DP = 115.5f

    /**
     * 首屏（初始焦点「看做法」、页面未滚动）「30 分钟内」首行卡片 **meta 行盒底**（设计 dp），实机校准式：
     * 内容顶 52 + 顶间距 + Hero 实高 + 区间距 + 实机区块头(48 − trim) + 头行距 + 桌菜卡 52
     * + 区间距 + 实机区块头(48 − trim) + 行顶 + hsv 上下 2 + 实测卡顶到 meta 底 115.5。
     */
    fun firstScreenMetaBottomDp(heroHeightDp: Float = heroHeightEstimateDp()): Float {
        val effectiveHeadDp = SECTION_HEAD_REAL_HEIGHT_DP - SECTION_HEAD_TRIM_V_DP
        return 52f + CONTENT_TOP_GAP_DP + heroHeightDp + SECTION_GAP_DP + effectiveHeadDp + TABLE_ROW_TOP_DP +
            TABLE_CARD_HEIGHT_DP + SECTION_GAP_DP + effectiveHeadDp + DISH_ROW_TOP_DP + DISH_ROW_PAD_V_DP +
            DISH_CARD_META_HEIGHT_DP
    }

    /** 首屏「30 分钟内」首行卡片底（含底部内边距 9）估算（设计 dp）。 */
    fun firstScreenCardBottomDp(heroHeightDp: Float = heroHeightEstimateDp()): Float =
        firstScreenMetaBottomDp(heroHeightDp) + DISH_CARD_PAD_BOTTOM_DP

    /** 首屏 meta 行的安全下界（设计 dp）= 滚动视口下缘 513（540 − 底让出 27）− 焦点安全余量 4 = 509。 */
    const val FIRST_SCREEN_SAFE_BOTTOM_DP = 513f - FOCUS_VISIBLE_MARGIN_DP

    /** vc28c 主盒目标：meta 字形底 ≤ 495 设计 dp（990px，提示条 1002px 之上，留 ≥ 6px）。 */
    const val FIRST_SCREEN_META_TARGET_DP = 495f

    // ---- vc19 P0-4：一桌菜 ↔ 右上动作（换一桌 / 清空）的焦点路径（纯逻辑，可单测）----
    // 实测缺陷（home-tonightmenu.png / tonight-up.png）：今晚菜单 1–2 道时卡片 ↑ 回「换一道」、→ 不动，右上「清空」到不了；
    // 自动搭配 3 道时「换一桌」也只有第 3 张卡 ↑ 能到。现在：**任意卡片 ↑ 一律先去右上动作**（换一桌 / 清空），
    // 动作 ↓ 回水平最近的卡片；若同时有两个动作（换一桌 + 清空）→ / ← 在两个动作之间切换；hero 按钮 ↓ 仍按几何邻接。

    /** 卡片 ↑ 的目标动作索引：有动作 → 第一个（0）；无动作 → -1（交给几何邻接）。 */
    fun tableCardUpTarget(actionCount: Int): Int = if (actionCount > 0) 0 else -1

    /** 动作 ↓ → 水平最近的卡片索引（按中心 x 距离；无卡片返回 -1）。 */
    fun nearestByCenterX(centers: List<Float>, x: Float): Int {
        var best = -1
        var bestDx = Float.MAX_VALUE
        centers.forEachIndexed { index, c ->
            val d = kotlin.math.abs(c - x)
            if (d < bestDx) {
                bestDx = d
                best = index
            }
        }
        return best
    }

    /** 动作 → / ← 在多个动作间切换（dir = +1 →、-1 ←）：越界或只有一个动作返回 -1（原地停住）。 */
    fun nextActionIndex(current: Int, actionCount: Int, dir: Int): Int {
        if (actionCount <= 1) return -1
        val next = current + if (dir >= 0) 1 else -1
        return if (next in 0 until actionCount) next else -1
    }

    /**
     * vc19 复检 · Hero ↔ 一桌菜 焦点链（纯逻辑，可单测）：
     * 一桌菜动作（换一桌 / 清空）在标题行右侧，和 Hero 按钮隔太远会被几何列宽规则剔掉 → 显式接上：
     * **动作 ↑ → 「换一道」**（焦点落到「换一道」即触发全局监听里的 `scrollHeroToTop()`，整块 Hero 回顶）；
     * 「换一道」← / → ↔「看做法」（同行几何邻接）；「看做法」/「换一道」↓ → 一桌菜第一张卡（无卡则动作）。
     */
    fun tableActionUpTarget(): String = FOCUS_TAG_HERO_SHUFFLE

    /** Hero 两按钮 ↓ 的落点：有桌菜卡 → 第一张卡（`table:0`）；无卡有动作 → `table-action`；都没有 → null（走几何）。 */
    fun heroDownTarget(cardCount: Int, hasAction: Boolean): String? = when {
        cardCount > 0 -> FOCUS_TAG_TABLE_PREFIX + "0"
        hasAction -> FOCUS_TAG_TABLE_ACTION
        else -> null
    }

    // ---- vc19 P1-2：内容行封面分批绑定（首帧只绑一屏可见的 5 张 / 行；第 6–10 张按行滚动 / 聚焦懒绑）----

    /** 每行首屏预绑的卡片数（一屏可见 5 张；含 hero 1 张 + 一桌菜 3 张 = 首帧 29 张，而不是 54 张）。 */
    const val DISH_ROW_PRELOAD = DISH_ROW_VISIBLE

    /** 该行第 [index] 张卡是否属于首帧预绑（index < 5）。 */
    fun shouldPreloadDish(index: Int): Boolean = index < DISH_ROW_PRELOAD

    /**
     * 行内横向滚动 [scrollXDesignDp]（设计 dp）后应确保已绑定的最大卡数（含 +1 张预取）：
     * 首个可见索引 = floor(scrollX / (卡宽 + 间距))，绑到 firstVisible + 5 + 1，夹在 [5, maxItems]。
     */
    fun dishRowBindUpTo(scrollXDesignDp: Float, maxItems: Int = DISH_ROW_MAX_ITEMS): Int {
        val pitch = DISH_CARD_WIDTH_DP + DISH_ROW_GAP_DP
        val firstVisible = kotlin.math.floor(scrollXDesignDp.coerceAtLeast(0f) / pitch).toInt()
        return (firstVisible + DISH_ROW_VISIBLE + 1).coerceIn(DISH_ROW_PRELOAD, maxItems)
    }

    /** 该行第 [index] 张卡在当前 scrollX 下是否需要绑定（前 5 张恒需要；其后按滚动窗口 + 1 预取）。 */
    fun shouldBindDish(index: Int, scrollXDesignDp: Float): Boolean = index < dishRowBindUpTo(scrollXDesignDp)

    // ---- 背景小插图（§9：暖棕线描 #B88F6A，低透明度、非焦点、不压字；尺寸与位置按 home-v4.png：px ÷ 2 = 设计 dp）----

    /** 蒸汽锅（Hero 文字列与成品图之间的空隙）：75 × 75 设计 dp（150px），Hero 局部坐标 (433, 45)，alpha 0.34。 */
    const val ILLUS_POT_SIZE_DP = 75f
    const val ILLUS_POT_LEFT_DP = 433f
    const val ILLUS_POT_TOP_DP = 45f
    const val ILLUS_POT_ALPHA = 0.34f

    /** 蒜头（一桌菜标题行副标题右侧）：25 × 25 设计 dp（50px），alpha 0.36。 */
    const val ILLUS_GARLIC_SIZE_DP = 25f
    const val ILLUS_GARLIC_GAP_DP = 6f
    const val ILLUS_GARLIC_ALPHA = 0.36f

    /** 碗（「换一桌」药丸左侧）：27 × 27 设计 dp（54px），与药丸间距 105 设计 dp（210px），alpha 0.30。 */
    const val ILLUS_BOWL_SIZE_DP = 27f
    const val ILLUS_BOWL_MARGIN_END_DP = 105f
    const val ILLUS_BOWL_ALPHA = 0.30f

    /** 辣椒（「30 分钟内」标题行副文案右侧）：23 × 23 设计 dp（46px），alpha 0.38。 */
    const val ILLUS_CHILI_SIZE_DP = 23f
    const val ILLUS_CHILI_GAP_DP = 6f
    const val ILLUS_CHILI_ALPHA = 0.38f

    // ---- 首页焦点几何邻接（按屏幕矩形中心，纯函数可单测）----

    /** 焦点控件在屏幕上的矩形（单位任意，只要同一坐标系；首页传实际 px）。 */
    data class FocusRect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
        val centerX: Float get() = (left + right) / 2f
        val centerY: Float get() = (top + bottom) / 2f
        val width: Float get() = right - left
        val height: Float get() = bottom - top
    }

    /** 左右邻接的最大边缘间隙（与 rect 同单位，首页传设计 dp 换算后的 px）：超过视为隔区，不跳。 */
    const val FOCUS_EDGE_GAP_DP = 64f

    /** 同一行判定：垂直重叠 ≥ 较矮控件高度的 50%。 */
    const val FOCUS_ROW_OVERLAP_RATIO = 0.5f

    /** 纵向邻接时水平偏移的惩罚系数：得分 = 垂直中心距 + 系数 × 水平中心距，越大越偏向同列。 */
    const val FOCUS_COLUMN_PENALTY = 2f

    /** 纵向邻接允许的最大水平偏移（相对较宽者宽度的倍数）：超过视为隔列，不跨列乱跳。 */
    private const val FOCUS_MAX_COLUMN_SPAN = 3f

    /** 同一行的判定：两个矩形垂直重叠 ≥ 较矮者高度的 [FOCUS_ROW_OVERLAP_RATIO]（50%）⇒ 视作同一行，不参与 ↑ / ↓ 邻接。 */
    private fun sameRow(from: FocusRect, c: FocusRect): Boolean {
        val overlap = minOf(from.bottom, c.bottom) - maxOf(from.top, c.top)
        val minHeight = minOf(from.height, c.height).coerceAtLeast(1f)
        return overlap > minHeight * FOCUS_ROW_OVERLAP_RATIO
    }

    /**
     * ↓ 几何邻接（上下换行）：候选中心必须在当前中心下方，且**与当前矩形垂直重叠 < 50%（同一行一律排除）**
     * ——同排卡片（哪怕菜名换行导致高度差几像素）绝不互相抢焦点，避免「两张卡之间来回跳」；
     * 得分 = 垂直中心距 + [FOCUS_COLUMN_PENALTY] × 水平中心距 → 同列优先；无候选返回 -1（调用方原地停住，不回绕）。
     */
    fun focusBelow(from: FocusRect, candidates: List<FocusRect>): Int {
        var best = -1
        var bestScore = Float.MAX_VALUE
        candidates.forEachIndexed { index, c ->
            if (sameRow(from, c)) return@forEachIndexed
            if (c.centerY <= from.centerY + 1f) return@forEachIndexed
            val dx = kotlin.math.abs(c.centerX - from.centerX)
            if (dx > maxOf(from.width, c.width) * FOCUS_MAX_COLUMN_SPAN) return@forEachIndexed
            val score = (c.centerY - from.centerY) + FOCUS_COLUMN_PENALTY * dx
            if (score < bestScore) {
                bestScore = score
                best = index
            }
        }
        return best
    }

    /** ↑ 几何邻接（与 [focusBelow] 对称）：同一行排除，只选中心在当前上方的候选，按同列优先；无候选返回 -1。 */
    fun focusUp(from: FocusRect, candidates: List<FocusRect>): Int {
        var best = -1
        var bestScore = Float.MAX_VALUE
        candidates.forEachIndexed { index, c ->
            if (sameRow(from, c)) return@forEachIndexed
            if (c.centerY >= from.centerY - 1f) return@forEachIndexed
            val dx = kotlin.math.abs(c.centerX - from.centerX)
            if (dx > maxOf(from.width, c.width) * FOCUS_MAX_COLUMN_SPAN) return@forEachIndexed
            val score = (from.centerY - c.centerY) + FOCUS_COLUMN_PENALTY * dx
            if (score < bestScore) {
                bestScore = score
                best = index
            }
        }
        return best
    }

    /**
     * → 几何邻接：只考虑中心在当前右侧、与当前行垂直重叠 ≥ 50%、且左缘间隙 ≤ [maxEdgeGap] 的候选；
     * 同一行里按间隙 + 垂直偏移取最近。无候选返回 -1。
     */
    fun focusRight(from: FocusRect, candidates: List<FocusRect>, maxEdgeGap: Float = FOCUS_EDGE_GAP_DP): Int {
        var best = -1
        var bestScore = Float.MAX_VALUE
        candidates.forEachIndexed { index, c ->
            if (c.centerX <= from.centerX + 1f) return@forEachIndexed
            val overlap = minOf(from.bottom, c.bottom) - maxOf(from.top, c.top)
            val minHeight = minOf(from.height, c.height).coerceAtLeast(1f)
            if (overlap < minHeight * FOCUS_ROW_OVERLAP_RATIO) return@forEachIndexed
            val gap = (c.left - from.right).coerceAtLeast(0f)
            if (gap > maxEdgeGap) return@forEachIndexed
            val dy = kotlin.math.abs(c.centerY - from.centerY)
            val score = gap + FOCUS_COLUMN_PENALTY * dy
            if (score < bestScore) {
                bestScore = score
                best = index
            }
        }
        return best
    }

    /** ← 几何邻接（与 [focusRight] 对称）：只选中心在当前左侧、同一行、间隙 ≤ [maxEdgeGap] 的最近候选；无候选返回 -1。 */
    fun focusLeft(from: FocusRect, candidates: List<FocusRect>, maxEdgeGap: Float = FOCUS_EDGE_GAP_DP): Int {
        var best = -1
        var bestScore = Float.MAX_VALUE
        candidates.forEachIndexed { index, c ->
            if (c.centerX >= from.centerX - 1f) return@forEachIndexed
            val overlap = minOf(from.bottom, c.bottom) - maxOf(from.top, c.top)
            val minHeight = minOf(from.height, c.height).coerceAtLeast(1f)
            if (overlap < minHeight * FOCUS_ROW_OVERLAP_RATIO) return@forEachIndexed
            val gap = (from.left - c.right).coerceAtLeast(0f)
            if (gap > maxEdgeGap) return@forEachIndexed
            val dy = kotlin.math.abs(c.centerY - from.centerY)
            val score = gap + FOCUS_COLUMN_PENALTY * dy
            if (score < bestScore) {
                bestScore = score
                best = index
            }
        }
        return best
    }

    // ---- 首页焦点 tag / 默认焦点 / 动态提示条 / 返回首页焦点同步（纯逻辑，可单测）----

    /** 首页焦点控件 tag（与 MainActivity 的视图注册表一一对应）。 */
    const val FOCUS_TAG_HERO_DETAIL = "hero_detail"
    const val FOCUS_TAG_HERO_SHUFFLE = "hero_shuffle"
    const val FOCUS_TAG_TABLE_PREFIX = "table:"
    const val FOCUS_TAG_TABLE_ACTION = "table-action"
    const val FOCUS_TAG_DISH_PREFIX = "dish:"
    const val FOCUS_TAG_TIP = "tip"
    const val FOCUS_TAG_NAV_PREFIX = "nav:"
    const val FOCUS_TAG_BANNER_PREFIX = "banner:"
    const val FOCUS_TAG_BANNER_UPDATE = "banner:update"
    const val FOCUS_TAG_BANNER_LATER = "banner:later"

    /** 顶栏导航 tag：`nav:recommend` / `nav:catalog` / `nav:favorites` / `nav:recent` / `nav:search` / `nav:settings`。 */
    fun navTag(key: String): String = FOCUS_TAG_NAV_PREFIX + key

    /** 内容行菜品卡 tag：`dish:<sceneKey>:<index>`。 */
    fun dishTag(sceneKey: String, index: Int): String = "$FOCUS_TAG_DISH_PREFIX$sceneKey:$index"

    /** 首页默认焦点 = Hero 主操作「看做法」（不在顶栏）。 */
    const val DEFAULT_FOCUS_TAG = FOCUS_TAG_HERO_DETAIL

    /**
     * 回到首页后的焦点目标（焦点必须与当前页面 = 推荐同步）：
     * - 焦点停在顶栏（如从分类 / 收藏 / 搜索返回时残留的 `nav:catalog`）→ 主内容默认焦点 `hero_detail`；
     * - 焦点丢失（null）→ 有上次内容区 tag 则回该内容项，否则回默认「看做法」；
     * - 焦点本来就在内容区 → 保持不动（从详情返回保留原焦点）。
     */
    fun restoreFocusTag(currentTag: String?, lastContentTag: String?): String = when {
        currentTag == null -> lastContentTag?.takeIf { isContentTag(it) } ?: DEFAULT_FOCUS_TAG
        currentTag.startsWith(FOCUS_TAG_NAV_PREFIX) -> DEFAULT_FOCUS_TAG
        currentTag.startsWith(FOCUS_TAG_BANNER_PREFIX) -> lastContentTag?.takeIf { isContentTag(it) } ?: DEFAULT_FOCUS_TAG
        else -> currentTag
    }

    /** 是否为主内容区的焦点 tag（顶栏 / 更新提示条不算）。 */
    fun isContentTag(tag: String): Boolean =
        !tag.startsWith(FOCUS_TAG_NAV_PREFIX) && !tag.startsWith(FOCUS_TAG_BANNER_PREFIX)

    /** 是否为首页焦点记忆的卡片/小技巧条目（排除路过动作按钮 hero_detail / hero_shuffle / table-action）。 */
    fun isMemoryCardTag(tag: String?): Boolean =
        tag != null && (
            tag.startsWith(FOCUS_TAG_DISH_PREFIX) ||
                tag.startsWith(FOCUS_TAG_TABLE_PREFIX) ||
                tag == FOCUS_TAG_TIP
            )

    /** 一桌菜横向行的行键（与场景行 `"dish:<sceneKey>"` 隔离，互不冲突）。 */
    const val ROW_KEY_TABLE = "table"

    /** 从菜品卡 tag（`dish:<sceneKey>:<index>`）提取场景 key；非菜品卡返回 null。 */
    fun rowKeyForDishTag(tag: String?): String? {
        if (tag == null || !tag.startsWith(FOCUS_TAG_DISH_PREFIX)) return null
        val rest = tag.removePrefix(FOCUS_TAG_DISH_PREFIX)
        val sep = rest.lastIndexOf(':')
        if (sep <= 0 || sep == rest.lastIndex) return null
        return rest.substring(0, sep)
    }

    /** 提取横向内容行（5 个场景行 + 一桌菜）的行键；非行内卡片（Hero / 顶栏 / 小技巧 / 动作按钮）返回 null。 */
    fun rowKeyForTag(tag: String?): String? = when {
        tag == null -> null
        tag.startsWith(FOCUS_TAG_DISH_PREFIX) -> rowKeyForDishTag(tag)?.let { "dish:$it" }
        tag.startsWith(FOCUS_TAG_TABLE_PREFIX) -> ROW_KEY_TABLE
        else -> null
    }

    /**
     * 首页横向内容行的会话级焦点记忆（纯逻辑，可单测）：
     * 记住每一行最后一次聚焦的卡片 tag；上下跨行或从「今日小技巧」↑ 返回某行时，
     * 优先回到该行上次记住的卡片，而不是几何最近列。
     * 与跨页面持久化的 `lastContentFocusTag` / `UserStore.focusMemory` 独立，互不干扰。
     */
    class RowFocusMemory {
        private val rowToTag = HashMap<String, String>()

        /** 记录一次焦点落点；非行内卡片 tag（如 Hero / 顶栏 / 小技巧 / 动作按钮）自动忽略。 */
        fun record(tag: String?) {
            val rowKey = rowKeyForTag(tag) ?: return
            if (tag != null) rowToTag[rowKey] = tag
        }

        /** 读取某行上次记住的卡片 tag（无记录返回 null）。 */
        fun rememberedTag(rowKey: String): String? = rowToTag[rowKey]

        /**
         * 上下跨行（或从「今日小技巧」↑ 返回最后一行）时解析目标卡片 tag：
         * 优先返回 [targetRowKey] 记住的合法卡片；无记忆或记住的卡片已不可用时才退回 [geometricTargetTag]。
         */
        fun resolveVerticalTarget(
            targetRowKey: String?,
            geometricTargetTag: String?,
            isValidTag: (String) -> Boolean,
        ): String? {
            val remembered = targetRowKey?.let { rowToTag[it] }
            if (remembered != null && isValidTag(remembered)) {
                return remembered
            }
            return geometricTargetTag?.takeIf(isValidTag)
        }

        fun clear() {
            rowToTag.clear()
        }

        fun snapshot(): Map<String, String> = rowToTag.toMap()
    }
}
