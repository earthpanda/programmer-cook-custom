package com.yexingyu.howtocook.tv.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 0.5.0-dev 手测必修（v050-lean-redesign §11.5 焦点框压字 / §11.7 观感层级）源码级护栏：
 * 1) 卡片内容四周内边距（≥ 6 设计 dp）大于焦点环 + 外发光从卡片边界向内探的距离（5 设计 dp）→
 *    焦点环只落在内边距里，绝不压封面 / 菜名 / 副信息（「约 30 分钟 · 难度 ★★★」）；
 * 2) vc21：全站取消焦点放大（FOCUS_SCALE = 1.0，只保留 3px 焦点环），网格行 / 列间距仍足够不裁切；
 * 3) 卡片无底色 + 无描边（减少「深棕卡片叠深棕卡片 + 每块 1px 线」）；
 * 4) 屏底 < card_0 < card_1 < card_2 三级明暗拉开，主 / 次 / 弱三级文字拉开；
 * 5) 照片边从 20% 白框降为极淡暖边 photo_edge。
 */
class CardFocusVisualTest {

    private val appMain: File = appMainDir()
    private val tvRoot: File = File(appMain, "java/com/yexingyu/howtocook/tv")

    private fun src(name: String): String = File(tvRoot, name).readText(Charsets.UTF_8)

    @Test
    fun recipeCardContentPaddingKeepsFocusRingOffText() {
        // FocusableCardView：ring 1.5 设计 dp（贴边内探 0..1.5）+ 外发光 3.5 设计 dp（1.5..5.0）= 内探 5 设计 dp
        val focusable = src("ui/FocusableCardView.kt")
        assertTrue("焦点环宽走 UiScale.dpf(RING_WIDTH_DP)", focusable.contains("UiScale.dpf(RING_WIDTH_DP)"))
        assertTrue("外发光宽走 UiScale.dpf(GLOW_WIDTH_DP)", focusable.contains("UiScale.dpf(GLOW_WIDTH_DP)"))
        assertEquals("焦点环宽 1.5 设计 dp（3px @主盒）", 1.5f, FocusableCardView.RING_WIDTH_DP)
        assertEquals("外发光 3.5 设计 dp（7px @主盒）", 3.5f, FocusableCardView.GLOW_WIDTH_DP)
        assertEquals("内探距离 = ring + glow = 5 设计 dp", 5f, FocusableCardView.RING_INTRUDE_DP)
        assertEquals(
            "FocusableCardView 与 RecipeCardView 的焦点环内探距离同源（与 WA 的卡片联动）",
            RecipeCardView.RING_INTRUDE_DP,
            FocusableCardView.RING_INTRUDE_DP,
        )
        val ringIntrude = 1.5f + 3.5f
        assertTrue("RecipeCardView 记录的内探距离应为 ring + glow = 5 设计 dp", RecipeCardView.RING_INTRUDE_DP == ringIntrude)

        // 内容四周内边距 ≥ 6 设计 dp，且大于焦点环内探距离 → 环永远落在内边距里
        for ((name, value) in listOf(
            "CARD_PAD_H_DP" to RecipeCardView.CARD_PAD_H_DP,
            "CARD_PAD_TOP_DP" to RecipeCardView.CARD_PAD_TOP_DP,
            "CARD_PAD_BOTTOM_DP" to RecipeCardView.CARD_PAD_BOTTOM_DP,
        )) {
            assertTrue("$name=$value 应 ≥ 6 设计 dp", value >= 6f)
            assertTrue("$name=$value 应大于焦点环内探 ${RecipeCardView.RING_INTRUDE_DP} 设计 dp", value > RecipeCardView.RING_INTRUDE_DP)
        }
        val card = src("ui/RecipeCardView.kt")
        assertTrue(
            "卡片 init 内按常量设置四周内边距",
            card.contains("setDesignPadding(CARD_PAD_H_DP, CARD_PAD_TOP_DP, CARD_PAD_H_DP, CARD_PAD_BOTTOM_DP)"),
        )
        assertTrue("封面高度按内宽（扣除左右内边距）16:9 计算", card.contains("measured - paddingLeft - paddingRight"))
        // vc21：全站取消焦点放大（只保留 3px 焦点环）——RecipeCardView / FocusableCardView focusedScale 一律 1.0f
        assertTrue("RecipeCardView focusedScale = 1.0f", card.contains("focusedScale = 1.0f"))
        assertTrue("FocusableCardView 默认 focusedScale = 1.0f", focusable.contains("private val focusedScale: Float = 1.0f"))
        assertFalse("FocusableCardView 不再有 scale 动画", focusable.contains(".animate()") || focusable.contains("scaleX(if (hasFocus)"))
        // vc28 宋韵食帖：卡片本身仍不设底色（无 background =），但封面叠 1px rule_card 细边（foreground Shapes.roundRect）
        assertFalse("卡片本体不设底色 / 边框（无 background =）", card.contains("background ="))
        assertTrue(
            "封面 1px rule_card 细边（foreground Shapes.roundRect，圆角 3 设计 dp）+ 轻阴影 paper_shadow",
            card.contains("cover.foreground = Shapes.roundRect(") && card.contains("R.color.rule_card") &&
                card.contains("COVER_RADIUS_DP = 3f") && card.contains("R.color.paper_shadow"),
        )
        // 字号层级（vc59）：菜名 14 设计 sp（宋体 600，4 列 2 行完整不截断）/ meta 10 设计 sp（黑体 400）
        assertTrue("NAME_SP = 14f", RecipeCardView.NAME_SP == 14f)
        assertTrue("卡片菜名走 NAME_SP（14）", card.contains("nameDesignSp: Float = NAME_SP"))
        assertTrue("meta 默认 10 设计 sp", card.contains("subDesignSp: Float = SUB_SP") && RecipeCardView.SUB_SP == 10f)
        assertTrue("菜名 = 宋体 600（Fonts.serifSemiBold）", card.contains("nameView.typeface = Fonts.serifSemiBold(context)"))
        assertTrue(
            "菜名 t_1 主文字、2 行不截断（NAME_LINES = 2）",
            card.contains("nameView = context.textView(\"\", nameDesignSp, context.color(R.color.t_1))") &&
                card.contains("nameView.maxLines = NAME_LINES") && RecipeCardView.NAME_LINES == 2,
        )
        assertFalse("meta 不换宋体（保持系统 sans，t_3）", card.contains("subView.typeface"))
        assertTrue("meta 走 t_3 三级辅助色", card.contains("subView = context.textView(\"\", subDesignSp, context.color(R.color.t_3))"))
    }

    @Test
    fun gridUsesNormalSpacingAfterScaleRemoval() {
        // vc21：焦点不再放大（FOCUS_SCALE = 1.0）→ 放大溢出 = 0，网格回到正常网格间距（列 / 行 12 设计 dp）
        val cardHeightApprox = 143f
        val scale = TvRadii.FOCUS_SCALE
        assertEquals("vc21 取消焦点放大：FOCUS_SCALE = 1.0", 1.0f, scale)
        val overflow = (scale - 1f) / 2f * cardHeightApprox
        assertTrue("行间距 ${ContinuousRecipeGrid.ROW_GAP} 一半应容纳焦点放大溢出 $overflow", ContinuousRecipeGrid.ROW_GAP / 2f >= overflow)
        assertTrue("列间距 ${ContinuousRecipeGrid.COLUMN_GAP} 一半应容纳焦点放大溢出 $overflow", ContinuousRecipeGrid.COLUMN_GAP / 2f >= overflow)
        val grid = src("ui/ContinuousRecipeGrid.kt")
        assertTrue("网格卡片菜名走 NAME_SP", grid.contains("nameDesignSp = NAME_SP"))
        assertTrue("网格卡片 meta 走 SUBTITLE_SP（vc28 10 设计 sp）", grid.contains("subDesignSp = SUBTITLE_SP") && ContinuousRecipeGrid.SUBTITLE_SP == 10f)
        assertTrue("RecyclerView 裁剪到自身边界（滚动不盖 chips）", grid.contains("recyclerView.clipChildren = true"))
        assertTrue("网格内边距走常量", grid.contains("recyclerView.setPadding("))
        // P0-4：网格随列宽自适应、无空洞（分类 / 收藏 / 最近共用同一网格与卡片）
        assertTrue("卡片宽 MATCH_PARENT，吃满列宽", grid.contains("ViewGroup.LayoutParams.MATCH_PARENT"))
        // vc21：取消焦点放大后回到正常网格间距 —— 不再用「对称半列距」做 1.04 溢出补偿（列 12 / 行 12 设计 dp）
        assertEquals("网格列距 12 设计 dp（8–16 正常区间）", 12f, ContinuousRecipeGrid.COLUMN_GAP)
        assertEquals("网格行距 12 设计 dp（8–16 正常区间）", 12f, ContinuousRecipeGrid.ROW_GAP)
        assertTrue(
            "列距 / 行距落在正常区间 8–16 设计 dp",
            ContinuousRecipeGrid.COLUMN_GAP in 8f..16f && ContinuousRecipeGrid.ROW_GAP in 8f..16f,
        )
        assertEquals("网格顶部不再为放大留 padding", 0f, ContinuousRecipeGrid.GRID_PAD_TOP_DP)
        assertFalse(
            "不再有对称半列距 half 补偿",
            grid.contains("val half = UiScale.dp(COLUMN_GAP / 2f)") || grid.contains("outRect.set(half"),
        )
        assertTrue(
            "列偏移按 1/4 gap 递增（等宽列 + 首末列贴内容边；vc32 G-05 改为按实例列数 cols 算）",
            grid.contains("val cols = columns") &&
                grid.contains("val left = gap * col / cols") && grid.contains("val right = gap * (cols - 1 - col) / cols"),
        )
        assertTrue(
            "行距走 outRect 底部：outRect.set(left, 0, right, UiScale.dp(ROW_GAP))",
            grid.contains("outRect.set(left, 0, right, UiScale.dp(ROW_GAP))"),
        )
        val normalizedGrid = grid.replace(Regex("\\s+"), " ")
        assertTrue(
            "网格左右不留 padding（首末列贴内容边），顶部 0 / 底部 8",
            normalizedGrid.contains("recyclerView.setPadding( 0, UiScale.dp(GRID_PAD_TOP_DP), 0, UiScale.dp(GRID_PAD_BOTTOM_DP), )"),
        )
    }

    @Test
    fun surfacesAndColorsBuildClearHierarchy() {
        val colors = File(appMain, "res/values/colors.xml").readText(Charsets.UTF_8)
        fun brightness(name: String): Int {
            // 兼容 #RRGGBB 与 #AARRGGBB（8 位取后 6 位 RGB）：深浅主题的 token 值由视觉底座统一决定
            val match = Regex("<color name=\"$name\">#([0-9A-Fa-f]{6,8})</color>").find(colors)
            assertTrue("colors.xml 缺少 $name", match != null)
            var hex = match!!.groupValues[1]
            if (hex.length == 8) hex = hex.substring(2)
            val rgb = hex.toInt(16)
            val r = (rgb shr 16) and 0xFF
            val g = (rgb shr 8) and 0xFF
            val b = rgb and 0xFF
            return (r * 299 + g * 587 + b * 114) / 1000
        }
        // 底色 / 三级卡面：token 必须齐且两两可区分（深色暖调与浅色暖白主题都成立）
        val bg0 = brightness("bg_0")
        val card0 = brightness("card_0")
        val card1 = brightness("card_1")
        val card2 = brightness("card_2")
        assertTrue("bg_0($bg0) 与 card_0($card0) 必须可区分，卡片才立得住", bg0 != card0)
        assertTrue(
            "card_0($card0) / card_1($card1) / card_2($card2) 三级卡面必须互不相同",
            setOf(card0, card1, card2).size == 3,
        )
        // 文字三级：与底色的亮度差逐级递减（t_1 反差最强 → t_2 → t_3 最弱；深 / 浅主题通用）
        val t1 = brightness("t_1")
        val t2 = brightness("t_2")
        val t3 = brightness("t_3")
        val d1 = kotlin.math.abs(t1 - bg0)
        val d2 = kotlin.math.abs(t2 - bg0)
        val d3 = kotlin.math.abs(t3 - bg0)
        assertTrue("t_1($t1) 与底色($bg0) 的反差 $d1 应大于 t_2 的 $d2", d1 > d2)
        assertTrue("t_2($t2) 与底色($bg0) 的反差 $d2 应大于 t_3 的 $d3", d2 > d3)
        // 两档描边 + 焦点环 token 必须存在（line_1 弱 / line_2 强 / ring 焦点）
        for (token in listOf("line_1", "line_2", "ring")) {
            assertTrue(
                "colors.xml 应有 $token token",
                Regex("<color name=\"$token\">#[0-9A-Fa-f]{6,8}</color>").containsMatchIn(colors),
            )
        }
        // 同屏一个焦点环：FocusableCardView 的环走 ring token，且只在 isFocused 时绘制
        val focusable = src("ui/FocusableCardView.kt")
        assertTrue("焦点环走 R.color.ring", focusable.contains("context.color(R.color.ring)"))
        assertTrue("焦点环只在 isFocused 时绘制（同屏只有它带环）", focusable.contains("if (!drawFocusRing || !isFocused) return"))
        // 卡片圆角 / 底板统一走公共工厂（vc28：纸卡 card 4 设计 dp 圆角、双线 doubleRuleH）
        val surfaces = src("ui/TvSurfaces.kt")
        assertTrue("TvSurfaces.card 签名（vc28 默认圆角 4 设计 dp）", surfaces.contains("fun card(context: Context, radiusDesign: Float = 4f): Drawable"))
        assertTrue("TvSurfaces 双线 helper（doubleRuleH / doubleRuleV）", surfaces.contains("fun doubleRuleH(context: Context): Drawable") && surfaces.contains("fun doubleRuleV(context: Context): Drawable"))
        assertTrue("设置页分组走 TvSurfaces.doubleRuleH", src("SettingsActivity.kt").contains("TvSurfaces.doubleRuleH(this@SettingsActivity)"))
        assertTrue("收藏 / 最近页栏头走 TvSurfaces.doubleRuleH", src("CollectionActivity.kt").contains("TvSurfaces.doubleRuleH(this@CollectionActivity)"))
        assertFalse("设置页不再用旧纸卡 TvSurfaces.card(this@SettingsActivity, 13f)", src("SettingsActivity.kt").contains("TvSurfaces.card(this@SettingsActivity, 13f)"))
    }

    private fun appMainDir(): File {
        val candidates = listOf(
            File("src/main"),
            File("app/src/main"),
            File(System.getProperty("user.dir") ?: ".", "src/main"),
            File(System.getProperty("user.dir") ?: ".", "app/src/main"),
        )
        return candidates.firstOrNull { File(it, "AndroidManifest.xml").isFile }
            ?: error("找不到 app/src/main（cwd=${System.getProperty("user.dir")}）")
    }
}
