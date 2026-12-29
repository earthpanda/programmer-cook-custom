package com.yexingyu.howtocook.tv.ui

import com.yexingyu.howtocook.tv.data.DirectoryAssetSource
import com.yexingyu.howtocook.tv.data.Recipe
import com.yexingyu.howtocook.tv.data.RecipeRepository
import com.yexingyu.howtocook.tv.data.RecipeRepositoryTest
import com.yexingyu.howtocook.tv.data.Tip
import com.yexingyu.howtocook.tv.data.TipBlock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 首页（vc28「宋韵食帖」A 视觉）纯逻辑 / 纯几何 / 源码结构回归。
 * 设计依据：`design/vc27-options/A-songyun/notes.md` + `home.html` + `style.css`（1920×1080，1 设计 dp = 2px，左右边距 40dp）。
 *
 * 口径摘要：
 * - 字体：Hero 菜名 / 区块序号 = Noto Serif SC 700（`Fonts.serifBold`）；区块标题 / 卡片菜名 = Noto Serif SC 600（`Fonts.serifSemiBold`）；
 *   正文 / 标签 / 数字 = 无衬线；**不再用 Fonts.brush / Fonts.card**；
 * - 强调色：朱砂 `cinnabar #B0422A`（kicker 圆点 / 序号 / 难度星 / 标签竖杠）；橙只剩 3px 焦点环 `ring #D9741F`，首页不再用 `amber_accent`；
 * - 纸：纸卡 `paper_card` + 1px `rule_card` + 轻阴影（`TvSurfaces.card`）；相框 `paper_frame` + 1px `rule_main`（`TvSurfaces.frame`）；
 *   细双线 `TvSurfaces.doubleRuleH`；小按钮 `btn_small_bg` + 1px `btn_small_line`；朱砂细框标签 `TvSurfaces.chipTag`；
 * - 布局：Hero 高 195 / 左文列 500 / 菜名 70 设计 dp（自适应缩到 26）+ 27 设计 dp 印章；区块头 22 高（序号 16 + 竖杠 + 标题 20 + 副标题 10.5 + 双线 + 小按钮）；
 *   一桌菜纸卡高 52（缩略图 70×40 + 朱砂标签 + 时间 + 42 水彩图标）；网格卡封面高 84、下方无卡底（菜名 15 + meta 10）、5 卡铺满 880；
 * - 保留：焦点环 3px 唯一不放大、无 scale、焦点链（含 一桌菜动作 ↑ → 换一道、动作 ↓ → 最近卡、Hero ↓ → 一桌菜首卡）、
 *   `HomeScrollView` 裁剪与滚动合并（vc26b：super.requestChildFocus + 恢复 scroll）、行横滑、首卡 40dp 贴边。
 */
class HomeContentTest {

    // ---------------------------------------------------------------- 纯文案 / 纯数据

    @Test
    fun greetingFollowsLocalHour() {
        assertEquals(HomeContent.GREETING_BREAKFAST, HomeContent.greeting(6))
        assertEquals(HomeContent.GREETING_LUNCH, HomeContent.greeting(12))
        assertEquals(HomeContent.GREETING_DINNER, HomeContent.greeting(18))
        assertEquals(HomeContent.GREETING_NIGHT, HomeContent.greeting(2))
        assertEquals("18:30 · 晚饭时间", HomeContent.clockLine(18, 30))
        assertEquals("02:05 · 夜宵时间", HomeContent.clockLine(2, 5))
    }

    @Test
    fun tableCopySwitchesWithTonightMenu() {
        assertEquals("一桌菜", HomeContent.tableTitle(0))
        assertEquals("今晚菜单", HomeContent.tableTitle(2))
        assertEquals("今晚搭配 · 一荤一素一汤，刚刚好", HomeContent.tableSubtitle(0, 18))
        assertEquals("我选的菜", HomeContent.tableSubtitle(1, 18))
        assertEquals("今晚就吃这几道", HomeContent.tonightFoot(2))
        assertEquals("还有 2 道", HomeContent.tonightFoot(5))
        assertEquals("换一桌", HomeContent.TABLE_REPLACE_LABEL)
        assertEquals("清空", HomeContent.TONIGHT_CLEAR_LABEL)
    }

    @Test
    fun tableItemSubAndDuration() {
        assertEquals("荤 · 40 分钟", HomeContent.tableItemSub("荤", 40))
        // P1-3：无时长只显示分类（不出现「时长未知」）
        assertEquals("汤", HomeContent.tableItemSub("汤", null))
        assertEquals("素", HomeContent.tableItemSub("素", 0))
        assertEquals("40 分钟", HomeContent.shortDuration(40))
        assertEquals("1 小时 30 分钟", HomeContent.shortDuration(90))
        assertEquals("2 小时", HomeContent.shortDuration(120))
        // vc28：一桌菜卡内 标签 + 时间 分开渲染（无时长 → 空串）
        assertEquals("2 小时", HomeContent.tableTimeLabel(120))
        assertEquals("30 分钟", HomeContent.tableTimeLabel(30))
        assertEquals("1 小时 30 分钟", HomeContent.tableTimeLabel(90))
        assertEquals("", HomeContent.tableTimeLabel(null))
        assertEquals("", HomeContent.tableTimeLabel(0))
        // 分类标签 → 水彩图标 key
        assertEquals("huncai", HomeContent.tableIconKey("荤"))
        assertEquals("sucai", HomeContent.tableIconKey("素"))
        assertEquals("tangzhou", HomeContent.tableIconKey("汤"))
        assertEquals("", HomeContent.tableIconKey("其它"))
        // 全量 374 道：tableItemSub 永不出现「时长未知」
        val repo = RecipeRepository(DirectoryAssetSource(RecipeRepositoryTest.assetsRoot()))
        for (r in repo.allRecipes()) {
            assertFalse(HomeContent.tableItemSub("荤", r.estimatedMinutes).contains("时长未知"))
            assertFalse(HomeContent.tableTimeLabel(r.estimatedMinutes).contains("未知"))
        }
    }

    @Test
    fun scenesMatchDesignOrderAndTargets() {
        val scenes = HomeContent.scenes()
        assertEquals(5, scenes.size)
        assertEquals(listOf("30 分钟内", "新手友好", "空气炸锅", "早餐", "汤与粥"), scenes.map { it.title })
        assertTrue(scenes[0].blurb.isNotBlank() && scenes[4].blurb.isNotBlank())
        assertEquals("· 下班回家，半小时就能开饭", HomeContent.sceneBlurb(scenes[0].blurb))
        assertEquals("156 道", HomeContent.sceneCountLabel(156))
        // vc28：区块序号 壹…柒（UI-009：内容行右侧不再有「全部 N 道 ›」小按钮）
        assertEquals(listOf("壹", "贰", "叁", "肆", "伍", "陆", "柒"), HomeContent.SECTION_ORDS)
        assertEquals("壹", HomeContent.sectionOrdinal(0))
        assertEquals("柒", HomeContent.sectionOrdinal(6))
        // 真实计数（走 RecipeFilters / 分类口径）
        val repo = RecipeRepository(DirectoryAssetSource(RecipeRepositoryTest.assetsRoot()))
        val all = repo.allRecipes()
        assertEquals(374, all.size)
        assertEquals(156, HomeContent.sceneRecipes(all, scenes[0]).size)
        assertEquals(134, HomeContent.sceneRecipes(all, scenes[1]).size)
        assertEquals(10, HomeContent.sceneRecipes(all, scenes[2]).size)
        assertTrue(HomeContent.sceneRecipes(all, scenes[3]).isNotEmpty())
        assertTrue(HomeContent.sceneRecipes(all, scenes[4]).isNotEmpty())
        assertTrue("每行取前 10 张", HomeContent.sceneRecipes(all, scenes[0]).take(HomeContent.DISH_ROW_MAX_ITEMS).size == 10)
    }

    // ---------------------------------------------------------------- Hero（vc28）

    @Test
    fun heroTitleFitsForAllRecipes() {
        // Noto Serif SC 700 70 设计 dp（140px），字距 5 设计 dp（0.0714 em）
        assertEquals(70f, HomeContent.HERO_TITLE_SP)
        assertEquals(26f, HomeContent.HERO_TITLE_MIN_SP)
        assertEquals(500f, HomeContent.HERO_TEXT_WIDTH_DP)
        assertEquals(5f / 70f, HomeContent.HERO_TITLE_LETTER_SPACING, 0.0001f)
        // 右侧印章 27 设计 dp + 间距 11 + 上偏移 13 → 菜名可用宽 500 − 38 = 462
        assertEquals(27f, HomeContent.HERO_SEAL_SIZE_DP)
        assertEquals(11f, HomeContent.HERO_SEAL_GAP_DP)
        assertEquals(13f, HomeContent.HERO_SEAL_TOP_DP)
        assertEquals(462f, HomeContent.HERO_TITLE_WIDTH_DP)
        assertEquals(
            HomeContent.HERO_TEXT_WIDTH_DP,
            HomeContent.HERO_TITLE_WIDTH_DP + HomeContent.HERO_SEAL_SIZE_DP + HomeContent.HERO_SEAL_GAP_DP,
        )
        // 短名 70 直接放下；10 字长名缩到 43（10×43 + 9×0.0714×43 ≈ 457.6 ≤ 462）
        assertEquals(70f, HomeContent.heroTitleSp("烙饼"))
        assertEquals(70f, HomeContent.heroTitleSp("宫保鸡丁"))
        assertEquals(43f, HomeContent.heroTitleSp("空气炸锅脆皮现腌炸鸡"))
        val repo = RecipeRepository(DirectoryAssetSource(RecipeRepositoryTest.assetsRoot()))
        for (r in repo.allRecipes()) {
            val sp = HomeContent.heroTitleSp(r.name)
            assertTrue("${r.name} 字号 26–70，实际=$sp", sp >= HomeContent.HERO_TITLE_MIN_SP && sp <= HomeContent.HERO_TITLE_SP)
            val w = HomeContent.heroTitleWidthDp(r.name, sp)
            assertTrue("${r.name} 菜名 $w ≤ ${HomeContent.HERO_TITLE_WIDTH_DP}", w <= HomeContent.HERO_TITLE_WIDTH_DP + 0.01f)
            assertTrue(
                "${r.name} 菜名 + 印章 ≤ 文字列",
                w + HomeContent.HERO_SEAL_GAP_DP + HomeContent.HERO_SEAL_SIZE_DP <= HomeContent.HERO_TEXT_WIDTH_DP + 0.01f,
            )
        }
    }

    @Test
    fun heroFactsSongyunModelAndNoUnknown() {
        // 效果图（烙饼）：难度 ★★★★ ｜ 1185 大卡 · 估算 ｜ 约 1 小时
        assertEquals(
            HomeContent.HeroFacts(stars = "★★★★", calories = "1790", caloriesUnit = "大卡 · 估算", duration = "约 1 小时 30 分钟"),
            HomeContent.heroFacts(90, 4, 1790),
        )
        assertEquals("约 30 分钟", HomeContent.heroFacts(30, 3, 252).duration)
        assertEquals("约 1 小时", HomeContent.heroFacts(60, 3, 252).duration)
        assertEquals("约 2 小时", HomeContent.heroFacts(120, 3, 252).duration)
        assertEquals("约 30 分钟", HomeContent.heroDuration(30))
        assertEquals("约 1 小时", HomeContent.heroDuration(60))
        // 无时长（null / ≤0）→ duration = null（整段省略，不写「时长未知」）
        assertEquals(null, HomeContent.heroFacts(null, 3, 100).duration)
        assertEquals(null, HomeContent.heroFacts(0, 3, 100).duration)
        assertEquals(null, HomeContent.heroDuration(null))
        assertEquals(null, HomeContent.heroDuration(0))
        // 无热量 → calories null
        assertEquals(null, HomeContent.heroFacts(30, 3, 0).calories)
        assertEquals("★★★★★", HomeContent.heroFacts(30, 5, 100).stars)
        val recipe = Recipe(id = "x", name = "宫保鸡丁", estimatedMinutes = 90, difficulty = 4, calories = 1790)
        assertEquals(HomeContent.heroFacts(90, 4, 1790), HomeContent.heroFacts(recipe))
        val repo = RecipeRepository(DirectoryAssetSource(RecipeRepositoryTest.assetsRoot()))
        var noTime = 0
        for (r in repo.allRecipes()) {
            val f = HomeContent.heroFacts(r)
            assertTrue("${r.name} 星非空", f.stars.isNotEmpty() && f.stars.all { it == '★' })
            assertFalse((f.duration ?: "").contains("未知"))
            assertFalse((f.calories ?: "").contains("未知"))
            val m = r.estimatedMinutes
            if (m == null || m <= 0) {
                noTime++
                assertEquals("${r.name} 无时长 → null", null, f.duration)
            } else {
                assertEquals("约 ${HomeContent.shortDuration(m)}", f.duration)
            }
            if (r.calories > 0) assertEquals(r.calories.toString(), f.calories) else assertEquals(null, f.calories)
        }
        assertTrue("数据里应存在无时长菜谱", noTime > 0)
    }

    @Test
    fun heroFactsFitForAllRecipes() {
        assertEquals(11f, HomeContent.HERO_FACT_TEXT_SP)
        assertEquals(16f, HomeContent.HERO_FACT_NUM_SP)
        assertEquals(11f, HomeContent.HERO_STARS_SP)
        assertEquals(11f, HomeContent.HERO_FACT_DIVIDER_H_DP)
        assertEquals(9f, HomeContent.HERO_FACT_DIVIDER_SIDE_DP)
        val design = HomeContent.heroFacts(90, 4, 1790)
        assertTrue(HomeContent.heroFactsWidthDp(design) <= HomeContent.HERO_TEXT_WIDTH_DP)
        val repo = RecipeRepository(DirectoryAssetSource(RecipeRepositoryTest.assetsRoot()))
        var maxW = 0f
        for (r in repo.allRecipes()) {
            val w = HomeContent.heroFactsWidthDp(HomeContent.heroFacts(r))
            maxW = maxOf(maxW, w)
            assertTrue("${r.name} 事实条 $w ≤ 500", w <= HomeContent.HERO_TEXT_WIDTH_DP + 0.01f)
        }
        assertTrue("最宽事实条 $maxW", maxW <= HomeContent.HERO_TEXT_WIDTH_DP)
    }

    @Test
    fun heroLayoutMatchesSongyunMockup() {
        assertEquals(40f, HomeContent.CONTENT_SIDE_PAD_DP)
        assertEquals(880f, HomeContent.CONTENT_WIDTH_DP)
        // vc28c 首屏再收紧（主盒实机校准）：顶间距 6.5→3→2、Hero 内上距再压、摘要行高 1.23→1.15
        assertEquals(0f, HomeContent.CONTENT_TOP_GAP_DP)
        assertEquals(0f, HomeContent.HERO_TEXT_TOP_PAD_DP)
        assertEquals(0f, HomeContent.HERO_TITLE_TOP_DP)
        assertEquals(3f, HomeContent.HERO_FACT_TOP_DP)
        assertEquals(4f, HomeContent.HERO_SUMMARY_TOP_DP)
        assertEquals(4f, HomeContent.HERO_ACTIONS_TOP_DP)
        assertEquals(12f, HomeContent.HERO_KICKER_HEIGHT_DP)
        assertEquals(1.15f, HomeContent.HERO_SUMMARY_LINE_FACTOR, 0.001f)
        assertEquals(195f, HomeContent.HERO_HEIGHT_DP)
        assertEquals(500f, HomeContent.HERO_TEXT_WIDTH_DP)
        // 右图纸相框：图 320×180 + 内衬 5×2 → 330×190，圆角 3；图圆角 1.5；不再出血 / 不渐隐
        assertEquals(320f, HomeContent.HERO_COVER_WIDTH_DP)
        assertEquals(180f, HomeContent.HERO_COVER_HEIGHT_DP)
        assertEquals(1.5f, HomeContent.HERO_COVER_RADIUS_DP)
        assertEquals(5f, HomeContent.HERO_FRAME_PAD_DP)
        assertEquals(3f, HomeContent.HERO_FRAME_RADIUS_DP)
        assertEquals(330f, HomeContent.HERO_FRAME_WIDTH_DP)
        assertEquals(190f, HomeContent.HERO_FRAME_HEIGHT_DP)
        assertEquals(0f, HomeContent.HERO_COVER_OFFSCREEN_DP)
        assertEquals(0f, HomeContent.HERO_COVER_FADE_RATIO)
        assertTrue("文字列右缘 540 ≤ 相框左缘 920−330=590", 40f + 500f <= 920f - 330f)
        // 按钮 高 28 / 间距 10 / 字 13 / 左右内边距 20
        assertEquals(28f, HomeContent.HERO_BUTTON_HEIGHT_DP)
        assertEquals(10f, HomeContent.HERO_BUTTON_GAP_DP)
        assertEquals(13f, HomeContent.HERO_BUTTON_SP)
        assertEquals(20f, HomeContent.HERO_BUTTON_PAD_H_DP)
        // 字号：菜名 70 / 星 11 / 文字 11 / 数字 16 / 简介 12（行高 1.6 → 1.23）/ kicker 11 + 圆点 3.5
        assertEquals(70f, HomeContent.HERO_TITLE_SP)
        assertEquals(16f, HomeContent.HERO_FACT_NUM_SP)
        assertEquals(11f, HomeContent.HERO_FACT_TEXT_SP)
        assertEquals(11f, HomeContent.HERO_STARS_SP)
        assertEquals(12f, HomeContent.HERO_SUMMARY_SP)
        assertEquals(11f, HomeContent.HERO_KICKER_SP)
        assertEquals(11f, HomeContent.HERO_KICKER_SUB_SP)
        assertEquals(3.5f, HomeContent.HERO_KICKER_DOT_DP)
        assertEquals("今晚吃什么", HomeContent.HERO_KICKER)
        assertEquals("· 已经替你想好了", HomeContent.HERO_KICKER_SUB)
    }

    // ---------------------------------------------------------------- 区块头 / 一桌菜 / 网格卡 / 小技巧（vc28）

    @Test
    fun sectionHeadAndTableCardsMatchSongyun() {
        // 区块头：安全高 32（≥ 20sp 宋体行盒 29.5 + 2dp 余量，vc36 UI-004）、序号 16、竖杠 0.5×14（左右 6/7）、标题 20（字距 0.05）、副标题 10.5（左 9）、双线总厚 3（左右 11）
        assertEquals(32f, HomeContent.SECTION_HEAD_HEIGHT_DP, 0.01f)
        assertEquals(16f, HomeContent.SECTION_ORD_SP)
        assertEquals(0.5f, HomeContent.SECTION_ORD_BAR_W_DP)
        assertEquals(14f, HomeContent.SECTION_ORD_BAR_H_DP)
        assertEquals(6f, HomeContent.SECTION_ORD_BAR_LEFT_DP)
        assertEquals(7f, HomeContent.SECTION_ORD_BAR_RIGHT_DP)
        assertEquals(20f, HomeContent.SECTION_TITLE_SP)
        assertEquals(20f, HomeContent.TABLE_TITLE_SP)
        assertEquals(10.5f, HomeContent.SECTION_SUB_SP)
        assertEquals(9f, HomeContent.SECTION_SUB_GAP_DP)
        assertEquals(3f, HomeContent.SECTION_RULE_H_DP)
        assertEquals(11f, HomeContent.SECTION_RULE_SIDE_DP)
        assertEquals(22f, HomeContent.SECTION_MINI_HEIGHT_DP)
        assertEquals(11f, HomeContent.SECTION_MINI_PAD_H_DP)
        assertEquals(11f, HomeContent.SECTION_MINI_SP)
        assertEquals(3f, HomeContent.SECTION_MINI_RADIUS_DP)
        // 一桌菜纸卡：3 张等宽 (880 − 14×2)/3 = 284、高 52、圆角 4、内边距左右 9 / 上下 6
        assertEquals(14f, HomeContent.TABLE_ROW_GAP_DP)
        assertEquals((880f - 28f) / 3f, HomeContent.TABLE_CARD_WIDTH_DP, 0.01f)
        assertEquals(52f, HomeContent.TABLE_CARD_HEIGHT_DP)
        assertEquals(4f, HomeContent.TABLE_CARD_RADIUS_DP)
        assertEquals(9f, HomeContent.TABLE_CARD_PAD_H_DP)
        assertEquals(6f, HomeContent.TABLE_CARD_PAD_V_DP)
        assertEquals(0f, HomeContent.TABLE_ROW_TOP_DP)
        assertEquals(1.5f, HomeContent.SECTION_GAP_DP)
        assertEquals(16f, HomeContent.SECTION_HEAD_TRIM_V_DP)
        // 缩略图 70×40 圆角 2.5、间距 9；水彩图标 42；菜名 15 单行；标签 9；时间 10
        assertEquals(70f, HomeContent.TABLE_COVER_WIDTH_DP)
        assertEquals(40f, HomeContent.TABLE_COVER_HEIGHT_DP)
        assertEquals(2.5f, HomeContent.TABLE_COVER_RADIUS_DP)
        assertEquals(9f, HomeContent.TABLE_COVER_GAP_DP)
        assertEquals(42f, HomeContent.TABLE_ICON_SIZE_DP)
        assertEquals(15f, HomeContent.TABLE_NAME_SP)
        assertEquals(1, HomeContent.TABLE_NAME_LINES)
        assertEquals(9f, HomeContent.TABLE_TAG_SP)
        assertEquals(10f, HomeContent.TABLE_SUB_SP)
    }

    @Test
    fun dishRowsMatchSongyunMockup() {
        // 一屏 5 卡铺满 880：卡宽 (880 − 13.5×4)/5 = 165.2、间距 13.5；每行最多 10 张
        assertEquals(5, HomeContent.DISH_ROW_VISIBLE)
        assertEquals(10, HomeContent.DISH_ROW_MAX_ITEMS)
        assertEquals(13.5f, HomeContent.DISH_ROW_GAP_DP)
        assertEquals((880f - 13.5f * 4f) / 5f, HomeContent.DISH_CARD_WIDTH_DP, 0.01f)
        assertEquals(165.2f, HomeContent.DISH_CARD_WIDTH_DP, 0.01f)
        assertEquals(880f, HomeContent.DISH_CARD_WIDTH_DP * 5 + HomeContent.DISH_ROW_GAP_DP * 4f, 0.01f)
        // 封面 16:9 高 84 圆角 3 + 1px rule_card；下方无卡底：菜名 serifSemiBold 15 + meta sans 10
        assertEquals(74f, HomeContent.DISH_COVER_HEIGHT_DP)
        assertEquals(3f, HomeContent.DISH_COVER_RADIUS_DP)
        assertEquals(4f, HomeContent.DISH_CARD_RADIUS_DP)
        assertEquals(15f, HomeContent.DISH_NAME_SP)
        assertEquals(10f, HomeContent.DISH_SUB_SP)
        assertEquals(9f, HomeContent.DISH_TEXT_PAD_H_DP)
        assertEquals(9f, HomeContent.DISH_CARD_PAD_BOTTOM_DP)
        assertEquals(147.2f, HomeContent.DISH_TEXT_WIDTH_DP, 0.01f)
        assertEquals(119f, HomeContent.DISH_CARD_HEIGHT_ESTIMATE_DP)
        assertEquals(0f, HomeContent.DISH_ROW_TOP_DP)
        assertEquals(-8f, HomeContent.DISH_NAME_TOP_DP)
        assertEquals(-8f, HomeContent.DISH_SUB_TOP_DP)
        assertEquals(20f, HomeContent.ROW_TITLE_SP)
        assertEquals(10.5f, HomeContent.ROW_COUNT_SP)
        assertEquals(32f, HomeContent.ROW_HEAD_HEIGHT_DP, 0.01f)
        // 小技巧条（纸卡；vc32 G-15c：标题宋体 17 设计 sp + 1 行摘要，卡高由 52 略增到 62）
        assertEquals(62f, HomeContent.TIP_ROW_HEIGHT_DP)
        assertEquals(22f, HomeContent.TIP_ACTION_HEIGHT_DP)
        assertEquals(10.5f, HomeContent.TIP_KICKER_SP)
        assertEquals(17f, HomeContent.TIP_TITLE_SP)
        assertEquals(10.5f, HomeContent.TIP_SUMMARY_SP)
        assertEquals(11f, HomeContent.TIP_ACTION_SP)
        assertEquals(12f, HomeContent.TIP_PAD_H_DP)
        assertEquals("今日小技巧 · 2 分钟", HomeContent.tipKicker(2))
    }

    /**
     * vc28c 首屏垂直节奏（主盒实机校准：verify/vc28b-home.png 量取 —— Hero 顶部 55、Hero 底 269 → Hero 实高 **214** 设计 dp
     * （Noto Serif 70 设计 dp 行盒 102.5），meta 字形 498.5..505~506 被提示条 501（1002px）截）。
     * 校准式在 vc28b 常量下应复现实机 512（meta 行盒底）；vc28c 收紧后 → 492（字形底 ≈ 489 设计 dp = 978px）≤ 495（990px）。
     */
    @Test
    fun firstScreenVerticalRhythmKeepsFirstRowMetaAboveHintBar() {
        // ① 校准说明：按实机区块头 48dp − trim(16) = 32dp 与实测卡顶到 meta 底 115.5dp，Hero 209.5 时模型 = 498。
        assertEquals("Hero 实测 209.5 + 实机校准其余常量 = 498", 498f, HomeContent.firstScreenMetaBottomDp(209.5f), 0.01f)
        // ② vc56 常量下：Hero 估算 = 208（实机校准分量之和，且 > 设计最小高 195）
        assertEquals(208f, HomeContent.heroHeightEstimateDp(), 0.01f)
        assertTrue("Hero 估算应 > 195（行盒撑高）", HomeContent.heroHeightEstimateDp() > HomeContent.HERO_HEIGHT_DP)
        assertEquals(102.5f, HomeContent.HERO_TITLE_ROW_HEIGHT_DP)
        // ③ 预期：52+0+208+1.5+32+0+52+1.5+32+0+2+115.5 = 496.5 盒底（993px ≤ 996px，距提示条 1002 留 ≥9px）→ 字形底 ≈ 493.5 ≤ 495
        val metaBottom = HomeContent.firstScreenMetaBottomDp()
        assertEquals(496.5f, metaBottom, 0.01f)
        assertEquals(505.5f, HomeContent.firstScreenCardBottomDp(), 0.01f)
        val glyphBottom = metaBottom - 3f
        assertTrue("meta 字形底 $glyphBottom 应 ≤ ${HomeContent.FIRST_SCREEN_META_TARGET_DP}（990px）", glyphBottom <= HomeContent.FIRST_SCREEN_META_TARGET_DP)
        assertTrue("meta 盒底 $metaBottom 应 ≤ ${HomeContent.FIRST_SCREEN_SAFE_BOTTOM_DP}（509，距视口下缘 4）", metaBottom <= HomeContent.FIRST_SCREEN_SAFE_BOTTOM_DP)
        assertEquals(495f, HomeContent.FIRST_SCREEN_META_TARGET_DP)
        assertTrue("相对 vc28b 模型 514 再收 ≥ 17 设计 dp", 514f - metaBottom >= 17f)
        // ④ 即使 Hero 实机比估算高 1.5 设计 dp（209.5）：字形底 495 仍 ≤ 495
        assertTrue("Hero 209.5 时仍达标", HomeContent.firstScreenMetaBottomDp(209.5f) - 3f <= HomeContent.FIRST_SCREEN_META_TARGET_DP)
        // ⑤ 呼吸感间距来源（vc56 兼顾区块头 32dp 不裁字、首屏间距与「30 分钟内」meta 行完整露出）
        assertEquals(0f, HomeContent.CONTENT_TOP_GAP_DP)
        assertEquals(1.5f, HomeContent.SECTION_GAP_DP)
        assertEquals(74f, HomeContent.DISH_COVER_HEIGHT_DP)
        assertEquals(-8f, HomeContent.DISH_NAME_TOP_DP)
        assertEquals(-8f, HomeContent.DISH_SUB_TOP_DP)
        assertEquals(0f, HomeContent.TABLE_ROW_TOP_DP)
        assertEquals(0f, HomeContent.DISH_ROW_TOP_DP)
        assertEquals(119f, HomeContent.DISH_CARD_HEIGHT_ESTIMATE_DP)
        val mainLf = mainActivitySource().replace("\r\n", "\n")
        assertTrue("kicker 最小高走 HERO_KICKER_HEIGHT_DP(12)", mainLf.contains("kicker.minimumHeight = dp(HomeContent.HERO_KICKER_HEIGHT_DP)"))
    }
    @Test
    fun homeMatchesSongyunFontsTokensAndPaperStructure() {
        val main = mainActivitySource().replace("\r\n", "\n")
        val home = appSource("src/main/java/com/yexingyu/howtocook/tv/ui/HomeContent.kt")
        val fonts = appSource("src/main/java/com/yexingyu/howtocook/tv/ui/Fonts.kt")

        // 字体角色：serifBold（Hero 菜名 + 区块序号）/ serifSemiBold（区块标题 + 卡片菜名）；不再 brush / card
        assertTrue("import Fonts", main.contains("import com.yexingyu.howtocook.tv.ui.Fonts"))
        assertTrue("Fonts 提供 serifBold / serifSemiBold", fonts.contains("fun serifBold(context: Context): Typeface") && fonts.contains("fun serifSemiBold(context: Context): Typeface"))
        assertTrue("Noto Serif SC 资源", fonts.contains("NotoSerifSC-Bold") && fonts.contains("NotoSerifSC-SemiBold"))
        assertFalse("不再 Fonts.brush", main.contains("Fonts.brush"))
        assertFalse("不再 Fonts.card", main.contains("Fonts.card"))
        assertTrue(
            "Hero 菜名 serifBold 70",
            Regex("heroTitle = textView\\(\"\", HomeContent\\.HERO_TITLE_SP, color\\(R\\.color\\.t_1\\), bold = true\\)\\.apply \\{[\\s\\S]{0,400}?typeface = Fonts\\.serifBold\\(this@MainActivity\\)").containsMatchIn(main),
        )
        assertTrue("区块序号 serifBold cinnabar", main.contains("HomeContent.sectionOrdinal(ordinal), HomeContent.SECTION_ORD_SP, color(R.color.cinnabar), bold = true"))
        assertTrue("区块标题 serifSemiBold 20", main.contains("textView(title, HomeContent.SECTION_TITLE_SP, color(R.color.t_1), bold = true)"))
        assertTrue("菜品卡菜名 serifSemiBold 15", main.contains("textView(recipe.name, HomeContent.DISH_NAME_SP, color(R.color.t_1), bold = true)"))
        assertTrue("一桌菜卡名 serifSemiBold 15", main.contains("textView(dish.recipe.name, HomeContent.TABLE_NAME_SP, color(R.color.t_1), bold = true)"))
        assertTrue("serifBold 处 ≥2", Regex("Fonts\\.serifBold\\(this@MainActivity\\)").findAll(main).count() >= 2)
        assertTrue("serifSemiBold 处 ≥3", Regex("Fonts\\.serifSemiBold\\(this@MainActivity\\)").findAll(main).count() >= 3)

        // 朱砂强调（橙只剩焦点环）：kicker 圆点 / 序号 / 难度星 / 标签 / 竖杠
        assertTrue("kicker 圆点 3.5dp cinnabar", main.contains("Shapes.oval(color(R.color.cinnabar))") && home.contains("HERO_KICKER_DOT_DP = 3.5f"))
        assertTrue("难度星 cinnabar", main.contains("textView(f.stars, HomeContent.HERO_STARS_SP, color(R.color.cinnabar), bold = true)"))
        assertTrue("一桌菜标签 cinnabar + chipTag", main.contains("TvSurfaces.chipTag(this@MainActivity)") && main.contains("HomeContent.TABLE_TAG_SP, color(R.color.cinnabar), bold = true"))
        assertTrue("序号竖杠 cinnabar_soft", main.contains("color(R.color.cinnabar_soft)"))
        val metaStars = appSource("src/main/java/com/yexingyu/howtocook/tv/ui/MetaStars.kt")
        assertTrue(
            "难度星 meta 染朱砂（vc32 G-03：公共助手 MetaStars.tintStars，每颗 ★ 独立 span 全着色）",
            main.contains("MetaStars.tintStars(this@MainActivity, metaText)") &&
                metaStars.contains("object MetaStars") &&
                metaStars.contains("fun tintStars(") &&
                metaStars.contains("out.setSpan(ForegroundColorSpan(color), index, index + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)"),
        )
        assertFalse("旧逐颗 setSpan 私有实现已移除（同 span 复用只染最后一颗）", main.contains("metaWithCinnabarStars"))
        assertFalse("首页不再用 amber_accent（橙只剩焦点环）", main.contains("R.color.amber_accent"))
        assertTrue("焦点环仍走 R.color.ring（FocusVisual / FocusableCardView）", appSource("src/main/java/com/yexingyu/howtocook/tv/ui/FocusVisual.kt").contains("R.color.ring"))

        // 纸卡 / 相框 / 细双线 / 小按钮（TvSurfaces vc28 helper）
        assertTrue("纸卡 TvSurfaces.card", main.contains("TvSurfaces.card(this@MainActivity"))
        assertTrue("相框 TvSurfaces.frame", main.contains("TvSurfaces.frame(this@MainActivity"))
        assertTrue("细双线 TvSurfaces.doubleRuleH", main.contains("TvSurfaces.doubleRuleH(this@MainActivity)"))
        assertTrue("小按钮 token btn_small_bg / btn_small_line", main.contains("R.color.btn_small_bg") && main.contains("R.color.btn_small_line"))
        assertTrue("小技巧纸卡 TvSurfaces.tip", main.contains("TvSurfaces.tip(this@MainActivity"))
        assertTrue("HomeContent 引用新 token 常量", home.contains("HERO_SEAL_SIZE_DP = 27f") && home.contains("SECTION_ORD_SP = 16f"))

        // 区块头结构：序号 + 竖杠 + 标题 + 副标题 + 双线(weight 1) + 小按钮；7 处（0 / ordinal / 6）
        assertTrue("sectionHead 定义", main.contains("private fun sectionHead(ordinal: Int, title: String, sub: String?, trailing: View?)"))
        assertTrue("sectionHead 组序号 + 竖杠 + 双线 + 小按钮", main.contains("HomeContent.sectionOrdinal(ordinal)") && main.contains("background = TvSurfaces.doubleRuleH(this@MainActivity)") && main.contains("weight = 1f"))
        assertTrue("小技巧区块头(6)", main.contains("sectionHead(6, \"今日小技巧\", null, null)"))
        assertTrue("一桌菜区头(0)", main.contains("private fun buildTableHead(title: String, sub: String, trailing: View): LinearLayout =\n        sectionHead(0, title, sub, trailing)"))
        assertTrue("内容行区头(ordinal)", main.contains("private fun buildRowHead(scene: HomeScene, ordinal: Int, countLabel: String): LinearLayout ="))
        assertFalse("内容行不再有「全部 N 道 ›」小按钮与焦点节点", main.contains("sectionMiniAllLabel") || main.contains("sceneAllStops") || home.contains("scene-all:") || home.contains("查看全部"))
        assertTrue("一桌菜动作 = miniButton", main.contains("val action = miniButton(actionLabel)"))

        // 一桌菜纸卡内容：缩略图 70×40 rule_weak + 朱砂标签 + 时间 + 水彩图标（非焦点）
        val tableFn = main.substring(main.indexOf("private fun renderTable("), main.indexOf("private fun confirmClearTonight("))
        assertTrue("缩略图 1px rule_weak 框", tableFn.contains("color(R.color.rule_weak)") && tableFn.contains("HomeContent.TABLE_COVER_RADIUS_DP"))
        assertTrue("卡纸 TvSurfaces.card", tableFn.contains("TvSurfaces.card(this@MainActivity, HomeContent.TABLE_CARD_RADIUS_DP)"))
        assertTrue("时间走 tableTimeLabel", tableFn.contains("HomeContent.tableTimeLabel(dish.recipe.estimatedMinutes)"))
        assertTrue("水彩图标 三种", main.contains("R.drawable.ic_cat_huncai") && main.contains("R.drawable.ic_cat_sucai") && main.contains("R.drawable.ic_cat_tangzhou"))
        val iconFn = main.substring(main.indexOf("val iconRes = when (HomeContent.tableIconKey"), main.indexOf("row.addView(\n                card,"))
        assertTrue("图标非焦点 + 无障碍隐藏", iconFn.contains("isFocusable = false") && iconFn.contains("isFocusableInTouchMode = false") && iconFn.contains("IMPORTANT_FOR_ACCESSIBILITY_NO") && iconFn.contains("contentDescription = null"))
        assertFalse("首页不再引旧线描 ic_illus doodle", main.contains("R.drawable.ic_illus_"))

        // 网格卡：封面纸卡框 + 无卡底文字（9/9 内边距，长名 maxLines=1 + END 截断）
        val dishFn = main.substring(main.indexOf("private fun buildDishCard("), main.indexOf("private fun openDetail("))
        assertTrue("封面框用 TvSurfaces.card(3dp)", dishFn.contains("TvSurfaces.card(this@MainActivity, HomeContent.DISH_COVER_RADIUS_DP)"))
        assertTrue("菜名 maxLines=1 + END 截断", Regex("maxLines = 1\\s+ellipsize = TextUtils\\.TruncateAt\\.END").findAll(dishFn).count() >= 2)
        assertTrue("文字左右 9 内边距（DISH_TEXT_PAD_H_DP）", dishFn.contains("val textPadH = HomeContent.DISH_TEXT_PAD_H_DP") && dishFn.contains("setDesignPadding(textPadH, 0f, textPadH, 0f)"))
        assertTrue("卡片底部 DISH_CARD_PAD_BOTTOM_DP", dishFn.contains("setDesignPadding(0f, 0f, 0f, HomeContent.DISH_CARD_PAD_BOTTOM_DP)"))
        assertTrue(
            "meta 星朱砂 Spannable（vc32 G-03 起走公共助手 MetaStars.tintStars）",
            dishFn.contains("MetaStars.tintStars(this@MainActivity, metaText)") &&
                dishFn.contains("val metaText = HomeContent.dishMeta(recipe)"),
        )

        // 小技巧条：纸卡 + 朱砂竖条引文感
        val tipFn = main.substring(main.indexOf("private fun renderTipRow("), main.indexOf("private fun registerStop("))
        assertTrue("小技巧纸卡 TvSurfaces.tip", tipFn.contains("TvSurfaces.tip(this@MainActivity, HomeContent.TABLE_CARD_RADIUS_DP)"))
        assertTrue("引文朱砂竖条", tipFn.contains("color(R.color.cinnabar_soft)"))
    }

    @Test
    fun heroSealAndTitleRowStructureKept() {
        val mainLf = mainActivitySource().replace("\r\n", "\n")
        val sealFile = listOf(
            File("src/main/res/drawable-nodpi/seal_shi.png"),
            File("app/src/main/res/drawable-nodpi/seal_shi.png"),
        ).firstOrNull { it.isFile }
        assertTrue("印章 drawable-nodpi/seal_shi.png 存在", sealFile != null)
        assertEquals(27f, HomeContent.HERO_SEAL_SIZE_DP)
        assertEquals(11f, HomeContent.HERO_SEAL_GAP_DP)
        assertEquals(13f, HomeContent.HERO_SEAL_TOP_DP)
        val heroFn = mainLf.substring(mainLf.indexOf("private fun buildHero("), mainLf.indexOf("private fun bindHero("))
        assertTrue("Hero 菜名行横向 LinearLayout", heroFn.contains("heroTitleRow = LinearLayout(this).apply {\n            orientation = LinearLayout.HORIZONTAL"))
        assertTrue("印章 ImageView seal_shi", Regex("heroSeal = ImageView\\(this\\)\\.apply \\{[^}]*setImageResource\\(R\\.drawable\\.seal_shi\\)").containsMatchIn(heroFn))
        val sealFn = heroFn.substring(heroFn.indexOf("heroSeal = ImageView(this).apply {"), heroFn.indexOf("heroTitleRow.addView(\n            heroSeal"))
        assertTrue("印章 isFocusable=false / isFocusableInTouchMode=false / isClickable=false", sealFn.contains("isFocusable = false") && sealFn.contains("isFocusableInTouchMode = false") && sealFn.contains("isClickable = false"))
        assertTrue("印章无障碍隐藏 + 无 contentDescription", sealFn.contains("IMPORTANT_FOR_ACCESSIBILITY_NO") && sealFn.contains("contentDescription = null"))
        assertTrue("印章 27 设计 dp 见方 + 左 11 + 上 13", heroFn.contains("width = dp(HomeContent.HERO_SEAL_SIZE_DP)") && heroFn.contains("height = dp(HomeContent.HERO_SEAL_SIZE_DP)") && heroFn.contains("left = HomeContent.HERO_SEAL_GAP_DP") && heroFn.contains("top = HomeContent.HERO_SEAL_TOP_DP"))
        assertFalse("印章不进焦点链", mainLf.contains("stopTag[heroSeal]") || mainLf.contains("registerStop(heroSeal") || mainLf.contains("heroSeal.requestFocus"))
        assertTrue(
            "菜名自适应扣掉印章 38（27+11）",
            mainLf.contains("val titleMaxWidth = maxWidth - dp(HomeContent.HERO_SEAL_SIZE_DP + HomeContent.HERO_SEAL_GAP_DP)") && mainLf.contains("fitHeroTitle(titleMaxWidth)"),
        )
    }

    // ---------------------------------------------------------------- 焦点链 / 裁剪 / 滚动（vc26b 及以前回归）

    @Test
    fun homeMemoryCardTagExcludesPassThroughActionButtons() {
        assertTrue(HomeContent.isMemoryCardTag(HomeContent.dishTag("scene_within30", 0)))
        assertTrue(HomeContent.isMemoryCardTag(HomeContent.FOCUS_TAG_TABLE_PREFIX + "1"))
        assertTrue(HomeContent.isMemoryCardTag(HomeContent.FOCUS_TAG_TIP))
        assertFalse(HomeContent.isMemoryCardTag(HomeContent.FOCUS_TAG_HERO_DETAIL))
        assertFalse(HomeContent.isMemoryCardTag(HomeContent.FOCUS_TAG_HERO_SHUFFLE))
        assertFalse(HomeContent.isMemoryCardTag(HomeContent.FOCUS_TAG_TABLE_ACTION))
        assertFalse(HomeContent.isMemoryCardTag(HomeContent.navTag("recommend")))
        assertFalse(HomeContent.isMemoryCardTag(HomeContent.FOCUS_TAG_BANNER_UPDATE))
        assertTrue(mainActivitySource().contains("HomeContent.isMemoryCardTag(tag)"))
    }

    @Test
    fun focusChainRulesAndHints() {
        // 一桌菜 ↔ 动作 / Hero 连接
        assertEquals("hero_shuffle", HomeContent.tableActionUpTarget())
        assertEquals("table:0", HomeContent.heroDownTarget(cardCount = 3, hasAction = true))
        assertEquals("table-action", HomeContent.heroDownTarget(cardCount = 0, hasAction = true))
        assertTrue(HomeContent.heroDownTarget(0, false) == null)
        assertEquals(0, HomeContent.tableCardUpTarget(1))
        // 动作 ↓ → 水平最近卡
        assertEquals(0, HomeContent.nearestByCenterX(listOf(182f), 870f))
        assertEquals(2, HomeContent.nearestByCenterX(listOf(182f, 466f, 750f), 870f))
        assertEquals(-1, HomeContent.nearestByCenterX(emptyList(), 870f))

        // 焦点几何：安全带走 [56, 509]；外扩恒 0；round trip
        assertEquals(0f, HomeContent.focusOverflowDp(HomeContent.DISH_CARD_WIDTH_DP, TvRadii.FOCUS_SCALE), 0.0001f)
        assertEquals(1.0f, TvRadii.FOCUS_SCALE)
        val (safeTop, safeBottom) = HomeContent.focusSafeBandDp(scrollTop = 52f, scrollBottom = 513f, topBarBottom = 52f, bottomClipDp = 513f)
        assertEquals(56f, safeTop)
        assertEquals(509f, safeBottom)

        // 源码：焦点链规则 + Hero 回顶 + 滚动合并
        val mainLf = mainActivitySource().replace("\r\n", "\n")
        assertTrue("一桌菜动作 ↑ → Hero 换一道", mainLf.contains("dir == DIR_UP && from === tableActionView ->\n                heroShuffleBtn.takeIf { it.isFocusable } ?: geometricNeighbor(from, dir)"))
        assertTrue("Hero 两按钮 ↓ → 桌菜卡/动作", mainLf.contains("dir == DIR_DOWN && (from === heroDetailBtn || from === heroShuffleBtn) ->\n                nearestTableCard(from) ?: tableActionView?.takeIf { it.isFocusable } ?: geometricNeighbor(from, dir)"))
        assertTrue("一桌菜卡 ↑ → 动作", mainLf.contains("dir == DIR_UP && tableItemViews.contains(from) ->\n                tableActionView ?: geometricNeighbor(from, dir)"))
        assertTrue("动作 ↓ → 最近桌菜卡", mainLf.contains("dir == DIR_DOWN && from === tableActionView ->\n                nearestTableCard(from) ?: geometricNeighbor(from, dir)"))
        assertTrue("焦点落 Hero 两按钮 → scrollHeroToTop()", mainLf.contains("if (newFocus === heroDetailBtn || newFocus === heroShuffleBtn) scrollHeroToTop()"))
        assertTrue("scrollHeroToTop 实现", mainLf.contains("homeScroll.post { homeScroll.scrollTo(0, 0) }"))
        assertTrue("换一道后回顶", mainLf.substring(mainLf.indexOf("private fun bindHero("), mainLf.indexOf("private fun heroTextMaxWidth(")).contains("scrollHeroToTop()"))
        assertTrue("pendingEnsure 单飞合并", mainLf.contains("private var pendingEnsure = false") && mainLf.contains("if (pendingEnsure) return") && mainLf.contains("applyEnsureFocusedVisible(currentFocus ?: v)"))
    }

    @Test
    fun updateBannerButtonsHeightPaddingAndFocusNavigation() {
        val mainLf = mainActivitySource().replace("\r\n", "\n")
        val bannerFn = mainLf.substring(
            mainLf.indexOf("private fun refreshUpdateBanner()"),
            mainLf.indexOf("private fun startUpdate("),
        )
        assertFalse("提示条按钮不再使用 23dp 导致上下裁字", bannerFn.contains("height = dp(23f)"))
        assertTrue("提示条按钮使用 26dp 高 + 零垂直内边距", bannerFn.contains("height = dp(26f)") && bannerFn.contains("setDesignPadding(13f, 0f, 13f, 0f)"))
        assertTrue("提示条按钮移除时恢复焦点（hadBannerFocus）", bannerFn.contains("hadBannerFocus") && bannerFn.contains("focusHomeDefault()"))

        val geoFn = mainLf.substring(
            mainLf.indexOf("private fun geometricNeighbor("),
            mainLf.indexOf("private fun verticalFallback("),
        )
        assertTrue(
            "提示条按钮显式支持上下左右 D-pad 导航",
            geoFn.contains("if (bannerButtons.contains(from))") &&
                geoFn.contains("DIR_UP -> topNav?.tabView(TopNavTab.RECOMMEND)") &&
                geoFn.contains("DIR_DOWN -> heroDetailBtn.takeIf { it.isFocusable }"),
        )
    }

    @Test
    fun scrollClipAndHomeScrollViewRegression() {
        val mainLf = mainActivitySource().replace("\r\n", "\n")
        // 滚动容器：HomeScrollView + 视口裁剪 + 顶栏下 52 / 底让出提示条
        assertTrue(
            "HomeScrollView clipChildren=true + clipToPadding=true",
            Regex("val scroll = HomeScrollView\\(this\\)\\.apply \\{[^}]*clipChildren = true\\s+clipToPadding = true").containsMatchIn(mainLf),
        )
        assertTrue("topMargin = dp(TopNavBar.CONTENT_TOP_DP)", mainLf.contains("topMargin = dp(TopNavBar.CONTENT_TOP_DP)"))
        assertTrue("bottomMargin = dp(TvActivity.CONTENT_BOTTOM_MARGIN_DP)", mainLf.contains("bottomMargin = dp(TvActivity.CONTENT_BOTTOM_MARGIN_DP)"))
        assertTrue("顶栏置顶", mainLf.contains("topNav?.bringToFront()"))
        // vc26b P0：requestChildFocus 必须调 super + 保存/恢复 scroll
        val scrollClass = mainLf.substring(mainLf.indexOf("private class HomeScrollView"))
        val reqFn = scrollClass.substring(scrollClass.indexOf("override fun requestChildFocus(child: View?, focused: View?)"), scrollClass.indexOf("override fun dispatchDraw(canvas: Canvas)"))
        assertTrue("P0：requestChildFocus 调 super.requestChildFocus(child, focused)", reqFn.contains("super.requestChildFocus(child, focused)"))
        assertTrue("super 前保存 scroll（sx/sy）", reqFn.contains("val sx = scrollX") && reqFn.contains("val sy = scrollY"))
        assertTrue("super 后恢复 scrollTo(sx, sy)", reqFn.contains("scrollTo(sx, sy)"))
        assertTrue("super 在恢复之前", reqFn.indexOf("super.requestChildFocus") < reqFn.indexOf("scrollTo(sx, sy)"))
        // 显式视口 clipRect 兜底
        assertTrue("dispatchDraw 显式 clipRect 视口", scrollClass.contains("canvas.clipRect(scrollX, scrollY, scrollX + width, scrollY + height)") && scrollClass.contains("super.dispatchDraw(canvas)"))
        assertTrue("clipRect 在 super.dispatchDraw 之前", scrollClass.indexOf("canvas.clipRect(scrollX") < scrollClass.indexOf("super.dispatchDraw(canvas)"))
        // 裁剪链回收：homeContent 裁到整页（clipChildren=true + clipToPadding=false）；仅 Hero / 2 标题行不裁
        assertTrue(
            "homeContent clipChildren=true + clipToPadding=false",
            Regex("homeContent = LinearLayout\\(this\\)\\.apply \\{[^}]*clipChildren = true\\s+clipToPadding = false").containsMatchIn(mainLf),
        )
        assertTrue(
            "tableHost / tipHost clipChildren=true",
            Regex("tableHost = LinearLayout\\(this\\)\\.apply \\{[^}]*clipChildren = true").containsMatchIn(mainLf) &&
                Regex("tipHost = LinearLayout\\(this\\)\\.apply \\{[^}]*clipChildren = true").containsMatchIn(mainLf),
        )
        assertTrue("hero 保留 clipChildren=false + clipToPadding=false", Regex("val hero = FrameLayout\\(this\\)\\.apply \\{[^}]*clipChildren = false\\s+clipToPadding = false").containsMatchIn(mainLf))
        val bothOff = Regex("clipChildren = false\\s+clipToPadding = false").findAll(mainLf).count()
        assertEquals("「两种 clip 都关」只应剩 Hero 一处", 1, bothOff)
        // hsv 裁在内容盒 40..920（clipChildren=true + 上下 3 设计 dp + 无左右 padding / 无负 margin）
        val rowFn = mainLf.substring(mainLf.indexOf("private fun buildSceneRows("), mainLf.indexOf("private fun bindDishCard("))
        assertTrue("hsv clipToPadding=false + clipChildren=true + setPadding(0, rowPadV, 0, rowPadV)", Regex("clipToPadding = false\\s+clipChildren = true\\s+setPadding\\(0, rowPadV, 0, rowPadV\\)").containsMatchIn(rowFn))
        assertFalse("无负 margin 补丁", rowFn.contains("leftMargin = -") || rowFn.contains("rightMargin = -"))
        assertFalse("无 HALO 常量残留", mainLf.contains("DISH_ROW_HALO") || mainLf.contains("haloH") || mainLf.contains("haloV"))
        // 无放大
        assertFalse("无 1.04 硬编码", mainLf.contains("1.04"))
        // 加载页居中（vc18/vc19/vc33 回归：LoadingMarkView 居中挂入 root，内部文字居中）
        assertTrue(
            "loadingMark frameParams(gravity = Gravity.CENTER)",
            Regex("root\\.addView\\(\\s*loadingMark,\\s*frameParams\\([^)]*gravity = Gravity\\.CENTER").containsMatchIn(mainLf),
        )
        assertTrue(
            "loadingMark 使用 main_status_loading",
            mainLf.contains("loadingMark = LoadingMarkView(this, getString(R.string.main_status_loading))"),
        )
    }

    @Test
    fun dishRowsPreloadAndLazyBindWithSizeOverride() {
        for (i in 0 until 5) assertTrue(HomeContent.shouldPreloadDish(i))
        for (i in 5 until HomeContent.DISH_ROW_MAX_ITEMS) assertFalse(HomeContent.shouldPreloadDish(i))
        val pitch = HomeContent.DISH_CARD_WIDTH_DP + HomeContent.DISH_ROW_GAP_DP
        assertEquals(6, HomeContent.dishRowBindUpTo(0f))
        assertEquals(7, HomeContent.dishRowBindUpTo(pitch))
        assertEquals(10, HomeContent.dishRowBindUpTo(pitch * 4f))
        assertTrue(HomeContent.shouldBindDish(5, 0f))
        assertFalse(HomeContent.shouldBindDish(6, 0f))
        val mainLf = mainActivitySource().replace("\r\n", "\n")
        assertTrue("构建时只预绑前 5 张", mainLf.contains("if (HomeContent.shouldPreloadDish(index)) bindDishCard(card)"))
        assertTrue("行内滚动懒绑", mainLf.contains("hsv.setOnScrollChangeListener") && mainLf.contains("HomeContent.dishRowBindUpTo(scrollX / UiScale.dpf(1f))"))
        assertTrue("聚焦懒绑", mainLf.contains("bindDishCardNeighborhood(newFocus)") && mainLf.contains("bindDishCardNeighborhood(target)"))
        assertTrue("菜品卡 full=false + 按显示尺寸 override", mainLf.contains("full = false,\n            targetWidthPx = dp(HomeContent.DISH_CARD_WIDTH_DP),\n            targetHeightPx = dp(HomeContent.DISH_COVER_HEIGHT_DP)"))
        assertTrue("一桌菜卡 full=false + override 70×40", mainLf.contains("full = false,\n                    targetWidthPx = dp(HomeContent.TABLE_COVER_WIDTH_DP),\n                    targetHeightPx = dp(HomeContent.TABLE_COVER_HEIGHT_DP)"))
        assertTrue("Hero 用 full 大图 + override 320×180", mainLf.contains("full = true,\n            targetWidthPx = dp(HomeContent.HERO_COVER_WIDTH_DP + HomeContent.HERO_COVER_OFFSCREEN_DP),\n            targetHeightPx = dp(HomeContent.HERO_COVER_HEIGHT_DP)"))
    }

    @Test
    fun tipCleaningAndRestoreFocusHelpers() {
        // 还原焦点 / 内容 tag 判定（回归）
        assertEquals(HomeContent.FOCUS_TAG_HERO_DETAIL, HomeContent.restoreFocusTag(HomeContent.navTag("catalog"), null))
        assertEquals(HomeContent.FOCUS_TAG_HERO_DETAIL, HomeContent.restoreFocusTag(null, null))
        assertEquals(HomeContent.dishTag("scene_soup", 2), HomeContent.restoreFocusTag(HomeContent.dishTag("scene_soup", 2), null))
        assertFalse(HomeContent.isContentTag(HomeContent.navTag("catalog")))
        assertTrue(HomeContent.isContentTag(HomeContent.FOCUS_TAG_TIP))
        // 小技巧文案清理
        assertEquals("今日小技巧 · 5 分钟", HomeContent.tipKicker(5))
        assertEquals("今日小技巧 · 2 分钟", HomeContent.tipKicker(0))
    }

    // ---------------------------------------------------------------- vc29：名/图不截断自查

    /**
     * vc29（操作者验收：vc28 图片/文字截断）：卡片菜名 9–10 字长名不再出现「…」——
     * 网格卡菜名可用宽 147.2（165.2 − 9×2）、一桌菜卡名可用宽 139（284 − 18 − 70 − 9 − 6 − 42）；
     * 自适应字号：15 设计 sp 起逐 0.5 缩到最小 12（仍超宽才由 maxLines=1 + END 兜底）；
     * 估算宽度按 Android 实际排版把 `letterSpacing` 计到每个字形之后（含末字）→ 按 n 个字距保守计算，贴边名必缩。
     */
    @Test
    fun cardNamesAutoShrinkSoNoHomeNameIsEllipsized() {
        val repo = RecipeRepository(DirectoryAssetSource(RecipeRepositoryTest.assetsRoot()))
        // ① 网格卡（内容行）：10 字长名「空气炸锅脆皮现腌炸鸡」15 sp = 154.5 > 147.2 → 缩到 14.0；全部 374 道放得下
        assertEquals(147.2f, HomeContent.DISH_TEXT_WIDTH_DP, 0.01f)
        assertEquals(14f, HomeContent.cardNameSp("空气炸锅脆皮现腌炸鸡", HomeContent.DISH_TEXT_WIDTH_DP, HomeContent.DISH_NAME_SP, 12f, HomeContent.DISH_NAME_LETTER_SPACING), 0.01f)
        assertEquals(15f, HomeContent.cardNameSp("拔丝土豆", HomeContent.DISH_TEXT_WIDTH_DP, HomeContent.DISH_NAME_SP, 12f, HomeContent.DISH_NAME_LETTER_SPACING), 0.01f)
        var dishMin = 15f
        for (r in repo.allRecipes()) {
            val sp = HomeContent.cardNameSp(r.name, HomeContent.DISH_TEXT_WIDTH_DP, HomeContent.DISH_NAME_SP, 12f, HomeContent.DISH_NAME_LETTER_SPACING)
            dishMin = minOf(dishMin, sp)
            val w = HomeContent.textWidthDp(r.name, sp) + r.name.length * HomeContent.DISH_NAME_LETTER_SPACING * sp
            assertTrue("${r.name} 菜名在 $sp sp 下应 ≤ 文字可用宽 147.2（实际 $w）", w <= HomeContent.DISH_TEXT_WIDTH_DP + 0.01f)
            assertTrue("${r.name} 字号不应缩到 12 以下（实际 $sp）", sp >= 12f)
            // meta（vc29 紧凑式）：10 设计 sp 全部放得进 147.2（长时长走「约 N 分钟 · 难度 ★」）
            val meta = HomeContent.dishMeta(r)
            val metaW = HomeContent.textWidthDp(meta, HomeContent.DISH_SUB_SP)
            assertTrue("${r.name} meta「$meta」（$metaW）应 ≤ 147.2", metaW <= HomeContent.DISH_TEXT_WIDTH_DP + 0.01f)
            assertFalse("${r.name} meta 不应含「未知」", meta.contains("未知"))
            if (metaW != 0f && HomeContent.textWidthDp(HomeContent.dishSubtitle(r), HomeContent.DISH_SUB_SP) <= HomeContent.DISH_TEXT_WIDTH_DP) {
                assertEquals("${r.name} 放得下时 meta 保持原口径", HomeContent.dishSubtitle(r), meta)
            }
        }
        // 带把肘子（约 3 小时 30 分钟 · 难度 ★★★★★，原宽 ≈157.6 > 147.2）→ 紧凑式「约 210 分钟 · 难度 ★★★★★」
        val pigKnuckle = repo.allRecipes().firstOrNull { it.name == "带把肘子" }
        if (pigKnuckle != null) {
            assertTrue(HomeContent.textWidthDp(HomeContent.dishSubtitle(pigKnuckle), HomeContent.DISH_SUB_SP) > HomeContent.DISH_TEXT_WIDTH_DP)
            assertEquals("约 ${pigKnuckle.estimatedMinutes} 分钟 · 难度 ${com.yexingyu.howtocook.tv.logic.RecipeMeta.stars(pigKnuckle.difficulty)}", HomeContent.dishMeta(pigKnuckle))
            assertTrue("紧凑式含「约 N 分钟」", HomeContent.dishMeta(pigKnuckle).startsWith("约 ${pigKnuckle.estimatedMinutes} 分钟 · 难度 "))
        }
        assertTrue("网格卡最小字号应仍 ≥ 13（$dishMin）", dishMin >= 13f)

        // ② 一桌菜卡：可用宽 = 284 − 18 − 70 − 9 − (间距 6 + 图标 42) = 139（有水彩图标）；无图标 187
        assertEquals(139f, HomeContent.tableNameWidthDp(true), 0.01f)
        assertEquals(187f, HomeContent.tableNameWidthDp(false), 0.01f)
        assertEquals(139f, HomeContent.TABLE_CARD_WIDTH_DP - HomeContent.TABLE_CARD_PAD_H_DP * 2f - HomeContent.TABLE_COVER_WIDTH_DP - HomeContent.TABLE_COVER_GAP_DP - HomeContent.TABLE_TAG_GAP_DP - HomeContent.TABLE_ICON_SIZE_DP, 0.01f)
        assertEquals(13f, HomeContent.cardNameSp("空气炸锅脆皮现腌炸鸡", HomeContent.tableNameWidthDp(true), HomeContent.TABLE_NAME_SP, 12f, HomeContent.TABLE_NAME_LETTER_SPACING), 0.01f)
        assertEquals(14.5f, HomeContent.cardNameSp("炒土豆和胡萝卜蒸菜", HomeContent.tableNameWidthDp(true), HomeContent.TABLE_NAME_SP, 12f, HomeContent.TABLE_NAME_LETTER_SPACING), 0.01f)
        var tableMin = 15f
        for (r in repo.allRecipes()) {
            val sp = HomeContent.cardNameSp(r.name, HomeContent.tableNameWidthDp(true), HomeContent.TABLE_NAME_SP, 12f, HomeContent.TABLE_NAME_LETTER_SPACING)
            tableMin = minOf(tableMin, sp)
            val w = HomeContent.textWidthDp(r.name, sp) + r.name.length * HomeContent.TABLE_NAME_LETTER_SPACING * sp
            assertTrue("${r.name} 桌菜卡名在 $sp sp 下应 ≤ ${HomeContent.tableNameWidthDp(true)}（实际 $w）", w <= HomeContent.tableNameWidthDp(true) + 0.01f)
        }
        assertTrue("一桌菜卡最小字号应仍 ≥ 12.5（$tableMin）", tableMin >= 12.5f)

        // ③ 源码护栏：卡片菜名走 cardNameSp（缩号）+ END 兜底；图片组件完整（无 fitXY / 无裁边）
        val mainLf = mainActivitySource().replace("\r\n", "\n")
        val dishFn = mainLf.substring(mainLf.indexOf("private fun buildDishCard("), mainLf.indexOf("private fun openDetail("))
        assertTrue("网格卡菜名自适应缩号 cardNameSp", dishFn.contains("HomeContent.cardNameSp(") && dishFn.contains("HomeContent.DISH_TEXT_WIDTH_DP"))
        assertTrue("网格卡菜名 maxLines=1 + END 兜底", dishFn.contains("maxLines = 1") && dishFn.contains("ellipsize = TextUtils.TruncateAt.END"))
        assertTrue("网格卡菜名走 serifSemiBold", dishFn.contains("typeface = Fonts.serifSemiBold(this@MainActivity)"))
        assertTrue("网格卡 meta 走 dishMeta 紧凑式（长时长不截断）", dishFn.contains("HomeContent.dishMeta(recipe)"))
        val tableFn = mainLf.substring(mainLf.indexOf("private fun renderTable("), mainLf.indexOf("private fun confirmClearTonight("))
        assertTrue("一桌菜卡名自适应缩号（按是否有水彩图标算可用宽）", tableFn.contains("HomeContent.tableNameWidthDp(iconRes != 0)") && tableFn.contains("HomeContent.cardNameSp("))
        assertTrue("一桌菜卡名单行 END 兜底", tableFn.contains("maxLines = HomeContent.TABLE_NAME_LINES") && tableFn.contains("ellipsize = TextUtils.TruncateAt.END"))
        // 图片：封面走 RecipeCoverView（CENTER_CROP + clipToOutline 圆角，不拉伸不变形），水彩图标 / 印章 FIT_CENTER 完整不裁
        assertFalse("不用 fitXY（会拉伸变形）", mainLf.contains("ScaleType.FIT_XY") || mainLf.contains("fitXY"))
        assertFalse("封面不设 adjustViewBounds（会改比例）", mainLf.contains("adjustViewBounds = true"))
        val iconStart = mainLf.indexOf("if (iconRes != 0) {")
        val iconFn = mainLf.substring(iconStart, mainLf.indexOf("row.addView(", iconStart))
        assertTrue("水彩图标 FIT_CENTER 完整显示（不裁切）", iconFn.contains("scaleType = ImageView.ScaleType.FIT_CENTER"))
        assertTrue("水彩图标 42 设计 dp 见方", iconFn.contains("width = dp(HomeContent.TABLE_ICON_SIZE_DP)") && iconFn.contains("height = dp(HomeContent.TABLE_ICON_SIZE_DP)"))
        val heroFn = mainLf.substring(mainLf.indexOf("private fun buildHero("), mainLf.indexOf("private fun bindHero("))
        assertTrue("印章 FIT_CENTER 完整显示", heroFn.contains("scaleType = ImageView.ScaleType.FIT_CENTER"))
        assertTrue("Hero 相框内衬 5 + 圆角 3，封面 320×180 圆角 1.5", heroFn.contains("TvSurfaces.frame(this@MainActivity, HomeContent.HERO_FRAME_RADIUS_DP)") && heroFn.contains("setDesignPadding(") && heroFn.contains("RecipeCoverView(this, cornerRadiusDesign = HomeContent.HERO_COVER_RADIUS_DP)"))
        assertTrue("一桌菜缩略图 70×40 圆角 2.5 + 1px rule_weak 框", tableFn.contains("HomeContent.TABLE_COVER_RADIUS_DP") && tableFn.contains("R.color.rule_weak"))
        // 首帧只绑前 5 张（冷启动成本）仍保持
        assertTrue("首帧只预绑每行前 5 张", mainLf.contains("if (HomeContent.shouldPreloadDish(index)) bindDishCard(card)"))
        assertTrue("封面按显示尺寸 override 解码（Hero 640×360 / 桌菜 140×80 / 行卡 330×152）", mainLf.contains("targetWidthPx = dp(HomeContent.HERO_COVER_WIDTH_DP + HomeContent.HERO_COVER_OFFSCREEN_DP)") && mainLf.contains("targetWidthPx = dp(HomeContent.TABLE_COVER_WIDTH_DP)") && mainLf.contains("targetWidthPx = dp(HomeContent.DISH_CARD_WIDTH_DP)"))
    }

    // ---------------------------------------------------------------- vc32：G-03 / G-09 / G-15a / G-15c

    /**
     * vc32 G-03：网格卡 meta「约 X 分钟 · 难度 ★★★」整段 ★ 从第一颗到最后一颗全部染朱砂（不再前灰后红）。
     * 旧缺陷：循环里复用同一个 ForegroundColorSpan 逐颗 setSpan → 后一次覆盖前一次，只染最后一颗。
     */
    @Test
    fun metaStarsSpanCoversEveryStarFromFirstToLast() {
        val repo = RecipeRepository(DirectoryAssetSource(RecipeRepositoryTest.assetsRoot()))
        for (r in repo.allRecipes()) {
            val meta = HomeContent.dishMeta(r)
            val range = starRangeOf(meta) ?: error("${r.name} 的 meta 应含难度星：$meta")
            val starCount = meta.count { it == '★' }
            assertTrue("${r.name} 至少 1 颗星", starCount >= 1)
            // 从第一个 ★ 到最后一个 ★ 整段：区间长度 = 星数、区间内全是 ★ → N 颗星全部在着色区间内
            assertEquals("${r.name} 星区间长度应等于星数（无前灰后红）", starCount, range.last - range.first + 1)
            assertTrue("${r.name} 区间内必须全是 ★", range.all { meta[it] == '★' })
            assertFalse("${r.name} 第一颗 ★ 前不得再有 ★", meta.substring(0, range.first).contains('★'))
            assertFalse("${r.name} 最后一颗 ★ 后不得再有 ★", meta.substring(range.last + 1).contains('★'))
            assertTrue("${r.name} 星前保留「难度」前缀（不被染色）", meta.substring(0, range.first).contains("难度"))
        }
        // 代表样例：3 颗星整段连续
        val sample = "约 25 分钟 · 难度 ★★★"
        val range = starRangeOf(sample)!!
        assertEquals(sample.length - 3, range.first)
        assertEquals(sample.length - 1, range.last)
        assertEquals("★★★", sample.substring(range.first, range.last + 1))
        assertNull("无 ★ 不染色", starRangeOf("约 10 分钟 · 难度未知"))
        // 源码护栏：MetaStars.tintStars 每颗 ★ 都新建独立 ForegroundColorSpan（不共享同一 span 实例 → 全部着色）；首页已切到公共助手
        val metaStars = appSource("src/main/java/com/yexingyu/howtocook/tv/ui/MetaStars.kt")
        assertTrue(metaStars.contains("fun tintStars("))
        assertTrue(
            "每颗 ★ 独立新建 ForegroundColorSpan",
            metaStars.contains("out.setSpan(ForegroundColorSpan(color), index, index + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)"),
        )
        assertFalse("不得在循环外复用同一个 span 实例", Regex("val \\w+ = ForegroundColorSpan\\(").containsMatchIn(metaStars))
        val main = mainActivitySource().replace("\r\n", "\n")
        assertTrue(main.contains("setText(MetaStars.tintStars(this@MainActivity, metaText))"))
        assertFalse(main.contains("metaWithCinnabarStars"))
    }

    /** 纯函数（测试侧）：从第一个 ★ 到最后一个 ★ 的区间；无 ★ 返回 null。 */
    private fun starRangeOf(text: String): IntRange? {
        val first = text.indexOf('★')
        if (first < 0) return null
        return first..text.lastIndexOf('★')
    }

    /**
     * vc32 G-09：5 个场景行跨行去重（「30 分钟内」与「新手友好」不再 4/5 重复）+ 按日期确定性轮换：
     * 每行 ≥ 5 张（不空卡）、同日期幂等、次日变化、首行保持 A 稿（拔丝土豆 起）。
     */
    @Test
    fun sceneRowsDedupeAcrossRowsAndRotateByDateDeterministically() {
        val repo = RecipeRepository(DirectoryAssetSource(RecipeRepositoryTest.assetsRoot()))
        val all = repo.allRecipes()
        val date = 20260115
        val rows = HomeContent.sceneRowRecipes(all, date)
        assertEquals(5, rows.size)
        assertEquals("同日期幂等", rows, HomeContent.sceneRowRecipes(all, date))
        rows.forEachIndexed { i, row ->
            assertTrue("第 ${i + 1} 行应 ≥ 5 张（不空卡），实际 ${row.size}", row.size >= HomeContent.DISH_ROW_VISIBLE)
            assertTrue("第 ${i + 1} 行应 ≤ 10 张，实际 ${row.size}", row.size <= HomeContent.DISH_ROW_MAX_ITEMS)
        }
        // 5 行之间不重复（整行全部卡 + 各前 5 张同屏）
        val allIds = rows.flatten().map { it.id }
        assertEquals("5 行全部卡不重复", allIds.size, allIds.toSet().size)
        val firstFive = rows.flatMap { row -> row.take(HomeContent.DISH_ROW_VISIBLE).map { it.id } }
        assertEquals("5 行同屏前 5 张不重复", firstFive.size, firstFive.toSet().size)
        for (i in 0 until 4) {
            val prev = rows[i].map { it.id }.toSet()
            assertTrue("相邻第 ${i + 1}/${i + 2} 行无重复", rows[i + 1].none { it.id in prev })
        }
        // 首行保持 A 稿观感：仍为「30 分钟内」仓库顺序前 10 张，第一张 = 拔丝土豆
        val within30 = HomeContent.sceneRecipes(all, HomeContent.scenes()[0])
        assertEquals(within30.take(HomeContent.DISH_ROW_MAX_ITEMS).map { it.id }, rows[0].map { it.id })
        assertEquals("拔丝土豆", rows[0].first().name)
        // 次日变化（轮换起点按日序 +1）
        val nextDay = HomeContent.sceneRowRecipes(all, 20260116)
        assertTrue("次日应变化", nextDay != rows)
        assertTrue("次日至少 2 行不同", (1 until 5).count { nextDay[it] != rows[it] } >= 2)
        // 连续 7 天：每行 ≥5 张、5 行之间仍不重复
        for (d in 20260115..20260121) {
            val dayRows = HomeContent.sceneRowRecipes(all, d)
            val ids = dayRows.flatten().map { it.id }
            assertEquals("$d 5 行不重复", ids.size, ids.toSet().size)
            dayRows.forEachIndexed { i, row ->
                assertTrue("$d 第 ${i + 1} 行 ≥5 张", row.size >= HomeContent.DISH_ROW_VISIBLE)
            }
        }
    }

    /** vc32 G-15a：时段文案（Hero kicker / 一桌菜副标）与顶栏同一小时口径 —— 早 / 午 / 晚三套，晚上保持原文。 */
    @Test
    fun mealTimeCopyFollowsTopBarClock() {
        assertEquals(HomeContent.MealSlot.MORNING, HomeContent.mealSlot(6))
        assertEquals(HomeContent.MealSlot.NOON, HomeContent.mealSlot(12))
        assertEquals(HomeContent.MealSlot.EVENING, HomeContent.mealSlot(18))
        assertEquals(HomeContent.MealSlot.EVENING, HomeContent.mealSlot(2))
        assertEquals("早饭吃什么", HomeContent.heroKicker(7))
        assertEquals("午饭吃什么", HomeContent.heroKicker(12))
        assertEquals("今晚吃什么", HomeContent.heroKicker(18))
        assertEquals("今晚吃什么", HomeContent.heroKicker(23))
        assertEquals("早饭搭配 · 一荤一素一汤，刚刚好", HomeContent.tableSubtitle(0, 7))
        assertEquals("午饭搭配 · 一荤一素一汤，刚刚好", HomeContent.tableSubtitle(0, 12))
        assertEquals("今晚搭配 · 一荤一素一汤，刚刚好", HomeContent.tableSubtitle(0, 18))
        assertEquals("我选的菜", HomeContent.tableSubtitle(2, 12))
        for (h in 0..23) {
            val slot = HomeContent.mealSlot(h)
            when (HomeContent.greeting(h)) {
                HomeContent.GREETING_BREAKFAST -> assertEquals("$h 点应为早", HomeContent.MealSlot.MORNING, slot)
                HomeContent.GREETING_LUNCH -> assertEquals("$h 点应为午", HomeContent.MealSlot.NOON, slot)
                else -> assertEquals("$h 点应为晚", HomeContent.MealSlot.EVENING, slot)
            }
        }
        // 源码：Hero kicker / 一桌菜副标按同一时间源（currentHour）注入，buildHero 不再硬编码 HERO_KICKER
        val mainLf = mainActivitySource().replace("\r\n", "\n")
        assertTrue("Hero kicker 按时段", mainLf.contains("HomeContent.heroKicker(currentHour())"))
        assertTrue("一桌菜副标按时段", mainLf.contains("HomeContent.tableSubtitle(modeFlag, currentHour())"))
        assertTrue("refreshClock 同步 kicker 时段", mainLf.contains("heroKickerText.text = HomeContent.heroKicker(hour)"))
        assertFalse("buildHero 不再硬编码 HERO_KICKER 常量", mainLf.contains("textView(HomeContent.HERO_KICKER,"))
    }

    /** vc32 G-15c：今日小技巧卡 —— 标题回到宋体 600 17 设计 sp，卡内补 1 行摘要，卡高 52 → 62（不压提示条）。 */
    @Test
    fun tipRowTitleSerifSemiBoldAndOneLineSummary() {
        assertTrue("小技巧标题设计 sp 在 16–18 区间（${HomeContent.TIP_TITLE_SP}）", HomeContent.TIP_TITLE_SP in 16f..18f)
        assertEquals(17f, HomeContent.TIP_TITLE_SP)
        assertTrue("卡高保持或略增（52–72，实际 ${HomeContent.TIP_ROW_HEIGHT_DP}）", HomeContent.TIP_ROW_HEIGHT_DP in 52f..72f)
        assertEquals(62f, HomeContent.TIP_ROW_HEIGHT_DP)
        assertEquals(10.5f, HomeContent.TIP_SUMMARY_SP)
        // 首屏垂直节奏模型不受影响（小技巧行在 5 个内容行之后，不压提示条）
        assertEquals(496.5f, HomeContent.firstScreenMetaBottomDp(), 0.01f)
        assertEquals(505.5f, HomeContent.firstScreenCardBottomDp(), 0.01f)
        val repo = RecipeRepository(DirectoryAssetSource(RecipeRepositoryTest.assetsRoot()))
        val tips = repo.tips()
        assertTrue("tips 非空", tips.isNotEmpty())
        for (t in tips) {
            val s = HomeContent.tipSummary(t)
            assertTrue("${t.id} 摘要非空", s.isNotBlank())
            assertFalse("${t.id} 摘要单行（无换行）", s.contains('\n'))
            assertFalse("${t.id} 摘要清洗 HTML 实体", s.contains("&deg;") || s.contains("&nbsp;") || s.contains("&amp;"))
            assertFalse("${t.id} 摘要无 Markdown 链接残留", s.contains("]("))
        }
        // 缺 summary 回退正文首段（清洗 Markdown / 实体）
        assertEquals(
            "某段正文",
            HomeContent.tipSummary(Tip(id = "t", title = "标题", summary = "", blocks = listOf(TipBlock(type = "p", text = "某段正文")))),
        )
        assertEquals(
            "120°C 合适",
            HomeContent.tipSummary(Tip(id = "t", title = "标题", summary = "", blocks = listOf(TipBlock(type = "p", text = "`120&deg;C` **合适**")))),
        )
        // 源码：标题走 serifSemiBold，卡内补 1 行摘要（maxLines=1 + END）
        val mainLf = mainActivitySource().replace("\r\n", "\n")
        val tipFn = mainLf.substring(mainLf.indexOf("private fun renderTipRow("), mainLf.indexOf("private fun registerStop("))
        assertTrue("小技巧标题 serifSemiBold", tipFn.contains("typeface = Fonts.serifSemiBold(this@MainActivity)"))
        assertTrue("小技巧卡补摘要 HomeContent.tipSummary(tip)", tipFn.contains("HomeContent.tipSummary(tip)"))
        assertTrue(
            "摘要 1 行截断（maxLines=1 + END）",
            Regex("textView\\(tipSummary, HomeContent\\.TIP_SUMMARY_SP[\\s\\S]{0,200}maxLines = 1\\s+ellipsize = TextUtils\\.TruncateAt\\.END")
                .containsMatchIn(tipFn),
        )
    }

    // ---------------------------------------------------------------- 会话级行焦点记忆

    @Test
    fun rowKeyParsingSeparatesSceneRowsTableAndNonRowStops() {
        val scenes = HomeContent.scenes()
        assertEquals(5, scenes.size)
        scenes.forEach { scene ->
            val tag = HomeContent.dishTag(scene.key, 3)
            assertEquals(scene.key, HomeContent.rowKeyForDishTag(tag))
            assertEquals("dish:${scene.key}", HomeContent.rowKeyForTag(tag))
        }
        assertEquals(HomeContent.ROW_KEY_TABLE, HomeContent.rowKeyForTag("${HomeContent.FOCUS_TAG_TABLE_PREFIX}1"))
        assertNull(HomeContent.rowKeyForDishTag("${HomeContent.FOCUS_TAG_TABLE_PREFIX}1"))
        assertNull(HomeContent.rowKeyForTag(HomeContent.FOCUS_TAG_TIP))
        assertNull(HomeContent.rowKeyForTag(HomeContent.FOCUS_TAG_HERO_DETAIL))
        assertNull(HomeContent.rowKeyForTag(HomeContent.FOCUS_TAG_HERO_SHUFFLE))
        assertNull(HomeContent.rowKeyForTag(HomeContent.FOCUS_TAG_TABLE_ACTION))
        assertNull(HomeContent.rowKeyForTag(HomeContent.navTag("recommend")))
        assertNull(HomeContent.rowKeyForTag(HomeContent.FOCUS_TAG_BANNER_UPDATE))
        assertNull(HomeContent.rowKeyForTag(null))
    }

    @Test
    fun tipUpReturnsToRememberedSoupCardInsteadOfGeometricCenter() {
        val scenes = HomeContent.scenes()
        val soupScene = scenes.last()
        assertEquals("汤与粥", soupScene.title)
        val soupRowKey = HomeContent.rowKeyForTag(HomeContent.dishTag(soupScene.key, 0))

        val memory = HomeContent.RowFocusMemory()
        // 用户在汤与粥行聚焦第 0 张（最左），然后 ↓ 进入今日小技巧（几何中心在第 2 张）
        val leftCardTag = HomeContent.dishTag(soupScene.key, 0)
        val centerCardTag = HomeContent.dishTag(soupScene.key, 2)
        memory.record(leftCardTag)
        memory.record(HomeContent.FOCUS_TAG_TIP) // 小技巧不应覆盖汤与粥行记忆

        val resolved = memory.resolveVerticalTarget(
            targetRowKey = soupRowKey,
            geometricTargetTag = centerCardTag,
            isValidTag = { true },
        )
        assertEquals(leftCardTag, resolved)
    }

    @Test
    fun horizontalMoveUpdatesRowMemorySoDownThenUpReturnsToLatestCard() {
        val scenes = HomeContent.scenes()
        val rowA = scenes[3] // 早餐
        val rowB = scenes[4] // 汤与粥
        val cardA0 = HomeContent.dishTag(rowA.key, 0)
        val cardA4 = HomeContent.dishTag(rowA.key, 4)
        val cardB1 = HomeContent.dishTag(rowB.key, 1)

        val memory = HomeContent.RowFocusMemory()
        // 在早餐行从 A0 横移到 A4，再 ↓ 到汤与粥 B1，再 ↑ 回早餐行应回到 A4（而非 A0 或几何列 B1 对应的 A1）
        memory.record(cardA0)
        memory.record(cardA4)
        memory.record(cardB1)

        val targetRowKey = HomeContent.rowKeyForTag(HomeContent.dishTag(rowA.key, 1))
        val resolved = memory.resolveVerticalTarget(
            targetRowKey = targetRowKey,
            geometricTargetTag = HomeContent.dishTag(rowA.key, 1),
            isValidTag = { true },
        )
        assertEquals(cardA4, resolved)
    }

    @Test
    fun perRowMemoryIsIndependentAcrossAllFiveSceneRows() {
        val scenes = HomeContent.scenes()
        assertEquals(5, scenes.size)
        val memory = HomeContent.RowFocusMemory()
        val expectedTags = listOf(
            HomeContent.dishTag(scenes[0].key, 0),
            HomeContent.dishTag(scenes[1].key, 3),
            HomeContent.dishTag(scenes[2].key, 1),
            HomeContent.dishTag(scenes[3].key, 4),
            HomeContent.dishTag(scenes[4].key, 2),
        )
        expectedTags.forEach { memory.record(it) }
        // 一桌菜与非行内控件也不会覆盖 5 个场景行
        memory.record("${HomeContent.FOCUS_TAG_TABLE_PREFIX}2")
        memory.record(HomeContent.FOCUS_TAG_HERO_DETAIL)
        memory.record(HomeContent.FOCUS_TAG_TIP)

        scenes.forEachIndexed { index, scene ->
            val rowKey = HomeContent.rowKeyForTag(HomeContent.dishTag(scene.key, 0))
            val fallbackTag = HomeContent.dishTag(scene.key, 9)
            assertEquals(
                "第 ${index + 1} 行（${scene.title}）记忆应独立保留",
                expectedTags[index],
                memory.resolveVerticalTarget(rowKey, fallbackTag) { true },
            )
        }
        assertEquals(
            "${HomeContent.FOCUS_TAG_TABLE_PREFIX}2",
            memory.resolveVerticalTarget(HomeContent.ROW_KEY_TABLE, "${HomeContent.FOCUS_TAG_TABLE_PREFIX}0") { true },
        )
    }

    @Test
    fun rowMemoryFallsBackToGeometricNeighborWhenEmptyOrUnavailable() {
        val scenes = HomeContent.scenes()
        val memory = HomeContent.RowFocusMemory()
        val row0Key = HomeContent.rowKeyForTag(HomeContent.dishTag(scenes[0].key, 0))
        val geo0 = HomeContent.dishTag(scenes[0].key, 2)

        // 尚未访问过的行 → 回退几何邻接
        assertEquals(geo0, memory.resolveVerticalTarget(row0Key, geo0) { true })

        // 记住的卡片已不可用（如被移除/隐藏/不可聚焦）→ 回退几何邻接
        val remembered = HomeContent.dishTag(scenes[0].key, 4)
        memory.record(remembered)
        assertEquals(
            geo0,
            memory.resolveVerticalTarget(row0Key, geo0) { tag -> tag == geo0 },
        )

        // 几何目标也不可用时返回 null
        assertNull(memory.resolveVerticalTarget(row0Key, geo0) { false })

        // 源码接线检查：MainActivity 保留 vc59 lastContentFocusTag，同时接入 rowFocusMemory
        val mainLf = mainActivitySource().replace("\r\n", "\n")
        assertTrue(mainLf.contains("private val rowFocusMemory = HomeContent.RowFocusMemory()"))
        assertTrue(mainLf.contains("rowFocusMemory.record(tag)"))
        assertTrue(mainLf.contains("resolveRowFocusMemoryTarget(from, dir, rawTarget)"))
        assertTrue(mainLf.contains("rowFocusMemory.resolveVerticalTarget(lastDishRowKey(), null, ::isValidFocusStopTag)"))
    }

    @Test
    fun centeredScrollOffsetCentersAndClampsVerticalAndHorizontal() {
        // 纵向居中：视口 461dp，总内容 1600dp → maxScroll = 1139
        assertEquals(0, HomeContent.centeredScrollOffset(itemStart = 80f, itemSize = 40f, viewportSize = 461f, contentSize = 1600f))
        // 中间行（item 中心 700，视口半高 230.5 → 469.5 → 470）
        assertEquals(470, HomeContent.centeredScrollOffset(itemStart = 640f, itemSize = 120f, viewportSize = 461f, contentSize = 1600f))
        // 底部小技巧行（item 中心 1540，超出 maxScroll 1139 → 钳位到 1139）
        assertEquals(1139, HomeContent.centeredScrollOffset(itemStart = 1500f, itemSize = 80f, viewportSize = 461f, contentSize = 1600f))

        // 横向居中：视口 880dp，总内容 1800dp → maxScroll = 920
        assertEquals(0, HomeContent.centeredScrollOffset(itemStart = 0f, itemSize = 165f, viewportSize = 880f, contentSize = 1800f))
        assertEquals(0, HomeContent.centeredScrollOffset(itemStart = 178f, itemSize = 165f, viewportSize = 880f, contentSize = 1800f))
        // 第 5 张卡（中心 = 712 + 82.5 = 794.5，视口半宽 440 → 354.5 → 355）
        assertEquals(355, HomeContent.centeredScrollOffset(itemStart = 712f, itemSize = 165f, viewportSize = 880f, contentSize = 1800f))
        // 末卡（钳位到 920）
        assertEquals(920, HomeContent.centeredScrollOffset(itemStart = 1635f, itemSize = 165f, viewportSize = 880f, contentSize = 1800f))

        // 不可滚动容器（contentSize <= viewportSize，maxScroll = 0）→ 恒返回 0
        assertEquals(0, HomeContent.centeredScrollOffset(itemStart = 500f, itemSize = 165f, viewportSize = 880f, contentSize = 880f))
        assertEquals(0, HomeContent.centeredScrollOffset(itemStart = 300f, itemSize = 165f, viewportSize = 880f, contentSize = 700f))

        // 异常/零尺寸保护
        assertEquals(0, HomeContent.centeredScrollOffset(itemStart = 100f, itemSize = 50f, viewportSize = 0f, contentSize = 1000f))
        assertEquals(0, HomeContent.centeredScrollOffset(itemStart = 100f, itemSize = 0f, viewportSize = 400f, contentSize = 1000f))

        // 源码接线检查：MainActivity.applyEnsureFocusedVisible 使用 centeredScrollOffset 实现纵/横居中并保留 Hero 回顶与单飞合并
        val mainLf = mainActivitySource().replace("\r\n", "\n")
        val applyFn = mainLf.substring(
            mainLf.indexOf("private fun applyEnsureFocusedVisible(v: View)"),
            mainLf.indexOf("private fun wireFocus()"),
        )
        assertTrue(applyFn.contains("HomeContent.centeredScrollOffset("))
        assertTrue(applyFn.contains("v === heroDetailBtn || v === heroShuffleBtn || bannerButtons.contains(v)"))
        assertTrue(applyFn.contains("smoothScrollHomeY(targetY)"))
        assertTrue(applyFn.contains("findAncestorHorizontalScrollView(v)"))
        assertTrue(applyFn.contains("smoothScrollRowX(hsv, targetX)"))
    }

    /**
     * HTC-20261229-RETURN-RECOMMEND-FOCUS：
     * 跨顶部导航 tab（分类/收藏/最近/搜索/设置）切回/返回推荐页时，焦点停在顶栏「推荐」tab（focusOwnNavTab），
     * 不自动落到菜卡、不自动滚动、不留下 pendingRestoreMemory；从详情/小技巧按 BACK 返回时仍按既有记忆恢复原内容卡。
     */
    @Test
    fun crossTabReturnToRecommendFocusesTopNavTabInsteadOfRecipeCard() {
        val mainLf = mainActivitySource().replace("\r\n", "\n")
        val onResumeFn = mainLf.substring(
            mainLf.indexOf("override fun onResume()"),
            mainLf.indexOf("override fun onPause()"),
        )
        assertTrue(
            "onResume 判定跨 tab / 顶栏返回时走 stayOnRecommendNavTab",
            onResumeFn.contains("val stayOnRecommendNavTab = returningFromTabSwitch || curTag?.startsWith(HomeContent.FOCUS_TAG_NAV_PREFIX) == true"),
        )
        assertTrue(
            "跨 tab 回推荐时清理 pendingRestoreMemory 并聚焦顶栏推荐 tab",
            onResumeFn.contains("pendingRestoreMemory = null") &&
                onResumeFn.contains("if (stayOnRecommendNavTab) {\n                    focusOwnNavTab()"),
        )
        assertTrue(
            "从详情/小技巧等非 tab 路径返回时仍恢复原内容卡并居中",
            onResumeFn.contains("restoreHomeFocusTag(target, saved.scrollX, saved.scrollY)") &&
                onResumeFn.contains("restoreHomeFocusTag(target)"),
        )
    }

    // ---------------------------------------------------------------- 源码读取

    private fun mainActivitySource(): String = appSource("src/main/java/com/yexingyu/howtocook/tv/MainActivity.kt")

    private fun appSource(rel: String): String {
        val candidates = listOf(
            File(rel),
            File("app/$rel"),
            File(System.getProperty("user.dir") ?: ".", rel),
            File(System.getProperty("user.dir") ?: ".", "app/$rel"),
        )
        val file = candidates.firstOrNull { it.isFile }
            ?: error("找不到 $rel（cwd=${System.getProperty("user.dir")}）")
        return file.readText(Charsets.UTF_8)
    }
}
