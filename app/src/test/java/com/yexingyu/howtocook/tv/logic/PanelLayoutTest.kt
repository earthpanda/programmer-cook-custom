package com.yexingyu.howtocook.tv.logic

import com.yexingyu.howtocook.tv.data.DirectoryAssetSource
import com.yexingyu.howtocook.tv.data.Recipe
import com.yexingyu.howtocook.tv.data.RecipeRepository
import com.yexingyu.howtocook.tv.data.RecipeRepositoryTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.net.URLDecoder

/**
 * GenTV GHCP 1 声明式 `layout` 快照（vc52 概念 A「收窄收矮居中：root 留白 [86,4,86,80]、内容区 976×280dp、
 * 三列 292/372/280、右栏 2×2 方格 135×135」；纯 Kotlin，不联网）：
 * - 节点 / 深度 / 焦点 / image / scroll / bytes 硬限制与 node-plan 统计（vc53 删题头辅助语后 60 / 6 / 10 / 11 / 0）；
 * - root padding [86,4,86,80]：左右各收 86 dp（129 px）、底 80 dp（120 px），内容 976×280 dp（1464×420 px）；
 * - 右栏 4 分类 2×2 宫格磁贴（135×135，图标 40×40，分类名 16.5 sp bold + 计数 12 sp medium），
 *   四分类 id / action 仍为 荤菜 / 素菜 / 汤与粥 / 早餐，不含「水产 / 甜品」；
 * - 三列等高：root padding top 4 + 题头 48 + gap 8 → top 60 / bottom 340 / height 280（差值 0）；
 * - 顶层 `background`（整屏背景 URI）写入位置与合法性；色板 / ring / 背景 URI 仍沿用 vc48（零改动）；
 * - 动态绑定：0 收藏 →「还没有收藏」、null 分钟省略、`{n}` 被替换、真实数量、兜底图 / 兜底文案；
 * - 能力协商：REQUEST 带 `layout>=1` ↔ 不带的两种响应互斥，旧模板（media_grid / media_row）不回归；
 * - action 目标全部可被 [DeepLinks] 解析；image URI（content:// 与 android.resource:// 十进制 / 名称兜底）合法；
 * - 画布自适应：设计基 1148×420 dp，真机 1148×420 → k = 1；缩放其它值 / 缺省 / 限幅；
 * - `PanelLayout.check()` 纯函数自检能抓出坏快照；真实 `recipes.json` 数据可产出合法布局。
 * - vc50：`a_hero` / `a_recent` 有真实菜谱 id 时 action = 该菜详情深链 `DeepLinks.recipeAction(id)`（tonight / recent 为 null
 *   或 id 缺失时回落 `howtocooktv://tonight` / `howtocooktv://recent`）；`a_daily` 保持 `howtocooktv://daily`；
 *   MainActivity 源码护栏：Recipe / Daily 分支都进 DetailActivity。
 * - vc51：dishAction 优先 `DeepLinks.recipeActionCompact(id)`（原样 id、≤80）；vc52 保留该修复不变。
 * - vc53：整段删掉题头辅助语「离线私房菜谱 · N 道」text 节点（节点 61 → 60、text 26 → 25）；
 *   题头品牌区只剩 印章 + eyebrow + 主标题，快照 / 题头内不再出现「离线私房菜谱」。
 */
class PanelLayoutTest {

    private val pkg = "com.yexingyu.howtocook.tv"
    private val activity = "com.yexingyu.howtocook.tv/.MainActivity"

    private val fakeIds = linkedMapOf(
        "panel_bg_midnight_ceramic_warm" to 0x7F0B0001,
        "seal_a_gold" to 0x7F0B0002,
        "panel_entry_fav_a" to 0x7F0B0003,
        "panel_entry_catalog_a" to 0x7F0B0004,
        "panel_entry_search_a" to 0x7F0B0005,
        "panel_hero_tonight" to 0x7F0B0006,
        "panel_entry_daily" to 0x7F0B0007,
        "panel_entry_recent" to 0x7F0B0008,
        "ic_cat_huncai" to 0x7F0B0009,
        "ic_cat_sucai" to 0x7F0B000A,
        "ic_cat_tangzhou" to 0x7F0B000D,
        "ic_cat_zaocan" to 0x7F0B000C,
    )
    private val resources = PanelLayoutResourceIds(fakeIds)

    private fun dish(
        id: String,
        name: String,
        difficulty: Int = 4,
        calories: Int = 570,
        minutes: Int? = 40,
        summary: String = "家常风味描述",
        file: String = "test__$name",
    ): PanelLayoutDish = PanelLayoutDish(
        id = id,
        name = name,
        difficulty = difficulty,
        calories = calories,
        estimatedMinutes = minutes,
        summary = summary,
        coverCardUri = PanelCoverUris.cardUri(pkg, "covers/$file-480.webp"),
        coverFullUri = PanelCoverUris.fullUri(pkg, "covers/full/$file-960.webp"),
    )

    private val fullInputs = PanelLayoutInputs(
        dateKey = 20261225,
        activityComponent = activity,
        packageName = pkg,
        hero = dish(
            id = "aquatic/红烧鱼",
            name = "红烧鱼",
            difficulty = 4,
            calories = 570,
            minutes = 40,
            summary = "红烧鱼是一道家常风味浓郁的经典菜，咸鲜微甜，鱼肉嫩滑入味，属于大众喜爱的中式烧菜。" +
                "鱼肉富含优质蛋白和不饱和脂肪酸，营养易吸收。制作时需要处理生鱼和油煎，步骤稍多，对新手有一定挑战，" +
                "但跟着菜谱操作也能成功。从备料到出锅，大约需要 40 分钟。",
            file = "aquatic__红烧鱼",
        ),
        daily = dish(
            id = "meat_dish/宫保鸡丁/宫保鸡丁",
            name = "宫保鸡丁",
            difficulty = 4,
            calories = 1790,
            minutes = 90,
            summary = "这道川味名菜以糊辣荔枝味见长。",
            file = "meat_dish__宫保鸡丁__宫保鸡丁",
        ),
        recent = dish(
            id = "vegetable_dish/酸辣土豆丝",
            name = "酸辣土豆丝",
            difficulty = 2,
            calories = 374,
            minutes = 20,
            summary = "酸辣开胃的经典家常菜。",
            file = "vegetable_dish__酸辣土豆丝",
        ),
        favoriteCount = 3,
        catalogCount = 374,
        categoryCounts = mapOf(
            "meat_dish" to 111,
            "vegetable_dish" to 65,
            "soup" to 24,
            "breakfast" to 25,
        ),
    )

    private fun parse(text: String): JsonObject = Json.parseToJsonElement(text).jsonObject

    private fun layoutRoot(text: String): JsonObject =
        parse(text).getValue("layout").jsonObject.getValue("root").jsonObject

    private fun collectNodes(node: JsonObject, out: MutableList<JsonObject> = ArrayList()): List<JsonObject> {
        out += node
        (node["children"] as? JsonArray)?.forEach { child ->
            (child as? JsonObject)?.let { collectNodes(it, out) }
        }
        return out
    }

    private fun allNodes(text: String): List<JsonObject> = collectNodes(layoutRoot(text))

    private fun nodeById(text: String, id: String): JsonObject =
        allNodes(text).first { it.str("id") == id }

    private fun JsonObject.str(key: String): String? =
        (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content

    private fun JsonObject.requiredStr(key: String): String =
        str(key) ?: error("missing string field $key in $this")

    private fun JsonObject.texts(): List<String> =
        childrenOrEmpty(this)
            .mapNotNull { it as? JsonObject }
            .filter { it.str("type") == "text" }
            .map { it.requiredStr("text") }

    private fun childrenOrEmpty(node: JsonObject): List<JsonElement> =
        (node["children"] as? JsonArray)?.toList() ?: emptyList()

    private fun childrenObjects(node: JsonObject): List<JsonObject> =
        childrenOrEmpty(node).map { it as JsonObject }

    private fun resourceUri(name: String): String = "android.resource://$pkg/${fakeIds.getValue(name)}"

    private fun imageSrcs(text: String): List<String> =
        allNodes(text).filter { it.str("type") == "image" }.map { it.requiredStr("src") }

    private fun backgroundOf(text: String): String = parse(text).requiredStr("background")

    private fun JsonObject.gradientColors(): List<String> =
        getValue("colors").jsonArray.map { it.jsonPrimitive.content }

    private fun JsonObject.gradientAngle(): Int =
        getValue("angle").jsonPrimitive.content.toInt()

    private fun JsonObject.opacityOf(): Double =
        getValue("opacity").jsonPrimitive.content.toDouble()

    private fun JsonObject.imageSrc(): String =
        ((getValue("children").jsonArray.first() as JsonObject)).requiredStr("src")

    private fun headerOf(text: String): JsonObject =
        (layoutRoot(text).getValue("children").jsonArray[0] as JsonObject)

    private fun bodyOf(text: String): JsonObject =
        (layoutRoot(text).getValue("children").jsonArray[1] as JsonObject)

    private fun bodyColumns(text: String): List<JsonObject> =
        bodyOf(text).getValue("children").jsonArray.map { it as JsonObject }

    // ------------------------------------------------------------------------------------------

    @Test
    fun buildsLayoutSnapshotMatchingDesignLimitsAndStructure() {
        val text = PanelLayout.build(fullInputs, resources)
        val bytes = text.toByteArray(Charsets.UTF_8).size
        assertFalse("紧凑 JSON 不应带换行", text.contains('\n'))
        assertFalse("不写 null", text.contains("null"))
        assertTrue("UTF-8 字节应 ≤ 65536（实际 $bytes）", bytes <= PanelLayout.MAX_BYTES)
        assertEquals(emptyList<String>(), PanelLayout.check(text))
        assertEquals("1148×420 画布自检", emptyList<String>(), PanelLayout.check(text, 1148, 420))

        val stats = PanelLayout.stats(text)
        assertEquals("GENTV-BOTTOM-TEXT 紧凑 UTF-8 字节 10568（≤ 65536）", 10568, stats.bytes)
        assertEquals("vc53 节点数 60（vc52 61 删题头辅助语 1 个 text）", 60, stats.nodes)
        assertEquals("最大深度 6（root→body→col_cat→row→tile→image）", 6, stats.maxDepth)
        assertEquals("可获焦 10（hero + 5 入口 + 4 分类）", 10, stats.focusable)
        assertEquals("image 11（印章 1 + hero 1 + 入口 3 + 搜索 1 + 分类 4）", 11, stats.images)
        assertEquals(0, stats.scrolls)
        assertTrue(stats.nodes <= PanelLayout.MAX_NODES)
        assertTrue(stats.maxDepth <= PanelLayout.MAX_DEPTH)
        assertTrue(stats.focusable <= PanelLayout.MAX_FOCUS)
        assertTrue(stats.images <= PanelLayout.MAX_IMAGES)
        assertTrue(stats.scrolls <= PanelLayout.MAX_SCROLLS)

        val root = parse(text)
        assertEquals("1", root.getValue("protocolMajor").jsonPrimitive.content)
        assertFalse("protocolMajor 必须是 JSON 整数", root.getValue("protocolMajor").jsonPrimitive.isString)
        assertEquals("howtocooktv-layout-20261225", root.requiredStr("snapshotId"))
        assertEquals("layout", root.requiredStr("template"))
        assertEquals("今晚吃什么 · 墨瓷深夜食堂", root.requiredStr("title"))
        assertEquals("personal", root.requiredStr("privacy"))
        assertEquals(60, root.getValue("ttlSeconds").jsonPrimitive.content.toInt())
        assertEquals(0, root.getValue("items").jsonArray.size)
        assertFalse("顶层不应再出现 initialFocus", root.containsKey("initialFocus"))

        // 顶层 background（与 template / items / layout 同级，不在 layout 内）
        val background = root.requiredStr("background")
        assertEquals("vc48 暖暮胡桃背景资源", resourceUri("panel_bg_midnight_ceramic_warm"), background)
        assertTrue("background 应 ≤1024 字符", background.length <= PanelLayout.MAX_IMAGE_URI)
        assertTrue("background 应为本包 android.resource://", background.startsWith("android.resource://$pkg/"))
        assertFalse("background 不得带 query/fragment", background.contains('?') || background.contains('#'))
        assertTrue("background 必须合法 image URI", PanelSnapshotBuilder.isAllowedImageUri(background))
        val layout = root.getValue("layout").jsonObject
        assertFalse("background 不应写在 layout 内", layout.containsKey("background"))

        assertEquals(1, layout.getValue("level").jsonPrimitive.content.toInt())
        assertEquals("a_hero", layout.requiredStr("initialFocus"))
        val tree = layout.getValue("root").jsonObject
        assertEquals("column", tree.requiredStr("type"))
        assertEquals("a_root", tree.requiredStr("id"))
        assertEquals(1148, tree.getValue("width").jsonPrimitive.content.toInt())
        assertEquals(420, tree.getValue("height").jsonPrimitive.content.toInt())
        assertEquals("vc52 root 焦点安全垫 [86,4,86,80]", listOf(86, 4, 86, 80), tree.getValue("padding").jsonArray.map { it.jsonPrimitive.content.toInt() })
        assertEquals("题头与三列间距", 8, tree.getValue("gap").jsonPrimitive.content.toInt())
        assertFalse("根节点透明（无整块背景）", tree.containsKey("background"))
        assertEquals(2, childrenOrEmpty(tree).size)

        // 通栏题头行（48 dp 高、gap 16）：左 292 品牌区 + 中 372「食帖入口」+ 右 280「风味分类」
        val header = headerOf(text)
        assertEquals("row", header.requiredStr("type"))
        assertEquals("fill", header.requiredStr("width"))
        assertEquals(48, header.getValue("height").jsonPrimitive.content.toInt())
        assertEquals(16, header.getValue("gap").jsonPrimitive.content.toInt())
        val headerChildren = childrenObjects(header)
        assertEquals(3, headerChildren.size)

        val brand = headerChildren[0]
        assertEquals("row", brand.requiredStr("type"))
        assertEquals(292, brand.getValue("width").jsonPrimitive.content.toInt())
        assertEquals(48, brand.getValue("height").jsonPrimitive.content.toInt())
        assertEquals("center", brand.requiredStr("alignY"))
        assertEquals(8, brand.getValue("gap").jsonPrimitive.content.toInt())
        val brandChildren = childrenObjects(brand)
        assertEquals("vc53 品牌区只剩 印章 + eyebrow/主标题（辅助语整段删除）", 2, brandChildren.size)
        val seal = brandChildren[0]
        assertEquals("image", seal.requiredStr("type"))
        assertEquals(resourceUri("seal_a_gold"), seal.requiredStr("src"))
        assertEquals("vc52 印章 36×36", 36, seal.getValue("width").jsonPrimitive.content.toInt())
        assertEquals(36, seal.getValue("height").jsonPrimitive.content.toInt())
        assertEquals("vc52 印章圆角 18", 18, seal.getValue("radius").jsonPrimitive.content.toInt())
        assertEquals("cover", seal.requiredStr("fit"))
        assertEquals("vc48 印章 opacity 0.92", 0.92, seal.opacityOf(), 0.0001)
        val titleColumn = brandChildren[1]
        assertEquals("column", titleColumn.requiredStr("type"))
        assertEquals(1, titleColumn.getValue("gap").jsonPrimitive.content.toInt())
        val titleTexts = childrenObjects(titleColumn)
        assertEquals(2, titleTexts.size)
        assertEquals("HOWTOCOOK TV · 深夜食堂", titleTexts[0].requiredStr("text"))
        assertEquals("vc52 Eyebrow 10 sp", 10.0, titleTexts[0].getValue("size").jsonPrimitive.content.toDouble(), 0.001)
        assertEquals("medium", titleTexts[0].requiredStr("fontWeight"))
        assertEquals("vc48 香槟暖金眉题", "#D2AF76", titleTexts[0].requiredStr("color"))
        assertEquals(0.1, titleTexts[0].getValue("letterSpacing").jsonPrimitive.content.toDouble(), 0.0001)
        assertEquals(false, (titleTexts[0]["shadow"] as JsonPrimitive).booleanOrNull)
        assertEquals("今晚吃什么", titleTexts[1].requiredStr("text"))
        assertEquals("vc52 主标题 20 sp", 20.0, titleTexts[1].getValue("size").jsonPrimitive.content.toDouble(), 0.001)
        assertEquals("bold", titleTexts[1].requiredStr("fontWeight"))
        assertEquals("vc48 暖象牙主标题", "#F3EAD8", titleTexts[1].requiredStr("color"))
        assertEquals(false, (titleTexts[1]["shadow"] as JsonPrimitive).booleanOrNull)
        // vc53：题头整段不再有辅助语节点（无「离线私房菜谱」/ 题头内无任何「离线」文本）
        assertFalse("快照不得再含「离线私房菜谱」", text.contains("离线私房菜谱"))
        for (textNode in collectNodes(header).filter { it.str("type") == "text" }) {
            val value = textNode.requiredStr("text")
            assertFalse("题头 text 不得再含「离线」：$value", value.contains("离线"))
        }
        assertEquals(
            "题头 text 只剩 eyebrow + 主标题 + 两个区段小标题",
            listOf("HOWTOCOOK TV · 深夜食堂", "今晚吃什么", "食帖入口", "风味分类"),
            collectNodes(header).filter { it.str("type") == "text" }.map { it.requiredStr("text") },
        )

        for ((index, label) in listOf(1 to "食帖入口", 2 to "风味分类")) {
            val section = headerChildren[index]
            assertEquals("column", section.requiredStr("type"))
            assertEquals(if (index == 1) 372 else 280, section.getValue("width").jsonPrimitive.content.toInt())
            assertEquals(48, section.getValue("height").jsonPrimitive.content.toInt())
            assertEquals("end", section.requiredStr("justify"))
            assertEquals(listOf(label), section.texts())
            val sectionText = childrenObjects(section).first()
            assertEquals("vc52 区段标题 12 sp", 12.0, sectionText.getValue("size").jsonPrimitive.content.toDouble(), 0.001)
            assertEquals("bold", sectionText.requiredStr("fontWeight"))
            assertEquals("vc48 香槟暖金区段眉题", "#D2AF76", sectionText.requiredStr("color"))
            assertEquals(listOf(2, 0, 0, 2), sectionText.getValue("margin").jsonArray.map { it.jsonPrimitive.content.toInt() })
            assertEquals(false, (sectionText["shadow"] as JsonPrimitive).booleanOrNull)
        }

        // 主体行：三列（hero 292 / middle 372 / right 280，gap 16）等高
        val body = bodyOf(text)
        assertEquals("row", body.requiredStr("type"))
        assertEquals(1, body.getValue("weight").jsonPrimitive.content.toInt())
        assertEquals(16, body.getValue("gap").jsonPrimitive.content.toInt())
        assertFalse("主体行不写死高度（weight 1 占满题头以下剩余高度）", body.containsKey("height"))
        val columns = bodyColumns(text)
        assertEquals(3, columns.size)
        val hero = columns[0]
        val middle = columns[1]
        val categories = columns[2]

        // 左栏 Hero（今晚主推，292 × fill）
        assertEquals("column", hero.requiredStr("type"))
        assertEquals("a_hero", hero.requiredStr("id"))
        assertEquals(292, hero.getValue("width").jsonPrimitive.content.toInt())
        assertEquals("fill", hero.requiredStr("height"))
        val heroBg = hero.getValue("background").jsonObject
        assertEquals("vc48 Hero 270° 双色暖渐变", listOf("#DE261D16", "#D41B1511"), heroBg.gradientColors())
        assertEquals(270, heroBg.gradientAngle())
        assertFalse("gradient angle 必须是 JSON 整数", heroBg.getValue("angle").jsonPrimitive.isString)
        assertEquals("vc52 Hero radius 13", 13, hero.getValue("radius").jsonPrimitive.content.toInt())
        assertEquals(1.0, hero.getValue("border").jsonObject.getValue("width").jsonPrimitive.content.toDouble(), 0.0001)
        assertEquals("#33D4AF7A", hero.getValue("border").jsonObject.requiredStr("color"))
        assertEquals("vc52 Hero padding 10", 10, hero.getValue("padding").jsonPrimitive.content.toInt())
        assertEquals("今晚吃什么：红烧鱼，难度4星，约570大卡，40分钟", hero.requiredStr("label"))
        assertEquals(activity, hero.getValue("action").jsonObject.requiredStr("activity"))
        // vc50：今晚主推大卡 action = 该菜详情深链（点开进 DetailActivity，不再只是「换一道」）
        assertEquals(
            DeepLinks.recipeAction("aquatic/红烧鱼"),
            hero.getValue("action").jsonObject.requiredStr("actionId"),
        )
        assertEquals(
            DeepLinkRoute.Recipe("aquatic/红烧鱼"),
            DeepLinks.parse(hero.getValue("action").jsonObject.requiredStr("actionId")),
        )
        val heroFocus = hero.getValue("focus").jsonObject
        assertEquals(1.03, heroFocus.getValue("scale").jsonPrimitive.content.toDouble(), 0.0001)
        assertEquals("vc48 柔暖香槟金焦点环", "#F2D99C", heroFocus.requiredStr("ring"))
        assertEquals("#ED2C221A", heroFocus.requiredStr("background"))
        val heroChildren = childrenObjects(hero)
        assertEquals(5, heroChildren.size)
        val heroImage = heroChildren[0]
        assertEquals("image", heroImage.requiredStr("type"))
        assertEquals(PanelCoverUris.fullUri(pkg, "covers/full/aquatic__红烧鱼-960.webp"), heroImage.requiredStr("src"))
        assertEquals("fill", heroImage.requiredStr("width"))
        assertEquals("vc52 Hero 封面高 172", 172, heroImage.getValue("height").jsonPrimitive.content.toInt())
        assertEquals("vc52 Hero 封面圆角 9", 9, heroImage.getValue("radius").jsonPrimitive.content.toInt())
        assertEquals("cover", heroImage.requiredStr("fit"))
        assertEquals("vc48 Hero 照片压亮 opacity 0.86", 0.86, heroImage.opacityOf(), 0.0001)
        assertTrue("hero image opacity < 1", heroImage.opacityOf() < 1.0)
        assertEquals(
            listOf(
                "红烧鱼 · 今晚主推",
                "难度 ★★★★ · 约 570 大卡 · 40 分钟",
                "红烧鱼是一道家常风味浓郁的经典菜",
            ),
            hero.texts(),
        )
        assertEquals("vc52 Hero 菜名 17.5 sp", 17.5, heroChildren[1].getValue("size").jsonPrimitive.content.toDouble(), 0.001)
        assertEquals("bold", heroChildren[1].requiredStr("fontWeight"))
        assertEquals("#F3EAD8", heroChildren[1].requiredStr("color"))
        assertEquals(listOf(2, 8, 2, 0), heroChildren[1].getValue("margin").jsonArray.map { it.jsonPrimitive.content.toInt() })
        assertEquals("vc52 Hero 元数据 11.5 sp", 11.5, heroChildren[2].getValue("size").jsonPrimitive.content.toDouble(), 0.001)
        assertEquals("#D2AF76", heroChildren[2].requiredStr("color"))
        assertEquals(listOf(2, 3, 2, 0), heroChildren[2].getValue("margin").jsonArray.map { it.jsonPrimitive.content.toInt() })
        val divider = heroChildren[3]
        assertEquals("box", divider.requiredStr("type"))
        assertEquals("fill", divider.requiredStr("width"))
        assertEquals(1, divider.getValue("height").jsonPrimitive.content.toInt())
        assertEquals("#24E5D2B8", divider.requiredStr("background"))
        assertEquals(listOf(2, 6, 2, 5), divider.getValue("margin").jsonArray.map { it.jsonPrimitive.content.toInt() })
        assertEquals("vc52 Hero 简介 11.5 sp", 11.5, heroChildren[4].getValue("size").jsonPrimitive.content.toDouble(), 0.001)
        assertEquals("#C9B9A3", heroChildren[4].requiredStr("color"))
        assertEquals(listOf(2, 0, 2, 0), heroChildren[4].getValue("margin").jsonArray.map { it.jsonPrimitive.content.toInt() })

        // 中栏 col_mid（372 × fill，gap 8）：2×2 入口卡（每行 116，gap 10，单卡 181 宽）+ 轻量搜索行（32）
        assertEquals("column", middle.requiredStr("type"))
        assertEquals("col_mid", middle.requiredStr("id"))
        assertEquals(372, middle.getValue("width").jsonPrimitive.content.toInt())
        assertEquals("fill", middle.requiredStr("height"))
        assertEquals(8, middle.getValue("gap").jsonPrimitive.content.toInt())
        val middleChildren = childrenObjects(middle)
        assertEquals(3, middleChildren.size)
        for (rowIndex in listOf(0, 1)) {
            val row = middleChildren[rowIndex]
            assertEquals("row", row.requiredStr("type"))
            assertEquals("fill", row.requiredStr("width"))
            assertEquals("vc54 入口行高 116", 116, row.getValue("height").jsonPrimitive.content.toInt())
            assertEquals("vc52 入口行 gap 10", 10, row.getValue("gap").jsonPrimitive.content.toInt())
            assertEquals(2, childrenOrEmpty(row).size)
        }

        val daily = nodeById(text, "a_daily")
        assertEquals("column", daily.requiredStr("type"))
        assertEquals(1, daily.getValue("weight").jsonPrimitive.content.toInt())
        assertEquals("fill", daily.requiredStr("height"))
        assertEquals("vc48 暖炭胡桃入口卡底", "#CC221A15", daily.requiredStr("background"))
        assertEquals("vc52 入口卡 radius 11", 11, daily.getValue("radius").jsonPrimitive.content.toInt())
        assertEquals(1.0, daily.getValue("border").jsonObject.getValue("width").jsonPrimitive.content.toDouble(), 0.0001)
        assertEquals("#1AEAD9C2", daily.getValue("border").jsonObject.requiredStr("color"))
        assertEquals("GENTV-BOTTOM-TEXT 入口卡 padding [5,4,5,4]", "[5,4,5,4]", daily.getValue("padding").toString())
        assertEquals(listOf("今日推荐", "宫保鸡丁 · 90 分钟"), daily.texts())
        assertEquals("今日推荐：宫保鸡丁", daily.requiredStr("label"))
        assertEquals("howtocooktv://daily", daily.getValue("action").jsonObject.requiredStr("actionId"))
        assertEquals(PanelCoverUris.cardUri(pkg, "covers/meat_dish__宫保鸡丁__宫保鸡丁-480.webp"), daily.imageSrc())
        val dailyFocus = daily.getValue("focus").jsonObject
        assertEquals(1.04, dailyFocus.getValue("scale").jsonPrimitive.content.toDouble(), 0.0001)
        assertEquals("#F2D99C", dailyFocus.requiredStr("ring"))
        assertEquals("#E82E231B", dailyFocus.requiredStr("background"))
        val dailyChildren = childrenObjects(daily)
        val entryImage = dailyChildren[0]
        assertEquals("fill", entryImage.requiredStr("width"))
        assertEquals("GENTV-BOTTOM-TEXT 入口图高 68", 68, entryImage.getValue("height").jsonPrimitive.content.toInt())
        assertEquals("vc52 入口图 radius 7", 7, entryImage.getValue("radius").jsonPrimitive.content.toInt())
        assertEquals("cover", entryImage.requiredStr("fit"))
        assertEquals("vc48 入口照片 opacity 0.85", 0.85, entryImage.opacityOf(), 0.0001)
        assertEquals("vc54 入口标题 12.5 sp", 12.5, dailyChildren[1].getValue("size").jsonPrimitive.content.toDouble(), 0.001)
        assertEquals("bold", dailyChildren[1].requiredStr("fontWeight"))
        assertEquals("#F3EAD8", dailyChildren[1].requiredStr("color"))
        assertEquals(listOf(2, 2, 0, 0), dailyChildren[1].getValue("margin").jsonArray.map { it.jsonPrimitive.content.toInt() })
        assertEquals("vc54 入口副标题 10 sp", 10.0, dailyChildren[2].getValue("size").jsonPrimitive.content.toDouble(), 0.001)
        assertEquals("#C9B9A3", dailyChildren[2].requiredStr("color"))
        assertEquals(listOf(2, 1, 0, 0), dailyChildren[2].getValue("margin").jsonArray.map { it.jsonPrimitive.content.toInt() })

        val recent = nodeById(text, "a_recent")
        assertEquals(listOf("最近观看", "酸辣土豆丝 · 20 分钟"), recent.texts())
        assertEquals("最近观看：酸辣土豆丝", recent.requiredStr("label"))
        // vc50：最近观看有首条 → 该菜详情深链；无记录时才回落列表页
        assertEquals(
            DeepLinks.recipeAction("vegetable_dish/酸辣土豆丝"),
            recent.getValue("action").jsonObject.requiredStr("actionId"),
        )
        assertEquals(
            DeepLinkRoute.Recipe("vegetable_dish/酸辣土豆丝"),
            DeepLinks.parse(recent.getValue("action").jsonObject.requiredStr("actionId")),
        )
        assertEquals(PanelCoverUris.cardUri(pkg, "covers/vegetable_dish__酸辣土豆丝-480.webp"), recent.imageSrc())
        assertEquals(0.85, childrenObjects(recent).first().opacityOf(), 0.0001)

        val fav = nodeById(text, "a_fav")
        assertEquals(listOf("我的收藏", "已藏 3 道"), fav.texts())
        assertEquals("我的收藏：查看已收藏菜谱", fav.requiredStr("label"))
        assertEquals("howtocooktv://favorites", fav.getValue("action").jsonObject.requiredStr("actionId"))
        assertEquals(resourceUri("panel_entry_fav_a"), fav.imageSrc())
        assertEquals("vc48 静态入口图 opacity 0.90", 0.9, childrenObjects(fav).first().opacityOf(), 0.0001)
        assertEquals(1.04, fav.getValue("focus").jsonObject.getValue("scale").jsonPrimitive.content.toDouble(), 0.0001)

        val catalog = nodeById(text, "a_catalog")
        assertEquals(listOf("全部菜谱", "374 道离线菜谱"), catalog.texts())
        assertEquals("全部菜谱：374道离线菜谱", catalog.requiredStr("label"))
        assertEquals("howtocooktv://catalog", catalog.getValue("action").jsonObject.requiredStr("actionId"))
        assertEquals(resourceUri("panel_entry_catalog_a"), catalog.imageSrc())
        assertEquals(0.9, childrenObjects(catalog).first().opacityOf(), 0.0001)

        val search = nodeById(text, "a_search")
        assertEquals("row", search.requiredStr("type"))
        assertEquals("vc54 搜索条高 32", 32, search.getValue("height").jsonPrimitive.content.toInt())
        assertEquals("vc48 轻烟胡桃搜索条底", "#B31F1813", search.requiredStr("background"))
        assertEquals("vc52 搜索条 radius 9", 9, search.getValue("radius").jsonPrimitive.content.toInt())
        assertEquals(1.0, search.getValue("border").jsonObject.getValue("width").jsonPrimitive.content.toDouble(), 0.0001)
        assertEquals("#14EAD9C2", search.getValue("border").jsonObject.requiredStr("color"))
        assertEquals(listOf(10, 4, 12, 4), search.getValue("padding").jsonArray.map { it.jsonPrimitive.content.toInt() })
        assertEquals("center", search.requiredStr("alignY"))
        assertEquals("vc52 搜索条 gap 8", 8, search.getValue("gap").jsonPrimitive.content.toInt())
        assertEquals("寻味：搜索菜谱或食材", search.requiredStr("label"))
        assertEquals(listOf("寻味 · 搜索菜谱或食材", "去搜索 ›"), search.texts())
        assertEquals("howtocooktv://search", search.getValue("action").jsonObject.requiredStr("actionId"))
        assertEquals("#F2D99C", search.getValue("focus").jsonObject.requiredStr("ring"))
        assertEquals("#E02B211A", search.getValue("focus").jsonObject.requiredStr("background"))
        val searchImage = search.getValue("children").jsonArray.first() as JsonObject
        assertEquals(resourceUri("panel_entry_search_a"), searchImage.requiredStr("src"))
        assertEquals("vc54 搜索缩略图 39×22", 39, searchImage.getValue("width").jsonPrimitive.content.toInt())
        assertEquals(22, searchImage.getValue("height").jsonPrimitive.content.toInt())
        assertEquals(5, searchImage.getValue("radius").jsonPrimitive.content.toInt())
        assertEquals("cover", searchImage.requiredStr("fit"))
        assertEquals(0.9, searchImage.opacityOf(), 0.0001)
        val searchTexts = childrenObjects(search).drop(1)
        assertEquals(1, searchTexts[0].getValue("weight").jsonPrimitive.content.toInt())
        assertEquals("vc52 搜索正文 12 sp", 12.0, searchTexts[0].getValue("size").jsonPrimitive.content.toDouble(), 0.001)
        assertEquals("medium", searchTexts[0].requiredStr("fontWeight"))
        assertEquals("vc48 暖亚麻白搜索正文", "#E5D9C5", searchTexts[0].requiredStr("color"))
        assertEquals("vc52 去搜索 11.5 sp", 11.5, searchTexts[1].getValue("size").jsonPrimitive.content.toDouble(), 0.001)
        assertEquals("bold", searchTexts[1].requiredStr("fontWeight"))
        assertEquals("vc48 单一香槟暖金强调", "#D2AF76", searchTexts[1].requiredStr("color"))

        // 右栏 2×2 方正宫格（280 × fill，gap 10：2 行 × 每行 135，行内 gap 10；每格 135×135）；无水产 / 甜品
        assertEquals("column", categories.requiredStr("type"))
        assertEquals("col_cat", categories.requiredStr("id"))
        assertEquals(280, categories.getValue("width").jsonPrimitive.content.toInt())
        assertEquals("fill", categories.requiredStr("height"))
        assertEquals(10, categories.getValue("gap").jsonPrimitive.content.toInt())
        val categoryGridRows = childrenObjects(categories)
        assertEquals(2, categoryGridRows.size)
        for (gridRow in categoryGridRows) {
            assertEquals("row", gridRow.requiredStr("type"))
            assertEquals("fill", gridRow.requiredStr("width"))
            assertEquals("vc52 分类行高 135（135×135 方格）", 135, gridRow.getValue("height").jsonPrimitive.content.toInt())
            assertEquals("vc52 分类行 gap 10", 10, gridRow.getValue("gap").jsonPrimitive.content.toInt())
            assertEquals(2, childrenOrEmpty(gridRow).size)
        }
        // 2×2 网格顺序（焦点顺序）：上排 荤菜 / 素菜，下排 汤与粥 / 早餐
        assertEquals(
            listOf("a_cat_meat_dish", "a_cat_vegetable_dish", "a_cat_soup", "a_cat_breakfast"),
            categoryGridRows.flatMap { childrenObjects(it) }.map { it.requiredStr("id") },
        )

        val expectedRows = listOf(
            Triple("meat_dish", "荤菜", 111) to "ic_cat_huncai",
            Triple("vegetable_dish", "素菜", 65) to "ic_cat_sucai",
            Triple("soup", "汤与粥", 24) to "ic_cat_tangzhou",
            Triple("breakfast", "早餐", 25) to "ic_cat_zaocan",
        )
        for ((spec, iconName) in expectedRows) {
            val (key, nameZh, count) = spec
            val tile = nodeById(text, "a_cat_$key")
            assertEquals("column", tile.requiredStr("type"))
            assertEquals(1, tile.getValue("weight").jsonPrimitive.content.toInt())
            assertEquals("fill", tile.requiredStr("height"))
            assertEquals("vc48 分类磁贴暖炭底", "#B8211A15", tile.requiredStr("background"))
            assertEquals("vc52 分类磁贴 radius 11", 11, tile.getValue("radius").jsonPrimitive.content.toInt())
            assertEquals(1.0, tile.getValue("border").jsonObject.getValue("width").jsonPrimitive.content.toDouble(), 0.0001)
            assertEquals("#16EAD9C2", tile.getValue("border").jsonObject.requiredStr("color"))
            assertEquals("vc52 分类磁贴 padding 10", 10, tile.getValue("padding").jsonPrimitive.content.toInt())
            assertEquals("center", tile.requiredStr("justify"))
            assertEquals("vc52 分类磁贴 gap 3", 3, tile.getValue("gap").jsonPrimitive.content.toInt())
            assertEquals("${nameZh}分类：$count 道菜谱", tile.requiredStr("label"))
            assertEquals("howtocooktv://category/$key", tile.getValue("action").jsonObject.requiredStr("actionId"))
            val focus = tile.getValue("focus").jsonObject
            assertEquals(1.04, focus.getValue("scale").jsonPrimitive.content.toDouble(), 0.0001)
            assertEquals("#F2D99C", focus.requiredStr("ring"))
            assertEquals("#E02B211A", focus.requiredStr("background"))
            assertEquals(listOf(nameZh, "$count 道"), tile.texts())
            val tileChildren = childrenObjects(tile)
            assertEquals(3, tileChildren.size)
            val icon = tileChildren[0]
            assertEquals("image", icon.requiredStr("type"))
            assertEquals(resourceUri(iconName), icon.requiredStr("src"))
            assertEquals("vc52 分类图标 40×40", 40, icon.getValue("width").jsonPrimitive.content.toInt())
            assertEquals(40, icon.getValue("height").jsonPrimitive.content.toInt())
            assertEquals("contain", icon.requiredStr("fit"))
            assertEquals(true, (icon["alpha"] as JsonPrimitive).booleanOrNull)
            assertEquals("vc48 分类图标白碗柔化 opacity 0.84", 0.84, icon.opacityOf(), 0.0001)
            assertEquals("center", icon.requiredStr("alignX"))
            assertEquals(listOf(0, 0, 0, 2), icon.getValue("margin").jsonArray.map { it.jsonPrimitive.content.toInt() })
            val nameText = tileChildren[1]
            assertEquals("text", nameText.requiredStr("type"))
            assertEquals("bold", nameText.requiredStr("fontWeight"))
            assertFalse("vc49 分类名不再 weight 拉伸", nameText.containsKey("weight"))
            assertEquals("vc52 分类名字号 16.5sp", 16.5, nameText.getValue("size").jsonPrimitive.content.toDouble(), 0.001)
            assertEquals("#F3EAD8", nameText.requiredStr("color"))
            assertEquals(1, nameText.getValue("maxLines").jsonPrimitive.content.toInt())
            assertEquals("center", nameText.requiredStr("textAlign"))
            assertEquals("center", nameText.requiredStr("alignX"))
            val countText = tileChildren[2]
            assertEquals("text", countText.requiredStr("type"))
            assertEquals("vc52 计数 12sp", 12.0, countText.getValue("size").jsonPrimitive.content.toDouble(), 0.001)
            assertEquals("medium", countText.requiredStr("fontWeight"))
            assertEquals("#C9B9A3", countText.requiredStr("color"))
            assertEquals(1, countText.getValue("maxLines").jsonPrimitive.content.toInt())
            assertEquals("center", countText.requiredStr("textAlign"))
            assertEquals("center", countText.requiredStr("alignX"))
        }

        // 节点 id 集合（根 + 两列 + 10 个可点入口）
        val ids = allNodes(text).mapNotNull { it.str("id") }.toSet()
        assertEquals(
            setOf(
                "a_root", "col_mid", "col_cat",
                "a_hero", "a_daily", "a_recent", "a_fav", "a_catalog", "a_search",
                "a_cat_meat_dish", "a_cat_vegetable_dish", "a_cat_soup", "a_cat_breakfast",
            ),
            ids,
        )
        assertEquals("id 不应重复", ids.size, allNodes(text).mapNotNull { it.str("id") }.size)

        // 10 个可点节点统一 focus ring #F2D99C；全部 text 节点 shadow=false
        val focusNodes = allNodes(text).filter { it.containsKey("action") }
        assertEquals(10, focusNodes.size)
        for (node in focusNodes) {
            assertEquals("#F2D99C", node.getValue("focus").jsonObject.requiredStr("ring"))
        }
        val textNodes = allNodes(text).filter { it.str("type") == "text" }
        assertEquals("vc53 text 节点 25（vc52 26 删题头辅助语）", 25, textNodes.size)
        for (node in textNodes) {
            assertEquals(false, (node["shadow"] as JsonPrimitive).booleanOrNull)
        }
    }

    @Test
    fun threeColumnsShareTop60Bottom340Height280AndFourCategoriesOnly() {
        val text = PanelLayout.build(fullInputs.copy(layoutWidthDp = 1148, layoutHeightDp = 420), resources)
        assertEquals(emptyList<String>(), PanelLayout.check(text, 1148, 420))

        // 纵轴（vc52）：root padding.top 4 + 题头 48 + root gap 8 = 60；420 - padding.bottom 80 = 340；高 280
        val root = layoutRoot(text)
        val rootPad = root.getValue("padding").jsonArray.map { it.jsonPrimitive.content.toInt() }
        val headerHeight = headerOf(text).getValue("height").jsonPrimitive.content.toInt()
        val bodyGap = root.getValue("gap").jsonPrimitive.content.toInt()
        val top = rootPad[1] + headerHeight + bodyGap
        val bottom = 420 - rootPad[3]
        val height = bottom - top
        assertEquals("root padding [86,4,86,80]", listOf(86, 4, 86, 80), rootPad)
        assertEquals(60, top)
        assertEquals(340, bottom)
        assertEquals(280, height)
        // 内容区（含三列）976 × 280 dp = 1464 × 420 px：root 左右各收 86 dp
        assertEquals(976, 1148 - rootPad[0] - rootPad[2])
        assertEquals(280, 420 - rootPad[1] - rootPad[3] - headerHeight - bodyGap)

        // 三列同处一个 weight=1 的主体行，且 height 均为 fill → 三列 top / bottom / height 完全一致（差值 0）
        val body = bodyOf(text)
        assertEquals(1, body.getValue("weight").jsonPrimitive.content.toInt())
        assertFalse(body.containsKey("height"))
        val columns = bodyColumns(text)
        assertEquals(3, columns.size)
        assertEquals(listOf("a_hero", "col_mid", "col_cat"), columns.map { it.requiredStr("id") })
        for (column in columns) {
            assertEquals("fill", column.requiredStr("height"))
            assertFalse(column.containsKey("weight"))
        }

        // 横轴（vc52）：86 + 292 + 16 + 372 + 16 + 280 + 86 = 1148（左右安全垫各 86、列 gap 16）
        val widths = columns.map { it.getValue("width").jsonPrimitive.content.toInt() }
        val colGap = body.getValue("gap").jsonPrimitive.content.toInt()
        assertEquals(listOf(292, 372, 280), widths)
        assertEquals(16, colGap)
        assertEquals(1148 - rootPad[0] - rootPad[2], widths.sum() + colGap * 2)
        assertEquals(976, widths.sum() + colGap * 2)

        // 题头三个子块与三列左缘一一对齐（宽度 292 / 372 / 280）
        val headerWidths = childrenObjects(headerOf(text)).map { it.getValue("width").jsonPrimitive.content.toInt() }
        assertEquals(widths, headerWidths)

        // 中栏内部（vc54）：116 + 8 + 116 + 8 + 32 = 280
        val midChildren = childrenObjects(columns[1])
        val midGap = columns[1].getValue("gap").jsonPrimitive.content.toInt()
        val midSum = midChildren.sumOf { it.getValue("height").jsonPrimitive.content.toInt() } +
            midGap * (midChildren.size - 1)
        assertEquals(116 + 8 + 116 + 8 + 32, midSum)
        assertEquals(280, midSum)

        // 右栏内部（vc52）：2 行 × 135 + gap 10 = 280（2×2 宫格，等高填满）；每行 2 格 135×135（weight 1 + fill）
        val catChildren = childrenObjects(columns[2])
        val catGap = columns[2].getValue("gap").jsonPrimitive.content.toInt()
        val catSum = catChildren.sumOf { it.getValue("height").jsonPrimitive.content.toInt() } +
            catGap * (catChildren.size - 1)
        assertEquals(2, catChildren.size)
        assertEquals(10, catGap)
        assertEquals(280, catSum)
        for (gridRow in catChildren) {
            assertEquals("vc52 每行 135 高（135×135 方格）", 135, gridRow.getValue("height").jsonPrimitive.content.toInt())
            assertEquals(10, gridRow.getValue("gap").jsonPrimitive.content.toInt())
            val tiles = childrenObjects(gridRow)
            assertEquals(2, tiles.size)
            // 280 = 135 + 10 + 135；两格 weight 1 等宽 135
            assertEquals(280, gridRow.getValue("height").jsonPrimitive.content.toInt() * 2 + gridRow.getValue("gap").jsonPrimitive.content.toInt())
            for (tile in tiles) {
                assertEquals(1, tile.getValue("weight").jsonPrimitive.content.toInt())
                assertEquals("fill", tile.requiredStr("height"))
            }
        }

        // 左栏 Hero（vc52）：padding 10×2 + 封面 172 + 菜名/元数据/分隔线/简介保守高度 ≤ 280（且无明显空洞）
        val heroChildren = childrenObjects(columns[0])
        val heroPad = columns[0].getValue("padding").jsonPrimitive.content.toInt()
        assertEquals(10, heroPad)
        val heroUsed = heroPad * 2 +
            heroChildren[0].getValue("height").jsonPrimitive.content.toInt() +
            (8 + 17.5 * 1.3) + (3 + 11.5 * 1.3) + (6 + 5 + 1) + (11.5 * 1.3)
        assertTrue("Hero 内容保守高度 $heroUsed 应 ≤ 280", heroUsed <= 280.0)
        assertTrue("Hero 内容保守高度 $heroUsed 应 ≥ 260（填满无大空洞）", heroUsed >= 260.0)

        // 分类 4 行顺序固定：荤菜 → 素菜 → 汤与粥 → 早餐；水产 / 甜品节点与 action 必须不存在
        assertEquals(
            listOf("meat_dish", "vegetable_dish", "soup", "breakfast"),
            PanelLayout.CATEGORY_ROWS.map { it.key },
        )
        assertEquals(
            listOf("荤菜", "素菜", "汤与粥", "早餐"),
            PanelLayout.CATEGORY_ROWS.map { it.nameZh },
        )
        assertEquals(
            listOf("ic_cat_huncai", "ic_cat_sucai", "ic_cat_tangzhou", "ic_cat_zaocan"),
            PanelLayout.CATEGORY_ROWS.map { it.icon },
        )
        for (gone in listOf("水产", "甜品", "a_cat_aquatic", "a_cat_dessert", "category/aquatic", "category/dessert")) {
            assertFalse("vc47 面板不得再出现 $gone", text.contains(gone))
        }
        assertEquals(4, allNodes(text).count { it.str("id")?.startsWith(PanelLayout.ID_CAT_PREFIX) == true })
    }

    /**
     * vc52 收窄收矮居中几何自检（对照 `vc52/A/node-plan.json` + `geometry.md`）：
     * 画布 1148×420 dp（1920×1080 实机原点 X0=99px / Y0=190px，density=1.5），
     * 内容左 86（x228px）/ 右 1062（x1692px）/ 顶 60（y280px）/ 底 340（y700px）/ 高 280（420px），
     * 底距 dock（y858px）≈ 158px；三列 292/372/280（gap 16）与右栏 2×2 方格 135×135（gap 10）；
     * 焦点环外扩（hero 1.03 → 4.38dp 单边、分类 1.04 → 2.70dp 单边）全部小于 root 留白，零裁切零重叠。
     */
    @Test
    fun vc52ContentAreaIsNarrowedCenteredWithinFocusSafeArea() {
        val text = PanelLayout.build(fullInputs.copy(layoutWidthDp = 1148, layoutHeightDp = 420), resources)
        assertEquals(emptyList<String>(), PanelLayout.check(text, 1148, 420))

        val root = layoutRoot(text)
        val pad = root.getValue("padding").jsonArray.map { it.jsonPrimitive.content.toInt() }
        assertEquals("root padding [86,4,86,80]", listOf(86, 4, 86, 80), pad)

        val headerHeight = headerOf(text).getValue("height").jsonPrimitive.content.toInt()
        val rootGap = root.getValue("gap").jsonPrimitive.content.toInt()
        val top = pad[1] + headerHeight + rootGap
        val bottom = 420 - pad[3]
        val height = bottom - top
        assertEquals("内容顶 60 dp（y280 px）", 60, top)
        assertEquals("内容底 340 dp（y700 px）", 340, bottom)
        assertEquals("内容高 280 dp（420 px）", 280, height)
        assertEquals("距 dock（858 px）≈ 158 px", 158, 858 - (190 + bottom * 3 / 2))

        val columns = bodyColumns(text)
        val colGap = bodyOf(text).getValue("gap").jsonPrimitive.content.toInt()
        val widths = columns.map { it.getValue("width").jsonPrimitive.content.toInt() }
        assertEquals("三列 292/372/280", listOf(292, 372, 280), widths)
        assertEquals("三列 gap 16", 16, colGap)
        val lefts = IntArray(3)
        lefts[0] = pad[0]
        lefts[1] = lefts[0] + widths[0] + colGap
        lefts[2] = lefts[1] + widths[1] + colGap
        val rights = intArrayOf(lefts[0] + widths[0], lefts[1] + widths[1], lefts[2] + widths[2])
        assertEquals("a_hero 左 86 / 右 378", listOf(86, 378), listOf(lefts[0], rights[0]))
        assertEquals("col_mid 左 394 / 右 766", listOf(394, 766), listOf(lefts[1], rights[1]))
        assertEquals("col_cat 左 782 / 1062", listOf(782, 1062), listOf(lefts[2], rights[2]))
        assertEquals("内容区宽 976 dp（1464 px）", 976, rights[2] - lefts[0])
        // 1920×1080 实机像素：x228..1692 / y280..700
        assertEquals(228, 99 + lefts[0] * 3 / 2)
        assertEquals(1692, 99 + rights[2] * 3 / 2)
        assertEquals(280, 190 + top * 3 / 2)
        assertEquals(700, 190 + bottom * 3 / 2)

        // 右栏 2×2 方格：每格 135×135（rows 135 + gap 10 + rows 135 = 280）
        val catRows = childrenObjects(columns[2])
        assertEquals(2, catRows.size)
        assertEquals(10, columns[2].getValue("gap").jsonPrimitive.content.toInt())
        for (row in catRows) {
            assertEquals("fill", row.requiredStr("width"))
            assertEquals(135, row.getValue("height").jsonPrimitive.content.toInt())
            assertEquals(10, row.getValue("gap").jsonPrimitive.content.toInt())
            val tiles = childrenObjects(row)
            assertEquals(2, tiles.size)
            for (tile in tiles) {
                assertEquals(1, tile.getValue("weight").jsonPrimitive.content.toInt())
                assertEquals("fill", tile.requiredStr("height"))
            }
        }

        // 焦点环安全区：三种 focus.scale 外扩量（单边 dp）均小于所在留白 / 列间 gap，零裁切零重叠
        val hero = nodeById(text, "a_hero")
        val heroScale = hero.getValue("focus").jsonObject.getValue("scale").jsonPrimitive.content.toDouble()
        val heroExpand = 292 * (heroScale - 1.0) / 2
        val heroExpandY = 280 * (heroScale - 1.0) / 2
        assertTrue("Hero 环外扩 $heroExpand ≤ root 左右留白 ${pad[0]}", heroExpand <= pad[0])
        assertTrue("Hero 环外扩 $heroExpandY ≤ 底部留白 ${pad[3]}", heroExpandY <= pad[3])
        assertTrue("Hero 环外扩 $heroExpandY ≤ 卡片顶留白 $top", heroExpandY <= top)
        val tileScale = nodeById(text, "a_cat_meat_dish").getValue("focus").jsonObject
            .getValue("scale").jsonPrimitive.content.toDouble()
        val tileExpand = 135 * (tileScale - 1.0) / 2
        assertTrue("分类格环外扩 $tileExpand ≤ root 左右留白 ${pad[0]}", tileExpand <= pad[0])
        assertTrue("分类格环外扩 $tileExpand ≤ 内部 gap 10", tileExpand * 2 <= 10.0)
        // 列间 gap 16 ≥ 相邻两列环外扩之和（hero 4.38 + 入口卡 3.62 = 8.0）
        val entryExpand = 181 * 0.04 / 2
        assertTrue("列间 gap 16 容纳双方焦点环外扩", heroExpand + entryExpand <= colGap)
    }

    @Test
    fun dynamicBindingReplacesPlaceholdersAndOmitsMissingFields() {
        // 0 收藏 / 无最近记录 / hero 字段全缺 / daily 缺时长
        val inputs = PanelLayoutInputs(
            dateKey = 20261225,
            activityComponent = activity,
            packageName = pkg,
            hero = PanelLayoutDish(name = "红烧鱼", difficulty = 0, calories = 0, estimatedMinutes = null, summary = ""),
            daily = PanelLayoutDish(name = "宫保鸡丁", difficulty = 4, calories = 1790, estimatedMinutes = null),
            recent = null,
            favoriteCount = 0,
            catalogCount = 374,
            categoryCounts = mapOf("soup" to 0),
        )
        val text = PanelLayout.build(inputs, resources)
        assertEquals(emptyList<String>(), PanelLayout.check(text))
        assertEquals("0 收藏→还没有收藏", listOf("我的收藏", "还没有收藏"), nodeById(text, "a_fav").texts())
        assertEquals("0 最近→暂无浏览记录", listOf("最近观看", "暂无浏览记录"), nodeById(text, "a_recent").texts())
        assertEquals("最近观看：暂无浏览记录", nodeById(text, "a_recent").requiredStr("label"))
        assertEquals(resourceUri("panel_entry_recent"), nodeById(text, "a_recent").imageSrc())
        assertEquals(
            "无真实菜谱 id（tonight 缺失）→ hero 回落 ACTION_TONIGHT",
            DeepLinks.ACTION_TONIGHT,
            nodeById(text, "a_hero").getValue("action").jsonObject.requiredStr("actionId"),
        )
        assertEquals(
            "无最近记录 → recent 回落 ACTION_RECENT",
            DeepLinks.ACTION_RECENT,
            nodeById(text, "a_recent").getValue("action").jsonObject.requiredStr("actionId"),
        )
        assertEquals("null 分钟省略", listOf("今日推荐", "宫保鸡丁"), nodeById(text, "a_daily").texts())

        val hero = nodeById(text, "a_hero")
        assertEquals(listOf("红烧鱼 · 今晚主推"), hero.texts())
        assertEquals("今晚吃什么：红烧鱼", hero.requiredStr("label"))
        assertEquals(resourceUri("panel_hero_tonight"), hero.imageSrc())
        // 元数据 / 分隔线 / 简介 3 个节点整段省略 → 60 - 3 = 57
        assertEquals(57, PanelLayout.stats(text).nodes)

        // 分类 count=0 → 暂无；未提供计数的分类同样「暂无」
        assertEquals(listOf("汤与粥", "暂无"), nodeById(text, "a_cat_soup").texts())
        assertEquals("汤与粥分类", nodeById(text, "a_cat_soup").requiredStr("label"))
        assertEquals(listOf("荤菜", "暂无"), nodeById(text, "a_cat_meat_dish").texts())
        assertEquals("荤菜分类", nodeById(text, "a_cat_meat_dish").requiredStr("label"))

        // 非 0 收藏 → 已藏 {n} 道（{n} 必须被替换）；有值但 null 分钟的最近记录只留菜名
        val replaced = PanelLayout.build(
            fullInputs.copy(
                favoriteCount = 12,
                recent = PanelLayoutDish(name = "酸辣土豆丝", difficulty = 2, calories = 374, estimatedMinutes = null),
            ),
            resources,
        )
        assertEquals(listOf("我的收藏", "已藏 12 道"), nodeById(replaced, "a_fav").texts())
        assertFalse("占位 {n} 必须被替换", replaced.contains("{n}"))
        assertEquals(listOf("最近观看", "酸辣土豆丝"), nodeById(replaced, "a_recent").texts())
        assertEquals(
            "有记录但无菜谱 id → recent 仍回落 ACTION_RECENT",
            DeepLinks.ACTION_RECENT,
            nodeById(replaced, "a_recent").getValue("action").jsonObject.requiredStr("actionId"),
        )

        // 元数据逐段省略：只留存在的片段
        val onlyMinutes = PanelLayout.build(
            fullInputs.copy(hero = PanelLayoutDish(name = "红烧鱼", difficulty = 0, calories = 0, estimatedMinutes = 40, summary = "")),
            resources,
        )
        assertEquals(listOf("红烧鱼 · 今晚主推", "40 分钟"), nodeById(onlyMinutes, "a_hero").texts())
        val onlyStars = PanelLayout.build(
            fullInputs.copy(hero = PanelLayoutDish(name = "红烧鱼", difficulty = 2, calories = 0, estimatedMinutes = null, summary = "")),
            resources,
        )
        assertEquals(listOf("红烧鱼 · 今晚主推", "难度 ★★"), nodeById(onlyStars, "a_hero").texts())
        val onlyCalories = PanelLayout.build(
            fullInputs.copy(hero = PanelLayoutDish(name = "红烧鱼", difficulty = 0, calories = 570, estimatedMinutes = null, summary = "")),
            resources,
        )
        assertEquals(listOf("红烧鱼 · 今晚主推", "约 570 大卡"), nodeById(onlyCalories, "a_hero").texts())

        // 全部菜谱 使用真实数量；catalogCount=0 时不编造 0 道（vc53：题头辅助语已整段删除，不再随 catalogCount 变化）
        assertFalse("vc53 题头辅助语已删除", text.contains("离线私房菜谱"))
        val zeroCatalog = PanelLayout.build(inputs.copy(catalogCount = 0), resources)
        assertFalse("vc53 题头辅助语已删除", zeroCatalog.contains("离线私房菜谱"))
        assertEquals(listOf("全部菜谱", "查看全部分类"), nodeById(zeroCatalog, "a_catalog").texts())
        assertEquals("全部菜谱", nodeById(zeroCatalog, "a_catalog").requiredStr("label"))
        val otherCount = PanelLayout.build(fullInputs.copy(catalogCount = 100), resources)
        assertFalse("vc53 题头辅助语已删除", otherCount.contains("离线私房菜谱"))
        assertEquals(listOf("全部菜谱", "100 道离线菜谱"), nodeById(otherCount, "a_catalog").texts())

        // Hero 简介截断：≤26 字，超长加「…」
        val longSummary = PanelLayout.heroSummary("一".repeat(40))
        assertEquals(PanelLayout.SUMMARY_MAX_CHARS, longSummary.length)
        assertTrue(longSummary.endsWith("…"))
        assertEquals("红烧鱼是一道家常风味浓郁的经典菜", PanelLayout.heroSummary("红烧鱼是一道家常风味浓郁的经典菜，咸鲜微甜。"))
        assertEquals("", PanelLayout.heroSummary("   "))
    }

    @Test
    fun fallbackLayoutUsesStaticTextsAndFallbackResources() {
        val text = PanelLayout.fallback(20261225, activity, pkg, resources)
        assertEquals(emptyList<String>(), PanelLayout.check(text))
        assertEquals("1148×420 兜底也合法", emptyList<String>(), PanelLayout.check(text, 1148, 420))
        assertEquals(resourceUri("panel_bg_midnight_ceramic_warm"), backgroundOf(text))

        val hero = nodeById(text, "a_hero")
        assertEquals(listOf("今晚吃什么"), hero.texts())
        assertEquals("今晚吃什么", hero.requiredStr("label"))
        assertEquals(resourceUri("panel_hero_tonight"), hero.imageSrc())
        assertEquals(
            "兜底快照（tonight=null）hero action 保留 ACTION_TONIGHT",
            DeepLinks.ACTION_TONIGHT,
            hero.getValue("action").jsonObject.requiredStr("actionId"),
        )
        assertEquals(DeepLinkRoute.Tonight, DeepLinks.parse(hero.getValue("action").jsonObject.requiredStr("actionId")))

        val daily = nodeById(text, "a_daily")
        assertEquals(listOf("今日推荐", "与首页今日推荐同一道"), daily.texts())
        assertEquals(resourceUri("panel_entry_daily"), daily.imageSrc())
        assertEquals(DeepLinks.ACTION_DAILY, daily.getValue("action").jsonObject.requiredStr("actionId"))

        val recent = nodeById(text, "a_recent")
        assertEquals(listOf("最近观看", "暂无浏览记录"), recent.texts())
        assertEquals(resourceUri("panel_entry_recent"), recent.imageSrc())
        assertEquals(
            "兜底快照（recent=null）recent action 保留 ACTION_RECENT",
            DeepLinks.ACTION_RECENT,
            recent.getValue("action").jsonObject.requiredStr("actionId"),
        )

        assertEquals(listOf("我的收藏", "还没有收藏"), nodeById(text, "a_fav").texts())
        assertEquals(listOf("全部菜谱", "查看全部分类"), nodeById(text, "a_catalog").texts())
        assertFalse("vc53 题头辅助语已删除", text.contains("离线私房菜谱"))
        assertEquals(4, PanelLayout.CATEGORY_ROWS.size)
        for (row in PanelLayout.CATEGORY_ROWS) {
            assertEquals(listOf(row.nameZh, "暂无"), nodeById(text, "a_cat_${row.key}").texts())
            assertEquals("${row.nameZh}分类", nodeById(text, "a_cat_${row.key}").requiredStr("label"))
        }
        val stats = PanelLayout.stats(text)
        assertEquals(57, stats.nodes)
        assertEquals(10, stats.focusable)
        assertEquals(11, stats.images)
        assertEquals(6, stats.maxDepth)
        assertEquals(0, stats.scrolls)
        assertTrue(stats.bytes <= PanelLayout.MAX_BYTES)
    }

    @Test
    fun layoutAndLegacyTemplatesAreMutuallyExclusiveAndCapabilityNegotiated() {
        // 能力字段协商（绝不按版本号）：layout>=1 优先；否则 mediaGrid；否则 media_row
        assertEquals("layout", PanelProtocol.selectTemplate(1, true))
        assertEquals("layout", PanelProtocol.selectTemplate(1, false))
        assertEquals("layout", PanelProtocol.selectTemplate(2, false))
        assertEquals("media_grid", PanelProtocol.selectTemplate(null, true))
        assertEquals("media_grid", PanelProtocol.selectTemplate(0, true))
        assertEquals("media_row", PanelProtocol.selectTemplate(null, false))
        assertEquals("media_row", PanelProtocol.selectTemplate(0, false))
        assertEquals(0, PanelProtocol.layoutLevel(null))
        assertTrue(PanelProtocol.supportsLayout(1))
        assertFalse(PanelProtocol.supportsLayout(0))
        assertFalse(PanelProtocol.supportsLayout(null))
        assertEquals("layout", PanelProtocol.TEMPLATE_LAYOUT)
        assertEquals("layout", PanelProtocol.BUNDLE_LAYOUT)
        assertEquals("layoutWidthDp", PanelProtocol.BUNDLE_LAYOUT_WIDTH_DP)
        assertEquals("layoutHeightDp", PanelProtocol.BUNDLE_LAYOUT_HEIGHT_DP)
        assertEquals("media_grid", PanelProtocol.fallbackTemplate(true))
        assertEquals("media_row", PanelProtocol.fallbackTemplate(false))

        // 三种 REQUEST 能力组合 → 各自实际产出
        val layoutText = PanelLayout.build(fullInputs, resources)
        val legacyInputs = PanelInputs(
            dateKey = 20261225,
            activityComponent = activity,
            tonight = PanelDish("红烧鱼", 4, 570, coverFullUri = PanelCoverUris.fullUri(pkg, "covers/full/aquatic__红烧鱼-960.webp")),
            daily = PanelDish("宫保鸡丁", 4, 1790, coverFullUri = PanelCoverUris.fullUri(pkg, "covers/full/meat_dish__宫保鸡丁__宫保鸡丁-960.webp")),
            catalogCount = 374,
            favoriteCount = 3,
            recentCount = 1,
        )
        val gridText = PanelSnapshotBuilder.build(legacyInputs, mediaGridSupported = true)
        val rowText = PanelSnapshotBuilder.build(legacyInputs, mediaGridSupported = false)

        // 互斥：layout 快照没有 items、没有旧模板字面量；旧快照没有 layout 键
        assertEquals("layout", parse(layoutText).requiredStr("template"))
        assertEquals(0, parse(layoutText).getValue("items").jsonArray.size)
        assertTrue(parse(layoutText).containsKey("layout"))
        assertTrue("layout 快照应带顶层 background", parse(layoutText).containsKey("background"))
        assertFalse(layoutText.contains("media_grid"))
        assertFalse(layoutText.contains("media_row"))

        assertEquals("media_grid", parse(gridText).requiredStr("template"))
        assertEquals(9, parse(gridText).getValue("items").jsonArray.size)
        assertFalse("旧模板不应出现 layout 键", gridText.contains("\"layout\""))
        assertFalse("旧模板不应出现 background 键", gridText.contains("\"background\""))
        assertEquals("media_row", parse(rowText).requiredStr("template"))
        assertEquals(6, parse(rowText).getValue("items").jsonArray.size)
        assertFalse("旧模板不应出现 layout 键", rowText.contains("\"layout\""))

        // 旧模板契约不回归（REQUEST 无 layout 仍回旧模板）
        assertEquals(emptyList<String>(), PanelSnapshotBuilder.hostContractViolations(gridText))
        assertEquals(emptyList<String>(), PanelSnapshotBuilder.hostContractViolations(rowText))
        assertEquals("personal", parse(gridText).requiredStr("privacy"))
        assertEquals(60, parse(gridText).getValue("ttlSeconds").jsonPrimitive.content.toInt())
        assertEquals("personal", parse(rowText).requiredStr("privacy"))
        assertEquals(60, parse(rowText).getValue("ttlSeconds").jsonPrimitive.content.toInt())

        // 协商结果与实际产出模板一致
        val cases = listOf(
            Triple(1, true, "layout"),
            Triple(1, false, "layout"),
            Triple(0, true, "media_grid"),
            Triple(0, false, "media_row"),
        )
        for ((level, grid, expected) in cases) {
            val selected = PanelProtocol.selectTemplate(level, grid)
            assertEquals(expected, selected)
            val built = when (selected) {
                PanelProtocol.TEMPLATE_LAYOUT -> layoutText
                PanelProtocol.TEMPLATE_MEDIA_GRID -> gridText
                else -> rowText
            }
            assertEquals(expected, parse(built).requiredStr("template"))
            // privacy / ttl 规则在三种模板下保持一致
            assertEquals("personal", parse(built).requiredStr("privacy"))
            assertEquals(60, parse(built).getValue("ttlSeconds").jsonPrimitive.content.toInt())
        }
    }

    @Test
    fun allActionTargetsAreRoutableDeepLinksAndAllImagesAreValidUris() {
        val text = PanelLayout.build(fullInputs, resources)
        val nodes = allNodes(text)
        val focusNodes = nodes.filter { it.containsKey("action") }
        assertEquals(10, focusNodes.size)
        val expectedActions = setOf(
            DeepLinks.recipeAction("aquatic/红烧鱼"),
            "howtocooktv://daily",
            DeepLinks.recipeAction("vegetable_dish/酸辣土豆丝"),
            "howtocooktv://favorites",
            "howtocooktv://catalog",
            "howtocooktv://search",
            "howtocooktv://category/meat_dish",
            "howtocooktv://category/vegetable_dish",
            "howtocooktv://category/soup",
            "howtocooktv://category/breakfast",
        )
        val actualActions = focusNodes.map { it.getValue("action").jsonObject.requiredStr("actionId") }.toSet()
        assertEquals(expectedActions, actualActions)
        for (node in focusNodes) {
            val action = node.getValue("action").jsonObject
            assertEquals(activity, action.requiredStr("activity"))
            val actionId = action.requiredStr("actionId")
            assertTrue("actionId 超长: $actionId", actionId.length <= PanelLayout.MAX_ACTION_ID)
            val route = DeepLinks.parse(actionId)
            assertTrue("actionId 必须可被 DeepLinks 解析：$actionId", route != DeepLinkRoute.Unknown)
            val label = node.str("label")
            assertTrue("带 action 必须有无障碍 label", !label.isNullOrBlank() && label.length <= PanelLayout.MAX_LABEL)
            assertTrue("带 action 必须有 id", !node.str("id").isNullOrBlank())
            assertTrue("带 action 必须有 focus ring", node.containsKey("focus"))
        }
        assertEquals(DeepLinkRoute.Tonight, DeepLinks.parse("howtocooktv://tonight"))
        assertEquals(DeepLinkRoute.Daily, DeepLinks.parse("howtocooktv://daily"))
        assertEquals(DeepLinkRoute.Recent, DeepLinks.parse("howtocooktv://recent"))
        assertEquals(DeepLinkRoute.Recipe("aquatic/红烧鱼"), DeepLinks.parse(DeepLinks.recipeAction("aquatic/红烧鱼")))
        assertEquals(
            DeepLinkRoute.Recipe("vegetable_dish/酸辣土豆丝"),
            DeepLinks.parse(DeepLinks.recipeAction("vegetable_dish/酸辣土豆丝")),
        )
        assertEquals(DeepLinkRoute.Favorites, DeepLinks.parse("howtocooktv://favorites"))
        assertEquals(DeepLinkRoute.Catalog, DeepLinks.parse("howtocooktv://catalog"))
        assertEquals(DeepLinkRoute.Search(null, null), DeepLinks.parse("howtocooktv://search"))
        for (row in PanelLayout.CATEGORY_ROWS) {
            assertEquals(DeepLinkRoute.Category(row.key), DeepLinks.parse(DeepLinks.categoryAction(row.key)))
        }

        // 顶层 background URI 合法
        val bg = backgroundOf(text)
        assertTrue(PanelSnapshotBuilder.isAllowedImageUri(bg))
        assertTrue(bg.length <= PanelLayout.MAX_IMAGE_URI)
        assertTrue(bg.startsWith("android.resource://$pkg/"))
        assertEquals(resourceUri("panel_bg_midnight_ceramic_warm"), bg)

        // image URI：3 张动态菜品封面（content://）+ 8 张静态资源（android.resource:// 十进制 id）
        val imageNodes = nodes.filter { it.str("type") == "image" }
        assertEquals(11, imageNodes.size)
        val srcs = imageNodes.map { it.requiredStr("src") }
        assertTrue(srcs.all { PanelSnapshotBuilder.isAllowedImageUri(it) })
        assertTrue(srcs.all { it.length <= PanelLayout.MAX_IMAGE_URI })
        assertTrue(srcs.none { it.contains('?') || it.contains('#') })
        assertTrue(srcs.all { it.startsWith("content://") || it.startsWith("android.resource://$pkg/") })

        val expectedResourceSrcs = listOf(
            "seal_a_gold", "panel_entry_fav_a", "panel_entry_catalog_a", "panel_entry_search_a",
            "ic_cat_huncai", "ic_cat_sucai", "ic_cat_tangzhou", "ic_cat_zaocan",
        ).map { resourceUri(it) }
        val actualResourceSrcs = srcs.filter { it.startsWith("android.resource://") }
        assertEquals(expectedResourceSrcs.toSet(), actualResourceSrcs.toSet())
        assertEquals(8, actualResourceSrcs.size)

        val contentSrcs = srcs.filter { it.startsWith("content://") }
        assertEquals(3, contentSrcs.size)
        assertTrue(contentSrcs.any { it.startsWith("content://$pkg.covers/cover/full/") })
        assertEquals(2, contentSrcs.count { it.startsWith("content://$pkg.covers/cover/card/") })
        for (src in contentSrcs) {
            val name = URLDecoder.decode(src.substringAfterLast('/'), "UTF-8")
            assertTrue("封面文件名应以 .webp 结尾：$name", name.endsWith(".webp"))
        }
        // 每个 image 宽高都必须确定（不能 wrap）
        for (image in imageNodes) {
            assertTrue(image.containsKey("width") && image.containsKey("height"))
            assertFalse(image.getValue("width").jsonPrimitive.content == "wrap")
            assertFalse(image.getValue("height").jsonPrimitive.content == "wrap")
        }
    }

    @Test
    fun resourceUrisUseDecimalIdsAndNameFallback() {
        assertEquals(
            "android.resource://$pkg/${0x7F0B0001}",
            PanelLayoutResourceIds.of("panel_bg_midnight_ceramic_warm" to 0x7F0B0001)
                .uri(pkg, "panel_bg_midnight_ceramic_warm"),
        )
        assertEquals(
            "android.resource://$pkg/drawable/panel_bg_midnight_ceramic_warm",
            PanelLayoutResourceIds.of("panel_bg_midnight_ceramic_warm" to 0)
                .uri(pkg, "panel_bg_midnight_ceramic_warm"),
        )
        assertEquals(
            "android.resource://$pkg/drawable/panel_bg_midnight_ceramic_warm",
            PanelLayoutResourceIds().uri(pkg, "panel_bg_midnight_ceramic_warm"),
        )
        assertTrue(
            PanelSnapshotBuilder.isAllowedImageUri(
                PanelLayoutResourceIds().uri(pkg, "panel_bg_midnight_ceramic_warm"),
            ),
        )

        // 资源 id 缺失时退回 /drawable/<name> 形式仍然通过自检
        val text = PanelLayout.build(fullInputs, PanelLayoutResourceIds())
        assertEquals(emptyList<String>(), PanelLayout.check(text))
        assertEquals("android.resource://$pkg/drawable/panel_bg_midnight_ceramic_warm", backgroundOf(text))
        assertEquals("android.resource://$pkg/drawable/seal_a_gold", imageSrcs(text).first())
        assertTrue(imageSrcs(text).all { it.startsWith("android.resource://$pkg/drawable/") || it.startsWith("content://") })
    }

    @Test
    fun checkRejectsContractViolations() {
        val good = PanelLayout.build(fullInputs, resources)
        assertEquals(emptyList<String>(), PanelLayout.check(good))
        val goodBg = backgroundOf(good)
        val layoutStart = good.indexOf("\"layout\":")
        val bgStart = good.indexOf("\"background\":")
        assertTrue("background 必须在 layout 之前（顶层同级）", bgStart in 1 until layoutStart)

        val heroFullUri = PanelCoverUris.fullUri(pkg, "covers/full/aquatic__红烧鱼-960.webp")!!
        val cases = listOf(
            "template" to good.replace("\"template\":\"layout\"", "\"template\":\"media_grid\""),
            "items" to good.replace("\"items\":[]", "\"items\":[{}]"),
            "control" to good.replace("\"text\":\"红烧鱼 · 今晚主推\"", "\"text\":\"红烧鱼\\n今晚主推\""),
            "action" to good.replace("\"actionId\":\"howtocooktv://daily\"", "\"actionId\":\"howtocooktv://bogus\""),
            "image" to good.replace(heroFullUri, "https://example.com/a.jpg"),
            "focus" to good.replace("\"initialFocus\":\"a_hero\"", "\"initialFocus\":\"a_missing\""),
            "duplicate" to good.replace("\"id\":\"a_daily\"", "\"id\":\"a_recent\""),
            "color" to good.replace("#DE261D16", "#GGGGGG"),
            "gradientColors" to good.replace(
                "\"colors\":[\"#DE261D16\",\"#D41B1511\"]",
                "\"colors\":[\"#DE261D16\"]",
            ),
            "gradientAngle" to good.replace("\"angle\":270", "\"angle\":10"),
            "gradientAngleString" to good.replace("\"angle\":270", "\"angle\":\"270\""),
            "opacityString" to good.replace("\"opacity\":0.86", "\"opacity\":\"0.86\""),
            "opacityRange" to good.replace("\"opacity\":0.86", "\"opacity\":1.5"),
            "opacityNegative" to good.replace("\"opacity\":0.86", "\"opacity\":-0.1"),
            "level" to good.replace("\"level\":1", "\"level\":2"),
            "privacy" to good.replace("\"privacy\":\"personal\"", "\"privacy\":\"secret\""),
            "ttl" to good.replace("\"ttlSeconds\":60", "\"ttlSeconds\":0"),
            "protocol" to good.replace("\"protocolMajor\":1", "\"protocolMajor\":2"),
            "imageUriQuery" to good.replace(heroFullUri, heroFullUri + "?v=2"),
            "label" to good.replace("\"label\":\"寻味：搜索菜谱或食材\"", "\"label\":\"\""),
            "backgroundMissing" to good.replace("\"background\":\"$goodBg\",", ""),
            "backgroundScheme" to good.replace("\"background\":\"$goodBg\"", "\"background\":\"https://example.com/bg.webp\""),
            "backgroundQuery" to good.replace("\"background\":\"$goodBg\"", "\"background\":\"$goodBg?v=2\""),
            "backgroundAuthority" to good.replace(
                "\"background\":\"$goodBg\"",
                "\"background\":\"android.resource://com.other.pkg/${fakeIds.getValue("panel_bg_midnight_ceramic_warm")}\"",
            ),
            "backgroundPath" to good.replace(
                "\"background\":\"$goodBg\"",
                "\"background\":\"android.resource://$pkg/not-a-resource\"",
            ),
            "backgroundNonString" to good.replace("\"background\":\"$goodBg\"", "\"background\":123"),
            "backgroundArray" to good.replace("\"background\":\"$goodBg\"", "\"background\":[]"),
            "focusBackground" to good.replace("\"background\":\"#ED2C221A\"", "\"background\":\"#GGGGGG\""),
            "focusRing" to good.replaceFirst("\"ring\":\"#F2D99C\"", "\"ring\":\"#XYZXYZ\""),
            "letterSpacing" to good.replace("\"letterSpacing\":0.1", "\"letterSpacing\":2.0"),
            "radius" to good.replaceFirst("\"radius\":13", "\"radius\":999"),
            "weight" to good.replace("\"weight\":1,\"height\":\"fill\"", "\"weight\":999,\"height\":\"fill\""),
            "justify" to good.replaceFirst("\"justify\":\"end\"", "\"justify\":\"bogus\""),
        )
        for ((name, broken) in cases) {
            assertTrue("check 应抓出违规：$name", PanelLayout.check(broken).isNotEmpty())
        }
        // 非法 JSON 不抛异常
        assertTrue(PanelLayout.check("not json").isNotEmpty())
        assertTrue(PanelLayout.check("{}").isNotEmpty())
    }

    @Test
    fun realRecipeDataProducesValidLayoutWithTrueCounts() {
        val repo = RecipeRepository(DirectoryAssetSource(RecipeRepositoryTest.assetsRoot()))
        repo.preload()
        assertEquals(374, repo.recipeCount)

        val expectedCounts = linkedMapOf(
            "meat_dish" to 111,
            "vegetable_dish" to 65,
            "soup" to 24,
            "breakfast" to 25,
        )
        for ((key, count) in expectedCounts) {
            assertEquals("分类 $key 真实道数", count, repo.recipesByCategory(key).size)
        }

        val dateKey = 20261225
        val daily = TonightPicker(repo).pickForDate(dateKey)
        val tonight = PanelLeadPicker.pick(repo.allRecipes(), dateKey, daily)
        assertNotNull("应有今日推荐", daily)
        assertNotNull("应有今晚主推", tonight)
        assertTrue("今晚主推不应与今日推荐同一道", tonight!!.uid != daily!!.uid)

        fun toDish(recipe: Recipe?): PanelLayoutDish? = recipe?.let {
            PanelLayoutDish(
                id = it.id,
                name = it.name,
                difficulty = it.difficulty,
                calories = it.calories,
                estimatedMinutes = it.estimatedMinutes,
                summary = it.summary,
                coverCardUri = PanelCoverUris.cardUri(pkg, it.coverAssetPath),
                coverFullUri = PanelCoverUris.fullUri(pkg, it.fullCoverAssetPath ?: it.coverAssetPath),
            )
        }

        val recentRecipe = repo.recipeByUid(repo.allRecipes().first().uid)!!
        val inputs = PanelLayoutInputs(
            dateKey = dateKey,
            activityComponent = activity,
            packageName = pkg,
            hero = toDish(tonight),
            daily = toDish(daily),
            recent = toDish(recentRecipe),
            favoriteCount = 5,
            catalogCount = repo.recipeCount,
            categoryCounts = expectedCounts.keys.associateWith { repo.recipesByCategory(it).size },
            layoutWidthDp = 1148,
            layoutHeightDp = 420,
        )
        val text = PanelLayout.build(inputs, resources)
        assertEquals(emptyList<String>(), PanelLayout.check(text))
        assertEquals(emptyList<String>(), PanelLayout.check(text, 1148, 420))
        val stats = PanelLayout.stats(text, 1148, 420)
        println("[PanelLayoutTest] real-data stats=$stats")
        println("[PanelLayoutTest] raw-json(layout)=$text")
        assertEquals("vc53 节点数 60（删题头辅助语）", 60, stats.nodes)
        assertEquals(6, stats.maxDepth)
        assertEquals(10, stats.focusable)
        assertEquals(11, stats.images)
        assertEquals(0, stats.scrolls)
        assertTrue("真实数据快照 UTF-8 字节应 ≤ 65536（实际 ${stats.bytes}）", stats.bytes <= PanelLayout.MAX_BYTES)
        assertEquals(resourceUri("panel_bg_midnight_ceramic_warm"), backgroundOf(text))

        // 真实数量：374 道 / 4 个分类真实道数（111 / 65 / 24 / 25）；vc53 题头辅助语已整段删除
        assertEquals(listOf("全部菜谱", "374 道离线菜谱"), nodeById(text, "a_catalog").texts())
        assertFalse("vc53 题头辅助语已删除", text.contains("离线私房菜谱"))
        assertEquals(listOf("我的收藏", "已藏 5 道"), nodeById(text, "a_fav").texts())
        for ((key, count) in expectedCounts) {
            assertEquals(listOf(PanelLayout.CATEGORY_ROWS.first { it.key == key }.nameZh, "$count 道"), nodeById(text, "a_cat_$key").texts())
        }

        // 3 张动态封面必须真实存在于随包 assets（content:// 可被 PanelCoverProvider 解析）
        val assetsRoot = RecipeRepositoryTest.assetsRoot()
        val contentSrcs = imageSrcs(text).filter { it.startsWith("content://") }
        assertEquals(3, contentSrcs.size)
        for (src in contentSrcs) {
            val dir = if (src.contains("/cover/full/")) "covers/full" else "covers"
            val name = URLDecoder.decode(src.substringAfterLast('/'), "UTF-8")
            assertTrue("封面文件不存在：$dir/$name", File(assetsRoot, "$dir/$name").isFile)
        }

        // Hero 简介来自真实 summary（首句子串或截断）
        val heroDish = toDish(tonight)!!
        val heroTexts = nodeById(text, "a_hero").texts()
        val summaryText = PanelLayout.heroSummary(heroDish.summary)
        assertTrue("Hero 文案应含真实菜名：$heroTexts", heroTexts.first().startsWith(heroDish.name))
        if (heroDish.summary.isNotBlank()) {
            assertTrue("Hero 简介应来自真实 summary", heroDish.summary.contains(summaryText.removeSuffix("…")))
        }

        // vc51：真实数据下 hero / recent 的 action 为紧凑菜详情深链（原样 id、≤80、解析回 Recipe(id)）
        val heroActionId = nodeById(text, "a_hero").getValue("action").jsonObject.requiredStr("actionId")
        assertEquals(DeepLinks.recipeActionCompact(tonight.id), heroActionId)
        assertEquals(DeepLinks.recipeAction(tonight.id), heroActionId)
        assertEquals(DeepLinkRoute.Recipe(tonight.id), DeepLinks.parse(heroActionId))
        assertTrue("hero actionId 必须 ≤${PanelLayout.MAX_ACTION_ID}：$heroActionId", heroActionId.length <= PanelLayout.MAX_ACTION_ID)
        val recentActionId = nodeById(text, "a_recent").getValue("action").jsonObject.requiredStr("actionId")
        assertEquals(DeepLinks.recipeActionCompact(recentRecipe.id), recentActionId)
        assertEquals(DeepLinks.recipeAction(recentRecipe.id), recentActionId)
        assertEquals(DeepLinkRoute.Recipe(recentRecipe.id), DeepLinks.parse(recentActionId))
        assertTrue("recent actionId 必须 ≤${PanelLayout.MAX_ACTION_ID}：$recentActionId", recentActionId.length <= PanelLayout.MAX_ACTION_ID)
        // a_daily 保持 ACTION_DAILY（MainActivity 的 Daily 分支进该菜详情）
        val dailyActionId = nodeById(text, "a_daily").getValue("action").jsonObject.requiredStr("actionId")
        assertEquals(DeepLinks.ACTION_DAILY, dailyActionId)
        assertEquals(DeepLinkRoute.Daily, DeepLinks.parse(dailyActionId))

        // 真实数据里缺 estimatedMinutes 的菜：入口副标题只留菜名（不写「null 分钟」/「0 分钟」）
        val noMinutes = repo.allRecipes().firstOrNull { it.estimatedMinutes == null }
        if (noMinutes != null) {
            val noMinText = PanelLayout.build(
                inputs.copy(recent = toDish(noMinutes)),
                resources,
            )
            assertEquals(emptyList<String>(), PanelLayout.check(noMinText))
            val subtitle = nodeById(noMinText, "a_recent").texts()[1]
            assertFalse("缺时长不应写分钟：$subtitle", subtitle.contains("分钟"))
            assertFalse(noMinText.contains("null"))
            assertTrue(subtitle.startsWith(noMinutes.name))
        }

        // 同一天同一份数据 → 两次构建结果一致（确定性）
        assertEquals(text, PanelLayout.build(inputs, resources))
    }

    // ------------------------------------------------------------------------------------------
    // 画布自适应（vc47：设计基 1148×420 dp = 真机画布；真机 k = 1）
    // ------------------------------------------------------------------------------------------

    private fun scaledDp(value: Number, k: Double): Int = maxOf(if (value.toDouble() > 0) 1 else 0, Math.round(value.toDouble() * k).toInt())

    private fun scaledSp(value: Number, k: Double): Double = Math.round(value.toDouble() * k * 10.0) / 10.0

    @Test
    fun canvasScaleFitsRealGentvPanelCanvas1148x420() {
        val k = PanelLayout.scaleFor(1148, 420)
        assertEquals(1.0, k, 0.0)
        assertEquals(1.0, PanelLayout.scaleFor(1148, 420), 0.00001)

        val scaledInputs = fullInputs.copy(layoutWidthDp = 1148, layoutHeightDp = 420)
        val text = PanelLayout.build(scaledInputs, resources)
        val base = PanelLayout.build(fullInputs, resources)
        // 真机 1148×420 与缺省设计基完全一致（k=1，不再二次放大）
        assertEquals("真机 1148×420 应等于 k=1 设计基快照", base, text)
        println("[PanelLayoutTest] real-canvas bytes=${text.toByteArray(Charsets.UTF_8).size} stats=${PanelLayout.stats(text, 1148, 420)}")
        assertEquals(emptyList<String>(), PanelLayout.check(text, 1148, 420))

        val stats = PanelLayout.stats(text, 1148, 420)
        assertEquals(60, stats.nodes)
        assertEquals(6, stats.maxDepth)
        assertEquals(10, stats.focusable)
        assertEquals(11, stats.images)
        assertEquals(0, stats.scrolls)
        assertTrue("UTF-8 字节应 ≤ 65536（实际 ${stats.bytes}）", stats.bytes <= PanelLayout.MAX_BYTES)
        assertEquals("GENTV-BOTTOM-TEXT 紧凑 UTF-8 字节 10568", 10568, stats.bytes)

        val root = layoutRoot(text)
        assertEquals(1148, root.getValue("width").jsonPrimitive.content.toInt())
        assertEquals(420, root.getValue("height").jsonPrimitive.content.toInt())
        assertEquals(listOf(86, 4, 86, 80), root.getValue("padding").jsonArray.map { it.jsonPrimitive.content.toInt() })
        assertEquals(8, root.getValue("gap").jsonPrimitive.content.toInt())
        val header = headerOf(text)
        assertEquals(48, header.getValue("height").jsonPrimitive.content.toInt())
        val body = bodyOf(text)
        assertEquals(1, body.getValue("weight").jsonPrimitive.content.toInt())
        assertEquals(16, body.getValue("gap").jsonPrimitive.content.toInt())

        // 总宽 1148（vc52）：padL 86 + hero 292 + gap 16 + middle 372 + gap 16 + right 280 + padR 86
        val columns = bodyColumns(text)
        assertEquals(3, columns.size)
        val heroWidth = columns[0].getValue("width").jsonPrimitive.content.toInt()
        val middleWidth = columns[1].getValue("width").jsonPrimitive.content.toInt()
        val rightWidth = columns[2].getValue("width").jsonPrimitive.content.toInt()
        assertEquals(292, heroWidth)
        assertEquals(372, middleWidth)
        assertEquals(280, rightWidth)
        assertEquals(1148, heroWidth + middleWidth + rightWidth + 16 * 2 + 86 * 2)
        assertEquals("内容区宽 976 dp", 976, heroWidth + middleWidth + rightWidth + 16 * 2)
        for (column in columns) {
            assertEquals("fill", column.requiredStr("height"))
        }

        // 总高 420（vc52）：padTop 4 + 题头 48 + root gap 8 + 主体 280 + padBottom 80
        val bodyHeight = 420 - 4 - 48 - 8 - 80
        assertEquals("内容区高 280 dp", 280, bodyHeight)

        // 主体三栏内容保守高度不溢出 280 dp，且中/右两栏正好填满 280
        val heroChildren = childrenObjects(columns[0])
        val heroUsed = 10 * 2 + 172 + (8 + 17.5 * 1.3) + (3 + 11.5 * 1.3) + (6 + 5 + 1) + (11.5 * 1.3)
        assertTrue("hero 内容 $heroUsed 应 ≤ $bodyHeight", heroUsed <= bodyHeight + 0.01)
        val middleChildren = childrenObjects(columns[1])
        val middleUsed = 116 + 116 + 32 + 8 * 2
        assertEquals(bodyHeight, middleUsed)
        val categoryChildren = childrenObjects(columns[2])
        val rightUsed = 135 * 2 + 10
        assertEquals(bodyHeight, rightUsed)

        // 入口卡内高度不溢出 116：padding 4×2 + 图 68 + 标题(marginTop 2) + 副标题(marginTop 1)，预留 >=6dp 防止底部文字裁切
        val fav = nodeById(text, "a_fav")
        val favChildren = childrenObjects(fav)
        assertEquals(68, favChildren[0].getValue("height").jsonPrimitive.content.toInt())
        assertEquals("[5,4,5,4]", fav.getValue("padding").toString())
        val entryUsed = 4 * 2 + 68 + (2 + 12.5 * 1.3) + (1 + 10.0 * 1.3)
        assertTrue("入口卡内容 $entryUsed 应 ≤ 110（余量 ${116 - entryUsed}dp）", entryUsed <= 110.0)

        // 文本节点数量 / 长度 / action 数量
        val textNodes = allNodes(text).filter { it.str("type") == "text" }
        assertEquals(25, textNodes.size)
        for (node in textNodes) {
            val value = node.requiredStr("text")
            assertTrue("text 超长 ${value.length} > ${PanelLayout.MAX_TEXT}", value.length <= PanelLayout.MAX_TEXT)
        }
        val focusNodes = allNodes(text).filter { it.containsKey("action") }
        assertEquals(10, focusNodes.size)
        assertEquals(10, focusNodes.map { it.getValue("action").jsonObject.requiredStr("actionId") }.toSet().size)

        // 未缩放的尺寸 / 字号与 vc52 node-plan 一致
        val heroImage = heroChildren[0]
        assertEquals(172, heroImage.getValue("height").jsonPrimitive.content.toInt())
        assertEquals(9, heroImage.getValue("radius").jsonPrimitive.content.toInt())
        assertEquals(17.5, heroChildren[1].getValue("size").jsonPrimitive.content.toDouble(), 0.001)
        assertEquals(11.5, heroChildren[2].getValue("size").jsonPrimitive.content.toDouble(), 0.001)
        assertEquals(12.5, childrenObjects(nodeById(text, "a_fav"))[1].getValue("size").jsonPrimitive.content.toDouble(), 0.001)
        assertEquals(10.0, childrenObjects(nodeById(text, "a_fav"))[2].getValue("size").jsonPrimitive.content.toDouble(), 0.001)
        val icon = childrenObjects(nodeById(text, "a_cat_meat_dish")).first()
        assertEquals(40, icon.getValue("width").jsonPrimitive.content.toInt())
        assertEquals(40, icon.getValue("height").jsonPrimitive.content.toInt())
        val searchImage = childrenObjects(nodeById(text, "a_search")).first()
        assertEquals(39, searchImage.getValue("width").jsonPrimitive.content.toInt())
        assertEquals(22, searchImage.getValue("height").jsonPrimitive.content.toInt())
        // vc53：题头品牌区只剩 印章 + eyebrow/主标题 列（原第 3 个辅助语 11 sp 节点已删）
        assertEquals(2, childrenObjects(childrenObjects(headerOf(text))[0]).size)
        assertEquals(12.0, childrenObjects(headerOf(text))[1].let { section ->
            childrenObjects(section)[0].getValue("size").jsonPrimitive.content.toDouble()
        }, 0.001)
        assertEquals(16.5, childrenObjects(nodeById(text, "a_cat_breakfast"))[1].getValue("size").jsonPrimitive.content.toDouble(), 0.001)
        assertEquals(12.0, childrenObjects(nodeById(text, "a_cat_breakfast"))[2].getValue("size").jsonPrimitive.content.toDouble(), 0.001)
    }

    @Test
    fun layoutScaleFallsBackToDesignCanvasAndClamps() {
        assertEquals(1.0, PanelLayout.scaleFor(0, 0), 0.0)
        assertEquals(1.0, PanelLayout.scaleFor(1148, 0), 0.0)
        assertEquals(1.0, PanelLayout.scaleFor(0, 420), 0.0)
        assertEquals(1.0, PanelLayout.scaleFor(1148, 420), 0.0)
        assertEquals(1.5, PanelLayout.scaleFor(1722, 630), 0.00001)
        assertEquals(1.0, PanelLayout.scaleFor(1600, 420), 0.00001)
        assertEquals(PanelLayout.MIN_LAYOUT_SCALE, PanelLayout.scaleFor(100, 100), 0.0)
        assertEquals(PanelLayout.MAX_LAYOUT_SCALE, PanelLayout.scaleFor(4000, 3000), 0.0)
        assertEquals(1148, PanelLayout.DESIGN_CANVAS_WIDTH_DP)
        assertEquals(420, PanelLayout.DESIGN_CANVAS_HEIGHT_DP)

        // 缺省画布 → 设计基 1148×420（k=1）
        val base = PanelLayout.build(fullInputs, resources)
        assertEquals(emptyList<String>(), PanelLayout.check(base))
        val baseRoot = layoutRoot(base)
        assertEquals(1148, baseRoot.getValue("width").jsonPrimitive.content.toInt())
        assertEquals(420, baseRoot.getValue("height").jsonPrimitive.content.toInt())
        assertEquals(listOf(86, 4, 86, 80), baseRoot.getValue("padding").jsonArray.map { it.jsonPrimitive.content.toInt() })
        val baseHero = nodeById(base, "a_hero")
        assertEquals(292, baseHero.getValue("width").jsonPrimitive.content.toInt())
        assertEquals(172, (baseHero.getValue("children").jsonArray.first() as JsonObject).getValue("height").jsonPrimitive.content.toInt())
        assertEquals(17.5, (baseHero.getValue("children").jsonArray[1] as JsonObject).getValue("size").jsonPrimitive.content.toDouble(), 0.001)
        val baseCatRow = childrenObjects(nodeById(base, "col_cat")).first()
        assertEquals(135, baseCatRow.getValue("height").jsonPrimitive.content.toInt())
        assertEquals("fill", nodeById(base, "a_cat_meat_dish").requiredStr("height"))

        // 只给一维 → 同样回退设计基
        val partial = PanelLayout.build(fullInputs.copy(layoutWidthDp = 1148, layoutHeightDp = 0), resources)
        assertEquals(1148, layoutRoot(partial).getValue("width").jsonPrimitive.content.toInt())
        assertEquals(420, layoutRoot(partial).getValue("height").jsonPrimitive.content.toInt())
        assertEquals(292, nodeById(partial, "a_hero").getValue("width").jsonPrimitive.content.toInt())

        // 缩放 1.5（1722×630）：尺寸 / 字号等比缩放，focus.scale 不变，结构文案不变
        val k15 = 1.5
        val scaled = PanelLayout.build(fullInputs.copy(layoutWidthDp = 1722, layoutHeightDp = 630), resources)
        assertEquals(emptyList<String>(), PanelLayout.check(scaled, 1722, 630))
        assertEquals(1722, layoutRoot(scaled).getValue("width").jsonPrimitive.content.toInt())
        assertEquals(630, layoutRoot(scaled).getValue("height").jsonPrimitive.content.toInt())
        assertEquals(
            listOf(scaledDp(86, k15), scaledDp(4, k15), scaledDp(86, k15), scaledDp(80, k15)),
            layoutRoot(scaled).getValue("padding").jsonArray.map { it.jsonPrimitive.content.toInt() },
        )
        assertEquals(scaledDp(8, k15), layoutRoot(scaled).getValue("gap").jsonPrimitive.content.toInt())
        assertEquals(scaledDp(48, k15), headerOf(scaled).getValue("height").jsonPrimitive.content.toInt())
        val scaledColumns = bodyColumns(scaled)
        assertEquals(scaledDp(292, k15), scaledColumns[0].getValue("width").jsonPrimitive.content.toInt())
        assertEquals(scaledDp(372, k15), scaledColumns[1].getValue("width").jsonPrimitive.content.toInt())
        assertEquals(scaledDp(280, k15), scaledColumns[2].getValue("width").jsonPrimitive.content.toInt())
        assertEquals(scaledDp(16, k15), bodyOf(scaled).getValue("gap").jsonPrimitive.content.toInt())
        val scaledHero = nodeById(scaled, "a_hero")
        val scaledHeroChildren = scaledHero.getValue("children").jsonArray.map { it as JsonObject }
        assertEquals(scaledDp(172, k15), scaledHeroChildren[0].getValue("height").jsonPrimitive.content.toInt())
        assertEquals(scaledDp(9, k15), scaledHeroChildren[0].getValue("radius").jsonPrimitive.content.toInt())
        assertEquals(scaledSp(17.5, k15), scaledHeroChildren[1].getValue("size").jsonPrimitive.content.toDouble(), 0.051)
        assertEquals(scaledSp(11.5, k15), scaledHeroChildren[2].getValue("size").jsonPrimitive.content.toDouble(), 0.051)
        assertEquals(scaledDp(13, k15), scaledHero.getValue("radius").jsonPrimitive.content.toInt())
        assertEquals(scaledDp(10, k15), scaledHero.getValue("padding").jsonPrimitive.content.toInt())
        assertEquals(1.5, scaledHero.getValue("border").jsonObject.getValue("width").jsonPrimitive.content.toDouble(), 0.0001)
        assertEquals(1.03, scaledHero.getValue("focus").jsonObject.getValue("scale").jsonPrimitive.content.toDouble(), 0.0001)
        assertEquals(scaledDp(135, k15), childrenObjects(nodeById(scaled, "col_cat")).first().getValue("height").jsonPrimitive.content.toInt())
        val scaledIcon = nodeById(scaled, "a_cat_meat_dish").getValue("children").jsonArray.first() as JsonObject
        assertEquals(scaledDp(40, k15), scaledIcon.getValue("width").jsonPrimitive.content.toInt())
        assertEquals(scaledDp(40, k15), scaledIcon.getValue("height").jsonPrimitive.content.toInt())
        assertEquals(scaledDp(68, k15), (nodeById(scaled, "a_fav").getValue("children").jsonArray.first() as JsonObject)
            .getValue("height").jsonPrimitive.content.toInt())
        assertEquals(scaledDp(32, k15), nodeById(scaled, "a_search").getValue("height").jsonPrimitive.content.toInt())
        // 节点结构 / 文案 / 标签与 k=1 一致
        assertEquals(allNodes(base).size, allNodes(scaled).size)
        assertEquals(allNodes(base).mapNotNull { it.str("id") }, allNodes(scaled).mapNotNull { it.str("id") })
        assertEquals(allNodes(base).mapNotNull { it.str("text") }, allNodes(scaled).mapNotNull { it.str("text") })
        assertEquals(allNodes(base).mapNotNull { it.str("label") }, allNodes(scaled).mapNotNull { it.str("label") })

        // 下限 0.8：极小画布按 0.8 缩放，尺寸 ≥ 1 且合法（仅结构自检；固定列宽本就超出极小画布）
        val small = PanelLayout.build(fullInputs.copy(layoutWidthDp = 400, layoutHeightDp = 200), resources)
        assertEquals(emptyList<String>(), PanelLayout.check(small))
        assertEquals(400, layoutRoot(small).getValue("width").jsonPrimitive.content.toInt())
        assertEquals(200, layoutRoot(small).getValue("height").jsonPrimitive.content.toInt())
        assertEquals(234, nodeById(small, "a_hero").getValue("width").jsonPrimitive.content.toInt())
        assertEquals(298, bodyColumns(small)[1].getValue("width").jsonPrimitive.content.toInt())
        assertEquals(
            scaledSp(17.5, 0.8),
            (nodeById(small, "a_hero").getValue("children").jsonArray[1] as JsonObject)
                .getValue("size").jsonPrimitive.content.toDouble(),
            0.001,
        )
        val smallDivider = nodeById(small, "a_hero").getValue("children").jsonArray[3] as JsonObject
        assertEquals(1, smallDivider.getValue("height").jsonPrimitive.content.toInt())

        // 上限 2.0：超大画布按 2.0 缩放，border 仍 ≤ 4
        val large = PanelLayout.build(fullInputs.copy(layoutWidthDp = 4000, layoutHeightDp = 3000), resources)
        assertEquals(emptyList<String>(), PanelLayout.check(large))
        assertEquals(emptyList<String>(), PanelLayout.check(large, 4000, 3000))
        assertEquals(4000, layoutRoot(large).getValue("width").jsonPrimitive.content.toInt())
        assertEquals(3000, layoutRoot(large).getValue("height").jsonPrimitive.content.toInt())
        val largeHero = nodeById(large, "a_hero")
        assertEquals(584, largeHero.getValue("width").jsonPrimitive.content.toInt())
        assertEquals(2.0, largeHero.getValue("border").jsonObject.getValue("width").jsonPrimitive.content.toDouble(), 0.0001)
        assertEquals(35, (largeHero.getValue("children").jsonArray[1] as JsonObject).getValue("size").jsonPrimitive.content.toInt())
        assertEquals(96, headerOf(large).getValue("height").jsonPrimitive.content.toInt())
    }

    @Test
    fun canvasCheckRejectsMismatchedRootAndOverflow() {
        val good = PanelLayout.build(fullInputs.copy(layoutWidthDp = 1148, layoutHeightDp = 420), resources)
        assertEquals(emptyList<String>(), PanelLayout.check(good, 1148, 420))

        val wrongRoot = good.replaceFirst("\"width\":1148", "\"width\":828")
        assertTrue(
            "root 宽度与画布不符应被 check 抓出",
            PanelLayout.check(wrongRoot, 1148, 420).isNotEmpty(),
        )

        val overflowWidth = good.replaceFirst(
            "\"id\":\"a_hero\",\"width\":292",
            "\"id\":\"a_hero\",\"width\":1040",
        )
        assertTrue("固定列宽溢出应被 check 抓出", PanelLayout.check(overflowWidth, 1148, 420).isNotEmpty())

        val overflowHeight = good.replaceFirst(
            "\"height\":172,",
            "\"height\":900,",
        )
        assertTrue("左栏内容高度溢出应被 check 抓出", PanelLayout.check(overflowHeight, 1148, 420).isNotEmpty())

        val headerOverflow = good.replaceFirst(
            "\"type\":\"row\",\"width\":\"fill\",\"height\":48",
            "\"type\":\"row\",\"width\":\"fill\",\"height\":500",
        )
        assertTrue("题头行高度溢出应被 check 抓出", PanelLayout.check(headerOverflow, 1148, 420).isNotEmpty())

        val paddingOverflow = good.replaceFirst(
            "\"padding\":[86,4,86,80]",
            "\"padding\":[86,300,86,80]",
        )
        assertTrue("root padding 挤压主体高度应被 check 抓出", PanelLayout.check(paddingOverflow, 1148, 420).isNotEmpty())
    }

    @Test
    fun vc48WarmTonePaletteGradientAndImageOpacityMatchNodePlan() {
        val text = PanelLayout.build(fullInputs, resources)
        assertEquals(emptyList<String>(), PanelLayout.check(text))
        assertEquals(resourceUri("panel_bg_midnight_ceramic_warm"), backgroundOf(text))

        val nodes = allNodes(text)
        // 文字色仅限 vc48 暖色 5 档（暖象牙 / 暖沙燕麦 / 柔暖陶灰 / 香槟暖金 / 暖亚麻白），无旧冷灰蓝 / 亮金
        val textColors = nodes.filter { it.str("type") == "text" }.map { it.requiredStr("color") }
        assertEquals(25, textColors.size)
        // vc53 删掉辅助语节点后柔暖陶灰 #B8A893 不再出现在布局里（其余 4 档沿用 vc48）
        assertEquals(setOf("#F3EAD8", "#C9B9A3", "#D2AF76", "#E5D9C5"), textColors.toSet())
        assertFalse("vc53 不再使用辅助语灰 #B8A893", text.contains("#B8A893"))
        for (old in listOf(
            "#FAF6EE", "#B4C3D4", "#9FB0C4", "#D8B476", "#E6B86A", "#EAE6DD",
            "#FFE8A3", "#CC141C27", "#B816202D", "#A616202D", "#9916202D", "#20FFFFFF",
        )) {
            assertFalse("不应再出现 vc47 旧色 $old", text.contains(old))
        }
        val heroTitle = childrenObjects(nodeById(text, "a_hero")).first { it.str("type") == "text" }
        assertEquals("关键 text 色为暖象牙", "#F3EAD8", heroTitle.requiredStr("color"))

        // 10 个可获焦节点焦点环统一 #F2D99C
        val focusNodes = nodes.filter { it.containsKey("action") }
        assertEquals(10, focusNodes.size)
        for (node in focusNodes) {
            assertEquals("#F2D99C", node.getValue("focus").jsonObject.requiredStr("ring"))
        }

        // 卡底 / 描边 / 获焦底：暖炭胡桃族
        assertEquals("#CC221A15", nodeById(text, "a_daily").requiredStr("background"))
        assertEquals("#1AEAD9C2", nodeById(text, "a_daily").getValue("border").jsonObject.requiredStr("color"))
        assertEquals("#CC221A15", nodeById(text, "a_recent").requiredStr("background"))
        assertEquals("#CC221A15", nodeById(text, "a_fav").requiredStr("background"))
        assertEquals("#CC221A15", nodeById(text, "a_catalog").requiredStr("background"))
        assertEquals("#B31F1813", nodeById(text, "a_search").requiredStr("background"))
        assertEquals("#14EAD9C2", nodeById(text, "a_search").getValue("border").jsonObject.requiredStr("color"))
        for (key in listOf("meat_dish", "vegetable_dish", "soup", "breakfast")) {
            assertEquals("#B8211A15", nodeById(text, "a_cat_$key").requiredStr("background"))
            assertEquals("#16EAD9C2", nodeById(text, "a_cat_$key").getValue("border").jsonObject.requiredStr("color"))
            assertEquals("#E02B211A", nodeById(text, "a_cat_$key").getValue("focus").jsonObject.requiredStr("background"))
        }
        assertEquals("#33D4AF7A", nodeById(text, "a_hero").getValue("border").jsonObject.requiredStr("color"))
        assertEquals("#ED2C221A", nodeById(text, "a_hero").getValue("focus").jsonObject.requiredStr("background"))
        assertEquals("#E82E231B", nodeById(text, "a_daily").getValue("focus").jsonObject.requiredStr("background"))
        assertEquals("#E02B211A", nodeById(text, "a_search").getValue("focus").jsonObject.requiredStr("background"))

        // Hero 270° 暖渐变
        val heroBg = nodeById(text, "a_hero").getValue("background").jsonObject
        assertEquals(listOf("#DE261D16", "#D41B1511"), heroBg.gradientColors())
        assertEquals(270, heroBg.gradientAngle())

        // 11 个 image 节点全部带数值型 opacity（0.84–0.92，<1）
        val images = nodes.filter { it.str("type") == "image" }
        assertEquals(11, images.size)
        for (image in images) {
            val raw = image["opacity"] ?: error("image 缺少 opacity：$image")
            val p = raw as JsonPrimitive
            assertFalse("image opacity 必须是数值：$image", p.isString)
            val value = p.content.toDouble()
            assertTrue("image opacity 应在 0.84–0.92：$value", value >= 0.84 && value <= 0.92)
            assertTrue("image opacity 应 < 1：$value", value < 1.0)
        }
        assertEquals(
            0.92,
            childrenObjects(childrenObjects(headerOf(text))[0]).first { it.str("type") == "image" }.opacityOf(),
            0.0001,
        )
        assertEquals(0.86, imageOpacityFor(text, "a_hero"), 0.0001)
        assertEquals(0.85, imageOpacityFor(text, "a_daily"), 0.0001)
        assertEquals(0.85, imageOpacityFor(text, "a_recent"), 0.0001)
        assertEquals(0.9, imageOpacityFor(text, "a_fav"), 0.0001)
        assertEquals(0.9, imageOpacityFor(text, "a_catalog"), 0.0001)
        assertEquals(0.9, imageOpacityFor(text, "a_search"), 0.0001)
        for (key in listOf("meat_dish", "vegetable_dish", "soup", "breakfast")) {
            assertEquals(0.84, imageOpacityFor(text, "a_cat_$key"), 0.0001)
        }

        // 兜底快照同样走暖暮胡桃背景 / opacity
        val fallback = PanelLayout.fallback(20261225, activity, pkg, resources)
        assertEquals(resourceUri("panel_bg_midnight_ceramic_warm"), backgroundOf(fallback))
        assertEquals(0.86, imageOpacityFor(fallback, "a_hero"), 0.0001)
        assertEquals(0.84, imageOpacityFor(fallback, "a_cat_meat_dish"), 0.0001)
    }

    private fun imageOpacityFor(text: String, id: String): Double =
        childrenObjects(nodeById(text, id)).first { it.str("type") == "image" }.opacityOf()

    @Test
    fun serviceNegotiatesByCapabilityFieldsNotVersionCode() {
        val appMain = appMainDir()
        val mainRoot = File(appMain, "java")
        val service = File(mainRoot, "com/yexingyu/howtocook/tv/HowToCookHomeContentService.kt")
        val protocol = File(mainRoot, "com/yexingyu/howtocook/tv/logic/PanelProtocol.kt")
        val layout = File(mainRoot, "com/yexingyu/howtocook/tv/logic/PanelLayout.kt")
        assertTrue("应能读到 Service 源码", service.isFile)
        val serviceText = service.readText(Charsets.UTF_8)
        val protocolText = protocol.readText(Charsets.UTF_8)
        val layoutText = layout.readText(Charsets.UTF_8)

        // Service 读取能力字段并按协商结果选择 layout / 旧模板，layout 失败回退旧模板
        for (token in listOf(
            "PanelProtocol.BUNDLE_LAYOUT",
            "PanelProtocol.BUNDLE_LAYOUT_WIDTH_DP",
            "PanelProtocol.BUNDLE_LAYOUT_HEIGHT_DP",
            "PanelProtocol.selectTemplate",
            "PanelProtocol.fallbackTemplate",
            "builder.buildLayout(layoutWidthDp, layoutHeightDp)",
            "builder.build(mediaGrid)",
            "layoutWidthDp",
            "layoutHeightDp",
            "layoutScale=",
        )) {
            assertTrue("Service 缺少协商 / 日志点：$token", serviceText.contains(token))
        }
        // 记录 layoutWidthDp / layoutHeightDp 进日志
        assertTrue(serviceText.contains("layoutWidthDp=") && serviceText.contains("layoutHeightDp="))

        // Layout 使用 1148×420 设计基与顶层 background
        assertTrue(layoutText.contains("DESIGN_CANVAS_WIDTH_DP = 1148"))
        assertTrue(layoutText.contains("DESIGN_CANVAS_HEIGHT_DP = 420"))
        assertTrue(layoutText.contains("put(\"background\""))
        assertTrue(layoutText.contains("panel_bg_midnight_ceramic_warm"))

        // 绝不按版本号协商：三个文件里不得出现版本号判断
        for ((name, source) in listOf(
            "HowToCookHomeContentService.kt" to serviceText,
            "PanelProtocol.kt" to protocolText,
            "PanelLayout.kt" to layoutText,
        )) {
            for (forbidden in listOf("versionCode", "versionName", "BuildConfig.VERSION", "VERSION_CODES")) {
                assertFalse("$name 不应出现版本号判断「$forbidden」", source.contains(forbidden))
            }
        }
        // 不做调用方 UID / 包名校验（按项目既有规则，只做协议校验）
        for (forbidden in listOf("sendingUid", "getPackagesForUid")) {
            assertFalse("Service 不应出现 UID 校验 token「$forbidden」", serviceText.contains(forbidden))
        }
        // 协商能力常量存在且只按能力字段选择
        assertTrue(protocolText.contains("fun selectTemplate("))
        assertTrue(protocolText.contains("fun fallbackTemplate("))
        assertTrue(protocolText.contains("fun supportsLayout("))
    }

    private fun appMainDir(): File {
        val candidates = listOf(
            File("src/main"),
            File("app/src/main"),
            File(System.getProperty("user.dir") ?: ".", "src/main"),
            File(System.getProperty("user.dir") ?: ".", "app/src/main"),
        )
        return candidates.firstOrNull { File(it, "AndroidManifest.xml").isFile }
            ?: error("找不到 app/src/main（cwd=${System.getProperty("user.dir")}）")
    }

    // ------------------------------------------------------------------------------------------
    // vc50：今晚主推 / 最近观看大卡点击进该菜详情（而非换一道 / 列表页）
    // ------------------------------------------------------------------------------------------

    @Test
    fun vc50HeroAndRecentActionsOpenRecipeDetailWithFallbacks() {
        val today = PanelLayout.build(fullInputs, resources)

        // 1) hero：有真实菜谱 id → DeepLinks.recipeAction(tonight.id)，解析为 Recipe(tonight.id)
        val heroAction = nodeById(today, "a_hero").getValue("action").jsonObject
        assertEquals(DeepLinks.recipeAction("aquatic/红烧鱼"), heroAction.requiredStr("actionId"))
        assertEquals(DeepLinkRoute.Recipe("aquatic/红烧鱼"), DeepLinks.parse(heroAction.requiredStr("actionId")))
        assertTrue(heroAction.requiredStr("actionId").length <= PanelLayout.MAX_ACTION_ID)

        // 2) recent：有首条记录 → DeepLinks.recipeAction(firstRecent.id)
        val recentAction = nodeById(today, "a_recent").getValue("action").jsonObject
        assertEquals(DeepLinks.recipeAction("vegetable_dish/酸辣土豆丝"), recentAction.requiredStr("actionId"))
        assertEquals(DeepLinkRoute.Recipe("vegetable_dish/酸辣土豆丝"), DeepLinks.parse(recentAction.requiredStr("actionId")))

        // 3) today 里的 daily 保持 ACTION_DAILY，且 MainActivity 的 Daily 分支进 DetailActivity
        val dailyAction = nodeById(today, "a_daily").getValue("action").jsonObject.requiredStr("actionId")
        assertEquals(DeepLinks.ACTION_DAILY, dailyAction)
        assertEquals(DeepLinkRoute.Daily, DeepLinks.parse(dailyAction))

        // 4) tonight = null（hero 缺失）→ 保留 ACTION_TONIGHT 兜底
        val noHero = PanelLayout.build(fullInputs.copy(hero = null), resources)
        assertEquals(emptyList<String>(), PanelLayout.check(noHero))
        assertEquals(
            DeepLinks.ACTION_TONIGHT,
            nodeById(noHero, "a_hero").getValue("action").jsonObject.requiredStr("actionId"),
        )
        assertEquals(
            DeepLinkRoute.Tonight,
            DeepLinks.parse(nodeById(noHero, "a_hero").getValue("action").jsonObject.requiredStr("actionId")),
        )
        // 只缺 id 的 tonight 同样回落 ACTION_TONIGHT（不会产出不可解析的半吊子深链）
        val heroWithoutId = PanelLayout.build(
            fullInputs.copy(hero = PanelLayoutDish(name = "红烧鱼", difficulty = 4, calories = 570, estimatedMinutes = 40)),
            resources,
        )
        assertEquals(emptyList<String>(), PanelLayout.check(heroWithoutId))
        assertEquals(
            DeepLinks.ACTION_TONIGHT,
            nodeById(heroWithoutId, "a_hero").getValue("action").jsonObject.requiredStr("actionId"),
        )

        // 5) recent = null（「暂无浏览记录」）→ 保留 ACTION_RECENT（原列表页行为）
        val noRecent = PanelLayout.build(fullInputs.copy(recent = null), resources)
        assertEquals(emptyList<String>(), PanelLayout.check(noRecent))
        assertEquals(listOf("最近观看", "暂无浏览记录"), nodeById(noRecent, "a_recent").texts())
        assertEquals(
            DeepLinks.ACTION_RECENT,
            nodeById(noRecent, "a_recent").getValue("action").jsonObject.requiredStr("actionId"),
        )
        assertEquals(
            DeepLinkRoute.Recent,
            DeepLinks.parse(nodeById(noRecent, "a_recent").getValue("action").jsonObject.requiredStr("actionId")),
        )
        // 只缺 id 的 recent 同样回落 ACTION_RECENT
        val recentWithoutId = PanelLayout.build(
            fullInputs.copy(recent = PanelLayoutDish(name = "酸辣土豆丝", difficulty = 2, calories = 374, estimatedMinutes = 20)),
            resources,
        )
        assertEquals(
            DeepLinks.ACTION_RECENT,
            nodeById(recentWithoutId, "a_recent").getValue("action").jsonObject.requiredStr("actionId"),
        )

        // 6) 其余 6 个固定入口不变（favorites / catalog / search / 4 分类）
        val fixed = today
        assertEquals("howtocooktv://favorites", nodeById(fixed, "a_fav").getValue("action").jsonObject.requiredStr("actionId"))
        assertEquals("howtocooktv://catalog", nodeById(fixed, "a_catalog").getValue("action").jsonObject.requiredStr("actionId"))
        assertEquals("howtocooktv://search", nodeById(fixed, "a_search").getValue("action").jsonObject.requiredStr("actionId"))
        for (row in PanelLayout.CATEGORY_ROWS) {
            assertEquals(
                DeepLinks.categoryAction(row.key),
                nodeById(fixed, "a_cat_${row.key}").getValue("action").jsonObject.requiredStr("actionId"),
            )
        }

        // 7) 极长 id 使 actionId 超过宿主 80 字符上限 → 回落固定路由（保证快照仍通过自检，不被宿主整包拒绝）
        val tooLongId = "x".repeat(60)
        assertTrue(DeepLinks.recipeAction(tooLongId).length > PanelLayout.MAX_ACTION_ID)
        val longHero = PanelLayout.build(fullInputs.copy(hero = fullInputs.hero!!.copy(id = tooLongId)), resources)
        assertEquals(emptyList<String>(), PanelLayout.check(longHero))
        assertEquals(
            DeepLinks.ACTION_TONIGHT,
            nodeById(longHero, "a_hero").getValue("action").jsonObject.requiredStr("actionId"),
        )
        val longRecent = PanelLayout.build(fullInputs.copy(recent = fullInputs.recent!!.copy(id = tooLongId)), resources)
        assertEquals(emptyList<String>(), PanelLayout.check(longRecent))
        assertEquals(
            DeepLinks.ACTION_RECENT,
            nodeById(longRecent, "a_recent").getValue("action").jsonObject.requiredStr("actionId"),
        )
    }

    @Test
    fun vc50MainActivityRoutesRecipeActionToDetailActivity() {
        val mainRoot = File(appMainDir(), "java")
        val main = File(mainRoot, "com/yexingyu/howtocook/tv/MainActivity.kt")
        assertTrue("应能读到 MainActivity 源码", main.isFile)
        val text = main.readText(Charsets.UTF_8)

        // 面板点击 → ACTION_ID extra → DeepLinks.parse → applyRoute
        assertTrue(text.contains("PanelProtocol.EXTRA_ACTION_ID"))
        assertTrue(text.contains("DeepLinks.parse(raw)"))
        assertTrue(text.contains("applyRoute(route)"))

        // Recipe 分支：repo.recipeById(route.id) 命中后 startActivity(DetailActivity.intent(this, recipe.id))
        val recipeBranch = text.substringAfter("is DeepLinkRoute.Recipe ->").substringBefore("is DeepLinkRoute.Cook ->")
        assertTrue(recipeBranch.contains("repo.recipeById(route.id)"))
        assertTrue(recipeBranch.contains("startActivity(DetailActivity.intent(this, recipe.id))"))

        // Daily 分支（a_daily 的 howtocooktv://daily）也进该菜详情
        val dailyBranch = text.substringAfter("DeepLinkRoute.Daily ->").substringBefore("DeepLinkRoute.Tonight ->")
        assertTrue(dailyBranch.contains("startActivity(DetailActivity.intent(this, daily.id))"))

        // Tonight 分支仍是「换一道 + 聚焦 Hero」，不作为 hero 卡片的主路径（仅当作兜底）
        val tonightBranch = text.substringAfter("DeepLinkRoute.Tonight ->").substringBefore("DeepLinkRoute.Continue ->")
        assertTrue(tonightBranch.contains("picker.next("))
        assertFalse(tonightBranch.contains("DetailActivity.intent"))
    }

    // ------------------------------------------------------------------------------------------
    // vc51：actionId ≤80 恒成立 —— dishAction 优先 recipeActionCompact（原样 id，不百分号编码）
    // ------------------------------------------------------------------------------------------

    @Test
    fun vc51HeroDailyRecentUseCompactActionWithinHostLimit() {
        assertEquals("MAX_ACTION_ID 与 DeepLinks 同源", DeepLinks.MAX_ACTION_ID, PanelLayout.MAX_ACTION_ID)
        assertEquals(80, PanelLayout.MAX_ACTION_ID)

        val repo = RecipeRepository(DirectoryAssetSource(RecipeRepositoryTest.assetsRoot()))
        repo.preload()
        val all = repo.allRecipes()
        assertEquals(374, all.size)

        // 1) 374 道：compact 全部非空、原样 id、≤80、parse round-trip（含中文与 '/'）
        var minLen = Int.MAX_VALUE
        var maxLen = 0
        for (recipe in all) {
            val compact = DeepLinks.recipeActionCompact(recipe.id)
            assertNotNull("compact 必须非空：${recipe.id}", compact)
            val action = compact!!
            assertEquals("howtocooktv://recipe?id=${recipe.id}", action)
            assertTrue("compact 超 ${PanelLayout.MAX_ACTION_ID}：${recipe.id} -> $action", action.length <= PanelLayout.MAX_ACTION_ID)
            assertEquals(DeepLinkRoute.Recipe(recipe.id), DeepLinks.parse(action))
            minLen = minOf(minLen, action.length)
            maxLen = maxOf(maxLen, action.length)
        }
        assertEquals(31, minLen)
        assertEquals(55, maxLen)

        // 2) 今晚 tonight / daily / 最近首条 的实际 dishAction
        val dateKey = 20261225
        val daily = TonightPicker(repo).pickForDate(dateKey)!!
        val tonight = PanelLeadPicker.pick(all, dateKey, daily)!!
        val recent = all.first()
        fun toDish(recipe: Recipe) = PanelLayoutDish(
            id = recipe.id,
            name = recipe.name,
            difficulty = recipe.difficulty,
            calories = recipe.calories,
            estimatedMinutes = recipe.estimatedMinutes,
            summary = recipe.summary,
            coverCardUri = PanelCoverUris.cardUri(pkg, recipe.coverAssetPath),
            coverFullUri = PanelCoverUris.fullUri(pkg, recipe.fullCoverAssetPath ?: recipe.coverAssetPath),
        )
        val inputs = PanelLayoutInputs(
            dateKey = dateKey,
            activityComponent = activity,
            packageName = pkg,
            hero = toDish(tonight),
            daily = toDish(daily),
            recent = toDish(recent),
            favoriteCount = 2,
            catalogCount = repo.recipeCount,
            categoryCounts = PanelLayout.CATEGORY_ROWS.associate { row -> row.key to repo.recipesByCategory(row.key).size },
        )
        val text = PanelLayout.build(inputs, resources)
        assertEquals(emptyList<String>(), PanelLayout.check(text))
        val heroAction = nodeById(text, "a_hero").getValue("action").jsonObject.requiredStr("actionId")
        assertEquals(DeepLinks.recipeActionCompact(tonight.id), heroAction)
        assertEquals("hero actionId 应为紧凑深链（未编码原样 id）", "howtocooktv://recipe?id=${tonight.id}", heroAction)
        assertEquals(DeepLinkRoute.Recipe(tonight.id), DeepLinks.parse(heroAction))
        assertTrue("hero actionId 超长：$heroAction", heroAction.length <= PanelLayout.MAX_ACTION_ID)

        val recentAction = nodeById(text, "a_recent").getValue("action").jsonObject.requiredStr("actionId")
        assertEquals(DeepLinks.recipeActionCompact(recent.id), recentAction)
        assertEquals(DeepLinkRoute.Recipe(recent.id), DeepLinks.parse(recentAction))
        assertTrue("recent actionId 超长：$recentAction", recentAction.length <= PanelLayout.MAX_ACTION_ID)

        // a_daily 仍走 ACTION_DAILY（MainActivity Daily 分支进该菜 DetailActivity，见 vc50 源码护栏）
        val dailyAction = nodeById(text, "a_daily").getValue("action").jsonObject.requiredStr("actionId")
        assertEquals(DeepLinks.ACTION_DAILY, dailyAction)
        assertEquals(DeepLinkRoute.Daily, DeepLinks.parse(dailyAction))

        // 今晚实测那道「热干面」：compact 34 字符且解析回 Recipe("staple/热干面")
        val hotDry = all.first { it.name.contains("热干面") }
        val hotDryAction = DeepLinks.recipeActionCompact(hotDry.id)
        assertNotNull(hotDryAction)
        assertEquals("howtocooktv://recipe?id=${hotDry.id}", hotDryAction)
        assertEquals(34, hotDryAction!!.length)
        assertEquals(DeepLinkRoute.Recipe("staple/热干面"), DeepLinks.parse(hotDryAction))

        // 3) 含非法字符的 id：compact 为 null → 退回 recipeAction（转义后仍 ≤80，仍解析回该菜）
        val heroBase = fullInputs.hero ?: error("fullInputs.hero 缺失")
        val recentBase = fullInputs.recent ?: error("fullInputs.recent 缺失")
        val illegalId = "a/b c+d&e=f%20#g?h"
        assertNull(DeepLinks.recipeActionCompact(illegalId))
        val illegalHero = PanelLayout.build(fullInputs.copy(hero = heroBase.copy(id = illegalId)), resources)
        assertEquals(emptyList<String>(), PanelLayout.check(illegalHero))
        val illegalAction = nodeById(illegalHero, "a_hero").getValue("action").jsonObject.requiredStr("actionId")
        assertEquals(DeepLinks.recipeAction(illegalId), illegalAction)
        assertEquals(DeepLinkRoute.Recipe(illegalId), DeepLinks.parse(illegalAction))
        assertTrue(illegalAction.length <= PanelLayout.MAX_ACTION_ID)

        // 4) 无 id / 空白 id → 回落 fallbackAction（hero → ACTION_TONIGHT，recent → ACTION_RECENT）
        val noIdHero = PanelLayout.build(fullInputs.copy(hero = heroBase.copy(id = "")), resources)
        assertEquals(emptyList<String>(), PanelLayout.check(noIdHero))
        assertEquals(DeepLinks.ACTION_TONIGHT, nodeById(noIdHero, "a_hero").getValue("action").jsonObject.requiredStr("actionId"))
        val blankIdRecent = PanelLayout.build(fullInputs.copy(recent = recentBase.copy(id = "   ")), resources)
        assertEquals(emptyList<String>(), PanelLayout.check(blankIdRecent))
        assertEquals(DeepLinks.ACTION_RECENT, nodeById(blankIdRecent, "a_recent").getValue("action").jsonObject.requiredStr("actionId"))

        // 5) 极长 id：compact 与 recipeAction 都超 80 → 回落 fallbackAction
        val huge = "x".repeat(57)
        assertNull(DeepLinks.recipeActionCompact(huge))
        assertTrue(DeepLinks.recipeAction(huge).length > PanelLayout.MAX_ACTION_ID)
        val hugeHero = PanelLayout.build(fullInputs.copy(hero = heroBase.copy(id = huge)), resources)
        assertEquals(emptyList<String>(), PanelLayout.check(hugeHero))
        assertEquals(DeepLinks.ACTION_TONIGHT, nodeById(hugeHero, "a_hero").getValue("action").jsonObject.requiredStr("actionId"))
        val hugeRecent = PanelLayout.build(fullInputs.copy(recent = recentBase.copy(id = huge)), resources)
        assertEquals(emptyList<String>(), PanelLayout.check(hugeRecent))
        assertEquals(DeepLinks.ACTION_RECENT, nodeById(hugeRecent, "a_recent").getValue("action").jsonObject.requiredStr("actionId"))

        // 6) 80 字符边界 id（56 字符）：compact 恰好 80 → 命中 compact 而非 fallback
        val fit = "x".repeat(56)
        val fitAction = DeepLinks.recipeActionCompact(fit)
        assertNotNull(fitAction)
        assertEquals(80, fitAction!!.length)
        val fitHero = PanelLayout.build(fullInputs.copy(hero = heroBase.copy(id = fit)), resources)
        assertEquals(emptyList<String>(), PanelLayout.check(fitHero))
        val fitHeroAction = nodeById(fitHero, "a_hero").getValue("action").jsonObject.requiredStr("actionId")
        assertEquals(fitAction, fitHeroAction)
        assertEquals(DeepLinkRoute.Recipe(fit), DeepLinks.parse(fitHeroAction))
    }
}
