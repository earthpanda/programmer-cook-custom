package com.yexingyu.howtocook.tv.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * CATALOG-UX P0：UiWarmCache 热缓存骨架单测（命中 / 失效 / 切包 / 回滚 / 淘汰 / 并发 single-flight / 用户态隔离）。
 * 纯 JVM：仓库直接读 `app/src/main/assets`（与 [RecipeRepositoryTest] 同一份数据）。
 */
class UiWarmCacheTest {

    private fun newRepo(): RecipeRepository = RecipeRepository(DirectoryAssetSource(RecipeRepositoryTest.assetsRoot()))

    private fun builtinKey(version: Int = 4): PackCacheKey =
        PackCacheKey.of(MenuPack(MenuPackManifest(packId = "builtin-v1", packVersion = version), PackLocation.BUILTIN_ASSETS))

    private fun externalKey(version: Int, dir: String = "/data/user/0/com.yexingyu.howtocook.tv/files/packs/menu-pack-cn-v$version"): PackCacheKey =
        PackCacheKey(packId = "menu-pack-cn", packVersion = version, isBuiltin = false, rootDirPath = dir)

    private fun varyingClock(): () -> Long {
        var now = 1_000L
        return { now += 10; now }
    }

    @Test
    fun packCacheKeyDistinguishesPackIdentity() {
        val builtin = builtinKey(4)
        val ext5 = externalKey(5)
        val ext6 = externalKey(6)
        val ext5OtherDir = externalKey(5, "/data/user/0/com.yexingyu.howtocook.tv/files/packs/other-v5")
        assertEquals("builtin-v1@v4/builtin", builtin.key)
        assertEquals("menu-pack-cn@v5/external:/data/user/0/com.yexingyu.howtocook.tv/files/packs/menu-pack-cn-v5", ext5.key)
        assertNotEquals(ext5.key, ext6.key)
        assertNotEquals(ext5.key, ext5OtherDir.key)
        assertNotEquals(ext5.key, builtin.key)

        // MenuPack → key：内置包忽略 rootDir；外部包带绝对路径
        val builtinPack = MenuPack(MenuPackManifest(packId = "builtin-v1", packVersion = 4), PackLocation.BUILTIN_ASSETS)
        assertEquals(builtin.key, PackCacheKey.of(builtinPack).key)
        assertNull(PackCacheKey.of(builtinPack).rootDirPath)
    }

    @Test
    fun putThenGetReturnsSameInstanceAndCountsHit() {
        val cache = UiWarmCache(clock = varyingClock())
        val repo = newRepo()
        val key = builtinKey()
        cache.putRepository(key, repo)
        assertEquals(1, cache.size())
        assertEquals(listOf(key.key), cache.keys())

        val first = cache.getRepository(key)
        val second = cache.getRepository(key)
        assertSame(repo, first)
        assertSame(repo, second)
        val stats = cache.stats()
        assertEquals(2, stats.hits)
        assertEquals(0, stats.misses)
        assertEquals(1, stats.entries)
    }

    @Test
    fun missReturnsNullAndCountsMiss() {
        val cache = UiWarmCache()
        assertNull(cache.getRepository(builtinKey()))
        assertEquals(0, cache.size())
        assertEquals(1, cache.stats().misses)
        assertEquals(0, cache.stats().hits)
    }

    @Test
    fun repositoryOrLoadLoadsOnceThenServesFromCache() {
        val cache = UiWarmCache(clock = varyingClock())
        val key = externalKey(5)
        val loads = AtomicInteger(0)
        val repo = newRepo()
        val loader: () -> RecipeRepository = { loads.incrementAndGet(); repo }

        val a = cache.repositoryOrLoad(key, loader)
        val b = cache.repositoryOrLoad(key, loader)
        assertSame(repo, a)
        assertSame(repo, b)
        assertEquals("loader 只应执行一次（热缓存命中）", 1, loads.get())
        val stats = cache.stats()
        assertEquals(1, stats.loads)
        assertEquals(1, stats.misses)
        assertEquals(1, stats.hits)
    }

    @Test
    fun singleFlightLoadsOnceUnderConcurrency() {
        val cache = UiWarmCache(clock = varyingClock())
        val key = externalKey(5)
        val invocations = AtomicInteger(0)
        val gate = CountDownLatch(1)
        val results = arrayOfNulls<RecipeRepository>(4)
        val repo = newRepo()

        val threads = (0 until 4).map { i ->
            Thread {
                results[i] = cache.repositoryOrLoad(key) {
                    invocations.incrementAndGet()
                    gate.await(3, TimeUnit.SECONDS)
                    repo
                }
            }.apply { start() }
        }
        // 让 4 个线程都进到 repositoryOrLoad（leader 在 gate 上等）
        Thread.sleep(300)
        assertEquals("并发同键只允许一个 loader 在跑", 1, invocations.get())
        gate.countDown()
        threads.forEach { it.join(5000) }

        for (r in results) assertSame(repo, r)
        assertEquals(1, invocations.get())
        assertEquals(1, cache.size())
        assertEquals(1, cache.stats().loads)
    }

    @Test
    fun invalidateKeyRemovesOnlyThatEntry() {
        val cache = UiWarmCache(maxEntries = 4, clock = varyingClock())
        val builtin = builtinKey()
        val ext5 = externalKey(5)
        cache.putRepository(builtin, newRepo())
        cache.putRepository(ext5, newRepo())

        assertTrue(cache.invalidateKey(ext5))
        assertFalse("重复失效返回 false", cache.invalidateKey(ext5))
        assertNull(cache.getRepository(ext5))
        assertNotNull(cache.getRepository(builtin))
        assertEquals(1, cache.stats().invalidations)
    }

    @Test
    fun invalidatePackClearsAllVersionsOfThatPackOnly() {
        val cache = UiWarmCache(maxEntries = 6, clock = varyingClock())
        val builtin = builtinKey()
        val ext5 = externalKey(5)
        val ext6 = externalKey(6)
        cache.putRepository(builtin, newRepo())
        cache.putRepository(ext5, newRepo())
        cache.putRepository(ext6, newRepo())

        val removed = cache.invalidatePack("menu-pack-cn")
        assertEquals(2, removed)
        assertEquals(1, cache.size())
        assertEquals(listOf(builtin.key), cache.keys())
        assertNull(cache.getRepository(ext5))
        assertNull(cache.getRepository(ext6))
        assertNotNull(cache.getRepository(builtin))
        assertEquals("未知 packId 不报错", 0, cache.invalidatePack("nope"))
    }

    @Test
    fun invalidateAllClearsEverythingAndNextLoadRebuilds() {
        val cache = UiWarmCache(clock = varyingClock())
        val key = externalKey(5)
        val loads = AtomicInteger(0)
        val first = cache.repositoryOrLoad(key) { loads.incrementAndGet(); newRepo() }
        cache.invalidateAll()
        assertEquals(0, cache.size())
        assertNull(cache.getRepository(key))
        val reloads = AtomicInteger(0)
        val second = cache.repositoryOrLoad(key) { reloads.incrementAndGet(); newRepo() }
        assertEquals(1, reloads.get())
        assertNotEquals("失效后重建的是新仓库实例", System.identityHashCode(first), System.identityHashCode(second))
        assertEquals(1, cache.stats().invalidations)
    }

    @Test
    fun packSwitchAndRollbackUseDifferentKeys() {
        val cache = UiWarmCache(clock = varyingClock())
        val builtin = builtinKey(4)
        val ext5 = externalKey(5)
        val ext6 = externalKey(6)

        // 初始：内置包 v4
        val r4 = newRepo()
        cache.putRepository(builtin, r4)
        assertSame(r4, cache.getRepository(builtin))

        // 更新到外部包 v6：v6 是另一个键 → 未命中，需重新加载；v4 仍在缓存（回滚可复用）
        assertNull(cache.getRepository(ext6))
        val r6 = newRepo()
        cache.putRepository(ext6, r6)
        assertSame(r6, cache.getRepository(ext6))
        assertSame(r4, cache.getRepository(builtin))

        // 回滚：失效外部包后回到内置 v4 → 内置条目仍在，立即可用；外部 v6 已清
        assertEquals(1, cache.invalidatePack("menu-pack-cn"))
        assertNull(cache.getRepository(ext6))
        assertSame("回滚到内置包直接命中旧缓存", r4, cache.getRepository(builtin))

        // 外部包 v5 再出现时也是独立键
        val r5 = newRepo()
        cache.putRepository(ext5, r5)
        assertSame(r5, cache.getRepository(ext5))
    }

    @Test
    fun lruEvictsLeastRecentlyUsedWhenOverMaxEntries() {
        val cache = UiWarmCache(maxEntries = 1, clock = varyingClock())
        val a = builtinKey(4)
        val b = externalKey(5)
        cache.putRepository(a, newRepo())
        cache.putRepository(b, newRepo())

        assertEquals(1, cache.size())
        assertEquals(listOf(b.key), cache.keys())
        assertNull("超出条数上限，最旧条目被淘汰", cache.getRepository(a))
        assertNotNull(cache.getRepository(b))
        assertEquals(1, cache.stats().evictions)
    }

    @Test
    fun weightCapEvictsOlderEntries() {
        // 仓库权重 = 菜谱数（内置 374）→ 上限 500 时两个包放不下，只留最新
        val cache = UiWarmCache(maxEntries = 5, maxRecipes = 500, clock = varyingClock())
        val a = builtinKey(4)
        val b = externalKey(5)
        cache.putRepository(a, newRepo())
        cache.putRepository(b, newRepo())
        assertEquals(1, cache.size())
        assertEquals(listOf(b.key), cache.keys())
        assertEquals(1, cache.stats().evictions)

        // 放得下的上限（374*2=748 <= 1000）时都保留
        val roomy = UiWarmCache(maxEntries = 5, maxRecipes = 1000, clock = varyingClock())
        roomy.putRepository(a, newRepo())
        roomy.putRepository(b, newRepo())
        assertEquals(2, roomy.size())
        assertEquals(0, roomy.stats().evictions)
    }

    @Test
    fun userStateIsNotCachedOrInvalidatedByWarmCache() {
        val backend = MemoryStorageBackend()
        var now = 1L
        val store = UserStore(backend) { now++ }
        store.toggleFavorite("howtocook:a")
        store.markViewed("howtocook:a")
        store.saveFocusMemory(FocusScreens.RECOMMEND, FocusMemory(recipeUid = "howtocook:a", focusTag = "hero:detail"))

        val cache = UiWarmCache(clock = varyingClock())
        cache.putRepository(externalKey(5), newRepo())
        cache.invalidateAll()
        cache.invalidatePack("menu-pack-cn")

        assertEquals("清缓存不动收藏", listOf("howtocook:a"), store.favoriteUids())
        assertEquals("清缓存不动最近观看", 1, store.recentCount())
        assertEquals("清缓存不动焦点记忆", "howtocook:a", store.focusMemory(FocusScreens.RECOMMEND)?.recipeUid)

        // 反过来：清用户态不动热缓存
        store.clearFavorites()
        store.clearRecents()
        store.clearAllFocusMemory()
        cache.putRepository(externalKey(5), newRepo())
        assertNotNull(cache.getRepository(externalKey(5)))
    }

    @Test
    fun resetStatsKeepsEntries() {
        val cache = UiWarmCache(clock = varyingClock())
        val key = builtinKey()
        cache.putRepository(key, newRepo())
        cache.getRepository(key)
        cache.resetStats()
        val stats = cache.stats()
        assertEquals(0, stats.hits)
        assertEquals(0, stats.misses)
        assertEquals(0, stats.loads)
        assertEquals(1, stats.entries)
    }

    @Test
    fun invalidatePackExceptKeepsGivenKeyAndDropsOtherVersions() {
        val cache = UiWarmCache(maxEntries = 6, clock = varyingClock())
        val builtin = builtinKey()
        val v5 = externalKey(5)
        val v6 = externalKey(6)
        cache.putRepository(builtin, newRepo())
        cache.putRepository(v5, newRepo())
        cache.putRepository(v6, newRepo())

        val removed = cache.invalidatePackExcept("menu-pack-cn", v6)
        assertEquals("只清掉同 packId 的旧版本 v5", 1, removed)
        assertNull(cache.getRepository(v5))
        assertNotNull("新版本 v6 保留", cache.getRepository(v6))
        assertNotNull("内置包不受影响", cache.getRepository(builtin))
        assertEquals("重复调用清不到东西", 0, cache.invalidatePackExcept("menu-pack-cn", v6))
        assertEquals("空 packId 不动作", 0, cache.invalidatePackExcept("  ", v6))
    }

    @Test
    fun invalidateNonBuiltinKeepsBuiltinOnly() {
        val cache = UiWarmCache(maxEntries = 6, clock = varyingClock())
        val builtin = builtinKey()
        val v5 = externalKey(5)
        val v6 = externalKey(6)
        cache.putRepository(builtin, newRepo())
        cache.putRepository(v5, newRepo())
        cache.putRepository(v6, newRepo())

        val removed = cache.invalidateNonBuiltin()
        assertEquals(2, removed)
        assertEquals(listOf(builtin.key), cache.keys())
        assertNull(cache.getRepository(v5))
        assertNull(cache.getRepository(v6))
        assertNotNull(cache.getRepository(builtin))
    }
}