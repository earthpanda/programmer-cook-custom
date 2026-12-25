package com.yexingyu.howtocook.tv.logic

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * GenTV GHCP 1 快照模型（纯 Kotlin，可单测；0.2.8 起）。
 * 字段与约束按 `home-content-development.zh-CN.md` §5：
 * protocolMajor=1 / snapshotId≤80 / template / title≤80 / privacy / ttlSeconds 1–300 / items。
 */
@Serializable
data class PanelSnapshot(
    val protocolMajor: Int = PanelProtocol.PROTOCOL_MAJOR,
    val snapshotId: String,
    val template: String,
    val title: String,
    val privacy: String,
    val ttlSeconds: Int,
    val items: List<PanelItem>,
)

@Serializable
data class PanelItem(
    val id: String,
    val title: String,
    val subtitle: String? = null,
    val image: String? = null,
    @SerialName("showCaption") val showCaption: Boolean? = null,
    val group: String? = null,
    val activity: String? = null,
    val actionId: String? = null,
    val progress: Double? = null,
)

/** 面板卡片里用到的菜品信息（v2 映射：今晚吃什么 lead + 今日推荐 / 早餐叠卡 + 分类 / 快捷入口列表）。 */
data class PanelDish(
    val name: String,
    val difficulty: Int = 0,
    val calories: Int = 0,
    val coverCardUri: String? = null,
    val coverFullUri: String? = null,
)

data class PanelCategoryInput(
    val key: String,
    val nameZh: String,
    val count: Int,
    val coverCardUri: String? = null,
)

/** 面板快照输入（Android 侧由当前数据包 + UserStore 实时组装；纯 Kotlin 单测可直接构造）。 */
data class PanelInputs(
    val dateKey: Int,
    val activityComponent: String,
    val daily: PanelDish? = null,
    val tonight: PanelDish? = null,
    /** 0.5.0 起第 3 张叠卡改为「早餐」分类卡（原第 3 张叠卡随旧逐步引导模式一起删除）：真实计数与封面 URI。 */
    val breakfastCount: Int = 0,
    val breakfastCoverUri: String? = null,
    val categories: List<PanelCategoryInput> = emptyList(),
    /** 快捷卡「全部菜谱」：菜谱总数（真实计数）与封面 URI。 */
    val catalogCount: Int = 0,
    val catalogCoverUri: String? = null,
    val favoriteCount: Int = 0,
    val favoriteCoverUri: String? = null,
    val recentCount: Int = 0,
    val recentCoverUri: String? = null,
    val fallbackCoverUri: String? = null,
)

/**
 * 9 卡快照构建（v2 映射，1/2/3/3）：
 * 1 主卡「今晚吃什么」（真实封面 + 菜名 + 难度 / `约 N 大卡（估算）`，`howtocooktv://tonight`）；
 * 2、3 叠卡「今日推荐」（与首页 Hero 同 `yyyyMMdd` 种子，`howtocooktv://daily`）、
 *   「早餐」分类卡（0.5.0 整改①：原第 3 张叠卡随旧逐步引导模式一起删除，改为「早餐」分类卡，
 *   标题「早餐」、副标题 `元气开场 · N 道`（真实计数）、封面用早餐代表菜、`howtocooktv://category/breakfast`，
 *   槽位 / 叠卡样式 / showCaption 与改动前完全一致）；
 * 4–6 列表（group=分类）「荤菜 / 素菜 / 汤与粥」（真实数量，`howtocooktv://category/<key>`）；
 * 7–9 列表（group=快捷入口）「全部菜谱 / 我的收藏 / 最近观看」（0.2.8 口径更新：快捷第 1 项为「全部菜谱」→ `howtocooktv://catalog`，
 * 不暴露食材推荐入口；收藏 / 最近显示真实本地计数）。
 * 9 项永远齐全（无数据用静态兜底卡）；输出紧凑 JSON，UTF-8 字节数断言 ≤ 65,536；ttl 取 60。
 * 旧宿主（REQUEST 未带 `mediaGrid=true`）回落到 `media_row`（前 6 项、无 group / showCaption）。
 */
object PanelSnapshotBuilder {
    const val TITLE = "今天吃什么"
    const val PRIVACY = "personal"
    const val TTL_SECONDS = 60
    const val MAX_BYTES = 65_536
    const val MAX_ITEMS = 9
    const val GROUP_CATEGORY = "分类"
    const val GROUP_SHORTCUT = "快捷入口"
    /** 第 3 张叠卡（原进度卡槽位）：「早餐」分类卡。 */
    const val BREAKFAST_ID = "breakfast"
    const val BREAKFAST_TITLE = "早餐"
    const val BREAKFAST_SUBTITLE_LEAD = "元气开场"

    /** 第 3 列分类槽位（v2 映射：荤菜 / 素菜 / 汤与粥）。 */
    val CATEGORY_SLOTS: List<Pair<String, String>> = listOf(
        "meat_dish" to "荤菜",
        "vegetable_dish" to "素菜",
        "soup" to "汤与粥",
    )

    private const val MAX_ID = 80
    private const val MAX_TITLE = 80
    private const val MAX_SUBTITLE = 160
    private const val MAX_GROUP = 24
    private const val MAX_ACTION = 80
    private const val MAX_IMAGE = 1024
    private const val MAX_ACTIVITY = 240

    /**
     * 宿主（GenTV `com.gentv.tv.HomeContentModel.parse`）用 `org.json` 的 `get()` 逐项必读的顶层字段：
     * `protocolMajor`(int，必须 1) / `snapshotId` / `template` / `title` / `privacy` / `ttlSeconds`(int 1..300) / `items`(array)。
     * 缺任一键 → `JSONException` → `invalidSnapshot` → 宿主静默不渲染（面板区域空白）。
     * P0（v0.3.0）：`encodeDefaults=false` 曾把默认值 1 的 `protocolMajor` 省略，导致快照整体被宿主拒收。
     */
    val REQUIRED_ROOT_KEYS: List<String> = listOf(
        "protocolMajor",
        "snapshotId",
        "template",
        "title",
        "privacy",
        "ttlSeconds",
        "items",
    )

    /** 宿主逐项必读的 item 字段（`activity` / `actionId` 可缺，但 `actionId` 非空时 `activity` 必填）。 */
    val REQUIRED_ITEM_KEYS: List<String> = listOf("id", "title")

    private val json = Json {
        // P0 修复：必须显式编码默认值——protocolMajor 的默认值 = 1，若省略，宿主 integer(root,"protocolMajor",1,1) 直接 JSONException。
        encodeDefaults = true
        // 可空字段为 null 时不落入 JSON（宿主对可选字段用 has()/opt()，缺省即默认值；保持快照紧凑）
        explicitNulls = false
        ignoreUnknownKeys = true
    }

    fun snapshotId(dateKey: Int, template: String = PanelProtocol.TEMPLATE_MEDIA_GRID): String =
        if (template == PanelProtocol.TEMPLATE_MEDIA_ROW) "howtocooktv-row-$dateKey" else "howtocooktv-grid-$dateKey"

    /** 构建快照 JSON（[mediaGridSupported] = false 时回落 `media_row`，前 6 项）。 */
    fun build(inputs: PanelInputs, mediaGridSupported: Boolean = true): String {
        val template = if (mediaGridSupported) PanelProtocol.TEMPLATE_MEDIA_GRID else PanelProtocol.TEMPLATE_MEDIA_ROW
        val snapshot = PanelSnapshot(
            protocolMajor = PanelProtocol.PROTOCOL_MAJOR,
            snapshotId = snapshotId(inputs.dateKey, template),
            template = template,
            title = TITLE,
            privacy = PRIVACY,
            ttlSeconds = TTL_SECONDS,
            items = buildItems(inputs, grid = mediaGridSupported),
        )
        val text = json.encodeToString(PanelSnapshot.serializer(), snapshot)
        val bytes = text.toByteArray(Charsets.UTF_8).size
        require(bytes <= MAX_BYTES) { "panel snapshot too large: $bytes > $MAX_BYTES" }
        // 发送前按宿主 HomeContentModel.parse 的字段契约自检原始 JSON 文本（缺 protocolMajor 等必需 key 直接失败，不静默发坏快照）
        val violations = hostContractViolations(text)
        require(violations.isEmpty()) { "panel snapshot violates host contract: $violations" }
        return text
    }

    /**
     * 对照 GenTV 宿主 `HomeContentModel.parse` 对**原始 JSON 文本**做字段契约自检，返回违规列表（空 = 宿主可解析）。
     * 单测同时直接断言文本里出现 `"protocolMajor":1` 等必需 key（decode 会补默认值，不能只测 decode）。
     */
    fun hostContractViolations(text: String): List<String> {
        val problems = ArrayList<String>()
        val root = runCatching { Json.parseToJsonElement(text) }.getOrNull() as? JsonObject
            ?: return listOf("root is not a JSON object")
        for (key in REQUIRED_ROOT_KEYS) {
            if (key !in root) problems += "missing root key: $key"
        }
        val major = root["protocolMajor"] as? JsonPrimitive
        if (major == null || major.isString || major.content != "1") {
            problems += "protocolMajor must be integer 1 (got ${root["protocolMajor"]})"
        }
        val ttl = (root["ttlSeconds"] as? JsonPrimitive)?.takeIf { !it.isString }?.content?.toIntOrNull()
        if (ttl == null || ttl !in 1..300) problems += "ttlSeconds must be integer in 1..300"
        val template = (root["template"] as? JsonPrimitive)?.takeIf { it.isString }?.content
        val snapshotId = (root["snapshotId"] as? JsonPrimitive)?.takeIf { it.isString }?.content
        val title = (root["title"] as? JsonPrimitive)?.takeIf { it.isString }?.content
        val privacy = (root["privacy"] as? JsonPrimitive)?.takeIf { it.isString }?.content
        if (snapshotId.isNullOrBlank() || snapshotId.length > 80) problems += "snapshotId invalid"
        if (title.isNullOrBlank() || title.length > 80) problems += "title invalid"
        if (privacy != "public" && privacy != "personal") problems += "privacy invalid"
        if (template != PanelProtocol.TEMPLATE_MEDIA_GRID && template != PanelProtocol.TEMPLATE_MEDIA_ROW) {
            problems += "template invalid: $template"
        }
        val items = root["items"] as? JsonArray
        if (items == null) {
            problems += "items missing or not array"
            return problems
        }
        val maxItems = if (template == PanelProtocol.TEMPLATE_MEDIA_GRID) MAX_ITEMS else 6
        if (items.size > maxItems) problems += "too many items: ${items.size} > $maxItems"
        val ids = HashSet<String>()
        items.forEachIndexed { index, el ->
            val item = el as? JsonObject
            if (item == null) {
                problems += "item[$index] not an object"
                return@forEachIndexed
            }
            for (key in REQUIRED_ITEM_KEYS) if (key !in item) problems += "item[$index] missing $key"
            val id = (item["id"] as? JsonPrimitive)?.takeIf { it.isString }?.content.orEmpty()
            if (id.isBlank()) problems += "item[$index] blank id"
            if (!ids.add(id)) problems += "duplicate item id: $id"
            val itemTitle = (item["title"] as? JsonPrimitive)?.takeIf { it.isString }?.content.orEmpty()
            if (itemTitle.isBlank()) problems += "item[$index] blank title"
            val actionId = (item["actionId"] as? JsonPrimitive)?.takeIf { it.isString }?.content.orEmpty()
            val activity = (item["activity"] as? JsonPrimitive)?.takeIf { it.isString }?.content.orEmpty()
            if (actionId.isNotEmpty() && activity.isEmpty()) problems += "item[$index] actionId without activity"
            val image = (item["image"] as? JsonPrimitive)?.takeIf { it.isString }?.content
            if (!image.isNullOrEmpty() && !image.startsWith("content://") && !image.startsWith("android.resource://")) {
                problems += "item[$index] image scheme invalid"
            }
        }
        return problems
    }

    /** 构建失败时的兜底：无本地数据、无封面提示（9 张静态兜底卡，仍是合法快照）。 */
    fun fallback(dateKey: Int, activityComponent: String, mediaGridSupported: Boolean = true): String =
        build(PanelInputs(dateKey = dateKey, activityComponent = activityComponent), mediaGridSupported)

    private fun buildItems(inputs: PanelInputs, grid: Boolean): List<PanelItem> {
        val act = clean(inputs.activityComponent, MAX_ACTIVITY)
        val fallback = allowedImage(inputs.fallbackCoverUri)
        val items = ArrayList<PanelItem>(MAX_ITEMS)

        // 1) 主卡 lead：今晚吃什么（真实封面 + 菜名 + 难度/卡路里）
        val tonight = inputs.tonight
        items += PanelItem(
            id = "tonight",
            title = clean(tonight?.name ?: "今晚吃什么", MAX_TITLE),
            subtitle = clean(if (tonight != null) "今晚吃什么 · ${meta(tonight)}" else "随机帮我选一道", MAX_SUBTITLE),
            image = allowedImage(tonight?.coverFullUri ?: tonight?.coverCardUri) ?: fallback,
            activity = act,
            actionId = DeepLinks.ACTION_TONIGHT,
        )

        // 2) 叠卡：今日推荐（与首页 Hero 同 yyyyMMdd 种子）
        val daily = inputs.daily
        items += PanelItem(
            id = "daily",
            title = clean(daily?.name ?: "今日推荐", MAX_TITLE),
            subtitle = clean(if (daily != null) "今日推荐 · ${meta(daily)}" else "与首页今日推荐同一道", MAX_SUBTITLE),
            image = allowedImage(daily?.coverFullUri ?: daily?.coverCardUri) ?: fallback,
            showCaption = true,
            activity = act,
            actionId = DeepLinks.ACTION_DAILY,
        )

        // 3) 叠卡：早餐分类卡（0.5.0：替换原进度卡槽位；真实计数 + 早餐代表封面 + 分类深链）
        val breakfastCount = inputs.breakfastCount.coerceAtLeast(0)
        val breakfastSubtitle = if (breakfastCount > 0) {
            "$BREAKFAST_SUBTITLE_LEAD · $breakfastCount 道"
        } else {
            BREAKFAST_SUBTITLE_LEAD
        }
        items += PanelItem(
            id = BREAKFAST_ID,
            title = BREAKFAST_TITLE,
            subtitle = clean(breakfastSubtitle, MAX_SUBTITLE),
            image = allowedImage(inputs.breakfastCoverUri) ?: fallback,
            showCaption = true,
            activity = act,
            actionId = DeepLinks.categoryAction(BREAKFAST_ID),
        )

        // 4–6) 分类列表：荤菜 / 素菜 / 汤与粥（group=分类）
        for ((key, defaultName) in CATEGORY_SLOTS) {
            val category = inputs.categories.firstOrNull { it.key == key }
            val count = category?.count ?: 0
            items += PanelItem(
                id = "cat-$key",
                title = clean(category?.nameZh?.ifBlank { defaultName } ?: defaultName, MAX_TITLE),
                subtitle = if (count > 0) "$count 道菜" else "暂无",
                image = allowedImage(category?.coverCardUri) ?: fallback,
                group = if (grid) GROUP_CATEGORY else null,
                activity = act,
                actionId = DeepLinks.categoryAction(key),
            )
        }

        // 7–9) 快捷入口列表（group=快捷入口）：全部菜谱 / 我的收藏 / 最近观看
        items += PanelItem(
            id = "catalog",
            title = "全部菜谱",
            subtitle = if (inputs.catalogCount > 0) "共 ${inputs.catalogCount} 道 · 全部分类" else "全部分类",
            image = allowedImage(inputs.catalogCoverUri) ?: fallback,
            group = if (grid) GROUP_SHORTCUT else null,
            activity = act,
            actionId = DeepLinks.ACTION_CATALOG,
        )
        items += PanelItem(
            id = "favorites",
            title = "我的收藏",
            subtitle = if (inputs.favoriteCount > 0) "已收藏 ${inputs.favoriteCount} 道" else "还没有收藏",
            image = allowedImage(inputs.favoriteCoverUri) ?: fallback,
            group = if (grid) GROUP_SHORTCUT else null,
            activity = act,
            actionId = DeepLinks.ACTION_FAVORITES,
        )
        items += PanelItem(
            id = "recent",
            title = "最近观看",
            subtitle = if (inputs.recentCount > 0) "最近看过 ${inputs.recentCount} 道" else "还没有记录",
            image = allowedImage(inputs.recentCoverUri) ?: fallback,
            group = if (grid) GROUP_SHORTCUT else null,
            activity = act,
            actionId = DeepLinks.ACTION_RECENT,
        )

        val selected = if (grid) items else items.take(6)
        return selected.map { item ->
            item.copy(
                id = clean(item.id, MAX_ID),
                title = clean(item.title, MAX_TITLE),
                subtitle = item.subtitle?.let { clean(it, MAX_SUBTITLE) }?.takeIf { it.isNotEmpty() },
                group = if (grid) item.group?.let { clean(it, MAX_GROUP) }?.takeIf { it.isNotEmpty() } else null,
                showCaption = if (grid) item.showCaption else null,
                activity = item.activity?.let { clean(it, MAX_ACTIVITY) }?.takeIf { it.isNotEmpty() },
                actionId = item.actionId?.let { clean(it, MAX_ACTION) }?.takeIf { it.isNotEmpty() },
                progress = if (grid) item.progress else null,
            )
        }
    }

    private fun meta(dish: PanelDish): String {
        val stars = "★".repeat(dish.difficulty.coerceIn(1, 5))
        // WP4.5 估算标注：卡路里统一「约 N 大卡（估算）」（与 Hero / 详情 / 卡片文案一致）
        return if (dish.calories > 0) "$stars · 约 ${dish.calories} 大卡（估算）" else stars
    }

    /** 去掉 ISO 控制字符与双向控制字符、裁剪空白并限制 UTF-16 长度（不切断代理对）。 */
    internal fun clean(raw: String, maxLength: Int): String {
        val out = StringBuilder(raw.length)
        for (ch in raw) {
            val bad = Character.isISOControl(ch) ||
                ch in '\u200E'..'\u200F' ||
                ch in '\u202A'..'\u202E' ||
                ch in '\u2066'..'\u2069'
            out.append(if (bad) ' ' else ch)
        }
        var text = out.toString().trim()
        if (text.length > maxLength) text = text.substring(0, maxLength).trimEnd()
        while (text.isNotEmpty() && text.last().isHighSurrogate()) text = text.dropLast(1)
        return text
    }

    /** 受限图片 URI：只接受 `content://` 或 `android.resource://`，不含 query / fragment，长度 ≤ 1024。 */
    fun isAllowedImageUri(uri: String?): Boolean {
        val text = uri?.trim().orEmpty()
        if (text.isEmpty() || text.length > MAX_IMAGE) return false
        if (!text.startsWith("content://") && !text.startsWith("android.resource://")) return false
        if (text.contains('?') || text.contains('#')) return false
        return text.none { it.code < 0x20 || it.isWhitespace() }
    }

    private fun allowedImage(uri: String?): String? =
        uri?.trim()?.takeIf { it.isNotEmpty() && it.length <= MAX_IMAGE && isAllowedImageUri(it) }
}

/**
 * 面板封面 `content://` URI 约定（纯 Kotlin 可单测）：
 * `content://<packageName>.covers/cover/<card|full>/<URL 编码后的封面文件名>`
 * （无 query / fragment；文件名由 [PanelCoverProvider] 在当前数据包 covers/ 或 covers/full/ 里按名匹配）。
 */
object PanelCoverUris {
    const val AUTHORITY_SUFFIX = ".covers"

    fun authority(packageName: String): String = "$packageName$AUTHORITY_SUFFIX"

    fun cardUri(packageName: String, coverFile: String?): String? = uri(packageName, coverFile, full = false)

    fun fullUri(packageName: String, coverFile: String?): String? = uri(packageName, coverFile, full = true)

    fun uri(packageName: String, coverFile: String?, full: Boolean): String? {
        val path = coverFile?.trim().orEmpty()
        if (path.isEmpty()) return null
        val name = path.substringAfterLast('/')
        if (!isSafeFileName(name)) return null
        val variant = if (full) "full" else "card"
        return "content://${authority(packageName)}/cover/$variant/${DeepLinks.encodeComponent(name)}"
    }

    /** 只允许纯文件名（`.webp` 结尾、无路径分隔符 / `..` / 控制字符；Provider 按目录列表精确匹配）。 */
    fun isSafeFileName(name: String): Boolean {
        if (name.isEmpty() || name.length > 200) return false
        if (!name.endsWith(".webp", ignoreCase = true)) return false
        if (name.contains('/') || name.contains('\\') || name.contains("..")) return false
        if (name.startsWith(".")) return false
        return name.none { it.code < 0x20 }
    }
}
