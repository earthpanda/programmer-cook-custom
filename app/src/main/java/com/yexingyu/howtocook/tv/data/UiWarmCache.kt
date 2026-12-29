package com.yexingyu.howtocook.tv.data

import java.util.concurrent.CountDownLatch

/**
 * CATALOG-UX P0：页面热缓存骨架（纯 Kotlin / JVM，无 Android 依赖）。
 *
 * 目的：首页 / 分类 / 收藏 / 最近 / 搜索现在各页都会走 `MenuPackRepository.openRepository()` 新建一个
 * [RecipeRepository] 再解析 3MB `recipes.json`；本缓存让同一「活动数据包身份」只解析一次，各页共享同一个
 * 已解析仓库（仓库内部 lazy 缓存已经解析好的目录 / 索引 / 分类计数，只读、线程安全）。
 *
 * 契约：
 * - **缓存键** = [PackCacheKey]（`packId` + `packVersion` + 内置/外部标记 + 外部包根目录绝对路径）。
 *   外部包切换（版本号变）、回滚（换回内置 / 旧包根目录）都会落到不同键；另外提供
 *   [invalidateAll] / [invalidatePack] / [invalidateKey] 显式失效（数据包安装 / 删除 / 回滚时调用）。
 * - **用户态不进本缓存**：收藏 / 最近 / 今晚菜单 / 焦点记忆始终从 [UserStore] 读（它自己内存缓存 + 落盘），
 *   数据包切换或 [invalidateAll] 都不清用户态；[UserStore.clearFavorites] / `clearRecents` 等与缓存互不影响。
 * - **线程安全**：内部锁只保护元数据；[repositoryOrLoad] 的 loader 在锁外执行，并且同键 single-flight
 *   （两个页面同时冷进同一个包时只解析一次，后来者等结果）。
 * - **容量**：按条数（[maxEntries]，LRU 淘汰最久未用的）与总权重（[maxRecipes]，权重 = 仓库菜谱数）双上限；
 *   不做任何 View / Context 引用（不持有 Activity），不会拦内存泄漏。
 * - **统计**：[stats] 暴露 hits / misses / loads / evictions / invalidations，便于后续 profiling 与单测断言。
 */
data class PackCacheKey(
    val packId: String,
    val packVersion: Int,
    val isBuiltin: Boolean,
    val rootDirPath: String? = null,
) {
    /** 归一后的字符串键（含 packId / 版本 / 内置或外部包根路径）。 */
    val key: String
        get() {
            val id = packId.trim().ifEmpty { "?" }
            return if (isBuiltin) {
                "$id@v$packVersion/builtin"
            } else {
                "$id@v$packVersion/external:${rootDirPath?.replace('\\', '/')?.trimEnd('/') ?: ""}"
            }
        }

    companion object {
        /** 由活动包生成缓存键（内置包忽略 rootDir；外部包带上根目录绝对路径，避免同版本不同目录相撞）。 */
        fun of(pack: MenuPack, rootDirPath: String? = pack.rootDir?.absolutePath): PackCacheKey =
            PackCacheKey(
                packId = pack.packId,
                packVersion = pack.packVersion,
                isBuiltin = pack.isBuiltin,
                rootDirPath = if (pack.isBuiltin) null else rootDirPath,
            )
    }
}

class UiWarmCache(
    private val maxEntries: Int = DEFAULT_MAX_ENTRIES,
    private val maxRecipes: Int = DEFAULT_MAX_RECIPES,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    private class Entry(
        val key: PackCacheKey,
        val repository: RecipeRepository,
        val weight: Int,
        val storedAt: Long,
        var lastUsedAt: Long,
    )

    /** 最近一次统计（[stats] 快照）。 */
    data class Stats(
        val hits: Int,
        val misses: Int,
        val loads: Int,
        val evictions: Int,
        val invalidations: Int,
        val entries: Int,
    )

    private val lock = Any()
    private val entries = LinkedHashMap<String, Entry>()
    private val inflight = HashMap<String, CountDownLatch>()
    private var hits = 0
    private var misses = 0
    private var loads = 0
    private var evictions = 0
    private var invalidations = 0

    /**
     * 只读缓存命中：命中返回同一个 [RecipeRepository]，并把该条标记为最近使用；未命中返回 null。
     * 不调用 loader（不会在调用线程解析数据）。
     */
    fun getRepository(key: PackCacheKey): RecipeRepository? = synchronized(lock) {
        val entry = entries[key.key]
        if (entry == null) {
            misses++
            null
        } else {
            entry.lastUsedAt = clock()
            hits++
            entry.repository
        }
    }

    /** 直接放入（覆盖同键旧值；超容量按 LRU / 权重淘汰）。权重在锁外预算。 */
    fun putRepository(key: PackCacheKey, repository: RecipeRepository) {
        val weight = weightOf(repository)
        synchronized(lock) { putLocked(key, repository, weight) }
    }

    /**
     * 取缓存；未命中时执行 [loader] 装载并放入缓存。
     *
     * 同键 single-flight：并发调用只有一个线程执行 loader，其余线程等它结束再读缓存；
     * loader 抛异常时不放缓存、其它等待者会被唤醒（其中一个会重试 loader）。
     * loader 在锁外执行（不会阻塞 `getRepository` / `invalidate*`）。
     */
    fun repositoryOrLoad(key: PackCacheKey, loader: () -> RecipeRepository): RecipeRepository {
        val id = key.key
        while (true) {
            var owned: CountDownLatch? = null
            var waitingOn: CountDownLatch? = null
            synchronized(lock) {
                val hit = entries[id]
                if (hit != null) {
                    hit.lastUsedAt = clock()
                    hits++
                    return hit.repository
                }
                val running = inflight[id]
                if (running == null) {
                    val latch = CountDownLatch(1)
                    inflight[id] = latch
                    owned = latch
                } else {
                    waitingOn = running
                }
            }
            val mine = owned
            if (mine != null) {
                try {
                    val repository = loader()
                    val weight = weightOf(repository)
                    synchronized(lock) {
                        loads++
                        misses++
                        putLocked(key, repository, weight)
                    }
                    return repository
                } finally {
                    synchronized(lock) { inflight.remove(id) }
                    mine.countDown()
                }
            }
            waitingOn?.await()
        }
    }

    /** 清空全部缓存条目（数据包切换 / 回滚 / 安装完成后的兜底失效）。 */
    fun invalidateAll() {
        synchronized(lock) {
            invalidations += entries.size
            entries.clear()
        }
    }

    /** 按 packId 失效（同一 packId 的所有版本 / 内置与外部一起清；返回清掉的条数）。 */
    fun invalidatePack(packId: String): Int {
        val id = packId.trim()
        if (id.isEmpty()) return 0
        synchronized(lock) {
            val victims = entries.values.filter { it.key.packId.trim() == id }.map { it.key.key }
            victims.forEach { entries.remove(it) }
            invalidations += victims.size
            return victims.size
        }
    }

    /** 按完整键失效（返回是否存在并清掉）。 */
    fun invalidateKey(key: PackCacheKey): Boolean = synchronized(lock) {
        val removed = entries.remove(key.key) != null
        if (removed) invalidations++
        removed
    }

    /**
     * 按 packId 失效「除 [keep] 以外」的其它版本（vc60：新版本数据包生效后清掉同 packId 的旧版本条目，
     * 避免旧版本内容残留；[keep] 本身保留）。返回清掉的条数。
     */
    fun invalidatePackExcept(packId: String, keep: PackCacheKey): Int {
        val id = packId.trim()
        if (id.isEmpty()) return 0
        val keepId = keep.key
        return synchronized(lock) {
            val victims = entries.values
                .filter { it.key.packId.trim() == id && it.key.key != keepId }
                .map { it.key.key }
            victims.forEach { entries.remove(it) }
            invalidations += victims.size
            victims.size
        }
    }

    /**
     * 失效全部「外部包」条目、保留内置包条目（vc60：回滚到内置包后外部包目录已被删除，
     * 缓存里的外部包仓库随之作废）。返回清掉的条数。
     */
    fun invalidateNonBuiltin(): Int = synchronized(lock) {
        val victims = entries.values.filter { !it.key.isBuiltin }.map { it.key.key }
        victims.forEach { entries.remove(it) }
        invalidations += victims.size
        victims.size
    }

    /** 当前缓存里的键（最近使用顺序，最旧在前）。 */
    fun keys(): List<String> = synchronized(lock) {
        entries.values.sortedBy { it.lastUsedAt }.map { it.key.key }
    }

    fun size(): Int = synchronized(lock) { entries.size }

    fun stats(): Stats = synchronized(lock) {
        Stats(
            hits = hits,
            misses = misses,
            loads = loads,
            evictions = evictions,
            invalidations = invalidations,
            entries = entries.size,
        )
    }

    fun resetStats() {
        synchronized(lock) {
            hits = 0
            misses = 0
            loads = 0
            evictions = 0
            invalidations = 0
        }
    }

    // ---------------------------------------------------------------- 内部（持锁调用）

    private fun putLocked(key: PackCacheKey, repository: RecipeRepository, weight: Int) {
        val now = clock()
        entries.remove(key.key)
        val entry = Entry(
            key = key,
            repository = repository,
            weight = weight,
            storedAt = now,
            lastUsedAt = now,
        )
        entries[key.key] = entry
        evictLocked(keepKey = key.key)
    }

    /** 超条数（[maxEntries] ≥ 1）或超权重（[maxRecipes]）时，淘汰最久未用的其它条目（刚放入的不淘汰）。 */
    private fun evictLocked(keepKey: String) {
        while (entries.size > maxEntries.coerceAtLeast(1) ||
            (totalWeightLocked() > maxRecipes && entries.size > 1)
        ) {
            val victim = entries.values
                .filter { it.key.key != keepKey }
                .minByOrNull { it.lastUsedAt }
                ?.key?.key ?: break
            entries.remove(victim)
            evictions++
        }
    }

    private fun totalWeightLocked(): Int = entries.values.sumOf { it.weight }

    /** 权重 = 仓库菜谱数（≤0 视作 1）。 */
    private fun weightOf(repository: RecipeRepository): Int =
        runCatching { repository.recipeCount }.getOrDefault(0).coerceAtLeast(1)

    companion object {
        /** 默认最多缓存 2 个数据包（当前活动包 + 回滚瞬间的上一包）。 */
        const val DEFAULT_MAX_ENTRIES = 2

        /** 默认权重上限：6000 条菜谱（当前内置包 374 条 × 16）。 */
        const val DEFAULT_MAX_RECIPES = 6000
    }
}
