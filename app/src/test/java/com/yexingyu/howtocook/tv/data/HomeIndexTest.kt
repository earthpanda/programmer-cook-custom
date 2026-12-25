package com.yexingyu.howtocook.tv.data

import com.yexingyu.howtocook.tv.logic.RecipeFilters
import com.yexingyu.howtocook.tv.logic.RecipeFilter
import com.yexingyu.howtocook.tv.ui.HomeContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * vc30：校验随包首页快速索引 `assets/data/home-index.json` 与 `recipes.json` 完全一致。
 *
 * 冷启动首屏只解析 home-index.json（~235KB，只含首页字段），全量数据由后台 `preload()` 补齐。
 * 若以后修改 recipes.json 忘记重新运行 `python tools/gen_home_index.py`，本测试会失败并指出差异。
 */
class HomeIndexTest {

    private fun assetsRoot(): File = RecipeRepositoryTest.assetsRoot()

    private fun fullRepo(): RecipeRepository = RecipeRepository(DirectoryAssetSource(assetsRoot()))

    @Test
    fun homeIndexExistsAndCoversEveryRecipeInOrder() {
        val file = File(assetsRoot(), RecipeRepository.HOME_INDEX_PATH)
        assertTrue("缺少 ${RecipeRepository.HOME_INDEX_PATH}（运行 python tools/gen_home_index.py）", file.isFile)
        val index = HowToCookJson.decodeFromString(HomeIndexFile.serializer(), file.readText(Charsets.UTF_8))
        assertEquals(1, index.schemaVersion)
        assertEquals("howtocook", index.sourceId)

        val full = fullRepo().allRecipes()
        assertEquals(374, full.size)
        assertEquals(index.recipes.size, index.recipeCount)
        assertEquals("索引条数应与 recipes.json 一致", full.size, index.recipes.size)
        assertEquals("id 顺序应与 recipes.json 完全一致", full.map { it.id }, index.recipes.map { it.id })
    }

    @Test
    fun homeRecipesMatchFullRecipesOnEveryHomeField() {
        val repo = fullRepo()
        val full = repo.allRecipes()
        val home = repo.homeRecipes()
        assertEquals(374, home.size)
        for (i in full.indices) {
            val f = full[i]
            val h = home[i]
            assertEquals("id", f.id, h.id)
            assertEquals("uid", f.uid, h.uid)
            assertEquals("name", f.name, h.name)
            assertEquals("category", f.category, h.category)
            assertEquals("categoryName", f.categoryName, h.categoryName)
            assertEquals("summary", f.summary, h.summary)
            assertEquals("difficulty", f.difficulty, h.difficulty)
            assertEquals("calories", f.calories, h.calories)
            assertEquals("estimatedMinutes", f.estimatedMinutes, h.estimatedMinutes)
            assertEquals("coverStatus", f.coverStatus, h.coverStatus)
            assertEquals("cover.file", f.cover.file, h.cover.file)
            assertEquals("cover.fullFile", f.cover.fullFile, h.cover.fullFile)
            assertEquals("hasCover", f.hasCover, h.hasCover)
            assertEquals("tags", f.tags, h.tags)
            assertEquals("tools", f.tools, h.tools)
            assertEquals("placeholderGlyph", f.placeholderGlyph, h.placeholderGlyph)
            // 首页「空气炸锅」行筛选口径一致（轻量索引不解析 steps / ingredients，靠 searchText 标记承载判定结果）
            assertEquals("mentionsAirFryer(${f.name})", RecipeFilters.mentionsAirFryer(f), RecipeFilters.mentionsAirFryer(h))
            // 卡片 / Hero 文案与尺寸自适应口径一致
            assertEquals("dishMeta", HomeContent.dishMeta(f), HomeContent.dishMeta(h))
            assertEquals("heroFacts", HomeContent.heroFacts(f), HomeContent.heroFacts(h))
        }
    }

    @Test
    fun homeSceneRowsMatchFullCatalogSceneRows() {
        val home = fullRepo().homeRecipes()
        val full = fullRepo().allRecipes()
        assertEquals(5, HomeContent.scenes().size)
        for (scene in HomeContent.scenes()) {
            val homeHits = HomeContent.sceneRecipes(home, scene)
            val fullHits = HomeContent.sceneRecipes(full, scene)
            assertEquals("场景 ${scene.key} 命中数", fullHits.size, homeHits.size)
            assertEquals("场景 ${scene.key} 命中顺序", fullHits.map { it.id }, homeHits.map { it.id })
        }
        // 5 行各自至少能出满一行卡（每行最多 10 张）
        for (scene in HomeContent.scenes()) {
            assertTrue("场景 ${scene.key} 应有菜谱", HomeContent.sceneRecipes(home, scene).isNotEmpty())
        }
        // 数据事实：374 道菜谱中 10 道命中空气炸锅（与 RecipeFiltersTest 同源）
        assertEquals(10, RecipeFilters.apply(home, RecipeFilter.AIR_FRYER).size)
        assertEquals(10, RecipeFilters.apply(full, RecipeFilter.AIR_FRYER).size)
    }

    @Test
    fun preloadHomeIsLightweightAndFallsBackForExternalPacks() {
        // 内置包：有索引 → complete = false，轻量菜谱不含 steps / ingredients（全量仍由 preload() 提供）
        val repo = fullRepo()
        val home = repo.preloadHome()
        assertFalse("内置包应走轻量索引", home.complete)
        assertEquals(374, home.recipes.size)
        assertEquals(374, repo.homeRecipeCount)
        assertEquals(374, repo.recipeCount)
        assertEquals(10, home.palettes.byCategory.size)
        assertEquals(10, repo.homePalettes().byCategory.size)
        val light = repo.homeRecipes().first()
        assertTrue("轻量索引不含 steps", light.steps.flat.isEmpty())
        assertTrue("轻量索引不含 ingredients", light.ingredients.isEmpty())
        assertNotNull("轻量索引可按 id 查", repo.homeRecipeById(light.id))
        assertNull(repo.homeRecipeById("no/such/id"))
        assertEquals(
            listOf("拔丝土豆"),
            repo.homeRecipesByUids(listOf("howtocook:${light.id}", "howtocook:不存在")).map { it.name },
        )
        // 全量目录仍可正常加载且字段完整（与轻量实例互不影响）
        val full = repo.preload()
        assertTrue(full.recipesFile.recipes.first().steps.flat.isNotEmpty())
        assertTrue(repo.allRecipes().first().steps.flat.isNotEmpty())
        assertEquals(374, repo.recipeCount)

        // vc31：外部数据包（无 home-index.json）→ 轻量扫描 recipes.json 抽首页字段（complete = false），
        // 不再在首屏回退完整目录解析（主盒 menu-pack-cn v5 实测全量解析 ~1.5s → 首屏 >3s）
        val externalDir = File(System.getProperty("java.io.tmpdir") ?: ".", "howtocook-home-index-test-${System.nanoTime()}")
        val dataDir = File(externalDir, "data")
        dataDir.mkdirs()
        try {
            for (name in listOf("recipes.json", "search-index.json", "placeholder.json", "tips.json", "menu-pack.json")) {
                val src = File(assetsRoot(), "data/$name")
                if (src.isFile) src.copyTo(File(dataDir, name), overwrite = true)
            }
            val extRepo = RecipeRepository(DirectoryAssetSource(externalDir))
            val extHome = extRepo.preloadHome()
            assertFalse("无索引的外部包走轻量扫描（complete = false，全量首帧后后台补齐）", extHome.complete)
            assertEquals(374, extHome.recipes.size)
            val extLight = extRepo.homeRecipes().first()
            assertTrue("轻量扫描不含 steps", extLight.steps.flat.isEmpty())
            assertTrue("轻量扫描不含 ingredients", extLight.ingredients.isEmpty())
            // 扫描结果与全量目录逐字段一致（首页字段 + 空气炸锅命中）
            val extFull = extRepo.preload().recipesFile.recipes
            assertEquals(extFull.size, extHome.recipes.size)
            for (i in extFull.indices) {
                val f = extFull[i]
                val h = extHome.recipes[i]
                assertEquals("id", f.id, h.id)
                assertEquals("uid", f.uid, h.uid)
                assertEquals("name", f.name, h.name)
                assertEquals("category", f.category, h.category)
                assertEquals("categoryName", f.categoryName, h.categoryName)
                assertEquals("summary", f.summary, h.summary)
                assertEquals("difficulty", f.difficulty, h.difficulty)
                assertEquals("calories", f.calories, h.calories)
                assertEquals("estimatedMinutes", f.estimatedMinutes, h.estimatedMinutes)
                assertEquals("coverStatus", f.coverStatus, h.coverStatus)
                assertEquals("cover.file", f.cover.file, h.cover.file)
                assertEquals("cover.fullFile", f.cover.fullFile, h.cover.fullFile)
                assertEquals("tags", f.tags, h.tags)
                assertEquals("tools", f.tools, h.tools)
                assertEquals("mentionsAirFryer(${f.name})", RecipeFilters.mentionsAirFryer(f), RecipeFilters.mentionsAirFryer(h))
                assertEquals("dishMeta", HomeContent.dishMeta(f), HomeContent.dishMeta(h))
            }
        } finally {
            externalDir.deleteRecursively()
        }
    }
}
