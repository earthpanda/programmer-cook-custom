package com.yexingyu.howtocook.tv.ui

import com.yexingyu.howtocook.tv.data.Recipe
import com.yexingyu.howtocook.tv.data.Tip

/**
 * 详情页左栏「小技巧」的挑选规则（纯 Kotlin，可单测）：
 * 1. 菜谱自带 `tipsRefs`（关联篇目，现有数据 9 道）→ 按引用顺序取第一篇在 `tips.json` 里存在的；
 * 2. 没有关联（其余菜谱）→ 从 `tips.json` 现有的做菜手法篇目（`learn/` · `advanced/`）里按菜谱 uid 确定性挑一篇
 *    （同一道菜每次进入、重启后都是同一篇），不伪造新内容；
 * 3. tips 为空（外部数据包不带技巧）→ 返回 null，调用方隐藏该块（不留空标题）。
 */
object DetailTipPicker {

    /** 做菜手法类篇目前缀（`learn/学习焯水`、`advanced/油温判断技巧` …）。 */
    private val TECHNIQUE_PREFIXES = listOf("learn/", "advanced/")

    fun pick(recipe: Recipe, tips: List<Tip>): Tip? {
        if (tips.isEmpty()) return null
        for (ref in recipe.tipsRefs) {
            val id = ref.trim()
            if (id.isEmpty()) continue
            val hit = tips.firstOrNull { it.id == id }
            if (hit != null) return hit
        }
        val pool = techniquePool(tips)
        val index = (recipe.uid.hashCode() and 0x7fffffff) % pool.size
        return pool[index]
    }

    /** 做菜手法类篇目；一篇都没有时退回全部 tips（只要 tips 非空就一定有候选）。 */
    fun techniquePool(tips: List<Tip>): List<Tip> {
        val preferred = tips.filter { tip -> TECHNIQUE_PREFIXES.any { tip.id.startsWith(it) } }
        return preferred.ifEmpty { tips }
    }
}
