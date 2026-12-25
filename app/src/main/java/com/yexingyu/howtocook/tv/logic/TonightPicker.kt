package com.yexingyu.howtocook.tv.logic

import com.yexingyu.howtocook.tv.data.Recipe
import com.yexingyu.howtocook.tv.data.RecipeRepository
import kotlin.random.Random

/**
 * 「今晚吃什么 / 今日推荐」挑选器：
 * - 首次进入按日期做确定性挑选（同一天同一道菜，可复现）；
 * - 「换一道」从候选池里随机挑，排除当前这道与最近换过的几道（最多记 8 道），不会重复当前。
 */
class TonightPicker(
    private val repository: RecipeRepository,
    private val random: Random = Random.Default,
    /** vc30：候选池来源；首页传 `{ repository.homeRecipes() }`（轻量索引，不触发全量解析），默认全量。 */
    private val poolProvider: () -> List<Recipe> = { repository.allRecipes() },
) {
    private val history = ArrayDeque<String>()

    /** 按日期种子（yyyyMMdd）确定性挑选。 */
    fun pickForDate(dateKey: Int): Recipe? {
        val pool = poolProvider()
        if (pool.isEmpty()) return null
        val index = Random(dateKey.toLong() * 31L + 17L).nextInt(pool.size)
        return pool[index]
    }

    /** 换一道：绝不返回 [currentId]；近期换过的也会被排除。 */
    fun next(currentId: String?): Recipe? {
        val pool = poolProvider()
        if (pool.isEmpty()) return null
        if (currentId != null) {
            history.addLast(currentId)
            while (history.size > HISTORY_LIMIT) history.removeFirst()
        }
        val excluded = HashSet<String>()
        currentId?.let { excluded += it }
        excluded += history
        val candidates = pool.filter { it.id !in excluded }
            .ifEmpty { pool.filter { it.id != currentId } }
            .ifEmpty { pool }
        return candidates[random.nextInt(candidates.size)]
    }

    companion object {
        const val HISTORY_LIMIT = 8
    }
}
