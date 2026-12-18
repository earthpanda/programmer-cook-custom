package com.yexingyu.howtocook.tv.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * v0.3.0 测试菜护栏（工程内静态校验，等价于 `tools/content-clean/guardrail_scan.py` 的核心 16 项）：
 * 扫描 `app/src/main/assets`（recipes / menu-pack / search-index / attribution / covers）——
 * - 374 条菜谱、374 has-cover、占位 0、卡片封面文件 374、full 374；
 * - 测试菜关键字 `testkitchen|Adonis|Golden Sunrise|测试菜|sample:true` 在 assets 文本与封面文件名 0 命中；
 * - uid / slug / name / id 唯一；封面文件全部 WebP；
 * - 内置包 `builtin-v1` / packVersion 4（W2 清洗 v3 + 封面成品图替换 41 道 v4）/ recipeCount 374；
 * - `attribution.json` 546 张（主封面 374 + 附加 172），许可证齐全。
 */
class AssetGuardrailTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private fun assets(): File = RecipeRepositoryTest.assetsRoot()

    @Test
    fun noTestKitchenOrSampleAssetsAnywhere() {
        val root = assets()
        // 与 guardrail_scan.py 同口径的测试菜 / 示例关键字（大小写不敏感，含 JSON 的 sample:true）
        val banned = Regex("testkitchen|Adonis|Golden Sunrise|测试菜|sample\"?\\s*:\\s*true", RegexOption.IGNORE_CASE)
        val dataFiles = File(root, "data").listFiles()!!.filter { it.isFile && (it.extension == "json" || it.extension == "md") }
        assertTrue("assets/data 下应有 6 个数据文件（recipes / search-index / menu-pack / placeholder / tips / attribution）", dataFiles.size >= 6)
        for (file in dataFiles) {
            val text = file.readText(Charsets.UTF_8)
            val hit = banned.find(text)
            assertFalse("${file.name} 命中测试菜护栏：${hit?.value}", hit != null)
        }
        // 封面文件名：全部 WebP，且不含测试菜关键字
        val cards = File(root, AssetPaths.COVERS).listFiles()!!.filter { it.isFile }
        val fulls = File(root, AssetPaths.COVERS_FULL).listFiles()!!.filter { it.isFile }
        assertTrue("covers 目录只应有 WebP 文件", cards.all { it.extension == "webp" } && fulls.all { it.extension == "webp" })
        assertFalse("封面文件名命中测试菜护栏", (cards + fulls).any { banned.containsMatchIn(it.name) })
        assertEquals(374, cards.count { it.extension == "webp" })
        assertEquals(374, fulls.count { it.extension == "webp" })
        // 不允许测试夹具（单测资源）/ 数据包 zip 混进正式 assets
        assertFalse(File(root, "pack-fixture").exists())
        assertFalse(File(root, "menu-pack.zip").exists())
    }

    @Test
    fun recipesMenuPackAndSearchIndexPassGuardrail() {
        val root = assets()
        val recipesFile = json.decodeFromString(
            RecipesFile.serializer(),
            File(root, AssetPaths.RECIPES).readText(Charsets.UTF_8),
        )
        val recipes = recipesFile.recipes
        assertEquals(374, recipes.size)
        assertEquals(374, recipes.map { it.id }.distinct().size)
        assertEquals(374, recipes.map { it.slug }.distinct().size)
        assertEquals(374, recipes.map { it.name }.distinct().size)
        assertEquals(374, recipes.map { it.uid }.distinct().size)
        assertTrue("uid 应为 howtocook:<id>", recipes.all { it.uid == "howtocook:${it.id}" })
        assertEquals(374, recipes.count { it.coverStatus == Recipe.COVER_STATUS_HAS_COVER && it.hasCover })
        assertEquals(0, recipes.count { it.coverStatus == Recipe.COVER_STATUS_PLACEHOLDER })
        assertEquals(0, recipes.count { it.cover.file == null || it.cover.fullFile == null })
        assertTrue("所有菜谱都应带来源 / 许可字段（v0.3.0）", recipes.all {
            it.sourceId == "howtocook" && it.sourceUrl.isNotBlank() && it.license == "Unlicense" && it.licenseUrl.isNotBlank()
        })
        assertEquals(10, recipesFile.categories.size)
        assertEquals(374, recipesFile.categories.sumOf { it.count })

        // 内置数据包清单：packId 保持 builtin-v1，packVersion 2 -> 3（清洗）-> 4（封面成品图替换），374 道
        val manifest = json.decodeFromString(
            MenuPackManifest.serializer(),
            File(root, AssetPaths.MENU_PACK).readText(Charsets.UTF_8),
        )
        assertEquals("builtin-v1", manifest.packId)
        assertEquals(4, manifest.effectiveVersion)
        assertEquals(374, manifest.recipeCount)
        assertEquals(374, manifest.sources.sumOf { it.recipeCount })
        assertEquals("howtocook", manifest.sources.first().sourceId)
        assertTrue("内置包清单不应出现测试菜来源", manifest.sources.none { it.sourceId.contains("testkitchen", ignoreCase = true) })

        // 搜索索引与菜谱一一对应
        val idx = json.decodeFromString(
            SearchIndexFile.serializer(),
            File(root, AssetPaths.SEARCH_INDEX).readText(Charsets.UTF_8),
        )
        assertEquals(374, idx.entries.size)
        assertEquals(374, idx.count)
        assertEquals(recipes.map { it.id }.toSet(), idx.entries.map { it.id }.toSet())
        assertEquals(374, idx.entries.count { it.hasCover })
    }

    @Test
    fun attributionJsonCoversAll546ImagesWithLicenses() {
        val attrFile = File(assets(), "data/attribution.json")
        assertTrue("应存在 assets/data/attribution.json（WP4.4 逐图署名清单）", attrFile.isFile)
        val doc = Json.parseToJsonElement(attrFile.readText(Charsets.UTF_8)).jsonObject
        assertEquals(1, doc.getValue("schemaVersion").jsonPrimitive.content.toInt())
        val counts = doc.getValue("counts").jsonObject
        assertEquals(546, counts.getValue("total").jsonPrimitive.content.toInt())
        assertEquals(374, counts.getValue("main").jsonPrimitive.content.toInt())
        assertEquals(172, counts.getValue("extra").jsonPrimitive.content.toInt())
        val images = doc.getValue("images").jsonArray
        assertEquals(546, images.size)
        var main = 0
        var extra = 0
        var unknownWeb = 0
        var unlicense = 0
        var webFix = 0
        val seen = HashSet<String>()
        for (el in images) {
            val obj = el.jsonObject
            val recipeId = obj.getValue("recipeId").jsonPrimitive.content
            val file = obj.getValue("file").jsonPrimitive.content
            val role = obj.getValue("role").jsonPrimitive.content
            val author = obj.getValue("author").jsonPrimitive.content
            val license = obj.getValue("license").jsonPrimitive.content
            val sourcePage = obj.getValue("sourcePageUrl").jsonPrimitive.content
            assertTrue("recipeId 不能为空", recipeId.isNotBlank())
            assertTrue("file 不能为空", file.isNotBlank())
            assertTrue("license 不能为空（unknown (web) 也要保留字面量）", license.isNotBlank())
            assertTrue("author 不能为空（网页图统一标注「网页来源未署名」）", author.isNotBlank())
            assertTrue("sourcePageUrl 不能为空（每张图都应可追溯）", sourcePage.startsWith("http"))
            assertTrue("同一张图不应重复出现在两个菜谱：$file@$recipeId", seen.add("$recipeId|$file"))
            when (role) {
                "main" -> main++
                "extra" -> extra++
                else -> error("未知 role：$role")
            }
            when (license) {
                "unknown (web)" -> {
                    unknownWeb++
                    assertEquals("网页来源未署名", author)
                }
                "Unlicense" -> unlicense++
            }
            if (obj["origin"]?.jsonPrimitive?.content == "web-fix") {
                webFix++
                assertEquals("main", role)
                assertTrue("web-fix 条目应有 site", !obj["site"]?.jsonPrimitive?.content.isNullOrBlank())
                assertTrue("web-fix 条目应有 note", !obj["note"]?.jsonPrimitive?.content.isNullOrBlank())
            }
        }
        assertEquals(374, main)
        assertEquals(172, extra)
        // 封面成品图替换 41 道后：unknown (web) 25→63，Unlicense 352→320（主封面 41 道原来源改为 unknown (web)）
        assertEquals(63, unknownWeb)
        assertEquals(320, unlicense)
        assertEquals(41, webFix)
        // 与 recipes.json 的 cover.images 总数一致
        val recipesFile = json.decodeFromString(
            RecipesFile.serializer(),
            File(assets(), AssetPaths.RECIPES).readText(Charsets.UTF_8),
        )
        assertEquals(546, recipesFile.recipes.sumOf { it.cover.images.size })
        assertEquals(63, recipesFile.recipes.count { it.mainCoverImage?.license == "unknown (web)" })
    }
}
