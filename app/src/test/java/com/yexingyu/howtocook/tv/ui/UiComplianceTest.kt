package com.yexingyu.howtocook.tv.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * W4（0.2.9）UI 整改护栏单测（不渲染界面，直接核对源码 / 资源 / 常量）：
 * - P0：顶栏不再重复「推荐/分类/收藏/最近」Tab；全工程无内部设计标签（方向 A/B/C、1920×1080）；
 * - P1：7 屏统一安全区（顶部 27 / 左右 48 设计 dp）与底部余量（提示条 28 + 10 = 38 设计 dp）；
 * - P1：分类侧栏不再有「其他」组重复全局导航；设置页 5 分组 + loading / 禁用 / 上次检查 / 重试；
 * - P1/P2：搜索页语义（输入条归结果区、键盘无行尾热门词 / 阶梯对称居中、无 T9 / 食材入口）、空态文案、资源清理、卡片副信息；
 * - 回归：0.2.8 面板 / 深链（catalog / 全部菜谱）未被 W4 改回。
 */
class UiComplianceTest {

    private val appMain: File = appMainDir()
    private val kotlinRoot: File = File(appMain, "java")
    private val resRoot: File = File(appMain, "res")
    private val tvRoot: File = File(kotlinRoot, "com/yexingyu/howtocook/tv")

    private val mainKotlin: List<File> =
        kotlinRoot.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
    private val mainRes: List<File> =
        resRoot.walkTopDown().filter { it.isFile && it.extension == "xml" }.toList()

    private fun src(name: String): String = File(tvRoot, name).readText(Charsets.UTF_8)

    @Test
    fun noInternalDesignLabelsAnywhereInMain() {
        val regex = Regex("方向 ?[ABC]|1920[×xX]1080")
        val hits = ArrayList<String>()
        for (file in mainKotlin + mainRes) {
            // 只看代码 / 资源正文（KDoc / 注释里的尺寸口径说明不算内部设计标签）
            val text = if (file.extension == "kt") codeOnly(file.readText(Charsets.UTF_8)) else file.readText(Charsets.UTF_8)
            text.lineSequence().forEachIndexed { index, line ->
                if (regex.containsMatchIn(line)) hits += "${file.name}:${index + 1}: ${line.trim()}"
            }
        }
        assertTrue("不得出现内部设计标签（方向 A/B/C、1920×1080）：\n${hits.joinToString("\n")}", hits.isEmpty())
    }

    @Test
    fun mainTopBarHasNoDuplicateNavigationTabs() {
        val main = src("MainActivity.kt")
        assertFalse("顶栏不应再有 recommendTab", main.contains("recommendTab"))
        assertFalse("顶栏不应再有 tabSpecs", main.contains("tabSpecs"))
        // v0.5.1：取消左侧导航栏，改用 WA 的 TopNavBar 顶栏（品牌 + 推荐/分类/收藏/最近/搜索 + 时间/离线/齿轮）
        assertFalse("不应再有旧左侧导航栏（buildRail / railItem）", main.contains("private fun buildRail()") || main.contains("private fun railItem("))
        assertTrue("首页通过 attachTopNav 接入 TopNavBar", main.contains("attachTopNav(") && main.contains("import com.yexingyu.howtocook.tv.ui.TopNavBar"))
        assertTrue("顶栏 tab 选中回调走 onNavTabSelected", main.contains("onSelect = { tab -> onNavTabSelected(tab) }"))
        assertTrue("5 个 tab 各自路由到对应页面", main.contains("TopNavTab.CATALOG -> startActivity(CatalogActivity.intent(this, null))") &&
            main.contains("TopNavTab.SEARCH -> startActivity(SearchActivity.intent(this, query = null))"))
        assertFalse("顶栏不应再有 setOfflineCount", main.contains("setOfflineCount("))
        assertTrue("齿轮设置进 SettingsActivity", main.contains("onSettings = { startActivity(Intent(this, SettingsActivity::class.java)) }"))
    }

    @Test
    fun catalogTopNavAndCategoryChipsReplaceSidebar() {
        val catalog = src("CatalogActivity.kt")
        assertFalse("v0.5.1：分类页不再有左侧大分类栏", catalog.contains("sidebarItem("))
        assertFalse(catalog.contains("SIDEBAR_WIDTH_DP"))
        assertFalse(catalog.contains("sectionLabel("))
        assertTrue("v0.5.1：分类页接公共顶栏并高亮「分类」", catalog.contains("attachTopNav(") && catalog.contains("currentTab = TopNavTab.CATALOG"))
        // vc28 宋韵食帖：左列 10 个分类磁贴（CatalogChips.CATEGORY_ORDER + ic_cat_* 水彩图标）+ 右列筛选 chips（带命中数）
        assertTrue("左列 10 个分类磁贴（buildCategoryTiles + CatalogChips 磁贴序）",
            catalog.contains("buildCategoryTiles()") && catalog.contains("CatalogChips.CATEGORY_ORDER"))
        assertTrue("筛选 chips 带当前分类命中数", catalog.contains("filterChips") && catalog.contains("chipCounts"))
        assertTrue("分类磁贴带 10 个水彩分类图标（ic_cat_）", catalog.contains("ic_cat_"))
    }


    @Test
    fun sharedSafeAreaAndBottomMarginConstantsAndUsage() {
        assertEquals(27f, TvActivity.CONTENT_BOTTOM_MARGIN_DP)
        assertEquals(27f, TvActivity.SAFE_TOP_DP)
        assertEquals(48f, TvActivity.SAFE_SIDE_DP)
        // 底边距与顶安全区对称（54px @1080p，vc58 移除底部提示条后回收 11dp）
        assertEquals(TvActivity.SAFE_TOP_DP, TvActivity.CONTENT_BOTTOM_MARGIN_DP)

        val screens = listOf(
            "MainActivity.kt",
            "CatalogActivity.kt",
            "CollectionActivity.kt",
            "DetailActivity.kt",
            "SearchActivity.kt",
            "SettingsActivity.kt",
        )
        for (name in screens) {
            val text = src(name)
            assertFalse("$name 不应再用旧底部边距 bottom = 28f", text.contains("bottom = 28f"))
            assertTrue("$name 应使用 TvActivity.CONTENT_BOTTOM_MARGIN_DP", text.contains("TvActivity.CONTENT_BOTTOM_MARGIN_DP"))
        }
        // 其它页面（尚未接顶栏导航）仍用 TvActivity.SAFE_*；首页已改顶栏导航（内容从 TopNavBar.CONTENT_TOP_DP 起）
        for (name in screens.drop(1)) {
            assertTrue("$name 应使用 TvActivity.SAFE_TOP_DP", src(name).contains("TvActivity.SAFE_TOP_DP"))
        }
        val main = src("MainActivity.kt")
        assertTrue("首页内容从顶栏下方起（TopNavBar.CONTENT_TOP_DP）", main.contains("topMargin = dp(TopNavBar.CONTENT_TOP_DP)"))
        assertTrue("首页左右内容边距走 HomeContent.CONTENT_SIDE_PAD_DP（80px = 40 设计 dp）", main.contains("HomeContent.CONTENT_SIDE_PAD_DP"))
        assertEquals(40f, com.yexingyu.howtocook.tv.ui.HomeContent.CONTENT_SIDE_PAD_DP)
    }

    @Test
    fun settingsPageIsGroupedWithLoadingAndRetryStates() {
        val settings = src("SettingsActivity.kt")
        // vc25：操作者要求删除整张「关于与许可」卡片 → 设置页 4 个分组
        for (group in listOf("应用信息", "数据包", "更新", "存储")) {
            assertTrue("设置页缺少分组「$group」", settings.contains("panel(\"$group\")"))
        }
        assertFalse("vc25：设置页不再有「关于与许可」分组面板", settings.contains("panel(\"关于与许可\")"))
        assertTrue("检查更新应有 spinner", settings.contains("ProgressBar(this)"))
        assertTrue(
            "检查更新进行中应置灰且不可点击但保留焦点（vc32 G-11：不再 isEnabled=false 把焦点弹到回滚）",
            settings.contains("checkUpdateBtn.isClickable = !packBusy") &&
                settings.contains("checkUpdateBtn.isFocusable = true") &&
                !settings.contains("checkUpdateBtn.isEnabled = !packBusy"),
        )
        assertTrue("应有上次检查时间", settings.contains("上次检查"))
        assertTrue("失败后按钮应显示重试", settings.contains("\"重试\""))
        assertTrue("应调用手动检查", settings.contains("checkManually("))
        assertTrue("应尝试/捕获后复位 busy（finally）", settings.contains("finally"))
        assertTrue("应保留回滚到内置包", settings.contains("回滚到内置数据包") && settings.contains("rollbackToBuiltinPack()"))
        assertTrue("应保留清空最近 / 收藏", settings.contains("清空最近观看") && settings.contains("清空收藏"))
        assertTrue("初始焦点应落在检查菜单更新", settings.contains("checkUpdateBtn.post { if (currentFocus == null) checkUpdateBtn.requestFocus() }"))
        // 去开发术语：不出现 versionCode / 包名 / builtin-v1 / 原子写入 / 返回首页 / 本地 JSON
        for (banned in listOf("versionCode", "包名", "builtin-v1", "原子写入", "返回首页", "本地 JSON")) {
            assertFalse("设置页不应出现开发术语「$banned」", settings.contains(banned))
        }
    }

    @Test
    fun searchPageNoLegacyInputsAndNoIngredientEntry() {
        val qaRegex = Regex("常用食材|按食材|搜索.*食材|T9|九宫格")
        val hits = ArrayList<String>()
        for (file in mainKotlin + mainRes) {
            if (file.name == "PanelLayout.kt") continue
            file.readText(Charsets.UTF_8).lineSequence().forEachIndexed { index, line ->
                if (qaRegex.containsMatchIn(line)) hits += "${file.name}:${index + 1}: ${line.trim()}"
            }
        }
        assertTrue("UI 层不得出现食材推荐 / T9 / 九宫格入口或字样：\n${hits.joinToString("\n")}", hits.isEmpty())
        // vc68 Quick Win：PanelLayout 面板搜索行文案改为直接断言公开常量，不再迫使源码拆字符串拼接绕正则
        assertEquals("寻味 · 搜索菜谱或食材", com.yexingyu.howtocook.tv.logic.PanelLayout.SEARCH_TITLE)
        assertEquals("寻味：搜索菜谱或食材", com.yexingyu.howtocook.tv.logic.PanelLayout.SEARCH_LABEL)

        val search = src("SearchActivity.kt")
        assertTrue("result sub 统一用 RecipeFilters.cardSubtitle", search.contains("RecipeFilters.cardSubtitle(hit.recipe)"))
        assertTrue("BACK 区域判定走纯函数 SearchBackPolicy.zoneFor", search.contains("SearchBackPolicy.zoneFor("))
        // v0.3.1：删除键盘行尾热门词 chips（干净 0 残留）；键盘改「阶梯对称式」居中（QwertyLayout 纯函数）
        assertFalse("SearchActivity 不应再有 tailChip", search.contains("tailChip"))
        assertFalse("SearchActivity 不应再有 TailChip", search.contains("TailChip"))
        assertFalse("SearchActivity 不应再有 tailCounts", search.contains("tailCounts"))
        assertFalse("SearchActivity 不应再有 chipsHolder", search.contains("chipsHolder"))
        assertTrue("键盘容器水平居中（每行以屏幕中心线为轴）", search.contains("gravity = Gravity.CENTER_HORIZONTAL"))
        assertTrue("键盘几何走 QwertyLayout", search.contains("QwertyLayout.keyWidthDp(key, rowIndex)"))
        // v0.4.0：顶部「候选：……」摘要行已整体删除（与结果列表重复、又挤占结果区高度）；命中数仍保留在顶栏右侧
        assertFalse("SearchActivity 不应再有顶部候选摘要行", search.contains("候选："))
        assertFalse("SearchActivity 不应再有 candidateText", search.contains("candidateText"))
        assertFalse("SearchActivity 不应再有 buildCandidateLine", search.contains("buildCandidateLine"))
        assertTrue("顶栏右侧保留「命中 N 道」", search.contains("\"命中 \${currentHits.size} 道\""))
        assertTrue("结果行继续标注命中方式（首字母 / 全拼 / 精确 等）", search.contains("SearchQueries.matchLabel(hit)"))
    }

    /**
     * 搜索页「结果 / 键盘重合」修复护栏（源码级，不渲染界面）：
     * - 结果区（resultsScroll）**仅本页**严格裁剪：vc20 起 clipChildren=true + clipToPadding=false
     *   （clip 盒 = 整个结果区，底部 31 设计 dp padding 只作滚动余量、不再扣出裁剪盒把聚焦行切掉；
     *   全局 FocusableScrollView 默认 false 不动）；结果区下方由键盘停靠区不透明底色 kb_bg 盖住；
     * - 聚焦结果行后 `ensureResultRowVisible` 按真实可视区校正滚动；
     * - 键盘区包在贴底的停靠区里：通栏不透明底色（kb_bg）+ 顶部细分隔线 → 视觉彻底分层；
     * - 纵向三段：顶栏固定 → resultsScroll weight=1 → 键盘停靠区 wrap_content；不再有「候选：」摘要行。
     */
    @Test
    fun searchResultAreaClipIsolatedFromKeyboard() {
        val search = src("SearchActivity.kt")
        // 结果区严格裁剪（本页单独设置）：vc20 起 clipChildren = true + clipToPadding = false ——
        // clip 盒 = 整个结果区（顶 = 结果区顶、底 = 键盘 dock 顶）；底部 RESULT_BOTTOM_GAP_DP(31) 只作滚动余量、
        // 不再被 clipToPadding=true 扣出裁剪盒（否则聚焦行底落进 padding 区被切）；
        // 结果区下方由键盘停靠区不透明底色（kb_bg）盖住，滚动内容不会透到键盘上 → 隔离仍成立。
        assertTrue("resultsScroll 必须 clipChildren = true（裁到结果区边界）", search.contains("clipChildren = true"))
        assertTrue("resultsScroll 必须 clipToPadding = false（vc20：31 设计 dp 底部 padding 不进裁剪盒）", search.contains("clipToPadding = false"))
        assertFalse(
            "resultsScroll 不再用 clipToPadding = true（会把底部 31 设计 dp padding 扣出裁剪盒、切掉聚焦行）",
            Regex("resultsScroll = FocusableScrollView\\(this\\)\\.apply \\{[\\s\\S]{0,600}?clipToPadding = true").containsMatchIn(search),
        )
        assertTrue(
            "clipChildren = true 与 clipToPadding = false 都在 resultsScroll 的 apply 块内（仅本页生效）",
            Regex("resultsScroll = FocusableScrollView\\(this\\)\\.apply \\{[\\s\\S]{0,600}?clipChildren = true[\\s\\S]{0,200}?clipToPadding = false")
                .containsMatchIn(search),
        )
        assertTrue("聚焦结果行后按真实可视区校正滚动（ensureResultRowVisible）",
            search.contains("private fun ensureResultRowVisible(") && search.contains("row.post { ensureResultRowVisible(row) }"))
        // 底部留白：0.4.0 为 14，0.5.0 视觉改版按 proposal §3.3 调到 31 设计 dp（4 行整行对齐）
        val gap = Regex("const val RESULT_BOTTOM_GAP_DP = ([0-9.]+)f").find(search)?.groupValues?.get(1)?.toFloatOrNull()
        assertTrue("结果区底部留白应在 14–31 设计 dp 之间（0.5.0 设计值 31），实际=$gap", gap != null && gap >= 14f && gap <= 31f)
        // vc21b：全站取消焦点放大后左右 20 设计 dp 放大 halo 已退掉 → resultsScroll 左右回到正常 2 设计 dp 边距
        assertTrue("结果区左右 padding 回到正常 2 设计 dp（vc21b 无放大 halo）",
            search.contains("setDesignPadding(2f, RESULT_TOP_PAD_DP, 2f, RESULT_BOTTOM_GAP_DP)"))
        assertFalse("不再有 RESULT_SIDE_PAD_DP 放大 halo（vc21b 已删除）", search.contains("RESULT_SIDE_PAD_DP"))
        val focusScrollMargin = Regex("const val FOCUS_SCROLL_MARGIN_DP = ([0-9.]+)f").find(search)?.groupValues?.get(1)?.toFloatOrNull()
        assertTrue("聚焦滚动安全边距 FOCUS_SCROLL_MARGIN_DP = 4 设计 dp，实际=$focusScrollMargin", focusScrollMargin != null && focusScrollMargin == 4f)
        val hotRowInset = Regex("const val HOT_ROW_INSET_DP = ([0-9.]+)f").find(search)?.groupValues?.get(1)?.toFloatOrNull()
        assertTrue("热门 chip 行左右内边距 HOT_ROW_INSET_DP = 0，实际=$hotRowInset", hotRowInset != null && hotRowInset == 0f)
        // 键盘停靠区：不透明底色（B 主题 `kb_bg`，旧名 bg_sunken 同值）+ 顶部细分隔线（`line_1`，旧名 outline 同值）
        assertTrue(
            "键盘停靠区不透明底色（kb_bg / bg_sunken）",
            search.contains("setBackgroundColor(color(R.color.kb_bg))") || search.contains("setBackgroundColor(color(R.color.bg_sunken))"),
        )
        assertTrue(
            "分隔线用 line_1 / outline 细线",
            search.contains("View(this).apply { setBackgroundColor(color(R.color.line_1)) }") ||
                search.contains("View(this).apply { setBackgroundColor(color(R.color.outline)) }"),
        )
        assertTrue("键盘面板包在停靠区里", search.contains("keyboardDock.addView(") && search.contains("keyboardPanel"))
        // 纵向三段：结果区 weight=1、键盘停靠区 wrap_content 贴底
        assertTrue("结果区 weight=1 撑满上方", search.contains("linearParams(\n                height = 0,") || search.contains("apply { weight = 1f }"))
        // 全局 FocusableScrollView 不得被子页改动（默认 clipChildren=false / clipToPadding=false 保持）
        val scroll = File(File(kotlinRoot, "com/yexingyu/howtocook/tv/ui"), "FocusableScrollView.kt").readText(Charsets.UTF_8)
        assertTrue("FocusableScrollView 全局默认仍为 clipToPadding = false", scroll.contains("clipToPadding = false"))
        assertTrue("FocusableScrollView 全局默认仍为 clipChildren = false", scroll.contains("clipChildren = false"))
    }

    /**
     * 0.5.1 布局改版后的首页护栏（源码级）：顶栏导航 + 三区结构不变 + 不新增模块。
     * 具体像素 / 尺寸数值由 WB 维护的 HomeContentTest 钉住，本测试只守在 WA 全局层关心的结构点。
     */
    @Test
    fun homeFollowsV040Design() {
        val main = src("MainActivity.kt")
        val home = src("ui/HomeContent.kt")
        // 顶栏导航（WA TopNavBar）替代左栏
        assertTrue("首页走 TopNavBar.attachTopNav", main.contains("attachTopNav("))
        assertTrue("TopNav 当前页 = 推荐", main.contains("currentTab = TopNavTab.RECOMMEND"))
        // 三区结构：① Hero + 一桌菜 ② 按场景找（5 个内容行） ③ 今日小技巧
        assertTrue("Hero 主按钮「看做法」/ 次按钮「换一道」", main.contains("\"看做法\"") && main.contains("\"换一道\""))
        assertTrue("一键进详情", main.contains("heroDetailBtn.setOnClickListener { openDetail("))
        assertTrue("一桌菜走 TableComboPicker.pick", main.contains("TableComboPicker.pick("))
        assertTrue("按场景找走 HomeContent.scenes()", main.contains("HomeContent.scenes()") && main.contains("buildSceneRows()"))
        for (token in listOf("30 分钟内", "新手友好", "空气炸锅", "早餐", "汤与粥")) {
            assertTrue("场景入口应有「$token」", home.contains("\"$token\""))
        }
        assertFalse("按场景找不再有「一桌菜」入口", home.contains("SCENE_TABLE"))
        assertTrue("今日小技巧走 TipOfDay.pickToday → TipActivity", main.contains("TipOfDay.pickToday(repo.tips())") && main.contains("TipActivity.intent("))
        // 只做减法：不补新模块
        assertFalse("首页不再有进度读取", main.contains("inProgressRecents"))
        assertFalse("首页不再有进度卡常量", main.contains("MAX_CONTINUE_CARDS"))
        assertFalse("不再有「开始做饭 / 继续做饭」入口", main.contains("开始做饭") || main.contains("继续做饭"))
        // 字号下限：正文 ≥ 12.5 设计 sp、辅助 ≥ 10.5；无 9–9.5 设计 sp
        assertFalse("MainActivity 不再出现 9.5 设计 sp", main.contains("9.5f"))
        assertFalse("MainActivity 不再有 9 设计 sp 的 textView", Regex("textView\\([^\\n]*,\\s*9f").containsMatchIn(main))
    }

    @Test
    fun emptyStatesCopyAndCardMetaCleanup() {
        val main = src("MainActivity.kt")
        assertTrue("空数据包 Hero 兜底保留", main.contains("bindEmptyHero()") && main.contains("暂无菜谱"))
        assertTrue("小技巧缺省文案", main.contains("暂无小技巧"))
        val detail = src("DetailActivity.kt")
        assertTrue(detail.contains("找不到这道菜谱 · 按 BACK 返回"))
        val collection = src("CollectionActivity.kt")
        assertFalse("vc44 UI-010 已移除清空按钮", collection.contains("clearBtn"))
        assertTrue("空态隐藏 MENU 清空提示", collection.contains("clearHintView.visibility = if (CollectionMenuClear.shouldShowHint(hasItems)) View.VISIBLE else View.GONE"))

        val card = File(File(kotlinRoot, "com/yexingyu/howtocook/tv/ui"), "RecipeCardView.kt").readText(Charsets.UTF_8)
        assertTrue(
            "卡片辅助信息用暖褐文字色（vc28 A：t_3 #8B7564；旧值 t_2 / on_surface_variant 兼容）",
            card.contains("subView = context.textView(\"\", subDesignSp, context.color(R.color.t_3))") ||
                card.contains("subView = context.textView(\"\", subDesignSp, context.color(R.color.t_2))") ||
                card.contains("subView = context.textView(\"\", subDesignSp, context.color(R.color.on_surface_variant))"),
        )
    }

    @Test
    fun unusedResourcesRemovedAndNoDimenOrIntegerRefs() {
        assertFalse("dimens.xml 应已删除（未使用）", File(resRoot, "values/dimens.xml").exists())
        assertFalse("integers.xml 应已删除（未使用）", File(resRoot, "values/integers.xml").exists())
        val strings = File(resRoot, "values/strings.xml").readText(Charsets.UTF_8)
        for (removed in listOf("main_brand", "main_tagline", "main_status_loaded")) {
            assertFalse("strings.xml 不应再有未使用的 $removed", strings.contains(removed))
        }
        assertTrue(strings.contains("main_status_loading"))
        assertTrue(strings.contains("main_status_failed"))
        for (file in mainKotlin) {
            val text = file.readText(Charsets.UTF_8)
            assertFalse("${file.name} 不应引用 R.dimen", text.contains("R.dimen."))
            assertFalse("${file.name} 不应引用 R.integer", text.contains("R.integer."))
        }
    }

    @Test
    fun bottomHintBarFullyRemovedAcrossAllPages() {
        for (file in mainKotlin) {
            val text = codeOnly(file.readText(Charsets.UTF_8))
            assertFalse("${file.name} 不得再残留 HintBarView / addHintBar", text.contains("HintBarView") || text.contains("addHintBar("))
            assertFalse("${file.name} 不得再残留 HintBarSpec", text.contains("HintBarSpec"))
        }
        assertFalse("HintBarView.kt 应已删除", File(tvRoot, "ui/HintBarView.kt").exists())
        assertFalse("HintBarSpec.kt 应已删除", File(tvRoot, "ui/HintBarSpec.kt").exists())
    }

    @Test
    fun panelAndDeepLinksFrom028ArePreserved() {
        assertTrue(src("logic/DeepLinks.kt").contains("ACTION_CATALOG = \"howtocooktv://catalog\""))
        assertTrue(src("logic/PanelSnapshot.kt").contains("\"全部菜谱\""))
        assertTrue(src("logic/PanelSnapshot.kt").contains("\"catalog\""))
        assertFalse(src("logic/PanelSnapshot.kt").contains("按食材"))
        // 版本：v0.5.0-dev / vc17（v0.5.1 §9 反馈修复）
        val gradle = File(appMain.parentFile?.parentFile, "build.gradle.kts").readText(Charsets.UTF_8)
        assertTrue(gradle.contains("versionCode = 68"))
        assertTrue(gradle.contains("versionName = \"0.5.1\""))
        val uiKt = src("ui/Ui.kt")
        assertFalse("Ui.kt Context.textView 不得使用 sans-serif-medium + Typeface.BOLD 合成加粗", uiKt.contains("Typeface.create(\"sans-serif-medium\", if (bold)"))
        assertTrue("Ui.kt Context.textView 使用原生 bold 字重", uiKt.contains("Typeface.create(\"sans-serif\", Typeface.BOLD)"))
    }

    /**
     * 0.5.0 整改① 硬护栏：整套「做饭模式」已删除——
     * 1) 文件不存在（CookActivity / CookSpeech / TvTimerRingView / TvProgressBar / CookingSteps）；
     * 2) Manifest 不再注册 CookActivity；
     * 3) 主代码 / 资源 / 可见文案里 `CookActivity|开始做饭|继续做饭|计时|语音朗读|CookSpeech|TvTimerRingView|cookingProgress` 零残留；
     * 4) 首页 / 详情 / 最近观看 / 设置 无进度入口；GHCP 九卡第 3 张是「早餐」分类卡；深链解析层保留兼容。
     */
    @Test
    fun cookingModeFullyRemovedFromMain() {
        val tv = "com/yexingyu/howtocook/tv"
        for (gone in listOf(
            "$tv/CookActivity.kt",
            "$tv/logic/CookSpeech.kt",
            "$tv/ui/TvTimerRingView.kt",
            "$tv/ui/TvProgressBar.kt",
            "$tv/logic/CookingSteps.kt",
        )) {
            assertFalse("$gone 应已删除", File(kotlinRoot, gone).exists())
        }
        val manifest = File(appMain, "AndroidManifest.xml").readText(Charsets.UTF_8)
        assertFalse("Manifest 不应再注册 CookActivity", manifest.contains("CookActivity"))

        val banned = Regex("CookActivity|开始做饭|继续做饭|计时|语音朗读|屏幕常亮|CookSpeech|TvTimerRingView|cookingProgress")
        val hits = ArrayList<String>()
        for (file in mainKotlin + mainRes) {
            file.readText(Charsets.UTF_8).lineSequence().forEachIndexed { index, line ->
                if (banned.containsMatchIn(line)) hits += "${file.name}:${index + 1}: ${line.trim()}"
            }
        }
        assertTrue("主代码 / 资源不得残留做饭模式关键词：\n${hits.joinToString("\n")}", hits.isEmpty())

        // 首页：Hero 主按钮「看做法」；无进度行 / 无进度读取
        val main = src("MainActivity.kt")
        assertTrue(main.contains("\"看做法\""))
        assertFalse(main.contains("\"查看做法\""))
        assertFalse(main.contains("inProgressRecents"))
        assertFalse(main.contains("MAX_CONTINUE_CARDS"))
        // 详情页：无做饭入口，主按钮改为「加入今晚菜单」（默认焦点），正文只有「原料（含份量）」+「操作步骤」两块
        val detail = src("DetailActivity.kt")
        assertFalse(detail.contains("CookActivity"))
        assertTrue(
            "详情主按钮「加入今晚菜单」（vc28：buildActionPill(..., primary = true) = 墨底主按钮 28dp / 圆角 4dp）",
            detail.contains("tonightBtn = buildActionPill(DetailContent.tonightLabel(false), primary = true)") &&
                (detail.contains("Widgets.primaryPill(") || detail.contains("TvSurfaces.primaryButtonStates(")),
        )
        assertTrue(detail.contains("tonightBtn.post { if (!tonightBtn.isFocused) tonightBtn.requestFocus() }"))
        val sections = src("ui/DetailSections.kt")
        assertTrue("详情页仍渲染全部操作步骤", sections.contains("flat.forEach { step ->") && sections.contains("recipe.steps.flat"))
        assertTrue("详情页仍显示原料 / 工具 / 附加内容", sections.contains("\"必备原料\"") && sections.contains("\"附加内容\""))
        assertFalse("不再显示独立的「计算」大段", sections.contains("\"计算\""))
        assertTrue("原料栏头 = 朱砂序号壹 + 宋体 600「必备原料」+ 右侧份量（ingredientsAux）",
            sections.contains("columnHead(context, DetailContent.ORDINAL_ONE, \"必备原料\", DetailContent.ingredientsAux(recipe))") &&
                sections.contains("DetailContent.ORDINAL_ONE"),
        )
        assertTrue("用量并入原料块（DetailContent.amountEntries）", sections.contains("DetailContent.amountEntries(recipe)"))
        // vc20d（操作者新要求）：详情页删除底部「小技巧：xxx ›」整行 —— 入口 / 焦点节点 / TipActivity 跳转全部移除；
        // 菜谱原文的「附加内容」保留；首页「今日小技巧」+ TipActivity 不动（见上方 homeFollowsV040Design 断言）。
        assertFalse("详情栏不再渲染底部小技巧行（无 tipLine / tipView / tipSummary）",
            sections.contains("tipLine") || sections.contains("tipView") || sections.contains("tipSummary"),
        )
        for (detailFile in listOf("DetailActivity.kt", "ui/DetailSections.kt", "ui/DetailContent.kt")) {
            val text = src(detailFile)
            assertFalse("$detailFile 不应再有详情小技巧入口 / TipActivity 跳转 / 「小技巧：」文案",
                text.contains("TipActivity") || text.contains("tipLine") || text.contains("小技巧："),
            )
        }
        assertTrue("右栏「附加内容」保留（DetailContent.noteItems + 朱砂方点小标题「附加内容」）",
            sections.contains("DetailContent.noteItems(recipe)") && sections.contains("subHead(context, \"附加内容\")"),
        )
        assertTrue("右栏「步骤区」焦点锚点保留（rightColumn + stepsAnchor）",
            sections.contains("fun rightColumn(") && sections.contains("stepsAnchor") && detail.contains("stepsAnchor = right.stepsAnchor"),
        )
        assertFalse("左栏不再有小技巧栏", sections.contains("DetailLeftColumn"))
        // 两栏整栏焦点环（vc20d/UI-003）：焦点在原料栏 / 步骤栏 → FocusVisual.ringDrawable + paper_frame 淡底，画在滚动容器 overlay（不占布局不压字）
        assertTrue("两栏整栏焦点环走 DetailSections.columnFocusRing（FocusVisual.ringDrawable）",
            detail.contains("DetailSections.columnFocusRing(this)") && sections.contains("fun columnFocusRing(context: Context)") &&
                sections.contains("FocusVisual.ringDrawable("),
        )
        assertTrue("焦点栏淡底 / 普通底走 DetailSections.columnFocusedBackground / columnNormalBackground",
            detail.contains("DetailSections.columnFocusedBackground(this)") && detail.contains("DetailSections.columnNormalBackground(this)"),
        )
        assertTrue("焦点环画在滚动容器 overlayFocusRing（视口坐标，不占布局），失焦清空",
            detail.contains("overlayFocusRing = if (hasFocus) ring else null"),
        )
        // vc26（WC 改回两栏等高）：columns 占满剩余高度，左右滚动容器 MATCH_PARENT 高；卡片内层 root 用
        // isFillViewport = true 撑满视口 → 两卡 top / bottom 完全对齐、短内容左卡也撑到同高
        assertTrue("两栏等高：左栏 MATCH_PARENT 高（vc32 栏卡外壳）",
            detail.contains("columns.addView(leftCard, LinearLayout.LayoutParams(dp(LEFT_COLUMN_WIDTH_DP), ViewGroup.LayoutParams.MATCH_PARENT))"))
        assertTrue("两栏等高：右栏 weight=1 + MATCH_PARENT 高（vc32 栏卡外壳）",
            detail.contains("columns.addView(rightCard, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))"))
        assertTrue("滚动容器 isFillViewport = true（短内容卡片撑满同高）", detail.contains("isFillViewport = true"))
        assertTrue("步骤正文 12 设计 sp（vc28 STEP_SP）", sections.contains("private const val STEP_SP = 12f"))
        assertTrue("辅助文案 10 设计 sp（vc28 AUX_SP）", sections.contains("private const val AUX_SP = 10f"))
        // vc28 宋韵食帖详情（WC）：栏头 = 朱砂序号 壹/贰 + 竖杠 + serifSemiBold 标题 + 右侧 sans 辅助；
        // 栏头下横细双线走 TvSurfaces.doubleRuleH，两栏之间竖双线走 DetailSections.verticalDoubleRule；
        // 左栏底部引文 = 朱砂竖条 + ZCOOL 小楷（Fonts.tagline）+ 17dp seal_wei；标题行 seal_shi 保留
        assertTrue("右栏栏头 columnHead 贰「操作步骤」",
            sections.contains("columnHead(context, DetailContent.ORDINAL_TWO, \"操作步骤\", DetailContent.stepsAux(recipe))"))
        assertTrue("栏头下横细双线走 TvSurfaces.doubleRuleH（rule_strong + rule_soft）",
            sections.contains("TvSurfaces.doubleRuleH(") && sections.contains("private const val STEP_SP") &&
                !sections.contains("BODY_SP = 12.5f"))
        assertTrue("两栏之间竖双线 verticalDoubleRule 走 TvSurfaces.doubleRuleV",
            sections.contains("fun verticalDoubleRule(context: Context): View") &&
                sections.contains("TvSurfaces.doubleRuleV(") && detail.contains("DetailSections.verticalDoubleRule(this)"))
        assertTrue("左栏底部引文：朱砂竖条 + ZCOOL 小楷（Fonts.tagline）+ 17dp seal_wei",
            sections.contains("Fonts.tagline(") && sections.contains("R.drawable.seal_wei") && DetailSections.QUOTE_SEAL_DP == 17f)
        assertTrue("标题行印章 seal_shi 保留（DetailActivity）", detail.contains("R.drawable.seal_shi"))
        // 深链：解析层保留 continue / cook 兼容；路由不再进任何做饭页
        val deepLinks = src("logic/DeepLinks.kt")
        assertTrue(deepLinks.contains("\"continue\" -> DeepLinkRoute.Continue"))
        assertTrue(deepLinks.contains("\"cook\" -> params[\"id\"]"))
        // GHCP 九卡第 3 张 = 早餐分类卡（真实计数 + 分类深链 + 叠卡样式不变）
        val panel = src("logic/PanelSnapshot.kt")
        assertTrue(panel.contains("const val BREAKFAST_ID = \"breakfast\""))
        assertTrue(panel.contains("title = BREAKFAST_TITLE"))
        assertTrue(panel.contains("actionId = DeepLinks.categoryAction(BREAKFAST_ID)"))
        assertFalse(panel.contains("继续做饭"))
        assertFalse(panel.contains("ACTION_CONTINUE"))
    }

    /**
     * vc26 顶栏导航交互：**立即切换（去掉 500ms dwell，保留 vc22 用户按键门控 + 防重复）**——
     * 焦点因真实用户方向键（[TopNavBar.USER_KEY_WINDOW_MS] = 800ms 内 ACTION_DOWN DPAD_*）进入非当前 tab →
     * 下一帧 `post(switchRunnable)`（≈16ms，≤1 帧 coalesce 只取最后落点）**立即**调 onSelect 切页；
     * `switchInFlight` 防重复（onSelect 调用后本次页面 finish，忽略残余焦点事件）；
     * 任何焦点变化（tab 失焦 / 全局焦点离开顶栏）、任何按键 ACTION_DOWN、页面 pause、离窗都取消 pending；
     * 初始布局 / requestFocus / autoFocusCurrentTab / 无障碍 / 程序设焦不触发；currentTab == null（设置页）5 tab 无选中、
     * 不自动聚焦任何 tab、无真实用户按键不触发；tab == currentTab 不触发；点击 / OK 保留为兜底；
     * 切页用 switchTab（CLEAR_TOP + SINGLE_TOP + finish）防堆栈。
     */
    @Test
    fun leftRailSwitchesOnOkOrClickOnly() {
        val nav = src("ui/TopNavBar.kt")
        val main = src("MainActivity.kt")
        val tvActivity = src("ui/TvActivity.kt")
        // vc26：无 dwell —— SWITCH_DELAY_MS = 0，源码不再 postDelayed
        assertEquals(0L, TopNavBar.SWITCH_DELAY_MS)
        assertFalse("vc26：顶栏不再用 postDelayed dwell（焦点进入 tab 立即切页）", nav.contains("postDelayed("))
        assertFalse("vc26：不再有 TAB_DWELL_MS 常量", nav.contains("TAB_DWELL_MS"))
        assertTrue("立即触发走下一帧 post(switchRunnable)（≤1 帧 coalesce，只取最后落点）",
            nav.contains("private val switchRunnable = Runnable { fireSwitch() }") && nav.contains("post(switchRunnable)"))
        assertTrue("新焦点 / 离开 / 按键 / 离窗 removeCallbacks 取消 pending", nav.contains("removeCallbacks(switchRunnable)"))
        // 防重复触发：onSelect 前 switchInFlight = true；已 in-flight 的后续焦点事件忽略
        assertTrue("in-flight 防重复：switchInFlight 置位后忽略残余焦点事件",
            nav.contains("private var switchInFlight: Boolean = false") &&
                nav.contains("if (switchInFlight) return") &&
                Regex("switchInFlight = true\\s*\\n\\s*onSelect\\?\\.invoke\\(tab\\)").containsMatchIn(nav),
        )
        assertTrue("按键 / pause 时清 in-flight（onKeyDown → cancelAllDwell → switchInFlight = false）",
            nav.contains("bar.switchInFlight = false"))
        // 当前 tab 不触发（初始聚焦当前 tab / 当前页 tab 自身都不切页）
        assertTrue("scheduleSwitch：switchInFlight / tab == currentTab / hasRecentUserKey 三重门控",
            Regex("if \\(switchInFlight\\) return\\s*\\n\\s*if \\(tab == currentTab\\) return\\s*\\n\\s*if \\(!hasRecentUserKey\\(\\)\\) return\\s*\\n\\s*pendingSwitchTab = tab\\s*\\n\\s*post\\(switchRunnable\\)").containsMatchIn(nav),
        )
        assertTrue("fireSwitch 触发前再兜底（in-flight / 焦点 / 已附着 / currentTab / 用户按键窗口）",
            Regex("if \\(switchInFlight\\) return\\s*\\n\\s*val view = tabViews\\[tab\\] \\?: return\\s*\\n\\s*if \\(!view\\.isFocused \\|\\| !isAttachedToWindow\\) return\\s*\\n\\s*if \\(tab == currentTab\\) return\\s*\\n\\s*if \\(!hasRecentUserKey\\(\\)\\) return").containsMatchIn(nav),
        )
        assertTrue("切 tab / 离窗会取消 pending", nav.contains("override fun onDetachedFromWindow()") && nav.contains("cancelSwitch()"))
        // 焦点回调只排程立即切换，不直接调用 onSelect
        assertTrue("焦点获得走 scheduleSwitch、失去走 cancelSwitch，不直接调用 onSelect",
            Regex("installFocusScale\\(TvRadii\\.FOCUS_SCALE\\) \\{ focused ->\\s*\\n\\s*if \\(focused\\) scheduleSwitch\\(tab\\) else if \\(pendingSwitchTab == tab\\) cancelSwitch\\(\\)").containsMatchIn(nav),
        )
        // vc22/vc26：全局焦点变化 / 按键 / pause 一律重置，不用于切页
        assertTrue("全局焦点离开顶栏即取消 pending（不用于切页）",
            nav.contains("OnGlobalFocusChangeListener") && nav.contains("if (!isOwnFocus(newFocus)) cancelSwitch()"))
        assertFalse("全局焦点监听绝不调用 onSelect", Regex("OnGlobalFocusChangeListener[\\s\\S]{0,220}?onSelect").containsMatchIn(nav))
        assertTrue("按键 ACTION_DOWN 取消全部 pending（onKeyDown → cancelAllDwell）",
            nav.contains("fun onKeyDown(event: KeyEvent)") && nav.contains("cancelAllDwell()") && nav.contains("if (event.action != KeyEvent.ACTION_DOWN) return"))
        assertTrue("TvActivity 把每个按键交给 TopNavBar.onKeyDown；onPause 取消所有 pending 切换",
            tvActivity.contains("TopNavBar.onKeyDown(event)") && tvActivity.contains("override fun onPause()") && tvActivity.contains("TopNavBar.cancelAllDwell()"))
        // vc22：用户按键门控（真实方向键 ≤ 800ms 才允许切页；初始 / 程序设焦不触发）
        assertEquals(800L, TopNavBar.USER_KEY_WINDOW_MS)
        assertTrue("切页仅在最近有真实用户方向键时排程 / 触发",
            nav.contains("if (!hasRecentUserKey()) return") && nav.contains("fun hasRecentUserKey(now: Long = SystemClock.uptimeMillis()): Boolean"),
        )
        assertTrue("只把 DPAD 四向 ACTION_DOWN 记为真实用户按键", nav.contains("fun isDirectionKey(keyCode: Int): Boolean") && nav.contains("KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN") && nav.contains("lastUserKeyAt = SystemClock.uptimeMillis()"))
        assertTrue("TopNavBar.dispatchKeyEvent 也调用 onKeyDown（非 TvActivity 宿主同样生效）",
            Regex("override fun dispatchKeyEvent\\(event: KeyEvent\\): Boolean \\{\\s*\\n\\s*onKeyDown\\(event\\)").containsMatchIn(nav))
        // 防堆栈切页约定：switchTab（CLEAR_TOP + SINGLE_TOP + startActivity + finish）
        assertTrue("提供 TopNavBar.switchTab(activity, target)：CLEAR_TOP + SINGLE_TOP + startActivity + finish",
            nav.contains("fun switchTab(activity: Activity, target: Intent)") &&
                nav.contains("Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP") &&
                nav.contains("activity.startActivity(target)") && nav.contains("activity.finish()"),
        )
        // 齿轮：无回调时已在设置页 → finish()（回上一页）；否则进 SettingsActivity
        assertTrue("齿轮默认行为：已在设置页 finish() 回上一页，否则进 SettingsActivity",
            nav.contains("fun handleSettingsClick()") && nav.contains("if (ctx is SettingsActivity)") && nav.contains("ctx.finish()") &&
                nav.contains("Intent(ctx, SettingsActivity::class.java)"),
        )
        assertFalse("tab 切换不弹二次确认", nav.contains("TvConfirmDialog"))
        // 点击 / OK 仍可直接触发（保留兜底，不依赖）
        assertTrue("点击仍直接触发 onSelect（兜底）", nav.contains("v.setOnClickListener { onSelect?.invoke(tab) }"))
        // autoFocusCurrentTab 参数（默认 true；冷启动首页传 false；从其它页切来首页传 true）
        assertTrue("两个 attach 都支持 autoFocusCurrentTab（默认 true）", Regex("autoFocusCurrentTab: Boolean = true").findAll(nav).count() >= 2)
        assertTrue("Activity 版 attach 透传 autoFocusCurrentTab", nav.contains("attach(root, currentTab, onSelect, onSettings, onTabFocused, autoFocusCurrentTab)"))
        assertTrue("TvActivity.attachTopNav 透传 autoFocusCurrentTab", tvActivity.contains("autoFocusCurrentTab: Boolean = true") && tvActivity.contains("TopNavBar.attach(it, currentTab, onSelect, onSettings, onTabFocused, autoFocusCurrentTab)"))
        assertTrue("自动聚焦当前 tab 只在没人拿到焦点时执行（页面自己的初始焦点优先）", nav.contains("if (root.findFocus() == null) bar.focusTab(initialTab)"))
        assertTrue("提供 TopNavBar.focusTab(tab)（切页后焦点留在该 tab）", nav.contains("fun focusTab(tab: TopNavTab): Boolean"))
        // vc18 P0-3：支持「无当前 tab」（设置页）——currentTab 可空、clearCurrentTab、全部不选中、不参与 autoFocus
        assertTrue("currentTab 参数可空（TopNavTab?，非空调用兼容）",
            nav.contains("fun setCurrentTab(tab: TopNavTab?)") && nav.contains("currentTab: TopNavTab?,"),
        )
        assertTrue("提供 clearCurrentTab() = setCurrentTab(null)", nav.contains("fun clearCurrentTab()") && nav.contains("setCurrentTab(null)"))
        assertTrue("null 时 5 个 tab 全部无选中样式（view.isSelected = (t == tab)）", nav.contains("tabViews.forEach { (t, view) -> view.isSelected = (t == tab) }"))
        assertTrue("null 时绝不自动聚焦 tab：仅 currentTab != null 才 autoFocus",
            nav.contains("val initialTab = currentTab") && nav.contains("if (autoFocusCurrentTab && initialTab != null)") && !nav.contains("bar.focusTab(currentTab)"),
        )
        assertTrue("TvActivity.attachTopNav currentTab 可空", tvActivity.contains("currentTab: TopNavTab?,"))
        assertTrue("齿轮可聚焦（isFocusable = true）且能主动聚焦（focusSettings）",
            nav.contains("isFocusable = true") && nav.contains("fun focusSettings(): Boolean = settingsButton.requestFocus()"),
        )
        // vc18 P1-4：焦点在顶栏时按 ↑ 原地停住，不跳走（TopNavBar.dispatchKeyEvent 吃掉 DPAD_UP）
        assertTrue("顶栏拦截 DPAD_UP（焦点在 tab / 齿轮时按 ↑ 原地停住）",
            nav.contains("override fun dispatchKeyEvent(event: KeyEvent): Boolean") &&
                nav.contains("if (event.keyCode == KeyEvent.KEYCODE_DPAD_UP) return true"),
        )
        assertTrue("dispatchKeyEvent 只拦 DPAD_UP，其余键交回 super / 页面监听", nav.contains("return super.dispatchKeyEvent(event)"))
        assertFalse("顶栏自身不做焦点跳转（↑ 不调 requestFocus / moveFocus）", nav.contains("moveFocus("))
        // 页面切页路由仍走 onSelect（由 dwell / 点击触发）
        assertTrue("推荐 = 当前页（不跳转）", main.contains("TopNavTab.RECOMMEND -> Unit"))
        assertTrue("其余 tab 切页 startActivity", main.contains("TopNavTab.CATALOG -> startActivity(CatalogActivity.intent(this, null))"))
        assertTrue("setCurrentTab 只改选中态并取消 pending", nav.contains("fun setCurrentTab(tab: TopNavTab?)") && nav.contains("view.isSelected = (t == tab)"))
    }

    /**
     * 0.5.1 顶栏 5 个 tab 标签不截断（只有 2 字标签，pill 宽度 wrap_content + 左右 11 设计 dp 内边距）。
     */
    @Test
    fun leftRailLabelsAreNotTruncated() {
        val nav = src("ui/TopNavBar.kt")
        for (label in listOf("推荐", "分类", "收藏", "最近", "搜索")) {
            assertTrue("TopNavTab 应包含「$label」标签", nav.contains("\"$label\""))
        }
        val fnStart = nav.indexOf("private fun buildTab(")
        val fnEnd = nav.indexOf("fun setCurrentTab(")
        assertTrue("应能定位 buildTab 实现", fnStart >= 0 && fnEnd > fnStart)
        val fn = nav.substring(fnStart, fnEnd)
        assertTrue("tab 标签字号来自 TAB_SP（12 设计 sp）", fn.contains("textView(tab.label, TAB_SP, context.color(R.color.t_2), bold = true)"))
        assertTrue("tab 横向内边距 TAB_PAD_H_DP（环不压字）", fn.contains("setDesignPadding(TAB_PAD_H_DP, 0f, TAB_PAD_H_DP, 0f)"))
        assertFalse("tab 标签不得 ellipsize", fn.contains("ellipsize"))
        assertFalse("tab 标签不得写死小宽度 / maxWidth", fn.contains("maxWidth"))
        assertTrue("tab 是 wrap_content（贴内容胶囊）", nav.contains("LinearLayout.LayoutParams.WRAP_CONTENT, UiScale.dp(TAB_HEIGHT_DP)"))
    }

    /**
     * vc28 方向 A「宋韵食帖」视觉底座：
     * - colors.xml：纸 / 纸卡 / 相框 / 墨 / 四档暖褐线 / 朱砂（cinnabar #B0422A + 55% soft）/ 焦点橙 ring #D9741F /
     *   离线绿 #6F8555 / 阴影（7%·10% 暖棕）；旧 token 名全部保留映射到 A 语义值；
     * - EmberBackdrop：单张 `backdrop/bg_paper.webp` 铺满（center-crop，单次 decode 缓存，失败回退纯色 bg_fallback），
     *   不再有旧渐变 / 暖光 / 暗角；由 TvActivity.newRoot 统一挂载，以 root background 实现（不加子 View / 不拦焦点）；
     * - TvSurfaces：card=纸卡（paper_card + 1px rule_card + 圆角 4dp + 轻阴影）、frame/hero=相框（paper_frame + rule_main +
     *   圆角 3dp + 10% 阴影）、tip=纸卡、soft=轻卡、primaryButton=墨底、ghostButton / smallButton / chipTag / 双线 helper。
     */
    @Test
    fun emberWarmVisualFoundationTokensBackdropAndSurfaces() {
        val colors = File(resRoot, "values/colors.xml").readText(Charsets.UTF_8)
        val colorMap = Regex("<color name=\"([^\"]+)\">(#[0-9A-Fa-f]{6,8})</color>")
            .findAll(colors)
            .associate { it.groupValues[1] to it.groupValues[2].uppercase() }
        // vc28 新 token 必须存在
        for (name in listOf(
            "cinnabar", "cinnabar_soft", "paper_card", "paper_frame", "rule_strong", "rule_main", "rule_card", "rule_weak",
            "offline_green", "ring", "t_1", "t_2", "t_3", "ink", "ink_step", "nav_bar_bg", "bg_fallback", "shadow_frame",
        )) {
            assertTrue("colors.xml 缺少 vc28 token $name", colorMap.containsKey(name))
        }
        // 方向 A「宋韵食帖」核心值
        assertEquals("朱砂 #FFB0422A", "#FFB0422A", colorMap["cinnabar"])
        assertEquals("朱砂细框 55% #8CB0422A", "#8CB0422A", colorMap["cinnabar_soft"])
        assertEquals("纸卡 #FFFCF9F2（不透明）", "#FFFCF9F2", colorMap["paper_card"])
        assertEquals("相框 / 次按钮纸白 #FFFDFBF5", "#FFFDFBF5", colorMap["paper_frame"])
        assertEquals("强线 #FFCBB794", "#FFCBB794", colorMap["rule_strong"])
        assertEquals("主线 #FFD9C9AE", "#FFD9C9AE", colorMap["rule_main"])
        assertEquals("卡片线 #FFE2D5BF", "#FFE2D5BF", colorMap["rule_card"])
        assertEquals("弱线 #FFEADFCB", "#FFEADFCB", colorMap["rule_weak"])
        assertEquals("离线绿 #FF6F8555", "#FF6F8555", colorMap["offline_green"])
        assertEquals("墨 #FF2A1C12", "#FF2A1C12", colorMap["t_1"])
        assertEquals("次级文字 #FF5B4635", "#FF5B4635", colorMap["t_2"])
        assertEquals("三级辅助 #FF8B7564", "#FF8B7564", colorMap["t_3"])
        assertEquals("焦点环唯一橙 #FFD9741F", "#FFD9741F", colorMap["ring"])
        assertEquals("纸卡不透明（alpha FF）", 'F', colorMap.getValue("paper_card")[1])
        assertEquals("纸卡阴影 7% #12543A20", "#12543A20", colorMap["paper_shadow"])
        assertEquals("相框阴影 10% #1A543A20", "#1A543A20", colorMap["shadow_frame"])
        for (dead in listOf("#100D0B", "#1D1714", "#2D211A", "#0B0908", "#221A15", "#2E221A", "#3D2C20", "#FFF4E8", "#FFF5EA", "#FFB37A")) {
            assertFalse("colors.xml 不应残留深色死色 $dead", colors.contains(dead))
        }
        // 旧 token 名保留并映射到 A 语义值（其它文件引用不破）
        assertEquals("surface 应映射纸卡 paper_card", colorMap["paper_card"], colorMap["surface"])
        assertEquals("card_0 应映射纸卡 paper_card", colorMap["paper_card"], colorMap["card_0"])
        assertEquals("card_1 应映射相框纸白 paper_frame", colorMap["paper_frame"], colorMap["card_1"])
        assertEquals("btn_primary_bg 应映射墨 #2A1C12", colorMap["t_1"], colorMap["btn_primary_bg"])
        assertEquals("on_primary 应映射主按钮奶白字 #FCF6EA", "#FFFCF6EA", colorMap["on_primary"])
        assertEquals("primary / amber_accent 应映射朱砂（橙不再用于文字/图标）", colorMap["cinnabar"], colorMap["amber_accent"])
        assertEquals("ok 应映射 offline_green", colorMap["offline_green"], colorMap["ok"])
        assertEquals("on_surface 应映射 t_1", colorMap["t_1"], colorMap["on_surface"])
        assertEquals("on_surface_variant 应映射 t_2", colorMap["t_2"], colorMap["on_surface_variant"])
        assertEquals("text_tertiary 应映射 t_3", colorMap["t_3"], colorMap["text_tertiary"])
        for (compat in listOf(
            "white", "semantic_warn", "semantic_error", "semantic_ok", "progress_track", "progress_fill",
            "outline", "dot_ok", "primary", "card_line_soft", "key_cap_bg", "key_cap_stroke",
            "glow_main", "glow_ambient", "vignette", "kb_bg", "nav_active_bg", "nav_active_text",
        )) {
            assertTrue("colors.xml 应保留 $compat", colorMap.containsKey(compat))
        }
        // 明暗关系（纸底 → 纸卡更亮；抬升 / 选中比纸卡略深；文字越重要越深）
        fun luminance(hex: String): Float {
            val rgb = hex.removePrefix("#").takeLast(6).toLong(16).toInt()
            val r = ((rgb shr 16) and 0xFF) / 255f
            val g = ((rgb shr 8) and 0xFF) / 255f
            val b = (rgb and 0xFF) / 255f
            return 0.2126f * r + 0.7152f * g + 0.0722f * b
        }
        val bgLum = luminance(colorMap.getValue("bg_0"))
        val card0Lum = luminance(colorMap.getValue("card_0"))
        val card1Lum = luminance(colorMap.getValue("card_1"))
        val card2Lum = luminance(colorMap.getValue("card_2"))
        assertTrue("纸卡应比纸底更亮（paper_card > bg_0）", card0Lum > bgLum)
        assertTrue("相框纸白也不低于纸底（card_1 > bg_0）", card1Lum > bgLum)
        assertTrue("选中 / 抬升比纸卡略深（card_2 < card_0）", card2Lum < card0Lum)
        val t1Lum = luminance(colorMap.getValue("t_1"))
        val t2Lum = luminance(colorMap.getValue("t_2"))
        val t3Lum = luminance(colorMap.getValue("t_3"))
        assertTrue("文字三级（主文字最深）t_1 < t_2 < t_3", t1Lum < t2Lum && t2Lum < t3Lum)
        assertTrue("弱文字与纸底仍有足够对比（t_3 ≤ 0.55、bg_0 ≥ 0.85）", t3Lum <= 0.55f && bgLum >= 0.85f)

        // EmberBackdrop：单张 bg_paper 铺满（center-crop，单次 decode 缓存，失败回退 bg_fallback；无旧渐变 / 暖光 / 暗角）
        val uiDir = File(kotlinRoot, "com/yexingyu/howtocook/tv/ui")
        val backdrop = File(uiDir, "EmberBackdrop.kt")
        assertTrue("ui/EmberBackdrop.kt 应存在", backdrop.isFile)
        val backdropSrc = backdrop.readText(Charsets.UTF_8)
        assertTrue("应提供 attach(root: FrameLayout)", backdropSrc.contains("fun attach(root: FrameLayout)"))
        assertTrue("应提供 applyTo(view: View)", backdropSrc.contains("fun applyTo(view: View)"))
        assertTrue("纸底读 bg_fallback 兜底 token", backdropSrc.contains("R.color.bg_fallback"))
        assertFalse("vc28：不再引用旧暖光 / 暗角 token",
            codeOnly(backdropSrc).contains("glow_main") || codeOnly(backdropSrc).contains("glow_ambient") || codeOnly(backdropSrc).contains("vignette"))
        assertTrue("以 root background 挂载（最底层、不新增子 View）", backdropSrc.contains("view.background = EmberBackdropDrawable(view.context)"))
        assertTrue("draw 用 drawBitmap 铺图（失败回退 drawRect 纯色）",
            Regex("override fun draw\\(canvas: Canvas\\)[\\s\\S]{0,600}?drawBitmap").containsMatchIn(backdropSrc) &&
                Regex("override fun draw\\(canvas: Canvas\\)[\\s\\S]{0,900}?drawRect").containsMatchIn(backdropSrc))
        assertFalse("draw 内不重建 Gradient shader / 不 decode",
            Regex("override fun draw\\(canvas: Canvas\\)[\\s\\S]{0,800}?Gradient\\(").containsMatchIn(backdropSrc) ||
                Regex("override fun draw\\(canvas: Canvas\\)[\\s\\S]{0,900}?decodeStream").containsMatchIn(backdropSrc))
        assertFalse("backdrop 不新增可聚焦 / 可点击子 View", backdropSrc.contains("isFocusable = true") || backdropSrc.contains("isClickable = true"))
        assertFalse("EmberBackdrop 不得写死十六进制颜色", Regex("#[0-9A-Fa-f]{6,8}|0xFF[0-9A-Fa-f]{6}").containsMatchIn(codeOnly(backdropSrc)))

        // TvActivity.newRoot 统一挂 backdrop；SAFE_* / 提示条常量不动
        val tvActivity = src("ui/TvActivity.kt")
        assertTrue("newRoot 应调用 EmberBackdrop.attach(this)", tvActivity.contains("EmberBackdrop.attach(this)"))
        assertTrue("newRoot 保留 clipChildren = false", tvActivity.contains("clipChildren = false"))
        assertTrue("TvActivity 记录 rootView 供 TopNavBar 一行接入", tvActivity.contains("this@TvActivity.rootView = this"))
        assertEquals(27f, TvActivity.CONTENT_BOTTOM_MARGIN_DP)
        assertEquals(27f, TvActivity.SAFE_TOP_DP)
        assertEquals(48f, TvActivity.SAFE_SIDE_DP)

        // TvSurfaces：vc28 纸卡 / 相框 / 墨按钮 / 次按钮 / 小按钮 / 朱砂细框标签 / 细双线 helper
        val surfaces = src("ui/TvSurfaces.kt")
        assertTrue("card 签名（圆角默认 4dp）", surfaces.contains("fun card(context: Context, radiusDesign: Float = 4f): Drawable"))
        assertTrue("frame 相框（圆角默认 3dp）", surfaces.contains("fun frame(context: Context, radiusDesign: Float = 3f): Drawable"))
        assertTrue("hero 相框（圆角默认 3dp）", surfaces.contains("fun hero(context: Context, radiusDesign: Float = 3f): Drawable"))
        assertTrue("tip 纸卡（圆角默认 4dp）", surfaces.contains("fun tip(context: Context, radiusDesign: Float = 4f): Drawable"))
        assertTrue("soft 轻卡（圆角默认 4dp）", surfaces.contains("fun soft(context: Context, radiusDesign: Float = 4f): Drawable"))
        assertTrue(
            "pill 旧 API 保留",
            surfaces.contains("fun pill(context: Context, fill: Int, stroke: Int, radiusDesign: Float = TvRadii.PILL_DP, strokeDp: Float = TvRadii.HAIRLINE_DP): Drawable"),
        )
        assertTrue("photoGlow 保留且取 photo_glow token", surfaces.contains("fun photoGlow(") && surfaces.contains("R.color.photo_glow"))
        assertTrue("primaryButton 墨底（btn_primary_bg #2A1C12）", surfaces.contains("fun primaryButton(") && surfaces.contains("R.color.btn_primary_bg"))
        assertTrue("primaryButtonStates 存在且走 FocusVisual.solidButtonStates（焦点态用 ring）",
            surfaces.contains("fun primaryButtonStates(") && surfaces.contains("FocusVisual.solidButtonStates(") &&
                src("ui/FocusVisual.kt").contains("R.color.ring"))
        assertTrue("ghostButton 透明底 + btn_ghost_line",
            surfaces.contains("fun ghostButton(") && surfaces.contains("R.color.btn_ghost_line"))
        assertTrue("smallButton 半透明纸白 + btn_small_line",
            surfaces.contains("fun smallButton(") && surfaces.contains("R.color.btn_small_bg") && surfaces.contains("R.color.btn_small_line"))
        assertTrue("chipTag 朱砂细框（cinnabar_soft）", surfaces.contains("fun chipTag(") && surfaces.contains("R.color.cinnabar_soft"))
        assertTrue("双线 helper doubleRuleH / doubleRuleV（1px rule_strong + gap + 1px rule_soft）",
            surfaces.contains("fun doubleRuleH(context: Context): Drawable") && surfaces.contains("fun doubleRuleV(context: Context): Drawable") &&
                surfaces.contains("R.color.rule_strong") && surfaces.contains("R.color.rule_soft"),
        )
        assertFalse("TvSurfaces 不写死十六进制颜色", Regex("#[0-9A-Fa-f]{6,8}|0xFF[0-9A-Fa-f]{6}").containsMatchIn(codeOnly(surfaces)))
    }


    /**
     * 0.5.1 首页在方案 B「晨光暖纸」下仍保持：顶栏导航 + 三区 + 图片为主角 + 无旧左栏残留。
     * （尺寸 / 像素细节由 WB 的 HomeContentTest 维护；这里只守 WA 全局层关心的点。）
     */
    @Test
    fun homeMatchesEmberWarmDesign() {
        val main = src("MainActivity.kt")
        assertTrue("首页用 TopNavBar 顶栏（无 buildRail）", main.contains("attachTopNav(") && !main.contains("private fun buildRail()"))
        assertTrue("首页卡片走 TvSurfaces.card / tip（B 白卡 + 细线）", main.contains("TvSurfaces.card(") && main.contains("TvSurfaces.tip("))
        assertTrue("Hero 封面走 RecipeCoverView", main.contains("RecipeCoverView("))
        assertTrue("一桌菜 / 场景行 / 小技巧入口三区都在", main.contains("tableHost") && main.contains("buildSceneRows()") && main.contains("tipHost"))
        assertFalse("不新增模块 / 卡片行", main.contains("继续做饭") || main.contains("开始做饭"))
        val colors = File(resRoot, "values/colors.xml").readText(Charsets.UTF_8)
        assertFalse("colors.xml 无 A 深色死色", colors.contains("#100D0B") || colors.contains("#1D1714"))
    }

    /**
     * 0.5.1 · Worker WA「主题层（方案 B 晨光暖纸）+ 顶栏导航 TopNavBar + 公共组件」护栏（源码级，不渲染界面）：
     * 1) colors.xml：方案 B 浅色 token（底 #F7F1E7 / 顶 #FCF8F1 / 卡 #FFFDF9 / 抬升 #F5EBDD #EDDFCD / 文字
     *    #2A1C12 #5B4635 #8B7564 / 橙 #C66A1D / 焦点环 #D9741F / 两档描边 line_1 line_2 / 暖光 glow_main glow_ambient
     *    + vignette），旧 token 名全部映射 B 值；关系类断言（明暗 / 文字对比 / 描边强弱）不依赖单一色值，便于换肤后再调值；
     * 2) 主题集中：colors.xml / TvSurfaces / EmberBackdrop / Widgets / TopNavBar / RecipeCoverView / RecipeCardView /
     *    TvActivity 里不得出现十六进制颜色字面量（换肤只改 colors.xml / 主题层）；
     * 3) EmberBackdrop 浅色暖光（读 R.color token），7 个 TvActivity 页面统一 newRoot() 挂底；
     * 4) TopNavBar：品牌 + 5 tab + 时钟 + 离线 + 齿轮；当前 tab 深褐实底 + 奶白字；焦点 3px ring + 1.04；
     *    §9/vc22 停留即切换（500ms 去抖 + 真实用户按键门控，当前 tab 不触发，点击兜底）+ 不透明实底遮挡；
     *    vc22 switchTab（CLEAR_TOP+SINGLE_TOP+finish）防堆栈 + 齿轮默认回上一页；
     *    齿轮 contentDescription「设置」并进 SettingsActivity；attach(root, currentTab, onSelect) / attach(activity, ...) 一行接入；
     * 5) TvRadii 统一圆角 / 描边 / 焦点常量；TvSurfaces 卡片走 B token；Widgets 无橙底、无英文 kicker；
     * 6) RecipeCardView 内边距 ≥ 6–7 设计 dp、菜名 2 行不截断、副信息 t_2；
     * 7) RecipeCoverView 16:9 居中裁切 + 统一色调滤镜 + 无封面 Placeholder 剪影 + photo_edge 暖边。
     */
    @Test
    fun waGlobalVisualTokensRadiiFocusAndCoverPolicy() {
        val colors = File(resRoot, "values/colors.xml").readText(Charsets.UTF_8)
        val colorMap = Regex("<color name=\"([^\"]+)\">(#[0-9A-Fa-f]{6,8})</color>")
            .findAll(colors)
            .associate { it.groupValues[1] to it.groupValues[2].uppercase() }
        fun luminance(hex: String): Float {
            val rgb = hex.removePrefix("#").takeLast(6).toLong(16).toInt()
            val r = ((rgb shr 16) and 0xFF) / 255f
            val g = ((rgb shr 8) and 0xFF) / 255f
            val b = (rgb and 0xFF) / 255f
            return 0.2126f * r + 0.7152f * g + 0.0722f * b
        }

        // ---- 1) colors.xml：vc28 方向 A「宋韵食帖」token 命名 / 语义 / 关系 ----
        for (name in listOf(
            "bg_0", "bg_1", "bg_fallback", "bg_sunken", "card_0", "card_1", "card_2", "line_1", "line_2", "card_line_soft",
            "t_1", "t_2", "t_3", "ink", "ink_step", "cinnabar", "cinnabar_soft", "amber_accent", "ring", "ok", "offline_green",
            "rule_strong", "rule_main", "rule_card", "rule_weak", "rule_soft",
            "photo_edge", "photo_glow", "nav_bar_bg", "nav_active_bg", "nav_active_text", "nav_selected_bg", "kb_bg",
            "key_bg_top", "key_bg_bottom", "btn_primary_bg", "btn_ghost_bg", "btn_ghost_line", "btn_small_line", "on_primary",
            "paper_card", "paper_frame", "paper_shadow", "shadow_frame", "amber_soft", "shadow_soft", "tagline_text",
        )) {
            assertTrue("colors.xml 缺少 vc28 主题 token $name", colorMap.containsKey(name))
        }
        // A 关键值
        assertEquals("#FFFCF9F2", colorMap["paper_card"])
        assertEquals("#FFFDFBF5", colorMap["paper_frame"])
        assertEquals("#FFB0422A", colorMap["cinnabar"])
        assertEquals("#8CB0422A", colorMap["cinnabar_soft"])
        assertEquals("#FFD9741F", colorMap["ring"])
        assertEquals("#FF6F8555", colorMap["offline_green"])
        assertEquals("#FF2A1C12", colorMap["t_1"])
        assertEquals("#FF5B4635", colorMap["t_2"])
        assertEquals("#FF8B7564", colorMap["t_3"])
        assertEquals("#FFCBB794", colorMap["rule_strong"])
        assertEquals("#FFE2D5BF", colorMap["rule_card"])
        // 橙色只留焦点环：旧 amber_accent / primary 映射到朱砂；ok 映射 offline_green
        assertEquals("朱砂 #FFB0422A", "#FFB0422A", colorMap["amber_accent"])
        assertEquals("朱砂 #FFB0422A", "#FFB0422A", colorMap["primary"])
        assertEquals("#FF6F8555", colorMap["ok"])
        // 关系：纸底够亮、纸卡比纸底更亮、选中 / 抬升略深于纸卡；文字主→弱逐级变浅；朱砂细框半透明
        val bgLum2 = luminance(colorMap.getValue("bg_0"))
        val card0Lum2 = luminance(colorMap.getValue("card_0"))
        val card1Lum2 = luminance(colorMap.getValue("card_1"))
        val card2Lum2 = luminance(colorMap.getValue("card_2"))
        assertTrue("bg_0 应为浅色纸底（亮度 ≥ 0.80）", bgLum2 >= 0.80f)
        assertTrue("纸卡应比纸底更亮", card0Lum2 > bgLum2)
        assertTrue("相框纸白也不低于纸底", card1Lum2 > bgLum2)
        assertTrue("选中 / 抬升比纸卡略深（card_2 < card_0）", card2Lum2 < card0Lum2)
        assertTrue("文字三级（主文字最深）t_1 < t_2 < t_3",
            luminance(colorMap.getValue("t_1")) < luminance(colorMap.getValue("t_2")) &&
                luminance(colorMap.getValue("t_2")) < luminance(colorMap.getValue("t_3")),
        )
        val softAlpha = colorMap.getValue("cinnabar_soft").removePrefix("#").take(2).toInt(16)
        assertTrue("cinnabar_soft 半透明（55% ≈ 0x8C，120–160）", softAlpha in 120..160)
        // 不许残留深色死色
        for (dead in listOf("#100D0B", "#1D1714", "#2D211A", "#0B0908", "#221A15", "#2E221A", "#3D2C20", "#17110D", "#FFF4E8", "#FFF5EA", "#FFB37A", "#F09A4C")) {
            assertFalse("colors.xml 不应残留深色死色 $dead", colors.contains(dead))
        }

        // ---- 2) 主题集中：公共组件不写死十六进制颜色（换肤只改 colors.xml / 主题层） ----
        val hexLiteral = Regex("#[0-9A-Fa-f]{6,8}|0xFF[0-9A-Fa-f]{6}")
        for (file in listOf(
            "ui/TvSurfaces.kt", "ui/EmberBackdrop.kt", "ui/Widgets.kt", "ui/TopNavBar.kt",
            "ui/RecipeCoverView.kt", "ui/RecipeCardView.kt", "ui/TvActivity.kt",
        )) {
            assertFalse("$file 不得写死十六进制颜色（一律走 R.color token / TvSurfaces）", hexLiteral.containsMatchIn(codeOnly(src(file))))
        }

        // ---- 3) EmberBackdrop：vc28 单张 bg_paper 铺满 + bg_fallback 纯色兜底；7 个页面统一 newRoot 挂底 ----
        val backdrop = src("ui/EmberBackdrop.kt")
        assertEquals("backdrop/bg_paper.webp", EmberBackdropDrawable.PAPER_ASSET)
        assertTrue("纸底读 bg_fallback 兜底 token", backdrop.contains("R.color.bg_fallback"))
        assertFalse("vc28：不再引用旧暖光 / 暗角 token（无旧渐变叠层）",
            codeOnly(backdrop).contains("glow_main") || codeOnly(backdrop).contains("glow_ambient") || codeOnly(backdrop).contains("vignette"))
        assertTrue("单张纸底 center-crop（drawBitmap）+ 失败纯色兜底（drawRect）",
            backdrop.contains("canvas.drawBitmap(bmp, src, dst, paint)") && backdrop.contains("canvas.drawRect(b, paint)"),
        )
        val tvActivity = src("ui/TvActivity.kt")
        assertTrue("newRoot 挂 EmberBackdrop", tvActivity.contains("EmberBackdrop.attach(this)"))
        assertTrue("根容器不裁焦点放大 / 焦点环", tvActivity.contains("clipChildren = false") && tvActivity.contains("clipToPadding = false"))
        val tvPages = listOf(
            "MainActivity.kt", "CatalogActivity.kt", "CollectionActivity.kt", "DetailActivity.kt",
            "SearchActivity.kt", "SettingsActivity.kt", "TipActivity.kt",
        )
        for (page in tvPages) {
            val text = src(page)
            assertTrue("$page 应为 TvActivity 子类", text.contains("class ${page.removeSuffix(".kt")} : TvActivity()"))
            assertTrue("$page 应经 newRoot() 建根（浅色暖光生效）", text.contains("root = newRoot()"))
            assertFalse("$page 不应覆盖 root 背景（否则 EmberBackdrop 失效）", Regex("root\\.background\\s*=").containsMatchIn(text))
        }

        // ---- 4) TopNavBar：顶栏导航（替代左栏）一行接入 + 选中态 / 焦点 / 齿轮 + §9 实底遮挡 / 停留即切换 ----
        val nav = src("ui/TopNavBar.kt")
        assertTrue("TopNavBar.kt 存在且为 LinearLayout 顶栏", nav.contains("class TopNavBar"))
        assertTrue("提供 root 版 attach(root: FrameLayout, currentTab, onSelect, …)", nav.contains("root: FrameLayout") && nav.contains("onSelect: (TopNavTab) -> Unit"))
        assertTrue("提供 Activity 版 attach(activity: TvActivity, …) 一行接入", nav.contains("activity: TvActivity"))
        assertTrue("attach 把顶栏加到 root 顶部（Gravity.TOP）", nav.contains("Gravity.TOP"))
        // vc17 复检：实底必须从 y=0 铺满到 CONTENT_TOP_DP（含 top inset 20 设计 dp），不能只盖 32 设计 dp 的 bar 本体
        assertFalse("顶栏不再用 topMargin=TOP_INSET_DP 只盖 bar 本体（会漏 top inset 那条缝）",
            nav.contains("topMargin = UiScale.dp(TOP_INSET_DP)"),
        )
        assertTrue("顶栏视图高 CONTENT_TOP_DP（52 设计 dp = top inset 20 + bar 32），从 y=0 起铺",
            nav.contains("UiScale.dp(CONTENT_TOP_DP)") && TopNavBar.CONTENT_TOP_DP == TopNavBar.TOP_INSET_DP + TopNavBar.BAR_HEIGHT_DP,
        )
        assertTrue("内容仍让到 y=20..52（paddingTop = TOP_INSET_DP，bar 视觉几何不变）",
            nav.contains("bar.setDesignPadding(SIDE_INSET_DP, TOP_INSET_DP, SIDE_INSET_DP, 0f)"),
        )
        // vc28 宋韵食帖：激活 tab = 朱砂文字 + 2dp 下划线（无深褐药丸底）；焦点 = 3px ring（不放大）
        assertTrue("激活 tab 朱砂文字 + NavTabDrawable 下划线（无深褐药丸底）",
            nav.contains("v.background = NavTabDrawable(context, textHalf, textWidth)") && nav.contains("R.color.cinnabar") &&
                nav.contains("const val TAB_UNDERLINE_DP = 17f") && nav.contains("const val TAB_UNDERLINE_THICK_DP = 1f") &&
                nav.contains("const val TAB_UNDERLINE_GAP_DP = 1f") &&
                !nav.contains("R.color.nav_active_bg"),
        )
        assertTrue("NavTabDrawable：state_selected 画底部朱砂短下划线 + focused 画 3px ring",
            nav.contains("private class NavTabDrawable") && nav.contains("state_selected") && nav.contains("state_focused") &&
                nav.contains("canvas.drawRoundRect(inset, inset, w - inset, h - inset, radius, radius, ringPaint)"),
        )
        // vc29（QA-VC28-07）：下划线位置修在**文字正下方居中**（centerY + 文字半高 + 1dp 间隙，与焦点环底边错开），
        // 长度按文字实测宽（paint.measureText），5 tab 同一规格
        assertTrue("vc29 下划线按文字度量定位：buildTab 取 paint.fontMetrics 半高并传给 NavTabDrawable",
            nav.contains("val fm = v.paint.fontMetrics") && nav.contains("val textHalf = (fm.descent - fm.ascent) / 2f") &&
                nav.contains("private class NavTabDrawable(") && nav.contains("private val textHalfPx: Float,") &&
                nav.contains("private val textWidthPx: Float = 0f,"),
        )
        assertTrue("vc29（QA-VC28-07）下划线长度按文字实测宽（paint.measureText），不再固定 17dp 偏短",
            nav.contains("val textWidth = v.paint.measureText(tab.label)") &&
                nav.contains("private val underlineW: Float = if (textWidthPx > 0f) textWidthPx else UiScale.dpf(TopNavBar.TAB_UNDERLINE_DP)") &&
                nav.contains("val uw = minOf(underlineW, w)"),
        )
        assertTrue("vc29 下划线 y = centerY + textHalfPx + underlineGap，水平居中于文字（5 tab 一致）",
            nav.contains("val centerY = h / 2f") &&
                nav.contains("val ringSafeMaxTop = (h - ringPx - underlineH).coerceAtLeast(0f)") &&
                nav.contains("val top = (centerY + textHalfPx + underlineGap).coerceIn(0f, ringSafeMaxTop)") &&
                nav.contains("canvas.drawRect(cx - uw / 2f, top, cx + uw / 2f, top + underlineH, fillPaint)"),
        )
        assertTrue("焦点环 3px ring（vc21 FOCUS_SCALE = 1.0，只保留环不放大，走 FocusTokens）", nav.contains("FocusTokens.ringPx(") && nav.contains("TvRadii.FOCUS_SCALE") && nav.contains("R.color.ring"))
        // vc26 立即切换（去掉 dwell、无 postDelayed；保留用户按键门控 + in-flight 防重复）+ 点击兜底
        assertEquals(0L, TopNavBar.SWITCH_DELAY_MS)
        assertFalse("vc26 顶栏不再 postDelayed", nav.contains("postDelayed("))
        assertTrue("立即切换走 post(switchRunnable)（下一帧，≤1 帧 coalesce）",
            nav.contains("post(switchRunnable)") && nav.contains("private val switchRunnable = Runnable { fireSwitch() }"))
        assertTrue("焦点移走 / 离窗取消 pending", nav.contains("removeCallbacks(switchRunnable)") && nav.contains("override fun onDetachedFromWindow()"))
        assertTrue("当前 tab 不触发切换", nav.contains("if (tab == currentTab) return"))
        assertTrue("点击 / OK 仍可 onSelect（兜底）", nav.contains("v.setOnClickListener { onSelect?.invoke(tab) }"))
        assertTrue("不裁焦点放大 / 焦点环（clipChildren = false）", nav.contains("clipChildren = false"))
        // vc22/vc26：无真实用户按键不排程（初始布局 / requestFocus / autoFocusCurrentTab / 无障碍 / 程序设焦都不触发；
        // currentTab == null 的设置页同理：焦点落到 tab 上无真实按键也不触发）；in-flight 防重复
        assertTrue("scheduleSwitch：in-flight / currentTab / hasRecentUserKey 门控后才排程",
            Regex("if \\(switchInFlight\\) return\\s*\\n\\s*if \\(tab == currentTab\\) return\\s*\\n\\s*if \\(!hasRecentUserKey\\(\\)\\) return\\s*\\n\\s*pendingSwitchTab = tab\\s*\\n\\s*post\\(switchRunnable\\)").containsMatchIn(nav),
        )
        assertTrue("fireSwitch 触发前再查一次用户按键窗口（超窗不切）并置 in-flight",
            Regex("if \\(tab == currentTab\\) return\\s*\\n\\s*if \\(!hasRecentUserKey\\(\\)\\) return\\s*\\n\\s*switchInFlight = true\\s*\\n\\s*onSelect\\?\\.invoke\\(tab\\)").containsMatchIn(nav),
        )
        // vc28 实底遮挡：不透明纸色 nav_bar_bg + 底部细双线（rule_strong + rule_soft）+ elevation + bringToFront
        assertTrue("顶栏实底 NavBarSolidDrawable 取 nav_bar_bg + 细双线 token（rule_strong / rule_soft）",
            nav.contains("background = NavBarSolidDrawable(context)") && nav.contains("R.color.nav_bar_bg") &&
                nav.contains("R.color.rule_strong") && nav.contains("R.color.rule_soft"),
        )
        assertTrue("实底 drawable 一律 OPAQUE（滚动内容不透到顶栏字上）", nav.contains("getOpacity(): Int = PixelFormat.OPAQUE"))
        assertTrue("顶栏纸色实底 + 底部细双线（1px rule_strong + 4px gap + 1px rule_soft）",
            nav.contains("private class NavBarSolidDrawable") && nav.contains("val y1 = y2 - gapPx - linePx"),
        )
        assertTrue("elevation 抬升 + bringToFront 压在滚动内容之上",
            nav.contains("elevation = UiScale.dpf(BAR_ELEVATION_DP)") && nav.contains("bar.bringToFront()"),
        )
        assertTrue("elevation 值 1–4 设计 dp", TopNavBar.BAR_ELEVATION_DP in 1f..4f)
        for (entry in listOf("RECOMMEND(\"推荐\"", "CATALOG(\"分类\"", "FAVORITES(\"收藏\"", "RECENT(\"最近\"", "SEARCH(\"搜索\"")) {
            assertTrue("TopNavTab 应含 $entry", nav.contains(entry))
        }
        assertTrue("品牌 HowToCook", nav.contains("const val BRAND_TEXT = \"HowToCook\""))
        assertTrue("右侧时钟保留（已去掉离线绿点/文案）",
            nav.contains("fun setClock(") && !nav.contains("fun setOfflineCount(") && !nav.contains("R.color.offline_green") && !nav.contains("offlineText"))
        // vc28 品牌：食印 seal_shi 17dp + 宋体 700 HowToCook（Fonts.serifBold）
        assertTrue("品牌 = seal_shi 食印 17dp + 宋体 700",
            nav.contains("setImageResource(R.drawable.seal_shi)") && nav.contains("typeface = Fonts.serifBold(context)") &&
                TopNavBar.BADGE_SIZE_DP == 17f && TopNavBar.BRAND_SP == 16.5f,
        )
        assertTrue("旧火苗 FlameMarkView 已撤", !nav.contains("FlameMarkView("))
        assertTrue("设置入口为齿轮（contentDescription 设置 + 可聚焦）",
            nav.contains("contentDescription = SETTINGS_DESC") && nav.contains("const val SETTINGS_DESC = \"设置\"") && nav.contains("isFocusable = true"),
        )
        assertTrue("齿轮 OK / 点击进 SettingsActivity（已在设置页则 finish 回上一页）",
            nav.contains("Intent(ctx, SettingsActivity::class.java)") && nav.contains("if (ctx is SettingsActivity)"),
        )
        assertEquals(32f, TopNavBar.BAR_HEIGHT_DP)
        assertEquals(20f, TopNavBar.TOP_INSET_DP)
        assertEquals(40f, TopNavBar.SIDE_INSET_DP)
        assertEquals(52f, TopNavBar.CONTENT_TOP_DP)
        assertEquals(12f, TopNavBar.TAB_SP)
        assertEquals(10.5f, TopNavBar.AUX_SP)
        assertEquals("设置", TopNavBar.SETTINGS_DESC)
        assertEquals(5, TopNavTab.entries.size)
        assertEquals(TopNavTab.CATALOG, TopNavTab.fromKey("catalog"))

        // ---- 5) TvRadii（vc28 A：卡片 4 / 相框 3 / 图 1.5 / 缩略 2.5 / 标签 1.5 / 按钮 4 / 小按钮 3 / 键帽 2.5） ----
        assertEquals("纸卡圆角 4 设计 dp", 4f, TvRadii.CARD_DP)
        assertEquals("相框圆角 3 设计 dp", 3f, TvRadii.FRAME_DP)
        assertEquals("相框内封面图圆角 1.5 设计 dp", 1.5f, TvRadii.FRAME_IMAGE_DP)
        assertEquals("标签（朱砂细框）圆角 1.5 设计 dp", 1.5f, TvRadii.TAG_DP)
        assertEquals("按钮圆角 4 设计 dp", 4f, TvRadii.BTN_DP)
        assertEquals("小按钮圆角 3 设计 dp", 3f, TvRadii.SMALL_BTN_DP)
        assertTrue("缩略图圆角 2.5–3 设计 dp", TvRadii.PHOTO_MIN_DP == 2.5f && TvRadii.PHOTO_MAX_DP == 3f)
        assertEquals("键帽圆角 2.5 设计 dp", 2.5f, TvRadii.KEYCAP_DP)
        assertEquals("行圆角 4 设计 dp", 4f, TvRadii.ROW_DP)
        assertEquals("胶囊 999（旧 API 保留）", 999f, TvRadii.PILL_DP)
        assertEquals("描边只一档 1px 细线", 0.5f, TvRadii.HAIRLINE_DP)
        assertEquals("焦点环 3px = 1.5 设计 dp", 1.5f, TvRadii.RING_DP)
        // vc21：全站取消焦点放大（操作者：别做选中放大，挂个边框就好）→ FOCUS_SCALE 一律 1.0，只保留 3px 焦点环
        assertEquals("vc21 全站取消焦点放大：FOCUS_SCALE = 1.0", 1.0f, TvRadii.FOCUS_SCALE)
        assertEquals("FocusableCardView.FOCUS_SCALE = 1.0", 1.0f, FocusableCardView.FOCUS_SCALE)
        assertEquals("FocusableCardView 焦点环宽 1.5 设计 dp（3px）不变", 1.5f, FocusableCardView.RING_WIDTH_DP)
        val focusable = src("ui/FocusableCardView.kt")
        assertTrue("FocusableCardView 默认 focusedScale = 1.0f", focusable.contains("private val focusedScale: Float = 1.0f"))
        assertFalse("FocusableCardView 不再有 scale 动画（无 .animate() / .scaleX(if (hasFocus) …)）",
            focusable.contains(".animate()") || focusable.contains("scaleX(if (hasFocus)") || focusable.contains("scaleY(if (hasFocus)"),
        )
        // vc26b：焦点回调不再抬 z（translationZ / elevation 固定 0，避免快滚时子 View 抬升 z 层异常），只 invalidate + 焦点环
        assertFalse("FocusableCardView 不设 translationZ / elevation（固定 0）",
            codeOnly(focusable).contains("translationZ") || codeOnly(focusable).contains("elevation") || codeOnly(focusable).contains("setElevation"))
        assertTrue("FocusableCardView 焦点回调保留 invalidate() + onFocusChanged", focusable.contains("invalidate()") && focusable.contains("onFocusChanged?.invoke(hasFocus)"))
        val ui = src("ui/Ui.kt")
        assertTrue("installFocusScale 签名保留（focusedScale 默认 1.0、onChanged 保留）",
            ui.contains("fun View.installFocusScale(focusedScale: Float = 1.0f, onChanged: ((Boolean) -> Unit)? = null)"),
        )
        assertFalse("installFocusScale 不做 scale 动画（无 .animate() / scaleX(if …)）",
            ui.contains(".animate()") || Regex("scale[XY]\\(if \\(hasFocus\\)").containsMatchIn(ui),
        )
        assertTrue("installFocusScale 强制 scale = 1f 并仍回调 onChanged", ui.contains("v.scaleX = 1f") && ui.contains("onChanged?.invoke(hasFocus)"))
        assertFalse("vc26b：installFocusScale 不设 translationZ / elevation（固定 0，避免快滚时 z 层异常）",
            codeOnly(ui).contains("translationZ") || codeOnly(ui).contains("elevation") || codeOnly(ui).contains("setElevation"))
        assertTrue("RecipeCardView 传 focusedScale = 1.0f", src("ui/RecipeCardView.kt").contains("focusedScale = 1.0f"))
        // 公共层（Widgets / TopNavBar / RecipeCardView / TvSurfaces / FocusableCardView / Ui）一律无放大调用
        for (name in listOf("ui/Widgets.kt", "ui/TopNavBar.kt", "ui/RecipeCardView.kt", "ui/TvSurfaces.kt", "ui/FocusableCardView.kt", "ui/Ui.kt")) {
            val text = src(name)
            assertFalse("$name 不得出现焦点放大动画（.animate() / scaleX(if (hasFocus) …)）",
                text.contains(".animate(") || Regex("scale[XY]\\(if \\(hasFocus\\)").containsMatchIn(text),
            )
            assertFalse("$name 不得再出现 focusedScale > 1 的实参", Regex("focusedScale\\s*=\\s*1\\.0*[1-9]").containsMatchIn(text))
            assertFalse("$name 不得出现 1.04 / 1.06 等放大系数", Regex("1\\.0[1-9]f|1\\.1f").containsMatchIn(codeOnly(text)))
        }
        // 全站 main 源码（含 WB/WC/WD/WE 的 Activity 文件）：不得再出现焦点放大动画 / focusedScale > 1
        val zoomOffenders = tvRoot.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .filter { file ->
                val code = codeOnly(file.readText(Charsets.UTF_8))
                Regex("\\.animate\\(\\)[\\s\\S]{0,120}?scale[XY]\\(").containsMatchIn(code) ||
                    Regex("scale[XY]\\(if \\(hasFocus\\)").containsMatchIn(code) ||
                    Regex("focusedScale\\s*=\\s*[0-9.]+f").findAll(code).any { m ->
                        (m.value.substringAfter("=").trim().removeSuffix("f").toFloatOrNull() ?: 1f) > 1f
                    }
            }
            .map { it.name }
            .toList()
        assertTrue("vc21 全站取消焦点放大：主源码不得再有 .animate().scale / scaleX(if (hasFocus) / focusedScale > 1，实际=$zoomOffenders", zoomOffenders.isEmpty())

        val surfaces = src("ui/TvSurfaces.kt")
        val cardFn = surfaces.substring(surfaces.indexOf("fun card("), surfaces.indexOf("fun card(context: Context") + "fun card(".length)
        // vc28 A：纸卡 = paper_card 不透明底 + 1px rule_card + 圆角 4dp + 轻阴影（cardShadow → paper_shadow）
        val cardBody = surfaces.substring(surfaces.indexOf("fun card(context: Context"), surfaces.indexOf("fun frame("))
        assertTrue("card 走纸卡（paper_card + 1px rule_card + cardShadow/hairline）",
            cardBody.contains("R.color.paper_card") && cardBody.contains("R.color.rule_card") &&
                cardBody.contains("TvRadii.hairlinePx()") && cardBody.contains("cardShadow(context, radius)") && cardBody.contains("radiusDesign: Float = 4f"),
        )
        val frameBody = surfaces.substring(surfaces.indexOf("fun frame(context: Context"), surfaces.indexOf("fun hero("))
        assertTrue("frame 相框（paper_frame + 1px rule_main + frameShadow + 圆角 3dp）",
            frameBody.contains("R.color.paper_frame") && frameBody.contains("R.color.rule_main") &&
                frameBody.contains("frameShadow(context, radius)") && frameBody.contains("radiusDesign: Float = 3f"),
        )
        val heroFn = surfaces.substring(surfaces.indexOf("fun hero("), surfaces.indexOf("fun tip("))
        assertTrue("hero 相框 = frame（同相框规格）", heroFn.contains("frame(context, radiusDesign)"))
        val tipFn = surfaces.substring(surfaces.indexOf("fun tip("), surfaces.indexOf("fun soft("))
        assertTrue("tip = 纸卡 = card", tipFn.contains("card(context, radiusDesign)"))
        val softFn = surfaces.substring(surfaces.indexOf("fun soft("), surfaces.indexOf("fun ghostButton("))
        assertTrue("soft 轻卡（paper_frame + 1px rule_card + 轻阴影）",
            softFn.contains("R.color.paper_frame") && softFn.contains("R.color.rule_card") && softFn.contains("cardShadow(context, radius)"),
        )
        assertFalse("soft 不再用第三档 hairline token", softFn.contains("card_line_soft"))
        assertTrue("photoGlow 取 photo_glow token", surfaces.contains("context.color(R.color.photo_glow)"))
        assertTrue("主按钮墨底（btn_primary_bg #2A1C12 + btn_primary_line）", surfaces.contains("R.color.btn_primary_bg") && surfaces.contains("R.color.btn_primary_line"))
        assertTrue("主按钮焦点态走 FocusVisual.solidButtonStates（ring 3px + 柔晕）",
            surfaces.contains("FocusVisual.solidButtonStates(") && src("ui/FocusVisual.kt").contains("R.color.ring") && TvRadii.ringPx() >= 3)
        assertFalse("TvSurfaces 不引用旧橙 primary", codeOnly(surfaces).contains("R.color.primary"))
        assertTrue("卡片阴影 2px 6px 7%（CARD_SHADOW_SPREAD_DP = 3 / DY = 1 / 2 层；paper_shadow token）",
            TvSurfaces.CARD_SHADOW_SPREAD_DP == 3f && TvSurfaces.CARD_SHADOW_DY_DP == 1f && TvSurfaces.CARD_SHADOW_LAYERS == 2 &&
                surfaces.contains("R.color.paper_shadow"),
        )
        assertTrue("相框阴影 6px 16px 10%（FRAME_SHADOW_SPREAD_DP = 8 / DY = 3 / 3 层；shadow_frame token）",
            TvSurfaces.FRAME_SHADOW_SPREAD_DP == 8f && TvSurfaces.FRAME_SHADOW_DY_DP == 3f && TvSurfaces.FRAME_SHADOW_LAYERS == 3 &&
                surfaces.contains("R.color.shadow_frame"),
        )
        assertTrue("doubleRule 间隙 2 设计 dp（4px）；1px rule_strong + gap + 1px rule_soft",
            TvSurfaces.DOUBLE_RULE_GAP_DP == 2f && surfaces.contains("private class DoubleRuleDrawable") &&
                surfaces.contains("R.color.rule_strong") && surfaces.contains("R.color.rule_soft"),
        )
        assertTrue("chipTag 朱砂细框（cinnabar_soft + TvRadii.TAG_DP）；ghost/small 按钮用 btn_ghost_line / btn_small_bg+line",
            surfaces.contains("R.color.cinnabar_soft") && surfaces.contains("fun chipTag(") &&
                surfaces.contains("fun ghostButton(") && surfaces.contains("R.color.btn_ghost_line") &&
                surfaces.contains("fun smallButton(") && surfaces.contains("R.color.btn_small_line"),
        )
        assertFalse("TvSurfaces 不用硬黑边（无 Color.BLACK）", surfaces.contains("Color.BLACK"))

        val widgets = src("ui/Widgets.kt")
        assertFalse("Widgets 不引用旧橙 primary / amber 填充", widgets.contains("R.color.primary") || widgets.contains("R.color.amber_accent"))
        val focusVisual = src("ui/FocusVisual.kt")
        for (needle in listOf(
            "fun primaryPill(", "fun ghostPill(", "fun backPill(", "fun chip(", "fun sidebarItem(",
            "R.color.on_primary", "R.color.btn_ghost_line", "R.color.cinnabar",
            "TvRadii.BTN_DP", "TvRadii.TAG_DP", "TvRadii.FOCUS_SCALE", "FocusVisual.",
        )) {
            assertTrue("Widgets 应统一走 A token / TvRadii / FocusVisual：缺 $needle", widgets.contains(needle))
        }
        assertTrue("FocusVisual 走 TvRadii.hairlinePx() 与 FocusTokens.ringPx()",
            focusVisual.contains("TvRadii.hairlinePx()") && focusVisual.contains("FocusTokens.ringPx("))
        assertTrue("backPill 走 ghostPill（同一规格）", widgets.contains("fun backPill(context: Context, text: CharSequence = \"‹ 返回\"): TextView = ghostPill(context, text, BACK_PILL_SP)"))
        assertFalse("Widgets 内不再有英文 kicker 装饰文案", Regex("\"[A-Za-z][A-Za-z ]{2,}\"")
            .containsMatchIn(codeOnly(widgets)))

        // ---- 6) RecipeCardView：内边距 ≥ 6–7 设计 dp（环不压字）/ 菜名 2 行不截断 / 副信息 t_2 ----
        val card = src("ui/RecipeCardView.kt")
        assertTrue("内容四周内边距 ≥ 6 设计 dp", RecipeCardView.CARD_PAD_H_DP >= 6f && RecipeCardView.CARD_PAD_TOP_DP >= 6f && RecipeCardView.CARD_PAD_BOTTOM_DP >= 6f)
        assertTrue("内边距 > 焦点环 + 暖光内探 ${RecipeCardView.RING_INTRUDE_DP} 设计 dp", RecipeCardView.CARD_PAD_H_DP > RecipeCardView.RING_INTRUDE_DP && RecipeCardView.CARD_PAD_TOP_DP > RecipeCardView.RING_INTRUDE_DP && RecipeCardView.CARD_PAD_BOTTOM_DP > RecipeCardView.RING_INTRUDE_DP)
        // vc21 追加：网格卡文字左右 / 底部内边距 ≥ 9 设计 dp（= 环内探 5 + 留白 4），文字不贴焦点环
        assertTrue("左右 / 底部内边距 ≥ 9 设计 dp（= ${RecipeCardView.RING_INTRUDE_DP} + 4 留白），实际 H=${RecipeCardView.CARD_PAD_H_DP} B=${RecipeCardView.CARD_PAD_BOTTOM_DP}",
            RecipeCardView.CARD_PAD_H_DP >= 9f && RecipeCardView.CARD_PAD_BOTTOM_DP >= 9f)
        assertTrue("菜名最多 2 行", RecipeCardView.NAME_LINES == 2 && card.contains("nameView.maxLines = NAME_LINES"))
        assertFalse("菜名不再省略号截断", card.contains("nameView.ellipsize = TextUtils.TruncateAt.END"))
        assertTrue("菜名区预留 2 行高度（卡片等高、焦点框一致）", RecipeCardView.NAME_AREA_DP >= RecipeCardView.NAME_SP * 1.3f * RecipeCardView.NAME_LINES - 0.5f)
        assertTrue("副信息 t_3 / t_2（与菜名 t_1 拉开层次；vc28 A 辅助信息 t_3）",
            card.contains("subView = context.textView(\"\", subDesignSp, context.color(R.color.t_3))") ||
                card.contains("subView = context.textView(\"\", subDesignSp, context.color(R.color.t_2))"))
        assertTrue("封面圆角默认 3 设计 dp（vc28：RecipeCardView.COVER_RADIUS_DP = 3f + 1px rule_card 边，支持分类页传入圆角）",
            RecipeCardView.COVER_RADIUS_DP == 3f &&
                card.contains("coverRadiusDesign: Float = COVER_RADIUS_DP") &&
                card.contains("RecipeCoverView(context, cornerRadiusDesign = coverRadiusDesign)") &&
                card.contains("R.color.rule_card"))
        assertEquals("封面圆角与 TvRadii.PHOTO_MAX_DP 一致", TvRadii.PHOTO_MAX_DP, RecipeCardView.COVER_RADIUS_DP)
        assertTrue("vc21 取消焦点放大：RecipeCardView 传 focusedScale = 1.0f", card.contains("focusedScale = 1.0f"))

        // ---- 7) RecipeCoverView：16:9 居中裁切 + 统一亮度 / 对比 + 无封面剪影占位 + photo_edge ----
        val cover = src("ui/RecipeCoverView.kt")
        assertTrue("16:9 容器常量", Math.abs(RecipeCoverView.COVER_ASPECT_RATIO - 16f / 9f) < 0.001f)
        assertTrue("成品图居中裁切（CENTER_CROP + Glide centerCrop）", cover.contains("ImageView.ScaleType.CENTER_CROP") && cover.contains(".centerCrop()"))
        assertTrue("统一色调滤镜（ColorMatrix 饱和度 / 对比度）", cover.contains("ColorMatrixColorFilter") && cover.contains("TONE_SATURATION"))
        assertTrue("色调参数克制（0.9–1.0 / 1.0–1.1）", RecipeCoverView.TONE_SATURATION in 0.9f..1f && RecipeCoverView.TONE_CONTRAST in 1f..1.1f)
        assertTrue("无封面走 PlaceholderCoverView 剪影占位（不破图 / 黑洞）", cover.contains("PlaceholderCoverView") && cover.contains("recipe.hasCover"))
        assertTrue("照片只留极淡暖边 photo_edge", cover.contains("context.color(R.color.photo_edge)"))
        assertFalse("封面不再用 line_2 硬框", cover.contains("context.color(R.color.line_2)"))
        assertTrue("封面圆角默认走照片档（18–20px）", cover.contains("cornerRadiusDesign: Float = TvRadii.PHOTO_MIN_DP"))
        // ---- 8) vc19 封面加载提速（P1-2）：bind 增加目标尺寸 override + 无过渡动画 + 加载前剪影占位 + 同请求命中缓存 ----
        assertTrue(
            "bind 增加可选目标尺寸参数（默认 0 保持旧行为）+ vc30 可选 deferImage（默认 false 立即请求）",
            Regex(
                "fun bind\\(\\s*recipe: Recipe,\\s*palettes: PlaceholderPaletteMap,\\s*full: Boolean = false,\\s*" +
                    "targetWidthPx: Int = 0,\\s*targetHeightPx: Int = 0,\\s*(deferImage: Boolean = false,\\s*)?\\)",
            ).containsMatchIn(cover),
        )
        assertTrue("目标尺寸 > 0 时走 Glide .override(w, h) 按实际显示尺寸解码",
            cover.contains("if (targetW > 0 && targetH > 0) builder.override(targetW, targetH)"))
        assertFalse("未传目标尺寸时绝不 override（保持旧行为 / 默认按 View 尺寸）",
            cover.contains(".override(targetWidthPx") || cover.contains("Target.SIZE_ORIGINAL"))
        assertTrue("关闭过渡动画：GenericTransitionOptions.withNoTransition<Drawable>()",
            cover.contains(".transition(GenericTransitionOptions.withNoTransition<Drawable>())"))
        assertFalse("不做淡入 / crossFade 过渡（避免额外延迟）",
            cover.contains("crossFade(") || cover.contains("withCrossFade"))
        assertTrue("同 uri + 同目标尺寸的重复 bind 命中缓存不重新请求（boundUri/boundWidthPx/boundHeightPx 三同 → sameRequest）",
            cover.contains("val sameRequest = boundUri == uri && boundWidthPx == targetW && boundHeightPx == targetH") &&
                cover.contains("if (sameRequest) {"),
        )
        assertTrue("换尺寸（full vs thumb / 不同显示尺寸）重新请求（Glide 按 override 尺寸分缓存 key）",
            cover.contains("boundWidthPx = targetW") && cover.contains("boundHeightPx = targetH"),
        )
        assertTrue("首帧前显示剪影占位：发起请求前 placeholderView.visibility = VISIBLE",
            cover.contains("placeholderView.visibility = VISIBLE") && cover.contains("placeholderView.bind(recipe, palettes)"))
        assertTrue("图就绪后隐藏占位、失败回到占位（不空白 / 不黑洞）",
            cover.contains("override fun onResourceReady(") && cover.contains("placeholderView.visibility = GONE") &&
                cover.contains("override fun onLoadFailed(") && cover.contains(".listener(coverRequestListener)"),
        )
    }

    /**
     * vc23 顶栏标语「书卷小楷」（样式 C）：
     * - 文案「今天好好吃饭了吗」+ 站酷小薇 ZCOOL XiaoWei（assets/fonts/ZCOOLXiaoWei-Regular.ttf，运行时
     *   `Typeface.createFromAsset(context.assets, …)` 缓存一份 Typeface；不另拷字体、不用系统字体 / emoji）；
     * - 颜色走 token：`tagline_text #644830` / `tagline_line #998F735A` / `tagline_dot #C46A2E`；
     * - 位置：tabsRow 之后 → [weight=1] spacer → 标语 → [weight=1] spacer → 时钟（居中于 5 tab 与右侧之间）；
     * - 非焦点装饰：isFocusable=false、isClickable=false、importantForAccessibility=NO、无焦点缩放。
     */
    @Test
    fun topNavTaglineMatchesStyleC() {
        val colors = File(resRoot, "values/colors.xml").readText(Charsets.UTF_8)
        val colorMap = Regex("<color name=\"([^\"]+)\">(#[0-9A-Fa-f]{6,8})</color>")
            .findAll(colors)
            .associate { it.groupValues[1] to it.groupValues[2].uppercase() }
        assertEquals("标语文字 token #FF6B5540（宋韵食帖：标语字 #6B5540）", "#FF6B5540", colorMap["tagline_text"])
        assertEquals("标语细线 token #FFCBB794（= rule_strong）", "#FFCBB794", colorMap["tagline_line"])
        assertEquals("标语圆点 token #FFB0422A（vc28：线头圆点改朱砂）", "#FFB0422A", colorMap["tagline_dot"])

        // 字体资产：随包 assets/fonts（OFL），不改 / 不另拷
        val font = File(appMain, "assets/fonts/ZCOOLXiaoWei-Regular.ttf")
        assertTrue("assets/fonts/ZCOOLXiaoWei-Regular.ttf 应存在", font.isFile && font.length() > 1_000_000)
        assertTrue("OFL 许可文件应存在", File(appMain, "assets/fonts/OFL-ZCOOLXiaoWei.txt").isFile)
        val ttfNames = File(appMain, "assets").walkTopDown()
            .filter { it.isFile && it.extension.equals("ttf", true) }
            .map { it.name }
            .toSet()
        assertEquals(
            "vc27：assets 下只剩 ZCOOL 标语字体一份 ttf（MaShanZheng 毛笔已删，不另拷）",
            setOf("ZCOOLXiaoWei-Regular.ttf"),
            ttfNames,
        )

        val nav = src("ui/TopNavBar.kt")
        assertEquals("今天好好吃饭了吗", TopNavBar.TAGLINE_TEXT)
        assertTrue("文案为纯中文（无 emoji / 装饰符号）", Regex("[\\u4e00-\\u9fff]{4,}").matches(TopNavBar.TAGLINE_TEXT))
        assertEquals("fonts/ZCOOLXiaoWei-Regular.ttf", TopNavBar.TAGLINE_FONT_ASSET)
        // vc25：字体工厂统一迁到 ui/Fonts.kt（Fonts.tagline @Volatile 缓存 + createFromAsset + 失败回退默认字体）
        val fonts = src("ui/Fonts.kt")
        assertTrue("Fonts.tagline 走 Typeface.createFromAsset(context.assets, …) + TAGLINE_ASSET 路径",
            fonts.contains("Typeface.createFromAsset(context.assets, assetPath)") && fonts.contains("const val TAGLINE_ASSET = \"fonts/ZCOOLXiaoWei-Regular.ttf\"") &&
                fonts.contains("load(context, TAGLINE_ASSET)"),
        )
        assertTrue("Fonts.tagline 用 @Volatile 缓存一份 Typeface（vc27 起只有 tagline，无 brushCache）",
            fonts.contains("@Volatile") && fonts.contains("private var taglineCache: Typeface? = null") && !fonts.contains("brushCache"))
        assertTrue("TopNavBar 标语字体改走 Fonts.tagline(context)", nav.contains("label.typeface = Fonts.tagline(context)"))
        assertFalse("TaglineFont 已迁到 Fonts（TopNavBar 不再有旧缓存对象）", nav.contains("object TaglineFont"))
        assertFalse("不依赖系统字体名（无 Typeface.create(\"sans…\" / monospace 等）", Regex("Typeface\\.create\\(\"(?!sans-serif)").containsMatchIn(nav))
        // 字号 / 字距 / 尺寸常量
        assertEquals(13.5f, TopNavBar.TAGLINE_SP)
        assertTrue("字距 ≈ 5/27 ≈ 0.185（0.15–0.22）", TopNavBar.TAGLINE_LETTER_SPACING in 0.15f..0.22f && nav.contains("letterSpacing = TAGLINE_LETTER_SPACING"))
        assertEquals("细线长 23 设计 dp（46px）", 23f, TopNavBar.TAGLINE_LINE_LEN_DP)
        assertEquals("细线粗 1 设计 dp（2px）", 1f, TopNavBar.TAGLINE_LINE_THICK_DP)
        assertEquals("细线距文字 9 设计 dp（18px）", 9f, TopNavBar.TAGLINE_LINE_TEXT_GAP_DP)
        assertEquals("暖橙圆点 3 设计 dp（6px）", 3f, TopNavBar.TAGLINE_DOT_DP)
        assertTrue("字号走 context.textView(TAGLINE_TEXT, TAGLINE_SP, …)（UiScale 自适应）",
            nav.contains("context.textView(TAGLINE_TEXT, TAGLINE_SP, context.color(R.color.tagline_text))"))
        assertTrue("颜色全部走 token（tagline_text / tagline_line / tagline_dot）",
            nav.contains("R.color.tagline_text") && nav.contains("R.color.tagline_line") && nav.contains("R.color.tagline_dot"))
        // 位置：tabsRow 之后 → weight=1 spacer → 标语 → weight=1 spacer → 时钟
        val tabsAt = nav.indexOf("addView(tabsRow")
        val taglineAt = nav.indexOf("val tagline = buildTagline()")
        val clockAt = nav.indexOf("clockView = context.textView")
        assertTrue("顺序：tabsRow → 标语 → 时钟（实际 $tabsAt / $taglineAt / $clockAt）", tabsAt in 0 until taglineAt && taglineAt < clockAt)
        val between = nav.substring(tabsAt, clockAt)
        assertEquals("标语两侧各一个 weight=1 空白（居中于剩余空间）", 2, Regex("LinearLayout\\.LayoutParams\\(0, 1, 1f\\)").findAll(between).count())
        assertTrue("标语夹在两个 spacer 中间", Regex("LayoutParams\\(0, 1, 1f\\)\\)\\s*\\n\\s*val tagline = buildTagline\\(\\)\\s*\\n\\s*addView\\(tagline,[\\s\\S]{0,320}?LayoutParams\\(0, 1, 1f\\)").containsMatchIn(nav))
        // 非焦点装饰
        val taglineFn = nav.substring(nav.indexOf("private fun buildTagline("), nav.indexOf("private fun taglineDot("))
        assertTrue("标语非焦点：isFocusable = false / isClickable = false", taglineFn.contains("isFocusable = false") && taglineFn.contains("isClickable = false"))
        assertTrue("标语不进无障碍焦点（importantForAccessibility = NO）", taglineFn.contains("IMPORTANT_FOR_ACCESSIBILITY_NO"))
        assertFalse("标语不装焦点缩放（installFocusScale）", taglineFn.contains("installFocusScale"))
        assertFalse("标语不抢焦点（无 requestFocus / isFocusable = true）", taglineFn.contains("requestFocus") || taglineFn.contains("isFocusable = true"))
        assertTrue("标语单行、极窄时可截断（不压字）：maxLines = 1 + Ellipsize END", taglineFn.contains("maxLines = 1") && taglineFn.contains("TextUtils.TruncateAt.END"))
    }

    /**
     * vc28 方向 A「宋韵食帖」公共层素材 / 字体 / 背景 / 纸卡规格：
     * - 素材：assets/backdrop/bg_paper.webp（纸纤维 + 四周淡远山，旧 bg_xuan 已删）、
     *   assets/fonts/NotoSerifSC-SemiBold.otf + NotoSerifSC-Bold.otf（宋体 600/700）、ZCOOL 小楷 + OFL、
     *   res/drawable-nodpi/ic_cat_*.png ×10（去底水彩分类图标）、seal_shi / seal_wei；
     * - `ui/Fonts.kt`：tagline（ZCOOL）+ serifSemiBold（600）+ serifBold（700），各自 @Volatile 缓存 + createFromAsset +
     *   失败回退 Typeface.DEFAULT；不再有 brush / card / Typography.apply*；
     * - `EmberBackdrop`：只读 bg_paper（BackdropPaper 单次 decode 缓存）center-crop 铺满；失败回退纯色 bg_fallback；
     *   无旧渐变 / 暖光 / 暗角；不新增子 View；
     * - colors.xml：cinnabar / cinnabar_soft / paper_card / paper_frame / rule_* / offline_green；
     * - `TvSurfaces`：card（paper_card + 1px rule_card + 圆角 4dp + 7% 轻阴影）、frame/hero（paper_frame + rule_main +
     *   3dp 相框 + 10% 阴影）、ghostButton / smallButton / chipTag / doubleRuleH·V、PaperShadowDrawable（带 dy 下移）。
     */
    @Test
    fun easternScrollThemeAssetsFontsAndPaperCards() {
        // ---- 1) 素材存在 ----
        assertFalse("vc28：旧 bg_xuan.webp 已删除（改单张 bg_paper.webp）", File(appMain, "assets/backdrop/bg_xuan.webp").exists())
        val paper = File(appMain, "assets/backdrop/bg_paper.webp")
        assertTrue("assets/backdrop/bg_paper.webp 应存在（纸纤维 + 边缘远山底图）", paper.isFile && paper.length() in 10_000..300_000)
        assertFalse("vc27：MaShanZheng-Regular.ttf 已删除", File(appMain, "assets/fonts/MaShanZheng-Regular.ttf").exists())
        assertFalse("vc27：OFL-MaShanZheng.txt 已删除", File(appMain, "assets/fonts/OFL-MaShanZheng.txt").exists())
        val serifSemi = File(appMain, "assets/fonts/NotoSerifSC-SemiBold.otf")
        assertTrue("assets/fonts/NotoSerifSC-SemiBold.otf 应存在（宋体 600）", serifSemi.isFile && serifSemi.length() > 100_000)
        val serifBold = File(appMain, "assets/fonts/NotoSerifSC-Bold.otf")
        assertTrue("assets/fonts/NotoSerifSC-Bold.otf 应存在（宋体 700）", serifBold.isFile && serifBold.length() > 100_000)
        val taglineFont = File(appMain, "assets/fonts/ZCOOLXiaoWei-Regular.ttf")
        assertTrue("assets/fonts/ZCOOLXiaoWei-Regular.ttf 应存在", taglineFont.isFile && taglineFont.length() > 1_000_000)
        assertTrue("OFL-ZCOOLXiaoWei.txt 应存在", File(appMain, "assets/fonts/OFL-ZCOOLXiaoWei.txt").isFile)
        assertEquals(
            "vc28：fonts 目录 = ZCOOL + 宋体 600/700 + OFL",
            setOf("ZCOOLXiaoWei-Regular.ttf", "OFL-ZCOOLXiaoWei.txt", "NotoSerifSC-SemiBold.otf", "NotoSerifSC-Bold.otf"),
            File(appMain, "assets/fonts").listFiles()?.map { it.name }?.toSet(),
        )
        val seal = File(appMain, "res/drawable-nodpi/seal_shi.png")
        assertTrue("res/drawable-nodpi/seal_shi.png 应存在（砖红印章「食」）", seal.isFile && seal.length() > 1_000)
        assertTrue("res/drawable-nodpi/seal_wei.png 备用印章应存在", File(appMain, "res/drawable-nodpi/seal_wei.png").isFile)
        // 10 个去底水彩分类图标（荤/素/汤粥/早餐/主食/水产/甜品/饮料/酱料/半成品）
        val catIcons = listOf("huncai", "sucai", "tangzhou", "zaocan", "zhushi", "shuichan", "tianpin", "yinliao", "jiangliao", "banjiayou")
        for (cat in catIcons) {
            val f = File(appMain, "res/drawable-nodpi/ic_cat_$cat.png")
            assertTrue("res/drawable-nodpi/ic_cat_$cat.png 应存在（256px 去底水彩图标）", f.isFile && f.length() > 5_000)
        }

        // ---- 2) Fonts.kt（vc28：tagline + serifSemiBold + serifBold；无 brush/card/Typography） ----
        val fonts = src("ui/Fonts.kt")
        assertTrue("Fonts 提供 tagline / serifSemiBold / serifBold",
            fonts.contains("object Fonts") && fonts.contains("fun tagline(context: Context): Typeface") &&
                fonts.contains("fun serifSemiBold(context: Context): Typeface") && fonts.contains("fun serifBold(context: Context): Typeface"))
        assertFalse("Fonts 不再有 brush / card / Typography / BRUSH_ASSET",
            fonts.contains("fun brush") || fonts.contains("fun card") || fonts.contains("object Typography") ||
                fonts.contains("applyBrush") || fonts.contains("applyCard") || fonts.contains("BRUSH_ASSET"),
        )
        assertEquals("fonts/ZCOOLXiaoWei-Regular.ttf", Fonts.TAGLINE_ASSET)
        assertEquals("fonts/NotoSerifSC-SemiBold.otf", Fonts.SERIF_SEMIBOLD_ASSET)
        assertEquals("fonts/NotoSerifSC-Bold.otf", Fonts.SERIF_BOLD_ASSET)
        assertTrue("字体走 Typeface.createFromAsset(context.assets, assetPath)",
            fonts.contains("Typeface.createFromAsset(context.assets, assetPath)"))
        assertTrue("三套字体各自 @Volatile 缓存 + 各自锁（互不串行阻塞，vc29 双检锁）",
            fonts.contains("@Volatile") && fonts.contains("private var taglineCache: Typeface? = null") &&
                fonts.contains("private var serifSemiBoldCache: Typeface? = null") &&
                fonts.contains("private var serifBoldCache: Typeface? = null") &&
                fonts.contains("synchronized(taglineLock)") && fonts.contains("synchronized(serifSemiBoldLock)") &&
                fonts.contains("synchronized(serifBoldLock)"),
        )
        assertTrue("失败回退默认字体不崩（runCatching → Typeface.DEFAULT）",
            fonts.contains("runCatching") && fonts.contains("Typeface.DEFAULT"))
        assertTrue("不依赖系统字体族名（无 Typeface.create(\"…\"))", !Regex("Typeface\\.create\\(\"").containsMatchIn(codeOnly(fonts)))
        assertTrue("Fonts KDoc 角色表（宋体 600/700 = 标题/栏头/卡名/序号；ZCOOL = 标语/引文/页码；正文 sans）",
            fonts.contains("Noto Serif SC") && fonts.contains("ZCOOL") && fonts.contains("sans-serif") && fonts.contains("序号"))

        // ---- 3) EmberBackdrop 纸底图（单张 bg_paper + bg_fallback 兜底） ----
        val backdrop = src("ui/EmberBackdrop.kt")
        assertEquals("backdrop/bg_paper.webp", EmberBackdropDrawable.PAPER_ASSET)
        assertFalse("vc28：不再引用 bg_xuan", codeOnly(backdrop).contains("bg_xuan"))
        assertTrue("Bitmap 只 decode 一次并由 @Volatile 缓存（BackdropPaper object）",
            backdrop.contains("private object BackdropPaper") && backdrop.contains("@Volatile") &&
                backdrop.contains("private var cached: Bitmap? = null") && backdrop.contains("BitmapFactory.decodeStream(stream)"),
        )
        assertTrue("缩放用 FILTER_BITMAP_FLAG（平滑，不拉伸）", backdrop.contains("Paint.FILTER_BITMAP_FLAG"))
        assertTrue("center-crop：按视口与位图比例居中裁源图（cropW / cropH 两支）",
            backdrop.contains("bmpAspect > viewAspect") && backdrop.contains("cropW") && backdrop.contains("cropH") && backdrop.contains("src.set("))
        val drawFn = backdrop.substring(backdrop.indexOf("override fun draw(canvas: Canvas)"), backdrop.indexOf("override fun setAlpha("))
        assertTrue("draw：drawBitmap 铺图 + 失败回退 drawRect 纯色（bg_fallback）",
            drawFn.contains("canvas.drawBitmap(bmp, src, dst, paint)") && drawFn.contains("canvas.drawRect(b, paint)") &&
                backdrop.contains("R.color.bg_fallback"),
        )
        assertFalse("draw 内不解码（decode 只在缓存对象里做一次）", drawFn.contains("decodeStream") || drawFn.contains("BitmapFactory"))
        assertTrue("底图缺失静默回退（paper 为 null / 已回收 → 纯色）",
            backdrop.contains("val bmp = paper") && backdrop.contains("if (bmp != null && !bmp.isRecycled"))
        assertTrue("不新增子 View / 不拦截焦点（仍以 background 挂载）",
            backdrop.contains("view.background = EmberBackdropDrawable(view.context)") && !backdrop.contains("addView("))

        // ---- 4) colors.xml 新 token ----
        val colors = File(resRoot, "values/colors.xml").readText(Charsets.UTF_8)
        val colorMap = Regex("<color name=\"([^\"]+)\">(#[0-9A-Fa-f]{6,8})</color>")
            .findAll(colors)
            .associate { it.groupValues[1] to it.groupValues[2].uppercase() }
        for (token in listOf("cinnabar", "cinnabar_soft", "paper_card", "paper_frame", "paper_shadow", "shadow_frame", "ink",
            "rule_strong", "rule_main", "rule_card", "rule_weak", "offline_green")) {
            assertTrue("colors.xml 缺少 vc28 token $token", colorMap.containsKey(token))
        }
        assertEquals("paper_card #FFFCF9F2（不透明纸卡）", "#FFFCF9F2", colorMap["paper_card"])
        assertEquals("paper_frame #FFFDFBF5", "#FFFDFBF5", colorMap["paper_frame"])
        assertEquals("cinnabar #FFB0422A", "#FFB0422A", colorMap["cinnabar"])
        assertEquals("cinnabar_soft #8CB0422A（55%）", "#8CB0422A", colorMap["cinnabar_soft"])
        assertEquals("offline_green #FF6F8555", "#FF6F8555", colorMap["offline_green"])
        val paperShadow = colorMap.getValue("paper_shadow")
        assertTrue("paper_shadow 7% 暖棕（#12543A20，alpha 0x12）", paperShadow.startsWith("#12") && paperShadow.endsWith("543A20"))
        val frameShadow = colorMap.getValue("shadow_frame")
        assertTrue("shadow_frame 10% 暖棕（#1A543A20）", frameShadow.startsWith("#1A") && frameShadow.endsWith("543A20"))
        assertEquals("ink 墨色 = 主文字色 t_1", colorMap["t_1"], colorMap["ink"])

        // ---- 5) TvSurfaces 纸卡 / 相框 / 按钮规格 ----
        val surfaces = src("ui/TvSurfaces.kt")
        assertTrue("vc56 CORNER-SHADOW：PaperShadowDrawable 不再向四角外扩画阴影（draw 为 no-op），保留常量与 token",
            TvSurfaces.CARD_SHADOW_SPREAD_DP == 3f && TvSurfaces.CARD_SHADOW_DY_DP == 1f && TvSurfaces.CARD_SHADOW_LAYERS == 2 &&
                surfaces.contains("private class PaperShadowDrawable") &&
                surfaces.contains("override fun draw(canvas: Canvas) = Unit") &&
                !surfaces.contains("canvas.drawRoundRect(l - out"),
        )
        assertTrue("纸卡阴影走 paper_shadow；相框阴影走 shadow_frame（7% / 10%）",
            surfaces.contains("R.color.paper_shadow") && surfaces.contains("R.color.shadow_frame"))
        assertFalse("纸卡不用硬黑边（无 Color.BLACK）", surfaces.contains("Color.BLACK"))
        assertEquals("卡片圆角 4 设计 dp", 4f, TvRadii.CARD_DP)
        assertEquals("相框圆角 3 设计 dp", 3f, TvRadii.FRAME_DP)
        assertEquals("相框内封面图圆角 1.5 设计 dp", 1.5f, TvRadii.FRAME_IMAGE_DP)
        assertEquals("标签圆角 1.5 设计 dp", 1.5f, TvRadii.TAG_DP)
        assertEquals("主 / 次按钮圆角 4 设计 dp", 4f, TvRadii.BTN_DP)
        assertEquals("小按钮圆角 3 设计 dp", 3f, TvRadii.SMALL_BTN_DP)
        assertTrue("纸卡走 paper_card + rule_card；相框走 paper_frame + rule_main",
            surfaces.contains("R.color.paper_card") && surfaces.contains("R.color.rule_card") &&
                surfaces.contains("R.color.paper_frame") && surfaces.contains("R.color.rule_main"),
        )
        assertTrue("chipTag 朱砂细框（cinnabar_soft 1px + 1.5dp 圆角）",
            surfaces.contains("fun chipTag(context: Context, radiusDesign: Float = TvRadii.TAG_DP): Drawable") &&
                surfaces.contains("R.color.cinnabar_soft"),
        )
        assertTrue("主按钮墨底 #2A1C12 + 次按钮 btn_ghost_line #C6B292 + 小按钮 btn_small_line #D3C1A6",
            surfaces.contains("R.color.btn_primary_bg") && surfaces.contains("R.color.btn_ghost_line") && surfaces.contains("R.color.btn_small_line"),
        )
    }

    /**
     * vc27 字体回退（操作者：撤掉 Ma Shan Zheng 毛笔字体；ZCOOL 只保留在顶栏标语「今天好好吃饭了吗」+ 细线橙点）：
     * - Fonts 只保留 `tagline(context)`（ZCOOL，@Volatile 缓存，失败回退 DEFAULT）；没有 brush / card / Typography.apply*；
     * - 全站 main 源码（去注释后）不得出现 `Fonts.brush` / `Fonts.card` / `Typography.apply` / `MaShanZheng`（防回潮）；
     * - 顶栏 tab / 时间 / 离线、Widgets 药丸 / chip、RecipeCardView 卡片菜名 全部恢复系统 sans（不调用 Fonts）；
     * - 顶栏标语仍走 Fonts.tagline（ZCOOL）；宣纸底纹 / 印章保留不动。
     */
    @Test
    fun vc27FontFallbackTaglineOnlySansEverywhere() {
        val fonts = src("ui/Fonts.kt")
        assertTrue("vc28：Fonts 提供 tagline + serifSemiBold + serifBold（无 brush/card/Typography）",
            fonts.contains("object Fonts") && fonts.contains("fun tagline(context: Context): Typeface") &&
                fonts.contains("fun serifSemiBold(context: Context): Typeface") && fonts.contains("fun serifBold(context: Context): Typeface"))
        assertFalse("Fonts 已删除 brush / card / Typography / BRUSH_ASSET",
            fonts.contains("fun brush") || fonts.contains("fun card") || fonts.contains("object Typography") ||
                fonts.contains("applyBrush") || fonts.contains("applyCard") || fonts.contains("BRUSH_ASSET"),
        )
        assertEquals("fonts/ZCOOLXiaoWei-Regular.ttf", Fonts.TAGLINE_ASSET)
        // 全站 main 源码（去注释后）不得残留毛笔 / 小薇扩展引用（防回潮）
        val offenders = tvRoot.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .filter { file ->
                val code = codeOnly(file.readText(Charsets.UTF_8))
                code.contains("Fonts.brush") || code.contains("Fonts.card") || code.contains("Typography.apply") ||
                    code.contains("MaShanZheng") || code.contains("applyBrush") || code.contains("applyCard")
            }
            .map { it.name }
            .toList()
        assertTrue(
            "vc27：全站不得再有 Fonts.brush / Fonts.card / Typography.apply / MaShanZheng 引用，实际=$offenders",
            offenders.isEmpty(),
        )
        // 顶栏标语用 Fonts.tagline；tab / 时间 / 离线保持 sans
        val nav = src("ui/TopNavBar.kt")
        assertTrue("顶栏标语仍走 Fonts.tagline（ZCOOL 小楷；细线橙点不动）", nav.contains("label.typeface = Fonts.tagline(context)"))
        val buildTabFn = nav.substring(nav.indexOf("private fun buildTab("), nav.indexOf("fun setCurrentTab("))
        assertFalse("顶栏 tab 文字保持系统 sans（buildTab 不设自定义 typeface / 不调 Fonts）",
            buildTabFn.contains("typeface") || buildTabFn.contains("Fonts."))
        assertTrue("顶栏 tab 文字走 context.textView(... bold = true) 默认 sans",
            buildTabFn.contains("val v = context.textView(tab.label, TAB_SP, context.color(R.color.t_2), bold = true)"))
        val clockFn = nav.substring(nav.indexOf("// ---- 时间 · 问候 ----"), nav.indexOf("// ---- 齿轮设置入口 ----"))
        assertFalse("顶栏时间 / 离线保持系统 sans（不调 Fonts）", clockFn.contains("Fonts.") || clockFn.contains("typeface"))
        // Widgets 药丸 / chip / 侧栏保持系统 sans；RecipeCardView 菜名可用 serifSemiBold（vc28）但绝不 brush/card
        assertFalse("Widgets 药丸 / chip / 侧栏保持系统 sans（不调 Fonts）", src("ui/Widgets.kt").contains("Fonts."))
        val card = src("ui/RecipeCardView.kt")
        assertFalse("RecipeCardView 不再调 Fonts.brush / Fonts.card",
            card.contains("Fonts.brush") || card.contains("Fonts.card"))
        assertTrue("RecipeCardView 菜名仍走 context.textView(..., t_1)",
            card.contains("nameView = context.textView(\"\", nameDesignSp, context.color(R.color.t_1))"))
        // 纸底 / 印章保留
        assertEquals("vc28 纸底图保留", "backdrop/bg_paper.webp", EmberBackdropDrawable.PAPER_ASSET)
        assertTrue("印章密封保留（seal_shi.png）", File(appMain, "res/drawable-nodpi/seal_shi.png").isFile)
    }

    /**
     * vc29 冷启动性能（主线程零重活）+ 顶栏下划线定位：
     * - 纸底图绝不在主线程同步 decode：`BackdropPaper` 用单线程 executor 后台解码一次（`@Volatile` 缓存），
     *   `EmberBackdropDrawable` 构造只 `warm` + 挂 WeakReference 监听，draw 先画纯色 `bg_fallback`、就绪后 invalidate 换图；
     *   提供 `EmberBackdrop.warmUp(context)` 供 Application 启动预热；
     * - 字体：`Fonts.warmUp(context)` 单后台线程预热三套字体（单飞 AtomicBoolean + 各自锁），主线程调用不重复解析；
     * - Application：`onCreate` 调 `EmberBackdrop.warmUp` / `Fonts.warmUp` 并在后台线程 `repository.preload()`；
     * - Repository：`preload()` 一并预热 recipes / recipeById / recipeByUid / categoryCount 派生缓存（不放主线程）；
     * - 顶栏下划线（QA-VC28-07）：以文字度量定位（centerY + textHalfPx + 1dp 间隙，与焦点环底边错开），
     *   长度按文字实测宽（paint.measureText），不再贴药丸框底边 / 不再固定 17dp 偏短。
     */
    @Test
    fun vc29ColdStartWarmUpAndUnderline() {
        // ---- 1) 纸底图后台解码（主线程零阻塞） ----
        val backdrop = src("ui/EmberBackdrop.kt")
        assertTrue("BackdropPaper 用单线程 executor 后台解码（Executors.newSingleThreadExecutor）",
            backdrop.contains("Executors.newSingleThreadExecutor") && backdrop.contains("AtomicBoolean(false)"))
        assertTrue("BackdropPaper.warm(context) 只排后台任务、不阻塞调用线程；decode 在 executor.execute 里",
            Regex("fun warm\\(context: Context\\)[\\s\\S]{0,500}?executor\\.execute[\\s\\S]{0,400}?BitmapFactory\\.decodeStream").containsMatchIn(backdrop))
        assertTrue("就绪后 post 主线程通知各页 drawable invalidateSelf（WeakReference 监听，不泄漏）",
            backdrop.contains("mainHandler.post { notifyReady() }") && backdrop.contains("WeakReference(drawable)") &&
                backdrop.contains("internal fun onPaperReady()") && backdrop.contains("invalidateSelf()"))
        assertTrue("EmberBackdropDrawable 构造只触发 warm + 挂监听，不直接 decode",
            backdrop.contains("BackdropPaper.addListener(this)") && backdrop.contains("BackdropPaper.warm(appContext)") &&
                !Regex("init \\{[\\s\\S]{0,300}?decodeStream").containsMatchIn(backdrop))
        assertFalse("draw 内不解码（decode 只在 BackdropPaper 后台线程做一次）",
            Regex("override fun draw\\(canvas: Canvas\\)[\\s\\S]{0,900}?decodeStream").containsMatchIn(backdrop) ||
                Regex("override fun draw\\(canvas: Canvas\\)[\\s\\S]{0,900}?BitmapFactory").containsMatchIn(backdrop))
        assertTrue("提供 EmberBackdrop.warmUp(context) 供 Application 启动预热",
            backdrop.contains("fun warmUp(context: Context)") && backdrop.contains("BackdropPaper.warm(context)"))
        assertTrue("未就绪 / 失败先画纯色 bg_fallback（无白屏），就绪后 drawBitmap 换图",
            backdrop.contains("paint.color = fallbackColor") && backdrop.contains("canvas.drawBitmap(bmp, src, dst, paint)"))

        // ---- 2) 字体后台预热 ----
        val fonts = src("ui/Fonts.kt")
        assertTrue("Fonts.warmUp(context) 后台线程预热（daemon howtocook-fonts，幂等 AtomicBoolean）",
            fonts.contains("fun warmUp(context: Context)") && fonts.contains("AtomicBoolean(false)") &&
                fonts.contains("Thread({") && fonts.contains("howtocook-fonts") && fonts.contains("isDaemon = true") &&
                fonts.contains("runCatching { serifSemiBold(app) }") && fonts.contains("runCatching { serifBold(app) }") &&
                fonts.contains("runCatching { tagline(app) }"),
        )
        assertTrue("vc30：6.3MB ZCOOL 与 Noto 分两线程并行预热（顶栏不排在 6MB 字体之后）",
            fonts.contains("howtocook-font-tagline"))
        assertTrue("各字体一把锁（主线程早到只等该字体、不重复解析）",
            fonts.contains("private val taglineLock = Any()") && fonts.contains("private val serifSemiBoldLock = Any()") &&
                fonts.contains("private val serifBoldLock = Any()") && fonts.contains("synchronized(serifBoldLock)"))

        // ---- 3) Application 启动预热（不阻塞主线程） ----
        val app = src("HowToCookApplication.kt")
        assertTrue("Application.onCreate 调 EmberBackdrop.warmUp / Fonts.warmUp",
            app.contains("EmberBackdrop.warmUp(this)") && app.contains("Fonts.warmUp(this)"))
        assertTrue("Application.onCreate 在后台 daemon 线程启动 repository.preloadHome()（vc30 首页轻量索引，不再启动时全量解析）",
            app.contains("Thread({") && app.contains("runCatching { repository.preloadHome() }") &&
                app.contains("howtocook-repo-warm") && app.contains("isDaemon = true"))
        assertTrue("Application.onCreate 后台预热 Glide 首次初始化（不在首帧封面 bind 时主线程做）",
            app.contains("runCatching { Glide.get(applicationContext) }") && app.contains("howtocook-glide-warm"))
        assertFalse("Application.onCreate 不在主线程同步 preload()", Regex("override fun onCreate\\(\\)[\\s\\S]{0,600}?\\n\\s*repository\\.preload\\(\\)").containsMatchIn(app))
        assertFalse("Application.onCreate 不在进程启动就触发 3MB 全量解析", app.contains("runCatching { repository.preload() }"))

        // ---- 4) Repository：preload 预热派生缓存 + loadCatalog 双线程并发解析 4 个 JSON ----
        val repo = File(tvRoot, "data/RecipeRepository.kt").readText(Charsets.UTF_8)
        val preloadFn = repo.substring(repo.indexOf("fun preload()"), repo.indexOf("fun catalog()"))
        assertTrue("preload() 预热 recipes / recipeById / recipeByUid / categoryCount 派生缓存",
            preloadFn.contains("recipesHolder.value") && preloadFn.contains("recipeByIdHolder.value") &&
                preloadFn.contains("recipeByUidHolder.value") && preloadFn.contains("categoryCountHolder.value"),
        )
        assertTrue("loadCatalog 双线程并发解析（recipes.json 与 search-index / placeholder / tips 重叠）",
            repo.contains("howtocook-json-recipes") && repo.contains("howtocook-json-others") &&
                repo.contains("recipesThread.start()") && repo.contains("othersThread.start()") &&
                repo.contains("recipesThread.join()") && repo.contains("othersThread.join()"),
        )
        assertFalse("数据层不残留调试计时日志", repo.contains("HTPERF") || app.contains("HTPERF") ||
            backdrop.contains("HTPERF") || fonts.contains("HTPERF"))

        // ---- 5) 顶栏下划线（QA-VC28-07）：文字正下方居中、与焦点环底边错开、长度按文字宽，5 tab 同规格 ----
        val nav = src("ui/TopNavBar.kt")
        assertEquals(1f, TopNavBar.TAB_UNDERLINE_GAP_DP)
        assertEquals(17f, TopNavBar.TAB_UNDERLINE_DP)
        assertEquals(1f, TopNavBar.TAB_UNDERLINE_THICK_DP)
        assertTrue("下划线按文字度量（fontMetrics 半高）定位在文字正下方居中",
            nav.contains("val textHalf = (fm.descent - fm.ascent) / 2f") &&
                nav.contains("val ringSafeMaxTop = (h - ringPx - underlineH).coerceAtLeast(0f)") &&
                nav.contains("val top = (centerY + textHalfPx + underlineGap).coerceIn(0f, ringSafeMaxTop)"),
        )
        assertTrue("下划线长度按文字实测宽（measureText；测不到才回落 17dp 兜底）",
            nav.contains("val textWidth = v.paint.measureText(tab.label)") &&
                nav.contains("if (textWidthPx > 0f) textWidthPx else UiScale.dpf(TopNavBar.TAB_UNDERLINE_DP)"),
        )
        assertTrue("下划线与焦点环底边错开（环画在 view 边缘 ringPx 内缩，下划线在文字下方 1dp，无按 h 底边贴画）",
            nav.contains("canvas.drawRoundRect(inset, inset, w - inset, h - inset, radius, radius, ringPaint)") &&
                nav.contains("canvas.drawRect(cx - uw / 2f, top, cx + uw / 2f, top + underlineH, fillPaint)"),
        )
        assertFalse("下划线不再贴药丸框底边（无 h - underlineH 画法）", nav.contains("canvas.drawRect(cx - uw / 2f, h - underlineH, cx + uw / 2f, h, fillPaint)"))
    }

    /**
     * vc30 冷启动：首屏内容就绪（QA-VC28-06 收口）——首屏只等首页轻量索引 + 只建首屏视图，其余后台补齐：
     * 1) 首页快速索引 `data/home-index.json`（只含首页字段，~235KB）+ `RecipeRepository.preloadHome()` /
     *    `homeRecipes()` / `homeRecipeById()` / `homeRecipesByUids()`，全量 `preload()` 保持原双线程解析不动；
     * 2) 活动包解析改成快速路径（`MenuPackRepository.loadActiveRepositoryFast`，不在启动链路解析 JSON），
     *    外部包损坏时 `HowToCookApplication.fallbackFromBrokenActivePack()` 回退内置包；
     * 3) 首页首屏：只同步建「顶栏 + Hero + 一桌菜 + 第 1 个内容行」，其余 4 行首帧后逐帧补齐（`appendNextSceneRow`）；
     *    封面 Glide 请求延后到首帧后（`deferImage = deferCovers` / `startPendingImage`）；
     * 4) 首帧绘制完成后再后台 `repo.preload()` 全量解析，完成后渲染今日小技巧行。
     */
    @Test
    fun vc30ColdStartFirstScreenContentReady() {
        val main = src("MainActivity.kt")
        val repo = File(tvRoot, "data/RecipeRepository.kt").readText(Charsets.UTF_8)
        val packs = File(tvRoot, "data/MenuPackRepository.kt").readText(Charsets.UTF_8)
        val app = src("HowToCookApplication.kt")
        val cover = src("ui/RecipeCoverView.kt")
        val models = File(tvRoot, "data/HowToCookModels.kt").readText(Charsets.UTF_8)
        val indexAsset = File(appMain, "assets/data/home-index.json")

        // ---- 1) 首页快速索引 + Repository 轻量接口 ----
        assertTrue("随包首页索引 assets/data/home-index.json 存在", indexAsset.isFile && indexAsset.length() > 10_000)
        assertTrue("索引模型 HomeIndexFile / HomeRecipeIndex",
            models.contains("data class HomeIndexFile") && models.contains("data class HomeRecipeIndex"))
        assertTrue("Repository 提供 preloadHome / homeRecipes / homeRecipeById / homeRecipesByUids",
            repo.contains("fun preloadHome(): HomeCatalog") && repo.contains("fun homeRecipes(): List<Recipe>") &&
                repo.contains("fun homeRecipeById(id: String): Recipe?") &&
                repo.contains("fun homeRecipesByUids(uids: List<String>): List<Recipe>"))
        assertTrue("索引缺失 / 外部包回退完整目录（complete = true）",
            repo.contains("val complete: Boolean") && repo.contains("HOME_INDEX_PATH = \"data/home-index.json\"") &&
                repo.contains("complete = true"))
        assertTrue("全量 preload 仍预热派生缓存（不清空 vc29 行为）",
            repo.substring(repo.indexOf("fun preload()"), repo.indexOf("fun catalog()")).contains("recipeByUidHolder.value"))
        assertFalse("首页索引不携带 steps（轻量：只抽首页字段）",
            Regex("\"steps\"\\s*:").containsMatchIn(indexAsset.readText(Charsets.UTF_8).take(4000)))

        // ---- 2) 活动包解析不再阻塞于 JSON 解析 ----
        assertTrue("MenuPackRepository 提供快速路径 loadActiveRepositoryFast",
            packs.contains("fun loadActiveRepositoryFast(") && packs.contains("fallbackToBuiltinFast("))
        assertTrue("Application.resolveActive 走快速路径 + 损坏回退 fallbackFromBrokenActivePack",
            app.contains("loadActiveRepositoryFast(BuildConfig.VERSION_CODE)") &&
                app.contains("fun fallbackFromBrokenActivePack(): ActivePackLoad?"))

        // ---- 3) 首屏只建首屏视图 / 封面 Glide 延后 ----
        assertTrue("首页只等轻量索引 preloadHome()", main.contains("runCatching { repo.preloadHome() }"))
        assertTrue("首页 Hero / 桌菜 / 行卡走轻量数据接口",
            main.contains("repo.homeRecipeById(") && main.contains("repo.homeRecipesByUids(") && main.contains("repo.homeRecipes()"))
        assertTrue("场景行首屏只建第 1 行，其余逐帧 appendNextSceneRow",
            main.contains("private fun buildSceneRows(") && main.contains("private fun appendNextSceneRow(") &&
                main.contains("homeScroll.postOnAnimation { buildDeferredSceneRows() }"))
        assertTrue("封面请求延后（deferImage = deferCovers + startPendingImage）",
            main.contains("deferImage = deferCovers") && main.contains("startPendingImage()") &&
                cover.contains("fun startPendingImage()") && cover.contains("private var pendingUri: String? = null"))
        assertTrue("首帧绘制后再做延后工作（OnPreDraw → 下一帧）",
            main.contains("private fun scheduleAfterFirstContentFrame()") &&
                main.contains("addOnPreDrawListener(") && main.contains("postOnAnimation { runAfterFirstContentFrameOnce() }"))
        assertTrue("首屏关键节点日志 tag HowToCookStartup", main.contains("PERF_TAG = \"HowToCookStartup\""))

        // ---- 4) 全量目录在首帧后后台补齐，小技巧行最后渲染 ----
        assertTrue("首帧后后台补全量 repo.preload()，完成后渲染今日小技巧",
            main.contains("private fun startFullCatalogIfNeeded()") && main.contains("runCatching { repo.preload() }") &&
                main.contains("tipReady = true") && main.contains("renderTipRow()"))
        assertTrue("小技巧行在全量就绪前不读 tips（不阻塞首屏）",
            Regex("private fun renderTipRow\\(\\) \\{\\s*\\n\\s*if \\(!::tipHost\\.isInitialized \\|\\| !tipReady\\) return").containsMatchIn(main))
    }

    /**
     * HTC-20261229-CATALOG-RAIL-FIX：
     * 1) 分类页左列 ScrollView.dispatchDraw 的上下纸底渐隐必须叠加 scrollY（钉在视口上下沿，滚动后不得横切「水产」等磁贴文字）；
     * 2) 筛选 chips（含「全部筛选」）按 UP 直接回顶栏当前「分类」tab，不再绕回左列分类磁贴。
     */
    @Test
    fun catalogLeftRailFadeFollowsScrollYAndFilterChipUpFocusesTopNav() {
        val catalog = File(appMainDir(), "java/com/yexingyu/howtocook/tv/CatalogActivity.kt").readText()
        assertTrue(
            "左列 ScrollView.dispatchDraw 上下渐隐必须叠加 scrollY",
            catalog.contains("val topY = scrollY.toFloat()") &&
                catalog.contains("val bottomY = (scrollY + height).toFloat()") &&
                catalog.contains("canvas.drawRect(0f, topY, width.toFloat(), topY + fade.toFloat(), fadePaint)") &&
                catalog.contains("canvas.drawRect(0f, bottomY - fade.toFloat(), width.toFloat(), bottomY, fadePaint)"),
        )
        assertFalse(
            "筛选 chip 按 UP 不得再跳回左列分类磁贴",
            catalog.contains("KeyEvent.KEYCODE_DPAD_UP -> focusSelectedCategoryTile()"),
        )
        assertTrue(
            "筛选 chip 按 UP 直接回顶栏当前 tab",
            Regex("KeyEvent\\.KEYCODE_DPAD_UP -> \\{\\s*focusCurrentNavTab\\(\\)\\s*true\\s*\\}").containsMatchIn(catalog),
        )
        val clickStart = catalog.indexOf("chip.setOnClickListener {")
        val clickEnd = catalog.indexOf("chip.setOnKeyListener {")
        assertTrue(clickStart in 0 until clickEnd)
        val clickBody = catalog.substring(clickStart, clickEnd)
        assertFalse("点击筛选 chip 后不再自动调 focusFirstCardOrChip 跳首卡", clickBody.contains("focusFirstCardOrChip()"))
        assertTrue("点击筛选 chip 后焦点保留在当前 chip（兜底 focusSelectedChip）", clickBody.contains("chip.requestFocus()") && clickBody.contains("focusSelectedChip()"))
        val cardSrc = File(appMainDir(), "java/com/yexingyu/howtocook/tv/ui/RecipeCardView.kt").readText()
        assertTrue("CARD-RHYTHM：RecipeCardView 菜名紧凑安全标题 + 顶对齐 + 紧凑 SUB_TOP_DP + 统一最小文字区高",
            cardSrc.contains("nameView.gravity = Gravity.TOP") &&
                cardSrc.contains("TextMetrics.applyCompactSafeTitle(nameView)") &&
                cardSrc.contains("const val SUB_TOP_DP = 3f") &&
                cardSrc.contains("const val TEXT_BLOCK_MIN_HEIGHT_DP = 56f"))
    }

    /** 去掉 KDoc / 行注释后的源码（用于「不得写死十六进制颜色」这类只看代码的断言）。 */
    private fun codeOnly(src: String): String = src.lines()
        .filterNot {
            val t = it.trimStart()
            t.startsWith("*") || t.startsWith("//") || t.startsWith("/*")
        }
        .joinToString("\n")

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
