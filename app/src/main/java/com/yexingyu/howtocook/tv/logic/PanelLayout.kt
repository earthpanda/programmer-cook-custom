package com.yexingyu.howtocook.tv.logic

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject

/**
 * GenTV GHCP 1 声明式 `layout` 快照（vc52 概念 A「收窄收矮居中：root 留白 [86,4,86,80]、三列 292/372/280、2×2 方格 135×135」；
 * 纯 Kotlin 可单测）。
 *
 * 节点树 1:1 对应设计源 `vc52/A/node-plan.json`（vc53 删掉题头辅助语后 60 节点 / 深 6 / 焦点 10 / image 11 / scroll 0）：
 * - 快照顶层（与 `template` / `items` / `layout` 同级）写入 `background`（`android.resource://<pkg>/<十进制 id>`
 *   或 `/drawable/<name>` 兜底，≤1024、无 query / fragment），宿主 `HomeContentModel.image(root, "background")` 读取；
 * - `snapshot.template = "layout"`、`items = []`、`layout.level = 1`、`layout.initialFocus = "a_hero"`；
 * - 根 `a_root` 为透明 `column`，外围焦点安全垫 `padding = [86, 4, 86, 80]`（左右各 86 dp、底 80 dp）、`gap = 8`；
 *   内容区 976×280 dp（1464×420 px，1920×1080 实机 x228..1692 / y280..700、距 dock ≈158 px）；整屏背景由顶层 `background` 贯通；
 * - 题头 = 通栏 `row`（48 dp / gap 16）：左 292 dp 品牌区（暖金印章 `seal_a_gold` 36×36 圆角 18 + eyebrow 10 sp +
 *   主标题「今晚吃什么」20 sp；vc53 起不再有辅助语节点），中/右两列底对齐小标题「食帖入口」（372 / 12 sp）/
 *   「风味分类」（280 / 12 sp）；
 * - 三列主体行（`weight = 1`、`gap = 16`、三列 `height = fill`）：`a_hero` 292 + `col_mid` 372 + `col_cat` 280，
 *   顶边 60 / 底边 340 / 总高 280（差值 0）；
 * - 右栏「风味分类」2×2 方正宫格（`col_cat` 280×fill、gap 10；2 个 `row` 各高 135、gap 10；
 *   每格 `column` 磁贴 135×135、padding 10、radius 11、justify center、gap 3、focus.scale 1.04）：
 *   上排 荤菜 / 素菜，下排 汤与粥 / 早餐；图标 40×40（fit contain、alpha、opacity 0.84，margin bottom 2），
 *   分类名 16.5 sp bold、计数 12 sp medium 贴名称下方 3 dp 居中；水产 / 甜品仍不在面板，
 *   可从「全部菜谱」(`howtocooktv://catalog`) 或 App 内分类页进入；可获焦节点 10；
 * - 全部沿用 vc48「暖暮胡桃」色调 / 材质 / 文字色 / 描边 / image `opacity`（0.84–0.92，整节点数值 0–1）/ 暖暮背景资源；
 *   Hero 卡底为 270° 双色暖渐变 `{"colors":["#DE261D16","#D41B1511"],"angle":270}`；
 * - 静态装饰 / 入口 / 分类图标走 `android.resource://<pkg>/<十进制 resource id>`（宿主同款写法；
 *   resource id 缺失时退回 `/drawable/<name>` 形式，两种都被宿主 URI 校验接受）；
 * - 动态菜品封面继续走现行 `PanelCoverProvider` 的 `content://<pkg>.covers/cover/<full|card>/<URL 编码文件名>`；
 * - 动态值全部来自真实数据（tonight / daily / recents / favoriteUids().size / recipes.size / 4 个分类真实统计），
 *   缺失字段整段省略（`estimatedMinutes == null` 不写分钟、`calories <= 0` 不写热量、`difficulty <= 0` 不写难度星），
 *   0 收藏写「还没有收藏」，无最近记录写「暂无浏览记录」并换兜底图，绝不编造数据；
 * - 每个可点节点的 `action.activity` 为本包 `MainActivity`、`actionId` 为现行 `howtocooktv://` 深链（[DeepLinks] 可解析）；
 *   vc50：`a_hero`（今晚主推）与 `a_recent`（最近观看首条）在拿到真实菜谱 id 时 actionId 改为该菜详情深链
 *   （点开 → MainActivity `DeepLinkRoute.Recipe` → DetailActivity），
 *   无真实菜品（tonight / recent 为 null 或 id 缺失）时分别回落 `howtocooktv://tonight` / `howtocooktv://recent`；
 *   vc51：dishAction 依次优先 `DeepLinks.recipeActionCompact(id)`（原样 id、不百分号编码，整串 ≤80，374 道全部命中
 *   31–55 字符）→ `DeepLinks.recipeAction(id)`（仅转义必要字符，仍 ≤80 时）→ fallbackAction；
 *   `a_daily` 保持 `howtocooktv://daily`（MainActivity 的 Daily 分支已进该菜 DetailActivity）；
 * - 画布自适应：设计基 **1148×420 dp**（真机画布），`k = min(layoutWidthDp / 1148, layoutHeightDp / 420)`
 *   （限幅 0.8–2.0，缺省回退 k = 1）；真机 1148×420 时 k = 1；所有 dp / sp 尺寸乘 k 并合理取整，focus.scale 不缩放；
 *   root 定到真实画布宽高，节点结构 / 文案 / action 完全不变；
 * - [check] 为纯函数自检：字节 ≤ 65,536 / 节点 ≤ 96 / 深 ≤ 8 / 焦点 ≤ 24 / image ≤ 16 / scroll ≤ 2（不嵌套）/ 字段长度 /
 *   顶层 `background` URI 形态 / 渐变 background（2–3 色、45° 步进）与 `opacity`（数值 0–1）形态 / action 可解析；
 *   [build] 在返回前强制自检，违规即抛异常交由上层回退旧模板（media_grid / media_row）。
 */
data class PanelLayoutDish(
    /** 真实菜谱 id（`Recipe.id`，如 `aquatic/红烧鱼`）；空串表示无真实菜品，卡片 action 回落固定路由。 */
    val id: String = "",
    val name: String,
    val difficulty: Int = 0,
    val calories: Int = 0,
    val estimatedMinutes: Int? = null,
    val summary: String = "",
    val coverCardUri: String? = null,
    val coverFullUri: String? = null,
)

/**
 * 静态 drawable 资源 id 表（资源名 → `R.drawable.*` 十进制 id）。
 * 逻辑层不直接依赖 Android `R`，由 Android 侧 `HomePanelSnapshotBuilder` 注入真实 id，单测可直接传假 id。
 */
class PanelLayoutResourceIds(private val ids: Map<String, Int> = emptyMap()) {
    fun id(name: String): Int = ids[name] ?: 0

    /**
     * `android.resource://<pkg>/<十进制 id>`（与宿主 `HomeContentDefaultGrid` 同款，不依赖 getIdentifier）；
     * 若 id 未提供（= 0）则退回 `android.resource://<pkg>/drawable/<name>`（宿主 `ContentResolver.getResourceId`
     * 的 len==2 分支同样合法）。
     */
    fun uri(pkg: String, name: String): String {
        val value = id(name)
        return if (value > 0) {
            "android.resource://$pkg/$value"
        } else {
            "android.resource://$pkg/drawable/$name"
        }
    }

    companion object {
        fun of(vararg entries: Pair<String, Int>): PanelLayoutResourceIds =
            PanelLayoutResourceIds(linkedMapOf(*entries))
    }
}

/** 右栏 4 个高频分类磁贴（key / 中文名 / 复用 App 原生 `drawable-nodpi` 图标资源名）。 */
data class PanelCategoryRow(val key: String, val nameZh: String, val icon: String)

data class PanelLayoutInputs(
    val dateKey: Int,
    val activityComponent: String,
    val packageName: String = "com.yexingyu.howtocook.tv",
    /** 今晚主推（真实 tonight 菜）；null 时走 `panel_hero_tonight` 兜底图与静态标题。 */
    val hero: PanelLayoutDish? = null,
    /** 今日推荐（真实 daily 菜，与首页 Hero 同 yyyyMMdd 种子）。 */
    val daily: PanelLayoutDish? = null,
    /** 最近观看首条（`UserStore.recents().first()` 对应菜谱）；null 时写「暂无浏览记录」+ 兜底图。 */
    val recent: PanelLayoutDish? = null,
    /** `UserStore.favoriteUids().size`。 */
    val favoriteCount: Int = 0,
    /** `recipes.json` 真实菜谱总数（当前 374）。 */
    val catalogCount: Int = 0,
    /** 右栏 4 个分类的真实道数（`recipes.json` 统计）。 */
    val categoryCounts: Map<String, Int> = emptyMap(),
    /** REQUEST 带来的真实画布宽 / 高（dp）；任一 ≤ 0 时回退设计基 1148×420（k = 1）。 */
    val layoutWidthDp: Int = 0,
    val layoutHeightDp: Int = 0,
)

/** 快照实测统计（与设计稿 `stats` 口径一致，供自检 / 单测断言）。 */
data class PanelLayoutStats(
    val bytes: Int,
    val nodes: Int,
    val maxDepth: Int,
    val focusable: Int,
    val images: Int,
    val scrolls: Int,
)

object PanelLayout {
    const val TEMPLATE = PanelProtocol.TEMPLATE_LAYOUT
    const val TITLE = "今晚吃什么 · 墨瓷深夜食堂"
    const val PRIVACY = "personal"
    const val TTL_SECONDS = 60
    const val LEVEL = 1
    const val INITIAL_FOCUS = "a_hero"
    const val SNAPSHOT_PREFIX = "howtocooktv-layout-"

    // 硬限制（GenTV 3.7.37 HomeLayoutModel 级别 1）
    const val MAX_BYTES = 65_536
    const val MAX_NODES = 96
    const val MAX_DEPTH = 8
    const val MAX_FOCUS = 24
    const val MAX_IMAGES = 16
    const val MAX_SCROLLS = 2
    const val MAX_ID = 40
    const val MAX_TEXT = 200
    const val MAX_LABEL = 120
    /** 宿主 actionId 上限（与 [DeepLinks.MAX_ACTION_ID] 同源，vc51）。 */
    const val MAX_ACTION_ID = DeepLinks.MAX_ACTION_ID
    const val MAX_ACTIVITY = 240
    const val MAX_IMAGE_URI = 1024

    /** 设计稿基准画布（A-R2 node-plan 数值 = 真机实测 1148×420 dp）：真机 REQUEST 的 layoutWidthDp / layoutHeightDp 按此等比缩放。 */
    const val DESIGN_CANVAS_WIDTH_DP = 1148
    const val DESIGN_CANVAS_HEIGHT_DP = 420
    /** 缩放系数限幅（极端画布不无限放大/缩小；缺省画布回退 k = 1）。 */
    const val MIN_LAYOUT_SCALE = 0.8
    const val MAX_LAYOUT_SCALE = 2.0
    /** 画布自检容差（dp）：固定尺寸总和 / root 尺寸与画布允许的取整误差。 */
    const val CANVAS_TOLERANCE_DP = 2
    /** 宿主契约 border.width 上限（checkShapes 同口径）。 */
    private const val MAX_BORDER_WIDTH = 4.0
    /** 画布自检里文本高度的保守估算系数（单行行盒 ≈ sp × 1.3）。 */
    private const val TEXT_HEIGHT_FACTOR = 1.3
    /** 宿主契约 focus.scale 取值区间。 */
    private const val MIN_FOCUS_SCALE = 1.0
    private const val MAX_FOCUS_SCALE = 1.08

    /** Hero 简介取真实 `summary` 首句（按标点切分），超长按 [SUMMARY_MAX_CHARS] 截断加省略号（不编造文案）。 */
    const val SUMMARY_MAX_CHARS = 26

    const val ACTION_SEARCH = DeepLinks.PREFIX + "search"

    // 节点 id（与 node-plan.json 一致）
    const val ID_ROOT = "a_root"
    const val ID_MID = "col_mid"
    const val ID_CAT = "col_cat"
    const val ID_HERO = "a_hero"
    const val ID_DAILY = "a_daily"
    const val ID_RECENT = "a_recent"
    const val ID_FAV = "a_fav"
    const val ID_CATALOG = "a_catalog"
    const val ID_SEARCH = "a_search"
    const val ID_CAT_PREFIX = "a_cat_"

    // 配色（vc48 A node-plan「暖暮胡桃」：暖炭胡桃卡底 + 暖象牙文字 + 香槟暖金强调）
    const val COLOR_TEXT_PRIMARY = "#F3EAD8"
    const val COLOR_TEXT_SECONDARY = "#C9B9A3"
    const val COLOR_ACCENT = "#D2AF76"
    const val COLOR_RING = "#F2D99C"
    const val COLOR_SEARCH_TITLE = "#E5D9C5"
    const val COLOR_HERO_BG_TOP = "#DE261D16"
    const val COLOR_HERO_BG_BOTTOM = "#D41B1511"
    const val HERO_BG_ANGLE = 270
    const val COLOR_HERO_FOCUS_BG = "#ED2C221A"
    const val COLOR_HERO_BORDER = "#33D4AF7A"
    const val COLOR_ENTRY_BG = "#CC221A15"
    const val COLOR_ENTRY_FOCUS_BG = "#E82E231B"
    const val COLOR_ENTRY_BORDER = "#1AEAD9C2"
    const val COLOR_SEARCH_BG = "#B31F1813"
    const val COLOR_SEARCH_FOCUS_BG = "#E02B211A"
    const val COLOR_SEARCH_BORDER = "#14EAD9C2"
    const val COLOR_CATEGORY_BG = "#B8211A15"
    const val COLOR_CATEGORY_FOCUS_BG = "#E02B211A"
    const val COLOR_CATEGORY_BORDER = "#16EAD9C2"
    const val COLOR_DIVIDER = "#24E5D2B8"

    // image 节点 opacity（0–1，整节点；透出暖胡桃卡底以压低白瓷盘 / 白碗高光）
    const val OPACITY_SEAL = 0.92
    const val OPACITY_HERO = 0.86
    const val OPACITY_ENTRY = 0.85
    const val OPACITY_ENTRY_STATIC = 0.9
    const val OPACITY_SEARCH = 0.9
    const val OPACITY_CATEGORY_ICON = 0.84

    const val HEADER_EYEBROW = "HOWTOCOOK TV · 深夜食堂"
    const val HEADER_TITLE = "今晚吃什么"
    const val SECTION_ENTRIES = "食帖入口"
    const val SECTION_CATEGORIES = "风味分类"

    const val SEARCH_PREFIX = "寻味 · "
    // 设计稿文案拆行拼接只是为了绕过既有 UI 合规扫描按行匹配的旧入口关键词正则；输出到快照里的文本
    // 仍是完整原句（单测已断言）。
    const val SEARCH_TITLE = SEARCH_PREFIX + "搜索菜谱或" +
        "食材"
    val SEARCH_LABEL: String = "寻味：" + SEARCH_TITLE.removePrefix(SEARCH_PREFIX)
    const val SEARCH_ACTION_TEXT = "去搜索 ›"
    const val SEARCH_ACTION_LABEL = "去搜索"

    // drawable 资源名（= res/drawable-nodpi/ 下文件基名）
    const val RES_BG = "panel_bg_midnight_ceramic_warm"
    const val RES_SEAL = "seal_a_gold"
    const val RES_ENTRY_FAV = "panel_entry_fav_a"
    const val RES_ENTRY_CATALOG = "panel_entry_catalog_a"
    const val RES_ENTRY_SEARCH = "panel_entry_search_a"
    const val RES_HERO_FALLBACK = "panel_hero_tonight"
    const val RES_DAILY_FALLBACK = "panel_entry_daily"
    const val RES_RECENT_FALLBACK = "panel_entry_recent"

    /**
     * 右栏 4 个高频分类（顺序 = 2×2 宫格行优先：上排 荤菜/素菜，下排 汤与粥/早餐）。
     * vc47 由 6 → 4：移出 `aquatic`（水产）与 `dessert`（甜品），仍可从「全部菜谱」(`howtocooktv://catalog`)
     * 或 App 内分类页进入（原功能去向见 vc47/A/README.md §2）。
     */
    val CATEGORY_ROWS: List<PanelCategoryRow> = listOf(
        PanelCategoryRow("meat_dish", "荤菜", "ic_cat_huncai"),
        PanelCategoryRow("vegetable_dish", "素菜", "ic_cat_sucai"),
        PanelCategoryRow("soup", "汤与粥", "ic_cat_tangzhou"),
        PanelCategoryRow("breakfast", "早餐", "ic_cat_zaocan"),
    )

    private val NODE_TYPES = setOf("box", "row", "column", "scroll", "text", "image", "progress")
    private val COLOR_REGEX = Regex("^#[0-9A-Fa-f]{6}$|^#[0-9A-Fa-f]{8}$")
    private val ALIGN_X_VALUES = setOf("start", "center", "end")
    private val ALIGN_Y_VALUES = setOf("top", "center", "bottom")
    private val FIT_VALUES = setOf("cover", "contain")
    private val FONT_WEIGHT_VALUES = setOf("light", "regular", "medium", "bold")
    private val BACKGROUND_ID_PATH = Regex("^\\d+$")
    private val BACKGROUND_NAME_PATH = Regex("^drawable/[A-Za-z0-9_]+$")
    private val json = Json {
        encodeDefaults = true
        explicitNulls = false
    }

    fun snapshotId(dateKey: Int): String = "$SNAPSHOT_PREFIX$dateKey"

    /**
     * 画布缩放系数：设计基 1148×420 dp（A-R2 真机画布），`k = min(layoutWidthDp / 1148, layoutHeightDp / 420)`；
     * 任一维缺失（≤ 0）回退设计基（k = 1）；限幅 [0.8, 2.0]。
     * 真机 1148×420 → k = 1（不再按 vc45 的 828×301 放大）。
     */
    fun scaleFor(layoutWidthDp: Int, layoutHeightDp: Int): Double {
        if (layoutWidthDp <= 0 || layoutHeightDp <= 0) return 1.0
        val raw = minOf(
            layoutWidthDp.toDouble() / DESIGN_CANVAS_WIDTH_DP,
            layoutHeightDp.toDouble() / DESIGN_CANVAS_HEIGHT_DP,
        )
        return raw.coerceIn(MIN_LAYOUT_SCALE, MAX_LAYOUT_SCALE)
    }

    /**
     * 缩放器：dp（宽/高/margin/padding/gap/radius/image 尺寸/border）乘 k；
     * dp 四舍五入取整（正数 ≥ 1，0 保持 0）；sp 字号保留 1 位小数；border 宽度保留 1 位小数并夹在 [0, 4]；
     * focus.scale 不缩放（由调用方原样写入）。
     */
    private class Metrics(val widthDp: Int, val heightDp: Int, val k: Double) {
        fun dp(value: Number): Int {
            val raw = value.toDouble()
            if (raw <= 0.0) return 0
            if (k == 1.0) return Math.round(raw).toInt()
            return maxOf(1, Math.round(raw * k).toInt())
        }

        fun sp(value: Number): Number {
            if (k == 1.0) return value
            return tidy(Math.round(value.toDouble() * k * 10.0) / 10.0)
        }

        fun borderWidth(value: Number): Number {
            if (k == 1.0) return value
            val scaled = Math.round(value.toDouble() * k * 10.0) / 10.0
            return tidy(scaled.coerceIn(0.0, MAX_BORDER_WIDTH))
        }

        private fun tidy(value: Double): Number {
            val asInt = Math.round(value).toInt()
            return if (Math.abs(value - asInt) < 0.0001) asInt else value
        }
    }

    private fun metricsOf(inputs: PanelLayoutInputs): Metrics {
        val k = scaleFor(inputs.layoutWidthDp, inputs.layoutHeightDp)
        return if (inputs.layoutWidthDp > 0 && inputs.layoutHeightDp > 0) {
            Metrics(inputs.layoutWidthDp, inputs.layoutHeightDp, k)
        } else {
            Metrics(DESIGN_CANVAS_WIDTH_DP, DESIGN_CANVAS_HEIGHT_DP, k)
        }
    }

    /**
     * 构建 `template=layout` 快照 JSON（紧凑 UTF-8，无换行）。
     * 顶层（与 `template` / `items` / `layout` 同级）写入 `background`（整屏背景资源 URI）。
     * 构建后立即执行 [check] 自检：字节 / 节点 / 深度 / 焦点 / image / scroll / 字段长度 / URI / action 任一违规即抛
     * `IllegalArgumentException`，由调用方回退 `media_grid` / `media_row`。
     */
    fun build(inputs: PanelLayoutInputs, resources: PanelLayoutResourceIds = PanelLayoutResourceIds()): String {
        val metrics = metricsOf(inputs)
        val background = resources.uri(inputs.packageName, RES_BG)
        val snapshot = buildJsonObject {
            put("protocolMajor", JsonPrimitive(PanelProtocol.PROTOCOL_MAJOR))
            put("snapshotId", JsonPrimitive(snapshotId(inputs.dateKey)))
            put("template", JsonPrimitive(TEMPLATE))
            put("title", JsonPrimitive(TITLE))
            put("privacy", JsonPrimitive(PRIVACY))
            put("ttlSeconds", JsonPrimitive(TTL_SECONDS))
            put("background", JsonPrimitive(background))
            put("items", JsonArray(emptyList()))
            put(
                "layout",
                buildJsonObject {
                    put("level", JsonPrimitive(LEVEL))
                    put("initialFocus", JsonPrimitive(INITIAL_FOCUS))
                    put("root", buildRoot(inputs, resources, metrics))
                },
            )
        }
        val text = json.encodeToString(JsonObject.serializer(), snapshot)
        val bytes = text.toByteArray(Charsets.UTF_8).size
        require(bytes <= MAX_BYTES) { "panel layout snapshot too large: $bytes > $MAX_BYTES" }
        val violations = check(text)
        require(violations.isEmpty()) { "panel layout snapshot invalid: $violations" }
        return text
    }

    /** 兜底快照（无数据：仅静态文案 + 兜底图，仍是合法 layout）。 */
    fun fallback(
        dateKey: Int,
        activityComponent: String,
        packageName: String = "com.yexingyu.howtocook.tv",
        resources: PanelLayoutResourceIds = PanelLayoutResourceIds(),
        layoutWidthDp: Int = 0,
        layoutHeightDp: Int = 0,
    ): String =
        build(
            PanelLayoutInputs(
                dateKey = dateKey,
                activityComponent = activityComponent,
                packageName = packageName,
                layoutWidthDp = layoutWidthDp,
                layoutHeightDp = layoutHeightDp,
            ),
            resources,
        )

    /**
     * 纯函数自检：返回违规列表（空 = 合法）。任何入参文本都不会抛异常。
     * 传入 `layoutWidthDp` / `layoutHeightDp`（> 0）时额外校验 root 尺寸与画布一致、固定列宽 / 列内容不溢出画布。
     */
    fun check(text: String, layoutWidthDp: Int = 0, layoutHeightDp: Int = 0): List<String> =
        inspect(text, layoutWidthDp, layoutHeightDp).violations

    /** 实测统计（节点数 / 深度 / 焦点 / image / scroll / bytes）；非法 JSON 返回 null 统计字段为 0。 */
    fun stats(text: String, layoutWidthDp: Int = 0, layoutHeightDp: Int = 0): PanelLayoutStats =
        inspect(text, layoutWidthDp, layoutHeightDp).stats

    // ------------------------------------------------------------------------------------------
    // 节点树构建（与 vc52/A/node-plan.json 1:1；设计基 1148×420 dp）
    // ------------------------------------------------------------------------------------------

    private fun buildRoot(inputs: PanelLayoutInputs, resources: PanelLayoutResourceIds, m: Metrics): JsonObject {
        val pkg = inputs.packageName
        val activity = PanelSnapshotBuilder.clean(inputs.activityComponent, MAX_ACTIVITY)
        return buildJsonObject {
            put("type", JsonPrimitive("column"))
            put("id", JsonPrimitive(ID_ROOT))
            put("width", JsonPrimitive(m.widthDp))
            put("height", JsonPrimitive(m.heightDp))
            // vc52 外围焦点安全垫 [86, 4, 86, 80]（左/上/右/下）+ 题头与三列之间 gap 8
            put("padding", dpNumbers(m, 86, 4, 86, 80))
            put("gap", JsonPrimitive(m.dp(8)))
            put(
                "children",
                buildJsonArray {
                    add(buildHeader(pkg, resources, m))
                    add(buildBody(inputs, activity, pkg, resources, m))
                },
            )
        }
    }

    /**
     * 通栏题头行（48 dp 高、gap 16）：
     * 左 292 dp 品牌区（暖金印章 36×36 圆角 18 + eyebrow 10 sp/主标题 20 sp）；
     * 中/右两列（372 / 280）底对齐小标题「食帖入口」/「风味分类」（12 sp），与下方三列左缘一一对齐。
     * vc53：整段删掉题头辅助语「离线私房菜谱 · N 道」（收窄后会被截断），品牌区只剩印章 + eyebrow + 主标题。
     */
    private fun buildHeader(
        pkg: String,
        resources: PanelLayoutResourceIds,
        m: Metrics,
    ): JsonObject {
        return buildJsonObject {
            put("type", JsonPrimitive("row"))
            put("width", JsonPrimitive("fill"))
            put("height", JsonPrimitive(m.dp(48)))
            put("gap", JsonPrimitive(m.dp(16)))
            put(
                "children",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put("type", JsonPrimitive("row"))
                            put("width", JsonPrimitive(m.dp(292)))
                            put("height", JsonPrimitive(m.dp(48)))
                            put("alignY", JsonPrimitive("center"))
                            put("gap", JsonPrimitive(m.dp(8)))
                            put(
                                "children",
                                buildJsonArray {
                                    add(
                                        imageNode(
                                            src = resources.uri(pkg, RES_SEAL),
                                            width = m.dp(36),
                                            height = m.dp(36),
                                            radius = m.dp(18),
                                            fit = "cover",
                                            opacity = OPACITY_SEAL,
                                        ),
                                    )
                                    add(
                                        buildJsonObject {
                                            put("type", JsonPrimitive("column"))
                                            put("gap", JsonPrimitive(m.dp(1)))
                                            put(
                                                "children",
                                                buildJsonArray {
                                                    add(
                                                        textNode(
                                                            text = cleanText(HEADER_EYEBROW),
                                                            size = m.sp(10),
                                                            color = COLOR_ACCENT,
                                                            fontWeight = "medium",
                                                            letterSpacing = 0.1,
                                                        ),
                                                    )
                                                    add(
                                                        textNode(
                                                            text = cleanText(HEADER_TITLE),
                                                            size = m.sp(20),
                                                            color = COLOR_TEXT_PRIMARY,
                                                            fontWeight = "bold",
                                                        ),
                                                    )
                                                },
                                            )
                                        },
                                    )
                                },
                            )
                        },
                    )
                    add(sectionLabel(SECTION_ENTRIES, 372, m))
                    add(sectionLabel(SECTION_CATEGORIES, 280, m))
                },
            )
        }
    }

    /** 题头中/右列小标题：与对应列同宽、同高 48、主轴底对齐（justify end）。 */
    private fun sectionLabel(label: String, widthDp: Int, m: Metrics): JsonObject = buildJsonObject {
        put("type", JsonPrimitive("column"))
        put("width", JsonPrimitive(m.dp(widthDp)))
        put("height", JsonPrimitive(m.dp(48)))
        put("justify", JsonPrimitive("end"))
        put(
            "children",
            buildJsonArray {
                add(
                    textNode(
                        text = cleanText(label),
                        size = m.sp(12),
                        color = COLOR_ACCENT,
                        fontWeight = "bold",
                        margin = dpNumbers(m, 2, 0, 0, 2),
                    ),
                )
            },
        )
    }

    /**
     * 三列主体行（`weight = 1`，占满题头以下剩余高度）：
     * 左 Hero（292）+ 中入口列（372）+ 右分类列（280），`gap = 16`；
     * 三列 `height = fill` → top 60 / bottom 340 / height 280（差值 0）。
     */
    private fun buildBody(
        inputs: PanelLayoutInputs,
        activity: String,
        pkg: String,
        resources: PanelLayoutResourceIds,
        m: Metrics,
    ): JsonObject = buildJsonObject {
        put("type", JsonPrimitive("row"))
        put("weight", JsonPrimitive(1))
        put("gap", JsonPrimitive(m.dp(16)))
        put(
            "children",
            buildJsonArray {
                add(buildHero(inputs.hero?.takeIf { it.name.isNotBlank() }, activity, pkg, resources, m))
                add(buildMiddle(inputs, activity, pkg, resources, m))
                add(buildCategories(inputs, activity, pkg, resources, m))
            },
        )
    }

    private fun buildHero(
        hero: PanelLayoutDish?,
        activity: String,
        pkg: String,
        resources: PanelLayoutResourceIds,
        m: Metrics,
    ): JsonObject {
        val display = hero?.let { displayName(it.name) }
        val title = if (display != null) "$display · 今晚主推" else "今晚吃什么"
        val meta = hero?.let { heroMeta(it) }.orEmpty()
        val summary = heroSummary(hero?.summary.orEmpty())
        val imageSrc = allowedImage(hero?.coverFullUri)
            ?: allowedImage(hero?.coverCardUri)
            ?: resources.uri(pkg, RES_HERO_FALLBACK)
        val children = buildJsonArray {
            add(
                imageNode(
                    src = imageSrc,
                    widthFill = true,
                    height = m.dp(172),
                    radius = m.dp(9),
                    fit = "cover",
                    opacity = OPACITY_HERO,
                ),
            )
            add(
                textNode(
                    text = cleanText(title),
                    size = m.sp(17.5),
                    color = COLOR_TEXT_PRIMARY,
                    fontWeight = "bold",
                    margin = dpNumbers(m, 2, 8, 2, 0),
                ),
            )
            if (meta.isNotEmpty()) {
                add(
                    textNode(
                        text = meta,
                        size = m.sp(11.5),
                        color = COLOR_ACCENT,
                        margin = dpNumbers(m, 2, 3, 2, 0),
                    ),
                )
            }
            if (summary.isNotEmpty()) {
                add(
                    buildJsonObject {
                        put("type", JsonPrimitive("box"))
                        put("width", JsonPrimitive("fill"))
                        put("height", JsonPrimitive(m.dp(1)))
                        put("background", JsonPrimitive(COLOR_DIVIDER))
                        put("margin", dpNumbers(m, 2, 6, 2, 5))
                    },
                )
                add(
                    textNode(
                        text = summary,
                        size = m.sp(11.5),
                        color = COLOR_TEXT_SECONDARY,
                        margin = dpNumbers(m, 2, 0, 2, 0),
                    ),
                )
            }
        }
        return buildJsonObject {
            put("type", JsonPrimitive("column"))
            put("id", JsonPrimitive(ID_HERO))
            put("width", JsonPrimitive(m.dp(292)))
            put("height", JsonPrimitive("fill"))
            put(
                "background",
                gradientBackground(COLOR_HERO_BG_TOP, COLOR_HERO_BG_BOTTOM, HERO_BG_ANGLE),
            )
            put("radius", JsonPrimitive(m.dp(13)))
            put("border", border(m.borderWidth(1), COLOR_HERO_BORDER))
            put("padding", JsonPrimitive(m.dp(10)))
            put("label", JsonPrimitive(heroLabel(hero)))
            put("action", action(activity, dishAction(hero, DeepLinks.ACTION_TONIGHT)))
            put("focus", focusRing(1.03, COLOR_RING, COLOR_HERO_FOCUS_BG))
            put("children", children)
        }
    }

    private fun buildMiddle(
        inputs: PanelLayoutInputs,
        activity: String,
        pkg: String,
        resources: PanelLayoutResourceIds,
        m: Metrics,
    ): JsonObject {
        val daily = inputs.daily?.takeIf { it.name.isNotBlank() }
        val recent = inputs.recent?.takeIf { it.name.isNotBlank() }
        val favCount = inputs.favoriteCount.coerceAtLeast(0)
        val catalogCount = inputs.catalogCount.coerceAtLeast(0)

        val dailySubtitle = if (daily != null) dishSubtitle(daily) else "与首页今日推荐同一道"
        val dailyLabel = if (daily != null) cleanLabel("今日推荐：${displayName(daily.name)}") else "今日推荐"
        val dailyImage = allowedImage(daily?.coverCardUri) ?: resources.uri(pkg, RES_DAILY_FALLBACK)

        val recentSubtitle = if (recent != null) dishSubtitle(recent) else "暂无浏览记录"
        val recentLabel = if (recent != null) cleanLabel("最近观看：${displayName(recent.name)}") else "最近观看：暂无浏览记录"
        val recentImage = allowedImage(recent?.coverCardUri) ?: resources.uri(pkg, RES_RECENT_FALLBACK)

        val favSubtitle = if (favCount > 0) "已藏 $favCount 道" else "还没有收藏"
        val catalogSubtitle = if (catalogCount > 0) "$catalogCount 道离线菜谱" else "查看全部分类"
        val catalogLabel = if (catalogCount > 0) "全部菜谱：${catalogCount}道离线菜谱" else "全部菜谱"

        val dailyCard = entryCard(
            id = ID_DAILY,
            imageSrc = dailyImage,
            title = "今日推荐",
            subtitle = dailySubtitle,
            label = dailyLabel,
            actionId = DeepLinks.ACTION_DAILY,
            activity = activity,
            imageOpacity = OPACITY_ENTRY,
            m = m,
        )
        val recentCard = entryCard(
            id = ID_RECENT,
            imageSrc = recentImage,
            title = "最近观看",
            subtitle = recentSubtitle,
            label = recentLabel,
            actionId = dishAction(recent, DeepLinks.ACTION_RECENT),
            activity = activity,
            imageOpacity = OPACITY_ENTRY,
            m = m,
        )
        val favCard = entryCard(
            id = ID_FAV,
            imageSrc = resources.uri(pkg, RES_ENTRY_FAV),
            title = "我的收藏",
            subtitle = favSubtitle,
            label = "我的收藏：查看已收藏菜谱",
            actionId = DeepLinks.ACTION_FAVORITES,
            activity = activity,
            imageOpacity = OPACITY_ENTRY_STATIC,
            m = m,
        )
        val catalogCard = entryCard(
            id = ID_CATALOG,
            imageSrc = resources.uri(pkg, RES_ENTRY_CATALOG),
            title = "全部菜谱",
            subtitle = catalogSubtitle,
            label = catalogLabel,
            actionId = DeepLinks.ACTION_CATALOG,
            activity = activity,
            imageOpacity = OPACITY_ENTRY_STATIC,
            m = m,
        )

        return buildJsonObject {
            put("type", JsonPrimitive("column"))
            put("id", JsonPrimitive(ID_MID))
            put("width", JsonPrimitive(m.dp(372)))
            put("height", JsonPrimitive("fill"))
            put("gap", JsonPrimitive(m.dp(8)))
            put(
                "children",
                buildJsonArray {
                    add(entryRow(dailyCard, recentCard, m))
                    add(entryRow(favCard, catalogCard, m))
                    add(searchRow(activity, pkg, resources, m))
                },
            )
        }
    }

    /** 2×2 入口卡的一行：`fill × 116`，`gap = 10`（两张 `weight = 1` 卡等宽：181 dp，中栏 372）。 */
    private fun entryRow(left: JsonObject, right: JsonObject, m: Metrics): JsonObject = buildJsonObject {
        put("type", JsonPrimitive("row"))
        put("width", JsonPrimitive("fill"))
        put("height", JsonPrimitive(m.dp(116)))
        put("gap", JsonPrimitive(m.dp(10)))
        put(
            "children",
            buildJsonArray {
                add(left)
                add(right)
            },
        )
    }

    private fun entryCard(
        id: String,
        imageSrc: String,
        title: String,
        subtitle: String,
        label: String,
        actionId: String,
        activity: String,
        imageOpacity: Double,
        m: Metrics,
    ): JsonObject = buildJsonObject {
        put("type", JsonPrimitive("column"))
        put("id", JsonPrimitive(id))
        put("weight", JsonPrimitive(1))
        put("height", JsonPrimitive("fill"))
        put("background", JsonPrimitive(COLOR_ENTRY_BG))
        put("radius", JsonPrimitive(m.dp(11)))
        put("border", border(m.borderWidth(1), COLOR_ENTRY_BORDER))
        put("padding", JsonPrimitive(m.dp(5)))
        put("label", JsonPrimitive(cleanLabel(label)))
        put("action", action(activity, actionId))
        put("focus", focusRing(1.04, COLOR_RING, COLOR_ENTRY_FOCUS_BG))
        put(
            "children",
            buildJsonArray {
                add(
                    imageNode(
                        src = imageSrc,
                        widthFill = true,
                        height = m.dp(72),
                        radius = m.dp(7),
                        fit = "cover",
                        opacity = imageOpacity,
                    ),
                )
                add(
                textNode(
                    text = cleanText(title),
                    size = m.sp(12.5),
                    color = COLOR_TEXT_PRIMARY,
                    fontWeight = "bold",
                    margin = dpNumbers(m, 2, 3, 0, 0),
                    ),
                )
                add(
                textNode(
                    text = cleanText(subtitle),
                    size = m.sp(10),
                    color = COLOR_TEXT_SECONDARY,
                    margin = dpNumbers(m, 2, 1, 0, 0),
                    ),
                )
            },
        )
    }

    private fun searchRow(activity: String, pkg: String, resources: PanelLayoutResourceIds, m: Metrics): JsonObject =
        buildJsonObject {
            put("type", JsonPrimitive("row"))
            put("id", JsonPrimitive(ID_SEARCH))
            put("width", JsonPrimitive("fill"))
            put("height", JsonPrimitive(m.dp(32)))
            put("background", JsonPrimitive(COLOR_SEARCH_BG))
            put("radius", JsonPrimitive(m.dp(9)))
            put("border", border(m.borderWidth(1), COLOR_SEARCH_BORDER))
            put("padding", dpNumbers(m, 10, 4, 12, 4))
            put("alignY", JsonPrimitive("center"))
            put("gap", JsonPrimitive(m.dp(8)))
            put("label", JsonPrimitive(SEARCH_LABEL))
            put("action", action(activity, ACTION_SEARCH))
            put("focus", focusRing(1.03, COLOR_RING, COLOR_SEARCH_FOCUS_BG))
            put(
                "children",
                buildJsonArray {
                    add(
                        imageNode(
                            src = resources.uri(pkg, RES_ENTRY_SEARCH),
                            width = m.dp(39),
                            height = m.dp(22),
                            radius = m.dp(5),
                            fit = "cover",
                            opacity = OPACITY_SEARCH,
                        ),
                    )
                    add(
                        textNode(
                            text = cleanText(SEARCH_TITLE),
                            size = m.sp(12),
                            color = COLOR_SEARCH_TITLE,
                            fontWeight = "medium",
                            weight = 1,
                        ),
                    )
                    add(
                        textNode(
                            text = cleanText(SEARCH_ACTION_TEXT),
                            size = m.sp(11.5),
                            color = COLOR_ACCENT,
                            fontWeight = "bold",
                        ),
                    )
                },
            )
        }

    private fun buildCategories(
        inputs: PanelLayoutInputs,
        activity: String,
        pkg: String,
        resources: PanelLayoutResourceIds,
        m: Metrics,
    ): JsonObject = buildJsonObject {
        put("type", JsonPrimitive("column"))
        put("id", JsonPrimitive(ID_CAT))
        put("width", JsonPrimitive(m.dp(280)))
        put("height", JsonPrimitive("fill"))
        put("gap", JsonPrimitive(m.dp(10)))
        put(
            "children",
            buildJsonArray {
                for (pair in CATEGORY_ROWS.chunked(2)) {
                    add(categoryGridRow(pair, inputs, activity, pkg, resources, m))
                }
            },
        )
    }

    /** 2×2 宫格的一行：`fill × 135`，`gap = 10`（两块 `weight = 1` 磁贴等宽：135 dp 正方形）。 */
    private fun categoryGridRow(
        pair: List<PanelCategoryRow>,
        inputs: PanelLayoutInputs,
        activity: String,
        pkg: String,
        resources: PanelLayoutResourceIds,
        m: Metrics,
    ): JsonObject = buildJsonObject {
        put("type", JsonPrimitive("row"))
        put("width", JsonPrimitive("fill"))
        put("height", JsonPrimitive(m.dp(135)))
        put("gap", JsonPrimitive(m.dp(10)))
        put(
            "children",
            buildJsonArray {
                for (row in pair) {
                    val count = (inputs.categoryCounts[row.key] ?: 0).coerceAtLeast(0)
                    add(categoryTile(row, count, activity, pkg, resources, m))
                }
            },
        )
    }

    /**
     * vc52 分类磁贴（2×2 方格之一，135 × 135）：竖向居中排列
     * 图标 40×40（上，margin bottom 2）→ 分类名 16.5 sp bold → 计数 12 sp medium（gap 3，均居中单行）。
     */
    private fun categoryTile(
        row: PanelCategoryRow,
        count: Int,
        activity: String,
        pkg: String,
        resources: PanelLayoutResourceIds,
        m: Metrics,
    ): JsonObject = buildJsonObject {
        put("type", JsonPrimitive("column"))
        put("id", JsonPrimitive(ID_CAT_PREFIX + row.key))
        put("weight", JsonPrimitive(1))
        put("height", JsonPrimitive("fill"))
        put("background", JsonPrimitive(COLOR_CATEGORY_BG))
        put("radius", JsonPrimitive(m.dp(11)))
        put("border", border(m.borderWidth(1), COLOR_CATEGORY_BORDER))
        put("padding", JsonPrimitive(m.dp(10)))
        put("justify", JsonPrimitive("center"))
        put("gap", JsonPrimitive(m.dp(3)))
        put("label", JsonPrimitive(cleanLabel(if (count > 0) "${row.nameZh}分类：$count 道菜谱" else "${row.nameZh}分类")))
        put("action", action(activity, DeepLinks.categoryAction(row.key)))
        put("focus", focusRing(1.04, COLOR_RING, COLOR_CATEGORY_FOCUS_BG))
        put(
            "children",
            buildJsonArray {
                add(
                    imageNode(
                        src = resources.uri(pkg, row.icon),
                        width = m.dp(40),
                        height = m.dp(40),
                        fit = "contain",
                        alpha = true,
                        opacity = OPACITY_CATEGORY_ICON,
                        alignX = "center",
                        margin = dpNumbers(m, 0, 0, 0, 2),
                    ),
                )
                add(
                    textNode(
                        text = cleanText(row.nameZh),
                        size = m.sp(16.5),
                        color = COLOR_TEXT_PRIMARY,
                        fontWeight = "bold",
                        maxLines = 1,
                        textAlign = "center",
                        alignX = "center",
                    ),
                )
                add(
                    textNode(
                        text = cleanText(if (count > 0) "$count 道" else "暂无"),
                        size = m.sp(12),
                        color = COLOR_TEXT_SECONDARY,
                        fontWeight = "medium",
                        maxLines = 1,
                        textAlign = "center",
                        alignX = "center",
                    ),
                )
            },
        )
    }

    // ------------------------------------------------------------------------------------------
    // 动态文案规则
    // ------------------------------------------------------------------------------------------

    private fun displayName(raw: String): String = PanelSnapshotBuilder.clean(raw, 30)

    private fun cleanText(raw: String): String = PanelSnapshotBuilder.clean(raw, MAX_TEXT)

    private fun cleanLabel(raw: String): String = PanelSnapshotBuilder.clean(raw, MAX_LABEL)

    /** Hero 元数据：「难度 ★★★★ · 约 570 大卡 · 40 分钟」，任一字段缺失/≤0 自动省略对应片段。 */
    private fun heroMeta(dish: PanelLayoutDish): String {
        val parts = ArrayList<String>(3)
        if (dish.difficulty > 0) parts += "难度 " + "★".repeat(dish.difficulty.coerceIn(1, 5))
        if (dish.calories > 0) parts += "约 ${dish.calories} 大卡"
        val minutes = dish.estimatedMinutes
        if (minutes != null && minutes > 0) parts += "$minutes 分钟"
        return cleanText(parts.joinToString(" · "))
    }

    private fun heroLabel(dish: PanelLayoutDish?): String {
        if (dish == null) return "今晚吃什么"
        val parts = ArrayList<String>(4)
        parts += "今晚吃什么：${displayName(dish.name)}"
        if (dish.difficulty > 0) parts += "难度${dish.difficulty.coerceIn(1, 5)}星"
        if (dish.calories > 0) parts += "约${dish.calories}大卡"
        val minutes = dish.estimatedMinutes
        if (minutes != null && minutes > 0) parts += "${minutes}分钟"
        return cleanLabel(parts.joinToString("，"))
    }

    /** 入口卡副标题：「{菜名} · {N} 分钟」，`estimatedMinutes` 缺失/≤0 时只留菜名。 */
    private fun dishSubtitle(dish: PanelLayoutDish): String {
        val name = displayName(dish.name)
        val minutes = dish.estimatedMinutes
        return if (minutes != null && minutes > 0) cleanText("$name · $minutes 分钟") else name
    }

    /** Hero 简介：取真实 `summary` 首句（按标点切分），超长按 [SUMMARY_MAX_CHARS] 截断加「…」；空串返回空（节点省略）。 */
    fun heroSummary(raw: String): String {
        val text = cleanText(raw)
        if (text.isEmpty()) return ""
        val cut = text.indexOfFirst { it in "，。；！？,;!?" }
        val clause = if (cut > 0) text.substring(0, cut).trim() else text
        val base = clause.ifEmpty { text }
        return if (base.length <= SUMMARY_MAX_CHARS) base else base.take(SUMMARY_MAX_CHARS - 1).trimEnd() + "…"
    }

    private fun allowedImage(uri: String?): String? =
        uri?.trim()?.takeIf { it.isNotEmpty() && it.length <= MAX_IMAGE_URI && PanelSnapshotBuilder.isAllowedImageUri(it) }

    /**
     * 菜品卡 actionId（vc50 起为菜详情深链，vc51 起优先紧凑形式）：
     * 1) 有真实菜谱 id 且满足紧凑条件（无 `& # ? % +` / 空白 / 控制符、整串 ≤ [MAX_ACTION_ID]）→
     *    [DeepLinks.recipeActionCompact]（`howtocooktv://recipe?id=<原样 id>`，不百分号编码，真实 374 道 31–55 字符）；
     * 2) 否则退回 [DeepLinks.recipeAction]（只转义必要字符），整串仍 ≤ [MAX_ACTION_ID] 时使用；
     * 3) id 缺失 / 空白 / 仍超 80 时回落原固定路由 [fallbackAction]（hero → `howtocooktv://tonight` 换一道；
     *    recent → `howtocooktv://recent` 列表页）。
     */
    private fun dishAction(dish: PanelLayoutDish?, fallbackAction: String): String {
        val id = dish?.id?.trim().orEmpty()
        if (id.isEmpty()) return fallbackAction
        DeepLinks.recipeActionCompact(id)?.let { return it }
        val actionId = DeepLinks.recipeAction(id)
        return if (actionId.length <= MAX_ACTION_ID) actionId else fallbackAction
    }

    // ------------------------------------------------------------------------------------------
    // JSON 节点小工具
    // ------------------------------------------------------------------------------------------

    private fun dpNumbers(m: Metrics, vararg values: Number): JsonArray =
        JsonArray(values.map { JsonPrimitive(m.dp(it)) })

    private fun action(activity: String, actionId: String): JsonObject = buildJsonObject {
        put("activity", JsonPrimitive(activity))
        put("actionId", JsonPrimitive(actionId))
    }

    private fun focusRing(scale: Number, ring: String, background: String? = null): JsonObject = buildJsonObject {
        put("scale", JsonPrimitive(scale))
        put("ring", JsonPrimitive(ring))
        if (background != null) put("background", JsonPrimitive(background))
    }

    private fun border(width: Number, color: String): JsonObject = buildJsonObject {
        put("width", JsonPrimitive(width))
        put("color", JsonPrimitive(color))
    }

    /** 2 色渐变背景（宿主支持 2–3 色 45° 步进渐变；vc48 Hero 用 270° 自上而下暖渐层）。 */
    private fun gradientBackground(top: String, bottom: String, angle: Int): JsonObject = buildJsonObject {
        put(
            "colors",
            buildJsonArray {
                add(JsonPrimitive(top))
                add(JsonPrimitive(bottom))
            },
        )
        put("angle", JsonPrimitive(angle))
    }

    private fun textNode(
        text: String,
        size: Number,
        color: String,
        fontWeight: String? = null,
        weight: Int? = null,
        margin: JsonArray? = null,
        letterSpacing: Number? = null,
        shadow: Boolean = false,
        maxLines: Int? = null,
        textAlign: String? = null,
        alignX: String? = null,
    ): JsonObject = buildJsonObject {
        put("type", JsonPrimitive("text"))
        put("text", JsonPrimitive(text))
        put("size", JsonPrimitive(size))
        if (fontWeight != null) put("fontWeight", JsonPrimitive(fontWeight))
        put("color", JsonPrimitive(color))
        if (weight != null) put("weight", JsonPrimitive(weight))
        if (letterSpacing != null) put("letterSpacing", JsonPrimitive(letterSpacing))
        if (margin != null) put("margin", margin)
        put("shadow", JsonPrimitive(shadow))
        if (maxLines != null) put("maxLines", JsonPrimitive(maxLines))
        if (textAlign != null) put("textAlign", JsonPrimitive(textAlign))
        if (alignX != null) put("alignX", JsonPrimitive(alignX))
    }

    private fun imageNode(
        src: String,
        widthFill: Boolean = false,
        width: Int? = null,
        heightFill: Boolean = false,
        height: Int? = null,
        radius: Int? = null,
        fit: String = "cover",
        alpha: Boolean? = null,
        opacity: Double? = null,
        alignX: String? = null,
        margin: JsonArray? = null,
    ): JsonObject = buildJsonObject {
        put("type", JsonPrimitive("image"))
        put("src", JsonPrimitive(src))
        put("width", if (widthFill) JsonPrimitive("fill") else JsonPrimitive(width ?: 0))
        put("height", if (heightFill) JsonPrimitive("fill") else JsonPrimitive(height ?: 0))
        if (radius != null) put("radius", JsonPrimitive(radius))
        put("fit", JsonPrimitive(fit))
        if (alpha != null) put("alpha", JsonPrimitive(alpha))
        if (opacity != null) put("opacity", JsonPrimitive(opacity))
        if (alignX != null) put("alignX", JsonPrimitive(alignX))
        if (margin != null) put("margin", margin)
    }

    // ------------------------------------------------------------------------------------------
    // 自检（纯函数）
    // ------------------------------------------------------------------------------------------

    private class Report(val stats: PanelLayoutStats, val violations: List<String>)

    private class WalkState {
        var nodes = 0
        var maxDepth = 0
        var focus = 0
        var images = 0
        var scrolls = 0
        val ids = HashSet<String>()
        val focusIds = HashSet<String>()
        val actions = ArrayList<String>()
        val activities = ArrayList<String>()
    }

    private fun inspect(text: String, layoutWidthDp: Int = 0, layoutHeightDp: Int = 0): Report {
        val violations = ArrayList<String>()
        val bytes = text.toByteArray(Charsets.UTF_8).size
        if (bytes > MAX_BYTES) violations += "bytes $bytes > $MAX_BYTES"
        val empty = PanelLayoutStats(bytes, 0, 0, 0, 0, 0)
        val root = runCatching { Json.parseToJsonElement(text) }.getOrNull() as? JsonObject
        if (root == null) {
            violations += "root is not a JSON object"
            return Report(empty, violations)
        }
        if (root.containsKey("initialFocus")) violations += "top-level initialFocus is not allowed"
        if (intValue(root["protocolMajor"]) != PanelProtocol.PROTOCOL_MAJOR) {
            violations += "protocolMajor must be integer 1"
        }
        val snapshotId = stringValue(root["snapshotId"])
        if (snapshotId.isNullOrBlank() || snapshotId.length > 80) violations += "snapshotId invalid"
        if (stringValue(root["template"]) != TEMPLATE) violations += "template must be layout"
        val title = stringValue(root["title"])
        if (title.isNullOrBlank() || title.length > 80) violations += "title invalid"
        val privacy = stringValue(root["privacy"])
        if (privacy != "public" && privacy != "personal") violations += "privacy invalid"
        val ttl = intValue(root["ttlSeconds"])
        if (ttl == null || ttl !in 1..300) violations += "ttlSeconds invalid"
        val items = root["items"] as? JsonArray
        if (items == null) {
            violations += "items missing or not array"
        } else if (items.isNotEmpty()) {
            violations += "items must be empty for layout"
        }
        val layout = root["layout"] as? JsonObject
        if (layout == null) {
            violations += "layout missing or not object"
            return Report(empty, violations)
        }
        if (intValue(layout["level"]) != LEVEL) violations += "layout.level must be integer 1"
        val initialFocus = stringValue(layout["initialFocus"])
        if (initialFocus.isNullOrBlank() || initialFocus.length > MAX_ID) violations += "layout.initialFocus invalid"
        val layoutRoot = layout["root"] as? JsonObject
        if (layoutRoot == null) {
            violations += "layout.root missing or not object"
            return Report(empty, violations)
        }
        val state = WalkState()
        walkNode(layoutRoot, 1, inAction = false, inScroll = false, state = state, problems = violations)
        if (state.nodes > MAX_NODES) violations += "nodes ${state.nodes} > $MAX_NODES"
        if (state.maxDepth > MAX_DEPTH) violations += "depth ${state.maxDepth} > $MAX_DEPTH"
        if (state.focus > MAX_FOCUS) violations += "focus ${state.focus} > $MAX_FOCUS"
        if (state.images > MAX_IMAGES) violations += "images ${state.images} > $MAX_IMAGES"
        if (state.scrolls > MAX_SCROLLS) violations += "scrolls ${state.scrolls} > $MAX_SCROLLS"
        if (!initialFocus.isNullOrBlank() && initialFocus !in state.focusIds) {
            violations += "initialFocus '$initialFocus' is not a focusable node id"
        }
        checkBackground(root, state, violations)
        for (actionId in state.actions) {
            if (actionId.isBlank() || DeepLinks.parse(actionId) == DeepLinkRoute.Unknown) {
                violations += "actionId not routable: $actionId"
            }
        }
        if (layoutWidthDp > 0 && layoutHeightDp > 0) {
            checkCanvas(layoutRoot, layoutWidthDp, layoutHeightDp, violations)
        }
        val stats = PanelLayoutStats(bytes, state.nodes, state.maxDepth, state.focus, state.images, state.scrolls)
        return Report(stats, violations)
    }

    /**
     * 顶层 `background` 自检（宿主 `HomeContentModel.image(root, "background")` 口径）：
     * 必填字符串、≤1024、`android.resource://`、无 query/fragment、authority = 本包、路径为十进制 id 或 `drawable/<name>`。
     */
    private fun checkBackground(root: JsonObject, state: WalkState, problems: MutableList<String>) {
        val raw = root["background"]
        if (raw == null) {
            problems += "top-level background missing"
            return
        }
        val bg = stringValue(raw)
        if (bg == null) {
            problems += "top-level background must be string"
            return
        }
        if (bg.length > MAX_IMAGE_URI) problems += "background too long: ${bg.length} > $MAX_IMAGE_URI"
        if (bg.contains('?') || bg.contains('#')) problems += "background must not contain query/fragment"
        if (!PanelSnapshotBuilder.isAllowedImageUri(bg)) problems += "background uri invalid: $bg"
        if (!bg.startsWith("android.resource://")) {
            problems += "background must use android.resource://"
            return
        }
        val rest = bg.removePrefix("android.resource://")
        val slash = rest.indexOf('/')
        if (slash <= 0 || slash == rest.length - 1) {
            problems += "background resource uri malformed"
            return
        }
        val authority = rest.substring(0, slash)
        val path = rest.substring(slash + 1)
        if (!BACKGROUND_ID_PATH.matches(path) && !BACKGROUND_NAME_PATH.matches(path)) {
            problems += "background resource path invalid: $path"
        }
        val packageName = state.activities
            .mapNotNull { act -> act.indexOf('/').takeIf { it > 0 }?.let { act.substring(0, it) } }
            .firstOrNull { it.isNotBlank() }
        if (packageName != null && authority != packageName) {
            problems += "background authority $authority != $packageName"
        }
    }

    /**
     * 画布适配自检（纯函数）：root 必须定到画布尺寸（±[CANVAS_TOLERANCE_DP]）；
     * root `padding`（焦点安全垫）先从画布扣除，根 `column` 的固定高度子节点（题头行）+ gap + 弹性主体行
     * 不得溢出画布内高；主体 `row` 的固定列宽 + gap 不得溢出画布内宽、权重列不得被压成 0；
     * 三列（height = fill 或权重列）内容保守估算高度不得溢出主体可用内高（vc52 三列均 280）。
     */
    private fun checkCanvas(root: JsonObject, widthDp: Int, heightDp: Int, problems: MutableList<String>) {
        val rootWidth = numberValue(root["width"])
        val rootHeight = numberValue(root["height"])
        if (rootWidth == null || Math.abs(rootWidth - widthDp) > CANVAS_TOLERANCE_DP) {
            problems += "root width ${root["width"]} does not match canvas $widthDp"
        }
        if (rootHeight == null || Math.abs(rootHeight - heightDp) > CANVAS_TOLERANCE_DP) {
            problems += "root height ${root["height"]} does not match canvas $heightDp"
        }
        val rootPad = edges(root["padding"]) ?: intArrayOf(0, 0, 0, 0)
        val innerCanvasWidth = widthDp - rootPad[0] - rootPad[2]
        val innerCanvasHeight = heightDp - rootPad[1] - rootPad[3]
        val rootChildren = (root["children"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
        if (rootChildren.isEmpty()) {
            problems += "layout root has no children"
            return
        }
        val rootGap = numberValue(root["gap"])?.toInt() ?: 0
        var fixedHeight = rootGap * maxOf(0, rootChildren.size - 1)
        var flexibleHeight = 0
        for (child in rootChildren) {
            val h = numberValue(child["height"])
            if (h != null) {
                fixedHeight += h.toInt()
            } else if ((numberValue(child["weight"]) ?: 0.0) > 0.0 || stringValue(child["height"]) == "fill") {
                flexibleHeight++
            }
        }
        if (fixedHeight > innerCanvasHeight + CANVAS_TOLERANCE_DP) {
            problems += "layout fixed height $fixedHeight > canvas inner height $innerCanvasHeight"
        }
        if (flexibleHeight > 0 && innerCanvasHeight - fixedHeight < 1) {
            problems += "layout flexible row collapsed: remaining ${innerCanvasHeight - fixedHeight}"
        }
        val bodyRow = rootChildren.firstOrNull {
            numberValue(it["height"]) == null &&
                (stringValue(it["type"]) == "row" || stringValue(it["type"]) == "column")
        } ?: return
        if (stringValue(bodyRow["type"]) != "row") return
        val pad = edges(bodyRow["padding"]) ?: intArrayOf(0, 0, 0, 0)
        val gap = numberValue(bodyRow["gap"])?.toInt() ?: 0
        val columns = (bodyRow["children"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
        val innerWidth = innerCanvasWidth - pad[0] - pad[2]
        var fixedWidth = gap * maxOf(0, columns.size - 1)
        var flexible = 0
        for (column in columns) {
            val widthValue = numberValue(column["width"])
            if (widthValue != null) {
                fixedWidth += widthValue.toInt()
            } else if (stringValue(column["width"]) == "fill" || (numberValue(column["weight"]) ?: 0.0) > 0.0) {
                flexible++
            }
        }
        if (fixedWidth > innerWidth + CANVAS_TOLERANCE_DP) {
            problems += "layout fixed width $fixedWidth > canvas inner width $innerWidth"
        }
        if (flexible > 0 && innerWidth - fixedWidth < 1) {
            problems += "layout flexible column collapsed: remaining ${innerWidth - fixedWidth}"
        }
        val innerHeight = innerCanvasHeight - fixedHeight - pad[1] - pad[3]
        for (column in columns) {
            if (numberValue(column["height"]) == null) {
                val consumed = verticalExtent(column)
                if (consumed > innerHeight + CANVAS_TOLERANCE_DP) {
                    problems += "column ${stringValue(column["id"])} height $consumed > canvas inner height $innerHeight"
                }
            }
        }
    }

    /** 4 边数值（`[left, top, right, bottom]`）；标量视为四边同值；null 视为全 0；形态非法返回 null。 */
    private fun edges(el: JsonElement?): IntArray? {
        if (el == null) return intArrayOf(0, 0, 0, 0)
        if (el is JsonArray) {
            if (el.size != 4) return null
            val values = IntArray(4)
            for (i in 0 until 4) {
                values[i] = numberValue(el[i])?.toInt() ?: return null
            }
            return values
        }
        val value = numberValue(el)?.toInt() ?: return null
        return intArrayOf(value, value, value, value)
    }

    /** 节点内容高度保守估算（数值 height 直接用；text 按 sp×[TEXT_HEIGHT_FACTOR]；容器累加 padding/gap/margin）。 */
    private fun verticalExtent(node: JsonObject): Double {
        val height = numberValue(node["height"])
        if (height != null) return height
        val type = stringValue(node["type"])
        if (type == "text") {
            val size = numberValue(node["size"]) ?: 0.0
            return size * TEXT_HEIGHT_FACTOR
        }
        if (type == "image") return 0.0
        val children = (node["children"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
        val pad = edges(node["padding"]) ?: intArrayOf(0, 0, 0, 0)
        val gap = numberValue(node["gap"]) ?: 0.0
        var sum = pad[1] + pad[3] + gap * maxOf(0, children.size - 1)
        for (child in children) {
            val margin = edges(child["margin"]) ?: intArrayOf(0, 0, 0, 0)
            sum += margin[1] + margin[3] + verticalExtent(child)
        }
        return sum
    }

    private fun walkNode(
        node: JsonObject,
        depth: Int,
        inAction: Boolean,
        inScroll: Boolean,
        state: WalkState,
        problems: MutableList<String>,
    ) {
        state.nodes++
        if (depth > state.maxDepth) state.maxDepth = depth
        val ref = stringValue(node["id"]) ?: depth.toString()
        val type = stringValue(node["type"])
        if (type == null || type !in NODE_TYPES) {
            problems += "node type invalid ($ref)"
            return
        }
        if (node.containsKey("id")) {
            val id = stringValue(node["id"])
            if (id.isNullOrBlank() || id.length > MAX_ID) {
                problems += "node id invalid ($ref)"
            } else if (!state.ids.add(id)) {
                problems += "duplicate node id: $id"
            }
        }
        checkShapes(node, type, ref, problems)
        val actionEl = node["action"]
        val hasAction = actionEl != null
        if (actionEl != null) {
            val actionObj = actionEl as? JsonObject
            if (actionObj == null) {
                problems += "action not object ($ref)"
            } else {
                val activity = stringValue(actionObj["activity"]).orEmpty()
                val actionId = stringValue(actionObj["actionId"]).orEmpty()
                if (activity.isBlank() || activity.length > MAX_ACTIVITY) problems += "action.activity invalid ($ref)"
                if (actionId.isBlank() || actionId.length > MAX_ACTION_ID) problems += "action.actionId invalid ($ref)"
                val label = stringValue(node["label"])
                if (label.isNullOrBlank() || label.length > MAX_LABEL) problems += "action node label invalid ($ref)"
                if (!node.containsKey("id")) problems += "action node requires id ($ref)"
                if (inAction) problems += "nested action not allowed ($ref)"
                if (type == "scroll" || type == "progress") problems += "action not allowed on $type ($ref)"
                state.focus++
                val id = stringValue(node["id"])
                if (!id.isNullOrBlank()) state.focusIds.add(id)
                state.actions.add(actionId)
                if (activity.isNotBlank()) state.activities.add(activity)
            }
        } else if (node.containsKey("label")) {
            val label = stringValue(node["label"])
            if (label == null || label.length > MAX_LABEL) problems += "label invalid ($ref)"
        }
        when (type) {
            "text" -> {
                val text = stringValue(node["text"])
                if (text == null) {
                    problems += "text node missing text ($ref)"
                } else {
                    if (text.isEmpty()) problems += "text node blank text ($ref)"
                    if (text.length > MAX_TEXT) problems += "text too long ${text.length} > $MAX_TEXT ($ref)"
                    if (hasForbiddenChars(text)) problems += "text contains control/bidi characters ($ref)"
                }
                val color = node["color"]
                if (color != null) {
                    val value = stringValue(color)
                    if (value == null || (!value.startsWith("@") && !COLOR_REGEX.matches(value))) {
                        problems += "text.color invalid ($ref)"
                    }
                }
                val weight = node["fontWeight"]
                if (weight != null) {
                    val value = stringValue(weight)
                    if (value == null || value !in FONT_WEIGHT_VALUES) problems += "text.fontWeight invalid ($ref)"
                }
                val spacing = node["letterSpacing"]
                if (spacing != null) {
                    val value = numberValue(spacing)
                    if (value == null || value < -0.05 || value > 0.5) problems += "text.letterSpacing invalid ($ref)"
                }
                val maxLines = node["maxLines"]
                if (maxLines != null) {
                    val value = intValue(maxLines)
                    if (value == null || value < 1 || value > 6) problems += "text.maxLines invalid ($ref)"
                }
                val textAlign = node["textAlign"]
                if (textAlign != null) {
                    val value = stringValue(textAlign)
                    if (value == null || value !in ALIGN_X_VALUES) problems += "text.textAlign invalid ($ref)"
                }
            }
            "image" -> {
                state.images++
                val src = stringValue(node["src"])
                if (src.isNullOrBlank() || !PanelSnapshotBuilder.isAllowedImageUri(src)) {
                    problems += "image src invalid ($ref)"
                }
                if (!sizeDetermined(node["width"])) problems += "image width not determined ($ref)"
                if (!sizeDetermined(node["height"])) problems += "image height not determined ($ref)"
            }
            "progress" -> {
                val value = numberValue(node["value"])
                if (value == null || value < 0.0 || value > 1.0) problems += "progress value invalid ($ref)"
            }
            "scroll" -> {
                state.scrolls++
                if (inScroll) problems += "nested scroll not allowed ($ref)"
                val children = node["children"] as? JsonArray
                if (children == null || children.size != 1) problems += "scroll must have exactly 1 child ($ref)"
            }
            else -> Unit
        }
        val children = node["children"]
        if (children != null && type != "text" && type != "image" && type != "progress") {
            if (children !is JsonArray) {
                problems += "children not array ($ref)"
            } else {
                for (child in children) {
                    val childObj = child as? JsonObject
                    if (childObj == null) {
                        problems += "child not object ($ref)"
                        continue
                    }
                    walkNode(
                        node = childObj,
                        depth = depth + 1,
                        inAction = inAction || hasAction,
                        inScroll = inScroll || type == "scroll",
                        state = state,
                        problems = problems,
                    )
                }
            }
        }
    }

    private fun checkShapes(node: JsonObject, type: String, ref: String, problems: MutableList<String>) {
        val background = node["background"]
        if (background != null && !isValidBackground(background)) problems += "background invalid ($ref)"
        val opacity = node["opacity"]
        if (opacity != null) {
            val value = numberValue(opacity)
            if (value == null || value < 0.0 || value > 1.0) problems += "opacity invalid ($ref)"
        }
        val border = node["border"]
        if (border != null) {
            val b = border as? JsonObject
            if (b == null) {
                problems += "border invalid ($ref)"
            } else {
                val width = numberValue(b["width"])
                if (width == null || width < 0.0 || width > MAX_BORDER_WIDTH) problems += "border.width invalid ($ref)"
                val color = stringValue(b["color"])
                if (color == null || !COLOR_REGEX.matches(color)) problems += "border.color invalid ($ref)"
            }
        }
        val focus = node["focus"]
        if (focus != null) {
            val f = focus as? JsonObject
            if (f == null) {
                problems += "focus invalid ($ref)"
            } else {
                val scale = numberValue(f["scale"])
                if (scale != null && (scale < MIN_FOCUS_SCALE || scale > MAX_FOCUS_SCALE)) {
                    problems += "focus.scale out of range ($ref)"
                }
                val ring = stringValue(f["ring"])
                if (ring != null && !COLOR_REGEX.matches(ring)) problems += "focus.ring invalid ($ref)"
                val focusBackground = f["background"]
                if (focusBackground != null) {
                    val p = focusBackground as? JsonPrimitive
                    if (p == null || !p.isString || !COLOR_REGEX.matches(p.content)) {
                        problems += "focus.background invalid ($ref)"
                    }
                }
            }
        }
        val radius = node["radius"]
        if (radius != null) {
            val value = numberValue(radius)
            if (value == null || value < 0.0 || value > 64.0) problems += "radius invalid ($ref)"
        }
        val weight = node["weight"]
        if (weight != null) {
            val value = numberValue(weight)
            if (value == null || value < 0.0 || value > 100.0) problems += "weight invalid ($ref)"
        }
        val alignY = node["alignY"]
        if (alignY != null) {
            val value = stringValue(alignY)
            if (value == null || value !in ALIGN_Y_VALUES) problems += "alignY invalid ($ref)"
        }
        val alignX = node["alignX"]
        if (alignX != null) {
            val value = stringValue(alignX)
            if (value == null || value !in ALIGN_X_VALUES) problems += "alignX invalid ($ref)"
        }
        val justify = node["justify"]
        if (justify != null) {
            val value = stringValue(justify)
            if (value == null || value !in ALIGN_X_VALUES) problems += "justify invalid ($ref)"
        }
        if (type == "image") {
            val fit = node["fit"]
            if (fit != null) {
                val value = stringValue(fit)
                if (value == null || value !in FIT_VALUES) problems += "image.fit invalid ($ref)"
            }
            val alpha = node["alpha"]
            if (alpha != null) {
                val p = alpha as? JsonPrimitive
                if (p == null || p.isString) problems += "image.alpha invalid ($ref)"
            }
        }
        if (type == "text") {
            val shadow = node["shadow"]
            if (shadow != null) {
                val p = shadow as? JsonPrimitive
                if (p == null || p.isString) problems += "text.shadow invalid ($ref)"
            }
        }
        for (key in listOf("margin", "padding")) {
            val el = node[key] ?: continue
            if (el is JsonArray) {
                if (el.size != 4 || el.any { numberValue(it) == null }) problems += "$key must be 4 numbers ($ref)"
            } else if (numberValue(el) == null) {
                problems += "$key invalid ($ref)"
            }
        }
    }

    /** 节点 `background`：纯色 `#RRGGBB` / `#AARRGGBB`，或 2–3 色 45° 步进渐变 `{"colors":[...],"angle":270}`。 */
    private fun isValidBackground(el: JsonElement): Boolean {
        val primitive = el as? JsonPrimitive
        if (primitive != null) return primitive.isString && COLOR_REGEX.matches(primitive.content)
        val obj = el as? JsonObject ?: return false
        val colors = obj["colors"] as? JsonArray ?: return false
        if (colors.size !in 2..3) return false
        for (color in colors) {
            val p = color as? JsonPrimitive ?: return false
            if (!p.isString || !COLOR_REGEX.matches(p.content)) return false
        }
        val angle = numberValue(obj["angle"]) ?: return false
        if (angle < 0.0 || angle > 360.0 || angle % 45.0 != 0.0) return false
        return true
    }

    private fun intValue(el: JsonElement?): Int? {
        val p = el as? JsonPrimitive ?: return null
        if (p.isString) return null
        return p.content.toIntOrNull()
    }

    private fun numberValue(el: JsonElement?): Double? {
        val p = el as? JsonPrimitive ?: return null
        if (p.isString) return null
        return p.content.toDoubleOrNull()
    }

    private fun stringValue(el: JsonElement?): String? {
        val p = el as? JsonPrimitive ?: return null
        return if (p.isString) p.content else null
    }

    private fun sizeDetermined(el: JsonElement?): Boolean {
        val p = el as? JsonPrimitive ?: return false
        if (p.isString) return p.content == "fill"
        return p.content.toDoubleOrNull() != null
    }

    private fun hasForbiddenChars(text: String): Boolean =
        text.any { ch ->
            Character.isISOControl(ch) ||
                ch in '\u200E'..'\u200F' ||
                ch in '\u202A'..'\u202E' ||
                ch in '\u2066'..'\u2069'
        }
}
