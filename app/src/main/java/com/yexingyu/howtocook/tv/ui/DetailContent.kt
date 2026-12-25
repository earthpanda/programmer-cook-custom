package com.yexingyu.howtocook.tv.ui

import com.yexingyu.howtocook.tv.data.Recipe
import com.yexingyu.howtocook.tv.logic.RecipeMeta
import com.yexingyu.howtocook.tv.logic.StepHighlighter

/** 详情页「原料（含份量）」里一行用量的种类：分组小标 / 普通用量 / 低权重说明。 */
enum class AmountKind { GROUP, ITEM, NOTE }

/** 一行用量：清洗后的文本 + 种类（纯数据，便于单测）。 */
data class AmountEntry(val text: String, val kind: AmountKind)

/** Hero 元信息一行里的图标种类：时间 / 难度 / 份量 / 热量（0.5.0 收敛 P1-2：图标 + 数值）。 */
enum class MetaIcon { TIME, DIFFICULTY, SERVINGS, CALORIES }

/** Hero 元信息一行里的一项：图标 + 数值文案。 */
data class MetaItem(val icon: MetaIcon, val text: String)

/** 原料行两列（0.5.0 收敛 P1-1）：左列食材名（左对齐）+ 右列用量（右对齐）；无用量时 [amount] 为空串。 */
data class IngredientColumns(val name: String, val amount: String)

/** vc28「宋韵食帖」事实条数据（时间 / 难度星 / 热量；无数据项为 null，不写「时长未知」）。 */
data class RecipeFacts(val time: String?, val stars: String?, val calories: Int?)

/** vc28 详情标题行右端的分类水彩小景（对应 `res/drawable-nodpi/ic_cat_<key>.png`）。 */
enum class CategoryScene(val key: String) {
    HUNCAI("huncai"),
    SUCAI("sucai"),
    TANGZHOU("tangzhou"),
    ZAOCAN("zaocan"),
    ZHUSHI("zhushi"),
    SHUICHAN("shuichan"),
    TIANPIN("tianpin"),
    YINLIAO("yinliao"),
    JIANGLIAO("jiangliao"),
    BANJIAYOU("banjiayou"),
}

/**
 * 详情页当前焦点所在区域（0.5.0-dev §11.5 / §11.6；vc20d 去掉底部「小技巧」行）：
 * 底部提示条随焦点切换文案；向下焦点链为 动作行 → 操作步骤栏（stepsAnchor 锚点）。
 */
enum class DetailFocusArea { BACK, TONIGHT, FAVORITE, INGREDIENTS, STEPS }

/**
 * 详情页（0.5.0 精简 · 原料 + 操作步骤）的纯文案 / 清洗助手（无 Android 依赖，JVM 单测可直接跑）：
 * - 面包屑 `荤菜 › 宫保鸡丁`；
 * - Hero 元信息行 `荤菜 · 约 90 分钟 · 难度 ★★★★ · 约 1790 大卡（估算）`（分项取值沿用 [RecipeMeta]）；
 * - 2 行简介 / 原料 / 步骤等展示文本统一走 [cleanInline]（去反引号、标题井号、Markdown 链接与强调）；
 * - Hero 元信息一行（图标 + 数值：时间 / 难度 / 份量 / 热量，[metaItems] / [servingValue]）；时间只用现有
 *   `estimatedMinutes`，不编造分项时间；
 * - 原料标题旁的份量提示 [servingHint]、用量行 [amountEntries] 与「合并两层」后的左卡原料行 [mergedIngredientRows]、
 *   两列对齐拆分 [ingredientColumns]；
 * - 右卡标题 `操作步骤 · 共 N 步`（[stepTitle]）+ `附注 M 条`（[stepNoteTag]）、当前步骤游标 [activeStepIndex]、
 *   工具行 [toolLine]；
 * - 按钮文案（今晚菜单切换 / 收藏切换）；
 * - 向下焦点链 [downFocusChain] 与随焦点变化的底部提示条 [hintsFor]（0.5.0-dev §11.5 / §11.6）。
 */
object DetailContent {

    const val BACK_LABEL = "‹ 返回"
    const val TONIGHT_ADD = "加入今晚菜单"
    const val TONIGHT_ADDED = "✓ 已在今晚菜单"
    const val FAVORITE_ADD = "收藏"
    const val FAVORITE_ADDED = "已收藏"

    /** vc28「宋韵食帖」详情文案常量。 */
    const val FOLIO_PREFIX = "食帖 · 第"
    const val FOLIO_SUFFIX = "帖"
    const val COLUMN_INGREDIENTS = "必备原料"
    const val COLUMN_STEPS = "操作步骤"
    const val ORDINAL_ONE = "壹"
    const val ORDINAL_TWO = "贰"
    const val OPTIONAL_LABEL = "可额外"
    const val SECTION_NOTES = "附加内容"

    // ---- vc30 Hero 菜名自适应缩号（QA-VC28-11）----

    /** 菜名基准字号 52 设计 sp（Noto Serif SC 700）、下限 34 设计 sp、逐级步长 0.5 设计 sp、字距 0.06 em。 */
    const val TITLE_BASE_SP = 52f
    const val TITLE_MIN_SP = 34f
    const val TITLE_SHRINK_STEP_SP = 0.5f
    const val TITLE_LETTER_SPACING = 0.06f

    /** 菜名单行可用宽 430 设计 dp（标题行：菜名 + 25dp 印章 + 52dp 分类小景 + 弹簧，不挤掉印章 / 小景）。 */
    const val TITLE_MAX_WIDTH_DP = 430f

    /** 缩号余量 4 设计 dp：防字形 advance 舍入 / 回退字体贴边被椭圆化（430 → 实际按 ≤426 排）。 */
    const val TITLE_FIT_SAFETY_DP = 4f

    /**
     * vc30 Hero 菜名单行宽度粗估（设计 dp）：全角 / 中文 1.0em、拉丁与数字 0.56em、空格 0.28em、`·` 0.4em、其余 0.6em；
     * 字距按每个字符计（Android 在末字后同样附加 letterSpacing，按 n 计更保守；与首页 [HomeContent.textWidthDp] 同口径）。
     */
    fun titleWidthDp(name: String, sp: Float): Float {
        var em = 0f
        for (ch in name) {
            em += when {
                ch == ' ' -> 0.28f
                ch == '·' -> 0.4f
                ch in '0'..'9' || ch in 'a'..'z' || ch in 'A'..'Z' -> 0.56f
                ch.code >= 0x2E80 -> 1f
                else -> 0.6f
            }
        }
        return em * sp + name.length * TITLE_LETTER_SPACING * sp
    }

    /**
     * vc30 Hero 菜名自适应字号（QA-VC28-11，照首页 [HomeContent.cardNameSp] 思路做 detail 版）：
     * 从 52 设计 sp 起逐 0.5 设计 sp 往下缩，直到预估宽度 ≤ [maxWidthDesign] − [TITLE_FIT_SAFETY_DP]；
     * 下限 34 设计 sp。374 道离线数据最长 10 字中文菜名（3 道）缩到 40 设计 sp 即可完整单行显示、不出现「…」；
     * 只有缩到下限仍放不下（约 >12 字）时才由 TextView 的 `maxLines = 1 + ellipsize = END` 兜底。
     */
    fun titleSpFor(name: String, maxWidthDesign: Float = TITLE_MAX_WIDTH_DP): Float {
        if (name.isEmpty() || maxWidthDesign <= 0f) return TITLE_BASE_SP
        val fitWidth = maxWidthDesign - TITLE_FIT_SAFETY_DP
        var sp = TITLE_BASE_SP
        while (sp > TITLE_MIN_SP && titleWidthDp(name, sp) > fitWidth) {
            sp = (sp - TITLE_SHRINK_STEP_SP).coerceAtLeast(TITLE_MIN_SP)
        }
        return sp
    }

    /** 事实条数据：时间（无 estimatedMinutes → null，不写「时长未知」）/ 难度星 / 热量（0 → null）。 */
    fun facts(recipe: Recipe): RecipeFacts {
        val minutes = recipe.estimatedMinutes
        val time = if (minutes != null && minutes > 0) RecipeMeta.durationText(minutes) else null
        val stars = if (recipe.difficulty > 0) RecipeMeta.stars(recipe.difficulty) else null
        val calories = if (recipe.calories > 0) recipe.calories else null
        return RecipeFacts(time, stars, calories)
    }

    /** 帖号（「食帖 · 第 N 帖」的稳定数字 1..374，按 uid 确定性取模，同一道菜永远同一号）。 */
    fun folioNumber(recipe: Recipe): Int = (recipe.uid.hashCode() and Int.MAX_VALUE) % 374 + 1

    /** 页眉右侧帖号文案：`食帖 · 第 N 帖`。 */
    fun folioText(recipe: Recipe): String = "$FOLIO_PREFIX ${folioNumber(recipe)} $FOLIO_SUFFIX"

    /** 分类水彩小景（按 category key / 中文分类名映射；未知回落 [CategoryScene.HUNCAI]）。 */
    fun categoryScene(recipe: Recipe): CategoryScene {
        when (recipe.category.trim().lowercase()) {
            "meat_dish" -> return CategoryScene.HUNCAI
            "vegetable_dish" -> return CategoryScene.SUCAI
            "aquatic" -> return CategoryScene.SHUICHAN
            "breakfast" -> return CategoryScene.ZAOCAN
            "staple" -> return CategoryScene.ZHUSHI
            "semi-finished" -> return CategoryScene.BANJIAYOU
            "soup" -> return CategoryScene.TANGZHOU
            "drink" -> return CategoryScene.YINLIAO
            "condiment" -> return CategoryScene.JIANGLIAO
            "dessert" -> return CategoryScene.TIANPIN
        }
        val name = recipe.categoryName.trim()
        return when {
            name.contains("水产") || name.contains("鱼") -> CategoryScene.SHUICHAN
            name.contains("素") -> CategoryScene.SUCAI
            name.contains("汤") || name.contains("粥") -> CategoryScene.TANGZHOU
            name.contains("早餐") -> CategoryScene.ZAOCAN
            name.contains("主食") -> CategoryScene.ZHUSHI
            name.contains("甜品") || name.contains("甜点") -> CategoryScene.TIANPIN
            name.contains("饮") || name.contains("饮料") -> CategoryScene.YINLIAO
            name.contains("酱") || name.contains("调料") -> CategoryScene.JIANGLIAO
            name.contains("半成品") -> CategoryScene.BANJIAYOU
            else -> CategoryScene.HUNCAI
        }
    }

    /** 封面下小字图注左侧：`菜名 · 分类`。 */
    fun photoCaptionLeft(recipe: Recipe): String =
        listOf(recipe.name.trim(), recipe.categoryName.trim()).filter { it.isNotEmpty() }.joinToString(" · ")

    /** 封面下小字图注右侧：`共 N 步 · 约 X 分钟`（无时长只写步数；无步骤只写时长；都没有 → 空串）。 */
    fun photoCaptionRight(recipe: Recipe): String {
        val parts = ArrayList<String>(2)
        val steps = recipe.steps.flat.size
        if (steps > 0) parts += "共 $steps 步"
        val minutes = recipe.estimatedMinutes
        if (minutes != null && minutes > 0) parts += RecipeMeta.durationText(minutes)
        return parts.joinToString(" · ")
    }

    /** 可选（「可额外」）食材名：来自 `ingredients[]` 里 `type == "optional"` 的组。 */
    fun optionalIngredientNames(recipe: Recipe): List<String> =
        recipe.ingredients
            .filter { it.type == "optional" }
            .flatMap { it.items }
            .map { cleanInline(it) }
            .filter { it.isNotEmpty() }

    /** 某条原料行是否属于「可额外」（文本里含可选食材名）。 */
    fun isOptionalIngredient(text: String, optionalNames: List<String>): Boolean {
        val t = text.trim()
        if (t.isEmpty()) return false
        return optionalNames.any { t.contains(it) }
    }

    /**
     * 「壹｜必备原料　共 N 项」的 N：展示用的原料行数 = 必需 ITEM 行数 +（存在可选食材时合并成的一行「可额外」+1）。
     * 与 UI 渲染一致（稳定、可单测）。
     */
    fun ingredientCount(recipe: Recipe): Int {
        val rows = mergedIngredientRows(recipe, amountEntries(recipe))
        val optionalNames = optionalIngredientNames(recipe)
        var count = 0
        var hasOptional = false
        rows.forEach { entry ->
            if (entry.kind == AmountKind.ITEM) {
                if (isOptionalIngredient(entry.text, optionalNames)) hasOptional = true else count++
            }
        }
        return count + if (hasOptional) 1 else 0
    }

    /** 左栏标题右侧辅助：`共 N 项`（0 项时也显示 `共 0 项`）。 */
    fun ingredientsAux(recipe: Recipe): String = "共 ${ingredientCount(recipe)} 项"

    /**
     * vc29 左栏底部「尾注」（QA-VC28-03）：短原料菜在等高两栏里下方大片空白 → 左栏底放一条收尾细线 + 尾注
     * `共 N 项 · 按人数换算`（用 weight 弹簧钉在栏底，与右栏滚到底最后一步的底部 32dp 安全线同一基线）。
     */
    fun ingredientsTail(recipe: Recipe): String = "共 ${ingredientCount(recipe)} 项 · 按人数换算"

    /** 右栏标题右侧辅助：`共 N 步 · 附注 M 条`（沿用 [stepCountLine]）。 */
    fun stepsAux(recipe: Recipe): String = stepCountLine(recipe)

    /**
     * 左栏底部引文（如有）：优先取原料区第一条说明性 NOTE（如红烧鱼的「鱼 建议新手…不然鱼背上容易夹生」），
     * 没有则取第一条附加内容；都没有 → null（引文块不占位）。
     */
    fun quoteText(recipe: Recipe): String? {
        // 1) 用量区的说明性 NOTE（直接看 amountEntries：食材行回退到名称列表时，长说明仍可作为引文）
        amountEntries(recipe).asSequence()
            .filter { it.kind == AmountKind.NOTE }
            .map { normalizeQuote(it.text) }
            .firstOrNull { isQuoteCandidate(it) }
            ?.let { return it }
        // 2) 附加内容（清洗后）里第一条合格条目
        return rawNoteItems(recipe).asSequence()
            .map { normalizeQuote(it) }
            .firstOrNull { isQuoteCandidate(it) }
    }

    /** 面包屑（vc28）：`分类 · 菜名`（分类名缺失时只显示菜名）。 */
    fun crumb(recipe: Recipe): String {
        val category = recipe.categoryName.trim()
        val name = recipe.name.trim()
        return if (category.isEmpty()) name else "$category · $name"
    }

    /** Hero 元信息行：`分类 · 时长 · 难度 ★★ · 约 N 大卡（估算）`（缺失项自动省略，时长缺失写「时长未知」）。 */
    fun metaLine(recipe: Recipe): String {
        val parts = ArrayList<String>(4)
        val category = recipe.categoryName.trim()
        if (category.isNotEmpty()) parts += category
        parts += RecipeMeta.durationText(recipe.estimatedMinutes)
        if (recipe.difficulty > 0) parts += "难度 ${RecipeMeta.stars(recipe.difficulty)}"
        val calories = RecipeMeta.caloriesText(recipe.calories)
        if (calories.isNotEmpty()) parts += calories
        return parts.joinToString(" · ")
    }

    /**
     * Hero 元信息一行（0.5.0 收敛 P1-2）：`图标 + 数值`，依次为 时间 / 难度 / 份量 / 热量（**有数据才出项**）。
     * - 时间（P1-3 / vc19 P0-3）：`Recipe` 里没有分项时间字段 → 只用现有 `estimatedMinutes` 显示「约 N 分钟 / 约 H 小时」
     *   （沿用 [RecipeMeta.durationText]）；**没有时长数据（null / ≤ 0）时整项隐藏**，不写「时长未知」、不编造分项列；
     * - 难度：`难度 ★★★`（`difficulty <= 0` 时省略）；
     * - 份量：`[servingValue]`（`N 人份` 或 ≤ 8 字的份量标签；过长只在「必备原料」标题旁显示）；
     * - 热量：`约 N 大卡（估算）`（`calories <= 0` 时省略）。
     */
    fun metaItems(recipe: Recipe): List<MetaItem> {
        val items = ArrayList<MetaItem>(4)
        val minutes = recipe.estimatedMinutes
        if (minutes != null && minutes > 0) {
            items += MetaItem(MetaIcon.TIME, RecipeMeta.durationText(minutes))
        }
        if (recipe.difficulty > 0) {
            items += MetaItem(MetaIcon.DIFFICULTY, "难度 " + RecipeMeta.stars(recipe.difficulty))
        }
        servingValue(recipe)?.let { items += MetaItem(MetaIcon.SERVINGS, it) }
        val calories = RecipeMeta.caloriesText(recipe.calories)
        if (calories.isNotEmpty()) items += MetaItem(MetaIcon.CALORIES, calories)
        return items
    }

    /**
     * Hero 元信息里的份量数值：`calculation.baseServings > 0` → `N 人份`；否则取 [servingHint]，长度 ≤ 8 才进元信息
     * （更长的份量说明只放在「必备原料」标题旁，避免元信息一行被撑爆）；都没有 → null（省略该项）。
     */
    fun servingValue(recipe: Recipe): String? {
        val base = recipe.calculation.baseServings
        if (base != null && base > 0) return "$base 人份"
        val hint = servingHint(recipe) ?: return null
        return if (hint.length <= META_SERVING_MAX_CHARS) hint else null
    }

    /** 元信息里份量标签的最大长度（超过只留在「必备原料」标题旁）。 */
    const val META_SERVING_MAX_CHARS = 8

    /** 右卡标题：`操作步骤 · 共 N 步`（没有步骤时只写 `操作步骤`）。 */
    fun stepTitle(recipe: Recipe): String {
        val steps = recipe.steps.flat.size
        return if (steps > 0) "操作步骤 · 共 $steps 步" else "操作步骤"
    }

    /** 右卡标题右侧的附注计数：`附注 M 条`（无附注 → 空串，不显示）。 */
    fun stepNoteTag(recipe: Recipe): String {
        val notes = noteItems(recipe).size
        return if (notes > 0) "附注 $notes 条" else ""
    }

    /** 原料行里「数量」的起点（阿拉伯数字，或中文数字 + 量词，如 `四五瓣`、`一两根`）。 */
    private val QUANTITY_START_REGEX = Regex(
        """\d|[零一二两三四五六七八九十半几]+(?:个|根|颗|瓣|片|只|支|条|块|勺|把|杯|斤|两|张|段|粒|滴|份|克|千克|毫升)""",
    )

    /**
     * 原料行拆成两列（0.5.0 收敛 P1-1：左列食材名 / 右列用量）：
     * - `鸡翅 10 ～ 12 只` → `鸡翅` | `10 ～ 12 只`；
     * - `手枪腿 = 1 支（约 350g）` → `手枪腿` | `1 支（约 350g）`；
     * - `盐、糖 5g` → `盐、糖` | `5g`；
     * - `大蒜四五瓣、小米辣一两根` → `大蒜` | `四五瓣、小米辣一两根`；
     * - `小葱挽成结`（无数量）→ `小葱挽成结` | ``（右列留空，左列独占一行）。
     */
    fun ingredientColumns(text: String): IngredientColumns {
        val t = text.trim()
        if (t.isEmpty()) return IngredientColumns("", "")
        val match = QUANTITY_START_REGEX.find(t)
        if (match == null) {
            // vc32 G-15f：无阿拉伯 / 中文数字量词的用量（如「老抽 半汤匙」「白糖 半汤匙」「桂皮 一小片」）
            // 按首个空白拆成「名称 | 用量」，与数字用量同走两列右对齐；非用量尾巴（如「白糖 or 冰糖」）保持整行名称。
            val ws = t.indexOfFirst { it.isWhitespace() }
            if (ws > 0) {
                val name = normalizeIngredientName(t.substring(0, ws))
                val amount = t.substring(ws).trim()
                if (name.isNotEmpty() && amount.isNotEmpty() && FALLBACK_AMOUNT_REGEX.containsMatchIn(amount)) {
                    return IngredientColumns(name, amount)
                }
            }
            return IngredientColumns(t, "")
        }
        val rawName = t.substring(0, match.range.first)
        val name = normalizeIngredientName(rawName)
        if (name.isEmpty()) return IngredientColumns(t, "")
        val amount = t.substring(match.range.first).trim()
        return IngredientColumns(name, amount)
    }

    /** 原料名称规范化：去两端空白与尾部的分隔符（`：: = ≈ 约 、 - —`）。 */
    private fun normalizeIngredientName(raw: String): String =
        raw.trim().trimEnd('：', ':', '=', '≈', '约', '、', '-', '—', ' ').trim()

    /** vc32 G-15f：无数字用量行的尾巴判定（中文数字 / 分数 / 适量 / 少许 / 足量 / 约…）。 */
    private val FALLBACK_AMOUNT_REGEX = Regex(
        """^(?:\d|[零一二两三四五六七八九十半几]+|[¼½¾⅛⅜⅝⅞]|适量|少许|足量|少量|若干|一些|约)""",
    )

    /**
     * 当前步骤游标（0.5.0 收敛 P0-3）：按各步骤行在内容坐标里的顶边 [rowTops] 与阅读区滚动量 [scrollY]，
     * 取「最靠顶（顶边 ≤ scrollY 的最后一个）」步骤；还没滚过第一步时取第 0 步；空列表 → -1；
     * 所有顶边相同（布局尚未完成）→ 0（不误亮最后一步）。
     */
    fun activeStepIndex(rowTops: List<Int>, scrollY: Int): Int {
        if (rowTops.isEmpty()) return -1
        if (rowTops.distinct().size == 1) return 0
        var active = 0
        for (i in rowTops.indices) {
            if (rowTops[i] <= scrollY) active = i else break
        }
        return active
    }

    /**
     * vc32 G-01：当前步高亮索引——**只有步骤栏获焦**（stepsAnchor / 步骤浏览中才启用）；
     * 未聚焦时恒为 -1（首屏默认焦点在「加入今晚菜单」时不再罩住步骤 1）。
     */
    fun highlightedStepIndex(rowTops: List<Int>, scrollY: Int, stepsFocused: Boolean): Int =
        if (!stepsFocused) -1 else activeStepIndex(rowTops, scrollY)

    /** Hero 简介（压成单段，交给 TextView 限 2 行省略）。 */
    fun summary(recipe: Recipe): String = collapse(StepHighlighter.stripMarkdown(stripCodeMarks(recipe.summary)))

    /** 「加入今晚菜单」切换按钮文案：已加入 → 白字 + 小对勾。 */
    fun tonightLabel(inMenu: Boolean): String = if (inMenu) TONIGHT_ADDED else TONIGHT_ADD

    /** 收藏切换按钮文案。 */
    fun favoriteLabel(favorite: Boolean): String = if (favorite) FAVORITE_ADDED else FAVORITE_ADD

    /**
     * 向下焦点链（vc20d：底部「小技巧」行已删除）：默认焦点「加入今晚菜单」→ 操作步骤栏（`stepsAnchor` 锚点，
     * ↑↓ 滚动步骤区、整栏焦点环）；步骤区滚到底即停住（不再跳到任何行），滚到顶 ↑ 回动作行。
     */
    fun downFocusChain(): List<DetailFocusArea> =
        listOf(DetailFocusArea.TONIGHT, DetailFocusArea.STEPS)

    /**
     * 底部提示条随当前焦点变化的 `(键, 说明)` 列表（纯函数，便于单测）：
     * - 默认焦点在「加入今晚菜单」时只写 OK 的真实动作（`OK 加入今晚菜单` / 已加入时 `OK 移出今晚菜单`），
     *   不写「加入今晚菜单 · 收藏」这类会误导的合并文案；
     * - 「收藏」/ 两栏阅读区 / 返回各有对应动作（`OK 收藏`、`方向键 滚动步骤` 等；vc25 起旧来源入口已删）。
     */
    fun hintsFor(
        area: DetailFocusArea,
        inTonightMenu: Boolean = false,
        favorite: Boolean = false,
    ): List<Pair<String, String>> = when (area) {
        DetailFocusArea.BACK -> listOf(
            "OK" to "返回",
            "▼" to "加入今晚菜单",
        )
        DetailFocusArea.TONIGHT -> listOf(
            "OK" to if (inTonightMenu) "移出今晚菜单" else "加入今晚菜单",
            "◀▶" to "切换按钮",
            "▼" to "阅读步骤",
            "BACK" to "返回",
        )
        DetailFocusArea.FAVORITE -> listOf(
            "OK" to if (favorite) "取消收藏" else "收藏",
            "◀▶" to "切换按钮",
            "▼" to "阅读步骤",
            "BACK" to "返回",
        )
        DetailFocusArea.INGREDIENTS -> listOf(
            "方向键" to "滚动原料",
            "▶" to "阅读步骤",
            "BACK" to "返回",
        )
        DetailFocusArea.STEPS -> listOf(
            "方向键" to "滚动步骤",
            "◀" to "看原料",
            "BACK" to "返回",
        )
    }

    /**
     * 原料标题旁的份量 / 人数提示（0.5.0：份量写在原料标题旁，不再单独做「计算」大段）：
     * 1) `calculation.servingHint` 非空优先（如「一份正好够 2 个人吃」）；
     * 2) 否则 `calculation.rawLines` 首行若是「…：」形式的份量标签（如「每份：」「按照 1 人的份量：」）取其标签；
     * 3) 否则用 `calculation.baseServings`（1 →「1 人份」，N →「N 人份」）；
     * 4) 都没有 → null（标题旁不显示）。
     */
    fun servingHint(recipe: Recipe): String? {
        val calc = recipe.calculation
        val hint = cleanInline(calc.servingHint.orEmpty()).trim().trimEnd('：', ':').trim()
        if (hint.isNotEmpty()) return hint
        val first = calc.rawLines.firstOrNull { it.isNotBlank() }?.let { cleanInline(it).trim() }
        if (first != null && (first.endsWith("：") || first.endsWith(":"))) {
            val label = first.trimEnd('：', ':').trim()
            if (label.isNotEmpty() && label.length <= 16) return label
        }
        val base = calc.baseServings
        return if (base != null && base > 0) "$base 人份" else null
    }

    /**
     * 「原料（含份量）」块内的用量行（来自 `calculation.rawLines`，去掉已作为份量标签展示的首行）：
     * - 以「：」结尾的短句 → [AmountKind.GROUP]（配料分组小标）；
     * - 长句（> 26 字）或以「。」结尾的说明 → [AmountKind.NOTE]（低权重说明）；
     * - 含数量 / 计量单位 → [AmountKind.ITEM]（用量行，如 `土豆 2 个`、`熟花生 = 150g`）；
     * - 其余短句（如 `调一个灵魂料汁儿`）→ [AmountKind.GROUP]。
     */
    fun amountEntries(recipe: Recipe): List<AmountEntry> {
        val raw = recipe.calculation.rawLines.map { cleanInline(it).trim() }.filter { it.isNotEmpty() }
        if (raw.isEmpty()) return emptyList()
        val hint = servingHint(recipe)
        val firstIsServingLabel = (raw.first().endsWith("：") || raw.first().endsWith(":")) &&
            hint != null && raw.first().trimEnd('：', ':').trim() == hint
        val lines = if (firstIsServingLabel) raw.drop(1) else raw
        return lines.map { text ->
            val kind = when {
                text.endsWith("：") || text.endsWith(":") -> AmountKind.GROUP
                text.length > 26 || text.endsWith("。") -> AmountKind.NOTE
                QUANTITY_REGEX.containsMatchIn(text) -> AmountKind.ITEM
                else -> AmountKind.GROUP
            }
            AmountEntry(text, kind)
        }
    }

    private val QUANTITY_REGEX = Regex(
        "\\d|半|适量|少许|克|千克|毫升|升|g|ml|kg|个|根|颗|瓣|片|只|支|条|块|勺|把|杯|斤|两|张|段|粒|滴|份",
    )

    /** 左卡「必备原料」的食材名列表（`ingredients[]` 去掉 type=="tool" 的工具组，清洗后非空）。 */
    fun ingredientNames(recipe: Recipe): List<String> =
        recipe.ingredients
            .filter { it.type != "tool" }
            .flatMap { it.items }
            .map { cleanInline(it) }
            .filter { it.isNotEmpty() }

    /**
     * 工具列表：上游 118 道菜的 `ingredients[]` 已含 type=="tool" 的工具组（内容与 `tools[]` 一致），
     * 优先取工具组，否则取 `tools[]`（两者都为空则返回空列表）。
     */
    fun toolItems(recipe: Recipe): List<String> {
        val fromGroups = recipe.ingredients.filter { it.type == "tool" }.flatMap { it.items }
        val raw = if (fromGroups.isNotEmpty()) fromGroups else recipe.tools
        return raw.map { cleanInline(it) }.filter { it.isNotEmpty() }
    }

    /** 左卡末尾一行低权重工具提示：`工具：锅 · 铲`（没有工具 → 空串，不占一行）。 */
    fun toolLine(recipe: Recipe): String {
        val tools = toolItems(recipe)
        return if (tools.isEmpty()) "" else "工具：" + tools.joinToString(" · ")
    }

    /**
     * 左卡「必备原料」实际渲染的行（0.5.0 §6 #12「合并两层列表」，食材名 + 克数一体）：
     * 1) [amountEntries] 里有 ITEM 行 → 以用量行为主：ITEM 原样保留；GROUP 若其实是某条食材（如 `小葱挽成结`）
     *    升级为 ITEM（同白字正文），否则作为低权重分组小标；NOTE 保持低权重说明；
     * 2) 一条 ITEM 都没有 → 回退到 [ingredientNames] 的食材名列表（每条都是 ITEM）。
     * 不再单独渲染 recipe.ingredients 的食材名列表（与用量重复），也不再做单独的计算段。
     */
    fun ingredientRows(recipe: Recipe): List<AmountEntry> = mergedIngredientRows(recipe, amountEntries(recipe))

    /** [ingredientRows] 的显式版本：由调用方传入已经算好的 [entries]（= `amountEntries(recipe)`）。 */
    fun mergedIngredientRows(recipe: Recipe, entries: List<AmountEntry>): List<AmountEntry> {
        val names = ingredientNames(recipe)
        if (entries.none { it.kind == AmountKind.ITEM }) {
            return names.map { AmountEntry(it, AmountKind.ITEM) }
        }
        return entries.map { entry ->
            if (entry.kind == AmountKind.GROUP && isIngredientEntry(entry.text, names)) {
                AmountEntry(entry.text, AmountKind.ITEM)
            } else {
                entry
            }
        }
    }

    /** 分组小标是否其实是一条食材（文本里含某个食材名，或其本身就是某个食材名；不含「：」结尾的分组小标）。 */
    private fun isIngredientEntry(text: String, names: List<String>): Boolean {
        val t = text.trim()
        if (t.isEmpty() || t.endsWith("：") || t.endsWith(":")) return false
        return names.any { name -> t.contains(name) || name.contains(t) }
    }

    /**
     * 附加内容清洗（vc32 G-12）：去 markdown、丢弃「参考资料…」类整行与含「参考资料」的条目、清掉明显装饰 emoji；
     * 不排除引文候选（内部候选池，供 [quoteText] 与 [noteItems] 复用）。
     */
    private fun rawNoteItems(recipe: Recipe): List<String> {
        if (!recipe.additional.hasContent) return emptyList()
        return recipe.additional.items
            .map { cleanInline(it) }
            .filter { it.isNotEmpty() }
            .filter { !it.contains("参考资料") && !REFERENCE_LINE_REGEX.containsMatchIn(it) }
            .map { normalizeQuote(it) }
            .filter { it.isNotEmpty() }
    }

    /**
     * 附加内容（右栏「附加内容」+ 右卡标题旁的「附注 M 条」）：清洗后的非空条目，
     * 且**排除已选为左栏引文的条目**（vc32 G-12：同一句不在左右两栏重复出现）。
     */
    fun noteItems(recipe: Recipe): List<String> {
        val quote = quoteText(recipe)
        return rawNoteItems(recipe).filter { quote == null || it != quote }
    }

    /** 右卡标题右侧的计数：`共 7 步 · 附注 3 条`（无附注只写步数；没有步骤 → 空串不显示）。 */
    fun stepCountLine(recipe: Recipe): String {
        val steps = recipe.steps.flat.size
        if (steps <= 0) return ""
        val notes = noteItems(recipe).size
        return if (notes > 0) "共 $steps 步 · 附注 $notes 条" else "共 $steps 步"
    }

    // ---- vc32 G-12：左栏引文过滤 / 附加内容清洗 ----

    /** 引文最少字数（少于 8 字的短标 / 小标题不作引文）。 */
    const val QUOTE_MIN_CHARS = 8

    /** 引文禁用关键词：参考资料 / 参考 / 来源 / 链接 / 关键参数（小标或出处信息不作引文）。 */
    private val QUOTE_BANNED_KEYWORDS = listOf("参考资料", "参考", "来源", "链接", "关键参数")

    /** 附加内容里「参考资料… / 参考来源… / 来源… / 链接…」整行（vc32 G-12 直接整行丢弃）。 */
    private val REFERENCE_LINE_REGEX = Regex("""^(参考资料|参考来源|参考|来源|链接)\s*[:：]?""")

    /**
     * 明显装饰 emoji：增补平面彩色 emoji（代理对）、杂项符号 / 装饰符号（☀-➿、⭐ 区）、
     * 变体选择符 FE0F 与零宽连接符 ZWJ。只清装饰 emoji，不动中文 / 数字 / 标点 / 单位。
     */
    private val DECORATIVE_EMOJI_REGEX = Regex(
        "[\\uD83C-\\uD83E][\\uDC00-\\uDFFF]|[\\u2600-\\u27BF\\u2B00-\\u2BFF]|\\uFE0F|\\u200D",
    )

    /** 去掉明显装饰性 emoji。 */
    fun stripDecorativeEmoji(raw: String): String = DECORATIVE_EMOJI_REGEX.replace(raw, "")

    /** 文本里是否还含装饰性 emoji（单测用）。 */
    fun containsDecorativeEmoji(text: String): Boolean = DECORATIVE_EMOJI_REGEX.containsMatchIn(text)

    /** 引文规范化（去装饰 emoji + 去两端空白；换行 / 多余空白已由 [cleanInline] 折叠）。 */
    fun normalizeQuote(raw: String): String = stripDecorativeEmoji(raw).trim()

    /** 引文候选是否合格：≥ [QUOTE_MIN_CHARS] 字、不以冒号 /「：」结尾、不含禁用关键词。 */
    fun isQuoteCandidate(raw: String): Boolean {
        val t = raw.trim()
        if (t.length < QUOTE_MIN_CHARS) return false
        if (t.endsWith("：") || t.endsWith(":")) return false
        if (QUOTE_BANNED_KEYWORDS.any { t.contains(it) }) return false
        return true
    }

    /** 去行内代码反引号（保留其余原文，强调 / 链接交给 [StepHighlighter] / [StepSpans]）。 */
    fun stripCodeMarks(raw: String): String = raw.replace("`", "")

    /** 单段纯文本清洗：去反引号 / 标题井号 / Markdown 链接与强调，折叠空白与换行。 */
    fun cleanInline(raw: String): String = collapse(
        StepHighlighter.stripMarkdown(
            stripCodeMarks(raw).replace(Regex("(?m)^\\s*#{1,6}\\s*"), ""),
        ),
    )

    private fun collapse(text: String): String = text.replace(Regex("\\s+"), " ").trim()
}
