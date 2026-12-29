package com.yexingyu.howtocook.tv.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * CATALOG-UX P2（vc60）：Application 层活动仓库缓存接线（[ActivePackCache]）单测。
 * 覆盖：命中复用同一实例 / 预热完成标记 / 切包清旧版本 / 回滚保留内置清外部 / 坏包清除 / data/ 与用户态隔离。
 */
class ActivePackCacheTest {

    private fun repo(): RecipeRepository = RecipeRepository(DirectoryAssetSource(RecipeRepositoryTest.assetsRoot()))

    private fun builtinPack(version: Int = 4): MenuPack =
        MenuPack(MenuPackManifest(packId = "builtin-v1", packVersion = version), PackLocation.BUILTIN_ASSETS)

    private fun externalPack(version: Int, dir: String = "/data/user/0/com.yexingyu.howtocook.tv/files/packs/menu-pack-cn-v$version"): MenuPack =
        MenuPack(
            MenuPackManifest(packId = "menu-pack-cn", packVersion = version),
            PackLocation.EXTERNAL_DIR,
            File(dir),
        )

    @Test
    fun missReturnsNullAndRememberThenHitsSameInstance() {
        val packCache = ActivePackCache(UiWarmCache(maxEntries = 6))
        val pack = builtinPack()
        assertNull(packCache.cached(pack))
        val r = repo()
        packCache.remember(pack, r)
        assertSame(r, packCache.cached(pack))
        assertEquals(1, packCache.size())
    }

    @Test
    fun isCatalogLoadedFlipsOnlyAfterPreload() {
        val packCache = ActivePackCache(UiWarmCache(maxEntries = 6))
        val pack = builtinPack()
        val r = repo()
        packCache.remember(pack, r)
        val cached = packCache.cached(pack)!!
        assertFalse("刚打开的仓库还没解析全量目录", cached.isCatalogLoaded)
        cached.preload()
        assertTrue("preload 之后 isCatalogLoaded = true（页面走同步快路径）", cached.isCatalogLoaded)
        // 再次命中仍是同一个（已解析）实例 → 热切换无需重新解析
        assertSame(cached, packCache.cached(pack))
        assertTrue(packCache.cached(pack)!!.isCatalogLoaded)
    }

    @Test
    fun switchingToNewExternalVersionDropsOldVersionButKeepsNewAndBuiltin() {
        val packCache = ActivePackCache(UiWarmCache(maxEntries = 6))
        val builtin = builtinPack()
        val v5 = externalPack(5)
        val v6 = externalPack(6)
        packCache.remember(builtin, repo())
        packCache.remember(v5, repo())
        packCache.remember(v6, repo())

        // 新版本 v6 生效 → 清掉同 packId 的旧版本 v5（v6 与内置包保留）
        assertEquals(1, packCache.onPackActivated(v6))
        assertNull(packCache.cached(v5))
        assertNotNull(packCache.cached(v6))
        assertNotNull(packCache.cached(builtin))
    }

    @Test
    fun rollbackToBuiltinDropsExternalEntriesAndKeepsBuiltin() {
        val packCache = ActivePackCache(UiWarmCache(maxEntries = 6))
        val builtin = builtinPack()
        val v5 = externalPack(5)
        val builtinRepo = repo()
        packCache.remember(builtin, builtinRepo)
        packCache.remember(v5, repo())

        // 回滚到内置包：外部包目录已被删 → 外部条目作废，内置条目（已解析的）保留 → 回滚可秒开
        assertEquals(1, packCache.onPackActivated(builtin))
        assertNull(packCache.cached(v5))
        assertSame(builtinRepo, packCache.cached(builtin))
    }

    @Test
    fun brokenPackInvalidatesWholePackIdAndKeepsBuiltin() {
        val packCache = ActivePackCache(UiWarmCache(maxEntries = 6))
        val builtin = builtinPack()
        val v5 = externalPack(5)
        val v6 = externalPack(6)
        packCache.remember(builtin, repo())
        packCache.remember(v5, repo())
        packCache.remember(v6, repo())

        assertEquals(2, packCache.onPackBroken("menu-pack-cn"))
        assertNull(packCache.cached(v5))
        assertNull(packCache.cached(v6))
        assertNotNull(packCache.cached(builtin))
    }

    @Test
    fun invalidateAllClearsEverythingAndStatsCount() {
        val packCache = ActivePackCache(UiWarmCache(maxEntries = 6))
        packCache.remember(builtinPack(), repo())
        packCache.remember(externalPack(5), repo())
        assertEquals(2, packCache.size())
        packCache.invalidateAll()
        assertEquals(0, packCache.size())
        assertNull(packCache.cached(builtinPack()))
        val stats = packCache.stats()
        assertTrue(stats.entries == 0)
        assertTrue(stats.invalidations >= 2)
    }
}
