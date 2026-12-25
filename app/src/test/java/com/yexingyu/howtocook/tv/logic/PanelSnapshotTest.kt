package com.yexingyu.howtocook.tv.logic

import com.yexingyu.howtocook.tv.data.RecipeRepositoryTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.net.URLDecoder

/**
 * GHCP media_grid 9 卡快照单测（0.2.8，v2 映射；纯 Kotlin，不联网）：
 * 9 项齐全 / 字段与长度合规 / 两组 group / ≤ 65,536 字节 / ttl=60 / 图片 content:// 合法 /
 * 无数据静态兜底 / 旧宿主回落 media_row / 文本清洗与截断 / 封面 URI 与文件名安全。
 */
class PanelSnapshotTest {

    private val pkg = "com.yexingyu.howtocook.tv"
    private val activity = "com.yexingyu.howtocook.tv/.MainActivity"

    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    private fun decode(text: String): PanelSnapshot = json.decodeFromString(PanelSnapshot.serializer(), text)

    private fun dish(name: String, difficulty: Int = 2, calories: Int = 252, file: String = name): PanelDish =
        PanelDish(
            name = name,
            difficulty = difficulty,
            calories = calories,
            coverCardUri = PanelCoverUris.cardUri(pkg, "covers/${file}-480.webp"),
            coverFullUri = PanelCoverUris.fullUri(pkg, "covers/full/${file}-960.webp"),
        )

    private fun richInputs(): PanelInputs = PanelInputs(
        dateKey = 20261218,
        activityComponent = activity,
        daily = dish("西红柿炒鸡蛋", 2, 252),
        tonight = dish("可乐鸡翅", 3, 960),
        breakfastCount = 25,
        breakfastCoverUri = PanelCoverUris.cardUri(pkg, "covers/手抓饼-480.webp"),
        categories = listOf(
            PanelCategoryInput("meat_dish", "荤菜", 111, PanelCoverUris.cardUri(pkg, "covers/宫保鸡丁-480.webp")),
            PanelCategoryInput("vegetable_dish", "素菜", 65, PanelCoverUris.cardUri(pkg, "covers/酸辣土豆丝-480.webp")),
            PanelCategoryInput("soup", "汤与粥", 24, PanelCoverUris.cardUri(pkg, "covers/紫菜蛋花汤-480.webp")),
        ),
        catalogCount = 374,
        catalogCoverUri = PanelCoverUris.cardUri(pkg, "covers/拔丝土豆-480.webp"),
        favoriteCount = 12,
        favoriteCoverUri = PanelCoverUris.cardUri(pkg, "covers/菠菜炒鸡蛋-480.webp"),
        recentCount = 5,
        recentCoverUri = PanelCoverUris.cardUri(pkg, "covers/芋泥雪媚娘-480.webp"),
        fallbackCoverUri = PanelCoverUris.cardUri(pkg, "covers/拔丝土豆-480.webp"),
    )

    @Test
    fun buildsNineCardV2GridSnapshotWithinLimits() {
        val text = PanelSnapshotBuilder.build(richInputs(), mediaGridSupported = true)
        val bytes = text.toByteArray(Charsets.UTF_8).size
        assertTrue("快照 UTF-8 应 ≤ 65536 字节（实际 $bytes）", bytes <= PanelSnapshotBuilder.MAX_BYTES)
        assertFalse("紧凑 JSON 不应带换行", text.contains('\n'))
        assertFalse(text.contains("null"))

        val snap = decode(text)
        assertEquals(1, snap.protocolMajor)
        assertEquals("howtocooktv-grid-20261218", snap.snapshotId)
        assertTrue(snap.snapshotId.isNotBlank() && snap.snapshotId.length <= 80)
        assertEquals("media_grid", snap.template)
        assertEquals("今天吃什么", snap.title)
        assertEquals("personal", snap.privacy)
        assertEquals(60, snap.ttlSeconds)
        assertTrue(snap.ttlSeconds in 1..300)
        assertEquals(9, snap.items.size)
        assertEquals(9, snap.items.map { it.id }.distinct().size)

        // 1 主卡 lead：今晚吃什么（真实封面 + 菜名 + 难度/卡路里）
        val lead = snap.items[0]
        assertEquals("tonight", lead.id)
        assertEquals("可乐鸡翅", lead.title)
        assertEquals("今晚吃什么 · ★★★ · 约 960 大卡（估算）", lead.subtitle)
        assertEquals("howtocooktv://tonight", lead.actionId)
        assertTrue(lead.image!!.startsWith("content://$pkg.covers/cover/full/"))
        assertNull(lead.showCaption)
        assertNull(lead.group)

        // 2 叠卡：今日推荐（与首页 Hero 同 yyyyMMdd 种子）
        val daily = snap.items[1]
        assertEquals("daily", daily.id)
        assertEquals("西红柿炒鸡蛋", daily.title)
        assertEquals("今日推荐 · ★★ · 约 252 大卡（估算）", daily.subtitle)
        assertEquals("howtocooktv://daily", daily.actionId)
        assertEquals(true, daily.showCaption)

        // 3 叠卡：早餐分类卡（0.5.0 整改①：替换原继续做饭卡；真实计数 + 分类深链 + 复用叠卡样式）
        val breakfast = snap.items[2]
        assertEquals("breakfast", breakfast.id)
        assertEquals("早餐", breakfast.title)
        assertEquals("元气开场 · 25 道", breakfast.subtitle)
        assertEquals("howtocooktv://category/breakfast", breakfast.actionId)
        assertEquals(true, breakfast.showCaption)
        assertNull(breakfast.group)
        assertTrue(breakfast.image!!.startsWith("content://$pkg.covers/cover/card/"))

        // 4–6 第 3 列列表：分类（荤菜 / 素菜 / 汤与粥）
        val categories = snap.items.subList(3, 6)
        assertEquals(listOf("cat-meat_dish", "cat-vegetable_dish", "cat-soup"), categories.map { it.id })
        assertEquals(listOf("荤菜", "素菜", "汤与粥"), categories.map { it.title })
        assertEquals(listOf("111 道菜", "65 道菜", "24 道菜"), categories.map { it.subtitle })
        assertEquals(
            listOf(
                "howtocooktv://category/meat_dish",
                "howtocooktv://category/vegetable_dish",
                "howtocooktv://category/soup",
            ),
            categories.map { it.actionId },
        )
        assertTrue(categories.all { it.group == "分类" })

        // 7–9 第 4 列列表：快捷入口（0.2.8 口径更新：第 1 项 「全部菜谱」→ howtocooktv://catalog）
        val shortcuts = snap.items.subList(6, 9)
        assertEquals(listOf("catalog", "favorites", "recent"), shortcuts.map { it.id })
        assertEquals(listOf("全部菜谱", "我的收藏", "最近观看"), shortcuts.map { it.title })
        assertEquals("共 374 道 · 全部分类", shortcuts[0].subtitle)
        assertEquals("已收藏 12 道", shortcuts[1].subtitle)
        assertEquals("最近看过 5 道", shortcuts[2].subtitle)
        assertEquals(
            listOf(
                "howtocooktv://catalog",
                "howtocooktv://favorites",
                "howtocooktv://recent",
            ),
            shortcuts.map { it.actionId },
        )
        assertTrue(shortcuts.all { it.group == "快捷入口" })
        // 0.3.0 口径：面板快照不再暴露「按食材」入口（卡片 / actionId 都不出现）
        assertFalse("快照不应再出现按食材入口", text.contains("mode=ingredient"))
        assertFalse("快照不应再出现「按食材」文案", text.contains("按食材"))
        assertFalse("快照不应再出现 search? 入口", text.contains("howtocooktv://search"))

        // 两组 group 必须不同（宿主按 group 分组）
        val groups = snap.items.mapNotNull { it.group }.distinct()
        assertEquals(listOf("分类", "快捷入口"), groups)

        // 每项字段合规 + 图片 URI 合法（content:// 无 query/fragment）
        for (item in snap.items) {
            assertTrue(item.id.isNotBlank() && item.id.length <= 80)
            assertTrue(item.title.isNotBlank() && item.title.length <= 80)
            assertTrue((item.subtitle?.length ?: 0) <= 160)
            assertEquals(activity, item.activity)
            val action = item.actionId
            assertTrue(!action.isNullOrBlank() && action.length <= 80)
            assertTrue(action!!.startsWith("howtocooktv://"))
            val image = item.image
            assertTrue(PanelSnapshotBuilder.isAllowedImageUri(image))
            assertTrue(image!!.startsWith("content://$pkg.covers/cover/"))
            assertFalse(image.contains('?'))
            assertFalse(image.contains('#'))
        }

        // 用现有封面验证「图片 ≤ 2 MiB」：374 张 480×270 全部达标
        val covers = File(RecipeRepositoryTest.assetsRoot(), "covers")
            .listFiles { f -> f.isFile && f.extension == "webp" } ?: emptyArray()
        assertEquals(374, covers.size)
        assertTrue(covers.all { it.length() <= 2L * 1024 * 1024 })
    }

    /**
     * P0（v0.3.0）：宿主 `HomeContentModel.parse` 用 `org.json` 的 `get()` 读 `protocolMajor` 等必需字段，
     * 缺任一键即 `JSONException` → `invalidSnapshot` → 面板空白。这里断言**原始 JSON 文本**（不是 decode 后对象——
     * decode 会用 data class 默认值补出 protocolMajor=1，掩盖字段被 encodeDefaults=false 省略的问题）。
     */
    @Test
    fun rawJsonTextExplicitlyContainsAllHostRequiredKeys() {
        val text = PanelSnapshotBuilder.build(richInputs(), mediaGridSupported = true)
        // 冒烟证据：把真实构建出的原始 JSON 打印到 JUnit system-out（verify/v030-smoke/repro-protocolMajor-fixed.txt 从测试报告抽取）
        println("[PanelSnapshotTest] raw-json(media_grid)=" + text)
        // 1) 原始文本开头就是显式 protocolMajor:1（JSON 数字，不是字符串 / null）
        assertTrue("原始 JSON 应以 {\"protocolMajor\":1, 开头：${text.take(90)}", text.startsWith("{\"protocolMajor\":1,"))
        assertFalse("protocolMajor 不能是字符串", text.contains("\"protocolMajor\":\""))
        assertFalse("protocolMajor 不能是 null", text.contains("\"protocolMajor\":null"))
        // 2) 宿主必读字段全部以原始文本形式出现
        for (fragment in listOf(
            "\"protocolMajor\":1",
            "\"snapshotId\":\"howtocooktv-grid-20261218\"",
            "\"template\":\"media_grid\"",
            "\"title\":\"今天吃什么\"",
            "\"privacy\":\"personal\"",
            "\"ttlSeconds\":60",
            "\"items\":[",
            "\"id\":\"tonight\"",
            "\"title\":\"可乐鸡翅\"",
            "\"activity\":\"com.yexingyu.howtocook.tv/.MainActivity\"",
            "\"actionId\":\"howtocooktv://tonight\"",
            "\"showCaption\":true",
            "\"group\":\"分类\"",
            "\"group\":\"快捷入口\"",
        )) {
            assertTrue("原始 JSON 文本必须包含 $fragment", text.contains(fragment))
        }
        // 3) 「必需 key 集合 ⊆ 实际 JSON key 集合」：解析成 JsonObject 比对（不经 PanelSnapshot 反序列化）
        val root = Json.parseToJsonElement(text).jsonObject
        assertTrue(
            "顶层必需 key 缺失：${PanelSnapshotBuilder.REQUIRED_ROOT_KEYS - root.keys}",
            root.keys.containsAll(PanelSnapshotBuilder.REQUIRED_ROOT_KEYS),
        )
        assertEquals("1", root.getValue("protocolMajor").jsonPrimitive.content)
        assertFalse("protocolMajor 必须是 JSON 整数", root.getValue("protocolMajor").jsonPrimitive.isString)
        assertEquals(60, root.getValue("ttlSeconds").jsonPrimitive.content.toInt())
        val items = root.getValue("items").jsonArray
        assertEquals(9, items.size)
        items.forEachIndexed { i, el ->
            val obj = el.jsonObject
            assertTrue(
                "item[$i] 缺必需 key：${PanelSnapshotBuilder.REQUIRED_ITEM_KEYS - obj.keys}",
                obj.keys.containsAll(PanelSnapshotBuilder.REQUIRED_ITEM_KEYS),
            )
            val actionId = obj["actionId"]?.jsonPrimitive?.content.orEmpty()
            if (actionId.isNotEmpty()) {
                assertTrue("item[$i] actionId 非空时必须有 activity", !obj["activity"]?.jsonPrimitive?.content.isNullOrEmpty())
            }
        }
        // 4) 宿主契约自检：0 违规；文本内不含 null（可空字段直接省略）
        assertEquals(emptyList<String>(), PanelSnapshotBuilder.hostContractViolations(text))
        assertFalse(text.contains("null"))

        // 5) media_row 回落与静态兜底同样显式带 protocolMajor:1
        val row = PanelSnapshotBuilder.build(richInputs(), mediaGridSupported = false)
        assertTrue(row.startsWith("{\"protocolMajor\":1,"))
        assertTrue(row.contains("\"template\":\"media_row\""))
        assertEquals(emptyList<String>(), PanelSnapshotBuilder.hostContractViolations(row))
        val fallback = PanelSnapshotBuilder.fallback(20261218, activity, mediaGridSupported = true)
        assertTrue(fallback.startsWith("{\"protocolMajor\":1,"))
        assertTrue(fallback.contains("\"snapshotId\":\"howtocooktv-grid-20261218\""))
        assertEquals(emptyList<String>(), PanelSnapshotBuilder.hostContractViolations(fallback))

        // 6) 反例：把 protocolMajor 从原始文本里删掉（复现 W5 的旧行为）→ 自检必须抓出，证明检查的是原始文本
        val broken = text.replace("\"protocolMajor\":1,", "")
        assertFalse("旧行为（缺 protocolMajor）应被自检拒绝", PanelSnapshotBuilder.hostContractViolations(broken).isEmpty())
        assertTrue(PanelSnapshotBuilder.hostContractViolations(broken).any { it.contains("protocolMajor") })
        // 反例：actionId 非空但缺 activity → 宿主会拒绝（action without activity）
        val brokenAction = text.replace("\"activity\":\"com.yexingyu.howtocook.tv/.MainActivity\",", "")
        assertTrue(PanelSnapshotBuilder.hostContractViolations(brokenAction).isNotEmpty())
    }

    @Test
    fun fallbackSnapshotKeepsAllNineSlotsWithStaticTexts() {
        val text = PanelSnapshotBuilder.fallback(20261218, activity, mediaGridSupported = true)
        val bytes = text.toByteArray(Charsets.UTF_8).size
        assertTrue("兜底快照应 ≤ 65536 字节（实际 $bytes）", bytes <= PanelSnapshotBuilder.MAX_BYTES)

        val snap = decode(text)
        assertEquals("media_grid", snap.template)
        assertEquals(9, snap.items.size)
        assertEquals(9, snap.items.map { it.id }.distinct().size)
        // 无数据时用静态兜底卡，不留空槽
        assertEquals("今晚吃什么", snap.items[0].title)
        assertEquals("随机帮我选一道", snap.items[0].subtitle)
        assertEquals("今日推荐", snap.items[1].title)
        assertEquals("早餐", snap.items[2].title)
        assertEquals("元气开场", snap.items[2].subtitle)
        assertEquals("howtocooktv://category/breakfast", snap.items[2].actionId)
        assertEquals(listOf("暂无", "暂无", "暂无"), snap.items.subList(3, 6).map { it.subtitle })
        assertEquals("全部菜谱", snap.items[6].title)
        assertEquals("全部分类", snap.items[6].subtitle)
        assertEquals("howtocooktv://catalog", snap.items[6].actionId)
        assertEquals("还没有收藏", snap.items[7].subtitle)
        assertEquals("还没有记录", snap.items[8].subtitle)
        assertFalse(text.contains("mode=ingredient"))
        assertFalse(text.contains("按食材"))
        // 没有兜底封面时不写 image（不能写非法 URI）
        assertTrue(snap.items.all { it.image == null })
        // 每项仍可点击
        assertTrue(snap.items.all { it.activity == activity && !it.actionId.isNullOrBlank() })
    }

    @Test
    fun oldHostWithoutMediaGridGetsMediaRowWithSixItems() {
        val text = PanelSnapshotBuilder.build(richInputs(), mediaGridSupported = false)
        val snap = decode(text)
        assertEquals("media_row", snap.template)
        assertEquals("howtocooktv-row-20261218", snap.snapshotId)
        assertEquals(6, snap.items.size)
        assertTrue(snap.items.all { it.group == null && it.showCaption == null })
        assertFalse("media_row 不应带 group 字段", text.contains("\"group\""))
        assertFalse("media_row 不应带 showCaption 字段", text.contains("showCaption"))
        assertEquals("howtocooktv://tonight", snap.items[0].actionId)
        assertEquals("howtocooktv://category/soup", snap.items[5].actionId)
        assertTrue(text.toByteArray(Charsets.UTF_8).size <= PanelSnapshotBuilder.MAX_BYTES)
    }

    @Test
    fun truncatesAndSanitizesTextFields() {
        val longName = "红".repeat(200)
        val weird = "标题\n换行\u202E反转" + "长".repeat(170)
        val inputs = richInputs().copy(
            tonight = PanelDish(longName, difficulty = 3, calories = 100),
            daily = PanelDish("bad\u0000name", 3, 100),
            categories = listOf(PanelCategoryInput("meat_dish", weird, 5)),
        )
        val text = PanelSnapshotBuilder.build(inputs)
        assertTrue(text.toByteArray(Charsets.UTF_8).size <= PanelSnapshotBuilder.MAX_BYTES)

        val snap = decode(text)
        val lead = snap.items[0]
        assertEquals(80, lead.title.length)
        assertTrue(lead.subtitle!!.length <= 160)
        assertTrue(snap.items[1].title.contains("bad name"))
        assertFalse(snap.items[1].title.contains('\u0000'))
        assertEquals(80, snap.items[3].title.length)
        for (item in snap.items) {
            assertTrue(item.title.length <= 80)
            assertTrue((item.subtitle?.length ?: 0) <= 160)
            assertTrue((item.group?.length ?: 0) <= 24)
            // 无 ISO 控制字符 / 双向控制字符
            val all = (item.title + (item.subtitle ?: "")).toCharArray()
            assertTrue(all.none { Character.isISOControl(it) || it in '\u202A'..'\u202E' || it in '\u2066'..'\u2069' })
        }
        // 空字符串清理
        assertEquals("", PanelSnapshotBuilder.clean(" \n\t ", 10))
        assertEquals("红", PanelSnapshotBuilder.clean("  红  ", 10))
    }

    @Test
    fun coverUrisUseContentSchemeWithEncodedNamesAndNoQuery() {
        val name = "vegetable_dish__西红柿炒鸡蛋-480.webp"
        val card = PanelCoverUris.cardUri(pkg, "covers/$name")
        assertEquals("content://$pkg.covers/cover/card/${DeepLinks.encodeComponent(name)}", card)
        assertTrue(PanelSnapshotBuilder.isAllowedImageUri(card))
        assertEquals(name, URLDecoder.decode(card!!.substringAfterLast('/'), "UTF-8"))
        val full = PanelCoverUris.fullUri(pkg, "covers/full/${name.replace("-480", "-960")}")
        assertTrue(full!!.startsWith("content://$pkg.covers/cover/full/"))
        assertFalse(full.contains('?'))
        assertFalse(full.contains('#'))

        assertNull(PanelCoverUris.cardUri(pkg, null))
        assertNull(PanelCoverUris.cardUri(pkg, ""))
        assertNull(PanelCoverUris.cardUri(pkg, "covers/x.jpg"))
        assertEquals("$pkg.covers", PanelCoverUris.authority(pkg))

        // 允许的图片 URI 规则
        assertTrue(PanelSnapshotBuilder.isAllowedImageUri("android.resource://$pkg/2131234567"))
        assertFalse(PanelSnapshotBuilder.isAllowedImageUri("https://example.com/a.jpg"))
        assertFalse(PanelSnapshotBuilder.isAllowedImageUri("http://example.com/a.jpg"))
        assertFalse(PanelSnapshotBuilder.isAllowedImageUri("file:///sdcard/a.jpg"))
        assertFalse(PanelSnapshotBuilder.isAllowedImageUri("content://$pkg.covers/cover/card/a.webp?x=1"))
        assertFalse(PanelSnapshotBuilder.isAllowedImageUri("content://$pkg.covers/cover/card/a.webp#frag"))
        assertFalse(PanelSnapshotBuilder.isAllowedImageUri(null))
        assertFalse(PanelSnapshotBuilder.isAllowedImageUri(""))
    }

    @Test
    fun coverFileNamesAreValidated() {
        assertTrue(PanelCoverUris.isSafeFileName("vegetable_dish__西红柿炒鸡蛋-480.webp"))
        assertTrue(PanelCoverUris.isSafeFileName("a.webp"))
        assertFalse(PanelCoverUris.isSafeFileName(""))
        assertFalse(PanelCoverUris.isSafeFileName("a.jpg"))
        assertFalse(PanelCoverUris.isSafeFileName("../../etc/passwd"))
        assertFalse(PanelCoverUris.isSafeFileName("../a.webp"))
        assertFalse(PanelCoverUris.isSafeFileName("sub/a.webp"))
        assertFalse(PanelCoverUris.isSafeFileName("sub\\a.webp"))
        assertFalse(PanelCoverUris.isSafeFileName(".hidden.webp"))
        assertFalse(PanelCoverUris.isSafeFileName("bad\u0000.webp"))
        assertFalse(PanelCoverUris.isSafeFileName("x".repeat(201) + ".webp"))
    }
}
