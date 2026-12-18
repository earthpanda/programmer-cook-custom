package com.yexingyu.howtocook.tv.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 多源 + 菜单数据包（MenuPack）预留单测：
 * - Recipe / SearchEntry 的 sourceId 默认值、uid = sourceId:id 规则、多源合并去重；
 * - MenuPackRepository 返回内置包（builtin-v1 / packVersion 4 / howtocook）并能加载 374 条菜谱；
 * - 外部数据包（filesDir/packs/<packId>/）按 packVersion 覆盖内置包、同版本不覆盖；
 * - 封面等相对路径按数据包根解析。
 */
class MenuPackRepositoryTest {

    private fun assetsRoot(): File = RecipeRepositoryTest.assetsRoot()

    @Test
    fun sourceIdDefaultsAndUidRule() {
        // JSON 缺字段时模型默认值
        val bare = Recipe()
        assertEquals(SourceIds.DEFAULT, bare.sourceId)
        assertEquals("howtocook", bare.sourceId)
        assertEquals("", bare.sourceUrl)
        assertEquals("", bare.sourceAuthor)
        assertEquals("", bare.license)
        assertEquals("", bare.licenseName)
        assertEquals("", bare.licenseUrl)
        assertEquals("howtocook:", bare.uid)

        assertEquals("howtocook:vegetable_dish/拔丝土豆/拔丝土豆", Recipe(id = "vegetable_dish/拔丝土豆/拔丝土豆").uid)
        assertEquals("lab:dish/1", Recipe(id = "dish/1", sourceId = "lab").uid)
        assertEquals("lab:dish/1", SourceIds.uidOf("lab", "dish/1"))
        assertEquals("howtocook:dish/1", SourceIds.uidOf(null, "dish/1"))
        assertEquals("lab" to "dish/1", SourceIds.parseUid("lab:dish/1"))
        assertEquals("howtocook" to "plain", SourceIds.parseUid("plain"))

        // 默认源缺字段时补 HowToCook 元数据；非默认源不补
        assertEquals(SourceIds.DEFAULT_URL, bare.effectiveSourceUrl)
        assertEquals(SourceIds.DEFAULT_LICENSE, bare.effectiveLicense)
        assertEquals(SourceIds.DEFAULT_AUTHOR, bare.effectiveSourceAuthor)
        assertEquals("", Recipe(id = "x", sourceId = "lab").effectiveSourceUrl)

        // SearchEntry 同样有 sourceId 与 uid
        val entry = SearchEntry(id = "dish/1")
        assertEquals(SourceIds.DEFAULT, entry.sourceId)
        assertEquals("howtocook:dish/1", entry.uid)

        // 多源合并：同 id 不同来源互不冲突，同 uid 去重
        val a = Recipe(id = "dish/1", sourceId = "howtocook", name = "A")
        val b = Recipe(id = "dish/1", sourceId = "lab", name = "B")
        val merged = SourceMerge.merge(listOf(a), listOf(b, a))
        assertEquals(2, merged.size)
        assertEquals(listOf("howtocook:dish/1", "lab:dish/1"), merged.map { it.uid })
        assertEquals(listOf("howtocook", "lab"), SourceMerge.sourceIds(merged))
        assertEquals(listOf("lab"), SourceMerge.bySource(merged, "lab").map { it.sourceId })
        assertEquals(2, SourceMerge.bySource(merged, null).size)
    }

    @Test
    fun menuPackRepositoryReturnsBuiltinPackWith374Recipes() {
        val packs = MenuPackRepository(DirectoryAssetSource(assetsRoot()))
        val builtin = packs.builtinPack
        assertTrue(builtin.isBuiltin)
        assertEquals("builtin-v1", builtin.packId)
        // v0.3.0：内置包数据升级 packVersion 2 -> 3（W2 清洗）-> 4（封面成品图替换 41 道）
        assertEquals(4, builtin.packVersion)
        assertEquals("howtocook", builtin.primarySourceId)
        assertEquals(374, builtin.recipeCount)
        assertEquals("howtocook", builtin.primarySource.sourceId)
        assertEquals(374, builtin.primarySource.recipeCount)
        assertEquals(MenuPackFiles.DEFAULT_RECIPES, builtin.manifest.files.recipes)

        // 没有外部包目录时：可用包与生效包都只有内置包
        assertTrue(packs.externalPacks().isEmpty())
        assertEquals(listOf("builtin-v1"), packs.availablePacks().map { it.packId })
        assertEquals(listOf("builtin-v1"), packs.activePacks().map { it.packId })
        assertEquals("builtin-v1", packs.activePack().packId)

        // 打开仓库：374 条，全部 howtocook 源，uid = howtocook:<id>
        val repo = packs.openRepository()
        assertEquals(374, repo.recipeCount)
        assertTrue(repo.allRecipes().all { it.sourceId == "howtocook" })
        assertTrue(repo.allRecipes().all { it.uid == "howtocook:${it.id}" })
        assertEquals(374, repo.allRecipes().map { it.uid }.distinct().size)
        assertEquals(listOf("howtocook"), repo.sourceIds())
        val potato = repo.allRecipes().first { it.name == "拔丝土豆" }
        assertEquals(potato, repo.recipeByUid(potato.uid))
        assertEquals(listOf(potato), repo.recipesByUids(listOf(potato.uid, "howtocook:不存在")))
        assertNull(repo.recipeByUid("howtocook:不存在"))

        // 资源路径按数据包根解析：cover.file（相对路径）→ URI
        val withCover = repo.allRecipes().first { it.hasCover }
        val rel = withCover.fullCoverAssetPath!!
        val uri = repo.coverUri(withCover, full = true)
        assertNotNull(uri)
        assertTrue(uri!!.startsWith("file://"))
        assertTrue(uri.endsWith(rel))
        assertEquals(uri, repo.packFileUri(rel))
        // 全量封面（0.2.3）：374 条都有真实封面，coverUri 一律返回 file:// 资产 URI
        assertTrue(repo.allRecipes().all { it.hasCover })
        val lastRecipe = repo.allRecipes().last()
        assertNotNull(repo.coverUri(lastRecipe, full = true))
        assertTrue(repo.coverUri(lastRecipe, full = true)!!.endsWith(lastRecipe.fullCoverAssetPath!!))
    }

    @Test
    fun externalPackOverridesBuiltinOnlyWhenVersionIsHigher() {
        val tmp = File(System.getProperty("java.io.tmpdir") ?: ".", "howtocook-packs-test-${System.nanoTime()}")
        val packDir = File(tmp, "builtin-v1")
        val dataDir = File(packDir, "data")
        assertTrue(dataDir.mkdirs())
        val manifestFile = File(dataDir, "menu-pack.json")
        try {
            manifestFile.writeText(
                """{"schemaVersion":1,"packId":"builtin-v1","packVersion":5,"sourceId":"howtocook",""" +
                    """"name":"外部热更新包","generatedAt":"2026-12-20T00:00:00+08:00","minAppVersion":1,""" +
                    """"recipeCount":0,"sha256":"abc123","sources":[{"sourceId":"howtocook","recipeCount":0}]}""",
                Charsets.UTF_8,
            )
            val packs = MenuPackRepository(DirectoryAssetSource(assetsRoot()), tmp)
            val external = packs.externalPacks()
            assertEquals(1, external.size)
            assertEquals(PackLocation.EXTERNAL_DIR, external[0].location)
            assertEquals(5, external[0].packVersion)
            assertEquals("abc123", external[0].manifest.sha256)
            assertEquals(1, external[0].manifest.minAppVersion)

            // 外部包版本更高 → 覆盖内置包成为活动包
            val active = packs.activePack()
            assertEquals(PackLocation.EXTERNAL_DIR, active.location)
            assertEquals(5, active.packVersion)
            assertEquals(packDir.absolutePath, active.rootDir!!.absolutePath)

            // 外部包资源路径按包根解析
            val source = packs.sourceFor(active)
            assertTrue(source.exists(MenuPackFiles.DEFAULT_MANIFEST))
            assertTrue(source.uri("covers/demo.webp")!!.endsWith("/builtin-v1/covers/demo.webp"))

            // 指定活动包 id：命中生效包；不存在的 id 回退到内置包所属 packId 的生效包
            val requested = MenuPackRepository(DirectoryAssetSource(assetsRoot()), tmp) { "builtin-v1" }
            assertEquals(PackLocation.EXTERNAL_DIR, requested.activePack().location)
            val unknown = MenuPackRepository(DirectoryAssetSource(assetsRoot()), tmp) { "no-such-pack" }
            assertEquals(PackLocation.EXTERNAL_DIR, unknown.activePack().location)

            // 版本不高于内置（内置=4，外部同为 4）时不覆盖：仍用内置包
            manifestFile.writeText(
                """{"schemaVersion":1,"packId":"builtin-v1","packVersion":4,"sources":[{"sourceId":"howtocook"}]}""",
                Charsets.UTF_8,
            )
            val tie = MenuPackRepository(DirectoryAssetSource(assetsRoot()), tmp)
            assertEquals(1, tie.externalPacks().size)
            assertEquals(PackLocation.BUILTIN_ASSETS, tie.activePack().location)
            assertEquals("builtin-v1", tie.activePack().packId)
        } finally {
            tmp.deleteRecursively()
        }
    }

    @Test
    fun packDefaultSourceIdIsAppliedToRecipesWithoutOne() {
        // 模拟一个「非 howtocook 来源、但 recipes.json 没写 sourceId」的数据包
        val repo = RecipeRepository(
            source = DirectoryAssetSource(assetsRoot()),
            defaultSourceId = "lab",
        )
        assertEquals(374, repo.recipeCount)
        assertTrue(repo.allRecipes().all { it.sourceId == "lab" })
        assertEquals("lab:${repo.allRecipes().first().id}", repo.allRecipes().first().uid)
        assertTrue(repo.catalog().recipesFile.recipes.all { it.sourceId == "lab" })
        assertTrue(repo.catalog().searchIndex.entries.all { it.sourceId == "lab" })
        assertEquals(374, repo.recipesBySource("lab").size)
        assertTrue(repo.recipesBySource("howtocook").isEmpty())
        // 搜索仍按 id 命中（单包内 id 唯一）
        assertEquals("拔丝土豆", repo.search("bstd").first().entry.name)
    }
}
