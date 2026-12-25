package com.yexingyu.howtocook.tv.data

import com.yexingyu.howtocook.tv.logic.RecipeFilters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * vc31：外部数据包首页轻量扫描器 [HomeIndexScanner] + 扫描缓存 [HomeIndexCache] 单测。
 *
 * 背景：主盒生效的是外部数据包 `menu-pack-cn` v5（无 `data/home-index.json`），vc30 `preloadHome()` 回退完整
 * 3MB recipes.json 解析（~1.5s）。vc31 用扫描器只抽首页字段，结果必须与 `tools/gen_home_index.py` 生成的
 * 随包 home-index.json 逐字段一致（否则首屏 Hero / 一桌菜 / 场景行数据会漂移）。
 */
class HomeIndexScannerTest {

    private fun assetsRoot(): File = RecipeRepositoryTest.assetsRoot()

    @Test
    fun scannerMatchesPackagedHomeIndexAndAirFryerFlagOnEveryRecipe() {
        val recipesText = File(assetsRoot(), "data/recipes.json").readText(Charsets.UTF_8)
        val scanned = HomeIndexScanner(recipesText).scan()
        val packaged = HowToCookJson.decodeFromString(
            HomeIndexFile.serializer(),
            File(assetsRoot(), "data/home-index.json").readText(Charsets.UTF_8),
        )
        assertEquals(1, scanned.schemaVersion)
        assertEquals(packaged.sourceId, scanned.sourceId)
        assertEquals(packaged.recipes.size, scanned.recipes.size)
        assertEquals(packaged.recipeCount, scanned.recipeCount)
        val full = RecipeRepository(DirectoryAssetSource(assetsRoot())).allRecipes()
        assertEquals(full.size, scanned.recipes.size)
        for (i in packaged.recipes.indices) {
            val p = packaged.recipes[i]
            val s = scanned.recipes[i]
            assertEquals("[$i] id", p.id, s.id)
            assertEquals("[$i] name", p.name, s.name)
            assertEquals("[$i] category", p.category, s.category)
            assertEquals("[$i] categoryName", p.categoryName, s.categoryName)
            assertEquals("[$i] summary", p.summary, s.summary)
            assertEquals("[$i] difficulty", p.difficulty, s.difficulty)
            assertEquals("[$i] calories", p.calories, s.calories)
            assertEquals("[$i] estimatedMinutes", p.estimatedMinutes, s.estimatedMinutes)
            assertEquals("[$i] coverStatus", p.coverStatus, s.coverStatus)
            assertEquals("[$i] coverFile", p.coverFile, s.coverFile)
            assertEquals("[$i] fullCoverFile", p.fullCoverFile, s.fullCoverFile)
            assertEquals("[$i] tags", p.tags, s.tags)
            assertEquals("[$i] tools", p.tools, s.tools)
            assertEquals("[$i] airFryer", p.airFryer, s.airFryer)
            assertEquals("[$i] airFryer 口径 = mentionsAirFryer", RecipeFilters.mentionsAirFryer(full[i]), s.airFryer)
            assertEquals("[$i] 随包索引无 sid（默认空）", "", p.sourceId)
            assertEquals("[$i] 扫描保留逐条 sourceId", "howtocook", s.sourceId)
        }
        assertEquals("数据事实：10 道空气炸锅", 10, scanned.recipes.count { it.airFryer })
    }

    @Test
    fun scannerHandlesEscapesNullsAndNestedKeywordPaths() {
        val json = """
            {
              "schemaVersion": 1,
              "sourceId": "howtocook",
              "recipes": [
                {
                  "id": "a/1", "name": "带\"引号\"\\与\t制表", "category": "meat", "categoryName": "荤菜",
                  "summary": "第一行\n第二行", "difficulty": 2, "calories": 300,
                  "estimatedMinutes": null, "coverStatus": "no_cover",
                  "cover": { "file": null, "fullFile": "covers/full/x.webp", "width": 960 },
                  "tags": ["新手友好", "家常"], "tools": ["锅"],
                  "ingredients": [ { "title": "主料", "items": ["土豆", "空气炸锅纸"] } ],
                  "steps": { "flat": [ { "text": "切块" } ], "sections": [] },
                  "searchText": "", "sourceId": "xin"
                },
                {
                  "id": "b/2", "name": "普通菜", "category": "soup", "categoryName": "汤",
                  "summary": "", "difficulty": 1, "calories": 0, "estimatedMinutes": 45,
                  "coverStatus": "has_cover", "cover": { "file": "covers/b.webp", "fullFile": null },
                  "tags": [], "tools": [],
                  "ingredients": [],
                  "steps": { "flat": [], "sections": [ { "title": "煮", "steps": [ { "text": "用空气炸锅烤" } ] } ] },
                  "searchText": "", "sourceId": "howtocook"
                }
              ]
            }
        """.trimIndent()
        val index = HomeIndexScanner(json).scan()
        assertEquals(2, index.recipes.size)
        val a = index.recipes[0]
        assertEquals("a/1", a.id)
        assertEquals("带\"引号\"\\与\t制表", a.name)
        assertEquals("第一行\n第二行", a.summary)
        assertEquals(2, a.difficulty)
        assertEquals(300, a.calories)
        assertNull(a.estimatedMinutes)
        assertEquals("no_cover", a.coverStatus)
        assertNull(a.coverFile)
        assertEquals("covers/full/x.webp", a.fullCoverFile)
        assertEquals(listOf("新手友好", "家常"), a.tags)
        assertEquals(listOf("锅"), a.tools)
        assertTrue("ingredients[].items 含关键字 → airFryer", a.airFryer)
        assertEquals("xin", a.sourceId)
        val b = index.recipes[1]
        assertEquals(45, b.estimatedMinutes)
        assertEquals("covers/b.webp", b.coverFile)
        assertNull(b.fullCoverFile)
        assertTrue("steps.sections[].steps[].text 含关键字 → airFryer", b.airFryer)
        assertEquals("howtocook", b.sourceId)
    }

    @Test
    fun scannerRejectsMalformedJson() {
        for (bad in listOf("", "{", "{\"recipes\": [ { \"id\": \"x\"", "{\"recipes\": [ { \"id\": \"x\\q\" } ] }")) {
            var threw = false
            try {
                HomeIndexScanner(bad).scan()
            } catch (e: RuntimeException) {
                threw = true
            }
            assertTrue("非法 JSON 应抛出异常以便调用方回退：$bad", threw)
        }
    }

    @Test
    fun cacheRoundTripsAndRejectsCorrupt() {
        val recipesText = File(assetsRoot(), "data/recipes.json").readText(Charsets.UTF_8)
        val scanned = HomeIndexScanner(recipesText).scan()
        val encoded = HomeIndexCache.encode(scanned)
        val decoded = HomeIndexCache.decode(encoded)
        assertNotNull(decoded)
        assertEquals(scanned.sourceId, decoded!!.sourceId)
        assertEquals(scanned.recipes.size, decoded.recipes.size)
        assertEquals(scanned.recipes, decoded.recipes)
        // 特殊字符（tab / 换行 / 反斜杠 / 列表分隔符）往返
        val weird = HomeIndexFile(
            schemaVersion = 1,
            sourceId = "src",
            recipeCount = 1,
            recipes = listOf(
                HomeRecipeIndex(
                    id = "i\t1", name = "名\n字\\号", category = "c", categoryName = "cn", summary = "s\u0001x",
                    difficulty = 3, calories = 100, estimatedMinutes = 7, coverStatus = "has_cover",
                    coverFile = "a\tb.webp", fullCoverFile = null, tags = listOf("t1", "t\u00012"),
                    tools = listOf("锅\t铲"), airFryer = true, sourceId = "s2",
                ),
            ),
        )
        assertEquals(weird.recipes, HomeIndexCache.decode(HomeIndexCache.encode(weird))!!.recipes)
        // 损坏 / 截断 → null（调用方重新扫描）
        assertNull(HomeIndexCache.decode("garbage"))
        assertNull(HomeIndexCache.decode("HTCHOME1\tX\t2\na\tb\n"))
        assertNull(HomeIndexCache.decode(encoded.take(encoded.length / 2) + "\n"))
        assertNull(HomeIndexCache.decode(encoded.replace("HTCHOME1", "HTCHOME9")))
    }

    @Test
    fun externalPackWithoutIndexScansOnceThenReadsCache() {
        val tmp = File(System.getProperty("java.io.tmpdir") ?: ".", "howtocook-scan-cache-test-${System.nanoTime()}")
        val dataDir = File(tmp, "data")
        val cacheDir = File(tmp, "cache")
        dataDir.mkdirs()
        try {
            for (name in listOf("recipes.json", "placeholder.json", "search-index.json", "tips.json")) {
                val src = File(assetsRoot(), "data/$name")
                if (src.isFile) src.copyTo(File(dataDir, name), overwrite = true)
            }
            // 外部包：没有 data/home-index.json（与主盒 menu-pack-cn v5 一致）
            assertFalse(File(dataDir, "home-index.json").exists())

            val repo1 = RecipeRepository(
                source = DirectoryAssetSource(tmp),
                homeCacheDir = cacheDir,
                homeCacheKey = "menu-pack-cn-v5",
            )
            val home1 = repo1.preloadHome()
            assertFalse("无索引外部包走扫描轻量路径", home1.complete)
            assertEquals(374, home1.recipes.size)
            val cacheFile = File(cacheDir, "home-index-menu-pack-cn-v5.txt")
            assertTrue("首次扫描后应写出本地缓存", cacheFile.isFile && cacheFile.length() > 10_000)

            // 第二次冷启动（新仓库实例）：即使 recipes.json 不可读也命中缓存（证明首屏不走扫描 / 全量解析）
            File(dataDir, "recipes.json").delete()
            val repo2 = RecipeRepository(
                source = DirectoryAssetSource(tmp),
                homeCacheDir = cacheDir,
                homeCacheKey = "menu-pack-cn-v5",
            )
            val home2 = repo2.preloadHome()
            assertFalse(home2.complete)
            assertEquals(374, home2.recipes.size)
            assertEquals(home1.recipes, home2.recipes)
            assertEquals(10, home2.palettes.byCategory.size)
            // 缓存键不匹配（换了版本）→ 不命中旧缓存
            val repo3 = RecipeRepository(
                source = DirectoryAssetSource(tmp),
                homeCacheDir = cacheDir,
                homeCacheKey = "menu-pack-cn-v6",
            )
            assertFalse(File(cacheDir, "home-index-menu-pack-cn-v6.txt").isFile)
            var repo3Failed = false
            try {
                repo3.preloadHome()
            } catch (e: RuntimeException) {
                repo3Failed = true
            }
            assertTrue("换版本无缓存且 recipes.json 缺失 → 回退完整目录失败（旧语义）", repo3Failed)
        } finally {
            tmp.deleteRecursively()
        }
    }

    @Test
    fun perRecipeSourceIdIsPreservedByHomeMapping() {
        val tmp = File(System.getProperty("java.io.tmpdir") ?: ".", "howtocook-multi-source-test-${System.nanoTime()}")
        val dataDir = File(tmp, "data")
        dataDir.mkdirs()
        try {
            File(assetsRoot(), "data/placeholder.json").copyTo(File(dataDir, "placeholder.json"), overwrite = true)
            File(dataDir, "recipes.json").writeText(
                """
                {"schemaVersion":1,"sourceId":"howtocook","recipes":[
                  {"id":"x/1","name":"甲","category":"meat","categoryName":"荤菜","summary":"s","difficulty":1,"calories":10,
                   "estimatedMinutes":10,"coverStatus":"no_cover","cover":{"file":null,"fullFile":null},"tags":[],"tools":[],
                   "ingredients":[],"steps":{"flat":[],"sections":[]},"searchText":"","sourceId":"xin"},
                  {"id":"x/2","name":"乙","category":"meat","categoryName":"荤菜","summary":"s","difficulty":1,"calories":10,
                   "estimatedMinutes":10,"coverStatus":"no_cover","cover":{"file":null,"fullFile":null},"tags":[],"tools":[],
                   "ingredients":[],"steps":{"flat":[],"sections":[]},"searchText":"","sourceId":"howtocook"}
                ]}
                """.trimIndent(),
                Charsets.UTF_8,
            )
            val repo = RecipeRepository(DirectoryAssetSource(tmp))
            val home = repo.preloadHome()
            assertFalse(home.complete)
            assertEquals(2, home.recipes.size)
            assertEquals("xin", home.recipes[0].sourceId)
            assertEquals("howtocook", home.recipes[1].sourceId)
            assertEquals("xin:x/1", home.recipes[0].uid)
            assertNotNull(repo.homeRecipeById("x/1"))
            assertEquals("x/2", repo.homeRecipesByUids(listOf("howtocook:x/2", "xin:不存在")).single().id)
        } finally {
            tmp.deleteRecursively()
        }
    }
}
