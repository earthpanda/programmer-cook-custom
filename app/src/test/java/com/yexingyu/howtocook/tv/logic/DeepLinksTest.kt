package com.yexingyu.howtocook.tv.logic

import com.yexingyu.howtocook.tv.data.DirectoryAssetSource
import com.yexingyu.howtocook.tv.data.RecipeRepository
import com.yexingyu.howtocook.tv.data.RecipeRepositoryTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.URLDecoder
import java.util.Calendar
import java.util.TimeZone

/**
 * `howtocooktv://` 深链解析 + 今日推荐日期种子单测（0.2.8，纯 Kotlin）：
 * 全部 IA §1.3 路由（home / daily / tonight / continue / category / recipe / cook / search / favorites / recent / settings）、
 * 分类别名（`category?c=`）、URI 编码中文、未知路由与坏参数兜底、actionId 常量、`yyyyMMdd` 日期种子确定性。
 *
 * 0.5.0 整改①（删除整套做饭模式）：`continue` 与 `cook?id=...` 仍在解析层保留兼容（解析不崩，返回对应路由对象），
 * 路由落点改由 MainActivity 决定——`continue` → 首页（聚焦 Hero「查看做法」）、`cook?id=` → 对应菜谱详情页。
 * 面板九卡第 3 张已改为「早餐」分类卡（`howtocooktv://category/breakfast`），这里固化其可解析性。
 */
class DeepLinksTest {

    @Test
    fun parsesAllIaRoutes() {
        // 基础路由
        assertEquals(DeepLinkRoute.Home, DeepLinks.parse("howtocooktv://home"))
        assertEquals(DeepLinkRoute.Home, DeepLinks.parse("howtocooktv://"))
        assertEquals(DeepLinkRoute.Daily, DeepLinks.parse("howtocooktv://daily"))
        assertEquals(DeepLinkRoute.Tonight, DeepLinks.parse("howtocooktv://tonight"))
        assertEquals(DeepLinkRoute.Continue, DeepLinks.parse("howtocooktv://continue"))
        assertEquals(DeepLinkRoute.Favorites, DeepLinks.parse("howtocooktv://favorites"))
        assertEquals(DeepLinkRoute.Recent, DeepLinks.parse("howtocooktv://recent"))
        assertEquals(DeepLinkRoute.Settings, DeepLinks.parse("howtocooktv://settings"))
        // 面板快捷卡「全部菜谱」→ catalog（→ 分类页「全部」视图）
        assertEquals(DeepLinkRoute.Catalog, DeepLinks.parse("howtocooktv://catalog"))
        assertEquals(DeepLinkRoute.Catalog, DeepLinks.parse("howtocooktv://catalog/"))
        assertEquals(DeepLinkRoute.Catalog, DeepLinks.parse("  HOWTOCOOKTV://Catalog  "))
        // 大小写 / 前后空白 / 末尾斜杠 / fragment 容忍
        assertEquals(DeepLinkRoute.Daily, DeepLinks.parse("  HOWTOCOOKTV://Daily/  "))
        assertEquals(DeepLinkRoute.Tonight, DeepLinks.parse("howtocooktv://tonight#top"))
        // 分类：路径式 + 别名 ?c= / ?category=（IA §1.3 路由表 + 面板别名）
        assertEquals(DeepLinkRoute.Category("meat_dish"), DeepLinks.parse("howtocooktv://category/meat_dish"))
        assertEquals(DeepLinkRoute.Category("vegetable_dish"), DeepLinks.parse("howtocooktv://category/vegetable_dish"))
        assertEquals(DeepLinkRoute.Category("soup"), DeepLinks.parse("howtocooktv://category/soup"))
        assertEquals(DeepLinkRoute.Category("staple"), DeepLinks.parse("howtocooktv://category?c=staple"))
        assertEquals(DeepLinkRoute.Category("meat_dish"), DeepLinks.parse("howtocooktv://category?category=meat_dish"))
        assertEquals(DeepLinkRoute.Category("meat_dish"), DeepLinks.parse("howtocooktv://category/meat_dish?x=1"))
        // 缺失分类 key → Category(null)（分类页「全部」兜底）
        assertEquals(DeepLinkRoute.Category(null), DeepLinks.parse("howtocooktv://category"))
        assertEquals(DeepLinkRoute.Category(null), DeepLinks.parse("howtocooktv://category/"))
        // 中文分类 key（URL 编码）
        assertEquals(
            DeepLinkRoute.Category("荤菜"),
            DeepLinks.parse("howtocooktv://category/${DeepLinks.encodeComponent("荤菜")}"),
        )
    }

    @Test
    fun parsesRecipeCookAndSearchWithEncoding() {
        val id = "meat_dish/红烧肉/简易红烧肉"
        val encoded = DeepLinks.encodeComponent(id)
        // 编码只保留 unreserved 字符，中文按 UTF-8 %XX，斜杠编码为 %2F，可原样解码
        assertFalse(encoded.contains('/'))
        assertEquals(id, URLDecoder.decode(encoded, "UTF-8"))
        assertEquals(DeepLinkRoute.Recipe(id), DeepLinks.parse("howtocooktv://recipe?id=$encoded"))
        assertEquals(DeepLinkRoute.Cook(id, null), DeepLinks.parse("howtocooktv://cook?id=$encoded"))
        assertEquals(DeepLinkRoute.Cook(id, 2), DeepLinks.parse("howtocooktv://cook?id=$encoded&portion=2"))
        // 非数字份数忽略（不崩）
        assertEquals(DeepLinkRoute.Cook(id, null), DeepLinks.parse("howtocooktv://cook?id=$encoded&portion=abc"))
        // cookAction / recipeAction 生成后可被解析回同一路由
        assertEquals(DeepLinkRoute.Recipe(id), DeepLinks.parse(DeepLinks.recipeAction(id)))
        assertEquals(DeepLinkRoute.Cook(id, null), DeepLinks.parse(DeepLinks.cookAction(id)))

        // 搜索：q=中文 / 两者都有 / 无参；旧的 mode=ingredient 只在解析层保留兼容（面板与应用内已无按食材入口）
        assertEquals(DeepLinkRoute.Search(null, "ingredient"), DeepLinks.parse("howtocooktv://search?mode=ingredient"))
        assertEquals(DeepLinkRoute.Search(null, "ingredient"), DeepLinks.parse("howtocooktv://search?mode=INGREDIENT"))
        assertEquals(
            DeepLinkRoute.Search("红烧肉", null),
            DeepLinks.parse("howtocooktv://search?q=${DeepLinks.encodeComponent("红烧肉")}"),
        )
        assertEquals(
            DeepLinkRoute.Search("hsr", "ingredient"),
            DeepLinks.parse("howtocooktv://search?q=hsr&mode=ingredient"),
        )
        assertEquals(DeepLinkRoute.Search(null, null), DeepLinks.parse("howtocooktv://search"))
        // mode=favorites / recent 作为别名（router 落收藏 / 最近观看）
        assertEquals(DeepLinkRoute.Search(null, "favorites"), DeepLinks.parse("howtocooktv://search?mode=favorites"))
        assertEquals(DeepLinkRoute.Search(null, "recent"), DeepLinks.parse("howtocooktv://search?mode=recent"))
    }

    @Test
    fun unknownRoutesAndBadParamsFallBackWithoutCrashing() {
        val unknown = listOf(
            null,
            "",
            "   ",
            "howtocooktv",
            "http://example.com/x",
            "https://example.com/howtocooktv://daily",
            "not a url",
            "howtocooktv://tips",
            "howtocooktv://bogus/abc",
            "howtocooktv://recipe",
            "howtocooktv://recipe?id=",
            "howtocooktv://recipe?id=%20",
            "howtocooktv://cook",
            "howtocooktv://cook?id=",
            "howtocooktv://category?c=",
        )
        for (raw in unknown) {
            val route = DeepLinks.parse(raw)
            if (raw == "howtocooktv://category?c=") {
                assertEquals(DeepLinkRoute.Category(null), route)
            } else {
                assertEquals("应回落到 Unknown：$raw", DeepLinkRoute.Unknown, route)
            }
        }
        // 非法百分号编码不抛异常
        val malformed = DeepLinks.parse("howtocooktv://recipe?id=%E0%A4%A")
        assertNotNull(malformed)
        assertTrue(malformed is DeepLinkRoute.Recipe || malformed == DeepLinkRoute.Unknown)
    }

    @Test
    fun actionIdConstantsMatchPanelAndIaRoutes() {
        assertEquals("howtocooktv://home", DeepLinks.ACTION_HOME)
        assertEquals("howtocooktv://daily", DeepLinks.ACTION_DAILY)
        assertEquals("howtocooktv://tonight", DeepLinks.ACTION_TONIGHT)
        assertEquals("howtocooktv://continue", DeepLinks.ACTION_CONTINUE)
        assertEquals("howtocooktv://continue", DeepLinks.ACTION_CONTINUE)
        assertEquals("howtocooktv://catalog", DeepLinks.ACTION_CATALOG)
        assertEquals("howtocooktv://favorites", DeepLinks.ACTION_FAVORITES)
        assertEquals("howtocooktv://recent", DeepLinks.ACTION_RECENT)
        assertEquals("howtocooktv://settings", DeepLinks.ACTION_SETTINGS)
        assertEquals("howtocooktv://category/meat_dish", DeepLinks.categoryAction("meat_dish"))
        // 面板 9 卡 actionId 都能被路由解析回对应落点（v2 + 0.2.8 口径更新：快捷第 1 项 = 全部菜谱）
        assertEquals(DeepLinkRoute.Tonight, DeepLinks.parse(DeepLinks.ACTION_TONIGHT))
        assertEquals(DeepLinkRoute.Daily, DeepLinks.parse(DeepLinks.ACTION_DAILY))
        assertEquals(DeepLinkRoute.Continue, DeepLinks.parse(DeepLinks.ACTION_CONTINUE))
        assertEquals(DeepLinkRoute.Catalog, DeepLinks.parse(DeepLinks.ACTION_CATALOG))
        assertEquals(DeepLinkRoute.Favorites, DeepLinks.parse(DeepLinks.ACTION_FAVORITES))
        assertEquals(DeepLinkRoute.Recent, DeepLinks.parse(DeepLinks.ACTION_RECENT))
        assertEquals(DeepLinkRoute.Category("meat_dish"), DeepLinks.parse(DeepLinks.categoryAction("meat_dish")))
        assertEquals(DeepLinkRoute.Category("vegetable_dish"), DeepLinks.parse(DeepLinks.categoryAction("vegetable_dish")))
        assertEquals(DeepLinkRoute.Category("soup"), DeepLinks.parse(DeepLinks.categoryAction("soup")))
        // 0.5.0 面板九卡第 3 张「早餐」分类卡：actionId 可被路由解析回早餐分类
        assertEquals("howtocooktv://category/breakfast", DeepLinks.categoryAction("breakfast"))
        assertEquals(DeepLinkRoute.Category("breakfast"), DeepLinks.parse(DeepLinks.categoryAction("breakfast")))
        // 旧 continue / cook 路由仅解析层兼容（不崩，路由对象不变；MainActivity 落首页 / 详情页）
        assertEquals(DeepLinkRoute.Continue, DeepLinks.parse("howtocooktv://continue"))
        assertEquals(DeepLinkRoute.Cook("a/b", null), DeepLinks.parse("howtocooktv://cook?id=${DeepLinks.encodeComponent("a/b")}"))
    }

    @Test
    fun dateKeyIsYyyyMmddInGivenTimeZone() {
        val utc = TimeZone.getTimeZone("UTC")
        val cst = TimeZone.getTimeZone("Asia/Shanghai")
        // 2026-12-18 00:30 +08:00 = 2026-12-17 16:30 UTC
        val millis = Calendar.getInstance(cst).apply {
            clear()
            set(2026, Calendar.DECEMBER, 18, 0, 30, 0)
        }.timeInMillis
        assertEquals(20261218, DeepLinks.dateKey(millis, cst))
        assertEquals(20261217, DeepLinks.dateKey(millis, utc))

        val sameDayLate = Calendar.getInstance(cst).apply {
            clear()
            set(2026, Calendar.DECEMBER, 18, 23, 59, 59)
        }.timeInMillis
        assertEquals(20261218, DeepLinks.dateKey(sameDayLate, cst))
        val nextDay = Calendar.getInstance(cst).apply {
            clear()
            set(2026, Calendar.DECEMBER, 19, 0, 0, 1)
        }.timeInMillis
        assertEquals(20261219, DeepLinks.dateKey(nextDay, cst))
        assertEquals(
            20260101,
            DeepLinks.dateKey(
                Calendar.getInstance(utc).apply {
                    clear()
                    set(2026, Calendar.JANUARY, 1, 0, 0, 0)
                }.timeInMillis,
                utc,
            ),
        )
        // 同一天内任意时刻种子相同（与首页 Hero 的 yyyyMMdd 同源）
        val morning = Calendar.getInstance(cst).apply {
            clear()
            set(2026, Calendar.DECEMBER, 18, 8, 0, 0)
        }.timeInMillis
        assertEquals(DeepLinks.dateKey(morning, cst), DeepLinks.dateKey(sameDayLate, cst))
    }

    @Test
    fun dailySeedIsDeterministicForSameDate() {
        val repo = RecipeRepository(DirectoryAssetSource(RecipeRepositoryTest.assetsRoot()))
        val a = TonightPicker(repo).pickForDate(20261218)
        val b = TonightPicker(repo).pickForDate(20261218)
        assertNotNull(a)
        assertEquals("同一天同一道（今日推荐与首页 Hero 同源）", a, b)
        // 不同日期落在真实菜谱内，且一周内不是同一道
        val week = (20261218..20261224).map { dateKey ->
            val recipe = TonightPicker(repo).pickForDate(dateKey)
            assertNotNull(recipe)
            assertTrue(repo.allRecipes().any { it.id == recipe!!.id })
            recipe!!.id
        }
        assertTrue("一周内应至少出现 2 道不同菜", week.distinct().size >= 2)
    }

    // ------------------------------------------------------------------------------------------
    // vc50：面板 actionId 上限 80 字符 —— recipeAction 用 actionComponent（只转义破坏查询解析的字符）
    // ------------------------------------------------------------------------------------------

    @Test
    fun recipeActionFitsHostActionIdLimitForAllRecipes() {
        val repo = RecipeRepository(DirectoryAssetSource(RecipeRepositoryTest.assetsRoot()))
        repo.preload()
        val all = repo.allRecipes()
        assertEquals(374, all.size)
        for (recipe in all) {
            val action = DeepLinks.recipeAction(recipe.id)
            assertTrue("actionId 超 80 字符（${action.length}）：${recipe.id} -> $action", action.length <= 80)
            assertEquals("recipeAction 必须可解析回同一菜谱：${recipe.id}", DeepLinkRoute.Recipe(recipe.id), DeepLinks.parse(action))
        }

        // 破坏查询解析的字符必须转义；斜杠 / 中文保持原样（长度可控）
        val tricky = "a/b c+d&e=f%20#g?h"
        val trickyAction = DeepLinks.recipeAction(tricky)
        assertTrue("特殊字符 id 的 actionId 也应 ≤80：$trickyAction", trickyAction.length <= 80)
        assertFalse("& / # / ? 不得原样出现在 actionId 里", trickyAction.contains('&') || trickyAction.contains('#'))
        assertEquals(DeepLinkRoute.Recipe(tricky), DeepLinks.parse(trickyAction))

        // encodeComponent 语义保持全量 %XX（搜索 / 分类等既有编码不受影响）
        assertEquals("howtocooktv://recipe?id=meat_dish%2F%E7%BA%A2%E7%83%A7%E8%82%89", "howtocooktv://recipe?id=" + DeepLinks.encodeComponent("meat_dish/红烧肉"))
        assertEquals("a/b 中", URLDecoder.decode(DeepLinks.encodeComponent("a/b 中"), "UTF-8"))
    }

    // ------------------------------------------------------------------------------------------
    // vc51：recipeActionCompact —— 原样 id（不百分号编码）+ 宿主 80 字符上限 + 原样回读
    // ------------------------------------------------------------------------------------------

    @Test
    fun vc51CompactRecipeActionFitsHostLimitAndRoundTripsAllRecipes() {
        val repo = RecipeRepository(DirectoryAssetSource(RecipeRepositoryTest.assetsRoot()))
        repo.preload()
        val all = repo.allRecipes()
        assertEquals(374, all.size)
        assertEquals("宿主 actionId 上限常量与 PanelLayout 对齐", 80, DeepLinks.MAX_ACTION_ID)

        var minLen = Int.MAX_VALUE
        var maxLen = 0
        for (recipe in all) {
            val id = recipe.id
            assertTrue("真实 id 非空", id.isNotEmpty())
            assertFalse("真实 id 不含 & # ? % + 与空白：$id", id.any { it in "&#?%+ " } || id.any { it.isWhitespace() })
            val compact = DeepLinks.recipeActionCompact(id)
            assertNotNull("compact 必须非空：$id", compact)
            val action = compact!!
            assertEquals("compact 必须是原样 id（不百分号编码）：$id", "howtocooktv://recipe?id=$id", action)
            assertTrue("compact 超 ${DeepLinks.MAX_ACTION_ID} 字符（${action.length}）：$id -> $action", action.length <= DeepLinks.MAX_ACTION_ID)
            assertEquals("compact 必须解析回同一菜（含中文与 /）：$id", DeepLinkRoute.Recipe(id), DeepLinks.parse(action))
            minLen = minOf(minLen, action.length)
            maxLen = maxOf(maxLen, action.length)
        }
        // 374 道实测：前缀 24 + id（7–31）→ 31–55 字符，恒 ≤80
        assertEquals(31, minLen)
        assertEquals(55, maxLen)

        // 中文 + 斜杠原样回读（含 热干面）
        assertEquals(
            DeepLinkRoute.Recipe("vegetable_dish/拔丝土豆/拔丝土豆"),
            DeepLinks.parse(DeepLinks.recipeActionCompact("vegetable_dish/拔丝土豆/拔丝土豆")!!),
        )
        assertEquals(
            DeepLinkRoute.Recipe("staple/热干面"),
            DeepLinks.parse(DeepLinks.recipeActionCompact("staple/热干面")!!),
        )

        // 非法 id → null（调用方回落 recipeAction / 固定路由）
        assertNull(DeepLinks.recipeActionCompact(""))
        assertNull(DeepLinks.recipeActionCompact("   "))
        for (bad in listOf("a&b", "a#b", "a?b", "a%b", "a+b", "a b", "a\tb", "a\nb", "a\u0000b", " id")) {
            assertNull("含非法字符应返回 null：[$bad]", DeepLinks.recipeActionCompact(bad))
        }

        // 长度边界：前缀 24 + id 56 = 80 → 允许；id 57 → 81 → null
        val fit = "x".repeat(56)
        val fitAction = DeepLinks.recipeActionCompact(fit)
        assertNotNull(fitAction)
        assertEquals(80, fitAction!!.length)
        assertEquals(DeepLinkRoute.Recipe(fit), DeepLinks.parse(fitAction))
        assertNull(DeepLinks.recipeActionCompact("x".repeat(57)))

        // 含非法字符的 id 走 recipeAction（只转义必要字符）仍可往返
        val tricky = "a/b c+d&e=f%20#g?h"
        assertNull(DeepLinks.recipeActionCompact(tricky))
        assertEquals(DeepLinkRoute.Recipe(tricky), DeepLinks.parse(DeepLinks.recipeAction(tricky)))
    }
}
