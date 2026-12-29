package com.yexingyu.howtocook.tv.data

/**
 * CATALOG-UX P2（vc60）：Application 层「活动数据包仓库」热缓存接线（纯 Kotlin，可 JVM 单测）。
 *
 * 把 [UiWarmCache] 的键/失效语义包一层，给 `HowToCookApplication` 用：
 * - **键** = [PackCacheKey.of]（`packId` + `packVersion` + 内置/外部 root）：数据包升级、切换、回滚都落到不同键；
 * - **命中** → 直接复用缓存里已解析的 [RecipeRepository]（不再 parse 3MB `recipes.json` / search-index / tips）；
 * - **未命中** → 记住本次打开的仓库（LRU 上限 2：当前包 + 回滚前的包）；
 * - **失效策略**（对应 contracts.md §2.3 矩阵）：
 *   - 切到新的外部包版本 → [invalidatePackExcept] 清掉同 packId 的旧版本；
 *   - 回滚到内置包（外部包目录已删）→ [invalidateNonBuiltin] 清掉外部包条目，保留内置包；
 *   - 外部包不可用 / 解析失败回退 → [invalidatePack] 清掉坏包；
 *   - 需要全清（保险）→ [invalidateAll]；
 *   - 收藏 / 最近 / 今晚菜单 / 焦点记忆是用户态（走 [UserStore]），**不进**本缓存、不触发失效。
 */
class ActivePackCache(
    private val cache: UiWarmCache = UiWarmCache(),
) {
    /** 取缓存里该包的已解析仓库（命中返回同一实例；未命中 null，不触发解析）。 */
    fun cached(pack: MenuPack): RecipeRepository? = cache.getRepository(PackCacheKey.of(pack))

    /** 把该包的仓库放进缓存（同键覆盖）。 */
    fun remember(pack: MenuPack, repository: RecipeRepository) {
        cache.putRepository(PackCacheKey.of(pack), repository)
    }

    /** 新版本数据包生效：清掉同 packId 的其它版本条目（保留当前生效的这个）。 */
    fun onPackActivated(pack: MenuPack): Int {
        val key = PackCacheKey.of(pack)
        return if (pack.isBuiltin) {
            // 回到内置包：外部包目录已删（回滚）或不再生效 → 外部包条目作废
            cache.invalidateNonBuiltin()
        } else {
            cache.invalidatePackExcept(pack.packId, key)
        }
    }

    /** 外部包不可用（校验失败 / 解析失败 / 装入失败）：清掉该 packId 的全部条目。 */
    fun onPackBroken(packId: String): Int = cache.invalidatePack(packId)

    fun invalidateAll() = cache.invalidateAll()

    fun keys(): List<String> = cache.keys()

    fun size(): Int = cache.size()

    fun stats(): UiWarmCache.Stats = cache.stats()

    fun resetStats() = cache.resetStats()
}
